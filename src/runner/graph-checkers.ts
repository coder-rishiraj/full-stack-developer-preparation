import type { Verdict } from './checkers'

const tokens = (s: string) => s.split(/\s+/).filter(Boolean)
const bad = (message: string): Verdict => ({ ok: false, message })
const good = (message: string): Verdict => ({ ok: true, message })

type Graph = { n: number; edges: [number, number][]; next: number[][] }

/** An undirected CSES graph, "n m" and then m lines "a b", or null when the input is not one. */
function readGraph(input: string): Graph | null {
  const t = tokens(input).map(Number)
  const [n, m] = t
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || n > 200_000 || m < 0 || m > 500_000 || t.length !== 2 + 2 * m) return null
  const edges: [number, number][] = []
  const next: number[][] = Array.from({ length: n + 1 }, () => [])
  for (let i = 2; i < t.length; i += 2) {
    const [a, b] = [t[i], t[i + 1]]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= n)) return null
    edges.push([a, b])
    next[a].push(b)
    next[b].push(a)
  }
  return { n, edges, next }
}

/** Steps from `start` to every node, -1 where there is no way. */
function distances(g: Graph, start: number): Int32Array {
  const dist = new Int32Array(g.n + 1).fill(-1)
  dist[start] = 0
  const queue = [start]
  for (const v of queue) {
    for (const w of g.next[v]) {
      if (dist[w] < 0) {
        dist[w] = dist[v] + 1
        queue.push(w)
      }
    }
  }
  return dist
}

/** Reads "k" and then k node numbers; a string says what is wrong. */
function readRoute(output: string, n: number): number[] | string {
  const t = tokens(output)
  const k = Number(t[0])
  if (!t.length || !Number.isInteger(k) || k < 0) return 'The first line must be the number of cities, or IMPOSSIBLE.'
  if (t.length !== k + 1) return `Expected ${k} cities after the first line, got ${t.length - 1}.`
  const route = t.slice(1).map(Number)
  const wrong = route.findIndex((v) => !Number.isInteger(v) || v < 1 || v > n)
  return wrong < 0 ? route : `"${t[wrong + 1]}" is not a number from 1 to ${n}.`
}

const isImpossible = (output: string) => tokens(output).join(' ') === 'IMPOSSIBLE'

/** The first two neighbours on the route that no edge joins. */
function missingStep(g: Graph, route: number[]): string | null {
  const joined = g.next.map((list) => new Set(list))
  for (let i = 1; i < route.length; i++) {
    if (!joined[route[i - 1]].has(route[i])) return `There is no connection between ${route[i - 1]} and ${route[i]}.`
  }
  return null
}

/** Message Route: a shortest route from 1 to n. */
export function checkRoute(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return null
  const steps = distances(g, 1)[g.n]
  if (isImpossible(output)) return steps < 0 ? good(`No route from 1 to ${g.n} exists.`) : bad(`A route with ${steps + 1} computers exists.`)
  if (steps < 0) return bad(`No route from 1 to ${g.n} exists; expected IMPOSSIBLE.`)
  const route = readRoute(output, g.n)
  if (typeof route === 'string') return bad(route)
  if (route[0] !== 1 || route.at(-1) !== g.n) return bad(`The route must begin with 1 and end with ${g.n}.`)
  const gap = missingStep(g, route)
  if (gap) return bad(gap)
  if (route.length !== steps + 1) return bad(`The route is real, but one with ${steps + 1} computers exists; this one has ${route.length}.`)
  return good(`Valid: a shortest route, with ${route.length} computers.`)
}

/** Building Roads: as few new roads as possible, after which everything is connected. */
export function checkConnectRoads(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return null
  const parent = Array.from({ length: g.n + 1 }, (_, i) => i)
  const find = (v: number) => {
    while (parent[v] !== v) v = parent[v] = parent[parent[v]]
    return v
  }
  let groups = g.n
  const join = (a: number, b: number) => {
    const [x, y] = [find(a), find(b)]
    if (x === y) return false
    parent[x] = y
    groups--
    return true
  }
  for (const [a, b] of g.edges) join(a, b)
  const need = groups - 1
  const t = tokens(output)
  if (Number(t[0]) !== need) return bad(`The smallest number of new roads is ${need}, not ${t[0] ?? 'nothing'}.`)
  if (t.length !== 1 + 2 * need) return bad(`Expected ${need} roads with two cities each, got ${t.length - 1} numbers.`)
  for (let i = 1; i < t.length; i += 2) {
    const [a, b] = [Number(t[i]), Number(t[i + 1])]
    if (![a, b].every((v) => Number.isInteger(v) && v >= 1 && v <= g.n)) return bad(`"${t[i]} ${t[i + 1]}" is not a pair of cities from 1 to ${g.n}.`)
    if (!join(a, b)) return bad(`The road ${a} ${b} joins two cities that are connected already.`)
  }
  return good(`Valid: ${need} new ${need === 1 ? 'road' : 'roads'}, the smallest number, and all cities are connected.`)
}

/** Building Teams: teams 1 and 2, and no friendship inside a team. */
export function checkTwoTeams(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return null
  if (isImpossible(output)) {
    const side = new Int8Array(g.n + 1)
    for (let start = 1; start <= g.n; start++) {
      if (side[start]) continue
      side[start] = 1
      const queue = [start]
      for (const v of queue) {
        for (const w of g.next[v]) {
          if (side[w] === side[v]) return good('No division into two teams exists.')
          if (!side[w]) {
            side[w] = 3 - side[v]
            queue.push(w)
          }
        }
      }
    }
    return bad('A division into two teams exists, so IMPOSSIBLE is wrong.')
  }
  const t = tokens(output)
  if (t.length !== g.n) return bad(`Expected ${g.n} team numbers, got ${t.length}.`)
  const wrong = t.findIndex((x) => x !== '1' && x !== '2')
  if (wrong >= 0) return bad(`"${t[wrong]}" is not a team. Teams are 1 and 2.`)
  const clash = g.edges.find(([a, b]) => t[a - 1] === t[b - 1])
  if (clash) return bad(`${clash[0]} and ${clash[1]} are friends and both in team ${t[clash[0] - 1]}.`)
  return good('Valid: no two friends are in the same team.')
}

/** Round Trip: a cycle through at least three different cities. */
export function checkRoundTrip(input: string, output: string): Verdict {
  const g = readGraph(input)
  if (!g) return null
  if (isImpossible(output)) {
    // Without a cycle, every edge joins two groups that were separate before.
    const parent = Array.from({ length: g.n + 1 }, (_, i) => i)
    const find = (v: number) => {
      while (parent[v] !== v) v = parent[v] = parent[parent[v]]
      return v
    }
    for (const [a, b] of g.edges) {
      if (find(a) === find(b)) return bad('A round trip exists, so IMPOSSIBLE is wrong.')
      parent[find(a)] = find(b)
    }
    return good('No round trip exists.')
  }
  const route = readRoute(output, g.n)
  if (typeof route === 'string') return bad(route)
  if (route.length < 4) return bad('A round trip has at least three different cities, so at least four numbers.')
  if (route[0] !== route.at(-1)) return bad(`The trip starts in ${route[0]} and ends in ${route.at(-1)}.`)
  const seen = new Set<number>()
  for (const v of route.slice(1)) {
    if (seen.has(v)) return bad(`City ${v} is visited twice.`)
    seen.add(v)
  }
  const gap = missingStep(g, route)
  if (gap) return bad(gap)
  return good(`Valid: a round trip through ${route.length - 1} different cities.`)
}

type Map2 = { rows: string[]; n: number; m: number }

/** A CSES map: "n m" and then n rows made of the given characters. */
function readMap(input: string, letters: RegExp): Map2 | null {
  const t = tokens(input)
  const [n, m] = t.map(Number)
  const rows = t.slice(2)
  if (!Number.isInteger(n) || !Number.isInteger(m) || n < 1 || m < 1 || n * m > 2_000_000 || rows.length !== n) return null
  return rows.every((r) => r.length === m && letters.test(r)) ? { rows, n, m } : null
}

const STEP: Record<string, [number, number]> = { U: [-1, 0], D: [1, 0], L: [0, -1], R: [0, 1] }

/** Steps from the nearest of the starting squares to every square, -1 for walls and unreachable floor. */
function mapDistances(map: Map2, start: string): Int32Array {
  const dist = new Int32Array(map.n * map.m).fill(-1)
  const queue: number[] = []
  map.rows.forEach((row, r) => {
    for (let c = 0; c < map.m; c++) {
      if (row[c] === start) {
        dist[r * map.m + c] = 0
        queue.push(r * map.m + c)
      }
    }
  })
  for (const v of queue) {
    const [r, c] = [Math.floor(v / map.m), v % map.m]
    for (const [dr, dc] of Object.values(STEP)) {
      const [a, b] = [r + dr, c + dc]
      if (a < 0 || b < 0 || a >= map.n || b >= map.m || map.rows[a][b] === '#') continue
      const w = a * map.m + b
      if (dist[w] < 0) {
        dist[w] = dist[v] + 1
        queue.push(w)
      }
    }
  }
  return dist
}

const only = (map: Map2, letter: string) => map.rows.join('').split(letter).length === 2

/** Follows "YES, length, path" from A. Returns the squares (with A), or what is wrong. */
function walk(map: Map2, output: string): number[] | string {
  const t = tokens(output)
  if (t[0] !== 'YES') return 'The first line must be YES or NO.'
  const path = t[2] ?? ''
  if (t.length > 3 || t.length < 2) return 'After YES, expected the length and the path.'
  if (!/^[UDLR]*$/.test(path)) return 'The path may contain only the letters U, D, L and R.'
  if (Number(t[1]) !== path.length) return `The path has ${path.length} steps, but the length line says ${t[1]}.`
  let v = map.rows.join('').indexOf('A')
  const squares = [v]
  for (let i = 0; i < path.length; i++) {
    const r = Math.floor(v / map.m) + STEP[path[i]][0]
    const c = (v % map.m) + STEP[path[i]][1]
    if (r < 0 || c < 0 || r >= map.n || c >= map.m) return `Step ${i + 1} (${path[i]}) leaves the map.`
    if (map.rows[r][c] === '#') return `Step ${i + 1} (${path[i]}) runs into a wall.`
    v = r * map.m + c
    squares.push(v)
  }
  return squares
}

/** Labyrinth: a shortest path from A to B. */
export function checkLabyrinth(input: string, output: string): Verdict {
  const map = readMap(input, /^[.#AB]+$/)
  if (!map || !only(map, 'A') || !only(map, 'B')) return null
  const goal = map.rows.join('').indexOf('B')
  const best = mapDistances(map, 'A')[goal]
  if (tokens(output).join(' ') === 'NO') return best < 0 ? good('No path from A to B exists.') : bad(`A path with ${best} steps exists.`)
  if (best < 0) return bad('No path from A to B exists; expected NO.')
  const squares = walk(map, output)
  if (typeof squares === 'string') return bad(squares)
  if (squares.at(-1) !== goal) return bad('The path does not end at B.')
  if (squares.length - 1 !== best) return bad(`The path reaches B, but one with ${best} steps exists; this one has ${squares.length - 1}.`)
  return good(`Valid: a shortest path, with ${best} steps.`)
}

/** Monsters: a path from A to the border on which no monster can be at a square at the same time or earlier. */
export function checkMonsters(input: string, output: string): Verdict {
  const map = readMap(input, /^[.#AM]+$/)
  if (!map || !only(map, 'A')) return null
  const danger = mapDistances(map, 'M')
  const safe = (v: number, time: number) => danger[v] < 0 || time < danger[v]
  const border = (v: number) => {
    const [r, c] = [Math.floor(v / map.m), v % map.m]
    return r === 0 || c === 0 || r === map.n - 1 || c === map.m - 1
  }
  if (tokens(output).join(' ') === 'NO') {
    const start = map.rows.join('').indexOf('A')
    const time = new Int32Array(map.n * map.m).fill(-1)
    time[start] = 0
    const queue = [start]
    for (const v of queue) {
      if (border(v)) return bad('A safe path to the border exists, so NO is wrong.')
      // A square that is not on the border has all four neighbours.
      for (const w of [v - map.m, v + map.m, v - 1, v + 1]) {
        if (time[w] >= 0 || map.rows[Math.floor(w / map.m)][w % map.m] === '#' || !safe(w, time[v] + 1)) continue
        time[w] = time[v] + 1
        queue.push(w)
      }
    }
    return good('No safe path to the border exists.')
  }
  const squares = walk(map, output)
  if (typeof squares === 'string') return bad(squares)
  if (squares.length - 1 > map.n * map.m) return bad(`The path may have at most ${map.n * map.m} steps.`)
  const caught = squares.findIndex((v, i) => !safe(v, i))
  if (caught >= 0) return bad(`After ${caught} steps, a monster can be on the same square.`)
  if (!border(squares.at(-1)!)) return bad('The path does not end on the border of the map.')
  return good(`Valid: a safe path to the border, with ${squares.length - 1} steps.`)
}

export const GRAPH_CHECKS = {
  route: checkRoute,
  labyrinth: checkLabyrinth,
  monsters: checkMonsters,
  'connect-roads': checkConnectRoads,
  'two-teams': checkTwoTeams,
  'round-trip': checkRoundTrip,
} satisfies Record<string, (input: string, output: string) => Verdict>

export type GraphCheck = keyof typeof GRAPH_CHECKS

export const isGraphCheck = (kind: string): kind is GraphCheck => kind in GRAPH_CHECKS
