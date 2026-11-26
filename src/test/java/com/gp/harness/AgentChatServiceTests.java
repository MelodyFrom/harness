package com.gp.harness;

import com.gp.harness.model.*;
import com.gp.harness.repository.ChatSessionRepository;
import com.gp.harness.repository.AgentResourceRepository;
import com.gp.harness.service.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AgentChatServiceTests {
    final AgentService agents = mock(AgentService.class);
    final PromptService prompts = mock(PromptService.class);
    final ModelConfigService models = mock(ModelConfigService.class);
    final ChatCompletionsClient client = mock(ChatCompletionsClient.class);
    final ChatSessionRepository sessions = mock(ChatSessionRepository.class);
    final AgentResourceRepository resources = mock(AgentResourceRepository.class);
    final HttpToolService httpTools = mock(HttpToolService.class);
    final AgentChatService service = new AgentChatService(agents, prompts, models, client, sessions, resources, httpTools);

    void configure(String agentStatus) {
        when(agents.get("1", 9)).thenReturn(new Agent(9L,"1","客服",null,3L,4L,agentStatus,null,null,List.of(),List.of()));
        when(prompts.get("1", 3)).thenReturn(new Prompt(3L,"1","主提示词",1,"你是客服","ACTIVE",null,null));
        when(resources.activeAssignedSkills("1", 9)).thenReturn(List.of());
        when(models.get("1", 4)).thenReturn(new ModelConfig(4L,"1","模型","compatible","test-model","http://localhost/v1/chat/completions","key","{}","ACTIVE",null,null));
        when(sessions.findById(eq("1"),anyString())).thenReturn(Optional.of(new ChatSession("id","1",9L,"客服",3L,4L,"test-model","COMPLETED",null,null,null,null,10L,"{}",null,null,List.of())));
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void startsWithSystemAndDefaultGreetingWhenNoUserMessage() {
        configure("ACTIVE");
        when(client.prepare(any(), anyList(), anyBoolean())).thenReturn(new ChatCompletionsClient.PreparedRequest("{}", "{}"));
        when(client.complete(any(), any())).thenReturn(new ChatCompletionsClient.Completion("你好","r1","stop",null));
        service.start(" 1 ", 9, null);
        List<ChatSession.ChatMessage> expected = List.of(new ChatSession.ChatMessage("system","你是客服\n\n<available_skills>\n</available_skills>"), new ChatSession.ChatMessage("user","你好",1));
        verify(client).prepare(any(), eq(expected), eq(false));
        var order = inOrder(sessions, client);
        order.verify(client).prepare(any(), anyList(), eq(false));
        order.verify(sessions).create(anyString(), any(), any(), anyString(), eq(expected));
        order.verify(client).complete(any(), any());
        order.verify(sessions).complete(eq("1"),anyString(),eq(1),eq(2),any(),anyLong());
    }

    @Test
    void savesFailedCallAndPreservesSystemAndUserMessages() {
        configure("ACTIVE");
        when(client.prepare(any(), anyList(), anyBoolean())).thenReturn(new ChatCompletionsClient.PreparedRequest("{}", "{}"));
        when(client.complete(any(), any())).thenThrow(new ChatCompletionsClient.ModelCallException("模型服务返回 HTTP 401"));
        service.start("1",9,new StartChatRequest("我的订单呢"));
        verify(sessions).create(anyString(),any(),any(),eq("{}"),eq(List.of(new ChatSession.ChatMessage("system","你是客服\n\n<available_skills>\n</available_skills>"),new ChatSession.ChatMessage("user","我的订单呢",1))));
        verify(sessions).fail(eq("1"),anyString(),eq(1),eq("模型服务返回 HTTP 401"),anyLong());
        verify(sessions,never()).complete(anyString(),anyString(),anyInt(),anyInt(),any(),anyLong());
    }

    @Test
    void sendsFullConversationHistoryOnNextTurnAndStoresTurnNumber() {
        configure("ACTIVE");
        List<ChatSession.ChatMessage> history = List.of(
                new ChatSession.ChatMessage("system", "你是客服"),
                new ChatSession.ChatMessage("user", "你好", 1),
                new ChatSession.ChatMessage("assistant", "您好", 1),
                new ChatSession.ChatMessage("user", "订单到哪了", 2));
        when(sessions.beginTurn("1", "id", "订单到哪了"))
                .thenReturn(Optional.of(new com.gp.harness.repository.ChatSessionRepository.StartedTurn(9L, 4L, 2, 4, history)));
        when(client.prepare(any(), anyList(), anyBoolean())).thenReturn(new ChatCompletionsClient.PreparedRequest("{\"messages\":[]}", "{\"messages\":[]}"));
        when(client.complete(any(), any())).thenReturn(new ChatCompletionsClient.Completion("正在为您查询", "r2", "stop", null));

        service.nextMessage("1", "id", new StartChatRequest("订单到哪了"));

        verify(client).prepare(any(), eq(history), eq(false));
        verify(sessions).recordRequest("1", "id", 2, "{\"messages\":[]}");
        verify(sessions).complete(eq("1"), eq("id"), eq(2), eq(4), any(), anyLong());
    }

    @Test
    void loadsAssignedSkillThroughOpenAiToolCallAndContinuesModelLoop() {
        configure("ACTIVE");
        var skill = new Skill(21L, "1", "订单查询", "查询订单状态", "# 订单查询\n使用订单号查询", "ACTIVE", null, null);
        when(resources.activeAssignedSkills("1", 9)).thenReturn(List.of(skill));
        when(resources.findActiveAssignedSkill("1", 9, "订单查询")).thenReturn(Optional.of(skill));
        when(client.prepare(any(), anyList(), anyBoolean())).thenReturn(new ChatCompletionsClient.PreparedRequest("{}", "{\"tools\":[]}"));
        var toolCall = new ChatCompletionsClient.ToolCall("call_1", "skill_load", java.util.Map.of("skill_name", "订单查询"));
        when(client.complete(any(), any()))
                .thenReturn(new ChatCompletionsClient.Completion(null, "r1", "tool_calls", null,
                        "[ {\"id\":\"call_1\",\"type\":\"function\",\"function\":{\"name\":\"skill_load\",\"arguments\":\"{\\\"skill_name\\\":\\\"订单查询\\\"}\"}} ]", List.of(toolCall)))
                .thenReturn(new ChatCompletionsClient.Completion("订单状态是已发货", "r2", "stop", null));

        service.start("1", 9, new StartChatRequest("查订单"));

        var requests = org.mockito.ArgumentCaptor.forClass(List.class);
        verify(client, times(2)).prepare(any(), requests.capture(), eq(true));
        @SuppressWarnings("unchecked") List<ChatSession.ChatMessage> first = requests.getAllValues().get(0);
        assertTrue(first.get(0).content().contains("<available_skills>"));
        assertTrue(first.get(0).content().contains("<name>订单查询</name>"));
        assertTrue(first.get(0).content().contains("<description>查询订单状态</description>"));
        @SuppressWarnings("unchecked") List<ChatSession.ChatMessage> second = requests.getAllValues().get(1);
        assertEquals("assistant", second.get(2).role());
        assertNotNull(second.get(2).toolCallsJson());
        assertEquals("tool", second.get(3).role());
        assertEquals("call_1", second.get(3).toolCallId());
        assertEquals("# 订单查询\n使用订单号查询", second.get(3).content());
        verify(sessions).completeWithTools(eq("1"), anyString(), eq(1), eq(2), any(), anyLong(), anyList());
    }

    @Test
    void executesBoundHttpToolAndContinuesWithMatchingToolResult() {
        configure("ACTIVE");
        var declaration = java.util.Map.<String,Object>of("type","function","function",java.util.Map.of("name","weather_now"));
        when(httpTools.definitions("1", 9)).thenReturn(List.of(declaration));
        when(client.prepare(any(), anyList(), eq(false), anyList())).thenReturn(new ChatCompletionsClient.PreparedRequest("{}", "{}"));
        when(httpTools.executeAssigned(eq("1"), eq(9L), eq("weather_now"), anyMap())).thenReturn("{\"success\":true,\"temperature\":12}");
        when(client.complete(any(), any())).thenReturn(
                new ChatCompletionsClient.Completion(null, "r1", "tool_calls", null,
                    "[{\"id\":\"weather_1\",\"type\":\"function\",\"function\":{\"name\":\"weather_now\",\"arguments\":\"{}\"}}]",
                    List.of(new ChatCompletionsClient.ToolCall("weather_1", "weather_now", java.util.Map.of("location","beijing")))),
                new ChatCompletionsClient.Completion("北京 12 度", "r2", "stop", null));
        service.start("1",9,new StartChatRequest("北京天气怎么样"));
        verify(httpTools).executeAssigned("1",9L,"weather_now",java.util.Map.of("location","beijing"));
        var captor = ArgumentCaptor.forClass(List.class);
        verify(client,times(2)).prepare(any(),captor.capture(),eq(false),eq(List.of(declaration)));
        var messages = captor.getAllValues().get(1);
        var response = (ChatSession.ChatMessage) messages.get(3);
        assertEquals("tool", response.role()); assertEquals("weather_1", response.toolCallId());
        assertTrue(response.content().contains("12"));
        verify(sessions).completeWithTools(eq("1"),anyString(),eq(1),eq(2),any(),anyLong(),anyList());
    }

    @Test
    void rejectsBlankNextMessageWithoutChangingSession() {
        assertThrows(IllegalArgumentException.class, () -> service.nextMessage("1", "id", new StartChatRequest("  ")));
        verifyNoInteractions(agents, models, client, sessions);
    }

    @Test
    void allowsContinuingSessionAfterPreviousModelCallFailed() {
        configure("ACTIVE");
        when(sessions.beginTurn("1", "id", "再试一次"))
                .thenReturn(Optional.of(new com.gp.harness.repository.ChatSessionRepository.StartedTurn(9L, 4L, 2, 4,
                        List.of(new ChatSession.ChatMessage("system", "你是客服"), new ChatSession.ChatMessage("user", "再试一次", 2)))));
        when(client.prepare(any(), anyList(), anyBoolean())).thenReturn(new ChatCompletionsClient.PreparedRequest("{}", "{}"));
        when(client.complete(any(), any())).thenReturn(new ChatCompletionsClient.Completion("可以继续", "r2", "stop", null));
        service.nextMessage("1", "id", new StartChatRequest("再试一次"));
        verify(sessions).beginTurn("1", "id", "再试一次");
        verify(sessions).complete(eq("1"), eq("id"), eq(2), eq(4), any(), anyLong());
    }

    @Test
    void blocksInactiveAgentBeforeCallingModel() {
        configure("DRAFT");
        assertThrows(IllegalArgumentException.class,()->service.start("1",9,null));
        verifyNoInteractions(client,sessions);
    }

    @Test
    void blocksInactivePromptBeforeCreatingSession() {
        configure("ACTIVE");
        when(prompts.get("1",3)).thenReturn(new Prompt(3L,"1","主提示词",1,"旧提示词","DISABLED",null,null));
        assertThrows(IllegalArgumentException.class,()->service.start("1",9,null));
        verifyNoInteractions(client,sessions);
    }

    @Test
    void sessionReadsAreScopedToTenant() {
        when(sessions.findById("2","foreign-session")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,()->service.get("2","foreign-session"));
        verify(sessions).findById("2","foreign-session");
    }
}
