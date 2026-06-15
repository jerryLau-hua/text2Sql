# Text2SQL Agent

<p align="center">
  <strong>基于 AI 的智能 SQL 查询系统</strong>
</p>

<p align="center">
  将自然语言转换为 SQL · RAG 检索增强 · A2A 协议支持
</p>

---

## 简介

Text2SQL Agent 是一个企业级的自然语言转 SQL 系统。用户只需用中文描述查询需求，系统自动理解意图、生成 SQL、执行查询并返回结果。

### 核心能力

- **自然语言查询** - 中文描述直接转换为 SQL
- **RAG 检索增强** - 向量检索相关表结构，提高准确率
- **技能沉淀** - 成功的 SQL 模式自动记忆复用
- **多数据源** - 支持 MySQL、PostgreSQL 等多种数据库
- **A2A 协议** - 支持 Agent 间通信协作

## 架构

```
┌─────────────────────────────────────────────────────────────────────┐
│                            Frontend                                  │
│                     Vue 3 + Tailwind CSS                            │
│                     http://localhost:3001                            │
└───────────────────────────┬─────────────────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────────────────┐
│                        text2sql-agent                                │
│                     Spring Boot + AgentScope                         │
│                     http://localhost:8080                            │
│                                                                      │
│  ┌────────────┐  ┌────────────┐  ┌────────────┐  ┌────────────┐   │
│  │   Auth     │  │    RAG     │  │    LLM     │  │   SQL      │   │
│  │   JWT      │  │  Qdrant    │  │ DashScope  │  │  Execute   │   │
│  └────────────┘  └────────────┘  └────────────┘  └────────────┘   │
│        │              │              │              │               │
│        ▼              ▼              ▼              ▼               │
│  ┌────────────┐  ┌────────────┐  ┌────────────┐  ┌────────────┐   │
│  │   MySQL    │  │   Qdrant   │  │    API     │  │   MySQL    │   │
│  │  (Meta)    │  │  (Vector)  │  │   (LLM)    │  │ (User DB)  │   │
│  └────────────┘  └────────────┘  └────────────┘  └────────────┘   │
└───────────────────────────┬─────────────────────────────────────────┘
                            │
┌───────────────────────────▼─────────────────────────────────────────┐
│                        text2sql-a2a                                  │
│                     A2A Protocol Server                              │
│                     http://localhost:8081                            │
└─────────────────────────────────────────────────────────────────────┘
```

## 技术栈

| 层级 | 技术 |
|------|------|
| **前端** | Vue 3, Vite, Tailwind CSS, Pinia, Axios |
| **后端** | Java 17, Spring Boot 3.2, MyBatis-Plus |
| **AI** | AgentScope, DashScope (通义千问) |
| **向量库** | Qdrant |
| **数据库** | MySQL 8.0 |
| **认证** | JWT, SHA-256 |

## 快速开始

### 环境要求

- Java 17+
- Node.js 18+
- MySQL 8.0+
- Qdrant (可用 Docker 启动)

### 1. 启动 Qdrant

```bash
docker run -d -p 6333:6333 qdrant/qdrant
```

### 2. 配置环境变量

```bash
cp text2sql-agent/.env.example .env

# 编辑 .env，填入以下必需配置：
# DASHSCOPE_API_KEY=your-api-key
# MYSQL_PASSWORD=your-password
# JWT_SECRET=your-jwt-secret
```

### 3. 初始化数据库

```bash
mysql -u root -p -e "CREATE DATABASE text2sql_agent CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
mysql -u root -p text2sql_agent < text2sql-agent/src/main/resources/schema.sql
```

### 4. 启动后端

```bash
cd text2sql-agent
mvn spring-boot:run
```

### 5. 启动前端

```bash
cd frontend
npm install
npm run dev
```

### 6. 访问系统

打开浏览器访问 http://localhost:3001

- 用户名：`admin`
- 密码：`admin123`

## 功能模块

### 智能查询

输入自然语言，AI 自动生成 SQL 并执行：

```
用户输入：张三负责哪些项目？
AI 输出：
  SQL: SELECT p.* FROM projects p JOIN employees e ON p.lead_id = e.employee_id WHERE e.name = '张三'
  结果: 2 条记录
```

### 数据源管理

支持配置多个数据库连接：

- MySQL / PostgreSQL / Oracle / SQL Server
- 连接测试
- 密码加密存储

### Schema 浏览

查看数据库表结构：

- 表列表
- 字段详情（类型、主键、外键）
- Schema 同步

### 查询历史

- 历史记录查询
- SQL 复用
- 执行统计

### 技能管理

SQL 模式自动沉淀：

- 成功率统计
- 语义匹配复用
- 技能库管理

## API 文档

### 认证

```bash
# 登录
POST /text2sql/api/v1/auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "admin123"
}

# 响应
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "userId": 1,
  "username": "admin"
}
```

### 查询

```bash
# 执行查询
POST /text2sql/api/v1/query/react
Authorization: Bearer <token>
Content-Type: application/json

{
  "query": "张三负责哪些项目？",
  "datasourceId": 1
}

# 查询历史
GET /text2sql/api/v1/query/history?page=1&size=20
Authorization: Bearer <token>
```

### 数据源

```bash
# 列表
GET /text2sql/api/v1/datasource
Authorization: Bearer <token>

# 创建
POST /text2sql/api/v1/datasource
Authorization: Bearer <token>

# 测试连接
POST /text2sql/api/v1/datasource/{id}/test
Authorization: Bearer <token>
```

### A2A 协议

```bash
# Agent Card
GET http://localhost:8081/.well-known/agent-card.json

# 发送任务
POST http://localhost:8081/a2a
Content-Type: application/json

{
  "jsonrpc": "2.0",
  "id": "1",
  "method": "tasks/send",
  "params": {
    "message": {
      "role": "user",
      "parts": [{"type": "text", "text": "张三负责哪些项目？"}]
    }
  }
}
```

## 安全特性

| 特性 | 说明 |
|------|------|
| JWT 认证 | Token 过期机制 |
| 密码加密 | SHA-256 加盐哈希 |
| SQL 注入防护 | 关键词检测 + 语法分析 |
| 敏感字段脱敏 | 密码、预算等自动脱敏 |
| RBAC 权限 | 管理员/普通用户角色 |
| CORS 限制 | 白名单域名 |

## 配置说明

### 环境变量

| 变量 | 必需 | 说明 |
|------|------|------|
| `DASHSCOPE_API_KEY` | 是 | 阿里云 DashScope API Key |
| `MYSQL_PASSWORD` | 是 | MySQL 密码 |
| `JWT_SECRET` | 是 | JWT 签名密钥（至少256位） |
| `QDRANT_HOST` | 否 | Qdrant 地址（默认 localhost） |

### 配置文件

```bash
# 复制模板
cp text2sql-agent/src/main/resources/application-dev.yml.template \
   text2sql-agent/src/main/resources/application-dev.yml

# 编辑配置
vi text2sql-agent/src/main/resources/application-dev.yml
```

## 项目结构

```
text2sql/
├── frontend/                    # 前端项目
│   ├── src/
│   │   ├── views/              # 页面组件
│   │   ├── components/         # 公共组件
│   │   ├── api/                # API 服务
│   │   ├── stores/             # Pinia 状态
│   │   └── router/             # 路由配置
│   └── package.json
│
├── text2sql-agent/              # 主后端模块
│   ├── src/main/java/
│   │   ├── controller/         # REST 控制器
│   │   ├── service/            # 业务服务
│   │   ├── entity/             # 实体类
│   │   ├── mapper/             # MyBatis Mapper
│   │   ├── rag/                # RAG 检索
│   │   ├── safety/             # SQL 安全
│   │   └── tools/              # Agent 工具
│   └── src/main/resources/
│       ├── application.yml     # 主配置
│       ├── application-dev.yml.template  # 配置模板
│       ├── schema.sql          # 数据库初始化
│       └── .env.example        # 环境变量模板
│
├── text2sql-a2a/                # A2A 协议模块
│   └── src/main/java/
│       ├── controller/         # A2A 接口
│       ├── service/            # A2A 服务
│       └── model/              # 协议模型
│
├── .gitignore
└── README.md                   # 本文件
```

## 常见问题

### Qdrant 连接失败

```bash
# 检查 Qdrant 是否运行
curl http://localhost:6333/collections

# 如果未运行，使用 Docker 启动
docker run -d -p 6333:6333 qdrant/qdrant
```

### LLM 调用失败

检查 API Key 是否正确：
```bash
echo $DASHSCOPE_API_KEY
```

### 数据库连接失败

检查 MySQL 服务和密码：
```bash
mysql -u root -p -e "SELECT 1"
```

### 前端无法访问后端

检查后端是否启动：
```bash
curl http://localhost:8080/text2sql/actuator/health
```

## 贡献指南

1. Fork 项目
2. 创建功能分支 (`git checkout -b feature/xxx`)
3. 提交更改 (`git commit -m 'Add xxx'`)
4. 推送分支 (`git push origin feature/xxx`)
5. 创建 Pull Request

## 许可证

MIT License
