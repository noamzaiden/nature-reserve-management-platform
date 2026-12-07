import { useEffect, useMemo, useRef, useState } from 'react'

const API_KEY = import.meta.env.VITE_GOOGLE_MAPS_API_KEY
const PIN_PATH = 'M12 0C5.4 0 0 5.4 0 12c0 9 12 20 12 20s12-11 12-20C24 5.4 18.6 0 12 0z'

let mapsPromise = null
let authFailed = false
const authListeners = new Set()

function loadGoogleMaps() {
  if (window.google?.maps?.Map) {
    return Promise.resolve(window.google.maps)
  }
  if (mapsPromise) {
    return mapsPromise
  }

  // Google calls this when the key is rejected
  window.gm_authFailure = () => {
    authFailed = true
    authListeners.forEach((listener) => listener())
  }

  mapsPromise = new Promise((resolve, reject) => {
    const callbackName = 'initReserveGoogleMaps'
    window[callbackName] = () => {
      delete window[callbackName]
      resolve(window.google.maps)
    }

    const params = new URLSearchParams({ key: API_KEY, callback: callbackName, loading: 'async', v: 'weekly', language: 'en', region: 'IL' })
    const script = document.createElement('script')
    script.src = `https://maps.googleapis.com/maps/api/js?${params}`
    script.async = true
    script.onerror = () => {
      mapsPromise = null
      reject(new Error('Google Maps failed to load'))
    }
    document.head.appendChild(script)
  })

  return mapsPromise
}

const toLatLngBounds = (bounds) => ({
  south: bounds[0][0],
  west: bounds[0][1],
  north: bounds[1][0],
  east: bounds[1][1]
})

function markerIcon(maps, marker) {
  if (marker.kind === 'circle') {
    return {
      path: maps.SymbolPath.CIRCLE,
      scale: marker.radius,
      fillColor: marker.fillColor,
      fillOpacity: 0.95,
      strokeColor: marker.color,
      strokeWeight: 2.5
    }
  }

  return {
    path: PIN_PATH,
    scale: marker.selected ? 1.15 : 0.9,
    fillColor: marker.color,
    fillOpacity: 1,
    strokeColor: marker.selected ? '#18221d' : '#ffffff',
    strokeWeight: 2,
    anchor: new maps.Point(12, 32),
    labelOrigin: new maps.Point(12, 12)
  }
}

// text nodes keep traveler-written content from running as HTML
function popupContent(marker) {
  const container = document.createElement('div')
  container.className = 'google-map-popup'

  const title = document.createElement('strong')
  title.textContent = marker.title
  container.appendChild(title)

  for (const line of marker.lines || []) {
    const row = document.createElement('div')
    row.textContent = line
    container.appendChild(row)
  }

  return container
}

export default function GoogleReserveMap({ center, zoom, fitBounds, restrictToBounds = false, locked = false, rectangle, markers = [], onMapClick, className }) {
  const containerRef = useRef(null)
  const mapRef = useRef(null)
  const onMapClickRef = useRef(onMapClick)
  const markersRef = useRef(markers)
  const [maps, setMaps] = useState(null)
  const [error, setError] = useState(API_KEY ? '' : 'Set GOOGLE_MAPS_API_KEY in .env and rebuild to show the map (VITE_GOOGLE_MAPS_API_KEY in web-app/.env.local when running from source).')

  onMapClickRef.current = onMapClick
  markersRef.current = markers

  // redraw overlays only when their visible data changes
  const markerSignature = useMemo(() => JSON.stringify(markers.map(({ onClick, ...marker }) => marker)), [markers])
  const rectangleSignature = JSON.stringify(rectangle || null)

  useEffect(() => {
    if (!API_KEY) {
      return undefined
    }

    let isActive = true
    const showAuthError = () => setError('Google Maps rejected this API key. Check that Maps JavaScript API is enabled and localhost is allowed.')
    authListeners.add(showAuthError)
    if (authFailed) {
      showAuthError()
    }

    loadGoogleMaps()
      .then((loadedMaps) => {
        if (isActive) {
          setMaps(loadedMaps)
        }
      })
      .catch(() => {
        if (isActive) {
          setError('Google Maps could not be loaded. Check the internet connection.')
        }
      })

    return () => {
      isActive = false
      authListeners.delete(showAuthError)
    }
  }, [])

  useEffect(() => {
    if (!maps || !containerRef.current) {
      return undefined
    }

    const map = new maps.Map(containerRef.current, {
      center: { lat: center[0], lng: center[1] },
      zoom,
      mapTypeControl: false,
      streetViewControl: false,
      fullscreenControl: false,
      clickableIcons: false
    })
    mapRef.current = map

    if (fitBounds) {
      const bounds = toLatLngBounds(fitBounds)
      map.fitBounds(bounds, 18)
      if (restrictToBounds) {
        maps.event.addListenerOnce(map, 'idle', () => {
          map.setOptions({ restriction: { latLngBounds: bounds, strictBounds: false } })
        })
      }
    }

    const clickListener = map.addListener('click', (event) => {
      if (onMapClickRef.current) {
        onMapClickRef.current(event.latLng.lat(), event.latLng.lng())
      }
    })

    return () => {
      clickListener.remove()
      maps.event.clearInstanceListeners(map)
      mapRef.current = null
    }
    // the parent remounts this component when the reserve changes
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [maps])

  useEffect(() => {
    if (!mapRef.current) {
      return
    }
    mapRef.current.setOptions({
      gestureHandling: locked ? 'none' : 'greedy',
      zoomControl: !locked,
      disableDoubleClickZoom: locked,
      keyboardShortcuts: !locked
    })
  }, [maps, locked])

  useEffect(() => {
    if (!maps || !mapRef.current || !rectangle) {
      return undefined
    }

    const bounds = toLatLngBounds(rectangle.bounds)
    const fill = new maps.Rectangle({
      map: mapRef.current,
      bounds,
      clickable: false,
      strokeOpacity: 0,
      fillColor: rectangle.color,
      fillOpacity: rectangle.fillOpacity
    })

    // Google rectangles have no dashed stroke, so the border is a dashed line
    const border = new maps.Polyline({
      map: mapRef.current,
      clickable: false,
      strokeOpacity: 0,
      path: [
        { lat: bounds.south, lng: bounds.west },
        { lat: bounds.north, lng: bounds.west },
        { lat: bounds.north, lng: bounds.east },
        { lat: bounds.south, lng: bounds.east },
        { lat: bounds.south, lng: bounds.west }
      ],
      icons: [{
        icon: { path: 'M 0,-1 0,1', strokeOpacity: 1, strokeColor: rectangle.color, strokeWeight: 3, scale: 3 },
        offset: '0',
        repeat: '16px'
      }]
    })

    return () => {
      fill.setMap(null)
      border.setMap(null)
    }
    // the signature holds the rectangle's values, so a new object with the same values does not redraw
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [maps, rectangleSignature])

  useEffect(() => {
    if (!maps || !mapRef.current) {
      return undefined
    }

    const infoWindow = new maps.InfoWindow()
    const drawnMarkers = markersRef.current.map((item) => {
      const marker = new maps.Marker({
        map: mapRef.current,
        position: { lat: item.lat, lng: item.lng },
        title: item.title,
        icon: markerIcon(maps, item),
        label: item.label ? { text: item.label, color: '#ffffff', fontSize: '11px', fontWeight: '700' } : undefined,
        clickable: Boolean(item.title)
      })

      if (item.title) {
        marker.addListener('click', () => {
          infoWindow.setContent(popupContent(item))
          infoWindow.open({ map: mapRef.current, anchor: marker })
          const latest = markersRef.current.find((current) => current.id === item.id)
          if (latest?.onClick) {
            latest.onClick()
          }
        })
      }
      return marker
    })

    return () => {
      infoWindow.close()
      drawnMarkers.forEach((marker) => {
        maps.event.clearInstanceListeners(marker)
        marker.setMap(null)
      })
    }
  }, [maps, markerSignature])

  if (error) {
    return <div className={`${className} google-map-message`}>{error}</div>
  }

  return <div ref={containerRef} className={className} />
}
