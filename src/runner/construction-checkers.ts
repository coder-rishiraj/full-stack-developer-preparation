import type { Verdict } from './checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })

/** Reversal Sorting: at most n reversals of subarrays that sort a permutation. */
function sortingReversals(input: string, output: string): Verdict {
  const [n, ...rest] = tokens(input).map(Number)
  const x = rest.slice(0, n)
  if (!(n >= 1) || x.length !== n || [...x].sort((a, b) => a - b).some((v, i) => v !== i + 1)) return bad('This is not a valid input.')
  const out = tokens(output)
  if (!out.length) return bad('The output is empty. First print the number of reversals.')
  if (out.some((t) => !/^\d+$/.test(t))) return bad('The output may only contain whole numbers.')
  const [k, ...ends] = out.map(Number)
  if (k > n) return bad(`${k} reversals are too many: at most ${n} are allowed.`)
  if (ends.length !== 2 * k) return bad(`For ${k} reversals, ${2 * k} positions must follow, but there are ${ends.length}.`)
  for (let i = 0; i < k; i++) {
    const a = ends[2 * i]
    const b = ends[2 * i + 1]
    if (a < 1 || b > n || a > b) return bad(`Reversal ${i + 1}: ${a} ${b} is not a range of positions from 1 to ${n}.`)
    for (let l = a - 1, r = b - 1; l < r; l++, r--) [x[l], x[r]] = [x[r], x[l]]
  }
  const wrong = x.findIndex((v, i) => v !== i + 1)
  if (wrong >= 0) return bad(`After all reversals, position ${wrong + 1} holds ${x[wrong]}. The array is not sorted.`)
  return good(`Valid: ${k} ${k === 1 ? 'reversal sorts' : 'reversals sort'} the array, and at most ${n} are allowed.`)
}

/** The length of the longest palindromic substring (Manacher's algorithm). */
function longestPalindromeLength(s: string): number {
  const n = s.length
  let best = 0
  for (const even of [0, 1]) {
    // radius[i]: how many letters match on each side of centre i (even: the centre is the gap before i)
    const radius = new Int32Array(n)
    for (let i = 0, l = 0, r = -1; i < n; i++) {
      let k = i > r ? 1 - even : Math.min(radius[l + r - i + even], r - i + 1)
      while (i + k < n && i - k - even >= 0 && s[i + k] === s[i - k - even]) k++
      radius[i] = k
      if (i + k - 1 > r) [l, r] = [i - k + 1 - even, i + k - 1]
      best = Math.max(best, 2 * k - 1 + even)
    }
  }
  return best
}

/** Longest Palindrome (CSES): any palindromic substring of the largest length. */
function anyLongestPalindrome(input: string, output: string): Verdict {
  const s = input.trim()
  if (!/^[a-z]+$/.test(s)) return bad('This is not a valid input.')
  const out = output.trim()
  if (!out) return bad('The output is empty.')
  if (!s.includes(out)) return bad('The output is not a substring of the input.')
  for (let i = 0, j = out.length - 1; i < j; i++, j--) {
    if (out[i] !== out[j]) return bad(`Not a palindrome: letter ${i + 1} is ${out[i]}, but letter ${j + 1} is ${out[j]}.`)
  }
  const best = longestPalindromeLength(s)
  if (out.length < best) return bad(`This palindrome has the length ${out.length}, but there is one with the length ${best}.`)
  return good(`Valid: a palindrome in the string with the largest length, ${best}.`)
}

/** The length of the longest substring that starts at two or more places (suffix automaton). */
function longestRepeatLength(s: string): number {
  const next = new Int32Array(52 * s.length + 52)
  const length = new Int32Array(2 * s.length + 2)
  const link = new Int32Array(2 * s.length + 2).fill(-1)
  let states = 1
  let last = 0
  for (let i = 0; i < s.length; i++) {
    const c = s.charCodeAt(i) - 97
    const now = states++
    length[now] = length[last] + 1
    let p = last
    for (; p >= 0 && !next[26 * p + c]; p = link[p]) next[26 * p + c] = now
    if (p < 0) link[now] = 0
    else {
      const q = next[26 * p + c]
      if (length[q] === length[p] + 1) link[now] = q
      else {
        const copy = states++
        length[copy] = length[p] + 1
        next.copyWithin(26 * copy, 26 * q, 26 * q + 26)
        link[copy] = link[q]
        link[q] = link[now] = copy
        for (; p >= 0 && next[26 * p + c] === q; p = link[p]) next[26 * p + c] = copy
      }
    }
    last = now
  }
  // A state that another state links to stands for substrings with at least two end places.
  let best = 0
  for (let v = 1; v < states; v++) best = Math.max(best, length[link[v]])
  return best
}

/** Repeating Substring: any longest substring with two or more places, or -1. */
function longestRepeat(input: string, output: string): Verdict {
  const s = input.trim()
  if (!/^[a-z]+$/.test(s)) return bad('This is not a valid input.')
  const out = output.trim()
  const best = longestRepeatLength(s)
  if (out === '-1') return best ? bad(`There is a repeating substring with the length ${best}, so -1 is wrong.`) : good('Valid: no substring repeats.')
  if (!out) return bad('The output is empty.')
  const first = s.indexOf(out)
  if (first < 0) return bad('The output is not a substring of the input.')
  if (s.indexOf(out, first + 1) < 0) return bad('The output occurs only once in the string.')
  if (out.length < best) return bad(`This substring has the length ${out.length}, but there is a repeating one with the length ${best}.`)
  return good(`Valid: it occurs at two or more places, and ${best} is the largest possible length.`)
}

/** Inverse Suffix Array: any string of a–z with the given suffix array, or -1 if there is none. */
function stringOfSuffixArray(input: string, output: string): Verdict {
  const [n, ...order] = tokens(input).map(Number)
  const rank = new Int32Array(n + 2)
  if (!(n >= 1) || order.length !== n) return bad('This is not a valid input.')
  for (let i = 0; i < n; i++) {
    if (!(order[i] >= 1 && order[i] <= n) || rank[order[i]]) return bad('This is not a valid input.')
    rank[order[i]] = i + 1
  }
  // Neighbours in the order may only share their first letter if the rests are in order too.
  const mustGrow = (i: number) => rank[order[i] + 1] > rank[order[i + 1] + 1]
  let letters = 1
  for (let i = 0; i + 1 < n; i++) if (mustGrow(i)) letters++
  const out = output.trim()
  if (out === '-1') return letters <= 26 ? bad(`A string exists: ${letters} different ${letters === 1 ? 'letter is' : 'letters are'} enough. So -1 is wrong.`) : good(`Valid: ${letters} different letters would be needed, but there are only 26.`)
  if (!/^[a-z]+$/.test(out)) return bad('The output must be a string of the letters a–z, or -1.')
  if (out.length !== n) return bad(`Expected ${n} letters, got ${out.length}.`)
  for (let i = 0; i + 1 < n; i++) {
    const a = out[order[i] - 1]
    const b = out[order[i + 1] - 1]
    if (a > b || (a === b && mustGrow(i))) return bad(`The suffix at ${order[i]} should come before the suffix at ${order[i + 1]}, but in this string it doesn't.`)
  }
  return good('Valid: this string has exactly the given suffix array.')
}

/** Sum of Four Squares: for each number, any four non-negative integers whose squares add up to it. */
function fourSquares(input: string, output: string): Verdict {
  const [t, ...numbers] = tokens(input).map(Number)
  if (!(t >= 1) || numbers.length !== t || numbers.some((n) => !(n >= 0))) return bad('This is not a valid input.')
  const out = tokens(output)
  if (out.some((x) => !/^\d{1,7}$/.test(x))) return bad('The output may only contain non-negative whole numbers.')
  if (out.length !== 4 * t) return bad(`Expected ${4 * t} numbers, four for each test, but got ${out.length}.`)
  for (let i = 0; i < t; i++) {
    const four = out.slice(4 * i, 4 * i + 4).map(Number)
    const sum = four.reduce((a, x) => a + x * x, 0)
    if (sum !== numbers[i]) return bad(`Test ${i + 1}: ${four.map((x) => `${x}²`).join(' + ')} is ${sum}, not ${numbers[i]}.`)
  }
  return good('Valid: in each line, the four squares add up to the number.')
}

const P = 1_000_000_007
/** a · b modulo P for 0 <= a, b < P. The quotient may be off by one, which the last lines repair. */
function mulMod(a: number, b: number): number {
  const r = (Math.imul(a, b) - Math.imul(Math.floor((a * b) / P), P)) | 0
  return r < 0 ? r + P : r >= P ? r - P : r
}
function inverseMod(a: number): number {
  let result = 1
  for (let e = P - 2; e > 0; e = Math.floor(e / 2), a = mulMod(a, a)) if (e % 2) result = mulMod(result, a)
  return result
}

/** Is there a solution modulo P? Each row holds the coefficients and then the right side. */
function solvable(rows: Int32Array[], m: number): boolean {
  let top = 0
  for (let c = 0; c < m && top < rows.length; c++) {
    const r = rows.findIndex((row, i) => i >= top && row[c] !== 0)
    if (r < 0) continue
    ;[rows[top], rows[r]] = [rows[r], rows[top]]
    const from = rows[top]
    const inverse = inverseMod(from[c])
    for (let i = top + 1; i < rows.length; i++) {
      const row = rows[i]
      if (!row[c]) continue
      const factor = P - mulMod(row[c], inverse)
      for (let j = c; j <= m; j++) {
        const sum = row[j] + mulMod(factor, from[j])
        row[j] = sum >= P ? sum - P : sum
      }
    }
    top++
  }
  return rows.slice(top).every((row) => row[m] === 0)
}

/** System of Linear Equations: any solution modulo 10^9 + 7, or -1 if there is none. */
function linearEquations(input: string, output: string): Verdict {
  const [n, m, ...values] = tokens(input).map(Number)
  if (!(n >= 1 && m >= 1) || values.length !== n * (m + 1) || values.some((v) => !(v >= 0 && v < P))) return bad('This is not a valid input.')
  const rows = Array.from({ length: n }, (_, i) => Int32Array.from(values.slice(i * (m + 1), (i + 1) * (m + 1))))
  const out = tokens(output)
  if (out.length === 1 && out[0] === '-1') return solvable(rows, m) ? bad('This system has a solution, so -1 is wrong.') : good('Valid: this system has no solution.')
  if (out.some((x) => !/^\d{1,10}$/.test(x) || Number(x) >= P)) return bad('Each value must be a whole number from 0 to 10^9 + 6. If there is no solution, print only -1.')
  if (out.length !== m) return bad(`Expected ${m} values, but got ${out.length}.`)
  const x = out.map(Number)
  for (let i = 0; i < n; i++) {
    let sum = 0
    for (let j = 0; j < m; j++) sum = (sum + mulMod(rows[i][j], x[j])) % P
    if (sum !== rows[i][m]) return bad(`Equation ${i + 1}: the left side is ${sum}, but the right side is ${rows[i][m]}.`)
  }
  return good('Valid: the values satisfy every equation.')
}

export const CONSTRUCTION_CHECKS = {
  'four-squares': fourSquares,
  'linear-equations': linearEquations,
  'longest-repeat': longestRepeat,
  'string-of-suffix-array': stringOfSuffixArray,
  'longest-palindrome-in-line': anyLongestPalindrome,
  'sorting-reversals': sortingReversals,
}
export type ConstructionCheck = keyof typeof CONSTRUCTION_CHECKS
export const isConstructionCheck = (kind: string): kind is ConstructionCheck => kind in CONSTRUCTION_CHECKS
