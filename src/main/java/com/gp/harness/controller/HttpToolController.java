package com.gp.harness.controller;

import com.gp.harness.model.HttpTool;
import com.gp.harness.service.HttpToolService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tools")
public class HttpToolController {
    private final HttpToolService service;
    public HttpToolController(HttpToolService service) { this.service = service; }
    @GetMapping public List<HttpTool> list(@RequestParam String tenantId) { return service.list(tenantId); }
    @GetMapping("/{id}") public HttpTool get(@RequestParam String tenantId, @PathVariable long id) { return service.get(tenantId, id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public HttpTool create(@RequestBody HttpTool.SaveRequest r) { return service.create(r); }
    @PutMapping("/{id}") public HttpTool update(@RequestParam String tenantId, @PathVariable long id, @RequestBody HttpTool.SaveRequest r) { return service.update(tenantId, id, r); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@RequestParam String tenantId, @PathVariable long id) { service.delete(tenantId, id); }
    public record TestRequest(Map<String, Object> arguments) {}
    @PostMapping("/{id}/test") public Map<String, Object> test(@RequestParam String tenantId, @PathVariable long id, @RequestBody(required=false) TestRequest r) { return service.test(tenantId, id, r == null ? Map.of() : r.arguments()); }
}
