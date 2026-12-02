import http from './http'

const base = id => `/admin/inquiries/${encodeURIComponent(id)}/lifecycle`
export const inquiryBusinessApi = {
  detail: id => http.get(base(id)),
  quote: (id, body) => http.post(`${base(id)}/quotes`, body),
  schedule: (id, body) => http.put(`${base(id)}/schedule`, body),
  execution: (id, body) => http.put(`${base(id)}/execution`, body),
  resolve: (id, requestId, body) => http.put(`${base(id)}/requests/${encodeURIComponent(requestId)}/resolve`, body),
}
