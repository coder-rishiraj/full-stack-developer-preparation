---
problemId: cses-movie-festival-queries
title: Movie Festival Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1664
difficulty: hard
patterns: [range-queries, intervals, greedy, binary-lifting]
relatedLessons: [a10-interval-scheduling, a6-lca, a12-sparse-tables, a13-powers-of-two, a2-prefix-suffix, a8-union-find]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A festival shows n movies with known start and end times. Then q visitors ask the same question with different numbers: "I arrive at time a and leave at time b. How many movies can I watch from start to end?" A visitor watches one movie at a time. The next movie may start at the moment the previous one ends. The first movie may start exactly at a, and the last one may end exactly at b.

**Example 1** (the CSES example)

- Input: `4 3`, movies `2 5` / `6 10` / `4 7` / `9 10`, queries `5 9` / `2 10` / `7 10`
- Output: `0` / `2` / `1`
- Why: no movie lies completely between 5 and 9. Between 2 and 10 there are 2–5 and 6–10. Between 7 and 10 only 9–10 fits.

**Example 2** (an extra example)

- Input: `7 4`, movies `7 10` / `2 4` / `5 6` / `1 3` / `8 9` / `3 5` / `6 8`, queries `1 10` / `2 9` / `4 8` / `9 10`
- Output: `5` / `4` / `2` / `0`
- Why: from 1 to 10 the visitor watches 1–3, 3–5, 5–6, 6–8 and 8–9. A visitor who arrives at 2 misses 1–3 and watches 2–4, 5–6, 6–8 and 8–9.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ a < b ≤ 10^6, for the movies and for the queries.
- Input: n and q, then n lines with the movies, then q lines with the queries. Output: one number per query.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. You should know how to answer one single query first. The work is in answering 200,000 of them. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down how you would answer one query, and count the steps for 200,000 queries.
3. Answer the first two queries of Example 2 by hand. Write down the times at which each visitor is free again, and compare the two lists.
4. Look at the limits for the times. They are smaller than in many other problems of this kind.
5. Only then write code. Test it with a query in which nothing fits and with a movie that fills the visit exactly.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two visitors who are both free at time 6 do the same from then on, as long as they are at the festival. So what happens next depends only on the time, not on the visitor. What could you compute once for every time?

> [!HINT] Hint 2: the kind of tool you need
> For each time t, store the earliest time at which a movie that starts at t or later is over. A visit is then a chain of such steps. The chain can be long. You need a way to take many steps at once, for example 2, 4, 8 or 16 steps.

> [!HINT] Hint 3: almost the whole plan
> Let jump[0][t] be the end of the next movie for a visitor who is free at t. Two jumps of 2^(j − 1) movies make one jump of 2^j movies, so each level is computed from the one below. For a query, try the jumps from the largest to the smallest. Take a jump if it ends at b or earlier, and add its number of movies.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `0 2 1` for Example 1 and `5 4 2 0` for Example 2
- [ ] I can say why the movie that ends first is always the right next one
- [ ] I know how many levels I need for n = 200,000, and how much memory they take
- [ ] I can explain why the large jumps have to be tried first

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each query is its own visit. A movie can be watched in many different queries?

**Interviewer:** Yes. The queries don't influence each other.

**Me:** And a movie counts if it starts at a or later and ends at b or earlier. Both limits are included?

**Interviewer:** Yes, the statement says so.

**Me:** Let me do the example. Query 5–9: 6–10 ends too late, 9–10 as well, 2–5 and 4–7 start too early. So 0. Query 2–10: 2–5, then something from 5 on. Both 6–10 and 9–10 are possible, but they overlap, so one of them: 2. Query 7–10: 9–10, so 1.

**Interviewer:** Right. How would you answer a single query?

**Me:** That's the classic problem: always take the movie that ends first among those I can still catch. One pass over the movies sorted by end. For 200,000 queries that's up to 4 · 10^10 steps, so I need to prepare something.

**Interviewer:** Do you have to answer the queries in order?

**Me:** I have to print them in order. But I get all of them at once, so I could process them in another order if that helps. Good to know. And times only go up to 10^6. So I can afford an array with an entry for every time, even several of them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | One pass per query is up to 4 · 10^10 steps. I need about log n per query. |
| 1 ≤ a < b ≤ 10^6 | An `int` array over all times takes 4 MB. I can index by time directly, with no sorting. |
| Both limits of a visit are included | A movie fits if start `>=` a and end `<=` b. |
| A movie may start when another one ends | Being free at t includes movies that start at t. |
| Time limit 1 s, memory limit 512 MB | 8 · 10^5 numbers need fast input, and 2 · 10^5 answers need one buffered output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The queries are independent | The movies never change, so preparing once pays off for all queries. |
| All queries are known in advance | Answering them in another order is allowed. I need this only for the alternative. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Several movies can start at the same time | Then only the one that ends first matters. |
| A query can lie completely outside all movies | The answer is 0. |

### Edge cases I will keep in mind

- No movie fits into the visit: 0.
- One movie that fills the visit exactly, and visits that are one unit too short on either side.
- One movie from 1 to 10^6.
- Several movies with the same start.
- Movies that touch, one after the other.
- A number of movies in the answer that is a power of two.

## 4. Think out loud: from first idea to best solution

> "For one visit the greedy rule works: always the movie that ends first. Doing it from scratch for each query is too slow. But the next step depends only on the time when I'm free, so I can store it for each time. Then a query follows pointers. A chain can still have 200,000 steps, so I also store the result of 2, 4, 8 steps and so on. Then every query needs only about 18 looks."

### Approach 1: The one-visit greedy for each query (too slow)

#### What I say out loud

> "I sort the movies by end once. For each query I go through them: skip a movie that starts before I'm free, take it otherwise, and stop as soon as a movie ends after I have to leave. That's correct, and it costs O(n) per query."

#### Intuition

For one visit, only the time when we are free again matters. The movie that ends first leaves all options open that any other choice would leave. So we can always take it without losing anything. [[cses-movie-festival|Movie Festival]] derives this rule step by step.

A visit from a to b changes two things: at the beginning we are free at a and not at 0, and movies that end after b do not count.

#### Algorithm

1. Sort the movies by end.
2. For each query, set `free` = a and `count` = 0. Go through the sorted movies:
   - if the movie ends after b, stop, because all later ones end even later;
   - if it starts at `free` or later, count it and set `free` to its end.
3. Print `count`.

#### Why it is correct

- **Valid:** each counted movie starts at a or later, after the one before it has ended, and ends at b or earlier.
- **Largest:** take a best plan for the visit. Its first movie can be replaced by the one that ends first among all that start at a or later. That one ends no later, so it also ends by b, and the rest of the plan still fits. The number of movies stays the same. The same argument then holds for the rest of the visit.

#### Dry run

Example 2. The movies sorted by end: 1–3, 2–4, 3–5, 5–6, 6–8, 8–9, 7–10. The query 2–9:

| Movie | free | Decision | count |
|---|---|---|---|
| 1–3 | 2 | starts before 2: skip | 0 |
| 2–4 | 2 | take | 1 |
| 3–5 | 4 | starts before 4: skip | 1 |
| 5–6 | 4 | take | 2 |
| 6–8 | 6 | take | 3 |
| 8–9 | 8 | take, ends exactly at 9 | 4 |
| 7–10 | 9 | ends after 9: stop | 4 |

The answer is `4`. The other three queries start again at the first movie and give 5, 2 and 0.

#### Java code

```java title="Approach 1: greedy pass per query, O(n · q) (only for small n · q)"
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
        int q = (int) in.nval;
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));   // earliest end first
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            in.nextToken();
            int arrive = (int) in.nval;
            in.nextToken();
            int leave = (int) in.nval;
            out.append(walkAll(movies, arrive, leave)).append('\n');
        }
        System.out.print(out);
    }

    /** The one-visit greedy: take every movie that fits after the last one taken. */
    static int walkAll(int[][] movies, int arrive, int leave) {
        int count = 0;
        int free = arrive;
        for (int[] movie : movies) {
            if (movie[1] > leave) break;                 // all later ones end even later
            if (movie[0] >= free) {
                count++;
                free = movie[1];
            }
        }
        return count;
    }
}
```

#### Time complexity

**O(n log n + n · q)**: one sort, then up to n movies for each query. With both at 2 · 10^5 this is up to 4 · 10^10 steps. By the rough guide of 10^8 simple steps per second, it would take minutes.

#### Space complexity

**O(n)** for the movies and the sort. The output of q numbers is collected in a `StringBuilder` and does not count as working memory.

#### The bridge to the next approach

> "Most of the pass is wasted on movies that are skipped. For the query 9–10 I look at all seven movies and take none. What I need at each step is: I'm free at t, when does the next movie end? This doesn't depend on the query at all. Two visitors who are free at 6 both take 6–8 next. So I can compute it once for every t. There are only 10^6 times."

### Approach 2: Store the next step for every time (too slow)

#### What I say out loud

> "`next[t]` is the earliest end of any movie that starts at t or later. I fill it from the back in one pass. A query then starts at a and follows `next` as long as the value is not after b. The number of steps is the answer. That's fast for short answers. But an answer can be 200,000, and then it's as slow as before."

#### Intuition

A visitor who is free at time t has two possibilities: take a movie that starts at t, or wait until t + 1. So

`next[t]` = the smaller of (earliest end of a movie that starts exactly at t) and `next[t + 1]`.

This is a minimum over everything from t to the end, a [[a2-prefix-suffix|suffix minimum]]. If no movie starts at t or later, we store a time that lies after all visits. The code uses 1,000,001 and calls it `NONE`.

For Example 2:

| t | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Movie starting at t ends at | 3 | 4 | 5 | | 6 | 8 | 10 | 9 | | |
| next[t] | 3 | 4 | 5 | 6 | 6 | 8 | 9 | 9 | NONE | NONE |

Look at t = 7. The movie 7–10 starts there, but waiting for 8–9 is better, so `next[7]` = 9. The movie 7–10 is never used.

Every time has exactly one pointer, and it goes to a later time. So the pointers form a tree in which all paths lead to `NONE`:

```mermaid title="The next pointers for Example 2"
flowchart LR
  T1["1"] --> T3["3"]
  T3 --> T5["5"]
  T5 --> T6["6"]
  T2["2"] --> T4["4"]
  T4 --> T6
  T6 --> T8["8"]
  T7["7"] --> T9["9"]
  T8 --> T9
  T9 --> N["NONE"]
  T10["10"] --> N
```

A query walks from its arrival to the right and counts the steps until the next value would be after the leaving time. Notice that the visitors who start at 1 and at 2 meet at 6. From there on their paths are the same.

#### Algorithm

1. Fill `next` with `NONE`. For each movie, `next[start]` = the smaller of the old value and `end`.
2. For t from 10^6 down to 0: `next[t] = min(next[t], next[t + 1])`.
3. For each query: t = a. While `next[t] <= b`, count 1 and set t to `next[t]`.

#### Why it is correct

`next[t]` is the end of the movie that the greedy rule takes when the visitor is free at t. If this end is after b, no movie that starts at t or later fits into the visit, since all of them end at that time or later. So the walk makes the same steps as Approach 1 and stops at the same place.

#### Dry run

Example 2:

| Query | Walk | Stops because | Answer |
|---|---|---|---|
| 1–10 | 1 → 3 → 5 → 6 → 8 → 9 | next[9] = NONE | 5 |
| 2–9 | 2 → 4 → 6 → 8 → 9 | next[9] = NONE | 4 |
| 4–8 | 4 → 6 → 8 | next[8] = 9 is after 8 | 2 |
| 9–10 | 9 | next[9] = NONE | 0 |

#### Java code

```java title="Approach 2: one pointer per time, O(T + n + answers) (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int NONE = 1_000_001;                   // later than every time: no movie left

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int q = (int) in.nval;
        int[] next = new int[NONE + 1];                  // next[t] = earliest end when free at t
        Arrays.fill(next, NONE);
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int start = (int) in.nval;
            in.nextToken();
            next[start] = Math.min(next[start], (int) in.nval);
        }
        for (int t = NONE - 1; t >= 0; t--) {
            next[t] = Math.min(next[t], next[t + 1]);    // or wait, and start later
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            in.nextToken();
            int arrive = (int) in.nval;
            in.nextToken();
            int leave = (int) in.nval;
            out.append(countOneByOne(next, arrive, leave)).append('\n');
        }
        System.out.print(out);
    }

    static int countOneByOne(int[] next, int arrive, int leave) {
        int count = 0;
        for (int t = arrive; next[t] <= leave; t = next[t]) count++;
        return count;
    }
}
```

#### Time complexity

T is the largest time, 10^6. Preparing costs **O(T + n)**. A query costs one step per movie in its answer, so all queries together cost **O(q · n)** in the worst case. This case is real: 200,000 movies that touch each other fit below 10^6, and if every visitor stays the whole time, that is 4 · 10^10 steps.

#### Space complexity

**O(T)**: one `int` array with about 10^6 entries, 4 MB.

#### The bridge to the next approach

> "The walk is always the same path, one step at a time. I know where it goes. Can I store more than the next step? If I stored for each t where I am after 1000 movies, a long walk would get 1000 times shorter, but I'd need something for the rest. Then 100, then 10… With powers of two this becomes neat: two jumps of 4 give one jump of 8, so each table comes from the one before. And any number of movies is a sum of different powers of two."

### Approach 3: Jumps of 1, 2, 4, 8, … movies (recommended)

#### What I say out loud

> "`jump[j][t]` is the time at which I'm free after watching 2^j movies, starting at t. Level 0 is the `next` array. Level j is level j − 1 applied twice. For a query I go from the largest j down to 0. If the jump ends by b, I take it and add 2^j to the count. About 18 levels, so 18 checks per query."

#### Intuition

This technique is called **binary lifting**. You may know it from finding ancestors in a tree; [[a6-lca|the lesson on lowest common ancestors]] uses it. Here the tree is the picture of the `next` pointers, and "2^j steps up" means "watch 2^j movies".

The levels for Example 2, with a dash for `NONE`:

```text
t                 1   2   3   4   5   6   7   8   9   10
jump[0]  1 movie  3   4   5   6   6   8   9   9   -   -
jump[1]  2 movies 5   6   6   8   8   9   -   -   -   -
jump[2]  4 movies 8   9   9   -   -   -   -   -   -   -
```

To compute `jump[1][1]`: one movie from 1 leads to 3, and one movie from 3 leads to 5. To compute `jump[2][1]`: two movies from 1 lead to 5, and two movies from 5 lead to 8. Every entry is two lookups in the row above it.

The query 1–10 has the answer 5 = 4 + 1:

```text
free at 1   try 4 movies: free at 8   by 10, take it      count 4
free at 8   try 2 movies: NONE        too late, leave it  count 4
free at 8   try 1 movie:  free at 9   by 10, take it      count 5
```

Notice that the decisions 1, 0, 1 are the binary digits of 5. The [[a13-powers-of-two|powers of two]] build every number in exactly one way.

#### Algorithm

1. Choose the number of levels so that 2^levels > n. No answer is larger than n.
2. Compute `jump[0]` like `next` in Approach 2. `NONE` points to itself.
3. For j = 1, 2, …: `jump[j][t] = jump[j − 1][jump[j − 1][t]]` for all t.
4. For each query: t = a, `count` = 0. For j from levels − 1 down to 0: if `jump[j][t] <= b`, add 2^j to `count` and set t to `jump[j][t]`.
5. Print `count`.

#### Why it is correct

**The table:** level 0 is the greedy step. If level j − 1 is right, then 2^(j − 1) movies followed by 2^(j − 1) movies are 2^j movies, so level j is right too. `NONE` leads to `NONE`, so a chain that runs out of movies stays there.

**The query:** let r be the number of movies that still fit from the current t until b. The times along the chain only grow. Therefore a jump of m movies ends by b exactly when m ≤ r.

**Invariant:** before level j is tried, r < 2^(j + 1). At the start this holds, because r ≤ n < 2^levels. At level j there are two cases:

- r ≥ 2^j: the jump fits and is taken. What remains is r − 2^j, which is less than 2^j.
- r < 2^j: the jump does not fit and is not taken. r is unchanged and less than 2^j.

After level 0, r < 1. So r = 0, and nothing was left out.

**The 30-second version:** "The greedy step depends only on the time I'm free, so I store it for every time. Doubling gives me jumps of 2, 4, 8 movies. For a query I take the largest jump that still ends in time, then the next smaller one, and so on. That builds the answer in binary. Every level is needed at most once, because if I could use it twice, the level above would have fitted."

#### Dry run

Example 2 has n = 7, so there are 3 levels: 4, 2 and 1 movies.

| Query | Level (movies) | t | jump[j][t] | By b? | t after | count |
|---|---|---|---|---|---|---|
| 1–10 | 2 (4) | 1 | 8 | yes | 8 | 4 |
| 1–10 | 1 (2) | 8 | NONE | no | 8 | 4 |
| 1–10 | 0 (1) | 8 | 9 | yes | 9 | 5 |
| 2–9 | 2 (4) | 2 | 9 | yes, 9 <= 9 | 9 | 4 |
| 2–9 | 1 (2) | 9 | NONE | no | 9 | 4 |
| 2–9 | 0 (1) | 9 | NONE | no | 9 | 4 |
| 4–8 | 2 (4) | 4 | NONE | no | 4 | 0 |
| 4–8 | 1 (2) | 4 | 8 | yes, 8 <= 8 | 8 | 2 |
| 4–8 | 0 (1) | 8 | 9 | no | 8 | 2 |
| 9–10 | 2, 1, 0 | 9 | NONE | no, three times | 9 | 0 |

It prints `5`, `4`, `2`, `0`.

#### Java code

```java title="Approach 3: binary lifting over times (O((T + q) log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int NONE = 1_000_001;                   // later than every time: no movie left

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int q = (int) in.nval;
        int levels = 32 - Integer.numberOfLeadingZeros(n);   // smallest value with 2^levels > n
        int[][] jump = new int[levels][NONE + 1];        // jump[j][t] = free time after 2^j movies
        Arrays.fill(jump[0], NONE);
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int start = (int) in.nval;
            in.nextToken();
            jump[0][start] = Math.min(jump[0][start], (int) in.nval);
        }
        for (int t = NONE - 1; t >= 0; t--) {
            jump[0][t] = Math.min(jump[0][t], jump[0][t + 1]);
        }
        for (int j = 1; j < levels; j++) {
            for (int t = 0; t <= NONE; t++) {
                jump[j][t] = jump[j - 1][jump[j - 1][t]];   // half the movies, then the other half
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            in.nextToken();
            int t = (int) in.nval;                       // free from the arrival on
            in.nextToken();
            int leave = (int) in.nval;
            int count = 0;
            for (int j = levels - 1; j >= 0; j--) {      // big jumps first
                if (jump[j][t] <= leave) {
                    count += 1 << j;
                    t = jump[j][t];
                }
            }
            out.append(count).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n + (T + q) · log n)**. For n = 2 · 10^5 there are 18 levels, since 2^17 = 131,072 is not larger than n and 2^18 = 262,144 is. Building takes 17 passes over about 10^6 times, 1.7 · 10^7 steps. The queries take 18 checks each, 3.6 · 10^6 together. By the rough guide of 10^8 simple steps per second, this is around a quarter of a second. The lookups inside a level only move forward, which is friendly to the processor's cache.

#### Space complexity

**O(T log n)**: 18 arrays with about 10^6 numbers of 4 bytes, so 72 MB. The limit is 512 MB.

#### The bridge to the next approach

> "This is the answer I'd give. The table is the expensive part, 72 MB. Could I use less? The walk in Approach 2 is slow because every visitor walks the whole path again. If I could shorten a path after somebody has walked it, later visitors would profit. The problem is that each visitor has their own leaving time, and a shortcut must not lead past it. But I know all queries. If I answer them in the order of the leaving time, a shortcut that was allowed for one visitor is allowed for all later ones."

### Alternative: Answer in order of leaving time, with path compression (one pointer per time)

#### What I say out loud

> "I process the leaving times from early to late. A step from t to `next[t]` is opened when that movie ends in time, and it stays open from then on. For a query I follow the open steps from a to the end, and then I let every time on the way point directly to that end, together with the number of movies in between. That's the path compression of union-find. It needs a few arrays of size T and no levels."

#### Intuition

When the current leaving time is b, a step t → `next[t]` can be used if `next[t] <= b`. As b grows, more steps open and none closes. The visitor from a follows open steps until there is none. The place where this ends is the root of the group that contains a.

"Groups that only grow together, and the question which root I belong to" is the situation of [[a8-union-find|union-find]]. The addition here is a number at each pointer: how many movies it stands for.

Which steps open next? The values of `next` never get smaller as t grows, so the steps open in the order of t. One index `open` is enough.

#### Algorithm

1. Compute `next` as before. Group the queries by leaving time with linked lists in arrays.
2. At first `up[t]` = t for all t: no step is open.
3. For `leave` = 1, 2, …, 10^6:
   - while `next[open] <= leave`, set `up[open] = next[open]` with 1 movie, and move on to the next `open`;
   - for each query with this leaving time, call `compress(a)` and store `movies[a]` as its answer.
4. `compress(t)`: walk to the root and add up the movies. Walk a second time and let every time on the path point to the root, with its own number of movies up to there.
5. Print the answers in input order.

#### Why it is correct

When a query is answered, exactly the steps with `next[t] <= leave` are open, so its walk is the walk of Approach 2. Compressing does not change which root a time reaches or how many movies lie between them. It only stores both. A root can later get an open step of its own. Then the pointer of a compressed time leads to a place in the middle of the longer path, and the walk continues from there, with the counts still adding up.

If `open` reaches a time whose `next` is `NONE`, no step after it can ever open, and the loop stays there.

#### Dry run

Example 2. The queries by leaving time: 4–8, then 2–9, then 1–10 and 9–10.

| leave | Steps opened | Query | Path | Answer | Pointers after compressing |
|---|---|---|---|---|---|
| 1–2 | none | | | | |
| 3 | 0 → 3, 1 → 3 | | | | |
| 4 | 2 → 4 | | | | |
| 5 | 3 → 5 | | | | |
| 6 | 4 → 6, 5 → 6 | | | | |
| 7 | none | | | | |
| 8 | 6 → 8 | 4–8 | 4, 6, 8 | 2 | 4 → 8 (2) |
| 9 | 7 → 9, 8 → 9 | 2–9 | 2, 4, 8, 9 | 1 + 2 + 1 = 4 | 2 → 9 (4), 4 → 9 (3) |
| 10 | none | 9–10 | 9 | 0 | |
| 10 | none | 1–10 | 1, 3, 5, 6, 8, 9 | 5 | 1 → 9 (5), 3 → 9 (4), 5 → 9 (3), 6 → 9 (2) |

The numbers in brackets are the movies. The query 2–9 profits from the first one: from 4 it goes to 8 in one step. The answers are printed in input order: `5`, `4`, `2`, `0`. The two queries with the same leaving time are answered in reverse order, because each one is put at the front of its list. That does not matter.

#### Java code

```java title="Alternative: offline, path compression by leaving time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int NONE = 1_000_001;                   // later than every time: no movie left
    static int[] up;                                     // up[t] = a later time I can move to
    static int[] movies;                                 // movies[t] = movies watched on that way

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int q = (int) in.nval;
        int[] next = new int[NONE + 1];                  // next[t] = earliest end when free at t
        Arrays.fill(next, NONE);
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int start = (int) in.nval;
            in.nextToken();
            next[start] = Math.min(next[start], (int) in.nval);
        }
        for (int t = NONE - 1; t >= 0; t--) next[t] = Math.min(next[t], next[t + 1]);

        int[] arrive = new int[q];
        int[] firstLeaving = new int[NONE];              // a linked list of queries per leaving time
        int[] nextLeaving = new int[q];
        Arrays.fill(firstLeaving, -1);
        for (int i = 0; i < q; i++) {
            in.nextToken();
            arrive[i] = (int) in.nval;
            in.nextToken();
            int leave = (int) in.nval;
            nextLeaving[i] = firstLeaving[leave];
            firstLeaving[leave] = i;
        }

        up = new int[NONE];
        movies = new int[NONE];
        for (int t = 0; t < NONE; t++) up[t] = t;        // no link is open yet
        int[] answer = new int[q];
        int open = 0;                                    // the links of all times before `open` exist
        for (int leave = 1; leave < NONE; leave++) {
            while (next[open] <= leave) {                // this movie now ends in time
                up[open] = next[open];
                movies[open] = 1;
                open++;
            }
            for (int i = firstLeaving[leave]; i != -1; i = nextLeaving[i]) {
                compress(arrive[i]);
                answer[i] = movies[arrive[i]];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int a : answer) out.append(a).append('\n');
        System.out.print(out);
    }

    /** Lets every time on the way from t point directly to the last reachable time. */
    static void compress(int t) {
        int root = t;
        int total = 0;
        while (up[root] != root) {
            total += movies[root];
            root = up[root];
        }
        while (up[t] != t) {
            int following = up[t];
            int own = movies[t];
            up[t] = root;
            movies[t] = total;
            total -= own;
            t = following;
        }
    }
}
```

`compress` uses loops and not recursion. A path can have 200,000 steps before it is compressed, and a recursion of that depth may overflow the stack.

#### Time complexity

**O(n + (T + q) log T)** in total. This is the known bound for union-find with path compression and without balancing. A single query can be slow, but the sum is bounded. In practice it is far lower: on 200,000 touching movies and 200,000 random queries, a counter shows 1,987,435 steps up in all walks together, about 10 per query.

#### Space complexity

**O(T + q)**: four `int` arrays over the times and three over the queries, about 18 MB at the limits.

## 5. Comparison table

n is the number of movies, q the number of queries, T = 10^6 the largest time.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Greedy pass per query | O(n log n + n · q) | O(n log n + n · q) | O(n) |
| 2. One pointer per time | O(T + n + sum of the answers) | O(T + n · q) | O(T) |
| 3. Binary lifting | O(n + (T + q) log n) | O(n + (T + q) log n) | O(T log n), 72 MB |
| Alternative: offline with path compression | O(n + (T + q) log T), far less in practice | O(n + (T + q) log T) | O(T + q), 18 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Greedy pass per query | Short, and works for any times | Reads all movies again each time | A handful of queries |
| 2. One pointer per time | Very simple, exact cost per answer | Long chains are walked step by step | When answers are known to be small |
| 3. Binary lifting | Same small cost for every query, queries can arrive one by one | Large table | The answer to give |
| Alternative: offline | Little memory, few steps | Needs all queries in advance, harder to explain | When memory is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The query is one short loop, it has the same cost for every input, and the interviewer can follow the correctness argument in a minute.

**Is it optimal?** The answers are exact. In time it is not the last word: the pointers form a tree, and there are more advanced methods that need less than log n per query. With 18 checks per query the queries are already the cheap part, so I would not go there. Any algorithm has to read all movies and queries, so it needs at least linear time in the worst case.

**When another is better in practice:** with a small memory limit, use the offline version. If times were up to 10^9, keep binary lifting but index by movie and not by time. Section 10 shows how.

**Where to stop:** at Approach 3. I would get there through Approach 2, because `next` is the first level of the table anyway.

## 7. Interview script: code it and test it

### What I say while coding

> "`NONE` is one more than the largest time. It has to be larger than every leaving time, so a comparison with b refuses it automatically. And it points to itself, because the array was filled with `NONE`."

> "Several movies can start at the same time, so I take the minimum when I fill level 0."

> "The levels: I need 2^levels > n. `32 - numberOfLeadingZeros(n)` is the number of binary digits of n, and that's exactly it."

> "In the query, j goes down. And I use `<=`, because leaving exactly at the end of a movie is allowed."

> "All answers go into one `StringBuilder`. 200,000 separate prints would be slow."

### Testing out loud

**Example 2 (normal case):** traced in section 4. It prints `5 4 2 0`, one number per line.

**Example 1:** `next` for t = 1, …, 10 is 5, 5, 7, 7, 10, 10, 10, 10, 10, NONE. Three levels for n = 4.

| Query | 4 movies | 2 movies | 1 movie | Answer |
|---|---|---|---|---|
| 5–9 | NONE | NONE | 10 is after 9 | 0 |
| 2–10 | NONE | 10, take | from 10: NONE | 2 |
| 7–10 | NONE | NONE | 10, take | 1 |

**Exact fit and one unit short:** the movie `3 6` and the queries `3 6`, `3 5`, `4 6`, `1 1000000`. There is one level. `next[3]` = 6 and `next[4]` = NONE, so the answers are 1, 0 (6 is after 5), 0 and 1. The program prints `1 0 0 1`.

**One movie over the whole range:** `1 1000000` with the queries `1 1000000` and `999999 1000000`. The answers are `1` and `0`.

**Same start:** movies `2 9`, `2 4`, `2 4`, `3 5` and the queries `2 9`, `1 4`, `3 9`. Level 0 keeps 4 for t = 2. From 4 on nothing starts. All three answers are `1`.

**Touching movies, a power of two:** `1 2`, `2 3`, `3 4`, `4 5` with the queries `1 5` and `2 4`. For the first query, the jump of 4 movies leads to 5 and is taken: `4`. For the second one, 4 movies are too many, 2 movies lead to 4: `2`.

**Nothing fits:** the queries 5–9 in Example 1 and 9–10 in Example 2 give `0`.

**Official tests:** the site stores the 2 smallest of the 5 official tests, one of them with 100 movies and 100 queries. All programs on this page pass both. I checked the largest sizes with my own inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both limits included, times up to 10^6, one example |
| One query | 5 min | Greedy by earliest end, short proof |
| The next step per time | 7 min | Suffix minimum, `NONE`, the pointers as a tree |
| Doubling | 8 min | Levels, why two half jumps are enough, large jumps first |
| Code | 9 min | Level 0, the other levels, the query loop |
| Test | 5 min | Example 1, exact fit, a chain of four movies |
| Follow-ups | 5 min | Large times, less memory |
| Reserve | 2 min | |

Do not spend long on the proof of the greedy rule unless you are asked. The new part of this problem is what comes after it.

**When stuck after the greedy pass:** ask what two visitors have in common. They share everything from the first moment at which both are free at the same time.

**When stuck on the long chains:** say the bottleneck, "I follow the same pointers again and again", and try jumps of a fixed size such as 1000 first. That already solves the problem with two tables, and powers of two are the clean version of it.

**When the query loop does not come out right:** use a path of five steps and the numbers 4, 2, 1.

## 9. Interviewer challenges

### About the idea

#### Can't you run the greedy once from time 1 and subtract two counts, like prefix sums?

**What they are testing:** whether you see that a visit from a is not a part of the visit from 1.

**How to reason:** compare the paths of two visitors with different arrival times.

**What I say:** "No. The visitor from 1 is in a different place than the one from a. In Example 2, from 1 I can watch 5 movies by time 9 and none by time 2. The difference is 5, but the visitor from 2 to 9 gets only 4. The first one watched 1–3, and that movie doesn't fit into the visit from 2."

**Nuance:** the paths often meet after a while, so the difference is right for many queries. Example 1 passes with this wrong method. It is close to right, which makes it dangerous.

#### Why do you try the large jumps first?

**What they are testing:** the core of the query loop.

**How to reason:** ask what is known about the remaining number of movies after each level.

**What I say:** "Before I try 2^j, fewer than 2^(j + 1) movies are left. If the jump fits, I take it, and fewer than 2^j are left. If it doesn't, the same is true. So each level is needed at most once, and after level 0 nothing is left. From small to large this fails: after a jump of 1 and a jump of 2, I may need another 1 or 2, and I have already passed them."

**Nuance:** with the loop reversed, Example 2 prints `3 3 1 0`. It counts the first jumps and then misses the rest.

#### Why is it safe to store one next step for each time, when there are many visitors?

**What they are testing:** whether you noticed that the greedy choice does not depend on b.

**How to reason:** check which parts of the query enter the choice.

**What I say:** "The rule says: of the movies that start at t or later, take the one that ends first. The leaving time isn't in this sentence. It only decides whether the movie still counts. If the one that ends first is too late, all others are too late as well. So the step is the same for everyone who is free at t, and only the stop is different."

**Nuance:** with ratings for the movies this breaks. Then the best next movie depends on how much time is left, and one pointer per time is not enough.

### About the code

#### How many levels do you need, and what happens with one too few?

**What they are testing:** whether the number 18 is derived or remembered.

**How to reason:** all levels together reach 2^levels − 1 movies.

**What I say:** "Each level is used at most once, so the largest count I can build is 1 + 2 + 4 + … = 2^levels − 1. An answer can be n, so I need 2^levels > n. For 200,000 that's 18. With 17 levels the largest possible answer is 131,071, and longer answers come out too small."

**Nuance:** a fixed 20 levels would be safe as well and costs 8 MB more. Small tests do not find a missing level unless the answer is large compared with n. Four touching movies do: with one level too few, the program prints `3` for the whole range (checked).

#### 72 MB for a table. Can you do better?

**What they are testing:** knowledge of the trade-off, not a specific trick.

**How to reason:** find out which entries carry information. n is five times smaller than T.

**What I say:** "The interesting times are the ends of movies, at most n. I could keep level 0 over all times and build the higher levels only for the movies, which gives about 18 · 200,000 entries, 14 MB. If I may answer the queries in any order, I can sort them by leaving time and use path compression, with a few arrays and no levels."

**Nuance:** with a limit of 512 MB none of this is needed. I would say the number, and then keep the simple table.

## 10. Follow-up questions the interviewer might ask

**"Times go up to 10^9."**
An array over times is too large, so index by movie. Sort the movies by start. For each position i, store which movie from i on ends first (a suffix minimum). After that movie, a binary search finds the first movie that starts at its end or later. This gives one next step per movie, and the doubling is the same. O((n + q) log n) time, O(n log n) space.

**"What is the earliest time at which I have seen m movies, if I arrive at a?"**
Write m in binary and take the jumps for its digits, in any order. The time reached is the answer, or `NONE`. O(log n) per query with the same table.

**"Print the movies of one visit."**
Store for each t the index of the movie behind `next[t]`, and walk step by step. The walk costs O(answer), which is as long as the output itself.

**"k friends visit together."**
For one visit, sort by end and keep a multiset of free times: O(n log k), as in [[cses-movie-festival-ii|Movie Festival II]]. The state is now k times and not one, so a table with one next step per time no longer works. I don't know a fast method for many such queries.

**"Movies are added between the queries."**
A new movie can change `next` for many times, and with it all levels. If all queries are known, blocks of queries can be handled together. For a real online version one would use a link-cut tree, a structure for changing pointers in a forest. I would name it and not write it.

**"There are only ten queries, but n is large."**
Then Approach 1 is better: O(n log n + n · q) time with O(n) space and no table over times.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting all movies inside the visit.** Movies can overlap. For Example 2 this gives 7, 5, 2, 0 and not 5, 4, 2, 0 (verified).
- **Subtracting two counts from time 1.** The visit 2–9 in Example 2 gives 5 and not 4 (verified). Example 1 is right by luck.
- **Thinking that Approach 2 is fast enough because each step is cheap.** The number of steps per query is the answer itself, and that can be 200,000.
- **Starting only at times where a movie starts.** A visitor can arrive between two starts. The suffix minimum takes care of that.

### Implementation mistakes

> [!MISTAKE] The jumps in the wrong order
> If j runs from 0 upwards in the query, Example 2 prints `3 3 1 0` and Example 1 prints `0 1 1` (verified).

- **Leaving out the suffix minimum.** If `jump[0][t]` is filled only where a movie starts, Example 1 prints `0 1 0` and Example 2 prints `5 1 0 0` (verified). The first query of Example 2 is right because every step of it ends where another movie starts.
- **Not moving t after a jump.** Example 1 prints `0 3 1` and Example 2 prints `7 7 3 0` (verified).
- **A strict comparison with b.** With `jump[j][t] < leave`, Example 1 prints `0 1 0` and Example 2 prints `5 3 1 0` (verified).
- **Overwriting movies with the same start.** Without the minimum, the last movie in the input wins. For the movies `2 4`, `2 9` and the query `1 5`, the program prints `0` and not `1` (verified).
- **`NONE` = 1,000,000.** That is a legal leaving time. With the movie `1 2` and the query `1000 1000000`, the program prints `1` and not `0` (verified), because it counts a jump to "no movie".

## 12. Pattern recognition

**The pattern:** a greedy step that depends only on the current position becomes a pointer. Many long walks along pointers become fast with binary lifting.

**Signals in the problem statement:**

- Many queries over data that does not change, and one query is a known greedy process.
- The next state depends only on the current state.
- "How many steps until I pass a limit?" or "where am I after m steps?"
- Positions from a small range, here up to 10^6, so that a table over positions is possible.

**Related problems in this list:**

- [[cses-movie-festival|Movie Festival]]: one visit without limits. The greedy step comes from there.
- [[cses-planets-queries-i|Planets Queries I]]: "where am I after k steps?" with the same table.
- [[cses-company-queries-i|Company Queries I]]: 2^j steps up in a tree.
- [[cses-company-queries-ii|Company Queries II]]: the same loop from large to small jumps, to find a common ancestor.
- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: another table built from halves, one level per power of two.

**Takeaway:** if the same walk is repeated for many queries, store the walk. Powers of two are enough to store all of it.

## 13. 60-second revision card

**Key insight:** when I am free at t, the best next movie is the one that ends first among those that start at t or later. It is the same for every visitor, so store it, and double it.

**Invariant:** `jump[j][t]` is the time after 2^j movies from t. In a query, before level j is tried, fewer than 2^(j + 1) movies are left.

**Complexity:** O(n + (T + q) log n) time and O(T log n) space, with T = 10^6 and 18 levels.

**Code skeleton:**

```java title="Movie Festival Queries, binary lifting"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static StreamTokenizer in;

    static int read() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(), q = read(), none = 1_000_001;
        int levels = 32 - Integer.numberOfLeadingZeros(n);
        int[][] jump = new int[levels][none + 1];
        Arrays.fill(jump[0], none);
        for (int i = 0; i < n; i++) {
            int start = read();
            jump[0][start] = Math.min(jump[0][start], read());
        }
        for (int t = none - 1; t >= 0; t--) jump[0][t] = Math.min(jump[0][t], jump[0][t + 1]);
        for (int j = 1; j < levels; j++) {
            for (int t = 0; t <= none; t++) jump[j][t] = jump[j - 1][jump[j - 1][t]];
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int t = read(), leave = read(), count = 0;
            for (int j = levels - 1; j >= 0; j--) {
                if (jump[j][t] <= leave) {
                    count += 1 << j;
                    t = jump[j][t];
                }
            }
            out.append(count).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The suffix minimum: waiting is allowed.
- Large jumps first, and move t after each one.
- `NONE` must be larger than every leaving time.
- 2^levels must be larger than n.

**What to say in one breath:** "For each time I store when the next movie ends if I'm free at that time, a suffix minimum over the starts. Applying a level to itself gives jumps of 2, 4, 8 movies. For a query I start at the arrival and try the jumps from large to small, taking each one that ends by the leaving time. The sizes I took add up to the answer. 18 levels, about 72 MB, 18 checks per query."
