import { useCallback, useEffect, useState } from 'react'
import { api } from './api.js'
import { useLiveEvent } from './live.jsx'

/**
 * Loads `path` on mount. Reloads when any of the `live` events arrive (and after a reconnect),
 * and every `pollMs` as a fallback. Returns { data, error, loading, reload }.
 */
export function useApi(path, { pollMs, live = [] } = {}) {
  const [data, setData] = useState(null)
  const [error, setError] = useState(null)
  const [loading, setLoading] = useState(true)

  const reload = useCallback(async () => {
    if (!path) return
    try {
      setData(await api(path))
      setError(null)
    } catch (e) {
      setError(e.message)
    } finally {
      setLoading(false)
    }
  }, [path])

  useEffect(() => {
    reload()
    if (!pollMs) return
    const id = setInterval(reload, pollMs)
    return () => clearInterval(id)
  }, [reload, pollMs])

  useLiveEvent(live.length ? [...live, 'reconnect'] : [], reload)

  return { data, error, loading, reload }
}
