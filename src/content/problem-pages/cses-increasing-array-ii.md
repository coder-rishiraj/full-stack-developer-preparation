---
problemId: cses-increasing-array-ii
title: Increasing Array II
source: cses
sourceUrl: https://cses.fi/problemset/task/2132
difficulty: hard
patterns: [additional, dynamic-programming, slope-trick, heap, greedy]
relatedLessons: [a11-1d-dp, a11-tabulation, a7-priority-queues, a7-min-heap, a10-heap-greedy, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array of n integers. In one move you choose one element and make it larger by 1 or smaller by 1. Print the smallest number of moves after which no element is smaller than the one before it.

**Example 1** (the CSES example)

- Input: n = 5, array `3 8 5 6 5`
- Output: `4`
- Why: change it to `3 5 5 5 5`. The 8 goes down by 3 and the 6 goes down by 1.

**Example 2** (an extra example)

- Input: n = 3, array `4 6 1`
- Output: `5`
- Why: one best result is `4 4 4`, with 0 + 2 + 3 moves. Another one is `4 6 6`, with 0 + 0 + 5 moves.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem. A solution for small inputs is a good result for a first attempt. The fast solution is ten lines long, but it is very unusual to find it without having seen the idea before.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve both examples by hand, with different final arrays. Can you find a rule for the values that the elements should get?
3. Suppose the last element of the result must not be larger than some value t. How does the best cost change when t grows?
4. Write a solution for n up to about 1000.
5. Look at your numbers for growing arrays: `3`, `3 8`, `3 8 5`, and so on. When does the answer grow, and by how much?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You never need a final value that does not occur in the array. Why? Think of a group of equal final values that lies between two array values, and move the whole group a little.

> [!HINT] Hint 2: the kind of tool you need
> Go from left to right. For each possible value v, keep the smallest cost for the elements so far, if the last one ends at v or below. One new element changes this whole row in a regular way.

> [!HINT] Hint 3: almost the whole plan
> The row can be described by a collection of values from which you always need the largest. Add the new element x. If the largest value m is larger than x, the two have to meet somewhere, which costs m − x. Take m out and put x in once more. The sum of these costs is the answer.

**Check yourself before revealing the walkthrough**

- [ ] `3 8 5 6 5` gives 4
- [ ] `5 4 3 2 1` gives 6
- [ ] An array that is already in order gives 0
- [ ] 100,000 times 10^9 followed by 100,000 times 1 gives 99999999900000
- [ ] I can say how my method copes with decisions that depend on later elements

## 3. Interview script: understand the problem (≈4 min)

**Me:** "Increasing" means here that equal neighbours are fine?

**Interviewer:** Yes. Each element is at least as large as the one before.

**Me:** I know a version where elements can only be increased. There one pass is enough: each element that is too small is lifted to the maximum so far. Here I can also decrease. Is one move one step of 1, in either direction?

**Interviewer:** Yes. And you pay for each step.

**Me:** Then lifting is not always best. For `3 8 5 6 5` it would give `3 8 8 8 8` and cost 3 + 2 + 3 = 8. The better way is to bring the 8 down.

```text
array        3   8   5   6   5
lift all     3   8   8   8   8      0 + 0 + 3 + 2 + 3 = 8
best         3   5   5   5   5      0 + 3 + 0 + 1 + 0 = 4
```

**Me:** So one tall element should come down if many small ones follow. But when I see the 8, I don't know yet what follows. That's the difficulty: a decision depends on later elements.

**Interviewer:** Right. May the values leave the range from 1 to 10^9?

**Me:** I think they never need to. Lifting an element above the largest value, or pushing it below the smallest, only costs more.

**Interviewer:** Correct.

**Me:** Do you want the final array?

**Interviewer:** Only the number of moves.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n²) is 4 · 10^10 steps and too slow. O(n log n) is the goal. |
| 1 ≤ x_i ≤ 10^9 | A table with one entry for each possible value is impossible. The single values fit in an `int`. |
| Moves go up or down | A decision for one element can turn out wrong later. |
| Time limit 1 s | Fast reading of 200,000 numbers is needed, no `Scanner`. |

How large can the answer be? If the first half is 10^9 and the second half is 1, each pair of a large and a small element costs at least 999,999,999. That is 10^5 pairs, so 99,999,999,900,000 moves in total. An `int` is far too small. More than that is not possible, because bringing all elements to the middle one of the sorted values never costs more. So the total must be a `long`.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal neighbours are allowed | The comparisons are "smaller than", not "smaller or equal". |
| Each step of 1 costs one move | The cost of an element is the distance between its old and its new value. |
| Only the number is wanted | I don't have to remember the decisions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The final values are integers | Moves are whole steps, so nothing else can be reached. |
| The numbers may be spread over several lines | My reader takes the next line when one is used up. |

### Edge cases I will keep in mind

- One element: `7`, answer 0.
- Already in order: `1 2 3`, answer 0.
- All equal: `4 4 4`, answer 0.
- Falling values: `5 4 3 2 1`, answer 6.
- One small element at the end: `1 4 9 10 10 10 1`, answer 9. Here it is best to lift the last one.
- A total that does not fit in an `int`: three times 10^9, then three times 1.

## 4. Think out loud: from first idea to best solution

> "I choose a final value for each element, and the values must not fall. First I show that only values from the array are needed. That gives a recursion: does this element take the current value, or do I go up to the next one? Turned into a table, it has n rows and one column per value, which is right but too large. Then I look at how one row changes into the next. The change is so regular that a heap can stand for the whole row."

The basics of tables and states are in [[cses-dice-combinations|Dice Combinations]] and in the lesson [[a11-1d-dp|1D Dynamic Programming]].

First the fact that all three approaches can lean on.

**Only values that occur in the array are needed.** Take any best result, and in it a group of neighbours with the same final value w, as long as possible. Suppose w does not occur in the array. Move the whole group by one step, up or down. The elements that were originally above w win one move for each step up, and those below w lose one. This balance stays the same until the group meets an array value or the next group. So one of the two directions costs nothing extra. Move in this direction until one of the two happens. Either w is an array value now, or two groups have become one. Repeat until every group has a value from the array.

### Approach 1: Stay or go higher (too slow)

#### What I say out loud

> "I sort the different values: v[0] < v[1] < … Then I go through the elements with a pointer k into this list. climb(i, k) is the smallest cost for the elements from i to the end, if none of them may end below v[k]. For element i there are two choices. It takes the value v[k], and I go to the next element. Or it ends higher, and I move the pointer up. The pointer never goes down, so the result never falls."

#### Intuition

A final array is a staircase. Each step to the right fixes one element, and each step up raises the current value.

```text
value
  8
  6
  5         .---5---5---5---5
  3     3---'
        x=3  x=8 x=5 x=6 x=5
cost     0    3   0   1   0       total 4
```

Each staircase is one final array, and each final array with values from the list is one staircase. The recursion tries them all.

```mermaid title="The first calls of climb"
flowchart TD
    A["climb(0, 0) = 4"] -->|"3 stays 3"| B["climb(1, 0) = 4"]
    A -->|higher| C["climb(0, 1) = 6"]
    B -->|"8 becomes 3"| D["climb(2, 0) = 1"]
    B -->|higher| E["climb(1, 1) = 4"]
    C -->|"3 becomes 5"| F["climb(1, 1) = 4, again"]
    C -->|higher| G["climb(0, 2) = 7"]
```

Notice that `climb(1, 1)` is asked twice: once after the first element stayed at 3, and once after it was lifted to 5. What follows is the same question.

#### Algorithm

1. Sort the values and remove repeated ones. This gives v.
2. `climb(i, k)`: if no element is left, return 0.
3. `stay` = |x[i] − v[k]| + `climb(i + 1, k)`.
4. If v[k] is the largest value, return `stay`. Otherwise return the smaller one of `stay` and `climb(i, k + 1)`.
5. Print `climb(0, 0)`.

#### Why it is correct

- **Only valid results:** the pointer never goes back, so the final values never fall.
- **Every useful result is tried:** by the fact above, some best result uses only values from v. It is one of the staircases. Element i either has the value v[k], or a larger one.
- **It ends:** in each call i or k grows by 1.

#### Dry run

Example 1, with v = 3, 5, 6, 8. The recursion makes 181 calls, but there are only 20 different ones. Here are their results. The last row is found first.

| Elements from | v = 3 | v = 5 | v = 6 | v = 8 |
|---|---|---|---|---|
| i = 0 (x = 3) | **4** | 6 | 7 | 13 |
| i = 1 (x = 8) | 4 | 4 | 4 | 8 |
| i = 2 (x = 5) | 1 | 1 | 2 | 8 |
| i = 3 (x = 6) | 1 | 1 | 1 | 5 |
| i = 4 (x = 5) | 0 | 0 | 1 | 3 |

Two of them in detail:

- `climb(4, 0)`: staying costs |5 − 3| = 2, going higher gives 0. So 0.
- `climb(1, 1)`: staying costs |8 − 5| + `climb(2, 1)` = 3 + 1 = 4. Going higher gives `climb(1, 2)` = 4. So 4.

The program prints `4`.

#### Java code

```java title="Approach 1: stay or go higher (only for small arrays)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st = new StringTokenizer("");

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int[] x = new int[nextInt()];
        for (int i = 0; i < x.length; i++) x[i] = nextInt();
        System.out.println(climb(x, distinct(x), 0, 0));
    }

    /** The fewest moves for the elements from i on, if none of them may end below v[k]. */
    static long climb(int[] x, int[] v, int i, int k) {
        if (i == x.length) return 0;
        long stay = Math.abs(x[i] - v[k]) + climb(x, v, i + 1, k);      // element i becomes v[k]
        if (k == v.length - 1) return stay;
        return Math.min(stay, climb(x, v, i, k + 1));                   // element i ends higher
    }

    /** The values that occur, sorted, each of them once. */
    static int[] distinct(int[] x) {
        int[] v = x.clone();
        Arrays.sort(v);
        int size = 0;
        for (int value : v) {
            if (size == 0 || v[size - 1] != value) v[size++] = value;
        }
        return Arrays.copyOf(v, size);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**Exponential.** With d different values, there is one staircase for each way to mix n steps to the right with up to d − 1 steps up. I counted the calls for falling arrays with n = d: 377 for n = 5, 277,133 for n = 10 and 15,600,899 for n = 13. Each further element makes it almost four times slower.

#### Space complexity

**O(n + d)** for the call stack, and O(d) for the list of values.

#### The bridge to the next approach

> "The table in the dry run has n · d entries, and that's all there is to compute. I could store the results of the recursion, but it would still get n + d calls deep. So I go directly to loops. And I turn the direction around: I start with the first element and add one after the other. Then the array can grow, and I only need the last row."

### Approach 2: One row of costs for all values (too slow for the largest inputs)

#### What I say out loud

> "`cost[k]` is the smallest cost for the elements so far, if the last one ends at v[k] **or below**. When a new element x comes, it can end exactly at v[k]. Then the elements before it must end at v[k] or below, which costs `cost[k]`, and x costs its distance to v[k]. For 'or below', I take the smallest of these results from the left up to k. The answer is the last entry, where every value is allowed."

#### Intuition

Why "or below", and not "exactly"? The new element may have the value v[k] if the element before it has any value up to v[k]. So "up to v[k]" is the question that the next step asks. If I store its answer directly, each step needs only one entry instead of a search through all smaller values.

```text
v                       3    5    6    8
cost after 3 8          5    3    2    0
new element x = 5
  distance to v         2    0    1    3
  x exactly at v        7    3    3    3     column by column: cost + dist.
  x at v or below       7    3    3    3     smallest value from the left
```

Notice that the last two rows are equal here, because the costs for "exactly at v" never rise from left to right. For the last element of Example 1 this is different: 12, 4, 4, 6 becomes 12, 4, 4, 4.

#### Algorithm

1. Get the sorted different values v. Start with all entries of `cost` at 0.
2. For each element x, go through k from left to right and keep the smallest value `best` of `cost[k] + |x - v[k]|` so far. Write `best` into `cost[k]`.
3. Print the last entry.

#### Why it is correct

**Invariant:** after some elements, `cost[k]` is the smallest cost to make them non-decreasing with all values at most v[k].

- **Start:** without elements there is nothing to pay, so 0 everywhere.
- **Step:** in a best result with the last value at most v[k], the last value is some v[j] with j ≤ k. All elements before it are at most v[j], so they cost at least the old `cost[j]`. Together this is `cost[j] + |x - v[j]|`, and `best` is the minimum over all these j.
- **Order of the loop:** in the round for k, I read the old `cost[k]` before I overwrite it. Entries to the left are not read any more. So one row is enough.

#### Dry run

Example 1. The columns are v = 3, 5, 6, 8.

| x | `cost[k]` + distance | `cost` after | Comment |
|---|---|---|---|
| start | | `0 0 0 0` | |
| 3 | `0 2 3 5` | `0 0 0 0` | the 3 can stay, whatever is allowed above it |
| 8 | `5 3 2 0` | `5 3 2 0` | the lower the limit, the more the 8 must come down |
| 5 | `7 3 3 3` | `7 3 3 3` | 5 or 6 or 8: always 3, the distance of 8 and 5 |
| 6 | `10 4 3 5` | `10 4 3 3` | with the value 6 for 8, 5 and 6 nothing more is paid |
| 5 | `12 4 4 6` | `12 4 4 4` | one more move |

It prints the last entry, `4`.

#### Java code

```java title="Approach 2: one row of costs for all values (only for small n in the browser)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st = new StringTokenizer("");

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int[] x = new int[nextInt()];
        for (int i = 0; i < x.length; i++) x[i] = nextInt();
        System.out.println(fillRows(x, distinct(x)));
    }

    static long fillRows(int[] x, int[] v) {
        long[] cost = new long[v.length];                   // cost[k]: the last element is <= v[k]
        for (int value : x) {
            long best = Long.MAX_VALUE;
            for (int k = 0; k < v.length; k++) {
                long exactly = cost[k] + Math.abs(value - v[k]);        // this element is v[k]
                best = Math.min(best, exactly);                         // ... or something smaller
                cost[k] = best;
            }
        }
        return cost[v.length - 1];
    }

    /** The values that occur, sorted, each of them once. */
    static int[] distinct(int[] x) {
        int[] v = x.clone();
        Arrays.sort(v);
        int size = 0;
        for (int value : v) {
            if (size == 0 || v[size - 1] != value) v[size++] = value;
        }
        return Arrays.copyOf(v, size);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · d + n log n)**, where d is the number of different values, at most n. The two loops make n · d steps, and the sort takes O(n log n). With n = d = 2 · 10^5 this is 4 · 10^10 steps, about 400 seconds at a rough 10^8 simple steps per second. For n up to about 5000, or for few different values, it is fast enough.

#### Space complexity

**O(n)**: the array, the sorted values and one row of d numbers.

#### The bridge to the next approach

> "The time goes into updating the whole row for each element. But look at the rows: `5 3 2 0`, `7 3 3 3`, `10 4 3 3`, `12 4 4 4`. They fall, they fall more and more slowly, and then they are flat. And the new row is always the old one plus the distance to x, with everything after the lowest point made flat. A shape that simple should have a short description. If I find it, I update the description instead of the row."

### Approach 3: A heap that stands for the whole row (recommended)

#### What I say out loud

> "I keep a heap with the largest value on top, and a running total. For each element x, I push x. If the top m is larger than x, then m came earlier and is too tall. The two have to meet, and that costs m minus x, wherever they meet. So I add m − x to the total. I remove m and push x a second time, because the meeting point can go down as far as x without more cost. At the end the total is the answer."

#### Intuition

**First, two elements.** Take 8 and then 5. They are in the wrong order. Bring them to a common value w between 5 and 8. The 8 comes down 8 − w, the 5 goes up w − 5. Together that is 3, for every w between 5 and 8. So the price is fixed, 3 moves. What is not fixed is w.

**Leave w open.** I don't have to decide now. If later elements are small, a low w is better. If they are large, any w is fine. So I pay the 3 and remember: "The last value can be anything from 5 upwards at no extra cost. If a later element forces it below 5, both elements have to go down, and each step costs 2."

**That is what the heap says.** After 3, 8, 5 it contains 3, 5, 5:

```text
limit t for the last value     1    2    3    4    5    6    7    8
smallest cost                 13   10    7    5    3    3    3    3
change from t to t + 1          -3   -3   -2   -2    0    0    0

heap  3  5  5      below 5: two entries are above the limit, 2 per step
                   below 3: three entries are above it, 3 per step
```

Notice how the heap explains the row. Each entry h means: "for each step that the limit is below h, pay 1 more." The total paid so far is the flat part on the right. In numbers, for a limit t:

**cost(t) = total + the sum of (h − t) over all heap entries h that are larger than t.**

For t = 3 this is 3 + 2 + 2 = 7, the value from the table of Approach 2.

This method is known as the **slope trick**: instead of a cost function, store the places where its slope changes. A **heap** (`PriorityQueue` in Java) gives the largest of these places in a few steps. The lesson [[a7-priority-queues|Priority Queues]] explains it.

#### Algorithm

1. Start with an empty max-heap and `moves = 0`.
2. For each element x: push x, and look at the top m.
3. If m > x: add m − x to `moves`, remove m, and push x again.
4. Print `moves`.

#### Why it is correct

I show that the bold formula stays true after each element. Then the answer is the cost without a limit. For a very large t no heap entry is larger than t, so this is `moves`.

I write **over(h, t)** for the amount by which h is larger than t, and 0 if it isn't larger. So cost(t) = moves + the sum of over(h, t) for all h in the heap.

**Start.** No elements, empty heap, cost 0 for every t. The formula holds.

**One more element x.** As in Approach 2, there are two parts. First, put x exactly at t: this costs cost(t) + |x − t|. Then make it "t or below": from left to right, take the smallest value so far.

**Case 1: no heap entry is larger than x.**

- For t up to x, |x − t| is over(x, t). So the sum gets one more term, for the new entry x. All terms get smaller or stay the same when t grows, so the smallest value so far is always the current one.
- For t above x, all old terms are 0, and the cost is moves + (t − x). It rises. The smallest value so far is the one at t = x, which is `moves`.
- Both together: the formula with x added to the heap, and the same total. This is what the code does.

**Case 2: the largest entry m is larger than x.**

- For t above m, all old terms are 0, and the cost is moves + (t − x). It rises.
- For t up to m, I rewrite two terms. The entry m contributes over(m, t) = m − t. And the distance is |x − t| = (t − x) + 2 · over(x, t). (Check it: for t ≥ x the last part is 0. For t < x it is t − x + 2x − 2t = x − t.)
- The sum of the two is (m − t) + (t − x) + 2 · over(x, t) = **(m − x) + 2 · over(x, t)**. The t has disappeared from the first part.
- So for t up to m, the cost is moves + (m − x), plus the terms of all old entries except m, plus two terms for x. All these terms never rise when t grows. So the smallest value so far is again the current one.
- At t = m all these terms are 0, and the cost is moves + (m − x). From there on it stays flat.
- Both together: the formula with m removed, x added **twice**, and the total increased by m − x. This is exactly what the code does.

So the formula is true after each element, and `moves` is the smallest cost at the end. Note that this proof does not use the fact about array values. It shows it once more: the slope changes only at heap entries, and these are values from the array.

**The 30-second version to say to the interviewer:**

> "Let cost(t) be the best cost so far if the last value is at most t. It's flat on the right, and to the left it gets steeper at certain points. The heap holds these points. A new x adds the distance to x. If all points are at or below x, that's one new point at x. If the largest point m is above x, the flat part rises by m − x, the point m disappears, and x becomes a double point. The answer is the height of the flat part."

#### Dry run

Example 1. The heap is written in sorted order. Its largest value is on the right.

| x | Top after pushing x | Paid now | `moves` | Heap after | Comment |
|---|---|---|---|---|---|
| 3 | 3 | 0 | 0 | `3` | in order |
| 8 | 8 | 0 | 0 | `3 8` | in order |
| 5 | 8 | 8 − 5 = 3 | 3 | `3 5 5` | 8 and 5 meet; the 8 is replaced by a 5 |
| 6 | 6 | 0 | 3 | `3 5 5 6` | the last value may be 6, nobody has to move |
| 5 | 6 | 6 − 5 = 1 | 4 | `3 5 5 5 5` | 6 and 5 meet |

It prints `4`. Compare with the last row of Approach 2, `12 4 4 4`. For the limit 3, the four entries 5 are too large by 2 each: 4 + 4 · 2 = 12. For the limits 5, 6 and 8 nothing is too large: 4.

#### Java code

```java title="Approach 3: a heap that stands for the whole row (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st = new StringTokenizer("");

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt();
        PriorityQueue<Integer> heap = new PriorityQueue<>(Collections.reverseOrder());
        long moves = 0;                                     // up to 10^5 * (10^9 - 1)
        for (int i = 0; i < n; i++) {
            int x = nextInt();
            heap.add(x);
            int top = heap.peek();                          // the largest value so far
            if (top > x) {
                moves += top - x;                           // the two have to meet somewhere
                heap.poll();
                heap.add(x);                                // top may come down as far as x
            }
        }
        System.out.println(moves);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n).** For each element there are at most two insertions, one removal and one look at the top. The heap has as many entries as elements read so far, so each insertion or removal takes O(log n) steps, at most about 18 levels. With n = 2 · 10^5 that is around 10^7 steps, well below the limit by the rough guide of 10^8 per second.

#### Space complexity

**O(n)**: the heap holds one entry for each element, at most 2 · 10^5 `Integer` objects. The array itself is not stored.

## 5. Comparison table

n = the number of elements, d = the number of different values (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Stay or go higher | exponential in n + d | exponential, almost 4^n for d = n | O(n + d) |
| 2. One row of costs for all values | O(n · d + n log n) | O(n²) for d = n | O(n) |
| 3. A heap for the whole row | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Stay or go higher | Direct from the statement | Only for about 13 elements | To explain the choices, and to test |
| 2. One row of costs | Easy to prove, works for any cost per element | Too slow for many different values | n up to a few thousand, or few different values |
| 3. A heap for the whole row | Ten lines, fast, works while reading | Needs a proof, and works only for costs of a certain shape | The largest inputs |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** develop Approach 2 first, on the board, with one example. It is a complete and correct solution with an easy proof. Then look at the rows and move on to Approach 3. If you know the heap solution already, still show the row first, because the proof needs it.

**Is it optimal?** For this problem O(n log n) is the best that I know with comparisons, and all elements must be read in any case. For the limits it is more than enough.

**When another one is better in practice:** Approach 2, if the cost is not the distance. For example, if some elements must not be changed, or if moving up costs a different amount for each element. The row can take any cost. The simple heap step can't.

**Where to stop:** at the heap. Replacing `PriorityQueue<Integer>` by a hand-made heap on an `int` array saves memory and some time, but doesn't change the idea.

## 7. Interview script: code it and test it

### What I say while coding

> "The heap needs the largest value on top. Java's `PriorityQueue` gives the smallest, so I pass the reverse order."

> "I push x first, and look at the top afterwards. Then the heap is never empty when I look, and the first element needs no special case."

> "If the top is larger than x, I pay the difference. The top is replaced by a second x. After this step x is in the heap twice."

> "If the top equals x, it may be x itself. Nothing to pay."

> "The total is a `long`. The largest answer is about 10^14."

### Testing out loud

**Example 1 (normal case), `3 8 5 6 5`:** 3 for the pair 8 and 5, 1 for the pair 6 and 5. It prints `4`. Correct.

**Example 2, `4 6 1`:** 4 and 6 are pushed. For x = 1 the top is 6, pay 5. The heap is now `1 1 4`. It prints `5`. Correct.

**One element, `7`:** the top is x itself. It prints `0`. Correct.

**Already in order, `1 2 3`:** the top is always the new element. It prints `0`. Correct.

**All equal, `4 4 4`:** the top is always 4, never larger than x. It prints `0`. Correct.

**Falling values, `5 4 3 2 1`:** 5 is pushed. For 4: pay 1, heap `4 4`. For 3: pay 1, heap `3 3 4`. For 2: pay 4 − 2 = 2, heap `2 2 3 3`. For 1: pay 3 − 1 = 2, heap `1 1 2 2 3`. Total 6. By hand: bring everything to 3, that's 2 + 1 + 0 + 1 + 2 = 6. It prints `6`. Correct.

**One small element at the end, `1 4 9 10 10 10 1`:** nothing to pay until the last element. Then the top is 10, pay 9. It prints `9`. Lifting the last 1 to 10 costs 9 as well. Correct.

**A large total, `1000000000` three times, then `1` three times:** each 1 meets one of the large values and pays 999,999,999. It prints `2999999997`, which is more than an `int` can hold. Correct.

**Official tests:** all three approaches pass the 4 CSES tests stored with this site. They are small, with at most 10 elements. My own tests go up to n = 200,000 for Approach 3.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Moves in both directions, equal neighbours, size of the answer |
| By hand | 4 min | Example 1: lifting costs 8, the best is 4 |
| Only array values | 4 min | Moving a group up or down |
| Row of costs | 9 min | "At most v", the update, the table |
| From row to heap | 10 min | Shape of the row, pairs, the double x |
| Code | 5 min | Ten lines with a heap |
| Test | 4 min | Falling values, large total |
| Challenges and follow-ups | 6 min | The second push, the final array |

**Where the time should go:** into the meaning of the heap. The code is so short that every question will be about why it works.

**If you get stuck:**

1. Write the solution with the row, and say its limit: a few thousand elements. That is a real result for this problem.
2. Print the rows for a small example and write the differences between neighbours below them. Where do they change?
3. Think in pairs: one element that is too tall, and one after it that is too small. What do they cost together, and what stays open?

## 9. Interviewer challenges

### About the idea

#### Why do you push x twice?

**What they are testing:** whether you understand the step, or only remember it.

**How to reason:** after the pair is paid, what does it cost to push the last value below x?

**What I say:** "The heap says how expensive it gets when the last value must be lower. After 8 and 5 were paired, both stand on a common value. This value can be 5 for the price I've paid. If a later element forces it down to 4, both have to move, so it costs 2 per step. That's why there are two entries at 5. With only one entry I'd forget that the former 8 has to come along."

**Nuance:** with only one x, `3 8 5 6 5` still gives 4, but `5 4 3 2 1` gives 4 instead of 6. A test with a long fall shows the mistake.

#### You remove the 8 from the heap. Does this mean the 8 becomes a 5?

**What they are testing:** whether you confuse the heap with the final array.

**How to reason:** find a best result in which the 8 has another value.

**What I say:** "No. For the array `3 8 5` alone, `3 8 8`, `3 6 6` and `3 5 5` all cost 3. The heap doesn't choose one. It only notes that 5 is the lowest value for the end that's possible without paying more. The final values are decided by the elements that come later."

**Nuance:** if the final array is wanted, it can be found with a second pass from the right. See the follow-up questions.

### About the proof and the limits

#### Why is it enough to look at the largest entry? Several entries can be larger than x.

**What they are testing:** the central step of the proof.

**How to reason:** how much can one new element add to the slope?

**What I say:** "One new element changes the slope by 1 on each side. To the right of x it adds 1 per step upwards. On the part between the two largest entries, the old slope is −1, and −1 plus 1 is 0. So there the cost becomes flat, and everything further left still falls or is flat. Only the part to the right of the largest entry rises, and it's replaced by the flat value. So exactly one entry disappears, the largest one."

**Nuance:** if the element had the weight 3, it would add 3 to the slope, and up to three entries would have to be removed. The step is then repeated.

#### How do you know that the answer is not larger than a `long`, and not small enough for an `int`?

**What they are testing:** whether you compute limits instead of guessing.

**How to reason:** give one simple result that is always possible, and its cost. Then find an input that really needs that much.

**What I say:** "Setting all elements to the middle of the sorted values always works. I pair the smallest with the largest value, the second smallest with the second largest, and so on. Each pair costs its difference, less than 10^9. With 10^5 pairs that's below 10^14. And with 10^5 large values followed by 10^5 ones, it's really needed. An `int` ends at about 2.1 · 10^9."

**Nuance:** three pairs are enough to break an `int`. With an `int` total, three times 10^9 and three times 1 give −1294967299.

## 10. Follow-up questions the interviewer might ask

**"Print a final array, too."**
After each element, store the top of the heap: it is the lowest best value for the end of the prefix. Then go from right to left: the final value of the last element is its stored top, and for each other one it is the smaller one of its stored top and the final value to its right. For Example 1 the stored tops are 3, 8, 5, 6, 5, and the result is `3 5 5 5 5`. O(n log n) time, O(n) space.

**"The array must be strictly increasing."**
Subtract the index: with y_i = x_i − i, the condition "each element is at least 1 larger than the one before" becomes "y does not fall". The distances stay the same. Negative values are no problem for the heap. O(n log n) time, O(n) space. This assumes that the final values may also be 0 or negative.

**"Elements can only be increased."**
Then nothing stays open: lift each element to the maximum so far. O(n) time, O(1) space. That is [[cses-increasing-array|Increasing Array]].

**"Moving element i costs w_i per step."**
The distance has the slope w_i. Store pairs of a value and a weight in the heap, and remove weight from the top until w_i is used up. Each pair is removed completely at most once, so it is still O(n log n) time and O(n) space.

**"I want the answer for every prefix."**
`moves` after i elements is the answer for the first i elements. The program can print it in each round. No extra cost.

**"The array may be made non-decreasing or non-increasing, whichever is cheaper."**
Run the program twice, the second time on the array from right to left, and take the smaller result. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only lifting elements.** This is the method for the easier problem. Example 1 gives `8` instead of `4`.
- **Only lowering elements.** Going from the right and lowering everything that is too tall gives `4` for Example 1 by luck. For `1 4 9 10 10 10 1` it gives `38` instead of `9` (verified).
- **Deciding the meeting point too early.** After `8 5` it is tempting to set both to 5, or both to 8. The best value depends on what follows.
- **Taking the heap for the final array.** The heap for Example 1 ends with `3 5 5 5 5`, which looks like the best result. For `4 6 1` it ends with `1 1 4`, and no best result looks like that.

### Implementation mistakes

> [!MISTAKE] Pushing x only once
> If the top is removed without a second x, `5 4 3 2 1` gives 4 instead of 6 (verified). Example 1 still gives 4, so the official example does not show this bug.

- **Not removing the top.** Then the tall element is paid for again and again: `5 4 3 2 1` gives `10`, and Example 1 gives `8` (verified).
- **`int` for the total.** For `1000000000` three times and `1` three times the result is −1294967299 (verified).
- **A min-heap.** `new PriorityQueue<>()` has the smallest value on top. The step needs the tallest element so far.
- **`Scanner` for 200,000 numbers.** It is much slower than a `BufferedReader` with a `StringTokenizer`.
- **Looking at the top before pushing x.** For the first element the heap is empty, `peek()` returns `null`, and `int top = heap.peek()` stops with a `NullPointerException` (verified).

## 12. Pattern recognition

**The pattern:** dynamic programming over positions and values, where the row of costs has a simple shape: it falls, more and more slowly, and is flat at the end. Then the points where the slope changes can stand for the whole row (**slope trick**).

**Signals in the problem statement:**

- Each element can be changed, and the cost is the distance |old − new|.
- Neighbours must keep an order or a limited difference.
- n is about 10^5, and the values go up to 10^9. So a table over the values is impossible.
- The solution for small limits is a table in which each step adds a distance and takes a running minimum.

**Related problems in this list:**

- [[cses-increasing-array|Increasing Array]]: only increasing moves, one pass.
- [[cses-stick-lengths|Stick Lengths]]: all elements to one common value. The middle of the sorted values is best, for the same reason that a pair has a fixed price.
- [[cses-dice-combinations|Dice Combinations]]: the basics of tables.
- [[nc-find-median-from-data-stream|Find Median From Data Stream]]: also a heap that stands for a sorted collection while elements arrive.

**Takeaway:** if a decision depends on the future, pay only what is certain, and keep the rest open in a data structure.

## 13. 60-second revision card

**Key insight:** a tall element m before a small element x costs m − x, wherever they meet. The meeting point stays open, down to x.

**Invariant:** the best cost with the last value at most t is `moves` plus the sum of (h − t) over all heap entries h larger than t.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Increasing Array II with a heap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st = new StringTokenizer("");

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = nextInt();
        PriorityQueue<Integer> heap = new PriorityQueue<>(Collections.reverseOrder());
        long moves = 0;                                     // up to 10^5 * (10^9 - 1)
        for (int i = 0; i < n; i++) {
            int x = nextInt();
            heap.add(x);
            int top = heap.peek();                          // the largest value so far
            if (top > x) {
                moves += top - x;                           // the two have to meet somewhere
                heap.poll();
                heap.add(x);                                // top may come down as far as x
            }
        }
        System.out.println(moves);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- Push x twice when the top is larger.
- Remove the top after paying for it.
- `long` for the total.
- Largest value on top.

**What to say in one breath:** "The best cost with the last value at most t is a curve that falls and then is flat. The heap holds the points where it bends. A new x adds its distance. If the largest point m is above x, the flat part rises by m − x, m goes out, and x goes in twice. If not, x goes in once. At the end, the height of the flat part is the answer."
