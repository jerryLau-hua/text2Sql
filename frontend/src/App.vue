<template>
  <div>
    <!-- 登录页面 - 独立布局 -->
    <router-view v-if="route.name === 'login'" />
    
    <!-- 主应用 - 侧边栏布局 -->
    <div v-else class="flex h-screen p-3 gap-3">
      <!-- 浮动侧边栏 -->
      <aside 
        class="h-full flex flex-col rounded-2xl transition-all duration-300 ease-out overflow-hidden"
        :style="{ 
          width: expanded ? '220px' : '68px',
          background: 'rgba(255, 255, 255, 0.85)',
          backdropFilter: 'blur(20px)',
          border: '1px solid rgba(0, 0, 0, 0.06)',
          boxShadow: '0 4px 24px rgba(0, 0, 0, 0.06)'
        }"
        @mouseenter="expanded = true"
        @mouseleave="expanded = false"
      >
        <!-- Logo -->
        <div class="h-14 flex items-center gap-3 px-4 flex-shrink-0">
          <div class="w-9 h-9 rounded-xl flex items-center justify-center flex-shrink-0" style="background: linear-gradient(135deg, #059669, #10b981);">
            <svg class="w-5 h-5 text-white" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M8 9l3 3-3 3m5 0h3M5 20h14a2 2 0 002-2V6a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z" />
            </svg>
          </div>
          <transition name="fade">
            <span v-show="expanded" class="text-sm font-bold tracking-tight whitespace-nowrap" style="color: var(--text);">Text2SQL</span>
          </transition>
        </div>

        <!-- 分割线 -->
        <div class="mx-3 h-px bg-[rgba(0,0,0,0.06)]"></div>

        <!-- 菜单 -->
        <nav class="flex-1 py-2 px-2 space-y-0.5 overflow-hidden">
          <router-link
            v-for="item in menuItems"
            :key="item.path"
            :to="item.path"
            class="sidebar-nav-item"
            :class="{ active: isActive(item.path) }"
          >
            <span v-html="item.icon"></span>
            <transition name="fade">
              <span v-show="expanded" class="truncate">{{ item.name }}</span>
            </transition>
          </router-link>
        </nav>

        <!-- 底部 -->
        <div class="p-2 flex-shrink-0 space-y-1">
          <!-- 用户信息 -->
          <div v-if="user" class="sidebar-nav-item" @click="expanded = !expanded">
            <div class="w-5 h-5 rounded-full bg-[var(--accent)] flex items-center justify-center text-white text-xs font-bold flex-shrink-0">
              {{ user.nickname?.charAt(0) || user.username?.charAt(0) || 'U' }}
            </div>
            <transition name="fade">
              <div v-show="expanded" class="truncate">
                <div class="text-xs font-medium" style="color: var(--text);">{{ user.nickname || user.username }}</div>
              </div>
            </transition>
          </div>
          <!-- 退出登录 -->
          <div class="sidebar-nav-item" @click="handleLogout">
            <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M17 16l4-4m0 0l-4-4m4 4H7m6 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h4a3 3 0 013 3v1" />
            </svg>
            <transition name="fade">
              <span v-show="expanded" class="truncate">退出登录</span>
            </transition>
          </div>
        </div>
      </aside>

      <!-- 主内容 -->
      <main class="flex-1 flex flex-col min-w-0 overflow-hidden">
        <!-- 顶部状态栏 -->
        <div class="h-14 flex items-center justify-between px-1 mb-3 flex-shrink-0">
          <div class="flex items-center gap-2 text-sm">
            <span class="text-[var(--text-muted)]">首页</span>
            <svg class="w-4 h-4 text-[var(--text-muted)]" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 5l7 7-7 7" />
            </svg>
            <span class="font-semibold" style="color: var(--text);">{{ currentPageTitle }}</span>
          </div>
        </div>

        <!-- 内容区域 -->
        <div class="flex-1 overflow-y-auto rounded-2xl" style="background: rgba(255,255,255,0.5); border: 1px solid rgba(0,0,0,0.04);">
          <div class="p-6 px-5 max-w-[1600px] mx-auto">
            <router-view v-slot="{ Component, route: viewRoute }">
              <transition name="page" mode="out-in">
                <component :is="Component" :key="viewRoute.path" />
              </transition>
            </router-view>
          </div>
        </div>
      </main>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()
const expanded = ref(false)
const user = ref(null)

// 从 localStorage 获取用户信息
onMounted(() => {
  const userStr = localStorage.getItem('user')
  if (userStr) {
    try {
      user.value = JSON.parse(userStr)
    } catch (e) {
      console.error('解析用户信息失败:', e)
    }
  }
})

const menuItems = [
  {
    name: '智能查询',
    path: '/query',
    icon: '<svg fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" /></svg>'
  },
  {
    name: '数据源',
    path: '/datasource',
    icon: '<svg fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 7v10c0 2.21 3.582 4 8 4s8-1.79 8-4V7M4 7c0 2.21 3.582 4 8 4s8-1.79 8-4M4 7c0-2.21 3.582-4 8-4s8 1.79 8 4m0 5c0 2.21-3.582 4-8 4s-8-1.79-8-4" /></svg>'
  },
  {
    name: 'Schema',
    path: '/schema',
    icon: '<svg fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 6h16M4 10h16M4 14h16M4 18h16" /></svg>'
  },
  {
    name: '历史',
    path: '/history',
    icon: '<svg fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 8v4l3 3m6-3a9 9 0 11-18 0 9 9 0 0118 0z" /></svg>'
  },
  {
    name: '技能',
    path: '/skill',
    icon: '<svg fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" /></svg>'
  }
]

const pageTitles = { query: '智能查询', datasource: '数据源', schema: 'Schema', history: '历史', skill: '技能' }
const currentPageTitle = computed(() => pageTitles[route.name] || '首页')
const isActive = (path) => route.path === path

const handleLogout = () => {
  localStorage.removeItem('token')
  localStorage.removeItem('user')
  user.value = null
  router.push('/login')
}
</script>

<style scoped>
.fade-enter-active { transition: opacity 0.15s ease 0.05s; }
.fade-leave-active { transition: opacity 0.1s ease; }
.fade-enter-from, .fade-leave-to { opacity: 0; }

.page-enter-active { transition: all 0.2s cubic-bezier(0.16, 1, 0.3, 1); }
.page-leave-active { transition: all 0.12s ease; }
.page-enter-from { opacity: 0; transform: translateY(4px); }
.page-leave-to { opacity: 0; }
</style>
