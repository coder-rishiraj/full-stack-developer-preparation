---
problemId: cses-bracket-sequences-i
title: Bracket Sequences I
source: cses
sourceUrl: https://cses.fi/problemset/task/2064
difficulty: medium
patterns: [mathematics, combinatorics, dynamic-programming, number-theory]
relatedLessons: [a5-parentheses, a11-1d-dp, a11-partition-dp, a9-combinations, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A bracket sequence is a row of the signs `(` and `)`. It is valid if every `(` has a partner `)` later in the row, every `)` has a partner `(` before it, and the pairs don't cross. How many valid sequences of length n are there? Print the number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
6         5
```

The five sequences are `()()()`, `()(())`, `(())()`, `((()))` and `(()())`.

**Example 2** (an extra example)

```text
Input     Output
4         2
```

They are `(())` and `()()`.

**Example 3** (an extra example)

```text
Input     Output
7         0
```

Every pair has two signs, so a row of 7 signs can't be made of pairs.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6. (n is the length, not the number of pairs, and it may be odd.)
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A slow solution is not hard to find. A fast one needs a new idea, and it is a famous one.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write down all rows with two `(` and two `)`. Which of them are valid?
3. Find a solution with a table. What do you need to know about the beginning of a row?
4. Count the steps of your solution for the largest n.
5. Test with 1, 2, 4, 6, 8. The last answer is 14.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Go through a row and add 1 for `(` and subtract 1 for `)`. A row is valid if this number never drops below 0 and ends at 0. What is the first moment when an invalid row goes wrong?

> [!HINT] Hint 2: the kind of tool you need
> The rows with equally many `(` and `)` are counted by a binomial coefficient. Subtract the bad ones. To count the bad ones, change each bad row after its first mistake, by swapping `(` and `)`. Then all of them end at the same new number.

> [!HINT] Hint 3: almost the whole plan
> Let k = n / 2. A bad row ends at 0. After the swap it ends at −2, so it has k − 1 opening brackets. And every row that ends at −2 comes from exactly one bad row. So the answer is (2k choose k) − (2k choose k − 1), which equals (2k choose k) / (k + 1). Compute it with two products and one modular inverse. If n is odd, print 0.

**Check yourself before revealing the walkthrough**

- [ ] n = 6 gives 5 and n = 8 gives 14
- [ ] n = 7 and n = 1 give 0
- [ ] n = 38 gives 767263183
- [ ] I can prove my rule, and not only check it for small n
- [ ] My solution also works for n = 1,000,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me make sure I know what valid means. I read from left to right and count the brackets that are still open. A `)` when nothing is open is a mistake. And at the end, nothing may be open.

**Interviewer:** Yes, that's the usual definition.

**Me:** So `())(` is not valid, although it has two of each.

**Interviewer:** Right.

**Me:** Is n the number of pairs, or the number of signs?

**Interviewer:** The number of signs.

**Me:** Then n can be odd, and the answer is 0 in that case. I'll keep that in mind. There's only one type of bracket?

**Interviewer:** Only round ones.

**Me:** Let me list n = 4. The first sign has to be `(`. After `((` only `))` works. After `()` only `()` works. So two. For n = 6, the statement lists five. I know this from generating them: 1, 2, 5, 14 and so on. Do you want the rows or only the number?

**Interviewer:** Only the number, modulo 10^9 + 7. And n goes up to a million.

**Me:** Then I can't list them, and also a table over length and open brackets has too many cells. I need a formula, and I want to be able to prove it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | A table over length and open brackets would have about 10^12 cells. A loop over n is fine. |
| n is the length | For odd n the answer is 0. For even n there are n / 2 pairs. |
| Answer modulo 10^9 + 7 | A subtraction can become negative, and a division needs an inverse. |
| Time limit 1 s | A few million multiplications are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Valid means: never below 0, and 0 at the end | Two conditions that I can check with one running number. |
| One type of bracket | With several types, the answer would be multiplied. See section 10. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 10^9 + 7 is a prime | The inverse with x^(p − 2) depends on it. It's a well-known prime. |
| There is one number per run | One loop is enough. I don't need tables for many questions. |

### Edge cases I will keep in mind

- n = 1, and other odd lengths.
- n = 2: one sequence.
- n = 38: the first answer above 10^9 + 7, before the remainder is taken.
- The largest n, and the largest odd n.

## 4. Think out loud: from first idea to best solution

> "I can write all rows and stop at each mistake. The number of rows grows like a power of 4 per pair. For counting, only the number of open brackets matters, so a table does it in n² steps. To get rid of the table, I count all rows with equally many of both signs and subtract the bad ones. There's a trick that turns the bad ones into rows that are easy to count."

### Approach 1: Write all rows (too slow)

#### What I say out loud

> "I fill the places from left to right. A `(` is always possible. A `)` is possible only if a bracket is open. At the end I check that nothing is open."

#### Intuition

This is the search from [[nc-generate-parentheses|Generate Parentheses]]. The number of open brackets is called the **balance**.

```mermaid title="All 13 calls for n = 4: each box is a beginning of a row"
flowchart TD
    R["empty"] --> A["("]
    A --> B["(("]
    A --> C["()"]
    B --> D["((("]
    B --> E["(()"]
    C --> F["()("]
    D --> G["((((: 4 open"]
    D --> H["(((): 2 open"]
    E --> I["(()(: 2 open"]
    E --> J["(()): valid"]
    F --> K["()((: 2 open"]
    F --> L["()(): valid"]
```

Notice that no box starts with `)`. The search never builds a row that has already gone wrong. But four of the six complete rows are useless, because brackets stay open.

#### Algorithm

1. `write(left, open)`: if no place is left, return 1 if `open` is 0, otherwise 0.
2. Take the result for `(`, which is `write(left - 1, open + 1)`.
3. If `open > 0`, add the result for `)`, which is `write(left - 1, open - 1)`.

#### Why it is correct

The search builds every row in which the balance never drops below 0, and each one once. At the end it accepts those with balance 0. A row with these two properties is valid: each `)` takes the last open `(` as its partner, and at the end no `(` is left over. The other direction holds too. In a valid row, each `)` has its partner before it, so the balance can't drop below 0.

#### Dry run

n = 4. The complete rows, in the order of the program:

| Complete row | Still open | Counted |
|---|---|---|
| `((((` | 4 | no |
| `((()` | 2 | no |
| `(()(` | 2 | no |
| `(())` | 0 | yes, 1 |
| `()((` | 2 | no |
| `()()` | 0 | yes, 2 |

The output is 2. For n = 6 the program makes 43 calls, builds 20 complete rows, and accepts 5 of them.

#### Java code

```java title="Approach 1: write all rows (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        System.out.println(write(in.nextInt(), 0) % MOD);
    }

    /** Number of valid ways to fill the places that are left, with `open` brackets still waiting for a partner. */
    static long write(int left, int open) {
        if (left == 0) {
            return open == 0 ? 1 : 0;
        }
        long ways = write(left - 1, open + 1);              // write (
        if (open > 0) ways += write(left - 1, open - 1);    // write ), it closes an open one
        return ways;
    }
}
```

The input is one number, so `Scanner` is fast enough on this page.

#### Time complexity

**O(2^n)**, since each place has at most two choices. I counted 376,429 calls for n = 20 and 313,942,891 calls for n = 30. So ten more signs cost about 834 times as much. One could also stop when more brackets are open than places are left. That saves a part of the calls, but the time is still at least the number of valid rows, and for n = 30 there are 9,694,845.

#### Space complexity

**O(n)** for the recursion, one level per sign.

#### The bridge to the next approach

> "Compare the beginnings `(()` and `()(`. In both, one bracket is open and one place is left. So they have the same number of good endings, and I compute it twice. For counting, I don't need the row itself. The length and the balance are enough."

### Approach 2: A table over length and balance (too slow)

#### What I say out loud

> "`ways[b]` is the number of beginnings of the current length with b open brackets that never went wrong. A beginning with balance b had balance b − 1 before a `(`, or b + 1 before a `)`. So each new number is the sum of its two neighbours."

#### Intuition

This is [[a11-1d-dp|dynamic programming]] with one row per length. A cell is the sum of the two cells diagonally above it. There is no column for −1, and that is how the rule "never below 0" gets into the table.

```text
balance b      0    1    2    3    4    5    6
length 0       1
length 1            1
length 2       1         1
length 3            2         1
length 4       2         3         1
length 5            5         4         1
length 6      [5]        9         5         1
                \
                 only from "5" above right: the last sign was )
```

Notice two things. Every second cell is empty, because the balance is odd after an odd number of signs. And the column for 0 shows all answers: 1, 1, 2, 5 for the lengths 0, 2, 4, 6, and nothing for odd lengths.

#### Algorithm

1. `ways[0] = 1`: the empty beginning has balance 0.
2. For each length from 1 to n, build a new row: `next[b] = ways[b + 1] + ways[b - 1]`. For b = 0 there is only `ways[1]`.
3. Print `ways[0]`.

#### Why it is correct

**Invariant:** after each round, `ways[b]` is the number of beginnings of this length with balance b that never went below 0. The last sign of such a beginning is `)` or `(`. Without it, a shorter beginning with balance b + 1 or b − 1 is left, and that one never went below 0 either. The other way round, every such shorter beginning may be continued like this, because b is at least 0. After n rounds, balance 0 means that all brackets are closed.

#### Dry run

n = 4:

| Length | `ways[0]` | `ways[1]` | `ways[2]` | `ways[3]` | `ways[4]` |
|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 0 |
| 1 | 0 | 1 | 0 | 0 | 0 |
| 2 | 1 | 0 | 1 | 0 | 0 |
| 3 | 0 | 2 | 0 | 1 | 0 |
| 4 | **2** | 0 | 3 | 0 | 1 |

The output is 2.

#### Java code

```java title="Approach 2: a table over length and balance (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        System.out.println(table(in.nextInt()));
    }

    /** ways[b] = number of beginnings of the current length that have b open brackets and never went below 0. */
    static long table(int n) {
        long[] ways = new long[n + 2];                      // one spare place, so ways[b + 1] always exists
        ways[0] = 1;                                        // the empty beginning
        for (int length = 1; length <= n; length++) {
            long[] next = new long[n + 2];
            for (int b = 0; b <= n; b++) {
                next[b] = ways[b + 1];                      // the last sign was )
                if (b > 0) next[b] = (next[b] + ways[b - 1]) % MOD;     // the last sign was (
            }
            ways = next;
        }
        return ways[0];
    }
}
```

#### Time complexity

**O(n²)**: n rounds with n + 1 cells each. For n = 10^6 that is about 10^12 additions, so nearly three hours at a rough 10^8 simple steps per second. Leaving out the empty cells makes it a few times faster, and that doesn't help enough.

#### Space complexity

**O(n)**: two rows at a time.

#### The bridge to the next approach

> "The wall at 0 makes this hard. Without it, I'd only have to choose the places of the `(`. For n = 4 that gives 4 choose 2 = 6 rows, but only 2 are valid. So 4 rows end at 0 and are bad. If I can count the bad ones, I'm done.
>
> A bad row has a first mistake: the first moment when the balance is −1. After that, anything can happen, as long as it ends at 0. What do these endings have in common? From −1 to 0, they contain one more `(` than `)`. If I swap both signs in the ending, it has one more `)`. Then the whole row ends at −2. And maybe rows that end at −2 are easier to count."

### Approach 3: Subtract the bad rows with a reflection (recommended)

#### What I say out loud

> "All rows with k opening and k closing brackets: 2k choose k. In a bad row, I swap `(` and `)` after the first mistake. I get a row with k − 1 opening and k + 1 closing brackets. This works in both directions, so there are 2k choose k − 1 bad rows. The difference is the answer, and it simplifies to 2k choose k, divided by k + 1."

#### Intuition

**One bad row.** I draw the balance as a path. `(` goes up, `)` goes down.

```text
row         (  )  )  (                (  )  )  )
balance     1  0 -1  0                1  0 -1 -2

  1         o                         o
  0      o     o     o             o     o
 -1               o                         o
 -2                                            o
                  ^                         ^
           first mistake         same place, then mirrored
```

Notice that nothing changes up to the first mistake. The part after it is reflected at the line −1. A path that ended one step above this line now ends one step below it. This is called the **reflection principle**.

**All bad rows for n = 4:**

```mermaid title="Swapping both signs after the first mistake: 4 bad rows, 4 rows that end at −2"
flowchart LR
    A["()) ("] <--> A2["()) )"]
    B[") (()"] <--> B2[") ))("]
    C[") ()("] <--> C2[") )()"]
    D[") )(("] <--> D2[") ())"]
```

The space in each row stands behind the first mistake. Notice that the arrows go both ways. On the right are all rows with one `(` and three `)`. There are 4 choose 1 = 4 of them, since the only `(` has four possible places.

**The numbers for small k:**

```text
pairs k                      1     2     3     4     5
all:   2k choose k           2     6    20    70   252
bad:   2k choose k-1         1     4    15    56   210
valid: the difference        1     2     5    14    42
```

These numbers 1, 2, 5, 14, 42 are called the **Catalan numbers**. Notice that each is the first line divided by k + 1: 20 / 4 = 5, 70 / 5 = 14.

#### Algorithm

1. If n is odd, print 0.
2. k = n / 2. `above` = the product of k + 1, …, 2k. `below` = the product of 1, …, k. Take the remainder after each multiplication.
3. Multiply `below` by k + 1.
4. Print `above * power(below, MOD - 2) % MOD`.

Modulo a prime p, x^(p − 2) is the inverse of x: it undoes a multiplication by x. [[cses-binomial-coefficients|Binomial Coefficients]] explains this in its second approach.

#### Why it is correct

**Bad rows and rows that end at −2 are equally many.** Take a bad row with k of each sign. Its first mistake is the first place with balance −1. The rest goes from −1 to 0, so it has one `(` more than `)`. After swapping, it has one `)` more, and the row ends at −2.

Now take any row that ends at −2. The balance starts at 0 and changes by 1 in each step, so it has to pass −1. Swap everything after the first −1. The rest went from −1 to −2, and now it goes from −1 to 0. The result is a bad row that ends at 0.

Both directions keep the part up to the first −1. So the first mistake stays at the same place, and swapping twice gives the old row back. That means the two sets have the same size.

**Rows that end at −2.** They have two `)` more than `(`, so k − 1 of `(` and k + 1 of `)`. I choose the places of the `(`: 2k choose k − 1.

**The short formula.** I compare the two binomial coefficients:

```text
                  (2k)!               (2k)!              k
2k choose k-1 = ----------- = -------------------- = ------- · (2k choose k)
                (k-1)!(k+1)!   k! · k! · (k+1)/k      k + 1

valid = (2k choose k) · (1 - k/(k+1)) = (2k choose k) / (k + 1)
```

**The remainder.** The answer C satisfies C · k! · (k + 1) = (k + 1) · … · 2k in whole numbers. So the remainders satisfy C · `below` = `above`. Multiplying by the inverse of `below` leaves C. The inverse exists, because all factors of `below` are at most 500,001, and the prime p is larger.

**The 30-second version to say to the interviewer:**

> "Without the rule 'never below zero' there are 2k choose k rows. In a bad row, look at the first moment when the balance is minus one. Swap the two signs in everything after it. Now the row ends at minus two instead of zero. Every row that ends at minus two passes minus one, so I can undo this. So there are as many bad rows as rows with k minus 1 opening brackets: 2k choose k minus 1. The difference is 2k choose k, divided by k plus 1. That's the Catalan number, and one loop computes it."

#### Dry run

n = 4, so k = 2:

| Step | Factor above | `above` | `below` |
|---|---|---|---|
| start | | 1 | 1 |
| i = 1 | 3 | 3 | 1 |
| i = 2 | 4 | 12 | 2 |
| times k + 1 = 3 | | 12 | 6 |

The inverse of 6 is 166666668. The output is 12 · 166666668 = 2000000016 = 2 · p + 2, with the remainder 2.

n = 6, so k = 3:

| Step | Factor above | `above` | `below` |
|---|---|---|---|
| start | | 1 | 1 |
| i = 1 | 4 | 4 | 1 |
| i = 2 | 5 | 20 | 2 |
| i = 3 | 6 | 120 | 6 |
| times k + 1 = 4 | | 120 | 24 |

The inverse of 24 is 41666667, and the output is 5.

#### Java code

```java title="Approach 3: subtract the bad rows with a reflection (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt();
        if (n % 2 == 1) {                                   // an odd length can't be split into pairs
            System.out.println(0);
            return;
        }
        int k = n / 2;                                      // pairs
        long above = 1, below = 1;
        for (int i = 1; i <= k; i++) {
            above = above * (k + i) % MOD;
            below = below * i % MOD;
        }
        below = below * (k + 1) % MOD;                      // 2k over k, divided by k + 1
        System.out.println(above * power(below, MOD - 2) % MOD);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1, square = base;
        while (e > 0) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
            e >>= 1;
        }
        return result;
    }
}
```

#### Time complexity

**O(n + log p).** The loop has n / 2 rounds with two multiplications each, so n in total. The fast power from [[cses-exponentiation|Exponentiation]] needs 45 more. For n = 10^6 that's about 10^6 multiplications with a remainder, so about a hundredth of a second by the rough rule.

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the alternative

> "This is the answer to give. There's another classic way to count these rows. It's slower, but it shows why the same numbers appear in many other tasks: cut the row at the partner of its first bracket."

### Alternative: Split at the partner of the first bracket (too slow here)

#### What I say out loud

> "The first sign is `(`. It has a partner. What stands between them is a valid row, and what stands behind the partner is a valid row too. So a row with k pairs is made of two smaller rows with k − 1 pairs together. I try every split and add up the products."

#### Intuition

```text
( A ) B       A and B are valid rows, or empty

k = 3:   A has 0 pairs, B has 2       1 · 2 = 2     ()()()  ()(())
         A has 1 pair,  B has 1       1 · 1 = 1     (())()
         A has 2 pairs, B has 0       2 · 1 = 2     (()())  ((()))
                                              5
```

Notice that the numbers are multiplied: every A can stand together with every B. The same formula counts binary trees with k nodes, with A as the left subtree and B as the right one.

#### Algorithm

1. If n is odd, print 0.
2. `c[0] = 1` for the empty row.
3. For k from 1 to n / 2: `c[k]` is the sum of `c[inside] * c[k - 1 - inside]` for all `inside` from 0 to k − 1, modulo 10^9 + 7.
4. Print `c[n / 2]`.

#### Why it is correct

In a valid row that isn't empty, the first `(` has exactly one partner: the place where the balance is 0 for the first time. Between them the balance is at least 1, so that part is valid on its own. The part behind starts and ends at balance 0, so it's valid too. The other way round, `(A)B` is valid for all valid A and B, and its first pair is the one around A. So each valid row belongs to exactly one pair (A, B).

#### Dry run

n = 6, so k goes up to 3:

| k | `inside` | Behind | Product | `c[k]` so far |
|---|---|---|---|---|
| 1 | 0 | 0 | 1 · 1 = 1 | 1 |
| 2 | 0 | 1 | 1 · 1 = 1 | 1 |
| 2 | 1 | 0 | 1 · 1 = 1 | 2 |
| 3 | 0 | 2 | 1 · 2 = 2 | 2 |
| 3 | 1 | 1 | 1 · 1 = 1 | 3 |
| 3 | 2 | 0 | 2 · 1 = 2 | **5** |

#### Java code

```java title="Alternative: split at the partner of the first bracket (only for small n)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // one short line, so Scanner is fast enough
        int n = in.nextInt();
        System.out.println(n % 2 == 1 ? 0 : split(n / 2));
    }

    /** c[k] = number of valid sequences with k pairs. */
    static long split(int pairs) {
        long[] c = new long[pairs + 1];
        c[0] = 1;                                           // the empty sequence
        for (int k = 1; k <= pairs; k++) {
            for (int inside = 0; inside < k; inside++) {    // pairs inside the first bracket and its partner
                c[k] = (c[k] + c[inside] * c[k - 1 - inside]) % MOD;
            }
        }
        return c[pairs];
    }
}
```

#### Time complexity

**O(n²)**: 1 + 2 + … + k products with k = n / 2, so about n² / 8. For n = 10^6 that's about 1.25 · 10^11 products.

#### Space complexity

**O(n)**: n / 2 + 1 numbers.

**When to use it:** if the two parts have an extra rule or a weight, or if the modulus is not a prime. Also to recognise Catalan numbers in tasks about trees.

## 5. Comparison table

n = length of the row, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write all rows (too slow) | O(2^n) | O(2^n) | O(n) |
| 2. A table over length and balance (too slow) | O(n²) | O(n²) | O(n) |
| 3. Subtract the bad rows (recommended) | O(n + log p) | O(n + log p) | O(1) |
| Alternative: split at the first pair (too slow here) | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write all rows (too slow) | Shows the rows | Ends at about n = 30 | If the rows are wanted |
| 2. A table over length and balance (too slow) | Extra rules are easy to add, such as a largest depth | 10^12 steps for the largest n | If n is at most about 10^4 |
| 3. Subtract the bad rows (recommended) | One loop, no table | The reflection must be explained | The answer |
| Alternative: split at the first pair (too slow here) | Shows the structure, works for every modulus | 1.25 · 10^11 products | Trees, weights, other moduli |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with the reflection as the proof. If you know the formula by heart, say so, and then prove it anyway.

**Is it optimal?** The input is one number, so there is no useful lower bound from reading it. A loop with 500,000 rounds is far below the limit. I don't know of a reason to look for more here.

**When another one is better in practice:** the table, if the rules are changed and n is small.

**Where to stop:** after Approach 3. Don't build tables of factorials for one question.

## 7. Interview script: code it and test it

### What I say while coding

> "First the odd lengths. They need their own line, because n / 2 would round down and give a wrong positive number."

> "The factors above are k + 1 to 2k. The factors below are 1 to k. Both fit into one loop."

> "Then one more factor below, k + 1. That's the division from the reflection."

> "I invert the whole product once. All variables are `long`, and I take the remainder after each multiplication."

### Testing out loud

**A normal case, n = 6:** above 4 · 5 · 6 = 120, below 6 · 4 = 24, output 5. Correct, as in the example.

**n = 4:** above 12, below 6, output 2. Correct.

**An odd length, n = 1:** it prints 0 and stops. Correct. The same happens for n = 7.

**n = 2:** k = 1. Above 2, below 1 · 2 = 2, output 1. Correct.

**The first answer above p, n = 38:** k = 19. The output is 767263183. The exact number is 1767263190, and 1767263190 − 1000000007 = 767263183. Correct.

**The largest n, 1000000:** `above` is 765215884, `below` is 993385195, and the output is 213941567. I can't check that by hand. My tests compute it a second way, from its prime factors, and get the same.

**The largest odd n, 999999:** 0. Correct.

**Official tests:** the site stores 12 of the 17 CSES tests. Approach 3 passes all 12. The two slow approaches and the alternative pass the 10 tests with n up to 10. I did not run them on the other two, 654321 and 999999. My own tests add large even lengths.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Two conditions, length and not pairs, odd n |
| Slow solutions | 7 min | The search, then the table |
| Reflection | 13 min | Count all, first mistake, swap, both directions |
| Code | 6 min | Odd check, two products, k + 1 |
| Test | 4 min | 1, 2, 4, 6 |
| Follow-ups | 10 min | Given prefix, several types, trees |
| Reserve | 2 min | |

**Where the time should go:** into the reflection. Draw one bad row as a path. The picture explains more than the formula.

**If you get stuck:**

1. Give the table. It's correct, and it produces 1, 2, 5, 14, 42.
2. Compare these numbers with 2k choose k: 2, 6, 20, 70, 252. The quotients are 2, 3, 4, 5, 6. So you can guess the formula and say honestly that it's a guess.
3. Then look for the proof by counting the bad rows.

## 9. Interviewer challenges

### About the proof

#### Why do you swap only after the first mistake, and not the whole row?

**What they are testing:** whether you see what makes the step reversible.

**How to reason:** ask what information you need to go back.

**What I say:** "I need to undo the step. The place where I started to swap must be visible in the new row. The beginning stays as it is, so the first −1 is at the same place before and after. If I swapped the whole row, `())(` would become `)(()`. That row also ends at 0, so nothing is separated from the valid rows."

**Nuance:** you can also swap the part *up to* the first mistake and keep the rest. Then all bad rows start as if from −2. It gives the same number.

#### How do you know that every row ending at −2 is reached?

**What they are testing:** the second half of the argument.

**How to reason:** use that the balance moves in steps of one.

**What I say:** "The balance goes from 0 to −2 in steps of 1. It can't jump over −1. So there is a first −1, and I can swap everything after it. The result ends at 0 and has a mistake, so it is a bad row. And if I swap again, I'm back."

**Nuance:** with steps larger than 1 this breaks. For example, if one sign counted as 2, the path could jump over the line.

#### Why is 2k choose k always divisible by k + 1?

**What they are testing:** whether you trust a formula with a division.

**How to reason:** find a form without a division.

**What I say:** "Because the quotient is equal to a difference of two whole numbers, 2k choose k minus 2k choose k − 1. I showed that by algebra. And it counts something. So it's a whole number for every k."

**Nuance:** the remainders are not divisible, of course. That's why the program uses an inverse. With a normal division, n = 16 is still right, but n = 18 prints 177 instead of 4862 (I ran it).

#### Would you rather code the difference than the quotient?

**What they are testing:** whether you can compare two correct versions.

**How to reason:** count operations and traps.

**What I say:** "The quotient needs one loop and one inverse. The difference needs two binomial coefficients, and it can be negative after the remainders, so I'd have to add p. I take the quotient. But the difference is what I can prove, and it's the one that generalises when a beginning is given."

**Nuance:** that is the next task, [[cses-bracket-sequences-ii|Bracket Sequences II]].

## 10. Follow-up questions the interviewer might ask

**"What if a beginning of the row is already given?"**
Then the balance starts at a number b instead of 0, and the same reflection works. That is [[cses-bracket-sequences-ii|Bracket Sequences II]]. O(n + log p) time, O(n) space with tables.

**"What if there are t types of brackets?"**
Each pair can have any type, and the partner must have the same one. The choices are independent: multiply by t^(n / 2). O(n + log p) time, O(1) space.

**"What if at most d brackets may be open at the same time?"**
In the table, leave out all balances above d. O(n · d) time, O(d) space. For a very large n and a small d, use a power of a (d + 1) × (d + 1) matrix as on [[cses-fibonacci-numbers|Fibonacci Numbers]]: O(d³ · log n) time.

**"I need the answers for all lengths up to n."**
Each Catalan number follows from the one before: C(k) = C(k − 1) · (4k − 2) / (k + 1). That comes from dividing the two formulas. With a table of inverses for 1 to n / 2 + 1, each step is O(1). O(n) time and space.

**"How many binary trees with k nodes are there?"**
The same number C(k). Cut the tree at its root: the left and the right subtree have k − 1 nodes together. That's the rule of the alternative. O(k + log p) time with the formula.

**"What if the two signs don't have to be equally many, but the balance must never drop below 0?"**
Add up the last row of the table. With the reflection, the sum over all endings collapses to n choose ⌊n / 2⌋. For n = 4 that's 6, the number of complete rows in the first dry run. O(n + log p) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only counting equally many of both signs.** 2k choose k gives `20` for n = 6 (verified). The order matters too.
- **Forgetting odd lengths.** Without the check, n = 7 prints `5` and n = 1 prints `1` (verified).
- **Taking n as the number of pairs.** With `k = n`, n = 6 prints `132` (verified). That's the answer for 12 signs.
- **Dividing by k instead of k + 1.** n = 4 prints `3`, and n = 6 prints `666666678` (verified). A huge number for a small n is a sign that the exact division had a rest.

### Implementation mistakes

> [!MISTAKE] A normal division of remainders
> With `above / below`, all even lengths up to 16 that I tried are right. n = 18 prints `177` instead of 4862, and n = 36 prints `0` (verified).

- **Forgetting the condition `open > 0` in the search.** Then n = 4 gives `6` and n = 6 gives `20` (verified).
- **One row instead of two in the table.** If `next` is the same array as `ways`, n = 6 prints `0` (verified). A cell is overwritten before its neighbour has read it.
- **No remainder in the loop.** n = 30 prints `-66176087` instead of 9694845 (verified). n = 6 is still right.
- **Asking for `ways[-1]`.** For b = 0 there is no left neighbour. The `if` in the inner loop is the rule "never below 0".

## 12. Pattern recognition

**The pattern:** count all paths, and subtract those that touch a forbidden line. Reflecting the rest of a path at the first touch turns the bad paths into free paths with another end.

**Signals in the problem statement:**

- Two kinds of steps, up and down by 1, and a limit that must not be crossed.
- "At no time more X than Y": brackets, votes, people in a queue with coins.
- Small answers 1, 2, 5, 14, 42: Catalan numbers.

**Related problems in this list:**

- [[cses-bracket-sequences-ii|Bracket Sequences II]]: the same with a given beginning.
- [[nc-generate-parentheses|Generate Parentheses]]: print the rows.
- [[nc-valid-parentheses|Valid Parentheses]]: check one row, with several types.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the tool behind the formula.
- [[cses-distributing-apples|Distributing Apples]]: rows of two signs without a forbidden line.
- [[cses-empty-string|Empty String]]: pairs that enclose each other, counted with the order of removal.

**Takeaway:** if the good cases are hard to count, count the bad ones. And if the bad ones are hard too, change them step by step into something that is easy to count, in a way that can be undone.

## 13. 60-second revision card

**Key insight:** valid = (2k choose k) − (2k choose k − 1) = (2k choose k) / (k + 1), with k = n / 2. Bad rows become rows that end at −2, by swapping the signs after the first mistake.

**Invariant:** swapping doesn't move the first place with balance −1, so it can be undone.

**Complexity:** O(n + log p) time, O(1) space.

**Code skeleton:**

```java title="Bracket Sequences I, compact"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt(), k = n / 2;
        long above = n % 2 == 0 ? 1 : 0, below = k + 1;     // odd length: the answer is 0
        for (int i = 1; i <= k; i++) {
            above = above * (k + i) % MOD;
            below = below * i % MOD;
        }
        for (long e = MOD - 2; e > 0; e >>= 1) {            // above * below^(MOD - 2)
            if ((e & 1) == 1) above = above * below % MOD;
            below = below * below % MOD;
        }
        System.out.println(above);
    }
}
```

**Main traps:**

- Odd n gives 0.
- n is the length, k = n / 2 is the number of pairs.
- k + 1 below the fraction bar, and no `/` on remainders.

**What to say in one breath:** "I count all rows with k opening and k closing brackets and subtract the bad ones. In a bad row, I swap the signs after the first moment with balance minus one. It then ends at minus two, and this can be undone. So there are 2k choose k minus 1 bad rows. The difference is 2k choose k over k plus 1, the Catalan number, and one loop with one modular inverse computes it."
