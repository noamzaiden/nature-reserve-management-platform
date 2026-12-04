import { useEffect, useState } from 'react'
import { formatPriority, formatStatus } from '../lib/eventTypes'
import Icon from './Icon'

export function PageHeader({ eyebrow, title, subtitle, actions }) {
  return (
    <header className="page-header">
      <div>
        {eyebrow ? <p className="eyebrow">{eyebrow}</p> : null}
        <h1>{title}</h1>
        {subtitle ? <p className="page-subtitle">{subtitle}</p> : null}
      </div>
      {actions ? <div className="page-actions">{actions}</div> : null}
    </header>
  )
}

export function Card({ title, subtitle, actions, children, className = '', bodyClassName = 'card-body' }) {
  return (
    <section className={`card ${className}`}>
      {title ? (
        <header className="card-header">
          <div><h2>{title}</h2>{subtitle ? <p>{subtitle}</p> : null}</div>
          {actions ? <div className="page-actions">{actions}</div> : null}
        </header>
      ) : null}
      <div className={bodyClassName}>{children}</div>
    </section>
  )
}

export function StatCard({ icon, tone, value, label }) {
  return (
    <div className="card stat-card">
      <span className={`stat-icon ${tone ? `tone-${tone}` : ''}`}><Icon name={icon} size={20} /></span>
      <div><span className="stat-value">{value}</span><span className="stat-label">{label}</span></div>
    </div>
  )
}

export function PriorityBadge({ priority }) {
  return <span className={`badge badge-${priority.toLowerCase()}`}><span className="badge-dot" />{formatPriority(priority)}</span>
}

export function StatusBadge({ status }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{formatStatus(status)}</span>
}

export function Badge({ tone = 'neutral', children }) {
  return <span className={`badge badge-${tone}`}>{children}</span>
}

export function EmptyState({ icon = 'inbox', title, children, action }) {
  return (
    <div className="empty-state">
      <span className="empty-state-icon"><Icon name={icon} size={22} /></span>
      {title ? <strong>{title}</strong> : null}
      {children ? <p>{children}</p> : null}
      {action}
    </div>
  )
}

export function SegmentedControl({ options, value, onChange, label }) {
  return (
    <div className="segmented" role="group" aria-label={label}>
      {options.map(([optionValue, optionLabel, icon]) => (
        <button key={optionValue} type="button" className={optionValue === value ? 'is-active' : ''} onClick={() => onChange(optionValue)} aria-pressed={optionValue === value}>
          {icon ? <Icon name={icon} size={15} /> : null}{optionLabel}
        </button>
      ))}
    </div>
  )
}

export function SearchField({ label, value, onChange, placeholder }) {
  return (
    <label className="field field-search">
      {label}
      <span className="search-input">
        <Icon name="search" size={16} />
        <input type="search" value={value} onChange={(event) => onChange(event.target.value)} placeholder={placeholder} />
      </span>
    </label>
  )
}

// "Updated 20s ago" with a manual refresh button
export function LiveStatus({ lastUpdated, isOffline, onRefresh }) {
  const [, setTick] = useState(0)

  useEffect(() => {
    const intervalId = window.setInterval(() => setTick((tick) => tick + 1), 15000)
    return () => window.clearInterval(intervalId)
  }, [])

  const seconds = lastUpdated ? Math.round((Date.now() - lastUpdated.getTime()) / 1000) : null
  const label = isOffline
    ? 'Connection lost. Retrying...'
    : seconds === null ? 'Loading...' : seconds < 60 ? 'Updated just now' : `Updated ${Math.round(seconds / 60)} min ago`

  return (
    <>
      <span className="live-status"><span className={isOffline ? 'live-dot is-offline' : 'live-dot'} />{label}</span>
      <button type="button" className="btn btn-secondary btn-sm" onClick={onRefresh}><Icon name="refresh" size={15} />Refresh</button>
    </>
  )
}
