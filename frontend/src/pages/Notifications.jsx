import { useEffect } from 'react'
import { api } from '../api.js'
import { useApi } from '../hooks.js'
import { useLiveEvent } from '../live.jsx'
import { Empty, ErrorBox } from '../components/ui.jsx'
import { fmtDateTime } from '../format.js'

export default function Notifications() {
  const { data, error } = useApi('/notifications', { pollMs: 60000, live: ['notification'] })

  // Opening this page marks everything as read (the badge clears on the next poll).
  useEffect(() => { api('/notifications/read-all', { method: 'POST' }).catch(() => {}) }, [])
  // Alerts arriving while this page is open count as read.
  useLiveEvent('notification', () => api('/notifications/read-all', { method: 'POST' }).catch(() => {}))

  return (
    <>
      <h2>Alerts</h2>
      <ErrorBox error={error} />
      {data?.items.length === 0 && <Empty>No alerts yet. You'll be told here when your staff arrive, leave or go on leave.</Empty>}
      <ul className="list">
        {data?.items.map((n) => (
          <li key={n.id} className={`card notif ${n.seen ? '' : 'unseen'}`}>
            <div>{n.message}</div>
            <div className="small muted">{fmtDateTime(n.createdAt)}</div>
          </li>
        ))}
      </ul>
    </>
  )
}
