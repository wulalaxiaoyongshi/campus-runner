import { AxiosError, AxiosResponse, InternalAxiosRequestConfig } from './types'
import { ElMessage } from 'element-plus'
import qs from 'qs'
import {
  NOT_LOGIN_CODE,
  NO_PERMISSION_CODE,
  SUCCESS_CODE,
  TOKEN_EXPIRED_CODE,
  TRANSFORM_REQUEST_DATA
} from '@/constants'
import { useUserStoreWithOut } from '@/store/modules/user'
import { objToFormData } from '@/utils'

const AUTH_ERROR_CODES = [NOT_LOGIN_CODE, TOKEN_EXPIRED_CODE, NO_PERMISSION_CODE, 401, 403]

/**
 * 默认请求拦截器。
 * 负责参数格式转换，并自动携带管理端 token。
 */
const defaultRequestInterceptors = (config: InternalAxiosRequestConfig) => {
  const userStore = useUserStoreWithOut()
  const token = userStore.getToken

  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  } else {
    delete config.headers.Authorization
  }

  if (
    config.method === 'post' &&
    config.headers['Content-Type'] === 'application/x-www-form-urlencoded'
  ) {
    config.data = qs.stringify(config.data)
  } else if (
    TRANSFORM_REQUEST_DATA &&
    config.method === 'post' &&
    config.headers['Content-Type'] === 'multipart/form-data' &&
    !(config.data instanceof FormData)
  ) {
    config.data = objToFormData(config.data)
  }

  if (config.method === 'get' && config.params) {
    let url = config.url as string
    url += '?'

    const keys = Object.keys(config.params)

    for (const key of keys) {
      if (config.params[key] !== void 0 && config.params[key] !== null) {
        url += `${key}=${encodeURIComponent(config.params[key])}&`
      }
    }

    url = url.substring(0, url.length - 1)

    config.params = {}
    config.url = url
  }

  return config
}

/**
 * 默认响应拦截器。
 * code = 200 时返回后端完整响应体。
 */
const defaultResponseInterceptors = (response: AxiosResponse) => {
  if (response?.config?.responseType === 'blob') {
    return response
  }

  const res = response.data

  if (res?.code === SUCCESS_CODE) {
    return res
  }

  if (AUTH_ERROR_CODES.includes(res?.code)) {
    const userStore = useUserStoreWithOut()
    userStore.clearUserInfo()
  }

  ElMessage.error(res?.message || '请求失败')

  return Promise.reject(res)
}

/**
 * HTTP 状态码错误处理。
 * 后端直接返回 401/403 时也要清理本地登录态。
 */
const defaultResponseInterceptorsCatch = (error: AxiosError) => {
  const status = error.response?.status
  const data = error.response?.data as IResponse | undefined
  const code = data?.code || status

  if (AUTH_ERROR_CODES.includes(code as number)) {
    const userStore = useUserStoreWithOut()
    userStore.clearUserInfo()
  }

  ElMessage.error(data?.message || error.message || '请求失败')

  return Promise.reject(error)
}

export { defaultRequestInterceptors, defaultResponseInterceptors, defaultResponseInterceptorsCatch }
