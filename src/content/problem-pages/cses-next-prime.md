---
problemId: cses-next-prime
title: Next Prime
source: cses
sourceUrl: https://cses.fi/problemset/task/3396
difficulty: medium
patterns: [mathematics, number-theory, primes, sieve, miller-rabin]
relatedLessons: [a1-time-complexity, a14-deriving-optimization, a14-edge-cases, a13-powers-of-two]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get up to 20 numbers. For each number n, print the smallest prime number that is larger than n. A **prime number** is a whole number above 1 that can be divided only by 1 and by itself. If n is a prime itself, it is not the answer, because the answer must come after it.

**Example 1** (the CSES example)

```text
Input     Output
5
1         2
2         3
3         5
42        43
1337      1361
```

After 3 comes 4, which is 2 · 2, and then the prime 5. After 1337 there are 23 numbers that are not prime, before 1361 is reached.

**Example 2** (an extra example)

```text
Input     Output
3
24        29
113       127
999983    1000003
```

The numbers 25, 26, 27 and 28 all have a divisor: 5, 2, 3 and 2. The number 113 is a prime itself, but the next one is only 127.

**What the problem statement guarantees**

- 1 ≤ t ≤ 20, where t is the number of tests.
- 1 ≤ n ≤ 10^12.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea "try the next number until it fits" is right. The question is how to check one number of the size 10^12 quickly enough.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the check directly from the definition. How many divisions does it need for a prime near 10^12?
3. Think about how many numbers you may have to check before a prime comes.
4. Reduce the number of divisions step by step. Which divisions could never give a new result?
5. Test with both examples, with 1, with 48 and with 10^12.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Divisors come in couples. If 91 can be divided by 13, it can also be divided by 7, since 7 · 13 = 91. How large can the smaller number of such a couple be?

> [!HINT] Hint 2: the kind of tool you need
> You only need divisors up to the square root, so up to 10^6. And if 15 divides a number, then 3 has divided it already. So the primes up to 10^6 are enough. A sieve finds them all at once, and the 20 tests can share them.

> [!HINT] Hint 3: almost the whole plan
> Run a sieve up to 10^6 and store the primes in an array; there are 78,498. For each n, start with the candidate c = n + 1. Go through the primes p in growing order. If p · p > c, then c is a prime: print it. If p divides c, go on with c + 1. Use `long` for c and for p · p.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 2, and n = 2 gives 3
- [ ] n = 48 gives 53, not 49
- [ ] n = 7 gives 11, not 7
- [ ] n = 10^12 gives 1000000000039
- [ ] I can say why primes up to 10^6 are enough, although the answer is larger than 10^12

## 3. Interview script: understand the problem (≈3 min)

**Me:** The answer must be larger than n, also if n is a prime?

**Interviewer:** Yes. For 3, the answer is 5.

**Me:** And for 1 it is 2, the only even prime. I'll keep this case in mind, because I'd like to skip even numbers later. Is there always a next prime?

**Interviewer:** Yes, there are infinitely many. You don't have to prove it.

**Me:** Let me do n = 24 by hand.

```text
25 = 5 · 5     no
26 = 2 · 13    no
27 = 3 · 9     no
28 = 2 · 14    no
29             2 no, 3 no, 5 no; 7 · 7 = 49 is already larger    -> prime
```

**Me:** For 29 I stopped after 5. If 29 were a product of two numbers, one of them would have to be at most the square root of 29. How far can I have to walk before a prime comes?

**Interviewer:** What would you guess?

**Me:** I know that near 10^12, about one number in 28 is a prime, because the natural logarithm of 10^12 is 27.6. The largest gap will be longer. So maybe some hundred candidates.

**Interviewer:** Tables of record gaps say 540 for this range. You can use that.

**Me:** Then the walk is short. The expensive part is the check of one candidate.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^12 | More than an `int` can hold, so `long`. The square root is 10^6, which is small. |
| t ≤ 20 | Preparation that is shared by all tests pays off. |
| n ≥ 1 | For n = 1 the first candidate is 2. |
| Time limit 1 s | About 10^8 simple steps as a rough guide. A division is one of the slower steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Strictly larger than n | The first candidate is n + 1. |
| The largest gap between two primes in this range is 540 | One test has at most 540 candidates. This is a known result from computer searches, not something I prove. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer may be larger than 10^12 | For n = 10^12 it is 1000000000039. I must check that my primes are enough for it. |
| The same n may appear twice | Nothing forbids it. Each test is answered separately. |

### Edge cases I will keep in mind

- n = 1: the answer is the even prime 2.
- n is a prime itself, such as 2 or 7.
- The next candidate is the square of a prime, such as 49, or 999983 · 999983 near the limit.
- n = 10^12, where the answer is above the limit.
- The longest gap, after 738832927927.

## 4. Think out loud: from first idea to best solution

> "All my solutions have the same outer loop: start at n + 1 and go up until the check says prime. This is right by definition. So I only improve the check. I'll count divisions, because that is what the program does nearly all the time."

### Approach 1: Try every smaller number as a divisor (too slow)

#### What I say out loud

> "I write the definition as code. For a candidate c, I try all numbers from 2 to c − 1. If one of them divides c, it's not a prime."

#### Intuition

A prime has no divisor between 1 and itself. The loop asks exactly this question. For most candidates, it ends very soon, because every second number is even and every third number can be divided by 3. For a prime, it runs to the end.

#### Algorithm

1. Set `candidate = n + 1`.
2. For d = 2, 3, …, candidate − 1: if d divides the candidate, it is not a prime.
3. If it is not a prime, add 1 to the candidate and repeat. Otherwise print it.

#### Why it is correct

The check follows the definition. The outer loop looks at n + 1, n + 2, … without leaving out a number, so the first prime it finds is the smallest one above n. The loop ends, because there are infinitely many primes.

#### Dry run

n = 24.

| Candidate | Tried divisors | Result |
|---|---|---|
| 25 | 2, 3, 4, 5 | 5 divides it |
| 26 | 2 | 2 divides it |
| 27 | 2, 3 | 3 divides it |
| 28 | 2 | 2 divides it |
| 29 | 2, 3, 4, …, 28 | none divides it: prime |

That makes 35 divisions, and 27 of them are for 29.

#### Java code

```java title="Approach 1: every smaller number as a divisor (only for small numbers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            long candidate = Long.parseLong(in.readLine().trim()) + 1;
            while (!hasNoDivisor(candidate)) candidate++;
            out.append(candidate).append('\n');
        }
        System.out.print(out);
    }

    /** Tries every number from 2 to c - 1. */
    static boolean hasNoDivisor(long c) {
        for (long d = 2; d < c; d++) {
            if (c % d == 0) return false;
        }
        return true;                                        // c is at least 2 here
    }
}
```

#### Time complexity

**O(g · c)** per test in the worst case, where c is the answer and g is the number of candidates. The last candidate alone costs c − 2 divisions. For the test 999983 in Example 2, I counted 1,000,915 divisions. For an answer near 10^12, that would be 10^12 divisions, so hours.

#### Space complexity

**O(1)** besides the text to be printed.

#### The bridge to the next approach

> "The prime at the end costs nearly everything. For 29, I tried 28, 27 and so on, although nothing above 14 can divide 29 at all. In fact, I can stop much earlier. If c = a · b, one of the two is at most the square root of c. So if no number up to the root divides c, there is no divisor at all."

### Approach 2: Try divisors up to the square root

#### What I say out loud

> "I stop as soon as d · d is larger than c. And I handle 2 first, so that afterwards I need only odd d. That's half a million divisions for a number near 10^12."

#### Intuition

Divisors come in couples whose product is c. If one number of a couple is larger than the root, the other one is smaller.

```text
the couples of 36            the couples of 29
  1 · 36                       1 · 29
  2 · 18                     root 5.4: no other couple can start later
  3 · 12
  4 · 9
  6 · 6    <- the root
  9 · 4    <- from here on, everything repeats
```

Notice that the loop must include the root itself. For 25, the only couple besides 1 · 25 is 5 · 5.

#### Algorithm

1. If c is even, it is a prime only if c = 2.
2. For d = 3, 5, 7, … while d · d ≤ c: if d divides c, it is not a prime.
3. If no d was found, c is a prime.

#### Why it is correct

Suppose c is not a prime. Then c = a · b with 1 < a ≤ b. So a · a ≤ a · b = c, and a is in the range of the loop. If a is even, c is even too, and step 1 has found it. If a is odd, the loop tries it, unless it has found a smaller divisor before. So every number that is not a prime is recognised. And a prime has no divisor that could be found.

#### Dry run

n = 113.

| Candidate | Divisions | Result |
|---|---|---|
| 114, 116, 118, 120, 122, 124, 126 | by 2 | even |
| 115 | 2, 3, 5 | 5 divides it |
| 117 | 2, 3 | 3 divides it |
| 119 | 2, 3, 5, 7 | 7 divides it |
| 121 | 2, 3, 5, 7, 9, 11 | 11 divides it, and 11 · 11 = 121 |
| 123 | 2, 3 | 3 divides it |
| 125 | 2, 3, 5 | 5 divides it |
| 127 | 2, 3, 5, 7, 9, 11 | 13 · 13 = 169 is larger than 127: prime |

That makes 33 divisions. Approach 1 needs 160 for the same n.

#### Java code

```java title="Approach 2: divisors up to the square root"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            long candidate = Long.parseLong(in.readLine().trim()) + 1;
            while (!isPrime(candidate)) candidate++;
            out.append(candidate).append('\n');
        }
        System.out.print(out);
    }

    /** Tries 2 and then the odd numbers up to the square root of c. */
    static boolean isPrime(long c) {
        if (c % 2 == 0) return c == 2;
        for (long d = 3; d * d <= c; d += 2) {
            if (c % d == 0) return false;
        }
        return true;                                        // c is at least 2 here
    }
}
```

#### Time complexity

**O(g · √c)** per test in the worst case, with g ≤ 540 candidates.

This bound is far too pessimistic, because most candidates have a small divisor. I counted the divisions:

| Test | Candidates | Divisions |
|---|---|---|
| n = 10^12 | 39 | 518,244 |
| n = 738832927927, the longest gap | 540 | 2,481,262 |
| a stored official test: 20 starts in this longest gap | 10,610 | 49,613,492 |

So the hardest stored test needs about 50 million divisions. By the rough rule of 10^8 simple steps per second, this is close to the limit, because a division of `long` values is slower than an addition. On my laptop, all stored tests took less than 0.6 seconds each, including the start of the JVM. On a slower judge, I wouldn't promise it.

#### Space complexity

**O(1)** besides the text to be printed.

#### The bridge to the next approach

> "For 121 I also tried 9. That can't succeed: if 9 divided the number, 3 would have divided it before. The same is true for 15, 21, 25 and all other products. Only primes can be the first divisor that is found. Up to 10^6 there are 499,999 odd numbers from 3 on, but only 78,498 primes. The 20 tests can share one list of them. And a sieve makes this list quickly."

### Approach 3: Divide only by primes from a sieve (recommended)

#### What I say out loud

> "I compute all primes up to 10^6 once, with a sieve. For each candidate, I divide by the primes in growing order until one fits or its square is larger than the candidate. In the worst case that is about 78,000 divisions per candidate, and for most of them only a few."

#### Intuition

**Why primes are enough.** Every number above 1 that is not a prime has a prime divisor up to its root. Take its smallest divisor above 1. It must be a prime, because otherwise it would have a smaller divisor itself, and that one would also divide the number.

**Where the primes come from.** The **sieve of Eratosthenes** starts with all numbers from 2 on. The smallest number that is not crossed out is a prime. Cross out its multiples, and repeat. The page [[cses-counting-divisors|Counting Divisors]] explains it in detail.

```text
numbers      2  3  4  5  6  7  8  9 10 11 12 13 14 15 16
prime 2            x     x     x     x     x     x     x
prime 3                        x        x        x
prime 5      25 is the first one, outside
left         2  3     5     7          11    13
```

The multiples of p below p · p need no work. For example, 3 · 2 was crossed out by 2.

**How far must the list go?** The root of 10^12 is 10^6. But the answer may be a little larger than 10^12. The next prime after 10^6 is 1,000,003. A candidate that needs this prime as its smallest divisor is at least 1,000,003 · 1,000,003, which is more than 10^12 + 6 · 10^6. The answer for n = 10^12 is 10^12 + 39. So the primes up to 10^6 are enough.

```mermaid title="What happens to one candidate c"
flowchart TD
    A["c = n + 1, p = 2"] --> B{"p · p > c?"}
    B -- yes --> C["c is a prime: print it"]
    B -- no --> D{"does p divide c?"}
    D -- yes --> E["c = c + 1, p = 2 again"]
    E --> B
    D -- no --> F["p = the next prime"]
    F --> B
```

Notice the order of the two questions. For c = 2 the first question ends the check at once, since 4 > 2. So 2 is recognised as a prime without a special case.

#### Algorithm

1. Sieve up to 10^6 and store the primes in an array.
2. For each n, set `candidate = n + 1`.
3. Go through the primes p in growing order:
   - if p · p > candidate, it is a prime
   - if p divides the candidate, it is not a prime
4. If all primes were tried without success, the candidate is a prime too.
5. Go up by 1 until a prime is found, and print it.

#### Why it is correct

**A candidate that is not a prime is recognised.** Its smallest divisor q above 1 is a prime with q · q ≤ c. As shown above, c is less than 1,000,003², so q ≤ 10^6, and q is in the list. The loop reaches q, because it ends early only at a prime p with p · p > c, and such a p is larger than q.

**A prime is never rejected.** A prime p in the list rejects c only if p divides c and p · p ≤ c. Then 1 < p < c, so c is not a prime.

**The answer is the smallest one.** All numbers from n + 1 up to the answer are tested, and every one before it was rejected for a real divisor.

**The 30-second version to say to the interviewer:**

> "I walk up from n + 1 and test each number. If a number is not a prime, its smallest divisor is a prime and at most its square root. The root is about a million here, so I need only the 78,498 primes up to a million. I get them from one sieve and use them for all tests. The gap to the next prime is at most 540 in this range, and most candidates fail at 2, 3 or 5. So it is fast."

#### Dry run

n = 113, with the primes 2, 3, 5, 7, 11, 13, ….

| Candidate | Primes tried | Result |
|---|---|---|
| 114, 116, 118, 120, 122, 124, 126 | 2 | 2 divides them |
| 115 | 2, 3, 5 | 5 divides it |
| 117 | 2, 3 | 3 divides it |
| 119 | 2, 3, 5, 7 | 7 divides it |
| 121 | 2, 3, 5, 7, 11 | 11 divides it |
| 123 | 2, 3 | 3 divides it |
| 125 | 2, 3, 5 | 5 divides it |
| 127 | 2, 3, 5, 7, 11 | 13 · 13 = 169 > 127: prime |

The 9 is gone, so it is 31 divisions instead of 33. For small numbers this is no real gain. For n = 10^12, it is 82,571 instead of 518,244.

#### Java code

```java title="Approach 3: only primes from a sieve (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int ROOT = 1_000_000;                      // the square root of the largest n

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int[] primes = primesUpTo(ROOT);
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            long candidate = Long.parseLong(in.readLine().trim()) + 1;
            while (!isPrime(candidate, primes)) candidate++;
            out.append(candidate).append('\n');
        }
        System.out.print(out);
    }

    /** Tries the primes up to the square root of c. */
    static boolean isPrime(long c, int[] primes) {
        for (int p : primes) {
            if ((long) p * p > c) break;                    // no divisor up to the root: c is a prime
            if (c % p == 0) return false;
        }
        return true;                                        // c is at least 2 here
    }

    /** The sieve: cross out the multiples of every prime. */
    static int[] primesUpTo(int max) {
        boolean[] crossed = new boolean[max + 1];
        int[] primes = new int[max / 2 + 1];
        int size = 0;
        for (int v = 2; v <= max; v++) {
            if (crossed[v]) continue;
            primes[size++] = v;
            for (long m = (long) v * v; m <= max; m += v) crossed[(int) m] = true;
        }
        return java.util.Arrays.copyOf(primes, size);
    }
}
```

#### Time complexity

Let R = 10^6 be the limit of the sieve, π = 78,498 the number of primes up to R, and g ≤ 540 the number of candidates of one test.

- **Sieve:** O(R log log R). It crosses out 2,122,048 times for R = 10^6 (counted).
- **Tests:** O(t · g · π) in the worst case. This would be 20 · 540 · 78,498, about 850 million divisions, if every candidate needed all primes. That can't happen: half of the candidates are even and need one division.

Counted for the hardest stored test, with 20 starts in the longest gap: 8,619,178 divisions. In general, few candidates have only large prime factors, so the work stays near this size. I haven't proved that this test is the worst possible one.

#### Space complexity

**O(R)**: 1 MB for the `boolean` array and about 2 MB for the primes while the sieve runs.

#### The bridge to the next approach

> "For 10^12 this is all I need. The square root is the weak point: for n up to 10^18 I'd need all primes up to 10^9. To go further, I need a test that doesn't look for a divisor at all."

### Alternative: Miller–Rabin, a test without divisors

#### What I say out loud

> "Primes have a special property when I compute powers modulo c. I check this property for a few fixed bases. If it fails, c is not a prime, even if I don't know any divisor. For numbers up to 2 · 10^12, the bases 2, 3, 5, 7 and 11 are known to be enough."

#### Intuition

**The property.** Fermat's little theorem says: if c is a prime and doesn't divide a, then a^(c−1) leaves the remainder 1 modulo c. So if I compute a^(c−1) modulo c and get something else, c is not a prime.

**A hole, and how to close it.** Some numbers fool this test. 29341 = 13 · 37 · 61 passes it for the bases 2, 3, 5, 7 and 11 (I computed it). So the test looks at the way to 1 as well. Modulo a prime, only 1 and −1 have the square 1. The reason: x² − 1 = (x − 1)(x + 1) can only be divided by a prime if one of the two factors can.

Write c − 1 = odd · 2^s. Compute a^odd and square it s times. The end is a^(c−1). For a prime, the end is 1, and the number before the first 1 must be c − 1, which is the same as −1.

```text
c = 29341,  c - 1 = 7335 · 2 · 2,  base 3

3^7335  =  22569                neither 1 nor 29340
squared =  1                    but 22569 is not -1 (29340)

So 22569 has the square 1, and this is impossible modulo a prime.
```

**Fast powers.** To compute a^e, square again and again, and multiply those squares that belong to the 1 bits of e. That takes about log₂ e rounds. [[cses-exponentiation|Exponentiation]] and [[nc-pow-x-n|Pow(x, n)]] explain it.

**Products without overflow.** Two remainders below 2^40 have a product of up to 80 bits, but `long` has 63. So I cut b into b = high · 2^20 + low. Then a · high and a · low are both below 2^61. After the remainder of the first one, a shift by 20 bits is safe too.

#### Algorithm

1. If one of 2, 3, 5, 7, 11 divides c, then c is a prime only if it is this number.
2. Write c − 1 = `odd` · 2^`twos`.
3. For each base a: compute x = a^odd modulo c. The base passes if x is 1 or c − 1. Otherwise square x up to `twos` − 1 times. The base passes if c − 1 appears.
4. c is a prime if all bases pass.

#### Why it is correct

**A prime always passes.** The last square a^(c−1) is 1 by Fermat's theorem. Look at the first 1 in the row of squares. If it is a^odd itself, the base passes. Otherwise the number before it has the square 1 and is not 1, so it is c − 1, and the base passes.

**A number that is not a prime fails for at least one base.** This part is a known result, and I don't prove it here: no such number below 2,152,302,898,747 passes for all of 2, 3, 5, 7 and 11. The limit was found by computer search. All candidates in this problem are below it. For larger numbers, more bases are needed.

#### Dry run

n = 1337. The candidates that can be divided by 2, 3, 5, 7 or 11 are rejected at once. The others:

| Candidate | c − 1 | 2^odd modulo c | Squares | Result |
|---|---|---|---|---|
| 1339 | 669 · 2 | 785 | | not 1, not 1338: rejected |
| 1343 | 671 · 2 | 1046 | | rejected |
| 1349 | 337 · 4 | 1257 | 370 | rejected |
| 1357 | 339 · 4 | 857 | 312 | rejected |
| 1361 | 85 · 16 | 585 | 614, 1360 | 1360 = c − 1: base 2 passes |

For 1361, the other bases pass too: 3 gives 574, 114, 747, 1360; 5 gives 614, 1360; 7 gives 377, 585, 614, 1360; 11 gives 574, 114, 747, 1360. So 1361 is a prime.

#### Java code

```java title="Alternative: Miller–Rabin with five fixed bases"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            long candidate = Long.parseLong(in.readLine().trim()) + 1;
            while (!isPrime(candidate)) candidate++;
            out.append(candidate).append('\n');
        }
        System.out.print(out);
    }

    /** The Miller-Rabin test. These five bases are enough for every c below 2,152,302,898,747. */
    static boolean isPrime(long c) {
        int[] bases = {2, 3, 5, 7, 11};
        for (int p : bases) if (c % p == 0) return c == p;
        long odd = c - 1;                                   // c - 1 = odd * 2^twos
        int twos = 0;
        while (odd % 2 == 0) {
            odd /= 2;
            twos++;
        }
        for (int a : bases) if (!passes(a, c, odd, twos)) return false;
        return true;
    }

    /** Looks at a^odd and its repeated squares modulo c: a prime shows 1 at once, or c - 1 on the way. */
    static boolean passes(int a, long c, long odd, int twos) {
        long x = power(a, odd, c);
        if (x == 1 || x == c - 1) return true;
        for (int i = 1; i < twos; i++) {
            x = times(x, x, c);
            if (x == c - 1) return true;
        }
        return false;
    }

    static long power(long base, long exponent, long mod) {
        long result = 1;
        for (long e = exponent; e > 0; e /= 2) {
            if (e % 2 == 1) result = times(result, base, mod);
            base = times(base, base, mod);
        }
        return result;
    }

    /** a * b % mod for mod below 2^41, without overflow: b is cut into its upper bits and its last 20 bits. */
    static long times(long a, long b, long mod) {
        long high = a * (b >> 20) % mod;
        return ((high << 20) + a * (b & 0xFFFFF)) % mod;
    }
}
```

#### Time complexity

**O(t · g · log c)** in the worst case, if one product counts as one step. One base needs about 40 rounds with up to two products for c near 10^12. Numbers that are not prime usually fail at the first base.

#### Space complexity

**O(1)** besides the text to be printed.

## 5. Comparison table

c = the answer (about 10^12), g = number of candidates per test (at most 540), t = number of tests (at most 20), R = 10^6 = limit of the sieve, π = 78,498 = primes up to R. No approach uses random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every smaller number | O(t · g · c) | O(t · g · c) | O(1) |
| 2. Up to the square root | O(t · g · √c) | O(t · g · √c) | O(1) |
| 3. Primes from a sieve | O(R log log R + t · g · π) | O(R log log R + t · g · π) | O(R) |
| Alternative: Miller–Rabin | O(t · g · log c) | O(t · g · log c) | O(1) |

These are upper bounds. The counted numbers in the approaches are much smaller, because most candidates fail early.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every smaller number | The definition as code | Hours for one large prime | Never here, only as a first sentence |
| 2. Up to the square root | Six lines, no memory | Up to 50 million divisions in the stored tests | One or two numbers, or no time for a sieve |
| 3. Primes from a sieve | Few divisions, each step is easy to prove | Needs the sieve | The answer in an interview |
| Alternative: Miller–Rabin | Works far beyond 10^12 | Safe products and a cited result are needed | n up to 10^18, or very many tests |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the square root argument first, then "only primes", then the sieve. If you run out of time, Approach 2 is correct, and it is a good base to start from.

**Is it optimal?** Not in theory: Miller–Rabin needs far fewer steps per candidate. But Approach 3 does about 9 million divisions in the hardest stored test, and it uses nothing that I can't prove on the spot, except for the size of the gaps. And the gaps only matter for the time, not for the correctness.

**When another one is better in practice:** for n up to 10^18, only the alternative works. In real Java code, `BigInteger.nextProbablePrime()` exists. It is a probabilistic test: by its documentation, the chance of a wrong answer is at most 2^−100.

**Where to stop:** after Approach 3. Name Miller–Rabin and the reason why it isn't needed here.

## 7. Interview script: code it and test it

### What I say while coding

> "The sieve starts crossing out at v · v. This product must be a `long`: for v = 46,341 it no longer fits into an `int`."

> "In the check I ask first whether p · p is larger than c, and only then whether p divides c. With this order, 2 and 3 need no special case."

> "It must be 'larger', not 'larger or equal'. Otherwise 25 and 49 would be called primes."

> "I start with n + 1, because the answer must be larger than n."

> "I don't skip even candidates. They cost one division each, and leaving them in avoids a special case for n = 1."

### Testing out loud

**A normal case, 113:** the candidates 114 to 126 fail, the hardest one being 121 at 11. For 127, the primes 2 to 11 don't divide it, and 13 · 13 is larger. It prints `127`. Correct.

**n = 1:** the candidate is 2. For p = 2, 4 > 2 ends the loop at once. It prints `2`. Correct.

**n is a prime, 2 and 7:** for 2, the candidate 3 stops at p = 2, since 4 > 3. It prints `3`. For 7, the candidates 8, 9 and 10 fail at 2, 3 and 2. For 11, the primes 2 and 3 don't divide it, and 5 · 5 is larger. It prints `11`. Correct.

**The next candidate is a square, 48:** 49 is divided by 7, and 7 · 7 is not larger than 49, so 7 is tried. Then 50, 51 and 52 fail. It prints `53`. Correct.

**A square near the limit, 999966000288:** the candidate 999966000289 is 999983 · 999983. It fails only at 999983, the very last prime of my list. The answer is `999966000317`. Correct.

**The limit, 10^12:** 38 candidates fail. The hardest one is 1000000000007, which fails at 34,519. For 1000000000039, all 78,498 primes are tried, and the loop ends because the list ends. It prints `1000000000039`. Correct.

**The longest gap, 738832927927:** 539 candidates fail, and the answer is `738832928467`. That is 540 further. It took 431,157 divisions.

**Official tests:** the site stores eight CSES tests for this problem, and one of them has 20 starts in this longest gap. Approaches 2 and 3 and the alternative pass all of them. Approach 1 passes the one with n up to 20; I didn't run it on the others. I also compared the programs with a sieve for all n up to 5,000 and with `BigInteger.nextProbablePrime` for random large n.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strictly larger, n = 1, size of the gaps |
| Definition as code | 3 min | The outer loop, cost for one prime |
| Square root | 5 min | Couples of divisors, the root is included |
| Primes only | 6 min | Smallest divisor is a prime, how far the list must go |
| Code | 9 min | Sieve, check, main loop |
| Test | 6 min | 1, 48, 113, 10^12 |
| Challenges and follow-ups | 11 min | Gaps, overflow, larger n |
| Reserve | 2 min | |

**Where the time should go:** into the two reasons, "up to the root" and "only primes". And into the limits of the types.

**If you get stuck:**

1. Take a small number such as 91 and write down its divisors. The couples lead to the square root.
2. If the sieve doesn't come back to you, find the primes up to 10^6 with Approach 2. Each check has at most 500 divisions, so this is fast enough as well.
3. If you are unsure whether the list is long enough, compute the square of the next prime, 1,000,003.

## 9. Interviewer challenges

### About correctness

#### Your list ends at 10^6, but the answer can be above 10^12. Is that a bug?

**What they are testing:** whether you check the limits of your own preparation.

**How to reason:** what is the smallest number for which the list fails?

**What I say:** "The list fails only for a product of primes that are all missing. The first missing prime is 1,000,003, so the smallest such product is its square, 1,000,006,000,009. The answer for the largest n is 1,000,000,000,039, and I never look at a larger candidate. So the list is long enough."

**Nuance:** this uses the known answer for n = 10^12, or the known bound of 540 for the gaps. If you don't want to rely on it, sieve a little further, for example up to 1,001,000.

#### What happens if you write p · p in `int`?

**What they are testing:** whether you know what an overflow does in your own code, and not only that it is bad.

**How to reason:** from 46,341 on, the product wraps around. What does the comparison with c say then?

**What I say:** "A wrapped product can be negative or small. The comparison 'larger than c' is then false, and the loop goes on. For a large c, it never stops early and tries all primes. But a check that runs too long is not wrong: if no prime up to the root divides c, no larger prime smaller than c does either. So the check would still give right answers, only with more work. In the sieve it's different: there the wrapped product becomes a negative index, and the program crashes."

**Nuance:** I tried both. The check in `int` gave the right answers on my examples, also for 10^12. The sieve with an `int` product ended with an `ArrayIndexOutOfBoundsException`. I still write `long` in both places, so that nobody has to go through this argument.

### About the cost

#### You rely on short gaps. What if a gap were very long?

**What they are testing:** whether you separate what you know from what you hope.

**How to reason:** which part of the solution uses the gap, correctness or time?

**What I say:** "Only the time. The answer is right for any gap, because I test every number. For the time, I use the known table of record gaps: below 10^12, the largest one is 540, after 738,832,927,927. That comes from computer searches. A gap can be long in general. For example, k! + 2, k! + 3, up to k! + k are k − 1 numbers in a row without a prime. But then the numbers are huge."

**Nuance:** the proved general bounds are much weaker than what is observed. For this problem, the table is the honest argument.

#### Why don't you use Fermat's test with a random base? It's three lines.

**What they are testing:** whether you know its weakness.

**How to reason:** are there numbers that pass although they are not prime?

**What I say:** "Yes. 29341 is 13 · 37 · 61. It passes Fermat's test for every base that has no common divisor with it. Such numbers are called Carmichael numbers. Miller–Rabin also looks at the squares on the way, and finds it with base 3. And for this range there are fixed bases that never fail, so I don't need random numbers."

**Nuance:** the number of bases matters. With only 2, 3, 5 and 7, the number 3,215,031,751 is taken for a prime.

## 10. Follow-up questions the interviewer might ask

**"n goes up to 10^18."**
Use Miller–Rabin. Known results say that the first twelve primes as bases are enough for all 64-bit numbers. The product must be computed differently, for example with `Math.multiplyHigh` or `BigInteger`. O(g · log c) products per test, O(1) space.

**"There are 10^5 tests, but n is at most 10^6."**
Sieve a little beyond 10^6 and store the next prime for every number, from the largest number down. O(R log log R) once, O(1) per test, O(R) space.

**"Print all primes between a and b, with b up to 10^12 and b − a up to 10^6."**
Use a second array for the numbers from a to b. For each prime up to 10^6, cross out its multiples in this range. O(R + (b − a) log log b) time and O(R + b − a) space. This is a **segmented sieve**. It also works for the next prime, with a window of some hundred numbers.

**"Find the previous prime."**
Go down from n − 1 with the same check. For n ≤ 2 there is no answer, so the output format must be agreed on. Same cost.

**"Return the prime factors of n instead."**
Use the same loop. When p divides n, divide it out and stay at p. When p · p is larger than the rest, the rest is a prime. O(π) divisions per number. See [[cses-counting-divisors|Counting Divisors]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that a number near 10^12 needs 10^12 divisions.** Divisors come in couples, so the root is enough.
- **Accepting n itself.** If the search starts at n, Example 1 gives 1, 2, 3 for the first three tests instead of 2, 3, 5 (verified).
- **Forgetting the 2.** If all even numbers are rejected, n = 1 gives `3` (verified).
- **A list of primes that is too short.** With primes up to 100,000, the program calls 999966000289 a prime (verified). Example 1 and even 10^12 still give the right output, so this bug is easy to miss.
- **Trusting too few bases.** With 2, 3, 5 and 7, the alternative answers `3215031751` for n = 3215031750. The right answer is 3215031767 (verified).

### Implementation mistakes

> [!MISTAKE] Stopping when p · p is equal to c
> With `>=` instead of `>`, the squares of primes become primes. Example 2 prints `25`, `121` and `1000003` instead of 29, 127 and 1000003 (verified). In Example 1, the answer for 3 becomes `4` (verified).

- **An `int` product in the sieve.** The program ends with an `ArrayIndexOutOfBoundsException` before the first answer (verified).
- **Reading n as an `int`.** `Integer.parseInt` throws an exception for 10^12.
- **`a * b % mod` in the alternative.** For n = 10^12, the product overflows. Even real primes are rejected, and my run had to be stopped after 8 seconds (verified). Example 1 is still right, because its numbers are small.
- **Building the sieve once per test.** It is right, but it costs 20 times 2 million steps for nothing.

## 12. Pattern recognition

**The pattern:** walk through the candidates, and make the check cheap. For primes, this means: divisors only up to the root, and only primes, prepared once for all tests.

**Signals in the problem statement:**

- A limit of 10^12, whose square root is 10^6.
- Few tests, but large numbers.
- "The next one after n", where the next one is known to be near.

**Related problems in this list:**

- [[cses-counting-divisors|Counting Divisors]]: the sieve and prime factors from the beginning.
- [[cses-prime-multiples|Prime Multiples]]: counting numbers that can be divided by given primes.
- [[cses-divisor-analysis|Divisor Analysis]]: what the prime factors tell about all divisors.
- [[cses-exponentiation|Exponentiation]]: the fast powers used in the alternative.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: another use of prime factors up to 10^6.

**Takeaway:** a number up to 10^12 looks huge, but its smallest divisor is at most 10^6, and there are only 78,498 primes in that range.

## 13. 60-second revision card

**Key insight:** the smallest divisor of a number that is not prime is a prime, and at most its square root.

**Invariant:** when the loop arrives at p, no smaller prime divides c. When p · p > c, c is a prime.

**Complexity:** O(R log log R) for the sieve with R = 10^6. Then at most 78,498 divisions per candidate and at most 540 candidates per test. O(R) space.

**Code skeleton:**

```java title="Next Prime with a sieve and trial division"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int max = 1_000_000, size = 0;
        boolean[] crossed = new boolean[max + 1];
        int[] primes = new int[max / 2];
        for (int v = 2; v <= max; v++) {
            if (crossed[v]) continue;
            primes[size++] = v;
            for (long m = (long) v * v; m <= max; m += v) crossed[(int) m] = true;
        }
        StringBuilder out = new StringBuilder();
        for (int t = Integer.parseInt(in.readLine().trim()); t > 0; t--) {
            long c = Long.parseLong(in.readLine().trim()) + 1;
            while (!isPrime(c, primes, size)) c++;
            out.append(c).append('\n');
        }
        System.out.print(out);
    }

    static boolean isPrime(long c, int[] primes, int size) {
        for (int i = 0; i < size && (long) primes[i] * primes[i] <= c; i++) {
            if (c % primes[i] == 0) return false;
        }
        return true;
    }
}
```

**Main traps:**

- `p * p <= c` keeps going: the root itself must be tried.
- `long` for c and for the products.
- Start at n + 1.
- The list of primes must reach the root of the largest answer.

**What to say in one breath:** "I walk up from n + 1 and test each number. A number that is not prime has a prime divisor up to its root, so primes up to a million are enough. One sieve gives me these 78,498 primes for all tests. The first prime whose square is larger than the candidate proves that the candidate is prime. The gaps are at most 540 here, and most candidates fail at 2, 3 or 5."
