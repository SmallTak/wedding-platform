import http from './http'

export const contentConfigApi = {
  /**
   * 拉取全部作品分类（后台配置用，含停用项）。
   * @returns {Promise} axios 请求 Promise，成功时 data 为分类数组
   */
  categories() {
    return http.get('/admin/content/categories')
  },
  /**
   * 新建作品分类。
   * @param {Object} payload 分类字段，如 name、description、sortOrder
   * @returns {Promise} axios 请求 Promise
   */
  createCategory(payload) {
    return http.post('/admin/content/categories', payload)
  },
  /**
   * 更新作品分类，payload 需带 version 做乐观锁校验。
   * @param {number|string} categoryId 分类 id
   * @param {Object} payload 分类字段，含 version、name、sortOrder、status
   * @returns {Promise} axios 请求 Promise
   */
  updateCategory(categoryId, payload) {
    return http.put(`/admin/content/categories/${categoryId}`, payload)
  },
  /**
   * 删除作品分类，带 version 校验；仍被作品集使用时服务端会拒绝。
   * @param {number|string} categoryId 分类 id
   * @param {number} version 分类当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  deleteCategory(categoryId, version) {
    return http.delete(`/admin/content/categories/${categoryId}`, { params: { version } })
  },

}

export const collectionApi = {
  /**
   * 拉取作品集表单所需的选项（当前为分类列表）。
   * @returns {Promise} axios 请求 Promise，成功时 data.categories 为分类数组
   */
  options() {
    return http.get('/collections/options')
  },
  /**
   * 按关键词/分类/排序分页查询作品集列表。
   * @param {Object} [params] 查询参数，如 page、size、keyword、categoryId、sort
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页作品集
   */
  list(params = {}) {
    return http.get('/collections', { params })
  },
  /**
   * 拉取单个作品集详情（不含照片批次，照片另走 photoApi.list）。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为作品集详情
   */
  get(collectionId) {
    return http.get(`/collections/${collectionId}`)
  },
  /**
   * 新建作品集（标题、描述、分类、标签）。
   * @param {Object} payload 作品集字段
   * @returns {Promise} axios 请求 Promise，成功时 data 为新建作品集
   */
  create(payload) {
    return http.post('/collections', payload)
  },
  /**
   * 更新作品集资料，payload 需带 version 做乐观锁校验。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 作品集字段，含 version
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的作品集
   */
  update(collectionId, payload) {
    return http.put(`/collections/${collectionId}`, payload)
  },
  /**
   * 删除作品集，带 version 校验；图片文件保留、作品集不再展示。
   * @param {number|string} collectionId 作品集 id
   * @param {number} version 作品集当前版本号
   * @returns {Promise} axios 请求 Promise
   */
  delete(collectionId, version) {
    return http.delete(`/collections/${collectionId}`, { params: { version } })
  },
  /**
   * 为作品集分配共同创作者（管理员操作），payload 含 version 与 creatorUserIds。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、creatorUserIds
   * @returns {Promise} axios 请求 Promise
   */
  assignCreators(collectionId, payload) {
    return http.put(`/admin/collections/${collectionId}/creators`, payload)
  },
  /**
   * 把作品集提交审核，带 version 校验；提交后进入待审核状态。
   * @param {number|string} collectionId 作品集 id
   * @param {number} version 作品集当前版本号
   * @returns {Promise} axios 请求 Promise，成功时 data 含 collection 与 photoBatch
   */
  submit(collectionId, version) {
    return http.post(`/collections/${collectionId}/submit`, { version })
  },
  /**
   * 拉取作品集的审核记录详情（字段与图片的审核进度、历史）。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为审核详情
   */
  review(collectionId) {
    return http.get(`/collections/${collectionId}/review`)
  },
}

export const photoApi = {
  /**
   * 拉取作品集下全部图片上传任务的状态，供上传进度轮询同步。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为上传任务数组
   */
  uploads(collectionId) {
    return http.get(`/collections/${collectionId}/photo-uploads`)
  },
  /**
   * 创建直传任务：提交文件元信息与 MD5，换取对象存储的直传授权。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 文件元信息，含 requestId、originalName、fileSize、contentType、contentMd5
   * @returns {Promise} axios 请求 Promise，成功时 data 含 job 与直传地址/请求头
   */
  prepareUpload(collectionId, payload) {
    return http.post(`/collections/${collectionId}/photo-uploads`, payload)
  },
  /**
   * 为已有上传任务重新换取直传授权（重试续传时使用）。
   * @param {number|string} collectionId 作品集 id
   * @param {number|string} id 上传任务 id
   * @returns {Promise} axios 请求 Promise，成功时 data 含 job 与直传地址/请求头
   */
  authorizeUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/authorize`)
  },
  /**
   * 直传完成后通知服务端确认落盘并进入图片处理队列。
   * @param {number|string} collectionId 作品集 id
   * @param {number|string} id 上传任务 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的任务
   */
  completeUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/complete`)
  },
  /**
   * 重试处理失败的上传任务（文件已落盘、仅重跑图片处理）。
   * @param {number|string} collectionId 作品集 id
   * @param {number|string} id 上传任务 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的任务
   */
  retryUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/retry`)
  },
  /**
   * 取消并移除未完成的上传任务。
   * @param {number|string} collectionId 作品集 id
   * @param {number|string} id 上传任务 id
   * @returns {Promise} axios 请求 Promise
   */
  cancelUpload(collectionId, id) {
    return http.delete(`/collections/${collectionId}/photo-uploads/${id}`)
  },
  /**
   * 拉取作品集的照片批次（照片列表、集合版本号与封面 id）。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 含 photos、collectionVersion、coverPhotoId
   */
  list(collectionId) {
    return http.get(`/collections/${collectionId}/photos`)
  },
  /**
   * 旧通道直传兜底：经应用服务器 multipart 上传图片（仅本地开发后端无直传时使用），超时放宽到 1 小时。
   * @param {number|string} collectionId 作品集 id
   * @param {File[]} files 待上传图片文件
   * @param {Function} [onUploadProgress] 上传进度回调
   * @returns {Promise} axios 请求 Promise
   */
  upload(collectionId, files, onUploadProgress) {
    const formData = new FormData()
    files.forEach((file) => formData.append('files', file))
    return http.post(`/collections/${collectionId}/photos`, formData, {
      timeout: 3600000,
      onUploadProgress,
    })
  },
  /**
   * 保存照片新顺序，payload 含 version 与按序排列的 photoIds。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、photoIds
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的照片批次
   */
  reorder(collectionId, payload) {
    return http.put(`/collections/${collectionId}/photos/order`, payload)
  },
  /**
   * 保存妆前/妆后对比图分组，payload 含 version 与 groups（每组 before/after 照片 id）。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、groups
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的照片批次
   */
  setCompare(collectionId, payload) {
    return http.put(`/collections/${collectionId}/photos/compare`, payload)
  },
  /**
   * 设置封面。可选 coverFocusX/Y 成对提交，heroPhotoId 指定详情横图，显式 null 清除。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、photoId
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的照片批次
   */
  setCover(collectionId, payload) {
    return http.put(`/collections/${collectionId}/cover`, payload)
  },
  /**
   * 从作品集移除单张照片（逻辑删除，物理文件保留），带 version 校验。
   * @param {number|string} collectionId 作品集 id
   * @param {number|string} photoId 照片 id
   * @param {number} version 作品集当前版本号
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的照片批次
   */
  delete(collectionId, photoId, version) {
    return http.delete(`/collections/${collectionId}/photos/${photoId}`, {
      params: { version },
    })
  },
}

export const reviewApi = {
  /**
   * 分页查询审核队列中的作品集，可按关键词、审核状态、发布状态筛选。
   * @param {Object} [params] 查询参数，如 page、size、keyword、reviewStatus、publishStatus
   * @returns {Promise} axios 请求 Promise，成功时 data 为分页审核队列
   */
  list(params = {}) {
    return http.get('/admin/reviews/collections', { params })
  },
  /**
   * 拉取单个作品集的审核详情（字段项、图片批次与审核历史）。
   * @param {number|string} collectionId 作品集 id
   * @returns {Promise} axios 请求 Promise，成功时 data 为审核详情
   */
  get(collectionId) {
    return http.get(`/admin/reviews/collections/${collectionId}`)
  },
  /**
   * 批量审核所选图片（通过/驳回），驳回时 payload 需带 reason。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、photoIds、decision、reason
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的审核详情
   */
  reviewPhotos(collectionId, payload) {
    return http.put(`/admin/reviews/collections/${collectionId}/photos`, payload)
  },
  /**
   * 批量审核所选字段（通过/驳回），驳回时 payload 需带 reason。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、reviewItemIds、decision、reason
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的审核详情
   */
  reviewFields(collectionId, payload) {
    return http.put(`/admin/reviews/collections/${collectionId}/fields`, payload)
  },
  /**
   * 通过作品集全部剩余待审核字段（整集通过）。
   * @param {number|string} collectionId 作品集 id
   * @param {number} version 作品集当前版本号
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的审核详情
   */
  approve(collectionId, version) {
    return http.post(`/admin/reviews/collections/${collectionId}/approve`, { version })
  },
  /**
   * 驳回作品集全部剩余待审核字段，payload 含 version 与 reason。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、reason
   * @returns {Promise} axios 请求 Promise，成功时 data 为更新后的审核详情
   */
  reject(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/reject`, payload)
  },
  /**
   * 发布（或重新上架）作品集，payload 含 version、可见性、访问密码与推荐/置顶/排序设置。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 发布设置
   * @returns {Promise} axios 请求 Promise
   */
  publish(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/publish`, payload)
  },
  /**
   * 下架已发布作品集，payload 含 version 与下架 reason。
   * @param {number|string} collectionId 作品集 id
   * @param {Object} payload 含 version、reason
   * @returns {Promise} axios 请求 Promise
   */
  offline(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/offline`, payload)
  },
  /**
   * 拉取管理员工作台概览（待审核、驳回、可发布、已发布计数与近期审核动态）。
   * @returns {Promise} axios 请求 Promise，成功时 data 为概览数据
   */
  dashboard() {
    return http.get('/admin/dashboard/overview')
  },
}
