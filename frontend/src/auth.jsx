import { createContext, useContext, useEffect, useState } from 'react'
import { api, tokenStore } from './api.js'
import { disablePush } from './pwa.js'

const AuthContext = createContext(null)

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(!!tokenStore.get())

  useEffect(() => {
    if (!tokenStore.get()) return
    api('/auth/me')
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setLoading(false))
  }, [])

  useEffect(() => {
    const onChange = () => api('/auth/me').then(setUser).catch(() => {})
    window.addEventListener('account-status-changed', onChange)
    return () => window.removeEventListener('account-status-changed', onChange)
  }, [])

  const acceptAuth = ({ token, user }) => {
    tokenStore.set(token)
    setUser(user)
  }

  const value = {
    user,
    loading,
    login: async (phone, password) => acceptAuth(await api('/auth/login', { method: 'POST', body: { phone, password } })),
    register: async (form) => acceptAuth(await api('/auth/register', { method: 'POST', body: form })),
    refresh: async () => setUser(await api('/auth/me')),
    logout: async () => {
      await disablePush() // needs the token, so before clearing it
      tokenStore.clear()
      setUser(null)
    },
  }
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export const useAuth = () => useContext(AuthContext)
