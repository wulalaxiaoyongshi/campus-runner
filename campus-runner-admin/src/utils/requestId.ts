const UUID_MASK = 0x3f
const UUID_VARIANT = 0x80

export const createRequestId = (): string => {
  const cryptoRef = globalThis.crypto

  if (cryptoRef?.randomUUID) {
    return cryptoRef.randomUUID()
  }

  if (cryptoRef?.getRandomValues) {
    const bytes = cryptoRef.getRandomValues(new Uint8Array(16))
    bytes[6] = (bytes[6] & 0x0f) | 0x40
    bytes[8] = (bytes[8] & UUID_MASK) | UUID_VARIANT

    const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, '0')).join('')
    return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(
      16,
      20
    )}-${hex.slice(20)}`
  }

  return `rid-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 14)}`
}
