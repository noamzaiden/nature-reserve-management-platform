import { api } from './client'

const data = (request) => request.then((response) => response.data)

export const authApi = {
  login: (form) => data(api.post('/api/auth/login', form)),
  signup: (form) => data(api.post('/api/auth/signup', form)),
  me: () => data(api.get('/api/auth/me'))
}

export const adminApi = {
  managers: () => data(api.get('/api/admin/users')),
  reserves: (params) => data(api.get('/api/admin/reserves', { params })),
  reserveDetail: (reserveId) => data(api.get(`/api/admin/reserves/${reserveId}`)),
  reservePois: (reserveId) => data(api.get(`/api/public/reserves/${reserveId}/pois`)),
  assignReserve: (reserveId, body) => data(api.patch(`/api/admin/reserves/${reserveId}/assignment`, body)),
  requests: () => data(api.get('/api/admin/reserve-requests')),
  updateRequestStatus: (requestId, status) => data(api.patch(`/api/admin/reserve-requests/${requestId}`, null, { params: { status } }))
}

export const managerApi = {
  reserves: () => data(api.get('/api/reserves')),
  inactiveSuggestions: () => data(api.get('/api/reserves/inactive-suggestions')),
  requests: () => data(api.get('/api/reserve-requests/mine')),
  createRequest: (form) => data(api.post('/api/reserve-requests', form))
}

export const eventApi = {
  list: () => data(api.get('/api/events')),
  create: (body) => data(api.post('/api/events', body)),
  updateDetails: (eventId, body) => data(api.patch(`/api/events/${eventId}`, body)),
  updateStatus: (eventId, status) => data(api.patch(`/api/events/${eventId}/status`, null, { params: { status } })),
  updatePriority: (eventId, priority) => data(api.patch(`/api/events/${eventId}/priority`, null, { params: { priority } })),
  updatePublished: (eventId, published) => data(api.patch(`/api/events/${eventId}/publish`, null, { params: { published } })),
  history: (eventId) => data(api.get(`/api/events/${eventId}/history`)),
  assignRanger: (eventId, rangerId, instructions) => data(api.patch(`/api/events/${eventId}/assignment`, { rangerId, instructions }))
}

export const rangerApi = {
  list: () => data(api.get('/api/rangers')),
  create: (body) => data(api.post('/api/rangers', body)),
  update: (rangerId, body) => data(api.put(`/api/rangers/${rangerId}`, body)),
  updateStatus: (rangerId, status) => data(api.patch(`/api/rangers/${rangerId}/status`, null, { params: { status } })),
  remove: (rangerId) => data(api.delete(`/api/rangers/${rangerId}`)),
  saveAccount: (rangerId, body) => data(api.put(`/api/rangers/${rangerId}/account`, body)),
  setAccountEnabled: (rangerId, enabled) => data(api.patch(`/api/rangers/${rangerId}/account`, null, { params: { enabled } })),
  removeAccount: (rangerId) => data(api.delete(`/api/rangers/${rangerId}/account`))
}

export const notificationApi = {
  inbox: () => data(api.get('/api/notifications')),
  markRead: (ids) => data(api.post('/api/notifications/read', ids ? { ids } : {}))
}

export const poiApi = {
  list: (reserveId) => data(api.get(`/api/reserves/${reserveId}/pois`)),
  create: (reserveId, body) => data(api.post(`/api/reserves/${reserveId}/pois`, body)),
  update: (reserveId, poiId, body) => data(api.put(`/api/reserves/${reserveId}/pois/${poiId}`, body)),
  remove: (reserveId, poiId) => data(api.delete(`/api/reserves/${reserveId}/pois/${poiId}`)),
  types: (reserveId) => data(api.get(`/api/reserves/${reserveId}/poi-types`)),
  createType: (reserveId, name) => data(api.post(`/api/reserves/${reserveId}/poi-types`, { name }))
}
