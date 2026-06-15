package com.text2sql.a2a.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Task {
    private String id;
    private String sessionId;
    private TaskStatus status;
    private List<Message> messages;
    private List<Artifact> artifacts;
    private Map<String, Object> metadata;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TaskStatus {
        private String state; // submitted, working, input-required, completed, failed, canceled
        private String message;
        private String timestamp;
    }
}
