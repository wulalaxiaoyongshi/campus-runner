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

/**
 * token 无效类错误码。
 *
 * 这些错误表示当前登录态已经不可继续使用，需要清理本地登录信息并跳转登录页。
 *
 * 说明：
 * 20001：未登录
 * 20002：token 已失效
 * 20004：token 无效，后端 ErrorCodeEnum 里有 TOKEN_INVALID
 * 401：HTTP 未认证
 */
const LOGIN_INVALID_CODES = [NOT_LOGIN_CODE, TOKEN_EXPIRED_CODE, 20004, 401]

/**
 * 无权限类错误码。
 *
 * 这些错误只表示当前账号权限不足，不应该清理 token，也不应该跳转登录页。
 *
 * 说明：
 * 20003：后端业务无权限
 * 403：HTTP 无权限
 */
const FORBIDDEN_CODES = [NO_PERMISSION_CODE, 403]

/**
 * 默认请求拦截器。
 *
 * 作用：
 * 1. 自动携带管理端 token。
 * 2. 处理 form-urlencoded。
 * 3. 处理 multipart/form-data。
 * 4. GET 参数拼接到 URL，保持模板原有风格。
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
      if (
        config.params[key] !== void 0 &&
        config.params[key] !== null &&
        config.params[key] !== ''
      ) {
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
 *
 * 后端返回结构：
 * {
 *   code: number,
 *   message: string,
 *   data: T,
 *   traceId: string,
 *   success: boolean
 * }
 *
 * 重要规则：
 * 1. code = 200，直接返回完整响应体。
 * 2. 未登录 / token 过期 / token 无效，清理登录态。
 * 3. 无权限，只提示，不清理登录态。
 */
const defaultResponseInterceptors = (response: AxiosResponse) => {
  if (response?.config?.responseType === 'blob') {
    return response
  }

  const res = response.data
  const code = res?.code

  if (code === SUCCESS_CODE) {
    return res
  }

  /**
   * 登录态失效：
   * 清理 token、用户信息、动态路由，然后跳登录页。
   */
  if (LOGIN_INVALID_CODES.includes(code)) {
    const userStore = useUserStoreWithOut()
    userStore.clearUserInfo()

    ElMessage.error(res?.message || '登录已失效，请重新登录')
    return Promise.reject(res)
  }

  /**
   * 无权限：
   * 只提示，不退出登录。
   *
   * 这是本次修复的核心。
   * 普通管理员点到无权限按钮或接口时，不应该被踢回登录页。
   */
  if (FORBIDDEN_CODES.includes(code)) {
    ElMessage.error(res?.message || '无权限访问')
    return Promise.reject(res)
  }

  ElMessage.error(res?.message || '请求失败')

  return Promise.reject(res)
}

/**
 * HTTP 状态码错误处理。
 *
 * 注意：
 * 1. HTTP 401 才清理登录态。
 * 2. HTTP 403 只提示无权限，不清理登录态。
 */
const defaultResponseInterceptorsCatch = (error: AxiosError) => {
  const status = error.response?.status
  const data = error.response?.data as IResponse | undefined
  const code = data?.code || status

  if (LOGIN_INVALID_CODES.includes(code as number)) {
    const userStore = useUserStoreWithOut()
    userStore.clearUserInfo()

    ElMessage.error(data?.message || '登录已失效，请重新登录')
    return Promise.reject(error)
  }

  if (FORBIDDEN_CODES.includes(code as number)) {
    ElMessage.error(data?.message || '无权限访问')
    return Promise.reject(error)
  }

  ElMessage.error(data?.message || error.message || '请求失败')

  return Promise.reject(error)
}

export { defaultRequestInterceptors, defaultResponseInterceptors, defaultResponseInterceptorsCatch }
