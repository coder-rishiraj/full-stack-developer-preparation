import { useEffect, useId, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { ContentBlocks } from '@/components/topic/ContentBlocks'
import { Icon } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import type { ReactInterviewItem, ReactInterviewSection } from '@/content/interview/types'
import { getTopicMeta } from '@/content/taxonomy'

function itemAnchor(sectionId: string, itemId: string) {
  return `${sectionId}--${itemId}`
}

function McqBlock({ item }: { item: ReactInterviewItem }) {
  const mcq = item.mcq
  const groupId = useId()
  const [picked, setPicked] = useState<number | null>(null)
  const [revealed, setRevealed] = useState(false)

  if (!mcq) return null

  const isRight = picked === mcq.correctIndex

  return (
    <div className="space-y-3">
      <fieldset className="space-y-2">
        <legend className="sr-only">Choices</legend>
        {mcq.options.map((option, index) => {
          const showMark = revealed && (index === mcq.correctIndex || index === picked)
          return (
            <label
              key={option}
              className={`flex cursor-pointer gap-2.5 rounded-lg border px-3.5 py-2.5 text-sm transition-colors ${
                revealed && index === mcq.correctIndex
                  ? 'border-[var(--success)] bg-[color-mix(in_srgb,var(--success)_10%,transparent)]'
                  : revealed && index === picked
                    ? 'border-[var(--danger)] bg-[color-mix(in_srgb,var(--danger)_10%,transparent)]'
                    : 'border-[var(--border)] hover:bg-[var(--bg-muted)]'
              }`}
            >
              <input
                type="radio"
                name={groupId}
                className="mt-0.5"
                checked={picked === index}
                onChange={() => {
                  setPicked(index)
                  setRevealed(false)
                }}
              />
              <span>
                {option}
                {showMark && index === mcq.correctIndex ? ' ✓' : ''}
                {showMark && index === picked && !isRight ? ' ✗' : ''}
              </span>
            </label>
          )
        })}
      </fieldset>
      <div className="flex flex-wrap items-center gap-2">
        <Button
          size="sm"
          variant="primary"
          disabled={picked === null}
          onClick={() => setRevealed(true)}
        >
          Check answer
        </Button>
        {revealed && (
          <Badge tone={isRight ? 'success' : 'danger'}>
            {isRight ? 'Correct' : 'Not quite'}
          </Badge>
        )}
      </div>
      {revealed && (
        <p className="text-sm text-[var(--text-muted)]">{mcq.explanation}</p>
      )}
    </div>
  )
}

function RelatedTopics({ ids }: { ids?: string[] }) {
  if (!ids?.length) return null
  const topics = ids
    .map((id) => getTopicMeta(id))
    .filter((t): t is NonNullable<typeof t> => Boolean(t))
  if (topics.length === 0) return null
  return (
    <p className="text-[13px] text-[var(--text-faint)]">
      Deep notes:{' '}
      {topics.map((t, i) => (
        <span key={t.id}>
          {i > 0 ? ' · ' : ''}
          <Link className="text-[var(--accent)] hover:underline" to={`/topics/${t.id}`}>
            {t.title}
          </Link>
        </span>
      ))}
    </p>
  )
}

function QuestionCard({
  section,
  item,
  index,
}: {
  section: ReactInterviewSection
  item: ReactInterviewItem
  index: number
}) {
  const id = itemAnchor(section.id, item.id)
  return (
    <details
      id={id}
      className="group scroll-mt-4"
    >
      <summary className="ui-summary px-4 py-3 transition-colors hover:bg-[var(--bg-sunken)] md:px-5">
        <div className="flex items-start gap-3">
          <span className="w-7 shrink-0 text-sm tabular-nums text-[var(--text-faint)]">
            {index + 1}.
          </span>
          <span className="flex-1 text-[15px] font-medium leading-snug text-[var(--heading)]">{item.question}</span>
          <Icon name="chevron" size={16} className="mt-0.5 text-[var(--text-faint)] transition-transform group-open:rotate-90" />
        </div>
      </summary>
      <div className="space-y-4 px-4 pb-5 pt-1 md:pl-[3.75rem] md:pr-8">
        {item.mcq ? <McqBlock item={item} /> : <ContentBlocks blocks={item.answer} />}
        <RelatedTopics ids={item.relatedTopicIds} />
      </div>
    </details>
  )
}

export function InterviewGuidePage({
  crumb,
  title,
  intro,
  sections,
}: {
  crumb: string
  title: string
  intro: string
  sections: ReactInterviewSection[]
}) {
  const location = useLocation()
  const total = sections.reduce((n, s) => n + s.items.length, 0)

  useEffect(() => {
    const hash = location.hash.replace(/^#/, '')
    if (!hash) return
    document.getElementById(hash)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    const details = document.getElementById(hash)
    if (details instanceof HTMLDetailsElement) details.open = true
  }, [location.hash])

  return (
    <div className="ui-page">
      <PageHeader
        eyebrow={
          <span className="flex items-center gap-1.5">
            <Link to="/interview" className="text-[var(--text-muted)] hover:text-[var(--accent)]">
              Interview Prep
            </Link>
            <Icon name="chevron" size={13} />
            {crumb}
          </span>
        }
        title={title}
      >
        {total} questions. {intro}
      </PageHeader>

      <div className="mt-8 flex flex-col gap-8 lg:flex-row lg:gap-12">
        <nav
          aria-label="Question sections"
          className="cd-scroll lg:sticky lg:top-6 lg:max-h-[calc(100vh-7rem)] lg:w-60 lg:shrink-0 lg:self-start lg:overflow-y-auto"
        >
          <p className="ui-label mb-3">On this page</p>
          <ul className="flex flex-wrap gap-x-5 gap-y-2 text-sm lg:block lg:space-y-4">
            {sections.map((section) => (
              <li key={section.id}>
                <a
                  href={`#${section.id}`}
                  className="font-medium text-[var(--text)] hover:text-[var(--accent)]"
                >
                  {section.title}
                </a>
                <ul className="mt-1.5 hidden space-y-1 border-l border-[var(--border)] pl-3 text-[13px] text-[var(--text-muted)] lg:block">
                  {section.items.map((item, i) => (
                    <li key={item.id}>
                      <a
                        href={`#${itemAnchor(section.id, item.id)}`}
                        className="block truncate hover:text-[var(--accent)]"
                      >
                        {i + 1}. {item.question}
                      </a>
                    </li>
                  ))}
                </ul>
              </li>
            ))}
          </ul>
        </nav>

        <div className="min-w-0 flex-1 space-y-10">
          {sections.map((section) => (
            <section key={section.id} id={section.id} className="scroll-mt-4">
              <h2 className="text-xl font-semibold tracking-tight text-[var(--heading)]">{section.title}</h2>
              <p className="mb-4 mt-1 text-sm text-[var(--text-muted)]">{section.blurb}</p>
              <div className="ui-card ui-rows overflow-hidden">
                {section.items.map((item, index) => (
                  <QuestionCard key={item.id} section={section} item={item} index={index} />
                ))}
              </div>
            </section>
          ))}
        </div>
      </div>
    </div>
  )
}
