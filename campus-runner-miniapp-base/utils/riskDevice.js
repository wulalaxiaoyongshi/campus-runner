const riskService = require('../services/risk')
const storage = require('./storage')
const { createRequestId } = require('./request-id')

const INSTALL_ID_KEY = 'CAMPUS_RUNNER_INSTALL_ID'

function getInstallId() {
  let installId = ''

  try {
    installId = wx.getStorageSync(INSTALL_ID_KEY)

    if (!installId) {
      installId = createRequestId()
      wx.setStorageSync(INSTALL_ID_KEY, installId)
    }
  } catch (error) {
    installId = createRequestId()
  }

  return installId
}

function getSystemInfo() {
  try {
    return wx.getSystemInfoSync() || {}
  } catch (error) {
    console.warn('读取设备信息失败:', error)
    return {}
  }
}

function getNetworkType() {
  return new Promise((resolve) => {
    wx.getNetworkType({
      success(result) {
        resolve(result.networkType || '')
      },
      fail() {
        resolve('')
      }
    })
  })
}

function getAppVersion() {
  try {
    const app = getApp()
    return (app && app.globalData && app.globalData.version) || '1.0.0'
  } catch (error) {
    return '1.0.0'
  }
}

function buildDeviceFingerprint(installId, systemInfo) {
  const parts = [
    'campus_runner',
    installId,
    systemInfo.platform || '',
    systemInfo.model || '',
    systemInfo.system || ''
  ]

  return parts.join('_').replace(/\s+/g, '_').slice(0, 128)
}

async function buildDeviceContext(scene) {
  const systemInfo = getSystemInfo()
  const installId = getInstallId()
  const networkType = await getNetworkType()

  return {
    requestId: `risk-device-${createRequestId()}`,
    deviceFingerprint: buildDeviceFingerprint(installId, systemInfo),
    deviceModel: systemInfo.model || '',
    systemVersion: systemInfo.system || '',
    appVersion: getAppVersion(),
    platform: systemInfo.platform || '',
    networkType,
    latitude: null,
    longitude: null,
    emulatorFlag: systemInfo.platform === 'devtools' ? 1 : 0,
    proxyFlag: 0,
    rootFlag: 0,
    rawJson: JSON.stringify({
      scene,
      systemInfo,
      reportTime: new Date().toISOString()
    })
  }
}

async function reportRiskDeviceContext(scene) {
  if (!storage.getToken()) {
    return null
  }

  try {
    const payload = await buildDeviceContext(scene)
    return await riskService.reportDeviceContext(payload)
  } catch (error) {
    console.warn('风控设备上下文上报失败:', error)
    return null
  }
}

module.exports = {
  reportRiskDeviceContext
}
