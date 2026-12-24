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
