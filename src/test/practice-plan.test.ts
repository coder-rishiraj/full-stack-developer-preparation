import { describe, expect, it } from 'vitest'
import { PROBLEMS, ROADMAP, ROADMAP_TOPICS } from '@/content/problems'
import { INTERVIEW_AREAS, isInterviewTopic, practiceRounds } from '@/content/problems/practice-plan'

const areaOf = (id: string) => INTERVIEW_AREAS.findIndex((topics) => topics.includes(ROADMAP[id].topicId))

describe('mixed practice order', () => {
  const rounds = practiceRounds(PROBLEMS)

  it('names real roadmap topics, each once', () => {
    const ids = new Set(ROADMAP_TOPICS.map((t) => t.id))
    const used = INTERVIEW_AREAS.flat()
    expect(used.filter((t) => !ids.has(t))).toEqual([])
    expect(new Set(used).size).toBe(used.length)
  })

  it('contains every problem exactly once', () => {
    const all = rounds.flat().map((p) => p.id)
    expect(all).toHaveLength(PROBLEMS.length)
    expect(new Set(all).size).toBe(PROBLEMS.length)
  })

  it('starts with full rounds of one problem from each interview area', () => {
    for (const round of rounds.slice(0, 9)) {
      expect(round.map((p) => areaOf(p.id))).toEqual(INTERVIEW_AREAS.map((_, i) => i))
    }
    // Advanced topics only fill places that have become free.
    expect(rounds.slice(0, 9).flat().every((p) => isInterviewTopic(p.id))).toBe(true)
  })

  it('brings an area back exactly one round later while it has problems', () => {
    const flat = rounds.slice(0, 20).flat()
    INTERVIEW_AREAS.forEach((_, area) => {
      const places = flat.flatMap((p, i) => (areaOf(p.id) === area ? [i] : []))
      for (let i = 1; i < places.length; i++) expect(places[i] - places[i - 1]).toBe(INTERVIEW_AREAS.length)
    })
  })

  it('asks the NeetCode questions of an area before its CSES problems', () => {
    INTERVIEW_AREAS.forEach((_, area) => {
      const sources = rounds.flat().filter((p) => areaOf(p.id) === area).map((p) => p.source)
      expect(sources.lastIndexOf('neetcode250')).toBeLessThan(sources.indexOf('cses') === -1 ? Infinity : sources.indexOf('cses'))
    })
  })
})
