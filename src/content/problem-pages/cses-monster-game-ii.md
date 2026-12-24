---
problemId: cses-monster-game-ii
title: Monster Game II
source: cses
sourceUrl: https://cses.fi/problemset/task/2085
difficulty: hard
patterns: [advanced, li-chao-tree, dynamic-programming, convex-hull-trick, divide-and-conquer]
relatedLessons: [a11-1d-dp, a12-segment-trees, a3-binary-search, a3-merge-sort, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

A game has n levels with one monster each. Monster i has the strength s_i. You have a skill factor f, and a smaller one is better: killing a monster of strength s takes s · f time. After you kill monster i, your skill factor is f_i, whatever it was before.

On the levels 1 to n − 1 you may kill the monster or walk past it for free. The monster on level n must be killed. You start with the factor x. Print the smallest possible total time.

The strengths and the factors come in any order. A later monster can be weaker, and a kill can make your skill worse.

**Example 1** (the CSES example)

- Input: n = 5, x = 100, strengths `50 20 30 90 30`, new factors `60 20 20 10 90`
- Output: `2600`
- Why: kill monster 2 for 20 · 100 = 2000. The factor is now 20. Kill monster 5 for 30 · 20 = 600.

**Example 2** (an extra example)

- Input: n = 6, x = 12, strengths `2 8 6 3 1 7`, new factors `7 6 1 5 9 11`
- Output: `71`
- Why: kill monster 4 for 3 · 12 = 36 and monster 6 for 7 · 5 = 35. Monster 5 would be cheap with 1 · 5, but it would leave you with the bad factor 9.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x ≤ 10^6.
- 1 ≤ s_i, f_i ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you have solved the version with sorted levels, find out first which steps of that solution break.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the correct solution that compares about n²/2 pairs of levels.
3. Look at its formula. What does an earlier level offer to all later levels?
4. List the operations that a data structure must support, and the order in which they come.
5. Test with both examples, with n = 1, and with values of 10^6.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Let time[i] be the smallest total time at the moment when monster i is dead. If j was the kill before it, then time[i] = time[j] + f_j · s_i. For a fixed j, look at this as a function of s_i.

> [!HINT] Hint 2: the kind of tool you need
> Each finished level gives a straight line. Each new level asks for the lowest line at one place. Lines and questions alternate, and neither slopes nor places are sorted. The places are whole numbers from 1 to 10^6. A tree over these places that stores one line per node can do it. It is called a Li Chao tree.

> [!HINT] Hint 3: almost the whole plan
> Each node stands for a range of places and holds one line. To add a line, compare it with the stored line at the middle place. The lower one stays. The other one can still be lower on one side only: compare both at the two ends to find out which, and go to that child. To ask for a place, walk from the root down to its leaf and take the minimum of all heights on the way. Fill all nodes with the start line x · s first. Then for each level: ask, store time[i], add the line.

**Check yourself before revealing the walkthrough**

- [ ] The examples give 2600 and 71
- [ ] n = 1 gives s_1 · x
- [ ] One monster of strength 10^6 with x = 10^6 gives 1000000000000
- [ ] I can say why the losing line has to go to one side only
- [ ] I can say how many nodes one level touches

## 3. Interview script: understand the problem (≈4 min)

**Me:** A kill replaces my factor, even if the new one is worse?

**Interviewer:** Yes. The rules are the same for every monster.

**Me:** Then walking past can be better even if the kill is almost free. Let me calculate Example 2 with a few plans.

```text
level         1    2    3    4    5    6
strength      2    8    6    3    1    7
new factor    7    6    1    5    9   11

only level 6           7*12                 = 84
levels 1, 6            2*12 + 7*7           = 73
levels 4, 6            3*12 + 7*5           = 71   best
levels 3, 6            6*12 + 7*1           = 79
levels 4, 5, 6         3*12 + 1*5 + 7*9     = 104
```

**Me:** Monster 3 gives the best factor of all, but it is expensive to kill. Monster 1 is cheap, but its factor is only 7. So it's always a trade between the price now and the factor for later.

**Interviewer:** Do you know the version in which both lists are sorted?

**Me:** Yes. There I can keep the useful lines in a queue. New lines enter at one end, because the factors only get better, and old ones leave at the other end, because the monsters only get stronger. Here neither is true. A line may have to go anywhere, and the next question may be anywhere.

**Interviewer:** So what do you need?

**Me:** A structure with two operations, mixed: add a line, and ask for the lowest line at a place. And I can't collect all lines first, because each line depends on the answer to a question.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 2 · 10^10 pairs are too many. I need about log n or log s steps per level. |
| s_i ≤ 10^6, whole numbers | The places at which I ask form a small range. A tree over it has about two million nodes. |
| f_i, x ≤ 10^6 | One kill takes up to 10^12, so I need `long`. |
| No order is given | Neither the slopes nor the places are sorted. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A worse factor replaces a better one too | I must not keep the minimum of the factors. |
| Walking past is free | The time depends only on the chain of kills. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the total time is needed | I store no plan. |
| I may allocate about 10 MB | The limit of 512 MB leaves much more room than that. |

### Edge cases I will keep in mind

- One level only.
- All factors equal.
- Monsters that get weaker while the factors get worse, so an early kill never helps.
- Several cheap monsters in the middle, of which only one should be killed.
- The largest values.

## 4. Think out loud: from first idea to best solution

> "Trying all sets of kills is exponential. The last kill decides everything, so a table with n²/2 steps is enough. In this table each earlier level is a straight line. The sorted version keeps the lowest border in a queue, but here lines and questions come in any order. So I look for a structure that doesn't need an order."

### Approach 1: Kill or walk past, try both (too slow)

#### What I say out loud

> "At each level I try both choices and take the cheaper one. On the last level I have to kill."

#### Intuition

A plan is a yes or no for each level except the last. The function gets the level and the skill, and returns the time for the rest.

```mermaid title="All calls for x = 12, strengths 1 8 1, factors 7 8 12"
flowchart TD
    A["level 1, skill 12: 12"] -- "kill, 12" --> B["level 2, skill 7: 7"]
    A -- "walk past" --> C["level 2, skill 12: 12"]
    B -- "kill, 56" --> D["level 3, skill 8: 8"]
    B -- "walk past" --> E["level 3, skill 7: 7"]
    C -- "kill, 96" --> F["level 3, skill 8: 8"]
    C -- "walk past" --> G["level 3, skill 12: 12"]
```

The number behind the colon is the returned time. Notice the two equal calls for level 3 with skill 8: after a kill of monster 2, it doesn't matter what came before.

#### Algorithm

1. `tryBoth(level, skill)`: the kill takes `s[level] * skill`.
2. On level n, return that.
3. Otherwise return the minimum of the kill time plus `tryBoth(level + 1, f[level])`, and `tryBoth(level + 1, skill)`.

#### Why it is correct

Each plan is visited once. What comes later depends only on the level and the current skill, so the best rest can be added to the kill time.

#### Dry run

x = 12, strengths `1 8 1`, factors `7 8 12`.

| Call | Kill | Walk past | Returns |
|---|---|---|---|
| level 3, skill 8 | 1 · 8 = 8 | not allowed | 8 |
| level 3, skill 7 | 1 · 7 = 7 | not allowed | 7 |
| level 2, skill 7 | 56 + 8 = 64 | 7 | 7 |
| level 3, skill 12 | 1 · 12 = 12 | not allowed | 12 |
| level 2, skill 12 | 96 + 8 = 104 | 12 | 12 |
| level 1, skill 12 | 12 + 7 = 19 | 12 | 12 |

The call for level 3 with skill 8 happens twice. In total there are 7 calls.

#### Java code

```java title="Approach 1: kill or walk past, try both (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] s, f;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int x = read(in);
        s = new int[n + 1];                                 // levels 1..n
        f = new int[n + 1];
        for (int i = 1; i <= n; i++) s[i] = read(in);
        for (int i = 1; i <= n; i++) f[i] = read(in);
        System.out.println(tryBoth(1, x));
    }

    /** The minimum time for the levels level..n, if I enter with this skill. */
    static long tryBoth(int level, long skill) {
        long kill = s[level] * skill;
        if (level == n) return kill;                        // the last monster must be killed
        return Math.min(kill + tryBoth(level + 1, f[level]), tryBoth(level + 1, skill));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another. It is much faster than `Scanner`, which matters for the 400,002 numbers of a large test.

#### Time complexity

**O(2^n)**: 2^n − 1 calls. By the rough rule of 10^8 simple steps per second, about 26 levels take a second.

#### Space complexity

**O(n)** for the recursion.

#### The bridge to the next approach

> "My skill is always x or the factor of one earlier monster. So on each level there are only a few different questions, and I ask them again and again. What identifies the situation is the last kill. I store one number per last kill."

### Approach 2: A table over the last kill (too slow)

#### What I say out loud

> "time[i] is the smallest total time at the moment when monster i is dead. The kill before it was some j < i, so my skill was f_j. I try all j."

#### Intuition

This is [[a11-1d-dp|dynamic programming]] with one state per level. The start is a level 0 with the time 0 and the factor x.

```text
time[i]  =  min over j < i of   time[j]  +  f[j] * s[i]
                                start       slope * place
```

The words below the formula are the view that I'll need next. For a fixed j, this is a straight line.

#### Algorithm

1. Set `f[0] = x` and `time[0] = 0`.
2. For i = 1 to n: `time[i]` is the minimum of `time[j] + s[i] * f[j]` over j = 0 to i − 1.
3. Print `time[n]`.

#### Why it is correct

The best plan that ends with killing i has a last kill j before it, or j = 0. Its part up to j must take time[j], because a faster one could replace it: the skill after j is f_j in any case. The loop tries this j. And every candidate is a real plan.

#### Dry run

Example 2: x = 12, strengths `2 8 6 3 1 7`, factors `7 6 1 5 9 11`.

| i | s_i | Candidates for j = 0, 1, 2, … | time[i] |
|---|---|---|---|
| 1 | 2 | 24 | 24 |
| 2 | 8 | 96, 80 | 80 |
| 3 | 6 | 72, 66, 116 | 66 |
| 4 | 3 | 36, 45, 98, 69 | 36 |
| 5 | 1 | 12, 31, 86, 67, 41 | 12 |
| 6 | 7 | 84, 73, 122, 73, 71, 75 | 71 |

The winners are j = 0, 1, 1, 0, 0, 4. They jump forward and back. In the sorted version they only move forward.

#### Java code

```java title="Approach 2: a table over the last kill (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), x = read(in);
        int[] s = new int[n + 1], f = new int[n + 1];       // levels 1..n
        f[0] = x;                                           // "level 0": the skill at the start
        for (int i = 1; i <= n; i++) s[i] = read(in);
        for (int i = 1; i <= n; i++) f[i] = read(in);
        System.out.println(allPairs(n, s, f));
    }

    /** time[i] = minimum time up to the moment when monster i is dead. */
    static long allPairs(int n, int[] s, int[] f) {
        long[] time = new long[n + 1];                      // time[0] = 0: nothing is killed yet
        for (int i = 1; i <= n; i++) {
            time[i] = Long.MAX_VALUE;
            for (int j = 0; j < i; j++) {                   // j = the kill before i
                time[i] = Math.min(time[i], time[j] + (long) s[i] * f[j]);
            }
        }
        return time[n];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)**: n(n + 1)/2 candidates, about 2 · 10^10 for n = 200,000. That takes minutes.

#### Space complexity

**O(n)** for `time` and the input.

#### The bridge to the next approach

> "Each level asks: which line is the lowest at my place s_i? Then it adds one line itself. For sorted slopes and places I know a fast way from [[cses-monster-game-i|Monster Game I]]: a queue with the lowest border. Let me see what happens if I use that program here."

```text
Example 2                          prints
Monster Game I, moving pointer         73
Monster Game I, binary search          75
correct                                71
```

> "Both are wrong. The pointer never goes back, but the winners do. And a new line isn't always the flattest, so it can't always go to the end.
>
> I could keep the border in a sorted set and insert in the middle. That works, but it is fiddly. What else do I know? The places are whole numbers up to 10^6. And two lines cross at most once. So one comparison in the middle of a range tells me the winner for at least one half of it. I'd like to use that."

### Approach 3: Li Chao tree (recommended)

#### What I say out loud

> "I build a binary tree over the places 1 to 10^6. Each node stands for a range and holds one line. A new line meets the stored line at the middle place. The lower one stays. The other one can only be lower on one side, so I send it there, and the same happens again with half the range. A question walks from the root to its leaf and takes the minimum of the lines on the way. Both take at most 20 steps down."

#### Intuition

**One comparison settles half of the places.** Compare two lines at the middle place mid. Call the lower one W (winner) and the other one L (loser). The difference L − W is a straight line too, and it is at least 0 at mid.

```text
place                1    2    3    4    5    6    7    8
line 0: 12s         12   24   36   48   60   72   84   96
line 1: 7s + 24     31   38   45   52   59   66   73   80
line 1 - line 0     19   14    9    4   -1   -6  -11  -16
                                   mid
```

At mid = 4, line 0 wins. The difference falls from left to right, so to the left of mid line 1 has no chance. To the right it may win, and it does from place 5 on. So the loser goes to the right half.

There are three cases for the loser:

- It is lower at the left end: it goes to the left child.
- It is lower at the right end: it goes to the right child.
- It is lower at neither end: it is never lower in this range. Throw it away.

It can't be lower at both ends. A line that is below another one at both ends is below it everywhere between, also at mid.

**The tree.** It has the shape of a [[a12-segment-trees|segment tree]]: node 1 stands for all places, and node v has the children 2v and 2v + 1 for the left and the right half. This is a **Li Chao tree**. The page [[cses-lines-and-queries-i|Lines and Queries I]] teaches the same tree for a maximum.

The line in a node is the one that won the meeting in the middle. It isn't always the best line for the whole range. Other lines may be better at some places, and then they hang further down. That is why a question looks at every node on its path.

**The start line fills every node.** Line 0 is there from the beginning, and it counts for all places. If every node holds line 0 at the start, no node is ever empty, and no special case is needed. In Java, a new `int` array is full of zeros anyway.

**Example 2 on a small tree.** The pictures use the places 1 to 8. The program uses 1 to 10^6. After level 5, the nodes hold:

```mermaid title="Example 2 on the places 1 to 8: the line in each node when level 6 asks"
flowchart TD
    N1["node 1, places 1..8: line 0"] --> N2["node 2, places 1..4: line 0"]
    N1 --> N3["node 3, places 5..8: line 1"]
    N3 --> N6["node 6, places 5..6: line 5"]
    N3 --> N7["node 7, places 7..8: line 4"]
    N7 --> N14["node 14, place 7: line 0"]
    N7 --> N15["node 15, place 8: line 3"]
```

Level 6 has the strength 7. Its path is node 1, 3, 7, 14 with the heights 84, 73, 71 and 84. The minimum is 71, from line 4. Notice that the best line for place 7 hangs in node 7, not at the root and not in the leaf.

#### Algorithm

**Add line j.** Start with node 1 and the range 1..10^6.

1. Let mid be the middle of the range. If line j is lower than the stored line at mid, swap them. Now j is the loser.
2. If j is lower at lo, go to the left child with the range lo..mid.
3. Otherwise, if j is lower at hi, go to the right child with the range mid + 1..hi.
4. Otherwise stop. This line isn't needed here.

**Ask for the place p.** Walk from node 1 to the leaf of p and take the minimum of the heights at p.

**The game.** Set line 0 to slope x and start 0. For i = 1 to n: `time[i] = lowest(s[i])`, then add line i with the slope f_i and the start time[i]. Print `time[n]`.

```mermaid title="One meeting in node v: who stays, and where the loser goes"
flowchart TD
    A["compare both lines at mid"] --> B["the lower one stays in node v"]
    B --> C{"is the loser lower at lo?"}
    C -- yes --> D["loser goes to node 2v, range lo..mid"]
    C -- no --> E{"is the loser lower at hi?"}
    E -- yes --> F["loser goes to node 2v + 1, range mid + 1..hi"]
    E -- no --> G["throw the loser away"]
```

#### Why it is correct

**The formula** is the one from Approach 2. So I only have to show that `lowest(p)` is the minimum over all lines added so far.

**Invariant:** for every place p, the minimum on the path from the root to p is the minimum of all lines so far at p. At the start all nodes hold line 0, and it is the only line.

While line j is on its way, it is in my hand and the current node stands for lo..hi. I extend the invariant: for the places in lo..hi, the line in my hand counts too.

- **Swap:** both lines count for all places in lo..hi, before and after. Nothing changes.
- **Go left:** let d(p) be the height of the loser minus the height of the winner. This is a straight line with d(mid) ≥ 0 and d(lo) < 0. So d rises, and d(p) ≥ 0 for all p from mid on. In the right half the loser can be forgotten.
- **Go right:** d(mid) ≥ 0 and d(hi) < 0, so d falls, and d(p) ≥ 0 for all p up to mid.
- **Throw away:** d(lo) ≥ 0 and d(hi) ≥ 0, so d ≥ 0 everywhere between them.
- **What about the line that was in the child before?** It isn't overwritten. The arriving line meets it, and the same rules hold there.

**The loop ends.** Each step moves to a smaller range. In a range with one place, lo = mid = hi. The loser isn't lower at mid, so it is thrown away.

**The order of the steps is right.** Level i asks before its own line is added, so it only sees lines of earlier levels.

**The 30-second version to say to the interviewer:**

> "Every earlier kill j is a line: start time j, slope f j. A level asks for the lowest line at its strength. In the tree, each node keeps the line that wins at its middle. When two lines meet, the loser minus the winner is a straight line that isn't negative in the middle, so it can be negative on one side only. I send the loser there. So nothing that could be the minimum gets lost, and all lines that matter for a place lie on the path to it. The path has at most 21 nodes."

#### Dry run

Example 2 on the places 1 to 8. "52 : 48" means that the line in my hand has the height 52 and the stored one 48.

| Level | Question: heights on the path | time | Adding the line |
|---|---|---|---|
| 1, s = 2 | 24, 24, 24, 24 | 24 | node 1, mid 4: 52 : 48; lower at hi (80 : 96), go right. Node 3, mid 6: 66 : 72, swap; line 0 is lower at neither end, stop |
| 2, s = 8 | 96, 80, 96, 96 | 80 | node 1: 104 : 48; lower at neither end, stop |
| 3, s = 6 | 72, 66, 72, 72 | 66 | node 1: 70 : 48, go right. Node 3: 72 : 66, lower at hi (74 : 80), go right. Node 7, mid 7: 73 : 84, swap; line 0 stops |
| 4, s = 3 | 36, 36, 36, 36 | 36 | node 1: 56 : 48, right. Node 3: 66 : 66, right. Node 7: 71 : 73, swap; line 3 is lower at hi (74 : 76), right. Node 15: 74 : 96, swap; line 0 stops |
| 5, s = 1 | 12, 12, 12, 12 | 12 | node 1: 48 : 48, right. Node 3: 66 : 66, lower at lo (57 : 59), go left. Node 6, mid 5: 57 : 60, swap; line 0 stops |
| 6, s = 7 | 84, 73, 71, 84 | 71 | node 1: 115 : 48; lower at neither end, stop |

Level 4 is the interesting one. Its line takes node 7 from line 3, and line 3 has to move on. It is still the lowest at place 8, and it ends in the leaf of this place.

On the real tree with the places 1 to 10^6, the middle of the root is 500,000. There the flattest line wins, so line 3 sits in the root in the end, line 4 in node 2, line 1 in node 4 and line 5 in node 8. All other nodes still hold line 0. The times are the same.

#### Java code

```java title="Approach 3: Li Chao tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LAST = 1_000_000;                      // the largest strength
    static int[] lineOf;                                    // node v holds the line of level lineOf[v]
    static long[] time;                                     // the start of line j
    static int[] f;                                         // the slope of line j

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), x = read(in);
        int[] s = new int[n + 1];                           // levels 1..n
        f = new int[n + 1];
        time = new long[n + 1];
        lineOf = new int[1 << 21];                          // all 0: every node holds line 0, the start
        f[0] = x;
        for (int i = 1; i <= n; i++) s[i] = read(in);
        for (int i = 1; i <= n; i++) f[i] = read(in);
        for (int i = 1; i <= n; i++) {
            time[i] = lowest(s[i]);
            add(i);
        }
        System.out.println(time[n]);
    }

    /** The height of line j at the place p. */
    static long value(int j, int p) {
        return time[j] + (long) f[j] * p;
    }

    /** Hang line j into the tree. */
    static void add(int j) {
        int v = 1, lo = 1, hi = LAST;
        while (true) {
            int mid = (lo + hi) / 2;
            if (value(j, mid) < value(lineOf[v], mid)) {    // the new line wins in the middle: swap
                int old = lineOf[v];
                lineOf[v] = j;
                j = old;
            }
            // Now j is the line that does not win in the middle. Where can it still win?
            if (value(j, lo) < value(lineOf[v], lo)) {
                v = 2 * v;                                  // only on the left
                hi = mid;
            } else if (value(j, hi) < value(lineOf[v], hi)) {
                v = 2 * v + 1;                              // only on the right
                lo = mid + 1;
            } else {
                return;                                     // nowhere: this line is never needed
            }
        }
    }

    /** The lowest height of all lines at the place p. */
    static long lowest(int p) {
        long best = Long.MAX_VALUE;
        int v = 1, lo = 1, hi = LAST;
        while (true) {
            best = Math.min(best, value(lineOf[v], p));
            if (lo == hi) return best;
            int mid = (lo + hi) / 2;
            if (p <= mid) {
                v = 2 * v;
                hi = mid;
            } else {
                v = 2 * v + 1;
                lo = mid + 1;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log S)** for S = 10^6 places. The tree has at most 21 levels, because 10^6 places need 20 halvings.

- A question visits at most 21 nodes and computes one height in each.
- Adding a line visits at most 21 nodes and computes at most six heights in each.

For n = 200,000 that is at most 8.4 · 10^6 node visits. Adding is usually much cheaper. For random levels I counted 247,258 visits for all 200,000 lines together, about 1.2 per line. For an input in which many lines matter, it was 1,138,033. The questions took 4.19 million visits in both cases, because they always go down to a leaf.

#### Space complexity

**O(S + n)**: the tree is an `int` array with 2^21 places, about 8 MB. It holds level numbers. The lines themselves are the arrays `time` and `f`.

#### The bridge to the next approach

> "This is what I'd hand in. One thing is worth noting: all levels are known from the start. Only the times are not. So I could also split the levels into halves, finish the first half, and hand its lines to the second half in sorted order. Then the simple queue idea from the sorted version works again."

### Alternative: Divide and conquer over the levels

#### What I say out loud

> "I solve the left half of the levels completely. Then its lines are all known. I build their lower border and use it for all levels of the right half at once. For that I need the lines sorted by slope and the right half sorted by strength. Then I solve the right half. Both orders come from merging, so there is one factor log n."

#### Intuition

A level needs the lines of all earlier levels. Cut the levels into halves: for a level in the right half, the earlier levels are the whole left half and a part of the right half. The first part can be handled in one go, and the second part is a smaller problem of the same kind.

```text
levels 0..6 of Example 2 (level 0 is the start)

0  1  2  3 | 4  5  6      solve 0..3, then hand the lines 0..3 to 4..6
0  1 | 2  3                  inside: hand 0..1 to 2..3
            4  5 | 6         then: hand 4..5 to 6
```

Notice that level 6 gets its lines in two portions: 0..3 from the first cut, and 4..5 from the last one. Together these are all earlier levels.

#### Algorithm

1. Sort all levels by strength once.
2. `solve(lo, hi)`: if lo = hi, the time is final; stop.
3. Split the levels, sorted by strength, into the left and the right half, and keep the order.
4. Solve the left half. Now its levels are sorted by slope as well.
5. Build the lower border of the left half. For parallel lines, keep the one with the lower start.
6. Go through the right half by rising strength with a pointer on the border. Update each `time[i]` with the minimum.
7. Solve the right half. Then merge both halves by falling slope.

#### Why it is correct

When `solve(lo, hi)` starts, every level in lo..hi has seen all lines before lo. That holds at the top, because there are none. The left half gets the same promise. After it is finished, step 6 gives the lines lo..mid to the right half, so the right half has seen all lines before mid + 1. So the promise holds for the call in step 7 too. A single level has seen all earlier lines, so its time is final.

The border and the pointer are right for the same reason as in [[cses-monster-game-i|Monster Game I]]: within one step, slopes fall and places rise.

#### Dry run

Example 2. L0 to L6 are the lines of the levels, and level 0 is the start.

| Lines → levels | Border | What the levels get | Known times 1..6 |
|---|---|---|---|
| 0 → 1 | L0 | level 1: 24 | 24, –, –, –, –, – |
| 0..1 → 2..3 | L0, L1 | level 3: 66 (L1), level 2: 80 (L1) | 24, 80, 66, –, –, – |
| 2 → 3 | L2 | level 3: 116, stays 66 | 24, 80, 66, –, –, – |
| 0..3 → 4..6 | L0, L1, L3 | level 5: 12 (L0), level 4: 36 (L0), level 6: 73 (L3) | 24, 80, 66, 36, 12, 73 |
| 4 → 5 | L4 | level 5: 41, stays 12 | 24, 80, 66, 36, 12, 73 |
| 4..5 → 6 | L5, L4 | level 6: 71 (L4) | 24, 80, 66, 36, 12, 71 |

In the fourth row, the levels are visited by strength: 5, 4, 6. So the pointer moves only to the right. The time 73 of level 6 is not final yet, since the lines 4 and 5 are still missing.

#### Java code

```java title="Alternative: divide and conquer over the levels"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] s, f;
    static long[] time;                                     // time[j] = start of line j, f[j] = its slope
    static int[] byStrength, bySlope, spare, line;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), x = read(in);
        s = new int[n + 1];                                 // levels 1..n
        f = new int[n + 1];
        f[0] = x;                                           // "level 0": the skill at the start
        for (int i = 1; i <= n; i++) s[i] = read(in);
        for (int i = 1; i <= n; i++) f[i] = read(in);
        time = new long[n + 1];
        for (int i = 1; i <= n; i++) time[i] = Long.MAX_VALUE;
        spare = new int[n + 1];
        line = new int[n + 1];
        byStrength = new int[n + 1];
        bySlope = new int[n + 1];
        for (int i = 0; i <= n; i++) byStrength[i] = bySlope[i] = i;
        sortByStrength(0, n);
        solve(0, n, byStrength);
        System.out.println(time[n]);
    }

    /** Sort byStrength[lo..hi] by rising strength (merge sort). */
    static void sortByStrength(int lo, int hi) {
        if (lo == hi) return;
        int mid = (lo + hi) / 2;
        sortByStrength(lo, mid);
        sortByStrength(mid + 1, hi);
        int a = lo, b = mid + 1;
        for (int k = lo; k <= hi; k++) {
            boolean left = b > hi || a <= mid && s[byStrength[a]] <= s[byStrength[b]];
            spare[k] = left ? byStrength[a++] : byStrength[b++];
        }
        System.arraycopy(spare, lo, byStrength, lo, hi - lo + 1);
    }

    /**
     * Finish time[lo..hi]; all lines before lo have been applied. order[lo..hi] holds these levels by rising
     * strength. Afterwards bySlope[lo..hi] holds them by falling slope.
     */
    static void solve(int lo, int hi, int[] order) {
        if (lo == hi) return;                               // nothing is missing: time[lo] is final
        int mid = (lo + hi) / 2;
        int a = lo, b = mid + 1;                            // split by level, and keep the order by strength
        for (int k = lo; k <= hi; k++) {
            if (order[k] <= mid) spare[a++] = order[k];
            else spare[b++] = order[k];
        }
        System.arraycopy(spare, lo, order, lo, hi - lo + 1);
        solve(lo, mid, order);
        apply(lo, mid, hi, order);
        solve(mid + 1, hi, order);
        merge(lo, mid, hi);
    }

    /** Use the finished levels lo..mid as lines for the levels mid + 1..hi. */
    static void apply(int lo, int mid, int hi, int[] order) {
        int size = 0;
        for (int k = lo; k <= mid; k++) {
            int c = bySlope[k];
            if (size > 0 && f[line[size - 1]] == f[c]) {    // parallel: keep the lower one
                if (time[line[size - 1]] <= time[c]) continue;
                size--;
            }
            while (size >= 2 && useless(line[size - 2], line[size - 1], c)) size--;
            line[size++] = c;
        }
        int at = 0;
        for (int k = mid + 1; k <= hi; k++) {
            int i = order[k];
            while (at + 1 < size && value(line[at + 1], s[i]) <= value(line[at], s[i])) at++;
            time[i] = Math.min(time[i], value(line[at], s[i]));
        }
    }

    /** Is the line b, between the steeper line a and the flatter line c, never needed? */
    static boolean useless(int a, int b, int c) {
        return (time[c] - time[b]) * (f[a] - f[b]) <= (time[b] - time[a]) * (f[b] - f[c]);
    }

    static long value(int j, int p) {
        return time[j] + (long) f[j] * p;
    }

    /** Merge the two halves of bySlope, both by falling slope. */
    static void merge(int lo, int mid, int hi) {
        int a = lo, b = mid + 1;
        for (int k = lo; k <= hi; k++) {
            boolean left = b > hi || a <= mid && f[bySlope[a]] >= f[bySlope[b]];
            spare[k] = left ? bySlope[a++] : bySlope[b++];
        }
        System.arraycopy(spare, lo, bySlope, lo, hi - lo + 1);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** On each of about 18 depths, every level is split, merged, put on a border and asked about once. The border loop removes each line at most once. The first sort is a merge sort with O(n log n) too.

#### Space complexity

**O(n)**: seven arrays with n + 1 entries, and O(log n) for the recursion. It doesn't depend on the size of the strengths.

## 5. Comparison table

n = number of levels, S = 10^6 = largest strength. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both choices | O(2^n) | O(2^n) | O(n) recursion |
| 2. Table over the last kill | O(n²) | O(n²) | O(n) |
| 3. Li Chao tree | O(n log S) | O(n log S) | O(S + n) |
| Alternative: divide and conquer | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both choices | Follows the rules directly | Useless above about 25 levels | To check other programs |
| 2. Table over the last kill | Five lines | 2 · 10^10 steps for the largest n | If n is at most a few thousand |
| 3. Li Chao tree | Short; no order needed; levels may arrive one by one | The range of the places must be known | The answer in an interview |
| Alternative: divide and conquer | Works for any size of strengths; uses only sorting and a queue | More code; all strengths must be known first | If the places are huge or not whole numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the table, say that each earlier level is a line, and name the two operations. Then explain the meeting of two lines with a sketch.

**Is it optimal?** Reading the input takes O(n) in the worst case, so Ω(n) is a lower bound. I don't know a linear solution for unsorted input. With at most 21 nodes per question, there is little to gain.

**When another one is better in practice:** if both lists are sorted, the queue from [[cses-monster-game-i|Monster Game I]] is linear. If the strengths were up to 10^18, I'd build the tree over the sorted different strengths, or use the alternative.

**Where to stop:** after Approach 3. The alternative is worth one or two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "A node stores only the number of a level. The line is then `time[j]` and `f[j]`. That's one `int` per node."

> "All nodes start with 0, and line 0 is the start of the game. So no node is empty."

> "In `add` I first decide the middle, then I look at the two ends. I compare with `<` everywhere, so equal lines stop at once."

> "Order matters in the main loop: first ask, then add."

> "Heights: time[j] is at most 10^12, because I can walk to j directly. f_j · p is at most 10^12 too. So every height is at most 2 · 10^12."

> "The largest node number: the depth is at most 20, so it's below 2^21."

### Testing out loud

**A normal case, Example 1:** the times are 5000, 2000, 2600, 3800 and 2600. For level 5, line 2 has the height 2000 + 20 · 30 = 2600. It prints `2600`. Correct.

**One level, `1 7`, strength 5, factor 3:** all nodes on the path hold line 0, with the height 35. It prints `35`. Correct.

**All factors equal, x = 5, strengths `4 2 3`, factors `5 5 5`:** each new line is parallel to line 0 and higher. It is thrown away at the root. The times are 20, 10, 15. It prints `15`. Correct.

**Weaker monsters and worse factors, x = 2, strengths `9 5 1`, factors `4 6 8`:** every new line is steeper than line 0 and starts higher, so it is thrown away. The times are 18, 10, 2. It prints `2`. Correct.

**Two cheap monsters in the middle, x = 10, strengths `8 1 1 8`, factors `9 6 2 1`:** the times are 80, 10, 10, 26. The last one is 10 + 8 · 2, so monster 3 is killed directly from the start. Killing monster 2 as well would give 10 + 6 + 16 = 32. It prints `26`. Correct.

**The largest values, x = 10^6, strengths `1 1000000 1000000`, factors `1000000 1000000 1`:** the times are 10^6, 10^12 and 10^12. It prints `1000000000000`. Correct.

**Official tests:** the site stores two small CSES tests for this problem, both with n = 100. Approaches 2 and 3 and the alternative pass them. Approach 1 can't finish 100 levels. I also compared all programs with a search over all sets of kills on 1,500 random inputs, and the fast ones on inputs with n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Factor is replaced, no order, one example by hand |
| Table over the last kill | 5 min | State, formula, cost |
| Lines and operations | 4 min | Fix j, name "add a line" and "lowest at a place" |
| Two lines meet | 7 min | Sketch, three cases for the loser |
| Tree | 5 min | Path of a question, start line in all nodes |
| Code | 9 min | `add`, `lowest`, main loop |
| Test | 5 min | Example, one level, equal factors |
| Challenges and follow-ups | 5 min | Proof, large strengths |
| Reserve | 1 min | |

**Where the time should go:** into the meeting of two lines. After that, the code is a translation of the three cases.

**If you get stuck:**

1. If you know the sorted version, say which two facts it needs, and which of them is missing. That leads to the two operations.
2. If the tree doesn't come back to you, take two lines and a range of 8 places. Compare them at the middle and ask what is still open.
3. As a fallback, collect lines in blocks of about √n and build a sorted border per block. That is slower, but it uses only what you know from the sorted version.

## 9. Interviewer challenges

### About the idea

#### Why does the losing line have to go to one side only?

**What they are testing:** whether you can prove the step that makes the tree fast.

**How to reason:** look at the difference of the two lines.

**What I say:** "The loser minus the winner is a straight line. In the middle it isn't negative. To be negative on the left it has to rise, and to be negative on the right it has to fall. It can't do both. So the loser can win at some places on one side at most. If it went to both sides, adding a line would cost as much as visiting the whole tree."

**Nuance:** this needs only that two functions change their order at most once. So the tree also works for other families of curves with that property.

#### Why must a question look at all nodes on the path, and not only at the last one?

**What they are testing:** what a node really stores.

**How to reason:** find a place whose best line stays high up in the tree.

**What I say:** "A line stops as soon as it wins the middle of a range. It isn't copied to the children. In my small tree, level 6 asks for place 7. The best line is in node 7, but the leaf holds line 0. If I read only the leaf, Example 2 gives 84 instead of 71. I tried it."

**Nuance:** reading only the root gives 123. No single node is enough.

#### Could you use the queue from the sorted version after sorting the levels?

**What they are testing:** whether you see the dependency between the levels.

**How to reason:** what would sorting by strength do to "j before i"?

**What I say:** "Not directly. The order of the levels is part of the problem: a kill only helps later levels. If I sort by strength, a level could use a line from the future, or one whose time isn't known yet. Divide and conquer repairs this. It sorts only inside a half that is already finished."

**Nuance:** that is the alternative on this page. It has the same order of running time but needs more code.

### About the limits

#### What if the strengths go up to 10^18?

**What they are testing:** whether the solution depends on a lucky limit.

**How to reason:** which places are ever asked?

**What I say:** "Only the n strengths are asked. I sort the different ones and build the tree over their positions. A node then compares lines at real strengths, taken from the sorted list. The proof doesn't need equal distances between places. It takes O(n log n) time and O(n) space."

**Nuance:** the products would then need more than 64 bits. With strengths of 10^18 and factors of 10^6 I'd need `BigInteger` or a pair of numbers.

## 10. Follow-up questions the interviewer might ask

**"What if both lists are sorted?"**
Then new lines go to the end and old ones leave at the front. A queue is enough: O(n) time and space. See [[cses-monster-game-i|Monster Game I]].

**"What if only the factors are sorted?"**
Keep the lower border in a list, and use binary search for each question. A new parallel line must replace the old one if it starts lower. O(n log n) time and O(n) space.

**"A kill i is only useful for the levels up to e_i."**
Then line i counts only for later levels up to e_i. That is a range of time, so I'd put each line into the nodes of a segment tree over the levels and give each of these nodes a border. O(n log² n) time with a search per node, and O(n log n) space.

**"Print the killed levels."**
Let `lowest` return the number of the best line instead of its height. Store it in `from[i]` and follow it back from n. The time stays O(n log S), with O(n) more space.

**"The levels arrive one by one, and I want time[i] after each."**
Approach 3 does that already. It never looks at a later level. O(log S) per level. The alternative can't do it.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the program for sorted levels.** For Example 2, the version with the pointer prints 73 and the one with binary search prints 75, instead of 71 (verified). Both print 2600 for Example 1, so the official example doesn't show the mistake.
- **Keeping the best factor seen so far.** A kill replaces the factor, even by a worse one.
- **Taking the leaf only, or the root only.** Example 2 gives 84 and 123 (verified).
- **Thinking that the loser is useless.** It lost in the middle. It can still win on one side.

### Implementation mistakes

> [!MISTAKE] Dropping the old line after a swap
> If `add` stops as soon as the new line has won the middle, the old line is lost. Example 1 then gives 3000 instead of 2600 (verified). Example 2 still gives 71, so test both.

- **Adding the line before asking.** Level i then uses a line of its own, with the start 0. Example 1 gives 1200 and Example 2 gives 13 (verified).
- **No start line.** If line 0 has the slope 0 instead of x, everything looks free: both examples give 0 (verified).
- **`int` in the product.** One monster with s = x = 10^6 gives `-727379968` (verified).
- **A tree that is too small.** The size is not the number of places. With a depth of 20, all node numbers are below 2^21 = 2,097,152, so I take that.

## 12. Pattern recognition

**The pattern:** a table whose transition is "minimum over earlier j of start[j] + slope[j] · place[i]". Without any order, use a structure for lines: add one, ask for the lowest at a place.

**Signals in the problem statement:**

- A choice now has a price and changes the rate for everything that comes later.
- The transition contains a product of an old and a new number.
- Nothing is sorted, but one of the factors is a whole number in a range of about 10^6.
- n is around 10^5.

**Related problems in this list:**

- [[cses-monster-game-i|Monster Game I]]: the sorted version, in which a queue is enough.
- [[cses-lines-and-queries-i|Lines and Queries I]]: the same tree without the game around it.
- [[cses-line-segments-trace-i|Line Segments Trace I]]: a fixed set of lines, where the border can be built once.
- [[cses-subarray-squares|Subarray Squares]]: sorted lines again, once per layer.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: a tree over places that stores numbers instead of lines.

**Takeaway:** first find the two operations that the table needs. Then choose the structure by the order in which they arrive.

## 13. 60-second revision card

**Key insight:** each earlier kill j is a line with the start time[j] and the slope f_j. Level i asks for the lowest line at s_i and then adds its own.

**Invariant:** the minimum over the nodes on the path to a place is the minimum over all lines so far.

**Complexity:** O(n log S) time, O(S + n) space, at most 21 nodes per walk.

**Code skeleton:**

```java title="Monster Game II with a recursive Li Chao tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] tree;                                      // the line in each node; 0 is the start
    static long[] t;
    static int[] f;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), x = read(in);
        int[] s = new int[n + 1];
        f = new int[n + 1];
        t = new long[n + 1];
        tree = new int[1 << 21];
        f[0] = x;
        for (int i = 1; i <= n; i++) s[i] = read(in);
        for (int i = 1; i <= n; i++) f[i] = read(in);
        for (int i = 1; i <= n; i++) {
            t[i] = ask(1, 1, 1_000_000, s[i]);
            add(1, 1, 1_000_000, i);
        }
        System.out.println(t[n]);
    }

    static long value(int j, int p) {
        return t[j] + (long) f[j] * p;
    }

    static void add(int v, int lo, int hi, int j) {
        int mid = (lo + hi) / 2;
        if (value(j, mid) < value(tree[v], mid)) {
            int old = tree[v];
            tree[v] = j;
            j = old;
        }
        if (value(j, lo) < value(tree[v], lo)) add(2 * v, lo, mid, j);
        else if (value(j, hi) < value(tree[v], hi)) add(2 * v + 1, mid + 1, hi, j);
    }

    static long ask(int v, int lo, int hi, int p) {
        long here = value(tree[v], p);
        if (lo == hi) return here;
        int mid = (lo + hi) / 2;
        return Math.min(here, p <= mid ? ask(2 * v, lo, mid, p) : ask(2 * v + 1, mid + 1, hi, p));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Ask first, then add.
- After a swap, go on with the old line.
- Take the minimum over the whole path.
- All nodes start with line 0, whose slope is x.
- `long` for heights, 2^21 nodes.

**What to say in one breath:** "time i is the minimum of time j plus f j times s i, so every earlier kill is a line and every level asks for the lowest line at one place. Nothing is sorted, so I use a tree over the strengths. Two lines meet in the middle, the lower one stays, and the other goes to the only side where it can still win. A question takes the minimum along its path. That's about 20 steps per level."
