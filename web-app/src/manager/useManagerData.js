import { useCallback, useEffect, useState } from 'react'
import { errorMessage } from '../api/client'
import { eventApi, managerApi, rangerApi } from '../api/endpoints'
import { usePolling } from '../hooks/usePolling'

const LIVE_REFRESH_MS = 30000

// Loads the manager's workspace once, then keeps events and requests fresh while the tab is open
export function useManagerData() {
  const [reserves, setReserves] = useState([])
  const [events, setEvents] = useState([])
  const [requests, setRequests] = useState([])
  const [suggestions, setSuggestions] = useState([])
  const [rangers, setRangers] = useState([])
  const [isLoading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [lastUpdated, setLastUpdated] = useState(null)

  const loadAll = useCallback(async () => {
    try {
      const [reserveList, eventList, requestList, suggestionList, rangerList] = await Promise.all([
        managerApi.reserves(),
        eventApi.list(),
        managerApi.requests(),
        managerApi.inactiveSuggestions(),
        rangerApi.list()
      ])
      setReserves(reserveList)
      setEvents(eventList)
      setRequests(requestList)
      setSuggestions(suggestionList)
      setRangers(rangerList)
      setLoadError('')
      setLastUpdated(new Date())
    } catch (error) {
      setLoadError(errorMessage(error, 'Could not load your workspace.'))
      throw error
    } finally {
      setLoading(false)
    }
  }, [])

  // reserves rarely change, so live refresh only reloads events, requests, and rangers
  const refreshLive = useCallback(async () => {
    try {
      const [eventList, requestList, rangerList] = await Promise.all([eventApi.list(), managerApi.requests(), rangerApi.list()])
      setEvents(eventList)
      setRequests(requestList)
      setRangers(rangerList)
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

  // event changes can change a ranger's status, so the list is reloaded after them
  const reloadRangers = useCallback(async () => {
    try {
      setRangers(await rangerApi.list())
    } catch {
      // the next live refresh tries again
    }
  }, [])

  const saveRanger = useCallback((saved) => {
    setRangers((current) => current.some((ranger) => ranger.id === saved.id)
      ? current.map((ranger) => ranger.id === saved.id ? saved : ranger)
      : [...current, saved])
  }, [])

  const removeRanger = useCallback((rangerId) => {
    setRangers((current) => current.filter((ranger) => ranger.id !== rangerId))
  }, [])

  return {
    reserves, events, requests, suggestions, rangers, isLoading, loadError, lastUpdated,
    reload: loadAll, replaceEvent, addEvent, addRequest, reloadRangers, saveRanger, removeRanger
  }
}
