---
problemId: cses-inverse-suffix-array
title: Inverse Suffix Array
source: cses
sourceUrl: https://cses.fi/problemset/task/3225
difficulty: hard
patterns: [strings, suffix-array, greedy, permutations]
relatedLessons: [a10-local-vs-global, a1-strings-stringbuilder, b1-string-methods, a14-brute-force-first, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A suffix of a string starts at some position and goes to the end. If you sort all suffixes of a string in dictionary order and write down their start positions, you get its suffix array. Positions count from 1.

Here you get the suffix array, but not the string. Find a string of the letters a–z that has exactly this suffix array. If there are several, print any of them. If there is none, print `-1`.

**Example 1** (the CSES example)

```text
Input                 Output
7                     aybabtu
4 1 3 5 6 7 2
```

The suffixes of `aybabtu` in order are `abtu` (start 4), `aybabtu` (1), `babtu` (3), `btu` (5), `tu` (6), `u` (7) and `ybabtu` (2). Another correct answer is `acbabbc`, which uses only three letters.

**Example 2** (an extra example)

```text
Input                 Output
4                     abab
3 1 4 2
```

The suffixes of `abab` in order are `ab` (3), `abab` (1), `b` (4) and `bab` (2).

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The input is a permutation: each number from 1 to n appears once.
- The answer may use only the letters a–z, so at most 26 different ones.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code of the best solution is very short. All the work is in finding one condition and in trusting it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Take `4 3 2 1` and `1 2 3 4`, and find a string for each by hand. Use as few different letters as you can.
3. Two suffixes are neighbours in the given order. What do you know about their first letters?
4. When may these two letters be equal? Try to decide it with the given numbers only.
5. Test with both examples, with n = 1, and think of an input with the answer `-1`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Go through the suffixes in the given order. Their first letters can never go down. So walking along the order, each letter is the same as the one before or a larger one. If you had more than 26 letters, you could always take a new one. When can you save a letter?

> [!HINT] Hint 2: the kind of tool you need
> Suppose the suffixes at a and b start with the same letter. Then the comparison goes on with the suffixes at a + 1 and b + 1. These are suffixes too, so the input already tells you which of them is smaller. Which array lets you look this up in one step?

> [!HINT] Hint 3: almost the whole plan
> Compute the rank of each suffix: its index in the given order. The empty suffix at n + 1 gets rank 0. Give the first suffix of the order the letter a. For each pair of neighbours a, b in the order: if rank[a + 1] < rank[b + 1], b gets the same letter as a. Otherwise b gets the next letter. If you would need a letter behind z, print -1. This uses the fewest possible letters.

**Check yourself before revealing the walkthrough**

- [ ] `3 1 4 2` gives `abab`, or another string that I have checked
- [ ] `4 3 2 1` works with one letter, and `1 2 3 4` needs two
- [ ] n = 1 works
- [ ] I know why two equal letters in a row of the order are sometimes forbidden
- [ ] I can prove that `-1` is right when my program prints it

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get the order of the suffixes, and I need any string with this order. If a suffix is the beginning of another one, the shorter one comes first?

**Interviewer:** Yes, normal dictionary order.

**Me:** Are the numbers always a permutation?

**Interviewer:** Yes.

**Me:** Then why could there be no answer? If I had as many letters as I want, I'd give the first suffix the smallest letter, the next one a larger letter, and so on. All first letters are different, so the order is right.

**Interviewer:** You don't have as many letters as you want.

**Me:** Right, only 26. So for n up to 26, an answer always exists, and for longer strings I must use letters again. Let me take Example 2 and look at the pairs of neighbours.

```text
order         3      1      4      2
letter        ?      ?      ?      ?       may not go down

suffix 3 and suffix 1 with the same letter x:
    suffix 3 = x + suffix 4
    suffix 1 = x + suffix 2       suffix 4 is before suffix 2: fine

suffix 1 and suffix 4 with the same letter x:
    suffix 1 = x + suffix 2
    suffix 4 = x                  4 would be smaller than 1: wrong
```

**Me:** The first pair may share a letter, because the order of the rests is right. The second pair may not. Suffix 4 needs a larger letter than suffix 1.

**Interviewer:** And that is enough for the complete string?

**Me:** It's necessary for each pair of neighbours. I believe it's enough too, but I have to prove that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | O(n) or O(n log n). Comparing whole suffixes can be too slow. |
| The input is a permutation | Each position gets exactly one letter. I can invert the permutation. |
| Only a–z | At most 26 different letters. This is the only reason for `-1`. |
| Any valid string is accepted | I'm free to choose, so I choose the fewest letters. |
| Time limit 1 s | Up to 100,000 numbers to read, so fast input helps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A shorter suffix comes before its extensions | The empty suffix counts as the smallest one. |
| The input is always a permutation | I don't check for double numbers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| My output may differ from the example | The statement accepts any string. For Example 1, I print `acbabbc`. |
| Positions count from 1 | The example shows it. In Java, I subtract 1 when I write into the answer. |

### Edge cases I will keep in mind

- One letter.
- Two letters, in both orders.
- `n … 2 1`: one letter is enough.
- `1 2 … n`: only the last pair needs a new letter.
- An order that needs all 26 letters.
- An order that needs 27 letters: the answer is `-1`.

## 4. Think out loud: from first idea to best solution

> "I could try all strings, but there are far too many. The order tells me more: first letters never go down along the order. So for each pair of neighbours, there is only one question: same letter or a larger one? The same letter is allowed exactly if the rests are in the right order. The rests are suffixes, so the input answers this question. I only have to look it up quickly."

### Approach 1: Try all strings (too slow)

#### What I say out loud

> "I go through all strings of length n and check each one. The check compares neighbouring suffixes of the given order. At most n different letters are needed, so I don't have to try all 26 for a short string."

#### Intuition

The check is easy, so the slow way is to guess. If the first suffix is smaller than the second, the second smaller than the third, and so on, then the whole order is right.

#### Algorithm

1. Start with `aaa…a`.
2. For each pair of neighbours in the order, compare the two suffixes letter by letter. If all pairs are right, print the string.
3. Otherwise, go to the next string, like a counter: raise the last letter; if it is already the largest one, set it to `a` and carry to the left.
4. If there is no next string, print `-1`.

#### Why it is correct

A string that passes the check has the given suffix array, since all n suffixes are in this order.

Nothing is missed: a string of length n has at most n different letters. If I replace its letters by the first letters of the alphabet and keep their order, no comparison changes. So if there is an answer at all, there is one with the first min(n, 26) letters.

#### Dry run

Example 2, `3 1 4 2`. The letters are a to d, so there are 4^4 = 256 strings.

| Number | String | Check |
|---|---|---|
| 1 | `aaaa` | suffix 3 (`aa`) < suffix 1 (`aaaa`), but not suffix 1 < suffix 4 (`a`) |
| 2 | `aaab` | suffix 3 (`ab`) is not smaller than suffix 1 (`aaab`) |
| 3 to 16 | `aaac` … `aadd` | none fits |
| 17 | `abaa` | suffix 3 (`aa`) < suffix 1 (`abaa`), but not suffix 1 < suffix 4 (`a`) |
| 18 | `abab` | `ab` < `abab` < `b` < `bab`: print it |

#### Java code

```java title="Approach 1: try all strings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] order = new int[n];
        for (int j = 0; j < n; j++) {
            in.nextToken();
            order[j] = (int) in.nval - 1;                   // places from 0
        }
        System.out.println(tryAll(order));
    }

    /** The first string over the first min(n, 26) letters, in alphabetical order, that fits. */
    static String tryAll(int[] order) {
        int n = order.length;
        char most = (char) ('a' + Math.min(n, 26) - 1);
        char[] t = new char[n];
        Arrays.fill(t, 'a');
        while (true) {
            if (fits(t, order)) return new String(t);
            int i = n - 1;
            while (i >= 0 && t[i] == most) t[i--] = 'a';    // like a counter: 9 becomes 0, carry to the left
            if (i < 0) return "-1";
            t[i]++;
        }
    }

    static boolean fits(char[] t, int[] order) {
        for (int j = 1; j < order.length; j++) if (!smaller(t, order[j - 1], order[j])) return false;
        return true;
    }

    /** Is the suffix from a smaller than the suffix from b? */
    static boolean smaller(char[] t, int a, int b) {
        while (a < t.length && b < t.length && t[a] == t[b]) {
            a++;
            b++;
        }
        return b < t.length && (a == t.length || t[a] < t[b]);
    }
}
```

#### Time complexity

**O(m^n · n²)** in the worst case, with m = min(n, 26) letters. There are m^n strings, and a check compares n − 1 pairs with up to n letters each. Many checks stop at the first pairs. For Example 1 with n = 7, there are 7^7 = 823,543 strings, and my program found the answer at number 36,074. For n = 10, there are already 10^10 strings.

#### Space complexity

**O(n)** for the current string.

#### The bridge to the next approach

> "Most of these strings can't work, because their letters go down somewhere along the order. So I should follow the order and not the positions. Then each step has two useful choices: the same letter as before, or the next one. That's still 2^(n−1) strings if I guess. But I saw in the example that I don't have to guess. The same letter works if the two rests are in the right order. And the rests are suffixes in my input."

### Approach 2: Decide each pair, and search for the rests (too slow in the worst case)

#### What I say out loud

> "I go along the order. The first suffix gets the letter a. For each next suffix, I look at the two rests: the suffixes that start one position later. I search for both in the order. If the rest of the earlier suffix comes first, I reuse the letter. Otherwise I take the next letter. The rest of the last position is empty, and it comes before everything."

#### Intuition

Example 1, `4 1 3 5 6 7 2`. Each arrow is one decision:

```mermaid title="Along the order of Example 1: same letter or next letter"
flowchart LR
    S4["suffix 4: a"] -- "rest 5 before rest 2: same" --> S1["suffix 1: a"]
    S1 -- "rest 2 after rest 4: next" --> S3["suffix 3: b"]
    S3 -- "rest 4 before rest 6: same" --> S5["suffix 5: b"]
    S5 -- "rest 6 before rest 7: same" --> S6["suffix 6: b"]
    S6 -- "rest 7 after the empty rest: next" --> S7["suffix 7: c"]
    S7 -- "empty rest before rest 3: same" --> S2["suffix 2: c"]
```

Notice that no letters are compared at all. Every decision uses only the given order. Now write the letters at their positions: position 1 a, 2 c, 3 b, 4 a, 5 b, 6 b, 7 c. The string is `acbabbc`.

#### Algorithm

1. Read the order. Start with the letter `a` for the first suffix.
2. For each pair of neighbours a, b: find the index of a + 1 and the index of b + 1 in the order. For n + 1, the empty suffix, the index is 0.
3. If the first index is larger, go to the next letter.
4. If this is behind `z`, print `-1`. Otherwise write the letter at position b.

#### Why it is correct

**The decisions are forced.** Let a stand directly before b in the order. Its letter can't be larger than the letter of b. If both letters are equal, then the suffixes are x + (suffix a + 1) and x + (suffix b + 1). The first one is smaller only if suffix a + 1 is smaller than suffix b + 1. So if the rests are in the wrong order, *every* valid string has a larger letter at b.

**The result is valid.** I show: if a stands anywhere before b in the order, then suffix a of my string is smaller than suffix b.

- Along the order, my letters never go down. If the letter of a is smaller, the claim is true.
- If both letters are equal, all suffixes between a and b in the order have this letter too. So for each pair of neighbours on the way, the rests were in the right order. All these steps together say that a + 1 comes before b + 1. It remains to show that suffix a + 1 is really smaller than suffix b + 1 in my string.
- If a + 1 is n + 1, this rest is empty, and it is smaller. b + 1 can't be n + 1, because nothing comes before the empty suffix.
- Otherwise, it is the same question for two shorter suffixes. I repeat the argument. The suffixes get shorter in each step, so this ends at a different letter or at the empty suffix.

**`-1` is right.** The program goes to a new letter only when every valid string must have a larger letter there. If this happens 26 times, every valid string has at least 27 different letters. So none exists over a–z.

#### Dry run

Example 2, `3 1 4 2`.

| Pair | Rests | Index of the rests in the order | Decision | Written |
|---|---|---|---|---|
| start: 3 | | | first letter | `a` at 3 |
| 3, 1 | 4, 2 | 3, 4 | 3 < 4: same letter | `a` at 1 |
| 1, 4 | 2, empty | 4, 0 | 4 > 0: next letter | `b` at 4 |
| 4, 2 | empty, 3 | 0, 1 | 0 < 1: same letter | `b` at 2 |

The string is `abab`.

#### Java code

```java title="Approach 2: decide each pair, and search for the rests"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] order = new int[n + 1];                       // order[1..n]; places count from 1
        for (int j = 1; j <= n; j++) {
            in.nextToken();
            order[j] = (int) in.nval;
        }

        char[] answer = new char[n];
        char letter = 'a';
        for (int j = 1; j <= n; j++) {
            if (j > 1) {
                int before = search(order, order[j - 1] + 1), after = search(order, order[j] + 1);
                if (before > after) letter++;               // the rests are in the wrong order
            }
            if (letter > 'z') break;
            answer[order[j] - 1] = letter;
        }
        System.out.println(letter > 'z' ? "-1" : new String(answer));
    }

    /** The index of the suffix in the order. The empty suffix n + 1 is not in the list: 0, before all others. */
    static int search(int[] order, int suffix) {
        for (int j = 1; j < order.length; j++) if (order[j] == suffix) return j;
        return 0;
    }
}
```

The program stops as soon as a 27th letter would be needed.

#### Time complexity

**O(n²)** in the worst case. There are n − 1 pairs and two searches for each, with up to n steps. For the order `n … 2 1` with n = 100,000, the searches read about 10^10 numbers. My laptop needed between 2 and 4.6 seconds for this input. For a random permutation, the program is fast, but only because it finds `-1` after a few dozen pairs.

#### Space complexity

**O(n)** for the order and the answer.

#### The bridge to the next approach

> "The decisions are right, and only the search is slow. I ask the same kind of question 2(n − 1) times: at which index is this number? The order is a permutation. So I can turn it around once while reading: for each suffix, store its index. Then each question is one look into an array."

### Approach 3: Look up the ranks (recommended)

#### What I say out loud

> "While reading, I store the rank of each suffix, which is its index in the order. The empty suffix n + 1 gets the rank 0. Then I go along the order once. If the rank of the first rest is larger than the rank of the second rest, I take the next letter. Otherwise I keep the letter. If I need a letter behind z, the answer is -1."

#### Intuition

The rank array is the inverse of the input. For Example 1:

```text
index j            1   2   3   4   5   6   7
order[j]           4   1   3   5   6   7   2

suffix i           1   2   3   4   5   6   7   8 (empty)
rank[i]            2   7   3   1   4   5   6   0

pair     rests    ranks of the rests    letter of the second suffix
4, 1     5, 2       4 < 7               same     a
1, 3     2, 4       7 > 1               next     b
3, 5     4, 6       1 < 5               same     b
5, 6     6, 7       5 < 6               same     b
6, 7     7, 8       6 > 0               next     c
7, 2     8, 3       0 < 3               same     c
```

Notice the two places with "next". These are the only places where a new letter is needed, so two new letters are the minimum: this order needs exactly three different letters.

#### Algorithm

1. Read `order[1..n]` and set `rank[order[j]] = j`. `rank[n + 1]` stays 0.
2. The letter is `a` at the start.
3. For j from 1 to n: if j > 1 and `rank[order[j - 1] + 1] > rank[order[j] + 1]`, go to the next letter.
4. If the letter is behind `z`, stop and print `-1`.
5. Write the letter at position `order[j]`.

#### Why it is correct

`rank[i]` is exactly the index that Approach 2 searches for, and 0 for the empty suffix. So both programs make the same decisions, and the proof above holds. Here is its short form.

**Invariant:** after step j, the first j suffixes of the order have letters that never go down, and a new letter was only taken where every valid string needs one.

Two ranks are never equal, because a + 1 and b + 1 are different suffixes. So there is no third case.

**The 30-second version to say to the interviewer:**

> "Take two neighbours a and b in the order. If they start with the same letter, the suffixes at a + 1 and b + 1 decide, and the input tells me their order. So I may reuse the letter exactly if the rank of a + 1 is smaller than the rank of b + 1. If not, a larger letter is forced in every solution. So my greedy uses the fewest letters, and if it needs more than 26, the answer is -1. The other direction works by going on to the rests until the letters differ or one suffix is empty. It's one pass, O(n)."

#### Dry run

Example 2, `3 1 4 2`. The ranks of the suffixes 1 to 5 are 2, 4, 1, 3, 0.

| j | Suffix | Pair of rests | Their ranks | Letter | Answer so far |
|---|---|---|---|---|---|
| 1 | 3 | | | `a` | `..a.` |
| 2 | 1 | 4, 2 | 3 < 4 | same: `a` | `a.a.` |
| 3 | 4 | 2, 5 | 4 > 0 | next: `b` | `a.ab` |
| 4 | 2 | 5, 3 | 0 < 1 | same: `b` | `abab` |

#### Java code

```java title="Approach 3: look up the ranks (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] order = new int[n + 1];                       // order[j] = start of the j-th smallest suffix
        int[] rank = new int[n + 2];                        // rank[order[j]] = j; rank[n + 1] = 0: empty suffix
        for (int j = 1; j <= n; j++) {
            in.nextToken();
            order[j] = (int) in.nval;
            rank[order[j]] = j;
        }

        char[] answer = new char[n];
        char letter = 'a';
        for (int j = 1; j <= n; j++) {
            if (j > 1 && rank[order[j - 1] + 1] > rank[order[j] + 1]) letter++;
            if (letter > 'z') break;                        // a 27th letter would be needed
            answer[order[j] - 1] = letter;
        }
        System.out.println(letter > 'z' ? "-1" : new String(answer));
    }
}
```

`rank` has n + 2 places: index 0 is not used, and index n + 1 is for the empty suffix.

#### Time complexity

**O(n)** in the worst case: one loop for reading and one loop with a fixed number of steps. For n = 100,000, the program takes about 0.1 seconds on my laptop, and most of this is the start of the JVM and the reading.

#### Space complexity

**O(n)**: two `int` arrays, less than 1 MB together, and the answer.

## 5. Comparison table

n = length of the string, m = min(n, 26). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all strings | Depends on the place of the first answer | O(m^n · n²) | O(n) |
| 2. Decide pairs, search the rests | O(n²) if an answer exists | O(n²) | O(n) |
| 3. Decide pairs, look up the ranks | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all strings | Needs no idea, follows the statement | Only up to about 7 letters | To test the fast solution |
| 2. Decide pairs, search the rests | Contains the full idea, no second array | 10^10 steps in the worst case | As a step on the way |
| 3. Decide pairs, look up the ranks | One pass, a few lines | You must prove it, the code alone convinces nobody | The answer in an interview |

There is no useful side option here. A method that builds the suffix array of its own answer to check it is possible, but the proof makes it unnecessary.

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code is short, so use the time for the two halves of the proof: a new letter is forced, and the result is valid.

**Is it optimal?** Yes, up to constant factors. In the worst case, a correct program must read all n numbers and write n letters, so Ω(n) is a lower bound. The number of different letters is the smallest possible too.

**When another one is better in practice:** never for this task. Approach 1 is valuable as a test: for every permutation up to n = 6, it finds a string, and it can confirm the fast program.

**Where to stop:** as soon as the ranks are in an array. There is nothing left to save.

## 7. Interview script: code it and test it

### What I say while coding

> "I let positions and ranks count from 1. Then 0 is free for the empty suffix, and it is smaller than all others without a special case."

> "The rank array needs n + 2 places, because I read `rank[n + 1]`."

> "In the loop, I compare the ranks of the rests, not of the suffixes themselves. The ranks of the suffixes are always in order, that's how they were made."

> "I check the letter before I write it. After 26 changes, the letter would be behind z, so I stop."

> "The letter belongs to position `order[j]`, not to position j."

### Testing out loud

**A normal case, Example 1, `4 1 3 5 6 7 2`:** the ranks are 2, 7, 3, 1, 4, 5, 6, 0. The letters along the order are a, a, b, b, b, c, c. It prints `acbabbc`. The sorted suffixes are `abbc`, `acbabbc`, `babbc`, `bbc`, `bc`, `c`, `cbabbc`, with the starts 4, 1, 3, 5, 6, 7, 2. Correct.

**One letter, `1`:** there is no pair. It prints `a`. Correct.

**Two letters:** for `1 2`, the rests are 2 and empty, with the ranks 2 > 0, so it prints `ab`. For `2 1`, the ranks are 0 < 1, so it prints `aa`. Correct.

**`4 3 2 1`:** the pairs of ranks are 0 < 1, 1 < 2, 2 < 3. All letters are the same: `aaaa`. Correct, since shorter suffixes come first.

**`1 2 3 4`:** the pairs of ranks are 2 < 3, 3 < 4, 4 > 0. Only the last letter is new: `aaab`. Correct.

**An order that needs a new letter at each pair, `4 2 1 3 5`:** the pairs of ranks are 5 > 4, 4 > 2, 2 > 1, 1 > 0. It prints `cbdae`. The same pattern with n = 26, `25 23 … 3 1 2 4 … 26`, needs all 26 letters, and the program prints `mnlokpjqirhsgtfuevdwcxbyaz`. With n = 27, `26 24 … 2 1 3 … 27` needs 27 letters, and it prints `-1`. Correct.

**Official tests:** all programs that can finish them pass the 4 CSES tests stored with this site, with n = 7, 12, 100 and 100. Approach 1 can only do the first one. Any valid string is accepted, so my tests don't compare text. They check that the suffixes of the output have the given order. For `-1`, they count the forced new letters. I also ran all permutations up to n = 6 and large inputs with n = 100,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any string, permutation, why `-1` can happen |
| Small examples | 6 min | `4 3 2 1`, `1 2 3 4`, letters never go down |
| The condition | 8 min | Same letter only if the rests are in order; the empty rest |
| Proof | 9 min | Forced letters, valid result, `-1` |
| Code | 5 min | Ranks, one loop |
| Test | 5 min | Example 2, one letter, a case with `-1` |
| Follow-ups | 6 min | Number of solutions, smallest string |
| Reserve | 2 min | |

**Where the time should go:** into the condition and its proof. The code takes five minutes.

**If you get stuck:**

1. Take unlimited letters first. Give each suffix its own letter in the given order. Then ask for each pair whether it can share a letter.
2. Write two suffixes as x + rest and x + rest. The question about the suffixes becomes a question about the rests.
3. If you aren't sure about the empty suffix, test `2 1` and `1 2`. They show that it must count as the smallest one.

## 9. Interviewer challenges

### About the condition

#### You only check neighbours. Why is the whole order right?

**What they are testing:** whether you can go from local decisions to a statement about all pairs.

**How to reason:** the order "smaller than" passes on: if x < y and y < z, then x < z. So neighbours are enough, if their suffixes are really in order. Then show this for one pair.

**What I say:** "For two neighbours with different letters, the order is right at once. With equal letters, it depends on the rests, and I checked that their ranks are in order. But that the ranks are in order doesn't yet mean that the texts are. So I ask the same question for the rests. They are shorter, so after at most n steps I find different letters or an empty suffix."

**Nuance:** the rests need not be neighbours in the order. That's why the proof talks about any two suffixes a before b, and not only about neighbours.

#### Why does the empty suffix have rank 0 and not n + 1?

**What they are testing:** the boundary case.

**How to reason:** compare `a` and `aa`.

**What I say:** "The empty suffix is the beginning of every string, so it is smaller than all of them. In `aa`, suffix 2 is `a` and suffix 1 is `aa`. The first letters are equal, then suffix 2 is over, and it is the smaller one. Rank 0 says exactly this. With rank n + 1, the empty suffix would be the largest, and for `1 2 3 4` the program would print `aaaa`. Its suffix array is `4 3 2 1`."

**Nuance:** a wrong rank can go unnoticed. For `4 3 2 1`, the wrong program prints `bbba`, which happens to be a valid string. `1 2` or `1 2 3 4` shows the bug at once.

### About the answer -1

#### How can you be sure that no other method finds a string when you print -1?

**What they are testing:** whether you can prove that something is impossible.

**How to reason:** show that each new letter of the program is needed in every solution.

**What I say:** "At each new letter, the rests are in the wrong order. With equal letters, the two suffixes would then be in the wrong order as well. So in every valid string, the letter must grow at this pair. Between these places it can't go down. After 26 such places, any valid string has at least 27 different letters."

**Nuance:** so the answer is `-1` exactly if there are 26 or more of these places. For n ≤ 26, there are at most 25 pairs, so an answer always exists.

#### How often is the answer -1?

**What they are testing:** whether you have a feeling for your own condition.

**How to reason:** how likely are the rests in the wrong order for a random permutation?

**What I say:** "About half of the pairs should need a new letter, if the permutation is random. So long random permutations almost never have an answer. I tried 20,000 random permutations each: with n = 40, 10 had no answer, with n = 50 it was 6,214, and with n = 100 all of them."

**Nuance:** real suffix arrays are special. For a random string over a–z with 100,000 letters, the order can always be rebuilt with 26 letters or fewer.

## 10. Follow-up questions the interviewer might ask

**"Print the smallest string in dictionary order."**
The program already does it. Along the order, each letter is as small as the forced places allow, so every position has its smallest possible letter at the same time. I compared this with a search through all strings for all permutations up to n = 6. O(n) time and space.

**"How many strings over a–z have this suffix array?"**
Let d be the number of forced new letters. I choose letters along the order that never go down and must grow at d places. The number is the binomial coefficient of (n + 25 − d) over n, and 0 if d > 25. For Example 2, d = 1, which gives 28 over 4 = 20,475 strings. I checked the formula by counting for n ≤ 5 and up to 4 letters. O(n) time for d; the number itself is large, so it is usually asked modulo a prime.

**"Check whether a given string has a given suffix array, without building one."**
Compute the ranks from the given order. For each pair of neighbours a, b, the letter at a must be smaller, or equal with rank[a + 1] < rank[b + 1]. The proof is the same as here. O(n) time and space.

**"The alphabet has K characters instead of 26."**
Only the limit changes: the answer is `-1` if more than K − 1 new letters are forced. O(n) time and space.

**"Rebuild the string if you also get its letters, but not their places."**
Sort the letters and give the j-th one to position `order[j]`. Then check the string as above. If the check fails, there is no answer, because along the order the letters must be sorted. O(n) time with a counting sort, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking a new letter for every suffix.** This is right for n ≤ 26, so both examples pass. For `27 26 … 1`, it prints `-1`, although `aaa…a` is an answer (verified).
- **Comparing the positions instead of the ranks.** The rule "same letter if a < b" prints `aaaa` for `1 2 3 4` (verified). The numbers in the order say where a suffix starts, not how large it is.
- **Comparing the ranks of a and b themselves.** They are always in order, so the program never takes a new letter: it prints `aaaaaaa` for Example 1 (verified).
- **Expecting the text of the example.** `acbabbc` is as correct as `aybabtu`.

### Implementation mistakes

> [!MISTAKE] Giving the empty suffix the largest rank
> With `rank[n + 1] = n + 1`, Example 2 prints `abaa`. There suffix 4 is `a`, and it is smaller than suffix 3 (verified).

- **Making the rank array too small.** With n + 1 places, reading `rank[n + 1]` ends with an `ArrayIndexOutOfBoundsException` for Example 1 (verified).
- **Writing the letter at position j.** For Example 1, this prints `aabbbcc`, the letters in sorted order (verified). The place is `order[j]`.
- **Forgetting the limit.** Without the last check, the program prints a string with the character `{` for the 27-letter order (verified). It is the character behind `z` in ASCII.
- **Mixing up positions from 0 and from 1.** The input counts from 1, a Java array from 0. Choose one place where you convert.

## 12. Pattern recognition

**The pattern:** rebuild an object from an order. Look at two neighbours in the order and ask what must be true for them. If each answer is forced or free on its own, a greedy walk along the order gives the smallest solution.

**Signals in the problem statement:**

- "Reconstruct", "any of them", "or print -1".
- The input is an order or a permutation.
- There is a limited number of labels, so use as few as possible.
- Comparing two objects leads to comparing two smaller objects of the same kind.

**Related problems in this list:**

- [[cses-finding-patterns|Finding Patterns]]: builds the suffix array, and ranks have the same meaning there.
- [[cses-string-transform|String Transform]]: also rebuilds a string from sorted rows.
- [[nc-alien-dictionary|Alien Dictionary]]: neighbours in a sorted list tell you something about the letters.
- [[nc-candy|Candy]]: give the smallest numbers that satisfy conditions between neighbours.
- [[cses-room-allocation|Room Allocation]]: use as few labels as possible, and prove that fewer can't work.

**Takeaway:** if the first letters are equal, the rests decide, and the input knows the rests. One look-up per pair settles the letter.

## 13. 60-second revision card

**Key insight:** two neighbours a, b in the order may share a letter exactly if rank[a + 1] < rank[b + 1]. Otherwise a new letter is forced.

**Invariant:** along the order, letters never go down, and a new letter is taken only where every valid string needs one.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="Inverse Suffix Array with ranks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] order = new int[n + 1], rank = new int[n + 2];                    // rank[n + 1] stays 0
        for (int j = 1; j <= n; j++) {
            in.nextToken();
            order[j] = (int) in.nval;
            rank[order[j]] = j;
        }
        char[] answer = new char[n];
        int letter = 'a';
        for (int j = 1; j <= n; j++) {
            if (j > 1 && rank[order[j - 1] + 1] > rank[order[j] + 1]) letter++;
            answer[order[j] - 1] = (char) letter;
        }
        System.out.println(letter > 'z' ? "-1" : new String(answer));
    }
}
```

The skeleton checks the limit once at the end. Until then, characters behind `z` may be in the array, but they are never printed.

**Main traps:**

- The empty suffix has rank 0, and the array needs n + 2 places.
- Compare the rests, not the suffixes.
- Write at position `order[j]`.
- `-1` only if more than 26 letters are needed.

**What to say in one breath:** "I store the rank of each suffix, with rank 0 for the empty one. Along the given order, the first letters can't go down. A suffix may reuse the letter of the one before if their rests are in the right order, and I see this from the ranks. Otherwise a larger letter is forced. This uses the fewest letters, so if it needs more than 26, I print -1. It's one pass, O(n)."
