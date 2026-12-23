---
problemId: cses-subsets-with-fixed-average
title: Subsets with Fixed Average
source: cses
sourceUrl: https://cses.fi/problemset/task/3302
difficulty: hard
patterns: [additional, dp, knapsack, subset-sum, counting, modular-arithmetic]
relatedLessons: [a11-knapsack, a11-2d-dp, a9-subsets, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given n integers and a target average a. Count the non-empty subsets whose average is exactly a. Print the count modulo 10^9 + 7. Two elements at different places are different, even if they have the same value.

**Example 1** (the CSES example)

- Input: `5 2` and the array `1 1 2 3 4`
- Output: `7`
- Why: these subsets have the average 2: {2}; {1, 3} twice, once with each 1; {1, 2, 3} twice; {1, 1, 4}; {1, 1, 2, 4}.

**Example 2** (an extra example)

- Input: `3 3` and the array `1 3 5`
- Output: `3`
- Why: {3}, {1, 5} and {1, 3, 5} have the average 3.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500.
- 1 ≤ a ≤ 500.
- 1 ≤ x_i ≤ 500 for each element.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is one small observation that makes this hard problem much easier. Try to find it yourself.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Find the seven subsets of Example 1 by hand.
3. Write a slow program that looks at all subsets. Keep it for testing.
4. What must you know about a half-finished subset, so that you can finish it? Estimate how many different situations there are for n = 500.
5. Take the subset {1, 1, 4} with the average 2. How far is each element away from 2? What do you notice about these three distances?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> An average is a balance point. Elements above a pull it up, elements below a pull it down. When does a subset balance at a?

> [!HINT] Hint 2: the kind of tool you need
> Subtract a from every element. A subset has the average a exactly when its new numbers add up to 0. The number of elements in the subset is no longer needed. What remains is counting subsets with a given sum, a table over sums.

> [!HINT] Hint 3: almost the whole plan
> Split the elements into those above a and the others. For each side, count the subsets for every total distance s, with one array and a loop that runs downwards. A balanced subset takes the same total distance s from both sides, so multiply the two counts and add up over all s. An element equal to a has distance 0. In the end, take away the empty subset.

**Check yourself before revealing the walkthrough**

- [ ] `5 2` with `1 1 2 3 4` gives 7
- [ ] `3 3` with `3 3 3` gives 7
- [ ] `2 2` with `1 4` gives 0, although 5 divided by 2 is 2 in whole numbers
- [ ] n = 500 finishes within a second
- [ ] The printed number is never negative

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count subsets by their average. The two 1s in the example: are {1, 3} with the first 1 and {1, 3} with the second 1 different?

**Interviewer:** Check it with the expected output.

**Me:** With both counted, I get {2}, twice {1, 3}, twice {1, 2, 3}, {1, 1, 4} and {1, 1, 2, 4}. That's 7, as expected. So places count, not values.

**Interviewer:** Right.

**Me:** Must the average be exact? 1 and 4 have the average 2.5. That isn't 2 when a is 2?

**Interviewer:** Exact.

**Me:** Then I won't divide at all. "The average is a" means "the sum is a times the number of elements". The empty subset has no average, so it isn't counted?

**Interviewer:** Correct, only non-empty subsets.

**Me:** And how large are the numbers?

**Interviewer:** Up to 500 elements, with values up to 500.

**Me:** So 2^500 subsets, and a sum of up to 250,000. Let me look at {1, 1, 4} with average 2. The distances to 2 are −1, −1 and +2. Together they are 0.

```text
value          1    1    2    3    4
minus 2       -1   -1    0   +1   +2

{1, 1, 4}     -1   -1             +2     = 0    average 2
{1, 4}        -1                  +2     = 1    average above 2
```

**Me:** That looks useful. I'll come back to it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | 2^500 subsets, so I must count without listing. |
| 1 ≤ x_i ≤ 500 | The sum of all elements is at most 250,000. A table over sums is possible. |
| 1 ≤ a ≤ 500 | The distance x_i − a lies between −499 and 499. |
| Modulo 10^9 + 7 | Reduce after each addition. A subtraction can give a negative number, which I have to correct. |
| Time limit 1 s | About 10^8 simple steps, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal values at different places are different elements | I decide for each element, and I must not remove duplicates. |
| The average must be exactly a | I compare sums, and never use a division. |
| The empty subset does not count | My tables will contain it, so I subtract 1 at the end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array is on one line | I read one line and split it. |
| The order of the array has no meaning | I may treat elements above and below a separately. |

### Edge cases I will keep in mind

- One element that is equal to a: `1 5` with `5`, answer 1.
- One element that is not: `1 5` with `4`, answer 0.
- All elements on one side: `3 3` with `4 5 9`, answer 0.
- All elements equal to a: `3 3` with `3 3 3`, answer 2^3 − 1 = 7.
- An average that is not whole: `2 2` with `1 4`, answer 0.
- A count that is a multiple of the modulus before the empty subset is removed. There is such an official test.

## 4. Think out loud: from first idea to best solution

> "First, all subsets. Then I ask what I need to know about a half-finished subset: its size and its sum. A table with these two indices is right, but far too large. The size is only needed because the average mixes it with the sum. If I subtract a from every element, the condition becomes 'the sum is 0', and the size is gone. The sums can now be negative, which is a bit awkward. So I count the positive and the negative side separately, and combine them at the end. That also makes the tables smaller."

This page builds on the **0/1 knapsack**: every element is taken once or not at all, and a table counts for each sum. [[cses-book-shop|Book Shop]] explains it from the beginning, with the reason why the loop over the sums runs downwards. Here is the short form: `ways[s]` is the number of subsets with the sum s. For a new element v, each old subset can be extended, so `ways[s]` grows by the old `ways[s - v]`. Going from large s to small s makes sure that `ways[s - v]` is still the old value.

### Approach 1: Try every subset (too slow)

#### What I say out loud

> "Each element is either in the subset or not. I carry the number of taken elements and their sum. At the end I check whether the sum is a times the number. The empty subset passes this check, 0 = a · 0, so I subtract 1."

#### Intuition

The recursion makes one decision per element. The box shows how many are taken and their sum. Here a = 3 and the array is 1 3 5.

```mermaid title="All subsets of 1, 3, 5, checked for the average 3"
flowchart TD
    A["0 taken, sum 0"] -->|"skip 1"| B["0, sum 0"]
    A -->|"take 1"| C["1, sum 1"]
    B -->|"skip 3"| D["0, sum 0"]
    B -->|"take 3"| E["1, sum 3"]
    C -->|"skip 3"| F["1, sum 1"]
    C -->|"take 3"| G["2, sum 4"]
    D --> H["skip 5: empty, fits but is not counted"]
    D --> I["take 5: 1, sum 5, no"]
    E --> J["skip 5: 1, sum 3, fits"]
    E --> K["take 5: 2, sum 8, no"]
    F --> L["skip 5: 1, sum 1, no"]
    F --> M["take 5: 2, sum 6, fits"]
    G --> N["skip 5: 2, sum 4, no"]
    G --> O["take 5: 3, sum 9, fits"]
```

Notice that the sum alone does not decide. The sum 6 is right for two elements, and the sum 9 for three.

#### Algorithm

1. `choose(i, count, sum)`: if all elements are decided, return 1 if `sum == a * count`, else 0.
2. Otherwise return the result without element i plus the result with it.
3. Print `choose(0, 0, 0) - 1`, modulo 10^9 + 7.

#### Why it is correct

- **All subsets, each once:** a subset is a list of n yes/no decisions, and the recursion goes through each list exactly once. See [[a9-subsets|the lesson on subsets]].
- **The check is exact:** for `count` ≥ 1, the average is a exactly when `sum = a * count`. No rounding happens.
- **The empty subset** gives 0 = 0. It is in the count once, so subtracting 1 removes it.

#### Dry run

`3 3` with `1 3 5`. The last calls, in the order in which they are made:

| Decisions for 1, 3, 5 | `count` | `sum` | 3 · `count` | Returns |
|---|---|---|---|---|
| no, no, no | 0 | 0 | 0 | 1 (the empty subset) |
| no, no, yes | 1 | 5 | 3 | 0 |
| no, yes, no | 1 | 3 | 3 | 1 |
| no, yes, yes | 2 | 8 | 6 | 0 |
| yes, no, no | 1 | 1 | 3 | 0 |
| yes, no, yes | 2 | 6 | 6 | 1 |
| yes, yes, no | 2 | 4 | 6 | 0 |
| yes, yes, yes | 3 | 9 | 9 | 1 |

There are 15 calls. The sum is 4, and 4 − 1 = `3`.

#### Java code

```java title="Approach 1: try every subset (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int average;
    static int[] value;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        average = Integer.parseInt(st.nextToken());
        value = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) value[i] = Integer.parseInt(st.nextToken());
        long found = choose(0, 0, 0) - 1;                   // without the empty subset
        System.out.println(found % 1_000_000_007);
    }

    /** Subsets that fit, if elements 0..i-1 are decided: "count" of them are taken, with this sum. */
    static long choose(int i, int count, int sum) {
        if (i == value.length) return sum == average * count ? 1 : 0;
        return choose(i + 1, count, sum) + choose(i + 1, count + 1, sum + value[i]);
    }
}
```

#### Time complexity

**O(2^n)**: there are 2^(n+1) − 1 calls. I counted 63 for n = 5 and 2,097,151 for n = 20. For n = 500 this is out of the question.

#### Space complexity

**O(n)** for the call stack.

#### The bridge to the next approach

> "Two half-finished subsets with the same number of elements and the same sum can be finished in exactly the same ways. {1, 5} and {2, 4} are the same for the future. So instead of single subsets, I count how many there are for each pair (number, sum). That's a table."

### Approach 2: A table over the number and the sum (too slow)

#### What I say out loud

> "`ways[c][s]` is the number of subsets with c elements and the sum s. For each new element v, every subset can be extended: from (c − 1, s − v) to (c, s). At the end, I add up `ways[c][a * c]` for all c from 1 to n."

#### Intuition

It is the knapsack table with one more index. For `1 3 5` it looks like this at the end:

```text
sum        0  1  2  3  4  5  6  7  8  9
0 taken    1  .  .  .  .  .  .  .  .  .
1 taken    .  1  . [1] .  1  .  .  .  .
2 taken    .  .  .  .  1  . [1] .  1  .
3 taken    .  .  .  .  .  .  .  .  . [1]
```

The places in brackets are (c, 3c), the ones with the average 3. Notice how they walk to the right by a in every row. We fill the whole table and read only one place per row.

#### Algorithm

1. Let `total` be the sum of all elements. Make a table with n + 1 rows and `total` + 1 columns. Set `ways[0][0] = 1`.
2. For each element v: for c from n down to 1, and for s from `total` down to v, add `ways[c - 1][s - v]` to `ways[c][s]`.
3. Add up `ways[c][a * c]` for c = 1 to n, as long as `a * c` is at most `total`.

#### Why it is correct

- **Invariant:** after some elements, `ways[c][s]` is the number of subsets of these elements with c members and the sum s.
- **One step:** a subset either doesn't contain v, then it was counted before. Or it does, and without v it has c − 1 members and the sum s − v.
- **The direction:** c runs downwards. So row c − 1 has not been changed for this v when I read it. Each element is used at most once.
- **The result** starts with c = 1. The empty subset is only in row 0, so nothing has to be subtracted.

#### Dry run

`3 3` with `1 3 5`, so `total` = 9. The table shows all entries that are not 0, written as sum: count.

| After element | Row 0 | Row 1 | Row 2 | Row 3 |
|---|---|---|---|---|
| start | 0: 1 | | | |
| 1 | 0: 1 | 1: 1 | | |
| 3 | 0: 1 | 1: 1, 3: 1 | 4: 1 | |
| 5 | 0: 1 | 1: 1, 3: 1, 5: 1 | 4: 1, 6: 1, 8: 1 | 9: 1 |

Reading: `ways[1][3]` = 1, `ways[2][6]` = 1, `ways[3][9]` = 1. It prints `3`. For Example 1 the same reading at (1, 2), (2, 4), (3, 6), (4, 8) gives 1 + 2 + 3 + 1 = 7.

#### Java code

```java title="Approach 2: a table over the number and the sum (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), a = Integer.parseInt(st.nextToken());
        int[] value = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) value[i] = Integer.parseInt(st.nextToken());
        System.out.println(fillTable(value, a));
    }

    /** Subsets with 1 or more elements whose sum is a times their number. */
    static long fillTable(int[] value, int a) {
        int n = value.length, total = 0;
        for (int v : value) total += v;
        int[][] ways = new int[n + 1][total + 1];           // [how many are taken][their sum]
        ways[0][0] = 1;
        for (int v : value) {
            for (int c = n; c >= 1; c--) {                  // downwards: use v at most once
                for (int s = total; s >= v; s--) {
                    ways[c][s] = (ways[c][s] + ways[c - 1][s - v]) % MOD;
                }
            }
        }
        long found = 0;
        for (int c = 1; c <= n && a * c <= total; c++) found += ways[c][a * c];
        return found % MOD;
    }
}
```

#### Time complexity

**O(n² · S)**, where S is the sum of all elements, up to 250,000. For the largest input that is 500 · 500 · 250,000 ≈ 6 · 10^10 steps. At a rough 10^8 steps per second, this takes ten minutes. One could save a part of it by leaving out rows that can't be reached yet, but not a factor of a thousand.

#### Space complexity

**O(n · S)**: 501 · 250,001 `int` values, about 500 MB. That is almost the complete memory limit.

#### The bridge to the next approach

> "The index c is expensive. Why do I need it? Because the goal moves: with each further element, the wanted sum grows by a. So let me build this into the elements. If every element brings its own a, then I subtract a from it: v − a. An element equal to a brings nothing. The wanted sum of the new numbers is always 0, no matter how many there are. In formulas: sum of v = a · c is the same as sum of (v − a) = 0. So c is gone."

### Approach 3: Subtract the average, one table with negative sums

#### What I say out loud

> "I replace every value by its distance to a, positive or negative. Now I count the subsets with the sum 0. The possible sums run from the sum of all negative distances to the sum of all positive ones. An array has no negative places, so I store the sum s at the place s + zero, where zero is the size of the negative side."

#### Intuition

Think of a seesaw with its middle at a. Every element sits at its distance. A subset has the average a if the seesaw is level.

```text
distance      -1  -1      0      +1      +2
value          1   1      2       3       4
              -----------------^-----------------
                           a = 2
```

Notice that the element 2 sits exactly in the middle. It can be added to any subset without changing the balance. So it doubles the number of balanced subsets.

The array needs places for all sums:

```text
sum            -2   -1    0    1    2    3
place           0    1    2    3    4    5       zero = 2
```

#### Algorithm

1. Subtract a from every element. `lowest` is the sum of all negative distances, `highest` the sum of all positive ones.
2. Make an array with `highest - lowest + 1` places. The sum s lives at `s + zero`, with `zero = -lowest`. Set `ways[zero] = 1` for the empty subset.
3. For each distance d make a new array: `next[s] = ways[s] + ways[s - d]`. Leave out the second part if `s - d` is outside.
4. Print `ways[zero] - 1`. Add the modulus first, so that the result can't be negative.

#### Why it is correct

- **The condition is the same:** for a subset with c elements, the sum of (v − a) is the sum of v minus a · c. It is 0 exactly when the average is a.
- **The range is large enough:** the smallest possible sum takes all negative distances, the largest one takes all positive ones. No subset leaves this range. So a place outside always stands for 0 subsets, and leaving it out is right.
- **Each element at most once:** `next` is computed only from the old array.
- **The empty subset** has the sum 0 and is subtracted.

Why two arrays, when Book Shop needs only one? With d > 0, the needed old value is on the left, so the loop must run downwards. With d < 0 it is on the right, and the loop must run upwards. A second array is right for both.

#### Dry run

Example 1: `5 2` with `1 1 2 3 4`. The distances are −1, −1, 0, 1, 2. So `lowest` = −2, `highest` = 3 and `zero` = 2.

| Element | Distance d | −2 | −1 | **0** | 1 | 2 | 3 |
|---|---|---|---|---|---|---|---|
| start | | 0 | 0 | **1** | 0 | 0 | 0 |
| 1 | −1 | 0 | 1 | **1** | 0 | 0 | 0 |
| 1 | −1 | 1 | 2 | **1** | 0 | 0 | 0 |
| 2 | 0 | 2 | 4 | **2** | 0 | 0 | 0 |
| 3 | 1 | 2 | 6 | **6** | 2 | 0 | 0 |
| 4 | 2 | 2 | 6 | **8** | 8 | 6 | 2 |

In the last row, the entry for 0 is 6 (without the 4) + 2 (the old entry for −2) = 8. The row with d = 0 doubles every number. It prints 8 − 1 = `7`.

#### Java code

```java title="Approach 3: subtract the average, one table with negative sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), a = Integer.parseInt(st.nextToken());
        int[] value = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) value[i] = Integer.parseInt(st.nextToken());
        int lowest = 0, highest = 0;                        // the range of all possible sums
        for (int i = 0; i < n; i++) {
            value[i] -= a;                                  // now: how far above or below a
            if (value[i] < 0) lowest += value[i];
            else highest += value[i];
        }
        int zero = -lowest, size = highest - lowest + 1;    // the sum s is stored at s + zero
        int[] ways = new int[size];
        ways[zero] = 1;                                     // the empty subset
        for (int d : value) {
            int[] next = new int[size];
            for (int s = 0; s < size; s++) {
                int w = ways[s];                            // without this element
                if (s - d >= 0 && s - d < size) w += ways[s - d];       // with it
                next[s] = w >= MOD ? w - MOD : w;
            }
            ways = next;
        }
        System.out.println((ways[zero] - 1 + MOD) % MOD);   // without the empty subset
    }
}
```

#### Time complexity

**O(n · W)**, where W is the sum of all |v − a|, the width of the range. An element is at most 499 away from a, so W ≤ 249,500, and there are at most about 1.25 · 10^8 steps. That is around one second by the rough guide. In fact each step is only an addition and a comparison on neighbouring places, and all official tests with n = 500 ran without a problem.

#### Space complexity

**O(W)**: two arrays with at most 249,501 `int` values, about 1 MB each.

#### The bridge to the next approach

> "It works, but the range contains sums that can never come back to 0. If all negative distances together are −2, then a positive sum of 3 is lost for good. And I dislike the shift and the second array. Both come from mixing two directions. The order of the elements doesn't matter, so I can take first all elements above a, and then the others. Better still, I keep them completely apart: one table for the surplus, one for the deficit. A balanced subset has the same amount on both sides."

### Approach 4: Two small tables, one for each side (recommended)

#### What I say out loud

> "For the elements above a, I count the subsets by their total surplus. For the others, I count the subsets by their total deficit, as a positive number. Both are standard knapsack tables with one row and a loop that runs downwards. For every amount s, each selection with surplus s fits to each selection with deficit s. So I multiply and add up. No amount larger than the smaller of the two totals can be balanced, so that's the size of the tables."

#### Intuition

A balanced subset is a pair: some elements above a with a total surplus s, and some elements not above a with a total deficit s.

```mermaid title="Example 1: two tables, joined at equal amounts"
flowchart LR
    A["1 1 2 3 4, a = 2"] --> B["above: 3, 4 with surplus 1, 2"]
    A --> C["not above: 1, 1, 2 with deficit 1, 1, 0"]
    B --> D["over = 1 1 1"]
    C --> E["under = 2 4 2"]
    D --> F["s = 0: 1 * 2, s = 1: 1 * 4, s = 2: 1 * 2"]
    E --> F
    F --> G["8 - 1 = 7"]
```

Notice the case s = 1: one way to get the surplus 1 (take the 3), and four ways to get the deficit 1 (one of two 1s, with or without the 2). Together 4 subsets: twice {1, 3} and twice {1, 2, 3}.

How large can the amounts get? Say k elements are above a, each with a surplus of at most 500 − a. The other n − k have a deficit of at most a − 1. The table size is the smaller of the two totals. If k is large, the deficit side is short of elements, and the other way round. I checked every a and every k for n = 500: the smaller total is at most **62,250**, for example with a = 251, 250 elements with value 1 and 250 with value 500. That is four times smaller than the range of Approach 3.

#### Algorithm

1. Compute `above`, the total surplus, and `below`, the total deficit. `limit` is the smaller one.
2. Make `over` and `under` with the places 0 to `limit`. Both start with 1 at the place 0: taking nothing.
3. For each element v: if v > a, add the distance v − a to `over`. Otherwise add a − v to `under`.
4. To add a distance d: for s from `limit` down to d, `ways[s] += ways[s - d]`, reduced by the modulus.
5. Add up `over[s] * under[s]` for all s. Subtract 1 for the empty subset.

#### Why it is correct

- **Every wanted subset is counted once:** split it into its elements above a and the rest. This split is unique. The average is a exactly when both parts have the same amount s. So the subset is one of the `over[s] * under[s]` pairs, for exactly one s.
- **Every pair is a wanted subset**, or the empty one: the two parts have no element in common, because each element belongs to one side.
- **The limit loses nothing:** an amount above `limit` can't be reached by the weaker side, so its product would be 0. And larger amounts are never needed to compute smaller ones, since the loop reads only `ways[s - d]` with d ≥ 0.
- **Distance 0:** for v = a, the step is `ways[s] += ways[s]`. It doubles every entry, and that's right: each subset exists without and with this element. So elements equal to a need no special case.

**The 20-second version to say to the interviewer:**

> "The average is a exactly when the distances to a add up to 0. So the total surplus of the chosen elements above a equals the total deficit of the chosen elements below. I count the subsets for each amount on both sides with a knapsack array. Then I multiply the counts for equal amounts, add them up, and take away the empty subset."

#### Dry run

Example 1: the surplus total is 1 + 2 = 3, the deficit total is 1 + 1 = 2. So `limit` = 2.

| Element | Side and distance | `over[0..2]` | `under[0..2]` |
|---|---|---|---|
| start | | `1 0 0` | `1 0 0` |
| 1 | deficit 1 | `1 0 0` | `1 1 0` |
| 1 | deficit 1 | `1 0 0` | `1 2 1` |
| 2 | deficit 0, doubles | `1 0 0` | `2 4 2` |
| 3 | surplus 1 | `1 1 0` | `2 4 2` |
| 4 | surplus 2 | `1 1 1` | `2 4 2` |

The surplus 3 (taking both 3 and 4) has no place in the array. It is not needed, because the deficit is at most 2.

| s | `over[s]` | `under[s]` | Product | Total |
|---|---|---|---|---|
| 0 | 1 | 2 | 2: the empty subset and {2} | 2 |
| 1 | 1 | 4 | 4 | 6 |
| 2 | 1 | 2 | 2: {1, 1, 4} and {1, 1, 2, 4} | 8 |

It prints 8 − 1 = `7`.

#### Java code

```java title="Approach 4: two small tables, one for each side (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), a = Integer.parseInt(st.nextToken());
        int[] value = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) value[i] = Integer.parseInt(st.nextToken());
        int above = 0, below = 0;                           // total surplus and total deficit
        for (int v : value) {
            if (v > a) above += v - a;
            else below += a - v;
        }
        int limit = Math.min(above, below);                 // no larger sum can be balanced
        int[] over = new int[limit + 1], under = new int[limit + 1];
        over[0] = under[0] = 1;                             // take nothing
        for (int v : value) {
            if (v > a) add(over, v - a);
            else add(under, a - v);                         // v == a: distance 0, doubles every entry
        }
        long found = 0;
        for (int s = 0; s <= limit; s++) found = (found + (long) over[s] * under[s]) % MOD;
        System.out.println((found - 1 + MOD) % MOD);        // without the empty subset
    }

    /** One more element that may be taken once. ways[s] = subsets with the sum s. */
    static void add(int[] ways, int d) {
        for (int s = ways.length - 1; s >= d; s--) {        // downwards: use it at most once
            int w = ways[s] + ways[s - d];
            ways[s] = w >= MOD ? w - MOD : w;
        }
    }
}
```

#### Time complexity

**O(n · L)**, where L = `limit` is the smaller of the two totals, at most 62,250. So there are at most about 3.1 · 10^7 simple steps, and the final loop adds L more. This is four times less than Approach 3 in the worst case. If a lies near the edge of the values, L is much smaller still.

#### Space complexity

**O(L)**: two arrays with at most 62,251 `int` values, about 500 KB together.

## 5. Comparison table

n = the number of elements, S = their sum (at most 250,000), W = the sum of all distances to a (at most 249,500), L = the smaller one of total surplus and total deficit (at most 62,250). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every subset | O(2^n) | O(2^n) | O(n) call stack |
| 2. Table over number and sum | O(n² · S) | O(n² · S) | O(n · S), about 500 MB |
| 3. Subtract the average | O(n · W) | O(n · W) | O(W), about 2 MB |
| 4. Two tables, one per side | O(n · L) | O(n · L) | O(L), about 500 KB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every subset | Follows the definition | Only for about 25 elements | To test the others |
| 2. Table over number and sum | No idea needed; knows the size of each subset | Much too slow and too large | If the size of the subset is part of the question, with small limits |
| 3. Subtract the average | One table, short code | Negative sums, second array, about 10^8 steps | If you have the main idea and little time |
| 4. Two tables, one per side | Smallest and fastest, two standard loops | A second small idea: join the sides | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The main idea is the subtraction of a, and it should be said first and loudly. The split into two sides is the finishing touch.

**If you only get to Approach 3:** give it. It has the right idea, and it passes. Then mention that sums which can't return to 0 are wasted.

**Is it optimal?** I don't claim that. With multiplication of polynomials by a fast transform, the dependence on n can be reduced further in theory. For 3.1 · 10^7 steps nobody needs that.

**When another one is better in practice:** Approach 2 with small limits, if the question also asks for the number of elements, for example "exactly k elements with average a".

**Where to stop:** after Approach 4. Test the empty subset and the negative remainder, and be done.

## 7. Interview script: code it and test it

### What I say while coding

> "First I compute both totals. The smaller one is the size of my arrays. If one side is empty, it is 0, and the arrays have one place."

> "Both arrays start with 1 at place 0. That stands for taking nothing from this side."

> "`add` is the usual 0/1 knapsack loop, from the right to the left. `v == a` goes to the second case with distance 0. The loop then reads and writes the same place, and doubles it."

> "Two numbers below the modulus add up to less than 2^31, so an `int` is enough for the sum. One comparison replaces the remainder."

> "The product needs a `long`, so I cast before I multiply."

> "At the end: minus 1 for the empty subset. If the remainder is 0, that would be −1. So I add the modulus and reduce again."

### Testing out loud

**A normal case, Example 1:** 2 + 4 + 2 = 8, minus 1. It prints `7`. Correct.

**One element equal to a, `1 5` with `5`:** `limit` is 0. The element has distance 0 and doubles `under[0]` to 2. 1 · 2 − 1 = `1`. Correct.

**One element not equal to a, `1 5` with `4`:** the deficit is 1, the surplus 0, so `limit` is 0. The loop from 0 down to 1 doesn't run. 1 · 1 − 1 = `0`. Correct.

**All on one side, `3 3` with `4 5 9`:** the deficit is 0, so `limit` is 0. Nothing is added. It prints `0`. Correct.

**All equal to a, `3 3` with `3 3 3`:** `under[0]` becomes 2, 4, 8. It prints `7`. Correct.

**An average that is not whole, `2 2` with `1 4`:** the deficit is 1, the surplus 2, so `limit` is 1. `under` is `1 1`, and `over` stays `1 0`. The sum is 1 · 1 + 0 · 1 = 1, minus 1. It prints `0`. Correct.

**A remainder of 0:** one official test has 72 elements and a = 2. It contains 32 ones, and all other values are 18 or more. The count with the empty subset is a multiple of 10^9 + 7. So the expected output is `1000000006`, and the program prints it. Without the correction it prints −1.

**The largest case:** 500 elements with value 500 and a = 500. All subsets count: 2^500 − 1, which is `390483006` modulo 10^9 + 7. Correct.

**Official tests:** the site stores nine CSES tests, five of them with n = 500. Approaches 3 and 4 pass all of them. Approach 2 was run on the four tests with n ≤ 72, and Approach 1 on the three with n ≤ 10. They pass those.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Places count, exact average, no empty subset |
| All subsets | 3 min | The check sum = a · count |
| Table with two indices | 6 min | Its meaning and its cost |
| Subtract a | 7 min | Why the size disappears; the table with negative sums |
| Two sides | 6 min | Same amount, multiply, the limit |
| Code | 7 min | Two totals, `add`, the final sum |
| Test | 5 min | Example 1, 3 3 3, one side empty |
| Challenges and follow-ups | 7 min | The bound, distance 0 |

**Where the time should go:** into the step from two indices to one. Write the equation down: sum of v = a · c, then move a · c to the left.

**If you get stuck:**

1. Solve the problem for a fixed size c first. Then the wanted sum is known, a · c. What changes from c to c + 1?
2. Take a = 0 in your head and allow negative numbers. How would you count then? Then shift the general problem to this case.
3. If the result is too large, print the arrays after each element for `1 1 2 3 4`. A wrong loop direction is visible at the second element.

## 9. Interviewer challenges

### About the idea

#### Why can you forget the number of elements after the subtraction?

**What they are testing:** whether the central step is understood, not only used.

**How to reason:** write down the condition and look where c appears.

**What I say:** "The condition is: sum of v equals a times c. The right side has c summands a, one for each chosen element. I can give one a to each element: the sum of (v − a) is 0. Every chosen element now pays its own a. So the condition no longer contains c, and two half-finished subsets with the same new sum have the same future, whatever their sizes are."

**Nuance:** this needs a to be known in advance. If the question were "count for every possible average", one table for one a wouldn't be enough.

#### How do you know that amounts above the limit can be ignored? You cut the table.

**What they are testing:** whether a shortcut is proven.

**How to reason:** who reads those entries?

**What I say:** "Two places could read them: the final sum and the later steps. In the final sum, an amount above the smaller total has 0 ways on the weaker side, so its product is 0. In the later steps, an entry s is computed from s and s − d, never from a larger place. So the entries above the limit have no influence on anything that I use."

**Nuance:** this second reason fails in Approach 3. There, a negative distance leads from a large sum back to a smaller one. If you cut that table, you must sort the elements first: one side, then the other.

### About the details

#### What happens to elements that are equal to a?

**What they are testing:** care with a special case that seems to need its own code.

**How to reason:** put d = 0 into the loop.

**What I say:** "They have distance 0. The loop then does `ways[s] = ways[s] + ways[s]` for every s, so all entries double. This is what I want: every selection exists with and without this element. If all elements are equal to a, I get 2^n, minus 1 for the empty subset."

**Nuance:** one could count these elements and multiply with a power of two at the end. It's the same result. But leaving them out is wrong: Example 1 would give 3.

#### Could you use one array for Approach 3, too?

**What they are testing:** whether you know the reason for the direction of the loop.

**How to reason:** on which side is the value that is read, for d > 0 and for d < 0?

**What I say:** "Yes, but the direction must depend on the sign. For d > 0, I read a place to the left, so I go from right to left. For d < 0, I read a place to the right, so I go from left to right. With a fixed direction, one kind of element could be used several times. I tried it with the loop always going up: Example 1 gives 9 instead of 7."

**Nuance:** the two tables of Approach 4 avoid the question, because all distances are 0 or positive there.

## 10. Follow-up questions the interviewer might ask

**"Count the subsets with an average of at least a."**
Then the sum of the distances must be 0 or more. For each surplus s, multiply `over[s]` with the sum of all `under[t]` for t ≤ s. The surplus table now needs all its places, up to the total surplus. O(n · W) time and O(W) space. Take away the empty subset again.

**"The average is a fraction, p / q."**
Multiply everything by q: the condition is that the sum of (q · v − p) is 0. The method stays the same, and the distances get up to q times larger. O(n · q · W) time at most.

**"Does at least one such subset exist?"**
Use [[cses-money-sums|a table with true and false]] for each side. The amount s = 0 counts only if some element is equal to a, and any common amount s > 0 is a "yes". With bits packed into `long` words this takes O(n · L / 64) time and O(L) space.

**"Print one such subset."**
Keep the tables after each element, or store for each amount which element reached it first. Then walk back from a common amount on both sides. O(n · L) time. The simple version needs O(n · L) space, as bits about 4 MB for each side.

**"n is 40, and the values go up to 10^9."**
Then a table over sums is impossible. Subtract a, split the elements into two halves, and look for pairs of half sums that add up to 0, as in [[cses-meet-in-the-middle|Meet in the Middle]]. O(n · 2^(n/2)) time and O(2^(n/2)) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing whole numbers.** The check `sum / count == a` accepts {1, 4} for a = 2, because 5 / 2 is 2 in Java. Example 1 then gives `18` instead of `7` (verified).
- **Leaving out the elements equal to a.** Example 1 gives `3`, and `3 3` with `3 3 3` gives `0` instead of 7 (verified).
- **Forgetting the empty subset.** Example 1 gives `8`, and `1 5` with `4` gives `1` instead of 0 (verified).
- **Keeping the size as an index.** It is right but has 6 · 10^10 steps.

### Implementation mistakes

> [!MISTAKE] The loop over the sums runs upwards
> Then one element can be used several times. In Approach 4, Example 1 gives `17` instead of `7` (verified). The test `3 3` with `3 3 3` still gives 7, so it does not show this mistake.

- **A negative output.** `(found - 1) % MOD` without adding the modulus prints `-1` for the official test with 72 elements. The expected output is 1000000006 (verified).
- **One array for both signs with a fixed direction.** Example 1 gives `9` in Approach 3 (verified). Example 2 still gives the right 3.
- **Multiplying two `int` values.** `over[s] * under[s]` can be close to 10^18. Cast one of them to `long` first.
- **Using the sum as an index without the shift.** The place −1 does not exist.

## 12. Pattern recognition

**The pattern:** counting subset sums after a **change of the values**. A condition that mixes the sum and the number of elements becomes a condition on one sum. The rest is a [[a11-knapsack|0/1 knapsack]] on each side.

**Signals in the problem statement:**

- "Average equal to a", or "sum equal to a times the length".
- The values are small (500) and n is small (500), but 2^n is not.
- The answer is a count modulo a prime.
- The first table that comes to mind has one index too many.

**Related problems in this list:**

- [[cses-money-sums|Money Sums]]: which sums are possible at all.
- [[cses-two-sets-ii|Two Sets II]]: counts subsets with one fixed sum.
- [[nc-target-sum|Target Sum]]: positive and negative numbers with a wanted sum.
- [[cses-book-shop|Book Shop]]: the 0/1 knapsack from the beginning, with the direction of the loop.
- [[cses-coding-company|Coding Company]]: another counting problem where a new view of the cost shrinks the table.

**Takeaway:** if a goal moves by the same amount with every chosen element, subtract this amount from the elements. Then the goal stands still.

## 13. 60-second revision card

**Key insight:** average a means: the distances v − a add up to 0. The chosen surplus equals the chosen deficit.

**Invariant:** after some elements, `over[s]` and `under[s]` are the numbers of subsets of the elements seen on that side with the total distance s.

**Complexity:** O(n · L) time with L ≤ 62,250, about 3.1 · 10^7 steps. O(L) space.

**Code skeleton** (with the fixed bound 62,250 instead of the computed limit):

```java title="Subsets with Fixed Average, two sides"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 502 numbers to read
        int n = in.nextInt(), a = in.nextInt(), limit = 62_250;
        int[][] ways = new int[2][limit + 1];               // [0]: above a, [1]: not above a
        ways[0][0] = ways[1][0] = 1;
        for (int i = 0; i < n; i++) {
            int d = in.nextInt() - a;
            int[] side = ways[d > 0 ? 0 : 1];
            d = Math.abs(d);
            for (int s = limit; s >= d; s--) side[s] = (side[s] + side[s - d]) % 1_000_000_007;
        }
        long found = 1_000_000_006;                         // minus 1 for the empty subset
        for (int s = 0; s <= limit; s++) found = (found + (long) ways[0][s] * ways[1][s]) % 1_000_000_007;
        System.out.println(found);
    }
}
```

**Main traps:**

- Never divide.
- Elements equal to a double everything. Don't leave them out.
- The loop over the sums runs downwards.
- Subtract the empty subset, and keep the remainder positive.

**What to say in one breath:** "I subtract the average from every element. A subset fits if its distances add up to zero, so the surplus above equals the deficit below. I count subsets by amount on both sides with a one-row knapsack, multiply the counts for equal amounts, add up, and subtract one for the empty subset. That's n times at most 62,250 steps."
