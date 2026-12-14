import request, { postForm } from './request'

/**
 * 用户与认证接口（后端 UserController：/user/**）
 */

/**
 * 登录
 * @param {{ username: string, password: string }} data
 * @returns {Promise<string>} JWT 令牌（Result.data 为字符串）
 */
export function login(data) {
  return postForm('/user/login', {
    username: data.username,
    password: data.password
  })
}

/**
 * 注册
 * @param {{ username: string, password: string }} data
 * @returns {Promise<void>}
 */
export function register(data) {
  return postForm('/user/register', {
    username: data.username,
    password: data.password
  })
}

/**
 * 预留：获取当前登录用户资料
 * 后端暂未提供，登录后身份信息由 JWT 载荷解析（见 utils/jwt.js）。
 * @param {number} id
 */
export function getUserById(id) {
  return request.get('/user/get', { params: { id } })
}
