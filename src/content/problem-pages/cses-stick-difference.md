---
problemId: cses-stick-difference
title: Stick Difference
source: cses
sourceUrl: https://cses.fi/problemset/task/3401
difficulty: hard
patterns: [additional, greedy, heap, monotonic-deque, sliding-window]
relatedLessons: [a10-heap-greedy, a10-local-vs-global, a7-priority-queues, a5-monotonic-queue, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

You have n sticks with whole-number lengths. A cut divides one stick into two shorter ones, again with positive whole lengths. You may also cut a piece that comes from an earlier cut. After exactly k cuts there are n + k pieces. Make the difference between the longest and the shortest piece as small as possible. Print this smallest difference for each k = 1, 2, …, m. Each k is a separate question about the original sticks.

**Example 1** (the CSES example)

```text
Input        Output
3 3          2 1 2
7 3 2
```

With one cut, 7 becomes 3 and 4. The pieces 3, 4, 3, 2 have the difference 2. With two cuts, 7 becomes 2, 2, 3, and the difference is 1. With three cuts it's 2 again: more cuts can make the result worse.

**Example 2** (an extra example)

```text
Input        Output
2 5          3 1 3 2 1
9 24
```

With two cuts, 24 becomes 8, 8, 8, and the difference to 9 is 1. With three cuts, 24 becomes four pieces of 6, and the difference is 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a_i ≤ 10^9.
- The sticks can be cut m times.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rule that comes to mind first is nearly right. It even passes the first example. The difficulty is to see where it fails, and to repair it without trying everything.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Solve Example 2 by hand for k = 1 to 5. Write down how many pieces each stick gets.
3. Write a slow program that tries all ways to spread the cuts over the sticks.
4. Write your fast idea, and compare the two programs on many small random inputs.
5. If they differ, look at the smallest such input. What did your rule destroy?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know how many pieces a stick gets, you also know the best way to cut it. So the only decision is how to spread the cuts over the sticks. There are two wishes: the longest piece should be short, and the shortest piece should be long. Find the best plan for each wish alone.

> [!HINT] Hint 2: the kind of tool you need
> To make the longest piece short, always cut a stick with the longest piece. To keep the shortest piece long, always make the cut whose new pieces are as long as possible. Each rule needs a priority queue. The best answer can be a mixture: follow the first rule for j cuts, and the second one for the other k − j.

> [!HINT] Hint 3: almost the whole plan
> Let `longest[j]` and `shortest[j]` describe the pieces after j cuts with the first rule. Let `limit[k]` be the value of the k-th cut of the second rule: no plan with k cuts has a longer shortest piece. The answer for k is the minimum over all j ≤ k of `longest[j] - min(shortest[j], limit[k])`. For small j, `limit[k]` decides, and the last such j is the best. For the other j, you need the minimum of `longest[j] - shortest[j]` over a range whose ends only move to the right. A monotonic deque gives it.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 3 for k = 3, not 4
- [ ] The answers may go up and down when k grows
- [ ] One stick of length 6 with one cut gives 0
- [ ] A stick of length 1 is never cut
- [ ] I can prove that a mixture of the two rules is always enough

## 3. Interview script: understand the problem (≈5 min)

**Me:** For each k I start again from the original sticks? I don't have to continue the plan for k − 1?

**Interviewer:** Right. Each k is its own question.

**Me:** And I must use exactly k cuts, even if fewer would be better?

**Interviewer:** Yes, exactly k.

**Me:** Then the first thing I notice: if a stick of length a gets c pieces, I should make them as equal as possible. Some have the length a / c rounded down, the others rounded up. The longest piece can't be shorter than the average, and the shortest can't be longer.

**Interviewer:** Good. So what's left to decide?

**Me:** Only how many pieces each stick gets. Let me try Example 2 by hand. My first idea is to always cut the longest piece.

```text
        pieces of 9     pieces of 24          difference
k = 0   9               24
k = 1   9               12 12                 12 - 9 = 3
k = 2   9               8 8 8                  9 - 8 = 1
k = 3   4 5             8 8 8                  8 - 4 = 4
        9               6 6 6 6                9 - 6 = 3    better!
```

**Me:** For k = 3, the longest piece is the 9. But cutting it creates a very short piece, 4. It's better to leave the 9 alone and to cut the 24 once more. So "always cut the longest" is wrong.

**Interviewer:** And always the opposite?

**Me:** Never cutting the 9 is wrong too, for larger k. There must be a moment when it's worth it. I need a clean way to say this.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | For each k I can afford only about a logarithmic number of steps. Even m² / 2 = 2 · 10^10 is too much. |
| a_i ≤ 10^9 | I can't go through all lengths. The numbers fit into `int`, sums of them don't. |
| The sticks can be cut m times | The sum of all a_i is at least n + m. So I never run out of pieces that can be cut. |
| Answers for all k from 1 to m | The work for one k should help the next one. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each k is a separate question | The best plans for k and k + 1 can be very different. |
| Exactly k cuts | I can't stop at a good state. The other cuts must go somewhere. |
| Pieces can be cut again | Together with free positions, this means: a stick can get any number of pieces from 1 to its length, in any sizes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are printed in one line | The statement says so. |
| Equal sticks may appear | Nothing forbids it. Ties must not matter. |

### Edge cases I will keep in mind

- One stick: `6` with one cut gives 0.
- So many cuts that all pieces have length 1.
- Sticks of length 1 next to a longer one: they can't be cut.
- Equal sticks, `5 5 5`.
- A very long stick, 10^9.
- The largest n and m.
- An input where neither end of the range is best: `3 5 20` with k = 4.

## 4. Think out loud: from first idea to best solution

> "First I try all numbers of pieces. Then I look at a plan from another side: all pieces must lie between a lower and an upper limit. For fixed limits, each stick is easy. That shows me what a good plan looks like: as few cuts as the upper limit demands, and the other cuts where they hurt least. So a plan is a mixture of two greedy orders. At the end I only have to find the best point to switch, and for that a sliding window is enough."

### Approach 1: Try all numbers of pieces (too slow)

#### What I say out loud

> "For each stick, I try 1 piece, 2 pieces, 3 pieces and so on, as long as I have cuts. When all sticks are decided, I know the longest and the shortest piece. I keep the best difference for each number of cuts."

#### Intuition

A stick of length a with c pieces contributes two numbers: the longest piece, a / c rounded up, and the shortest one, a / c rounded down. The pieces between them don't matter.

#### Algorithm

1. `choose(i, …)` decides the number of pieces for stick i. It gets the cuts used so far, and the longest and shortest piece so far.
2. For each possible number of pieces, update these values and go on with stick i + 1.
3. After the last stick, compare the difference with `best[cuts]`.

#### Why it is correct

**Nearly equal pieces are best.** If a stick is cut into c pieces, the average length is a / c. So the longest piece is at least a / c, and it's a whole number, so at least a / c rounded up. In the same way, the shortest piece is at most a / c rounded down. Nearly equal pieces reach both bounds at once.

All possible numbers of pieces are tried, so the best plan is among them.

#### Dry run

Example 2, sticks 9 and 24. There are 21 ways to use at most 5 cuts. These are the ones with three cuts:

| Pieces of 9 | Pieces of 24 | Longest | Shortest | Difference |
|---|---|---|---|---|
| 1: `9` | 4: `6 6 6 6` | 9 | 6 | 3 |
| 2: `4 5` | 3: `8 8 8` | 8 | 4 | 4 |
| 3: `3 3 3` | 2: `12 12` | 12 | 3 | 9 |
| 4: `2 2 2 3` | 1: `24` | 24 | 2 | 22 |

The best difference for k = 3 is 3.

#### Java code

```java title="Approach 1: try all numbers of pieces (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] best;                                      // best[k]: smallest difference so far with k cuts

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            a[i] = (int) in.nval;
        }
        best = new int[m + 1];
        Arrays.fill(best, Integer.MAX_VALUE);
        choose(a, 0, 0, 0, Integer.MAX_VALUE);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= m; k++) out.append(best[k]).append(' ');
        System.out.println(out);
    }

    /** Chooses the number of parts for stick i and all later ones. The earlier ones are described by cuts, longest, shortest. */
    static void choose(int[] a, int i, int cuts, int longest, int shortest) {
        if (i == a.length) {
            best[cuts] = Math.min(best[cuts], longest - shortest);
            return;
        }
        for (int parts = 1; parts <= a[i] && cuts + parts - 1 < best.length; parts++) {
            int up = (a[i] + parts - 1) / parts, down = a[i] / parts;       // the longest and the shortest part
            choose(a, i + 1, cuts + parts - 1, Math.max(longest, up), Math.min(shortest, down));
        }
    }
}
```

#### Time complexity

There are up to **C(n + m, n)** ways to spread at most m cuts over n sticks. For n = 10 and m = 20, that's already 30 million. For the real limits it's hopeless.

#### Space complexity

**O(n + m)**: the recursion has one level per stick, and there is one best value per k.

#### The bridge to the next approach

> "The result depends only on two numbers, the longest and the shortest piece. But I try millions of plans to find them. Let me fix these two numbers first. If all pieces must have lengths from `low` to `high`, then every stick can be checked alone."

### Approach 2: Try all pairs of limits (too slow for long sticks)

#### What I say out loud

> "Suppose all pieces must be between `low` and `high`. A stick of length a needs at least a / high pieces, rounded up. And it allows at most a / low pieces, rounded down. If I add this up over all sticks, I get the smallest and the largest number of cuts. Everything between is possible too."

#### Intuition

For the limits 6 and 9 in Example 2:

```text
stick    at least            at most            cuts
9        9 / 9  = 1 piece    9 / 6  = 1 piece   0 to 0
24       24 / 9 -> 3 pieces  24 / 6 = 4 pieces  2 to 3
                                       together 2 to 3 cuts, difference 3
```

With the limits 5 and 8, the stick 9 has a problem. It needs 2 pieces because of the 8, but it allows only 1 because of the 5. So these limits are impossible for every number of cuts.

#### Algorithm

1. For each pair low ≤ high up to the longest stick: compute the two bounds for each stick.
2. If the lower bound is larger than the upper one for some stick, skip the pair.
3. Otherwise the pair is possible for all k from the sum of the lower bounds to the sum of the upper bounds. Compare `high - low` with the best value of each of them.

#### Why it is correct

**A stick can have c pieces within the limits exactly if c is between the two bounds.** With at least a / high pieces, the nearly equal pieces are not longer than high. With at most a / low pieces, they aren't shorter than low.

**All numbers of cuts between the sums are possible:** start with the lower bound for each stick, and add pieces one by one until all sticks are at the upper bound.

The best plan for k has a longest and a shortest piece. When the program tries these two numbers as limits, it finds this plan's difference.

#### Dry run

Example 2. 300 pairs are tried, and 165 of them are possible. For each k, this is a pair with the smallest difference:

| Limits | Cuts possible | Difference | Best for |
|---|---|---|---|
| 9 to 12 | 1 to 1 | 3 | k = 1 |
| 8 to 9 | 2 to 2 | 1 | k = 2 |
| 6 to 9 | 2 to 3 | 3 | k = 3 |
| 4 to 6 | 4 to 6 | 2 | k = 4 |
| 4 to 5 | 5 to 6 | 1 | k = 5 |

For k = 2, the pair 6 to 9 is possible too, but 8 to 9 is better.

#### Java code

```java title="Approach 2: try all pairs of limits (only for small lengths)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            a[i] = (int) in.nval;
        }
        int[] best = new int[m + 1];
        Arrays.fill(best, Integer.MAX_VALUE);
        int longestStick = Arrays.stream(a).max().getAsInt();
        for (int high = 1; high <= longestStick; high++) {
            for (int low = 1; low <= high; low++) tryLimits(a, low, high, best);
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= m; k++) out.append(best[k]).append(' ');
        System.out.println(out);
    }

    /** For which numbers of cuts can all pieces have lengths from low to high? */
    static void tryLimits(int[] a, int low, int high, int[] best) {
        long fewest = 0, most = 0;                          // numbers of cuts
        for (int length : a) {
            int atLeast = (length + high - 1) / high, atMost = length / low;    // numbers of parts for this stick
            if (atLeast > atMost) return;
            fewest += atLeast - 1;
            most += atMost - 1;
        }
        for (long k = fewest; k <= most && k < best.length; k++) best[(int) k] = Math.min(best[(int) k], high - low);
    }
}
```

#### Time complexity

**O(A² · (n + m))**, where A is the longest stick. There are A(A + 1)/2 pairs, and each one looks at up to n sticks and updates up to m values. With A = 10^9 that's impossible.

#### Space complexity

**O(m)** for the best values.

#### The bridge to the next approach

> "Most values of `high` make no difference: only lengths of real pieces count. For a given `high`, what is the smartest plan? Use the fewest pieces that respect it. That's the state I reach if I cut the longest piece again and again until nothing is longer than `high`. So the interesting values of `high` are the ones along this greedy order, at most m + 1 of them. The remaining cuts are needed only to reach k, and they should keep the shortest piece long."

### Approach 3: Two greedy orders, try every switch (too slow for many cuts)

#### What I say out loud

> "I cut the longest piece j times. After that, no piece is longer than `longest[j]`. Then I have k − j cuts left, and I place them where the new pieces are as long as possible. The result depends on two things: the shortest piece that I already have, and a limit that holds for every plan with k cuts. I try all j."

#### Intuition

**The first order: always cut a stick with the longest piece.** For Example 2:

| j | Pieces of 9 | Pieces of 24 | `longest[j]` | `shortest[j]` |
|---|---|---|---|---|
| 0 | 1 | 1 | 24 | 9 |
| 1 | 1 | 2 | 12 | 9 |
| 2 | 1 | 3 | 9 | 8 |
| 3 | 2 | 3 | 8 | 4 |
| 4 | 2 | 4 | 6 | 4 |
| 5 | 2 | 5 | 5 | 4 |

**The second order: which cuts hurt least?** Going from c − 1 to c pieces makes the shortest piece of this stick a / c, rounded down. Write down this value for all sticks and all c ≥ 2, and sort them:

```text
stick 24:   12   8   6   4   4   3 ...      (2, 3, 4, 5, 6, 7 pieces)
stick 9:     4   3   2 ...                  (2, 3, 4 pieces)

sorted:     12   8   6   4   4   4   3 ...
limit[k]:   k=1  2   3   4   5
```

Any plan with k cuts uses k of these values, for each stick the first ones. So its shortest piece is at most the k-th largest value. That is `limit[k]`.

**The mixture.** Stop the first order after j cuts, and use the second one for the rest:

```text
k = 3, stop after j = 2:
  9 | 8 8 8       longest 9, shortest 8
  one more cut:   limit[3] = 6, so 24 gets a fourth piece
  9 | 6 6 6 6     9 - min(8, 6) = 3
```

Notice that the extra cuts can't make the longest piece longer. They only cost at the lower end.

#### Algorithm

1. `cutLongest`: a priority queue with the longest piece of each stick. Make m cuts, and store the longest and the shortest piece after each one.
2. `findLimits`: a priority queue with the value of the next cut of each stick. The k-th removed value is `limit[k]`.
3. For each k, print the minimum over j = 0 … k of `longest[j] - min(shortest[j], limit[k])`.

#### Why it is correct

**Every value can be reached.** Take some j ≤ k and let low = min(`shortest[j]`, `limit[k]`). Each stick can have up to a / low pieces, rounded down, without a piece shorter than low.

- This is at least the number of pieces that the stick has after j cuts, since low is at most `shortest[j]`.
- All sticks together allow at least k cuts, since at least k values in the sorted list are ≥ low.

So I can add k − j cuts and stay at or above low. The longest piece doesn't grow. The plan's difference is at most `longest[j] - low`.

**The best plan isn't missed.** Take a best plan for k, with all pieces from low to high. Let j be the first moment in the first order where no piece is longer than high.

- Up to this moment, every cut was made to a stick with a piece longer than high. So no stick has more pieces than it needs for this limit. The best plan has at least as many pieces for each stick. So j ≤ k.
- Fewer pieces are longer. So `shortest[j]` is at least low.
- `limit[k]` is at least low, because it's a bound for every plan with k cuts.

So the value for this j is at most high − low.

```mermaid title="Why the best plan is a mixture"
flowchart LR
    A["original sticks"] -->|"only the cuts that high demands: longest first"| B["state after j cuts"]
    B -->|"k - j more cuts, each keeps pieces at least low"| C["plan with k cuts"]
    B -.-> D["longest piece is fixed here"]
    C -.-> E["shortest piece: min of shortest[j] and limit[k]"]
```

I compared this formula with a brute force that splits the sticks in all possible ways, for all sets of up to 3 sticks with lengths up to 9 and for random ones. They always agreed.

#### Dry run

Example 2. The arrays, from the program:

| Index | 0 | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|---|
| `longest` | 24 | 12 | 9 | 8 | 6 | 5 |
| `shortest` | 9 | 9 | 8 | 4 | 4 | 4 |
| `limit` | | 12 | 8 | 6 | 4 | 4 |

The values for each j, and the smallest one:

| k | j = 0 | j = 1 | j = 2 | j = 3 | j = 4 | j = 5 | Answer |
|---|---|---|---|---|---|---|---|
| 1 | 15 | 3 | | | | | 3 |
| 2 | 16 | 4 | 1 | | | | 1 |
| 3 | 18 | 6 | 3 | 4 | | | 3 |
| 4 | 20 | 8 | 5 | 4 | 2 | | 2 |
| 5 | 20 | 8 | 5 | 4 | 2 | 1 | 1 |

Look at the row for k = 3. The value 4 at j = 3 is the plan "always cut the longest". The better plan stops one cut earlier.

#### Java code

```java title="Approach 3: two greedy orders, try every switch (only for small m)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.PriorityQueue;

public class Main {
    static int[] longest, shortest;                         // lengths after j cuts, if I always cut the longest piece
    static int[] limit;                                     // limit[k]: no plan with k cuts has a longer shortest piece

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            a[i] = (int) in.nval;
        }
        cutLongest(a, m);
        findLimits(a, m);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= m; k++) out.append(tryAll(k)).append(' ');
        System.out.println(out);
    }

    /** Stop cutting the longest piece after j cuts, and make the other k - j cuts where they hurt least. */
    static int tryAll(int k) {
        int best = Integer.MAX_VALUE;
        for (int j = 0; j <= k; j++) best = Math.min(best, longest[j] - Math.min(shortest[j], limit[k]));
        return best;
    }

    /** Cuts a stick with the longest piece, m times. */
    static void cutLongest(int[] a, int m) {
        PriorityQueue<int[]> queue = new PriorityQueue<>((p, q) -> q[0] - p[0]);    // {longest piece, stick, parts}
        longest = new int[m + 1];
        shortest = new int[m + 1];
        shortest[0] = Integer.MAX_VALUE;
        for (int i = 0; i < a.length; i++) {
            queue.add(new int[]{a[i], i, 1});
            shortest[0] = Math.min(shortest[0], a[i]);
        }
        longest[0] = queue.peek()[0];
        for (int j = 1; j <= m; j++) {
            int[] top = queue.remove();
            int length = a[top[1]], parts = top[2] + 1;
            queue.add(new int[]{(length + parts - 1) / parts, top[1], parts});
            longest[j] = queue.peek()[0];
            shortest[j] = Math.min(shortest[j - 1], length / parts);
        }
    }

    /** Makes the cuts whose shortest new piece is as long as possible, m times. */
    static void findLimits(int[] a, int m) {
        PriorityQueue<int[]> queue = new PriorityQueue<>((p, q) -> q[0] - p[0]);    // {shortest piece after the next cut, ...}
        for (int i = 0; i < a.length; i++) queue.add(new int[]{a[i] / 2, i, 2});
        limit = new int[m + 1];
        for (int k = 1; k <= m; k++) {
            int[] top = queue.remove();
            limit[k] = top[0];
            queue.add(new int[]{a[top[1]] / (top[2] + 1), top[1], top[2] + 1});
        }
    }
}
```

A new entry for a stick is a new array. I never change an entry inside the queue. The expression `length + parts - 1` stays below 1.1 · 10^9, so it fits into an `int`.

#### Time complexity

**O((n + m) log n + m²)**. Both queues have n entries and make m steps. Then there are about m² / 2 pairs of k and j, that is 2 · 10^10 for m = 200,000. For one stick of length 10^9 with m = 200,000, the program needed about 10 seconds on my laptop.

#### Space complexity

**O(n + m)** for the queues and the three arrays.

#### The bridge to the next approach

> "The greedy part is fast. Only the minimum over all j is slow. The formula has a `min` inside, so there are two kinds of j. For small j, `shortest[j]` is large, and `limit[k]` decides. For larger j, `shortest[j]` decides, and then the value doesn't depend on k at all. When k grows, the border between the two kinds can only move to the right. That's a sliding window."

### Approach 4: Sliding window over the switch (recommended)

#### What I say out loud

> "`shortest` falls when j grows, and `limit` falls when k grows. Let `from` be the first j with `shortest[j] < limit[k]`. Before it, the value is `longest[j] - limit[k]`, and the last of these j is the best, because `longest` falls. From there on, the value is `longest[j] - shortest[j]`, and I need the minimum over a window from `from` to k. Both ends only move to the right."

#### Intuition

For the sticks 3, 5 and 20 with k = 4:

```text
j                    0     1     2     3     4
longest             20    10     7     5     5
shortest             3     3     3     3     2
limit[4] = 4        all shortest values are below 4, so from = 0

longest - shortest  17     7     4     2     3
                                       ^ minimum, not at the end
```

The best plan stops after j = 3 with the pieces 3, 5, 5, 5, 5, 5. The fourth cut gives the 20 a fifth piece: 3, 5, 4, 4, 4, 4, 4, and the difference is 2. So looking only at j = k isn't enough.

A window minimum for moving ends is the job of a **monotonic deque**: a list of candidates in which the values rise from front to back. A new value removes all candidates at the back that are not smaller. They are older and not better, so they can never be the minimum again. [[a5-monotonic-queue|Monotonic Queue]] explains this, and [[cses-sliding-window-minimum|Sliding Window Minimum]] is the problem for it.

#### Algorithm

1. Compute `longest`, `shortest` and `limit` as before. Put j = 0 into the deque.
2. For each k from 1 to m:
   - Remove candidates at the back whose difference is at least that of j = k. Add k.
   - Move `from` to the right while `shortest[from] >= limit[k]`.
   - Remove candidates before `from` at the front.
   - The answer is the smaller one of `longest[from - 1] - limit[k]` (if `from` > 0) and the difference of the front candidate (if there is one).

#### Why it is correct

It computes the minimum of Approach 3 in two parts.

- **j < from:** here `shortest[j]` is at least `limit[k]`, so the value is `longest[j] - limit[k]`. The array `longest` never rises, so the largest j is the best: `from` − 1. All j up to k can be used, and `from` − 1 is at most k.
- **j ≥ from:** here `shortest[j]` is smaller than `limit[k]`, so the value is `longest[j] - shortest[j]`. The deque gives the minimum for j from `from` to k.
- **`from` never has to go back:** `limit[k]` never rises, so a j that satisfies the first condition for k also satisfies it for k + 1.

At least one part exists for each k: either `from` is above 0, or the window contains k.

**The 30-second version for the interviewer:** "A plan has an upper limit for the pieces. The cheapest way to respect it is to cut the longest piece until it holds, say j cuts. The other k − j cuts can't hurt the longest piece, and they should keep the shortest one as long as possible. For every plan with k cuts, the shortest piece is at most `limit[k]`, and I can reach the smaller one of this limit and the shortest piece that I have already. So the answer is a minimum over j, and since all three arrays only fall, a sliding window finds it."

#### Dry run

Example 2, sticks 9 and 24. The entries of the deque are "j: difference".

| k | `limit[k]` | `from` | Deque after the step | `longest[from - 1] - limit[k]` | Answer |
|---|---|---|---|---|---|
| 1 | 12 | 0 | 1: 3 | none | 3 |
| 2 | 8 | 3 | empty | 9 − 8 = 1 | 1 |
| 3 | 6 | 3 | 3: 4 | 9 − 6 = 3 | 3 |
| 4 | 4 | 5 | empty | 6 − 4 = 2 | 2 |
| 5 | 4 | 6 | empty | 5 − 4 = 1 | 1 |

For k = 3, both parts exist: the deque offers 4, the other part offers 3.

The sticks 3, 5 and 20 with m = 7 show the deque at work:

| k | `limit[k]` | `from` | Deque after the step | `longest[from - 1] - limit[k]` | Answer |
|---|---|---|---|---|---|
| 1 | 10 | 0 | 1: 7 | none | 7 |
| 2 | 6 | 0 | 2: 4 | none | 4 |
| 3 | 5 | 0 | 3: 2 | none | 2 |
| 4 | 4 | 0 | 3: 2, 4: 3 | none | 2 |
| 5 | 3 | 4 | 5: 2 | 5 − 3 = 2 | 2 |
| 6 | 2 | 7 | empty | 4 − 2 = 2 | 2 |
| 7 | 2 | 8 | empty | 3 − 2 = 1 | 1 |

In step 4, the candidate 3 stays in front, because 4 has a larger difference. In step 5, the new candidate removes 4 at the back, and 3 leaves at the front, since it's before `from`.

#### Java code

```java title="Approach 4: sliding window over the switch"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;
import java.util.PriorityQueue;

public class Main {
    static int[] longest, shortest;                         // lengths after j cuts, if I always cut the longest piece
    static int[] limit;                                     // limit[k]: no plan with k cuts has a longer shortest piece

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int m = (int) in.nval;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            a[i] = (int) in.nval;
        }
        cutLongest(a, m);
        findLimits(a, m);
        StringBuilder out = new StringBuilder();
        ArrayDeque<Integer> window = new ArrayDeque<>();    // values of j with rising differences, the best one in front
        window.add(0);
        int from = 0;                                       // for all j before this, shortest[j] >= limit[k]
        for (int k = 1; k <= m; k++) {
            while (!window.isEmpty() && difference(window.peekLast()) >= difference(k)) window.removeLast();
            window.addLast(k);
            while (from <= k && shortest[from] >= limit[k]) from++;
            while (!window.isEmpty() && window.peekFirst() < from) window.removeFirst();

            int best = Integer.MAX_VALUE;
            if (from > 0) best = longest[from - 1] - limit[k];
            if (!window.isEmpty()) best = Math.min(best, difference(window.peekFirst()));
            out.append(best).append(' ');
        }
        System.out.println(out);
    }

    static int difference(int j) {
        return longest[j] - shortest[j];
    }

    /** Cuts a stick with the longest piece, m times. */
    static void cutLongest(int[] a, int m) {
        PriorityQueue<int[]> queue = new PriorityQueue<>((p, q) -> q[0] - p[0]);    // {longest piece, stick, parts}
        longest = new int[m + 1];
        shortest = new int[m + 1];
        shortest[0] = Integer.MAX_VALUE;
        for (int i = 0; i < a.length; i++) {
            queue.add(new int[]{a[i], i, 1});
            shortest[0] = Math.min(shortest[0], a[i]);
        }
        longest[0] = queue.peek()[0];
        for (int j = 1; j <= m; j++) {
            int[] top = queue.remove();
            int length = a[top[1]], parts = top[2] + 1;
            queue.add(new int[]{(length + parts - 1) / parts, top[1], parts});
            longest[j] = queue.peek()[0];
            shortest[j] = Math.min(shortest[j - 1], length / parts);
        }
    }

    /** Makes the cuts whose shortest new piece is as long as possible, m times. */
    static void findLimits(int[] a, int m) {
        PriorityQueue<int[]> queue = new PriorityQueue<>((p, q) -> q[0] - p[0]);    // {shortest piece after the next cut, ...}
        for (int i = 0; i < a.length; i++) queue.add(new int[]{a[i] / 2, i, 2});
        limit = new int[m + 1];
        for (int k = 1; k <= m; k++) {
            int[] top = queue.remove();
            limit[k] = top[0];
            queue.add(new int[]{a[top[1]] / (top[2] + 1), top[1], top[2] + 1});
        }
    }
}
```

#### Time complexity

**O((n + m) log n)**. Filling the queues takes n insertions each. Each of the m steps does one removal and one insertion per queue. In the window part, each j enters and leaves the deque at most once, and `from` moves at most m + 1 times, so this part is O(m).

For n = 100,000 random sticks and m = 200,000, the whole program ran in about 0.23 seconds on my laptop.

#### Space complexity

**O(n + m)** for the two queues, the three arrays and the deque.

## 5. Comparison table

n = number of sticks, m = largest number of cuts, A = longest stick. No approach uses random choices or hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All numbers of pieces | exponential | O(C(n + m, n)) | O(n + m) |
| 2. All pairs of limits | O(A² · (n + m)), less if many pairs fail early | O(A² · (n + m)) | O(m) |
| 3. Try every switch | O((n + m) log n + m²) | O((n + m) log n + m²) | O(n + m) |
| 4. Sliding window | O((n + m) log n) | O((n + m) log n) | O(n + m) |

The sticks and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All numbers of pieces | Correct by inspection, finds counterexamples | Only for tiny inputs | To test your ideas |
| 2. All pairs of limits | Shows the structure: limits decide each stick alone | Depends on the square of the lengths | As a step in your explanation |
| 3. Try every switch | Contains the whole idea, short loop | m² pairs | If m is at most some ten thousand |
| 4. Sliding window | Fast for all limits | One more tool, the border needs care | The answer for these limits |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the formula of Approach 3, with its proof, and then the window of Approach 4. The formula is the hard part. In an interview, I'd write the simple loop over j first and replace it afterwards.

**Is it optimal?** In the worst case, a correct program must read n numbers and print m numbers, so Ω(n + m) is a lower bound. The factor log n comes from the two queues. I don't know a simpler method without it, and it's about 17 here.

**When another one is better in practice:** if you need the answer for only one k, you don't need the window. Compute both orders up to k and take the minimum over j: O((n + k) log n).

**Where to stop:** after Approach 4. Don't try to repair "always cut the longest" with special rules. If you can't prove a rule, test it against the brute force first.

## 7. Interview script: code it and test it

### What I say while coding

> "Both queues store small arrays: a key, the stick, and a number of parts. In the first one, the key is the longest piece now. In the second one, it's the shortest piece after the next cut."

> "The longest piece is the length divided by the parts, rounded up. In whole numbers that's (length + parts − 1) / parts."

> "`shortest[j]` can only fall, so I take the minimum of the old value and the new piece."

> "Now the window. I add k at the back. Then I move `from`, and only then I remove candidates in front."

> "The left part exists only if `from` is above 0, the right part only if the deque isn't empty."

### Testing out loud

**A normal case, Example 1, `7 3 2`:** `longest` is 7, 4, 3, 3, `shortest` is 2, 2, 2, 1, and `limit` is 3, 2, 1. For k = 1, the deque gives 4 − 2 = 2. For k = 2, the left part gives 3 − 2 = 1. For k = 3, it's 3 − 1 = 2. It prints `2 1 2`. Correct.

**One stick, `6` with one cut:** `longest[1]`, `shortest[1]` and `limit[1]` are all 3. It prints `0`. Correct.

**Cut down to ones, `5` with 4 cuts:** the pieces are 2 3, then 2 2 1, then 2 1 1 1, then five ones. It prints `1 1 1 0`. Correct.

**Sticks of length 1, `1 1 4` with 3 cuts:** the ones have the key 0 in the second queue, so they come last. It prints `1 1 0`. For k = 1, the 4 becomes 2 2, and the difference to 1 is 1. Correct.

**Equal sticks, `5 5 5` with 12 cuts:** it prints `3 3 1 2 2 1 1 1 1 1 1 0`. For k = 1 and 2, a whole 5 is left next to a 2. For k = 3, all are cut into 2 and 3. Correct.

**A very long stick, 10^9 with 3 cuts:** it prints `0 1 0`, since 10^9 is divisible by 2 and by 4, but not by 3. Correct.

**The best switch in the middle, `3 5 20` with 7 cuts:** it prints `7 4 2 2 2 2 1`, the same as the brute force. Correct.

**The largest input:** 100,000 sticks of length 10^9 with 200,000 cuts. All answers can be computed by hand: 500,000,000 until every stick has two pieces, then 0 for k = 100,000, then 166,666,667, and 1 at the end. The test checks them. Correct.

**Official tests:** Approaches 3 and 4 pass all 6 CSES tests stored with this site. The largest of them has 1,000 sticks and 2,000 cuts. Approaches 1 and 2 pass the 5 small ones and can't finish the large one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Separate k, exactly k cuts, nearly equal pieces |
| First greedy and its failure | 5 min | Example 2 with k = 3 |
| Limits instead of plans | 6 min | Fewest and most pieces for given limits |
| The mixture and its proof | 10 min | Two orders, switch at j |
| Code | 12 min | Two queues, then the loop over j, then the window |
| Test | 5 min | Both examples |
| Challenges and reserve | 4 min | Why the window, one k only |

This is a tight plan. For most interviews, the formula with the simple loop over j is already a very good result.

**Where the time should go:** into the step from "which stick do I cut next?" to "which limits do I respect?".

**If you get stuck:**

1. Compare your greedy rule with a brute force for two sticks. Look for the smallest counterexample.
2. Solve two easier problems: only make the longest piece short. Only keep the shortest piece long. Both are greedy.
3. Then ask how a best plan relates to the first order. It contains all cuts that its upper limit demands.

## 9. Interviewer challenges

### About the idea

#### Why isn't it enough to always cut the longest piece?

**What they are testing:** whether you can break your own first idea.

**How to reason:** find a stick that is the longest one, but only by a little. What does a cut do to it?

**What I say:** "Because a cut of a short stick creates very short pieces. With 9 and 24 and three cuts, the longest piece is the 9 after two cuts. If I cut it, I get a 4 next to 8s, a difference of 4. If I cut the 24 into four pieces instead, I have 9 and 6s, a difference of 3."

**Nuance:** the rule is optimal for a different question, the shortest possible longest piece. And it's right for many inputs, among them Example 1. It even passes 3 of the 6 official tests stored with this site (verified). A few successful tests say little here.

#### How do you know that the switch happens only once?

**What they are testing:** the core of the proof.

**How to reason:** the order of the cuts doesn't matter for the result, only the numbers of pieces.

**What I say:** "I don't claim that the cuts are made in this order. I take any best plan and look at its longest piece, `high`. Every stick needs a certain number of pieces for this. The plan has at least these pieces, and 'always cut the longest' reaches exactly these numbers after j cuts. All other cuts of the plan are extra. So I may sort them behind."

**Nuance:** the extra cuts of the plan needn't be the ones that my second order would choose. But my formula shows that some choice of extra cuts is at least as good.

### About the window

#### Do you need the deque? Isn't the best j always at one end of the window?

**What they are testing:** whether you verified a simplification before using it.

**How to reason:** the difference `longest[j] - shortest[j]` can fall and rise.

**What I say:** "It's needed. For the sticks 3, 5 and 20 with 4 cuts, the differences for j = 0 to 4 are 17, 7, 4, 2, 3. The window contains all of them, and the best one is j = 3. If I only looked at j = 4 and at the part before the window, I'd print 3 instead of 2."

**Nuance:** I found this input by comparing the shorter version with the full one on random sticks. Among 20,000 random inputs with 2 to 4 sticks and lengths up to 60, only 336 showed the mistake. So a few hand-made tests would probably miss it.

#### Can `limit[k]` become 0?

**What they are testing:** the guarantees of the input.

**How to reason:** a value 0 means that a stick gets more pieces than its length.

**What I say:** "No. The sticks can be cut m times, so their total length is at least n + m. A stick of length a has a − 1 cuts with a value of at least 1. Together that's at least m cuts. The queue gives them before all cuts with the value 0."

**Nuance:** the first queue is safe for the same reason. It would cut a piece of length 1 only if all pieces had length 1, and then no more cuts are asked for.

## 10. Follow-up questions the interviewer might ask

**"Answer only for one given k, and k can be 10^12."**
Then you can't make the cuts one by one. For a fixed upper limit, the numbers of pieces and the best lower limit can be computed with divisions and a binary search in O(n log A). But the difference isn't a function with a single valley, so you can't search over the upper limit without a further idea. I'd say this openly.

**"Minimize only the longest piece after k cuts."**
That's the first order alone: `longest[k]`. For one large k, use a binary search over the length: a length works if the sum of the needed cuts is at most k. O(n log A) time, O(1) space.

**"Maximize only the shortest piece."**
That's the smaller one of `limit[k]` and the shortest stick. For one k, a binary search works as well. O(n log A) time, O(1) space.

**"The lengths can be real numbers."**
Then all pieces of a stick are equal, a / c, without rounding. The same proof holds, with doubles or fractions as keys. O((n + m) log n) time.

**"Print the plan too."**
For the wanted k, remember the best j. Repeat the first order for j cuts. Then low is the smaller one of `shortest[j]` and `limit[k]`. Give the sticks more pieces, up to a / low each, until k cuts are used. O((n + k) log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always cutting the longest piece.** Example 2 gives `3 1 4 2 1` instead of `3 1 3 2 1` (verified). Example 1 is right.
- **Combining the best values of both wishes.** The smallest possible longest piece minus the largest possible shortest piece is only a lower bound. For Example 2 it gives `3 1 2 2 1` (verified), but for k = 3 no plan reaches 2.
- **Believing that the answer falls with k.** In both examples it rises at k = 3.
- **Continuing the best plan for k to get the one for k + 1.** For the sticks 5, 5 and 12, the only best plan with 3 cuts leaves both 5s whole and cuts 12 into four pieces of 3. The only best plan with 4 cuts is 2 3, 2 3 and 4 4 4. There the 12 has fewer pieces than before (checked by trying all plans).

### Implementation mistakes

> [!MISTAKE] Forgetting the limit for the extra cuts
> Using `longest[j] - shortest[j]` for all j ignores that k − j more cuts must be made. Example 2 gives `3 1 1 1 1` (verified): the program keeps the good state after two cuts forever.

- **Not removing old candidates at the front of the deque.** This has the same effect, `3 1 1 1 1` (verified).
- **Leaving out the part before the window.** For Example 2, k = 2 has no candidate at all, and the program prints 2147483647 (verified).
- **Rounding the longest piece down.** Example 1 gives `1 1 1` instead of `2 1 2` (verified).
- **Starting the second order with the whole sticks.** The first cut of a stick has the value a / 2, not a. With the whole length as first value, Example 2 gives `3 1 1 1 1` (verified).
- **Adding lengths in an `int`.** The program doesn't need any sum of lengths. If you add one for a check, use `long`: 100,000 · 10^9 = 10^14.

## 12. Pattern recognition

**The pattern:** a goal with two sides that pull in different directions. Solve each side alone with a greedy order. Then prove that a best plan follows the first order up to some point, and search for this point.

**Signals in the problem statement:**

- "The difference between the largest and the smallest should be as small as possible."
- The number of operations is fixed, so you can't stop at a good moment.
- The answers for all k are asked, and the state for k + 1 is close to the one for k.
- A simple greedy rule works on the examples and fails on random tests.

**Related problems in this list:**

- [[cses-stick-divisions|Stick Divisions]]: another problem about cutting a stick, solved with one priority queue.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: the deque alone.
- [[cses-chess-tournament|Chess Tournament]]: a greedy with a priority queue that is right, with an exchange proof.
- [[cses-factory-machines|Factory Machines]]: adds up rounded quotients for a limit, with a binary search.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: the smallest longest piece for a number of pieces, in another costume.

**Takeaway:** if a greedy rule fails, ask which half of the goal it solves. Often the full answer is this rule up to a point, and another rule after it.

## 13. 60-second revision card

**Key insight:** a best plan makes the cuts that its longest allowed piece demands, in the order "longest first". The remaining cuts only matter for the shortest piece, and for them the bound `limit[k]` can be reached.

**Invariant:** answer(k) = min over j ≤ k of `longest[j] - min(shortest[j], limit[k])`. The three arrays never rise.

**Complexity:** O((n + m) log n) time, O(n + m) space.

**Code skeleton:**

```java title="Stick Difference with two queues and a deque"
import java.util.ArrayDeque;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        PriorityQueue<int[]> up = new PriorityQueue<>((p, q) -> q[0] - p[0]);       // {longest part now, length, parts}
        PriorityQueue<int[]> down = new PriorityQueue<>((p, q) -> q[0] - p[0]);     // {shortest part after a cut, length, parts}
        int[] longest = new int[m + 1], shortest = new int[m + 1];
        shortest[0] = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            int a = in.nextInt();
            up.add(new int[]{a, a, 1});
            down.add(new int[]{a / 2, a, 2});
            longest[0] = Math.max(longest[0], a);
            shortest[0] = Math.min(shortest[0], a);
        }
        ArrayDeque<Integer> window = new ArrayDeque<>();
        window.add(0);
        StringBuilder out = new StringBuilder();
        for (int k = 1, from = 0; k <= m; k++) {
            int[] u = up.remove(), d = down.remove();
            int parts = u[2] + 1, limit = d[0], a = u[1];
            up.add(new int[]{(a + parts - 1) / parts, a, parts});
            down.add(new int[]{d[1] / (d[2] + 1), d[1], d[2] + 1});
            longest[k] = up.peek()[0];
            shortest[k] = Math.min(shortest[k - 1], a / parts);

            int now = longest[k] - shortest[k];
            while (!window.isEmpty() && longest[window.peekLast()] - shortest[window.peekLast()] >= now) window.removeLast();
            window.addLast(k);
            while (from <= k && shortest[from] >= limit) from++;
            while (!window.isEmpty() && window.peekFirst() < from) window.removeFirst();
            int best = from > 0 ? longest[from - 1] - limit : Integer.MAX_VALUE;
            if (!window.isEmpty()) best = Math.min(best, longest[window.peekFirst()] - shortest[window.peekFirst()]);
            out.append(best).append(' ');
        }
        System.out.println(out);
    }
}
```

This version fills the arrays and answers in the same loop. For the real limits, read with `StreamTokenizer`, since `Scanner` is slower.

**Main traps:**

- "Always cut the longest" is wrong.
- Round the longest piece up and the shortest one down.
- The value of a cut is the shortest piece *after* it.
- Move `from` before you clean the front of the deque.

**What to say in one breath:** "Only the number of pieces per stick matters. I cut the longest piece again and again, and store the longest and shortest piece after each cut. A second queue gives the best possible shortest piece for each number of cuts. The answer for k is the minimum over j of longest j minus the smaller one of shortest j and limit k. Since everything only falls, a sliding window with a deque finds it. The total is n plus m, times log n."
