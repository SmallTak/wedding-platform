import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  CUSTOMER_TOKEN_KEY,
  CUSTOMER_USER_KEY,
  customerAccountApi,
} from '../api/customer'

/**
 * 从 localStorage 读取并解析缓存的客户资料，解析失败（无缓存或数据损坏）时返回 null。
 * @returns {Object|null} 缓存的客户资料或 null
 */
function readStoredUser() {
  try {
    return JSON.parse(localStorage.getItem(CUSTOMER_USER_KEY))
  } catch {
    return null
  }
}

/**
 * 校验账号类型必须为客户（CUSTOMER），否则抛带 code 的错误阻止非客户账号进入客户中心。
 * @param {Object} user 接口返回的用户对象
 * @returns {Object} 校验通过的客户对象
 */
function requireCustomerAccount(user) {
  if (user?.accountType === 'CUSTOMER') return user
  const error = new Error('CUSTOMER_ACCOUNT_REQUIRED')
  error.code = 'CUSTOMER_ACCOUNT_REQUIRED'
  throw error
}

/**
 * 客户登录态 store：持有令牌与客户资料，负责登录、注册、资料维护与退出，
 * 并把会话持久化到 localStorage 以便刷新后恢复。
 */
export const useCustomerAuthStore = defineStore('customer-auth', () => {
  const token = ref(localStorage.getItem(CUSTOMER_TOKEN_KEY))
  const user = ref(readStoredUser())
  const setupRequired = computed(() => Boolean(user.value?.setupRequired))

  /**
   * 同步客户资料到响应式状态与 localStorage，传 null 时清除缓存。
   * @param {Object|null} value 客户资料，null 表示清空
   */
  function persistUser(value) {
    user.value = value
    if (value) localStorage.setItem(CUSTOMER_USER_KEY, JSON.stringify(value))
    else localStorage.removeItem(CUSTOMER_USER_KEY)
  }

  /**
   * 保存登录/注册返回的会话：先校验账号类型，再写入令牌与客户资料。
   * @param {Object} data 登录接口返回体，含 accessToken 与 user
   * @returns {Object} 已保存的客户对象
   */
  function persistSession(data) {
    const customer = requireCustomerAccount(data.user)
    token.value = data.accessToken
    localStorage.setItem(CUSTOMER_TOKEN_KEY, data.accessToken)
    persistUser(customer)
    return customer
  }

  /**
   * 客户登录：调用登录接口并保存会话；若返回的不是客户账号则先退出再抛错。
   * @param {Object} payload 登录表单，含 mobile、password
   * @returns {Promise<Object>} 登录成功的客户对象
   */
  async function login(payload) {
    try {
      const { data } = await customerAccountApi.login(payload)
      return persistSession(data)
    } catch (error) {
      if (error.code === 'CUSTOMER_ACCOUNT_REQUIRED') logout()
      throw error
    }
  }

  /**
   * 客户注册：调用注册接口并保存会话，注册成功即视为已登录。
   * @param {Object} payload 注册表单，含 mobile、nickname、password
   * @returns {Promise<Object>} 注册成功的客户对象
   */
  async function register(payload) {
    const { data } = await customerAccountApi.register(payload)
    return persistSession(data)
  }

  /**
   * 用已有令牌拉取当前客户资料并刷新本地缓存，路由守卫恢复登录态时使用。
   * @returns {Promise<Object>} 当前客户对象
   */
  async function fetchCurrentUser() {
    const { data } = await customerAccountApi.me()
    const customer = requireCustomerAccount(data)
    persistUser(customer)
    return customer
  }

  /**
   * 更新客户资料并把接口返回的最新资料同步到本地缓存。
   * @param {Object} payload 资料字段，如 nickname
   * @returns {Promise<Object>} 更新后的客户资料
   */
  async function updateProfile(payload) {
    const { data } = await customerAccountApi.updateProfile(payload)
    persistUser(data)
    return data
  }

  /**
   * 修改客户登录密码，并把接口返回的最新资料同步到本地缓存。
   * @param {Object} payload 含 currentPassword、newPassword
   * @returns {Promise<Object>} 更新后的客户资料
   */
  async function changePassword(payload) {
    const { data } = await customerAccountApi.changePassword(payload)
    persistUser(data)
    return data
  }

  /**
   * 退出登录：清空内存中的令牌与客户资料，并移除 localStorage 中的会话缓存。
   */
  function logout() {
    token.value = null
    persistUser(null)
    localStorage.removeItem(CUSTOMER_TOKEN_KEY)
  }

  return {
    token,
    user,
    setupRequired,
    login,
    register,
    fetchCurrentUser,
    updateProfile,
    changePassword,
    logout,
  }
})
