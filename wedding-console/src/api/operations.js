import http from './http'

export const feedbackApi = {
  list(params = {}) {
    return http.get('/feedback', { params })
  },
  options() {
    return http.get('/feedback/options')
  },
  create(payload) {
    return http.post('/feedback', payload)
  },
  update(feedbackId, payload) {
    return http.put(`/feedback/${feedbackId}`, payload)
  },
  withdraw(feedbackId, version) {
    return http.delete(`/feedback/${feedbackId}`, { params: { version } })
  },
  remove(feedbackId, version) {
    return http.delete(`/admin/feedback/${feedbackId}`, { params: { version } })
  },
  reply(feedbackId, payload) {
    return http.put(`/feedback/${feedbackId}/reply`, payload)
  },
  approve(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/approve`, { version })
  },
  reject(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/reject`, payload)
  },
  offline(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/offline`, payload)
  },
  republish(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/republish`, { version })
  },
  approveReply(feedbackId, version) {
    return http.post(`/admin/feedback/${feedbackId}/reply/approve`, { version })
  },
  rejectReply(feedbackId, payload) {
    return http.post(`/admin/feedback/${feedbackId}/reply/reject`, payload)
  },
}

export const inquiryApi = {
  assignees() {
    return http.get('/admin/inquiries/assignees')
  },
  workflow(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}/workflow`, payload)
  },
  tasks() {
    return http.get('/admin/inquiries/tasks')
  },
  detail(leadId) {
    return http.get(`/admin/inquiries/${leadId}`)
  },
  options() {
    return http.get('/public/inquiries/options')
  },
  list(params = {}) {
    return http.get('/admin/inquiries', { params })
  },
  update(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}`, payload)
  },
  updateSiteVisit(leadId, payload) {
    return http.put(`/admin/inquiries/${leadId}/site-visit`, payload)
  },
}

export const homepageApi = {
  services() {
    return http.get('/admin/site/home/services')
  },
  updateServices(payload) {
    return http.put('/admin/site/home/services', payload)
  },
  options() {
    return http.get('/admin/site/home')
  },
  replace(items) {
    return http.put('/admin/site/home', { items })
  },
  carouselOptions() {
    return http.get('/admin/site/home/carousel')
  },
  replaceCarousel(items) {
    return http.put('/admin/site/home/carousel', { items })
  },
  about() {
    return http.get('/admin/site/home/about')
  },
  replaceAbout(payload) {
    return http.put('/admin/site/home/about', payload)
  },
}

export const shopApi = {
  products(params) {
    return http.get('/admin/shop/products', { params })
  },
  create(body) {
    return http.post('/admin/shop/products', body)
  },
  update(id, body) {
    return http.put(`/admin/shop/products/${id}`, body)
  },
  remove(id, version) {
    return http.delete(`/admin/shop/products/${id}`, { params: { version } })
  },
  updateProductStatus(id, body) {
    return http.put(`/admin/shop/products/${id}/status`, body)
  },
  categories() {
    return http.get('/admin/shop/categories')
  },
  createCategory(body) {
    return http.post('/admin/shop/categories', body)
  },
  updateCategory(id, body) {
    return http.put(`/admin/shop/categories/${id}`, body)
  },
  removeCategory(id, version) {
    return http.delete(`/admin/shop/categories/${id}`, { params: { version } })
  },
  upload(file) {
    const body = new FormData()
    body.append('file', file)
    return http.post('/admin/shop/products/image', body)
  },
  redemptions(params) {
    return http.get('/admin/shop/redemptions', { params })
  },
  verify(id) {
    return http.post(`/admin/shop/redemptions/${id}/redeem`)
  },
  cancel(id) {
    return http.post(`/admin/shop/redemptions/${id}/cancel`)
  },
  balances() {
    return http.get('/admin/shop/balances')
  },
  ledger(params) {
    return http.get('/admin/shop/ledger', { params })
  },
  adjust(userId, body) {
    return http.post(`/admin/customers/${userId}/points`, body)
  },
  inquiries() {
    return http.get('/admin/shop/inquiries')
  },
  updateInquiryStatus(id, status) {
    return http.put(`/admin/shop/inquiries/${id}/status`, { status })
  },
  notifyConfig() {
    return http.get('/admin/shop/notify-config')
  },
  updateNotifyConfig(body) {
    return http.put('/admin/shop/notify-config', body)
  },
  notifyQrCode() {
    return http.get('/admin/shop/notify-qrcode', { responseType: 'blob' })
  },
  notifyReceivers() {
    return http.get('/admin/shop/notify-receivers')
  },
  removeNotifyReceiver(id) {
    return http.delete(`/admin/shop/notify-receivers/${id}`)
  },
  orders(params) {
    return http.get('/admin/shop/orders', { params })
  },
  updateOrderStatus(id, status) {
    return http.put(`/admin/shop/orders/${id}/status`, { status })
  },
  markOrderPaid(id) {
    return http.post(`/admin/shop/orders/${id}/mark-paid`)
  },
  payConfig() {
    return http.get('/admin/shop/pay-config')
  },
  updatePayConfig(body) {
    return http.put('/admin/shop/pay-config', body)
  },
  updatePointsRule(body) {
    return http.put('/admin/shop/points-rule', body)
  },
  uploadPayKey(kind, file) {
    const formData = new FormData()
    formData.append('kind', kind)
    formData.append('file', file)
    return http.post('/admin/shop/pay-config/key', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
}

export const customerAdminApi = {
  list(params) {
    return http.get('/admin/customers', { params })
  },
  birthdayConfig() {
    return http.get('/admin/customers/birthday-config')
  },
  updateBirthdayConfig(body) {
    return http.put('/admin/customers/birthday-config', body)
  },
  sendBirthdayBlessing(customerId) {
    return http.post(`/admin/customers/${customerId}/birthday-blessing`)
  },
  updateStatus(customerId, status) {
    return http.patch(`/admin/customers/${customerId}/status`, { status })
  },
  resetPassword(customerId, initialPassword) {
    return http.post(`/admin/customers/${customerId}/reset-password`, { initialPassword })
  },
}

export const analyticsApi = {
  overview(days = 30) {
    return http.get('/admin/analytics/overview', { params: { days } })
  },
}

export const notificationApi = {
  list(params = {}) {
    return http.get('/notifications', { params })
  },
  unreadCount() {
    return http.get('/notifications/unread-count')
  },
  markRead(notificationId, version) {
    return http.post(`/notifications/${notificationId}/read`, { version })
  },
  markAllRead() {
    return http.post('/notifications/read-all')
  },
}
