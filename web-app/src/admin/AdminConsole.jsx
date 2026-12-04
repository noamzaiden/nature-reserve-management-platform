import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { errorMessage } from '../api/client'
import { adminApi } from '../api/endpoints'
import AppShell from '../components/AppShell'
import GoogleReserveMap from '../components/GoogleReserveMap'
import Icon from '../components/Icon'
import { useToast } from '../components/Toasts'
import { Badge, Card, EmptyState, PageHeader, SearchField, SegmentedControl, StatCard } from '../components/ui'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { matchesEventFilters } from '../lib/eventTypes'
import { formatDate, formatRelativeTime } from '../lib/format'
import { reserveBounds, reserveCenter } from '../lib/geo'
import { reservePin } from '../lib/mapMarkers'
import { EventItem } from '../manager/parts'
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

const REQUEST_TONES = { OPEN: 'open', APPROVED: 'approved', REJECTED: 'rejected' }
const REQUEST_LABELS = { OPEN: 'Waiting', APPROVED: 'Approved', REJECTED: 'Rejected' }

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
  const { managerUserId, region, hasOpenEvents, active } = catalogFilters
  // built from the individual fields, so a keystroke in the search box does not create a new object
  const effectiveFilters = useMemo(
    () => ({ search: debouncedSearch, managerUserId, region, hasOpenEvents, active }),
    [debouncedSearch, managerUserId, region, hasOpenEvents, active]
  )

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
  const activeCount = allReserves.filter((reserve) => reserve.active).length

  const navItems = [
    { id: 'catalog', label: 'Reserve catalog', icon: 'reserves', badge: allReserves.length || null },
    { id: 'requests', label: 'Access requests', icon: 'inbox', badge: openRequestCount || null, badgeTone: 'alert' },
    { id: 'reserve-details', label: reserveDetail ? reserveDetail.displayName || reserveDetail.name : 'Reserve details', icon: 'map', disabled: !selectedReserveId }
  ]

  function navigate(target) {
    if (target === 'catalog') {
      closeReserve()
    } else {
      setPage(target)
    }
  }

  const refreshButton = <button type="button" className="btn btn-secondary btn-sm" onClick={refresh}><Icon name="refresh" size={15} />Refresh</button>

  return (
    <AppShell roleLabel="Administrator" navItems={navItems} activeId={page} onNavigate={navigate} user={profile} onSignOut={onSignOut}>
      {page === 'catalog' ? (
        <>
          <PageHeader eyebrow="Administration" title="Reserve catalog" subtitle="Every reserve in the system, who manages it, and how busy it is." actions={refreshButton} />
          <div className="stack">
            <div className="stat-grid">
              <StatCard icon="reserves" value={allReserves.length} label="Reserves in the catalog" />
              <StatCard icon="check" value={activeCount} label="Active, with a manager" />
              <StatCard icon="users" tone="info" value={managers.length} label="Manager accounts" />
              <StatCard icon="inbox" tone="warning" value={openRequestCount} label="Requests waiting" />
            </div>
            <Card
              title={`${reserves.length} reserve${reserves.length === 1 ? '' : 's'}`}
              subtitle="Select a reserve to see its map and events."
              actions={<SegmentedControl label="View" value={catalogView} onChange={setCatalogView} options={[['table', 'Table', 'overview'], ['map', 'Map', 'map']]} />}
              bodyClassName="card-body-flush"
            >
              <div className="filter-bar">
                <SearchField label="Search" value={catalogFilters.search} onChange={(value) => setCatalogFilters((current) => ({ ...current, search: value }))} placeholder="Reserve, manager, or email" />
                <label className="field">Manager<select value={catalogFilters.managerUserId} onChange={(event) => setCatalogFilters((current) => ({ ...current, managerUserId: event.target.value }))}><option value="">All managers</option>{managers.map((user) => <option key={user.id} value={user.id}>{user.name}</option>)}</select></label>
                <label className="field">Region<select value={catalogFilters.region} onChange={(event) => setCatalogFilters((current) => ({ ...current, region: event.target.value }))}><option value="">All regions</option>{regionOptions.map((region) => <option key={region} value={region}>{region}</option>)}</select></label>
                <label className="field">Status<select value={catalogFilters.active} onChange={(event) => setCatalogFilters((current) => ({ ...current, active: event.target.value }))}><option value="">Active and inactive</option><option value="true">Active</option><option value="false">Inactive</option></select></label>
                <label className="field">Open events<select value={catalogFilters.hasOpenEvents} onChange={(event) => setCatalogFilters((current) => ({ ...current, hasOpenEvents: event.target.value }))}><option value="">Any</option><option value="true">Has open events</option><option value="false">No open events</option></select></label>
              </div>
              {isLoading ? <p className="empty-state">Loading the catalog...</p> : reserves.length === 0 ? <EmptyState icon="search" title="No reserves match">Try clearing a filter.</EmptyState> : catalogView === 'table' ? (
                <div className="table-wrap">
                  <table className="table">
                    <thead><tr><th>Reserve</th><th>Region</th><th>Status</th><th>Manager</th><th>Open events</th><th>All events</th></tr></thead>
                    <tbody>
                      {reserves.map((reserve) => (
                        <tr key={reserve.id} className={reserve.id === selectedReserveId ? 'is-selected' : ''} onClick={() => openReserve(reserve.id)}>
                          <td className="cell-title">{reserve.displayName || reserve.name}</td>
                          <td>{reserve.region}</td>
                          <td><Badge tone={reserve.active ? 'active' : 'inactive'}>{reserve.active ? 'Active' : 'Inactive'}</Badge></td>
                          <td>{reserve.managerName || <span className="muted">Unassigned</span>}</td>
                          <td className="cell-number">{reserve.openEvents ? <Badge tone="open">{reserve.openEvents}</Badge> : <span className="muted">0</span>}</td>
                          <td className="cell-number">{reserve.totalEvents}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <GoogleReserveMap center={[31.5, 35.0]} zoom={8} markers={reserves.map((reserve) => reservePin(reserve, reserve.id === selectedReserveId, [reserve.active ? `Managed by ${reserve.managerName}` : 'Inactive, no manager'], () => openReserve(reserve.id)))} className="map-canvas map-canvas-short" />
              )}
            </Card>
          </div>
        </>
      ) : null}

      {page === 'requests' ? (
        <>
          <PageHeader eyebrow="Administration" title="Access requests" subtitle="Managers ask for reserves here. Approving a request assigns the reserve to them." actions={refreshButton} />
          <Card title={`${filteredRequests.length} request${filteredRequests.length === 1 ? '' : 's'}`} bodyClassName="card-body-flush">
            <div className="filter-bar">
              <SearchField label="Search" value={requestFilters.search} onChange={(value) => setRequestFilters((current) => ({ ...current, search: value }))} placeholder="Reserve, manager, email, or message" />
              <label className="field">Status<select value={requestFilters.status} onChange={(event) => setRequestFilters((current) => ({ ...current, status: event.target.value }))}><option value="">All statuses</option><option value="OPEN">Waiting</option><option value="APPROVED">Approved</option><option value="REJECTED">Rejected</option></select></label>
              <label className="field">Requested by<select value={requestFilters.requestedByUserId} onChange={(event) => setRequestFilters((current) => ({ ...current, requestedByUserId: event.target.value }))}><option value="">All managers</option>{requesterOptions.map((user) => <option key={user.id} value={user.id}>{user.name}</option>)}</select></label>
            </div>
            {filteredRequests.length === 0 ? <EmptyState icon="inbox" title="No requests">Nothing matches the current filters.</EmptyState> : (
              <div className="list">
                {filteredRequests.map((request) => {
                  const selectedId = requestAssignments[request.id] || ''
                  return (
                    <div key={request.id} className="list-item">
                      <div className="list-item-head">
                        <div><span className="list-item-title">{request.reserveName}</span><div className="subtle">{request.requestedByName} · {request.requestedByEmail}</div></div>
                        <Badge tone={REQUEST_TONES[request.status]}>{REQUEST_LABELS[request.status]}</Badge>
                      </div>
                      <span className="list-item-body">{request.message}</span>
                      <span className="list-item-meta"><span>Sent {formatRelativeTime(request.createdAt).toLowerCase()}</span>{request.resolvedAt ? <span>Answered {formatDate(request.resolvedAt)}</span> : null}</span>
                      {request.status === 'OPEN' ? (
                        <div className="map-toolbar-group">
                          <select className="select-compact" aria-label="Reserve to assign" value={selectedId} onChange={(event) => setRequestAssignments((current) => ({ ...current, [request.id]: event.target.value }))}>
                            <option value="">Choose a reserve</option>
                            {allReserves.map((reserve) => <option key={reserve.id} value={reserve.id}>{reserve.displayName || reserve.name}{reserve.active ? ` (managed by ${reserve.managerName})` : ''}</option>)}
                          </select>
                          <button type="button" className="btn btn-primary btn-sm" onClick={() => approveRequest(request)} disabled={!selectedId}><Icon name="check" size={15} />Approve</button>
                          <button type="button" className="btn btn-danger btn-sm" onClick={() => rejectRequest(request)}>Reject</button>
                          {selectedId ? <button type="button" className="btn btn-ghost btn-sm" onClick={() => openReserve(Number(selectedId))}>View reserve</button> : null}
                        </div>
                      ) : null}
                    </div>
                  )
                })}
              </div>
            )}
          </Card>
        </>
      ) : null}

      {page === 'reserve-details' ? (
        <>
          <PageHeader
            eyebrow={reserveDetail?.region || 'Reserve'}
            title={reserveDetail ? reserveDetail.displayName || reserveDetail.name : 'Loading reserve...'}
            subtitle={reserveDetail ? (reserveDetail.active ? `Managed by ${reserveDetail.managerName} (${reserveDetail.managerEmail})` : 'No manager assigned. Approve a request to activate it.') : null}
            actions={<button type="button" className="btn btn-secondary btn-sm" onClick={closeReserve}>Back to catalog</button>}
          />
          {reserveDetail ? (
            <div className="control-layout">
              <AdminReserveMap reserve={reserveDetail} center={reserveCenter(reserveDetail)} bounds={reserveBounds(reserveDetail)} pois={reservePois} events={filteredDetailEvents} filters={mapFilters} onFiltersChange={setMapFilters} reserveMarker={reservePin(reserveDetail, true, [reserveDetail.region])} />
              <section className="card side-panel">
                <header className="card-header"><div><h2>Events</h2><p>{filteredDetailEvents.length} shown · {reservePois.length} places</p></div><Badge tone={reserveDetail.active ? 'active' : 'inactive'}>{reserveDetail.active ? 'Active' : 'Inactive'}</Badge></header>
                <div className="list-scroll">
                  {!reserveDetail.active ? <EmptyState icon="reserves" title="Inactive reserve">Events appear once a manager is assigned.</EmptyState>
                    : filteredDetailEvents.length === 0 ? <EmptyState icon="check" title="Nothing here">No events match the current filters.</EmptyState>
                      : <div className="list">{filteredDetailEvents.map((event) => <EventItem key={event.id} event={event} onSelect={() => {}} />)}</div>}
                </div>
              </section>
            </div>
          ) : <Card><p className="empty-state">Loading reserve details...</p></Card>}
        </>
      ) : null}
    </AppShell>
  )
}
