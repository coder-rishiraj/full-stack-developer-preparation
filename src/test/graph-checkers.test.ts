import { describe, expect, test } from 'vitest'
import { check } from '@/runner/checkers'
import type { GraphCheck } from '@/runner/graph-checkers'
import { verdict } from '@/runner/practice-check'

const judge = (kind: GraphCheck, input: string, output: string) => check({ check: kind, format: 'stdin' }, input, output, undefined)?.ok

describe('graph answers that are checked by rule', () => {
  test('route: a shortest route from 1 to n', () => {
    const g = '5 5\n1 2\n1 3\n1 4\n2 3\n5 4\n'
    expect(judge('route', g, '3\n1 4 5\n')).toBe(true)
    expect(judge('route', g, '2\n1 5\n')).toBe(false) // no such connection
    expect(judge('route', g, '3\n1 4\n')).toBe(false) // wrong count
    expect(judge('route', g, '3\n5 4 1\n')).toBe(false) // backwards
    expect(judge('route', g, 'IMPOSSIBLE\n')).toBe(false)
    const square = '4 4\n1 2\n2 4\n1 3\n3 4\n'
    expect(judge('route', square, '3\n1 2 4\n')).toBe(true)
    expect(judge('route', square, '3\n1 3 4\n')).toBe(true)
    expect(judge('route', '4 4\n1 2\n2 3\n3 4\n2 4\n', '4\n1 2 3 4\n')).toBe(false) // not shortest
    expect(judge('route', '3 1\n1 2\n', 'IMPOSSIBLE\n')).toBe(true)
    expect(judge('route', '3 1\n1 2\n', '2\n1 3\n')).toBe(false)
    expect(judge('route', 'abc', '1\n')).toBeUndefined()
  })

  test('labyrinth: a shortest path from A to B', () => {
    const map = '3 4\n....\n.A.B\n....\n'
    expect(judge('labyrinth', map, 'YES\n2\nRR\n')).toBe(true)
    expect(judge('labyrinth', map, 'YES\n4\nURRD\n')).toBe(false) // longer
    expect(judge('labyrinth', map, 'YES\n3\nRR\n')).toBe(false) // wrong length
    expect(judge('labyrinth', map, 'YES\n2\nRU\n')).toBe(false) // wrong end
    expect(judge('labyrinth', map, 'NO\n')).toBe(false)
    const two = '2 2\nA.\n.B\n'
    expect(judge('labyrinth', two, 'YES\n2\nRD\n')).toBe(true)
    expect(judge('labyrinth', two, 'YES\n2\nDR\n')).toBe(true)
    expect(judge('labyrinth', two, 'YES\n2\nUR\n')).toBe(false) // leaves the map
    expect(judge('labyrinth', '1 3\nA#B\n', 'YES\n2\nRR\n')).toBe(false) // wall
    expect(judge('labyrinth', '1 3\nA#B\n', 'NO\n')).toBe(true)
  })

  test('monsters: a safe path to the border', () => {
    const map = '5 8\n########\n#M..A..#\n#.#.M#.#\n#M#..#..\n#.######\n'
    expect(judge('monsters', map, 'YES\n5\nRRDDR\n')).toBe(true)
    expect(judge('monsters', map, 'YES\n4\nRRDD\n')).toBe(false) // not on the border
    expect(judge('monsters', map, 'YES\n7\nRLRRDDR\n')).toBe(false) // caught on the way
    expect(judge('monsters', map, 'NO\n')).toBe(false)
    expect(judge('monsters', '1 1\nA\n', 'YES\n0\n\n')).toBe(true) // already on the border
    expect(judge('monsters', '3 3\n###\n#A#\n###\n', 'NO\n')).toBe(true)
    // The monster reaches the only exit in the same step.
    expect(judge('monsters', '3 4\n####\n#A.M\n####\n', 'NO\n')).toBe(true)
    expect(judge('monsters', '3 4\n####\n#A.M\n####\n', 'YES\n2\nRR\n')).toBe(false)
    // No monster: a detour is allowed.
    expect(judge('monsters', '3 4\n####\n#A..\n####\n', 'YES\n4\nRLRR\n')).toBe(true)
  })

  test('connect-roads: the fewest roads that connect everything', () => {
    const g = '4 2\n1 2\n3 4\n'
    expect(judge('connect-roads', g, '1\n2 3\n')).toBe(true)
    expect(judge('connect-roads', g, '1\n4 1\n')).toBe(true)
    expect(judge('connect-roads', g, '1\n1 2\n')).toBe(false) // connected already
    expect(judge('connect-roads', g, '2\n2 3\n1 4\n')).toBe(false) // too many
    expect(judge('connect-roads', g, '1\n2\n')).toBe(false)
    expect(judge('connect-roads', '3 0\n', '2\n1 2\n1 2\n')).toBe(false)
    expect(judge('connect-roads', '2 1\n1 2\n', '0\n')).toBe(true)
  })

  test('two-teams: no friends in one team', () => {
    const g = '5 3\n1 2\n1 3\n4 5\n'
    expect(judge('two-teams', g, '1 2 2 1 2\n')).toBe(true)
    expect(judge('two-teams', g, '2 1 1 1 2\n')).toBe(true)
    expect(judge('two-teams', g, '1 2 1 1 2\n')).toBe(false)
    expect(judge('two-teams', g, '1 2 2 1\n')).toBe(false)
    expect(judge('two-teams', g, '1 2 2 1 3\n')).toBe(false)
    expect(judge('two-teams', g, 'IMPOSSIBLE\n')).toBe(false)
    expect(judge('two-teams', '3 3\n1 2\n2 3\n3 1\n', 'IMPOSSIBLE\n')).toBe(true)
  })

  test('round-trip: a cycle', () => {
    const g = '5 6\n1 3\n1 2\n5 3\n1 5\n2 4\n4 5\n'
    expect(judge('round-trip', g, '4\n3 5 1 3\n')).toBe(true)
    expect(judge('round-trip', g, '5\n1 2 4 5 1\n')).toBe(true)
    expect(judge('round-trip', g, '3\n1 3 1\n')).toBe(false) // back over the same road
    expect(judge('round-trip', g, '4\n3 5 1 2\n')).toBe(false) // not closed
    expect(judge('round-trip', g, '4\n3 5 2 3\n')).toBe(false) // no road 5 2
    expect(judge('round-trip', g, '7\n1 3 5 1 2 4 1\n')).toBe(false) // a city twice
    expect(judge('round-trip', g, 'IMPOSSIBLE\n')).toBe(false)
    expect(judge('round-trip', '3 2\n1 2\n2 3\n', 'IMPOSSIBLE\n')).toBe(true)
  })
})

const official = import.meta.glob<{ tests: { input: string; output: string | null }[] }>(
  ['../../public/tests/cses/cses-{message-route,labyrinth,monsters,building-roads,building-teams,round-trip}.json'],
  { eager: true, import: 'default' },
)
const KINDS: Record<string, GraphCheck> = {
  'cses-message-route': 'route',
  'cses-labyrinth': 'labyrinth',
  'cses-monsters': 'monsters',
  'cses-building-roads': 'connect-roads',
  'cses-building-teams': 'two-teams',
  'cses-round-trip': 'round-trip',
}

test('the official answers pass, and are not needed for the verdict', () => {
  expect(Object.keys(official)).toHaveLength(6)
  for (const [path, data] of Object.entries(official)) {
    const id = path.split('/').pop()!.replace('.json', '')
    for (const t of data.tests) {
      expect(check({ check: KINDS[id], format: 'stdin' }, t.input, t.output!, undefined), id).toMatchObject({ ok: true })
      const cses = { source: 'cses' as const, problemId: id, anyAnswer: true, interactive: false }
      expect(verdict(cses, t.input, '7 7 7\n', t.output).result, id).toBe('fail')
    }
  }
})
