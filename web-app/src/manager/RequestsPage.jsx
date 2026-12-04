import { useMemo, useState } from 'react'
import { formatDate } from '../lib/format'

const emptyRequestForm = { reserveName: '', message: '' }

function RequestCard({ request, dateValue }) {
  return (
    <article className="event-card">
      <div className="event-card-header"><div><strong>{request.reserveName}</strong><span>{formatDate(dateValue)}</span></div><span className={`status-chip status-${request.status.toLowerCase()}`}>{request.status}</span></div>
      <p>{request.message}</p>
    </article>
  )
}

export default function RequestsPage({ requests, suggestions, onCreateRequest }) {
  const [form, setForm] = useState(emptyRequestForm)
  const [filters, setFilters] = useState({ status: 'ALL', search: '' })
  const [isSubmitting, setSubmitting] = useState(false)

  const filtered = useMemo(() => requests.filter((request) => {
    const matchesStatus = filters.status === 'ALL' || request.status === filters.status
    const query = filters.search.trim().toLowerCase()
    const matchesSearch = !query || request.reserveName.toLowerCase().includes(query) || request.message.toLowerCase().includes(query) || request.status.toLowerCase().includes(query)
    return matchesStatus && matchesSearch
  }), [requests, filters])

  const openRequests = filtered.filter((request) => request.status === 'OPEN')
  const resolvedRequests = filtered.filter((request) => request.status !== 'OPEN')

  async function submit(event) {
    event.preventDefault()
    setSubmitting(true)
    const isSent = await onCreateRequest(form)
    setSubmitting(false)
    if (isSent) {
      setForm(emptyRequestForm)
    }
  }

  return (
    <section className="manager-page stack">
      <div className="content-grid content-grid-wide">
        <article className="panel stack">
          <div className="panel-heading"><div><p className="eyebrow">New request</p><h2>Ask the admin for reserve access</h2></div></div>
          <form className="event-form" onSubmit={submit}>
            <label className="event-form-wide">Requested reserve name<input type="text" list="inactive-reserve-suggestions" value={form.reserveName} onChange={(event) => setForm((current) => ({ ...current, reserveName: event.target.value }))} placeholder="Start typing a reserve name" required /></label>
            <datalist id="inactive-reserve-suggestions">
              {suggestions.map((reserve) => <option key={reserve.id} value={reserve.displayName || reserve.name}>{reserve.region || ''}</option>)}
            </datalist>
            <p className="muted request-suggestion-helper event-form-wide">Suggestions show reserves that have no manager yet.</p>
            <label className="event-form-wide">Message to admin<textarea value={form.message} onChange={(event) => setForm((current) => ({ ...current, message: event.target.value }))} placeholder="Explain why this reserve should be assigned to you." required /></label>
            <button type="submit" className="create-button" disabled={isSubmitting}>{isSubmitting ? 'Sending...' : 'Send reserve request'}</button>
          </form>
        </article>
        <article className="panel stack">
          <div className="panel-heading"><div><p className="eyebrow">Filters</p><h2>Request history</h2></div></div>
          <form className="event-form request-filter-form" onSubmit={(event) => event.preventDefault()}>
            <label className="event-form-wide">Search<input type="search" value={filters.search} onChange={(event) => setFilters((current) => ({ ...current, search: event.target.value }))} placeholder="Reserve name, message, or status" /></label>
            <label>Status<select value={filters.status} onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))}><option value="ALL">All statuses</option><option value="OPEN">Open</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select></label>
          </form>
        </article>
      </div>
      <div className="content-grid content-grid-wide">
        <article className="panel stack"><div className="panel-heading"><div><p className="eyebrow">Open requests</p><h2>Awaiting admin action</h2></div></div><div className="event-list">{openRequests.length === 0 ? <p className="empty-state">No open requests match the current filters.</p> : openRequests.map((request) => <RequestCard key={request.id} request={request} dateValue={request.createdAt} />)}</div></article>
        <article className="panel stack"><div className="panel-heading"><div><p className="eyebrow">History</p><h2>Resolved requests</h2></div></div><div className="event-list">{resolvedRequests.length === 0 ? <p className="empty-state">No resolved requests match the current filters.</p> : resolvedRequests.map((request) => <RequestCard key={request.id} request={request} dateValue={request.resolvedAt || request.createdAt} />)}</div></article>
      </div>
    </section>
  )
}
