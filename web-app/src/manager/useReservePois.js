import { useCallback, useEffect, useState } from 'react'
import { poiApi } from '../api/endpoints'

// POIs and their types are loaded only for the reserve that is open, not for every reserve up front
export function useReservePois(reserveId) {
  const [pois, setPois] = useState([])
  const [poiTypes, setPoiTypes] = useState([])

  useEffect(() => {
    setPois([])
    setPoiTypes([])
    if (!reserveId) {
      return undefined
    }

    let isCurrent = true
    Promise.all([poiApi.list(reserveId), poiApi.types(reserveId)])
      .then(([poiList, typeList]) => {
        if (isCurrent) {
          setPois(poiList)
          setPoiTypes(typeList)
        }
      })
      .catch(() => {})
    return () => {
      isCurrent = false
    }
  }, [reserveId])

  const createPoi = useCallback(async (body) => {
    const created = await poiApi.create(reserveId, body)
    setPois((current) => [...current, created].sort((left, right) => left.name.localeCompare(right.name)))
    return created
  }, [reserveId])

  const updatePoi = useCallback(async (poiId, body) => {
    const updated = await poiApi.update(reserveId, poiId, body)
    setPois((current) => current.map((poi) => poi.id === updated.id ? updated : poi))
    return updated
  }, [reserveId])

  const deletePoi = useCallback(async (poiId) => {
    await poiApi.remove(reserveId, poiId)
    setPois((current) => current.filter((poi) => poi.id !== poiId))
  }, [reserveId])

  const createPoiType = useCallback(async (name) => {
    const created = await poiApi.createType(reserveId, name)
    setPoiTypes((current) => [...current, created])
    return created
  }, [reserveId])

  return { pois, poiTypes, createPoi, updatePoi, deletePoi, createPoiType }
}
