# Text2SQL Agent - 前端

Text2SQL Agent 的 Web 前端界面。

## 功能

- 智能查询 - 自然语言输入
- 数据源管理 - 数据库配置
- Schema 浏览 - 表结构查看
- 查询历史 - 历史记录
- 技能管理 - SQL 模式

## 技术栈

- Vue 3 + Composition API
- Vite 5
- Tailwind CSS 3
- Pinia
- Axios

## 项目结构

```
src/
├── api/
│   ├── index.js        # Axios 配置
│   └── services.js     # API 服务
├── components/
│   └── Pagination.vue  # 分页组件
├── router/
│   └── index.js        # 路由
├── stores/
│   └── datasource.js   # 状态管理
├── views/
│   ├── LoginView.vue       # 登录
│   ├── QueryView.vue       # 查询
│   ├── DatasourceView.vue  # 数据源
│   ├── SchemaView.vue      # Schema
│   ├── HistoryView.vue     # 历史
│   ├── SkillView.vue       # 技能
│   └── NotFoundView.vue    # 404
├── App.vue             # 主布局
├── main.js             # 入口
└── style.css           # 样式
```

## 启动

```bash
npm install
npm run dev
```

端口：`http://localhost:3001`

## 页面说明

### 登录页
独立全屏登录，支持用户名密码认证。

### 智能查询
- 查询输入框
- 数据源选择
- 结果表格
- SQL 展示
- 最近查询

### 数据源管理
- 数据源列表
- 新增/编辑/删除
- 测试连接

### Schema 浏览
- 数据源选择
- 表列表
- 字段详情

### 查询历史
- 分页列表
- 搜索过滤
- 详情弹窗

### 技能管理
- 技能列表
- 成功率显示
- 技能详情
