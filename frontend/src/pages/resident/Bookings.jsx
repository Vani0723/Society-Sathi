import { Phone } from 'lucide-react'
import { CatLabel, Ic } from '../../components/icons.jsx'
import { api } from '../../api.js'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox, Pill } from '../../components/ui.jsx'
import { fmtDate, visitText, money, rateUnit, typeLabel } from '../../format.js'

/** All bookings: shared by residents and staff (staff see the resident side). */
export default function Bookings() {
  const { data, error, reload } = useApi('/engagements/mine', { live: ['notification'] })

  const end = async (e) => {
    const verb = e.status === 'REQUESTED' ? 'Withdraw this request' : 'End this arrangement'
    if (!confirm(`${verb} with ${e.staff.name}?`)) return
    try { await api(`/engagements/${e.id}/end`, { method: 'POST' }); reload() } catch (err) { alert(err.message) }
  }

  return (
    <>
      <h2>Your bookings</h2>
      <ErrorBox error={error} />
      {data?.length === 0 && <Empty>No bookings yet.</Empty>}
      <ul className="list">
        {data?.map((e) => (
          <li key={e.id} className="card">
            <div className="row between">
              <div>
                <div className="title">{e.staff.name}</div>
                <div className="small muted"><CatLabel c={e.staff.category} /> · {typeLabel(e.type)}{e.rate != null && ` · ${money(e.rate)}/${rateUnit(e.type)}`}</div>
              </div>
              <Pill status={e.status} />
            </div>
            <div className="small">{fmtDate(e.startDate)} → {e.endDate ? fmtDate(e.endDate) : 'ongoing'}{visitText(e) && ` · ${visitText(e)}`}</div>
            {e.staff.phone && <a className="small" href={`tel:${e.staff.phone}`}><Ic as={Phone} /> {e.staff.phone}</a>}
            {['REQUESTED', 'ACTIVE'].includes(e.status) && (
              <button className="danger small" onClick={() => end(e)}>{e.status === 'REQUESTED' ? 'Withdraw' : 'End'}</button>
            )}
          </li>
        ))}
      </ul>
    </>
  )
}
