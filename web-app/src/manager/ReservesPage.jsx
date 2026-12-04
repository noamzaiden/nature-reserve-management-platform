import { useState } from 'react'
import GoogleReserveMap from '../components/GoogleReserveMap'
import { Card, EmptyState, PageHeader, SegmentedControl } from '../components/ui'
import { reserveCenter } from '../lib/geo'
import { ReserveCard } from './parts'

export default function ReservesPage({ reserveSummaries, headerActions, onOpenReserve, onOpenRequests }) {
  const [viewMode, setViewMode] = useState('cards')

  const markers = reserveSummaries.map((reserve) => {
    const [lat, lng] = reserveCenter(reserve)
    const color = reserve.priorityCounts.HIGH ? '#d92d20' : reserve.priorityCounts.MEDIUM ? '#f79009' : '#1c7a50'
    return { id: reserve.id, kind: 'pin', lat, lng, color, title: reserve.displayName, lines: [reserve.region, `${reserve.totalActiveEvents} active events`], onClick: () => onOpenReserve(reserve.id) }
  })

  return (
    <>
      <PageHeader eyebrow="Reserves" title="Your reserves" subtitle="Every reserve assigned to you, with its current alert level." actions={headerActions} />
      <Card
        title={`${reserveSummaries.length} reserve${reserveSummaries.length === 1 ? '' : 's'}`}
        actions={<SegmentedControl label="View" value={viewMode} onChange={setViewMode} options={[['cards', 'Cards', 'overview'], ['map', 'Map', 'map']]} />}
        bodyClassName={viewMode === 'map' ? 'card-body-flush' : 'card-body'}
      >
        {reserveSummaries.length === 0 ? (
          <EmptyState icon="reserves" title="No reserves yet" action={<button type="button" className="btn btn-primary" onClick={onOpenRequests}>Request a reserve</button>} />
        ) : viewMode === 'cards' ? (
          <div className="reserve-grid">{reserveSummaries.map((reserve) => <ReserveCard key={reserve.id} reserve={reserve} onOpen={onOpenReserve} />)}</div>
        ) : (
          <GoogleReserveMap center={reserveCenter(reserveSummaries[0])} zoom={8} markers={markers} className="map-canvas map-canvas-short" />
        )}
      </Card>
    </>
  )
}
