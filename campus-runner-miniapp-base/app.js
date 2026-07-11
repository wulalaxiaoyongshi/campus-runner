const riskDevice = require('./utils/riskDevice')

App({
  globalData: {
    appName: '校园跑腿',
    version: '1.0.0'
  },

  onLaunch() {
    console.log('校园跑腿小程序启动')
    riskDevice.reportRiskDeviceContext('app_launch')
  }
})
