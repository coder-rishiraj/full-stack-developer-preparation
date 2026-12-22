---
problemId: nc-valid-parenthesis-string
title: Valid Parenthesis String
source: neetcode
sourceUrl: https://leetcode.com/problems/valid-parenthesis-string/
difficulty: medium
patterns: [greedy, stack, dynamic-programming]
relatedLessons: [a10-local-vs-global, a5-parentheses, a5-stack, a11-1d-dp]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a string made of three characters: `(`, `)` and `*`. Each star is a wildcard. You may read it as `(`, as `)`, or as nothing at all, and you decide this for each star separately. Return `true` if some reading turns the string into a valid bracket string, and `false` if none does.

Valid means: every `(` has its own `)` somewhere after it, and every `)` has its own `(` somewhere before it.

**Example 1**

- Input: `s = "(*))"`
- Output: `true`
- Why: read the star as `(`. Then the string is `(())`.

**Example 2**

- Input: `s = "("`
- Output: `false`
- Why: nothing can close the bracket.

**What the problem statement guarantees**

- The string has between 1 and 100 characters.
- It contains only `(`, `)` and `*`.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Without the stars this is an easy exercise. The stars add one difficulty: when you meet one, you cannot know yet what it should be.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve it for strings without stars first. How little do you need to remember?
3. Take `*)(*` and find a reading that works. Then find a reading that fails.
4. Explain why `*(` is `false`, although one star and one bracket are there.
5. Ask yourself what a prefix of the string leaves behind, if you do not decide about its stars.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> For a string without stars, one number describes everything you have read so far: how many brackets are open. What does a star do to that number?

> [!HINT] Hint 2: the kind of tool you need
> With stars, there are several possible numbers at the same time. You do not have to pick one. Keep all of them, and update the whole collection for each character. Write the collection down for `(**)`. What does it look like?

> [!HINT] Hint 3: almost the whole plan
> The possible numbers are always a range without holes. So keep only the smallest and the largest. `(` raises both, `)` lowers both, and a star lowers the smallest and raises the largest. A negative largest means `false`. A negative smallest is set back to 0. At the end, the smallest must be 0.

**Check yourself before revealing the walkthrough**

- [ ] `*)(*` gives `true`, and `*(` gives `false`
- [ ] `())*` gives `false`: a later star cannot repair an earlier `)`
- [ ] `(*)` gives `true` in my program, not only on paper
- [ ] I can explain why the smallest number may be set back to 0, and why that is not cheating
- [ ] I can explain why there are no holes in the range

## 3. Interview script: understand the problem (≈3 min)

**Me:** The string has round brackets and stars. Each star can be an opening bracket, a closing one, or empty. I return whether some choice makes the string valid. Can two stars have different meanings?

**Interviewer:** Yes. Each star is independent.

**Me:** Is it only one type of bracket?

**Interviewer:** Only round ones.

**Me:** Good. Then for a string without stars I don't need a stack. I count the open brackets: plus one, minus one, never below zero, and zero at the end. Do you want to know *which* reading works, or only whether there is one?

**Interviewer:** Only true or false.

**Me:** How long is the string? And can it be empty?

**Interviewer:** Up to 100 characters, and at least one.

**Me:** With 100 stars there are 3 to the 100 readings, so I can't try them all. But n squared or n cubed would be fine. Let me do an example by hand: `*)(*`.

```text
string        *   )   (   *
reading 1     (   )   (   )      valid
reading 2         )   (   )      the first ")" has no partner
reading 3     (   )   (          the last "(" stays open
```

**Me:** So the first star has to be `(`, and the last one has to be `)`. The same character needs different meanings, depending on what is around it.

**Interviewer:** And if there are enough stars, is the answer always true?

**Me:** No, the position counts. In `*(` the star comes too early to close the bracket. A `(` needs its partner on the right.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100, for n characters | Trying all readings is impossible in the worst case. O(n²) and even O(n³) = 10^6 are fast. |
| Only `(`, `)` and `*` | One bracket type. A counter describes the open brackets, no stack of types is needed. |
| A star is `(`, `)` or nothing | It changes the counter by +1, −1 or 0. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each star is read independently | k stars have 3^k readings. |
| Only the yes or no answer is needed | I may forget *how* a state was reached. |
| The string is never empty | No special case. The code would return `true` for it anyway. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Other characters do not occur | The statement says so. My code would read any other character like a star, so I would add a check if the input were not trusted. |

### Edge cases I will keep in mind

- A single star: `*` is valid, read it as nothing.
- A closing bracket first: `)*`.
- A star that comes too early: `*(` and `**((`.
- A closing bracket too many, with a star after it: `())*`.
- Too many opening brackets: `((*`.
- A star that must be an opening bracket: `(*))`.
- Stars on both sides that need different meanings: `*)(*`.

## 4. Think out loud: from first idea to best solution

> "Without stars I count open brackets. With a star the count splits into three. So the first idea is a search with three branches per star, 3 to the k. But many branches arrive at the same count. If I keep the set of possible counts for each position, that's n squared. Then I look at these sets and see that they are ranges. So two numbers are enough. There's also a way with stacks, which decides about a star as late as possible."

### Approach 1: Try three meanings for every star (too slow)

#### What I say out loud

> "I walk through the string with the number of open brackets. For a star I try all three meanings. If the number drops below zero, this branch is dead. At the end it must be zero. That's up to 3 to the k branches for k stars."

#### Intuition

Reading from left to right, the past matters only through one number, `open`: how many `(` still wait for a partner. (See [[a5-parentheses|Parentheses]] for why a counter is enough with one bracket type.)

The method `canFinish(s, i, open)` makes a promise: it says whether the rest of the string, from position i on, can be read so that everything closes, if `open` brackets are open now.

```mermaid title="All readings of *)(*"
flowchart TD
    A["start, open 0"] -->|"star is ("| B["open 1"]
    A -->|"star is nothing"| C["open 0"]
    A -->|"star is )"| X1["open -1: cut"]
    B -->|"read )"| D["open 0"]
    C -->|"read )"| X2["open -1: cut"]
    D -->|"read ("| E["open 1"]
    E -->|"star is ("| F["end, open 2: no"]
    E -->|"star is nothing"| G["end, open 1: no"]
    E -->|"star is )"| H["end, open 0: valid"]
```

Notice that only one of the nine readings survives to the end with 0 open brackets.

#### Algorithm

`canFinish(s, i, open)`:

1. If `open < 0`, return `false`.
2. If the string is finished, return whether `open` is 0.
3. For `(` go on with `open + 1`, for `)` with `open − 1`.
4. For a star, try `open + 1`, then `open`, then `open − 1`. Return `true` as soon as one works.

#### Why it is correct

- **A reading is accepted only if it is valid.** The count never went below 0, so each `)` had a `(` before it. The count is 0 at the end, so no `(` is left over.
- **No reading is missed,** because each star is tried with all three meanings. A branch is only cut when a `)` has no partner. Nothing that comes later can repair this, since the partner would have to be on the left.

#### Dry run

`s = "*)(*"`. The code tries `(` first, so it never visits the other two branches of the first star.

| Call | Position | open | What happens |
|---|---|---|---|
| 1 | 0, `*` | 0 | try it as `(` |
| 2 | 1, `)` | 1 | one bracket closes |
| 3 | 2, `(` | 0 | one bracket opens |
| 4 | 3, `*` | 1 | try it as `(` |
| 5 | end | 2 | not 0, back to position 3 |
| 6 | end | 1 | the star as nothing: not 0, back again |
| 7 | end | 0 | the star as `)`: `true`, and all calls return |

There is no undo step in the code. `open` is a parameter, so each call has its own copy.

#### Java code

```java title="Approach 1: try three meanings for every star (only for small numbers of stars)"
class Solution {
    public boolean checkValidString(String s) {
        return canFinish(s, 0, 0);
    }

    /** Can s[i..] be read so that everything closes, if `open` brackets are open before i? */
    private static boolean canFinish(String s, int i, int open) {
        if (open < 0) {
            return false;                                // a ')' had no partner
        }
        if (i == s.length()) {
            return open == 0;
        }
        char c = s.charAt(i);
        if (c == '(') {
            return canFinish(s, i + 1, open + 1);
        }
        if (c == ')') {
            return canFinish(s, i + 1, open - 1);
        }
        return canFinish(s, i + 1, open + 1)             // '*' as '('
                || canFinish(s, i + 1, open)             // '*' as nothing
                || canFinish(s, i + 1, open - 1);        // '*' as ')'
    }
}
```

#### Time complexity

**O(3ᵏ · n) in the worst case**, for k stars and n characters. Strings with the answer `false` are the bad ones, because no branch can stop early. For k stars followed by one `(` I counted 265 calls for k = 5, 45,318 for k = 10 and 3,104,851 for k = 14. With 100 characters this can never finish.

#### Space complexity

**O(n) auxiliary space** for the recursion: at most n + 1 = 101 calls inside each other.

#### The bridge to the next approach

> "Take three stars. The readings `(`, nothing, nothing and nothing, `(`, nothing both arrive at one open bracket. From there on, their futures are identical, but the search explores both. There are at most n + 1 different counts at each position. So instead of following single readings, I keep the *set* of counts that are possible after each character."

### Approach 2: The set of possible counts

#### What I say out loud

> "I keep a boolean array: is it possible to have exactly j open brackets now? For each character I build the next array from the current one. A star passes each count on to three counts. The answer is whether 0 is possible at the end. That's n squared, about 5,000 steps for 100 characters."

#### Intuition

Reading a character moves every possible count at the same time.

```text
possible counts    0   1   2   3
start              x
after  *           x   x             0 stays, 0 -> 1; 0 -> -1 is not allowed
after  )           x                 1 -> 0; 0 -> -1 is not allowed
after  (               x             0 -> 1
after  *           x   x   x         1 -> 0, 1 -> 1, 1 -> 2
```

This is [[a11-1d-dp|dynamic programming]]: the answers for a shorter prefix are stored, and the next ones are built from them. The search needed one path per reading. The table needs one box per count.

#### Algorithm

1. `possible[0] = true`: nothing read, nothing open.
2. For each character, build a new array `next`. For each possible count j:
   - for `(` or `*`: `next[j + 1] = true`;
   - for `*`: `next[j] = true`;
   - for `)` or `*`, if j > 0: `next[j − 1] = true`.
3. Return `possible[0]`.

#### Why it is correct

**Invariant:** after i characters, `possible[j]` is true exactly if some reading of these i characters never goes below 0 and leaves j brackets open.

The step keeps this. A reading of i + 1 characters is a reading of i characters plus one meaning for the last one, and all its legal meanings are followed. A move to −1 is left out. At the end, 0 open brackets means valid.

#### Dry run

`s = "*)(*"`

| i | Character | Possible counts before | Possible counts after | Why |
|---|---|---|---|---|
| 0 | `*` | {0} | {0, 1} | nothing, or `(`; not `)`, that would be −1 |
| 1 | `)` | {0, 1} | {0} | 1 becomes 0; 0 has no bracket to close |
| 2 | `(` | {0} | {1} | one more is open |
| 3 | `*` | {1} | {0, 1, 2} | all three meanings are legal |

0 is in the last set, so the answer is `true`. For `*(` the sets are {0, 1} and {1, 2}. 0 is missing, so `false`.

#### Java code

```java title="Approach 2: the set of possible counts"
class Solution {
    public boolean checkValidString(String s) {
        int n = s.length();
        boolean[] possible = new boolean[n + 2];         // possible[k]: k open brackets can be reached
        possible[0] = true;
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            boolean[] next = new boolean[n + 2];
            for (int open = 0; open <= i; open++) {
                if (!possible[open]) {
                    continue;
                }
                if (c != ')') {
                    next[open + 1] = true;               // '(' or '*' as '('
                }
                if (c == '*') {
                    next[open] = true;                   // '*' as nothing
                }
                if (c != '(' && open > 0) {
                    next[open - 1] = true;               // ')' or '*' as ')'
                }
            }
            possible = next;
        }
        return possible[0];
    }
}
```

#### Time complexity

**O(n²)** in every case: before character i the count is at most i, so the inner loop has i + 1 steps, n(n + 1) / 2 together. For n = 100 that is 5,050 steps. Creating the arrays costs another n · (n + 2).

#### Space complexity

**O(n) auxiliary space** for two arrays with n + 2 boxes each.

#### The bridge to the next approach

> "This is fast enough for 100 characters. But the table follows readings that nobody needs. Think of how I'd do it by hand: I match the real brackets first, and I touch a star only if a bracket has no partner. So let me postpone the decision about each star. I need to remember which `(` are still open and which stars are unused. And because `*(` is not valid, I need their positions, not only how many there are."

### Approach 3: Two stacks of positions

#### What I say out loud

> "I keep two stacks: positions of open brackets without a partner, and positions of unused stars. A `)` takes a real `(` if there is one, otherwise a star. If there's neither, it's false. At the end, the brackets that are still open need a star *after* them. So I compare the tops: the last bracket with the last star. Linear time and space."

#### Intuition

A star is a joker. In card games you do not play a joker if a normal card will do. Here too: a `)` first takes a real `(`.

At the end some `(` may be left. Each one needs its own star to the right of it. Compare from the right:

```text
string      *   *   (   (   *   *
position    0   1   2   3   4   5

left over   "(" at 2, 3        stars at 0, 1, 4, 5
pair 1      "(" at 3  with the star at 5:  3 < 5, fine
pair 2      "(" at 2  with the star at 4:  2 < 4, fine
rest        stars at 0 and 1 are read as nothing
```

The last bracket has the fewest stars after it. So it is the critical one, and the last star is the best offer for it.

#### Algorithm

1. For each position i:
   - `(`: push i on `opens`;
   - `*`: push i on `stars`;
   - `)`: pop from `opens`. If it is empty, pop from `stars`. If both are empty, return `false`.
2. While both stacks have entries: pop one from each. If the bracket stands after the star, return `false`.
3. Return whether `opens` is empty.

#### Why it is correct

**`true` is only returned for a real solution.** Each `)` got a partner on its left, each `(` got one on its right, and the unused stars are nothing. With one type of bracket this is enough for a valid string.

**No solution is missed.** The code makes three kinds of choices, and each can be defended by an exchange. Take a solution that agrees with the code up to this point.

- **A real `(` before a star.** Suppose the solution gives the star s to this `)`, although the bracket p is available. In the solution, p has a partner q, which is a later `)` or a star. Give p to our `)` instead. If q is a star, then q and s are both free and become nothing. If q is a `)`, it comes later than our `)`, and so later than s. Then s can be its partner. The solution stays valid.
- **The latest `(`, not an earlier one.** Any open `(` serves the `)` equally well. The one that stays behind may need a star on its right. An earlier one has at least as many of them. So keep the earlier ones.
- **Which star for a `)`.** A star is only used when no `(` is open. All `(` that come later stand after all stars seen so far. So these stars can never close them, and it does not matter which of them is used.

In step 2, the last `(` needs a star after it. If the last star does not stand after it, no star does. If it does, using the last star for the last `(` is safe: whatever other bracket was paired with that star stands further left, and can take over the partner of the last bracket.

#### Dry run

`s = "*)(*"`

| i | Character | Action | opens | stars |
|---|---|---|---|---|
| 0 | `*` | remember it | [] | [0] |
| 1 | `)` | no `(` is open, so take the star at 0 | [] | [] |
| 2 | `(` | push 2 | [2] | [] |
| 3 | `*` | push 3 | [2] | [3] |
| end | | pair bracket 2 with star 3: 2 < 3, fine | [] | [] |

`opens` is empty, return `true`. For `*(` the end looks different: bracket 1, star 0, and 1 > 0. Return `false`.

#### Java code

```java title="Approach 3: two stacks of positions"
import java.util.ArrayDeque;
import java.util.Deque;

class Solution {
    public boolean checkValidString(String s) {
        Deque<Integer> opens = new ArrayDeque<>();       // positions of '(' without a partner
        Deque<Integer> stars = new ArrayDeque<>();       // positions of '*' not used yet
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '(') {
                opens.push(i);
            } else if (c == '*') {
                stars.push(i);
            } else if (!opens.isEmpty()) {
                opens.pop();                             // a real '(' first
            } else if (!stars.isEmpty()) {
                stars.pop();                             // this star is read as '('
            } else {
                return false;                            // nothing can open this ')'
            }
        }
        while (!opens.isEmpty() && !stars.isEmpty()) {
            if (opens.pop() > stars.pop()) {
                return false;                            // the last star is before this '('
            }
        }
        return opens.isEmpty();                          // unused stars are read as nothing
    }
}
```

#### Time complexity

**O(n) in the worst case.** Each position is pushed at most once and popped at most once.

#### Space complexity

**O(n) auxiliary space** for the two stacks, at most n entries together.

#### The bridge to the next approach

> "The stacks need memory for each position. Let me go back to the sets of Approach 2: {0, 1}, {0}, {1}, {0, 1, 2}. They have no holes. Is that an accident? A bracket shifts the whole set by one. A star makes it one longer on each side. Neither can create a hole. So I don't need the set. Its smallest and its largest number tell me everything."

### Approach 4: The range of possible counts (recommended)

#### What I say out loud

> "I keep two numbers: the fewest and the most brackets that can be open now. An opening bracket raises both, a closing one lowers both. A star lowers the fewest and raises the most. If the most is negative, there are too many closing brackets for any reading: false. If the fewest is negative, I set it to zero, because those readings are illegal, and the others are still there. At the end the fewest must be zero. One pass, two numbers."

#### Intuition

Here is the string `(*))`. The bar shows all counts that some reading can reach.

```text
open brackets    0   1   2
start            #                low 0, high 0
after  (             #            low 1, high 1
after  *         #   #   #        low 0, high 2   one longer on each side
after  )         #   #            low 0, high 1   shifted, -1 is cut off
after  )         #                low 0, high 0   shifted, -1 is cut off
```

Notice the two last steps. The bar moves to the left and loses the part below 0. The part that is left is what counts.

This is the "greedy" view: do not decide what a star is. Keep the two extreme outcomes, and trust that everything between them is possible as well. That trust needs a proof, and it is below.

Some rules that decide more quickly do not work. I ran each of them:

| Rule | Input | Right answer | The rule says |
|---|---|---|---|
| The difference between the numbers of `(` and `)` is at most the number of stars | `*(` | `false` | `true` |
| Read a star as `)` if a bracket is open, otherwise as `(` | `(*)` | `true` | `false` |
| Two stacks, but let a `)` take a star before a real `(` | `(*)` | `true` | `false` |

#### Algorithm

1. `low = 0`, `high = 0`.
2. For each character:
   - `(`: both plus 1. `)`: both minus 1. `*`: `low` minus 1, `high` plus 1.
   - If `high < 0`, return `false`.
   - If `low < 0`, set `low = 0`.
3. Return whether `low` is 0.

#### Why it is correct

**Invariant:** after each character, the possible counts (the set from Approach 2) are exactly all whole numbers from `low` to `high`.

- **Start:** the set is {0}.
- **After `(`:** every count grows by 1. A range stays a range.
- **After `)`:** every count shrinks by 1. If the range began at 0, the −1 has to go, because no legal reading has a negative count. The rest is still a range, and it begins at 0.
- **After `*`:** each count c gives c − 1, c and c + 1. For the range from `low` to `high` that is every number from `low − 1` to `high + 1`. No hole can appear, because the triples of neighbouring counts overlap. Again, −1 is removed.

So setting `low` to 0 is not a repair of a wrong value. It removes the readings that already failed. The next smallest count is 0, and it is in the set because the set has no holes. If `high` is negative, the whole set is gone, and the answer is `false`.

At the end, a valid reading exists exactly if 0 is in the set. The range contains 0 exactly if `low` is 0.

**The 20-second version to say to the interviewer:**

> "I track the set of possible open counts. A bracket shifts the set, and a star extends it by one on both sides. So it's always a range without holes, and two numbers describe it. Negative counts are illegal, so I cut the range at zero. If nothing is left, it's false. At the end I ask whether zero is in the range."

#### Dry run

`s = "*)(*"`

| i | Character | low, high before the cut | high < 0? | low after the cut | Range |
|---|---|---|---|---|---|
| 0 | `*` | −1, 1 | no | 0 | 0..1 |
| 1 | `)` | −1, 0 | no | 0 | 0..0 |
| 2 | `(` | 1, 1 | no | 1 | 1..1 |
| 3 | `*` | 0, 2 | no | 0 | 0..2 |

`low` is 0, return `true`. The last column is the same as the sets in Approach 2.

#### Java code

```java title="Approach 4: the range of possible counts (recommended)"
class Solution {
    public boolean checkValidString(String s) {
        int low = 0;                                     // fewest open brackets possible
        int high = 0;                                    // most open brackets possible
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            low += c == '(' ? 1 : -1;                    // '*' as ')' gives the fewest
            high += c == ')' ? -1 : 1;                   // '*' as '(' gives the most
            if (high < 0) {
                return false;                            // too many ')' for every reading
            }
            low = Math.max(low, 0);                      // a count below 0 is not allowed
        }
        return low == 0;                                 // 0 open brackets is one of the options
    }
}
```

#### Time complexity

**O(n) in the worst case**: one pass with a fixed number of steps per character. For n = 100 that is nothing. The same code would handle 10^7 characters in a fraction of a second by the rough guide of 10⁸ simple steps per second.

#### Space complexity

**O(1) auxiliary space**: two numbers.

## 5. Comparison table

n = number of characters, at most 100. k = number of stars. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try three meanings for every star | exponential if the answer is `false` | O(3ᵏ · n) | O(n) recursion |
| 2. The set of possible counts | O(n²) | O(n²) | O(n) |
| 3. Two stacks of positions | O(n) | O(n) | O(n) |
| 4. The range of possible counts | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try three meanings for every star | Follows the statement word by word | Useless for many stars | As the first sentence, or as a judge in tests |
| 2. The set of possible counts | Needs no trick; can also count the readings | More work than needed | If no greedy idea comes to mind; n = 100 allows it |
| 3. Two stacks of positions | Tells which star becomes what | Needs positions and a second phase; the proof has several cases | If a valid reading must be printed |
| 4. The range of possible counts | Shortest code, two numbers | Needs the argument about holes | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, with the sentence "a bracket shifts the range, a star extends it on both sides, so there are no holes".

**Is it optimal?** Yes. In the worst case a correct algorithm must look at essentially every character, since one changed bracket can change the answer. So O(n) time cannot be improved, and neither can O(1) space.

**When another one is better in practice:**

- You must show a valid reading: Approach 3 knows the partner of every bracket.
- You must count the valid readings: Approach 2 with numbers instead of `true` and `false`.

**When to stop:** after Approach 4. If you do not find it, stop at Approach 2 or 3. Both are complete solutions for 100 characters.

## 7. Interview script: code it and test it

### What I say while coding

> "`low` and `high` are the fewest and the most brackets that can be open. Both start at 0."

> "`low` goes up only for a real opening bracket. For a closing bracket and for a star it goes down. `high` is the mirror image: it goes down only for a real closing bracket."

> "First I check `high < 0`. Then no reading is left, and I return false right here. A later character can't repair it."

> "Then I cut `low` at 0. I do it after every character, not only at the end."

> "I return `low == 0`. I don't look at `high` here. It only tells me what else would be possible."

### Testing out loud

**Normal case:** `*)(*`. Ranges 0..1, 0..0, 1..1, 0..2. `low` is 0: `true`. Correct.

**A single star:** `*`. −1..1 becomes 0..1. `true`. Correct.

**A closing bracket first:** `)*`. After `)` both are −1. `high < 0`, return `false` at once. Correct.

**A star too early:** `*(`. 0..1, then 1..2. `low` is 1: `false`. Correct.

**Two stars too early:** `**((`. 0..1, 0..2, 1..3, 2..4. `low` is 2: `false`. Correct.

**A closing bracket too many:** `())*`. 1..1, 0..0, then −1 for both. `false`. The star at the end is never read. Correct.

**Too many opening brackets:** `((*`. 1..1, 2..2, 1..3. `low` is 1: `false`. Correct.

**A star that must open:** `(*))`. 1..1, 0..2, then −1..1 becomes 0..1, then −1..0 becomes 0..0. `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Independent stars, one bracket type, only yes or no |
| Without stars | 2 min | One counter, two conditions |
| Correct but slow | 3 min | Three branches per star, 3 to the k |
| Improve | 6 min | Set of counts; write the sets down for a small string |
| See the range | 4 min | No holes; two numbers |
| Code | 4 min | One loop |
| Trace | 5 min | `*)(*`, `*(`, `())*` |
| Challenges and follow-ups | the rest, about 18 min | Why cut at 0, print a reading, more bracket types |

**Where the time should go:** into the step from the set to the range. If you write the sets on the board, you will see it. If you only think about it, it feels like magic.

**If you get stuck:**

1. Solve the version without stars out loud. The counter is the start of every solution here.
2. Ask what the two or three possible counts are after the first star. Write them down as a set. Go on.
3. If the range does not convince you, code the set. It is correct for the given limits, and you can improve it later.
4. If you prefer stacks, test `*(` early. It shows that you need positions.

## 9. Interviewer challenges

### About the range

#### Why may you set `low` to 0? Isn't that hiding an error?

**What they are testing:** whether you know what the number means, or only remember the line.

**How to reason:** say which readings are responsible for the −1. What happens to them, and which ones remain?

**What I say:** "A `low` of −1 comes from a reading in which a closing bracket has no partner. That reading is dead. But `high` is still 0 or more, so others are alive. Since the counts have no holes, the smallest one that is alive is 0. For example, in `(*)` the star read as `)` would lead to −1 after the last bracket. The star read as nothing gives 0, and that's the answer."

**Nuance:** without the cut, `*(` ends with `low` = 0 and returns `true`. The dead reading `)(` was counted as if its −1 and +1 cancelled out.

#### How do you know that every number between `low` and `high` can be reached?

**What they are testing:** the central step of the proof.

**How to reason:** go through the three characters, and look for a way to create a hole.

**What I say:** "By induction. In the beginning there's one number. A bracket moves all numbers by one, so no hole appears. A star turns c into c − 1, c, and c + 1. If c and c + 1 were possible, their results overlap. So the new set goes from low − 1 to high + 1 without a gap. Removing −1 only shortens it at the end."

**Nuance:** this depends on the star being allowed to be *nothing*. If it had to be a bracket, each star would change the count by exactly one. Then only every second number would be possible: all even, or all odd. The range idea still works, but the cut has to be different (see the first follow-up).

### About the decision

#### Why do you check only `high < 0` inside the loop, and `low == 0` only at the end?

**What they are testing:** whether you can tell a condition for every prefix from a condition for the whole string.

**How to reason:** ask for each one whether later characters can still fix the problem.

**What I say:** "If `high` is negative, every reading of this prefix has a closing bracket without a partner. Partners stand on the left, so nothing on the right helps. That's final. If `low` is positive, some brackets are open in every reading so far. A later closing bracket or a star can still close them. So that's only a problem at the end."

**Nuance:** if you test `low < 0` instead of `high < 0`, a single star at the beginning already returns `false`.

#### Is there a solution with a plain counter, without `low` and `high`?

**What they are testing:** flexibility, and whether you see the symmetry of the problem.

**How to reason:** split the two conditions. Are there enough possible openers for the closing brackets? Are there enough possible closers for the opening ones?

**What I say:** "Yes, with two passes. From the left, I count every star as an opening bracket and fail if the count gets negative. That checks that each closing bracket can have a partner. From the right, I count every star as a closing bracket and do the same for the opening ones. If both passes succeed, the answer is true."

**Nuance:** it is not self-evident that two separate checks are enough, because a star might be needed for both. I compared this version with the range for all strings of up to 10 characters, and they agree. In the interview I would present the range, because its proof is complete and short.

## 10. Follow-up questions the interviewer might ask

**"A star must be a bracket now. It can't be empty."**
Each star changes the count by exactly 1, so the possible counts have the same parity: 1, 3, 5 or 0, 2, 4. Keep `low` and `high`, but cut differently: if `low` becomes −1, the next possible count is 1, not 0. If then `low > high`, return `false`. With the old cut, the single star `*` would be accepted. O(n) time, O(1) space.

**"Print a valid reading."**
Use the two stacks. When a star is popped by a `)`, write `(` in its place. When it is paired with a left-over `(`, write `)`. All other stars become nothing. O(n) time, O(n) space.

**"How many readings are valid?"**
Use Approach 2, with a number in each box: the number of readings that lead to this count. Add instead of setting `true`. The numbers grow up to 3^k, so use `BigInteger` or a modulus. O(n²) steps, O(n) boxes.

**"There are three types of brackets, and a star can be any of them."**
One count is not enough any more, since the type of the last open bracket matters. Use a table over all substrings: is `s[i..j]` valid? Either the first character is an empty star, or it is paired with some position m, and the parts inside and after it are valid. O(n³) time and O(n²) space, about 10^6 steps for n = 100.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing totals only.** One star and one `(` in `*(` look balanced. The star stands on the wrong side. The rule based on totals returns `true`.
- **Deciding about a star when you see it.** "Close if something is open" reads the star in `(*)` as `)`. Then the last bracket has no partner, and the result is `false` instead of `true`.
- **Thinking that a later star can save an earlier `)`.** In `())*` it cannot.
- **Using the range without an argument for the missing holes.** It is the one step that an interviewer will ask about.

### Implementation mistakes

> [!MISTAKE] Not cutting `low` at 0
> Without the line, `low` counts dead readings. `*(` ends with `low` = 0 and returns `true`. And `(*)` ends with `low` = −1, which is not 0, so it returns `false`. Both are wrong. Changing the last test to `low <= 0` repairs `(*)`, but `*(` still returns `true`.

- **Leaving out the check `high < 0`.** `())*` returns `true`. After the third character `low` is cut to 0, although no reading is alive.
- **Returning `true` at the end** because `high` never became negative. `((*` returns `true`.
- **Two stacks without comparing positions.** `*(` returns `true`.
- **Comparing the bottoms of the stacks instead of the tops.** For `**(*` it pairs the bracket at 2 with the star at 0 and returns `false`. The star at 3 would have been right.

## 12. Pattern recognition

**The pattern:** follow all possible states at once, and describe them by their extremes. It works if the set of states has no holes, or another shape that a few numbers describe.

**Signals in the problem statement:**

- Wildcards: a character with several meanings, chosen freely.
- Only yes or no is asked, not which choice.
- The state of a fixed choice is one number that changes by small steps.

**Related problems in this list:**

- [[nc-valid-parentheses|Valid Parentheses]]: three bracket types without stars. There the stack is needed.
- [[nc-generate-parentheses|Generate Parentheses]]: the same two conditions on the count, used to build all valid strings.
- [[nc-jump-game|Jump Game]]: the reachable positions also form a range without holes, so one number is enough.
- [[nc-merge-triplets-to-form-target-triplet|Merge Triplets to Form Target Triplet]]: another question about what can be reached, answered without trying all choices.

**Takeaway:** if you cannot decide yet, do not decide. Keep what is possible, and look for a short description of it.

## 13. 60-second revision card

**Key insight:** the possible numbers of open brackets always form a range without holes. A bracket shifts it, and a star extends it by one on both sides.

**Invariant:** after each character, the possible counts are exactly `low`, `low + 1`, …, `high`.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Valid Parenthesis String: the range" fragment="public boolean checkValidString(String s)"
int low = 0, high = 0;                      // fewest and most open brackets
for (char c : s.toCharArray()) {
    low += c == '(' ? 1 : -1;
    high += c == ')' ? -1 : 1;
    if (high < 0) return false;             // no reading is left
    low = Math.max(low, 0);                 // cut off the dead readings
}
// Is 0 in the range?
return low == 0;
```

**Main traps:**

- Cut `low` at 0 after every character.
- Check `high < 0` in the loop, `low == 0` at the end.
- `*(` is `false`: a star must stand on the right side of its partner.
- With stacks, store positions and compare the tops.

**What to say in one breath:** "I keep the fewest and the most brackets that can be open. An opening bracket raises both, a closing one lowers both, a star spreads them by one. All counts in between are possible too. If the most drops below zero, it's false. If the fewest drops below zero, I cut it at zero, because those readings are dead. At the end the fewest must be zero."
