---
problemId: cses-programmers-and-artists
title: Programmers and Artists
source: cses
sourceUrl: https://cses.fi/problemset/task/2426
difficulty: hard
patterns: [additional, greedy, sorting, heap, prefix-suffix]
relatedLessons: [a10-sorting-greedy, a10-heap-greedy, a7-top-k, a2-prefix-suffix, a10-local-vs-global, a11-knapsack]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A company hires exactly a programmers and b artists. There are n applicants. Each of them could do either job, and you know both skills: x for programming and y for art. Each hired person gets one job. The others go home. The company adds up the skills that are used: x for each programmer and y for each artist. Find the largest possible sum.

**Example 1** (the CSES example)

- Input: a = 2, b = 1, and four applicants with the skills `3 7`, `9 8`, `1 5` and `4 2`.
- Output: `20`
- Why: the second and the fourth applicant become programmers with 9 + 4. The first one becomes the artist with 7.

**Example 2** (an extra example)

- Input: a = 2, b = 2, and six applicants with `2 5`, `4 9`, `8 7`, `4 1`, `3 1` and `4 6`.
- Output: `27`
- Why: the programmers bring 8 and 4 (applicants 3 and 4), the artists 9 and 6 (applicants 2 and 6).

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ a, b ≤ n and a + b ≤ n, so there are always enough applicants.
- 1 ≤ x, y ≤ 10^9.
- Input: a, b and n in the first line, then n lines with x and y. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Several rules look right and are wrong. Expect to throw away at least one idea.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 2 by hand. Three people have the programming skill 4, but only one of them works as a programmer. Why this one?
3. Write down your first rule, and look for a small input that breaks it.
4. Solve an easier version first: everybody must be hired, so a + b = n.
5. Then allow people to go home, and see what changes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you already know which a + b people are hired. How would you decide who gets which job? Compare two people who might swap their jobs.

> [!HINT] Hint 2: the kind of tool you need
> Sort all applicants by x − y. In some best solution, all programmers stand before all artists in this order. So there is a border between the two groups. You don't know where it is, but there are only n + 1 places for it.

> [!HINT] Hint 3: almost the whole plan
> For each border, you need the a largest x to the left of it, and the b largest y to the right. Go from left to right with a min-heap of size a, and store the sum for each border. Do the same from right to left with size b. Then take the best total.

**Check yourself before revealing the walkthrough**

- [ ] My program gives 150 for a = 1, b = 2 and `100 99`, `50 1`, `50 1`
- [ ] It works for a = 0, for b = 0 and for both
- [ ] I can prove that the border exists
- [ ] I know which borders leave enough people on both sides
- [ ] My sums do not overflow

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose a programmers and b artists from n people, and maximize the sum of the skills used. Can one person do both jobs?

**Interviewer:** No. Each person gets one job at most.

**Me:** And a + b can be smaller than n. So there are really three groups: programmers, artists, and people who are not hired. My first idea is to take the a best programmers, and then the b best artists from the rest.

**Interviewer:** Does that work?

**Me:** Let me test it with someone who is excellent at both. One programmer, two artists: `100 99`, `50 1`, `50 1`. I'd take the first person as the programmer, for 100. Then the artists bring 1 and 1, so the sum is 102. But if the first person is an artist, I get 99 + 1 + 50 = 150. So the idea is wrong. The strong person should go where a replacement is hard to find.

**Interviewer:** What do you learn from that?

**Me:** The value itself isn't the right measure for the job. The difference between both skills matters. The first person loses only 1 by changing the job. The others lose 49. But the difference alone isn't enough either. Someone with `2 1` has a better difference than someone with `100 100`, and still I'd rather hire the second one.

**Interviewer:** So two questions are mixed: whom to hire, and for what.

**Me:** Yes. Let me write Example 2 in the order of the difference x − y:

```text
applicant       4     5     3     6     1     2
x  (program)    4     3     8     4     2     4
y  (art)        1     1     7     6     5     9
x - y           3     2     1    -2    -3    -5
best plan       P     -     P     A     -     A
```

**Me:** In the best plan the programmers are on the left and the artists on the right. In between are people who are not hired. That looks like a structure I can use.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is fine. A table over n, a and b is far too large. |
| 0 ≤ a, b and a + b ≤ n | A solution always exists. Either group can be empty. |
| 1 ≤ x, y ≤ 10^9 | The sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs a `long`. The difference x − y fits in an `int`. |
| All skills are positive | One more hired person never lowers a sum. |
| Time limit 1 s | 400,000 numbers: buffered input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nobody gets two jobs | The two groups must not share a person. This makes the problem hard. |
| Exactly a and exactly b people are hired | I may not fill a programmer's position with an artist, even if it would pay. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the sum is wanted, not the people | The output is one integer. If names were wanted, I would carry the positions along. |

### Edge cases I will keep in mind

- Nobody is hired: a = 0, b = 0, one applicant `6 7`.
- Only programmers: a = 1, b = 0 with `9 9` and `5 1`.
- Only artists: a = 0, b = 1 with `9 9` and `1 5`.
- Everybody is hired: a = 1, b = 2 with `100 99`, `50 1`, `50 1`.
- All people are equal: a = 1, b = 1 with three times `5 5`.
- A sum that is too large for an `int`: a = 2, b = 1 with three times `1000000000 1000000000`.

## 4. Think out loud: from first idea to best solution

> "I start with all decisions: programmer, artist or not hired. Then I notice that only the numbers of hired people matter for the rest, and get a table. The table is too large, because it ignores a structure: after sorting by x − y, the programmers stand left of the artists. So I try all borders. At the end, two heaps give me the sums for all borders in two passes."

### Approach 1: Try all three roles for each person (too slow)

#### What I say out loud

> "Each person is a programmer, an artist, or not hired. I try all three, and solve the rest recursively. The function gets the next person and the numbers of positions that are still open. It returns the best sum from there on."

#### Intuition

This is the definition of the problem as a program. The people are fixed one after the other. What was decided before is remembered in two numbers: how many programmers and how many artists are still wanted.

If people run out before the positions are filled, the plan is worthless. I return a very small number for that, so that no maximum ever picks it.

```mermaid title="The calls for person 0 and person 1 in Example 2"
flowchart TD
    A["best(0, 2, 2) = 27"] -->|"not hired"| B["best(1, 2, 2) = 27"]
    A -->|"programmer, +2"| C["best(1, 1, 2) = 23"]
    A -->|"artist, +5"| D["best(1, 2, 1) = 21"]
    B -->|"not hired"| E["best(2, 2, 2) = 20"]
    B -->|"programmer, +4"| F["best(2, 1, 2) = 17"]
    B -->|"artist, +9"| G["best(2, 2, 1) = 18"]
    C -->|"not hired"| H["best(2, 1, 2) = 17"]
    D -->|"not hired"| I["best(2, 2, 1) = 18"]
```

The three numbers are the next person, the open positions for programmers, and those for artists. (The calls for person 1 below C and D are not all drawn.) Notice that `best(2, 1, 2)` and `best(2, 2, 1)` appear twice already.

#### Algorithm

`best(i, a, b)` is the largest sum from the people i, i + 1, …, if a programmers and b artists are still wanted.

1. If there are no people left: return 0 if a = b = 0, otherwise "impossible".
2. Compute `best(i + 1, a, b)`: person i is not hired.
3. If a > 0, compute x + `best(i + 1, a − 1, b)`.
4. If b > 0, compute y + `best(i + 1, a, b − 1)`.
5. Return the largest of these.

#### Why it is correct

Each plan gives person i one of the three roles, and all three are tried. The best rest depends only on the open positions, not on who filled the others. A plan with too few people ends in "impossible". This number is so small that adding skills never makes it look like a real sum: the skills add up to at most 2 · 10^14, and the number is about −4.6 · 10^18.

#### Dry run

Example 2. The table follows the best plan from person to person. Each row shows the three totals that the call compares.

| Call | Person | Not hired | Programmer | Artist | Result |
|---|---|---|---|---|---|
| `best(0, 2, 2)` | `2 5` | 27 | 2 + 23 = 25 | 5 + 21 = 26 | 27 |
| `best(1, 2, 2)` | `4 9` | 20 | 4 + 17 = 21 | 9 + 18 = 27 | 27 |
| `best(2, 2, 1)` | `8 7` | 13 | 8 + 10 = 18 | 7 + 8 = 15 | 18 |
| `best(3, 1, 1)` | `4 1` | 9 | 4 + 6 = 10 | 1 + 4 = 5 | 10 |
| `best(4, 0, 1)` | `3 1` | 6 | not possible, a = 0 | 1 + 0 = 1 | 6 |
| `best(5, 0, 1)` | `4 6` | impossible | not possible, a = 0 | 6 + 0 = 6 | 6 |

The result is 27, after 525 calls in total. The recursion takes no role back explicitly. The numbers a and b belong to each call, so the next try starts with the old values again.

#### Java code

```java title="Approach 1: all three roles (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final long IMPOSSIBLE = Long.MIN_VALUE / 2;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int a = nextInt(), b = nextInt(), n = nextInt();
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {nextInt(), nextInt()};   // {programming, art}
        System.out.println(best(people, 0, a, b));
    }

    /** The best sum from people i, i + 1, ... if a programmers and b artists are still wanted. */
    static long best(int[][] people, int i, int a, int b) {
        if (i == people.length) return a == 0 && b == 0 ? 0 : IMPOSSIBLE;
        long result = best(people, i + 1, a, b);                                       // not hired
        if (a > 0) result = Math.max(result, people[i][0] + best(people, i + 1, a - 1, b));
        if (b > 0) result = Math.max(result, people[i][1] + best(people, i + 1, a, b - 1));
        return result;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(3^n)** in the worst case: up to three calls per person. The limits on a and b cut some branches. With a = b = n / 3, I counted 25,729 calls for n = 10 and 305,045 for n = 12. For n = 200,000 this is hopeless.

#### Space complexity

**O(n)** for the people and for the recursion, which is n + 1 calls deep. That matters only in theory, since only small n can be finished.

#### The bridge to the next approach

> "The call `best(2, 1, 2)` came up twice: once after 'programmer, not hired', and once after 'not hired, programmer'. The rest of the problem is the same in both cases. There are many ways to decide, but only n · (a + 1) · (b + 1) different calls. So I store one value for each. And I can fill them person by person, without recursion."

### Approach 2: A table over the numbers of programmers and artists (too slow)

#### What I say out loud

> "`best[p][q]` is the largest sum with p programmers and q artists among the people I have seen so far. For each new person, an entry can stay as it is, or come from one programmer less, or from one artist less. At the end I read `best[a][b]`."

#### Intuition

This is **dynamic programming**: store the answer for each smaller problem and build the larger ones from them. It is a knapsack with two limits instead of one. (See [[a11-knapsack|Knapsack]] for the version with one limit.)

One table is enough for all people, if I update the entries from the largest p and q downwards. Then the entries with p − 1 or q − 1 still have the values from before this person. So nobody is hired twice.

```text
new best[p][q] = largest of
      best[p][q]              the new person is not hired
      best[p-1][q] + x        the new person is a programmer
      best[p][q-1] + y        the new person is an artist
```

#### Algorithm

1. `best[0][0] = 0`. All other entries are "impossible".
2. For each person, for p from a down to 0 and q from b down to 0: update the entry with the three options.
3. Print `best[a][b]`.

#### Why it is correct

**Invariant:** after i people, `best[p][q]` is the largest sum for p programmers and q artists among these i people, or "impossible".

For a new person, every plan falls into one of the three cases. In each case, the other people form a best plan for smaller numbers. When `best[p][q]` is computed, `best[p−1][q]` and `best[p][q−1]` have not been touched for this person, because the loops go downwards.

#### Dry run

Example 2. Each cell shows the row for p, with q = 0, 1, 2. A dash means "impossible".

| Person | p = 0 | p = 1 | p = 2 | What to notice |
|---|---|---|---|---|
| start | 0, –, – | –, –, – | –, –, – | nobody is hired |
| `2 5` | 0, 5, – | 2, –, – | –, –, – | one person, one job |
| `4 9` | 0, 9, 14 | 4, 11, – | 6, –, – | `best[1][1]` = 2 + 9 |
| `8 7` | 0, 9, 16 | 8, 17, 22 | 12, 19, – | `best[1][1]` = 8 + 9 |
| `4 1` | 0, 9, 16 | 8, 17, 22 | 12, 21, 26 | `best[2][1]` = 17 + 4 |
| `3 1` | 0, 9, 16 | 8, 17, 22 | 12, 21, 26 | nothing gets better |
| `4 6` | 0, 9, 16 | 8, 17, 23 | 12, 21, 27 | `best[2][2]` = 21 + 6 |

Prints 27.

#### Java code

```java title="Approach 2: table over the numbers hired (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final long IMPOSSIBLE = Long.MIN_VALUE / 2;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int a = nextInt(), b = nextInt(), n = nextInt();
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {nextInt(), nextInt()};   // {programming, art}
        System.out.println(byTable(people, a, b));
    }

    static long byTable(int[][] people, int a, int b) {
        long[][] best = new long[a + 1][b + 1];      // best[p][q]: p programmers, q artists so far
        for (long[] row : best) Arrays.fill(row, IMPOSSIBLE);
        best[0][0] = 0;
        for (int[] person : people) {
            for (int p = a; p >= 0; p--) {
                for (int q = b; q >= 0; q--) {       // downwards: the smaller entries are still old
                    if (p > 0) best[p][q] = Math.max(best[p][q], best[p - 1][q] + person[0]);
                    if (q > 0) best[p][q] = Math.max(best[p][q], best[p][q - 1] + person[1]);
                }
            }
        }
        return best[a][b];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · (a + 1) · (b + 1))**. For n = 200,000 and a = b = 100,000 that is about 2 · 10^15 steps. If a and b are small, for example 10 each, it needs only 2.4 · 10^7 steps and is fast.

#### Space complexity

**O((a + 1) · (b + 1))**. In the largest case, 10^10 entries of 8 bytes would need 80 GB.

#### The bridge to the next approach

> "The table answers a question for every pair p and q, and I need only one pair. It also knows nothing about how the people compare. So let me ask when a plan can be improved. Take a programmer and an artist who are both hired, and let them swap their jobs. The sum changes by the difference of their x − y values. In a best plan no swap can help. So the programmers must have the larger x − y. If I sort by x − y, they stand on the left."

### Approach 3: Sort by x − y and try every border (too slow)

#### What I say out loud

> "I sort by x − y, largest first. In some best plan, all programmers stand before all artists. So there's a border. If I knew it, the two jobs would be independent: the a largest x on the left, the b largest y on the right. I don't know it, so I try all borders and take the best sum."

#### Intuition

The value x − y says how much a person is worth more as a programmer than as an artist. It is the right measure for a **swap**, but not for being hired at all.

```text
hired as artist    hired as programmer        after the swap
     8 3                  4 6                 8 as programmer, 6 as artist
     sum 3 + 4 = 7                            sum 14
     x-y = 5              x-y = -2            better by 5 - (-2) = 7
```

The border cuts the sorted people into a left and a right part. Now nobody can be wanted for both jobs, because each side has only one job. That was the hard part of the problem, and it is gone.

```text
person            4 1   3 1   8 7 | 4 6   2 5   4 9
                   P     -     P  |  A     -     A
border 3:         largest two x   |  largest two y
                  8 + 4 = 12      |  9 + 6 = 15         total 27
```

#### Algorithm

1. Sort the people by x − y, from the largest to the smallest.
2. For each border s from a to n − b: the first s people are the left side, the others the right side.
   - Add the a largest x of the left side.
   - Add the b largest y of the right side.
3. Print the largest total.

The border cannot be smaller than a or larger than n − b, because each side needs enough people.

#### Why it is correct

- **Every total can be reached:** the left side delivers a people and the right side b others. That is a legal plan.
- **The best plan is among them.** Take a best plan. Look at the a + b hired people in the sorted order. Give the programming jobs to the first a of them, and the art jobs to the other b. This does not make the sum smaller, by the following exchange argument. Suppose an artist stands before a programmer. The artist's x − y is at least as large as the programmer's. If the two swap their jobs, the sum changes by (x − y of the artist) − (x − y of the programmer), which is 0 or more. Repeat this until no artist stands before a programmer.

  Now put the border directly behind the last programmer. (If a = 0, put it at 0.) All programmers are on the left, all artists on the right. For this border, the algorithm adds the a largest x on the left, and that is at least as much as the plan's programmers bring. The same holds for the artists. So the total for this border is at least the best sum.

Both points together: the largest total is exactly the best sum. People with equal x − y may stand in any order, because swapping them changes nothing.

#### Dry run

Example 2, sorted: `4 1`, `3 1`, `8 7`, `4 6`, `2 5`, `4 9`. Borders from a = 2 to n − b = 4.

| Border s | x on the left | Two largest | y on the right | Two largest | Total |
|---|---|---|---|---|---|
| 2 | 4, 3 | 7 | 7, 6, 5, 9 | 16 | 23 |
| 3 | 4, 3, 8 | 12 | 6, 5, 9 | 15 | 27 |
| 4 | 4, 3, 8, 4 | 12 | 5, 9 | 14 | 26 |

Prints 27. Compare the borders 2 and 3: the person `8 7` is among the best on both sides. On the left the person adds 5 (8 replaces 3), on the right only 1 (7 instead of 6).

#### Java code

```java title="Approach 3: sort by difference, try every border (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int a = nextInt(), b = nextInt(), n = nextInt();
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {nextInt(), nextInt()};   // {programming, art}
        System.out.println(bySplits(people, a, b));
    }

    static long bySplits(int[][] people, int a, int b) {
        int n = people.length;
        Arrays.sort(people, (p, q) -> Integer.compare(q[0] - q[1], p[0] - p[1]));   // best at programming first
        long best = 0;
        for (int split = a; split <= n - b; split++) {
            long programmers = sumOfLargest(people, 0, split, 0, a);
            long artists = sumOfLargest(people, split, n, 1, b);
            best = Math.max(best, programmers + artists);
        }
        return best;
    }

    /** The sum of the k largest values of one skill among people[from..to-1]. */
    static long sumOfLargest(int[][] people, int from, int to, int skill, int k) {
        int[] values = new int[to - from];
        for (int i = from; i < to; i++) values[i - from] = people[i][skill];
        Arrays.sort(values);
        long sum = 0;
        for (int i = 0; i < k; i++) sum += values[values.length - 1 - i];
        return sum;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n² log n)** in the worst case. There are n − a − b + 1 borders, and for each one both sides are sorted. For n = 200,000 with small a and b, that is about 200,000 · 200,000 · 17, or 7 · 10^11 steps. If a + b = n, there is only one border. Then the whole method is O(n log n).

#### Space complexity

**O(n)** for the people and the copies of the skills.

#### The bridge to the next approach

> "When the border moves by one place, the left side gets one new person. Everything else stays. But I sort the whole side again. I only need the a largest values, and one new value can change them in one way: it pushes out the smallest of them. So I should keep the a largest values in a structure where I can see the smallest. That's a min-heap. The right side works the same way, from the other end."

### Approach 4: One heap from the left and one from the right (recommended)

#### What I say out loud

> "I sort by x − y. Then I go from left to right with a min-heap for the a largest x. After each person I store the sum in an array: that's the best value for the border behind this person. Then I go from right to left with a heap for the b largest y. At each border I add both sums and keep the maximum."

#### Intuition

A **min-heap** shows its smallest value at once, and it adds or removes a value in O(log a) steps. (See [[a7-priority-queues|Priority Queues]].) With the a largest values inside, the smallest of them is the one that must leave when a larger value arrives. This is the usual way to keep the largest k values, see [[a7-top-k|Top-K]].

There is no need to compare before adding. I add every value and remove the smallest if there are too many. If the new value is the smallest, it leaves at once.

Storing a result for each position from the left, and another one from the right, is the idea of [[a2-prefix-suffix|Prefix and Suffix]] arrays. Here the stored result is not a plain sum, but the sum of the largest values.

```text
border s          0    1    2    3    4    5    6
left, two best x            7   12   12   12   12     stored first
right, two best y          16   15   14               computed second
total                      23   27   26
```

#### Algorithm

1. Sort the people by x − y, largest first.
2. From left to right: add x to the heap and to the sum. If the heap has more than a values, remove the smallest from both. Store `programmers[s] = sum` for the border s behind this person.
3. Empty the heap. From right to left: do the same with y and b. For each border s with at least a people on the left and b on the right, compare `programmers[s] + sum` with the best total.
4. If b = 0, the border n is allowed too. It has nobody on its right side, so I check it before the second loop.

#### Why it is correct

The proof of Approach 3 says that the best total over all borders is the answer. It remains to show that the heaps deliver the right sums.

**Invariant:** after s people, the heap holds the a largest x among them (or all, if s < a), and `sum` is their total.

A new value arrives. The a largest values of the larger group are among the old a largest and the new value: for every other value there are already a others that are at least as large. So removing the smallest of these a + 1 values leaves exactly the right ones. The same holds for the artists from the other side.

**The 30-second version to say to the interviewer:**

> "If a programmer and an artist swap jobs, the sum changes by the difference of their x − y values. So in a best plan the programmers have the larger x − y. After sorting by that value, there's a border: programmers on the left, artists on the right. For a fixed border, I take the a best programmers on the left and the b best artists on the right, and nobody is wanted twice. Two passes with a heap give me these sums for all borders. O(n log n)."

#### Dry run

Example 2, a = b = 2. First pass, from the left. The heap is shown in sorted order.

| s | x arrives | Leaves | Heap | `programmers[s]` |
|---|---|---|---|---|
| 1 | 4 | – | 4 | 4 |
| 2 | 3 | – | 3, 4 | 7 |
| 3 | 8 | 3 | 4, 8 | 12 |
| 4 | 4 | 4 | 4, 8 | 12 |
| 5 | 2 | 2 | 4, 8 | 12 |
| 6 | 4 | 4 | 4, 8 | 12 |

Second pass, from the right:

| s | y arrives | Leaves | Heap | Sum | `programmers[s]` | Total | Best |
|---|---|---|---|---|---|---|---|
| 5 | 9 | – | 9 | 9 | 12 | only one artist | 0 |
| 4 | 5 | – | 5, 9 | 14 | 12 | 26 | 26 |
| 3 | 6 | 5 | 6, 9 | 15 | 12 | 27 | 27 |
| 2 | 7 | 6 | 7, 9 | 16 | 7 | 23 | 27 |

Prints 27. The loop stops at s = a = 2, because a smaller border would leave too few people for programming. The totals are the same as in Approach 3.

#### Java code

```java title="Approach 4: one heap from the left and one from the right (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int a = nextInt(), b = nextInt(), n = nextInt();
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {nextInt(), nextInt()};   // {programming, art}
        System.out.println(byHeaps(people, a, b));
    }

    static long byHeaps(int[][] people, int a, int b) {
        int n = people.length;
        Arrays.sort(people, (p, q) -> Integer.compare(q[0] - q[1], p[0] - p[1]));   // best at programming first
        long[] programmers = new long[n + 1];        // programmers[s]: the a best among the first s people
        PriorityQueue<Integer> chosen = new PriorityQueue<>();
        long sum = 0;
        for (int s = 1; s <= n; s++) {
            int skill = people[s - 1][0];
            chosen.add(skill);
            sum += skill;
            if (chosen.size() > a) sum -= chosen.poll();                    // the weakest one leaves
            programmers[s] = sum;
        }
        chosen.clear();
        sum = 0;                                     // now: the b best artists among people s, s + 1, ...
        long best = b == 0 ? programmers[n] : 0;
        for (int s = n - 1; s >= a; s--) {
            int skill = people[s][1];
            chosen.add(skill);
            sum += skill;
            if (chosen.size() > b) sum -= chosen.poll();
            if (n - s >= b) best = Math.max(best, programmers[s] + sum);
        }
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)** in the worst case: one sort, then for each person at most two times one `add` and one `poll`, each O(log a) or O(log b). For n = 200,000 that is about 800,000 heap operations of at most 17 levels each, on the order of 10^7 steps. At a rough 10^8 simple steps per second this fits into the limit.

#### Space complexity

**O(n)**: the people, one sum per border, and heaps with at most a + 1 and b + 1 values.

## 5. Comparison table

n = number of applicants (at most 200,000), a and b = numbers of programmers and artists. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All three roles | O(3^n) | O(3^n) | O(n) |
| 2. Table over the numbers hired | O(n · (a + 1) · (b + 1)) | O(n³) | O((a + 1) · (b + 1)) |
| 3. Every border, sort both sides | O((n − a − b + 1) · n log n) | O(n² log n) | O(n) |
| 4. Two passes with heaps | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All three roles | Follows the definition | Exponential | As a reference in tests |
| 2. Table over the numbers hired | Needs no insight; gives the answer for all smaller a and b as well | Time and memory explode | a and b are small |
| 3. Every border, sort both sides | The proof idea without extra structures | Sorts nearly the same values again and again | As a step in the interview, or if a + b = n |
| 4. Two passes with heaps | Fast; both passes are the same few lines | Border conditions need care | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the exchange argument before you write the code, because the sort key is the part nobody believes without a reason.

**Is it optimal?** Every applicant must be read, so Ω(n) is a lower bound in the worst case. I do not claim that O(n log n) is the best possible. For 200,000 people there is no reason to look further.

**When another one is better in practice:** if only a handful of people are hired, the table of Approach 2 is short, needs no sorting, and also shows the results for fewer positions.

**When to stop:** when the proof is said, and the program has been traced for a border in the middle and for b = 0.

## 7. Interview script: code it and test it

### What I say while coding

> "The comparator compares x − y in descending order. The difference is between −10^9 and 10^9, so it fits in an `int`. To compare two differences I use `Integer.compare`, so I don't have to check whether a second subtraction still fits."

> "`programmers[s]` belongs to the border behind the first s people. For s < a it isn't a full team, and I never read it: the second loop ends at a."

> "Add first, then remove the smallest if there are too many. With a = 0 every value leaves at once, and the sum stays 0. So I need no special case."

> "I must clear the heap between the passes."

> "The second loop starts with one person on the right. The border n, with nobody on the right, only makes sense if b is 0. I put it into the start value of `best`."

> "The sums are `long`: up to 2 · 10^14."

### Testing out loud

**Normal case:** Example 1, a = 2, b = 1. Sorted by x − y: `4 2` (2), `9 8` (1), `3 7` (−4), `1 5` (−4). The sums for programmers are 4, 13, 13, 13. From the right: border 3, artist 5, total 18. Border 2, artist 7, total 20. Prints 20. Correct.

**Nobody is hired:** a = b = 0, `6 7`. 6 arrives and leaves. `best` starts with `programmers[1]` = 0. Then 7 arrives and leaves, total 0. Prints 0. Correct.

**Only programmers:** a = 1, b = 0 with `9 9`, `5 1`. Sorted: `5 1`, `9 9`. The sums are 5, 9. b is 0, so `best` starts with 9. Border 1 gives 5. Prints 9. Correct. The person with the best difference is not hired.

**Only artists:** a = 0, b = 1 with `9 9`, `1 5`. The sums for programmers are 0. Border 1: 5. Border 0: 9 replaces 5, total 9. Prints 9. Correct.

**Everybody is hired:** a = 1, b = 2 with `100 99`, `50 1`, `50 1`. Sorted: `50 1`, `50 1`, `100 99`. The sums are 50, 50, 100. Border 2 has only one artist. Border 1: 99 + 1, total 150. Prints 150. Correct.

**All equal:** a = b = 1, three times `5 5`. The sums are 5, 5, 5. Border 2: 10. Border 1: 10. Prints 10. Correct.

**Large values:** a = 2, b = 1, three times `1000000000 1000000000`. Border 2: 2,000,000,000 + 1,000,000,000. Prints 3000000000. Correct, and too large for an `int`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Exact numbers, one job per person, people may go home |
| Break the first ideas | 5 min | `100 99` shows that the best value is the wrong measure |
| Simple version | 4 min | Three roles, then the table; its size |
| The border | 8 min | Swap two people, sort by x − y, try all borders |
| Heaps | 4 min | What changes when the border moves by one |
| Code | 8 min | Sort, two passes, start value |
| Trace | 5 min | Example 2 and b = 0 |
| Challenges and follow-ups | the rest, about 7 min | Proof, ties, names of the hired people |

**Where the time should go:** into finding and proving the border. Once it is there, the rest is a known technique.

**If you get stuck:**

1. Solve the version with a + b = n. Pretend that everybody is an artist, and ask who gains most by changing.
2. If you have a rule and don't trust it, test it with someone who is good at both jobs, and with someone who is bad at both but has a large difference.
3. If you see the border but not the heaps, write Approach 3. It is correct, and the improvement is local.

## 9. Interviewer challenges

### About correctness

#### Why not sort by x − y and take the first a as programmers and the last b as artists?

**What they are testing:** whether you see that x − y decides the job, but not the hiring.

**How to reason:** find a person with a large difference and small skills.

**What I say:** "That's right if everybody is hired. Otherwise it can hire weak people. In Example 2 it takes `4 1` and `3 1` as programmers and `2 5` and `4 9` as artists. That's 7 + 14 = 21, but 27 is possible. The person `8 7` is left out, only because the difference is small. The key x − y tells me on which side of the border someone stands. On each side, the skill itself decides."

**Nuance:** for a + b = n the short rule is correct. That is the case of the Two City Scheduling problem in the lesson [[a10-sorting-greedy|Sorting-Based Greedy]].

#### Then first hire the a + b people with the largest single skill, and split them by x − y. Is that better?

**What they are testing:** whether you can judge a second plausible rule quickly.

**How to reason:** the largest skill may belong to the job with too many candidates.

**What I say:** "Also wrong. In Example 2 the largest skills are 9, 8, 6 and 5, so it hires `4 9`, `8 7`, `4 6` and `2 5`. Three of them are mainly artists, but I need only two. One has to work as a programmer, for 4. That gives 8 + 4 + 5 + 9 = 26. Hiring `4 1` for programming and leaving `2 5` out gives 27. Whether a skill is useful depends on how many positions of this kind there are."

**Nuance:** if you are asked for a proof and have none, say that you would compare the rule with Approach 1 on small random inputs. Both wrong rules fail quickly there.

#### Can the best border hide a plan where someone on the left should be an artist?

**What they are testing:** whether you understand the direction of the claim.

**How to reason:** separate "every best plan has this form" from "some best plan has this form".

**What I say:** "For a fixed border, yes, such a plan may be better. But I try all borders. The proof takes a best plan, rearranges the jobs without losing anything, and gets a plan with a border. So at least one best plan has this form. My search covers all plans of this form, so it finds the best sum."

**Nuance:** there can be other best plans without a border, but only through ties. If the artist's x − y is strictly larger than the programmer's, the swap is a real gain, and the plan was not the best one.

### About the implementation

#### What happens if you forget to check that enough people are on each side?

**What they are testing:** care with borders, and honesty about what a test shows.

**How to reason:** ask what a border with too few people can produce.

**What I say:** "Then the total comes from a team that is too small. All skills are positive, so I could fill the open positions with people who are not hired, and the sum would grow. So such a total is never larger than the real answer, and the maximum ignores it. I tried it on four inputs and got the right results. I keep the check anyway. The argument depends on positive skills, and with negative values the program would be wrong."

**Nuance:** the start value for b = 0 is different. Without it, a = 3, b = 0 and n = 3 has no border in the loop at all, and the program prints 0.

## 10. Follow-up questions the interviewer might ask

**"Print who gets which job."**
Remember the best border. Then select the a largest x on its left side and the b largest y on its right side once more, this time with the positions. O(n log n) time, O(n) space.

**"Everybody must be hired: a + b = n."**
Sort by x − y. The first a are programmers, the others artists. O(n log n) time. With quickselect for the a-th largest difference, it takes O(n) expected time.

**"There is a third job, for example musicians."**
The border idea needs an order of the people along one line. With three jobs there are three differences, and one sort does not order them all. This is a minimum-cost flow or assignment problem, as in [[cses-task-assignment|Task Assignment]]. For small numbers of positions, the table with one more dimension works: O(n · a · b · c) time.

**"Up to a programmers and up to b artists, and skills may be negative."**
Then nobody with a negative skill should be hired for this job. In both passes, skip negative values. The heaps may then hold fewer than a or b values, and every border from 0 to n is allowed. The exchange argument still holds for two hired people, and an empty position adds 0. O(n log n) time.

**"The number a changes, and I want the answer for each a from 0 to n − b."**
Running the solution once per a costs O(n² log n). The table of Approach 2 gives all of them in one run, in O(n · a · b) time. Better methods exist that add one position at a time and repair the plan with several heaps. I would first write the slow version and compare.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **First the best programmers, then the best artists from the rest.** For a = 1, b = 2 and `100 99`, `50 1`, `50 1` this gives 102 instead of 150.
- **Using x − y to decide who is hired.** It only decides between two jobs. In Example 2 it gives 21 instead of 27.
- **Believing a rule because the example works.** The CSES example gives 20 with "programmers first" as well.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Not clearing the heap between the two passes
> Example 1 then prints `16` instead of 20, and Example 2 prints `17` instead of 27. The programming skills are still in the heap and are removed from the wrong sum.

> [!MISTAKE] A max-heap instead of a min-heap
> The largest value leaves each time. Example 2 then prints `21`, and Example 1 prints `18`.

- **`int` for the sum.** Three programmers with 1,000,000,000 each give `-1294967296`.
- **Forgetting the border n when b = 0.** For a = 3, b = 0 and three people the program prints `0`.
- **Sorting by x alone.** Example 2 then prints `23`. The border argument needs the difference.
- **Comparing with `(q[0] - q[1]) - (p[0] - p[1])`.** Both differences fit in an `int`, but their difference can reach 2 · (10^9 − 1), which is close to the limit of about 2.147 · 10^9. It fits here, but only by luck of the constraints. `Integer.compare` is always safe.

## 12. Pattern recognition

**The pattern:** separate two decisions. An exchange argument gives an order in which the groups do not mix. Then a border replaces the difficult condition "nobody is used twice", and each side is a plain "sum of the k largest".

**Signals in the problem statement:**

- Each item can be used in one of two ways, with a value for each.
- The numbers for each use are fixed, and some items stay unused.
- Swapping two items changes the total by a difference of differences.
- n is too large for a table over both numbers.

**Related problems in this list:**

- [[nc-ipo|IPO]]: sorts by one value and chooses with a heap by another one.
- [[nc-k-closest-points-to-origin|K Closest Points to Origin]]: keeps the best k with a heap of size k.
- [[nc-find-median-from-data-stream|Find Median from Data Stream]]: two heaps that share the values at a border.
- [[nc-product-of-array-except-self|Product of Array Except Self]]: results from the left and from the right, combined at each position.
- [[cses-task-assignment|Task Assignment]]: the general case, where every person has a different value for every job.

**Takeaway:** if two groups compete for the same people, swap two of them on paper. The change in the sum tells you the sort key, and the sort key gives you the border.

## 13. 60-second revision card

**Key insight:** sorted by x − y, some best plan has all programmers left of all artists. For a fixed border, take the a largest x on the left and the b largest y on the right.

**Invariant:** each heap holds the k largest values of its side, and the sum belongs to exactly these values.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Programmers and Artists: the core"
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // use fast input when you submit
        int a = in.nextInt(), b = in.nextInt(), n = in.nextInt();
        int[][] people = new int[n][];
        for (int i = 0; i < n; i++) people[i] = new int[] {in.nextInt(), in.nextInt()};
        Arrays.sort(people, (p, q) -> Integer.compare(q[0] - q[1], p[0] - p[1]));
        long[] left = new long[n + 1], right = new long[n + 1];      // sums for the split s
        PriorityQueue<Integer> heap = new PriorityQueue<>();
        for (int s = 1; s <= n; s++) left[s] = left[s - 1] + change(heap, people[s - 1][0], a);
        heap.clear();
        for (int s = n - 1; s >= 0; s--) right[s] = right[s + 1] + change(heap, people[s][1], b);
        long best = 0;
        for (int s = a; s <= n - b; s++) best = Math.max(best, left[s] + right[s]);
        System.out.println(best);
    }

    /** Adds a skill, keeps the k largest, and returns how much the sum has changed. */
    static long change(PriorityQueue<Integer> heap, int skill, int k) {
        heap.add(skill);
        return heap.size() > k ? skill - heap.poll() : skill;
    }
}
```

**Main traps:**

- x − y decides the job, not who is hired.
- Borders from a to n − b, and b = 0 includes the border n.
- Clear the heap between the passes.
- `long` for the sums.

**What to say in one breath:** "Swapping the jobs of two hired people changes the sum by the difference of their x − y values. So I sort by x − y, and some best plan has the programmers on the left and the artists on the right. I try every border. A min-heap of size a from the left and one of size b from the right give me the best sums for all borders. O(n log n) time."
