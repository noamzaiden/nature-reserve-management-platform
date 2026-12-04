import { useEffect, useMemo, useState } from 'react'
import { errorMessage, resolveMediaUrl } from '../api/client'
import { eventApi } from '../api/endpoints'
import GoogleReserveMap from '../components/GoogleReserveMap'
import { useToast } from '../components/Toasts'
import { EVENT_TYPES, formatEventType, matchesEventFilters } from '../lib/eventTypes'
import { formatRelativeTime } from '../lib/format'
import { pointInsideReserve, reserveBounds, reserveCenter } from '../lib/geo'
import { eventAndPoiMarkers } from '../lib/mapMarkers'
import { PriorityBreakdown } from './parts'
import { priorityBadgeClass } from './summaries'
import { useReservePois } from './useReservePois'

const CUSTOM_TYPE = '__custom__'
const emptyEventForm = { type: 'OTHER', priority: 'MEDIUM', description: '', latitude: '', longitude: '', publishedToTravelers: false }
const emptyPoiForm = { typeId: '', customTypeName: '', name: '', description: '', latitude: '', longitude: '' }

const centerCoordinates = (reserve) => ({
  latitude: reserve.centerLatitude?.toFixed(4) ?? '',
  longitude: reserve.centerLongitude?.toFixed(4) ?? ''
})

function eventCardClass(event) {
  if (event.status === 'CLOSED') return 'event-card control-event-card control-event-card-closed'
  if (event.priority === 'HIGH') return 'event-card control-event-card control-event-card-high'
  if (event.priority === 'MEDIUM') return 'event-card control-event-card control-event-card-medium'
  return 'event-card control-event-card control-event-card-low'
}

const imageAttachments = (event) => (event.media || []).filter((item) => item?.mediaType === 'IMAGE' && item.mediaUrl)

export default function ControlCenter({ reserve, onEventCreated, onEventUpdated }) {
  const toast = useToast()
  const { pois, poiTypes, createPoi, updatePoi, deletePoi, createPoiType } = useReservePois(reserve.id)
  const [tab, setTab] = useState('map')
  const [filters, setFilters] = useState({ status: 'ACTIVE', priority: '' })
  const [layers, setLayers] = useState({ showEvents: true, showPois: true })
  const [isMapLocked, setMapLocked] = useState(false)
  const [createMode, setCreateMode] = useState('')
  const [mapPopup, setMapPopup] = useState(null)
  const [popupMessage, setPopupMessage] = useState('')
  const [eventForm, setEventForm] = useState({ ...emptyEventForm, ...centerCoordinates(reserve) })
  const [eventFormMessage, setEventFormMessage] = useState('')
  const [mapEventDraft, setMapEventDraft] = useState(emptyEventForm)
  const [poiForm, setPoiForm] = useState(emptyPoiForm)
  const [mapPoiDraft, setMapPoiDraft] = useState(emptyPoiForm)
  const [editingPoiId, setEditingPoiId] = useState(null)

  const poiTypeOptions = useMemo(() => [...poiTypes, { id: CUSTOM_TYPE, name: 'Create new type...' }], [poiTypes])
  const filteredEvents = useMemo(() => reserve.reserveEvents.filter((event) => matchesEventFilters(event, filters)), [reserve.reserveEvents, filters])
  const defaultTypeId = poiTypes[0] ? String(poiTypes[0].id) : ''

  // new POI forms start with the first type once the types have loaded
  useEffect(() => {
    if (!editingPoiId) {
      setPoiForm((current) => current.typeId ? current : { ...emptyPoiForm, typeId: defaultTypeId, ...centerCoordinates(reserve) })
    }
    setMapPoiDraft((current) => current.typeId ? current : { ...emptyPoiForm, typeId: defaultTypeId })
  }, [defaultTypeId, editingPoiId, reserve])

  // Event actions
  async function runEventAction(request, successMessage) {
    try {
      onEventUpdated(await request())
      toast.success(successMessage)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not update the event.'))
    }
  }

  async function createEvent(form) {
    try {
      const created = await eventApi.create({
        ...form,
        reserveId: reserve.id,
        status: 'OPEN',
        latitude: Number(form.latitude),
        longitude: Number(form.longitude)
      })
      onEventCreated(created)
      toast.success(`${formatEventType(created.type)} event created.`)
      return true
    } catch (error) {
      toast.error(errorMessage(error, 'Could not create the event.'))
      return false
    }
  }

  async function submitEvent(event) {
    event.preventDefault()
    const latitude = Number(eventForm.latitude)
    const longitude = Number(eventForm.longitude)
    if (Number.isNaN(latitude) || Number.isNaN(longitude) || !pointInsideReserve(reserve, latitude, longitude)) {
      setEventFormMessage('Event coordinates must be inside the reserve boundary.')
      return
    }
    setEventFormMessage('')
    if (await createEvent(eventForm)) {
      setEventForm((current) => ({ ...emptyEventForm, latitude: current.latitude, longitude: current.longitude }))
    }
  }

  // POI actions
  async function resolvePoiTypeId(form) {
    if (form.typeId !== CUSTOM_TYPE) {
      return Number(form.typeId)
    }
    const createdType = await createPoiType(form.customTypeName.trim())
    return createdType.id
  }

  async function savePoi(form, poiId) {
    try {
      const body = {
        name: form.name,
        description: form.description,
        typeId: await resolvePoiTypeId(form),
        latitude: Number(form.latitude),
        longitude: Number(form.longitude)
      }
      const saved = poiId ? await updatePoi(poiId, body) : await createPoi(body)
      toast.success(poiId ? `Saved ${saved.name}.` : `Added ${saved.name} to the map.`)
      return true
    } catch (error) {
      toast.error(errorMessage(error, 'Could not save the point of interest.'))
      return false
    }
  }

  function resetPoiForm() {
    setEditingPoiId(null)
    setPoiForm({ ...emptyPoiForm, typeId: defaultTypeId, ...centerCoordinates(reserve) })
  }

  async function submitPoi(event) {
    event.preventDefault()
    if (await savePoi(poiForm, editingPoiId)) {
      resetPoiForm()
    }
  }

  function startPoiEdit(poi) {
    setEditingPoiId(poi.id)
    setPoiForm({
      typeId: String(poi.typeId),
      customTypeName: '',
      name: poi.name,
      description: poi.description || '',
      latitude: String(poi.latitude ?? ''),
      longitude: String(poi.longitude ?? '')
    })
  }

  async function removePoi(poi) {
    if (!window.confirm(`Delete "${poi.name}"?`)) {
      return
    }
    try {
      await deletePoi(poi.id)
      if (editingPoiId === poi.id) {
        resetPoiForm()
      }
      toast.success(`Deleted ${poi.name}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not delete the point of interest.'))
    }
  }

  // Map interactions
  function closeMapPopup() {
    setCreateMode('')
    setMapPopup(null)
    setPopupMessage('')
  }

  function toggleCreateMode(mode) {
    setCreateMode((current) => current === mode ? '' : mode)
    setMapPopup(null)
    setPopupMessage('')
  }

  function handleMapClick(latitude, longitude) {
    const coordinates = { latitude: latitude.toFixed(4), longitude: longitude.toFixed(4) }
    setPopupMessage('')
    if (createMode === 'event') {
      setMapEventDraft((current) => ({ ...current, ...coordinates }))
      setMapPopup({ latitude, longitude, type: 'event' })
    } else if (createMode === 'poi') {
      setMapPoiDraft((current) => ({ ...current, ...coordinates }))
      setMapPopup({ latitude, longitude, type: 'poi' })
    } else {
      setMapPopup({ latitude, longitude, type: 'coordinates' })
    }
  }

  async function submitMapEvent(event) {
    event.preventDefault()
    if (!pointInsideReserve(reserve, Number(mapEventDraft.latitude), Number(mapEventDraft.longitude))) {
      setPopupMessage('Choose a point inside the reserve.')
      return
    }
    if (await createEvent(mapEventDraft)) {
      setMapEventDraft(emptyEventForm)
      closeMapPopup()
    }
  }

  async function submitMapPoi(event) {
    event.preventDefault()
    if (await savePoi(mapPoiDraft, null)) {
      setMapPoiDraft({ ...emptyPoiForm, typeId: defaultTypeId })
      closeMapPopup()
    }
  }

  return (
    <>
      <article className="control-header-card"><div><p className="eyebrow">Reserve control center</p><h2>{reserve.displayName}</h2><p className="muted">A focused map with the reserve boundary and a filtered event list.</p></div><div className="control-summary-chips"><span className="summary-pill"><span>{reserve.totalActiveEvents}</span><small>Active events</small></span><span className="summary-pill"><span>{reserve.publishedEvents}</span><small>Published</small></span><span className="summary-pill"><span>{reserve.travelerReports}</span><small>Traveler reports</small></span></div></article>
      <article className="panel control-mode-panel">
        <div className="panel-heading"><div><p className="eyebrow">Workspace mode</p><h2>{reserve.displayName}</h2></div><div className="view-toggle"><button type="button" className={tab === 'map' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setTab('map')}>Map</button><button type="button" className={tab === 'panel' ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setTab('panel')}>Control panel</button></div></div>
      </article>
      {tab === 'map' ? (
        <div className="reserve-map-workspace">
          <aside className="map-filter-sidebar">
            <section className="map-control-card">
              <div className="panel-heading"><div><p className="eyebrow">Map</p><h2>Focus</h2></div></div>
              <button type="button" className={isMapLocked ? 'danger-button' : 'info-button'} onClick={() => setMapLocked((current) => !current)}>{isMapLocked ? 'Unlock map' : 'Lock map'}</button>
            </section>
            <section className="map-control-card">
              <div className="panel-heading"><div><p className="eyebrow">Layers</p><h2>Visible</h2></div></div>
              <div className="map-filter-buttons">
                <button type="button" className={layers.showEvents ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setLayers((current) => ({ ...current, showEvents: !current.showEvents }))}>Events</button>
                <button type="button" className={layers.showPois ? 'auth-tab auth-tab-active' : 'auth-tab'} onClick={() => setLayers((current) => ({ ...current, showPois: !current.showPois }))}>POIs</button>
              </div>
            </section>
            <section className="map-control-card">
              <div className="panel-heading"><div><p className="eyebrow">Filters</p><h2>Events</h2></div></div>
              <form className="event-form control-filter-form" onSubmit={(event) => event.preventDefault()}>
                <label>Status<select value={filters.status} onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))}><option value="ACTIVE">Active only</option><option value="">All statuses</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In progress</option><option value="CLOSED">Closed</option></select></label>
                <label>Priority<select value={filters.priority} onChange={(event) => setFilters((current) => ({ ...current, priority: event.target.value }))}><option value="">All priorities</option><option value="HIGH">High</option><option value="MEDIUM">Medium</option><option value="LOW">Low</option></select></label>
              </form>
            </section>
            <section className="map-control-card">
              <div className="panel-heading"><div><p className="eyebrow">Create</p><h2>Map point</h2></div></div>
              <div className="map-filter-buttons">
                <button type="button" className={createMode === 'event' ? 'create-button auth-tab-active' : 'create-button'} onClick={() => toggleCreateMode('event')}>{createMode === 'event' ? 'Cancel event' : 'Event'}</button>
                <button type="button" className={createMode === 'poi' ? 'map-action-button auth-tab-active' : 'map-action-button'} onClick={() => toggleCreateMode('poi')}>{createMode === 'poi' ? 'Cancel POI' : 'POI'}</button>
              </div>
            </section>
            <section className="map-control-card map-filter-summary">
              <div className="summary-pill"><span>{filteredEvents.length}</span><small>Matching events</small></div>
              <div className="summary-pill"><span>{pois.length}</span><small>Known POIs</small></div>
            </section>
          </aside>
          <article className="panel reserve-map-stage">
            <div className="panel-heading"><div><p className="eyebrow">Reserve map</p><h2>{reserve.displayName}</h2></div><PriorityBreakdown counts={reserve.priorityCounts} /></div>
            <div className="map-wrap map-wrap-full">
              <GoogleReserveMap key={`control-${reserve.id}`} center={reserveCenter(reserve)} zoom={12} fitBounds={reserveBounds(reserve)} restrictToBounds locked={isMapLocked} rectangle={{ bounds: reserveBounds(reserve), color: '#d14b27', fillOpacity: createMode ? 0.08 : 0 }} markers={eventAndPoiMarkers(layers.showPois ? pois : [], layers.showEvents ? filteredEvents : [], mapPopup)} onMapClick={handleMapClick} className="reserve-map reserve-map-focus" />
              {mapPopup ? <div className="map-floating-card">{mapPopup.type === 'coordinates' ? <>
                  <p className="eyebrow">Coordinates</p>
                  <h3>Clicked point</h3>
                  <p className="map-coordinates-readout">{mapPopup.latitude.toFixed(4)}, {mapPopup.longitude.toFixed(4)}</p>
                  <p className="muted">Choose Event or POI on the left to create something here.</p>
                  <div className="map-popup-actions"><button type="button" className="secondary-button" onClick={closeMapPopup}>Close</button></div>
                </> : mapPopup.type === 'event' ? <form className="map-popup-form" onSubmit={submitMapEvent}>
                  <p className="eyebrow">Create event</p>
                  <p className="map-coordinates-readout">{mapEventDraft.latitude}, {mapEventDraft.longitude}</p>
                  <label>Type<select value={mapEventDraft.type} onChange={(event) => setMapEventDraft((current) => ({ ...current, type: event.target.value }))}>{EVENT_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                  <label>Priority<select value={mapEventDraft.priority} onChange={(event) => setMapEventDraft((current) => ({ ...current, priority: event.target.value }))}><option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option></select></label>
                  <label>Description<textarea value={mapEventDraft.description} maxLength={1000} onChange={(event) => setMapEventDraft((current) => ({ ...current, description: event.target.value }))} placeholder="Describe the issue." /></label>
                  <label className="checkbox-row"><input type="checkbox" checked={mapEventDraft.publishedToTravelers} onChange={(event) => setMapEventDraft((current) => ({ ...current, publishedToTravelers: event.target.checked }))} />Publish to travelers</label>
                  {popupMessage ? <p className="error-banner">{popupMessage}</p> : null}
                  <div className="map-popup-actions"><button type="button" className="secondary-button" onClick={closeMapPopup}>Cancel</button><button type="submit" className="create-button">Create</button></div>
                </form> : <form className="map-popup-form" onSubmit={submitMapPoi}>
                  <p className="eyebrow">Create POI</p>
                  <p className="map-coordinates-readout">{mapPoiDraft.latitude}, {mapPoiDraft.longitude}</p>
                  <label>Type<select value={mapPoiDraft.typeId} onChange={(event) => setMapPoiDraft((current) => ({ ...current, typeId: event.target.value }))} required><option value="" disabled>Select a type</option>{poiTypeOptions.map((type) => <option key={type.id} value={type.id}>{type.name}</option>)}</select></label>
                  {mapPoiDraft.typeId === CUSTOM_TYPE ? <label>New type name<input type="text" value={mapPoiDraft.customTypeName} onChange={(event) => setMapPoiDraft((current) => ({ ...current, customTypeName: event.target.value }))} placeholder="Shuttle stop" required /></label> : null}
                  <label>Name<input type="text" value={mapPoiDraft.name} onChange={(event) => setMapPoiDraft((current) => ({ ...current, name: event.target.value }))} placeholder="Forest entrance" required /></label>
                  <label>Description<textarea value={mapPoiDraft.description} onChange={(event) => setMapPoiDraft((current) => ({ ...current, description: event.target.value }))} placeholder="Optional guidance." /></label>
                  <div className="map-popup-actions"><button type="button" className="secondary-button" onClick={closeMapPopup}>Cancel</button><button type="submit" className="create-button">Create</button></div>
                </form>}</div> : null}
            </div>
          </article>
        </div>
      ) : (
        <div className="control-panel-workspace stack">
          <div className="control-operations-grid">
            <article className="panel stack control-operation-card">
              <div className="panel-heading"><div><p className="eyebrow">Events</p><h2>Create a new event</h2></div></div>
              <form className="event-form control-create-form" onSubmit={submitEvent}>
                <label>Latitude<input type="number" step="0.0001" value={eventForm.latitude} onChange={(event) => { setEventForm((current) => ({ ...current, latitude: event.target.value })); setEventFormMessage('') }} required /></label>
                <label>Longitude<input type="number" step="0.0001" value={eventForm.longitude} onChange={(event) => { setEventForm((current) => ({ ...current, longitude: event.target.value })); setEventFormMessage('') }} required /></label>
                {eventFormMessage ? <p className="error-banner event-form-wide">{eventFormMessage}</p> : null}
                <label>Type<select value={eventForm.type} onChange={(event) => setEventForm((current) => ({ ...current, type: event.target.value }))}>{EVENT_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>Priority<select value={eventForm.priority} onChange={(event) => setEventForm((current) => ({ ...current, priority: event.target.value }))}><option value="LOW">Low</option><option value="MEDIUM">Medium</option><option value="HIGH">High</option></select></label>
                <label className="event-form-wide">Description<textarea value={eventForm.description} maxLength={1000} onChange={(event) => setEventForm((current) => ({ ...current, description: event.target.value }))} placeholder="Describe the issue inside this reserve." /></label>
                <label className="checkbox-row event-form-wide"><input type="checkbox" checked={eventForm.publishedToTravelers} onChange={(event) => setEventForm((current) => ({ ...current, publishedToTravelers: event.target.checked }))} />Publish this event to the traveler mobile app</label>
                <div className="event-actions event-form-wide"><button type="submit" className="create-button">Create event</button></div>
              </form>
            </article>
            <article className="panel stack control-operation-card">
              <div className="panel-heading"><div><p className="eyebrow">POIs</p><h2>{editingPoiId ? 'Edit a map pin' : 'Add a map pin'}</h2></div></div>
              <form className="event-form control-create-form" onSubmit={submitPoi}>
                <label>Type<select value={poiForm.typeId} onChange={(event) => setPoiForm((current) => ({ ...current, typeId: event.target.value }))} required><option value="" disabled>Select a type</option>{poiTypeOptions.map((type) => <option key={type.id} value={type.id}>{type.name}</option>)}</select></label>
                <label>Name<input type="text" value={poiForm.name} onChange={(event) => setPoiForm((current) => ({ ...current, name: event.target.value }))} placeholder="Forest entrance" required /></label>
                {poiForm.typeId === CUSTOM_TYPE ? <label className="event-form-wide">New type name<input type="text" value={poiForm.customTypeName} onChange={(event) => setPoiForm((current) => ({ ...current, customTypeName: event.target.value }))} placeholder="Shuttle stop" required /></label> : null}
                <label className="event-form-wide">Description<textarea value={poiForm.description} onChange={(event) => setPoiForm((current) => ({ ...current, description: event.target.value }))} placeholder="Optional short guidance for visitors." /></label>
                <label>Latitude<input type="number" step="0.0001" value={poiForm.latitude} onChange={(event) => setPoiForm((current) => ({ ...current, latitude: event.target.value }))} required /></label>
                <label>Longitude<input type="number" step="0.0001" value={poiForm.longitude} onChange={(event) => setPoiForm((current) => ({ ...current, longitude: event.target.value }))} required /></label>
                <div className="event-actions event-form-wide">{editingPoiId ? <button type="button" className="secondary-button" onClick={resetPoiForm}>Cancel edit</button> : null}<button type="submit" className={editingPoiId ? 'save-button' : 'create-button'}>{editingPoiId ? 'Save POI' : 'Create POI'}</button></div>
              </form>
            </article>
          </div>
          <div className="control-operations-grid">
            <article className="panel stack control-operation-card control-list-card">
              <div className="panel-heading"><div><p className="eyebrow">POI list</p><h2>Current reserve locations</h2></div></div>
              <div className="event-list compact-card-list">{pois.length === 0 ? <p className="empty-state">No POIs have been added yet.</p> : pois.map((poi) => <article key={poi.id} className="event-card compact-card"><div className="event-card-header"><div><strong>{poi.name}</strong><span>{poi.typeName}</span></div></div><p>{poi.description || 'No description provided.'}</p><div className="event-meta"><span>{Number(poi.latitude).toFixed(4)}, {Number(poi.longitude).toFixed(4)}</span></div><div className="event-actions"><button type="button" className="edit-button" onClick={() => startPoiEdit(poi)}>Edit</button><button type="button" className="danger-button" onClick={() => removePoi(poi)}>Delete</button></div></article>)}</div>
            </article>
            <article className="panel stack control-operation-card control-list-card control-event-feed">
              <div className="panel-heading"><div><p className="eyebrow">Event stream</p><h2>{filteredEvents.length} matching events</h2></div></div>
              <div className="event-list control-event-list">{filteredEvents.length === 0 ? <p className="empty-state">No events match the current filters.</p> : filteredEvents.map((event) => (
                <article key={event.id} className={eventCardClass(event)}>
                  <div className="event-card-header"><div><strong>{formatEventType(event.type)}</strong><span>{formatRelativeTime(event.updatedAt || event.createdAt)}</span></div><div className="event-chip-group">{event.status === 'OPEN' ? <span className="event-attention-badge" title="This event still needs manager attention">!</span> : null}<span className={`priority-chip ${priorityBadgeClass(event.priority)}`}>{event.priority}</span><span className={`status-chip status-${event.status.toLowerCase()}`}>{event.status}</span></div></div>
                  <p>{event.description || 'No description provided.'}</p>
                  <div className="event-meta"><span>Source: {event.origin === 'TRAVELER_REPORT' ? 'Traveler report' : 'Manager'}</span><span>{event.publishedToTravelers ? 'Visible to travelers' : 'Manager only'}</span>{event.reporterName ? <span>Reporter: {event.reporterName}</span> : null}</div>
                  {imageAttachments(event).length > 0 ? <div className="event-media-list">{imageAttachments(event).map((item) => <a key={item.id || item.mediaUrl} href={resolveMediaUrl(item.mediaUrl)} target="_blank" rel="noreferrer" className="event-media-link"><img src={resolveMediaUrl(item.mediaUrl)} alt={item.originalFilename || `${formatEventType(event.type)} attachment`} className="event-media-preview" loading="lazy" /></a>)}</div> : null}
                  <div className="event-actions">
                    <select value={event.priority} onChange={(changeEvent) => runEventAction(() => eventApi.updatePriority(event.id, changeEvent.target.value), 'Priority updated.')}><option value="LOW">Low priority</option><option value="MEDIUM">Medium priority</option><option value="HIGH">High priority</option></select>
                    <select value={event.status} onChange={(changeEvent) => runEventAction(() => eventApi.updateStatus(event.id, changeEvent.target.value), 'Status updated.')}><option value="OPEN">Open</option><option value="IN_PROGRESS">In progress</option><option value="CLOSED">Closed</option></select>
                    <button type="button" className={event.publishedToTravelers ? 'secondary-button' : 'publish-button'} onClick={() => runEventAction(() => eventApi.updatePublished(event.id, !event.publishedToTravelers), event.publishedToTravelers ? 'Hidden from travelers.' : 'Published to travelers.')}>{event.publishedToTravelers ? 'Hide from travelers' : 'Publish to travelers'}</button>
                  </div>
                </article>
              ))}</div>
            </article>
          </div>
        </div>
      )}
    </>
  )
}
