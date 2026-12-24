import { useEffect, useRef, useState } from 'react'
import { ListNav, type ListSection } from '@/components/dsa/ListNav'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { ROADMAP_LEVELS, ROADMAP_TOPICS, getRoadmapTopic } from '@/content/problems'
import type { DsaLayout, DsaListFilters, DsaStatus } from '@/domain/types'
import { DEFAULT_DSA_FILTERS } from '@/lib/import-export'

const STATUS_LABEL: Record<DsaStatus, string> = {
  not_attempted: 'Not attempted',
  attempted: 'Attempted',
  could_not_solve: 'Could not solve',
  solved_with_hint: 'Solved with hint',
  solved_independently: 'Solved independently',
  revision_due: 'Revision due',
  mastered: 'Mastered',
}

const TOGGLES = [
  { key: 'coreOnly', label: 'Core only' },
  { key: 'unsolved', label: 'Unsolved' },
  { key: 'needsRevision', label: 'Needs revision' },
  { key: 'solvedIndependently', label: 'Independent' },
  { key: 'solvedWithHints', label: 'With hints' },
] as const

/** Names of the filters in use, for the button that opens them. */
function activeLabels(f: DsaListFilters): string[] {
  return [
    f.source && (f.source === 'cses' ? 'CSES' : 'NeetCode 250'),
    f.roadmapTopic && getRoadmapTopic(f.roadmapTopic)?.title,
    f.level && ROADMAP_LEVELS.find((l) => l.id === f.level)?.label,
    f.status && STATUS_LABEL[f.status as DsaStatus],
    ...TOGGLES.map((t) => f[t.key] && t.label),
  ].filter((x): x is string => !!x)
}

const LAYOUTS: { id: DsaLayout; label: string; hint: string }[] = [
  { id: 'roadmap', label: 'Roadmap', hint: 'Topic by topic, easiest first' },
  { id: 'list', label: 'List', hint: 'The roadmap order as one table' },
  { id: 'practice', label: 'Practice', hint: 'Topics mixed: one problem from each, then again' },
]

function LayoutSwitch({ layout, onChange, className = '' }: { layout: DsaLayout; onChange: (layout: DsaLayout) => void; className?: string }) {
  return (
    <div className={`ui-seg shrink-0 ${className}`} role="group" aria-label="Layout">
      {LAYOUTS.map((l) => (
        <button key={l.id} type="button" aria-pressed={layout === l.id} title={l.hint} onClick={() => onChange(l.id)}>
          {l.label}
        </button>
      ))}
    </div>
  )
}

/** One row above the DSA list that stays at the top while scrolling: search, topics, filters and layout. */
export function DsaFilterBar({
  filters,
  onChange,
  count,
  sections,
}: {
  filters: DsaListFilters
  onChange: (patch: Partial<DsaListFilters>) => void
  /** Problems shown with these filters. */
  count: number
  /** Topics or rounds on the page, for the jump list on screens without the rail. */
  sections: ListSection[]
}) {
  const [panel, setPanel] = useState<'filters' | 'topics' | null>(null)
  const ref = useRef<HTMLDivElement>(null)
  const active = activeLabels(filters)
  const rounds = filters.layout === 'practice'

  useEffect(() => {
    if (!panel) return
    const onDown = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) setPanel(null)
    }
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== 'Escape') return
      setPanel(null)
      ref.current?.querySelector<HTMLElement>(`[aria-controls="dsa-${panel}"]`)?.focus()
    }
    document.addEventListener('mousedown', onDown)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onDown)
      document.removeEventListener('keydown', onKey)
    }
  }, [panel])

  const toggle = (p: 'filters' | 'topics') => setPanel((open) => (open === p ? null : p))
  const clear = () => onChange({ ...DEFAULT_DSA_FILTERS, layout: filters.layout, showTopics: filters.showTopics, query: filters.query })
  const panelClass =
    'cd-scroll absolute right-0 top-full z-10 mt-1.5 max-h-[min(32rem,calc(100dvh-10rem))] w-full overflow-y-auto rounded-xl border border-[var(--border)] bg-[var(--bg-elevated)] p-4 shadow-[var(--shadow-float)]'

  return (
    // The page colour behind the bar hides the rows that scroll under it.
    <div className="print-hidden sticky -top-px z-20 -mx-1 bg-[var(--bg)] px-1 pb-2 pt-[9px]" data-screen-only>
      {/* The row adapts to its own width, which also depends on the left panel. */}
      <div ref={ref} className="@container relative">
        <div className="ui-card flex items-center gap-1.5 p-1.5">
          <div className="relative min-w-0 flex-1">
            <Icon
              name="search"
              size={16}
              className="pointer-events-none absolute left-2.5 top-1/2 -translate-y-1/2 text-[var(--text-faint)]"
            />
            <input
              type="search"
              className="h-9 w-full rounded-lg bg-transparent pl-9 pr-2 text-sm text-[var(--text)] hover:bg-[var(--bg-sunken)] focus:bg-[var(--bg-sunken)]"
              placeholder="Search problems…"
              aria-label="Search problems"
              value={filters.query}
              onChange={(e) => onChange({ query: e.target.value })}
            />
          </div>
          <span aria-live="polite" className="whitespace-nowrap px-2 text-[13px] tabular-nums text-[var(--text-faint)] @max-3xl:sr-only">
            {count} problems
          </span>
          {sections.length > 1 && (
            <button
              type="button"
              aria-expanded={panel === 'topics'}
              aria-controls="dsa-topics"
              aria-label={rounds ? 'Jump to a round' : 'Jump to a topic'}
              onClick={() => toggle('topics')}
              className={buttonClass({ variant: 'ghost' }, 'shrink-0 @max-lg:px-2.5 xl:hidden')}
            >
              <Icon name="list" size={17} />
              <span className="@max-lg:hidden">{rounds ? 'Rounds' : 'Topics'}</span>
            </button>
          )}
          <div className={`flex min-w-0 shrink-0 items-center rounded-lg ${active.length ? 'bg-[var(--accent-soft)] text-[var(--accent)]' : ''}`}>
            <button
              type="button"
              aria-expanded={panel === 'filters'}
              aria-controls="dsa-filters"
              aria-label={active.length ? `Filters: ${active.join(', ')}` : 'Filters'}
              title={active.join(', ') || undefined}
              onClick={() => toggle('filters')}
              className={
                active.length
                  ? 'inline-flex min-h-9 min-w-0 items-center gap-1.5 rounded-lg pl-2.5 pr-1 text-sm font-medium'
                  : buttonClass({ variant: 'ghost' }, '@max-lg:px-2.5')
              }
            >
              <Icon name="settings" size={17} />
              {active.length ? (
                <>
                  <span className="max-w-[8rem] truncate @max-lg:hidden @2xl:max-w-[14rem]">{active.join(', ')}</span>
                  <span className="tabular-nums @lg:hidden">{active.length}</span>
                </>
              ) : (
                <span className="@max-lg:hidden">Filters</span>
              )}
            </button>
            {active.length > 0 && (
              <button
                type="button"
                aria-label="Clear filters"
                title="Clear filters"
                onClick={clear}
                className="grid h-9 w-8 place-items-center rounded-lg hover:bg-[color-mix(in_srgb,var(--accent)_14%,transparent)]"
              >
                <Icon name="close" size={14} />
              </button>
            )}
          </div>
          <LayoutSwitch layout={filters.layout} onChange={(layout) => onChange({ layout })} className="@max-xl:hidden" />
        </div>

        {panel === 'topics' && (
          <div id="dsa-topics" className={`${panelClass} @md:w-80 xl:hidden`}>
            <ListNav sections={sections} label={rounds ? 'Practice rounds' : 'Roadmap topics'} onJump={() => setPanel(null)} />
          </div>
        )}

        {panel === 'filters' && (
          <div id="dsa-filters" role="group" aria-label="Filters" className={`${panelClass} space-y-4 @2xl:w-[34rem]`}>
            <div className="grid grid-cols-2 gap-2">
              <select
                className="ui-field w-full"
                aria-label="Source"
                value={filters.source}
                onChange={(e) => onChange({ source: e.target.value as DsaListFilters['source'] })}
              >
                <option value="">All sources</option>
                <option value="cses">CSES</option>
                <option value="neetcode250">NeetCode 250</option>
              </select>
              <select
                className="ui-field w-full"
                aria-label="Roadmap topic"
                value={filters.roadmapTopic}
                onChange={(e) => onChange({ roadmapTopic: e.target.value })}
              >
                <option value="">All topics</option>
                {ROADMAP_TOPICS.map((t) => (
                  <option key={t.id} value={t.id}>
                    {t.order}. {t.title}
                  </option>
                ))}
              </select>
              <select className="ui-field w-full" aria-label="Level" value={filters.level} onChange={(e) => onChange({ level: e.target.value })}>
                <option value="">All levels</option>
                {ROADMAP_LEVELS.map((l) => (
                  <option key={l.id} value={l.id}>
                    {l.label}
                  </option>
                ))}
              </select>
              <select className="ui-field w-full" aria-label="Status" value={filters.status} onChange={(e) => onChange({ status: e.target.value })}>
                <option value="">All statuses</option>
                {(Object.keys(STATUS_LABEL) as DsaStatus[]).map((s) => (
                  <option key={s} value={s}>
                    {STATUS_LABEL[s]}
                  </option>
                ))}
              </select>
            </div>
            <div className="flex flex-wrap gap-2">
              {TOGGLES.map((t) => (
                <label key={t.key} className="ui-chip relative">
                  <input
                    type="checkbox"
                    className="sr-only"
                    checked={filters[t.key]}
                    onChange={(e) => onChange({ [t.key]: e.target.checked })}
                  />
                  {t.label}
                </label>
              ))}
            </div>
            <div className="flex items-center justify-between gap-3">
              <LayoutSwitch layout={filters.layout} onChange={(layout) => onChange({ layout })} className="@xl:hidden" />
              <Button variant="primary" className="ml-auto" onClick={() => setPanel(null)}>
                Show {count}<span className="@max-md:sr-only"> problems</span>
              </Button>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}
