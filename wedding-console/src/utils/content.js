const errorMessages = {
  CATEGORY_NAME_EXISTS: '分类名称已存在',
  TAG_NAME_EXISTS: '标签名称已存在',
  CATEGORY_VERSION_CONFLICT: '分类已被其他人修改，请刷新后重试',
  TAG_VERSION_CONFLICT: '标签已被其他人修改，请刷新后重试',
  CATEGORY_IN_USE: '该分类仍被作品集使用，请先调整相关作品集',
  TAG_IN_USE: '该标签仍被作品集使用，请先调整相关作品集',
  CREATOR_VERSION_CONFLICT: '创作者账号已被其他人修改，请刷新后重试',
  COLLECTION_VERSION_CONFLICT: '作品集已被其他人修改，页面将重新加载',
  COLLECTION_PUBLISHED_LOCKED: '已发布作品集需先下架后再修改或删除',
  COLLECTION_CATEGORY_INVALID: '请选择当前启用的分类',
  COLLECTION_TAG_INVALID: '选择的标签包含已停用或无效项',
  COLLECTION_CREATOR_INVALID: '选择的共同创作者不存在、已停用或账号无效',
  IMAGE_BATCH_INVALID: '请选择 1 至 50 张有效图片',
  IMAGE_EMPTY: '图片文件为空',
  IMAGE_TOO_LARGE: '单张图片不能超过 50 MB',
  IMAGE_FORMAT_UNSUPPORTED: '仅支持真实格式为 JPEG 或 PNG 的图片',
  IMAGE_DIMENSIONS_INVALID: '图片尺寸超出处理范围',
  UPLOAD_NOT_RECEIVED: '图片尚未上传完成，请重试',
  UPLOAD_CONTENT_MISMATCH: '上传内容与所选图片不一致，请重新选择',
  UPLOAD_REQUEST_CONFLICT: '上传任务与所选图片不一致，请重新选择',
  UPLOAD_QUEUE_FULL: '待完成任务已达 50 张，请先完成或移除部分任务',
  UPLOAD_EXPIRED: '上传任务已过期，请重新选择图片',
  UPLOAD_STATE_CONFLICT: '当前任务无法重试，请移除任务后重新选择图片',
  UPLOAD_NOT_FOUND: '上传任务不存在或无权访问',
  MEDIA_UNAVAILABLE: '图片存储暂时不可用，请稍后重试',
  PHOTO_ORDER_INVALID: '图片顺序已变化，请重新加载后排序',
  COVER_PHOTO_INVALID: '所选封面图片不属于当前作品集',
  COLLECTION_PHOTOS_REQUIRED: '请先上传至少一张作品图片',
  COLLECTION_COVER_REQUIRED: '请先设置作品集封面',
  COLLECTION_PHOTOS_NOT_APPROVED: '作品集中仍有未通过审核的图片',
  COLLECTION_FIELDS_NOT_APPROVED: '作品集仍有字段未通过审核',
  COLLECTION_NOT_PENDING: '当前作品集不在待审核状态',
  COLLECTION_ALREADY_PENDING: '当前作品集已经提交审核',
  COLLECTION_NOT_READY: '作品集内容已发生变化，请重新提交并审核通过后再上架',
  COLLECTION_NOT_PUBLISHED: '当前作品集尚未发布',
  REJECTION_REASON_REQUIRED: '驳回时必须填写原因',
  PHOTO_REVIEW_SELECTION_INVALID: '请选择当前作品集中的待审核图片',
  REVIEW_ITEM_SELECTION_INVALID: '请选择当前版本中的待审核字段',
  NO_PENDING_FIELDS: '当前没有待审核字段',
  NO_REVIEW_CHANGES: '请先修改被驳回内容或新增待审内容',
  ACCESS_PASSWORD_INVALID: '访问密码需为 6 至 64 个字符，且不能超过 72 字节',
  FEEDBACK_VERSION_CONFLICT: '评价已被其他人修改，请刷新后重试',
  FEEDBACK_REPLY_VERSION_CONFLICT: '回复已被其他人修改，请刷新后重试',
  FEEDBACK_PUBLISHED_LOCKED: '已公开或已下架评价不能继续编辑',
  FEEDBACK_WITHDRAW_LOCKED: '已公开或已下架评价不能撤回',
  FEEDBACK_EDIT_ACCESS_DENIED: '只有管理员或原提交人可以修改、撤回该评价',
  FEEDBACK_REPLY_PUBLISHED_LOCKED: '已通过的公开回复不能继续编辑',
  FEEDBACK_NOT_OFFLINE: '只有已通过且已下架的评价才能重新公开',
  FEEDBACK_NOT_PUBLISHED: '只有已公开的评价才能下架',
  FEEDBACK_NOT_PENDING: '当前评价不在待审核状态',
  FEEDBACK_REPLY_NOT_PENDING: '当前回复不在待审核状态',
  FEEDBACK_REPLY_NOT_AVAILABLE: '只有已公开的评价才能回复',
  FEEDBACK_CREATOR_NOT_IN_COLLECTION: '所选创作者不属于该作品集',
  FEEDBACK_CREATOR_INVALID: '所选创作者不存在或已停用',
  FEEDBACK_ACCESS_DENIED: '无权操作该评价',
  FEEDBACK_NOT_FOUND: '评价不存在或已删除',
  FEEDBACK_REPLY_NOT_FOUND: '回复不存在或已删除',
  COLLECTION_NOT_FOUND: '作品集不存在或已删除',
  CUSTOMER_ACCOUNT_REQUIRED: '只有客户账号可以查看客户评价',
  ACCOUNT_NOT_FOUND: '账号不存在，请重新登录',
  PAGE_INVALID: '分页参数不正确',
  INQUIRY_VERSION_CONFLICT: '咨询线索已被其他人更新，请刷新后重试',
  INQUIRY_DATE_RANGE_INVALID: '开始日期不能晚于结束日期',
  INQUIRY_WORKFLOW_INVALID: '请确认负责人、下一步安排和未来的跟进时间',
  INQUIRY_CUSTOMER_MESSAGE_REQUIRED: '请填写适合客户阅读的进度或结束说明',
  INQUIRY_ASSIGNEE_UNAVAILABLE: '此负责人已不可用，请重新选择接待负责人',
  INQUIRY_NOT_FOUND: '此咨询已不存在，请返回列表刷新',
  LIFECYCLE_VERSION_CONFLICT: '业务记录已更新，输入已保留，请刷新业务记录后核对再提交',
  REQUEST_CONFLICT: '此提交编号已用于其他内容，请刷新记录核对结果后重新操作',
  LIFECYCLE_STATE_INVALID: '当前阶段不允许此操作，请先完成页面提示的下一步',
  QUOTE_INVALID: '请核对方案范围、金额、日期及条款',
  QUOTE_UNAVAILABLE: '方案已过期或被替换，请刷新后选择最新版本',
  SCHEDULE_MISMATCH: '核实日期与场地必须匹配客户确认的方案或已批准的改期',
  PAYMENT_STAGE_INVALID: '当前阶段不允许此款项，请核对方案、档期及已收款记录',
  CUSTOMER_INQUIRY_REQUIRED: '此咨询未关联客户账号，请使用原咨询跟进功能',
  PAYMENT_SETTLEMENT_REQUIRED: '关联款项尚未结清，需由财务核对付款或退款结果后再修订方案',
  LIFECYCLE_PROGRESS_REQUIRED: '这笔订单的服务进度沿用原记录，这里不再单独修改。',
  SITE_VISIT_DETAILS_REQUIRED: '请填写勘场时间、地址和执行人',
  SITE_VISIT_NOTE_REQUIRED: '请填写勘场结果或取消原因',
  SITE_VISIT_STATUS_INVALID: '已有勘场记录请使用取消状态，不能重置为未申请',
  HOMEPAGE_FEATURE_TARGET_INVALID: '首页推荐只能选择当前公开发布的内容',
  HOMEPAGE_FEATURE_LIMIT: '首页最多推荐 6 条评价',
  HOMEPAGE_FEATURE_DUPLICATE: '同一内容不能重复加入首页推荐',
  HOMEPAGE_CAROUSEL_TARGET_INVALID: '轮播只能选择已审核、公开发布的作品照片',
  HOMEPAGE_CAROUSEL_DUPLICATE: '同一张照片不能重复加入首页轮播',
  VERSION_CONFLICT: '数据已被其他人修改，请刷新后重试',
  VALIDATION_ERROR: '提交内容不完整或格式不正确',
  INVALID_CREDENTIALS: '手机号或密码不正确',
  MOBILE_EXISTS: '该手机号已注册',
  CURRENT_PASSWORD_INVALID: '当前密码不正确',
  PASSWORD_UNCHANGED: '新密码不能与当前密码相同',
  ADMIN_REQUIRED: '只有管理员可以执行此操作',
  NOT_CREATOR: '只有创作者账号可以执行此操作',
  NOT_CUSTOMER: '只有客户账号可以执行此操作',
  ROLE_MISSING: '账号缺少角色配置，请联系管理员',
  COLLECTION_ACCESS_DENIED: '无权访问该作品集',
  ANALYTICS_ACCESS_DENIED: '无权查看数据统计',
  ANALYTICS_RANGE_INVALID: '统计周期不正确',
  ANALYTICS_TARGET_INVALID: '统计对象不正确',
  ANALYTICS_TARGET_REQUIRED: '请选择统计对象',
  AVATAR_NOT_FOUND: '头像不存在',
  AVATAR_PATH_INVALID: '头像路径不正确',
  AVATAR_STORE_FAILED: '头像保存失败，请重试',
  AVATAR_TOO_LARGE: '头像文件过大',
  AVATAR_TYPE_INVALID: '头像格式不正确',
  BIRTH_DATE_INVALID: '出生日期不正确',
  BRAND_PROFILE_NOT_FOUND: '品牌资料不存在',
  BRAND_PROFILE_VERSION_CONFLICT: '品牌资料已被其他人修改，请刷新后重试',
  CATEGORY_NOT_FOUND: '分类不存在或已删除',
  CATEGORY_SERVICE_LINKED: '该分类仍关联服务项目，请先解除关联',
  COLLECTION_CREATORS_DUPLICATED: '共同创作者不能重复',
  COLLECTION_TAGS_DUPLICATED: '标签不能重复',
  COMPARE_GROUP_INVALID: '对比图标记不正确',
  CONTENT_ACCESS_INVALID: '访问密码不正确',
  CONTENT_ACCESS_RATE_LIMITED: '尝试次数过多，请稍后再试',
  CONTENT_ACCESS_REQUIRED: '该内容需要访问密码',
  DIRECT_UPLOAD_UNAVAILABLE: '直传暂时不可用，请稍后重试',
  FAVORITE_LIMIT: '收藏数量已达上限，请先整理收藏',
  FEEDBACK_COLLECTION_NO_CREATOR: '该作品集暂无创作者，请先添加创作者',
  FEEDBACK_COLLECTION_NOT_PUBLIC: '该评价所属作品集不是公开状态，请先改为公开再通过评价',
  HOMEPAGE_ACCESS_DENIED: '无权编辑首页运营',
  IMAGE_FORMAT_INVALID: '图片格式不正确',
  IMAGE_PATH_INVALID: '图片路径不正确',
  IMAGE_PROCESS_FAILED: '图片处理失败，请重试',
  IMAGE_REFERER_INVALID: '图片来源校验失败',
  IMAGE_REFERER_REQUIRED: '图片来源校验失败',
  INQUIRY_ACCESS_DENIED: '无权操作该咨询',
  INQUIRY_CODE_UNAVAILABLE: '咨询编号暂时不可用，请稍后重试',
  INQUIRY_DATE_CONFLICT: '咨询日期冲突，请调整后重试',
  INQUIRY_RATE_LIMITED: '操作太频繁，请稍后再试',
  INQUIRY_SNAPSHOT_FAILED: '咨询保存失败，请重试',
  INVALID_PAYMENT_NOTIFICATION: '支付通知校验失败',
  KEY_FILE_EMPTY: '密钥文件为空',
  KEY_FILE_TOO_LARGE: '密钥文件过大',
  KEY_KIND_INVALID: '密钥类型不正确',
  KEY_SAVE_FAILED: '密钥保存失败，请重试',
  MEDIA_NOT_FOUND: '图片不存在或已删除',
  ORDER_SNAPSHOT_FAILED: '订单保存失败，请重试',
  VERIFY_CODE_NOT_FOUND: '核销码不存在，请核对后重试',
  VERIFY_CODE_USED: '该核销码已核销，不能重复核销',
  VERIFY_ORDER_NOT_PAID: '这张订单当前状态不能核销',
  PAYMENT_NOT_CONFIGURED: '微信支付尚未配置',
  PAYMENT_UNAVAILABLE: '支付暂时不可用，请稍后重试',
  PHOTO_NOT_FOUND: '图片不存在或已删除',
  PHOTO_REVIEW_REVISION_MISSING: '图片审核版本缺失，请刷新后重试',
  PRODUCT_IMAGE_INVALID: '商品图片不正确',
  PRODUCT_IMAGE_REQUIRED: '商品必须上传至少一张主图',
  PRODUCT_IMAGE_STORE_FAILED: '商品图片保存失败，请重试',
  PRODUCT_IMAGE_TOO_LARGE: '商品图片过大',
  PROFESSIONAL_ROLE_INVALID: '职业角色不正确',
  PROFILE_VERSION_CONFLICT: '资料已被其他人修改，请刷新后重试',
  PUBLIC_COLLECTION_NOT_FOUND: '作品集不存在或未公开',
  PUBLIC_IMAGE_NOT_FOUND: '图片不存在或未公开',
  QRCODE_GENERATE_FAILED: '小程序码生成失败，请重试',
  SERVICE_CONFIG_INVALID: '服务配置不正确',
  SERVICE_CONFIG_UNAVAILABLE: '服务配置暂时不可用',
  SITE_VISIT_NOT_REQUESTED: '该咨询尚未申请勘场',
  TAG_NOT_FOUND: '标签不存在或已删除',
  USER_NOTIFICATION_ACCESS_DENIED: '无权操作该消息',
  USER_NOTIFICATION_NOT_FOUND: '消息不存在或已删除',
  USER_NOTIFICATION_VERSION_CONFLICT: '消息已被其他人修改，请刷新后重试',
  WECHAT_PAYMENT_ERROR: '微信支付失败，请稍后重试',
}

/**
 * 把接口错误转成用户可读的中文提示：优先按错误码查映射表，其次用服务端 message，最后用兜底文案。
 * @param {Object} error axios 错误对象
 * @param {string} [fallback] 无映射时的兜底提示，默认「操作失败」
 * @returns {string} 可直接展示的中文提示
 */
export function apiErrorMessage(error, fallback = '操作失败') {
  const code = error.response?.data?.code
  return errorMessages[code] || error.response?.data?.message || fallback
}

/**
 * 判断错误是否为乐观锁版本冲突，命中时调用方应刷新数据后重试。
 * @param {Object} error axios 错误对象
 * @returns {boolean} 是否为版本冲突
 */
export function isVersionConflict(error) {
  return [
    'VERSION_CONFLICT',
    'COLLECTION_VERSION_CONFLICT',
    'CATEGORY_VERSION_CONFLICT',
    'TAG_VERSION_CONFLICT',
    'CREATOR_VERSION_CONFLICT',
    'FEEDBACK_VERSION_CONFLICT',
    'FEEDBACK_REPLY_VERSION_CONFLICT',
    'INQUIRY_VERSION_CONFLICT',
  ].includes(error.response?.data?.code)
}

/**
 * 把日期值格式化为中文日期（年月日），空值显示「-」。
 * @param {*} value 日期字符串/时间戳
 * @returns {string} 格式化后的日期或「-」
 */
export function formatDate(value) {
  if (!value) return '-'
  return new Intl.DateTimeFormat('zh-CN').format(new Date(value))
}

/**
 * 把日期时间值格式化为中文日期时间（年月日时分），空值显示「-」。
 * @param {*} value 日期时间字符串/时间戳
 * @returns {string} 格式化后的日期时间或「-」
 */
export function formatDateTime(value) {
  if (!value) return '-'
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}

/**
 * 把字节数格式化为 B/KB/MB（保留一位小数），非有限数字显示「-」。
 * @param {number} bytes 字节数
 * @returns {string} 可读文件大小或「-」
 */
export function formatFileSize(bytes) {
  if (!Number.isFinite(bytes)) return '-'
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

/**
 * 作品集可见性枚举到中文标签的映射（隐藏/公开/密码访问）。
 */
export const visibilityLabels = {
  HIDDEN: '隐藏',
  PUBLIC: '公开',
  PASSWORD: '密码访问',
}

/**
 * 作品集审核状态枚举到中文标签的映射。
 */
export const reviewStatusLabels = {
  DRAFT: '草稿',
  PENDING: '待审核',
  PARTIALLY_REJECTED: '部分驳回',
  APPROVED: '已通过',
  REJECTED: '已驳回',
}

/**
 * 单项审核（字段/图片）状态枚举到中文标签的映射。
 */
export const reviewItemStatusLabels = {
  PENDING: '待审核',
  APPROVED: '已通过',
  REJECTED: '已驳回',
  REMOVED: '已移除',
}

/**
 * 审核任务状态枚举到中文标签的映射。
 */
export const reviewTaskStatusLabels = {
  PENDING: '待审核',
  PARTIALLY_REJECTED: '部分驳回',
  APPROVED: '已完成',
  CANCELLED: '已撤回',
}

/**
 * 发布状态枚举到中文标签的映射（未发布/可发布/已发布/已下架）。
 */
export const publishStatusLabels = {
  UNPUBLISHED: '未发布',
  READY: '可发布',
  PUBLISHED: '已发布',
  OFFLINE: '已下架',
}

/**
 * 按状态值返回标签配色语义：成功类 positive、失败类 negative、进行中 warning，其余 neutral。
 * @param {string} value 状态枚举值
 * @returns {string} 配色语义：positive/negative/warning/neutral
 */
export function statusTone(value) {
  if (['ACTIVE', 'APPROVED', 'READY', 'PUBLISHED', 'PUBLIC', 'COMPLETED'].includes(value)) return 'positive'
  if (['REJECTED', 'PARTIALLY_REJECTED', 'DISABLED', 'INVALID'].includes(value)) return 'negative'
  if (['PENDING', 'NEW', 'FOLLOWING'].includes(value)) return 'warning'
  return 'neutral'
}
