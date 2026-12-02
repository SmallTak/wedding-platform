import http from './http'
export const reservationApi = {
  settings: () => http.get('/admin/reservation-settings'),
  updateSettings: body => http.put('/admin/reservation-settings', body),
  list: params => http.get('/admin/reservations', { params }),
  detail: no => http.get(`/admin/reservations/${encodeURIComponent(no)}`),
  sync: no => http.post(`/admin/reservations/${encodeURIComponent(no)}/sync`),
  progress: (no, body) => http.put(`/admin/reservations/${encodeURIComponent(no)}/progress`, body),
  review: (no, body) => http.post(`/admin/reservations/${encodeURIComponent(no)}/refund-review`, body),
}
