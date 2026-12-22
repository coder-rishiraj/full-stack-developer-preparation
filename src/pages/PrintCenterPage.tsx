import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { Chevron, Icon } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { TrackTile } from '@/components/ui/TrackTile'
import { PROBLEMS } from '@/content/problems'
import { groupSectionsForDisplay } from '@/content/section-display'
import { TRACKS, curriculumStats, getContentReadyTopics, getSectionsByTrack } from '@/content/taxonomy'
import type { TopicMeta, TrackId } from '@/domain/types'

const SHEETS = [
  { to: '/print/graph-core', label: 'Core graph algorithms (25 — memorize with commented Java)' },
  { to: '/print/graph-algorithms', label: 'All graph algorithm topics (full curriculum — Java/C++)' },
  { to: '/print/graphs', label: 'Graphs handbook (full A8 curriculum notes)' },
  { to: '/print/curriculum-index', label: 'Complete curriculum index (Tracks A–E)' },
  { to: '/print/curriculum-outline', label: 'Compact topics and subtopics outline' },
  { to: '/print/dsa-sheet', label: `DSA problem checklist (${PROBLEMS.length} — NeetCode 250 + CSES)` },
  { to: '/print/revision', label: 'Revision sheet (Tier 1 needing attention)' },
  { to: '/print/preview?sheet=interview&round=backend', label: 'Backend interview quick revision' },
]

/** Rows drawn at once while searching; the full list stays reachable by module. */
const SEARCH_LIMIT = 100

type Module = { id: string; title: string; topics: TopicMeta[] }

function buildModules(track: TrackId, ready: TopicMeta[]): Module[] {
  const bySection = new Map<string, TopicMeta[]>()
  for (const t of ready) {
    if (t.track !== track) continue
    const list = bySection.get(t.sectionId) ?? []
    list.push(t)
    bySection.set(t.sectionId, list)
  }
  return groupSectionsForDisplay(getSectionsByTrack(track))
    .map((g) => ({ id: g.id, title: g.title, topics: g.sections.flatMap((s) => bySection.get(s.id) ?? []) }))
    .filter((m) => m.topics.length > 0)
}

function TopicRow({ topic }: { topic: TopicMeta }) {
  return (
    <li className="flex flex-wrap items-center gap-x-5 gap-y-1 px-4 py-2 text-sm hover:bg-[var(--bg-sunken)] md:pl-11 md:pr-5">
      <span className="min-w-0 flex-1 basis-56 text-[var(--text)]">{topic.title}</span>
      <span className="flex flex-wrap gap-x-4 gap-y-1 text-[13px]">
        <Link className="ui-link" to={`/print/preview?topic=${topic.id}`}>
          Preview full
        </Link>
        <Link className="ui-link" to={`/print/preview?topic=${topic.id}&mode=quick`}>
          Preview quick revision
        </Link>
        <Link className="ui-link" to={`/print/topic/${topic.id}`}>
          Print route
        </Link>
      </span>
    </li>
  )
}

export function PrintCenterPage() {
  const ready = useMemo(() => getContentReadyTopics(), [])
  const stats = curriculumStats()
  const [query, setQuery] = useState('')
  const [track, setTrack] = useState<TrackId>('A')
  const [open, setOpen] = useState<string | null>(null)

  const modules = useMemo(() => buildModules(track, ready), [track, ready])
  const q = query.trim().toLowerCase()
  const hits = useMemo(() => (q ? ready.filter((t) => t.title.toLowerCase().includes(q)) : []), [q, ready])

  return (
    <div className="ui-page max-w-5xl space-y-10">
      <PageHeader title="Print Center">
        A4 handbook output. Use Print Preview to choose Full vs Quick and what to include.
        <span className="mt-1 block text-[13px] text-[var(--text-faint)]">
          {ready.length} deep topics printable · {stats.total} total in curriculum (stubs until notes land)
        </span>
      </PageHeader>

      <section>
        <h2 className="ui-heading mb-3">Sheets</h2>
        <ul className="ui-card grid overflow-hidden p-2 md:grid-cols-2">
          {SHEETS.map((s) => (
            <li key={s.to}>
              <Link
                to={s.to}
                className="flex h-full items-start gap-3 rounded-lg px-3 py-2.5 text-sm text-[var(--text)] hover:bg-[var(--bg-sunken)] hover:text-[var(--accent)]"
              >
                <Icon name="print" size={17} className="mt-0.5 text-[var(--text-faint)]" />
                {s.label}
              </Link>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2 className="ui-heading mb-3">Individual topics (notes ready)</h2>
        <div className="mb-3 flex flex-wrap items-center gap-3">
          <div className="relative min-w-[14rem] flex-1">
            <Icon
              name="search"
              size={16}
              className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[var(--text-faint)]"
            />
            <input
              type="search"
              className="ui-field w-full pl-9"
              placeholder="Find a topic to print…"
              aria-label="Find a topic to print"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </div>
          {!q && (
            <div className="ui-seg" role="group" aria-label="Track">
              {TRACKS.map((t) => (
                <button
                  key={t.id}
                  type="button"
                  title={t.name}
                  aria-label={t.name}
                  aria-pressed={track === t.id}
                  onClick={() => {
                    setTrack(t.id)
                    setOpen(null)
                  }}
                >
                  {t.id}
                </button>
              ))}
            </div>
          )}
        </div>

        {q ? (
          hits.length === 0 ? (
            <p className="ui-empty">No printable topic matches “{query.trim()}”.</p>
          ) : (
            <>
              <ul className="ui-card ui-rows overflow-hidden">
                {hits.slice(0, SEARCH_LIMIT).map((t) => (
                  <TopicRow key={t.id} topic={t} />
                ))}
              </ul>
              {hits.length > SEARCH_LIMIT && (
                <p className="mt-3 text-[13px] text-[var(--text-muted)]">
                  Showing the first {SEARCH_LIMIT} of {hits.length} matches. Type more to narrow them down.
                </p>
              )}
            </>
          )
        ) : (
          <div className="ui-card overflow-hidden">
            <div className="flex items-center gap-3 border-b border-[var(--border)] px-4 py-3">
              <TrackTile id={track} size={24} />
              <h3 className="text-sm font-semibold text-[var(--heading)]">{TRACKS.find((t) => t.id === track)?.name}</h3>
            </div>
            <ul className="ui-rows">
              {modules.map((m) => {
                const isOpen = open === m.id
                return (
                  <li key={m.id}>
                    <button
                      type="button"
                      aria-expanded={isOpen}
                      onClick={() => setOpen(isOpen ? null : m.id)}
                      className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm hover:bg-[var(--bg-sunken)]"
                    >
                      <Chevron open={isOpen} size={15} />
                      <span className="min-w-0 flex-1 font-medium text-[var(--heading)]">
                        <span className="mr-2 tabular-nums text-[var(--text-faint)]">{m.id}</span>
                        {m.title}
                      </span>
                      <span className="text-[13px] tabular-nums text-[var(--text-faint)]">{m.topics.length} topics</span>
                    </button>
                    {isOpen && (
                      <ul className="border-t border-[var(--border)] py-1">
                        {m.topics.map((t) => (
                          <TopicRow key={t.id} topic={t} />
                        ))}
                      </ul>
                    )}
                  </li>
                )
              })}
            </ul>
          </div>
        )}
      </section>
    </div>
  )
}
