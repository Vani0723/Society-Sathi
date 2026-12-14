import { DoorOpen, Megaphone, Search, TreePalm } from 'lucide-react'
/** Split screen for login / sign-up: welcome panel on wide screens, compact header on phones. */
export default function AuthShell({ title, subtitle, children }) {
  return (
    <div className="auth-shell">
      <aside className="auth-hero">
        <div className="hero-brand">
          <img src="/icons/icon-192.png" alt="" width="44" height="44" />
          <span>SocietySathi</span>
        </div>
        <h2 className="hero-title">Your society's cooks, maids & repair help, <em>in one place.</em></h2>
        <ul className="hero-points">
          <li><span><Search size={20} /></span><div><b>Find help for any day</b><br />See who's free, their monthly, daily and per-visit rates.</div></li>
          <li><span><DoorOpen size={20} /></span><div><b>Know when they arrive</b><br />The guard scans a QR pass, and you get an alert instantly.</div></li>
          <li><span><TreePalm size={20} /></span><div><b>Plan for holidays</b><br />Staff mark leave early, so you can book a replacement in time.</div></li>
          <li><span><Megaphone size={20} /></span><div><b>Society notices, contacts & clubhouse</b><br />Everything from the office, in your pocket.</div></li>
        </ul>
      </aside>
      <main className="auth-main">
        <div className="auth-box">
          <div className="auth-mobile-brand">
            <img src="/icons/icon-192.png" alt="" width="36" height="36" /> SocietySathi
          </div>
          <h1>{title}</h1>
          {subtitle && <p className="muted">{subtitle}</p>}
          {children}
        </div>
      </main>
    </div>
  )
}
