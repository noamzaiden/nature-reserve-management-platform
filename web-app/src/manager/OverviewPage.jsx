import { Card, EmptyState, PageHeader, StatCard } from '../components/ui'
import { EventItem, ReserveCard } from './parts'
import { eventsNeedingAttention } from './summaries'

const ATTENTION_LIMIT = 6

function greeting() {
  const hour = new Date().getHours()
  if (hour < 12) return 'Good morning'
  if (hour < 18) return 'Good afternoon'
  return 'Good evening'
}

export default function OverviewPage({ profile, isLoading, reserveSummaries, events, rangers, headerActions, onOpenReserve, onOpenEvent, onOpenRequests }) {
  const firstName = profile.name.split(' ')[0]
  const activeEvents = events.filter((event) => event.status !== 'CLOSED')
  const unassigned = activeEvents.filter((event) => !['PENDING', 'ACCEPTED'].includes(event.assignment?.status))
  const availableRangers = rangers.filter((ranger) => ranger.status === 'AVAILABLE')
  const attention = eventsNeedingAttention(events).slice(0, ATTENTION_LIMIT)

  if (!isLoading && reserveSummaries.length === 0) {
    return (
      <>
        <PageHeader eyebrow="Manager dashboard" title={`${greeting()}, ${firstName}`} actions={headerActions} />
        <Card>
          <EmptyState icon="reserves" title="No reserve is assigned to you yet" action={<button type="button" className="btn btn-primary" onClick={onOpenRequests}>Request a reserve</button>}>
            Ask the administrator for access to the reserve you manage. Once it is approved, its events and places show up here.
          </EmptyState>
        </Card>
      </>
    )
  }

  return (
    <>
      <PageHeader
        eyebrow="Manager dashboard"
        title={`${greeting()}, ${firstName}`}
        subtitle={`Here is what is happening across your ${reserveSummaries.length} reserve${reserveSummaries.length === 1 ? '' : 's'}.`}
        actions={headerActions}
      />
      <div className="stack">
        <div className="stat-grid">
          <StatCard icon="alert" value={activeEvents.length} label="Active events" />
          <StatCard icon="fire" tone="danger" value={activeEvents.filter((event) => event.priority === 'HIGH').length} label="High priority" />
          <StatCard icon="users" tone="warning" value={unassigned.length} label="Without a ranger" />
          <StatCard icon="check" tone="info" value={`${availableRangers.length}/${rangers.length}`} label="Rangers available" />
        </div>
        <div className="grid-main-side">
          <Card title="Your reserves" subtitle="Open a reserve to work on its map and events.">
            <div className="reserve-grid">
              {reserveSummaries.map((reserve) => <ReserveCard key={reserve.id} reserve={reserve} onOpen={onOpenReserve} />)}
            </div>
          </Card>
          <Card title="Needs attention" subtitle="Open events, most urgent first." bodyClassName="card-body-flush">
            {attention.length === 0
              ? <EmptyState icon="check" title="All clear">There are no open events in your reserves.</EmptyState>
              : <div className="list">{attention.map((event) => <EventItem key={event.id} event={event} showReserve onSelect={onOpenEvent} />)}</div>}
          </Card>
        </div>
      </div>
    </>
  )
}
