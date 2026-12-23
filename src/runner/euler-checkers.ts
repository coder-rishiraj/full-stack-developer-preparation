import type { Verdict } from './checkers'
import { readGraph, type Graph } from './connectivity-checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })
const NO_INPUT = 'This is not a valid input.'

/** The number of the connected part of each node, when all directions are ignored. */
function parts({ n, edges }: Graph): (v: number) => number {
  const up = Int32Array.from({ length: n + 1 }, (_, i) => i)
  const find = (v: number) => {
    while (up[v] !== v) {
      up[v] = up[up[v]]
      v = up[v]
    }
    return v
  }
  for (const [a, b] of edges) up[find(a)] = find(b)
  return find
}

/** A route that uses every edge once: a round trip from node 1, or with arrows from node 1 to node n. */
function checkRoute(input: string, output: string, directed: boolean): Verdict {
  const g = readGraph(input)
  if (!g) return bad(NO_INPUT)
  const { n, edges } = g
  const end = directed ? n : 1
  const balance = new Int32Array(n + 1)
  for (const [a, b] of edges) {
    balance[a]++
    balance[b] += directed ? -1 : 1
  }
  const part = parts(g)
  let possible = edges.every(([a]) => part(a) === part(1))
  for (let v = 1; v <= n; v++) {
    if (directed) possible &&= balance[v] === (end === 1 ? 0 : v === 1 ? 1 : v === n ? -1 : 0)
    else possible &&= balance[v] % 2 === 0
  }
  const words = tokens(output)
  if (words.length === 1 && words[0] === 'IMPOSSIBLE') return possible ? bad('There is a route, so IMPOSSIBLE is wrong.') : good('Right: there is no such route.')
  if (!possible) return bad('There is no such route, so the answer is IMPOSSIBLE.')
  const route = words.map(Number)
  if (route.length !== edges.length + 1) return bad(`A route over ${edges.length} edges visits ${edges.length + 1} places, but yours has ${route.length}.`)
  if (route[0] !== 1) return bad('The route must begin at 1.')
  if (route[route.length - 1] !== end) return bad(`The route must end at ${end}.`)
  const key = (a: number, b: number) => (directed || a < b ? a * (n + 1) + b : b * (n + 1) + a)
  const left = new Map<number, number>()
  for (const [a, b] of edges) left.set(key(a, b), (left.get(key(a, b)) ?? 0) + 1)
  for (let i = 1; i < route.length; i++) {
    const count = left.get(key(route[i - 1], route[i])) ?? 0
    if (!count) return bad(`The step from ${route[i - 1]} to ${route[i]} does not exist or was used before.`)
    left.set(key(route[i - 1], route[i]), count - 1)
  }
  return good('A valid route: every edge is used exactly once.')
}

function checkDeBruijn(input: string, output: string): Verdict {
  const n = Number(input.trim())
  if (!Number.isInteger(n) || n < 1 || n > 18) return bad(NO_INPUT)
  const s = output.trim()
  if (!/^[01]+$/.test(s)) return bad('The answer must be one string of 0 and 1.')
  const need = 2 ** n + n - 1
  const seen = new Set<string>()
  for (let i = 0; i + n <= s.length; i++) seen.add(s.slice(i, i + n))
  if (seen.size < 2 ** n) return bad(`The string contains only ${seen.size} of the ${2 ** n} bit strings of length ${n}.`)
  if (s.length !== need) return bad(`The string contains everything, but it has length ${s.length}. The shortest has length ${need}.`)
  return good(`All ${2 ** n} bit strings of length ${n}, with the smallest length.`)
}

function checkKnightsTour(input: string, output: string): Verdict {
  const [x, y] = tokens(input).map(Number)
  if (![x, y].every((v) => Number.isInteger(v) && v >= 1 && v <= 8)) return bad(NO_INPUT)
  const t = tokens(output).map(Number)
  if (t.length !== 64) return bad(`The board has 64 squares, but the output has ${t.length} numbers.`)
  const at = new Array<number>(65).fill(-1)
  for (let i = 0; i < 64; i++) {
    if (!Number.isInteger(t[i]) || t[i] < 1 || t[i] > 64) return bad('Every number must be from 1 to 64.')
    if (at[t[i]] >= 0) return bad(`The number ${t[i]} appears twice.`)
    at[t[i]] = i
  }
  if (at[1] !== (y - 1) * 8 + x - 1) return bad(`The 1 must be in column ${x} of row ${y}.`)
  for (let k = 2; k <= 64; k++) {
    const down = Math.abs(Math.floor(at[k] / 8) - Math.floor(at[k - 1] / 8))
    const across = Math.abs((at[k] % 8) - (at[k - 1] % 8))
    if (down * across !== 2) return bad(`A knight can't move from ${k - 1} to ${k}.`)
  }
  return good('A valid tour over all 64 squares.')
}

function checkEvenOutdegree(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad(NO_INPUT)
  const { n, edges } = g
  const part = parts(g)
  const count = new Int32Array(n + 1)
  for (const [a] of edges) count[part(a)]++
  const possible = count.every((c) => c % 2 === 0)
  const words = tokens(output)
  if (words.length === 1 && words[0] === 'IMPOSSIBLE') return possible ? bad('There is a solution, so IMPOSSIBLE is wrong.') : good('Right: one connected part has an odd number of edges.')
  if (!possible) return bad('One connected part has an odd number of edges, so the answer is IMPOSSIBLE.')
  const t = words.map(Number)
  if (t.length !== 2 * edges.length) return bad(`Expected ${edges.length} lines with two numbers each.`)
  const key = (a: number, b: number) => Math.min(a, b) * (n + 1) + Math.max(a, b)
  const left = new Set(edges.map(([a, b]) => key(a, b)))
  const out = new Int32Array(n + 1)
  for (let i = 0; i < t.length; i += 2) {
    if (!left.delete(key(t[i], t[i + 1]))) return bad(`The edge ${t[i]} ${t[i + 1]} is not in the input or was printed twice.`)
    out[t[i]]++
  }
  const odd = out.findIndex((d) => d % 2 === 1)
  return odd < 0 ? good('Every node has an even outdegree.') : bad(`Node ${odd} has the outdegree ${out[odd]}, which is odd.`)
}

/** Can the nodes of a graph without circles be split into two paths? null when the graph has a circle. */
function twoPathsExist({ n, edges }: Graph): boolean | null {
  const from: number[][] = Array.from({ length: n + 1 }, () => [])
  const into: number[][] = Array.from({ length: n + 1 }, () => [])
  const waiting = new Int32Array(n + 1)
  for (const [a, b] of edges) {
    from[a].push(b)
    into[b].push(a)
    waiting[b]++
  }
  const order: number[] = []
  for (let v = 1; v <= n; v++) if (!waiting[v]) order.push(v)
  for (const v of order) for (const w of from[v]) if (--waiting[w] === 0) order.push(w)
  if (order.length < n) return null
  // One path ends at the newest node. `other` holds all possible ends of the other path; 0 means that it is empty.
  let other = new Set([0])
  for (let i = 1; i < n; i++) {
    const [last, v] = [order[i - 1], order[i]]
    const joins = other.has(0) || into[v].some((u) => other.has(u))
    if (!into[v].includes(last)) other = new Set()
    if (joins) other.add(last)
    if (!other.size) return false
  }
  return true
}

function checkTwoPaths(input: string, output: string): Verdict {
  const g = readGraph(input)
  const possible = g && twoPathsExist(g)
  if (!g || possible === null) return bad(NO_INPUT)
  const { n, edges } = g
  const words = tokens(output)
  if (words[0] === 'NO' && words.length === 1) return possible ? bad('Two paths are possible, so NO is wrong.') : good('Right: two paths are not enough.')
  if (words[0] !== 'YES') return bad('The first line must be YES or NO.')
  if (!possible) return bad('Two paths are not enough, so the answer is NO.')
  const t = words.slice(1).map(Number)
  const first = t[0]
  const second = t[first + 1]
  if (!Number.isInteger(first) || first < 0 || !Number.isInteger(second) || t.length !== first + second + 2) return bad('Each path needs its number of nodes, and then exactly that many nodes.')
  const exists = new Set(edges.map(([a, b]) => a * (n + 1) + b))
  const seen = new Uint8Array(n + 1)
  for (const path of [t.slice(1, first + 1), t.slice(first + 2)]) {
    for (let i = 0; i < path.length; i++) {
      const v = path[i]
      if (!Number.isInteger(v) || v < 1 || v > n) return bad(`Every node must be a number from 1 to ${n}.`)
      if (seen[v]) return bad(`Node ${v} appears twice.`)
      seen[v] = 1
      if (i && !exists.has(path[i - 1] * (n + 1) + v)) return bad(`There is no edge from ${path[i - 1]} to ${v}.`)
    }
  }
  const missing = seen.indexOf(0, 1)
  return missing < 0 ? good('Two valid paths that contain every node once.') : bad(`Node ${missing} is in no path.`)
}

export const EULER_CHECKS = {
  'euler-circuit': (input: string, output: string) => checkRoute(input, output, false),
  'euler-path': (input: string, output: string) => checkRoute(input, output, true),
  'de-bruijn': checkDeBruijn,
  'knights-tour': checkKnightsTour,
  'even-outdegree': checkEvenOutdegree,
  'two-paths': checkTwoPaths,
}

export type EulerCheck = keyof typeof EULER_CHECKS
export const isEulerCheck = (kind: string): kind is EulerCheck => Object.hasOwn(EULER_CHECKS, kind)
