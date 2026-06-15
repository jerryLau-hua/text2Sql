<template>
  <div class="anim-fade-up">
    <div class="grid grid-cols-3 gap-5">
      <!-- 左侧：查询 + 结果 -->
      <div class="col-span-2 space-y-5">
        <!-- 查询输入 -->
        <div class="card">
          <div class="card-body space-y-4">
            <div class="flex items-center gap-3">
              <div class="icon-box icon-green">
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                </svg>
              </div>
              <div>
                <h2 class="text-base font-bold">智能查询</h2>
                <p class="text-xs text-[var(--text-muted)]">输入自然语言，AI 自动生成 SQL</p>
              </div>
            </div>
            
            <textarea
              v-model="queryText"
              rows="3"
              placeholder="请输入查询问题，例如：张三负责哪些项目？"
              class="resize-none !text-[15px] !p-4 !bg-[var(--bg-subtle)] !border-transparent focus:!border-[var(--accent)] focus:!shadow-none"
              @keydown.ctrl.enter="executeQuery"
            ></textarea>
            
            <div class="flex items-center justify-between">
              <div class="flex items-center gap-3">
                <select v-model="selectedDatasourceId" class="!w-52 !text-xs !bg-[var(--bg-subtle)] !border-transparent">
                  <option value="" disabled>选择数据源</option>
                  <option v-for="ds in datasourceStore.datasources" :key="ds.id" :value="ds.id">{{ ds.name }}</option>
                </select>
                <span class="text-[11px] text-[var(--text-muted)] hidden sm:inline">Ctrl + Enter 执行</span>
              </div>
              <button @click="executeQuery" :disabled="!queryText || !selectedDatasourceId || querying" class="btn btn-primary">
                <span v-if="querying" class="spinner"></span>
                <svg v-else class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 19l9 2-9-18-9 18 9-2zm0 0v-8" />
                </svg>
                {{ querying ? '执行中...' : '执行查询' }}
              </button>
            </div>
          </div>
        </div>

        <!-- 结果 -->
        <transition name="page">
          <div v-if="queryResult" class="card anim-fade-up">
            <div class="card-header">
              <div class="flex items-center gap-3">
                <h3 class="text-sm font-bold">查询结果</h3>
                <div class="flex gap-0.5 p-0.5 rounded-lg bg-[var(--bg-subtle)]">
                  <button v-for="tab in tabs" :key="tab.key" @click="activeTab = tab.key"
                    class="px-2.5 py-1 rounded-md text-[11px] font-semibold transition-all duration-150 cursor-pointer"
                    :class="activeTab === tab.key ? 'bg-white shadow-sm' : 'text-[var(--text-muted)] hover:text-[var(--text)]'"
                    :style="activeTab === tab.key ? 'color: var(--text)' : ''"
                  >{{ tab.label }}</button>
                </div>
              </div>
          <div class="flex items-center gap-2 text-[11px]">
            <span class="flex items-center gap-1.5 px-2 py-0.5 rounded-full" :class="queryResult.success ? 'bg-[#ecfdf5] text-[#059669]' : 'bg-[#fef2f2] text-[#dc2626]'">
              <span class="dot" :class="queryResult.success ? 'dot-green' : 'dot-red'"></span>
              {{ queryResult.success ? '成功' : '失败' }}
            </span>
            <span class="text-[var(--text-muted)]">{{ queryResult.rowCount }} 行</span>
            <span class="text-[var(--text-muted)]">{{ queryResult.executionTime }}ms</span>
            <span v-if="queryResult.schemaUsed?.length" class="flex items-center gap-1 px-2 py-0.5 rounded-full bg-[var(--accent-bg)] text-[var(--accent)]">
              <svg class="w-3 h-3" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6h16M4 10h16M4 14h16M4 18h16" />
              </svg>
              {{ queryResult.schemaUsed.join(', ') }}
            </span>
          </div>
            </div>
            <div class="card-body">
              <div v-if="activeTab === 'result'">
                <div v-if="resultData.length" class="table-wrap border border-[var(--border)] rounded-xl overflow-hidden">
                  <table class="table">
                    <thead><tr><th v-for="col in resultColumns" :key="col">{{ col }}</th></tr></thead>
                    <tbody>
                      <tr v-for="(row, idx) in resultData" :key="idx">
                        <td v-for="col in resultColumns" :key="col" class="font-mono text-[13px]">
                          <span v-if="row[col] == null" class="text-[var(--text-muted)] italic">null</span>
                          <span v-else>{{ row[col] }}</span>
                        </td>
                      </tr>
                    </tbody>
                  </table>
                </div>
                <div v-else class="text-center py-12 text-[var(--text-muted)] text-sm">暂无数据</div>
              </div>

              <div v-if="activeTab === 'sql'" class="relative group">
                <pre class="bg-[var(--bg-subtle)] rounded-xl p-4 text-[13px] font-mono overflow-x-auto border border-transparent"><code class="text-[var(--accent)]">{{ queryResult.sql || '-- 无 SQL' }}</code></pre>
                <button v-if="queryResult.sql" @click="copySql" class="absolute top-2 right-2 btn btn-ghost btn-sm opacity-0 group-hover:opacity-100 transition-opacity">复制</button>
              </div>

              <div v-if="activeTab === 'analysis'" class="grid grid-cols-4 gap-3 stagger">
                <div v-for="item in analysisItems" :key="item.label" class="p-3.5 rounded-xl bg-[var(--bg-subtle)]">
                  <div class="text-[11px] text-[var(--text-muted)] font-medium uppercase tracking-wider mb-1">{{ item.label }}</div>
                  <div class="text-lg font-bold" :class="item.color || ''">{{ item.value }}</div>
                </div>
                <div v-if="queryResult.errorMessage" class="col-span-4 p-3.5 rounded-xl bg-[#fef2f2] border border-[#fecaca]">
                  <div class="text-xs text-[#dc2626]">{{ queryResult.errorMessage }}</div>
                </div>
              </div>
            </div>
          </div>
        </transition>
      </div>

      <!-- 右侧：最近查询 -->
      <div class="col-span-1">
        <div class="card sticky top-20">
          <div class="card-header">
            <div class="flex items-center gap-2">
              <div class="icon-box icon-yellow !w-8 !h-8">
                <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                  <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" />
                </svg>
              </div>
              <h3 class="text-sm font-bold">最近查询</h3>
            </div>
          </div>
          <div class="divide-y divide-[var(--border)] max-h-[calc(100vh-200px)] overflow-y-auto">
            <div v-for="item in recentQueries" :key="item.id" 
                 class="flex items-start gap-3 px-4 py-3 hover:bg-[var(--bg-subtle)] transition-colors cursor-pointer group"
                 @click="reuseQuery(item)">
              <div class="w-6 h-6 rounded-md flex items-center justify-center flex-shrink-0 mt-0.5" :class="item.executionStatus === 1 ? 'bg-[#ecfdf5]' : 'bg-[#fef2f2]'">
                <svg v-if="item.executionStatus === 1" class="w-3 h-3 text-[var(--green)]" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7" /></svg>
                <svg v-else class="w-3 h-3 text-[var(--red)]" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M6 18L18 6M6 6l12 12" /></svg>
              </div>
              <div class="min-w-0 flex-1">
                <div class="text-[13px] font-medium truncate group-hover:text-[var(--accent)] transition-colors">{{ item.queryText }}</div>
                <div class="text-[11px] text-[var(--text-muted)] mt-0.5">{{ formatTime(item.createdAt) }}</div>
              </div>
            </div>
            <div v-if="!recentQueries.length" class="py-12 text-center text-[var(--text-muted)] text-sm">暂无记录</div>
          </div>
        </div>
      </div>
    </div>

    <!-- Toast 提示 -->
    <transition name="toast">
      <div v-if="toast.show" 
           class="fixed top-6 right-6 z-50 flex items-center gap-2 px-4 py-3 rounded-xl shadow-lg border"
           :class="toast.type === 'success' ? 'bg-[#ecfdf5] border-[#a7f3d0] text-[#059669]' : 'bg-[#fef2f2] border-[#fecaca] text-[#dc2626]'">
        <svg v-if="toast.type === 'success'" class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7" />
        </svg>
        <svg v-else class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
        </svg>
        <span class="text-sm font-medium">{{ toast.message }}</span>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useDatasourceStore } from '../stores/datasource'
import { queryApi } from '../api/services'

const datasourceStore = useDatasourceStore()
const queryText = ref('')
const selectedDatasourceId = ref('')
const querying = ref(false)
const queryResult = ref(null)
const recentQueries = ref([])
const activeTab = ref('result')
const toast = ref({ show: false, message: '', type: 'success' })

const tabs = [
  { key: 'result', label: '结果' },
  { key: 'sql', label: 'SQL' },
  { key: 'analysis', label: '分析' }
]

const resultColumns = computed(() => {
  if (!queryResult.value?.data?.length) return []
  return Object.keys(queryResult.value.data[0])
})
const resultData = computed(() => queryResult.value?.data || [])

const analysisItems = computed(() => {
  if (!queryResult.value) return []
  const items = [
    { label: '状态', value: queryResult.value.success ? '成功' : '失败', color: queryResult.value.success ? 'text-[var(--green)]' : 'text-[var(--red)]' },
    { label: '行数', value: queryResult.value.rowCount },
    { label: '耗时', value: `${queryResult.value.executionTime}ms` },
    { label: '使用的表', value: queryResult.value.schemaUsed?.length ? queryResult.value.schemaUsed.join(', ') : '-' }
  ]
  return items
})

const formatTime = (time) => {
  if (!time) return ''
  const diff = Date.now() - new Date(time)
  if (diff < 60000) return '刚刚'
  if (diff < 3600000) return `${Math.floor(diff / 60000)} 分钟前`
  if (diff < 86400000) return `${Math.floor(diff / 3600000)} 小时前`
  return new Date(time).toLocaleString('zh-CN')
}

const executeQuery = async () => {
  if (!queryText.value || !selectedDatasourceId.value) return
  querying.value = true
  queryResult.value = null
  try {
    queryResult.value = await queryApi.executeQuery(queryText.value, selectedDatasourceId.value)
    activeTab.value = 'result'
    await fetchRecentQueries()
  } catch (e) {
    queryResult.value = {
      success: false, sql: null, data: [], rowCount: 0, executionTime: 0,
      errorMessage: e.code === 'ECONNABORTED' ? '查询超时，请查看历史记录' : e.message || '查询失败'
    }
  } finally {
    querying.value = false
  }
}

const copySql = () => {
  if (queryResult.value?.sql) {
    navigator.clipboard.writeText(queryResult.value.sql)
    showToast('SQL 已复制到剪贴板', 'success')
  }
}

const showToast = (message, type = 'success') => {
  toast.value = { show: true, message, type }
  setTimeout(() => { toast.value.show = false }, 2000)
}
const reuseQuery = (item) => { queryText.value = item.queryText; if (item.datasourceId) selectedDatasourceId.value = item.datasourceId }

const fetchRecentQueries = async () => {
  try {
    const data = await queryApi.getHistory({ page: 1, size: 5 })
    recentQueries.value = data?.records || []
  } catch (e) { console.error(e) }
}

onMounted(async () => {
  await datasourceStore.fetchDatasources()
  await fetchRecentQueries()
  if (datasourceStore.datasources.length > 0) selectedDatasourceId.value = datasourceStore.datasources[0].id
})
</script>

<style scoped>
.toast-enter-active { 
  animation: slideInRight 0.3s cubic-bezier(0.16, 1, 0.3, 1); 
}
.toast-leave-active { 
  animation: slideInRight 0.2s ease reverse; 
}

@keyframes slideInRight {
  from { 
    opacity: 0; 
    transform: translateX(20px); 
  }
  to { 
    opacity: 1; 
    transform: translateX(0); 
  }
}
</style>
