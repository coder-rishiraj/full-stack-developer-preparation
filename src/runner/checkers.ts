import type { CheckKind, Runnable } from './context'
import { CONNECTIVITY_CHECKS, isConnectivityCheck } from './connectivity-checkers'
import { EULER_CHECKS, isEulerCheck } from './euler-checkers'
import { FLOW_CHECKS, isFlowCheck } from './flow-checkers'
import { CONSTRUCTION_CHECKS, isConstructionCheck } from './construction-checkers'
import { GRAPH_CHECKS, isGraphCheck } from './graph-checkers'
import { ORDER_CHECKS, isOrderCheck } from './order-checkers'

/** A verdict on an output, or null when the input is outside the problem's limits. */
export type Verdict = { ok: boolean; message: string } | null

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)

/** Reads the single integer n (1 ≤ n ≤ 10^6) that both checked problems take as input. */
function readN(input: string): number | null {
  const t = tokens(input)
  if (t.length !== 1 || !/^\d+$/.test(t[0])) return null
  const n = Number(t[0])
  return n >= 1 && n <= 1_000_000 ? n : null
}

/** Exact answer: compare whitespace-separated tokens, as the CSES judge does. */
export function sameTokens(output: string, expected: string): boolean {
  const a = tokens(output)
  const b = tokens(expected)
  return a.length === b.length && a.every((x, i) => x === b[i])
}

/** CSES Permutations: a permutation of 1..n with no adjacent pair differing by 1, or NO SOLUTION. */
function checkPermutations(input: string, output: string): Verdict {
  const n = readN(input)
  if (n === null) return null
  const possible = !(n === 2 || n === 3)
  const t = tokens(output)
  if (t.join(' ') === 'NO SOLUTION') {
    return possible
      ? { ok: false, message: `A beautiful permutation exists for n = ${n}, so NO SOLUTION is wrong.` }
      : { ok: true, message: `No beautiful permutation exists for n = ${n}.` }
  }
  if (!possible) return { ok: false, message: `No beautiful permutation exists for n = ${n}; expected NO SOLUTION.` }
  if (t.length !== n) return { ok: false, message: `Expected ${n} numbers, got ${t.length}.` }
  const seen = new Uint8Array(n + 1)
  let prev = 0
  for (let i = 0; i < n; i++) {
    const v = Number(t[i])
    if (!Number.isInteger(v) || v < 1 || v > n || seen[v]) return { ok: false, message: `"${t[i]}" is not a new number from 1 to ${n}.` }
    seen[v] = 1
    if (i > 0 && Math.abs(v - prev) === 1) return { ok: false, message: `${prev} and ${v} are adjacent and differ by 1.` }
    prev = v
  }
  return { ok: true, message: 'Valid: every number from 1 to n once, and no neighbours differ by 1.' }
}

/** CSES Two Sets: YES with two sets of equal sum covering 1..n, or NO when the total is odd. */
/** Whether some k distinct positions of `a` sum to x (k = 2, 3, 4; at most O(n^2) for the CSES limits). */
function kSumExists(a: number[], x: number, k: number): boolean {
  const n = a.length
  if (k === 2) {
    const seen = new Set<number>()
    for (const v of a) {
      if (seen.has(x - v)) return true
      seen.add(v)
    }
    return false
  }
  if (k === 3) {
    const sorted = [...a].sort((p, q) => p - q)
    for (let i = 0; i < n; i++) {
      let lo = i + 1
      let hi = n - 1
      while (lo < hi) {
        const sum = sorted[i] + sorted[lo] + sorted[hi]
        if (sum === x) return true
        if (sum < x) lo++
        else hi--
      }
    }
    return false
  }
  // k = 4: pair sums seen so far, from pairs that end before the current first index.
  const pairs = new Set<number>()
  for (let j = 0; j < n; j++) {
    for (let l = j + 1; l < n; l++) if (pairs.has(x - a[j] - a[l])) return true
    for (let i = 0; i < j; i++) pairs.add(a[i] + a[j])
  }
  return false
}

/** CSES Sum of Two / Three / Four Values: any k distinct positions whose values sum to x, or IMPOSSIBLE. */
function checkKSum(input: string, output: string, k: number): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  const x = t[1]
  const a = t.slice(2, 2 + n)
  if (!Number.isInteger(n) || a.length !== n || a.some((v) => !Number.isFinite(v))) return null
  const out = tokens(output)
  const exists = kSumExists(a, x, k)
  if (out.join(' ') === 'IMPOSSIBLE') {
    return exists
      ? { ok: false, message: `${k} positions with sum ${x} do exist, so IMPOSSIBLE is wrong.` }
      : { ok: true, message: `No ${k} positions sum to ${x}.` }
  }
  if (out.length !== k) return { ok: false, message: `Expected ${k} positions or IMPOSSIBLE, got ${out.length} values.` }
  const pos = out.map(Number)
  if (pos.some((p) => !Number.isInteger(p) || p < 1 || p > n)) return { ok: false, message: `Positions must be whole numbers from 1 to ${n}.` }
  if (new Set(pos).size !== k) return { ok: false, message: 'The positions must be different.' }
  const sum = pos.reduce((acc, p) => acc + a[p - 1], 0)
  return sum === x
    ? { ok: true, message: `Valid: the values at these positions sum to ${x}.` }
    : { ok: false, message: `The values at these positions sum to ${sum}, not ${x}.` }
}

/**
 * CSES Swap Round Sorting: the minimum number of rounds (0 if sorted, 1 if every cycle has
 * length at most 2, otherwise 2), and rounds of disjoint swaps that sort the array.
 */
function checkSwapRounds(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  const a = t.slice(1, 1 + n)
  if (!Number.isInteger(n) || a.length !== n) return null
  let longest = 0
  const seen = new Uint8Array(n + 1)
  for (let i = 1; i <= n; i++) {
    let len = 0
    for (let j = i; !seen[j]; j = a[j - 1]) {
      seen[j] = 1
      len++
    }
    longest = Math.max(longest, len)
  }
  const minimum = longest <= 1 ? 0 : longest === 2 ? 1 : 2
  const out = tokens(output).map(Number)
  let pos = 0
  const k = out[pos++]
  if (k !== minimum) return { ok: false, message: `The minimum number of rounds is ${minimum}, not ${out[0]}.` }
  const arr = [...a]
  for (let r = 1; r <= k; r++) {
    const c = out[pos++]
    if (!Number.isInteger(c) || c < 0) return { ok: false, message: `Round ${r} needs a swap count.` }
    const used = new Set<number>()
    for (let s = 0; s < c; s++) {
      const x = out[pos++]
      const y = out[pos++]
      if (![x, y].every((v) => Number.isInteger(v) && v >= 1 && v <= n)) return { ok: false, message: `Round ${r}: positions must be from 1 to ${n}.` }
      if (x === y) return { ok: false, message: `Round ${r}: position ${x} is swapped with itself.` }
      if (used.has(x) || used.has(y)) return { ok: false, message: `Round ${r}: a position is used in two swaps.` }
      used.add(x)
      used.add(y)
      ;[arr[x - 1], arr[y - 1]] = [arr[y - 1], arr[x - 1]]
    }
  }
  if (pos !== out.length) return { ok: false, message: 'There is extra output after the last round.' }
  for (let i = 0; i < n; i++) if (arr[i] !== i + 1) return { ok: false, message: 'After the rounds the array is not sorted.' }
  return { ok: true, message: `Valid: ${k} round${k === 1 ? '' : 's'}, the minimum, and the array ends sorted.` }
}

/** Largest n for which an IMPOSSIBLE on Two Stacks Sorting is checked (the check compares all pairs). */
const TWO_STACKS_LIMIT = 3000

/**
 * CSES Two Stacks Sorting: a stack (1 or 2) per number such that playing the moves, with every
 * number leaving as soon as it can, outputs 1..n; or IMPOSSIBLE. Solvability is decided by
 * 2-colouring the pairs "smaller first, larger later, and something below both even later".
 */
function checkTwoStacks(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  const p = t.slice(1, 1 + n)
  if (!Number.isInteger(n) || n < 1 || p.length !== n) return null
  const seen = new Uint8Array(n + 1)
  for (const v of p) {
    if (!Number.isInteger(v) || v < 1 || v > n || seen[v]) return null
    seen[v] = 1
  }
  const out = tokens(output)
  if (out.join(' ') === 'IMPOSSIBLE') {
    if (n > TWO_STACKS_LIMIT) return null
    const laterMin = new Array<number>(n + 1).fill(n + 1)
    for (let i = n - 1; i >= 0; i--) laterMin[i] = Math.min(p[i], laterMin[i + 1])
    const colour = new Uint8Array(n)
    for (let s = 0; s < n; s++) {
      if (colour[s]) continue
      colour[s] = 1
      const todo = [s]
      while (todo.length > 0) {
        const a = todo.pop()!
        for (let b = 0; b < n; b++) {
          const i = Math.min(a, b)
          const j = Math.max(a, b)
          if (i === j || p[i] > p[j] || laterMin[j + 1] > p[i]) continue
          if (colour[b] === colour[a]) return { ok: true, message: 'No assignment to two stacks works.' }
          if (!colour[b]) {
            colour[b] = 3 - colour[a]
            todo.push(b)
          }
        }
      }
    }
    return { ok: false, message: 'A valid assignment exists, so IMPOSSIBLE is wrong.' }
  }
  if (out.length !== n) return { ok: false, message: `Expected ${n} stack numbers or IMPOSSIBLE, got ${out.length} values.` }
  const stacks: number[][] = [[], []]
  let next = 1
  for (let i = 0; i < n; i++) {
    if (out[i] !== '1' && out[i] !== '2') return { ok: false, message: `"${out[i]}" is not a stack; use 1 or 2.` }
    stacks[Number(out[i]) - 1].push(p[i])
    for (let s = stacks.find((x) => x.at(-1) === next); s; s = stacks.find((x) => x.at(-1) === next)) {
      s.pop()
      next++
    }
  }
  return next === n + 1
    ? { ok: true, message: 'Valid: with these stacks the numbers leave in sorted order.' }
    : { ok: false, message: `With these stacks ${next} cannot leave: a larger number lies on it.` }
}

/**
 * CSES Subarray Sum Constraints: YES with any array (elements within ±10^15) meeting every
 * constraint sum, or NO exactly when the constraints contradict each other. Solvability is
 * decided independently with a weighted union-find on prefix sums P[r] − P[l−1] = s.
 */
function checkSubarrayConstraints(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  const m = t[1]
  if (!Number.isInteger(n) || !Number.isInteger(m) || t.length < 2 + 3 * m) return null
  const cons: [number, number, number][] = []
  for (let i = 0; i < m; i++) cons.push([t[2 + 3 * i], t[3 + 3 * i], t[4 + 3 * i]])
  // parent[v] and diff[v] = P[v] − P[parent[v]]; |values| stay far below 2^53 (n ≤ 5000, |s| ≤ 10^9).
  const parent = Array.from({ length: n + 1 }, (_, i) => i)
  const diff = new Array<number>(n + 1).fill(0)
  const find = (v: number): number => {
    const path: number[] = []
    while (parent[v] !== v) {
      path.push(v)
      v = parent[v]
    }
    for (let i = path.length - 1; i >= 0; i--) {
      const u = path[i]
      const p = parent[u]
      if (p !== v) diff[u] += diff[p]
      parent[u] = v
    }
    return v
  }
  let solvable = true
  for (const [l, r, sum] of cons) {
    const a = find(l - 1)
    const b = find(r)
    if (a === b) {
      if (diff[r] - diff[l - 1] !== sum) solvable = false
    } else {
      parent[b] = a
      diff[b] = diff[l - 1] + sum - diff[r]
    }
  }
  const out = tokens(output)
  if (out[0] === 'NO' && out.length === 1) {
    return solvable
      ? { ok: false, message: 'An array satisfying every constraint exists, so NO is wrong.' }
      : { ok: true, message: 'The constraints contradict each other, so no array exists.' }
  }
  if (out[0] !== 'YES') return { ok: false, message: 'The first line must be YES or NO.' }
  if (!solvable) return { ok: false, message: 'The constraints contradict each other; the answer must be NO.' }
  if (out.length !== n + 1) return { ok: false, message: `Expected ${n} numbers after YES, got ${out.length - 1}.` }
  const limit = 10n ** 15n
  const prefix: bigint[] = [0n]
  for (let i = 1; i <= n; i++) {
    let x: bigint
    try {
      x = BigInt(out[i])
    } catch {
      return { ok: false, message: `"${out[i]}" is not an integer.` }
    }
    if (x > limit || x < -limit) return { ok: false, message: `Element ${i} is outside −10^15 … 10^15.` }
    prefix.push(prefix[i - 1] + x)
  }
  for (const [l, r, sum] of cons) {
    if (prefix[r] - prefix[l - 1] !== BigInt(sum)) return { ok: false, message: `The sum of elements ${l}..${r} is ${prefix[r] - prefix[l - 1]}, not ${sum}.` }
  }
  return { ok: true, message: 'Valid: every constraint sum holds.' }
}

/** CSES Palindrome Reorder: any palindrome using exactly the input's letters, or NO SOLUTION. */
function checkPalindrome(input: string, output: string): Verdict {
  const s = input.trim()
  if (!/^[A-Z]{1,1000000}$/.test(s)) return null
  const counts = new Map<string, number>()
  for (const c of s) counts.set(c, (counts.get(c) ?? 0) + 1)
  const possible = [...counts.values()].filter((n) => n % 2 === 1).length <= 1
  const out = output.trim()
  if (out === 'NO SOLUTION') {
    return possible
      ? { ok: false, message: 'A palindrome can be formed from these letters, so NO SOLUTION is wrong.' }
      : { ok: true, message: 'More than one letter occurs an odd number of times, so no palindrome exists.' }
  }
  if (!possible) return { ok: false, message: 'More than one letter occurs an odd number of times; the answer must be NO SOLUTION.' }
  if (out.length !== s.length) return { ok: false, message: `Expected ${s.length} letters, got ${out.length}.` }
  for (let i = 0, j = out.length - 1; i < j; i++, j--) {
    if (out[i] !== out[j]) return { ok: false, message: `Not a palindrome: position ${i + 1} is ${out[i]} but position ${j + 1} is ${out[j]}.` }
  }
  const used = new Map<string, number>()
  for (const c of out) used.set(c, (used.get(c) ?? 0) + 1)
  for (const [c, n] of counts) if (used.get(c) !== n) return { ok: false, message: `The letter ${c} appears ${used.get(c) ?? 0} times instead of ${n}.` }
  return { ok: true, message: 'Valid: a palindrome using exactly the input letters.' }
}

function checkTwoSets(input: string, output: string): Verdict {
  const n = readN(input)
  if (n === null) return null
  const total = (n * (n + 1)) / 2
  const possible = total % 2 === 0
  const t = tokens(output)
  if (t.length === 1 && t[0] === 'NO') {
    return possible
      ? { ok: false, message: `1 + … + ${n} = ${total} is even, so a split exists; NO is wrong.` }
      : { ok: true, message: `1 + … + ${n} = ${total} is odd, so no split exists.` }
  }
  if (t[0] !== 'YES') return { ok: false, message: 'The first line must be YES or NO.' }
  if (!possible) return { ok: false, message: `1 + … + ${n} = ${total} is odd, so the answer must be NO.` }
  const seen = new Uint8Array(n + 1)
  let pos = 1
  const sums: number[] = []
  for (let set = 0; set < 2; set++) {
    const k = Number(t[pos++])
    if (!Number.isInteger(k) || k < 0 || pos + k > t.length) return { ok: false, message: `Set ${set + 1} has a bad size line.` }
    let sum = 0
    for (let i = 0; i < k; i++) {
      const v = Number(t[pos++])
      if (!Number.isInteger(v) || v < 1 || v > n || seen[v]) return { ok: false, message: `"${t[pos - 1]}" is not a new number from 1 to ${n}.` }
      seen[v] = 1
      sum += v
    }
    sums.push(sum)
  }
  if (pos !== t.length) return { ok: false, message: 'There is extra output after the second set.' }
  for (let v = 1; v <= n; v++) if (!seen[v]) return { ok: false, message: `${v} is in neither set.` }
  if (sums[0] !== sums[1]) return { ok: false, message: `The sums differ: ${sums[0]} and ${sums[1]}.` }
  return { ok: true, message: `Valid: both sets sum to ${sums[0]} and together hold 1 to ${n} once each.` }
}

// ---------------------------------------------------------------- LeetCode-style values

type Value = string | boolean | null | { num: number } | Value[]

/** Parses one printed value: numbers, "strings", 'c', true/false/null, [lists]. Null on failure. */
export function parseValue(text: string): Value | undefined {
  let i = 0
  const space = () => {
    while (i < text.length && /\s/.test(text[i])) i++
  }
  const value = (): Value => {
    space()
    const c = text[i]
    if (c === '[') {
      i++
      const items: Value[] = []
      space()
      if (text[i] === ']') {
        i++
        return items
      }
      for (;;) {
        items.push(value())
        space()
        if (text[i] === ',') i++
        else if (text[i] === ']') {
          i++
          return items
        } else throw new Error('bad list')
      }
    }
    if (c === '"' || c === "'") {
      i++
      let out = ''
      while (i < text.length && text[i] !== c) {
        if (text[i] === '\\' && i + 1 < text.length) {
          const e = text[i + 1]
          out += e === 'n' ? '\n' : e === 't' ? '\t' : e
          i += 2
        } else out += text[i++]
      }
      if (text[i] !== c) throw new Error('unclosed string')
      i++
      return out
    }
    const m = text.slice(i).match(/^[^\s,\]]+/)
    if (!m) throw new Error('bad value')
    i += m[0].length
    if (m[0] === 'true') return true
    if (m[0] === 'false') return false
    if (m[0] === 'null') return null
    const num = Number(m[0])
    if (Number.isNaN(num)) throw new Error('bad number')
    return { num }
  }
  try {
    const v = value()
    space()
    return i === text.length ? v : undefined
  } catch {
    return undefined
  }
}

const key = (v: Value): string => JSON.stringify(v)

function normalise(v: Value, mode: CheckKind, depth = 0): Value {
  if (!Array.isArray(v)) return v
  const nested = mode === 'unordered-nested'
  const items = v.map((x) => (nested ? normalise(x, mode, depth + 1) : x))
  if (mode === 'two-lists' && depth === 0) return v.map((x) => normalise(x, mode, 1))
  return (mode === 'unordered' && depth === 0) || (mode === 'two-lists' && depth === 1) || nested ? [...items].sort((a, b) => key(a).localeCompare(key(b))) : items
}

/** One output line as [name or "", value]; the value is undefined if it does not parse. */
function line(text: string): [string, Value | undefined] {
  const m = text.trim().match(/^([A-Za-z_]\w*)\s*=\s*(.*)$/)
  return m ? [m[1], parseValue(m[2])] : ['', parseValue(text.trim())]
}

/** LeetCode-style comparison of printed values, line by line. */
export function sameValues(output: string, expected: string, mode: CheckKind): boolean {
  let out = output.split('\n').filter((l) => l.trim())
  let exp = expected.split('\n').filter((l) => l.trim())
  if (mode === 'first-line') {
    out = out.slice(0, 1)
    exp = exp.slice(0, 1)
  } else if (out.length > exp.length) {
    // The harness prints the answer last; lines before it are the reader's own prints.
    out = out.slice(out.length - exp.length)
  }
  if (out.length !== exp.length) return false
  return out.every((o, i) => {
    const [na, a] = line(o)
    const [nb, b] = line(exp[i])
    if (a === undefined || b === undefined) return o.trim() === exp[i].trim()
    return na === nb && key(normalise(a, mode)) === key(normalise(b, mode))
  })
}

/** CSES Gray Code: all 2^n bit strings of length n, each differing from the one before in one bit. */
function checkGrayCode(input: string, output: string): Verdict {
  const t = tokens(input)
  const n = Number(t[0])
  if (t.length !== 1 || !Number.isInteger(n) || n < 1 || n > 16) return null
  const lines = tokens(output)
  if (lines.length !== 1 << n) return { ok: false, message: `Expected ${1 << n} strings, got ${lines.length}.` }
  const seen = new Uint8Array(1 << n)
  for (let i = 0; i < lines.length; i++) {
    if (lines[i].length !== n || /[^01]/.test(lines[i])) return { ok: false, message: `"${lines[i]}" is not a bit string of length ${n}.` }
    const v = parseInt(lines[i], 2)
    if (seen[v]) return { ok: false, message: `${lines[i]} appears twice.` }
    seen[v] = 1
    if (i > 0) {
      const diff = v ^ parseInt(lines[i - 1], 2)
      if ((diff & (diff - 1)) !== 0) return { ok: false, message: `${lines[i - 1]} and ${lines[i]} are neighbours but differ in more than one bit.` }
    }
  }
  return { ok: true, message: `A valid Gray code: ${lines.length} different strings, one bit changed at each step.` }
}

/**
 * CSES Permutation Subsequence: the length of the longest common subsequence of two permutations,
 * then any such subsequence. The best length is found as a longest increasing run of positions.
 */
function checkCommonSubsequence(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || m < 1 || t.length !== 2 + n + m) return null
  const placesOf = (from: number, size: number): number[] | null => {
    const place = new Array<number>(size + 1).fill(-1)
    for (let i = 0; i < size; i++) {
      const v = t[from + i]
      if (!Number.isInteger(v) || v < 1 || v > size || place[v] !== -1) return null
      place[v] = i
    }
    return place
  }
  const inA = placesOf(2, n)
  const inB = placesOf(2 + n, m)
  if (!inA || !inB) return null
  // ends[k]: the smallest position in b where a common subsequence of length k + 1 can end.
  const ends: number[] = []
  for (let i = 0; i < n; i++) {
    const p = inB[t[2 + i]] ?? -1
    if (p === -1) continue
    let lo = 0
    let hi = ends.length
    while (lo < hi) {
      const mid = (lo + hi) >> 1
      if (ends[mid] < p) lo = mid + 1
      else hi = mid
    }
    ends[lo] = p
  }
  const out = tokens(output).map(Number)
  if (out[0] !== ends.length) return { ok: false, message: `The longest common subsequence has length ${ends.length}, not ${tokens(output)[0] ?? 'nothing'}.` }
  if (out.length !== ends.length + 1) return { ok: false, message: `Expected ${ends.length} numbers after the length, got ${out.length - 1}.` }
  for (let i = 1; i < out.length; i++) {
    const v = out[i]
    if (!Number.isInteger(v) || v < 1 || v > n || v > m) return { ok: false, message: `${tokens(output)[i]} is not in both arrays.` }
    if (i > 1 && inA[v] <= inA[out[i - 1]]) return { ok: false, message: `${v} does not come after ${out[i - 1]} in the first array.` }
    if (i > 1 && inB[v] <= inB[out[i - 1]]) return { ok: false, message: `${v} does not come after ${out[i - 1]} in the second array.` }
  }
  return { ok: true, message: `Valid: a common subsequence of the greatest length, ${ends.length}.` }
}

/** The value of `name = …` in a LeetCode-style input; undefined when there is no such line. */
export function namedValue(input: string, name: string): Value | undefined {
  const line = input.split('\n').find((l) => new RegExp(`^\\s*${name}\\s*=`).test(l))
  return line === undefined ? undefined : parseValue(line.slice(line.indexOf('=') + 1).trim())
}

/** The program's answer: the last line that is not blank (anything before it is the reader's own printing). */
export const lastLine = (output: string) => output.split('\n').filter((l) => l.trim()).at(-1)?.trim() ?? ''

/** The values of a list of whole numbers and nulls, or null when it is anything else. */
function levelOrder(v: Value | undefined): (number | null)[] | null {
  if (!Array.isArray(v)) return null
  const out: (number | null)[] = []
  for (const x of v) {
    if (x === null) out.push(null)
    else if (typeof x === 'object' && !Array.isArray(x) && Number.isInteger(x.num)) out.push(x.num)
    else return null
  }
  return out
}

/** The first value that breaks the search-tree order of a level-order list, "shape" for a malformed list, or null. */
function bstProblem(order: (number | null)[]): number | 'shape' | null {
  if (order.length === 0) return null
  if (order[0] === null) return order.length === 1 ? null : 'shape'
  const open: { low: number; high: number; value: number }[] = [{ low: -Infinity, high: Infinity, value: order[0] }]
  let parent = 0
  for (let i = 1; i < order.length; parent++) {
    if (parent >= open.length) return order.slice(i).every((x) => x === null) ? null : 'shape'
    const { low, high, value } = open[parent]
    for (const [lo, hi] of [[low, value], [value, high]]) {
      if (i >= order.length) break
      const child = order[i++]
      if (child === null) continue
      if (child <= lo || child >= hi) return child
      open.push({ low: lo, high: hi, value: child })
    }
  }
  return null
}

/** Insert into / delete from a BST: any valid search tree with exactly the right values. */
function checkBstSameValues(input: string, output: string): Verdict {
  const root = levelOrder(namedValue(input, 'root'))
  const val = namedValue(input, 'val')
  const key = namedValue(input, 'key')
  const change = val ?? key
  if (!root || bstProblem(root) !== null || change === null || typeof change !== 'object' || Array.isArray(change)) return null
  const want = new Set(root.filter((x): x is number => x !== null))
  if (val !== undefined) want.add(change.num)
  else want.delete(change.num)
  const got = levelOrder(parseValue(lastLine(output)))
  if (!got) return { ok: false, message: 'The answer is not a tree in level order, such as [4, 2, 7, null, 3].' }
  const wrong = bstProblem(got)
  if (wrong === 'shape') return { ok: false, message: 'The level order has values that belong to no parent.' }
  if (wrong !== null) return { ok: false, message: `${wrong} is on the wrong side of a node above it, so this is not a search tree.` }
  const have = got.filter((x): x is number => x !== null)
  for (const x of want) if (!have.includes(x)) return { ok: false, message: `The value ${x} is missing from the tree.` }
  for (const x of have) if (!want.has(x)) return { ok: false, message: `The value ${x} should not be in the tree.` }
  return { ok: true, message: `Valid: a search tree with the right ${want.size === 1 ? 'value' : `${want.size} values`}.` }
}

/** Prüfer Code: the n - 1 edges of the one tree with this code, in any order and direction. */
function checkPruferEdges(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  if (!Number.isInteger(n) || n < 3 || n > 1_000_000 || t.length !== n - 1) return null
  const code = t.slice(1)
  if (code.some((v) => !Number.isInteger(v) || v < 1 || v > n)) return null
  const id = (a: number, b: number) => Math.min(a, b) * (n + 1) + Math.max(a, b)
  const degree = new Int32Array(n + 1).fill(1)
  for (const v of code) degree[v]++
  const edges = new Set<number>()
  let next = 1
  while (degree[next] !== 1) next++
  let leaf = next
  for (const v of code) {
    edges.add(id(leaf, v))
    if (--degree[v] === 1 && v < next) leaf = v
    else {
      next++
      while (degree[next] !== 1) next++
      leaf = next
    }
  }
  edges.add(id(leaf, n))
  const out = tokens(output).map(Number)
  if (out.length !== 2 * (n - 1)) return { ok: false, message: `Expected ${n - 1} edges with two nodes each, got ${out.length} numbers.` }
  for (let i = 0; i < out.length; i += 2) {
    const [a, b] = [out[i], out[i + 1]]
    if (!Number.isInteger(a) || !Number.isInteger(b) || a < 1 || b < 1 || a > n || b > n) return { ok: false, message: `Edge ${i / 2 + 1} uses a node that is not between 1 and ${n}.` }
    if (!edges.delete(id(a, b))) return { ok: false, message: `The edge ${a} ${b} is not in the tree, or it was printed twice.` }
  }
  return { ok: true, message: `Valid: all ${n - 1} edges of the tree (any order).` }
}

/** Reorganize String: the same letters with no two equal neighbours, or "" when that is impossible. */
function checkReorganizedString(input: string, output: string): Verdict {
  const s = namedValue(input, 's')
  if (typeof s !== 'string' || !/^[a-z]+$/.test(s)) return null
  const got = parseValue(lastLine(output))
  if (typeof got !== 'string') return { ok: false, message: 'The answer is not a string in quotes.' }
  const count: Record<string, number> = {}
  for (const c of s) count[c] = (count[c] ?? 0) + 1
  const possible = Math.max(...Object.values(count)) <= Math.ceil(s.length / 2)
  if (got === '') return possible ? { ok: false, message: 'A rearrangement exists, so the empty string is wrong.' } : { ok: true, message: 'No rearrangement exists, so the empty string is right.' }
  if (!possible) return { ok: false, message: 'No rearrangement exists here; expected the empty string.' }
  if ([...got].sort().join('') !== [...s].sort().join('')) return { ok: false, message: 'The answer does not use exactly the letters of s.' }
  for (let i = 1; i < got.length; i++) if (got[i] === got[i - 1]) return { ok: false, message: `Two "${got[i]}" stand next to each other at index ${i - 1}.` }
  return { ok: true, message: 'Valid: the same letters, and no two equal ones are neighbours.' }
}

/** Longest Happy String: at most a, b and c letters, no three equal in a row, and the greatest length. */
function checkHappyString(input: string, output: string): Verdict {
  const limits: Record<string, number> = {}
  for (const name of ['a', 'b', 'c']) {
    const v = namedValue(input, name)
    if (v === undefined || v === null || typeof v !== 'object' || Array.isArray(v) || !Number.isInteger(v.num) || v.num < 0) return null
    limits[name] = v.num
  }
  const total = limits.a + limits.b + limits.c
  const most = Math.max(limits.a, limits.b, limits.c)
  // Every other letter opens one more gap, and a gap holds at most two of the most common letter.
  const best = Math.min(total, total - most + 2 * (total - most + 1))
  const got = parseValue(lastLine(output))
  if (typeof got !== 'string') return { ok: false, message: 'The answer is not a string in quotes.' }
  const used: Record<string, number> = { a: 0, b: 0, c: 0 }
  for (let i = 0; i < got.length; i++) {
    const c = got[i]
    if (!(c in used)) return { ok: false, message: `"${c}" is not one of the letters a, b, c.` }
    if (++used[c] > limits[c]) return { ok: false, message: `The answer uses more than ${limits[c]} of the letter ${c}.` }
    if (i >= 2 && got[i - 1] === c && got[i - 2] === c) return { ok: false, message: `"${c.repeat(3)}" appears at index ${i - 2}.` }
  }
  if (got.length < best) return { ok: false, message: `A happy string of length ${best} exists; this one has length ${got.length}.` }
  return { ok: true, message: `Valid: a happy string of the greatest length, ${best}.` }
}

/** Room Allocation: the fewest rooms, and nobody in a room that is taken, on any day of the stay. */
function checkRooms(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  if (!Number.isInteger(n) || n < 1 || n > 200_000 || t.length !== 1 + 2 * n) return null
  for (let i = 0; i < n; i++) {
    const [a, b] = [t[1 + 2 * i], t[2 + 2 * i]]
    if (!Number.isInteger(a) || !Number.isInteger(b) || a < 1 || b < a) return null
  }
  const arrive = Array.from({ length: n }, (_, i) => i).sort((x, y) => t[1 + 2 * x] - t[1 + 2 * y])
  const leave = Array.from({ length: n }, (_, i) => t[2 + 2 * i]).sort((x, y) => x - y)
  let best = 0
  for (let i = 0, gone = 0; i < n; i++) {
    // Someone who leaves on the arrival day still holds the room.
    while (leave[gone] < t[1 + 2 * arrive[i]]) gone++
    best = Math.max(best, i + 1 - gone)
  }
  const out = tokens(output).map(Number)
  if (out[0] !== best) return { ok: false, message: `The smallest number of rooms is ${best}, not ${tokens(output)[0] ?? 'nothing'}.` }
  if (out.length !== n + 1) return { ok: false, message: `Expected ${n} room numbers after the first line, got ${out.length - 1}.` }
  const last = new Map<number, number>()
  for (const i of arrive) {
    const room = out[1 + i]
    if (!Number.isInteger(room) || room < 1 || room > best) return { ok: false, message: `Customer ${i + 1} gets room "${tokens(output)[1 + i]}", which is not between 1 and ${best}.` }
    const before = last.get(room)
    if (before !== undefined && t[2 + 2 * before] >= t[1 + 2 * i]) return { ok: false, message: `Customers ${before + 1} and ${i + 1} are in room ${room} on the same day.` }
    last.set(room, i)
  }
  return { ok: true, message: `Valid: ${best} ${best === 1 ? 'room' : 'rooms'}, the smallest number, and no shared room.` }
}

/** Shortest Subsequence: a shortest DNA string that is not a subsequence of the input. */
function checkShortestAbsent(input: string, output: string): Verdict {
  const s = tokens(input)
  if (s.length !== 1 || !/^[ACGT]+$/.test(s[0])) return null
  // Each time all four letters have been seen, one more letter of every string fits.
  let best = 1
  let seen = new Set<string>()
  for (const c of s[0]) {
    seen.add(c)
    if (seen.size === 4) {
      best++
      seen = new Set()
    }
  }
  const got = tokens(output)
  if (got.length !== 1 || !/^[ACGT]+$/.test(got[0])) return { ok: false, message: 'The answer must be one string of the letters A, C, G and T.' }
  let i = 0
  for (const c of s[0]) if (c === got[0][i]) i++
  if (i === got[0].length) return { ok: false, message: 'The answer is a subsequence of the input.' }
  if (got[0].length !== best) return { ok: false, message: `The answer is no subsequence, but a shorter string of length ${best} exists.` }
  return { ok: true, message: `Valid: not a subsequence, and no shorter string than ${best} is possible.` }
}

/**
 * Checks a run's output. Answers with one right output are compared with `expected`
 * (known only for the statement's samples); CSES problems with many correct answers are
 * checked by rule, on any input.
 */
export function check(runnable: Pick<Runnable, 'check' | 'format'>, input: string, output: string, expected: string | undefined): Verdict {
  const kind = runnable.check
  if (kind === 'permutations') return checkPermutations(input, output)
  if (kind === 'two-sets') return checkTwoSets(input, output)
  if (kind === 'palindrome') return checkPalindrome(input, output)
  if (kind === 'swap-rounds') return checkSwapRounds(input, output)
  if (kind === 'subarray-constraints') return checkSubarrayConstraints(input, output)
  if (kind === 'two-stacks') return checkTwoStacks(input, output)
  if (kind === 'gray-code') return checkGrayCode(input, output)
  if (kind === 'common-subsequence') return checkCommonSubsequence(input, output)
  if (kind === 'bst-same-values') return checkBstSameValues(input, output)
  if (kind === 'prufer-edges') return checkPruferEdges(input, output)
  if (kind === 'rooms') return checkRooms(input, output)
  if (kind === 'shortest-absent') return checkShortestAbsent(input, output)
  if (isGraphCheck(kind)) return GRAPH_CHECKS[kind](input, output)
  if (isOrderCheck(kind)) return ORDER_CHECKS[kind](input, output)
  if (isConnectivityCheck(kind)) return CONNECTIVITY_CHECKS[kind](input, output)
  if (isEulerCheck(kind)) return EULER_CHECKS[kind](input, output)
  if (isFlowCheck(kind)) return FLOW_CHECKS[kind](input, output)
  if (isConstructionCheck(kind)) return CONSTRUCTION_CHECKS[kind](input, output)
  if (kind === 'reorganized-string') return checkReorganizedString(input, output)
  if (kind === 'happy-string') return checkHappyString(input, output)
  if (kind === 'sum-of-2' || kind === 'sum-of-3' || kind === 'sum-of-4') return checkKSum(input, output, Number(kind.slice(-1)))
  if (expected === undefined) return null
  const same = runnable.format === 'stdin' ? sameTokens(output, expected) : sameValues(output, expected, kind)
  const extra =
    runnable.format !== 'stdin' && kind !== 'first-line' && output.split('\n').filter((l) => l.trim()).length > expected.split('\n').filter((l) => l.trim()).length
  const note = (kind === 'unordered' || kind === 'unordered-nested' ? ' (in any order)' : kind === 'two-lists' ? ' (each list in any order)' : '') + (extra ? '; the lines printed before the answer are ignored' : '')
  return same
    ? { ok: true, message: `Matches the expected output${note}.` }
    : { ok: false, message: `Differs from the expected output${note}.` }
}
