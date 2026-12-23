---
problemId: cses-range-interval-queries
title: Range Interval Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/3163
difficulty: hard
patterns: [range-queries, offline-queries, fenwick-tree, coordinate-compression, sorting]
relatedLessons: [a12-fenwick, a12-segment-trees, a3-binary-search, a3-merge-sort, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array x with n numbers and q questions. A question has four numbers a, b, c and d. Count the places i from a to b whose value x_i is at least c and at most d.

So there are two conditions: one on the place, and one on the value.

**Example 1** (the CSES example)

```text
Input                 Output
8 4                   2
3 2 4 5 1 1 5 3       0
2 4 2 4               8
5 6 2 9               1
1 8 1 5
3 3 4 4
```

The places 2 to 4 hold 2, 4, 5. Two of them are between 2 and 4. The places 5 and 6 both hold a 1, which is too small. All eight values are between 1 and 5. Place 3 holds a 4, so the last answer is 1.

**Example 2** (an extra example)

```text
Input                 Output
6 4                   2
5 1 9 5 3 7           2
2 6 3 6               0
1 5 5 5               5
3 4 6 8
1 6 2 9
```

The places 2 to 6 hold 1, 9, 5, 3, 7. The 5 and the 3 are between 3 and 6. In the places 1 to 5, the value 5 stands twice, and both places count. Neither 9 nor 5 is between 6 and 8. In the last question, only the 1 is outside of 2 to 9.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for all values.
- 1 ≤ a ≤ b ≤ n and 1 ≤ c ≤ d ≤ 10^9 for each question.
- The array never changes.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Each of the two conditions alone is easy. The difficulty is to have both at the same time.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. How many values does it look at for n = q = 200,000?
3. Solve the problem without a and b, so that every question is about the whole array.
4. Solve it for questions that always start at place 1. What is still missing for the real problem?
5. Test with both examples, with equal values, and with limits c and d that are not in the array.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A question about the places a to b is a difference of two easier questions: one about the places 1 to b, and one about the places 1 to a − 1. Both have the same c and d. So you only need questions about the beginning of the array.

> [!HINT] Hint 2: the kind of tool you need
> Go through the array from left to right and collect the values you have seen. If you stop at the right place, the collection holds exactly the first b values. The condition on the place is gone. You need a collection that takes in a value and counts how many of its values are from c to d, both quickly. You may read all questions before you start.

> [!HINT] Hint 3: almost the whole plan
> Sort the values and give each one its rank. Cut each question into two halves: "minus the count at place a − 1" and "plus the count at place b". Hang each half on its place. Walk through the array, and add each value to a Fenwick tree over the ranks. After each place, answer the halves that hang there with a difference of two prefix sums.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, 0, 8, 1
- [ ] Example 2 gives 2, 2, 0, 5
- [ ] Places with equal values are all counted
- [ ] A question that starts at place 1 works
- [ ] c and d may be numbers that are not in the array

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count places, not different values. So if a value fits and stands at three places of the range, it counts three times?

**Interviewer:** Yes. You count the indices i.

**Me:** Are all four limits included?

**Interviewer:** Yes, a, b, c and d are all included.

**Me:** Let me draw Example 2. I put the place on one side and the value on the other side. Then a question is a rectangle.

```text
value
  9  |  .   .   *   .   .   .
  7  |  .   .   .   .   .   *
     |    +-------------------+
  6  |  . | .   .   .   .   . |
  5  |  * | .   .   *   .   . |     question 2 6 3 6:
  4  |  . | .   .   .   .   . |     2 stars in the box
  3  |  . | .   .   .   *   . |
     |    +-------------------+
  2  |  .   .   .   .   .   .
  1  |  .   *   .   .   .   .
     +---------------------------
        1   2   3   4   5   6   place
```

**Me:** So there is one star in each column, and I count the stars inside of a box. Does the array change?

**Interviewer:** No.

**Me:** May I read all questions before I answer the first one?

**Interviewer:** Yes. Print the answers in the order of the input.

**Me:** And do c and d have to be values from the array?

**Interviewer:** No, they can be any numbers in the limits.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 looks are too many. A question may cost some hundred steps at most. |
| Values up to 10^9 | I can't keep a counter for each possible value. At most n different ones occur. |
| 1 ≤ c ≤ d ≤ 10^9 | c − 1 can be 0 and d + 1 can be 10^9 + 1. Both fit into an `int`. |
| a ≥ 1 | a − 1 can be 0. That means "no places before". |
| The array never changes | I can prepare it once. |
| Time limit 1 s | Up to 1,000,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Places are counted, not different values | I need counters, not sets. Counts of two parts may be added and subtracted. |
| All limits are included | I subtract the count at a − 1 and the count up to c − 1. |
| c and d can be any numbers | I must search for them in the sorted values. A direct lookup isn't possible. |
| All questions are known at the start | I can answer them in another order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Many questions may need the same place | Nothing forbids it. So I need a list per place. |
| The answer can be 0 | No value may fit. The output is then `0`, not an empty line. |

### Edge cases I will keep in mind

- One place, with a fitting and a non-fitting question.
- All values equal.
- c and d that are not in the array: between two values, below all, above all.
- The limits 1 and 10^9.
- The same question twice, and a question that starts where another one ended.

## 4. Think out loud: from first idea to best solution

> "Two conditions at once are hard. If only the places mattered, there would be nothing to count. If only the values mattered, I'd sort them once and use binary search. So I look for a way to get rid of one condition. Blocks of sorted values do it for most of the range. Walking through the array in the right order does it completely."

### Approach 1: Look at every place (too slow)

#### What I say out loud

> "For a question, I go from a to b and compare each value with c and d."

#### Intuition

It is the statement as a loop. One condition is the loop, and the other one is the `if`.

#### Algorithm

1. Read the array.
2. For each question, set a counter to 0.
3. For each place from a to b, raise the counter if c ≤ x_i ≤ d.
4. Print the counter.

#### Why it is correct

The loop visits each place from a to b once and no other place. It counts a place exactly if its value fulfils the second condition.

#### Dry run

Example 2, array `5 1 9 5 3 7`.

| Question | Values that are read | Values that fit | Counter after each value | Answer |
|---|---|---|---|---|
| 2 6 3 6 | 1, 9, 5, 3, 7 | 5, 3 | 0, 0, 1, 2, 2 | 2 |
| 1 5 5 5 | 5, 1, 9, 5, 3 | 5, 5 | 1, 1, 1, 2, 2 | 2 |
| 3 4 6 8 | 9, 5 | none | 0, 0 | 0 |
| 1 6 2 9 | 5, 1, 9, 5, 3, 7 | 5, 9, 5, 3, 7 | 1, 1, 2, 3, 4, 5 | 5 |

#### Java code

```java title="Approach 1: look at every place (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = next(in);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = next(in), b = next(in), c = next(in), d = next(in);
            out.append(scan(x, a, b, c, d)).append('\n');
        }
        System.out.print(out);
    }

    /** How many places from a to b hold a value from c to d. */
    static int scan(int[] x, int a, int b, int c, int d) {
        int count = 0;
        for (int i = a; i <= b; i++) {
            if (c <= x[i] && x[i] <= d) count++;
        }
        return count;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another and is much faster than `Scanner`. This matters here, because there can be a million numbers. The answers go into one `StringBuilder`.

#### Time complexity

**O(n · q)** in the worst case. A question reads b − a + 1 values, up to n. For 200,000 questions about nearly the whole array, that is about 4 · 10^10 comparisons with c, and many more with d. By the rough rule of 10^8 simple steps per second, this takes minutes.

#### Space complexity

**O(1)** besides the array and the output, which I don't count in any approach.

#### The bridge to the next approach

> "For long ranges, I read the same values again and again. If the values of a range were sorted, I'd find the ones from c to d with two binary searches. But I can't sort every possible range in advance. I can sort pieces of a fixed length, though. A long range contains many complete pieces."

### Approach 2: Sorted blocks (too slow in the worst case)

#### What I say out loud

> "I cut the array into blocks of √n places. For each block, I keep a sorted copy. In a question, complete blocks are answered by two binary searches. The places at both ends, which don't fill a block, are checked one by one in the original array."

#### Intuition

Example 2, with blocks of 2 places:

```text
place             1   2 | 3   4 | 5   6
original          5   1 | 9   5 | 3   7
sorted copy       1   5 | 5   9 | 3   7

question 2 6 3 6:
                      1 |  5  9 |  3  7
                 single    block    block
                 1: no    one fits  one fits        answer 2
```

Notice that I need both arrays. In the sorted copy, a value has lost its place inside the block. So the single place 2 must be read in the original array.

This is called **square root decomposition**: √n blocks with √n places each.

#### Algorithm

1. Copy the array. Sort each block of `width` = √n places in the copy.
2. For a question, start at place a.
3. If a block begins here and ends inside of the range, find with binary search how many of its values are smaller than d + 1, and how many are smaller than c. Add the difference and jump over the block.
4. Otherwise, check this one place in the original array and go on by one.

#### Why it is correct

The steps cover each place from a to b exactly once, alone or as a part of a complete block. A single place is compared with c and d directly.

In a sorted block, the values smaller than c stand at the beginning, and the values smaller than d + 1 also. Since c ≤ d, the first group is a part of the second one. The difference is the number of values from c to d. The values are whole numbers, so "smaller than d + 1" is the same as "at most d".

#### Dry run

Example 2, with the blocks [5, 1], [9, 5], [3, 7]. In a block, the first number counts the values below d + 1, the second one those below c.

| Question | Single places | Complete blocks | Answer |
|---|---|---|---|
| 2 6 3 6 | place 2 has 1: no | block 2: 1 − 0, block 3: 1 − 0 | 2 |
| 1 5 5 5 | place 5 has 3: no | block 1: 2 − 1, block 2: 1 − 0 | 2 |
| 3 4 6 8 | none | block 2: 1 − 1 | 0 |
| 1 6 2 9 | none | block 1: 2 − 1, block 2: 2 − 0, block 3: 2 − 0 | 5 |

#### Java code

```java title="Approach 2: sorted blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n];                               // places 0 to n - 1 here
        for (int i = 0; i < n; i++) x[i] = next(in);
        int width = (int) Math.sqrt(n);                     // places per block
        int[] sorted = x.clone();                           // the same values, sorted inside each block
        for (int s = 0; s < n; s += width) Arrays.sort(sorted, s, Math.min(n, s + width));

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int i = next(in) - 1, end = next(in), c = next(in), d = next(in);       // places i to end - 1
            int count = 0;
            while (i < end) {
                if (i % width == 0 && i + width <= end) {   // a whole block lies in the range
                    count += below(sorted, i, i + width, d + 1) - below(sorted, i, i + width, c);
                    i += width;
                } else {
                    if (c <= x[i] && x[i] <= d) count++;
                    i++;
                }
            }
            out.append(count).append('\n');
        }
        System.out.print(out);
    }

    /** The first index from lo to hi - 1 whose entry is at least value, or hi. The part must be sorted. */
    static int below(int[] sorted, int lo, int hi, int value) {
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] < value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + q · √n · log n)** in the worst case. For n = 200,000, the width is 447. A question about the whole array searches in 447 complete blocks, twice in each, with about 9 steps per search. That is about 8,000 steps, and 1.6 · 10^9 for all questions.

A larger width makes the searches fewer but the ends longer. I tried some widths with 200,000 questions on my laptop, one run each:

| Width | Ranges nearly the whole array | Random ranges |
|---|---|---|
| 447 | 7.0 s | 2.7 s |
| 1,000 | 5.2 s | 2.3 s |
| 2,000 | 5.4 s | 2.6 s |
| 4,000 | 7.6 s | 3.8 s |
| 8,000 | 14.0 s | 7.0 s |

These times come from one laptop with JDK 17, while other programs were running. The best width helps a little, but it doesn't reach 1 second.

#### Space complexity

**O(n)** for the sorted copy.

#### The bridge to the next approach

> "The blocks throw away half of the difficulty only for the middle part, and there are too many blocks. Let me look at the drawing again. The answer for the places a to b is the count up to b minus the count up to a − 1. So all my boxes start at the left side. If I walk through the array from left to right and collect the values, then at place b my collection holds exactly the first b values. The condition on the place is fulfilled by the moment at which I ask. What remains is: how many values in the collection are from c to d? The collection grows, and I need sums over ranges of counters. That's a Fenwick tree."

### Approach 3: Two halves per question and a Fenwick tree (recommended)

#### What I say out loud

> "I split each question into two halves: plus the count for the places 1 to b, minus the count for the places 1 to a − 1. I hang each half on its place. Then I go through the array once and add each value to a Fenwick tree, at its rank. After each place, I answer the halves that hang there. Everything is known in advance, so I can do this offline."

#### Intuition

First the split. The question 2 6 3 6 of Example 2:

```text
places 1-6     5   1   9   5   3   7        from 3 to 6:  5, 5, 3  -> 3
places 1-1     5                            from 3 to 6:  5        -> 1
               -
places 2-6         1   9   5   3   7        3 - 1 = 2
```

Notice that the 5 at place 1 is in both counts, so it disappears in the difference. The values before a don't disturb the result.

Now the order. Answering questions in another order than the input is called working **offline**. [[cses-distinct-values-queries|Distinct Values Queries]] introduces it with one moment per question, the right end. Here each question has two moments, a − 1 and b:

```mermaid title="Example 2: which halves are answered after which place"
flowchart LR
    P1["place 1: 5 comes in, q1 minus 1"] --> P2["place 2: 1 comes in, q3 minus 0"]
    P2 --> P3["place 3: 9 comes in"]
    P3 --> P4["place 4: 5 comes in, q3 plus 0"]
    P4 --> P5["place 5: 3 comes in, q2 plus 2"]
    P5 --> P6["place 6: 7 comes in, q4 plus 5, q1 plus 3"]
```

Notice that q1 appears twice: −1 after place 1 and +3 after place 6. The minus halves of q2 and q4 belong to place 0. There the collection is empty, so they are 0 and nobody has to answer them.

The last part is the collection. The values go up to 10^9, but only their order matters. I sort all n values, and the rank of a value is the number of values that are at most this one. This is called **coordinate compression**. The counters per rank are in a [[a12-fenwick|Fenwick tree]]: `tree[r]` holds the sum of a block of ranks that ends at r, and a sum of the first ranks reads at most log n entries. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains the tree.

#### Algorithm

1. Read the array and sort a copy.
2. `upTo(v)`: a binary search for the number of array values that are at most v.
3. For question i, store `low` = `upTo(c - 1)` and `high` = `upTo(d)`. Hang the half number 2i on place a − 1 and the half number 2i + 1 on place b.
4. For each place p from 1 to n:
   1. Add 1 to the tree at the rank of x_p.
   2. For each half at p: count = sum of the ranks 1 to `high` minus the sum of the ranks 1 to `low`. Add it to the answer if the number of the half is odd, or else subtract it.
5. Print the answers in the order of the input.

#### Why it is correct

**Invariant:** when the halves of place p are answered, the tree holds exactly the values at the places 1 to p, each one at its rank.

**The ranks are right.** Equal values have the same rank, and a larger value has a larger rank. A value is at most d exactly if its rank is at most `high`. To see it: if the value v is at most d, then all values up to v are also values up to d, so the rank of v is at most `high`. If v is larger than d, then v itself is counted in its rank but not in `high`, so the rank is larger. In the same way, a value is smaller than c exactly if its rank is at most `low`. This argument never needs c or d to be in the array.

So a half at place p gets the number of places i ≤ p with c ≤ x_i ≤ d. Call it f(p). The answer is f(b) − f(a − 1). Each place before a is counted in both numbers and disappears. Each place from a to b is only in the first one. For a = 1, the second number is f(0) = 0.

**The 30-second version to say to the interviewer:**

> "A question about places a to b is the count up to b minus the count up to a − 1. So I only need counts for the beginning of the array. I read all questions first and hang both halves on their places. Then I walk through the array and put each value into a Fenwick tree by its rank. At place p the tree holds exactly the first p values, so I get the number of values from c to d as a difference of two prefix sums. That's log n per value and per half."

#### Dry run

Example 2. The sorted values are 1, 3, 5, 5, 7, 9. The values 1, 3, 5, 7, 9 have the ranks 1, 2, 4, 5, 6. No value has rank 3, because the two 5s share rank 4.

| Question | c, d | `low` | `high` | Minus at place | Plus at place |
|---|---|---|---|---|---|
| q1 | 3, 6 | 1 | 4 | 1 | 6 |
| q2 | 5, 5 | 2 | 4 | 0 | 5 |
| q3 | 6, 8 | 4 | 5 | 2 | 4 |
| q4 | 2, 9 | 1 | 6 | 0 | 6 |

The walk through the array:

| p | x | Rank | `tree[1..6]` | Halves that are answered |
|---|---|---|---|---|
| 1 | 5 | 4 | 0 0 0 1 0 0 | q1 minus: 1 − 0 = 1, answer −1 |
| 2 | 1 | 1 | 1 1 0 2 0 0 | q3 minus: 2 − 2 = 0, answer 0 |
| 3 | 9 | 6 | 1 1 0 2 0 1 | |
| 4 | 5 | 4 | 1 1 0 3 0 1 | q3 plus: 3 − 3 = 0, answer 0 |
| 5 | 3 | 2 | 1 2 0 4 0 1 | q2 plus: 4 − 2 = 2, answer 2 |
| 6 | 7 | 5 | 1 2 0 4 1 2 | q4 plus: 6 − 1 = 5, answer 5; q1 plus: 4 − 1 = 3, answer 2 |

The answer of q1 is −1 for some time. That is fine, since its second half comes later.

#### Java code

```java title="Approach 3: two halves per question and a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = next(in);
        int[] sorted = Arrays.copyOfRange(x, 1, n + 1);
        Arrays.sort(sorted);

        int[] low = new int[q], high = new int[q];          // question i counts the ranks low + 1 to high
        int[] first = new int[n + 1];                       // first[p] = a half question at place p, -1 = none
        int[] more = new int[2 * q];                        // the next half question at the same place
        Arrays.fill(first, -1);
        for (int i = 0; i < q; i++) {
            int a = next(in), b = next(in);
            low[i] = upTo(sorted, next(in) - 1);
            high[i] = upTo(sorted, next(in));
            more[2 * i] = first[a - 1];                     // even number 2i: subtract, at place a - 1
            first[a - 1] = 2 * i;
            more[2 * i + 1] = first[b];                     // odd number 2i + 1: add, at place b
            first[b] = 2 * i + 1;
        }

        int[] tree = new int[n + 1];                        // Fenwick tree: values seen so far, per rank
        int[] answer = new int[q];
        for (int p = 1; p <= n; p++) {                      // at place 0 nothing is counted yet
            for (int r = upTo(sorted, x[p]); r <= n; r += r & -r) tree[r]++;
            for (int half = first[p]; half >= 0; half = more[half]) {
                int i = half / 2;
                int count = sum(tree, high[i]) - sum(tree, low[i]);
                answer[i] += half % 2 == 1 ? count : -count;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    /** How many values with rank 1 to rank have been seen so far. */
    static int sum(int[] tree, int rank) {
        int sum = 0;
        for (; rank > 0; rank -= rank & -rank) sum += tree[rank];
        return sum;
    }

    /** How many entries are at most value. For a value of the array this is its rank. */
    static int upTo(int[] sorted, int value) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The number of a half tells everything: divided by 2 it is the question, and the last bit is the sign. The halves are in linked lists made of two arrays, so there is no sort of the questions.

#### Time complexity

**O((n + q) log n)** in the worst case. Sorting takes O(n log n). Each question needs two binary searches, and each half needs two sums in the tree. Each value needs one binary search and one update. Every one of these has at most 18 steps, since 200,000 < 2^18.

In counted runs with n = q = 200,000, the tree operations together took about 8,780,000 steps. My laptop needed about 0.25 seconds for the whole program. A large part of it is reading a million numbers.

`Arrays.sort` for `int` is a kind of quicksort. The documentation of Java 17 says that it offers O(n log n) performance on all data sets.

#### Space complexity

**O(n + q)**: the array and its sorted copy, the tree, and five numbers per question. All together a few megabytes.

#### The bridge to the next approach

> "I'm satisfied with this. The condition is again that I know all questions in advance. If I had to answer at once, I'd go back to the sorted blocks. Their problem was that a long range has too many of them. With blocks of all sizes 1, 2, 4, 8 and so on, a long range needs only a few."

### Alternative: Sorted blocks of all sizes (merge sort tree)

#### What I say out loud

> "I run a merge sort from the bottom to the top, and I keep every level. Then I have sorted blocks of 1, 2, 4, 8 places. A range is put together from at most two blocks per level. In each block, two binary searches count the values from c to d."

#### Intuition

It is a [[a12-segment-trees|segment tree]] whose nodes are sorted lists. This structure is often called a **merge sort tree**. Here it is for Example 2:

```mermaid title="Example 2: each box holds the values of its places in sorted order"
flowchart TD
    A["places 1–8: 1 3 5 5 7 9"] --> B["places 1–4: 1 5 5 9"]
    A --> C["places 5–8: 3 7"]
    B --> D["1–2: 1 5"]
    B --> E["3–4: 5 9"]
    C --> F["5–6: 3 7"]
    C --> G["7–8: empty"]
```

The single places form one more level below, which isn't drawn. Notice that every level contains all values again. That's why the structure needs log n times the memory of the array.

The question 2 6 3 6 takes place 2 alone, the block 3–4 and the block 5–6. The question 1 6 2 9 needs only the blocks 1–4 and 5–6.

#### Algorithm

1. Extend the array to a power of two. The extra places get a very large number and are never asked.
2. Level 0 is the array. Level h has blocks of 2^h places. Each block is merged from two sorted blocks of level h − 1.
3. For a question, start at level 0 with the range from l to r (r not included). If l is odd, take block l and go one to the right. If r is odd, take the block before r. Then halve both numbers and go one level up. Stop when the range is empty.
4. In each taken block, count the values from c to d with two binary searches.

#### Why it is correct

An odd l is a right child, so its parent would also contain a place before the range. It must be taken alone. The same holds for the block before an odd r: it is a left child whose sibling is outside. After that, all remaining blocks come in complete pairs, and each pair is one block of the next level. So each place from a to b is in exactly one of the taken blocks. Inside of a block, the count is right for the same reason as in Approach 2.

#### Dry run

Example 2.

| Question | Taken blocks with their counts | Answer |
|---|---|---|
| 2 6 3 6 | place 2: 0, places 3–4: 1, places 5–6: 1 | 2 |
| 1 5 5 5 | place 5: 0, places 1–4: 2 | 2 |
| 3 4 6 8 | places 3–4: 0 | 0 |
| 1 6 2 9 | places 5–6: 2, places 1–4: 3 | 5 |

#### Java code

```java title="Alternative: sorted blocks of all sizes (merge sort tree)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int size = 1, levels = 1;
        while (size < n) {
            size *= 2;
            levels++;
        }
        int[][] row = new int[levels][size];                // row[h]: blocks of 2^h places, each one sorted
        for (int i = 0; i < size; i++) row[0][i] = i < n ? next(in) : Integer.MAX_VALUE;
        for (int h = 1; h < levels; h++) {
            int half = 1 << (h - 1);
            for (int s = 0; s < size; s += 2 * half) merge(row[h - 1], row[h], s, half);
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < q; k++) {
            int l = next(in) - 1, r = next(in), c = next(in), d = next(in);         // places l to r - 1
            int count = 0;
            for (int h = 0; l < r; h++) {                   // l and r count blocks of 2^h places
                if (l % 2 == 1) count += inBlock(row[h], l++ << h, 1 << h, c, d);
                if (r % 2 == 1) count += inBlock(row[h], --r << h, 1 << h, c, d);
                l /= 2;
                r /= 2;
            }
            out.append(count).append('\n');
        }
        System.out.print(out);
    }

    /** Merges the sorted halves from[s..] and from[s + half..] into one sorted block of to. */
    static void merge(int[] from, int[] to, int s, int half) {
        int i = s, j = s + half, endI = s + half, endJ = s + 2 * half;
        for (int k = s; k < endJ; k++) {
            if (j == endJ || i < endI && from[i] <= from[j]) to[k] = from[i++];
            else to[k] = from[j++];
        }
    }

    /** How many values of the sorted block row[start..start + length - 1] are from c to d. */
    static int inBlock(int[] row, int start, int length, int c, int d) {
        return below(row, start, start + length, d + 1) - below(row, start, start + length, c);
    }

    /** The first index from lo to hi - 1 whose entry is at least value, or hi. The part must be sorted. */
    static int below(int[] sorted, int lo, int hi, int value) {
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] < value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n + q log² n)** in the worst case. Building merges n numbers on each of 18 levels. A question takes at most two blocks per level, and each block costs two binary searches with at most 18 steps. In a counted run with 200,000 questions about nearly the whole array, 4,211,539 blocks were taken, about 21 per question. My laptop needed about 0.5 seconds.

#### Space complexity

**O(n log n)**. For n = 200,000 there are 19 levels with 262,144 numbers each, about 20 MB.

## 5. Comparison table

n = length of the array, q = number of questions. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at every place | O(n) per question | O(n · q) | O(1) |
| 2. Sorted blocks | O(√n log n) per question | O(n log n + q √n log n) | O(n) |
| 3. Two halves and Fenwick tree | O(log n) per question | O((n + q) log n) | O(n + q) |
| Alternative: merge sort tree | O(log² n) per question | O(n log n + q log² n) | O(n log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at every place | Very short, the array may change | Up to 4 · 10^10 looks | If the ranges are short |
| 2. Sorted blocks | Works online, little memory, easy to explain | Seconds instead of a fraction of a second | If n is some thousand, or if single values change |
| 3. Two halves and Fenwick tree | Fastest here, little memory | Needs all questions in advance | The answer in an interview |
| Alternative: merge sort tree | Works online, builds on merge sort | log² n per question, 20 MB | If each question must be answered at once |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the two ideas separately. First: the range of places becomes a difference of two beginnings. Second: a walk through the array makes "the first p values" free.

**Is it optimal?** In the worst case, a correct program must read essentially the whole input, which is Ω(n + q). Approach 3 needs one factor log n more. I don't claim that this is the best possible, but the reading already takes a large part of the running time.

**When another one is better in practice:** if the questions come from users one by one, take the merge sort tree. In a database, this is a question with two range conditions, and an index for one of them is often good enough.

**Where to stop:** after Approach 3. If there is time, describe the alternative as "keep all levels of a merge sort".

## 7. Interview script: code it and test it

### What I say while coding

> "I read all numbers first. I sort a copy of the array. My only search function is `upTo`: how many array values are at most v. It works for every v."

> "For the lower limit I ask for c − 1, for the upper limit for d. So the ranks from `low` + 1 to `high` are the ones that fit."

> "Question i has the halves 2i and 2i + 1. The even one is subtracted at place a − 1, the odd one is added at place b."

> "In the loop, I first add the value of place p and then answer the halves of p. The places 1 to p include p."

> "The loop starts at place 1. Halves at place 0 would be 0, so I never look at them."

### Testing out loud

**A normal case, Example 1:** the sorted values are 1 1 2 3 3 4 5 5. For q1, `low` is 2 and `high` is 6. After place 1 the tree holds one 3, so q1 gets −1. After place 4 it holds 3, 2, 4, 5, and q1 gets +3. That is 2. q2 gets −4 at place 4 and +4 at place 6, so 0. q3 has only a plus half that counts, 8. q4 gets −0 at place 2 and +1 at place 3. It prints `2`, `0`, `8`, `1`. Correct.

**One place, `7` with `1 1 7 7` and `1 1 1 6`:** the first question has `low` 0 and `high` 1, the second one 0 and 0. The counts are 1 − 0 and 0 − 0. It prints `1` and `0`. Correct.

**All values equal, `5 5 5` with `1 3 5 5` and `2 3 1 4`:** all have rank 3. The first question has `low` 0 and `high` 3: 3 − 0 = 3. The second one has 0 and 0, so both halves are 0. It prints `3` and `0`. Correct.

**Limits that are not in the array, `10 20 30` with `1 3 11 19`, `1 3 15 25`, `1 3 1 9`, `1 3 31 99`:** the pairs `low` and `high` are 1 and 1, 1 and 2, 0 and 0, 3 and 3. It prints `0`, `1`, `0`, `0`. Correct.

**The limits, `1 1000000000` with `1 2 1 1000000000`, `1 2 1000000000 1000000000`, `2 2 1 1`:** for c = 1, the search asks for 0 and returns 0. The third question gets −1 at place 1 and +1 at place 2. It prints `2`, `1`, `0`. Correct.

**The same question twice, `2 6 2 6` with `1 2 6 6`, `3 4 6 6`, `3 4 6 6`:** place 2 has three halves, two minus and one plus. The first question gets +1. The other two get −1 there and +2 at place 4. It prints `1`, `1`, `1`. Correct.

**Official tests:** all programs on this page pass the 3 CSES tests stored with this site. They are small, with at most 1,000 values and 1,000 questions. So I also compared the programs with a plain count on 1,500 random arrays. Approach 3 and the alternative also ran on arrays with n = q = 200,000 and a known answer, and Approach 2 with 20,000 questions on such arrays.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Count places; all limits included; offline allowed |
| Loop and sorted blocks | 7 min | n · q, then one binary search per block |
| Difference of two beginnings | 5 min | The drawing with the box |
| Walk and tree | 7 min | When is the tree right for a question? Ranks |
| Code | 12 min | `upTo`, halves, loop, sum |
| Test | 5 min | Example 2 with both tables |
| Challenges and follow-ups | 4 min | Online version, changes |
| Reserve | 1 min | |

**Where the time should go:** into the four limits. Say for each one whether you subtract 1: a yes, b no, c yes, d no.

**If you get stuck:**

1. Leave out one condition. Without the places, sort and search. Then ask how to bring the places back.
2. Answer only questions with a = 1. Then every question has one moment, and the walk through the array is easy to see.
3. If the linked lists of halves confuse you, make a list of objects (place, sign, question) and sort it by place. It's slower, but the complexity stays O((n + q) log(n + q)).

## 9. Interviewer challenges

### About the two halves

#### Why may you subtract here? In "count the different values" you may not.

**What they are testing:** whether you know which questions can be cut into two parts.

**How to reason:** what does each place contribute to the answer, and does it depend on the other places?

**What I say:** "Here each place contributes 0 or 1, and this depends only on its own value and on c and d. So the count for the places 1 to b is the count before a plus the count from a to b, and I can subtract. With different values, whether a place counts depends on the other places. A value that stands before a and also after a would be lost in the subtraction."

**Nuance:** that problem can be turned into this one. A place counts if the previous place with the same value is before a. So "different values from a to b" means: count the places from a to b whose previous place is from 0 to a − 1.

#### Can you walk over the values instead of the places?

**What they are testing:** whether you see the symmetry in the drawing.

**How to reason:** turn the drawing by 90 degrees. Which roles change?

**What I say:** "Yes. I sort the places by their value and add them in this order. The tree is over the places now. A question has its moments at the values c − 1 and d, and it asks for the marks from a to b. Then I need no ranks for the tree, because places are already small numbers. But I must sort the halves by value, or find their moments with binary search. It's the same O((n + q) log n)."

**Nuance:** I chose the walk over the places because the halves can hang directly on their places.

### About the ranks

#### c and d are not in your sorted array. Why is the answer still right?

**What they are testing:** whether you understand the search or only use it.

**How to reason:** which ranks have the values that are at most d, if d itself doesn't occur?

**What I say:** "`upTo(d)` is the number of array values that are at most d. If d doesn't occur, this is the rank of the largest value below d, or 0. In Example 2, d = 6 gives 4, which is the rank of 5. Every value that is at most 6 has a rank of at most 4, and every larger one has a larger rank. That's all I need."

**Nuance:** `Arrays.binarySearch` would be wrong here. For a number that isn't in the array it returns a negative value. And for a number that occurs several times, its documentation doesn't promise which of the equal entries is found.

#### What if the questions come one by one?

**What they are testing:** whether you know the price of working offline.

**How to reason:** at place p, the tree is right for all questions about p. A new question may need an old tree.

**What I say:** "Then I'd keep all levels of a merge sort. A range consists of at most two sorted blocks per level, and each needs two binary searches. That's log² n per question and about 20 MB. If that is too slow, I can keep all versions of the tree over the ranks and share the common parts. Then it's log n per question."

**Nuance:** the second structure is a persistent tree, as in [[cses-range-queries-and-copies|Range Queries and Copies]]. It needs one more node per level for each value of the array.

## 10. Follow-up questions the interviewer might ask

**"Return the sum of the fitting values, not their number."**
Add the value itself to the tree instead of 1. The sum can be 200,000 · 10^9 = 2 · 10^14, so the tree and the answers need `long`. O((n + q) log n) time, O(n + q) space.

**"What is the k-th smallest value among the places a to b?"**
Search for the smallest d so that at least k places have a value of at most d. With a persistent tree over the ranks, one walk down two versions at the same time finds it. O(log n) per question, O(n log n) space.

**"Single values can change."**
With sorted blocks, a change moves entries inside of one block, O(√n), and a question stays O(√n log n) with O(n) space. A tree of trees reaches O(log² n) for both, with much more memory.

**"How many places from a to b have a value larger than d?"**
It's the number of places minus the count up to d: b − a + 1 − (f(b) − f(a − 1)), with c = 1. O((n + q) log n) time, O(n + q) space.

**"All values are at most 100."**
Then keep one array of prefix counts per value. A question adds up to 100 differences, O(V) with V = 100, or O(1) with counts for "at most v". O(n · V) space, which is 80 MB for n = 200,000 with `int`.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the conditions one after the other.** "Count the fitting places" and "count the fitting values" can't be combined from two separate counts. Both must hold for the same place.
- **Building the tree with all values first.** Then the information about the places is lost. The walk works only because the tree grows in step with the questions.
- **Expecting that sorted blocks are fast enough because the search is short.** The search is short, but there are up to 447 blocks per question.

### Implementation mistakes

> [!MISTAKE] Subtracting the count at a instead of a − 1
> Then place a is never counted. Example 1 prints `1`, `0`, `7`, `0` instead of `2`, `0`, `8`, `1` (verified). The question about the single place 3 gives 0, although the 4 fits.

- **Using the rank of c for the lower limit.** All places with exactly the value c are lost. Example 1 prints `1`, `0`, `6`, `0` (verified). Take `upTo(c - 1)`.
- **Answering before the value of place p is added.** Then both halves are one place too early, and the program answers for the places a − 1 to b − 1. Example 1 prints `3`, `1`, `7`, `0` (verified).
- **Forgetting the sign.** If both halves are added, Example 1 prints `4`, `8`, `8`, `1` (verified). The questions with a = 1 are still right.
- **Searching c and d with `Arrays.binarySearch`.** Example 1 prints `2`, `-2`, `6`, `1` (verified).
- **In the sorted blocks: checking single places in the sorted copy.** The value there may belong to another place of the block. Example 2 prints `3` for the first question instead of `2` (verified). Example 1 is still right by luck.

## 12. Pattern recognition

**The pattern:** a question with two range conditions. Remove one condition by the order of the work: write the range as a difference of two beginnings, walk along this direction, and keep a structure for the other direction.

**Signals in the problem statement:**

- "How many i with a ≤ i ≤ b and c ≤ x_i ≤ d": points in a rectangle.
- The array never changes, and all questions are in the input.
- The thing you count can be subtracted: numbers of places or sums, but not maximums or numbers of different values.
- Large values of which only the order matters.

**Related problems in this list:**

- [[cses-distinct-values-queries|Distinct Values Queries]]: the introduction to answering in another order, with one moment per question.
- [[cses-salary-queries|Salary Queries]]: the same counters per rank, where the values change but there is no range of places.
- [[cses-nested-ranges-count|Nested Ranges Count]]: two conditions, and sorting removes one of them.
- [[cses-range-queries-and-copies|Range Queries and Copies]]: a tree that keeps its old versions, for the online case.
- [[cses-forest-queries|Forest Queries]]: a rectangle as a sum and difference of areas that start in the corner.

**Takeaway:** two conditions are often one condition and a good order.

## 13. 60-second revision card

**Key insight:** the count for the places a to b is f(b) − f(a − 1), and f(p) can be read from a structure that has taken in exactly the first p values.

**Invariant:** when the halves of place p are answered, the tree holds the values at the places 1 to p, each one at its rank.

**Complexity:** O((n + q) log n) time, O(n + q) space.

**Code skeleton:**

```java title="Range Interval Queries with halves and a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n], first = new int[n + 1], tree = new int[n + 1];
        int[] low = new int[q], high = new int[q], more = new int[2 * q], answer = new int[q];
        for (int i = 0; i < n; i++) x[i] = next(in);
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        Arrays.fill(first, -1);
        for (int i = 0; i < 2 * q; i += 2) {
            int a = next(in), b = next(in);
            low[i / 2] = upTo(sorted, next(in) - 1);
            high[i / 2] = upTo(sorted, next(in));
            more[i] = first[a - 1];                         // even: subtract the part before a
            first[a - 1] = i;
            more[i + 1] = first[b];                         // odd: add the part up to b
            first[b] = i + 1;
        }
        for (int p = 1; p <= n; p++) {
            for (int r = upTo(sorted, x[p - 1]); r <= n; r += r & -r) tree[r]++;
            for (int h = first[p]; h >= 0; h = more[h]) {
                int count = sum(tree, high[h / 2]) - sum(tree, low[h / 2]);
                answer[h / 2] += h % 2 == 1 ? count : -count;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : answer) out.append(v).append('\n');
        System.out.print(out);
    }

    static int sum(int[] tree, int r) {
        int sum = 0;
        for (; r > 0; r -= r & -r) sum += tree[r];
        return sum;
    }

    /** How many entries are at most value. */
    static int upTo(int[] sorted, int value) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

In this skeleton the array starts at index 0, so the value of place p is `x[p - 1]`.

**Main traps:**

- Subtract at a − 1, and use c − 1 for the lower rank.
- Add the value of place p before you answer its halves.
- c and d need a search that works for unknown numbers.
- Print in the order of the input.

**What to say in one breath:** "A question is a rectangle of places and values. I write it as the count up to b minus the count up to a − 1, and hang both halves on their places. Then I walk through the array and put each value into a Fenwick tree by its rank. At place p, the tree knows exactly the first p values, so each half is a difference of two prefix sums. Log n for everything."
