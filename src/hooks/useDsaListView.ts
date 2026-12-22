import { useEffect, useLayoutEffect, useRef } from 'react'
import type { DsaListFilters, DsaListView } from '@/domain/types'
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
