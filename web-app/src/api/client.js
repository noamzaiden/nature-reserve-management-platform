import axios from 'axios'

// an empty value means the API is served from the same origin, as in the Docker setup
export const API_BASE = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

const TOKEN_KEY = 'reserve-web-token'
const REQUEST_TIMEOUT_MS = 20000

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY) || '',
  set: (token) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY)
}

export const api = axios.create({ baseURL: API_BASE, timeout: REQUEST_TIMEOUT_MS })

let unauthorizedHandler = null

// the app registers one handler that signs the user out when the token is rejected
export function onUnauthorized(handler) {
  unauthorizedHandler = handler
}

api.interceptors.request.use((config) => {
  const token = tokenStore.get()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginRequest = error.config?.url?.startsWith('/api/auth/')
    if (error.response?.status === 401 && !isLoginRequest && unauthorizedHandler) {
      unauthorizedHandler()
    }
    return Promise.reject(error)
  }
)

// a readable message for any failed request
export function errorMessage(error, fallback = 'Something went wrong.') {
  if (error?.response?.data?.message) {
    return error.response.data.message
  }
  if (error?.code === 'ECONNABORTED') {
    return 'The server took too long to respond. Try again.'
  }
  if (error && !error.response) {
    return 'Cannot reach the server. Check your connection.'
  }
  return fallback
}

// seconds until the token expires, or null when it cannot be read
export function tokenSecondsLeft(token) {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')))
    return payload.exp ? payload.exp - Math.floor(Date.now() / 1000) : null
  } catch {
    return null
  }
}

export function resolveMediaUrl(mediaUrl) {
  if (!mediaUrl) {
    return ''
  }
  if (/^https?:\/\//i.test(mediaUrl)) {
    return mediaUrl
  }
  return `${API_BASE}${mediaUrl.startsWith('/') ? mediaUrl : `/${mediaUrl}`}`
}
