---
problemId: cses-longest-common-subsequence
title: Longest Common Subsequence
source: cses
sourceUrl: https://cses.fi/problemset/task/3403
difficulty: medium
patterns: [dp, 2d-dp, sequences, memoization, reconstruction]
relatedLessons: [a11-lcs, a11-2d-dp, a11-subsequences, a11-memoization, a9-subsets, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get two arrays of whole numbers, a with n elements and b with m elements. A subsequence of an array is what remains after you delete some elements, or none. The order of the others stays, and there may be gaps between them. Find a longest sequence that is a subsequence of both arrays. Print its length, and then the sequence itself. If several sequences have the largest length, any of them is accepted.

**Example 1** (the CSES example)

- Input, three lines: `8 6`, then `3 1 3 2 7 4 8 2`, then `6 5 1 2 3 4`
- Output: `3`, then `1 2 4`
- Why: 1, 2, 4 appear from left to right in both arrays. No sequence of length 4 does. The sequence `1 3 4` is also a correct answer.

**Example 2** (an extra example)

- Input: `3 3`, then `1 2 3`, then `1 3 2`
- Output: `2`, then `1 2`
- Why: 1, 2 is in both arrays, and so is 1, 3. All three values together are not possible, because 2 and 3 have a different order in the two arrays.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 1000.
- All values are between 1 and 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Many problems about two texts or two lists start from the idea behind this one, so take your time.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 1 by hand. How can you be sure that there is no answer of length 4?
3. Look only at the last element of each array. What can you say if they are equal? What if they are not?
4. Write a solution that is right for small arrays. Print its questions and look for repetitions.
5. Make it fast enough for 1000 elements on each side. Then make it print the sequence, not only the length.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Compare the last elements of the two arrays. If they are different, can both of them be the last element of the common sequence?

> [!HINT] Hint 2: the kind of tool you need
> After every decision you have the beginning of a and the beginning of b left. Two lengths describe the question completely. There are about a million such pairs, so store one answer for each pair in a table.

> [!HINT] Hint 3: almost the whole plan
> Let `best[i][j]` be the answer for the first i elements of a and the first j of b. Equal last elements: one more than `best[i-1][j-1]`. Different ones: the larger one of `best[i-1][j]` and `best[i][j-1]`. Then start in the last corner and repeat the decisions backwards to collect the elements.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives the length 3, and my sequence really is in both arrays
- [ ] The arrays `1` and `2` give the length 0 and no elements
- [ ] The arrays `7 7 7` and `7 7` give 2, not 3
- [ ] My sequence is printed from left to right, not backwards
- [ ] I can explain why equal last elements may always be paired

## 3. Interview script: understand the problem (≈4 min)

**Me:** I want a sequence that I can find in both arrays from left to right. Do the elements have to be neighbours?

**Interviewer:** No. Gaps are allowed, in both arrays.

**Me:** In my example by hand, I have 1 2 3 and 1 3 2. Both 1 2 and 1 3 have length 2. Which one should I print?

**Interviewer:** Either one.

**Me:** Good. Can a value appear more than once?

**Interviewer:** Yes. Your answer may also contain a value more than once, if both arrays do.

**Me:** So each position can be used once, not each value. Let me test a quick idea: I go through a, and take every element that I can still find in b behind the last one I took.

```text
a:   3   1   2
b:   1   2   3

take 3:  it is at the end of b, so nothing can follow      length 1
skip 3:  then 1 and 2 both fit                             length 2
```

**Me:** So the quick idea fails. Taking 3 was possible, but it used up the whole of b. I have to compare "take" with "skip".

**Interviewer:** Right. And what do you print if there is nothing in common?

**Me:** The length 0, and then no elements. I would print an empty line. Is that fine?

**Interviewer:** Yes.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 1000 | An array has up to 2^1000 subsequences. But there are only about 10^6 pairs of a position in a and a position in b. |
| Values up to 10^9 | I can compare values, but I can't use them as an array index. They fit into an `int`. |
| Both arrays have at least one element | Empty arrays only appear as smaller questions inside my solution. |
| Time limit 1 s | One small step for each of the 10^6 pairs is no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Gaps are allowed | This is about subsequences, not about blocks of neighbours. |
| Any longest sequence is accepted | If two choices are equally good, I may take either. |
| Values can repeat | I pair positions. Each position is used at most once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For the length 0, I print an empty second line | The statement doesn't show this case. |
| The sequence itself is wanted, not its positions | The output has values only. |

### Edge cases I will keep in mind

- Nothing in common: `1` and `2`, length 0.
- Equal arrays: `5 6 7 8` twice, length 4.
- Opposite order: `1 2 3 4` and `4 3 2 1`, length 1.
- Equal values: `7 7 7` and `7 7`, length 2.
- The largest value: `1000000000` and `1 1000000000`, length 1.
- The largest input: 1000 elements in each array.

## 4. Think out loud: from first idea to best solution

> "I could try every subsequence of a and look for it in b. That's right, but there are 2^n. Then I look at the two last elements. If they are equal, I pair them. If not, at least one of them is useless, and I try to drop each one. That gives a recursion, and its questions are described by two lengths. So there are only about a million different questions. I store them, first inside the recursion, then in a table. And the table also tells me the sequence, if I walk back through it."

### Approach 1: Try every subsequence of a (too slow)

#### What I say out loud

> "The answer is a subsequence of a. So I build all of them. Each element is kept or not kept. For each candidate, I check if it appears in b from left to right. I remember the longest one that does."

#### Intuition

A subsequence is a list of n yes-or-no decisions. I can write such a list as the bits of a number: bit i is 1 if `a[i]` is kept. The numbers from 0 to 2^n − 1 give all selections. The lesson [[a9-subsets|Subsets]] shows this technique.

To check a candidate, I walk through b once and wait for the next value I need. For the candidate 2 3 and b = 1 3 2:

```text
b:          1     3     2
waiting     2     2     2 found, now waiting for 3
for:                    ... b is over, 3 was not found:  not in b
```

Notice that I take the first place where a value appears. That's safe: an earlier place leaves more of b for the values that follow.

#### Algorithm

1. For every number `selection` from 0 to 2^n − 1, collect the elements of a whose bit is 1.
2. If the list is longer than the best one so far, check if it appears in b.
3. If it does, it is the new best list.
4. Print the length of the best list and its elements.

#### Why it is correct

- **Nothing is missing:** every subsequence of a belongs to one selection of positions, and all selections are tried.
- **Nothing wrong is accepted:** a kept list has the order of a, so it is a subsequence of a. The check makes sure that it is one of b, too.
- **The best is found:** a longer list always replaces a shorter one. The empty list is a legal start with the length 0.

#### Dry run

Example 2: a = 1 2 3, b = 1 3 2.

| `selection` | Kept | Values found in b | Best length | What happened |
|---|---|---|---|---|
| 0 | nothing | 0 of 0 | 0 | not longer than the empty list |
| 1 | 1 | 1 of 1 | 1 | new best: 1 |
| 2 | 2 | 1 of 1 | 1 | not longer |
| 3 | 1 2 | 2 of 2 | 2 | new best: 1 2 |
| 4 | 3 | 1 of 1 | 2 | not longer |
| 5 | 1 3 | 2 of 2 | 2 | also in b, but not longer |
| 6 | 2 3 | 1 of 2 | 2 | not longer, and not in b |
| 7 | 1 2 3 | 2 of 3 | 2 | longer, but not in b |

The code checks a list only if it is longer than the best one, so the selections 0, 2, 4, 5 and 6 don't reach the check. The table shows what it would find. It prints `2` and `1 2`.

#### Java code

```java title="Approach 1: try every subsequence of a (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), m = Integer.parseInt(first.nextToken());
        int[] a = readRow(in, n);
        int[] b = readRow(in, m);

        List<Integer> best = new ArrayList<>();
        for (long selection = 0; selection < 1L << n; selection++) {  // bit i = 1: keep a[i]
            List<Integer> kept = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                if ((selection >> i & 1) == 1) kept.add(a[i]);
            }
            if (kept.size() > best.size() && appearsIn(kept, b)) best = kept;
        }

        StringBuilder out = new StringBuilder().append(best.size()).append('\n');
        for (int value : best) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Can I find all values of `kept` in b, from left to right? */
    static boolean appearsIn(List<Integer> kept, int[] b) {
        int found = 0;
        for (int value : b) {
            if (found < kept.size() && kept.get(found) == value) found++;
        }
        return found == kept.size();
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(2^n · (n + m)).** There are 2^n selections. For each one, I look at n bits and in the worst case at the m elements of b. For n = 20 and m = 20 that's about 40 million small steps. For n = 1000 it's hopeless.

#### Space complexity

**O(n)** for the current list and the best list. The input is not counted.

#### The bridge to the next approach

> "Most candidates have the same beginning, and I check this beginning again and again. I also try long lists although their first two values already fail. Can I decide about one element at a time, and learn something from a comparison? The two last elements look promising: either they can be a pair, or one of them is useless."

### Approach 2: Compare the last elements (too slow)

#### What I say out loud

> "longest(i, j) is the length for the first i elements of a and the first j elements of b. I look at the last element of each. If they are equal, I pair them, and the rest is longest(i − 1, j − 1). If they are different, they can't both be the end of the common sequence. So I drop the last element of a, or the last element of b, and take the better result."

#### Intuition

The beginning of an array is called a **prefix**. The prefix of length i has the first i elements. I put a finger on the last element of each prefix.

```text
equal:                            different:

a:  . . . .  2                    a:  . . . .  3
             |  pair them         b:  . . .    2
b:  . . .    2
                                  A common sequence has ONE last element.
continue with the dots            It can't be 3 and 2 at the same time.
                                  So drop the 3, or drop the 2.
```

This gives a recursion. Here are all its calls for Example 2. The label is (i, j) = length.

```mermaid title="Example 2: calls (first i of a, first j of b)"
flowchart TD
    A["(3, 3) = 2"] -->|drop 3 from a| B["(2, 3) = 2"]
    A -->|drop 2 from b| C["(3, 2) = 2"]
    B -->|pair 2 and 2| D["(1, 2) = 1"]
    C -->|pair 3 and 3| E["(2, 1) = 1"]
    D -->|drop 1 from a| F["(0, 2) = 0"]
    D -->|drop 3 from b| G["(1, 1) = 1"]
    G -->|pair 1 and 1| H["(0, 0) = 0"]
    E -->|drop 2 from a| I["(1, 1) = 1, again"]
    E -->|drop 1 from b| J["(2, 0) = 0"]
    I -->|pair 1 and 1| K["(0, 0) = 0, again"]
```

Notice `(1, 1)`. It is asked on two different ways: one that has paired the 2, and one that has paired the 3. The question that is left is the same.

The recursion gives a length. To get the elements, I start at (n, m) again and follow the decisions: a pair goes into the answer, and otherwise I go to the side with the larger length.

#### Algorithm

1. `longest(i, j)`: if i or j is 0, return 0.
2. If `a[i - 1] == b[j - 1]`, return `longest(i - 1, j - 1) + 1`.
3. Otherwise return the larger one of `longest(i - 1, j)` and `longest(i, j - 1)`.
4. Start with i = n and j = m. While both are above 0: collect an equal pair and lower both, or lower the one whose removal keeps the larger length.
5. Turn the collected list round and print it.

The element number i is stored at index i − 1, because Java counts from 0.

#### Why it is correct

- **An empty prefix** has nothing in common with anything, so the length is 0.
- **Different last elements:** a common sequence has one last element. It is not equal to both of them. So at least one of the two elements is not used as the end, and then it isn't used at all, because nothing comes after it. Dropping it loses nothing. I don't know which one it is, so I try both.
- **Equal last elements, value v:** pairing them is never a mistake. Take any longest common sequence of the two prefixes. If it doesn't end with v, I could add v at the end and it would be longer, which is impossible. So it ends with v. The v can be moved to the last position in both arrays, since that's behind everything else. What comes before is a common sequence of the shorter prefixes, and it should be as long as possible.
- **The walk** only repeats decisions that lead to the full length. So it collects exactly that many elements.

#### Dry run

Example 2. The table shows the finished calls in which both prefixes have elements, in the order in which they finish.

| Finished call | Last elements | Calculation | Returns |
|---|---|---|---|
| `longest(1, 1)` | 1 and 1 | pair: 0 + 1 | 1 |
| `longest(1, 2)` | 1 and 3 | larger one of 0 and 1 | 1 |
| `longest(2, 3)` | 2 and 2 | pair: 1 + 1 | 2 |
| `longest(1, 1)`, second time | 1 and 1 | pair: 0 + 1 | 1 |
| `longest(2, 1)` | 2 and 1 | larger one of 1 and 0 | 1 |
| `longest(3, 2)` | 3 and 3 | pair: 1 + 1 | 2 |
| `longest(3, 3)` | 3 and 2 | larger one of 2 and 2 | 2 |

With the 4 calls for an empty prefix, that's 11 calls for the length. Now the walk:

| (i, j) | Last elements | Without a's / without b's | Decision |
|---|---|---|---|
| (3, 3) | 3 and 2 | 2 / 2 | equal, so I go up: drop 3 from a |
| (2, 3) | 2 and 2 | | collect 2 |
| (1, 2) | 1 and 3 | 0 / 1 | drop 3 from b |
| (1, 1) | 1 and 1 | | collect 1, then i = 0: stop |

The list 2, 1 is turned round. The program prints `2` and `1 2`.

#### Java code

```java title="Approach 2: compare the last elements (only for small arrays)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static int[] a, b;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), m = Integer.parseInt(first.nextToken());
        a = readRow(in, n);
        b = readRow(in, m);

        // Walk back from the end and collect the common elements.
        List<Integer> common = new ArrayList<>();
        int i = n, j = m;
        while (i > 0 && j > 0) {
            if (a[i - 1] == b[j - 1]) {                     // this pair is in the answer
                common.add(a[i - 1]);
                i--;
                j--;
            } else if (longest(i - 1, j) >= longest(i, j - 1)) {
                i--;                                        // nothing is lost without a[i - 1]
            } else {
                j--;                                        // nothing is lost without b[j - 1]
            }
        }
        Collections.reverse(common);                        // they were found from right to left

        StringBuilder out = new StringBuilder().append(common.size()).append('\n');
        for (int value : common) out.append(value).append(' ');
        System.out.println(out);
    }

    /** The length of the longest common subsequence of the first i elements of a and the first j of b. */
    static int longest(int i, int j) {
        if (i == 0 || j == 0) return 0;                     // an empty part has nothing in common
        if (a[i - 1] == b[j - 1]) return longest(i - 1, j - 1) + 1;
        return Math.max(longest(i - 1, j), longest(i, j - 1));
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**Exponential**, at most O(2^(n + m)). The worst case is two arrays with nothing in common, because then every call makes two more calls. I counted the calls for the length: 503 for n = m = 5, 369,511 for n = m = 10, and 80,233,199 for n = m = 14. The walk calls the same method again, so it is slow too: for Example 2, there are 24 calls with it. The three counts fit the formula 2 · C(n + m, n) − 1, where C(n + m, n) is the number of ways to mix n steps of one kind with m of the other. For n = m = 20 the formula gives about 2.8 · 10^11.

#### Space complexity

**O(n + m)** for the call stack. Each call shortens a prefix, so at most n + m calls are open. The collected list has at most min(n, m) elements.

#### The bridge to the next approach

> "`(1, 1)` was asked twice in a tiny example. In general I have an enormous number of calls, but a call has only two numbers: i up to 1000 and j up to 1000. That's a million different questions. I'll write each answer down."

### Approach 3: Store the answer for each pair of lengths

#### What I say out loud

> "The result depends on i and j, and on nothing else. How I got there doesn't matter. So (i, j) is my state. I add a table memo with one place for each pair, and −1 means 'not known yet'."

#### Intuition

A recursion that remembers its results is called **[[a11-memoization|memoization]]**. [[cses-dice-combinations|Dice Combinations]] introduces it with one number. The **state** is the information I need to go on. Here it's two numbers, because the two arrays get shorter independently of each other.

How do I know that two numbers are enough? The elements behind position i in a and behind position j in b are already decided. They only added pairs behind everything that is still open. So they can't disturb the rest.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns, filled with −1.
2. `remember(i, j)`: return 0 if i or j is 0. Return `memo[i][j]` if it is known.
3. Otherwise work it out as in Approach 2, store it, and return it.
4. Walk back as in Approach 2, now with `remember`.

#### Why it is correct

It is the calculation of Approach 2. A stored number belongs to the same i and j, so it is what a new calculation would give. A real length is never −1, so the mark can't be confused with a result.

#### Dry run

Example 2.

| Moment | Last elements | Effect |
|---|---|---|
| (1, 1) | 1 and 1 | store 1 |
| (1, 2) | 1 and 3 | store 1 |
| (2, 3) | 2 and 2 | store 2 |
| (1, 1) again | | **read 1** |
| (2, 1) | 2 and 1 | store 1 |
| (3, 2) | 3 and 3 | store 2 |
| (3, 3) | 3 and 2 | store 2 |

There are 10 calls instead of 11, and 6 stored pairs out of 9. That's a small gain here. For n = m = 14 with nothing in common, it's 393 calls instead of 80,233,199. The walk is the same as before, but it only reads stored numbers.

#### Java code

```java title="Approach 3: store the answer for each pair (only for small inputs in the browser)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int UNKNOWN = -1;
    static int[] a, b;
    static int[][] memo;                                    // memo[i][j]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), m = Integer.parseInt(first.nextToken());
        a = readRow(in, n);
        b = readRow(in, m);
        memo = new int[n + 1][m + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);

        // Walk back from the end and collect the common elements.
        List<Integer> common = new ArrayList<>();
        int i = n, j = m;
        while (i > 0 && j > 0) {
            if (a[i - 1] == b[j - 1]) {                     // this pair is in the answer
                common.add(a[i - 1]);
                i--;
                j--;
            } else if (remember(i - 1, j) >= remember(i, j - 1)) {
                i--;                                        // nothing is lost without a[i - 1]
            } else {
                j--;                                        // nothing is lost without b[j - 1]
            }
        }
        Collections.reverse(common);                        // they were found from right to left

        StringBuilder out = new StringBuilder().append(common.size()).append('\n');
        for (int value : common) out.append(value).append(' ');
        System.out.println(out);
    }

    /** The length for the first i elements of a and the first j of b. Works out each pair once. */
    static int remember(int i, int j) {
        if (i == 0 || j == 0) return 0;
        if (memo[i][j] != UNKNOWN) return memo[i][j];       // asked before
        if (a[i - 1] == b[j - 1]) {
            memo[i][j] = remember(i - 1, j - 1) + 1;
        } else {
            memo[i][j] = Math.max(remember(i - 1, j), remember(i, j - 1));
        }
        return memo[i][j];
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(n · m).** Each pair is worked out at most once and makes at most two calls. For two arrays of 1000 elements with nothing in common, I counted 2,000,001 calls and 1,000,000 stored pairs. The walk has at most n + m steps.

#### Space complexity

**O(n · m)** for the table: 1001 · 1001 `int` values of 4 bytes, about 4 MB. The call stack was 2,000 calls deep in the test with nothing in common, which is n + m. My JVM could do that. The JavaScript version on this page has less room for nested calls, so the largest inputs are left out for this version.

#### The bridge to the next approach

> "The question (i, j) needs (i − 1, j − 1), (i − 1, j) and (i, j − 1). All three are earlier if I go row by row, from left to right. So two loops can fill the table. No recursion, no −1, and I can check the whole thing on paper."

### Approach 4: Fill the table and walk back (recommended)

#### What I say out loud

> "best[i][j] is the length for the first i elements of a and the first j of b. Row 0 and column 0 are 0, because an empty prefix has nothing in common. If the two last elements are equal, I take the entry diagonally above plus one. If not, I take the larger one of the entry above and the entry on the left. The answer is in the last corner. From there I walk back and collect the pairs."

#### Intuition

Filling a table from small questions to large ones is called **[[a11-tabulation|tabulation]]**. Each entry reads up to three neighbours:

```text
            j - 1        j
        +----------+----------+
 i - 1  | diagonal |  above   |     equal:      diagonal + 1
        +----------+----------+     different:  max(above, left)
 i      |   left   |    ?     |
        +----------+----------+
```

Here is the full table for the CSES example. The marked entries are the way back. Round brackets are pairs that go into the answer.

```text
              b:        6    5    1    2    3    4
              j:   0    1    2    3    4    5    6
i = 0              0    0   [0]   0    0    0    0
i = 1   a: 3       0    0   [0]   0    0    1    1
i = 2   a: 1       0    0    0   (1)  [1]   1    1
i = 3   a: 3       0    0    0    1    1   (2)   2
i = 4   a: 2       0    0    0    1    2   [2]   2
i = 5   a: 7       0    0    0    1    2   [2]   2
i = 6   a: 4       0    0    0    1    2    2   (3)
i = 7   a: 8       0    0    0    1    2    2   [3]
i = 8   a: 2       0    0    0    1    2    2   [3]
```

Read the marks from the bottom right to the top left. The value stays the same on a step up or to the left: nothing was lost by dropping that element. It falls by one on every pair. So there are exactly three pairs: 4, 3 and 1. In the right order that's `1 3 4`. The CSES example prints `1 2 4`, and both are correct.

#### Algorithm

1. Make a table with n + 1 rows and m + 1 columns, all 0.
2. For i from 1 to n, for j from 1 to m:
   - if `a[i - 1] == b[j - 1]`, set `best[i][j] = best[i - 1][j - 1] + 1`;
   - otherwise set it to the larger one of `best[i - 1][j]` and `best[i][j - 1]`.
3. Start at (n, m). While i and j are above 0: collect an equal pair and go diagonally, or go up if the entry above is at least as large as the one on the left, or go left.
4. Turn the list round. Print its size and its elements.

#### Why it is correct

**Invariant:** when the loops have finished the entry (i, j), it is the length of a longest common subsequence of the first i elements of a and the first j of b.

- Row 0 and column 0 are right, since one prefix is empty.
- The three entries that are read lie in the row above, or to the left in the same row. So they are finished, and they are right.
- The rule is the one from Approach 2: equal last elements may always be paired. Of two different last elements, at least one is unused.

**The walk is right**, because of a second invariant: the number of collected elements plus `best[i][j]` is always `best[n][m]`. A pair adds one to the list and lowers the entry by one. A step up or to the left goes to an entry with the same value. The walk ends in row 0 or column 0, where the entry is 0. Then the list has the full length.

**The 25-second version to say to the interviewer:**

> "I compare the last elements of two prefixes. If they are equal, they can be the last pair, and I add one to the result for both prefixes without them. If they are different, one of them is not used, so I take the better result of dropping either. That's a table with n times m entries. The way back through the table repeats the decisions, and every diagonal step gives me one element of the answer."

#### Dry run

Example 2, filling the table.

| Entry | Last elements | Read | Result |
|---|---|---|---|
| (1, 1) | 1 = 1 | diagonal 0 | 1 |
| (1, 2) | 1 ≠ 3 | above 0, left 1 | 1 |
| (1, 3) | 1 ≠ 2 | above 0, left 1 | 1 |
| (2, 1) | 2 ≠ 1 | above 1, left 0 | 1 |
| (2, 2) | 2 ≠ 3 | above 1, left 1 | 1 |
| (2, 3) | 2 = 2 | diagonal 1 | 2 |
| (3, 1) | 3 ≠ 1 | above 1, left 0 | 1 |
| (3, 2) | 3 = 3 | diagonal 1 | 2 |
| (3, 3) | 3 ≠ 2 | above 2, left 2 | 2 |

The walk: (3, 3) goes up, (2, 3) collects 2, (1, 2) goes left, (1, 1) collects 1. The program prints `2` and `1 2`.

#### Java code

```java title="Approach 4: fill the table and walk back (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), m = Integer.parseInt(first.nextToken());
        int[] a = readRow(in, n);
        int[] b = readRow(in, m);

        int[][] best = new int[n + 1][m + 1];               // best[i][j]: first i of a, first j of b
        for (int i = 1; i <= n; i++) {                      // row 0 and column 0 stay 0
            for (int j = 1; j <= m; j++) {
                if (a[i - 1] == b[j - 1]) {
                    best[i][j] = best[i - 1][j - 1] + 1;    // the pair ends the subsequence
                } else {
                    best[i][j] = Math.max(best[i - 1][j], best[i][j - 1]);
                }
            }
        }

        // Walk back from the end and collect the common elements.
        List<Integer> common = new ArrayList<>();
        int i = n, j = m;
        while (i > 0 && j > 0) {
            if (a[i - 1] == b[j - 1]) {                     // this pair is in the answer
                common.add(a[i - 1]);
                i--;
                j--;
            } else if (best[i - 1][j] >= best[i][j - 1]) {
                i--;                                        // nothing is lost without a[i - 1]
            } else {
                j--;                                        // nothing is lost without b[j - 1]
            }
        }
        Collections.reverse(common);                        // they were found from right to left

        StringBuilder out = new StringBuilder().append(common.size()).append('\n');
        for (int value : common) out.append(value).append(' ');
        System.out.println(out);
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(n · m).** The two loops make n · m steps, at most 10^6, with one comparison and at most one maximum each. By the rough rule of 10^8 simple steps per second, that's about a hundredth of a second. The walk adds at most n + m steps, because each step lowers i or j.

#### Space complexity

**O(n · m)**: 1001 · 1001 `int` values, about 4 MB. The limit is 512 MB. The list and the output need O(min(n, m)).

#### The bridge to the next approach

> "For these limits I'm done. But suppose the arrays had 100,000 elements each. Then the table would need 40 GB. The length alone needs only the row above, so one or two rows. But the walk back needs all rows. Can I find the elements without the table? If I knew where the best way crosses the middle row, I could solve the two halves separately."

### Alternative: Split a in the middle, with little memory

#### What I say out loud

> "I split a into two halves. A longest common sequence uses some first part of b for the upper half of a, and the rest of b for the lower half. I try all places to cut b. For that I need only the lengths, and they need only one row. Then I solve both halves in the same way."

#### Intuition

This is known as Hirschberg's algorithm. `before[k]` is the length for the upper half of a with the first k elements of b. `after[k]` is the length for the lower half of a with the other elements of b. The best cut has the largest sum.

```text
a = 1 | 2 3        b = 1 3 2

k (cut in b)      0      1      2      3
before[k]         0      1      1      1      a: 1    with the first k of b
after[k]          1      1      1      0      a: 2 3  with the rest of b
sum               1      2      2      1
                         ^ the first best cut

part 1:  a = 1    with b = 1
part 2:  a = 2 3  with b = 3 2
```

Notice that the elements come out from left to right, so nothing has to be turned round.

#### Algorithm

1. If one part is empty, there is nothing to do.
2. If the part of a has one element, look for it in the part of b. If it's there, it goes into the answer.
3. Otherwise cut a in the middle. Compute `before` from the left with single rows, and `after` from the right.
4. Find the k with the largest `before[k] + after[k]`.
5. Solve the upper half with the first k elements of b, then the lower half with the rest.

#### Why it is correct

A longest common sequence pairs some elements of the upper half of a, and then some of the lower half. The pairs don't cross. So there is a place in b with all partners of the upper half before it and all partners of the lower half behind it. For this place, `before[k] + after[k]` is at least the full length. No sum can be larger, because two common sequences for a cut can be put one behind the other. So the largest sum is the full length, and both parts are smaller problems of the same kind.

#### Dry run

Example 2.

| Part of a | Part of b | `before` | `after` | Effect |
|---|---|---|---|---|
| 1 2 3 | 1 3 2 | 0 1 1 1 | 1 1 1 0 | cut b after 1 element |
| 1 | 1 | | | one element, found: add 1 |
| 2 3 | 3 2 | 0 0 1 | 1 0 0 | sums 1, 0, 1: cut at 0 |
| 2 | nothing | | | nothing to do |
| 3 | 3 2 | | | one element, found: add 3 |

It prints `2` and `1 3`. That's the other correct answer.

#### Java code

```java title="Alternative: split a in the middle, with little memory"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static int[] a, b;
    static List<Integer> common;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), m = Integer.parseInt(first.nextToken());
        a = readRow(in, n);
        b = readRow(in, m);
        common = new ArrayList<>();
        solve(0, n, 0, m);

        StringBuilder out = new StringBuilder().append(common.size()).append('\n');
        for (int value : common) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Adds a longest common subsequence of a[aFrom..aTo) and b[bFrom..bTo) to `common`. */
    static void solve(int aFrom, int aTo, int bFrom, int bTo) {
        if (aFrom == aTo || bFrom == bTo) return;
        if (aTo - aFrom == 1) {                             // one element: is it in this part of b?
            for (int j = bFrom; j < bTo; j++) {
                if (b[j] == a[aFrom]) {
                    common.add(a[aFrom]);
                    return;
                }
            }
            return;
        }
        int middle = (aFrom + aTo) / 2;
        int[] before = fromLeft(aFrom, middle, bFrom, bTo);
        int[] after = fromRight(middle, aTo, bFrom, bTo);
        int cut = 0;                                        // the first `cut` elements go to the upper half
        for (int k = 1; k < before.length; k++) {
            if (before[k] + after[k] > before[cut] + after[cut]) cut = k;
        }
        solve(aFrom, middle, bFrom, bFrom + cut);
        solve(middle, aTo, bFrom + cut, bTo);
    }

    /** row[k] = length for a[aFrom..aTo) and the first k elements of this part of b. */
    static int[] fromLeft(int aFrom, int aTo, int bFrom, int bTo) {
        int width = bTo - bFrom;
        int[] row = new int[width + 1];
        for (int i = aFrom; i < aTo; i++) {
            int[] next = new int[width + 1];
            for (int k = 1; k <= width; k++) {
                next[k] = a[i] == b[bFrom + k - 1] ? row[k - 1] + 1 : Math.max(row[k], next[k - 1]);
            }
            row = next;
        }
        return row;
    }

    /** row[k] = length for a[aFrom..aTo) and this part of b without its first k elements. */
    static int[] fromRight(int aFrom, int aTo, int bFrom, int bTo) {
        int width = bTo - bFrom;
        int[] row = new int[width + 1];
        for (int i = aTo - 1; i >= aFrom; i--) {
            int[] next = new int[width + 1];
            for (int k = width - 1; k >= 0; k--) {
                next[k] = a[i] == b[bFrom + k] ? row[k + 1] + 1 : Math.max(row[k], next[k + 1]);
            }
            row = next;
        }
        return row;
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(n · m).** The first level computes n · m entries. On the next level, the parts of b add up to m again, but each one meets only half as many elements of a. So the levels cost n · m, then a half, a quarter, and so on: together less than 2 · n · m. For two arrays of 1000 elements with nothing in common, I counted 2,000,000 entries.

#### Space complexity

**O(n + m · log n)** for this code. A call keeps its arrays `before` and `after` while the smaller parts are solved, and about log₂ n calls are open at the same time. So at most about 2 · m · log₂ n entries are kept, 20,000 for the limits here. With a little more care (set both arrays to `null` before the smaller calls), it is O(n + m).

## 5. Comparison table

n and m = the lengths of the two arrays. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every subsequence of a | O(2^n · (n + m)) | O(2^n · (n + m)) | O(n) |
| 2. Compare the last elements | exponential | O(2^(n + m)) | O(n + m) call stack |
| 3. Store the answer for each pair | O(n · m) | O(n · m) | O(n · m), 4 MB, and a stack up to n + m deep |
| 4. Table and walk back | O(n · m) | O(n · m) | O(n · m), 4 MB |
| Alternative: split a in the middle | O(n · m) | O(n · m) | O(n + m log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every subsequence | Easy to believe | Hopeless from about 25 elements | As a first idea, and to test other versions |
| 2. Last elements | Contains the whole idea | Asks the same questions again and again | On the way to Approach 3 or 4 |
| 3. Store each pair | Small change to the recursion | Up to 2,000 nested calls | If recursion is easier for you to write |
| 4. Table and walk back | Short, no recursion, easy to print and check | 4 bytes for each pair | The answer here |
| Alternative: split in the middle | No large table | Twice the steps, more code | Long sequences, where the table doesn't fit into memory |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain the rule with the two last elements first, then draw a small table.

**Is it optimal?** For arbitrary values, no method is known that is faster by a real power, such as n^1.9 for n = m. There are faster methods for special inputs, for example if all values are different. For a million pairs, none of that is needed.

**When another one is better in practice:** the alternative, if the table is too large for the memory. Tools that compare files have this problem with long files.

**Where to stop:** when the length and the sequence are printed and tested. If the interviewer asks about memory, say how the table shrinks for the length alone, and mention the split in the middle. Write it only if they want to see it.

## 7. Interview script: code it and test it

### What I say while coding

> "`best[i][j]` talks about the first i and the first j elements. So the table has n + 1 rows and m + 1 columns, and the element number i is `a[i - 1]`."

> "Java fills a new `int` array with 0. So row 0 and column 0 are done."

> "Equal elements: diagonal plus one. Different ones: the larger one of above and left."

> "Now the walk. I start in the last corner. I check for an equal pair first, in the same way as in the loop. Only then I compare above and left."

> "The elements come out backwards, so I turn the list round. Then I print the size of the list. It has to be the same as `best[n][m]`."

### Testing out loud

**A normal case, Example 1:** the last corner is 3. The walk goes up twice, collects 4, goes up twice, collects 3, goes left, collects 1, goes up, and i is 0. It prints `3` and `1 3 4`. Both arrays contain 1, 3, 4 in this order. Correct.

**Nothing in common, `1` and `2`:** the only entry is 0. The walk goes up once and stops. It prints `0` and an empty line. Correct.

**Equal arrays, `5 6 7 8`:** the diagonal is 1, 2, 3, 4. The walk makes four diagonal steps. It prints `4` and `5 6 7 8`. Correct.

**Opposite order, `1 2 3 4` and `4 3 2 1`:** the last corner is 1. The walk goes up three times and collects 1 at (1, 4). It prints `1` and `1`. Correct.

**Equal values, `7 7 7` and `7 7`:** row 1 is 0 1 1, rows 2 and 3 are 0 1 2. The walk collects at (3, 2) and (2, 1), and then j is 0. It prints `2` and `7 7`. Correct: the second array has only two of them.

**The largest value, `1000000000` and `1 1000000000`:** the values are only compared. It prints `1` and `1000000000`. Correct.

**The largest input:** two arrays with 1000 ones. It prints `1000` and a line with 1000 ones. Correct.

**Official tests:** the site stores 10 CSES tests. Approaches 3 and 4 and the alternative give the right length and a valid sequence for all of them. Approaches 1 and 2 were only run on the two tests with one element in each array.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Gaps, repeated values, any answer accepted |
| First ideas | 4 min | Every subsequence; why taking the first match fails |
| The rule | 8 min | Two last elements, and why pairing is safe |
| State and table | 7 min | Draw the table for two arrays of length 3 |
| Code | 7 min | The loops, then the walk |
| Test | 5 min | Nothing in common, equal values, Example 1 |
| Challenges and follow-ups | 9 min | Proof, memory, all values different |
| Reserve | 2 min | |

**Where the time should go:** into the rule for the last elements. The table and the walk are both copies of it.

**If you get stuck:**

1. Write two short arrays below each other and look only at the last elements. Ask what can happen to them.
2. If the length is right but the sequence is wrong, compare the conditions of the walk with those of the loop. They must be the same, in the same order.
3. If you can't manage the walk, print the length first and say so. Then explain the walk on the table you have drawn.

## 9. Interviewer challenges

### About the rule

#### Why is it safe to pair equal last elements? Maybe one of them is needed elsewhere.

**What they are testing:** whether you can prove the central step.

**How to reason:** take a best answer that doesn't do it, and change it without making it shorter.

**What I say:** "Let both prefixes end with v. A longest common sequence must end with v, because otherwise I could add v and make it longer. Now it may use an earlier v in one of the arrays. I move this end to the last position. Nothing else is behind it, so no other pair is disturbed, and the length stays the same. So there is always a best answer with this pair."

**Nuance:** this works because the pair is worth the same, whichever v I use. If pairs had different values, I would have to compare all three possibilities.

#### If the elements are different, why don't you also try to drop both?

**What they are testing:** whether you understand what the entries contain.

**How to reason:** compare `best[i - 1][j - 1]` with its neighbours.

**What I say:** "Dropping both is included. `best[i - 1][j]` has all elements of `best[i - 1][j - 1]` and one more element of b. More elements can't make the result smaller. So the diagonal entry is never larger than the one above, and I don't need it."

**Nuance:** adding it to the maximum would not be wrong, only unnecessary. Reading *only* the diagonal is wrong: for `1` and `1 2 2` the program then prints `0` instead of `1` (verified).

### About the walk

#### If above and left are equal in the walk, does it matter where you go?

**What they are testing:** whether you know what the entries guarantee.

**How to reason:** which value does the neighbour have, compared with the current entry?

**What I say:** "No. The elements are different here, so the current entry is the larger one of the two. If they are equal, both have the value of the current entry. Both ways lead to a full answer. They can be different answers, though. For Example 2, going up gives 1 2. The other order would give 1 3."

**Nuance:** if the task asked for a particular answer, for example the alphabetically smallest one, this choice would matter, and I would need more care.

#### Could you store only the last row and still print the sequence?

**What they are testing:** the difference between a value and the way to it.

**How to reason:** which rows does the walk read?

**What I say:** "Not with this walk. It reads two neighbours in each row it visits, and it can visit all of them. With one row, I only have the length. To get the sequence, I'd store the decisions, two bits for each entry, or I'd split a in the middle and solve the two halves. The second way needs about twice the steps and memory in the order of a few rows."

**Nuance:** at n = m = 1000 the table has 4 MB, so this is a question about larger inputs.

## 10. Follow-up questions the interviewer might ask

**"Only the length is wanted."**
Then one row is enough, and the shorter array should give the columns. O(n · m) time, O(min(n, m)) space. That is the main topic of [[nc-longest-common-subsequence|the LeetCode version]].

**"All values in each array are different."**
Replace every value of a by its position in b, and leave out values that b doesn't have. A common subsequence is now an increasing sequence of positions. So the task becomes a longest increasing subsequence: O(n log n) time after the positions are known, O(n) space. See [[cses-increasing-subsequence|Increasing Subsequence]] and [[cses-permutation-subsequence|Permutation Subsequence]].

**"The common part must be a block of neighbours."**
Let the entry mean "the longest common block that ends exactly here". Equal elements: diagonal plus one. Different ones: 0. The answer is the largest entry anywhere in the table. O(n · m) time, O(m) space with one row.

**"Find the shortest sequence that contains both arrays as subsequences."**
Every shared element is written once instead of twice. So the length is n + m minus the length of a longest common subsequence. For the sequence itself, use the same walk, and also write down the elements that are dropped. O(n · m) time and space.

**"There are three arrays."**
The state gets a third length. Equal last elements in all three: diagonal plus one. Otherwise drop the last element of one of them, three possibilities. O(n · m · k) time and space for lengths n, m and k. With 1000 each, that's 10^9 steps, too slow for one second.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the first element that fits.** For `3 1 2` and `1 2 3` this gives the length 1 instead of 2 (verified).
- **Counting common values.** `1 2 3 4` and `4 3 2 1` have four common values, but the answer is 1. The order matters.
- **Using one position twice.** `7 7 7` and `7 7` give 2.
- **Believing that your output is wrong because it differs from the example.** `1 3 4` is as good as `1 2 4`.

### Implementation mistakes

> [!MISTAKE] The walk goes to the smaller neighbour
> With `best[i - 1][j] <= best[i][j - 1]` as the condition for "up", the program prints `1` and `3` for `3 1 2` and `1 2 3`, instead of `2` and `1 2` (verified). The table is right, but the walk leaves the good path.

- **Not turning the list round.** For Example 2 the program prints `2 1` instead of `1 2` (verified).
- **A table with n rows and m columns.** The row n does not exist, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Comparing two `Integer` objects with `==`.** This compares the objects, not the numbers. By default, Java reuses the objects only for values from −128 to 127. In Approach 1 with `Integer` on both sides, `1000 1000 5` and `1000 9 1000` gave the length 0 instead of 2 (verified). With an `int` on one side, Java compares the numbers.
- **Mixing up lengths and indices.** The element that belongs to row i is `a[i - 1]`.

## 12. Pattern recognition

**The pattern:** dynamic programming over two prefixes. The state is "how much of the first sequence, how much of the second". The decision is about the two last elements. The lessons are [[a11-lcs|Longest Common Subsequence]] and [[a11-2d-dp|2D Dynamic Programming]].

**Signals in the problem statement:**

- Two sequences, and the order inside each one matters.
- "Subsequence", "delete some elements", "align", "how similar are they?".
- The product of the two lengths is small enough for a table, here 10^6.

**Related problems in this list:**

- [[nc-longest-common-subsequence|Longest Common Subsequence (LeetCode)]]: only the length, so it's about memory.
- [[cses-edit-distance|Edit Distance]]: the same table, but each step has a price, and elements can be replaced.
- [[nc-distinct-subsequences|Distinct Subsequences]]: counts instead of maximising.
- [[nc-interleaving-string|Interleaving String]]: two prefixes that build a third text.
- [[cses-permutation-subsequence|Permutation Subsequence]]: all values are different, so there is a much faster way.
- [[cses-increasing-subsequence|Increasing Subsequence]]: one array, and the order of the values matters.

**Takeaway:** look at the two last elements. If they fit together, pair them. If not, one of them is not needed. The way back through the table is the answer.

## 13. 60-second revision card

**Key insight:** equal last elements may always be paired. Of two different last elements, at least one is unused.

**Invariant:** `best[i][j]` is the length for the first i elements of a and the first j of b. In the walk: collected elements + `best[i][j]` = the answer.

**Complexity:** O(n · m) time, about 10^6 steps. O(n · m) space, about 4 MB.

**Code skeleton:**

```java title="Longest common subsequence with the walk back"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // only 2,002 numbers to read
        int n = in.nextInt(), m = in.nextInt();
        int[] a = new int[n], b = new int[m];
        for (int i = 0; i < n; i++) a[i] = in.nextInt();
        for (int j = 0; j < m; j++) b[j] = in.nextInt();
        int[][] best = new int[n + 1][m + 1];
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                best[i][j] = a[i - 1] == b[j - 1] ? best[i - 1][j - 1] + 1
                        : Math.max(best[i - 1][j], best[i][j - 1]);
            }
        }
        StringBuilder line = new StringBuilder();
        for (int i = n, j = m; i > 0 && j > 0; ) {
            if (a[i - 1] == b[j - 1]) {
                line.insert(0, a[i - 1] + " ");             // in front, because I walk backwards
                i--;
                j--;
            } else if (best[i - 1][j] >= best[i][j - 1]) i--;
            else j--;
        }
        System.out.println(best[n][m] + "\n" + line);
    }
}
```

**Main traps:**

- n + 1 rows and m + 1 columns, and `a[i - 1]` for row i.
- In the walk: first check for a pair, then go to the larger neighbour.
- The elements come out backwards.
- The length 0 is a valid answer.

**What to say in one breath:** "I look at the last elements of two prefixes. Equal: pair them and take the diagonal plus one. Different: drop one of them and take the better result. That fills a table of n times m entries. Then I start in the last corner, repeat the decisions, and collect an element at every diagonal step."
