export const reserveCenter = (reserve) => [
  reserve.centerLatitude ?? ((reserve.area.minLatitude + reserve.area.maxLatitude) / 2),
  reserve.centerLongitude ?? ((reserve.area.minLongitude + reserve.area.maxLongitude) / 2)
]

export const reserveBounds = (reserve) => [
  [reserve.area.minLatitude, reserve.area.minLongitude],
  [reserve.area.maxLatitude, reserve.area.maxLongitude]
]

export const pointInsideReserve = (reserve, latitude, longitude) => latitude >= reserve.area.minLatitude
  && latitude <= reserve.area.maxLatitude
  && longitude >= reserve.area.minLongitude
  && longitude <= reserve.area.maxLongitude

export const hasCoordinates = (item) => typeof item.latitude === 'number' && typeof item.longitude === 'number'
