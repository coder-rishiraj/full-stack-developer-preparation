---
problemId: cses-mountain-range
title: Mountain Range
source: cses
sourceUrl: https://cses.fi/problemset/task/3314
difficulty: medium
patterns: [dp, monotonic-stack, segment-tree, memoization]
relatedLessons: [a11-1d-dp, a11-memoization, a5-monotonic-stack, a5-next-greater-smaller, a12-segment-trees]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n mountains in a row, and you know the height of each one. You start with a hang glider on a mountain of your choice. From a mountain a you can glide to a mountain b, to the left or to the right, if a is taller than b and also taller than every mountain between them. From b you can go on in the same way. Print the largest number of mountains that one route can visit. The start counts too.

**Example 1** (the CSES example)

- Input: `10` and `20 15 17 35 25 40 12 19 13 12`
- Output: `5`
- Why: the route 40 → 35 → 20 → 17 → 15 visits five mountains. For example, 40 → 35 flies over the 25, which is lower than 40.

**Example 2** (an extra example)

- Input: `6` and `3 1 2 5 2 4`
- Output: `4`
- Why: the route 5 → 3 → 2 → 1 visits four mountains. From 3 you fly over the 1 to reach the 2, and then go back to the 1.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ h_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow solution is not hard. The interesting part is to make it fast for a row that keeps rising.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the six mountains of Example 2. Write all possible glides from the 5 and from the 3.
3. Find out what happens with two mountains of the same height.
4. Say a first solution. Count its glides for the heights 1, 2, 3, …, n.
5. Write a solution that can handle 200,000 mountains, and test it with equal heights.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Every glide goes down. So if you know the best route from each lower mountain, what is the best route from this one? And what stops you when you look to the left and to the right?

> [!HINT] Hint 2: the kind of tool you need
> All mountains you can reach from one mountain form one block without gaps. It ends at the nearest mountain on each side that is at least as tall. You need the largest route value in this block. A stack finds such ends quickly.

> [!HINT] Hint 3: almost the whole plan
> Go through the row and keep a stack in which the heights fall from bottom to top. With each entry, keep the best route value among the lower mountains it can reach. When a taller mountain arrives, remove the lower entries: each one gets the value 1 plus the best below it, on either side. The last such value is what the new mountain has below it. Entries of the same height share one place.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 5 and Example 2 gives 4
- [ ] `4 4 4` gives 1
- [ ] `3 1 3 2 1` gives 3, not 4
- [ ] The heights 1 to 200,000 in rising order give 200000 within a second
- [ ] I can explain why equal heights need their own rule

## 3. Interview script: understand the problem (≈4 min)

**Me:** I glide from mountain to mountain and want a long route. A glide may skip mountains, as long as my start is taller than all of them. May I change the direction during the route?

**Interviewer:** Yes. Each glide may go left or right.

**Me:** Let me draw a small row and list the glides.

```text
height
  5             #
  4             #     #
  3    #        #     #
  2    #     #  #  #  #
  1    #  #  #  #  #  #
index  0  1  2  3  4  5        heights 3 1 2 5 2 4

from 3 (index 0):   to index 1 and 2      then the 5 is in the way
from 2 (index 2):   to index 1
from 5 (index 3):   to all others
from 4 (index 5):   to index 4            then the 5 is in the way
```

**Me:** The 5 can reach everything. If I always glide to the tallest mountain I can reach, I get 5 → 4 → 2 and I'm stuck after three. But 5 → 3 → 2 → 1 has four. So this simple rule fails, and I have to compare.

**Interviewer:** Right. What about equal heights?

**Me:** "Taller than" means strictly taller, I think. So I can't glide from a 4 to another 4. Can I at least fly over it to something lower behind it?

**Interviewer:** No. You must be taller than all mountains between, too.

**Me:** So an equal mountain blocks me completely, like a taller one. Then a route has strictly falling heights, and I never come back to a mountain.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | One mountain may reach all others. So there can be 2 · 10^10 possible glides, too many to look at one by one. O(n) or O(n log n) is needed. |
| 1 ≤ h_i ≤ 10^9 | Heights fit in an `int`, but they are too large for an array index. |
| Taller than b and all between | What I can reach is one block around my mountain. This is the key to a fast solution. |
| Time limit 1 s | I also need fast input for 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The direction may change | The mountains on both sides count for each mountain. |
| Equal heights block | The comparison must be strict everywhere, and ties need a test. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A route with only the start is allowed | For n = 1 no glide exists, so the answer must be 1. |
| Only the number is printed | The route itself is a possible follow-up. |

### Edge cases I will keep in mind

- One mountain: `7`, answer 1.
- All equal: `4 4 4`, answer 1.
- Always rising or always falling: `1 2 3 4 5` and `5 4 3 2 1`, answer 5.
- Two equal tallest mountains, with different things around them: `3 1 3 2 1`, answer 3.
- Equal mountains with a valley between them: `2 1 2`, answer 2.
- Height 10^9: `1 1000000000 1`, answer 2.
- The largest input: 200,000 rising or falling heights, answer 200,000.

## 4. Think out loud: from first idea to best solution

> "I first try all routes. A mountain is asked again and again, so I store one number per mountain. That gives at most n² glides. Then I use that all mountains I can reach form one block: the largest number in a block can be found with a tree over the row. In the end I see that the blocks lie inside each other, so a stack can carry the largest number along, and I need no tree and no sorting."

The words "state" and "memoization" are explained on the page [[cses-dice-combinations|Dice Combinations]]. In short: a **state** is what I need to know to answer a smaller question. Here it is one mountain: how many mountains can I visit if I start there? I call this number the **route value** of the mountain.

### Approach 1: Try every route (too slow)

#### What I say out loud

> "From a mountain, I walk to the left as long as the mountains are lower, and each of them is a possible next stop. Then the same to the right. For each stop I ask the same question. The best answer plus 1 is mine. I try every mountain as the start."

#### Intuition

These are all glides of the row `3 1 2 5 2 4`. Each arrow goes down, so there is no circle.

```mermaid title="All glides for the heights 3 1 2 5 2 4"
flowchart TD
    F["5 at index 3: value 4"] --> A["3 at index 0: value 3"]
    F --> E["4 at index 5: value 2"]
    F --> C["2 at index 2: value 2"]
    F --> B["1 at index 1: value 1"]
    F --> D["2 at index 4: value 1"]
    A --> C
    A --> B
    C --> B
    E --> D
```

Notice the box for the 1: three arrows lead to it. Without a memory, it is asked again for each path that arrives there. The longest path, 5 → 3 → 2 → 1, is the answer.

#### Algorithm

1. `glide(a)`: go left from a, step by step, while the mountains are lower than a. For each one, ask `glide(b)`.
2. Do the same to the right.
3. Return 1 plus the largest answer, or 1 if there was no lower neighbour.
4. The result is the largest `glide(a)` over all a.

#### Why it is correct

The walk stops at the first mountain that is not lower. Everything before it is lower than a, and so is everything between. So these are legal glides. Behind the stop, no glide is possible, because the blocking mountain is in between. So the loops find exactly the legal glides. A route from a is a alone, or a glide to b followed by a route from b. The method tries all of them. It ends because the height falls with each call.

#### Dry run

The heights `3 1 2 5 2 4`. The table shows the calls from the main loop.

| Start | Glides in the order of the code, with their values | Returns | `best` |
|---|---|---|---|
| index 0, height 3 | right: 1 → 1, 2 → 2 | 3 | 3 |
| index 1, height 1 | none | 1 | 3 |
| index 2, height 2 | left: 1 → 1 | 2 | 3 |
| index 3, height 5 | left: 2 → 2, 1 → 1, 3 → 3; right: 2 → 1, 4 → 2 | 4 | 4 |
| index 4, height 2 | none | 1 | 4 |
| index 5, height 4 | left: 2 → 1 | 2 | 4 |

In the second column, the first number is the height of the next mountain and the second its value. The program prints `4` after 21 calls, 11 of them for the start with height 5.

#### Java code

```java title="Approach 1: try every route (only for small rows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] h = new int[n];
        for (int i = 0; i < n; i++) h[i] = Integer.parseInt(st.nextToken());

        int best = 0;
        for (int start = 0; start < n; start++) best = Math.max(best, glide(h, start));
        System.out.println(best);
    }

    /** The most mountains on a route that starts at a (a itself is counted). */
    static int glide(int[] h, int a) {
        int next = 0;                                       // best route after the first glide
        for (int b = a - 1; b >= 0 && h[b] < h[a]; b--) next = Math.max(next, glide(h, b));
        for (int b = a + 1; b < h.length && h[b] < h[a]; b++) next = Math.max(next, glide(h, b));
        return 1 + next;
    }
}
```

#### Time complexity

**Exponential in the worst case.** For rising heights 1, 2, …, n, every selection of mountains is a route from the tallest one in it. I counted 1,023 calls for n = 10 and 33,554,431 for n = 25, which is 2^n − 1. The limit is 200,000.

#### Space complexity

**O(n)** for the call stack in the worst case, when the heights fall or rise all the time.

#### The bridge to the next approach

> "The 1 was asked by three different mountains, and the answer was 1 each time. The route value of a mountain doesn't depend on how I got there. So I store it."

### Approach 2: Remember each mountain (too slow)

#### What I say out loud

> "I add an array with one place per mountain. A route value is at least 1, so 0 can mean 'not known yet'."

#### Intuition

This is **[[a11-memoization|memoization]]**. Each mountain walks over its block only once. The problem is that the blocks can be large:

```text
heights 1 2 3 4 5 6           block of each mountain

1                             nothing
2                             1
3                             1 2
4                             1 2 3
5                             1 2 3 4
6                             1 2 3 4 5         1+2+3+4+5 = 15 glides
```

Notice that each block contains the block before it. The same mountains are looked at over and over.

#### Algorithm

1. If the value of a is stored, return it.
2. Otherwise walk left and right as before, and ask for the value of each reachable mountain.
3. Store 1 plus the largest answer and return it.

#### Why it is correct

It is the calculation of Approach 1. The value depends only on the mountain, because all glides from it are the same whatever happened before. No mountain on the earlier route can come again, since the heights fall. So a stored value is always the right one.

#### Dry run

The heights `3 1 2 5 2 4`. These are the values in the order in which they are stored.

| Order | Mountain | Reads | Value | Array after |
|---|---|---|---|---|
| 1 | index 1, height 1 | nothing | 1 | `0 1 0 0 0 0` |
| 2 | index 2, height 2 | 1 | 2 | `0 1 2 0 0 0` |
| 3 | index 0, height 3 | 1, 2 | 3 | `3 1 2 0 0 0` |
| 4 | index 4, height 2 | nothing | 1 | `3 1 2 0 1 0` |
| 5 | index 5, height 4 | 1 | 2 | `3 1 2 0 1 2` |
| 6 | index 3, height 5 | 2, 1, 3, 1, 2 | 4 | `3 1 2 4 1 2` |

There are 15 calls instead of 21, one for each of the 9 glides and one for each of the 6 starts. It prints `4`.

#### Java code

```java title="Approach 2: remember each mountain (only for small rows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] h = new int[n];
        for (int i = 0; i < n; i++) h[i] = Integer.parseInt(st.nextToken());

        int[] memo = new int[n];                            // 0 = not worked out yet
        int best = 0;
        for (int start = 0; start < n; start++) best = Math.max(best, remember(h, start, memo));
        System.out.println(best);
    }

    /** The most mountains on a route that starts at a. Works out each mountain once. */
    static int remember(int[] h, int a, int[] memo) {
        if (memo[a] != 0) return memo[a];                   // asked before
        int next = 0;
        for (int b = a - 1; b >= 0 && h[b] < h[a]; b--) next = Math.max(next, remember(h, b, memo));
        for (int b = a + 1; b < h.length && h[b] < h[a]; b++) next = Math.max(next, remember(h, b, memo));
        memo[a] = 1 + next;
        return memo[a];
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Each possible glide is looked at once. For rising heights there are n · (n − 1) / 2 of them: I counted 49,995,000 for n = 10,000. For n = 200,000 it would be 2 · 10^10, minutes instead of one second. For random heights it is much better: I counted 4.4 million glides for 200,000 random heights. But the worst case counts.

#### Space complexity

**O(n)** for the array and O(n) for the call stack. For falling heights, the first call goes from mountain to mountain down to the last one. I tried it with JDK 17 and default settings on my computer: 10,000 falling heights worked, and 20,000 ended with a `StackOverflowError`. The exact limit depends on the JVM and its settings.

#### The bridge to the next approach

> "For each mountain I look at a whole block and only want one number from it: the largest value. Two things would help. First, find the ends of the block without walking. Second, get the largest value of a block without looking at each member. For the second one there is a known tool, a segment tree. The values must be there before I ask, so I handle the mountains from low to high."

### Approach 3: From low to high, with a tree for the largest value

#### What I say out loud

> "For each mountain I find the nearest mountain on each side that is at least as tall. Between these two is my block. Then I sort the mountains by height and go from the lowest to the tallest. Everything in my block is lower, so its values are ready. A segment tree gives me the largest one."

#### Intuition

The ends of the blocks come from a **monotonic stack**: a stack in which the heights never rise from bottom to top. The page [[cses-nearest-smaller-values|Nearest Smaller Values]] explains it. In short: a new mountain removes all lower ones from the stack, since they can't block anyone further on. The one that remains on top is the nearest mountain that is at least as tall.

A **[[a12-segment-trees|segment tree]]** stores the largest value for blocks of 1, 2, 4, … places. A question about any block is put together from a few stored ones.

```text
index            0    1    2    3    4    5
height           3    1    2    5    2    4
left blocker     -    0    0    -    3    3        "-" = the end of the row
right blocker    3    2    3    -    5    -

order          values written so far              block        new value
1 at index 1   .    .    .    .    .    .         empty        1
2 at index 2   .    1    .    .    .    .         1..1         1 + 1 = 2
2 at index 4   .    1    2    .    .    .         empty        1
3 at index 0   .    1    2    .    1    .         1..2         1 + 2 = 3
4 at index 5   3    1    2    .    1    .         4..4         1 + 1 = 2
5 at index 3   3    1    2    .    1    2         0..5         1 + 3 = 4
```

Notice the last line: the 5 asks for the whole row. Its own place is still empty, so it does not disturb the question.

#### Algorithm

1. Go from left to right with a stack to find `left[i]`, and from right to left to find `right[i]`. Remove from the stack only what is **strictly lower**.
2. Sort the mountains by height. I pack height and position into one `long`, so that I can sort plain numbers.
3. For each mountain from low to high: ask the tree for the largest value between the blockers, add 1, and write the result into the tree.
4. Print the largest value of all.

#### Why it is correct

- **The block is right.** Between the blockers all other mountains are lower than i, so i can reach each of them. At a blocker and behind it, nothing can be reached.
- **The values are ready.** All others in the block are strictly lower, so they came earlier in the order.
- **Ties do no harm.** Two mountains of the same height are never in each other's block, because each one is a blocker for the other, or something between them is. So their order does not matter.
- **Places without a value hold 0.** So an empty block gives 0, and the mountain gets the value 1.

#### Dry run

The heights `3 1 2 5 2 4`.

| Mountain | Blockers | Largest value in the block | Its value | Values by index after |
|---|---|---|---|---|
| index 1, height 1 | 0 and 2 | 0 | 1 | `. 1 . . . .` |
| index 2, height 2 | 0 and 3 | 1 | 2 | `. 1 2 . . .` |
| index 4, height 2 | 3 and 5 | 0 | 1 | `. 1 2 . 1 .` |
| index 0, height 3 | −1 and 3 | 2 | 3 | `3 1 2 . 1 .` |
| index 5, height 4 | 3 and 6 | 1 | 2 | `3 1 2 . 1 2` |
| index 3, height 5 | −1 and 6 | 3 | 4 | `3 1 2 4 1 2` |

It prints `4`.

#### Java code

```java title="Approach 3: from low to high, with a tree for the largest value"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] h = new int[n];
        for (int i = 0; i < n; i++) h[i] = Integer.parseInt(st.nextToken());

        int[] left = new int[n], right = new int[n];        // nearest blocking mountains
        int[] stack = new int[n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && h[stack[size - 1]] < h[i]) size--;
            left[i] = size == 0 ? -1 : stack[size - 1];
            stack[size++] = i;
        }
        size = 0;
        for (int i = n - 1; i >= 0; i--) {
            while (size > 0 && h[stack[size - 1]] < h[i]) size--;
            right[i] = size == 0 ? n : stack[size - 1];
            stack[size++] = i;
        }

        long[] order = new long[n];                         // height first, then position
        for (int i = 0; i < n; i++) order[i] = ((long) h[i] << 20) | i;
        Arrays.sort(order);

        int[] tree = new int[2 * n];                        // maximum of route values over ranges
        for (long key : order) {                            // from the lowest mountain up
            int i = (int) (key & ((1 << 20) - 1));
            int route = 1 + highest(tree, n, left[i] + 1, right[i]);
            for (int p = i + n; p > 0; p /= 2) tree[p] = Math.max(tree[p], route);
        }
        System.out.println(highest(tree, n, 0, n));
    }

    /** The largest value at the positions from, ..., to - 1. */
    static int highest(int[] tree, int n, int from, int to) {
        int best = 0;
        for (int a = from + n, b = to + n; a < b; a /= 2, b /= 2) {
            if (a % 2 == 1) best = Math.max(best, tree[a++]);
            if (b % 2 == 1) best = Math.max(best, tree[--b]);
        }
        return best;
    }
}
```

#### Time complexity

**O(n log n).** Each mountain is pushed once and removed at most once per direction, so the blockers cost O(n). Sorting n `long` values costs O(n log n). Each question and each update of the tree takes at most about 2 · log₂ n steps, roughly 36 for n = 200,000. That is about 10^7 steps in total, far below the limit.

#### Space complexity

**O(n)**: two arrays for the blockers, one stack, n `long` values and a tree with 2n places. For n = 200,000 that is about 6 MB.

#### The bridge to the next approach

> "The tree can answer questions about any block. But my blocks are special. Two of them never overlap halfway: one lies inside the other, or they are separate. And the stack already removes the mountains exactly when their block is complete. So maybe the stack can carry the largest value along. Then I need no tree and no sorting."

### Approach 4: One stack that carries the best value (recommended)

#### What I say out loud

> "Each stack entry has a height and a number `below`: the best route value among the lower mountains it can reach so far. When a taller mountain x arrives, I remove the lower entries. A removed entry is complete: its value is 1 plus the larger of its `below` and the value removed right before it, which stood on its right side. The last value removed is the best of all, and it is what x has on its left. If the top has the same height as x, they share one entry."

#### Intuition

Look at the moment when the 5 arrives in the row `3 1 2 5 2 4`.

```text
stack before              5 arrives                        stack after

2 | below 1      remove 2:  1 + max(1, 0) = 2
3 | below 0      remove 3:  1 + max(0, 2) = 3              5 | below 3
-----------                         ^                      -----------
bottom                              the 2 stood to the right of the 3
```

Notice how the value travels down the stack. The 3 learns about its right side only now: the best route there has the value 2. After that, the 3 is complete, because the 5 blocks its view.

Why is one number enough for all removed mountains? Each removed mountain is taller than the one removed before it and can reach it. So its value is larger. The last one has the best value of all.

**Equal heights.** Take `3 1 3 2 1`. The second 3 can't reach the first one. But a taller mountain that comes later can reach both, and needs only the better value. So the two share an entry, and `below` is the best over the valleys of both:

```text
row 3 1 3 2 1

after 3 1        3 | below 0      1 | below 0
second 3         remove 1: value 1.  top has height 3 too: below = max(0, 1)
                 3 | below 1
after 2 1        3 | below 1      2 | below 0      1 | below 0
```

#### Algorithm

1. For each height x from left to right, start with `route = 0`.
2. While the top of the stack is lower than x: remove it and set `route = 1 + max(below, route)`.
3. If the top has the height x: set its `below` to the larger of `below` and `route`. Otherwise push x with `below = route`.
4. At the end, remove all remaining entries in the same way. The last `route` is the answer.

#### Why it is correct

**Invariant:** the heights in the stack fall strictly from bottom to top. Each entry stands for the mountains of one height that are not separated by a taller one. Its `below` is the largest route value among the lower mountains that at least one of them can reach and that have been removed already.

- **When an entry is removed, it is complete.** The new x is taller, so nothing behind x can be reached. What the entry can still reach on its right side are the entries that were above it, removed in this same round. The best value of those is `route`.
- **`route` really is the best of them.** Each removed entry is taller than the one before and sees it, so `route` grows with every step.
- **The new `below` is right.** x can reach all mountains between its left blocker and itself. These are the ones that were removed in this round and those that were removed earlier by them. The later-removed ones have the larger values, so `route` is the best.
- **The answer:** at the end, the bottom entry has the largest height. It is removed last, and its value is larger than all others.

**The 30-second version to say to the interviewer:**

> "From a mountain I can reach one block, up to the nearest mountain on each side that's at least as tall. Its route value is 1 plus the best value in the block. I keep a stack of falling heights, each with the best value below it. A taller mountain removes the lower ones, and each removed value is passed on to the next. Equal heights share one entry, because they block each other but look the same from above. Every mountain goes in and out at most once, so it's O(n)."

#### Dry run

The heights `3 1 2 5 2 4`. A stack entry is written as height/below, with the bottom on the left.

| x | Removed, with its value | `route` | Stack after |
|---|---|---|---|
| 3 | none | 0 | `3/0` |
| 1 | none | 0 | `3/0 1/0` |
| 2 | 1: 1 + max(0, 0) = 1 | 1 | `3/0 2/1` |
| 5 | 2: 1 + max(1, 0) = 2, then 3: 1 + max(0, 2) = 3 | 3 | `5/3` |
| 2 | none | 0 | `5/3 2/0` |
| 4 | 2: 1 + max(0, 0) = 1 | 1 | `5/3 4/1` |
| end | 4: 1 + max(1, 0) = 2, then 5: 1 + max(3, 2) = 4 | 4 | empty |

It prints `4`. The last line shows both sides of the 5: the value 3 from the left and the value 2 from the right.

#### Java code

```java title="Approach 4: one stack that carries the best value (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] h = new int[n];
        for (int i = 0; i < n; i++) h[i] = Integer.parseInt(st.nextToken());

        int[] height = new int[n];                          // stack: heights fall from bottom to top
        int[] below = new int[n];                           // best route among the lower mountains it reaches
        int size = 0;
        for (int x : h) {
            int route = 0;                                  // best route among the mountains removed now
            while (size > 0 && height[size - 1] < x) {
                size--;
                route = 1 + Math.max(below[size], route);
            }
            if (size > 0 && height[size - 1] == x) {
                below[size - 1] = Math.max(below[size - 1], route);     // same height: one shared entry
            } else {
                height[size] = x;
                below[size] = route;
                size++;
            }
        }
        int route = 0;
        while (size > 0) {                                  // nothing comes any more: remove the rest
            size--;
            route = 1 + Math.max(below[size], route);
        }
        System.out.println(route);
    }
}
```

#### Time complexity

**O(n).** Each mountain is pushed at most once and removed at most once. So the inner loops together make at most n steps, although a single mountain can remove many entries. Reading the input takes longer than the calculation. Every correct algorithm must read all heights, because a single one can change the answer. So there is an Ω(n) lower bound, and this is optimal up to a constant factor.

#### Space complexity

**O(n)**: two `int` arrays for the stack and one for the heights, together about 2.4 MB. The heights could be handled while reading, without the array `h`. For falling heights, the stack itself still holds all n of them.

## 5. Comparison table

n = the number of mountains. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | exponential | exponential, 2^n − 1 calls | O(n) call stack |
| 2. Remember each mountain | O(n²) | O(n²) | O(n), calls up to n deep |
| 3. Low to high with a tree | O(n log n) | O(n log n) | O(n) |
| 4. One stack | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | Shows the rule for a glide | Hopeless from about 30 rising mountains | To explain the problem, and for tests |
| 2. Remember each mountain | Small change; fast for random heights | n² glides for sorted rows, and deep recursion | If n is at most a few thousand |
| 3. Low to high with a tree | Uses known tools; gives the value of every mountain; easy to change | Much more code | If the block has other limits, see the follow-ups |
| 4. One stack | Short and linear | Ties and the two sides need careful thought | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain Approach 2 first, because it contains the rule: value = 1 + best value in the block. If you don't see how the stack can carry the values, give Approach 3. It is fast enough and a full solution.

**Is it optimal?** Yes, up to a constant factor. All heights must be read, and the stack does a constant amount of work per mountain on average.

**When another one is better in practice:** Approach 3, if the rules change so that the blocks can overlap halfway, for example with a largest distance per glide.

**Where to stop:** after the stack. Saving the array of heights is possible but changes nothing important.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack has two arrays: the height and the best value below. `size` is the number of entries."

> "`route` starts at 0 for every new mountain. 0 means that nothing lower was found."

> "I remove while the top is strictly lower. An equal mountain stays."

> "In the update, `below` is the left side and the valleys between equal mountains, and `route` is the right side. I take the larger one and add 1."

> "For an equal top I update its `below` and do not push. Otherwise the two would be counted as one glide later."

> "At the end I empty the stack, as if a mountain of endless height came. The last value belongs to the tallest mountain."

### Testing out loud

**Example 2 (normal case), `3 1 2 5 2 4`:** the table above. It prints `4`. Correct.

**Example 1, `20 15 17 35 25 40 12 19 13 12`:** when 40 arrives, the stack is `35/3 25/0`. The 25 gets the value 1 and the 35 gets 1 + max(3, 1) = 4. So the entry is `40/4`. On the right side, the end removes 12, 13 and 19 with the values 1, 2 and 3. Then 40 gets 1 + max(4, 3) = 5. It prints `5`. Correct.

**One mountain, `7`:** the entry `7/0` is removed at the end. It prints `1`. Correct.

**All equal, `4 4 4`:** the first 4 is pushed, the others share its entry, and `below` stays 0. It prints `1`. Correct.

**Rising, `1 2 3 4 5`:** each new mountain removes the one before. The entries are `1/0`, `2/1`, `3/2`, `4/3`, `5/4`. It prints `5`. Correct.

**Falling, `5 4 3 2 1`:** nothing is removed until the end. Then the values are 1, 2, 3, 4, 5. It prints `5`. Correct.

**Two equal tallest mountains, `3 1 3 2 1`:** after the second 3 the stack is `3/1`. Then `2/0` and `1/0` are pushed. At the end: 1 has the value 1, 2 has 2, and 3 gets 1 + max(1, 2) = 3. It prints `3`. Correct: the route is second 3 → 2 → 1.

**A valley between equal mountains, `2 1 2`:** the second 2 removes the 1 and raises `below` to 1. It prints `2`. Correct.

**The largest height, `1 1000000000 1`:** the entry `1000000000/1`, then `1/0`. At the end 1 + max(1, 1) = 2. It prints `2`. Correct. Heights are only compared, never added, so nothing can overflow.

**The largest input:** for 200,000 rising heights and for 200,000 falling heights it prints `200000`. Correct, since all heights are different and each mountain can glide to the next lower one.

**Official tests:** this site has only two official tests for this problem, with 10 mountains and with one. All four approaches pass them. The large cases come from my own tests, where all results are compared with an independent solution.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both directions, strict comparison, equal heights block |
| By hand | 4 min | All glides of `3 1 2 5 2 4` |
| Recursion with memory | 6 min | The rule for one mountain, and n² for a rising row |
| Blocks | 7 min | Nearest blockers; a tree as a safe solution |
| Stack | 7 min | Values that travel down the stack |
| Code | 6 min | One loop, one emptying at the end |
| Test | 5 min | Equal heights, rising, falling |
| Challenges and follow-ups | 6 min | Ties, other rules |

**Where the time should go:** into the meaning of `below`, and into what happens to equal heights. The code is about fifteen lines.

**If you get stuck:**

1. Draw the blocks as lines under the mountains. You will see that they lie inside each other.
2. If the stack solution is not clear yet, say: "I have an n log n solution with sorting and a segment tree. Shall I write it?"
3. Look only at rising rows first. There the stack has one entry, and the value grows by 1. Then add a lower mountain on the right.

## 9. Interviewer challenges

### About the rule

#### Isn't the answer the number of different heights?

**What they are testing:** whether you test a shortcut before you trust it.

**How to reason:** look for heights that can't be on the same route because something stands between them.

**What I say:** "No. In 3 1 2 5 2 4 there are five different heights, and the answer is 4. After 5 → 3 I can't get to the 4, and after 5 → 4 I can't get to the 3. The 5 stands between them. The number of different heights is only an upper limit."

**Nuance:** for a row that only rises or only falls, it is right. So these two tests would not find the mistake.

#### Why not always glide to the tallest mountain I can reach?

**What they are testing:** greedy choices and counterexamples.

**How to reason:** the tallest one may be on the side with the shorter chain.

**What I say:** "In the same row this gives 5 → 4 → 2, three mountains. The other side has 5 → 3 → 2 → 1. The rule is right within one side: the tallest mountain there reaches everything else on this side, or an equal one does. But I have to compare the left side with the right side, and for equal mountains all valleys between them."

**Nuance:** this is exactly what the stack does. It compares only the best value of each side, not all members of the block.

### About the stack

#### What goes wrong if equal heights are removed like lower ones?

**What they are testing:** whether you can defend the strict comparison.

**How to reason:** follow `4 4 4` with `<=` instead of `<`.

**What I say:** "The second 4 would remove the first one with the value 1 and get `below` = 1. That means a glide from 4 to 4, which is not allowed. The program would print 3 instead of 1. If I keep them as two separate entries, the same wrong glide appears at the end, when I empty the stack. So they must share one entry."

**Nuance:** Example 1 contains equal heights, two times 12, and still both wrong versions print 5. The official example does not protect you here.

#### The inner loop can remove many entries. Why is it still linear?

**What they are testing:** counting work over the whole run instead of per step.

**How to reason:** how often can one mountain be removed?

**What I say:** "Once. Each mountain is pushed at most once, and an entry that is gone never comes back. So all removals together are at most n. One mountain may be expensive, but then the stack is almost empty afterwards."

**Nuance:** this way of counting is called amortized analysis. It is a guarantee for the whole run, not an average over random inputs.

## 10. Follow-up questions the interviewer might ask

**"Print the route, not only its length."**
In Approach 3, let the tree store the position of the best value instead of the value alone. Then remember for each mountain the position it takes next, and follow these from the best start. O(n log n) time, O(n) space.

**"Now you may also glide to a mountain of the same height, and over it. No mountain may be visited twice."**
Then I can visit all mountains of one entry first and go down from any of them. So each entry also counts its mountains, and the 1 in the formula becomes this count. I checked this version against all routes on small rows. O(n) time and space.

**"One glide can pass at most k positions."**
The blocks get cut off at i − k and i + k. Now they can overlap halfway, so a single value per stack entry is not enough. In Approach 3 only the two limits of the question change. O(n log n) time, O(n) space.

**"The mountains form a circle."**
Start the row at one of the tallest mountains, and put a copy of it at the end. No glide can pass over a tallest mountain, so the circle can be cut there. The copy has the same height, so both share one entry and count as one mountain. I checked this against all routes on small circles. O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only at direct neighbours.** A glide can pass over lower mountains. With neighbours only, Example 1 gives `3` instead of `5` (verified).
- **Counting different heights.** Example 1 has nine different heights, and the answer is 5.
- **Thinking that n² is fine because random tests are fast.** For 200,000 random heights I counted 4.4 million glides. For a rising row it is 2 · 10^10.
- **Trusting the examples for ties.** Equal heights need their own tests, such as `4 4 4` and `2 1 2`.

### Implementation mistakes

> [!MISTAKE] Removing equal heights
> With `<=` in the loop, `4 4 4` prints `3` instead of `1`, and `2 1 2` prints `3` instead of `2` (verified). Both examples from the start still work.

- **Pushing equal heights as a new entry.** `3 1 3 2 1` prints `4` instead of `3` (verified), because the first 3 seems to see the second one.
- **Not emptying the stack at the end.** If you print 1 plus the largest `below` instead, `5 4 3 2 1` prints `1` instead of `5` (verified).
- **Not setting `route` back to 0** for each new mountain. Values from an older valley would then be used behind a blocker.
- **Recursion for 200,000 mountains.** A falling row needs a chain of 200,000 open calls.

## 12. Pattern recognition

**The pattern:** dynamic programming on glides that always go down (a graph without circles), where the reachable places form a block between the nearest taller or equal elements. A **monotonic stack** finds the block and carries the best value.

**Signals in the problem statement:**

- "Taller than all mountains between": the nearest taller or equal element is a wall.
- "Longest route" with steps that go strictly down.
- n = 2 · 10^5, so looking at all pairs is too slow.
- Equal elements are possible and the comparison is strict.

**Related problems in this list:**

- [[cses-nearest-smaller-values|Nearest Smaller Values]]: the stack for the nearest blocker, on its own.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: an element is finished at the moment it leaves the stack.
- [[nc-longest-increasing-path-in-a-matrix|Longest Increasing Path in a Matrix]]: the same kind of longest route, with steps between neighbours only.
- [[cses-increasing-subsequence|Increasing Subsequence]]: a longest chain where nothing blocks the view.

**Takeaway:** when "all elements between" must be smaller, look for the nearest blocker. Blocks of this kind lie inside each other, and a stack can work through them from the inside to the outside.

## 13. 60-second revision card

**Key insight:** value of a mountain = 1 + the best value between its nearest taller-or-equal mountains. A stack of falling heights passes these values on.

**Invariant:** each stack entry holds a height and the best value among the lower mountains already removed that this height can reach. Heights fall strictly from bottom to top.

**Complexity:** O(n) time, since each mountain is pushed and removed at most once. O(n) space.

**Code skeleton:**

```java title="Mountain Range with one stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] height = new int[n + 1], below = new int[n + 1];
        int size = 0, route = 0;
        for (int i = 0; i <= n; i++) {
            int x = i < n ? Integer.parseInt(st.nextToken()) : Integer.MAX_VALUE;   // the end removes all
            route = 0;
            while (size > 0 && height[size - 1] < x) route = 1 + Math.max(below[--size], route);
            if (size > 0 && height[size - 1] == x) {
                below[size - 1] = Math.max(below[size - 1], route);
            } else {
                height[size] = x;
                below[size++] = route;
            }
        }
        System.out.println(route);
    }
}
```

**Main traps:**

- Remove only strictly lower entries.
- Equal heights share one entry.
- Take the larger of both sides, then add 1.
- Empty the stack at the end.
- Test rising, falling and equal rows.

**What to say in one breath:** "A mountain reaches everything up to the nearest mountain on each side that's at least as tall, and its value is 1 plus the best value in there. I keep a stack with falling heights and the best value below each. When a taller mountain comes, the lower ones are finished and pass their value on. Equal heights share an entry. Each mountain goes in and out once, so it's linear."
