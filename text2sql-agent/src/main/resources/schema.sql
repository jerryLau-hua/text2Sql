-- Text2SQL Agent 数据库初始化脚本
-- 字符集: utf8mb4

/*!40101 SET NAMES utf8mb4 */;
/*!40101 SET CHARACTER SET utf8mb4 */;
/*!40101 SET collation_connection = utf8mb4_unicode_ci */;

USE text2sql_agent;

-- 系统用户表
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码（BCrypt加密）',
    nickname VARCHAR(50) COMMENT '昵称',
    email VARCHAR(100) COMMENT '邮箱',
    phone VARCHAR(20) COMMENT '手机号',
    avatar VARCHAR(255) COMMENT '头像URL',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    last_login_time DATETIME COMMENT '最后登录时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_email (email),
    INDEX idx_phone (phone),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统用户表';

-- 系统角色表
CREATE TABLE IF NOT EXISTS sys_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    role_name VARCHAR(50) NOT NULL COMMENT '角色名称',
    role_code VARCHAR(50) NOT NULL UNIQUE COMMENT '角色编码',
    description VARCHAR(255) COMMENT '角色描述',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统角色表';

-- 用户角色关联表
CREATE TABLE IF NOT EXISTS sys_user_role (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    UNIQUE KEY uk_user_role (user_id, role_id),
    INDEX idx_role_id (role_id),
    FOREIGN KEY (user_id) REFERENCES sys_user(id),
    FOREIGN KEY (role_id) REFERENCES sys_role(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关联表';

-- 数据源配置表
CREATE TABLE IF NOT EXISTS datasource_config (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(100) NOT NULL COMMENT '数据源名称',
    db_type VARCHAR(20) NOT NULL COMMENT '数据库类型：MySQL/PostgreSQL/Oracle',
    host VARCHAR(255) NOT NULL COMMENT '数据库主机',
    port INT NOT NULL COMMENT '数据库端口',
    database_name VARCHAR(100) NOT NULL COMMENT '数据库名称',
    username VARCHAR(100) NOT NULL COMMENT '用户名',
    password VARCHAR(255) NOT NULL COMMENT '密码（AES加密）',
    jdbc_url VARCHAR(500) COMMENT 'JDBC连接URL',
    connection_pool_size INT NOT NULL DEFAULT 10 COMMENT '连接池大小',
    max_wait_time INT NOT NULL DEFAULT 30 COMMENT '最大等待时间（秒）',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-正常',
    description VARCHAR(255) COMMENT '描述',
    created_by BIGINT NOT NULL COMMENT '创建人ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_name (name),
    INDEX idx_db_type (db_type),
    INDEX idx_status (status),
    INDEX idx_created_by (created_by)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据源配置表';

-- 表结构元数据表
CREATE TABLE IF NOT EXISTS table_schema (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    datasource_id BIGINT NOT NULL COMMENT '数据源ID',
    table_name VARCHAR(100) NOT NULL COMMENT '表名',
    table_comment VARCHAR(500) COMMENT '表注释',
    table_type VARCHAR(20) NOT NULL DEFAULT 'TABLE' COMMENT '表类型：TABLE/VIEW',
    row_count BIGINT DEFAULT 0 COMMENT '预估行数',
    schema_description TEXT COMMENT 'Schema向量化描述文本',
    vector_id VARCHAR(100) COMMENT 'Qdrant向量ID',
    sync_status TINYINT NOT NULL DEFAULT 1 COMMENT '同步状态：0-待同步，1-已同步',
    last_sync_time DATETIME COMMENT '最后同步时间',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    UNIQUE KEY uk_datasource_table (datasource_id, table_name),
    INDEX idx_table_name (table_name),
    INDEX idx_sync_status (sync_status),
    INDEX idx_vector_id (vector_id),
    FOREIGN KEY (datasource_id) REFERENCES datasource_config(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='表结构元数据表';

-- 字段结构元数据表
CREATE TABLE IF NOT EXISTS column_schema (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    table_schema_id BIGINT NOT NULL COMMENT '表结构ID',
    column_name VARCHAR(100) NOT NULL COMMENT '字段名',
    column_type VARCHAR(50) NOT NULL COMMENT '字段类型',
    column_length INT COMMENT '字段长度',
    column_precision INT COMMENT '精度',
    column_scale INT COMMENT '小数位数',
    is_nullable TINYINT NOT NULL DEFAULT 1 COMMENT '是否可空：0-否，1-是',
    is_primary_key TINYINT NOT NULL DEFAULT 0 COMMENT '是否主键：0-否，1-是',
    is_foreign_key TINYINT NOT NULL DEFAULT 0 COMMENT '是否外键：0-否，1-是',
    foreign_key_table VARCHAR(100) COMMENT '外键关联表',
    foreign_key_column VARCHAR(100) COMMENT '外键关联字段',
    default_value VARCHAR(255) COMMENT '默认值',
    column_comment VARCHAR(500) COMMENT '字段注释',
    column_description TEXT COMMENT '字段向量化描述文本',
    vector_id VARCHAR(100) COMMENT 'Qdrant向量ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_table_schema_id (table_schema_id),
    INDEX idx_column_name (column_name),
    INDEX idx_is_primary_key (is_primary_key),
    INDEX idx_is_foreign_key (is_foreign_key),
    INDEX idx_vector_id (vector_id),
    FOREIGN KEY (table_schema_id) REFERENCES table_schema(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='字段结构元数据表';

-- 查询历史表
CREATE TABLE IF NOT EXISTS query_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    datasource_id BIGINT NOT NULL COMMENT '数据源ID',
    query_text TEXT NOT NULL COMMENT '用户自然语言查询',
    generated_sql TEXT COMMENT '生成的SQL',
    execution_status TINYINT NOT NULL DEFAULT 0 COMMENT '执行状态：0-待执行，1-成功，2-失败，3-超时',
    error_message TEXT COMMENT '错误信息',
    result_row_count INT DEFAULT 0 COMMENT '结果行数',
    execution_time INT DEFAULT 0 COMMENT '执行时间（毫秒）',
    schema_used TEXT COMMENT '使用的表结构（JSON）',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '重试次数',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id (user_id),
    INDEX idx_datasource_id (datasource_id),
    INDEX idx_execution_status (execution_status),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (user_id) REFERENCES sys_user(id),
    FOREIGN KEY (datasource_id) REFERENCES datasource_config(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='查询历史表';

-- 查询模板表
CREATE TABLE IF NOT EXISTS query_template (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    name VARCHAR(100) NOT NULL COMMENT '模板名称',
    description VARCHAR(500) COMMENT '模板描述',
    query_text TEXT NOT NULL COMMENT '查询模板文本',
    sql_template TEXT COMMENT 'SQL模板',
    datasource_id BIGINT COMMENT '适用数据源ID',
    category VARCHAR(50) COMMENT '分类',
    tags VARCHAR(255) COMMENT '标签（JSON数组）',
    usage_count INT NOT NULL DEFAULT 0 COMMENT '使用次数',
    is_public TINYINT NOT NULL DEFAULT 1 COMMENT '是否公开：0-私有，1-公开',
    created_by BIGINT NOT NULL COMMENT '创建人ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0-未删除，1-已删除',
    INDEX idx_name (name),
    INDEX idx_category (category),
    INDEX idx_created_by (created_by),
    INDEX idx_is_public (is_public),
    FOREIGN KEY (datasource_id) REFERENCES datasource_config(id),
    FOREIGN KEY (created_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='查询模板表';

-- 技能仓库表
CREATE TABLE IF NOT EXISTS skill_repository (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    skill_name VARCHAR(100) NOT NULL COMMENT '技能名称',
    skill_type VARCHAR(50) NOT NULL COMMENT '技能类型：SQL_PATTERN/QUERY_REWRITE/SCHEMA_MAPPING',
    description VARCHAR(500) COMMENT '技能描述',
    query TEXT COMMENT '用户原始查询',
    generated_sql TEXT COMMENT '生成的SQL',
    skill_content TEXT NOT NULL COMMENT '技能内容（Markdown格式）',
    datasource_id BIGINT COMMENT '适用数据源ID',
    success_count INT NOT NULL DEFAULT 0 COMMENT '成功次数',
    failure_count INT NOT NULL DEFAULT 0 COMMENT '失败次数',
    success_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '成功率',
    vector_id VARCHAR(100) COMMENT 'Qdrant向量ID',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：0-禁用，1-启用',
    created_by BIGINT NOT NULL COMMENT '创建人ID',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    INDEX idx_skill_name (skill_name),
    INDEX idx_skill_type (skill_type),
    INDEX idx_datasource_id (datasource_id),
    INDEX idx_success_rate (success_rate),
    INDEX idx_vector_id (vector_id),
    INDEX idx_status (status),
    FOREIGN KEY (datasource_id) REFERENCES datasource_config(id),
    FOREIGN KEY (created_by) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='技能仓库表';

-- 插入默认角色
INSERT INTO sys_role (role_name, role_code, description) VALUES
('管理员', 'ADMIN', '拥有所有权限'),
('普通用户', 'USER', '只能查询'),
('审计员', 'AUDITOR', '可查看日志和历史');

-- 插入默认管理员用户（密码：admin123，SHA-256加盐哈希）
INSERT INTO sys_user (username, password, nickname, status) VALUES
('admin', 'b5NgLYVuCdu3P5zuQCJ7r0v6/Ma+09fQJSDVRbe/y42neFqHsHuy1xmreDyBsRlj', '系统管理员', 1);

-- 为管理员分配角色
INSERT INTO sys_user_role (user_id, role_id) VALUES
(1, 1);
