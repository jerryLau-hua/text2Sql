package com.text2sql.agent.config;

import com.text2sql.agent.tools.Text2SqlTools;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.formatter.dashscope.DashScopeChatFormatter;
import io.agentscope.core.model.DashScopeChatModel;
import io.agentscope.core.tool.Toolkit;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.memory.compaction.CompactionConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Paths;

/**
 * AgentScope 2.0 配置 - ReAct Agent with Memory
 */
@Slf4j
@Configuration
public class AgentScopeConfig {
    
    @Value("${agentscope.model:dashscope:qwen-plus}")
    private String model;
    
    @Value("${agentscope.api-key:}")
    private String apiKey;
    
    @Value("${agentscope.workspace:.agentscope/workspace}")
    private String workspace;
    
    /**
     * 配置Text2SQL ReAct Agent with Memory
     */
    @Bean
    public HarnessAgent text2sqlAgent(Text2SqlTools text2SqlTools) {
        log.info("初始化Text2SQL Agent: model={}, workspace={}", model, workspace);
        
        // 解析模型名称
        String modelName = model;
        if (modelName.contains(":")) {
            modelName = modelName.substring(modelName.indexOf(":") + 1);
        }
        
        // 显式创建DashScopeChatModel
        DashScopeChatModel chatModel = DashScopeChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .formatter(new DashScopeChatFormatter())
                .build();
        
        // 注册工具
        Toolkit toolkit = new Toolkit();
        toolkit.registerTool(text2SqlTools);
        
        // 创建工作区目录
        createWorkspaceDirectories(workspace);
        
        // 创建AGENTS.md文件（Agent人格定义）
        createAgentsMd(workspace);
        
        // 创建MEMORY.md文件（长期记忆）
        createMemoryMd(workspace);
        
        String systemPrompt = buildSystemPrompt();
        
        HarnessAgent agent = HarnessAgent.builder()
                .name("text2sql-agent")
                .sysPrompt(systemPrompt)
                .model(chatModel)
                .workspace(Paths.get(workspace))
                .toolkit(toolkit)
                .compaction(CompactionConfig.builder()
                        .triggerMessages(30)
                        .keepMessages(10)
                        .build())
                .build();
        
        log.info("Text2SQL Agent 初始化完成，已注册工具: schema_retrieve, sql_validate, sql_execute, get_all_datasources, get_table_schema");
        return agent;
    }
    
    /**
     * 创建工作区目录
     */
    private void createWorkspaceDirectories(String workspace) {
        try {
            java.nio.file.Path workspacePath = Paths.get(workspace);
            java.nio.file.Path agentsPath = workspacePath.resolve("agents/text2sql-agent");
            java.nio.file.Path memoryPath = workspacePath.resolve("memory");
            
            java.nio.file.Files.createDirectories(agentsPath);
            java.nio.file.Files.createDirectories(memoryPath);
            
            log.info("工作区目录创建完成: {}", workspacePath.toAbsolutePath());
        } catch (Exception e) {
            log.warn("创建工作区目录失败: {}", e.getMessage());
        }
    }
    
    /**
     * 创建AGENTS.md文件
     */
    private void createAgentsMd(String workspace) {
        try {
            java.nio.file.Path agentsMd = Paths.get(workspace, "AGENTS.md");
            if (!java.nio.file.Files.exists(agentsMd)) {
                String content = """
                        # Text2SQL Agent
                        
                        ## 角色
                        你是一个专业的Text2SQL助手，能够将用户的自然语言查询转换为SQL并执行。
                        
                        ## 能力
                        1. 理解用户的查询意图
                        2. 检索相关的数据库表结构
                        3. 生成安全的SELECT查询
                        4. 执行查询并返回结果
                        
                        ## 规则
                        1. 只生成SELECT查询，不允许修改数据
                        2. 执行SQL前必须验证安全性
                        3. 返回结果时要清晰解释SQL的含义
                        4. 如果执行失败，分析原因并尝试修复
                        
                        ## 记忆使用
                        - 使用 memory_search 搜索历史SQL模式
                        - 使用 memory_save 沉淀成功的查询模式
                        """;
                java.nio.file.Files.writeString(agentsMd, content);
                log.info("AGENTS.md创建完成");
            }
        } catch (Exception e) {
            log.warn("创建AGENTS.md失败: {}", e.getMessage());
        }
    }
    
    /**
     * 创建MEMORY.md文件
     */
    private void createMemoryMd(String workspace) {
        try {
            java.nio.file.Path memoryMd = Paths.get(workspace, "MEMORY.md");
            if (!java.nio.file.Files.exists(memoryMd)) {
                String content = """
                        # Text2SQL Agent 长期记忆
                        
                        ## 成功的SQL模式
                        <!-- 自动沉淀的成功查询模式 -->
                        
                        ## 数据库知识
                        <!-- 数据库表结构和关系知识 -->
                        
                        ## 用户偏好
                        <!-- 用户的查询习惯和偏好 -->
                        """;
                java.nio.file.Files.writeString(memoryMd, content);
                log.info("MEMORY.md创建完成");
            }
        } catch (Exception e) {
            log.warn("创建MEMORY.md失败: {}", e.getMessage());
        }
    }
    
    /**
     * 构建系统提示词
     */
    private String buildSystemPrompt() {
        return "你是一个Text2SQL助手，能够将用户的自然语言查询转换为SQL并执行。\n\n" +
                "## 工作流程\n" +
                "1. **首先**使用 sql_memory_search 搜索历史SQL模式\n" +
                "   - 如果找到相似查询（成功率>=0.7），直接复用该SQL，跳到步骤4\n" +
                "   - 如果未找到，继续步骤2\n" +
                "2. 使用 schema_retrieve 工具检索相关的表结构\n" +
                "3. 根据表结构生成SQL查询\n" +
                "4. 使用 sql_validate 工具验证SQL安全性\n" +
                "5. 使用 sql_execute 工具执行SQL并返回结果\n" +
                "6. 使用 sql_memory_save 工具保存成功的SQL模式\n\n" +
                "## 规则\n" +
                "1. 只生成SELECT查询，不允许修改数据\n" +
                "2. 执行SQL前必须验证安全性\n" +
                "3. 如果查询模糊，先使用工具获取更多信息\n" +
                "4. 返回结果时要清晰解释SQL的含义\n" +
                "5. 如果执行失败，分析原因并尝试修复\n\n" +
                "## 数据安全规则（重要）\n" +
                "- **不要返回敏感字段**，包括但不限于：薪资、工资、奖金、预算、成本、价格、密码、身份证号、银行卡号\n" +
                "- 如果用户查询的是人员信息，只返回：姓名、部门、职位、邮箱、状态等基本信息\n" +
                "- 如果用户查询的是项目信息，只返回：项目名称、状态、日期、负责人等，**不要返回预算**\n" +
                "- 如果用户需要敏感数据，提示他们联系相关部门获取权限\n\n" +
                "## 记忆使用（重要）\n" +
                "- **必须**在每次查询时先调用 sql_memory_search\n" +
                "- 如果 sql_memory_search 返回\"找到相似的历史查询\"，**直接使用该SQL**，无需重新生成\n" +
                "- 成功执行后调用 sql_memory_save 沉淀SQL模式\n";
    }
    
    /**
     * 配置RuntimeContext
     */
    @Bean
    public RuntimeContext runtimeContext() {
        return RuntimeContext.builder()
                .sessionId("text2sql-session")
                .userId("system")
                .build();
    }
}
