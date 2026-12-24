---
problemId: cses-xor-pyramid-peak
title: Xor Pyramid Peak
source: cses
sourceUrl: https://cses.fi/problemset/task/2419
difficulty: medium
patterns: [bit-manipulation, combinatorics, contribution-technique, mathematics]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a13-powers-of-two, a9-combinations, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get n numbers. They are the bottom row of a pyramid. In the row above, there is one number between each two neighbours: the XOR of these two. So each row has one number less than the row below it. The last row, at the top, has one number. Print that number.

XOR compares two numbers bit by bit. The result has a 1 where the two bits are different, and a 0 where they are equal. For example, 2 XOR 10 is `0010` XOR `1010` = `1000`, which is 8.

**Example 1** (the CSES example)

- Input: `8`, then `2 10 5 12 9 5 1 5`
- Output: `9`

The statement shows a picture of a pyramid. This is my own drawing for the example:

```text
                                9
                             15    6
                           4   11   13
                        11   15    4    9
                      1   10    5    1    8
                   7    6   12    9    8    0
                8   15    9    5   12    4    4
             2   10    5   12    9    5    1    5     the input
```

In the second row from the bottom, 8 is 2 XOR 10, and 15 is 10 XOR 5. At the top, 9 is 15 XOR 6.

**Example 2** (an extra example)

- Input: `6`, then `3 1 4 1 5 9`
- Output: `14`
- Why: the rows above the input are `2 5 5 4 12`, `7 0 1 8`, `7 1 9`, `6 8` and `14`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a_i ≤ 10^9 for each number of the bottom row.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow program takes two minutes to write. The interesting part is a question about single numbers of the bottom row.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the program that builds the pyramid. Count its steps for n = 200,000.
3. Draw a pyramid with the letters a, b, c, d, e at the bottom instead of numbers. Write down which letters are left at the top.
4. Do the same for 2, 3 and 4 letters. Look for a rule.
5. Test your rule with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With three letters, the top is (a XOR b) XOR (b XOR c). What happens to b? In general, a bottom number can arrive at the top several times. When does it make a difference, and when does it disappear?

> [!HINT] Hint 2: the kind of tool you need
> Count the ways from one bottom place to the top. Each way is a sequence of n − 1 steps, up-left or up-right. The number of ways is a binomial coefficient. You don't need its value. You need to know whether it is odd. Write n − 1 and the places in binary.

> [!HINT] Hint 3: almost the whole plan
> Count the places from 0. The number at place i matters exactly if every 1 in the binary form of i is also a 1 in the binary form of n − 1. In Java that is the test (i & (n − 1)) == i. The answer is the XOR of all numbers that pass this test. One loop is enough. To prove it, look at what happens if you go up 1, 2, 4, 8, … rows at once.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 9 and Example 2 gives 14
- [ ] n = 1 prints the number itself
- [ ] For n = 5, only the first and the last number matter, and I can say why
- [ ] For n = 8, all numbers matter
- [ ] n = 200,000 needs far less than a second

## 3. Interview script: understand the problem (≈3 min)

**Me:** I build the rows from the bottom to the top, and only the last number is asked?

**Interviewer:** Only the last one.

**Me:** So the pyramid has n rows. Let me do a small one by hand, with letters instead of numbers, so that I can see what happens to each of them.

```text
three letters                four letters

        a^c                         a^b^c^d
     a^b   b^c                   a^c     b^d
    a    b    c               a^b    b^c    c^d
                             a     b     c     d
```

**Me:** With three letters, b comes from both sides, and b XOR b is 0. So b disappears. With four letters, everything is there: b arrives three times, and three times is the same as once.

**Interviewer:** So what do you need to know about a bottom number?

**Me:** Not its value. I need to know how often it arrives at the top, and only whether that is odd or even. An even number of copies cancels, an odd number leaves one copy.

**Interviewer:** Is that allowed? The order in which you combine them is fixed by the pyramid.

**Me:** XOR doesn't care about the order or the brackets. So I may collect equal numbers first.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | The full pyramid has n(n − 1)/2 ≈ 2 · 10^10 numbers above the input. Building all of them is too slow. |
| 1 ≤ a_i ≤ 10^9 | 10^9 is below 2^30. XOR never creates a higher bit, so every number stays below 2^30 and fits into an `int`. |
| Time limit 1 s | There are 200,000 numbers to read. One pass over them is the target. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the number at the top is printed | I don't have to store the rows. |
| n = 1 means that the input is the top | The only number is printed. No special case should be needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be spread over several lines | I read them one after another, so it doesn't matter. |
| The answer can be 0 or larger than 10^9 | 5 XOR 5 is 0, and 1000000000 XOR 1 is 1000000001. The limit is for the input only. |

### Edge cases I will keep in mind

- One number: `7`.
- Two numbers: `6 3`.
- All numbers equal: `5 5 5`.
- n is a power of two: `8 1 2 4`.
- n is one more than a power of two: `8 1 2 4 3`.
- A result above 10^9: `1000000000 1`.
- The largest n, 200,000.

## 4. Think out loud: from first idea to best solution

> "Building the pyramid is n²/2 steps. I ask instead how often each bottom number arrives at the top. The number of ways is a binomial coefficient, and I need only its parity, so whether it is odd or even. Pascal's triangle gives that, but it's a triangle with n²/2 cells again. With the factorial formula I can get the parity from counting factors of two. And at the end, there's a test with one bit operation."

In this whole page, places are counted from 0. So the bottom row is a[0], …, a[n − 1]. To go from the bottom to the top, I go up m = n − 1 rows.

### Approach 1: Build the pyramid (too slow)

#### What I say out loud

> "I do what the statement says. I keep one row, and replace it by the row above, until one number is left."

#### Intuition

A number depends only on the two numbers below it. So I need only one row at a time. I can even write the new row over the old one, from left to right.

```text
old row       3   1   4   1   5   9
              |  /|  /|  /|  /|  /
              | / | / | / | / | /
new row       2   5   5   4   12  (9)       the last place is not used now
```

Place i of the new row needs the old places i and i + 1. When I write place i, place i + 1 still has its old value. So nothing gets lost.

#### Algorithm

1. Read the row. Its size is n.
2. While the size is more than 1: for i from left to right, set `row[i] = row[i] ^ row[i + 1]`. Then the size is one less.
3. Print `row[0]`.

#### Why it is correct

After each round, the first places of the array hold the next row of the pyramid, exactly as the statement defines it. After n − 1 rounds, one number is left, and that is the top.

#### Dry run

Example 2. Each line is the row at the start of a round.

| size | Row | What happens |
|---|---|---|
| 6 | 3 1 4 1 5 9 | the input; five XORs give the next row |
| 5 | 2 5 5 4 12 | 3^1, 1^4, 4^1, 1^5, 5^9 |
| 4 | 7 0 1 8 | 2^5, 5^5, 5^4, 4^12 |
| 3 | 7 1 9 | 7^0, 0^1, 1^8 |
| 2 | 6 8 | 7^1, 1^9 |
| 1 | 14 | 6^8; one number is left, so the loop ends |

It prints 14. That took 5 + 4 + 3 + 2 + 1 = 15 XORs.

#### Java code

```java title="Approach 1: build the pyramid (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        climb(row);
        System.out.println(row[0]);
    }

    /** Replaces the row by the one above it, until one number is left in row[0]. */
    static void climb(int[] row) {
        for (int size = row.length; size > 1; size--) {
            for (int i = 0; i + 1 < size; i++) row[i] ^= row[i + 1];    // row[i + 1] is still the old one
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another. For 200,000 numbers it is much faster than `Scanner`.

#### Time complexity

**O(n²).** The rounds have n − 1, n − 2, …, 1 steps, which is n(n − 1)/2 together. For n = 200,000 that is 19,999,900,000 XORs. By the rough rule of 10^8 simple steps per second, this takes minutes. This loop is unusually friendly to the processor, and on my laptop the program needed about 3.6 seconds (three runs, JDK 17, with the start of the JVM). That is still far above the limit.

#### Space complexity

**O(n)** for the row. Besides the input, nothing is stored.

#### The bridge to the next approach

> "I compute 20 billion numbers in between, and nobody asks for them. In the drawing with letters, the top was a XOR of some of the letters. Which letters these are does not depend on the values. So let me find out how often each place arrives at the top."

### Approach 2: Count the ways with Pascal's triangle (too slow)

#### What I say out loud

> "A bottom number reaches the top on several ways. In each step it goes up-left or up-right. Place i is i places away from the left edge, so it needs exactly i steps to the left out of n − 1 steps. The number of ways is 'n − 1 choose i'. If it's odd, the number stays. If it's even, it cancels. Pascal's triangle gives me these numbers, and I keep only odd or even."

#### Intuition

**The ways.** Take Example 2, with n = 6, so there are m = 5 steps to the top. The number at place 1 must end at the left edge. Going up-left moves it one place to the left. Going up-right keeps its place number. So exactly one of the five steps is up-left. It can be any of the five, so there are 5 ways.

In general, place i has "m choose i" ways, written C(m, i). This is the number of ways to choose which i of the m steps go up-left. See [[a9-combinations|Combinations]].

**Odd or even.** These numbers are the rows of **Pascal's triangle**: each number is the sum of the two numbers above it. A sum is odd if exactly one of the two is odd. That is XOR again, now for the words "odd" and "even". So I can build the triangle with 1 for odd and 0 for even:

```text
m = 0    1                                 1
m = 1    1  1                              1  1
m = 2    1  2  1                           1  0  1
m = 3    1  3  3  1                        1  1  1  1
m = 4    1  4  6  4  1                     1  0  0  0  1
m = 5    1  5 10 10  5  1                  1  1  0  0  1  1
m = 6    1  6 15 20 15  6  1               1  0  1  0  1  0  1
m = 7    1  7 21 35 35 21  7  1            1  1  1  1  1  1  1  1

         the numbers                       odd = 1, even = 0
```

Look at the row m = 5. The places 0, 1, 4 and 5 are odd. So the top of Example 2 is 3 ^ 1 ^ 5 ^ 9 = 14. And in the row m = 7 all are odd, so in Example 1 all eight numbers count. Keep the right picture in mind, because its pattern will matter: rows 1, 3 and 7 are full, and rows 2 and 4 are nearly empty.

#### Algorithm

1. Start with the row for m = 0: only place 0 is odd.
2. For r from 1 to n − 1, turn the row r − 1 into the row r: `odd[i] = odd[i] ^ odd[i - 1]`. Go from right to left, so that `odd[i - 1]` still belongs to the old row.
3. XOR all a[i] with `odd[i]`. Print the result.

#### Why it is correct

**The count is right.** Unfold the definition of the top: it is the XOR of the two numbers below, each of these is the XOR of its two numbers below, and so on down to the bottom. In this large expression, a[i] appears once for each way from place i to the top. There are C(m, i) ways.

**The parity is enough.** The order of an XOR doesn't matter, so I can put all copies of a[i] together. Two copies give 0, and 0 changes nothing. So an even number of copies disappears, and an odd number is worth one copy.

**The triangle is right.** C(r, i) = C(r − 1, i) + C(r − 1, i − 1). The page [[cses-binomial-coefficients|Binomial Coefficients]] explains why.

#### Dry run

Example 2. First the rows of the triangle, as the code builds them:

| r | `odd` (1 = true) |
|---|---|
| start | 1 0 0 0 0 0 |
| 1 | 1 1 0 0 0 0 |
| 2 | 1 0 1 0 0 0 |
| 3 | 1 1 1 1 0 0 |
| 4 | 1 0 0 0 1 0 |
| 5 | 1 1 0 0 1 1 |

Then the loop over the numbers:

| i | a[i] | `odd[i]` | `peak` |
|---|---|---|---|
| 0 | 3 | true | 3 |
| 1 | 1 | true | 2 |
| 2 | 4 | false: 10 ways, all copies cancel | 2 |
| 3 | 1 | false: 10 ways | 2 |
| 4 | 5 | true: 5 ways, one copy is left | 7 |
| 5 | 9 | true | 14 |

#### Java code

```java title="Approach 2: Pascal's triangle, odd or even (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        boolean[] odd = oddPaths(n);
        int peak = 0;
        for (int i = 0; i < n; i++) if (odd[i]) peak ^= a[i];
        System.out.println(peak);
    }

    /** Row n - 1 of Pascal's triangle: odd[i] says whether n - 1 choose i is an odd number. */
    static boolean[] oddPaths(int n) {
        boolean[] odd = new boolean[n];
        odd[0] = true;                                      // row 0: one number, the 1
        for (int r = 1; r < n; r++) {
            for (int i = r; i >= 1; i--) odd[i] ^= odd[i - 1];          // odd[i - 1] is still from row r - 1
        }
        return odd;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** Row r has r steps, again n(n − 1)/2 in total. For n = 200,000 this program took about 17 seconds on my laptop, so it is even slower than the first one. The idea is better, the running time is not yet.

#### Space complexity

**O(n)**: the numbers and one row of `boolean`.

#### The bridge to the next approach

> "I build a whole triangle but use only its last row. There's a formula for one entry: m! / (i! · (m − i)!). The factorials are gigantic, but I don't need their values. A number is odd if 2 doesn't divide it. So for each factorial I count only how often 2 divides it."

### Approach 3: Count the factors of two in the factorials

#### What I say out loud

> "C(m, i) is m! divided by i! and by (m − i)!. If I know how often 2 divides each factorial, I subtract, and I know how often 2 divides C(m, i). If that's zero times, it's odd. A table for all factorials takes one pass."

#### Intuition

i! is 1 · 2 · … · i. How often does 2 divide it? I add up how often 2 divides each factor. The factor 6 = 2 · 3 gives one two, the factor 4 = 2 · 2 gives two, and odd factors give none.

```text
factor             1    2    3    4    5
twos in it         0    1    0    2    0
twos in i!         0    1    1    3    3        i = 1 .. 5

C(5, 2) = 5! / (2! * 3!)      3 - 1 - 1 = 1     even   (it is 10)
C(5, 4) = 5! / (4! * 1!)      3 - 3 - 0 = 0     odd    (it is 5)
```

In binary, the number of twos in a number is the number of zeros at its end. For 12 = `1100` it is 2. Java has `Integer.numberOfTrailingZeros` for that.

#### Algorithm

1. `twos[0] = 0`. For i ≥ 1: `twos[i] = twos[i - 1] + numberOfTrailingZeros(i)`.
2. For each place i: `left = twos[m] - twos[i] - twos[m - i]`, with m = n − 1.
3. If `left` is 0, XOR a[i] into the result.

#### Why it is correct

When two numbers are multiplied, their counts of twos are added. When one is divided by the other without a remainder, the counts are subtracted. So `left` is the count of twos in C(m, i). It is never negative, because C(m, i) is a whole number. A number is odd exactly if this count is 0. The rest is as in Approach 2.

#### Dry run

Example 2, m = 5. The table is `twos` = 0 0 1 1 3 3.

| i | `twos[5]` | `twos[i]` | `twos[5 - i]` | `left` | a[i] | `peak` |
|---|---|---|---|---|---|---|
| 0 | 3 | 0 | 3 | 0, odd | 3 | 3 |
| 1 | 3 | 0 | 3 | 0, odd | 1 | 2 |
| 2 | 3 | 1 | 1 | 1, even | 4 | 2 |
| 3 | 3 | 1 | 1 | 1, even | 1 | 2 |
| 4 | 3 | 3 | 0 | 0, odd | 5 | 7 |
| 5 | 3 | 3 | 0 | 0, odd | 9 | 14 |

#### Java code

```java title="Approach 3: count the factors of two"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        int[] twos = new int[n];                            // twos[i] = how often 2 divides i!
        for (int i = 1; i < n; i++) twos[i] = twos[i - 1] + Integer.numberOfTrailingZeros(i);

        int peak = 0;
        for (int i = 0; i < n; i++) {
            int left = twos[n - 1] - twos[i] - twos[n - 1 - i];         // how often 2 divides (n - 1 choose i)
            if (left == 0) peak ^= a[i];
        }
        System.out.println(peak);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** One pass for the table and one pass for the answer. For n = 200,000 these are 400,000 short rounds.

#### Space complexity

**O(n)** for the table and the numbers. The largest entry is `twos[199999]` = 199,988, so `int` is more than enough.

#### The bridge to the next approach

> "This is fast enough, and I could stop here. But the pattern in the triangle bothers me. The rows 1, 3 and 7 are full. In binary these are 1, 11 and 111. Row 5 is 101, and its odd places are 0, 1, 4, 5: in binary 000, 001, 100, 101. These are exactly the numbers that have a 1 only where 101 has a 1. If that's always true, I need no table at all."

### Approach 4: One bit test per number (recommended)

#### What I say out loud

> "The number at place i counts exactly if each 1-bit of i is also a 1-bit of n − 1. I can prove it with the pyramid itself. If I go up 2 rows, the middle number cancels, and I get a[i] XOR a[i + 2]. If I do that twice, the middle cancels again, and I get a[i] XOR a[i + 4]. So a jump over 1, 2, 4, 8, … rows combines only two numbers. I split n − 1 into powers of two and make these jumps."

#### Intuition

**A jump over two rows.** The row above is a[i] ^ a[i + 1]. One more row up:

```text
                 a^c                        go up 2:  place i  and  i + 2
              a^b   b^c
            a     b     c

going up 2 rows, and then 2 rows again:

    (a ^ c)  ^  (c ^ e)   =   a ^ e         go up 4:  place i  and  i + 4
```

The letter in the middle is always there twice, so it cancels. In the same way, 4 and 4 give 8, and so on. **Going up 2^t rows combines the places i and i + 2^t, and nothing else.** That is also why the rows 2 and 4 of the triangle are nearly empty.

**Split the way to the top.** In Example 2 there are 5 = 4 + 1 rows to go. So I go up 1 row, and then 4 rows at once.

```mermaid title="Example 2: up 1 row, then up 4 rows"
flowchart BT
    A0["a[0] = 3"] --> R0["place 0: 2"]
    A1["a[1] = 1"] --> R0
    A4["a[4] = 5"] --> R4["place 4: 12"]
    A5["a[5] = 9"] --> R4
    R0 --> T["top: 14"]
    R4 --> T
```

Notice which bottom places take part. Read the picture from the top: for the jump of 4, the place is either 0 or 0 + 4. For the jump of 1, another 1 is added or not. So the places are the sums 0, 1, 4 and 4 + 1. Each is a choice of some of the powers of two that make up 5.

**In binary**, 5 is `101`. A choice of some of its ones gives `000`, `001`, `100` or `101`. Such a number is called a **submask** of `101`: it has a 1 only where `101` has a 1.

```text
n - 1       1 0 1          n - 1       1 0 1
i = 4       1 0 0          i = 3       0 1 1
i & (n-1)   1 0 0  = i     i & (n-1)   0 0 1  not i

place 4 counts             place 3 does not count
```

The operator `&` keeps the bits that are 1 in both numbers. If it changes nothing in i, then no 1 of i was outside. More on this in [[a13-and-or-xor|AND, OR, XOR]].

#### Algorithm

1. Read n. Start with `peak = 0`.
2. For i from 0 to n − 1, read the next number. If `(i & (n - 1)) == i`, XOR it into `peak`.
3. Print `peak`.

#### Why it is correct

**Step 1: a jump of 2^t rows.** Claim: the number 2^t rows above place i is (number at place i) ^ (number at place i + 2^t). I prove it by doubling.

- For 2^0 = 1 row, this is the definition of the pyramid.
- Assume that it's true for jumps of size s. Two such jumps are one jump over 2s rows. The first jump gives x_i ^ x_{i+s} at place i, and x_{i+s} ^ x_{i+2s} at place i + s. The second jump combines these two places. The term x_{i+s} is there twice and cancels. What is left is x_i ^ x_{i+2s}. So the claim is true for 2s.

**Step 2: all the way up.** Every number n − 1 is a sum of different powers of two, which its binary form shows. I make one jump for each of them. In the top number, each jump gives a choice: keep the place, or add the power of two. So the top is the XOR of all a[i] where i is a sum of some of these powers. Two different choices give two different sums, because every number has only one binary form. So no a[i] is there twice, and nothing cancels any more.

These places i are exactly the submasks of n − 1, and the code tests that.

**What this says about Pascal's triangle.** Approach 2 told me that a[i] counts exactly if C(m, i) is odd. Now I know that it counts exactly if i is a submask of m. Both are true for any numbers a[i]. So C(m, i) is odd exactly if i is a submask of m. This is a special case of **Lucas's theorem**. The theorem works for every prime p: write m and i in base p. Then C(m, i) and the product of the binomial coefficients of the single digits have the same remainder modulo p. For p = 2, a digit pair gives C(0, 1) = 0 if i has a 1 where m has a 0. All other pairs give 1. I proved only the case p = 2 here.

**The 30-second version to say to the interviewer:**

> "Going up two rows gives a[i] XOR a[i + 2], because the middle number cancels. By doubling, going up 2^t rows gives a[i] XOR a[i + 2^t]. I split n − 1 into powers of two. For each of them, the place either stays or grows by that power. So the top is the XOR of the numbers whose place uses only the 1-bits of n − 1. That's one bit test per number, and I don't even need an array."

#### Dry run

Example 2, n − 1 = 5 = `101`.

| i | i in binary | `i & (n - 1)` | Equal to i? | Number read | `peak` |
|---|---|---|---|---|---|
| 0 | 000 | 000 | yes | 3 | 3 |
| 1 | 001 | 001 | yes | 1 | 2 |
| 2 | 010 | 000 | no: the 1 is outside | 4 | 2 |
| 3 | 011 | 001 | no: one 1 is outside | 1 | 2 |
| 4 | 100 | 100 | yes | 5 | 7 |
| 5 | 101 | 101 | yes | 9 | 14 |

It prints 14. Compare the column `peak` with the last two approaches: the same numbers were chosen.

#### Java code

```java title="Approach 4: one bit test per number (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int peak = 0;
        for (int i = 0; i < n; i++) {
            int value = read(in);
            if ((i & (n - 1)) == i) peak ^= value;          // every 1 of i is also in n - 1
        }
        System.out.println(peak);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Each number is read once and tested once. For n = 200,000 the whole program took about 0.06 seconds on my laptop, and most of that is the start of the JVM and the reading.

How many numbers are really used? If n − 1 has p ones in binary, there are 2^p submasks. For n = 200,000, n − 1 has 11 ones, so only 2,048 of the 200,000 numbers matter.

#### Space complexity

**O(1).** The numbers are used while they are read. No array is needed.

#### The bridge to the next approach

> "For the top this is the end: every number is read once anyway. But my proof used jumps of 1, 2, 4, … rows. I can also carry out these jumps. That is a little slower, but it gives me a whole row, and I don't need to know anything about binomial coefficients."

### Alternative: Really make the jumps

#### What I say out loud

> "I go up n − 1 rows, but not one by one. I split n − 1 into powers of two. For each power p, I replace the row by the one that is p rows higher: row[i] becomes row[i] XOR row[i + p]."

#### Intuition

This is Approach 1 with larger steps. Each jump costs one pass over the row, whether it is a jump over 1 row or over 65,536 rows. It is useful if you see the cancelling in the middle, but not the rule with the bits. It is also the main idea of [[cses-xor-pyramid-row|Xor Pyramid Row]].

```text
Example 2, 5 rows to go = 1 + 4

start         3   1   4   1   5   9       size 6
up 1 row      2   5   5   4  12           size 5
              |               |
              +-------+-------+
up 4 rows            14                   size 1
```

#### Algorithm

1. `steps = n - 1`, `size = n`.
2. For `jump` = 1, 2, 4, … up to `steps`: if this bit is set in `steps`, reduce `size` by `jump` and set `row[i] ^= row[i + jump]` for all i below `size`, from left to right.
3. Print `row[0]`.

#### Why it is correct

By step 1 of the last proof, each pass replaces the row by the one `jump` rows higher. The set bits of `steps` add up to `steps`, so at the end I am n − 1 rows above the bottom. Going from left to right, `row[i + jump]` was not yet changed when it is read.

#### Dry run

| Input | `jump` | `size` | Row afterwards |
|---|---|---|---|
| Example 2 | 1 | 5 | 2 5 5 4 12 |
| | 2 | | skipped, since 5 = `101` |
| | 4 | 1 | 14 |
| Example 1 | 1 | 7 | 8 15 9 5 12 4 4 |
| | 2 | 5 | 1 10 5 1 8 |
| | 4 | 1 | 9 |

The rows of Example 1 are really rows of the pyramid in section 1: the second and the fourth from the bottom, and the top.

#### Java code

```java title="Alternative: jumps over 1, 2, 4, … rows"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = read(in);
        int steps = n - 1, size = n;
        for (int jump = 1; jump <= steps; jump *= 2) {
            if ((steps & jump) == 0) continue;
            size -= jump;                                   // the row that is "jump" rows higher
            for (int i = 0; i < size; i++) row[i] ^= row[i + jump];
        }
        System.out.println(row[0]);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** There is at most one pass for each bit of n − 1. For n ≤ 200,000 that is at most 18 passes.

#### Space complexity

**O(n)** for the row.

## 5. Comparison table

n is the number of values in the bottom row. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build the pyramid | O(n²) | O(n²) | O(1) besides the row |
| 2. Pascal's triangle, odd or even | O(n²) | O(n²) | O(n) |
| 3. Factors of two in factorials | O(n) | O(n) | O(n) |
| 4. One bit test per number | O(n) | O(n) | O(1), no array at all |
| Alternative: jumps | O(n log n) | O(n log n) | O(1) besides the row |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build the pyramid | Follows the statement word by word | 2 · 10^10 steps | To check other programs on small inputs |
| 2. Pascal's triangle, odd or even | Shows which numbers matter | Not faster | As a step in the explanation |
| 3. Factors of two in factorials | Fast; needs only the formula for "choose" | A table, and a longer explanation | If you don't find the bit rule |
| 4. One bit test per number | Three lines, no memory | The rule needs a proof | The answer in an interview |
| Alternative: jumps | Easy to prove, gives whole rows | A factor of log n | If a row is asked, or if you see only the cancelling |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the slow way in one sentence. Then draw three letters, let the middle one cancel, and double the jump. The code follows from that.

**Is it optimal?** Up to a constant factor, yes, if the whole input has to be read. For n = 8, 16, 32, … every number matters, so in the worst case a correct program must look at all n numbers.

**When another one is better in practice:** if a whole row is needed, use the jumps.

**Where to stop:** if you have Approach 3 and can explain it, you have an O(n) solution. Go to Approach 4 only if there is time to say why it is true.

## 7. Interview script: code it and test it

### What I say while coding

> "I count places from 0. The rule is about the number of steps to the left, and the leftmost number needs 0 steps."

> "The mask is n − 1, not n. There are n rows, so n − 1 steps to the top."

> "I need brackets around `i & (n - 1)`. In Java, `==` binds more strongly than `&`, and without brackets it doesn't compile."

> "I don't store the numbers. I still have to read those that I don't use, because they stand between the others."

> "XOR never creates new high bits. So `int` is enough, although I combine up to 200,000 numbers."

### Testing out loud

**A normal case, Example 2:** n − 1 = 5 = `101`. The places 0, 1, 4 and 5 pass. `peak` goes 3, 2, 7, 14. It prints `14`. Correct.

**Example 1, n = 8:** n − 1 = 7 = `111`, so all places pass. `peak` goes 2, 8, 13, 1, 8, 13, 12, 9. It prints `9`. Correct.

**One number, `7`:** n − 1 = 0. Place 0 passes, since 0 & 0 = 0. It prints `7`. Correct.

**Two numbers, `6 3`:** n − 1 = 1. Both places pass, 6 ^ 3 = 5. It prints `5`. Correct.

**All equal, `5 5 5`:** n − 1 = 2 = `10`. The places 0 and 2 pass, place 1 does not. 5 ^ 5 = 0. It prints `0`. Correct: the row above has only zeros.

**A power of two, `8 1 2 4`:** n − 1 = 3 = `11`, all four pass. `peak` goes 8, 9, 11, 15. It prints `15`. Correct.

**One more than a power of two, `8 1 2 4 3`:** n − 1 = 4 = `100`. Only the places 0 and 4 pass, 8 ^ 3 = 11. It prints `11`. Correct: this is one jump over 4 rows.

**A result above 10^9, `1000000000 1`:** both pass, and it prints `1000000001`. Correct.

**The largest input:** with n = 200,000 random numbers, all programs on this page print the same answer. Approaches 1 and 2 are too slow for the limit, but they do finish.

**Official tests:** the site stores three small CSES tests for this problem, with n = 5, 8 and 10. All programs on this page pass them. I also compared all programs with a separate small pyramid program for every n up to 70 and for random inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Draw a pyramid with three and four letters |
| Slow way | 3 min | Row by row, 2 · 10^10 steps |
| Odd or even | 6 min | Number of ways, "n − 1 choose i", copies cancel |
| Bit rule | 10 min | Jumps of 1, 2, 4 rows, submasks of n − 1 |
| Code | 4 min | One loop |
| Test | 5 min | n = 1, 5, 6, 8 |
| Challenges and follow-ups | 11 min | Proof, whole rows, other operations |
| Reserve | 3 min | |

**Where the time should go:** into the reason why the middle cancels. The program itself has five lines.

**If you get stuck:**

1. Use letters and draw the pyramids for n = 2, 3, 4, 5. Write down which letters are left. For n = 5 it's only the first and the last.
2. If you see the pattern but not the proof, say so honestly. Test it with the slow program for small n, and then look for the proof with the jumps.
3. If you don't see any pattern, count the ways. "n − 1 choose i" leads to Approach 3, and that is a complete, fast solution.

## 9. Interviewer challenges

### About the idea

#### How do you know that nothing cancels at the end?

**What they are testing:** whether you noticed the last gap in the proof with the jumps.

**How to reason:** after all jumps, the top is the XOR of numbers a[i]. If the same i appeared twice, it would disappear.

**What I say:** "Each place i comes from a choice: for each jump, I take it into the sum or not. The jumps are different powers of two. Two different choices would give the same i only if one number had two binary forms, and that's impossible. So each i appears once."

**Nuance:** this is why I split into different powers. With 5 = 2 + 2 + 1, the two jumps of 2 give place i + 2 twice, and it would cancel.

#### You mention Lucas's theorem. Do you need it?

**What they are testing:** whether you can do without a name that you may have only memorised.

**How to reason:** separate what the proof uses from what it shows.

**What I say:** "No. My proof uses only that equal numbers cancel in an XOR. The statement about odd binomial coefficients is a result of it. If I knew Lucas's theorem, I could start from 'n − 1 choose i' and be done in one line."

**Nuance:** Lucas's theorem is about remainders modulo a prime. It says nothing directly about the remainder modulo 4, for example.

#### Does it work for other operations than XOR?

**What they are testing:** which property of XOR you really used.

**How to reason:** I used that the order doesn't matter, and that two equal numbers give 0.

**What I say:** "With addition, nothing cancels. Then each number counts C(n − 1, i) times, and I need the real binomial coefficients, usually modulo a prime. With AND or OR, repeated copies have no effect, so all numbers count, and the top is the AND or OR of the whole row."

**Nuance:** for AND, the claim is quick to see: every bottom number reaches the top on at least one way, and x & x = x.

### About the code

#### Can you list only the numbers that matter, without testing all n?

**What they are testing:** whether you know how to walk through submasks.

**How to reason:** the test throws away most places if n − 1 has few ones.

**What I say:** "Yes. Start with i = n − 1, and repeat i = (i − 1) & (n − 1) until I reach 0. That visits exactly the submasks. For n = 200,000 these are 2,048 instead of 200,000 places. But the input has to be read anyway, so for this program it saves nothing."

**Nuance:** if the numbers were stored on a disk or behind a service, it would help. [[cses-sos-bit-problem|SOS Bit Problem]] explains this walk.

## 10. Follow-up questions the interviewer might ask

**"What if I want the leftmost number of every row?"**
Row by row with this rule, each row has its own mask. All rows together share most of their work. O(n log n) time, O(n) space. See [[cses-xor-pyramid-diagonal|Xor Pyramid Diagonal]].

**"What if I want all numbers of one row?"**
Make the jumps of the alternative, and stop at that row. O(n log n) time, O(n) space. See [[cses-xor-pyramid-row|Xor Pyramid Row]].

**"Numbers of the bottom row change, and I ask for the top after each change."**
If place i is a submask of n − 1, set `peak ^= old ^ new`. Otherwise nothing happens. O(1) per change after O(n) preparation, and O(n) space for the current numbers.

**"The upper number is the sum of the two lower ones, modulo 10^9 + 7."**
Then the top is the sum of C(n − 1, i) · a[i]. With tables of factorials and their inverses, that is O(n) time and O(n) space. See [[cses-binomial-coefficients|Binomial Coefficients]].

**"The numbers come as a stream, and n is known only at the end."**
Then I can't decide at once which numbers count, because the mask n − 1 is missing. Store the numbers and run the loop at the end: O(n) time and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the XOR of the whole bottom row.** Example 1 even gives the right answer, because n − 1 = 7 has only ones. For Example 2 it gives 11 instead of 14 (verified). Never test only with n = 8.
- **Counting the ways and forgetting the parity.** The number of ways for the middle place is gigantic for n = 200,000. You need only odd or even.
- **Believing that few numbers matter, or many.** It depends on n − 1: for n = 131,072 all numbers matter, for n = 131,073 only two.

### Implementation mistakes

> [!MISTAKE] Using n instead of n − 1
> With `(i & n) == i`, Example 2 gives 2 instead of 14, and Example 1 gives 2 instead of 9 (verified). There are n rows, but only n − 1 steps.

- **Counting places from 1.** With i from 1 to n in the test, Example 2 gives 7 and Example 1 gives 12 (verified).
- **Testing `(i & (n - 1)) != 0`.** This asks for one common 1-bit, not for all of them. Example 2 gives 12 (verified).
- **Building Pascal's row from left to right in one array.** Then `odd[i - 1]` already belongs to the new row. Example 2 gives 2 instead of 14 (verified). Example 1 still gives 9, by luck.
- **Building the pyramid row from right to left.** The same mistake in Approach 1: Example 2 gives 2, and Example 1 gives 9 by luck again (verified).
- **Adding instead of XOR.** `peak += value` gives 18 for Example 2 (verified).

## 12. Pattern recognition

**The pattern:** don't simulate a process. Ask how often each input value arrives in the result. This is called the contribution technique. With XOR, only odd or even counts matter.

**Signals in the problem statement:**

- The result is built by many rounds of the same small rule.
- The operation doesn't care about order, and equal values cancel.
- Only one number of a huge structure is asked.
- n is far too large for the structure itself.

**Related problems in this list:**

- [[cses-xor-pyramid-diagonal|Xor Pyramid Diagonal]]: the same rule for the left edge of every row.
- [[cses-xor-pyramid-row|Xor Pyramid Row]]: the jumps over 1, 2, 4, … rows, for a whole row.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the real values of "a choose b", modulo a prime.
- [[cses-sos-bit-problem|SOS Bit Problem]]: more about submasks and how to add over them.
- [[nc-sum-of-all-subsets-xor-total|Sum of All Subsets XOR Total]]: also counts how often a bit arrives in the result.
- [[nc-single-number|Single Number]]: the smallest problem in which equal numbers cancel.
- [[cses-grid-paths-i|Grid Paths I]]: counting ways with two kinds of steps, the picture behind Pascal's triangle.

**Takeaway:** with XOR, ask "odd or even?". For Pascal's triangle, the answer is in the bits: C(m, i) is odd exactly if every 1 of i is also a 1 of m.

## 13. 60-second revision card

**Key insight:** going up 2^t rows gives a[i] ^ a[i + 2^t], because everything between cancels. So the top is the XOR of the a[i] where i uses only 1-bits of n − 1.

**Invariant:** after place i, `peak` is the XOR of all numbers read so far whose place is a submask of n − 1.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Xor Pyramid Peak in one loop"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int peak = 0;
        for (int i = 0; i < n; i++) {
            int value = read(in);
            if ((i & (n - 1)) == i) peak ^= value;
        }
        System.out.println(peak);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The mask is n − 1, and places start at 0.
- Brackets around `i & (n - 1)`.
- n = 8 hides mistakes, since all places count. Test with n = 6.

**What to say in one breath:** "Each bottom number arrives at the top 'n − 1 choose i' times, and with XOR only odd counts matter. Going up two rows cancels the middle, so by doubling, a jump of 2^t rows combines the places i and i + 2^t. Splitting n − 1 into powers of two, I see that place i counts exactly if its 1-bits are 1-bits of n − 1. One loop, one test, no array."
