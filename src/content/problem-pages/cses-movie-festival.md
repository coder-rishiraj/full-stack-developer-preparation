---
problemId: cses-movie-festival
title: Movie Festival
source: cses
sourceUrl: https://cses.fi/problemset/task/1629
difficulty: easy
patterns: [sorting-searching, intervals, greedy, sorting]
relatedLessons: [a10-interval-scheduling, a2-intervals, a10-sorting-greedy, a10-local-vs-global, a3-comparator-sorting]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A festival shows n movies. For each one you know when it starts and when it ends. You are one person, you can watch one movie at a time, and a movie counts only if you see all of it. Find the largest number of movies you can watch.

**Example 1** (the CSES example)

- Input: `3` / `3 5` / `4 9` / `5 8`
- Output: `2`
- Why: watch 3–5 and then 5–8. The movie 4–9 overlaps both of them, so all three together are impossible.

**Example 2** (an extra example)

- Input: `5` / `1 9` / `8 10` / `4 7` / `2 4` / `6 8`
- Output: `3`
- Why: 2–4, then 4–7, then 8–10. The movies 4–7 and 6–8 overlap, and 1–9 overlaps all the others, so four are impossible.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a < b ≤ 10^9 for every movie: it starts at a and ends at b.
- Input: n, then one line with a and b per movie. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The program is very short. What makes it a good interview question is that several short programs look right and only one of them is. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw Example 2 on a time line and find the three movies yourself.
3. Write down two or three rules for "which movie should I watch first?".
4. For each rule, try for two minutes to draw three or four movies on which it fails.
5. Only then write code. Test it with one movie, with equal movies, and with movies that touch.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you have decided on your first movie. Which single number about that movie decides what you can still watch afterwards?

> [!HINT] Hint 2: the kind of tool you need
> The earlier you are free again, the more movies are still open to you. So there is one best first movie, and you do not have to try the others. This is a greedy choice. Think about an order in which you would like to look at the movies.

> [!HINT] Hint 3: almost the whole plan
> Sort the movies by their end time. Go through them once and remember when the last movie you took ends. Take a movie if it starts at that time or later, and skip it otherwise. Count the ones you take.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2` for Example 1 and `3` for Example 2
- [ ] I know what happens when one movie ends exactly when the next one starts
- [ ] I have a small input on which "watch whatever starts first" fails
- [ ] I can explain why my rule never loses a movie, not only that it passes the examples

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose movies that do not overlap, and I want as many as possible. It is the number that counts, not the total time in the cinema?

**Interviewer:** Right, only the number.

**Me:** So a short movie and a long one are worth the same. If one movie ends at 5 and another starts at 5, can I watch both?

**Interviewer:** Look at the example.

**Me:** There we have 3–5, 4–9 and 5–8. 4–9 overlaps the other two. The answer is 2, so 3–5 and 5–8 must fit together. Touching is allowed.

**Interviewer:** Yes.

**Me:** Are the movies sorted in any way?

**Interviewer:** No, any order.

**Me:** And I print only the number, not which movies. n goes up to 200,000 with one second. Comparing all pairs would be 4 · 10^10 steps, so I'm looking for sorting plus one pass.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is about 4 · 10^6 steps and fits. O(n²) is 4 · 10^10 and does not. |
| 1 ≤ a < b ≤ 10^9 | Times fit in an `int`. No movie has length 0, which removes a special case with equal ends. An array with one entry per time would be too large. |
| Every movie is watched entirely | A movie is taken or not taken. There is no partial credit. |
| Time limit 1 s | 4 · 10^5 numbers have to be read quickly, so no `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A movie may start at the moment the previous one ends | The test is `start >= free`, with the equals sign. |
| The movies come in any order | I have to sort them myself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Changing from one movie to the next takes no time | The example shows it for one pair. With a walking time I would add it to every end. |
| Two movies with the same times are different movies | They count separately in n, but I can watch only one of them because they overlap. |

### Edge cases I will keep in mind

- One movie: the answer is 1.
- All movies equal: the answer is 1.
- Movies nested inside each other: only one of them can be watched.
- Movies that touch, one after the other: all of them can be watched.
- Several movies with the same end.
- Times at the limits, 1 and 10^9.

## 4. Think out loud: from first idea to best solution

> "Trying every plan works and is exponential. But look at what a plan needs: after a movie, only the time when I'm free again matters. So of all possible first movies, the one that ends earliest leaves me the most options, and I don't have to try the others. Finding it by scanning again and again costs O(n) per movie. If I sort by end time once, one pass is enough."

### Approach 1: Try every possible next movie (too slow)

#### What I say out loud

> "Let me start with something that is correct by its structure. I'm free from some time on. Any movie that starts at that time or later could be my next one. I try each of them, solve the rest in the same way, and keep the best count. That's exponential, but it gives me a program to check other ideas with."

#### Intuition

A plan is a chain of movies, each starting when the previous one has ended or later. To count the best chain we never need its full history. One number is enough: the time from which we are free.

#### Algorithm

1. `mostFrom(free)` returns the most movies that can still be watched from time `free` on.
2. It tries every movie i with `start[i] >= free` as the next one. That gives 1 + `mostFrom(end[i])`.
3. It returns the largest of these values, or 0 if no movie fits.
4. The answer is `mostFrom(0)`, because no movie starts before time 1.

These are all the calls for Example 2. An edge is a movie, a node is the time at which we are free again:

```mermaid title="Every plan for Example 2, one call per node"
flowchart TD
  R["free 0"] -->|"1-9"| A["free 9"]
  R -->|"8-10"| B["free 10"]
  R -->|"4-7"| C["free 7"]
  R -->|"2-4"| D["free 4"]
  R -->|"6-8"| E["free 8"]
  C -->|"8-10"| C1["free 10"]
  D -->|"8-10"| D1["free 10"]
  D -->|"4-7"| D2["free 7"]
  D -->|"6-8"| D3["free 8"]
  D2 -->|"8-10"| D4["free 10"]
  D3 -->|"8-10"| D5["free 10"]
  E -->|"8-10"| E1["free 10"]
```

Notice two things. The subtree below "free 7" appears twice, so work is repeated. And the deepest path starts with the movie that ends first, 2–4.

#### Why it is correct

- **Only valid answers:** a movie is added only if it starts after everything chosen before it has ended.
- **Cannot miss one:** take any valid plan and list its movies by time. The first one is among the candidates of the first call, the second one among the candidates of the next call, and so on.
- **It ends:** every movie ends after it starts, so `free` grows with every call.

#### Dry run

Example 2. The calls below the root, in the order of the input:

| First movie | Free again at | Best result from there | Total |
|---|---|---|---|
| 1–9 | 9 | 0, nothing starts at 9 or later | 1 |
| 8–10 | 10 | 0 | 1 |
| 4–7 | 7 | 1, with 8–10 | 2 |
| 2–4 | 4 | 2, with 4–7 and 8–10 (6–8 and 8–10 also gives 2) | 3 |
| 6–8 | 8 | 1, with 8–10 | 2 |

It prints `3` after 13 calls.

#### Java code

```java title="Approach 1: try every next movie, O(n · 2^n) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] start;
    static int[] end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        start = new int[n];
        end = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            start[i] = (int) in.nval;
            in.nextToken();
            end[i] = (int) in.nval;
        }
        System.out.println(mostFrom(0));
    }

    /** The most movies I can still watch if I am free from this time on. */
    static int mostFrom(int free) {
        int most = 0;
        for (int i = 0; i < start.length; i++) {
            if (start[i] >= free) {                      // movie i could be the next one
                most = Math.max(most, 1 + mostFrom(end[i]));
            }
        }
        return most;
    }
}
```

`StreamTokenizer` reads numbers without creating a string for each one. `Scanner` would be too slow for the largest input.

#### Time complexity

**O(n · 2^n)** in the worst case. There is one call for every chain of compatible movies, and each call looks at all n movies. If the movies follow each other without overlap, every subset is a chain: a counter in the program shows 65,536 = 2^16 calls for 16 such movies. With n = 2 · 10^5 this will never finish.

#### Space complexity

**O(n)**: the input arrays, and a recursion that is at most n + 1 calls deep.

#### The bridge to the next approach

> "Where is the waste? At each node I try every possible next movie. Do I need to? Compare two candidates for the first place: 2–4 makes me free at 4, and 4–7 makes me free at 7. Whatever starts at 7 or later also starts at 4 or later. So every plan that continues after 4–7 also works after 2–4. The movie that ends first can never be worse. If that's true, each node needs only one branch."

### Approach 2: Take the movie that ends first, scan again each time (too slow)

#### What I say out loud

> "One rule: of all movies I can still catch, take the one that ends first. Then I'm free again as early as possible. I find it with a scan over all movies, take it, and repeat until nothing fits. The scan costs O(n), and I may need up to n + 1 scans, so this is quadratic."

#### Intuition

Think of your free time as a rope. Each movie cuts off everything up to its end. You want as many cuts as possible, so each cut should take away as little as possible. How long the movie is does not matter, and neither does its start. Only the point where it ends counts.

Choosing the best-looking next step and never going back is called a **greedy algorithm**. Greedy rules are fast, but they need a proof, because many of them are wrong. Here are two tempting ones that fail:

| Rule | Movies | The rule takes | Best |
|---|---|---|---|
| Earliest start first | 1–100, 2–3, 4–5 | 1–100: 1 movie | 2–3, 4–5: 2 movies |
| Shortest movie first | 1–5, 4–7, 6–10 | 4–7: 1 movie | 1–5, 6–10: 2 movies |

Starting early says nothing about when you are free again. A short movie can still sit across the gap between two others.

#### Algorithm

1. Set `free` = 0.
2. Scan all movies. Among those with `start >= free`, find the one with the smallest end.
3. If there is none, stop. Otherwise count it, set `free` to its end, and go back to step 2.

#### Why it is correct

**The result is a valid plan**, because each movie taken starts at `free` or later, and `free` is the end of the movie before it.

**It is the largest possible.** Let g be the movie that ends first of all movies. Take any best plan P, and let f be its first movie. Since g ends first, end(g) ≤ end(f). Now replace f by g. Every other movie of P starts at end(f) or later, so at end(g) or later, and still fits. The plan has the same size and now begins with g.

So some best plan begins with our choice. What is left is the same problem with the movies that start at end(g) or later, and the same argument holds there. Step by step, a best plan turns into ours without losing a movie. This is called an **exchange argument**; [[a10-interval-scheduling|the interval scheduling lesson]] shows it together with a second proof.

#### Dry run

Example 2:

| Scan | free | Movies that still fit | Ends first | count |
|---|---|---|---|---|
| 1 | 0 | all five | 2–4 | 1 |
| 2 | 4 | 8–10, 4–7, 6–8 | 4–7 | 2 |
| 3 | 7 | 8–10 | 8–10 | 3 |
| 4 | 10 | none | stop | 3 |

It prints `3`. Four scans over five movies are 20 looks at a movie.

#### Java code

```java title="Approach 2: earliest end by repeated scanning, O(n²) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] start = new int[n];
        int[] end = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            start[i] = (int) in.nval;
            in.nextToken();
            end[i] = (int) in.nval;
        }
        int count = 0;
        int next = earliestEnd(start, end, 0);
        while (next != -1) {
            count++;
            next = earliestEnd(start, end, end[next]);   // I am free again when this movie ends
        }
        System.out.println(count);
    }

    /** Of the movies that start at `free` or later, the one that ends first; -1 if there is none. */
    static int earliestEnd(int[] start, int[] end, int free) {
        int pick = -1;
        for (int i = 0; i < start.length; i++) {
            if (start[i] >= free && (pick == -1 || end[i] < end[pick])) pick = i;
        }
        return pick;
    }
}
```

#### Time complexity

**O(n · (r + 1))**, where r is the answer: one scan of n movies for each movie taken, and one last scan that finds nothing. That is **O(n²)** when most movies can be watched. For 2 · 10^5 movies in a row it is about 4 · 10^10 looks, far more than the rough 10^8 simple steps per second.

#### Space complexity

**O(1)** besides the input arrays.

#### The bridge to the next approach

> "The rule is right, and the repeated scan is the cost. What does a scan look for? The smallest end that is still possible. The next scan looks for the next smallest one. I'm asking for the ends in increasing order, a piece at a time. So I sort by end once. A movie that I skip because it starts too early will never fit later, since `free` only grows. That means one pass is enough and I never go back."

### Approach 3: Sort by end time, one pass (recommended)

#### What I say out loud

> "I sort the movies by end time. Then I go through them once and keep `free`, the end of the last movie I took. If a movie starts at `free` or later, I take it: count goes up, `free` becomes its end. If not, I skip it for good. Sorting is O(n log n), the pass is O(n)."

#### Intuition

After sorting, the first movie that fits is automatically the one that ends first among all that fit, because everything behind it ends later or at the same time.

Example 2, sorted by end:

```text
time    1  2  3  4  5  6  7  8  9  10
2-4        |-----|                       take, free at 4
4-7              |--------|              take, starts at 4: free at 7
6-8                    |-----|           skip, starts before 7
1-9     |-----------------------|        skip, starts before 7
8-10                         |-----|     take, free at 10
```

Read the right ends from top to bottom: they only move to the right. That is what sorting by end gives us.

#### Algorithm

1. Read the movies and [[a3-comparator-sorting|sort them with a comparator]] on the end time.
2. Set `count` = 0 and `free` = 0.
3. For each movie: if `start >= free`, add 1 to `count` and set `free` to its end.
4. Print `count`.

#### Why it is correct

It makes the same choices as Approach 2, so the exchange argument carries over. Two points remain.

- **The first fitting movie is the right one.** The list is sorted by end, so no later movie ends earlier. If several have the same end, only one of them can be taken anyway: each of them starts before that common end.
- **Skipped movies never come back.** A movie is skipped because `start < free`. From then on `free` only grows, so the movie stays impossible.

**Invariant:** after each movie in the sorted list, `count` is the best result for the movies seen so far, and `free` is the earliest time at which a plan of that size can end.

**The 25-second version:** "Take any best plan and replace its first movie by the one that ends first overall. That one ends no later, so the rest of the plan still fits, and the size is the same. So some best plan starts with my choice. After it, I have the same problem again with the movies that are left."

#### Dry run

Example 2, sorted by end: 2–4, 4–7, 6–8, 1–9, 8–10.

| Movie | free before | start >= free? | Decision | count | free after |
|---|---|---|---|---|---|
| 2–4 | 0 | 2 >= 0, yes | take | 1 | 4 |
| 4–7 | 4 | 4 >= 4, yes | take, touching is allowed | 2 | 7 |
| 6–8 | 7 | 6 >= 7, no | skip | 2 | 7 |
| 1–9 | 7 | 1 >= 7, no | skip | 2 | 7 |
| 8–10 | 7 | 8 >= 7, yes | take | 3 | 10 |

It prints `3`.

#### Java code

```java title="Approach 3: sort by end, one pass (O(n log n))"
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
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));   // earliest end first
        int count = 0;
        int free = 0;                                    // when the last chosen movie ends
        for (int[] movie : movies) {
            if (movie[0] >= free) {                      // touching is allowed
                count++;
                free = movie[1];
            }
        }
        System.out.println(count);
    }
}
```

#### Time complexity

**O(n log n)**: the sort needs O(n log n) comparisons, and the pass does constant work for each of the n movies. `Arrays.sort` on objects is a merge sort variant in current JDKs, so this holds in the worst case as well. For n = 2 · 10^5 it is about 4 · 10^6 steps, a small part of a second by the rough guide of 10^8 per second.

#### Space complexity

**O(n)**: n small arrays for the movies, and temporary memory for the sort. The pass itself needs two variables.

#### The bridge to the next approach

> "This is the answer I'd give. One question remains: what does it depend on? The exchange works because every movie counts as 1. If one movie were worth more than another, replacing the first movie by the one that ends first could lose value. There is a version that doesn't need this. For each movie it compares taking it with skipping it."

### Alternative: Take or skip with a table (for movies of different value)

#### What I say out loud

> "Same sorted order. For each movie I ask: what is the best without it, and what is the best with it? With it, I need the best result among the movies that end before it starts. They form the beginning of the sorted list, so a binary search finds how many there are. For this problem that is more work than needed, but it survives when movies get ratings."

#### Intuition

Let `best[i]` be the answer if only the first i movies in the sorted order exist. The last of them is either not watched, or it is the last movie of the plan. Storing answers of smaller problems and building larger ones from them is called [[a11-1d-dp|dynamic programming]].

#### Algorithm

1. Sort by end. Set `best[0]` = 0.
2. For movie i (counted from 0): find `before`, the number of movies that end at its start or earlier, with a [[a3-lower-upper-bounds|binary search for a boundary]].
3. `best[i + 1]` = the larger of `best[i]` (skip) and 1 + `best[before]` (take).
4. Print `best[n]`.

#### Why it is correct

If movie i is skipped, the best result is `best[i]` by definition. If it is taken, it has the latest end of the first i + 1 movies, so it is watched last, and everything else must end at its start or earlier. Those are exactly the first `before` movies. No other case exists, so the larger value is right.

#### Dry run

Example 2:

| Movie | before | Take: 1 + best[before] | Skip: best[i] | best[i + 1] |
|---|---|---|---|---|
| 2–4 | 0 | 1 | 0 | 1 |
| 4–7 | 1 (2–4) | 2 | 1 | 2 |
| 6–8 | 1 (2–4) | 2 | 2 | 2 |
| 1–9 | 0 | 1 | 2 | 2 |
| 8–10 | 3 (2–4, 4–7, 6–8) | 3 | 2 | 3 |

It prints `3`. In the row 6–8, taking and skipping are equally good: the greedy version keeps 4–7 there.

#### Java code

```java title="Alternative: take or skip, table and binary search (O(n log n))"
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
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));
        int[] best = new int[n + 1];                     // best[i] = answer for the first i movies
        for (int i = 0; i < n; i++) {
            int before = endedBy(movies, i, movies[i][0]);
            int take = 1 + best[before];
            best[i + 1] = Math.max(best[i], take);       // skip movie i, or take it
        }
        System.out.println(best[n]);
    }

    /** How many of the first `count` movies end at `time` or earlier (they are sorted by end). */
    static int endedBy(int[][] movies, int count, int time) {
        int lo = 0;
        int hi = count;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (movies[mid][1] <= time) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

#### Time complexity

**O(n log n)**: the sort, then n binary searches of O(log n) each.

#### Space complexity

**O(n)** for the movies and the table.

## 5. Comparison table

n is the number of movies, r is the answer.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every next movie | O(n · number of plans) | O(n · 2^n) | O(n) for the recursion |
| 2. Repeated scan | O(n · (r + 1)) | O(n²) | O(1) |
| 3. Sort by end, one pass | O(n log n) | O(n log n) | O(n) for the sort |
| Alternative: take or skip | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every next movie | Correct by its structure, no rule to prove | Useless beyond about 20 movies | To test a greedy rule on small inputs |
| 2. Repeated scan | Shows the rule without sorting | Quadratic when many movies fit | When you know that only a few movies fit |
| 3. Sort by end | A few lines, two variables | Needs the exchange argument | The answer to give |
| Alternative: take or skip | Works with ratings or prices | Table and binary search for nothing here | When movies have different values |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It is short, fast, and the proof takes half a minute.

**Is it optimal?** In the worst case an algorithm must look at essentially every movie, so Ω(n) time is needed. In the comparison model O(n log n) is also the best possible for this kind of problem. With whole numbers up to 10^9 a radix sort would make it linear. For 2 · 10^5 movies that is not worth the extra code.

**When another is better in practice:** if the movies arrive sorted by end, skip the sort and get O(n) time and O(1) extra space. If movies have ratings, use the alternative.

**Where to stop:** at Approach 3. I would mention the table version in one sentence, as the way out if the interviewer adds values. That problem is [[cses-projects|Projects]].

## 7. Interview script: code it and test it

### What I say while coding

> "I store each movie as a pair, so the sort keeps start and end together."

> "The comparator looks at index 1, the end. I use `Integer.compare`, so I never have to think about overflow in a subtraction."

> "`free` starts at 0. All movies start at 1 or later, so the first one in the list always fits."

> "Greater or equal, because touching is allowed. And I change `free` only when I take a movie."

### Testing out loud

**Example 2 (normal case):** traced in section 4. It prints `3`.

**Example 1:** sorted 3–5, 5–8, 4–9. Take 3–5 (free 5), take 5–8 (free 8), skip 4–9. It prints `2`.

**One movie:** `7 9`. 7 >= 0, take. It prints `1`.

**All equal:** three times `1 1000`. The first is taken, free is 1000, and the others start at 1. It prints `1`.

**Nested:** `1 10`, `2 9`, `3 8`, `4 5`. Sorted by end, 4–5 comes first and is taken. The others start at 3, 2 and 1, all before 5. It prints `1`.

**Touching chain, unsorted:** `3 4`, `1 2`, `2 3`. Sorted 1–2, 2–3, 3–4. Each start equals `free`. It prints `3`.

**Same end several times:** `2 6`, `4 6`, `1 6`, `6 7`. One of the movies ending at 6 is taken, the other two start before 6, and 6–7 fits. It prints `2`, whichever of the three comes first.

**Times at the limits:** `1 1000000000`, `999999999 1000000000`, `1 2`. Take 1–2, skip the long one, take the last. It prints `2`.

**Official tests:** the site stores the 7 smallest of the 11 official tests. All programs on this page pass them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Count, not duration; touching is allowed |
| First ideas | 6 min | Try all plans; break "earliest start" and "shortest" |
| The rule and its proof | 7 min | Earliest end, exchange argument |
| Code | 5 min | Sort, one loop |
| Test | 4 min | Both examples, equal movies, touching movies |
| Follow-ups | 15 min | Values, several people, many queries |
| Reserve | 5 min | |

The code takes a few minutes, so the interviewer has time for follow-ups. Expect at least two.

**When stuck on the rule:** draw three movies and ask of each one, "if I start with this, what is lost?" The answer always contains the end time and nothing else.

**When unsure whether a rule is right:** try to break it with three intervals. One long movie over two short ones and one short movie across a gap break most wrong rules.

**When the proof does not come:** say the containment in words. "Everything I can watch after a later end, I can also watch after an earlier end."

## 9. Interviewer challenges

### About the rule

#### Why the end time and not the start or the length?

**What they are testing:** whether you derived the rule or remembered it.

**How to reason:** ask what a chosen movie takes away from the future.

**What I say:** "After a movie, all that matters is when I'm free again, and that's its end. The start only decides whether I can catch it. The length is a mix of both and can mislead: with 1–5, 4–7 and 6–10, the shortest movie 4–7 blocks both of the others."

**Nuance:** there is a mirrored rule that works too: go backwards in time and always take the movie with the latest start. It is the same algorithm with the time line turned around.

#### Prove that taking the earliest end cannot cost you a movie.

**What they are testing:** an exchange argument in your own words.

**How to reason:** start from a best plan that differs from yours and repair it.

**What I say:** "Let g be the movie that ends first, and take a best plan that starts with some other movie f. g ends no later than f. I swap f for g. The next movie of the plan starts after f ended, so also after g ended. Same number of movies, still valid. So a best plan with g exists, and I repeat the argument with what is left."

**Nuance:** the proof does not say that every best plan contains g. In Example 2 the plan 2–4, 6–8, 8–10 is as good as mine.

### About the code

#### Does the order matter when two movies end at the same time?

**What they are testing:** care with ties.

**How to reason:** see whether both could ever be taken.

**What I say:** "No. Every movie starts strictly before it ends. If I take one that ends at 6, the others that end at 6 start before 6 and don't fit. So I take at most one of them, and `free` is 6 either way."

**Nuance:** this depends on a < b. If a movie could start and end at 5, then 3–5 followed by 5–5 would be two movies, but with 5–5 first in the sorted list the program prints `1` (checked). Then I would sort ties by start.

#### Would `x[1] - y[1]` be fine as a comparator?

**What they are testing:** whether you know what overflow does to a sort.

**How to reason:** look at the largest possible difference.

**What I say:** "Here it would work, because the ends lie between 1 and 10^9 and the difference fits in an `int`. I still write `Integer.compare`. If someone reuses the code with negative times, a subtraction can overflow and the order becomes wrong without any error."

**Nuance:** this is a habit, not a bug fix. Saying so is better than claiming that the subtraction breaks on these limits.

## 10. Follow-up questions the interviewer might ask

**"Each movie has a rating and I want the largest total."**
The greedy rule fails, because a movie that ends late can be worth more than everything it blocks. Use the table from the alternative and add the rating where it adds 1: O(n log n) time, O(n) space. This is [[cses-projects|Projects]], with closed intervals.

**"k friends watch together and want the largest total number of movies."**
Still sort by end, but now it matters who takes a movie: the friend who became free latest among those who are free. A sorted multiset of end times gives O(n log n) time and O(n) space. This is [[cses-movie-festival-ii|Movie Festival II]].

**"Answer many questions: I arrive at a and leave at b."**
Running the pass for each question costs O(n) each. If you precompute where you are after 1, 2, 4, 8, … movies, one answer takes O(log n). This is [[cses-movie-festival-queries|Movie Festival Queries]].

**"How many movies must be cancelled so that the rest does not overlap?"**
n minus this answer: O(n log n) time. See [[nc-non-overlapping-intervals|Non-overlapping Intervals]].

**"Print the movies you watch."**
Store the original index with each movie and collect the indices when you take one. Still O(n log n) time, and O(r) more space for the output.

**"There are g minutes of walking between two movies."**
Take a movie if `start >= free + g`, for every movie after the first. The exchange argument does not change, because an earlier end is still never worse. Use a `long` if g can be large.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting by start.** On Example 2 the movie 1–9 is then taken first and the program prints `1` and not `3`. Example 1 still prints `2` (verified).
- **Taking the shortest movie first.** With 1–5, 4–7 and 6–10 it finds 1 movie where 2 are possible (verified). Example 2 gives the right `3` by luck.
- **Trusting a rule because the examples pass.** Both wrong rules above pass Example 1 or Example 2. Look for a counterexample first and a proof second.
- **Counting movies that overlap a common time.** That answers how many screens are needed, a different question.

### Implementation mistakes

> [!MISTAKE] A strict comparison
> With `movie[0] > free`, touching movies are refused. Example 1 then prints `1`, and Example 2 prints `2` (verified).

- **Forgetting to update `free`.** Every movie then fits, and the program prints n: `3` and `5` for the two examples (verified).
- **Updating `free` for skipped movies too.** If `free = movie[1]` stands outside the `if`, Example 2 prints `2` (verified), because the skipped 1–9 blocks 8–10.
- **Forgetting the sort.** Example 1 is given in an order that works, so it still prints `2`. Example 2 prints `1` (verified).
- **Sorting two separate arrays.** If starts and ends are sorted on their own, the pairs are lost.

## 12. Pattern recognition

**The pattern:** activity selection. Sort the intervals by end, and take each one that starts after the last one taken has ended.

**Signals in the problem statement:**

- A list of intervals and one resource that can serve one of them at a time.
- "The maximum number of" intervals that do not overlap. All intervals count the same.
- The same question in reverse: remove as few as possible, or hit all of them with as few points as possible.

**Related problems in this list:**

- [[nc-non-overlapping-intervals|Non-overlapping Intervals]]: the same pass, but it counts what is left out.
- [[cses-projects|Projects]]: intervals with rewards, where greedy fails.
- [[cses-movie-festival-ii|Movie Festival II]]: the same rule for several people.
- [[cses-tasks-and-deadlines|Tasks and Deadlines]]: another sort with a short exchange proof.
- [[cses-restaurant-customers|Restaurant Customers]]: intervals again, but the question is how many overlap at once.

**Takeaway:** ask what a choice costs the future. Here the cost is the end time alone, so sort by it.

## 13. 60-second revision card

**Key insight:** after a movie, only its end time matters. The movie that ends first leaves every option open that any other first movie would leave.

**Invariant:** `count` is the best result for the movies seen so far, and `free` is the earliest time at which a plan of that size can end.

**Complexity:** O(n log n) time for the sort, O(n) for the pass, O(n) space.

**Code skeleton:**

```java title="Movie Festival, sort by end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[][] movies = new int[(int) in.nval][2];
        for (int[] movie : movies) {
            for (int j = 0; j < 2; j++) {
                in.nextToken();
                movie[j] = (int) in.nval;
            }
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));
        int count = 0, free = 0;
        for (int[] movie : movies) {
            if (movie[0] >= free) {
                count++;
                free = movie[1];
            }
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- Sort by end, not by start and not by length.
- `>=`, because touching movies are allowed.
- Change `free` only when a movie is taken.
- Use fast input.

**What to say in one breath:** "I sort the movies by end time and take each one that starts when I'm free or later. The movie that ends first can always replace the first movie of a best plan without breaking the rest, so this greedy choice is safe. That's O(n log n) for the sort and one linear pass."
