<template>
  <div class="space-y-5 anim-fade-up">
    <div class="card">
      <div class="card-header">
        <div class="flex items-center gap-3">
          <div class="icon-box icon-green">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" /></svg>
          </div>
          <h2 class="text-base font-bold">技能管理</h2>
        </div>
        <div class="flex gap-2">
          <input v-model="keyword" placeholder="搜索..." class="!w-48 !text-xs" @keyup.enter="fetchSkills" />
          <button @click="fetchSkills" class="btn btn-secondary btn-sm">搜索</button>
        </div>
      </div>
      <div class="table-wrap">
        <table class="table">
          <thead><tr><th style="width: 60px">ID</th><th>名称</th><th style="width: 80px">类型</th><th style="width: 120px">成功率</th><th style="width: 70px">次数</th><th style="width: 70px">状态</th><th style="width: 120px">时间</th><th style="width: 100px">操作</th></tr></thead>
          <tbody class="stagger">
            <tr v-for="skill in skillData" :key="skill.id" class="group">
              <td class="table-cell-mono">{{ skill.id }}</td>
              <td class="table-cell-text font-medium">{{ skill.skillName }}</td>
              <td><span class="tag tag-purple">{{ skill.skillType }}</span></td>
              <td>
                <div class="flex items-center gap-2">
                  <div class="w-14 h-1.5 rounded-full bg-[var(--bg-subtle)] overflow-hidden flex-shrink-0">
                    <div class="h-full rounded-full transition-all duration-500"
                      :class="skill.successRate >= 0.7 ? 'bg-[var(--green)]' : 'bg-[var(--red)]'"
                      :style="{ width: `${skill.successRate * 100}%` }"></div>
                  </div>
                  <span class="table-cell-mono" :class="skill.successRate >= 0.7 ? 'text-[var(--green)]' : 'text-[var(--red)]'">
                    {{ (skill.successRate * 100).toFixed(0) }}%
                  </span>
                </div>
              </td>
              <td class="table-cell-mono">{{ skill.successCount ?? 0 }}</td>
              <td>
                <span class="tag" :class="skill.status === 1 ? 'tag-green' : 'tag-red'">
                  <span class="dot" :class="skill.status === 1 ? 'dot-green' : 'dot-red'"></span>
                  {{ skill.status === 1 ? '启用' : '禁用' }}
                </span>
              </td>
              <td class="table-cell-muted">{{ formatTime(skill.createdAt) }}</td>
              <td>
                <div class="flex gap-0.5 opacity-0 group-hover:opacity-100 transition-opacity">
                  <button @click="viewDetail(skill)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px]">详情</button>
                  <button @click="deleteSkill(skill)" class="btn btn-ghost btn-sm !px-2 !py-1 !text-[11px] !text-[var(--red)]">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!skillData.length" class="py-12 text-center text-[var(--text-muted)] text-sm">暂无技能</div>
      </div>
      <div v-if="pagination.total > 0" class="card-footer">
        <Pagination
          v-model:current="pagination.current"
          v-model:pageSize="pagination.pageSize"
          :total="pagination.total"
          @change="fetchSkills"
        />
      </div>
    </div>

    <transition name="page">
      <div v-if="showDetail" class="modal-bg" @click.self="showDetail = false">
        <div class="modal" style="max-width: 560px;">
          <div class="modal-header"><h3 class="text-base font-bold">技能详情</h3></div>
          <div class="modal-body space-y-3">
            <div class="grid grid-cols-2 gap-2.5 stagger">
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">名称</div>
                <div class="font-semibold text-sm">{{ currentSkill?.skillName }}</div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">类型</div>
                <div class="text-sm">{{ currentSkill?.skillType }}</div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">成功率</div>
                <div class="flex items-center gap-2">
                  <div class="flex-1 h-1.5 rounded-full bg-[var(--bg-subtle)] overflow-hidden">
                    <div class="h-full rounded-full bg-[var(--accent)]" :style="{ width: `${(currentSkill?.successRate || 0) * 100}%` }"></div>
                  </div>
                  <span class="font-mono text-xs">{{ (currentSkill?.successRate * 100).toFixed(0) }}%</span>
                </div>
              </div>
              <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
                <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-1">次数</div>
                <div class="font-bold text-lg">{{ currentSkill?.successCount ?? 0 }}</div>
              </div>
            </div>
            <div class="p-3 rounded-xl bg-[var(--bg)] border border-[var(--border)]">
              <div class="text-[10px] text-[var(--text-muted)] font-medium uppercase tracking-widest mb-2">内容</div>
              <pre class="text-xs font-mono whitespace-pre-wrap text-[var(--text-secondary)] leading-relaxed overflow-x-auto max-h-[300px] overflow-y-auto">{{ currentSkill?.skillContent }}</pre>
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
import { skillApi } from '../api/services'
import Pagination from '../components/Pagination.vue'

const keyword = ref('')
const skillData = ref([])
const showDetail = ref(false)
const currentSkill = ref(null)
const pagination = reactive({ current: 1, pageSize: 20, total: 0 })

const formatTime = (t) => {
  if (!t) return '-'
  const d = Date.now() - new Date(t)
  if (d < 60000) return '刚刚'
  if (d < 3600000) return `${Math.floor(d / 60000)}分钟前`
  if (d < 86400000) return `${Math.floor(d / 3600000)}小时前`
  return new Date(t).toLocaleString('zh-CN')
}

const fetchSkills = async () => {
  try {
    const params = { page: pagination.current, size: pagination.pageSize }
    if (keyword.value) params.keyword = keyword.value
    const data = await skillApi.list(params)
    skillData.value = data?.records || []
    pagination.total = data?.total || 0
  } catch (e) { console.error(e) }
}
const viewDetail = (s) => { currentSkill.value = s; showDetail.value = true }
const deleteSkill = async (s) => { if (confirm(`确定删除 "${s.skillName}"？`)) { await skillApi.delete(s.id); fetchSkills() } }

onMounted(fetchSkills)
</script>
