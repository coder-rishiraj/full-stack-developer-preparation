---
problemId: cses-company-queries-ii
title: Company Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/1688
difficulty: medium
patterns: [trees, lowest-common-ancestor, binary-lifting, sparse-table, union-find]
relatedLessons: [a6-lca, a6-height-depth, a12-sparse-tables, a8-union-find, a13-powers-of-two]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A company has n employees with the numbers 1 to n. Employee 1 is the general director. Everybody else has exactly one boss. You get q questions. Each one names two employees a and b. If you go up from a, and also from b, the two ways meet at some person. Print the first person at whom they meet: the lowest common boss of a and b.

**Example 1** (the CSES example)

- Input: `5 3`, then the bosses of 2, 3, 4, 5: `1 1 3 3`, then the questions `4 5`, `2 5`, `1 4`
- Output: `3`, `1`, `1`
- Why: 4 and 5 both have the boss 3. From 2 and from 5, the ways meet only at 1. In the last question, 1 is itself above 4, so the answer is 1.

**Example 2** (an extra example)

- Input: `2 2`, then the boss `1`, then the questions `2 1`, `2 2`
- Output: `1`, `2`
- Why: the way up from an employee starts at the employee. So 1 is the meeting point of 2 and 1, and 2 is the meeting point of 2 and 2.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- The boss e_i of employee i satisfies 1 ≤ e_i ≤ i − 1.
- 1 ≤ a, b ≤ n. The statement does not say that a and b are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know the problem Company Queries I, its solution is a good starting point.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the company with the bosses `1 2 3 4 5 6 3 8 9 2` for the employees 2 to 11. Find the answers for `7 10`, `7 4`, `11 9` and `6 6`.
3. Write a solution that moves two fingers upwards. Which finger do you move first, and why?
4. What is the worst company for this solution? Estimate the number of steps for 200,000 questions.
5. Write a program for n = q = 200,000. Test a question in which one person is above the other.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If one of the two employees is deeper in the company, only that one has to move at first. When both are on the same level, they can move together. When do they stop?

> [!HINT] Hint 2: the kind of tool you need
> Store for each employee who is 1, 2, 4, 8, … levels above. This makes "bring both to the same level" fast. For the second part, look at the two people 2^j levels above. If they are different, the meeting point is even higher.

> [!HINT] Hint 3: almost the whole plan
> Bring the deeper employee to the level of the other one with jumps. If both are now the same person, this is the answer. Otherwise go through the jump lengths from the longest to the shortest. If the two jumps lead to different people, make both jumps. If they lead to the same person, don't jump. At the end the two are different but have the same boss. Print this boss.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 3, 1, 1
- [ ] A question with one person above the other gives the upper person, not the boss of this person
- [ ] A question with the same employee twice gives this employee
- [ ] Two branches with 100,000 employees each are fast enough
- [ ] The answer for `7 10` in the drawn company is 3, not 2 or 4

## 3. Interview script: understand the problem (≈4 min)

**Me:** I'm looking for a person who is above both a and b, and as low as possible. Can the answer be a or b?

**Interviewer:** Look at the last question of the example.

**Me:** `1 4` gives 1. So yes: everybody counts as being on the own way up. Then for a = b the answer is a.

**Interviewer:** Right.

**Me:** Let me draw a company with two long branches, so that something interesting happens. The bosses of 2 to 11 are `1 2 3 4 5 6 3 8 9 2`.

```mermaid title="The example company: the boss is above"
flowchart TD
    N1((1)) --> N2((2))
    N2 --> N3((3))
    N2 --> N11((11))
    N3 --> N4((4))
    N3 --> N8((8))
    N4 --> N5((5))
    N5 --> N6((6))
    N6 --> N7((7))
    N8 --> N9((9))
    N9 --> N10((10))
```

**Me:** For 7 and 10 I write down both ways up.

```text
from 7:     7   6   5   4  [3]  2   1
from 10:       10   9   8  [3]  2   1
```

**Me:** From the right end the two ways are the same: 1, 2, 3. Then they split. The last person that both have is 3. After the ways have met, they never split again, because everybody has only one boss.

**Interviewer:** That sentence is worth keeping. What does it tell you?

**Me:** If I go up the same number of levels from two people on the same level, I see different people for a while, and then the same person for ever. So "different or same?" changes only once. That sounds like something I can search quickly.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | Walking can take 10^5 rounds for a question, so more than 10^10 in total. I need about log n steps. |
| 1 ≤ e_i ≤ i − 1 | A boss is read before the people below. So I can compute the depth while reading. |
| Employee 1 is the director | Everybody has 1 on the way up. So a common boss always exists, and there is no "-1" here. |
| Time limit 1 s | Up to 600,000 numbers of input need fast reading. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A person counts as being on the own way up | If a is above b, the answer is a. This needs a check of its own in the fast solution. |
| a = b is possible | The answer is a. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For n = 1, the line with the bosses is empty or missing | I read number by number, so both cases work. |
| The company does not change between the questions | All bosses come first in the input. So I can prepare a table once. |

### Edge cases I will keep in mind

- One employee: n = 1, question `1 1`.
- The same employee twice.
- One person is above the other, with a on top or b on top.
- One of them is the director.
- Two direct workers of the same boss: the meeting point is one level up.
- Two branches with 100,000 employees each that meet only at the director.

## 4. Think out loud: from first idea to best solution

> "First I mark the way up from a and look for the first mark on the way from b. Then I see that I don't need marks if I use the levels: bring both to the same level, and go up together. Both ideas walk one step at a time. In the end I replace the steps by jumps. The only new question is how to stop at the right place, and not to jump over it."

The person we are looking for has a name: the **lowest common ancestor**, short LCA. An ancestor of x is x itself or anybody on the way up from x. "Lowest" means farthest from the root of the tree. The **depth** of x is the number of levels between x and the director. The lesson [[a6-lca|Lowest Common Ancestor]] shows the same idea for one question in a binary tree. Here we have 200,000 questions.

### Approach 1: Mark one way up, then follow the other (too slow)

#### What I say out loud

> "I go up from a and mark everybody, a included. Then I go up from b, b included, and stop at the first mark. To avoid deleting the marks after each question, I mark with the number of the question."

#### Intuition

The marks answer the question "is this person above a?" in one look.

```text
question 7 10      marked:  7  6  5  4  3  2  1

from 10:   10  no mark  ->  9  no mark  ->  8  no mark  ->  3  marked: stop
```

#### Algorithm

1. `mark` has a place for each employee and starts with zeros.
2. For question i: go from a up to the director, and set `mark` to i for each person.
3. Go from b upwards until a person with `mark` equal to i is found. Print this person.

#### Why it is correct

The marked people are exactly the ancestors of a. The second walk visits the ancestors of b from low to high. So the first marked person is the lowest one that belongs to both groups. The walk always ends, since the director is marked in every question.

A mark from an earlier question has a smaller number than i, so it does not count.

#### Dry run

| Question | Marked with i | Way from b | Printed |
|---|---|---|---|
| 1: `7 10` | 7, 6, 5, 4, 3, 2, 1 | 10, 9, 8, 3 | `3` |
| 2: `7 4` | 7, 6, 5, 4, 3, 2, 1 | 4 is marked at once | `4` |
| 3: `11 9` | 11, 2, 1 | 9, 8, 3, 2 | `2` |
| 4: `6 6` | 6, 5, 4, 3, 2, 1 | 6 is marked at once | `6` |

In question 3, employee 3 still carries the mark 2 from the second question. That is not the current number, so the walk goes on to 2.

#### Java code

```java title="Approach 1: mark one way up, then follow the other (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1];                        // boss[1] = 0: nobody
        for (int x = 2; x <= n; x++) boss[x] = next(in);

        int[] mark = new int[n + 1];                        // mark[x] = the last query that marked x
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) {
            out.append(markAndFind(boss, mark, i, next(in), next(in))).append('\n');
        }
        System.out.print(out);
    }

    /** Marks a and all bosses above with the number i, then goes up from b to the first mark. */
    static int markAndFind(int[] boss, int[] mark, int i, int a, int b) {
        for (int x = a; x != 0; x = boss[x]) mark[x] = i;
        while (mark[b] != i) b = boss[b];
        return b;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers quickly and does not care about line ends. The answers go into one `StringBuilder` and are printed once.

#### Time complexity

**O(n + q · h)**, where h is the height of the tree, meaning the largest depth. In one long line h is n − 1. If a is always at the bottom of it, 200,000 questions mark 200,000 people each. That is 4 · 10^10 steps, more than six minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the bosses and the marks.

#### The bridge to the next approach

> "For the question `7 4` I marked everybody up to the director, although 4 is only three steps from 7. I go too far, because I don't know where the other person is. If I knew the levels of both, I could stop earlier: two people on different levels are never the same person. So the lower one has to come up first."

### Approach 2: Same level first, then up together (too slow)

#### What I say out loud

> "I store the depth of each person. While one is deeper, I move the deeper one up. When both are on the same level, I compare them. As long as they are different, both go up one level. When they are the same person, that's the answer."

#### Intuition

Two fingers move on the drawing. Seen from the side, the levels look like this.

```text
depth
  2            3  <- both fingers meet here
             /   \
  3         4     8     different, go on
  4         5     9     different, go on
  5         6    10     same level now, but different people
  6         7           the finger of a starts one level lower
```

#### Algorithm

1. While reading the bosses, compute the depth of each employee: depth of the boss plus 1.
2. For a question: while a is deeper than b, set a to its boss. While b is deeper than a, set b to its boss.
3. While a and b are different, set both to their bosses.
4. Print a.

#### Why it is correct

**The first part loses nothing.** The answer is an ancestor of both. So its depth is at most the smaller one of the two depths. While a is deeper than b, a itself can't be the answer, so moving a up is safe.

**The second part finds the lowest one.** Now both are on the same level. The persons i levels above a and i levels above b are also on one level. They are a common ancestor exactly if they are the same person. We go through i = 0, 1, 2, … and stop at the first match, which is the lowest one.

#### Dry run

| Question | Start depths | Same level | Up together | Printed |
|---|---|---|---|---|
| `7 10` | 6 and 5 | a: 7 → 6 | (5, 9), (4, 8), (3, 3) | `3` |
| `7 4` | 6 and 3 | a: 7 → 6 → 5 → 4 | already the same | `4` |
| `11 9` | 2 and 4 | b: 9 → 8 → 3 | (2, 2) | `2` |
| `6 6` | 5 and 5 | nothing to do | already the same | `6` |

#### Java code

```java title="Approach 2: same level first, then up together (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1], depth = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            boss[x] = next(in);
            depth[x] = depth[boss[x]] + 1;                  // the boss has a smaller number: ready
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(climb(boss, depth, next(in), next(in))).append('\n');
        System.out.print(out);
    }

    /** The lowest common boss: first to the same level, then up together. */
    static int climb(int[] boss, int[] depth, int a, int b) {
        while (depth[a] > depth[b]) a = boss[a];            // at most one of these two loops runs
        while (depth[b] > depth[a]) b = boss[b];
        while (a != b) {
            a = boss[a];
            b = boss[b];
        }
        return a;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · h)** in the worst case, as before. But the walk stops at the answer and does not go on to the director. The worst company has two branches with 100,000 employees each. A question about the two ends takes 100,000 rounds, and 200,000 such questions take 2 · 10^10 rounds.

#### Space complexity

**O(n)** for the bosses and the depths.

#### The bridge to the next approach

> "Both parts walk one level at a time. The first part is easy to speed up: I know exactly how many levels a has to go up, and a jump of a known length is what the table from [[cses-company-queries-i|Company Queries I]] is made for. In the second part I don't know the number of levels. But I can test any jump: if both land on different people, the meeting point is still higher. If they land on the same person, I may have jumped too far. That's a yes-or-no test that changes only once, so I can search for the change with long jumps first."

### Approach 3: Same level first, then together, with jumps (recommended)

#### What I say out loud

> "I build the table of jumps with the lengths 1, 2, 4, 8 and so on. I bring the deeper person to the level of the other one. If they're the same now, I'm done. Otherwise I try the jumps from long to short. If both land on different people, I jump. If they land on the same one, I don't, because that person is common, but maybe not the lowest. At the end both stand directly below the meeting point."

#### Intuition

**The table, in short.** `up[j][x]` is the person 2^j levels above x, or 0 if there is nobody. Row 0 holds the bosses. Each further row is the row before, used twice: a jump of length 4 is two jumps of length 2. To go up by k levels, make one jump for each binary digit 1 of k. This technique is called **binary lifting**, and [[cses-company-queries-i|Company Queries I]] explains it step by step.

**The new part: how far together?** After the first part, a = 6 and b = 10 are on the same level. Look at the people i levels above both.

```text
levels up        0       1       2       3       4       5
from 6           6       5       4       3       2       1
from 10         10       9       8       3       2       1
              different different different SAME   same    same
                                  ^        ^
                                  |        the answer: the first "same"
                                  we want to stop here
```

Notice that "different" never comes back after "same". So I search the last "different", and the answer is one level higher.

Why don't I search the first "same" directly? If a jump of length 4 lands on the same person, I only know that this person is common. The lowest one could be there, or somewhere below. After a jump to "different" I know that nothing was missed. So only these jumps are safe.

```mermaid title="Which jumps are made for a = 6 and b = 10"
flowchart TD
    A["6 and 10"] -->|"length 4: 2 and 2"| B["same: stay at 6 and 10"]
    B -->|"length 2: 4 and 8"| C["different: jump to 4 and 8"]
    C -->|"length 1: 3 and 3"| D["same: stay at 4 and 8"]
    D --> E["answer: the boss of 4, that is 3"]
```

#### Algorithm

1. Read the bosses into `up[0]`, and compute the depths. Fill the other 17 rows.
2. For a question: if a is higher than b, swap them, so that a is the deeper one.
3. `gap` is the difference of the depths. For each binary digit 1 of `gap`, jump with a.
4. If a and b are the same person, print this person.
5. For j from 17 down to 0: if `up[j][a]` and `up[j][b]` are different, jump with both.
6. Print `up[0][a]`.

#### Why it is correct

After step 3 both are on the same level. By the argument of Approach 2 no common ancestor was missed.

**If a = b in step 4,** the person b was an ancestor of a, or both were the same from the start. This person is the answer.

**Otherwise** let D be the number of levels from a up to the answer. D is at least 1. The people i levels above are different for i < D and the same for i ≥ D. If i leads out of the company, both entries are 0, which also counts as "same". So the test in step 5 says "different" exactly if 2^j < D.

**Invariant of step 5:** before the round for j, D is between 1 and 2^(j+1).

- At the start, j = 17 and D ≤ 199,999 < 2^18.
- If 2^j < D, both jump, and D becomes D − 2^j. It is still at least 1, and at most 2^(j+1) − 2^j = 2^j.
- If 2^j ≥ D, nothing happens, and D is already at most 2^j.

Both cases give the invariant for the next round. After the round for j = 0, D is between 1 and 2^0 = 1. So the answer is exactly one level above.

This also explains why the long jumps come first. Each length is tried only once. A short jump that was made too early leaves a rest that the later rounds can't cover.

**The 30-second version to say to the interviewer:**

> "First I bring the deeper one up to the same level. Nothing is lost, because a common boss can't be deeper than either of them. If they're the same now, that's the answer. If not, there's a border on the way up: below it the two ways have different people, from there on the same ones. I look for the last level with different people. I go from the longest jump to the shortest, and I jump only if the people are still different. So I never pass the border, and at the end I'm directly below it. The boss is the answer. That's at most 36 looks for a question."

#### Dry run

The table for the example company. Row 3 and all later rows are 0.

| x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 |
|---|---|---|---|---|---|---|---|---|---|---|---|
| depth | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 3 | 4 | 5 | 2 |
| j = 0, length 1 | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 3 | 8 | 9 | 2 |
| j = 1, length 2 | 0 | 0 | 1 | 2 | 3 | 4 | 5 | 2 | 3 | 8 | 1 |
| j = 2, length 4 | 0 | 0 | 0 | 0 | 1 | 2 | 3 | 0 | 1 | 2 | 0 |

The question `7 10`. The rounds for j = 17 to 3 all compare 0 with 0, so nothing happens there.

| Step | a | b | Test | What happens |
|---|---|---|---|---|
| start | 7 | 10 | depths 6 and 5, `gap` = 1 | a is the deeper one |
| level | 6 | 10 | digit j = 0 of `gap` is 1 | a jumps by 1 |
| j = 2 | 6 | 10 | 2 and 2, the same | no jump, this could be too high |
| j = 1 | 4 | 8 | 4 and 8, different | both jump by 2 |
| j = 0 | 4 | 8 | 3 and 3, the same | no jump |
| end | 4 | 8 | | print the boss of 4: `3` |

The other questions:

| Question | After the level step | Jumps together | Printed |
|---|---|---|---|
| `7 4` | `gap` = 3 = 1 + 2: 7 → 6 → 4, and b = 4 | none, a = b | `4` |
| `11 9` | swapped, `gap` = 2: 9 → 3, and b = 11 | none, both bosses are 2 | `2` |
| `6 6` | `gap` = 0 | none, a = b | `6` |

#### Java code

```java title="Approach 3: same level first, then together, with jumps (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any depth

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] up = new int[LEVELS][n + 1];                // up[j][x] = the boss 2^j levels above x, 0 = nobody
        int[] depth = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            up[0][x] = next(in);
            depth[x] = depth[up[0][x]] + 1;
        }
        for (int j = 1; j < LEVELS; j++) {
            for (int x = 1; x <= n; x++) up[j][x] = up[j - 1][up[j - 1][x]];
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(lowest(up, depth, next(in), next(in))).append('\n');
        System.out.print(out);
    }

    /** The lowest common boss of a and b. */
    static int lowest(int[][] up, int[] depth, int a, int b) {
        if (depth[a] < depth[b]) {
            int t = a;                                      // from now on a is the deeper one
            a = b;
            b = t;
        }
        int gap = depth[a] - depth[b];
        for (int j = 0; j < LEVELS; j++) {
            if ((gap & (1 << j)) != 0) a = up[j][a];        // bring a to the level of b
        }
        if (a == b) return a;                               // b was a boss of a, or a itself
        for (int j = LEVELS - 1; j >= 0; j--) {
            if (up[j][a] != up[j][b]) {                     // still different: safe to jump
                a = up[j][a];
                b = up[j][b];
            }
        }
        return up[0][a];                                    // one level above the last difference
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log n).** The table has 18 · 200,000 = 3.6 million entries with two reads each. A question looks at 18 places for the level and at most 18 for the common part. That makes at most 7.2 million rounds for all questions. At a rough 10^8 simple steps per second, this is far below one second.

#### Space complexity

**O(n · log n)**: 18 rows with 200,001 numbers of 4 bytes, about 14.4 MB, and the depths.

#### The bridge to the next approach

> "This is the answer I'd give. But if there were many millions of questions, even 36 looks could be too many. Can a question be answered in constant time? Then I have to turn the tree into an array, in which the answer is the smallest number of some range. For ranges, there's a known trick with two looks."

### Alternative: Write the tree as a line and ask for a minimum

#### What I say out loud

> "I walk through the tree with a depth-first search, and give everybody a place number in the order in which I come to them. For each place I write down the place number of the boss. Then the answer for a and b is the smallest of these numbers between the two places. A table over all ranges whose length is a power of two gives this minimum with two looks."

#### Intuition

A depth-first search finishes one branch before it starts the next one. So all people below x stand directly behind x, as one block. Here are the places for the example. In this company the order happens to be 1, 2, 3, …, 11.

```text
place          0   1   2   3   4   5   6   7   8   9  10
person         1   2   3   4   5   6   7   8   9  10  11
low[0]:
place of boss  0   0   1   2   3   4   5  [2   7   8]  1
                                       a   |______|  b = place 9
                                 place 6    behind a, up to b
smallest value: 2, so the answer is the person at place 2: employee 3
```

Notice who holds the smallest value: employee 8. This is the person directly below the answer, on the way to b. The step from the branch of a to the branch of b goes through exactly this person.

For the minimum of a range I use a **sparse table**: `low[j][i]` is the smallest value in the 2^j places from i on. Any range is covered by two such blocks, one from the left end and one up to the right end. They may overlap, because a value that is seen twice does not change a minimum. The lesson [[a12-sparse-tables|Sparse Tables]] explains it in detail.

#### Algorithm

1. Build the lists of direct workers. Walk through the tree with a stack. Give each person the next place, and write the place of the boss into `low[0]`.
2. Fill `low[j]` from `low[j - 1]`: the minimum of two halves.
3. For a question with a = b, print a.
4. Otherwise take the range from the smaller place plus 1 to the larger place. Find the largest 2^j that fits, and take the minimum of the two blocks.
5. This number is a place. Print the person who stands there.

#### Why it is correct

Let L be the answer, and let a have the smaller place. The range starts behind a and ends at b.

- **No value is too small.** Everybody in the range is below L: the people of L form one block, a and b are in it, and L itself stands at the beginning of the block, so it is not in the range. The bosses of these people are L or somebody below L. So all values are at least the place of L.
- **The place of L is there.** Let c be the person directly below L on the way to b. The place of c is not behind b. It is behind a, because a is either L itself or in a branch of L that was finished before c. So c is in the range, and the value for c is the place of L.

#### Dry run

| Question | Places | Range | Values | Two blocks | Smallest | Person |
|---|---|---|---|---|---|---|
| `7 10` | 6 and 9 | 7 to 9 | 2, 7, 8 | length 2: 2 and 7 | 2 | `3` |
| `7 4` | 6 and 3 | 4 to 6 | 3, 4, 5 | length 2: 3 and 4 | 3 | `4` |
| `11 9` | 10 and 8 | 9 to 10 | 8, 1 | length 2: 1 and 1 | 1 | `2` |
| `6 6` | 5 and 5 | | | a = b | | `6` |

#### Java code

```java title="Alternative: write the tree as a line and ask for a minimum"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any n

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1], firstWorker = new int[n + 1], nextWorker = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            boss[x] = next(in);
            nextWorker[x] = firstWorker[boss[x]];
            firstWorker[boss[x]] = x;
        }

        int[] order = new int[n], place = new int[n + 1], stack = new int[n];
        int[][] low = new int[LEVELS][n];                   // low[j][i] = smallest value in 2^j places from i on
        int size = 0, count = 0;
        stack[size++] = 1;
        while (size > 0) {
            int x = stack[--size];
            place[x] = count;                               // x is number `count` in the order of the walk
            order[count] = x;
            low[0][count] = place[boss[x]];                 // the place of the boss of x
            count++;
            for (int w = firstWorker[x]; w != 0; w = nextWorker[w]) stack[size++] = w;
        }
        for (int j = 1; j < LEVELS; j++) {
            for (int i = 0; i + (1 << j) <= n; i++) {
                low[j][i] = Math.min(low[j - 1][i], low[j - 1][i + (1 << (j - 1))]);
            }
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in);
            if (a != b) {
                int from = Math.min(place[a], place[b]) + 1, to = Math.max(place[a], place[b]);
                int j = 31 - Integer.numberOfLeadingZeros(to - from + 1);       // largest 2^j that fits
                a = order[Math.min(low[j][from], low[j][to - (1 << j) + 1])];
            }
            out.append(a).append('\n');
        }
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · log n + q).** The walk is O(n). The table has at most 18 · n entries. Each question takes a constant number of steps.

#### Space complexity

**O(n · log n)**, about 14.4 MB for the table, the same as binary lifting.

### Alternative: Read all questions first and merge groups

#### What I say out loud

> "I go through the company from the bottom to the top, and every person is handled after everybody below. When a person is finished, the whole group joins the group of the boss. For a question, I wait until the second of the two people is handled. At this moment, the first one is in a group, and the highest person of this group is the answer."

#### Intuition

This is **Tarjan's offline algorithm**. Offline means that all questions are read before the first answer is worked out. Groups that only grow together are the task of [[a8-union-find|union-find]].

Here is the moment when 7 is handled. The right branch is already finished.

```text
finished before:   11, 10, 9, 8          now: 7

group of 3:   3  <- 8 <- 9 <- 10         the top is 3, not finished yet
group of 2:   2  <- 11                   the top is 2, not finished yet

question 7 10:  10 is finished, the top of its group is 3.  Answer 3
question 7 4:   4 is not finished.  Wait until 4 is handled
```

Why is 3 the right person? The group of 10 has grown up to the first person who is not finished yet. And this person is not finished because 7 is still open below.

#### Algorithm

1. Store each question twice, once for a and once for b.
2. Walk through the tree with a stack, which gives an order with bosses first. Go through this order backwards.
3. For each person x: mark x as finished. For each question of x whose other person is finished too, the answer is the top of the group of the other person.
4. Then let the group of x join the boss of x.
5. Print the answers in the order of the input.

#### Why it is correct

The order from the stack writes down a person, then one whole branch after the other. Read backwards, it handles one whole branch after the other, and then the person above them. So a person is handled after everybody below.

Take a question a, b with the answer L, and let b be handled first.

- **If a = L,** then b is below a or is a itself. All people on the way from b up to, but without, a are finished, and each has joined the boss. So the top is a.
- **If a is below L,** then b is in another branch of L, which was finished before the branch of a was started. So all people from b up to directly below L have joined their bosses, and the group reaches L. L itself is handled after a, so L has not joined anybody yet. The top is L.

#### Dry run

| Handled | Questions of this person | Joins |
|---|---|---|
| 11 | `11 9`: 9 is not finished | 2 |
| 10 | `7 10`: 7 is not finished | 9 |
| 9 | `11 9`: 11 is finished, top of its group: **2** | 8 |
| 8 | | 3 |
| 7 | `7 4`: 4 is not finished. `7 10`: 10 is finished, top: **3** | 6 |
| 6 | `6 6`: finished, top: **6** | 5 |
| 5 | | 4 |
| 4 | `7 4`: 7 is finished, top: **4** | 3 |
| 3, 2, 1 | | the boss, if there is one |

In the order of the input the program prints `3`, `4`, `2`, `6`.

#### Java code

```java title="Alternative: read all questions first and merge groups"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1], firstWorker = new int[n + 1], nextWorker = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            boss[x] = next(in);
            nextWorker[x] = firstWorker[boss[x]];
            firstWorker[boss[x]] = x;
        }
        // Query i is stored twice, as entries 2i and 2i + 1: once for a and once for b.
        int[] firstEntry = new int[n + 1], nextEntry = new int[2 * q + 2], person = new int[2 * q + 2];
        for (int e = 2; e < 2 * q + 2; e++) {
            person[e] = next(in);
            nextEntry[e] = firstEntry[person[e]];
            firstEntry[person[e]] = e;
        }

        int[] order = new int[n], stack = new int[n];
        int size = 0, count = 0;
        stack[size++] = 1;
        while (size > 0) {
            int x = stack[--size];
            order[count++] = x;                             // every boss before the people below
            for (int w = firstWorker[x]; w != 0; w = nextWorker[w]) stack[size++] = w;
        }

        int[] top = new int[n + 1], answer = new int[q + 1];
        for (int x = 1; x <= n; x++) top[x] = x;            // everybody is a group of one
        boolean[] done = new boolean[n + 1];
        for (int i = n - 1; i >= 0; i--) {                  // backwards: all people below x come first
            int x = order[i];
            done[x] = true;
            for (int e = firstEntry[x]; e != 0; e = nextEntry[e]) {
                int other = person[e ^ 1];                  // the second person of this query
                if (done[other]) answer[e / 2] = find(top, other);
            }
            if (x != 1) top[x] = boss[x];                   // the whole group joins the boss
        }

        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    /** The highest person of the group of x. Shortens the way for later calls. */
    static int find(int[] top, int x) {
        while (top[x] != x) {
            top[x] = top[top[x]];
            x = top[x];
        }
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log n)** as an upper bound: `find` shortens the way for later calls, and with this shortening alone the average cost of a call is at most logarithmic. In practice it is close to constant. With an additional rule that always hangs the smaller group under the larger one, the bound gets almost linear. Then the top of each group must be stored separately.

#### Space complexity

**O(n + q).** There is no table with 18 rows, but all questions must be in memory.

## 5. Comparison table

n = number of employees, q = number of questions, h = height of the tree, at most n − 1. No approach depends on chance. The time columns differ where flat companies are easier than deep ones.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Mark one way up | O(n + q · h), fast in flat companies | O(n · q) | O(n) |
| 2. Same level, then together | O(n + q · h), stops at the answer | O(n · q) | O(n) |
| 3. The same with jumps | O((n + q) · log n) | O((n + q) · log n) | O(n · log n), about 14.4 MB |
| Alternative: minimum on a line | O(n · log n + q) | O(n · log n + q) | O(n · log n), about 14.4 MB |
| Alternative: merge groups | almost O(n + q) | O((n + q) · log n) | O(n + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Mark one way up | Needs no depth; right by definition | Always walks up to the director | One question, or as a reference in tests |
| 2. Same level, then together | Short, no extra memory for a question | Up to n steps in deep companies | Flat hierarchies |
| 3. The same with jumps | Any tree, any order of questions; the table can carry more information, such as a maximum on the way | 18 numbers for each person | The answer in an interview |
| Alternative: minimum on a line | Two looks for a question | Needs a search and a proof; answers only this question | Very many questions |
| Alternative: merge groups | Little memory | All questions must be known in advance | Batch jobs |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Begin with Approach 2 in two sentences, since the fast version has the same two parts. Then add the jumps.

**Is it optimal?** Not in theory. The table for the minimum on a line answers a question in O(1), and there are known methods with O(n) preparation and O(1) for a question. For 200,000 questions the difference is at most a few million steps, so it does not matter here.

**When another one is better in practice:** the alternative with the minimum, if the number of questions is much larger than n. Approach 2, if the hierarchy has only a few levels.

**Where to stop:** after Approach 3. Mention the O(1) version in one sentence, and explain it only if the interviewer asks.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the boss directly into row 0 and compute the depth in the same loop. That works because the boss has a smaller number."

> "The table is the usual one: row j is row j − 1, used twice."

> "I write the search as a method, `lowest`. First I swap, so that a is the deeper one. Then I need only one loop for the level."

> "`if (a == b) return a`: this line is for the case that one person is above the other. Without it, the last line would return somebody one level too high."

> "The second loop runs downwards, from 17 to 0. The order is important here, unlike in the first loop."

> "I compare the two entries, not whether they are 0. If both jumps leave the company, both are 0, so they're equal, and I don't jump."

### Testing out loud

**Example 1:** `4 5`: both have depth 2 and different numbers. Both bosses are 3, so there is no jump. It prints `3`. `2 5`: swapped, 5 comes up to 3. 2 and 3 have the same boss 1. It prints `1`. `1 4`: swapped, 4 comes up two levels to 1. a = b, it prints `1`. Correct.

**A normal case, `7 10` in the big example:** 7 → 6, then 6 and 10 jump by 2 to 4 and 8. It prints the boss, `3`. Correct.

**One employee, `1 1`:** `gap` is 0 and a = b. It prints `1`. Correct.

**The same employee twice, `6 6`:** the same, it prints `6`. Correct.

**One person above the other, `7 4` and `4 7`:** in the second one the swap makes 7 the deeper one. Both print `4`. Correct.

**The director, `1 10`:** 10 comes up 5 levels, with the jumps 1 and 4: 10 → 9 → 1. It prints `1`. Correct.

**Two workers of one boss, `4 8`:** the same level, and all jumps lead to the same people. No jump is made, and it prints the boss of 4: `3`. Correct.

**Two branches with 100,000 employees each:** my tests build this company for n = 200,000. The two ends meet at the director, and it prints `1`. Correct.

**Official tests:** the site stores 6 of the CSES tests, with n up to 10. All five programs pass them. The large cases come from my own tests with 200,000 employees and 200,000 questions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Can the answer be a or b, a = b, no changes |
| Two fingers | 5 min | Same level first, then together, worst case |
| The table | 5 min | Lengths 1, 2, 4, …, one entry by hand |
| The search | 9 min | Different, different, same: which jumps are safe |
| Code | 8 min | Table, `lowest` |
| Test | 6 min | `7 10`, one above the other, a = b |
| Challenges and follow-ups | 8 min | Order of the jumps, O(1) version, distance |

**Where the time should go:** into the row "different, different, same, same". The whole second loop follows from it.

**If you get stuck:**

1. Write both ways up under each other, aligned at the director. You can see the border at once.
2. If you are not sure when to jump, ask: "If I jump now, could I miss a lower common boss?" If both land on the same person, yes. If they land on different people, no.
3. If you can't finish the second loop, use the jumps for the level and walk together step by step. Say that this part is still slow, and improve it afterwards.

## 9. Interviewer challenges

### About the search

#### Why do you try the longest jump first?

**What they are testing:** whether the second loop has a reason, or is learned by heart.

**How to reason:** each length is tried once. What is left after a short jump?

**What I say:** "I build the number of safe levels from powers of two, like writing a number in binary. If I start with the largest power, the rest is always smaller than what the remaining powers can cover. If I start with 1, I may take a 1 that isn't in the binary form. With 6 and 10 the safe number is 2. Going upwards, I'd jump by 1, then the jump by 2 already leads to the same person, and I'm left one level too low. The program then prints 4 instead of 3. I tried it."

**Nuance:** the CSES example is still right with the wrong order, because there no jump of the second loop is ever needed. In the first loop the order plays no role, since the number of levels is known.

#### If both jumps lead to the same person, why don't you take that person as the answer?

**What they are testing:** the difference between "common" and "lowest common".

**How to reason:** find two people for whom the first match is too high.

**What I say:** "Because I may have jumped too far. From 6 and 10, a jump of 4 levels leads to 2 for both. 2 is a common boss, but 3 is lower. A match tells me only that the answer is there or below. So I use a match as a stop sign, not as a result."

**Nuance:** you could search the first "same" with a normal binary search on the number of levels. Each test would then need its own jumps, so a question would cost O(log² n).

#### What happens without the line `if (a == b)`?

**What they are testing:** whether you handle the case that one person is above the other.

**How to reason:** what does the second loop do with two equal people?

**What I say:** "All pairs of entries are equal, so no jump is made. Then the last line returns the boss of a. For `7 4` in my example that's 3 instead of 4. For the question `1 4` in the CSES example it's 0, since nobody is above the director."

**Nuance:** there is another way to write it: `a == b ? a : up[0][a]` at the end. Then the loop runs without need, but the code is a little shorter.

### About the statement

#### Could you solve it without the depths, using the promise that a boss has a smaller number?

**What they are testing:** whether you read constraints as information.

**How to reason:** if a > b, can a be above b?

**What I say:** "For walking, yes. If a is larger than b, a can't be a boss of b, so a is not the answer, and I may move a up. I always move the larger number, until both are the same. That's a loop with two lines. For the jumps I prefer the depth, because the second part needs both people on the same level."

**Nuance:** this trick depends on the numbering. In [[cses-distance-queries|Distance Queries]] the numbers have no order, and there it gives wrong answers.

## 10. Follow-up questions the interviewer might ask

**"How many levels lie between a and b, if you go up and down again?"**
With L as the meeting point: depth of a + depth of b − 2 · depth of L. O(log n) for a question. That is [[cses-distance-queries|Distance Queries]].

**"What is the lowest common boss of a group of k people?"**
Take the answer of the first two, then the answer of this person and the third one, and so on. O(k · log n). It is even shorter with the place numbers of the alternative: the person with the smallest and the one with the largest place are enough. O(k) for finding them and one question for this pair.

**"Is a above b? Answer in O(1)."**
Store the place of each person and the number of people below. a is above b if the place of b lies in the block of a. O(n) preparation, O(1) for a question, O(n) space. [[cses-subtree-queries|Subtree Queries]] uses the same blocks.

**"The director changes for each question: r is the new top."**
Work out the three meeting points of (a, b), (a, r) and (b, r) in the old tree, and take the deepest one. Two of the three are always the same person. O(log n) for a question.

**"Each person has a value. What is the largest value on the way between a and b?"**
Store the maximum for each jump next to the target of the jump. Collect the maxima while jumping. O(log n) for a question, O(n · log n) space. If the values change in between, use [[cses-path-queries-ii|Path Queries II]].

**"What if somebody can have two bosses?"**
Then it is no longer a tree. Two ways that have met can split again, so "different, different, same" is not true any more, and there can be several lowest common bosses. This solution can't be repaired by a small change. For one question, mark all ancestors of a with a search, and then look at the marked ancestors of b. O(n + m) with m boss relations.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Going up together from different levels.** Then the two never compare the same level. Without the level step, the CSES example gives `3`, `0`, `0` instead of `3`, `1`, `1` (verified).
- **Taking the first match of a long jump as the answer.** For `7 10` this gives `2` instead of `3` (verified).
- **Forgetting that a person can be the own answer.** The statement does not say it in words, but the third question of the example shows it.
- **Testing only with flat companies.** Then walking looks fast enough.

### Implementation mistakes

> [!MISTAKE] The second loop runs upwards
> With `for (int j = 0; j < LEVELS; j++)` in the second loop, `7 10` gives `4` instead of `3` (verified). The CSES example is still right, so this mistake is easy to miss.

- **No check for a = b after the level step.** `7 4` gives `3` instead of `4`, and `6 6` gives `5` (verified).
- **Forgetting to swap.** If b is the deeper one, `gap` is negative. In binary it has many ones, so a jumps out of the company. The CSES example gives `3`, `0`, `0` (verified).
- **Starting the range at the smaller place in the alternative.** Without the `+ 1`, the value of a itself is included. `7 4` then gives `3` instead of `4` (verified).
- **Recursion for the depth-first search.** One long line is 200,000 calls deep, which can overflow the call stack of Java. Use your own stack.

## 12. Pattern recognition

**The pattern:** lowest common ancestor for many questions. Same level first, then the longest jumps that keep the two apart.

**Signals in the problem statement:**

- "Common boss", "common ancestor", "where do the two ways meet?".
- A question about the way between two nodes of a tree. This way always has the meeting point as its highest node.
- Many questions on a tree that does not change.
- A yes-or-no test on the way up that changes only once.

**Related problems in this list:**

- [[cses-company-queries-i|Company Queries I]]: the table of jumps, explained from the beginning.
- [[cses-distance-queries|Distance Queries]]: the meeting point gives the length of the way.
- [[cses-counting-paths|Counting Paths]]: many ways at once, each split at its meeting point.
- [[cses-path-queries-ii|Path Queries II]]: the largest value on a way, with changing values.
- [[nc-lca-of-a-bst|Lowest Common Ancestor of a BST]]: one question, and the order of the values shows the way.

**Takeaway:** search for the last place where the two ways are still different. The answer is one step above.

## 13. 60-second revision card

**Key insight:** from the same level, going up gives "different, different, …, same, same, …". Jump as long as the result is still different, longest jump first.

**Invariant:** before the round for j, the meeting point is between 1 and 2^(j+1) levels above a and b.

**Complexity:** O((n + q) · log n) time, O(n · log n) space with 18 rows, about 14.4 MB.

**Code skeleton:**

```java title="Company Queries II, compact"
import java.io.*;

public class Main {
    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] up = new int[18][n + 1];
        int[] depth = new int[n + 1];
        for (int x = 2; x <= n; x++) depth[x] = depth[up[0][x] = next(in)] + 1;
        for (int j = 1; j < 18; j++) {
            for (int x = 1; x <= n; x++) up[j][x] = up[j - 1][up[j - 1][x]];
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in);
            for (int j = 17; j >= 0; j--) {                 // the deeper one up to the same level
                if (depth[a] - depth[b] >= 1 << j) a = up[j][a];
                if (depth[b] - depth[a] >= 1 << j) b = up[j][b];
            }
            for (int j = 17; j >= 0; j--) {                 // both up to one level below the meeting point
                if (up[j][a] != up[j][b]) {
                    a = up[j][a];
                    b = up[j][b];
                }
            }
            out.append(a == b ? a : up[0][a]).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Bring the deeper one up first.
- Check a = b before the second loop, or at the end.
- The second loop goes from long to short.
- "Same" means don't jump.

**What to say in one breath:** "I store the jumps of length 1, 2, 4 and so on. I bring the deeper person to the level of the other one. If they are the same now, that's the answer. If not, I go from long to short jumps, and both jump whenever they land on different people. In the end they stand directly below the meeting point, so I print the boss."
