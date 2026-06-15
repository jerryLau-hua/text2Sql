# 表结构文档 - text2sql-agent

**创建日期**: 2026-06-04
**数据库类型**: MySQL 8.0
**字符集**: utf8mb4
**排序规则**: utf8mb4_unicode_ci

## 表总览

| 表名 | 用途 | 记录数预估 |
|-----|------|-----------|
| sys_user | 系统用户表 | 1万 |
| sys_role | 系统角色表 | 100 |
| sys_user_role | 用户角色关联表 | 1万 |
| datasource_config | 数据源配置表 | 100 |
| table_schema | 表结构元数据表 | 1万 |
| column_schema | 字段结构元数据表 | 10万 |
| query_history | 查询历史表 | 100万 |
| query_template | 查询模板表 | 1000 |
| skill_repository | 技能仓库表 | 1万 |

---

## 表 1: sys_user

**用途**: 存储系统用户信息

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| username | VARCHAR | 50 | NO | - | 用户名，唯一 |
| password | VARCHAR | 255 | NO | - | 密码（BCrypt加密） |
| nickname | VARCHAR | 50 | YES | - | 昵称 |
| email | VARCHAR | 100 | YES | - | 邮箱 |
| phone | VARCHAR | 20 | YES | - | 手机号 |
| avatar | VARCHAR | 255 | YES | - | 头像URL |
| status | TINYINT | - | NO | 1 | 状态：0-禁用，1-正常 |
| last_login_time | DATETIME | - | YES | - | 最后登录时间 |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |
| deleted | TINYINT | - | NO | 0 | 逻辑删除：0-未删除，1-已删除 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| uk_username | 唯一 | username | 用户名唯一索引 |
| idx_email | 普通 | email | 邮箱查询 |
| idx_phone | 普通 | phone | 手机号查询 |
| idx_status | 普通 | status | 状态查询 |

---

## 表 2: sys_role

**用途**: 存储系统角色信息

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| role_name | VARCHAR | 50 | NO | - | 角色名称 |
| role_code | VARCHAR | 50 | NO | - | 角色编码，唯一 |
| description | VARCHAR | 255 | YES | - | 角色描述 |
| status | TINYINT | - | NO | 1 | 状态：0-禁用，1-正常 |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| uk_role_code | 唯一 | role_code | 角色编码唯一索引 |

**数据字典**:

**role_code**:
- `ADMIN`: 管理员，拥有所有权限
- `USER`: 普通用户，只能查询
- `AUDITOR`: 审计员，可查看日志和历史

---

## 表 3: sys_user_role

**用途**: 用户角色关联表

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | - | NO | - | 用户ID |
| role_id | BIGINT | - | NO | - | 角色ID |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| uk_user_role | 唯一 | user_id, role_id | 用户角色唯一索引 |
| idx_role_id | 普通 | role_id | 角色查询 |

**关联关系**:
- 外键：`user_id` → `sys_user.id`
- 外键：`role_id` → `sys_role.id`

---

## 表 4: datasource_config

**用途**: 存储数据源配置信息

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| name | VARCHAR | 100 | NO | - | 数据源名称 |
| db_type | VARCHAR | 20 | NO | - | 数据库类型：MySQL/PostgreSQL/Oracle |
| host | VARCHAR | 255 | NO | - | 数据库主机 |
| port | INT | - | NO | - | 数据库端口 |
| database_name | VARCHAR | 100 | NO | - | 数据库名称 |
| username | VARCHAR | 100 | NO | - | 用户名 |
| password | VARCHAR | 255 | NO | - | 密码（AES加密） |
| jdbc_url | VARCHAR | 500 | YES | - | JDBC连接URL |
| connection_pool_size | INT | - | NO | 10 | 连接池大小 |
| max_wait_time | INT | - | NO | 30 | 最大等待时间（秒） |
| status | TINYINT | - | NO | 1 | 状态：0-禁用，1-正常 |
| description | VARCHAR | 255 | YES | - | 描述 |
| created_by | BIGINT | - | NO | - | 创建人ID |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |
| deleted | TINYINT | - | NO | 0 | 逻辑删除：0-未删除，1-已删除 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| idx_name | 普通 | name | 数据源名称查询 |
| idx_db_type | 普通 | db_type | 数据库类型查询 |
| idx_status | 普通 | status | 状态查询 |
| idx_created_by | 普通 | created_by | 创建人查询 |

**关联关系**:
- 外键：`created_by` → `sys_user.id`

**数据字典**:

**db_type**:
- `MySQL`: MySQL数据库
- `PostgreSQL`: PostgreSQL数据库
- `Oracle`: Oracle数据库
- `SQLServer`: SQL Server数据库

---

## 表 5: table_schema

**用途**: 存储数据库表结构元数据

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| datasource_id | BIGINT | - | NO | - | 数据源ID |
| table_name | VARCHAR | 100 | NO | - | 表名 |
| table_comment | VARCHAR | 500 | YES | - | 表注释 |
| table_type | VARCHAR | 20 | NO | 'TABLE' | 表类型：TABLE/VIEW |
| row_count | BIGINT | - | YES | 0 | 预估行数 |
| schema_description | TEXT | - | YES | - | Schema向量化描述文本 |
| vector_id | VARCHAR | 100 | YES | - | Qdrant向量ID |
| sync_status | TINYINT | - | NO | 1 | 同步状态：0-待同步，1-已同步 |
| last_sync_time | DATETIME | - | YES | - | 最后同步时间 |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| uk_datasource_table | 唯一 | datasource_id, table_name | 数据源表名唯一索引 |
| idx_table_name | 普通 | table_name | 表名查询 |
| idx_sync_status | 普通 | sync_status | 同步状态查询 |
| idx_vector_id | 普通 | vector_id | 向量ID查询 |

**关联关系**:
- 外键：`datasource_id` → `datasource_config.id`

---

## 表 6: column_schema

**用途**: 存储字段结构元数据

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| table_schema_id | BIGINT | - | NO | - | 表结构ID |
| column_name | VARCHAR | 100 | NO | - | 字段名 |
| column_type | VARCHAR | 50 | NO | - | 字段类型 |
| column_length | INT | - | YES | - | 字段长度 |
| column_precision | INT | - | YES | - | 精度 |
| column_scale | INT | - | YES | - | 小数位数 |
| is_nullable | TINYINT | - | NO | 1 | 是否可空：0-否，1-是 |
| is_primary_key | TINYINT | - | NO | 0 | 是否主键：0-否，1-是 |
| is_foreign_key | TINYINT | - | NO | 0 | 是否外键：0-否，1-是 |
| foreign_key_table | VARCHAR | 100 | YES | - | 外键关联表 |
| foreign_key_column | VARCHAR | 100 | YES | - | 外键关联字段 |
| default_value | VARCHAR | 255 | YES | - | 默认值 |
| column_comment | VARCHAR | 500 | YES | - | 字段注释 |
| column_description | TEXT | - | YES | - | 字段向量化描述文本 |
| vector_id | VARCHAR | 100 | YES | - | Qdrant向量ID |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| idx_table_schema_id | 普通 | table_schema_id | 表结构ID查询 |
| idx_column_name | 普通 | column_name | 字段名查询 |
| idx_is_primary_key | 普通 | is_primary_key | 主键查询 |
| idx_is_foreign_key | 普通 | is_foreign_key | 外键查询 |
| idx_vector_id | 普通 | vector_id | 向量ID查询 |

**关联关系**:
- 外键：`table_schema_id` → `table_schema.id`

---

## 表 7: query_history

**用途**: 存储查询历史记录

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | - | NO | - | 用户ID |
| datasource_id | BIGINT | - | NO | - | 数据源ID |
| query_text | TEXT | - | NO | - | 用户自然语言查询 |
| generated_sql | TEXT | - | YES | - | 生成的SQL |
| execution_status | TINYINT | - | NO | 0 | 执行状态：0-待执行，1-成功，2-失败 |
| error_message | TEXT | - | YES | - | 错误信息 |
| result_row_count | INT | - | YES | 0 | 结果行数 |
| execution_time | INT | - | YES | 0 | 执行时间（毫秒） |
| schema_used | TEXT | - | YES | - | 使用的表结构（JSON） |
| retry_count | INT | - | NO | 0 | 重试次数 |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| idx_user_id | 普通 | user_id | 用户查询 |
| idx_datasource_id | 普通 | datasource_id | 数据源查询 |
| idx_execution_status | 普通 | execution_status | 执行状态查询 |
| idx_created_at | 普通 | created_at | 时间范围查询 |

**关联关系**:
- 外键：`user_id` → `sys_user.id`
- 外键：`datasource_id` → `datasource_config.id`

**数据字典**:

**execution_status**:
- `0`: 待执行
- `1`: 执行成功
- `2`: 执行失败
- `3`: 执行超时

---

## 表 8: query_template

**用途**: 存储查询模板

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| name | VARCHAR | 100 | NO | - | 模板名称 |
| description | VARCHAR | 500 | YES | - | 模板描述 |
| query_text | TEXT | - | NO | - | 查询模板文本 |
| sql_template | TEXT | - | YES | - | SQL模板 |
| datasource_id | BIGINT | - | YES | - | 适用数据源ID |
| category | VARCHAR | 50 | YES | - | 分类 |
| tags | VARCHAR | 255 | YES | - | 标签（JSON数组） |
| usage_count | INT | - | NO | 0 | 使用次数 |
| is_public | TINYINT | - | NO | 1 | 是否公开：0-私有，1-公开 |
| created_by | BIGINT | - | NO | - | 创建人ID |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |
| deleted | TINYINT | - | NO | 0 | 逻辑删除：0-未删除，1-已删除 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| idx_name | 普通 | name | 模板名称查询 |
| idx_category | 普通 | category | 分类查询 |
| idx_created_by | 普通 | created_by | 创建人查询 |
| idx_is_public | 普通 | is_public | 公开状态查询 |

**关联关系**:
- 外键：`datasource_id` → `datasource_config.id`
- 外键：`created_by` → `sys_user.id`

---

## 表 9: skill_repository

**用途**: 存储Agent技能（SQL生成模式）

**字段定义**:

| 字段名 | 类型 | 长度 | 允许空 | 默认值 | 说明 |
|-------|------|------|--------|--------|------|
| id | BIGINT | - | NO | AUTO_INCREMENT | 主键 |
| skill_name | VARCHAR | 100 | NO | - | 技能名称 |
| skill_type | VARCHAR | 50 | NO | - | 技能类型：SQL_PATTERN/QUERY_REWRITE/SCHEMA_MAPPING |
| description | VARCHAR | 500 | YES | - | 技能描述 |
| skill_content | TEXT | - | NO | - | 技能内容（Markdown格式） |
| datasource_id | BIGINT | - | YES | - | 适用数据源ID |
| success_count | INT | - | NO | 0 | 成功次数 |
| failure_count | INT | - | NO | 0 | 失败次数 |
| success_rate | DECIMAL | 5,2 | NO | 0.00 | 成功率 |
| vector_id | VARCHAR | 100 | YES | - | Qdrant向量ID |
| status | TINYINT | - | NO | 1 | 状态：0-禁用，1-启用 |
| created_by | BIGINT | - | NO | - | 创建人ID |
| created_at | DATETIME | - | NO | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | - | NO | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

**索引设计**:

| 索引名 | 类型 | 字段 | 说明 |
|-------|------|------|------|
| PRIMARY | 主键 | id | - |
| idx_skill_name | 普通 | skill_name | 技能名称查询 |
| idx_skill_type | 普通 | skill_type | 技能类型查询 |
| idx_datasource_id | 普通 | datasource_id | 数据源查询 |
| idx_success_rate | 普通 | success_rate | 成功率排序 |
| idx_vector_id | 普通 | vector_id | 向量ID查询 |
| idx_status | 普通 | status | 状态查询 |

**关联关系**:
- 外键：`datasource_id` → `datasource_config.id`
- 外键：`created_by` → `sys_user.id`

**数据字典**:

**skill_type**:
- `SQL_PATTERN`: SQL生成模式，记录成功的SQL生成案例
- `QUERY_REWRITE`: Query改写模式，记录有效的查询改写规则
- `SCHEMA_MAPPING`: Schema映射模式，记录表字段的业务含义

---

## 数据字典

### 枚举值汇总

**status (通用状态)**:
- `0`: 禁用/待执行
- `1`: 正常/已同步/成功

**deleted (逻辑删除)**:
- `0`: 未删除
- `1`: 已删除

**execution_status (执行状态)**:
- `0`: 待执行
- `1`: 执行成功
- `2`: 执行失败
- `3`: 执行超时

**db_type (数据库类型)**:
- `MySQL`: MySQL数据库
- `PostgreSQL`: PostgreSQL数据库
- `Oracle`: Oracle数据库
- `SQLServer`: SQL Server数据库

**skill_type (技能类型)**:
- `SQL_PATTERN`: SQL生成模式
- `QUERY_REWRITE`: Query改写模式
- `SCHEMA_MAPPING`: Schema映射模式

## 迁移历史

| 版本 | 日期 | 变更说明 |
|-----|------|---------|
| 1.0 | 2026-06-04 | 初始版本，包含用户、数据源、Schema、查询历史、技能仓库等核心表 |
