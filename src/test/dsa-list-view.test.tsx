import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom'
import { fireEvent, render, screen, within } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { PROBLEMS_IN_ROADMAP_ORDER, ROADMAP_TOPICS } from '@/content/problems'
import { DsaExplorerPage } from '@/pages/DsaExplorerPage'
import { EMPTY_USER_STATE, exportUserState, importUserState, sanitizeDsaListViews } from '@/lib/import-export'
import { useUserStore } from '@/stores/user-store'

// jsdom has no IndexedDB; the store saves in the background.
vi.mock('@/lib/idb', async (original) => ({
  ...(await original<typeof import('@/lib/idb')>()),
  saveUserState: vi.fn(async () => {}),
}))

function Problem() {
  const navigate = useNavigate()
  return <button onClick={() => navigate(-1)}>Go back</button>
}

function renderList() {
  return render(
    <MemoryRouter initialEntries={['/dsa']}>
      <main id="main-scroll">
        <Routes>
          <Route path="/dsa" element={<DsaExplorerPage />} />
          <Route path="/dsa/:problemId" element={<Problem />} />
        </Routes>
      </main>
    </MemoryRouter>,
  )
}

describe('DSA list view', () => {
  beforeEach(() => {
    useUserStore.setState({ ...EMPTY_USER_STATE, hydrated: true })
  })

  it('comes back to the same position and filters after opening a problem', () => {
    renderList()
    const root = document.getElementById('main-scroll')!
    fireEvent.change(screen.getByPlaceholderText('Search problems…'), { target: { value: 'sliding window' } })
    root.scrollTop = 420
    fireEvent.click(screen.getByRole('link', { name: /^Sliding Window Minimum/ }))
    root.scrollTop = 0
    fireEvent.click(screen.getByText('Go back'))

    expect(root.scrollTop).toBe(420)
    expect(screen.getByPlaceholderText('Search problems…')).toHaveValue('sliding window')
  })

  it('keeps the same problem in view when switching between Roadmap and List', () => {
    renderList()
    const root = document.getElementById('main-scroll')!
    // jsdom has no layout: rows are 40px high in the roadmap and 60px in the table.
    const rect = vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
      const i = PROBLEMS_IN_ROADMAP_ORDER.findIndex((p) => p.id === (this as HTMLElement).dataset.problemId)
      const height = this.tagName === 'TR' ? 60 : 40
      const top = i < 0 ? 0 : 200 + i * height - root.scrollTop
      return { top, bottom: top + height } as DOMRect
    })
    const topOf = (i: number) => root.querySelectorAll('[data-problem-id]')[i].getBoundingClientRect().top
    root.scrollTop = 4128 // the 101st problem is the first one below the filter bar
    expect(topOf(100)).toBe(72)

    const layout = within(screen.getByLabelText('Layout'))
    fireEvent.click(layout.getByText('List'))
    expect(topOf(100)).toBe(72)
    fireEvent.click(layout.getByText('Roadmap'))
    expect(root.scrollTop).toBe(4128)
    rect.mockRestore()
  })

  it('mixes the topics into rounds in the Practice layout', () => {
    useUserStore.getState().setProblemStatus('nc-design-hashset', 'solved_independently')
    renderList()
    fireEvent.click(within(screen.getByLabelText('Layout')).getByText('Practice'))
    const round = document.getElementById('practice-round-1')!
    expect(round).toHaveTextContent('1/27 solved')
    expect(screen.getByText(/^Next: /).closest('a')).not.toHaveAttribute('href', '/dsa/nc-design-hashset')

    // The topic would give the pattern away, so it has to be asked for.
    expect(round).not.toHaveTextContent('Linked Lists')
    fireEvent.click(screen.getByText('Show topics'))
    expect(round).toHaveTextContent('Linked Lists')

    // Hiding solved problems leaves the rounds as they are.
    const second = [...document.querySelectorAll('#practice-round-2 [data-problem-id]')].map((r) => (r as HTMLElement).dataset.problemId)
    fireEvent.click(screen.getByText('Filters'))
    fireEvent.click(screen.getByLabelText('Unsolved'))
    expect(round.querySelectorAll('[data-problem-id]')).toHaveLength(26)
    expect([...document.querySelectorAll('#practice-round-2 [data-problem-id]')].map((r) => (r as HTMLElement).dataset.problemId)).toEqual(second)
  })

  it('lists only the topics that are on the page', () => {
    renderList()
    const links = () => within(screen.getAllByRole('navigation', { name: 'Roadmap topics', hidden: true })[0]).getAllByRole('link', { hidden: true })
    expect(links()).toHaveLength(ROADMAP_TOPICS.length)
    for (const link of links()) expect(document.getElementById(link.getAttribute('href')!.slice(1))).not.toBeNull()

    fireEvent.click(screen.getByRole('button', { name: 'Filters' }))
    fireEvent.change(screen.getByLabelText('Level'), { target: { value: 'beginner' } })
    expect(links().length).toBeLessThan(ROADMAP_TOPICS.length)
  })

  it('is part of the saved preferences and drops malformed values', () => {
    useUserStore.getState().setDsaListView('', {
      filters: { ...sanitizeDsaListViews({ '': {} })[''].filters, level: 'hard' },
      scrollTop: 900,
      problemId: 'nc-3sum',
      offset: -4,
    })
    const views = importUserState(exportUserState({ ...EMPTY_USER_STATE, dsaListViews: useUserStore.getState().dsaListViews })).dsaListViews
    expect(views['']).toMatchObject({ scrollTop: 900, problemId: 'nc-3sum', offset: -4, filters: { level: 'hard' } })

    const bad = sanitizeDsaListViews({ '': { scrollTop: 'x', filters: { source: 'nope', query: 3 } }, a: null })
    expect(Object.keys(bad)).toEqual([''])
    expect(bad['']).toMatchObject({ scrollTop: 0, filters: { source: '', query: '', layout: 'roadmap' } })

    // Saved before there was a Practice layout.
    expect(sanitizeDsaListViews({ '': { filters: { grouped: false } } })[''].filters.layout).toBe('list')
    expect(sanitizeDsaListViews({ '': { filters: { layout: 'practice' } } })[''].filters.layout).toBe('practice')
    expect(sanitizeDsaListViews({ '': { filters: { layout: 'nope' } } })[''].filters.layout).toBe('roadmap')
  })
})
