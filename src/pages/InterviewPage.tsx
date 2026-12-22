import { Link } from 'react-router-dom'
import { TOPICS } from '@/content/taxonomy'
import { PROBLEMS } from '@/content/problems'
import { interviewReadiness, isJavaLanguageRound } from '@/domain/progress-selectors'
import { StudyStatusIcon } from '@/components/ui/Badge'
import { Icon } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { TrackTile } from '@/components/ui/TrackTile'
import { ProgressBar } from '@/components/ui/Progress'
import { useUserStore } from '@/stores/user-store'
import { hasLesson } from '@/content/lessons'

const ROUNDS = [
  {
    id: 'dsa',
    title: 'DSA Round',
    hint: 'Patterns, weak topics, revision problems, timed sets',
    topicFilter: (t: { track: string; sectionId: string; priority: string }) =>
      t.track === 'A' && t.priority === 'tier1',
  },
  {
    id: 'java',
    title: 'Java Round',
    hint: 'Core Java, JVM, concurrency',
    topicFilter: (t: { track: string; sectionId: string }) => isJavaLanguageRound(t),
  },
  {
    id: 'backend',
    title: 'Backend Round',
    hint: 'Spring, PostgreSQL, Redis, Kafka, reliability, security',
    topicFilter: (t: { track: string; priority: string }) =>
      t.track === 'C' && t.priority === 'tier1',
  },
  {
    id: 'frontend',
    title: 'Frontend Round',
    hint: 'JavaScript, TypeScript, React (see React Interview Questions), browser, FE system design',
    topicFilter: (t: { track: string; priority: string }) =>
      t.track === 'B' && t.priority === 'tier1',
  },
  {
    id: 'lld',
    title: 'LLD Round',
    hint: 'OOD, patterns, LLD problems',
    topicFilter: (t: { track: string; sectionId: string }) =>
      t.track === 'D' && ['D1', 'D2', 'D3'].includes(t.sectionId),
  },
  {
    id: 'hld',
    title: 'HLD Round',
    hint: 'Distributed systems, caching, messaging, system designs',
    topicFilter: (t: { track: string; sectionId: string; priority: string }) =>
      t.track === 'D' && !['D1', 'D2', 'D3'].includes(t.sectionId) && t.priority === 'tier1',
  },
]

export function InterviewPage() {
  const state = useUserStore()
  const readiness = interviewReadiness(state)
  const weak = TOPICS.filter((t) => {
    if (t.priority !== 'tier1') return false
    const p = state.topics[t.id]
    return (
      !p ||
      p.status === 'not_started' ||
      p.status === 'needs_revision' ||
      (p.confidence ?? 1) <= 2
    )
  }).slice(0, 20)
  const revisionProblems = PROBLEMS.filter(
    (p) => state.problems[p.id]?.status === 'revision_due',
  )

  return (
    <div className="ui-page space-y-10">
      <PageHeader title="Interview preparation">
        Question banks, round-by-round checklists built from your own progress, and the interview section of every
        lesson — conceptual questions, follow-ups and the reasoning behind strong answers.
      </PageHeader>

      <div className="grid gap-4 md:grid-cols-2">
        <Link to="/interview/java" className="ui-card group flex gap-4 p-5">
          <TrackTile id="C" size={36} />
          <span className="min-w-0 flex-1">
            <span className="ui-label block">Backend · Java</span>
            <h2 className="ui-heading mt-0.5 group-hover:text-[var(--accent)]">Java Interview Questions</h2>
            <span className="mt-1 block text-sm leading-relaxed text-[var(--text-muted)]">
              Core language, collections, experienced traps, Java 8, and an MCQ drill — with links into Track C deep
              notes.
            </span>
          </span>
          <Icon name="arrow" className="mt-1 text-[var(--text-faint)] group-hover:text-[var(--accent)]" />
        </Link>
        <Link to="/interview/react" className="ui-card group flex gap-4 p-5">
          <TrackTile id="B" size={36} />
          <span className="min-w-0 flex-1">
            <span className="ui-label block">Frontend · React</span>
            <h2 className="ui-heading mt-0.5 group-hover:text-[var(--accent)]">React Interview Questions</h2>
            <span className="mt-1 block text-sm leading-relaxed text-[var(--text-muted)]">
              Freshers through architecture, modern patterns, and an MCQ drill — with links into Track B deep notes.
            </span>
          </span>
          <Icon name="arrow" className="mt-1 text-[var(--text-faint)] group-hover:text-[var(--accent)]" />
        </Link>
      </div>

      <section>
        <h2 className="ui-heading mb-3">Readiness by area</h2>
        <div className="ui-card grid gap-x-10 gap-y-4 p-5 sm:grid-cols-2 lg:grid-cols-3">
          {Object.entries(readiness).map(([name, v]) => (
            <ProgressBar key={name} label={`${name} (${v.ready}/${v.total} interview-ready)`} value={v.percent} />
          ))}
        </div>
      </section>

      <section className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
        {ROUNDS.map((r) => {
          const matching = TOPICS.filter((t) => r.topicFilter(t) && t.curriculumLevel === 'classified-item')
          // Topics with a full lesson first: their "Interview perspective" section is the question bank.
          const topics = [...matching.filter((t) => hasLesson(t.id)), ...matching.filter((t) => !hasLesson(t.id))].slice(0, 8)
          const total = matching.length
          return (
            <div key={r.id} className="ui-card flex flex-col p-5">
              <h3 className="ui-heading">{r.title}</h3>
              <p className="mt-0.5 text-[13px] text-[var(--text-muted)]">{r.hint}</p>
              <p className="mt-2 text-xs text-[var(--text-faint)]">
                Showing {topics.length} of {total} matching topics
              </p>
              <ul className="mb-4 mt-2 space-y-1.5 text-sm">
                {topics.length === 0 ? (
                  <li className="text-[var(--text-faint)]">No matching topics.</li>
                ) : (
                  topics.map((t) => (
                    <li key={t.id} className="flex items-baseline justify-between gap-3">
                      <Link className="min-w-0 text-[var(--text)] hover:text-[var(--accent)]" to={hasLesson(t.id) ? `/topics/${t.id}#interview-perspective` : `/topics/${t.id}/revision`}>
                        {t.title}
                      </Link>
                      {hasLesson(t.id) && <span className="shrink-0 text-xs text-[var(--text-faint)]">interview questions</span>}
                    </li>
                  ))
                )}
              </ul>
              <Link
                className="ui-link mt-auto inline-flex items-center gap-1.5 text-[13px]"
                to={`/print/preview?sheet=interview&round=${r.id}`}
              >
                <Icon name="print" size={15} />
                Print interview sheet
              </Link>
            </div>
          )
        })}
      </section>

      <section>
        <h2 className="ui-heading mb-3">Prepare for interview — checklist</h2>
        <div className="grid grid-cols-1 items-start gap-4 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
          <div className="ui-card p-5 text-sm">
            <h3 className="font-medium text-[var(--heading)]">Weak / unfinished topics</h3>
            <ul className="mt-3 grid gap-x-8 gap-y-2 sm:grid-cols-2">
              {weak.map((t) => (
                <li key={t.id} className="flex items-start gap-2.5">
                  <StudyStatusIcon status={state.topics[t.id]?.status ?? 'not_started'} />
                  <Link to={`/topics/${t.id}`} className="min-w-0 text-[var(--text)] hover:text-[var(--accent)]">
                    {t.title}
                  </Link>
                </li>
              ))}
            </ul>
          </div>
          <div className="ui-card p-5 text-sm">
            <h3 className="font-medium text-[var(--heading)]">DSA revision due</h3>
            {revisionProblems.length === 0 ? (
              <p className="mt-2 text-[var(--text-faint)]">None marked revision due.</p>
            ) : (
              <ul className="mt-3 space-y-2">
                {revisionProblems.map((p) => (
                  <li key={p.id}>
                    <Link to={`/dsa/${p.id}`} className="text-[var(--text)] hover:text-[var(--accent)]">
                      {p.name}
                    </Link>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </div>
      </section>
    </div>
  )
}
