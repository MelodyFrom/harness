package com.gp.harness.controller;

import com.gp.harness.model.ChatSession;
import com.gp.harness.model.StartChatRequest;
import com.gp.harness.service.AgentChatService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ChatSessionController {
    private final AgentChatService service;
    public ChatSessionController(AgentChatService service) { this.service = service; }

    @PostMapping("/agents/{agentId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatSession start(@RequestParam String tenantId, @PathVariable long agentId,
                             @RequestBody(required = false) StartChatRequest request) {
        return service.start(tenantId, agentId, request);
    }

    @PostMapping("/sessions/{id}/messages")
    public ChatSession nextMessage(@RequestParam String tenantId, @PathVariable String id, @RequestBody StartChatRequest request) {
        return service.nextMessage(tenantId, id, request);
    }

    @GetMapping("/sessions")
    public List<ChatSession> list(@RequestParam String tenantId) { return service.list(tenantId); }

    @GetMapping("/sessions/{id}")
    public ChatSession get(@RequestParam String tenantId, @PathVariable String id) { return service.get(tenantId, id); }

    @GetMapping("/sessions/{id}/model-call")
    public ChatSession modelCall(@RequestParam String tenantId, @PathVariable String id,
                                 @RequestParam(required = false) Integer turnNo) { return service.modelCall(tenantId, id, turnNo); }
}
