---
problemId: cses-palindrome-queries
title: Palindrome Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2420
difficulty: hard
patterns: [strings, hashing, fenwick-tree, segment-tree, palindrome]
relatedLessons: [a12-fenwick, a12-segment-trees, a2-hashing, a2-prefix-suffix, a2-two-pointers, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a string with n small letters. Its places are numbered 1 to n. Then m operations follow, one after the other:

- `1 k x`: the letter at place k is replaced by x.
- `2 a b`: is the piece from place a to place b a palindrome at this moment? A palindrome reads the same in both directions. Print `YES` or `NO`.

**Example 1** (the CSES example)

```text
Input                 Output
7 5                   YES
aybabtu               NO
2 3 5                 YES
1 3 x
2 3 5
1 5 x
2 3 5
```

The places 3 to 5 hold `bab`, a palindrome. After the first change they hold `xab`, which is none. After the second change they hold `xax`, and this is one again.

**Example 2** (an extra example)

```text
Input                 Output
5 6                   YES
level                 NO
2 1 5                 NO
2 2 3                 YES
1 2 v                 YES
2 1 5
2 2 3
2 3 3
```

`level` is a palindrome, but its places 2 and 3 are `ev`. After the change the string is `lvvel`. The whole string is no palindrome any more, but the places 2 and 3 are `vv` now. A single letter is always a palindrome.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- 1 ≤ k ≤ n and 1 ≤ a ≤ b ≤ n, so no piece is empty.
- All characters of the string are between a and z. The new letter x is one character.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Checking one piece is a warm-up task. The difficulty is that there are many questions about long pieces, and the letters change in between.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Find an input with n = m = 200,000 that makes it as slow as possible.
3. Suppose no letter ever changed. How would you answer a question quickly then?
4. Now allow changes. Which part of your stored data does one change destroy?
5. Test with both examples, with a piece of one letter, and with two changes at the same place.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A piece is a palindrome if reading it to the right gives the same as reading it to the left. Can you turn each of the two readings into one number, so that you compare two numbers and not many letters?

> [!HINT] Hint 2: the kind of tool you need
> Multiply each letter by a power of some base that depends on its place, and add up the results. This is a polynomial hash. As it is a sum over places, one changed letter changes one summand. Which structure keeps sums over ranges while single values change?

> [!HINT] Hint 3: almost the whole plan
> Use two Fenwick trees. In the first one, the letter at place i has the weight B^(i−1), in the second one B^(n−i). For a question, take the sum over a to b from both trees. The two sums contain different extra factors, because the piece doesn't start at the border. Multiply the first sum by B^(n−b) and the second one by B^(a−1). If the piece is a palindrome, the results are equal. Compute modulo a large prime number and choose B at random.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives YES, NO, YES
- [ ] Example 2 works, where the questions are not in the middle of the string
- [ ] Replacing a letter by a smaller one works
- [ ] Changing the same place twice works
- [ ] I can say how many steps each of the two operations needs for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** There are two operations, mixed. A change replaces a letter and stays for all later questions?

**Interviewer:** Yes.

**Me:** And a question is about a contiguous piece, given by both ends, both included. Let me do Example 2 on paper.

```text
place        1   2   3   4   5
             l   e   v   e   l      1..5: l=l, e=e, middle v    YES
                 e   v              2..3: e and v differ        NO

change       l   v   v   e   l      1..5: l=l, v and e differ   NO
                 v   v              2..3: v=v                   YES
                     v              3..3: no pair to compare    YES
```

**Me:** For a question I compare pairs from both ends. A piece of length L has about L/2 pairs. A single letter has none, so the answer is YES.

**Interviewer:** How long can it take?

**Me:** With 200,000 questions about pieces with 200,000 letters, that's 2 · 10^10 pairs if they are all equal. One unequal pair ends the check early, but I can't count on it.

**Interviewer:** What if there were no changes?

**Me:** Then I could prepare something once. For example, Manacher's algorithm gives the longest palindrome around each middle, and a question is one lookup. But let me think about a change. In a string of equal letters, I change the letter in the middle. That destroys the palindromes around about half of all middles. So this preparation isn't stable. I need something in which one letter touches only a few stored values.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m = 4 · 10^10 is too much. Each operation may cost some hundred steps at most. |
| Characters a–z | A letter is a small number, so I can calculate with it. |
| a ≤ b | The piece has at least one letter. |
| Time limit 1 s | Up to 200,000 lines have to be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Changes stay | The data must always describe the current string. |
| Changes and questions come in any mixture | Neither of them may be slow. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The new letter may be equal to the old one | Nothing forbids it. Then nothing changes. |
| There may be no question at all | Then the program prints nothing. |
| A tiny probability of a wrong answer is acceptable | My best solution compares fingerprints. I say this openly and give the probability. |

### Edge cases I will keep in mind

- A string with one letter, before and after a change.
- A piece with an even length, and a piece that touches only one border.
- The same place changed twice, the second time to the same letter.
- A letter that is replaced by a smaller one.
- Only changes and no question.

## 4. Think out loud: from first idea to best solution

> "Comparing letters makes a change cheap and a question expensive. If I store sums from which I can read off a fingerprint of any piece, a question gets cheap. But with plain prefix sums, a change has to correct many of them. That's the same conflict as for range sums with changes. There, a Fenwick tree makes both cheap. So the plan is: write the fingerprint as a sum, and put the sum into a tree."

### Approach 1: Compare the pairs of letters (too slow)

#### What I say out loud

> "I keep the letters in an array. A change writes one letter. For a question, I compare the first with the last letter, then the second with the second to last, and so on."

#### Intuition

It is the definition of a palindrome. Nothing is stored besides the letters, so nothing has to be repaired.

#### Algorithm

1. Read the string into the places 1 to n of an array.
2. For `1 k x`, write x to place k.
3. For `2 a b`, set one pointer to a and one to b. Compare and move both inwards. A difference gives `NO`. If the pointers meet or cross, the answer is `YES`.

#### Why it is correct

The array always holds the current letters. The loop compares each letter with the one that must be equal to it, and it stops with `NO` only at a real difference.

#### Dry run

Example 1.

| Operation | What happens | Answer |
|---|---|---|
| `2 3 5` | places 3 and 5: `b`, `b` | YES |
| `1 3 x` | place 3 becomes `x`: `ayxabtu` |  |
| `2 3 5` | places 3 and 5: `x`, `b` | NO |
| `1 5 x` | place 5 becomes `x`: `ayxaxtu` |  |
| `2 3 5` | places 3 and 5: `x`, `x` | YES |

The letter in the middle, place 4, is never compared. It is its own partner.

#### Java code

```java title="Approach 1: compare the pairs of letters (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), m = Integer.parseInt(line.nextToken());
        char[] s = (" " + in.readLine().trim()).toCharArray();      // places 1..n

        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            line = new StringTokenizer(in.readLine());
            boolean change = line.nextToken().equals("1");
            int a = Integer.parseInt(line.nextToken());
            if (change) {
                s[a] = line.nextToken().charAt(0);
            } else {
                int b = Integer.parseInt(line.nextToken());
                out.append(isPalindrome(s, a, b) ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** Compares the outermost pair, then the next one inside, until the middle is reached. */
    static boolean isPalindrome(char[] s, int left, int right) {
        while (left < right) {
            if (s[left++] != s[right--]) return false;
        }
        return true;
    }
}
```

Reading with `BufferedReader` and `StringTokenizer` is much faster than with a `Scanner`. All answers go into one `StringBuilder`.

#### Time complexity

**O(n · m)** in the worst case. A change is O(1). A question compares up to (b − a + 1)/2 pairs. For 200,000 questions about nearly the whole string with equal letters, that is about 2 · 10^10 comparisons. My laptop needed about 24 seconds for such an input (measured once, JDK 17). The limit is 1 second.

#### Space complexity

**O(n)** for the letters. The printed answers need O(m), here and in all other approaches.

#### The bridge to the next approach

> "Each long question reads the same letters again. I want to replace 'compare many pairs' by 'compare two numbers': one number for the piece read to the right, one for the piece read to the left. If I can compute such a number from prefix sums, a question costs a few steps."

### Approach 2: Two fingerprints from prefix sums, repaired after each change (too slow)

#### What I say out loud

> "I give each place a weight, a power of a base B. The first sum uses weights that grow to the right, the second one uses weights that grow to the left. From prefix sums I get both numbers for any piece. I multiply each by a correction, so that the position of the piece in the string doesn't matter. Then I compare."

#### Intuition

**Numbers for text.** Take a = 1, b = 2, …, z = 26 and the base 100. Then every letter fills two digits of a decimal number. The page [[cses-string-matching|String Matching]] introduces this idea, a **polynomial hash**, from the beginning. Here is Example 2 after the change, `lvvel`, with the piece 2 to 3:

```text
place                   1     2     3     4     5
letter                  l     v     v     e     l
value                  12    22    22     5    12

"up" weight         100^0 100^1 100^2 100^3 100^4
"down" weight       100^4 100^3 100^2 100^1 100^0

up,   places 2..3   22 * 100^1 + 22 * 100^2  =     22 22 00
down, places 2..3   22 * 100^3 + 22 * 100^2  =  22 22 00 00
```

In both numbers I can read the letters `22 22`. In the up sum, the last letter of the piece has the largest weight, so the number shows the piece from right to left. The down sum shows it from left to right. That is what I need: if both show the same digits, the piece is a palindrome.

But the zeros at the end differ. The up sum has one empty slot, for the place in front of the piece. The down sum has two, for the places behind it.

**The correction.** In general, the up sum has a − 1 empty slots and the down sum has n − b. So I multiply the up sum by B^(n − b) and the down sum by B^(a − 1). Now both have (a − 1) + (n − b) empty slots:

```text
up   * 100^2   =  22 22 00 | 00 00
down * 100^1   =  22 22 00 00 | 00          both: 2222000000
```

Notice that no division is needed.

**Keeping the numbers small.** With 200,000 letters these numbers would be gigantic. So I store only the rest modulo a prime number p = 2^61 − 1, and I choose B at random. Equal numbers have equal rests. Different numbers can have equal rests too, but this is very unlikely, as the proof below shows.

#### Algorithm

1. Compute the powers of B. Compute the prefix sums `up` and `down`.
2. For `1 k x`: the letter grows by `step = x - s[k]`. Add `step * B^(k-1)` to all `up[i]` with i ≥ k, and `step * B^(n-k)` to all `down[i]` with i ≥ k.
3. For `2 a b`: compute the sums over a to b as differences of prefix sums. Multiply them by the corrections and compare.

#### Why it is correct

Let L be the number of letters in the piece, and let me number its letters with j = 0, 1, …, L − 1.

- The up sum is B^(a−1) times Σ s[a + j] · B^j. After the correction, the factor is B^(a−1+n−b).
- The down sum is B^(n−b) times Σ s[b − j] · B^j. After the correction, the factor is the same.

So I compare Σ s[a + j] · B^j with Σ s[b − j] · B^j. That is the piece read from the left against the piece read from the right.

- **If the piece is a palindrome,** the letters agree for each j. The results are equal, always. So the answer `NO` is never wrong.
- **If it is not,** the difference of the two sums is a polynomial in B with at least one coefficient that is not 0, and its degree is less than L. Modulo a prime, it has fewer than L zeros. A wrong `YES` needs B to be one of these. My B is one of 2^60 random values. So the probability for one question is less than 200,000 / 2^60, and for 200,000 questions it stays below 1 in 20 million.

This calculation assumes a truly random B. `java.util.Random` only comes close to that. It also assumes that the input was fixed before B was chosen.

#### Dry run

Example 1, with the small base 100 and a = 1, …, z = 26, so that the digits can be read. The program itself uses a random base and the character codes.

At the start, `up[2]` = 2501 (`y`, `a`) and `up[5]` = 201022501 (`b`, `a`, `b`, `y`, `a`).

| Question | up sum times B^(n−b) | down sum times B^(a−1) | Result up | Result down | Answer |
|---|---|---|---|---|---|
| `2 3 5` | 201020000 times 10000 | 201020000 times 10000 | 2010200000000 | 2010200000000 | YES |
| `2 3 5` | 201240000 times 10000 | 2401020000 times 10000 | 2012400000000 | 24010200000000 | NO |
| `2 3 5` | 2401240000 times 10000 | 2401240000 times 10000 | 24012400000000 | 24012400000000 | YES |

Between the first and the second question, `b` (2) became `x` (24). So `step` is 22. The change `1 3 x` corrected the entries 3 to 7 in both arrays, ten numbers for one letter. The second question compares the digits 02 01 24 with 24 01 02.

#### Java code

```java title="Approach 2: prefix sums of two fingerprints (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = (1L << 61) - 1;                 // a prime number

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), m = Integer.parseInt(line.nextToken());
        char[] s = (" " + in.readLine().trim()).toCharArray();      // places 1..n
        long base = 1000 + (new Random().nextLong() >>> 4); // random, so that no input can be prepared against it
        long[] power = new long[n + 1];
        power[0] = 1;
        for (int i = 1; i <= n; i++) power[i] = multiply(power[i - 1], base);

        long[] up = new long[n + 1], down = new long[n + 1];    // sums over the places 1..i
        for (int i = 1; i <= n; i++) {
            up[i] = reduce(up[i - 1] + multiply(s[i], power[i - 1]));
            down[i] = reduce(down[i - 1] + multiply(s[i], power[n - i]));
        }

        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            line = new StringTokenizer(in.readLine());
            boolean change = line.nextToken().equals("1");
            int a = Integer.parseInt(line.nextToken());
            if (change) {
                char x = line.nextToken().charAt(0);
                int step = x - s[a];                        // the new letter minus the old one, maybe negative
                s[a] = x;
                repair(up, a, step, power[a - 1]);
                repair(down, a, step, power[n - a]);
            } else {
                int b = Integer.parseInt(line.nextToken());
                long left = multiply(reduce(up[b] + MOD - up[a - 1]), power[n - b]);
                long right = multiply(reduce(down[b] + MOD - down[a - 1]), power[a - 1]);
                out.append(left == right ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** The letter at this place has grown by step: correct every sum that contains it. */
    static void repair(long[] sum, int place, int step, long weight) {
        long change = multiply(step < 0 ? step + MOD : step, weight);
        for (int i = place; i < sum.length; i++) sum[i] = reduce(sum[i] + change);
    }

    /** a * b modulo 2^61 - 1. The factors are cut into a high part and the 31 lowest bits, so nothing overflows. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

`multiply` avoids an overflow: the product of two numbers with 61 bits doesn't fit into a `long`. It splits both factors into a high and a low part, multiplies the parts, and uses that 2^61 leaves the rest 1.

#### Time complexity

**O(n · m)** in the worst case. A question is O(1). A change at place 1 corrects all n entries in both arrays. 200,000 such changes are 8 · 10^10 additions. If the string rarely changes, this approach is very good.

#### Space complexity

**O(n)**: the powers and two arrays of `long`, together 4.8 MB for n = 200,000.

#### The bridge to the next approach

> "Now the question is cheap and the change is expensive. The reason is that one letter is part of up to n prefix sums. But what I store are only sums, and a change adds a number at one place. So this is the problem 'range sums with single changes'. Blocks of √n places would bring a question down to several hundred steps. A Fenwick tree does both operations in about 18 steps."

### Approach 3: Two Fenwick trees with fingerprints (recommended)

#### What I say out loud

> "The formula for a question stays exactly the same. I only change where the sums come from. One Fenwick tree holds the letters with growing weights, the other one with falling weights. A change adds the difference, times the weight, to both trees."

#### Intuition

A [[a12-fenwick|Fenwick tree]] is an array in which cell i holds the sum of a block that ends at place i. The length of the block is the lowest 1 bit of i, in Java `i & -i`. A prefix sum adds up a few blocks and goes left with `i -= i & -i`. A change corrects all blocks that contain the place and goes right with `i += i & -i`. The page [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds and proves this step by step.

The blocks for n = 7:

```text
place     1    2    3    4    5    6    7
cell 1   [a]
cell 2   [a    y]
cell 3             [b]
cell 4   [a    y    b    a]
cell 5                       [b]
cell 6                       [b    t]
cell 7                                 [u]
```

Notice that place 3 is only in the cells 3 and 4. So the change `1 3 x` corrects two cells per tree, where the prefix sums needed five.

Here is the whole way of the first question of Example 1, `2 3 5`:

```mermaid title="Question 2 3 5 on aybabtu, with base 100 and a = 1, b = 2"
flowchart LR
    A["up, places 1–5: cells 5 and 4 = 201022501"] --> C["up, 3–5 = 201020000"]
    B["up, places 1–2: cell 2 = 2501"] --> C
    C -->|"times 100^2"| X["2010200000000"]
    D["down, places 1–5: cells 5 and 4 = 1250201020000"] --> F["down, 3–5 = 201020000"]
    E["down, places 1–2: cell 2 = 1250000000000"] --> F
    F -->|"times 100^2"| Y["2010200000000"]
    X --> Z{"equal?"}
    Y --> Z
    Z --> J["YES"]
```

Notice that both sides do the same work, only with different weights.

#### Algorithm

1. Compute the powers of B.
2. Build both trees: put `s[i] * B^(i-1)` into `up` and `s[i] * B^(n-i)` into `down`. Pass each finished cell on to the next larger block.
3. For `1 k x`: `step = x - s[k]`, store x, and add `step * weight` to both trees at place k.
4. For `2 a b`: take the sum over a to b from both trees. Compare `up sum * B^(n-b)` with `down sum * B^(a-1)`.

#### Why it is correct

**Invariant:** before each operation, `up` holds the values s[i] · B^(i−1) of the current string as a Fenwick tree modulo p, and `down` the values s[i] · B^(n−i).

It is true after building. A change replaces the letter at one place, so in each tree one value grows by `step` times the weight. That is what `add` does. All calculations are sums and products, so I may take the rest at any time.

So the trees deliver the same sums as the arrays in Approach 2, and the proof from there carries over: `NO` is always right, and `YES` is wrong only with a very small probability.

**The 30-second version to say to the interviewer:**

> "I treat the piece as a number in base B, once read to the right and once to the left. Both numbers are weighted sums over places, so two Fenwick trees can keep them while letters change. The piece starts somewhere in the middle, so each sum has an extra power of B, and I even that out by multiplying. A palindrome always gives equal numbers. A non-palindrome gives equal numbers only if my random base hits one of fewer than L bad values out of 2^60. Each operation takes O(log n)."

#### Dry run

Example 1, again with base 100 and a = 1. After building, the cells 1 to 7 are:

```text
cell      up                      down
1         1                       1000000000000
2         2501                    1250000000000
3         20000                   200000000
4         1022501                 1250201000000
5         200000000               20000
6         200200000000            22000
7         21000000000000          21
```

The changes:

- `1 3 x`: `step` = 24 − 2 = 22. In `up`, the cells 3 and 4 become 240000 and 1242501. In `down`, they become 2400000000 and 1252401000000.
- `1 5 x`: `step` = 22. In `up`, the cells 5 and 6 become 2400000000 and 202400000000. In `down`, they become 240000 and 242000.

The questions:

| Question | up sum: places 1..b minus 1..a−1 | down sum | Corrections | Results up, down | Answer |
|---|---|---|---|---|---|
| `2 3 5` | 201022501 − 2501 = 201020000 | 1250201020000 − 1250000000000 = 201020000 | 10000, 10000 | 2010200000000, 2010200000000 | YES |
| `2 3 5` | 201242501 − 2501 = 201240000 | 1252401020000 − 1250000000000 = 2401020000 | 10000, 10000 | 2012400000000, 24010200000000 | NO |
| `2 3 5` | 2401242501 − 2501 = 2401240000 | 1252401240000 − 1250000000000 = 2401240000 | 10000, 10000 | 24012400000000, 24012400000000 | YES |

Here a − 1 and n − b are both 2, so the corrections are equal. That is a special case. In Example 2, the piece 2 to 3 is not in the middle of the string:

| Question | up sum | down sum | Corrections | Results up, down | Answer |
|---|---|---|---|---|---|
| `2 1 5` | 1205220512 − 0 = 1205220512 | 1205220512 − 0 = 1205220512 | 1, 1 | 1205220512, 1205220512 | YES |
| `2 2 3` | 220512 − 12 = 220500 | 1205220000 − 1200000000 = 5220000 | 10000, 100 | 2205000000, 522000000 | NO |
| `2 1 5` | 1205222212 − 0 = 1205222212 | 1222220512 − 0 = 1222220512 | 1, 1 | 1205222212, 1222220512 | NO |
| `2 2 3` | 222212 − 12 = 222200 | 1222220000 − 1200000000 = 22220000 | 10000, 100 | 2222000000, 2222000000 | YES |
| `2 3 3` | 222212 − 2212 = 220000 | 1222220000 − 1222000000 = 220000 | 10000, 10000 | 2200000000, 2200000000 | YES |

Look at the fourth row. The sums 222200 and 22220000 are different, although the piece is `vv`. Only after the corrections 100² and 100¹ are they equal.

#### Java code

```java title="Approach 3: two Fenwick trees with fingerprints (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = (1L << 61) - 1;                 // a prime number

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), m = Integer.parseInt(line.nextToken());
        char[] s = (" " + in.readLine().trim()).toCharArray();      // places 1..n
        long base = 1000 + (new Random().nextLong() >>> 4); // random, so that no input can be prepared against it
        long[] power = new long[n + 1];
        power[0] = 1;
        for (int i = 1; i <= n; i++) power[i] = multiply(power[i - 1], base);

        long[] up = new long[n + 1], down = new long[n + 1];    // two Fenwick trees
        for (int i = 1; i <= n; i++) {
            up[i] = reduce(up[i] + multiply(s[i], power[i - 1]));
            down[i] = reduce(down[i] + multiply(s[i], power[n - i]));
            int next = i + (i & -i);                        // the next larger block that contains block i
            if (next <= n) {
                up[next] = reduce(up[next] + up[i]);
                down[next] = reduce(down[next] + down[i]);
            }
        }

        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            line = new StringTokenizer(in.readLine());
            boolean change = line.nextToken().equals("1");
            int a = Integer.parseInt(line.nextToken());
            if (change) {
                char x = line.nextToken().charAt(0);
                int step = x - s[a];                        // the new letter minus the old one, maybe negative
                s[a] = x;
                add(up, a, step, power[a - 1]);
                add(down, a, step, power[n - a]);
            } else {
                int b = Integer.parseInt(line.nextToken());
                long left = multiply(range(up, a, b), power[n - b]);
                long right = multiply(range(down, a, b), power[a - 1]);
                out.append(left == right ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** The letter at this place has grown by step: correct every block that contains the place. */
    static void add(long[] tree, int place, int step, long weight) {
        long change = multiply(step < 0 ? step + MOD : step, weight);
        for (int i = place; i < tree.length; i += i & -i) tree[i] = reduce(tree[i] + change);
    }

    /** The sum over the places a..b, modulo 2^61 - 1. */
    static long range(long[] tree, int a, int b) {
        return reduce(prefix(tree, b) + MOD - prefix(tree, a - 1));
    }

    static long prefix(long[] tree, int place) {
        long sum = 0;
        for (int i = place; i > 0; i -= i & -i) sum = reduce(sum + tree[i]);
        return sum;
    }

    /** a * b modulo 2^61 - 1. The factors are cut into a high part and the 31 lowest bits, so nothing overflows. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

#### Time complexity

**O((n + m) log n)**, more exactly O(n) for building and O(log n) per operation.

- A question computes four prefix sums, each with at most 17 cells for n ≤ 200,000. That is at most 68 additions and two corrections.
- A change corrects at most 18 cells per tree, so 36 in total.

All operations together need fewer than 200,000 · 68 = 1.4 · 10^7 additions modulo p. On my laptop (JDK 17), the whole program took between 0.1 and 0.2 seconds for the largest inputs I built. These are times from one laptop.

#### Space complexity

**O(n)**: the powers and two trees, three `long` arrays with n + 1 entries, about 4.8 MB.

#### The bridge to the next approach

> "This is the solution I'd hand in. The correction with the powers is the part that needs care. It is there because the weights belong to places in the whole string. If each block of the tree had its own fingerprint, starting at its own first letter, no correction would be needed. Then I'd have to join blocks of different lengths. That's what a segment tree can do."

### Alternative: Segment tree with a fingerprint per block

#### What I say out loud

> "Each node covers a block and stores two numbers: the block read to the right and read to the left. A parent joins its two children: shift one number by the length of the other block, and add. For a question I collect the blocks from left to right in the same way."

#### Intuition

Reading to the right, the letters come first left block, then right block. In base 100: `ba` is 02 01 and `b` is 02. Together `bab` is 02 01 02, so the left number is shifted by one slot. Reading to the left, it is the other way round. The right block comes first.

```text
blocks              b a      b            joined  b a b
read to the right   02 01    02           0201 * 100 + 02    =  02 01 02
read to the left    01 02    02           02 * 100^2 + 0102  =  02 01 02
```

Notice that the shift is always the length of the block that comes later in the reading. This is a [[a12-segment-trees|segment tree]] with a join in which the order matters. [[cses-subarray-sum-queries|Subarray Sum Queries]] has another example of such a join.

The question `2 3 5` uses two blocks of the tree:

```mermaid title="The part of the tree over aybabtu that the question 3..5 visits"
flowchart TD
    N1["node 1: places 1–8"] --> N2["node 2: places 1–4"]
    N1 --> N3["node 3: places 5–8"]
    N2 --> N4["node 4: 1–2, outside"]
    N2 --> N5["node 5: 3–4 = ba, taken"]
    N3 --> N6["node 6: places 5–6"]
    N3 --> N7["node 7: 7–8, outside"]
    N6 --> N12["node 12: 5 = b, taken"]
    N6 --> N13["node 13: 6, outside"]
```

Notice that the two blocks are taken from left to right. Their order must be kept.

#### Algorithm

1. The number of leaves is the smallest power of two that is at least n. Unused leaves are 0.
2. A leaf stores its letter in both arrays. An inner node joins its children.
3. For a change, write the letter into the leaf and join again all nodes above it.
4. For a question, start with an empty text. Go down the tree from the left to the right. Append each block that lies completely inside a..b. Compare the two numbers at the end.

#### Why it is correct

By the rule for joining, each node holds the fingerprints of its own block in both directions, for the current letters. The blocks that are taken lie next to each other and cover a..b exactly. They are appended from left to right. So the two collected numbers are the fingerprints of the whole piece, read to the right and to the left. The rest of the proof is the same as before.

The unused leaves behind place n never matter, because no question contains them.

#### Dry run

Example 1, with base 100 and a = 1.

| Question | Blocks taken | Read to the right | Read to the left | Answer |
|---|---|---|---|---|
| `2 3 5` | 5 (3–4), 12 (5) | 20102 | 20102 | YES |
| `2 3 5` | 5 (3–4), 12 (5) | 240102 | 20124 | NO |
| `2 3 5` | 5 (3–4), 12 (5) | 240124 | 240124 | YES |

The change `1 3 x` writes 24 into leaf 10 and joins the nodes 5, 2 and 1 again. The change `1 5 x` writes into leaf 12 and joins the nodes 6, 3 and 1.

#### Java code

```java title="Alternative: segment tree with a fingerprint per block"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = (1L << 61) - 1;                 // a prime number
    static long[] power, right, left;                       // per node: fingerprint read to the right and to the left
    static long readRight, readLeft;                        // the same for the part of the question collected so far
    static int length;                                      // the number of letters collected so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), m = Integer.parseInt(line.nextToken());
        String s = in.readLine().trim();
        long base = 1000 + (new Random().nextLong() >>> 4);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // a power of two, so that all levels are full
        power = new long[leaves + 1];
        power[0] = 1;
        for (int i = 1; i <= leaves; i++) power[i] = multiply(power[i - 1], base);
        right = new long[2 * leaves];
        left = new long[2 * leaves];
        for (int i = 0; i < n; i++) right[leaves + i] = left[leaves + i] = s.charAt(i);
        for (int v = leaves - 1, size = 1; v >= 1; v--) {
            join(v, size);                                  // size = letters in each of the two children
            if ((v & (v - 1)) == 0) size *= 2;              // v was the first node of its level
        }

        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            line = new StringTokenizer(in.readLine());
            boolean change = line.nextToken().equals("1");
            int a = Integer.parseInt(line.nextToken());
            if (change) {
                int v = leaves + a - 1;                     // the leaf of place a
                right[v] = left[v] = line.nextToken().charAt(0);
                for (int size = 1; v > 1; size *= 2) join(v /= 2, size);
            } else {
                int b = Integer.parseInt(line.nextToken());
                readRight = readLeft = length = 0;
                collect(1, 1, leaves, a, b);
                out.append(readRight == readLeft ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** Computes node v from its two children, which cover size letters each. */
    static void join(int v, int size) {
        right[v] = reduce(multiply(right[2 * v], power[size]) + right[2 * v + 1]);
        left[v] = reduce(multiply(left[2 * v + 1], power[size]) + left[2 * v]);
    }

    /** Node v covers the places from..to. Appends its part inside a..b to the collected letters. */
    static void collect(int v, int from, int to, int a, int b) {
        if (b < from || to < a) return;                     // completely outside
        if (a <= from && to <= b) {                         // completely inside
            int size = to - from + 1;
            readRight = reduce(multiply(readRight, power[size]) + right[v]);
            readLeft = reduce(multiply(left[v], power[length]) + readLeft);
            length += size;
            return;
        }
        int middle = (from + to) / 2;
        collect(2 * v, from, middle, a, b);                 // from left to right, because the order matters
        collect(2 * v + 1, middle + 1, to, a, b);
    }

    /** a * b modulo 2^61 - 1. The factors are cut into a high part and the 31 lowest bits, so nothing overflows. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

The recursion in `collect` goes down one level per call. For n = 200,000 there are 262,144 leaves, so it is at most 19 calls deep.

#### Time complexity

**O(n + m log n)**. A change joins at most 18 nodes. A question takes at most two blocks per level.

#### Space complexity

**O(n)**: two arrays with 524,288 `long` values and the powers, about 10.5 MB for n = 200,000.

## 5. Comparison table

n = length of the string, m = number of operations. The printed answers are not counted as space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare the pairs | O(n + m + compared pairs) | O(n · m) | O(n) |
| 2. Prefix sums of fingerprints | O(n + m + corrected entries) | O(n · m) | O(n) |
| 3. Two Fenwick trees | O(n + m log n) | O(n + m log n) | O(n) |
| Alternative: segment tree | O(n + m log n) | O(n + m log n) | O(n) |

The random base doesn't influence the times. It only decides whether a wrong `YES` can happen.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare the pairs | Always right, very short | 2 · 10^10 comparisons for equal letters | If pieces are short, or most pieces differ early |
| 2. Prefix sums of fingerprints | A question costs a few steps | A change can cost 2n additions | If the string never or rarely changes |
| 3. Two Fenwick trees | Short loops, little memory | Needs the correction with powers; tiny risk of a wrong `YES` | The answer in an interview |
| Alternative: segment tree | No correction; can be extended, for example to write one letter to a whole range | More code, twice the memory | If more operations are planned |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the fingerprint with the base 100 on a small piece. The rest is a known tool.

**Is it optimal?** The input has O(n + m) characters, and a correct program has to read essentially all of it in the worst case. The program adds a factor of log n per operation. With at most 68 small additions per question, there is nothing worth gaining here.

**When another one is better in practice:** if there are no changes at all, Manacher's algorithm answers every question exactly in O(1). [[cses-longest-palindrome|Longest Palindrome]] explains it. If you expect more kinds of operations later, take the segment tree.

**Where to stop:** after Approach 3, and after you have said how likely an error is.

## 7. Interview script: code it and test it

### What I say while coding

> "First the arithmetic. p is 2^61 − 1. `reduce` brings a value below 2^63 back into the range 0 to p − 1. `multiply` splits the factors. I write these two functions once and then don't think about them any more."

> "The weights: `power[i - 1]` for up and `power[n - i]` for down. At place 1, up has the weight 1. At place n, down has the weight 1."

> "The step can be negative, for example from z to a. I add p before I multiply."

> "I must store the new letter in `s`, because the next change at this place needs the current letter."

> "For the sum over a range I subtract two prefix sums. The result can be negative, so I add p here as well."

> "The correction: up gets the number of places behind the piece, `power[n - b]`. Down gets the number of places in front of it, `power[a - 1]`."

### Testing out loud

I use the base 100 and a = 1 again, so that I can check the digits.

**A normal case, Example 2:** the question 1 to 5 needs no correction, since both powers are 1. Both sums are 1205220512, so `YES`. For 2 to 3, the results are 2205000000 and 522000000, so `NO`. After the change, `step` is 22 − 5 = 17. The whole string gives 1205222212 and 1222220512, so `NO`. The piece 2 to 3 gives 2222000000 twice, so `YES`. Place 3 alone gives 2200000000 twice, so `YES`. Correct.

**One letter, `a` with `2 1 1`, `1 1 z`, `2 1 1`:** both trees hold 1, and after the change 26. The two results are always the same number. It prints `YES` twice. Correct.

**Even length and one border, `abba` with 1 to 4, 2 to 3, 1 to 3:** the first two give 1020201 twice and 2020000 twice, so `YES`. For `abb` the results are 2020100 and 1020200, so `NO`. Correct.

**The same place twice, `abca` with `2 1 4`, `1 3 b`, `1 3 b`, `2 1 4`:** the results 1030201 and 1020301 differ, so `NO`. The first change has the step −1, the second one 0, because `s` was updated. Then both are 1020201, so `YES`. Correct.

**A smaller letter, `zaz` with `1 1 a`, `2 1 3`, `1 3 a`, `2 1 3`:** the step is −25 both times. After the first change, the results are 260101 and 10126, so `NO`. After the second one, both are 10101, so `YES`. Correct.

**Only a change, `abc` with `1 2 x`:** the trees change, and nothing is printed. Correct.

**Official tests:** the site stores 5 of the 14 official CSES tests, all with n = m = 100. All programs on this page pass them. As they are small, I also compared the programs with a direct check on all strings with up to 7 letters over `ab`, on random strings, and with n = m = 200,000. For the large inputs I used strings of equal letters with a few broken pairs, where the right answers are known from the construction.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Changes stay, both ends included, mixture |
| Direct check | 2 min | 2 · 10^10 pairs in the worst case |
| Fingerprint idea | 9 min | Two readings, digits in base 100, the correction |
| Changes | 4 min | One letter is one summand, Fenwick tree |
| Code | 12 min | Arithmetic, trees, operations |
| Test | 5 min | A piece that is not in the middle, a negative step |
| Challenges and follow-ups | 8 min | Error probability, overflow, exact methods |
| Reserve | 2 min | |

**Where the time should go:** into the correction with the two powers. Draw a piece that is close to the left border, and count the empty slots on both sides.

**If you get stuck:**

1. First solve the version without changes. Prefix sums of fingerprints are already a good partial solution.
2. If the correction confuses you, use the segment tree. There each block starts at its own first letter.
3. If you forget the splitting in `multiply`, use a prime number near 10^9 and tell the interviewer that the risk is larger. Two such primes together make it small again.

## 9. Interviewer challenges

### About errors

#### Can your program print a wrong answer? Which one?

**What they are testing:** whether you know that equal fingerprints don't prove equal texts.

**How to reason:** look at the two directions separately. Then estimate the probability.

**What I say:** "`NO` is always right, because a palindrome gives equal numbers for every base. `YES` can be wrong if the base is a zero of the difference polynomial. There are fewer than L such values, and I choose from 2^60. For a whole input with 200,000 questions, the risk is below 1 in 20 million. If this isn't acceptable, I can use two independent bases, which multiplies the two small probabilities for each question."

**Nuance:** this holds for an input that doesn't depend on my base. If someone could see the base and then write the input, they could build a bad case.

#### Why don't you let `long` overflow? That is a modulus of 2^64 for free.

**What they are testing:** whether you know a famous trap.

**How to reason:** the proof needs a prime modulus. Is there a real counterexample without one?

**What I say:** "The proof with the number of zeros works only for a prime number. For 2^64 there is a string that breaks it for every odd base: the Thue–Morse string `abbabaab…`. Letter i is `a` if i has an even number of 1 bits, otherwise `b`. I tried it with the first 2,048 letters. They are not a palindrome, because the first letter is `a` and the last one is `b`. The version with overflow says `YES`."

**Nuance:** a random odd base doesn't help, since each one fails. An even base is even worse: its 64th power is a multiple of 2^64, so all later weights are 0 and most letters of a long piece are ignored. The weakness lies in the modulus.

### About the design

#### Why can you add the fingerprints in a Fenwick tree at all? It is made for sums.

**What they are testing:** whether you see which property the tree needs.

**How to reason:** a Fenwick tree needs an operation that can be undone, so that a range is the difference of two prefixes.

**What I say:** "The fingerprint is a sum: letter times weight, over all places. The weight depends only on the place, not on the question. So a change is one addition, and a range is a difference. The price is that the weights don't fit the start of the piece, and the correction repairs that."

**Nuance:** the usual formula for hashing, 'times B plus the next letter', is not a sum in this sense. For it, the segment tree is the natural structure.

#### Could you repair Manacher's result after each change?

**What they are testing:** whether you check how far a change reaches.

**How to reason:** find an input in which one letter influences many stored values.

**What I say:** "In a string of equal letters, about half of all middles have a palindrome that contains the letter in the centre. If I change this letter, all of them get a new radius. If I change it back, they all change again. So a repair can cost O(n) steps every time."

**Nuance:** for a string without changes, Manacher is better than hashing: exact, and O(1) per question.

## 10. Follow-up questions the interviewer might ask

**"There are no changes. Can you be exact?"**
Yes, with Manacher's radii. A piece is a palindrome if the radius of its middle is large enough. O(n) preparation, O(1) per question, O(n) space. See [[cses-longest-palindrome|Longest Palindrome]].

**"Find the longest palindrome around a given middle, while letters change."**
Use a binary search on the length and check each length with the two trees. O(log² n) per question, O(n) space.

**"Are the pieces a..b and c..d equal?"**
One tree is enough. Compare the two up sums after giving both the same number of empty slots. O(log n) per question, O(n) space.

**"A change writes the same letter to a whole range."**
Take the segment tree with a pending letter per node, as in [[cses-range-updates-and-sums|Range Updates and Sums]]. A block with L equal letters x has the fingerprint x · (B^0 + … + B^(L−1)), so prepare these sums. O(log n) per operation, O(n) space.

**"Letters can be inserted and deleted."**
Places shift, so fixed weights don't work any more. A treap whose nodes store both fingerprints can do it in O(log n) expected time per operation and O(n) space. [[cses-cut-and-paste|Cut and Paste]] introduces the treap.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting letters instead of reading them in order.** A sum without weights is the same in both directions. With B = 1, Example 1 gives `YES YES YES` (verified).
- **Expecting the direct check to stop early.** For equal letters it never stops before the middle.
- **Recomputing everything after a change.** This is correct, but a change then costs O(n).
- **Saying that equal hash values prove a palindrome.** They make it very likely. Say how likely.

### Implementation mistakes

> [!MISTAKE] Comparing the two sums without the correction
> Example 1 still gives YES, NO, YES, because the piece 3 to 5 lies exactly in the middle of the 7 letters. For `aab` with `2 1 2`, the program prints `NO` instead of `YES` (verified). Test a piece that touches only one border.

- **Swapping the two corrections.** With `power[a - 1]` for up and `power[n - b]` for down, `aab` with `2 1 2` gives `NO` as well (verified). Example 1 doesn't show it.
- **Not storing the new letter.** Then the second change at a place uses an old letter. `abca` with `2 1 4`, `1 3 b`, `1 3 b`, `2 1 4` ends with `NO` instead of `YES` (verified).
- **Passing a negative step to `multiply`.** The function expects numbers from 0 to p − 1. The same input `abca` ends with `NO` instead of `YES` (verified).
- **Correcting only one of the two trees.** Example 1 then gives `YES NO NO` (verified).
- **Using `prefix(a)` instead of `prefix(a - 1)`.** Example 1 gives `NO NO NO` (verified).
- **In the segment tree: collecting the right part first.** Example 1 gives `NO NO NO` (verified). The order of the blocks matters.

## 12. Pattern recognition

**The pattern:** write a property of a text as a comparison of two weighted sums. Then every structure for range sums with changes can be used for texts.

**Signals in the problem statement:**

- Questions about equal pieces or palindromes, mixed with changes of single letters.
- n and m are around 10^5, so an operation may cost O(log n) but not O(n).
- Only yes or no is asked, not the place of the first difference.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree for sums, which is the base of this solution.
- [[cses-string-matching|String Matching]]: polynomial hashing from the beginning.
- [[cses-longest-palindrome|Longest Palindrome]]: a fixed string, solved exactly in linear time.
- [[cses-all-palindromes|All Palindromes]]: the longest palindrome for each end.
- [[nc-valid-palindrome|Valid Palindrome]]: the direct check with two pointers.
- [[cses-subarray-sum-queries|Subarray Sum Queries]]: a segment tree in which the order of joining matters.

**Takeaway:** if a check over a whole range is too slow, look for a number that is a sum over the places and decides the same question.

## 13. 60-second revision card

**Key insight:** a piece is a palindrome if its fingerprint read to the right equals its fingerprint read to the left. Both are weighted sums over places, so Fenwick trees keep them up to date.

**Invariant:** `up` holds s[i] · B^(i−1) and `down` holds s[i] · B^(n−i) for the current letters, modulo 2^61 − 1.

**Complexity:** O(n) or O(n log n) to build, O(log n) per operation, O(n) space. A wrong `YES` has a probability of less than L / 2^60 per question.

**Code skeleton:**

```java title="Palindrome Queries with two Fenwick trees"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = (1L << 61) - 1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken()), m = Integer.parseInt(line.nextToken());
        char[] s = (" " + in.readLine().trim()).toCharArray();
        long base = 1000 + (new Random().nextLong() >>> 4);
        long[] power = new long[n + 1];
        power[0] = 1;
        for (int i = 1; i <= n; i++) power[i] = multiply(power[i - 1], base);

        long[] up = new long[n + 1], down = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            add(up, i, multiply(s[i], power[i - 1]));
            add(down, i, multiply(s[i], power[n - i]));
        }
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            line = new StringTokenizer(in.readLine());
            boolean change = line.nextToken().equals("1");
            int a = Integer.parseInt(line.nextToken());
            if (change) {
                char x = line.nextToken().charAt(0);
                long step = reduce(x - s[a] + MOD);
                s[a] = x;
                add(up, a, multiply(step, power[a - 1]));
                add(down, a, multiply(step, power[n - a]));
            } else {
                int b = Integer.parseInt(line.nextToken());
                long left = multiply(range(up, a, b), power[n - b]);
                long right = multiply(range(down, a, b), power[a - 1]);
                out.append(left == right ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    static void add(long[] tree, int i, long change) {
        for (; i < tree.length; i += i & -i) tree[i] = reduce(tree[i] + change);
    }

    static long range(long[] tree, int a, int b) {
        return reduce(prefix(tree, b) + MOD - prefix(tree, a - 1));
    }

    static long prefix(long[] tree, int i) {
        long sum = 0;
        for (; i > 0; i -= i & -i) sum = reduce(sum + tree[i]);
        return sum;
    }

    /** a * b modulo 2^61 - 1. */
    static long multiply(long a, long b) {
        long aHigh = a >>> 31, aLow = a & ((1L << 31) - 1);
        long bHigh = b >>> 31, bLow = b & ((1L << 31) - 1);
        long middle = aLow * bHigh + aHigh * bLow;
        return reduce(2 * aHigh * bHigh + (middle >>> 30) + ((middle & ((1L << 30) - 1)) << 31) + aLow * bLow);
    }

    /** x modulo 2^61 - 1, for 0 <= x < 2^63. */
    static long reduce(long x) {
        x = (x >>> 61) + (x & MOD);                         // 2^61 leaves the rest 1
        return x >= MOD ? x - MOD : x;
    }
}
```

**Main traps:**

- Up is corrected with `power[n - b]`, down with `power[a - 1]`.
- Add the modulus before working with a negative difference.
- Store the new letter after each change.
- No overflow as a modulus: 2^64 can be broken.

**What to say in one breath:** "I read the piece as a number in a random base, once in each direction, modulo a large prime. Each number is a sum of letter times weight, so two Fenwick trees keep them while letters change. The weights belong to the whole string, so I multiply each sum by the power that is missing. Equal results mean palindrome, except with a tiny probability. Every operation takes O(log n)."
