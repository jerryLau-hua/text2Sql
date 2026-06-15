# Text2SQL Agent - 主模块

Text2SQL Agent 的核心后端服务。

## 功能

- 自然语言转 SQL
- RAG 检索增强
- 技能沉淀
- 用户认证 (JWT)
- 数据源管理

## 技术栈

- Java 17 + Spring Boot 3.2
- MyBatis-Plus
- AgentScope
- DashScope SDK
- Qdrant Client

## 项目结构

```
src/main/java/com/text2sql/agent/
├── controller/          # REST API
│   ├── AuthController       # 认证
│   ├── QueryController      # 查询
│   ├── DatasourceController # 数据源
│   ├── SchemaController     # Schema
│   └── SkillController      # 技能
├── service/             # 业务逻辑
│   ├── ReactQueryService    # ReAct 查询
│   ├── SqlExecutionService  # SQL 执行
│   └── Skill沉淀Service     # 技能管理
├── rag/                 # RAG 检索
│   └── RagService           # 向量检索
├── safety/              # SQL 安全
│   └── SqlSafetyGuard       # 安全检查
├── entity/              # 实体类
├── mapper/              # MyBatis
├── dto/                 # 数据传输
├── config/              # 配置类
└── util/                # 工具类
```

## API 接口

### 认证 `/api/v1/auth`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /login | 登录 |
| GET | /me | 当前用户 |

### 查询 `/api/v1/query`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /react | 执行查询 |
| GET | /history | 查询历史 |
| GET | /history/{id} | 历史详情 |

### 数据源 `/api/v1/datasource`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | / | 列表 |
| GET | /{id} | 详情 |
| POST | / | 创建 |
| PUT | /{id} | 更新 |
| DELETE | /{id} | 删除 |
| POST | /{id}/test | 测试连接 |

### Schema `/api/v1/schema`

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /sync/{id} | 同步 |
| GET | /tables/{id} | 表列表 |
| GET | /columns/{id} | 字段列表 |

### 技能 `/api/v1/skill`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | / | 列表 |
| GET | /{id} | 详情 |
| DELETE | /{id} | 删除 |

## 配置

### 环境变量

```bash
DASHSCOPE_API_KEY=your-api-key     # 必需
MYSQL_PASSWORD=your-password       # 必需
JWT_SECRET=your-jwt-secret         # 必需
QDRANT_HOST=localhost              # 可选
```

### 配置文件

```bash
# 复制模板
cp src/main/resources/application-dev.yml.template src/main/resources/application-dev.yml
```

## 启动

```bash
mvn spring-boot:run
```

端口：`8080`
