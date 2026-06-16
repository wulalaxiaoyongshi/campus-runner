/**
 * 小程序兼容 requestId 工具。
 *
 * 不依赖 window、localStorage 或浏览器 crypto.randomUUID。
 */

let fallbackSequence = 0

function bytesToUuid(bytes) {
  bytes[6] = (bytes[6] & 0x0f) | 0x40
  bytes[8] = (bytes[8] & 0x3f) | 0x80

  const hex = Array.prototype.map
    .call(bytes, function (byte) {
      return byte.toString(16).padStart(2, '0')
    })
    .join('')

  return (
    hex.slice(0, 8) +
    '-' +
    hex.slice(8, 12) +
    '-' +
    hex.slice(12, 16) +
    '-' +
    hex.slice(16, 20) +
    '-' +
    hex.slice(20)
  )
}

function hasEntropy(bytes) {
  return Array.prototype.some.call(bytes, function (byte) {
    return byte !== 0
  })
}

function normalizeBytes(value, length) {
  if (!value) return null

  if (typeof ArrayBuffer !== 'undefined' && value instanceof ArrayBuffer) {
    return new Uint8Array(value)
  }

  if (typeof ArrayBuffer !== 'undefined' && ArrayBuffer.isView(value)) {
    return new Uint8Array(value.buffer, value.byteOffset, value.byteLength)
  }

  if (Array.isArray(value)) {
    return Uint8Array.from(value)
  }

  if (value.randomValues) {
    return normalizeBytes(value.randomValues, length)
  }

  if (value.buffer) {
    return normalizeBytes(value.buffer, length)
  }

  return null
}

function getWxRandomBytes(length) {
  const wxRef = typeof wx !== 'undefined' ? wx : null

  if (!wxRef || typeof wxRef.getRandomValues !== 'function') {
    return null
  }

  const attempts = [
    function () {
      return wxRef.getRandomValues({ length })
    },
    function () {
      const buffer = new ArrayBuffer(length)
      return wxRef.getRandomValues(buffer) || buffer
    },
    function () {
      const bytes = new Uint8Array(length)
      return wxRef.getRandomValues(bytes) || bytes
    }
  ]

  for (let index = 0; index < attempts.length; index += 1) {
    try {
      const bytes = normalizeBytes(attempts[index](), length)

      if (bytes && bytes.length >= length && hasEntropy(bytes)) {
        return bytes.slice(0, length)
      }
    } catch (error) {
      // Try the next supported shape.
    }
  }

  return null
}

function createFallbackRequestId() {
  fallbackSequence = (fallbackSequence + 1) % 0x1000000

  return (
    'rid-' +
    Date.now().toString(36) +
    '-' +
    fallbackSequence.toString(36).padStart(4, '0') +
    '-' +
    Math.random().toString(36).slice(2, 14)
  )
}

function createRequestId() {
  const bytes = getWxRandomBytes(16)

  if (bytes) {
    return bytesToUuid(bytes)
  }

  return createFallbackRequestId()
}

module.exports = {
  createRequestId
}
