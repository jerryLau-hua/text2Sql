import axios from 'axios'
import router from '../router'

const api = axios.create({
  baseURL: '/text2sql/api/v1',
  timeout: 300000,
  headers: {
    'Content-Type': 'application/json'
  }
})

// 请求拦截器
api.interceptors.request.use(
  (config) => {
    // 从 localStorage 获取 token 并添加到请求头
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

// 响应拦截器
api.interceptors.response.use(
  (response) => {
    return response.data
  },
  (error) => {
    const status = error.response?.status
    const message = error.response?.data?.errorMessage || error.message || '请求失败'
    
    // 处理特定状态码
    switch (status) {
      case 401:
        // 未授权 - 清除 token 并跳转登录页
        console.error('[API Error] 未授权，请重新登录')
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        router.push('/login')
        break
      case 403:
        console.error('[API Error] 无权限访问')
        break
      case 404:
        console.error('[API Error] 资源不存在')
        break
      case 422:
        console.error('[API Error] 参数验证失败:', message)
        break
      case 429:
        console.error('[API Error] 请求过于频繁，请稍后重试')
        break
      case 500:
        console.error('[API Error] 服务器内部错误')
        break
      default:
        console.error('[API Error]', message)
    }
    
    return Promise.reject(error)
  }
)

export default api
