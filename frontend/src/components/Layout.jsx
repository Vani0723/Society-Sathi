import { BadgeCheck, Bell, BellRing, BookOpen, Building2, CalendarCheck, ClipboardList, DoorOpen, Download, House, LayoutDashboard, QrCode, Search, Share, UserRound, Users, X } from 'lucide-react'
import { Ic } from './icons.jsx'
import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth.jsx'
import { useApi } from '../hooks.js'
import { useLive, useLiveEvent } from '../live.jsx'
import { initials } from '../pages/Profile.jsx'
import { canInstall, enablePush, installApp, isIos, isStandalone, pushSupported } from '../pwa.js'

const NAV = {
  RESIDENT: [
    ['/home', House, 'Today'],
    ['/find', Search, 'Find staff'],
    ['/society', Building2, 'Society'],
    ['/bookings', CalendarCheck, 'Bookings'],
  ],
  STAFF: [
    ['/work', ClipboardList, 'My work'],
    ['/pass', QrCode, 'Gate pass'],
    ['/society', Building2, 'Society'],
  ],
  ADMIN: [
    ['/admin', LayoutDashboard, 'Overview'],
    ['/admin/residents', Users, 'Residents'],
    ['/admin/staff', BadgeCheck, 'Staff'],
    ['/society', Building2, 'Society'],
  ],
  SECURITY: [
    ['/gate', DoorOpen, 'Gate'],
    ['/register-book', BookOpen, 'Register'],
    ['/society', Building2, 'Society'],
  ],
}

export default function Layout() {
  const { user, logout } = useAuth()
  const { connected } = useLive()
  // Live updates; the slow poll is only a fallback if the live connection is blocked.
  const { data } = useApi('/notifications', { pollMs: 60000, live: ['notification'] })
  const [toast, setToast] = useState(null)
  const [permission, setPermission] = useState(typeof Notification === 'undefined' ? 'unsupported' : Notification.permission)
  const [pushOn, setPushOn] = useState(false)
  const [installable, setInstallable] = useState(canInstall())
  const [online, setOnline] = useState(navigator.onLine)
  const [iosTipHidden, setIosTipHidden] = useState(localStorage.getItem('societysathi.iosTip') === 'hidden')

  useEffect(() => {
    // Already allowed (e.g. after logging in again): register this device for push silently.
    if (permission === 'granted') enablePush({ prompt: false }).then((r) => setPushOn(r === 'granted'))
    const onInstallable = () => setInstallable(canInstall())
    const onOnline = () => setOnline(true)
    const onOffline = () => setOnline(false)
    window.addEventListener('pwa-installable', onInstallable)
    window.addEventListener('online', onOnline)
    window.addEventListener('offline', onOffline)
    return () => {
      window.removeEventListener('pwa-installable', onInstallable)
      window.removeEventListener('online', onOnline)
      window.removeEventListener('offline', onOffline)
    }
  }, []) // eslint-disable-line react-hooks/exhaustive-deps

  useLiveEvent('notification', (n) => {
    setToast(n)
    setTimeout(() => setToast((t) => (t?.id === n.id ? null : t)), 7000)
    navigator.vibrate?.([80, 60, 80])
    // Push (service worker) shows background alerts; this is the fallback where push isn't available.
    if (!pushOn && document.hidden && permission === 'granted') {
      try { new Notification('SocietySathi', { body: n.message, tag: `n${n.id}` }) } catch { /* some mobile browsers need a service worker */ }
    }
  })

  const askPermission = async () => {
    const result = await enablePush({ prompt: true })
    setPushOn(result === 'granted')
    // Browsers without push (or on plain http) can still show alerts while the app is open.
    setPermission(result === 'unsupported' ? await Notification.requestPermission() : result)
  }
  const showIosTip = isIos() && !isStandalone() && !iosTipHidden
  const unread = data?.unread ?? 0
  const links = [...(NAV[user.role] ?? []), ['/notifications', Bell, 'Alerts']]

  const role = { RESIDENT: 'Resident', STAFF: 'Staff', SECURITY: 'Security', ADMIN: 'Society admin' }[user.role]
  const displayName = user.name.replace(/^Admin - .*/, 'Society admin')
  // "Aman (Flat B-204)" -> "Aman"
  const greetName = displayName.split(/[\s(]/)[0]

  return (
    <div className="app">
      <header className="topbar">
        <Link to="/profile" className="me" title="My profile">
          <span className="avatar">{initials(user.name)}</span>
          <div className="me-text">
            <div className="brand">{user.role === 'ADMIN' ? 'Society admin' : `Hi, ${greetName}`}</div>
            <div className="sub">
              <span className={`live-dot ${connected ? 'on' : ''}`} title={connected ? 'Live updates on' : 'Reconnecting…'} />
              {user.societyName || role}
            </div>
          </div>
        </Link>
        <Link to="/" className="desk-brand">
          <img src="/icons/icon-192.png" alt="" width="30" height="30" /> SocietySathi
        </Link>
        <div className="top-actions">
          {installable && <button className="install-btn" onClick={installApp}><Ic as={Download} /> Install app</button>}
          <Link to="/profile" className="desk-user" title="My profile">
            <span className="avatar">{initials(user.name)}</span>
            <span className="desk-user-text">
              <b>{displayName}</b>
              <span>
                <span className={`live-dot ${connected ? 'on' : ''}`} />
                {role}{user.societyName ? ` · ${user.societyName}` : ''}
              </span>
            </span>
          </Link>
          <button className="link" onClick={logout}>Log out</button>
        </div>
      </header>

      <nav className="nav" aria-label="Main">
        {links.map(([to, Icon, label]) => (
          <NavLink key={to} to={to} end={to === '/admin'} className={({ isActive }) => (isActive ? 'tab active' : 'tab')}>
            <span className="tab-icon">
              <Icon size={20} strokeWidth={2} aria-hidden="true" />
              {to === '/notifications' && unread > 0 && <span className="badge">{unread}</span>}
            </span>
            <span className="tab-label">{label}</span>
          </NavLink>
        ))}
        <NavLink to="/profile" className={({ isActive }) => (isActive ? 'tab active desk-only' : 'tab desk-only')}>
          <span className="tab-icon"><UserRound size={20} strokeWidth={2} aria-hidden="true" /></span><span className="tab-label">My profile</span>
        </NavLink>
      </nav>

      <div className="main-col">
        {!online && <div className="offline-banner">You're offline. Showing the last loaded data; changes need a connection.</div>}
        {permission === 'default' && (
          <button className="alert-banner" onClick={askPermission}>
            <Ic as={BellRing} /> Turn on alerts{pushSupported() ? ', even when the app is closed' : ''}, so you know the moment your staff arrive
          </button>
        )}
        {showIosTip && (
          <div className="alert-banner ios-tip">
            <span><Ic as={Share} /> On iPhone: tap <b>Share</b> → <b>Add to Home Screen</b>, then open SocietySathi from there to get alerts.</span>
            <button className="link-dark" onClick={() => { localStorage.setItem('societysathi.iosTip', 'hidden'); setIosTipHidden(true) }} aria-label="Hide"><Ic as={X} /></button>
          </div>
        )}
        <main className="content">
          <Outlet />
        </main>
      </div>

      {toast && (
        <div className="toast" role="status" onClick={() => setToast(null)}><Ic as={BellRing} /> {toast.message}</div>
      )}
    </div>
  )
}
