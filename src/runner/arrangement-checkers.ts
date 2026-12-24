import type { Verdict } from './checkers'
import { components } from './connectivity-checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const linesOf = (s: string) => s.split('\n').map((l) => l.trim()).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })
const INVALID = bad('This is not a valid input.')
const isImpossible = (output: string) => output.trim() === 'IMPOSSIBLE'

/** What is wrong if these texts are not a permutation of 1 to n? */
function notPermutation(texts: string[], n: number): string | undefined {
  if (texts.length !== n) return `expected ${n} numbers, got ${texts.length}`
  const seen = new Uint8Array(n + 1)
  for (const t of texts) {
    const v = /^\d{1,9}$/.test(t) ? Number(t) : 0
    if (v < 1 || v > n) return `${t.slice(0, 20)} is not a number from 1 to ${n}`
    if (seen[v]++) return `${v} is there twice`
  }
}

/** Raab Game I: YES with two orders of the cards that give the scores a and b, or NO. */
function raabGame(input: string, output: string): Verdict {
  const [t, ...rest] = tokens(input).map(Number)
  if (!(t >= 1) || rest.length !== 3 * t) return INVALID
  const lines = linesOf(output)
  let at = 0
  for (let i = 0; i < t; i++) {
    const [n, a, b] = rest.slice(3 * i, 3 * i + 3)
    // With points, both players must score: the player with the first point got it with a card that the other one lacks elsewhere.
    const possible = a + b <= n && (a === 0) === (b === 0)
    const word = lines[at++]
    if (word !== 'YES' && word !== 'NO') return bad(`Test ${i + 1}: expected YES or NO, got ${word === undefined ? 'nothing' : `“${word.slice(0, 40)}”`}.`)
    if ((word === 'YES') !== possible) return bad(`Test ${i + 1}: ${possible ? 'such a game exists' : 'no such game exists'}, so ${word} is wrong.`)
    if (word === 'NO') continue
    const players = [tokens(lines[at++] ?? ''), tokens(lines[at++] ?? '')]
    for (const [p, cards] of players.entries()) {
      const wrong = notPermutation(cards, n)
      if (wrong) return bad(`Test ${i + 1}, player ${p + 1}: ${wrong}.`)
    }
    const score = [0, 0]
    players[0].forEach((c, k) => {
      if (Number(c) > Number(players[1][k])) score[0]++
      if (Number(c) < Number(players[1][k])) score[1]++
    })
    if (score[0] !== a || score[1] !== b) return bad(`Test ${i + 1}: this game ends ${score[0]} : ${score[1]}, not ${a} : ${b}.`)
  }
  if (at !== lines.length) return bad('There are more lines than expected.')
  return good('Valid: every game ends with the given scores.')
}

/** Grid Coloring I and II: change every letter, and let no two neighbours be equal. */
function gridColoring(letters: string) {
  return (input: string, output: string): Verdict => {
    const [ns, ms, ...old] = tokens(input)
    const [n, m] = [Number(ns), Number(ms)]
    if (!(n >= 1 && m >= 1) || old.length !== n || old.some((r) => r.length !== m)) return INVALID
    if (isImpossible(output)) {
      if (letters.length === 4) return bad('There is always a solution, so IMPOSSIBLE is wrong.')
      return threeColorsPossible(old, n, m, letters) ? bad('This grid has a solution, so IMPOSSIBLE is wrong.') : good('Valid: this grid has no solution.')
    }
    const grid = linesOf(output)
    if (grid.length !== n) return bad(`Expected ${n} rows, got ${grid.length}.`)
    for (let r = 0; r < n; r++) {
      if (grid[r].length !== m) return bad(`Row ${r + 1}: expected ${m} letters, got ${grid[r].length}.`)
      for (let c = 0; c < m; c++) {
        const x = grid[r][c]
        const where = `Row ${r + 1}, column ${c + 1}`
        if (!letters.includes(x)) return bad(`${where}: ${x} is not one of the letters ${[...letters].join(', ')}.`)
        if (x === old[r][c]) return bad(`${where}: the letter ${x} was not changed.`)
        if (c && grid[r][c - 1] === x) return bad(`${where}: the square to the left has the letter ${x} too.`)
        if (r && grid[r - 1][c] === x) return bad(`${where}: the square above has the letter ${x} too.`)
      }
    }
    return good('Valid: every letter changed, and no two neighbours are equal.')
  }
}

/** Each square may take two letters, so this is a question for 2-SAT: node 2·cell + i means "the square takes its i-th letter". */
function threeColorsPossible(old: string[], n: number, m: number, letters: string): boolean {
  const choices = (r: number, c: number) => [...letters].filter((x) => x !== old[r][c])
  const arrows: [number, number][] = []
  const forbid = (p: number, q: number) => arrows.push([p, q ^ 1], [q, p ^ 1])
  for (let r = 0; r < n; r++) {
    for (let c = 0; c < m; c++) {
      const own = choices(r, c)
      for (const [dr, dc] of [[0, 1], [1, 0]]) {
        if (r + dr >= n || c + dc >= m) continue
        const next = choices(r + dr, c + dc)
        own.forEach((x, i) => {
          const j = next.indexOf(x)
          if (j >= 0) forbid(2 * (r * m + c) + i, 2 * ((r + dr) * m + c + dc) + j)
        })
      }
    }
  }
  // The nodes of the helper are counted from 1.
  const { of } = components(2 * n * m, arrows.map(([p, q]) => [p + 1, q + 1]))
  for (let cell = 0; cell < n * m; cell++) if (of[2 * cell + 1] === of[2 * cell + 2]) return false
  return true
}

/** Inverse Inversions: a permutation of 1 to n with exactly k inversions. */
function inverseInversions(input: string, output: string): Verdict {
  const [n, k] = tokens(input).map(Number)
  if (!(n >= 1) || !(k >= 0)) return INVALID
  const p = tokens(output)
  const wrong = notPermutation(p, n)
  if (wrong) return bad(`This is not a permutation: ${wrong}.`)
  const tree = new Int32Array(n + 1)
  let inversions = 0
  for (let i = 0; i < n; i++) {
    const v = Number(p[i])
    let smaller = 0
    for (let j = v; j > 0; j -= j & -j) smaller += tree[j]
    inversions += i - smaller
    for (let j = v; j <= n; j += j & -j) tree[j]++
  }
  return inversions === k ? good(`Valid: the permutation has exactly ${k} inversions.`) : bad(`This permutation has ${inversions} inversions, not ${k}.`)
}

function longestIncreasing(p: number[]): number {
  const ends: number[] = []
  for (const v of p) {
    const i = ends.findIndex((e) => e >= v)
    if (i < 0) ends.push(v)
    else ends[i] = v
  }
  return ends.length
}

/** Monotone Subsequences: permutations whose longest monotone subsequence has exactly k elements. */
function monotoneSubsequences(input: string, output: string): Verdict {
  const [t, ...rest] = tokens(input).map(Number)
  if (!(t >= 1) || rest.length !== 2 * t) return INVALID
  const lines = linesOf(output)
  if (lines.length !== t) return bad(`Expected ${t} lines, got ${lines.length}.`)
  for (let i = 0; i < t; i++) {
    const [n, k] = [rest[2 * i], rest[2 * i + 1]]
    // Erdős and Szekeres: more than k² numbers always contain a monotone subsequence with k + 1 of them.
    const possible = n <= k * k
    if (lines[i] === 'IMPOSSIBLE') {
      if (possible) return bad(`Test ${i + 1}: there is such a permutation, so IMPOSSIBLE is wrong.`)
      continue
    }
    const texts = tokens(lines[i])
    const wrong = notPermutation(texts, n)
    if (wrong) return bad(`Test ${i + 1}: ${wrong}.`)
    const p = texts.map(Number)
    const longest = Math.max(longestIncreasing(p), longestIncreasing([...p].reverse()))
    if (longest !== k) return bad(`Test ${i + 1}: the longest monotone subsequence has ${longest} elements, not ${k}.`)
  }
  return good('Valid: every longest monotone subsequence has the right length.')
}

/** Permutation Prime Sums: two permutations whose sums are all prime. */
function primeSums(input: string, output: string): Verdict {
  const n = Number(input.trim())
  if (!(n >= 1)) return INVALID
  if (isImpossible(output)) return bad('There is always a solution, so IMPOSSIBLE is wrong.')
  const all = tokens(output)
  if (all.length !== 2 * n) return bad(`Expected two permutations with ${n} numbers each, got ${all.length} numbers.`)
  const rows = [all.slice(0, n), all.slice(n)]
  for (const [i, row] of rows.entries()) {
    const wrong = notPermutation(row, n)
    if (wrong) return bad(`Permutation ${i + 1}: ${wrong}.`)
  }
  const composite = new Uint8Array(2 * n + 1)
  for (let p = 2; p * p <= 2 * n; p++) if (!composite[p]) for (let q = p * p; q <= 2 * n; q += p) composite[q] = 1
  for (let i = 0; i < n; i++) {
    const sum = Number(rows[0][i]) + Number(rows[1][i])
    if (composite[sum]) return bad(`Position ${i + 1}: ${rows[0][i]} + ${rows[1][i]} = ${sum} is not prime.`)
  }
  return good('Valid: all sums are prime.')
}

/** Third Permutation: differs from both given permutations at every position. */
function thirdPermutation(input: string, output: string): Verdict {
  const [n, ...rest] = tokens(input).map(Number)
  if (!(n >= 2) || rest.length !== 2 * n) return INVALID
  // For n >= 3, every position and every number has n - 2 allowed partners, so a complete matching exists.
  if (isImpossible(output)) return n === 2 ? good('Valid: for n = 2, there is no third permutation.') : bad('There is always a solution for n ≥ 3, so IMPOSSIBLE is wrong.')
  const c = tokens(output)
  const wrong = notPermutation(c, n)
  if (wrong) return bad(`This is not a permutation: ${wrong}.`)
  for (let i = 0; i < n; i++) {
    const v = Number(c[i])
    if (v === rest[i] || v === rest[n + i]) return bad(`Position ${i + 1}: the ${v === rest[i] ? 'first' : 'second'} permutation has the number ${v} there too.`)
  }
  return good('Valid: the permutation differs from both others at every position.')
}

/** Erdős–Gallai: can these numbers of games be reached with at most one game per pair? */
function degreesPossible(x: number[]): boolean {
  const d = [...x].sort((a, b) => b - a)
  const n = d.length
  const suffix = new Array<number>(n + 1).fill(0)
  for (let i = n - 1; i >= 0; i--) suffix[i] = suffix[i + 1] + d[i]
  if (suffix[0] % 2) return false
  let left = 0
  let large = n // players with index < large want at least k games
  for (let k = 1; k <= n; k++) {
    left += d[k - 1]
    while (large > 0 && d[large - 1] < k) large--
    const from = Math.max(large, k)
    if (left > k * (k - 1) + k * (from - k) + suffix[from]) return false
  }
  return true
}

/** Chess Tournament: every player gets the number of games that they want. */
function chessTournament(input: string, output: string): Verdict {
  const [n, ...x] = tokens(input).map(Number)
  if (!(n >= 1) || x.length !== n) return INVALID
  if (isImpossible(output)) return degreesPossible(x) ? bad('There is a solution, so IMPOSSIBLE is wrong.') : good('Valid: these wishes can\'t all be fulfilled.')
  const out = tokens(output)
  if (!out.length || out.some((t) => !/^\d{1,9}$/.test(t))) return bad('Print the number of games and then one pair of players for each game, or IMPOSSIBLE.')
  const [k, ...pairs] = out.map(Number)
  if (pairs.length !== 2 * k) return bad(`For ${k} games, ${2 * k} numbers must follow, but there are ${pairs.length}.`)
  const games = new Array<number>(n).fill(0)
  const seen = new Set<number>()
  for (let i = 0; i < k; i++) {
    const [a, b] = [Math.min(pairs[2 * i], pairs[2 * i + 1]), Math.max(pairs[2 * i], pairs[2 * i + 1])]
    if (a < 1 || b > n) return bad(`Game ${i + 1}: the players must be numbers from 1 to ${n}.`)
    if (a === b) return bad(`Game ${i + 1}: player ${a} can't play against themself.`)
    if (seen.has(a * (n + 1) + b)) return bad(`Players ${a} and ${b} meet twice.`)
    seen.add(a * (n + 1) + b)
    games[a - 1]++
    games[b - 1]++
  }
  const wrong = games.findIndex((g, i) => g !== x[i])
  if (wrong >= 0) return bad(`Player ${wrong + 1} gets ${games[wrong]} games, but wants ${x[wrong]}.`)
  return good('Valid: every player gets the number of games that they want.')
}

/** The smallest number of colors: cover all nodes with independent sets, one color at a time. */
function fewestColors(n: number, near: number[]): number {
  const all = (1 << n) - 1
  const free = new Uint8Array(1 << n) // free[s]: no edge inside s
  free[0] = 1
  for (let s = 1; s <= all; s++) {
    const low = 31 - Math.clz32(s & -s)
    free[s] = free[s & (s - 1)] && !(near[low] & s) ? 1 : 0
  }
  const colors = new Uint8Array(1 << n)
  for (let s = 1; s <= all; s++) {
    const low = s & -s
    const rest = s ^ low
    let best = 99
    for (let part = rest; ; part = (part - 1) & rest) {
      if (free[part | low]) best = Math.min(best, colors[rest ^ part] + 1)
      if (!part) break
    }
    colors[s] = best
  }
  return colors[all]
}

/** Graph Coloring: a coloring with the smallest number of colors. */
function graphColoring(input: string, output: string): Verdict {
  const [n, m, ...ends] = tokens(input).map(Number)
  if (!(n >= 1 && n <= 16) || ends.length !== 2 * m) return INVALID
  const out = tokens(output)
  if (out.some((t) => !/^\d{1,3}$/.test(t)) || out.length !== n + 1) return bad(`Print the number of colors and then ${n} colors.`)
  const [k, ...color] = out.map(Number)
  const outside = color.findIndex((c) => c < 1 || c > k)
  if (outside >= 0) return bad(`Node ${outside + 1}: the color ${color[outside]} is not from 1 to ${k}.`)
  const near = new Array<number>(n).fill(0)
  for (let i = 0; i < m; i++) {
    const [a, b] = [ends[2 * i], ends[2 * i + 1]]
    if (color[a - 1] === color[b - 1]) return bad(`The edge ${a} ${b} connects two nodes with the color ${color[a - 1]}.`)
    near[a - 1] |= 1 << (b - 1)
    near[b - 1] |= 1 << (a - 1)
  }
  const best = fewestColors(n, near)
  return k === best ? good(`Valid: a coloring with ${best} ${best === 1 ? 'color' : 'colors'}, the smallest possible number.`) : bad(`The coloring uses ${k} colors, but ${best} are enough.`)
}

/** Can an n × m grid be filled with L-trominos? */
const trominosFit = (n: number, m: number) => (n * m) % 3 === 0 && Math.min(n, m) >= 2 && !((n === 3 && m % 2) || (m === 3 && n % 2))

/** Filling Trominos: each group of equal neighbours is one L-tromino. */
function trominos(input: string, output: string): Verdict {
  const [t, ...rest] = tokens(input).map(Number)
  if (!(t >= 1) || rest.length !== 2 * t) return INVALID
  const lines = linesOf(output)
  let at = 0
  for (let i = 0; i < t; i++) {
    const [n, m] = [rest[2 * i], rest[2 * i + 1]]
    const possible = trominosFit(n, m)
    const word = lines[at++]
    if (word !== 'YES' && word !== 'NO') return bad(`Test ${i + 1}: expected YES or NO, got ${word === undefined ? 'nothing' : `“${word.slice(0, 40)}”`}.`)
    if ((word === 'YES') !== possible) return bad(`Test ${i + 1}: a ${n} × ${m} grid ${possible ? 'can' : 'can\'t'} be filled, so ${word} is wrong.`)
    if (word === 'NO') continue
    const grid = lines.slice(at, at + n)
    at += n
    if (grid.length !== n || grid.some((r) => r.length !== m || !/^[A-Z]+$/.test(r))) return bad(`Test ${i + 1}: expected ${n} rows with ${m} letters from A to Z.`)
    // Each square needs: exactly one square of the group has two equal neighbours, at a right angle, and the other two have one.
    for (let r = 0; r < n; r++) {
      for (let c = 0; c < m; c++) {
        const same = (y: number, x: number) => grid[y]?.[x] === grid[r][c]
        const count = (y: number, x: number) => [[0, 1], [0, -1], [1, 0], [-1, 0]].filter(([dy, dx]) => grid[y + dy]?.[x + dx] === grid[y][x]).length
        const [up, down, left, right] = [same(r - 1, c), same(r + 1, c), same(r, c - 1), same(r, c + 1)]
        const near = [up, down, left, right].filter(Boolean).length
        const ok =
          near === 2
            ? up !== down && count(up ? r - 1 : r + 1, c) === 1 && count(r, left ? c - 1 : c + 1) === 1
            : near === 1 && (up || down ? count(up ? r - 1 : r + 1, c) : count(r, left ? c - 1 : c + 1)) === 2
        if (!ok) return bad(`Test ${i + 1}: the group of letters ${grid[r][c]} at row ${r + 1}, column ${c + 1} is not one L-tromino.`)
      }
    }
  }
  if (at !== lines.length) return bad('There are more lines than expected.')
  return good('Valid: every grid is filled with L-trominos, wherever that is possible.')
}

/** Distinct Sums Grid: each number n times, and 2n different sums. */
function distinctSums(input: string, output: string): Verdict {
  const n = Number(input.trim())
  if (!(n >= 1)) return INVALID
  if (isImpossible(output)) return n <= 3 ? good(`Valid: for n = ${n}, there is no such grid.`) : bad('There is a solution for every n ≥ 4, so IMPOSSIBLE is wrong.')
  const cells = tokens(output)
  if (cells.length !== n * n) return bad(`Expected ${n * n} numbers, got ${cells.length}.`)
  const count = new Int32Array(n + 1)
  const rows = new Array<number>(n).fill(0)
  const columns = new Array<number>(n).fill(0)
  for (let i = 0; i < n * n; i++) {
    const v = /^\d{1,5}$/.test(cells[i]) ? Number(cells[i]) : 0
    if (v < 1 || v > n) return bad(`${cells[i].slice(0, 20)} is not a number from 1 to ${n}.`)
    count[v]++
    rows[Math.floor(i / n)] += v
    columns[i % n] += v
  }
  for (let v = 1; v <= n; v++) if (count[v] !== n) return bad(`The number ${v} is there ${count[v]} times, not ${n} times.`)
  const seen = new Map<number, string>()
  for (const [i, sum] of [...rows, ...columns].entries()) {
    const name = i < n ? `row ${i + 1}` : `column ${i - n + 1}`
    if (seen.has(sum)) return bad(`The sum ${sum} appears twice: in ${seen.get(sum)} and ${name}.`)
    seen.set(sum, name)
  }
  return good(`Valid: all ${2 * n} sums are different.`)
}

/** Is there a path from a to b that visits each square of an n × m grid once? (Itai, Papadimitriou and Szwarcfiter, 1982) */
export function gridPathExists(n: number, m: number, y1: number, x1: number, y2: number, x2: number): boolean {
  if (n > m) return gridPathExists(m, n, x1, y1, x2, y2)
  const [c1, c2] = [(y1 + x1) % 2, (y2 + x2) % 2]
  if ((n * m) % 2 ? c1 || c2 : c1 === c2) return false
  if (n === 1) return Math.min(x1, x2) === 1 && Math.max(x1, x2) === m
  if (n === 2) return !(x1 === x2 && x1 > 1 && x1 < m)
  if (n === 3 && m % 2 === 0) {
    // p is the end whose color differs from the two corners on the left. It cuts the grid if it is too far to the left.
    const [p, q] = c1 ? [[y1, x1], [y2, x2]] : [[y2, x2], [y1, x1]]
    return !(p[0] === 2 ? p[1] < q[1] : p[1] < q[1] - 1)
  }
  return true
}

/** Grid Path Construction: YES with a path through all squares, or NO. */
function gridPath(input: string, output: string): Verdict {
  const [t, ...rest] = tokens(input).map(Number)
  if (!(t >= 1) || rest.length !== 6 * t) return INVALID
  const lines = linesOf(output)
  let at = 0
  for (let i = 0; i < t; i++) {
    const [n, m, y1, x1, y2, x2] = rest.slice(6 * i, 6 * i + 6)
    const possible = gridPathExists(n, m, y1, x1, y2, x2)
    const word = lines[at++]
    if (word !== 'YES' && word !== 'NO') return bad(`Test ${i + 1}: expected YES or NO, got ${word === undefined ? 'nothing' : `“${word.slice(0, 40)}”`}.`)
    if ((word === 'YES') !== possible) return bad(`Test ${i + 1}: ${possible ? 'there is a path' : 'there is no path'}, so ${word} is wrong.`)
    if (word === 'NO') continue
    const path = lines[at++] ?? ''
    if (!/^[UDLR]*$/.test(path) || path.length !== n * m - 1) return bad(`Test ${i + 1}: a path through all squares has ${n * m - 1} letters U, D, L or R.`)
    const seen = new Uint8Array(n * m)
    let [y, x] = [y1 - 1, x1 - 1]
    seen[y * m + x] = 1
    for (const [k, d] of [...path].entries()) {
      if (d === 'U') y--
      if (d === 'D') y++
      if (d === 'L') x--
      if (d === 'R') x++
      if (y < 0 || x < 0 || y >= n || x >= m) return bad(`Test ${i + 1}: step ${k + 1} leaves the grid.`)
      if (seen[y * m + x]) return bad(`Test ${i + 1}: step ${k + 1} comes to the square (${y + 1}, ${x + 1}) for the second time.`)
      seen[y * m + x] = 1
    }
    if (y !== y2 - 1 || x !== x2 - 1) return bad(`Test ${i + 1}: the path ends at (${y + 1}, ${x + 1}), not at (${y2}, ${x2}).`)
  }
  if (at !== lines.length) return bad('There are more lines than expected.')
  return good('Valid: every path visits each square exactly once.')
}

/** List of Sums: any list whose pair sums are the given ones. */
function listOfSums(input: string, output: string): Verdict {
  const [n, ...b] = tokens(input).map(Number)
  if (!(n >= 3) || b.length !== (n * (n - 1)) / 2) return INVALID
  const a = tokens(output)
  if (a.length !== n) return bad(`Expected ${n} numbers, got ${a.length}.`)
  if (a.some((t) => !/^\d{1,10}$/.test(t) || Number(t) < 1)) return bad('The list may only contain positive whole numbers.')
  const sums: number[] = []
  for (let i = 0; i < n; i++) for (let j = 0; j < i; j++) sums.push(Number(a[i]) + Number(a[j]))
  sums.sort((p, q) => p - q)
  b.sort((p, q) => p - q)
  const wrong = sums.findIndex((s, i) => s !== b[i])
  return wrong < 0 ? good('Valid: the sums of all pairs are exactly the given numbers.') : bad(`In increasing order, sum number ${wrong + 1} is ${sums[wrong]}, but it should be ${b[wrong]}.`)
}

/** Binary Subsequences: a shortest bit string with exactly n different subsequences. */
function binarySubsequences(input: string, output: string): Verdict {
  const n = Number(input.trim())
  if (!(n >= 1)) return INVALID
  const s = output.trim()
  if (!/^[01]+$/.test(s)) return bad('The output must be one string of the digits 0 and 1.')
  // Let x and y be 1 + the number of different subsequences that end in 0 and in 1. A new 0 turns x into x + y, a new 1 does the same to y.
  let [x, y] = [1, 1]
  for (const bit of s) {
    if (bit === '0') x += y
    else y += x
    if (x + y - 2 > n) break
  }
  if (x + y - 2 !== n) return bad(x + y - 2 > n ? `This string has more than ${n} different subsequences.` : `This string has ${x + y - 2} different subsequences, not ${n}.`)
  // Backwards, the larger number loses the smaller one: that is Euclid's algorithm. Its number of steps is the length.
  let least = Infinity
  for (let first = 1; first <= (n + 2) / 2; first++) {
    let [p, q, steps] = [n + 2 - first, first, 0]
    while (q) {
      steps += Math.floor(p / q)
      ;[p, q] = [q, p % q]
    }
    if (p === 1) least = Math.min(least, steps - 1)
  }
  return s.length === least ? good(`Valid: exactly ${n} different subsequences, and no shorter string has that many.`) : bad(`The string has ${s.length} digits, but ${least} are enough.`)
}

/** Replace with Difference: n - 1 operations that leave a single 0. */
function replaceWithDifference(input: string, output: string): Verdict {
  const [n, ...x] = tokens(input).map(Number)
  if (!(n >= 2) || x.length !== n || x.some((v) => !(v >= 1))) return INVALID
  const out = tokens(output)
  if (out.length === 1 && out[0] === '-1') {
    // The last number is a sum of all numbers with plus and minus signs. So it can be 0 exactly if some of them make up half of the total.
    const total = x.reduce((a, b) => a + b, 0)
    let sums = 1n
    for (const v of x) sums |= sums << BigInt(v)
    return total % 2 === 0 && (sums >> BigInt(total / 2)) & 1n ? bad('There is a solution, so -1 is wrong.') : good('Valid: a single 0 can\'t be reached.')
  }
  if (out.length !== 2 * (n - 1) || out.some((t) => !/^\d{1,7}$/.test(t))) return bad(`Expected ${n - 1} lines with two numbers each, or -1.`)
  const count = new Map<number, number>()
  const add = (v: number, by: number) => count.set(v, (count.get(v) ?? 0) + by)
  for (const v of x) add(v, 1)
  let last = -1
  for (let i = 0; i < n - 1; i++) {
    const [a, b] = [Number(out[2 * i]), Number(out[2 * i + 1])]
    for (const v of [a, b]) {
      if (!count.get(v)) return bad(`Operation ${i + 1}: the number ${v} is not in the array${a === b ? ' twice' : ''}.`)
      add(v, -1)
    }
    last = Math.abs(a - b)
    add(last, 1)
  }
  return last === 0 ? good('Valid: the last number is 0.') : bad(`The last number is ${last}, not 0.`)
}

export const ARRANGEMENT_CHECKS = {
  'raab-game': raabGame,
  'four-letter-grid': gridColoring('ABCD'),
  'three-letter-grid': gridColoring('ABC'),
  'k-inversions': inverseInversions,
  'monotone-permutation': monotoneSubsequences,
  'prime-sums': primeSums,
  'third-permutation': thirdPermutation,
  'chess-games': chessTournament,
  'fewest-colors': graphColoring,
  trominos,
  'distinct-sums': distinctSums,
  'grid-path': gridPath,
  'list-of-sums': listOfSums,
  'bit-string': binarySubsequences,
  'difference-to-zero': replaceWithDifference,
}
