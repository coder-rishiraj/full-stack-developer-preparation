---
problemId: cses-counting-reorders
title: Counting Reorders
source: cses
sourceUrl: https://cses.fi/problemset/task/2421
difficulty: hard
patterns: [counting, inclusion-exclusion, combinatorics, dp]
relatedLessons: [a11-1d-dp, a9-permutations, a9-subsets, a2-frequency-counting, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a word of n small letters. You may put its letters into any order, and you have to use all of them. An order is good if no two neighbours are the same letter. Count the different good words. Print the count modulo 10^9 + 7, that is, its remainder when divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `aabc`
- Output: `6`
- Why: the good words are `abac`, `abca`, `acab`, `acba`, `baca` and `caba`. The word `aabc` itself is not good, because its two letters a are neighbours.

**Example 2** (an extra example)

- Input: `aabb`
- Output: `2`
- Why: only `abab` and `baba` are good. The other four words with these letters are `aabb`, `abba`, `baab` and `bbaa`. Each of them has an equal pair somewhere.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- The input is one line with characters from a to z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is one of the harder counting tasks of the CSES list. Even a slow solution that you can explain is a good result.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. List all six different words for `aabb`. Mark every place where two equal letters touch.
3. Write the program that builds the words letter by letter. How far does it get?
4. Then look for a solution that never looks at a complete word.
5. Test with `aabc`, `aabb`, one single letter, and a word like `aaab` that has no good order.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The rule "equal letters may not touch" is hard to count. The opposite is easy: if you demand that two equal letters do touch, you can glue them together. Then they are one piece.

> [!HINT] Hint 2: the kind of tool you need
> Use inclusion–exclusion: count with some pairs glued together, and give each glued pair a minus sign. A word without a bad pair is counted once. For all other words, plus and minus cancel. What matters is only how many pieces each letter has.

> [!HINT] Hint 3: almost the whole plan
> A letter with c copies can be cut into j blocks in C(c − 1, j − 1) ways. That glues c − j pairs, so the sign is (−1)^(c − j). If all letters together have b blocks, the blocks can be arranged in b! / (j1! · j2! · …) ways. Go through the letters and keep one number for each b: the sum of all products of sign, cuts and 1/j!. At the end, multiply the number for b by b! and add up.

**Check yourself before revealing the walkthrough**

- [ ] `aabc` gives 6 and `aabb` gives 2
- [ ] `aaabb` gives 1 and `aaab` gives 0
- [ ] A single letter gives 1
- [ ] I can say why a word with two bad pairs is not counted, although it appears four times in the sum
- [ ] I can say how many steps my program needs for n = 5000

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count different words, not different ways to move the letters? So if I swap the two letters a in `abac`, that's still the same word?

**Interviewer:** Right, it counts once. The answer for `aabc` is 6.

**Me:** Let me check that by hand. There are 4! / 2! = 12 different words. The two letters a touch if I treat `aa` as one piece: then I arrange three pieces, `aa`, `b`, `c`. That's 3! = 6 bad words. 12 − 6 = 6. It fits.

**Interviewer:** Does this subtraction also work for `aabb`?

**Me:** Let me see. All words: 4! / (2! · 2!) = 6. Words with `aa` glued: the pieces `aa`, `b`, `b`, so 3. With `bb` glued: also 3. 6 − 3 − 3 = 0, but the right answer is 2. The words `aabb` and `bbaa` have both pairs, so I took them away twice. I have to add them back: 6 − 3 − 3 + 2 = 2.

```text
word    touching pairs     all   aa glued   bb glued   both glued   sum
aabb    aa and bb           +1      -1         -1          +1         0
abab    none                +1                                        1
abba    bb                  +1                 -1                     0
baab    aa                  +1      -1                                0
baba    none                +1                                        1
bbaa    aa and bb           +1      -1         -1          +1         0
        column sums          6      -3         -3           2         2
```

**Interviewer:** Good. What changes if a letter appears three times?

**Me:** Then a word can have two bad pairs of the same letter, as in `aaab`. I have to be careful about what exactly is glued. That's the main difficulty, I think.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5000 | n² = 2.5 · 10^7 simple steps are fine. n³ is about 10^11 and is not. |
| Only the letters a to z | At most 26 groups of equal letters. |
| Answer modulo 10^9 + 7 | The numbers are huge. All sums and products are reduced, and a division becomes a multiplication by an inverse. |
| Time limit 1 s | A program that lists the words can't work. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different words are counted, equal letters can't be told apart | I must not count n! orders. |
| 0 is a possible answer | For `aaab`, there is no good word. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input line may end with a line break | I trim it before counting letters. |
| The order of the input word doesn't matter | Only the number of copies of each letter is used. |

### Edge cases I will keep in mind

- One letter: the answer is 1.
- All letters equal, with n ≥ 2: the answer is 0.
- All letters different: nothing can go wrong, so n!.
- One letter that needs every second place, such as `aaabb`: the answer is 1.
- One letter too many, such as `aaab`: the answer is 0.
- Letters that don't occur at all.

## 4. Think out loud: from first idea to best solution

> "First I'd build the words one letter at a time. Then I'd insert the letters group by group and remember how many bad pairs there are. That's a table, but the update has three loops. In the end I want to get rid of the bad pairs completely, with plus and minus signs."

In all solutions, a **gap** is the space between two neighbours. A gap is **bad** if its two neighbours are the same letter.

### Approach 1: Place one letter after another (too slow)

#### What I say out loud

> "I keep the number of unused copies of each letter. For the next place, I try each letter that is left, except the one I placed last. If all places are filled, I have found one word."

#### Intuition

This is how you'd list the words on paper. Trying a choice, going on, and taking the choice back is called **backtracking**.

```mermaid title="All 6 calls for aab: the text is the word so far"
flowchart TD
    R["empty word"] -->|"a"| A["a"]
    R -->|"b"| B["b"]
    A -->|"b"| AB["ab"]
    B -->|"a"| BA["ba"]
    AB -->|"a"| ABA["aba: one word"]
    BA --> D["only an a is left: dead end"]
```

Notice that `aa` never appears in the tree. The rule is checked before the letter is placed. The box "dead end" is not a call of its own: in the call for `ba`, no letter passes the check.

#### Algorithm

1. Count the copies of each letter.
2. `place(open, before)`: if no place is open, return 1.
3. Otherwise, for each letter with a copy left that isn't `before`: take a copy, call `place(open - 1, letter)`, add the result, and put the copy back.

#### Why it is correct

Every word on a path to the end uses each letter exactly as often as given, and no two neighbours are equal. Every good word is found, because each of its letters passes the check at its place. It's found once, because each call tries each letter once, and not each copy.

#### Dry run

`aabc`. These are the calls that start with a or b. Every line is one call. The calls for the complete words aren't listed.

| Word so far | Places open | What happens |
|---|---|---|
| (empty) | 4 | a, b and c can start |
| a | 3 | a is forbidden, b and c are possible |
| ab | 2 | a and c |
| aba | 1 | only c is left: **abac** |
| abc | 1 | only a is left: **abca** |
| ac | 2 | a and b |
| aca | 1 | **acab** |
| acb | 1 | **acba** |
| b | 3 | a and c |
| ba | 2 | a is forbidden, c |
| bac | 1 | **baca** |
| bc | 2 | a |
| bca | 1 | an a is left, but it may not follow an a: dead end |

The start with c looks like the one with b and gives `caba`. Together there are 24 calls and 6 words.

#### Java code

```java title="Approach 1: place one letter after another (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int[] left = new int[26];                       // copies of each letter that are not placed yet
        for (int i = 0; i < s.length(); i++) left[s.charAt(i) - 'a']++;
        System.out.println(place(left, s.length(), -1) % 1_000_000_007);
    }

    /** Ways to fill the last "open" places, if the letter before them is "before". */
    static long place(int[] left, int open, int before) {
        if (open == 0) return 1;
        long ways = 0;
        for (int c = 0; c < 26; c++) {
            if (left[c] == 0 || c == before) continue;  // none left, or it would touch an equal letter
            left[c]--;
            ways += place(left, open - 1, c);
            left[c]++;                                  // undo
        }
        return ways;
    }
}
```

#### Time complexity

**At least as many steps as there are good words.** If all n letters are different, there are n! words. I counted the calls: 109,601 for 8 different letters, and 9,864,101 for 10. Each call looks at 26 counters. Beyond about 12 letters this is hopeless.

#### Space complexity

**O(n)** for the recursion, which is n calls deep. The 26 counters don't depend on n.

#### The bridge to the next approach

> "Two words with the same number of bad pairs behave the same if I add a new letter. So I don't need the words. I could insert the letters group by group and count: how many words have 0 bad gaps, how many have 1, and so on. An insertion can repair a bad gap, so I have to allow bad gaps on the way."

### Approach 2: Insert letter by letter, count the bad gaps (too slow)

#### What I say out loud

> "`ways[bad]` is the number of words with exactly `bad` bad gaps, for the letters I've used so far. Now all copies of the next letter go in. I cut them into groups, and I put every group into its own gap. A group in a bad gap repairs it. Two copies next to each other in one group make a new bad gap."

#### Intuition

A word with L letters has L + 1 gaps if I also count the place before the first letter and the place after the last one.

```text
word aab, one bad gap; insert the copies c c

    . a x a . b .            x = bad gap,   . = other gap (3 of them)

one group cc into x          a cc a b       repaired 1, new 1:  bad = 1
one group cc into a dot      cc a a b       repaired 0, new 1:  bad = 2
two groups, one into x       a c a c b      repaired 1, new 0:  bad = 0
two groups, both into dots   c a a c b      repaired 0, new 0:  bad = 1
```

Notice that the result depends only on three numbers: the number of bad gaps before, the number of groups, and how many groups go into bad gaps.

#### Algorithm

1. Start with the empty word: `ways[0] = 1`.
2. For each letter with c copies, and for each old number `bad`:
   - Choose the number g of groups, from 1 to c. The copies can be cut in C(c − 1, g − 1) ways: choose g − 1 of the c − 1 borders between copies.
   - Choose how many groups h go into bad gaps: C(bad, h) · C(L + 1 − bad, g − h) ways.
   - The new number of bad gaps is `bad - h + (c - g)`.
3. The answer is `ways[0]` at the end.

C(a, b) is the number of ways to choose b of a things. The factorial tables for it are explained on [[cses-binomial-coefficients|Binomial Coefficients]].

#### Why it is correct

**Nothing is missed or counted twice.** Take any final word and erase all copies of the last letter. You get exactly one older word, exactly one set of gaps, and exactly one size for the group in each gap. So the construction can be reversed in one way only.

**The number of bad gaps is right.** A group in a bad gap separates two equal letters by a different one. That removes one bad gap. A group of size s has s − 1 bad gaps inside. Over all groups this is c − g.

#### Dry run

`aabc`. Each line is one step of the innermost loop, copied from a run.

| Letter | Old bad | Groups | Repaired | Ways for this step | New bad |
|---|---|---|---|---|---|
| a, 2 copies | 0 | 1 | 0 | 1 | 1 |
| | | | | `ways` = [0, 1] | |
| b, 1 copy | 1 | 1 | 0 | 1 · 2 = 2 (`baa`, `aab`) | 1 |
| | 1 | 1 | 1 | 1 · 1 = 1 (`aba`) | 0 |
| | | | | `ways` = [1, 2] | |
| c, 1 copy | 0 | 1 | 0 | 1 · 4 = 4 (c into any gap of `aba`) | 0 |
| | 1 | 1 | 0 | 2 · 3 = 6 | 1 |
| | 1 | 1 | 1 | 2 · 1 = 2 (`acab`, `baca`) | 0 |
| | | | | `ways` = [6, 6] | |

For a, the case "two groups" gives nothing, because the empty word has only one gap. At the end, 6 words are good and 6 have one bad gap. Together that's 12, which is the number of all words.

#### Java code

```java title="Approach 2: insert letter by letter, count the bad gaps (only for small inputs)"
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

        long[] fact = new long[n + 2], inverse = new long[n + 2];
        fact[0] = 1;
        for (int i = 1; i <= n + 1; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[n + 1] = power(fact[n + 1], MOD - 2);
        for (int i = n + 1; i > 0; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long[] ways = new long[n + 1];                  // ways[bad] = words with this many bad gaps
        ways[0] = 1;
        int length = 0;                                 // length of the words so far
        for (int copies : count) {
            if (copies == 0) continue;
            ways = insert(ways, length, copies, fact, inverse);
            length += copies;
        }
        System.out.println(ways[0]);
    }

    /** Puts all copies of one new letter into the words. */
    static long[] insert(long[] ways, int length, int copies, long[] fact, long[] inverse) {
        long[] next = new long[ways.length];
        for (int bad = 0; bad < Math.max(length, 1); bad++) {
            if (ways[bad] == 0) continue;
            for (int groups = 1; groups <= copies; groups++) {
                long cut = ways[bad] * choose(copies - 1, groups - 1, fact, inverse) % MOD;
                for (int repaired = 0; repaired <= Math.min(groups, bad); repaired++) {
                    long gaps = choose(bad, repaired, fact, inverse)
                            * choose(length + 1 - bad, groups - repaired, fact, inverse) % MOD;
                    int to = bad - repaired + copies - groups;
                    next[to] = (next[to] + cut * gaps) % MOD;
                }
            }
        }
        return next;
    }

    static long choose(int a, int b, long[] fact, long[] inverse) {
        return b < 0 || b > a ? 0 : fact[a] * inverse[b] % MOD * inverse[a - b] % MOD;
    }

    static long power(long a, long b) {
        long result = 1;
        for (; b > 0; b /= 2, a = a * a % MOD) if (b % 2 == 1) result = result * a % MOD;
        return result;
    }
}
```

#### Time complexity

**O(n · Σ c²)** in the worst case, where c runs over the numbers of copies. The three loops are: old bad gaps (up to L), groups (up to c), repaired gaps (up to the smaller of the two).

I counted the innermost steps for n = 5000. For two letters with 2500 copies each, there are 5.2 · 10^9. For 26 letters that are nearly equally frequent, there are still 1.1 · 10^9, each with several multiplications. With the rough guide of 10^8 simple steps per second, this misses the limit.

#### Space complexity

**O(n)** for `ways`, `next` and the factorial tables.

#### The bridge to the next approach

> "The expensive part is the exact number of bad gaps, because each insertion has to say how many of them it repairs. In the example `aabb` I didn't need that. I glued pairs together, didn't care about the others, and used signs. If I glue, every letter only decides into how many blocks it is cut. Then the letters don't influence each other any more, except through the total number of blocks."

### Approach 3: Glue blocks with a minus sign (recommended)

#### What I say out loud

> "I look at words in which some bad gaps are marked with glue. Every glued gap gives a factor of −1. For a word without bad gaps, there is one possibility, with value +1. For a word with bad gaps, all choices of glue add up to 0. So the sum over all words and all choices of glue is the answer. And I can count this sum by blocks."

#### Intuition

**Why the sum is 0 for a bad word.** Take one bad gap of the word. Every choice of glue without this gap has a partner with this gap, and everything else equal. The two have opposite signs, so they cancel. This works as soon as there is one bad gap. The trick to count with alternating signs is called **inclusion–exclusion**; [[cses-prime-multiples|Prime Multiples]] introduces it.

```text
glue is written as =

aab      a a b     +1        a=a b     -1            sum 0
aba      a b a     +1        (no bad gap)            sum 1
baa      b a a     +1        b a=a     -1            sum 0
```

Notice that `a a b` and `a=a b` are the same word with different glue. Unglued equal neighbours are allowed here.

**Why the sum is easy to count.** Now I read the same table by pieces. A word with glue is a row of **blocks**. Each block has one letter. Suppose the letter a has 3 copies in 2 blocks:

```mermaid title="From the copies to the sum, for aaabb"
flowchart TD
    A["a: 3 copies"] --> A1["1 block: 1 way, sign +"]
    A --> A2["2 blocks: 2 ways, sign -"]
    A --> A3["3 blocks: 1 way, sign +"]
    B["b: 2 copies"] --> B1["1 block: 1 way, sign -"]
    B --> B2["2 blocks: 1 way, sign +"]
    A2 --> X["a in 2 blocks, b in 2 blocks"]
    B2 --> X
    X --> Y["arrange 4 blocks: 4! / (2! * 2!) = 6"]
    Y --> Z["value: -2 * 1 * 6 = -12"]
```

Notice the three independent decisions: how to cut each letter, which sign that gives, and which letter stands at which block position. The diagram follows one of the 3 · 2 = 6 combinations.

#### Algorithm

For a letter with c copies in j blocks:

- cuts: C(c − 1, j − 1), as in Approach 2;
- glued gaps: c − j, so the sign is (−1)^(c − j).

For b blocks in total: choose which positions belong to which letter. That's b! / (j1! · j2! · …), as on [[cses-creating-strings-ii|Creating Strings II]]. The b! depends only on the total. Each 1/j! belongs to one letter. So every letter gets one **weight** for each j:

> weight(c, j) = (−1)^(c − j) · C(c − 1, j − 1) / j!

1. `sum[b]` = the sum of the products of weights over all ways to have b blocks in total. Start with `sum[0] = 1`.
2. For each letter with c copies: `next[b + j] += sum[b] * weight(c, j)` for all b and all j from 1 to c.
3. The answer is the sum of `sum[b] * b!` over all b.

This is a [[a11-1d-dp|table of partial results]], and it's also a product of polynomials: one polynomial per letter, with the weights as coefficients.

#### Why it is correct

1. The sum over all pairs (word, choice of glue), with a factor −1 for each glued gap, is the number of good words. That's the cancelling argument above.
2. Each pair is described by exactly one tuple: the block sizes of every letter from left to right, and the letter of each block position. The other way round, each such tuple gives one word with glue. So I count tuples.
3. For fixed numbers of blocks j1, j2, …, the number of tuples is the product of the cuts times b! / (j1! · j2! · …), and all of them have the same sign.
4. The loops visit each combination of j1, j2, … once, because each letter adds its j exactly once.

**Invariant:** after some letters, `sum[b]` is the sum of the products of weights over all ways to cut exactly these letters into b blocks.

**The 25-second version:** "I mark some bad gaps with glue and count each mark as −1. Words with a bad gap cancel out, good words count once. A word with glue is a row of blocks. A letter with c copies in j blocks can be cut in C(c−1, j−1) ways, with sign minus one to the c minus j. The blocks are arranged in b factorial ways, divided by j factorial for each letter. I combine the letters with one table over the total number of blocks."

#### Dry run

`aabc`. The program stores remainders. For example, −1 is stored as 1000000006, and 1/2 as 500000004. The table shows both.

| Letter | j | Cuts | Sign | Weight | `sum` afterwards (b = 0, 1, 2, …) |
|---|---|---|---|---|---|
| a, 2 copies | 1 | 1 | − | −1 = 1000000006 | |
| | 2 | 1 | + | 1/2 = 500000004 | [0, −1, 1/2, 0, 0] |
| b, 1 copy | 1 | 1 | + | 1 | [0, 0, −1, 1/2, 0] |
| c, 1 copy | 1 | 1 | + | 1 | [0, 0, 0, −1, 1/2] |

| b | `sum[b] * b!` | Answer so far | Meaning |
|---|---|---|---|
| 1, 2 | 0 | 0 | three letters need at least three blocks |
| 3 | −1 · 6 = −6 (stored 1000000001) | 1000000001 | `aa` glued: 3! words, minus sign |
| 4 | 1/2 · 24 = 12 | 6 | nothing glued: all 12 words |

It's the calculation 12 − 6 = 6 from the interview.

#### Java code

```java title="Approach 3: glue blocks with a minus sign (recommended)"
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

        long[] fact = new long[n + 1], inverse = new long[n + 1];
        fact[0] = 1;
        for (int i = 1; i <= n; i++) fact[i] = fact[i - 1] * i % MOD;
        inverse[n] = power(fact[n], MOD - 2);
        for (int i = n; i > 0; i--) inverse[i - 1] = inverse[i] * i % MOD;

        long[] sum = new long[n + 1];                   // sum[b]: all letters so far are cut into b blocks
        sum[0] = 1;
        int length = 0;
        for (int copies : count) {
            if (copies == 0) continue;
            long[] next = new long[n + 1];
            for (int blocks = 1; blocks <= copies; blocks++) {
                long cuts = fact[copies - 1] * inverse[blocks - 1] % MOD * inverse[copies - blocks] % MOD;
                long weight = cuts * inverse[blocks] % MOD;
                if ((copies - blocks) % 2 == 1) weight = MOD - weight;      // one minus sign per glued gap
                for (int b = 0; b <= length; b++) {
                    next[b + blocks] = (next[b + blocks] + sum[b] * weight) % MOD;
                }
            }
            sum = next;
            length += copies;
        }

        long answer = 0;
        for (int b = 1; b <= n; b++) answer = (answer + sum[b] * fact[b]) % MOD;
        System.out.println(answer);
    }

    static long power(long a, long b) {
        long result = 1;
        for (; b > 0; b /= 2, a = a * a % MOD) if (b % 2 == 1) result = result * a % MOD;
        return result;
    }
}
```

#### Time complexity

**O(n²).** For a letter with c copies, the two loops make c · (L + 1) steps, where L is the number of letters before it. Each step belongs to one pair (new copy, earlier copy) or to one single copy, so all together there are at most n(n − 1)/2 + n steps. For 26 letters that are nearly equally frequent, I computed 12,024,228. That's about a tenth of a second by the rough guide. The tables of factorials cost O(n), and the one inverse costs O(log p) with p = 10^9 + 7.

#### Space complexity

**O(n):** two rows of n + 1 numbers and two tables of factorials.

## 5. Comparison table

n = length of the word, c = number of copies of a letter. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Place one letter after another (too slow) | O(n · n!) | O(n · n!) | O(n) |
| 2. Insert letter by letter (too slow) | O(n · Σ c²) | O(n · Σ c²) | O(n) |
| 3. Glue blocks with a minus sign (recommended) | O(n²) | O(n²) | O(n) |

The first line is an upper bound: there are at most about 3 · n! calls, and every word needs n calls at most.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Place one letter after another (too slow) | Prints the words, easy to trust | Ends at about 12 letters | To check a faster solution |
| 2. Insert letter by letter (too slow) | No signs. Gives the number of words for every number of bad gaps | Three loops, long update formula | Up to about n = 300, or as a step in the interview |
| 3. Glue blocks with a minus sign (recommended) | Short, two loops | You must explain why the signs cancel | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If the signs feel shaky, start with the table for `aabb` from section 3. It contains the whole proof.

**Is it optimal?** No. The table is a product of at most 26 polynomials, and there are faster ways to multiply polynomials. For n = 5000 there is no need: 12 million short steps fit well.

**When another one is better in practice:** Approach 2 can be explained without signs. If n were 200, I'd accept it. It also has a useful side result, the number of words for each number of bad gaps.

**Where to stop:** after Approach 3. Say in one sentence that fast polynomial multiplication would be the next step.

## 7. Interview script: code it and test it

### What I say while coding

> "I count the letters. The order of the word is not used after that."

> "Then factorials and inverse factorials up to n. I need one modular power for the last inverse, and I get the others by going down."

> "`sum[0]` is 1: no letter, no block, one way."

> "Letters without copies must be skipped. For them the loop over the blocks doesn't run, and `next` would be full of zeros."

> "The weight has the number of cuts, one inverse factorial, and the sign. For the sign I look at `copies - blocks`, the number of glued gaps. I write `MOD - weight`, so the numbers stay positive."

> "I need a new array for each letter. If I wrote into the same array, a letter could be used several times."

> "At the end I multiply by b! and add up."

### Testing out loud

**A normal case, `aabc`:** the final row is [0, 0, 0, −1, 1/2]. −1 · 3! + 1/2 · 4! = −6 + 12 = 6. Correct.

**One letter, `a`:** the row is [0, 1]. 1 · 1! = 1. Correct.

**All letters equal, `aa`:** the row is [0, −1, 1/2]. −1 + 1 = 0. Correct.

**All letters different, `ab`:** the row is [0, 0, 1]. 1 · 2! = 2. Correct.

**One letter on every second place, `aaabb`:** after a, the row is [0, 1, −1, 1/6]. After b, the terms `sum[b] * b!` are 0, −2, 9, −16, 10 for b = 1 to 5. The sum is 1, the word `ababa`. Correct.

**One letter too many, `aaab`:** the row is [0, 0, 1, −1, 1/6]. The terms for b = 2, 3, 4 are 2, −6, 4. The sum is 0. Correct.

**Letters that don't occur:** in all these examples, more than 20 of the 26 counters are 0. They are skipped.

**Official tests:** the site stores all 9 CSES tests. Approach 3 passes them all. Five of them have n = 5000. A whole run, including the start of Java, took less than a tenth of a second there, measured on one laptop. Approaches 1 and 2 pass the four tests with at most 8 letters. I did not run them on the large ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different words, answer 0 is possible |
| Small cases by hand | 6 min | `aabc`, then `aabb` with the table of signs |
| Slow solutions | 6 min | Backtracking in one sentence, insertion with bad gaps |
| The formula | 12 min | Glue, cancelling, cuts, arrangement of blocks |
| Code | 8 min | Factorials, one table, final sum |
| Test | 5 min | `aabc`, `a`, `aa`, `aaabb` |
| Follow-ups | 5 min | Exactly m bad pairs, larger n |

**Where the time should go:** into the cancelling argument for a letter with three copies. Many people can do two copies.

**If you get stuck:**

1. Do `aabb` completely by hand, with all 6 words. The signs become visible.
2. Then do `aaab`, and write down each glued version. Count them by the number of blocks.
3. If the signs don't work out, present Approach 2. It's correct, it needs no signs, and you can say why it is too slow.

## 9. Interviewer challenges

### About the signs

#### A letter with three copies can have two bad pairs that overlap. Is your count still right?

**What they are testing:** whether you glue gaps or pairs of letters.

**How to reason:** write out one word with two bad gaps next to each other.

**What I say:** "I mark gaps between places, not pairs of letters. The word `aaab` has two bad gaps, the first and the second. The four choices of glue are: none, the first, the second, both. Their values are +1, −1, −1, +1, so 0. As blocks, these are a|a|a|b, aa|a|b, a|aa|b and aaa|b. The two choices with one mark are exactly the C(2, 1) = 2 ways to cut three copies into two blocks."

**Nuance:** if you count with numbered letters a1, a2, a3 and glue pairs of them, you have to divide in the right way at the end. It works, but it's easy to make a mistake.

#### Equal blocks may stand next to each other in your arrangement. Isn't that forbidden?

**What they are testing:** the difference between "glued" and "touching".

**How to reason:** say what each term of the sum counts.

**What I say:** "A term counts words in which certain gaps are glued. The other gaps are free: they may be bad or not. That's what makes the count easy, since I can arrange the blocks in any order. The words that are still bad are removed by the other terms of the sum."

**Nuance:** if I forbade equal blocks next to each other, I'd have the original problem again.

### About the formula

#### Why do you divide by j! for each letter, but not for the sizes of the blocks?

**What they are testing:** whether you can count arrangements without double counting.

**How to reason:** separate "which letter at which position" from "how large is each block".

**What I say:** "First I choose which of the b positions belong to letter a, which to letter b, and so on. That's b! divided by the j! of all letters. The sizes come after that: the first block of a from the left gets the first size, the second one gets the second size. The number of such lists of sizes is C(c − 1, j − 1). So the order of the sizes is already part of the cuts."

**Nuance:** without the division, `aabb` gives 14 instead of 2 (I ran it, it's in section 11).

#### Does the order in which you process the letters matter?

**What they are testing:** understanding the table as a product.

**How to reason:** look at the final sum. It's a sum over all combinations (j1, j2, …).

**What I say:** "Not for the result: each combination contributes a product, and a product doesn't depend on the order. The number of steps doesn't depend on it either, if I leave out the start value b = 0. It's the number of pairs of letters from different groups."

**Nuance:** that's why the work is largest if all 26 letters are equally frequent, and very small if one letter has nearly all copies.

#### Is 0 a special case?

**What they are testing:** whether you trust the formula at its limits.

**How to reason:** ask when a good word exists: the most frequent letter may have at most one copy more than all others together.

**What I say:** "No, the signs handle it. For `aaab`, the terms are 2, −6 and 4. I could add an early exit for a letter with more than (n + 1)/2 copies, but it isn't needed."

**Nuance:** a sum that ends at exactly 0 is a good test, since a wrong sign usually shows up here.

## 10. Follow-up questions the interviewer might ask

**"How many words have exactly m bad gaps?"**
Let G(j) be the sum without signs over all ways with exactly j glued gaps, that is, n − j blocks. A word with t bad gaps is counted C(t, j) times in G(j). So the answer is the sum over j ≥ m of (−1)^(j − m) · C(j, m) · G(j). For `aabbcc` this gives 30, 36, 18, 6 for m = 0 to 3; I checked these four numbers by listing all 90 words. O(n²) time, O(n) space.

**"Only the letter a may not touch itself. All others are free."**
Arrange the other letters first, in m! / (product of the factorials of their counts) ways, where m is their number. Then choose different gaps for the letters a: C(m + 1, number of a's). O(n) time and space.

**"The copies are numbered, so a1 and a2 are different."**
Multiply the answer by c! for every letter. A good word stays good, however the copies are numbered. O(n) extra time.

**"What if n is 200,000?"**
Then n² is too much. The table is a product of at most 26 polynomials, so I'd multiply them with a fast method, as on [[cses-apples-and-bananas|Apples and Bananas]]. The coefficients are remainders modulo 10^9 + 7, so the products need three suitable primes or split numbers. O(26 · n log n) time, O(n) space.

**"Give me one good word instead of the number."**
That's a different task, solved greedily: always place the most frequent letter that isn't the last one. See [[nc-reorganize-string|Reorganize String]]. O(n log 26) time with a heap, O(26) extra space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting only once.** "All words minus the words with a glued pair" ignores words with several bad pairs. For `aabb` this gives 6 − 3 − 3 = 0.
- **Forgetting the signs.** Without the line for the sign, `aabc` gives `18` and `aabb` gives `14` (verified).
- **Taking the sign from the number of blocks.** `(-1)^blocks` instead of `(-1)^(copies - blocks)` gives the right answer whenever n is even, so both examples pass. `aab` gives `1000000006` instead of `1` (verified). Test an odd length too.
- **Forgetting that blocks of one letter look alike.** Without `inverse[blocks]`, `aabb` gives `14` (verified, the same number as in the mistake with the signs, by accident).
- **Allowing only one way to cut.** Without the factor C(c − 1, j − 1), all words with at most two copies per letter are right, but `aaabb` gives `4` instead of `1` (verified).

### Implementation mistakes

> [!MISTAKE] Not skipping letters without copies
> For `copies = 0`, the loop over the blocks doesn't run, and `next` contains only zeros. Then every answer is `0` (verified).

- **Writing into the same row.** With `next = sum` instead of a new array, a letter is used more than once. `aabc` gives `64` (verified).
- **Using C(copies, blocks).** For `aabc` the program prints `0` (verified). There are only copies − 1 borders to cut.
- **`int` for the factorials.** `int * int` overflows before the remainder is taken. Up to 12 different letters the output is right. For 13 it is `587340056` instead of `227020758` (verified).
- **Forgetting to undo in Approach 1.** Without `left[c]++`, `aabc` gives `1` (verified).

## 12. Pattern recognition

**The pattern:** count objects without a forbidden neighbourhood. Demand the forbidden thing in some places, glue there, and give each glue a minus sign. Only the number of blocks matters.

**Signals in the problem statement:**

- "No two adjacent … are the same", and only the count is asked.
- Groups of equal things, where only the size of each group matters.
- n around 5000: a table with O(n²) steps.

**Related problems in this list:**

- [[cses-creating-strings-ii|Creating Strings II]]: the same words without the rule about neighbours.
- [[cses-counting-permutations|Counting Permutations]]: forbidden neighbours for the numbers 1 to n.
- [[cses-counting-sequences|Counting Sequences]]: inclusion–exclusion over missing values.
- [[cses-christmas-party|Christmas Party]]: inclusion–exclusion over children with their own gift.
- [[cses-grid-completion|Grid Completion]]: the same signs in two dimensions.
- [[nc-reorganize-string|Reorganize String]]: find one such word.

**Takeaway:** "must not touch" is hard, "is glued together" is easy. Signs turn the easy counts into the hard one.

## 13. 60-second revision card

**Key insight:** mark some bad gaps with glue, each mark counts −1. Bad words cancel. A letter with c copies in j blocks has weight (−1)^(c − j) · C(c − 1, j − 1) / j!.

**Invariant:** `sum[b]` = sum of the products of weights over all ways to cut the letters so far into b blocks.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Counting Reorders, compact"
import java.util.Scanner;

public class Main {
    static final long P = 1_000_000_007;

    public static void main(String[] args) {
        String s = new Scanner(System.in).next();
        int n = s.length(), length = 0;
        int[] count = new int[26];
        for (char c : s.toCharArray()) count[c - 'a']++;
        long[] f = new long[n + 1], inv = new long[n + 1], sum = new long[n + 1];
        f[0] = inv[0] = sum[0] = 1;
        for (int i = 1; i <= n; i++) {
            f[i] = f[i - 1] * i % P;
            inv[i] = 1;
            for (long e = P - 2, a = f[i]; e > 0; e /= 2, a = a * a % P) if (e % 2 == 1) inv[i] = inv[i] * a % P;
        }
        for (int c : count) {
            if (c == 0) continue;
            long[] next = new long[n + 1];
            for (int j = 1; j <= c; j++) {
                long w = f[c - 1] * inv[j - 1] % P * inv[c - j] % P * inv[j] % P;
                if ((c - j) % 2 == 1) w = P - w;
                for (int b = 0; b <= length; b++) next[b + j] = (next[b + j] + sum[b] * w) % P;
            }
            sum = next;
            length += c;
        }
        long answer = 0;
        for (int b = 1; b <= n; b++) answer = (answer + sum[b] * f[b]) % P;
        System.out.println(answer);
    }
}
```

**Main traps:**

- The sign depends on `copies - blocks`.
- Divide by `blocks!` for each letter, multiply by b! once at the end.
- Skip letters without copies, and use a new row for each letter.

**What to say in one breath:** "I glue some equal neighbours together and count minus one per glued gap, so every word with a bad gap cancels. Each letter is cut into blocks, with C of c minus 1 over j minus 1 ways and one over j factorial. A table over the total number of blocks combines the letters, and at the end I multiply by b factorial."
