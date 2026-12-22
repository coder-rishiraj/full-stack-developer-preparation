import { useEffect, useRef } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useUserStore } from '@/stores/user-store'

/** Pages that are not worth reopening (sign-in, print layouts). */
const SKIP = /^\/(login|print)(\/|$)/
/** How long after the reader stops scrolling the position is saved. */
const SAVE_DELAY_MS = 800
/** A heading counts as "the current section" once it is this close to the top. */
const HEADING_OFFSET_PX = 96

function scrollRoot(): HTMLElement | null {
  return document.getElementById('main-scroll')
}

/** The id of the last heading scrolled past, or undefined near the top of the page. */
function currentSection(root: HTMLElement): string | undefined {
  if (root.scrollTop < 40) return undefined
  const top = root.getBoundingClientRect().top + HEADING_OFFSET_PX
  let found: string | undefined
  for (const h of root.querySelectorAll<HTMLElement>('h2[id], h3[id]')) {
    if (h.getBoundingClientRect().top <= top) found = h.id
    else break
  }
  return found
}

/**
 * Remembers the page and section the reader is on (saved with their other preferences, so it
 * syncs across devices when signed in) and reopens it when the site is opened again or
 * refreshed. A link straight to some other page, or to an #anchor, always wins.
 */
export function useLastLocation(hydrated: boolean) {
  const location = useLocation()
  const navigate = useNavigate()
  const setLastLocation = useUserStore((s) => s.setLastLocation)
  // Tracking starts once the restore (if any) has had time to land, so it isn't overwritten.
  const tracking = useRef(false)
  const restored = useRef(false)

  // Restore once per page load.
  useEffect(() => {
    if (!hydrated || restored.current) return
    restored.current = true
    const saved = useUserStore.getState().lastLocation
    const here = location.pathname + location.search
    const finish = () => (tracking.current = true)
    if (!saved || location.hash || SKIP.test(saved.path) || (here !== '/' && here !== saved.path)) {
      finish()
      return
    }
    if (saved.section) {
      // Topic and problem pages scroll to the #anchor once their content has rendered.
      navigate(`${saved.path}#${encodeURIComponent(saved.section)}`, { replace: true })
    } else if (here !== saved.path) {
      navigate(saved.path, { replace: true })
    }
    // The DSA list restores its own position (useDsaListView).
    if (/^\/dsa\/?(\?|$)/.test(saved.path)) {
      finish()
      return
    }
    // Pages that don't handle anchors: scroll ourselves, again as late content settles the layout.
    const timers = [150, 600, 1400].map((ms) =>
      setTimeout(() => {
        const root = scrollRoot()
        if (!root) return
        const el = saved.section ? document.getElementById(saved.section) : null
        if (el) {
          if (Math.abs(el.getBoundingClientRect().top - root.getBoundingClientRect().top) > 4) el.scrollIntoView({ block: 'start' })
        } else if (saved.scrollTop) root.scrollTop = saved.scrollTop
      }, ms),
    )
    const done = setTimeout(finish, 1600)
    return () => {
      timers.forEach(clearTimeout)
      clearTimeout(done)
      finish()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hydrated])

  // Save the page on navigation and the section while scrolling.
  useEffect(() => {
    if (!hydrated) return
    const path = location.pathname + location.search
    if (SKIP.test(location.pathname)) return
    const root = scrollRoot()
    let timer: ReturnType<typeof setTimeout> | null = null
    const save = () => {
      timer = null
      if (!tracking.current) return schedule()
      const el = scrollRoot()
      const section = el ? currentSection(el) : undefined
      const scrollTop = el && !section && el.scrollTop > 0 ? Math.round(el.scrollTop) : undefined
      setLastLocation({ path, section, scrollTop })
    }
    function schedule() {
      if (timer) clearTimeout(timer)
      timer = setTimeout(save, SAVE_DELAY_MS)
    }
    schedule()
    root?.addEventListener('scroll', schedule, { passive: true })
    return () => {
      root?.removeEventListener('scroll', schedule)
      if (timer) clearTimeout(timer)
    }
  }, [hydrated, location.pathname, location.search, setLastLocation])
}
