import { formatEventType } from '../lib/eventTypes'

const byLatestUpdate = (left, right) => new Date(right.updatedAt || right.createdAt) - new Date(left.updatedAt || left.createdAt)

// per-reserve counts used by the overview, the reserve list, and the control center
export function buildReserveSummaries(reserves, events) {
  return reserves.map((reserve) => {
    const reserveEvents = events.filter((event) => event.reserveId === reserve.id).sort(byLatestUpdate)
    const activeEvents = reserveEvents.filter((event) => event.status !== 'CLOSED')
    const priorityCounts = { HIGH: 0, MEDIUM: 0, LOW: 0 }
    const statusCounts = { OPEN: 0, IN_PROGRESS: 0, CLOSED: 0 }
    activeEvents.forEach((event) => { priorityCounts[event.priority] += 1 })
    reserveEvents.forEach((event) => { statusCounts[event.status] += 1 })

    return {
      ...reserve,
      displayName: reserve.displayName || reserve.name,
      reserveEvents,
      totalActiveEvents: activeEvents.length,
      priorityCounts,
      statusCounts,
      travelerReports: activeEvents.filter((event) => event.origin === 'TRAVELER_REPORT').length,
      publishedEvents: activeEvents.filter((event) => event.publishedToTravelers).length
    }
  })
}

// items that need the manager's attention, newest first
export function buildNotifications(events, requests) {
  const requestItems = requests.map((request) => ({
    id: `request-${request.id}`,
    type: 'Request',
    title: request.status === 'OPEN' ? 'Reserve request awaiting review' : `Reserve request ${request.status.toLowerCase()}`,
    body: `${request.reserveName}: ${request.message}`,
    eventId: null,
    reserveName: request.reserveName,
    priority: request.status === 'REJECTED' ? 'HIGH' : request.status === 'APPROVED' ? 'LOW' : 'MEDIUM',
    createdAt: request.resolvedAt || request.createdAt
  }))
  const eventItems = events
    .filter((event) => event.status !== 'CLOSED' || event.priority === 'HIGH' || event.origin === 'TRAVELER_REPORT')
    .map((event) => ({
      id: `event-${event.id}`,
      type: 'Event',
      title: event.origin === 'TRAVELER_REPORT' ? 'Traveler report needs review' : `${event.priority} priority event`,
      body: `${event.reserveName}: ${event.description || formatEventType(event.type)}`,
      eventId: event.id,
      reserveName: event.reserveName,
      priority: event.priority,
      createdAt: event.updatedAt || event.createdAt
    }))
  return [...requestItems, ...eventItems].sort((left, right) => new Date(right.createdAt) - new Date(left.createdAt))
}

const PRIORITY_RANK = { HIGH: 0, MEDIUM: 1, LOW: 2 }

// open events first by priority, then newest
export function eventsNeedingAttention(events) {
  return events
    .filter((event) => event.status !== 'CLOSED')
    .sort((left, right) => (PRIORITY_RANK[left.priority] - PRIORITY_RANK[right.priority]) || byLatestUpdate(left, right))
}

export function highestActivePriority(reserve) {
  if (reserve.priorityCounts.HIGH) return 'high'
  if (reserve.priorityCounts.MEDIUM) return 'medium'
  return ''
}
