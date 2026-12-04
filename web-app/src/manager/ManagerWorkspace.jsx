import { useEffect, useMemo, useState } from 'react'
import { errorMessage } from '../api/client'
import { managerApi } from '../api/endpoints'
import { useToast } from '../components/Toasts'
import ControlCenter from './ControlCenter'
import OverviewPage from './OverviewPage'
import { NotificationPanel } from './parts'
import RequestsPage from './RequestsPage'
import ReservesPage from './ReservesPage'
import { buildNotifications, buildReserveSummaries } from './summaries'
import { useManagerData } from './useManagerData'

const seenAlertsKey = (email) => `manager-seen-alerts-${email}`

function ManagerNav({ page, onNavigate, selectedReserve }) {
  const items = [
    ['overview', 'Overview'],
    ['reserves', 'Active reserves'],
    ['control', selectedReserve ? selectedReserve.displayName : 'Control center'],
    ['requests', 'Requests']
  ]

  return (
    <nav className="manager-nav">
      {items.map(([id, label]) => (
        <button key={id} type="button" className={page === id ? 'manager-nav-button manager-nav-button-active' : 'manager-nav-button'} onClick={() => onNavigate(id)} disabled={id === 'control' && !selectedReserve}>
          <span>{label}</span>
        </button>
      ))}
    </nav>
  )
}

export default function ManagerWorkspace({ profile, onSignOut }) {
  const toast = useToast()
  const { reserves, events, requests, suggestions, isLoading, loadError, reload, replaceEvent, addEvent, addRequest } = useManagerData()
  const [page, setPage] = useState('overview')
  const [selectedReserveId, setSelectedReserveId] = useState(null)
  const [isNotificationsOpen, setNotificationsOpen] = useState(false)
  const [seenIds, setSeenIds] = useState(() => JSON.parse(localStorage.getItem(seenAlertsKey(profile.email)) || '[]'))

  const reserveSummaries = useMemo(() => buildReserveSummaries(reserves, events), [reserves, events])
  const notifications = useMemo(() => buildNotifications(events, requests), [events, requests])
  const selectedReserve = reserveSummaries.find((reserve) => reserve.id === selectedReserveId) || reserveSummaries[0] || null
  const unreadCount = notifications.filter((item) => !seenIds.includes(item.id)).length

  useEffect(() => {
    localStorage.setItem(seenAlertsKey(profile.email), JSON.stringify(seenIds))
  }, [profile.email, seenIds])

  function openReserve(reserveId) {
    setSelectedReserveId(reserveId)
    setPage('control')
    setNotificationsOpen(false)
  }

  function openNotification(item) {
    setSeenIds((current) => current.includes(item.id) ? current : [...current, item.id])
    if (item.reserveId) {
      openReserve(item.reserveId)
    } else {
      setPage('requests')
      setNotificationsOpen(false)
    }
  }

  async function refresh() {
    try {
      await reload()
      toast.success('Workspace refreshed.')
    } catch (error) {
      toast.error(errorMessage(error, 'Could not refresh the workspace.'))
    }
  }

  async function createRequest(form) {
    try {
      addRequest(await managerApi.createRequest(form))
      toast.success('Reserve request sent to the admin.')
      return true
    } catch (error) {
      toast.error(errorMessage(error, 'Could not send the reserve request.'))
      return false
    }
  }

  return (
    <main className="shell">
      <header className="topbar topbar-manager">
        <div><p className="eyebrow">Manager Console</p><h1>Reserve operations center</h1><p className="muted">Signed in as <strong>{profile.name}</strong> ({profile.email})</p></div>
        <div className="topbar-center-action">
          <button className="refresh-button" type="button" onClick={refresh}>Refresh</button>
        </div>
        <div className="topbar-actions">
          <div className="summary-pill"><span>{reserveSummaries.length}</span><small>Managed reserves</small></div>
          <div className="summary-pill"><span>{events.filter((event) => event.status !== 'CLOSED').length}</span><small>Active events</small></div>
          <button type="button" className="notification-bell" onClick={() => setNotificationsOpen((current) => !current)}><span>Alerts</span>{unreadCount ? <strong>{unreadCount}</strong> : null}</button>
          <button className="danger-button" type="button" onClick={onSignOut}>Sign out</button>
        </div>
        {isNotificationsOpen ? <NotificationPanel notifications={notifications} unreadCount={unreadCount} seenIds={seenIds} onOpenItem={openNotification} onMarkAllRead={() => setSeenIds(notifications.map((item) => item.id))} onClose={() => setNotificationsOpen(false)} /> : null}
      </header>

      <ManagerNav page={page} onNavigate={setPage} selectedReserve={selectedReserve} />
      {loadError ? <p className="error-banner">{loadError}</p> : null}
      {isLoading ? <p className="status-note">Loading your manager workspace...</p> : null}

      {page === 'overview' ? <OverviewPage profile={profile} reserveSummaries={reserveSummaries} events={events} requests={requests} notifications={notifications} onOpenReserve={openReserve} onOpenNotification={openNotification} onOpenRequests={() => setPage('requests')} /> : null}
      {page === 'reserves' ? <ReservesPage reserveSummaries={reserveSummaries} selectedReserveId={selectedReserve?.id} onOpenReserve={openReserve} /> : null}
      {page === 'control' ? (
        <section className="manager-page stack">
          {selectedReserve
            ? <ControlCenter key={selectedReserve.id} reserve={selectedReserve} onEventCreated={addEvent} onEventUpdated={replaceEvent} />
            : <article className="panel"><p className="empty-state">Choose a reserve from the active reserves page to open its control center.</p></article>}
        </section>
      ) : null}
      {page === 'requests' ? <RequestsPage requests={requests} suggestions={suggestions} onCreateRequest={createRequest} /> : null}
    </main>
  )
}
