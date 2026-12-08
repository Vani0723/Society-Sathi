export function ErrorBox({ error }) {
  return error ? <div className="error">{error}</div> : null
}

export function Empty({ children }) {
  return <div className="empty">{children}</div>
}

const STATUS = {
  NOT_ARRIVED: ['Not arrived yet', 'grey'],
  INSIDE: ['Inside now', 'green'],
  LEFT: ['Came & left', 'blue'],
  ON_LEAVE: ['On leave', 'orange'],
  REQUESTED: ['Waiting for reply', 'orange'],
  ACTIVE: ['Active', 'green'],
  REJECTED: ['Declined', 'red'],
  ENDED: ['Ended', 'grey'],
  CANCELLED: ['Cancelled', 'grey'],
}

export function Pill({ status, children }) {
  const [label, color] = STATUS[status] ?? [status, 'grey']
  return <span className={`pill ${color}`}>{children ?? label}</span>
}
