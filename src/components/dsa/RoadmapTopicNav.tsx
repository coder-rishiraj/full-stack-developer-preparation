import { useEffect, useRef } from 'react'
import { useActiveHeading } from '@/components/lesson/LessonRail'
import type { RoadmapTopic } from '@/content/problems'

/** Id of the element where a roadmap topic starts in the DSA list. */
export function roadmapTopicAnchor(topicId: string): string {
  return `roadmap-${topicId}`
}

/** Jump list of the roadmap topics on the page; marks the one being read. */
export function RoadmapTopicNav({ topics, title, onJump }: { topics: RoadmapTopic[]; title?: string; onJump?: () => void }) {
  const active = useActiveHeading(topics.map((t) => roadmapTopicAnchor(t.id)))
  const navRef = useRef<HTMLElement>(null)

  // Keep the marked topic visible inside the list's own scroll area, without moving the page.
  useEffect(() => {
    const box = navRef.current?.parentElement
    const link = navRef.current?.querySelector('[aria-current="true"]')
    if (!box || !link) return
    const b = box.getBoundingClientRect()
    const l = link.getBoundingClientRect()
    if (l.top < b.top + 32) box.scrollTop += l.top - b.top - 32
    else if (l.bottom > b.bottom - 32) box.scrollTop += l.bottom - b.bottom + 32
  }, [active])

  if (topics.length === 0) return null
  return (
    <nav ref={navRef} aria-label="Roadmap topics" className="cd-toc">
      {title && (
        <div className="mb-2 text-[11px] font-semibold uppercase tracking-[0.1em] text-[var(--text-faint)]">{title}</div>
      )}
      {topics.map((t) => {
        const id = roadmapTopicAnchor(t.id)
        return (
          <a
            key={t.id}
            href={`#${id}`}
            data-level={2}
            aria-current={active === id ? 'true' : undefined}
            onClick={(e) => {
              // The list restores its own position, so the address stays free of #anchors.
              e.preventDefault()
              onJump?.()
              document.getElementById(id)?.scrollIntoView({ block: 'start' })
            }}
          >
            <span className="tabular-nums">{t.order}.</span> {t.title}
          </a>
        )
      })}
    </nav>
  )
}
