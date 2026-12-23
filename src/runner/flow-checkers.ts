import type { Verdict } from './checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })
const NO_INPUT = 'This is not a valid input.'
const whole = (v: number, low: number, high: number) => Number.isInteger(v) && v >= low && v <= high

/** A flow network. Edge e and its way back, e ^ 1, are neighbours in the arrays. */
class Network {
  private to: number[] = []
  private room: number[] = []
  private cost: number[] = []
  private at: number[][]
  private size: number
  constructor(size: number) {
    this.size = size
    this.at = Array.from({ length: size }, () => [])
  }
  add(a: number, b: number, room = 1, cost = 0, back = 0) {
    this.at[a].push(this.to.length)
    this.at[b].push(this.to.length + 1)
    this.to.push(b, a)
    this.room.push(room, back)
    this.cost.push(cost, -cost)
  }
  /** Sends up to `limit` units on cheapest ways, one way after the other. Costs may be negative, but not around a circle. */
  send(from: number, goal: number, limit = Infinity): { flow: number; cost: number } {
    let flow = 0
    let cost = 0
    while (flow < limit) {
      const best = new Float64Array(this.size).fill(Infinity)
      const via = new Int32Array(this.size).fill(-1)
      const waiting = new Uint8Array(this.size)
      const queue = [from]
      best[from] = 0
      for (let i = 0; i < queue.length; i++) {
        const v = queue[i]
        waiting[v] = 0
        for (const e of this.at[v]) {
          const w = this.to[e]
          if (this.room[e] && best[v] + this.cost[e] < best[w]) {
            best[w] = best[v] + this.cost[e]
            via[w] = e
            if (!waiting[w]) {
              waiting[w] = 1
              queue.push(w)
            }
          }
        }
      }
      if (best[goal] === Infinity) break
      let units = limit - flow
      for (let v = goal; v !== from; v = this.to[via[v] ^ 1]) units = Math.min(units, this.room[via[v]])
      for (let v = goal; v !== from; v = this.to[via[v] ^ 1]) {
        this.room[via[v]] -= units
        this.room[via[v] ^ 1] += units
      }
      flow += units
      cost += units * best[goal]
    }
    return { flow, cost }
  }
}

type Pair = [number, number]
type Input = { head: number[]; edges: Pair[] }

/** `count` numbers in front, with m at place `mAt`, and then m lines "a b". */
function readEdges(input: string, count: number, mAt: number, highA: (head: number[]) => number, highB: (head: number[]) => number): Input | null {
  const t = tokens(input).map(Number)
  const head = t.slice(0, count)
  if (head.length < count || !head.every((v) => whole(v, 1, 100_000)) || t.length !== count + 2 * head[mAt]) return null
  const edges: Pair[] = []
  for (let i = count; i < t.length; i += 2) {
    if (!whole(t[i], 1, highA(head)) || !whole(t[i + 1], 1, highB(head))) return null
    edges.push([t[i], t[i + 1]])
  }
  return { head, edges }
}

const graph = (input: string, count: number) => readEdges(input, count, 1, (h) => h[0], (h) => h[0])

/** The edges of the input as a store from which each one can be taken once. */
function store(edges: Pair[], both = false) {
  const left = new Map<string, number>()
  const key = (a: number, b: number) => (both && a > b ? `${b} ${a}` : `${a} ${b}`)
  for (const [a, b] of edges) left.set(key(a, b), (left.get(key(a, b)) ?? 0) + 1)
  return (a: number, b: number) => {
    const count = left.get(key(a, b)) ?? 0
    if (count) left.set(key(a, b), count - 1)
    return count > 0
  }
}

function checkMinCut(input: string, output: string): Verdict {
  const g = graph(input, 2)
  if (!g) return bad(NO_INPUT)
  const n = g.head[0]
  const net = new Network(n + 1)
  for (const [a, b] of g.edges) net.add(a, b, 1, 0, 1)
  const best = net.send(1, n).flow
  const t = tokens(output).map(Number)
  if (!whole(t[0], 0, g.edges.length)) return bad('The first line must be the number of streets.')
  if (t.length !== 1 + 2 * t[0]) return bad(`The first line says ${t[0]}, so ${t[0]} lines with two crossings must follow.`)
  if (t[0] !== best) return bad(`You close ${t[0]}, but the smallest number of streets is ${best}.`)
  const key = (a: number, b: number) => Math.min(a, b) * (n + 1) + Math.max(a, b)
  const streets = new Set(g.edges.map(([a, b]) => key(a, b)))
  for (let i = 1; i < t.length; i += 2) if (!streets.delete(key(t[i], t[i + 1]))) return bad(`The street ${t[i]} ${t[i + 1]} is not in the input or was printed twice.`)
  const open = new Network(n + 1)
  for (const [a, b] of g.edges) if (streets.has(key(a, b))) open.add(a, b, 1, 0, 1)
  if (open.send(1, n, 1).flow) return bad('There is still a route from the bank to the harbor.')
  return good(`Valid: no route is left, and ${best} is the smallest number.`)
}

/** Reads `k` routes from room 1 to room n, starting at place `at`. Returns the number of teleporters, or what is wrong. */
function readRoutes(t: number[], at: number, k: number, n: number, edges: Pair[]): number | string {
  const take = store(edges)
  let used = 0
  for (let r = 1; r <= k; r++) {
    const length = t[at]
    if (!whole(length, 1, t.length - at - 1)) return `Route ${r} must begin with its number of rooms.`
    const rooms = t.slice(at + 1, at + 1 + length)
    if (rooms[0] !== 1 || rooms[length - 1] !== n) return `Route ${r} must lead from room 1 to room ${n}.`
    for (let i = 1; i < length; i++) if (!take(rooms[i - 1], rooms[i])) return `Route ${r} uses a teleporter from ${rooms[i - 1]} to ${rooms[i]}, which does not exist or was used before.`
    used += length - 1
    at += length + 1
  }
  return at === t.length ? used : 'There is more output after the last route.'
}

function checkRoutes(input: string, output: string): Verdict {
  const g = graph(input, 2)
  if (!g) return bad(NO_INPUT)
  const n = g.head[0]
  const net = new Network(n + 1)
  for (const [a, b] of g.edges) net.add(a, b)
  const best = net.send(1, n).flow
  const t = tokens(output).map(Number)
  if (t[0] !== best) return bad(`The largest number of days is ${best}, not ${tokens(output)[0] ?? 'nothing'}.`)
  const used = readRoutes(t, 1, best, n, g.edges)
  return typeof used === 'string' ? bad(used) : good(`Valid routes, and ${best} is the largest number of days.`)
}

function checkCheapestRoutes(input: string, output: string): Verdict {
  const g = graph(input, 3)
  if (!g) return bad(NO_INPUT)
  const [n, , k] = g.head
  const net = new Network(n + 1)
  for (const [a, b] of g.edges) net.add(a, b, 1, 1)
  const best = net.send(1, n, k)
  const t = tokens(output).map(Number)
  if (t.length === 1 && t[0] === -1) return best.flow < k ? good(`Right: ${k} days are not possible.`) : bad(`${k} days are possible, so -1 is wrong.`)
  if (best.flow < k) return bad(`${k} days are not possible, so the answer is -1.`)
  if (t[0] !== best.cost) return bad(`The smallest number of coins is ${best.cost}, not ${tokens(output)[0] ?? 'nothing'}.`)
  const used = readRoutes(t, 1, k, n, g.edges)
  if (typeof used === 'string') return bad(used)
  return used === best.cost ? good(`Valid routes with the smallest number of coins, ${used}.`) : bad(`Your routes use ${used} teleporters, but the first line says ${t[0]}.`)
}

function checkDance(input: string, output: string): Verdict {
  const g = readEdges(input, 3, 2, (h) => h[0], (h) => h[1])
  if (!g) return bad(NO_INPUT)
  const [n, m] = g.head
  const net = new Network(n + m + 2)
  for (let a = 1; a <= n; a++) net.add(0, a)
  for (let b = 1; b <= m; b++) net.add(n + b, n + m + 1)
  for (const [a, b] of g.edges) net.add(a, n + b)
  const best = net.send(0, n + m + 1).flow
  const t = tokens(output).map(Number)
  if (t[0] !== best) return bad(`The largest number of pairs is ${best}, not ${tokens(output)[0] ?? 'nothing'}.`)
  if (t.length !== 1 + 2 * best) return bad(`The first line says ${best}, so ${best} pairs must follow.`)
  const willing = new Set(g.edges.map(([a, b]) => `${a} ${b}`))
  const boys = new Set<number>()
  const girls = new Set<number>()
  for (let i = 1; i < t.length; i += 2) {
    const [a, b] = [t[i], t[i + 1]]
    if (!willing.has(`${a} ${b}`)) return bad(`Boy ${a} and girl ${b} are not a potential pair.`)
    if (boys.has(a)) return bad(`Boy ${a} is in two pairs.`)
    if (girls.has(b)) return bad(`Girl ${b} is in two pairs.`)
    boys.add(a)
    girls.add(b)
  }
  return good(`Valid pairs, and ${best} is the largest number.`)
}

function checkLineCover(input: string, output: string): Verdict {
  const [size, ...rows] = tokens(input)
  const n = Number(size)
  if (!whole(n, 1, 500) || rows.length !== n || !rows.every((r) => r.length === n && /^[.o]+$/.test(r))) return bad(NO_INPUT)
  const net = new Network(2 * n + 2)
  for (let i = 0; i < n; i++) {
    net.add(2 * n, i)
    net.add(n + i, 2 * n + 1)
    for (let j = 0; j < n; j++) if (rows[i][j] === 'o') net.add(i, n + j)
  }
  const best = net.send(2 * n, 2 * n + 1).flow
  const t = tokens(output).map(Number)
  if (t[0] !== best) return bad(`The smallest number of moves is ${best}, not ${tokens(output)[0] ?? 'nothing'}.`)
  if (t.length !== 1 + 2 * best) return bad(`The first line says ${best}, so ${best} moves must follow.`)
  const gone = [new Set<number>(), new Set<number>()]
  for (let i = 1; i < t.length; i += 2) {
    if (!whole(t[i], 1, 2) || !whole(t[i + 1], 1, n)) return bad('Each move is 1 or 2, and then the number of a row or column.')
    gone[t[i] - 1].add(t[i + 1])
  }
  for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) if (rows[i][j] === 'o' && !gone[0].has(i + 1) && !gone[1].has(j + 1)) return bad(`The coin in row ${i + 1}, column ${j + 1} is still there.`)
  return good(`Valid: the grid is empty after ${best} moves, the smallest number.`)
}

/** The smallest cost of giving each row its own column: the Hungarian method. */
function cheapestAssignment(c: number[][]): number {
  const n = c.length
  const u = new Float64Array(n + 1)
  const v = new Float64Array(n + 1)
  const row = new Int32Array(n + 1)
  for (let i = 1; i <= n; i++) {
    const before = new Int32Array(n + 1)
    const slack = new Float64Array(n + 1).fill(Infinity)
    const done = new Uint8Array(n + 1)
    let j = 0
    row[0] = i
    while (row[j]) {
      done[j] = 1
      let step = Infinity
      let next = 0
      for (let k = 1; k <= n; k++) {
        if (done[k]) continue
        const gap = c[row[j] - 1][k - 1] - u[row[j]] - v[k]
        if (gap < slack[k]) {
          slack[k] = gap
          before[k] = j
        }
        if (slack[k] < step) {
          step = slack[k]
          next = k
        }
      }
      for (let k = 0; k <= n; k++) {
        if (done[k]) {
          u[row[k]] += step
          v[k] -= step
        } else slack[k] -= step
      }
      j = next
    }
    while (j) {
      row[j] = row[before[j]]
      j = before[j]
    }
  }
  let sum = 0
  for (let k = 1; k <= n; k++) sum += c[row[k] - 1][k - 1]
  return sum
}

function checkAssignment(input: string, output: string): Verdict {
  const t = tokens(input).map(Number)
  const n = t[0]
  if (!whole(n, 1, 400) || t.length !== 1 + n * n || !t.every(Number.isInteger)) return bad(NO_INPUT)
  const c = Array.from({ length: n }, (_, i) => t.slice(1 + i * n, 1 + (i + 1) * n))
  const best = cheapestAssignment(c)
  const o = tokens(output).map(Number)
  if (o[0] !== best) return bad(`The smallest total cost is ${best}, not ${tokens(output)[0] ?? 'nothing'}.`)
  if (o.length !== 1 + 2 * n) return bad(`After the cost, ${n} lines "employee task" must follow.`)
  const people = new Set<number>()
  const tasks = new Set<number>()
  let sum = 0
  for (let i = 1; i < o.length; i += 2) {
    if (!whole(o[i], 1, n) || !whole(o[i + 1], 1, n)) return bad(`Every number must be from 1 to ${n}.`)
    people.add(o[i])
    tasks.add(o[i + 1])
    sum += c[o[i] - 1][o[i + 1] - 1]
  }
  if (people.size < n || tasks.size < n) return bad('Every employee and every task must appear exactly once.')
  return sum === best ? good(`Valid assignment with the smallest cost, ${best}.`) : bad(`Your assignment costs ${sum}, but the first line says ${best}.`)
}

/** n, then n numbers for the rows and n for the columns, and with coins also an n x n table. */
function readSquares(input: string, coins: boolean) {
  const t = tokens(input).map(Number)
  const n = t[0]
  if (!whole(n, 1, 100) || t.length !== 1 + 2 * n + (coins ? n * n : 0) || !t.every((v) => whole(v, 0, 1_000_000))) return null
  const rows = t.slice(1, 1 + n)
  const cols = t.slice(1 + n, 1 + 2 * n)
  const worth = (i: number, j: number) => (coins ? t[1 + 2 * n + i * n + j] : 0)
  const net = new Network(2 * n + 2)
  for (let i = 0; i < n; i++) {
    net.add(2 * n, i, rows[i])
    net.add(n + i, 2 * n + 1, cols[i])
    for (let j = 0; j < n; j++) net.add(i, n + j, 1, -worth(i, j))
  }
  const sum = (list: number[]) => list.reduce((a, b) => a + b, 0)
  const best = net.send(2 * n, 2 * n + 1)
  return { n, rows, cols, worth, possible: best.flow === sum(rows) && best.flow === sum(cols), best: 0 - best.cost }
}

function checkSquares(input: string, output: string, coins: boolean): Verdict {
  const g = readSquares(input, coins)
  if (!g) return bad(NO_INPUT)
  const { n, rows, cols, worth, possible, best } = g
  const words = tokens(output)
  if (words.length === 1 && words[0] === '-1') return possible ? bad('A choice is possible, so -1 is wrong.') : good('Right: no choice fits all rows and columns.')
  if (!possible) return bad('No choice fits all rows and columns, so the answer is -1.')
  if (coins && Number(words[0]) !== best) return bad(`The largest number of coins is ${best}, not ${words[0] ?? 'nothing'}.`)
  const grid = coins ? words.slice(1) : words
  if (grid.length !== n || !grid.every((r) => r.length === n && /^[X.]+$/.test(r))) return bad(`The grid needs ${n} lines with ${n} characters, each X or a dot.`)
  let sum = 0
  for (let i = 0; i < n; i++) {
    const inRow = [...grid[i]].filter((x) => x === 'X').length
    const inCol = grid.filter((r) => r[i] === 'X').length
    if (inRow !== rows[i]) return bad(`Row ${i + 1} needs ${rows[i]} squares, but you choose ${inRow}.`)
    if (inCol !== cols[i]) return bad(`Column ${i + 1} needs ${cols[i]} squares, but you choose ${inCol}.`)
    for (let j = 0; j < n; j++) if (grid[i][j] === 'X') sum += worth(i, j)
  }
  if (!coins) return good('Valid: every row and column has the right number of squares.')
  return sum === best ? good(`Valid choice with the largest number of coins, ${best}.`) : bad(`Your squares have ${sum} coins, but the first line says ${best}.`)
}

export const FLOW_CHECKS = {
  'min-cut': checkMinCut,
  'edge-disjoint-routes': checkRoutes,
  'dance-pairs': checkDance,
  'line-cover': checkLineCover,
  assignment: checkAssignment,
  'cheapest-routes': checkCheapestRoutes,
  'choose-squares': (input: string, output: string) => checkSquares(input, output, false),
  'best-squares': (input: string, output: string) => checkSquares(input, output, true),
}

export type FlowCheck = keyof typeof FLOW_CHECKS
export const isFlowCheck = (kind: string): kind is FlowCheck => Object.hasOwn(FLOW_CHECKS, kind)
