import type { ReactNode } from 'react'
import type {
  DsaStatus,
  ExecutionPriority,
  Priority,
  StudyStatus,
  TrackId,
} from '@/domain/types'

const priorityLabel: Record<Priority, string> = {
  tier1: 'Tier 1',
  tier2: 'Tier 2',
  tier3: 'Tier 3',
}

const executionLabel: Record<ExecutionPriority, string> = {
  p0: 'P0 · Now',
  p1: 'P1 · Next',
  p2: 'P2 · Later',
  later: 'Later',
}

const statusLabel: Record<StudyStatus, string> = {
  not_started: 'Not Started',
  learning: 'Learning',
  first_pass: 'First Pass',
  interview_ready: 'Interview Ready',
  needs_revision: 'Needs Revision',
}

const dsaLabel: Record<DsaStatus, string> = {
  not_attempted: 'Not Attempted',
  attempted: 'Attempted',
  could_not_solve: 'Could Not Solve',
  solved_with_hint: 'Solved With Hint',
  solved_independently: 'Solved Independently',
  revision_due: 'Revision Due',
  mastered: 'Mastered',
}

const DSA_TONE: Record<DsaStatus, Tone> = {
  not_attempted: 'neutral',
  attempted: 'info',
  could_not_solve: 'danger',
  solved_with_hint: 'success',
  solved_independently: 'success',
  revision_due: 'warning',
  mastered: 'success',
}

type Tone = 'neutral' | 'tier1' | 'tier2' | 'tier3' | 'track' | 'success' | 'warning' | 'danger' | 'info'

/** Every tone comes from the theme, so badges stay readable in all of them. */
const TONE_COLOR: Record<Tone, string> = {
  neutral: 'var(--text-muted)',
  tier1: 'var(--tier1)',
  tier2: 'var(--tier2)',
  tier3: 'var(--tier3)',
  track: 'var(--accent)',
  success: 'var(--success)',
  warning: 'var(--warning)',
  danger: 'var(--danger)',
  info: 'var(--info)',
}

export function Badge({
  children,
  tone = 'neutral',
}: {
  children: ReactNode
  tone?: Tone
}) {
  const color = TONE_COLOR[tone]
  return (
    <span
      className="inline-flex items-center gap-1.5 whitespace-nowrap rounded-md px-2 py-0.5 text-xs font-medium"
      style={{
        color: tone === 'neutral' ? color : `color-mix(in srgb, ${color} 82%, var(--heading))`,
        background: tone === 'neutral' ? 'var(--bg-muted)' : `color-mix(in srgb, ${color} 11%, var(--bg-elevated))`,
      }}
    >
      {children}
    </span>
  )
}

export function PriorityBadge({ priority }: { priority: Priority }) {
  return (
    <Badge tone={priority}>
      <TierDot priority={priority} />
      {priorityLabel[priority]}
    </Badge>
  )
}

export function ExecutionPriorityBadge({
  priority,
}: {
  priority: ExecutionPriority
}) {
  const tone =
    priority === 'p0'
      ? 'danger'
      : priority === 'p1'
        ? 'warning'
        : priority === 'p2'
          ? 'info'
          : 'neutral'
  return <Badge tone={tone}>{executionLabel[priority] ?? 'Later'}</Badge>
}

export function StatusBadge({ status }: { status: StudyStatus }) {
  const tone =
    status === 'interview_ready'
      ? 'success'
      : status === 'needs_revision'
        ? 'warning'
        : status === 'learning'
          ? 'info'
          : status === 'first_pass'
            ? 'track'
            : 'neutral'
  return <Badge tone={tone}>{statusLabel[status]}</Badge>
}

export function DsaStatusBadge({ status }: { status: DsaStatus }) {
  return <Badge tone={DSA_TONE[status]}>{dsaLabel[status]}</Badge>
}

export function TierDot({ priority }: { priority: Priority }) {
  return <span aria-hidden className="h-1.5 w-1.5 shrink-0 rounded-full" style={{ background: `var(--${priority})` }} />
}

/**
 * Progress as a small circle: empty, half or ticked. It replaces a text badge on rows where nearly
 * every item is "not started"; the words stay available to screen readers and as a tooltip.
 */
function StatusCircle({ state, label }: { state: 'empty' | 'active' | 'alert' | 'done'; label: string }) {
  const color = { empty: 'var(--border-strong)', active: 'var(--accent)', alert: 'var(--warning)', done: 'var(--success)' }[state]
  return (
    <svg role="img" aria-label={label} viewBox="0 0 18 18" width="18" height="18" className="shrink-0">
      <title>{label}</title>
      <circle cx="9" cy="9" r="7.25" fill={state === 'done' ? color : 'none'} stroke={color} strokeWidth="1.5" />
      {(state === 'active' || state === 'alert') && <path d="M9 4.5a4.5 4.5 0 0 1 0 9z" fill={color} />}
      {state === 'done' && (
        <path d="M5.6 9.3l2.3 2.3 4.5-4.8" fill="none" stroke="var(--bg-elevated)" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
      )}
    </svg>
  )
}

export function StudyStatusIcon({ status }: { status: StudyStatus }) {
  const state =
    status === 'first_pass' || status === 'interview_ready'
      ? 'done'
      : status === 'needs_revision'
        ? 'alert'
        : status === 'learning'
          ? 'active'
          : 'empty'
  return <StatusCircle state={state} label={statusLabel[status]} />
}

export function DsaStatusIcon({ status }: { status: DsaStatus }) {
  const state =
    status === 'solved_independently' || status === 'solved_with_hint' || status === 'mastered'
      ? 'done'
      : status === 'could_not_solve' || status === 'revision_due'
        ? 'alert'
        : status === 'attempted'
          ? 'active'
          : 'empty'
  return <StatusCircle state={state} label={dsaLabel[status]} />
}

export function TrackBadge({ track }: { track: TrackId }) {
  return <Badge tone="track">Track {track}</Badge>
}
