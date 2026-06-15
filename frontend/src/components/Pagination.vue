<template>
  <div class="flex items-center justify-between">
    <!-- 左侧信息 -->
    <div class="text-xs text-[var(--text-muted)]">
      共 <span class="font-semibold text-[var(--text)]">{{ total }}</span> 条
      <span v-if="showSizeChanger" class="ml-2">
        <select 
          :value="pageSize" 
          @change="$emit('update:pageSize', Number($event.target.value)); $emit('change', 1, Number($event.target.value))"
          class="!inline-block !w-auto !text-xs !py-1 !px-2 !rounded-md"
        >
          <option v-for="size in pageSizeOptions" :key="size" :value="size">{{ size }} 条/页</option>
        </select>
      </span>
    </div>

    <!-- 右侧分页 -->
    <div class="flex items-center gap-1">
      <!-- 上一页 -->
      <button 
        @click="handlePrev" 
        :disabled="current <= 1"
        class="w-8 h-8 flex items-center justify-center rounded-lg text-[var(--text-secondary)] hover:bg-[var(--bg-subtle)] hover:text-[var(--text)] disabled:opacity-30 disabled:cursor-not-allowed transition-all"
      >
        <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 19l-7-7 7-7" />
        </svg>
      </button>

      <!-- 页码 -->
      <template v-for="page in displayPages" :key="page">
        <span v-if="page === '...'" class="w-8 h-8 flex items-center justify-center text-[var(--text-muted)] text-xs">...</span>
        <button 
          v-else
          @click="handlePageChange(page)"
          class="w-8 h-8 flex items-center justify-center rounded-lg text-xs font-medium transition-all"
          :class="page === current 
            ? 'bg-[var(--accent)] text-white shadow-sm' 
            : 'text-[var(--text-secondary)] hover:bg-[var(--bg-subtle)] hover:text-[var(--text)]'"
        >
          {{ page }}
        </button>
      </template>

      <!-- 下一页 -->
      <button 
        @click="handleNext" 
        :disabled="current >= totalPages"
        class="w-8 h-8 flex items-center justify-center rounded-lg text-[var(--text-secondary)] hover:bg-[var(--bg-subtle)] hover:text-[var(--text)] disabled:opacity-30 disabled:cursor-not-allowed transition-all"
      >
        <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
        </svg>
      </button>

      <!-- 跳转 -->
      <div v-if="showJumper" class="flex items-center gap-1 ml-2">
        <span class="text-xs text-[var(--text-muted)]">跳至</span>
        <input 
          :value="current"
          @keyup.enter="handleJumper($event.target.value)"
          class="!w-12 !h-8 !text-xs !text-center !rounded-md"
        />
        <span class="text-xs text-[var(--text-muted)]">页</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  current: { type: Number, default: 1 },
  pageSize: { type: Number, default: 20 },
  total: { type: Number, default: 0 },
  showSizeChanger: { type: Boolean, default: true },
  showJumper: { type: Boolean, default: true },
  pageSizeOptions: { type: Array, default: () => [10, 20, 50, 100] }
})

const emit = defineEmits(['update:current', 'update:pageSize', 'change'])

const totalPages = computed(() => Math.ceil(props.total / props.pageSize))

const displayPages = computed(() => {
  const pages = []
  const current = props.current
  const total = totalPages.value
  
  if (total <= 7) {
    for (let i = 1; i <= total; i++) pages.push(i)
    return pages
  }
  
  pages.push(1)
  
  if (current > 4) pages.push('...')
  
  const start = Math.max(2, current - 1)
  const end = Math.min(total - 1, current + 1)
  
  for (let i = start; i <= end; i++) pages.push(i)
  
  if (current < total - 3) pages.push('...')
  
  pages.push(total)
  
  return pages
})

const handlePageChange = (page) => {
  if (page < 1 || page > totalPages.value || page === props.current) return
  emit('update:current', page)
  emit('change', page, props.pageSize)
}

const handlePrev = () => handlePageChange(props.current - 1)
const handleNext = () => handlePageChange(props.current + 1)

const handleJumper = (value) => {
  const page = parseInt(value)
  if (!isNaN(page)) handlePageChange(page)
}
</script>
