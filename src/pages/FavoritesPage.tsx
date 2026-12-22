import { useState } from 'react'
import { Link } from 'react-router-dom'
import { getProblem } from '@/content/problems'
import { TRACKS } from '@/content/taxonomy'
import { lessonInfo } from '@/content/lessons'
import { resolveTopicMeta } from '@/domain/user-content'
import { getTopicProgress } from '@/domain/progress-selectors'
import { StatusBadge, DsaStatusBadge } from '@/components/ui/Badge'
import { Icon } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { TrackTile } from '@/components/ui/TrackTile'
import { useUserStore } from '@/stores/user-store'
import type { DsaProblem, TopicMeta } from '@/domain/types'

export function FavoritesPage() {
  const bookmarks = useUserStore((s) => s.bookmarks)
  const toggleBookmark = useUserStore((s) => s.toggleBookmark)
  const state = useUserStore()
  const [query, setQuery] = useState('')

  const topics: TopicMeta[] = []
  const problems: DsaProblem[] = []
  const unknown: string[] = []
  for (const id of bookmarks) {
    const t = resolveTopicMeta(state, id)
    const p = getProblem(id)
    if (t) topics.push(t)
    else if (p) problems.push(p)
    else unknown.push(id)
  }
  const q = query.trim().toLowerCase()
  const matches = (s: string) => !q || s.toLowerCase().includes(q)

  const remove = (id: string) => (
    <button
      type="button"
      onClick={() => toggleBookmark(id)}
      className="ui-icon-btn hover:!text-[var(--danger)]"
      aria-label="Remove bookmark"
      title="Remove bookmark"
    >
      <Icon name="close" size={16} />
    </button>
  )

  return (
    <div className="ui-page max-w-4xl space-y-8">
      <PageHeader title="Favorites">
        Lessons and problems you bookmarked, grouped by track. Use the bookmark icon at the top of any lesson or problem
        to add it here.
      </PageHeader>

      {bookmarks.length === 0 ? (
        <div className="ui-empty">
          No bookmarks yet. Open a lesson and select the bookmark icon next to the view tabs.
        </div>
      ) : (
        <>
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={`Filter ${bookmarks.length} bookmarks…`}
            className="ui-field w-full"
            aria-label="Filter bookmarks"
          />

          {TRACKS.map((track) => {
            const list = topics.filter((t) => t.track === track.id && matches(t.title))
            if (list.length === 0) return null
            return (
              <section key={track.id}>
                <h2 className="ui-heading mb-3 flex items-center gap-2.5">
                  <TrackTile id={track.id} size={24} />
                  {track.name}
                </h2>
                <ul className="ui-card ui-rows">
                  {list.map((t) => {
                    const info = lessonInfo(t.id)
                    return (
                      <li key={t.id} className="flex items-start gap-3 py-3 pl-5 pr-3">
                        <div className="min-w-0 flex-1">
                          <Link to={`/topics/${t.id}`} className="font-medium text-[var(--heading)] hover:text-[var(--accent)]">
                            {t.title}
                          </Link>
                          <div className="text-xs text-[var(--text-faint)]">
                            {t.sectionId} · {t.sectionTitle}
                            {t.id.startsWith('custom-') ? ' · custom topic' : ''}
                            {info?.minutes ? ` · ~${info.minutes} min` : ''}
                          </div>
                          {info?.summary && !t.parentTopicId && (
                            <p className="mt-1 line-clamp-2 text-[13px] text-[var(--text-muted)]">{info.summary}</p>
                          )}
                        </div>
                        <StatusBadge status={getTopicProgress(state, t.id).status} />
                        {remove(t.id)}
                      </li>
                    )
                  })}
                </ul>
              </section>
            )
          })}

          {problems.filter((p) => matches(p.name)).length > 0 && (
            <section>
              <h2 className="ui-heading mb-3">Problems</h2>
              <ul className="ui-card ui-rows">
                {problems
                  .filter((p) => matches(p.name))
                  .map((p) => (
                    <li key={p.id} className="flex items-center gap-3 py-2 pl-5 pr-3">
                      <Link to={`/dsa/${p.id}`} className="min-w-0 flex-1 font-medium text-[var(--heading)] hover:text-[var(--accent)]">
                        {p.name}
                      </Link>
                      <span className="text-xs text-[var(--text-faint)]">{p.source === 'cses' ? 'CSES' : 'NeetCode'}</span>
                      <DsaStatusBadge status={state.problems[p.id]?.status ?? 'not_attempted'} />
                      {remove(p.id)}
                    </li>
                  ))}
              </ul>
            </section>
          )}

          {unknown.length > 0 && (
            <p className="text-xs text-[var(--text-faint)]">
              {unknown.length} bookmark(s) point to items that no longer exist: {unknown.join(', ')}
            </p>
          )}
        </>
      )}
    </div>
  )
}
