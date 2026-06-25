const request = require('../utils/request')

/**
 * Credit and review APIs for mini program app side.
 * The request wrapper unwraps Result<T>, so methods return backend data directly.
 *
 * @typedef {Object} ReviewCreateRequest
 * @property {string} requestId
 * @property {number} rating
 * @property {string=} content
 * @property {string[]=} tags
 * @property {boolean=} anonymous
 * @property {number[]=} evidenceFileIds
 *
 * @typedef {Object} ReviewAppealRequest
 * @property {string} requestId
 * @property {number} reasonType
 * @property {string} reason
 * @property {number[]=} evidenceFileIds
 */

function getMyCreditProfile() {
  return request({
    url: '/credit/me',
    method: 'GET'
  })
}

function pageMyCreditRecords(params) {
  return request({
    url: '/credit/me/records',
    method: 'GET',
    data: params || {}
  })
}

function getOrderReviewStatus(orderId) {
  return request({
    url: `/orders/${orderId}/review-status`,
    method: 'GET'
  })
}

/**
 * @param {number|string} orderId
 * @param {ReviewCreateRequest} data
 */
function createOrderReview(orderId, data) {
  return request({
    url: `/orders/${orderId}/reviews`,
    method: 'POST',
    data
  })
}

function pageGivenReviews(params) {
  return request({
    url: '/reviews/given',
    method: 'GET',
    data: params || {}
  })
}

function pageReceivedReviews(params) {
  return request({
    url: '/reviews/received',
    method: 'GET',
    data: params || {}
  })
}

function pageRunnerPublicReviews(runnerId, params) {
  return request({
    url: `/runners/${runnerId}/reviews`,
    method: 'GET',
    data: params || {}
  })
}

/**
 * @param {number|string} reviewId
 * @param {ReviewAppealRequest} data
 */
function createReviewAppeal(reviewId, data) {
  return request({
    url: `/reviews/${reviewId}/appeals`,
    method: 'POST',
    data
  })
}

module.exports = {
  getMyCreditProfile,
  pageMyCreditRecords,
  getOrderReviewStatus,
  createOrderReview,
  pageGivenReviews,
  pageReceivedReviews,
  pageRunnerPublicReviews,
  createReviewAppeal
}
