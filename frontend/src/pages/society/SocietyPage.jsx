import { CalendarDays, Dumbbell, Megaphone, Phone } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../../auth.jsx'
import { useApi } from '../../hooks.js'
import { ErrorBox } from '../../components/ui.jsx'
import NoticesTab from './NoticesTab.jsx'
import ContactsTab from './ContactsTab.jsx'
import ClubTab from './ClubTab.jsx'
import EventsTab from './EventsTab.jsx'

const ALL_TABS = [
  ['notices', 'Notices', Megaphone],
  ['contacts', 'Contacts', Phone],
  ['club', 'Club', Dumbbell],
  ['events', 'Events', CalendarDays],
]

/** One society's notice board, directory, clubhouse and events. Staff pick among the societies they work in. */
export default function SocietyPage() {
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const isStaff = user.role === 'STAFF'
  const staffProfile = useApi(isStaff ? '/staff/me' : null)
  const staffSocieties = staffProfile.data?.societies ?? []

  const societyId = isStaff ? Number(params.get('society')) || staffSocieties[0]?.id : user.societyId
  const tabs = isStaff ? ALL_TABS.filter(([k]) => k === 'notices' || k === 'contacts') : ALL_TABS
  const tab = tabs.some(([k]) => k === params.get('tab')) ? params.get('tab') : 'notices'
  const isAdmin = user.role === 'ADMIN'

  const update = (k, v) => { const p = new URLSearchParams(params); p.set(k, v); setParams(p, { replace: true }) }

  if (isStaff && staffProfile.data && !staffSocieties.length) {
    return <div className="empty">Add the societies you work in to your profile to see their notices and contacts.</div>
  }

  return (
    <>
      {isStaff && staffSocieties.length > 1 && (
        <label className="society-picker">Society
          <select value={societyId ?? ''} onChange={(e) => update('society', e.target.value)}>
            {staffSocieties.map((s) => <option key={s.id} value={s.id}>{s.name}</option>)}
          </select>
        </label>
      )}
      <div className="chips tabs">
        {tabs.map(([k, label, TabIcon]) => (
          <button key={k} className={`chip ${k === tab ? 'on' : ''}`} onClick={() => update('tab', k)}><Ic as={TabIcon} /> {label}</button>
        ))}
      </div>
      <ErrorBox error={staffProfile.error} />
      {societyId && tab === 'notices' && <NoticesTab sid={societyId} isAdmin={isAdmin} />}
      {societyId && tab === 'contacts' && <ContactsTab sid={societyId} isAdmin={isAdmin} />}
      {societyId && tab === 'club' && <ClubTab sid={societyId} isAdmin={isAdmin} role={user.role} />}
      {societyId && tab === 'events' && <EventsTab sid={societyId} isAdmin={isAdmin} />}
    </>
  )
}
