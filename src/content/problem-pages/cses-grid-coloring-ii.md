---
problemId: cses-grid-coloring-ii
title: Grid Coloring II
source: cses
sourceUrl: https://cses.fi/problemset/task/3312
difficulty: hard
patterns: [additional, 2-sat, strongly-connected-components, implication-graph, grid]
relatedLessons: [a8-scc, a8-graph-representation, a8-graph-coloring, a6-dfs, a5-stack]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a grid with n rows and m columns. Each square holds one of the letters A, B, C. Replace every letter by a different one of these three letters. In the new grid, two squares that share a side must not hold the same letter. Print the new grid, or `IMPOSSIBLE` if there is none.

**Example 1** (the CSES example)

```text
Input     Output of my program
3 4
AAAA      BCBC
CCBB      ABCA
ABCA      BCAB
```

Every letter has changed, and no two neighbours are equal. The CSES page prints another valid grid.

**Example 2** (an extra example)

- Input: `2 3`, then the rows `AAC` and `CBB`
- Output: the rows `CBA` and `BAC`
- Why: this is the only solution. It would be natural to start with B in the first square, but that leads to a contradiction.

**Example 3** (an extra example)

- Input: `2 3`, then the rows `ABC` and `CBA`
- Output: `IMPOSSIBLE`
- Why: the two squares in the middle can only be A above C, or C above A. If A is above, the right column needs B in both squares. If C is above, the left column needs B in both squares.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 500.
- Each letter of the input is A, B or C.
- Any valid grid is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is an easier version with four letters, in which you can't get stuck. Here you can.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 2 on paper. Start with B in the first square and follow what is forced.
3. Write for each square the letters that are possible. How many are there?
4. Say a first solution, even if it only works for tiny grids.
5. Plan a program for 500 × 500 squares, and think about the depth of any recursion.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each square has exactly two possible letters. If a square takes the letter B, what does this mean for a neighbour that can take B or C? And for a neighbour that can take A or C?

> [!HINT] Hint 2: the kind of tool you need
> Make a node for each choice "square s takes letter x". Draw an arrow if one choice forces another one. A task with two options per item and rules between pairs is called 2-SAT. It can be solved with strongly connected components.

> [!HINT] Hint 3: almost the whole plan
> Two neighbours with a common possible letter x give two arrows: if one takes x, the other must take its other letter. Find the groups of nodes that can all reach each other. If both choices of a square are in one group, print IMPOSSIBLE. Otherwise number the groups along the arrows, and take for each square the choice with the later group. Use loops instead of recursion, since a chain can go through all squares.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives `CBA` and `BAC`
- [ ] Example 3 gives `IMPOSSIBLE`
- [ ] A single square and a single row work
- [ ] A grid of 500 × 500 equal letters doesn't crash my program
- [ ] I can explain why a forced choice works in both directions

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every square must get a new letter, and neighbours are the squares that share a side?

**Interviewer:** Yes, both.

**Me:** With three letters and the old one forbidden, each square has exactly two options. With four letters, I would fill the grid row by row and always find a free letter. Let me see if that works here, with Example 2.

```text
old       options per square     always the first letter that fits
A A C     B/C  B/C  A/B          B  C  A
C B B     A/B  A/C  A/C          A  ?
```

**Me:** The question mark can be A or C. On its left is A, and above is C. So I'm stuck, and I have to change something earlier.

**Interviewer:** What would you change?

**Me:** The first square seems to be the reason. If it is B, then its right neighbour must be C, and the square below must be A. These two then leave nothing for the square in the middle below. So the first square must be C. And from there, everything is forced: B, A, C, A, B.

**Interviewer:** So one choice can decide the whole grid.

**Me:** Yes. A choice in one square forces a neighbour only if they have a common option. Then the force runs on from square to square. I need to follow these chains, and for 250,000 squares I must not follow them again and again.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| Three letters, and the old one is forbidden | Exactly two options per square. This is what makes the task solvable. |
| n, m ≤ 500 | 250,000 squares and at most 499,000 pairs of neighbours. I need about linear time. |
| Any valid grid is accepted | I may follow the choice that is easiest to prove. |
| `IMPOSSIBLE` is a real case | Example 3 shows one. |
| Time limit 1 s | Fast input, and no repeated long walks. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only squares with a common side are neighbours | At most four rules per square. |
| Every square must change | A square that keeps its letter is never an option. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The rows contain only A, B and C, without blanks | The statement describes it that way. |

### Edge cases I will keep in mind

- A single square.
- A single row.
- A grid without a solution.
- All old letters equal: one long chain of forced choices.
- A grid where most first guesses are wrong.
- 500 × 500 squares.

## 4. Think out loud: from first idea to best solution

> "Two options per square give 2^(n·m) grids. That's hopeless, but one choice forces others. So I guess one square, follow the chain, and take the other option if there's a contradiction. That's right, but failed guesses can cost a long walk each time. Then I look at all chains together, as arrows in a graph."

I number the squares row by row from 0, so square s is in row s / m and column s % m. Each square has two choices: the number 2s means "s takes its first possible letter", and 2s + 1 means "s takes its second one". The other choice of v is then `v ^ 1`, because `^ 1` flips the last binary digit. In the text I write `4:C` for "square 4 takes C".

```text
squares of Example 2        old letters        options
0  1  2                     A  A  C            B/C  B/C  A/B
3  4  5                     C  B  B            A/B  A/C  A/C
```

### Approach 1: Try all choices (too slow)

#### What I say out loud

> "Each square has two options, so a grid is a row of yes or no. I count through all combinations and check each grid."

#### Intuition

The binary digits of a number say which option each square takes. Digit s belongs to square s. Counting from 0 to 2^(n·m) − 1 gives every combination once.

#### Algorithm

1. Store the two possible letters of each square.
2. For each number `choice`, build the grid: digit s selects the letter of square s.
3. If no square is equal to its left or upper neighbour, print the grid and stop.
4. If nothing fits, print `IMPOSSIBLE`.

#### Why it is correct

Each grid in which every letter changed is built exactly once. The check covers each pair of neighbours once. So the program finds a solution if there is one.

#### Dry run

Example 2. The digits are written with square 5 on the left and square 0 on the right.

| `choice` | Digits | Grid | First pair that is equal |
|---|---|---|---|
| 0 | 000000 | `BBA` / `AAA` | squares 0 and 1 |
| 1 | 000001 | `CBA` / `AAA` | squares 3 and 4 |
| 2 | 000010 | `BCA` / `AAA` | squares 3 and 4 |
| … | … | … | … |
| 40 | 101000 | `BBA` / `BAC` | squares 0 and 1 |
| 41 | 101001 | `CBA` / `BAC` | none: **print it** |

#### Java code

```java title="Approach 1: try all choices (only for small grids)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        String[] two = new String[n * m];                   // the two allowed letters of each square
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < m; c++) two[r * m + c] = "ABC".replace(row.substring(c, c + 1), "");
        }
        char[] grid = new char[n * m];
        for (long choice = 0; choice < 1L << (n * m); choice++) {
            for (int s = 0; s < n * m; s++) grid[s] = two[s].charAt((int) (choice >> s & 1));
            if (!isValid(grid, m)) continue;
            StringBuilder out = new StringBuilder();
            for (int r = 0; r < n; r++) out.append(grid, r * m, m).append('\n');
            System.out.print(out);
            return;
        }
        System.out.println("IMPOSSIBLE");
    }

    static boolean isValid(char[] grid, int m) {
        for (int s = 0; s < grid.length; s++) {
            if (s % m > 0 && grid[s] == grid[s - 1]) return false;
            if (s >= m && grid[s] == grid[s - m]) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(2^(n·m) · n·m)** in the worst case. A grid with 5 × 5 squares has 33.5 million combinations. For 10 × 10 there are more than 10^30.

#### Space complexity

**O(n · m)** for the options and the grid.

#### The bridge to the next approach

> "Half of all combinations contain `0:B`, and all of them fail. When I did it by hand, I saw this after three steps, because each choice forced the next one. So I should follow the forced choices, and not fill in everything first."

### Approach 2: Guess a square and follow what is forced (too slow in the worst case)

#### What I say out loud

> "I take a square that is still open and try its first option. If a neighbour could take the same letter, it must take its other one. I follow this until nothing new is forced. If I meet a square that already has the wrong letter, I take everything back and try the second option. If both fail, it's impossible."

#### Intuition

When does a choice force a neighbour? Only if the two squares have a common option.

```text
square s takes B

neighbour with the options B/C       can't take B       -> takes C
neighbour with the options A/C       B is no option     -> still free
```

So the choices form chains. This is the same idea as in [[cses-giant-pizza|Giant Pizza]], where a wish that fails forces the other wish of the same person.

#### Algorithm

1. Go through the squares and skip those that are decided.
2. `decide(v)`: mark the choice v and put it into a queue. For each choice in the queue, look at the four neighbours. `forced` returns the choice that must follow, or −1.
3. If the forced choice w is new, mark it and put it into the queue. If the other choice of that square is marked, there is a contradiction. Then remove all marks of this call and return false.
4. Try both options of the square. If both fail, print `IMPOSSIBLE`.

#### Why it is correct

**A failed guess is really wrong.** Everything in the queue is a consequence of the guess. Can a contradiction come from an earlier guess instead? Suppose that v is new, and it forces w, but the other choice of that square, `not w`, was made earlier. The rule works in both directions: both squares can't have the same letter. So `not w` had already forced `not v` at that time, and the square of v would not be open.

**A successful guess never has to be taken back.** When a guess is finished, every neighbour that it restricts is decided too. So an open square next to a decided one has no conflict with it, whichever option it takes. The open squares only have rules among themselves, and these are the same as at the start. If the grid has a solution, I can use it for the open squares.

**If both options fail**, the square has no possible letter.

#### Dry run

Example 2.

| Choice from the queue | Neighbour | What happens | Queue |
|---|---|---|---|
| guess `0:B` | | mark it | `0:B` |
| `0:B` | square 1 | force `1:C` | `0:B 1:C` |
| `0:B` | square 3 | force `3:A` | `0:B 1:C 3:A` |
| `1:C` | square 4 | force `4:A` | `0:B 1:C 3:A 4:A` |
| `3:A` | square 4 | needs `4:C`, but `4:A` is marked: **contradiction** | all taken back |
| guess `0:C` | | mark it | `0:C` |
| `0:C` | square 1 | force `1:B` | `0:C 1:B` |
| `1:B` | square 2 | force `2:A` | `0:C 1:B 2:A` |
| `2:A` | square 5 | force `5:C` | `0:C 1:B 2:A 5:C` |
| `5:C` | square 4 | force `4:A` | `0:C 1:B 2:A 5:C 4:A` |
| `4:A` | square 3 | force `3:B` | `0:C 1:B 2:A 5:C 4:A 3:B` |

The remaining looks only find choices that are marked already. The program prints `CBA` and `BAC`.

#### Java code

```java title="Approach 2: guess a square and follow what is forced"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static String[] two;                                    // the two allowed letters of each square
    static boolean[] yes;                                   // yes[2s + i]: square s takes its letter number i
    static int[] queue;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        m = Integer.parseInt(st.nextToken());
        String[] others = {"BC", "AC", "AB"};
        two = new String[n * m];
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < m; c++) two[r * m + c] = others[row.charAt(c) - 'A'];
        }
        yes = new boolean[2 * n * m];
        queue = new int[n * m];
        for (int s = 0; s < n * m; s++) {
            if (yes[2 * s] || yes[2 * s + 1]) continue;     // decided by an earlier square
            if (!decide(2 * s) && !decide(2 * s + 1)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n * m; s++) {
            out.append(two[s].charAt(yes[2 * s] ? 0 : 1));
            if (s % m == m - 1) out.append('\n');
        }
        System.out.print(out);
    }

    /** Makes choice v, and all choices that it forces. Takes everything back and returns false if that fails. */
    static boolean decide(int v) {
        int size = 0;
        yes[v] = true;
        queue[size++] = v;
        for (int i = 0; i < size; i++) {
            for (int d = 0; d < 4; d++) {
                int w = forced(queue[i], d);
                if (w < 0 || yes[w]) continue;
                if (yes[w ^ 1]) {                           // that square already has the same letter
                    while (size > 0) yes[queue[--size]] = false;
                    return false;
                }
                yes[w] = true;
                queue[size++] = w;
            }
        }
        return true;
    }

    /** The choice that v forces on its neighbour in direction d, or -1 if it forces nothing there. */
    static int forced(int v, int d) {
        int s = v / 2, r = s / m, c = s % m, t;
        if (d == 0 && r > 0) t = s - m;
        else if (d == 1 && c > 0) t = s - 1;
        else if (d == 2 && c < m - 1) t = s + 1;
        else if (d == 3 && r < n - 1) t = s + m;
        else return -1;                                     // outside the grid
        int same = two[t].indexOf(two[s].charAt(v % 2));    // the neighbour can't take this letter
        return same < 0 ? -1 : 2 * t + 1 - same;
    }
}
```

#### Time complexity

**O((n·m)²)** in the worst case. One guess looks at each square at most once, but there are up to 2 · n · m guesses.

A successful guess is cheap in total, because its squares are finished. The danger is a guess that fails late. Such grids exist. Take diagonal stripes of C, B, A, and change one letter near the lower right corner:

```text
C B A C
B A C B
A C B B      <- without the change, the last letter would be an A
C B A C
```

In such a grid, one of the two options of a square forces all squares to the right and below. The contradiction comes only at the corner. I counted the choices that were taken from the queue:

| Size | Steps |
|---|---|
| 60 × 60 | 2,229,918 |
| 120 × 120 | 35,127,438 |
| 240 × 240 | 557,533,278 |

Twice the side length means about 16 times the work. For 500 × 500, that would be about 10^10 steps, far too many for one second.

#### Space complexity

**O(n · m)** for the marks, the queue and the options.

#### The bridge to the next approach

> "The failed walks go through the same squares again and again. The rule 'this choice forces that one' never changes. It doesn't depend on my guesses. So it's a fixed graph with 500,000 nodes. I want to know for all nodes at once whether a choice leads to its own opposite. Strongly connected components answer this in one go."

### Approach 3: Components of the forced choices (recommended)

#### What I say out loud

> "Each choice is a node, and each forced choice is an arrow. If the two choices of a square can reach each other, it's impossible. Otherwise I number the strongly connected components along the arrows. For each square I take the choice with the larger number. I don't store the arrows, because I can compute them from the grid."

#### Intuition

A **strongly connected component** is a largest group of nodes that can all reach each other. The choices in one component are taken together or not at all. The page [[cses-planets-and-kingdoms|Planets and Kingdoms]] shows how to find components with two passes, and the lesson [[a8-scc|Strongly connected components]] explains the idea. The task type is called **2-SAT**: two options per item, and rules about pairs. [[cses-giant-pizza|Giant Pizza]] introduces it.

Here is the complete graph for Example 2:

```mermaid title="All forced choices of Example 2"
flowchart LR
    subgraph G1["component 1"]
        B0["0:B"] --> A3["3:A"]
        A3 --> C4["4:C"]
        C4 <--> A5["5:A"]
        A5 --> B2["2:B"]
        B2 --> C1["1:C"]
        C1 <--> B0
    end
    subgraph G2["component 2"]
        C0["0:C"] <--> B1["1:B"]
        B1 --> A2["2:A"]
        A2 --> C5["5:C"]
        C5 <--> A4["4:A"]
        A4 --> B3["3:B"]
        B3 --> C0
    end
    C1 --> A4
    C4 --> B1
```

Notice three things.

- Component 2 contains the opposite of every choice in component 1. The graph is its own mirror image: an arrow v → w has the partner `not w` → `not v`.
- Arrows lead from component 1 to component 2, and never back.
- So component 1 is a trap. If I take one of its choices, all others follow, and then also those of component 2. That's a contradiction. Component 2 forces nothing outside. The later component is the safe one.

**The two passes.** Pass 1 follows the arrows as deep as possible and writes down each node when it's finished. Pass 2 takes the nodes in the opposite order and searches against the arrows. For that I need the arrows that end in a node q. The mirror gives them for free: if `not q` forces w, then `not w` forces q.

```text
wanted      which choice forces 1:C ?
known       the opposite, 1:B, forces 0:C and 2:A
mirrored    0:B forces 1:C, and 2:B forces 1:C
```

#### Algorithm

1. Read the grid and store the two possible letters of each square.
2. `finishOrder`: from each new node, walk along the arrows. `path` is the way from the start to the current node, and `tried[v]` is the number of directions that v has tried. When all four are tried, append v to `order` and go back one step.
3. `findGroups`: take the nodes from the end of `order`. Each node without a group starts a new group. Search against the arrows, and give all new nodes the same number.
4. If both choices of a square have the same number, print `IMPOSSIBLE`.
5. Otherwise give each square the letter whose choice has the larger number.

#### Why it is correct

**The arrows describe the rules exactly.** Two neighbours s and t break a rule only if both take the same letter x. That's possible only if x is an option for both. The arrows say: if s takes x, then t takes its other letter, and the reverse. So a selection of one choice per square is valid exactly if no arrow leads from a chosen node to one that is not chosen.

**Same component means impossible.** Then each of the two choices forces the other one. So neither can be taken.

**Otherwise the selection is valid.** Let g(v) be the number of the component of v. An arrow never leads to a smaller number. Let v be chosen, and let v → w be an arrow.

```text
g(not w)  <=  g(not v)  <  g(v)  <=  g(w)
          mirrored     v is     v -> w
          arrow        chosen
```

So g(w) is larger than g(not w), and w is chosen too. No arrow is broken.

**The 30-second version to say to the interviewer:**

> "Each square has two possible letters. If two neighbours share a possible letter, then taking it on one side forces the other option on the other side. These are arrows between choices, and each has a mirrored partner. If both choices of a square are in one component, it's impossible. Otherwise I take the choice whose component comes later. If a chosen v forces w, then w comes even later, and by the mirrored arrow, not-w comes even earlier. So w is chosen as well."

#### Dry run

Example 2, pass 1. It starts at node 0, which is `0:B`.

| Step | `path` after it | Finished |
|---|---|---|
| `0:B` → `1:C` → `4:A` → `3:B` → `0:C` → `1:B` → `2:A` → `5:C` | 8 nodes | |
| `5:C` → `4:A` is already seen, nothing left | `0:B 1:C 4:A 3:B 0:C 1:B 2:A` | `5:C` |
| nothing new from `2:A`, `1:B`, `0:C`, `3:B`, `4:A`, `1:C` | `0:B` | these six, in this order |
| `0:B` → `3:A` → `4:C` → `5:A` → `2:B` | `0:B 3:A 4:C 5:A 2:B` | |
| `2:B` → `1:C` is already seen | empty at the end | `2:B`, `5:A`, `4:C`, `3:A`, `0:B` |

Pass 2 reads this order from the end.

| Start node | Found against the arrows, in this order | Group |
|---|---|---|
| `0:B` | `1:C`, `2:B`, `5:A`, `4:C`, `3:A` | 1 |
| `3:A`, `4:C`, `5:A`, `2:B`, `1:C` | have a group already | |
| `4:A` | `5:C`, `2:A`, `1:B`, `0:C`, `3:B` | 2 |
| `3:B`, `0:C`, `1:B`, `2:A`, `5:C` | have a group already | |

All choices in group 2 are taken: `0:C 1:B 2:A 3:B 4:A 5:C`. That is `CBA` and `BAC`.

#### Java code

```java title="Approach 3: components of the forced choices (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static String[] two;                                    // the two allowed letters of each square

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        m = Integer.parseInt(st.nextToken());
        String[] others = {"BC", "AC", "AB"};
        two = new String[n * m];
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < m; c++) two[r * m + c] = others[row.charAt(c) - 'A'];
        }
        int[] group = findGroups(2 * n * m);
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n * m; s++) {
            if (group[2 * s] == group[2 * s + 1]) {         // each of the two choices forces the other
                System.out.println("IMPOSSIBLE");
                return;
            }
            out.append(two[s].charAt(group[2 * s] > group[2 * s + 1] ? 0 : 1));
            if (s % m == m - 1) out.append('\n');
        }
        System.out.print(out);
    }

    /** Numbers the strongly connected components 1, 2, ... so that no arrow leads to a smaller number. */
    static int[] findGroups(int nodes) {
        int[] order = finishOrder(nodes), group = new int[nodes], queue = new int[nodes];
        int groups = 0, size = 0;
        for (int k = nodes - 1; k >= 0; k--) {              // the node that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int d = 0; d < 4; d++) {
                    int w = forced(queue[i] ^ 1, d);
                    if (w < 0 || group[w ^ 1] != 0) continue;
                    group[w ^ 1] = groups;                  // the arrow w ^ 1 -> queue[i] exists
                    queue[size++] = w ^ 1;
                }
            }
        }
        return group;
    }

    /** Follows the arrows as deep as possible. Lists the nodes in the order in which they are finished. */
    static int[] finishOrder(int nodes) {
        byte[] tried = new byte[nodes];                     // how many directions of v were tried
        boolean[] seen = new boolean[nodes];
        int[] path = new int[nodes], order = new int[nodes];
        int finished = 0;
        for (int start = 0; start < nodes; start++) {
            if (seen[start]) continue;
            int size = 0;
            seen[start] = true;
            path[size++] = start;
            while (size > 0) {
                int v = path[size - 1];
                if (tried[v] == 4) {                        // nothing left to try: v is finished
                    order[finished++] = v;
                    size--;
                    continue;
                }
                int w = forced(v, tried[v]++);
                if (w >= 0 && !seen[w]) {
                    seen[w] = true;
                    path[size++] = w;
                }
            }
        }
        return order;
    }

    /** The choice that v forces on its neighbour in direction d, or -1 if it forces nothing there. */
    static int forced(int v, int d) {
        int s = v / 2, r = s / m, c = s % m, t;
        if (d == 0 && r > 0) t = s - m;
        else if (d == 1 && c > 0) t = s - 1;
        else if (d == 2 && c < m - 1) t = s + 1;
        else if (d == 3 && r < n - 1) t = s + m;
        else return -1;                                     // outside the grid
        int same = two[t].indexOf(two[s].charAt(v % 2));    // the neighbour can't take this letter
        return same < 0 ? -1 : 2 * t + 1 - same;
    }
}
```

#### Time complexity

**O(n · m).** There are 2 · n · m nodes, and `forced` is called for four directions per node in each pass. For 500 × 500 that is 500,000 nodes and 4 million calls in total. At a rough 10^8 simple steps per second, this is well below one second. On my laptop the whole program took about 0.1 seconds for the striped grid of this size.

The number of arrows is at most 1,996,000: 499,000 pairs of neighbours with at most two common letters, and two arrows for each.

#### Space complexity

**O(n · m).** The arrays `order`, `group`, `queue` and `path` have 500,000 `int` values each, together 8 MB. `tried` and `seen` add 1 MB. The arrows are not stored.

The array `path` replaces the recursion. That is necessary: for a grid of 500 × 500 equal letters, the path became 250,000 nodes long.

#### The bridge to the next approach

> "This is linear, and I'd hand it in. But look again at Approach 2. Its only problem was a failed guess that costs a lot. What if I never spend much more on a failed guess than on the good one?"

### Alternative: Two guesses side by side

#### What I say out loud

> "I try both options of a square at the same time, one step each in turns. As soon as one of them is finished without a contradiction, I keep it and forget the other. So a wrong guess can't cost more than the right one."

#### Intuition

Approach 2 waits for a long failure before it tries the second option. If both run in turns, the shorter one decides.

```text
square 0 of Example 2

round 1      0:B forces 1:C and 3:A         0:C forces 1:B
round 2      1:C forces 4:A                 1:B forces 2:A
round 3      3:A needs 4:C: failed          2:A forces 5:C
then                                        5:C, 4:A, 3:B: finished
```

Notice that the right guess goes on alone after the failure. All its squares are then fixed for good.

#### Algorithm

1. For each square that isn't fixed, start two guesses with their own marks and queues.
2. While both are running, let each of them follow one choice.
3. If one has failed, run the other one to its end. If both failed, print `IMPOSSIBLE`.
4. Keep the guess that is finished, and mark its choices as fixed.

#### Why it is correct

It makes the same decisions as Approach 2: a failed guess is really wrong, and a finished one can be kept. Only the order of the work is different. If the first one to finish has no contradiction, it doesn't matter whether the other one would have failed later.

#### Dry run

Example 2, square 0.

| Round | Guess `0:B` | Guess `0:C` |
|---|---|---|
| 1 | `0:B` forces `1:C`, `3:A` | `0:C` forces `1:B` |
| 2 | `1:C` forces `4:A` | `1:B` forces `2:A` |
| 3 | `3:A` needs `4:C`: contradiction | `2:A` forces `5:C` |
| 4 to 6 | failed | `5:C` forces `4:A`, `4:A` forces `3:B`, `3:B` nothing new |

The second guess is kept. It has fixed all six squares, so no other guess is needed. That's 9 steps in total.

#### Java code

```java title="Alternative: two guesses side by side"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, m;
    static String[] two;                                    // the two allowed letters of each square
    static boolean[] fixed;                                 // fixed[v]: choice v is made for good

    /** One guess and the choices that follow from it. */
    static class Guess {
        final boolean[] yes = new boolean[2 * n * m];
        final int[] queue = new int[n * m];
        int size, at;                                       // queue[at] is the next choice to follow
        boolean failed;

        void start(int v) {
            while (size > 0) yes[queue[--size]] = false;    // forget the guess before
            at = 0;
            failed = false;
            yes[v] = true;
            queue[size++] = v;
        }

        boolean running() {
            return !failed && at < size;
        }

        /** Follows one choice to its four neighbours. */
        void step() {
            int v = queue[at++];
            for (int d = 0; d < 4; d++) {
                int w = forced(v, d);
                if (w < 0 || fixed[w] || yes[w]) continue;
                if (yes[w ^ 1]) {
                    failed = true;
                    return;
                }
                yes[w] = true;
                queue[size++] = w;
            }
        }
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        m = Integer.parseInt(st.nextToken());
        String[] others = {"BC", "AC", "AB"};
        two = new String[n * m];
        for (int r = 0; r < n; r++) {
            String row = in.readLine().trim();
            for (int c = 0; c < m; c++) two[r * m + c] = others[row.charAt(c) - 'A'];
        }
        fixed = new boolean[2 * n * m];
        Guess a = new Guess(), b = new Guess();
        for (int s = 0; s < n * m; s++) {
            if (fixed[2 * s] || fixed[2 * s + 1]) continue;
            a.start(2 * s);
            b.start(2 * s + 1);
            while (a.running() && b.running()) {            // one step each, in turns
                a.step();
                b.step();
            }
            while (a.failed && b.running()) b.step();       // only one guess is left: finish it
            while (b.failed && a.running()) a.step();
            if (a.failed && b.failed) {
                System.out.println("IMPOSSIBLE");
                return;
            }
            Guess good = a.failed || !b.failed && b.at == b.size && a.at < a.size ? b : a;
            for (int i = 0; i < good.size; i++) fixed[good.queue[i]] = true;
        }
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n * m; s++) {
            out.append(two[s].charAt(fixed[2 * s] ? 0 : 1));
            if (s % m == m - 1) out.append('\n');
        }
        System.out.print(out);
    }

    /** The choice that v forces on its neighbour in direction d, or -1 if it forces nothing there. */
    static int forced(int v, int d) {
        int s = v / 2, r = s / m, c = s % m, t;
        if (d == 0 && r > 0) t = s - m;
        else if (d == 1 && c > 0) t = s - 1;
        else if (d == 2 && c < m - 1) t = s + 1;
        else if (d == 3 && r < n - 1) t = s + m;
        else return -1;                                     // outside the grid
        int same = two[t].indexOf(two[s].charAt(v % 2));    // the neighbour can't take this letter
        return same < 0 ? -1 : 2 * t + 1 - same;
    }
}
```

#### Time complexity

**O(n · m).** If the kept guess has g choices, both guesses together take at most 2g steps. The kept guesses fix different squares, so all g together are at most n · m. Only the last square of an impossible grid can have two failed guesses, with at most n · m steps each. For the striped grid of 500 × 500, I counted 499,503 steps, where Approach 2 needs about 10^10.

#### Space complexity

**O(n · m)**, about 3.5 MB for the marks and queues at the largest size. That is less than in Approach 3.

## 5. Comparison table

N = n · m is the number of squares. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all choices | up to O(2^N · N) | O(2^N · N) | O(N) |
| 2. Guess and follow | O(N) if few guesses fail late | O(N²) | O(N) |
| 3. Components | O(N) | O(N) | O(N) |
| Alternative: two guesses side by side | O(N) | O(N) | O(N) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all choices | Shows the rules | Only up to about 20 squares | To test the others |
| 2. Guess and follow | Short, natural | Bad grids need 10^10 steps | As a step on the way |
| 3. Components | Known method, one proof for all 2-SAT tasks | Two passes with a hand-made stack | The answer in an interview |
| Alternative: two guesses side by side | No components, little memory | The time bound needs an argument that few people know | If you don't remember the components |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the word 2-SAT early, and then show the two arrows for a pair of neighbours. After that, the rest is a known method.

**Is it optimal?** Yes, up to a constant factor. In the worst case each letter must be read, so Ω(n · m) is a lower bound.

**When another one is better in practice:** the alternative is as fast and needs less memory. If you can explain why a failed guess is never expensive, it's a very good answer too.

**Where to stop:** after Approach 3. Mention the alternative in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the two letters of each square as a string, `BC`, `AC` or `AB`. A choice is 2s plus the index of the letter."

> "`forced(v, d)` is the heart. It finds the neighbour, looks for the letter of v among the neighbour's options, and returns the other option. If the letter isn't there, nothing is forced."

> "I check the borders before I compute the neighbour. In the last column, s + 1 would be the first square of the next row."

> "I don't build lists of arrows. Four calls of `forced` give all arrows that leave a node. For the arrows that enter a node, I ask its opposite and flip the result."

> "The first pass uses an array as a stack. With recursion, a grid with equal letters would go 250,000 levels deep."

### Testing out loud

**A normal case, Example 2:** two groups with six choices each. The later group gives `CBA` and `BAC`. Correct.

**A single square, `B`:** no arrows. The two choices are two groups. The program takes A. Correct.

**A single row, `AAAAA`:** each choice forces both neighbours, so there are two groups. It prints `BCBCB`. Correct.

**No solution, Example 3:** all 12 choices are in one group. For square 0, both numbers are 1, so it prints `IMPOSSIBLE`. Correct.

**All letters equal, 3 × 3 with A:** two groups, and the output is a chessboard: `BCB`, `CBC`, `BCB`. Correct.

**A grid where most first guesses are wrong, the 4 × 4 stripes from Approach 2:** there are 28 groups for 32 choices. It prints `BACB`, `ACBA`, `CBAC`, `BABA`. The old rows were `CBAC`, `BACB`, `ACBB`, `CBAC`. Every letter changed, and no neighbours are equal. Correct.

**500 × 500:** my tests include a grid with a hidden random solution, a grid of equal letters, and the stripes.

**Official tests:** Approaches 2 and 3 and the alternative give right answers for the four CSES tests stored with this site. The largest of them has 20 × 20 squares. In my own tests, I compared all programs with a separate method on all grids with up to 6 squares and on random ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Two options per square, impossible cases |
| By hand | 5 min | Example 2, chains of forced letters |
| Guess and follow | 5 min | Why a good guess can be kept, why bad ones are slow |
| Graph | 7 min | Choices as nodes, two arrows, the mirror |
| Code | 13 min | `forced`, two passes |
| Test | 4 min | One square, no solution |
| Challenges and follow-ups | 7 min | Proof of the selection, stack depth |
| Reserve | 1 min | |

**Where the time should go:** into `forced` and its meaning. If this function is right, the rest is the same for every 2-SAT task.

**If you get stuck:**

1. Solve a single row first. There, you can go from left to right with two states.
2. If the components don't come back to you, write Approach 2. Then add the idea of two guesses in turns.
3. If you mix up which component to take, look at a square with an arrow from one choice to the other. The first one is impossible, so the later one must be taken.

## 9. Interviewer challenges

### About the model

#### Isn't this graph coloring? Why do you call it 2-SAT?

**What they are testing:** whether you see which fact makes the task easy.

**How to reason:** count the options of each square.

**What I say:** "Coloring a graph with three colors is a hard problem in general. Here the old letter removes one option, so each square has only two. Then a rule between two squares has the form 'not both x', which means: if one takes x, the other takes its other option. Rules about two yes-or-no choices are 2-SAT, and that's solvable in linear time."

**Nuance:** if some squares had all three options, this model would no longer fit.

#### What is the mirrored arrow, and why do you need it?

**What they are testing:** whether you understand the proof and the second pass.

**How to reason:** read the rule from the other side.

**What I say:** "'If s takes x, then t takes y' means that s and t can't both have x. Read from t: if t takes x, then s takes its other option. So each arrow has a partner between the opposite choices. I need it twice. In the proof, it shows that the opposite of a forced choice comes earlier. In the code, it gives me the arrows that enter a node without storing them."

**Nuance:** both arrows are necessary. If a square forces only its right and lower neighbours, Approach 2 prints `IMPOSSIBLE` for `ABA` above `ABC`, although there is a solution (verified).

### About the implementation

#### Can you use a recursive depth-first search?

**What they are testing:** whether you think of the largest input.

**How to reason:** how long can a chain of forced choices be?

**What I say:** "Not safely. If all old letters are equal, each choice forces all neighbours, and the search runs through the whole grid in one path. For 500 × 500 that's 250,000 levels. With Java's default stack, my recursive version already failed for 200 × 200."

**Nuance:** a thread with a very large stack can work, but the limit depends on the machine. An array is safe.

## 10. Follow-up questions the interviewer might ask

**"What if there are four letters, A to D?"**
Then there is always a solution. White squares of a chessboard take A or B, black ones C or D. O(n · m) time and O(m) space. This is [[cses-grid-coloring-i|Grid Coloring I]].

**"Some squares already have a fixed new letter."**
Fixing the choice v is one more arrow: from `not v` to v. If `not v` is taken, v must be taken too. Everything else stays the same, with O(n · m) time and space.

**"How many solutions are there, if the grid has at most 10 columns?"**
Go through the squares in reading order. Remember for the last m squares which option they took, and count the ways for each state. O(n · m · 2^m) time and O(2^m) space.

**"It's not a grid but any graph, and each node has a list of two colors."**
The model is the same: two arrows for each common color of an edge. O(V + E) time and space for V nodes and E edges.

**"What if a square may also keep its old letter?"**
Then it has three options, and this isn't 2-SAT any more. Without other rules, a chessboard of two letters solves the grid at once, in O(n · m) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Filling row by row without going back.** In Example 2, this gives B, C, A, A, and then the fifth square has no letter left. With four letters it works, with three it doesn't.
- **Believing that a failed guess means IMPOSSIBLE.** The other option must be tried. In Example 2 the first guess fails, but there is a solution.
- **Following only one of the two directions.** If s forces t, then t forces s for the same letter.
- **Judging Approach 2 by random grids.** Its bad case has a special shape. In five random grids of 500 × 500 that I tried, it found the final contradiction after at most 41 steps.

### Implementation mistakes

> [!MISTAKE] Taking the earlier component
> With `<` instead of `>`, Example 2 prints `BCB` and `ACA` (verified). There are two C above each other in the middle column.

- **Not taking back the marks after a failed guess.** Then the second option fails too, and Example 2 gives `IMPOSSIBLE` (verified).
- **Searching along the arrows in pass 2.** With `forced(queue[i], d)` and without flipping, groups grow into later components. Example 2 gives `IMPOSSIBLE` (verified).
- **Leaving out the check for equal groups.** For Example 3, the program prints `CCB` and `BCC`, with two C side by side (verified).
- **Recursion for the first pass.** With the default settings on my laptop, a recursive version worked for 150 × 150 equal letters and ended with a `StackOverflowError` for 200 × 200 (verified).
- **Forgetting the end of a row.** Square s + 1 is a neighbour only if s isn't in the last column.

## 12. Pattern recognition

**The pattern:** two options per item, and rules that forbid pairs of options. Each rule gives two arrows, and strongly connected components decide everything.

**Signals in the problem statement:**

- After removing what is forbidden, each item has exactly two options.
- The rules are about two items at a time.
- One choice sets off a chain of forced choices.
- The output is one valid assignment or IMPOSSIBLE.

**Related problems in this list:**

- [[cses-giant-pizza|Giant Pizza]]: the standard 2-SAT task, with the full proof.
- [[cses-grid-coloring-i|Grid Coloring I]]: four letters, always solvable.
- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: how to find strongly connected components.
- [[cses-building-teams|Building Teams]]: two options per node, where every choice forces all neighbours.
- [[cses-graph-coloring|Graph Coloring]]: the fewest colors, only possible for small graphs.

**Takeaway:** count the options that are left for each item. Two options and rules about pairs mean 2-SAT, and that's linear.

## 13. 60-second revision card

**Key insight:** each square has two possible letters. A common letter of two neighbours gives two mirrored arrows between their choices.

**Invariant:** if a choice is taken, everything it forces is taken too.

**Complexity:** O(n · m) time and space.

**Code skeleton:**

```java title="Grid Coloring II with components"
import java.util.Scanner;

public class Main {
    static int n, m;
    static String[] two;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        n = in.nextInt();
        m = in.nextInt();
        two = new String[n * m];
        for (int r = 0; r < n; r++) {
            String row = in.next();
            for (int c = 0; c < m; c++) two[r * m + c] = "ABC".replace("" + row.charAt(c), "");
        }
        int nodes = 2 * n * m, finished = 0, groups = 0;
        int[] order = new int[nodes], stack = new int[nodes], tried = new int[nodes], group = new int[nodes];
        for (int s = 0; s < nodes; s++) {                   // pass 1: along the arrows
            if (tried[s] > 0) continue;
            int size = 0;
            stack[size++] = s;
            while (size > 0) {
                int v = stack[size - 1];
                if (tried[v] == 4) {
                    order[finished++] = v;
                    size--;
                } else {
                    int w = forced(v, tried[v]++);
                    if (w >= 0 && tried[w] == 0) stack[size++] = w;
                }
            }
        }
        for (int k = nodes - 1; k >= 0; k--) {              // pass 2: against the arrows
            if (group[order[k]] > 0) continue;
            int size = 0;
            group[order[k]] = ++groups;
            stack[size++] = order[k];
            while (size > 0) {
                int v = stack[--size];
                for (int d = 0; d < 4; d++) {
                    int w = forced(v ^ 1, d);
                    if (w < 0 || group[w ^ 1] > 0) continue;
                    group[w ^ 1] = groups;
                    stack[size++] = w ^ 1;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 0; s < n * m; s++) {
            if (group[2 * s] == group[2 * s + 1]) {
                System.out.println("IMPOSSIBLE");
                return;
            }
            out.append(two[s].charAt(group[2 * s] > group[2 * s + 1] ? 0 : 1));
            if (s % m == m - 1) out.append('\n');
        }
        System.out.print(out);
    }

    /** The choice that v forces on its neighbour in direction d, or -1. */
    static int forced(int v, int d) {
        int s = v / 2, r = s / m + (d - 1) % 2, c = s % m + (2 - d) % 2;
        if (r < 0 || r == n || c < 0 || c == m) return -1;
        int same = two[r * m + c].indexOf(two[s].charAt(v % 2));
        return same < 0 ? -1 : 2 * (r * m + c) + 1 - same;
    }
}
```

**Main traps:**

- Take the later component.
- Same group for both choices: IMPOSSIBLE.
- No recursion over 250,000 levels.
- Check the borders of the grid.

**What to say in one breath:** "The old letter is forbidden, so each square has two options. If two neighbours share an option, taking it on one side forces the other option on the other side. That's a graph with a node per choice. I find the strongly connected components. If both choices of a square are in one, it's impossible. Otherwise I take the choice with the later component. It's linear in the number of squares."
