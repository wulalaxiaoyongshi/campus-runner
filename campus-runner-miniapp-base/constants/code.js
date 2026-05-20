/**
 * 后端统一错误码常量。
 *
 * 这些 code 要和后端 ErrorCodeEnum 保持一致。
 */

const SUCCESS_CODE = 200

// 未登录
const UNAUTHORIZED_CODE = 20001

// token 过期
const TOKEN_EXPIRED_CODE = 20002

// 无权限
const FORBIDDEN_CODE = 20003

module.exports = {
  SUCCESS_CODE,
  UNAUTHORIZED_CODE,
  TOKEN_EXPIRED_CODE,
  FORBIDDEN_CODE
}