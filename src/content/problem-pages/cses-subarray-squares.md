---
problemId: cses-subarray-squares
title: Subarray Squares
source: cses
sourceUrl: https://cses.fi/problemset/task/2086
difficulty: hard
patterns: [advanced, divide-and-conquer-dp, partition-dp, convex-hull-trick, prefix-sums]
relatedLessons: [a11-partition-dp, a11-1d-dp, a2-prefix-suffix, a3-binary-search, a5-monotonic-queue, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array of n positive integers and a number k. Cut the array into exactly k subarrays, that is, k neighbouring pieces that are not empty and together contain every value. A piece costs the square of its sum. Print the smallest possible total cost.

**Example 1** (the CSES example)

- Input: n = 8, k = 3, array `2 3 1 2 2 3 4 1`
- Output: `110`
- Why: the pieces `2 3 1`, `2 2 3` and `4 1` have the sums 6, 7 and 5. The cost is 36 + 49 + 25 = 110.

**Example 2** (an extra example)

- Input: n = 4, k = 3, array `3 1 4 2`
- Output: `36`
- Why: the pieces `3 1`, `4` and `2` cost 16 + 16 + 4 = 36. Joining 1 and 4 instead gives 9 + 25 + 4 = 38, and joining 4 and 2 gives 9 + 1 + 36 = 46.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 3000.
- 1 ≤ x_i ≤ 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct solution with three nested loops is a good start. The interesting part is to find out which work in it is unnecessary.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the solution with three nested loops and test it with both examples.
3. Count its steps for n = k = 3000.
4. Let your program print *where* the best last cut is, for each prefix of the array. Look at these numbers.
5. Test with k = 1, with k = n, and with large values.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Let best[p][i] be the smallest cost of the first i values in p pieces. The last piece starts behind some cut m. Write best[p][i] with best[p − 1][m]. How do you get the sum of the last piece in one step?

> [!HINT] Hint 2: the kind of tool you need
> For a fixed p, look at the best cut m for i = 1, 2, 3, … It never moves to the left. So if you know the best cut for the middle place, you know something about all other places. Using this is called divide and conquer optimization.

> [!HINT] Hint 3: almost the whole plan
> For each p, write solve(lo, hi, from, to): it fills the places lo..hi and knows that all their best cuts lie in from..to. Take the middle place, try all cuts of its range, and remember the best one, call it cut. Then call solve for the left half with from..cut, and for the right half with cut..to. One layer costs about n log n. Keep only two layers in memory, and use long.

**Check yourself before revealing the walkthrough**

- [ ] The examples give 110 and 36
- [ ] k = 1 gives the square of the whole sum
- [ ] k = n gives the sum of the squares
- [ ] 3000 values of 10^5 with k = 1 give 90000000000000000
- [ ] I can say why the best cut never moves to the left

## 3. Interview script: understand the problem (≈4 min)

**Me:** The pieces are neighbours in the array. I may not reorder the values?

**Interviewer:** Right. You only choose the k − 1 places where you cut.

**Me:** Exactly k pieces, not at most k?

**Interviewer:** Exactly k. Does it make a difference?

**Me:** Let me think. If I cut a piece with the sum a + b into a and b, the cost goes from (a + b)² to a² + b². That is less by 2ab. All values are positive, so one more cut always helps. So with at most k pieces I'd use k anyway, and k ≤ n makes this possible.

**Interviewer:** Good. What does a good solution look like?

**Me:** Squares punish large sums. So the pieces should have sums that are about equal. The whole sum in Example 1 is 18, so three pieces of 6 would cost 108. That's a lower bound, and it isn't reachable here.

```text
values         2  3  1 | 2  2  3 | 4  1
sum of piece      6         7        5
square            36        49       25        110

if equal pieces were possible:  6, 6, 6        108
```

**Me:** Can I cut greedily whenever the sum reaches 6? In this example it gives 6, 7, 5, which is the best. But a big value can spoil this, so I don't trust it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, k ≤ 3000 | n · k = 9 · 10^6 table entries are fine. But trying all cuts for each entry is up to 4.5 · 10^9 steps. |
| x_i ≥ 1 | Sums of longer pieces are larger. The proof needs this. |
| x_i ≤ 10^5 | The sum is at most 3 · 10^8 and its square 9 · 10^16. That needs `long`, and it fits. |
| k ≤ n | There is always a solution without empty pieces. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Pieces are neighbours and not empty | The state is the number of values used so far. |
| Exactly k pieces | I build one layer per piece. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the cost is printed | I need no list of cuts, so two layers are enough. |
| Several best solutions may exist | The cost is the same. For the proof I always take the leftmost best cut. |

### Edge cases I will keep in mind

- One value.
- k = 1, no cut at all.
- k = n, every value alone.
- All values equal.
- One very large value at the end.

## 4. Think out loud: from first idea to best solution

> "Trying all cuts is exponential. A table over prefixes and pieces has only n · k entries, but each entry tries all last cuts. The best last cut moves only to the right when the prefix grows. That lets me skip most of the tries. After that I'll look for structure in the square itself."

### Approach 1: Try all cuts (too slow)

#### What I say out loud

> "I decide where the last piece starts. What is left in front of it must be cut into k − 1 pieces, which is the same question again. I try all starts."

#### Intuition

`tryCuts(parts, i)` is the best cost of the first i values in `parts` pieces. For Example 2:

```mermaid title="All calls for 3 1 4 2 with k = 3: (pieces, values) and the returned cost"
flowchart TD
    A["(3, 4): 36"] -- "last piece 4 2" --> B["(2, 2): 10"]
    A -- "last piece 2" --> C["(2, 3): 32"]
    B -- "last piece 1" --> D["(1, 1): 9"]
    C -- "last piece 1 4" --> E["(1, 1): 9"]
    C -- "last piece 4" --> F["(1, 2): 16"]
```

Notice that (1, 1) is asked twice. For larger inputs this happens at all levels.

For the sum of a piece I use a prefix sum: `sum[i]` is the sum of the first i values. Then the piece from m + 1 to i has the sum `sum[i] - sum[m]`. (See [[a2-prefix-suffix|prefix sums]].)

#### Algorithm

1. Compute `sum[0..n]`.
2. `tryCuts(1, i)` is `sum[i]` squared.
3. `tryCuts(parts, i)` is the minimum over m from parts − 1 to i − 1 of `tryCuts(parts - 1, m)` plus the square of `sum[i] - sum[m]`.

#### Why it is correct

Every way to cut has one last piece. It starts behind some m, and the first m values form a valid way with one piece less. The cost of the last piece doesn't depend on the other cuts, so the best rest is the right one. m starts at parts − 1, because each earlier piece needs a value.

#### Dry run

Example 2, with the prefix sums 0, 3, 4, 8, 10.

| Call | Candidates | Returns |
|---|---|---|
| (2, 2) | m = 1: 9 + 1 = 10 | 10 |
| (2, 3) | m = 1: 9 + 25 = 34; m = 2: 16 + 16 = 32 | 32 |
| (3, 4) | m = 2: 10 + 36 = 46; m = 3: 32 + 4 = 36 | 36 |

#### Java code

```java title="Approach 1: try all cuts (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);
        System.out.println(tryCuts(sum, k, n));
    }

    /** The smallest cost of the first i values in exactly parts subarrays. */
    static long tryCuts(long[] sum, int parts, int i) {
        if (parts == 1) return sum[i] * sum[i];
        long best = Long.MAX_VALUE;
        for (int m = parts - 1; m < i; m++) {               // the last subarray is m+1..i
            long last = sum[i] - sum[m];
            best = Math.min(best, tryCuts(sum, parts - 1, m) + last * last);
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers one after another, and it is faster than `Scanner`.

#### Time complexity

**Exponential.** There are C(n − 1, k − 1) ways to choose the cuts, and the recursion walks through each of them. For n = 60 and k = 30 that is about 6 · 10^16.

#### Space complexity

**O(n)**: the prefix sums and a recursion of depth k ≤ n.

#### The bridge to the next approach

> "There are only n · k different questions (parts, i), but I answer them many times. So I store the answers in a table. All questions with p pieces need only answers with p − 1 pieces. That gives layers."

### Approach 2: A table, layer by layer (too slow)

#### What I say out loud

> "One layer per number of pieces. `before` holds the best costs with one piece less, and I fill `now`. For each prefix I try every last cut."

#### Intuition

This is a [[a11-partition-dp|partition DP]], or dynamic programming over the last piece.

```text
now[i]  =  min over m < i of   before[m]  +  (sum[i] - sum[m])²

   [ first m values in parts - 1 pieces ][   last piece   ]
   1 ................................. m  m+1 ........... i
```

#### Algorithm

1. Fill `before[i]` with `sum[i]` squared: one piece.
2. For parts = 2 to k: for i = parts to n, try all m from parts − 1 to i − 1 and store the minimum in `now[i]`. Then swap the two arrays.
3. Print `before[n]`.

#### Why it is correct

It is the same formula as in Approach 1, and each layer is complete before the next one reads it. Entries with fewer values than pieces are never read, because m starts at parts − 1.

#### Dry run

Example 1. The table shows the finished layers. A dash marks prefixes that are too short.

| Pieces | i = 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| 1 | 4 | 25 | 36 | 64 | 100 | 169 | 289 | 324 |
| 2 | – | 13 | 20 | 34 | 50 | 85 | 145 | 164 |
| 3 | – | – | 14 | 22 | 36 | 59 | 99 | **110** |

For the last entry, m = 6 is the best: 85 + (18 − 13)² = 110.

#### Java code

```java title="Approach 2: a table, layer by layer (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);

        long[] before = new long[n + 1], now = new long[n + 1];
        for (int i = 1; i <= n; i++) before[i] = sum[i] * sum[i];       // one subarray
        for (int parts = 2; parts <= k; parts++) {
            allCuts(sum, before, now, parts);
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    /** before[m] = best cost of the first m values in parts - 1 subarrays. Fill now[i] for parts subarrays. */
    static void allCuts(long[] sum, long[] before, long[] now, int parts) {
        for (int i = parts; i < sum.length; i++) {
            now[i] = Long.MAX_VALUE;
            for (int m = parts - 1; m < i; m++) {
                long last = sum[i] - sum[m];
                now[i] = Math.min(now[i], before[m] + last * last);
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

**O(n² · k).** With p pieces, the loops try (n − p + 1)(n − p + 2) / 2 pairs. For n = k = 3000 the sum over all layers is about n³ / 6 = 4.5 · 10^9. By the rough rule of 10^8 simple steps per second that is far too slow. The steps are very simple, though: on my laptop, the largest official tests took between 3 and 5 seconds (one run each, one machine).

#### Space complexity

**O(n)**: two layers and the prefix sums.

#### The bridge to the next approach

> "For each entry I search all cuts from scratch. Let me print the best cut for each entry of Example 1. If there are ties, I take the leftmost."

```text
place i            2   3   4   5   6   7   8
best cut, 2 pieces 1   1   2   2   3   4   4
best cut, 3 pieces     2   2   3   4   5   6
```

> "The cuts never move to the left. That makes sense. If the prefix gets longer, the last piece gets heavier, and the only repair is to start it later. If this is always true, one search helps the others: if the best cut for place 5 is 2, then the places before 5 need only cuts up to 2, and the places behind 5 only cuts from 2 on."

### Approach 3: Divide and conquer over the cuts (recommended)

#### What I say out loud

> "For a fixed number of pieces, the best cut never moves to the left when i grows. So I compute the middle place first, by trying all its cuts. Its best cut splits the candidates: the left half of the places only needs cuts up to it, the right half only cuts from it on. I go on in the same way inside both halves. Each level of this recursion tries about n cuts in total, and there are about log n levels."

#### Intuition

This is called **divide and conquer optimization**. Here is the third layer of Example 1:

```mermaid title="Layer 3 of Example 1: places, allowed cuts, and the best cut of the middle place"
flowchart TD
    A["places 3..8, cuts 2..7: place 5 cuts at 3"] --> B["places 3..4, cuts 2..3: place 3 cuts at 2"]
    A --> C["places 6..8, cuts 3..7: place 7 cuts at 5"]
    B --> D["place 4, cuts 2..3: cuts at 2"]
    C --> E["place 6, cuts 3..5: cuts at 4"]
    C --> F["place 8, cuts 5..7: cuts at 6"]
```

Look at one level of the picture. The ranges of cuts in the last two boxes, 3..5 and 5..7, overlap only in one cut. That is why a whole level is cheap, no matter how many calls it has.

**Why does the best cut never move to the left?** Compare two cuts m < u for a place i. The last piece for m is longer by d = sum[u] − sum[m]. Now let i grow, so that both last pieces get heavier by the same amount r.

```text
              m        u              i        i'
     .........|---d----|------q-------|---r----|
cut m, up to i :  (d + q)²            up to i' :  (d + q + r)²
cut u, up to i :       q²             up to i' :      (q + r)²

growth for cut m :   (d + q + r)² - (d + q)²  =  r(2d + 2q + r)
growth for cut u :       (q + r)² - q²        =  r(     2q + r)
```

The cost for the earlier cut m grows by 2dr more. So if u was better than m for i, it is even further ahead for i'. A cut that has lost against a later one never comes back.

#### Algorithm

1. Fill `before` for one piece.
2. For parts = 2 to k, call `solve(parts, n, parts - 1, n - 1)` and swap the arrays.
3. `solve(lo, hi, from, to)`: stop if lo > hi. Let mid be the middle place.
4. Try all cuts m from `from` to the smaller of `to` and mid − 1. Store the best cost in `now[mid]` and the leftmost best cut in `cut`.
5. Call `solve(lo, mid - 1, from, cut)` and `solve(mid + 1, hi, cut, to)`.

#### Why it is correct

**The condition on the costs.** Let w(m, i) = (sum[i] − sum[m])². For places a ≤ b ≤ c ≤ d:

w(a, c) + w(b, d) ≤ w(a, d) + w(b, c).

In words: two pieces that overlap are at most as expensive as the big outer one plus the small inner one. This is called the **quadrangle inequality**. To check it, let p, q, r be the sums between a and b, b and c, c and d. The right side minus the left side is

(p + q + r)² + q² − (p + q)² − (q + r)² = 2pr ≥ 0.

Here p and r aren't negative, because all values are positive.

**The best cuts don't move left.** Let u be the leftmost best cut for i, and let i' > i. Take any m < u. For i, the cut m is strictly worse than u. By the inequality with m < u < i < i',

w(m, i') − w(u, i') ≥ w(m, i) − w(u, i).

So for i' the cut m is also strictly worse than u. The leftmost best cut for i' is therefore u or behind it.

**The recursion loses nothing.** I promise for each call: the leftmost best cuts of the places lo..hi lie in from..to. At the start this is true, because all cuts are allowed. The search for mid finds its leftmost best cut. By the fact above, all places before mid have theirs at `cut` or before, and all places behind mid at `cut` or behind. So the promise holds for both calls.

**The 30-second version to say to the interviewer:**

> "Take two cuts. For the earlier one, the last piece is longer. When the prefix grows, the square of the longer piece grows faster. So a cut that has been beaten by a later one stays beaten, and the best cut moves only to the right. I search the middle place completely, and its best cut splits the candidates for the two halves. On each level of the recursion the candidate ranges touch only at their ends, so a level costs about n steps. There are 12 levels for 3000 places, and up to 3000 layers."

#### Dry run

Example 1. These are all calls with at least one place.

| Pieces | Places | mid | Cuts tried | Best cost | Best cut |
|---|---|---|---|---|---|
| 2 | 2..8 | 5 | 1..4 | 50 | 2 |
| 2 | 2..4 | 3 | 1..2 | 20 | 1 |
| 2 | 2 | 2 | 1 | 13 | 1 |
| 2 | 4 | 4 | 1..2 | 34 | 2 |
| 2 | 6..8 | 7 | 2..6 | 145 | 4 |
| 2 | 6 | 6 | 2..4 | 85 | 3 |
| 2 | 8 | 8 | 4..7 | 164 | 4 |
| 3 | 3..8 | 5 | 2..4 | 36 | 3 |
| 3 | 3..4 | 3 | 2 | 14 | 2 |
| 3 | 4 | 4 | 2..3 | 22 | 2 |
| 3 | 6..8 | 7 | 3..6 | 99 | 5 |
| 3 | 6 | 6 | 3..5 | 59 | 4 |
| 3 | 8 | 8 | 5..7 | 110 | 6 |

The costs are the same as in the table of Approach 2. They only appear in another order. In total 37 cuts were tried. The full loops try 28 + 21 = 49. For such a small array the gain is small; for n = k = 3000 it is a factor of more than 100.

#### Java code

```java title="Approach 3: divide and conquer over the cuts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum, before, now;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        sum = new long[n + 1];                              // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);

        before = new long[n + 1];
        now = new long[n + 1];
        for (int i = 1; i <= n; i++) before[i] = sum[i] * sum[i];       // one subarray
        for (int parts = 2; parts <= k; parts++) {
            solve(parts, n, parts - 1, n - 1);
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    /** Fill now[lo..hi]. The best cuts for these places lie in from..to. */
    static void solve(int lo, int hi, int from, int to) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, cut = from;
        long best = Long.MAX_VALUE;
        for (int m = from; m <= Math.min(to, mid - 1); m++) {
            long last = sum[mid] - sum[m];
            long cost = before[m] + last * last;
            if (cost < best) {
                best = cost;
                cut = m;
            }
        }
        now[mid] = best;
        solve(lo, mid - 1, from, cut);                      // smaller places cut at cut or before
        solve(mid + 1, hi, cut, to);                        // larger places cut at cut or behind
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n log n).** Look at one depth of the recursion in one layer. The candidate ranges of neighbouring calls share only one cut. So all calls together try at most n cuts plus one more per call, less than 2n. There are at most 12 depths for n = 3000.

For n = k = 3000 with random values I counted 33,770,679 tried cuts. The full loops of Approach 2 need about 4.5 · 10^9. By the rough rule of 10^8 steps per second, 34 million fit into one second.

#### Space complexity

**O(n)**: two layers, the prefix sums, and a recursion of depth 12.

#### The bridge to the next approach

> "I used only one property of the cost, that an earlier cut loses ground when the prefix grows. That works for many cost functions. A square has more structure. If I multiply it out, I get a product of sum[i] and sum[m], and that's a line."

### Approach 4: Cuts as lines, one queue per layer

#### What I say out loud

> "I multiply the square out. For a fixed cut m, the cost is a straight line in sum[i], plus a part that is the same for all cuts. So I ask for the lowest line. The slopes fall with m, and the places sum[i] rise. That's the situation where a queue of lines works, and one layer costs O(n)."

#### Intuition

```text
before[m] + (sum[i] - sum[m])²

   =  before[m] + sum[m]²   -  2 · sum[m] · sum[i]   +   sum[i]²
      start of line m          slope · place             same for all m
```

This is the **convex hull trick** from [[cses-monster-game-i|Monster Game I]]: only lines on the lowest border are kept. A new cut has the steepest falling line so far. So once it is ahead, it stays ahead. The front of the queue is the best cut for the current place. Before I add a cut at the back, I remove cuts that never become the best.

**The comparison needs care.** In Monster Game I the crossing points were compared by multiplying. Here a difference of starts can reach about 10^14 even for neighbouring cuts, and it would be multiplied by a sum of 10^5 or more. That is above the limit of `long`, 9.2 · 10^18. The places sum[i] are whole numbers, though. So I compute for two cuts a < b the *first whole place* at which b is at least as good, by a division that rounds up:

`overtakes(a, b)` = (start of b − start of a) / (2 · (sum[b] − sum[a])), rounded up.

If c overtakes b not later than b overtakes a, then b is never needed. Before that place a is better, and from it on c is at least as good.

#### Algorithm

For each layer, start with an empty queue. For i = parts to n:

1. The cut c = i − 1 becomes possible. While the queue has two or more cuts and `overtakes(last, c) <= overtakes(last but one, last)`, remove the last one. Append c.
2. While the second cut costs at most as much as the first one for i, drop the first.
3. `now[i]` is the cost of the front cut.

#### Why it is correct

The proof for the queue is the one in [[cses-monster-game-i|Monster Game I]]. I check what it needs:

- **Slopes in order:** −2 · sum[m] falls strictly, because all values are positive. There are no parallel lines.
- **Places in order:** sum[i] rises with i.
- **Rounding:** I ask only at whole places. At a whole place P, cut b is at least as good as a exactly if P ≥ `overtakes(a, b)`. So the rounded values describe all questions correctly.

The cost is computed from the original formula, so no rounding gets into the answer.

#### Dry run

`1 18 1 10 3` with k = 3, because a cut has to leave at the back here. The prefix sums are 1, 19, 20, 30, 33. The numbers in the fourth column are the places where neighbours in the queue overtake.

| Pieces | i | sum[i] | New cut and its place | Queue after the step | now[i] |
|---|---|---|---|---|---|
| 2 | 2 | 19 | 1 | 1 | 325 |
| 2 | 3 | 20 | 2 overtakes 1 at 20 | 2 (1 is dropped) | 362 |
| 2 | 4 | 30 | 3 overtakes 2 at 39 | 2, 3 | 482 |
| 2 | 5 | 33 | 4 overtakes 3 at 50 | 2, 3, 4 | 557 |
| 3 | 3 | 20 | 2 | 2 | 326 |
| 3 | 4 | 30 | 3 overtakes 2 at 38 | 2, 3 | 446 |
| 3 | 5 | 33 | 4 overtakes 3 at 31, before 38: 3 is removed | 4 (2 is dropped) | 491 |

In the last row, cut 3 would become better than cut 2 at the place 38. But cut 4 beats it from 31 on. So cut 3 never has a turn. The program prints 491, for the pieces `1 18`, `1 10` and `3`.

#### Java code

```java title="Approach 4: cuts as lines, one queue per layer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum, before;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        sum = new long[n + 1];                              // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);

        before = new long[n + 1];
        long[] now = new long[n + 1];
        int[] line = new int[n + 1];                        // the useful cuts, from steep to flat
        for (int i = 1; i <= n; i++) before[i] = sum[i] * sum[i];       // one subarray
        for (int parts = 2; parts <= k; parts++) {
            int head = 0, tail = -1;
            for (int i = parts; i <= n; i++) {
                int c = i - 1;                              // this cut is possible from place i on
                while (head < tail && overtakes(line[tail], c) <= overtakes(line[tail - 1], line[tail])) tail--;
                line[++tail] = c;
                while (head < tail && cost(line[head + 1], i) <= cost(line[head], i)) head++;
                now[i] = cost(line[head], i);
            }
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    /** The cost of the first i values if the last subarray is m+1..i. */
    static long cost(int m, int i) {
        long last = sum[i] - sum[m];
        return before[m] + last * last;
    }

    /** The first whole number P for which the later cut b is at least as good as a, where P stands for sum[i]. */
    static long overtakes(int a, int b) {
        long startA = before[a] + sum[a] * sum[a], startB = before[b] + sum[b] * sum[b];
        return -Math.floorDiv(startA - startB, 2 * (sum[b] - sum[a]));  // rounded up
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n).** In each layer, every cut enters the queue once and leaves at most once. That is at most a few operations for each of the n · k / 2 to n · k entries, so about 10^7 steps for the largest input. Each step at the back contains two divisions, which are slower than additions.

#### Space complexity

**O(n)**: two layers, the prefix sums and the queue.

#### The bridge to the next approach

> "O(n · k) is as many steps as the table has entries. To be faster, I'd have to avoid the layers. There is a trick for that: instead of counting the pieces, I pay a price for each of them."

### Alternative: A price per piece instead of layers

#### What I say out loud

> "Suppose each piece costs a fixed price extra, and I may use as many pieces as I like. With a high price I use few pieces, with a low price many. This problem has no layers and is solved in O(n). If I find the right price, the best number of pieces is k, and I subtract the prices again."

#### Intuition

This is called the **penalty method**, Lagrangian relaxation, or the aliens trick. Let f(p) be the best cost with exactly p pieces. For Example 1:

```text
pieces p         1    2    3    4    5    6    7    8
f(p)           324  164  110   84   70   60   52   48
saved by the
last piece          160   54   26   14   10    8    4
f(p) + 26p     350  216  188  188  200  216  234  256
```

Each further piece saves less than the one before. So at the price 26, it pays to go up to 3 pieces, and the fourth one is a tie. The cheapest total is 188, and 188 − 3 · 26 = 110 is the answer.

I don't even have to look at the number of pieces. Let c(price) be the cheapest total with any number of pieces. Then for every price, c(price) − k · price ≤ f(k), because the best way with k pieces is one of the choices. So the largest value of c(price) − k · price is what I look for.

#### Algorithm

1. `cheapest(price)`: best[i] = price + minimum over m < i of best[m] + (sum[i] − sum[m])². One queue of lines, no layers.
2. The function bound(price) = `cheapest(price)` − k · price first rises and then falls, possibly with a flat top. Binary search for the first price at which the next step doesn't rise.
3. Print the bound at this price.

The search range is 0 to sum[n]² / k.

#### Why it is correct

**The bound never exceeds f(k).** That was shown above. And for each fixed number of pieces, the total minus k · price is a straight line in the price. The bound is the minimum of these lines, so its steps only get smaller: it rises, may stay flat, and falls.

**It is reached if the savings shrink**, that is f(p − 1) − f(p) ≥ f(p) − f(p + 1). Take price = f(k) − f(k + 1), or 0 if k = n. Each piece up to the k-th saves at least the price, and each piece after it saves at most the price. So k pieces are a best choice, and the bound equals f(k). The price is a whole number.

**The savings do shrink.** Take a best way A with p − 1 pieces and a best way B with p + 1 pieces, and compare their cuts A_0 = 0, …, A_(p−1) = n and B_0 = 0, …, B_(p+1) = n. There is an index i with A_i ≤ B_(i+1) and B_(i+2) ≤ A_(i+1). To see this, take the largest i ≤ p − 2 with A_i ≤ B_(i+1). It exists, because i = 0 works. If i = p − 2, then A_(i+1) = n and the second part holds. Otherwise A_(i+1) > B_(i+2), because i was the largest.

So one piece of B lies inside one piece of A. Now swap the tails: go along A up to A_i, and then along B from B_(i+2). And go along B up to B_(i+1), and then along A from A_(i+1). Both new ways have p pieces. Instead of the outer and the inner piece they contain two overlapping ones. By the quadrangle inequality, the total cost didn't grow. So 2 · f(p) ≤ f(p − 1) + f(p + 1).

**The range is large enough.** The price f(k) − f(k + 1) is at most as large as each of the k − 1 savings before it, so k times this price is at most f(1) − f(k + 1) < sum[n]².

#### Dry run

Example 1, k = 3. The upper end is 324 / 3 = 108.

| lo | hi | price | cheapest(price) | bound(price) | bound(price + 1) | Decision |
|---|---|---|---|---|---|---|
| 0 | 108 | 54 | 272 | 110 | 109 | doesn't rise: hi = 54 |
| 0 | 54 | 27 | 191 | 110 | 110 | doesn't rise: hi = 27 |
| 0 | 27 | 13 | 135 | 96 | 98 | rises: lo = 14 |
| 14 | 27 | 20 | 164 | 104 | 105 | rises: lo = 21 |
| 21 | 27 | 24 | 180 | 108 | 109 | rises: lo = 25 |
| 25 | 27 | 26 | 188 | 110 | 110 | doesn't rise: hi = 26 |
| 25 | 26 | 25 | 184 | 109 | 110 | rises: lo = 26 |

At the price 26 the bound is 188 − 78 = 110. It stays at 110 up to the price 54, which is the saving of the third piece.

#### Java code

```java title="Alternative: a price per piece instead of layers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static long[] sum, best;
    static int[] line;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int k = read(in);
        sum = new long[n + 1];                              // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + read(in);
        best = new long[n + 1];
        line = new int[n + 1];

        // bound(price) rises, may stay level at the top, and falls. Find the first price at the top.
        long lo = 0, hi = sum[n] * sum[n] / k;
        while (lo < hi) {
            long price = (lo + hi) / 2;
            if (cheapest(price + 1) - cheapest(price) <= k) hi = price;     // bound no longer rises
            else lo = price + 1;
        }
        System.out.println(cheapest(lo) - lo * k);
    }

    /** The smallest cost with any number of subarrays, if each one costs price extra. */
    static long cheapest(long price) {
        int head = 0, tail = 0;                             // the useful cuts; cut 0 is there already
        line[0] = 0;
        for (int i = 1; i <= n; i++) {
            while (head < tail && cost(line[head + 1], i) <= cost(line[head], i)) head++;
            best[i] = cost(line[head], i) + price;
            while (head < tail && overtakes(line[tail], i) <= overtakes(line[tail - 1], line[tail])) tail--;
            line[++tail] = i;
        }
        return best[n];
    }

    static long cost(int m, int i) {
        long last = sum[i] - sum[m];
        return best[m] + last * last;
    }

    /** The first whole number P for which the later cut b is at least as good as a, where P stands for sum[i]. */
    static long overtakes(int a, int b) {
        long startA = best[a] + sum[a] * sum[a], startB = best[b] + sum[b] * sum[b];
        return -Math.floorDiv(startA - startB, 2 * (sum[b] - sum[a]));      // rounded up
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log V)**, where V = sum[n]² / k ≤ 9 · 10^16. The binary search takes at most 57 rounds, and each round calls `cheapest` twice. That is at most 342,000 places for n = 3000.

#### Space complexity

**O(n)**: the prefix sums, one row, and the queue.

## 5. Comparison table

n = number of values, k = number of pieces, V = largest possible price. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all cuts | O(C(n, k) · k) | O(C(n, k) · k) | O(n) |
| 2. Table, layer by layer | O(n² · k) | O(n² · k) | O(n) |
| 3. Divide and conquer | O(k · n log n) | O(k · n log n) | O(n) |
| 4. Cuts as lines | O(k · n) | O(k · n) | O(n) |
| Alternative: price per piece | O(n log V) | O(n log V) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all cuts | Shows the recursion | Exponential | To check other programs |
| 2. Table, layer by layer | Short and safe | Up to 4.5 · 10^9 steps | If n is at most a few hundred |
| 3. Divide and conquer | Short, no overflow problem, works for many cost functions | Needs a proof that the cuts don't move left | The answer in an interview |
| 4. Cuts as lines | Fewest steps per layer | Works only because the square splits into a product; rounding | If n · k is around 10^8 |
| Alternative: price per piece | No factor k | Hard to prove under pressure, gives no table | If n is around 10^5 or more |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It changes only the inner loop of the simple table. The proof fits into three sentences, and it helps in many other problems. [[cses-houses-and-schools|Houses and Schools]] uses it with a cost for which the line trick isn't possible in this form.

**Is it optimal?** No. Approach 4 saves the factor log n, and the alternative saves the factor k. For n = 3000 all three are fast enough. Reading the input is Ω(n) in the worst case.

**When another one is better in practice:** for n = 10^5 only the alternative is fast enough when k is large.

**Where to stop:** after Approach 3. If there is time, multiply out the square and say that this is a line. Mention the price only if you are asked for a large n.

## 7. Interview script: code it and test it

### What I say while coding

> "First the prefix sums as `long`. The square of a sum can reach 9 · 10^16."

> "The first layer is one piece. So the loop over the layers starts with 2."

> "`solve` gets places and cuts. The places start at `parts`, and the cuts start at `parts - 1`, because every piece needs a value."

> "A cut must be before the place, so the loop ends at the smaller of `to` and mid − 1."

> "I use `<`, so I keep the leftmost best cut. My proof speaks about this one."

> "Both recursive calls include `cut`. Neighbouring places may well have the same best cut."

### Testing out loud

**A normal case, Example 1:** the middle place of the last layer is 5, with the cost 36 and the cut 3. Place 7 tries the cuts 3 to 6 and place 8 the cuts 5 to 7. The best for place 8 is 85 + 25 = 110. Correct.

**One value, `7` with k = 1:** no layer is computed. It prints `49`. Correct.

**k = 1, `3 1 4 2`:** no layer either. It prints 10² = `100`. Correct.

**k = n = 4, `3 1 4 2`:** in layer 4 the only place is 4 and the only cut is 3. The layers end with 52, 36 and 30. It prints `30` = 9 + 1 + 16 + 4. Correct.

**All values equal, `5 5 5 5 5 5` with k = 3:** place 6 in the last layer tries the cuts 3 to 5. The best is 4, with 200 + 100. It prints `300`. Correct.

**One large value at the end, `1 1 1 100000` with k = 2:** place 4 tries the cuts 1 to 3. Cut 3 gives 9 + 10^10. It prints `10000000009`. Correct.

**Official tests:** the site stores 12 of the 14 CSES tests for this problem, 7 of them with n = 3000 or close to it. Approaches 2, 3, 4 and the alternative give the right answer on all of them, Approach 2 with up to five seconds for a test. Approach 1 is only for small inputs. I also compared all programs with a search over all cuts on 1,200 random arrays.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Neighbouring pieces, exactly k, size of the numbers |
| Table with three loops | 7 min | State, formula, two layers, cost |
| Observation | 6 min | Print or compute some best cuts, see that they don't move left |
| Proof | 7 min | Two cuts, the square of the longer piece grows faster |
| Code | 8 min | `solve` with four borders |
| Test | 5 min | Example 1, k = 1, k = n |
| Challenges and follow-ups | 6 min | Condition on the cost, lines, large n |
| Reserve | 2 min | |

**Where the time should go:** into the observation and its proof. The code is only a few lines longer than the simple table.

**If you get stuck:**

1. If you see no way to speed up the table, write down the best cuts for a small example by hand. The pattern is visible with eight values.
2. If you can't prove it, say so, and check it on your examples. "I believe the cuts are monotone, and here is the intuition" is a good interim result.
3. If the recursion borders confuse you, write the promise first: "all best cuts for lo..hi lie in from..to". The two calls follow from it.

## 9. Interviewer challenges

### About the idea

#### For which cost functions does divide and conquer work?

**What they are testing:** whether you know the condition, or only this problem.

**How to reason:** look at what the proof used about the square.

**What I say:** "I need that the best cut doesn't move left when the prefix grows. The quadrangle inequality is enough for that: two overlapping pieces cost at most as much as the outer one plus the inner one. For a square of a sum of positive values, the difference is 2pr, which is never negative. It works for every convex function of a sum of positive values."

**Nuance:** the inequality is sufficient but not necessary. If a value could be negative, 2pr could be negative as well, and the method could give wrong answers.

#### Why is one level of the recursion only O(n)? There can be a thousand calls on it.

**What they are testing:** whether you can count the work.

**How to reason:** add up the lengths of the candidate ranges, not the calls.

**What I say:** "A call hands from..cut to one side and cut..to to the other. The two ranges share only the cut itself. So on each level the ranges lie side by side, with one shared cut between neighbours. Their total length is at most n plus the number of calls, and there are at most n calls."

**Nuance:** a single call can still try many cuts. The bound is for the whole level, not per call.

#### Can the layers be computed with only one array?

**What they are testing:** what must be kept, and the order of the writes.

**How to reason:** which old values does a place need, and in which order are the places computed?

**What I say:** "Not in this order. Divide and conquer computes the middle place first, and later the places to its right still need old values from there. So I keep two arrays. With the simple loops I could go from right to left and use one array, because a place needs only values before it."

**Nuance:** two rows with 3001 values are about 48 KB together. There is no reason to save here.

### About the choice

#### Approach 4 is faster. Why don't you give that one?

**What they are testing:** a decision with reasons.

**How to reason:** compare the gain with the risk.

**What I say:** "For n = k = 3000 I counted about 34 million steps for divide and conquer. That's enough. The queue of lines has a trap: if I compare the crossings by multiplying, the products can go above the range of `long`. I'd need a division that rounds in the right direction. I can write it if you want, but I'd rather give you the version with fewer places for mistakes."

**Nuance:** with the largest values, a product in this comparison can reach about 1.2 · 10^19. I built this version and ran it on 14 large inputs. It still gave the right answers, by luck. So tests may not show the problem.

## 10. Follow-up questions the interviewer might ask

**"What if n is 10^5?"**
Then n · k may be too large as well. Pay a price per piece and search for the right price: O(n log V) time and O(n) space, as in the alternative.

**"Print the pieces."**
Store the best cut for each layer and place. That needs k · n numbers, up to 9 million `short` values, about 18 MB. Then go back from (k, n). The time stays O(k · n log n).

**"Can you get rid of the logarithm without lines?"**
Yes. The best cut for (p, i) lies between the cut for (p − 1, i) and the cut for (p, i + 1). If each layer goes from right to left, both are known, and the search ranges add up to O(n² + n · k) over the whole table, with O(n) space. I use this version as a reference in my tests, but I give no proof for it here. The same idea is explained in [[cses-knuth-division|Knuth Division]].

**"Minimize the largest sum instead of the sum of squares."**
That is a different problem. Guess the largest sum, cut greedily, and count the pieces. With binary search it takes O(n log(sum)) time and O(1) extra space. See [[cses-array-division|Array Division]].

**"What if the values can be negative?"**
Then the prefix sums don't rise, and the best cuts can move left. The table of Approach 2 is still right. For speed I'd keep the line view and use a structure without any order, like the tree in [[cses-monster-game-ii|Monster Game II]]: O(k · n log n) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Cutting greedily at the average sum.** It ignores what comes later. The table looks at all cuts.
- **Using divide and conquer without a reason.** It gives an answer for every cost function, but it is right only if the best cuts don't move left. Say why that holds.
- **Reading unset table entries.** With p − 1 pieces in front there are at least p − 1 values. So the places start at p and the cuts at p − 1.
- **Counting the calls instead of the ranges.** The bound O(n) per level comes from the ranges of cuts.

### Implementation mistakes

> [!MISTAKE] Forgetting to swap the layers
> If only `before = now` is executed, both names point to the same array. The next layer then reads values that it has already overwritten. Example 1 gives 68 instead of 110 (verified).

- **`int` for the sum of a piece.** The square is then computed with 32 bits. 3000 values of 10^5 with k = 2 give `11797596160` instead of 45000000000000000 (verified).
- **The two ranges exchanged.** If the left half gets cut..to and the right half from..cut, some places have no candidate at all. Example 1 prints `-9223372036854775640` (verified), an overflow from the starting value `Long.MAX_VALUE`.
- **In Approach 4: never removing cuts at the back.** Both examples still pass. For `1 18 1 10 3` with k = 3, the program prints 521 instead of 491 (verified).
- **Printing the wrong array.** After the swap, the finished layer is in `before`, not in `now`.

## 12. Pattern recognition

**The pattern:** cut an array into k pieces, with a table over (pieces, prefix). If the best last cut moves only in one direction, divide and conquer reduces each layer from n² to n log n.

**Signals in the problem statement:**

- "Divide into k subarrays", and the total cost is a sum over the pieces.
- n and k are around 3000: n · k is allowed, n² · k is not.
- The cost of a piece grows faster and faster with its size, for example a square.
- The cost of a piece can be computed in O(1).

**Related problems in this list:**

- [[cses-houses-and-schools|Houses and Schools]]: the same recursion with walking distances as the cost.
- [[cses-monster-game-i|Monster Game I]]: the queue of lines in its simplest form.
- [[cses-knuth-division|Knuth Division]]: the same inequality, but for a table over intervals.
- [[cses-array-division|Array Division]]: k pieces with the smallest maximum, by binary search on the answer.
- [[nc-split-array-largest-sum|Split Array Largest Sum]]: the same as Array Division.

**Takeaway:** write the simple table, print the best choices, and look for an order in them. Then prove the order and use it to search less.

## 13. 60-second revision card

**Key insight:** when the prefix grows, the cost of a longer last piece grows faster. So the best cut never moves to the left.

**Invariant:** in `solve(lo, hi, from, to)`, the leftmost best cuts of the places lo..hi lie in from..to.

**Complexity:** O(k · n log n) time, O(n) space.

**Code skeleton:**

```java title="Subarray Squares with divide and conquer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] sum, before, now;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        sum = new long[n + 1];
        before = new long[n + 1];
        now = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            sum[i] = sum[i - 1] + read(in);
            before[i] = sum[i] * sum[i];
        }
        for (int parts = 2; parts <= k; parts++) {
            solve(parts, n, parts - 1, n - 1);
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    static void solve(int lo, int hi, int from, int to) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, cut = from;
        now[mid] = Long.MAX_VALUE;
        for (int m = from; m <= to && m < mid; m++) {
            long cost = before[m] + (sum[mid] - sum[m]) * (sum[mid] - sum[m]);
            if (cost < now[mid]) {
                now[mid] = cost;
                cut = m;
            }
        }
        solve(lo, mid - 1, from, cut);
        solve(mid + 1, hi, cut, to);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Places start at `parts`, cuts at `parts - 1`.
- Cuts end at the smaller of `to` and mid − 1.
- Swap the two arrays, don't only copy the reference.
- Both halves keep `cut` as a candidate.
- `long` for sums and squares.

**What to say in one breath:** "best of p pieces and i values is the minimum over the last cut m of the best of p minus 1 and m, plus the square of the last sum. That's n squared times k. The best cut never moves left, because the square of a longer piece grows faster. So I search the middle place, split the candidates at its best cut, and recurse. Each layer costs n log n."
