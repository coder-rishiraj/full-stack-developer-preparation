---
problemId: cses-rectangle-cutting
title: Rectangle Cutting
source: cses
sourceUrl: https://cses.fi/problemset/task/1744
difficulty: medium
patterns: [dp, 2d-dp, partition-dp, memoization]
relatedLessons: [a11-2d-dp, a11-partition-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You have a rectangle with the side lengths a and b, both whole numbers. You want to cut it into squares. In one move you take one of the rectangles you have and cut it into two rectangles. All side lengths must stay whole numbers. Print the smallest number of moves after which only squares are left. The squares may have different sizes.

**Example 1** (the CSES example)

- Input: `3 5`
- Output: `3`
- Why: cut the 3 × 5 rectangle into 3 × 3 and 3 × 2. Cut the 3 × 2 piece into 2 × 2 and 1 × 2. Cut the 1 × 2 piece into two squares. That makes 3 moves and 4 squares.

**Example 2** (an extra example)

- Input: `5 6`
- Output: `4`
- Why: cut it into 3 × 6 and 2 × 6. One more move turns the first piece into two 3 × 3 squares. Two more moves turn the second one into three 2 × 2 squares.

**What the problem statement guarantees**

- 1 ≤ a, b ≤ 500.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The risk is to trust a first idea that works for the example and fails for other sizes.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve 2 × 3, 3 × 5 and 5 × 6 on squared paper.
3. Describe the situation after the first cut. What do you still have to solve?
4. Say a first solution. How often does it solve the same small rectangle?
5. Write a solution for a = 499 and b = 500. Count its steps roughly before you run it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A cut leaves two rectangles that have nothing to do with each other any more. If you knew the best number for each of them, what would be the total for this cut?

> [!HINT] Hint 2: the kind of tool you need
> You don't know which first cut is the best one, so try all of them. The pieces are again rectangles with whole sides. There are at most 500 · 500 different ones, so solve each size once and write down the result.

> [!HINT] Hint 3: almost the whole plan
> Make a table with one entry for each height and each width. Squares have the entry 0. For any other size, go through all horizontal and all vertical cuts, and add the entries of the two pieces. The entry is the smallest such sum plus 1. Fill the table from small sizes to large ones, so that both pieces are ready.

**Check yourself before revealing the walkthrough**

- [ ] `3 5` gives 3, and `5 6` gives 4, not 5
- [ ] `4 4` gives 0
- [ ] `1 500` gives 499
- [ ] `499 500` gives 15 and finishes within a second
- [ ] I can explain why cutting off the largest square first is not always best

## 3. Interview script: understand the problem (≈4 min)

**Me:** I cut a rectangle into squares, and I count the cuts. Does a cut go all the way through the piece?

**Interviewer:** Yes. One move turns one rectangle into two rectangles.

**Me:** So I can't cut an L shape or stop in the middle. And one move works on one piece only? I can't put two pieces on top of each other and cut both?

**Interviewer:** One piece per move.

**Me:** Then there's a simple relation. At the start I have one piece, and each move adds one. So with k squares at the end, I needed exactly k − 1 moves. The fewest moves is the same question as the fewest squares, as long as the squares come from such straight cuts.

**Interviewer:** Good observation. Do the squares have to be equal?

**Me:** I think not, let me look at the example. 3 × 5 with equal squares would need 15 squares of size 1, so 14 moves. The answer is 3, so they may differ. Let me draw it.

```text
3 x 5              first cut          second cut         third cut

A A A B B          A A A | B B        A A A | B B        A A A | B B
A A A B B          A A A | B B        A A A | B B        A A A | B B
A A A c d          A A A | . .        A A A | ---        A A A | c|d
                   3x3 and 3x2        2x2 and 1x2        1x1 and 1x1
```

**Interviewer:** Why did you start with the 3 × 3 square?

**Me:** It was the largest square that fits. That's a guess. I'm not sure that it is always right, so I want to test it on other sizes before I rely on it. For 5 × 6 it gives a 5 × 5 square and then five small ones, six squares. If I cut 5 × 6 into 3 × 6 and 2 × 6 instead, I get two squares and three squares, five in total. So the guess is wrong, and I need to try all first cuts.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ a, b ≤ 500 | There are at most 250,000 sizes of rectangles. With up to 998 first cuts for each, about 1.2 · 10^8 sums. |
| All side lengths stay integers | A side of length h can be cut in h − 1 places. The number of choices is finite. |
| A move cuts one rectangle into two | The two parts are independent, and their costs add up. |
| Time limit 1 s | 1.2 · 10^8 simple steps is near the rough limit, so saving half is welcome. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A cut goes straight through the whole piece | Each move leaves two rectangles, never another shape. |
| One piece per move | The number of moves is the number of squares minus 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Turning the piece does not matter | 3 × 5 and 5 × 3 need the same number of moves, because any plan can be turned with the piece. |
| If a = b, the answer is 0 | The piece is a square already. The official tests contain such a case, `4 4`. |

### Edge cases I will keep in mind

- The smallest input: `1 1`, answer 0.
- A large square: `500 500`, answer 0.
- A strip of height 1: `1 500`. Only squares of size 1 fit, so 499 moves.
- The larger number comes first: `5 3`.
- One cut in the exact middle: `5 10`, answer 1.
- A case where the largest square is the wrong start: `5 6`.
- The largest input that is not a square: `499 500`, answer 15.

## 4. Think out loud: from first idea to best solution

> "I don't know the best first cut, so I try every one, and solve the two pieces in the same way. That's a recursion, and it meets the same small rectangles again and again. There are only 250,000 sizes, so I store one number per size. Then I replace the recursion by loops from small to large. And in the end I use two symmetries: a cut at k and a cut at h − k give the same pieces, and a turned rectangle has the same answer."

The words "state" and "memoization" are explained on the page [[cses-dice-combinations|Dice Combinations]]. In short: a **state** is what I need to know to answer a smaller question, and each state should be solved once. Here a state has two numbers, the height and the width of a piece.

### Approach 1: Try every first cut (too slow)

#### What I say out loud

> "Let moves(h, w) be the fewest cuts for a piece of height h and width w. A square needs 0. Otherwise there is a first cut. It's horizontal at some height k, or vertical at some width k. I try all of them. The cost is 1 for this cut plus the costs of both pieces."

#### Intuition

This is the first call for a 2 × 3 piece. Each arrow is one possible first cut.

```mermaid title="All first cuts of a 2 x 3 rectangle"
flowchart TD
    A["moves(2,3) = 2"] -->|"horizontal, k = 1"| B["1 x 3 and 1 x 3: 1 + 2 + 2 = 5"]
    A -->|"vertical, k = 1"| C["2 x 1 and 2 x 2: 1 + 1 + 0 = 2"]
    A -->|"vertical, k = 2"| D["2 x 2 and 2 x 1: 1 + 0 + 1 = 2"]
    B --> E["1 x 3 is solved twice"]
    C --> F["2 x 1: one more cut"]
    D --> G["2 x 1: the same piece again"]
```

Notice two kinds of repetition. The horizontal cut gives two equal pieces, and both are solved from the beginning. And the two vertical cuts are mirror images: they leave the same two pieces.

#### Algorithm

1. If h = w, return 0.
2. For each k from 1 to h − 1: 1 + `moves(k, w)` + `moves(h - k, w)`.
3. For each k from 1 to w − 1: 1 + `moves(h, k)` + `moves(h, w - k)`.
4. Return the smallest of these numbers.

#### Why it is correct

- **Nothing is missing:** a piece that is not a square needs at least one cut, and its first cut is one of the h − 1 horizontal or w − 1 vertical ones.
- **The costs add up:** after the first cut, each later move works on one of the two pieces. Moves in one piece do not change the other one. So the best total for this cut is the sum of the best numbers for the two pieces, plus 1.
- **It ends:** both pieces are smaller. A 1 × 1 piece is a square, so there is always a solution.

#### Dry run

The input `2 3`. The table shows the loops of the first call.

| Cut | Pieces | Cost of the pieces | Sum with this cut | `best` |
|---|---|---|---|---|
| horizontal, k = 1 | 1 × 3 and 1 × 3 | 2 and 2 | 5 | 5 |
| vertical, k = 1 | 2 × 1 and 2 × 2 | 1 and 0 | 2 | 2 |
| vertical, k = 2 | 2 × 2 and 2 × 1 | 0 and 1 | 2 | 2 |

It prints `2`. There are 27 calls in total, for a piece with six small squares.

#### Java code

```java title="Approach 1: try every first cut (only for small rectangles)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
        System.out.println(moves(a, b));
    }

    /** The fewest cuts that turn an h x w rectangle into squares. */
    static int moves(int h, int w) {
        if (h == w) return 0;                               // already a square
        int best = Integer.MAX_VALUE;
        for (int k = 1; k < h; k++) best = Math.min(best, 1 + moves(k, w) + moves(h - k, w));
        for (int k = 1; k < w; k++) best = Math.min(best, 1 + moves(h, k) + moves(h, w - k));
        return best;
    }
}
```

#### Time complexity

**Exponential in h + w.** Each call for a larger piece starts two calls for every possible cut. I counted 1,881 calls for `3 5`, 104,403 for `5 6`, and 800,546,355 for `8 9`. For `10 11` the same formula gives 3.6 · 10^11 calls. That is about an hour at a rough 10^8 calls per second, and the limit is 500.

#### Space complexity

**O(h + w)** for the call stack, because each deeper call has a smaller height or a smaller width.

#### The bridge to the next approach

> "8 × 9 makes 800 million calls. But how many different pieces can come out of an 8 × 9 rectangle? At most 8 times 9, that's 72. So each one is solved millions of times. The answer for a piece depends only on its height and width, not on where it was cut out. So I store it."

### Approach 2: Remember each size

#### What I say out loud

> "I add a table `memo` with one place per height and width. Before I try the cuts, I look whether the size is known. And since 5 × 3 is a turned 3 × 5, I always put the shorter side first. That halves the number of sizes."

#### Intuition

This is **[[a11-memoization|memoization]]**: a recursion with a notebook. For each size, the loop over the cuts runs only once.

I need a sign for "not known yet". The value 0 can be used: only squares have the answer 0, and they are answered before the table is read. Every other size needs at least one cut.

#### Algorithm

1. If h = w, return 0. If h > w, swap them.
2. If `memo[h][w]` is not 0, return it.
3. Otherwise try all cuts as before, with calls that use the table.
4. Store the result and return it.

#### Why it is correct

The calculation is the one of Approach 1. A stored value is final, because it is written after all cuts of this size were tried. The swap is allowed because every plan for h × w can be turned by 90 degrees and is then a plan for w × h with the same number of cuts.

#### Dry run

The input `3 5`. The table lists the sizes in the order in which their values are stored.

| Order | Size | Best first cut | Value |
|---|---|---|---|
| 1 | 1 × 2 | 1 × 1 and 1 × 1 | 1 |
| 2 | 1 × 3 | 1 × 1 and 1 × 2 | 2 |
| 3 | 1 × 4 | 1 × 1 and 1 × 3 | 3 |
| 4 | 1 × 5 | 1 × 1 and 1 × 4 | 4 |
| 5 | 2 × 3 | 2 × 1 and 2 × 2 | 2 |
| 6 | 2 × 4 | 2 × 2 and 2 × 2 | 1 |
| 7 | 2 × 5 | 2 × 1 and 2 × 4 | 3 |
| 8 | 3 × 4 | 3 × 1 and 3 × 3 | 3 |
| 9 | 3 × 5 | 3 × 2 and 3 × 3 | 3 |

There are 81 calls instead of 1,881. It prints `3`.

#### Java code

```java title="Approach 2: remember each size"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
        int longer = Math.max(a, b);
        System.out.println(remember(a, b, new int[longer + 1][longer + 1]));
    }

    /** The fewest cuts for h x w. memo[h][w] is 0 as long as the size is not worked out. */
    static int remember(int h, int w, int[][] memo) {
        if (h == w) return 0;
        if (h > w) return remember(w, h, memo);             // turn it: the shorter side comes first
        if (memo[h][w] != 0) return memo[h][w];             // asked before
        int best = Integer.MAX_VALUE;
        for (int k = 1; k < h; k++) {
            best = Math.min(best, 1 + remember(k, w, memo) + remember(h - k, w, memo));
        }
        for (int k = 1; k < w; k++) {
            best = Math.min(best, 1 + remember(h, k, memo) + remember(h, w - k, memo));
        }
        memo[h][w] = best;
        return best;
    }
}
```

#### Time complexity

**O(a · b · (a + b)).** There are at most a · b sizes, and for each of them the two loops run h − 1 + w − 1 times, once. For `499 500` I counted 124,750 stored sizes and 165,917,501 calls. Almost all of them return at once with a stored value, but each one is still a method call.

#### Space complexity

**O(max(a, b)²)** for the table, here 501 · 501 `int` values, about 1 MB. The call stack is up to about a + b deep. I measured 997 open calls for `499 500`. That is no problem.

#### The bridge to the next approach

> "The number of steps is fine now. But I pay for 166 million method calls, and most of them only read one number. If I know that both pieces are ready, I can read the table directly. Both pieces have a smaller height or a smaller width. So I go through the sizes from small to large."

### Approach 3: Fill the table from small to large

#### What I say out loud

> "`moves[h][w]` is the fewest cuts for height h and width w. I fill it row by row. A horizontal cut reads the same column in two rows above. A vertical cut reads the same row, further to the left. All of that is already filled when I need it."

#### Intuition

Filling a table with loops is called [[a11-tabulation|tabulation]]. This picture shows which entries are read for the size 3 × 5. Entries with the same letter belong to one cut.

```text
moves[h][w]          w = 1    2    3    4    5
             h = 1      0    1    2    3    4 a
             h = 2      1    0    2    1    3 a
             h = 3      2 b  2 c  0 c  3 b  ?

cut a: 1 x 5 and 2 x 5     4 + 3 + 1 = 8
cut b: 3 x 1 and 3 x 4     2 + 3 + 1 = 6
cut c: 3 x 2 and 3 x 3     2 + 0 + 1 = 3     the best one
```

Notice that the two entries of a pair lie symmetrically: one from the start of the row and one from its end. In a problem like [[cses-grid-paths-i|Grid Paths I]], an entry reads two neighbours. Here it reads its whole row and its whole column. That is typical for problems in which something is split into two parts: see the lesson on [[a11-partition-dp|partition DP]].

#### Algorithm

1. Make a table for the heights 0 to a and the widths 0 to b, filled with 0.
2. For each h from 1 to a, and each w from 1 to b: skip the squares, they stay 0.
3. Go through all horizontal and vertical cuts and find the smallest sum of the two entries.
4. Store this sum plus 1. Print `moves[a][b]`.

#### Why it is correct

**Invariant:** when the loops arrive at (h, w), all entries in the rows above are final, and so are the entries to the left in the same row.

A horizontal cut needs `moves[k][w]` and `moves[h - k][w]`. Both k and h − k are smaller than h, so these are rows above. A vertical cut needs `moves[h][k]` and `moves[h][w - k]`, two entries further to the left. So everything that is read is final. The rule itself is the one of Approach 1: try every first cut and add up both parts.

#### Dry run

The input `3 5`. The rows for h = 1 and h = 2 are in the picture above. This is the row h = 3.

| w | Horizontal cuts, k = 1, 2 | Vertical cuts, k = 1, 2, … | Smallest | `moves[3][w]` |
|---|---|---|---|---|
| 1 | 0 + 1, 1 + 0 | none | 1 | 2 |
| 2 | 1 + 0, 0 + 1 | 2 + 2 | 1 | 2 |
| 3 | | | | 0, a square |
| 4 | 3 + 1, 1 + 3 | 2 + 0, 2 + 2, 0 + 2 | 2 | 3 |
| 5 | 4 + 3, 3 + 4 | 2 + 3, 2 + 0, 0 + 2, 3 + 2 | 2 | 3 |

The whole table takes 39 such sums. It prints `3`. Look at each list of sums from both ends: it reads the same, because the cuts k and h − k swap the two pieces.

#### Java code

```java title="Approach 3: fill the table from small to large"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());

        int[][] moves = new int[a + 1][b + 1];              // moves[h][w] = fewest cuts for h x w
        for (int h = 1; h <= a; h++) {
            for (int w = 1; w <= b; w++) {
                if (h == w) continue;                       // a square stays 0
                int best = Integer.MAX_VALUE;
                for (int k = 1; k < h; k++) best = Math.min(best, moves[k][w] + moves[h - k][w]);
                for (int k = 1; k < w; k++) best = Math.min(best, moves[h][k] + moves[h][w - k]);
                moves[h][w] = best + 1;                     // + 1 for this cut
            }
        }
        System.out.println(moves[a][b]);
    }
}
```

#### Time complexity

**O(a · b · (a + b)).** For `499 500` the inner loops do 124,127,248 sums, and for `500 500` they do 124,500,500. The steps are very cheap: two reads, one addition, one comparison. At a rough 10^8 steps per second this is about one second, so it is close to the limit on paper.

#### Space complexity

**O(a · b)**: 501 · 501 `int` values, about 1 MB. No recursion.

#### The bridge to the next approach

> "My lists of sums read the same from both ends. So half of the cuts are superfluous: I can stop in the middle. And 3 × 2 was calculated although 2 × 3 was already in the table. So half of the sizes are superfluous too. Together that's a quarter of the work."

### Approach 4: Use both symmetries (recommended)

#### What I say out loud

> "Two changes. A cut at k leaves the same pieces as a cut at h − k, so k only needs to go up to half of the side. And if the width is smaller than the height, the turned rectangle was solved in an earlier row, so I copy its value, as long as that column exists in my table."

#### Intuition

```text
cuts of a side of length 5       k = 1    k = 2  |  k = 3    k = 4
pieces                           1 + 4    2 + 3  |  3 + 2    4 + 1
                                                 |  the same pieces again

sizes for 3 x 5      w = 1    2    3    4    5
             h = 1      0    #    #    #    #        # = worked out
             h = 2      <    0    #    #    #        < = copied from
             h = 3      <    <    0    #    #            the turned size
```

Notice that the copied entries are below the diagonal of zeros. For a tall table with a > b, the rows below the b-th one have no turned partner in the table. They must be worked out. For example, with the input `5 3`, the size 4 × 2 would need the column 4, and the table has only 3 columns.

#### Algorithm

1. Fill the table as in Approach 3, with these changes:
2. If w < h and h ≤ b, copy `moves[w][h]`.
3. Otherwise try the horizontal cuts with 2 · k ≤ h and the vertical cuts with 2 · k ≤ w.

#### Why it is correct

- **Half of the cuts are enough:** the cut at k gives the pieces k and h − k, and the cut at h − k gives h − k and k. One of the two numbers is at most h / 2. So each pair of pieces is still tried once. The exact middle, 2 · k = h, must be included: it is its own mirror image.
- **The copy is right:** a turned plan has the same number of cuts. The entry `moves[w][h]` is in row w, which is above row h, so it is final. The condition h ≤ b makes sure that column h exists.

**The 25-second version to say to the interviewer:**

> "A rectangle that isn't a square needs a first cut. I try every horizontal and vertical one. The two pieces are independent, so the cost is 1 plus both table entries. I fill the table by growing height and width, so the pieces are always ready. By symmetry I need only the cuts up to the middle, and only one of h × w and w × h. That's about 31 million sums for 500 × 500."

#### Dry run

The input `3 5`, all entries in the order in which they are filled. H is a horizontal cut, V a vertical one, followed by k. The sums are without the + 1.

| Size | Sums | `moves` |
|---|---|---|
| 1 × 1 | square | 0 |
| 1 × 2 | V1: 0 + 0 | 1 |
| 1 × 3 | V1: 0 + 1 | 2 |
| 1 × 4 | V1: 0 + 2, V2: 1 + 1 | 3 |
| 1 × 5 | V1: 0 + 3, V2: 1 + 2 | 4 |
| 2 × 1 | copied from 1 × 2 | 1 |
| 2 × 2 | square | 0 |
| 2 × 3 | H1: 2 + 2, V1: 1 + 0 | 2 |
| 2 × 4 | H1: 3 + 3, V1: 1 + 2, V2: 0 + 0 | 1 |
| 2 × 5 | H1: 4 + 4, V1: 1 + 1, V2: 0 + 2 | 3 |
| 3 × 1 | copied from 1 × 3 | 2 |
| 3 × 2 | copied from 2 × 3 | 2 |
| 3 × 3 | square | 0 |
| 3 × 4 | H1: 3 + 1, V1: 2 + 0, V2: 2 + 2 | 3 |
| 3 × 5 | H1: 4 + 3, V1: 2 + 3, V2: 2 + 0 | 3 |

These are 20 sums instead of 39. It prints `3`.

#### Java code

```java title="Approach 4: use both symmetries (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());

        int[][] moves = new int[a + 1][b + 1];              // moves[h][w] = fewest cuts for h x w
        for (int h = 1; h <= a; h++) {
            for (int w = 1; w <= b; w++) {
                if (h == w) continue;                       // a square stays 0
                if (w < h && h <= b) {                      // w x h was filled in an earlier row
                    moves[h][w] = moves[w][h];
                    continue;
                }
                int best = Integer.MAX_VALUE;
                for (int k = 1; 2 * k <= h; k++) best = Math.min(best, moves[k][w] + moves[h - k][w]);
                for (int k = 1; 2 * k <= w; k++) best = Math.min(best, moves[h][k] + moves[h][w - k]);
                moves[h][w] = best + 1;                     // + 1 for this cut
            }
        }
        System.out.println(moves[a][b]);
    }
}
```

#### Time complexity

**O(a · b · (a + b))**, the same growth as before with about a quarter of the steps. For `500 500` I counted 31,187,500 sums. At a rough 10^8 simple steps per second, this is about a third of the time limit. If one side is much larger than the other, fewer sizes have a turned partner, and only the first symmetry helps. But then the table is smaller anyway.

#### Space complexity

**O(a · b)**, about 1 MB for the largest input. Rows cannot be thrown away here, because a horizontal cut can reach back to any earlier row.

## 5. Comparison table

a and b = the two sides. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first cut | exponential in a + b | exponential in a + b | O(a + b) call stack |
| 2. Remember each size | O(a · b · (a + b)) | O(a · b · (a + b)) | O(max(a, b)²), calls about a + b deep |
| 3. Fill the table | O(a · b · (a + b)) | O(a · b · (a + b)) | O(a · b) |
| 4. Use both symmetries | O(a · b · (a + b)), about a quarter of the steps | O(a · b · (a + b)) | O(a · b) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first cut | Follows the statement directly | Stops being useful around 8 × 9 | To explain the rule, and for tests |
| 2. Remember each size | Small change to Approach 1; no thought about the order | 166 million method calls for the largest input | If you think in recursions, or if few sizes are needed |
| 3. Fill the table | The shortest fast version | Does each piece of work four times | As the first full solution |
| 4. Use both symmetries | A quarter of the work for three more lines | The copy needs a condition on the column | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Write Approach 3 first and change the loop limits afterwards: that is safer, because you can compare both results. If you leave out the copy and stop only in the middle of the cuts, you have about 62 million sums, which is fine too.

**Is it optimal?** Not proven. No simple formula for the answer is known to me, and I know no lower bound that says all cuts must be tried. For sides up to 500 there is no need for more. In an interview I would say exactly that.

**When another one is better in practice:** Approach 2, if one single size is asked for and the rules forbid many cuts, so that only few sizes can occur.

**Where to stop:** after the symmetries. Do not try to find a rule for the best cut by looking at small results. Section 9 shows two such rules that look right and are wrong.

## 7. Interview script: code it and test it

### What I say while coding

> "The table has a + 1 rows and b + 1 columns, so that the index is the length itself. Row 0 and column 0 are never used."

> "Java fills the array with 0. That's the right value for squares, so I skip them."

> "Before the copy I check two things: w is smaller than h, and column h exists. Without the second check, the input 5 3 would read outside the array."

> "The loops go up to the middle with the middle included: 2 · k ≤ h."

> "`best` starts with the largest `int`. I add 1 only at the end. This is safe, because every size that is not a square has at least one cut: one side is larger than 1, so the loop for this side runs at least once."

### Testing out loud

**Example 1 (normal case), `3 5`:** the table above. It prints `3`. Correct.

**The smallest input, `1 1`:** the only entry is a square and stays 0. It prints `0`. Correct.

**A large square, `500 500`:** the table is filled, but the last entry is a square. It prints `0`. The work is wasted here. An early exit for a = b would be possible, but it is not needed.

**A strip, `1 500`:** only row 1 exists, and only vertical cuts. Each entry is (k − 1) + (w − k − 1) + 1 = w − 1, whatever k is. It prints `499`. Correct: 500 squares and one move less.

**The larger number first, `5 3`:** the rows 1 to 3 are filled with copies where possible. In the rows 4 and 5, h is larger than b = 3, so nothing is copied. For 5 × 3 the sums are H1: 2 + 3, H2: 2 + 0, V1: 4 + 3. The smallest is 2. It prints `3`, as for `3 5`. Correct.

**A cut in the middle, `5 10`:** for V5 the pieces are 5 × 5 and 5 × 5, so the sum is 0. It prints `1`. Correct. With 2 · k < w this cut would be missing.

**The largest square is wrong, `5 6`:** H1: 5 + 2, H2: 2 + 1, V1: 4 + 0, V2: 3 + 4, V3: 3 + 3. V1 is the cut with the 5 × 5 square and has the sum 4. H2 has only 3. It prints `4`. Correct.

**The largest input, `499 500`:** it prints `15`. I can't check this by hand. The table and the recursion with memory give the same number. Always taking the largest square would need 499 moves here.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site. Approach 1 passes the six with a + b ≤ 15, the other six are too large for it.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Straight cuts, one piece per move, moves = squares − 1 |
| By hand | 5 min | 3 × 5 and 5 × 6; the largest square is not always right |
| Recursion | 5 min | All first cuts, independent pieces |
| Table | 7 min | One number per size, order of filling, 1.2 · 10^8 sums |
| Code | 7 min | Two cut loops |
| Symmetries | 4 min | Middle of the side, turned sizes |
| Test | 5 min | `1 1`, `5 10`, `5 3`, `5 6` |
| Challenges and follow-ups | 8 min | Greedy, other rules, other shapes |

**Where the time should go:** into the sentence "after the first cut, the two pieces are independent". It explains why the costs may be added, and the table follows from it.

**If you get stuck:**

1. Write the table for heights and widths up to 4 by hand. Fill each entry from smaller ones.
2. If the order of filling is unclear, write the recursion with memory first. It finds the order by itself.
3. If a result is too large, look for a forgotten kind of cut. Horizontal and vertical cuts are both needed for every size.

## 9. Interviewer challenges

### About other rules

#### Why not cut off the largest possible square each time?

**What they are testing:** whether you test a greedy idea before you believe it.

**How to reason:** look for a small rectangle whose sides are almost equal. What is left after the large square?

**What I say:** "It gives the right answer for 3 × 5, so the example doesn't help. I compared it with the table. The smallest rectangle by area where it fails is 5 × 6. The large square leaves a strip of height 1, and that costs five squares. It ends with 5 moves instead of 4. For 499 × 500 it needs 499 moves, and 15 are enough."

```text
largest square first            best plan
6 squares, 5 moves              5 squares, 4 moves

A A A A A b                     A A A B B B
A A A A A c                     A A A B B B
A A A A A d                     A A A B B B
A A A A A e                     C C D D E E
A A A A A f                     C C D D E E
```

**Nuance:** for very long rectangles the rule seems to work. For all sizes up to 500 where one side is at least three times the other, cutting off a square was among the best first cuts. For twice as long it already fails sometimes, for example for 17 × 36. This is a result of my program and not a proof, so I would not build a solution on it.

#### Can you divide both sides by their greatest common divisor first?

**What they are testing:** whether you ask for a proof when a shortcut looks natural.

**How to reason:** a plan for the small rectangle can be enlarged. Can every plan for the large one be reduced?

**What I say:** "One direction works: I can scale a plan for 17 × 19 up to 34 × 38, so the large one never needs more moves. But it may need fewer. In the large rectangle I can use odd side lengths, and they would be halves in the small one. I ran the table for this: 17 × 19 needs 10 moves, and 34 × 38 only 9. So the shortcut is wrong."

**Nuance:** it is right for many small sizes, such as 5 × 10 and 1 × 2. This makes it dangerous: random small tests would hardly find the mistake.

### About the method

#### Why is it allowed to add the costs of the two pieces?

**What they are testing:** whether you can say why the table works at all.

**How to reason:** can a move in one piece help or hurt the other piece?

**What I say:** "Each move takes one piece and changes only that one. So after the first cut, every later move belongs to exactly one of the two pieces. The order between them doesn't matter. The total is the sum of two separate plans, and it gets smallest when each of them is smallest."

**Nuance:** if one move could cut two pieces at once, for example stacked on top of each other, the pieces would not be independent any more. Then a height and a width would not be enough as a state.

#### Can you save memory by keeping only the last row, as in other grid problems?

**What they are testing:** whether you look at what an entry really reads.

**How to reason:** which rows does a horizontal cut read?

**What I say:** "No. A horizontal cut at k reads the rows k and h − k, and k can be anything. For h = 500 I still need row 1 and row 499. So all rows stay. It's one megabyte, so there's no reason to save."

**Nuance:** the trick with one row works if an entry reads only the row directly above, as in [[nc-minimum-path-sum|Minimum Path Sum]].

## 10. Follow-up questions the interviewer might ask

**"Print the cuts, not only their number."**
Store for each size the best cut: a direction and k. Then start with a × b, print its cut, and go on with both pieces. Same time, O(a · b) more space, and the printing takes one step per piece.

**"The squares may lie anywhere, even if no straight cut can produce them."**
This is a different and much harder problem. The first cut no longer splits it into two smaller rectangles. For 11 × 13, six squares are enough, but straight cuts need at least eight. I checked both numbers with programs. No fast method is known to me: one searches with backtracking, always filling the lowest free corner, which is exponential and works for small sizes only.

**"Each cut costs its length instead of 1."**
Replace the + 1 by the length of the cut: w for a horizontal cut and h for a vertical one. The pieces are still independent. O(a · b · (a + b)) time and O(a · b) space, as before.

**"Many questions with different a and b."**
Fill one table for the largest height and width, and answer each question with one read. 31 million sums for all sizes up to 500, then O(1) per question.

**"Cut a box with three sides into cubes."**
The state gets a third number, and there are three directions for the cut. O(a · b · c · (a + b + c)) time and O(a · b · c) space. With sides up to 50 that is at most about 2 · 10^7 sums.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always taking the largest square.** `5 6` gives `5` instead of `4` (verified). The official example does not show the mistake.
- **Trying only cuts across the longer side.** It looks natural to shorten the longer side. But then `5 6` gives `5` (verified), because the best first cut, into 3 × 6 and 2 × 6, divides the shorter side.
- **Dividing by the greatest common divisor.** `34 38` would give `10` instead of `9` (verified).
- **Counting squares instead of moves.** The number of moves is one smaller than the number of squares. For a = b it must be 0.

### Implementation mistakes

> [!MISTAKE] Leaving out the middle
> With `2 * k < h` and `2 * k < w`, a side of length 2 has no cut at all. Then `best` keeps the largest `int`, and `best + 1` overflows: `1 2` prints `-2147483648` (verified). With integers, write `2 * k <= h` or `k <= h / 2`.

- **Forgetting the + 1.** Then every entry is a sum of zeros, and the program prints `0` for `3 5` (verified).
- **Copying without the check h ≤ b.** `3 5` works, and `5 3` stops with an `ArrayIndexOutOfBoundsException` (verified). Test both orders.
- **Not skipping the squares.** Then 1 × 1 has no cut and gets a wrong value, and `3 5` prints `-2147483634` (verified).
- **Using 0 as "not known" without treating squares first.** In Approach 2 the check for h = w must come before the look into the table. Otherwise squares are worked out again each time.

## 12. Pattern recognition

**The pattern:** two-dimensional dynamic programming over the **size** of an object. The last or first action splits the object into two independent parts, and the entry is the best sum over all places to split.

**Signals in the problem statement:**

- Something is cut or split into two parts of the same kind.
- After the split, the parts do not influence each other.
- The sides are at most a few hundred, so that an additional loop over the place of the cut is possible.
- A greedy rule works for the example, but nobody promises that it is right.

**Related problems in this list:**

- [[nc-integer-break|Integer Break]]: splitting one number instead of a rectangle.
- [[nc-burst-balloons|Burst Balloons]]: an interval is split at the last balloon, with the same three loops.
- [[cses-stick-divisions|Stick Divisions]]: splitting a stick where a greedy method does work.
- [[cses-removal-game|Removal Game]]: a table over intervals, filled by growing length.

**Takeaway:** if a cut leaves two independent parts, try every cut and add up two table entries.

## 13. 60-second revision card

**Key insight:** the first cut leaves two independent rectangles. The answer is 1 plus the best sum of their two answers.

**Invariant:** when h × w is worked out, all sizes with a smaller height (same width) or a smaller width (same height) are final.

**Complexity:** O(a · b · (a + b)) time, about 31 million sums for 500 × 500 with both symmetries. O(a · b) space.

**Code skeleton:**

```java title="Rectangle Cutting with cuts up to the middle"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
        int[][] moves = new int[a + 1][b + 1];
        for (int h = 1; h <= a; h++) {
            for (int w = 1; w <= b; w++) {
                if (h == w) continue;
                int best = Integer.MAX_VALUE;
                for (int k = 1; 2 * k <= h; k++) best = Math.min(best, moves[k][w] + moves[h - k][w]);
                for (int k = 1; 2 * k <= w; k++) best = Math.min(best, moves[h][k] + moves[h][w - k]);
                moves[h][w] = best + 1;
            }
        }
        System.out.println(moves[a][b]);
    }
}
```

**Main traps:**

- Greedy with the largest square fails for 5 × 6.
- Both directions of cuts, for every size.
- Include the middle: 2 · k ≤ h.
- Squares are 0 and must be skipped.
- Copy a turned size only if its column exists.

**What to say in one breath:** "A piece that isn't a square needs a first cut, and the two parts are independent. So for each size I try all horizontal and vertical cuts and take 1 plus the smallest sum of two table entries. I fill the table by growing height and width. A cut beyond the middle repeats an earlier one, and a turned rectangle has the same answer, so about 31 million sums are enough."
