import axios from 'axios'

const VISITOR_KEY = 'wedding_public_visitor'
let memoryVisitorId = null

const http = axios.create({
  baseURL: '/api/public',
  timeout: 15000,
})

export const publicApi = {
  /**
   * 查询官网服务健康状态（status 为 UP 表示在线），首页据此展示服务状态。
   * @returns {Promise} axios 请求 Promise
   */
  status() {
    return http.get('/status')
  },
  /**
   * 拉取官网首页聚合数据：作品列表、精选评价、轮播与「关于糖诗」文案。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 collections、feedback、carousel、about
   */
  home() {
    return http.get('/home')
  },
  /**
   * 当天的节气一行。和首页聚合分开请求，避免首页缓存把昨天的句子留住。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 name、line
   */
  solarTerm() {
    return http.get('/home/solar-term')
  },
  /**
   * 拉取官网公开的作品分类列表，供首页筛选与收藏页分类下拉使用。
   * @returns {Promise} axios 请求 Promise，成功时 data 为分类数组
   */
  categories() {
    return http.get('/content/categories')
  },
  /**
   * 按关键词/分类分页查询公开作品集，首页搜索与分类筛选走此接口。
   * @param {Object} [params] 查询参数，如 page、size、keyword、categoryId
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页作品集
   */
  collections(params = {}) {
    return http.get('/collections', { params })
  },
  /**
   * 拉取单个公开作品集详情（作品信息与全部照片）；密码访问的作品集未解锁时返回 401。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 含 collection 与 photos
   */
  collection(collectionId) {
    return http.get(`/collections/${collectionId}`)
  },
  /**
   * 提交作品集访问密码进行解锁，成功后可重新拉取详情。
   * @param {number|string} collectionId 作品集 id
   * @param {string} password 用户输入的访问密码
   * @returns {Promise} axios 请求 Promise
   */
  collectionAccess(collectionId, password) {
    return http.post(`/collections/${collectionId}/access`, { password })
  },
  /**
   * 分页查询官网公开的客户评价，供评价页展示。
   * @param {Object} [params] 分页参数，如 page、size
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页评价列表
   */
  feedback(params = {}) {
    return http.get('/feedback', { params })
  },
  /**
   * 提交官网咨询线索（访客留资），由后台咨询模块跟进。
   * @param {Object} payload 咨询表单字段
   * @returns {Promise} axios 请求 Promise
   */
  submitInquiry(payload) {
    return http.post('/inquiries', payload)
  },
  /**
   * 拉取咨询表单的下拉选项（如服务类型、来源等）。
   * @returns {Promise} axios 请求 Promise
   */
  inquiryOptions() {
    return http.get('/inquiries/options')
  },
  /**
   * 按作品集 id 拉取咨询来源作品集的简要信息，咨询表单预填来源时使用。
   * @param {number|string} collectionId 来源作品集 id
   * @returns {Promise} axios 请求 Promise
   */
  inquirySourceCollection(collectionId) {
    return http.get(`/inquiries/source-collections/${collectionId}`)
  },
  /**
   * 上报一次页面访问埋点（全站或单个作品集），带稳定的访客标识用于统计去重。
   * @param {string} type 访问类型，如 SITE、COLLECTION
   * @param {number|string|null} [targetId] 目标 id，作品集访问时传作品集 id
   * @returns {Promise} axios 请求 Promise
   */
  trackVisit(type, targetId = null) {
    return http.post('/analytics/visits', {
      visitorId: visitorId(),
      type,
      targetId,
    })
  },
}

/**
 * 获取稳定的访客标识：优先内存缓存，其次 localStorage，都没有则新建并持久化；
 * localStorage 不可用（隐私模式等）时退化为仅内存标识。
 * @returns {string} 访客标识
 */
function visitorId() {
  if (memoryVisitorId) return memoryVisitorId
  try {
    const stored = localStorage.getItem(VISITOR_KEY)
    if (stored) {
      memoryVisitorId = stored
      return stored
    }
    memoryVisitorId = createVisitorId()
    localStorage.setItem(VISITOR_KEY, memoryVisitorId)
    return memoryVisitorId
  } catch {
    memoryVisitorId = createVisitorId()
    return memoryVisitorId
  }
}

/**
 * 生成新的访客标识：优先用 crypto.randomUUID，不支持时用时间戳加随机串拼接。
 * @returns {string} 新生成的访客标识
 */
function createVisitorId() {
  if (globalThis.crypto?.randomUUID) return globalThis.crypto.randomUUID()
  return `wv_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 14)}`
}
