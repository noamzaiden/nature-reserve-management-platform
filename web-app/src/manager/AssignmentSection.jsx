import { useMemo, useState } from 'react'
import Icon from '../components/Icon'
import { Badge } from '../components/ui'
import { formatRelativeTime } from '../lib/format'
import { formatPhone, formatRangerStatus, rangerStatusTone, sortByAvailability, unavailableReason } from '../lib/rangers'

const OPEN_STATUSES = ['PENDING', 'ACCEPTED']
const initials = (name) => name.split(' ').map((part) => part[0]).join('').slice(0, 2)
const ago = (value) => formatRelativeTime(value).toLowerCase()

function AssigneeCard({ assignment, ranger, isClosed, isSaving, onWithdraw }) {
  const titles = {
    PENDING: `Waiting for ${assignment.rangerName} to answer`,
    ACCEPTED: `${assignment.rangerName} is on it`,
    COMPLETED: `Handled by ${assignment.rangerName}`
  }
  const details = {
    PENDING: `Sent ${ago(assignment.offeredAt)}`,
    ACCEPTED: `Accepted ${ago(assignment.respondedAt || assignment.offeredAt)}`,
    COMPLETED: `Finished ${ago(assignment.finishedAt)}`
  }

  return (
    <div className={`assignee-card assignee-${assignment.status.toLowerCase()}`}>
      <span className={`ranger-avatar status-${(ranger?.status || 'off_duty').toLowerCase()}`} aria-hidden="true">{initials(assignment.rangerName)}</span>
      <div className="ranger-main">
        <strong>{titles[assignment.status] || assignment.rangerName}</strong>
        <span className="subtle">{details[assignment.status]}</span>
        {ranger ? <a className="ranger-phone" href={`tel:${ranger.phone}`}><Icon name="phone" size={14} />{formatPhone(ranger.phone)}</a> : null}
        {assignment.instructions ? <span className="assignee-note"><strong>Instructions:</strong> {assignment.instructions}</span> : null}
        {assignment.status === 'COMPLETED' && assignment.responseNote ? <span className="assignee-note"><strong>Note:</strong> {assignment.responseNote}</span> : null}
      </div>
      {!isClosed && OPEN_STATUSES.includes(assignment.status) ? (
        <button type="button" className="btn btn-ghost btn-sm" disabled={isSaving} onClick={onWithdraw}>
          {assignment.status === 'PENDING' ? 'Withdraw' : 'Take off'}
        </button>
      ) : null}
    </div>
  )
}

// Who handles the event: send an available ranger, follow their answer, or replace them
export default function AssignmentSection({ event, rangers, isSaving, onAssign, onOpenRangers }) {
  const [chosenRangerId, setChosenRangerId] = useState('')
  const [instructions, setInstructions] = useState('')
  const [isReplacing, setReplacing] = useState(false)

  const assignment = event.assignment
  const isOpen = Boolean(assignment && OPEN_STATUSES.includes(assignment.status))
  const isClosed = event.status === 'CLOSED'
  const reserveRangers = useMemo(
    () => sortByAvailability(rangers.filter((ranger) => ranger.reserveId === event.reserveId && ranger.id !== assignment?.rangerId)),
    [rangers, event.reserveId, assignment?.rangerId]
  )
  const assignedRanger = assignment ? rangers.find((ranger) => ranger.id === assignment.rangerId) : null
  const chosen = reserveRangers.find((ranger) => String(ranger.id) === chosenRangerId)
  const showPicker = !isClosed && (!isOpen || isReplacing)

  async function send() {
    if (await onAssign(Number(chosenRangerId), instructions, chosen)) {
      setChosenRangerId('')
      setInstructions('')
      setReplacing(false)
    }
  }

  return (
    <section className="drawer-section">
      <div className="list-item-head">
        <h3>Ranger</h3>
        {isOpen && !isClosed && !isReplacing ? <button type="button" className="btn btn-ghost btn-sm" onClick={() => setReplacing(true)}>Send someone else</button> : null}
      </div>

      {assignment ? (
        <AssigneeCard assignment={assignment} ranger={assignedRanger} isClosed={isClosed} isSaving={isSaving} onWithdraw={() => onAssign(null)} />
      ) : isClosed ? <p className="subtle">No ranger was sent.</p> : null}

      {showPicker && reserveRangers.length > 0 ? (
        <div className="assign-picker">
          <select className="input" aria-label="Ranger to send" value={chosenRangerId} onChange={(changeEvent) => setChosenRangerId(changeEvent.target.value)}>
            <option value="">Choose an available ranger...</option>
            {reserveRangers.map((ranger) => {
              const reason = unavailableReason(ranger)
              return (
                <option key={ranger.id} value={ranger.id} disabled={Boolean(reason)}>
                  {ranger.fullName} · {reason || (ranger.account ? 'available' : 'available, by phone')}
                </option>
              )
            })}
          </select>
          {chosen ? (
            <>
              <textarea className="input" value={instructions} maxLength={500} onChange={(changeEvent) => setInstructions(changeEvent.target.value)} placeholder="Instructions for the ranger (optional)" rows={2} />
              <p className="field-hint">
                {chosen.account
                  ? `${chosen.fullName} gets the offer in the app and has to accept it.`
                  : `${chosen.fullName} has no app. Call them; they are marked as on it right away.`}
              </p>
            </>
          ) : null}
          <div className="form-actions">
            {isReplacing ? <button type="button" className="btn btn-secondary btn-sm" onClick={() => setReplacing(false)}>Cancel</button> : null}
            <button type="button" className="btn btn-primary btn-sm" disabled={!chosen || isSaving} onClick={send}>
              <Icon name="users" size={15} />{isOpen ? 'Send instead' : 'Send ranger'}
            </button>
          </div>
        </div>
      ) : null}

      {showPicker && reserveRangers.length === 0 ? (
        <p className="subtle">There are no other rangers in this reserve. <button type="button" className="btn btn-ghost btn-sm" onClick={onOpenRangers}>Add rangers</button></p>
      ) : null}

      {assignedRanger && isOpen ? (
        <span className="subtle">Ranger status: <Badge tone={rangerStatusTone(assignedRanger.status)}>{formatRangerStatus(assignedRanger.status)}</Badge></span>
      ) : null}
    </section>
  )
}
