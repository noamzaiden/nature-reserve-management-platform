export const EVENT_TYPES = [
  ['FIRE', 'Fire'],
  ['BLOCKAGE', 'Blocked trail'],
  ['FLOOD', 'Flooding'],
  ['ROCKFALL', 'Rockfall'],
  ['MEDICAL', 'Medical'],
  ['WILDLIFE', 'Dangerous animal'],
  ['DAMAGED_FACILITY', 'Damaged facility'],
  ['POLLUTION', 'Pollution'],
  ['VANDALISM', 'Vandalism'],
  ['OTHER', 'Other']
]

export const PRIORITIES = [
  ['HIGH', 'High'],
  ['MEDIUM', 'Medium'],
  ['LOW', 'Low']
]

export const STATUSES = [
  ['OPEN', 'Open'],
  ['IN_PROGRESS', 'In progress'],
  ['CLOSED', 'Closed']
]

const EVENT_TYPE_LABELS = Object.fromEntries(EVENT_TYPES)
const PRIORITY_LABELS = Object.fromEntries(PRIORITIES)
const STATUS_LABELS = Object.fromEntries(STATUSES)

export const formatEventType = (type) => EVENT_TYPE_LABELS[type] || type
export const formatPriority = (priority) => PRIORITY_LABELS[priority] || priority
export const formatStatus = (status) => STATUS_LABELS[status] || status

export const PRIORITY_COLORS = {
  HIGH: { accent: '#b42318', fill: '#f97066', markerRadius: 9 },
  MEDIUM: { accent: '#b54708', fill: '#fdb022', markerRadius: 8 },
  LOW: { accent: '#175cd3', fill: '#84caff', markerRadius: 7 }
}

export const priorityStyle = (priority) => PRIORITY_COLORS[priority] || PRIORITY_COLORS.LOW

// shared event filter used by both the admin and manager maps
export function matchesEventFilters(event, filters) {
  const matchesStatus = filters.status === 'ACTIVE'
    ? event.status !== 'CLOSED'
    : !filters.status || event.status === filters.status
  const matchesPriority = !filters.priority || event.priority === filters.priority
  return matchesStatus && matchesPriority
}
