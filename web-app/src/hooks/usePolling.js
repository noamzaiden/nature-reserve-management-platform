import { useEffect, useRef } from 'react'

// runs the callback on an interval while the tab is visible, and right away when the user comes back to it
export function usePolling(callback, intervalMs, enabled = true) {
  const callbackRef = useRef(callback)
  callbackRef.current = callback

  useEffect(() => {
    if (!enabled) {
      return undefined
    }

    const tick = () => {
      if (document.visibilityState === 'visible') {
        callbackRef.current()
      }
    }
    const intervalId = window.setInterval(tick, intervalMs)
    document.addEventListener('visibilitychange', tick)

    return () => {
      window.clearInterval(intervalId)
      document.removeEventListener('visibilitychange', tick)
    }
  }, [intervalMs, enabled])
}
