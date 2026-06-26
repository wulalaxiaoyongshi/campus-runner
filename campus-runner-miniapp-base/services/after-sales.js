const request = require('../utils/request')

function pageMyComplaints(params) {
  return request({
    url: '/complaints',
    method: 'GET',
    data: params || {}
  })
}

function getMyComplaintDetail(complaintId) {
  return request({
    url: `/complaints/${complaintId}`,
    method: 'GET'
  })
}

function addComplaintEvidences(complaintId, data) {
  return request({
    url: `/complaints/${complaintId}/evidences`,
    method: 'POST',
    data
  })
}

function cancelComplaint(complaintId, data) {
  return request({
    url: `/complaints/${complaintId}/cancel`,
    method: 'POST',
    data
  })
}

function pageMyCancelRequests(params) {
  return request({
    url: '/order-cancel-requests',
    method: 'GET',
    data: params || {}
  })
}

function getMyCancelRequestDetail(requestId) {
  return request({
    url: `/order-cancel-requests/${requestId}`,
    method: 'GET'
  })
}

function pageMyRefunds(params) {
  return request({
    url: '/refunds',
    method: 'GET',
    data: params || {}
  })
}

function getMyRefundDetail(refundId) {
  return request({
    url: `/refunds/${refundId}`,
    method: 'GET'
  })
}

function pageMyAfterSalesCases(params) {
  return request({
    url: '/after-sales-cases',
    method: 'GET',
    data: params || {}
  })
}

function getMyAfterSalesCaseDetail(caseId) {
  return request({
    url: `/after-sales-cases/${caseId}`,
    method: 'GET'
  })
}

module.exports = {
  pageMyComplaints,
  getMyComplaintDetail,
  addComplaintEvidences,
  cancelComplaint,
  pageMyCancelRequests,
  getMyCancelRequestDetail,
  pageMyRefunds,
  getMyRefundDetail,
  pageMyAfterSalesCases,
  getMyAfterSalesCaseDetail
}
