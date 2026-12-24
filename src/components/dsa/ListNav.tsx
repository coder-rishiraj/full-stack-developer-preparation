import { useEffect, useRef } from 'react'
import { useActiveHeading } from '@/components/lesson/LessonRail'

/** Id of the element where a roadmap topic starts in the DSA list. */
export function roadmapTopicAnchor(topicId: string): string {
  return `roadmap-${topicId}`
}

/** A place in the DSA list to jump to: a roadmap topic, or a practice round. */
export type ListSection = { anchor: string; number?: number; title: string }

/** Jump list of the sections on the page; marks the one being read. */
export function ListNav({ sections, label, title, onJump }: { sections: ListSection[]; label: string; title?: string; onJump?: () => void }) {
  const active = useActiveHeading(sections.map((s) => s.anchor))
  const navRef = useRef<HTMLElement>(null)

  // Keep the marked section visible inside the list's own scroll area, without moving the page.
  useEffect(() => {
    const box = navRef.current?.parentElement
    const link = navRef.current?.querySelector('[aria-current="true"]')
    if (!box || !link) return
    const b = box.getBoundingClientRect()
    const l = link.getBoundingClientRect()
    if (l.top < b.top + 32) box.scrollTop += l.top - b.top - 32
    else if (l.bottom > b.bottom - 32) box.scrollTop += l.bottom - b.bottom + 32
  }, [active])

  if (sections.length === 0) return null
  return (
    <nav ref={navRef} aria-label={label} className="cd-toc">
      {title && (
        <div className="ui-label mb-2">{title}</div>
      )}
      {sections.map(({ anchor: id, number, title: name }) => {
        return (
          <a
            key={id}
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
            {number !== undefined && <span className="tabular-nums">{number}. </span>}
            {name}
          </a>
        )
      })}
    </nav>
  )
}
