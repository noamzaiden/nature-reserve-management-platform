// Small inline icon set (24px grid, 1.8 stroke) so the app needs no icon dependency
const PATHS = {
  overview: <><rect x="3" y="3" width="7" height="9" rx="1.5" /><rect x="14" y="3" width="7" height="5" rx="1.5" /><rect x="14" y="12" width="7" height="9" rx="1.5" /><rect x="3" y="16" width="7" height="5" rx="1.5" /></>,
  reserves: <><path d="m3 20 6.5-11 4 6 2.5-3.5L21 20Z" /><circle cx="16.5" cy="6" r="2" /></>,
  map: <><path d="M9 4 3 6.5v13.5l6-2.5 6 2.5 6-2.5V4l-6 2.5Z" /><path d="M9 4v13.5M15 6.5V20" /></>,
  inbox: <><path d="M3 13h5l1.5 3h5L16 13h5" /><path d="M5 5h14l2 8v6a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-6Z" /></>,
  bell: <><path d="M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15Z" /><path d="M10 20a2 2 0 0 0 4 0" /></>,
  refresh: <><path d="M20 11a8 8 0 0 0-14.5-4.5L4 8" /><path d="M4 4v4h4" /><path d="M4 13a8 8 0 0 0 14.5 4.5L20 16" /><path d="M20 20v-4h-4" /></>,
  logout: <><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3" /><path d="M10 16l-4-4 4-4" /><path d="M6 12h10" /></>,
  plus: <path d="M12 5v14M5 12h14" />,
  edit: <><path d="M4 20h4L19 9l-4-4L4 16Z" /><path d="m13.5 6.5 4 4" /></>,
  trash: <><path d="M4 7h16" /><path d="M9 7V4h6v3" /><path d="M6 7l1 13h10l1-13" /></>,
  close: <path d="M6 6l12 12M18 6 6 18" />,
  search: <><circle cx="11" cy="11" r="6.5" /><path d="m16 16 4.5 4.5" /></>,
  eye: <><path d="M2.5 12S6 5 12 5s9.5 7 9.5 7-3.5 7-9.5 7-9.5-7-9.5-7Z" /><circle cx="12" cy="12" r="3" /></>,
  eyeOff: <><path d="M3 3l18 18" /><path d="M10.6 5.1A9.6 9.6 0 0 1 12 5c6 0 9.5 7 9.5 7a16 16 0 0 1-2.6 3.5M6.6 6.6A16 16 0 0 0 2.5 12S6 19 12 19a9.4 9.4 0 0 0 4.4-1.1" /><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2" /></>,
  history: <><path d="M3 12a9 9 0 1 0 3-6.7L3 8" /><path d="M3 3v5h5" /><path d="M12 7v5l3 2" /></>,
  lock: <><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V8a4 4 0 0 1 8 0v3" /></>,
  unlock: <><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V8a4 4 0 0 1 7.5-2" /></>,
  pin: <><path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21Z" /><circle cx="12" cy="9.5" r="2.5" /></>,
  alert: <><path d="M12 3 2 20h20Z" /><path d="M12 10v4M12 17v.5" /></>,
  check: <path d="m5 12.5 4.5 4.5L19 7.5" />,
  phone: <path d="M5 4h3.5l1.5 4.5-2 1.5a11 11 0 0 0 6 6l1.5-2 4.5 1.5V19a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2Z" />,
  users: <><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20a6.5 6.5 0 0 1 13 0" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18.5 14.5A6.5 6.5 0 0 1 21.5 20" /></>,
  traveler: <><circle cx="12" cy="5" r="2" /><path d="M10 22l1-7-2-2 1.5-5h3L15 13l-2 2 1 7" /><path d="M16 8l2 1v4" /></>,
  chevronRight: <path d="m9 6 6 6-6 6" />,
  fire: <path d="M12 21c-4 0-7-2.8-7-6.6C5 10 9 8 9 4c3 1.5 4.5 4 4.5 6.5C15 9.5 15.5 8 15.5 7 18 9.5 19 12 19 14.4 19 18.2 16 21 12 21Z" />,
  block: <><circle cx="12" cy="12" r="8.5" /><path d="m6 6 12 12" /></>,
  flood: <><path d="M3 15c2 0 2-1.5 4.5-1.5S10 15 12 15s2-1.5 4.5-1.5S19 15 21 15" /><path d="M3 19.5c2 0 2-1.5 4.5-1.5S10 19.5 12 19.5s2-1.5 4.5-1.5 2.5 1.5 4.5 1.5" /><path d="M12 3c-2.5 3-4 5-4 6.5a4 4 0 0 0 8 0C16 8 14.5 6 12 3Z" /></>,
  rockfall: <><path d="m4 20 4-8 3 3 3-6 6 11Z" /><circle cx="6" cy="6" r="1.5" /><circle cx="10" cy="4" r="1" /></>,
  medical: <><rect x="3" y="6" width="18" height="14" rx="2" /><path d="M9 6V4h6v2M12 10v6M9 13h6" /></>,
  wildlife: <><path d="M5 9c-1.5 0-2 1.5-2 3s1 2 2 2M19 9c1.5 0 2 1.5 2 3s-1 2-2 2" /><path d="M7 8c0-2 2-4 5-4s5 2 5 4v6c0 3-2 6-5 6s-5-3-5-6Z" /><circle cx="10" cy="11" r=".8" /><circle cx="14" cy="11" r=".8" /></>,
  facility: <><path d="M3 21h18M5 21V10l7-6 7 6v11" /><path d="M10 21v-6h4v6" /></>,
  pollution: <><path d="M6 20h12l-1.5-9h-9Z" /><path d="M9 11V7a3 3 0 0 1 6 0v4" /></>,
  vandalism: <><path d="M14 4l6 6-9 9H5v-6Z" /><path d="m11 7 6 6" /></>,
  other: <><circle cx="12" cy="12" r="8.5" /><path d="M12 8v5M12 16v.5" /></>
}

export const EVENT_TYPE_ICONS = {
  FIRE: 'fire',
  BLOCKAGE: 'block',
  FLOOD: 'flood',
  ROCKFALL: 'rockfall',
  MEDICAL: 'medical',
  WILDLIFE: 'wildlife',
  DAMAGED_FACILITY: 'facility',
  POLLUTION: 'pollution',
  VANDALISM: 'vandalism',
  OTHER: 'other'
}

export default function Icon({ name, size = 18, className, title }) {
  return (
    <svg
      className={className}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden={title ? undefined : 'true'}
      role={title ? 'img' : undefined}
    >
      {title ? <title>{title}</title> : null}
      {PATHS[name] || PATHS.other}
    </svg>
  )
}
