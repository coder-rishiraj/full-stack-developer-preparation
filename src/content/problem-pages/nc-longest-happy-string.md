---
problemId: nc-longest-happy-string
title: Longest Happy String
source: neetcode
sourceUrl: https://leetcode.com/problems/longest-happy-string/
difficulty: medium
patterns: [heap, greedy, dynamic-programming, strings]
relatedLessons: [a7-priority-queues, a10-heap-greedy, a10-local-vs-global, a11-memoization, a1-strings-stringbuilder]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You have `a` copies of the letter `a`, `b` copies of `b`, and `c` copies of `c`. Build the longest string you can from them. One rule applies: no letter may stand three times in a row. So `aa` is fine, and `aaa` is not.

You do not have to use all copies. If several strings have the greatest length, return any of them.

**Example 1**

- Input: `a = 1, b = 1, c = 7`
- Output: `"ccaccbcc"`
- Why: the `a` and the `b` separate the `c`s into three groups of two. The seventh `c` has no place. `"ccbccacc"` is as good.

**Example 2**

- Input: `a = 7, b = 1, c = 0`
- Output: `"aabaa"`
- Why: one `b` separates two groups of `a`. Three `a`s are left over. This is the only answer.

**What the problem statement guarantees**

- 0 ≤ a, b, c ≤ 100.
- a + b + c > 0, so there is at least one letter.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Build the answer for `a = 1, b = 1, c = 7` by hand, letter by letter. Say why you choose each letter.
3. Work out how long the answer can be at most, before you write any code.
4. Write a program and compare the length of its result with your limit.
5. Try cases in which one count is 0.

> [!HINT] Hint 1: a small nudge
> Which copies are in danger of being left over? And what are the other letters good for, seen from there?

> [!HINT] Hint 2: the kind of tool you need
> Build the string from left to right and choose greedily. In each step, take the letter with the most copies left. A max-heap or a comparison of the three counts finds it.

> [!HINT] Hint 3: almost the whole plan
> If the letter with the most copies already stands twice at the end of the string, it is blocked for one step. Then append one copy of the letter with the second most copies, and only one. Stop when no letter is allowed.

**Check yourself before revealing the walkthrough**

- [ ] I get length 8 for (1, 1, 7) and length 5 for (7, 1, 0)
- [ ] (0, 0, 5) gives `cc`, and my program ends
- [ ] (0, 3, 8) gives a string of length 11
- [ ] I can explain why no longer string exists
- [ ] I check the last two letters, not only the last one

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get three counts and build a string from the letters a, b and c. No letter three times in a row. Do I have to use all the copies?

**Interviewer:** No. The counts are upper limits. The string has to be as long as possible.

**Me:** That's a difference to problems where I must place everything. Here I can leave copies out, but I should leave out as few as possible. Is any longest string accepted?

**Interviewer:** Any of them.

**Me:** The statement mentions an empty result. When can that happen? At least one count is positive, so one letter always fits.

**Interviewer:** Then it can't happen. You don't need a special case.

**Me:** Good. Let me do (1, 1, 7). There are many `c`s, so I start with `cc`. A third `c` is not allowed, so I need a separator: `a`. Then `cc` again, then `b`, then `cc`: `ccaccbcc`, eight letters. One `c` is left over.

**Interviewer:** Could another arrangement use it?

**Me:** I have two separators. They make three gaps: before, between and after. Each gap holds at most two `c`s, so at most six. Eight is the maximum. And I see what I must not do: put `a` and `b` side by side. That would waste a gap.

**Interviewer:** And if the counts are closer together?

**Me:** Then I'd expect that everything fits, for example `abcabc`. I'll have to show that.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ a, b, c ≤ 100 | The string has at most 300 letters. Even a table over all three counts is affordable. |
| Counts can be 0 | A letter with count 0 must never be chosen. |
| a + b + c > 0 | The answer has at least one letter. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Copies may be left out | The task is to maximize the length. There is no "impossible". |
| Any longest string is accepted | Ties can be broken as I like. A test must check rules and length, not one expected text. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Ties go to the letter that comes first in the alphabet | It isn't required, but it makes the output repeatable. |

### Edge cases I will keep in mind

- Only one kind of letter: (0, 0, 5) gives `cc`.
- One copy in total: (1, 0, 0) gives `a`.
- One count is far larger than the others: (7, 1, 0).
- Everything fits exactly: (0, 3, 8) gives `ccbccbccbcc`.
- Close counts: (2, 2, 1), all letters are used.

## 4. Think out loud: from first idea to best solution

> "The honest first version tries every string. That grows exponentially. But what can follow depends only on the copies left and on the last two letters, so a table over these states is enough. With counts up to 100 it even runs in time. Then I look at which letter the best strings choose: always the one with the most copies, if it's allowed. If I can prove that, I need no table. A heap finds that letter for any alphabet, and for three letters, three comparisons do."

### Approach 1: Try every happy string (only for small counts)

#### What I say out loud

> "I extend the string letter by letter. In each step I try a, b and c, if a copy is left and it wouldn't be the third in a row. I remember the longest string I ever reach. Then I take the letter back and try the next one."

#### Intuition

This is **backtracking**: choose, go on, undo. Every happy string is reached by exactly one path, so the longest one is found as well. For a = 1, b = 0, c = 3 all paths fit into one picture:

```mermaid title="All happy strings for a = 1, b = 0, c = 3"
flowchart TD
    R["(empty)"] --> A["a"]
    R --> C["c"]
    A --> AC["ac"]
    AC --> ACC["acc"]
    ACC --> X1["accc: not allowed"]
    C --> CA["ca"]
    C --> CC["cc"]
    CA --> CAC["cac"]
    CAC --> CACC["cacc: length 4"]
    CC --> CCA["cca"]
    CC --> X2["ccc: not allowed"]
    CCA --> CCAC["ccac: length 4"]
```

Notice the path that starts with `a`. It uses the only separator at the front, where it separates nothing. Then the third `c` has no place.

#### Algorithm

1. `extend(left, text)`: if `text` is longer than the best string so far, remember it.
2. For each letter with a copy left that does not already stand twice at the end: append it, lower its count, call `extend`, and undo both.
3. Start with the empty text.

#### Why it is correct

- **Only happy strings:** a letter is appended only if it is allowed and a copy is left.
- **No string is missed:** every beginning of a happy string is happy too. So each happy string is reached by adding its letters one at a time.

#### Dry run

a = 1, b = 0, c = 3. The calls in their real order:

| Call | Text | Left a, b, c | Best so far | What happens next |
|---|---|---|---|---|
| 1 | (empty) | 1, 0, 3 | (empty) | try `a` |
| 2 | `a` | 0, 0, 3 | `a` | try `c` |
| 3 | `ac` | 0, 0, 2 | `ac` | try `c` |
| 4 | `acc` | 0, 0, 1 | `acc` | a third `c` is not allowed: undo back to the empty text |
| 5 | `c` | 1, 0, 2 | `acc` | try `a` |
| 6 | `ca` | 0, 0, 2 | `acc` | try `c` |
| 7 | `cac` | 0, 0, 1 | `acc` | try `c` |
| 8 | `cacc` | 0, 0, 0 | `cacc` | nothing left: undo back to `c` |
| 9 | `cc` | 1, 0, 1 | `cacc` | try `a` |
| 10 | `cca` | 0, 0, 1 | `cacc` | try `c` |
| 11 | `ccac` | 0, 0, 0 | `cacc` | length 4 is no improvement |

The answer is `cacc`.

#### Java code

```java title="Approach 1: try every happy string (only for small counts)"
class Solution {
    private String best = "";

    public String longestDiverseString(int a, int b, int c) {
        best = "";
        extend(new int[] {a, b, c}, new StringBuilder());
        return best;
    }

    /** Tries every happy string that starts with `text`; `left` holds the unused copies. */
    private void extend(int[] left, StringBuilder text) {
        int n = text.length();
        if (n > best.length()) {
            best = text.toString();
        }
        for (int x = 0; x < 3; x++) {
            char letter = (char) ('a' + x);
            boolean third = n >= 2 && text.charAt(n - 1) == letter && text.charAt(n - 2) == letter;
            if (left[x] == 0 || third) {
                continue;
            }
            left[x]--;
            text.append(letter);
            extend(left, text);
            text.setLength(n);                   // undo
            left[x]++;
        }
    }
}
```

#### Time complexity

**Exponential.** Each step has up to three choices. I counted the calls: 16 for (1, 1, 1), 271 for (2, 2, 2), 4,225 for (3, 3, 3) and 70,297 for (4, 4, 4). Each time the factor is about 16. For (100, 100, 100) this never ends.

#### Space complexity

**O(L)** for the text and the call stack, where L is the length of the answer. That is at most 301 open calls.

#### The bridge to the next approach

> "Many paths arrive at the same situation. After `abcabc` and after `bacbac`, the same copies are left and the last letter is the same. What can follow is then the same too, but I work it out again for each path. The situation is described by few numbers: the three counts, and how the text ends. So I can compute the best continuation once per situation and store it."

### Approach 2: A table over the copies left

#### What I say out loud

> "The state is: copies left of a, b and c, and the end of the text. The end matters only as 'which letter, and once or twice'. For each state I store how many letters can still follow. Small counts come first, because appending a letter always leads to a state with fewer copies. Then I walk through the table and write the letters down."

#### Intuition

Storing the results of repeated subproblems is called **dynamic programming**. (The lesson [[a11-memoization|Memoization]] explains the idea.)

There are 7 ways in which the text can end: empty, `a`, `aa`, `b`, `bb`, `c`, `cc`. Together with at most 101 values per count, that is 7 · 101³, about 7.2 million states.

#### Algorithm

1. For all i ≤ a, j ≤ b, k ≤ c and each of the 7 ends: look at every allowed letter. The best continuation is 1 + the value of the state after that letter. If no letter is allowed, the value is 0.
2. Start with all copies and the empty end. As long as a letter is allowed, take one with the best value, append it, and go to its state.

#### Why it is correct

What can follow depends only on the state. Every continuation starts with one allowed letter and goes on from a state with one copy less. That state is already computed, since the loops go from small to large counts. So the table holds the greatest lengths. The walk loses nothing, because it takes a letter with the best value in each step.

#### Dry run

a = 1, b = 0, c = 3. The value says how many letters can still follow. The ends `b` and `bb` cannot occur here and are left out.

| Copies left | end empty | end `a` | end `aa` | end `c` | end `cc` |
|---|---|---|---|---|---|
| a 0, c 0 | 0 | 0 | 0 | 0 | 0 |
| a 0, c 1 | 1 | 1 | 1 | 1 | 0 |
| a 0, c 2 | 2 | 2 | 2 | 1 | 0 |
| a 0, c 3 | 2 | 2 | 2 | 1 | 0 |
| a 1, c 0 | 1 | 1 | 0 | 1 | 1 |
| a 1, c 1 | 2 | 2 | 2 | 2 | 2 |
| a 1, c 2 | 3 | 3 | 3 | 3 | 3 |
| a 1, c 3 | 4 | 4 | 4 | 4 | 3 |

For example "a 0, c 3, end empty" is 2: only `cc` can follow, and the third `c` stays.

The walk starts at "a 1, c 3, end empty" with the value 4:

| Text | Value if `a` is next | Value if `c` is next | Choice |
|---|---|---|---|
| (empty) | 1 + 2 = 3 | 1 + 3 = 4 | `c` |
| `c` | 1 + 2 = 3 | 1 + 2 = 3 | `a`, a tie |
| `ca` | no copy left | 1 + 1 = 2 | `c` |
| `cac` | no copy left | 1 + 0 = 1 | `c` |
| `cacc` | no copy left | no copy left | end |

The answer is `cacc`.

#### Java code

```java title="Approach 2: a table over the copies left"
class Solution {
    // How the text ends: 0 = empty, 1 = "a", 2 = "aa", 3 = "b", 4 = "bb", 5 = "c", 6 = "cc".
    private static final int ENDS = 7;

    public String longestDiverseString(int a, int b, int c) {
        // more[i][j][k * ENDS + end]: how many letters can still follow with i, j, k copies left
        int[][][] more = new int[a + 1][b + 1][(c + 1) * ENDS];
        for (int i = 0; i <= a; i++) {
            for (int j = 0; j <= b; j++) {
                for (int k = 0; k <= c; k++) {
                    for (int end = 0; end < ENDS; end++) {
                        int x = bestLetter(more, i, j, k, end);
                        more[i][j][k * ENDS + end] = x == -1 ? 0 : 1 + after(more, i, j, k, end, x);
                    }
                }
            }
        }
        StringBuilder text = new StringBuilder();
        int end = 0;
        int x = bestLetter(more, a, b, c, end);
        while (x != -1) {                        // walk through the table and write the letters down
            text.append((char) ('a' + x));
            end = next(end, x);
            if (x == 0) a--;
            if (x == 1) b--;
            if (x == 2) c--;
            x = bestLetter(more, a, b, c, end);
        }
        return text.toString();
    }

    /** The letter (0, 1, 2) that allows the longest continuation, or -1 if none may follow. */
    private static int bestLetter(int[][][] more, int i, int j, int k, int end) {
        int best = -1;
        for (int x = 0; x < 3; x++) {
            int left = x == 0 ? i : x == 1 ? j : k;
            if (left == 0 || end == 2 * x + 2) {
                continue;                        // no copy left, or it would be the third in a row
            }
            if (best == -1 || after(more, i, j, k, end, x) > after(more, i, j, k, end, best)) {
                best = x;
            }
        }
        return best;
    }

    /** How many letters can follow once letter x has been appended. */
    private static int after(int[][][] more, int i, int j, int k, int end, int x) {
        int to = next(end, x);
        if (x == 0) return more[i - 1][j][k * ENDS + to];
        if (x == 1) return more[i][j - 1][k * ENDS + to];
        return more[i][j][(k - 1) * ENDS + to];
    }

    private static int next(int end, int x) {
        return end == 2 * x + 1 ? 2 * x + 2 : 2 * x + 1;
    }
}
```

#### Time complexity

**O(a · b · c)**, more exactly 7 · (a + 1)(b + 1)(c + 1) states with 3 letters each. For 100 copies of each letter that is about 21.6 million letter checks. By the rough guide of 10^8 simple operations per second, this is fast enough.

#### Space complexity

**O(a · b · c)**: about 7.2 million `int` values, roughly 29 MB.

#### The bridge to the next approach

> "This passes, but it uses millions of states to make 300 decisions. What does the table choose? For (1, 0, 3) it starts with `c`, the letter with the most copies. That fits my feeling from the example: the frequent letter is the one that is left over in the end. So I should use it whenever I can, and spend the others sparingly as separators. If I can prove that this is always right, I don't need the table."

### Approach 3: Greedy with a max-heap

#### What I say out loud

> "I put the three letters into a max-heap, ordered by copies left. In each step I look at the top. If it isn't blocked, I append one copy. If it already stands twice at the end, I take the second letter from the heap and append one copy of that one. Then both go back. If there is no second letter, I'm done."

#### Intuition

A **greedy** rule decides once and never goes back. A **max-heap** gives the largest entry quickly. (See [[a7-priority-queues|Priority Queues]].)

Think of the frequent letter as the content and of the others as separators. For (1, 1, 7):

```text
separators:          a       b
gaps:           [ ]     [ ]     [ ]       2 separators, 3 gaps
filled:         c c  a  c c  b  c c       at most 2 letters per gap

length = 2 separators + 3 gaps * 2 = 8, and one c is left over
```

Appending only **one** separator at a time is important. Two separators in one place would open one gap less.

#### Algorithm

1. Put `{letter, count}` into the heap for each count above 0.
2. While the heap is not empty: take the top.
   - If it would not be the third in a row, append it. Put it back if copies are left.
   - Otherwise, if the heap is empty, stop.
   - Otherwise take the next entry, append one copy, and put it back if copies are left. Put the blocked letter back too.
3. Return the text.

#### Why it is correct

The text is happy, because the third in a row is refused. It remains to show that it is as long as possible.

**The upper limit.** Let X be the letter with the most copies, M of them, and let O be the number of all other copies. The others make at most O + 1 gaps, and each gap holds at most two X. So no happy string is longer than O + min(M, 2 · (O + 1)).

**Greedy reaches it.** Say that at some moment a letter has ℓ copies left, and all other letters together have o. Its *room* is how many copies of it may be appended right now: 0, 1 or 2. The letter **fits** if ℓ ≤ 2 · o + room.

*Case 1: all three letters fit at the start.* Then they fit after every step, too. Say the code appends X.

- X itself: its copies and its room both go down by 1. It still fits.
- Another letter Y now has room 2, and its others are one fewer: its limit is 2 · (o − 1) + 2 = 2 · o. If Y was allowed, it had at most as many copies as X, and X belongs to Y's others. So ℓ ≤ o, and Y fits. If Y was blocked, its room was 0, so it had at most 2 · o copies before. It fits, too.

And the code never stops early. If only a blocked letter were left, it would have o = 0 and room 0. Since it fits, it has 0 copies left. So all copies are used, and nothing can be longer.

*Case 2: one letter X does not fit.* Then it has more copies than all others together. So the code takes X whenever X is allowed, and exactly one separator whenever it is blocked. Neither step makes X fit: appending X lowers its copies and its room by 1, and a separator keeps its limit at 2 · o. So this goes on until all separators are used. The text is two X, a separator, two X, a separator, and so on, with two X at the end. Every gap is full, and that is the upper limit.

#### Dry run

a = 1, b = 1, c = 7.

| Step | Heap before | Top blocked? | Appended | Text |
|---|---|---|---|---|
| 1 | c7, a1, b1 | no | `c` | `c` |
| 2 | c6, a1, b1 | no | `c` | `cc` |
| 3 | c5, a1, b1 | yes | `a`, the next entry | `cca` |
| 4 | c5, b1 | no | `c` | `ccac` |
| 5 | c4, b1 | no | `c` | `ccacc` |
| 6 | c3, b1 | yes | `b` | `ccaccb` |
| 7 | c3 | no | `c` | `ccaccbc` |
| 8 | c2 | no | `c` | `ccaccbcc` |
| 9 | c1 | yes, and the heap is empty | nothing: stop | `ccaccbcc` |

The answer is `ccaccbcc`, with length 8.

#### Java code

```java title="Approach 3: greedy with a max-heap"
import java.util.PriorityQueue;

class Solution {
    public String longestDiverseString(int a, int b, int c) {
        // Entries are {letter, copies left}: most copies on top, ties by letter so that runs are repeatable.
        PriorityQueue<int[]> heap = new PriorityQueue<>((x, y) ->
                x[1] != y[1] ? Integer.compare(y[1], x[1]) : Integer.compare(x[0], y[0]));
        int[] count = {a, b, c};
        for (int x = 0; x < 3; x++) {
            if (count[x] > 0) heap.add(new int[] {'a' + x, count[x]});
        }
        StringBuilder text = new StringBuilder();
        while (!heap.isEmpty()) {
            int[] first = heap.poll();
            if (!wouldBeThird(text, first[0])) {
                use(first, text, heap);
            } else if (heap.isEmpty()) {
                break;                           // nothing can separate the copies that are left
            } else {
                use(heap.poll(), text, heap);    // one letter of the second most frequent kind
                heap.add(first);
            }
        }
        return text.toString();
    }

    private static void use(int[] entry, StringBuilder text, PriorityQueue<int[]> heap) {
        text.append((char) entry[0]);
        entry[1]--;
        if (entry[1] > 0) heap.add(entry);
    }

    private static boolean wouldBeThird(StringBuilder text, int letter) {
        int n = text.length();
        return n >= 2 && text.charAt(n - 1) == letter && text.charAt(n - 2) == letter;
    }
}
```

#### Time complexity

**O(L log k)**, where L is the length of the answer and k the number of different letters. Each step takes out at most two entries and puts at most two back. With k = 3 that is O(L), at most 300 steps.

#### Space complexity

**O(k)**: at most three entries. The text is the output.

#### The bridge to the next approach

> "The heap never has more than three entries. To find the largest of three numbers I don't need a container that reorganizes itself. I can compare them. Then nothing has to be taken out and put back, and the blocked letter is skipped by a condition."

### Approach 4: Greedy with three counts (recommended)

#### What I say out loud

> "I keep the three counts in an array, plus the last letter and how often it stands at the end, once or twice. In each step I go through the three letters. I skip those without copies, and the last one if it already stands there twice. Among the rest I take the largest count. If nothing is allowed, I return the text."

#### Intuition

It is the same greedy rule, seen from the other side. Approach 3 asks: who is the largest, and is it blocked? This version asks: who is the largest among the allowed ones? Then the special case with the second letter disappears.

#### Algorithm

1. `left = {a, b, c}`, `last = -1`, `run = 0`.
2. Find the allowed letter with the most copies left. Allowed means: copies are left, and it is not the case that it is `last` and `run` is 2.
3. If there is none, return the text.
4. Append it and lower its count. If it equals `last`, `run` goes up by 1. Otherwise `run` is 1. Set `last`.
5. Repeat from step 2.

#### Why it is correct

In each step it takes an allowed letter with the most copies left. That is exactly the rule for which Approach 3 has the proof. It ends when no letter is allowed, and each step uses up a copy, so it does end.

**The 30-second version to say to the interviewer:**

> "Let the most frequent letter have M copies and the others together O. The others form at most O + 1 gaps, with at most two copies each. So the length is at most O plus the smaller of M and 2(O + 1). Greedy reaches this. If the frequent letter is too frequent, greedy alternates two of it with one separator, so every gap is full. If it isn't, always lowering the largest count keeps the counts balanced, and in the end nothing is left over."

#### Dry run

a = 1, b = 1, c = 7.

| Left a, b, c | last, run | Allowed | Choice | Text after |
|---|---|---|---|---|
| 1, 1, 7 | none, 0 | a, b, c | `c` | `c` |
| 1, 1, 6 | c, 1 | a, b, c | `c` | `cc` |
| 1, 1, 5 | c, 2 | a, b | `a`, a tie | `cca` |
| 0, 1, 5 | a, 1 | b, c | `c` | `ccac` |
| 0, 1, 4 | c, 1 | b, c | `c` | `ccacc` |
| 0, 1, 3 | c, 2 | b | `b` | `ccaccb` |
| 0, 0, 3 | b, 1 | c | `c` | `ccaccbc` |
| 0, 0, 2 | c, 1 | c | `c` | `ccaccbcc` |
| 0, 0, 1 | c, 2 | none | stop | `ccaccbcc` |

The answer is `ccaccbcc`. The limit was 2 + min(7, 2 · 3) = 8. One `c` stays.

#### Java code

```java title="Approach 4: greedy with three counts (recommended)"
class Solution {
    public String longestDiverseString(int a, int b, int c) {
        int[] left = {a, b, c};
        StringBuilder text = new StringBuilder();
        int last = -1;                           // the letter at the end of the text
        int run = 0;                             // how many times it stands there in a row
        while (true) {
            int pick = -1;
            for (int x = 0; x < 3; x++) {
                boolean allowed = left[x] > 0 && !(x == last && run == 2);
                if (allowed && (pick == -1 || left[x] > left[pick])) {
                    pick = x;
                }
            }
            if (pick == -1) {
                return text.toString();
            }
            text.append((char) ('a' + pick));
            left[pick]--;
            run = pick == last ? run + 1 : 1;
            last = pick;
        }
    }
}
```

#### Time complexity

**O(3 · L) = O(L)**, where L ≤ a + b + c is the length of the answer. For 100 copies of each letter that is about 900 checks, compared with 21.6 million in the table. The output alone has L letters, so nothing can be faster than O(L).

#### Space complexity

**O(1)** besides the output.

## 5. Comparison table

L = length of the answer, at most a + b + c ≤ 300. k = number of different letters, here 3. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every happy string | exponential in L | exponential in L | O(L) |
| 2. A table over the copies left | O(a · b · c) | O(a · b · c) | O(a · b · c) |
| 3. Greedy with a max-heap | O(L log k) | O(L log k) | O(k) |
| 4. Greedy with three counts | O(k · L) | O(k · L) | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every happy string | Needs no idea; correct by its construction | Hopeless beyond about 15 letters | To test the others |
| 2. A table over the copies left | Needs no greedy proof; adapts to other goals, such as values per letter | 29 MB and a lot of index work for a 300-letter answer | If the rules or the goal change so that greedy fails |
| 3. Greedy with a max-heap | Same code for any alphabet | The blocked letter has to be taken out and put back | With many different letters |
| 4. Greedy with three counts | Shortest; no container; no special case for the second letter | Scans all letters in each step | The answer to this question |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, with the argument about the gaps. For three letters a heap is more machinery than the task needs. Say that you know it: "With k letters I'd use a heap, for three I compare."

**If the interviewer wants to see a heap:** give Approach 3. The rule and the proof are the same.

**Is it optimal?** Yes. The length is the greatest possible, and the time is proportional to the length of the output.

**When the table is better:** when letters have different values, or when certain pairs are forbidden. Then "largest count first" has no proof any more.

**When to stop:** after the length matches your limit for one case with leftovers and one without.

## 7. Interview script: code it and test it

### What I say while coding

> "The counts go into an array, so I can loop over the letters and don't have to write three copies of the same condition."

> "`last` is -1 at the start, so no letter is blocked. `run` counts how often `last` stands at the end."

> "In the loop, `allowed` has two parts: a copy is left, and it isn't the last letter with a run of 2. Among the allowed ones I keep the largest count."

> "If `pick` stays -1, nothing can follow, and I return. Otherwise I append, lower the count and update `run`. I update `run` before `last`, because the comparison needs the old value."

### Testing out loud

**Normal case:** (1, 1, 7) gives `ccaccbcc`, as in the table. The limit is 2 + 6 = 8. Correct.

**One kind of letter:** (0, 0, 5). `c`, `c`, then `c` is blocked and nothing else is left: `cc`. The limit is 0 + 2. Correct.

**One copy in total:** (1, 0, 0). `a`, then no copies: `a`. Correct.

**One count far larger:** (7, 1, 0). `a`, `a`, then `a` is blocked: `b`. Then `a`, `a`, and `a` is blocked again: `aabaa`. Three `a`s are left. Correct.

**Everything fits exactly:** (0, 3, 8). The limit is 3 + min(8, 8) = 11. The code gives `ccbccbccbcc`, 11 letters. Correct.

**Close counts:** (2, 2, 1). `a`, then `b` with two copies left, then `a` in a tie, then `b`, then `c`: `ababc`. All five letters are used. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Copies may be left out, any longest string |
| Example and limit | 5 min | (1, 1, 7) by hand, gaps, the formula for the length |
| Slow versions in words | 4 min | All strings, then the table over states |
| Greedy rule | 5 min | Most copies first, one separator when blocked |
| Code | 6 min | One loop with an inner scan of three letters |
| Trace | 5 min | (1, 1, 7), (0, 0, 5), (2, 2, 1) |
| Challenges and follow-ups | the rest, about 17 min | Proof, k letters, runs of other lengths |

**Where the time should go:** the upper limit. It takes two minutes to find. After that you can check every result, and half of the proof is done.

**If you get stuck:**

1. Set one count to 0. With two letters the best pattern is easy to see: `ccbccbcc`.
2. If you cannot prove the greedy rule, describe the table. It is correct without any cleverness, and it is fast enough for 100 copies each.
3. If your result is too short, compare it with the limit and look for two separators side by side.

## 9. Interviewer challenges

### About correctness

#### How do you know that no longer string exists?

**What they are testing:** whether you can prove a maximum with a bound.

**How to reason:** look at the most frequent letter and count the places where it can stand.

**What I say:** "All other letters together are O copies. They cut the string into at most O + 1 gaps, and a gap holds at most two copies of the frequent letter. So the length is at most O plus the smaller of M and 2(O + 1). For (1, 1, 7) that is 8, and my string has 8 letters. The proof for the general case has two parts: either every gap is filled with two, or all copies are used."

**Nuance:** the bound holds for each letter, but only the most frequent one can make it smaller than the total. If M ≤ 2(O + 1), the bound is a + b + c.

#### When the top letter is blocked, why do you append only one copy of the second letter?

**What they are testing:** whether you have a feeling for separators as a scarce resource.

**How to reason:** take a case that fits exactly, and use two separators in one place.

**What I say:** "Take (0, 3, 8). With one `b` per gap I get `ccbccbccbcc`, all 11 letters. If I append two `b`s when `c` is blocked, I get `ccbbccbcc`: 9 letters, and two `c`s are left over. Every separator should open a new gap."

**Nuance:** two equal separators side by side are not always wrong. With close counts, `aabbc` is as long as `ababc`. The rule is only always safe with one at a time.

#### Why always the largest count? What if two counts are equal?

**What they are testing:** whether you know which decisions matter.

**How to reason:** in the proof, look for the place where "largest" is used.

**What I say:** "The proof needs that no allowed letter has more copies than the chosen one. Then the others stay within their limit. With equal counts, both choices satisfy that, so the tie doesn't matter. The strings differ, but the length is the same."

**Nuance:** the first step matters. For (1, 0, 3), starting with `a` leads to `acc`, length 3. Starting with `c` gives length 4.

### About complexity

#### The limits are small. Would the table be an acceptable answer?

**What they are testing:** whether you can judge "good enough" with numbers.

**How to reason:** count the states and compare them with the budget.

**What I say:** "Yes, for 100 copies each. There are 7.2 million states with three letters each, and about 29 MB. With 1000 copies each it would be a thousand times more, and it would no longer work. Greedy needs only one pass over the output, so I'd still give that."

**Nuance:** the table is worth mentioning, because it does not depend on the greedy proof. If the interviewer changes the goal, it is the version that survives.

## 10. Follow-up questions the interviewer might ask

**"Return only the length."**
Use the limit directly: with the largest count M and the sum O of the others, the length is O + min(M, 2 · (O + 1)). O(1) time and space.

**"At most r equal letters in a row, instead of two."**
Block a letter when its run is r. The limit becomes O + min(M, r · (O + 1)). The code changes in one number, and the time stays O(L).

**"There are k different letters."**
Use the heap of Approach 3. O(L log k) time and O(k) space. The proof never uses that there are three letters.

**"All copies must be used. Say if that's impossible."**
Compare M with 2 · (O + 1). If it is larger, it is impossible. Otherwise the greedy string uses everything. With a run of 1 instead of 2, this is [[nc-reorganize-string|Reorganize String]].

**"Return the alphabetically smallest among the longest strings."**
In each step, try the letters from `a` on. Take the first allowed one after which the greatest length can still be reached. The rule "fits" from the proof gives that length without a table: for each letter, o + min(ℓ, 2 · o + room), and the smallest of the three values counts. O(L) time for three letters, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating it like a problem where everything must be used.** Leftovers are normal here, and there is no "impossible".
- **Alternating all three letters from the start.** That spends separators early. When one count is large, they are missing later.
- **Trusting greedy without a check.** Compute the limit for your example and compare the length.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Blocking a letter after one copy instead of two
> (1, 1, 7) gives `cacbc`, 5 letters instead of 8. The string is happy, so a test that checks only the rule does not notice.

> [!MISTAKE] Not putting the blocked letter back into the heap
> (1, 1, 7) gives `ccab`. All remaining `c`s are lost after the first two.

> [!MISTAKE] No check for an empty heap when the top is blocked
> (7, 1, 0) ends with a `NullPointerException`, because `poll()` returns `null`.

- **Appending two separators at once:** (0, 3, 8) gives `ccbbccbcc`, 9 letters instead of 11.
- **Updating `last` before `run`:** then the comparison `pick == last` is always true, and the run is wrong.
- **Choosing a letter with count 0:** the check for copies has to come first. Otherwise the counts become negative.

## 12. Pattern recognition

**The pattern:** build a sequence greedily. Take the item with the largest remaining count, unless a local rule blocks it. Then take the next one.

**Signals in the problem statement:**

- Counts of items and a rule about neighbours, with a free order.
- "Longest" or "any": you may construct the answer.
- One item can be so frequent that the others become separators.

**Related problems in this list:**

- [[nc-reorganize-string|Reorganize String]]: no two equal neighbours, and all letters must be used.
- [[nc-task-scheduler|Task Scheduler]]: equal items need a larger distance, and gaps may stay empty.
- [[nc-last-stone-weight|Last Stone Weight]]: a loop that takes the largest entries from a heap and puts a rest back.
- [[nc-single-threaded-cpu|Single Threaded CPU]]: take the best allowed item, where time decides what is allowed.

**Takeaway:** compute the best possible result first, by counting gaps. Then a greedy construction only has to reach that number, and you can test it against that number.

## 13. 60-second revision card

**Key insight:** the other letters are separators for the most frequent one. O separators give O + 1 gaps with at most two copies each.

**Rule:** append the allowed letter with the most copies left, one copy at a time. A letter is blocked if it stands twice at the end.

**Complexity:** O(L) time for three letters, O(1) extra space. The length is O + min(M, 2(O + 1)).

**Code skeleton:**

```java title="Longest happy string: greedy" fragment="public String longestDiverseString(int a, int b, int c)"
int[] left = {a, b, c};
StringBuilder text = new StringBuilder();
int last = -1, run = 0, pick;
do {
    pick = -1;
    for (int x = 0; x < 3; x++) {
        if (left[x] == 0 || (x == last && run == 2)) continue;
        if (pick == -1 || left[x] > left[pick]) pick = x;
    }
    if (pick != -1) {
        text.append((char) ('a' + pick));
        left[pick]--;
        run = pick == last ? run + 1 : 1;
        last = pick;
    }
} while (pick != -1);
return text.toString();
```

**Main traps:**

- Blocked means twice at the end, not once.
- Append one separator, not two.
- Stop when no letter is allowed, even if copies are left.
- Check the length, not only the rule.

**What to say in one breath:** "I always append the letter with the most copies left, unless it already stands twice at the end. Then I append one copy of the next most frequent letter. The other letters form at most O + 1 gaps with two copies each, and greedy either fills all gaps or uses all copies. That's O(L) time and constant space."
