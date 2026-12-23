import { expect, test } from 'vitest'
import { EULER_CHECKS, type EulerCheck } from '@/runner/euler-checkers'

const judge = (kind: EulerCheck, input: string, output: string) => EULER_CHECKS[kind](input, output)?.ok
const graph = (n: number, edges: number[][]) => `${n} ${edges.length}\n${edges.map((e) => e.join(' ')).join('\n')}\n`

test('euler-circuit', () => {
  const g = graph(4, [[1, 2], [2, 3], [3, 1]])
  expect(judge('euler-circuit', g, '1 2 3 1\n')).toBe(true)
  expect(judge('euler-circuit', g, '1 3 2 1\n')).toBe(true)
  expect(judge('euler-circuit', g, '2 3 1 2\n')).toBe(false)
  expect(judge('euler-circuit', g, '1 2 1 2\n')).toBe(false)
  expect(judge('euler-circuit', g, '1 2 3\n')).toBe(false)
  expect(judge('euler-circuit', g, 'IMPOSSIBLE\n')).toBe(false)
  const apart = graph(6, [[1, 2], [2, 3], [3, 1], [4, 5], [5, 6], [6, 4]])
  expect(judge('euler-circuit', apart, 'IMPOSSIBLE\n')).toBe(true)
  expect(judge('euler-circuit', graph(2, [[1, 2]]), '1 2\n')).toBe(false)
})

test('euler-path', () => {
  const g = graph(3, [[1, 1], [1, 2], [2, 3]])
  expect(judge('euler-path', g, '1 1 2 3\n')).toBe(true)
  expect(judge('euler-path', g, '1 2 3 3\n')).toBe(false)
  expect(judge('euler-path', graph(3, [[2, 1], [2, 3]]), '1 2 3\n')).toBe(false)
  expect(judge('euler-path', graph(3, [[2, 1], [2, 3]]), 'IMPOSSIBLE\n')).toBe(true)
  expect(judge('euler-path', graph(4, [[1, 4], [2, 3], [3, 2]]), 'IMPOSSIBLE\n')).toBe(true)
})

test('de-bruijn', () => {
  expect(judge('de-bruijn', '2\n', '00110\n')).toBe(true)
  expect(judge('de-bruijn', '2\n', '01100\n')).toBe(true)
  expect(judge('de-bruijn', '2\n', '001101\n')).toBe(false)
  expect(judge('de-bruijn', '2\n', '00111\n')).toBe(false)
  expect(judge('de-bruijn', '1\n', '10\n')).toBe(true)
})

test('knights-tour', () => {
  const rows = ['8 1 10 13 6 3 20 17', '11 14 7 2 19 16 23 4', '26 9 12 15 24 5 18 21', '49 58 25 28 51 22 33 30', '40 27 50 59 32 29 52 35', '57 48 41 44 37 34 31 62', '42 39 46 55 60 63 36 53', '47 56 43 38 45 54 61 64']
  expect(judge('knights-tour', '2 1\n', rows.join('\n'))).toBe(true)
  expect(judge('knights-tour', '1 2\n', rows.join('\n'))).toBe(false)
  expect(judge('knights-tour', '2 1\n', rows.join('\n').replace('61 64', '64 61'))).toBe(false)
  expect(judge('knights-tour', '2 1\n', rows.slice(1).join('\n'))).toBe(false)
})

/** Small random graphs; the right decision comes from trying everything. */
function random(seed: number) {
  let s = seed
  return (k: number) => (s = (s * 48271) % 2147483647) % k
}

test('even-outdegree agrees with trying all directions', () => {
  expect(judge('even-outdegree', graph(4, [[1, 2], [2, 3], [3, 4], [1, 4]]), '1 2\n3 2\n3 4\n1 4\n')).toBe(true)
  const next = random(7)
  let yes = 0
  for (let round = 0; round < 300; round++) {
    const n = 2 + next(4)
    const edges: number[][] = []
    for (let a = 1; a <= n; a++) for (let b = a + 1; b <= n; b++) if (next(2) && edges.length < 7) edges.push([a, b])
    if (!edges.length) continue
    const g = graph(n, edges)
    let found = false
    for (let mask = 0; mask < 1 << edges.length; mask++) {
      const turned = edges.map(([a, b], i) => ((mask >> i) & 1 ? [b, a] : [a, b]))
      const out = new Array(n + 1).fill(0)
      for (const [a] of turned) out[a]++
      const fits = out.every((d) => d % 2 === 0)
      found ||= fits
      expect(judge('even-outdegree', g, turned.map((e) => e.join(' ')).join('\n'))).toBe(fits)
    }
    expect(judge('even-outdegree', g, 'IMPOSSIBLE')).toBe(!found)
    if (found) yes++
  }
  expect(yes).toBeGreaterThan(30)
})

test('two-paths agrees with trying all splits', () => {
  expect(judge('two-paths', graph(5, [[1, 2], [1, 4], [3, 4], [4, 5]]), 'YES\n2 1 2\n3 3 4 5\n')).toBe(true)
  expect(judge('two-paths', graph(5, [[1, 2], [1, 3], [1, 4], [1, 5]]), 'NO\n')).toBe(true)
  expect(judge('two-paths', graph(2, [[1, 2]]), 'YES\n2 1 2\n0\n')).toBe(true)
  expect(judge('two-paths', graph(2, [[1, 2]]), 'YES\n1 1\n0\n')).toBe(false)
  const next = random(11)
  const count = [0, 0]
  for (let round = 0; round < 600; round++) {
    const n = 2 + next(6)
    const name = Array.from({ length: n }, (_, i) => i + 1)
    for (let i = n - 1; i; i--) {
      const j = next(i + 1)
      ;[name[i], name[j]] = [name[j], name[i]]
    }
    const density = 2 + next(3)
    const edges: number[][] = []
    for (let a = 0; a < n; a++) for (let b = a + 1; b < n; b++) if (next(density) === 0) edges.push([name[a], name[b]])
    const has = new Set(edges.map((e) => e.join(' ')))
    const g = graph(n, edges)
    let found = false
    for (let mask = 0; mask < 1 << n; mask++) {
      const both = [name.filter((_, i) => (mask >> i) & 1), name.filter((_, i) => !((mask >> i) & 1))]
      const fits = both.every((p) => p.every((v, i) => !i || has.has(`${p[i - 1]} ${v}`)))
      found ||= fits
      expect(judge('two-paths', g, `YES\n${both.map((p) => [p.length, ...p].join(' ')).join('\n')}`)).toBe(fits)
    }
    expect(judge('two-paths', g, 'NO')).toBe(!found)
    count[found ? 1 : 0]++
  }
  expect(Math.min(...count)).toBeGreaterThan(50)
})

const official = import.meta.glob<{ tests: { name: string; input: string; output: string }[] }>(
  '../../public/tests/cses/cses-{mail-delivery,teleporters-path,de-bruijn-sequence,knight-s-tour,even-outdegree-edges,split-into-two-paths}.json',
  { eager: true, import: 'default' },
)

test('the official answers pass, and every opposite decision fails', () => {
  const files: [EulerCheck, string][] = [['euler-circuit', 'mail-delivery'], ['euler-path', 'teleporters-path'], ['de-bruijn', 'de-bruijn-sequence'], ['knights-tour', 'knight-s-tour'], ['even-outdegree', 'even-outdegree-edges'], ['two-paths', 'split-into-two-paths']]
  for (const [kind, name] of files) {
    const { tests } = official[`../../public/tests/cses/cses-${name}.json`]
    expect(tests.length).toBeGreaterThan(2)
    for (const t of tests) {
      expect(EULER_CHECKS[kind](t.input, t.output), `${name} ${t.name}`).toMatchObject({ ok: true })
      const no = kind === 'two-paths' ? 'NO' : 'IMPOSSIBLE'
      if (t.output.trim() !== no) expect(judge(kind, t.input, no)).toBe(false)
    }
  }
})
