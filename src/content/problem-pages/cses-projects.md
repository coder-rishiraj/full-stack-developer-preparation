---
problemId: cses-projects
title: Projects
source: cses
sourceUrl: https://cses.fi/problemset/task/1140
difficulty: medium
patterns: [dp, intervals, binary-search, sorting]
relatedLessons: [a10-interval-scheduling, a11-1d-dp, a3-lower-upper-bounds, a11-memoization, a2-intervals]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You are offered n projects. Each has a first day, a last day and a reward. If you take a project, you work on it every day from its first to its last day, and you get the reward. On any day you can work on one project only. Find the largest total reward.

**Example 1** (the CSES example)

- Input: `4` / `2 4 4` / `3 6 6` / `6 8 2` / `5 7 3`
- Output: `7`
- Why: take the project on days 2–4 (reward 4) and the one on days 5–7 (reward 3). The project with reward 6 occupies days 3–6 and overlaps all the others.

**Example 2** (an extra example)

- Input: `5` / `2 5 9` / `6 8 5` / `1 3 4` / `9 10 2` / `4 6 7`
- Output: `16`
- Why: days 2–5 (9), 6–8 (5) and 9–10 (2) give 16. The other chain is 1–3 (4), 4–6 (7) and 9–10 (2), which gives 13. The projects 4–6 and 6–8 do not go together, because both need day 6.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a_i ≤ b_i ≤ 10^9: the first and the last day. A project can last a single day.
- 1 ≤ p_i ≤ 10^9: the reward.
- Input: n, then one line `a_i b_i p_i` per project. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The final program is about twenty lines after the input. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 2 on a line of days. Mark which pairs of projects can both be taken.
3. If you know a rule for the version in which all rewards are equal, test it on Example 2.
4. Say in one sentence what you would need to know if you had already decided about all projects but one.
5. Only then write code. Test it with one project, with two projects that share one day, and with large rewards.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the project that ends last of all. There are two possibilities for it. For each one, which projects are still in question afterwards?

> [!HINT] Hint 2: the kind of tool you need
> Sort by the last day. Then "everything that ends before this project starts" is a beginning of the sorted list. So you need answers only for beginnings of the list, and there are n + 1 of them. Store them in a table: this is dynamic programming.

> [!HINT] Hint 3: almost the whole plan
> best[i] is the largest reward from the first i projects in the order of their last days. For the next project, take the larger of "skip it", which is best[i], and "take it", which is its reward plus best[j]. Here j is the number of projects whose last day is smaller than its first day. Find j with a binary search, and store the money in 64 bits.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `7` for Example 1 and `16` for Example 2
- [ ] Two projects that share exactly one day are never both taken
- [ ] I have an input on which "take the project that ends first" loses money
- [ ] I know the largest possible answer and the type it needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose projects that do not overlap and add up their rewards. A project is all or nothing?

**Interviewer:** Yes. You work on it for all its days, or you leave it.

**Me:** The limits are days, not moments. If one project ends on day 6 and another one starts on day 6, I would need both on day 6.

**Interviewer:** And that is not possible.

**Me:** So the next project has to start on a later day, strictly. If one ends on day 5, another can start on day 6 without a break?

**Interviewer:** Yes. In the first example, 2–4 and 5–7 fit together.

**Me:** Good. Let me check that example by hand. The best single project is 6, on days 3–6. It overlaps 2–4 on days 3 and 4, 5–7 on days 5 and 6, and 6–8 on day 6. So it stands alone. The pair 2–4 and 5–7 gives 4 + 3 = 7. The pair 2–4 and 6–8 gives 6. So 7.

**Interviewer:** Good. What about the size of the answer?

**Me:** 200,000 projects with 10^9 each could all fit one after the other, so up to 2 · 10^14. I need a `long`. And days go up to 10^9, so I can't have an array with one entry per day.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is about 4 · 10^6 steps and fits. O(n²) is 4 · 10^10 and does not. |
| 1 ≤ a_i ≤ b_i ≤ 10^9 | Days fit in an `int`. An array over all days does not fit into memory. |
| a_i = b_i is allowed | A project of one day is normal input. |
| 1 ≤ p_i ≤ 10^9 | One reward fits in an `int`, the total can reach 2 · 10^14 and needs a `long`. |
| Only one project during a day | First and last day both belong to a project. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Sharing one day is a conflict | "Compatible" means last day < next first day, a strict comparison. |
| No free day is needed between two projects | 2–4 and 5–7 can both be taken. |
| A project cannot be done in part | The choice per project is take or skip. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The projects come in any order | The first example is not sorted by the last day. |
| I print only the amount | The output is one integer. Listing the projects would be a follow-up. |

### Edge cases I will keep in mind

- One project: the answer is its reward.
- Two projects that share exactly one day.
- Two projects on neighbouring days.
- Several projects with the same days.
- Projects nested inside each other.
- A total above the `int` range, and a project that ends on day 10^9.

## 4. Think out loud: from first idea to best solution

> "Trying all subsets is correct and exponential. The rule for the unweighted version, take what ends first, fails here, because a project can be worth more than all it blocks. But the order by last day still helps. If I look at the last project in that order, I either skip it or take it, and in both cases the rest is a beginning of the same list. So there are only n + 1 different questions. I store the answers. What's left is finding the last compatible project fast, and since the ends are sorted, that's a binary search."

### Approach 1: Take or skip every project (too slow)

#### What I say out loud

> "For each project there are two choices, take it or skip it. I go through them in input order and remember which ones I have taken. I may take a project only if it shares no day with those. At the end I keep the best total. That's up to 2^n paths."

#### Intuition

This is the direct translation of the statement. Two projects share a day exactly when each of them starts no later than the other one ends.

#### Algorithm

1. `decide(i, count)` returns the most money that projects i, i + 1, … can still add, when `count` projects are already taken.
2. Skip project i: `decide(i + 1, count)`.
3. If project i shares no day with the taken ones, also try taking it: write it into `taken[count]`, and compute its reward plus `decide(i + 1, count + 1)`.
4. Return the larger value. After the last project, return 0.

#### Why it is correct

- **Only valid answers:** a project is taken only after it was compared with every project taken before.
- **Cannot miss one:** every set of projects corresponds to one sequence of take and skip decisions. If the set is allowed, none of its take decisions is refused.

#### Dry run

Example 1 with P1 = 2–4 (4), P2 = 3–6 (6), P3 = 6–8 (2), P4 = 5–7 (3). The left branch at each project is "skip". Since only complete paths matter, here they are, in the order in which the program reaches them:

```text
P1     P2     P3     P4      total
skip   skip   skip   skip    0
skip   skip   skip   take    3
skip   skip   take   X       2     P4 shares days 6 and 7 with P3
skip   take   X      X       6     P3 shares day 6, P4 days 5 and 6
take   X      skip   skip    4     P2 shares days 3 and 4 with P1
take   X      skip   take    7     best
take   X      take   X       6     P4 shares days 6 and 7 with P3
```

An X means that the project does not fit, so only "skip" is possible. The program prints `7`. Seven of the 2^4 = 16 possible paths survive, after 18 calls. Between two paths the array `taken` needs no cleaning: `count` says how much of it is valid, and the next "take" overwrites the slot.

Example 2 has 16 such paths, takes 41 calls and prints `16`.

#### Java code

```java title="Approach 1: take or skip every project, O(n · 2^n) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] start;
    static int[] end;
    static int[] reward;
    static int[] taken;                                  // indices of the projects taken so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        start = new int[n];
        end = new int[n];
        reward = new int[n];
        taken = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            start[i] = (int) in.nval;
            in.nextToken();
            end[i] = (int) in.nval;
            in.nextToken();
            reward[i] = (int) in.nval;
        }
        System.out.println(decide(0, 0));
    }

    /** The most money projects i, i + 1, ... can still add when `count` projects are taken. */
    static long decide(int i, int count) {
        if (i == start.length) return 0;
        long best = decide(i + 1, count);                // skip project i
        if (fits(i, count)) {
            taken[count] = i;                            // a later take overwrites this slot
            best = Math.max(best, reward[i] + decide(i + 1, count + 1));
        }
        return best;
    }

    /** True if project i shares no day with any project taken so far. */
    static boolean fits(int i, int count) {
        for (int t = 0; t < count; t++) {
            int other = taken[t];
            if (start[i] <= end[other] && start[other] <= end[i]) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n · 2^n)** in the worst case. If nothing overlaps, both choices are always open, and there are 2^(n + 1) − 1 calls. A counter shows 131,071 for n = 16. Each call compares the project with up to n taken ones. n = 40 is already hopeless, and we need 2 · 10^5.

#### Space complexity

**O(n)**: the array `taken` and a recursion of depth n + 1.

#### The bridge to the next approach

> "What makes two paths different? The set of taken projects, and I drag it along only to check for conflicts. Can I choose an order in which one number is enough for the check? If I sort by the last day, then the project I look at ends latest of all so far. It fits with a set of earlier ones exactly when all of them end before it starts."

> "And now I look from the back. The last project is skipped, or taken. If it's skipped, the rest is the first n − 1 projects. If it's taken, the rest is all projects that end before it starts, and in the sorted list these are the first few. So every question has the form 'best from the first i projects'. That's n + 1 questions, not 2^n."

### Approach 2: Table over the sorted projects, scan for the last one that fits (too slow)

#### What I say out loud

> "I sort by last day. `best[i]` is the most money from the first i projects. For the next project I compare skipping, which is `best[i]`, with taking, which is its reward plus `best[before]`, where `before` is how many projects end before it starts. I find `before` by walking back from the project. The walk can be long, so the worst case is quadratic."

#### Intuition

First, why not the simple rule from [[cses-movie-festival|Movie Festival]]? There you take the project that ends first, skip what overlaps, and repeat. It works because every movie is worth the same. With rewards it can lose:

| Rule | Input where it fails | It earns | Possible |
|---|---|---|---|
| Ends first | Example 2 | 4 + 7 + 2 = 13 | 16 |
| Highest reward first | 1–10 (5), 1–4 (4), 5–10 (4) | 5 | 8 |

The first rule can even be arbitrarily bad: 1–2 with reward 1 blocks 2–9 with reward 100. We cannot decide on a project by looking at it alone. We have to compare two complete plans, one with it and one without it.

Storing the results for smaller inputs and building the larger ones from them is called [[a11-1d-dp|dynamic programming]].

Here are the projects of Example 2, sorted by last day:

```text
day       1  2  3  4  5  6  7  8  9  10
1-3       == == ==                          reward 4
2-5          == == == ==                    reward 9
4-6                == == ==                 reward 7
6-8                      == == ==           reward 5
9-10                              == ==     reward 2
```

Take the row 6–8. The projects that end before day 6 are the first two rows. The third row, 4–6, ends on day 6 and does not fit. Since the right ends go down the list in increasing order, the fitting projects are always the top rows, without a gap.

#### Algorithm

1. Sort the projects by last day. `best[0]` = 0.
2. For i from 0 to n − 1:
   - start with `before` = i, and lower it while project `before − 1` ends on or after the first day of project i;
   - `take` = reward of project i + `best[before]`;
   - `best[i + 1]` = the larger of `best[i]` and `take`.
3. Print `best[n]`.

#### Why it is correct

Look at the first i + 1 projects and any best choice among them.

- **Project i is not chosen.** Then the choice uses only the first i projects, and `best[i]` is the most they can give.
- **Project i is chosen.** Every other chosen project ends no later than project i, because of the sorting. It must not share a day with project i, so it has to lie completely before it: last day < first day of project i. These are exactly the first `before` projects, and the most they can give is `best[before]`.

There is no third case, and both values can be reached. So the larger one is `best[i + 1]`.

#### Dry run

Example 2, sorted by last day:

| i | Project | Walk back | before | Take | Skip: best[i] | best[i + 1] |
|---|---|---|---|---|---|---|
| 0 | 1–3, 4 | nothing before it | 0 | 4 + 0 = 4 | 0 | 4 |
| 1 | 2–5, 9 | past 1–3 | 0 | 9 + 0 = 9 | 4 | 9 |
| 2 | 4–6, 7 | past 2–5, stop at 1–3 | 1 | 7 + 4 = 11 | 9 | 11 |
| 3 | 6–8, 5 | past 4–6, stop at 2–5 | 2 | 5 + 9 = 14 | 11 | 14 |
| 4 | 9–10, 2 | stop at 6–8 at once | 4 | 2 + 14 = 16 | 14 | 16 |

It prints `16`. Look at i = 2: up to there the plan 4 + 7 = 11 is the best one. At i = 3 the older value `best[2]` = 9 wins, and the plan with 4–6 is dropped. A greedy program could not go back like this.

#### Java code

```java title="Approach 2: table with a scan, O(n²) (only for small n)"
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
        int[][] projects = new int[n][3];                // {first day, last day, reward}
        for (int[] project : projects) {
            for (int j = 0; j < 3; j++) {
                in.nextToken();
                project[j] = (int) in.nval;
            }
        }
        Arrays.sort(projects, (x, y) -> Integer.compare(x[1], y[1]));   // by last day
        long[] best = new long[n + 1];                   // best[i] = most money from the first i
        for (int i = 0; i < n; i++) {
            int before = scanBack(projects, i);
            long take = projects[i][2] + best[before];
            best[i + 1] = Math.max(best[i], take);
        }
        System.out.println(best[n]);
    }

    /** How many projects end before project i starts. They are the first ones in the order. */
    static int scanBack(int[][] projects, int i) {
        int before = i;
        while (before > 0 && projects[before - 1][1] >= projects[i][0]) before--;
        return before;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. The sort is O(n log n). For each project the walk back passes all projects that overlap it. If all n projects overlap each other, that is 0 + 1 + … + (n − 1) = n(n − 1)/2 steps. A counter gives 12,497,500 for n = 5,000. For n = 2 · 10^5 it is 2 · 10^10, too much for one second.

If few projects overlap, the walks are short and this version is fast.

#### Space complexity

**O(n)** for the table and the projects.

#### The bridge to the next approach

> "The table is fine: n entries, constant work each. The walk back is what's slow. What am I looking for there? The place where the last days change from 'before my first day' to 'not before'. The list is sorted by last day, so it's all yes and then all no. For the border between yes and no, I don't need to walk. I can halve the range."

### Approach 3: Table with binary search (recommended)

#### What I say out loud

> "Same table, same order. To find how many projects end before day a, I do a binary search on the sorted last days. The comparison is strict, because days are inclusive. That's log n per project, O(n log n) in total, the same as the sort."

#### Intuition

This is a [[a3-lower-upper-bounds|binary search for a boundary]]. We do not look for an exact value but for the first project whose last day is not smaller than `day`. Its index is also the number of projects before it, which is the index we need in `best`.

Here are the decisions for Example 2. An arrow to the left says which stored value a "take" builds on:

```mermaid title="Where each value of best comes from in Example 2"
flowchart LR
  B0["best[0] = 0"] -->|"take 1-3: +4"| B1["best[1] = 4"]
  B0 -->|"take 2-5: +9"| B2["best[2] = 9"]
  B1 -->|"take 4-6: +7"| B3["best[3] = 11"]
  B2 -->|"take 6-8: +5"| B4["best[4] = 14"]
  B4 -->|"take 9-10: +2"| B5["best[5] = 16"]
```

In this example taking wins every time, so every value has one arrow from a "take". The arrow into `best[4]` comes from `best[2]` and jumps over `best[3]`. Follow the arrows back from `best[5]`, and you read the best plan: 9–10, 6–8, 2–5.

#### Algorithm

1. Sort the projects by last day. `best[0]` = 0.
2. For each project i, call `endingBefore(projects, i, first day of project i)`:
   - keep a range `lo..hi` that contains the answer, at the start 0..i;
   - look at the middle project. If it ends before `day`, the answer is larger than `mid`, so `lo = mid + 1`. Otherwise `hi = mid`;
   - when `lo == hi`, this is the number.
3. `best[i + 1] = max(best[i], reward + best[before])`.
4. Print `best[n]`.

#### Why it is correct

The recurrence is the one from Approach 2. The search finds the same `before`:

- **Invariant of the search:** all projects with an index below `lo` end before `day`, and all projects from `hi` up to i − 1 do not. Each step keeps this true, because the last days are sorted, so one look at `mid` decides about a whole half.
- **End:** the range gets smaller in every step. At `lo == hi` there is no project left in doubt.

**Invariant of the main loop:** `best[i]` is the largest reward possible with the first i projects.

**The 25-second version:** "Sort by last day. The last project is skipped or taken. Skipped: the answer is the one without it. Taken: everything else must end before it starts, and in this order that's the first j projects, so I add their stored answer. The larger one wins. j comes from a binary search."

#### Dry run

Example 2, now with the steps of the search:

| i | Project | Search | before | Take | Skip | best[i + 1] |
|---|---|---|---|---|---|---|
| 0 | 1–3, 4 | range is empty | 0 | 4 | 0 | 4 |
| 1 | 2–5, 9 | mid 0: 3 < 2? no | 0 | 9 | 4 | 9 |
| 2 | 4–6, 7 | mid 1: 5 < 4? no; mid 0: 3 < 4? yes | 1 | 7 + 4 = 11 | 9 | 11 |
| 3 | 6–8, 5 | mid 1: 5 < 6? yes; mid 2: 6 < 6? no | 2 | 5 + 9 = 14 | 11 | 14 |
| 4 | 9–10, 2 | mid 2: 6 < 9? yes; mid 3: 8 < 9? yes | 4 | 2 + 14 = 16 | 14 | 16 |

It prints `16`. The question "6 < 6? no" in row 3 is the place where the inclusive days matter.

#### Java code

```java title="Approach 3: table and binary search (O(n log n))"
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
        int[][] projects = new int[n][3];                // {first day, last day, reward}
        for (int[] project : projects) {
            for (int j = 0; j < 3; j++) {
                in.nextToken();
                project[j] = (int) in.nval;
            }
        }
        Arrays.sort(projects, (x, y) -> Integer.compare(x[1], y[1]));   // by last day
        long[] best = new long[n + 1];                   // best[i] = most money from the first i
        for (int i = 0; i < n; i++) {
            int before = endingBefore(projects, i, projects[i][0]);
            long take = projects[i][2] + best[before];
            best[i + 1] = Math.max(best[i], take);       // skip project i, or take it
        }
        System.out.println(best[n]);
    }

    /** How many of the first `count` projects have their last day before `day`. */
    static int endingBefore(int[][] projects, int count, int day) {
        int lo = 0;
        int hi = count;                                  // the answer is always in lo..hi
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (projects[mid][1] < day) lo = mid + 1;    // strictly before: days are inclusive
            else hi = mid;
        }
        return lo;
    }
}
```

`StreamTokenizer` reads 6 · 10^5 numbers without creating strings. It stores them as `double`, which is exact for whole numbers up to 10^9.

#### Time complexity

**O(n log n)**, in the worst case too. The sort needs O(n log n) comparisons. Then there are n searches with at most about log₂ n + 1 steps. For 200,000 projects one after the other, a counter shows 3,137,875 search steps, about 16 per project. By the rough guide of 10^8 simple steps per second, that is a small part of a second.

#### Space complexity

**O(n)**: the projects as small arrays, the table with n + 1 values of type `long`, and temporary memory for the sort.

#### The bridge to the next approach

> "This is the answer I'd give. There's another way to cut the problem: not project by project, but day by day. How much money can I have by the end of day d? With days up to 10^9 I can't store every day, but only the days where a project starts or ends matter. It has the same cost here, and it becomes the better one when the number of days is small."

### Alternative: One value per day (best when there are few days)

#### What I say out loud

> "I collect all days that occur, sort them and remove duplicates. Then I walk through them. On each day, the money is at least what I had the day before. If projects end today, I check each one: its reward plus the money I had before its first day."

#### Intuition

Between two days that occur in the input nothing changes, so we can skip them. Replacing large values by their position in the sorted list of different values is called **coordinate compression**.

If the days were at most, say, 10^6, we would not need compression or sorting. An array over the days would do, in O(n + D) time for D days.

#### Algorithm

1. Put all first and last days into one array, sort it and keep the different values: `days[0..m-1]`.
2. Group the projects by last day. The code uses linked lists in two arrays.
3. `money[d]` is the most money that can be finished before `days[d]`, and `money[0]` = 0.
4. For each d: start with `money[d]`. For each project that ends on `days[d]`, find the position s of its first day, and compare with reward + `money[s]`. The largest value becomes `money[d + 1]`.
5. Print `money[m]`.

#### Why it is correct

On the last day of the plan so far, either nothing ends, and the value of the earlier days is right, or exactly one project ends. That project occupies all days from its first one, so the rest of the plan must be finished before that day. This is `money[s]`, which is known already, since s ≤ d.

#### Dry run

Example 2. Day 7 does not occur in the input, so it gets no entry:

| Day | Ends today | money before | Candidates | money after |
|---|---|---|---|---|
| 1 | none | 0 | | 0 |
| 2 | none | 0 | | 0 |
| 3 | 1–3 | 0 | 4 + 0 (before day 1) | 4 |
| 4 | none | 4 | | 4 |
| 5 | 2–5 | 4 | 9 + 0 (before day 2) | 9 |
| 6 | 4–6 | 9 | 7 + 4 (before day 4) | 11 |
| 8 | 6–8 | 11 | 5 + 9 (before day 6) | 14 |
| 9 | none | 14 | | 14 |
| 10 | 9–10 | 14 | 2 + 14 (before day 9) | 16 |

It prints `16`.

#### Java code

```java title="Alternative: one value per occurring day (O(n log n))"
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
        int[][] projects = new int[n][3];                // {first day, last day, reward}
        for (int[] project : projects) {
            for (int j = 0; j < 3; j++) {
                in.nextToken();
                project[j] = (int) in.nval;
            }
        }
        int[] days = new int[2 * n];
        for (int i = 0; i < n; i++) {
            days[2 * i] = projects[i][0];
            days[2 * i + 1] = projects[i][1];
        }
        Arrays.sort(days);
        int m = 0;                                       // days[0..m-1] = the different days, sorted
        for (int i = 0; i < 2 * n; i++) {
            if (m == 0 || days[i] != days[m - 1]) days[m++] = days[i];
        }
        int[] firstEnding = new int[m];                  // a linked list of projects per last day
        int[] nextEnding = new int[n];
        Arrays.fill(firstEnding, -1);
        for (int i = 0; i < n; i++) {
            int d = Arrays.binarySearch(days, 0, m, projects[i][1]);
            nextEnding[i] = firstEnding[d];
            firstEnding[d] = i;
        }
        long[] money = new long[m + 1];                  // money[d] = most money before days[d]
        for (int d = 0; d < m; d++) {
            long most = money[d];                        // nothing ends today
            for (int i = firstEnding[d]; i != -1; i = nextEnding[i]) {
                int s = Arrays.binarySearch(days, 0, m, projects[i][0]);
                most = Math.max(most, projects[i][2] + money[s]);
            }
            money[d + 1] = most;
        }
        System.out.println(money[m]);
    }
}
```

#### Time complexity

**O(n log n)**: sorting 2n days, and two binary searches per project. Each project is looked at once, on its last day.

`Arrays.sort` on an `int` array is a quicksort variant in current JDKs. Recent versions switch to heapsort when partitions go badly. That is how the JDK is built, not a promise of the API.

#### Space complexity

**O(n)**: at most 2n different days, plus the lists.

## 5. Comparison table

n is the number of projects.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Take or skip everything | O(n · 2^n) | O(n · 2^n) | O(n) |
| 2. Table with a scan | O(n log n + number of overlapping pairs) | O(n²) | O(n) |
| 3. Table with binary search | O(n log n) | O(n log n) | O(n) |
| Alternative: one value per day | O(n log n) | O(n log n), assuming the sort guarantees it | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Take or skip everything | No idea needed | Exponential | To test another solution on small inputs |
| 2. Table with a scan | Shows the recurrence without a search | Quadratic when many projects overlap | A few thousand projects |
| 3. Table with binary search | Short, fast on every input | The strict comparison is easy to get wrong | The answer to give |
| Alternative: one value per day | O(n + D) with no sort when D days fit in an array | More code when days must be compressed | Small range of days, such as one year |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The recurrence has two cases, the search is standard, and the whole program is short.

**Is it optimal?** The program must read all projects, so it needs at least linear time in the worst case. After sorting, the searches cost O(n log n) as well. You could replace them with a second sorted list by first day and one moving pointer, but the sort would still cost O(n log n). For general days I would not look for anything faster.

**When another is better in practice:** with days from a small range, such as a calendar year, the table over days needs no sorting.

**Where to stop:** at Approach 3. I would say the recurrence with the scan first, and then replace the scan. I would not code both.

## 7. Interview script: code it and test it

### What I say while coding

> "Each project is an array of three numbers, and I sort by index 1, the last day."

> "`best` has n + 1 entries. `best[i]` is about the first i projects, so `best[0]` is 0, and I never need a special case for 'nothing before'."

> "In the search the comparison is `<` and not `<=`: a project that ends on my first day is a conflict."

> "`take` is a `long`. The reward is an `int`, but it is added to a `long`, so the sum is computed in 64 bits."

### Testing out loud

**Example 2 (normal case):** traced in section 4. It prints `16`.

**Example 1:**

| Project | before | Take | Skip | best |
|---|---|---|---|---|
| 2–4, 4 | 0 | 4 | 0 | 4 |
| 3–6, 6 | 0 | 6 | 4 | 6 |
| 5–7, 3 | 1 | 3 + 4 = 7 | 6 | 7 |
| 6–8, 2 | 1 | 2 + 4 = 6 | 7 | 7 |

It prints `7`. In the last row skipping wins.

**One project:** `7 7 3`. The range is empty, before = 0, take 3. It prints `3`.

**Sharing one day:** `1 5 4`, `5 9 6`. For the second project: 5 < 5 is false, before = 0, take 6, skip 4. It prints `6`.

**Neighbouring days:** `1 4 4`, `5 9 6`. Now 4 < 5 is true, before = 1, take 6 + 4. It prints `10`.

**Same days:** `3 3 5`, `3 3 8`, `4 4 1`. The second one: 3 < 3 is false, take 8, skip 5, so 8. The third one fits after both: before = 2, take 1 + 8. It prints `9`.

**Nested:** `1 9 3`, `2 8 7`, `4 5 6`. Sorted: 4–5 (6), 2–8 (7), 1–9 (3). The values are 6, then 7, then max(7, 3) = 7. It prints `7`.

**Large total:** `1 1 1000000000`, `2 2 1000000000`, `3 1000000000 1000000000`. The values are 10^9, 2 · 10^9, 3 · 10^9. It prints `3000000000`.

**Official tests:** the site stores the 7 smallest of the 14 official tests, with at most 10 projects each. All programs on this page pass them. I checked the largest sizes with my own inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Inclusive days, all or nothing, size of the total |
| First ideas | 6 min | Subsets; greedy rules and why they fail |
| The recurrence | 9 min | Sort by last day, skip or take, why the rest is a prefix |
| From scan to search | 4 min | Sorted ends, strict comparison |
| Code | 8 min | Sort, loop, search |
| Test | 5 min | Both examples, one shared day, a large total |
| Follow-ups | 7 min | Listing the projects, projects sorted by start |
| Reserve | 2 min | |

Most of the time belongs to the recurrence. Once "the first i projects" is on the board, the code follows from it.

**When stuck after the greedy rules fail:** keep the sorted order and ask about the last project only. "Do I take it or not, and what is left?"

**When stuck on the search:** write the scan first. A correct O(n²) program is a good base, and the search replaces a single function.

**When unsure about `<` or `<=`:** use two one-day projects on the same day. They must not both be taken.

## 9. Interviewer challenges

### About the idea

#### Why do you sort by last day and not by first day?

**What they are testing:** whether you know what the order is good for.

**How to reason:** look at what is left after taking a project, and ask if it is a stored question.

**What I say:** "When I take a project, the others have to end before it starts. In the order of the last days, those are the first j projects without a gap, and I have the answer for the first j. If I sort by first day, the projects that end before mine are scattered, and no table entry matches them."

**Nuance:** sorting by first day also works if the table runs from the back: the best from project i on, and the next project is the first one that starts after my last day. What does not work is mixing the two. If I change only the sort in my program to the first day, then 1–3 (2), 2–2 (1), 3–4 (3) prints `5` (checked). The right answer is `4`: the table entry it uses contains 1–3, which shares day 3 with 3–4.

#### In the unweighted version the greedy rule was enough. What exactly breaks?

**What they are testing:** whether you know the proof and not only the rule.

**How to reason:** walk through the exchange argument and find the step that fails.

**What I say:** "The proof swaps the first project of a best plan for the one that ends first. The rest still fits, and the number of projects stays the same. With rewards the number may stay the same, but the money can go down. In my example, swapping 2–5 for 1–3 loses 5 and gains nothing. So I have to compare both cases, and the table does that."

**Nuance:** if all rewards are equal, the table and the greedy rule give the same result. The greedy rule is a special case, not a competitor.

### About the code

#### How do you know that the first j projects are the right set, when several end on the same day?

**What they are testing:** ties in the sort order.

**How to reason:** check whether the border can fall inside a group of equal last days.

**What I say:** "The condition is 'last day < my first day'. Projects with the same last day all pass or all fail, so the border never splits the group. The order inside the group doesn't matter. The second one of the group sees the first one through `best[i]`, as the skip case."

**Nuance:** the search range ends at i. Searching the whole array gives the same result here: a project that ends before my first day also ends before my last day, so it stands before me in the list.

#### What is the largest answer, and what happens with an `int`?

**What they are testing:** whether you check the ranges.

**How to reason:** multiply the largest reward by the largest number of projects that fit.

**What I say:** "200,000 one-day projects with reward 10^9 give 2 · 10^14. With an `int` table, three rewards of 10^9 already go wrong: the third sum overflows to a negative number, the maximum ignores it, and the program prints `2000000000`."

**Nuance:** this wrong output looks plausible. A negative number would be noticed at once, but the `max` hides it.

## 10. Follow-up questions the interviewer might ask

**"Also print which projects you take."**
Store `before` for each project. Then walk back from i = n: if `best[i]` equals `best[i − 1]`, project i − 1 was not needed, so go to i − 1. Otherwise print it and go to its `before`. O(n) more time and space.

**"Every project has the same reward."**
Then the number of projects is all that counts. Sort by last day and take what fits: O(n log n) time and O(1) extra space after the sort. This is [[cses-movie-festival|Movie Festival]], with a strict comparison because of the inclusive days.

**"Projects arrive in the order of their first day, and you want the answer so far."**
Keep the best total among finished projects, and a min-heap with (last day, best total of a plan that ends with this project). When a project arrives, move everything from the heap that ended before its first day into the running maximum. Its own value is reward + that maximum. O(log n) per project, and the heap holds only projects that are still running.

**"You need a rest of r days after each project."**
Search for projects with last day + r < first day. Nothing else changes: O(n log n) time. Use a `long` or compare with `day − r`, so that the sum cannot overflow.

**"You may take at most k projects."**
Add a second index: best[i][j] with at most j projects. O(n log n + n · k) time and O(n · k) space, or O(n) if you keep two layers. This is fine for small k and too slow when k is near n.

**"Two people work at the same time, and each project is done by one of them."**
The table over one sorted list is no longer enough, because the state needs the free day of both people. For large n this is usually modelled as a minimum-cost flow. I would name that and not code it. If all rewards are equal, a greedy rule works again: [[cses-movie-festival-ii|Movie Festival II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the project that ends first.** Example 1 still gives the right `7`, but Example 2 gives 13 and not 16 (verified).
- **Taking the highest reward first.** Example 1 gives 6 and not 7 (verified). Example 2 gives the right 16 by luck.
- **Treating days as moments.** In many interval problems the end is not included. Here it is.
- **Looking only at the project directly before.** The last compatible project can be far back in the list, and the best plan may not contain it.

### Implementation mistakes

> [!MISTAKE] `<=` in the binary search
> With `projects[mid][1] <= day`, two projects may share a day. Example 1 then prints `8`, and Example 2 prints `18` (verified).

- **Adding the wrong table entry.** With `best[i]` and not `best[before]`, every project is taken, and the program prints the sum of all rewards: `15` and `27` (verified).
- **Forgetting the skip case.** With `best[i + 1] = take`, Example 1 prints `6` (verified). Example 2 still prints `16`, since taking wins there every time.
- **An `int` table.** Three rewards of 10^9 print `2000000000` (verified).
- **Forgetting the sort.** Example 2 prints `21` (verified), more than any valid plan can earn.
- **Mixing up count and index.** `before` is a number of projects. If you use `best[before − 1]`, Example 1 prints `6` and Example 2 prints `11` (verified).

## 12. Pattern recognition

**The pattern:** weighted interval scheduling. Sort by end, decide "take or skip" for the last interval, and find the last compatible one with a binary search. The [[a10-interval-scheduling|interval scheduling lesson]] places it next to the greedy version.

**Signals in the problem statement:**

- Intervals that must not overlap, each with a value, and you want the largest total.
- A greedy rule works when all values are equal and fails with a small example otherwise.
- After a decision, what remains is a beginning of a sorted list.

**Related problems in this list:**

- [[cses-movie-festival|Movie Festival]]: all rewards equal, so the greedy rule is enough.
- [[nc-house-robber|House Robber]]: the same take-or-skip choice, where the last compatible item is always two places back.
- [[cses-increasing-subsequence|Increasing Subsequence]]: a table over a sequence, made fast by a binary search.
- [[nc-non-overlapping-intervals|Non-overlapping Intervals]]: keep as many intervals as possible, without values.

**Takeaway:** choose the order in which "everything compatible" becomes a prefix. Then one table over prefixes and one binary search solve the problem.

## 13. 60-second revision card

**Key insight:** sorted by last day, the projects compatible with project i (and before it in the order) are the first j projects. So the answers for prefixes are all you need.

**Invariant:** `best[i]` is the largest reward from the first i projects.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Projects, table and binary search"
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
        int[][] projects = new int[n][3];
        for (int[] project : projects) {
            for (int j = 0; j < 3; j++) {
                in.nextToken();
                project[j] = (int) in.nval;
            }
        }
        Arrays.sort(projects, (x, y) -> Integer.compare(x[1], y[1]));
        long[] best = new long[n + 1];
        for (int i = 0; i < n; i++) {
            int lo = 0, hi = i;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (projects[mid][1] < projects[i][0]) lo = mid + 1;
                else hi = mid;
            }
            best[i + 1] = Math.max(best[i], projects[i][2] + best[lo]);
        }
        System.out.println(best[n]);
    }
}
```

**Main traps:**

- Days are inclusive: last day < first day, strictly.
- The total needs `long`.
- Keep the skip case, `best[i]`.
- Greedy rules fail as soon as rewards differ.

**What to say in one breath:** "I sort by last day. For each project, the best up to it is the larger of skipping it, which is the previous best, and taking it, which is its reward plus the best of all projects that end strictly before it starts. A binary search finds how many those are. O(n log n) time, O(n) space, with the total in a `long`."
