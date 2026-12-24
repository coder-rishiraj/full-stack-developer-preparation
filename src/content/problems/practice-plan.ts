/**
 * Mixed practice order: for readers who know the topics and want to keep all of them fresh.
 *
 * A round takes one problem from each interview area and then starts again. Every area keeps its
 * place in the round, so the same topic comes back after a full round, 1–2 weeks at 2–3 problems
 * a day. Neighbouring areas need different ideas on purpose.
 */
import type { DsaProblem } from '@/domain/types'
import { ROADMAP, ROADMAP_TOPICS } from './dsa-roadmap'

/** Interview areas in round order, as roadmap topic ids. Small, related topics share an area. */
export const INTERVIEW_AREAS: string[][] = [
  ['hashing-maps-sets', 'frequency-counting-anagrams'],
  ['binary-trees'],
  ['two-pointers'],
  ['1d-dynamic-programming'],
  ['stacks-queues'],
  ['graph-traversal-bfs-dfs'],
  ['binary-search-on-sorted-data'],
  ['linked-lists'],
  ['greedy-algorithms'],
  ['backtracking', 'recursion-divide-and-conquer'],
  ['sliding-window', 'monotonic-deque'],
  ['heaps-priority-queues'],
  ['grid-matrix-dp', 'interval-game-dp'],
  ['bit-manipulation-basics'],
  ['topological-sort-dags'],
  ['arrays-traversal-in-place-updates', 'matrix-traversal-manipulation'],
  ['binary-search-trees', 'tree-construction-serialization'],
  ['intervals-sweep-line'],
  ['string-sequence-dp'],
  ['monotonic-stack'],
  ['shortest-paths'],
  ['prefix-sums-prefix-states'],
  ['tries', 'string-matching-hashing-kmp-z'],
  ['knapsack-subset-sum-dp'],
  ['union-find-dsu', 'minimum-spanning-trees'],
  ['string-basics', 'sorting-ordering', 'math-number-manipulation-basics', 'programming-fundamentals-simulation'],
  ['binary-search-on-the-answer', 'ordered-sets-multisets'],
]

const INTERVIEW_TOPICS = new Set(INTERVIEW_AREAS.flat())

/** Topics that interviews rarely ask. They take the place of an area that has no problems left. */
const ADVANCED_AREAS: string[][] = ROADMAP_TOPICS.filter((t) => !INTERVIEW_TOPICS.has(t.id)).map((t) => [t.id])

export function isInterviewTopic(problemId: string): boolean {
  return INTERVIEW_TOPICS.has(ROADMAP[problemId]?.topicId ?? '')
}

/** A pass through the areas with fewer problems than this continues into the next one. */
const MIN_ROUND = 12

/** Splits the given problems into rounds. Every problem appears exactly once. */
export function practiceRounds(problems: DsaProblem[]): DsaProblem[][] {
  const byTopic = new Map<string, DsaProblem[]>()
  for (const p of problems) {
    const topic = ROADMAP[p.id]?.topicId
    if (topic) byTopic.set(topic, [...(byTopic.get(topic) ?? []), p])
  }
  // Real interview questions (NeetCode) first, then CSES; each from easiest to hardest.
  const queue = (area: string[]) =>
    area
      .flatMap((t) => byTopic.get(t) ?? [])
      .sort((a, b) => Number(a.source === 'cses') - Number(b.source === 'cses') || ROADMAP[a.id].score - ROADMAP[b.id].score)
  // The largest topics first, so that none is left over on its own at the end.
  const waiting = ADVANCED_AREAS.map(queue)
    .filter((q) => q.length > 0)
    .sort((a, b) => b.length - a.length)
  const slots = INTERVIEW_AREAS.map(queue)

  const rounds: DsaProblem[][] = []
  for (;;) {
    const pass: DsaProblem[] = []
    slots.forEach((slot, i) => {
      if (slot.length === 0) slots[i] = waiting.shift() ?? []
      const next = slots[i].shift()
      if (next) pass.push(next)
    })
    if (pass.length === 0) return rounds
    const last = rounds[rounds.length - 1]
    if (last && last.length < MIN_ROUND) last.push(...pass)
    else rounds.push(pass)
  }
}
