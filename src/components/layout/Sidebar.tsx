import { Fragment } from 'react'
import { Link, NavLink, useLocation } from 'react-router-dom'
import { TRACKS, getTopicMeta } from '@/content/taxonomy'
import { trackProgress } from '@/domain/progress-selectors'
import { useUserStore } from '@/stores/user-store'
import { Icon, type IconName } from '@/components/ui/Icon'
import { TrackTile } from '@/components/ui/TrackTile'
import { CurriculumTree } from './CurriculumTree'
import type { TrackId } from '@/domain/types'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `flex min-h-8 items-center gap-2.5 rounded-lg px-2.5 py-1 text-[13.5px] transition-colors ${
    isActive
      ? 'bg-[var(--accent-soft)] font-medium text-[var(--accent)]'
      : 'text-[var(--text-muted)] hover:bg-[var(--bg-muted)] hover:text-[var(--text)]'
  }`

type NavItem = { to: string; label: string; icon: IconName }

const PRACTICE: NavItem[] = [
  { to: '/dsa', label: 'DSA Problems', icon: 'code' },
  { to: '/revision', label: 'Revision', icon: 'revision' },
  { to: '/interview', label: 'Interview Prep', icon: 'interview' },
  { to: '/capstone', label: 'Capstone Projects', icon: 'project' },
]

const LIBRARY: NavItem[] = [
  { to: '/favorites', label: 'Favorites', icon: 'bookmark' },
  { to: '/print', label: 'Print Center', icon: 'print' },
  { to: '/settings', label: 'Settings', icon: 'settings' },
]

function NavItems({ items }: { items: NavItem[] }) {
  return items.map((item) => (
    <NavLink key={item.to} to={item.to} className={linkClass}>
      <Icon name={item.icon} size={17} />
      {item.label}
    </NavLink>
  ))
}

function GroupLabel({ children }: { children: string }) {
  return <div className="ui-label mb-1 mt-5 px-2.5">{children}</div>
}

/** Which track the current route belongs to (track page or topic page). */
function useActiveTrack(): { track?: TrackId; topicId?: string } {
  const { pathname } = useLocation()
  const t = pathname.match(/^\/tracks\/([A-E])/)
  if (t) return { track: t[1] as TrackId }
  const p = pathname.match(/^\/topics\/([^/]+)/)
  if (p) {
    const meta = getTopicMeta(decodeURIComponent(p[1]))
    if (meta) return { track: meta.track, topicId: meta.id }
  }
  return {}
}

export function BrandMark() {
  return (
    <span aria-hidden className="grid h-8 w-8 shrink-0 place-items-center rounded-lg bg-[var(--accent)] text-[var(--accent-contrast)]">
      <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
        <path d="M10 6l-6 6 6 6M14 6l6 6-6 6" />
      </svg>
    </span>
  )
}

export function Sidebar({ onHide }: { onHide: () => void }) {
  const state = useUserStore()
  const progress = trackProgress(state)
  const { track, topicId } = useActiveTrack()

  return (
    <aside
      data-sidebar
      className="print-hidden flex h-full w-[var(--sidebar-width)] max-w-[88vw] shrink-0 flex-col border-r border-[var(--border)] bg-[var(--bg-elevated)]"
    >
      <div className="flex h-14 shrink-0 items-center gap-1 pl-4 pr-2">
        <Link to="/" className="flex min-w-0 flex-1 items-center gap-2.5">
          <BrandMark />
          <span className="min-w-0">
            <span className="block text-[14.5px] font-semibold leading-tight tracking-[-0.01em] text-[var(--heading)]">Career Duo</span>
            <span className="block truncate text-[11.5px] leading-tight text-[var(--text-faint)]">Software engineering, taught</span>
          </span>
        </Link>
        <button type="button" aria-label="Hide the menu" title="Hide the menu" onClick={onHide} className="ui-icon-btn">
          <Icon name="collapse" size={17} />
        </button>
      </div>

      <nav className="cd-scroll flex-1 overflow-y-auto px-2.5 pb-6 pt-2" aria-label="Primary">
        <NavLink to="/" end className={linkClass}>
          <Icon name="home" size={17} />
          Home
        </NavLink>
        <NavItems items={PRACTICE} />

        <GroupLabel>Learning tracks</GroupLabel>
        {TRACKS.map((t) => (
          <Fragment key={t.id}>
            <NavLink to={`/tracks/${t.id}`} className={linkClass} title={t.name}>
              <TrackTile id={t.id} />
              <span className="min-w-0 flex-1 truncate">{t.name}</span>
              <span className="text-[11.5px] tabular-nums text-[var(--text-faint)]">{progress[t.id]}%</span>
            </NavLink>
            {/* The open track unfolds in place, so its modules read as part of it. */}
            {t.id === track && <CurriculumTree key={t.id} track={t.id} activeTopicId={topicId} />}
          </Fragment>
        ))}

        <GroupLabel>Library</GroupLabel>
        <NavItems items={LIBRARY} />
      </nav>
    </aside>
  )
}
