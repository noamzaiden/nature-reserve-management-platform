import { useMemo, useState } from 'react'
import { errorMessage } from '../api/client'
import { rangerApi } from '../api/endpoints'
import Icon, { EVENT_TYPE_ICONS } from '../components/Icon'
import { useToast } from '../components/Toasts'
import { Badge, Card, EmptyState, PageHeader, SearchField, SegmentedControl, StatCard } from '../components/ui'
import { formatEventType } from '../lib/eventTypes'
import { MANAGER_STATUS_CHOICES, RANGER_STATUSES, formatChangedBy, formatPhone, formatRangerStatus, presenceOf, sortByAvailability, statusSince } from '../lib/rangers'

const emptyForm = { reserveId: '', fullName: '', phone: '', notes: '', status: 'AVAILABLE' }

const initials = (name) => name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('')

// the ranger's sign-in for the mobile app; only their manager can create or change it
function AppAccessPanel({ ranger, onSaved }) {
  const toast = useToast()
  const [email, setEmail] = useState(ranger.account?.email || '')
  const [password, setPassword] = useState('')
  const [isSaving, setSaving] = useState(false)
  const account = ranger.account

  async function run(request, message) {
    setSaving(true)
    try {
      onSaved(await request())
      setPassword('')
      toast.success(message)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not update app access.'))
    } finally {
      setSaving(false)
    }
  }

  function save(event) {
    event.preventDefault()
    const body = { email, password: password || null }
    const message = !account
      ? `${ranger.fullName} can now sign in to the app.`
      : password ? 'Password changed. The ranger was signed out of the app.' : 'Email updated.'
    run(() => rangerApi.saveAccount(ranger.id, body), message)
  }

  function remove() {
    if (window.confirm(`Remove ${ranger.fullName}'s app access? They will be signed out.`)) {
      run(() => rangerApi.removeAccount(ranger.id), 'App access removed.')
    }
  }

  return (
    <form className="access-panel" onSubmit={save}>
      <div className="list-item-head">
        <div><h3>App access</h3><p className="subtle">{account ? presenceOf(ranger).label : 'Let this ranger receive assignments in the mobile app.'}</p></div>
        {account ? <Badge tone={account.enabled ? 'success' : 'neutral'}>{account.enabled ? 'Active' : 'Paused'}</Badge> : null}
      </div>
      <label className="field">Email<input type="email" value={email} maxLength={255} onChange={(event) => setEmail(event.target.value)} placeholder="name@example.com" required /></label>
      <label className="field">{account ? 'New password' : 'Password'}<input type="password" value={password} minLength={8} maxLength={72} onChange={(event) => setPassword(event.target.value)} placeholder={account ? 'Leave empty to keep the current one' : 'At least 8 characters'} required={!account} autoComplete="new-password" /><span className="field-hint">Share it with the ranger in person. Changing it signs them out.</span></label>
      <div className="form-actions">
        {account ? <button type="button" className="btn btn-ghost btn-sm" disabled={isSaving} onClick={remove}>Remove access</button> : null}
        {account ? <button type="button" className="btn btn-secondary btn-sm" disabled={isSaving} onClick={() => run(() => rangerApi.setAccountEnabled(ranger.id, !account.enabled), account.enabled ? 'App access paused.' : 'App access resumed.')}>{account.enabled ? 'Pause access' : 'Resume access'}</button> : null}
        <button type="submit" className="btn btn-primary btn-sm" disabled={isSaving}>{account ? 'Save' : 'Give app access'}</button>
      </div>
    </form>
  )
}

export default function RangersPage({ rangers, reserveSummaries, headerActions, onRangerSaved, onRangerRemoved, onOpenEvent, onRequestReserve }) {
  const toast = useToast()
  const [search, setSearch] = useState('')
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [reserveFilter, setReserveFilter] = useState('')
  const [form, setForm] = useState(() => ({ ...emptyForm, reserveId: reserveSummaries[0] ? String(reserveSummaries[0].id) : '' }))
  const [editingId, setEditingId] = useState(null)
  const [isSaving, setSaving] = useState(false)

  const hasManyReserves = reserveSummaries.length > 1
  const counts = useMemo(() => {
    const result = { AVAILABLE: 0, BUSY: 0, ON_ASSIGNMENT: 0, OFF_DUTY: 0 }
    rangers.forEach((ranger) => { result[ranger.status] += 1 })
    return result
  }, [rangers])

  const visibleRangers = useMemo(() => {
    const query = search.trim().toLowerCase()
    const digits = query.replace(/\D/g, '')
    return sortByAvailability(rangers.filter((ranger) => {
      const matchesStatus = statusFilter === 'ALL' || ranger.status === statusFilter
      const matchesReserve = !reserveFilter || String(ranger.reserveId) === reserveFilter
      const matchesSearch = !query || ranger.fullName.toLowerCase().includes(query) || (digits && ranger.phone.includes(digits))
      return matchesStatus && matchesReserve && matchesSearch
    }))
  }, [rangers, search, statusFilter, reserveFilter])

  function resetForm() {
    setEditingId(null)
    setForm({ ...emptyForm, reserveId: form.reserveId || (reserveSummaries[0] ? String(reserveSummaries[0].id) : '') })
  }

  function startEdit(ranger) {
    setEditingId(ranger.id)
    setForm({ reserveId: String(ranger.reserveId), fullName: ranger.fullName, phone: formatPhone(ranger.phone), notes: ranger.notes || '', status: ranger.status })
  }

  async function submit(event) {
    event.preventDefault()
    setSaving(true)
    try {
      // with one reserve the selector is hidden, so the form may not have one yet
      const reserveId = form.reserveId || reserveSummaries[0]?.id
      // status changes happen in the list, so editing only sends the details
      const body = editingId ? { ...form, reserveId: Number(reserveId), status: null } : { ...form, reserveId: Number(reserveId) }
      const saved = editingId ? await rangerApi.update(editingId, body) : await rangerApi.create(body)
      onRangerSaved(saved)
      toast.success(editingId ? `Saved ${saved.fullName}.` : `Added ${saved.fullName} to the team.`)
      resetForm()
    } catch (error) {
      toast.error(errorMessage(error, 'Could not save the ranger.'))
    } finally {
      setSaving(false)
    }
  }

  async function changeStatus(ranger, status) {
    try {
      onRangerSaved(await rangerApi.updateStatus(ranger.id, status))
      toast.success(`${ranger.fullName} is now ${formatRangerStatus(status).toLowerCase()}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not change the status.'))
    }
  }

  async function remove(ranger) {
    if (!window.confirm(`Remove ${ranger.fullName} from the team?`)) {
      return
    }
    try {
      await rangerApi.remove(ranger.id)
      onRangerRemoved(ranger.id)
      if (editingId === ranger.id) {
        resetForm()
      }
      toast.success(`Removed ${ranger.fullName}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not remove the ranger.'))
    }
  }

  if (reserveSummaries.length === 0) {
    return (
      <>
        <PageHeader eyebrow="Field team" title="Rangers" actions={headerActions} />
        <Card>
          <EmptyState icon="users" title="Rangers belong to a reserve" action={<button type="button" className="btn btn-primary" onClick={onRequestReserve}>Request a reserve</button>}>
            Once a reserve is assigned to you, you can add its rangers here and send them to reports.
          </EmptyState>
        </Card>
      </>
    )
  }

  return (
    <>
      <PageHeader eyebrow="Field team" title="Rangers" subtitle="Who is available, who is busy, and who is handling which report." actions={headerActions} />
      <div className="stack">
        <div className="stat-grid">
          <StatCard icon="check" value={counts.AVAILABLE} label="Available" />
          <StatCard icon="alert" tone="info" value={counts.ON_ASSIGNMENT} label="On a report" />
          <StatCard icon="users" tone="warning" value={counts.BUSY} label="Busy" />
          <StatCard icon="lock" tone="neutral" value={counts.OFF_DUTY} label="Off duty" />
        </div>

        <div className="grid-main-side">
          <Card
            title={`${visibleRangers.length} of ${rangers.length} rangers`}
            actions={<SegmentedControl label="Status" value={statusFilter} onChange={setStatusFilter} options={[['ALL', 'All'], ...RANGER_STATUSES]} />}
            bodyClassName="card-body-flush"
          >
            <div className="filter-bar">
              <SearchField label="Search" value={search} onChange={setSearch} placeholder="Name or phone number" />
              {hasManyReserves ? (
                <label className="field">Reserve<select value={reserveFilter} onChange={(event) => setReserveFilter(event.target.value)}><option value="">All reserves</option>{reserveSummaries.map((reserve) => <option key={reserve.id} value={reserve.id}>{reserve.displayName}</option>)}</select></label>
              ) : null}
            </div>
            {rangers.length === 0 ? (
              <EmptyState icon="users" title="No rangers yet">Add the rangers who work in your reserves, then send them to reports from the event panel.</EmptyState>
            ) : visibleRangers.length === 0 ? (
              <EmptyState icon="search" title="No matching rangers">Try another filter.</EmptyState>
            ) : (
              <div className="list">
                {visibleRangers.map((ranger) => (
                  <div key={ranger.id} className={ranger.id === editingId ? 'ranger-row is-editing' : 'ranger-row'}>
                    <span className={`ranger-avatar status-${ranger.status.toLowerCase()}`} aria-hidden="true">{initials(ranger.fullName)}</span>
                    <div className="ranger-main">
                      <div className="ranger-name">
                        <strong>{ranger.fullName}</strong>
                        {hasManyReserves ? <span className="subtle">{ranger.reserveName}</span> : null}
                      </div>
                      <a className="ranger-phone" href={`tel:${ranger.phone}`}><Icon name="phone" size={14} />{formatPhone(ranger.phone)}</a>
                      <span className={`presence presence-${presenceOf(ranger).tone}`}><i />{presenceOf(ranger).label}</span>
                      {ranger.notes ? <span className="subtle">{ranger.notes}</span> : null}
                      {ranger.assignments.length > 0 ? (
                        <div className="badge-row">
                          {ranger.assignments.map((assignment) => (
                            <button key={assignment.assignmentId} type="button" className={assignment.assignmentStatus === 'PENDING' ? 'assignment-chip is-pending' : 'assignment-chip'} onClick={() => onOpenEvent(assignment.eventId)} title={assignment.description || ''}>
                              <Icon name={EVENT_TYPE_ICONS[assignment.type]} size={13} />{assignment.assignmentStatus === 'PENDING' ? 'Waiting to answer: ' : ''}{formatEventType(assignment.type)}
                            </button>
                          ))}
                        </div>
                      ) : null}
                    </div>
                    <div className="ranger-status">
                      {ranger.status === 'ON_ASSIGNMENT' ? (
                        <Badge tone="in_progress">On a report</Badge>
                      ) : (
                        <select className={`select-compact status-select status-${ranger.status.toLowerCase()}`} aria-label={`Status of ${ranger.fullName}`} value={ranger.status} onChange={(event) => changeStatus(ranger, event.target.value)}>
                          {MANAGER_STATUS_CHOICES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                        </select>
                      )}
                      <span className="subtle">{statusSince(ranger)}{formatChangedBy(ranger.statusChangedBy) ? ` · ${formatChangedBy(ranger.statusChangedBy)}` : ''}</span>
                    </div>
                    <div className="ranger-actions">
                      <button type="button" className="icon-button" onClick={() => startEdit(ranger)} title="Edit" aria-label={`Edit ${ranger.fullName}`}><Icon name="edit" size={16} /></button>
                      <button type="button" className="icon-button" onClick={() => remove(ranger)} title="Remove" aria-label={`Remove ${ranger.fullName}`}><Icon name="trash" size={16} /></button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </Card>

          <Card title={editingId ? 'Edit ranger' : 'Add a ranger'} subtitle={editingId ? null : 'Rangers stay with the reserve they work in.'}>
            <form className="stack" onSubmit={submit}>
              {hasManyReserves ? (
                <label className="field">Reserve<select value={form.reserveId} disabled={Boolean(editingId)} onChange={(event) => setForm((current) => ({ ...current, reserveId: event.target.value }))} required>{reserveSummaries.map((reserve) => <option key={reserve.id} value={reserve.id}>{reserve.displayName}</option>)}</select></label>
              ) : null}
              <label className="field">Full name<input type="text" value={form.fullName} maxLength={100} onChange={(event) => setForm((current) => ({ ...current, fullName: event.target.value }))} placeholder="Dana Peretz" required /></label>
              <label className="field">Phone<input type="tel" value={form.phone} maxLength={30} onChange={(event) => setForm((current) => ({ ...current, phone: event.target.value }))} placeholder="050-1234567" required /></label>
              {!editingId ? <label className="field">Status<select value={form.status} onChange={(event) => setForm((current) => ({ ...current, status: event.target.value }))}>{MANAGER_STATUS_CHOICES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label> : null}
              <label className="field">Notes<textarea value={form.notes} maxLength={500} onChange={(event) => setForm((current) => ({ ...current, notes: event.target.value }))} placeholder="Certifications, vehicle, usual area" /></label>
              <div className="form-actions">
                {editingId ? <button type="button" className="btn btn-secondary" onClick={resetForm}>Cancel</button> : null}
                <button type="submit" className="btn btn-primary" disabled={isSaving}>{editingId ? 'Save changes' : 'Add ranger'}</button>
              </div>
              {!editingId ? <p className="subtle">After adding a ranger, edit them to give app access.</p> : null}
            </form>
            {editingId && rangers.some((ranger) => ranger.id === editingId) ? (
              <AppAccessPanel key={editingId} ranger={rangers.find((ranger) => ranger.id === editingId)} onSaved={onRangerSaved} />
            ) : null}
          </Card>
        </div>
      </div>
    </>
  )
}
