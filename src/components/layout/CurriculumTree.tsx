import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { TOPICS, getSectionsByTrack, getTopicMeta } from '@/content/taxonomy'
import { groupSectionsForDisplay } from '@/content/section-display'
import { Chevron } from '@/components/ui/Icon'
import { useUserStore } from '@/stores/user-store'
import type { StudyStatus, TopicMeta, TrackId } from '@/domain/types'

const DONE: StudyStatus[] = ['first_pass', 'interview_ready']

type Section = { id: string; title: string; topics: TopicMeta[] }
type Module = { id: string; title: string; topics: TopicMeta[]; sections: Section[] }

/** The track's modules (D1, D2, …), grouped as on the track page. */
function buildModules(track: TrackId): Module[] {
  const bySection = new Map<string, TopicMeta[]>()
  for (const t of TOPICS) {
    if (t.track !== track || t.curriculumLevel !== 'classified-item') continue
    const list = bySection.get(t.sectionId) ?? []
    list.push(t)
    bySection.set(t.sectionId, list)
  }
  return groupSectionsForDisplay(getSectionsByTrack(track)).map((group) => {
    const sections = group.sections.map((s) => ({ ...s, topics: bySection.get(s.id) ?? [] }))
    return { id: group.id, title: group.title, sections, topics: sections.flatMap((s) => s.topics) }
  })
}

function StatusDot({ status }: { status: StudyStatus }) {
  const done = DONE.includes(status)
  const active = status === 'learning' || status === 'needs_revision'
  return (
    <span
      role="img"
      aria-label={done ? 'Completed' : active ? 'In progress' : 'Not started'}
      className="inline-block h-[6px] w-[6px] shrink-0 rounded-full border"
      style={{
        borderColor: done || active ? 'var(--accent)' : 'var(--border-strong)',
        background: done ? 'var(--accent)' : active ? 'color-mix(in srgb, var(--accent) 35%, transparent)' : 'transparent',
      }}
    />
  )
}

function Count({ topics }: { topics: TopicMeta[] }) {
  const progress = useUserStore((s) => s.topics)
  const done = topics.filter((t) => DONE.includes(progress[t.id]?.status ?? 'not_started')).length
  return (
    <span className="shrink-0 text-[11px] tabular-nums text-[var(--text-faint)]">
      {done}/{topics.length}
    </span>
  )
}

/** The lesson list of one track: modules open one at a time, and every row is a single line. */
export function CurriculumTree({ track, activeTopicId }: { track: TrackId; activeTopicId?: string }) {
  const modules = useMemo(() => buildModules(track), [track])
  const active = activeTopicId ? getTopicMeta(activeTopicId) : undefined
  const activeSection = active?.sectionId
  const activeModule = modules.find((m) => m.sections.some((s) => s.id === activeSection))?.id
  const [openModule, setOpenModule] = useState(activeModule)
  const [openSection, setOpenSection] = useState(activeSection)
  const treeRef = useRef<HTMLDivElement>(null)

  // Open the way to the current lesson, also when moving with previous/next.
  useEffect(() => {
    if (!activeModule) return
    setOpenModule(activeModule)
    setOpenSection(activeSection)
  }, [activeModule, activeSection])

  // Keep the current lesson in view once its module is open.
  const activeShown = openModule === activeModule && openSection === activeSection
  useEffect(() => {
    if (!activeTopicId || !activeShown) return
    treeRef.current?.querySelector(`[data-tree-topic="${CSS.escape(activeTopicId)}"]`)?.scrollIntoView({ block: 'nearest' })
  }, [activeTopicId, activeShown])

  return (
    <div className="mb-2 ml-[19px] mt-1 border-l border-[var(--border)] pl-1.5" ref={treeRef}>
      <ul className="space-y-0.5">
        {modules.map((m) => {
          const open = m.id === openModule
          return (
            <li key={m.id}>
              <button
                type="button"
                aria-expanded={open}
                title={`${m.id} ${m.title}`}
                onClick={() => setOpenModule(open ? undefined : m.id)}
                className={`flex w-full items-center gap-1.5 rounded-md px-1.5 py-1 text-left text-[13px] hover:bg-[var(--bg-muted)] ${
                  open || m.id === activeModule
                    ? 'font-medium text-[var(--heading)]'
                    : 'text-[var(--text-muted)] hover:text-[var(--text)]'
                }`}
              >
                <Chevron open={open} size={13} />
                <span className="min-w-0 flex-1 truncate">{m.title}</span>
                <Count topics={m.topics} />
              </button>
              {open && (
                <ul className="mb-1.5 ml-[12px] mt-0.5 border-l border-[var(--border)] pl-1.5">
                  {m.sections.map((s) =>
                    // A module without subsections, or a subsection with one lesson, needs no extra step.
                    m.sections.length === 1 || s.topics.length <= 1 ? (
                      s.topics.map((t) => <TreeTopic key={t.id} topic={t} active={active} />)
                    ) : (
                      <SectionRow
                        key={s.id}
                        section={s}
                        open={s.id === openSection}
                        onToggle={() => setOpenSection(s.id === openSection ? undefined : s.id)}
                        active={active}
                      />
                    ),
                  )}
                </ul>
              )}
            </li>
          )
        })}
      </ul>
    </div>
  )
}

function SectionRow({
  section,
  open,
  onToggle,
  active,
}: {
  section: Section
  open: boolean
  onToggle: () => void
  active?: TopicMeta
}) {
  return (
    <li>
      <button
        type="button"
        aria-expanded={open}
        title={section.title}
        onClick={onToggle}
        className={`flex w-full items-center gap-1.5 rounded px-1.5 py-[3px] text-left text-[12.5px] hover:bg-[var(--bg-muted)] hover:text-[var(--text)] ${
          open ? 'text-[var(--text)]' : 'text-[var(--text-muted)]'
        }`}
      >
        <Chevron open={open} size={13} />
        <span className="min-w-0 flex-1 truncate">{section.title}</span>
        <Count topics={section.topics} />
      </button>
      {open && (
        <ul className="ml-[11px] border-l border-[var(--border)] pl-1.5">
          {section.topics.map((t) => (
            <TreeTopic key={t.id} topic={t} active={active} />
          ))}
        </ul>
      )}
    </li>
  )
}

function TreeTopic({ topic, active }: { topic: TopicMeta; active?: TopicMeta }) {
  const status = useUserStore((s) => s.topics[topic.id]?.status ?? 'not_started')
  const isActive = active?.id === topic.id
  // Nested concepts appear only under the lesson being read.
  const expanded = isActive || active?.parentTopicId === topic.id
  const children = useMemo(() => (expanded ? TOPICS.filter((t) => t.parentTopicId === topic.id) : []), [expanded, topic.id])
  return (
    <li>
      <Link
        to={`/topics/${topic.id}`}
        data-tree-topic={topic.id}
        aria-current={isActive ? 'page' : undefined}
        title={topic.title}
        className={`flex items-center gap-2 rounded px-1.5 py-[3px] text-[12.5px] ${
          isActive
            ? 'bg-[var(--accent-soft)] font-medium text-[var(--accent)]'
            : 'text-[var(--text-muted)] hover:bg-[var(--bg-muted)] hover:text-[var(--text)]'
        }`}
      >
        <StatusDot status={status} />
        <span className="min-w-0 flex-1 truncate">{topic.title}</span>
      </Link>
      {children.length > 0 && (
        <ul className="ml-[9px] border-l border-[var(--border)] pl-1.5">
          {children.map((c) => (
            <TreeTopic key={c.id} topic={c} active={active} />
          ))}
        </ul>
      )}
    </li>
  )
}
