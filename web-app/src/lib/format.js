export const formatDate = (value) => value ? new Date(value).toLocaleString() : 'Not available'

export function formatRelativeTime(value) {
  if (!value) return 'Just now'
  const minutes = Math.round((Date.now() - new Date(value).getTime()) / 60000)
  if (minutes < 1) return 'Just now'
  if (minutes < 60) return `${minutes}m ago`
  if (minutes < 1440) return `${Math.round(minutes / 60)}h ago`
  return `${Math.round(minutes / 1440)}d ago`
}

export const formatCoordinates = (latitude, longitude) => `${Number(latitude).toFixed(4)}, ${Number(longitude).toFixed(4)}`
