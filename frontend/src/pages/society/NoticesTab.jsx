import { Pin } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { fmtDateTime } from '../../format.js'

export const NOTICE_CATS = {
  GENERAL: ['General', 'grey'],
  MAINTENANCE: ['Maintenance', 'blue'],
  URGENT: ['Urgent', 'red'],
  EVENT: ['Event', 'green'],
  RULES: ['Rules', 'orange'],
}

export default function NoticesTab({ sid, isAdmin }) {
  const { data, error, reload } = useApi(`/societies/${sid}/notices`, { live: ['notification'] })
  const [err, setErr] = useState(null)

  const act = async (fn) => { try { await fn(); setErr(null); reload() } catch (e) { setErr(e.message) } }

  return (
    <>
      {isAdmin && <NoticeForm sid={sid} onPosted={reload} />}
      <ErrorBox error={error || err} />
      {data?.length === 0 && <Empty>No notices yet.</Empty>}
      <ul className="list">
        {data?.map((n) => {
          const [label, color] = NOTICE_CATS[n.category] ?? [n.category, 'grey']
          return (
            <li key={n.id} className={`card notice ${n.pinned ? 'pinned' : ''} ${n.category === 'URGENT' ? 'urgent' : ''}`}>
              <div className="row between">
                <span className={`pill ${color}`}>{label}</span>
                <span className="small muted">{n.pinned && <><Ic as={Pin} className="pin" /> </>}{fmtDateTime(n.createdAt)}</span>
              </div>
              <div className="title">{n.title}</div>
              <div className="notice-body">{n.body}</div>
              <div className="small muted">
                {n.createdBy ? `— ${n.createdBy.replace(/^Admin - /, 'Admin, ')}` : ''}
                {isAdmin && ` · ${n.audience === 'EVERYONE' ? 'visible to staff too' : 'residents & security only'}`}
              </div>
              {isAdmin && (
                <div className="row gap">
                  <button className="secondary small" onClick={() => act(() => api(`/societies/${sid}/notices/${n.id}/pin`, { method: 'PUT', body: { pinned: !n.pinned } }))}>
                    {n.pinned ? 'Unpin' : <><Ic as={Pin} /> Pin</>}
                  </button>
                  <button className="danger small" onClick={() => confirm('Delete this notice?') && act(() => api(`/societies/${sid}/notices/${n.id}`, { method: 'DELETE' }))}>Delete</button>
                </div>
              )}
            </li>
          )
        })}
      </ul>
    </>
  )
}

function NoticeForm({ sid, onPosted }) {
  const empty = { title: '', body: '', category: 'GENERAL', audience: 'RESIDENTS', pinned: false }
  const [open, setOpen] = useState(false)
  const [form, setForm] = useState(empty)
  const [error, setError] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.type === 'checkbox' ? e.target.checked : e.target.value })

  const post = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/notices`, { method: 'POST', body: form })
      setForm(empty)
      setOpen(false)
      setError(null)
      onPosted()
    } catch (err) { setError(err.message) }
  }

  if (!open) return <button className="primary add-btn" onClick={() => setOpen(true)}>＋ Post a notice</button>
  return (
    <form className="card" onSubmit={post}>
      <label>Title<input value={form.title} onChange={set('title')} maxLength={150} required /></label>
      <label>Message<textarea rows={4} value={form.body} onChange={set('body')} maxLength={3000} required /></label>
      <div className="row gap">
        <label className="grow">Type
          <select value={form.category} onChange={set('category')}>
            {Object.entries(NOTICE_CATS).map(([k, [l]]) => <option key={k} value={k}>{l}</option>)}
          </select>
        </label>
        <label className="grow">Who sees it
          <select value={form.audience} onChange={set('audience')}>
            <option value="RESIDENTS">Residents & security</option>
            <option value="EVERYONE">Everyone, incl. staff</option>
          </select>
        </label>
      </div>
      <label className="check"><input type="checkbox" checked={form.pinned} onChange={set('pinned')} /> Pin to top</label>
      <p className="small muted">
        Residents and guards get an alert. {form.audience === 'EVERYONE' && form.category === 'URGENT' && 'Staff working here will also be alerted.'}
      </p>
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={() => setOpen(false)}>Cancel</button>
        <button className="primary grow">Post notice</button>
      </div>
    </form>
  )
}
