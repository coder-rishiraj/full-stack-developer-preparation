import { useEffect, type ReactNode } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { PROBLEMS_IN_ROADMAP_ORDER, ROADMAP_LEVELS, getProblem, getRoadmapEntry, getRoadmapTopic } from '@/content/problems'
import { getTopicMeta } from '@/content/taxonomy'
import { WALKTHROUGH_ANCHOR, practiceGateIndex, type ProblemPage } from '@/content/problem-pages'
import { DsaStatusBadge, PriorityBadge } from '@/components/ui/Badge'
import { ProblemPractice } from '@/components/problem/ProblemPractice'
import { Button, buttonClass } from '@/components/ui/Button'
import { Icon } from '@/components/ui/Icon'
import { LessonBlocks } from '@/components/lesson/LessonBlocks'
import { TableOfContents, scrollToHeading, ReadingProgress } from '@/components/lesson/LessonRail'
import { useProblemPage } from '@/hooks/useProblemPage'
import { CodeRunContext, JavaBlocksContext } from '@/runner/context'
import { javaCodeBlocks } from '@/lib/java-blocks'
import { findRunnable } from '@/runner/run-java'
import type { DsaProblem, DsaStatus } from '@/domain/types'
import { useUserStore } from '@/stores/user-store'

const STATUSES: DsaStatus[] = [
  'attempted',
  'could_not_solve',
  'solved_with_hint',
  'solved_independently',
  'revision_due',
  'mastered',
]

export function DsaProblemPage() {
  const { problemId } = useParams()
  const location = useLocation()
  const navigate = useNavigate()
  const problem = getProblem(problemId ?? '')
  const { page, loading } = useProblemPage(problem?.id)
  const setProblemStatus = useUserStore((s) => s.setProblemStatus)
  const setNote = useUserStore((s) => s.setNote)
  const toggleBookmark = useUserStore((s) => s.toggleBookmark)
  const progress = useUserStore((s) => (problemId ? s.problems[problemId] : undefined))
  const note = useUserStore((s) => (problemId ? s.notes[problemId] ?? '' : ''))
  const bookmarked = useUserStore((s) =>
    problemId ? s.bookmarks.includes(problemId) : false,
  )

  // Start each problem at the top, or at the #anchor in the URL once the walkthrough renders.
  // #walkthrough only reveals the page, so it starts at the top too.
  useEffect(() => {
    if (loading) return
    const hash = decodeURIComponent(location.hash.slice(1))
    if (hash && hash !== WALKTHROUGH_ANCHOR) {
      requestAnimationFrame(() => scrollToHeading(hash, false))
    } else {
      document.getElementById('main-scroll')?.scrollTo({ top: 0 })
    }
  }, [loading, problemId, location.hash])

  if (!problem) {
    return (
      <div className="ui-page space-y-3">
        <p>Problem not found.</p>
        <Link className="ui-link" to="/dsa">Back to explorer</Link>
      </div>
    )
  }

  const topic = getTopicMeta(problem.primaryTopic)

  // Practice mode: everything after the "Practice first" section stays hidden until the
  // reader asks for it. A link to a specific section (#anchor) opens it straight away.
  const gate = page ? practiceGateIndex(page.doc.blocks) : -1
  const revealed = gate === -1 || location.hash.length > 1
  const hidden = Boolean(page) && !revealed

  // Roadmap position. The topic and group name the technique, so they wait for the reveal.
  const roadmap = getRoadmapEntry(problem.id)
  const roadmapTopic = roadmap ? getRoadmapTopic(roadmap.topicId) : undefined
  const roadmapIndex = PROBLEMS_IN_ROADMAP_ORDER.findIndex((p) => p.id === problem.id)
  const previous = roadmapIndex > 0 ? PROBLEMS_IN_ROADMAP_ORDER[roadmapIndex - 1] : undefined
  const next = roadmapIndex >= 0 ? PROBLEMS_IN_ROADMAP_ORDER[roadmapIndex + 1] : undefined
  const levelLabel = ROADMAP_LEVELS.find((l) => l.id === roadmap?.level)?.label

  const header = (
    <header>
      <div className="print-hidden mb-4 flex flex-wrap items-center justify-between gap-x-4 gap-y-2 text-[13px]" data-screen-only>
        <Link to="/dsa" className="inline-flex items-center gap-1.5 font-medium text-[var(--text-muted)] hover:text-[var(--accent)]">
          <Icon name="back" size={15} />
          DSA Problems
        </Link>
        {roadmap && (
          <nav aria-label="Previous and next problem" className="flex min-w-0 flex-wrap gap-x-4 gap-y-1">
            {previous && (
              <Link className="ui-link inline-flex min-w-0 items-center gap-1" to={`/dsa/${previous.id}`}>
                <Icon name="back" size={14} />
                <span className="truncate">{previous.name}</span>
              </Link>
            )}
            {next && (
              <Link className="ui-link inline-flex min-w-0 items-center gap-1" to={`/dsa/${next.id}`}>
                <span className="truncate">Next: {next.name}</span>
                <Icon name="arrow" size={14} />
              </Link>
            )}
          </nav>
        )}
      </div>
      <div className="flex items-start justify-between gap-4">
        <h1 className="ui-title">{problem.name}</h1>
        <button
          type="button"
          className={`ui-icon-btn print-hidden ${bookmarked ? 'text-[var(--accent)]' : ''}`}
          onClick={() => toggleBookmark(problem.id)}
          aria-pressed={bookmarked}
          aria-label={bookmarked ? 'Unbookmark' : 'Bookmark'}
          title={bookmarked ? 'Unbookmark' : 'Bookmark'}
        >
          <Icon name="bookmark" filled={bookmarked} />
        </button>
      </div>
      <div className="mt-3 flex flex-wrap items-center gap-x-3 gap-y-1.5 text-[13px] text-[var(--text-muted)]">
        <PriorityBadge priority={problem.priority} />
        <DsaStatusBadge status={progress?.status ?? 'not_attempted'} />
        <span>
          {problem.source} #{problem.listOrder}
        </span>
        {roadmap && (
          <span>
            Roadmap #{roadmap.order} · <span title={roadmap.basis}>{levelLabel} ({roadmap.score.toFixed(1)}/10)</span>
          </span>
        )}
      </div>
      {!hidden && (
        <p className="mt-2 text-[13px] leading-relaxed text-[var(--text-faint)]">
          {roadmap && roadmapTopic && (
            <>
              {roadmapTopic.order}. {roadmapTopic.title} · {roadmap.tier === 'core' ? 'Core' : 'Challenge'} · {roadmap.group}
              <br />
            </>
          )}
          {problem.category.replace(/-/g, ' ')} · Pattern: {problem.primaryPattern}
          {problem.secondaryPatterns.length > 0 && ` · ${problem.secondaryPatterns.join(', ')}`}
        </p>
      )}
    </header>
  )

  const sourceLink = (
    <section className="ui-card p-5 text-sm">
      <h2 className="ui-heading">Problem Link</h2>
      <p className="mt-1 text-[var(--text-muted)]">
        Canonical statement lives at the source. Do not rely on copied problem text.
      </p>
      <a
        className={buttonClass({ size: 'md' }, 'mt-3')}
        href={problem.sourceUrl}
        target="_blank"
        rel="noreferrer"
      >
        Open on {problem.source === 'cses' ? 'CSES' : 'LeetCode / NeetCode'}
        <Icon name="external" size={15} />
      </a>
      {!problem.urlVerified && (
        <p className="mt-2 text-xs text-[var(--warning)]">
          URL flagged unverified — confirm against the official problem set before relying on it.
        </p>
      )}
    </section>
  )

  const status = (
    <section className="ui-card print-hidden px-5 py-4" data-screen-only>
      <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
        <h2 className="ui-heading">Status</h2>
        <p className="text-[13px] text-[var(--text-faint)]">
          Attempts: {progress?.attempts ?? 0}
          {progress?.lastAttempted && ` · Last: ${new Date(progress.lastAttempted).toLocaleString()}`}
        </p>
      </div>
      <div className="mt-3 flex flex-wrap gap-2" role="group" aria-label="Set status">
        {STATUSES.map((s) => {
          const on = progress?.status === s
          return (
            <button
              key={s}
              type="button"
              aria-pressed={on}
              className="ui-chip aria-pressed:border-[var(--accent)] aria-pressed:bg-[var(--accent-soft)] aria-pressed:font-medium aria-pressed:text-[var(--accent)]"
              onClick={() => setProblemStatus(problem.id, s)}
            >
              {on && <Icon name="check" size={14} />}
              <span className="inline-block first-letter:uppercase">{s.replace(/_/g, ' ')}</span>
            </button>
          )
        })}
      </div>
    </section>
  )

  const notes = (
    <section className="space-y-2 text-sm">
      <h2 className="ui-heading">My Attempts / Approach Notes</h2>
      <p className="text-[13px] text-[var(--text-muted)]">
        Brute force, key insight, optimal approach, complexity, edge cases — keep these in My
        Notes (copyright-safe).
      </p>
      <textarea
        className="ui-field min-h-40 w-full"
        aria-label="My attempts and approach notes"
        value={note}
        onChange={(e) => setNote(problem.id, e.target.value)}
        placeholder="Brute force → insight → optimal Java approach → mistakes → pattern takeaway"
      />
    </section>
  )

  const history = progress?.attemptHistory && progress.attemptHistory.length > 0 && (
    <section>
      <h2 className="ui-heading mb-2">Revision / Attempt History</h2>
      <ul className="space-y-1 text-[13px] text-[var(--text-muted)]">
        {progress.attemptHistory.map((a, i) => (
          <li key={`${a.at}-${i}`}>
            {new Date(a.at).toLocaleString()} — {a.outcome}
          </li>
        ))}
      </ul>
    </section>
  )

  // Full interview walkthrough available
  if (page) {
    const blocks = hidden ? page.doc.blocks.slice(0, gate) : page.doc.blocks
    const shownIds = new Set(blocks.flatMap((b) => (b.type === 'heading' ? [b.id] : [])))
    const outline = page.doc.outline.filter((o) => shownIds.has(o.id))
    return (
      <div className="ui-page flex max-w-[84rem] gap-12">
        <div className="min-w-0 flex-1 space-y-6">
          {header}
          <WalkthroughFacts problem={problem} page={page} hidden={hidden} />
          {status}
          <details className="ui-card print-hidden px-4 py-2.5 xl:hidden" data-screen-only>
            <summary className="ui-summary ui-disclosure">On this page</summary>
            <div className="mt-2">
              <TableOfContents outline={outline} title="" />
            </div>
          </details>
          <article className="cd-article pt-4">
            <CodeRunContext.Provider value={(code, language) => (language === 'java' ? findRunnable(problem.id, code) : null)}>
              <JavaBlocksContext.Provider value={javaCodeBlocks(blocks)}>
                <LessonBlocks blocks={blocks} />
              </JavaBlocksContext.Provider>
            </CodeRunContext.Provider>
          </article>
          <ProblemPractice problem={problem} />
          {hidden && (
            <section className="rounded-xl bg-[var(--accent-soft)] px-6 py-5" aria-labelledby="practice-gate-title">
              <h2 id="practice-gate-title" className="ui-heading">
                The walkthrough is hidden while you practise
              </h2>
              <p className="mt-1 text-sm text-[var(--text-muted)]">
                The approaches, code, pattern name and interview script stay out of sight until you ask for them.
              </p>
              <div className="mt-4">
                <Button variant="primary" onClick={() => navigate({ hash: WALKTHROUGH_ANCHOR }, { replace: true })}>
                  Show the full walkthrough
                </Button>
              </div>
            </section>
          )}
          {notes}
          {history}
        </div>
        <aside className="print-hidden hidden w-[var(--rail-width)] shrink-0 xl:block" data-screen-only aria-label="Walkthrough navigation">
          <div className="cd-scroll sticky top-8 max-h-[calc(100vh-7rem)] space-y-6 overflow-y-auto pb-8 pr-1">
            <ReadingProgress />
            <TableOfContents outline={outline} title="Interview walkthrough" />
          </div>
        </aside>
      </div>
    )
  }

  return (
    <div className="ui-page max-w-4xl space-y-6">
      {header}
      {sourceLink}
      {status}
      <ProblemPractice problem={problem} />

      <section className="space-y-2 text-sm">
        <h2 className="ui-heading">Recognition Clues</h2>
        <p className="text-[var(--text-muted)]">
          {loading
            ? 'Loading interview walkthrough…'
            : 'Contiguous segment + constraint or fixed window size → start from the Sliding Window template. See topic notes for pattern depth.'}
        </p>
        {topic && (
          <Link className="ui-link" to={`/topics/${topic.id}`}>
            Open topic: {topic.title}
          </Link>
        )}
      </section>

      {notes}
      {history}
    </div>
  )
}

function Fact({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <dt className="ui-label">{label}</dt>
      <dd className="mt-1 text-sm text-[var(--text)]">{children}</dd>
    </div>
  )
}

/** The page's frontmatter, shown as a compact fact strip above the walkthrough. */
function WalkthroughFacts({ problem, page, hidden }: { problem: DsaProblem; page: ProblemPage; hidden: boolean }) {
  const fm = page.frontmatter
  // Pattern names and lesson titles give the approach away, so they wait for the reveal.
  const lessons = hidden ? [] : fm.relatedLessons.map((id) => getTopicMeta(id)).filter((m) => m !== undefined)
  return (
    <dl className="ui-card grid grid-cols-2 gap-x-8 gap-y-4 px-5 py-4 lg:grid-cols-4">
      <Fact label="Difficulty">
        <span className="capitalize">{fm.difficulty ?? problem.difficulty}</span>
      </Fact>
      <Fact label="Interview target">{fm.timeToSolve ? `${fm.timeToSolve} minutes` : '—'}</Fact>
      <Fact label="Patterns">{hidden ? 'Hidden while you practise' : fm.patterns.map((p) => p.replace(/-/g, ' ')).join(', ') || '—'}</Fact>
      <Fact label="Statement">
        <a className="cd-link" href={problem.sourceUrl} target="_blank" rel="noreferrer">
          Open on {problem.source === 'cses' ? 'CSES' : 'LeetCode'}
        </a>
      </Fact>
      {lessons.length > 0 && (
        <div className="col-span-2 lg:col-span-4">
          <Fact label="Related lessons">
            <span className="flex flex-wrap gap-x-4 gap-y-1">
              {lessons.map((m) => (
                <Link key={m.id} className="cd-link" to={`/topics/${m.id}`}>
                  {m.title}
                </Link>
              ))}
            </span>
          </Fact>
        </div>
      )}
      {fm.companies.length > 0 && (
        <div className="col-span-2 lg:col-span-4">
          <Fact label="Asked at">{fm.companies.join(', ')}</Fact>
        </div>
      )}
    </dl>
  )
}
