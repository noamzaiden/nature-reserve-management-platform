import { useState } from 'react'
import GoogleReserveMap from './GoogleReserveMap'
import { controlMapMarkers } from './manager/ManagerWorkspace'

const hasCoordinates = (item) => typeof item.latitude === 'number' && typeof item.longitude === 'number'

export default function AdminReserveMap({ reserve, center, bounds, pois, events, filters, onFiltersChange, reserveMarker }) {
  const [mapLocked, setMapLocked] = useState(false)
  const [mapDisplay, setMapDisplay] = useState({ showEvents: true, showPois: true })

  const visiblePois = mapDisplay.showPois ? pois : []
  const visibleEvents = mapDisplay.showEvents ? events : []
  const markers = controlMapMarkers(visiblePois, visibleEvents, null)

  // inactive reserves have no events or POIs, so keep their location visible
  if (!reserve.active) {
    markers.push(reserveMarker)
  }

  const priorityCounts = { HIGH: 0, MEDIUM: 0, LOW: 0 }
  for (const event of events.filter(hasCoordinates)) {
    priorityCounts[event.priority] += 1
  }

  function updateFilter(field, value) {
    onFiltersChange((current) => ({ ...current, [field]: value }))
  }

  return (
    <div className="reserve-map-workspace">
      <aside className="map-filter-sidebar">
        <section className="map-control-card">
          <div className="panel-heading"><div><p className="eyebrow">Map</p><h2>Focus</h2></div></div>
          <button type="button" className={mapLocked ? 'danger-button' : 'info-button'} onClick={() => setMapLocked((current) => !current)}>{mapLocked ? 'Unlock map' : 'Lock map'}</button>
          <p className="muted">{mapLocked ? 'Locked to the current view.' : 'Move and zoom inside the reserve.'}</p>
        </section>
        <section className="map-control-card">
          <div className="panel-heading"><div><p className="eyebrow">Layers</p><h2>Visible</h2></div></div>
          <div className="map-filter-buttons">
            <button type="button" className={mapDisplay.showEvents ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setMapDisplay((current) => ({ ...current, showEvents: !current.showEvents }))}>Events</button>
            <button type="button" className={mapDisplay.showPois ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setMapDisplay((current) => ({ ...current, showPois: !current.showPois }))}>POIs</button>
          </div>
        </section>
        <section className="map-control-card">
          <div className="panel-heading"><div><p className="eyebrow">Filters</p><h2>Events</h2></div></div>
          <form className="event-form control-filter-form" onSubmit={(event) => event.preventDefault()}>
            <label>Status
              <select value={filters.status} onChange={(event) => updateFilter('status', event.target.value)}>
                <option value="ACTIVE">Active only</option>
                <option value="">All statuses</option>
                <option value="OPEN">Open</option>
                <option value="IN_PROGRESS">In progress</option>
                <option value="CLOSED">Closed</option>
              </select>
            </label>
            <label>Priority
              <select value={filters.priority} onChange={(event) => updateFilter('priority', event.target.value)}>
                <option value="">All priorities</option>
                <option value="HIGH">High</option>
                <option value="MEDIUM">Medium</option>
                <option value="LOW">Low</option>
              </select>
            </label>
          </form>
        </section>
        <section className="map-control-card map-filter-summary">
          <div className="summary-pill"><span>{events.length}</span><small>Matching events</small></div>
          <div className="summary-pill"><span>{pois.length}</span><small>Known POIs</small></div>
        </section>
      </aside>
      <article className="panel reserve-map-stage">
        <div className="panel-heading">
          <div><p className="eyebrow">Reserve map</p><h2>{reserve.displayName || reserve.name} area only</h2><p className="muted">Pan and zoom stay constrained to this reserve boundary.</p></div>
          <div className="priority-breakdown">
            {priorityCounts.HIGH ? <span className="priority-chip priority-high">{priorityCounts.HIGH} high</span> : null}
            {priorityCounts.MEDIUM ? <span className="priority-chip priority-medium">{priorityCounts.MEDIUM} medium</span> : null}
            {priorityCounts.LOW ? <span className="priority-chip priority-low">{priorityCounts.LOW} low</span> : null}
          </div>
        </div>
        <div className="map-wrap map-wrap-full">
          <GoogleReserveMap
            key={`admin-detail-map-${reserve.id}`}
            center={center}
            zoom={12}
            fitBounds={bounds}
            restrictToBounds
            locked={mapLocked}
            rectangle={{ bounds, color: reserve.active ? '#d14b27' : '#8e9a92', fillOpacity: reserve.active ? 0 : 0.08 }}
            markers={markers}
            className="reserve-map reserve-map-focus"
          />
        </div>
      </article>
    </div>
  )
}
