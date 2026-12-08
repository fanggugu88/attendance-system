import axios from 'axios'

const TOKEN_KEY = 'att_token'
let notifier = (msg) => console.warn(msg)

export function setNotifier(fn) {
  notifier = fn
}

const http = axios.create({ baseURL: '', timeout: 20000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && typeof body.code !== 'undefined') {
      if (body.code !== 0) {
        notifier(body.message || '操作失败')
        return Promise.reject(new Error(body.message || '操作失败'))
      }
      return body.data
    }
    return body
  },
  (error) => {
    const status = error.response && error.response.status
    const msg = (error.response && error.response.data && error.response.data.message) || error.message
    if (status === 401) {
      localStorage.removeItem(TOKEN_KEY)
      notifier('登录已过期，请重新登录')
      setTimeout(() => window.location.reload(), 600)
    } else {
      notifier(msg || '网络异常，请检查服务是否启动')
    }
    return Promise.reject(error)
  }
)

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY)
}

export const api = {
  get: (url, params) => http.get(url, { params }),
  post: (url, data) => http.post(url, data),
  put: (url, data) => http.put(url, data),
  del: (url) => http.delete(url)
}

export function download(url, filename) {
  const token = localStorage.getItem(TOKEN_KEY)
  const full = url + (url.includes('?') ? '&' : '?') + 'token=' + encodeURIComponent(token || '')
  const link = document.createElement('a')
  link.href = full
  link.download = filename || ''
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
}
