import { useEffect, useState } from 'react'
import { errorMessage, resolveMediaUrl } from '../api/client'
import { eventApi } from '../api/endpoints'
import Drawer from '../components/Drawer'
import Icon, { EVENT_TYPE_ICONS } from '../components/Icon'
import { useToast } from '../components/Toasts'
import { Badge, PriorityBadge, SegmentedControl, StatusBadge } from '../components/ui'
import { EVENT_TYPES, PRIORITIES, STATUSES, formatEventType, formatPriority, formatStatus } from '../lib/eventTypes'
import { formatCoordinates, formatDate, formatRelativeTime } from '../lib/format'

const ACTION_LABELS = {
  EVENT_CREATED: 'Event created',
  TRAVELER_REPORT_CREATED: 'Reported by a traveler',
  STATUS_UPDATED: 'Status changed',
  PRIORITY_UPDATED: 'Priority changed',
  PUBLISH_STATE_UPDATED: 'Visibility changed',
  DETAILS_UPDATED: 'Details edited'
}

// turns "OPEN to IN_PROGRESS" into "Open → In progress"
function readableNote(entry) {
  if (!entry.note) {
    return ''
  }
  if (entry.action === 'STATUS_UPDATED' || entry.action === 'PRIORITY_UPDATED') {
    const format = entry.action === 'STATUS_UPDATED' ? formatStatus : formatPriority
    return entry.note.split(' to ').map(format).join(' → ')
  }
  if (entry.action === 'EVENT_CREATED' || entry.action === 'TRAVELER_REPORT_CREATED') {
    return ''
  }
  return entry.note
}

export default function EventDrawer({ event, onClose, onEventUpdated }) {
  const toast = useToast()
  const [history, setHistory] = useState([])
  const [isEditing, setEditing] = useState(false)
  const [draft, setDraft] = useState({ type: event.type, description: event.description || '' })
  const [isSaving, setSaving] = useState(false)

  // reload the history whenever the event changes
  useEffect(() => {
    let isCurrent = true
    eventApi.history(event.id)
      .then((entries) => isCurrent && setHistory(entries))
      .catch(() => isCurrent && setHistory([]))
    return () => {
      isCurrent = false
    }
  }, [event.id, event.updatedAt])

  async function run(request, successMessage) {
    setSaving(true)
    try {
      onEventUpdated(await request())
      toast.success(successMessage)
      return true
    } catch (error) {
      toast.error(errorMessage(error, 'Could not update the event.'))
      return false
    } finally {
      setSaving(false)
    }
  }

  async function saveDetails(submitEvent) {
    submitEvent.preventDefault()
    const isSaved = await run(() => eventApi.updateDetails(event.id, { type: draft.type, description: draft.description }), 'Event details saved.')
    if (isSaved) {
      setEditing(false)
    }
  }

  const media = event.media || []
  const isTravelerReport = event.origin === 'TRAVELER_REPORT'

  return (
    <Drawer
      onClose={onClose}
      title={<span className="event-item-title"><span className="event-type-icon"><Icon name={EVENT_TYPE_ICONS[event.type]} size={16} /></span><h2>{formatEventType(event.type)}</h2></span>}
      subtitle={`${event.reserveName} · reported ${formatRelativeTime(event.createdAt).toLowerCase()}`}
    >
      <div className="badge-row">
        <PriorityBadge priority={event.priority} />
        <StatusBadge status={event.status} />
        {isTravelerReport ? <Badge tone="traveler">Traveler report</Badge> : <Badge>Created by staff</Badge>}
      </div>

      <section className="drawer-section">
        <h3>Status</h3>
        <SegmentedControl label="Status" value={event.status} options={STATUSES} onChange={(status) => status !== event.status && run(() => eventApi.updateStatus(event.id, status), `Marked as ${formatStatus(status).toLowerCase()}.`)} />
      </section>

      <section className="drawer-section">
        <h3>Priority</h3>
        <SegmentedControl label="Priority" value={event.priority} options={PRIORITIES} onChange={(priority) => priority !== event.priority && run(() => eventApi.updatePriority(event.id, priority), `Priority set to ${formatPriority(priority).toLowerCase()}.`)} />
      </section>

      <div className={event.publishedToTravelers ? 'publish-box is-published' : 'publish-box'}>
        <div>
          <strong>{event.publishedToTravelers ? 'Visible in the traveler app' : 'Only visible to staff'}</strong>
          <p>{event.publishedToTravelers ? 'Travelers nearby see this alert on their phones.' : 'Publish it to warn travelers in the area.'}</p>
        </div>
        <button type="button" className={event.publishedToTravelers ? 'btn btn-secondary btn-sm' : 'btn btn-primary btn-sm'} disabled={isSaving} onClick={() => run(() => eventApi.updatePublished(event.id, !event.publishedToTravelers), event.publishedToTravelers ? 'Hidden from travelers.' : 'Published to travelers.')}>
          <Icon name={event.publishedToTravelers ? 'eyeOff' : 'eye'} size={15} />{event.publishedToTravelers ? 'Hide' : 'Publish'}
        </button>
      </div>

      <section className="drawer-section">
        <div className="list-item-head">
          <h3>Description</h3>
          {!isEditing ? <button type="button" className="btn btn-ghost btn-sm" onClick={() => { setDraft({ type: event.type, description: event.description || '' }); setEditing(true) }}><Icon name="edit" size={15} />Edit</button> : null}
        </div>
        {isEditing ? (
          <form className="stack" onSubmit={saveDetails}>
            <label className="field">Type<select value={draft.type} onChange={(changeEvent) => setDraft((current) => ({ ...current, type: changeEvent.target.value }))}>{EVENT_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
            <label className="field">Description<textarea value={draft.description} maxLength={1000} onChange={(changeEvent) => setDraft((current) => ({ ...current, description: changeEvent.target.value }))} /><span className="field-hint">{isTravelerReport ? 'Tidy up the traveler\'s wording before publishing it.' : 'Shown to travelers when the event is published.'}</span></label>
            <div className="form-actions"><button type="button" className="btn btn-secondary btn-sm" onClick={() => setEditing(false)}>Cancel</button><button type="submit" className="btn btn-primary btn-sm" disabled={isSaving}>Save</button></div>
          </form>
        ) : <p>{event.description || <span className="muted">No description provided.</span>}</p>}
      </section>

      <dl className="detail-grid">
        <div><dt>Reported by</dt><dd>{event.reporterName || (isTravelerReport ? 'Anonymous traveler' : 'Reserve staff')}</dd></div>
        <div><dt>Location</dt><dd>{formatCoordinates(event.latitude, event.longitude)}</dd></div>
        <div><dt>Created</dt><dd>{formatDate(event.createdAt)}</dd></div>
        <div><dt>{event.closedAt ? 'Closed' : 'Last update'}</dt><dd>{formatDate(event.closedAt || event.updatedAt || event.createdAt)}</dd></div>
      </dl>

      {media.length > 0 ? (
        <section className="drawer-section">
          <h3>Attachments</h3>
          <div className="media-grid">
            {media.map((item) => item.mediaType === 'IMAGE'
              ? <a key={item.id} href={resolveMediaUrl(item.mediaUrl)} target="_blank" rel="noreferrer"><img src={resolveMediaUrl(item.mediaUrl)} alt={item.originalFilename || 'Report photo'} loading="lazy" /></a>
              : <a key={item.id} href={resolveMediaUrl(item.mediaUrl)} target="_blank" rel="noreferrer" className="btn btn-secondary btn-sm">Video</a>)}
          </div>
        </section>
      ) : null}

      <section className="drawer-section">
        <h3><Icon name="history" size={13} /> History</h3>
        {history.length === 0 ? <p className="subtle">No changes recorded yet.</p> : (
          <ol className="timeline">
            {history.map((entry) => (
              <li key={entry.id}>
                <strong>{ACTION_LABELS[entry.action] || entry.action}{readableNote(entry) ? `: ${readableNote(entry)}` : ''}</strong>
                <span>{entry.performedByName || (entry.action === 'TRAVELER_REPORT_CREATED' ? 'Traveler' : 'System')} · {formatDate(entry.createdAt)}</span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </Drawer>
  )
}
