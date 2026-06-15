package com.text2sql.a2a.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskSendParams {
    private String id;
    private String sessionId;
    private Message message;
    
    public static TaskSendParams createTextTask(String query) {
        Message.Part textPart = Message.Part.builder()
                .type("text")
                .text(query)
                .build();
        
        Message message = Message.builder()
                .role("user")
                .parts(List.of(textPart))
                .build();
        
        return TaskSendParams.builder()
                .id(UUID.randomUUID().toString())
                .message(message)
                .build();
    }
}
