import { useState } from 'react'
import GoogleReserveMap from '../components/GoogleReserveMap'
import { reserveCenter } from '../lib/geo'
import { PriorityBreakdown } from './parts'

export default function ReservesPage({ reserveSummaries, selectedReserveId, onOpenReserve }) {
  const [viewMode, setViewMode] = useState('cards')

  const markers = reserveSummaries.map((reserve) => {
    const [lat, lng] = reserveCenter(reserve)
    return { id: reserve.id, kind: 'pin', lat, lng, color: reserve.id === selectedReserveId ? '#d14b27' : '#1d5f5b', selected: reserve.id === selectedReserveId, title: reserve.displayName, lines: [reserve.region, `${reserve.totalActiveEvents} active events`], onClick: () => onOpenReserve(reserve.id) }
  })

  return (
    <section className="manager-page stack">
      <article className="panel">
        <div className="panel-heading"><div><p className="eyebrow">Active reserves</p><h2>Operational reserve list</h2><p className="muted">Choose a reserve to move into its control center.</p></div><div className="view-toggle"><button type="button" className={viewMode === 'cards' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setViewMode('cards')}>Cards</button><button type="button" className={viewMode === 'map' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setViewMode('map')}>Map</button></div></div>
        {reserveSummaries.length === 0 ? <p className="empty-state">No reserves are assigned to this account yet.</p> : viewMode === 'cards' ? (
          <div className="reserve-dashboard-grid">{reserveSummaries.map((reserve) => <article key={reserve.id} className={reserve.id === selectedReserveId ? 'reserve-dashboard-card reserve-dashboard-card-active' : 'reserve-dashboard-card'}><div className="overview-reserve-header"><div><strong>{reserve.displayName}</strong><span>{reserve.region}</span></div><button type="button" onClick={() => onOpenReserve(reserve.id)}>Open</button></div><div className="event-meta"><span>{reserve.totalActiveEvents} active events</span><span>{reserve.statusCounts.OPEN} open</span>{reserve.statusCounts.IN_PROGRESS ? <span>{reserve.statusCounts.IN_PROGRESS} in progress</span> : null}</div><PriorityBreakdown counts={reserve.priorityCounts} /></article>)}</div>
        ) : (
          <div className="map-wrap map-wrap-tall"><GoogleReserveMap center={reserveCenter(reserveSummaries[0])} zoom={8} markers={markers} className="reserve-map reserve-map-tall" /></div>
        )}
      </article>
    </section>
  )
}
