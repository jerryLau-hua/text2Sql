# 需求文档 - text2sql-agent

**创建日期**: 2026-06-04
**项目名称**: text2sql-agent
**技术栈**: Spring Boot, AgentScope 2.0, MyBatis-Plus, Qdrant

## 需求背景

本项目旨在开发一个智能Text2SQL Agent，将用户自然语言描述转换为具体的SQL查询语句并执行返回结果。系统需要支持多种数据库类型和可配置的数据库schema，为企业提供便捷的数据查询接口。

## 技术可行性分析

### 1. AgentScope框架可行性

**可行性评估：✅ 高度可行**

AgentScope是阿里巴巴开源的AI Agent开发框架，Java版本（agentscope-java）基于JDK 17+，与Spring Boot生态天然兼容。**推荐使用2.0版本**，从"构建Agent"工具包升级为"在生产中运行Agent"的完整平台。

**2.0核心优势：**
- **Harness工程化**：技能仓库、分层记忆、子Agent、计划模式，适合复杂text2sql任务
- **内置RAG集成**：支持Simple、百炼知识库、Dify、HayStack、RAGFlow，无需自建RAG
- **会话持久化**：MySQL/Redis会话管理，支持多用户并发查询
- **三态权限引擎**：allow/approve/deny，SQL安全防护更完善
- **事件流内置**：实时流式返回SQL生成过程和执行结果
- **中间件架构**：5阶段中间件，灵活扩展Schema检索、SQL校验等逻辑

**text2sql场景价值：**
| 2.0特性 | text2sql应用 |
|---------|--------------|
| 技能仓库 | SQL生成模式沉淀，越用越准 |
| 分层记忆 | 业务知识+表关系+历史查询 |
| 子Agent | Schema检索/SQL生成/执行分离 |
| RAG集成 | 直接使用Qdrant向量检索 |
| 权限引擎 | 只读模式+危险SQL拦截 |
| 会话管理 | 多用户并发查询支持 |

**集成方式：**
```xml
<!-- AgentScope 2.0核心 -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope</artifactId>
    <version>2.0.0</version>
</dependency>

<!-- RAG集成（Simple向量检索） -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-rag-simple</artifactId>
    <version>2.0.0</version>
</dependency>

<!-- MySQL会话持久化 -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-session-mysql</artifactId>
    <version>2.0.0</version>
</dependency>
```

### 2. Spring Boot集成可行性

**可行性评估：✅ 完全可行**

Spring Boot作为成熟的企业级框架，与AgentScope Java版本完美集成：

**集成优势：**
- **自动配置**：Spring Boot自动配置机制简化AgentScope集成
- **依赖注入**：天然支持Agent、工具、服务的依赖注入
- **配置管理**：通过application.yml统一管理Agent配置
- **REST API**：轻松暴露text2sql服务为RESTful API
- **监控集成**：与Spring Boot Actuator集成，提供健康检查和监控

**技术架构：**
```
Spring Boot Application
├── Controller Layer (REST API)
├── Service Layer (业务逻辑)
├── Agent Layer (AgentScope 2.0 Agent)
│   ├── Harness工程层
│   │   ├── 技能仓库（SQL模式沉淀）
│   │   ├── 分层记忆（业务知识+历史）
│   │   └── 子Agent管理
│   ├── RAG集成层
│   │   ├── Schema向量检索（Qdrant）
│   │   └── 业务知识检索
│   ├── 权限控制层
│   │   ├── 三态权限引擎
│   │   └── HITL人工确认
│   └── 会话管理层
│       ├── MySQL/Redis持久化
│       └── 多用户并发支持
├── Data Access Layer (MyBatis-Plus)
└── Configuration (数据源、Agent配置)
```

### 3. MyBatis-Plus集成可行性

**可行性评估：✅ 完全可行**

MyBatis-Plus作为MyBatis的增强工具，提供便捷的数据库操作：

**核心价值：**
- **多数据源支持**：支持动态数据源切换，适配不同数据库类型
- **Schema管理**：通过实体类定义数据库结构，支持动态schema加载
- **SQL执行**：提供安全的SQL执行接口，支持只读模式
- **代码生成**：自动生成数据库访问层代码

**实现方案：**
- 使用MyBatis-Plus的动态数据源功能支持多种数据库
- 通过信息_schema查询获取数据库结构信息
- 实现安全的SQL执行器，限制危险操作

### 4. Text2SQL技术实现可行性

**可行性评估：✅ 技术成熟**

基于当前主流的Text2SQL实现方案：

**技术路线：**
1. **Schema RAG**：动态抽取数据库表结构，构建向量知识库
2. **混合检索**：向量相似度 + 关键词匹配，精准定位相关表
3. **SQL生成**：基于LLM和检索到的schema生成SQL
4. **SQL验证**：执行前验证SQL语法和安全性
5. **结果返回**：格式化查询结果并返回

**Schema RAG详细流程：**

**阶段一：Schema向量化（离线）**
```
数据库表结构 → 提取元数据 → 文本描述 → Embedding → 存储到Qdrant

提取内容：
- 表名、表注释
- 字段名、字段类型、字段注释
- 主键、外键关系
- 索引信息

文本描述示例：
"employees表：员工信息表，包含id(主键)、name(员工姓名)、department_id(外键关联departments表)、salary(薪资)"
"departments表：部门信息表，包含id(主键)、name(部门名称)、manager_id(经理ID)"
```

**阶段二：用户查询（在线）**
```
用户自然语言 → Embedding → 向量相似度检索 → 召回相关Schema → LLM生成SQL

示例流程：
用户问题："查询员工的部门名称"
↓
Embedding转换：[0.15, 0.38, ...]
↓
向量检索：找到employees和departments表（相似度最高）
↓
召回Schema：
- employees表：id, name, department_id, salary
- departments表：id, name, manager_id
↓
LLM生成SQL：
SELECT e.name, d.name 
FROM employees e 
JOIN departments d ON e.department_id = d.id
```

**关键技术组件：**
- **LLM模型**：支持Qwen、GPT-4、DeepSeek等主流模型
- **向量数据库**：Qdrant存储schema向量（高性能、低延迟、内存优化）
- **Embedding**：DashScope或OpenAI Embedding服务

**RAG优化策略：**

**1. Query改写（处理模糊描述）**

用户输入模糊时，通过LLM进行查询改写和扩展：

```
原始查询："看看员工情况"
↓
LLM改写：
- 扩展1："查询员工基本信息（姓名、部门、职位）"
- 扩展2："查询员工薪资统计"
- 扩展3："查询员工部门分布"
↓
多路召回：分别检索，合并结果
```

**改写策略：**
- **同义词扩展**：员工→职员、人员；薪资→工资、薪酬
- **意图澄清**：模糊描述→具体查询意图
- **上下文补充**：结合历史对话补充缺失信息
- **问题拆解**：复杂问题拆分为多个简单子查询

**2. 召回失败处理**

当检索不到相关Schema时的兜底策略：

```
召回失败处理流程：
1. 降低相似度阈值重试（0.8 → 0.6 → 0.4）
2. 关键词回退检索（BM25全文搜索）
3. 返回常用表摘要（Top 10热门表）
4. 交互式澄清（向用户询问更多信息）
5. 返回错误提示和建议
```

**交互式澄清示例：**
```
用户："查一下数据"
系统："请问您想查询哪方面的数据？
      - 员工信息（employees表）
      - 部门信息（departments表）
      - 订单信息（orders表）
      - 产品信息（products表）"
```

**3. 提升召回率策略**

**多路召回机制：**
```
用户查询
├── 向量召回：语义相似度检索（Qdrant）
├── 关键词召回：BM25全文检索
├── 字段名召回：精确匹配表名/字段名
└── 热度召回：常用表优先
↓
结果融合：RRF（Reciprocal Rank Fusion）算法
↓
Top-K相关Schema
```

**Schema描述优化：**
```
优化前："users表"
优化后："users表：用户信息表，存储系统用户的基本信息，
        包含用户ID(id)、用户名(username)、邮箱(email)、
        手机号(phone)、创建时间(created_at)，
        常用于查询用户列表、用户详情、用户统计"
```

**混合检索配置：**
```yaml
rag:
  retrieval:
    # 向量检索权重
    vector-weight: 0.7
    # 关键词检索权重
    keyword-weight: 0.3
    # 相似度阈值
    similarity-threshold: 0.6
    # 返回结果数
    top-k: 5
    # 是否启用重排序
    rerank-enabled: true
```

### 5. Qdrant向量数据库选型

**选型决策：✅ 选择Qdrant作为默认向量存储**

相比ElasticSearch，Qdrant在text2sql场景中具有显著优势：

**性能对比：**
| 指标 | Qdrant | ElasticSearch |
|------|--------|---------------|
| 向量搜索延迟 | **最低** | 一般 |
| 索引速度（10M向量） | **32分钟** | 5.5小时 |
| 内存效率 | **高（支持量化，减少97%内存）** | 一般 |
| 部署复杂度 | **简单（单二进制文件）** | 中等（JVM依赖） |

**Qdrant核心优势：**
1. **高性能检索**：Rust编写，专为向量搜索优化，满足Schema检索的低延迟要求
2. **混合搜索**：支持密集向量+稀疏向量，兼顾语义和关键词匹配
3. **内存优化**：内置量化技术，适合大规模schema存储
4. **Spring Boot集成**：提供Java客户端，与Spring Boot应用无缝集成
5. **部署灵活**：支持Docker、云、混合云等多种部署方式

**集成方式：**
```xml
<dependency>
    <groupId>io.qdrant</groupId>
    <artifactId>qdrant-client</artifactId>
    <version>1.7.0</version>
</dependency>
```

**配置示例：**
```yaml
qdrant:
  host: localhost
  port: 6333
  collection-name: text2sql-schema
  vector-size: 1536  # 根据embedding模型调整
```

### 6. 开源项目技术借鉴

基于GitHub热门text2sql项目分析，提取可借鉴的关键技术：

**架构设计借鉴（hexinfo/dat）：**
```
可插拔SPI架构设计
├── dat-core：核心引擎
├── dat-adapters：数据库适配器（MySQL、PostgreSQL、Oracle）
├── dat-llms：LLM适配器（Qwen、GPT、DeepSeek）
├── dat-embedders：Embedding适配器
└── dat-stores：向量存储适配器（Qdrant、Milvus、PGVector）
```

**借鉴价值：**
- 模块化设计，便于扩展新的数据库、LLM、向量存储
- 统一接口规范，降低耦合度
- 配置驱动，支持热切换

**RAG实现借鉴（qifan777/data-agent-tutorial）：**
```
双重RAG架构
├── 结构化知识：关系图谱（表关联关系）
│   └── 存储：PostgreSQL + pgvector
└── 非结构化知识：业务知识库
    ├── 业务词汇向量化
    └── QA问答对向量化
```

**借鉴价值：**
- 结合结构化和非结构化知识，提升召回准确性
- 关系图谱帮助理解表间关联
- 业务知识库支持领域术语理解

**Query改写借鉴（kang-yang77/Text2Sql）：**
```
ReAct工作流
任务规划 → Schema检索 → SQL草拟 → 语法校验 → 错误修复 → 执行返回
                                    ↑                    ↓
                                    └── 最多2轮修复循环 ──┘
```

**借鉴价值：**
- 自动纠错机制，提升SQL生成成功率
- 最多2轮修复，平衡准确性和性能
- 正则拦截+只读锁，保障安全性

**召回失败借鉴（多个项目）：**
```
召回失败处理策略
├── 1. 降低相似度阈值重试（0.8 → 0.6 → 0.4）
├── 2. 关键词回退检索（BM25全文搜索）
├── 3. 返回常用表摘要（Top 10热门表）
├── 4. HITL人工确认（高风险场景拦截）
└── 5. 交互式澄清（向用户询问更多信息）
```

**借鉴价值：**
- 多级降级策略，避免系统不可用
- 人机协同，提升复杂场景处理能力
- 交互式澄清，改善用户体验

**安全防护借鉴（kang-yang77/Text2Sql）：**
```java
// 安全防护机制
public class SqlSafetyGuard {
    // 1. 只读锁：禁止INSERT/UPDATE/DELETE/DDL
    @ReadOnlyMode
    public String executeSql(String sql) { ... }
    
    // 2. 正则拦截：拦截危险操作
    @SqlPattern(block = "DROP|TRUNCATE|ALTER|GRANT|REVOKE")
    public String validateSql(String sql) { ... }
    
    // 3. 超时控制：防止慢查询
    @Timeout(seconds = 30)
    public ResultSet execute(String sql) { ... }
}
```

**借鉴价值：**
- 多层安全防护，保障数据库安全
- 声明式注解，代码简洁清晰
- 超时控制，防止资源耗尽

**AgentScope 2.0特性借鉴：**
```
AgentScope 2.0 生产级特性
├── Harness工程化
│   ├── 技能仓库：SQL生成模式沉淀为Markdown技能
│   ├── 分层记忆：对话历史 + 业务知识 + 事实日志
│   ├── 子Agent：Schema检索/SQL生成/执行分离
│   └── 计划模式：复杂查询先规划再执行
├── RAG集成
│   ├── Simple：基础向量检索（Qdrant）
│   ├── 百炼知识库：阿里云知识库
│   └── Dify/HayStack/RAGFlow：第三方RAG
├── 会话管理
│   ├── MySQL Session：持久化会话
│   └── Redis Session：缓存会话
└── 权限系统
    ├── 三态权限引擎：allow/approve/deny
    └── HITL：人工确认敏感操作
```

**借鉴价值：**
- 内置RAG集成，无需自建向量检索
- 技能仓库支持SQL模式沉淀，越用越准
- 会话持久化支持多用户并发
- 权限引擎提供细粒度安全控制

**本项目技术实现方案：**

| 模块 | 借鉴来源 | 实现方案 |
|------|----------|----------|
| 架构设计 | hexinfo/dat | 可插拔SPI架构，支持多数据库/LLM/向量存储 |
| Schema处理 | kang-yang77/Text2Sql | 动态抽取+语义建模混合方案 |
| RAG检索 | AgentScope 2.0 + qifan777 | 内置RAG集成+双重RAG（结构化+非结构化） |
| Query改写 | AgentScope 2.0 + kang-yang77 | 计划模式+ReAct工作流+自动纠错循环 |
| 召回失败 | AgentScope 2.0 + 多个项目 | 多级降级+HITL权限引擎+交互式澄清 |
| 安全防护 | AgentScope 2.0 + kang-yang77 | 三态权限引擎+只读锁+正则拦截+超时控制 |
| 会话管理 | AgentScope 2.0 | MySQL/Redis会话持久化，支持多用户并发 |
| 技能沉淀 | AgentScope 2.0 | Git/MySQL技能仓库，SQL模式自动沉淀 |

### 7. 风险评估与应对策略

**主要风险：**
1. **SQL生成准确性**：复杂查询可能生成错误SQL
2. **性能瓶颈**：大表查询可能影响系统性能
3. **安全风险**：SQL注入和危险操作风险

**应对策略：**
1. **SQL验证机制**：生成后进行语法检查和安全评估
2. **查询优化**：添加查询超时和结果集限制
3. **安全防护**：实现只读模式、危险操作拦截、权限控制

### 8. 技术栈版本建议

| 组件 | 推荐版本 | 说明 |
|------|----------|------|
| Spring Boot | 3.2+ | 支持JDK 17+，与AgentScope兼容 |
| AgentScope Java | **2.0.0** | 生产级Agent平台，支持RAG/会话/权限 |
| MyBatis-Plus | 3.5+ | 支持动态数据源 |
| JDK | 17+ | AgentScope要求 |
| Qdrant | 1.x | 高性能向量数据库，用于Schema RAG |
| MySQL/PostgreSQL | 8.x/15+ | 主流数据库支持 |

**AgentScope 2.0 组件选择：**
```xml
<!-- 核心依赖 -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope</artifactId>
    <version>2.0.0</version>
</dependency>

<!-- RAG集成（根据需求选择） -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-rag-simple</artifactId>  <!-- 简单向量检索 -->
    <version>2.0.0</version>
</dependency>

<!-- 会话持久化（根据需求选择） -->
<dependency>
    <groupId>io.agentscope</groupId>
    <artifactId>agentscope-session-mysql</artifactId>  <!-- MySQL持久化 -->
    <version>2.0.0</version>
</dependency>

<!-- 可选：其他RAG集成 -->
<!-- <artifactId>agentscope-rag-bailian</artifactId> -->  <!-- 阿里云百炼 -->
<!-- <artifactId>agentscope-rag-dify</artifactId> -->     <!-- Dify -->
<!-- <artifactId>agentscope-rag-haystack</artifactId> --> <!-- HayStack -->
```

### 9. 开发工作量评估

**预计开发周期：4-6周**

| 阶段 | 工作内容 | 预计时间 |
|------|----------|----------|
| 第1周 | 项目搭建、基础框架集成 | 1周 |
| 第2周 | Schema RAG实现 | 1周 |
| 第3周 | SQL生成与验证 | 1周 |
| 第4周 | 多数据源支持、安全防护 | 1周 |
| 第5-6周 | 测试、优化、文档完善 | 1-2周 |

## 功能需求

### 核心功能

1. **自然语言转SQL功能**
   - 功能描述：将用户自然语言描述转换为SQL查询语句
   - 用户故事：作为数据分析师，我希望用自然语言描述查询需求，以便快速获取数据而无需编写SQL
   - 验收标准：
     - [ ] 支持中文自然语言输入
     - [ ] 准确理解查询意图（SELECT、WHERE、JOIN、GROUP BY等）
     - [ ] 生成符合数据库语法的SQL语句
     - [ ] 支持复杂查询（多表连接、子查询、聚合函数）

2. **SQL执行与结果返回功能**
   - 功能描述：执行生成的SQL并返回格式化结果
   - 用户故事：作为业务人员，我希望看到清晰的查询结果表格，以便快速理解数据
   - 验收标准：
     - [ ] 安全执行SQL（只读模式）
     - [ ] 返回结构化数据（JSON格式）
     - [ ] 支持分页查询（大数据集）
     - [ ] 提供查询执行时间和行数统计

3. **数据库配置管理功能**
   - 功能描述：支持多种数据库类型和schema的可配置
   - 用户故事：作为系统管理员，我希望灵活配置数据库连接，以便支持不同业务系统的查询
   - 验收标准：
     - [ ] 支持MySQL、PostgreSQL、Oracle等主流数据库
     - [ ] 动态数据源切换
     - [ ] Schema自动发现与缓存
     - [ ] 数据库连接池管理

4. **Schema智能检索功能**
   - 功能描述：基于用户问题智能检索相关数据库表结构
   - 用户故事：作为Agent，我需要理解数据库结构，以便生成准确的SQL
   - 验收标准：
     - [ ] 自动抽取表名、字段名、注释
     - [ ] 向量化存储schema信息
     - [ ] 基于问题相似度检索相关表
     - [ ] 支持schema版本管理

### 次要功能

1. **查询历史管理**
   - 保存查询历史记录
   - 支持查询重用和修改
   - 提供查询模板功能

2. **SQL优化建议**
   - 分析生成的SQL性能
   - 提供索引建议
   - 识别潜在性能问题

3. **多轮对话支持**
   - 支持基于前序查询的追问
   - 上下文理解能力
   - 查询结果解释功能

4. **安全与权限控制**
   - 用户认证与授权
   - 查询权限控制
   - 敏感数据脱敏

## 非功能需求

### 性能需求
- **响应时间**：简单查询 < 3秒，复杂查询 < 10秒
- **并发支持**：支持50+并发用户查询
- **吞吐量**：单实例支持1000+ QPS
- **资源占用**：内存占用 < 2GB，CPU利用率 < 70%

### 安全需求
- **认证方式**：JWT Token认证，支持OAuth2.0
- **数据加密**：传输层HTTPS加密，存储层敏感数据加密
- **SQL安全**：只读模式，危险操作拦截，SQL注入防护
- **访问控制**：基于角色的访问控制（RBAC）

### 可靠性需求
- **可用性**：99.9%系统可用性
- **容错性**：优雅降级，部分功能失败不影响核心服务
- **数据一致性**：查询结果准确一致
- **监控告警**：完善的监控和告警机制

### 可维护性需求
- **代码规范**：遵循阿里巴巴Java开发规范
- **文档要求**：完整的API文档、部署文档、用户手册
- **日志规范**：结构化日志，支持日志级别动态调整
- **配置管理**：外部化配置，支持热更新

### 可扩展性需求
- **模块化设计**：松耦合架构，便于功能扩展
- **插件机制**：支持自定义工具和模型插件
- **多模型支持**：便于接入新的LLM模型
- **多数据源**：易于添加新的数据库类型支持

## 验收标准

### 功能验收
1. 能够准确将自然语言转换为正确的SQL
2. 支持至少3种主流数据库（MySQL、PostgreSQL、Oracle）
3. 查询结果准确，支持分页和格式化
4. 提供完整的查询历史和优化建议

### 性能验收
1. 简单查询平均响应时间 < 3秒
2. 支持50并发用户无性能下降
3. 系统资源占用在合理范围内

### 安全验收
1. 通过安全扫描，无高危漏洞
2. 实现完整的认证授权机制
3. SQL执行安全，无注入风险

## 附录

### 相关文档链接
- AgentScope官方文档：https://agentscope.io
- MyBatis-Plus文档：https://baomidou.com
- Spring Boot文档：https://spring.io/projects/spring-boot
- Qdrant文档：https://qdrant.tech/documentation/

### 参考资料
- Text2SQL技术论文：TKDE2025 "Next-Generation Database Interfaces"
- 开源项目参考：eosphoros-ai/Awesome-Text2SQL
- 企业级实现案例：kang-yang77/Text2Sql

### 术语表
| 术语 | 说明 |
|------|------|
| Text2SQL | 自然语言转SQL技术 |
| Schema RAG | 数据库结构检索增强生成 |
| ReAct | 推理-行动循环范式 |
| LLM | 大语言模型 |
| Embedding | 向量化表示 |
| Qdrant | 高性能向量数据库，用于存储和检索向量化数据 |
