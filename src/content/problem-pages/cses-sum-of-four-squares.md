---
problemId: cses-sum-of-four-squares
title: Sum of Four Squares
source: cses
sourceUrl: https://cses.fi/problemset/task/3355
difficulty: medium
patterns: [mathematics, meet-in-the-middle, number-theory, two-pointers]
relatedLessons: [a14-brute-force-first, a2-hashing, a2-two-pointers, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A square is a number like 0, 1, 4, 9, 16, so a whole number times itself. For each given number n, find four whole numbers a, b, c and d, none of them negative, so that a² + b² + c² + d² = n. It is known that this is always possible. If there are several answers, print any one of them.

**Example 1** (the CSES example)

```text
Input       Output
3
5           2 1 0 0
30          1 2 3 4
322266      314 159 265 358
```

Why: 4 + 1 + 0 + 0 = 5, and 1 + 4 + 9 + 16 = 30. The programs on this page print other answers, such as `0 1 2 5` for 30, because 0 + 1 + 4 + 25 = 30. That is correct too.

**Example 2** (an extra example)

- Input: three tests, `7`, `28`, `0`
- Output: `1 1 1 2`, `1 1 1 5`, `0 0 0 0`
- Why: 1 + 1 + 1 + 4 = 7, and 1 + 1 + 1 + 25 = 28. For 28, `1 3 3 3` and `2 2 2 4` are also right.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000, where t is the number of tests.
- 0 ≤ n ≤ 10^7.
- The sum of all n is at most 10^7.
- Every non-negative whole number is a sum of four such squares.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A few loops give a correct program. The task is to make it fast for every n, not only for most of them.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the loops. Count how often the innermost line runs for n = 7,340,032.
3. Ask yourself which part of the work is done again and again.
4. Test with 0, 1, 7, 28 and 10,000,000. Let the program add up the squares, so that you don't have to compare answers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You choose a and b, and then you look for c and d. For many different pairs a, b you ask the same kind of question: "Is this rest a sum of two squares?" How many different questions of this kind can there be for one n?

> [!HINT] Hint 2: the kind of tool you need
> Split the four numbers into two pairs. Write down in a table, for every value up to n, whether it is a sum of two squares, and from which pair. The table has n + 1 places, and there are fewer than n pairs to enter.

> [!HINT] Hint 3: almost the whole plan
> Read all tests and take the largest n. For all a ≤ b with a² + b² ≤ that n, store a + 1 at place a² + b² of an `int` array, so 0 means "no pair". For each test, go through v = 0, 1, 2, … until the places v and n − v are both filled. Print the pair of v and the pair of n − v. The second number of a pair is the square root of v − a².

**Check yourself before revealing the walkthrough**

- [ ] n = 0 gives `0 0 0 0`
- [ ] A perfect square such as 1 or 9 gives three zeros or another right answer
- [ ] 1000 tests with n = 10,000 are as fast as one test with n = 10,000,000
- [ ] I can say how many steps my program needs for n = 7,340,032
- [ ] I can say why my search always ends

## 3. Interview script: understand the problem (≈3 min)

**Me:** The four numbers may be 0, and they may be equal?

**Interviewer:** Yes to both. They can't be negative.

**Me:** And any answer is accepted, in any order?

**Interviewer:** Any four numbers whose squares add up to n.

**Me:** Then I don't have to find a special one. Let me do 30 by hand. The largest square is 25, and 5 is left. That's 4 + 1 + 0. So `5 2 1 0`. Can I always take the largest square?

**Interviewer:** Try 23.

**Me:** 23 − 16 = 7, then 7 − 4 = 3, then 3 − 1 = 2, then 2 − 1 = 1. I've used four squares, and 1 is left. So this fails. But 23 = 9 + 9 + 4 + 1 works. Always taking the largest square is wrong.

```text
23 = 16 + 4 + 1 + 1 + 1      the largest square each time: five squares
23 =  9 + 9 + 4 + 1          four squares
```

**Interviewer:** Good. What do you make of the limits?

**Me:** The sum of all n is at most 10^7. So I may do an amount of work that is proportional to n for every test. That's a strong hint: a table with n places is allowed.

**Interviewer:** Do you need to prove that an answer exists?

**Me:** The statement says it. This is Lagrange's theorem about four squares. I'd use it as a fact. My search ends because of it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^7 | Each of the four numbers is at most 3162, because 3163² is more than 10^7. |
| The sum of all n is at most 10^7 | O(n) per test is fine, and an array with n + 1 places too. |
| t ≤ 1000 | Work that is needed only once must not be repeated for every test. |
| n = 0 is allowed | The answer is four zeros. |
| Time limit 1 s, memory limit 512 MB | About 10^8 simple steps. An `int` array for 10^7 values takes 40 MB. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any valid answer is accepted | I stop at the first one, and my tests must add up the squares. |
| Zeros and equal numbers are allowed | A pair can be (0, 0) or (2, 2). |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The theorem is true for all n in the input | The statement says so. Also, a program of mine found an answer for every n from 0 to 10^7. |
| The tests are independent | I may answer them with one common table. |

### Edge cases I will keep in mind

- n = 0.
- n = 1, a perfect square: three of the numbers are 0.
- Numbers like 7 and 28, which need four squares above 0.
- n = 10^7 as the only test.
- 1000 tests with n = 10,000.
- 7,340,032 = 7 · 4^10, where the smallest number of the answer is large.

## 4. Think out loud: from first idea to best solution

> "Four unknown numbers mean four loops. The last number follows from the other three, so three loops are enough. To save more, I look at what is computed again and again: whether some rest is a sum of two squares. I can store that."

### Approach 1: Try all choices of four numbers (too slow)

#### What I say out loud

> "Each number goes from 0 to √n. I try all combinations and stop at the first one that gives n."

#### Intuition

It is the definition of the task as a program. I use it to have something correct, and to see how much work there is.

#### Algorithm

1. Loop over a, b, c and d, each while its square is at most n.
2. If the four squares add up to n, return the four numbers.

#### Why it is correct

A number above √n has a square above n, so it can't be a part of the sum. All other combinations are tried. One of them is right, because the theorem promises an answer. And only a combination with the sum n is returned.

#### Dry run

n = 7, each number goes from 0 to 2.

| a | b | c | d | What happens |
|---|---|---|---|---|
| 0 | 0 to 2 | 0 to 2 | 0 to 2 | 27 combinations, none gives 7 |
| 1 | 0 | 0 to 2 | 0 to 2 | 9 combinations, none gives 7 |
| 1 | 1 | 0 | 0 to 2 | sums 2, 3, 6 |
| 1 | 1 | 1 | 0, 1 | sums 3, 4 |
| 1 | 1 | 1 | 2 | sum 7: found in step 42 |

The output is `1 1 1 2`.

#### Java code

```java title="Approach 1: try all choices of four numbers (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            int[] four = tryAll(read(in));
            out.append(four[0]).append(' ').append(four[1]).append(' ')
                    .append(four[2]).append(' ').append(four[3]).append('\n');
        }
        System.out.print(out);
    }

    /** Tries every choice of four numbers whose squares are at most n. */
    static int[] tryAll(int n) {
        for (int a = 0; a * a <= n; a++) {
            for (int b = 0; b * b <= n; b++) {
                for (int c = 0; c * c <= n; c++) {
                    for (int d = 0; d * d <= n; d++) {
                        if (a * a + b * b + c * c + d * d == n) return new int[] {a, b, c, d};
                    }
                }
            }
        }
        throw new IllegalStateException("no four squares for " + n);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. Each loop has at most √n + 1 rounds, and (√n)⁴ = n². For n = 10^7 that bound is 10^14. Many numbers are found much earlier, but I can't rely on it.

#### Space complexity

**O(1)** besides the output, which has four numbers per test in all approaches.

#### The bridge to the next approach

> "Two things are wasteful. First, I find the same four numbers in many orders. I can ask for a ≤ b ≤ c ≤ d. Second, if a, b and c are fixed, there is only one possible d. I don't have to search for it: d² must be the rest."

### Approach 2: Three loops, and the last number from the root

#### What I say out loud

> "I choose a ≤ b ≤ c. The rest must be a square, so I take its root and check. The order limits the loops: a is the smallest of four numbers, so 4a² is at most n."

#### Intuition

The four numbers can be sorted without changing the sum. So I may look for sorted answers only.

```text
a <= b <= c <= d

4 a²               <= n        all four are at least a
a² + 3 b²          <= n        b, c and d are at least b
a² + b² + 2 c²     <= n        c and d are at least c
d²                 =  n - a² - b² - c²
```

Notice that the third limit makes sure that the rest is at least c². So d is never smaller than c.

#### Algorithm

1. Loop over a, b and c within the limits above.
2. Compute `rest = n - a² - b² - c²` and `d`, the root of `rest`, rounded down.
3. If `d * d == rest`, return the four numbers.

#### Why it is correct

Take any answer and sort it. Then it satisfies the three limits, so the loops reach its a, b and c, unless they stop at another answer before. The rest is d², its root is d, and the check succeeds. The check compares whole numbers, so a rounded root can't produce a wrong answer. For a square of this size, `Math.sqrt` gives the exact root.

#### Dry run

n = 7:

| a | b | c | rest | d | d² = rest? |
|---|---|---|---|---|---|
| 0 | 0 | 0 | 7 | 2 | 4, no |
| 0 | 0 | 1 | 6 | 2 | 4, no |
| 0 | 1 | 1 | 5 | 2 | 4, no |
| 1 | 1 | 1 | 4 | 2 | yes |

Four steps instead of 42. The output is `1 1 1 2`.

#### Java code

```java title="Approach 2: three loops, and the last number from the root"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            int[] four = threeLoops(read(in));
            out.append(four[0]).append(' ').append(four[1]).append(' ')
                    .append(four[2]).append(' ').append(four[3]).append('\n');
        }
        System.out.print(out);
    }

    /** Tries a <= b <= c and computes the largest number d from the rest. */
    static int[] threeLoops(int n) {
        for (int a = 0; 4 * a * a <= n; a++) {
            for (int b = a; a * a + 3 * b * b <= n; b++) {
                for (int c = b; a * a + b * b + 2 * c * c <= n; c++) {
                    int rest = n - a * a - b * b - c * c;
                    int d = (int) Math.sqrt(rest);
                    if (d * d == rest) return new int[] {a, b, c, d};
                }
            }
        }
        throw new IllegalStateException("no four squares for " + n);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · √n)** in the worst case, because each of the three loops has at most √n + 1 rounds. The number of steps depends very much on n:

| n | Steps | Answer |
|---|---|---|
| 10,000,000 | 121 | 0 0 120 3160 |
| 9,999,991 | 2,187,585 | 1 5 578 3109 |
| 7,340,032 | 583,524,410 | 512 512 512 2560 |

The last one is the worst number I found. There, no answer has a smallest number below 512, so 512 values of a are tried in vain. By the rough rule of 10^8 simple steps per second, that would be too slow. On my laptop the whole program took about 0.4 seconds for it (three runs with JDK 17, including the start of the JVM). So it may pass, but it's close enough to look for something better.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "For each pair a, b, I run through all c and ask whether the rest is a sum of two squares. But the rest is a number between 0 and n. There are only n + 1 possible questions, and I ask some of them many times. So I answer all of them once, before the search, and write the answers into a table.
>
> The table also helps with the first half. The pair a, b is itself a sum of two squares. So both halves can come from the same table."

### Approach 3: A table of all sums of two squares (recommended)

#### What I say out loud

> "I split n into v and n − v, and both must be sums of two squares. For every value up to the largest n, I store one pair that gives this value. Then I try v = 0, 1, 2 and so on, until both v and n − v have a pair. That's linear in n, and the table is built once for all tests."

#### Intuition

This is the trick of splitting a problem into two halves, known as **meet in the middle**. [[cses-sum-of-four-values|Sum of Four Values]] uses it too. There the pair sums go into a hash map. Here the sums are at most 10^7, so an array is enough.

```mermaid title="n = 30: both halves are looked up in the same table"
flowchart TD
    N["n = 30"] --> V["v = 1"]
    N --> R["n - v = 29"]
    V --> P["table: pair 0, 1"]
    R --> Q["table: pair 2, 5"]
    P --> O["answer: 0 1 2 5"]
    Q --> O
```

Notice that v = 0 was tried first. It fails, because 30 itself is not a sum of two squares.

The table for n = 30 has these filled places:

```text
value   0  1  2  4  5  8  9 10 13 16 17 18 20 25 26 29
a       0  0  1  0  1  2  0  1  2  0  1  3  2  3  1  2
b       0  1  1  2  2  2  3  3  3  4  4  3  4  4  5  5
```

Notice the 25. It is 0² + 5² and also 3² + 4². The later pair overwrites the earlier one. That's fine, since any pair will do.

**What is stored.** Only a is needed, because b is the root of v − a². But a can be 0, and an empty place of an `int` array is 0 too. So I store a + 1. Then 0 means "no pair".

#### Algorithm

1. Read all tests and find the largest n, called `max`.
2. For all a ≤ b with a² + b² ≤ `max`, set `table[a² + b²] = a + 1`.
3. For each n, start with v = 0 and raise v until `table[v]` and `table[n - v]` are both filled.
4. Print a and b for v, then a and b for n − v.

#### Why it is correct

**Every filled place is right:** place a² + b² holds a + 1 for exactly such a pair. So the two printed pairs have the sums v and n − v, and together they give n.

**The search ends:** by Lagrange's theorem there are four numbers with a² + b² + c² + d² = n. Let v be a² + b². Then n − v is c² + d². Both are at most n, and the loops have entered each sum of two squares up to `max`. So both places are filled for this v. One of the two halves is at most n / 2, and I can swap them. So the search stops at n / 2 or before, and `n - v` never becomes negative.

**The 30-second version to say to the interviewer:**

> "Any answer consists of two pairs. The first pair has some sum v, the second one n − v. I store for each value up to n one pair of squares that gives it, if there is one. Then I go through v until both halves are in the table. The theorem says that such a v exists, and it's at most n / 2 for one of the halves. Building the table takes fewer than n steps, and the search at most n / 2."

#### Dry run

n = 7. The table for the values 0 to 7 is `1 1 2 0 1 2 0 0`, so 3, 6 and 7 are not sums of two squares.

| v | table[v] | 7 − v | table[7 − v] | Decision |
|---|---|---|---|---|
| 0 | 1 | 7 | 0 | no pair for 7, go on |
| 1 | 1 | 6 | 0 | no pair for 6, go on |
| 2 | 2 | 5 | 2 | both filled, stop |

For 2: a = 1, b = √(2 − 1) = 1. For 5: a = 1, b = √(5 − 1) = 2. The output is `1 1 1 2`.

n = 30:

| v | table[v] | 30 − v | table[30 − v] | Decision |
|---|---|---|---|---|
| 0 | 1 | 30 | 0 | no pair for 30, go on |
| 1 | 1 | 29 | 3 | both filled, stop |

For 1: a = 0, b = 1. For 29: a = 2, b = 5. The output is `0 1 2 5`.

#### Java code

```java title="Approach 3: a table of all sums of two squares (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int[] numbers = new int[read(in)];
        int max = 0;
        for (int k = 0; k < numbers.length; k++) {
            numbers[k] = read(in);
            max = Math.max(max, numbers[k]);
        }

        int[] table = new int[max + 1];                     // table[v] = a + 1 if v = a*a + b*b, or 0 if there is no pair
        for (int a = 0; 2 * a * a <= max; a++) {
            for (int b = a; a * a + b * b <= max; b++) table[a * a + b * b] = a + 1;
        }

        StringBuilder out = new StringBuilder();
        for (int n : numbers) {
            int v = 0;
            while (table[v] == 0 || table[n - v] == 0) v++; // stops at v <= n / 2, by Lagrange's theorem
            appendPair(out, v, table[v] - 1).append(' ');
            appendPair(out, n - v, table[n - v] - 1).append('\n');
        }
        System.out.print(out);
    }

    /** Writes a and b, where a*a + b*b = v. */
    static StringBuilder appendPair(StringBuilder out, int v, int a) {
        int b = (int) Math.sqrt(v - a * a);
        return out.append(a).append(' ').append(b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(max + sum of all n)**, so at most about 2 · 10^7 small steps.

- *Building:* a and b belong to a point in a quarter circle with the radius √max, and a ≤ b halves it. So there are about π/8 · max pairs. For 10^7 I counted 3,929,703 of them. They fill 1,985,460 places, about one in five.
- *Searching:* at most n / 2 steps per test. In fact it's far less: over all n up to 10^7 the average was 12.4 steps. The longest search took 1,048,576 steps, for n = 6,291,456.

#### Space complexity

**O(max)**: up to 10^7 + 1 `int` values, about 40 MB. The limit is 512 MB.

#### The bridge to the next approach

> "The time is fine. What I pay is memory. Can I do without the table? In the measurements of Approach 2, most numbers were fast, and the bad one was a multiple of a high power of 4. So let me look at these numbers more closely."

### Alternative: Take out the fours, then search three squares

#### What I say out loud

> "If I have an answer for n, I can double all four numbers and get an answer for 4n. So I divide by 4 as long as I can. For the number that is left, a theorem tells me the first square: it can be 0, or 1 if the remainder modulo 8 is 7. The other three numbers I search with two pointers."

#### Intuition

**The fours.** (2a)² = 4a². So doubling all four numbers multiplies the sum by 4.

**Why multiples of 8 are bad for the loops.** A square has the remainder 0, 1 or 4 modulo 8, and it's 1 for every odd number. Four squares can give a multiple of 8 only if all of them are even. So for 7 · 4^10 every answer is the double of an answer for 7 · 4^9, and so on. The smallest number is doubled each time, and that's why it is so large.

**Three squares.** With the remainders 0, 1 and 4 you can't get 7 from three squares. So numbers like 7, 15 and 23 need four squares above 0. A second theorem (by Legendre) says that this is the only obstacle: every number is a sum of three squares, except the numbers 4^k · (8m + 7). I use it here without a proof.

```mermaid title="n = 28 without a table"
flowchart LR
    A["28"] -->|"divide by 4"| B["7, scale 2"]
    B -->|"7 mod 8 is 7, so a = 1"| C["rest 6: three squares"]
    C -->|"b = 1"| D["rest 5 = 1 + 4"]
    D -->|"1 1 1 2, times 2"| E["2 2 2 4"]
```

Notice the last arrow. The answer for 7 must be multiplied by the scale 2.

#### Algorithm

1. While n is above 0 and divisible by 4: divide n by 4 and double `scale`.
2. Set a = 1 if n % 8 is 7, and a = 0 otherwise.
3. For b = 0, 1, 2, …: let `rest = n - a² - b²`. Look for c² + d² = `rest` with two pointers: c starts at 0, d at the root of `rest`. If the sum is too small, raise c. If it's too large, lower d.
4. Print the four numbers times `scale`.

#### Why it is correct

**A sum of three squares is left.** After step 1, n is 0 or not divisible by 4. If n % 8 isn't 7, then n doesn't have the form 4^k · (8m + 7), and a = 0 is fine. If n % 8 is 7, then n − 1 has the remainder 6. It is not divisible by 4 and its remainder isn't 7, so it is a sum of three squares, and a = 1 is fine.

**The loop over b finds it.** The theorem promises b, c and d, so for some b the rest is a sum of two squares. The [[a2-two-pointers|two pointers]] find it: if c² + d² is too small, then this c is too small for every d that is still left, so I drop c. If it's too large, d is too large for every c that is left, so I drop d. No valid pair is lost.

#### Dry run

n = 28. After one division, n = 7 and `scale` = 2. As 7 % 8 is 7, a = 1.

| b | rest | c | d | c² + d² | Decision |
|---|---|---|---|---|---|
| 0 | 6 | 0 | 2 | 4 | too small, c = 1 |
| 0 | 6 | 1 | 2 | 5 | too small, c = 2 |
| 0 | 6 | 2 | 2 | 8 | too large, d = 1; now c > d, next b |
| 1 | 5 | 0 | 2 | 4 | too small, c = 1 |
| 1 | 5 | 1 | 2 | 5 | found |

The numbers 1, 1, 1, 2 times 2 give `2 2 2 4`: 4 + 4 + 4 + 16 = 28.

#### Java code

```java title="Alternative: take out the fours, then search three squares"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < t; k++) {
            int[] four = withoutFours(read(in));
            out.append(four[0]).append(' ').append(four[1]).append(' ')
                    .append(four[2]).append(' ').append(four[3]).append('\n');
        }
        System.out.print(out);
    }

    /** Takes out factors 4, picks the first square by the remainder modulo 8, and searches the other three. */
    static int[] withoutFours(int n) {
        int scale = 1;
        while (n > 0 && n % 4 == 0) {
            n /= 4;
            scale *= 2;
        }
        int a = n % 8 == 7 ? 1 : 0;
        for (int b = 0; ; b++) {                            // ends by the theorem about three squares
            int rest = n - a * a - b * b;
            int c = 0, d = (int) Math.sqrt(rest);
            while (c <= d) {
                int sum = c * c + d * d;
                if (sum == rest) return new int[] {a * scale, b * scale, c * scale, d * scale};
                if (sum < rest) c++;
                else d--;
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n)** per test in the worst case that I can prove: at most √n + 1 values of b, and at most √n + 2 pointer steps for each. In fact b stays small. I checked all n up to 10^7 that aren't divisible by 4. The largest b was 91, for n = 5,687,803, and the average was 2.6. So a single test needs at most about 92 · 3163, or 291,000 steps.

#### Space complexity

**O(1)**. This is the gain compared with Approach 3.

## 5. Comparison table

n = one test, S = the sum of all n (at most 10^7), max = the largest n. No approach uses random numbers. Where the first column is smaller than the second, it describes what I counted for most n. It is not a proof.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all choices | O(n²) | O(n²) | O(1) |
| 2. Three loops and a root | O(n) for most n | O(n · √n) | O(1) |
| 3. Table of two squares | O(max + t) | O(max + S) | O(max) |
| Alternative: without fours | O(√n) for most n | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all choices | Nothing to think about | Useless above a few thousand | To test the others |
| 2. Three loops and a root | Short, no memory | 583 million steps for 7,340,032 | If n is at most about a million |
| 3. Table of two squares | Safe bound, needs only the theorem from the statement | 40 MB | The answer in an interview |
| Alternative: without fours | No table, works for larger n | Needs a second theorem that you have to know | If memory is short, or for a few large numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It needs one idea, splitting into two pairs, and the only fact it uses is in the statement.

**Is it optimal?** No. The alternative needs far fewer steps for a single number and no table. But the table is linear in the sum of all n, and this sum is limited to 10^7. That's what the limits are made for.

**When another one is better in practice:** the alternative, if memory is short or if there is one number of the size 10^10. A table with 10^10 places would not be possible.

**Where to stop:** after Approach 3. You can say: "Without the table I'd use the theorem about three squares, but I'd have to look it up."

## 7. Interview script: code it and test it

### What I say while coding

> "I read all tests first, because the size of the table depends on the largest n. Building a table for every test would be fine too, as the sum of all n is limited. But one table is simpler."

> "I store a plus one. An empty place is 0, and 0 is also a valid a."

> "I start b at a, so every pair is entered once. The loop condition for a is 2a² ≤ max, since b is at least a."

> "All values are at most 10^7, so `int` is enough. The squares never get larger than the limit by much: 3163² is about 10,004,569."

> "The search loop has no check for the end. I write a comment why: the theorem says that it stops at n / 2 or before."

### Testing out loud

**A normal case, n = 30:** v = 0 fails, since 30 has no pair. v = 1 has the pair 0, 1, and 29 has the pair 2, 5. It prints `0 1 2 5`. And 0 + 1 + 4 + 25 = 30. Correct.

**n = 0:** the table has one place, and it holds 1 for the pair 0, 0. The search stops at v = 0, and `n - v` is 0 as well. It prints `0 0 0 0`. Correct.

**n = 1:** v = 0 has the pair 0, 0, and 1 has the pair 0, 1. It prints `0 0 0 1`. Correct.

**Four squares above 0, n = 7 and n = 28:** for 7 the search goes to v = 2 and prints `1 1 1 2`. For 28 it prints `1 1 1 5`, and 1 + 1 + 1 + 25 = 28. Correct.

**The largest n:** for 10,000,000 the table has 10,000,001 places, and the program finds an answer. My test adds up the squares.

**1000 tests with n = 10,000:** the table has 10,001 places and is built once. Each search starts again at v = 0 and is short.

**n = 7,340,032:** the output is `512 512 512 2560`. Three times 262,144 plus 6,553,600 is 7,340,032. Correct.

**Official tests:** the site stores nine CSES tests for this problem, with up to 1000 numbers and with n up to 10^7. The output is judged by adding up the squares, because many answers are right. Approaches 2 and 3 and the alternative pass all of them. Approach 1 is lucky with eight of them, but it needs almost five seconds for one, and I stopped it after 12 seconds on the last.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any answer, zeros, sum of all n |
| Greedy idea | 2 min | Refute it with 23 |
| Loops | 5 min | Four loops, then three and a root |
| Two pairs | 7 min | The question that repeats; the table |
| Code | 8 min | Largest n, table with a + 1, search |
| Test | 5 min | 0, 1, 7, 30; add up the squares |
| Challenges and follow-ups | 12 min | Why it ends, memory, larger n |
| Reserve | 3 min | |

**Where the time should go:** into the step from three loops to two pairs. Say aloud what is asked again and again.

**If you get stuck:**

1. Write the three loops. They are correct and fast for most numbers.
2. Look at the innermost loop only. It answers: "Is the rest a sum of two squares?" Then ask how many different rests there are.
3. If you can't decide how to store a pair, use two arrays, one for a and one for b, and fill one of them with −1. It costs twice the memory but is easy to explain.

## 9. Interviewer challenges

### About the idea

#### How do you know that the loop over v stops?

**What they are testing:** whether you see where the program depends on a theorem.

**How to reason:** take the answer that the theorem promises, and find it in the table.

**What I say:** "The theorem says that n is a sum of four squares. The first two have a sum v, the other two have the sum n − v. Both are sums of two squares, so both places are filled. If v is above n / 2, I look at the other half instead. So the loop stops at n / 2 or before."

**Nuance:** if the task allowed only three squares, some numbers would have no answer. Then the loop would need a limit and an output for "impossible".

#### Three loops passed on your laptop. Why do you bother with a table?

**What they are testing:** whether you judge by the worst case or by one measurement.

**How to reason:** compare the number of steps for the worst number, not the average.

**What I say:** "For most numbers the loops are even faster than the table. But for 7,340,032 they take 583 million steps, and 0.4 seconds on my laptop. On a slower judge this can be over the limit. The table gets 3.9 million entries, and the search takes at most 5 million steps, whatever the number is."

**Nuance:** you can also repair the three loops. If you take out the factors 4 first, the bad numbers disappear. That's the first half of the alternative.

### About the code

#### Can you make the table smaller?

**What they are testing:** whether you know what is really needed.

**How to reason:** first think about the size of the stored values, then about what can be computed again.

**What I say:** "Because of a ≤ b, a is at most 2236. So a + 1 fits into a `short`, and the table has 20 MB instead of 40. I could go down to one bit per value and store only whether a pair exists. After the search I'd find the pair for v again with a loop over a. That's about 1.25 MB."

**Nuance:** the smaller table also fits better into the cache of the processor. But for this task 40 MB are fine, and the `int` version is easier to read.

## 10. Follow-up questions the interviewer might ask

**"What is the smallest number of squares for n?"**
It is 1 if n is a square, 2 if the table has a pair for n, 4 if n has the form 4^k · (8m + 7), and 3 otherwise. O(√n) time without a table, O(1) space. [[nc-perfect-squares|Perfect Squares]] asks this.

**"Only two squares are allowed. Find them or say that it's impossible."**
Use two pointers from 0 and √n. O(√n) time, O(1) space. Now there may be no answer, so the loop must end when the pointers meet.

**"How many answers are there for n?"**
Store the number of pairs for each value instead of one pair. Then add up count[v] · count[n − v] over all v. O(n) time and space, if the order is counted in a fixed way, for example all ordered pairs. Use `long`.

**"One number with n = 10^12."**
The table is too large. Take out the fours and use the theorem about three squares. Each b costs up to 10^6 pointer steps, and the squares need `long`. In my counts b was small, but for this size that is an expectation and not a proof. O(1) space.

**"The numbers must be different from each other."**
Then an answer may not exist, for example for 7. A table with one pair per value is not enough, as the pairs can overlap. For a single number you can go back to three loops with a < b < c < d. O(n · √n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the largest square each time.** For 23 this takes 4, 2, 1, 1 and leaves 1 (verified). The same happens for 32, 43, 48 and 56.
- **Testing only a few random numbers.** The three loops look perfect with them. The slow numbers are rare: multiples of high powers of 4.
- **Thinking that three squares are enough.** With a = 0 fixed, the alternative never ended for 7 and for 15 (verified, stopped after 6 seconds).
- **Comparing the output with the example.** `0 1 2 5` for 30 is as right as `1 2 3 4`.

### Implementation mistakes

> [!MISTAKE] Storing a instead of a + 1
> Then the pairs with a = 0 look like empty places. For n = 1 and n = 5 the program ends with an `ArrayIndexOutOfBoundsException` (verified). For n = 7 it prints the right answer by luck, because that answer has no 0.

- **Forgetting n = 0 when taking out fours.** 0 is divisible by 4 for ever. Without `n > 0` the program never ended (verified, stopped after 6 seconds).
- **Forgetting the scale.** For 28 the alternative then prints `1 1 1 2`, which is an answer for 7 (verified).
- **A new table of size 10^7 for every test.** With 1000 tests that is 10^10 places to fill. Use the largest n of the input.
- **Trusting `Math.sqrt` without a check.** Compare `d * d == rest` with whole numbers. A root like 2.45 is cut to 2, and only the check tells you that 6 isn't a square.

## 12. Pattern recognition

**The pattern:** split a sum of four parts into two sums of two parts. Store all sums of two, and look for two entries that fit together.

**Signals in the problem statement:**

- A sum of four numbers from a small family is asked.
- Any answer is accepted.
- The sum of all n is limited, so a table with n places is allowed.
- The inner loops only depend on one number, the rest.

**Related problems in this list:**

- [[cses-sum-of-four-values|Sum of Four Values]]: the same split, with given values and a hash map.
- [[nc-4sum|4Sum]]: all different answers are needed, so sorting and two pointers fit better.
- [[nc-perfect-squares|Perfect Squares]]: the smallest number of squares for n.
- [[cses-triangle-number-sums|Triangle Number Sums]]: a similar theorem, with at most three triangle numbers.
- [[cses-sum-of-two-values|Sum of Two Values]]: the basic step, looking up the missing part.

**Takeaway:** when the inner loops ask the same yes/no question many times, count how many different questions exist. If they fit into an array, answer each of them once.

## 13. 60-second revision card

**Key insight:** four squares are two pairs. Both v and n − v must be sums of two squares, and one table answers this for all values.

**Invariant:** `table[v]` is 0 if v isn't a sum of two squares. Otherwise it is a + 1 for one pair with a² + b² = v.

**Complexity:** O(max + S) time, where S is the sum of all n; O(max) space, 40 MB for 10^7.

**Code skeleton:**

```java title="Sum of Four Squares with a table of pairs"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 1001 short numbers
        int[] numbers = new int[in.nextInt()];
        int max = 0;
        for (int k = 0; k < numbers.length; k++) max = Math.max(max, numbers[k] = in.nextInt());

        int[] table = new int[max + 1];                     // a + 1 for a*a + b*b, or 0
        for (int a = 0; 2 * a * a <= max; a++) {
            for (int b = a; a * a + b * b <= max; b++) table[a * a + b * b] = a + 1;
        }
        StringBuilder out = new StringBuilder();
        for (int n : numbers) {
            int v = 0;
            while (table[v] == 0 || table[n - v] == 0) v++;
            out.append(pair(v, table[v] - 1)).append(' ').append(pair(n - v, table[n - v] - 1)).append('\n');
        }
        System.out.print(out);
    }

    static String pair(int v, int a) {
        return a + " " + (int) Math.sqrt(v - a * a);
    }
}
```

**Main traps:**

- Store a + 1, because a can be 0.
- One table for all tests, with the size of the largest n.
- The largest square first is wrong: 23.
- Check your output by adding up the squares.

**What to say in one breath:** "I split the four squares into two pairs. For every value up to the largest n I store one pair of squares that gives it. Then I go through v from 0 until v and n − v both have a pair. Lagrange's theorem says that this happens at n / 2 or before. So everything is linear, and the table is built once."
