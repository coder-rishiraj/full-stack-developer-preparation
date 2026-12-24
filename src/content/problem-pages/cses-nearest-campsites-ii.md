---
problemId: cses-nearest-campsites-ii
title: Nearest Campsites II
source: cses
sourceUrl: https://cses.fi/problemset/task/3307
difficulty: hard
patterns: [additional, geometry, sweep-line, fenwick-tree, bucket-grid, k-d-tree]
relatedLessons: [a12-fenwick, a2-sorting-based, a6-binary-trees, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

On a grid, some squares hold a **reserved** campsite and some hold a **free** one. The distance between (x₁, y₁) and (x₂, y₂) is |x₁ − x₂| + |y₁ − y₂|. For **each** free campsite, print the distance to its nearest reserved campsite. The answers must come in the order in which the free campsites are given.

**Example 1** (the CSES example)

- Input: `4 2`, then the reserved ones `1 1`, `5 2`, `2 6`, `4 7`, then the free ones `1 3`, `7 5`
- Output: `2 5`
- Why: (1, 3) is 2 away from (1, 1). For (7, 5), both (5, 2) and (4, 7) are 5 away, and nobody is nearer.

**Example 2** (an extra example)

```text
  9  .  .  .  .  .  .  .  1  .
  8  .  .  .  .  .  .  .  .  R        R = reserved: (4,4) (9,8)
  7  .  .  4  .  .  .  .  .  .
  6  .  .  .  .  .  .  .  .  .        1 to 4 = free, in input order:
  5  .  .  .  .  .  .  .  .  .        (8,9) (2,1) (9,2) (3,7)
  4  .  .  .  R  .  .  .  .  .
  3  .  .  .  .  .  .  .  .  .
  2  .  .  .  .  .  .  .  .  3
  1  .  2  .  .  .  .  .  .  .
  y  1  2  3  4  5  6  7  8  9  x
```

- Input: `2 4`, then `4 4`, `9 8`, then `8 9`, `2 1`, `9 2`, `3 7`
- Output: `2 5 6 4`
- Why: number 1 is 1 + 1 away from (9, 8). Number 2 is 2 + 3 away from (4, 4). Number 3 is 6 below (9, 8). Number 4 is 1 + 3 away from (4, 4).

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5, where n is the number of reserved campsites and m the number of free ones.
- 1 ≤ x, y ≤ 10^6.
- Each square holds at most one campsite.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are several fast ideas. Some are fast on almost every input and fail on a few. Try to find out which kind yours is.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution first. You need it for testing.
3. For each faster idea, ask: which input would make it slow?
4. Think about the output early. In which order do you compute the answers, and in which order must you print them?
5. Test with both examples, and with free campsites that are above, below, left and right of the only reserved one.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know that a reserved campsite is to the left of you and below you, you can write the distance without absolute values. Then one part belongs to you and one part to the other campsite.

> [!HINT] Hint 2: the kind of tool you need
> Go through all campsites from left to right. Keep two structures over y: one for partners below, one for partners above. Each must quickly give the best value in a range that starts at one end. A Fenwick tree for maxima does that. Then go through the same order from right to left.

> [!HINT] Hint 3: almost the whole plan
> Sort all campsites once by x. Going from left to right, a partner below has the distance (x + y) − (a + b), and a partner above has (x − y) − (a − b). So one tree keeps the largest a + b, the other one the largest a − b. The second tree counts its places from the top. Going from right to left, replace x by −x in all formulas. Keep the smallest result per free campsite in an array, at the number that the campsite has in the input. Print the array at the end.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2 5, and Example 2 gives 2 5 6 4
- [ ] My output is in input order although I sorted
- [ ] Partners in the same column and in the same row are found
- [ ] I can name an input that is bad for my first fast idea
- [ ] An empty direction can't win against a real distance

## 3. Interview script: understand the problem (≈3 min)

**Me:** I print one number per free campsite, in input order, separated by spaces?

**Interviewer:** Yes.

**Me:** So this time each answer counts. I can't skip a free campsite because it doesn't matter for a maximum. Do I get all free campsites before I have to answer?

**Interviewer:** Yes, you can read the whole input first. But tell me later what you would do if they came one by one.

**Me:** Good, then I may change the order. I'll have to remember the number of each campsite. Let me do Example 2 by hand.

```text
free          to (4,4)   to (9,8)   nearest
1  (8,9)          9          2          2
2  (2,1)          5         14          5
3  (9,2)          7          6          6
4  (3,7)          4          7          4
```

**Me:** The partner can be in any direction: number 1 has it to the lower right, number 2 to the upper right, number 3 straight above.

**Interviewer:** What about "straight above"? Is that left or right?

**Me:** Both, with a gap of 0. I must make sure that at least one of my cases catches it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 10^5 | 10^10 pairs are too many. |
| 1 ≤ x, y ≤ 10^6 | An array over one coordinate fits. The largest distance is 1,999,998, so `int` is enough. |
| Each square holds at most one campsite | All answers are at least 1. |
| n ≥ 1 | Every answer exists. |
| Time limit 1 s | Fast input and one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Answers in input order, on one line | I store results by number and print at the end. |
| The whole input is known before the first answer | I may sort free and reserved campsites together. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Nothing promises that the campsites are spread evenly | A method that needs this has a bad case. |
| Only the distance is asked, not the partner | I store one number per campsite. |

### Edge cases I will keep in mind

- One reserved and one free campsite next to each other.
- Opposite corners of the grid, for both diagonals.
- All campsites in one column.
- All campsites in one row.
- One reserved campsite in the middle, free ones around it.

## 4. Think out loud: from first idea to best solution

> "All pairs is the start. On a real map I'd search near the campsite first, so I'd cut the map into cells. That's fast if the campsites are spread out. If they aren't, it can get as slow as all pairs. For a guarantee, I use the four directions with a sweep. I sort only once and go through the order in both directions."

### Approach 1: Compare with all reserved campsites (too slow)

#### What I say out loud

> "For each free campsite, I compute the distance to every reserved one and print the smallest."

#### Intuition

One row of the table above is one search. This program does m such searches from the beginning.

#### Algorithm

1. Read the reserved campsites.
2. For each free one, take the minimum of all n distances.
3. Append it to the output.

#### Why it is correct

Every reserved campsite is checked. The free ones are handled in input order, so the output has the right order too.

#### Dry run

Example 1.

| Free | (1,1) | (5,2) | (2,6) | (4,7) | Output |
|---|---|---|---|---|---|
| (1,3) | 2 | 5 | 4 | 7 | 2 |
| (7,5) | 10 | 5 | 6 | 5 | 5 |

#### Java code

```java title="Approach 1: compare with all reserved campsites (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n], y = new int[n];               // the reserved campsites
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) out.append(nearest(x, y, read(in), read(in))).append(' ');
        System.out.println(out);
    }

    /** The distance from the free campsite (fx, fy) to the nearest reserved one. */
    static int nearest(int[] x, int[] y, int fx, int fy) {
        int best = Integer.MAX_VALUE;
        for (int i = 0; i < x.length; i++) best = Math.min(best, Math.abs(x[i] - fx) + Math.abs(y[i] - fy));
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)**: up to 10^10 distances, about 100 seconds by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(n)** for the reserved campsites, plus the output.

#### The bridge to the next approach

> "On a paper map, I'd look near the campsite first. The program can't, because its list isn't ordered by place. So I put the campsites into square cells. Then 'near' means: my own cell and the cells around it."

### Approach 2: Cells and rings (too slow in the worst case)

#### What I say out loud

> "I cut the grid into about n square cells, so that there is about one reserved campsite per cell on average. For a free campsite, I look into its own cell, then into the ring of 8 cells around it, then into the next ring. I stop when the next ring is too far away."

#### Intuition

```text
   2  2  2  2  2        0 = the cell of the free campsite
   2  1  1  1  2        1 = ring 1
   2  1  0  1  2        2 = ring 2
   2  1  1  1  2
   2  2  2  2  2
                        Between the free campsite and any square of
                        ring r there are at least r - 1 full cells.
```

So a campsite in ring r is at least (r − 1) · size + 1 away. This tells me when to stop. Notice that ring 1 can be very close: the free campsite may stand right at the border of its cell. So a hit in the own cell is not enough to stop.

#### Algorithm

1. Let `cells` be √n, rounded down. Use `cells` × `cells` cells of `size` × `size` squares, large enough to cover the largest coordinate.
2. Put each reserved campsite into the list of its cell. The lists are stored in two arrays: `first` for each cell and `next` for each campsite.
3. For a free campsite: for r = 0, 1, 2, … stop if (r − 1) · size + 1 is at least the best distance. Otherwise check all campsites in the cells of ring r.

#### Why it is correct

The rings together contain every cell, and each cell is in one ring. A campsite in ring r differs by r cells in at least one axis. So r − 1 whole cells lie between the two, and the distance is at least (r − 1) · size + 1. When the search stops, nobody in ring r or further out is nearer than the best one. All rings before were checked completely.

#### Dry run

Example 1: `cells` = 2 and `size` = 4. The coordinates 0 to 3 are in the cell row or column 0, and 4 to 7 in number 1.

| Free | Cell | Ring | Campsites checked | Best |
|---|---|---|---|---|
| (1,3) | (0,0) | 0 | (1,1): 2 | 2 |
| (1,3) | (0,0) | 1 | (2,6): 4, (5,2): 5, (4,7): 7 | 2 |
| (7,5) | (1,1) | 0 | (4,7): 5 | 5 |
| (7,5) | (1,1) | 1 | (1,1): 10, (2,6): 6, (5,2): 5 | 5 |

With only four cells, nothing is saved. The gain comes with many cells.

#### Java code

```java title="Approach 2: cells and rings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] x, y;                                      // the reserved campsites
    static int cells, size;                                 // cells * cells cells, each size * size squares
    static int[] first, next;                               // first site of a cell, next site in the same cell

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), side = 0;
        x = new int[n];
        y = new int[n];
        int[] fx = new int[m], fy = new int[m];
        for (int i = 0; i < n + m; i++) {
            int a = read(in), b = read(in);
            side = Math.max(side, Math.max(a, b));
            if (i < n) {
                x[i] = a;
                y[i] = b;
            } else {
                fx[i - n] = a;
                fy[i - n] = b;
            }
        }
        cells = (int) Math.sqrt(n);                         // about as many cells as reserved campsites
        size = side / cells + 1;
        first = new int[cells * cells];
        Arrays.fill(first, -1);
        next = new int[n];
        for (int i = 0; i < n; i++) {
            int c = x[i] / size * cells + y[i] / size;
            next[i] = first[c];
            first[c] = i;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) out.append(searchRings(fx[k], fy[k])).append(' ');
        System.out.println(out);
    }

    /** Looks at the cell of (fx, fy), then at the ring of cells around it, and so on. */
    static int searchRings(int fx, int fy) {
        int cx = fx / size, cy = fy / size, best = Integer.MAX_VALUE;
        for (int r = 0; r < cells; r++) {
            if (r > 0 && (r - 1) * size + 1 >= best) break; // ring r is at least this far away
            for (int a = Math.max(0, cx - r); a <= Math.min(cells - 1, cx + r); a++) {
                boolean edge = a == cx - r || a == cx + r;  // here the whole column belongs to the ring
                int step = edge || r == 0 ? 1 : 2 * r;      // elsewhere only its two ends
                for (int b = cy - r; b <= cy + r; b += step) {
                    if (b < 0 || b >= cells) continue;
                    for (int i = first[a * cells + b]; i >= 0; i = next[i]) {
                        best = Math.min(best, Math.abs(x[i] - fx) + Math.abs(y[i] - fy));
                    }
                }
            }
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · (cells + campsites checked))**, in the worst case **O(n · m)**.

For 100,000 random campsites of each kind, I counted 1,115,294 checked campsites and 1,115,037 cells. That is about 11 of each per free campsite, and it was the fastest program on this page for that input.

The bad case is a crowd. I put all reserved campsites into one corner of the grid and all free ones into the opposite corner. With 9,900 of each kind, the program visited 97,029,900 cells and checked 98,010,000 campsites, which is every pair. For 100,000 of each kind that means about 10^10.

#### Space complexity

**O(n + m)**: the coordinates, the lists, and at most n cells.

#### The bridge to the next approach

> "Cells depend on how the campsites are spread. Smaller cells or a better shape only move the bad case somewhere else. I want a method that never asks 'who is near me?', but 'what is the best value in this whole direction?'. For one direction, the distance splits into my part and the partner's part, so the best partner's value can be stored once and used by everybody."

### Approach 3: One sort, two sweeps, two trees (recommended)

#### What I say out loud

> "I sort all campsites once by x and go from left to right. All reserved ones that I have passed are to my left. Among them, I ask one tree for the best partner below me and a second tree for the best one above me. Then I go through the same order backwards and find the partners to my right. Each free campsite keeps its smallest distance, stored at its input number."

#### Intuition

[[cses-nearest-campsites-i|Nearest Campsites I]] explains the quarters and the tree of maxima step by step. In short: if the partner (a, b) is to the lower left of (x, y), then the distance is (x + y) − (a + b). The own part is fixed, so the largest a + b wins.

There, the grid is mirrored and sorted four times. Here I keep the grid and change the formulas. Write s = 1 for "partner to the left" and s = −1 for "partner to the right". Then |x − a| = s·x − s·a in both cases, and:

```text
partner below:   (s*x + y)  -  (s*a + b)      keep the largest s*a + b
partner above:   (s*x - y)  -  (s*a - b)      keep the largest s*a - b
                  own part      score
```

In the code, the two own parts are called `up` = s·x + y and `down` = s·x − y. A reserved campsite uses the same two formulas for its scores.

**Two trees.** Both are [[a12-fenwick|Fenwick trees]] that hold maxima ([[cses-dynamic-range-sum-queries|taught here]] for sums). Such a tree answers only questions for the places 1 to p. "Below me" is of this kind: the places 1 to y. "Above me" is the places y to `side`. So the second tree counts from the top: y becomes the place `side + 1 - y`.

```text
side = 9, free campsite at y = 7

tree "below"    place = y         1 2 3 4 5 6 7            question: 1..7
tree "above"    place = 10 - y    y = 9 8 7  ->  1 2 3     question: 1..3
```

Notice that y = 7 itself is in both questions. A partner in the same row is found twice, and that's harmless.

**One order, used in both directions:**

```mermaid title="From the input to the output of Example 2"
flowchart TD
    A["input: R1 R2 F1 F2 F3 F4"] --> B["sorted by x: F2 F4 R1 F1 R2 F3"]
    B --> C["left to right: partners on the left"]
    B --> D["right to left: partners on the right"]
    C --> E["dist by number: min of both"]
    D --> E
    E --> F["output F1 F2 F3 F4: 2 5 6 4"]
```

Notice that the order of the work is F2, F4, F1, F3. The array `dist` is what brings the results back into the input order.

#### Algorithm

1. Read all campsites. The reserved ones get the numbers 0 to n − 1, the free ones n to n + m − 1.
2. Sort the numbers by x. The key has x in the upper half and the number in the lower half.
3. For s = 1, go through the order forwards. For s = −1, go backwards. Start each time with two empty trees.
4. Reserved: put `up` into the tree "below" at place y, and `down` into the tree "above" at place `side + 1 - y`.
5. Free: subtract the best values of the two trees from `up` and `down`, and improve `dist` at the number of this campsite.
6. Print `dist` for the numbers n to n + m − 1.

#### Why it is correct

**One sweep.** Take s = 1. When a free campsite is handled, the trees hold all reserved ones that come earlier in the order. All of these have a ≤ x. The question to "below" covers exactly those with b ≤ y, and for them the formula is the true distance. The question to "above" covers those with b ≥ y, and there the second formula is true. So each result is the true distance of a real partner, and the best one of the quarter wins. For s = −1 it is the same with a ≥ x.

**Nobody is missed.** Take any pair of a reserved and a free campsite. One of them comes earlier in the sorted order. If it's the reserved one, the pair is handled in the forward sweep. If it's the free one, then the reserved one comes first in the backward sweep. This also holds for equal x: the second sweep is the exact reverse of the first one, so every pair is handled in exactly one of them. Within the sweep, b ≤ y or b ≥ y is true, so at least one tree finds the partner.

**Empty direction.** An empty tree gives −10,000,000. The own part is never below −2,000,000, so the result is at least 8,000,000. That is more than any real distance.

**The 30-second version to say to the interviewer:**

> "I sort everything once by x. Going from left to right, all partners I have seen are on the left. For those below me, the distance is x + y minus their x + y, so I keep the largest one in a Fenwick tree over y. For those above me, it's x − y minus their x − y, in a second tree that counts from the top. Then I walk through the same order backwards with −x instead of x. Every pair is seen in exactly one of the two walks. I store the minimum by input number and print it at the end."

#### Dry run

Example 2, `side` = 9. A dash means that the tree has nothing there.

**s = 1, from left to right:** `up` = x + y, `down` = x − y.

| Campsite | up | down | Best below | Best above | Result | dist F1, F2, F3, F4 |
|---|---|---|---|---|---|---|
| F2 (2,1) | 3 | 1 | – | – | nothing | –, –, –, – |
| F4 (3,7) | 10 | −4 | – | – | nothing | –, –, –, – |
| R1 (4,4) | 8 | 0 | | | both scores stored | –, –, –, – |
| F1 (8,9) | 17 | −1 | 8 | – | 17 − 8 = 9 | 9, –, –, – |
| R2 (9,8) | 17 | 1 | | | both scores stored | 9, –, –, – |
| F3 (9,2) | 11 | 7 | – | 1 | 7 − 1 = 6 | 9, –, 6, – |

**s = −1, from right to left:** `up` = −x + y, `down` = −x − y.

| Campsite | up | down | Best below | Best above | Result | dist F1, F2, F3, F4 |
|---|---|---|---|---|---|---|
| F3 (9,2) | −7 | −11 | – | – | nothing | 9, –, 6, – |
| R2 (9,8) | −1 | −17 | | | both scores stored | 9, –, 6, – |
| F1 (8,9) | 1 | −17 | −1 | – | 1 + 1 = 2 | 2, –, 6, – |
| R1 (4,4) | 0 | −8 | | | both scores stored | 2, –, 6, – |
| F4 (3,7) | 4 | −10 | 0 | −17 | min(4 − 0, −10 + 17) = 4 | 2, –, 6, 4 |
| F2 (2,1) | −1 | −3 | – | −8 | −3 + 8 = 5 | 2, 5, 6, 4 |

The output is `2 5 6 4`. Look at F3 (9, 2) and R2 (9, 8), which share x = 9. They met in the first sweep and not in the second. Look at F4 as well: R1 is below it and R2 above it, and both trees gave a result.

#### Java code

```java title="Approach 3: one sort, two sweeps, two trees (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 10_000_000;                      // more than any real distance

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), side = 0;
        int[] x = new int[n + m], y = new int[n + m];       // first the n reserved campsites, then the m free ones
        long[] order = new long[n + m];                     // sorted by x; for equal x the reserved ones first
        for (int i = 0; i < n + m; i++) {
            x[i] = read(in);
            y[i] = read(in);
            side = Math.max(side, Math.max(x[i], y[i]));
            order[i] = (long) x[i] << 32 | i;               // the reserved ones have the smaller numbers
        }
        Arrays.sort(order);

        int[] dist = new int[n + m];                        // stored by number, so the input order is kept
        Arrays.fill(dist, FAR);
        for (int s = 1; s >= -1; s -= 2) {                  // s = 1: from left to right, s = -1: from right to left
            int[] below = new int[side + 1], above = new int[side + 1];
            Arrays.fill(below, -FAR);
            Arrays.fill(above, -FAR);
            for (int k = 0; k < n + m; k++) {
                int i = (int) order[s == 1 ? k : n + m - 1 - k];
                int up = s * x[i] + y[i], down = s * x[i] - y[i];
                if (i < n) {
                    raise(below, y[i], up);
                    raise(above, side + 1 - y[i], down);
                } else {
                    int d = Math.min(up - largest(below, y[i]), down - largest(above, side + 1 - y[i]));
                    dist[i] = Math.min(dist[i], d);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = n; i < n + m; i++) out.append(dist[i]).append(' ');
        System.out.println(out);
    }

    /** Place p gets the value, unless it already has a larger one. */
    static void raise(int[] tree, int p, int value) {
        for (; p < tree.length; p += p & -p) tree[p] = Math.max(tree[p], value);
    }

    /** The largest value at the places 1..p. */
    static int largest(int[] tree, int p) {
        int best = -FAR;
        for (; p > 0; p -= p & -p) best = Math.max(best, tree[p]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) · (log(n + m) + log S) + S)**, where S is the largest coordinate. There is one sort. In each of the two sweeps, every campsite does two tree operations with at most 20 steps each. The trees are filled with the start value four times in total.

For 100,000 random campsites of each kind, I counted 7,990,806 steps in the trees. Compared with four mirrored runs, the tree work is the same, but three sorts are saved.

On my laptop it took about 0.2 seconds for this input, including the start of the JVM. The cells of Approach 2 took about 0.1 seconds. On the two kinds of bad inputs, the sweeps stayed below 0.2 seconds with about 100,000 campsites of each kind.

#### Space complexity

**O(n + m + S)**: the coordinates, the order, the results, and two trees with up to 10^6 + 1 `int` values each, about 8 MB together.

#### The bridge to the next approach

> "This is the version I'd hand in. It has one condition: I must know all free campsites before I start. You asked what I'd do if they came one by one. Then I'd build a search structure over the reserved ones only. The cells were such a structure. A tree that cuts the plane adapts better if the campsites are not spread evenly."

### Alternative: k-d tree, for free campsites that arrive one by one

#### What I say out loud

> "I build a binary tree over the reserved campsites. The root is the middle one by x, so it cuts the plane into left and right. Its children cut their parts by y, the next level by x again, and so on. For a free campsite, I first go down on its own side. I visit the other side of a cut only if the cut is nearer than the best distance so far."

#### Intuition

This structure is called a **k-d tree**, for "k dimensions". It is like a binary search tree whose levels take turns between x and y. For Example 1:

```text
                 (4,7)  cut at x = 4
                /     \
   cut at y = 6 (2,6)  (5,2) cut at y = 2
              /
          (1,1) cut at x = 1

search for (1,3):
  (4,7): distance 7, go left
  (2,6): distance 4, go to the smaller y
  (1,1): distance 2
  back at the cut y = 6: gap 3, not below 2, so skip the other side
  back at the cut x = 4: gap 3, not below 2, so (5,2) is never visited
```

Notice the last two lines. A whole side is skipped with one comparison.

#### Algorithm

1. **Build** a range of the arrays: sort it by x, take the middle as the root, and build both halves in the same way, sorted by y. The children take turns. The tree needs no pointers, since the root of a range is always its middle.
2. **Search** a range: compare the root with the free campsite and improve `best`. Search the side of the free campsite first.
3. Search the other side only if the gap to the cut is smaller than `best`.

#### Why it is correct

After sorting, all campsites on one side of the root are on the same side of its cut, or on the cut itself. To reach the other side, the distance must be at least the gap to the cut. If the gap is not smaller than `best`, nobody there can improve it. Every campsite is either compared, or skipped for this reason.

#### Dry run

Example 1. The arrays after building are x = 1, 2, 4, 5 and y = 1, 6, 7, 2.

| Free | Visited | Distance | Best | What happens next |
|---|---|---|---|---|
| (1,3) | (4,7), cut by x | 7 | 7 | left side first |
| (1,3) | (2,6), cut by y | 4 | 4 | smaller y first |
| (1,3) | (1,1), cut by x | 2 | 2 | both cuts have the gap 3: skip |
| (7,5) | (4,7), cut by x | 5 | 5 | right side first |
| (7,5) | (5,2), cut by y | 5 | 5 | no more below it; gap to x = 4 is 3: go left |
| (7,5) | (2,6), cut by y | 6 | 5 | smaller y first |
| (7,5) | (1,1), cut by x | 10 | 5 | done |

The answers are 2 and 5.

#### Java code

```java title="Alternative: k-d tree (only for small or evenly spread inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] x, y;                                      // reserved campsites; the middle of a range is its root
    static int best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        x = new int[n];
        y = new int[n];
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            y[i] = read(in);
        }
        build(0, n, x, y);
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < m; k++) {
            int fx = read(in), fy = read(in);
            best = Integer.MAX_VALUE;
            search(0, n, fx, fy, true);
            out.append(best).append(' ');
        }
        System.out.println(out);
    }

    /** Sorts the places l..r-1 by a, then builds both halves with the two axes exchanged. */
    static void build(int l, int r, int[] a, int[] b) {
        if (r - l < 2) return;
        long[] site = new long[r - l];
        for (int i = l; i < r; i++) site[i - l] = (long) a[i] << 32 | b[i];
        Arrays.sort(site);
        for (int i = l; i < r; i++) {
            a[i] = (int) (site[i - l] >> 32);
            b[i] = (int) site[i - l];
        }
        int mid = (l + r) / 2;
        build(l, mid, b, a);
        build(mid + 1, r, b, a);
    }

    static void search(int l, int r, int fx, int fy, boolean byX) {
        if (l >= r) return;
        int mid = (l + r) / 2;
        best = Math.min(best, Math.abs(x[mid] - fx) + Math.abs(y[mid] - fy));
        int gap = byX ? fx - x[mid] : fy - y[mid];          // negative: the free campsite is on the smaller side
        if (gap < 0) {
            search(l, mid, fx, fy, !byX);
            if (-gap < best) search(mid + 1, r, fx, fy, !byX);
        } else {
            search(mid + 1, r, fx, fy, !byX);
            if (gap < best) search(l, mid, fx, fy, !byX);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`build` is called with the two arrays exchanged at each level. So the same code sorts by x on one level and by y on the next.

#### Time complexity

**Building: O(n log² n)**, because each of the log n levels sorts its parts. **A search** has no good guarantee: in the worst case it visits all n campsites, so all searches together are **O(n · m)**.

For 100,000 random campsites of each kind, I counted 2,515,878 visits, about 25 per search. But I also built a bad input: the reserved campsites lie on a steep falling line, all to the upper right of the free ones. For 10,000 of each kind, there were 100,000,000 visits, which is every pair. The crowd in the corner had the same effect.

#### Space complexity

**O(n)** for the arrays. The recursion is about log₂ n deep, at most 17 or 18 calls.

## 5. Comparison table

n = reserved campsites, m = free campsites, S = largest coordinate, N = n + m.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with all | O(n · m) | O(n · m) | O(1) |
| 2. Cells and rings | O(n + m) for evenly spread campsites | O(n · m) | O(n) |
| 3. One sort, two sweeps, two trees | O(N · (log N + log S) + S) | O(N · (log N + log S) + S) | O(N + S) |
| Alternative: k-d tree | O(n log² n + m log n) for evenly spread campsites | O(n log² n + n · m) | O(n) |

"Expected" assumes campsites at random places. The problem doesn't promise this. Input coordinates and output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with all | Nothing to get wrong | 10^10 distances | For testing |
| 2. Cells and rings | Fastest on random data; works one by one | Crowds make it quadratic | Real maps with a known spread |
| 3. One sort, two sweeps, two trees | Same speed for every input | Needs all free campsites at the start | The answer in an interview |
| Alternative: k-d tree | Answers one by one; adapts to the data | No guarantee; recursion | If questions arrive over time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is the only one here with a guarantee for every input. Mention the cells first if you like, together with their bad case. That shows that you compare ideas and don't only recall one.

**Is it optimal?** Ω(n + m) is needed to read the input and to print the answers. The solution adds logarithms. For 200,000 campsites that is about 8 million small steps in the trees.

**When another one is better in practice:** for real places, cells or a k-d tree are common, because the data is friendly and questions arrive over time.

**Where to stop:** after Approach 3. Describe the k-d tree in words if the interviewer asks for questions one by one.

## 7. Interview script: code it and test it

### What I say while coding

> "The number of a campsite is its place in the input. I put it into the sort key, and I store the result under this number. So the output order takes care of itself."

> "I use one variable s for the direction. With s = −1, I read the order backwards and use −x. All other lines stay the same."

> "The tree for 'above' counts places from the top: `side + 1 - y`. The highest row has place 1."

> "Both trees are new for each sweep. If I kept the old values, the scores for +x and −x would be mixed."

> "I use −10 million for 'nothing'. Real scores are never below −2 million."

### Testing out loud

**A normal case, Example 2:** the first sweep gives 9 for number 1 and 6 for number 3. The second one gives 2, 5 and 4 for the numbers 1, 2 and 4. It prints `2 5 6 4`. Correct.

**Neighbours, reserved (3, 3), free (3, 4):** the reserved one has the smaller number, so it comes first in the order. The first sweep finds 7 − 6 = 1 below. The second sweep finds nothing. It prints `1`. Correct.

**Opposite corners, reserved (1, 1), free (10^6, 10^6):** the first sweep gives 2,000,000 − 2. The second gives 8,000,000 for "nothing", which is larger. It prints `1999998`. Correct. The other diagonal is found by the tree "above" in the first sweep, with the same result.

**One column, reserved (4, 9), (4, 2), free (4, 10), (4, 5), (4, 1):** all have the same x. The first sweep handles both reserved ones first and finds 1, 3 and 1. It prints `1 3 1`. Correct.

**One row, reserved (9, 6), (2, 6), free (5, 6), (10, 6), (1, 6):** the first sweep gives 3 and 1 for the first two. The second one gives 4 for (5, 6), which is no improvement, and 1 for (1, 6). It prints `3 1 1`. Correct.

**Around one campsite, reserved (5, 5), free (7, 7), (5, 1), (1, 5), (5, 4):** the first sweep finds 4 for (7, 7), 4 for (5, 1) and 1 for (5, 4). The second one finds 4 for (1, 5). It prints `4 4 4 1`. Correct.

**Official tests:** all programs on this page pass the 6 CSES tests stored with this site. The largest has 100 campsites of each kind. I also compared them with all pairs on 1,500 small random inputs. Approach 3 ran on inputs with about 100,000 campsites of each kind, including the bad cases of the other programs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Input order, all known at the start |
| All pairs and cells | 6 min | The idea of rings, and the crowd as bad case |
| One direction | 6 min | Own part minus score |
| Two sweeps, two trees | 8 min | Table with s, "above" counted from the top |
| Code | 11 min | Key, sweep, two helper methods |
| Test | 4 min | Same column, input order |
| Challenges and follow-ups | 6 min | One by one, k-d tree |
| Reserve | 1 min | |

**Where the time should go:** into the two formulas with s. Write them down before the code, and test them with one pair.

**If you get stuck:**

1. Write only "partner to the lower left" and get it to work. Then mirror the grid, as in the first campsite problem. It costs four sorts and is still fast enough.
2. If a sign looks wrong, take one reserved and one free campsite in each quarter and put in the numbers.
3. If the output order is wrong, check that you store by number and not by place in the sorted order.

## 9. Interviewer challenges

### About the sweeps

#### In the first problem, reserved campsites had to come first for equal x. Do they here?

**What they are testing:** whether you understand your own proof, instead of repeating a rule.

**How to reason:** ask which pairs could be missed by both sweeps.

**What I say:** "Here it isn't necessary. The second sweep is the exact reverse of the first. If the free one comes first in one sweep, the reserved one comes first in the other. So each pair is handled once in any case. With four separate sorts it's different: if free ones come first in all four, a pair with the same x is never handled."

**Nuance:** in my code, the reserved ones do come first, because they have the smaller numbers. I changed this for a test, and the answers for all edge cases on this page stayed right.

#### Why are two Fenwick trees better than one segment tree?

**What they are testing:** whether you can compare tools.

**How to reason:** list the kinds of questions. Then compare the work.

**What I say:** "One segment tree isn't enough either, because the two scores a + b and a − b are different. I'd need two of them, or one with two values per node. All my questions start at one end of the y axis, and values only go up during a sweep. That is what a Fenwick tree of maxima can do, with two very short loops."

**Nuance:** if a reserved campsite could become free again, values would have to go down. Then a segment tree would be the right choice.

### About the alternatives

#### Your cells were faster on random data. Why don't you hand them in?

**What they are testing:** whether you know the difference between "usually fast" and "always fast".

**How to reason:** describe an input that breaks the method, and ask if it is allowed.

**What I say:** "The statement allows any places. If all reserved campsites are in one corner and all free ones in the opposite corner, every search goes through all cells and then checks every campsite. I measured it with 9,900 of each kind: 98,010,000 checks, all pairs. With 100,000 that's about 10^10. The sweeps don't care where the campsites are."

**Nuance:** if I knew that the data comes from a real map, the answer could be different. Then I'd ask how crowded the places are.

## 10. Follow-up questions the interviewer might ask

**"The free campsites arrive one by one, and you must answer at once."**
Use the k-d tree or the cells: fast for evenly spread places, but without a guarantee. With a guarantee: keep all versions of the trees while sweeping (persistent segment trees), and ask the version that belongs to x. O(log S) per question, O(n log S) space. [[cses-range-queries-and-copies|Range Queries and Copies]] explains such versions.

**"Print the nearest campsite, not only its distance."**
Store the number of the campsite next to each score in the trees. Same time, twice the space for the trees.

**"What if a free campsite gets reserved during the process?"**
All events are known, but now time is a third condition. Split the events by time: the first half can only influence the second half. Run the sweeps for this influence and go on in both halves. O(N log² N) time, O(N + S) space.

**"What about the k nearest ones?"**
The sweeps keep only the best value, so they don't help directly. In a k-d tree, keep the k best distances in a heap and skip a side if its gap is at least the largest of them. For evenly spread places that's about O((k + log n) · log k) per question, but without a guarantee. Space O(n + k). [[nc-k-closest-points-to-origin|K Closest Points to Origin]] is the case with one fixed point.

**"And with coordinates up to 10^9?"**
Replace y by its rank for the places in the trees. The scores keep the real values, and the start value must be lower than −2 · 10^9, so use `long`. O(N log N) time, O(N) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at the first hit in the cells.** For the reserved ones (1, 1), (5, 4), (9, 9), (9, 1) and the free one (4, 4), the program then prints `6` instead of 1 (verified). (1, 1) is in the same cell, but (5, 4) is right behind the border.
- **Only one sweep.** Then partners on the right are missing. Example 2 gives `9 10000000 6 9999996` instead of `2 5 6 4` (verified). Example 1 still gives the right answer.
- **Believing that a k-d tree always needs log n steps.** That holds for evenly spread places. On my falling line, each search visited all campsites.
- **Reusing the trick from the first problem.** There, a free campsite could be dropped if it couldn't raise the maximum. Here every answer is printed.

### Implementation mistakes

> [!MISTAKE] Printing in the order of the sweep
> If the results are printed in sorted order, Example 2 gives `5 4 2 6` instead of `2 5 6 4` (verified). Example 1 doesn't show the mistake, since its free campsites are already sorted by x.

- **Starting the trees with 0.** For s = −1, scores are often negative, so 0 looks like a very good partner. Example 1 gives `-4 -12` (verified).
- **The place `side - y` in the second tree.** The highest row gets place 0, and the loop that raises values never ends there. My program had to be stopped for Example 1 (verified).
- **Mixing up the two scores.** The tree "below" needs s·a + b, the tree "above" needs s·a − b. Test one pair per quarter.
- **Printing with `System.out.print` for each answer.** 100,000 single prints are slow. Collect them first.

## 12. Pattern recognition

**The pattern:** offline queries with a sweep. Put questions and data into one sorted order, answer with a structure that holds what was passed, and store results by input number.

**Signals in the problem statement:**

- For each of m objects, the best partner among n others.
- The whole input is known before the first answer.
- "In the input order": a hint that another order helps while computing.
- |dx| + |dy| with a minimum.

**Related problems in this list:**

- [[cses-nearest-campsites-i|Nearest Campsites I]]: only the largest of these distances; explains the quarters from the beginning.
- [[cses-maximum-manhattan-distances|Maximum Manhattan Distances]]: farthest instead of nearest, without any tree.
- [[cses-minimum-euclidean-distance|Minimum Euclidean Distance]]: the nearest pair in one group.
- [[cses-nested-ranges-count|Nested Ranges Count]]: also sorts, uses a Fenwick tree, and restores the input order.
- [[cses-distinct-values-queries|Distinct Values Queries]]: another problem where questions are answered in a better order.
- [[cses-range-queries-and-copies|Range Queries and Copies]]: keeps old versions of a tree.

**Takeaway:** "fast on random data" is not a guarantee. If all questions are known, sort them together with the data and sweep.

## 13. 60-second revision card

**Key insight:** with s = 1 for partners on the left and s = −1 on the right, the distance is (s·x + y) − (s·a + b) for partners below and (s·x − y) − (s·a − b) for partners above. The largest score wins.

**Invariant:** during a sweep, the two trees hold the best scores of all reserved campsites passed so far, for each prefix of y from the bottom and from the top.

**Complexity:** O((n + m) · (log(n + m) + log S) + S) time, O(n + m + S) space, with S = 10^6.

**Code skeleton:**

```java title="Nearest Campsites II with two sweeps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int FAR = 10_000_000;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), all = n + read(in), side = 0;
        int[] x = new int[all], y = new int[all], dist = new int[all];
        long[] order = new long[all];
        for (int i = 0; i < all; i++) {
            x[i] = read(in);
            y[i] = read(in);
            side = Math.max(side, Math.max(x[i], y[i]));
            order[i] = (long) x[i] << 32 | i;
        }
        Arrays.sort(order);
        Arrays.fill(dist, FAR);
        for (int s = 1; s >= -1; s -= 2) {
            int[] below = new int[side + 1], above = new int[side + 1];
            Arrays.fill(below, -FAR);
            Arrays.fill(above, -FAR);
            for (int k = 0; k < all; k++) {
                int i = (int) order[s == 1 ? k : all - 1 - k];
                int up = s * x[i] + y[i], down = s * x[i] - y[i];
                if (i < n) {
                    raise(below, y[i], up);
                    raise(above, side + 1 - y[i], down);
                } else {
                    dist[i] = Math.min(dist[i], up - largest(below, y[i]));
                    dist[i] = Math.min(dist[i], down - largest(above, side + 1 - y[i]));
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = n; i < all; i++) out.append(dist[i]).append(' ');
        System.out.println(out);
    }

    static void raise(int[] tree, int p, int value) {
        for (; p < tree.length; p += p & -p) tree[p] = Math.max(tree[p], value);
    }

    static int largest(int[] tree, int p) {
        int best = -FAR;
        for (; p > 0; p -= p & -p) best = Math.max(best, tree[p]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Store results by input number.
- The tree for "above" uses the place `side + 1 - y`.
- New trees for each sweep, filled with a low value, not with 0.
- Go backwards through the same order, and use −x there.

**What to say in one breath:** "I sort all campsites once by x. Forwards, I see the partners on my left, backwards those on my right. One Fenwick tree keeps the best score for partners below, another one for those above. Subtracting the score from my own part gives the distance. Each pair is seen in exactly one direction, also with equal x. I store the minimum by number and print in input order."
