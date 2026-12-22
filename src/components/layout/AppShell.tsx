import { useEffect, useRef, useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { GlobalSearch } from './GlobalSearch'
import { BrandMark, Sidebar } from './Sidebar'
import { ThemeMenu } from './ThemeMenu'
import { Icon } from '@/components/ui/Icon'
import { AccountMenu } from './AccountMenu'
import { VerifyEmailBanner } from './VerifyEmailBanner'
import { useAuthStore } from '@/stores/auth-store'
import { useUserStore } from '@/stores/user-store'
import { applyAppearance } from '@/lib/appearance'
import { useLastLocation } from '@/hooks/useLastLocation'

export function AppShell() {
  const theme = useUserStore((s) => s.theme)
  const reading = useUserStore((s) => s.reading)
  const hydrated = useUserStore((s) => s.hydrated)
  const hydrate = useUserStore((s) => s.hydrate)
  const location = useLocation()
  const sidebarHidden = useUserStore((s) => s.sidebarHidden)
  const setSidebarHidden = useUserStore((s) => s.setSidebarHidden)
  const [menuOpen, setMenuOpen] = useState(false)
  const menuRef = useRef<HTMLDivElement>(null)
  const menuButtonRef = useRef<HTMLButtonElement>(null)
  const isPrintRoute = location.pathname.startsWith('/print/')
  // Topic study/revision views only — not the app's /revision queue page.
  const isFocusedStudy = /\/topics\/[^/]+\/(study|revision)\/?$/.test(
    location.pathname,
  )

  // On wide screens the panel sits open beside the page until the reader hides it. On phones and
  // in focused study it slides over the page instead, and closes after a choice.
  const docked = !isFocusedStudy && !sidebarHidden
  const openMenu = () => {
    if (!isFocusedStudy && window.matchMedia('(min-width: 768px)').matches) setSidebarHidden(false)
    else setMenuOpen(true)
  }
  const hideMenu = () => {
    if (menuOpen) setMenuOpen(false)
    else setSidebarHidden(true)
  }

  const initAuth = useAuthStore((s) => s.init)
  useLastLocation(hydrated)

  useEffect(() => {
    initAuth()
    void hydrate()
  }, [hydrate, initAuth])

  useEffect(() => {
    applyAppearance(theme, reading)
    if (theme !== 'system') return
    const mq = window.matchMedia('(prefers-color-scheme: dark)')
    const onChange = () => applyAppearance(theme, reading)
    mq.addEventListener('change', onChange)
    return () => mq.removeEventListener('change', onChange)
  }, [theme, reading])

  useEffect(() => {
    setMenuOpen(false)
  }, [location.pathname, docked])

  useEffect(() => {
    if (!menuOpen) return
    menuRef.current?.focus()
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return
      setMenuOpen(false)
      menuButtonRef.current?.focus()
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [menuOpen])

  if (!hydrated) {
    return (
      <div className="flex h-full items-center justify-center text-sm text-[var(--text-muted)]">
        Loading preparation data…
      </div>
    )
  }

  if (isPrintRoute) {
    return (
      <div className="min-h-full bg-white text-black" data-theme="light">
        <Outlet />
      </div>
    )
  }

  return (
    <div className="flex h-full">
      <a
        href="#main-scroll"
        className="sr-only z-50 rounded bg-[var(--accent)] px-3 py-2 text-sm text-[var(--accent-contrast)] focus:not-sr-only focus:fixed focus:left-3 focus:top-3"
      >
        Skip to content
      </a>
      <div
        ref={menuRef}
        tabIndex={-1}
        style={{ outline: 'none' }} // focused only to move the keyboard into the panel
        className={`print-hidden fixed inset-y-0 left-0 z-40 transform ${
          // Visible at once on opening, so focus can move in; hidden only after it has slid out.
          menuOpen
            ? 'visible translate-x-0 shadow-[var(--shadow-float)] transition-transform'
            : 'invisible -translate-x-full transition-[transform,visibility]'
        } ${docked ? 'md:visible md:static md:translate-x-0 md:shadow-none md:transition-none' : ''}`}
        onClick={(e) => {
          // Any link closes the panel, also the one to the page already open.
          if ((e.target as HTMLElement).closest('a')) setMenuOpen(false)
        }}
      >
        <Sidebar onHide={hideMenu} />
      </div>

      {menuOpen && (
        <button
          type="button"
          className={`print-hidden fixed inset-0 z-30 bg-black/40 ${docked ? 'md:hidden' : ''}`}
          aria-label="Close menu"
          onClick={() => setMenuOpen(false)}
        />
      )}

      <div className="flex min-w-0 flex-1 flex-col">
        <header
          data-screen-only
          className="print-hidden flex h-14 shrink-0 items-center gap-2 border-b border-[var(--border)] bg-[var(--bg-elevated)] px-3 md:px-5"
        >
          <button
            type="button"
            ref={menuButtonRef}
            className={`inline-flex h-9 min-w-9 shrink-0 items-center justify-center gap-2 rounded-lg text-sm font-medium text-[var(--text-muted)] hover:bg-[var(--bg-muted)] hover:text-[var(--heading)] md:px-2.5 ${docked ? 'md:hidden' : ''}`}
            onClick={openMenu}
            aria-label="Open navigation menu"
            aria-expanded={menuOpen}
          >
            <Icon name="menu" />
            <span className="hidden md:inline">Menu</span>
          </button>
          {!docked && !isFocusedStudy && (
            <Link
              to="/"
              aria-label="Career Duo home"
              title="Home"
              className="mr-2 hidden md:block"
            >
              <BrandMark />
            </Link>
          )}
          {isFocusedStudy && (
            <Link
              to="/"
              className="shrink-0 rounded-lg px-2 py-1.5 text-sm font-medium text-[var(--accent)] hover:bg-[var(--accent-soft)]"
            >
              ← Exit focused mode
            </Link>
          )}
          <GlobalSearch />
          <div className="ml-auto flex shrink-0 items-center gap-1.5">
            <ThemeMenu />
            <AccountMenu />
          </div>
        </header>
        <VerifyEmailBanner />
        {/* `relative` keeps absolutely positioned children (such as sr-only text) inside this scroll
            area; without it they stretch the whole document and leave empty space below the app. */}
        <main id="main-scroll" tabIndex={-1} className="cd-scroll relative flex-1 overflow-y-auto focus:outline-none">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
