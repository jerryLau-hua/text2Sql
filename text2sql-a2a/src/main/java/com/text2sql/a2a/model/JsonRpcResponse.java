package com.text2sql.a2a.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JsonRpcResponse {
    private String jsonrpc;
    private String id;
    private Object result;
    private Error error;
    
    public static JsonRpcResponse success(String id, Object result) {
        return JsonRpcResponse.builder()
                .jsonrpc("2.0")
                .id(id)
                .result(result)
                .build();
    }
    
    public static JsonRpcResponse error(String id, int code, String message) {
        return JsonRpcResponse.builder()
                .jsonrpc("2.0")
                .id(id)
                .error(new Error(code, message))
                .build();
    }
    
    @Data
    @AllArgsConstructor
    public static class Error {
        private int code;
        private String message;
    }
}
