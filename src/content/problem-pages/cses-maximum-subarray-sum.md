---
problemId: cses-maximum-subarray-sum
title: Maximum Subarray Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/1643
difficulty: easy
patterns: [sorting-searching, dynamic-programming, kadane]
relatedLessons: [a2-kadane, a11-1d-dp, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get n whole numbers in a row. Some of them can be negative. Choose a piece of the row: one or more numbers that stand next to each other, without gaps. Print the largest sum that such a piece can have.

A piece without gaps is called a **subarray**. You print only its sum, and not where it lies.

**Example 1** (the CSES example)

- Input: `8`, then `-1 3 -2 5 3 -5 2 2`
- Output: `9`
- Why: the piece `3 -2 5 3` has the sum 9. It pays to walk over the −2, because 5 and 3 wait behind it.

**Example 2** (an extra example)

- Input: `5`, then `2 -3 4 -1 2`
- Output: `5`
- Why: the piece `4 -1 2` has the sum 5. Here it does not pay to include the 2 at the front, because the −3 costs more than it brings.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- Every value is between −10^9 and 10^9.
- The piece must be contiguous and must not be empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The finished program is very short. The way to it is what you should practise.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Solve both examples by hand. Say for each negative number why you walked over it, or why you didn't.
3. Say the simplest solution that is certainly right, and count its steps for 200,000 numbers.
4. Look for work that is done twice, and remove it. Then look again.
5. Write the code and test it with a row that has only negative numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Every piece has a last number. Put your finger on one number and look only at the pieces that end there. Which of them is the best one?

> [!HINT] Hint 2: the kind of tool you need
> Suppose you know the best sum of a piece that ends at the number before your finger. You don't need to look at any older numbers again. One stored value and one decision are enough.

> [!HINT] Hint 3: almost the whole plan
> Go through the row once. At each number x, the best piece that ends here is either x alone, or the best piece that ended one step earlier with x added. Take the larger sum. Store separately the largest sum that you have seen at any position, and start both stored values with the first number.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `9` and `5` for the examples
- [ ] A row with only negative numbers prints the largest of them, and not 0
- [ ] I can say how large the sum can get, and which type holds it
- [ ] I can explain in two sentences why it is safe to forget all older numbers

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose neighbours in the row and want the largest sum. Can I leave out a bad number in the middle?

**Interviewer:** No. The piece has no gaps.

**Me:** Then the negative numbers are the whole difficulty. Without them, I would take the complete row. Can all numbers be negative?

**Interviewer:** Yes.

**Me:** And may I choose nothing at all, with the sum 0?

**Interviewer:** No, the piece is not empty.

**Me:** So for `-3 -1 -2`, the answer is −1. I'll write that down as a test, because a start value of 0 would hide it. How long is the row, and how large are the numbers?

**Interviewer:** Up to 200,000 numbers, each up to a billion in size, positive or negative.

**Me:** Then a sum can reach 2 · 10^14. That's too large for `int`, so I use `long`. Let me do Example 2 by hand.

```text
index        0    1    2    3    4
value        2   -3    4   -1    2

from 0       2   -1    3    2    4      sums of the pieces 0..0, 0..1, ...
from 2                 4    3    5      best: 5
```

**Me:** If I start with the 2, I am at −1 after two numbers. From there on, every sum is 1 smaller than the sum that starts fresh at the 4: 3 against 4, 2 against 3, 4 against 5. So the first two numbers only pull everything down.

**Interviewer:** Keep that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | There are about 2 · 10^10 pieces. Looking at each one is too slow. |
| n ≥ 1 | There is always a first number, and it is a legal first answer. |
| −10^9 ≤ value ≤ 10^9 | Sums reach 2 · 10^14 in both directions, so I need `long`. |
| Contiguous | I can't collect the positive numbers. |
| Not empty | The answer can be negative. |
| Time limit 1 s | `BufferedReader` with `StringTokenizer`. `Scanner` is slow for 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All numbers can be negative | Stored maxima start with a real value, not with 0. |
| Choosing nothing is not allowed | The same consequence, and I have a test for it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All n values are on the second line | I read this line at once. The statement describes the input this way. |
| Only the sum is wanted | Finding the borders of the piece needs a few more lines. |

### Edge cases I will keep in mind

- One number, and it is negative: `1` / `-5`. The answer is −5.
- Only negative numbers: `3` / `-3 -1 -2`. The answer is −1.
- Only positive numbers: `3` / `1 2 3`. The answer is 6, the complete row.
- Zero is the best: `3` / `-2 0 -1`. The answer is 0.
- The best piece lies at the front: `3` / `5 -9 2`. The answer is 5.
- A sum of exactly 0 on the way: `3` / `3 -3 4`. The answer is 4.
- A sum beyond `int`: `3` / `1000000000 1000000000 1000000000`. The answer is 3000000000.

## 4. Think out loud: from first idea to best solution

> "I can try all pieces and add each one up. That repeats additions, so I keep a running sum. Then I still have 20 billion pieces. To get rid of those, I sort the pieces into groups by their last number, and look for a rule that gives me the best piece of a group from the group before."

### Approach 1: Add up every piece (too slow)

#### What I say out loud

> "A piece is fixed by its first and its last index. I try all pairs, add up the numbers between them, and keep the largest sum. That is right, and I can use it later to test the fast version."

#### Intuition

There are finitely many pieces. For n numbers there are n pieces that start at index 0, then n − 1 that start at index 1, and so on: n(n + 1)/2 in total. Example 2 has 15.

#### Algorithm

1. For each start `from`, and for each end `to` from `from` to n − 1:
2. add up all values from `from` to `to`;
3. keep the largest sum.

#### Why it is correct

Every non-empty piece has one first index and one last index, with first ≤ last. The loops visit each such pair once. So the largest sum is among the sums that were compared, and each compared sum belongs to a real piece.

#### Dry run

Example 2, `2 -3 4 -1 2`. Each row stands for one call of `addUp`.

| from | to | Added | Sum | best |
|---|---|---|---|---|
| 0 | 0 | 2 | 2 | 2 |
| 0 | 1 | 2 − 3 | −1 | 2 |
| 0 | 2 | 2 − 3 + 4 | 3 | 3 |
| 0 | 3 | 2 − 3 + 4 − 1 | 2 | 3 |
| 0 | 4 | 2 − 3 + 4 − 1 + 2 | 4 | 4 |
| 1 | 1 | −3 | −3 | 4 |
| 1 | 2 | −3 + 4 | 1 | 4 |
| 1 | 3 | −3 + 4 − 1 | 0 | 4 |
| 1 | 4 | −3 + 4 − 1 + 2 | 2 | 4 |
| 2 | 2 | 4 | 4 | 4 |
| 2 | 3 | 4 − 1 | 3 | 4 |
| 2 | 4 | 4 − 1 + 2 | 5 | 5 |
| 3 | 3 | −1 | −1 | 5 |
| 3 | 4 | −1 + 2 | 1 | 5 |
| 4 | 4 | 2 | 2 | 5 |

It prints `5`. The 15 pieces needed 35 additions.

#### Java code

```java title="Approach 1: add up every piece (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());

        long best = Long.MIN_VALUE;
        for (int from = 0; from < n; from++) {
            for (int to = from; to < n; to++) {
                best = Math.max(best, addUp(x, from, to));
            }
        }
        System.out.println(best);
    }

    /** x[from] + ... + x[to], added from the beginning. */
    static long addUp(int[] x, int from, int to) {
        long sum = 0;
        for (int i = from; i <= to; i++) sum += x[i];
        return sum;
    }
}
```

#### Time complexity

**O(n³)**, where n is the number of values. There are n(n + 1)/2 pieces, and a piece has n/3 numbers on average for large n. The exact number of additions is n(n + 1)(n + 2)/6. For n = 5 that is 35. For n = 200,000 it is about 1.3 · 10^15. With a rough 10^8 simple steps per second, that would take months.

#### Space complexity

**O(n)** for the stored values, and O(1) beyond that.

#### The bridge to the next approach

> "Look at the rows with from = 0. In the third row I compute 2 − 3 + 4. In the fourth row I compute 2 − 3 + 4 again, and then subtract 1. The only new thing is the last number. So if I keep the sum from the row before, one addition per piece is enough."

### Approach 2: One running sum for each start (too slow)

#### What I say out loud

> "I fix the start, and let the end move to the right. The sum grows with it, one number at a time. After each addition I have the sum of another piece."

#### Intuition

The piece from `from` to `to` is the piece from `from` to `to − 1` with one more number. A number that is carried along and updated like this is called a **running sum**.

```text
from = 0      2 -> -1 ->  3 ->  2 ->  4       best so far  4
from = 1          -3 ->  1 ->  0 ->  2                     4
from = 2                 4 ->  3 ->  5                     5
from = 3                      -1 ->  1                     5
from = 4                             2                     5
```

Notice that each column contains all pieces that end at the same number. The next approach will read this picture by columns instead of rows.

#### Algorithm

1. For each start `from`, set `sum` to 0.
2. Let `to` go from `from` to n − 1. Add the value at `to`, and compare `sum` with `best`.

#### Why it is correct

After the addition for `to`, `sum` contains exactly the values from `from` to `to`. So the same sums are compared as in Approach 1, each once.

#### Dry run

Example 2.

| from | Values of `sum`, for to = from … 4 | best after this start |
|---|---|---|
| 0 | 2, −1, 3, 2, 4 | 4 |
| 1 | −3, 1, 0, 2 | 4 |
| 2 | 4, 3, 5 | 5 |
| 3 | −1, 1 | 5 |
| 4 | 2 | 5 |

It prints `5`, after 15 additions instead of 35.

#### Java code

```java title="Approach 2: one running sum for each start (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());

        System.out.println(growFromEachStart(x));
    }

    static long growFromEachStart(int[] x) {
        long best = Long.MIN_VALUE;
        for (int from = 0; from < x.length; from++) {
            long sum = 0;                                   // x[from] + ... + x[to]
            for (int to = from; to < x.length; to++) {
                sum += x[to];
                best = Math.max(best, sum);
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)**: one addition for each of the n(n + 1)/2 pieces. For n = 200,000 that is 20,000,100,000 additions, a few minutes by the rough guide. The limit is one second.

#### Space complexity

**O(n)** for the values, O(1) beyond that.

#### The bridge to the next approach

> "Each sum costs one step now, so I can't make the pieces cheaper. I need to look at fewer pieces.
>
> In the picture, I look at the column of the last number: 4, 2, 5, 1, 2. And the column before: 2, 0, 3, −1. The first four numbers of the last column are these four numbers plus 2. All of them moved by the same amount. So the largest one stays the largest! The winner of the last column comes from the winner of the column before, or it is the new piece that starts here.
>
> That means one number per column is enough: its maximum."

### Approach 3: The best piece for each end, in a table

#### What I say out loud

> "I define `end[i]` as the largest sum of a piece that ends exactly at index i. There are only two kinds of such pieces: the value i alone, or a longer one. A longer one is a piece that ends at i − 1, with the value i added. So `end[i]` is the larger of `x[i]` and `end[i − 1] + x[i]`. The answer is the largest entry of the table."

#### Intuition

This is **dynamic programming**: a big question is answered from stored answers of smaller questions. [[cses-dice-combinations|Dice Combinations]] introduces the idea, and [[a11-1d-dp|1D DP]] collects its common shapes. The question that belongs to one table entry is called the **state**. Here it is "the best piece that ends at i".

The words "ends exactly at i" are the important ones. I could try "the best piece somewhere in the first i values" as the state. But then I would not know whether that piece touches the next value, so I could not extend it.

```mermaid title="The one decision for each value"
flowchart LR
    A["end[i-1]: best piece that ends one step earlier"] --> C["end[i-1] + x[i]: continue it"]
    B["x[i]"] --> C
    B --> D["x[i]: start a new piece here"]
    C --> E["end[i]: the larger one"]
    D --> E
```

There is a second way to say the same decision. Continuing beats starting new exactly when `end[i − 1]` is positive. A positive past helps, and a negative past hurts.

#### Algorithm

1. `end[0] = x[0]`. Only one piece ends there.
2. For i = 1 … n − 1: `end[i] = max(x[i], end[i − 1] + x[i])`.
3. Print the largest entry of `end`.

The entries are filled from left to right, because each one needs only its left neighbour.

#### Why it is correct

- **Nothing is missed:** take any piece that ends at i. If it has one number, its sum is `x[i]`. If it is longer, remove the last number. What is left is a piece that ends at i − 1, so its sum is at most `end[i − 1]`. So the sum of the whole piece is at most `end[i − 1] + x[i]`.
- **Nothing is invented:** both candidates are sums of real pieces that end at i.
- **The answer:** every piece ends somewhere. So the best piece of all is the best one of its end, and the maximum of the table finds it.

#### Dry run

Example 2.

| i | x[i] | Start new | Continue | Decision | end[i] |
|---|---|---|---|---|---|
| 0 | 2 | 2 | – | first value | 2 |
| 1 | −3 | −3 | 2 − 3 = −1 | continue | −1 |
| 2 | 4 | 4 | −1 + 4 = 3 | start new, the past is negative | 4 |
| 3 | −1 | −1 | 4 − 1 = 3 | continue | 3 |
| 4 | 2 | 2 | 3 + 2 = 5 | continue | 5 |

The largest entry of 2, −1, 4, 3, 5 is `5`.

#### Java code

```java title="Approach 3: the best piece for each end, in a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());

        long[] end = new long[n];                           // end[i]: best sum of a piece that ends at i
        end[0] = x[0];
        for (int i = 1; i < n; i++) {
            end[i] = Math.max(x[i], end[i - 1] + x[i]);     // start new, or continue
        }
        long best = end[0];
        for (int i = 1; i < n; i++) best = Math.max(best, end[i]);
        System.out.println(best);
    }
}
```

#### Time complexity

**O(n)**: one decision per value, and a second pass for the maximum. For n = 200,000 that is well under a million steps. Reading the input takes longer.

#### Space complexity

**O(n)**: the values and the table.

#### The bridge to the next approach

> "How far back does the rule look? One entry. When I compute `end[4]`, I never need `end[2]` again. So a single variable can take the place of the table. The only other use of the table is the maximum at the end, and I can update that along the way. I don't even have to store the input."

### Approach 4: Keep only two numbers, Kadane's algorithm (recommended)

#### What I say out loud

> "`endHere` is the best sum of a piece that ends at the current value. `best` is the best sum of any piece so far. For each new value I decide: start new, or continue. Then I compare with `best`. Both start with the first value."

#### Intuition

This is **[[a2-kadane|Kadane's algorithm]]**. It is the table of Approach 3 with everything thrown away that is not needed again.

You really need two numbers. In Example 1, `endHere` reaches 9 at the fifth value and falls to 4 after that. The best piece is over, but the walk goes on.

```text
value        -1    3   -2    5    3   -5    2    2
endHere      -1    3    1    6    9    4    6    8
best         -1    3    3    6    9    9    9    9
                   ^ new piece       ^ the record stays
```

Notice that the current piece still goes on after the −5. Its sum of 4 is positive, so it is still a help for the numbers behind it. A piece is dropped only when its sum is negative, and not when a value is negative.

#### Algorithm

1. Read the first value into `endHere` and `best`.
2. For each further value:
   - `endHere = max(value, endHere + value)`;
   - `best = max(best, endHere)`.
3. Print `best`.

#### Why it is correct

**Invariant:** after value i, `endHere` equals `end[i]` from Approach 3, and `best` is the largest of `end[0], …, end[i]`.

It holds after the first value, since both are `x[0]`. In each step, `endHere` still contains `end[i − 1]` when the rule is applied, so it becomes `end[i]`. Then `best` takes it into account. After the last value, `best` is the maximum over all ends.

**The 20-second version to say to the interviewer:**

> "Every piece ends somewhere, so I compute the best piece for each end. It's either the value alone, or the best piece that ended one step before, extended by this value. Any longer piece is covered, since replacing its front part by the best one can only help. I keep this one number and the overall maximum. One pass, constant memory."

#### Dry run

Example 2.

| Value | Start new | Continue | endHere | best | What happens |
|---|---|---|---|---|---|
| 2 | – | – | 2 | 2 | first value |
| −3 | −3 | −1 | −1 | 2 | continuing is still better than −3 alone |
| 4 | 4 | 3 | 4 | 4 | the past is negative: start new |
| −1 | −1 | 3 | 3 | 4 | continue, the record stays |
| 2 | 2 | 5 | 5 | 5 | continue, a new record |

It prints `5`.

#### Java code

```java title="Approach 4: keep only two numbers, Kadane's algorithm (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long endHere = Long.parseLong(st.nextToken());      // best sum of a piece that ends at this value
        long best = endHere;                                // best sum of any piece so far
        for (int i = 1; i < n; i++) {
            long value = Long.parseLong(st.nextToken());
            endHere = Math.max(value, endHere + value);     // start new, or continue
            best = Math.max(best, endHere);
        }
        System.out.println(best);
    }
}
```

#### Time complexity

**O(n)**: one addition and two comparisons per value. That is about 600,000 steps for n = 200,000.

#### Space complexity

**O(1)** for the algorithm itself. This program still holds the input line as text. If the values came one by one, two variables would be enough.

#### The bridge to the next approach

> "There is nothing left to save: one pass, two variables. But I found this rule by looking at the ends of the pieces. I can also ask about the starts: which start is the best one for a given end? With totals from the front, this question has a short answer. It doesn't make the program faster. It helps when some starts are not allowed."

### Alternative: The smallest earlier total

#### What I say out loud

> "There is another view. I add up all values from the start. The sum of a piece is the total at its end minus the total before its start. For a fixed end, I want to subtract as little as possible. So I remember the smallest total that I have seen."

#### Intuition

The totals from the start are called **prefix sums**; see [[a2-prefix-suffix|Prefix and Suffix]]. The total before the first value is 0. Think of a walk through hills: the total is your height. You look for the largest climb from an earlier point to a later one.

```text
Example 2     value          2   -3    4   -1    2
              total    0     2   -1    3    2    4
                                  ^              ^
                             lowest: -1      4 - (-1) = 5
```

Notice that the lowest point lies directly before the 4, where the best piece starts.

#### Algorithm

1. `total = 0`, `lowest = 0`, and `best` is smaller than any sum.
2. For each value: add it to `total`. Compare `total − lowest` with `best`. After that, let `lowest` be the smaller one of `lowest` and `total`.
3. Print `best`.

#### Why it is correct

The sum of the piece from i to j is the total after j minus the total before i. For a fixed j, the total before i can be any earlier total, including the 0 at the very start. The largest difference uses the smallest one.

The order of the two steps matters. If `lowest` already contained the current total, the difference could be 0, and this would be the empty piece.

This is the same algorithm in other words. `total − lowest` equals `endHere` at every step.

#### Dry run

Example 2.

| Value | total | lowest before | total − lowest | best | lowest after |
|---|---|---|---|---|---|
| 2 | 2 | 0 | 2 | 2 | 0 |
| −3 | −1 | 0 | −1 | 2 | −1 |
| 4 | 3 | −1 | 4 | 4 | −1 |
| −1 | 2 | −1 | 3 | 4 | −1 |
| 2 | 4 | −1 | 5 | 5 | −1 |

The fourth column is 2, −1, 4, 3, 5: the values of `endHere`.

#### Java code

```java title="Alternative: the smallest earlier total"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long total = 0;                                     // sum of all values so far
        long lowest = 0;                                    // smallest earlier total; 0 = before the first value
        long best = Long.MIN_VALUE;
        for (int i = 0; i < n; i++) {
            total += Long.parseLong(st.nextToken());
            best = Math.max(best, total - lowest);          // first use the earlier totals ...
            lowest = Math.min(lowest, total);               // ... then add this one to them
        }
        System.out.println(best);
    }
}
```

#### Time complexity

**O(n)**: a constant number of steps per value.

#### Space complexity

**O(1)** beyond the input line.

This view is worth knowing because it can be extended. If the piece needs a minimum or maximum length, not every earlier total may be used. Then you keep the smallest total among the allowed ones. [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]] does this.

## 5. Comparison table

n = number of values. No approach depends on chance, so both time columns are equal. The space does not count the input.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Add up every piece | O(n³) | O(n³), about 1.3 · 10^15 additions | O(1) |
| 2. One running sum for each start | O(n²) | O(n²), about 2 · 10^10 additions | O(1) |
| 3. The best piece for each end, in a table | O(n) | O(n) | O(n) |
| 4. Kadane's algorithm | O(n) | O(n) | O(1) |
| Alternative: the smallest earlier total | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Add up every piece | Nothing to prove | Hopeless for large n | Only as a first sentence |
| 2. One running sum for each start | Four lines, easy to trust | 20 billion steps at the limit | As a reference for random tests |
| 3. The best piece for each end, in a table | Shows the rule; easy to print and check | Stores more than needed | While you explain or debug |
| 4. Kadane's algorithm | Shortest and fastest; works on a stream | The reason has to be explained | The answer |
| Alternative: the smallest earlier total | Extends to limits on the length | The order of the two updates is a trap | The next question restricts the length |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Get there over Approach 2 and the sentence that defines `end[i]`. If you write down the four lines without this sentence, the interviewer will ask for it.

**Is it optimal?** Yes, up to a constant factor. In the worst case a correct program must look at essentially every value, because an unseen value could be a very large one. So Ω(n) is a lower bound, and the memory is already constant.

**When another one is better in practice:** the version with totals, when the length of the piece is limited. The table, when you want to see what happens.

**Where to stop:** here. Spend the remaining time on the negative row and on the type of the sum.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n and then the line with the values. I don't need an array."

> "Both variables start with the first value and not with 0. With 0, a row of negative numbers would give 0, and that's the empty piece."

> "I use `long`. 200,000 times a billion is 2 · 10^14."

> "First I update `endHere`, then `best`. In the other order, the piece that ends at the last value would never be compared."

### Testing out loud

**Example 1 (normal case):** `endHere` is −1, 3, 1, 6, 9, 4, 6, 8. `best` stops at 9. Prints `9`. Correct.

**One negative number:** `-5`. The loop does not run. Prints `-5`. Correct.

**Only negative numbers:** `-3 -1 -2`. `endHere` is −3, −1, −2, and starts new each time. Prints `-1`. Correct.

**Only positive numbers:** `1 2 3`. `endHere` is 1, 3, 6. Prints `6`. Correct.

**Zero is the best:** `-2 0 -1`. `endHere` is −2, 0, −1. Prints `0`. Correct.

**The best piece lies at the front:** `5 -9 2`. `endHere` is 5, −4, 2, and `best` keeps the 5. Prints `5`. Correct.

**A sum of 0 on the way:** `3 -3 4`. `endHere` is 3, 0, 4. For the 4, both choices give 4. Prints `4`. Correct.

**Beyond int:** three times 10^9. `endHere` is 10^9, 2 · 10^9, 3 · 10^9. Prints `3000000000`. Correct.

**Official tests:** all approaches give the right results for the 10 CSES tests stored with this site. These are small, with at most 10 values. My own tests for the fast versions go up to 200,000 values with sums of 2 · 10^14.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | No gaps, not empty, negative rows, size of the sum |
| Slow solutions | 4 min | All pieces, then the running sum; 2 · 10^10 |
| The rule | 8 min | Group by the end, start new or continue, why this is enough |
| Code | 4 min | Two variables, `long` |
| Trace | 4 min | Example 2, then only negative numbers |
| Challenges | 8 min | Why forget the past, zero, ties |
| Follow-ups | 12 min | Borders, length limits, updates |
| Reserve | 2 min | |

**Where the time should go:** into the definition "the best piece that ends exactly here", and into the reason why its best predecessor is enough. The code takes a minute.

**If you get stuck:**

1. Write the sums of Example 2 as a triangle, one row per start. Then read the columns.
2. Ask what you want to know about the past when a new value comes. One number is enough.
3. If the result is wrong, print `endHere` for each value and compare it with the triangle.

## 9. Interviewer challenges

### About the idea

#### You drop everything before the current value when the sum is negative. Couldn't a part of what you dropped still be useful?

**What they are testing:** whether you can prove the step or only know it.

**How to reason:** look at a piece that starts somewhere inside the dropped part, and compare it with the new start.

**What I say:** "The dropped sum is the best one that ends at the previous value. If the best one is negative, then all pieces that end there are negative. Any piece that starts in the old part and goes on to the right contains one of these negative pieces at its front. Without this front it is better. So no start in the old part can win."

**Nuance:** this is about pieces that continue. A piece that lies completely in the old part can be the overall winner. For `5 -9 2`, the answer 5 is dropped as a predecessor, but `best` has already stored it.

#### Why don't you start a new piece at every negative value?

**What they are testing:** the most common misunderstanding of the method.

**How to reason:** separate the sign of the value from the sign of the sum.

**What I say:** "Because a negative value can be a bridge. In Example 1, the −2 costs 2, but it connects the 3 with 5 and 3. If I cut at each negative value, I get 5 + 3 = 8 instead of 9. The question is whether the sum so far is negative, not the value."

**Nuance:** for a single-value piece the two are the same, so tiny examples can hide the mistake.

### About the details

#### What happens when the sum so far is exactly 0?

**What they are testing:** ties.

**How to reason:** compare both choices for the next value.

**What I say:** "Then `endHere + value` equals `value`. Both choices have the same sum, so the printed result is the same."

**Nuance:** it does matter if you must print the piece itself. Continuing gives a longer piece, and starting new gives a shorter one. Ask which one is wanted.

#### Can you also handle a version in which the empty piece is allowed?

**What they are testing:** whether you know what the start values mean.

**How to reason:** the empty piece has the sum 0. Where does it enter the rule?

**What I say:** "Then I start both variables with 0 and use `endHere = max(0, endHere + value)`. The result is never negative. For this problem it would be wrong: for `-3 -1 -2` it prints 0 instead of −1."

**Nuance:** this version is found in many places, so check the start values of any code that you remember.

## 10. Follow-up questions the interviewer might ask

**"Which numbers form the best piece?"**
Remember where the current piece started. When `best` improves, copy this start and the current index. O(n) time and O(1) extra space. [[nc-maximum-subarray|Maximum Subarray]] shows the code.

**"The piece must have between a and b numbers."**
Use the totals. For each end, only the totals in a certain range of positions are allowed, and you need the smallest one. A queue of candidates gives it in O(n) time and O(n) space: [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]].

**"The values change, and after each change I want the answer again."**
Build a tree over the row. Each node stores four numbers for its part: total, best prefix, best suffix, best piece. A change takes O(log n) time, and the tree takes O(n) space: [[cses-subarray-sum-queries|Subarray Sum Queries]]. The same four numbers appear in the divide-and-conquer solution of [[nc-maximum-subarray|Maximum Subarray]].

**"You may delete one number from the piece."**
Keep two numbers per position: the best sum without a deletion, and the best sum with one. The second one is the larger of "delete this value" (the old first number) and "deleted before" (the old second number plus the value). O(n) time and O(1) space. Ask whether the piece may become empty by this.

**"The row is a ring."**
Then a piece can go over the end and continue at the front: [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]], also O(n) time and O(1) space.

## 11. Common mistakes: reasoning and implementation

Every wrong output below comes from running the mistake.

### Reasoning mistakes

- **Adding up all positive numbers.** The piece has no gaps. For Example 1 this gives 15 instead of 9.
- **Starting new at each negative value.** Example 1 prints `8`, and Example 2 prints `4`.
- **Printing the last `endHere`.** The best piece can end earlier. Example 1 prints `8`, and `5 -9 2` prints `2`.
- **Taking "best in the first i values" as the state.** It says nothing about the end, so it can't be extended.

### Implementation mistakes

> [!MISTAKE] Starting `best` with 0
> For `-3 -1 -2` the program prints `0` instead of `-1`. As soon as one value is positive, the result is right, so the examples don't show the mistake.

> [!MISTAKE] Using `int`
> For three times 10^9, the program prints `2000000000` instead of `3000000000`. The third sum overflows and becomes negative, so the record of two values stays.

- **Updating `best` before `endHere`.** The last value is never compared. `1 2 3` prints `3`, and Example 2 prints `4`.
- **In the version with totals: updating `lowest` first.** Then `total − lowest` can be the empty piece, and `-3 -1 -2` prints `0`.
- **In the version with totals: starting `lowest` with the first total.** Then no piece can start at the first value. `1 2 3` prints `5` instead of `6`.

## 12. Pattern recognition

**The pattern:** "the best one that ends here". Group all candidates by their last position. Compute the best of each group from the group before, and take the best of all groups.

**Signals in the problem statement:**

- "Contiguous", "subarray", "consecutive days".
- A largest or longest value over all pieces, with values that can help or hurt.
- n is about 10^5, so n² is too slow.
- A new element either extends the last piece or starts a new one.

**Related problems in this list:**

- [[nc-maximum-subarray|Maximum Subarray]]: the same task on LeetCode, with smaller limits and a second solution as the follow-up.
- [[cses-maximum-subarray-sum-ii|Maximum Subarray Sum II]]: with limits on the length.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: the row is a ring.
- [[nc-maximum-product-subarray|Maximum Product Subarray]]: with products, the worst piece can become the best one.
- [[nc-longest-turbulent-subarray|Longest Turbulent Subarray]]: the longest piece instead of the largest sum.
- [[nc-best-time-to-buy-and-sell-stock|Best Time to Buy and Sell Stock]]: the smallest earlier value, as in the alternative.

**Takeaway:** if extending a solution needs to know its end, make the end a part of the question that you store.

## 13. 60-second revision card

**Key insight:** the best piece that ends at a value is the value alone, or the best piece that ended one step before plus this value. A past with a negative sum never helps.

**Invariant:** after each value, `endHere` is the best sum of a piece that ends here, and `best` is the best sum so far.

**Complexity:** O(n) time, O(1) extra space.

**Code skeleton:**

```java title="Maximum Subarray Sum with Kadane's algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        long endHere = Long.parseLong(st.nextToken()), best = endHere;
        for (int i = 1; i < n; i++) {
            long value = Long.parseLong(st.nextToken());
            endHere = Math.max(value, endHere + value);
            best = Math.max(best, endHere);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- Start with the first value and not with 0.
- `long` for the sums.
- The answer is the best over all ends, not the last one.
- A negative value is no reason to start new. A negative sum is.

**What to say in one breath:** "Each piece ends somewhere, so I compute the best sum for every end. It's the larger of the value alone and the best sum one step before plus the value. I keep that number and the overall maximum, both starting with the first value, as `long`. O(n) time and constant space."
