import { useEffect, useRef, useState } from 'react'
import Icon, { EVENT_TYPE_ICONS } from '../components/Icon'
import { Badge, PriorityBadge, StatusBadge } from '../components/ui'
import { formatEventType } from '../lib/eventTypes'
import { formatRelativeTime } from '../lib/format'

// server notifications carry their own read flag; derived ones are tracked in seenIds
export const isUnread = (item, seenIds) => item.serverId ? !item.read : !seenIds.includes(item.id)

export function NotificationsButton({ notifications, seenIds, onOpenItem, onMarkAllRead }) {
  const [isOpen, setOpen] = useState(false)
  const anchorRef = useRef(null)
  const unreadCount = notifications.filter((item) => isUnread(item, seenIds)).length

  // close when clicking anywhere else
  useEffect(() => {
    if (!isOpen) {
      return undefined
    }
    const handleClick = (event) => {
      if (anchorRef.current && !anchorRef.current.contains(event.target)) {
        setOpen(false)
      }
    }
    document.addEventListener('mousedown', handleClick)
    return () => document.removeEventListener('mousedown', handleClick)
  }, [isOpen])

  function openItem(item) {
    setOpen(false)
    onOpenItem(item)
  }

  return (
    <div className="popover-anchor" ref={anchorRef}>
      <button type="button" className="btn btn-secondary btn-sm" onClick={() => setOpen((current) => !current)} aria-expanded={isOpen}>
        <Icon name="bell" size={15} />Alerts
        {unreadCount ? <span className="bell-count">{unreadCount}</span> : null}
      </button>
      {isOpen ? (
        <div className="popover">
          <div className="card-header">
            <div><h2>Notifications</h2><p>{unreadCount ? `${unreadCount} unread` : 'All caught up'}</p></div>
            <button type="button" className="btn btn-ghost btn-sm" onClick={onMarkAllRead} disabled={!unreadCount}>Mark all read</button>
          </div>
          {notifications.length === 0 ? <p className="empty-state">Nothing needs your attention.</p> : (
            <div className="list">
              {notifications.slice(0, 30).map((item) => (
                <button key={item.id} type="button" className={isUnread(item, seenIds) ? 'list-item is-unread' : 'list-item'} onClick={() => openItem(item)}>
                  <div className="list-item-head"><span className="list-item-title">{item.title}</span><span className="event-item-time">{formatRelativeTime(item.createdAt)}</span></div>
                  <span className="list-item-body">{item.body}</span>
                </button>
              ))}
            </div>
          )}
        </div>
      ) : null}
    </div>
  )
}

export function SeverityBar({ counts }) {
  const total = counts.HIGH + counts.MEDIUM + counts.LOW
  if (total === 0) {
    return <div className="severity-bar" aria-hidden="true" />
  }
  return (
    <div className="severity-bar" title={`${counts.HIGH} high, ${counts.MEDIUM} medium, ${counts.LOW} low`}>
      <span className="severity-high" style={{ width: `${(counts.HIGH / total) * 100}%` }} />
      <span className="severity-medium" style={{ width: `${(counts.MEDIUM / total) * 100}%` }} />
      <span className="severity-low" style={{ width: `${(counts.LOW / total) * 100}%` }} />
    </div>
  )
}

export function ReserveCard({ reserve, onOpen }) {
  const highest = reserve.priorityCounts.HIGH ? 'HIGH' : reserve.priorityCounts.MEDIUM ? 'MEDIUM' : null
  return (
    <button type="button" className="card reserve-card" onClick={() => onOpen(reserve.id)}>
      <div className="reserve-card-head">
        <div><h3>{reserve.displayName}</h3><span className="subtle">{reserve.region}</span></div>
        {highest ? <PriorityBadge priority={highest} /> : <Badge tone="success">Clear</Badge>}
      </div>
      <SeverityBar counts={reserve.priorityCounts} />
      <div className="reserve-card-stats">
        <div><strong>{reserve.totalActiveEvents}</strong><small>Active events</small></div>
        <div><strong>{reserve.travelerReports}</strong><small>Traveler reports</small></div>
        <div><strong>{reserve.publishedEvents}</strong><small>Public alerts</small></div>
      </div>
    </button>
  )
}

export function EventItem({ event, isSelected, onSelect, showReserve = false }) {
  const classes = ['event-item', `priority-${event.priority.toLowerCase()}`]
  if (event.status === 'CLOSED') classes.push('is-closed')
  if (isSelected) classes.push('is-selected')

  return (
    <button type="button" className={classes.join(' ')} onClick={() => onSelect(event)}>
      <div className="event-item-head">
        <span className="event-item-title"><span className="event-type-icon"><Icon name={EVENT_TYPE_ICONS[event.type]} size={16} /></span>{formatEventType(event.type)}</span>
        <span className="event-item-time">{formatRelativeTime(event.updatedAt || event.createdAt)}</span>
      </div>
      {event.description ? <span className="event-item-description">{event.description}</span> : null}
      <span className="badge-row">
        <PriorityBadge priority={event.priority} />
        <StatusBadge status={event.status} />
        {event.origin === 'TRAVELER_REPORT' ? <Badge tone="traveler">Traveler report</Badge> : null}
        {event.publishedToTravelers ? <Badge tone="success">Public</Badge> : null}
        {event.assignment?.status === 'PENDING' ? <span className="badge badge-open"><Icon name="users" size={12} />Waiting for {event.assignment.rangerName}</span> : null}
        {event.assignment?.status === 'ACCEPTED' ? <span className="badge badge-in_progress"><Icon name="users" size={12} />{event.assignment.rangerName}</span> : null}
        {event.assignment?.status === 'COMPLETED' ? <span className="badge badge-neutral"><Icon name="users" size={12} />Handled by {event.assignment.rangerName}</span> : null}
        {showReserve ? <span className="subtle">{event.reserveName}</span> : null}
      </span>
    </button>
  )
}
