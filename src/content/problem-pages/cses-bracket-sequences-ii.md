---
problemId: cses-bracket-sequences-ii
title: Bracket Sequences II
source: cses
sourceUrl: https://cses.fi/problemset/task/2187
difficulty: medium
patterns: [mathematics, combinatorics, dynamic-programming, number-theory]
relatedLessons: [a5-parentheses, a11-1d-dp, a9-combinations, a14-edge-cases, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A bracket sequence is a row of the signs `(` and `)`. It is valid if every `(` has a partner `)` later in the row, every `)` has a partner `(` before it, and the pairs don't cross. You get a length n and the first k signs of a row. In how many ways can the row be completed to a valid sequence of length n? Print the number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
6         2
(()
```

The two sequences are `(())()` and `(()())`.

**Example 2** (an extra example)

```text
Input     Output
8         4
(((
```

Five places are left. Three brackets have to be closed, and there is room for one more pair.

**Example 3** (an extra example)

```text
Input     Output
8         0
())(
```

The third sign closes a bracket that was never opened. Nothing written later can repair that.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 10^6, where k is the length of the given beginning.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that a valid completion exists. Its tests contain beginnings that are already wrong, too long, or part of a row with odd length.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know the version without a given beginning, find out what changes. If you don't, start with the small cases.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write down all endings for `(()` with n = 6. Which ones are wrong, and why?
3. What do you have to remember about the given beginning? Can two different beginnings have the same answer?
4. Make a list of all situations in which the answer is 0.
5. Test with all three examples, and with a beginning that is already a complete row.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Read the beginning and count how many brackets are still open. If this number drops below 0 on the way, the answer is 0. Otherwise, only this number and the number of free places matter.

> [!HINT] Hint 2: the kind of tool you need
> You know how many `(` and how many `)` are still missing. Without the rule "never below 0", you only choose places, so it's a binomial coefficient. Subtract the endings that go wrong. To count them, swap `(` and `)` in everything after the first mistake.

> [!HINT] Hint 3: almost the whole plan
> Let b brackets be open and let L places be left. You need u = (L − b) / 2 more opening brackets. If b > L or L − b is odd, the answer is 0. A bad ending finishes at −2 after the swap instead of 0, so it has one opening bracket less. The answer is (L choose u) − (L choose u − 1), modulo 10^9 + 7.

**Check yourself before revealing the walkthrough**

- [ ] The three examples give 2, 4 and 0
- [ ] A complete valid row gives 1
- [ ] `(()` with n = 9 gives 0
- [ ] `(` with n = 38 gives 767263183, and not a negative number
- [ ] `)(` with n = 4 gives 0

## 3. Interview script: understand the problem (≈4 min)

**Me:** The first k signs are fixed, and I fill the other n − k places. Is the given beginning always a correct one?

**Interviewer:** What do you mean by correct?

**Me:** For example `())(`. It has a closing bracket without a partner. Then no completion can be valid.

**Interviewer:** Such inputs can occur. What do you print?

**Me:** The number of completions, so 0. I shouldn't only compare the numbers of both signs: `())(` has two of each. I have to check while reading.

**Interviewer:** Good. Are there other cases with 0?

**Me:** If more brackets are open than places are left, I can't close them all. And if n is odd, no row is valid. Then the open brackets and the free places don't fit together either. Can the beginning have the full length?

**Interviewer:** Yes, k may be equal to n.

**Me:** Then I only check it, and the answer is 1 or 0. Let me do the first example by hand. After `(()` one bracket is open, and three places are left. I need two `)` and one `(`. The three orders are `())`, `)()` and `))(`. The last one goes below zero at its second sign. So two are left.

**Interviewer:** And how do you count that for a million signs?

**Me:** I count all orders and subtract those that go below zero. I need a way to count the bad ones without looking at them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | A table over free places and open brackets has up to 10^12 cells. A loop over n is fine. |
| 1 ≤ k ≤ n | There may be no free place at all. |
| The second line has k characters | I read it as one line, not sign by sign with a slow reader. |
| Answer modulo 10^9 + 7 | A difference of remainders can be negative. |
| Time limit 1 s | A few million multiplications are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The beginning may already be wrong | I check the balance after every sign, not only at the end. |
| k = n is possible | Tables must work with 0 free places. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The beginning contains only `(` and `)` | It's a prefix of a bracket sequence. I treat everything that isn't `(` as `)`. |
| 10^9 + 7 is a prime | The inverse with x^(p − 2) depends on it. It's a well-known prime. |

### Edge cases I will keep in mind

- A beginning that drops below 0, such as `())(` or `)`.
- More open brackets than free places.
- An odd length n.
- A complete row, k = n: valid, or with a bracket still open.
- Exactly as many free places as open brackets: one way.
- A difference of remainders below 0.
- n = 10^6 with one given sign.

## 4. Think out loud: from first idea to best solution

> "The beginning matters only through one number: how many brackets are open. Then I can write all endings, or use a table over free places and open brackets. For the largest input I need a formula. I count all endings with the right number of each sign, and subtract the bad ones with a reflection."

### Approach 1: Write all endings (too slow)

#### What I say out loud

> "First I read the beginning and keep the balance, the number of open brackets. Then I fill the free places from left to right. A `)` is only possible if something is open."

#### Intuition

After reading the beginning, its signs aren't needed any more. For example 1 I start with balance 1 and three free places.

```mermaid title="All 12 calls for n = 6 and the beginning (() : each box shows the ending so far"
flowchart TD
    R["nothing yet: 1 open"] --> A["(: 2 open"]
    R --> B["): 0 open"]
    A --> C["((: 3 open"]
    A --> D["(): 1 open"]
    B --> E[")(: 1 open"]
    C --> F["(((: 4 open"]
    C --> G["((): 2 open"]
    D --> H["()(: 2 open"]
    D --> I["()): valid"]
    E --> J[")((: 2 open"]
    E --> K[")(): valid"]
```

Notice the box `): 0 open`. It has only one arrow, because another `)` would have no partner. That's where the ending `))(` is cut off.

#### Algorithm

1. `balance(prefix)`: add 1 for `(` and subtract 1 for `)`. Return −1 as soon as the number is below 0.
2. If the balance is −1, print 0.
3. `write(left, open)`: with no place left, return 1 if `open` is 0, otherwise 0. Else add the results for `(` and, if `open > 0`, for `)`.

#### Why it is correct

A row is valid exactly if its balance never drops below 0 and ends at 0. The first part checks this for the given signs, the search for the others. Each ending that never goes wrong is built once.

#### Dry run

n = 6 with `(()`. While reading, the balance is 1, 2, 1. Three places are left.

| Complete ending | Still open | Counted |
|---|---|---|
| `(((` | 4 | no |
| `(()` | 2 | no |
| `()(` | 2 | no |
| `())` | 0 | yes, 1 |
| `)((` | 2 | no |
| `)()` | 0 | yes, 2 |

The output is 2.

#### Java code

```java title="Approach 1: write all endings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String prefix = in.readLine().trim();
        int open = balance(prefix);
        System.out.println(open < 0 ? 0 : write(n - prefix.length(), open) % MOD);
    }

    /** Number of valid ways to fill the places that are left, with `open` brackets waiting for a partner. */
    static long write(int left, int open) {
        if (left == 0) {
            return open == 0 ? 1 : 0;
        }
        long ways = write(left - 1, open + 1);              // write (
        if (open > 0) ways += write(left - 1, open - 1);    // write ), it closes an open one
        return ways;
    }

    /** Open brackets that wait for a partner after the prefix, or -1 if a ) had no partner. */
    static int balance(String prefix) {
        int open = 0;
        for (int i = 0; i < prefix.length(); i++) {
            open += prefix.charAt(i) == '(' ? 1 : -1;
            if (open < 0) return -1;                        // nothing written later can repair this
        }
        return open;
    }
}
```

#### Time complexity

**O(k + 2^L)**, where L = n − k is the number of free places. For n = 20 with the beginning `(`, I counted 376,428 calls. Each further place nearly doubles the number.

#### Space complexity

**O(L)** for the recursion, besides the input.

#### The bridge to the next approach

> "In the tree, `()` and `)(` both have one open bracket and one free place. So their subtrees look the same, and they are searched twice. There are at most L + 1 different values for the free places and about as many for the open brackets. I store one number for each pair."

### Approach 2: A table over free places and open brackets (too slow)

#### What I say out loud

> "`ways[b]` is the number of ways to finish correctly if b brackets are open. I start with no free place: that's 1 for b = 0, and 0 for all others. Then I add one free place after the other. The next sign is `(`, which leads to b + 1, or `)`, which leads to b − 1."

#### Intuition

This is [[a11-1d-dp|dynamic programming]] from the end to the front. The page [[cses-bracket-sequences-i|Bracket Sequences I]] fills nearly the same table from the front. Here the start is the special part, so it's convenient to look up the start at the very end.

```text
open brackets b        0     1     2     3     4
0 places left          1     0     0     0     0
1 place left           0     1     0     0     0
2 places left          1     0     1     0     0
3 places left          0    [2]    0     1     0
                             ^
                             1 (from b = 0) + 1 (from b = 2)
```

Notice the zeros on the right: with 2 places left, 3 open brackets can't be closed. And notice that every second cell is 0, because each sign changes the balance by one. Both are cases that the formula will have to check later.

#### Algorithm

1. Read the balance `open`. If it is −1, print 0.
2. If `open > left`, print 0.
3. `ways[0] = 1`. For `places` from 1 to `left`: `next[b] = ways[b + 1] + ways[b - 1]`, where the second part is only there for b > 0.
4. Print `ways[open]`.

#### Why it is correct

**Invariant:** after round `places`, `ways[b]` is the number of correct endings with this many signs, if b brackets are open before them. An ending starts with `(` or with `)`. After that, one place less is left and b + 1 or b − 1 brackets are open. A `)` at b = 0 is a mistake, so it's left out. The two groups don't overlap.

#### Dry run

Example 1 is the table above: `left` = 3, `open` = 1, and `ways[1]` = 2 is printed.

Example 2, n = 8 with `(((`: `left` = 5, `open` = 3.

| Places left | `ways[0]` | `ways[1]` | `ways[2]` | `ways[3]` | `ways[4]` | `ways[5]` |
|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 0 | 0 |
| 1 | 0 | 1 | 0 | 0 | 0 | 0 |
| 2 | 1 | 0 | 1 | 0 | 0 | 0 |
| 3 | 0 | 2 | 0 | 1 | 0 | 0 |
| 4 | 2 | 0 | 3 | 0 | 1 | 0 |
| 5 | 0 | 5 | 0 | **4** | 0 | 1 |

The output is 4.

#### Java code

```java title="Approach 2: a table over free places and open brackets (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String prefix = in.readLine().trim();
        int open = balance(prefix);
        System.out.println(open < 0 ? 0 : table(n - prefix.length(), open));
    }

    /** ways[b] = number of valid ways to close everything with the places left, if b brackets are open now. */
    static long table(int left, int open) {
        if (open > left) return 0;                          // too few places to close them all
        long[] ways = new long[left + 2];                   // more than `left` open brackets never fit
        ways[0] = 1;                                        // no place left: fine only if nothing is open
        for (int places = 1; places <= left; places++) {
            long[] next = new long[left + 2];
            for (int b = 0; b <= places; b++) {
                next[b] = ways[b + 1];                      // write (
                if (b > 0) next[b] = (next[b] + ways[b - 1]) % MOD;     // write )
            }
            ways = next;
        }
        return ways[open];
    }

    /** Open brackets that wait for a partner after the prefix, or -1 if a ) had no partner. */
    static int balance(String prefix) {
        int open = 0;
        for (int i = 0; i < prefix.length(); i++) {
            open += prefix.charAt(i) == '(' ? 1 : -1;
            if (open < 0) return -1;                        // nothing written later can repair this
        }
        return open;
    }
}
```

#### Time complexity

**O(k + L²)**: in round r, r + 1 cells are filled, so about L² / 2 in total. For L = 10^6 that is 5 · 10^11 cells, more than an hour at a rough 10^8 simple steps per second.

#### Space complexity

**O(L)**: two rows at a time, and the input line.

#### The bridge to the next approach

> "The table computes the answer for every possible start, but I need only one. And for this one I know a lot: L places are left and b brackets are open. If I write u more `(` and d more `)`, then u + d = L and d − u = b. So u and d are fixed. If I forget the rule 'never below 0', I choose the u places for the `(`. What I count too much are the endings that go below 0."

### Approach 3: Reflect the bad endings (recommended)

#### What I say out loud

> "All endings with the right number of signs: L choose u. A bad ending reaches −1 at some first moment. I swap `(` and `)` in everything after it. Then it ends at −2 instead of 0, so it has u − 1 opening brackets. This can be undone. So the bad ones are L choose u − 1, and the answer is the difference."

#### Intuition

**The two numbers u and d.** For n = 8 with the beginning `((`: b = 2 and L = 6. The balance has to go down by 2 with 6 signs. So u = (6 − 2) / 2 = 2 opening and d = 4 closing brackets.

**One bad ending**, `)))(()`, drawn as a path that starts at the balance 2:

```text
sign        )  )  )  (  (  )               )  )  )  )  )  (
balance  2  1  0 -1  0  1  0            2  1  0 -1 -2 -3 -2

  2      o                              o
  1         o           o                  o
  0            o     o     o                  o
 -1               o                              o
 -2                                                 o     o
 -3                                                    o
                  ^                              ^
           first mistake                same place, then mirrored
```

Notice that the path starts at height 2 and not at 0. That changes nothing in the argument. Up to the first mistake, both paths are the same. After it, the second one is the mirror image of the first at the line −1. So it ends at −2.

**All bad endings for this case:**

```mermaid title="The 6 bad endings after (( with n = 8, and their partners that end at −2"
flowchart LR
    A["()))) ("] <--> A2["()))) )"]
    B[")())) ("] <--> B2[")())) )"]
    C["))()) ("] <--> C2["))()) )"]
    D["))) (()"] <--> D2["))) ))("]
    E["))) ()("] <--> E2["))) )()"]
    F["))) )(("] <--> F2["))) ())"]
```

The space stands behind the first mistake. On the right, there are five `)` and one `(`, and the `(` is at each of the 6 places once: 6 choose 1 = 6. So 6 of the 6 choose 2 = 15 endings are bad, and 9 are good.

[[cses-bracket-sequences-i|Bracket Sequences I]] is the case b = 0. There, the difference turns into the Catalan numbers.

**When is the answer 0 before any counting?**

```mermaid title="The checks before the formula"
flowchart TD
    P["read the beginning"] --> A{"below 0 at some place?"}
    A -->|yes| Z["print 0"]
    A -->|no| B{"more open than places left?"}
    B -->|yes| Z
    B -->|no| C{"places − open is odd?"}
    C -->|yes| Z
    C -->|no| F["use the formula"]
```

Notice that an odd n needs no check of its own. The balance of the beginning has the same parity as its length k. So n − k − b is odd exactly if n is odd.

#### Algorithm

1. Read the beginning and compute b = `open`, or −1 if it goes wrong. L = `left` = n − k.
2. If b < 0, or b > L, or L − b is odd: print 0.
3. u = `ups` = (L − b) / 2.
4. Fill the tables of factorials and inverse factorials up to L, as on [[cses-binomial-coefficients|Binomial Coefficients]] in the fourth approach.
5. `all` = L choose u, `bad` = L choose (u − 1). For u = 0 there is no bad ending, so `choose` returns 0 for a negative number.
6. Print `(all - bad + MOD) % MOD`.

#### Why it is correct

**The number of signs.** An ending with u `(` and d `)` leads from b to 0 exactly if b + u − d = 0. With u + d = L, this gives u = (L − b) / 2. If this isn't a whole number, or if it's negative, no ending fits.

**Bad endings and rows to −2 are equally many.** Take a bad ending: it starts at b ≥ 0, ends at 0, and reaches −1. Swap both signs in everything after the first −1. The part from −1 to 0 becomes a part from −1 to −2. So the new ending goes from b to −2. Now take any row of L signs from b to −2. It starts at 0 or higher and moves in steps of 1, so it passes −1. Swap everything after the first −1, and it ends at 0: a bad ending. The part up to the first −1 never changes, so the two steps undo each other. Both sets have the same size.

**Rows to −2.** The end is lower by 2, with the same number of signs. So there is one `(` less and one `)` more: u − 1 of `(`. That's L choose (u − 1).

**The remainders.** `all` and `bad` are remainders, so their difference can be negative although the exact difference isn't. Adding p before the last remainder repairs this. The inverses exist, since all factors are at most 10^6 and smaller than the prime p.

**The 30-second version to say to the interviewer:**

> "From the beginning I keep only the number b of open brackets, and I check that it never drops below zero. L places are left. I need u opening brackets with u equal to L minus b, divided by 2. Without the rule, there are L choose u endings. A bad ending reaches minus one. I swap the signs in everything after that moment, and it ends at minus two. That can be undone, so there are as many bad endings as rows with u minus 1 opening brackets. The answer is L choose u minus L choose u minus 1."

#### Dry run

| n | Beginning | `open` | `left` | `ups` | `all` | `bad` | Output |
|---|---|---|---|---|---|---|---|
| 6 | `(()` | 1 | 3 | 1 | 3 choose 1 = 3 | 3 choose 0 = 1 | 2 |
| 8 | `(((` | 3 | 5 | 1 | 5 choose 1 = 5 | 5 choose 0 = 1 | 4 |
| 8 | `((` | 2 | 6 | 2 | 6 choose 2 = 15 | 6 choose 1 = 6 | 9 |
| 6 | `(` | 1 | 5 | 2 | 5 choose 2 = 10 | 5 choose 1 = 5 | 5 |
| 8 | `())(` | −1 | 4 | | | | 0 |

In the first line, the one bad ending is `))(`. After the swap it is `)))`. The fourth line gives 5, the number of all valid rows of length 6. That fits, because each of them starts with `(`.

#### Java code

```java title="Approach 3: reflect the bad endings (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String prefix = in.readLine().trim();
        int open = balance(prefix), left = n - prefix.length();
        if (open < 0 || open > left || (left - open) % 2 != 0) {
            System.out.println(0);
            return;
        }
        int ups = (left - open) / 2;                        // how many ( still have to be written
        long[] fact = new long[left + 1];                   // fact[i] = i! modulo MOD
        long[] inverse = new long[left + 1];                // inverse[i] = the inverse of i!
        fact[0] = 1;
        for (int i = 1; i <= left; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[left] = power(fact[left], MOD - 2);
        for (int i = left; i >= 1; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long all = choose(left, ups, fact, inverse);
        long bad = choose(left, ups - 1, fact, inverse);    // those that drop below 0 somewhere
        System.out.println((all - bad + MOD) % MOD);
    }

    static long choose(int a, int b, long[] fact, long[] inverse) {
        if (b < 0) return 0;
        return fact[a] * inverse[b] % MOD * inverse[a - b] % MOD;
    }

    /** Open brackets that wait for a partner after the prefix, or -1 if a ) had no partner. */
    static int balance(String prefix) {
        int open = 0;
        for (int i = 0; i < prefix.length(); i++) {
            open += prefix.charAt(i) == '(' ? 1 : -1;
            if (open < 0) return -1;                        // nothing written later can repair this
        }
        return open;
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

`readLine()` reads the whole beginning at once. A `Scanner` would work too, but it is slower for a line with a million signs.

#### Time complexity

**O(k + L + log p) = O(n + log p).** k steps for the beginning, 2L multiplications for the tables, 45 for the fast power, and 4 for the two binomial coefficients. For n = 10^6 with one given sign, that's about 2 · 10^6 multiplications with a remainder. By the rough rule, a few hundredths of a second.

#### Space complexity

**O(L)**: two tables, about 16 MB for L = 10^6. The input line needs O(k).

#### The bridge to the alternative

> "This is the answer. Both binomial coefficients share almost all factors, though. If I put the difference on one fraction bar, only one coefficient is left, and I can do without tables."

### Alternative: One product instead of two coefficients

#### What I say out loud

> "The number of bad endings is u / (d + 1) of all endings, where d is the number of closing brackets. So the good ones are (b + 1) / (d + 1) of all. I multiply L choose u by b + 1 and divide by d + 1."

#### Intuition

Neighbours in a row of Pascal's triangle differ by one factor above and one below:

```text
6 choose 1  =  6                     u / (d + 1)  =  2 / 5
6 choose 2  =  6 · 5 / 2  =  15      6 = 15 · 2 / 5

good  =  15 · (1 - 2/5)  =  15 · 3/5  =  9
                    3 = b + 1,   5 = d + 1
```

Notice that u and d don't have to be computed twice. For b = 0 the factor is 1 / (d + 1), and that's the division by k + 1 in the Catalan numbers.

#### Algorithm

1. The same checks as before. u = (L − b) / 2 and d = L − u.
2. `above = b + 1`, `below = d + 1`.
3. For i = 1 to u: multiply `above` by d + i and `below` by i.
4. Print `above * power(below, MOD - 2) % MOD`.

#### Why it is correct

L choose u is L! / (u! d!), and L choose (u − 1) is L! / ((u − 1)! (d + 1)!). The second one is the first one times u / (d + 1). So the difference is

```text
(L choose u) · (d + 1 - u) / (d + 1)  =  (L choose u) · (b + 1) / (d + 1)
```

because d − u = b. The loop computes L choose u, since the factors d + 1, …, d + u = L stand above and 1, …, u below. The divisor `below` is a product of numbers up to 10^6 + 1, so p doesn't divide it.

#### Dry run

n = 8 with `((`: b = 2, u = 2, d = 4.

| Step | `above` | `below` |
|---|---|---|
| start | b + 1 = 3 | d + 1 = 5 |
| i = 1 | 3 · 5 = 15 | 5 · 1 = 5 |
| i = 2 | 15 · 6 = 90 | 5 · 2 = 10 |

90 / 10 = 9, and that's the output. For example 1, `above` is 6 and `below` is 3, which gives 2.

#### Java code

```java title="Alternative: one product instead of two coefficients"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String prefix = in.readLine().trim();
        int open = balance(prefix), left = n - prefix.length();
        if (open < 0 || open > left || (left - open) % 2 != 0) {
            System.out.println(0);
            return;
        }
        int ups = (left - open) / 2, downs = left - ups;    // the ( and the ) that are still missing
        long above = open + 1, below = downs + 1;
        for (int i = 1; i <= ups; i++) {
            above = above * (downs + i) % MOD;
            below = below * i % MOD;
        }
        System.out.println(above * power(below, MOD - 2) % MOD);
    }

    /** Open brackets that wait for a partner after the prefix, or -1 if a ) had no partner. */
    static int balance(String prefix) {
        int open = 0;
        for (int i = 0; i < prefix.length(); i++) {
            open += prefix.charAt(i) == '(' ? 1 : -1;
            if (open < 0) return -1;                        // nothing written later can repair this
        }
        return open;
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

**O(k + u + log p)**, with u ≤ L / 2. That's about 10^6 multiplications for the largest input.

#### Space complexity

**O(1)** besides the input line.

**When to use it:** if memory matters, or if you need the exact number with `BigInteger`. The price is one more step of algebra that you have to explain.

## 5. Comparison table

n = full length, k = length of the beginning, L = n − k = free places, p = 10^9 + 7. Nothing here depends on chance. The input line itself needs O(k) and is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write all endings (too slow) | O(k + 2^L) | O(k + 2^L) | O(L) |
| 2. A table over free places and open brackets (too slow) | O(k + L²) | O(k + L²) | O(L) |
| 3. Reflect the bad endings (recommended) | O(n + log p) | O(n + log p) | O(L) |
| Alternative: one product | O(n + log p) | O(n + log p) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write all endings (too slow) | Shows the endings | Ends at about 30 free places | To check a formula |
| 2. A table over free places and open brackets (too slow) | Answers every start at once, extra rules are easy | 5 · 10^11 cells | Up to about 10^4 free places |
| 3. Reflect the bad endings (recommended) | Follows the proof directly | Two tables, a difference that can be negative | The answer |
| Alternative: one product | No tables | The short form needs more algebra | Little memory, or exact numbers |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code says what the proof says: all minus bad.

**Is it optimal?** In the worst case, a correct program has to look at essentially every sign of the beginning, because one wrong sign can change the answer to 0. So O(k) is a lower bound for reading. The part with the free places is one loop.

**When another one is better in practice:** the alternative is shorter and needs no tables. If you're comfortable with the algebra, it's as good an answer.

**Where to stop:** after Approach 3. 16 MB is far below the limit of 512 MB.

## 7. Interview script: code it and test it

### What I say while coding

> "`balance` returns −1 in the moment when the number drops below 0. If I only looked at the end, `())(` would pass."

> "Then the two other checks: too many open brackets, and the parity."

> "`ups` is the number of opening brackets that are still missing. The tables go up to `left`, which can be 0. Then they have one entry, and that's fine."

> "`choose` returns 0 for a negative number. That happens when `ups` is 0: then I only close brackets, and nothing can go wrong."

> "The difference of two remainders can be negative. So I add `MOD` once."

### Testing out loud

**A normal case, `(()` with n = 6:** open 1, left 3, ups 1. 3 − 1 = 2. Correct.

**A second one, `(((` with n = 8:** open 3, left 5, ups 1. 5 − 1 = 4. Correct.

**A wrong beginning, `())(` with n = 8:** `balance` returns −1 at the third sign. It prints 0. Correct. The same for `)` with n = 1.

**Too many open, `(((((` with n = 8:** open 5, left 3. It prints 0. Correct.

**Odd length, `(()` with n = 9:** open 1, left 6. The difference 5 is odd. It prints 0. Correct.

**A complete valid row, `(()())()` with n = 8:** open 0, left 0, ups 0. `all` is 1 and `bad` is 0. It prints 1. Correct.

**A complete row that is still open, `(()(` with n = 4:** open 2, left 0. It prints 0. Correct.

**Exactly enough places, `(((` with n = 6:** open 3, left 3, ups 0. 1 − 0 = 1. Correct: only `)))` fits.

**A negative difference, `(` with n = 38:** `all` is 672631781 and `bad` is 905368605. The difference is −232736824. With p added it's 767263183. Correct: that is the number of all valid rows of length 38, as on [[cses-bracket-sequences-i|Bracket Sequences I]].

**The largest n, `(` with n = 1000000:** left 999,999, ups 499,999. `all` is 998346392, `bad` is 784404825, and the output is 213941567. The site stores this official test, and the output agrees.

**Official tests:** the site stores 8 of the 12 CSES tests. Approach 3 and the alternative pass all 8. Approach 2 passes the 7 with n up to 100. Approach 1 passes the 6 with n up to 9. I did not run the slow ones on the rest. My own tests check every possible beginning for n up to 9, and beginnings with up to a million signs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Wrong beginnings, k = n, odd n |
| Slow solutions | 6 min | Balance, search, table |
| Reflection | 12 min | u and d, first mistake, swap, both directions |
| Code | 8 min | `balance`, three checks, tables, difference |
| Test | 6 min | One example for each check |
| Follow-ups | 7 min | A given end, several questions, a largest depth |
| Reserve | 2 min | |

**Where the time should go:** half into the reflection and half into the cases with 0. Most wrong submissions I'd expect come from the checks, not from the formula.

**If you get stuck:**

1. Solve it without a given beginning first, then ask where the start value 0 was used.
2. If you don't find the reflection, offer the table. It is correct, and it shows the zeros.
3. Compare the table with Pascal's triangle: 5, 4 and 1 in the last row are 10 − 5, 5 − 1 and 1 − 0. These are differences of neighbours in the row 1, 5, 10, 10, 5, 1.

## 9. Interviewer challenges

### About the beginning

#### Why is it enough to know the balance of the beginning?

**What they are testing:** whether you can say what a state is.

**How to reason:** ask which facts about the past can influence the future.

**What I say:** "A completion is valid if the balance never drops below 0 from now on and ends at 0. Both conditions depend only on the current balance and the signs that follow. So `(()` and `()(` have the same completions. The one thing that the balance doesn't show is an earlier mistake, so I check for it while reading."

**Nuance:** with several types of brackets, the balance is not enough. Then you'd need the open brackets in order, on a stack.

#### Isn't it enough to check the balance at the end of the beginning?

**What they are testing:** care with the first condition.

**How to reason:** find a beginning that goes below 0 and comes back.

**What I say:** "No. `)(` ends with balance 0, but it's already wrong. If I drop the early check, n = 4 with `)(` prints 1 instead of 0, and `())(` with n = 8 prints 2 instead of 0. I ran both."

**Nuance:** if the balance is negative at the end, some solutions still print 0 by luck. For `())` with n = 6, the program without the early check does that (I ran it). So test a beginning that comes back to 0.

### About the formula

#### The start is b now. Why does the reflection line stay at −1?

**What they are testing:** whether you understand the argument or only the formula for b = 0.

**How to reason:** ask what the line stands for.

**What I say:** "The line is the first forbidden balance. That is −1, wherever I start. The start only decides how many brackets are missing. The end is 0, and its mirror image at the line −1 is −2. Both don't depend on b. The only condition on the start is that it's above the line, so that a path to −2 has to touch it."

**Nuance:** you can mirror the part before the first mistake instead. Then the start b becomes −2 − b, and the end stays 0. It gives the same number.

#### Which of your three checks are really needed?

**What they are testing:** whether you know your own code.

**How to reason:** remove one check at a time and look at the output.

**What I say:** "The check for −1 and the parity check are needed. Without the parity check, `(()` with n = 9 prints 9. The check for too many open brackets isn't needed in Approach 3: `ups` would be negative, and `choose` returns 0 for that. I keep it, because it says what I mean. In the alternative it is needed."

**Nuance:** without it, the alternative prints 400000004 for `(((((` with n = 8 (I ran it). A formula is only valid under the conditions of its proof.

## 10. Follow-up questions the interviewer might ask

**"What if the end of the row is given too?"**
Read the end from right to left and count the closing brackets that wait for a partner. If that number is c, the middle has to lead from b to c. All: L choose u with u = (L + c − b) / 2. The mirror image of c at −1 is −2 − c, so the bad ones are L choose (u − c − 1). O(n + log p) time, O(L) space.

**"Many questions with different beginnings?"**
Prepare the tables once up to the largest n. Then each question costs its length for reading and a few multiplications. O(n + total length) time, O(n) space.

**"What if the beginning grows sign by sign, and you want the answer each time?"**
Update the balance in O(1), and use the prepared tables: O(1) per sign. Once the balance has dropped below 0, all later answers are 0. O(n) space.

**"What if at most h brackets may be open at the same time?"**
Then there are two lines, −1 and h + 1. The table with h + 1 columns works: O(L · h) time, O(h) space. With repeated reflections at both lines you get a sum with changing signs and O(L / h + 1) terms. I name it here without a proof.

**"Give me the j-th completion in alphabetical order."**
Take `(` as the smaller sign. Compute how many completions start with `(`, using the formula with b + 1 and L − 1. If j is at most this number, write `(`. Otherwise subtract it and write `)`. O(1) per place after O(L) preparation. It needs exact numbers, so it's practical only for short rows or with a limit on j.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only the final balance of the beginning.** `)(` with n = 4 prints `1` instead of 0 (verified).
- **Forgetting the parity.** `(()` with n = 9 prints `9` (verified). The integer division hides the half bracket.
- **Mirroring with the wrong sign.** With one `)` less instead of one `(` less, `((` with n = 6 prints `1000000005`, and `(()` with n = 6 prints `0` (verified). If the beginning is balanced, as in `()`, the mistake can't be seen, because both numbers are the same.
- **Using the full length for the coefficients.** With n instead of n − k, `((` with n = 6 prints `9` instead of 3 (verified).
- **Forgetting the bad endings.** `(()` with n = 6 prints `3` (verified).

### Implementation mistakes

> [!MISTAKE] A negative output
> With `(all - bad) % MOD`, `(` with n = 38 prints `-232736824` (verified). In Java, `%` keeps the sign. The examples and also n = 36 are right, so small tests don't show it.

- **No guard in `choose`.** For `(((` with n = 6, `ups` is 0, and the program stops with an `ArrayIndexOutOfBoundsException` for the index −1 (verified). A complete row does the same.
- **Swapping `+` and `-` in `ups`.** With `(left + open) / 2`, `(((` with n = 8 prints `1000000002` (verified).
- **Building the beginning sign by sign with `s += c`.** That copies the string each time and takes O(k²) steps. Read the line at once.

## 12. Pattern recognition

**The pattern:** paths with steps up and down, a start, an end, and a forbidden line. The number of good paths is the number of all paths minus the number of paths to the mirrored end.

**Signals in the problem statement:**

- Something goes up and down by one and must never drop below a limit.
- A part of the sequence is already fixed, so the start isn't 0.
- Only the number of completions is asked for, modulo a prime, with n up to 10^6.

**Related problems in this list:**

- [[cses-bracket-sequences-i|Bracket Sequences I]]: the case without a beginning, and the Catalan numbers.
- [[nc-valid-parenthesis-string|Valid Parenthesis String]]: a balance with free signs, where only yes or no is asked.
- [[nc-generate-parentheses|Generate Parentheses]]: write all rows.
- [[cses-binomial-coefficients|Binomial Coefficients]]: the tables used here.
- [[cses-distributing-apples|Distributing Apples]]: rows of two signs without a forbidden line.

**Takeaway:** first reduce the given beginning to the one number that matters. Then check when a solution is impossible. Only then use the formula.

## 13. 60-second revision card

**Key insight:** with b open brackets, L free places and u = (L − b) / 2, the answer is (L choose u) − (L choose u − 1).

**Invariant:** swapping the signs after the first −1 keeps this first −1 in place, so bad endings and rows to −2 are equally many.

**Complexity:** O(n + log p) time, O(L) space with tables, O(1) with single products.

**Code skeleton:** (this version computes the two coefficients with single products, without tables)

```java title="Bracket Sequences II, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), open = 0;
        String prefix = in.readLine().trim();
        boolean good = true;
        for (char c : prefix.toCharArray()) {
            open += c == '(' ? 1 : -1;
            if (open < 0) good = false;
        }
        int left = n - prefix.length(), ups = (left - open) / 2;
        if (!good || open > left || (left - open) % 2 != 0) {
            System.out.println(0);
            return;
        }
        long all = choose(left, ups), bad = ups == 0 ? 0 : choose(left, ups - 1);
        System.out.println((all - bad + MOD) % MOD);
    }

    static long choose(int a, int b) {
        long above = 1, below = 1;
        for (int i = 1; i <= b; i++) {
            above = above * (a - b + i) % MOD;
            below = below * i % MOD;
        }
        for (long e = MOD - 2; e > 0; e >>= 1) {            // above * below^(MOD - 2)
            if ((e & 1) == 1) above = above * below % MOD;
            below = below * below % MOD;
        }
        return above;
    }
}
```

**Main traps:**

- Check the balance after every sign.
- b > L or L − b odd: 0.
- u = 0: no bad endings.
- Add p before the last remainder.

**What to say in one breath:** "The beginning only matters through its number b of open brackets, if it never drops below zero. With L places left I need u opening brackets, u equal to L minus b over 2. All endings are L choose u. In a bad ending I swap the signs after the first minus one, and it ends at minus two, with u minus 1 opening brackets. So I subtract L choose u minus 1."
