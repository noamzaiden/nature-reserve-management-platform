import { createContext, useCallback, useContext, useMemo, useRef, useState } from 'react'

const ToastContext = createContext(null)
const MAX_VISIBLE = 4
const SUCCESS_DURATION_MS = 4000
const ERROR_DURATION_MS = 7000

// short confirmations that disappear on their own instead of banners that stay on screen
export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([])
  const nextId = useRef(1)

  const dismiss = useCallback((id) => {
    setToasts((current) => current.filter((toast) => toast.id !== id))
  }, [])

  const show = useCallback((message, tone) => {
    const id = nextId.current++
    setToasts((current) => [...current.slice(-(MAX_VISIBLE - 1)), { id, message, tone }])
    window.setTimeout(() => dismiss(id), tone === 'error' ? ERROR_DURATION_MS : SUCCESS_DURATION_MS)
  }, [dismiss])

  const value = useMemo(() => ({
    success: (message) => show(message, 'success'),
    error: (message) => show(message, 'error'),
    info: (message) => show(message, 'info')
  }), [show])

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="toast-stack" role="status" aria-live="polite">
        {toasts.map((toast) => (
          <div key={toast.id} className={`toast toast-${toast.tone}`}>
            <span>{toast.message}</span>
            <button type="button" className="toast-close" aria-label="Dismiss" onClick={() => dismiss(toast.id)}>×</button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  return useContext(ToastContext)
}
