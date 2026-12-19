import axios from 'axios'
import { useAuthStore } from '../stores/auth'

const http = axios.create({ baseURL: '/api', timeout: 12000, allowAbsoluteUrls: false })

http.interceptors.request.use(config => {
  const token = useAuthStore().currentToken()
  if (token && !config.url.startsWith('/auth/')) config.headers.set('Authorization', 'Bearer ' + token)
  return config
})

http.interceptors.response.use(
  response => response.status === 204 ? undefined : response.data.data,
  error => {
    const status = error.response?.status
    if (status === 401) useAuthStore().expire(error.config?.headers?.get('Authorization'))
    // Keep request bodies, bearer headers and backend diagnostics out of the UI.
    return Promise.reject(Object.assign(new Error('API request failed'), { status }))
  },
)

export const login = credentials => http.post('/auth/login', credentials)
export const register = fields => http.post('/auth/register', fields)
export const getPosts = () => http.get('/posts')
export const getPost = id => http.get(`/posts/${id}`)
export const createPost = content => http.post('/posts', { content, image: null })
export const updatePost = (id, content, image) => http.put(`/posts/${id}`, { content, image })
export const deletePost = id => http.delete(`/posts/${id}`)
export const getComments = id => http.get(`/posts/${id}/comments`)
export const createComment = (id, content) => http.post(`/posts/${id}/comments`, { content })
