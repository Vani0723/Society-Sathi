import { useEffect, useState } from 'react'
import { api } from '../../api.js'
import { ErrorBox } from '../../components/ui.jsx'
import { CATEGORIES } from '../../format.js'
import { AvailabilityFields, CapacityFields, RateFields } from '../../components/StaffFields.jsx'

export default function StaffProfile() {
  const [form, setForm] = useState(null)
  const [societies, setSocieties] = useState([])
  const [error, setError] = useState(null)
  const [saved, setSaved] = useState(false)

  useEffect(() => {
    Promise.all([api('/staff/me'), api('/societies')])
      .then(([p, s]) => {
        setSocieties(s)
        setForm({
          category: p.category, skills: p.skills ?? '', experienceYears: p.experienceYears ?? '',
          expectedMonthlyRate: p.expectedMonthlyRate ?? '', dailyRate: p.dailyRate ?? '', perVisitRate: p.perVisitRate ?? '',
          hometown: p.hometown ?? '', about: p.about ?? '',
          availableForWork: p.availableForWork, societyIds: p.societies.map((x) => x.id),
          workingDays: p.workingDays, freeSlots: p.freeSlots,
          maxFlats: p.maxFlats ?? '', maxJobsPerDay: p.maxJobsPerDay ?? '',
        })
      })
      .catch((e) => setError(e.message))
  }, [])

  if (!form) return <ErrorBox error={error} />

  const set = (k) => (e) => { setSaved(false); setForm({ ...form, [k]: e.target.value }) }
  const toggle = (id) => setForm({
    ...form, societyIds: form.societyIds.includes(id) ? form.societyIds.filter((x) => x !== id) : [...form.societyIds, id],
  })

  const save = async (e) => {
    e.preventDefault()
    const num = (v) => (v === '' ? null : Number(v))
    try {
      await api('/staff/me', {
        method: 'PUT',
        body: {
          ...form, experienceYears: num(form.experienceYears), expectedMonthlyRate: num(form.expectedMonthlyRate),
          dailyRate: num(form.dailyRate), perVisitRate: num(form.perVisitRate),
          maxFlats: num(form.maxFlats), maxJobsPerDay: num(form.maxJobsPerDay),
        },
      })
      setError(null)
      setSaved(true)
    } catch (err) { setError(err.message) }
  }

  return (
    <>
      <h2>Work profile</h2>
      <form className="card" onSubmit={save}>
        <label className="check big-toggle">
          <input type="checkbox" checked={form.availableForWork} onChange={(e) => setForm({ ...form, availableForWork: e.target.checked })} />
          {form.availableForWork ? 'I can take more work' : 'I am fully booked'}
        </label>
        <label>Work type
          <select value={form.category} onChange={set('category')}>
            {Object.entries(CATEGORIES).map(([k, v]) => <option key={k} value={k}>{v.icon} {v.label}</option>)}
          </select>
        </label>
        <label>Skills<input value={form.skills} onChange={set('skills')} /></label>
        <label>Experience (years)<input type="number" min={0} value={form.experienceYears} onChange={set('experienceYears')} /></label>
        <RateFields form={form} set={set} />
        <AvailabilityFields workingDays={form.workingDays} freeSlots={form.freeSlots}
          onChange={(v) => { setSaved(false); setForm({ ...form, ...v }) }} />
        <CapacityFields category={form.category} form={form} set={set} />
        <label>Hometown<input value={form.hometown} onChange={set('hometown')} /></label>
        <label>About me<textarea rows={3} value={form.about} onChange={set('about')} /></label>
        <fieldset>
          <legend>Societies where I work / can work</legend>
          {societies.map((s) => (
            <label key={s.id} className="check"><input type="checkbox" checked={form.societyIds.includes(s.id)} onChange={() => toggle(s.id)} /> {s.name}</label>
          ))}
        </fieldset>
        <ErrorBox error={error} />
        {saved && <div className="success">Saved.</div>}
        <button className="primary">Save</button>
      </form>
    </>
  )
}
