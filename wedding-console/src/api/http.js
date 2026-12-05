import axios from 'axios'

const TOKEN_KEY = 'wedding_console_token'
const USER_KEY = 'wedding_console_user'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

/**
 * 请求拦截：每次请求前从 localStorage 读取后台令牌并注入 Authorization 头。
 */
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

/**
 * 响应拦截：非登录请求返回 401 时清除本地令牌与用户信息并跳转登录页，避免停留在失效会话。
 */
http.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401 && !error.config?.url?.endsWith('/auth/login')) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      const loginPath = `${import.meta.env.BASE_URL}login`.replace('//', '/')
      if (window.location.pathname !== loginPath) {
        window.location.assign(loginPath)
      }
    }
    return Promise.reject(error)
  },
)

export { TOKEN_KEY, USER_KEY }
export default http
