import axios from 'axios'

export const CUSTOMER_TOKEN_KEY = 'wedding_customer_token'
export const CUSTOMER_USER_KEY = 'wedding_customer_user'

const http = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(CUSTOMER_TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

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
  login(payload) {
    return http.post('/auth/login', payload)
  },
  register(payload) {
    return http.post('/auth/register', payload)
  },
  me() {
    return http.get('/auth/me')
  },
  updateProfile(payload) {
    return http.put('/account/customer-profile', payload)
  },
  changePassword(payload) {
    return http.put('/account/password', payload)
  },
}

export const customerFeedbackApi = {
  list(params = {}) {
    return http.get('/customer/feedback', { params })
  },
}

export const customerFavoriteApi = {
  list(params = {}) {
    return http.get('/customer/favorites', { params })
  },
  ids() {
    return http.get('/customer/favorites/ids')
  },
  add(collectionId) {
    return http.put(`/customer/favorites/${collectionId}`)
  },
  remove(collectionId) {
    return http.delete(`/customer/favorites/${collectionId}`)
  },
}

export const customerNotificationApi = {
  list(params = {}) {
    return http.get('/customer/notifications', { params })
  },
  unreadCount() {
    return http.get('/customer/notifications/unread-count')
  },
  markRead(notificationId, payload) {
    return http.post(`/customer/notifications/${notificationId}/read`, payload)
  },
  markAllRead() {
    return http.post('/customer/notifications/read-all')
  },
}

export default http
