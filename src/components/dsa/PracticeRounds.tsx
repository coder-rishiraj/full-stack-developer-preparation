import { Link } from 'react-router-dom'
import { ProblemRow } from '@/components/dsa/ProblemRow'
import { buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { ROADMAP, getRoadmapTopic } from '@/content/problems'
import { isInterviewTopic } from '@/content/problems/practice-plan'
import type { DsaProblem, DsaStatus } from '@/domain/types'

/** A round of the mixed order; `shown` leaves out the problems hidden by a status filter or search. */
export type PracticeRound = { number: number; problems: DsaProblem[]; shown: DsaProblem[] }

/** Id of the element where a practice round starts. */
export function practiceRoundAnchor(round: number): string {
  return `practice-round-${round}`
}

/** The problems mixed across topics, in rounds. Topics stay hidden unless asked for: naming them gives the pattern away. */
export function PracticeRounds({
  rounds,
  statusOf,
  isSolved,
  showTopics,
  onShowTopics,
}: {
  rounds: PracticeRound[]
  statusOf: (problemId: string) => DsaStatus
  isSolved: (problemId: string) => boolean
  showTopics: boolean
  onShowTopics: (show: boolean) => void
}) {
  if (rounds.length === 0) return <p className="ui-empty">No problems match these filters.</p>
  const next = rounds.flatMap((r) => r.shown).find((p) => !isSolved(p.id))

  return (
    <div className="space-y-4">
      <section className="rounded-xl bg-[var(--accent-soft)] px-4 py-4 md:px-5" aria-label="Mixed practice">
        <p className="max-w-[75ch] text-sm text-[var(--text-muted)]">
          Each round takes one problem from every main interview topic, then starts again. At 2–3 problems a day, a topic
          comes back after 1–2 weeks. Interview questions from NeetCode come first, then CSES. Advanced topics fill in as
          the main ones run out.
        </p>
        <div className="mt-3 flex flex-wrap items-center gap-2">
          {next && (
            <Link to={`/dsa/${next.id}`} className={buttonClass({ variant: 'primary' }, 'max-w-full')}>
              <span className="truncate">Next: {next.name}</span>
              <Icon name="arrow" size={15} />
            </Link>
          )}
          <button
            type="button"
            aria-pressed={showTopics}
            className="ui-chip aria-pressed:border-[var(--accent)] aria-pressed:font-medium aria-pressed:text-[var(--accent)]"
            title="Finding the pattern yourself is part of the practice"
            onClick={() => onShowTopics(!showTopics)}
          >
            {showTopics && <Icon name="check" size={14} />}
            Show topics
          </button>
        </div>
      </section>

      {rounds.map((round) => {
        const advanced = round.problems.filter((p) => !isInterviewTopic(p.id)).length
        return (
          <section key={round.number} id={practiceRoundAnchor(round.number)} className="ui-card scroll-mt-[4.5rem] overflow-hidden">
            <header className="flex flex-wrap items-baseline justify-between gap-x-4 border-b border-[var(--border)] px-4 py-3 md:px-5">
              <h2 className="ui-heading">Round {round.number}</h2>
              <span className="text-[13px] tabular-nums text-[var(--text-faint)]">
                {advanced > 0 && `${advanced} advanced · `}
                {round.problems.filter((p) => isSolved(p.id)).length}/{round.problems.length} solved
              </span>
            </header>
            <ul className="py-1.5">
              {round.shown.map((p) => (
                <ProblemRow
                  key={p.id}
                  problem={p}
                  status={statusOf(p.id)}
                  note={showTopics ? getRoadmapTopic(ROADMAP[p.id].topicId)?.title : undefined}
                />
              ))}
            </ul>
          </section>
        )
      })}
    </div>
  )
}
