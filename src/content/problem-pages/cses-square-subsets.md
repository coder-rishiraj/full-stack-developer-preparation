---
problemId: cses-square-subsets
title: Square Subsets
source: cses
sourceUrl: https://cses.fi/problemset/task/3193
difficulty: hard
patterns: [additional, linear-basis, number-theory, bit-manipulation, counting]
relatedLessons: [a13-xor-tricks, a13-bitmasking, a13-and-or-xor, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array of n integers. Choose any of them and multiply the chosen numbers. In how many ways can you choose so that the product is a square number, such as 1, 4, 9 or 36? Choosing nothing counts, too: its product is 1. Equal numbers at different positions are different choices. Print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

```text
Input            Output
4                4
2 2 3 6
```

The four ways are: nothing; the two 2s (product 4); the first 2 with 3 and 6 (product 36); the second 2 with 3 and 6 (product 36).

**Example 2** (an extra example)

- Input: `5`, then `142 213 6 71 71`
- Output: `4`
- Why: 142 = 2 · 71, 213 = 3 · 71 and 6 = 2 · 3. The product of these three is 2² · 3² · 71², a square. The two numbers 71 give a square as well. So the four ways are: nothing, the first three, the last two, and all five.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- 1 ≤ x_i ≤ 5000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The products are gigantic, so the first task is to find out what you really need to know about a product.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write 2, 3, 6, 12 and 36 as products of primes. How do you recognize a square?
3. For each number, write down only the information that matters for this. What happens to it when two numbers are multiplied?
4. How many primes are there below 5000? Which of them can appear twice in one number?
5. Test with the single numbers 1, 2 and 64, and with three equal numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A product is a square exactly if each prime divides it an even number of times. So "even or odd" per prime is all you need. What happens to even and odd when you multiply two numbers?

> [!HINT] Hint 2: the kind of tool you need
> Write each number as a row of bits, one bit per prime, 1 for odd. Multiplying means xor of the rows. You count the selections whose xor is 0. If a number's row can be built from earlier rows, the count doubles. If not, it stays. A linear basis (elimination with xor) tests this.

> [!HINT] Hint 3: almost the whole plan
> A number up to 5000 has at most one prime factor above 70, since 71 · 71 = 5041. Only 19 primes are below 70. So a row is a mask of 19 bits plus at most one large prime. The first number with a large prime p is always new: remember its mask. For each later number with p, xor its mask with the remembered one; then p has disappeared. Insert the mask into a basis with 19 places. If it becomes 0, double the answer modulo 10^9 + 7.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 and Example 2 both give 4
- [ ] `64` gives 2, and `2` gives 1
- [ ] `5 5 5` gives 4
- [ ] I can say why the answer is always a power of two
- [ ] I can say how many steps my solution needs for n = 5000

## 3. Interview script: understand the problem (≈4 min)

**Me:** Do equal numbers count as different choices? In the example there are two 2s.

**Interviewer:** Yes. The position matters.

**Me:** And the empty choice has the product 1, which is a square. So the answer is at least 1.

**Interviewer:** Correct.

**Me:** The product of 5000 numbers up to 5000 has more than 18,000 digits. I don't want to calculate it. Let me write the example with primes.

```text
2 = 2^1
2 = 2^1
3 =       3^1
6 = 2^1 * 3^1

2 * 3 * 6 = 2^2 * 3^2 = (2 * 3)^2        both exponents are even
2 * 2 * 3 = 2^2 * 3^1                    the 3 is left alone
```

**Me:** A number is a square exactly if all exponents are even. Then I can give half of each exponent to the root. So I only need to know, for each prime, if its exponent is even or odd.

**Interviewer:** How many primes are there?

**Me:** Up to 5000, I think several hundred; a program can count them. If I need a bit for each of them, a number becomes a long row of bits.

**Interviewer:** And how do the rows behave when you multiply?

**Me:** Exponents are added. Odd plus odd is even, odd plus even is odd. That's xor. So the question is: how many selections of rows have the xor 0?

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5000 | 2^n selections are impossible. n² = 2.5 · 10^7 steps are fine. |
| 1 ≤ x_i ≤ 5000 | Only primes up to 5000 matter. There are 669 of them (counted by program). |
| Modulo 10^9 + 7 | The count can be 2^5000. I reduce after each doubling. |
| Time limit 1 s | A few times 10^7 simple steps are safe. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Positions matter, not values | Equal numbers are separate choices. |
| The empty choice counts | The count starts at 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The number 1 is a normal member | It has no primes, so it never changes whether a product is a square. |
| Each number has a unique product of primes | This is a well-known theorem. It makes "the exponent of a prime" a clear notion. |

### Edge cases I will keep in mind

- A single `1`, a single `2`, a single square `64`.
- Only squares: `4 9 4900`.
- Equal numbers: `5 5 5`.
- Two numbers with the same large prime that don't form a square: `71 142`, and with a helper: `71 142 2`.
- The largest values: `4999 5000`, and `4999 4999`.
- n = 5000 ones: every choice is good, and the answer is 2^5000 modulo 10^9 + 7.

## 4. Think out loud: from first idea to best solution

> "I start with all selections and the exponents of the primes. Then I notice that only even or odd matters. A table over the possible 'odd' sets works for the small primes, and large primes are special, as a number has at most one of them. In the end the xor view gives me elimination, and both ideas together give a very small program."

### Approach 1: Try all selections (too slow)

#### What I say out loud

> "I take or skip each number and keep the exponent of each prime in an array. When all numbers are decided, I check whether all exponents are even."

#### Intuition

I never calculate the product. The array of exponents describes it completely.

#### Algorithm

1. `takeOrSkip(i)`: if all numbers are decided, return 1 if every exponent is even, else 0.
2. Count the ways that skip number i.
3. Add the prime factors of x[i] to the exponents, count the ways that take it, and remove the factors again.

The prime factors come from trial division: divide by 2 as often as possible, then by 3, and so on. What is left at the end is a prime.

#### Why it is correct

Each selection is one path of decisions, so it's counted once. A number is a square exactly if all its exponents are even: a square r² has twice the exponents of r, and with even exponents, half of them give a root. Removing the factors after the call ("undo") brings the array back, so the next path starts correctly.

#### Dry run

Example 1. The exponents at the ends of all 16 paths, with "skip" first:

| Taken | Exponents | Good? |
|---|---|---|
| nothing | none | yes |
| 6 | 2^1, 3^1 | no |
| 3 | 3^1 | no |
| 3, 6 | 2^1, 3^2 | no |
| second 2 | 2^1 | no |
| second 2, 6 | 2^2, 3^1 | no |
| second 2, 3 | 2^1, 3^1 | no |
| second 2, 3, 6 | 2^2, 3^2 | yes |
| first 2 | 2^1 | no |
| first 2, 6 | 2^2, 3^1 | no |
| first 2, 3 | 2^1, 3^1 | no |
| first 2, 3, 6 | 2^2, 3^2 | yes |
| both 2s | 2^2 | yes |
| both 2s, 6 | 2^3, 3^1 | no |
| both 2s, 3 | 2^2, 3^1 | no |
| both 2s, 3, 6 | 2^3, 3^2 | no |

Four are good.

#### Java code

```java title="Approach 1: try all selections (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        System.out.println(takeOrSkip(x, 0, new int[5001]) % 1_000_000_007);
    }

    /** Number of good subsets; exponent[p] = how often p divides the product of the numbers taken before i. */
    static long takeOrSkip(int[] x, int i, int[] exponent) {
        if (i == x.length) {
            for (int e : exponent) if (e % 2 == 1) return 0;
            return 1;
        }
        long count = takeOrSkip(x, i + 1, exponent);        // skip x[i]
        change(exponent, x[i], 1);
        count += takeOrSkip(x, i + 1, exponent);            // take x[i]
        change(exponent, x[i], -1);                         // undo
        return count;
    }

    /** Adds amount to the exponent of each prime factor of x, once per occurrence. */
    static void change(int[] exponent, int x, int amount) {
        for (int p = 2; p * p <= x; p++) {
            while (x % p == 0) {
                exponent[p] += amount;
                x /= p;
            }
        }
        if (x > 1) exponent[x] += amount;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · V)**, where V = 5000 is the largest value: each of the 2^n ends goes through the array of exponents. (Checking only the primes that occur would be faster, but the 2^n stays.) About 15 numbers are possible.

#### Space complexity

**O(n + V)** for the recursion and the array.

#### The bridge to the next approach

> "Many paths end with the same set of odd exponents. In the table, 'only 3 is odd' appears four times. For the rest of the decisions, only this set matters. So I count the ways per set. How many sets are there? With 669 primes, up to 2^669. That's hopeless. But large primes are rare inside a number: 71 · 71 = 5041 is above 5000. So each number has at most one prime factor above 70. Maybe I can treat those separately."

### Approach 2: A table over the small primes, large primes in groups (too slow)

#### What I say out loud

> "There are 19 primes below 70. I keep a table: for each set of small primes, how many selections have exactly these primes odd. Numbers with the same large prime are handled together, with a second table for 'this prime is odd now'. At the end of the group, the second table is thrown away."

#### Intuition

A set of small primes is written as a number with 19 bits, a **mask** (see [[a13-bitmasking|Bitmasking]]). Bit 0 stands for 2, bit 1 for 3, bit 2 for 5, and so on. Taking a number x changes a set s to `s ^ mask(x)`: exactly the primes with an odd exponent in x flip.

After a group with the large prime p, no other number contains p. If p is odd then, nobody can repair it.

```text
group p = 71:   142 = 2 * 71     213 = 3 * 71     71     71

ways[s]   71 is even so far      swaps with odd[s] when a number is taken
odd[s]    71 is odd so far       thrown away after the group
```

#### Algorithm

1. Split each x into its small mask and its large prime (1 if there's none). Put equal large primes into one group.
2. `ways[0] = 1`. For each number without a large prime: `new[s] = ways[s] + ways[s ^ mask]`.
3. For each group with a large prime: start with an empty table `odd`. For each number: `new ways[s] = ways[s] + odd[s ^ mask]` and `new odd[s] = odd[s] + ways[s ^ mask]`. Afterwards, drop `odd`.
4. The answer is `ways[0]`.

#### Why it is correct

**Invariant:** `ways[s]` is the number of selections of the finished numbers in which exactly the small primes in s are odd, and all large primes are even except possibly the current one, which is counted in `odd`. Each new number is either skipped (the set stays) or taken (the set changes by its mask, and the large prime switches between the two tables). After the group, selections with an odd p can never become squares.

#### Dry run

Example 2. First the number without a large prime, then the group of 71. The tables show only the places that are not 0; the places are masks (1 = {2}, 2 = {3}, 3 = {2, 3}).

| Number | mask | ways | odd |
|---|---|---|---|
| 6 | 3 | 0: 1, 3: 1 | |
| 142 | 1 | 0: 1, 3: 1 | 1: 1, 2: 1 |
| 213 | 2 | 0: 2, 3: 2 | 1: 2, 2: 2 |
| 71 | 0 | 0: 2, 1: 2, 2: 2, 3: 2 | 0: 2, 1: 2, 2: 2, 3: 2 |
| 71 | 0 | 0: 4, 1: 4, 2: 4, 3: 4 | 0: 4, 1: 4, 2: 4, 3: 4 |

The answer is `ways[0]` = 4. For Example 1, all numbers are small, and `ways[0]` goes 1, 2, 2, 4.

#### Java code

```java title="Approach 2: a table over the small primes (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int[] SMALL = {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        List<List<Integer>> groups = new ArrayList<>();     // groups.get(p) = small masks of the numbers with large prime p
        for (int p = 0; p <= 5000; p++) groups.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            int x = read(in);
            groups.get(largePrime(x)).add(smallMask(x));
        }

        int[] ways = new int[1 << SMALL.length];            // ways[s]: exactly the small primes of s are odd
        ways[0] = 1;
        for (int mask : groups.get(1)) ways = addTables(ways, ways, mask);
        for (int p = 71; p <= 5000; p++) {
            if (groups.get(p).isEmpty()) continue;
            int[] odd = new int[ways.length];               // the same, but p is odd too
            for (int mask : groups.get(p)) {
                int[] nextWays = addTables(ways, odd, mask);
                odd = addTables(odd, ways, mask);
                ways = nextWays;
            }                                               // odd is dropped: nobody else can repair p
        }
        System.out.println(ways[0]);
    }

    /** result[s] = skip[s] + take[s ^ mask]. */
    static int[] addTables(int[] skip, int[] take, int mask) {
        int[] result = new int[skip.length];
        for (int s = 0; s < result.length; s++) {
            int sum = skip[s] + take[s ^ mask];
            result[s] = sum >= MOD ? sum - MOD : sum;
        }
        return result;
    }

    /** Bit i of the result is 1 if SMALL[i] divides x an odd number of times. */
    static int smallMask(int x) {
        int mask = 0;
        for (int i = 0; i < SMALL.length; i++) {
            while (x % SMALL[i] == 0) {
                mask ^= 1 << i;
                x /= SMALL[i];
            }
        }
        return mask;
    }

    /** The prime factor above 70 of x, or 1 if there is none. */
    static int largePrime(int x) {
        for (int p : SMALL) while (x % p == 0) x /= p;
        return x;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · 2^s)**, where s = 19 is the number of small primes. A table has 524,288 places, and each number fills one or two of them. For n = 5000 that's up to 5 · 10^9 additions. For the numbers 1 to 5000, the program took about 3.5 seconds on my laptop (one run, JDK 17). The limit is 1 second.

#### Space complexity

**O(2^s + n)**: a few tables with 2^19 `int` values, 2 MB each.

#### The bridge to the next approach

> "Look at the tables: all entries that aren't 0 are equal, always. In the last line all are 4. So a table with half a million places holds very little information: which sets are possible, and one common count.
>
> This is the behaviour of xor. If a new row can be built from earlier rows, all counts double. If not, the number of possible sets doubles and the counts stay. So I need only this one test, for each number. And this is what a linear basis does."

### Approach 3: Rows of bits and elimination

#### What I say out loud

> "Each number is a row with 669 bits, one per prime. I keep a basis of rows with different highest columns. For a new row I remove the highest 1 again and again. If it becomes all zeros, the answer doubles. Otherwise I store it, and the answer stays."

#### Intuition

```text
prime          2  3  5  7 ...        as a row of bits
 2             1  0  0  0            odd exponents only
 3             0  1  0  0
 6             1  1  0  0
12 = 2^2 * 3   0  1  0  0            the 2 is even, so it's 0
```

Multiplying numbers is xor of rows. A square is the row of zeros.

**When does a new number x double the answer?** Look at the good selections that contain x. The other chosen numbers must have a xor equal to the row of x.

- The row of x can't be built from earlier rows: then no good selection contains x. The count stays.
- It can be built: then there are *as many* selections of earlier numbers for this row as for the row of zeros. The count doubles.

The words "as many" are the key. Fix one selection T of earlier numbers that gives the row of x. Combining a selection with T (numbers in both drop out) turns every selection for zero into one for x, and back again. So they match one to one.

The test "can it be built?" is the linear basis from [[cses-maximum-xor-subset|Maximum Xor Subset]]. Here a number has 669 bits instead of 30, so I store it in 11 `long` values.

#### Algorithm

1. Find the primes up to 5000 with a sieve (see [[cses-next-prime|Next Prime]]) and number them 0 to 668.
2. For each x, build the row: flip the bit of p for each prime factor p, as often as it occurs.
3. Go through the columns from the highest to the lowest. If the row has a 1 and the column is free, store the row and stop. If it is taken, xor the stored row.
4. If the row became 0, double the answer modulo 10^9 + 7.

#### Why it is correct

The basis can build the same rows as all numbers so far, and its rows have different highest columns. So a row becomes 0 exactly if it can be built from earlier ones; the proof is the same as for single numbers. By the argument above, the answer doubles exactly in this case. At the start there are no numbers, and only the empty selection is good, so the answer is 1.

#### Dry run

Example 1. Column 0 is the prime 2, column 1 is the prime 3.

| Number | Row (columns with a 1) | What happens | answer |
|---|---|---|---|
| 2 | 0 | column 0 is free: store {0} | 1 |
| 2 | 0 | column 0 is taken: {0} ^ {0} = {} | 2 |
| 3 | 1 | column 1 is free: store {1} | 2 |
| 6 | 0, 1 | column 1: {0, 1} ^ {1} = {0}; column 0: {0} ^ {0} = {} | 4 |

Example 2. The prime 71 has the column 19.

| Number | Row | What happens | answer |
|---|---|---|---|
| 142 | 0, 19 | column 19 is free: store {0, 19} | 1 |
| 213 | 1, 19 | ^ {0, 19} gives {0, 1}; column 1 is free: store {0, 1} | 1 |
| 6 | 0, 1 | ^ {0, 1} gives {} | 2 |
| 71 | 19 | ^ {0, 19} gives {0}; column 0 is free: store {0} | 2 |
| 71 | 19 | ^ {0, 19} gives {0}; ^ {0} gives {} | 4 |

#### Java code

```java title="Approach 3: rows of bits and elimination"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int COLUMNS = 669;                         // the number of primes up to 5000

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] number = numberThePrimes();                   // number[p] = 0, 1, 2, ... for p = 2, 3, 5, ...
        long[][] basis = new long[COLUMNS][];               // basis[c]: a row whose highest 1 is in column c
        long answer = 1;
        for (int i = 0; i < n; i++) {
            if (!insert(basis, parityRow(read(in), number))) answer = answer * 2 % 1_000_000_007;
        }
        System.out.println(answer);
    }

    static int[] numberThePrimes() {
        boolean[] composite = new boolean[5001];
        int[] number = new int[5001];
        int count = 0;
        for (int p = 2; p <= 5000; p++) {
            if (composite[p]) continue;
            number[p] = count++;
            for (int m = p * p; m <= 5000; m += p) composite[m] = true;
        }
        return number;
    }

    /** One bit per prime: 1 if the prime divides x an odd number of times. */
    static long[] parityRow(int x, int[] number) {
        long[] row = new long[(COLUMNS + 63) / 64];
        for (int p = 2; p * p <= x; p++) {
            while (x % p == 0) {
                row[number[p] / 64] ^= 1L << number[p] % 64;
                x /= p;
            }
        }
        if (x > 1) row[number[x] / 64] ^= 1L << number[x] % 64;
        return row;
    }

    /** True if the row is not a xor of earlier rows. Then the basis gets one more row. */
    static boolean insert(long[][] basis, long[] row) {
        for (int c = COLUMNS - 1; c >= 0; c--) {
            if ((row[c / 64] >> c % 64 & 1) == 0) continue;
            if (basis[c] == null) {
                basis[c] = row;
                return true;
            }
            for (int w = 0; w < row.length; w++) row[w] ^= basis[c][w];
        }
        return false;                                       // the row became 0
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · P · P / 64)** in the worst case, where P = 669 is the number of primes: for each number, the loop looks at all 669 columns, and each xor touches 11 `long` values. That bound is 5000 · 669 · 11 ≈ 3.7 · 10^7 steps. In practice there are few xors, because a number up to 5000 has at most 5 different prime factors. For the numbers from 5000 down to 1, I counted 14,017 row xors in total. The program took about 0.05 seconds on my laptop (three runs, JDK 17).

#### Space complexity

**O(P²/64)**: at most 669 rows with 11 `long` values, about 59 KB, plus the array for the primes.

#### The bridge to the next approach

> "This is already fast enough, and it works for any kind of rows. But most columns belong to large primes, and each number has at most one of them. If the highest column of a row is a large prime, one xor removes it. What's left has only 19 bits. So all the rows of 11 `long` values are unnecessary. A single `int` is enough, and I don't even need a sieve."

### Approach 4: One partner per large prime, and a basis of 19 bits (recommended)

#### What I say out loud

> "Each number is a small mask plus at most one large prime. The first number with a large prime p is always new. I remember its mask. Every later number with p is combined with it, and p is gone. So everything ends up in a basis of 19-bit numbers. When a mask becomes 0, I double the answer."

#### Intuition

It is the same elimination, with the large primes as the highest columns. The stored row of a large prime p is its first number, the **partner** for all later ones.

```mermaid title="What happens to one number x"
flowchart TD
    X["x"] --> D["divide by the 19 small primes: mask, rest"]
    D --> L{"rest above 1?"}
    L -->|"no"| B["insert mask into the 19-bit basis"]
    L -->|"yes, a large prime p"| F{"first number with p?"}
    F -->|"yes"| N["remember mask as partner of p: new"]
    F -->|"no"| C["mask = mask ^ partner of p"]
    C --> B
    B --> Z{"mask became 0?"}
    Z -->|"yes"| Y["answer doubles"]
    Z -->|"no"| S["stored in the basis: new"]
```

Notice that the large prime disappears before the basis is touched. The basis never sees anything but small primes.

**Why the rest is one prime.** After dividing by all primes up to 67, only primes from 71 on are left. Two of them would give at least 71 · 71 = 5041, which is more than 5000. So the rest is 1 or a single prime. Its exponent is 1, so it is odd.

#### Algorithm

1. `partner[p] = -1` for all p. The basis has 19 empty places, and `answer = 1`.
2. For each x: divide by each small prime as long as possible, and flip its bit in `mask` each time.
3. If the rest x is above 1 and has no partner yet, set `partner[x] = mask`. The number is new, so go on with the next one.
4. If it has a partner, `mask ^= partner[x]`.
5. Insert `mask` into the basis. If it becomes 0, double the answer modulo 10^9 + 7.

#### Why it is correct

It's Approach 3 with the columns in this order: large primes on top, small ones below. I compare step by step.

- **The first number with p.** Its highest column is p, and this column is free. So the row is stored. That's `partner[p]`.
- **A later number with p.** Column p is taken, and one xor with the stored row clears it. Neither row has another large prime, so only small columns are left: `mask ^ partner[p]`.
- **The rest.** From here on, all rows have only small columns, and the elimination runs inside 19 bits.

So exactly the same numbers are "new" or "known", and the argument for the doubling holds as before.

The value −1 for "no partner" is needed because the mask 0 is a real partner: the number 71 itself has no small primes.

**The 30-second version to say to the interviewer:**

> "A product is a square if every prime has an even exponent. So each number is a row of bits, one per prime, and multiplying is xor. I count selections with xor zero. If a new row can be built from earlier rows, each good selection has a partner that contains the new number, so the count doubles. Otherwise no good selection contains it. The test is elimination. Numbers up to 5000 have at most one prime above 70. The first number with that prime removes it from all later ones, and a basis for the 19 small primes does the rest."

#### Dry run

Example 1: masks with bit 0 for the prime 2 and bit 1 for the prime 3.

| x | mask | Large prime | Basis step | answer |
|---|---|---|---|---|
| 2 | `01` | none | bit 0 is free: store `01` | 1 |
| 2 | `01` | none | `01` ^ `01` = 0 | 2 |
| 3 | `10` | none | bit 1 is free: store `10` | 2 |
| 6 | `11` | none | `11` ^ `10` = `01`, `01` ^ `01` = 0 | 4 |

Example 2:

| x | mask | Large prime | Mask with the partner | Basis step | answer |
|---|---|---|---|---|---|
| 142 | `01` | 71, first time | | partner of 71 is `01` | 1 |
| 213 | `10` | 71 | `10` ^ `01` = `11` | bit 1 is free: store `11` | 1 |
| 6 | `11` | none | | `11` ^ `11` = 0 | 2 |
| 71 | `00` | 71 | `00` ^ `01` = `01` | bit 0 is free: store `01` | 2 |
| 71 | `00` | 71 | `00` ^ `01` = `01` | `01` ^ `01` = 0 | 4 |

#### Java code

```java title="Approach 4: one partner per large prime, and a basis of 19 bits (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int[] SMALL = {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] partner = new int[5001];                      // small mask of the first number with large prime p
        Arrays.fill(partner, -1);                           // -1: no such number yet
        int[] basis = new int[SMALL.length];                // basis[b]: a small mask with highest bit b, or 0
        long answer = 1;
        for (int i = 0; i < n; i++) {
            int x = read(in), mask = 0;
            for (int s = 0; s < SMALL.length; s++) {
                while (x % SMALL[s] == 0) {
                    mask ^= 1 << s;                         // even or odd changes
                    x /= SMALL[s];
                }
            }
            if (x > 1) {                                    // x is now one prime above 70
                if (partner[x] < 0) {
                    partner[x] = mask;                      // the first number with this prime: new
                    continue;
                }
                mask ^= partner[x];                         // together with the first one, x disappears
            }
            if (!insert(basis, mask)) answer = answer * 2 % 1_000_000_007;
        }
        System.out.println(answer);
    }

    /** True if mask is not a xor of earlier masks. Then the basis gets one more mask. */
    static boolean insert(int[] basis, int mask) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((mask >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = mask;
                return true;
            }
            mask ^= basis[b];                               // bit b becomes 0
        }
        return false;                                       // mask became 0
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (s + log V))**, where s = 19 is the number of small primes and V = 5000. For each number there are 19 small primes to test, at most 12 successful divisions (2^12 = 4096), and at most 19 steps in the basis. That's about 50 steps per number, so 250,000 for n = 5000. The whole program took about 0.05 seconds on my laptop, and most of this is the start of the JVM. So the difference to Approach 3 can't be felt here. The gain is less code and less memory.

#### Space complexity

**O(V)**: one `int` per possible large prime, 5001 places, and 19 numbers for the basis.

## 5. Comparison table

n = number of values, V = 5000 = largest value, P = 669 = primes up to V, s = 19 = primes below 70. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All selections | O(2^n · V) | O(2^n · V) | O(n + V) |
| 2. Table over the small primes | O(n · 2^s) | O(n · 2^s) | O(2^s + n) |
| 3. Rows of bits and elimination | O(n · P · P / 64) | O(n · P · P / 64) | O(P² / 64 + V) |
| 4. Partner and 19-bit basis | O(n · (s + log V)) | O(n · (s + log V)) | O(V) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All selections | Direct | Exponential | To check other programs |
| 2. Table over the small primes | No knowledge about xor structure needed | Up to 5 · 10^9 additions | If more than "square or not" is asked, for example weights |
| 3. Rows of bits and elimination | Works for any rows; no trick about large primes | More code: sieve and `long` arrays | If the values are larger, or the trick doesn't come to mind |
| 4. Partner and 19-bit basis | Little code, no sieve, `int` only | Uses 71² > 5000 | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. But say the general idea of Approach 3 first: rows, xor, doubling. The large primes are only a way to make the rows short. If you feel unsure about the partner step, write Approach 3. It is fast enough, too.

**Is it optimal?** In the worst case, a correct program must read essentially all n numbers. The work per number is about 50 steps. There is nothing worth gaining.

**When another one is better in practice:** if the numbers went up to 10^6, only primes above 1000 would be limited to one per number. There are 168 smaller primes, which don't fit into one `int`. Then short rows of `long` values are the natural choice.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "The list has the 19 primes below 70. The next prime is 71, and 71 squared is 5041. That's more than 5000, so at most one larger prime can be left."

> "I flip the bit with `^=` for each division. So an even number of divisions gives 0 again."

> "`partner` starts with −1, not 0. The number 71 alone has the mask 0, and that's a valid partner."

> "The first number with a large prime is new. So I `continue` without touching the basis or the answer."

> "The answer doubles when the mask becomes 0. I use `long` and take the remainder each time."

### Testing out loud

**A normal case, Example 1:** the second 2 and the 6 become 0. So the answer doubles twice, and it prints 4. Correct.

**A single `1`:** no primes, the mask is 0, and the answer doubles. It prints 2: nothing, or the 1. Correct.

**A single `2`:** the mask `1` is stored. It prints 1. Correct.

**A single square, `64`:** 64 = 2^6, so bit 0 is flipped six times and is 0. It prints 2. Correct.

**Only squares, `4 9 4900`:** all masks are 0, since 4900 = 2² · 5² · 7². The answer goes 2, 4, 8. Correct.

**Equal numbers, `5 5 5`:** the first is stored, the other two become 0. It prints 4: nothing, and three pairs. Correct.

**Same large prime, `71 142`:** 71 is the partner with the mask 0. 142 has the mask `1`, which is stored. It prints 1. With another `2`, the mask becomes 0, and it prints 2: nothing, or all three, since 71 · 142 · 2 = 142². Correct.

**Largest values, `4999 5000` and `4999 4999`:** 4999 is a prime, so it's a partner. 5000 = 2³ · 5⁴ has the mask `1`, which is stored. It prints 1. For `4999 4999`, the second one becomes 0, and it prints 2. Correct.

**5000 ones:** every number doubles the answer. The program prints 2^5000 modulo 10^9 + 7 = 860192575. One of the official tests has this input. Correct.

**Official tests:** the site stores 8 of the CSES tests, four of them with n = 5000. Approaches 3 and 4 pass all of them. Approach 2 passes the four small ones, and I didn't run it on the large ones. Approach 1 passes the three with n ≤ 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions count, empty choice |
| Squares and exponents | 5 min | Even or odd, rows, xor |
| The doubling argument | 8 min | Two cases for a new row |
| Elimination | 6 min | Basis with different highest columns |
| Large primes | 5 min | 71² > 5000, partner |
| Code | 8 min | Factorizing, partner, basis |
| Test | 5 min | Example 1, `71 142 2`, `64` |
| Challenges and follow-ups | 3 min | |
| Reserve | 2 min | |

**Where the time should go:** into the doubling argument. It turns a counting problem into a yes-or-no test per number.

**If you get stuck:**

1. Write the numbers as products of primes. The word "even" appears by itself.
2. If you have the rows but no way to count, take small numbers and count the good selections after each new number. You'll see 1, 2, 2, 4 for the example.
3. If you know elimination only for single numbers, use an array of `long` or a `BitSet` as the row. The steps are the same.

## 9. Interviewer challenges

### About the idea

#### Why is the answer always a power of two?

**What they are testing:** whether you can explain the structure and not only the program.

**How to reason:** what happens to the number of good selections with each new number?

**What I say:** "I start with 1. A new number whose row can be built from earlier rows doubles the count: each good selection without it has exactly one partner with it. A number with a new row is in no good selection, so the count stays. After n numbers, r of them were new, and the answer is 2^(n − r)."

**Nuance:** r is the rank. It doesn't depend on the order of the numbers. For the numbers 1 to 5000, each of the 669 primes is in the list itself, so r = 669 and the answer is 2^4331 modulo 10^9 + 7 = 878708791.

#### Couldn't you group equal numbers and choose an even count from each?

**What they are testing:** whether you notice solutions that combine different numbers.

**How to reason:** test the idea on Example 1.

**What I say:** "That counts only products of pairs of equal numbers. In Example 1, it finds 'nothing' and 'both 2s'. But 2 · 3 · 6 = 36 is a square, too, with three different numbers. Different numbers can complete each other, and that's why I need the test over all rows."

**Nuance:** equal numbers do have one simple effect: each repetition is a known row, so it always doubles the answer.

### About the implementation

#### Which number becomes the partner of a large prime? Does it matter?

**What they are testing:** whether you understand the partner step as elimination.

**How to reason:** take two numbers with the same large prime and swap them.

**What I say:** "The first one that arrives. Any other choice gives the same count. If a and b both contain p, the step produces the mask of a xor the mask of b, whichever comes first. With more numbers, all differences to the partner are formed, and they can build the same masks for every choice of the partner."

**Nuance:** I must not remove the partner afterwards. All later numbers with p need it.

## 10. Follow-up questions the interviewer might ask

**"Count the selections whose product is a perfect cube."**
Then the exponents matter modulo 3. Rows have entries 0, 1, 2, and elimination works modulo 3, with inverses. The answer isn't given by the rank alone, though: each number may be taken 0 or 1 times, not 2 times. So this version is much harder, and I would first look for a table over small cases.

**"The product must be K times a square."**
Build the row of K. If it can't be built from the rows, the answer is 0. Otherwise it's 2^(n − r) as well, because every possible row has equally many selections. Same time and space.

**"Print one non-empty selection."**
Store with each basis row which numbers it consists of, as a bit set over the at most 669 stored numbers. When a number becomes 0, its set together with the number itself is an answer. If no number ever becomes 0, there is none. O(n · P · P / 64) time.

**"Numbers up to 10^6, n = 5000."**
There are 78,498 primes, but only primes that occur matter. The rows can be stored as sorted lists of primes or as bit sets over the primes that occur. By the rule for large primes, only the 168 primes below 1000 need a dense row. O(n · 168 · 168 / 64) steps plus the factorization.

**"Which numbers are useless?"**
A number is in no good selection exactly if its row can't be built from the *other* rows. Checking this for all numbers needs the reduced form of the whole matrix. O(n · P · P / 64) time or more, depending on the method.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Calculating the product.** It has thousands of digits, and testing it modulo a prime doesn't tell you whether it's a square.
- **Printing 2^r instead of 2^(n − r).** For `5 5 5` that gives 2 instead of 4 (verified). For Example 1 both are 4, so this example hides the mistake.
- **Taking "contains the prime" instead of "odd exponent".** With `mask |= 1 << s`, the number 64 gives 1 instead of 2 (verified).
- **Ignoring large primes.** Without the partner step, `71 142` gives 2 instead of 1, and Example 2 gives 8 instead of 4 (verified). Example 1 is still right, because it has no large primes.

### Implementation mistakes

> [!MISTAKE] Forgetting the last prime factor
> Trial division stops when p · p is larger than the rest. A rest above 1 is a prime, too. Without `if (x > 1)` in Approach 3, Example 1 gives 8 instead of 4 (verified).

- **Not reducing modulo 10^9 + 7.** For the numbers 1 to 5000, the program then prints 0 (verified), because 2^4331 has only zeros in its lowest 64 bits.
- **0 as the mark for "no partner".** The number 71 has the mask 0 and is then never recognized as a partner: `71 71` gives 1 instead of 2 (verified).
- **Treating every number with a large prime as new.** If the check for an existing partner is missing, `4999 4999` gives 1 instead of 2 (verified).
- **`1 << c` for columns above 31.** Rows with `long` values need `1L << c % 64`.

## 12. Pattern recognition

**The pattern:** translate "is a square" into "all parities are 0". Then counting selections becomes counting xors that are 0, and the rank gives the answer.

**Signals in the problem statement:**

- "The product is a square", or any condition of the form "each kind appears an even number of times".
- Counting selections modulo a prime, with n far above 20.
- Values so small that few primes can be involved.

**Related problems in this list:**

- [[cses-maximum-xor-subset|Maximum Xor Subset]]: teaches the basis with 30-bit numbers.
- [[cses-number-of-subset-xors|Number of Subset Xors]]: counts the different results, 2^r.
- [[cses-k-subset-xors|K Subset Xors]]: uses that each result appears 2^(n − r) times.
- [[cses-system-of-linear-equations|System of Linear Equations]]: elimination with remainders of a prime.
- [[cses-gcd-subsets|GCD Subsets]]: counts selections by a property of their divisors.
- [[cses-next-prime|Next Prime]]: explains the sieve and trial division.

**Takeaway:** if only even or odd matters, write bits and use xor. The number of selections with result 0 is 2^(n − rank).

## 13. 60-second revision card

**Key insight:** a product is a square if all exponents are even. A number whose parity row can be built from earlier rows doubles the count; any other number is in no good selection.

**Invariant:** `answer` is the number of good selections of the numbers so far, 2^(numbers − rank).

**Complexity:** O(n · 50) steps, O(5000) space.

**Code skeleton:**

```java title="Square Subsets with partners and a 19-bit basis"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int[] SMALL = {2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67};

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] first = new int[5001], basis = new int[SMALL.length];
        Arrays.fill(first, -1);
        long answer = 1;
        while (n-- > 0) {
            int x = read(in), mask = 0;
            for (int s = 0; s < SMALL.length; s++) {
                for (; x % SMALL[s] == 0; x /= SMALL[s]) mask ^= 1 << s;
            }
            if (x > 1 && first[x] < 0) {
                first[x] = mask;                            // rank grows, the answer stays
                continue;
            }
            if (x > 1) mask ^= first[x];
            for (int b = SMALL.length - 1; b >= 0 && mask != 0; b--) {
                if ((mask >> b & 1) == 0) continue;
                if (basis[b] == 0) {
                    basis[b] = mask;                        // rank grows, the answer stays
                    break;
                }
                mask ^= basis[b];
            }
            if (mask == 0) answer = answer * 2 % 1_000_000_007;
        }
        System.out.println(answer);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Flip the bit once per division; don't set it.
- The rest after the small primes is a prime factor, too.
- −1 for "no partner", since 0 is a valid mask.
- 2^(n − rank), not 2^rank, modulo 10^9 + 7.

**What to say in one breath:** "I write each number as bits: which primes have an odd exponent. Multiplying is xor, and a square is zero. If a new row can be built from the old ones, the number of good selections doubles, otherwise it stays. I test it by elimination. Each number has at most one prime above 70, so the first number with that prime cancels it in all later ones, and a basis of 19 bits does the rest."
