import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  {
    path: '/',
    redirect: '/query'
  },
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/query',
    name: 'query',
    component: () => import('../views/QueryView.vue'),
    meta: { title: '智能查询' }
  },
  {
    path: '/datasource',
    name: 'datasource',
    component: () => import('../views/DatasourceView.vue'),
    meta: { title: '数据源管理' }
  },
  {
    path: '/schema',
    name: 'schema',
    component: () => import('../views/SchemaView.vue'),
    meta: { title: 'Schema 浏览' }
  },
  {
    path: '/history',
    name: 'history',
    component: () => import('../views/HistoryView.vue'),
    meta: { title: '查询历史' }
  },
  {
    path: '/skill',
    name: 'skill',
    component: () => import('../views/SkillView.vue'),
    meta: { title: '技能管理' }
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'not-found',
    component: () => import('../views/NotFoundView.vue'),
    meta: { title: '页面未找到', public: true }
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 路由守卫
router.beforeEach((to, from, next) => {
  const token = localStorage.getItem('token')
  
  // 公开页面不需要认证
  if (to.meta.public) {
    next()
    return
  }
  
  // 未登录跳转到登录页
  if (!token) {
    next('/login')
    return
  }
  
  next()
})

export default router
