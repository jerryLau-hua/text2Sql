package com.text2sql.a2a.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.text2sql.a2a.model.*;
import com.text2sql.a2a.service.Text2SqlA2AAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequiredArgsConstructor
public class A2AController {
    
    private final Text2SqlA2AAgent agent;
    private final ObjectMapper objectMapper = new ObjectMapper();
    
    /**
     * Agent Card
     */
    @GetMapping("/.well-known/agent-card.json")
    public AgentCard getAgentCard() {
        log.info("A2A: 获取 Agent Card");
        return agent.getAgentCard();
    }
    
    /**
     * JSON-RPC 端点
     */
    @PostMapping("/a2a")
    public JsonRpcResponse handleJsonRpc(@RequestBody JsonRpcRequest request) {
        log.info("A2A JSON-RPC: method={}, id={}", request.getMethod(), request.getId());
        
        try {
            return switch (request.getMethod()) {
                case "tasks/send" -> handleSendTask(request);
                case "tasks/get" -> handleGetTask(request);
                case "tasks/cancel" -> JsonRpcResponse.error(request.getId(), -32601, "取消暂不支持");
                default -> JsonRpcResponse.error(request.getId(), -32601, "未知方法: " + request.getMethod());
            };
        } catch (Exception e) {
            log.error("A2A 处理失败", e);
            return JsonRpcResponse.error(request.getId(), -32603, e.getMessage());
        }
    }
    
    /**
     * 流式端点 (SSE)
     */
    @PostMapping(value = "/a2a/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> handleStream(@RequestBody JsonRpcRequest request) {
        log.info("A2A Stream: id={}", request.getId());
        
        return Flux.create(sink -> {
            try {
                TaskSendParams params = objectMapper.convertValue(request.getParams(), TaskSendParams.class);
                String taskId = params.getId() != null ? params.getId() : UUID.randomUUID().toString();
                params.setId(taskId);
                
                // 发送提交状态
                sink.next(objectMapper.writeValueAsString(Map.of(
                        "jsonrpc", "2.0",
                        "id", request.getId(),
                        "result", Map.of(
                                "id", taskId,
                                "status", Map.of("state", "submitted", "message", "任务已提交")
                        )
                )) + "\n");
                
                // 处理任务（同步等待完成）
                Task task = agent.sendTask(params);
                
                // 等待任务完成（最多等待 120 秒）
                int maxWait = 1200;
                int waited = 0;
                while (waited < maxWait) {
                    Task currentTask = agent.getTask(taskId);
                    if (currentTask != null && "completed".equals(currentTask.getStatus().getState())) {
                        task = currentTask;
                        break;
                    }
                    if (currentTask != null && "failed".equals(currentTask.getStatus().getState())) {
                        task = currentTask;
                        break;
                    }
                    Thread.sleep(100);
                    waited++;
                }
                
                // 发送最终结果
                sink.next(objectMapper.writeValueAsString(Map.of(
                        "jsonrpc", "2.0",
                        "id", request.getId(),
                        "result", task
                )) + "\n");
                
                sink.complete();
            } catch (Exception e) {
                log.error("A2A Stream 失败", e);
                sink.next("{\"error\":\"" + e.getMessage() + "\"}\n");
                sink.complete();
            }
        });
    }
    
    private JsonRpcResponse handleSendTask(JsonRpcRequest request) {
        try {
            TaskSendParams params = objectMapper.convertValue(request.getParams(), TaskSendParams.class);
            Task task = agent.sendTask(params);
            return JsonRpcResponse.success(request.getId(), task);
        } catch (Exception e) {
            return JsonRpcResponse.error(request.getId(), -32602, "参数错误: " + e.getMessage());
        }
    }
    
    private JsonRpcResponse handleGetTask(JsonRpcRequest request) {
        try {
            Map<String, Object> params = (Map<String, Object>) request.getParams();
            String taskId = (String) params.get("id");
            Task task = agent.getTask(taskId);
            
            if (task == null) {
                return JsonRpcResponse.error(request.getId(), -32602, "任务不存在: " + taskId);
            }
            
            return JsonRpcResponse.success(request.getId(), task);
        } catch (Exception e) {
            return JsonRpcResponse.error(request.getId(), -32603, e.getMessage());
        }
    }
}
