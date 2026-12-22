---
problemId: nc-reorganize-string
title: Reorganize String
source: neetcode
sourceUrl: https://leetcode.com/problems/reorganize-string/
difficulty: medium
patterns: [heap, greedy, counting, strings]
relatedLessons: [a7-priority-queues, a10-heap-greedy, a10-local-vs-global, a1-strings-stringbuilder, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a string `s` of lowercase letters. Put its letters into an order in which no two neighbours are equal. Every letter must be used exactly as often as it appears in `s`.

If there are several such orders, return any of them. If there is none, return the empty string `""`.

**Example 1**

- Input: `s = "aab"`
- Output: `"aba"`
- Why: the two `a`s need something between them, and there is one `b`.

**Example 2**

- Input: `s = "aaab"`
- Output: `""`
- Why: three `a`s have two gaps between them. One `b` cannot fill both.

**What the problem statement guarantees**

- `s` has between 1 and 500 letters.
- All of them are lowercase English letters.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Take the letters of `aaabbcc` and arrange them by hand. Watch how you choose the next letter.
3. Find the smallest string for which no order exists. Then find a rule that tells you in advance.
4. Write a program that builds the answer, and one small method that checks an answer.
5. Try strings in which one letter is exactly at your limit.

> [!HINT] Hint 1: a small nudge
> The order in `s` does not matter, only how often each letter appears. Which letter can get you into trouble?

> [!HINT] Hint 2: the kind of tool you need
> Build the answer from left to right. In each step, choose the letter with the most copies left, but not the one you used a moment ago. A max-heap gives you that letter. The one you used last waits outside for one step.

> [!HINT] Hint 3: almost the whole plan
> You can also avoid the choice altogether. Places 0, 2, 4, … never touch each other. If a letter has at most half of the places, rounded up, write the most frequent letter into 0, 2, 4, …. Then go on with the other letters, one after another, and when the even places are full, continue at 1, 3, 5, ….

**Check yourself before revealing the walkthrough**

- [ ] `aab` works, and `aaab` gives `""`
- [ ] A single letter is returned as it is
- [ ] `abb` works, although its most frequent letter is not the first in the alphabet
- [ ] I can say for which counts no order exists, and why one exists in all other cases
- [ ] My program needs no luck: it never has to take a letter back

## 3. Interview script: understand the problem (≈3 min)

**Me:** I reorder the letters of a string so that no two neighbours are equal. All letters have to be used, right? I can't leave one out.

**Interviewer:** All of them, exactly as often as in the input.

**Me:** And if it's impossible, I return an empty string. The input itself is never empty, so that's a clear signal. If several orders work, is any of them fine?

**Interviewer:** Any of them.

**Me:** Then for testing I should check the properties of my answer, not compare it with one expected string. Let me look at when it's impossible. `aaab`: the three `a`s need at least two separators, and I have one.

**Interviewer:** Can you say that in general?

**Me:** If a letter appears k times, it needs k − 1 other letters between its copies. So k − 1 ≤ n − k, where n is the length. That means k ≤ (n + 1) / 2, so at most half of the places, rounded up. If a letter breaks this, the answer is `""`.

**Interviewer:** And if no letter breaks it?

**Me:** I believe that an order always exists. I don't have a reason yet. The best proof would be a method that always builds one. Let me try `aaabbcc` by hand: `a`, then `b`, then `a` again, because it has the most copies. Then `c`, `a`, `b`, `c`: `abacabc`. That worked.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 500 | Even O(n²) would be fine. Trying all orders is not. |
| Lowercase English letters | 26 counters describe the whole input. |
| Any valid order is accepted | I may choose the order that is easiest to build. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All letters must be used | Leaving out surplus copies is not allowed. That would be a different problem. |
| `""` means "impossible" | I have to detect the case. A shorter string must never come out by accident. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Ties are broken by the alphabet | It isn't required. But then my program gives the same answer every time, and that makes testing easier. |

### Edge cases I will keep in mind

- One letter: `a` stays `a`.
- Two equal letters: `aa` is impossible.
- One letter exactly at the limit: `aab` works, `aaab` has one copy too many.
- The most frequent letter is late in the alphabet: `abb`, `vvvlo`.
- All counts equal: `aabb`.

## 4. Think out loud: from first idea to best solution

> "First idea: fill the places from left to right, and go back when I'm stuck. That finds an order if one exists, but it can take forever. The dead ends come from keeping too many copies of one letter. So I take the letter with the most copies left in each step, and prove that this never gets stuck. A heap is a natural way to get that letter. And then there is a way without any decisions: every second place."

### Approach 1: Fill the places and go back when stuck (only for small inputs)

#### What I say out loud

> "I fill the places from left to right. In each place I try every letter that is left and differs from the one before. If I get stuck, I take the last letter back and try the next one. The first complete string is my answer. If no choice works anywhere, there is no order."

#### Intuition

This is **backtracking**: decide, go on, and undo the decision if it leads nowhere. It needs no insight into the problem, which makes it a good first version and a good test.

Trying letters instead of positions has one advantage. Equal letters are the same choice, so `aab` has two choices for the first place and not three.

#### Algorithm

1. Count the letters.
2. `place(at)`: if `at` is the length, all places are filled: return true.
3. For each letter that is left and differs from `out[at − 1]`: write it, and call `place(at + 1)`. If that returns true, return true. Otherwise take the letter back.
4. If no letter worked, return false.

#### Why it is correct

- **Only valid answers:** a letter is written only if it is left and differs from its neighbour.
- **Cannot miss one:** every possible letter is tried in every place. False is returned only after all of them have failed.

#### Dry run

`aaabbcc`. The counts are the copies left when the call starts.

| Text so far | Left a, b, c | What happens |
|---|---|---|
| (empty) | 3, 2, 2 | try `a` |
| `a` | 2, 2, 2 | try `b` |
| `ab` | 2, 1, 2 | try `a` |
| `aba` | 1, 1, 2 | try `b` |
| `abab` | 1, 0, 2 | try `a` |
| `ababa` | 0, 0, 2 | try `c` |
| `ababac` | 0, 0, 1 | only `c` is left: stuck, **take `c` back** |
| `ababa` | 0, 0, 2 | nothing else to try: stuck, **take `a` back** |
| `abab` | 1, 0, 2 | try `c` instead |
| `ababc` | 1, 0, 1 | try `a` |
| `ababca` | 0, 0, 1 | try `c` |
| `ababcac` | 0, 0, 0 | complete |

The answer is `ababcac`, after 10 calls. The same as a tree, from the place where the paths split:

```mermaid title="Backtracking for aaabbcc, from abab on"
flowchart TD
    A["abab, left: a c c"] -->|"a"| B["ababa, left: c c"]
    A -->|"c"| C["ababc, left: a c"]
    B -->|"c"| D["ababac, left: c"]
    D --> X["stuck: c next to c"]
    C -->|"a"| E["ababca, left: c"]
    E -->|"c"| F["ababcac: complete"]
```

Notice why the left path fails: it used up the last `a` while two `c`s were waiting. After that, nothing could separate them.

#### Java code

```java title="Approach 1: fill the places and go back when stuck (only for small inputs)"
class Solution {
    public String reorganizeString(String s) {
        int[] left = new int[26];
        for (char ch : s.toCharArray()) {
            left[ch - 'a']++;
        }
        char[] out = new char[s.length()];
        return place(left, out, 0) ? new String(out) : "";
    }

    /** Fills out[at..] with the letters that are left. Returns false if that is impossible. */
    private static boolean place(int[] left, char[] out, int at) {
        if (at == out.length) {
            return true;
        }
        for (int c = 0; c < 26; c++) {
            char letter = (char) ('a' + c);
            if (left[c] == 0 || (at > 0 && out[at - 1] == letter)) {
                continue;
            }
            left[c]--;
            out[at] = letter;
            if (place(left, out, at + 1)) {
                return true;
            }
            left[c]++;                           // this choice led nowhere: take the letter back
        }
        return false;
    }
}
```

#### Time complexity

**Exponential in the worst case.** In each place up to 26 letters can be tried. How bad it gets depends on when a mistake shows. I counted calls:

| Input | Length | Calls | Answer |
|---|---|---|---|
| `aabbccddddddd` | 13 | 7,106 | found |
| `aabbccddeeeeeeeee` | 17 | 753,394 | found |
| `aabbccddeefffffffffff` | 21 | 131,431,002 | found |

An order exists in each of these cases. But the last letter has to take every second place, and the code tries `a` first. It learns about the mistake only at the very end. With 500 letters this is hopeless.

#### Space complexity

**O(n)** for the output array and a call stack of n + 1 calls. At most 501 calls are open at once, which is no problem in Java.

#### The bridge to the next approach

> "All three slow inputs have one letter with many copies, and I kept it for later. I always pay for that at the end. So the choice shouldn't follow the alphabet. It should follow the danger: take the letter with the most copies left, unless it was used last. If I can show that this never gets stuck when an order exists, I never have to take a letter back."

### Approach 2: Always take the letter with the most copies left

#### What I say out loud

> "In each step I scan the 26 counts and take the largest one, but not the letter I used last. If the last letter is the only one left, there is no order, and I return the empty string. Otherwise I append it and go on. No backtracking."

#### Intuition

The letter with the most copies is the only one that can become a problem. Using it early lowers its count while there are still other letters to separate its copies.

This is a **greedy** rule: a choice that is never taken back. It needs a proof, and here the proof is short.

#### Algorithm

1. Count the letters. `last = -1`: no letter used yet.
2. For each place: among the letters that are left and are not `last`, pick the one with the largest count.
3. If there is none, return `""`.
4. Append it, lower its count, and set `last`.

#### Why it is correct

The result never has equal neighbours, because `last` is excluded. And if the code returns a string, all n places are filled. It remains to show that it does not get stuck when an order exists.

Let r be the number of letters left. I claim that the following holds before each step, if no count is above the limit at the start:

- every letter except the last one has at most r / 2 copies left, rounded **up**;
- the last letter has at most r / 2 copies left, rounded **down**. It may not start, so it has less room.

**At the start** there is no last letter, and r = n. The first line is the condition from the interview.

**One step keeps it true.** The code takes letter X. Afterwards r − 1 letters are left.

- X is now the last letter. It had at most r / 2 rounded up, and lost one. That is (r − 1) / 2 rounded down.
- The old last letter had at most r / 2 rounded down. That equals (r − 1) / 2 rounded up, which is what it may have now.
- Any other letter Y had at most as many copies as X. Both together have at most r. So Y has at most r / 2, rounded down, and that is again (r − 1) / 2 rounded up.

**So the code is never stuck.** While r > 0, the last letter has at most half of the letters left, rounded down. That is fewer than r. So some other letter is left and can be taken.

This also proves what I only believed before: if no letter has more than half of the places, rounded up, an order always exists.

#### Dry run

`aaabbcc`.

| Place | Left a, b, c | Last | Choice | Why |
|---|---|---|---|---|
| 0 | 3, 2, 2 | none | `a` | most copies |
| 1 | 2, 2, 2 | `a` | `b` | `a` is blocked; `b` and `c` tie, the earlier letter wins |
| 2 | 2, 1, 2 | `b` | `a` | ties with `c` |
| 3 | 1, 1, 2 | `a` | `c` | most copies |
| 4 | 1, 1, 1 | `c` | `a` | ties with `b` |
| 5 | 0, 1, 1 | `a` | `b` | ties with `c` |
| 6 | 0, 0, 1 | `b` | `c` | the only one left |

The answer is `abacabc`. In place 3, the greedy rule takes `c`, because two of them are left. Approach 1 kept both `c`s for the end and got stuck there.

#### Java code

```java title="Approach 2: always take the letter with the most copies left"
class Solution {
    public String reorganizeString(String s) {
        int n = s.length();
        int[] left = new int[26];
        for (char ch : s.toCharArray()) {
            left[ch - 'a']++;
        }
        StringBuilder out = new StringBuilder(n);
        int last = -1;                           // the letter used in the previous place
        for (int at = 0; at < n; at++) {
            int pick = -1;
            for (int c = 0; c < 26; c++) {
                if (c != last && left[c] > 0 && (pick == -1 || left[c] > left[pick])) {
                    pick = c;
                }
            }
            if (pick == -1) {
                return "";                       // only the previous letter is left
            }
            out.append((char) ('a' + pick));
            left[pick]--;
            last = pick;
        }
        return out.toString();
    }
}
```

#### Time complexity

**O(26 · n) = O(n)**: n places with a scan over 26 counters. For n = 500 that is 13,000 checks.

#### Space complexity

**O(26) = O(1)** for the counters. The `StringBuilder` holds the output.

#### The bridge to the next approach

> "For 26 letters this is already fine. But the scan looks at the whole alphabet for one maximum. If the alphabet were large, for example words instead of letters, that scan would be the expensive part. The question 'who has the most?' comes back in every step, with one count changed. That's what a heap is made for."

### Approach 3: Max-heap, and hold the last letter back

#### What I say out loud

> "I put all letters into a max-heap, ordered by copies left. In each step I take the top and append it. I don't put it back at once, because then it could be on top again. I hold it for one step. After the next letter is written, it may go back. At the end I compare the lengths: if letters are missing, no order exists."

#### Intuition

A **max-heap** gives the largest entry and repairs itself in O(log k) steps for k entries. (See [[a7-priority-queues|Priority Queues]].)

The rule "not the letter used last" becomes a place outside the heap. What isn't in the heap can't be chosen.

```text
aaabbcc         heap (copies left)      held outside     text

take a          b2 c2                   a2               a
take b          a2 c2                   b1               ab
take a          c2 b1                   a1               aba
take c          a1 b1                   c1               abac
```

Each line shows the state after the step. In every line, the letter held outside is the last letter of the text.

#### Algorithm

1. Put `{letter, count}` for each letter into the heap. `held` is empty.
2. While the heap is not empty: take the top, append its letter, and lower its count.
3. If `held` has copies left, put it back into the heap. The letter taken in step 2 becomes `held`.
4. When the heap is empty, return the text if it has all n letters, and `""` otherwise.

#### Why it is correct

The heap contains all letters with copies left, except the one used last. So the top is the same choice as in Approach 2, and the proof is the same.

If the heap runs empty, at most `held` has copies left. Then the last letter is the only one, which is exactly the stuck case of Approach 2. The text is too short, and the comparison of the lengths notices it.

#### Dry run

`aaabbcc`.

| Step | Heap before | Taken | Put back | Held after | Text |
|---|---|---|---|---|---|
| 1 | a3, b2, c2 | `a` | nothing | a2 | `a` |
| 2 | b2, c2 | `b` | a2 | b1 | `ab` |
| 3 | a2, c2 | `a` | b1 | a1 | `aba` |
| 4 | c2, b1 | `c` | a1 | c1 | `abac` |
| 5 | a1, b1 | `a` | c1 | a0 | `abaca` |
| 6 | b1, c1 | `b` | nothing, a0 is used up | b0 | `abacab` |
| 7 | c1 | `c` | nothing, b0 is used up | c0 | `abacabc` |

The heap is empty and the text has 7 letters: the answer is `abacabc`.

#### Java code

```java title="Approach 3: max-heap, and hold the last letter back"
import java.util.PriorityQueue;

class Solution {
    public String reorganizeString(String s) {
        int[] count = new int[26];
        for (char ch : s.toCharArray()) {
            count[ch - 'a']++;
        }
        // Entries are {letter, copies left}: most copies on top, ties by letter so that runs are repeatable.
        PriorityQueue<int[]> heap = new PriorityQueue<>((x, y) ->
                x[1] != y[1] ? Integer.compare(y[1], x[1]) : Integer.compare(x[0], y[0]));
        for (int c = 0; c < 26; c++) {
            if (count[c] > 0) heap.add(new int[] {c, count[c]});
        }
        StringBuilder out = new StringBuilder(s.length());
        int[] held = null;                       // the letter used last: it must wait for one step
        while (!heap.isEmpty()) {
            int[] top = heap.poll();
            out.append((char) ('a' + top[0]));
            top[1]--;
            if (held != null && held[1] > 0) {
                heap.add(held);
            }
            held = top;
        }
        return out.length() == s.length() ? out.toString() : "";
    }
}
```

#### Time complexity

**O(n log k)** for k different letters: n steps, each with one removal and at most one insertion. With k ≤ 26, log k is below 5, so this is O(n).

#### Space complexity

**O(k)**, at most 26 entries. The output is not counted.

#### The bridge to the next approach

> "I still make n decisions, one per place. But the proof gave me a simple condition: at most half of the places, rounded up. That is exactly the number of even places 0, 2, 4, …. And two even places are never neighbours. So the most frequent letter fits into them without any decision. Maybe all the others can follow in the same way, one letter after another."

### Approach 4: Fill the even places, then the odd ones (recommended)

#### What I say out loud

> "First I count, and check the largest count against (n + 1) / 2. If it's larger, I return the empty string. Then I write the most frequent letter into places 0, 2, 4 and so on. I go on with the other letters, all copies of one letter in a row, always two places further. When I run past the end, I continue at place 1 with the odd places."

#### Intuition

Neighbours are always one even and one odd place. If all copies of a letter are in even places, they cannot touch. The same is true for odd places.

Only one kind of letter is in danger: a letter that starts in the even places and continues in the odd ones. In the example that happens to `b`:

```text
aaabbcc, n = 7          place   0 1 2 3 4 5 6

most frequent: a a a            a . a . a . .
then b: place 6                 a . a . a . b
        next would be 8 > 6:
        continue at place 1     a b a . a . b
then c: places 3 and 5          a b a c a c b
```

The two `b`s are in places 6 and 1. They are far apart, because `b` started late: the `a`s took the first even places. That is why the most frequent letter must come first.

#### Algorithm

1. Count the letters, and find the letter `top` with the most copies.
2. If it has more than `(n + 1) / 2` copies, return `""`.
3. Write all copies of `top` into places 0, 2, 4, ….
4. Write the other letters, letter by letter, into the next free places. Go up by 2. When the place is n or more, go to 1.

#### Why it is correct

**Every place is used once.** The walk visits all even places and then all odd places. That is n places for n letters.

**No equal neighbours.**

- `top` has at most (n + 1) / 2 copies. There are exactly that many even places, so all its copies are in even places. No two of them touch.
- A letter that lies completely in even or completely in odd places does not touch itself either.
- Take a letter Y that starts in even place p and continues in the odd places. Say it has y copies. `top` has at least y copies, and it came first, so p ≥ 2y. At least one copy of Y is in an even place, so at most y − 1 are in the odd places 1, 3, …. The last of these is at most 2y − 3, and p − (2y − 3) ≥ 3. So Y's even and odd places are at least three apart.

**`""` is right.** With more than (n + 1) / 2 copies, some letter lacks separators, as shown in the interview.

**The 25-second version to say to the interviewer:**

> "Even places never touch each other, and the most frequent letter fits into them, because it has at most half of the places rounded up. The other letters follow in the same walk: even places, then odd places. Only one letter can be split between the two. It starts after the most frequent letter and has no more copies, so its odd places end before its even places begin."

#### Dry run

`aaabbcc`, n = 7. The largest count is 3, and (7 + 1) / 2 = 4, so an order exists.

| Letter | Place | Text (`.` = empty) | Why this place |
|---|---|---|---|
| `a` | 0 | `a......` | the most frequent letter starts |
| `a` | 2 | `a.a....` | two further |
| `a` | 4 | `a.a.a..` | two further |
| `b` | 6 | `a.a.a.b` | two further |
| `b` | 1 | `aba.a.b` | 8 is past the end: the odd places begin |
| `c` | 3 | `abaca.b` | two further |
| `c` | 5 | `abacacb` | two further |

The answer is `abacacb`.

#### Java code

```java title="Approach 4: fill the even places, then the odd ones (recommended)"
class Solution {
    public String reorganizeString(String s) {
        int n = s.length();
        int[] count = new int[26];
        int top = 0;                             // the letter with the most copies
        for (char ch : s.toCharArray()) {
            int c = ch - 'a';
            count[c]++;
            if (count[c] > count[top]) top = c;
        }
        if (count[top] > (n + 1) / 2) {
            return "";                           // more copies than places that do not touch
        }
        char[] out = new char[n];
        int at = fill(out, 0, top, count[top]);  // the most frequent letter must go first
        for (int c = 0; c < 26; c++) {
            if (c != top) at = fill(out, at, c, count[c]);
        }
        return new String(out);
    }

    /** Writes `copies` of letter c into every second place from `at` on; returns the next place. */
    private static int fill(char[] out, int at, int c, int copies) {
        for (int i = 0; i < copies; i++) {
            if (at >= out.length) at = 1;        // the even places are full: go on with the odd ones
            out[at] = (char) ('a' + c);
            at += 2;
        }
        return at;
    }
}
```

#### Time complexity

**O(n)**: one pass to count, and one write per letter. The loop over the alphabet adds 26 steps. Any algorithm has to look at all letters in the worst case, and it has to write n letters. So O(n) is optimal.

#### Space complexity

**O(26) = O(1)** besides the output. The array `out` becomes the answer.

## 5. Comparison table

n = length of `s`, k = number of different letters, at most 26. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fill the places and go back when stuck | depends on the counts; O(n) if no choice is wrong | exponential in n | O(n) call stack |
| 2. Always take the letter with the most copies left | O(26 · n) | O(26 · n) | O(26) |
| 3. Max-heap, and hold the last letter back | O(n log k) | O(n log k) | O(k) |
| 4. Fill the even places, then the odd ones | O(n) | O(n) | O(26) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fill the places and go back when stuck | Needs no idea and no proof | Far too slow, even for some strings with 21 letters | To check the others on small strings |
| 2. Always take the letter with the most copies left | Very short; no container | Scans the alphabet in each step | With a small alphabet, if the idea with the even places does not come |
| 3. Max-heap, and hold the last letter back | Works for any alphabet, and for larger distances with a queue | More moving parts | If the interviewer wants a heap, or asks for distance k |
| 4. Fill the even places, then the odd ones | One pass, no decisions | Easy to break: the most frequent letter must be first | The answer to this exact question |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is linear, needs no container, and its proof takes three sentences.

**A good alternative:** Approach 3. Many interviewers expect the heap here, and it is the version that survives changes of the problem. If you are more certain of it, code it, and mention the even places as the improvement. For 26 letters, the difference in speed does not matter.

**Is it optimal?** Yes. Reading the input and writing the output already take O(n).

**When to stop:** when you have the condition, the construction and the reason for the split letter. The rest of the time belongs to tests at the limit.

## 7. Interview script: code it and test it

### What I say while coding

> "I count the letters, and in the same loop I remember which one has the most copies."

> "The check: more than `(n + 1) / 2` is impossible. I add 1 before dividing, because for odd n the first and the last place can both belong to that letter."

> "Then a small helper, `fill`. It writes all copies of one letter, two places apart, and returns the next place. When it runs past the end, it goes to place 1. That can happen only once, because even and odd places together are n."

> "I call it for the most frequent letter first, and then for all the others. I skip `top` in the loop, so it isn't written twice."

### Testing out loud

**Normal case:** `aaabbcc` gives `abacacb`, as in the table. Three `a`s, two `b`s, two `c`s, and no equal neighbours. Correct.

**One letter:** `a`. The count is 1, the limit is (1 + 1) / 2 = 1. Place 0 is written: `a`. Correct.

**Two equal letters:** `aa`. The count is 2, the limit is 3 / 2 = 1. The result is `""`. Correct.

**At the limit, and one over:** `aab` has two `a`s, and the limit is 2. Places 0 and 2 get `a`, place 1 gets `b`: `aba`. For `aaab` the limit is 5 / 2 = 2, and there are three `a`s: `""`. Correct.

**The most frequent letter is not first:** `abb`. `top` is `b`: places 0 and 2. Then `a` goes to place 1: `bab`. And `vvvlo` becomes `vlvov`. Correct.

**Equal counts:** `aabb`. `a` goes to places 0 and 2, `b` to 1 and 3: `abab`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any order, all letters, `""` for impossible |
| The condition | 4 min | k − 1 gaps, so at most (n + 1) / 2 copies |
| First version in words | 3 min | Backtracking, and why it is slow |
| Greedy with a heap | 7 min | Most copies first, hold the last letter back |
| Even and odd places | 5 min | The construction, and the letter that is split |
| Code | 5 min | Count, check, fill |
| Trace | 4 min | `aab`, `aaab`, `abb` |
| Challenges and follow-ups | the rest, about 14 min | Proofs, distance k |

**Where the time should go:** the condition. It decides when to return `""`, and it is also the key to the last approach.

**If you get stuck:**

1. Solve the hardest legal case first: one letter exactly at the limit, such as `aaabb`. There is only one answer, `ababa`. Its shape shows the even places.
2. If you do not find the construction, code the heap version. It is a complete solution.
3. Write the small checker for an answer. It finds a mistake faster than comparing by eye.

## 9. Interviewer challenges

### About correctness

#### Does the most frequent letter have to go first?

**What they are testing:** whether you know which step of the construction is essential.

**How to reason:** drop the rule and look for a small failure.

**What I say:** "Yes. If I fill in alphabetical order, `abb` goes wrong: `a` takes place 0, the first `b` takes place 2, and the second `b` wraps around to place 1. The result is `abb`, with two `b`s side by side. The letter that wraps around must have started far enough to the right. That's guaranteed only if a letter with at least as many copies stands before it."

**Nuance:** only the first letter matters. The others can follow in any order, so there is no need to sort the counts. The mistake is also easy to miss, since many strings still work by luck: `aabbb` in alphabetical order gives `ababb`, which is wrong, but `aabbccc` gives a valid string.

#### In the heap version, why do you hold the last letter outside?

**What they are testing:** whether you see what the heap would do otherwise.

**How to reason:** put the letter back at once, and run `aab`.

**What I say:** "After the first `a`, both `a` and `b` have one copy left. If `a` goes back at once, it can be on top again, and I'd write `aab`. Held outside, it can't be chosen. It comes back after one other letter, which is the distance I need."

**Nuance:** this idea extends to larger distances. Instead of one held letter, you use a queue of held letters. That leads to [[nc-task-scheduler|Task Scheduler]].

#### How do you know that greedy never gets stuck?

**What they are testing:** whether you can prove a greedy rule, not only state it.

**How to reason:** find a condition that is true at the start and stays true after each step.

**What I say:** "With r letters left, no letter has more than half of r, rounded up, and the last one used has at most half, rounded down. Taking the largest allowed count keeps both true. And the second part means that the last letter is never the only one left. So there is always a next letter."

**Nuance:** the condition is also necessary. If it fails at the start, no algorithm can succeed.

### About complexity

#### Is the heap version O(n) or O(n log n)?

**What they are testing:** whether you know what the heap contains.

**How to reason:** the heap holds different letters, not all n letters.

**What I say:** "The heap has one entry per different letter, so at most 26. The bound is O(n log 26), which is O(n) with a small constant. For an unbounded alphabet with k symbols, it is O(n log k), and in the worst case k is close to n."

**Nuance:** Approach 4 stays O(n) for any alphabet if the counts are in a hash map. Then it is O(n) expected time, assuming the hash codes spread well.

## 10. Follow-up questions the interviewer might ask

**"Equal letters must be at least k places apart."**
Hold back the last k − 1 letters in a queue instead of one. If the heap is empty before all letters are placed, no order exists. O(n log 26) time and O(26) space. With idle slots allowed, this is [[nc-task-scheduler|Task Scheduler]].

**"Two equal neighbours are allowed, but not three."**
The greedy rule stays: take the largest count, unless it would be the third in a row. That is the core of [[nc-longest-happy-string|Longest Happy String]]. O(n) time for a fixed alphabet.

**"Return the alphabetically smallest valid order."**
In each place, try the letters from `a` on. Take the first one after which the condition of Approach 2 still holds for the rest. The check costs 26 steps, so it is O(26² · n) time and O(26) space, without going back.

**"Only tell me whether it is possible."**
Count, and compare the largest count with (n + 1) / 2. O(n) time, O(26) space.

**"The letters arrive as a stream."**
Counting works on a stream, with O(26) memory. The output can start only when the counts are known, because the first place may belong to a letter that has not arrived yet.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Swapping bad neighbours in the given string.** It is unclear when this ends, and a swap can create a new pair elsewhere. Counting first is easier to reason about.
- **Assuming that an order exists.** The case `""` is half of the problem.
- **Sorting all letters by count.** It is not wrong, but only the largest count matters.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Filling the letters in alphabetical order
> `abb` comes back as `abb`, and `aabbb` as `ababb`. Example 1 still works, because `a` happens to be the most frequent letter there.

> [!MISTAKE] Putting the letter back into the heap at once
> `aab` comes back as `aab`. For `aaabbcc` the result starts with `aa`.

> [!MISTAKE] Checking against `n / 2` instead of `(n + 1) / 2`
> For `aab`, 3 / 2 is 1, and two copies seem too many. The code returns `""` although `aba` exists.

- **Returning the text without comparing the lengths** in the heap version: `aaab` gives `aba`, and one letter is lost silently.
- **Continuing at `at − n`** after the even places. That is 1 only for odd n. For even n it is 0, a place that is taken already.

## 12. Pattern recognition

**The pattern:** arrange items so that equal ones keep their distance. The most frequent item limits what is possible. Place it first, or take the largest remaining count in each step.

**Signals in the problem statement:**

- "No two adjacent … are the same", and the order is free.
- "Return any", so you may construct instead of search.
- A small alphabet: the counts describe the input completely.

**Related problems in this list:**

- [[nc-task-scheduler|Task Scheduler]]: a larger distance, and idle slots are allowed.
- [[nc-longest-happy-string|Longest Happy String]]: two in a row are fine, and letters may be left out.
- [[cses-string-reorder|String Reorder]]: the same condition, but the alphabetically smallest order is required.
- [[nc-last-stone-weight|Last Stone Weight]]: take the largest from a heap and put the rest back.

**Takeaway:** find out when the task is impossible. If the condition is "at most half", places 0, 2, 4, … are often the construction that proves it.

## 13. 60-second revision card

**Key insight:** an order exists exactly when no letter has more than (n + 1) / 2 copies. Then the most frequent letter fits into the even places, and all others follow.

**Invariant:** only one letter can be split between even and odd places, and its two parts are at least three places apart.

**Complexity:** O(n) time, O(26) extra space.

**Code skeleton:**

```java title="Reorganize string: even places, then odd" fragment="public String reorganizeString(String s)"
int n = s.length(), top = 0, at = 0;
int[] count = new int[26];
for (char ch : s.toCharArray()) if (++count[ch - 'a'] > count[top]) top = ch - 'a';
if (count[top] > (n + 1) / 2) return "";
char[] out = new char[n];
for (int i = -1; i < 26; i++) {
    int c = i < 0 ? top : i;                 // round -1: the most frequent letter
    while (count[c]-- > 0) {
        if (at >= n) at = 1;
        out[at] = (char) ('a' + c);
        at += 2;
    }
}
return new String(out);
```

**Main traps:**

- The most frequent letter goes first.
- The limit is `(n + 1) / 2`.
- After the even places, continue at 1.
- In the heap version, hold the last letter back for one step.

**What to say in one breath:** "If a letter has more than half of the places, rounded up, it's impossible. Otherwise I write the most frequent letter into places 0, 2, 4, then the other letters into the remaining even places and on into the odd ones. Even places never touch, and the one letter that wraps around is far enough away. That's O(n)."
