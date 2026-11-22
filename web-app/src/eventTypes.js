export const EVENT_TYPES = [
  ['FIRE', 'Fire'],
  ['BLOCKAGE', 'Blocked trail'],
  ['FLOOD', 'Flooding'],
  ['ROCKFALL', 'Rockfall'],
  ['MEDICAL', 'Medical'],
  ['WILDLIFE', 'Dangerous animal'],
  ['DAMAGED_FACILITY', 'Damaged facility'],
  ['POLLUTION', 'Pollution'],
  ['VANDALISM', 'Vandalism'],
  ['OTHER', 'Other']
]

const EVENT_TYPE_LABELS = Object.fromEntries(EVENT_TYPES)

export const formatEventType = (type) => EVENT_TYPE_LABELS[type] || type
