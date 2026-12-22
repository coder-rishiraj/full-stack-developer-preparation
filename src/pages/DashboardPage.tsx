import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { TRACKS, TOPICS, getTopicMeta, getTrack, curriculumStats } from '@/content/taxonomy'
import { hasLesson, lessonIds, lessonInfo } from '@/content/lessons'
import type { TopicMeta, UserState } from '@/domain/types'
import { RoadmapExplorer } from '@/components/roadmap/RoadmapExplorer'
import {
  currentFocusItems,
  dsaSummary,
  overallPrep,
  revisionSummary,
  trackProgress,
} from '@/domain/progress-selectors'
import { buttonClass } from '@/components/ui/Button'
import { Icon, type IconName } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { ProgressBar } from '@/components/ui/Progress'
import { TrackTile } from '@/components/ui/TrackTile'
import { useUserStore } from '@/stores/user-store'

export function DashboardPage() {
  const state = useUserStore()
  const overall = overallPrep(state)
  const tracks = trackProgress(state)
  const dsa = dsaSummary(state)
  const revision = revisionSummary(state)
  const focus = currentFocusItems(state)
  const stats = curriculumStats()
  const lessonCount = lessonIds().length
  const freshStart = TOPICS.every(
    (t) => !state.topics[t.id] || state.topics[t.id]?.status === 'not_started',
  )

  const recent = state.recentTopics.map((id) => getTopicMeta(id)).filter((t): t is TopicMeta => Boolean(t))
  const resume = recent[0]
  const recommended = recommendNext(state, resume)

  const current = resume ?? getTopicMeta('a1-java-syntax-competitive') ?? TOPICS[0]
  const currentInfo = lessonInfo(current.id)
  const currentStatus = state.topics[current.id]?.status ?? 'not_started'
  const focusColumns = [
    { title: 'Currently learning', items: focus.learning, empty: freshStart ? undefined : 'Nothing in progress' },
    { title: 'Up next', items: focus.upNext, empty: freshStart ? undefined : 'Nothing queued' },
    { title: 'Needs revision', items: focus.needsRevision },
    { title: 'Recently completed', items: focus.recentlyCompleted.slice(0, 5) },
  ].filter((c) => c.items.length > 0 || c.empty)

  return (
    <div className="ui-page space-y-10">
      <PageHeader title={resume ? 'Welcome back' : 'Learn software engineering, properly'}>
        Five tracks — from problem solving to production AI — taught as complete lessons with examples, diagrams,
        practice and revision.
      </PageHeader>

      <section className="grid grid-cols-1 gap-4 lg:grid-cols-[minmax(0,1.6fr)_minmax(0,1fr)]">
        <div className="ui-card flex flex-col p-5 md:p-6">
          <h2 className="ui-label">{resume ? 'Continue learning' : 'Start here'}</h2>
          <Link
            to={`/topics/${current.id}`}
            className="mt-3 block text-[1.375rem] font-semibold leading-snug tracking-[-0.015em] text-[var(--heading)] hover:text-[var(--accent)]"
          >
            {current.title}
          </Link>
          <div className="mt-1.5 flex items-center gap-2 text-[13px] text-[var(--text-faint)]">
            <TrackTile id={current.track} />
            <span className="min-w-0 truncate">
              {getTrack(current.track)?.name} · {current.sectionId} {current.sectionTitle}
            </span>
          </div>
          {currentInfo?.summary && (
            <p className="mt-3 line-clamp-3 max-w-[65ch] text-sm leading-relaxed text-[var(--text-muted)]">{currentInfo.summary}</p>
          )}
          <div className="mt-auto flex flex-wrap items-center gap-x-4 gap-y-2 pt-5">
            <Link to={`/topics/${current.id}`} className={buttonClass({ variant: 'primary', size: 'lg' })}>
              {resume ? 'Resume lesson' : 'Begin'}
              <Icon name="arrow" size={16} />
            </Link>
            <span className="text-[13px] text-[var(--text-faint)]">
              {currentInfo?.minutes ? `~${currentInfo.minutes} min · ` : ''}
              {currentStatus === 'not_started' ? 'Not started' : currentStatus === 'learning' ? 'In progress' : 'Completed'}
            </span>
          </div>
        </div>

        <div className="ui-card ui-rows flex flex-col">
          <div className="p-5">
            <div className="flex items-baseline justify-between gap-3">
              <h2 className="ui-label">Your progress</h2>
              <span className="text-2xl font-semibold tabular-nums tracking-tight text-[var(--heading)]">{overall.overall}%</span>
            </div>
            <div className="mt-2">
              <ProgressBar value={overall.overall} ariaLabel="Topics complete" />
            </div>
            <p className="mt-2 text-[13px] text-[var(--text-faint)]">
              of {stats.total} topics complete · {lessonCount} full lessons
            </p>
          </div>
          <StatusLink to="/revision" icon="revision" title="Revision">
            <strong className={revision.overdue > 0 ? 'text-[var(--danger)]' : undefined}>{revision.overdue} overdue</strong> ·{' '}
            {revision.dueToday} today · {revision.thisWeek} this week
          </StatusLink>
          <StatusLink to="/dsa" icon="code" title="DSA">
            {dsa.attempted} attempted · {dsa.solvedIndependently} independent
            <br />
            CSES {dsa.csesProgress}% · NeetCode {dsa.neetcodeProgress}%
          </StatusLink>
          <StatusLink to="/interview" icon="interview" title="Interview prep" />
        </div>
      </section>

      <section aria-labelledby="tracks-title">
        <h2 id="tracks-title" className="ui-heading mb-3">
          Learning tracks
        </h2>
        <div className="ui-card ui-rows overflow-hidden">
          {TRACKS.map((t) => {
            const classified = TOPICS.filter((x) => x.track === t.id && x.curriculumLevel === 'classified-item')
            const ready = classified.filter((x) => hasLesson(x.id)).length
            return (
              <Link
                key={t.id}
                to={`/tracks/${t.id}`}
                className="group grid grid-cols-[auto_minmax(0,1fr)] items-center gap-x-4 gap-y-3 px-4 py-4 transition-colors hover:bg-[var(--bg-sunken)] md:grid-cols-[auto_minmax(0,1fr)_13rem_auto] md:px-5"
              >
                <TrackTile id={t.id} size={36} />
                <span className="min-w-0">
                  <span className="block font-semibold leading-snug text-[var(--heading)] group-hover:text-[var(--accent)]">{t.name}</span>
                  <span className="mt-0.5 block text-[13px] leading-relaxed text-[var(--text-muted)]">{t.description}</span>
                </span>
                <span className="col-start-2 md:col-start-auto">
                  <ProgressBar label={`${classified.length} topics`} value={tracks[t.id]} accent={t.accent} />
                  <span className="mt-1 block text-xs text-[var(--text-faint)]">{ready} full lessons</span>
                </span>
                <Icon name="chevron" size={16} className="hidden text-[var(--text-faint)] md:block" />
              </Link>
            )
          })}
        </div>
      </section>

      <section className="grid grid-cols-1 items-start gap-4 lg:grid-cols-2">
        <div className="ui-card overflow-hidden">
          <h2 className="ui-heading px-5 pb-2 pt-4">Recommended next</h2>
          <ul className="pb-2">
            {recommended.map((t) => (
              <li key={t.id}>
                <Link to={`/topics/${t.id}`} className="group flex items-center gap-3 px-5 py-2 hover:bg-[var(--bg-sunken)]">
                  <TrackTile id={t.track} size={24} />
                  <span className="min-w-0">
                    <span className="block truncate text-sm font-medium text-[var(--heading)] group-hover:text-[var(--accent)]">{t.title}</span>
                    <span className="block truncate text-xs text-[var(--text-faint)]">
                      {getTrack(t.track)?.shortName} · {t.sectionTitle}
                      {hasLesson(t.id) ? ' · full lesson' : ''}
                    </span>
                  </span>
                </Link>
              </li>
            ))}
          </ul>
        </div>

        <div className="ui-card p-5">
          {focusColumns.length > 0 && (
            <div className="grid gap-x-6 gap-y-5 sm:grid-cols-2">
              {focusColumns.map((c) => (
                <FocusColumn key={c.title} {...c} />
              ))}
            </div>
          )}
          {freshStart && (
            <p className={`text-sm text-[var(--text-muted)] ${focusColumns.length > 0 ? 'mt-4' : ''}`}>
              Start with{' '}
              <Link className="ui-link" to="/topics/a2-sliding-window">
                Sliding Window
              </Link>{' '}
              or{' '}
              <Link className="ui-link" to="/topics/c7-isolation-levels">
                Isolation Levels
              </Link>
              .
            </p>
          )}
        </div>
      </section>

      {recent.length > 1 && (
        <section aria-labelledby="recent-title">
          <h2 id="recent-title" className="ui-heading mb-3">
            Recently visited
          </h2>
          <div className="flex flex-wrap gap-2">
            {recent.slice(1, 9).map((t) => (
              <Link key={t.id} to={`/topics/${t.id}`} className="ui-chip">
                {t.title}
              </Link>
            ))}
          </div>
        </section>
      )}

      <RoadmapExplorer />

      <a href="/nidhi/index.html" className="ui-card group flex items-center gap-4 px-5 py-4">
        <span className="min-w-0 flex-1">
          <span className="ui-label block">Europe plan</span>
          <span className="mt-0.5 block text-sm font-medium text-[var(--heading)] group-hover:text-[var(--accent)]">Open the plan and course</span>
          <span className="block text-[13px] text-[var(--text-muted)]">
            16-week talent acquisition plan, Excel course, and interview practice.
          </span>
        </span>
        <Icon name="arrow" size={18} className="text-[var(--text-faint)]" />
      </a>
    </div>
  )
}

function StatusLink({ to, icon, title, children }: { to: string; icon: IconName; title: string; children?: ReactNode }) {
  return (
    <Link to={to} className="group flex flex-1 items-center gap-3 px-5 py-3 transition-colors last:rounded-b-xl hover:bg-[var(--bg-sunken)]">
      <Icon name={icon} size={18} className="text-[var(--text-faint)] group-hover:text-[var(--accent)]" />
      <span className="min-w-0 flex-1">
        <span className="block text-sm font-medium text-[var(--heading)]">{title}</span>
        {children && <span className="block text-[13px] leading-snug text-[var(--text-muted)]">{children}</span>}
      </span>
      <Icon name="chevron" size={15} className="text-[var(--text-faint)]" />
    </Link>
  )
}

function FocusColumn({ title, items, empty }: { title: string; items: { id: string; title: string }[]; empty?: string }) {
  return (
    <div className="min-w-0">
      <h2 className="ui-label mb-1.5">{title}</h2>
      {items.length === 0 ? (
        <p className="text-sm text-[var(--text-faint)]">{empty}</p>
      ) : (
        <ul className="space-y-1 text-sm">
          {items.slice(0, 6).map((t) => (
            <li key={t.id}>
              <Link className="block truncate text-[var(--text)] hover:text-[var(--accent)]" to={`/topics/${t.id}`}>
                {getTopicMeta(t.id)?.title ?? t.title}
              </Link>
            </li>
          ))}
          {items.length > 6 && <li className="text-xs text-[var(--text-faint)]">+{items.length - 6} more</li>}
        </ul>
      )}
    </div>
  )
}

const DONE = new Set(['first_pass', 'interview_ready'])

/** Next topics after the one being studied, then the first unstarted core lesson of each track. */
function recommendNext(state: UserState, current?: TopicMeta): TopicMeta[] {
  const out: TopicMeta[] = []
  const seen = new Set<string>()
  const push = (t?: TopicMeta) => {
    if (!t || seen.has(t.id) || DONE.has(state.topics[t.id]?.status ?? '')) return
    seen.add(t.id)
    out.push(t)
  }
  if (current) {
    seen.add(current.id)
    const trackTopics = TOPICS.filter((t) => t.track === current.track && t.curriculumLevel === 'classified-item')
    const idx = trackTopics.findIndex((t) => t.id === (current.parentTopicId ?? current.id))
    for (const t of trackTopics.slice(idx + 1, idx + 3)) push(t)
  }
  for (const track of TRACKS) {
    if (out.length >= 5) break
    push(
      TOPICS.find(
        (t) =>
          t.track === track.id &&
          t.curriculumLevel === 'classified-item' &&
          hasLesson(t.id) &&
          (state.topics[t.id]?.status ?? 'not_started') === 'not_started',
      ),
    )
  }
  return out.slice(0, 5)
}
