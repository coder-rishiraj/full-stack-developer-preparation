import { check, parseValue, sameTokens, sameValues } from './checkers'
import type { ConnectivityCheck } from './connectivity-checkers'
import type { EulerCheck } from './euler-checkers'
import type { FlowCheck } from './flow-checkers'
import type { ConstructionCheck } from './construction-checkers'
import type { GraphCheck } from './graph-checkers'
import type { OrderCheck } from './order-checkers'

/** One test's verdict: pass, fail, or `unknown` (several answers are correct and no checker exists). */
export type TestVerdict = { result: 'pass' | 'fail' | 'unknown'; note?: string }

export type CsesTests = { source: 'cses'; problemId: string; anyAnswer: boolean; interactive: boolean }
export type LeetCodeTests = { source: 'leetcode'; problemId: string; anyOrder: boolean }

type Value = ReturnType<typeof parseValue>

/** Values compared LeetCode-style: decimals to 1e-5, lists optionally in any order. */
function canonical(v: Value, anyOrder: boolean, depth = 0): unknown {
  if (v === undefined || v === null || typeof v === 'string' || typeof v === 'boolean') return v
  if (!Array.isArray(v)) return { num: Math.round(v.num * 1e5) / 1e5 }
  const items = v.map((x) => canonical(x, anyOrder, depth + 1))
  // LeetCode's "any order" is about the answer's elements (and, for groups, each group's own order).
  return anyOrder ? items.map((x) => JSON.stringify(x)).sort() : items
}

function sameValue(output: string, expected: string, anyOrder: boolean): boolean | null {
  const a = parseValue(output.trim())
  const b = parseValue(expected.trim())
  if (b === undefined) return null
  if (a === undefined) return false
  return JSON.stringify(canonical(a, anyOrder)) === JSON.stringify(canonical(b, anyOrder))
}

/** LeetCode's in-place format "k, nums = [1,2,_,_]": compare k and the first k values. */
function sameInPlace(output: string, expected: string, anyOrder: boolean): boolean | null {
  const exp = expected.trim().match(/^(-?\d+),\s*\w+\s*=\s*\[(.*)\]$/)
  if (!exp) return null
  const got = output.trim().match(/^(-?\d+),\s*\w+\s*=\s*\[(.*)\]$/)
  if (!got || got[1] !== exp[1]) return false
  const k = Number(exp[1])
  const want = exp[2].split(',').map((s) => s.trim()).filter((s) => s && s !== '_').slice(0, k)
  const have = got[2].split(',').map((s) => s.trim()).filter(Boolean).slice(0, k)
  if (anyOrder) {
    want.sort()
    have.sort()
  }
  return want.length === have.length && want.every((x, i) => x === have[i])
}

export function verdict(tests: CsesTests | LeetCodeTests, input: string, output: string, expected: string | null): TestVerdict {
  if (expected === null) return { result: 'unknown', note: 'The expected output could not be read from the statement.' }
  if (tests.source === 'cses') {
    if (sameTokens(output, expected)) return { result: 'pass' }
    const checkers: Record<string, 'permutations' | 'two-sets' | 'palindrome' | 'sum-of-2' | 'sum-of-3' | 'sum-of-4' | 'swap-rounds' | 'subarray-constraints' | 'two-stacks' | 'gray-code' | 'common-subsequence' | 'prufer-edges' | 'rooms' | 'shortest-absent' | GraphCheck | OrderCheck | ConnectivityCheck | EulerCheck | FlowCheck | ConstructionCheck> = {
      'cses-permutations': 'permutations',
      'cses-two-sets': 'two-sets',
      'cses-palindrome-reorder': 'palindrome',
      'cses-sum-of-two-values': 'sum-of-2',
      'cses-sum-of-three-values': 'sum-of-3',
      'cses-sum-of-four-values': 'sum-of-4',
      'cses-swap-round-sorting': 'swap-rounds',
      'cses-subarray-sum-constraints': 'subarray-constraints',
      'cses-two-stacks-sorting': 'two-stacks',
      'cses-gray-code': 'gray-code',
      'cses-permutation-subsequence': 'common-subsequence',
      'cses-pr-fer-code': 'prufer-edges',
      'cses-room-allocation': 'rooms',
      'cses-shortest-subsequence': 'shortest-absent',
      'cses-message-route': 'route',
      'cses-labyrinth': 'labyrinth',
      'cses-monsters': 'monsters',
      'cses-building-roads': 'connect-roads',
      'cses-building-teams': 'two-teams',
      'cses-round-trip': 'round-trip',
      'cses-course-schedule': 'topological-order',
      'cses-round-trip-ii': 'directed-cycle',
      'cses-longest-flight-route': 'longest-route',
      'cses-acyclic-graph-edges': 'acyclic-edges',
      'cses-cycle-finding': 'negative-cycle',
      'cses-same-sum-subsets': 'same-sum-subsets',
      'cses-longest-common-subsequence': 'any-common-subsequence',
      'cses-finding-a-centroid': 'centroid',
      'cses-creating-offices': 'offices',
      'cses-flight-routes-check': 'unreachable-pair',
      'cses-planets-and-kingdoms': 'kingdoms',
      'cses-giant-pizza': 'pizza',
      'cses-strongly-connected-edges': 'strong-orientation',
      'cses-new-flight-routes': 'new-flights',
      'cses-network-renovation': 'renovation',
      'cses-necessary-roads': 'bridge-roads',
      'cses-necessary-cities': 'necessary-cities',
      'cses-mail-delivery': 'euler-circuit',
      'cses-teleporters-path': 'euler-path',
      'cses-de-bruijn-sequence': 'de-bruijn',
      'cses-knight-s-tour': 'knights-tour',
      'cses-even-outdegree-edges': 'even-outdegree',
      'cses-split-into-two-paths': 'two-paths',
      'cses-police-chase': 'min-cut',
      'cses-distinct-routes': 'edge-disjoint-routes',
      'cses-school-dance': 'dance-pairs',
      'cses-coin-grid': 'line-cover',
      'cses-task-assignment': 'assignment',
      'cses-distinct-routes-ii': 'cheapest-routes',
      'cses-grid-puzzle-i': 'choose-squares',
      'cses-grid-puzzle-ii': 'best-squares',
      'cses-reversal-sorting': 'sorting-reversals',
      'cses-longest-palindrome': 'longest-palindrome-in-line',
      'cses-repeating-substring': 'longest-repeat',
      'cses-inverse-suffix-array': 'string-of-suffix-array',
      'cses-sum-of-four-squares': 'four-squares',
      'cses-system-of-linear-equations': 'linear-equations',
      'cses-letter-pair-move-game': 'letter-pair-moves',
      'cses-water-containers-moves': 'water-moves',
      'cses-two-array-average': 'best-average',
      'cses-convex-hull': 'convex-hull',
      'cses-raab-game-i': 'raab-game',
      'cses-grid-coloring-i': 'four-letter-grid',
      'cses-grid-coloring-ii': 'three-letter-grid',
      'cses-inverse-inversions': 'k-inversions',
      'cses-monotone-subsequences': 'monotone-permutation',
      'cses-permutation-prime-sums': 'prime-sums',
      'cses-third-permutation': 'third-permutation',
      'cses-chess-tournament': 'chess-games',
      'cses-graph-coloring': 'fewest-colors',
      'cses-filling-trominos': 'trominos',
      'cses-distinct-sums-grid': 'distinct-sums',
      'cses-grid-path-construction': 'grid-path',
      'cses-list-of-sums': 'list-of-sums',
      'cses-binary-subsequences': 'bit-string',
      'cses-replace-with-difference': 'difference-to-zero',
    }
    if (checkers[tests.problemId]) {
      const kind = checkers[tests.problemId]
      const v = check({ check: kind, format: 'stdin' }, input, output, undefined)
      if (v) return { result: v.ok ? 'pass' : 'fail', note: v.message }
    }
    if (tests.anyAnswer) {
      return { result: 'unknown', note: 'This problem accepts any valid answer; yours differs from the official one, so check it against the statement.' }
    }
    return { result: 'fail' }
  }
  const rules: Record<string, 'bst-same-values' | 'reorganized-string' | 'happy-string' | OrderCheck> = {
    'nc-insert-into-a-bst': 'bst-same-values',
    'nc-delete-node-in-a-bst': 'bst-same-values',
    'nc-reorganize-string': 'reorganized-string',
    'nc-longest-happy-string': 'happy-string',
    'nc-course-schedule-ii': 'course-order',
    'nc-build-matrix-with-conditions': 'condition-matrix',
    'nc-alien-dictionary': 'alien-order',
    'nc-longest-palindromic-substring': 'longest-palindrome',
  }
  if (rules[tests.problemId]) {
    const v = check({ check: rules[tests.problemId], format: 'leetcode' }, input, output, undefined)
    if (v) return { result: v.ok ? 'pass' : 'fail', note: v.message }
  }
  const lines = output.split('\n').filter((l) => l.trim())
  const answer = lines.at(-1) ?? ''
  if (tests.problemId === 'nc-find-critical-pseudo-edges-mst' && lines.length) return { result: sameValues(answer, expected, 'two-lists') ? 'pass' : 'fail' }
  const inPlace = sameInPlace(answer, expected, tests.anyOrder)
  const same = inPlace ?? sameValue(answer, expected, tests.anyOrder)
  if (same === null) return { result: 'unknown', note: 'The expected output is not in a form that can be compared automatically.' }
  return same
    ? { result: 'pass', note: lines.length > 1 ? 'Lines printed before the answer are ignored.' : undefined }
    : { result: 'fail' }
}
