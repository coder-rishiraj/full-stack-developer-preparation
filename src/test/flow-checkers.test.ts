import { expect, test } from 'vitest'
import { FLOW_CHECKS, type FlowCheck } from '@/runner/flow-checkers'

const judge = (kind: FlowCheck, input: string, output: string) => FLOW_CHECKS[kind](input, output)?.ok
const lines = (rows: (number | string)[][]) => rows.map((r) => r.join(' ')).join('\n')

function random(seed: number) {
  let s = seed
  return (k: number) => (s = (s * 48271) % 2147483647) % k
}
/** All subsets of `list` with exactly k elements. */
function* choose<T>(list: T[], k: number, from = 0): Generator<T[]> {
  if (!k) yield []
  else for (let i = from; i <= list.length - k; i++) for (const rest of choose(list, k - 1, i + 1)) yield [list[i], ...rest]
}

test('min-cut', () => {
  const g = '4 5\n1 2\n1 3\n2 3\n3 4\n1 4\n'
  expect(judge('min-cut', g, '2\n3 4\n1 4\n')).toBe(true)
  expect(judge('min-cut', g, '2\n4 1\n4 3\n')).toBe(true)
  expect(judge('min-cut', g, '2\n1 2\n1 4\n')).toBe(false)
  expect(judge('min-cut', g, '3\n1 2\n1 3\n1 4\n')).toBe(false)
  expect(judge('min-cut', g, '2\n1 4\n1 4\n')).toBe(false)
  expect(judge('min-cut', '3 1\n1 2\n', '0\n')).toBe(true)
  const next = random(5)
  for (let round = 0; round < 200; round++) {
    const n = 2 + next(4)
    const edges: number[][] = []
    for (let a = 1; a <= n; a++) for (let b = a + 1; b <= n; b++) if (next(3)) edges.push([a, b])
    if (!edges.length) continue
    const cuts = (closed: number[][]) => {
      const seen = new Set([1])
      for (const v of seen) for (const e of edges) if (!closed.includes(e) && e.includes(v)) seen.add(e[0] + e[1] - v)
      return !seen.has(n)
    }
    let done = false
    for (let k = 0; !done; k++) for (const closed of choose(edges, k)) {
      const fits = cuts(closed)
      expect(judge('min-cut', `${n} ${edges.length}\n${lines(edges)}`, `${k}\n${lines(closed)}`)).toBe(fits)
      done ||= fits
    }
  }
})

test('edge-disjoint-routes and cheapest-routes', () => {
  const g = '6 7\n1 2\n1 3\n2 6\n3 4\n3 5\n4 6\n5 6\n'
  expect(judge('edge-disjoint-routes', g, '2\n3\n1 2 6\n4\n1 3 4 6\n')).toBe(true)
  expect(judge('edge-disjoint-routes', g, '2\n4\n1 3 5 6\n3\n1 2 6\n')).toBe(true)
  expect(judge('edge-disjoint-routes', g, '1\n3\n1 2 6\n')).toBe(false)
  expect(judge('edge-disjoint-routes', g, '2\n3\n1 2 6\n3\n1 2 6\n')).toBe(false)
  expect(judge('edge-disjoint-routes', g, '2\n3\n1 2 6\n3\n1 3 4\n')).toBe(false)
  expect(judge('edge-disjoint-routes', '2 1\n2 1\n', '0\n')).toBe(true)
  const next = random(9)
  let short = 0
  for (let round = 0; round < 300; round++) {
    const n = 3 + next(3)
    const edges: number[][] = []
    for (let a = 1; a <= n; a++) for (let b = 1; b <= n; b++) if (a !== b && next(3) === 0) edges.push([a, b])
    if (!edges.length) continue
    const ways: number[][] = []
    const walk = (path: number[]) => {
      const v = path[path.length - 1]
      if (v === n) ways.push(path)
      else for (const [a, b] of edges) if (a === v && !path.includes(b)) walk([...path, b])
    }
    walk([1])
    let most = 0
    const cheapest = [0]
    for (let k = 1; k <= n; k++) for (const set of choose(ways, k)) {
      const used = set.flatMap((p) => p.slice(1).map((b, i) => `${p[i]} ${b}`))
      if (new Set(used).size < used.length) continue
      most = k
      cheapest[k] = Math.min(cheapest[k] ?? Infinity, used.length)
    }
    const print = (k: number, first: number) => {
      for (const set of choose(ways, k)) {
        const used = set.flatMap((p) => p.slice(1).map((b, i) => `${p[i]} ${b}`))
        if (new Set(used).size === used.length && (first === k || used.length === first)) return `${first}\n${set.map((p) => `${p.length}\n${p.join(' ')}`).join('\n')}`
      }
      return ''
    }
    const body = lines(edges)
    expect(judge('edge-disjoint-routes', `${n} ${edges.length}\n${body}`, print(most, most) || '0')).toBe(true)
    expect(judge('edge-disjoint-routes', `${n} ${edges.length}\n${body}`, `${most + 1}`)).toBe(false)
    for (let k = 1; k <= 3; k++) {
      const h = `${n} ${edges.length} ${k}\n${body}`
      expect(judge('cheapest-routes', h, '-1')).toBe(k > most)
      if (k > most) short++
      else {
        let answer = ''
        for (const set of choose(ways, k)) {
          const used = set.flatMap((p) => p.slice(1).map((b, i) => `${p[i]} ${b}`))
          if (new Set(used).size === used.length && used.length === cheapest[k]) answer = `${used.length}\n${set.map((p) => `${p.length}\n${p.join(' ')}`).join('\n')}`
        }
        expect(judge('cheapest-routes', h, answer), h).toBe(true)
        expect(judge('cheapest-routes', h, answer.replace(/^\d+/, String(cheapest[k] + 1)))).toBe(false)
      }
    }
  }
  expect(short).toBeGreaterThan(20)
})

test('dance-pairs and line-cover', () => {
  const g = '3 2 4\n1 1\n1 2\n2 1\n3 1\n'
  expect(judge('dance-pairs', g, '2\n1 2\n3 1\n')).toBe(true)
  expect(judge('dance-pairs', g, '2\n1 2\n2 1\n')).toBe(true)
  expect(judge('dance-pairs', g, '1\n1 2\n')).toBe(false)
  expect(judge('dance-pairs', g, '2\n1 1\n1 2\n')).toBe(false)
  expect(judge('dance-pairs', g, '2\n1 2\n3 2\n')).toBe(false)
  const next = random(3)
  for (let round = 0; round < 200; round++) {
    const n = 1 + next(4)
    const rows = Array.from({ length: n }, () => Array.from({ length: n }, () => (next(3) === 0 ? 'o' : '.')).join(''))
    const all: number[][] = []
    for (let i = 1; i <= n; i++) all.push([1, i], [2, i])
    const coins = rows.flatMap((r, i) => [...r].flatMap((c, j) => (c === 'o' ? [[i + 1, j + 1]] : [])))
    let done = false
    for (let k = 0; !done; k++) {
      for (const set of choose(all, k)) {
        const fits = coins.every(([a, b]) => set.some(([kind, x]) => x === (kind === 1 ? a : b)))
        expect(judge('line-cover', `${n}\n${rows.join('\n')}`, `${k}\n${lines(set)}`)).toBe(fits)
        done ||= fits
      }
      // The largest set of pairs is as large as the smallest cover.
      if (done && coins.length) {
        const pairs = [...choose(coins, k)].find((s) => new Set(s.map((c) => c[0])).size === k && new Set(s.map((c) => c[1])).size === k)!
        expect(judge('dance-pairs', `${n} ${n} ${coins.length}\n${lines(coins)}`, `${k}\n${lines(pairs)}`)).toBe(true)
      }
    }
  }
})

test('assignment', () => {
  const next = random(21)
  for (let round = 0; round < 200; round++) {
    const n = 1 + next(5)
    const c = Array.from({ length: n }, () => Array.from({ length: n }, () => 1 + next(12)))
    const all: number[][] = []
    const place = (p: number[]) => {
      if (p.length === n) all.push(p)
      else for (let j = 0; j < n; j++) if (!p.includes(j)) place([...p, j])
    }
    place([])
    const cost = (p: number[]) => p.reduce((s, j, i) => s + c[i][j], 0)
    const best = Math.min(...all.map(cost))
    for (const p of all) expect(judge('assignment', `${n}\n${lines(c)}`, `${cost(p)}\n${lines(p.map((j, i) => [i + 1, j + 1]))}`)).toBe(cost(p) === best)
  }
})

test('choose-squares and best-squares', () => {
  const next = random(17)
  const seen = [0, 0]
  for (let round = 0; round < 300; round++) {
    const n = 1 + next(3)
    const real = Array.from({ length: n }, () => Array.from({ length: n }, () => next(2)))
    const a = real.map((r) => r.reduce((x, y) => x + y, 0))
    const b = a.map((_, j) => real.reduce((s, r) => s + r[j], 0))
    // Move some of the counts to other lines, with the same sums: some of these grids are impossible.
    for (const list of [a, b, a, b]) {
      const [i, j] = [next(n), next(n)]
      if (next(2) && i !== j && list[i] && list[j] < n) {
        list[i]--
        list[j]++
      }
    }
    const c = real.map((r) => r.map(() => next(9)))
    let best = -1
    const fits: [string, number][] = []
    for (let mask = 0; mask < 1 << (n * n); mask++) {
      const on = (i: number, j: number) => (mask >> (i * n + j)) & 1
      const row = a.map((_, i) => a.reduce((s, _x, j) => s + on(i, j), 0))
      const col = a.map((_, j) => a.reduce((s, _x, i) => s + on(i, j), 0))
      const ok = row.every((x, i) => x === a[i]) && col.every((x, j) => x === b[j])
      const text = a.map((_, i) => a.map((_x, j) => (on(i, j) ? 'X' : '.')).join('')).join('\n')
      if (mask % 7 === 0 || ok) expect(judge('choose-squares', `${n}\n${lines([a, b])}`, text)).toBe(ok)
      if (!ok) continue
      const sum = c.flatMap((r, i) => r.filter((_, j) => on(i, j))).reduce((x, y) => x + y, 0)
      fits.push([text, sum])
      best = Math.max(best, sum)
    }
    seen[fits.length ? 1 : 0]++
    expect(judge('choose-squares', `${n}\n${lines([a, b])}`, '-1')).toBe(!fits.length)
    expect(judge('best-squares', `${n}\n${lines([a, b, ...c])}`, '-1')).toBe(!fits.length)
    for (const [text, sum] of fits) expect(judge('best-squares', `${n}\n${lines([a, b, ...c])}`, `${sum}\n${text}`)).toBe(sum === best)
  }
  expect(Math.min(...seen)).toBeGreaterThan(10)
})

const official = import.meta.glob<{ tests: { name: string; input: string; output: string }[] }>(
  '../../public/tests/cses/cses-{police-chase,distinct-routes,distinct-routes-ii,school-dance,coin-grid,task-assignment,grid-puzzle-i,grid-puzzle-ii}.json',
  { eager: true, import: 'default' },
)
const KINDS: Record<string, FlowCheck> = {
  'police-chase': 'min-cut',
  'distinct-routes': 'edge-disjoint-routes',
  'school-dance': 'dance-pairs',
  'coin-grid': 'line-cover',
  'task-assignment': 'assignment',
  'distinct-routes-ii': 'cheapest-routes',
  'grid-puzzle-i': 'choose-squares',
  'grid-puzzle-ii': 'best-squares',
}

test('the official answers pass', () => {
  for (const [name, kind] of Object.entries(KINDS)) {
    const { tests } = official[`../../public/tests/cses/cses-${name}.json`]
    expect(tests.length).toBeGreaterThan(0)
    for (const t of tests) expect(FLOW_CHECKS[kind](t.input, t.output), `${name} ${t.name}`).toMatchObject({ ok: true })
  }
})
