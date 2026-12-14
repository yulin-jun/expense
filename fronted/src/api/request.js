import axios from 'axios'
import { ElMessage } from 'element-plus'

import { clearAuth, getToken, redirectToLogin } from '@/utils/auth'

/**
 * 统一 HTTP 客户端
 *
 * 约定（与后端 com.backend.entity.Result 对齐）：
 *   { code: 0, message: '操作成功', data: T }   业务成功
 *   { code: 1, message: 'xxx' }                业务失败，HTTP 状态仍为 200
 *   HTTP 401                                    令牌缺失/失效（LoginInterceptor 直接返回 401）
 *
 * 拦截器行为：成功时直接把 Result.data 交给调用方，业务失败时抛出 Error，
 * 使页面只处理「数据」与「异常」两种情况，无需层层判断 code。
 */

const request = axios.create({
  // 后端接口统一挂在 /api 前缀下；开发与生产一致，无需改写
  baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api',
  timeout: 15000
})

/**
 * 构造 application/x-www-form-urlencoded 请求体
 *
 * 后端 UserController 的方法参数未加 @RequestBody（如 register(String username, String password)），
 * Spring MVC 按 @RequestParam 语义从 query 或表单体绑定，传 JSON 会绑定失败。
 *
 * @param {Record<string, unknown>} data
 * @returns {URLSearchParams}
 */
export function toForm(data) {
  const params = new URLSearchParams()
  Object.entries(data || {}).forEach(([key, value]) => {
    if (value === undefined || value === null) return
    params.append(key, String(value))
  })
  return params
}

/** 以表单编码方式提交 POST */
export function postForm(url, data, config = {}) {
  return request.post(url, toForm(data), {
    ...config,
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      ...(config.headers || {})
    }
  })
}

/** 避免 401 并发触发多次跳转 */
let redirecting = false

/**
 * 把 baseURL + 请求路径拼成完整的请求目标，用于网络错误提示。
 * 后端端口可通过 application.yml 的 server.port 修改，提示语不能写死端口；
 * 生产环境 baseURL 为空（同源直连），只取 baseURL 会丢掉 /api 路径，故必须带 url。
 * @param {{ baseURL?: string, url?: string }} [config]
 * @returns {string}
 */
function resolveTarget(config) {
  const base = config?.baseURL || ''
  const url = config?.url || ''
  try {
    return new URL(`${base}${url}`, window.location.origin).href
  } catch {
    return window.location.origin
  }
}

request.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      // 后端 LoginInterceptor 直接解析整个 Authorization 头，不加 Bearer 前缀
      config.headers.Authorization = token
    }
    return config
  },
  (error) => Promise.reject(error)
)

request.interceptors.response.use(
  (response) => {
    // 文件下载（responseType: 'blob'）不参与业务包解包
    if (response.config.responseType === 'blob') {
      return response
    }

    const body = response.data

    // 非标准包装（如后端直接返回字符串）时原样返回
    if (body === null || typeof body !== 'object' || !('code' in body)) {
      return body
    }

    if (body.code === 0) {
      return body.data
    }

    const error = new Error(body.message || '操作失败')
    error.code = body.code
    error.response = response
    return Promise.reject(error)
  },
  (error) => {
    const status = error.response?.status
    const payload = error.response?.data

    let message = payload?.message || error.message || '网络异常，请稍后重试'

    if (status === 401) {
      message = '登录状态已失效，请重新登录'
      clearAuth()
      if (!redirecting) {
        redirecting = true
        redirectToLogin()
      }
    } else if (status === 403) {
      message = payload?.message || '没有访问权限'
    } else if (status === 404) {
      message = `接口不存在：${error.config?.method?.toUpperCase()} ${error.config?.url}`
    } else if (status === 500) {
      message = payload?.message || '服务端异常，请查看后端日志'
    } else if (error.code === 'ECONNABORTED') {
      message = '请求超时，请检查后端服务是否已启动'
    } else if (!error.response) {
      // 端口可配置，提示语回显真实请求地址（含路径），便于区分"没启动"与"端口/路径不对"。
      const target = resolveTarget(error.config)
      console.error('[request] 网络请求未收到响应：', target, error)
      message = `无法连接后端服务（${target}）。请确认后端已启动，且 application.yml 的 server.port 与之一致`
    }

    const wrapped = new Error(message)
    wrapped.status = status
    wrapped.code = payload?.code
    wrapped.isHttpError = true
    wrapped.response = error.response
    wrapped.config = error.config

    return Promise.reject(wrapped)
  }
)

/**
 * 统一错误提示
 * @param {Error & { status?: number }} error
 * @param {string} fallback 兜底文案
 */
export function showError(error, fallback = '操作失败') {
  let message = error?.message || fallback

  if (error?.status === 404) {
    message = '该功能接口尚未在后端实现'
  }

  ElMessage.closeAll()
  ElMessage.error(message)
  return message
}

export default request
