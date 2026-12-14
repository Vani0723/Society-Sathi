import { Clock, MapPin } from 'lucide-react'
import { Ic } from '../../components/icons.jsx'
import { useState } from 'react'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { fmtTime, isoDay } from '../../format.js'

export default function EventsTab({ sid, isAdmin }) {
  const { data, error, reload } = useApi(`/societies/${sid}/events`, { live: ['notification'] })

  return (
    <>
      {isAdmin && <EventForm sid={sid} onAdded={reload} />}
      <ErrorBox error={error} />
      {data?.length === 0 && <Empty>No upcoming events.</Empty>}
      <ul className="list">
        {data?.map((e) => {
          const d = new Date(e.startTime)
          return (
            <li key={e.id} className="card event">
              <div className="date-block">
                <div className="date-month">{d.toLocaleDateString('en-IN', { month: 'short' })}</div>
                <div className="date-day">{d.getDate()}</div>
                <div className="date-wd">{d.toLocaleDateString('en-IN', { weekday: 'short' })}</div>
              </div>
              <div className="grow">
                <div className="title">{e.title}</div>
                <div className="small muted">
                  <Ic as={Clock} /> {fmtTime(e.startTime)}{e.endTime && ` - ${fmtTime(e.endTime)}`}{e.location && <> · <Ic as={MapPin} /> {e.location}</>}
                </div>
                {e.description && <div className="small event-desc">{e.description}</div>}
                {isAdmin && (
                  <button className="danger small" onClick={async () => { if (confirm(`Delete "${e.title}"?`)) { await api(`/societies/${sid}/events/${e.id}`, { method: 'DELETE' }); reload() } }}>Delete</button>
                )}
              </div>
            </li>
          )
        })}
      </ul>
    </>
  )
}

function EventForm({ sid, onAdded }) {
  const empty = { title: '', description: '', location: '', date: isoDay(), from: '18:00', to: '20:00' }
  const [open, setOpen] = useState(false)
  const [form, setForm] = useState(empty)
  const [error, setError] = useState(null)
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value })

  const save = async (e) => {
    e.preventDefault()
    try {
      await api(`/societies/${sid}/events`, {
        method: 'POST',
        body: {
          title: form.title, description: form.description, location: form.location,
          startTime: `${form.date}T${form.from}`, endTime: form.to ? `${form.date}T${form.to}` : null,
        },
      })
      setForm(empty)
      setOpen(false)
      setError(null)
      onAdded()
    } catch (err) { setError(err.message) }
  }

  if (!open) return <button className="primary add-btn" onClick={() => setOpen(true)}>＋ Add an event</button>
  return (
    <form className="card" onSubmit={save}>
      <label>Event<input value={form.title} onChange={set('title')} placeholder="e.g. Holi celebration" required /></label>
      <label>Where<input value={form.location} onChange={set('location')} placeholder="e.g. Clubhouse lawn" /></label>
      <div className="row gap">
        <label className="grow">Date<input type="date" min={isoDay()} value={form.date} onChange={set('date')} required /></label>
        <label>From<input type="time" value={form.from} onChange={set('from')} required /></label>
        <label>To<input type="time" value={form.to} onChange={set('to')} /></label>
      </div>
      <label>Details<textarea rows={3} value={form.description} onChange={set('description')} /></label>
      <p className="small muted">All residents and guards will get an alert.</p>
      <ErrorBox error={error} />
      <div className="row gap">
        <button type="button" className="secondary grow" onClick={() => setOpen(false)}>Cancel</button>
        <button className="primary grow">Add event</button>
      </div>
    </form>
  )
}
