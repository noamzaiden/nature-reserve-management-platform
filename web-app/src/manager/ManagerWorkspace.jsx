import { useEffect, useMemo, useRef, useState } from 'react'
import { errorMessage } from '../api/client'
import { managerApi } from '../api/endpoints'
import AppShell from '../components/AppShell'
import { useToast } from '../components/Toasts'
import { LiveStatus } from '../components/ui'
import ControlCenter from './ControlCenter'
import EventDrawer from './EventDrawer'
import OverviewPage from './OverviewPage'
import { NotificationsButton } from './parts'
import RangersPage from './RangersPage'
import RequestsPage from './RequestsPage'
import ReservesPage from './ReservesPage'
import { buildNotifications, buildReserveSummaries, highestActivePriority } from './summaries'
import { useManagerData } from './useManagerData'

const seenAlertsKey = (email) => `manager-seen-alerts-${email}`

export default function ManagerWorkspace({ profile, onSignOut }) {
  const toast = useToast()
  const {
    reserves, events, requests, suggestions, rangers, inbox, isLoading, loadError, lastUpdated,
    reload, replaceEvent, addEvent, addRequest, reloadRangers, saveRanger, removeRanger, markNotificationsRead
  } = useManagerData()
  const [page, setPage] = useState('overview')
  const [selectedReserveId, setSelectedReserveId] = useState(null)
  const [openEventId, setOpenEventId] = useState(null)
  const [seenIds, setSeenIds] = useState(() => JSON.parse(localStorage.getItem(seenAlertsKey(profile.email)) || '[]'))

  const reserveSummaries = useMemo(() => buildReserveSummaries(reserves, events), [reserves, events])
  // what rangers did (accepted, declined, finished) comes first, then items derived from events and requests
  const notifications = useMemo(() => {
    const serverItems = inbox.items.map((item) => ({
      id: `n-${item.id}`,
      serverId: item.id,
      read: item.read,
      title: item.title,
      body: item.body || '',
      eventId: item.eventId,
      createdAt: item.createdAt
    }))
    return [...serverItems, ...buildNotifications(events, requests)]
      .sort((left, right) => new Date(right.createdAt) - new Date(left.createdAt))
  }, [inbox, events, requests])
  const announcedIds = useRef(null)
  const selectedReserve = reserveSummaries.find((reserve) => reserve.id === selectedReserveId) || reserveSummaries[0] || null
  const openEvent = events.find((event) => event.id === openEventId) || null
  const openRequestCount = requests.filter((request) => request.status === 'OPEN').length
  const availableRangerCount = rangers.filter((ranger) => ranger.status === 'AVAILABLE').length

  useEffect(() => {
    localStorage.setItem(seenAlertsKey(profile.email), JSON.stringify(seenIds))
  }, [profile.email, seenIds])

  // a ranger's answer pops up as soon as it arrives, not only in the bell;
  // what was already waiting at sign-in stays in the bell
  useEffect(() => {
    if (!lastUpdated) {
      return
    }
    const unread = inbox.items.filter((item) => !item.read)
    if (announcedIds.current !== null) {
      unread.filter((item) => !announcedIds.current.has(item.id)).forEach((item) => toast.info(item.title))
    }
    announcedIds.current = new Set(inbox.items.map((item) => item.id))
  }, [inbox, lastUpdated, toast])

  function openReserve(reserveId) {
    setSelectedReserveId(reserveId)
    setPage('control')
  }

  function openEventDetails(event) {
    setSelectedReserveId(event.reserveId)
    setPage('control')
    setOpenEventId(event.id)
  }

  function openEventById(eventId) {
    const event = events.find((candidate) => candidate.id === eventId)
    if (event) {
      openEventDetails(event)
    }
  }

  function openNotification(item) {
    if (item.serverId) {
      if (!item.read) {
        markNotificationsRead([item.serverId])
      }
    } else {
      setSeenIds((current) => current.includes(item.id) ? current : [...current, item.id])
    }
    if (item.eventId) {
      const event = events.find((candidate) => candidate.id === item.eventId)
      if (event) {
        openEventDetails(event)
        return
      }
    }
    setPage('requests')
  }

  // a status change or an assignment can change a ranger's availability
  function handleEventUpdated(event) {
    replaceEvent(event)
    reloadRangers()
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

  const headerActions = (
    <>
      <LiveStatus lastUpdated={lastUpdated} isOffline={Boolean(loadError)} onRefresh={refresh} />
      <NotificationsButton notifications={notifications} seenIds={seenIds} onOpenItem={openNotification} onMarkAllRead={() => { setSeenIds(notifications.map((item) => item.id)); markNotificationsRead() }} />
    </>
  )

  const navItems = [
    { id: 'overview', label: 'Overview', icon: 'overview' },
    { id: 'reserves', label: 'Reserves', icon: 'reserves', badge: reserveSummaries.length || null },
    { id: 'control', label: 'Control center', icon: 'map', disabled: !selectedReserve },
    { id: 'rangers', label: 'Rangers', icon: 'users', badge: availableRangerCount || null },
    { id: 'requests', label: 'Requests', icon: 'inbox', badge: openRequestCount || null }
  ]
  const reserveNavItems = reserveSummaries.map((reserve) => ({
    id: reserve.id,
    label: reserve.displayName,
    tone: highestActivePriority(reserve),
    badge: reserve.totalActiveEvents || null
  }))

  return (
    <AppShell
      roleLabel="Reserve manager"
      navItems={navItems}
      activeId={page}
      onNavigate={setPage}
      secondaryTitle="Your reserves"
      secondaryItems={reserveNavItems}
      activeSecondaryId={page === 'control' ? selectedReserve?.id : null}
      onSecondaryNavigate={openReserve}
      user={profile}
      onSignOut={onSignOut}
    >
      {page === 'overview' ? <OverviewPage profile={profile} isLoading={isLoading} reserveSummaries={reserveSummaries} events={events} rangers={rangers} headerActions={headerActions} onOpenReserve={openReserve} onOpenEvent={openEventDetails} onOpenRequests={() => setPage('requests')} /> : null}
      {page === 'reserves' ? <ReservesPage reserveSummaries={reserveSummaries} headerActions={headerActions} onOpenReserve={openReserve} onOpenRequests={() => setPage('requests')} /> : null}
      {page === 'control' && selectedReserve ? <ControlCenter key={selectedReserve.id} reserve={selectedReserve} rangers={rangers} headerActions={headerActions} selectedEventId={openEventId} onSelectEvent={(event) => setOpenEventId(event.id)} onEventCreated={(event) => { addEvent(event); setOpenEventId(event.id) }} /> : null}
      {page === 'rangers' ? <RangersPage rangers={rangers} reserveSummaries={reserveSummaries} headerActions={headerActions} onRangerSaved={saveRanger} onRangerRemoved={removeRanger} onOpenEvent={openEventById} onRequestReserve={() => setPage('requests')} /> : null}
      {page === 'requests' ? <RequestsPage requests={requests} suggestions={suggestions} headerActions={headerActions} onCreateRequest={createRequest} /> : null}
      {openEvent ? <EventDrawer key={openEvent.id} event={openEvent} rangers={rangers} onClose={() => setOpenEventId(null)} onEventUpdated={handleEventUpdated} onOpenRangers={() => { setOpenEventId(null); setPage('rangers') }} /> : null}
    </AppShell>
  )
}
