const request = require('../utils/request')

function createPriceQuote(data) {
  return request({
    url: '/pricing/quotes',
    method: 'POST',
    data
  })
}

function getPriceQuote(quoteId) {
  return request({
    url: `/pricing/quotes/${quoteId}`,
    method: 'GET'
  })
}

function refreshPriceQuote(quoteId, data) {
  return request({
    url: `/pricing/quotes/${quoteId}/refresh`,
    method: 'POST',
    data
  })
}

module.exports = {
  createPriceQuote,
  getPriceQuote,
  refreshPriceQuote
}
