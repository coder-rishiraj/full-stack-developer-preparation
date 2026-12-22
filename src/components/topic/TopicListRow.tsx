import { Link } from 'react-router-dom'
import type { ReactNode } from 'react'
import type { ExecutionPriority, Priority, StudyStatus } from '@/domain/types'
import { StatusBadge, StudyStatusIcon } from '@/components/ui/Badge'
import { Icon } from '@/components/ui/Icon'

const PRIORITY_LABEL: Record<Priority, string> = { tier1: 'Core', tier2: 'Important', tier3: 'Extended' }
const DIFFICULTY_LABEL = { beginner: 'Beginner', intermediate: 'Intermediate', advanced: 'Advanced' } as const

export function TopicListRow({
  to,
  title,
  priority,
  executionPriority,
  status,
  notesReady,
  nested,
  extra,
  lessonReady,
  summary,
  difficulty,
  minutes,
}: {
  to: string
  title: string
  priority: Priority
  executionPriority: ExecutionPriority
  status: StudyStatus
  notesReady?: boolean
  nested?: boolean
  extra?: ReactNode
  lessonReady?: boolean
  summary?: string
  difficulty?: keyof typeof DIFFICULTY_LABEL
  minutes?: number
}) {
  return (
    <Link
      to={to}
      className={`group flex items-start gap-3 transition-colors hover:bg-[var(--bg-sunken)] ${nested ? 'py-2 pl-11 pr-4' : 'px-4 py-3'}`}
    >
      <span className={nested ? 'pt-px' : 'pt-0.5'}>
        <StudyStatusIcon status={status} />
      </span>
      <span className="min-w-0 flex-1">
        <span
          className={`block leading-snug group-hover:text-[var(--accent)] ${
            nested ? 'text-sm text-[var(--text)]' : 'text-[15px] font-medium text-[var(--heading)]'
          }`}
        >
          {title}
        </span>
        {summary && !nested && (
          <span className="mt-1 block max-w-[80ch] text-[13px] leading-relaxed text-[var(--text-muted)]">{summary}</span>
        )}
        <span className={`flex flex-wrap items-center gap-x-3 gap-y-0.5 text-xs text-[var(--text-faint)] ${nested ? 'mt-0.5' : 'mt-1.5'}`}>
          {lessonReady ? (
            <span className="inline-flex items-center gap-1 font-medium text-[var(--accent)]">
              {!nested && <Icon name="book" size={13} />}
              {nested ? 'In lesson' : 'Full lesson'}
            </span>
          ) : (
            <span>{notesReady ? 'Notes' : 'Outline'}</span>
          )}
          {difficulty && !nested && <span>{DIFFICULTY_LABEL[difficulty]}</span>}
          {minutes && !nested ? <span>~{minutes} min</span> : null}
          {!nested && <span>{PRIORITY_LABEL[priority]}</span>}
          {executionPriority === 'p0' && !nested && <span title="Highest priority for the current plan">P0</span>}
        </span>
      </span>
      <span className="flex shrink-0 items-center gap-1.5">
        {extra}
        {status !== 'not_started' && <StatusBadge status={status} />}
      </span>
    </Link>
  )
}
