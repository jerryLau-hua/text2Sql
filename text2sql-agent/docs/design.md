# 设计文档 - text2sql-agent

**创建日期**: 2026-06-04
**版本**: 1.0
**技术栈**: Spring Boot 3.2+, AgentScope 2.0, MyBatis-Plus 3.5+, Qdrant 1.x

## 技术架构

### 整体架构

```
┌─────────────────────────────────────────────────────────────────┐
│                        用户层 (User Layer)                       │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐              │
│  │   REST API  │  │  WebSocket  │  │   MCP协议   │              │
│  └──────┬──────┘  └──────┬──────┘  └──────┬──────┘              │
├─────────┴────────────────┴────────────────┴─────────────────────┤
│                      网关层 (Gateway Layer)                       │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐              │
│  │  认证鉴权   │  │  限流熔断   │  │  日志追踪   │              │
│  └─────────────┘  └─────────────┘  └─────────────┘              │
├─────────────────────────────────────────────────────────────────┤
│                     Agent层 (Agent Layer)                        │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │              AgentScope 2.0 Agent                        │   │
│  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐      │   │
│  │  │ Schema检索  │  │  SQL生成    │  │  SQL执行    │      │   │
│  │  │   Agent     │  │   Agent     │  │   Agent     │      │   │
│  │  └─────────────┘  └─────────────┘  └─────────────┘      │   │
│  │  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐      │   │
│  │  │  技能仓库   │  │  分层记忆   │  │  权限引擎   │      │   │
│  │  └─────────────┘  └─────────────┘  └─────────────┘      │   │
│  └─────────────────────────────────────────────────────────┘   │
├─────────────────────────────────────────────────────────────────┤
│                     服务层 (Service Layer)                       │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐              │
│  │  RAG服务    │  │  SQL服务    │  │  数据源服务 │              │
│  │ (Qdrant)    │  │ (校验/优化) │  │ (动态切换)  │              │
│  └─────────────┘  └─────────────┘  └─────────────┘              │
├─────────────────────────────────────────────────────────────────┤
│                     数据层 (Data Layer)                          │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐              │
│  │   MySQL     │  │   Qdrant    │  │   Redis     │              │
│  │ (业务数据)  │  │ (向量存储)  │  │ (会话缓存)  │              │
│  └─────────────┘  └─────────────┘  └─────────────┘              │
└─────────────────────────────────────────────────────────────────┘
```

### 系统分层

| 层次 | 职责 | 技术组件 |
|------|------|----------|
| 用户层 | 接收用户请求，返回结果 | Spring MVC, WebSocket |
| 网关层 | 认证、限流、日志 | Spring Security, Sentinel |
| Agent层 | 核心业务逻辑，SQL生成 | AgentScope 2.0, 子Agent |
| 服务层 | 基础服务，数据处理 | MyBatis-Plus, Qdrant Client |
| 数据层 | 数据持久化 | MySQL, Qdrant, Redis |

## 模块设计

### 模块 1: Schema检索Agent

**职责**: 基于用户自然语言，检索相关数据库Schema

**接口定义**:
```java
public interface SchemaRetrievalAgent {
    /**
     * 检索相关Schema
     * @param query 用户自然语言查询
     * @param dataSourceId 数据源ID
     * @return 相关表结构列表
     */
    List<TableSchema> retrieve(String query, Long dataSourceId);
    
    /**
     * Query改写
     * @param originalQuery 原始查询
     * @return 改写后的查询列表
     */
    List<String> rewriteQuery(String originalQuery);
}
```

**关键逻辑**:
1. Query改写：LLM扩展同义词、意图澄清
2. 多路召回：向量检索 + 关键词检索 + 字段名匹配
3. 结果融合：RRF算法合并排序
4. 兜底策略：降低阈值重试、返回常用表

### 模块 2: SQL生成Agent

**职责**: 基于Schema和用户查询，生成SQL语句

**接口定义**:
```java
public interface SqlGenerationAgent {
    /**
     * 生成SQL
     * @param query 用户查询
     * @param schemas 相关表结构
     * @return 生成的SQL
     */
    String generate(String query, List<TableSchema> schemas);
    
    /**
     * SQL纠错
     * @param sql 原始SQL
     * @param error 错误信息
     * @return 修复后的SQL
     */
    String fix(String sql, String error);
}
```

**关键逻辑**:
1. Prompt构建：Schema + 用户查询 + 示例
2. LLM调用：生成SQL候选
3. 语法校验：正则匹配 + SQL解析器
4. 自动纠错：最多2轮修复循环

### 模块 3: SQL执行Agent

**职责**: 安全执行SQL并返回结果

**接口定义**:
```java
public interface SqlExecutionAgent {
    /**
     * 执行SQL
     * @param sql SQL语句
     * @param dataSourceId 数据源ID
     * @return 查询结果
     */
    QueryResult execute(String sql, Long dataSourceId);
    
    /**
     * SQL安全检查
     * @param sql SQL语句
     * @return 是否安全
     */
    boolean safetyCheck(String sql);
}
```

**关键逻辑**:
1. 安全检查：只读模式、危险操作拦截
2. 超时控制：防止慢查询
3. 分页处理：大数据集分页返回
4. 结果格式化：JSON结构化输出

### 模块 4: RAG服务

**职责**: 管理Schema向量化和检索

**接口定义**:
```java
public interface RagService {
    /**
     * 向量化Schema
     * @param tableSchema 表结构
     */
    void indexSchema(TableSchema tableSchema);
    
    /**
     * 检索相似Schema
     * @param query 查询文本
     * @param topK 返回数量
     * @return 相似表结构列表
     */
    List<TableSchema> search(String query, int topK);
    
     /**
     * 混合检索
     * @param query 查询文本
     * @param topK 返回数量
     * @return 融合后的结果
     */
    List<TableSchema> hybridSearch(String query, int topK);
}
```

**关键逻辑**:
1. 文本Embedding：DashScope/OpenAI Embedding
2. 向量存储：Qdrant存储和索引
3. 混合检索：向量 + 关键词双路召回
4. 结果重排序：RRF融合算法

## 数据流程

### 核心查询流程

```
用户输入: "查询员工的部门名称"
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 1. Query改写                                            │
│    原始查询 → LLM扩展 → 多个候选查询                     │
│    "查询员工的部门名称"                                   │
│    → "查询员工姓名和所属部门名称"                         │
│    → "employees表和departments表关联查询"                 │
└─────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 2. Schema检索                                           │
│    候选查询 → Embedding → Qdrant向量检索                  │
│                      → 关键词检索                        │
│                      → RRF融合排序                        │
│    → 返回: employees(id,name,department_id),             │
│            departments(id,name)                          │
└─────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 3. SQL生成                                              │
│    用户查询 + Schema → LLM Prompt → SQL生成              │
│    → SELECT e.name, d.name                               │
│      FROM employees e                                    │
│      JOIN departments d ON e.department_id = d.id        │
└─────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 4. SQL校验                                              │
│    SQL → 语法检查 → 安全检查 → 通过?                     │
│    ┌─ 不通过 → 错误修复(最多2轮) → 重新校验              │
│    └─ 通过 → 继续执行                                    │
└─────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 5. SQL执行                                              │
│    SQL → 数据源连接 → 执行查询 → 返回结果                │
│    → [{name: "张三", dept: "研发部"}, ...]                │
└─────────────────────────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────────────────────────┐
│ 6. 结果返回                                             │
│    结果 → JSON格式化 → 返回用户                          │
│    → {success: true, data: [...], rowCount: 10}          │
└─────────────────────────────────────────────────────────┘
```

## 接口定义

### API接口

| 接口名称 | 方法 | 路径 | 说明 |
|---------|------|------|------|
| 自然语言查询 | POST | /api/v1/query | 核心查询接口 |
| 数据源管理 | CRUD | /api/v1/datasource | 数据源配置 |
| Schema同步 | POST | /api/v1/schema/sync | 同步数据库Schema |
| 查询历史 | GET | /api/v1/history | 查询历史记录 |
| 健康检查 | GET | /api/v1/health | 服务健康状态 |

### 数据传输对象 (DTO)

**查询请求**:
```json
{
  "query": "查询员工的部门名称",
  "dataSourceId": 1,
  "maxRows": 100,
  "timeout": 30
}
```

**查询响应**:
```json
{
  "success": true,
  "sql": "SELECT e.name, d.name FROM employees e JOIN departments d ON e.department_id = d.id",
  "data": [
    {"name": "张三", "department": "研发部"},
    {"name": "李四", "department": "市场部"}
  ],
  "rowCount": 2,
  "executionTime": 125,
  "schemaUsed": ["employees", "departments"]
}
```

## 安全设计

### 认证机制
- JWT Token认证
- OAuth2.0支持
- API Key认证（MCP协议）

### 授权控制
- 基于角色的访问控制（RBAC）
- 数据源级别权限隔离
- 查询权限控制（只读/读写）

### SQL安全
```java
@Component
public class SqlSafetyGuard {
    // 只读模式：禁止INSERT/UPDATE/DELETE/DDL
    private static final List<String> BLOCKED_KEYWORDS = Arrays.asList(
        "INSERT", "UPDATE", "DELETE", "DROP", "ALTER", "CREATE", "TRUNCATE"
    );
    
    // 正则拦截：危险操作模式
    private static final Pattern DANGEROUS_PATTERN = Pattern.compile(
        "(?i)(DROP\\s+TABLE|TRUNCATE\\s+TABLE|ALTER\\s+TABLE)"
    );
    
    // 超时控制：防止慢查询
    private static final int MAX_TIMEOUT_SECONDS = 30;
}
```

## 部署架构

### 开发环境
```
┌─────────────────────────────────────────┐
│           Docker Compose                │
│  ┌─────────┐ ┌─────────┐ ┌─────────┐   │
│  │  MySQL  │ │  Qdrant │ │  Redis  │   │
│  │  8.0    │ │  1.x    │ │  7.x    │   │
│  └─────────┘ └─────────┘ └─────────┘   │
│  ┌─────────────────────────────────┐   │
│  │      text2sql-agent             │   │
│  │      Spring Boot App            │   │
│  └─────────────────────────────────┘   │
└─────────────────────────────────────────┘
```

### 生产环境
```
┌─────────────────────────────────────────┐
│           Kubernetes集群                 │
│  ┌─────────────────────────────────┐   │
│  │      Ingress (Nginx)            │   │
│  └─────────────────────────────────┘   │
│  ┌─────────────────────────────────┐   │
│  │      text2sql-agent (3副本)     │   │
│  └─────────────────────────────────┘   │
│  ┌─────────┐ ┌─────────┐ ┌─────────┐   │
│  │  MySQL  │ │  Qdrant │ │  Redis  │   │
│  │ 主从    │ │ 集群    │ │ 集群    │   │
│  └─────────┘ └─────────┘ └─────────┘   │
└─────────────────────────────────────────┘
```

## 风险与挑战

| 风险 | 影响 | 应对措施 |
|-----|------|---------|
| SQL生成准确性 | 高 | ReAct工作流+自动纠错循环+技能沉淀 |
| 向量检索召回率 | 中 | 多路召回+RRF融合+Query改写 |
| 大表查询性能 | 中 | 分页查询+超时控制+结果缓存 |
| SQL注入风险 | 高 | 只读模式+正则拦截+参数化查询 |
| 多数据源兼容 | 中 | 适配器模式+SQL方言转换 |
