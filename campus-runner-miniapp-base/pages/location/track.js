const auth = require('../../utils/auth')
const realtimeService = require('../../services/realtime')
const { formatLocation, formatTrackList } = require('../../constants/realtime')

Page({
  data: {
    orderId: null,
    mode: 'track',
    loading: false,
    loaded: false,
    loadError: false,
    latest: null,
    trackInfo: null,
    tracks: [],
    markers: [],
    polyline: [],
    latitude: 39.908823,
    longitude: 116.39747
  },

  onLoad(options) {
    if (!auth.requireLogin()) return

    const orderId = options && options.orderId ? Number(options.orderId) : null
    if (!orderId) {
      wx.showToast({
        title: '订单ID为空',
        icon: 'none'
      })
      setTimeout(() => wx.navigateBack(), 800)
      return
    }

    this.setData({
      orderId,
      mode: options && options.mode === 'latest' ? 'latest' : 'track'
    })
    this.loadLocationData()
  },

  onPullDownRefresh() {
    this.loadLocationData().finally(() => {
      wx.stopPullDownRefresh()
    })
  },

  async loadLocationData() {
    this.setData({
      loading: true,
      loadError: false
    })

    try {
      const latestPromise = realtimeService.getRunnerLatestLocation(this.data.orderId).catch((error) => {
        if (error && error.code === 63015) return null
        throw error
      })
      const trackPromise = this.data.mode === 'track'
        ? realtimeService.getOrderLocationTracks(this.data.orderId, {
          limit: 500,
          includeAbnormal: false
        }).catch((error) => {
          if (error && error.code === 63015) return null
          throw error
        })
        : Promise.resolve(null)

      const results = await Promise.all([latestPromise, trackPromise])
      const latest = formatLocation(results[0])
      const trackInfo = formatTrackList(results[1])
      const tracks = trackInfo && Array.isArray(trackInfo.tracks) ? trackInfo.tracks : []
      const mapData = this.buildMapData(latest, tracks)

      this.setData({
        loaded: true,
        latest,
        trackInfo,
        tracks,
        markers: mapData.markers,
        polyline: mapData.polyline,
        latitude: mapData.latitude,
        longitude: mapData.longitude
      })
    } catch (error) {
      console.error('load runner location failed:', error)
      this.setData({
        loaded: true,
        loadError: true,
        latest: null,
        trackInfo: null,
        tracks: [],
        markers: [],
        polyline: []
      })
    } finally {
      this.setData({
        loading: false
      })
    }
  },

  buildMapData(latest, tracks) {
    const points = tracks
      .filter((item) => item && item.longitude && item.latitude)
      .map((item) => ({
        longitude: Number(item.longitude),
        latitude: Number(item.latitude)
      }))

    if (!points.length && latest && latest.longitude && latest.latitude) {
      points.push({
        longitude: Number(latest.longitude),
        latitude: Number(latest.latitude)
      })
    }

    const center = points.length ? points[points.length - 1] : {
      longitude: 116.39747,
      latitude: 39.908823
    }

    const markers = []
    if (points.length) {
      markers.push({
        id: 1,
        longitude: center.longitude,
        latitude: center.latitude,
        title: latest && latest.runnerName ? latest.runnerName : '跑腿员当前位置',
        width: 32,
        height: 32,
        callout: {
          content: latest && latest.reportTimeText ? `最近上报 ${latest.reportTimeText}` : '最近位置',
          display: 'ALWAYS',
          padding: 8,
          borderRadius: 8,
          bgColor: '#ffffff'
        }
      })
    }

    return {
      longitude: center.longitude,
      latitude: center.latitude,
      markers,
      polyline: points.length > 1 ? [{
        points,
        color: '#1989fa',
        width: 5,
        dottedLine: false,
        arrowLine: true
      }] : []
    }
  },

  openLatestLocation() {
    const latest = this.data.latest
    if (!latest || !latest.longitude || !latest.latitude) return

    wx.openLocation({
      longitude: Number(latest.longitude),
      latitude: Number(latest.latitude),
      name: latest.runnerName || '跑腿员位置'
    })
  },

  handleRetry() {
    this.loadLocationData()
  }
})
