/**
 * 小程序用户地址簿接口服务。
 *
 * 对应后端：
 * GET    /app-api/v1/addresses
 * POST   /app-api/v1/addresses
 * PUT    /app-api/v1/addresses/{addressId}
 * DELETE /app-api/v1/addresses/{addressId}
 * PATCH  /app-api/v1/addresses/{addressId}/default
 */

const request = require('../utils/request')

/**
 * 查询我的地址列表。
 */
function getAddressList() {
  return request({
    url: '/addresses',
    method: 'GET'
  })
}

/**
 * 新增地址。
 */
function createAddress(data) {
  return request({
    url: '/addresses',
    method: 'POST',
    data
  })
}

/**
 * 修改地址。
 */
function updateAddress(addressId, data) {
  return request({
    url: `/addresses/${addressId}`,
    method: 'PUT',
    data
  })
}

/**
 * 删除地址。
 */
function deleteAddress(addressId) {
  return request({
    url: `/addresses/${addressId}`,
    method: 'DELETE'
  })
}

/**
 * 设置默认地址。
 */
function setDefaultAddress(addressId) {
  return request({
    url: `/addresses/${addressId}/default`,
    method: 'PATCH'
  })
}

module.exports = {
  getAddressList,
  createAddress,
  updateAddress,
  deleteAddress,
  setDefaultAddress
}