export type TrackId = 'A' | 'B' | 'C' | 'D' | 'E'

export type Priority = 'tier1' | 'tier2' | 'tier3'

/** Job-switch urgency; intentionally separate from knowledge importance. */
export type ExecutionPriority = 'p0' | 'p1' | 'p2' | 'later'

export type CurriculumLevel = 'classified-item' | 'nested-concept'

export type TopicKind =
  | 'theory'
  | 'dsa-pattern'
  | 'system-design'
  | 'lld'
  | 'capstone'

export type StudyStatus =
  | 'not_started'
  | 'learning'
  | 'first_pass'
  | 'interview_ready'
  | 'needs_revision'

export type DsaStatus =
  | 'not_attempted'
  | 'attempted'
  | 'could_not_solve'
  | 'solved_with_hint'
  | 'solved_independently'
  | 'revision_due'
  | 'mastered'

export type Confidence = 1 | 2 | 3 | 4 | 5

export type EstimatedDepth = 'shallow' | 'medium' | 'deep'

export type QuizQuestion = {
  prompt: string
  options: string[]
  /** Index into options. */
  answer: number
  explanation: string
}

export type ContentBlock =
  | { type: 'paragraph'; text: string }
  | { type: 'heading'; text: string; level?: 3 | 4 }
  | { type: 'list'; ordered?: boolean; items: string[] }
  | {
      type: 'callout'
      variant?: 'note' | 'warning' | 'tip' | 'important' | 'mistake' | 'interview'
      title?: string
      text: string
    }
  | { type: 'table'; headers: string[]; rows: string[][] }
  | { type: 'code'; language: string; code: string; caption?: string; output?: string }
  | { type: 'mermaid'; diagram: string; caption?: string }
  | { type: 'quiz'; title?: string; questions: QuizQuestion[] }

export type CodeBlock = {
  language: string
  code: string
  caption?: string
}

export type ComplexityTable = {
  best?: string
  average?: string
  worst?: string
  space?: string
  notes?: string
}

export type Tradeoffs = {
  advantages: string[]
  disadvantages: string[]
  alternatives: string[]
  whenToUse: string[]
  whenNotToUse: string[]
}

export type ProductionNotes = {
  performance?: string[]
  scalability?: string[]
  reliability?: string[]
  security?: string[]
  observability?: string[]
  maintainability?: string[]
  cost?: string[]
}

export type InterviewSection = {
  expectations: string[]
  commonQuestions: string[]
  followUps: string[]
  misconceptions: string[]
  traps: string[]
  strongSignals: string[]
}

export type InterviewQ = {
  level: 'basic' | 'intermediate' | 'advanced'
  question: string
  answerHint?: string
}

export type Flashcard = {
  front: string
  back: string
}

export type SystemDesignSections = {
  problem: string
  requirements: { functional: string[]; nonFunctional: string[] }
  scaleAssumptions: string[]
  capacityEstimates: string[]
  api: ContentBlock[]
  dataModel: ContentBlock[]
  highLevelArchitecture: ContentBlock[]
  diagram?: { mermaid: string; caption?: string }
  dataFlow: string[]
  storage: string[]
  caching: string[]
  asyncProcessing: string[]
  scaling: string[]
  consistency: string[]
  reliability: string[]
  failureScenarios: string[]
  security: string[]
  observability: string[]
  bottlenecks: string[]
  alternatives: string[]
  tradeoffs: string[]
  interviewFollowUps: string[]
  evolution: { stage: string; description: string; bottleneck?: string }[]
}

export type TopicMeta = {
  id: string
  track: TrackId
  sectionId: string
  sectionTitle: string
  title: string
  /** Knowledge importance from the source syllabus (red/orange/yellow). */
  priority: Priority
  /** Practical ordering for the current job-switch plan. */
  executionPriority: ExecutionPriority
  /** Nested concepts remain studyable but do not inflate classified-item counts. */
  curriculumLevel: CurriculumLevel
  /** Nested concepts remain browsable without inflating classified counts. */
  parentTopicId?: string
  targetMonths: number[]
  prerequisites: string[]
  relatedTopics: string[]
  nextTopics: string[]
  usedInCapstone?: string
  estimatedDepth: EstimatedDepth
  kind: TopicKind
  tags: string[]
  contentReady: boolean
}

export type TopicContent = {
  /** True when produced by a section template rather than written for this topic. */
  generated?: boolean
  whatIsIt?: string
  whyExists?: string
  mentalModel?: string
  howItWorks?: ContentBlock[]
  architecture?: { mermaid?: string; caption?: string; explanation?: string }
  example?: ContentBlock[]
  implementation?: CodeBlock[]
  internals?: ContentBlock[]
  complexity?: ComplexityTable
  tradeoffs?: Tradeoffs
  failureModes?: string[]
  production?: ProductionNotes
  interview?: InterviewSection
  keyTakeaways: string[]
  interviewQuestions: InterviewQ[]
  flashcards: Flashcard[]
  quickRevision: string[]
  patternRecognition?: string[]
  commonMistakes?: string[]
  variations?: string[]
  templates?: CodeBlock[]
  systemDesign?: SystemDesignSections
}

export type Topic = TopicMeta & { content?: TopicContent }

export type DsaProblem = {
  id: string
  name: string
  source: 'cses' | 'neetcode250'
  sourceUrl: string
  sourceId?: string
  urlVerified: boolean
  /** NeetCode / CSES section slug (e.g. sliding-window, introductory). */
  category: string
  primaryTopic: string
  primaryPattern: string
  secondaryPatterns: string[]
  difficulty: 'easy' | 'medium' | 'hard' | 'unknown'
  priority: Priority
  /** 1-based order within the source list. */
  listOrder: number
}

export type RevisionSlot = {
  id: string
  name: string
  task: string
  /** Calendar date `YYYY-MM-DD` in the local timezone. */
  date: string
  completedAt?: string
  clashBumped?: boolean
}

export type TopicProgress = {
  status: StudyStatus
  confidence: Confidence
  firstStudied?: string
  lastStudied?: string
  lastRevised?: string
  revisionCount: number
  nextRevision?: string
  /** Full Memora-style spaced schedule populated when the topic is first studied. */
  revisionSchedule?: RevisionSlot[]
}

export type ProblemAttempt = {
  at: string
  outcome: DsaStatus
  note?: string
}

export type ProblemProgress = {
  status: DsaStatus
  attempts: number
  solvedIndependently: boolean
  solvedWithHints: boolean
  solutionViewed: boolean
  lastAttempted?: string
  lastSolved?: string
  revisionCount: number
  nextRevision?: string
  confidence: Confidence
  attemptHistory: ProblemAttempt[]
}

/** User-authored bullet points layered on a curriculum (or custom) topic. */
export type TopicOverlay = {
  keyTakeaways?: string[]
  quickRevision?: string[]
  patternRecognition?: string[]
  commonMistakes?: string[]
  failureModes?: string[]
  variations?: string[]
  /** Free-form extra bullets shown as "Your additions". */
  extraPoints?: string[]
}

export type OverlayListField = keyof TopicOverlay

/** User-created topic stored only in personal progress (IndexedDB). */
export type CustomTopic = {
  id: string
  title: string
  track: TrackId
  /** Curriculum section id (e.g. B4.1) or custom section id (CUSTOM-B-…). */
  sectionId: string
  sectionTitle: string
  priority: Priority
  executionPriority: ExecutionPriority
  targetMonths: number[]
  tags: string[]
  whatIsIt?: string
  whyExists?: string
  mentalModel?: string
  keyTakeaways: string[]
  quickRevision: string[]
  createdAt: string
  updatedAt: string
}

export type ThemeName =
  | 'system'
  | 'light'
  | 'dark'
  | 'midnight'
  | 'nord'
  | 'solarized-light'
  | 'solarized-dark'

export type ReadingPrefs = {
  font: 'serif' | 'sans'
  size: 'small' | 'medium' | 'large'
  measure: 'narrow' | 'normal' | 'wide'
}

export type LearningPrefs = {
  /** Opening a lesson moves a not-started topic to "learning". */
  autoMarkLearning: boolean
  /** Which view a topic link opens by default. */
  defaultView: 'full' | 'study'
}

export type UserState = {
  version: 1
  theme: ThemeName
  reading: ReadingPrefs
  learning: LearningPrefs
  /** On wide screens the left panel sits open beside every page until the reader hides it. */
  sidebarHidden: boolean
  /** Most recent first; capped. */
  recentTopics: string[]
  /** Completed capstone checklist items, keyed `<project>:<task text>`. */
  capstoneTasks: Record<string, true>
  /** Optional interview target date `YYYY-MM-DD` — fills Rev 8 on study schedules. */
  interviewDate?: string
  topics: Record<string, TopicProgress>
  problems: Record<string, ProblemProgress>
  notes: Record<string, string>
  bookmarks: string[]
  /** Extra points layered onto curriculum topic ids (and custom topic ids). */
  topicOverlays: Record<string, TopicOverlay>
  /** User-authored topics, keyed by id (`custom-…`). */
  customTopics: Record<string, CustomTopic>
  currentFocus: {
    learning?: string
    upNext?: string
  }
  /** Where the reader last was; reopened when the site is opened again. */
  lastLocation?: LastLocation
  /** Where the reader left the DSA list, keyed by its `?topic=` value (`''` for the full list). */
  dsaListViews: Record<string, DsaListView>
}

/** Roadmap: by topic. List: one table. Practice: mixed across topics, in rounds. */
export type DsaLayout = 'roadmap' | 'list' | 'practice'

export type DsaListFilters = {
  layout: DsaLayout
  /** Names each problem's topic in the Practice layout. */
  showTopics: boolean
  source: '' | DsaProblem['source']
  roadmapTopic: string
  level: string
  status: string
  query: string
  coreOnly: boolean
  unsolved: boolean
  needsRevision: boolean
  solvedIndependently: boolean
  solvedWithHints: boolean
}

export type DsaListView = {
  filters: DsaListFilters
  scrollTop: number
  /** First problem in view, and its distance in px from the top of the scroll area. */
  problemId?: string
  offset?: number
}

export type LastLocation = {
  /** Route path with any query, e.g. `/topics/a1-arraylist/study`. */
  path: string
  /** Id of the heading the reader was at, when the page has headings. */
  section?: string
  /** Scroll offset of the main content, for pages without headings. */
  scrollTop?: number
  at: string
}

export type TrackInfo = {
  id: TrackId
  name: string
  shortName: string
  description: string
  accent: string
}

export type SectionInfo = {
  id: string
  track: TrackId
  title: string
  order: number
}
