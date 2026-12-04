import { priorityBadgeClass } from './summaries'
import { formatRelativeTime } from '../lib/format'

export function PriorityBreakdown({ counts }) {
  return (
    <div className="priority-breakdown">
      {['HIGH', 'MEDIUM', 'LOW'].map((priority) => counts[priority] ? <span key={priority} className={`priority-chip ${priorityBadgeClass(priority)}`}>{counts[priority]} {priority.toLowerCase()}</span> : null)}
    </div>
  )
}

export function NotificationPanel({ notifications, unreadCount, seenIds, onOpenItem, onMarkAllRead, onClose }) {
  return (
    <div className="notification-panel">
      <div className="notification-panel-header">
        <div><p className="eyebrow">Alerts</p><h3>Manager notifications</h3></div>
        <button type="button" className="secondary-button" onClick={onMarkAllRead}>Mark all read</button>
      </div>
      <p className="muted notification-subtitle">{unreadCount} unread items require attention.</p>
      <div className="notification-list">
        {notifications.length === 0 ? <p className="empty-state">No alerts yet.</p> : notifications.map((item) => (
          <button key={item.id} type="button" className={seenIds.includes(item.id) ? 'notification-item' : 'notification-item notification-item-unread'} onClick={() => onOpenItem(item)}>
            <div className="notification-item-header"><strong>{item.title}</strong><span>{formatRelativeTime(item.createdAt)}</span></div>
            <p>{item.body}</p>
            <div className="notification-item-meta"><span>{item.reserveName || item.type}</span>{item.priority ? <span className={`priority-chip ${priorityBadgeClass(item.priority)}`}>{item.priority}</span> : null}</div>
          </button>
        ))}
      </div>
      <button type="button" className="secondary-button notification-close" onClick={onClose}>Close alerts</button>
    </div>
  )
}
