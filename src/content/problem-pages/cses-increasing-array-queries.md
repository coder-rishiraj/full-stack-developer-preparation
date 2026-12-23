---
problemId: cses-increasing-array-queries
title: Increasing Array Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2416
difficulty: hard
patterns: [range-queries, monotonic-stack, offline-queries, prefix-sums, segment-tree]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a2-prefix-suffix, a3-lower-upper-bounds, a12-segment-trees]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers and q questions. Each question names a subarray from position a to position b. You may raise a value by one, as often as you like, and each such step is one operation. How many operations does the subarray need at least, so that no value is smaller than the value before it? The questions do not change the array: each one starts again from the original values.

**Example 1** (the CSES example)

```text
Input                 Output
5 3
2 10 4 2 5
3 5                   2
2 2                   0
1 4                   14
```

For the positions 3 to 5 the values are 4, 2, 5. Raising the 2 to 4 costs 2. A single value needs nothing. For the positions 1 to 4 the values are 2, 10, 4, 2, and they become 2, 10, 10, 10. That costs 6 + 8 = 14.

**Example 2** (an extra example)

- Input: `7 4`, then the array `4 2 6 3 3 7 5`, then the questions `1 7`, `2 5`, `4 6`, `3 3`
- Output: `10`, `6`, `0`, `0`
- Why: the whole array becomes 4, 4, 6, 6, 6, 7, 7, which costs 2 + 3 + 3 + 2 = 10. The part 2, 6, 3, 3 becomes 2, 6, 6, 6 and costs 6. The part 3, 3, 7 is fine as it is.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- 1 ≤ a ≤ b ≤ n, so no subarray is empty.
- "Increasing" allows equal neighbours: each element is at least as large as the previous one.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One question alone is a short loop. The work starts when there are 200,000 of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve one question with a loop. Prove to yourself that no cheaper way exists.
3. Write the raised values for the subarray that starts at position 1 of Example 2. Do the same for the starts 2 and 3. What stays the same?
4. Count the steps of your loop for n = q = 200,000.
5. Test with an array that is already in order, with a falling one, and with equal values.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After raising, the subarray looks like a staircase. Each step has the height of one value that was not raised. Which values are these? Do you need to visit the other ones?

> [!HINT] Hint 2: the kind of tool you need
> Nobody forces you to answer the questions in the given order. Read them all, and handle them by their start position, from right to left. If you know the staircase for the start i + 1, what does the value at position i change? A stack can hold the starts of the steps.

> [!HINT] Hint 3: almost the whole plan
> Go from right to left. Remove all positions from the stack whose value is at most x[i], then push i. The place below i on the stack is the first larger value on the right. Store `cost[i]`: the operations for the whole rest of the array when it starts at i. For a question a to b, find the last stack position p with p ≤ b by binary search. The answer is `cost[a] - cost[p]`, plus the operations that lift the places p to b to the height x[p]. Prefix sums give the latter in one step.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, 0, 14
- [ ] An array that is already in order gives 0 for every question
- [ ] `1000000000 1 1 1` gives 2999999997
- [ ] A question that ends in the middle of a step of the staircase is right
- [ ] The answers are printed in the order of the input

## 3. Interview script: understand the problem (≈4 min)

**Me:** I can only raise values, never lower them?

**Interviewer:** Right. One operation adds one to one element.

**Me:** And equal neighbours are fine, so 3, 3, 7 costs nothing?

**Interviewer:** Yes. Each element must be at least the previous one.

**Me:** Does a question change the array for the next question?

**Interviewer:** No. Every question looks at the original array.

**Me:** Let me do one by hand: 4, 2, 6, 3, 3, 7, 5. The 4 stays. The 2 must become at least 4. The 6 stays. Both 3s must become at least 6. The 7 stays, and the 5 must become 7.

```text
place              1   2   3   4   5   6   7
value              4   2   6   3   3   7   5
raised to          4   4   6   6   6   7   7
operations         0   2   0   3   3   0   2      total 10
```

**Me:** So every value goes up to the largest value seen so far. Can it be cheaper? The final value at place j must be at least the final value at every earlier place i. And that one is at least x[i]. So place j ends at least as high as the largest value among the places a to j. This height is also enough, since a running maximum never falls. So the minimum is exactly this.

**Interviewer:** Good. That settles one question. And 200,000?

**Me:** I can't reuse the result from place 1 directly. If I start at place 2, the 4 is missing, and the 2 stays 2. So the start matters, and there are up to n different starts. That is the difficulty.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | A loop per question can take n · q = 4 · 10^10 steps. I need roughly log n steps per question. |
| x_i ≤ 10^9 | One place can need almost 10^9 operations, and all places together almost 2 · 10^14. The answers need `long`. |
| 1 ≤ a ≤ b ≤ n | No empty subarray, no swapped ends. |
| Time limit 1 s | Up to 600,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only raising, by one per operation | The final height of each place is the running maximum. |
| Equal neighbours are allowed | A value equal to the running maximum costs nothing. |
| Questions don't change the array | I may answer them in any order that helps me. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All questions are known before I must answer the first one | The input is one file, so I can read everything first. This is called working **offline**. |
| The answers are printed in the order of the input | I must store them and print them at the end. |

### Edge cases I will keep in mind

- One value.
- A subarray that is already in order.
- A falling array: the first value decides everything.
- Equal largest values.
- The same start in several questions.
- An answer above the limit of `int`.

## 4. Think out loud: from first idea to best solution

> "One question is a running maximum. The raised subarray is a staircase, and only the values that start a step matter. I can jump from step to step, but there can be many steps. So I look at how the staircase changes when the start moves one place to the left. The new value flattens a few steps, and everything behind them stays. This tells me to go from right to left, and to keep what I already know about the rest of the array."

All programs use the input of Example 2 in their dry runs.

### Approach 1: Scan each subarray (too slow)

#### What I say out loud

> "For each question I walk from a to b. I keep the largest value so far. Each place costs the difference between this maximum and its own value."

#### Intuition

This is the calculation from my hand example. The proof above says that the running maximum is the cheapest possible height, so I add up the gaps.

#### Algorithm

1. Read the array into places 1 to n.
2. For a question, set `high = x[a]` and `operations = 0`.
3. For each place i from a to b: raise `high` to x[i] if x[i] is larger. Add `high - x[i]`.
4. Print `operations`.

#### Why it is correct

- **It is enough:** the running maximum never falls, so the raised values are in order. No value is lowered, because the maximum includes the value itself.
- **It is necessary:** in any valid result, place j is at least as high as each earlier place i in the subarray, and place i is at least x[i]. So place j is at least the maximum of x[a..j].

Both together say that each place needs exactly `high - x[i]` operations.

#### Dry run

The question `1 7`:

| i | x[i] | `high` | Added | `operations` |
|---|---|---|---|---|
| 1 | 4 | 4 | 0 | 0 |
| 2 | 2 | 4 | 2 | 2 |
| 3 | 6 | 6 | 0 | 2 |
| 4 | 3 | 6 | 3 | 5 |
| 5 | 3 | 6 | 3 | 8 |
| 6 | 7 | 7 | 0 | 8 |
| 7 | 5 | 7 | 2 | 10 |

The question `2 5`:

| i | x[i] | `high` | Added | `operations` |
|---|---|---|---|---|
| 2 | 2 | 2 | 0 | 0 |
| 3 | 6 | 6 | 0 | 0 |
| 4 | 3 | 6 | 3 | 3 |
| 5 | 3 | 6 | 3 | 6 |

The other two questions add only zeros. The output is `10 6 0 0`. Notice that the places 3 to 5 were raised in the same way in both tables.

#### Java code

```java title="Approach 1: scan each subarray (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(scan(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The operations for x[a..b]: every value is raised to the largest value seen so far. */
    static long scan(int[] x, int a, int b) {
        int high = x[a];
        long operations = 0;
        for (int i = a; i <= b; i++) {
            high = Math.max(high, x[i]);
            operations += high - x[i];
        }
        return operations;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. All answers are collected and printed once.

#### Time complexity

**O(n · q)** in the worst case: each question takes b − a + 1 steps. For the largest input that is 4 · 10^10 steps. With a rough 10^8 simple steps per second, it would take several minutes.

#### Space complexity

**O(1)** besides the array. The text of the output needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "Inside a step of the staircase I add up many differences to the same height. The sum of 'height minus value' over a stretch is height times length, minus the sum of the values. Prefix sums give me that sum in one subtraction. So I only have to visit the places where a new step begins."

### Approach 2: Jump from step to step (too slow for rising arrays)

#### What I say out loud

> "A step begins at a value that is larger than everything before it. I call such a place a leader. The next leader after place i is the first place to the right with a larger value. I compute this place once for every i. Then a question jumps from leader to leader."

#### Intuition

For every place, `next[i]` is the first place on the right with a larger value, or n + 1 if there is none. The lesson [[a5-next-greater-smaller|Next greater element]] is about this. Here are all jumps for the example. Place 8 is a wall behind the array.

```mermaid title="next[i]: the first larger value on the right"
flowchart LR
    P1["1: value 4"] --> P3["3: value 6"]
    P2["2: value 2"] --> P3
    P3 --> P6["6: value 7"]
    P4["4: value 3"] --> P6
    P5["5: value 3"] --> P6
    P6 --> P8["8: wall"]
    P7["7: value 5"] --> P8
```

Read it like this: start at place 1 and follow the arrows. You visit 1, 3, 6. These are the places that keep their value in the hand example. Notice also that the ways from 1 and from 2 meet at place 3 and are the same from there on. This will matter later.

#### Algorithm

1. Compute the prefix sums `sum[i] = x[1] + … + x[i]`.
2. Compute `next[i]` from right to left. Try j = i + 1. While x[j] is not larger than x[i], jump on to `next[j]`.
3. For a question, start at the leader i = a. The step reaches to `end`, which is `next[i] - 1` or b, whichever is smaller.
4. Add `x[i] · (end - i + 1) - (sum[end] - sum[i - 1])`. Go on with `next[i]` while it is at most b.

#### Why it is correct

- **The leaders:** from a leader i on, the running maximum stays x[i] until a larger value comes. The first such place is `next[i]`. So the leaders of the subarray are a, `next[a]`, `next[next[a]]`, and so on, up to b.
- **The costs:** all places of a step get the height of its leader. The formula adds "height minus value" for all of them at once.
- **Computing `next`:** if x[j] ≤ x[i], then all places between j and `next[j]` hold values of at most x[j], so also at most x[i]. None of them can be the answer, and I may skip them.

#### Dry run

`next` for the places 1 to 7 is `3 3 6 6 6 8 8`, and the prefix sums are `4 6 12 15 18 25 30`.

| Question | Leader | Height | `end` | Operations of the step | Total |
|---|---|---|---|---|---|
| `1 7` | 1 | 4 | 2 | 4 · 2 − 6 = 2 | 2 |
| | 3 | 6 | 5 | 6 · 3 − 12 = 6 | 8 |
| | 6 | 7 | 7 | 7 · 2 − 12 = 2 | 10 |
| `2 5` | 2 | 2 | 2 | 0 | 0 |
| | 3 | 6 | 5 | 6 | 6 |
| `4 6` | 4 | 3 | 5 | 3 · 2 − 6 = 0 | 0 |
| | 6 | 7 | 6 | 0, cut off at b = 6 | 0 |
| `3 3` | 3 | 6 | 3 | 0, cut off at b = 3 | 0 |

The output is `10 6 0 0`.

#### Java code

```java title="Approach 2: jump from step to step (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            sum[i] = sum[i - 1] + x[i];
        }
        int[] next = new int[n + 1];                        // the first larger value on the right, or n + 1
        for (int i = n; i >= 1; i--) {
            int j = i + 1;
            while (j <= n && x[j] <= x[i]) j = next[j];
            next[i] = j;
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in);
            out.append(jump(x, sum, next, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The operations for x[a..b], one step for each leader. */
    static long jump(int[] x, long[] sum, int[] next, int a, int b) {
        long operations = 0;
        for (int i = a; i <= b; i = next[i]) {
            int end = Math.min(next[i] - 1, b);             // the stretch i..end gets the height x[i]
            operations += (long) x[i] * (end - i + 1) - (sum[end] - sum[i - 1]);
        }
        return operations;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · L)**, where L is the largest number of leaders in a subarray.

- Computing `next` is O(n) in total. When place i skips over j, no later place ever looks at j again, because it would jump over i or stop at i.
- L can be n. In a rising array each value is a leader. With 200,000 long questions that is again 4 · 10^10 jumps.

With random values this program is fast. In a random array of 200,000 values, 1,000 long questions had 10.5 leaders on average and 16 at the most. So a test with random numbers does not show the problem. A test with rising numbers does.

#### Space complexity

**O(n)** for `next` and the prefix sums.

#### The bridge to the next approach

> "The dry run shows the waste. The questions 1 to 7 and 2 to 5 both computed the step at place 3. If two ways meet, they are the same from there on. So let me not start from zero for every question. I keep the whole raised array for one start, and I ask how it changes when the start moves one place to the left."

### Approach 3: Keep the raised array in a segment tree

#### What I say out loud

> "I move the start i from right to left and keep the raised array for the start i. When a new value x[i] comes in front, it raises all places up to the next larger value to its own height. Behind that place, nothing changes. So one move is: set a range to one height. A question is: sum of a range. A segment tree does both in O(log n)."

#### Intuition

Here is the raised array for every start. The brackets show the part that is set in this move.

```text
place         1    2    3    4    5    6    7
value         4    2    6    3    3    7    5
start 7       .    .    .    .    .    .   [5]
start 6       .    .    .    .    .   [7    7]
start 5       .    .    .    .   [3]   7    7
start 4       .    .    .   [3    3]   7    7      question 4 6
start 3       .    .   [6    6    6]   7    7      question 3 3
start 2       .   [2]   6    6    6    7    7      question 2 5
start 1      [4    4]   6    6    6    7    7      question 1 7
```

Notice that each row is right for every question with this start, whatever b is. The reason is that the height of a place depends only on the values before it. So b cuts off the row and changes nothing to its left.

For this I sort the questions by their start. No real sorting is needed: I keep a chain of questions for each start, as in a hash table with n buckets.

The **segment tree** is a binary tree over the places. Each node stores the sum of a block, and a range is put together from O(log n) blocks. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] explains it from the beginning. To set a whole range quickly, a node that lies completely inside the range takes a note: "everything below me has the height h". The children get this note only when somebody needs them. This is called **lazy propagation**, and [[cses-range-updates-and-sums|Range Updates and Sums]] teaches it.

#### Algorithm

1. Read everything. Build a chain of questions for each start.
2. For i from n down to 1: compute `next[i]`, and set the places i to `next[i] - 1` to the height x[i].
3. For each question with a = i: the answer is the sum of the raised heights from i to b, minus the sum of the original values from i to b.
4. Print the answers in the order of the input.

#### Why it is correct

**Invariant:** after the move for i, each place j ≥ i holds the maximum of x[i..j].

Before the move, place j > i holds the maximum of x[i + 1..j]. The new maximum is the larger one of this and x[i]. For j before `next[i]`, all values are at most x[i], so the result is x[i]. From `next[i]` on, the old maximum already contains x[`next[i]`], which is larger than x[i], so nothing changes. That is exactly what the move does.

The invariant gives the raised heights for each question that starts at i. The operations are the raised sum minus the original sum.

#### Dry run

| i | `next[i]` | Set | Raised array from i on | Questions with this start |
|---|---|---|---|---|
| 7 | 8 | 7..7 to 5 | `5` | |
| 6 | 8 | 6..7 to 7 | `7 7` | |
| 5 | 6 | 5..5 to 3 | `3 7 7` | |
| 4 | 6 | 4..5 to 3 | `3 3 7 7` | `4 6`: 13 − 13 = 0 |
| 3 | 6 | 3..5 to 6 | `6 6 6 7 7` | `3 3`: 6 − 6 = 0 |
| 2 | 3 | 2..2 to 2 | `2 6 6 6 7 7` | `2 5`: 20 − 14 = 6 |
| 1 | 3 | 1..2 to 4 | `4 4 6 6 6 7 7` | `1 7`: 40 − 30 = 10 |

And this is a look inside the tree. The tree has 8 leaves, and place 8 is unused. The setting of 3..5 to 6 stops at two nodes: node 5 for the places 3 and 4, and leaf 12 for place 5.

```text
after the move for i = 3
node 1 (1..8)                        32
nodes 2, 3                 12                  20
nodes 4 to 7           0      12*          13       7
leaves 8 to 15       0   0   0*  3*      6   7    7   0
place                1   2   3   4       5   6    7   8

* node 5 has the note "height 6". Its leaves 10 and 11 still hold
  the old values 0 and 3.
```

The question `3 3` needs leaf 10. On the way down, node 5 hands its note to its children, and the leaves 10 and 11 become 6 and 6. Only then leaf 10 is read. The output, in the order of the input, is `10 6 0 0`.

#### Java code

```java title="Approach 3: raised array in a segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            sum[i] = sum[i - 1] + x[i];
        }
        int[] end = new int[q], first = new int[n + 1], later = new int[q];
        for (int k = 0; k < q; k++) {
            int a = read(in);
            end[k] = read(in);
            later[k] = first[a];                            // chain of the queries with the same start
            first[a] = k + 1;                               // query number + 1, so 0 means "no more"
        }

        int leaves = 1;
        while (leaves < n) leaves *= 2;
        long[] total = new long[2 * leaves];                // sum of the raised heights in the block of a node
        int[] pending = new int[2 * leaves];                // a height the children have not received yet, or 0
        int[] next = new int[n + 1];
        long[] answer = new long[q];
        for (int i = n; i >= 1; i--) {
            int j = i + 1;
            while (j <= n && x[j] <= x[i]) j = next[j];
            next[i] = j;
            set(total, pending, 1, 1, leaves, i, j - 1, x[i]);
            for (int k = first[i] - 1; k >= 0; k = later[k] - 1) {
                answer[k] = get(total, pending, 1, 1, leaves, i, end[k]) - (sum[end[k]] - sum[i - 1]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (long value : answer) out.append(value).append('\n');
        System.out.print(out);
    }

    /** Gives the places l..r the height h. Node v covers the places from..to. */
    static void set(long[] total, int[] pending, int v, int from, int to, int l, int r, int h) {
        if (r < from || to < l) return;
        if (l <= from && to <= r) {
            total[v] = (long) h * (to - from + 1);
            pending[v] = h;
            return;
        }
        int mid = (from + to) / 2;
        push(total, pending, v, mid - from + 1);
        set(total, pending, 2 * v, from, mid, l, r, h);
        set(total, pending, 2 * v + 1, mid + 1, to, l, r, h);
        total[v] = total[2 * v] + total[2 * v + 1];
    }

    /** The sum of the heights in the places l..r. */
    static long get(long[] total, int[] pending, int v, int from, int to, int l, int r) {
        if (r < from || to < l) return 0;
        if (l <= from && to <= r) return total[v];
        int mid = (from + to) / 2;
        push(total, pending, v, mid - from + 1);
        return get(total, pending, 2 * v, from, mid, l, r) + get(total, pending, 2 * v + 1, mid + 1, to, l, r);
    }

    /** Hands a waiting height on to both children; each of them covers half places. */
    static void push(long[] total, int[] pending, int v, int half) {
        if (pending[v] == 0) return;
        for (int child = 2 * v; child <= 2 * v + 1; child++) {
            total[child] = (long) pending[v] * half;
            pending[child] = pending[v];
        }
        pending[v] = 0;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The value 0 can mean "no note" because all heights are at least 1. The recursion is only as deep as the tree, at most 19 calls here.

#### Time complexity

**O((n + q) log n).** There are n range settings and q range sums. Each of them visits a few nodes per level, and the tree has 19 levels for n = 200,000. So it is roughly 4 · 10^5 times a few dozen steps, some 10^7.

#### Space complexity

**O(n + q)**: two arrays with 524,288 entries for the tree (about 6.3 MB), and a few arrays for the places and the questions.

#### The bridge to the next approach

> "This would pass. But the tree can do much more than I use. The moves are special: each one covers complete old steps, from the front. So the staircase behaves like a stack. And the part behind the first step never changes. Its costs were already computed when the start was there. I can store them in one number per place."

### Approach 4: Stack, suffix costs and binary search (recommended)

#### What I say out loud

> "I go from right to left and keep the leaders on a stack. For each place I store `cost[i]`: the operations for the whole array from i to the end. For a question a to b, I find the last leader p that is not behind b. Up to p, all steps are complete, and they cost `cost[a] - cost[p]`. The step of p is cut off at b, and I compute it with prefix sums."

#### Intuition

**The stack.** When x[i] comes, all leaders with a value of at most x[i] disappear, because x[i] now covers them. They were at the front of the staircase, so they are on top of the stack. This is a [[a5-monotonic-stack|monotonic stack]]: from top to bottom the values rise, and the places too.

```text
i = 7   value 5    wall 7
i = 6   value 7    wall 6              7 is removed, 5 <= 7
i = 5   value 3    wall 6 5
i = 4   value 3    wall 6 4            5 is removed, 3 <= 3
i = 3   value 6    wall 6 3            4 is removed, 3 <= 6
i = 2   value 2    wall 6 3 2
i = 1   value 4    wall 6 3 1          2 is removed, 2 <= 4
                        ^ top is on the right
```

Compare the last row with the hand example: 1, 3, 6 are the places that keep their value.

**The suffix costs.** After place i comes its step, and then the staircase that begins at `next[i]`. So:

`cost[i]` = operations of the step i..`next[i] - 1`, plus `cost[next[i]]`

**A question.** Take `1 7`, so a = 1, b = 7. The leaders are 1, 3, 6. The last one with place ≤ 7 is p = 6.

```text
cost[1] = 10    [ 1 .. 2 ][ 3 ... 5 ][ 6 .. 7 ]
cost[6] =  2                         [ 6 .. 7 ]
difference  8   [ 1 .. 2 ][ 3 ... 5 ]                complete steps
cut step    2                        [ 6 .. b ]      b = 7
```

Notice that `cost[6]` reaches to the end of the array, and b usually does not. That is why I first remove the whole tail and then add the last step only up to b.

#### Algorithm

1. Read everything. Compute prefix sums, and a chain of questions for each start.
2. Put n + 1 at the bottom of the stack. This is the wall, and `cost[n + 1]` is 0.
3. For i from n down to 1:
   - Remove places from the top while their value is at most x[i]. Never remove the wall.
   - The top is now `next[i]`. Compute `cost[i]`, and push i.
   - For each question with a = i, find the largest place p ≤ b on the stack with a binary search. Store `cost[i] - cost[p]` plus the operations that lift p..b to x[p].
4. Print the answers in the order of the input.

#### Why it is correct

**Invariant:** after the push of i, the stack holds the leaders of the subarray i..n, with i on top and the wall at the bottom.

- **New start:** a place j > i is a leader for the start i if it was one for i + 1 and its value is larger than x[i]. The values on the stack rise from top to bottom. So the places to remove are all on top, and I can stop at the first larger value.
- **The end b does not matter for leaders:** whether j is a leader depends only on the values between i and j. So the leaders of a..b are the stack places that are at most b.
- **The costs:** let p be the last leader up to b. The way of leaders from a goes through p. So `cost[a]` consists of all steps before p, plus `cost[p]`. The difference is the cost of the complete steps before p. All places from p to b get the height x[p], because no new leader comes up to b.
- **The binary search:** the places on the stack fall from bottom to top. So "place ≤ b" is false for the lower part and true for the upper part. The search finds the first true one. The top is a itself, so there is always one.

**The 30-second version to say to the interviewer:**

> "The cheapest result raises each value to the running maximum. That gives a staircase, and the places that start a step are the leaders. I go from right to left and keep the leaders on a stack. A new value removes the smaller or equal ones in front. For each place I store the cost of the whole suffix: its own step plus the suffix cost of the next leader. For a question, I search the last leader p up to b. Cost of a minus cost of p gives the complete steps, and the step from p to b is one formula with prefix sums."

#### Dry run

The stack is written from bottom to top, without the wall 8.

| i | x[i] | Stack after the push | `next` | Own step | `cost[i]` | Questions |
|---|---|---|---|---|---|---|
| 7 | 5 | `7` | 8 | 0 | 0 | |
| 6 | 7 | `6` | 8 | 2 | 2 | |
| 5 | 3 | `6 5` | 6 | 0 | 2 | |
| 4 | 3 | `6 4` | 6 | 0 | 2 | `4 6`: p = 6, 2 − 2 + 0 = 0 |
| 3 | 6 | `6 3` | 6 | 6 | 8 | `3 3`: p = 3, 8 − 8 + 0 = 0 |
| 2 | 2 | `6 3 2` | 3 | 0 | 8 | `2 5`: p = 3, 8 − 8 + 6 = 6 |
| 1 | 4 | `6 3 1` | 3 | 2 | 10 | `1 7`: p = 6, 10 − 2 + 2 = 10 |

The question `4 6` shows the cut: `cost[6]` is 2 because of place 7, but the question ends at place 6. So the tail is removed, and the step 6..6 costs 0. The output is `10 6 0 0`.

#### Java code

```java title="Approach 4: stack, suffix costs and binary search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            sum[i] = sum[i - 1] + x[i];
        }
        int[] end = new int[q], first = new int[n + 1], later = new int[q];
        for (int k = 0; k < q; k++) {
            int a = read(in);
            end[k] = read(in);
            later[k] = first[a];                            // chain of the queries with the same start
            first[a] = k + 1;                               // query number + 1, so 0 means "no more"
        }

        int[] stack = new int[n + 1];                       // the leaders when the subarray starts at i
        stack[0] = n + 1;                                   // a wall behind the array
        int top = 0;
        long[] cost = new long[n + 2];                      // cost[i] = operations for x[i..n]
        long[] answer = new long[q];
        for (int i = n; i >= 1; i--) {
            while (top > 0 && x[stack[top]] <= x[i]) top--; // these places are now below x[i]
            int next = stack[top];                          // the first larger value, or the wall
            cost[i] = raise(x, sum, i, next - 1) + cost[next];
            stack[++top] = i;
            for (int k = first[i] - 1; k >= 0; k = later[k] - 1) {
                int last = lastLeader(stack, top, end[k]);
                answer[k] = cost[i] - cost[last] + raise(x, sum, last, end[k]);
            }
        }

        StringBuilder out = new StringBuilder();
        for (long value : answer) out.append(value).append('\n');
        System.out.print(out);
    }

    /** The operations that lift all places i..to to the height x[i]. */
    static long raise(int[] x, long[] sum, int i, int to) {
        return (long) x[i] * (to - i + 1) - (sum[to] - sum[i - 1]);
    }

    /** The largest place on the stack that is at most b. The places fall from the bottom to the top. */
    static int lastLeader(int[] stack, int top, int b) {
        int low = 1, high = top;                            // stack[top] = a is at most b
        while (low < high) {
            int mid = (low + high) / 2;
            if (stack[mid] <= b) high = mid;
            else low = mid + 1;
        }
        return stack[low];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q log n).** Each place is pushed once and removed at most once, so the stack costs O(n) in total. Each question does one binary search over at most n places, which is at most 18 halvings for n = 200,000. That is about 200,000 · 18 = 3.6 · 10^6 search steps.

On my laptop, the whole program took about 0.1 to 0.15 seconds for n = q = 200,000, with random, rising and falling values. This includes the start of Java. These are times of one laptop, and other machines differ. Approach 3 took about 0.15 to 0.3 seconds there.

#### Space complexity

**O(n + q)**: a stack, prefix sums and suffix costs for the places, and three arrays for the questions.

#### The bridge to the alternative

> "This needs all questions in advance. If they come one at a time, the stack for an old start is gone. But the arrows to the next leader stay the same for ever, and the suffix costs too. So I only need another way to find the last leader up to b."

### Alternative: Jump table for questions that come one at a time

#### What I say out loud

> "I keep the suffix costs. To find the last leader up to b, I jump along the arrows in big steps: 2^r arrows at once. I store the target of 1, 2, 4, 8, … arrows for every place."

#### Intuition

This is **binary lifting**. [[cses-company-queries-i|Company Queries I]] introduces it. In short: `up[0][i]` is the next leader, and two jumps of 2^(r − 1) make one jump of 2^r. Then any number of arrows is a sum of a few powers of two.

```text
place            1   2   3   4   5   6   7   8
after 1 arrow    3   3   6   6   6   8   8   8
after 2 arrows   6   6   8   8   8   8   8   8
after 4 arrows   8   8   8   8   8   8   8   8
```

The wall 8 leads to itself, so a jump that is too long also ends at 8. Notice the last row: no place has more than three arrows before the wall, so four arrows always end there.

#### Algorithm

1. Compute `up[0]` and `cost` from right to left. The first larger value is found by jumping along `up[0]`, as in Approach 2.
2. Fill `up[r][i] = up[r - 1][up[r - 1][i]]`.
3. For a question, start with `last = a`. For r from the largest to 0: if `up[r][last]` is at most b, go there.
4. Print `cost[a] - cost[last]` plus the operations for `last`..b.

#### Why it is correct

The places on the way from a only grow, so "at most b" is true for the first few arrows and false for all later ones. Let t be the number of arrows that stay inside. The loop builds t from its powers of two, from the largest to the smallest. A jump is taken exactly if it still fits. In the end, one more arrow would pass b. So `last` is the last leader up to b, and the formula is the one from Approach 4.

#### Dry run

`cost` for the places 1 to 7 is `10 8 8 2 2 2 0`.

| Question | 4 arrows | 2 arrows | 1 arrow | `last` | Answer |
|---|---|---|---|---|---|
| `1 7` | 1 → 8, too far | 1 → 6, take | 6 → 8, too far | 6 | 10 − 2 + 2 = 10 |
| `2 5` | 2 → 8, too far | 2 → 6, too far | 2 → 3, take | 3 | 8 − 8 + 6 = 6 |
| `4 6` | 4 → 8, too far | 4 → 8, too far | 4 → 6, take | 6 | 2 − 2 + 0 = 0 |
| `3 3` | 3 → 8, too far | 3 → 8, too far | 3 → 6, too far | 3 | 8 − 8 + 0 = 0 |

The output is `10 6 0 0`.

#### Java code

```java title="Alternative: jump table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        long[] sum = new long[n + 1];                       // sum[i] = x[1] + ... + x[i]
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            sum[i] = sum[i - 1] + x[i];
        }
        int rows = 1;
        while (1 << rows <= n) rows++;                      // no way has more than n jumps
        int[][] up = new int[rows][n + 2];                  // up[r][i] = the place after 2^r jumps from i
        long[] cost = new long[n + 2];                      // cost[i] = operations for x[i..n]
        for (int r = 0; r < rows; r++) up[r][n + 1] = n + 1;    // the wall leads to itself
        for (int i = n; i >= 1; i--) {
            int j = i + 1;
            while (j <= n && x[j] <= x[i]) j = up[0][j];
            up[0][i] = j;
            cost[i] = raise(x, sum, i, j - 1) + cost[j];
            for (int r = 1; r < rows; r++) up[r][i] = up[r - 1][up[r - 1][i]];
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int a = read(in), b = read(in), last = a;
            for (int r = rows - 1; r >= 0; r--) {
                if (up[r][last] <= b) last = up[r][last];   // the long jump stays inside: take it
            }
            out.append(cost[a] - cost[last] + raise(x, sum, last, b)).append('\n');
        }
        System.out.print(out);
    }

    /** The operations that lift all places i..to to the height x[i]. */
    static long raise(int[] x, long[] sum, int i, int to) {
        return (long) x[i] * (to - i + 1) - (sum[to] - sum[i - 1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) log n).** The table has 18 rows for n = 200,000, and each question looks at one entry per row.

#### Space complexity

**O(n log n)**: 18 · 200,002 `int` values, about 14.4 MB. The memory limit is 512 MB, so that is fine.

## 5. Comparison table

n = length of the array, q = number of questions, L = the largest number of leaders in a subarray (between 1 and n). No approach uses randomness.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Scan each subarray | O(q + sum of the lengths) | O(n · q) | O(1) |
| 2. Jump from step to step | O(n + q · L); L is small for random values | O(n · q) | O(n) |
| 3. Raised array in a segment tree | O((n + q) log n) | O((n + q) log n) | O(n + q) |
| 4. Stack, suffix costs, binary search | O(n + q log n) | O(n + q log n) | O(n + q) |
| Alternative: jump table | O((n + q) log n) | O((n + q) log n) | O(n log n) |

The array and the output are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Scan each subarray | Shows the rule in five lines | Up to 4 · 10^10 steps | As a start, and to test the others |
| 2. Jump from step to step | Short, answers at once, fast on random data | A rising array makes it slow | If the number of leaders is known to be small |
| 3. Segment tree | The idea needs no trick with costs | The longest code, lazy notes are easy to get wrong | If you see the range setting first |
| 4. Stack and binary search | Little code, little memory, fastest here | Needs all questions in advance | The answer in an interview |
| Alternative: jump table | Answers questions one at a time | More memory | If the questions are not known in advance |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the running maximum and its proof. Then draw the staircase for two neighbouring starts. The stack can be seen in this picture.

**Is it optimal?** In the worst case a correct program must read essentially the whole input, so O(n + q) is a lower bound. Approach 4 adds a factor of log n for the questions. One can remove it with a union-find structure or a constant-time range maximum, but 18 steps per question are not worth that.

**When another one is better in practice:** the jump table, if a question must be answered before the next one is known.

**Where to stop:** after Approach 4. Mention the jump table in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I use places 1 to n, and n + 1 is a wall. The wall has cost 0. It is never removed, because the loop stops at `top > 0`."

> "The questions are chained by their start. `first[a]` is the number of a question plus one, so 0 can mean 'none'."

> "I pop while the value is smaller *or equal*. Then the stack holds only strictly larger values, as I defined leaders."

> "`raise` is the one formula that I need twice: once for a complete step, and once for the step that is cut off at b. The cast to `long` comes before the multiplication."

> "The binary search looks for the smallest index with a place of at most b. The top index always works, so it is the start value of `high`."

### Testing out loud

**A normal case, Example 1 (`2 10 4 2 5`):** the stack after place 3 is `5 3`, and `cost[3]` is 2. The question `3 5` finds p = 5: 2 − 0 + 0 = 2. After place 2 the stack is `2`, and `cost[2]` is 19. The question `2 2` gives 19 − 19 + 0 = 0. After place 1 the stack is `2 1`. The question `1 4` finds p = 2: 19 − 19 + 14 = 14. It prints `2 0 14`. Correct.

**One value, `7` with `1 1`:** `cost[1]` is 0 and p = 1. It prints `0`. Correct.

**Already in order, `1 2 2 5` with `1 4` and `2 3`:** all costs are 0. For the start 1 the stack is `4 2 1`, since the first of the two 2s removed the other one. It prints `0 0`. Correct.

**A falling array, `9 4 4 1` with `1 4`, `2 4`, `1 2`:** for the start 1 the stack holds only place 1. So p is 1 for each b. The question `1 4` costs 9 · 4 − 18 = 18, and `1 2` costs 18 − 13 = 5. For the start 2 it is 4 · 3 − 9 = 3. It prints `18 3 5`. Correct.

**Equal largest values, `5 3 5 4` with `1 4` and `2 4`:** the first 5 removes the second 5, and the whole array is one step with 5 · 4 − 17 = 3. For the start 2, the last leader is 3, and the answer is 1 − 1 + 1 = 1. It prints `3 1`. Correct.

**The same start several times, Example 2 with `2 5`, `2 5`, `2 3`:** the chain of place 2 has three questions. They are handled in reverse order and stored under their own numbers. It prints `6 6 0`. Correct.

**An answer above `int`, `1000000000 1 1 1` with `1 4`:** 4 · 10^9 − 1,000,000,003 = 2,999,999,997. It prints `2999999997`. Correct.

**Official tests:** the site stores one small CSES test for this problem, with n = q = 100. All programs on this page pass it. As that is little, I also compared them with a separate loop for every subarray of small random arrays. Approaches 3 and 4 and the alternative ran with n = q = 200,000 too, with random, rising, falling and equal values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Only raising, equal neighbours allowed, original array each time |
| Rule and proof | 4 min | Running maximum, why it is necessary |
| First improvements | 5 min | Prefix sums per step, next larger value |
| The picture for two starts | 8 min | From right to left, stack, suffix costs |
| Code | 10 min | Chains, stack, `raise`, binary search |
| Test | 5 min | Example 1, cut step, large values |
| Challenges and follow-ups | 7 min | Equal values, one question at a time |
| Reserve | 2 min | |

**Where the time should go:** into the picture of the raised rows for the starts 3, 2 and 1. It shows both the stack and the reason why old costs can be reused.

**If you get stuck:**

1. Write the raised array for two neighbouring starts, one below the other, and mark what changed.
2. If the stack does not come to mind, say "I set a range to one height and ask for sums". That is the segment tree, a correct solution.
3. If the formula with the costs is wrong, take a question whose b lies in the middle of a step. The tail behind b must not be counted.

## 9. Interviewer challenges

### About the method

#### Why can't you use the raised array of the whole array, with prefix sums over it?

**What they are testing:** whether you see why the start matters.

**How to reason:** find a place whose height depends on a value before a.

**What I say:** "Because values before a are not part of the subarray. In 4, 2, 6, …, place 2 is raised to 4 if I start at place 1. If I start at place 2, it stays 2. The end b is different: cutting off places at the right doesn't change heights on the left. So I need one row per start, but not one per end."

**Nuance:** from the first leader that both starts share, the rows are equal. This is what the suffix costs use.

#### What happens if you pop only strictly smaller values?

**What they are testing:** whether you know which details matter.

**How to reason:** then equal values stay as separate steps of the same height. What does that change in the costs?

**What I say:** "Here, nothing. A step of height 5 followed by another step of height 5 costs the same as one long step. I ran this version on my examples, and all answers were the same. The stack gets longer, though."

**Nuance:** in [[cses-visible-buildings-queries|Visible Buildings Queries]] the leaders are counted, not summed. There, the same change gives wrong answers.

#### Your question loop is inside the loop over i. Isn't that O(n · q)?

**What they are testing:** whether you can add up costs over all rounds.

**How to reason:** how often is each question handled in total?

**What I say:** "Each question is in exactly one chain, the one of its start. So over all rounds the inner loop runs q times. In the same way, the loop that removes places runs at most n times in total, since each place is pushed once."

**Nuance:** a single round can be long, for example if all questions start at place 1. Only the total is bounded.

### About other requirements

#### What if I need each answer before I tell you the next question?

**What they are testing:** whether you know which part of the solution depends on the order.

**How to reason:** `cost` and `sum` are fixed arrays. Only the search for p uses the current stack.

**What I say:** "Then I replace the search on the stack. The place p is the last leader up to b. With a jump table I find it in 18 steps. There is also a second view: p is the leftmost place of the largest value in a..b. So a table for range maximums gives p in O(1), after O(n log n) preparation."

**Nuance:** the maximum of a..b is a leader, as nothing before it is as large, if I take the leftmost one. After it there is no larger value. So it is the last leader. My large tests use this as a second method, and it gives the same answers. The table is built as in [[cses-static-range-minimum-queries|Static Range Minimum Queries]], with maximums and places.

## 10. Follow-up questions the interviewer might ask

**"What if I may only lower values, by one per operation?"**
Then each value goes down to the smallest value on its right within the subarray. It is the mirrored problem: go from left to right, with the next smaller value on the left. O(n + q log n) time, O(n + q) space.

**"What if the array must become strictly increasing?"**
Subtract i from x[i]. Strictly increasing values x are the same as non-decreasing values x[i] − i, as each step up is at least 1. The differences between raised and original values stay the same. So the same program works on the new array, which may contain negative numbers. O(n + q log n) time.

**"What if I may both raise and lower values?"**
Then the running maximum is no longer the best choice. For one array, a heap gives the minimum in O(n log n) time and O(n) space; see [[cses-increasing-array-ii|Increasing Array II]]. The method for many subarrays does not carry over, because the best height of a place then depends on values to its right too.

**"Print the largest number of operations that a single place needs."**
For each step, that is the leader's value minus the smallest value in the step. Along the arrows, a jump table can store the maximum of these numbers for 2^r steps. The last, cut step needs a range minimum. O((n + q) log n) time, O(n log n) space.

**"What if values can change between the questions?"**
A change can alter many arrows, so the stack and the table are lost. Blocks of the array or a segment tree whose merge walks down (as on [[cses-visible-buildings-queries|Visible Buildings Queries]]) can handle it, in O(log² n) per operation for the tree and with O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the scan with jumps because random tests are fast.** Random arrays have about ten leaders. A rising array has n.
- **Taking `cost[a] - cost[b]`.** It gives `2 0 19` for Example 1 instead of `2 0 14` (verified). `cost[a]` contains the last step up to the end of the array, and `cost[b]` starts a new step at b. On Example 2 this mistake gives the right answers by luck (verified).
- **Answering with the raised array of the start 1.** The values before a must not raise anything.
- **Printing at the time of answering.** The questions are handled by their start, so the answers must be stored first.

### Implementation mistakes

> [!MISTAKE] Forgetting the step that is cut off
> With only `cost[i] - cost[last]`, Example 2 gives `8 0 0 0` instead of `10 6 0 0` (verified). The places from the last leader to b are missing.

- **`int` in the multiplication.** `x[i] * (to - i + 1)` without the cast gives `-1294967299` instead of `2999999997` for `1000000000 1 1 1` (verified). The other operand is a `long`, but the multiplication is done before that.
- **`stack[mid] < b` in the binary search.** Example 1 gives `1 0 14` instead of `2 0 14` (verified): a leader exactly at b is missed.
- **No `Math.min` in Approach 2.** Example 1 gives `2 19 19` instead of `2 0 14` (verified): the last step runs past b.
- **Not handing on the note before reading a child in Approach 3.** Example 2 gives `10 6 0 -6` (verified). Leaf 10 still holds the old 0.
- **Trying the small jumps first in the jump table.** Example 2 gives `8 6 0 0` (verified).

## 12. Pattern recognition

**The pattern:** offline questions with a moving left end, a monotonic stack that holds the leaders, and a stored total for the whole suffix. A range answer is a difference of two suffix totals plus a correction at the end b.

**Signals in the problem statement:**

- Many questions about subarrays, and the array never changes.
- The answer depends on running maximums from a.
- Cutting the subarray at the right changes nothing further left.
- The next larger element decides where a rule stops to apply.

**Related problems in this list:**

- [[cses-increasing-array|Increasing Array]]: the same task for the whole array, only once.
- [[cses-visible-buildings-queries|Visible Buildings Queries]]: the same stack, but the leaders are counted.
- [[nc-daily-temperatures|Daily Temperatures]]: the next larger value alone.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: a stack that tells how far a height reaches.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: the tree of Approach 3 in general form.
- [[cses-distinct-values-queries|Distinct Values Queries]]: also answers questions sorted by one end.

**Takeaway:** if two starts lead to the same tail, compute the tail once, and get the part before it by subtraction.

## 13. 60-second revision card

**Key insight:** each value is raised to the running maximum. The places that keep their value are found by jumping to the next larger value, and ways from different starts merge.

**Invariant:** after the push of i, the stack holds the leaders of the subarray i..n, and `cost[i]` is the number of operations for i..n.

**Complexity:** O(n + q log n) time, O(n + q) space.

**Code skeleton:**

```java title="Increasing Array Queries with a stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in), top = 0;
        int[] x = new int[n + 1], stack = new int[n + 1], end = new int[q], later = new int[q], first = new int[n + 1];
        long[] sum = new long[n + 1], cost = new long[n + 2], answer = new long[q];
        for (int i = 1; i <= n; i++) sum[i] = sum[i - 1] + (x[i] = read(in));
        for (int k = 0; k < q; k++) {
            int a = read(in);
            end[k] = read(in);
            later[k] = first[a];
            first[a] = k + 1;
        }
        stack[0] = n + 1;
        for (int i = n; i >= 1; i--) {
            while (top > 0 && x[stack[top]] <= x[i]) top--;
            cost[i] = raise(x, sum, i, stack[top] - 1) + cost[stack[top]];
            stack[++top] = i;
            for (int k = first[i] - 1; k >= 0; k = later[k] - 1) {
                int low = 1, high = top;
                while (low < high) {
                    int mid = (low + high) / 2;
                    if (stack[mid] <= end[k]) high = mid;
                    else low = mid + 1;
                }
                answer[k] = cost[i] - cost[stack[low]] + raise(x, sum, stack[low], end[k]);
            }
        }
        StringBuilder out = new StringBuilder();
        for (long value : answer) out.append(value).append('\n');
        System.out.print(out);
    }

    static long raise(int[] x, long[] sum, int i, int to) {
        return (long) x[i] * (to - i + 1) - (sum[to] - sum[i - 1]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Compute the last step only up to b.
- `long` before the multiplication.
- Leaders with place ≤ b, not < b.
- Print in the order of the input.

**What to say in one breath:** "Every value goes up to the running maximum, so the result is a staircase. I go from right to left with a stack of the places that start a step, and I store the cost of each whole suffix. For a question, I binary search the last step that starts at or before b. Cost of a minus cost of that place gives the complete steps, and prefix sums give the rest."
