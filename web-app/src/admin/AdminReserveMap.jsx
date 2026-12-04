import { useState } from 'react'
import GoogleReserveMap from '../components/GoogleReserveMap'
import Icon from '../components/Icon'
import { PRIORITIES } from '../lib/eventTypes'
import { eventAndPoiMarkers } from '../lib/mapMarkers'

export default function AdminReserveMap({ reserve, center, bounds, pois, events, filters, onFiltersChange, reserveMarker }) {
  const [isMapLocked, setMapLocked] = useState(false)
  const [layers, setLayers] = useState({ events: true, pois: true })

  const markers = eventAndPoiMarkers(layers.pois ? pois : [], layers.events ? events : [], null)

  // inactive reserves have no events or places, so their location stays visible
  if (!reserve.active) {
    markers.push(reserveMarker)
  }

  function updateFilter(field, value) {
    onFiltersChange((current) => ({ ...current, [field]: value }))
  }

  return (
    <section className="card map-card">
      <div className="map-toolbar">
        <div className="map-toolbar-group">
          <button type="button" className={layers.events ? 'toggle-chip is-active' : 'toggle-chip'} onClick={() => setLayers((current) => ({ ...current, events: !current.events }))}><Icon name="alert" size={14} />Events</button>
          <button type="button" className={layers.pois ? 'toggle-chip is-active' : 'toggle-chip'} onClick={() => setLayers((current) => ({ ...current, pois: !current.pois }))}><Icon name="pin" size={14} />Places</button>
          <select className="select-compact" aria-label="Status filter" value={filters.status} onChange={(event) => updateFilter('status', event.target.value)}><option value="ACTIVE">Active</option><option value="">All statuses</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In progress</option><option value="CLOSED">Closed</option></select>
          <select className="select-compact" aria-label="Priority filter" value={filters.priority} onChange={(event) => updateFilter('priority', event.target.value)}><option value="">All priorities</option>{PRIORITIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
        </div>
        <button type="button" className="icon-button" onClick={() => setMapLocked((current) => !current)} title={isMapLocked ? 'Unlock map' : 'Lock map'} aria-label={isMapLocked ? 'Unlock map' : 'Lock map'}><Icon name={isMapLocked ? 'lock' : 'unlock'} size={17} /></button>
      </div>
      <div className="map-stage">
        <GoogleReserveMap
          key={`admin-detail-map-${reserve.id}`}
          center={center}
          zoom={12}
          fitBounds={bounds}
          restrictToBounds
          locked={isMapLocked}
          rectangle={{ bounds, color: reserve.active ? '#15603f' : '#9ba5a0', fillOpacity: reserve.active ? 0 : 0.06 }}
          markers={markers}
          className="map-canvas"
        />
      </div>
    </section>
  )
}
