import { useEffect, useLayoutEffect, useRef } from 'react'
import type { DsaLayout, DsaListFilters, DsaListView } from '@/domain/types'
import { useUserStore } from '@/stores/user-store'

/** How long after the last scroll or filter change the view is saved. */
const SAVE_DELAY_MS = 300

function scrollRoot(): HTMLElement | null {
  return document.getElementById('main-scroll')
}

/** Scroll offset plus the first problem still in view, which survives layout changes. */
function readPosition(root: HTMLElement): Omit<DsaListView, 'filters'> {
  const scrollTop = Math.round(root.scrollTop)
  if (scrollTop <= 0) return { scrollTop: 0 }
  const top = root.getBoundingClientRect().top
  for (const row of root.querySelectorAll<HTMLElement>('[data-problem-id]')) {
    const box = row.getBoundingClientRect()
    if (box.bottom > top) {
      return { scrollTop, problemId: row.dataset.problemId, offset: Math.round(box.top - top) }
    }
  }
  return { scrollTop }
}

function restorePosition(root: HTMLElement, view: DsaListView | undefined) {
  const row = view?.problemId
    ? root.querySelector<HTMLElement>(`[data-problem-id="${CSS.escape(view.problemId)}"]`)
    : null
  // The saved problem can be missing, e.g. it was solved while "Unsolved" is on.
  if (!row) root.scrollTop = view?.scrollTop ?? 0
  else root.scrollTop += row.getBoundingClientRect().top - root.getBoundingClientRect().top - (view?.offset ?? 0)
}

/**
 * Keeps the DSA list where the reader left it. The filters and scroll position are saved with
 * the other preferences (per `?topic=` list), so they survive opening a problem and going back,
 * a refresh, and a switch of device when signed in.
 */
export function useDsaListView(topic: string, filters: DsaListFilters) {
  const latestFilters = useRef(filters)
  const scheduleSave = useRef<() => void>(() => {})

  useLayoutEffect(() => {
    const root = scrollRoot()
    if (!root) return
    const saved = useUserStore.getState().dsaListViews[topic]
    restorePosition(root, saved)

    // Web fonts can change row heights after a refresh; correct once unless the reader moved.
    let active = true
    const landed = root.scrollTop
    void document.fonts?.ready.then(() => {
      if (active && root.scrollTop === landed) restorePosition(root, saved)
    })

    let timer: ReturnType<typeof setTimeout> | undefined
    const save = () => {
      clearTimeout(timer)
      useUserStore.getState().setDsaListView(topic, { ...readPosition(root), filters: latestFilters.current })
    }
    const schedule = () => {
      clearTimeout(timer)
      timer = setTimeout(save, SAVE_DELAY_MS)
    }
    scheduleSave.current = schedule
    root.addEventListener('scroll', schedule, { passive: true })
    return () => {
      active = false
      root.removeEventListener('scroll', schedule)
      save() // the list is still in the document here, so the position is exact
    }
  }, [topic])

  useEffect(() => {
    latestFilters.current = filters
    scheduleSave.current()
  }, [filters])
}

/** Height of the filter bar that stays on top of the list, matching the list's `scroll-mt`. */
const BAR_HEIGHT = 72

type Kept = { problemId: string; top: number; scrollTop: number }

/**
 * Keeps the reader's place when the layout changes. Call the returned function with the new layout
 * right before switching. Roadmap and List share one order, so the first problem in view stays
 * where it is. Practice has its own order, so it keeps its own place and starts at the top.
 */
export function useKeepProblemInView(layout: DsaLayout): (next: DsaLayout) => void {
  const kept = useRef<Partial<Record<'roadmap' | 'practice', Kept>>>({})
  const pending = useRef(false)
  const orderOf = (l: DsaLayout) => (l === 'practice' ? 'practice' : 'roadmap')

  useLayoutEffect(() => {
    if (!pending.current) return
    pending.current = false
    const root = scrollRoot()
    if (!root) return
    const place = kept.current[orderOf(layout)]
    const row = place && root.querySelector<HTMLElement>(`[data-problem-id="${CSS.escape(place.problemId)}"]`)
    if (place && row) {
      root.scrollTop += row.getBoundingClientRect().top - root.getBoundingClientRect().top - place.top
      place.scrollTop = root.scrollTop
      return
    }
    const list = root.querySelector<HTMLElement>('[data-dsa-list]')
    if (list && list.getBoundingClientRect().top < root.getBoundingClientRect().top) list.scrollIntoView?.({ block: 'start' })
  }, [layout])

  return (next) => {
    const root = scrollRoot()
    if (!root) return
    pending.current = true
    const order = orderOf(layout)
    const rows = [...root.querySelectorAll<HTMLElement>('[data-problem-id]')]
    const last = kept.current[order]
    // Switching back without scrolling keeps the same problem, so nothing drifts.
    if (last && last.scrollTop === root.scrollTop && rows.some((r) => r.dataset.problemId === last.problemId)) return
    const top = root.getBoundingClientRect().top
    // At the very top, Roadmap and List both show their start: the page doesn't need to move.
    if (!rows.length || (root.scrollTop <= 0 && orderOf(next) === order)) {
      delete kept.current[order]
      return
    }
    const row = rows.find((r) => r.getBoundingClientRect().top - top >= BAR_HEIGHT) ?? rows[rows.length - 1]
    kept.current[order] = { problemId: row.dataset.problemId!, top: row.getBoundingClientRect().top - top, scrollTop: root.scrollTop }
  }
}
