import { MemoryRouter, Route, Routes, useNavigate } from 'react-router-dom'
import { fireEvent, render, screen } from '@testing-library/react'
import { beforeEach, describe, expect, it, vi } from 'vitest'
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
    expect(bad['']).toMatchObject({ scrollTop: 0, filters: { source: '', query: '', grouped: true } })
  })
})
