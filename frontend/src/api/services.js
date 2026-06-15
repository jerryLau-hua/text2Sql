import api from './index'

// 查询相关 API
export const queryApi = {
  // 执行 ReAct 查询
  executeQuery(query, datasourceId) {
    return api.post('/query/react', { query, datasourceId })
  },
  
  // 获取查询历史
  getHistory(params) {
    return api.get('/query/history', { params })
  },
  
  // 获取查询详情
  getQueryDetail(id) {
    return api.get(`/query/history/${id}`)
  }
}

// 数据源相关 API
export const datasourceApi = {
  // 获取所有数据源
  list() {
    return api.get('/datasource')
  },
  
  // 获取数据源详情
  get(id) {
    return api.get(`/datasource/${id}`)
  },
  
  // 创建数据源
  create(data) {
    return api.post('/datasource', data)
  },
  
  // 更新数据源
  update(id, data) {
    return api.put(`/datasource/${id}`, data)
  },
  
  // 删除数据源
  delete(id) {
    return api.delete(`/datasource/${id}`)
  },
  
  // 测试连接
  testConnection(id) {
    return api.post(`/datasource/${id}/test`)
  }
}

// Schema 相关 API
export const schemaApi = {
  // 同步 Schema
  sync(datasourceId) {
    return api.post(`/schema/sync/${datasourceId}`)
  },
  
  // 获取表列表
  getTables(datasourceId) {
    return api.get(`/schema/tables/${datasourceId}`)
  },
  
  // 获取表详情
  getTableDetail(tableId) {
    return api.get(`/schema/tables/detail/${tableId}`)
  },
  
  // 获取字段列表
  getColumns(tableId) {
    return api.get(`/schema/columns/${tableId}`)
  }
}

// 技能相关 API
export const skillApi = {
  // 获取技能列表
  list(params) {
    return api.get('/skill', { params })
  },
  
  // 获取技能详情
  get(id) {
    return api.get(`/skill/${id}`)
  },
  
  // 删除技能
  delete(id) {
    return api.delete(`/skill/${id}`)
  }
}
