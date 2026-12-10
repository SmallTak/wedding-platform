import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import http, { TOKEN_KEY, USER_KEY } from '../api/http'

/**
 * 从 localStorage 读取并解析缓存的后台用户资料，解析失败时返回 null。
 * @returns {Object|null} 缓存的用户资料或 null
 */
function readStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY))
  } catch {
    return null
  }
}

/**
 * 后台登录态 store：持有令牌与用户资料（含权限），负责登录、资料维护与退出，
 * 并把会话持久化到 localStorage 以便刷新后恢复。
 */
export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY))
  const user = ref(readStoredUser())
  const setupRequired = computed(() => Boolean(user.value?.setupRequired))

  /**
   * 同步用户资料到响应式状态与 localStorage，传 null 时清除缓存。
   * @param {Object|null} value 用户资料，null 表示清空
   */
  function persistUser(value) {
    user.value = value
    if (value) localStorage.setItem(USER_KEY, JSON.stringify(value))
    else localStorage.removeItem(USER_KEY)
  }

  /**
   * 后台登录：校验账号不是客户账号后保存令牌与用户资料，客户账号抛专用错误码供页面提示。
   * @param {Object} payload 登录表单，含 mobile、password
   * @returns {Promise<Object>} 登录成功的用户对象
   */
  async function login(payload) {
    const { data } = await http.post('/auth/login', payload)
    if (data.user?.accountType === 'CUSTOMER') {
      const error = new Error('CUSTOMER_CONSOLE_ACCESS_DENIED')
      error.code = 'CUSTOMER_CONSOLE_ACCESS_DENIED'
      throw error
    }
    token.value = data.accessToken
    localStorage.setItem(TOKEN_KEY, data.accessToken)
    persistUser(data.user)
    return data.user
  }

  /**
   * 用已有令牌拉取当前用户资料并刷新本地缓存，路由守卫恢复登录态时使用。
   * @returns {Promise<Object>} 当前用户对象
   */
  async function fetchCurrentUser() {
    const { data } = await http.get('/auth/me')
    persistUser(data)
    return data
  }

  /**
   * 修改登录密码，并把接口返回的最新资料同步到本地缓存（首次登录完善流程会用到）。
   * @param {Object} payload 含 currentPassword、newPassword
   * @returns {Promise<Object>} 更新后的用户资料
   */
  async function changePassword(payload) {
    const { data } = await http.put('/account/password', payload)
    persistUser(data)
    return data
  }

  /**
   * 上传头像图片并返回可访问路径（超时放宽到 5 分钟）。
   * @param {File} file 头像图片文件
   * @returns {Promise<string>} 头像路径
   */
  async function uploadAvatar(file) {
    const formData = new FormData()
    formData.append('file', file)
    const { data } = await http.post('/account/avatar', formData, { timeout: 300000 })
    return data.path
  }

  /**
   * 更新个人资料（姓名、头像、职务、服务区域、简介等）并同步本地缓存。
   * @param {Object} payload 资料字段
   * @returns {Promise<Object>} 更新后的用户资料
   */
  async function updateProfile(payload) {
    const { data } = await http.put('/account/profile', payload)
    persistUser(data)
    return data
  }

  /**
   * 判断当前用户是否拥有指定权限标识（路由与导航显隐共用）。
   * @param {string} permission 权限标识，如 /dashboard
   * @returns {boolean} 是否拥有该权限
   */
  function hasPermission(permission) {
    // 超级管理员（绑 ADMIN 角色）全权限兜底：旧缓存缺新权限点时刷新即可见，不必重新登录。
    if (user.value?.roles?.includes('ADMIN')) return true
    return user.value?.permissions?.includes(permission) || false
  }

  /**
   * 退出登录：清空内存中的令牌与用户资料，并移除 localStorage 中的会话缓存。
   */
  function logout() {
    token.value = null
    persistUser(null)
    localStorage.removeItem(TOKEN_KEY)
  }

  return {
    token,
    user,
    setupRequired,
    login,
    fetchCurrentUser,
    changePassword,
    uploadAvatar,
    updateProfile,
    hasPermission,
    logout,
  }
})
