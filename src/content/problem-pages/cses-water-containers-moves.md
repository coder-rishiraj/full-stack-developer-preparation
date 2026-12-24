---
problemId: cses-water-containers-moves
title: Water Containers Moves
source: cses
sourceUrl: https://cses.fi/problemset/task/3213
difficulty: hard
patterns: [additional, shortest-path, dijkstra, state-space-search, number-theory]
relatedLessons: [a8-dijkstra, a8-graph-representation, a8-bfs, a7-min-heap, a9-pruning, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are two water containers. Container A holds up to a units, container B up to b units. At the beginning both are empty. These are the possible moves:

| Move | What happens |
|---|---|
| `FILL A`, `FILL B` | The container is filled completely. |
| `EMPTY A`, `EMPTY B` | The container is emptied completely. |
| `MOVE A B`, `MOVE B A` | Water goes from the first container to the second one, until the first is empty or the second is full. |

At the end, container A must hold exactly x units. Each move costs the amount of water that it moves. Find a list of moves with the smallest total amount.

Print the number of moves and the total amount of water, and then the moves. Each move must move at least one unit. If it's impossible to get x units in A, print `-1`.

**Example 1** (the CSES example)

```text
Input                 Output
5 3 4                 6 19
                      FILL A
                      MOVE A B
                      EMPTY B
                      MOVE A B
                      FILL A
                      MOVE A B
```

The amounts are 5, 3, 3, 2, 5 and 1. That's 19 units. At the end, A holds 4 and B holds 3.

**Example 2** (an extra example)

```text
Input                 Output
5 1 3                 6 6
                      FILL B
                      MOVE B A
                      FILL B
                      MOVE B A
                      FILL B
                      MOVE B A
```

Four moves would be enough: fill A, and take away 1 unit twice with B. But that moves 5 + 1 + 1 + 1 = 8 units. The six moves above move only 6.

**What the problem statement guarantees**

- 1 ≤ a, b, x ≤ 1000.
- Time limit: 1 second (memory limit 512 MB).

If several lists have the smallest total, each of them is accepted.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The number of possible situations is small, and that decides everything.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down everything you need to know to continue from a certain moment. Is the past important?
3. For the volumes 5 and 3, draw all situations that you can reach.
4. Compare the two ways to get 3 units with the volumes 5 and 1.
5. Test with x = a, with x > a, and with volumes that are both even.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A situation is described by two numbers: the water in A and the water in B. After every move, at least one container is empty or full. So how many different situations are there at most?

> [!HINT] Hint 2: the kind of tool you need
> Draw the situations as nodes and the moves as arrows. The length of an arrow is the amount of moved water. You are looking for a shortest path, and the lengths are different. A search that counts only the moves is not enough.

> [!HINT] Hint 3: almost the whole plan
> Run Dijkstra's algorithm from (0, 0). A state is `p * (b + 1) + q` for p units in A and q in B. From each state, try the six moves, with the moved amount as the cost. Remember for each state the state before it and the move. Stop when a state with p = x comes out of the heap, and follow the remembered moves back to the start.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives a total of 19
- [ ] Example 2 gives 6 units, not 4 moves
- [ ] No printed move moves 0 units
- [ ] The moves are printed from the first to the last
- [ ] `-1` comes out if x is too large or can't be measured

## 3. Interview script: understand the problem (≈3 min)

**Me:** The cost of a move is the amount of water that is moved. Does filling and emptying count as well?

**Interviewer:** Yes. Water from the tap and water that you pour away both count.

**Me:** So filling a half-full container costs only the missing part?

**Interviewer:** Right.

**Me:** Must B be empty at the end?

**Interviewer:** No. Only A matters.

**Me:** And if there are several best lists?

**Interviewer:** Print any of them. But the number of moves and the total must match your list.

**Me:** Let me do Example 1 by hand and write the state as (water in A, water in B):

```text
(0,0)  FILL A     5 units   (5,0)
(5,0)  MOVE A B   3 units   (2,3)
(2,3)  EMPTY B    3 units   (2,0)
(2,0)  MOVE A B   2 units   (0,2)
(0,2)  FILL A     5 units   (5,2)
(5,2)  MOVE A B   1 unit    (4,3)      total 19
```

**Me:** In each state, one container is empty or full. So the number of states is small, although the volumes go up to 1000.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| a, b ≤ 1000 | There are 1001 · 1001 pairs of amounts, about a million. But only pairs with an empty or a full container appear: at most 2(a + b) = 4000. |
| x ≤ 1000, but maybe larger than a | Then the answer is -1. |
| Each printed move must move at least one unit | Moves with the amount 0 must not be in the list. |
| The total is to be minimal, not the number of moves | The search must compare amounts. |
| Time limit 1 s | With 4000 states and six moves each, there is a lot of room. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Filling and emptying count | Each of the six moves has a cost. |
| B may hold anything | Every state with x units in A is a goal. |
| Any best list is accepted | I need no rule for ties. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For x = a, the list is `FILL A` | This costs a units, and less is impossible, since a units must get into A. |
| Only the first line and the moves are printed, one per line | That's how the example looks. |

### Edge cases I will keep in mind

- x = a: one move.
- x > a.
- x can't be measured, for example an odd x with two even volumes.
- a = b.
- A list with more moves is cheaper than one with fewer moves.
- The best list pours from B to A instead of from A to B.

## 4. Think out loud: from first idea to best solution

> "First I try all lists of moves that never return to a state. Then I see a graph with weighted arrows and use Dijkstra's algorithm. At the end I look at the graph itself. It's so special that only two lists can be the best."

### Approach 1: Try all lists of moves

#### What I say out loud

> "From each state I try all six moves, one after the other, and go on from there. I never go back to a state of the current list, because a loop only wastes water. Whenever A holds x units, I compare the total with the best one."

#### Intuition

A list that comes back to an earlier state can be shortened: leave out everything between the two visits. What remains is allowed and moves less water. So only lists without a repeated state matter, and there are finitely many.

```mermaid title="The first choices for 5 3 4, with the total so far. X marks a state that is already in the list"
flowchart TD
    S["(0,0): 0"] -- "FILL A" --> A["(5,0): 5"]
    S -- "FILL B" --> B["(0,3): 3"]
    A -- "FILL B" --> C["(5,3): 8"]
    A -- "EMPTY A" --> X1["(0,0): X"]
    A -- "MOVE A B" --> D["(2,3): 8"]
    B -- "FILL A" --> E["(5,3): 8"]
    B -- "EMPTY B" --> X2["(0,0): X"]
    B -- "MOVE B A" --> F["(3,0): 6"]
```

Notice that (5, 3) appears in two branches. Everything behind it is explored twice.

#### Algorithm

1. `tryAll(p, q, total)`: if the state (p, q) is in the current list, return.
2. If p = x, compare the total with the best one and copy the list if it's better. Return.
3. Mark the state. Add each of the six moves to the list, call `tryAll` for its result, and remove the move again.
4. Remove the mark.
5. Print the best list, or -1 if there is none.

#### Why it is correct

Every list without a repeated state is tried, and a best list has no repeated state. A move with the amount 0 leads to the same state, which is marked. So no such move gets into a list.

The function returns at the first state with x units in A. Longer lists from there cost more.

#### Dry run

`3 2 1`: volumes 3 and 2, target 1. The table shows all ends in the order of the program.

| Total | List | Best so far |
|---|---|---|
| 17 | FILL A, FILL B, EMPTY A, MOVE B A, FILL B, MOVE B A, EMPTY A, MOVE B A | 17 |
| 5 | FILL A, MOVE A B | 5 |
| 9 | FILL B, FILL A, EMPTY B, MOVE A B | 5 |
| 7 | FILL B, MOVE B A, FILL A, MOVE A B | 5 |
| 11 | FILL B, MOVE B A, FILL B, FILL A, EMPTY B, MOVE A B | 5 |
| 12 | FILL B, MOVE B A, FILL B, MOVE B A, FILL B, EMPTY B, MOVE A B | 5 |
| 11 | FILL B, MOVE B A, FILL B, MOVE B A, EMPTY A, MOVE B A | 5 |
| 10 | FILL B, MOVE B A, FILL B, MOVE B A, EMPTY B, MOVE A B | 5 |

The program made 139 calls for this. It prints `2 5` and the two moves.

#### Java code

```java title="Approach 1: try all lists of moves"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static int a, b, x, best;                               // best = smallest total so far, -1 = none
    static boolean[][] onPath;
    static List<String> path, bestPath;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        a = Integer.parseInt(st.nextToken());
        b = Integer.parseInt(st.nextToken());
        x = Integer.parseInt(st.nextToken());
        best = -1;
        onPath = new boolean[a + 1][b + 1];
        path = new ArrayList<>();
        bestPath = new ArrayList<>();
        tryAll(0, 0, 0);
        if (best < 0) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder().append(bestPath.size()).append(' ').append(best).append('\n');
        for (String move : bestPath) out.append(move).append('\n');
        System.out.print(out);
    }

    /** p and q = water in A and B, total = water moved so far. */
    static void tryAll(int p, int q, int total) {
        if (onPath[p][q]) return;                           // a list that returns to a state is never the best
        if (p == x) {
            if (best < 0 || total < best) {
                best = total;
                bestPath = new ArrayList<>(path);
            }
            return;
        }
        onPath[p][q] = true;
        int right = Math.min(p, b - q), left = Math.min(q, a - p);
        step("FILL A", a, q, total + a - p);
        step("FILL B", p, b, total + b - q);
        step("EMPTY A", 0, q, total + p);
        step("EMPTY B", p, 0, total + q);
        step("MOVE A B", p - right, q + right, total + right);
        step("MOVE B A", p + left, q - left, total + left);
        onPath[p][q] = false;
    }

    static void step(String move, int p, int q, int total) {
        path.add(move);
        tryAll(p, q, total);
        path.remove(path.size() - 1);
    }
}
```

#### Time complexity

For a general graph, trying all paths is **exponential**. Without knowing more about the states, I can't promise anything better.

Here the counts are much smaller than I expected. For targets that can't be reached, I counted 291,067 calls for the volumes 50 and 49, 1,182,067 for 100 and 99, and 119,820,067 for 1000 and 999. Twice the volumes means about four times the calls, so it looks like **O((a + b)²)**. Approach 3 explains why: apart from four special states, there is only one way forward. The largest case took about 0.6 seconds on my laptop. That's close to the limit, and in an interview I couldn't defend it without the later proof.

#### Space complexity

**O(a · b)** for the marks, and **O(a + b)** for the recursion and the lists. For 1000 and 999, the recursion was 3,999 calls deep.

#### The bridge to the next approach

> "What is repeated? The state (5, 3) was reached twice with the total 8, and everything behind it was tried twice. For the rest of the way, only the state matters, not how I came there. So for each state I need only the cheapest way to it. That's a shortest path problem. The arrows have lengths, the moved amounts, and no length is negative."

### Approach 2: Dijkstra's algorithm on the states (recommended)

#### What I say out loud

> "Each state is a node, each move is an arrow with the moved amount as its length. I run Dijkstra's algorithm from the state with two empty containers. When a state with x units in A comes out of the heap, its total is the smallest possible one. For each state I remember the move that led to it, so I can print the list."

#### Intuition

[[a8-dijkstra|Dijkstra's algorithm]] visits the states in the order of their cheapest total. A **priority queue** (a heap) always gives the state with the smallest known total next.

Breadth-first search would visit the states by the number of moves. For Example 2, it finds the four moves with 8 units first and stops. The cheaper list has six moves.

```text
target 3 with the volumes 5 and 1

FILL A, MOVE A B, EMPTY B, MOVE A B           4 moves   5+1+1+1 = 8
FILL B, MOVE B A  (three times)               6 moves   6 * 1   = 6
```

The goal isn't one state, but every state with x units in A. That's no problem: the first one that comes out of the heap is the cheapest of them.

#### Algorithm

1. Number the states: `p * (b + 1) + q` for p units in A and q units in B.
2. Set the total of state 0 to 0, all others to infinity. Put state 0 into the heap.
3. Take the entry with the smallest total from the heap. Skip it if a cheaper total for this state is known.
4. If A holds x units, stop: this is the goal.
5. Compute the results and the amounts of the six moves. If a move gives a smaller total for its result, store the total, the state before and the move, and add an entry to the heap.
6. If the heap becomes empty, print -1. Otherwise follow the stored moves from the goal back to state 0, and print them in the right order.

#### Why it is correct

The lists of moves are exactly the paths that start at (0, 0), and the moved water is the length of the path. No length is negative. So Dijkstra's algorithm is allowed: when a state comes out of the heap with its current total, no cheaper way to it exists. Any other way would have to pass through a state that is still waiting, with a total that is at least as large.

The first goal state that comes out has the smallest total of all goal states, for the same reason.

**No move with the amount 0 is printed.** Such a move leads from a state to itself. The total would stay the same, and only a smaller total is stored.

If the heap runs empty, all reachable states were visited, and none has x units in A.

**The 30-second version to say to the interviewer:**

> "The future depends only on the two amounts, so I search over states. The cost of a move is the moved water, so it's a shortest path with weights, and I use Dijkstra. After each move, a container is empty or full. So there are at most 2(a + b) states, that's 4000. The first state with x units in A that leaves the heap is the best goal, and stored moves give the list."

#### Dry run

Example 1, `5 3 4`. An arrow means that a new or better total is stored.

| Taken from the heap | Total | New totals |
|---|---|---|
| (0, 0) | 0 | (5, 0) → 5, (0, 3) → 3 |
| (0, 3) | 3 | (5, 3) → 8, (3, 0) → 6 |
| (5, 0) | 5 | (2, 3) → 8 |
| (3, 0) | 6 | (3, 3) → 9 |
| (2, 3) | 8 | (2, 0) → 11 |
| (5, 3) | 8 | – |
| (3, 3) | 9 | (5, 1) → 11 |
| (2, 0) | 11 | (0, 2) → 13 |
| (5, 1) | 11 | (0, 1) → 16 |
| (0, 2) | 13 | (5, 2) → 18 |
| (0, 1) | 16 | (1, 0) → 17 |
| (1, 0) | 17 | (1, 3) → 20 |
| (5, 2) | 18 | (4, 3) → 19 |
| (4, 3) | 19 | A holds 4: stop |

Back from (4, 3), the states before are (5, 2), (0, 2), (2, 0), (2, 3), (5, 0), (0, 0). In the other direction, the moves are the six from Example 1.

#### Java code

```java title="Approach 2: Dijkstra's algorithm on the states (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static final String[] MOVES = {"FILL A", "FILL B", "EMPTY A", "EMPTY B", "MOVE A B", "MOVE B A"};
    static final int BITS = 20;                             // every state number is below 2^20

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken()), x = Integer.parseInt(st.nextToken());

        int width = b + 1, states = (a + 1) * width;        // state p * width + q: p units in A, q units in B
        int[] water = new int[states];                      // smallest known total for each state
        int[] from = new int[states];                       // the state before it
        byte[] by = new byte[states];                       // the move that led to it
        Arrays.fill(water, Integer.MAX_VALUE);
        water[0] = 0;
        PriorityQueue<Long> heap = new PriorityQueue<>();   // total in the high bits, state in the low bits
        heap.add(0L);
        int goal = -1;
        while (!heap.isEmpty()) {
            long entry = heap.poll();
            int state = (int) (entry & ((1 << BITS) - 1)), total = (int) (entry >> BITS);
            if (total > water[state]) continue;             // an old entry, a cheaper one came first
            int p = state / width, q = state % width;
            if (p == x) {
                goal = state;
                break;
            }
            int right = Math.min(p, b - q), left = Math.min(q, a - p);
            int[] nextP = {a, p, 0, p, p - right, p + left};
            int[] nextQ = {q, b, q, 0, q + right, q - left};
            int[] amount = {a - p, b - q, p, q, right, left};
            for (byte m = 0; m < 6; m++) {
                int next = nextP[m] * width + nextQ[m];
                if (total + amount[m] < water[next]) {
                    water[next] = total + amount[m];
                    from[next] = state;
                    by[next] = m;
                    heap.add((long) water[next] << BITS | next);
                }
            }
        }
        print(goal, goal < 0 ? -1 : water[goal], from, by);
    }

    static void print(int goal, int total, int[] from, byte[] by) {
        if (goal < 0) {
            System.out.println(-1);
            return;
        }
        int count = 0;
        for (int s = goal; s != 0; s = from[s]) count++;
        String[] list = new String[count];
        for (int s = goal, i = count - 1; s != 0; s = from[s]) list[i--] = MOVES[by[s]];
        System.out.println(count + " " + total + "\n" + String.join("\n", list));
    }
}
```

There are at most 1001 · 1001 = 1,002,001 state numbers, and 2^20 is 1,048,576. So a state fits into 20 bits, and the total goes into the bits above.

#### Time complexity

**O(a · b + S log S)**, where S ≤ 2(a + b) is the number of states that can be reached. The first part is for creating the arrays. Each reached state is expanded once and adds at most six entries to the heap. For the volumes 1000 and 999 and a target that can't be reached, 3,998 entries were taken from the heap (counted).

The program needed less than 0.1 seconds on my laptop with JDK 17, for the largest volumes too.

#### Space complexity

**O(a · b)** for the three arrays, about 9 MB for the largest volumes. A hash map with only the reached states would need O(a + b).

#### The bridge to the next approach

> "In my dry run, almost every state had only one new neighbour. The search looks like two single lines that grow from (5, 0) and (0, 3). If the graph consists only of such lines, I don't need a heap. I follow both lines and compare the two totals."

### Approach 3: Only two walks are possible

#### What I say out loud

> "Once the first container is filled, there is only one sensible way to go on. If I start with A, I keep pouring from A to B, refill A when it's empty, and empty B when it's full. If I start with B, I do the same in the other direction. I run both walks until A holds x units, and print the cheaper one."

#### Intuition

I call (0, 0), (a, 0), (0, b) and (a, b) the **corners**: both containers are empty or full. All other states have exactly one container that is empty or full.

For the volumes 5 and 3, the states without the corners (0, 0) and (5, 3) form a single line:

```text
FILL A -> (5,0) - (2,3) - (2,0) - (0,2) - (5,2) - (4,3) - (4,0)
             5       8      11      13      18      19       |
                                                             |
             3       6       9      11      16      17      20
FILL B -> (0,3) - (3,0) - (3,3) - (5,1) - (0,1) - (1,0) - (1,3)
```

The numbers are the totals, counted from the nearest beginning. The first walk goes along the upper row and then back along the lower one. The second walk does the opposite: after (1, 3) with 20, it reaches (4, 0) with 23.

Notice that the target 4 is met at (4, 3) by the first walk and at (4, 0) by the second one. The first one costs 19, the second one 23. No other list can be better.

#### Algorithm

1. **Walk 1** starts with `FILL A`. Then it repeats: if A is empty, `FILL A`. Otherwise, if B is full, `EMPTY B`. Otherwise `MOVE A B`.
2. **Walk 2** starts with `FILL B`. Then it repeats: if B is empty, `FILL B`. Otherwise, if A is full, `EMPTY A`. Otherwise `MOVE B A`.
3. Each walk stops when A holds x units, or when it arrives at the start of the other walk: (0, b) for walk 1, (a, 0) for walk 2.
4. Print the cheaper walk. If both fail, print -1.

The program runs each walk once to get the numbers, and the better one a second time to write the moves.

#### Why it is correct

**A best list contains no corner after its first move.** To have p units in A and q units in B, at least p + q units must have come from the tap. So a list that reaches (a, 0) costs at least a, and `FILL A` reaches it with exactly a. In the same way, `FILL B` is a cheapest way to (0, b). Now look at the last corner in a best list.

- If it's (0, 0), everything before it is useless.
- If it's (a, 0), the part before it can be replaced by `FILL A`. If it's (0, b), by `FILL B`.
- If it's (a, b), it can only be the end of the list, because all moves from there lead to other corners. Then x = a, and `FILL A` is cheaper.

So there's a best list that starts with one filling and then never meets a corner again.

**The first step after the filling is forced.** From (a, 0), the moves `EMPTY A` and `FILL B` lead to corners. Only `MOVE A B` is left. From (0, b), only `MOVE B A` is left.

**All further steps are forced too.** Let 0 < p < a and 0 < q < b. For each state that isn't a corner, these are the moves that don't directly lead to a corner and that move some water:

| State | Fill or empty | Pour |
|---|---|---|
| (p, 0) | `FILL B` to (p, b) | `MOVE A B` |
| (p, b) | `EMPTY B` to (p, 0) | `MOVE B A` |
| (0, q) | `FILL A` to (a, q) | `MOVE B A` |
| (a, q) | `EMPTY A` to (0, q) | `MOVE A B` |

There are two moves per state. One of them undoes the move by which I came. `FILL B` and `EMPTY B` undo each other between (p, 0) and (p, b), and the same holds for A. And a pour between two states of this kind is undone by the pour in the other direction: before it, one container was empty or full, and pouring back stops exactly there. Undoing means going back to an earlier state, which a best list never does.

So after a pour comes a filling or emptying, and after a filling or emptying comes a pour in the same direction as before. These are the two walks. If the pour leads to a corner, it's the start of the other walk, and the walk ends.

The total grows with each step. So the first moment with x units in A is the cheapest one of each walk.

**This also explains the counts of Approach 1.** A list without repeated states can leave a walk only by a jump to a corner. There are four corners, so there are few jumps. The number of lists grows only with the square of the length of the walks.

#### Dry run

Example 1, `5 3 4`. The state and the total after each move:

| Move number | Walk 1 | State | Total | Walk 2 | State | Total |
|---|---|---|---|---|---|---|
| 1 | FILL A | (5, 0) | 5 | FILL B | (0, 3) | 3 |
| 2 | MOVE A B | (2, 3) | 8 | MOVE B A | (3, 0) | 6 |
| 3 | EMPTY B | (2, 0) | 11 | FILL B | (3, 3) | 9 |
| 4 | MOVE A B | (0, 2) | 13 | MOVE B A | (5, 1) | 11 |
| 5 | FILL A | (5, 2) | 18 | EMPTY A | (0, 1) | 16 |
| 6 | MOVE A B | (4, 3) | 19 | MOVE B A | (1, 0) | 17 |
| 7 | | | | FILL B | (1, 3) | 20 |
| 8 | | | | MOVE B A | (4, 0) | 23 |

Walk 1 needs 6 moves and 19 units, walk 2 needs 8 moves and 23 units. It prints walk 1.

#### Java code

```java title="Approach 3: only two walks are possible"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken()), x = Integer.parseInt(st.nextToken());
        int[] fromA = pourAB(a, b, x, null), fromB = pourBA(a, b, x, null);
        if (fromA == null && fromB == null) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder();
        if (fromB == null || fromA != null && fromA[1] <= fromB[1]) {
            out.append(fromA[0]).append(' ').append(fromA[1]).append('\n');
            pourAB(a, b, x, out);
        } else {
            out.append(fromB[0]).append(' ').append(fromB[1]).append('\n');
            pourBA(a, b, x, out);
        }
        System.out.print(out);
    }

    /** Only fills A and only empties B. Returns {moves, water}, or null if A never holds x units. */
    static int[] pourAB(int a, int b, int x, StringBuilder out) {
        int p = a, q = 0, moves = 1, water = a;
        add(out, "FILL A");
        while (p != x) {
            if (p == 0 && q == b) return null;              // the other end of the walk
            if (p == 0) {
                p = a;
                water += a;
                add(out, "FILL A");
            } else if (q == b) {
                q = 0;
                water += b;
                add(out, "EMPTY B");
            } else {
                int amount = Math.min(p, b - q);
                p -= amount;
                q += amount;
                water += amount;
                add(out, "MOVE A B");
            }
            moves++;
        }
        return new int[] {moves, water};
    }

    /** Only fills B and only empties A. */
    static int[] pourBA(int a, int b, int x, StringBuilder out) {
        int p = 0, q = b, moves = 1, water = b;
        add(out, "FILL B");
        while (p != x) {
            if (p == a && q == 0) return null;
            if (q == 0) {
                q = b;
                water += b;
                add(out, "FILL B");
            } else if (p == a) {
                p = 0;
                water += a;
                add(out, "EMPTY A");
            } else {
                int amount = Math.min(q, a - p);
                p += amount;
                q -= amount;
                water += amount;
                add(out, "MOVE B A");
            }
            moves++;
        }
        return new int[] {moves, water};
    }

    static void add(StringBuilder out, String move) {
        if (out != null) out.append(move).append('\n');
    }
}
```

#### Time complexity

**O((a + b) / g)**, where g is the greatest common divisor of a and b. A walk visits each state of the line at most once, and all amounts are multiples of g. There are at most 2(a + b) / g states with an empty or full container and such amounts. For volumes up to 1000, that's at most about 4000 steps per walk.

#### Space complexity

**O(1)** for the walks, plus the text of the output.

## 5. Comparison table

S = number of states that can be reached, at most 2(a + b). g = greatest common divisor of a and b. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All lists | O((a + b)²) | O((a + b)²) | O(a · b) |
| 2. Dijkstra's algorithm | O(a · b + S log S) | O(a · b + S log S) | O(a · b) |
| 3. Two walks | O((a + b) / g) | O((a + b) / g) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All lists | Follows the statement | Up to 120 million calls; the bound isn't visible without Approach 3; deep recursion | To check the others on small volumes |
| 2. Dijkstra's algorithm | Standard method with a standard proof; works for other costs and more containers | Needs a numbering of the states and a way back | The answer in an interview |
| 3. Two walks | No heap, no arrays, very fast | The proof is special to this problem | If the volumes are large, or as a strong ending |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The interviewer can check it quickly: states, arrows, lengths, Dijkstra. There is no special argument that could have a gap.

**Is it optimal?** No. Approach 3 is faster, and its running time fits the length of the output: the best list can have almost 2000 moves for volumes up to 1000. For these limits, the difference can't be noticed.

**When another one is better in practice:** for volumes up to 10^6, the array for all pairs would be too large. Then use a hash map, or the two walks.

**Where to stop:** after Approach 2. If time is left, draw the line of states for 5 and 3 and explain the two walks.

## 7. Interview script: code it and test it

### What I say while coding

> "The state number is p times (b + 1) plus q. The factor is b + 1 and not b, because q can be b."

> "I compute the three numbers for all six moves in small arrays: new amount in A, new amount in B, and the moved water. The order of the six is the same as in the list of names."

> "For a pour from A to B, the amount is the smaller one of what A has and what fits into B."

> "I stop when a goal comes out of the heap, not when I first see one. At that moment, its total is final."

> "The way back gives the moves from the last to the first. I fill the array of names from the end."

### Testing out loud

**A normal case, Example 1:** the heap gives (0, 0), (0, 3), (5, 0), … and at the end (4, 3) with 19. It prints 6 moves. Correct.

**More moves, less water, `5 1 3`:** the goal (3, 0) has the total 6. It prints `6 6` and three times `FILL B`, `MOVE B A`. Correct.

**x = a, `3 5 3` and `6 4 6`:** the lists are only `FILL A`, with the totals 3 and 6. Correct.

**x > a, `1 1 2` and `3 5 4`:** no state has x units in A. The heap runs empty. It prints `-1`. Correct.

**An amount that can't be measured, `2 2 1`:** only the four corners are reached. It prints `-1`. Correct.

**a = b = x, `1 1 1`:** it prints `1 1` and `FILL A`. Correct.

**From B to A, `10 7 7`:** `FILL B` and `MOVE B A` cost 14. Walk 1 alone would need 30 moves and 189 units. Correct.

**Official tests:** all programs find the same totals as the eight stored CSES tests. A best list isn't always unique, so the test plays the printed moves and compares the total. I tested all a, b up to 13 and all x up to 14 like this, and random volumes up to 1000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What counts as cost, what is a goal |
| States | 5 min | Two numbers, at most 2(a + b) of them |
| Shortest path | 5 min | Weights, why not the number of moves |
| Code | 14 min | Six moves, heap, way back |
| Test | 5 min | `5 3 4`, `5 1 3`, `-1` |
| Two walks | 6 min | The line of states, the idea of the proof |
| Challenges and follow-ups | 5 min | Other costs, more containers |
| Reserve | 1 min | |

**Where the time should go:** into clean code for the six moves and the way back. The idea is found quickly, and the mistakes happen in the details.

**If you get stuck:**

1. Forget the total and print any list with a breadth-first search. The way back is the same.
2. Then replace the queue by a heap that is ordered by the total.
3. Write one method that plays a single move on paper. Test it with (5, 2) and `MOVE A B`: it must give (4, 3).

## 9. Interviewer challenges

### About the search

#### Why isn't breadth-first search enough?

**What they are testing:** whether you noticed that the arrows have different lengths.

**How to reason:** find a target where the list with the fewest moves isn't the cheapest one.

**What I say:** "Breadth-first search finds the fewest moves. For the volumes 5 and 1 and the target 3, that's four moves with 8 units. With six moves, only 6 units are moved. So I need Dijkstra, which orders the states by the total."

**Nuance:** even with the same number of moves, the totals can differ. For `2 3 1`, there are two lists with four moves, one with 8 units and one with 7.

#### How many states can really appear?

**What they are testing:** whether you can give a better bound than a times b.

**How to reason:** look at the end of each move.

**What I say:** "Filling and emptying make one container full or empty. A pour stops when one is empty or the other one is full. So each state lies on the border of the grid of all pairs. This border has 2(a + b) points. That's at most 4000 instead of a million."

**Nuance:** if a and b have a common divisor g, only multiples of g appear, so it's 2(a + b) / g. For 1000 and 999, all 3,998 points are reached.

#### How do you know before the search that there is no answer?

**What they are testing:** whether you know the number theory behind it.

**How to reason:** which amounts can be in A at all?

**What I say:** "A can hold exactly the multiples of the greatest common divisor of a and b, up to a. So the answer is -1 if x is larger than a or not divisible by it. I could check this first, but the search finds it out as well."

**Nuance:** [[cses-water-containers-queries|Water Containers Queries]] proves this rule. There, the volumes go up to 10^9, and a search is impossible.

### About the two walks

#### Couldn't a mix of both walks be cheaper than each one alone?

**What they are testing:** whether the proof of Approach 3 has a gap.

**How to reason:** what would a change of direction mean?

**What I say:** "Inside a walk, each state has only two useful moves, and one of them goes back to the state before. So changing the direction means repeating a state. The only other way to change is to go through a corner. But each corner is reached more cheaply by a single filling, or it isn't useful at all."

**Nuance:** the statement about the corners uses that the cost of a move is the amount of water. With other costs, this step of the proof must be checked again. Dijkstra's algorithm doesn't need it.

## 10. Follow-up questions the interviewer might ask

**"Find the list with the fewest moves."**
Use a breadth-first search on the same states, because each move now has the length 1. O(a · b + S) time, O(a · b) space.

**"There are three containers."**
A state has three amounts. After each move, at least one container is empty or full, so there are O(V²) states for volumes up to V. Dijkstra's algorithm works in the same way, with a hash map for the states. For V = 1000, that can be some million states. The two walks don't work any more.

**"Only water from the tap counts. Pouring and emptying are free."**
Set the length of these moves to 0. Dijkstra's algorithm allows the length 0. A move without water leads to the same state, so it's still never stored. Same time and space.

**"Many targets x for the same two containers."**
Run Dijkstra's algorithm once without stopping, and store the cheapest total for each amount in A. O(a · b + S log S) once, then O(1) per question for the total, and the length of the list for the moves.

**"The volumes go up to 10^9, and only the smallest total is asked."**
Each walk repeats a fixed pattern. The number of fillings until A holds x follows from a congruence, solved with the extended form of Euclid's algorithm. The total can then be computed by a formula. O(log(a + b)) time. The list itself would be far too long to print.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Minimizing the number of moves.** For `5 1 3`, this gives 4 moves with 8 units, and the best total is 6 (verified).
- **Trying only one direction.** With walk 1 alone, `10 7 7` gives 30 moves and 189 units instead of 2 moves and 14 units (verified).
- **Taking (x, 0) as the only goal.** In Example 1, the best goal is (4, 3).
- **Assuming that a filling always costs the full volume.** It costs only the missing part. For the best list this makes no difference, because a best list fills only empty containers. But the total of a list with other fillings would be wrong.

### Implementation mistakes

> [!MISTAKE] Numbering the states with p * b + q
> The amount q can be equal to b. Then (0, b) and (1, 0) get the same number, and the search mixes two different situations. For `5 1 3`, such a program prints three times `FILL B` and nothing else (verified). The factor must be b + 1.

- **Printing the moves in the order of the way back.** The way back starts at the goal. For Example 1, the first printed move would be `MOVE A B` with an empty container.
- **Printing moves without water.** They cost nothing. If equal totals are stored too, with `<=` instead of `<`, such a move leads from a state to itself again and again. My test with `5 3 4` ran until the memory was full (verified).
- **Forgetting that `-1` stands alone.** No second number and no moves follow.
- **Computing the new amount in B after A was changed.** For a pour, compute the amount first, then change both containers.

## 12. Pattern recognition

**The pattern:** a puzzle with few possible situations is a graph. The moves are arrows, and the cost of a move is the length. Equal lengths need breadth-first search, different lengths need Dijkstra's algorithm.

**Signals in the problem statement:**

- "Find a sequence of moves" from a start to a goal.
- The future depends only on a few small numbers.
- Each move has its own cost.
- Any best sequence is accepted.

**Related problems in this list:**

- [[cses-water-containers-queries|Water Containers Queries]]: the same containers; only yes or no, but with huge volumes.
- [[cses-shortest-routes-i|Shortest Routes I]]: Dijkstra's algorithm on a given graph.
- [[cses-flight-discount|Flight Discount]]: shortest paths where the state holds more than the place.
- [[nc-open-the-lock|Open the Lock]]: a puzzle as a graph, with equal costs.
- [[cses-swap-game|Swap Game]]: a search over the situations of a game.

**Takeaway:** write down what the future depends on. If there are few such states, a shortest path algorithm solves the puzzle.

## 13. 60-second revision card

**Key insight:** the state is (water in A, water in B). One container is always empty or full, so there are at most 2(a + b) states. The moved water is the length of an arrow.

**Invariant:** when a state leaves the heap for the first time, its total is the smallest possible one.

**Complexity:** O(a · b + S log S) time with S ≤ 2(a + b), O(a · b) space.

**Code skeleton:**

```java title="Water Containers Moves with Dijkstra's algorithm"
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    static final String[] MOVES = {"FILL A", "FILL B", "EMPTY A", "EMPTY B", "MOVE A B", "MOVE B A"};

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // three numbers only
        int a = in.nextInt(), b = in.nextInt(), x = in.nextInt(), width = b + 1, states = (a + 1) * width;
        int[] water = new int[states], from = new int[states], by = new int[states];
        Arrays.fill(water, Integer.MAX_VALUE);
        water[0] = 0;
        PriorityQueue<int[]> heap = new PriorityQueue<>((s, t) -> Integer.compare(s[0], t[0]));
        heap.add(new int[] {0, 0});                         // {total, state}
        while (!heap.isEmpty()) {
            int[] top = heap.poll();
            int state = top[1], p = state / width, q = state % width;
            if (top[0] > water[state]) continue;
            if (p == x) {
                StringBuilder list = new StringBuilder();
                int count = 0;
                for (int s = state; s != 0; s = from[s], count++) list.insert(0, "\n" + MOVES[by[s]]);
                System.out.println(count + " " + top[0] + list);
                return;
            }
            int right = Math.min(p, b - q), left = Math.min(q, a - p);
            int[][] next = {{a, q, a - p}, {p, b, b - q}, {0, q, p}, {p, 0, q},
                    {p - right, q + right, right}, {p + left, q - left, left}};
            for (int m = 0; m < 6; m++) {
                int to = next[m][0] * width + next[m][1], total = top[0] + next[m][2];
                if (total >= water[to]) continue;
                water[to] = total;
                from[to] = state;
                by[to] = m;
                heap.add(new int[] {total, to});
            }
        }
        System.out.println(-1);
    }
}
```

The skeleton reads three numbers, so a `Scanner` is fast enough. It builds the list by inserting at the front, which is fine for at most a few thousand moves.

**Main traps:**

- The smallest amount of water, not the fewest moves.
- State number with the factor b + 1.
- The goal is every state with x units in A.
- Print the moves from the first to the last.

**What to say in one breath:** "A state is the water in both containers. Every move ends with a container empty or full, so there are at most 4000 states. The six moves are arrows with the moved water as the length. Dijkstra from the empty state finds the cheapest state with x units in A, and I follow the stored moves back. If no such state is reached, I print minus one."
