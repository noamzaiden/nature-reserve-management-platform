import confusedEmoji from '../../emoji-confused.png'
import { formatRelativeTime } from '../lib/format'
import { PriorityBreakdown } from './parts'
import { priorityBadgeClass } from './summaries'

export default function OverviewPage({ profile, reserveSummaries, events, requests, notifications, onOpenReserve, onOpenNotification, onOpenRequests }) {
  const activeEvents = events.filter((event) => event.status !== 'CLOSED')

  if (reserveSummaries.length === 0) {
    return (
      <section className="manager-page stack">
        <article className="panel stack">
          <div className="panel-heading"><div><p className="eyebrow">Reserve focus</p><h2>Your active reserves</h2></div><button type="button" className="info-button" onClick={onOpenRequests}>Open requests page</button></div>
          <div className="overview-empty-state"><img src={confusedEmoji} alt="" className="overview-empty-state-image" /><div className="overview-empty-state-copy"><strong>No reserve is assigned to you yet.</strong><p className="empty-state">Send a request to the admin to get your first reserve assignment.</p></div><button type="button" className="overview-community-button" onClick={onOpenRequests}>Request a reserve</button></div>
        </article>
      </section>
    )
  }

  return (
    <section className="manager-page stack">
      <article className="hero-panel">
        <div><p className="eyebrow">Manager dashboard</p><h2>Welcome back, {profile?.name}</h2><p className="muted">A broad view across every reserve you manage before opening a focused control center.</p></div>
        <div className="hero-stats">
          <div className="hero-stat"><span>{reserveSummaries.length}</span><small>Active reserves</small></div>
          <div className="hero-stat"><span>{activeEvents.filter((event) => event.priority === 'HIGH').length}</span><small>High-priority events</small></div>
          <div className="hero-stat"><span>{activeEvents.filter((event) => event.origin === 'TRAVELER_REPORT').length}</span><small>Traveler reports</small></div>
        </div>
      </article>
      <div className="metric-grid">
        <article className="panel metric-card"><p className="eyebrow">Operations</p><strong>{activeEvents.length}</strong><span>Active events across all reserves</span></article>
        <article className="panel metric-card"><p className="eyebrow">Mobile app</p><strong>{activeEvents.filter((event) => event.publishedToTravelers).length}</strong><span>Events visible to travelers</span></article>
        <article className="panel metric-card"><p className="eyebrow">Requests</p><strong>{requests.filter((request) => request.status === 'OPEN').length}</strong><span>Open reserve requests</span></article>
        <article className="panel metric-card"><p className="eyebrow">Alerts</p><strong>{notifications.length}</strong><span>Recent updates needing attention</span></article>
      </div>
      <div className="content-grid content-grid-wide">
        <article className="panel stack">
          <div className="panel-heading"><div><p className="eyebrow">Reserve focus</p><h2>Your active reserves</h2></div><button type="button" className="info-button" onClick={onOpenRequests}>Open requests page</button></div>
          <div className="overview-reserve-list">{reserveSummaries.map((reserve) => <article key={reserve.id} className="overview-reserve-card"><div className="overview-reserve-header"><div><strong>{reserve.displayName}</strong><span>{reserve.region}</span></div><button type="button" className="info-button" onClick={() => onOpenReserve(reserve.id)}>Open control center</button></div><div className="event-meta"><span>{reserve.totalActiveEvents} active events</span><span>{reserve.travelerReports} traveler reports</span></div><PriorityBreakdown counts={reserve.priorityCounts} /></article>)}</div>
        </article>
        <article className="panel stack">
          <div className="panel-heading"><div><p className="eyebrow">Alert stream</p><h2>Latest updates</h2></div></div>
          <div className="timeline-list">{notifications.length === 0 ? <p className="empty-state">No notifications yet.</p> : notifications.slice(0, 5).map((item) => <button key={item.id} type="button" className="timeline-entry" onClick={() => onOpenNotification(item)}><div className="timeline-entry-header"><strong>{item.title}</strong><span>{formatRelativeTime(item.createdAt)}</span></div><p>{item.body}</p><div className="timeline-entry-meta"><span>{item.reserveName || item.type}</span>{item.priority ? <span className={`priority-chip ${priorityBadgeClass(item.priority)}`}>{item.priority}</span> : null}</div></button>)}</div>
        </article>
      </div>
    </section>
  )
}
