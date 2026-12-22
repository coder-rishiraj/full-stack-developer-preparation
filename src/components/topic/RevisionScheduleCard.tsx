import { getRevisionBucket } from '@/domain/revision'
import { nextPendingSlot } from '@/domain/revision-schedule'
import { buttonClass } from '@/components/ui/Button'
import type { TopicProgress } from '@/domain/types'

function formatDate(value: string): string {
  return new Date(`${value}T12:00:00`).toLocaleDateString()
}

export function RevisionScheduleCard({
  progress,
  onRevise,
  onReschedule,
}: {
  progress: TopicProgress
  onRevise: () => void
  onReschedule: () => void
}) {
  const schedule = progress.revisionSchedule ?? []
  if (schedule.length === 0) {
    return (
      <section className="ui-card p-5">
        <h2 className="ui-heading">Revision schedule</h2>
        <p className="mt-1 text-sm text-[var(--text-muted)]">
          Mark this topic as Learning or First Pass to populate the revision
          calendar: same day, next day, day 3, next Sundays, month-end Sunday,
          quarter Sunday, and pre-interview (when an interview date is set).
        </p>
      </section>
    )
  }

  const pending = nextPendingSlot(schedule)
  const done = schedule.filter((slot) => slot.completedAt).length

  return (
    <section className="ui-card p-5">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h2 className="ui-heading">Revision schedule</h2>
          <p className="text-sm text-[var(--text-muted)]">
            {done}/{schedule.length} completed
            {pending
              ? ` · next ${pending.name} on ${formatDate(pending.date)}`
              : ' · all steps done'}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            className={buttonClass({ size: 'sm' })}
            onClick={onRevise}
            disabled={!pending}
          >
            Mark this revision done
          </button>
          <button
            type="button"
            className={buttonClass({ size: 'sm' })}
            onClick={onReschedule}
          >
            Reschedule from today
          </button>
        </div>
      </div>
      <ol className="mt-3 space-y-1.5">
        {schedule.map((slot) => {
          const bucket = getRevisionBucket(
            new Date(`${slot.date}T12:00:00`).toISOString(),
          )
          const current = pending?.id === slot.id
          return (
            <li
              key={slot.id}
              className={`grid grid-cols-[6rem_minmax(0,1fr)] items-baseline gap-x-3 rounded-lg px-3 py-1.5 text-sm sm:grid-cols-[6.5rem_8rem_minmax(0,1fr)] ${
                slot.completedAt
                  ? 'text-[var(--text-faint)] line-through'
                  : current
                    ? 'bg-[var(--accent-soft)]'
                    : ''
              }`}
            >
              <span className="tabular-nums">{formatDate(slot.date)}</span>
              <span className="font-medium">{slot.name}</span>
              <span className="text-[13px] text-[var(--text-muted)] max-sm:col-start-2">
                {slot.task}
                {current && bucket !== 'later' && bucket !== 'none'
                  ? ` · ${bucket.replace('_', ' ')}`
                  : ''}
              </span>
            </li>
          )
        })}
      </ol>
    </section>
  )
}
