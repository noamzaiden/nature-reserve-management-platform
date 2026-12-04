import { useEffect } from 'react'
import Icon from './Icon'

// Side panel for details; closes with Escape or a click on the backdrop
export default function Drawer({ title, subtitle, onClose, children }) {
  useEffect(() => {
    const handleKey = (event) => {
      if (event.key === 'Escape') {
        onClose()
      }
    }
    document.addEventListener('keydown', handleKey)
    return () => document.removeEventListener('keydown', handleKey)
  }, [onClose])

  return (
    <>
      <div className="drawer-backdrop" onClick={onClose} />
      <aside className="drawer" role="dialog" aria-modal="true" aria-label={typeof title === 'string' ? title : undefined}>
        <header className="drawer-header">
          <div>{typeof title === 'string' ? <h2>{title}</h2> : title}{subtitle ? <p className="subtle">{subtitle}</p> : null}</div>
          <button type="button" className="icon-button" onClick={onClose} aria-label="Close"><Icon name="close" /></button>
        </header>
        <div className="drawer-body">{children}</div>
      </aside>
    </>
  )
}
