import { PATH_URL } from '@/axios/service'
import { useUserStoreWithOut } from '@/store/modules/user'

export type SseEvent = {
  event?: string
  data?: string
}

export type PostSseRequestOptions<T = unknown> = {
  url: string
  data?: T
  signal?: AbortSignal
  headers?: Record<string, string>
  onEvent: (event: SseEvent) => void
}

const joinUrl = (baseUrl: string, url: string) => {
  if (/^https?:\/\//i.test(url)) return url
  const normalizedBase = baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl
  const normalizedUrl = url.startsWith('/') ? url : `/${url}`
  return `${normalizedBase}${normalizedUrl}`
}

const parseSseBlock = (block: string): SseEvent | null => {
  const lines = block.split(/\r?\n/)
  let event = ''
  const dataLines: string[] = []

  for (const line of lines) {
    if (!line || line.startsWith(':')) continue
    if (line.startsWith('event:')) {
      event = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trimStart())
    }
  }

  if (!event && dataLines.length === 0) return null

  return {
    event: event || undefined,
    data: dataLines.join('\n')
  }
}

const readErrorMessage = async (response: Response) => {
  const fallback = `SSE request failed: ${response.status}`
  try {
    const text = await response.text()
    if (!text) return fallback
    try {
      const payload = JSON.parse(text) as Record<string, unknown>
      const message = payload.message || payload.msg || payload.error
      return message ? String(message) : text
    } catch {
      return text
    }
  } catch {
    return fallback
  }
}

export const postSseRequest = async <T = unknown>({
  url,
  data,
  signal,
  headers,
  onEvent
}: PostSseRequestOptions<T>): Promise<void> => {
  const userStore = useUserStoreWithOut()
  const token = userStore.getToken
  const response = await fetch(joinUrl(PATH_URL, url), {
    method: 'POST',
    signal,
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(headers || {})
    },
    body: JSON.stringify(data || {})
  })

  if (!response.ok) {
    throw new Error(await readErrorMessage(response))
  }

  const contentType = response.headers.get('Content-Type') || ''
  if (contentType.includes('application/json')) {
    throw new Error(await readErrorMessage(response))
  }

  if (!response.body) {
    throw new Error('Current browser does not support streaming response body')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })
    const blocks = buffer.split(/\r?\n\r?\n/)
    buffer = blocks.pop() || ''

    for (const block of blocks) {
      const event = parseSseBlock(block)
      if (event) onEvent(event)
    }
  }

  buffer += decoder.decode()
  const tailEvent = parseSseBlock(buffer)
  if (tailEvent) onEvent(tailEvent)
}
