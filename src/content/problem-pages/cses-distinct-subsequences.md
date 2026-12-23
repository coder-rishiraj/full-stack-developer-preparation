---
problemId: cses-distinct-subsequences
title: Distinct Subsequences
source: cses
sourceUrl: https://cses.fi/problemset/task/1149
difficulty: medium
patterns: [strings, 1d-dp, dynamic-programming, counting, subsequences]
relatedLessons: [a11-subsequences, a11-1d-dp, a11-memoization, a9-subsets, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a string of n letters. You may remove some of the letters, but the others must stay in their order. Many different strings can come out of this. Count them, and print the number modulo 10^9 + 7. If the same string can be made in several ways, it counts once.

**Example 1** (the CSES example)

- Input: `aybabtu`
- Output: `103`
- Why: there are 2^7 = 128 ways to choose which letters stay. Some of them give the same string, for example `ab` in several ways. And the empty string is not counted.

**Example 2** (an extra example)

- Input: `aba`
- Output: `6`
- Why: the strings are `a`, `b`, `ab`, `ba`, `aa` and `aba`. The string `a` can be made with the first `a` or with the last one, but it is one string.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5 · 10^5.
- Each character is one of a–z.
- Time limit: 1 second (memory limit 512 MB).

The statement does not say in words whether the empty string counts. The example decides it: with the empty string the answer would be 104.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is only a few lines long. Finding out why it is right is the real task.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write down all strings for `ab`, then for `aba`, then for `abab`. Build each list from the one before.
3. Look at the moment when a letter comes for the second time. Which strings appear that you already had?
4. Write a slow program that is right for sure, and keep it for tests.
5. Write a program that can handle 500,000 letters, and test it with the CSES example.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know all different strings for the first letters. Now one more letter comes, and it has never appeared before. How many strings are there now?

> [!HINT] Hint 2: the kind of tool you need
> Go through the letters once and keep a count, not the strings. A new letter can be put behind each old string or not, so the count doubles. If the letter was there before, some of the new strings are old ones. Find out exactly which ones, and subtract their number.

> [!HINT] Hint 3: almost the whole plan
> Let the count start with 1, for the empty string. For each letter c: remember the old count as `made`. The new count is two times the old one, minus the number of strings that already end with c. That number is the `made` value from the last time c came, or 0. Store the new `made` for c. At the end subtract 1 for the empty string. Work modulo 10^9 + 7, and watch out for negative numbers.

**Check yourself before revealing the walkthrough**

- [ ] `aybabtu` gives 103, not 104 and not 127
- [ ] `aaaa` gives 4
- [ ] `abcd` gives 15
- [ ] 500,000 times the letter `a` gives 500000, within a second
- [ ] My program can never print a negative number

## 3. Interview script: understand the problem (≈4 min)

**Me:** I remove letters, and count the different strings that can remain. Do I count strings, or ways to remove letters?

**Interviewer:** Different strings.

**Me:** So for `aa` the answer is 2: `a` and `aa`. Although there are two ways to get `a`.

**Interviewer:** Right.

**Me:** What if I remove everything? Is the empty string a result?

**Interviewer:** What does the example say?

**Me:** Seven letters give 128 choices, and the answer is 103. That alone doesn't tell me. Let me do a smaller case and come back to it. For `aba` I write down all eight choices.

```text
letters kept   string
 -  -  -       (empty)
 a  -  -       a
 -  b  -       b
 -  -  a       a         the same string as in line 2
 a  b  -       ab
 a  -  a       aa
 -  b  a       ba
 a  b  a       aba
```

**Me:** Eight choices, seven different strings, and six without the empty one. If a program that counts this way gives 104 for the example, then the empty string must be left out.

**Interviewer:** It does. The empty string is not counted.

**Me:** How long is the string?

**Interviewer:** Up to 500,000 letters.

**Me:** Then I can't list anything. I need to count with about one small step per letter.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 5 · 10^5 | One pass over the letters, maybe times 26, is fine. A table with n² entries is impossible. A recursion with one call per letter is dangerous. |
| Only the letters a–z | I can keep one number per letter: 26 numbers. |
| Print the number modulo 10^9 + 7 | The true number can have about 150,000 digits. I reduce after each step, and I have to be careful with subtraction. |
| Time limit 1 s | Going through the strings one by one is out of the question. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal strings count once | I must find out which strings appear again. This is the whole difficulty. |
| The empty string is not counted | I can use it inside the calculation, and subtract 1 at the end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is one line | I read it with one `readLine`. |
| Keeping all letters is allowed | "Any number of characters" includes zero. So the string itself counts. In Example 2, `aba` is one of the six. |

### Edge cases I will keep in mind

- One letter: `h`, answer 1.
- All letters equal: `aaaa`, answer 4.
- All letters different: `abcd`, answer 15.
- A number of strings that is a multiple of 10^9 + 7 when the empty string is included. Then "minus 1" gets below zero. One official test has this property.
- The largest input: 500,000 letters.

## 4. Think out loud: from first idea to best solution

> "First I make all strings and put them into a set. That's the definition. Then I ask how to make each string only once, so that no set is needed: always take the earliest letter that fits. This gives a recursion that depends on one position only, so I can store its results. Then I compare two neighbouring results and see that they differ in a single summand. So one doubling and one subtraction per letter are enough."

### Approach 1: Make every string and put it into a set (too slow)

#### What I say out loud

> "For each letter I decide: keep it or drop it. After the last letter I put the result into a hash set. The set ignores a string that it already has. At the end the size of the set, minus one for the empty string, is the answer."

#### Intuition

It is the list that I made by hand. The decisions form a tree in which each letter doubles the number of branches.

```mermaid title="Keep or drop for aba: left arrows keep, right arrows drop"
flowchart TD
    A["start"] -->|a| B["a"]
    A -->|no a| C["empty"]
    B -->|b| D["ab"]
    B -->|no b| E["a"]
    C -->|b| F["b"]
    C -->|no b| G["empty"]
    E -->|a| H["aa"]
    E -->|no a| I["a: new"]
    G -->|a| J["a: again"]
    G -->|no a| K["empty"]
```

The results below `ab` and below `b` are left out of the picture. Notice the two leaves `a`. They were made with different letters `a` of the input, and only the set finds out that they are equal.

#### Algorithm

1. `keepOrDrop(i, kept)`: if i is the length of the string, put `kept` into the set and return.
2. Add letter i to `kept` and call for i + 1. Take the letter away again, and call for i + 1.
3. Print the size of the set minus 1.

#### Why it is correct

Each choice of letters is made exactly once, so every possible string gets into the set. A set holds equal strings once. The empty string comes from dropping everything, so it is always in the set, and it is subtracted.

#### Dry run

`aba`. The order is the order in which the leaves are reached.

| Leaf | Letters kept | String | Set |
|---|---|---|---|
| 1 | 1, 2, 3 | `aba` | new |
| 2 | 1, 2 | `ab` | new |
| 3 | 1, 3 | `aa` | new |
| 4 | 1 | `a` | new |
| 5 | 2, 3 | `ba` | new |
| 6 | 2 | `b` | new |
| 7 | 3 | `a` | **already there** |
| 8 | none | empty | new |

There are 15 calls, and the set has 7 strings. The program prints `6`.

#### Java code

```java title="Approach 1: make every string and put it into a set (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

public class Main {
    static String s;
    static Set<String> found = new HashSet<>();

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        s = in.readLine().trim();
        found.clear();
        keepOrDrop(0, new StringBuilder());
        System.out.println((found.size() - 1) % 1_000_000_007);     // without the empty string
    }

    /** Decides about the letters from i on. kept holds the letters that were kept so far. */
    static void keepOrDrop(int i, StringBuilder kept) {
        if (i == s.length()) {
            found.add(kept.toString());                     // the set ignores a string it already has
            return;
        }
        kept.append(s.charAt(i));                           // keep letter i
        keepOrDrop(i + 1, kept);
        kept.setLength(kept.length() - 1);                  // undo
        keepOrDrop(i + 1, kept);                            // drop letter i
    }
}
```

#### Time complexity

**O(n · 2^n) expected**, assuming hash codes spread well. There are 2^n leaves and 2^(n+1) − 1 calls. At each leaf a string with up to n letters is copied and hashed. For the 7 letters of the CSES example I counted 255 calls. For 30 letters there would be more than two billion.

#### Space complexity

**O(n · 2^n)** in the worst case, because the set keeps all different strings. If all letters are different, no string is ignored.

#### The bridge to the next approach

> "The set is needed because the same string is made more than once. In `aba`, the string `a` is made with the first `a` and with the last one. What if I agree on one way to make each string? For example: always take the earliest letter that fits. Then the second way is never tried, and I don't have to remember any string."

### Approach 2: Make each string once, with the earliest letters (too slow)

#### What I say out loud

> "I build a string from its first letter to its last. I stand at a place i. For each letter c of the alphabet, I look for the first c from place i on. If there is one, I take it and go on behind it. I never take the second c, since every string that I could make with it can be made with the first one too. So each string is made in exactly one way, and I only count."

#### Intuition

Think of reading the string with a finger. Somebody tells you the word `ba`. You move the finger to the first `b`, then to the first `a` after it. This is the way that stops as early as possible. Each word that can be made has exactly one such finger walk.

```mermaid title="All walks for aba: one box per string"
flowchart TD
    A["empty string"] -->|a at 0| B["a"]
    A -->|b at 1| C["b"]
    B -->|a at 2| D["aa"]
    B -->|b at 1| E["ab"]
    E -->|a at 2| F["aba"]
    C -->|a at 2| G["ba"]
```

Notice that there are seven boxes for seven strings, the empty one included. The string `a` has only one box. The last `a` is used in `aa`, `aba` and `ba`, but never as the first letter.

#### Algorithm

1. `walk(i)` returns the number of different strings, the empty one included, that can be made from the letters from place i on.
2. Start with 1, for the empty string.
3. For each letter c from a to z: find the first place p ≥ i with this letter. If there is one, add `walk(p + 1)`.
4. The answer is `walk(0)` minus 1.

#### Why it is correct

- **Nothing is missing:** take a string that can be made from the letters from i on. Let c be its first letter, and p the first place with c. In any way to make the string, its first letter is at p or later. So the rest of the string can be found behind p as well. It is counted in `walk(p + 1)`.
- **Nothing is counted twice:** strings with different first letters are different. Strings with the same first letter are counted in the same call `walk(p + 1)`, by their different rests.
- **The 1** stands for the empty string, which has no first letter.

#### Dry run

`aba`, with the places 0, 1, 2.

| Call | String so far | First `a` | First `b` | Returns |
|---|---|---|---|---|
| `walk(3)` | `aa` | none | none | 1 |
| `walk(3)` | `aba` | none | none | 1 |
| `walk(2)` | `ab` | at 2 | none | 1 + 1 = 2 |
| `walk(1)` | `a` | at 2 | at 1 | 1 + 1 + 2 = 4 |
| `walk(3)` | `ba` | none | none | 1 |
| `walk(2)` | `b` | at 2 | none | 1 + 1 = 2 |
| `walk(0)` | empty | at 0 | at 1 | 1 + 4 + 2 = 7 |

The rows are in the order in which the calls finish. There are 7 calls, one for each string. The program prints 7 − 1 = `6`.

#### Java code

```java title="Approach 2: make each string once, with the earliest letters (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;
    static String s;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        s = in.readLine().trim();
        System.out.println((walk(0) + MOD - 1) % MOD);      // without the empty string
    }

    /** The number of different strings, the empty one included, from the letters from place i on. */
    static int walk(int i) {
        int strings = 1;                                    // stop here: the empty string
        for (char c = 'a'; c <= 'z'; c++) {
            int p = s.indexOf(c, i);                        // the first c from place i on
            if (p >= 0) strings = (strings + walk(p + 1)) % MOD;
        }
        return strings;
    }
}
```

#### Time complexity

**O(S · 26 · n)**, where S is the number of different strings with the empty one. There is exactly one call per string, and each call searches for 26 letters, with up to n steps each. I counted 104 calls for the CSES example. But S can be 2^n: for 25 different letters there are 33,554,432 calls.

#### Space complexity

**O(n)** for the call stack: each call moves forward by at least one letter. No string is stored.

#### The bridge to the next approach

> "In the dry run, walk(2) was called for `ab` and for `b`, and both times it returned 2. The result depends only on the place i. There are only n + 1 places. So I compute one number for each place, and the loop goes from the end to the beginning, because each number needs only numbers further right. I also don't have to search for the letters. While I move left, I remember where I last saw each one."

### Approach 3: One number for each place, from right to left

#### What I say out loud

> "count[i] is the number of different strings from the letters i to the end, with the empty one. At the end there are no letters, so count[n] is 1. For each place I add up count[p + 1] over the 26 letters, where p is the next place of that letter. And next is an array with 26 places that I update while I go left."

#### Intuition

It is the same sum as in Approach 2, but each place is worked out once. If you haven't seen this step from a recursion to a table, [[cses-dice-combinations|Dice Combinations]] explains it slowly. This is **dynamic programming**: store the answer of each smaller question.

```text
place i        0     1     2     3
letter         a     b     a    (end)
count[i]       7     4     2     1

count[0] =  1   +   count[1]   +   count[2]   =  1 + 4 + 2 = 7
          empty     first a        first b
                    is at 0        is at 1
```

Notice that `count[3]` is not used for place 0. The last `a` is not the first `a`, so no string starts with it here.

#### Algorithm

1. `count[n] = 1`. The array `next` has 26 entries, all "not seen".
2. For i from n − 1 down to 0:
   - set `next` of letter i to i;
   - `count[i]` = 1 + the sum of `count[p + 1]` over all letters whose next place p is known, modulo 10^9 + 7.
3. Print `count[0]` − 1, brought back into the range from 0 to 10^9 + 6.

#### Why it is correct

`count[i]` is what `walk(i)` returns, and the reasons are the same as there. When place i is handled, `next[c]` is the first c from i on, because later writes come from places further left. All values `count[p + 1]` are ready, since p + 1 is larger than i.

#### Dry run

`aba`.

| i | Letter | `next` of a, b | Sum | `count[i]` |
|---|---|---|---|---|
| 3 | end | –, – | | 1 |
| 2 | `a` | 2, – | 1 + `count[3]` = 1 + 1 | 2 |
| 1 | `b` | 2, 1 | 1 + `count[3]` + `count[2]` = 1 + 1 + 2 | 4 |
| 0 | `a` | 0, 1 | 1 + `count[1]` + `count[2]` = 1 + 4 + 2 | 7 |

The program prints `6`.

#### Java code

```java title="Approach 3: one number for each place, from right to left"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();

        int[] count = new int[n + 1];                       // count[i] = strings from the letters i, i+1, ...
        count[n] = 1;                                       // no letters: only the empty string
        int[] next = new int[26];                           // next[c] = first place of letter c from i on
        Arrays.fill(next, -1);
        for (int i = n - 1; i >= 0; i--) {
            next[s.charAt(i) - 'a'] = i;
            int strings = 1;                                // the empty string
            for (int p : next) {
                if (p >= 0) strings = (strings + count[p + 1]) % MOD;
            }
            count[i] = strings;
        }
        System.out.println((count[0] + MOD - 1) % MOD);     // without the empty string
    }
}
```

#### Time complexity

**O(26 · n)**: for each place the inner loop goes over 26 letters. With n = 500,000 that is 13 million steps. At a rough 10^8 simple steps per second it is about 0.13 seconds, so this passes.

#### Space complexity

**O(n + 26)**: 500,001 numbers of 4 bytes, about 2 MB, and the array `next`.

#### The bridge to the next approach

> "Look at the sums for the places 1 and 0. For place 1 it's 1 + count[3] + count[2]. For place 0 it's 1 + count[1] + count[2]. Only the summand of the letter `a` has changed, because letter 0 is an `a`. All the other 25 summands are the same. So I don't have to add them again. The new sum is the old sum, minus the old summand of this letter, plus its new summand. And the new summand is count[i + 1], which is the old sum itself."

### Approach 4: Double the count, and subtract what was there before

#### What I say out loud

> "So one step is: two times the old number, minus one stored number. The same argument works from left to right, which is more natural to read. total[i] is the number of different strings from the first i letters. A new letter c can be put behind each old string or not. That doubles the number. But if c was there before, some of these strings are not new. They are the ones that I made when c came the last time. So I subtract them."

#### Intuition

Let me build the strings for `aba` letter by letter, as sets. `ε` stands for the empty string.

```text
start      { ε }                                                1

letter a   old:   ε
           new:   a                                             2

letter b   old:   ε   a
           new:   b   ab                                        4

letter a   old:   ε   a   b   ab
           made:  a   aa  ba  aba        8 strings, but a is there twice
                  ^
                  made already, from ε, when the first a came   7
```

Notice which string is there twice: `a`, which is the empty string with an `a` behind it. When the first `a` came, the only old string was `ε`. So exactly the strings "one of the strings before the last `a`, then `a`" are made again. Their number is the count **before the last a**, here 1.

#### Algorithm

1. `total[0] = 1`. `last[c]` is the number of the place where letter c came last (counted from 1), or 0.
2. For i from 1 to n, with letter c:
   - `total[i]` = 2 · `total[i - 1]`;
   - if `last[c]` > 0, subtract `total[last[c] - 1]`;
   - bring the result into the range from 0 to 10^9 + 6, and set `last[c] = i`.
3. Print `total[n]` − 1, again brought into the range.

#### Why it is correct

**Invariant:** after letter i, `total[i]` is the number of different strings from the first i letters, with the empty one (modulo 10^9 + 7).

Split the strings from the first i letters into two groups.

- **The old ones:** strings that can be made from the first i − 1 letters. There are `total[i - 1]`.
- **The ones that end with letter i:** an old string X, and then c. Different X give different strings, so there are again `total[i - 1]`.

Every string is in at least one group. How many are in both? Such a string is old and ends with c. So it can be made from the first i − 1 letters with its last c at some place. We may move this last c to the last place where c occurs, place `last[c]`, without a problem: there is no c after it, and everything before it stays. So the string is "a string from the letters before `last[c]`, then c". There are `total[last[c] - 1]` of them. If c never came before, no old string ends with c, and nothing is subtracted.

#### Dry run

`aybabtu`, the CSES example.

| i | Letter | Double | Last time of this letter | Subtract | `total[i]` |
|---|---|---|---|---|---|
| 0 | | | | | 1 |
| 1 | `a` | 2 | – | | 2 |
| 2 | `y` | 4 | – | | 4 |
| 3 | `b` | 8 | – | | 8 |
| 4 | `a` | 16 | 1 | `total[0]` = 1 | 15 |
| 5 | `b` | 30 | 3 | `total[2]` = 4 | 26 |
| 6 | `t` | 52 | – | | 52 |
| 7 | `u` | 104 | – | | 104 |

The program prints 104 − 1 = `103`. For the small input `aba` the totals are 1, 2, 4, 7, and it prints `6`.

#### Java code

```java title="Approach 4: double the count, and subtract what was there before"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();

        long[] total = new long[n + 1];                     // total[i] = strings from the first i letters
        total[0] = 1;                                       // only the empty string
        int[] last = new int[26];                           // last[c] = i if letter number i was the last c
        for (int i = 1; i <= n; i++) {
            int c = s.charAt(i - 1) - 'a';
            total[i] = 2 * total[i - 1];                    // each old string, without and with the new letter
            if (last[c] > 0) total[i] -= total[last[c] - 1];  // these were made at the last c already
            total[i] = (total[i] + MOD) % MOD;              // the difference may be negative
            last[c] = i;
        }
        System.out.println((total[n] + MOD - 1) % MOD);     // without the empty string
    }
}
```

#### Time complexity

**O(n)**: one doubling and at most one subtraction for each letter.

#### Space complexity

**O(n + 26)**: 500,001 `long` values, about 4 MB, and 26 places.

#### The bridge to the next approach

> "Out of the big array I read only two things: the newest value, and for each letter one single old value, the count before its last occurrence. That's 1 + 26 numbers. So for each letter I store this value directly, and I don't store its place."

### Approach 5: One number for each letter (recommended)

#### What I say out loud

> "I keep the total and an array endsWith with 26 numbers. endsWith[c] is the number of strings so far that end with c. For a new letter c, I make one string from each old one: that's made = total. These are now all the strings that end with c, the older ones are among them. So the total grows by made minus the old endsWith[c], and then endsWith[c] becomes made."

#### Intuition

The value that I subtract has a meaning of its own: it is the number of old strings that end with c. So all strings can be sorted into 27 boxes: the empty string, and one box for each last letter. A new letter c touches only the box of c, and fills it completely anew.

```text
string  a y b a b t u            boxes:  ε    a    b    y    t    u   total
after   a y b                            1    1    4    2             8
letter  a:  made = 8             box a:  1 -> 8
after   a y b a                          1    8    4    2             15
letter  b:  made = 15            box b:  4 -> 15
after   a y b a b                        1    8   15    2             26
```

Notice that each total is the sum of its row. And notice that the old content of a box is not lost: the 8 strings in box a contain the 1 that was there before.

#### Algorithm

1. `total = 1`, for the empty string. `endsWith` has 26 zeros.
2. For each letter c: `made = total`. Then `total = total + made - endsWith[c]`, modulo 10^9 + 7. Then `endsWith[c] = made`.
3. Print `total - 1`, brought into the range from 0 to 10^9 + 6.

#### Why it is correct

**Invariant:** `total` is the number of different strings so far, with the empty one, and `endsWith[c]` is the number of those that end with c.

Let the next letter be c.

- **The new box of c:** a string that ends with c can always use the newest c as its last letter, since everything before stays where it is. So the strings ending with c are exactly: an old string, then c. Different old strings give different results. So there are `made` = old `total` of them.
- **The other boxes** do not change, because a string that ends with another letter cannot use the new letter at all.
- So the total changes by the new box minus the old box.

**The 25-second version to say to the interviewer:**

> "I count the different strings by their last letter. When a letter c comes, every string so far, the empty one included, can be followed by c. That gives as many strings as I had in total, and it includes all the strings ending with c that I had before. So I replace the count for c by the old total. The new total is twice the old one, minus the old count for c. In the end I subtract one for the empty string. It's one step per letter and 26 numbers."

#### Dry run

`aybabtu` again.

| Letter | `made` | Old `endsWith` | `total` after | `endsWith` after (a, b, t, u, y) |
|---|---|---|---|---|
| start | | | 1 | 0, 0, 0, 0, 0 |
| `a` | 1 | 0 | 2 | 1, 0, 0, 0, 0 |
| `y` | 2 | 0 | 4 | 1, 0, 0, 0, 2 |
| `b` | 4 | 0 | 8 | 1, 4, 0, 0, 2 |
| `a` | 8 | **1** | 15 | 8, 4, 0, 0, 2 |
| `b` | 15 | **4** | 26 | 8, 15, 0, 0, 2 |
| `t` | 26 | 0 | 52 | 8, 15, 26, 0, 2 |
| `u` | 52 | 0 | 104 | 8, 15, 26, 52, 2 |

In the last row 1 + 8 + 15 + 26 + 52 + 2 = 104. The program prints `103`.

#### Java code

```java title="Approach 5: one number for each letter (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();

        long total = 1;                                     // different strings so far, with the empty one
        long[] endsWith = new long[26];                     // how many of them end with this letter
        for (int i = 0; i < s.length(); i++) {
            int c = s.charAt(i) - 'a';
            long made = total;                              // every old string, with the new letter behind it
            total = (total + made - endsWith[c] + MOD) % MOD;   // the old ones that end with c are among them
            endsWith[c] = made;
        }
        System.out.println((total + MOD - 1) % MOD);        // without the empty string
    }
}
```

#### Time complexity

**O(n)**: a fixed number of steps for each letter. For n = 500,000 that is a few million steps, far below one second. For an alphabet with σ letters the time is the same.

#### Space complexity

**O(σ)** with σ = 26: one total and 26 numbers. The input string itself is not counted.

## 5. Comparison table

n = the number of letters, S = the number of different strings with the empty one (at most 2^n), 26 = the size of the alphabet. "Expected" in the first row means: assuming hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every string into a set | O(n · 2^n) | O(n · 2^n · S) if all hash codes collide | O(n · S) |
| 2. Each string once, earliest letters | O(26 · n · S) | O(26 · n · 2^n) | O(n) call stack |
| 3. One number for each place | O(26 · n) | O(26 · n) | O(n + 26) |
| 4. Double and subtract | O(n) | O(n) | O(n + 26) |
| 5. One number for each letter | O(n) | O(n) | O(26) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every string into a set | It is the definition; right without a proof | Hopeless from about 25 letters | As a reference for tests |
| 2. Each string once | Shows how to avoid doubles without a set; can print the strings in alphabetical order | One call per string | If the strings themselves are wanted, and there are few |
| 3. One number for each place | Easy to derive from Approach 2; no subtraction inside the loop | 26 steps per letter | If you don't trust the subtraction argument yet |
| 4. Double and subtract | One line per letter; keeps the results for all beginnings | Array with n + 1 numbers; index "one before the last" is easy to get wrong | If the count for every beginning of the string is needed |
| 5. One number for each letter | Shortest, 27 numbers, easy to explain by last letters | The history is lost | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. Lead to it with the sets for `aba`: old strings, new strings, and the one that is there twice.

**Is it optimal?** Yes, up to constant factors. In the worst case a correct program must look at essentially every letter, since changing one letter can change the answer. So Ω(n) is a lower bound, and the program needs O(n) time.

**When another one is better in practice:** Approach 4, if the counts for all beginnings of the string are needed. Approach 2, if the strings should be printed.

**Where to stop:** here. There is nothing left to save. Use the rest of the time for the proof and for the subtraction modulo 10^9 + 7.

## 7. Interview script: code it and test it

### What I say while coding

> "`total` starts with 1, not with 0. It counts the empty string, and without it nothing could ever grow."

> "`made` keeps the old total. I need it twice: for the new total, and as the new value for this letter."

> "First I use the old `endsWith[c]`, then I overwrite it. The order of these two lines is important."

> "It's `=`, not `+=`. The strings that ended with c before are contained in the new ones."

> "I add `MOD` before I take the remainder. In Java, the remainder of a negative number is negative."

> "I use `long`. The sum before the remainder can be up to about 3 · 10^9, and an `int` ends at about 2.1 · 10^9."

> "At the end, `total + MOD - 1`. If `total` happens to be 0 modulo 10^9 + 7, then `total - 1` would be −1."

### Testing out loud

**A normal case, `aybabtu`:** the totals are 1, 2, 4, 8, 15, 26, 52, 104. It prints `103`. Correct.

**One letter, `h`:** `made` = 1, total = 2. It prints `1`. Correct.

**All letters equal, `aaaa`:** `made` is 1, 2, 3, 4, and each time the value before is subtracted: 0, 1, 2, 3. The totals are 2, 3, 4, 5. It prints `4`: `a`, `aa`, `aaa`, `aaaa`. Correct.

**All letters different, `abcd`:** nothing is ever subtracted, the totals are 2, 4, 8, 16. It prints `15` = 2^4 − 1. Correct.

**The number is a multiple of the modulus:** the official test `aabababbababaababaababbabaabbaabababababaabb` has 44 letters. Modulo 10^9 + 7, `total` ends as 0. The program prints `1000000006`. Without `+ MOD` in the last line it would print `-1`. Correct.

**The largest input:** 500,000 times `a` prints `500000`. A string of 500,000 random letters agrees with the program in my tests that counts by last letters and adds up all 26 numbers each time.

**Official tests:** the site stores 5 CSES tests, with up to 1,000 letters. Approaches 3, 4 and 5 pass all of them. I ran Approaches 1 and 2 on the two tests with at most 10 letters, and they pass those. The other three are too large for them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strings, not ways; the empty string; n and the modulus |
| By hand | 5 min | `aba`: eight choices, seven strings |
| Set as a first idea | 3 min | Cost 2^n, keep it as a test |
| The step for one letter | 10 min | Double, which strings are there twice, why |
| Code | 5 min | One loop |
| Test | 7 min | `aybabtu`, `aaaa`, `abcd`, the −1 trap |
| Challenges and follow-ups | 10 min | Why only the last occurrence, other questions |
| Reserve | 2 min | |

**Where the time should go:** into the question "which strings are made a second time?". The rest is one line of code.

**If you get stuck:**

1. Write the sets for `a`, `ab`, `aba`, `abab` below each other, and mark each string that you already had. Look at what the marked strings have in common.
2. If you can't find the subtraction, use Approach 3. It needs no subtraction argument, and it is fast enough.
3. If your number is too large, test `aa`. The right answer is 2.

## 9. Interviewer challenges

### About the subtraction

#### The letter may have come five times before. Why do you subtract only for the last time?

**What they are testing:** whether you understand what is stored, or fear counting something several times.

**How to reason:** which strings end with c? Compare those from the last time with those from an earlier time.

**What I say:** "When c came the last time, I put it behind every string that existed then. Every string from an earlier c is among them: its part before the c already existed then too. So the set from the last time contains all the sets from before. If I subtracted those as well, I'd subtract the same strings twice. For `aaa`, the values are 1, 2, 3. At the third `a` I subtract 2, not 2 + 1."

**Nuance:** this is the same as writing `=` and not `+=` for `endsWith[c]`. With `+=`, the examples `aba` and `aybabtu` still come out right. The first wrong result is for `aaa`: 2 instead of 3.

#### Why can you say that different old strings give different new strings?

**What they are testing:** whether you check that a count has no hidden doubles.

**How to reason:** both new strings end with the same letter. What happens if you take it away?

**What I say:** "If X followed by c equals Y followed by c, I remove the last letter from both, and X equals Y. So from different strings I get different strings. That's why the number of new ones is exactly the old total. The only doubles are between the new strings and the old ones, and those I subtract."

**Nuance:** it would not work for "put the letter anywhere". An `a` put in front of `a` or behind it gives the same string.

### About the numbers

#### How do you handle the subtraction modulo 10^9 + 7?

**What they are testing:** a common source of wrong answers in counting problems.

**How to reason:** both numbers are remainders. What do you know about their order after the reduction?

**What I say:** "Nothing. The true total is larger than the true `endsWith[c]`, but their remainders can be in any order. So the difference can be negative, and Java's `%` keeps the sign. I add the modulus once before I take the remainder. This is enough, because each of the numbers is below the modulus."

**Nuance:** adding the modulus makes the sum larger, up to about 3 · 10^9. With `int` variables this overflows. For the alphabet followed by `abcdefgh`, 34 letters, the `int` version prints 884900779 instead of 179868040. With 33 letters it was still right.

### About the problem

#### How is this different from "Distinct Subsequences" on LeetCode?

**What they are testing:** whether you read the question and not the title.

**How to reason:** what is given, and what is counted?

**What I say:** "There, two strings s and t are given, and the question is in how many ways t can be made from s. It counts **ways**, for one fixed result. Here, there is one string, and I count different **results**, each one once. For s = `aa` and t = `a`, the LeetCode answer is 2. For the string `aa`, the answer here is also 2, but it means `a` and `aa`."

**Nuance:** the LeetCode problem, [[nc-distinct-subsequences|Distinct Subsequences]], needs a table over two strings, with a time of n times m. Here one number per letter of the alphabet is enough.

## 10. Follow-up questions the interviewer might ask

**"Count the different strings of length exactly k."**
Now the length belongs to the state. `total[len]` is the number of strings with this length, and `endsWith[c][len]` those that end with c. A new letter c gives `made[len] = total[len - 1]`. Go through the lengths from k down to 1, so that `total[len - 1]` is still the old value. O(n · k) time and O(26 · k) space.

**"The letters arrive one by one, and I want the count after each."**
The program is ready for this: it reads each letter once and never looks back. After each letter, print `total - 1`. O(1) time per letter and O(26) space.

**"The characters are any numbers, not only 26 letters."**
Replace the array by a hash map from the value to its count. O(n) expected time, assuming hash codes spread well, and O(d) space for d different values.

**"Many questions: the count for the part from l to r."**
One letter changes the 27 numbers (total and 26 boxes) by a fixed linear rule: sums and differences of these numbers. Such a rule is a 27 × 27 matrix. A [[a12-segment-trees|segment tree]] can store the product of the matrices for each block. To answer a question, apply O(log n) of them to a vector, with 27² steps each. Building it costs O(n · 27³) time and O(n · 27²) space, which is too much for n = 500,000 but fine for a few thousand letters.

**"What is the shortest string that can not be made?"**
This uses the earliest letters of Approach 2, but in a greedy way. Read the string until all letters of the alphabet have been seen, and begin a new block. With b complete blocks, the shortest missing string has b + 1 letters. O(n) time. See [[cses-shortest-subsequence|Shortest Subsequence]] for the proof with four letters.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting ways instead of strings.** Without the subtraction, `aba` gives `7` instead of `6`, and the CSES example gives `127` instead of `103` (verified).
- **Subtracting the wrong number.** The strings that appear again come from the count **before** the last c, not after it. With `total[last[c]]` instead of `total[last[c] - 1]`, `aa` gives `1` instead of `2`, and the CSES example gives `79` (verified).
- **Forgetting the empty string, in one of two ways.** Starting with `total = 0` leads to `1000000006` for `aba`: everything stays 0, and then 1 is subtracted. Not subtracting it at the end gives `7` for `aba` (both verified).
- **Subtracting for each earlier occurrence.** The set of the last time contains the sets from before.

### Implementation mistakes

> [!MISTAKE] A negative number at the end
> `System.out.println(total - 1)` is right for almost every input. For the official test with 44 letters in section 7 it prints `-1` instead of `1000000006` (verified). Add the modulus before you take the last remainder.

- **`endsWith[c] += made`.** It is right for `aba` and for the CSES example, and gives `2` instead of `3` for `aaa` (verified).
- **Saving the new total instead of the old one.** With `endsWith[c] = total` after the update, `aa` gives `1` instead of `2` (verified).
- **`int` variables.** The sum with `+ MOD` overflows. The first 33 letters of `abc…zabc…` are right, and 34 letters are wrong (verified).
- **A recursion with one call per place.** For 500,000 letters it can go 500,000 calls deep, far more than a normal call stack allows.
- **Building strings inside the loop.** The program needs only numbers. A line such as `text += c` copies all earlier letters each time, which is O(n²) in total.

## 12. Pattern recognition

**The pattern:** counting different results with a running total. Add what the new element makes, and subtract what was there already. The lesson [[a11-subsequences|Subsequences]] compares this with other questions about subsequences.

**Signals in the problem statement:**

- "How many different …", with a number modulo 10^9 + 7.
- The order stays, and letters may be left out.
- n is around 10^5 to 10^6, so there is only time for one pass.
- Doubles come from equal letters, so the last occurrence of a letter matters.

**Related problems in this list:**

- [[nc-distinct-subsequences|Distinct Subsequences]]: the ways to make one given string. The same name, another question.
- [[cses-shortest-subsequence|Shortest Subsequence]]: the shortest string that can not be made.
- [[cses-distinct-values-subsequences|Distinct Values Subsequences]]: counts selections in which all values are different.
- [[cses-dice-combinations|Dice Combinations]]: the first step from a recursion to a table, for counting.
- [[nc-subsets-ii|Subsets II]]: avoids equal results by a fixed rule, as in Approach 2, but lists them.

**Takeaway:** to count different things, give each one a single official way to be made, or count all and subtract exactly those that were there before.

## 13. 60-second revision card

**Key insight:** a new letter c can follow every old string. The result contains all old strings that end with c. So the count for c becomes the old total.

**Invariant:** `total` = 1 (the empty string) + the sum of all `endsWith[c]`.

**Complexity:** O(n) time, O(26) space.

**Code skeleton:**

```java title="Distinct Subsequences with one number per letter"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        long mod = 1_000_000_007, total = 1;
        long[] endsWith = new long[26];
        for (char letter : s.toCharArray()) {
            long made = total;
            total = (2 * total - endsWith[letter - 'a'] + mod) % mod;
            endsWith[letter - 'a'] = made;
        }
        System.out.println((total + mod - 1) % mod);
    }
}
```

**Main traps:**

- Start with 1, subtract 1 at the end.
- `endsWith[c] = made`, not `+=`, and `made` is the **old** total.
- Add the modulus before each remainder of a difference.
- `long`, not `int`.

**What to say in one breath:** "I count the strings by their last letter. A new letter c can stand behind every string so far, so the count for c becomes the old total. The total grows by this number minus the old count for c, because those strings were there already. I start with 1 for the empty string and take it away at the end, modulo 10^9 + 7."
