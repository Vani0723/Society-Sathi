import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react'
import { tokenStore } from './api.js'

/**
 * One live Server-Sent Events connection per logged-in tab (GET /api/events).
 * fetch() is used instead of EventSource so the JWT stays in the Authorization header, not the URL.
 * Reconnects automatically with backoff, and immediately when the tab becomes visible again.
 */
const LiveContext = createContext({ connected: false, subscribe: () => () => {} })

export function LiveProvider({ children }) {
  const listeners = useRef(new Set())
  const [connected, setConnected] = useState(false)

  useEffect(() => {
    const ctrl = new AbortController()
    let retryMs = 1000
    let timer
    let connecting = false
    let stopped = false

    const emit = (event, data) => listeners.current.forEach((fn) => fn(event, data))

    const parseBlock = (block) => {
      let event = 'message'
      const data = []
      for (const line of block.split(/\r?\n/)) {
        if (line.startsWith(':')) continue // heartbeat comment
        if (line.startsWith('event:')) event = line.slice(6).trim()
        else if (line.startsWith('data:')) data.push(line.slice(5).replace(/^ /, ''))
      }
      if (!data.length) return
      const raw = data.join('\n')
      let payload = raw
      try { payload = JSON.parse(raw) } catch { /* plain text */ }
      emit(event, payload)
    }

    const connect = async () => {
      if (connecting || stopped || ctrl.signal.aborted) return
      connecting = true
      clearTimeout(timer)
      try {
        const res = await fetch('/api/events', {
          headers: { Authorization: `Bearer ${tokenStore.get()}`, Accept: 'text/event-stream' },
          signal: ctrl.signal,
        })
        if (res.status === 401 || res.status === 403) {
          stopped = true
          window.dispatchEvent(new Event('account-status-changed'))
          return
        }
        if (!res.ok || !res.body) throw new Error(`stream failed: ${res.status}`)
        setConnected(true)
        retryMs = 1000
        const reader = res.body.pipeThrough(new TextDecoderStream()).getReader()
        let buf = ''
        for (;;) {
          const { value, done } = await reader.read()
          if (done) break
          buf += value
          let m
          while ((m = /\r?\n\r?\n/.exec(buf))) {
            parseBlock(buf.slice(0, m.index))
            buf = buf.slice(m.index + m[0].length)
          }
        }
      } catch {
        // network error or abort: handled below
      } finally {
        connecting = false
        setConnected(false)
      }
      if (!stopped && !ctrl.signal.aborted) {
        timer = setTimeout(connect, retryMs)
        retryMs = Math.min(retryMs * 2, 30000)
        // Something may have happened while disconnected: let screens refresh once reconnected.
        emit('reconnect', null)
      }
    }

    const onVisible = () => { if (document.visibilityState === 'visible') connect() }
    document.addEventListener('visibilitychange', onVisible)
    connect()
    return () => {
      ctrl.abort()
      clearTimeout(timer)
      document.removeEventListener('visibilitychange', onVisible)
    }
  }, [])

  const subscribe = useCallback((fn) => {
    listeners.current.add(fn)
    return () => listeners.current.delete(fn)
  }, [])

  return <LiveContext.Provider value={{ connected, subscribe }}>{children}</LiveContext.Provider>
}

export const useLive = () => useContext(LiveContext)

/** Calls handler(data, event) whenever one of the named events arrives. */
export function useLiveEvent(events, handler) {
  const { subscribe } = useLive()
  const ref = useRef(handler)
  ref.current = handler
  const key = [].concat(events).join(',')
  useEffect(() => {
    const names = key.split(',')
    return subscribe((event, data) => { if (names.includes(event)) ref.current(data, event) })
  }, [key, subscribe])
}
