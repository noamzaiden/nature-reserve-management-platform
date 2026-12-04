import { formatRelativeTime } from './format'

export const RANGER_STATUSES = [
  ['AVAILABLE', 'Available'],
  ['BUSY', 'Busy'],
  ['ON_ASSIGNMENT', 'On a report'],
  ['OFF_DUTY', 'Off duty']
]

const STATUS_LABELS = Object.fromEntries(RANGER_STATUSES)

// badge tones defined in styles.css
const STATUS_TONES = {
  AVAILABLE: 'success',
  BUSY: 'open',
  ON_ASSIGNMENT: 'in_progress',
  OFF_DUTY: 'neutral'
}

// available rangers first when choosing who to send
const AVAILABILITY_RANK = { AVAILABLE: 0, BUSY: 1, ON_ASSIGNMENT: 2, OFF_DUTY: 3 }

export const formatRangerStatus = (status) => STATUS_LABELS[status] || status
export const rangerStatusTone = (status) => STATUS_TONES[status] || 'neutral'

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
