import { useEffect, useMemo, useState } from 'react'
import { errorMessage } from '../api/client'
import { eventApi } from '../api/endpoints'
import GoogleReserveMap from '../components/GoogleReserveMap'
import Icon from '../components/Icon'
import { useToast } from '../components/Toasts'
import { Card, EmptyState, PageHeader, SegmentedControl } from '../components/ui'
import { EVENT_TYPES, PRIORITIES, formatEventType, matchesEventFilters } from '../lib/eventTypes'
import { formatCoordinates } from '../lib/format'
import { pointInsideReserve, reserveBounds, reserveCenter } from '../lib/geo'
import { eventAndPoiMarkers } from '../lib/mapMarkers'
import { EventItem } from './parts'
import { useReservePois } from './useReservePois'

const CUSTOM_TYPE = '__custom__'
const emptyEventDraft = { type: 'OTHER', priority: 'MEDIUM', description: '', publishedToTravelers: false }
const emptyPoiForm = { typeId: '', customTypeName: '', name: '', description: '', latitude: '', longitude: '' }

const centerCoordinates = (reserve) => ({
  latitude: reserve.centerLatitude?.toFixed(5) ?? '',
  longitude: reserve.centerLongitude?.toFixed(5) ?? ''
})

export default function ControlCenter({ reserve, rangers, headerActions, selectedEventId, onSelectEvent, onEventCreated }) {
  const toast = useToast()
  const { pois, poiTypes, createPoi, updatePoi, deletePoi, createPoiType } = useReservePois(reserve.id)
  const [tab, setTab] = useState('map')
  const [filters, setFilters] = useState({ status: 'ACTIVE', priority: '' })
  const [layers, setLayers] = useState({ events: true, pois: true })
  const [isMapLocked, setMapLocked] = useState(false)
  const [createMode, setCreateMode] = useState('')
  const [draftPoint, setDraftPoint] = useState(null)
  const [eventDraft, setEventDraft] = useState(emptyEventDraft)
  const [poiForm, setPoiForm] = useState(() => ({ ...emptyPoiForm, ...centerCoordinates(reserve) }))
  const [editingPoiId, setEditingPoiId] = useState(null)
  const [isSaving, setSaving] = useState(false)

  const filteredEvents = useMemo(() => reserve.reserveEvents.filter((event) => matchesEventFilters(event, filters)), [reserve.reserveEvents, filters])
  const poiTypeOptions = useMemo(() => [...poiTypes, { id: CUSTOM_TYPE, name: 'New type...' }], [poiTypes])
  const defaultTypeId = poiTypes[0] ? String(poiTypes[0].id) : ''
  const reserveRangerCount = rangers.filter((ranger) => ranger.reserveId === reserve.id).length
  const availableRangers = rangers.filter((ranger) => ranger.reserveId === reserve.id && ranger.status === 'AVAILABLE').length

  // new place forms start with the first type once the types have loaded
  useEffect(() => {
    setPoiForm((current) => current.typeId ? current : { ...current, typeId: defaultTypeId })
  }, [defaultTypeId])

  // Escape leaves create mode, like closing any other popup
  useEffect(() => {
    if (!createMode) {
      return undefined
    }
    const handleKey = (event) => {
      if (event.key === 'Escape') {
        setCreateMode('')
        setDraftPoint(null)
      }
    }
    document.addEventListener('keydown', handleKey)
    return () => document.removeEventListener('keydown', handleKey)
  }, [createMode])

  const markers = eventAndPoiMarkers(layers.pois ? pois : [], layers.events ? filteredEvents : [], draftPoint, onSelectEvent)

  // Map creation
  function toggleCreateMode(mode) {
    setCreateMode((current) => current === mode ? '' : mode)
    setDraftPoint(null)
  }

  function cancelCreate() {
    setCreateMode('')
    setDraftPoint(null)
  }

  function handleMapClick(latitude, longitude) {
    if (!createMode) {
      return
    }
    if (!pointInsideReserve(reserve, latitude, longitude)) {
      toast.error('Choose a point inside the reserve boundary.')
      return
    }
    setDraftPoint({ latitude, longitude })
    if (createMode === 'poi') {
      setPoiForm((current) => ({ ...emptyPoiForm, typeId: current.typeId || defaultTypeId, latitude: latitude.toFixed(5), longitude: longitude.toFixed(5) }))
    }
  }

  async function submitEvent(submitEvent) {
    submitEvent.preventDefault()
    setSaving(true)
    try {
      const created = await eventApi.create({ ...eventDraft, reserveId: reserve.id, status: 'OPEN', latitude: draftPoint.latitude, longitude: draftPoint.longitude })
      onEventCreated(created)
      toast.success(`${formatEventType(created.type)} event created.`)
      setEventDraft(emptyEventDraft)
      cancelCreate()
    } catch (error) {
      toast.error(errorMessage(error, 'Could not create the event.'))
    } finally {
      setSaving(false)
    }
  }

  // Places
  async function savePoi(form, poiId) {
    setSaving(true)
    try {
      let typeId = Number(form.typeId)
      if (form.typeId === CUSTOM_TYPE) {
        typeId = (await createPoiType(form.customTypeName.trim())).id
      }
      const body = { name: form.name, description: form.description, typeId, latitude: Number(form.latitude), longitude: Number(form.longitude) }
      const saved = poiId ? await updatePoi(poiId, body) : await createPoi(body)
      toast.success(poiId ? `Saved ${saved.name}.` : `Added ${saved.name} to the map.`)
      return true
    } catch (error) {
      toast.error(errorMessage(error, 'Could not save the place.'))
      return false
    } finally {
      setSaving(false)
    }
  }

  function resetPoiForm() {
    setEditingPoiId(null)
    setPoiForm({ ...emptyPoiForm, typeId: defaultTypeId, ...centerCoordinates(reserve) })
  }

  async function submitPoi(submitEvent) {
    submitEvent.preventDefault()
    if (await savePoi(poiForm, editingPoiId)) {
      if (createMode === 'poi') {
        cancelCreate()
      }
      resetPoiForm()
    }
  }

  function startPoiEdit(poi) {
    setEditingPoiId(poi.id)
    setPoiForm({ typeId: String(poi.typeId), customTypeName: '', name: poi.name, description: poi.description || '', latitude: String(poi.latitude), longitude: String(poi.longitude) })
  }

  async function removePoi(poi) {
    if (!window.confirm(`Delete "${poi.name}" from the map?`)) {
      return
    }
    try {
      await deletePoi(poi.id)
      if (editingPoiId === poi.id) {
        resetPoiForm()
      }
      toast.success(`Deleted ${poi.name}.`)
    } catch (error) {
      toast.error(errorMessage(error, 'Could not delete the place.'))
    }
  }

  const poiFields = (
    <>
      <label className="field">Type<select value={poiForm.typeId} onChange={(event) => setPoiForm((current) => ({ ...current, typeId: event.target.value }))} required><option value="" disabled>Select a type</option>{poiTypeOptions.map((type) => <option key={type.id} value={type.id}>{type.name}</option>)}</select></label>
      {poiForm.typeId === CUSTOM_TYPE ? <label className="field">New type name<input type="text" value={poiForm.customTypeName} maxLength={80} onChange={(event) => setPoiForm((current) => ({ ...current, customTypeName: event.target.value }))} placeholder="Shuttle stop" required /></label> : null}
      <label className="field">Name<input type="text" value={poiForm.name} maxLength={120} onChange={(event) => setPoiForm((current) => ({ ...current, name: event.target.value }))} placeholder="North entrance" required /></label>
      <label className="field">Description<textarea value={poiForm.description} maxLength={1000} onChange={(event) => setPoiForm((current) => ({ ...current, description: event.target.value }))} placeholder="Opening hours, directions, or tips for visitors" /></label>
    </>
  )

  return (
    <>
      <PageHeader
        eyebrow={reserve.region}
        title={reserve.displayName}
        subtitle={`${reserve.totalActiveEvents} active events · ${reserve.publishedEvents} public alerts · ${availableRangers} of ${reserveRangerCount} rangers available`}
        actions={<>{headerActions}<SegmentedControl label="Workspace" value={tab} onChange={setTab} options={[['map', 'Map', 'map'], ['places', 'Places', 'pin']]} /></>}
      />

      {tab === 'map' ? (
        <div className="control-layout">
          <section className="card map-card">
            <div className="map-toolbar">
              <div className="map-toolbar-group">
                <button type="button" className={layers.events ? 'toggle-chip is-active' : 'toggle-chip'} onClick={() => setLayers((current) => ({ ...current, events: !current.events }))}><Icon name="alert" size={14} />Events</button>
                <button type="button" className={layers.pois ? 'toggle-chip is-active' : 'toggle-chip'} onClick={() => setLayers((current) => ({ ...current, pois: !current.pois }))}><Icon name="pin" size={14} />Places</button>
                <select className="select-compact" aria-label="Status filter" value={filters.status} onChange={(event) => setFilters((current) => ({ ...current, status: event.target.value }))}><option value="ACTIVE">Active</option><option value="">All statuses</option><option value="OPEN">Open</option><option value="IN_PROGRESS">In progress</option><option value="CLOSED">Closed</option></select>
                <select className="select-compact" aria-label="Priority filter" value={filters.priority} onChange={(event) => setFilters((current) => ({ ...current, priority: event.target.value }))}><option value="">All priorities</option>{PRIORITIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
              </div>
              <div className="map-toolbar-group">
                <button type="button" className={createMode === 'event' ? 'toggle-chip is-creating' : 'toggle-chip'} onClick={() => toggleCreateMode('event')}><Icon name="plus" size={14} />Event</button>
                <button type="button" className={createMode === 'poi' ? 'toggle-chip is-creating' : 'toggle-chip'} onClick={() => toggleCreateMode('poi')}><Icon name="plus" size={14} />Place</button>
                <button type="button" className="icon-button" onClick={() => setMapLocked((current) => !current)} title={isMapLocked ? 'Unlock map' : 'Lock map'} aria-label={isMapLocked ? 'Unlock map' : 'Lock map'}><Icon name={isMapLocked ? 'lock' : 'unlock'} size={17} /></button>
              </div>
            </div>
            <div className="map-stage">
              <GoogleReserveMap key={`control-${reserve.id}`} center={reserveCenter(reserve)} zoom={12} fitBounds={reserveBounds(reserve)} restrictToBounds locked={isMapLocked} rectangle={{ bounds: reserveBounds(reserve), color: '#15603f', fillOpacity: createMode ? 0.06 : 0 }} markers={markers} onMapClick={handleMapClick} className="map-canvas" />
              {createMode && !draftPoint ? <div className="map-hint">Click inside the reserve to place the new {createMode === 'event' ? 'event' : 'place'}</div> : null}
              {createMode && draftPoint ? (
                <form className="map-popup" onSubmit={createMode === 'event' ? submitEvent : submitPoi}>
                  <div className="map-popup-head">
                    <div><h3>{createMode === 'event' ? 'New event' : 'New place'}</h3><span className="coordinates">{formatCoordinates(draftPoint.latitude, draftPoint.longitude)}</span></div>
                    <button type="button" className="icon-button" onClick={cancelCreate} aria-label="Cancel"><Icon name="close" size={16} /></button>
                  </div>
                  {createMode === 'event' ? (
                    <>
                      <label className="field">Type<select value={eventDraft.type} onChange={(event) => setEventDraft((current) => ({ ...current, type: event.target.value }))}>{EVENT_TYPES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                      <div className="field">Priority<SegmentedControl label="Priority" value={eventDraft.priority} onChange={(priority) => setEventDraft((current) => ({ ...current, priority }))} options={PRIORITIES} /></div>
                      <label className="field">Description<textarea value={eventDraft.description} maxLength={1000} onChange={(event) => setEventDraft((current) => ({ ...current, description: event.target.value }))} placeholder="What happened and what should people do?" /></label>
                      <label className="checkbox"><input type="checkbox" checked={eventDraft.publishedToTravelers} onChange={(event) => setEventDraft((current) => ({ ...current, publishedToTravelers: event.target.checked }))} />Publish to the traveler app now</label>
                    </>
                  ) : poiFields}
                  <div className="form-actions"><button type="button" className="btn btn-secondary btn-sm" onClick={cancelCreate}>Cancel</button><button type="submit" className="btn btn-primary btn-sm" disabled={isSaving}>Create</button></div>
                </form>
              ) : null}
            </div>
            <div className="map-legend">
              <span style={{ color: '#d92d20' }}><i className="legend-swatch" />High</span>
              <span style={{ color: '#f79009' }}><i className="legend-swatch" />Medium</span>
              <span style={{ color: '#2e90fa' }}><i className="legend-swatch" />Low</span>
              <span style={{ color: '#0e7c66' }}><Icon name="pin" size={13} />Place</span>
            </div>
          </section>

          <section className="card side-panel">
            <header className="card-header">
              <div><h2>Events</h2><p>{filteredEvents.length} shown</p></div>
              <button type="button" className="btn btn-primary btn-sm" onClick={() => toggleCreateMode('event')}><Icon name="plus" size={15} />New event</button>
            </header>
            <div className="list-scroll">
              {filteredEvents.length === 0
                ? <EmptyState icon="check" title="Nothing here">No events match the current filters.</EmptyState>
                : <div className="list">{filteredEvents.map((event) => <EventItem key={event.id} event={event} isSelected={event.id === selectedEventId} onSelect={onSelectEvent} />)}</div>}
            </div>
          </section>
        </div>
      ) : (
        <div className="grid-main-side">
          <Card title="Places on the map" subtitle="Entrances, water, restrooms, and other spots travelers look for." bodyClassName="card-body-flush">
            {pois.length === 0 ? <EmptyState icon="pin" title="No places yet">Add the first place with the form, or click Place on the map.</EmptyState> : pois.map((poi) => (
              <div key={poi.id} className={poi.id === editingPoiId ? 'poi-row is-editing' : 'poi-row'}>
                <span className="poi-icon">{(poi.typeName || 'P').slice(0, 1)}</span>
                <div className="poi-row-text"><strong>{poi.name}</strong><span>{poi.typeName}{poi.description ? ` · ${poi.description}` : ''}</span></div>
                <button type="button" className="icon-button" onClick={() => startPoiEdit(poi)} title="Edit" aria-label={`Edit ${poi.name}`}><Icon name="edit" size={16} /></button>
                <button type="button" className="icon-button" onClick={() => removePoi(poi)} title="Delete" aria-label={`Delete ${poi.name}`}><Icon name="trash" size={16} /></button>
              </div>
            ))}
          </Card>
          <Card title={editingPoiId ? 'Edit place' : 'Add a place'}>
            <form className="stack" onSubmit={submitPoi}>
              {poiFields}
              <div className="form-grid">
                <label className="field">Latitude<input type="number" step="0.00001" value={poiForm.latitude} onChange={(event) => setPoiForm((current) => ({ ...current, latitude: event.target.value }))} required /></label>
                <label className="field">Longitude<input type="number" step="0.00001" value={poiForm.longitude} onChange={(event) => setPoiForm((current) => ({ ...current, longitude: event.target.value }))} required /></label>
              </div>
              <div className="form-actions">
                {editingPoiId ? <button type="button" className="btn btn-secondary" onClick={resetPoiForm}>Cancel</button> : null}
                <button type="submit" className="btn btn-primary" disabled={isSaving}>{editingPoiId ? 'Save changes' : 'Add place'}</button>
              </div>
            </form>
          </Card>
        </div>
      )}
    </>
  )
}
