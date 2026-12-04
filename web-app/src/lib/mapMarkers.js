import { formatEventType, formatPriority, formatStatus, priorityStyle } from './eventTypes'
import { hasCoordinates, reserveCenter } from './geo'

export function eventAndPoiMarkers(pois, events, draftPoint, onEventClick) {
  const poiMarkers = pois.filter(hasCoordinates).map((poi) => ({
    id: `poi-${poi.id}`,
    kind: 'pin',
    lat: poi.latitude,
    lng: poi.longitude,
    color: '#2f7772',
    label: (poi.typeName || 'P').slice(0, 1).toUpperCase(),
    title: poi.name,
    lines: [poi.typeName, poi.description || 'No description provided.']
  }))

  const eventMarkers = events.filter(hasCoordinates).map((event) => {
    const style = priorityStyle(event.priority)
    return {
      id: `event-${event.id}`,
      kind: 'circle',
      lat: event.latitude,
      lng: event.longitude,
      radius: style.markerRadius,
      color: style.accent,
      fillColor: style.fill,
      title: formatEventType(event.type),
      lines: [`${formatPriority(event.priority)} priority`, formatStatus(event.status), event.description || 'No description provided.'],
      onClick: onEventClick ? () => onEventClick(event) : undefined
    }
  })

  const markers = [...poiMarkers, ...eventMarkers]
  if (draftPoint) {
    markers.push({ id: 'draft', kind: 'circle', lat: draftPoint.latitude, lng: draftPoint.longitude, radius: 7, color: '#1d5f5b', fillColor: '#fff8ef' })
  }
  return markers
}

export function reservePin(reserve, selected, popupLines, onClick) {
  const [lat, lng] = reserveCenter(reserve)
  return {
    id: reserve.id,
    kind: 'pin',
    lat,
    lng,
    color: reserve.active === false ? '#9aa19c' : '#2e9d5b',
    selected,
    title: reserve.displayName || reserve.name,
    lines: popupLines,
    onClick
  }
}
