import { useEffect, useMemo, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getTopicMeta } from '@/content/taxonomy'
import { hasLesson } from '@/content/lessons'
import { hasProblemPage } from '@/content/problem-pages'
import {
  PROBLEMS,
  PROBLEMS_IN_ROADMAP_ORDER,
  ROADMAP,
  ROADMAP_LEVELS,
  ROADMAP_TOPICS,
  filterProblems,
  getRoadmapTopic,
  type RoadmapLevel,
  type RoadmapTier,
} from '@/content/problems'
import { DsaFilterBar } from '@/components/dsa/DsaFilterBar'
import { RoadmapTopicNav, roadmapTopicAnchor } from '@/components/dsa/RoadmapTopicNav'
import { DsaStatusBadge, DsaStatusIcon, PriorityBadge } from '@/components/ui/Badge'
import { Icon } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { ProgressBar } from '@/components/ui/Progress'
import type { DsaListFilters, DsaProblem, DsaStatus } from '@/domain/types'
import { useDsaListView } from '@/hooks/useDsaListView'
import { DEFAULT_DSA_FILTERS } from '@/lib/import-export'
import { useUserStore } from '@/stores/user-store'

const SOLVED = new Set<DsaStatus>(['solved_independently', 'solved_with_hint', 'mastered'])

const LEVEL_LABEL = Object.fromEntries(ROADMAP_LEVELS.map((l) => [l.id, l.label])) as Record<RoadmapLevel, string>
const LEVEL_COLOR: Record<RoadmapLevel, string> = {
  beginner: 'text-[var(--success)]',
  easy: 'text-[var(--success)]',
  medium: 'text-[var(--warning)]',
  hard: 'text-[var(--danger)]',
  'very-hard': 'text-[var(--danger)]',
}
const TIER_LABEL: Record<RoadmapTier, string> = { core: 'Core', challenge: 'Challenge' }

/** Roadmap level with the score; the source's own difficulty goes in the tooltip. */
function LevelTag({ problem }: { problem: DsaProblem }) {
  const entry = ROADMAP[problem.id]
  if (!entry) return <span className="text-xs text-[var(--text-faint)]">—</span>
  const source = problem.difficulty === 'unknown' ? '' : `LeetCode ${problem.difficulty}; `
  return (
    <span className={`whitespace-nowrap text-[13px] ${LEVEL_COLOR[entry.level]}`} title={`${source}${entry.basis}`}>
      {LEVEL_LABEL[entry.level]} <span className="tabular-nums text-[var(--text-faint)]">{entry.score.toFixed(1)}</span>
    </span>
  )
}

/** Marks problems that have a written interview walkthrough on their page. */
function WalkthroughMark() {
  return (
    <span className="ml-2 inline-flex items-center gap-1 whitespace-nowrap align-middle text-xs font-medium text-[var(--accent)]">
      <Icon name="book" size={13} />
      walkthrough
    </span>
  )
}

function formatCategory(slug: string) {
  return slug.replace(/-/g, ' ')
}

export function DsaExplorerPage() {
  const [params] = useSearchParams()
  const topic = params.get('topic') ?? ''
  // Each topic list keeps its own filters and scroll position.
  return <DsaExplorer key={topic} topic={topic} />
}

function DsaExplorer({ topic }: { topic: string }) {
  const problemsState = useUserStore((s) => s.problems)
  const [, setParams] = useSearchParams()
  const topicMeta = topic ? getTopicMeta(topic) : undefined
  const [filters, setFilters] = useState<DsaListFilters>(
    () => useUserStore.getState().dsaListViews[topic]?.filters ?? DEFAULT_DSA_FILTERS,
  )
  const update = (patch: Partial<DsaListFilters>) => setFilters((f) => ({ ...f, ...patch }))
  const {
    grouped,
    source,
    roadmapTopic,
    level,
    coreOnly,
    status,
    query,
    unsolved,
    needsRevision,
    solvedIndependently,
    solvedWithHints,
  } = filters
  useDsaListView(topic, filters)

  const filtered = useMemo(
    () =>
      filterProblems(
        PROBLEMS_IN_ROADMAP_ORDER,
        {
          source: source || undefined,
          status: status || undefined,
          query,
          unsolved: unsolved || undefined,
          needsRevision: needsRevision || undefined,
          solvedIndependently: solvedIndependently || undefined,
          solvedWithHints: solvedWithHints || undefined,
        },
        problemsState,
      ).filter((p) => {
        if (topic && p.primaryTopic !== topic) return false
        const entry = ROADMAP[p.id]
        if (roadmapTopic && entry?.topicId !== roadmapTopic) return false
        if (level && entry?.level !== level) return false
        if (coreOnly && entry?.tier !== 'core') return false
        return true
      }),
    [
      topic,
      source,
      roadmapTopic,
      level,
      coreOnly,
      status,
      query,
      unsolved,
      needsRevision,
      solvedIndependently,
      solvedWithHints,
      problemsState,
    ],
  )

  // Problems are in roadmap order, so a topic starts at its first problem.
  const topicStarts = useMemo(() => {
    const starts = new Map<string, string>()
    for (const p of filtered) {
      const id = ROADMAP[p.id]?.topicId
      if (id && !starts.has(id)) starts.set(id, p.id)
    }
    return starts
  }, [filtered])
  const shownTopics = useMemo(() => ROADMAP_TOPICS.filter((t) => topicStarts.has(t.id)), [topicStarts])

  // The bar stays in view while scrolling, so a filter can change far down the list: show the new
  // results from their start.
  const listRef = useRef<HTMLDivElement>(null)
  const shownFilters = useRef(filters)
  useEffect(() => {
    if (shownFilters.current === filters) return
    shownFilters.current = filters
    const root = document.getElementById('main-scroll')
    const list = listRef.current
    if (root && list && list.getBoundingClientRect().top < root.getBoundingClientRect().top) list.scrollIntoView?.({ block: 'start' })
  }, [filters])

  const solved = PROBLEMS.filter((p) => {
    const s = problemsState[p.id]?.status
    return s === 'solved_independently' || s === 'solved_with_hint' || s === 'mastered'
  }).length

  const ncTotal = PROBLEMS.filter((p) => p.source === 'neetcode250').length
  const csesTotal = PROBLEMS.filter((p) => p.source === 'cses').length

  return (
    <div className="ui-page flex max-w-[84rem] gap-10">
    <div className="min-w-0 flex-1 space-y-5">
      <PageHeader
        title="DSA Problems"
        actions={
          <div className="w-60">
            <ProgressBar label={`${solved} of ${PROBLEMS.length} solved`} value={Math.round((solved / PROBLEMS.length) * 100)} />
          </div>
        }
      >
        {ncTotal} NeetCode and {csesTotal} CSES problems in {ROADMAP_TOPICS.length} topics, easiest first.
      </PageHeader>

      {topic && (
        <div className="flex flex-wrap items-center gap-2 rounded-lg bg-[var(--accent-soft)] px-4 py-2.5 text-sm">
          <span className="text-[var(--text-muted)]">Problems for</span>
          <Link className="cd-link font-medium" to={`/topics/${topic}`}>
            {topicMeta?.title ?? topic}
          </Link>
          <button type="button" className="ml-auto inline-flex items-center gap-1 text-[13px] font-medium text-[var(--accent)] hover:underline" onClick={() => setParams({})}>
            Show all problems
            <Icon name="close" size={14} />
          </button>
        </div>
      )}

      <DsaFilterBar filters={filters} onChange={update} count={filtered.length} topics={shownTopics} />

      <div ref={listRef} className="!mt-2 scroll-mt-[4.5rem]">
      {grouped ? (
        <GroupedProblems problems={filtered} problemsState={problemsState} />
      ) : (
      <div className="ui-card cd-scroll overflow-x-auto">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-[var(--border)] bg-[var(--bg-sunken)] text-xs text-[var(--text-faint)] [&_th]:font-semibold">
            <tr>
              <th className="px-3 py-2">#</th>
              <th className="px-3 py-2">Problem</th>
              <th className="px-3 py-2">Source</th>
              <th className="px-3 py-2">Roadmap topic</th>
              <th className="px-3 py-2">Level</th>
              <th className="px-3 py-2">Learn</th>
              <th className="px-3 py-2">Priority</th>
              <th className="px-3 py-2">Status</th>
            </tr>
          </thead>
          <tbody>
            {filtered.map((p) => {
              const st = (problemsState[p.id]?.status ?? 'not_attempted') as DsaStatus
              return (
                <tr
                  key={p.id}
                  id={topicStarts.get(ROADMAP[p.id]?.topicId ?? '') === p.id ? roadmapTopicAnchor(ROADMAP[p.id].topicId) : undefined}
                  data-problem-id={p.id}
                  className="scroll-mt-[4.5rem] border-t border-[var(--border)] first:border-t-0 hover:bg-[var(--bg-sunken)]">
                  <td className="px-3 py-2 tabular-nums text-[var(--text-faint)]">{ROADMAP[p.id]?.order ?? '—'}</td>
                  <td className="px-3 py-2">
                    <Link className="font-medium text-[var(--heading)] hover:text-[var(--accent)]" to={`/dsa/${p.id}`}>
                      {p.name}
                    </Link>
                    {hasProblemPage(p.id) && <WalkthroughMark />}
                  </td>
                  <td className="px-3 py-2 text-[var(--text-muted)]">{p.source === 'cses' ? 'CSES' : 'NeetCode'}</td>
                  <td className="px-3 py-2 text-[var(--text-muted)]">
                    {getRoadmapTopic(ROADMAP[p.id]?.topicId ?? '')?.title ?? '—'}
                    {ROADMAP[p.id] && (
                      <span className="block text-xs text-[var(--text-faint)]">
                        {TIER_LABEL[ROADMAP[p.id].tier]} · {ROADMAP[p.id].group}
                      </span>
                    )}
                  </td>
                  <td className="px-3 py-2">
                    <LevelTag problem={p} />
                  </td>
                  <td className="px-3 py-2 text-[var(--text-muted)]">
                    <LearnLink topicId={p.primaryTopic} fallback={formatCategory(p.category)} />
                  </td>
                  <td className="px-3 py-2">
                    <PriorityBadge priority={p.priority} />
                  </td>
                  <td className="px-3 py-2">
                    <DsaStatusBadge status={st} />
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      )}
      </div>
    </div>
      {shownTopics.length > 1 && (
        <aside className="print-hidden hidden w-[var(--rail-width)] shrink-0 xl:block" data-screen-only aria-label="Topic navigation">
          <div className="cd-scroll sticky top-6 max-h-[calc(100vh-6rem)] overflow-y-auto pb-8 pr-1">
            <RoadmapTopicNav topics={shownTopics} title="Topics" />
          </div>
        </aside>
      )}
    </div>
  )
}

function LearnLink({ topicId, fallback }: { topicId: string; fallback: string }) {
  const meta = getTopicMeta(topicId)
  if (!meta) return <span className="capitalize">{fallback}</span>
  return (
    <Link to={`/topics/${meta.id}`} className="hover:text-[var(--accent)]">
      {meta.title}
      {hasLesson(meta.id) && <span className="ml-1.5 text-xs font-medium text-[var(--accent)]">lesson</span>}
    </Link>
  )
}

type TopicBlock = {
  topicId: string
  tiers: { tier: RoadmapTier; groups: { name: string; problems: DsaProblem[] }[] }[]
  problems: DsaProblem[]
}

/** Problems arrive in roadmap order, so consecutive runs share a topic, tier and group. */
function toBlocks(problems: DsaProblem[]): TopicBlock[] {
  const blocks: TopicBlock[] = []
  for (const p of problems) {
    const entry = ROADMAP[p.id]
    if (!entry) continue
    let block = blocks[blocks.length - 1]
    if (!block || block.topicId !== entry.topicId) {
      block = { topicId: entry.topicId, tiers: [], problems: [] }
      blocks.push(block)
    }
    block.problems.push(p)
    let tier = block.tiers[block.tiers.length - 1]
    if (!tier || tier.tier !== entry.tier) {
      tier = { tier: entry.tier, groups: [] }
      block.tiers.push(tier)
    }
    let group = tier.groups[tier.groups.length - 1]
    if (!group || group.name !== entry.group) {
      group = { name: entry.group, problems: [] }
      tier.groups.push(group)
    }
    group.problems.push(p)
  }
  return blocks
}

/**
 * The curriculum lesson behind a roadmap topic: the lesson that at least 60% of the topic's
 * problems point to, if it is written. Mixed topics get no link rather than a misleading one.
 */
function mainLesson(problems: DsaProblem[]) {
  const counts = new Map<string, number>()
  for (const p of problems) counts.set(p.primaryTopic, (counts.get(p.primaryTopic) ?? 0) + 1)
  const [best] = [...counts.entries()].sort((a, b) => b[1] - a[1])
  if (!best || best[1] < problems.length * 0.6) return undefined
  const meta = getTopicMeta(best[0])
  return meta && hasLesson(meta.id) ? meta : undefined
}

function GroupedProblems({
  problems,
  problemsState,
}: {
  problems: DsaProblem[]
  problemsState: Record<string, { status: DsaStatus } | undefined>
}) {
  const blocks = useMemo(() => toBlocks(problems), [problems])

  if (blocks.length === 0) return <p className="ui-empty">No problems match these filters.</p>

  return (
    <div className="space-y-4">
      {blocks.map((block) => {
        const topic = getRoadmapTopic(block.topicId)
        const lesson = mainLesson(block.problems)
        const solved = block.problems.filter((p) => SOLVED.has(problemsState[p.id]?.status ?? 'not_attempted')).length
        return (
          <section key={block.topicId} id={roadmapTopicAnchor(block.topicId)} className="ui-card scroll-mt-[4.5rem] overflow-hidden">
            <header className="border-b border-[var(--border)] px-4 py-3.5 md:px-5">
              <div className="flex items-baseline justify-between gap-4">
                <h2 className="ui-heading">
                  <span className="tabular-nums text-[var(--text-faint)]">{topic?.order}.</span> {topic?.title ?? block.topicId}
                </h2>
                <span className="shrink-0 text-[13px] tabular-nums text-[var(--text-faint)]">
                  {solved}/{block.problems.length} solved
                </span>
              </div>
              <div className="mt-1 flex flex-wrap items-baseline gap-x-4 gap-y-1 text-[13px]">
                {topic?.focus && <p className="text-[var(--text-muted)]">{topic.focus}</p>}
                {lesson && (
                  <Link to={`/topics/${lesson.id}`} className="ui-link inline-flex items-center gap-1">
                    Lesson: {lesson.title}
                    <Icon name="arrow" size={14} />
                  </Link>
                )}
              </div>
            </header>
            {block.tiers.map((tier) => (
              <div key={tier.tier}>
                <div className={`border-b border-[var(--border)] bg-[var(--bg-sunken)] px-4 py-1.5 text-[13px] font-semibold text-[var(--text)] md:px-5 ${tier.tier === 'challenge' ? 'border-t' : ''}`}>
                  {TIER_LABEL[tier.tier]}
                  {tier.tier === 'challenge' && <span className="ml-2 font-normal text-[var(--text-faint)]">harder problems for a second pass</span>}
                </div>
                {tier.groups.map((group) => (
                  <div key={group.name}>
                    <h3 className="ui-label px-4 pb-1 pt-4 md:px-5">{group.name}</h3>
                    <ul className="pb-1.5">
                      {group.problems.map((p) => {
                        const st = (problemsState[p.id]?.status ?? 'not_attempted') as DsaStatus
                        return (
                          <li key={p.id} data-problem-id={p.id} className="relative flex items-center gap-3 px-4 py-2 text-sm transition-colors hover:bg-[var(--bg-sunken)] md:px-5">
                            <DsaStatusIcon status={st} />
                            <span className="flex min-w-0 flex-1 flex-wrap items-center gap-x-4 gap-y-0.5">
                              {/* The link covers the whole row. */}
                              <Link
                                className="min-w-0 flex-1 basis-52 font-medium text-[var(--text)] after:absolute after:inset-0 hover:text-[var(--accent)]"
                                to={`/dsa/${p.id}`}
                              >
                                {p.name}
                                {hasProblemPage(p.id) && <WalkthroughMark />}
                              </Link>
                              <span className="flex items-center gap-x-4 max-sm:w-full">
                                {st !== 'not_attempted' && <DsaStatusBadge status={st} />}
                                <span className="text-[13px] text-[var(--text-faint)] sm:w-16">{p.source === 'cses' ? 'CSES' : 'NeetCode'}</span>
                                <span className="relative sm:w-24">
                                  <LevelTag problem={p} />
                                </span>
                              </span>
                            </span>
                          </li>
                        )
                      })}
                    </ul>
                  </div>
                ))}
              </div>
            ))}
          </section>
        )
      })}
    </div>
  )
}
