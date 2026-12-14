const TOKEN_KEY = 'societysathi.token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (t) => localStorage.setItem(TOKEN_KEY, t),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

/** fetch wrapper: adds the JWT, parses JSON, and throws Error(message) on failure. */
export async function api(path, { method = 'GET', body } = {}) {
  const headers = {}
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const res = await fetch(`/api${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (res.status === 401 && token) {
    tokenStore.clear()
    window.location.href = '/login'
    throw new Error('Session expired, please log in again')
  }
  const text = await res.text()
  const data = text ? JSON.parse(text) : null
  if (res.status === 403 && token && (/approval|disabled/i.test(data?.message ?? '') || data?.code === 'PASSWORD_CHANGE_REQUIRED')) {
    // Account was disabled, is still pending, or must set its own password: reload the user and show the right screen.
    window.dispatchEvent(new Event('account-status-changed'))
  }
  if (!res.ok) {
    const err = new Error(data?.message || `Request failed (${res.status})`)
    err.code = data?.code // e.g. EMAIL_NOT_VERIFIED, PASSWORD_CHANGE_REQUIRED
    err.status = res.status
    throw err
  }
  return data
}
