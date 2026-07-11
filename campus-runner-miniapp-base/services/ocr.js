const request = require('../utils/request')

function createOcrJob(data) {
  return request({
    url: '/ocr/jobs',
    method: 'POST',
    data
  })
}

function getOcrJobDetail(jobId) {
  return request({
    url: `/ocr/jobs/${jobId}`,
    method: 'GET'
  })
}

function retryOcrJob(jobId, data) {
  return request({
    url: `/ocr/jobs/${jobId}/retry`,
    method: 'POST',
    data
  })
}

module.exports = {
  createOcrJob,
  getOcrJobDetail,
  retryOcrJob
}
