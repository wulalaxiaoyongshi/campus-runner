const realtimeService = require('../services/realtime')
const { BASE_URL } = require('../constants/api')
const { createRequestId } = require('./request-id')

const CLIENT_TYPE = 'WECHAT_MINI_PROGRAM'
const HEARTBEAT_INTERVAL = 30000
const MAX_RECONNECT_DELAY = 30000
const DEVICE_ID_KEY = 'realtime_device_id'

let socketTask = null
let connected = false
let connecting = false
let manualClosed = false
let heartbeatTimer = null
let reconnectTimer = null
let reconnectCount = 0
let sequence = 0
let pendingConnectPromise = null
const listeners = {}

function nowText() {
  return new Date().toISOString().slice(0, 19)
}

function getDeviceId() {
  let deviceId = wx.getStorageSync(DEVICE_ID_KEY)
  if (!deviceId) {
    deviceId = createRequestId()
    wx.setStorageSync(DEVICE_ID_KEY, deviceId)
  }
  return deviceId
}

function getWsOrigin() {
  return BASE_URL
    .replace(/\/app-api\/v1\/?$/, '')
    .replace(/^http:/, 'ws:')
    .replace(/^https:/, 'wss:')
}

function normalizeWsUrl(ticketInfo) {
  if (ticketInfo && ticketInfo.wsUrl) {
    if (/^wss?:\/\//.test(ticketInfo.wsUrl)) return ticketInfo.wsUrl
    if (/^https?:\/\//.test(ticketInfo.wsUrl)) {
      return ticketInfo.wsUrl.replace(/^http:/, 'ws:').replace(/^https:/, 'wss:')
    }
  }

  if (ticketInfo && ticketInfo.wsPath) {
    const path = ticketInfo.wsPath.indexOf('/') === 0 ? ticketInfo.wsPath : `/${ticketInfo.wsPath}`
    return getWsOrigin() + path
  }

  const ticket = ticketInfo && ticketInfo.ticket
  return `${getWsOrigin()}/ws/app?ticket=${encodeURIComponent(ticket || '')}`
}

function clearHeartbeat() {
  if (heartbeatTimer) {
    clearInterval(heartbeatTimer)
    heartbeatTimer = null
  }
}

function clearReconnect() {
  if (reconnectTimer) {
    clearTimeout(reconnectTimer)
    reconnectTimer = null
  }
}

function emit(eventType, payload) {
  const list = listeners[eventType] || []
  list.forEach((handler) => {
    try {
      handler(payload)
    } catch (error) {
      console.error('realtime listener error:', error)
    }
  })

  const allList = listeners['*'] || []
  allList.forEach((handler) => {
    try {
      handler(eventType, payload)
    } catch (error) {
      console.error('realtime wildcard listener error:', error)
    }
  })
}

function buildEnvelope(eventType, data) {
  sequence += 1
  return {
    eventId: createRequestId(),
    eventType,
    occurredAt: nowText(),
    traceId: `trace-${createRequestId()}`,
    sequence,
    data: data || {}
  }
}

function sendEvent(eventType, data) {
  if (!socketTask || !connected) return false

  const envelope = buildEnvelope(eventType, data)
  try {
    socketTask.send({
      data: JSON.stringify(envelope)
    })
    return envelope
  } catch (error) {
    console.warn('send realtime event failed:', error)
    return false
  }
}

function startHeartbeat() {
  clearHeartbeat()
  sendEvent('PING', {})
  heartbeatTimer = setInterval(() => {
    sendEvent('PING', {})
  }, HEARTBEAT_INTERVAL)
}

function scheduleReconnect() {
  if (manualClosed || reconnectTimer) return

  reconnectCount += 1
  const delay = Math.min(MAX_RECONNECT_DELAY, reconnectCount * 3000)
  reconnectTimer = setTimeout(() => {
    reconnectTimer = null
    connect().catch((error) => {
      console.warn('realtime reconnect failed:', error)
    })
  }, delay)
}

function bindSocketEvents(task) {
  task.onOpen(() => {
    connected = true
    connecting = false
    reconnectCount = 0
    startHeartbeat()
    emit('WS.CONNECTED', {})
  })

  task.onMessage((event) => {
    let envelope = null
    try {
      envelope = typeof event.data === 'string' ? JSON.parse(event.data) : event.data
    } catch (error) {
      console.warn('parse realtime event failed:', error)
      return
    }

    if (!envelope || !envelope.eventType) return
    emit(envelope.eventType, envelope)
  })

  task.onError((error) => {
    connected = false
    connecting = false
    clearHeartbeat()
    emit('WS.ERROR', error)
    scheduleReconnect()
  })

  task.onClose(() => {
    connected = false
    connecting = false
    clearHeartbeat()
    if (!manualClosed) scheduleReconnect()
  })
}

async function connect() {
  if (connected) return true
  if (connecting && pendingConnectPromise) return pendingConnectPromise

  manualClosed = false
  clearReconnect()
  connecting = true

  pendingConnectPromise = realtimeService.createAppWebSocketTicket({
    requestId: createRequestId(),
    clientType: CLIENT_TYPE,
    deviceId: getDeviceId()
  }).then((ticketInfo) => {
    const url = normalizeWsUrl(ticketInfo)
    socketTask = wx.connectSocket({ url })
    bindSocketEvents(socketTask)
    return true
  }).catch((error) => {
    connecting = false
    scheduleReconnect()
    throw error
  }).finally(() => {
    pendingConnectPromise = null
  })

  return pendingConnectPromise
}

function close() {
  manualClosed = true
  clearHeartbeat()
  clearReconnect()
  connected = false
  connecting = false

  if (socketTask) {
    try {
      socketTask.close()
    } catch (error) {
      console.warn('close realtime socket failed:', error)
    }
  }

  socketTask = null
}

function on(eventType, handler) {
  if (!listeners[eventType]) listeners[eventType] = []
  listeners[eventType].push(handler)
}

function off(eventType, handler) {
  const list = listeners[eventType] || []
  listeners[eventType] = list.filter((item) => item !== handler)
}

function isConnected() {
  return connected
}

module.exports = {
  connect,
  close,
  on,
  off,
  sendEvent,
  isConnected
}
