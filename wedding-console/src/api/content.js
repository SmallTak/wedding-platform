import http from './http'

export const contentConfigApi = {
  categories() {
    return http.get('/admin/content/categories')
  },
  createCategory(payload) {
    return http.post('/admin/content/categories', payload)
  },
  updateCategory(categoryId, payload) {
    return http.put(`/admin/content/categories/${categoryId}`, payload)
  },
  deleteCategory(categoryId, version) {
    return http.delete(`/admin/content/categories/${categoryId}`, { params: { version } })
  },

}

export const collectionApi = {
  options() {
    return http.get('/collections/options')
  },
  list(params = {}) {
    return http.get('/collections', { params })
  },
  get(collectionId) {
    return http.get(`/collections/${collectionId}`)
  },
  create(payload) {
    return http.post('/collections', payload)
  },
  update(collectionId, payload) {
    return http.put(`/collections/${collectionId}`, payload)
  },
  delete(collectionId, version) {
    return http.delete(`/collections/${collectionId}`, { params: { version } })
  },
  assignCreators(collectionId, payload) {
    return http.put(`/admin/collections/${collectionId}/creators`, payload)
  },
  submit(collectionId, version) {
    return http.post(`/collections/${collectionId}/submit`, { version })
  },
  review(collectionId) {
    return http.get(`/collections/${collectionId}/review`)
  },
}

export const photoApi = {
  uploads(collectionId) {
    return http.get(`/collections/${collectionId}/photo-uploads`)
  },
  prepareUpload(collectionId, payload) {
    return http.post(`/collections/${collectionId}/photo-uploads`, payload)
  },
  authorizeUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/authorize`)
  },
  completeUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/complete`)
  },
  retryUpload(collectionId, id) {
    return http.post(`/collections/${collectionId}/photo-uploads/${id}/retry`)
  },
  cancelUpload(collectionId, id) {
    return http.delete(`/collections/${collectionId}/photo-uploads/${id}`)
  },
  list(collectionId) {
    return http.get(`/collections/${collectionId}/photos`)
  },
  upload(collectionId, files, onUploadProgress) {
    const formData = new FormData()
    files.forEach((file) => formData.append('files', file))
    return http.post(`/collections/${collectionId}/photos`, formData, {
      timeout: 3600000,
      onUploadProgress,
    })
  },
  reorder(collectionId, payload) {
    return http.put(`/collections/${collectionId}/photos/order`, payload)
  },
  setCompare(collectionId, payload) {
    return http.put(`/collections/${collectionId}/photos/compare`, payload)
  },
  setCover(collectionId, payload) {
    return http.put(`/collections/${collectionId}/cover`, payload)
  },
  delete(collectionId, photoId, version) {
    return http.delete(`/collections/${collectionId}/photos/${photoId}`, {
      params: { version },
    })
  },
}

export const reviewApi = {
  list(params = {}) {
    return http.get('/admin/reviews/collections', { params })
  },
  get(collectionId) {
    return http.get(`/admin/reviews/collections/${collectionId}`)
  },
  reviewPhotos(collectionId, payload) {
    return http.put(`/admin/reviews/collections/${collectionId}/photos`, payload)
  },
  reviewFields(collectionId, payload) {
    return http.put(`/admin/reviews/collections/${collectionId}/fields`, payload)
  },
  approve(collectionId, version) {
    return http.post(`/admin/reviews/collections/${collectionId}/approve`, { version })
  },
  reject(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/reject`, payload)
  },
  publish(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/publish`, payload)
  },
  offline(collectionId, payload) {
    return http.post(`/admin/reviews/collections/${collectionId}/offline`, payload)
  },
  dashboard() {
    return http.get('/admin/dashboard/overview')
  },
}
