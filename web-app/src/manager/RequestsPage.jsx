import { useMemo, useState } from 'react'
import { Badge, Card, EmptyState, PageHeader, SearchField, SegmentedControl } from '../components/ui'
import { formatDate } from '../lib/format'

const emptyRequestForm = { reserveName: '', message: '' }
const STATUS_TONES = { OPEN: 'open', APPROVED: 'approved', REJECTED: 'rejected' }
const STATUS_LABELS = { OPEN: 'Waiting for review', APPROVED: 'Approved', REJECTED: 'Rejected' }

export default function RequestsPage({ requests, suggestions, headerActions, onCreateRequest }) {
  const [form, setForm] = useState(emptyRequestForm)
  const [statusFilter, setStatusFilter] = useState('ALL')
  const [search, setSearch] = useState('')
  const [isSubmitting, setSubmitting] = useState(false)

  const filtered = useMemo(() => requests.filter((request) => {
    const query = search.trim().toLowerCase()
    const matchesStatus = statusFilter === 'ALL' || request.status === statusFilter
    const matchesSearch = !query || request.reserveName.toLowerCase().includes(query) || request.message.toLowerCase().includes(query)
    return matchesStatus && matchesSearch
  }), [requests, statusFilter, search])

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
    <>
      <PageHeader eyebrow="Requests" title="Reserve access" subtitle="Ask the administrator to assign a reserve to you and follow the answer here." actions={headerActions} />
      <div className="grid-main-side">
        <Card
          title="Your requests"
          actions={<SegmentedControl label="Status" value={statusFilter} onChange={setStatusFilter} options={[['ALL', 'All'], ['OPEN', 'Open'], ['APPROVED', 'Approved'], ['REJECTED', 'Rejected']]} />}
          bodyClassName="card-body-flush"
        >
          <div className="filter-bar"><SearchField label="Search" value={search} onChange={setSearch} placeholder="Reserve name or message" /></div>
          {filtered.length === 0 ? <EmptyState icon="inbox" title={requests.length === 0 ? 'No requests yet' : 'No matching requests'}>{requests.length === 0 ? 'Use the form to request your first reserve.' : 'Try another filter.'}</EmptyState> : (
            <div className="list">
              {filtered.map((request) => (
                <div key={request.id} className="list-item">
                  <div className="list-item-head"><span className="list-item-title">{request.reserveName}</span><Badge tone={STATUS_TONES[request.status]}>{STATUS_LABELS[request.status]}</Badge></div>
                  <span className="list-item-body">{request.message}</span>
                  <span className="list-item-meta"><span>Sent {formatDate(request.createdAt)}</span>{request.resolvedAt ? <span>Answered {formatDate(request.resolvedAt)}</span> : null}</span>
                </div>
              ))}
            </div>
          )}
        </Card>
        <Card title="Request a reserve" subtitle="Suggestions list reserves that have no manager yet.">
          <form className="stack" onSubmit={submit}>
            <label className="field">Reserve name<input type="text" list="unassigned-reserves" value={form.reserveName} maxLength={255} onChange={(event) => setForm((current) => ({ ...current, reserveName: event.target.value }))} placeholder="Start typing a reserve name" required /></label>
            <datalist id="unassigned-reserves">
              {suggestions.map((reserve) => <option key={reserve.id} value={reserve.displayName || reserve.name}>{reserve.region || ''}</option>)}
            </datalist>
            <label className="field">Message to the administrator<textarea value={form.message} maxLength={2000} onChange={(event) => setForm((current) => ({ ...current, message: event.target.value }))} placeholder="Your role at the reserve and why you need access." required /></label>
            <div className="form-actions"><button type="submit" className="btn btn-primary" disabled={isSubmitting}>{isSubmitting ? 'Sending...' : 'Send request'}</button></div>
          </form>
        </Card>
      </div>
    </>
  )
}
