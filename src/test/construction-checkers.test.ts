import { expect, test } from 'vitest'
import { CONSTRUCTION_CHECKS } from '@/runner/construction-checkers'

test('sorting-reversals', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['sorting-reversals'](input, output)?.ok
  const example = '4\n2 3 1 4\n'
  expect(judge(example, '2\n1 3\n2 3\n')).toBe(true)
  expect(judge(example, '2\n1 3\n2 3\n1 4\n')).toBe(false)
  expect(judge(example, '1\n1 3\n')).toBe(false)
  expect(judge(example, '2\n3 1\n2 3\n')).toBe(false)
  expect(judge(example, '2\n0 3\n2 3\n')).toBe(false)
  expect(judge(example, '')).toBe(false)
  expect(judge(example, '2\n1 3\n2 x\n')).toBe(false)
  expect(judge(example, '4\n1 3\n2 3\n4 4\n1 1\n')).toBe(true)
  expect(judge(example, '5\n1 3\n2 3\n4 4\n1 1\n1 1\n')).toBe(false)
  expect(judge('3\n1 2 3\n', '0\n')).toBe(true)
  expect(judge('3\n1 2 2\n', '0\n')).toBe(false)
  let s = 7
  const next = (k: number) => (s = (s * 48271) % 2147483647) % k
  for (let round = 0; round < 300; round++) {
    const n = 1 + next(5)
    const x = Array.from({ length: n }, (_, i) => i + 1).sort(() => next(3) - 1)
    const steps = Array.from({ length: next(n + 1) }, () => [1 + next(n), 1 + next(n)].sort((a, b) => a - b))
    let y = x
    for (const [a, b] of steps) y = [...y.slice(0, a - 1), ...y.slice(a - 1, b).reverse(), ...y.slice(b)]
    expect(judge(`${n}\n${x.join(' ')}`, [steps.length, ...steps.map((r) => r.join(' '))].join('\n'))).toBe(y.every((v, i) => v === i + 1))
  }
})

test('longest-palindrome-in-line', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['longest-palindrome-in-line'](input, output)?.ok
  expect(judge('aybabtu\n', 'bab\n')).toBe(true)
  expect(judge('babad\n', 'aba\n')).toBe(true) // another valid answer
  expect(judge('babad\n', 'bab\n')).toBe(true)
  expect(judge('babad\n', 'a\n')).toBe(false) // too short
  expect(judge('babad\n', 'bad\n')).toBe(false) // no palindrome
  expect(judge('babad\n', 'aaa\n')).toBe(false) // not in the string
  expect(judge('babad\n', '')).toBe(false)
  // All strings of up to 9 letters: every palindrome is right exactly if none is longer.
  for (let n = 1; n <= 9; n++) {
    for (let bits = 0; bits < 2 ** n; bits++) {
      const s = Array.from({ length: n }, (_, i) => 'ab'[(bits >> i) & 1]).join('')
      const found = new Set<string>()
      for (let i = 0; i < n; i++) for (let j = i + 1; j <= n; j++) {
        const t = s.slice(i, j)
        if (t === [...t].reverse().join('')) found.add(t)
      }
      const best = Math.max(...[...found].map((t) => t.length))
      if ([...found].some((t) => judge(s, t) !== (t.length === best))) expect(s).toBe('judged right')
    }
  }
  const long = 'a'.repeat(1_000_000)
  expect(judge(long, long)).toBe(true)
  expect(judge(long, long.slice(1))).toBe(false)
})

test('longest-repeat', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['longest-repeat'](input, output)?.ok
  expect(judge('cabababc\n', 'abab\n')).toBe(true)
  expect(judge('cabababc\n', 'bab\n')).toBe(false)
  expect(judge('cabababc\n', 'baba\n')).toBe(false)
  expect(judge('cabababc\n', '-1\n')).toBe(false)
  expect(judge('abc\n', '-1\n')).toBe(true)
  expect(judge('abc\n', 'a\n')).toBe(false)
  for (let n = 1; n <= 8; n++) {
    for (let code = 0; code < 3 ** n; code += n < 7 ? 1 : 7) {
      const s = Array.from({ length: n }, (_, i) => 'abc'[Math.floor(code / 3 ** i) % 3]).join('')
      const all = new Set<string>()
      for (let i = 0; i < n; i++) for (let j = i + 1; j <= n; j++) all.add(s.slice(i, j))
      const twice = [...all].filter((t) => s.indexOf(t) !== s.lastIndexOf(t))
      const best = Math.max(0, ...twice.map((t) => t.length))
      const wrong = [...all].some((t) => judge(s, t) !== (twice.includes(t) && t.length === best)) || judge(s, '-1') !== (best === 0)
      if (wrong) expect(s).toBe('judged right')
    }
  }
  expect(judge('a'.repeat(100_000), 'a'.repeat(99_999))).toBe(true)
})

test('string-of-suffix-array', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['string-of-suffix-array'](input, output)?.ok
  expect(judge('7\n4 1 3 5 6 7 2\n', 'aybabtu\n')).toBe(true)
  expect(judge('7\n4 1 3 5 6 7 2\n', '-1\n')).toBe(false)
  expect(judge('7\n4 1 3 5 6 7 2\n', 'aybabt\n')).toBe(false)
  const arrayOf = (s: string) => [...s].map((_, i) => i + 1).sort((a, b) => (s.slice(a - 1) < s.slice(b - 1) ? -1 : 1)).join(' ')
  // Every letter stands before the smallest and before the largest one, so no two letters can be made equal.
  const dense = (letters: number) => {
    const letter = (v: number) => String.fromCharCode(97 + v)
    return Array.from({ length: letters }, (_, v) => letter(v) + letter(0) + letter(v) + letter(letters - 1)).join('')
  }
  const inputOf = (s: string) => `${s.length}\n${arrayOf(s)}\n`
  expect(judge(inputOf(dense(26)), dense(26))).toBe(true)
  expect(judge(inputOf(dense(26)), '-1')).toBe(false)
  expect(judge(inputOf(dense(27)), '-1')).toBe(true)
  expect(judge(inputOf(dense(27)), dense(27).replaceAll('{', 'z'))).toBe(false)
  const words = [1, 2, 3, 4, 5].flatMap((n) => Array.from({ length: 3 ** n }, (_, code) => Array.from({ length: n }, (_, i) => 'abc'[Math.floor(code / 3 ** i) % 3]).join('')))
  for (const s of words) {
    const input = `${s.length}\n${arrayOf(s)}`
    for (const t of words) if (t.length === s.length && judge(input, t) !== (arrayOf(t) === arrayOf(s))) expect([s, t]).toBe('judged right')
  }
})

test('four-squares', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['four-squares'](input, output)?.ok
  expect(judge('3\n5\n30\n0\n', '2 1 0 0\n1 2 3 4\n0 0 0 0\n')).toBe(true)
  expect(judge('3\n5\n30\n0\n', '0 0 1 2\n5 2 1 0\n0 0 0 0\n')).toBe(true)
  expect(judge('1\n5\n', '2 1 0 1\n')).toBe(false)
  expect(judge('1\n5\n', '2 1 0\n')).toBe(false)
  expect(judge('1\n5\n', '-2 1 0 0\n')).toBe(false)
  expect(judge('1\n5\n', '')).toBe(false)
})

test('linear-equations', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['linear-equations'](input, output)?.ok
  const example = '3 3\n2 0 1 7\n1 2 0 0\n1 3 1 2\n'
  expect(judge(example, '2 1000000006 3\n')).toBe(true)
  expect(judge(example, '2 -1 3\n')).toBe(false)
  expect(judge(example, '2 1000000006 4\n')).toBe(false)
  expect(judge(example, '2 1000000006\n')).toBe(false)
  expect(judge(example, '-1\n')).toBe(false)
  expect(judge('2 1\n1 1\n1 2\n', '-1\n')).toBe(true)
  expect(judge('1 2\n0 0 5\n', '-1\n')).toBe(true)
  expect(judge('1 2\n0 0 0\n', '123 1000000006\n')).toBe(true)
  const P = 1_000_000_007n
  let s = 11
  const next = (k: number) => (s = (s * 48271) % 2147483647) % k
  for (let round = 0; round < 2000; round++) {
    // Build equations from a known solution. The last one is the sum of the others, so a changed right side makes a contradiction.
    const n = 2 + next(4)
    const m = 1 + next(4)
    const big = () => (round % 2 ? 1_000_000_006 - next(5) : next(4))
    const x = Array.from({ length: m }, big)
    const rows = Array.from({ length: n - 1 }, () => {
      const a = Array.from({ length: m }, big)
      return [...a, Number(a.reduce((sum, v, j) => sum + BigInt(v) * BigInt(x[j]), 0n) % P)]
    })
    const last = rows[0].map((_, j) => Number(rows.reduce((sum, r) => sum + BigInt(r[j]), 0n) % P))
    const text = (r: number[][]) => `${n} ${m}\n${r.map((v) => v.join(' ')).join('\n')}\n`
    expect(judge(text([...rows, last]), x.join(' '))).toBe(true)
    expect(judge(text([...rows, last]), '-1')).toBe(false)
    last[m] = (last[m] + 1) % Number(P)
    expect(judge(text([...rows, last]), x.join(' '))).toBe(false)
    expect(judge(text([...rows, last]), '-1')).toBe(true)
  }
})

test('letter-pair-moves', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['letter-pair-moves'](input, output)?.ok
  expect(judge('3\nAB..BA\n', '2\nABBA..\nA..ABB\n')).toBe(true)
  expect(judge('3\nAB..BA\n', '1\nABBA..\n')).toBe(false)
  expect(judge('3\nAB..BA\n', '2\nABAB..\nA..ABB\n')).toBe(false)
  expect(judge('3\nAB..BA\n', '-1\n')).toBe(false)
  expect(judge('3\nABAB..\n', '-1\n')).toBe(true)
  expect(judge('2\nB..A\n', '-1\n')).toBe(true)
  expect(judge('1\n..\n', '0\n')).toBe(true)
  expect(judge('1\n..\n', '-1\n')).toBe(false)
  expect(judge('4\nBABAAB..\n', '-1\n')).toBe(false)
  // The checker relies on this: from n = 4 on, every start has a solution. Search backwards from all final positions.
  for (const n of [4, 5, 6, 7]) {
    const starts: string[] = []
    const fill = (s: string, a: number, b: number) => {
      if (!a && !b) for (let e = 0; e <= s.length; e++) starts.push(`${s.slice(0, e)}..${s.slice(e)}`)
      if (a) fill(s + 'A', a - 1, b)
      if (b) fill(s + 'B', a, b - 1)
    }
    fill('', n - 1, n - 1)
    // Every move can be undone, so the positions that reach a final one are those reached from it.
    const seen = new Set(starts.filter((s) => !/B.*A/.test(s)))
    for (const s of seen) {
      const e = s.indexOf('..')
      for (let p = 0; p + 1 < s.length; p++) {
        if (s[p] === '.' || s[p + 1] === '.') continue
        const t = [...s]
        ;[t[e], t[e + 1], t[p], t[p + 1]] = [s[p], s[p + 1], '.', '.']
        seen.add(t.join(''))
      }
    }
    expect(seen.size).toBe(starts.length)
  }
})

test('water-moves', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['water-moves'](input, output)?.ok
  const best = 'FILL A\nMOVE A B\nEMPTY B\nMOVE A B\nFILL A\nMOVE A B\n'
  expect(judge('5 3 4\n', `6 19\n${best}`)).toBe(true)
  expect(judge('5 3 4\n', `6 18\n${best}`)).toBe(false)
  expect(judge('5 3 4\n', `8 29\nFILL A\nEMPTY A\n${best}`)).toBe(false)
  expect(judge('5 3 4\n', `7 19\nEMPTY A\n${best}`)).toBe(false)
  expect(judge('5 3 4\n', '-1\n')).toBe(false)
  expect(judge('2 2 1\n', '-1\n')).toBe(true)
  expect(judge('1 5 2\n', '-1\n')).toBe(true)
  expect(judge('10 7 7\n', '2 14\nFILL B\nMOVE B A\n')).toBe(true)
  // Exactly the amounts that are at most a and divisible by gcd(a, b) can be measured.
  const gcd = (p: number, q: number): number => (q ? gcd(q, p % q) : p)
  for (let a = 1; a <= 9; a++) for (let b = 1; b <= 9; b++) for (let x = 1; x <= 10; x++) expect(judge(`${a} ${b} ${x}`, '-1')).toBe(x > a || x % gcd(a, b) !== 0)
})

test('best-average', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['best-average'](input, output)?.ok
  expect(judge('4\n1 5 5 2\n3 1 3 1\n', '3 1\n')).toBe(true)
  expect(judge('4\n1 5 5 2\n3 1 3 1\n', '2 1\n')).toBe(false)
  expect(judge('4\n1 5 5 2\n3 1 3 1\n', '0 1\n')).toBe(false)
  let s = 5
  const next = (k: number) => (s = (s * 48271) % 2147483647) % k
  for (let round = 0; round < 400; round++) {
    const n = 1 + next(6)
    const top = round % 2 ? 9 : 1_000_000_000
    const [x, y] = [0, 1].map(() => Array.from({ length: n }, () => 1 + next(top)))
    const pairs = Array.from({ length: n * n }, (_, i) => [1 + Math.floor(i / n), 1 + (i % n)])
    const sum = (list: number[], k: number) => list.slice(0, k).reduce((p, q) => p + q, 0)
    const average = ([i, j]: number[]) => (sum(x, i) + sum(y, j)) / (i + j)
    const most = Math.max(...pairs.map(average))
    for (const pair of pairs) expect(judge(`${n}\n${x.join(' ')}\n${y.join(' ')}\n`, pair.join(' '))).toBe(most - average(pair) <= 1e-6 * Math.max(1, most))
  }
})

test('convex-hull', () => {
  const judge = (input: string, output: string) => CONSTRUCTION_CHECKS['convex-hull'](input, output)?.ok
  const example = '6\n2 1\n2 5\n3 3\n4 3\n4 4\n6 3\n'
  expect(judge(example, '4\n6 3\n4 4\n2 1\n2 5\n')).toBe(true)
  expect(judge(example, '3\n6 3\n2 1\n2 5\n')).toBe(false)
  expect(judge(example, '5\n6 3\n4 4\n2 1\n2 5\n3 3\n')).toBe(false)
  expect(judge(example, '4\n6 3\n6 3\n2 1\n2 5\n')).toBe(false)
  let s = 9
  const next = (k: number) => (s = (s * 48271) % 2147483647) % k
  for (let round = 0; round < 500; round++) {
    // A point is on the border if some line through it and another point has no points on one side. Large coordinates test the exact arithmetic.
    const shift = round % 2 ? 1_000_000_000 : 0
    const all = new Map<string, [number, number]>()
    for (let i = 0; i < 4 + next(8); i++) {
      const p: [number, number] = [next(5) + (next(2) ? -shift : shift - 4), next(5) + (next(2) ? -shift : shift - 4)]
      all.set(p.join(' '), p)
    }
    const points = [...all.values()]
    const cross = (p: number[], q: number[], r: number[]) => (BigInt(q[0]) - BigInt(p[0])) * (BigInt(r[1]) - BigInt(p[1])) - (BigInt(q[1]) - BigInt(p[1])) * (BigInt(r[0]) - BigInt(p[0]))
    if (points.length < 3 || points.every((r) => cross(points[0], points[1], r) === 0n)) continue
    const border = points.filter((p) => points.some((q) => q !== p && points.every((r) => cross(p, q, r) >= 0n)))
    const input = `${points.length}\n${points.map((p) => p.join(' ')).join('\n')}\n`
    const text = (list: number[][]) => `${list.length}\n${list.map((p) => p.join(' ')).join('\n')}\n`
    expect(judge(input, text([...border].reverse()))).toBe(true)
    expect(judge(input, text(border.slice(1)))).toBe(false)
    if (border.length < points.length) expect(judge(input, text(points))).toBe(false)
  }
})
