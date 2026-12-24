import type { Verdict } from './checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })

export type Pair = [number, number]
export type Graph = { n: number; edges: Pair[] }

/** "n m" and then m lines "a b", or null when the input is not that. */
export function readGraph(input: string): Graph | null {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || n > 200_000 || m < 0 || m > 500_000 || t.length !== 2 + 2 * m) return null
  const edges = pairs(t, 2, n)
  return edges && { n, edges }
}

/** The numbers from place `from` on, two by two, or null when one is not a node. */
function pairs(t: number[], from: number, n: number): Pair[] | null {
  const list: Pair[] = []
  for (let i = from; i < t.length; i += 2) {
    const [a, b] = [t[i], t[i + 1]]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= n)) return null
    list.push([a, b])
  }
  return list
}

/** Reads "k" and then k lines "a b"; a string says what is wrong. */
function readPairs(output: string, n: number, what: string): Pair[] | string {
  const t = tokens(output).map(Number)
  if (!t.length || !Number.isInteger(t[0]) || t[0] < 0) return `The first line must be the number of ${what}.`
  if (t.length !== 1 + 2 * t[0]) return `The first line says ${t[0]} ${what}, but ${t.length - 1} numbers follow it.`
  return pairs(t, 1, n) ?? `Every number in the list must be from 1 to ${n}.`
}

/** Places 0..n in `start`, and in `to` the nodes that the arrows of v lead to, from start[v] to start[v + 1] - 1. */
function outgoing(n: number, arrows: Pair[]) {
  const start = new Int32Array(n + 2)
  for (const [a] of arrows) start[a + 1]++
  for (let v = 1; v <= n + 1; v++) start[v] += start[v - 1]
  const free = start.slice()
  const to = new Int32Array(arrows.length)
  const id = new Int32Array(arrows.length)
  arrows.forEach(([a, b], i) => {
    to[free[a]] = b
    id[free[a]++] = i
  })
  return { start, to, id }
}

/** The strongly connected component (0, 1, ...) of each node 1..n. */
export function components(n: number, arrows: Pair[]): { of: Int32Array; count: number } {
  const forward = outgoing(n, arrows)
  const back = outgoing(n, arrows.map(([a, b]) => [b, a]))
  const seen = new Uint8Array(n + 1)
  const at = forward.start.slice()
  const finished: number[] = []
  for (let root = 1; root <= n; root++) {
    if (seen[root]) continue
    seen[root] = 1
    const stack = [root]
    while (stack.length) {
      const v = stack[stack.length - 1]
      if (at[v] === forward.start[v + 1]) {
        finished.push(v)
        stack.pop()
        continue
      }
      const w = forward.to[at[v]++]
      if (!seen[w]) {
        seen[w] = 1
        stack.push(w)
      }
    }
  }
  const of = new Int32Array(n + 1).fill(-1)
  let count = 0
  for (let i = n - 1; i >= 0; i--) {
    if (of[finished[i]] >= 0) continue
    of[finished[i]] = count
    const list = [finished[i]]
    for (const v of list) {
      for (let j = back.start[v]; j < back.start[v + 1]; j++) {
        if (of[back.to[j]] < 0) {
          of[back.to[j]] = count
          list.push(back.to[j])
        }
      }
    }
    count++
  }
  return { of, count }
}

/** Bridges (edge numbers), cut nodes, and whether an undirected graph is connected. */
function weakPlaces(n: number, edges: Pair[]) {
  const both: Pair[] = []
  for (const [a, b] of edges) both.push([a, b], [b, a])
  const g = outgoing(n, both)
  const at = g.start.slice()
  const time = new Int32Array(n + 1)
  const low = new Int32Array(n + 1)
  const via = new Int32Array(n + 1).fill(-1)
  const bridges: number[] = []
  const cuts = new Set<number>()
  let clock = 1
  let rootChildren = 0
  time[1] = low[1] = clock
  const stack = [1]
  while (stack.length) {
    const v = stack[stack.length - 1]
    if (at[v] < g.start[v + 1]) {
      const edge = g.id[at[v]] >> 1
      const w = g.to[at[v]++]
      if (edge === via[v]) continue
      if (time[w]) low[v] = Math.min(low[v], time[w])
      else {
        via[w] = edge
        time[w] = low[w] = ++clock
        stack.push(w)
      }
      continue
    }
    stack.pop()
    if (!stack.length) break
    const up = stack[stack.length - 1]
    low[up] = Math.min(low[up], low[v])
    if (low[v] > time[up]) bridges.push(via[v])
    if (up === 1) rootChildren++
    else if (low[v] >= time[up]) cuts.add(up)
  }
  if (rootChildren > 1) cuts.add(1)
  return { bridges, cuts, connected: clock === n }
}

export function checkUnreachablePair(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const connected = components(g.n, g.edges).count === 1
  const t = tokens(output)
  if (t[0] === 'YES' && t.length === 1) return connected ? good('Correct: every city can be reached from every other city.') : bad('Some city can not be reached from some other city.')
  if (t[0] !== 'NO') return bad('The first line must be YES or NO.')
  if (connected) return bad('Every city can be reached from every other city, so the answer is YES.')
  const [a, b] = t.slice(1).map(Number)
  if (t.length !== 3 || ![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= g.n)) return bad(`After NO, print two cities from 1 to ${g.n}.`)
  const next = outgoing(g.n, g.edges)
  const seen = new Uint8Array(g.n + 1)
  seen[a] = 1
  const list = [a]
  for (const v of list) {
    for (let j = next.start[v]; j < next.start[v + 1]; j++) {
      if (!seen[next.to[j]]) {
        seen[next.to[j]] = 1
        list.push(next.to[j])
      }
    }
  }
  return seen[b] ? bad(`You can travel from ${a} to ${b}.`) : good(`Valid: there is no route from ${a} to ${b}.`)
}

export function checkKingdoms(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const { of, count } = components(g.n, g.edges)
  const [k, ...label] = tokens(output).map(Number)
  if (k !== count) return bad(`There are ${count} kingdoms, but the first line says ${k ?? 'nothing'}.`)
  if (label.length !== g.n) return bad(`Expected ${g.n} labels, got ${label.length}.`)
  const labelOf = new Map<number, number>()
  const used = new Map<number, number>()
  for (let v = 1; v <= g.n; v++) {
    const x = label[v - 1]
    if (!Number.isInteger(x) || x < 1 || x > k) return bad(`The label of planet ${v} is not from 1 to ${k}.`)
    if ((labelOf.get(of[v]) ?? x) !== x) return bad(`Planet ${v} has the label ${x}, but another planet of its kingdom has the label ${labelOf.get(of[v])}.`)
    if ((used.get(x) ?? of[v]) !== of[v]) return bad(`The label ${x} is used for two different kingdoms.`)
    labelOf.set(of[v], x)
    used.set(x, of[v])
  }
  return good(`Valid: every kingdom has its own label (number of kingdoms: ${k}).`)
}

export function checkPizza(input: string, output: string): Verdict {
  const t = tokens(input)
  const [n, m] = t.slice(0, 2).map(Number)
  if (!(n >= 1 && n <= 200_000 && m >= 1 && m <= 200_000) || t.length !== 2 + 4 * n) return bad('This is not a valid input.')
  // Node 2x - 1: topping x is included. Node 2x: it is not.
  const wishes: Pair[] = []
  for (let i = 2; i < t.length; i += 4) {
    const wish = [0, 2].map((j) => {
      const x = Number(t[i + j + 1])
      return Number.isInteger(x) && x >= 1 && x <= m && /^[+-]$/.test(t[i + j]) ? 2 * x - (t[i + j] === '+' ? 1 : 0) : 0
    })
    if (!wish[0] || !wish[1]) return bad('This is not a valid input.')
    wishes.push([wish[0], wish[1]])
  }
  const not = (v: number) => (v % 2 ? v + 1 : v - 1)
  const answer = tokens(output)
  if (answer.join(' ') === 'IMPOSSIBLE') {
    const { of } = components(2 * m, wishes.flatMap(([a, b]): Pair[] => [[not(a), b], [not(b), a]]))
    for (let x = 1; x <= m; x++) if (of[2 * x - 1] === of[2 * x]) return good('Correct: the wishes contradict each other.')
    return bad('There is a pizza that makes everybody happy.')
  }
  if (answer.length !== m || answer.some((c) => c !== '+' && c !== '-')) return bad(`Print ${m} symbols + or -, with spaces between them, or IMPOSSIBLE.`)
  const holds = (v: number) => (answer[Math.ceil(v / 2) - 1] === '+') === (v % 2 === 1)
  const sad = wishes.findIndex(([a, b]) => !holds(a) && !holds(b))
  return sad < 0 ? good('Valid: everybody gets at least one wish.') : bad(`Family member ${sad + 1} gets neither of the two wishes.`)
}

const key = (a: number, b: number) => (a < b ? `${a} ${b}` : `${b} ${a}`)

export function checkStrongOrientation(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const { bridges, connected } = weakPlaces(g.n, g.edges)
  const possible = connected && !bridges.length
  const t = tokens(output)
  if (t.join(' ') === 'IMPOSSIBLE') return possible ? bad('There is a solution.') : good('Correct: there is no solution.')
  if (t.length !== 2 * g.edges.length) return bad(`Print one line for each of the ${g.edges.length} edges, or IMPOSSIBLE.`)
  const arrows = pairs(t.map(Number), 0, g.n)
  if (!arrows) return bad(`Every number must be from 1 to ${g.n}.`)
  const left = new Set(g.edges.map(([a, b]) => key(a, b)))
  for (const [a, b] of arrows) if (!left.delete(key(a, b))) return bad(`The edge ${a} ${b} is not in the graph, or it is used twice.`)
  if (!possible) return bad('There is no solution.')
  return components(g.n, arrows).count === 1 ? good('Valid: every node can be reached from every other node.') : bad('With these directions, some node can not be reached from some other node.')
}

export function checkNewFlights(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const { of, count } = components(g.n, g.edges)
  const enters = new Uint8Array(count)
  const leaves = new Uint8Array(count)
  for (const [a, b] of g.edges) if (of[a] !== of[b]) leaves[of[a]] = enters[of[b]] = 1
  const zeros = (list: Uint8Array) => list.reduce((sum, x) => sum + 1 - x, 0)
  const best = count === 1 ? 0 : Math.max(zeros(enters), zeros(leaves))
  const added = readPairs(output, g.n, 'new flights')
  if (typeof added === 'string') return bad(added)
  if (components(g.n, [...g.edges, ...added]).count !== 1) return bad('With these flights, some city can still not be reached from some other city.')
  return added.length === best ? good(`Valid, with the fewest possible new flights: ${best}.`) : bad(`${added.length} new flights work, but ${best} are enough.`)
}

export function checkRenovation(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  const tree = n >= 2 && n <= 200_000 && t.length === 2 * n - 1 ? pairs(t, 1, n) : null
  if (!tree || !weakPlaces(n, tree).connected) return bad('This is not a valid input.')
  const degree = new Int32Array(n + 1)
  for (const [a, b] of tree) {
    degree[a]++
    degree[b]++
  }
  const best = Math.ceil(degree.filter((d) => d === 1).length / 2)
  const added = readPairs(output, n, 'new connections')
  if (typeof added === 'string') return bad(added)
  const { bridges } = weakPlaces(n, [...tree, ...added])
  if (bridges.length) {
    const [a, b] = tree[bridges[0]]
    return bad(`If the connection between ${a} and ${b} breaks down, some computers are cut off.`)
  }
  return added.length === best ? good(`Valid, with the fewest possible new connections: ${best}.`) : bad(`${added.length} new connections work, but ${best} are enough.`)
}

/** The same things as `want`, each once, in any order. */
function sameSet(got: string[], want: string[], what: string): Verdict {
  const left = new Set(want)
  if (got.length !== want.length) return bad(`The number of necessary ${what} is ${want.length}, not ${got.length}.`)
  for (const x of got) if (!left.delete(x)) return bad(`"${x}" is not one of the necessary ${what}, or it is listed twice.`)
  return good(`Correct: all necessary ${what} are listed (${want.length}).`)
}

export function checkBridgeRoads(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const roads = readPairs(output, g.n, 'roads')
  if (typeof roads === 'string') return bad(roads)
  return sameSet(roads.map(([a, b]) => key(a, b)), weakPlaces(g.n, g.edges).bridges.map((i) => key(...g.edges[i])), 'roads')
}

export function checkNecessaryCities(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return bad('This is not a valid input.')
  const [k, ...cities] = tokens(output)
  if (Number(k) !== cities.length) return bad('The first line must be the number of cities in the list.')
  return sameSet(cities, [...weakPlaces(g.n, g.edges).cuts].map(String), 'cities')
}

export const CONNECTIVITY_CHECKS = {
  'unreachable-pair': checkUnreachablePair,
  kingdoms: checkKingdoms,
  pizza: checkPizza,
  'strong-orientation': checkStrongOrientation,
  'new-flights': checkNewFlights,
  renovation: checkRenovation,
  'bridge-roads': checkBridgeRoads,
  'necessary-cities': checkNecessaryCities,
} satisfies Record<string, (input: string, output: string) => Verdict>

export type ConnectivityCheck = keyof typeof CONNECTIVITY_CHECKS

export const isConnectivityCheck = (kind: string): kind is ConnectivityCheck => kind in CONNECTIVITY_CHECKS
