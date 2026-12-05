import axios from 'axios'

export const CUSTOMER_TOKEN_KEY = 'wedding_customer_token'
export const CUSTOMER_USER_KEY = 'wedding_customer_user'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

/**
 * 请求拦截：每次请求前从 localStorage 读取客户令牌并注入 Authorization 头。
 */
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(CUSTOMER_TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

/**
 * 响应拦截：非登录/注册请求返回 401 时清除本地令牌与用户信息，
 * 且当前位于客户中心页面时跳转到客户登录页，避免停留在失效会话。
 */
http.interceptors.response.use(
  (response) => response,
  (error) => {
    const authRequest = ['/auth/login', '/auth/register'].some((path) =>
      error.config?.url?.endsWith(path),
    )
    if (error.response?.status === 401 && !authRequest) {
      localStorage.removeItem(CUSTOMER_TOKEN_KEY)
      localStorage.removeItem(CUSTOMER_USER_KEY)
      if (window.location.pathname.startsWith('/customer')
          && !window.location.pathname.startsWith('/customer/login')) {
        window.location.assign('/customer/login')
      }
    }
    return Promise.reject(error)
  },
)

export const customerAccountApi = {
  /**
   * 客户账号登录，提交手机号与密码换取访问令牌。
   * @param {Object} payload 登录表单，含 mobile、password
   * @returns {Promise} axios 请求 Promise，成功时 data 含 accessToken 与 user
   */
  login(payload) {
    return http.post('/auth/login', payload)
  },
  /**
   * 客户账号注册，提交手机号、昵称与密码创建账号并直接登录。
   * @param {Object} payload 注册表单，含 mobile、nickname、password
   * @returns {Promise} axios 请求 Promise，成功时 data 含 accessToken 与 user
   */
  register(payload) {
    return http.post('/auth/register', payload)
  },
  /**
   * 拉取当前登录客户的账号资料，用于恢复登录态与校验账号类型。
   * @returns {Promise} axios 请求 Promise，成功时 data 为当前客户资料
   */
  me() {
    return http.get('/auth/me')
  },
  /**
   * 更新客户资料（当前仅昵称），保存后由 store 同步本地缓存。
   * @param {Object} payload 资料字段，如 nickname
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的客户资料
   */
  updateProfile(payload) {
    return http.put('/account/customer-profile', payload)
  },
  /**
   * 客户修改登录密码，需校验当前密码且新密码不能与旧密码相同。
   * @param {Object} payload 含 currentPassword、newPassword
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的客户资料
   */
  changePassword(payload) {
    return http.put('/account/password', payload)
  },
}

export const customerFeedbackApi = {
  /**
   * 分页查询当前客户自己的评价记录，可按审核状态筛选。
   * @param {Object} [params] 分页与筛选参数，如 page、size、reviewStatus
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页评价列表
   */
  list(params = {}) {
    return http.get('/customer/feedback', { params })
  },
}

export const customerFavoriteApi = {
  /**
   * 分页查询当前客户的收藏作品集，可按分类筛选。
   * @param {Object} [params] 分页与筛选参数，如 page、size、categoryId
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页收藏列表
   */
  list(params = {}) {
    return http.get('/customer/favorites', { params })
  },
  /**
   * 只拉取已收藏的作品集 id 列表，供收藏按钮批量判断收藏状态。
   * @returns {Promise} axios 请求 Promise，成功时 data 为 id 数组
   */
  ids() {
    return http.get('/customer/favorites/ids')
  },
  /**
   * 收藏指定作品集（幂等添加）。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise
   */
  add(collectionId) {
    return http.put(`/customer/favorites/${collectionId}`)
  },
  /**
   * 取消收藏指定作品集。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise
   */
  remove(collectionId) {
    return http.delete(`/customer/favorites/${collectionId}`)
  },
}

export const customerNotificationApi = {
  /**
   * 分页查询当前客户的站内消息，可只看未读。
   * @param {Object} [params] 分页与筛选参数，如 page、size、unreadOnly
   * @returns {Promise} axios 请求 Promise，成功时 data 含消息分页与 unreadCount
   */
  list(params = {}) {
    return http.get('/customer/notifications', { params })
  },
  /**
   * 查询当前客户的未读消息数，供客户中心角标展示。
   * @returns {Promise} axios 请求 Promise，成功时 data.unreadCount 为未读数
   */
  unreadCount() {
    return http.get('/customer/notifications/unread-count')
  },
  /**
   * 将单条客户消息标记为已读，带版本号做并发校验。
   * @param {number|string} notificationId 消息 id
   * @param {Object} payload 含 version 的请求体
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的消息
   */
  markRead(notificationId, payload) {
    return http.post(`/customer/notifications/${notificationId}/read`, payload)
  },
  /**
   * 将当前客户的全部未读消息一键标记为已读。
   * @returns {Promise} axios 请求 Promise
   */
  markAllRead() {
    return http.post('/customer/notifications/read-all')
  },
}

export default http
