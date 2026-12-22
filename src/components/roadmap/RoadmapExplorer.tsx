import { useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  curriculumStats,
  getTopicMeta,
  SECTIONS,
  TRACKS,
} from '@/content/taxonomy'
import {
  groupSectionsForDisplay,
  topicsInDisplaySection,
} from '@/content/section-display'
import { filterTopics, getTopicProgress } from '@/domain/progress-selectors'
import {
  ROADMAP_PHASES,
  phaseForMonth,
  topicsForPhase,
  type RoadmapPhase,
} from '@/domain/roadmap'
import { buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { TrackTile } from '@/components/ui/TrackTile'
import {
  Badge,
  ExecutionPriorityBadge,
  PriorityBadge,
  StatusBadge,
  StudyStatusIcon,
  TierDot,
} from '@/components/ui/Badge'
import type {
  ExecutionPriority,
  Priority,
  StudyStatus,
  TopicMeta,
  TrackId,
} from '@/domain/types'
import { useUserStore } from '@/stores/user-store'

const COMPLETED: StudyStatus[] = ['first_pass', 'interview_ready']

export function RoadmapExplorer() {
  const state = useUserStore()
  const [month, setMonth] = useState<number | ''>('')
  const [track, setTrack] = useState<TrackId | ''>('')
  const [knowledgeTier, setKnowledgeTier] = useState<Priority | ''>('')
  const [executionPriority, setExecutionPriority] =
    useState<ExecutionPriority | ''>('')
  const [status, setStatus] = useState<StudyStatus | ''>('')

  const topics = useMemo(
    () =>
      filterTopics({
        track: track === '' ? undefined : track,
        priority: knowledgeTier === '' ? undefined : knowledgeTier,
        executionPriority:
          executionPriority === '' ? undefined : executionPriority,
        status: status === '' ? undefined : status,
        state,
      }),
    [track, knowledgeTier, executionPriority, status, state],
  )

  const phases = useMemo<RoadmapPhase[]>(() => {
    if (month === '') return ROADMAP_PHASES
    const parent = phaseForMonth(month)
    return [
      {
        ...parent,
        startMonth: month,
        endMonth: month,
        title: `Month ${month} · ${parent.title}`,
      },
    ]
  }, [month])

  const filtersActive =
    month !== '' ||
    track !== '' ||
    knowledgeTier !== '' ||
    executionPriority !== '' ||
    status !== ''

  const classifiedCount = topics.filter(
    (topic) => topic.curriculumLevel === 'classified-item',
  ).length
  const nestedCount = topics.length - classifiedCount
  const completedCount = topics.filter((topic) =>
    COMPLETED.includes(getTopicProgress(state, topic.id).status),
  ).length
  const catalog = curriculumStats()
  const p0Remaining = topics.filter(
    (topic) =>
      topic.curriculumLevel === 'classified-item' &&
      topic.executionPriority === 'p0' &&
      !COMPLETED.includes(getTopicProgress(state, topic.id).status),
  ).length

  function resetFilters() {
    setMonth('')
    setTrack('')
    setKnowledgeTier('')
    setExecutionPriority('')
    setStatus('')
  }

  return (
    <section className="space-y-4">
      <div>
        <h2 className="ui-heading">12-month plan</h2>
        <p className="ui-lead mt-1">
          {catalog.sections} sections · {catalog.total} classified ·{' '}
          {catalog.nestedConcepts} nested. Filter by month, track, knowledge
          tier, execution priority, or status — then open a phase to browse the
          full syllabus.
        </p>
      </div>

      <div className="ui-card grid grid-cols-2 gap-y-4 px-5 py-4 lg:grid-cols-4">
        <PlanStat label="Classified (filtered)" value={classifiedCount} />
        <PlanStat label="Nested (filtered)" value={nestedCount} />
        <PlanStat
          label="Completed (filtered)"
          value={`${completedCount}/${topics.length}`}
        />
        <PlanStat label="P0 remaining" value={p0Remaining} />
      </div>

      <div
        className="print-hidden flex flex-wrap items-center gap-2"
        data-screen-only
      >
        <select
          className="ui-field max-sm:w-full"
          value={month}
          onChange={(event) =>
            setMonth(event.target.value === '' ? '' : Number(event.target.value))
          }
          aria-label="Roadmap month"
        >
          <option value="">All months</option>
          {Array.from({ length: 12 }, (_, index) => index + 1).map((value) => (
            <option key={value} value={value}>
              Month {value}
            </option>
          ))}
        </select>
        <select
          className="ui-field max-sm:w-full"
          value={track}
          onChange={(event) => setTrack(event.target.value as TrackId | '')}
          aria-label="Roadmap track"
        >
          <option value="">All tracks</option>
          {TRACKS.map((item) => (
            <option key={item.id} value={item.id}>
              Track {item.id} — {item.shortName}
            </option>
          ))}
        </select>
        <select
          className="ui-field max-sm:w-full"
          value={knowledgeTier}
          onChange={(event) =>
            setKnowledgeTier(event.target.value as Priority | '')
          }
          aria-label="Knowledge importance"
        >
          <option value="">All knowledge tiers</option>
          <option value="tier1">Tier 1 · Must know deeply</option>
          <option value="tier2">Tier 2 · Working knowledge</option>
          <option value="tier3">Tier 3 · Learn later</option>
        </select>
        <select
          className="ui-field max-sm:w-full"
          value={executionPriority}
          onChange={(event) =>
            setExecutionPriority(
              event.target.value as ExecutionPriority | '',
            )
          }
          aria-label="Job-switch execution priority"
        >
          <option value="">All execution priorities</option>
          <option value="p0">P0 · Do now</option>
          <option value="p1">P1 · Do next</option>
          <option value="p2">P2 · Depth / polish</option>
          <option value="later">Later · Defer</option>
        </select>
        <select
          className="ui-field max-sm:w-full"
          value={status}
          onChange={(event) =>
            setStatus(event.target.value as StudyStatus | '')
          }
          aria-label="Study status"
        >
          <option value="">All statuses</option>
          <option value="not_started">Not Started</option>
          <option value="learning">Learning</option>
          <option value="first_pass">First Pass</option>
          <option value="interview_ready">Interview Ready</option>
          <option value="needs_revision">Needs Revision</option>
        </select>
        {filtersActive && (
          <button
            type="button"
            className={buttonClass({ variant: 'ghost' })}
            onClick={resetFilters}
          >
            Reset filters
          </button>
        )}
      </div>

      <div className="space-y-4">
        {phases.map((phase) => {
          const phaseTopics = topicsForPhase(topics, phase)
          return (
            <PhaseTree
              key={`${phase.id}-${phase.startMonth}-${phase.endMonth}`}
              phase={phase}
              topics={phaseTopics}
              state={state}
              defaultOpen={phase.id === 1 || filtersActive}
              filtersActive={filtersActive}
            />
          )
        })}
      </div>
    </section>
  )
}

function PlanStat({
  label,
  value,
}: {
  label: string
  value: string | number
}) {
  return (
    <div>
      <div className="text-xl font-semibold tabular-nums tracking-tight text-[var(--heading)]">{value}</div>
      <div className="text-[13px] text-[var(--text-muted)]">{label}</div>
    </div>
  )
}

function SectionCountStrip({
  done,
  total,
  byTier,
  nested,
}: {
  done: number
  total: number
  byTier: { tier1: number; tier2: number; tier3: number }
  nested: number
}) {
  return (
    <div className="flex shrink-0 flex-wrap items-center gap-x-3 text-xs tabular-nums text-[var(--text-faint)]">
      <span className="whitespace-nowrap md:order-last md:w-20 md:text-right">
        {done}/{total} done
      </span>
      {nested > 0 && <span className="whitespace-nowrap max-sm:hidden">{nested} nested</span>}
      {(['tier1', 'tier2', 'tier3'] as const).map((tier, i) => (
        <span key={tier} className="inline-flex items-center gap-1.5 whitespace-nowrap max-md:hidden md:w-8" title={`Tier ${i + 1} topics`}>
          <TierDot priority={tier} />
          {byTier[tier]}
        </span>
      ))}
    </div>
  )
}

function PhaseTree({
  phase,
  topics,
  state,
  defaultOpen,
  filtersActive,
}: {
  phase: RoadmapPhase
  topics: TopicMeta[]
  state: ReturnType<typeof useUserStore.getState>
  defaultOpen: boolean
  filtersActive: boolean
}) {
  const classified = topics.filter(
    (topic) => topic.curriculumLevel === 'classified-item',
  ).length
  const completed = topics.filter((topic) =>
    COMPLETED.includes(getTopicProgress(state, topic.id).status),
  ).length
  const monthLabel =
    phase.startMonth === phase.endMonth
      ? `Month ${phase.startMonth}`
      : `Months ${phase.startMonth}–${phase.endMonth}`
  const activeTracks = TRACKS.filter((track) =>
    topics.some((topic) => topic.track === track.id),
  )

  return (
    <details
      open={defaultOpen}
      className="ui-card group/phase"
    >
      <summary className="ui-summary flex gap-3 rounded-xl p-4 hover:bg-[var(--bg-sunken)] md:p-5">
        <Icon name="chevron" size={16} className="mt-1 text-[var(--text-faint)] transition-transform group-open/phase:rotate-90" />
        <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <p className="text-[13px] font-medium text-[var(--text-faint)]">
              Phase {phase.id} · {monthLabel}
            </p>
            <h3 className="mt-0.5 font-semibold text-[var(--heading)]">{phase.title}</h3>
            <p className="mt-1 text-sm text-[var(--text-muted)]">
              {phase.focus}
            </p>
          </div>
          <div className="text-[13px] text-[var(--text-faint)] sm:text-right">
            <div>{classified} classified items</div>
            <div>
              {completed}/{topics.length} concepts completed
            </div>
          </div>
        </div>
        <p className="mt-2 text-[13px] text-[var(--text-muted)]">
          <strong className="text-[var(--text)]">Outcome:</strong>{' '}
          {phase.outcome}
        </p>
        </div>
      </summary>

      <div className="space-y-2 border-t border-[var(--border)] p-3 md:p-4">
        {topics.length === 0 ? (
          <p className="text-sm text-[var(--text-faint)]">
            No items match the active filters.
          </p>
        ) : (
          activeTracks.map((track) => {
            const trackTopics = topics.filter(
              (topic) => topic.track === track.id,
            )
            return (
              <details
                key={track.id}
                open={filtersActive}
                className="group/track rounded-lg border border-[var(--border)]"
              >
                <summary className="ui-summary flex items-center gap-2.5 rounded-lg px-3 py-2.5 hover:bg-[var(--bg-sunken)]">
                  <Icon name="chevron" size={14} className="text-[var(--text-faint)] transition-transform group-open/track:rotate-90" />
                  <span className="flex flex-wrap items-center gap-2">
                    <TrackTile id={track.id} />
                    <strong className="text-sm font-semibold text-[var(--heading)]">
                      Track {track.id} — {track.shortName}
                    </strong>
                    <span className="text-xs text-[var(--text-faint)]">
                      {
                        trackTopics.filter(
                          (topic) =>
                            topic.curriculumLevel === 'classified-item',
                        ).length
                      }{' '}
                      items · {trackTopics.length} concepts
                    </span>
                  </span>
                </summary>
                <div className="space-y-1 border-t border-[var(--border)] p-2">
                  {groupSectionsForDisplay(sectionsForTopics(trackTopics)).map(
                    (group) => {
                      const sectionTopics = topicsInDisplaySection(
                        trackTopics,
                        group,
                      )
                      return (
                        <SectionTree
                          key={group.id}
                          sectionId={group.id}
                          sectionTitle={group.title}
                          topics={sectionTopics}
                          subsections={
                            group.sections.length > 1
                              ? group.sections
                              : undefined
                          }
                          state={state}
                          defaultOpen={filtersActive}
                        />
                      )
                    },
                  )}
                </div>
              </details>
            )
          })
        )}
      </div>
    </details>
  )
}

function sectionsForTopics(topics: TopicMeta[]) {
  const ids = new Set(topics.map((topic) => topic.sectionId))
  const canonical = SECTIONS.filter((section) => ids.has(section.id))
  const known = new Set(canonical.map((section) => section.id))
  const custom = topics
    .filter((topic) => !known.has(topic.sectionId))
    .map((topic) => ({
      id: topic.sectionId,
      title: topic.sectionTitle,
      order: Number.MAX_SAFE_INTEGER,
      track: topic.track,
    }))
    .filter(
      (section, index, all) =>
        all.findIndex((candidate) => candidate.id === section.id) === index,
    )
  return [...canonical, ...custom]
}

function SectionTree({
  sectionId,
  sectionTitle,
  topics,
  subsections,
  state,
  defaultOpen,
}: {
  sectionId: string
  sectionTitle: string
  topics: TopicMeta[]
  subsections?: { id: string; title: string }[]
  state: ReturnType<typeof useUserStore.getState>
  defaultOpen: boolean
}) {
  const classified = topics.filter(
    (topic) => topic.curriculumLevel === 'classified-item',
  )
  const nested = topics.length - classified.length
  const done = topics.filter((topic) =>
    COMPLETED.includes(getTopicProgress(state, topic.id).status),
  ).length
  const byTier = {
    tier1: classified.filter((topic) => topic.priority === 'tier1').length,
    tier2: classified.filter((topic) => topic.priority === 'tier2').length,
    tier3: classified.filter((topic) => topic.priority === 'tier3').length,
  }

  const rows = subsections?.length
    ? subsections.flatMap((subsection) => {
        const slice = topics.filter(
          (topic) => topic.sectionId === subsection.id,
        )
        if (slice.length === 0) return []
        return [
          { kind: 'label' as const, subsection },
          ...slice.map((topic) => ({ kind: 'topic' as const, topic })),
        ]
      })
    : topics.map((topic) => ({ kind: 'topic' as const, topic }))

  return (
    <details open={defaultOpen} className="group/section rounded-lg">
      <summary className="ui-summary rounded-lg px-2 py-1.5 hover:bg-[var(--bg-sunken)]">
        <div className="flex items-center gap-2.5">
          <Icon name="chevron" size={13} className="text-[var(--text-faint)] transition-transform group-open/section:rotate-90" />
          <span className="min-w-0 flex-1 text-sm font-medium text-[var(--text)]">
            {sectionId} — {sectionTitle}
          </span>
          <SectionCountStrip
            done={done}
            total={topics.length}
            byTier={byTier}
            nested={nested}
          />
        </div>
      </summary>

      <ul className="mb-2 ml-[14px] mt-1 border-l border-[var(--border)] pl-2">
        {rows.map((row) => {
          if (row.kind === 'label') {
            return (
              <li
                key={`${row.subsection.id}-label`}
                className="px-2 pb-1 pt-3 first:pt-1"
              >
                <p className="ui-label">
                  {row.subsection.id} — {row.subsection.title}
                </p>
              </li>
            )
          }
          const topic = row.topic
          const progress = getTopicProgress(state, topic.id)
          const parent = topic.parentTopicId
            ? getTopicMeta(topic.parentTopicId)
            : undefined
          return (
            <li
              key={topic.id}
              className="rounded-lg px-2 py-2 hover:bg-[var(--bg-sunken)]"
            >
              <div className="flex flex-wrap items-center gap-x-3 gap-y-1.5">
                <StudyStatusIcon status={progress.status} />
                <div
                  className={`min-w-0 flex-1 basis-48 ${
                    topic.curriculumLevel === 'nested-concept' ? 'pl-4' : ''
                  }`}
                >
                  <Link
                    className="block text-sm font-medium text-[var(--text)] hover:text-[var(--accent)]"
                    to={`/topics/${topic.id}`}
                  >
                    {topic.title}
                  </Link>
                  <div className="text-xs text-[var(--text-faint)]">
                    Study window: M{topic.targetMonths.join(', M')}
                    {parent ? (
                      <>
                        {' '}
                        · Under{' '}
                        <Link
                          className="hover:text-[var(--accent)] hover:underline"
                          to={`/topics/${parent.id}`}
                        >
                          {parent.title}
                        </Link>
                      </>
                    ) : null}
                  </div>
                </div>
                <span className="flex flex-wrap items-center gap-1.5 max-sm:pl-[30px]">
                  <PriorityBadge priority={topic.priority} />
                  <ExecutionPriorityBadge priority={topic.executionPriority} />
                  {progress.status !== 'not_started' && <StatusBadge status={progress.status} />}
                  {topic.curriculumLevel === 'nested-concept' && <Badge>Nested</Badge>}
                  {topic.id.startsWith('custom-') && <Badge tone="info">Custom</Badge>}
                </span>
              </div>
            </li>
          )
        })}
      </ul>
    </details>
  )
}
