<template>
  <div class="space-y-5 anim-fade-up">
    <div class="card">
      <div class="card-header">
        <div class="flex items-center gap-3">
          <div class="icon-box icon-yellow">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" /></svg>
          </div>
          <h2 class="text-base font-bold">查询历史</h2>
        </div>
        <div class="flex gap-2">
          <input v-model="keyword" placeholder="搜索..." class="!w-48 !text-xs" @keyup.enter="fetchHistory" />
          <button @click="fetchHistory" class="btn btn-secondary btn-sm">搜索</button>
        </div>
      </div>
      <div class="table-wrap">
        <table class="table">
          <thead><tr><th style="width: 60px">ID</th><th>查询内容</th><th style="width: 80px">状态</th><th style="width: 70px">行数</th><th style="width: 80px">耗时</th><th style="width: 120px">时间</th><th style="width: 100px">操作</th></tr></thead>
          <tbody class="stagger">
            <tr v-for="item in historyData" :key="item.id" class="group">
              <td class="table-cell-mono">{{ item.id }}</td>
              <td class="table-cell-truncate">{{ item.queryText }}</td>
              <td>
                <span class="tag" :class="item.executionStatus === 1 ? 'tag-green' : 'tag-red'">
                  <span class="dot" :class="item.executionStatus === 1 ? 'dot-green' : 'dot-red'"></span>
                  {{ item.executionStatus === 1 ? '成功' : '失败' }}
                </span>
              </td>
              <td class="table-cell-mono">{{ item.resultRowCount ?? '-' }}</td>
              <td class="table-cell-mono">{{ item.executionTime ? `${item.executionTime}ms` : '-' }}</td>
              <td class="table-cell-muted">{{ formatTime(item.createdAt) }}</td>
              <td>
                <div class="flex gap-0.5 opacity-0 group-hover:opacity-100 transition-opacity">
                  <button @click="viewDetail(item)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px]">详情</button>
                  <button @click="reuseQuery(item)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px] !text-[var(--accent)]">复用</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!historyData.length" class="py-12 text-center text-[var(--text-muted)] text-sm">暂无记录</div>
      </div>
      <div v-if="pagination.total > 0" class="card-footer">
        <Pagination
          v-model:current="pagination.current"
          v-model:pageSize="pagination.pageSize"
          :total="pagination.total"
          @change="fetchHistory"
        />
      </div>
    </div>

    <transition name="page">
      <div v-if="showDetail" class="modal-bg" @click.self="showDetail = false">
        <div class="modal" style="max-width: 560px;">
          <div class="modal-header"><h3 class="text-base font-bold">查询详情</h3></div>
          <div class="modal-body space-y-3">
            <div class="grid grid-cols-2 gap-2.5 stagger">
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">状态</div>
                <div :class="currentRecord?.executionStatus === 1 ? 'text-[var(--green)]' : 'text-[var(--red)]'" class="font-semibold">
                  {{ currentRecord?.executionStatus === 1 ? '成功' : '失败' }}
                </div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">行数</div>
                <div class="font-semibold">{{ currentRecord?.resultRowCount ?? '-' }}</div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">耗时</div>
                <div class="font-semibold font-mono">{{ currentRecord?.executionTime ? `${currentRecord.executionTime}ms` : '-' }}</div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">时间</div>
                <div class="text-xs">{{ formatTime(currentRecord?.createdAt) }}</div>
              </div>
            </div>
            <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
              <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-2">查询内容</div>
              <div class="text-sm leading-relaxed">{{ currentRecord?.queryText }}</div>
            </div>
            <div v-if="currentRecord?.generatedSql" class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
              <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-2">生成的 SQL</div>
              <pre class="text-xs font-mono text-[var(--accent)] bg-[var(--bg-subtle)] rounded-lg p-3 overflow-x-auto"><code>{{ currentRecord.generatedSql }}</code></pre>
            </div>
            <div v-if="currentRecord?.errorMessage" class="p-3 rounded-xl bg-[#fef2f2] border border-[#fecaca]">
              <div class="text-[10px] text-[#dc2626] font-medium uppercase tracking-widest mb-2">错误信息</div>
              <div class="text-xs text-[#dc2626]">{{ currentRecord.errorMessage }}</div>
            </div>
          </div>
          <div class="modal-footer"><button @click="showDetail = false" class="btn btn-secondary">关闭</button></div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { queryApi } from '../api/services'
import Pagination from '../components/Pagination.vue'

const router = useRouter()
const keyword = ref('')
const historyData = ref([])
const showDetail = ref(false)
const currentRecord = ref(null)
const pagination = reactive({ current: 1, pageSize: 20, total: 0 })

const formatTime = (t) => {
  if (!t) return '-'
  const d = Date.now() - new Date(t)
  if (d < 60000) return '刚刚'
  if (d < 3600000) return `${Math.floor(d / 60000)}分钟前`
  if (d < 86400000) return `${Math.floor(d / 3600000)}小时前`
  return new Date(t).toLocaleString('zh-CN')
}

const fetchHistory = async () => {
  try {
    const params = { page: pagination.current, size: pagination.pageSize }
    if (keyword.value) params.keyword = keyword.value
    const data = await queryApi.getHistory(params)
    historyData.value = data?.records || []
    pagination.total = data?.total || 0
  } catch (e) { console.error(e) }
}
const viewDetail = (item) => { currentRecord.value = item; showDetail.value = true }
const reuseQuery = (item) => router.push({ name: 'query', query: { q: item.queryText } })

onMounted(fetchHistory)
</script>
