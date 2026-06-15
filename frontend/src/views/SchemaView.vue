<template>
  <div class="anim-fade-up">
    <div class="grid grid-cols-12 gap-5">
      <!-- 左侧 -->
      <div class="col-span-4">
        <div class="card sticky top-20">
          <div class="card-header">
            <div class="flex items-center gap-3">
              <div class="icon-box icon-green">
                <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6h16M4 10h16M4 14h16M4 18h16" /></svg>
              </div>
              <h2 class="text-sm font-bold">表列表</h2>
            </div>
          </div>
          <div class="card-body space-y-3">
            <select v-model="selectedDatasourceId" @change="onDatasourceChange" class="!text-xs">
              <option value="" disabled>选择数据源</option>
              <option v-for="ds in datasourceStore.datasources" :key="ds.id" :value="ds.id">{{ ds.name }}</option>
            </select>
            <div v-if="loadingTables" class="flex justify-center py-8"><span class="spinner"></span></div>
            <div v-else-if="tables.length" class="space-y-0.5 max-h-[500px] overflow-y-auto">
              <button v-for="table in tables" :key="table.id" @click="selectTable(table)"
                class="w-full flex items-center gap-2 px-2.5 py-2 rounded-lg text-xs transition-all duration-150 cursor-pointer text-left"
                :class="selectedTable?.id === table.id ? 'bg-[var(--accent-bg)] text-[var(--accent)] font-semibold' : 'text-[var(--text-secondary)] hover:bg-[var(--bg-subtle)] hover:text-[var(--text)]'">
                <svg class="w-3.5 h-3.5 flex-shrink-0 opacity-50" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M3 10h18M3 14h18m-9-4v8m-7 0h14a2 2 0 002-2V8a2 2 0 00-2-2H5a2 2 0 00-2 2v8a2 2 0 002 2z" /></svg>
                <span class="truncate font-mono">{{ table.tableName }}</span>
              </button>
            </div>
            <div v-else class="py-8 text-center text-[var(--text-muted)] text-xs">暂无表</div>
          </div>
        </div>
      </div>

      <!-- 右侧 -->
      <div class="col-span-8">
        <div class="card">
          <div class="card-header">
            <h2 class="text-sm font-bold">表结构</h2>
            <button @click="syncSchema" :disabled="!selectedDatasourceId || syncing" class="btn btn-primary btn-sm">
              <svg class="w-3.5 h-3.5" :class="{ 'animate-spin': syncing }" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15" /></svg>
              {{ syncing ? '同步中...' : '同步' }}
            </button>
          </div>
          <div class="card-body">
            <div v-if="selectedTable" class="space-y-4 anim-fade-up">
              <div class="grid grid-cols-2 gap-3 stagger">
                <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                  <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">表名</div>
                  <div class="font-mono font-semibold text-[var(--accent)] text-sm">{{ selectedTable.tableName }}</div>
                </div>
                <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                  <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">类型</div>
                  <div class="text-sm">{{ selectedTable.tableType }}</div>
                </div>
              </div>

              <div class="table-wrap border border-[var(--border)] rounded-xl overflow-hidden">
                <table class="table">
                  <thead><tr><th style="width: 140px">字段</th><th style="width: 100px">类型</th><th style="width: 60px">可空</th><th style="width: 60px">主键</th><th style="width: 160px">外键</th><th>注释</th></tr></thead>
                  <tbody>
                    <tr v-for="col in columns" :key="col.id">
                      <td class="table-cell-mono text-[var(--accent)]">{{ col.columnName }}</td>
                      <td><span class="tag tag-blue">{{ col.columnType }}{{ col.columnLength ? `(${col.columnLength})` : '' }}</span></td>
                      <td><span class="tag" :class="col.isNullable ? 'tag-green' : 'tag-red'">{{ col.isNullable ? '✓' : '✗' }}</span></td>
                      <td><span v-if="col.isPrimaryKey" class="tag tag-yellow">PK</span></td>
                      <td class="table-cell-mono">{{ col.isForeignKey ? `${col.foreignKeyTable}.${col.foreignKeyColumn}` : '-' }}</td>
                      <td class="table-cell-muted">{{ col.columnComment || '-' }}</td>
                    </tr>
                  </tbody>
                </table>
              </div>
            </div>
            <div v-else class="py-20 text-center text-[var(--text-muted)] text-sm">选择左侧表查看详情</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useDatasourceStore } from '../stores/datasource'
import { schemaApi } from '../api/services'

const datasourceStore = useDatasourceStore()
const selectedDatasourceId = ref('')
const selectedTable = ref(null)
const tables = ref([])
const columns = ref([])
const loadingTables = ref(false)
const syncing = ref(false)

const onDatasourceChange = async () => {
  selectedTable.value = null; columns.value = []
  if (!selectedDatasourceId.value) return
  loadingTables.value = true
  try { tables.value = await schemaApi.getTables(selectedDatasourceId.value) || [] } finally { loadingTables.value = false }
}

const selectTable = async (table) => {
  selectedTable.value = table
  try { columns.value = await schemaApi.getColumns(table.id) || [] } catch (e) { console.error(e) }
}

const syncSchema = async () => {
  if (!selectedDatasourceId.value) return
  syncing.value = true
  try { await schemaApi.sync(selectedDatasourceId.value); await onDatasourceChange() } finally { syncing.value = false }
}

onMounted(() => datasourceStore.fetchDatasources())
</script>
