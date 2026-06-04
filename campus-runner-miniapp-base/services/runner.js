/**
 * 小程序跑腿员申请接口服务。
 */

const request = require('../utils/request')

/**
 * 提交跑腿员申请。
 *
 * 对应后端：
 * POST /app-api/v1/runner/applications
 *
 * @param {Object} data 申请参数
 * @param {string} data.realName 真实姓名
 * @param {string} data.phone 手机号
 * @param {string} data.studentNo 学号
 * @param {string} data.college 学院
 * @param {number} data.dormLocationId 宿舍楼地点ID
 * @param {number} data.studentCardFileId 学生证照片文件ID
 * @returns {Promise<Object>}
 */
function submitRunnerApplication(data) {
  return request({
    url: '/runner/applications',
    method: 'POST',
    data
  })
}

/**
 * 查询我的跑腿员申请状态。
 *
 * 对应后端：
 * GET /app-api/v1/runner/applications/me
 *
 * @returns {Promise<Object>}
 */
function getMyRunnerApplicationStatus() {
  return request({
    url: '/runner/applications/me',
    method: 'GET'
  })
}

module.exports = {
  submitRunnerApplication,
  getMyRunnerApplicationStatus
}