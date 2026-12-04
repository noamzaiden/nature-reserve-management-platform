import { useCallback, useEffect, useState } from 'react'
import { errorMessage } from '../api/client'
import { eventApi, managerApi } from '../api/endpoints'
import { usePolling } from '../hooks/usePolling'

const LIVE_REFRESH_MS = 30000

// Loads the manager's workspace once, then keeps events and requests fresh while the tab is open
export function useManagerData() {
  const [reserves, setReserves] = useState([])
  const [events, setEvents] = useState([])
  const [requests, setRequests] = useState([])
  const [suggestions, setSuggestions] = useState([])
  const [isLoading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [lastUpdated, setLastUpdated] = useState(null)

  const loadAll = useCallback(async () => {
    try {
      const [reserveList, eventList, requestList, suggestionList] = await Promise.all([
        managerApi.reserves(),
        eventApi.list(),
        managerApi.requests(),
        managerApi.inactiveSuggestions()
      ])
      setReserves(reserveList)
      setEvents(eventList)
      setRequests(requestList)
      setSuggestions(suggestionList)
      setLoadError('')
      setLastUpdated(new Date())
    } catch (error) {
      setLoadError(errorMessage(error, 'Could not load your workspace.'))
      throw error
    } finally {
      setLoading(false)
    }
  }, [])

  // reserves rarely change, so live refresh only reloads events and requests
  const refreshLive = useCallback(async () => {
    try {
      const [eventList, requestList] = await Promise.all([eventApi.list(), managerApi.requests()])
      setEvents(eventList)
      setRequests(requestList)
      setLastUpdated(new Date())
    } catch {
      // the next poll tries again
    }
  }, [])

  useEffect(() => {
    loadAll().catch(() => {})
  }, [loadAll])

  usePolling(refreshLive, LIVE_REFRESH_MS, !isLoading && !loadError)

  const replaceEvent = useCallback((updated) => {
    setEvents((current) => current.map((event) => event.id === updated.id ? updated : event))
  }, [])

  const addEvent = useCallback((created) => {
    setEvents((current) => [created, ...current])
  }, [])

  const addRequest = useCallback((created) => {
    setRequests((current) => [created, ...current])
  }, [])

  return { reserves, events, requests, suggestions, isLoading, loadError, lastUpdated, reload: loadAll, replaceEvent, addEvent, addRequest }
}
