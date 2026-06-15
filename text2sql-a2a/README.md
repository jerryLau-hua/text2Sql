# Text2SQL Agent - A2A 模块

A2A (Agent-to-Agent) 协议实现，支持 Agent 间通信。

## 功能

- A2A 协议标准接口
- Agent Card 暴露
- 任务管理
- 流式响应 (SSE)
- 调用主模块 API

## 架构

```
A2A Client → A2A Agent → 主模块 API → 数据库
```

## 接口

### Agent Card

```bash
GET /.well-known/agent-card.json
```

### 发送任务

```bash
POST /a2a

{
  "jsonrpc": "2.0",
  "id": "1",
  "method": "tasks/send",
  "params": {
    "message": {
      "role": "user",
      "parts": [{"type": "text", "text": "查询所有员工"}]
    }
  }
}
```

### 流式任务

```bash
POST /a2a/stream

# SSE 响应
data: {"state":"submitted"}
data: {"state":"completed","messages":[...]}
```

## 配置

```yaml
# application.yml
server:
  port: 8081

text2sql:
  api:
    url: http://localhost:8080/text2sql/api/v1
```

## 启动

```bash
# 确保主模块已启动
mvn spring-boot:run
```

端口：`8081`

## 集成示例

### Python

```python
import requests

response = requests.post(
    "http://localhost:8081/a2a",
    json={
        "jsonrpc": "2.0",
        "id": "1",
        "method": "tasks/send",
        "params": {
            "message": {
                "role": "user",
                "parts": [{"type": "text", "text": "查询员工信息"}]
            }
        }
    }
)

result = response.json()
print(result["result"]["messages"][0]["parts"][0]["text"])
```

### JavaScript

```javascript
const response = await fetch('http://localhost:8081/a2a', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify({
    jsonrpc: '2.0',
    id: '1',
    method: 'tasks/send',
    params: {
      message: {
        role: 'user',
        parts: [{ type: 'text', text: '查询员工信息' }]
      }
    }
  })
})

const result = await response.json()
console.log(result.result.messages[0].parts[0].text)
```
