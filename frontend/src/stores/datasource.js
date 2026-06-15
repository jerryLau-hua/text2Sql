import { defineStore } from 'pinia'
import { ref } from 'vue'
import { datasourceApi } from '../api/services'

export const useDatasourceStore = defineStore('datasource', () => {
  const datasources = ref([])
  const currentDatasource = ref(null)
  const loading = ref(false)

  // 获取数据源列表
  async function fetchDatasources() {
    loading.value = true
    try {
      const data = await datasourceApi.list()
      datasources.value = data
    } finally {
      loading.value = false
    }
  }

  // 设置当前数据源
  function setCurrentDatasource(datasource) {
    currentDatasource.value = datasource
  }

  // 创建数据源
  async function createDatasource(data) {
    const result = await datasourceApi.create(data)
    await fetchDatasources()
    return result
  }

  // 更新数据源
  async function updateDatasource(id, data) {
    const result = await datasourceApi.update(id, data)
    await fetchDatasources()
    return result
  }

  // 删除数据源
  async function deleteDatasource(id) {
    await datasourceApi.delete(id)
    await fetchDatasources()
  }

  // 测试连接
  async function testConnection(id) {
    return await datasourceApi.testConnection(id)
  }

  return {
    datasources,
    currentDatasource,
    loading,
    fetchDatasources,
    setCurrentDatasource,
    createDatasource,
    updateDatasource,
    deleteDatasource,
    testConnection
  }
})
