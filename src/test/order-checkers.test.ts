import { describe, expect, test } from 'vitest'
import { ORDER_CHECKS, type OrderCheck } from '@/runner/order-checkers'

const judge = (kind: OrderCheck, input: string, output: string) => ORDER_CHECKS[kind](input, output)?.ok

describe('orders that are checked by rule', () => {
  test('topological-order: every course once, requirements first', () => {
    const g = '5 3\n1 2\n3 1\n4 5\n'
    expect(judge('topological-order', g, '3 4 1 5 2\n')).toBe(true)
    expect(judge('topological-order', g, '4 5 3 1 2\n')).toBe(true)
    expect(judge('topological-order', g, '1 3 2 4 5\n')).toBe(false)
    expect(judge('topological-order', g, '3 1 2 4\n')).toBe(false)
    expect(judge('topological-order', g, '3 1 2 4 4\n')).toBe(false)
    expect(judge('topological-order', g, '3 1 2 4 6\n')).toBe(false)
    expect(judge('topological-order', g, 'IMPOSSIBLE\n')).toBe(false)
    expect(judge('topological-order', '2 2\n1 2\n2 1\n', 'IMPOSSIBLE\n')).toBe(true)
    expect(judge('topological-order', '2 2\n1 2\n2 1\n', '1 2\n')).toBe(false)
  })

  test('directed-cycle: follows the directions', () => {
    const g = '4 5\n1 3\n2 1\n2 4\n3 2\n3 4\n'
    expect(judge('directed-cycle', g, '4\n2 1 3 2\n')).toBe(true)
    expect(judge('directed-cycle', g, '4\n1 3 2 1\n')).toBe(true)
    expect(judge('directed-cycle', g, '4\n2 3 1 2\n')).toBe(false) // against the arrows
    expect(judge('directed-cycle', g, '3\n2 1 3\n')).toBe(false) // not closed
    expect(judge('directed-cycle', g, '7\n2 1 3 2 1 3 2\n')).toBe(false) // twice around
    expect(judge('directed-cycle', g, 'IMPOSSIBLE\n')).toBe(false)
    expect(judge('directed-cycle', '2 2\n1 2\n2 1\n', '3\n1 2 1\n')).toBe(true) // two cities are enough here
    expect(judge('directed-cycle', '2 1\n1 2\n', 'IMPOSSIBLE\n')).toBe(true)
    expect(judge('directed-cycle', '2 1\n1 2\n', '1\n1\n')).toBe(false)
  })

  test('longest-route: as many cities as possible', () => {
    const g = '5 5\n1 2\n2 5\n1 3\n3 4\n4 5\n'
    expect(judge('longest-route', g, '4\n1 3 4 5\n')).toBe(true)
    expect(judge('longest-route', g, '3\n1 2 5\n')).toBe(false)
    expect(judge('longest-route', g, '3\n3 4 5\n')).toBe(false)
    expect(judge('longest-route', g, 'IMPOSSIBLE\n')).toBe(false)
    // City 3 has a longer way behind it, but cannot be reached from 1.
    expect(judge('longest-route', '4 3\n3 2\n2 4\n1 4\n', '2\n1 4\n')).toBe(true)
    expect(judge('longest-route', '3 1\n2 3\n', 'IMPOSSIBLE\n')).toBe(true)
    expect(judge('longest-route', '3 1\n2 3\n', '2\n2 3\n')).toBe(false)
  })

  test('acyclic-edges: the same edges without a cycle', () => {
    const g = '3 3\n1 2\n2 3\n3 1\n'
    expect(judge('acyclic-edges', g, '1 2\n3 2\n3 1\n')).toBe(true)
    expect(judge('acyclic-edges', g, '1 3\n1 2\n2 3\n')).toBe(true)
    expect(judge('acyclic-edges', g, '1 2\n2 3\n3 1\n')).toBe(false)
    expect(judge('acyclic-edges', g, '1 2\n2 3\n')).toBe(false)
    expect(judge('acyclic-edges', g, '1 2\n1 2\n1 3\n')).toBe(false)
    expect(judge('acyclic-edges', '2 2\n1 2\n2 1\n', '1 2\n1 2\n')).toBe(true) // the same edge given twice
    expect(judge('acyclic-edges', '2 2\n1 2\n2 1\n', '1 2\n2 1\n')).toBe(false)
  })

  test('course-order: LeetCode courses from 0, [a, b] means b first', () => {
    const g = 'numCourses = 4\nprerequisites = [[1,0],[2,0],[3,1],[3,2]]\n'
    expect(judge('course-order', g, '[0, 1, 2, 3]\n')).toBe(true)
    expect(judge('course-order', g, 'log\n[0,2,1,3]\n')).toBe(true)
    expect(judge('course-order', g, '[1, 0, 2, 3]\n')).toBe(false)
    expect(judge('course-order', g, '[0, 1, 1, 3]\n')).toBe(false)
    expect(judge('course-order', g, '[0, 1, 2]\n')).toBe(false)
    expect(judge('course-order', g, '[]\n')).toBe(false)
    expect(judge('course-order', 'numCourses = 2\nprerequisites = [[1,0],[0,1]]\n', '[]\n')).toBe(true)
    expect(judge('course-order', 'numCourses = 2\nprerequisites = [[1,0],[0,1]]\n', '[0, 1]\n')).toBe(false)
    expect(judge('course-order', 'numCourses = 1\nprerequisites = []\n', '[0]\n')).toBe(true)
  })

  test('condition-matrix: each number once, conditions hold', () => {
    const g = 'k = 3\nrowConditions = [[1,2],[3,2]]\ncolConditions = [[2,1],[3,2]]\n'
    expect(judge('condition-matrix', g, '[[3, 0, 0], [0, 0, 1], [0, 2, 0]]\n')).toBe(true)
    expect(judge('condition-matrix', g, '[[0, 0, 1], [3, 0, 0], [0, 2, 0]]\n')).toBe(true)
    expect(judge('condition-matrix', g, '[[3, 0, 1], [0, 0, 0], [0, 2, 0]]\n')).toBe(true) // two in one row
    expect(judge('condition-matrix', g, '[[0, 2, 0], [0, 0, 1], [3, 0, 0]]\n')).toBe(false)
    expect(judge('condition-matrix', g, '[[1, 0, 0], [0, 0, 3], [0, 2, 0]]\n')).toBe(false)
    expect(judge('condition-matrix', g, '[[3, 0, 0], [0, 0, 1], [0, 0, 0]]\n')).toBe(false)
    expect(judge('condition-matrix', g, '[[3, 0, 0], [0, 0, 1], [0, 2, 2]]\n')).toBe(false)
    expect(judge('condition-matrix', g, '[]\n')).toBe(false)
    const loop = 'k = 3\nrowConditions = [[1,2],[2,3],[3,1],[2,3]]\ncolConditions = [[2,1]]\n'
    expect(judge('condition-matrix', loop, '[]\n')).toBe(true)
    expect(judge('condition-matrix', loop, '[[1, 0, 0], [0, 2, 0], [0, 0, 3]]\n')).toBe(false)
  })

  test('alien-order: letters that explain the order of the words', () => {
    const g = 'words = ["hrn","hrf","er","enn","rfnn"]\n'
    expect(judge('alien-order', g, '"hernf"\n')).toBe(true)
    expect(judge('alien-order', g, '"hrenf"\n')).toBe(false)
    expect(judge('alien-order', g, '"hern"\n')).toBe(false)
    expect(judge('alien-order', g, '"hernff"\n')).toBe(false)
    expect(judge('alien-order', g, '""\n')).toBe(false)
    expect(judge('alien-order', 'words = ["z","o"]\n', '"zo"\n')).toBe(true)
    expect(judge('alien-order', 'words = ["ab","c"]\n', '"bac"\n')).toBe(true)
    expect(judge('alien-order', 'words = ["abc","ab"]\n', '""\n')).toBe(true) // the longer word stands first
    expect(judge('alien-order', 'words = ["abc","ab"]\n', '"abc"\n')).toBe(false)
    expect(judge('alien-order', 'words = ["z","x","z"]\n', '""\n')).toBe(true)
  })

  test('negative-cycle: closed, real edges, sum below zero', () => {
    const g = '4 5\n1 2 1\n2 4 1\n3 1 1\n4 1 -3\n4 3 -2\n'
    expect(judge('negative-cycle', g, 'YES\n1 2 4 1\n')).toBe(true)
    expect(judge('negative-cycle', g, 'YES\n4 1 2 4\n')).toBe(true)
    expect(judge('negative-cycle', g, 'YES\n1 2 4 3 1\n')).toBe(false) // sum 1
    expect(judge('negative-cycle', g, 'YES\n1 4 2 1\n')).toBe(false) // against the arrows
    expect(judge('negative-cycle', g, 'YES\n1 2 4\n')).toBe(false) // not closed
    expect(judge('negative-cycle', g, 'YES\n')).toBe(false)
    expect(judge('negative-cycle', g, 'NO\n')).toBe(false)
    expect(judge('negative-cycle', '1 1\n1 1 -1\n', 'YES\n1 1\n')).toBe(true)
    expect(judge('negative-cycle', '2 2\n1 2 0\n2 1 0\n', 'NO\n')).toBe(true) // zero is not negative
    expect(judge('negative-cycle', '3 3\n1 2 5\n1 2 -4\n2 1 3\n', 'YES\n1 2 1\n')).toBe(true) // the cheaper copy counts
  })
  test('same sum subsets', () => {
    const input = '6\n1 2 3 5 7 8\n'
    expect(judge('same-sum-subsets', input, '2\n2 3\n1\n5\n')).toBe(true)
    expect(judge('same-sum-subsets', input, '1\n8\n2\n1 7\n')).toBe(true) // another valid answer
    expect(judge('same-sum-subsets', input, '2\n2 3\n1\n7\n')).toBe(false) // different sums
    expect(judge('same-sum-subsets', input, '1\n5\n1\n5\n')).toBe(false) // not disjoint
    expect(judge('same-sum-subsets', input, '2\n1 4\n1\n5\n')).toBe(false) // 4 is not in the set
    expect(judge('same-sum-subsets', input, '0\n0\n')).toBe(false) // empty subsets
    expect(judge('same-sum-subsets', input, '2\n2 3\n1\n5 7\n')).toBe(false) // something left over
    expect(judge('same-sum-subsets', input, 'IMPOSSIBLE\n')).toBe(false)
    expect(judge('same-sum-subsets', '3\n1 2 4\n', 'IMPOSSIBLE\n')).toBe(true) // outside the limits, really impossible
  })

  test('any common subsequence', () => {
    const input = '4 4\n1 2 1 3\n2 1 3 1\n'
    expect(judge('any-common-subsequence', input, '3\n2 1 3\n')).toBe(true)
    expect(judge('any-common-subsequence', '2 2\n1 2\n2 1\n', '1\n1\n')).toBe(true)
    expect(judge('any-common-subsequence', '2 2\n1 2\n2 1\n', '1\n2\n')).toBe(true) // another valid answer
    expect(judge('any-common-subsequence', input, '2\n1 3\n')).toBe(false) // too short
    expect(judge('any-common-subsequence', input, '3\n1 2 1\n')).toBe(false) // not in the second array
    expect(judge('any-common-subsequence', input, '3\n1 3\n')).toBe(false) // a value is missing
    expect(judge('any-common-subsequence', '1 1\n1\n2\n', '0\n\n')).toBe(true) // nothing in common
  })

  test('longest palindrome', () => {
    expect(judge('longest-palindrome', 's = "babad"', '"bab"')).toBe(true)
    expect(judge('longest-palindrome', 's = "babad"', '"aba"')).toBe(true) // another valid answer
    expect(judge('longest-palindrome', 's = "cbbd"', '"bb"')).toBe(true)
    expect(judge('longest-palindrome', 's = "cbbd"', '"b"')).toBe(false) // too short
    expect(judge('longest-palindrome', 's = "babad"', '"bad"')).toBe(false) // no palindrome
    expect(judge('longest-palindrome', 's = "babad"', '"aaa"')).toBe(false) // not in s
  })

  test('centroid', () => {
    const input = '5\n1 2\n2 3\n3 4\n3 5\n'
    expect(judge('centroid', input, '3\n')).toBe(true)
    expect(judge('centroid', input, '2\n')).toBe(false) // 3 nodes behind node 3
    expect(judge('centroid', input, '1\n')).toBe(false)
    expect(judge('centroid', input, '6\n')).toBe(false)
    expect(judge('centroid', input, '3 2\n')).toBe(false)
    expect(judge('centroid', '4\n1 2\n2 3\n3 4\n', '2\n')).toBe(true)
    expect(judge('centroid', '4\n1 2\n2 3\n3 4\n', '3\n')).toBe(true) // two centroids
    expect(judge('centroid', '1\n', '1\n')).toBe(true)
  })

  test('offices', () => {
    const input = '5 3\n1 2\n2 3\n3 4\n3 5\n'
    expect(judge('offices', input, '2\n1 4\n')).toBe(true)
    expect(judge('offices', input, '2\n5 1\n')).toBe(true) // another valid answer
    expect(judge('offices', input, '1\n3\n')).toBe(false) // too few
    expect(judge('offices', input, '2\n4 5\n')).toBe(false) // distance 2
    expect(judge('offices', input, '2\n1 1\n')).toBe(false)
    expect(judge('offices', input, '2\n1\n')).toBe(false)
    expect(judge('offices', '1 5\n', '1\n1\n')).toBe(true)
  })

  test('offices: the best number agrees with trying every set on small trees', () => {
    let seed = 7
    const random = (k: number) => (seed = (seed * 48271) % 2147483647) % k
    for (let round = 0; round < 400; round++) {
      const n = 1 + random(9)
      const d = 1 + random(6)
      const edges = Array.from({ length: n - 1 }, (_, i) => [1 + random(i + 1), i + 2])
      const dist = Array.from({ length: n + 1 }, (_, a) => Array.from({ length: n + 1 }, (_, b): number => (a === b ? 0 : 99)))
      for (const [a, b] of edges) dist[a][b] = dist[b][a] = 1
      for (let k = 1; k <= n; k++) for (let a = 1; a <= n; a++) for (let b = 1; b <= n; b++) dist[a][b] = Math.min(dist[a][b], dist[a][k] + dist[k][b])
      let best: number[] = []
      for (let set = 1; set < 1 << n; set++) {
        const cities = Array.from({ length: n }, (_, i) => i + 1).filter((c) => set & (1 << (c - 1)))
        if (cities.length > best.length && cities.every((a) => cities.every((b) => a === b || dist[a][b] >= d))) best = cities
      }
      const input = `${n} ${d}\n${edges.map((e) => e.join(' ')).join('\n')}\n`
      expect(judge('offices', input, `${best.length}\n${best.join(' ')}\n`), input).toBe(true)
      if (best.length > 1) expect(judge('offices', input, `${best.length - 1}\n${best.slice(1).join(' ')}\n`), input).toBe(false)
    }
  })
})

const official = import.meta.glob<{ tests: { input: string; output: string | null }[] }>(
  [
    '../../public/tests/cses/cses-{course-schedule,round-trip-ii,longest-flight-route,acyclic-graph-edges,cycle-finding,same-sum-subsets,longest-common-subsequence,finding-a-centroid,creating-offices}.json',
    '../../public/tests/leetcode/nc-{course-schedule-ii,build-matrix-with-conditions}.json',
  ],
  { eager: true, import: 'default' },
)
const KINDS: Record<string, OrderCheck> = {
  'cses-course-schedule': 'topological-order',
  'cses-round-trip-ii': 'directed-cycle',
  'cses-longest-flight-route': 'longest-route',
  'cses-acyclic-graph-edges': 'acyclic-edges',
  'cses-cycle-finding': 'negative-cycle',
  'cses-same-sum-subsets': 'same-sum-subsets',
  'cses-longest-common-subsequence': 'any-common-subsequence',
  'cses-finding-a-centroid': 'centroid',
  'cses-creating-offices': 'offices',
  'nc-course-schedule-ii': 'course-order',
  'nc-build-matrix-with-conditions': 'condition-matrix',
}

test('the official answers pass', () => {
  expect(Object.keys(official)).toHaveLength(11)
  for (const [path, data] of Object.entries(official)) {
    const id = path.split('/').pop()!.replace('.json', '')
    for (const t of data.tests) expect(ORDER_CHECKS[KINDS[id]](t.input, t.output!), id).toMatchObject({ ok: true })
  }
})
