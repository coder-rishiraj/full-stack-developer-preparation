---
problemId: cses-beautiful-permutation-ii
title: Beautiful Permutation II
source: cses
sourceUrl: https://cses.fi/problemset/task/3175
difficulty: medium
patterns: [additional, constructive-algorithms, backtracking, greedy, lexicographic-order]
relatedLessons: [a9-permutations, a9-constraint-backtracking, a9-pruning, a10-local-vs-global, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A permutation of 1 to n is an order in which each of these numbers comes exactly once. It is called beautiful if no two neighbours differ by exactly 1. Print the beautiful permutation that comes first in alphabetical order. If there is none, print `NO SOLUTION`.

Here, alphabetical order (the statement says "lexicographically minimal") compares numbers, not digits. Of two permutations, the one with the smaller number at the first different place comes first.

**Example 1** (the first CSES example)

- Input: `5`
- Output: `1 3 5 2 4`
- Why: the neighbours differ by 2, 2, 3 and 2. The order `2 4 1 3 5` is beautiful too, but it starts with a larger number.

**Example 2** (the second CSES example)

- Input: `3`
- Output: `NO SOLUTION`
- Why: the 2 has a neighbour in every order, and both 1 and 3 differ from it by 1.

**Example 3** (an extra example)

- Input: `7`
- Output: `1 3 5 2 6 4 7`

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- There is exactly one right output for each n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a well-known problem in which any beautiful order is enough. Here you need the first one, and that changes the work.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Find the answers for n = 4, 5, 6 and 7 by hand.
3. Write a slow program that is certainly right. Print the answers for n = 1 to 15.
4. Look for a part that repeats. Where does the end differ?
5. Write a program for n = 10^6, and compare it with the slow one.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> To get the first order in the alphabet, always try the smallest unused number that is allowed next. Do this by hand for n = 10. After which steps are the used numbers a complete range from 1 to something?

> [!HINT] Hint 2: the kind of tool you need
> Search with going back (backtracking) gives the right answers for small n. Compare them. All long answers begin with 1 3 5 2 4, and then the same shape comes again, with 5 added.

> [!HINT] Hint 3: almost the whole plan
> Print blocks 1 3 5 2 4, each time with 5 more, as long as the rest can still be arranged. A rest of 2 or 3 numbers has no solution. So stop early: when 7 or 8 numbers are left, use fixed endings that a small search has found. When 4 are left, the ending is 2 4 1 3. For n = 2 and n = 3, print NO SOLUTION.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives `1`, and n = 2 and 3 give `NO SOLUTION`
- [ ] n = 4 gives `2 4 1 3`
- [ ] n = 7 gives `1 3 5 2 6 4 7`, not `1 3 5 7 2 4 6`
- [ ] n = 12 and n = 13 match a slow program
- [ ] I can prove that the first five numbers are 1 3 5 2 4 for n ≥ 9

## 3. Interview script: understand the problem (≈4 min)

**Me:** "Difference 1" means neighbours like 3 and 4, or 4 and 3?

**Interviewer:** Both. The order doesn't matter.

**Me:** If any beautiful order were enough, I'd print all even numbers and then all odd numbers. But you want the first one in alphabetical order.

**Interviewer:** Right. What do you get for n = 6?

**Me:** I start with the smallest number, 1. After it, 2 is forbidden, so I take 3. After 3, both 2 and 4 are forbidden. The next one is 5. After 5, the 2 is allowed. After 2, the smallest unused one is 4. It differs by 2, so it's fine. And then 6.

```text
used so far     unused numbers     decision
-               1 2 3 4 5 6        1
1               2 3 4 5 6          2 is next to 1, take 3
1 3             2 4 5 6            2 and 4 are next to 3, take 5
1 3 5           2 4 6              2
1 3 5 2         4 6                4
1 3 5 2 4       6                  6
```

**Me:** That worked without going back. For n = 7, the same start leaves 6 and 7. They are neighbours in value, so I can't put them side by side. So this simple rule can run into a dead end.

**Interviewer:** And then?

**Me:** Then I have to change an earlier choice, but as late as possible, to stay first in the alphabet. The answer is `1 3 5 2 6 4 7`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | About one million numbers in one second. I need a small fixed number of steps per number, and no recursion with a million levels. |
| Lexicographically minimal | A smaller number at an early place is worth more than anything later. |
| Print NO SOLUTION if there is none | I have to find out for which n this happens. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The difference counts in both directions | I check the absolute value. |
| Numbers are compared, not texts | 10 comes after 9. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n = 1 is beautiful | One number has no neighbours, so no rule is broken. The output is `1`. |

### Edge cases I will keep in mind

- n = 1.
- n = 2 and n = 3, without a solution.
- n = 4, the smallest n where the answer doesn't start with 1.
- n = 7 and n = 8, where the simple rule fails near the end.
- n = 9, one block and an ending of four.
- n = 10^6.

## 4. Think out loud: from first idea to best solution

> "Going through all orders is right but hopeless. A search that places the smallest allowed number first and goes back at a dead end also finds the first order, and it's much faster. Its answers show a block of five that repeats. Then I only need to understand the end."

### Approach 1: Try all permutations in order (too slow)

#### What I say out loud

> "I create all permutations in alphabetical order. The first beautiful one is the answer."

#### Intuition

If the smallest unused number is always tried first, complete orders come out in alphabetical order. The recursion is the one from [[a9-permutations|Permutations]].

#### Algorithm

1. `place(i)` tries each unused number at place i, from small to large, and calls `place(i + 1)`.
2. When all places are filled, check all pairs of neighbours.
3. Stop at the first beautiful permutation. If there is none, print `NO SOLUTION`.

#### Why it is correct

Every permutation is created, in alphabetical order. So the first one that passes the check is the smallest beautiful one. If none passes, there is no solution.

#### Dry run

n = 7. The program checks 171 complete permutations.

| Permutation number | Order | Beautiful? |
|---|---|---|
| 1 | `1 2 3 4 5 6 7` | no |
| … | … | no |
| 171 | `1 3 5 2 6 4 7` | yes: **print it** |

The first 120 permutations all start with `1 2`, and all fail for this reason.

#### Java code

```java title="Approach 1: try all permutations in order (only for small n)"
import java.util.Scanner;

public class Main {
    static int n;
    static int[] p;
    static boolean[] used;

    public static void main(String[] args) {
        n = new Scanner(System.in).nextInt();
        p = new int[n];
        used = new boolean[n + 1];
        if (!place(0)) {
            System.out.println("NO SOLUTION");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int v : p) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Goes through all permutations in lexicographic order. Stops at the first beautiful one. */
    static boolean place(int i) {
        if (i == n) return isBeautiful();
        for (int v = 1; v <= n; v++) {
            if (used[v]) continue;
            used[v] = true;
            p[i] = v;
            if (place(i + 1)) return true;
            used[v] = false;
        }
        return false;
    }

    static boolean isBeautiful() {
        for (int i = 1; i < n; i++) if (Math.abs(p[i] - p[i - 1]) == 1) return false;
        return true;
    }
}
```

#### Time complexity

**O(n! · n)** as an upper bound. The program stops at the first hit. It still checked 50,411 permutations for n = 10 and 443,557 for n = 11, and the number keeps growing about n times per step. For n = 3 it checks all 6.

#### Space complexity

**O(n)** for the permutation, the marks and the recursion.

#### The bridge to the next approach

> "For n = 7, 120 permutations with `1 2` are created, although the first two numbers already break the rule. If I check each number when I place it, all of them disappear at once."

### Approach 2: Backtracking with the smallest number first (too slow)

#### What I say out loud

> "I place the smallest unused number that isn't next in value to the previous one. If I reach a dead end, I take the last number back and try the next larger one."

#### Intuition

This is **backtracking** with a check at each step (see [[a9-constraint-backtracking|Constraint backtracking]]). The picture shows the whole search for n = 7.

```mermaid title="The complete search for n = 7"
flowchart TD
    A["1 3 5 2"] --> B["1 3 5 2 4"]
    B --> C["1 3 5 2 4 6"]
    C --> X1["only 7 is left, next to 6: dead end"]
    B --> D["1 3 5 2 4 7"]
    D --> X2["only 6 is left, next to 7: dead end"]
    A --> E["1 3 5 2 6"]
    E --> F["1 3 5 2 6 4"]
    F --> G["1 3 5 2 6 4 7: found"]
```

Notice that the beginning `1 3 5 2` never changes. All the going back happens near the end.

#### Algorithm

1. `place(i)`: if all places are filled, return true.
2. Go through the numbers from 1 to n. Skip a number that is used, or that differs by 1 from the number at place i − 1.
3. Place the number and call `place(i + 1)`. If that fails, take the number back and go on.
4. If no number works, return false.

#### Why it is correct

The search skips only beginnings that break the rule, and those can't become beautiful. All other beginnings are tried in alphabetical order. So the first complete order is the smallest beautiful one. If the search ends without a result, there is none.

#### Dry run

n = 7. Each line is one call.

| Call | Placed | Decision |
|---|---|---|
| 1 | nothing | 1 |
| 2 | `1` | 2 is next to 1, take 3 |
| 3 | `1 3` | 2 and 4 are next to 3, take 5 |
| 4 | `1 3 5` | 2 |
| 5 | `1 3 5 2` | 4 |
| 6 | `1 3 5 2 4` | 6 |
| 7 | `1 3 5 2 4 6` | 7 is next to 6: dead end |
| 8 | `1 3 5 2 4 7` | 6 is next to 7: dead end, 4 is taken back too |
| 9 | `1 3 5 2 6` | 4 |
| 10 | `1 3 5 2 6 4` | 7 |
| 11 | `1 3 5 2 6 4 7` | complete: **print it** |

#### Java code

```java title="Approach 2: backtracking with the smallest number first (only for small n)"
import java.util.Scanner;

public class Main {
    static int n;
    static int[] p;
    static boolean[] used;

    public static void main(String[] args) {
        n = new Scanner(System.in).nextInt();
        p = new int[n];
        used = new boolean[n + 1];
        if (!place(0)) {
            System.out.println("NO SOLUTION");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int v : p) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Fills the places from i on. The numbers before place i are beautiful already. */
    static boolean place(int i) {
        if (i == n) return true;
        for (int v = 1; v <= n; v++) {                      // the smallest number first
            if (used[v] || i > 0 && Math.abs(v - p[i - 1]) == 1) continue;
            used[v] = true;
            p[i] = v;
            if (place(i + 1)) return true;
            used[v] = false;                                // dead end: take v back
        }
        return false;
    }
}
```

#### Time complexity

**O(n²)** for this problem. The number of calls is small: 1,001 for n = 1,000, and 1,013 for n = 1,003. Backtracking can be exponential in general, and the next approach explains why it isn't here. But each call walks from 1 over all used numbers. For n = 10^6 that would be about 5 · 10^11 steps.

#### Space complexity

**O(n)**, and the recursion has n levels. On my laptop with JDK 17 and its default settings, n = 30,000 still worked, and n = 50,000 ended with a `StackOverflowError`.

#### The bridge to the next approach

> "The program makes almost no mistakes. With 1,000 numbers it needs 1,001 calls. So let me look at what it prints."

```text
n =  9     1 3 5 2 4 |  7  9  6  8
n = 10     1 3 5 2 4 |  6  8 10  7  9
n = 11     1 3 5 2 4 |  6  8 10  7  9 | 11
n = 12     1 3 5 2 4 |  6  8 10  7 11  9 12
n = 13     1 3 5 2 4 |  6  8 10  7 11 13  9 12
```

> "After five numbers, exactly 1 to 5 are used, and the rest looks like a smaller answer with 5 added. For example, 12 is a block and then the answer for 7. If I can prove that, I don't need a search for a million numbers. I need it only for the last few."

### Approach 3: Blocks of five and a fixed ending (recommended)

#### What I say out loud

> "I print the block 1 3 5 2 4 again and again, each time with 5 more. I only have to stop in time, because a rest of 2 or 3 numbers has no solution. So with 7 or 8 numbers left, I use a fixed ending instead. I found the endings with the backtracking program."

#### Intuition

After the block, the last number is 4. The next smallest unused number is 6. They aren't next to each other in value, so the block doesn't restrict the rest at all. The rest is the same problem with n − 5 numbers.

```text
n = 12
          1 3 5 2 4        6 8 10 7 11 9 12
          block            the answer for 7, each number + 5
                  ^        ^
                  4 and 6 or more: the difference is at least 2
```

But the rest needs a solution. So the block is only right if n − 5 is not 2 or 3. That gives this table:

| Numbers left | What to print |
|---|---|
| 0 | nothing |
| 1 | `1` |
| 4 | `2 4 1 3` |
| 5, 6, and 9 or more | the block `1 3 5 2 4`, and 5 fewer are left |
| 7 | `1 3 5 2 6 4 7` |
| 8 | `1 3 5 2 6 8 4 7` |
| 2 or 3 | only possible for n = 2 and n = 3: no solution |

#### Algorithm

1. For n = 2 or n = 3, print `NO SOLUTION`.
2. Let `done` be the number of printed numbers. While n − done is 5, 6 or at least 9, print the block with `done` added, and add 5 to `done`.
3. Now 0, 1, 4, 7 or 8 numbers are left. Print the ending from the table, with `done` added.

#### Why it is correct

Let f(n) be the smallest beautiful permutation of 1 to n.

**Which n have a solution?** For n = 2, the numbers 1 and 2 are side by side. For n = 3, the 2 has a neighbour, and both others differ from it by 1. For n = 1, 4, 7 and 8, the table shows a solution. For all other n, a block and a solution for n − 5 give one, because n − 5 is 0, 1, 4 or larger. So only 2 and 3 have none.

**The block is the best beginning if the rest has a solution.** Nothing can start with a smaller number than 1. After 1, the 2 is forbidden, so 3 is the smallest choice. After 3, the numbers 2 and 4 are forbidden, so 5 is the smallest. After 5, it's 2. After 2, the numbers 1 and 3 are used, so it's 4. Each number is the smallest possible one, so no beautiful order has a smaller beginning. After the block, 1 to 5 are used. The next number is at least 6, and the 4 forbids nothing. So the best continuation is f(n − 5) with 5 added.

**The endings are right.** They come from the backtracking program, but I can check them by hand.

- 4 left: `1 3` can't go on with 2 or 4. `1 4 2` can't go on with 3. So the answer doesn't start with 1. The next try, `2 4 1 3`, works.
- 7 left: after the block, 6 and 7 would be side by side. So the 4 must be replaced by the next larger number, 6. Then 4 is the smallest, and 7 follows.
- 8 left: after the block, 6, 7 and 8 would be left, three numbers in a row without a solution. So 6 comes after `1 3 5 2`. With 4 next, 7 and 8 would be left side by side. The 7 is next to 6. So 8 comes next, then 4 and 7.

**The loop always ends with an ending from the table.** From n ≥ 9, a block leads to a rest of at least 4. From 5 and 6 it leads to 0 and 1. So a rest of 2 or 3 never comes up.

**The 30-second version to say to the interviewer:**

> "If I always take the smallest allowed number, I get 1 3 5 2 4. No beautiful order can begin smaller. Then exactly 1 to 5 are used, and the 4 doesn't restrict the next number, so the same problem starts again with 5 fewer numbers. The only trouble is a rest of 2 or 3, which has no solution. So for 7 and 8 I use fixed endings, and also for 4."

#### Dry run

| n | `done` | Numbers left | Printed |
|---|---|---|---|
| 7 | 0 | 7 | ending: `1 3 5 2 6 4 7` |
| 9 | 0 | 9 | block: `1 3 5 2 4` |
| | 5 | 4 | ending + 5: `7 9 6 8` |
| 12 | 0 | 12 | block: `1 3 5 2 4` |
| | 5 | 7 | ending + 5: `6 8 10 7 11 9 12` |
| 11 | 0 | 11 | block: `1 3 5 2 4` |
| | 5 | 6 | block + 5: `6 8 10 7 9` |
| | 10 | 1 | ending + 10: `11` |

#### Java code

```java title="Approach 3: blocks of five and a fixed ending (recommended)"
import java.util.Scanner;

public class Main {
    static final int[] BLOCK = {1, 3, 5, 2, 4};
    static final int[][] END = {                            // END[r] = the best order of the last r numbers
        {}, {1}, {}, {}, {2, 4, 1, 3}, {}, {},
        {1, 3, 5, 2, 6, 4, 7}, {1, 3, 5, 2, 6, 8, 4, 7}
    };

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        if (n == 2 || n == 3) {
            System.out.println("NO SOLUTION");
            return;
        }
        StringBuilder out = new StringBuilder();
        int done = 0;                                       // the numbers 1..done are printed
        while (n - done == 5 || n - done == 6 || n - done >= 9) {
            for (int v : BLOCK) out.append(done + v).append(' ');
            done += 5;
        }
        for (int v : END[n - done]) out.append(done + v).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)**: each number is printed once, with one addition. For n = 10^6 the output has about 6.9 million characters. On my laptop the whole program took about 0.1 seconds.

#### Space complexity

**O(1)** besides the output text.

#### The bridge to the next approach

> "This is fast, but I needed a table. Can the search itself be made fast, without knowing the pattern? The backtracking had almost no dead ends. It lost its time with walking over used numbers, and it lost its memory with recursion. Both can be repaired."

### Alternative: Backtracking with a chain of unused numbers

#### What I say out loud

> "It's the same search as before. But I keep the unused numbers in a linked chain, so the smallest one is always at the front. And I use a loop with an array instead of recursion."

#### Intuition

A chain stores for each number the next and the previous unused number. Taking a number out changes two links. Putting it back is also two links, because the number still knows its old neighbours.

```text
chain          0 -> 4 -> 6 -> 7 -> 0
take out 4     0 -> 6 -> 7 -> 0          4 still remembers 0 and 6
put back 4     0 -> 4 -> 6 -> 7 -> 0
```

This works only if the numbers are put back in the reverse order, and backtracking does that.

#### Algorithm

1. Build the chain 0 → 1 → 2 → … → n → 0. The 0 marks both ends.
2. Let v be the candidate for place i, at first the front of the chain. While v is next in value to the number at place i − 1, take the next one in the chain.
3. If there is a candidate, take it out, store it at place i, and start again at the front for place i + 1.
4. If not, go back one place. Put that number back into the chain, and go on with the number after it.
5. If there is no place to go back to, print `NO SOLUTION`.

#### Why it is correct

It tries the same numbers in the same order as Approach 2. Only the way to find them is different. After going back, v starts behind the number that failed, so no beginning is tried twice.

#### Dry run

n = 7, from the moment when four numbers are placed.

| Placed | Chain | Candidate v | Decision |
|---|---|---|---|
| `1 3 5 2` | 4 6 7 | 4 | take 4 |
| `1 3 5 2 4` | 6 7 | 6 | take 6 |
| `1 3 5 2 4 6` | 7 | 7, next to 6 | dead end: put 6 back |
| `1 3 5 2 4` | 6 7 | 7 | take 7 |
| `1 3 5 2 4 7` | 6 | 6, next to 7 | dead end: put 7 back |
| `1 3 5 2 4` | 6 7 | none | dead end: put 4 back |
| `1 3 5 2` | 4 6 7 | 6 | take 6 |
| `1 3 5 2 6` | 4 7 | 4 | take 4 |
| `1 3 5 2 6 4` | 7 | 7 | take 7: complete |

#### Java code

```java title="Alternative: backtracking with a chain of unused numbers"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[] next = new int[n + 1], prev = new int[n + 1]; // the unused numbers as a chain; 0 is the start and the end
        for (int v = 0; v <= n; v++) {
            next[v] = v < n ? v + 1 : 0;
            prev[v] = v > 0 ? v - 1 : n;
        }
        int[] p = new int[n];
        int i = 0, v = next[0];                             // try v at place i
        while (i < n) {
            while (v != 0 && i > 0 && Math.abs(v - p[i - 1]) == 1) v = next[v];
            if (v != 0) {
                next[prev[v]] = next[v];                    // take v out of the chain
                prev[next[v]] = prev[v];
                p[i++] = v;
                v = next[0];
            } else if (i > 0) {                             // dead end: put the last number back
                int last = p[--i];
                next[prev[last]] = last;
                prev[next[last]] = last;
                v = next[last];
            } else {
                System.out.println("NO SOLUTION");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int x : p) out.append(x).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)** for this problem. By the proof of Approach 3, the search places the blocks without a dead end, until at most 8 numbers are left. In the end it goes back at most 9 times. I counted 1,000,016 rounds of the loop for n = 999,998. In a block, a candidate is skipped at most twice, so each round is a constant amount of work.

#### Space complexity

**O(n)**: three `int` arrays, about 12 MB for n = 10^6.

## 5. Comparison table

n = number of elements. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All permutations | up to O(n! · n) | O(n! · n) | O(n) |
| 2. Backtracking | O(n²) | O(n²) | O(n), recursion with n levels |
| 3. Blocks and an ending | O(n) | O(n) | O(1) |
| Alternative: chain of unused numbers | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All permutations | Right by definition | Only up to about n = 11 | To test the backtracking |
| 2. Backtracking | Finds the pattern | Slow walk over used numbers, deep recursion | To print the small answers |
| 3. Blocks and an ending | Short and fast | Needs the proof and the table | The answer in an interview |
| Alternative: chain of unused numbers | Right without knowing the pattern | The speed can only be explained with the pattern | If you trust a search more than a table |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell how you found it: a small backtracking program, its output for n up to 13, and then the proof for the block.

**Is it optimal?** Yes. It prints n numbers with a constant amount of work for each.

**When another one is better:** if the rule changes, for example "no difference of 1 or 2", the table is worthless. Then start with the chain and look for a new pattern.

**Where to stop:** after the proof for the rests of 2 and 3. This is the place where most wrong programs fail.

## 7. Interview script: code it and test it

### What I say while coding

> "I store the endings in an array. The index is the number of elements that are left. The places for 2, 3, 5 and 6 stay empty, because they are never used."

> "The loop condition is the important line: 5, 6, or at least 9. With 7 or 8 left, a block would leave 2 or 3 numbers."

> "`done` is added to each number, for the blocks and for the ending."

> "I copy the endings for 7 and 8 from my search program. I don't type them from memory."

### Testing out loud

**A normal case, n = 5:** the loop runs once, and 0 numbers are left. It prints `1 3 5 2 4`. Correct.

**n = 1:** the loop doesn't run. The ending for 1 is `1`. Correct.

**n = 2 and n = 3:** `NO SOLUTION`. Correct.

**n = 4:** the ending `2 4 1 3`. Correct.

**n = 7 and n = 8:** the endings `1 3 5 2 6 4 7` and `1 3 5 2 6 8 4 7`. Correct.

**n = 9:** a block, and then `2 4 1 3` with 5 added. It prints `1 3 5 2 4 7 9 6 8`. The border is 4 and 7, a difference of 3. Correct.

**n = 10^6:** 200,000 blocks and nothing left. The last numbers are 999996, 999998, 1000000, 999997, 999999. Correct.

**More tests:** Approaches 2 and 3 and the alternative pass the ten official CSES tests stored with this site, n = 1 to 10. For n up to 10, I compared all programs with a list of all permutations. For all n up to 200, for six values near 100,000, and for 999,998 and 1,000,000, I compared Approach 3 with a separate search program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Alphabetical order, n = 1 |
| By hand | 5 min | n = 4 to 7, one dead end |
| Backtracking | 7 min | The search, dead ends only near the end |
| Pattern | 6 min | Blocks, the rest is the same problem |
| Proof | 6 min | Smallest choices, rests of 2 and 3 |
| Code | 6 min | Loop and table |
| Test | 5 min | 1 to 9, one large n |
| Challenges and follow-ups | 6 min | Where the table comes from |
| Reserve | 1 min | |

**Where the time should go:** into the small answers. If you can run code, run the backtracking. If not, do n = 7 and n = 8 by hand with care.

**If you get stuck:**

1. Solve the easier task first, any beautiful order: all even numbers, then all odd ones.
2. If you don't see the block, write the answers for n = 9 to 13 below each other.
3. If you are unsure about the endings, let the program compute them: run the backtracking on the last 4 to 8 numbers.

## 9. Interviewer challenges

### About the proof

#### Taking the smallest number at each step can lead to a dead end. Why is your block safe?

**What they are testing:** whether you separate "smallest beginning" from "can be completed".

**How to reason:** a beginning is right if it's the smallest one *and* some completion exists.

**What I say:** "The block 1 3 5 2 4 takes the smallest allowed number each time, so no beautiful order begins smaller. It can be completed exactly if the other n − 5 numbers have a beautiful order. That fails only for a rest of 2 or 3. So for n = 7 and 8 I don't use it, and for all larger n it's safe."

**Nuance:** the 4 at the end of the block matters. If the block ended with 5, the next number couldn't be 6.

#### How do you know that the endings for 7 and 8 are the smallest?

**What they are testing:** whether you can defend a table in your code.

**How to reason:** go through the choices from the left and show why each smaller choice fails.

**What I say:** "For 7, the beginning 1 3 5 2 is forced by the smallest choices. With 4 next, 6 and 7 are left and stand side by side. So the next choice is 6, then 4, then 7. For 8, the 4 leaves 6, 7, 8, which has no order. With 6 and then 4, the numbers 7 and 8 are left. So after 6 comes 8, then 4 and 7."

**Nuance:** I also have the search program as a second proof. It tries everything in alphabetical order.

### About the implementation

#### Your backtracking had only 1,013 calls for n = 1,003. Why not submit it?

**What they are testing:** whether you look at the cost per call and at the stack.

**How to reason:** multiply the calls by the work in each one. Then think of the depth.

**What I say:** "Each call walks from 1 to the first unused number. That's up to n steps, so 5 · 10^11 in total for a million numbers. And the recursion is a million levels deep, which overflows the default stack. A chain of unused numbers and a loop solve both problems. Then it's linear, but it needs 12 MB and more code than the blocks."

**Nuance:** without the pattern, I couldn't promise that the chain version is fast. Backtracking has no such guarantee by itself.

## 10. Follow-up questions the interviewer might ask

**"Any beautiful permutation is enough."**
Print all even numbers and then all odd numbers. For n ≥ 4, the border is between an even number of at least 4 and the 1. O(n) time, O(1) space besides the output. This is the CSES problem Permutations, [[cses-permutations|explained here]].

**"What is the number at place i, for n up to 10^18?"**
Compute the number of blocks, and look into the right block or into the ending. O(1) time and space.

**"How many beautiful permutations are there for n ≤ 15?"**
Use dynamic programming over sets: the state is the set of used numbers and the last number. O(2^n · n²) time and O(2^n · n) space.

**"Neighbours must differ by at least 3."**
Run the search with the new rule for small n. Look for a block after which a complete range is used and the next number is free. If you find one, the same proof works. The search alone gives no promise about the time.

**"Print the largest beautiful permutation in alphabetical order."**
Replace each number v of the smallest one by n + 1 − v. Differences stay the same, and the order is reversed. O(n) time, O(1) extra space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Printing any beautiful order.** All odd numbers and then all even numbers is right for n = 5. For n = 7 it gives `1 3 5 7 2 4 6` (verified), but the answer is `1 3 5 2 6 4 7`.
- **Believing that the smallest allowed number always works.** Without going back, the search says `NO SOLUTION` for n = 7 (verified).
- **Printing blocks as long as five numbers are left.** With the condition `n - done >= 5`, the program prints `1 3 5 2 4` for n = 7 and stops (verified). The numbers 6 and 7 are missing.
- **Assuming that every answer begins with 1.** For n = 4 it begins with 2.

### Implementation mistakes

> [!MISTAKE] Typing an ending from memory
> In my first version, the ending for 7 was `1 3 5 7 2 4 6`. It is beautiful, so it looks right. The comparison with the search program showed the error at once.

- **`> 9` instead of `>= 9`.** For n = 9, the program looks for an ending of 9 numbers and stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Forgetting n = 2 and n = 3.** The table has empty places there, so the program prints an empty line (verified).
- **In the chain version: starting again at the front after going back.** With `v = next[0]` instead of `v = next[last]`, the program tries the same number again and again. For n = 7 it was still running after 3 seconds (verified).
- **Deep recursion.** A million levels need far more stack than Java gives by default.

## 12. Pattern recognition

**The pattern:** find a small block that uses a complete range and doesn't restrict what follows. Then the problem repeats with fewer elements, and only the last few need special care.

**Signals in the problem statement:**

- "Construct the lexicographically minimal …" with n up to 10^6.
- The rule only looks at neighbours.
- There are a few small n without a solution.
- A search for small n is easy to write.

**Related problems in this list:**

- [[cses-permutations|Permutations]]: the same rule, but any order is accepted.
- [[cses-string-reorder|String Reorder]]: the smallest order of letters without equal neighbours.
- [[cses-inverse-inversions|Inverse Inversions]]: a permutation that is built greedily with a proof that the rest works.
- [[cses-permutation-prime-sums|Permutation Prime Sums]]: another construction that solves a part and continues with a smaller n.
- [[cses-permutation-order|Permutation Order]]: more on the alphabetical order of permutations.

**Takeaway:** let a slow program print the first ten answers. The pattern in the middle gives you the speed, and the exceptions at the end give you the correctness.

## 13. 60-second revision card

**Key insight:** 1 3 5 2 4 is the smallest possible beginning, uses exactly 1 to 5, and leaves the next number free.

**Invariant:** after each block, the numbers 1 to `done` are used, and the rest is the same problem. The rest is never 2 or 3.

**Complexity:** O(n) time, O(1) space besides the output.

**Code skeleton:**

```java title="Beautiful Permutation II with blocks of five"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt(), done = 0;
        if (n == 2 || n == 3) {
            System.out.println("NO SOLUTION");
            return;
        }
        StringBuilder out = new StringBuilder();
        while (done < n) {
            int left = n - done;
            String part = left == 1 ? "1" : left == 4 ? "2413" : left == 7 ? "1352647" : left == 8 ? "13526847" : "13524";
            for (char d : part.toCharArray()) out.append(done + d - '0').append(' ');
            done += part.length();
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- No block if 7 or 8 numbers are left.
- n = 4 is `2 4 1 3`.
- n = 2 and n = 3 have no solution, but n = 1 has one.

**What to say in one breath:** "Taking the smallest allowed number gives 1 3 5 2 4. After that, 1 to 5 are used and the next number is free, so the problem repeats with n − 5. A rest of 2 or 3 is impossible, so with 7 or 8 left I use the endings that a small search finds. With 4 left it's 2 4 1 3."
