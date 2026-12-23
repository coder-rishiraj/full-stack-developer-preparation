import { expect, test } from 'vitest'
import { CONNECTIVITY_CHECKS, type ConnectivityCheck } from '@/runner/connectivity-checkers'
import { check } from '@/runner/checkers'
import { verdict } from '@/runner/practice-check'

const judge = (kind: ConnectivityCheck, input: string, output: string) => check({ check: kind, format: 'stdin' }, input, output, undefined)?.ok

const flights = '4 5\n1 2\n2 3\n3 1\n1 4\n3 4\n'

test('unreachable-pair', () => {
  expect(judge('unreachable-pair', flights, 'NO\n4 2\n')).toBe(true)
  expect(judge('unreachable-pair', flights, 'NO\n4 1\n')).toBe(true)
  expect(judge('unreachable-pair', flights, 'NO\n2 4\n')).toBe(false)
  expect(judge('unreachable-pair', flights, 'NO\n')).toBe(false)
  expect(judge('unreachable-pair', flights, 'YES\n')).toBe(false)
  expect(judge('unreachable-pair', '2 2\n1 2\n2 1\n', 'YES\n')).toBe(true)
  expect(judge('unreachable-pair', '2 2\n1 2\n2 1\n', 'NO\n1 2\n')).toBe(false)
})

test('kingdoms', () => {
  const g = '5 6\n1 2\n2 3\n3 1\n3 4\n4 5\n5 4\n'
  expect(judge('kingdoms', g, '2\n1 1 1 2 2\n')).toBe(true)
  expect(judge('kingdoms', g, '2\n2 2 2 1 1\n')).toBe(true)
  expect(judge('kingdoms', g, '2\n1 1 2 2 2\n')).toBe(false)
  expect(judge('kingdoms', g, '2\n1 1 1 1 1\n')).toBe(false)
  expect(judge('kingdoms', g, '2\n1 1 1 3 3\n')).toBe(false)
  expect(judge('kingdoms', g, '1\n1 1 1 1 1\n')).toBe(false)
  expect(judge('kingdoms', g, '2\n1 1 1 2\n')).toBe(false)
})

test('pizza', () => {
  const wishes = '3 5\n+ 1 + 2\n- 1 + 3\n+ 4 - 2\n'
  expect(judge('pizza', wishes, '- + + + -\n')).toBe(true)
  expect(judge('pizza', wishes, '+ - + - -\n')).toBe(true)
  expect(judge('pizza', wishes, '- - + + -\n')).toBe(false)
  expect(judge('pizza', wishes, '- + + +\n')).toBe(false)
  expect(judge('pizza', wishes, 'IMPOSSIBLE\n')).toBe(false)
  expect(judge('pizza', '2 1\n+ 1 + 1\n- 1 - 1\n', 'IMPOSSIBLE\n')).toBe(true)
  expect(judge('pizza', '2 1\n+ 1 + 1\n- 1 - 1\n', '+\n')).toBe(false)
})

test('strong-orientation', () => {
  const triangle = '3 3\n1 2\n1 3\n2 3\n'
  expect(judge('strong-orientation', triangle, '1 2\n2 3\n3 1\n')).toBe(true)
  expect(judge('strong-orientation', triangle, '2 1\n1 3\n3 2\n')).toBe(true)
  expect(judge('strong-orientation', triangle, '1 2\n1 3\n2 3\n')).toBe(false)
  expect(judge('strong-orientation', triangle, '1 2\n2 1\n3 1\n')).toBe(false)
  expect(judge('strong-orientation', triangle, '1 2\n2 3\n')).toBe(false)
  expect(judge('strong-orientation', triangle, 'IMPOSSIBLE\n')).toBe(false)
  expect(judge('strong-orientation', '3 2\n1 2\n2 3\n', 'IMPOSSIBLE\n')).toBe(true)
  expect(judge('strong-orientation', '4 3\n1 2\n2 3\n3 1\n', 'IMPOSSIBLE\n')).toBe(true)
})

test('new-flights', () => {
  expect(judge('new-flights', flights, '1\n4 2\n')).toBe(true)
  expect(judge('new-flights', flights, '1\n4 1\n')).toBe(true)
  expect(judge('new-flights', flights, '1\n1 4\n')).toBe(false)
  expect(judge('new-flights', flights, '2\n4 1\n4 2\n')).toBe(false)
  expect(judge('new-flights', flights, '0\n')).toBe(false)
  expect(judge('new-flights', '2 2\n1 2\n2 1\n', '0\n')).toBe(true)
})

test('renovation', () => {
  const tree = '5\n1 2\n1 3\n3 4\n3 5\n'
  expect(judge('renovation', tree, '2\n2 4\n4 5\n')).toBe(true)
  expect(judge('renovation', tree, '2\n2 5\n4 1\n')).toBe(true)
  expect(judge('renovation', tree, '2\n4 5\n4 5\n')).toBe(false)
  expect(judge('renovation', tree, '1\n2 4\n')).toBe(false)
  expect(judge('renovation', tree, '3\n2 4\n4 5\n2 5\n')).toBe(false)
})

test('necessary roads and cities in any order', () => {
  const g = '5 5\n1 2\n1 4\n2 4\n3 5\n4 5\n'
  expect(judge('bridge-roads', g, '2\n3 5\n4 5\n')).toBe(true)
  expect(judge('bridge-roads', g, '2\n5 4\n5 3\n')).toBe(true)
  expect(judge('bridge-roads', g, '2\n5 3\n3 5\n')).toBe(false)
  expect(judge('bridge-roads', g, '1\n3 5\n')).toBe(false)
  expect(judge('necessary-cities', g, '2\n5 4\n')).toBe(true)
  expect(judge('necessary-cities', g, '2\n4 4\n')).toBe(false)
  expect(judge('necessary-cities', g, '3\n1 4 5\n')).toBe(false)
  const problem = { source: 'cses' as const, problemId: 'cses-necessary-cities', anyAnswer: false, interactive: false }
  expect(verdict(problem, g, '2\n5 4\n', '2\n4 5\n').result).toBe('pass')
  expect(verdict(problem, g, '1\n5\n', '2\n4 5\n').result).toBe('fail')
})

/** Small random graphs, judged against removing each road or city, and against every small set of new edges. */
test('the counts agree with brute force', () => {
  let seed = 7
  const next = (k: number) => (seed = (seed * 48271) % 2147483647) % k
  const parts = (n: number, edges: number[][], without = 0) => {
    const seen = new Set<number>()
    let count = 0
    for (let v = 1; v <= n; v++) {
      if (seen.has(v) || v === without) continue
      count++
      const list = [v]
      seen.add(v)
      for (const x of list) for (const [a, b] of edges) for (const [p, q] of [[a, b], [b, a]]) if (p === x && q !== without && !seen.has(q)) { seen.add(q); list.push(q) }
    }
    return count
  }
  const strong = (n: number, arrows: number[][]) => {
    for (let v = 1; v <= n; v++) {
      const seen = new Set([v])
      for (const x of seen) for (const [a, b] of arrows) if (a === x) seen.add(b)
      if (seen.size < n) return false
    }
    return true
  }
  for (let round = 0; round < 300; round++) {
    const n = 2 + next(5)
    const all: number[][] = []
    for (let v = 2; v <= n; v++) all.push([1 + next(v - 1), v])
    const treeText = `${n}\n${all.map((e) => e.join(' ')).join('\n')}\n`
    const tree = all.slice()
    for (let a = 1; a <= n; a++) for (let b = a + 1; b <= n; b++) if (next(4) === 0 && !all.some(([p, q]) => p === a && q === b)) all.push([a, b])
    const g = `${n} ${all.length}\n${all.map((e) => e.join(' ')).join('\n')}\n`
    const roads = all.filter((e) => parts(n, all.filter((x) => x !== e)) > 1)
    const cities = Array.from({ length: n }, (_, i) => i + 1).filter((v) => parts(n, all, v) > 1)
    expect(judge('bridge-roads', g, `${roads.length}\n${roads.map((e) => e.join(' ')).join('\n')}\n`), g).toBe(true)
    expect(judge('necessary-cities', g, `${cities.length}\n${cities.join(' ')}\n`), g).toBe(true)
    // Directions: try all of them.
    let found: number[][] | null = null
    for (let mask = 0; mask < 1 << all.length && !found && all.length <= 8; mask++) {
      const arrows = all.map(([a, b], i) => ((mask >> i) & 1 ? [a, b] : [b, a]))
      if (strong(n, arrows)) found = arrows
    }
    if (all.length <= 8) expect(judge('strong-orientation', g, found ? found.map((e) => e.join(' ')).join('\n') : 'IMPOSSIBLE'), g).toBe(true)
    // The fewest additions, tried by size, must be what the checkers call the fewest.
    if (n > 5) continue
    const some = Array.from({ length: n }, (_, a) => Array.from({ length: n }, (_, b) => [a + 1, b + 1])).flat().filter(([a, b]) => a !== b)
    const fewest = (list: number[][], works: (extra: number[][]) => boolean): number[][] => {
      for (let size = 0; ; size++) {
        const pick = (from: number, chosen: number[][]): number[][] | null => {
          if (chosen.length === size) return works(chosen) ? chosen : null
          for (let i = from; i < list.length; i++) {
            const r = pick(i + 1, [...chosen, list[i]])
            if (r) return r
          }
          return null
        }
        const r = pick(0, [])
        if (r) return r
      }
    }
    const print = (extra: number[][]) => `${extra.length}\n${extra.map((e) => e.join(' ')).join('\n')}\n`
    const arrows = all.filter(() => next(3) > 0).map(([a, b]) => (next(2) ? [a, b] : [b, a]))
    const directed = `${n} ${arrows.length}\n${arrows.map((e) => e.join(' ')).join('\n')}\n`
    expect(judge('new-flights', directed, print(fewest(some, (x) => strong(n, [...arrows, ...x])))), directed).toBe(true)
    if (n < 3) continue
    const safe = (x: number[][]) => {
      const net = [...tree, ...x]
      return net.every((e) => parts(n, net.filter((y) => y !== e)) === 1)
    }
    expect(judge('renovation', treeText, print(fewest(some.filter(([a, b]) => a < b), safe))), treeText).toBe(true)
  }
})

const official = import.meta.glob<{ tests: { input: string; output: string | null }[] }>(
  '../../public/tests/cses/cses-{flight-routes-check,planets-and-kingdoms,giant-pizza,strongly-connected-edges,new-flight-routes,network-renovation,necessary-roads,necessary-cities}.json',
  { eager: true, import: 'default' },
)
const KINDS: Record<string, ConnectivityCheck> = {
  'cses-flight-routes-check': 'unreachable-pair',
  'cses-planets-and-kingdoms': 'kingdoms',
  'cses-giant-pizza': 'pizza',
  'cses-strongly-connected-edges': 'strong-orientation',
  'cses-new-flight-routes': 'new-flights',
  'cses-network-renovation': 'renovation',
  'cses-necessary-roads': 'bridge-roads',
  'cses-necessary-cities': 'necessary-cities',
}

test('the official answers pass', () => {
  expect(Object.keys(official)).toHaveLength(8)
  for (const [path, data] of Object.entries(official)) {
    const id = path.split('/').pop()!.replace('.json', '')
    for (const t of data.tests) expect(CONNECTIVITY_CHECKS[KINDS[id]](t.input, t.output!), id).toMatchObject({ ok: true })
  }
})
