/**
 * 表单校验工具。
 */

/**
 * 校验手机号。
 *
 * @param {string} phone 手机号
 * @returns {boolean}
 */
function isMobile(phone) {
  if (!phone) {
    return true
  }

  return /^1[3-9]\d{9}$/.test(phone)
}

/**
 * 校验性别。
 *
 * sys_user.gender：
 * 0 未知
 * 1 男
 * 2 女
 *
 * @param {number} gender 性别
 * @returns {boolean}
 */
function isValidGender(gender) {
  return gender === 0 || gender === 1 || gender === 2
}

/**
 * 字符串去空格。
 *
 * @param {any} value 原始值
 * @returns {string}
 */
function trim(value) {
  if (value === null || value === undefined) {
    return ''
  }

  return String(value).trim()
}

module.exports = {
  isMobile,
  isValidGender,
  trim
}