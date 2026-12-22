import { Link } from 'react-router-dom'
import { buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { TrackTile } from '@/components/ui/TrackTile'
import { getTopicMeta, getTrack } from '@/content/taxonomy'
import type { Confidence, StudyStatus, TopicMeta, TopicProgress } from '@/domain/types'

const DIFFICULTY_LABEL = { beginner: 'Beginner', intermediate: 'Intermediate', advanced: 'Advanced' } as const

export const STATUS_OPTIONS: { value: StudyStatus; label: string }[] = [
  { value: 'not_started', label: 'Not started' },
  { value: 'learning', label: 'Learning' },
  { value: 'first_pass', label: 'Completed' },
  { value: 'interview_ready', label: 'Interview ready' },
  { value: 'needs_revision', label: 'Needs revision' },
]

export function TopicHeader({
  meta,
  progress,
  onStatus,
  onConfidence,
  onRevise,
  bookmarked,
  onToggleBookmark,
  mode = 'full',
  summary,
  difficulty,
  minutes,
}: {
  meta: TopicMeta
  progress: TopicProgress
  onStatus: (s: StudyStatus) => void
  onConfidence: (c: Confidence) => void
  onRevise: () => void
  bookmarked: boolean
  onToggleBookmark: () => void
  mode?: 'full' | 'study' | 'revision'
  summary?: string
  difficulty?: keyof typeof DIFFICULTY_LABEL
  minutes?: number
}) {
  const track = getTrack(meta.track)
  const parent = meta.parentTopicId ? getTopicMeta(meta.parentTopicId) : undefined
  const trackListTo = `/tracks/${meta.track}?section=${encodeURIComponent(meta.sectionId)}`
  const topicBase = `/topics/${meta.id}`
  const studied = progress.status !== 'not_started'

  return (
    <header className="print-avoid-break space-y-4">
      <nav aria-label="Breadcrumb" className="print-hidden flex flex-wrap items-center gap-x-1.5 gap-y-1 text-[13px] text-[var(--text-faint)]" data-screen-only>
        <Link to={`/tracks/${meta.track}`} className="inline-flex items-center gap-1.5 font-medium text-[var(--text-muted)] hover:text-[var(--accent)]">
          <TrackTile id={meta.track} />
          {track?.name ?? `Track ${meta.track}`}
        </Link>
        <Icon name="chevron" size={13} />
        <Link to={trackListTo} className="hover:text-[var(--accent)]">
          {meta.sectionId} · {meta.sectionTitle}
        </Link>
        {parent && (
          <>
            <Icon name="chevron" size={13} />
            <Link to={`/topics/${parent.id}`} className="hover:text-[var(--accent)]">
              {parent.title}
            </Link>
          </>
        )}
      </nav>

      <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
        <h1 className="ui-title min-w-0 flex-1 md:!text-[2.125rem]">
          {meta.title}
        </h1>
        <div className="print-hidden flex shrink-0 items-center gap-1 self-start" data-screen-only>
          <div className="ui-seg mr-1" role="group" aria-label="View mode">
            <Link to={topicBase} state={{ explicit: true }} aria-current={mode === 'full' ? 'page' : undefined}>
              Lesson
            </Link>
            <Link to={`${topicBase}/study`} aria-current={mode === 'study' ? 'page' : undefined}>
              Study
            </Link>
            <Link to={`${topicBase}/revision`} aria-current={mode === 'revision' ? 'page' : undefined}>
              Revision
            </Link>
          </div>
          <button
            type="button"
            className={`ui-icon-btn ${bookmarked ? 'text-[var(--accent)]' : ''}`}
            onClick={onToggleBookmark}
            aria-pressed={bookmarked}
            aria-label={bookmarked ? 'Remove bookmark' : 'Bookmark'}
            title={bookmarked ? 'Bookmarked' : 'Bookmark'}
          >
            <Icon name="bookmark" filled={bookmarked} />
          </button>
          <Link
            to={`/print/preview?topic=${meta.id}${mode === 'revision' ? '&mode=quick' : ''}`}
            className="ui-icon-btn"
            aria-label="Print topic"
            title="Print topic"
          >
            <Icon name="print" />
          </Link>
        </div>
      </div>

      {summary && (
        <p className="max-w-[var(--measure)] font-[family-name:var(--font-content)] text-[1rem] leading-relaxed text-[var(--text-muted)] sm:text-[1.08rem]">
          {summary}
        </p>
      )}

      <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[13px] text-[var(--text-muted)]">
        {difficulty && <span>{DIFFICULTY_LABEL[difficulty]}</span>}
        {minutes ? (
          <span className="inline-flex items-center gap-1.5">
            <Icon name="clock" size={14} className="text-[var(--text-faint)]" />~{minutes} min
          </span>
        ) : null}
        <span>{meta.priority === 'tier1' ? 'Core' : meta.priority === 'tier2' ? 'Important' : 'Extended'}</span>
        {progress.lastStudied && <span>Studied {new Date(progress.lastStudied).toLocaleDateString()}</span>}
        {progress.lastRevised && <span>Revised {new Date(progress.lastRevised).toLocaleDateString()}</span>}
      </div>

      {meta.usedInCapstone && (
        <p className="rounded-lg bg-[var(--accent-soft)] px-4 py-2.5 text-sm">
          <strong>Capstone:</strong> {meta.usedInCapstone}
        </p>
      )}

      {mode !== 'study' && (
        <div
          className="ui-card print-hidden flex flex-wrap items-center gap-x-5 gap-y-2 px-4 py-2.5 text-[13px] text-[var(--text-muted)]"
          data-screen-only
        >
          <label className="flex items-center gap-2">
            <span>Status</span>
            <select
              className="ui-field ui-field-sm"
              value={progress.status}
              onChange={(e) => onStatus(e.target.value as StudyStatus)}
              aria-label="Study status"
            >
              {STATUS_OPTIONS.map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </select>
          </label>
          <label className="flex items-center gap-2">
            <span>Confidence</span>
            <select
              className="ui-field ui-field-sm"
              value={progress.confidence}
              onChange={(e) => onConfidence(Number(e.target.value) as Confidence)}
              aria-label="Confidence"
            >
              {[1, 2, 3, 4, 5].map((n) => (
                <option key={n} value={n}>
                  {n}
                </option>
              ))}
            </select>
          </label>
          <button
            type="button"
            className={buttonClass({ variant: 'ghost', size: 'sm' }, 'sm:ml-auto')}
            disabled={!studied}
            onClick={onRevise}
          >
            <Icon name="check" size={15} />
            Mark revised
          </button>
        </div>
      )}
    </header>
  )
}
