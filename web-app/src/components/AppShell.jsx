import Icon from './Icon'

const initials = (name = '') => name.split(/\s+/).filter(Boolean).slice(0, 2).map((part) => part[0].toUpperCase()).join('')

// Sidebar navigation plus the page area, shared by the admin and manager consoles
export default function AppShell({ roleLabel, navItems, activeId, onNavigate, secondaryTitle, secondaryItems = [], activeSecondaryId, onSecondaryNavigate, user, onSignOut, children }) {
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark"><Icon name="reserves" size={20} /></span>
          <div><strong>Reserve Control</strong><small>{roleLabel}</small></div>
        </div>

        <nav className="nav" aria-label="Main">
          {navItems.map((item) => (
            <button key={item.id} type="button" className={item.id === activeId ? 'nav-item is-active' : 'nav-item'} onClick={() => onNavigate(item.id)} disabled={item.disabled} aria-current={item.id === activeId ? 'page' : undefined}>
              <Icon name={item.icon} />
              <span className="nav-text">{item.label}</span>
              {item.badge ? <span className={item.badgeTone === 'alert' ? 'nav-badge is-alert' : 'nav-badge'}>{item.badge}</span> : null}
            </button>
          ))}
        </nav>

        {secondaryItems.length > 0 ? (
          <nav className="nav nav-reserves" aria-label={secondaryTitle}>
            <p className="nav-label">{secondaryTitle}</p>
            {secondaryItems.map((item) => (
              <button key={item.id} type="button" className={item.id === activeSecondaryId ? 'nav-item is-active' : 'nav-item'} onClick={() => onSecondaryNavigate(item.id)} title={item.label}>
                <span className={`nav-dot ${item.tone ? `is-${item.tone}` : ''}`} />
                <span className="nav-text">{item.label}</span>
                {item.badge ? <span className="nav-badge">{item.badge}</span> : null}
              </button>
            ))}
          </nav>
        ) : null}

        <div className="sidebar-footer">
          <span className="avatar" aria-hidden="true">{initials(user.name)}</span>
          <div className="user-meta"><strong>{user.name}</strong><small>{user.email}</small></div>
          <button type="button" className="icon-button" onClick={onSignOut} title="Sign out" aria-label="Sign out"><Icon name="logout" /></button>
        </div>
      </aside>
      <main className="main">{children}</main>
    </div>
  )
}
