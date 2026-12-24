---
problemId: cses-counting-necklaces
title: Counting Necklaces
source: cses
sourceUrl: https://cses.fi/problemset/task/2209
difficulty: hard
patterns: [mathematics, burnside, combinatorics, counting, number-theory]
relatedLessons: [a9-permutations, a1-time-complexity, a1-recursion, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A necklace is a closed ring of n pearls. Each pearl has one of m colours. You may rotate the ring. Two necklaces are the same if one can be rotated so that it looks like the other one. Turning the ring over, like in a mirror, isn't allowed. Count the different necklaces and print the count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4 3`
- Output: `24`
- Why: there are 3^4 = 81 ways to colour a row of four places. But a ring has no first pearl. For example, `red red red blue` and `red blue red red` are the same ring, read from different starting points. There are 24 different rings.

**Example 2** (an extra example)

- Input: `4 2`
- Output: `6`
- Why: with the colours A and B, the rings are AAAA, AAAB, AABB, ABAB, ABBB and BBBB.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Small rings on paper show the difficulty quickly.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down all 16 rows of four pearls with two colours. Put the rows that give the same ring together.
3. Look at the sizes of your groups. Why can't you divide 16 by 4?
4. Do the same for five pearls. What is different?
5. Test with both examples, with n = 1, with m = 1, and with n = m = 10^6 (905621449).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Most rings can be read as n different rows, one for each starting point. Some can't, such as ABAB. What do these rings have in common, and how does a rotation act on them?

> [!HINT] Hint 2: the kind of tool you need
> For each rotation, count the rows that look the same after it. The number of different rings is the average of these n counts. This fact is called Burnside's lemma. Don't forget the rotation by 0 places.

> [!HINT] Hint 3: almost the whole plan
> A row looks the same after a rotation by t places if place i and place i + t always have the same colour. Following these equal places leads you around closed loops. There are gcd(t, n) loops, where gcd is the greatest common divisor, and each loop can have any colour. So m^gcd(t, n) rows stay the same. Add this up for t = 1 to n and divide by n, by multiplying with the inverse of n modulo 10^9 + 7.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 24, Example 2 gives 6
- [ ] n = 1 with 7 colours gives 7
- [ ] m = 1 gives 1 for every n
- [ ] n = 7, m = 5 gives 11165
- [ ] I can explain why the average is a whole number

## 3. Interview script: understand the problem (≈3 min)

**Me:** Only rotations make two necklaces equal? If I turn a real necklace over, I see it mirrored.

**Interviewer:** Only rotations. Mirrored necklaces count as different, unless a rotation makes them equal.

**Me:** And not all colours have to be used?

**Interviewer:** Right. All pearls may have the same colour.

**Me:** Let me do four pearls and two colours. I read each ring from a starting point, clockwise. That gives a row of four letters. There are 2^4 = 16 rows. Rows of the same ring belong together.

```text
AAAA                                1 row
AAAB   AABA   ABAA   BAAA           4 rows
AABB   ABBA   BBAA   BAAB           4 rows
ABAB   BABA                         2 rows
ABBB   BBBA   BBAB   BABB           4 rows
BBBB                                1 row
                                   16 rows,  6 rings
```

**Me:** So the answer is 6. My first thought was to divide 16 by 4, because there are four starting points. That gives 4, which is wrong. ABAB has only two different rows, and AAAA only one.

**Interviewer:** So what has to be corrected?

**Me:** The rings that look the same from several starting points. I have to find a way to count them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | One cheap step per rotation is fine. A walk around the ring per rotation is not: that's 10^12. |
| m ≤ 10^6 | m^n is far too large to list. The powers are computed with remainders. |
| Only rotations count | There are exactly n rotations, from 0 to n − 1 places. |
| Modulo 10^9 + 7 | A prime larger than n, so I can divide by n with an inverse. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Turning over is not allowed | I don't need mirrored rows. |
| Not every colour must be used | Each place has m free choices. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The first number is n, the second one is m | `4 3` gives 24, but `3 4` also gives 24. So Example 1 doesn't show a mix-up! |
| Colours are fixed | AAAB and ABBB are different, even though they have the same pattern. |

### Edge cases I will keep in mind

- n = 1: one pearl, so the answer is m.
- m = 1: one colour, so the answer is 1.
- n is a prime number, for example 7: only rings of a single colour are special.
- n has many divisors, for example 12.
- n = m = 10^6: the largest input.

## 4. Think out loud: from first idea to best solution

> "Listing all rows works for tiny inputs. Dividing by n fails, because rings with a repeating pattern have fewer rows. I need a way to correct for them. There's a neat one: count the rows that each rotation leaves unchanged, and take the average. Then the question is how fast I can count these rows."

### Approach 1: List all rows, keep one per ring (too slow)

#### What I say out loud

> "I go through all m^n rows. To count each ring once, I choose one row of it as its representative: the one that comes first in the alphabet. So a row counts only if no rotation of it comes earlier."

#### Intuition

Rotating by one place leads from row to row. So the rows of a ring form a circle themselves:

```mermaid title="One arrow = rotate by one place, for 4 pearls and 2 colours (three of the six rings)"
flowchart LR
    A1["AAAB ✓"] --> A2["AABA"] --> A3["ABAA"] --> A4["BAAA"] --> A1
    B1["ABAB ✓"] --> B2["BABA"] --> B1
    C1["AAAA ✓"] --> C1
```

Notice the sizes of the circles: 4, 2 and 1. The check mark is on the row that comes first in the alphabet. Every circle has exactly one such row.

#### Algorithm

1. Go through all rows like a counter with n digits from 0 to m − 1.
2. For each row, compare it with its n − 1 rotations, place by place. If one of them comes earlier, skip the row.
3. Otherwise count it.

#### Why it is correct

Two rows belong to the same ring exactly if one is a rotation of the other. Among the different rows of a ring, one comes first. Only this one passes the test. So each ring is counted once.

#### Dry run

Example 2, n = 4 and m = 2, with 0 for A and 1 for B. Of the 16 rows, these six are kept:

| Kept row | Ring | total |
|---|---|---|
| 0000 | AAAA | 1 |
| 0001 | AAAB | 2 |
| 0011 | AABB | 3 |
| 0101 | ABAB | 4 |
| 0111 | ABBB | 5 |
| 1111 | BBBB | **6** |

For example, 0010 is skipped, because rotating by one place more gives 0100, and by three places gives 0001, which comes earlier. For Example 1, the same program keeps 24 of the 81 rows.

#### Java code

```java title="Approach 1: list all rows (only for small n and m)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        int[] color = new int[n];                               // the row 0, 0, ..., 0
        long total = 0;
        do {
            if (isSmallestTurn(color, m)) total++;
        } while (nextRow(color, m));
        System.out.println(total % 1_000_000_007);
    }

    /** Does no turn of the row come earlier in the order of the list? */
    static boolean isSmallestTurn(int[] color, int m) {
        int n = color.length;
        for (int turn = 1; turn < n; turn++) {
            for (int i = 0; i < n; i++) {
                int difference = color[(i + turn) % n] - color[i];
                if (difference < 0) return false;               // this turn comes earlier
                if (difference > 0) break;                      // this turn comes later
            }
        }
        return true;
    }

    /** Counts up like a number with n digits 0..m-1. Returns false after the last row. */
    static boolean nextRow(int[] color, int m) {
        int i = color.length - 1;
        while (i >= 0 && color[i] == m - 1) color[i--] = 0;
        if (i < 0) return false;
        color[i]++;
        return true;
    }
}
```

#### Time complexity

**O(m^n · n²)** in the worst case: for each row up to n − 1 rotations with up to n comparisons. Most comparisons end early. Already for n = m = 10 there are 10^10 rows.

#### Space complexity

**O(n)** for the current row.

#### The bridge to the next approach

> "The list has one entry per row, and that's hopeless. I'd like to calculate: rows divided by rows per ring. But the number of rows per ring isn't always n. It's smaller if the ring looks the same after a rotation by fewer than n places. So let me study the pairs 'this row looks the same after this rotation'."

### Approach 2: Average over all rotations, with loops found by walking (too slow)

#### What I say out loud

> "For each of the n rotations, I count the rows that it doesn't change. Then I add up these counts and divide by n. That gives the number of rings. The rows that a rotation doesn't change are easy to count: the places fall into loops, and all places in a loop must have the same colour."

#### Intuition

**A table with two ways to count.** Take four pearls and two colours again. I note for each row which rotations leave it unchanged. The rotation by 0 places is one of them. It changes nothing at all.

```text
ring    its rows                rotations that change nothing    pairs
AAAA    AAAA                    0, 1, 2, 3                        4
AAAB    AAAB AABA ABAA BAAA     0        for each row             4
AABB    AABB ABBA BBAA BAAB     0        for each row             4
ABAB    ABAB BABA               0, 2     for each row             4
ABBB    ABBB BBBA BBAB BABB     0        for each row             4
BBBB    BBBB                    0, 1, 2, 3                        4
                                                                 --
                                                                 24
```

Look at the last column: **each ring has exactly 4 pairs**. A ring with few rows has more rotations per row, and this evens out. So the number of rings is the number of pairs divided by 4: 24 / 4 = 6.

Now I count the same 24 pairs by rotation instead of by ring:

```text
rotation by 0    all 16 rows
rotation by 1    AAAA  BBBB                 2 rows
rotation by 2    AAAA  BBBB  ABAB  BABA     4 rows
rotation by 3    AAAA  BBBB                 2 rows
                                           24 pairs
```

That's the trick. The first way shows that the number of pairs is 4 times the answer. The second way lets me calculate the number of pairs without listing any rings. This is **Burnside's lemma**: the number of different things is the average number of rows that a rotation leaves unchanged.

**Counting for one rotation.** When does a row look the same after a rotation by t places? The pearl at place i must have the colour of the pearl at place i + t, for every i. (Places after the end start again at 0.) So I follow the jumps i → i + t → i + 2t → … until I'm back. All places on this way have the same colour. For six pearls and t = 2:

```mermaid title="n = 6, rotation by 2 places: two loops, so m · m rows stay the same"
flowchart LR
    P0((0)) --> P2((2)) --> P4((4)) --> P0
    P1((1)) --> P3((3)) --> P5((5)) --> P1
```

I may choose a colour for each loop, and nothing else. With m colours and 2 loops there are m² rows.

#### Algorithm

1. For each rotation t from 0 to n − 1: count the loops. Start at each place that hasn't been seen, and jump by t until you reach a seen place.
2. Add m^loops to the sum.
3. Divide the sum by n: multiply by the inverse of n, which is n^(p − 2) modulo the prime p = 10^9 + 7. [[cses-exponentiation-ii|Exponentiation II]] explains why (Fermat's theorem), and [[cses-binomial-coefficients|Binomial Coefficients]] uses it for dividing.

#### Why it is correct

**Each ring has exactly n pairs.** Take one row of the ring. Let d be the smallest number from 1 to n such that rotating by d places doesn't change the row. Such a d exists, because rotating by n places changes nothing.

- *Which rotations change nothing?* All multiples of d do nothing, since they repeat the rotation by d. No other rotation does. If t isn't a multiple of d, divide t by d. The remainder r is between 1 and d − 1. If rotating by t changed nothing, rotating by r wouldn't either. But d was the smallest one. In the same way, n itself must be a multiple of d. So among the n rotations, exactly n / d change nothing.
- *How many different rows does the ring have?* The rotations by 0, 1, …, d − 1 give d different rows. If the rotations by a and by b gave the same row, with a < b < d, then rotating by b − a would change nothing. That's again smaller than d. After d places, the rows repeat. So the ring has d rows.
- *All rows of the ring* have the same d, since each of them has the same number of different rotations.

So the ring has d · (n / d) = n pairs. Therefore, the number of pairs is n times the number of rings.

**The number of pairs by rotation.** A row is unchanged by the rotation if and only if the colours are constant on each loop. The loops don't overlap and cover all places. So there are m^loops such rows.

**The division.** The exact sum is a multiple of n. The number n is smaller than the prime p, so it has an inverse. Multiplying by it gives the remainder of the exact quotient.

#### Dry run

Example 1, n = 4, m = 3.

| Rotation | Loops of places | Number of loops | Unchanged rows | Sum |
|---|---|---|---|---|
| 0 | 0, 1, 2, 3 alone | 4 | 81 | 81 |
| 1 | 0 1 2 3 | 1 | 3 | 84 |
| 2 | 0 2 and 1 3 | 2 | 9 | 93 |
| 3 | 0 3 2 1 | 1 | 3 | 96 |

96 / 4 = **24**. For Example 2, the unchanged rows are 16, 2, 4, 2, and 24 / 4 = 6.

#### Java code

```java title="Approach 2: average over rotations, loops by walking (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        long sum = 0;
        for (int turn = 0; turn < n; turn++) {
            sum += power(m, loopsByWalking(n, turn));           // rows that this turn does not change
        }
        System.out.println(sum % MOD * power(n, MOD - 2) % MOD);
    }

    /** Into how many closed loops do the places fall if place i leads to place i + turn? */
    static int loopsByWalking(int n, int turn) {
        boolean[] seen = new boolean[n];
        int loops = 0;
        for (int start = 0; start < n; start++) {
            if (seen[start]) continue;
            loops++;
            for (int i = start; !seen[i]; i = (i + turn) % n) seen[i] = true;
        }
        return loops;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(n²)**: for each of the n rotations, every place is visited once. The fast powers add O(n log n). For n = 10^6 that is 10^12 visits, which is far too slow.

#### Space complexity

**O(n)** for the marks.

#### The bridge to the next approach

> "The exponential part is gone. What's slow is the walk along the loops, and I only need their number. Let me look at the numbers of loops for n = 6: the rotations 0 to 5 have 6, 1, 2, 3, 2, 1 loops. Rotation 4 has 2 loops, like rotation 2. That looks like the greatest common divisor of t and n."

### Approach 3: The number of loops is a gcd (recommended)

#### What I say out loud

> "All loops of one rotation have the same length. After k jumps by t places, I'm back if k · t is a multiple of n. The smallest such k is n divided by gcd(t, n). So the number of loops is gcd(t, n). The answer is the sum of m to the gcd(t, n), divided by n."

#### Intuition

The **greatest common divisor** gcd(a, b) is the largest number that divides both a and b. Here are all rotations for six pearls:

```text
t     loops                               number    gcd(t, 6)
1     0 1 2 3 4 5                            1          1
2     0 2 4 | 1 3 5                          2          2
3     0 3 | 1 4 | 2 5                        3          3
4     0 4 2 | 1 5 3                          2          2
5     0 5 4 3 2 1                            1          1
6     0 | 1 | 2 | 3 | 4 | 5                  6          6
```

Why does this fit? With jumps of 4 places in a ring of 6, you stay on the even places or on the odd ones, because both 4 and 6 are even. In general, each jump keeps the remainder of the place modulo g = gcd(t, n). So there are at least g loops. The proof below shows that there aren't more.

The rotation by n places is the same as the one by 0 places. I let t run from 1 to n, so that gcd(t, n) needs no special thought: gcd(n, n) = n.

#### Algorithm

1. Compute all powers m^0 to m^n modulo p, each from the one before it.
2. For each t from 1 to n, add `powers[gcd(t, n)]`.
3. Multiply the sum by the inverse of n.

The gcd comes from Euclid's algorithm: replace (a, b) by (b, a mod b) until b is 0. A common divisor of a and b also divides the remainder, and the other way round, so the gcd stays the same.

#### Why it is correct

The formula with the average was proved in Approach 2. What's left is the number of loops.

Start at any place. After k jumps, I have moved by k · t places. I'm back at the start if and only if k · t is a multiple of n. Let g = gcd(t, n), and write t = g · t' and n = g · n'. Then k · t is a multiple of n exactly if k · t' is a multiple of n'. The numbers t' and n' have no common divisor larger than 1, otherwise g wouldn't be the greatest. So k itself must be a multiple of n'. The smallest one is k = n' = n / g.

So every loop has n / g places, wherever I start. There are n places, so there are n / (n / g) = g loops.

**The 30-second version to say to the interviewer:**

> "I count pairs of a colouring and a rotation that leaves it unchanged. A necklace with d different rows is unchanged by n over d rotations for each row, so every necklace has exactly n pairs. So the answer is the number of pairs divided by n. This is Burnside's lemma. For the rotation by t, the places split into gcd(t, n) loops, and each loop has one colour. So the answer is the sum of m to the gcd(t, n), over all t, divided by n. The division is a modular inverse."

#### Dry run

Example 1, n = 4, m = 3. The powers are 1, 3, 9, 27, 81.

| turn | gcd(turn, 4) | powers[gcd] | sum |
|---|---|---|---|
| 1 | 1 | 3 | 3 |
| 2 | 2 | 9 | 12 |
| 3 | 1 | 3 | 15 |
| 4 | 4 | 81 | 96 |

96 divided by 4 is **24**. The program multiplies 96 by the inverse of 4 and gets the same.

#### Java code

```java title="Approach 3: the number of loops is a gcd (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        long[] powers = new long[n + 1];                        // powers[e] = m^e modulo MOD
        powers[0] = 1;
        for (int e = 1; e <= n; e++) powers[e] = powers[e - 1] * m % MOD;

        long sum = 0;
        for (int turn = 1; turn <= n; turn++) {
            sum += powers[gcd(turn, n)];                        // rows that this turn does not change
        }
        System.out.println(sum % MOD * power(n, MOD - 2) % MOD);    // divided by the number of turns
    }

    static int gcd(int a, int b) {
        while (b != 0) {
            int rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(n log n)** as a safe bound: n rotations with one gcd each, and Euclid's algorithm takes O(log n) steps. For n = 10^6, I counted 12,196,298 steps for all gcds together, at most 25 for one of them. The table of powers needs 10^6 multiplications. By the rough rule of 10^8 steps per second, this is some tenths of a second at the most.

On my laptop, the whole program took about 0.1 seconds for n = m = 10^6 (four runs with JDK 17, including the start of the JVM).

#### Space complexity

**O(n)** for the table of powers, 8 MB. With one fast power per rotation it would be O(1), but about 27 multiplications instead of one read.

#### The bridge to the next approach

> "This is my answer. One thing is still repeated: gcd(t, n) can only be a divisor of n. For n = 10^6 there are only 49 divisors, but I add a million terms. So I could count how often each divisor appears."

### Alternative: One term per divisor

#### What I say out loud

> "I group the rotations by their gcd. For a divisor d of n, the number of t with gcd(t, n) = d is the number of values up to n / d that have no common divisor with n / d. That's Euler's phi function."

#### Intuition

For n = 12, the gcds of t = 1 to 12 are:

```text
t      1   2   3   4   5   6   7   8   9  10  11  12
gcd    1   2   3   4   1   6   1   4   3   2   1  12

gcd 1:  1, 5, 7, 11      4 times  = phi(12)
gcd 2:  2, 10            2 times  = phi(6)
gcd 3:  3, 9             2 times  = phi(4)
gcd 4:  4, 8             2 times  = phi(3)
gcd 6:  6                1 time   = phi(2)
gcd 12: 12               1 time   = phi(1)
```

Here **phi(x)** is the number of values from 1 to x that have no common divisor with x except 1. For x = 6 these are 1 and 5, so phi(6) = 2.

#### Algorithm

1. Find the divisors of n by testing d up to √n. Each hit gives d and n / d.
2. For each divisor d, add phi(n / d) · m^d.
3. Multiply by the inverse of n.

phi(x) starts with x. For each prime p that divides x, take away the multiples of p: `result -= result / p`.

#### Why it is correct

gcd(t, n) = d means that t = d · s, with s ≤ n / d, and that s and n / d have no common divisor. (A common one, multiplied by d, would be a larger common divisor of t and n.) So there are phi(n / d) such t. Every t belongs to exactly one d.

For phi: a number has no common divisor with x if and only if no prime of x divides it. For each prime p of x, exactly the part 1 / p of the numbers left is a multiple of p. This is inclusion-exclusion written as a product, x · (1 − 1/p) · (1 − 1/q) · …, as on [[cses-prime-multiples|Prime Multiples]].

#### Dry run

Example 1, n = 4, m = 3. The loop finds the divisors in pairs.

| Divisor d | phi(4 / d) | 3^d | sum |
|---|---|---|---|
| 1 | phi(4) = 2 | 3 | 6 |
| 4 | phi(1) = 1 | 81 | 87 |
| 2 | phi(2) = 1 | 9 | 96 |

96 / 4 = **24**. The divisor 2 is its own partner, since 2 · 2 = 4, so it's added only once.

#### Java code

```java title="Alternative: one term per divisor"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        long sum = 0;
        for (int d = 1; d <= n / d; d++) {
            if (n % d != 0) continue;
            sum += phi(n / d) * power(m, d) % MOD;              // phi(n / d) turns have d loops
            if (d != n / d) sum += phi(d) * power(m, n / d) % MOD;
        }
        System.out.println(sum % MOD * power(n, MOD - 2) % MOD);
    }

    /** How many of 1..x have no common divisor with x except 1 (Euler's phi function). */
    static long phi(int x) {
        long result = x;
        for (int p = 2; p <= x / p; p++) {
            if (x % p != 0) continue;
            while (x % p == 0) x /= p;
            result -= result / p;                               // take away the multiples of the prime p
        }
        if (x > 1) result -= result / x;                        // one large prime is left
        return result;
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(D · √n)**, where D is the number of divisors of n. Finding the divisors takes √n steps, and each phi takes up to √n steps. For n ≤ 10^6, D is at most 240, so that's at most 240,000 steps, plus D fast powers.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "There's one more way that needs no lemma at all. It uses what I saw at the start: a ring with d different rows is a pattern of length d that repeats. So I can count the patterns by their length."

### Alternative: Count rings by their shortest pattern

#### What I say out loud

> "Each row has a smallest period d: after d places it repeats, and d is the smallest such number that divides n. A ring with period d has exactly d rows. So if I know how many rows have period d, I divide by d."

#### Intuition

For Example 2, the 16 rows fall into three classes:

```text
d = 1    A  B                        2 rows    2 / 1 = 2 rings
d = 2    AB  BA                      2 rows    2 / 2 = 1 ring
d = 4    all others                 12 rows   12 / 4 = 3 rings
                                                       6 rings
```

This repairs the wrong idea "divide 16 by 4": each class gets its own divisor.

#### Algorithm

1. For each divisor d of n, in increasing order: m^d rows repeat after d places.
2. Subtract the rows with a smaller period: `own[i]` for every smaller divisor that divides d.
3. Add the rest, divided by d, to the answer.

#### Why it is correct

The proof in Approach 2 showed that the smallest d divides n and that such a ring has d different rows. A row that repeats after d places is fixed by its first d places, so there are m^d of them. Its smallest period divides d, by the same argument with the remainder. So subtracting all smaller classes leaves the rows whose smallest period is exactly d.

#### Dry run

Example 1, n = 4, m = 3.

| d | m^d | Rows with smallest period d | Rings | total |
|---|---|---|---|---|
| 1 | 3 | 3 | 3 / 1 = 3 | 3 |
| 2 | 9 | 9 − 3 = 6 | 6 / 2 = 3 | 6 |
| 4 | 81 | 81 − 3 − 6 = 72 | 72 / 4 = 18 | **24** |

#### Java code

```java title="Alternative: count rings by their shortest pattern"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        int[] divisor = new int[n];
        long[] own = new long[n];                               // rows whose smallest period is divisor[i]
        int count = 0;
        long total = 0;
        for (int d = 1; d <= n; d++) {
            if (n % d != 0) continue;
            long rows = power(m, d);                            // all rows that repeat after d places
            for (int i = 0; i < count; i++) {
                if (d % divisor[i] == 0) rows += MOD - own[i];  // they already repeat earlier
            }
            divisor[count] = d;
            own[count] = rows % MOD;
            total += own[count] * power(d, MOD - 2) % MOD;      // d rows make one necklace
            count++;
        }
        System.out.println(total % MOD);
    }

    static long power(long base, long e) {
        long result = 1;
        for (long square = base; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(n + D² + D log p)**: one loop over the candidates for divisors, and each divisor looks at the smaller ones. With D ≤ 240 that's less than 30,000 pairs. The fast powers for the inverses have the exponent p − 2, with 30 bits.

#### Space complexity

**O(n)** as written, because the arrays have n places. Only D of them are used.

## 5. Comparison table

n = number of pearls, m = number of colours, D = number of divisors of n, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all rows (too slow) | O(m^n · n²) | O(m^n · n²) | O(n) |
| 2. Average, loops by walking (too slow) | O(n²) | O(n²) | O(n) |
| 3. Average, loops by gcd | O(n log n) | O(n log n) | O(n) |
| Alternative: one term per divisor | O(D · √n) | O(D · √n) | O(1) |
| Alternative: shortest pattern | O(n + D² + D log p) | O(n + D² + D log p) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all rows (too slow) | It is the definition | Ends at about a million rows | To check the others |
| 2. Average, loops by walking (too slow) | Works for any kind of symmetry, no formula needed | n² steps | If the moves are irregular and few |
| 3. Average, loops by gcd | Very short code | You must know or derive the lemma | The answer here |
| Alternative: one term per divisor | Very fast | Needs phi | If n is up to about 10^12, or for many questions |
| Alternative: shortest pattern | No lemma | Only for rotations | If you don't remember Burnside's lemma |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Prove the average with the table for four pearls, then the gcd. The code is a loop with one line.

**Is it optimal?** No. The version with divisors is much faster. For n ≤ 10^6, both are far below the limit, so I take the one with fewer places for mistakes.

**When another one is better in practice:** for a very large n, use the divisors. For other symmetries, such as turning a necklace over or rotating a cube, the lemma stays the same and only the loops change. Then walking along the loops, as in Approach 2, is a good first program.

**Where to stop:** after Approach 3. Say in one sentence that only the divisors of n matter.

## 7. Interview script: code it and test it

### What I say while coding

> "I fill the powers m^0 to m^n first. The exponent is a gcd, so it's at most n."

> "`turn` runs from 1 to n. The last one is the full rotation, which is the same as no rotation. If I forget it, all m^n rows of the identity are missing."

> "The sum has at most 10^6 terms below 10^9 + 7. So it fits into a `long` without a remainder in the loop."

> "At the end I must divide by n. The sum was reduced modulo p, so I multiply by the inverse, n to the power p − 2."

### Testing out loud

**The normal case, `4 3`:** traced above, 96 / 4. It prints `24`. Correct.

**n = 1, `1 7`:** one rotation, gcd(1, 1) = 1, so 7 / 1. It prints `7`. Correct.

**m = 1, `12 1`:** every power is 1, the sum is 12, and 12 / 12 = 1. It prints `1`. Correct.

**A prime n, `7 5`:** six rotations have gcd 1 and give 5 each. The seventh gives 5^7 = 78125. The sum is 78155, and 78155 / 7 = `11165`. Correct.

**Many divisors, `12 2`:** the gcds are 1, 2, 3, 4, 1, 6, 1, 4, 3, 2, 1, 12. The powers add up to 4224, and 4224 / 12 = `352`. Correct.

**The largest case, `1000000 1000000`:** it prints `905621449`, the same as the official test.

**Official tests:** the site stores all ten CSES tests. Approach 3 and both alternatives pass all of them. Approach 2 passes the seven with n up to 100, and Approach 1 the six with at most 78,125 rows. I didn't run them on the others. My own tests also compute the exact sum with big whole numbers for n up to 150 and check that it is divisible by n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Rotations only, the six rings for `4 2` |
| Why dividing fails | 4 min | AAAA and ABAB |
| Pairs of row and rotation | 10 min | The table, n pairs per ring |
| Loops | 7 min | n = 6 by hand, the gcd |
| Code | 5 min | Powers, gcd, inverse |
| Test | 4 min | `4 3`, n = 1, m = 1 |
| Challenges and follow-ups | 10 min | Proofs, turning over |
| Reserve | 2 min | |

**Where the time should go:** into the table of pairs. If you can show that each ring has n pairs, you have proved the lemma. Quoting its name is not enough for most interviewers.

**If you get stuck:**

1. If you can't remember the lemma, count rings by their shortest pattern. That needs only the idea that ABAB has two rows.
2. If you don't see the gcd, write the loops for n = 6 and look at the numbers 1, 2, 3, 2, 1, 6.
3. If your result is a strange large number, compute the exact sum for a small case. It must be divisible by n. If it isn't, a rotation is missing or wrong.

## 9. Interviewer challenges

### About the lemma

#### Why is the sum always divisible by n?

**What they are testing:** whether you know what the sum counts.

**How to reason:** the sum counts pairs. Sort the pairs by ring.

**What I say:** "Each ring contributes exactly n pairs. A ring with d different rows has n / d rotations that change nothing, for each of its rows. That's d times n / d. So the sum is n times the number of rings, and the quotient is a whole number."

**Nuance:** for a prime n this says that m^n + (n − 1) · m is divisible by n. So m^n − m is divisible by n too. That's Fermat's little theorem, proved by counting necklaces.

#### Why not divide m^n by n?

**What they are testing:** the main trap of the problem.

**How to reason:** find a ring with fewer than n rows.

**What I say:** "Because rings with a repeating pattern have fewer rows. For `4 3`, 81 / 4 isn't even a whole number. The lemma adds the missing part: the 15 extra pairs come from the rotations by 1, 2 and 3 places. 96 / 4 is 24."

**Nuance:** for large n and m the error is small compared to the answer, since most rows have no repetition. But the answer must be exact.

#### What changes if the necklace may be turned over?

**What they are testing:** whether you can use the lemma for other symmetries.

**How to reason:** there are more moves now. Count the loops for each new one.

**What I say:** "Then there are 2n moves: n rotations and n mirrorings, and I divide by 2n. A mirroring keeps the places on its axis and swaps the others in pairs. For an odd n, each axis goes through one pearl, so there are (n + 1) / 2 loops. For an even n, half of the axes go through two pearls, with n / 2 + 1 loops. The other half go between pearls, with n / 2 loops."

**Nuance:** I checked this formula against a list of all rows for n up to 8 and m up to 3. For six pearls and two colours, 14 rings become 13. But for four pearls and two colours it stays 6, so this case doesn't show the difference.

### About the code

#### Why can't you write `sum / n`?

**What they are testing:** division with remainders.

**How to reason:** the exact sum is a multiple of n. Is its remainder one too?

**What I say:** "The exact sum is divisible by n, but after `% MOD` it isn't any more in general. For small inputs nothing was cut off, so `sum / n` looks right. For `100 100` it prints 3856858, and the right answer is 703856863. With the inverse, I divide correctly inside the remainders."

**Nuance:** the inverse exists because n < p and p is a prime.

## 10. Follow-up questions the interviewer might ask

**"What if n is up to 10^12?"**
Then use one term per divisor. Finding all divisors by testing up to √n takes 10^6 steps. Compute phi from the prime factors of n, which are found once. n can now be larger than p. If n is a multiple of p, there is no inverse. Then compute the sum modulo n · p with larger numbers and divide exactly. About O(√n + D log n) time, O(D) space.

**"Neighbouring pearls must have different colours."**
Only the count per rotation changes. A row that is unchanged is given by a small ring of g = gcd(t, n) pearls, and this ring has (m − 1)^g + (−1)^g · (m − 1) proper colourings, for n ≥ 2. Then take the average. I checked this against a list for n up to 8. O(n log n) time, O(n) space.

**"Exactly k pearls are red, the others are blue."**
Each loop has n / g pearls of one colour. So k must be a multiple of n / g, and I choose which k · g / n of the g loops are red. The count for a rotation is C(g, k · g / n), or 0. O(n log n) time, O(n) space for the factorials.

**"Print one row for each necklace."**
The number of necklaces is the lower bound now. A recursion can build only the rows that are the first of their ring, without looking at all m^n rows. Its output has n letters per necklace. For small inputs, the test of Approach 1 is enough: O(m^n · n²) time, O(n) space.

**"Count square boards that may be rotated."**
There are four rotations, and the loops are squares of the board. That is [[cses-counting-grids|Counting Grids]]. O(log n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing m^n by n.** `4 3` gives 20 with a rounded division, `7 5` gives 11160 instead of 11165 (verified).
- **Forgetting the rotation by 0 places.** It has the largest count, m^n. Without it, `4 3` gives 750000009, and `1 7` gives 0 (verified).
- **Using the length of the loops instead of their number.** With n / gcd as the exponent, `4 3` gives 500000047 instead of 24 (verified).
- **Also joining mirrored rings.** The statement allows only rotations. For `4 3`, that would give 21 instead of 24.

### Implementation mistakes

> [!MISTAKE] Dividing a remainder with `/`
> `sum % MOD / n` prints the right answers for `4 3` and `7 5`. For `100 100` it prints `3856858` instead of 703856863 (verified). So the small tests don't find this bug.

- **Adding a divisor twice when n is a square number.** In the version with divisors, d and n / d can be equal. Without the check, `4 3` gives 250000028 (verified). `6 2` stays right.
- **Mixing up phi(d) and phi(n / d).** `6 2` gives 25 instead of 14 (verified).
- **Testing only `4 3`.** The input `3 4` has the same answer, 24. So use `4 2` (6) or `7 5` (11165) as well.
- **Computing the powers without remainders.** 10^6 to the power 4 no longer fits into a `long`.

## 12. Pattern recognition

**The pattern:** count things that are equal under some moves. The answer is the average number of arrangements that a move leaves unchanged (Burnside's lemma). For colourings, that's (number of colours)^(number of loops of the move).

**Signals in the problem statement:**

- "Two of them are the same if one can be rotated (turned, renumbered) into the other."
- A plain division by the number of moves gives a wrong or broken number.
- Repeating patterns are the special cases.

**Related problems in this list:**

- [[cses-counting-grids|Counting Grids]]: the same lemma with four rotations of a square board.
- [[cses-minimal-rotation|Minimal Rotation]]: finds the first row of a ring quickly.
- [[cses-finding-periods|Finding Periods]]: the periods of a string.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: another count that sorts pairs by their gcd.
- [[cses-common-divisors|Common Divisors]]: more about greatest common divisors.
- [[cses-exponentiation|Exponentiation]]: the fast power.

**Takeaway:** if equal things have different numbers of copies, don't divide. Count pairs of a thing and a move that doesn't change it. These pairs are evenly spread.

## 13. 60-second revision card

**Key insight:** every ring has exactly n pairs (row, rotation that leaves it unchanged). So rings = pairs / n. The rotation by t leaves m^gcd(t, n) rows unchanged.

**Invariant:** after the step for t, `sum` is the number of pairs with the rotations 1 to t, modulo p after the final remainder.

**Complexity:** O(n log n) time, O(n) space. With divisors and phi: O(D · √n) time.

**Code skeleton:**

```java title="Counting Necklaces with Burnside's lemma"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), m = in.nextInt();
        long[] powers = new long[n + 1];
        powers[0] = 1;
        for (int e = 1; e <= n; e++) powers[e] = powers[e - 1] * m % MOD;
        long sum = 0;
        for (int turn = 1; turn <= n; turn++) sum += powers[gcd(turn, n)];
        System.out.println(sum % MOD * power(n, MOD - 2) % MOD);
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static long power(long base, long e) {
        long result = 1;
        for (; e > 0; e >>= 1, base = base * base % MOD) if ((e & 1) == 1) result = result * base % MOD;
        return result;
    }
}
```

**Main traps:**

- Include the full rotation, with m^n rows.
- Divide with the inverse of n.
- The exponent is the number of loops, gcd(t, n).
- With divisors: don't add √n twice.

**What to say in one breath:** "Burnside: the number of necklaces is the average number of colourings that a rotation leaves unchanged. For the rotation by t, the places form gcd(t, n) loops, and each loop has one colour. So I sum m to the gcd(t, n) for t from 1 to n and multiply by the inverse of n."
