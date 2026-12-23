---
problemId: cses-visible-buildings-queries
title: Visible Buildings Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/3304
difficulty: hard
patterns: [range-queries, monotonic-stack, offline-queries, binary-search, segment-tree]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a3-lower-upper-bounds, a12-segment-trees, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n buildings in a row, and you stand to the left of the first one. You see a building if it is taller than every building to its left. Now come q questions. Each one names a range from a to b. Imagine that only the buildings a to b exist, and you stand directly to the left of building a. How many buildings do you see?

**Example 1** (the CSES example)

```text
Input                 Output
5 3
4 1 2 2 3
1 5                   1
2 5                   3
3 4                   1
```

In the range 1 to 5, the first building has height 4 and hides all others. In the range 2 to 5 the heights are 1, 2, 2, 3. You see the 1, the first 2 and the 3. The second 2 is hidden, since it is not taller than the first 2. In the range 3 to 4 the heights are 2 and 2, and you see only the first one.

**Example 2** (an extra example)

- Input: `7 4`, then the heights `2 5 3 5 4 6 1`, then the questions `1 7`, `3 5`, `2 5`, `7 7`
- Output: `3`, `2`, `1`, `1`
- Why: from the start you see the heights 2, 5 and 6. In the range 3 to 5 you see 3 and 5. In the range 2 to 5 the first 5 hides everything, also the other 5. A single building is always visible.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ q ≤ 2 · 10^5.
- 1 ≤ h_i ≤ 10^9.
- 1 ≤ a ≤ b ≤ n, so every range has at least one building.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One question is easy to answer with a walk along the street. Try to find out what the answers of different questions have in common.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 2 by hand. For each start, write down the numbers of the buildings you see if the street goes to its end.
3. Compare the lists of two neighbouring starts.
4. Ask yourself what the end b does to such a list.
5. Test with rising heights, falling heights and equal heights.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You look at a visible building. Which building is the next one you see? Does the answer depend on where you started?

> [!HINT] Hint 2: the kind of tool you need
> For each building, the next visible one is the first taller one to its right. If you go through the starts from right to left, a stack can hold everything you see from the current start. The questions may be answered in this order too, if you read them all first.

> [!HINT] Hint 3: almost the whole plan
> For i from n down to 1: remove all buildings from the stack that are not taller than building i, and push i. The stack now holds what you see from i to the end of the street, with the farthest building at the bottom. For each question that starts at i, count the stack entries with a number of at most b. The numbers are sorted, so a binary search finds the border. Print the answers in the order of the input.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1, 3, 1
- [ ] Heights `5 5 5` give 1 for every range
- [ ] Heights 1, 2, …, n give the length of the range
- [ ] I know how many steps a question needs in the worst case
- [ ] The answers come out in the order of the input

## 3. Interview script: understand the problem (≈3 min)

**Me:** A building is visible if it is taller than all buildings before it. Strictly taller?

**Interviewer:** Yes. Look at the two buildings of height 2 in the example.

**Me:** In the range 3 to 4 both have height 2, and the answer is 1. So an equal building is hidden.

**Me:** And for a question, the buildings before a are gone. So a hidden building can become visible when the range starts later.

**Interviewer:** Right. That's the point of the problem.

**Me:** Then let me write down what I see from every start, if the street goes on to the end.

```text
building    1   2   3   4   5   6   7
height      2   5   3   5   4   6   1

from 7                              7
from 6                          6
from 5                      5   6
from 4                  4       6
from 3              3   4       6
from 2          2               6
from 1      1   2               6
```

**Me:** From 3, I see 3, 4 and 6. If the question ends at b = 5, building 6 doesn't exist, and I see 3 and 4. The rest of the list stays the same.

**Interviewer:** Could a building be visible for b = 5, but hidden for a larger b?

**Me:** No. A building is hidden only by buildings on its left, and b adds buildings on the right. So the answer for a and b is the number of entries in row a that are at most b.

**Interviewer:** How many entries can a row have?

**Me:** Up to n, if the heights rise. So I can't store all rows: that would be n²/2 numbers. But neighbouring rows look very similar.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, q ≤ 2 · 10^5 | A walk per question can take 2 · 10^10 steps. I need roughly log n steps per question. |
| 1 ≤ h_i ≤ 10^9 | Heights fit into `int`. I only compare them. A start value of 0 is below every height. |
| 1 ≤ a ≤ b ≤ n | Every range has a first building, so the answer is at least 1. |
| Time limit 1 s | There are up to 500,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Visible means strictly taller | Equal heights hide each other. My comparisons must treat "equal" as "hidden". |
| Buildings outside the range don't exist | What I see depends on a. One list for the whole street is not enough. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may read all questions before I answer the first one | The input is one file. So I can choose the order of my work. |
| The output is in the order of the questions | If I answer in another order, I store the answers first. |

### Edge cases I will keep in mind

- One building.
- Rising heights: everything is visible.
- Falling heights: only the first building is visible.
- Equal heights.
- Several questions with the same start.
- The largest height, 10^9, twice.

## 4. Think out loud: from first idea to best solution

> "Walking along the range is right, but slow. The walk wastes time on hidden buildings, so I jump from each visible building to the next one. This jump does not depend on the question. That gives arrows between buildings, and a question asks how many arrows I can follow before I pass b. I can take many arrows at once with a table, or I can keep the whole way on a stack, where counting is a binary search."

All programs use the input of Example 2 in their dry runs.

### Approach 1: Walk along the range (too slow)

#### What I say out loud

> "I walk from a to b and remember the tallest building so far. If a building is taller, I count it, and it becomes the new tallest."

#### Intuition

It is the definition of the problem. Instead of comparing with all buildings before, one number is enough: the largest height among them.

#### Algorithm

1. Read the heights into places 1 to n.
2. For a question, set `tallest = 0` and `visible = 0`.
3. For each building from a to b: if its height is larger than `tallest`, add one to `visible` and update `tallest`.
4. Print `visible`.

#### Why it is correct

Before building i is looked at, `tallest` is the largest height among a..i − 1, or 0 if there is none. A building is taller than all of these exactly if it is taller than their maximum. Since heights are at least 1, building a is always counted.

#### Dry run

The question `1 7`:

| i | Height | `tallest` before | Visible? | `visible` |
|---|---|---|---|---|
| 1 | 2 | 0 | yes | 1 |
| 2 | 5 | 2 | yes | 2 |
| 3 | 3 | 5 | no | 2 |
| 4 | 5 | 5 | no, equal is not taller | 2 |
| 5 | 4 | 5 | no | 2 |
| 6 | 6 | 5 | yes | 3 |
| 7 | 1 | 6 | no | 3 |

The question `3 5`:

| i | Height | `tallest` before | Visible? | `visible` |
|---|---|---|---|---|
| 3 | 3 | 0 | yes | 1 |
| 4 | 5 | 3 | yes, building 2 is gone | 2 |
| 5 | 4 | 5 | no | 2 |

In `2 5` only building 2 is visible, and in `7 7` only building 7. The output is `3 2 1 1`.

#### Java code

```java title="Approach 1: walk along the range (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] h = new int[n + 1];                           // buildings 1..n
        for (int i = 1; i <= n; i++) h[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(look(h, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** Walks from a to b and counts the buildings that are taller than everything before them. */
    static int look(int[] h, int a, int b) {
        int tallest = 0, visible = 0;                       // every height is at least 1
        for (int i = a; i <= b; i++) {
            if (h[i] > tallest) {
                tallest = h[i];
                visible++;
            }
        }
        return visible;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers, because `Scanner` is slow for 500,000 of them. The output is collected and printed once.

#### Time complexity

**O(n · q)** in the worst case, since a question takes b − a + 1 steps. With n = 10^5 and q = 2 · 10^5 this can be 2 · 10^10 steps. At a rough 10^8 simple steps per second, that is a few minutes.

#### Space complexity

**O(1)** besides the heights. The output text needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "In the question 1 to 7, I look at the buildings 3, 4 and 5 only to find out that building 2 hides them. Building 2 hides them in every question in which it is visible. So this can be computed once: for each building, which one is the first that it does not hide?"

### Approach 2: Follow the arrows (too slow for rising heights)

#### What I say out loud

> "For each building i, let `taller[i]` be the first building to the right that is strictly taller. If I see building i, the next one I see is `taller[i]`. So I start at a, follow the arrows, and count until I pass b."

#### Intuition

Every building has exactly one arrow. If there is no taller building, the arrow points to n + 1, the end of the street. So all arrows together form a tree, and its root is the end of the street.

```mermaid title="An arrow leads to the next visible building"
flowchart BT
    B6["6: height 6"] --> E["8: end of the street"]
    B7["7: height 1"] --> E
    B2["2: height 5"] --> B6
    B4["4: height 5"] --> B6
    B5["5: height 4"] --> B6
    B1["1: height 2"] --> B2
    B3["3: height 3"] --> B4
```

Notice three things. The way from 3 is 3, 4, 6, which is the row "from 3" of the hand example. The two buildings of height 5 have no arrow between them, because equal is not taller. And every way leads to larger building numbers, so b cuts it off at one point.

The first taller element on the right is the topic of the lesson [[a5-next-greater-smaller|Next greater element]].

#### Algorithm

1. For i from n down to 1, find `taller[i]`: try j = i + 1. While building j exists and is not taller than building i, go on to `taller[j]`.
2. For a question, start with i = a. While i ≤ b, count one and set i to `taller[i]`.

#### Why it is correct

- **The next visible building:** suppose building i is visible. Then it is the tallest of a..i. All buildings between i and `taller[i]` are at most as tall as i, so they are hidden. Building `taller[i]` is taller than i, so it is taller than everything before it, and it is visible.
- **The first one:** building a is always visible. So the way from a contains exactly the visible buildings.
- **Skipping in step 1:** if building j is not taller than i, then the buildings between j and `taller[j]` are not taller than j. So they aren't taller than i either.

#### Dry run

`taller` for the buildings 1 to 7 is `2 6 4 6 6 8 8`.

| Question | Way | Stops because | `visible` |
|---|---|---|---|
| `1 7` | 1 → 2 → 6 | the next one is 8 > 7 | 3 |
| `3 5` | 3 → 4 | the next one is 6 > 5 | 2 |
| `2 5` | 2 | the next one is 6 > 5 | 1 |
| `7 7` | 7 | the next one is 8 > 7 | 1 |

The question `1 7` now takes 3 steps instead of 7.

#### Java code

```java title="Approach 2: follow the arrows (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] h = new int[n + 1];                           // buildings 1..n
        for (int i = 1; i <= n; i++) h[i] = read(in);

        int[] taller = new int[n + 1];                      // the first taller building on the right, or n + 1
        for (int i = n; i >= 1; i--) {
            int j = i + 1;
            while (j <= n && h[j] <= h[i]) j = taller[j];
            taller[i] = j;
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(follow(taller, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** Follows the arrows from a and counts the buildings up to b. */
    static int follow(int[] taller, int a, int b) {
        int visible = 0;
        for (int i = a; i <= b; i = taller[i]) visible++;
        return visible;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + total of all answers)**, and that is **O(n · q)** in the worst case.

- The arrows cost O(n) in total. A building that was skipped by i lies between i and `taller[i]`, and no later building looks at it again.
- A question costs one step per visible building. With rising heights, all buildings in the range are visible, so one question can take 10^5 steps.

#### Space complexity

**O(n)** for the arrows.

#### The bridge to the next approach

> "The bad case is a long way with many arrows, and I follow the same arrows in many questions. For a fixed start, 'is it still at most b' is true for the first arrows and false for all later ones. So I don't have to look at each arrow. If I knew where 1000 arrows lead, I could skip them in one step."

### Approach 3: Jump over many arrows at once

#### What I say out loud

> "For each building I store where 1, 2, 4, 8, … arrows lead. For a question I try the largest jump first. If it doesn't pass b, I take it and add its number of arrows to the count. Then I try half of it, and so on."

#### Intuition

This is called **binary lifting**, and [[cses-company-queries-i|Company Queries I]] teaches it. The table is quick to fill: 4 arrows are 2 arrows and then 2 more.

```text
building           1   2   3   4   5   6   7   8
after 1 arrow      2   6   4   6   6   8   8   8
after 2 arrows     6   8   6   8   8   8   8   8
after 4 arrows     8   8   8   8   8   8   8   8
```

The end of the street, 8, leads to itself. So "too many arrows" gives 8 as well, which is larger than every b.

#### Algorithm

1. Fill row 0 of `far` with the arrows from Approach 2, and set `far[r][n + 1] = n + 1` in each row.
2. Fill row r with `far[r][i] = far[r - 1][far[r - 1][i]]`.
3. For a question, start with i = a and `visible = 1`.
4. For r from the largest row down to 0: if `far[r][i]` is at most b, go there and add 2^r to `visible`.

#### Why it is correct

Let t be the number of arrows from a that stay inside the range. The answer is t + 1, because building a itself counts. Building numbers grow along the way, so a jump of 2^r arrows is allowed exactly if at most t arrows are used in total.

The loop goes from large powers of two to small ones, and takes each power that still fits. That builds the number t from its binary digits. The largest row is big enough, since 2^rows > n, and no way has more than n arrows.

#### Dry run

| Question | 4 arrows | 2 arrows | 1 arrow | `visible` |
|---|---|---|---|---|
| `1 7` | 1 → 8, no | 1 → 6, yes, +2 | 6 → 8, no | 1 + 2 = 3 |
| `3 5` | 3 → 8, no | 3 → 6, no | 3 → 4, yes, +1 | 1 + 1 = 2 |
| `2 5` | 2 → 8, no | 2 → 8, no | 2 → 6, no | 1 |
| `7 7` | 7 → 8, no | 7 → 8, no | 7 → 8, no | 1 |

The output is `3 2 1 1`.

#### Java code

```java title="Approach 3: jump over many arrows at once"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] h = new int[n + 1];                           // buildings 1..n
        for (int i = 1; i <= n; i++) h[i] = read(in);

        int rows = 1;
        while (1 << rows <= n) rows++;                      // no way has more than n arrows
        int[][] far = new int[rows][n + 2];                 // far[r][i] = the building after 2^r arrows from i
        for (int r = 0; r < rows; r++) far[r][n + 1] = n + 1;   // the end of the street leads to itself
        for (int i = n; i >= 1; i--) {
            int j = i + 1;
            while (j <= n && h[j] <= h[i]) j = far[0][j];
            far[0][i] = j;
        }
        for (int r = 1; r < rows; r++) {
            for (int i = 1; i <= n; i++) far[r][i] = far[r - 1][far[r - 1][i]];
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int i = read(in), b = read(in), visible = 1;    // building a itself
            for (int r = rows - 1; r >= 0; r--) {
                if (far[r][i] <= b) {                       // 2^r more arrows stay inside the range
                    i = far[r][i];
                    visible += 1 << r;
                }
            }
            out.append(visible).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) log n).** For n = 100,000 there are 17 rows. So the table takes 1.7 · 10^6 steps, and all questions together take 200,000 · 17 = 3.4 · 10^6 steps.

#### Space complexity

**O(n log n)**: 17 · 100,002 `int` values, about 6.8 MB.

#### The bridge to the next approach

> "This is fast enough. Is the table needed? It holds the ways from all starts at once. If I read the questions first, I can handle them start by start. Then I need only one way at a time. And going from start i + 1 to start i, the way changes only at its front. If the way lies in an array, finding b in it is one binary search."

### Approach 4: The stack is the view (recommended)

#### What I say out loud

> "I go through the starts from right to left. The stack holds exactly the buildings I see from the current start to the end of the street. The new building hides all smaller or equal ones directly behind it, so I pop them and push the new one. For a question from i to b, I count the stack entries that are at most b with a binary search."

#### Intuition

The rows of the hand example are the stack. The farthest building is at the bottom, and the current start is on top.

```text
        bottom ... top      what happened
i = 7   7
i = 6   6                   6 hides 7 (height 1 <= 6)
i = 5   6 5
i = 4   6 4                 4 hides 5 (height 4 <= 5)
i = 3   6 4 3
i = 2   6 2                 2 hides 3 and 4 (heights 3 and 5 <= 5)
i = 1   6 2 1
```

Notice that building 6 is pushed once and then belongs to five more rows without any work. This is a [[a5-monotonic-stack|monotonic stack]]: from top to bottom, the heights rise strictly and the numbers rise too.

Now a question is a cut through the stack. For `3 5`:

```text
index      0     1     2
stack     [6]   [4]   [3]        size = 3
<= 5?      no    yes   yes
                 ^ low = 1       answer = size - low = 3 - 1 = 2
```

The entries "no" are all at the bottom, since the numbers fall from bottom to top. So the binary search for the first "yes" works, as in the lesson [[a3-lower-upper-bounds|Lower and upper bounds]].

#### Algorithm

1. Read the heights and all questions. Put the questions into chains, one chain per start.
2. For i from n down to 1:
   - While the building on top of the stack is not taller than building i, pop it.
   - Push i.
   - For each question with a = i, find the lowest index `low` whose entry is at most b. Store `size - low` as the answer.
3. Print all answers in the order of the input.

#### Why it is correct

**Invariant:** after building i is pushed, the stack holds exactly the buildings that are visible from i to the end of the street.

- **Building i** is the first one, so it is visible.
- **A building behind i** is visible now exactly if it was visible from i + 1 and is taller than i. The stack held those that were visible from i + 1.
- **Stopping early is allowed:** the heights rise from top to bottom. So once a building is taller than i, all entries below it are taller too.

**The end b:** whether a building is visible depends only on the buildings before it. So for the range i..b, the visible buildings are the stack entries with a number of at most b. No other building can become visible because the street is shorter.

**The count:** these entries are a block at the top of the stack, from `low` to `size - 1`. That is `size - low` entries. The top is i, and i ≤ b, so the block is never empty.

**The 20-second version to say to the interviewer:**

> "Going from right to left, my stack is the list of buildings that I see from the current start. A new building removes all smaller or equal ones from the top. The end b doesn't change who hides whom, it only cuts the list. The building numbers on the stack are sorted, so I find the cut with a binary search, and the answer is the number of entries above it."

#### Dry run

| i | Height | Stack after the push | Questions with this start |
|---|---|---|---|
| 7 | 1 | `7` | `7 7`: size 1, low 0, answer 1 |
| 6 | 6 | `6` | |
| 5 | 4 | `6 5` | |
| 4 | 5 | `6 4` | |
| 3 | 3 | `6 4 3` | `3 5`: size 3, low 1, answer 2 |
| 2 | 5 | `6 2` | `2 5`: size 2, low 1, answer 1 |
| 1 | 2 | `6 2 1` | `1 7`: size 3, low 0, answer 3 |

The answers were found in the order 1, 2, 1, 3. They are stored under their question numbers, so the program prints `3 2 1 1`.

#### Java code

```java title="Approach 4: the stack is the view (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] h = new int[n + 1];                           // buildings 1..n
        for (int i = 1; i <= n; i++) h[i] = read(in);
        int[] end = new int[q], first = new int[n + 1], later = new int[q];
        for (int k = 0; k < q; k++) {
            int a = read(in);
            end[k] = read(in);
            later[k] = first[a];                            // chain of the queries with the same start
            first[a] = k + 1;                               // query number + 1, so 0 means "no more"
        }

        int[] stack = new int[n];                           // what I see from i to the end of the street
        int size = 0;
        int[] answer = new int[q];
        for (int i = n; i >= 1; i--) {
            while (size > 0 && h[stack[size - 1]] <= h[i]) size--;  // hidden behind building i
            stack[size++] = i;
            for (int k = first[i] - 1; k >= 0; k = later[k] - 1) {
                answer[k] = size - firstInside(stack, size, end[k]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (int value : answer) out.append(value).append('\n');
        System.out.print(out);
    }

    /** The lowest index whose building is at most b. The numbers fall from the bottom to the top. */
    static int firstInside(int[] stack, int size, int b) {
        int low = 0, high = size - 1;                       // the top is a, which is at most b
        while (low < high) {
            int mid = (low + high) / 2;
            if (stack[mid] <= b) high = mid;
            else low = mid + 1;
        }
        return low;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** Each building is pushed once and popped at most once, so the stack takes at most 2n steps in total. A question takes one binary search in at most 100,000 entries, at most 17 halvings. All questions together take about 3.4 · 10^6 steps.

On my laptop, the whole program took about 0.1 seconds for n = 100,000 and q = 200,000, with random, rising and falling heights. This includes the start of Java. These are times of one laptop. Approach 3 took about the same time there.

#### Space complexity

**O(n + q)**: one stack, and three arrays for the questions and their answers.

#### The bridge to the alternative

> "All of this relies on heights that never change. If one building grows, many arrows can change at once, and the stack must be built again. For that case I want a structure in which one building touches only a few stored numbers."

### Alternative: Segment tree that counts visible buildings

#### What I say out loud

> "I build a segment tree, a binary tree over blocks of buildings. Each node stores its tallest building. A node also stores how many buildings of its right half are visible behind its left half. With this, I can count what is visible in a block behind a wall of any height, on one way down the tree."

#### Intuition

[[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] explains the segment tree itself. The new part is the question "how many buildings of this block are taller than everything before them, if a wall of height w stands in front?". Look at the two halves of the block:

- **The wall is at least as high as the left half.** Then the left half is hidden completely, and only the right half remains, behind the same wall.
- **The wall is lower than the tallest of the left half.** Then the wall has no effect on the right half, because the left half is higher. So the right half contributes the stored number. The left half remains, behind the wall.

In both cases only one half is left to examine. So it is a single way down to a leaf.

```text
heights          2   5   3   5   4   6   1   -

tallest                      6
                     5               6
                 5       5       6       1
right part                   1
behind left          0               0
                 1       1       1       0
```

Look at the lower drawing. The root has the number 1: in the right half 4, 6, 1, only the 6 is visible behind the left half, whose tallest building has height 5. The node for the heights 2, 5, 3, 5 has the number 0, because the second 5 is hidden behind the first.

#### Algorithm

1. Fill the leaves with the heights, and unused leaves with 0. From the bottom up, compute the tallest height of each node.
2. For each inner node, store in `fromRight` the result of `count(right child, tallest of the left child)`.
3. `count(v, wall)`: go down from v. If the left half is not taller than the wall, go to the right. Otherwise add `fromRight[v]` and go to the left. At the leaf, add 1 if it is taller than the wall.
4. For a question, take the nodes that make up a..b, from left to right. Add `count(node, wall)`, and raise the wall to the tallest height of the node.

#### Why it is correct

- **`count`:** the two cases above cover everything. In the second case, a building in the right half is visible exactly if it is taller than the left half and everything before it in the right half. That is what `fromRight[v]` counts.
- **The order of building:** `fromRight[v]` needs only nodes below v, and they are finished before v.
- **The question:** when a block is counted, the wall is the largest height of all blocks before it. So each building is compared with everything before it in the range. The order from left to right matters here. The loop finds the right blocks from outside to inside, so they are kept and used in reverse order.

#### Dry run

The tree has 8 leaves, numbered 8 to 15. Node 2 covers the buildings 1 to 4, node 5 the buildings 3 and 4, and node 6 the buildings 5 and 6.

| Question | Node | Wall before | Visible in the node | Total |
|---|---|---|---|---|
| `1 7` | 2 (heights 2 5 3 5) | 0 | 2 | 2 |
| | 6 (heights 4 6) | 5 | 1 | 3 |
| | 14 (height 1) | 6 | 0 | 3 |
| `3 5` | 5 (heights 3 5) | 0 | 2 | 2 |
| | 12 (height 4) | 5 | 0 | 2 |
| `2 5` | 9 (height 5) | 0 | 1 | 1 |
| | 5 (heights 3 5) | 5 | 0 | 1 |
| | 12 (height 4) | 5 | 0 | 1 |
| `7 7` | 14 (height 1) | 0 | 1 | 1 |

The output is `3 2 1 1`.

#### Java code

```java title="Alternative: segment tree that counts visible buildings"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] max = new int[2 * leaves];                    // the tallest building in the block of a node
        int[] fromRight = new int[2 * leaves];              // visible in the right half, behind the left half
        for (int i = 0; i < n; i++) max[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) {
            max[v] = Math.max(max[2 * v], max[2 * v + 1]);
            fromRight[v] = count(max, fromRight, leaves, 2 * v + 1, max[2 * v]);
        }

        StringBuilder out = new StringBuilder();
        int[] right = new int[32];                          // blocks at the right end, found from outside to inside
        for (int k = 0; k < q; k++) {
            int l = leaves + read(in) - 1, r = leaves + read(in) - 1;
            int tallest = 0, visible = 0, size = 0;
            while (l <= r) {
                if (l % 2 == 1) {                           // the next block from the left
                    visible += count(max, fromRight, leaves, l, tallest);
                    tallest = Math.max(tallest, max[l++]);
                }
                if (r % 2 == 0) right[size++] = r--;
                l /= 2;
                r /= 2;
            }
            while (size > 0) {
                int v = right[--size];
                visible += count(max, fromRight, leaves, v, tallest);
                tallest = Math.max(tallest, max[v]);
            }
            out.append(visible).append('\n');
        }
        System.out.print(out);
    }

    /** How many buildings of node v are visible behind a building of height wall. */
    static int count(int[] max, int[] fromRight, int leaves, int v, int wall) {
        int visible = 0;
        while (v < leaves) {
            if (max[2 * v] <= wall) {
                v = 2 * v + 1;                              // the whole left half is hidden
            } else {
                visible += fromRight[v];                    // the wall is lower than the left half: no effect here
                v = 2 * v;
            }
        }
        return visible + (max[v] > wall ? 1 : 0);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log² n).** A question uses at most two nodes per level, and each of them needs one way down. That is at most about 2 · 17 · 17 ≈ 580 steps, and in most cases far fewer. Building is O(n): half of the nodes have a way of length 1 or less below them, a quarter have length 2, and so on.

If a height changes, only the nodes above its leaf must be computed again. Each one needs one way down, so a change is O(log² n).

#### Space complexity

**O(n)**: two arrays with 262,144 `int` values each, about 2.1 MB.

## 5. Comparison table

n = number of buildings, q = number of questions. No approach uses randomness. "Total of the answers" can be as large as n · q.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along the range | O(q + sum of the lengths) | O(n · q) | O(1) |
| 2. Follow the arrows | O(n + total of the answers) | O(n · q) | O(n) |
| 3. Jump over many arrows | O((n + q) log n) | O((n + q) log n) | O(n log n) |
| 4. The stack is the view | O(n + q log n) | O(n + q log n) | O(n + q) |
| Alternative: segment tree | O(n + q log² n) | O(n + q log² n) | O(n) |

The heights and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along the range | Follows the definition | Up to 2 · 10^10 steps | As a start and as a reference for tests |
| 2. Follow the arrows | Very short, answers at once | Slow if many buildings are visible | If answers are known to be small |
| 3. Jump over many arrows | Answers questions one at a time | A table with 17 rows | If the questions are not known in advance |
| 4. The stack is the view | One stack and one binary search | Needs all questions first | The answer in an interview |
| Alternative: segment tree | Heights may change | Harder to explain, more steps per question | If there are updates between the questions |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Write down the rows "what I see from each start" for a small street. The stack and the cut at b can be read off from them. If you prefer the jump table, that is a full solution too.

**Is it optimal?** In the worst case, a correct program has to read essentially all of the input, so O(n + q) is a lower bound. The binary search adds at most 17 steps per question. For these limits, there is nothing worth gaining.

**When another one is better in practice:** Approach 3 if the questions come one by one, and the segment tree if heights change.

**Where to stop:** after Approach 4, with one sentence about each of the other two.

## 7. Interview script: code it and test it

### What I say while coding

> "I store building numbers on the stack, not heights. I need the numbers for the comparison with b, and I get the height from the array."

> "The pop condition is 'smaller or equal'. An equal building is hidden, that's from the example."

> "The questions with the same start form a chain: `first[a]` leads to one question, and `later[k]` to the next. I store numbers plus one, so that 0 means the end."

> "I push first and answer afterwards. So building a is on the stack, and the search always finds something."

> "The search looks for the lowest index with a number of at most b. Everything from there to the top is visible in the range."

### Testing out loud

**A normal case, Example 1 (`4 1 2 2 3`):** the stack is `5`, then `5 4`. Building 3 removes the equal building 4: `5 3`. The question `3 4` finds low 1, so 2 − 1 = 1. With building 2 the stack is `5 3 2`, and `2 5` gives 3 − 0 = 3. Building 1 removes everything: `1`, and `1 5` gives 1. It prints `1 3 1`. Correct.

**One building, `1` with `1 1`:** size 1, low 0. It prints `1`. Correct.

**Rising heights, `1 2 3 4` with `1 4` and `2 3`:** nothing is ever removed. For the start 2 the stack is `4 3 2`, and b = 3 gives low 1, so 2. For the start 1 it is `4 3 2 1`, and the answer is 4. It prints `4 2`. Correct.

**Falling heights, `4 3 2 1` with `1 4` and `3 4`:** each building removes the one before, so the size is always 1. It prints `1 1`. Correct.

**Equal heights, `5 5 5` with `1 3` and `2 3`:** the same, since equal ones are removed. It prints `1 1`. Correct.

**The same start several times, Example 2 with `3 7`, `3 7`, `3 3`:** the stack for the start 3 is `6 4 3`. The questions get 3, 3 and 3 − 2 = 1. It prints `3 3 1`. Correct.

**The largest height twice, `1 1000000000 1000000000` with `1 3` and `2 3`:** the stack is `3`, then `2`, then `2 1`. It prints `2 1`. Correct.

**Official tests:** the site stores two tiny CSES tests for this problem, the example and one with n = 1. All programs on this page pass them. As that is very little, I also compared all programs with the definition for every range of small random streets. Approaches 3 and 4 and the alternative ran with n = 100,000 and q = 200,000 against a separate reference program too.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strictly taller, buildings before a are gone |
| Walk | 3 min | The definition and its cost |
| Rows for all starts | 7 min | What b does to a row, the next taller building |
| Choose | 5 min | Jump table or stack with binary search |
| Code | 9 min | Chains of questions, stack, search |
| Test | 5 min | Both examples, equal and rising heights |
| Challenges and follow-ups | 10 min | One question at a time, changing heights |
| Reserve | 3 min | |

**Where the time should go:** into the rows for all starts. Once you see that b only cuts a row, the rest is a data structure question.

**If you get stuck:**

1. Follow one visible building and ask for the next one. "First taller to the right" is the key phrase.
2. If counting is the problem, write the row as an array and mark the entries that are at most b.
3. If the offline order confuses you, take the jump table. It answers the questions in the given order.

## 9. Interviewer challenges

### About the view

#### Why don't you compute visible(1..b) minus visible(1..a − 1)?

**What they are testing:** whether you check that a difference of prefixes makes sense.

**How to reason:** find a building that is hidden in the prefix but visible in the range.

**What I say:** "Because the buildings before a hide some buildings of the range. In Example 2, from building 1 to 5 I see two buildings, and from 1 to 2 I also see two. The difference is 0, but the range 3 to 5 shows two. Visibility depends on the start, so it isn't a sum over places."

**Nuance:** there is a difference that works. Along the arrows, every building has a fixed distance to the end of the street. The distance of a minus the distance of the last visible building, plus one, is the answer.

#### What changes if equally tall buildings are visible too?

**What they are testing:** whether you know where the strict comparison sits in your code.

**How to reason:** a building must now be at least as tall as everything before it.

**What I say:** "Then a building hides only strictly smaller ones. I pop while the height on the stack is smaller, not smaller or equal. The arrows go to the first building that is at least as tall. Everything else stays."

**Nuance:** with this version, Example 1 gives 1, 4, 2 instead of 1, 3, 1. I ran it.

### About the implementation

#### The loop that pops is inside the loop over i. Why isn't this quadratic?

**What they are testing:** whether you can count over the whole run instead of per round.

**How to reason:** a building can be popped only if it was pushed before. How often is it pushed?

**What I say:** "Each building is pushed exactly once, so it can be popped at most once. All rounds together have at most n pops. A single round can be long, for example if a very tall building comes after many low ones, but then the stack is short afterwards."

**Nuance:** this is called amortized analysis. It is about the total, not about one round.

#### What if the questions must be answered one at a time?

**What they are testing:** whether you can separate the idea from the order of work.

**How to reason:** the stack of an old start is gone. What is still there for every start?

**What I say:** "The arrows. They don't depend on the question. With the jump table I count the arrows up to b in 17 steps. Another way: store for each building its distance to the end of the street along the arrows. The last visible building of a..b is the leftmost tallest one. A table for range maximums finds it in O(1), and the answer is the difference of the two distances plus one."

**Nuance:** I compared the second way with the definition on random small streets, and it agreed. The table is described on [[cses-static-range-minimum-queries|Static Range Minimum Queries]]; here it holds maximums with their places.

## 10. Follow-up questions the interviewer might ask

**"What if the height of a building can change between questions?"**
Use the segment tree. A change computes the nodes above one leaf again, each with one way down: O(log² n) per change and per question, O(n) space.

**"What if you stand to the right of the range and look to the left?"**
Mirror everything. Go through the ends b from left to right, keep a stack, and search for the entries that are at least a. O(n + q log n) time, O(n + q) space.

**"Print the number of the k-th visible building."**
In the stack for the start a, it is the entry at index `size - k`. Check that it exists and is at most b. With the jump table, follow k − 1 arrows. O(1) or O(log n) per question.

**"What is the total height of the visible buildings?"**
Store for each building the sum of the heights along its arrows to the end of the street. Find the last visible building p. The answer is the sum of a minus the sum of p, plus the height of p. O(log n) per question, O(n) extra space, and `long` for the sums. [[cses-increasing-array-queries|Increasing Array Queries]] works in the same way.

**"For each building, how far to the right does it hide everything?"**
Building i hides all buildings from i + 1 to `taller[i] - 1`. Subtract to get their number. O(n) for all buildings.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using one view for the whole street.** A building that is hidden from the start of the street can be visible from a.
- **Thinking that b changes who is visible.** It only removes buildings at the end of the list.
- **Treating the arrows as fast.** Approach 2 needs one step per visible building. With rising heights that is the whole range.
- **Storing the view of every start.** With rising heights these lists have about n²/2 entries, which is 5 · 10^9 for n = 100,000.

### Implementation mistakes

> [!MISTAKE] Popping only strictly smaller buildings
> With `<` instead of `<=`, equal buildings count as visible. Example 1 gives `1 4 2` instead of `1 3 1`, and Example 2 gives `4 2 2 1` instead of `3 2 1 1` (verified).

- **Taking the stack size as the answer.** This ignores b. Example 2 gives `3 3 2 1` (verified).
- **`stack[mid] < b` in the search.** Example 1 gives `1 2 1` instead of `1 3 1` (verified): a visible building exactly at b is lost.
- **Printing while answering.** The questions are handled from the last start to the first. Example 2 would print `1 2 1 3` (verified).
- **Forgetting that the end leads to itself in the jump table.** Without this loop, the entries for n + 1 are 0, which counts as "at most b". Example 2 gives `8 8 8 8` (verified).
- **Trying the small jumps first.** Example 2 gives `2 2 1 1` (verified). After a small jump, the large one may no longer fit, and nobody tries the small one again.

## 12. Pattern recognition

**The pattern:** for a fixed left end, the interesting elements form a chain of "next larger" jumps. Going through the left ends from right to left, a stack holds this chain, and the right end is a cut that a binary search finds.

**Signals in the problem statement:**

- "Taller than all before it", or a running maximum that changes.
- Many ranges on an array that never changes.
- The right end only shortens the answer list.
- All questions are given in advance.

**Related problems in this list:**

- [[cses-increasing-array-queries|Increasing Array Queries]]: the same stack, with a sum of costs instead of a count.
- [[nc-daily-temperatures|Daily Temperatures]]: one jump to the next larger value.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the mirrored jump, with a stack from left to right.
- [[cses-company-queries-i|Company Queries I]]: many jumps in a tree at once.
- [[cses-distinct-values-queries|Distinct Values Queries]]: another count that is answered in the order of one end.

**Takeaway:** write down the complete answer list for each left end. If neighbouring lists differ only at the front, one stack can hold them all.

## 13. 60-second revision card

**Key insight:** after a visible building, the next visible one is the first taller one to the right. The end b only cuts the list.

**Invariant:** after building i is pushed, the stack holds exactly the buildings visible from i to the end of the street, farthest at the bottom.

**Complexity:** O(n + q log n) time, O(n + q) space.

**Code skeleton:**

```java title="Visible Buildings Queries with a stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), size = 0;
        int[] h = new int[n + 1], first = new int[n + 1], stack = new int[n];
        int[] end = new int[q], later = new int[q], answer = new int[q];
        for (int i = 1; i <= n; i++) h[i] = read(in);
        for (int k = 0; k < q; k++) {
            int a = read(in);
            end[k] = read(in);
            later[k] = first[a];
            first[a] = k + 1;
        }
        for (int i = n; i >= 1; i--) {
            while (size > 0 && h[stack[size - 1]] <= h[i]) size--;
            stack[size++] = i;
            for (int k = first[i] - 1; k >= 0; k = later[k] - 1) {
                int low = 0, high = size - 1;
                while (low < high) {
                    int mid = (low + high) / 2;
                    if (stack[mid] <= end[k]) high = mid;
                    else low = mid + 1;
                }
                answer[k] = size - low;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int value : answer) out.append(value).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Pop equal heights too.
- Count only the entries with a number of at most b.
- Store the answers and print them in the order of the input.
- One jump per visible building is too slow for rising heights.

**What to say in one breath:** "I go through the starts from right to left. The stack holds what I see from the current start: a new building removes all smaller or equal ones and goes on top. For a question I cut the stack at b with a binary search and count what is above the cut. Each building is pushed and popped at most once, so it's O(n + q log n)."
