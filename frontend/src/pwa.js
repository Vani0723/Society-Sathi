import { api } from './api.js'

// ---------------------------------------------------------------- service worker + install prompt

let deferredInstall = null

export function registerServiceWorker() {
  if (!('serviceWorker' in navigator)) return
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js').catch(() => {}))
  // Chrome/Edge/Android fire this when the app can be installed; keep it for our own Install button.
  window.addEventListener('beforeinstallprompt', (e) => {
    e.preventDefault()
    deferredInstall = e
    window.dispatchEvent(new Event('pwa-installable'))
  })
  window.addEventListener('appinstalled', () => {
    deferredInstall = null
    window.dispatchEvent(new Event('pwa-installable'))
  })
}

export const canInstall = () => !!deferredInstall

export async function installApp() {
  if (!deferredInstall) return
  deferredInstall.prompt()
  await deferredInstall.userChoice
  deferredInstall = null
  window.dispatchEvent(new Event('pwa-installable'))
}

export const isStandalone = () =>
  window.matchMedia?.('(display-mode: standalone)').matches || window.navigator.standalone === true

export const isIos = () => /iphone|ipad|ipod/i.test(navigator.userAgent)

// ---------------------------------------------------------------- web push

export const pushSupported = () =>
  window.isSecureContext && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

const urlBase64ToBytes = (b64) => {
  const pad = '='.repeat((4 - (b64.length % 4)) % 4)
  const raw = atob((b64 + pad).replace(/-/g, '+').replace(/_/g, '/'))
  return Uint8Array.from(raw, (c) => c.charCodeAt(0))
}

const sameKey = (buf, bytes) => {
  if (!buf) return false
  const a = new Uint8Array(buf)
  return a.length === bytes.length && a.every((v, i) => v === bytes[i])
}

const swReady = () => Promise.race([
  navigator.serviceWorker.ready,
  new Promise((_, reject) => setTimeout(() => reject(new Error('service worker not ready')), 8000)),
])

/**
 * Subscribes this device to push for the logged-in user.
 * Returns 'granted' | 'denied' | 'default' | 'unsupported'.
 */
export async function enablePush({ prompt }) {
  if (!pushSupported()) return 'unsupported'
  let permission = Notification.permission
  if (permission === 'default' && prompt) permission = await Notification.requestPermission()
  if (permission !== 'granted') return permission
  try {
    const reg = await swReady()
    const { publicKey } = await api('/push/public-key')
    const key = urlBase64ToBytes(publicKey)
    let sub = await reg.pushManager.getSubscription()
    if (sub && !sameKey(sub.options?.applicationServerKey, key)) {
      // Server key changed: the old subscription can't be used any more.
      await sub.unsubscribe()
      sub = null
    }
    if (!sub) sub = await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: key })
    await api('/push/subscribe', { method: 'POST', body: sub.toJSON() })
    return 'granted'
  } catch (e) {
    console.warn('Push subscription failed:', e)
    return 'unsupported'
  }
}

/** On logout: this device must stop receiving the previous user's alerts. */
export async function disablePush() {
  try {
    const reg = await navigator.serviceWorker?.getRegistration()
    const sub = await reg?.pushManager.getSubscription()
    if (!sub) return
    await api('/push/unsubscribe', { method: 'POST', body: { endpoint: sub.endpoint } }).catch(() => {})
    await sub.unsubscribe()
  } catch { /* ignore */ }
}
