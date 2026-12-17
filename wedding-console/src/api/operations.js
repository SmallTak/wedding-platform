import http from './http'

export const feedbackApi = {
  /**
   * 分页查询客户评价，可按审核状态、发布状态、作品集、关键词与日期筛选。
   * @param {Object} [params] 查询参数，如 page、size、reviewStatus、publishStatus、collectionId、keyword、createdFrom、createdTo
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页评价列表
   */
  list(params = {}) {
    return http.get('/feedback', { params })
  },
  /**
   * 拉取评价表单选项（可选作品集与创作者）。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 collections 与 creators
   */
  options() {
    return http.get('/feedback/options')
  },
  /**
   * 代提交一条客户评价（选作品集与创作者、填称呼/评分/内容），提交后进入待审核。
   * @param {Object} payload 评价字段，含 collectionId、creatorUserId、customerDisplayName、rating、content
   * @returns {Promise} axios 请求 Promise
   */
  create(payload) {
    return http.post('/feedback', payload)
  },
  /**
   * 编辑评价并重新提交审核，payload 需带 version。
   * @param {number|string} feedbackId 评价 id
   * @param {Object} payload 评价字段，含 version
   * @returns {Promise} axios 请求 Promise
   */
  update(feedbackId, payload) {
    return http.put(`/feedback/${feedbackId}`, payload)
  },
  /**
   * 撤回评价（提交人/管理员在未公开时可撤回），带 version 校验。
   * @param {number|string} feedbackId 评价 id
   * @param {number} version 评价当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  withdraw(feedbackId, version) {
    return http.delete(`/feedback/${feedbackId}`, { params: { version } })
  },
  /**
   * 管理员删除评价，带 version 校验，删除后官网不再展示。
   * @param {number|string} feedbackId 评价 id
   * @param {number} version 评价当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  remove(feedbackId, version) {
    return http.delete(`/admin/feedback/${feedbackId}`, { params: { version } })
  },
  /**
   * 提交或修改评价的公开回复，提交后进入待审核，payload 含 version 与 content。
   * @param {number|string} feedbackId 评价 id
   * @param {Object} payload 含 version、content
   * @returns {Promise} axios 请求 Promise
   */
  reply(feedbackId, payload) {
    return http.put(`/feedback/${feedbackId}/reply`, payload)
  },
  /**
   * 通过评价并公开到官网，带 version 校验。
   * @param {number|string} feedbackId 评价 id
   * @param {number} version 评价当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  approve(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/approve`, { version })
  },
  /**
   * 驳回评价，payload 含 version 与驳回 reason。
   * @param {number|string} feedbackId 评价 id
   * @param {Object} payload 含 version、reason
   * @returns {Promise} axios 请求 Promise
   */
  reject(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/reject`, payload)
  },
  /**
   * 下架已公开评价，payload 含 version 与下架 reason。
   * @param {number|string} feedbackId 评价 id
   * @param {Object} payload 含 version、reason
   * @returns {Promise} axios 请求 Promise
   */
  offline(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/offline`, payload)
  },
  /**
   * 重新公开已下架且已通过的评价，带 version 校验。
   * @param {number|string} feedbackId 评价 id
   * @param {number} version 评价当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  republish(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/republish`, { version })
  },
  /**
   * 通过评价的公开回复并展示，带回复 version 校验。
   * @param {number|string} feedbackId 评价 id
   * @param {number} version 回复当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  approveReply(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/reply/approve`, { version })
  },
  /**
   * 驳回评价的公开回复，payload 含回复 version 与驳回 reason。
   * @param {number|string} feedbackId 评价 id
   * @param {Object} payload 含 version、reason
   * @returns {Promise} axios 请求 Promise
   */
  rejectReply(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/reply/reject`, payload)
  },
}

export const inquiryApi = {
  /**
   * 拉取可指派的咨询接待负责人列表。
   * @returns {Promise} axios 请求 Promise
   */
  assignees() {
    return http.get('/admin/inquiries/assignees')
  },
  /**
   * 更新咨询线索的跟进工作流（负责人、下一步安排、跟进时间与客户可见说明）。
   * @param {number|string} leadId 咨询线索 id
   * @param {Object} payload 工作流字段
   * @returns {Promise} axios 请求 Promise
   */
  workflow(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}/workflow`, payload)
  },
  /**
   * 拉取当前用户的咨询跟进任务列表。
   * @returns {Promise} axios 请求 Promise
   */
  tasks() {
    return http.get('/admin/inquiries/tasks')
  },
  /**
   * 拉取单条咨询线索详情。
   * @param {number|string} leadId 咨询线索 id
   * @returns {Promise} axios 请求 Promise
   */
  detail(leadId) {
    return http.get(`/admin/inquiries/${leadId}`)
  },
  /**
   * 拉取咨询表单下拉选项（公开接口，后台复用）。
   * @returns {Promise} axios 请求 Promise
   */
  options() {
    return http.get('/public/inquiries/options')
  },
  /**
   * 分页查询咨询线索列表。
   * @param {Object} [params] 查询参数
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页线索列表
   */
  list(params = {}) {
    return http.get('/admin/inquiries', { params })
  },
  /**
   * 更新咨询线索基础信息。
   * @param {number|string} leadId 咨询线索 id
   * @param {Object} payload 线索字段
   * @returns {Promise} axios 请求 Promise
   */
  update(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}`, payload)
  },
  /**
   * 更新咨询线索的勘场安排（时间、地址、执行人与结果/取消原因）。
   * @param {number|string} leadId 咨询线索 id
   * @param {Object} payload 勘场字段
   * @returns {Promise} axios 请求 Promise
   */
  updateSiteVisit(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}/site-visit`, payload)
  },
}

export const homepageApi = {
  /**
   * 拉取首页服务项目配置。
   * @returns {Promise} axios 请求 Promise
   */
  services() {
    return http.get('/admin/site/home/services')
  },
  /**
   * 保存首页服务项目配置。
   * @param {Object} payload 服务项目配置
   * @returns {Promise} axios 请求 Promise
   */
  updateServices(payload) {
    return http.put('/admin/site/home/services', payload)
  },
  /**
   * 拉取首页推荐配置与候选评价（已配置项含有效性标记）。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 feedback 与 features
   */
  options() {
    return http.get('/admin/site/home')
  },
  /**
   * 整体替换首页推荐配置（全量覆盖保存）。
   * @param {Array} items 推荐项数组，含 targetType、targetId、sortOrder、pinned
   * @returns {Promise} axios 请求 Promise，成功时 data.features 为保存后的配置
   */
  replace(items) {
    return http.put('/admin/site/home', { items })
  },
  /**
   * 拉取首页轮播候选照片与已选轮播项。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 candidates 与 items
   */
  carouselOptions(miniapp = false) {
    return http.get(miniapp ? '/admin/site/home/carousel/miniapp' : '/admin/site/home/carousel')
  },
  /**
   * 整体替换首页轮播配置（全量覆盖保存，含顺序与焦点位置）。
   * @param {Array} items 轮播项数组，含 photoId、sortOrder、focalX、focalY
   * @returns {Promise} axios 请求 Promise，成功时 data 含保存后的 candidates 与 items
   */
  replaceCarousel(items, miniapp = false) {
    return http.put(miniapp ? '/admin/site/home/carousel/miniapp' : '/admin/site/home/carousel', { items })
  },
  /**
   * 拉取首页「关于糖诗」文案（介绍与服务项目，带版本号）。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 summary、offerings、version
   */
  about() {
    return http.get('/admin/site/home/about')
  },
  /**
   * 保存首页「关于糖诗」文案，payload 含 version 与 summary。
   * @param {Object} payload 含 version、summary
   * @returns {Promise} axios 请求 Promise，成功时 data 为保存后的文案
   */
  replaceAbout(payload) {
    return http.put('/admin/site/home/about', payload)
  },
}

export const shopApi = {
  /**
   * 分页查询甄选商品，可按关键词、分类、状态筛选。
   * @param {Object} params 查询参数，如 page、size、keyword、categoryId、status
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页商品列表
   */
  products(params) {
    return http.get('/admin/shop/products', { params })
  },
  /**
   * 新建甄选商品（含图片、分类、多规格、价格与库存）。
   * @param {Object} body 商品字段
   * @returns {Promise} axios 请求 Promise
   */
  create(body) {
    return http.post('/admin/shop/products', body)
  },
  /**
   * 更新甄选商品，body 需带 version 做乐观锁校验。
   * @param {number|string} id 商品 id
   * @param {Object} body 商品字段，含 version
   * @returns {Promise} axios 请求 Promise
   */
  update(id, body) {
    return http.put(`/admin/shop/products/${id}`, body)
  },
  /**
   * 删除甄选商品，带 version 校验；已有兑换记录保留商品名称快照。
   * @param {number|string} id 商品 id
   * @param {number} version 商品当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  remove(id, version) {
    return http.delete(`/admin/shop/products/${id}`, { params: { version } })
  },
  /**
   * 商品上架/下架，body 含 status 与 version。
   * @param {number|string} id 商品 id
   * @param {Object} body 含 status、version
   * @returns {Promise} axios 请求 Promise
   */
  updateProductStatus(id, body) {
    return http.put(`/admin/shop/products/${id}/status`, body)
  },
  /**
   * 拉取甄选商品分类列表。
   * @returns {Promise} axios 请求 Promise，成功时 data 为分类数组
   */
  categories() {
    return http.get('/admin/shop/categories')
  },
  /**
   * 新建甄选商品分类。
   * @param {Object} body 分类字段，如 name、sortOrder、status
   * @returns {Promise} axios 请求 Promise
   */
  createCategory(body) {
    return http.post('/admin/shop/categories', body)
  },
  /**
   * 更新甄选商品分类，body 需带 version。
   * @param {number|string} id 分类 id
   * @param {Object} body 分类字段，含 version
   * @returns {Promise} axios 请求 Promise
   */
  updateCategory(id, body) {
    return http.put(`/admin/shop/categories/${id}`, body)
  },
  /**
   * 删除甄选商品分类，带 version 校验；分类下商品自动移到其他分类。
   * @param {number|string} id 分类 id
   * @param {number} version 分类当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  removeCategory(id, version) {
    return http.delete(`/admin/shop/categories/${id}`, { params: { version } })
  },
  /**
   * 上传单张商品/凭证图片，返回可访问路径（商品图、规格图、积分凭证共用）。
   * @param {File} file 图片文件
   * @returns {Promise} axios 请求 Promise，成功时 data.path 为图片路径
   */
  upload(file) {
    const body = new FormData()
    body.append('file', file)
    return http.post('/admin/shop/products/image', body)
  },
  /**
   * 分页查询积分兑换记录，可按关键词筛选。
   * @param {Object} params 查询参数，如 page、size、keyword
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页兑换记录
   */
  redemptions(params) {
    return http.get('/admin/shop/redemptions', { params })
  },
  /**
   * 核销兑换单（标记已取货）。
   * @param {number|string} id 兑换单 id
   * @returns {Promise} axios 请求 Promise
   */
  verify(id) {
    return http.post(`/admin/shop/redemptions/${id}/redeem`)
  },
  /**
   * 取消兑换单，服务端退回积分与库存。
   * @param {number|string} id 兑换单 id
   * @returns {Promise} axios 请求 Promise
   */
  cancel(id) {
    return http.post(`/admin/shop/redemptions/${id}/cancel`)
  },
  /**
   * 拉取全部客户的积分余额（客户账号页合并展示用）。
   * @returns {Promise} axios 请求 Promise，成功时 data 为含 userId、balance 的数组
   */
  balances() {
    return http.get('/admin/shop/balances')
  },
  /**
   * 分页查询积分流水，可按关键词筛选。
   * @param {Object} params 查询参数，如 page、size、keyword
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页流水
   */
  ledger(params) {
    return http.get('/admin/shop/ledger', { params })
  },
  /**
   * 手动调整客户积分（下发须带凭证图路径），body 含 delta、reason、voucherPath。
   * @param {number|string} userId 客户 id
   * @param {Object} body 含 delta、reason、voucherPath
   * @returns {Promise} axios 请求 Promise，成功时 data 含 userId 与最新 balance
   */
  adjust(userId, body) {
    return http.post(`/admin/customers/${userId}/points`, body)
  },
  /**
   * 拉取甄选相关的咨询列表。
   * @returns {Promise} axios 请求 Promise
   */
  inquiries() {
    return http.get('/admin/shop/inquiries')
  },
  /**
   * 更新甄选咨询状态。
   * @param {number|string} id 咨询 id
   * @param {string} status 目标状态
   * @returns {Promise} axios 请求 Promise
   */
  updateInquiryStatus(id, status) {
    return http.put(`/admin/shop/inquiries/${id}/status`, { status })
  },
  /**
   * 拉取订单通知配置（订阅消息模板等）。
   * @returns {Promise} axios 请求 Promise
   */
  notifyConfig() {
    return http.get('/admin/shop/notify-config')
  },
  /**
   * 保存订单通知配置。
   * @param {Object} body 通知配置
   * @returns {Promise} axios 请求 Promise
   */
  updateNotifyConfig(body) {
    return http.put('/admin/shop/notify-config', body)
  },
  /**
   * 拉取通知绑定小程序码图片（blob，用于管理员扫码绑定接收通知）。
   * @returns {Promise} axios 请求 Promise，成功时 data 为图片 blob
   */
  notifyQrCode() {
    return http.get('/admin/shop/notify-qrcode', { responseType: 'blob' })
  },
  /**
   * 拉取已绑定的通知接收人列表。
   * @returns {Promise} axios 请求 Promise
   */
  notifyReceivers() {
    return http.get('/admin/shop/notify-receivers')
  },
  /**
   * 解绑指定通知接收人。
   * @param {number|string} id 接收人绑定 id
   * @returns {Promise} axios 请求 Promise
   */
  removeNotifyReceiver(id) {
    return http.delete(`/admin/shop/notify-receivers/${id}`)
  },
  /**
   * 分页查询甄选订单，可按关键词、状态筛选。
   * @param {Object} params 查询参数，如 page、size、keyword、status
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页订单列表
   */
  orders(params) {
    return http.get('/admin/shop/orders', { params })
  },
  /**
   * 更新甄选订单状态（流转范围由服务端校验）。
   * @param {number|string} id 订单 id
   * @param {string} status 目标状态
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的订单
   */
  updateOrderStatus(id, status) {
    return http.put(`/admin/shop/orders/${id}/status`, { status })
  },
  /**
   * 确认订单已线下收款，服务端按规则赠送积分（只赠一次）。
   * @param {number|string} id 订单 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的订单
   */
  markOrderPaid(id) {
    return http.post(`/admin/shop/orders/${id}/mark-paid`)
  },
  /**
   * 按核销码查询订单（核销前核对商品、金额、买家与状态）。
   * @param {string} code 核销码
   * @returns {Promise} axios 请求 Promise，成功时 data 为订单
   */
  verifyOrder(code) {
    return http.get(`/admin/shop/orders/verify/${encodeURIComponent(code)}`)
  },
  /**
   * 确认核销：订单变已核销，已核销的码服务端拦截重复核销。
   * @param {string} code 核销码
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的订单
   */
  redeemOrder(code) {
    return http.post('/admin/shop/orders/verify', { code })
  },
  /**
   * 发起订单退款（支持部分/多次退款，服务端校验剩余可退与状态机）。
   * @param {number|string} id 订单 id
   * @param {Object} body 退款金额、原因与幂等键
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的订单（含退款记录）
   */
  refundOrder(id, body) {
    return http.post(`/admin/shop/orders/${id}/refunds`, body)
  },
  /**
   * 对账一笔退款中记录（查微信退款状态更新订单）。
   * @param {number|string} id 订单 id
   * @param {number|string} refundId 退款记录 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的订单
   */
  syncRefund(id, refundId) {
    return http.post(`/admin/shop/orders/${id}/refunds/${refundId}/sync`)
  },
  /**
   * 拉取微信支付商户配置（敏感字段由服务端脱敏/不展示）。
   * @returns {Promise} axios 请求 Promise
   */
  payConfig() {
    return http.get('/admin/shop/pay-config')
  },
  /**
   * 保存微信支付商户配置。
   * @param {Object} body 支付配置
   * @returns {Promise} axios 请求 Promise
   */
  updatePayConfig(body) {
    return http.put('/admin/shop/pay-config', body)
  },
  /**
   * 保存支付赠积分规则（按金额赠积分的比例/门槛等）。
   * @param {Object} body 积分规则
   * @returns {Promise} axios 请求 Promise
   */
  updatePointsRule(body) {
    return http.put('/admin/shop/points-rule', body)
  },
  /**
   * 上传微信支付密钥文件（按 kind 区分私钥/证书等），multipart 提交。
   * @param {string} kind 密钥类型
   * @param {File} file 密钥文件
   * @returns {Promise} axios 请求 Promise
   */
  uploadPayKey(kind, file) {
    const formData = new FormData()
    formData.append('kind', kind)
    formData.append('file', file)
    return http.post('/admin/shop/pay-config/key', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
}

export const customerAdminApi = {
  /**
   * 分页查询客户账号，可按关键词筛选。
   * @param {Object} params 查询参数，如 page、size、keyword
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页客户列表
   */
  list(params) {
    return http.get('/admin/customers', { params })
  },
  /**
   * 拉取生日祝福配置（订阅消息模板 id 与祝福文案）。
   * @returns {Promise} axios 请求 Promise，成功时 data 含 templateId 与 blessing
   */
  birthdayConfig() {
    return http.get('/admin/customers/birthday-config')
  },
  /**
   * 保存生日祝福配置。
   * @param {Object} body 含 templateId、blessing
   * @returns {Promise} axios 请求 Promise
   */
  updateBirthdayConfig(body) {
    return http.put('/admin/customers/birthday-config', body)
  },
  /**
   * 给指定客户发送生日祝福订阅消息。
   * @param {number|string} customerId 客户 id
   * @returns {Promise} axios 请求 Promise，成功时 data.message 为结果提示
   */
  sendBirthdayBlessing(customerId) {
    return http.post(`/admin/customers/${customerId}/birthday-blessing`)
  },
  /**
   * 启用/停用客户账号，停用后该客户当前登录立即失效。
   * @param {number|string} customerId 客户 id
   * @param {string} status 目标状态 ACTIVE/DISABLED
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的客户
   */
  updateStatus(customerId, status) {
    return http.patch(`/admin/customers/${customerId}/status`, { status })
  },
  /**
   * 重置客户密码为临时密码，客户下次登录必须修改。
   * @param {number|string} customerId 客户 id
   * @param {string} initialPassword 8 至 72 位临时密码
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的客户
   */
  resetPassword(customerId, initialPassword) {
    return http.post(`/admin/customers/${customerId}/reset-password`, { initialPassword })
  },
}

export const analyticsApi = {
  /**
   * 拉取数据统计概览（汇总、趋势、热门作品与分类分布）。
   * @param {number} [days] 统计天数，默认 30
   * @returns {Promise} axios 请求 Promise，成功时 data 为统计概览
   */
  overview(days = 30) {
    return http.get('/admin/analytics/overview', { params: { days } })
  },
}

export const notificationApi = {
  /**
   * 分页查询后台站内消息，可只看未读。
   * @param {Object} [params] 分页与筛选参数，如 page、size、unreadOnly
   * @returns {Promise} axios 请求 Promise，成功时 data 含消息分页与 unreadCount
   */
  list(params = {}) {
    return http.get('/notifications', { params })
  },
  /**
   * 查询后台未读消息数，供布局导航角标展示。
   * @returns {Promise} axios 请求 Promise，成功时 data.unreadCount 为未读数
   */
  unreadCount() {
    return http.get('/notifications/unread-count')
  },
  /**
   * 将单条后台消息标记为已读，带版本号做并发校验。
   * @param {number|string} notificationId 消息 id
   * @param {number} version 消息当前版本号
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的消息
   */
  markRead(notificationId, version) {
    return http.post(`/notifications/${notificationId}/read`, { version })
  },
  /**
   * 将后台全部未读消息一键标记为已读。
   * @returns {Promise} axios 请求 Promise
   */
  markAllRead() {
    return http.post('/notifications/read-all')
  },
}
