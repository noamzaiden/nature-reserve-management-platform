import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { errorMessage } from '../api/client'
import { adminApi } from '../api/endpoints'
import GoogleReserveMap from '../components/GoogleReserveMap'
import { useToast } from '../components/Toasts'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { formatEventType, matchesEventFilters } from '../lib/eventTypes'
import { formatDate } from '../lib/format'
import { reserveBounds, reserveCenter } from '../lib/geo'
import { reservePin } from '../lib/mapMarkers'
import AdminReserveMap from './AdminReserveMap'

const emptyCatalogFilters = { search: '', managerUserId: '', region: '', hasOpenEvents: '', active: '' }
const emptyRequestFilters = { search: '', status: '', requestedByUserId: '' }
const defaultMapFilters = { status: 'ACTIVE', priority: '' }

const normalizeReserveName = (value) => (value || '')
  .toLowerCase()
  .replace(/\bnature reserve\b/g, ' ')
  .replace(/\breserve\b/g, ' ')
  .replace(/[^a-z0-9 ]/g, ' ')
  .replace(/\s+/g, ' ')
  .trim()

const priorityBadge = (priority) => priority === 'HIGH' ? 'priority-high' : priority === 'MEDIUM' ? 'priority-medium' : 'priority-low'

function catalogParams(filters) {
  const params = {}
  if (filters.search.trim()) params.search = filters.search.trim()
  if (filters.managerUserId) params.managerUserId = Number(filters.managerUserId)
  if (filters.region) params.region = filters.region
  if (filters.hasOpenEvents) params.hasOpenEvents = filters.hasOpenEvents === 'true'
  if (filters.active) params.active = filters.active === 'true'
  return params
}

export default function AdminConsole({ profile, onSignOut }) {
  const toast = useToast()
  const [page, setPage] = useState('catalog')
  const [catalogView, setCatalogView] = useState('table')
  const [detailView, setDetailView] = useState('map')
  const [catalogFilters, setCatalogFilters] = useState(emptyCatalogFilters)
  const [requestFilters, setRequestFilters] = useState(emptyRequestFilters)
  const [mapFilters, setMapFilters] = useState(defaultMapFilters)
  const [managers, setManagers] = useState([])
  const [allReserves, setAllReserves] = useState([])
  const [reserves, setReserves] = useState([])
  const [requests, setRequests] = useState([])
  const [requestAssignments, setRequestAssignments] = useState({})
  const [selectedReserveId, setSelectedReserveId] = useState(null)
  const [reserveDetail, setReserveDetail] = useState(null)
  const [reservePois, setReservePois] = useState([])
  const [isLoading, setLoading] = useState(true)
  const selectedReserveRef = useRef(null)

  // typing in the search box waits for a pause before asking the server
  const debouncedSearch = useDebouncedValue(catalogFilters.search)
  const effectiveFilters = useMemo(() => ({ ...catalogFilters, search: debouncedSearch }), [catalogFilters, debouncedSearch])

  const regionOptions = useMemo(() => [...new Set(allReserves.map((reserve) => reserve.region).filter(Boolean))].sort(), [allReserves])
  const requesterOptions = useMemo(() => {
    const byId = new Map()
    requests.forEach((request) => {
      if (!byId.has(request.requestedByUserId)) {
        byId.set(request.requestedByUserId, { id: request.requestedByUserId, name: request.requestedByName, email: request.requestedByEmail })
      }
    })
    return Array.from(byId.values()).sort((left, right) => left.name.localeCompare(right.name))
  }, [requests])

  const filteredRequests = useMemo(() => requests.filter((request) => {
    const search = requestFilters.search.trim().toLowerCase()
    const matchesSearch = !search
      || request.reserveName.toLowerCase().includes(search)
      || request.requestedByName.toLowerCase().includes(search)
      || request.requestedByEmail.toLowerCase().includes(search)
      || request.message.toLowerCase().includes(search)
    const matchesStatus = !requestFilters.status || request.status === requestFilters.status
    const matchesUser = !requestFilters.requestedByUserId || String(request.requestedByUserId) === requestFilters.requestedByUserId
    return matchesSearch && matchesStatus && matchesUser
  }), [requestFilters, requests])

  const filteredDetailEvents = useMemo(
    () => (reserveDetail?.events || []).filter((event) => matchesEventFilters(event, mapFilters)),
    [reserveDetail, mapFilters]
  )

  const loadCatalog = useCallback(async (filters) => {
    const filtered = await adminApi.reserves(catalogParams(filters))
    setReserves(filtered)
  }, [])

  const loadEverything = useCallback(async () => {
    const [managerList, requestList, fullCatalog] = await Promise.all([
      adminApi.managers(),
      adminApi.requests(),
      adminApi.reserves({})
    ])
    setManagers(managerList)
    setRequests(requestList)
    setAllReserves(fullCatalog)
  }, [])

  useEffect(() => {
    loadEverything()
      .catch((error) => toast.error(errorMessage(error, 'Could not load the admin console.')))
      .finally(() => setLoading(false))
  }, [loadEverything, toast])

  useEffect(() => {
    loadCatalog(effectiveFilters).catch((error) => toast.error(errorMessage(error, 'Could not load the reserve catalog.')))
  }, [effectiveFilters, loadCatalog, toast])

  useEffect(() => {
    if (!selectedReserveId) {
      return
    }
    adminApi.reserveDetail(selectedReserveId)
      .then((detail) => {
        // ignore a slow response for a reserve that is no longer open
        if (selectedReserveRef.current === selectedReserveId) {
          setReserveDetail(detail)
        }
      })
      .catch((error) => toast.error(errorMessage(error, 'Could not load reserve details.')))
  }, [selectedReserveId, toast])

  useEffect(() => {
    if (!reserveDetail?.active) {
      setReservePois([])
      return undefined
    }
    let isCurrent = true
    adminApi.reservePois(reserveDetail.id)
      .then((pois) => isCurrent && setReservePois(pois))
      .catch(() => isCurrent && setReservePois([]))
    return () => {
      isCurrent = false
    }
  }, [reserveDetail?.id, reserveDetail?.active])

  // suggest a reserve for each open request whose name matches the catalog
  useEffect(() => {
    if (allReserves.length === 0 || requests.length === 0) {
      return
    }
    setRequestAssignments((current) => {
      const next = { ...current }
      let changed = false
      requests.forEach((request) => {
        if (request.status !== 'OPEN' || next[request.id]) {
          return
        }
        const matchedReserve = allReserves.find((reserve) => normalizeReserveName(reserve.displayName || reserve.name) === normalizeReserveName(request.reserveName))
        if (matchedReserve) {
          next[request.id] = String(matchedReserve.id)
          changed = true
        }
      })
      return changed ? next : current
    })
  }, [requests, allReserves])

  async function refresh() {
    try {
      await Promise.all([loadEverything(), loadCatalog(effectiveFilters)])
      toast.success('Console refreshed.')
    } catch (error) {
      toast.error(errorMessage(error, 'Could not refresh the console.'))
    }
  }

  function replaceReserveSummary(summary) {
    const replace = (list) => list.map((reserve) => reserve.id === summary.id ? summary : reserve)
    setAllReserves(replace)
    setReserves(replace)
  }

  async function rejectRequest(request) {
    try {
      const updated = await adminApi.updateRequestStatus(request.id, 'REJECTED')
      setRequests((current) => current.map((item) => item.id === updated.id ? updated : item))
      toast.success(`Rejected the request for ${request.reserveName}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not update the request.'))
    }
  }

  async function approveRequest(request) {
    const reserveId = requestAssignments[request.id]
    if (!reserveId) {
      toast.error('Choose a reserve before approving this request.')
      return
    }
    try {
      const summary = await adminApi.assignReserve(Number(reserveId), { managerUserId: request.requestedByUserId, reserveRequestId: request.id })
      replaceReserveSummary(summary)
      setRequests(await adminApi.requests())
      toast.success(`Assigned ${summary.displayName} to ${request.requestedByName}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not approve the request.'))
    }
  }

  function openReserve(reserveId) {
    selectedReserveRef.current = reserveId
    setMapFilters(defaultMapFilters)
    setReserveDetail(null)
    setSelectedReserveId(reserveId)
    setPage('reserve-details')
  }

  function closeReserve() {
    selectedReserveRef.current = null
    setSelectedReserveId(null)
    setReserveDetail(null)
    setPage('catalog')
  }

  const openRequestCount = requests.filter((request) => request.status === 'OPEN').length

  return (
    <main className="shell">
      <header className="topbar">
        <div><p className="eyebrow">Administrator Console</p><h1>Reserve Catalog</h1><p className="muted">Signed in as <strong>{profile.name}</strong> ({profile.email})</p></div>
        <div className="topbar-center-action">
          <button className="refresh-button" type="button" onClick={refresh}>Refresh</button>
        </div>
        <div className="topbar-actions">
          <div className="summary-pill"><span>{allReserves.length}</span><small>Catalog reserves</small></div>
          <div className="summary-pill"><span>{allReserves.filter((reserve) => reserve.active).length}</span><small>Active reserves</small></div>
          <div className="summary-pill"><span>{openRequestCount}</span><small>Open requests</small></div>
          <button className="secondary-button" type="button" onClick={onSignOut}>Sign out</button>
        </div>
      </header>
      {isLoading ? <p className="status-note">Loading the admin console...</p> : null}
      <nav className="manager-nav admin-nav">
        <button type="button" className={page === 'catalog' ? 'manager-nav-button manager-nav-button-active' : 'manager-nav-button'} onClick={closeReserve}>
          <strong>Catalog</strong>
          <small>Reserves and request history</small>
        </button>
        <button type="button" className={page === 'reserve-details' ? 'manager-nav-button manager-nav-button-active' : 'manager-nav-button'} onClick={() => setPage('reserve-details')} disabled={!selectedReserveId}>
          <strong>Reserve details</strong>
          <small>{reserveDetail ? reserveDetail.displayName || reserveDetail.name : 'Open from the catalog'}</small>
        </button>
      </nav>
      {page === 'catalog' ? (
        <section className="content-grid admin-dashboard-layout">
          <article className="panel stack">
            <section>
              <div className="panel-heading">
                <div><p className="eyebrow">Inventory</p><h2>Reserve catalog</h2><p className="muted">Click any reserve to open its details.</p></div>
                <div className="view-toggle">
                  <button type="button" className={catalogView === 'table' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setCatalogView('table')}>Table view</button>
                  <button type="button" className={catalogView === 'map' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setCatalogView('map')}>Map view</button>
                </div>
              </div>
              <form className="event-form admin-reserve-filters" onSubmit={(event) => event.preventDefault()}>
                <label>Search<input type="search" value={catalogFilters.search} onChange={(event) => setCatalogFilters((current) => ({ ...current, search: event.target.value }))} placeholder="Reserve, manager, or email" /></label>
                <label>Manager<select value={catalogFilters.managerUserId} onChange={(event) => setCatalogFilters((current) => ({ ...current, managerUserId: event.target.value }))}><option value="">All managers</option>{managers.map((user) => <option key={user.id} value={user.id}>{user.name}</option>)}</select></label>
                <label>Region<select value={catalogFilters.region} onChange={(event) => setCatalogFilters((current) => ({ ...current, region: event.target.value }))}><option value="">All regions</option>{regionOptions.map((region) => <option key={region} value={region}>{region}</option>)}</select></label>
                <label>Activity<select value={catalogFilters.active} onChange={(event) => setCatalogFilters((current) => ({ ...current, active: event.target.value }))}><option value="">Active and inactive</option><option value="true">Active only</option><option value="false">Inactive only</option></select></label>
                <label>Open events<select value={catalogFilters.hasOpenEvents} onChange={(event) => setCatalogFilters((current) => ({ ...current, hasOpenEvents: event.target.value }))}><option value="">All reserves</option><option value="true">Only reserves with open events</option><option value="false">Only reserves with no open events</option></select></label>
              </form>
              {catalogView === 'table' ? (
                <div className="table-shell">
                  <table className="reserve-table">
                    <thead><tr><th>Name</th><th>Region</th><th>Status</th><th>Manager</th><th>Open events</th></tr></thead>
                    <tbody>{reserves.map((reserve) => <tr key={reserve.id} className={reserve.id === selectedReserveId ? 'reserve-row reserve-row-active' : 'reserve-row'} onClick={() => openReserve(reserve.id)}><td>{reserve.displayName || reserve.name}</td><td>{reserve.region}</td><td><span className={reserve.active ? 'status-chip status-active' : 'status-chip status-inactive'}>{reserve.active ? 'Active' : 'Inactive'}</span></td><td>{reserve.managerName || 'Unassigned'}</td><td>{reserve.openEvents}</td></tr>)}</tbody>
                  </table>
                </div>
              ) : (
                <div className="map-wrap map-wrap-full">
                  <div className="map-legend"><span><i className="legend-dot legend-dot-active" /> Active reserve</span><span><i className="legend-dot legend-dot-inactive" /> Inactive reserve</span></div>
                  <GoogleReserveMap center={[31.5, 35.0]} zoom={8} markers={reserves.map((reserve) => reservePin(reserve, reserve.id === selectedReserveId, [reserve.active ? `Assigned to ${reserve.managerName}` : 'Inactive and unassigned'], () => openReserve(reserve.id)))} className="reserve-map reserve-map-focus" />
                </div>
              )}
            </section>
          </article>
          <article className="panel stack">
            <section>
              <div className="panel-heading"><div><p className="eyebrow">Request history</p><h2>Manager assignment requests</h2><p className="muted">Approve a request by assigning the requester to a reserve, or reject it.</p></div></div>
              <form className="event-form request-filter-form" onSubmit={(event) => event.preventDefault()}>
                <label className="event-form-wide">Search<input type="search" value={requestFilters.search} onChange={(event) => setRequestFilters((current) => ({ ...current, search: event.target.value }))} placeholder="Reserve name, requester, email, or message" /></label>
                <label>Status<select value={requestFilters.status} onChange={(event) => setRequestFilters((current) => ({ ...current, status: event.target.value }))}><option value="">All statuses</option><option value="OPEN">Open</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select></label>
                <label>Requester<select value={requestFilters.requestedByUserId} onChange={(event) => setRequestFilters((current) => ({ ...current, requestedByUserId: event.target.value }))}><option value="">All managers</option>{requesterOptions.map((user) => <option key={user.id} value={user.id}>{user.name} ({user.email})</option>)}</select></label>
              </form>
              <div className="event-list">{filteredRequests.length === 0 ? <p className="empty-state">No requests match the current filters.</p> : filteredRequests.map((request) => {
                const selectedId = requestAssignments[request.id] || ''
                return (
                  <article key={request.id} className="event-card admin-request-card">
                    <div className="event-card-header">
                      <div><strong>{request.reserveName}</strong><span>{request.requestedByName} ({request.requestedByEmail})</span></div>
                      <span className={`status-chip status-${request.status.toLowerCase()}`}>{request.status}</span>
                    </div>
                    <p>{request.message}</p>
                    <div className="event-meta">
                      <span>Requested at: {formatDate(request.createdAt)}</span>
                      {request.resolvedAt ? <span>Resolved at: {formatDate(request.resolvedAt)}</span> : null}
                    </div>
                    {request.status === 'OPEN' ? (
                      <div className="admin-request-actions">
                        <label>
                          Assign reserve
                          <select value={selectedId} onChange={(event) => setRequestAssignments((current) => ({ ...current, [request.id]: event.target.value }))}>
                            <option value="">Choose a reserve</option>
                            {allReserves.map((reserve) => <option key={reserve.id} value={reserve.id}>{reserve.displayName || reserve.name} ({reserve.active ? reserve.managerName || 'Active' : 'Inactive'})</option>)}
                          </select>
                        </label>
                        <div className="event-actions">
                          <button type="button" className="save-button" onClick={() => approveRequest(request)}>Approve and assign</button>
                          <button type="button" className="secondary-button" onClick={() => openReserve(Number(selectedId))} disabled={!selectedId}>Open reserve</button>
                          <button type="button" className="danger-button" onClick={() => rejectRequest(request)}>Reject</button>
                        </div>
                      </div>
                    ) : null}
                  </article>
                )
              })}</div>
            </section>
          </article>
        </section>
      ) : (
        <section className="content-grid admin-detail-layout">
          <article className="panel stack">
            <section>
              <div className="panel-heading">
                <div><p className="eyebrow">Reserve details</p><h2>{reserveDetail ? reserveDetail.displayName || reserveDetail.name : 'Loading reserve...'}</h2></div>
                <div className="view-toggle">
                  <button type="button" className={detailView === 'map' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setDetailView('map')}>Map view</button>
                  <button type="button" className={detailView === 'text' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setDetailView('text')}>Text view</button>
                </div>
              </div>
              {reserveDetail ? (
                <>
                  <div className="event-meta">
                    <span>Status: {reserveDetail.active ? 'Active' : 'Inactive'}</span>
                    <span>Manager: {reserveDetail.managerName || 'Unassigned'}</span>
                    <span>Region: {reserveDetail.region}</span>
                    <span>Created at: {formatDate(reserveDetail.createdAt)}</span>
                  </div>
                  {detailView === 'map' ? (
                    <AdminReserveMap reserve={reserveDetail} center={reserveCenter(reserveDetail)} bounds={reserveBounds(reserveDetail)} pois={reservePois} events={filteredDetailEvents} filters={mapFilters} onFiltersChange={setMapFilters} reserveMarker={reservePin(reserveDetail, true, [reserveDetail.region])} />
                  ) : (
                    <div className="admin-detail-copy">
                      <div className="event-meta">
                        <span>Latitudes: {reserveDetail.area.minLatitude} to {reserveDetail.area.maxLatitude}</span>
                        <span>Longitudes: {reserveDetail.area.minLongitude} to {reserveDetail.area.maxLongitude}</span>
                      </div>
                      <p className="muted">Center point: {reserveDetail.centerLatitude ?? 'N/A'}, {reserveDetail.centerLongitude ?? 'N/A'}</p>
                    </div>
                  )}
                </>
              ) : <p className="status-note">Loading reserve details...</p>}
            </section>
          </article>
          <article className="panel stack">
            <section>
              <div className="panel-heading"><div><p className="eyebrow">Reserve events</p><h2>Event log</h2></div></div>
              {!reserveDetail ? null : !reserveDetail.active ? (
                <p className="empty-state">This reserve is inactive, so it has no events until it is assigned to a manager.</p>
              ) : reserveDetail.events.length === 0 ? (
                <p className="empty-state">This active reserve does not have any events yet.</p>
              ) : filteredDetailEvents.length === 0 ? (
                <p className="empty-state">No events match the current filters.</p>
              ) : (
                <div className="event-list">{filteredDetailEvents.map((event) => <article key={event.id} className="event-card"><div className="event-card-header"><div><strong>{formatEventType(event.type)}</strong><span>{formatDate(event.createdAt)}</span></div><div className="event-chip-group"><span className={`priority-chip ${priorityBadge(event.priority)}`}>{event.priority}</span><span className={`status-chip status-${event.status.toLowerCase()}`}>{event.status}</span></div></div><p>{event.description || 'No description provided.'}</p></article>)}</div>
              )}
            </section>
          </article>
        </section>
      )}
    </main>
  )
}
