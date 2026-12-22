import { useEffect, useMemo, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { getTrack, getTopicsByTrack, TRACKS, getSectionsByTrack } from '@/content/taxonomy'
import {
  countDisplaySection,
  groupSectionsForDisplay,
  topicsInDisplaySection,
  type DisplaySection,
} from '@/content/section-display'
import { getTopicProgress } from '@/domain/progress-selectors'
import {
  customTopicToMeta,
  isCustomSectionId,
  listCustomTopicsFromMap,
} from '@/domain/user-content'
import { Badge } from '@/components/ui/Badge'
import { Button } from '@/components/ui/Button'
import { AddCustomTopicControl } from '@/components/topic/AddCustomTopicControl'
import { TopicListRow } from '@/components/topic/TopicListRow'
import { useUserStore } from '@/stores/user-store'
import { LESSON_MANIFEST, hasLesson } from '@/content/lessons'
import { completionPercent } from '@/domain/progress-selectors'
import { Chevron } from '@/components/ui/Icon'
import { PageHeader } from '@/components/ui/PageHeader'
import { ProgressBar } from '@/components/ui/Progress'
import { TrackTile } from '@/components/ui/TrackTile'
import type { TopicMeta, TrackId } from '@/domain/types'

function setOpenItem(
  current: Set<string>,
  id: string,
  open: boolean,
): Set<string> {
  const next = new Set(current)
  if (open) next.add(id)
  else next.delete(id)
  return next
}

function expansionStorageKey(trackId: string) {
  return `se-prep:track-expansion:${trackId}`
}

function readStoredExpansion(trackId: string): {
  groups: string[]
  subsections: string[]
} {
  try {
    const raw = sessionStorage.getItem(expansionStorageKey(trackId))
    if (!raw) return { groups: [], subsections: [] }
    const parsed = JSON.parse(raw) as {
      groups?: string[]
      subsections?: string[]
    }
    return {
      groups: Array.isArray(parsed.groups) ? parsed.groups : [],
      subsections: Array.isArray(parsed.subsections) ? parsed.subsections : [],
    }
  } catch {
    return { groups: [], subsections: [] }
  }
}

function writeStoredExpansion(
  trackId: string,
  groups: Set<string>,
  subsections: Set<string>,
) {
  try {
    sessionStorage.setItem(
      expansionStorageKey(trackId),
      JSON.stringify({
        groups: [...groups],
        subsections: [...subsections],
      }),
    )
  } catch {
    // Ignore quota / private-mode failures.
  }
}

function findGroupForSection(
  groups: DisplaySection[],
  sectionId: string,
): DisplaySection | undefined {
  return groups.find((group) =>
    group.sections.some((section) => section.id === sectionId),
  )
}

function filterToKnown(ids: string[], known: Set<string>) {
  return ids.filter((id) => known.has(id))
}

function customDisplayGroups(
  customTopics: TopicMeta[],
  curriculumSectionIds: Set<string>,
): DisplaySection[] {
  const bySection = new Map<string, TopicMeta[]>()
  for (const topic of customTopics) {
    if (curriculumSectionIds.has(topic.sectionId)) continue
    const list = bySection.get(topic.sectionId) ?? []
    list.push(topic)
    bySection.set(topic.sectionId, list)
  }

  return [...bySection.entries()]
    .sort((a, b) => a[1][0]!.sectionTitle.localeCompare(b[1][0]!.sectionTitle))
    .map(([sectionId, topics]) => ({
      id: sectionId,
      title: topics[0]!.sectionTitle,
      sections: [{ id: sectionId, title: topics[0]!.sectionTitle }],
    }))
}

/** "D4 — Title" with the code set apart; the dash stays for screen readers and copied text. */
function CodedTitle({ id, title }: { id: string; title: string }) {
  return (
    <>
      <span className="mr-1 font-medium tabular-nums text-[var(--text-faint)]">{id}</span> <span className="sr-only">—</span>{' '}
      {title}
    </>
  )
}

export function TrackPage() {
  const { trackId } = useParams()
  const [searchParams] = useSearchParams()
  const focusSection = searchParams.get('section') ?? ''
  const state = useUserStore()
  const track = getTrack(trackId ?? '')
  const sections = getSectionsByTrack(trackId ?? '')
  const customTopicsMap = useUserStore((s) => s.customTopics)
  const customForTrack = useMemo(
    () =>
      listCustomTopicsFromMap(customTopicsMap)
        .filter((t) => t.track === (trackId as TrackId))
        .map(customTopicToMeta),
    [customTopicsMap, trackId],
  )
  const curriculumTopics = useMemo(
    () => getTopicsByTrack(trackId ?? ''),
    [trackId],
  )
  const topics = useMemo(
    () => [...curriculumTopics, ...customForTrack],
    [curriculumTopics, customForTrack],
  )
  const curriculumSectionIds = useMemo(
    () => new Set(sections.map((section) => section.id)),
    [sections],
  )
  const displayGroups = useMemo(() => {
    const curriculumGroups = groupSectionsForDisplay(sections)
    const customGroups = customDisplayGroups(customForTrack, curriculumSectionIds)
    return [...curriculumGroups, ...customGroups]
  }, [sections, customForTrack, curriculumSectionIds])
  const groupIds = displayGroups.map((group) => group.id)
  const subsectionIds = displayGroups.flatMap((group) =>
    group.sections.map((section) => section.id),
  )
  const expansionKey = `${trackId ?? ''}:${groupIds.join(',')}:${subsectionIds.join(',')}`
  const focusGroupId = useMemo(() => {
    if (!focusSection) return ''
    return findGroupForSection(displayGroups, focusSection)?.id ?? ''
  }, [displayGroups, focusSection])

  const [openGroups, setOpenGroups] = useState<Set<string>>(() => new Set())
  const [openSubsections, setOpenSubsections] = useState<Set<string>>(
    () => new Set(),
  )
  const [expansionReady, setExpansionReady] = useState(false)

  useEffect(() => {
    if (!trackId) return
    setExpansionReady(false)

    const knownGroupIds = new Set(groupIds)
    const knownSubsectionIds = new Set(subsectionIds)
    const stored = readStoredExpansion(trackId)
    const nextGroups = new Set(filterToKnown(stored.groups, knownGroupIds))
    const nextSubsections = new Set(
      filterToKnown(stored.subsections, knownSubsectionIds),
    )

    if (focusSection && focusGroupId) {
      nextGroups.add(focusGroupId)
      if (focusSection !== focusGroupId && knownSubsectionIds.has(focusSection)) {
        nextSubsections.add(focusSection)
      }
    } else if (focusSection && knownGroupIds.has(focusSection)) {
      nextGroups.add(focusSection)
    }

    setOpenGroups(nextGroups)
    setOpenSubsections(nextSubsections)
    setExpansionReady(true)
    // groupIds / subsectionIds are encoded in expansionKey
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [expansionKey, trackId, focusSection, focusGroupId])

  useEffect(() => {
    if (!trackId || !expansionReady) return
    writeStoredExpansion(trackId, openGroups, openSubsections)
  }, [trackId, expansionReady, openGroups, openSubsections])

  useEffect(() => {
    if (!focusSection) return
    const frame = window.requestAnimationFrame(() => {
      const target = document.getElementById(`curriculum-section-${focusSection}`)
      if (target && typeof target.scrollIntoView === 'function') {
        target.scrollIntoView({ block: 'start', behavior: 'smooth' })
      }
    })
    return () => window.cancelAnimationFrame(frame)
  }, [focusSection, openGroups, openSubsections])

  if (!track) {
    return (
      <div className="ui-page space-y-3">
        <p>Unknown track.</p>
        <ul className="space-y-1">
          {TRACKS.map((t) => (
            <li key={t.id}>
              <Link className="ui-link" to={`/tracks/${t.id}`}>Track {t.id}</Link>
            </li>
          ))}
        </ul>
      </div>
    )
  }

  const classifiedTopics = curriculumTopics.filter((t) => t.curriculumLevel === 'classified-item')
  const lessons = classifiedTopics.filter((t) => hasLesson(t.id)).length
  const DEPTH_MINUTES = { shallow: 15, medium: 30, deep: 50 } as const
  const totalMinutes = classifiedTopics.reduce(
    (sum, t) => sum + (LESSON_MANIFEST[t.id]?.minutes ?? DEPTH_MINUTES[t.estimatedDepth]),
    0,
  )
  const trackPct = completionPercent(curriculumTopics, state)
  const allExpanded =
    groupIds.every((id) => openGroups.has(id)) &&
    subsectionIds.every((id) => openSubsections.has(id))
  const allCollapsed =
    groupIds.every((id) => !openGroups.has(id)) &&
    subsectionIds.every((id) => !openSubsections.has(id))

  const renderTopicRows = (rows: TopicMeta[]) =>
    rows.map((topic) => {
      const progress = getTopicProgress(state, topic.id)
      const isCustom = topic.id.startsWith('custom-')
      return (
        <li key={topic.id}>
          <TopicListRow
            to={`/topics/${topic.id}`}
            title={topic.title}
            priority={topic.priority}
            executionPriority={topic.executionPriority}
            status={progress.status}
            notesReady={topic.contentReady}
            nested={topic.curriculumLevel === 'nested-concept'}
            lessonReady={hasLesson(topic.id)}
            summary={LESSON_MANIFEST[topic.id]?.summary}
            difficulty={LESSON_MANIFEST[topic.id]?.difficulty}
            minutes={LESSON_MANIFEST[topic.id]?.minutes}
            extra={isCustom ? <Badge tone="info">Custom</Badge> : undefined}
          />
        </li>
      )
    })

  function openAfterCreate(sectionId: string) {
    const group = findGroupForSection(displayGroups, sectionId)
    if (group) {
      setOpenGroups((current) => setOpenItem(current, group.id, true))
      if (sectionId !== group.id) {
        setOpenSubsections((current) => setOpenItem(current, sectionId, true))
      }
    } else if (isCustomSectionId(sectionId)) {
      setOpenGroups((current) => setOpenItem(current, sectionId, true))
    }
  }

  return (
    <div className="ui-page space-y-6">
      <div>
        <div className="flex items-start gap-4">
          <span className="hidden sm:block">
            <TrackTile id={track.id} size={48} />
          </span>
          <PageHeader eyebrow={`Track ${track.id}`} title={track.name}>
            {track.description}
          </PageHeader>
        </div>
        <div className="ui-card mt-6 grid gap-x-10 gap-y-3 px-5 py-4 lg:grid-cols-[minmax(0,1fr)_auto] lg:items-center">
          <ProgressBar label="Your progress" value={trackPct} accent={track.accent} />
          <p className="text-[13px] leading-relaxed text-[var(--text-muted)]">
            {displayGroups.length} modules · {classifiedTopics.length} topics · {curriculumTopics.length - classifiedTopics.length} nested concepts
            <br />
            {lessons} full lessons · about {Math.round(totalMinutes / 60)} hours of study
            {customForTrack.length ? ` · ${customForTrack.length} custom` : ''}
          </p>
        </div>
        <div className="mt-5 flex flex-wrap items-center gap-2" role="group" aria-label="Curriculum section controls">
          <Button
            size="sm"
            type="button"
            disabled={allExpanded}
            onClick={() => {
              setOpenGroups(new Set(groupIds))
              setOpenSubsections(new Set(subsectionIds))
            }}
          >
            Expand all
          </Button>
          <Button
            size="sm"
            type="button"
            disabled={allCollapsed}
            onClick={() => {
              setOpenGroups(new Set())
              setOpenSubsections(new Set())
            }}
          >
            Collapse all
          </Button>
          <AddCustomTopicControl
            trackId={track.id}
            mode="section"
            label="Add section"
            onCreated={(_topicId, sectionId) => openAfterCreate(sectionId)}
          />
        </div>
      </div>

      <div className="space-y-3">
      {displayGroups.map((group) => {
        const sectionTopics = topicsInDisplaySection(topics, group)
        const hasSubsections = group.sections.length > 1
        const looseRows = hasSubsections
          ? sectionTopics.filter((topic) => topic.sectionId === group.id)
          : []
        if (sectionTopics.length === 0 && !isCustomSectionId(group.id)) return null
        const { classified, nested } = countDisplaySection(sectionTopics)
        const groupDone = sectionTopics.filter(
          (t) => t.curriculumLevel === 'classified-item' && ['first_pass', 'interview_ready'].includes(getTopicProgress(state, t.id).status),
        ).length
        const groupLessons = sectionTopics.filter((t) => t.curriculumLevel === 'classified-item' && hasLesson(t.id)).length
        const groupOpen = openGroups.has(group.id)
        const groupLabel = isCustomSectionId(group.id)
          ? group.title
          : `${group.id} — ${group.title}`
        const defaultSectionId = hasSubsections ? group.id : group.sections[0]?.id ?? group.id
        const defaultSectionTitle = hasSubsections
          ? groupLabel
          : `${group.sections[0]?.id ?? group.id} — ${group.sections[0]?.title ?? group.title}`
        return (
          <details
            key={group.id}
            id={`curriculum-section-${group.id}`}
            open={groupOpen}
            className="ui-card group/track scroll-mt-4 overflow-hidden"
          >
            <summary
              className="ui-summary flex items-center gap-3 px-4 py-3.5 transition-colors hover:bg-[var(--bg-sunken)]"
              onClick={(event) => {
                event.preventDefault()
                setOpenGroups((current) =>
                  setOpenItem(current, group.id, !groupOpen),
                )
              }}
            >
              <Chevron open={groupOpen} size={16} />
              <span className="flex min-w-0 flex-1 flex-wrap items-baseline gap-x-3 gap-y-0.5">
              <h2 className="text-[15px] font-semibold leading-snug text-[var(--heading)]">
                {isCustomSectionId(group.id) ? group.title : <CodedTitle id={group.id} title={group.title} />}
              </h2>
              {isCustomSectionId(group.id) && (
                <Badge tone="info">Custom section</Badge>
              )}
              <span className="text-[13px] text-[var(--text-faint)]">
                {classified} items
                {nested > 0 ? ` · ${nested} nested` : ''}
              </span>
              </span>
              <span className="flex shrink-0 items-center gap-4 text-[13px] tabular-nums text-[var(--text-muted)]">
                {groupLessons > 0 && <span className="hidden text-[var(--text-faint)] lg:inline">{groupLessons} lessons</span>}
                <span className="hidden w-20 sm:block" aria-hidden>
                  <ProgressBar value={classified ? Math.round((groupDone / classified) * 100) : 0} accent={track.accent} />
                </span>
                <span>
                  {groupDone}/{classified} done
                </span>
              </span>
            </summary>

            {groupOpen && group.id === 'A8' && (
              <div className="flex flex-wrap items-center gap-x-5 gap-y-1 border-t border-[var(--border)] bg-[var(--bg-sunken)] px-4 py-2">
                    <Link
                      to="/print/graph-core"
                      className="ui-link text-[13px]"
                    >
                      Core algorithms (memorize)
                    </Link>
                    <Link
                      to="/print/graph-algorithms"
                      className="ui-link text-[13px]"
                    >
                      All graph topics
                    </Link>
                    <Link
                      to="/print/graphs"
                      className="ui-link text-[13px]"
                    >
                      Print full Graphs handbook
                    </Link>
              </div>
            )}

            {groupOpen &&
              (hasSubsections ? (
                <div className="ui-rows border-t border-[var(--border)]">
                  {looseRows.length > 0 && (
                    <ul className="ui-rows">{renderTopicRows(looseRows)}</ul>
                  )}
                  {group.sections.map((subsection) => {
                    const rows = sectionTopics.filter(
                      (topic) => topic.sectionId === subsection.id,
                    )
                    const counts = countDisplaySection(rows)
                    const subsectionOpen = openSubsections.has(subsection.id)
                    return (
                      <details
                        key={subsection.id}
                        id={`curriculum-section-${subsection.id}`}
                        open={subsectionOpen}
                        className="group/subsection scroll-mt-4"
                      >
                        <summary
                          className="ui-summary flex items-center gap-2.5 py-2.5 pl-6 pr-4 transition-colors hover:bg-[var(--bg-sunken)] md:pl-9"
                          onClick={(event) => {
                            event.preventDefault()
                            setOpenSubsections((current) =>
                              setOpenItem(
                                current,
                                subsection.id,
                                !subsectionOpen,
                              ),
                            )
                          }}
                        >
                          <Chevron open={subsectionOpen} />
                          <h3 className="min-w-0 flex-1 text-sm font-medium leading-snug text-[var(--text)]">
                            <CodedTitle id={subsection.id} title={subsection.title} />
                          </h3>
                          <span className="shrink-0 text-xs tabular-nums text-[var(--text-faint)]">
                            {counts.classified} items
                            {counts.nested > 0 ? ` · ${counts.nested} nested` : ''}
                          </span>
                        </summary>
                        {subsectionOpen && (
                          <div className="border-t border-[var(--border)] bg-[color-mix(in_srgb,var(--bg-sunken)_45%,var(--bg-elevated))] md:pl-5">
                            {rows.length > 0 && (
                              <ul className="ui-rows">{renderTopicRows(rows)}</ul>
                            )}
                            <div className="border-t border-[var(--border)] px-3 py-1.5">
                            <AddCustomTopicControl
                              trackId={track.id}
                              sectionId={subsection.id}
                              sectionTitle={`${subsection.id} — ${subsection.title}`}
                              label="Add topic"
                              onCreated={(_id, sectionId) =>
                                openAfterCreate(sectionId)
                              }
                            />
                            </div>
                          </div>
                        )}
                      </details>
                    )
                  })}
                </div>
              ) : (
                <ul className="ui-rows border-t border-[var(--border)]">{renderTopicRows(sectionTopics)}</ul>
              ))}

            {groupOpen && (
              <div className="border-t border-[var(--border)] px-3 py-1.5">
                <AddCustomTopicControl
                  trackId={track.id}
                  sectionId={defaultSectionId}
                  sectionTitle={defaultSectionTitle}
                  label={hasSubsections ? 'Add topic to section' : 'Add topic'}
                  onCreated={(_id, sectionId) => openAfterCreate(sectionId)}
                />
              </div>
            )}
          </details>
        )
      })}
      </div>
    </div>
  )
}
