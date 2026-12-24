---
problemId: cses-triangle-number-sums
title: Triangle Number Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/3406
difficulty: medium
patterns: [mathematics, two-pointers, number-theory, dynamic-programming]
relatedLessons: [a2-two-pointers, a11-1d-dp, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A triangle number is a sum 1 + 2 + … + k, for some k ≥ 1. The first ones are 1, 3, 6, 10 and 15. Every positive whole number can be written as a sum of triangle numbers, and the same one may be used more than once. For each given n, print the smallest number of triangle numbers that add up to n.

**Example 1** (the CSES example)

```text
Input       Output
5
1           1
2           2
3           1
42          2
1337        3
```

Why: 1 and 3 are triangle numbers themselves. 2 is 1 + 1, 42 is 21 + 21 (or 6 + 36), and 1337 is 1326 + 10 + 1.

**Example 2** (an extra example)

- Input: four tests, `12`, `8`, `15`, `5`
- Output: `2`, `3`, `1`, `3`
- Why: 12 = 6 + 6, 8 = 6 + 1 + 1, 15 is a triangle number, and 5 = 3 + 1 + 1.

**What the problem statement guarantees**

- 1 ≤ t ≤ 100, where t is the number of tests.
- 1 ≤ n ≤ 10^12.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For small n you can find a general method. For n = 10^12 you need an observation that you can make by looking at small results.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write any correct program for small n, and print the answers for 1 to 200.
3. Look at the answers. Which numbers appear?
4. Use what you saw to make the program fast.
5. Test with 1, 2, 8, 12 and 1,000,000,000,000.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How large is the largest answer you can find? If you believe that this is the limit for all n, how many different answers do you still have to tell apart?

> [!HINT] Hint 2: the kind of tool you need
> Gauss proved that three triangle numbers are always enough. So only two questions are left: is n a triangle number, and is n a sum of two of them? There are about 1.4 million triangle numbers up to 10^12. For the second question, think of finding two entries with a given sum in a sorted list.

> [!HINT] Hint 3: almost the whole plan
> Use two pointers. `low` starts at 0 with the triangle number 0, and `high` starts at the first triangle number above n. If the sum of the two is too small, raise `low`. If it's too large, lower `high`. If it is n, the answer is 1 if `low` is still 0, and 2 otherwise. If the pointers cross, the answer is 3.

**Check yourself before revealing the walkthrough**

- [ ] 12 gives 2, not 3
- [ ] 1 gives 1, and 2 gives 2
- [ ] 1,000,000,000,000 gives 2
- [ ] I can say which fact I use without a proof
- [ ] I can say how many steps 100 tests with the largest n take

## 3. Interview script: understand the problem (≈3 min)

**Me:** The triangle numbers in the sum may be equal? 42 = 21 + 21 in the example says yes.

**Interviewer:** Yes. And you only print how many there are, not which ones.

**Me:** Good, that is less than finding them. Is taking the largest one each time enough? For 42 that gives 36 + 6. That's two, fine.

**Interviewer:** Try 12.

**Me:** The largest one is 10, then 1, then 1. That's three. But 6 + 6 is only two. So the largest one first is wrong.

```text
12 = 10 + 1 + 1        the largest each time: three numbers
12 =  6 + 6            two numbers
```

**Me:** Let me look at small results, maybe there's a pattern.

```text
n        1  2  3  4  5  6  7  8  9 10 11 12
fewest   1  2  1  2  3  1  2  3  2  1  2  2
```

**Me:** I only see 1, 2 and 3. Is there a number that needs four?

**Interviewer:** What do you think?

**Me:** I'd let a program check it for many values. If I never see a 4, I'd use it as an assumption and ask you. For squares there's a similar theorem with four.

**Interviewer:** There is one here too. Gauss proved that three are always enough. You may use it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^12 | A table over all values is impossible. n needs `long`. |
| Triangle numbers grow like k²/2 | Up to 10^12 there are only 1,414,213 of them, so about √(2n). |
| t ≤ 100 | About a million steps per test means about 10^8 steps in total. |
| Time limit 1 s | These 10^8 steps must be simple ones. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The same triangle number may be used twice | The two parts may be equal, as in 6 + 6. |
| Only the count is printed | I may stop as soon as I know that 1 and 2 are impossible. |
| Three are always enough (Gauss) | The answer is 1, 2 or 3. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 0 is not a triangle number here | The statement says "positive". If I use 0 as a helper, I must not count it. |
| The theorem may be used without a proof | Its proof is far too long for an interview. My test checks it for all n up to 20,000. |

### Edge cases I will keep in mind

- n = 1, the smallest input.
- n = 2, a sum of two equal numbers.
- n is a triangle number itself, such as 15.
- Two equal parts are the only way, or 10 + 1 + 1 looks tempting: 12.
- An answer of 3: 5 and 8.
- n = 10^12, and 100 tests of that size with the answer 3.

## 4. Think out loud: from first idea to best solution

> "Without any theorem, this is the coin problem: the coins are the triangle numbers, and I want the fewest coins for n. That works for small n. With the theorem, only 'one' and 'two' must be tested, and a sum of two is something I can search for."

### Approach 1: Triangle numbers as coins (too slow)

#### What I say out loud

> "I treat the triangle numbers as coins. For every value from 1 to n, I try each coin as the last one, and look up the best answer for the rest."

#### Intuition

This is **dynamic programming**: solve the small values first, store the results, and use them for the larger ones. [[cses-minimizing-coins|Minimizing Coins]] explains it from the beginning. For the value 12, the last coin can be 1, 3, 6 or 10:

```text
value     0  1  2  3  4  5  6  7  8  9 10 11 12
fewest    0  1  2  1  2  3  1  2  3  2  1  2  ?
                *           *        *     *
                2           6        9    11

12 = rest 11 + 1   ->  2 + 1 = 3
12 = rest  9 + 3   ->  2 + 1 = 3
12 = rest  6 + 6   ->  1 + 1 = 2   the best
12 = rest  2 + 10  ->  2 + 1 = 3
```

Notice that the largest coin leads to the rest 2, which is a bad rest. The table compares all rests, so it isn't fooled.

#### Algorithm

1. Read all tests and find the largest n.
2. Set `fewest[0] = 0`.
3. For v from 1 to the largest n: for each triangle number up to v, take `fewest[v - triangle] + 1`, and keep the smallest.
4. Print `fewest[n]` for each test.

#### Why it is correct

`fewest[v]` is the smallest count for v. For v = 0 nothing is needed. For a larger v, a best sum has some last triangle number. Without it, the rest is a smaller value, and its best count is already in the table. All possible last numbers are tried, so the best one is among them.

#### Dry run

n = 12. The table is filled from left to right. The last steps are:

| v | Rests (v minus 1, 3, 6, 10) | Their counts | fewest[v] |
|---|---|---|---|
| 8 | 7, 5, 2 | 2, 3, 2 | 3 |
| 9 | 8, 6, 3 | 3, 1, 1 | 2 |
| 10 | 9, 7, 4, 0 | 2, 2, 2, 0 | 1 |
| 11 | 10, 8, 5, 1 | 1, 3, 3, 1 | 2 |
| 12 | 11, 9, 6, 2 | 2, 2, 1, 2 | 2 |

The output is 2.

#### Java code

```java title="Approach 1: triangle numbers as coins (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int[] numbers = new int[Integer.parseInt(in.readLine().trim())];
        int max = 0;
        for (int k = 0; k < numbers.length; k++) {
            numbers[k] = Integer.parseInt(in.readLine().trim());
            max = Math.max(max, numbers[k]);
        }

        int[] fewest = fillTable(max);
        StringBuilder out = new StringBuilder();
        for (int n : numbers) out.append(fewest[n]).append('\n');
        System.out.print(out);
    }

    /** fewest[v] = the smallest number of triangle numbers with the sum v. */
    static int[] fillTable(int max) {
        int[] fewest = new int[max + 1];                    // fewest[0] = 0: no number is needed
        for (int v = 1; v <= max; v++) {
            fewest[v] = v;                                  // v times the triangle number 1
            for (int k = 1, triangle = 1; triangle <= v; k++, triangle += k) {
                fewest[v] = Math.min(fewest[v], fewest[v - triangle] + 1);
            }
        }
        return fewest;
    }
}
```

#### Time complexity

**O(max · √max)**, where max is the largest n. For each value v, there are about √(2v) triangle numbers up to v. For max = 10^12 that would be about 10^18 steps.

#### Space complexity

**O(max)** for the table. For 10^12 values that is 4 TB, so it fails for the memory alone.

#### The bridge to the next approach

> "The table knows far too much: the answers for all smaller values. And in all of these answers I see only 1, 2 and 3. With Gauss's theorem, that is always so. Then I don't need a general method. I ask two questions: is n a triangle number? Is n a sum of two? If both answers are no, it's 3."

### Approach 2: Search the partner in a sorted list (too slow)

#### What I say out loud

> "I make a sorted list of all triangle numbers up to the largest n. For each of them as the first part, I know what the second part must be, and look for it with a binary search."

#### Intuition

For n = 12, the first part is the smaller one, so it is at most 6:

```text
list:  1  3  6  10  15  21

first part 1:   partner 11 is not in the list
first part 3:   partner  9 is not in the list
first part 6:   partner  6 is in the list  ->  answer 2
```

Notice that the partner of 6 is 6 itself. That is allowed.

#### Algorithm

1. List the triangle numbers, up to the first one above the largest n.
2. If n is in the list, the answer is 1.
3. For each entry x with 2x ≤ n: if n − x is in the list, the answer is 2.
4. Otherwise the answer is 3.

#### Why it is correct

If n is a sum of two triangle numbers, call the smaller one x. Then 2x ≤ n, so the loop reaches x, and the search finds n − x. If the loop finds nothing, one and two are impossible, and Gauss's theorem says that three are enough.

#### Dry run

| n | Is n in the list? | Partners that are searched | Answer |
|---|---|---|---|
| 12 | no | 11 no, 9 no, 6 yes | 2 |
| 8 | no | 7 no, 5 no; the next x would be 6, and 12 > 8 | 3 |
| 15 | yes | none | 1 |

#### Java code

```java title="Approach 2: search the partner in a sorted list"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long[] numbers = new long[Integer.parseInt(in.readLine().trim())];
        long max = 0;
        for (int k = 0; k < numbers.length; k++) {
            numbers[k] = Long.parseLong(in.readLine().trim());
            max = Math.max(max, numbers[k]);
        }

        long[] list = new long[(int) Math.sqrt(2.0 * max) + 1];
        for (int k = 1; k <= list.length; k++) list[k - 1] = k * (k + 1L) / 2;   // 1, 3, 6, 10, ...

        StringBuilder out = new StringBuilder();
        for (long n : numbers) out.append(searchPartners(list, n)).append('\n');
        System.out.print(out);
    }

    /** 1 if n is in the list, 2 if n is a sum of two entries, and 3 otherwise. */
    static int searchPartners(long[] list, long n) {
        if (Arrays.binarySearch(list, n) >= 0) return 1;
        for (int i = 0; 2 * list[i] <= n; i++) {            // list[i] is the smaller one of the two
            if (Arrays.binarySearch(list, n - list[i]) >= 0) return 2;
        }
        return 3;                                           // Gauss: three are always enough
    }
}
```

Note the `1L` in `k * (k + 1L) / 2`. Without it, the product is computed as `int` and overflows from k = 46,341 on.

#### Time complexity

**O(√n · log n)** per test. For n = 10^12 there are a million first parts, and each [[a3-binary-search|binary search]] in 1.4 million entries takes about 21 steps. For 100 tests that's about 2 · 10^9 steps. On my laptop, the program needed 3.2 seconds for 100 tests with n = 999,999,999,998, where the answer is 3 (two runs with JDK 17). That's over the limit.

#### Space complexity

**O(√max)**: about 1.4 million `long` values, 11 MB.

#### The bridge to the next approach

> "Each binary search starts from zero. But look at the partners for 12: 11, 9, 6. When the first part grows, the partner shrinks. So I never have to look to the right of the last place again. One pointer goes up, the other one goes down, and each entry is passed once."

### Approach 3: Two pointers from both ends (recommended)

#### What I say out loud

> "The pointer `low` starts at 0 and `high` starts directly above n. I look at the sum of their triangle numbers. If it's too small, `low` goes up. If it's too large, `high` goes down. I also let `low` stand for the number 0. Then a sum with 0 means that n is a triangle number itself, and I don't need a separate test."

#### Intuition

This is the [[a2-two-pointers|two-pointer]] search for a pair with a given sum in a sorted list. The list doesn't have to be stored: the next triangle number after T(k) is T(k) + k + 1, and the one before it is T(k) − k.

```mermaid title="What one step decides"
flowchart TD
    S["sum = T(low) + T(high)"] --> Q{"compare with n"}
    Q -->|"equal, and low is 0"| A["answer 1"]
    Q -->|"equal, and low is above 0"| B["answer 2"]
    Q -->|"too small"| L["low goes up"]
    Q -->|"too large"| H["high goes down"]
    L --> C{"have they crossed?"}
    H --> C
    C -->|"not yet"| S
    C -->|"crossed"| D["answer 3"]
```

Notice that both pointers move only in one direction. That's why the number of steps is small.

#### Algorithm

1. Start with `low = 0`, `small = 0`, `high = ⌊√(2n)⌋ + 1` and `large = high · (high + 1) / 2`.
2. While `low <= high`: compare `small + large` with n.
3. Equal: the answer is 1 if `low` is 0, otherwise 2.
4. Too small: raise `low` and add the new `low` to `small`.
5. Too large: subtract `high` from `large` and lower `high`.
6. If the pointers cross, the answer is 3.

#### Why it is correct

**The start is high enough.** `high` is larger than √(2n). So `high · (high + 1) / 2` is larger than high² / 2, and that is larger than n. No part of a sum can be that large.

**No pair is lost.** Suppose n = T(i) + T(j) with i ≤ j. I claim that no step moves `low` past i or `high` below j before the pair is found.

- At the start, `low` ≤ i and `high` ≥ j.
- `low` leaves i only if T(i) + T(high) < n. But as long as `high` ≥ j, this sum is at least T(i) + T(j) = n. So this doesn't happen.
- `high` leaves j only if T(low) + T(j) > n. But as long as `low` ≤ i, the sum is at most n. So this doesn't happen either.

The loop has to end, so it must stop at the pair or at an earlier one.

**1 comes before 2.** If n is a triangle number T(j), then i = 0 is a valid pair. By the same argument `low` can't leave 0 before the pair (0, j) is found. So the program returns 1 and not 2.

**3 is right for the rest.** If neither one nor two are possible, at least three are needed, and Gauss's theorem says that three are enough.

**The 30-second version to say to the interviewer:**

> "By Gauss's theorem the answer is at most 3, so I only have to recognise 1 and 2. I search for two triangle numbers with the sum n, where the first may also be 0. The pointers start at the two ends. If the sum is too small, the low one can't be part of a solution with anything that is left, so I move it. If it's too large, the same holds for the high one. A hit with 0 means 1, another hit means 2, no hit means 3."

#### Dry run

n = 12, `high` starts at ⌊√24⌋ + 1 = 5.

| low | small | high | large | Sum | Decision |
|---|---|---|---|---|---|
| 0 | 0 | 5 | 15 | 15 | too large, high down |
| 0 | 0 | 4 | 10 | 10 | too small, low up |
| 1 | 1 | 4 | 10 | 11 | too small, low up |
| 2 | 3 | 4 | 10 | 13 | too large, high down |
| 2 | 3 | 3 | 6 | 9 | too small, low up |
| 3 | 6 | 3 | 6 | 12 | equal, low is not 0: answer 2 |

n = 8:

| low | small | high | large | Sum | Decision |
|---|---|---|---|---|---|
| 0 | 0 | 5 | 15 | 15 | too large, high down |
| 0 | 0 | 4 | 10 | 10 | too large, high down |
| 0 | 0 | 3 | 6 | 6 | too small, low up |
| 1 | 1 | 3 | 6 | 7 | too small, low up |
| 2 | 3 | 3 | 6 | 9 | too large, high down |
| 2 | 3 | 2 | 3 | 6 | too small, low up |

Now `low` is 3 and `high` is 2. The pointers have crossed, so the answer is 3.

#### Java code

```java title="Approach 3: two pointers from both ends (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            long n = Long.parseLong(in.readLine().trim());
            out.append(fewest(n)).append('\n');
        }
        System.out.print(out);
    }

    /** 1, 2 or 3: the smallest number of triangle numbers with the sum n. */
    static int fewest(long n) {
        long high = (long) Math.sqrt(2.0 * n) + 1;          // never too small
        long large = high * (high + 1) / 2;                 // the triangle number of high
        long low = 0, small = 0;                            // the triangle number of low
        while (low <= high) {
            long sum = small + large;
            if (sum == n) return low == 0 ? 1 : 2;
            if (sum < n) {
                low++;
                small += low;
            } else {
                large -= high;
                high--;
            }
        }
        return 3;                                           // Gauss: three are always enough
    }
}
```

#### Time complexity

**O(√n)** per test. Each step moves one pointer, and together they can move at most √(2n) + 2 steps before they cross. For n = 999,999,999,998 I counted 1,414,215 steps. For 100 such tests that is 1.4 · 10^8 very simple steps. By the rough rule of 10^8 per second this is on the edge. On my laptop the whole program took 0.12 to 0.13 seconds for it (three runs with JDK 17, including the start of the JVM).

#### Space complexity

**O(1)** besides the output. No list is stored.

#### The bridge to the next approach

> "This is what I'd hand in. There are two other ways that are worth knowing. One replaces the second pointer by a formula that recognises triangle numbers. The other one doesn't search for a pair at all: it looks at the prime factors of 4n + 1."

### Alternative: Recognise triangle numbers with a root

#### What I say out loud

> "v is a triangle number exactly if 8v + 1 is a square. So I go through the first part and test the rest with one root."

#### Intuition

Eight triangles and one extra point make a square. As a formula: 8 · k(k + 1)/2 + 1 = 4k² + 4k + 1 = (2k + 1)².

```text
v        1    3    6   10   15        2    5    8
8v + 1   9   25   49   81  121       17   41   65
root     3    5    7    9   11        none is a square
```

Notice that the roots are the odd numbers 3, 5, 7, … So k is (root − 1) / 2.

#### Algorithm

1. If n is a triangle number, the answer is 1.
2. For each triangle number `small` with 2 · `small` ≤ n: if n − `small` is a triangle number, the answer is 2.
3. Otherwise the answer is 3.

#### Why it is correct

If v is a triangle number, 8v + 1 is a square by the formula. The other way round, let 8v + 1 = r². Then r is odd, so r = 2k + 1, and solving for v gives k(k + 1)/2.

The root is computed with `double`. Numbers up to 2^53, about 9 · 10^15, are stored exactly there, and 8n + 1 is at most about 8 · 10^12. Java's `Math.sqrt` returns the `double` closest to the true root. For a square the true root is a whole number, so the result is exact. For other numbers, the check `root * root == square` says no.

The rest of the argument is the same as in Approach 2.

#### Dry run

n = 12:

| v that is tested | 8v + 1 | Root, rounded down | A square? |
|---|---|---|---|
| 12 | 97 | 9 | no, so not 1 |
| 12 − 1 = 11 | 89 | 9 | no |
| 12 − 3 = 9 | 73 | 8 | no |
| 12 − 6 = 6 | 49 | 7 | yes: answer 2 |

#### Java code

```java title="Alternative: recognise triangle numbers with a root"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            long n = Long.parseLong(in.readLine().trim());
            out.append(fewest(n)).append('\n');
        }
        System.out.print(out);
    }

    static int fewest(long n) {
        if (isTriangle(n)) return 1;
        long small = 1;
        for (long k = 1; 2 * small <= n; ) {                // small is the smaller one of the two
            if (isTriangle(n - small)) return 2;
            k++;
            small += k;
        }
        return 3;                                           // Gauss: three are always enough
    }

    /** v = k(k + 1) / 2 for a whole number k exactly if 8v + 1 is a square, namely (2k + 1)^2. */
    static boolean isTriangle(long v) {
        long square = 8 * v + 1;
        long root = (long) Math.sqrt(square);               // exact for squares below 2^53
        return root * root == square;
    }
}
```

#### Time complexity

**O(√n)** per test, if a root counts as one step. For n = 999,999,999,998 there are 1,000,000 tests with a root. For 100 such tests my laptop needed 0.13 to 0.18 seconds (three runs). So it's about as fast as the two pointers.

#### Space complexity

**O(1)**.

### Alternative: Look at the prime factors of 4n + 1

#### What I say out loud

> "A sum of two triangle numbers is hidden in a sum of two squares: n is one exactly if 4n + 1 is a sum of two squares. And there's a famous theorem that decides this from the prime factors. Then I need no search for a pair."

#### Intuition

Let n = a(a + 1)/2 + b(b + 1)/2, where 0 is allowed for a or b. Then

```text
4n + 1  =  2a² + 2a + 2b² + 2b + 1  =  (a + b + 1)² + (a - b)²

n = 12, a = b = 3:   49  =  7² + 0²
n = 42, a = 8, b = 3:  169  =  12² + 5²
```

Notice that 4n + 1 is always odd. So one of the two squares is odd and the other one is even.

**The theorem** (Fermat, Euler) says: a positive whole number is a sum of two squares exactly if every prime of the form 4j + 3 divides it an even number of times. These primes are 3, 7, 11, 19, 23, … I call them bad primes here. I use the theorem without a proof.

For 8, 4n + 1 = 33 = 3 · 11. The bad prime 3 divides it once, so 8 needs three triangle numbers. For 12, 49 = 7 · 7. The bad prime 7 divides it twice, which is fine.

#### Algorithm

1. If 8n + 1 is a square, the answer is 1.
2. Let `rest = 4n + 1`. For d = 3, 7, 11, 15, … while d² ≤ `rest`: divide `rest` by d as often as possible. If the number of divisions is odd, the answer is 3.
3. If the loop ends, the answer is 2.

#### Why it is correct

**The formula works in both directions.** Let 4n + 1 = x² + y², with x odd and y even, and both at least 0. Then x + y and x − y are both odd, and (x + y)² + (x − y)² = 2 · (4n + 1) = 8n + 2. The square of an odd number is 8 · T + 1 for some triangle number T, or for T = 0. So 8n + 2 = 8 · T₁ + 1 + 8 · T₂ + 1, which gives n = T₁ + T₂. If one of them is 0, n is a triangle number, and step 1 has found it.

**d doesn't have to be a prime.** The loop also tries 15, 27 and so on. But a number of the form 4j + 3 always has a bad prime factor, because a product of numbers 4j + 1 has the form 4j + 1 again. That smaller prime was divided out before. So such a d no longer divides `rest`.

**Nothing bad is left at the end.** 4n + 1 has the remainder 1 modulo 4. Each bad prime was taken out an even number of times, and the product of two of them has the remainder 1 as well. So `rest` still has the remainder 1. If a bad prime were left in `rest`, there would have to be at least two of them, equal or different. The smaller one, q, would satisfy q² ≤ `rest`, and the loop would have tried it. So there is none left.

#### Dry run

| n | 4n + 1 | d = 3 | d = 7 | d = 11 | Answer |
|---|---|---|---|---|---|
| 12 | 49 | no | twice, even | | 2 |
| 8 | 33 | once, odd | | | 3 |
| 42 | 169 | no | no | no; then 15² > 169 | 2 |
| 1337 | 5349 | once, odd | | | 3 |
| 15 | not needed: 8n + 1 = 121 = 11² | | | | 1 |

#### Java code

```java title="Alternative: look at the prime factors of 4n + 1"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            long n = Long.parseLong(in.readLine().trim());
            out.append(fewest(n)).append('\n');
        }
        System.out.print(out);
    }

    static int fewest(long n) {
        long root = (long) Math.sqrt(8 * n + 1);
        if (root * root == 8 * n + 1) return 1;
        return sumOfTwoSquares(4 * n + 1) ? 2 : 3;
    }

    /** For value = 4n + 1: does every prime with the remainder 3 modulo 4 divide it an even number of times? */
    static boolean sumOfTwoSquares(long value) {
        long rest = value;
        for (long d = 3; d * d <= rest; d += 4) {           // 3, 7, 11, 15, ...
            boolean even = true;
            while (rest % d == 0) {
                rest /= d;
                even = !even;
            }
            if (!even) return false;
        }
        return true;                                        // rest is 4m + 1 and can't hide a single bad prime
    }
}
```

#### Time complexity

**O(√n)** per test in the worst case. d goes up to √(4n + 1), which is about 2,000,000, in steps of 4. That's 500,000 divisions, for example for n = 999,999,999,982, where 4n + 1 is a prime. Often it ends much earlier. For 100 tests with this number, my laptop needed 0.07 seconds (three runs).

With a list of primes from a sieve, fewer divisions are needed. [[cses-counting-divisors|Counting Divisors]] explains the sieve.

#### Space complexity

**O(1)**.

## 5. Comparison table

n = one test, max = the largest n. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Coins | O(max · √max) in total | O(max · √max) in total | O(max) |
| 2. List and binary search | O(√n · log n) per test | O(√n · log n) per test | O(√max) |
| 3. Two pointers | O(√n) per test | O(√n) per test | O(1) |
| Alternative: root | O(√n) per test | O(√n) per test | O(1) |
| Alternative: prime factors | O(√n) per test, often much less | O(√n) per test | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Coins | Needs no theorem | Only for small n | To discover the limit 3, and to test |
| 2. List and binary search | Easy to explain | 3.2 seconds for 100 large tests | As a step on the way |
| 3. Two pointers | Whole numbers only, no list, short | About 1.4 million steps per large test | The answer in an interview |
| Alternative: root | One loop, easy to remember | You must argue about rounding | If you know the formula 8v + 1 |
| Alternative: prime factors | Fewest steps | Needs a second theorem | If n or t is larger |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The step from the general coin problem to "only 1, 2 or 3" is the main idea. After that it's a well-known search for a pair.

**Is it optimal?** No. The prime factor method needs at most a third of the steps, and there are faster ways to factorise a number. For 100 tests and n ≤ 10^12 this makes no difference.

**When another one is better in practice:** if n goes up to 10^18, a loop with √n = 10^9 steps is too slow for many tests. Then the prime factors with a fast factorisation are the way.

**Where to stop:** after Approach 3. Mention the root formula in one sentence, because many interviewers expect it.

**If you don't know the theorem:** print the answers for small n with Approach 1, and say what you see. Ask whether you may rely on it. This is honest, and it's how you would find it in real life.

## 7. Interview script: code it and test it

### What I say while coding

> "I return 1, 2 or 3. I write Gauss's name as a comment at the last return, so that a reader knows why there is no 4."

> "`high` starts one above the root. A rounded root can't hurt then, because one step more at the start costs nothing."

> "I don't store a list. Going up, I first raise `low` and then add it. Going down, I first subtract `high` and then lower it. The order is different, so I check it with small numbers: from T(3) = 6 to T(4), I add 4. From T(4) = 10 to T(3), I subtract 4."

> "The loop condition is `low <= high`, since both parts may be equal."

> "The sums are at most a little more than 2n, so `long` is enough."

### Testing out loud

**A normal case, n = 12:** the sums are 15, 10, 11, 13, 9, 12. The last one is found with `low` = `high` = 3. It prints 2. Correct, 6 + 6.

**The smallest input, n = 1:** `high` starts at 2 with 3. That's too large, so it goes to 1 with 1. The sum is 0 + 1 = 1, and `low` is 0. It prints 1. Correct.

**n = 2:** the sums are 6, 3, 1, 2. The last one is 1 + 1 with `low` = 1. It prints 2. Correct.

**A triangle number, n = 15:** the sums are 21 and 15, and `low` is still 0. It prints 1. Correct.

**The answer 3, n = 5:** the sums are 10, 6, 3, 4, 6. Then `high` goes to 1, below `low` = 2. It prints 3. Correct, 3 + 1 + 1. The case n = 8 is in the table above.

**The largest n, 10^12:** after 583,891 steps it finds a pair and prints 2.

**100 tests with n = 999,999,999,998:** each one needs 1,414,215 steps, and all answers are 3.

**Official tests:** the site stores seven CSES tests for this problem. Three of them have 100 numbers of up to 10^12, and one has 18 such numbers. Approach 3 and both alternatives pass all seven quickly. Approach 1 passes the two with n up to about a million. Approach 2 passes all too, but one of them takes 3.2 seconds, more than the limit. The numbers up to 20,000 are also compared with a reference that uses no theorem.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Equal parts, only the count |
| Largest one first | 2 min | Refute it with 12 |
| Coins | 4 min | The general method and its cost |
| The limit 3 | 4 min | Small results, Gauss's theorem |
| Finding a pair | 8 min | Partner search, then two pointers |
| Code | 6 min | Start of `high`, the two updates |
| Test | 4 min | 1, 2, 8, 12, 15 |
| Challenges and follow-ups | 11 min | Why no pair is lost, rounding, larger n |
| Reserve | 3 min | |

**Where the time should go:** into the reason why the two pointers don't miss a pair. The theorem is a fact that you name. The pointers are something you must be able to defend.

**If you get stuck:**

1. Write the coin solution. It's correct, and its output shows you the pattern.
2. Say what is left when the answer is at most 3: recognise 1, recognise 2.
3. For "2", start with the double loop over two triangle numbers. Then improve it as you would for two values with a given sum.

## 9. Interviewer challenges

### About the idea

#### What if I don't accept the theorem?

**What they are testing:** whether you know which part of your program depends on it, and how to be honest about it.

**How to reason:** separate what the program proves from what it takes from the theorem.

**What I say:** "The answers 1 and 2 don't need the theorem, because the program has found the numbers. Only the 3 depends on it. For a limited range, I can check it with the coin table. My test does this up to 20,000. For all numbers, I rely on Gauss."

**Nuance:** for a single n, you can also confirm a 3 directly: go through the triangle numbers x and find one where n − x is a sum of two. That usually succeeds quickly, but the theorem is what promises it.

#### Why can you move `low` for good when the sum is too small?

**What they are testing:** the correctness of two pointers, not only the pattern.

**How to reason:** ask which partners are still possible for the current `low`.

**What I say:** "`high` is the largest partner that is still in the game. If even this one is too small together with `low`, all others are too small as well. The larger partners were removed before, because they were too large for this `low` or a smaller one. So no partner is left for this `low`."

**Nuance:** this needs a sorted list. Triangle numbers grow with k, so they are sorted by nature.

### About the code

#### Is it safe to use `Math.sqrt` with numbers of this size?

**What they are testing:** whether you know the limits of `double`.

**How to reason:** find the largest number under the root and compare it with 2^53.

**What I say:** "In the pointer solution, the root only gives a starting point, and I add one. If it were off by a tiny amount, the start would still be above n. In the version with 8v + 1, the numbers are up to 8 · 10^12, far below 2^53. There they are exact, and `Math.sqrt` gives the exact root of a square. I still compare `root * root` with whole numbers."

**Nuance:** for values near 10^18 this isn't true any more. Then I'd correct the root with a small loop: lower it while its square is too large, and raise it while the next square still fits.

## 10. Follow-up questions the interviewer might ask

**"Print the triangle numbers too."**
For 1 and 2 the pointers give them. For 3, try the triangle numbers x one after the other and run the pair search for n − x. Usually few x are needed, but I have no proof for a small bound. O(√n) time per x, O(1) space.

**"What about square numbers instead of triangle numbers?"**
Then four are always enough (Lagrange). 1 and 2 are tested in the same way, and 4 is needed exactly for the numbers 4^k · (8m + 7). O(√n) time, O(1) space. See [[nc-perfect-squares|Perfect Squares]].

**"100,000 tests, but n is at most 10^6."**
Prepare all answers once: mark the sums of two triangle numbers with a double loop. There are about 1,413 triangle numbers up to 10^6, so fewer than a million pairs. O(max) time and space, then O(1) per test.

**"How many ways are there to write n as a sum of two triangle numbers?"**
Don't stop at a hit. Count it, and then move both pointers. O(√n) time, O(1) space.

**"n up to 10^18 and 1000 tests."**
Use the factors of 4n + 1 with a fast test for primes and a fast method such as Pollard's rho. This takes about the fourth root of n steps per test, as an expected value. O(1) space. It isn't something to write in an interview.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the largest triangle number each time.** For 12 this gives 10 + 1 + 1, three numbers instead of two. For 20 it gives 15 + 3 + 1 + 1, even four (verified).
- **Staying with the coin table.** It is correct, but 10^12 values are out of reach. The answers themselves tell you that a general method isn't needed.
- **Forgetting that both parts may be equal.** 2 = 1 + 1 and 12 = 6 + 6.
- **"A bad prime divides 4n + 1, so the answer is 3."** It must divide it an odd number of times. Without this detail, 12 gives `3`, because 49 = 7 · 7 (verified).

### Implementation mistakes

> [!MISTAKE] Counting the helper 0
> If the program returns 2 for every hit, then 3 and 15 give `2` instead of 1 (verified). A hit with `low` = 0 uses only one triangle number.

- **Starting `low` at 1 without a test for "1".** Then 1, 3 and 15 give `3` (verified).
- **`low < high` as the condition.** 12 gives `3` instead of 2 (verified). But 42 is still right, since it is also 6 + 36.
- **`high` too small.** With √n instead of √(2n) + 1, the inputs 3 and 15 give `3` (verified).
- **`int` in `k * (k + 1) / 2`.** In Approach 2, the list then contains wrong numbers from k = 46,341 on. With 10^12 in the input the program ends with an `ArrayIndexOutOfBoundsException` (verified).

## 12. Pattern recognition

**The pattern:** a theorem or an observation limits the answer to a few values. Then test these values one by one, and use two pointers to look for a pair with a given sum.

**Signals in the problem statement:**

- "The smallest number of …" with a very special set of numbers.
- n is far too large for a table, but √n steps are possible.
- Small results show only a few different answers.
- The numbers grow like k², so there are about √n of them.

**Related problems in this list:**

- [[nc-perfect-squares|Perfect Squares]]: the same question for squares, with at most four.
- [[cses-sum-of-four-squares|Sum of Four Squares]]: find four squares, with a theorem that promises them.
- [[cses-minimizing-coins|Minimizing Coins]]: the general method for any coins.
- [[cses-sum-of-two-values|Sum of Two Values]]: the search for a pair in a list.
- [[nc-two-sum-ii-input-array-is-sorted|Two Sum II]]: two pointers on a sorted list.

**Takeaway:** print the answers for small inputs before you optimize. If only a few values appear, the problem may be much smaller than it looks.

## 13. 60-second revision card

**Key insight:** three triangle numbers are always enough (Gauss). So only "one" and "two" have to be recognised.

**Invariant:** if n = T(i) + T(j) with i ≤ j, then `low` ≤ i and `high` ≥ j until a pair is found.

**Complexity:** O(√n) time per test, about 1.4 million steps for 10^12. O(1) space.

**Code skeleton:**

```java title="Triangle Number Sums with two pointers"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 101 numbers
        for (int t = in.nextInt(); t > 0; t--) System.out.println(fewest(in.nextLong()));
    }

    static int fewest(long n) {
        long high = (long) Math.sqrt(2.0 * n) + 1, large = high * (high + 1) / 2;
        long low = 0, small = 0;
        while (low <= high) {
            if (small + large == n) return low == 0 ? 1 : 2;
            if (small + large < n) small += ++low;
            else large -= high--;
        }
        return 3;
    }
}
```

**Main traps:**

- The largest one first is wrong: 12.
- `low` starts at 0, and a hit with 0 counts as one number.
- `low <= high`, because the parts may be equal.
- `long` for the triangle numbers.

**What to say in one breath:** "Gauss proved that three triangle numbers are always enough, so I only test one and two. Two pointers run over the triangle numbers from 0 and from directly above n. Too small means low up, too large means high down. A hit with 0 is one number, another hit is two, and no hit is three. That's about 1.4 million simple steps for the largest n."
