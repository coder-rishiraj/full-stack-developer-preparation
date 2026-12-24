import { fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ThemeMenu } from '@/components/layout/ThemeMenu'
import { getContentReadyTopics } from '@/content/taxonomy'
import { DsaExplorerPage } from '@/pages/DsaExplorerPage'
import { DsaProblemPage } from '@/pages/DsaProblemPage'
import { PrintCenterPage } from '@/pages/PrintCenterPage'
import { EMPTY_USER_STATE } from '@/lib/import-export'
import { useUserStore } from '@/stores/user-store'

// jsdom has no IndexedDB; the store saves in the background.
vi.mock('@/lib/idb', async (original) => ({
  ...(await original<typeof import('@/lib/idb')>()),
  saveUserState: vi.fn(async () => {}),
}))

beforeEach(() => {
  useUserStore.setState({ ...EMPTY_USER_STATE, hydrated: true })
})

describe('Print Center', () => {
  it('keeps every printable topic reachable by track and module', () => {
    render(
      <MemoryRouter>
        <PrintCenterPage />
      </MemoryRouter>,
    )
    const tracks = within(screen.getByRole('group', { name: 'Track' })).getAllByRole('button')
    let total = 0
    for (const track of tracks) {
      fireEvent.click(track)
      for (const count of screen.getAllByText(/^\d+ topics$/)) total += Number.parseInt(count.textContent!, 10)
    }
    expect(total).toBe(getContentReadyTopics().length)
  })

  it('finds a topic by name and links to its three print views', () => {
    render(
      <MemoryRouter>
        <PrintCenterPage />
      </MemoryRouter>,
    )
    fireEvent.change(screen.getByLabelText('Find a topic to print'), { target: { value: 'encapsulation' } })
    const row = screen.getAllByText('Encapsulation')[0].closest('li')!
    expect(within(row).getAllByRole('link').map((a) => a.textContent)).toEqual([
      'Preview full',
      'Preview quick revision',
      'Print route',
    ])
  })
})

describe('Theme menu', () => {
  beforeEach(() => useUserStore.getState().setTheme('light'))

  it('marks the current theme and applies a new one', () => {
    render(<ThemeMenu />)
    fireEvent.click(screen.getByRole('button', { name: 'Theme' }))
    expect(screen.getByRole('menuitemradio', { name: 'Light' })).toHaveAttribute('aria-checked', 'true')
    fireEvent.click(screen.getByRole('menuitemradio', { name: 'Nord' }))
    expect(useUserStore.getState().theme).toBe('nord')
    expect(screen.queryByRole('menu')).toBeNull()
  })

  it('closes with Escape', () => {
    render(<ThemeMenu />)
    fireEvent.click(screen.getByRole('button', { name: 'Theme' }))
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByRole('menu')).toBeNull()
  })
})

describe('DSA pages', () => {
  it('shows which status is selected on a problem', () => {
    render(
      <MemoryRouter initialEntries={['/dsa/cses-weird-algorithm']}>
        <Routes>
          <Route path="/dsa/:problemId" element={<DsaProblemPage />} />
        </Routes>
      </MemoryRouter>,
    )
    const button = within(screen.getByRole('group', { name: 'Set status' })).getByRole('button', { name: /attempted/i })
    expect(button).toHaveAttribute('aria-pressed', 'false')
    fireEvent.click(button)
    expect(button).toHaveAttribute('aria-pressed', 'true')
  })

  it('opens in practice mode from the name, and revealed from the walkthrough link', async () => {
    const view = render(
      <MemoryRouter initialEntries={['/dsa']}>
        <Routes>
          <Route path="/dsa" element={<DsaExplorerPage />} />
          <Route path="/dsa/:problemId" element={<DsaProblemPage />} />
        </Routes>
      </MemoryRouter>,
    )
    const walkthrough = screen.getByLabelText('Walkthrough: Weird Algorithm') // a role query over 650 rows is slow
    expect(walkthrough.parentElement!.closest('a')).toBeNull()
    fireEvent.click(walkthrough)
    expect(await screen.findByRole('heading', { name: /^13\. / })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Show the full walkthrough' })).toBeNull()
    view.unmount()

    const scrollTo = vi.fn()
    Element.prototype.scrollTo = scrollTo // jsdom has none
    render(
      <MemoryRouter initialEntries={['/dsa/cses-weird-algorithm']}>
        <Routes>
          <Route path="/dsa/:problemId" element={<main id="main-scroll"><DsaProblemPage /></main>} />
        </Routes>
      </MemoryRouter>,
    )
    const show = await screen.findByRole('button', { name: 'Show the full walkthrough' })
    expect(screen.queryByRole('heading', { name: /^13\. / })).toBeNull()

    // The button sits at the end of the page; the walkthrough starts at the top.
    scrollTo.mockClear()
    fireEvent.click(show)
    expect(screen.getByRole('heading', { name: /^13\. / })).toBeInTheDocument()
    expect(scrollTo).toHaveBeenCalledWith({ top: 0 })
  })

  it('names the active filters on the bar and clears them, keeping the search', () => {
    render(
      <MemoryRouter initialEntries={['/dsa']}>
        <DsaExplorerPage />
      </MemoryRouter>,
    )
    const open = () => screen.getByRole('button', { name: /^Filters/ })
    expect(screen.getByText('650 problems')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Clear filters' })).toBeNull()

    fireEvent.change(screen.getByLabelText('Search problems'), { target: { value: 'sum' } })
    fireEvent.click(open())
    fireEvent.click(screen.getByLabelText('Core only'))
    fireEvent.change(screen.getByLabelText('Source'), { target: { value: 'cses' } })
    fireEvent.keyDown(document, { key: 'Escape' })
    expect(screen.queryByLabelText('Core only')).toBeNull()
    expect(open()).toHaveAccessibleName('Filters: CSES, Core only')

    fireEvent.click(screen.getByRole('button', { name: 'Clear filters' }))
    expect(open()).toHaveAccessibleName('Filters')
    expect(screen.getByLabelText('Search problems')).toHaveValue('sum')
  })
})
