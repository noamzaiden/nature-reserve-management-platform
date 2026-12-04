import { formatRelativeTime } from './format'

export const RANGER_STATUSES = [
  ['AVAILABLE', 'Available'],
  ['BUSY', 'Busy'],
  ['ON_ASSIGNMENT', 'On a report'],
  ['OFF_DUTY', 'Off duty']
]

// "on a report" comes from accepting an assignment, so managers only choose these
export const MANAGER_STATUS_CHOICES = RANGER_STATUSES.filter(([value]) => value !== 'ON_ASSIGNMENT')

const STATUS_LABELS = Object.fromEntries(RANGER_STATUSES)

// badge tones defined in styles.css
const STATUS_TONES = {
  AVAILABLE: 'success',
  BUSY: 'open',
  ON_ASSIGNMENT: 'in_progress',
  OFF_DUTY: 'neutral'
}

const CHANGED_BY_LABELS = {
  RANGER: 'set in the app',
  MANAGER: 'set by a manager',
  SYSTEM: 'automatic'
}

// available rangers first when choosing who to send
const AVAILABILITY_RANK = { AVAILABLE: 0, BUSY: 1, ON_ASSIGNMENT: 2, OFF_DUTY: 3 }

const IN_APP_NOW_MS = 2 * 60 * 1000
const NO_CONTACT_WARNING_MS = 30 * 60 * 1000

export const formatRangerStatus = (status) => STATUS_LABELS[status] || status
export const rangerStatusTone = (status) => STATUS_TONES[status] || 'neutral'
export const formatChangedBy = (source) => CHANGED_BY_LABELS[source] || ''

export function sortByAvailability(rangers) {
  return [...rangers].sort((left, right) => (AVAILABILITY_RANK[left.status] - AVAILABILITY_RANK[right.status])
    || left.fullName.localeCompare(right.fullName))
}

// "0501234567" reads better as "050-123-4567"
export function formatPhone(phone) {
  if (/^0\d{9}$/.test(phone)) {
    return `${phone.slice(0, 3)}-${phone.slice(3, 6)}-${phone.slice(6)}`
  }
  return phone
}

export const statusSince = (ranger) => formatRelativeTime(ranger.statusUpdatedAt).toLowerCase()

// whether the ranger's app is in touch; a ranger on shift who went quiet is a safety concern
export function presenceOf(ranger) {
  const account = ranger.account
  if (!account) {
    return { label: 'No app access', tone: 'neutral' }
  }
  if (!account.enabled) {
    return { label: 'App access paused', tone: 'neutral' }
  }
  if (!account.lastSeenAt) {
    return { label: 'Has not signed in yet', tone: 'neutral' }
  }
  const quietFor = Date.now() - new Date(account.lastSeenAt).getTime()
  if (quietFor < IN_APP_NOW_MS) {
    return { label: 'In the app now', tone: 'success' }
  }
  const seen = formatRelativeTime(account.lastSeenAt).toLowerCase()
  if (ranger.status !== 'OFF_DUTY' && quietFor > NO_CONTACT_WARNING_MS) {
    return { label: `On shift, no contact since ${seen}`, tone: 'rejected' }
  }
  return { label: `Last in the app ${seen}`, tone: 'neutral' }
}

// why a ranger cannot be sent right now, or null when they can
export function unavailableReason(ranger) {
  if (ranger.status === 'AVAILABLE' && !ranger.assignments.some((item) => item.assignmentStatus === 'PENDING')) {
    return null
  }
  if (ranger.assignments.some((item) => item.assignmentStatus === 'PENDING')) {
    return 'waiting to answer another offer'
  }
  return formatRangerStatus(ranger.status).toLowerCase()
}
