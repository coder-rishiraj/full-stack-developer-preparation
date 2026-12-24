import { expect, test } from 'vitest'
import { ARRANGEMENT_CHECKS, gridPathExists } from '../runner/arrangement-checkers'

const official = import.meta.glob<{ tests: { input: string; output: string }[] }>('../../public/tests/cses/cses-*.json', { import: 'default' })

type Kind = keyof typeof ARRANGEMENT_CHECKS
const judge = (kind: Kind, input: string, output: string) => ARRANGEMENT_CHECKS[kind](input, output)?.ok

/** All orders of 1 to n. */
function permutations(n: number): number[][] {
  if (!n) return [[]]
  return permutations(n - 1).flatMap((p) => Array.from({ length: n }, (_, i) => [...p.slice(0, i), n, ...p.slice(i)]))
}
let seed = 7
const next = (k: number) => (seed = (seed * 48271) % 2147483647) % k

test('the official answers are accepted, and damaged ones are not', async () => {
  const pages: Record<string, Kind> = {
    'raab-game-i': 'raab-game', 'grid-coloring-i': 'four-letter-grid', 'grid-coloring-ii': 'three-letter-grid', 'inverse-inversions': 'k-inversions',
    'monotone-subsequences': 'monotone-permutation', 'permutation-prime-sums': 'prime-sums', 'third-permutation': 'third-permutation', 'chess-tournament': 'chess-games',
    'graph-coloring': 'fewest-colors', 'filling-trominos': 'trominos', 'distinct-sums-grid': 'distinct-sums', 'grid-path-construction': 'grid-path',
    'list-of-sums': 'list-of-sums', 'binary-subsequences': 'bit-string', 'replace-with-difference': 'difference-to-zero',
  }
  for (const [page, kind] of Object.entries(pages)) {
    const { tests } = await official[`../../public/tests/cses/cses-${page}.json`]()
    for (const { input, output } of tests) {
      expect(ARRANGEMENT_CHECKS[kind](input, output), `${page}: ${input.slice(0, 60)}`).toMatchObject({ ok: true })
      expect(judge(kind, input, ''), page).toBe(false)
      expect(judge(kind, input, output.trimEnd().slice(0, -1)), `${page}, last character missing`).toBe(false)
    }
  }
}, 60_000)

test('raab-game', () => {
  for (let n = 1; n <= 5; n++) {
    const scores = new Set(permutations(n).map((p) => `${p.filter((v, i) => v < i + 1).length} ${p.filter((v, i) => v > i + 1).length}`))
    for (let a = 0; a <= n; a++) for (let b = 0; b <= n; b++) expect(judge('raab-game', `1\n${n} ${a} ${b}\n`, 'NO\n'), `${n} ${a} ${b}`).toBe(!scores.has(`${a} ${b}`))
  }
  expect(judge('raab-game', '1\n4 1 2\n', 'YES\n1 4 3 2\n2 1 3 4\n')).toBe(true)
  expect(judge('raab-game', '1\n4 1 2\n', 'YES\n2 1 3 4\n1 4 3 2\n')).toBe(false)
  expect(judge('raab-game', '1\n4 1 2\n', 'YES\n1 4 3 3\n2 1 3 4\n')).toBe(false)
})

test('three-letter-grid and four-letter-grid', () => {
  for (let round = 0; round < 1500; round++) {
    const [n, m] = [1 + next(3), 1 + next(4)]
    const old = Array.from({ length: n }, () => Array.from({ length: m }, () => 'ABC'[next(3)]).join(''))
    const now = Array.from({ length: n * m }, () => '')
    const fill = (i: number): boolean => {
      if (i === n * m) return true
      for (const x of 'ABC') {
        if (x === old[Math.floor(i / m)][i % m] || (i % m && now[i - 1] === x) || (i >= m && now[i - m] === x)) continue
        now[i] = x
        if (fill(i + 1)) return true
      }
      return false
    }
    const input = `${n} ${m}\n${old.join('\n')}\n`
    const possible = fill(0)
    expect(judge('three-letter-grid', input, 'IMPOSSIBLE\n')).toBe(!possible)
    if (possible) expect(judge('three-letter-grid', input, Array.from({ length: n }, (_, r) => now.slice(r * m, r * m + m).join('')).join('\n'))).toBe(true)
    expect(judge('four-letter-grid', input, 'IMPOSSIBLE\n')).toBe(false)
  }
  const example = '3 4\nAAAA\nBBBB\nCCDD\n'
  expect(judge('four-letter-grid', example, 'CDCD\nDCDC\nABAB\n')).toBe(true)
  expect(judge('four-letter-grid', example, 'CDCD\nDCDC\nCBAB\n')).toBe(false)
  expect(judge('four-letter-grid', example, 'CDCD\nCDCD\nABAB\n')).toBe(false)
  expect(judge('three-letter-grid', '1 1\nA\n', 'D\n')).toBe(false)
})

test('k-inversions and monotone-permutation', () => {
  const longest = (p: number[]) => {
    let best = 0
    for (let set = 1; set < 1 << p.length; set++) {
      const s = p.filter((_, i) => (set >> i) & 1)
      if (s.every((v, i) => !i || s[i - 1] < v) || s.every((v, i) => !i || s[i - 1] > v)) best = Math.max(best, s.length)
    }
    return best
  }
  for (let n = 1; n <= 6; n++) {
    const found = new Set<number>()
    for (const p of permutations(n)) {
      const inversions = p.reduce((sum, v, i) => sum + p.slice(0, i).filter((u) => u > v).length, 0)
      const k = next(n * n)
      expect(judge('k-inversions', `${n} ${k}`, p.join(' '))).toBe(inversions === k)
      expect(judge('k-inversions', `${n} ${inversions}`, p.join(' '))).toBe(true)
      const l = longest(p)
      found.add(l)
      expect(judge('monotone-permutation', `1\n${n} ${l}\n`, p.join(' '))).toBe(true)
      expect(judge('monotone-permutation', `1\n${n} ${l === n ? 1 : l + 1}\n`, p.join(' '))).toBe(n === 1)
    }
    for (let k = 1; k <= n; k++) expect(judge('monotone-permutation', `1\n${n} ${k}\n`, 'IMPOSSIBLE\n')).toBe(!found.has(k))
  }
})

test('prime-sums and third-permutation', () => {
  expect(judge('prime-sums', '5\n', '2 1 3 5 4\n5 1 4 2 3\n')).toBe(true)
  expect(judge('prime-sums', '5\n', '2 1 3 5 4\n5 1 4 3 2\n')).toBe(false)
  expect(judge('prime-sums', '5\n', '2 1 3 5 4\n5 1 4 2 5\n')).toBe(false)
  expect(judge('prime-sums', '5\n', 'IMPOSSIBLE\n')).toBe(false)
  for (let n = 2; n <= 5; n++) {
    const all = permutations(n)
    const a = all[0]
    for (const b of all.filter((p) => p.every((v, i) => v !== a[i]))) {
      const fits = all.filter((c) => c.every((v, i) => v !== a[i] && v !== b[i]))
      const input = `${n}\n${a.join(' ')}\n${b.join(' ')}\n`
      expect(judge('third-permutation', input, 'IMPOSSIBLE\n')).toBe(!fits.length)
      for (const c of all) expect(judge('third-permutation', input, c.join(' '))).toBe(fits.includes(c))
    }
  }
})

test('chess-games', () => {
  for (let n = 1; n <= 5; n++) {
    const pairs = Array.from({ length: n }, (_, a) => Array.from({ length: a }, (_, b) => [a + 1, b + 1])).flat()
    const reached = new Map<string, number[][]>()
    for (let set = 0; set < 1 << pairs.length; set++) {
      const games = pairs.filter((_, i) => (set >> i) & 1)
      const degree = new Array<number>(n).fill(0)
      for (const p of games.flat()) degree[p - 1]++
      reached.set(degree.join(' '), games)
    }
    for (let code = 0; code < (n + 1) ** n; code++) {
      const x = Array.from({ length: n }, (_, i) => Math.floor(code / (n + 1) ** i) % (n + 1)).join(' ')
      const games = reached.get(x)
      const input = `${n}\n${x}\n`
      expect(judge('chess-games', input, 'IMPOSSIBLE\n'), x).toBe(!games)
      if (games) expect(judge('chess-games', input, `${games.length}\n${games.map((g) => g.join(' ')).join('\n')}\n`)).toBe(true)
    }
  }
  expect(judge('chess-games', '2\n2 2\n', '2\n1 2\n2 1\n')).toBe(false)
  expect(judge('chess-games', '2\n2 0\n', '1\n1 1\n')).toBe(false)
})

test('fewest-colors', () => {
  for (let round = 0; round < 300; round++) {
    const n = 1 + next(6)
    const edges = Array.from({ length: n }, (_, a) => Array.from({ length: a }, (_, b) => [a + 1, b + 1])).flat().filter(() => next(3) > 0)
    const input = `${n} ${edges.length}\n${edges.map((e) => e.join(' ')).join('\n')}\n`
    let best = 0
    for (let k = 1; !best; k++) {
      for (let code = 0; code < k ** n && !best; code++) {
        const color = Array.from({ length: n }, (_, i) => 1 + (Math.floor(code / k ** i) % k))
        if (edges.some(([a, b]) => color[a - 1] === color[b - 1])) continue
        best = k
        expect(judge('fewest-colors', input, `${k}\n${color.join(' ')}\n`)).toBe(true)
        expect(judge('fewest-colors', input, `${k + 1}\n${color.join(' ')}\n`)).toBe(false)
      }
    }
  }
  const full = Array.from({ length: 16 }, (_, a) => Array.from({ length: a }, (_, b) => `${a + 1} ${b + 1}`)).flat()
  expect(judge('fewest-colors', `16 120\n${full.join('\n')}\n`, `16\n${Array.from({ length: 16 }, (_, i) => i + 1).join(' ')}\n`)).toBe(true)
})

test('trominos', () => {
  const shapes = [[[0, 0], [0, 1], [1, 0]], [[0, 0], [0, 1], [1, 1]], [[0, 0], [1, 0], [1, 1]], [[0, 0], [1, 0], [1, -1]]]
  const solve = (n: number, m: number): string[] | undefined => {
    const grid = Array.from({ length: n }, () => new Array<string>(m).fill(''))
    const place = (): boolean => {
      const at = grid.flat().indexOf('')
      if (at < 0) return true
      const [r, c] = [Math.floor(at / m), at % m]
      for (const shape of shapes) {
        const cells = shape.map(([y, x]) => [r + y, c + x])
        if (cells.some(([y, x]) => grid[y]?.[x] !== '')) continue
        const near = new Set(cells.flatMap(([y, x]) => [grid[y - 1]?.[x], grid[y + 1]?.[x], grid[y][x - 1], grid[y][x + 1]]))
        const letter = [...'ABCDEFGHIJKLMNOPQRSTUVWXYZ'].find((l) => !near.has(l))!
        for (const [y, x] of cells) grid[y][x] = letter
        if (place()) return true
        for (const [y, x] of cells) grid[y][x] = ''
      }
      return false
    }
    return place() ? grid.map((r) => r.join('')) : undefined
  }
  for (let n = 1; n <= 9; n++) {
    for (let m = 1; m <= 6; m++) {
      const grid = solve(n, m)
      expect(judge('trominos', `1\n${n} ${m}\n`, 'NO\n'), `${n} ${m}`).toBe(!grid)
      if (!grid) continue
      expect(judge('trominos', `1\n${n} ${m}\n`, `YES\n${grid.join('\n')}\n`), `${n} ${m}`).toBe(true)
      expect(judge('trominos', `1\n${n} ${m}\n`, `YES\n${grid.join('\n').replace(/[A-Z]/, 'Z')}\n`)).toBe(false)
    }
  }
  expect(judge('trominos', '1\n2 3\n', 'YES\nAAA\nBBB\n')).toBe(false)
  expect(judge('trominos', '1\n2 3\n', 'YES\nAAA\nAAA\n')).toBe(false)
  expect(judge('trominos', '1\n2 3\n', 'YES\nAAB\nABB\n')).toBe(true)
})

test('distinct-sums', () => {
  // n = 3: no arrangement of 1 1 1 2 2 2 3 3 3 has six different sums.
  let found = false
  const cells: number[] = []
  const fill = () => {
    if (cells.length === 9) {
      const sums = [0, 1, 2].flatMap((i) => [cells[3 * i] + cells[3 * i + 1] + cells[3 * i + 2], cells[i] + cells[i + 3] + cells[i + 6]])
      if (new Set(sums).size === 6) found = true
      return
    }
    for (const v of [1, 2, 3]) {
      if (cells.filter((c) => c === v).length === 3) continue
      cells.push(v)
      fill()
      cells.pop()
    }
  }
  fill()
  expect(found).toBe(false)
  for (const n of [1, 2, 3]) expect(judge('distinct-sums', `${n}\n`, 'IMPOSSIBLE\n')).toBe(true)
  expect(judge('distinct-sums', '4\n', 'IMPOSSIBLE\n')).toBe(false)
  expect(judge('distinct-sums', '4\n', '1 1 3 2\n2 1 2 4\n3 3 3 4\n2 1 4 4\n')).toBe(true)
  expect(judge('distinct-sums', '4\n', '1 1 2 3\n2 1 2 4\n3 3 3 4\n2 1 4 4\n')).toBe(false)
  expect(judge('distinct-sums', '2\n', '1 1\n2 2\n')).toBe(false)
})

test('grid-path: the rule for the ends agrees with a search', () => {
  for (let n = 1; n <= 7; n++) {
    for (let m = 1; m <= 12; m++) {
      if (n * m < 2 || n * m > 25 && !(n === 3 && m === 10)) continue
      for (let start = 0; start < n * m; start++) {
        // All squares in which a path through every square can end.
        const ends = new Set<number>()
        const seen = new Uint8Array(n * m)
        const walk = (at: number, count: number) => {
          if (count === n * m) return void ends.add(at)
          seen[at] = 1
          for (const [dy, dx] of [[0, 1], [1, 0], [0, -1], [-1, 0]]) {
            const [y, x] = [Math.floor(at / m) + dy, (at % m) + dx]
            if (y >= 0 && x >= 0 && y < n && x < m && !seen[y * m + x]) walk(y * m + x, count + 1)
          }
          seen[at] = 0
        }
        walk(start, 1)
        for (let end = 0; end < n * m; end++) {
          if (end === start) continue
          const text = [n, m, Math.floor(start / m) + 1, (start % m) + 1, Math.floor(end / m) + 1, (end % m) + 1] as const
          expect(gridPathExists(...text), text.join(' ')).toBe(ends.has(end))
        }
      }
    }
  }
  expect(judge('grid-path', '1\n2 2 1 1 2 1\n', 'YES\nRDL\n')).toBe(true)
  expect(judge('grid-path', '1\n2 2 1 1 2 1\n', 'YES\nDRU\n')).toBe(false)
  expect(judge('grid-path', '1\n2 2 1 1 2 1\n', 'YES\nRLR\n')).toBe(false)
  expect(judge('grid-path', '1\n2 2 1 1 2 1\n', 'NO\n')).toBe(false)
}, 60_000)

test('list-of-sums', () => {
  expect(judge('list-of-sums', '4\n4 4 4 6 6 6\n', '1 3 3 3\n')).toBe(true)
  expect(judge('list-of-sums', '4\n4 4 4 6 6 6\n', '4 2 2 2\n')).toBe(true)
  expect(judge('list-of-sums', '4\n4 4 4 6 6 6\n', '1 3 3 4\n')).toBe(false)
  expect(judge('list-of-sums', '3\n3 4 5\n', '0 3 4\n')).toBe(false)
})

test('bit-string', () => {
  const least = new Map<number, number>()
  const strings: [string, number][] = []
  for (let length = 1; length <= 10; length++) {
    for (let code = 0; code < 1 << length; code++) {
      const s = code.toString(2).padStart(length, '0')
      const parts = new Set<string>()
      for (let set = 1; set < 1 << length; set++) parts.add([...s].filter((_, i) => (set >> i) & 1).join(''))
      if (!least.has(parts.size)) least.set(parts.size, length)
      strings.push([s, parts.size])
    }
  }
  for (const [s, n] of strings) {
    expect(judge('bit-string', `${n}\n`, `${s}\n`)).toBe(least.get(n) === s.length)
    expect(judge('bit-string', `${n + 1}\n`, `${s}\n`)).toBe(false)
  }
}, 60_000)

test('difference-to-zero', () => {
  const solve = (x: number[]): string[] | undefined => {
    if (x.length === 1) return x[0] ? undefined : []
    for (let i = 0; i < x.length; i++) {
      for (let j = 0; j < i; j++) {
        const rest = solve([...x.filter((_, k) => k !== i && k !== j), Math.abs(x[i] - x[j])])
        if (rest) return [`${x[i]} ${x[j]}`, ...rest]
      }
    }
  }
  for (let round = 0; round < 500; round++) {
    const x = Array.from({ length: 2 + next(4) }, () => 1 + next(9))
    const input = `${x.length}\n${x.join(' ')}\n`
    const steps = solve(x)
    expect(judge('difference-to-zero', input, '-1\n')).toBe(!steps)
    if (steps) expect(judge('difference-to-zero', input, steps.join('\n'))).toBe(true)
  }
  expect(judge('difference-to-zero', '2\n1 2\n', '1 2\n')).toBe(false)
  expect(judge('difference-to-zero', '3\n1 2 3\n', '3 3\n0 1\n')).toBe(false)
})
