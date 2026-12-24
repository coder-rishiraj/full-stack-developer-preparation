import type {
  CustomTopic,
  DsaListFilters,
  DsaListView,
  LastLocation,
  LearningPrefs,
  ReadingPrefs,
  RevisionSlot,
  ThemeName,
  TopicOverlay,
  TopicProgress,
  UserState,
} from '@/domain/types'

export const THEMES: { id: ThemeName; label: string }[] = [
  { id: 'system', label: 'System (light or dark)' },
  { id: 'light', label: 'Light' },
  { id: 'dark', label: 'Dark' },
  { id: 'midnight', label: 'Midnight' },
  { id: 'nord', label: 'Nord' },
  { id: 'solarized-light', label: 'Solarized Light' },
  { id: 'solarized-dark', label: 'Solarized Dark' },
]

export const DEFAULT_READING: ReadingPrefs = { font: 'serif', size: 'medium', measure: 'normal' }
export const DEFAULT_LEARNING: LearningPrefs = { autoMarkLearning: true, defaultView: 'full' }

function pick<T extends string>(value: unknown, allowed: readonly T[], fallback: T): T {
  return allowed.includes(value as T) ? (value as T) : fallback
}

export function sanitizeReading(raw: unknown): ReadingPrefs {
  const r = (raw ?? {}) as Partial<ReadingPrefs>
  return {
    font: pick(r.font, ['serif', 'sans'] as const, DEFAULT_READING.font),
    size: pick(r.size, ['small', 'medium', 'large'] as const, DEFAULT_READING.size),
    measure: pick(r.measure, ['narrow', 'normal', 'wide'] as const, DEFAULT_READING.measure),
  }
}

export function sanitizeLearning(raw: unknown): LearningPrefs {
  const r = (raw ?? {}) as Partial<LearningPrefs>
  return {
    autoMarkLearning:
      typeof r.autoMarkLearning === 'boolean' ? r.autoMarkLearning : DEFAULT_LEARNING.autoMarkLearning,
    defaultView: pick(r.defaultView, ['full', 'study'] as const, DEFAULT_LEARNING.defaultView),
  }
}

export function sanitizeTheme(raw: unknown): ThemeName {
  return pick(raw, THEMES.map((t) => t.id), 'system')
}

export const EMPTY_USER_STATE: UserState = {
  version: 1,
  theme: 'system',
  reading: { ...DEFAULT_READING },
  learning: { ...DEFAULT_LEARNING },
  sidebarHidden: false,
  recentTopics: [],
  capstoneTasks: {},
  topics: {},
  problems: {},
  notes: {},
  bookmarks: [],
  topicOverlays: {},
  customTopics: {},
  currentFocus: {},
  dsaListViews: {},
}

export type ExportPayload = {
  app: 'se-prep'
  exportedAt: string
  state: UserState
}

export function exportUserState(state: UserState): string {
  const payload: ExportPayload = {
    app: 'se-prep',
    exportedAt: new Date().toISOString(),
    state,
  }
  return JSON.stringify(payload, null, 2)
}

function sanitizeOverlay(raw: unknown): TopicOverlay {
  if (!raw || typeof raw !== 'object') return {}
  const o = raw as Record<string, unknown>
  const out: TopicOverlay = {}
  for (const key of [
    'keyTakeaways',
    'quickRevision',
    'patternRecognition',
    'commonMistakes',
    'failureModes',
    'variations',
    'extraPoints',
  ] as const) {
    const val = o[key]
    if (Array.isArray(val)) {
      out[key] = val.filter((x): x is string => typeof x === 'string' && x.trim().length > 0)
    }
  }
  return out
}

function sanitizeCustomTopic(raw: unknown): CustomTopic | null {
  if (!raw || typeof raw !== 'object') return null
  const t = raw as Record<string, unknown>
  if (typeof t.id !== 'string' || typeof t.title !== 'string') return null
  if (!['A', 'B', 'C', 'D', 'E'].includes(String(t.track))) return null
  const priority = t.priority === 'tier1' || t.priority === 'tier2' || t.priority === 'tier3'
    ? t.priority
    : 'tier2'
  const executionPriority =
    t.executionPriority === 'p0' ||
    t.executionPriority === 'p1' ||
    t.executionPriority === 'p2' ||
    t.executionPriority === 'later'
      ? t.executionPriority
      : 'p2'
  const months = Array.isArray(t.targetMonths)
    ? t.targetMonths.filter((n): n is number => typeof n === 'number')
    : [1]
  const track = t.track as CustomTopic['track']
  return {
    id: t.id,
    title: t.title,
    track,
    sectionId:
      typeof t.sectionId === 'string' && t.sectionId.trim()
        ? t.sectionId.trim()
        : `CUSTOM-${track}`,
    sectionTitle: typeof t.sectionTitle === 'string' ? t.sectionTitle : 'My Topics',
    priority,
    executionPriority,
    targetMonths: months.length ? months : [1],
    tags: Array.isArray(t.tags) ? t.tags.filter((x): x is string => typeof x === 'string') : [],
    whatIsIt: typeof t.whatIsIt === 'string' ? t.whatIsIt : undefined,
    whyExists: typeof t.whyExists === 'string' ? t.whyExists : undefined,
    mentalModel: typeof t.mentalModel === 'string' ? t.mentalModel : undefined,
    keyTakeaways: Array.isArray(t.keyTakeaways)
      ? t.keyTakeaways.filter((x): x is string => typeof x === 'string')
      : [],
    quickRevision: Array.isArray(t.quickRevision)
      ? t.quickRevision.filter((x): x is string => typeof x === 'string')
      : [],
    createdAt: typeof t.createdAt === 'string' ? t.createdAt : new Date().toISOString(),
    updatedAt: typeof t.updatedAt === 'string' ? t.updatedAt : new Date().toISOString(),
  }
}

function sanitizeRevisionSlot(raw: unknown): RevisionSlot | null {
  if (!raw || typeof raw !== 'object') return null
  const slot = raw as Record<string, unknown>
  if (typeof slot.id !== 'string' || typeof slot.date !== 'string') return null
  if (!/^\d{4}-\d{2}-\d{2}$/.test(slot.date)) return null
  return {
    id: slot.id,
    name: typeof slot.name === 'string' ? slot.name : slot.id,
    task: typeof slot.task === 'string' ? slot.task : '',
    date: slot.date,
    completedAt: typeof slot.completedAt === 'string' ? slot.completedAt : undefined,
    clashBumped: slot.clashBumped === true ? true : undefined,
  }
}

function sanitizeTopicProgressMap(
  raw: UserState['topics'] | undefined,
): Record<string, TopicProgress> {
  const out: Record<string, TopicProgress> = {}
  for (const [id, progress] of Object.entries(raw ?? {})) {
    if (!progress || typeof progress !== 'object') continue
    const schedule = Array.isArray(progress.revisionSchedule)
      ? progress.revisionSchedule
          .map(sanitizeRevisionSlot)
          .filter((slot): slot is RevisionSlot => Boolean(slot))
      : []
    out[id] = {
      ...progress,
      revisionSchedule: schedule,
    }
  }
  return out
}

export function importUserState(json: string): UserState {
  const parsed = JSON.parse(json) as ExportPayload | UserState
  const state = 'state' in parsed && parsed.app === 'se-prep' ? parsed.state : (parsed as UserState)

  if (!state || state.version !== 1) {
    throw new Error('Unsupported or invalid export format')
  }

  const topicOverlays: Record<string, TopicOverlay> = {}
  const rawOverlays = state.topicOverlays ?? {}
  for (const [id, overlay] of Object.entries(rawOverlays)) {
    topicOverlays[id] = sanitizeOverlay(overlay)
  }

  const customTopics: Record<string, CustomTopic> = {}
  const rawCustom = state.customTopics ?? {}
  for (const [id, topic] of Object.entries(rawCustom)) {
    const cleaned = sanitizeCustomTopic(topic)
    if (cleaned) customTopics[id] = cleaned
  }

  return {
    version: 1,
    theme: sanitizeTheme(state.theme),
    reading: sanitizeReading(state.reading),
    learning: sanitizeLearning(state.learning),
    sidebarHidden: state.sidebarHidden === true,
    recentTopics: Array.isArray(state.recentTopics)
      ? state.recentTopics.filter((x): x is string => typeof x === 'string').slice(0, 20)
      : [],
    capstoneTasks: Object.fromEntries(
      Object.entries(state.capstoneTasks ?? {}).filter(([k, v]) => typeof k === 'string' && v === true),
    ) as Record<string, true>,
    interviewDate:
      typeof state.interviewDate === 'string' &&
      /^\d{4}-\d{2}-\d{2}$/.test(state.interviewDate)
        ? state.interviewDate
        : undefined,
    topics: sanitizeTopicProgressMap(state.topics),
    problems: state.problems ?? {},
    notes: state.notes ?? {},
    bookmarks: state.bookmarks ?? [],
    topicOverlays,
    customTopics,
    currentFocus: state.currentFocus ?? {},
    lastLocation: sanitizeLastLocation(state.lastLocation),
    dsaListViews: sanitizeDsaListViews(state.dsaListViews),
  }
}

export function sanitizeLastLocation(raw: unknown): LastLocation | undefined {
  const r = raw as Partial<LastLocation> | null | undefined
  if (!r || typeof r.path !== 'string' || !r.path.startsWith('/') || r.path.startsWith('//')) return undefined
  return {
    path: r.path,
    section: typeof r.section === 'string' && r.section ? r.section : undefined,
    scrollTop: typeof r.scrollTop === 'number' && r.scrollTop > 0 ? Math.round(r.scrollTop) : undefined,
    at: typeof r.at === 'string' ? r.at : new Date(0).toISOString(),
  }
}

export const DEFAULT_DSA_FILTERS: DsaListFilters = {
  layout: 'roadmap',
  showTopics: false,
  source: '',
  roadmapTopic: '',
  level: '',
  status: '',
  query: '',
  coreOnly: false,
  unsolved: false,
  needsRevision: false,
  solvedIndependently: false,
  solvedWithHints: false,
}

export function sanitizeDsaListViews(raw: unknown): Record<string, DsaListView> {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {}
  const views: Record<string, DsaListView> = {}
  for (const [topic, value] of Object.entries(raw)) {
    const v = value as Partial<DsaListView> | null
    if (!v || typeof v !== 'object') continue
    // Keep each saved filter only when it has the same type as its default.
    const given = (v.filters ?? {}) as Record<string, unknown>
    const filters = Object.fromEntries(
      Object.entries(DEFAULT_DSA_FILTERS).map(([k, d]) => [k, typeof given[k] === typeof d ? given[k] : d]),
    ) as DsaListFilters
    // Saved before the Practice layout existed: `grouped` told Roadmap and List apart.
    filters.layout = pick(filters.layout, ['roadmap', 'list', 'practice'] as const, 'roadmap')
    if (given.layout === undefined && given.grouped === false) filters.layout = 'list'
    filters.source = pick(filters.source, ['', 'cses', 'neetcode250'] as const, '')
    views[topic] = {
      filters,
      scrollTop: typeof v.scrollTop === 'number' && v.scrollTop > 0 ? Math.round(v.scrollTop) : 0,
      problemId: typeof v.problemId === 'string' && v.problemId ? v.problemId : undefined,
      offset: typeof v.offset === 'number' && Number.isFinite(v.offset) ? Math.round(v.offset) : undefined,
    }
  }
  return views
}
