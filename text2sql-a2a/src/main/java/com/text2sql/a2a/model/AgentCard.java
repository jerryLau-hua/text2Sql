package com.text2sql.a2a.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentCard {
    private String name;
    private String description;
    private String version;
    private List<String> capabilities;
    private List<Skill> skills;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Skill {
        private String id;
        private String name;
        private String description;
        private List<String> examples;
    }
}
