---
problemId: cses-counting-divisors
title: Counting Divisors
source: cses
sourceUrl: https://cses.fi/problemset/task/1713
difficulty: easy
patterns: [mathematics, prime-factorization, sieve, precomputation]
relatedLessons: [a1-time-complexity, a2-frequency-counting, a1-java-syntax-competitive, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get n whole numbers. For each number x, print how many divisors it has. A divisor of x is a positive whole number that divides x without a remainder. Both 1 and x itself count.

**Example 1** (the CSES example)

```text
Input     Output
3
16        5
17        2
18        6
```

The number 16 has the divisors 1, 2, 4, 8, 16. The number 17 has only 1 and 17. The number 18 has 1, 2, 3, 6, 9, 18.

**Example 2** (an extra example)

- Input: `4`, then `1`, `36`, `97`, `360`
- Output: `1`, `9`, `2`, `24`
- Why: the number 1 has one divisor, itself. The number 36 has 1, 2, 3, 4, 6, 9, 12, 18, 36.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 1 ≤ x ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For one number the task is easy. The difficulty is that there are 100,000 of them.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution. Count its steps for 100,000 numbers near 10^6.
3. Write the divisors of 36 in order. Look for a relation between the first and the last one, the second and the second last one, and so on.
4. Ask yourself what could be prepared once and used for all numbers.
5. Test with 1, with a square, and with a number that has only two divisors.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If d divides x, then x / d divides x too. How far do you have to search if every hit gives you two divisors? Then multiply this by 100,000 numbers and see if you are content.

> [!HINT] Hint 2: the kind of tool you need
> Write 18 as 2 · 3 · 3. Every divisor of 18 uses the factor 2 zero or one time, and the factor 3 zero, one or two times. That makes 2 · 3 = 6 divisors. So you need the prime factors of each number, quickly. A table for all numbers up to 10^6 can help.

> [!HINT] Hint 3: almost the whole plan
> For every number up to 10^6, store its smallest prime factor. Fill the table by going through the multiples of each prime, and write only into empty places. To take x apart, look up its smallest prime p, divide by p as often as possible, and count the divisions. Multiply the answer by this count plus one. Repeat until 1 is left.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 5, 2, 6
- [ ] x = 1 gives 1
- [ ] 36 gives 9, not 10
- [ ] 999983 gives 2, and 1000000 gives 49
- [ ] I can say how many steps my program needs for 100,000 numbers near 10^6

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each number I print the count of its divisors. Do 1 and the number itself count?

**Interviewer:** Yes. 18 has six divisors.

**Me:** Then x = 1 has one divisor, because both are the same number. Can a number occur several times in the input?

**Interviewer:** Yes, nothing forbids it. Print the answer each time.

**Me:** Let me do 36 by hand, and write the divisors in pairs whose product is 36.

```text
1    2    3    4    6    9    12   18   36
|    |    |    |    |    |    |    |    |
|    |    |    +----|----+    |    |    |      4 * 9  = 36
|    |    +---------|---------+    |    |      3 * 12 = 36
|    +--------------|--------------+    |      2 * 18 = 36
+-------------------|-------------------+      1 * 36 = 36
                    6 * 6 = 36
```

**Me:** So divisors come in pairs. The 6 is paired with itself, so a square has an odd number of divisors. That's a case to test.

**Interviewer:** Good. What worries you about the limits?

**Me:** One number is at most a million, that's small. But there are 100,000 of them, and I have one second. So each number may cost about a thousand steps if I believe in 10^8 steps per second, and I'd like to be far below that. All numbers come from the same small range, so a table for the whole range may pay off.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| x ≤ 10^6 | A table with one `int` per possible number has 4 MB. That is allowed. Every value fits into an `int`. |
| n ≤ 10^5 | About 1,000 steps per number is already the limit of comfort. |
| x ≥ 1 | The number 1 can occur. It has no prime factor and one divisor. |
| Time limit 1 s | Work that is shared by all numbers should be done once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| 1 and x count as divisors | A prime has the answer 2. |
| The same number can come again | I don't rely on different numbers. With a table, repeats cost nothing special. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may read all numbers before I print the first answer | The input is a file. Then I know the largest number and can size the table. |
| There is one number per line | The statement says so. My reader uses it. |

### Edge cases I will keep in mind

- x = 1.
- A prime, also the largest one below 10^6, which is 999983.
- A square, such as 36 or 1000000.
- A power of one prime: 524288 = 2^19.
- A number with one large prime factor: 999958 = 2 · 499979.

## 4. Think out loud: from first idea to best solution

> "I start with testing every number up to x. Pairs cut this down to the square root. Then I look at what really decides the count, and that's the prime factors. Finding them needs only prime candidates. And at the end I store one prime factor for every number, so that I never search at all."

### Approach 1: Test every number up to x (too slow)

#### What I say out loud

> "I follow the definition. For each d from 1 to x, I check if x divided by d leaves the remainder 0."

#### Intuition

A divisor can't be larger than x. So the candidates are 1 to x, and I test them all. In Java, `x % d` is the remainder.

#### Algorithm

1. Start with `count = 0`.
2. For d = 1 to x: if `x % d == 0`, add 1 to `count`.
3. Print `count`.

#### Why it is correct

It checks each possible divisor once, and by the definition itself.

#### Dry run

Example 1, for x = 18.

| d | 18 % d | Decision | count |
|---|---|---|---|
| 1 | 0 | divisor | 1 |
| 2 | 0 | divisor | 2 |
| 3 | 0 | divisor | 3 |
| 4, 5 | 2, 3 | no | 3 |
| 6 | 0 | divisor | 4 |
| 7, 8 | 4, 2 | no | 4 |
| 9 | 0 | divisor | 5 |
| 10 to 17 | 8 down to 1 | no | 5 |
| 18 | 0 | divisor | 6 |

Between 9 and 18 there is never a hit. A divisor above 9 would need a partner below 2.

#### Java code

```java title="Approach 1: test every number up to x (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int x = Integer.parseInt(in.readLine().trim());
            out.append(tryAll(x)).append('\n');
        }
        System.out.print(out);
    }

    /** The number of divisors of x, by testing every number from 1 to x. */
    static int tryAll(int x) {
        int count = 0;
        for (int d = 1; d <= x; d++) {
            if (x % d == 0) count++;
        }
        return count;
    }
}
```

`BufferedReader` reads whole lines quickly. All answers go into one `StringBuilder` and are printed once, because printing 100,000 times is slow.

#### Time complexity

**O(x) per number, O(n · M) in total**, where M is the largest value. That's up to 10^5 · 10^6 = 10^11 divisions. At a rough 10^8 simple steps per second, this takes more than a quarter of an hour.

#### Space complexity

**O(1)** besides the output. The text to print needs O(n), here and in all other approaches.

#### The bridge to the next approach

> "For 18, the second half of the search finds only 18 itself. And I could have known it: when I found 1, I also knew 18 / 1. Each hit has a partner. If I count the partner at once, I can stop where the partners meet."

### Approach 2: Count divisors in pairs, up to the square root (risky)

#### What I say out loud

> "If d divides x, so does x / d. One of the two is at most the square root of x. So I search only while d · d is at most x, and count 2 for each hit. If d · d is exactly x, the partner is d itself, and I count 1."

#### Intuition

In the drawing for 36, the pairs meet at 6 = √36. To the left of it stand all smaller partners. So the search can end there: 6 candidates instead of 36, and 1,000 instead of a million.

#### Algorithm

1. For d = 1, 2, 3, … while `d * d <= x`:
2. If d divides x, add 2. If `d * d == x`, add only 1.

I compare `d * d` with x and don't need a square root. The largest product is 1000 · 1000, or 1001 · 1001 in the last test, so an `int` is enough.

#### Why it is correct

Put each divisor d together with x / d. If both were larger than √x, their product would be larger than x. So each pair has a member with d · d ≤ x. If both members are at most √x, then both are exactly √x, and it's the same number. So each pair is found once, and the middle of a square is counted once.

#### Dry run

Example 1.

| x | d | d · d ≤ x? | Divides? | count |
|---|---|---|---|---|
| 16 | 1 | yes | with 16 | 2 |
| 16 | 2 | yes | with 8 | 4 |
| 16 | 3 | yes | no | 4 |
| 16 | 4 | 16 = 16 | with itself, count 1 | 5 |
| 16 | 5 | 25: stop | | **5** |
| 17 | 1 | yes | with 17 | 2 |
| 17 | 2, 3, 4 | yes | no | 2 |
| 17 | 5 | 25: stop | | **2** |
| 18 | 1 | yes | with 18 | 2 |
| 18 | 2 | yes | with 9 | 4 |
| 18 | 3 | yes | with 6 | 6 |
| 18 | 4 | yes | no | 6 |
| 18 | 5 | 25: stop | | **6** |

#### Java code

```java title="Approach 2: count divisors in pairs, up to the square root"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int x = Integer.parseInt(in.readLine().trim());
            out.append(countPairs(x)).append('\n');
        }
        System.out.print(out);
    }

    /** Each divisor d with d * d <= x brings its partner x / d. */
    static int countPairs(int x) {
        int count = 0;
        for (int d = 1; d * d <= x; d++) {
            if (x % d == 0) count += d * d == x ? 1 : 2;    // the middle of a square is its own partner
        }
        return count;
    }
}
```

#### Time complexity

**O(√x) per number, O(n · √M) in total.** For 100,000 numbers near 10^6, that is 100,000 · 1,000 = 10^8 divisions.

An honest verdict: this is right at the limit. By the rough rule it takes a second. On my laptop the whole program needed about 0.1 to 0.2 seconds for 100,000 times 999983 (JDK 17, three runs, with the start of the JVM). A slower judge can take much longer. It would probably pass, but I would not promise it, and it leaves no room for larger limits.

#### Space complexity

**O(1)** besides the output.

#### The bridge to the next approach

> "For 17 I test 2, 3 and 4. But if 2 doesn't divide a number, 4 can't divide it either. So testing 4 was wasted, and the same goes for 6, 8, 9, 10 and so on. Only primes bring news. But if I test only primes, I no longer see all divisors. So I need a way to count the divisors from the primes alone."

### Approach 3: Split into primes, testing only primes

#### What I say out loud

> "I write x as a product of primes. If the exponents are a, b, c, then x has (a+1)(b+1)(c+1) divisors, since a divisor chooses each exponent freely. To find the primes, I test only the 168 primes below 1000. I get those from a small sieve."

#### Intuition

**Primes.** A **prime** is a number greater than 1 whose only divisors are 1 and itself: 2, 3, 5, 7, 11, … Every number greater than 1 is a product of primes, and there is only one such product, apart from the order. This is a known theorem that I use without a proof here. Finding the product is called **prime factorisation**. For example, 18 = 2 · 3 · 3 = 2^1 · 3^2. The small numbers on top, 1 and 2, are the **exponents**.

**Counting from the exponents.** A divisor of 18 can't contain a prime that 18 doesn't have. And it can't contain a prime more often than 18 does. So for 18, a divisor takes the 2 zero or one time, and the 3 zero, one or two times. Here are all choices:

```text
              3^0 = 1     3^1 = 3     3^2 = 9
2^0 = 1          1           3           9
2^1 = 2          2           6          18

2 choices  *  3 choices  =  6 divisors
```

Notice that every divisor of 18 stands in this table once. A third prime with exponent c would give c + 1 such tables. So the rule is: **add 1 to each exponent and multiply.** For 360 = 2^3 · 3^2 · 5^1 it's 4 · 3 · 2 = 24.

**Finding the prime factors.** I divide by the smallest prime as often as possible, then by the next one. The part that is not yet split is called `rest`. This is **trial division**. I may stop as soon as p · p > `rest`. Then `rest` is 1 or a prime, as I prove below.

**Where do the primes come from?** From the **sieve of Eratosthenes**. I write down the numbers from 2 on. The first number that isn't crossed out is a prime. I cross out its multiples, and go on.

```text
        2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18 19 20
p = 2         x     x     x     x     x     x     x     x     x
p = 3                        x        x        x        x
left    2  3     5     7          11    13          17    19
```

For p = 3 the crossing out starts at 9, because 6 already has the smaller factor 2. In general it can start at p · p. For p = 5 that would be 25, outside the picture. So all numbers in the last line are primes.

#### Algorithm

1. Sieve the primes up to 1000.
2. For each x, start with `count = 1` and `rest = x`.
3. For each prime p while `p * p <= rest`: divide `rest` by p as often as possible, count the divisions, and multiply `count` by this number plus 1.
4. If `rest > 1` at the end, it is one more prime with exponent 1: multiply `count` by 2.

#### Why it is correct

**The sieve.** A number that is crossed out is a multiple of a smaller prime, so it isn't a prime. The other way round, let m be a number that is not a prime, and p its smallest prime factor. Then m = p · r, and r isn't smaller than p, because every prime factor of r is a prime factor of m. So m ≥ p · p, and m gets crossed out in the round of p.

**The stop.** When the loop comes to p, all smaller primes have been divided out of `rest`. If `rest` is a product of two or more primes, each of them is at least p, so `rest` ≥ p · p. So with p · p > `rest`, there is at most one prime left. If the loop ends because the list is empty, the next prime would be 1009. Its square is above 10^6, so the same argument holds.

**The formula.** Two different choices of exponents give two different divisors, because the factorisation of a number is unique. And each divisor belongs to such a choice, because its primes must all be inside x. So divisors and choices match one to one. The number of choices is the product.

#### Dry run

Example 1, and 97 from Example 2.

| x | Prime tested | rest before | Exponent | count | Then |
|---|---|---|---|---|---|
| 16 | 2 | 16 | 4 | 5 | rest = 1; 3 · 3 > 1, stop. **5** |
| 17 | 2 | 17 | 0 | 1 | |
| 17 | 3 | 17 | 0 | 1 | 5 · 5 > 17, stop; rest = 17: · 2 = **2** |
| 18 | 2 | 18 | 1 | 2 | rest = 9 |
| 18 | 3 | 9 | 2 | 6 | rest = 1; stop. **6** |
| 97 | 2, 3, 5, 7 | 97 | 0 | 1 | 11 · 11 > 97, stop; rest = 97: · 2 = **2** |

#### Java code

```java title="Approach 3: split into primes, testing only primes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] primes = primesUpTo(1000);                    // enough: 1000 * 1000 is the largest x
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int x = Integer.parseInt(in.readLine().trim());
            out.append(countDivisors(x, primes)).append('\n');
        }
        System.out.print(out);
    }

    /** The sieve of Eratosthenes: cross out the multiples of each prime. What is never crossed out is prime. */
    static int[] primesUpTo(int max) {
        boolean[] crossed = new boolean[max + 1];
        int[] primes = new int[max];
        int size = 0;
        for (int i = 2; i <= max; i++) {
            if (crossed[i]) continue;
            primes[size++] = i;
            for (int j = i * i; j <= max; j += i) crossed[j] = true;
        }
        return Arrays.copyOf(primes, size);
    }

    static int countDivisors(int x, int[] primes) {
        int count = 1, rest = x;
        for (int p : primes) {
            if (p * p > rest) break;                        // rest is 1 or a prime
            int exponent = 0;
            while (rest % p == 0) {
                rest /= p;
                exponent++;
            }
            count *= exponent + 1;                          // times 1 if p does not divide x
        }
        return rest > 1 ? 2 * count : count;                // a last prime with exponent 1
    }
}
```

#### Time complexity

**O(√M log log M + n · (P + log M))**, where P is the number of primes up to √M. Here P = 168. The first part is the small sieve, about 1,400 steps. Each number costs at most 168 tests and at most 19 divisions, because 2^20 is already above 10^6. In the worst case, x is a prime near 10^6. Then it's 100,000 · 168 = 1.7 · 10^7 tests. That's six times fewer than before, and it fits well.

#### Space complexity

**O(√M)** for the sieve and the list of primes.

#### The bridge to the next approach

> "This is fast enough. But for a prime like 999983, I still make 168 tests that all fail. And if the prime comes again, I repeat them. All this searching answers one question: which prime divides this number? The numbers come from a range of only a million. So I can store the answer to this question for every number. The sieve already visits every number together with its primes. It only has to write down who came first."

### Approach 4: A table of smallest prime factors (recommended)

#### What I say out loud

> "I run a sieve up to the largest number. Instead of crossing out, I store for each number the first prime that reaches it. That's its smallest prime factor. Then I can take any x apart without searching: look up a prime, divide by it, look up the next one. The count is the product of all exponents plus one."

#### Intuition

The normal sieve has a yes or no for each number. But at the moment of crossing out, it knows more: it knows the prime. I keep it.

```text
v             2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18
round of 2    2     2     2     2     2     2     2     2     2
round of 3       3                 3                3
round of 5             5
round of 7                   7
later rounds                            11    13             17
smallest[v]   2  3  2  5  2  7  2  3  2 11  2 13  2  3  2 17  2
```

Notice that the round of 3 also comes to 6, 12 and 18. These places are already filled with 2, so it leaves them alone. The first prime that comes is the smallest one, since the rounds go upwards.

Now the table shows me the way from any number down to 1. This is the way of 360:

```mermaid title="Taking 360 apart: each step looks up one prime"
flowchart LR
    A["360: smallest prime 2"] -->|"divide by 2 three times"| B["45: smallest prime 3"]
    B -->|"divide by 3 two times"| C["5: smallest prime 5"]
    C -->|"divide by 5 once"| D["1: done"]
```

The exponents are 3, 2 and 1, so the count is 4 · 3 · 2 = 24. Notice that there is no failed test on the way. Every lookup gives a prime that really divides the number.

#### Algorithm

1. Read all numbers and find the largest one, `max`.
2. For p = 2 to `max`: if `smallest[p]` is still 0, p is a prime. Go through p, 2p, 3p, … and write p into each place that is still 0.
3. For each x, start with `count = 1` and `rest = x`. While `rest > 1`: take `p = smallest[rest]`, divide by p as often as possible, and multiply `count` by the number of divisions plus 1.

#### Why it is correct

**The table.** Let q be the smallest prime factor of v. A prime that writes into place v divides v, so it can't be smaller than q. In the round of q, place v is still empty, and q is written. No later round changes it. The test `smallest[p] == 0` finds the primes: if p isn't a prime, its smallest prime factor is smaller than p, and that round is over already.

**Taking x apart.** **Invariant:** `count` is the number of divisors of the part that was divided out, and `rest` has no prime in common with that part. Each round moves one prime with its full exponent e from `rest` to the other part, and multiplies `count` by e + 1. This is the formula from Approach 3. At the end `rest` is 1, and the part that was divided out is x. The loop ends, because `rest` gets smaller in each round.

**The 30-second version to say to the interviewer:**

> "A divisor of x chooses for each prime how often to use it, from zero up to its exponent. So the count is the product of the exponents plus one. To get the exponents without searching, I prepare the smallest prime factor of every number up to a million. The sieve visits each multiple of each prime, with the small primes first, so the first visitor is the smallest factor. That takes about three million steps. Afterwards each number falls apart in at most 19 divisions that succeed."

#### Dry run

The table was shown above, for `max = 18`. Now the numbers of Example 1, and 360 and 1 from Example 2:

| x | rest | p = smallest[rest] | Exponent | rest after | count |
|---|---|---|---|---|---|
| 16 | 16 | 2 | 4 | 1 | **5** |
| 17 | 17 | 17 | 1 | 1 | **2** |
| 18 | 18 | 2 | 1 | 9 | 2 |
| 18 | 9 | 3 | 2 | 1 | **6** |
| 360 | 360 | 2 | 3 | 45 | 4 |
| 360 | 45 | 3 | 2 | 5 | 12 |
| 360 | 5 | 5 | 1 | 1 | **24** |
| 1 | 1 | the loop doesn't start | | | **1** |

Compare 17 with Approach 3. There, two tests failed before I knew that it's a prime. Here it's one lookup.

#### Java code

```java title="Approach 4: a table of smallest prime factors (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = new int[n];
        int max = 1;
        for (int i = 0; i < n; i++) {
            x[i] = Integer.parseInt(in.readLine().trim());
            max = Math.max(max, x[i]);
        }

        int[] smallest = smallestPrimes(max);
        StringBuilder out = new StringBuilder();
        for (int value : x) out.append(countDivisors(value, smallest)).append('\n');
        System.out.print(out);
    }

    /** smallest[v] = the smallest prime that divides v, for 2 <= v <= max. */
    static int[] smallestPrimes(int max) {
        int[] smallest = new int[max + 1];
        for (int p = 2; p <= max; p++) {
            if (smallest[p] != 0) continue;                 // a smaller prime divides p
            for (int multiple = p; multiple <= max; multiple += p) {
                if (smallest[multiple] == 0) smallest[multiple] = p;
            }
        }
        return smallest;
    }

    /** Takes one prime after the other out of x, and multiplies (exponent + 1). */
    static int countDivisors(int x, int[] smallest) {
        int count = 1, rest = x;
        while (rest > 1) {
            int p = smallest[rest], exponent = 0;
            while (rest % p == 0) {
                rest /= p;
                exponent++;
            }
            count *= exponent + 1;
        }
        return count;
    }
}
```

#### Time complexity

**O(M log log M + n log M)**, where M is the largest number.

- The sieve makes M / p steps for each prime p. The sum of 1 / p over the primes up to M grows like log log M, a known result. For M = 10^6 I counted 2,853,708 steps, so less than three per number.
- One x costs at most 19 successful divisions. For each different prime there is one more test that fails, and a number up to 10^6 has at most 7 different primes. So 100,000 numbers cost at most 2.6 million steps.

Together that's about 5 million steps, far below the rough 10^8 per second.

#### Space complexity

**O(M)**: a table of 1,000,001 `int` values is 4 MB. The input numbers need another O(n).

#### The bridge to the next approach

> "I'm done here. But if somebody asks only for the number of divisors and never for the primes, there is an even shorter program. It uses the loop over multiples for all d, not only for primes."

### Alternative: Let every d visit its multiples

#### What I say out loud

> "I turn the question around. I don't ask which d divide x. I ask which x are divided by d. These are the multiples d, 2d, 3d. So each d adds 1 to all its multiples. At the end, each number holds the count of its divisors."

#### Intuition

Finding the divisors of a number needs a search. Finding the multiples of a number doesn't: I walk in steps of d. Here is the start of the table up to 12:

```text
x          1  2  3  4  5  6  7  8  9 10 11 12
d = 1      1  1  1  1  1  1  1  1  1  1  1  1
d = 2         1     1     1     1     1     1
d = 3            1        1        1        1
d = 4               1           1           1
d = 5                  1              1
d = 6                     1                 1
d = 7..12  each adds 1 to its own column only
sum        1  2  2  3  2  4  2  4  3  4  2  6
```

Read a column from top to bottom: the ones are the divisors of x. Read a row: these are the multiples of d.

#### Algorithm

1. Read all numbers and find the largest one, `max`.
2. For d = 1 to `max`: for each multiple of d up to `max`, add 1 to `divisors[multiple]`.
3. Print `divisors[x]` for each x.

#### Why it is correct

Place x gets a 1 from d exactly if x is a multiple of d, and this means that d divides x. Each d has one round. So `divisors[x]` counts each divisor once.

#### Dry run

For x = 18 in Example 1, `max` is 18.

| Round d | 1 | 2 | 3 | 6 | 9 | 18 |
|---|---|---|---|---|---|---|
| `divisors[18]` after it | 1 | 2 | 3 | 4 | 5 | 6 |

All other rounds jump over 18. For example, d = 4 visits 4, 8, 12, 16. In the same way, `divisors[16]` becomes 5 and `divisors[17]` becomes 2.

#### Java code

```java title="Alternative: let every d visit its multiples"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] x = new int[n];
        int max = 1;
        for (int i = 0; i < n; i++) {
            x[i] = Integer.parseInt(in.readLine().trim());
            max = Math.max(max, x[i]);
        }

        int[] divisors = new int[max + 1];
        for (int d = 1; d <= max; d++) {
            for (int multiple = d; multiple <= max; multiple += d) divisors[multiple]++;
        }

        StringBuilder out = new StringBuilder();
        for (int value : x) out.append(divisors[value]).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(M log M + n).** The round of d makes M / d steps. The sum M/1 + M/2 + … + M/M is about M times the natural logarithm of M. For M = 10^6 I counted 13,970,034 steps. This sum is explained on [[cses-common-divisors|Common Divisors]]. It's five times more than the sieve, but still well below 10^8. On my laptop both programs took about 0.1 seconds for 100,000 numbers near 10^6.

#### Space complexity

**O(M)**: one `int` per number, 4 MB.

## 5. Comparison table

n = how many numbers, M = the largest number (at most 10^6), P = the number of primes up to √M (at most 168). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every number | O(sum of all x) | O(n · M) | O(1) |
| 2. Pairs up to the root | O(sum of all √x) | O(n · √M) | O(1) |
| 3. Only primes | O(√M log log M + n · (P + log M)) | O(√M log log M + n · (P + log M)) | O(√M) |
| 4. Smallest prime factors | O(M log log M + n log M) | O(M log log M + n log M) | O(M + n) |
| Alternative: visit multiples | O(M log M + n) | O(M log M + n) | O(M + n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every number | It is the definition | Up to 10^11 steps | As a reference for tests |
| 2. Pairs up to the root | Short, no table, gives the divisors themselves | 10^8 divisions in the worst case | For one number, or a few |
| 3. Only primes | Little memory; works for x up to 10^12 with primes up to 10^6 | A prime costs all 168 tests | If x is too large for a table |
| 4. Smallest prime factors | No failed searches; gives the whole factorisation | A table as long as the largest x | The answer in an interview |
| Alternative: visit multiples | Four lines, no primes | Only the count; five times more steps | If only the count is needed and M is at most some millions |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the pair idea in one sentence with its 10^8 steps. Then explain the formula with the table for 18, and build the sieve.

**Why not the shorter alternative?** For this exact question it is a good answer, and nobody should reject it. I give Approach 4 because interviewers like to go on: the sum of the divisors, all prime factors, common factors of two numbers. The table of smallest primes answers all of these. If you are nervous or late, write the alternative. It has fewer places for mistakes.

**Is it optimal?** Every program must read essentially all n numbers in the worst case, so O(n) is a lower bound. The sieve adds about three steps per number up to M. There are sieves with O(M) steps, but the gain here is tiny.

**When another one is better in practice:** for a single number, take Approach 2. For numbers up to 10^12, a table isn't possible, so take Approach 3 with primes up to 10^6.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all numbers first, because I want the table only as long as the largest number."

> "A 0 in the table means that no prime has been here. When my outer loop comes to p and finds 0, then p is a prime."

> "I write only into empty places. So the smallest prime stays."

> "The inner loop starts at p itself, so that a prime gets itself as smallest factor. Without this, the lookup for a prime would give 0."

> "The loop runs while `rest` is greater than 1. For x = 1 it doesn't run, and the count stays 1."

### Testing out loud

**A normal case, 18:** `smallest[18]` is 2. One division gives 9, count 2. `smallest[9]` is 3. Two divisions give 1, count 2 · 3 = 6. Correct.

**x = 1 alone in the input:** `max` is 1, so the sieve loop doesn't start. The count is 1. Correct.

**The prime 999983:** the table holds 999983 itself. One division, exponent 1, count 2. Correct.

**The square 36:** 2 with exponent 2, then 3 with exponent 2: 3 · 3 = 9. No special case for squares is needed. For 1000000 = 2^6 · 5^6 it's 7 · 7 = 49. Correct.

**The power 524288 = 2^19:** nineteen divisions by 2, count 20. Correct.

**A large prime factor, 999958:** first 2, rest 499979. This is a prime, so the table gives the number itself. The count is 2 · 2 = 4. Correct.

**Official tests:** the site stores five CSES tests for this problem, each with 100 numbers up to 1000. All programs on this page pass them. Since these are small, I also compared the programs with a table of all products a · b ≤ 10^6, for every x up to 3000 and for inputs with 100,000 numbers. Approach 1 was left out where it is too slow.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | 1 and x count; limits; repeats |
| Pairs up to the root | 4 min | The idea, squares, 10^8 steps |
| Formula | 7 min | The table for 18, exponents plus one |
| Sieve with smallest primes | 7 min | The picture up to 18, first visitor wins |
| Code | 7 min | Sieve, splitting, output |
| Test | 5 min | 1, a prime, a square, 18 |
| Challenges and follow-ups | 10 min | Costs, larger x, sum of divisors |
| Reserve | 2 min | |

**Where the time should go:** into the formula and into the reason why the first visitor is the smallest prime.

**If you get stuck:**

1. Write Approach 2. It's correct and nearly fast enough. Say so.
2. If you can't remember the formula, take 12 = 2^2 · 3 and write its divisors into a small table.
3. If the sieve gives you trouble, take the alternative. "Every d visits its multiples" is easy to rebuild.

## 9. Interviewer challenges

### About the idea

#### Why can you add 1 to each exponent and multiply?

**What they are testing:** whether the formula is more than a memory for you.

**How to reason:** a divisor is a choice of exponents. Count the choices, and make sure that nothing is counted twice.

**What I say:** "A divisor of 2^a · 3^b can only contain 2 and 3, and not more often than x does. So it has the form 2^i · 3^j with i from 0 to a and j from 0 to b. That's a + 1 choices and b + 1 choices, and they are independent. Different choices give different numbers, because a number has only one prime factorisation."

**Nuance:** the unique factorisation is really needed. It's a theorem, not a matter of course.

#### Your check says "if the place is empty". What happens without it?

**What they are testing:** whether you know which property of the table you use.

**How to reason:** then the last visitor wins, not the first.

**What I say:** "Then the table would hold the largest prime factor. For this task that's fine too. I'd take the primes out in another order and get the same exponents. I tried it with 16, 17, 18 and 360, and the answers were right. But finding the primes still works only because a prime's place is empty when the outer loop comes to it. That stays true."

**Nuance:** the smallest prime is useful in other tasks, for example when the factors are needed in ascending order.

### About the costs

#### The sieve has two nested loops up to M. Isn't that quadratic?

**What they are testing:** whether you count steps instead of loops.

**How to reason:** the inner loop makes M / p steps, and it runs only for primes.

**What I say:** "The inner loop jumps in steps of p. For p = 2 it's 500,000 steps, for p = 3 it's 333,333, and for all primes above 500,000 it's one step each. I counted the total for a million: 2,853,708 steps. Even if I ran it for every number and not only for primes, it would be about 14 million, because the sum of M / d is about M times ln M."

**Nuance:** the inner loop could start at p · p if the primes are filled in separately. Then p · p must not overflow: for p above 46,340 it doesn't fit into an `int`.

#### What if x can be up to 10^12?

**What they are testing:** whether you know the limits of a table.

**How to reason:** 10^12 entries are impossible. Which approach needs only √x?

**What I say:** "Then I sieve only the primes up to 10^6, there are 78,498. I divide each x by these primes, as in Approach 3. The part that is left is 1 or a prime. That costs at most 78,498 tests per number. For a few hundred numbers it's fine, for 100,000 it's not."

**Nuance:** for even larger numbers there are special methods, such as Pollard's rho algorithm. In an interview it's enough to name them.

## 10. Follow-up questions the interviewer might ask

**"Print the sum of the divisors instead of the count."**
A prime p with exponent e contributes the factor 1 + p + p^2 + … + p^e. Multiply these factors. O(log x) per number after the sieve, O(M) space. The page [[cses-divisor-analysis|Divisor Analysis]] uses this for very large exponents.

**"Print all divisors of x."**
Start with the list [1]. For each prime with exponent e, take every number of the list times p^0, p^1, …, p^e. The time is O(D) for D divisors, plus the splitting. Up to 10^6, D is at most 240, reached for example at 720720. The order isn't sorted.

**"Which number up to M has the most divisors?"**
Compute the count for each number and take the maximum. The alternative gives all counts in O(M log M) time and O(M) space.

**"Do two numbers have a common factor greater than 1?"**
For one pair, compute the greatest common divisor with O(log M) steps and O(1) space. If many numbers must be grouped by common primes, use the table of smallest primes. [[nc-gcd-traversal|Greatest Common Divisor Traversal]] does this.

**"What if the numbers arrive one by one?"**
Build the table up to 10^6 at the start, without knowing the largest number. Then each question costs O(log x). The time to prepare is O(M log log M), the space O(M).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying the exponents.** Without the plus one, Example 1 gives `4 1 2` instead of `5 2 6` (verified). The choice "not at all" is missing.
- **Thinking that 1 is a prime.** Then the factorisation would not be unique, and a loop that divides by 1 never ends.
- **Judging only one number.** √x = 1,000 steps look harmless. With 100,000 numbers it's 10^8.
- **Forgetting what is left after trial division.** A number can have one prime factor above its square root.

### Implementation mistakes

> [!MISTAKE] Counting the root of a square twice
> With `count += 2` for every hit, 16 gives 6 instead of 5 (verified). The 4 is its own partner.

- **`d * d < x` instead of `<=`.** Then 16 gives 4 (verified), because the 4 is missing.
- **Leaving out `rest > 1` in Approach 3.** Then 17 gives 1 instead of 2 (verified).
- **`p * p >= rest` as the stop in Approach 3.** Then 4 gives 2 instead of 3, and 18 gives 4 instead of 6 (verified). For `rest = p * p` there are still two primes inside.
- **`while (rest >= 1)`.** The table has 0 at place 1, and `rest % 0` throws an `ArithmeticException` (verified).
- **`i * i` as `int` in a sieve up to 10^6.** For i above 46,340 the product is too large and can become negative. With `primesUpTo(1000000)`, Approach 3 stops with an `ArrayIndexOutOfBoundsException` (verified). Use `long`, or start at i as in Approach 4.

## 12. Pattern recognition

**The pattern:** split numbers into primes, and prepare the smallest prime factor of every number in the range with one sieve.

**Signals in the problem statement:**

- Many questions about divisors, factors or common factors.
- The values are at most some millions, so a table over all values fits.
- The answer depends only on the exponents of the primes.

**Related problems in this list:**

- [[cses-common-divisors|Common Divisors]]: walks over multiples to find the largest common divisor of two numbers.
- [[cses-sum-of-divisors|Sum of Divisors]]: again asks which numbers a divisor d belongs to, but for a range up to 10^12.
- [[cses-divisor-analysis|Divisor Analysis]]: number, sum and product of the divisors, from a given factorisation.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: uses prime factors to count pairs without a common factor.
- [[nc-gcd-traversal|Greatest Common Divisor Traversal]]: smallest prime factors together with union-find.
- [[cses-next-prime|Next Prime]]: testing single large numbers for being prime.

**Takeaway:** if you search for the same kind of fact again and again in a small range, let a sieve write the fact down for every number once.

## 13. 60-second revision card

**Key insight:** if x = p^a · q^b · …, then x has (a + 1)(b + 1)… divisors. A sieve that stores the first prime at each number gives the factorisation without a search.

**Invariant:** `count` is the number of divisors of the part that was divided out, and `rest` shares no prime with it.

**Complexity:** O(M log log M) for the table, O(log x) per number, O(M) space.

**Code skeleton:**

```java title="Counting Divisors with smallest prime factors"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), max = 1_000_000;
        int[] smallest = new int[max + 1];
        for (int p = 2; p <= max; p++) {
            if (smallest[p] != 0) continue;
            for (int m = p; m <= max; m += p) if (smallest[m] == 0) smallest[m] = p;
        }
        StringBuilder out = new StringBuilder();
        while (n-- > 0) {
            int rest = Integer.parseInt(in.readLine().trim()), count = 1;
            while (rest > 1) {
                int p = smallest[rest], factor = 1;
                while (rest % p == 0) {
                    rest /= p;
                    factor++;
                }
                count *= factor;
            }
            out.append(count).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- x = 1 has one divisor; the loop must not start.
- Exponent plus one.
- Write only into empty places of the table, and start at p itself.
- In the pair solution: the root of a square counts once.

**What to say in one breath:** "A divisor chooses how often it uses each prime, so I multiply the exponents plus one. To get the exponents fast, I sieve up to a million and store the smallest prime of every number. Then each x falls apart by lookups: divide by its smallest prime, count, go on with the rest."
