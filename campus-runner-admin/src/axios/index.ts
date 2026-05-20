import service from './service'
import { CONTENT_TYPE } from '@/constants'

type RequestMethod = 'get' | 'post' | 'put' | 'delete' | 'patch'

type RequestOption = Omit<AxiosConfig, 'method'> & {
  method: RequestMethod
}

/**
 * 统一请求入口。
 *
 * 作用：
 * 1. 统一调用 service.request。
 * 2. 统一设置 Content-Type。
 * 3. token 在 axios 请求拦截器中自动注入。
 * 4. 支持 GET / POST / PUT / DELETE / PATCH。
 * 5. 支持 TypeScript 泛型，方便业务接口声明返回类型。
 */
const request = <T = any>(option: RequestOption): Promise<T> => {
  const { url, method, params, data, headers, responseType } = option

  return service.request({
    url,
    method,
    params,
    data,
    responseType,
    headers: {
      'Content-Type': CONTENT_TYPE,
      ...headers
    }
  }) as Promise<T>
}

export default {
  /**
   * GET 请求。
   */
  get: <T = any>(option: Omit<AxiosConfig, 'method'>) => {
    return request<T>({ method: 'get', ...option })
  },

  /**
   * POST 请求。
   */
  post: <T = any>(option: Omit<AxiosConfig, 'method'>) => {
    return request<T>({ method: 'post', ...option })
  },

  /**
   * DELETE 请求。
   */
  delete: <T = any>(option: Omit<AxiosConfig, 'method'>) => {
    return request<T>({ method: 'delete', ...option })
  },

  /**
   * PUT 请求。
   */
  put: <T = any>(option: Omit<AxiosConfig, 'method'>) => {
    return request<T>({ method: 'put', ...option })
  },

  /**
   * PATCH 请求。
   *
   * 这次 AdminUser 修改用户状态接口会用到：
   * PATCH /admin-api/v1/users/{userId}/status
   */
  patch: <T = any>(option: Omit<AxiosConfig, 'method'>) => {
    return request<T>({ method: 'patch', ...option })
  },

  /**
   * 取消指定请求。
   */
  cancelRequest: (url: string | string[]) => {
    return service.cancelRequest(url)
  },

  /**
   * 取消所有请求。
   */
  cancelAllRequest: () => {
    return service.cancelAllRequest()
  }
}
