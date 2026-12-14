import { CatLabel } from '../../components/icons.jsx'
import { useState } from 'react'
import { useApi } from '../../hooks.js'
import { Empty, ErrorBox } from '../../components/ui.jsx'
import { duration, fmtTime, isoDay } from '../../format.js'

/** Day-wise digital register: replaces the paper entry book. */
export default function GateRegister() {
  const [date, setDate] = useState(isoDay())
  const { data, error } = useApi(`/gate/logs?date=${date}`, { live: ['gate'] })

  return (
    <>
      <h2>Gate register</h2>
      <label>Date<input type="date" max={isoDay()} value={date} onChange={(e) => setDate(e.target.value)} /></label>
      <ErrorBox error={error} />
      {data?.length === 0 && <Empty>No entries on this day.</Empty>}
      {data?.length > 0 && (
        <div className="card attendance">
          <div className="small"><b>{data.length}</b> entries</div>
          <table>
            <thead><tr><th>Name</th><th>In</th><th>Out</th><th>Time</th></tr></thead>
            <tbody>
              {data.map((l) => (
                <tr key={l.id}>
                  <td>{l.staffName}<div className="small muted"><CatLabel c={l.category} /></div></td>
                  <td>{fmtTime(l.entryTime)}</td>
                  <td>{l.exitTime ? fmtTime(l.exitTime) : <span className="pill green">inside</span>}</td>
                  <td className="small">{duration(l.entryTime, l.exitTime)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  )
}
