import { lastLine, namedValue, parseValue, type Verdict } from './checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })
const isImpossible = (output: string) => tokens(output).join(' ') === 'IMPOSSIBLE'

type Arrows = { n: number; edges: [number, number][] }

/** A directed CSES graph, "n m" and then m lines "a b", or null when the input is not one. */
function readArrows(input: string): Arrows | null {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || n > 200_000 || m < 0 || m > 500_000 || t.length !== 2 + 2 * m) return null
  const edges: [number, number][] = []
  for (let i = 2; i < t.length; i += 2) {
    const [a, b] = [t[i], t[i + 1]]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= n)) return null
    edges.push([a, b])
  }
  return { n, edges }
}

function outgoing({ n, edges }: Arrows): number[][] {
  const next: number[][] = Array.from({ length: n + 1 }, () => [])
  for (const [a, b] of edges) next[a].push(b)
  return next
}

/** The nodes 1..n so that every edge points forward, or null when there is a cycle. */
function anOrder(g: Arrows): number[] | null {
  const next = outgoing(g)
  const open = new Int32Array(g.n + 1)
  for (const [, b] of g.edges) open[b]++
  const order: number[] = []
  for (let v = 1; v <= g.n; v++) if (!open[v]) order.push(v)
  for (const v of order) for (const w of next[v]) if (--open[w] === 0) order.push(w)
  return order.length === g.n ? order : null
}

/** Position of each value 1..n in `order`; a string says why it is not a list of all of them. */
function positions(order: (number | string)[], n: number, what: string): Int32Array | string {
  if (order.length !== n) return `Expected ${n} ${what}s, got ${order.length}.`
  const at = new Int32Array(n + 1).fill(-1)
  for (let i = 0; i < n; i++) {
    const v = Number(order[i])
    if (!Number.isInteger(v) || v < 1 || v > n) return `"${order[i]}" is not a ${what} from 1 to ${n}.`
    if (at[v] >= 0) return `The ${what} ${v} appears twice.`
    at[v] = i
  }
  return at
}

/** Course Schedule: every course once, and every requirement points forward. */
function checkTopologicalOrder(input: string, output: string): Verdict {
  const g = readArrows(input)
  if (!g) return null
  if (isImpossible(output)) return anOrder(g) ? bad('A valid order exists, so IMPOSSIBLE is wrong.') : good('The requirements form a cycle, so no order exists.')
  const at = positions(tokens(output), g.n, 'course')
  if (typeof at === 'string') return bad(at)
  const broken = g.edges.find(([a, b]) => at[a] >= at[b])
  if (broken) return bad(`Course ${broken[0]} must come before course ${broken[1]}.`)
  return good('Valid: every course appears once, after all courses it needs.')
}

/** Reads "k" and k cities that one-way flights connect; a string says what is wrong. */
function readFlights(g: Arrows, output: string): number[] | string {
  const t = tokens(output)
  const k = Number(t[0])
  if (!t.length || !Number.isInteger(k) || k < 1) return 'The first line must be the number of cities, or IMPOSSIBLE.'
  if (t.length !== k + 1) return `Expected ${k} cities after the first line, got ${t.length - 1}.`
  const route = t.slice(1).map(Number)
  const wrong = route.findIndex((v) => !Number.isInteger(v) || v < 1 || v > g.n)
  if (wrong >= 0) return `"${t[wrong + 1]}" is not a number from 1 to ${g.n}.`
  const flights = new Set(g.edges.map(([a, b]) => a * (g.n + 1) + b))
  for (let i = 1; i < k; i++) {
    if (!flights.has(route[i - 1] * (g.n + 1) + route[i])) return `There is no flight from ${route[i - 1]} to ${route[i]}.`
  }
  return route
}

/** Round Trip II: a cycle that follows the directions of the flights. */
function checkDirectedCycle(input: string, output: string): Verdict {
  const g = readArrows(input)
  if (!g) return null
  if (isImpossible(output)) return anOrder(g) ? good('No round trip exists.') : bad('A round trip exists, so IMPOSSIBLE is wrong.')
  const route = readFlights(g, output)
  if (typeof route === 'string') return bad(route)
  if (route.length < 3) return bad('A round trip goes through at least one other city, so it has at least three numbers.')
  if (route[0] !== route.at(-1)) return bad(`The trip starts in ${route[0]} and ends in ${route.at(-1)}.`)
  const seen = new Set<number>()
  for (const v of route.slice(1)) {
    if (seen.has(v)) return bad(`City ${v} is visited twice.`)
    seen.add(v)
  }
  return good(`Valid: a round trip through ${route.length - 1} different cities.`)
}

/** Longest Flight Route: from 1 to n through as many cities as possible. */
function checkLongestRoute(input: string, output: string): Verdict {
  const g = readArrows(input)
  const order = g && anOrder(g)
  if (!g || !order) return null
  const next = outgoing(g)
  const count = new Int32Array(g.n + 1)
  count[1] = 1
  for (const v of order) if (count[v]) for (const w of next[v]) count[w] = Math.max(count[w], count[v] + 1)
  const best = count[g.n]
  if (isImpossible(output)) return best ? bad(`A route with ${best} cities exists.`) : good(`No route from 1 to ${g.n} exists.`)
  if (!best) return bad(`No route from 1 to ${g.n} exists; expected IMPOSSIBLE.`)
  const route = readFlights(g, output)
  if (typeof route === 'string') return bad(route)
  if (route[0] !== 1 || route.at(-1) !== g.n) return bad(`The route must begin with 1 and end with ${g.n}.`)
  if (route.length !== best) return bad(`The route is real, but one with ${best} cities exists; this one has ${route.length}.`)
  return good(`Valid: a longest route, with ${best} cities.`)
}

/** Acyclic Graph Edges: the given edges, each with a direction, and no cycle. Lines may come in any order. */
function checkAcyclicEdges(input: string, output: string): Verdict {
  const g = readArrows(input)
  if (!g) return null
  const t = tokens(output).map(Number)
  if (t.length !== 2 * g.edges.length) return bad(`Expected ${g.edges.length} edges with two nodes each, got ${t.length} numbers.`)
  const key = (a: number, b: number) => Math.min(a, b) * (g.n + 1) + Math.max(a, b)
  const left = new Map<number, number>()
  for (const [a, b] of g.edges) left.set(key(a, b), (left.get(key(a, b)) ?? 0) + 1)
  const edges: [number, number][] = []
  for (let i = 0; i < t.length; i += 2) {
    const [a, b] = [t[i], t[i + 1]]
    const known = [a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= g.n)
    const count = known ? (left.get(key(a, b)) ?? 0) : 0
    if (!count) return bad(`Line ${i / 2 + 1}: "${a} ${b}" is not an edge of the graph, or was printed too often.`)
    left.set(key(a, b), count - 1)
    edges.push([a, b])
  }
  return anOrder({ n: g.n, edges }) ? good('Valid: every edge has a direction, and there is no cycle.') : bad('The directed edges contain a cycle.')
}

/** A list of number pairs such as [[1,0],[2,1]], or null. */
function pairs(input: string, name: string): [number, number][] | null {
  const v = numbers(namedValue(input, name))
  return v && v.every((p) => p.length === 2) ? (v as [number, number][]) : null
}

/** A list of lists of whole numbers, or null. */
function numbers(v: ReturnType<typeof parseValue>): number[][] | null {
  if (!Array.isArray(v)) return null
  const rows: number[][] = []
  for (const row of v) {
    if (!Array.isArray(row)) return null
    const list: number[] = []
    for (const x of row) {
      if (x === null || typeof x !== 'object' || Array.isArray(x) || !Number.isInteger(x.num)) return null
      list.push(x.num)
    }
    rows.push(list)
  }
  return rows
}

function wholeNumber(input: string, name: string): number | null {
  const v = namedValue(input, name)
  return v !== undefined && v !== null && typeof v === 'object' && !Array.isArray(v) && Number.isInteger(v.num) ? v.num : null
}

/** Course Schedule II: [a, b] means b before a; an empty list when no order exists. */
function checkCourseOrder(input: string, output: string): Verdict {
  const n = wholeNumber(input, 'numCourses')
  const needs = pairs(input, 'prerequisites')
  if (n === null || n < 1 || n > 100_000 || !needs || needs.some((p) => p.some((v) => v < 0 || v >= n))) return null
  const g: Arrows = { n, edges: needs.map(([a, b]) => [b + 1, a + 1]) }
  const possible = anOrder(g) !== null
  const wrapped = numbers(parseValue(`[${lastLine(output)}]`))
  if (!wrapped || wrapped.length !== 1) return bad('The answer is not a list of numbers.')
  const got = wrapped[0]
  if (!got.length) return possible ? bad('A valid order exists, so the empty list is wrong.') : good('The prerequisites form a cycle, so the empty list is right.')
  if (!possible) return bad('The prerequisites form a cycle; expected the empty list.')
  if (got.length !== n) return bad(`Expected ${n} courses, got ${got.length}.`)
  const at = new Map(got.map((v, i) => [v, i]))
  for (let v = 0; v < n; v++) if (!at.has(v)) return bad(`Course ${v} is missing.`)
  const broken = needs.find(([a, b]) => at.get(b)! >= at.get(a)!)
  if (broken) return bad(`Course ${broken[1]} must come before course ${broken[0]}.`)
  return good('Valid: every course appears once, after its prerequisites.')
}

/** Build a Matrix With Conditions: 1..k once each, rows and columns in the asked order; empty when impossible. */
function checkConditionMatrix(input: string, output: string): Verdict {
  const k = wholeNumber(input, 'k')
  const above = pairs(input, 'rowConditions')
  const leftOf = pairs(input, 'colConditions')
  if (k === null || k < 1 || k > 1000 || !above || !leftOf || [...above, ...leftOf].some((p) => p.some((v) => v < 1 || v > k))) return null
  const possible = anOrder({ n: k, edges: above }) !== null && anOrder({ n: k, edges: leftOf }) !== null
  const got = numbers(parseValue(lastLine(output)))
  if (!got) return bad('The answer is not a matrix.')
  if (!got.length) return possible ? bad('A matrix exists, so the empty one is wrong.') : good('The conditions form a cycle, so the empty matrix is right.')
  if (!possible) return bad('The conditions form a cycle; expected the empty matrix.')
  if (got.length !== k || got.some((r) => r.length !== k)) return bad(`The matrix must have ${k} rows and ${k} columns.`)
  const row = new Int32Array(k + 1).fill(-1)
  const col = new Int32Array(k + 1).fill(-1)
  for (let r = 0; r < k; r++) {
    for (let c = 0; c < k; c++) {
      const v = got[r][c]
      if (v === 0) continue
      if (v < 0 || v > k) return bad(`${v} is not a number from 0 to ${k}.`)
      if (row[v] >= 0) return bad(`The number ${v} appears twice.`)
      row[v] = r
      col[v] = c
    }
  }
  for (let v = 1; v <= k; v++) if (row[v] < 0) return bad(`The number ${v} is missing.`)
  const high = above.find(([a, b]) => row[a] >= row[b])
  if (high) return bad(`${high[0]} must be in a row above ${high[1]}.`)
  const side = leftOf.find(([a, b]) => col[a] >= col[b])
  if (side) return bad(`${side[0]} must be in a column to the left of ${side[1]}.`)
  return good(`Valid: 1 to ${k} once each, and every condition holds.`)
}

/** Alien Dictionary: all letters once, in an order that explains the order of the words; "" when none does. */
function checkAlienOrder(input: string, output: string): Verdict {
  const words = namedValue(input, 'words')
  if (!Array.isArray(words) || !words.length || !words.every((w): w is string => typeof w === 'string' && /^[a-z]+$/.test(w))) return null
  const letters = [...new Set(words.join(''))].sort()
  const id = new Map(letters.map((c, i) => [c, i + 1]))
  const rules: [string, string][] = []
  let possible = true
  for (let i = 1; i < words.length; i++) {
    const [a, b] = [words[i - 1], words[i]]
    let j = 0
    while (j < a.length && j < b.length && a[j] === b[j]) j++
    if (j < a.length && j < b.length) rules.push([a[j], b[j]])
    else if (a.length > b.length) possible = false
  }
  possible &&= anOrder({ n: letters.length, edges: rules.map(([a, b]) => [id.get(a)!, id.get(b)!]) }) !== null
  const got = parseValue(lastLine(output))
  if (typeof got !== 'string') return bad('The answer is not a string in quotes.')
  if (!got) return possible ? bad('An order exists, so the empty string is wrong.') : good('No order fits these words, so the empty string is right.')
  if (!possible) return bad('No order fits these words; expected the empty string.')
  if ([...got].sort().join('') !== letters.join('')) return bad(`The answer must contain each of these letters once: ${letters.join(' ')}.`)
  const broken = rules.find(([a, b]) => got.indexOf(a) >= got.indexOf(b))
  if (broken) return bad(`"${broken[0]}" must come before "${broken[1]}".`)
  return good('Valid: all letters once, and the words are in this order.')
}

/** True if some cycle has a negative sum. Whole rounds with a copy keep every value within n · 10^9, so sums stay exact. */
function hasNegativeCycle(n: number, edges: [number, number, number][]): boolean {
  let dist = new Float64Array(n + 1)
  for (let round = 0; round < n; round++) {
    const after = dist.slice()
    let changed = false
    for (const [a, b, c] of edges) {
      if (dist[a] + c < after[b]) {
        after[b] = dist[a] + c
        changed = true
      }
    }
    if (!changed) return false
    dist = after
  }
  return true
}

/** Cycle Finding: YES and the nodes of a closed way with a negative sum, or NO. */
function checkNegativeCycle(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || n > 5000 || m < 0 || m > 20_000 || t.length !== 2 + 3 * m) return null
  const edges: [number, number, number][] = []
  const cheapest = new Map<number, number>()
  for (let i = 2; i < t.length; i += 3) {
    const [a, b, c] = [t[i], t[i + 1], t[i + 2]]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= n) || !Number.isInteger(c)) return null
    edges.push([a, b, c])
    const key = a * (n + 1) + b
    cheapest.set(key, Math.min(c, cheapest.get(key) ?? c))
  }
  const out = tokens(output)
  if (out[0] === 'NO' && out.length === 1) return hasNegativeCycle(n, edges) ? bad('A negative cycle exists, so NO is wrong.') : good('No negative cycle exists.')
  if (out[0] !== 'YES') return bad('The first line must be YES or NO.')
  const way = out.slice(1).map(Number)
  const wrong = way.findIndex((v) => !Number.isInteger(v) || v < 1 || v > n)
  if (wrong >= 0) return bad(`"${out[wrong + 1]}" is not a node from 1 to ${n}.`)
  if (way.length < 2) return bad('After YES, print the nodes of the cycle, with the first node again at the end.')
  if (way[0] !== way.at(-1)) return bad(`The cycle starts in ${way[0]} and ends in ${way.at(-1)}.`)
  let sum = 0
  for (let i = 1; i < way.length; i++) {
    const c = cheapest.get(way[i - 1] * (n + 1) + way[i])
    if (c === undefined) return bad(`There is no edge from ${way[i - 1]} to ${way[i]}.`)
    sum += c
  }
  if (sum >= 0) return bad(`The cycle is real, but its length is ${sum}, which is not negative.`)
  return good(`Valid: a cycle with the negative length ${sum}.`)
}

/** Whether two different subsets of the values (at most 12 of them) have the same sum. */
function hasEqualSums(values: number[]): boolean {
  const seen = new Set<number>()
  for (let mask = 1; mask < 1 << values.length; mask++) {
    let sum = 0
    for (let i = 0; i < values.length; i++) if (mask & (1 << i)) sum += values[i]
    if (seen.has(sum)) return true
    seen.add(sum)
  }
  return false
}

/** CSES Same Sum Subsets: two disjoint non-empty subsets with equal sums, each as its size and its elements. */
function checkSameSumSubsets(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const [n, ...values] = t
  if (!Number.isInteger(n) || n < 1 || n > 40 || values.length !== n || !values.every((v) => Number.isSafeInteger(v) && v > 0)) return null
  const total = values.reduce((a, b) => a + b, 0)
  if (!Number.isSafeInteger(total)) return null
  if (isImpossible(output)) {
    // There are 2^n - 1 non-empty subsets and at most `total` different sums, so a small total forces two equal ones.
    if (total <= 2 ** n - 2) return bad('A solution always exists when the sum of all elements is at most 2^n - 2.')
    if (n > 12) return null
    return hasEqualSums(values) ? bad('Two such subsets exist, so IMPOSSIBLE is wrong.') : good('No two such subsets exist.')
  }
  const out = tokens(output).map(Number)
  if (!out.every((v) => Number.isSafeInteger(v))) return bad('Print only whole numbers, or IMPOSSIBLE.')
  const left = new Map<number, number>()
  for (const v of values) left.set(v, (left.get(v) ?? 0) + 1)
  const sums: number[] = []
  let at = 0
  for (const name of ['first', 'second']) {
    const size = out[at++]
    if (size === undefined || size < 1) return bad(`The ${name} subset needs a size of at least 1.`)
    const part = out.slice(at, at + size)
    if (part.length !== size) return bad(`The ${name} subset should have ${size} elements, but only ${part.length} follow.`)
    at += size
    for (const v of part) {
      const count = left.get(v) ?? 0
      if (!count) return bad(`${v} is not in the set, or it is used twice.`)
      left.set(v, count - 1)
    }
    sums.push(part.reduce((a, b) => a + b, 0))
  }
  if (at !== out.length) return bad('There are more numbers after the second subset.')
  if (sums[0] !== sums[1]) return bad(`The sums are different: ${sums[0]} and ${sums[1]}.`)
  return good(`Valid: two disjoint subsets with the sum ${sums[0]}.`)
}

/** CSES Longest Common Subsequence: the length and any common subsequence of that length (values may repeat). */
function checkAnyCommonSubsequence(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || m < 1 || n > 5000 || m > 5000 || t.length !== 2 + n + m) return null
  if (!t.every((v) => Number.isSafeInteger(v))) return null
  const a = t.slice(2, 2 + n)
  const b = t.slice(2 + n)
  const row = new Array<number>(m + 1).fill(0)
  for (const v of a) {
    let diagonal = 0
    for (let j = 1; j <= m; j++) {
      const above = row[j]
      row[j] = v === b[j - 1] ? diagonal + 1 : Math.max(above, row[j - 1])
      diagonal = above
    }
  }
  const best = row[m]
  const [length, ...got] = tokens(output).map(Number)
  if (length === undefined || ![length, ...got].every((v) => Number.isSafeInteger(v))) return bad('Print the length, then the subsequence, as whole numbers.')
  if (length !== best) return bad(`The length is ${length}, but the longest common subsequence has length ${best}.`)
  if (got.length !== length) return bad(`The length is ${length}, but ${got.length} values follow.`)
  for (const [name, list] of [['first', a], ['second', b]] as const) {
    let at = 0
    for (const v of list) if (at < got.length && v === got[at]) at++
    if (at < got.length) return bad(`The values are not a subsequence of the ${name} array: value number ${at + 1} (${got[at]}) finds no place.`)
  }
  return good(`Valid: a common subsequence with the best length ${best}.`)
}

/** LeetCode Longest Palindromic Substring: any palindrome in s with the best length. */
function checkLongestPalindrome(input: string, output: string): Verdict {
  const s = namedValue(input, 's')
  if (typeof s !== 'string' || !s || s.length > 5000) return null
  const got = parseValue(lastLine(output))
  if (typeof got !== 'string') return bad('The answer is not a string in quotes.')
  if (!s.includes(got)) return bad(`"${got}" is not a substring of s.`)
  if (got !== [...got].reverse().join('')) return bad(`"${got}" is not a palindrome.`)
  let best = 0
  for (let centre = 0; centre < 2 * s.length - 1; centre++) {
    let left = centre >> 1
    let right = left + (centre & 1)
    while (left >= 0 && right < s.length && s[left] === s[right]) {
      left--
      right++
    }
    best = Math.max(best, right - left - 1)
  }
  if (got.length !== best) return bad(`The palindrome has length ${got.length}, but there is one with length ${best}.`)
  return good(`Valid: a palindrome with the best length ${best}.`)
}

type Tree = { n: number; parent: Int32Array; order: Int32Array }

/** A CSES tree with n nodes whose edges are the numbers in `ends`, rooted at node 1; null when it is not a tree. */
function rootTree(n: number, ends: number[]): Tree | null {
  if (!Number.isInteger(n) || n < 1 || n > 200_000 || ends.length !== 2 * (n - 1)) return null
  const next: number[][] = Array.from({ length: n + 1 }, () => [])
  for (let i = 0; i < ends.length; i += 2) {
    const [a, b] = [ends[i], ends[i + 1]]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= n)) return null
    next[a].push(b)
    next[b].push(a)
  }
  const parent = new Int32Array(n + 1).fill(-1)
  const order = new Int32Array(n)
  let found = 1
  order[0] = 1
  parent[1] = 0
  for (let i = 0; i < found; i++) {
    for (const w of next[order[i]]) {
      if (parent[w] >= 0) continue
      parent[w] = order[i]
      order[found++] = w
    }
  }
  return found === n ? { n, parent, order } : null
}

/** Finding a Centroid: any node whose removal leaves no part with more than n / 2 nodes. */
function checkCentroid(input: string, output: string): Verdict {
  const [n, ...ends] = tokens(input).map(Number)
  const tree = rootTree(n, ends)
  if (!tree) return null
  const got = tokens(output)
  const c = Number(got[0])
  if (got.length !== 1 || !Number.isInteger(c) || c < 1 || c > n) return bad(`Print one node from 1 to ${n}.`)
  const size = new Int32Array(n + 1).fill(1)
  let largest = 0
  for (let i = n - 1; i > 0; i--) {
    const v = tree.order[i]
    size[tree.parent[v]] += size[v]
    if (tree.parent[v] === c) largest = Math.max(largest, size[v])
  }
  largest = Math.max(largest, n - size[c])
  const limit = Math.floor(n / 2)
  if (largest > limit) return bad(`Node ${c} is not a centroid: one of its subtrees has ${largest} nodes, and ${limit} are allowed.`)
  return good(`Valid: node ${c} is a centroid. Its largest subtree has ${largest} of at most ${limit} nodes.`)
}

/** Creating Offices: the largest number of cities, any set of them with all distances at least d. */
function checkOffices(input: string, output: string): Verdict {
  const [n, d, ...ends] = tokens(input).map(Number)
  const tree = rootTree(n, ends)
  if (!tree || !Number.isInteger(d) || d < 1) return null
  const [count, ...cities] = tokens(output).map(Number)
  if (!Number.isInteger(count)) return bad('Print the number of offices, then the cities.')
  if (cities.length !== count) return bad(`The number of offices is ${count}, but ${cities.length} cities follow.`)
  const FAR = 1e9
  const chosen = new Float64Array(n + 1).fill(FAR) // distance down to the nearest printed office
  const near = new Float64Array(n + 1).fill(FAR) // the same for a best set in this subtree
  for (const c of cities) {
    if (!Number.isInteger(c) || c < 1 || c > n) return bad(`"${c}" is not a city from 1 to ${n}.`)
    if (chosen[c] === 0) return bad(`City ${c} appears twice.`)
    chosen[c] = 0
  }
  let best = 0
  for (let i = n - 1; i >= 0; i--) {
    const v = tree.order[i]
    if (near[v] >= d) {
      near[v] = 0
      best++
    }
    const up = tree.parent[v]
    if (!up) break
    if (chosen[up] + chosen[v] + 1 < d) return bad(`Two offices are only ${chosen[up] + chosen[v] + 1} apart, but the distance must be at least ${d}.`)
    chosen[up] = Math.min(chosen[up], chosen[v] + 1)
    // Two nearest offices that are too close can't both stay: keep the one that is further down.
    const [a, b] = [near[up], near[v] + 1]
    if (a + b < d) best--
    near[up] = a + b < d ? Math.max(a, b) : Math.min(a, b)
  }
  if (count !== best) return bad(`There are ${count} offices, but ${best} are possible.`)
  return good(`Valid: ${best} offices, which is the most possible, and all are at least ${d} apart.`)
}

export const ORDER_CHECKS = {
  'topological-order': checkTopologicalOrder,
  'directed-cycle': checkDirectedCycle,
  'longest-route': checkLongestRoute,
  'acyclic-edges': checkAcyclicEdges,
  'course-order': checkCourseOrder,
  'condition-matrix': checkConditionMatrix,
  'alien-order': checkAlienOrder,
  'negative-cycle': checkNegativeCycle,
  'same-sum-subsets': checkSameSumSubsets,
  'any-common-subsequence': checkAnyCommonSubsequence,
  'longest-palindrome': checkLongestPalindrome,
  centroid: checkCentroid,
  offices: checkOffices,
} satisfies Record<string, (input: string, output: string) => Verdict>

export type OrderCheck = keyof typeof ORDER_CHECKS

export const isOrderCheck = (kind: string): kind is OrderCheck => kind in ORDER_CHECKS
