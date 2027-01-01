const request = require('../utils/request')

function analyzeComplaintDraft(data) {
  return request({
    url: '/ai/complaint-drafts/analyze',
    method: 'POST',
    data
  })
}

module.exports = {
  analyzeComplaintDraft
}
