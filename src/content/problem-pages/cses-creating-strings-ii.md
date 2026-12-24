---
problemId: cses-creating-strings-ii
title: Creating Strings II
source: cses
sourceUrl: https://cses.fi/problemset/task/1715
difficulty: medium
patterns: [mathematics, combinatorics, number-theory, frequency-counting]
relatedLessons: [a2-frequency-counting, a9-permutations, a9-combinations, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a word of n small letters. You may put its letters in any order, and you have to use all of them. How many different strings can you get? Print this number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
aabac     20
```

The word has three `a`, one `b` and one `c`. There are 20 different strings, for example `aaabc`, `abaca` and `cbaaa`.

**Example 2** (an extra example)

```text
Input     Output
aab       3
```

The strings are `aab`, `aba` and `baa`. Swapping the two `a` gives the same string, so it is not counted again.

**Example 3** (an extra example)

```text
Input             Output
abcdefghijklm     227020758
```

All 13 letters are different, so every order is a new string. There are 6227020800 of them, and the remainder is 227020758.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Each character is between a and z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You don't have to print the strings. You only need to know how many there are.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down all strings for `aab` and for `aabb`. Count them.
3. Compare with the number of strings for `abc` and for `abcd`. What do equal letters change?
4. Look for a rule that also works for a word with a million letters.
5. Test with all three examples, with one letter, and with `aaaa`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The order of the letters in the input doesn't matter. `aabac` and `caaab` have the same answer. So the only information you need is how often each letter occurs.

> [!HINT] Hint 2: the kind of tool you need
> Give equal letters different colours, so that all n letters are different. Then there are n! orders. Now remove the colours. How many coloured orders turn into the same string?

> [!HINT] Hint 3: almost the whole plan
> The answer is n! divided by the factorial of each letter's count. You work modulo a prime p, so you can't divide. Instead, multiply by the inverse x^(p − 2), where x is the product of the factorials of the counts. One table of factorials up to n and one fast power are enough.

**Check yourself before revealing the walkthrough**

- [ ] `aabac` gives 20
- [ ] `aaaa` gives 1
- [ ] `aabbccddeeffg` gives 97297200
- [ ] I can explain my rule with `aab`, without only quoting a formula
- [ ] My solution also works for a million letters

## 3. Interview script: understand the problem (≈3 min)

**Me:** I rearrange the letters of a word and count the different results. Do I have to use every letter, or are shorter strings allowed too?

**Interviewer:** Every letter, exactly as often as it occurs.

**Me:** So for `aabac`, a string like `abc` doesn't count.

**Interviewer:** Right.

**Me:** Let me do `aabb` by hand. If the first letter is `a`, I have to order `a`, `b`, `b`: that's `abb`, `bab`, `bba`. By symmetry there are three more that start with `b`. Six in total. If all four letters were different, I would have 24. So equal letters reduce the number by a factor of four here.

**Interviewer:** Why four?

**Me:** I can swap the two `a`, and I can swap the two `b`. Neither changes the string. That's 2 · 2 ways to write the same thing. I'd like to turn that into a rule for any counts.

**Interviewer:** And if the word has a million letters?

**Me:** Then I can't list anything. The count itself can have more than a million digits, so I need the remainder, and I have to be careful with divisions.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | The number of strings is huge. I need a formula that takes about n steps. |
| Letters a to z | At most 26 different counts. An array of 26 numbers is enough. |
| Answer modulo 10^9 + 7 | A division has to be replaced by an inverse. |
| 1 ≤ n | The word is never empty. |
| Time limit 1 s | A few million multiplications are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every letter is used | All strings have the length n. |
| Two results with the same letters in the same places are one string | I must not count swaps of equal letters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| 10^9 + 7 is a prime | The inverse with x^(p − 2) depends on it. It's a well-known prime. |
| The line may end with a space or a carriage return | I call `trim()`, so that such a character is not counted as a letter. |

### Edge cases I will keep in mind

- One letter.
- All letters equal, so there is one string.
- All letters different.
- An answer above 10^9 + 7 before the remainder is taken.
- n = 10^6, with one letter or with two letters that occur equally often.

## 4. Think out loud: from first idea to best solution

> "I can write down all strings, but their number explodes. To count without listing, I can choose places: first the places for all `a`, then for all `b` among the rest. That gives a product of binomial coefficients. If I write these out, most factorials cancel, and one short formula is left."

### Approach 1: Write down all strings (too slow)

#### What I say out loud

> "I fill the string from left to right. For each place I try every different letter that is still left. This way I never write the same string twice. I don't store the strings, I only count how often I reach the end."

#### Intuition

This is the search from [[cses-creating-strings|Creating Strings]]. The array `count` says how many copies of each letter are left. The important detail is that I choose a *letter*, not a *position in the input*. Two equal letters are one choice.

```mermaid title="All 9 calls for aab: each arrow is the letter for the next place"
flowchart TD
    R["empty: a a b left"] -->|a| A["a: a b left"]
    R -->|b| B["b: a a left"]
    A -->|a| AA["aa: b left"]
    A -->|b| AB["ab: a left"]
    B -->|a| BA["ba: a left"]
    AA -->|b| AAB["aab: finished"]
    AB -->|a| ABA["aba: finished"]
    BA -->|a| BAA["baa: finished"]
```

Notice that the root has two arrows and not three, although three letters are left. That is why `aab` appears only once.

#### Algorithm

1. Count the letters.
2. `build(count, left)`: if no letter is left, one string is finished, so return 1.
3. Otherwise, for each letter with a positive count: take one copy away, add the result of the call for the rest, and put the copy back.

#### Why it is correct

Every string made of these letters is one path from the root: at each place, its letter is still available, so the arrow exists. Two different paths take different letters at some place, so they end in different strings. So the number of finished paths is the number of different strings.

#### Dry run

`aab`. The program takes letters in the order of the alphabet.

| Step | String so far | What happens |
|---|---|---|
| 1 | `a` | left: one `a`, one `b` |
| 2 | `aa` | left: one `b` |
| 3 | `aab` | finished, first string |
| 4 | `ab` | one step back, then `b` instead of `a` |
| 5 | `aba` | finished, second string |
| 6 | `b` | back to the start; left: two `a` |
| 7 | `ba` | left: one `a` |
| 8 | `baa` | finished, third string |

That is 8 steps and the first call, so 9 calls, for the answer 3. For `aabac` the program makes 64 calls and returns 20.

#### Java code

```java title="Approach 1: write down all strings (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int[] count = new int[26];                          // how many copies of each letter are left
        for (int i = 0; i < s.length(); i++) count[s.charAt(i) - 'a']++;
        System.out.println(build(count, s.length()) % MOD);
    }

    /** Number of different strings that use up all letters that are left. */
    static long build(int[] count, int left) {
        if (left == 0) return 1;                            // one string is finished
        long strings = 0;
        for (int c = 0; c < 26; c++) {
            if (count[c] == 0) continue;
            count[c]--;                                     // letter c stands on the next place
            strings += build(count, left - 1);
            count[c]++;                                     // put it back
        }
        return strings;
    }
}
```

#### Time complexity

**O(26 · n · S)**, where S is the number of different strings. Each finished string has a path of at most n calls, and each call looks at 26 letters. S can be as large as n!. For the ten letters `abcdefghij` there are 3,628,800 strings, and I counted 9,864,101 calls. With 26 different letters there would be about 4 · 10^26 strings.

#### Space complexity

**O(n)** for the recursion, one level per letter. The strings are not stored.

#### The bridge to the next approach

> "The search reaches every string one by one. But look at the tree: below `ab` and below `ba` the same letters are left, so the same number is computed again. The strings are different, but the counting repeats. Can I make one decision for all copies of a letter at once? A string is fixed as soon as I know which places hold an `a`, which hold a `b`, and so on. So I choose places instead of letters."

### Approach 2: Choose the places for each letter

#### What I say out loud

> "I have n empty places. First I choose the places for all `a`. That's n choose count of a. Then I choose the places for all `b` among the places that are left. I go on like this and multiply the numbers."

#### Intuition

"n choose k" is the number of ways to choose k of n things when the order doesn't matter. It is explained on the page [[cses-binomial-coefficients|Binomial Coefficients]]. For `aabac`:

```text
places          1   2   3   4   5

letter a, 3x    a   a   .   a   .      5 choose 3 = 10 ways
letter b, 1x    a   a   b   a   .      2 choose 1 =  2 ways
letter c, 1x    a   a   b   a   c      1 choose 1 =  1 way

                                       10 · 2 · 1 = 20 strings
```

Notice the second line. Wherever the three `a` stand, two places are left for `b`. So the numbers can be multiplied.

#### Algorithm

1. Count the letters. `free = n`, `ways = 1`.
2. For each letter that occurs: multiply `ways` by `choose(free, count)`, then reduce `free` by the count.
3. `choose(a, k)` multiplies the k factors a − k + 1, …, a above the fraction bar, and 1, …, k below. It divides by multiplying with the inverse of the lower product.

**The inverse, in short:** modulo a prime p, the number x^(p − 2) undoes a multiplication by x, if x is not a multiple of p. The page [[cses-binomial-coefficients|Binomial Coefficients]] explains it in its second approach, and [[cses-exponentiation-ii|Exponentiation II]] proves the theorem behind it. The fast power is from [[cses-exponentiation|Exponentiation]].

#### Why it is correct

Each string is described by its sets of places: one set per letter, no place in two sets, and every place in some set. The steps build each such description once. The number of ways for a letter depends only on how many places are free, not on which ones. That is why multiplying is allowed.

The inverse exists, because all factors are at most 10^6, which is smaller than the prime p.

#### Dry run

`aabac`:

| Letter | `free` | Count | `choose` | `ways` |
|---|---|---|---|---|
| start | 5 | | | 1 |
| `a` | 5 | 3 | 10 | 10 |
| `b` | 2 | 1 | 2 | 20 |
| `c` | 1 | 1 | 1 | 20 |

And `aab`: 3 choose 2 = 3 for the `a`, then 1 choose 1 = 1 for the `b`. The answer is 3.

#### Java code

```java title="Approach 2: choose the places for each letter"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int[] count = new int[26];
        for (int i = 0; i < s.length(); i++) count[s.charAt(i) - 'a']++;

        long ways = 1;
        int free = s.length();                              // places that are still empty
        for (int c = 0; c < 26; c++) {
            if (count[c] == 0) continue;
            ways = ways * choose(free, count[c]) % MOD;     // choose the places for letter c
            free -= count[c];
        }
        System.out.println(ways);
    }

    /** Number of ways to choose k of a places, modulo MOD. */
    static long choose(int a, int k) {
        long above = 1, below = 1;
        for (int i = 1; i <= k; i++) {
            above = above * (a - k + i) % MOD;
            below = below * i % MOD;
        }
        return above * power(below, MOD - 2) % MOD;         // power(x, MOD - 2) is the inverse of x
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

**O(n + 26 · log p).** A letter with k copies costs 2k multiplications, and all k together are n. So that's 2n, and one fast power per different letter with 45 multiplications. For n = 10^6 this is about 2 · 10^6 multiplications with a remainder. By the rough rule of 10^8 simple steps per second, it fits.

#### Space complexity

**O(1)** besides the input: 26 counts.

#### The bridge to the next approach

> "This passes already. But let me write the product with factorials, because I suspect that a lot cancels.
>
> 5 choose 3 is 5! / (3! · 2!). Then 2 choose 1 is 2! / (1! · 1!). The 2! is below in the first fraction and above in the second. So it disappears. What's left of a letter is only the factorial of its count."

### Approach 3: n! divided by the factorials of the counts (recommended)

#### What I say out loud

> "The places that are left after one letter are the places I start with for the next letter. So these factorials cancel. The answer is n! over the product of the factorials of the counts. I compute all factorials up to n, multiply the ones below the fraction bar, and use one inverse."

#### Intuition

**The cancelling:**

```text
   5!        2!        1!              5!
-------- · ------- · ------- =  --------------  =  120 / 6  =  20
 3! · 2!   1! · 1!   1! · 0!     3! · 1! · 1!
      ^    ^    ^    ^
      cancel    cancel
```

**The same formula without any choosing.** Give the equal letters colours, or numbers: a₁, a₂, b. Now all letters are different, and there are 3! = 6 orders. Remove the numbers again:

```mermaid title="aab with numbered letters: 3! = 6 orders become 3 strings"
flowchart LR
    X1["a₁ a₂ b"] --> S1["aab"]
    X2["a₂ a₁ b"] --> S1
    X3["a₁ b a₂"] --> S2["aba"]
    X4["a₂ b a₁"] --> S2
    X5["b a₁ a₂"] --> S3["baa"]
    X6["b a₂ a₁"] --> S3
```

Notice that every string on the right has the same number of arrows. There are 2! ways to number its two `a`. So I count in groups of equal size: 6 orders in groups of 2 make 3 strings. A number of this kind, a factorial divided by several factorials that belong to its parts, is called a **multinomial coefficient**.

**Why a factorial and not the count itself?** With three `a`, a string can be numbered in 3 · 2 · 1 = 6 ways, not in 3. For counts of 1 and 2 there is no difference, so small examples hide this mistake.

#### Algorithm

1. Count the letters.
2. `fact[0] = 1`, and `fact[i] = fact[i - 1] * i % MOD` up to n.
3. `below` = the product of `fact[c]` over all 26 counts. A letter that doesn't occur contributes `fact[0]` = 1.
4. Print `fact[n] * power(below, MOD - 2) % MOD`.

#### Why it is correct

**The formula.** Let S be the number of different strings, and let the counts be c₁, …, c₂₆. I number the copies of each letter. Then there are n! numbered orders. Removing the numbers turns each of them into one string. Take any string. Its numbered versions are found by numbering the copies of the first letter in c₁! ways, those of the second in c₂! ways, and so on. All these choices are independent. So each string comes from exactly c₁! · … · c₂₆! numbered orders. This gives S · c₁! · … · c₂₆! = n!.

**The remainders.** This equation has whole numbers only, so it also holds for the remainders. I multiply both sides by the inverse of `below`. S is left on one side, and what the program prints is on the other. The inverse exists, because every count is at most 10^6 and p is a larger prime. So p divides none of the factorials.

**The 30-second version to say to the interviewer:**

> "If all n letters were different, there would be n! orders. Equal letters can be swapped without changing the string. For a letter that occurs c times there are c! such rearrangements. So every string is counted once for each combination of them, always the same number of times. I divide n! by the product of the c!. Modulo a prime, dividing means multiplying by x to the power p − 2. The table of factorials takes n steps, and then there's one fast power."

#### Dry run

`aabac`. The table is `fact` = 1, 1, 2, 6, 24, 120.

| Letter | Count | `fact[count]` | `below` |
|---|---|---|---|
| start | | | 1 |
| `a` | 3 | 6 | 6 |
| `b` | 1 | 1 | 6 |
| `c` | 1 | 1 | 6 |
| `d` to `z` | 0 | 1 | 6 |

The inverse of 6 is 166666668. Check: 6 · 166666668 = 1000000008 = p + 1. The output is 120 · 166666668 = 20000000160 = 20 · p + 20, with the remainder 20.

For `aab`: 6 above, 2 below, the inverse of 2 is 500000004, and the output is 3.

#### Java code

```java title="Approach 3: n! divided by the factorials of the counts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int n = s.length();
        int[] count = new int[26];
        for (int i = 0; i < n; i++) count[s.charAt(i) - 'a']++;

        long[] fact = new long[n + 1];                      // fact[i] = i! modulo MOD
        fact[0] = 1;
        for (int i = 1; i <= n; i++) fact[i] = fact[i - 1] * i % MOD;

        long below = 1;                                     // how often each string is counted in n!
        for (int c : count) {
            below = below * fact[c] % MOD;
        }
        System.out.println(fact[n] * power(below, MOD - 2) % MOD);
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

**O(n + 26 + log p).** Counting takes n steps and the table takes n multiplications. Then there are 26 multiplications for `below`, 45 for the inverse, and one for the result. For n = 10^6, that is about 10^6 multiplications with a remainder, half as many as in Approach 2. That's about a hundredth of a second by the rough rule.

#### Space complexity

**O(n)**: the table of factorials takes about 8 MB as `long`. The input string itself has n characters.

#### The bridge to the alternative

> "This is done for one word. But suppose the letters arrive one by one, and I need the answer after each letter. Going from n − 1 to n letters multiplies the top by n. The count c of one letter grows by 1, so the bottom is multiplied by the new c. That's one step per letter."

### Alternative: One letter at a time (an answer for every prefix)

#### What I say out loud

> "I keep the answer for the letters so far. A new letter multiplies it by the new length and divides it by the new count of this letter. For the division I prepare the inverses of 1 to n."

#### Intuition

```text
word so far     aab            aaba           what changed
formula         3! / (2! 1!)   4! / (3! 1!)   · 4 above, · 3 below
answer          3              4              3 · 4 / 3 = 4
```

Notice that all other factors stay the same.

For this I need the inverse of every i up to n. A fast power for each would be 45 million multiplications. There is a shorter way: compute the inverse of i from the inverse of a smaller number.

#### Algorithm

1. `inv[1] = 1`. For i = 2 to n: `inv[i] = (MOD - MOD / i) * inv[MOD % i] % MOD`.
2. Go through the word. For the letter at place i: increase its count, then `ways = ways * i * inv[count]`, with a remainder after each multiplication.
3. Print `ways`. (After each letter, it is the answer for the letters so far.)

#### Why it is correct

**The table.** Divide p by i: p = q · i + r with 0 < r < i. The remainder r is not 0, because p is a prime and i is between 2 and p − 1. Modulo p, this says q · i + r ≡ 0, so r ≡ −q · i. Multiply both sides by the inverse of r and the inverse of i. The result is: the inverse of i is −q times the inverse of r. And −q is the same as p − q. Since r is smaller than i, its inverse is already in the table.

**The walk.** After i letters, `ways` is i! divided by the factorials of the counts so far. The next step changes i! to (i + 1)! and one c! to (c + 1)!. The program multiplies by exactly these two changes.

#### Dry run

`aabac`. The table is `inv[1..5]` = 1, 500000004, 333333336, 250000002, 400000003.

| i | Letter | New count | `ways` | Meaning |
|---|---|---|---|---|
| 1 | `a` | 1 | 1 · 1 / 1 = 1 | `a` |
| 2 | `a` | 2 | 1 · 2 / 2 = 1 | `aa` |
| 3 | `b` | 1 | 1 · 3 / 1 = 3 | the strings of `aab` |
| 4 | `a` | 3 | 3 · 4 / 3 = 4 | the strings of `aaba` |
| 5 | `c` | 1 | 4 · 5 / 1 = 20 | the strings of `aabac` |

#### Java code

```java title="Alternative: one letter at a time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int n = s.length();
        long[] inv = new long[n + 1];                       // inv[i] = the inverse of i (not of i!)
        inv[1] = 1;
        for (int i = 2; i <= n; i++) inv[i] = (MOD - MOD / i) * inv[MOD % i] % MOD;

        int[] count = new int[26];
        long ways = 1;                                      // the answer for the letters read so far
        for (int i = 1; i <= n; i++) {
            int c = s.charAt(i - 1) - 'a';
            count[c]++;
            ways = ways * i % MOD * inv[count[c]] % MOD;
        }
        System.out.println(ways);
    }
}
```

#### Time complexity

**O(n).** Two multiplications per letter for the walk and one for the table, plus two divisions by i in the table.

#### Space complexity

**O(n)** for the table of inverses, about 8 MB.

**When to use it:** if you need the answer for every prefix, or if letters are appended while the program runs. For one word, Approach 3 is shorter to explain.

## 5. Comparison table

n = length of the word, S = number of different strings (up to n!), p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write down all strings (too slow) | O(26 · n · S) | O(26 · n · n!) | O(n) |
| 2. Choose the places for each letter | O(n + 26 log p) | O(n + 26 log p) | O(1) |
| 3. n! divided by the factorials (recommended) | O(n + log p) | O(n + log p) | O(n) |
| Alternative: one letter at a time | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write down all strings (too slow) | Shows the strings, needs no formula | Useless from about 12 different letters on | To check a formula, or if the strings themselves are wanted |
| 2. Choose the places for each letter | No table | Up to 26 inverses, more code | If memory is short |
| 3. n! divided by the factorials (recommended) | One line of mathematics, one inverse | A table with n + 1 entries | The answer |
| Alternative: one letter at a time | An answer after every letter | The rule for the inverses must be explained | Letters that arrive one by one |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The formula can be explained with a picture of numbered letters in one minute.

**Is it optimal?** In the worst case, a correct program has to look at essentially every letter, because one letter can change the counts. So O(n) is also a lower bound, up to constant factors.

**When another one is better in practice:** Approach 2 needs no table. The alternative gives all prefixes.

**Where to stop:** after Approach 3. Saving the 8 MB doesn't matter with a limit of 512 MB.

## 7. Interview script: code it and test it

### What I say while coding

> "I read one line and trim it. Then I count the letters in an array of 26."

> "`fact[0]` is 1. That's needed, since most letters may not occur at all."

> "I multiply the factorials of all 26 counts first and invert the product once. I don't need one inverse per letter."

> "Two remainders multiplied are below 10^18 · 1.01, and a `long` holds up to 9.2 · 10^18. So one product fits, but not a product of three."

### Testing out loud

**A normal case, `aabac`:** above 120, below 6, inverse 166666668, output 20. Correct.

**A second one, `level`:** the counts are 2, 2 and 1. Above 120, below 4, inverse 250000002, output 30. Correct, since 120 / 4 = 30.

**One letter, `a`:** `fact` is 1, 1. Above 1, below 1, output 1. Correct.

**All letters equal, `aaaa`:** above 24, below 24, inverse 41666667, output 1. Correct.

**All letters different, `abcdefghijklm`:** all counts are 1, so `below` stays 1. The output is `fact[13]` = 227020758. That is 6227020800 − 6 · 1000000007. Correct.

**An answer whose factorial is above p, `aabbccddeeffg`:** 13! has the remainder 227020758, `below` is 2^6 = 64, and its inverse is 140625001. The output is 97297200. Correct, since 6227020800 / 64 = 97297200.

**The largest n with one letter:** above and below are both 641102369, and the output is 1. Correct.

**The largest n with two letters, 500,000 each:** `below` is 167680011, and the output is 996692777. That is 1,000,000 choose 500,000. I can't check it by hand. My tests compute it a second way, from its prime factors, and get the same.

**Official tests:** the site stores 8 of the 13 CSES tests, with at most 100 letters each. Approaches 2 and 3 and the alternative pass all 8. Approach 1 passes the three short ones, and I did not run it on the five words with 100 letters. My own tests add words with a million letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All letters are used, count different strings |
| Listing | 4 min | The search and why it explodes |
| Formula | 9 min | Choose places, cancel, numbered letters |
| Division | 6 min | Why `/` fails, the inverse |
| Code | 7 min | Counts, factorials, one power |
| Test | 5 min | `aabac`, `aaaa`, 13 different letters |
| Follow-ups | 9 min | Prefixes, rank of a string, conditions |
| Reserve | 2 min | |

**Where the time should go:** into the reason for the formula. Many people remember it. Fewer can say why every string is counted equally often.

**If you get stuck:**

1. Count `aab` and `aabb` by hand and compare with 3! and 4!.
2. If you don't see the groups, use binomial coefficients: the places for one letter after the other. That's correct and fast enough.
3. If you forget the inverse, say that you need a number that undoes a multiplication modulo p. Write the formula with an exact division first and mark the place.

## 9. Interviewer challenges

### About the formula

#### Why do you divide by c! and not by c?

**What they are testing:** whether you understand the formula or remember it.

**How to reason:** count how many numbered versions one string has.

**What I say:** "Because the c copies can change places among each other in c! ways, and all of them give the same string. With `aaaa`, all 24 numbered orders are the same string, and 24 / 4 would give 6. I tried it: dividing by the counts prints 6 for `aaaa` and 40 for `aabac`."

**Nuance:** for `aabb` this wrong version also prints 6, which is right, because 2! = 2. So test with a letter that occurs three times.

#### Why may you divide at all? Is the result always a whole number?

**What they are testing:** the difference between the exact number and its remainder.

**How to reason:** the formula counts something, or it counts groups of equal size.

**What I say:** "The exact quotient is a whole number, because it counts strings. The n! orders are split into groups of equal size without a rest. But the remainders are not multiples of each other any more. So I use the equation S · below = n! and undo the multiplication with an inverse."

**Nuance:** as long as n! is smaller than p, so up to 12 letters, a normal division works. For `aabcdefghijklm` with 14 letters, `/` prints 89145295 instead of 589145299 (I ran it).

#### Can the inverse fail to exist?

**What they are testing:** the condition of Fermat's theorem.

**How to reason:** look for the prime p among the factors of `below`.

**What I say:** "Only if p divides `below`. Its factors are all at most n, so at most a million, and p is a prime of about a billion. So it can't happen here. With a modulus like 1009 it would happen for a letter that occurs 1009 times or more."

**Nuance:** in that case you count how often p divides the numbers above and below. Or you use Pascal's triangle for a small n.

#### Could you get a wrong answer from an overflow?

**What they are testing:** care with number types.

**How to reason:** find the largest intermediate value.

**What I say:** "Every factor is a remainder, so at most 10^9 + 6. Two of them multiplied stay below 1.1 · 10^18. A `long` holds up to about 9.2 · 10^18. I take the remainder after every multiplication, so there is never a product of three."

**Nuance:** without the remainder in `below`, `aabac` is still right. A word with 12 `a`, 12 `b` and 12 `c` prints 796420509 instead of 738828083 (I ran it).

## 10. Follow-up questions the interviewer might ask

**"What if I want the answer after every letter that is appended?"**
Multiply by the new length and by the inverse of the new count. That's the alternative above. O(1) per letter after O(n) preparation, O(n) space.

**"What if shorter strings count too?"**
Then a string uses k copies of a letter with 0 ≤ k ≤ c. Work letter by letter: `ways[len]` is the number of strings of length `len` made of the letters so far. Adding a letter with k copies multiplies by `(len + k) choose k`, the places for the new letter. O(n²) time in total, since the letter with count c costs O(n · c), and O(n) space. With a fast polynomial product it gets below that.

**"What if two equal letters must not stand next to each other?"**
Then the groups are no longer independent. That is [[cses-counting-reorders|Counting Reorders]]. It glues equal letters into blocks and corrects for the glued ones, with an O(n²) table.

**"Can you print the k-th string in alphabetical order?"**
Go from left to right. For each possible next letter, compute with the formula how many strings start that way. If k is larger, subtract the number and try the next letter. O(26 · n) steps after the factorials. This needs exact numbers, so it's only practical if the total fits in a `long`, or with `BigInteger`.

**"What if the alphabet is large, for example words instead of letters?"**
Nothing changes in the formula. Only the counting needs a hash map or sorting. O(n) expected time with a `HashMap`, assuming hash codes spread well, or O(n log n) with sorting. O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the equal letters.** n! alone prints `120` for `aabac` (verified). For `abc` it is right, so a test without a repeated letter hides the mistake.
- **Dividing by the counts instead of their factorials.** `aabac` prints `40`, and `aaaa` prints `6` (verified).
- **Adding the factorials below.** If you add instead of multiply, `aab` prints `214285716` instead of 3 (verified). The choices for different letters are independent, so they multiply.
- **Choosing from all n places for every letter.** In Approach 2, without the line `free -= count[c]`, `aabac` prints `250` (verified). That is 10 · 5 · 5: several letters would share one place.

### Implementation mistakes

> [!MISTAKE] A normal division of remainders
> With `fact[n] / below`, the examples `aabac` and `aab` are right. `aabbccddeeffg` prints `3547199` instead of 97297200 (verified). The remainder of 13! is no longer a multiple of 64.

- **Forgetting `fact[0] = 1`.** Every answer is `0` (verified).
- **The exponent p − 1.** Then the "inverse" is always 1, and `aabac` prints `120` (verified).
- **Three factors before the remainder.** In the alternative, `ways * i * inv[count]` without the first `% MOD` prints `-679306521` for the alphabet from a to m written twice (verified). The right answer is 951594128. Small words don't show it.
- **Reading with `Scanner` token by token or adding to a `String` in a loop.** One `readLine()` is enough for a million letters. A loop with `s += c` copies the string each time, which is O(n²).

## 12. Pattern recognition

**The pattern:** count arrangements with labels, then divide by the number of labellings that look the same. It works if every result has the same number of labellings.

**Signals in the problem statement:**

- "Different" arrangements of things, and some of them are equal.
- Only the number is asked for, modulo a prime.
- The order of the input doesn't matter, only how often each thing occurs.

**Related problems in this list:**

- [[cses-binomial-coefficients|Binomial Coefficients]]: the special case with two letters, "chosen" and "not chosen".
- [[cses-creating-strings|Creating Strings]]: print all strings of a short word.
- [[nc-permutations-ii|Permutations II]]: the same list with numbers.
- [[cses-distributing-apples|Distributing Apples]]: a counting task that becomes a word with two different signs.
- [[cses-counting-reorders|Counting Reorders]]: the same letters with one more rule.

**Takeaway:** first pretend that everything is different. Then divide by the number of ways you have counted the same thing.

## 13. 60-second revision card

**Key insight:** the answer is n! / (c₁! · c₂! · …), since the c copies of a letter can change places in c! ways without changing the string.

**Invariant:** S · below = n!, also for the remainders modulo p.

**Complexity:** O(n + log p) time, O(n) space.

**Code skeleton:**

```java title="Creating Strings II in one pass"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        long[] fact = new long[s.length() + 1];
        int[] count = new int[26];
        fact[0] = 1;
        for (int i = 1; i <= s.length(); i++) {
            fact[i] = fact[i - 1] * i % MOD;
            count[s.charAt(i - 1) - 'a']++;
        }
        long below = 1;
        for (int c : count) below = below * fact[c] % MOD;
        System.out.println(fact[s.length()] * power(below, MOD - 2) % MOD);
    }

    static long power(long square, long e) {
        long result = 1;
        for (; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

**Main traps:**

- c!, not c.
- No `/` on remainders; the exponent is p − 2.
- `fact[0] = 1`.

**What to say in one breath:** "If all letters were different, there would be n factorial orders. Copies of the same letter can be swapped without changing the string, so I divide by the factorial of each count. Modulo a prime, I multiply all these factorials and use one fast power as the inverse. That's one table of factorials and O(n) time."
