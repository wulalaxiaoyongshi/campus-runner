const { BASE_URL } = require('../constants/api')
const storage = require('./storage')

function parseSseBlock(block) {
  const lines = String(block || '').split(/\r?\n/)
  let event = ''
  const dataLines = []

  lines.forEach(function (line) {
    if (!line || line.indexOf(':') === 0) return
    if (line.indexOf('event:') === 0) {
      event = line.slice(6).trim()
    } else if (line.indexOf('data:') === 0) {
      dataLines.push(line.slice(5).trim())
    }
  })

  if (!event && dataLines.length === 0) return null

  return {
    event: event || undefined,
    data: dataLines.join('\n')
  }
}

function decodeChunk(chunk) {
  if (!chunk) return ''

  if (typeof chunk === 'string') return chunk

  try {
    return decodeURIComponent(
      escape(String.fromCharCode.apply(null, Array.prototype.slice.call(new Uint8Array(chunk))))
    )
  } catch (error) {
    try {
      return String.fromCharCode.apply(null, Array.prototype.slice.call(new Uint8Array(chunk)))
    } catch (innerError) {
      return ''
    }
  }
}

function dispatchBufferedEvents(buffer, onEvent) {
  const blocks = buffer.split(/\r?\n\r?\n/)
  const rest = blocks.pop() || ''

  blocks.forEach(function (block) {
    const event = parseSseBlock(block)
    if (event && typeof onEvent === 'function') {
      onEvent(event)
    }
  })

  return rest
}

function postSseRequest(options) {
  const token = storage.getToken()
  let buffer = ''
  let settled = false

  if (!wx.canIUse || !wx.canIUse('request.onChunkReceived')) {
    return Promise.reject(new Error('Current WeChat runtime does not support chunked request'))
  }

  return new Promise(function (resolve, reject) {
    const task = wx.request({
      url: BASE_URL + options.url,
      method: 'POST',
      data: options.data || {},
      enableChunked: true,
      timeout: options.timeout || 60000,
      header: {
        'Content-Type': 'application/json',
        Accept: 'text/event-stream',
        Authorization: token ? 'Bearer ' + token : '',
        ...(options.headers || {})
      },
      success(res) {
        if (res.statusCode < 200 || res.statusCode >= 300) {
          settled = true
          reject(res)
          return
        }

        buffer = dispatchBufferedEvents(buffer, options.onEvent)
        const tail = parseSseBlock(buffer)
        if (tail && typeof options.onEvent === 'function') {
          options.onEvent(tail)
        }

        settled = true
        resolve(res)
      },
      fail(error) {
        if (settled) return
        settled = true
        reject(error)
      }
    })

    if (task && typeof task.onChunkReceived === 'function') {
      task.onChunkReceived(function (res) {
        buffer += decodeChunk(res.data)
        buffer = dispatchBufferedEvents(buffer, options.onEvent)
      })
    }

    if (options.signal) {
      options.signal.cancel = function () {
        if (task && typeof task.abort === 'function') {
          task.abort()
        }
      }
    }
  })
}

module.exports = {
  postSseRequest,
  parseSseBlock
}
