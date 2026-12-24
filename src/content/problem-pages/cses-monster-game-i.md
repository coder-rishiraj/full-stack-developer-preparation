---
problemId: cses-monster-game-i
title: Monster Game I
source: cses
sourceUrl: https://cses.fi/problemset/task/2084
difficulty: hard
patterns: [advanced, convex-hull-trick, dynamic-programming, monotonic-queue]
relatedLessons: [a11-1d-dp, a11-partition-dp, a5-monotonic-queue, a3-binary-search, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A game has n levels, and each level has one monster. Monster i has the strength s_i. You have a skill factor, and a smaller factor is better: killing a monster of strength s with the skill f takes s · f time. After you kill monster i, your skill factor becomes f_i.

On the levels 1 to n − 1 you may kill the monster or walk past it. Walking past takes no time and changes nothing. The monster on level n must be killed. You start with the skill factor x. Print the smallest possible total time.

In this version the monsters get stronger or stay equal from level to level, and the skill factors they give get better or stay equal.

**Example 1** (the CSES example)

- Input: n = 5, x = 100, strengths `20 30 30 50 90`, new factors `90 60 20 20 10`
- Output: `4800`
- Why: kill monster 3 with the skill 100, which takes 30 · 100 = 3000. Now the skill is 20. Kill monster 5 with it: 90 · 20 = 1800. Going straight to monster 5 would take 90 · 100 = 9000.

**Example 2** (an extra example)

- Input: n = 6, x = 10, strengths `1 2 3 4 5 6`, new factors `8 6 5 2 1 1`
- Output: `52`
- Why: kill monster 4 for 4 · 10 = 40 and then monster 6 for 6 · 2 = 12.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5 and 1 ≤ x ≤ 10^6.
- 1 ≤ s_1 ≤ s_2 ≤ … ≤ s_n ≤ 10^6.
- x ≥ f_1 ≥ f_2 ≥ … ≥ f_n ≥ 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a correct solution that compares about n²/2 pairs. Write that one first. The fast solution comes from looking at its formula in a different way.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Describe a plan by the monsters that you kill. What must you know after a kill, in order to go on?
3. Write the quadratic solution and test it with both examples.
4. Now look at the formula for one level. Which parts depend on the current monster, and which on the earlier one?
5. Test with n = 1, with equal factors, and with values of 10^6.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Let time[i] be the smallest total time at the moment when monster i has been killed. Before it, some monster j was the last kill, or none. Write time[i] with the help of time[j], f_j and s_i.

> [!HINT] Hint 2: the kind of tool you need
> Fix j and let s vary. Then time[j] + f_j · s is a straight line in s. So each level asks: which of the lines so far is the lowest at the place s_i? Drawing the lowest border of many lines is called the convex hull trick.

> [!HINT] Hint 3: almost the whole plan
> The slopes f_j fall, so each new line is the flattest one. Keep the useful lines in a queue, from steep to flat. Before you append a new line, remove the last one while it lies nowhere strictly below its two neighbours; compare the two crossing points by cross-multiplying. The places s_i rise, so a line at the front that has been overtaken never comes back. Drop it. Then the front line gives time[i].

**Check yourself before revealing the walkthrough**

- [ ] The examples give 4800 and 52
- [ ] n = 1 gives s_1 · x
- [ ] Two monsters of strength 10^6 with x = 10^6 give 1000000000000
- [ ] I can say why a line between two others may be thrown away for good
- [ ] I can bound the products in my comparison

## 3. Interview script: understand the problem (≈4 min)

**Me:** Walking past a monster is free, and my skill stays as it was?

**Interviewer:** Yes. Only kills cost time, and only kills change the skill.

**Me:** So after I kill monster 3, the factor is f_3, no matter what it was before. It isn't multiplied or added?

**Interviewer:** It is replaced.

**Me:** Good, that helps. After a kill, the past matters only through the total time. Now, the factors never get worse from level to level. So would I ever kill a monster that doesn't pay off at once?

**Interviewer:** What do you mean by "at once"?

**Me:** In Example 1, killing monster 3 costs 3000. The next monster alone doesn't tell me if that was good. It pays off together with the big monster at the end. Let me calculate this by hand.

```text
level        1    2    3    4    5
strength    20   30   30   50   90
new factor  90   60   20   20   10

only level 5             90*100                    = 9000
levels 2, 5              30*100 + 90*60            = 8400
levels 3, 5              30*100 + 90*20            = 4800   best
levels 3, 4, 5           30*100 + 50*20 + 90*20    = 5800
levels 1, 3, 5           20*100 + 30*90 + 90*20    = 6500
```

**Me:** Killing monster 4 as well costs 1000 and gives the factor 20 again, so it is wasted. Monster 2 costs as much as monster 3 but gives a worse factor. So a kill is an investment, and I have to compare whole plans.

**Interviewer:** Right. Use the fact that both lists are sorted when you need it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | About 2 · 10^10 pairs of levels are too many. I need close to n steps, perhaps with a logarithm. |
| s_i, f_i, x ≤ 10^6 | One kill can take 10^12, which needs `long`. |
| s_1 ≤ s_2 ≤ … ≤ s_n | The places at which I ask come in rising order. |
| x ≥ f_1 ≥ … ≥ f_n | Each new line is at most as steep as all earlier ones. |
| The last monster must be killed | The answer belongs to level n, not to the best level. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Walking past costs nothing and changes nothing | The state after a kill is only the level and the total time. |
| The factor is replaced by f_i | Where I got my earlier factor doesn't matter. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal factors and equal strengths may occur | The statement has ≤ and ≥, so parallel lines need care. |
| Only the total time is printed, not the plan | I store no choices. With an array of predecessors I could print the plan. |

### Edge cases I will keep in mind

- One level only.
- All factors equal, so no kill ever helps.
- All strengths equal.
- An improvement that comes late, after a kill that is useless.
- The largest values, 10^6 everywhere.

## 4. Think out loud: from first idea to best solution

> "First I try both choices at each level. Then I notice that only the last kill matters, which gives a table with n²/2 comparisons. Then I look at the formula: each earlier kill is a straight line, and I ask for the lowest line at a place. Only few lines can ever be the lowest, and I can keep them in order."

### Approach 1: Kill or walk past, try both (too slow)

#### What I say out loud

> "At each level I have two choices. I try both and take the smaller total. On the last level there is only one choice."

#### Intuition

This follows the rules of the game. The function needs the level and the current skill, and it returns the time for the rest of the game.

```mermaid title="All calls for x = 9, strengths 1 1 10, factors 9 1 1"
flowchart TD
    A["level 1, skill 9: 19"] -- "kill, 9" --> B["level 2, skill 9: 19"]
    A -- "walk past" --> C["level 2, skill 9: 19"]
    B -- "kill, 9" --> D["level 3, skill 1: 10"]
    B -- "walk past" --> E["level 3, skill 9: 90"]
    C -- "kill, 9" --> F["level 3, skill 1: 10"]
    C -- "walk past" --> G["level 3, skill 9: 90"]
```

The number behind the colon is the returned time. Notice that the two calls on level 2 are the same question, and it is answered twice.

#### Algorithm

1. `tryBoth(level, skill)`: the time for a kill is `s[level] * skill`.
2. On level n, return this time.
3. Otherwise return the smaller of: kill time plus `tryBoth(level + 1, f[level])`, and `tryBoth(level + 1, skill)`.

#### Why it is correct

Every plan is a sequence of choices, and the recursion visits each sequence once. The rest of the game depends only on the level and the skill, so the minimum for the rest can be added to the time of the kill.

#### Dry run

The input from the picture: x = 9, strengths `1 1 10`, factors `9 1 1`.

| Call | Kill | Walk past | Returns |
|---|---|---|---|
| level 3, skill 1 | 10 · 1 = 10 | not allowed | 10 |
| level 3, skill 9 | 10 · 9 = 90 | not allowed | 90 |
| level 2, skill 9 | 9 + 10 = 19 | 90 | 19 |
| level 1, skill 9 | 9 + 19 = 28 | 19 | 19 |

The first two rows happen twice each, and so does the third. That makes 7 calls.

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

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. In the later approaches there are 400,002 numbers to read.

#### Time complexity

**O(2^n).** Each level except the last doubles the number of calls: 2^n − 1 calls in total. Example 1 takes 31 calls. At a rough 10^8 simple steps per second, about 26 levels take a second.

#### Space complexity

**O(n)** for the recursion, one call per level.

#### The bridge to the next approach

> "The skill is either x or the factor of an earlier monster. So on each level there are at most n different skills, and the recursion asks the same questions again and again. A question is described by the last kill. Let me store one number for each possible last kill."

### Approach 2: A table over the last kill (too slow)

#### What I say out loud

> "Let time[i] be the smallest total time up to the moment when monster i is dead. The kill before it was some j < i, and between them I walked past everything. So my skill was f_j. I try every j."

#### Intuition

This is [[a11-1d-dp|dynamic programming]]: solve small questions first, store the answers, and build larger ones from them. I treat the start as a level 0 with the factor x and the time 0. Then "no kill before" is not a special case.

```text
time[i] = min over j < i of   time[j]   +   s[i] * f[j]
                              ^             ^
                              all up to j   kill i with the skill from j
```

#### Algorithm

1. Set `f[0] = x` and `time[0] = 0`.
2. For i = 1 to n: `time[i]` is the minimum of `time[j] + s[i] * f[j]` over all j from 0 to i − 1.
3. Print `time[n]`.

#### Why it is correct

Take the best plan that ends with killing i. It has a last kill j before i, or none, which is j = 0. The part up to j must take time[j]; otherwise I could replace it by a faster one, and the skill after j would still be f_j. The kill of i takes s_i · f_j. The loop tries this j. And each value that the loop computes belongs to a real plan.

#### Dry run

Example 2: x = 10, strengths `1 2 3 4 5 6`, factors `8 6 5 2 1 1`.

| i | s_i | Candidates for j = 0, 1, 2, … | time[i] |
|---|---|---|---|
| 1 | 1 | 10 | 10 |
| 2 | 2 | 20, 26 | 20 |
| 3 | 3 | 30, 34, 38 | 30 |
| 4 | 4 | 40, 42, 44, 50 | 40 |
| 5 | 5 | 50, 50, 50, 55, 50 | 50 |
| 6 | 6 | 60, 58, 56, 60, 52, 56 | 52 |

Look at the columns. The candidate of j = 0 grows by 10 per row, the one of j = 4 only by 2. The table is made of straight lines.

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

**O(n²).** Level i tries i earlier kills, together n(n + 1)/2. For n = 200,000 that is about 2 · 10^10 candidates, which takes minutes by the rough rule of 10^8 steps per second.

#### Space complexity

**O(n)** for `time` and the input.

#### The bridge to the next approach

> "For each level I compare all earlier kills again. What do I learn on one level that helps me on the next?
>
> Fix j. The candidate is time[j] + f_j · s. As a function of s, this is a straight line. It starts at the height time[j], and its slope is f_j. It doesn't depend on i at all. So I have a collection of lines, and level i asks for the lowest one at the place s_i.
>
> Two lines cross at most once. So if I draw all lines and follow the lowest border, each line appears in at most one piece. Most lines don't appear at all. If I keep only the border, in order, I can find the right piece by binary search."

### Approach 3: The lower border of the lines, with binary search

#### What I say out loud

> "Every earlier kill is a line with the start time[j] and the slope f_j. I keep only the lines that are the lowest somewhere. A new line is the flattest so far, so it goes to the end of my list. It may make the lines before it useless, and I remove those first. In the finished list, the lowest line moves from left to right as s grows. So I can find the piece for s_i by binary search."

#### Intuition

**The border.** For small s, a line with a low start wins. For large s, a flat line wins. Here are four lines of Example 2 after level 4. The lines of the levels 1 and 5 are left out.

```text
place s              0    1    2    3    4    5    6
line 0: 10s          0   10   20   30   40   50   60
line 2: 6s + 20     20   26   32   38   44   50   56
line 3: 5s + 30     30   35   40   45   50   55   60
line 4: 2s + 40     40   42   44   46   48   50   52
lowest line          0    0    0    0    0  0,2,4   4
```

Line 0 is the lowest up to s = 5, and then line 4 takes over. Line 3 is never the lowest. Line 2 touches the border in one point, at s = 5, but there the two others are as low. So line 2 isn't needed either.

This border is called the **lower envelope**. Finding it this way is called the **convex hull trick**, because the border bends in one direction like the hull of a set of points. The page [[cses-line-segments-trace-i|Line Segments Trace I]] uses the same idea for a maximum.

**Why a middle line can be useless for good.** Take three lines a, b, c from steep to flat.

- b gets below a at the point where a and b cross. Before that, a is lower.
- c gets below b at the point where b and c cross. After that, c is lower.

If c overtakes b *before or at the moment* when b overtakes a, there is no place left for b:

```text
b is needed:                       b is never needed:

      a/b cross     b/c cross            b/c cross     a/b cross
 ---------|-------------|------     ---------|-------------|------
 a lowest    b lowest    c lowest   a is below b  ...........|
                                             |... c is below b
```

On the right, a is below b up to the second mark, and c is below b from the first mark on. The two ranges overlap, so at every place one of them is at least as low as b. New lines can't change this, because a, b and c never move. So b may be removed for ever.

**The test without division.** The crossing of a and b is where time[a] + f_a · s = time[b] + f_b · s, that is s = (time[b] − time[a]) / (f_a − f_b). In the same way, b and c cross at (time[c] − time[b]) / (f_b − f_c). Both denominators are positive. So I multiply with them:

```text
b is useless  if   (time[c] - time[b]) * (f[a] - f[b])
                <= (time[b] - time[a]) * (f[b] - f[c])
```

**Is `long` enough?** Killing only monster i takes s_i · x ≤ 10^12, so each time[i] is at most 10^12. A difference of times is at most 10^12, a difference of factors is less than 10^6. The products stay below 10^18, and `long` goes up to about 9.2 · 10^18.

**Parallel lines.** If f_i equals the factor of the last line, the test would divide by zero in its original form. But I don't need the new line. The strengths rise, so time[i] is never smaller than time[i − 1]: the same plan with a weaker last monster takes at most as long. Between parallel lines, the one with the lower start wins, and that is the old one.

#### Algorithm

1. Start with the list that contains line 0: slope x, start 0.
2. For each level i, search the first place in the list whose next line is not at least as low at s_i. This is the lowest line. Set `time[i]` to its height.
3. If f_i equals the slope of the last line, go on with the next level.
4. While the list has two or more lines and the last one is useless between its predecessor and line i, remove it.
5. Append line i.

#### Why it is correct

**Invariant:** the list goes from steep to flat, the crossings of neighbours lie further and further to the right, and at every place s ≥ 0 the lowest line of the list is as low as the lowest of all lines so far.

- A removed line is never needed, as shown above. A skipped parallel line isn't either.
- After the removals, the crossing with the new line lies strictly behind the crossing before it. So the order of the crossings stays right.

**The binary search.** At the place s, a line is overtaken by its successor exactly if their crossing is at s or before. The crossings rise. So the answers to "is the next line at least as low?" are first yes, yes, … and then no, no, … The search finds the border between them. There, the line is lower than its successor and at least as low as its predecessor, and all other lines are higher or equal.

#### Dry run

Example 2. L2 means line 2, the line of level 2.

| i | s_i | Comparisons of the search | time[i] | Removed lines | List after the step |
|---|---|---|---|---|---|
| 1 | 1 | none, only L0 | 10 | none | L0, L1 |
| 2 | 2 | L0 = 20, L1 = 26 | 20 | L1 | L0, L2 |
| 3 | 3 | L0 = 30, L2 = 38 | 30 | none | L0, L2, L3 |
| 4 | 4 | L2 = 44, L3 = 50; then L0 = 40, L2 = 44 | 40 | L3, then L2 | L0, L4 |
| 5 | 5 | L0 = 50, L4 = 50 | 50 | none | L0, L4, L5 |
| 6 | 6 | L4 = 52, L5 = 56; then L0 = 60, L4 = 52 | 52 | none, L6 is parallel to L5 | L0, L4, L5 |

Level 4 removes two lines, one after the other. That is why the removal is a loop.

#### Java code

```java title="Approach 3: lower border of the lines, with binary search"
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

        long[] time = new long[n + 1];                      // time[j] = start of line j, f[j] = its slope
        int[] line = new int[n + 1];                        // the useful lines, from steep to flat
        int size = 1;                                       // line[0] = 0: the skill x and the time 0
        for (int i = 1; i <= n; i++) {
            int lo = 0, hi = size - 1;                      // find the lowest line at the place s[i]
            while (lo < hi) {
                int mid = (lo + hi) / 2;
                if (value(line[mid + 1], s[i], time, f) <= value(line[mid], s[i], time, f)) lo = mid + 1;
                else hi = mid;
            }
            time[i] = value(line[lo], s[i], time, f);

            if (f[i] == f[line[size - 1]]) continue;        // parallel, and it does not start lower
            while (size >= 2 && useless(line[size - 2], line[size - 1], i, time, f)) size--;
            line[size++] = i;
        }
        System.out.println(time[n]);
    }

    /** Is the line b, between the steeper line a and the flatter line c, never needed? */
    static boolean useless(int a, int b, int c, long[] time, int[] f) {
        return (time[c] - time[b]) * (f[a] - f[b]) <= (time[b] - time[a]) * (f[b] - f[c]);
    }

    /** The height of the line of level j at the place s. */
    static long value(int j, int s, long[] time, int[] f) {
        return time[j] + (long) f[j] * s;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** The binary search takes at most 18 comparisons per level. Each line is appended once and removed at most once, so all removals together cost O(n). For n = 200,000 that is at most about 3.6 · 10^6 comparisons.

#### Space complexity

**O(n)** for `time` and the list.

#### The bridge to the next approach

> "I haven't used that the strengths are sorted, except for parallel lines. The binary search starts from zero on each level. But the place s_i only moves to the right, and the lowest line moves to the right with it. So I can remember where I was. That's a pointer that never goes back."

### Approach 4: The lower border with a moving pointer (recommended)

#### What I say out loud

> "Same border, but without the search. The strengths rise, so once a line has been overtaken by the next one, it stays behind for all later levels. I drop it from the front. The front line is then the lowest one. New lines come in at the back. So the border is a queue in which both ends move."

#### Intuition

The border is a [[a5-monotonic-queue|monotonic queue]]: lines are removed at the front, because the place has moved past them, and at the back, because a new line makes them useless.

```text
Example 2           front                    back

before level 5      [ L0 ]  [ L4 ]                       place 5
level 5 asks          50      50     L4 is as low: drop L0 for good
                            [ L4 ]                       time[5] = 50
level 5 adds                [ L4 ]  [ L5 ]
level 6 asks                  52      56   L4 stays      time[6] = 52
```

Notice that L0 will never be looked at again. From s = 5 on, L4 is at least as low, and it gains with every step to the right.

The whole step for one level:

```mermaid title="One level i in the queue of lines"
flowchart TD
    A["ask at the place s_i"] --> B{"is the second line at least as low as the front line?"}
    B -- yes --> C["drop the front line"] --> B
    B -- no --> D["time_i = height of the front line"]
    D --> E{"is f_i equal to the slope of the last line?"}
    E -- yes --> F["next level"]
    E -- no --> G{"is the last line useless between its predecessor and line i?"}
    G -- yes --> H["remove the last line"] --> G
    G -- no --> I["append line i"] --> F
```

#### Algorithm

1. Start with the queue that contains line 0.
2. For each level i: while the second line is at least as low as the front line at s_i, drop the front line.
3. Set `time[i]` to the height of the front line at s_i.
4. If f_i equals the slope of the last line, continue with the next level.
5. While the queue has two or more lines and the last one is useless, remove it. Then append line i.
6. Print `time[n]`.

#### Why it is correct

**Invariant:** at every place from s_i on, the lowest line of the queue is as low as the lowest line of all levels before i. In the queue, the slopes fall and the crossings of neighbours rise.

- **Dropping at the front:** the second line is flatter and at least as low at s_i. So it is at least as low at every later place. All later levels ask at s_i or further to the right. The front line is not needed any more.
- **The front line is the lowest:** when the dropping stops, the second line has not passed the front line yet. The crossings rise, so the third line has not passed the second one either, and so on.
- **Removing at the back:** a useless line stays useless, as in Approach 3. The argument uses only the three lines themselves, so it doesn't matter that some lines at the front are already gone.

**The 30-second version to say to the interviewer:**

> "The time for level i is the minimum of time j plus f j times s i. For a fixed j that's a line in s. Slopes only fall, so new lines enter at the flat end. Strengths only rise, so I walk along the border from left to right and never go back. A middle line can be deleted if the new line overtakes it before it overtakes its predecessor, because then one of the two neighbours is always at least as low. Each line enters and leaves once, so it's linear."

#### Dry run

Example 2. For the test at the back I write both sides of the inequality; "≤" means that the line goes.

| i | s_i | At the front | time[i] | At the back | Queue |
|---|---|---|---|---|---|
| 1 | 1 | only L0 | 10 | append | L0, L1 |
| 2 | 2 | 20 against 26: stay | 20 | L1: 20 ≤ 20, remove | L0, L2 |
| 3 | 3 | 30 against 38: stay | 30 | L2: 40 > 20, keep | L0, L2, L3 |
| 4 | 4 | 40 against 44: stay | 40 | L3: 10 ≤ 30, remove; L2: 80 ≤ 80, remove | L0, L4 |
| 5 | 5 | 50 against 50: drop L0 | 50 | one line only: append | L4, L5 |
| 6 | 6 | 52 against 56: stay | 52 | f_6 = f_5: skip | L4, L5 |

**Example 1**, in the same form:

| i | s_i | At the front | time[i] | At the back | Queue |
|---|---|---|---|---|---|
| 1 | 20 | only L0 | 2000 | append | L0, L1 |
| 2 | 30 | 3000 against 4700: stay | 3000 | L1: 10000 ≤ 60000, remove | L0, L2 |
| 3 | 30 | 3000 against 4800: stay | 3000 | L2: 0 ≤ 120000, remove | L0, L3 |
| 4 | 50 | 5000 against 4000: drop L0 | 4000 | f_4 = f_3: skip | L3 |
| 5 | 90 | only L3 | 4800 | append | L3, L5 |

#### Java code

```java title="Approach 4: lower border with a moving pointer (recommended)"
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

        long[] time = new long[n + 1];                      // time[j] = start of line j, f[j] = its slope
        int[] line = new int[n + 1];                        // the useful lines, from steep to flat
        int head = 0, tail = 0;                             // they are line[head..tail]; line 0 is there already
        for (int i = 1; i <= n; i++) {
            // The place s[i] never moves back to the left: a line that has been passed is gone for good.
            while (head < tail && value(line[head + 1], s[i], time, f) <= value(line[head], s[i], time, f)) head++;
            time[i] = value(line[head], s[i], time, f);

            if (f[i] == f[line[tail]]) continue;            // parallel, and it does not start lower
            while (head < tail && useless(line[tail - 1], line[tail], i, time, f)) tail--;
            line[++tail] = i;
        }
        System.out.println(time[n]);
    }

    /** Is the line b, between the steeper line a and the flatter line c, never needed? */
    static boolean useless(int a, int b, int c, long[] time, int[] f) {
        return (time[c] - time[b]) * (f[a] - f[b]) <= (time[b] - time[a]) * (f[b] - f[c]);
    }

    /** The height of the line of level j at the place s. */
    static long value(int j, int s, long[] time, int[] f) {
        return time[j] + (long) f[j] * s;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Each line is appended at most once. It leaves the queue at most once, at the front or at the back. So over the whole run, both inner loops together remove at most n lines. Every level adds at most two failed checks. For n = 200,000 that is far below a million comparisons.

I counted the removals in four large inputs with n = 200,000. For random sorted values, 5 lines were dropped at the front and 181,284 at the back, and the queue never held more than 22 lines. With slopes that fall evenly and strengths that grow like i², it held up to 1,733 lines.

#### Space complexity

**O(n)**: `time`, `line` and the input arrays. That is about 4 MB for n = 200,000.

## 5. Comparison table

n = number of levels. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both choices | O(2^n) | O(2^n) | O(n) recursion |
| 2. Table over the last kill | O(n²) | O(n²) | O(n) |
| 3. Lower border, binary search | O(n log n) | O(n log n) | O(n) |
| 4. Lower border, moving pointer | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both choices | Follows the rules directly | Useless above about 25 levels | To check other programs on small inputs |
| 2. Table over the last kill | Five lines, no geometry, needs no sorted input | 2 · 10^10 steps for the largest n | If n is at most a few thousand |
| 3. Lower border, binary search | Works for places in any order | One more loop to get right | If the slopes are sorted but the strengths are not |
| 4. Lower border, moving pointer | Linear, and shorter than Approach 3 | Needs both lists sorted | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the formula of Approach 2, because everything else is built on it. Then say the sentence "for a fixed j this is a line in s". Draw three lines and explain when the middle one is useless.

**Is it optimal?** In the worst case, a correct program has to read essentially all strengths and factors, so O(n) is a lower bound. Approach 4 reaches it.

**When another one is better in practice:** if n is small, Approach 2 is the safest program. If one of the two lists isn't sorted, the pointer or even the queue is no longer possible. [[cses-monster-game-ii|Monster Game II]] is that problem.

**Where to stop:** after Approach 4. If the time is short, Approach 3 without the pointer is a complete solution too.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the start as level 0, with the factor x and the time 0. Then the first kill needs no special case."

> "A line needs no object. Line j is `time[j]` and `f[j]`, so the queue holds level numbers only."

> "At the front I use `<=`: if the second line is equally low, it's the flatter one, so it's better from here on."

> "At the back I also use `<=`. If all three lines meet in one point, the middle one isn't needed."

> "Both loops check `head < tail`. There is always at least one line left, and I never remove past the front."

> "The products stay below 10^18, so `long` is enough. I write the bound as a comment if you like."

### Testing out loud

**A normal case, Example 1:** the queue goes L0 L1, then L0 L2, then L0 L3. At level 4, line 3 is lower than line 0, 4000 against 5000. The last level gives 3000 + 90 · 20 = 4800. Correct.

**One level, `1 7`, strength 5, factor 3:** the queue has only L0. time[1] = 35. It prints `35`. Correct.

**All factors equal, x = 5, strengths `2 3 4`, factors `5 5 5`:** each new line is parallel to L0 and is skipped. The times are 10, 15 and 20. It prints `20`, which is 4 · 5: go straight to the last monster. Correct.

**All strengths equal, x = 5, strengths `4 4 4 4`, factors `3 2 1 1`:** L0 always has the height 20. The others have 32, 28 and 24. L1 and L2 are removed at the back, and L4 is skipped as parallel. It prints `20`. Correct.

**A late improvement, x = 9, strengths `1 1 10`, factors `9 1 1`:** the line of level 1 is parallel to L0 and is skipped. Level 2 gives the line s + 9. At level 3 it is 90 against 19, so L0 is dropped. It prints `19`. Correct.

**The largest values, x = 10^6, strengths `1000000 1000000`, factors `1000000 1`:** L1 is parallel to L0. time[2] = 10^12. It prints `1000000000000`. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = 100. The Approaches 2, 3 and 4 pass it. Approach 1 can't finish 100 levels. As one test is little, I also compared all programs with a search over all sets of kills on 1,500 random inputs, and the fast ones with a separate program on inputs with n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Free walking, replaced factor, both lists sorted, one example by hand |
| Table over the last kill | 6 min | State, formula, level 0, cost |
| From formula to lines | 5 min | Fix j, draw lines, lowest border |
| Useless middle line | 8 min | Picture, crossings, inequality, size of the products |
| Code | 9 min | Front loop, height, parallel check, back loop |
| Test | 5 min | Example 1, one level, equal factors |
| Challenges and follow-ups | 6 min | Unsorted lists, printing the plan |
| Reserve | 2 min | |

**Where the time should go:** into the picture of three lines. The inequality is easy to write in the wrong direction, and the picture tells you which one is right.

**If you get stuck:**

1. If you don't see the lines, write the candidates of Approach 2 as a table, one column per j. Look at how a column changes from row to row.
2. If you forget the inequality, write the two crossing points as fractions. "c overtakes b not later than b overtakes a" is a comparison of these fractions.
3. If the back loop doesn't work out, hand in Approach 2 and say what is missing. It is correct, and you can explain where the lines come from.

## 9. Interviewer challenges

### About the idea

#### Why can you delete a line for good? A later level might need it.

**What they are testing:** whether you can prove the central step.

**How to reason:** compare the middle line with its two neighbours at every possible place, not only at the current one.

**What I say:** "Let b lie between the steeper line a and the flatter line c. Up to the crossing of a and b, a is at least as low as b. From the crossing of b and c on, c is at least as low. If the second crossing isn't behind the first one, these two ranges cover all places. So at each place, b has a neighbour that is at least as good. The three lines don't change later, so this stays true."

**Nuance:** a itself may be deleted later, but only because of lines that replace it in the same sense. So the lowest border never loses anything.

#### Where exactly do you use that both lists are sorted?

**What they are testing:** whether you know what each assumption buys.

**How to reason:** look for each place in the code where an order is needed.

**What I say:** "The falling factors let me append each new line at the end. Without this order I'd have to insert in the middle. The rising strengths let me drop lines at the front, and they make sure that a parallel new line is never lower. If only the strengths were unsorted, I'd keep the list and use binary search, with one more check for parallel lines. If the factors are unsorted too, I'd take a Li Chao tree."

**Nuance:** Approach 3 as written skips parallel lines, and this uses the sorted strengths. For unsorted strengths, a parallel line with a lower start has to replace the old one.

#### Can your products overflow?

**What they are testing:** care with number ranges.

**How to reason:** bound `time` first, then the differences.

**What I say:** "time[i] is at most s_i · x, because I can walk to monster i directly. That's at most 10^12. Differences of times are at most 10^12, and differences of factors are below 10^6. So each product is below 10^18. That fits into `long` with a factor of 9 to spare."

**Nuance:** if times could reach 10^17, for example with squared sums, this test would overflow. Then I'd compare rounded crossing points instead. [[cses-subarray-squares|Subarray Squares]] needs that.

### About the choice

#### Isn't there a simple greedy rule, such as "kill if it pays off for the next monster"?

**What they are testing:** whether you check a tempting shortcut.

**How to reason:** look for a small input in which a kill pays off only a little.

**What I say:** "I tried it. Kill monster i if killing i and then i + 1 is faster than going to i + 1 with the old skill. In Example 1 this gives 4800, which is right. In Example 2 it gives 56 instead of 52. The gain for one monster doesn't tell me if a better investment comes soon."

**Nuance:** I ran this rule in a small test program. It failed on more than a tenth of 60,000 small random inputs.

## 10. Follow-up questions the interviewer might ask

**"What if neither the strengths nor the factors are sorted?"**
The formula stays the same. Lines arrive with any slope and places come in any order, so I'd use a Li Chao tree: O(n log S) for strengths up to S, and O(S) space. This is [[cses-monster-game-ii|Monster Game II]].

**"Print the levels that are killed."**
Store the front line's level as `from[i]` when `time[i]` is set. Then follow `from` from n back to 0 and reverse. O(n) time and space.

**"Killing monster i has an extra fixed cost c_i."**
Add c_i to `time[i]` after the query. The line starts at the new value. The formula has the same shape. But now a new parallel line can start lower than the old one, so the skip rule must compare the starts. O(n) time and space.

**"You may kill at most k monsters."**
Use one layer per number of kills. A layer takes its lines from the layer before. O(n · k) time, and O(n) space with two layers. [[cses-subarray-squares|Subarray Squares]] has this form.

**"What if you want the maximum time?"**
Then the upper border is needed. With falling slopes and rising places, the steepest lines win in the end, and those came first. So the queue has to be read from the other side: lines leave at the back for both reasons, and the structure is a stack. The easier way is a tree or binary search, O(n log n) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using a local rule.** "Kill if it pays off for the next monster" gives 56 for Example 2 instead of 52 (verified).
- **Answering with the smallest `time`.** The last monster must be killed, so the answer is `time[n]`. In Example 1, `time[1]` is 2000, but the game isn't won.
- **Never removing the middle line.** Without the loop at the back, the pointer stops at a useless line and never sees the good one behind it. Example 1 gives 9000 (verified).
- **Thinking that few lines remain, so the removal can be skipped.** The number of lines on the border is not the point. The order of the crossings is what makes the front line the lowest.

### Implementation mistakes

> [!MISTAKE] The inequality in the wrong direction
> With `>=` instead of `<=` in `useless`, Example 1 gives 9000 and Example 2 gives 56 (verified). Good lines are removed and bad ones stay.

- **`if` instead of `while` at the back.** For x = 11, strengths `1 5 5 8` and factors `10 8 2 2`, the program prints 88 instead of 71 (verified). Both examples still pass, so they don't show this bug.
- **`int` in the product.** Without the cast to `long`, one monster of strength 10^6 with x = 10^6 gives `-727379968` (verified).
- **Forgetting line 0.** Then the plan "no kill before" is missing, and the first level has no line to ask.
- **Adding line i before the question of level i.** Then level i could use its own factor. The kill of i must use an earlier one.

## 12. Pattern recognition

**The pattern:** the convex hull trick for dynamic programming. If the cost splits into a part of j, a part of i, and a product of one number of j and one number of i, each j is a line, and each i asks for the lowest line at a place.

**Signals in the problem statement:**

- The simple table has the form "minimum over all earlier j", with n around 10^5.
- The transition contains a product such as s_i · f_j.
- Something is sorted, or a sum that only grows appears in the product.
- The state is only the last choice.

**Related problems in this list:**

- [[cses-monster-game-ii|Monster Game II]]: the same formula without sorted lists.
- [[cses-subarray-squares|Subarray Squares]]: a square of a sum turns into a product, and there are k layers.
- [[cses-line-segments-trace-i|Line Segments Trace I]]: the border of a set of lines, without dynamic programming.
- [[cses-lines-and-queries-i|Lines and Queries I]]: lines and questions in any order.
- [[cses-sliding-window-minimum|Sliding Window Minimum]]: the same kind of queue, in which old and useless entries leave at different ends.
- [[cses-convex-hull|Convex Hull]]: the same removal of middle elements, for points.

**Takeaway:** when a transition contains a product of an old number and a new number, fix the old part and look at it as a line.

## 13. 60-second revision card

**Key insight:** time[i] = min over j < i of time[j] + f_j · s_i. For a fixed j this is a line in s.

**Invariant:** the queue holds lines with falling slopes and rising crossings, and its front line is the lowest at the current place.

**Complexity:** O(n) time, O(n) space, because each line enters and leaves once.

**Code skeleton:**

```java title="Monster Game I with a queue of lines"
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
        long[] t = new long[n + 1];
        int[] q = new int[n + 1];
        int head = 0, tail = 0;
        for (int i = 1; i <= n; i++) {
            while (head < tail && t[q[head + 1]] + (long) f[q[head + 1]] * s[i] <= t[q[head]] + (long) f[q[head]] * s[i]) head++;
            t[i] = t[q[head]] + (long) f[q[head]] * s[i];
            if (f[i] == f[q[tail]]) continue;
            while (head < tail && (t[i] - t[q[tail]]) * (f[q[tail - 1]] - f[q[tail]])
                    <= (t[q[tail]] - t[q[tail - 1]]) * (f[q[tail]] - f[i])) tail--;
            q[++tail] = i;
        }
        System.out.println(t[n]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `while`, not `if`, at both ends.
- Skip a line that is parallel to the last one.
- `<=` means "c overtakes b not later than b overtakes a": remove b.
- Products need `long`; they stay below 10^18.
- The answer is `time[n]`.

**What to say in one breath:** "The last kill decides everything, so time i is the minimum of time j plus f j times s i. Each j is a line. Slopes fall, so new lines go to the back, and I first remove lines that are useless between their neighbours. Strengths rise, so I drop overtaken lines at the front. The front line gives the answer, and everything is linear."
