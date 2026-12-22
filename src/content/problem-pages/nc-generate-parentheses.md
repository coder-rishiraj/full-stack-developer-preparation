---
problemId: nc-generate-parentheses
title: Generate Parentheses
source: neetcode
sourceUrl: https://leetcode.com/problems/generate-parentheses/
difficulty: medium
patterns: [backtracking, recursion, strings]
relatedLessons: [a9-constraint-backtracking, a9-pruning, a1-recursion, a1-strings-stringbuilder]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a number n. Write every string that uses exactly n opening brackets `(` and n closing brackets `)` and in which the brackets fit together. Return all of these strings in a list.

"Fit together" means: every `(` is closed by a `)` further to the right, and no `)` appears without a `(` to close. Such a string is called **well-formed**.

**Example 1**

- Input: `n = 3`
- Output: `["((()))", "(()())", "(())()", "()(())", "()()()"]`
- Why: these are the five ways to nest three pairs or to put them side by side. A string such as `())(()` has three of each bracket too, but its third character closes something that was never opened.

**Example 2**

- Input: `n = 1`
- Output: `["()"]`
- Why: with one pair, `()` is possible and `)(` is not well-formed.

**What the problem statement guarantees**

- n is at least 1 and at most 8.
- Only round brackets are used.

## 2. Practice first

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the answers for n = 1, 2 and 3 by hand. Count them.
3. Watch your own hand: at which moments did you have a choice, and at which moments was the next bracket forced?
4. Code it, and check n = 4. There are 14 answers.
5. Then ask: does my program ever build a string that it has to throw away?

> [!HINT] Hint 1: a small nudge
> Write one string from left to right, one bracket at a time. You do not need to see the whole string to know that `())` can never become a good one. What did you check to know that?

> [!HINT] Hint 2: the kind of tool you need
> Use a method that receives the beginning of a string and calls itself once for each bracket that may come next. After each call, take the bracket off again, so that the other one can be tried.

> [!HINT] Hint 3: almost the whole plan
> Remember two numbers: how many `(` and how many `)` are already written. You may write `(` while fewer than n are used. You may write `)` while fewer `)` than `(` are used. When the string has 2n characters, save a copy. No check at the end is needed.

**Check yourself before revealing the walkthrough**

- [ ] I get 1, 2, 5 and 14 answers for n = 1, 2, 3 and 4
- [ ] The answer for n = 4 contains `(())(())`
- [ ] No string appears twice, and I can say why
- [ ] I can say how the running time relates to the number of answers

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get n and return all strings with n opening and n closing brackets that match properly. All pairs must be used, so every string has length 2n?

**Interviewer:** Yes, exactly n pairs in each string.

**Me:** Let me make sure we mean the same by "match". Reading from the left, the closing brackets may never outnumber the opening ones. And at the end both numbers are equal.

**Interviewer:** That's right. Why is counting enough? You don't look at which bracket closes which.

**Me:** Because there's only one kind of bracket. A `)` can close any open `(`, so I only need to know that one is open. With several kinds I'd need to remember which one was opened last.

**Interviewer:** Good. Go on.

**Me:** Does the order of the list matter?

**Interviewer:** No. But each string once.

**Me:** Let me do n = 3 by hand. First I nest everything: `((()))`. Then two pairs inside one: `(()())`. Then a nested block and a single pair, both ways round: `(())()` and `()(())`. Then all side by side: `()()()`. That's 5.

**Interviewer:** How do you know you have all of them?

**Me:** Honestly, from this list I don't. I grouped them by feeling. If I write them from left to right instead and follow every legal choice, nothing can slip through. That's what the program should do.

**Interviewer:** And how many are there for n = 8?

**Me:** I know the sequence 1, 2, 5, 14, 42 as the Catalan numbers. For n = 8 it's 1430. So the output is small, and nearly any correct method is fast enough. The interesting part is to do no useless work.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 8 | A string has at most 16 characters. There are 2^16 = 65,536 strings of that length, so even trying all of them is possible. |
| Only round brackets | Two counters describe a beginning completely. No stack is needed. |
| All well-formed combinations are wanted | The output has 1430 strings for n = 8. Writing them down is a lower limit for the work. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every string uses all n pairs | A string is finished at length 2n, never earlier. `()` is not an answer for n = 2. |
| Any order of the list | I can return the strings in the order in which I find them. |
| Each string once | I need a reason why no string appears twice, or a set. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| n = 0 does not occur | The limits start at 1. My code would return a list with one empty string, which is a sensible answer. |

### Edge cases I will keep in mind

- n = 1: the smallest input, one answer.
- n = 2: both kinds of answers, nested and side by side.
- n = 4: the first n with `(())(())`, which some shortcuts miss.
- n = 8: the largest input, 1430 answers.

## 4. Think out loud: from first idea to best solution

> "The safe first idea: write all strings of length 2n and keep the well-formed ones. That builds a lot of rubbish. Second idea: take the answers for n − 1 and squeeze one more pair into them. Then all strings are good, but many appear several times. What I really want is to write each good string once, from left to right, and never write a bracket that spoils it. Two counters are enough for that."

### Approach 1: Write every string, then check it

#### What I say out loud

> "Each of the 2n places holds either an opening or a closing bracket. I write all of these strings with a small recursion. Whenever one is complete, I check it with one counter. It's wasteful, but I can see that it's correct, and with n up to 8 it's 65,536 strings."

#### Intuition

There are two choices for each place. So the choices form a tree: the first bracket, then the second, and so on. Walking through such a tree of choices, and taking back the last choice before trying the next one, is called **backtracking**. (See [[a1-recursion|Recursion]] for how the calls wait for each other.)

This version walks through the whole tree and looks at the result only at the very end. Here is what that means for n = 2. The 16 strings are grouped by how they begin.

```text
beginning     strings that start like this     well-formed among them
)             8                                0
())           2                                0
(((           2                                0
(()           2   (()(  (())                   1
()(           2   ()((  ()()                   1
```

Notice the first three lines. 12 of the 16 strings were lost before the last bracket was written. The program finishes them all the same.

#### Algorithm

1. Start with an empty text.
2. If the text has 2n characters, check it. Save it if it is well-formed.
3. Otherwise add `(` and call the method again. Take the `(` off.
4. Then add `)`, call the method again, and take the `)` off.

The check goes through the string with one counter, `waiting`: plus 1 for `(`, minus 1 for `)`. It fails if the counter drops below 0, or if it is not 0 at the end.

#### Why it is correct

- **Nothing is missing:** every string of length 2n is written, so every well-formed one is among them.
- **Nothing is wrong:** the check is the definition. A counter below 0 means a `)` without a partner. A counter above 0 at the end means a `(` without a partner. A counter of 0 at the end also says that there are n of each kind.
- **Nothing appears twice:** two different paths in the tree differ at some place, so they give different strings.

#### Dry run

n = 2. The first steps, with the undo:

| Step | Text | What happens |
|---|---|---|
| 1 | `((((` | four opening brackets written, length 4: check, rejected |
| 2 | `(((` | take the last bracket off |
| 3 | `((()` | add the other bracket: check, rejected |
| 4 | `((` | take off two brackets, one per call that ends |
| 5 | `(()(` | add `)`, then `(`: check, rejected |

All complete strings, in the order in which the code checks them:

| String | `waiting` after each character | Result |
|---|---|---|
| `((((` | 1, 2, 3, 4 | no: 4 are still open |
| `((()` | 1, 2, 3, 2 | no: 2 are still open |
| `(()(` | 1, 2, 1, 2 | no: 2 are still open |
| `(())` | 1, 2, 1, 0 | **saved** |
| `()((` | 1, 0, 1, 2 | no: 2 are still open |
| `()()` | 1, 0, 1, 0 | **saved** |
| `())(` | 1, 0, −1 | no: stopped at the third character |
| `()))` | 1, 0, −1 | no: stopped at the third character |
| the 8 strings that start with `)` | −1 | no: stopped at the first character |

16 strings were built for 2 answers.

#### Java code

```java title="Approach 1: write every string, then check it"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<String> generateParenthesis(int n) {
        List<String> answers = new ArrayList<>();
        writeAll(2 * n, new StringBuilder(), answers);
        return answers;
    }

    /** Extends current to every string of the given length and keeps the well-formed ones. */
    private static void writeAll(int length, StringBuilder current, List<String> answers) {
        if (current.length() == length) {
            if (isWellFormed(current)) answers.add(current.toString());
            return;
        }
        current.append('(');
        writeAll(length, current, answers);
        current.deleteCharAt(current.length() - 1);      // undo, then try the other bracket
        current.append(')');
        writeAll(length, current, answers);
        current.deleteCharAt(current.length() - 1);
    }

    private static boolean isWellFormed(StringBuilder s) {
        int waiting = 0;                                 // open brackets without a partner
        for (int i = 0; i < s.length(); i++) {
            waiting += s.charAt(i) == '(' ? 1 : -1;
            if (waiting < 0) return false;               // a ')' came too early
        }
        return waiting == 0;
    }
}
```

#### Time complexity

**O(n · 4^n)**. There are 2^(2n) = 4^n complete strings, and checking one takes up to 2n steps. The tree has 2 · 4^n − 1 calls in total, which is less than the checking.

For n = 8: 65,536 strings with at most 16 steps each, about a million steps. By the rough guide of 10^8 simple steps per second, that is no problem. But only 1430 of the 65,536 strings are kept, about 2 %.

#### Space complexity

**O(n) auxiliary space**: the text has at most 2n characters, and at most 2n + 1 calls wait at the same time, 17 for n = 8. The list of answers is the output and is not counted.

#### The bridge to the next approach

> "98 % of the strings are thrown away. I'd like to start from something that is already good. If I have all answers for n − 1 pairs, then one more pair is missing. I can put `()` anywhere into a good string, and it stays good. So no check is needed."

### Approach 2: Put one more pair into the smaller answers

#### What I say out loud

> "I go up from 0 pairs. For each answer with one pair less, I put `()` into every gap: before the first character, between any two, and after the last. All results are well-formed. The same string can come out several times, so I collect them in a set."

#### Intuition

A string with m characters has m + 1 gaps. Putting `()` into a gap adds an opening bracket and closes it at once. The brackets around it do not notice.

```text
from  ()   with one pair          from  (())   with two pairs

gap 0:  () + ()   = ()()          gap 0:  ()(())
gap 1:  ( () )    = (())          gap 1:  (()())
gap 2:  () + ()   = ()()          gap 2:  ((()))
                                  gap 3:  (()())
                                  gap 4:  (())()
```

Notice the repeats: gaps 0 and 2 on the left give the same string. On the right, gaps 1 and 3 do. A **set**, a collection that keeps each value once, removes them.

#### Algorithm

1. Start with a set that holds the empty string: the answer for 0 pairs.
2. Repeat n times: for each string in the set and for each gap, add the string with `()` in that gap to a new set. The new set replaces the old one.
3. Return the last set as a list.

#### Why it is correct

- **Only good strings:** inserting `()` into a well-formed string keeps it well-formed.
- **None is missing:** take any well-formed string with at least one pair. Look at its first `)`. The character before it must be a `(`, because everything before the first `)` is a `(`. So the string contains `()`. Remove these two characters. What is left is well-formed with one pair less, so it is in the smaller set. And one of its gaps gives the string back.
- **No repeats:** the set takes care of that.

#### Dry run

n = 2, then the step to n = 3.

| Pairs | From | Gap | New string | In the set already? |
|---|---|---|---|---|
| 1 | (empty) | 0 | `()` | no |
| 2 | `()` | 0 | `()()` | no |
| 2 | `()` | 1 | `(())` | no |
| 2 | `()` | 2 | `()()` | yes, dropped |

For n = 2 the result is `()()`, `(())`. The step to n = 3 builds 5 strings from each of the two:

| From | Gap 0 | Gap 1 | Gap 2 | Gap 3 | Gap 4 |
|---|---|---|---|---|---|
| `()()` | `()()()` | `(())()` | `()()()` again | `()(())` | `()()()` again |
| `(())` | `()(())` again | `(()())` | `((()))` | `(()())` again | `(())()` again |

10 strings were built, 5 are new.

#### Java code

```java title="Approach 2: put one more pair into the smaller answers"
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> generateParenthesis(int n) {
        Set<String> answers = new LinkedHashSet<>();
        answers.add("");                                 // the only answer for 0 pairs
        for (int pairs = 1; pairs <= n; pairs++) {
            Set<String> longer = new LinkedHashSet<>();
            for (String s : answers) {
                for (int i = 0; i <= s.length(); i++) {
                    longer.add(s.substring(0, i) + "()" + s.substring(i));   // the set drops repeats
                }
            }
            answers = longer;
        }
        return new ArrayList<>(answers);
    }
}
```

A `LinkedHashSet` keeps the order in which the strings were added. A `HashSet` would work as well; the output would only come in a less readable order.

#### Time complexity

Let C(n) be the number of answers for n pairs. In the last round, each of the C(n − 1) smaller strings has 2n − 1 gaps. Building and hashing one new string takes 2n steps. That gives **O(n² · C(n)) expected time**, assuming that the hash codes spread well. The earlier rounds together are smaller than the last one.

For n = 8, I counted 8788 strings in the last round and 12,021 in all rounds, for 1430 answers.

In the worst case, if all strings had the same hash code, each insertion could compare with all strings in the set: O(n² · C(n)²).

#### Space complexity

**O(n · C(n)) auxiliary space**: the set of the last but one round, and the hash table around the strings of the last one. The strings themselves are the output.

#### The bridge to the next approach

> "Now every string is good, but I build each one about six times and need a set to notice. The repeats happen because the same string can be made in several ways. So I want a construction with exactly one way per string. Writing from left to right has that property: each string has one first character, one second character, and so on. That was Approach 1. Its problem was that it noticed a spoiled beginning too late. So: Approach 1, but with the check before each bracket."

### Approach 3: Write only brackets that can still work (recommended)

#### What I say out loud

> "I write the string from left to right and keep two counters: opening brackets used, closing brackets used. An opening bracket is allowed while I've used fewer than n. A closing one is allowed while there are fewer closing than opening ones. If I follow these two rules, every beginning can be completed, and every complete string is an answer. After each recursive call I take the bracket off again."

#### Intuition

Two rules say what may come next:

- **`(` is allowed if `open < n`.** Otherwise there would be too many.
- **`)` is allowed if `close < open`.** Then some `(` is still waiting for its partner.

Breaking one of these rules can never be repaired by later brackets. So a beginning that breaks a rule is not worth finishing. Leaving out a whole branch of the tree like this is called **pruning**. (See [[a9-constraint-backtracking|Constraint-Based Backtracking]].)

This is the complete tree for n = 2:

```mermaid title="All decisions for n = 2. A box with X is a bracket that the rules forbid"
flowchart TD
    A["empty"] --> B["("]
    A --> X1["X: ) nothing to close"]
    B --> C["(("]
    B --> D["()"]
    C --> X2["X: ((( too many"]
    C --> E["(()"]
    E --> X3["X: (()( too many"]
    E --> F["(()) saved"]
    D --> G["()("]
    D --> X4["X: ()) nothing to close"]
    G --> X5["X: ()(( too many"]
    G --> H["()() saved"]
```

The code never enters a box with X. It makes 8 calls instead of the 31 of Approach 1. Notice that every box without X leads to at least one saved string. There are no dead ends.

#### Algorithm

1. `extend(open, close, current)`: if `current` has 2n characters, save a copy and return.
2. If `open < n`: add `(`, call `extend` with `open + 1`, take the bracket off.
3. If `close < open`: add `)`, call `extend` with `close + 1`, take the bracket off.
4. Start with an empty text and both counters at 0.

The two `if`s are independent. Often both brackets are allowed, and both must be tried.

#### Why it is correct

**Only answers are saved.** The second rule keeps the number of `)` at or below the number of `(` at every moment. The first rule keeps the number of `(` at n or below. A saved string has 2n characters. Since neither kind can exceed n, there are n of each.

**No answer is missing.** Take any well-formed string and read it from left to right. Each of its `(` comes when fewer than n were used. Each of its `)` comes when some `(` is open. So the rules allow every step, and the search tries every allowed step.

**No answer appears twice.** Two saved strings come from different paths. Where the paths part, one string has `(` and the other `)`.

**There are no dead ends.** If `open < n`, a `(` can be written. If `open = n` and the string is not complete, then `close < n = open`, so a `)` can be written. So every beginning can be finished.

**The 20-second version to say to the interviewer:**

> "I may open while I have brackets left, and I may close while something is open. A string that follows these rules to length 2n has n of each and never closes too early, so it's well-formed. And every well-formed string follows the rules, so I find it, exactly once, because I write from left to right. Every partial string can be completed, so there's no wasted branch. The time is proportional to the output."

#### Dry run

n = 2, all 8 calls.

| Call | `current` | open, close | What happens |
|---|---|---|---|
| 1 | (empty) | 0, 0 | `(` allowed |
| 2 | `(` | 1, 0 | `(` allowed |
| 3 | `((` | 2, 0 | `(` not allowed: 2 used. `)` allowed |
| 4 | `(()` | 2, 1 | only `)` allowed |
| 5 | `(())` | 2, 2 | length 4: **save** |
| | `(()`, `((`, `(` | | undo: calls 5, 4 and 3 return, one bracket comes off each time |
| | `(` | 1, 0 | back in call 2, now the second `if`: `)` allowed |
| 6 | `()` | 1, 1 | `(` allowed |
| 7 | `()(` | 2, 1 | only `)` allowed |
| 8 | `()()` | 2, 2 | length 4: **save** |
| | `()(`, `()`, `(` | | undo; in call 6, `)` is not allowed, because nothing is open |
| | (empty) | 0, 0 | undo: call 2 returns. In call 1, `)` is not allowed |

The text is empty again at the end. That is a good sign: every bracket that was added was also removed.

#### Java code

```java title="Approach 3: write only brackets that can still work (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<String> generateParenthesis(int n) {
        List<String> answers = new ArrayList<>();
        extend(n, 0, 0, new StringBuilder(), answers);
        return answers;
    }

    /** current is a legal beginning with the given numbers of '(' and ')'. */
    private static void extend(int n, int open, int close, StringBuilder current, List<String> answers) {
        if (current.length() == 2 * n) {
            answers.add(current.toString());             // toString copies the characters
            return;
        }
        if (open < n) {                                  // a '(' is left
            current.append('(');
            extend(n, open + 1, close, current, answers);
            current.deleteCharAt(current.length() - 1);  // undo
        }
        if (close < open) {                              // some '(' still waits for its partner
            current.append(')');
            extend(n, open, close + 1, current, answers);
            current.deleteCharAt(current.length() - 1);  // undo
        }
    }
}
```

The counters are parameters, so every call has its own copy, and there is nothing to undo for them. The `StringBuilder` is shared by all calls. That is why each `append` needs its own `deleteCharAt`.

#### Time complexity

**O(n · C(n))**, where C(n) is the number of answers. There are two parts.

**The answers.** Copying each finished string takes 2n steps: 2n · C(n) in total.

**The calls.** Each call does a constant amount of work besides the copying. How many calls are there? Take a beginning with a opening brackets. Add one more `(`, and then close everything. This gives a well-formed string with a + 1 pairs. The other way round, cutting such a string right before its last `(` gives the beginning back. So there are C(a + 1) beginnings with a opening brackets, and C(1) + C(2) + … + C(n + 1) calls in total. For n = 2 that is 1 + 2 + 5 = 8, as in the dry run. The Catalan numbers grow by a factor below 4, so this sum is less than 8 · C(n).

For n = 8, I counted 6917 calls, against 131,071 in Approach 1. The copies add 1430 · 16 = 22,880 characters.

Often you hear the bound O(4^n / √n). It is the same thing: C(n) grows like 4^n / (n · √n), and each answer has 2n characters.

#### Space complexity

**O(n) auxiliary space**: at most 2n + 1 = 17 waiting calls for n = 8, and a text of 16 characters. The output itself holds C(n) strings of length 2n and is not counted.

#### The bridge to the alternative

> "This is as good as listing can be, because the time is in proportion to the output. There's one other view that I'd like to mention. Instead of asking 'which bracket comes next', I can ask 'where does the first bracket close'. That splits the string into two smaller answers, and it explains where the numbers 1, 2, 5, 14 come from."

### Alternative: Split at the partner of the first bracket

#### What I say out loud

> "Every answer starts with `(`. This bracket has a partner. Between the two is a well-formed string A, and behind the partner is a well-formed string B. So each answer is `(A)B`. If I know all answers for fewer pairs, I combine them. It's good for counting."

#### Intuition

One pair is the outer pair around A. The other n − 1 pairs are shared between A and B. If A gets `inside` pairs, B gets `n − 1 − inside`.

```text
n = 3:   ( A ) B        A and B share 2 pairs

A has 0, B has 2:   ()()()    ()(())        1 · 2 = 2
A has 1, B has 1:   (())()                  1 · 1 = 1
A has 2, B has 0:   (()())    ((()))        2 · 1 = 2
                                            total   5
```

Notice the products. Each A can go with each B, so the numbers multiply. This gives the rule for the **Catalan numbers**: C(n) = C(0) · C(n − 1) + C(1) · C(n − 2) + … + C(n − 1) · C(0), with C(0) = 1.

#### Algorithm

1. Keep a list of answers for each number of pairs. For 0 pairs it holds the empty string.
2. For `pairs` = 1, 2, …, n: for each split of the other `pairs − 1` pairs, and for each A and each B, add `(A)B`.
3. Return the list for n pairs.

Building larger answers from stored smaller ones is called **dynamic programming**. (See [[a11-1d-dp|1D Dynamic Programming]].)

#### Why it is correct

- **Only good strings:** `(A)B` is well-formed if A and B are.
- **None is missing, none appears twice:** in a well-formed string, the first `(` has exactly one partner, the place where the counter first returns to 0. So A and B are determined by the string. Each answer comes from exactly one combination, and no set is needed.

#### Dry run

n = 3.

| pairs | inside | A | B | New answer |
|---|---|---|---|---|
| 1 | 0 | (empty) | (empty) | `()` |
| 2 | 0 | (empty) | `()` | `()()` |
| 2 | 1 | `()` | (empty) | `(())` |
| 3 | 0 | (empty) | `()()` | `()()()` |
| 3 | 0 | (empty) | `(())` | `()(())` |
| 3 | 1 | `()` | `()` | `(())()` |
| 3 | 2 | `()()` | (empty) | `(()())` |
| 3 | 2 | `(())` | (empty) | `((()))` |

For n = 2, the program stops after the third line with `()()`, `(())`.

#### Java code

```java title="Alternative: split at the partner of the first bracket"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<String> generateParenthesis(int n) {
        List<List<String>> byPairs = new ArrayList<>();  // byPairs.get(p): all answers with p pairs
        byPairs.add(List.of(""));
        for (int pairs = 1; pairs <= n; pairs++) {
            List<String> answers = new ArrayList<>();
            for (int inside = 0; inside < pairs; inside++) {
                for (String a : byPairs.get(inside)) {
                    for (String b : byPairs.get(pairs - 1 - inside)) {
                        answers.add("(" + a + ")" + b);  // the first '(' closes right after a
                    }
                }
            }
            byPairs.add(answers);
        }
        return byPairs.get(n);
    }
}
```

#### Time complexity

**O(n · C(n))**: each answer is put together once, in at most 2n steps. The answers for smaller numbers of pairs are fewer: from one pair on, the count at least doubles with each step. So together they cost no more than the last step. For n = 8 there are 2055 strings in all lists.

#### Space complexity

**O(n · C(n)) auxiliary space**, because the lists for fewer pairs stay in memory. For n = 8 these are 625 strings, plus the empty one. Approach 3 needs only the text of 16 characters.

## 5. Comparison table

n = number of pairs. C(n) = number of answers, the n-th Catalan number (1430 for n = 8). The output alone needs 2n · C(n) characters.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write every string, then check it | O(n · 4^n) | O(n · 4^n) | O(n) |
| 2. Put one more pair into the smaller answers | O(n² · C(n)), hash codes spread well | O(n² · C(n)²), all hash codes equal | O(n · C(n)) |
| 3. Write only brackets that can still work | O(n · C(n)) | O(n · C(n)) | O(n) |
| Alternative: split at the partner of the first bracket | O(n · C(n)) | O(n · C(n)) | O(n · C(n)) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write every string, then check it | Correct by the definition; easy to write | 98 % of the strings are thrown away for n = 8 | As the first version, and as a test for the others |
| 2. Put one more pair into the smaller answers | Never builds a bad string | Each string comes up about 6 times; needs a set | As a stepping stone |
| 3. Write only brackets that can still work | No dead ends, no repeats, little memory | You must explain the two rules | The answer |
| Alternative: split at the partner of the first bracket | Explains the number of answers; easy to turn into counting | Keeps all smaller answers in memory | When the question is "how many?" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, it needs no check and no set, and both rules can be explained in one sentence each.

**Is it optimal?** Yes, for listing. Any program has to write 2n · C(n) characters, and this one takes time in proportion to that.

**When Approach 1 is good enough:** for n ≤ 8, always. If you are stuck, write it. Then ask at which moment a string is lost, and move the check there. That is Approach 3.

**When to stop:** once you can say that every beginning can be completed. From then on, only the output is left as a cost, and no trick can remove it.

## 7. Interview script: code it and test it

### What I say while coding

> "A helper with n, the two counters, the text so far and the list of answers. The counters are parameters, so each call has its own."

> "First the end: when the text has 2n characters, I add `current.toString()`. That makes a copy. The builder itself keeps changing."

> "Then two separate `if`s, not `if` and `else`. In many situations both brackets are allowed."

> "Opening: `open < n`. Append, recurse, delete the last character. Closing: `close < open`. The same three lines."

> "I compare `close` with `open`, not with n. That one word decides whether the output is right."

### Testing out loud

**Normal case, n = 3:** the search opens as long as it can, so the first answer is `((()))`. It goes back to `((` and closes: from `(()` come `(()())` and `(())()`. Then it goes back to `(`, closes, and finds `()(())` and `()()()`. Five strings, 22 calls. Correct.

**n = 1:** empty, then `(`. Now `open` is 1, so only `)` is allowed. Save `()`. 3 calls. Correct.

**n = 2:** the dry run: `(())`, `()()`. Correct.

**n = 4:** 14 strings, and `(())(())` is one of them: after `(())`, `open` is 2 and less than 4, so a new group may start. Correct.

**n = 8:** 1430 strings, 6917 calls, never more than 17 at a time. The first string is eight `(` followed by eight `)`, the last one is `()` eight times. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Length 2n, any order, each string once |
| Example | 3 min | n = 3 by hand, 5 answers |
| First version in words | 3 min | All strings plus a check, O(n · 4^n) |
| Improve | 5 min | The two rules, drawn as a tree for n = 2 |
| Code | 6–8 min | One helper, two `if`s |
| Trace | 5 min | n = 2 with the undo, then n = 1 |
| Challenges and follow-ups | the rest, about 18 min | Why no dead ends, the number of answers, several bracket types |

**Where the time should go:** into the tree for n = 2. It shows the two rules, the undo and the absence of dead ends at the same time. The code is a copy of the picture.

**If you get stuck:**

1. Write one string by hand and stop after each bracket. Ask: which brackets may come now?
2. If the rules do not come to you, code Approach 1. It passes for n ≤ 8.
3. Then print the rejected strings for n = 2, and look for the first bad character in each. The rule is visible there.
4. If your output has strange strings, print `current` at the start of each call. A missing undo shows up at once.

## 9. Interviewer challenges

### About correctness

#### Why don't you check the finished string?

**What they are testing:** whether you know what your rules guarantee.

**How to reason:** go through the definition, and find the line of code that ensures each part.

**What I say:** "A well-formed string never closes more than it opened, and it has n of each. The first part holds after every step, because I only close when `close < open`. For the second part: `open` never passes n, and `close` never passes `open`. If the length is 2n, both must be n."

**Nuance:** this works because a broken rule can never be repaired later. If the condition were "the string is a palindrome", a beginning would tell you much less, and you would need a check at the end.

#### Why are there no duplicates, although you use no set?

**What they are testing:** the difference between Approach 2 and Approach 3.

**How to reason:** ask in how many ways the program can produce a given string.

**What I say:** "In one way. The first character decides which call comes first, the second character decides the next one, and so on. Two different paths differ in at least one character. When I inserted pairs into smaller strings, the same string could be made in several ways. That's why I needed the set there."

**Nuance:** without the set, the insertion method returns 3 strings for n = 2 and 15 for n = 3. For n = 8 the list would have 2,027,025 entries, for 1430 different strings.

### About complexity

#### Your code has two recursive calls per level. Isn't that O(2^(2n))?

**What they are testing:** whether you repeat a formula, or look at which calls really happen.

**How to reason:** 2^(2n) is an upper bound. Look for a better one, by asking where each call leads.

**What I say:** "It's a correct upper bound, but not a tight one, because often one of the two calls is forbidden. Every call I make leads to an answer. So I can compare with the number of answers. There are fewer than 8 calls per answer, for every n. The rest is copying 2n characters per answer. So it's O(n · C(n)). For n = 8 I make 6917 calls, not 131,071."

**Nuance:** the weaker bound "2n + 1 beginnings per answer" is easier to see and gives O(n · C(n)) as well. Each beginning belongs to some answer, and each answer has 2n + 1 beginnings.

#### Why a `StringBuilder` with an undo, and not a new string per call?

**What they are testing:** what a shared object costs and what it saves.

**How to reason:** compare the copying, and the risk of a mistake.

**What I say:** "Passing `current + "("` works too, and then nothing has to be undone. Each call would copy its text of up to 16 characters. The builder copies only the finished strings. For n ≤ 8 the difference doesn't matter, so I could choose the version that I find easier to get right."

**Nuance:** with new strings, the auxiliary space grows to O(n²), since each waiting call holds its own text. (See [[a1-strings-stringbuilder|Strings and StringBuilder]].)

## 10. Follow-up questions the interviewer might ask

**"I only need the number of strings."**
Do not list them. Use the rule of the alternative with numbers instead of lists: C(n) is the sum of C(i) · C(n − 1 − i). O(n²) time and O(n) memory. The numbers fit into a `long` up to n = 35.

**"There are three kinds of brackets: round, square and curly."**
A closing bracket must now fit the one that was opened last. So keep the open brackets on a stack, and undo the stack as well. Each pair can be of any kind, so there are 3^n · C(n) answers. For n = 8 that is more than 9 million. Time O(n · 3^n · C(n)), auxiliary space O(n).

**"The nesting may be at most d levels deep."**
One more condition: write `(` only if `open − close < d`. For d ≥ 1 there are still no dead ends, because an open bracket can always be closed. The time is again in proportion to the output, O(n) auxiliary space.

**"Give me the strings one at a time."**
Keep the current string and compute the next one in alphabetical order. From the right, find the last `(` that can become a `)` because something else is still open before it. Change it, and fill the rest with the remaining `(` first, then `)`. O(n) time per string and O(n) memory.

**"Is a given string well-formed?"**
That is the check of Approach 1: one counter, O(n) time, O(1) memory. With several kinds of brackets it needs a stack, as in [[nc-valid-parentheses|Valid Parentheses]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"One more pair goes around, to the left or to the right."** Making `(s)`, `()s` and `s()` from each smaller answer s gives the right sets for n = 1, 2 and 3. For n = 4 it finds 13 strings instead of 14: `(())(())` is missing. The examples do not show this.
- **Checking only the numbers at the end.** "n of each" is not enough. For n = 2, this accepts six strings, among them `)()(`.
- **Calling the search exponential and stopping there.** The output is exponential too. The question is how much work is done per answer.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Comparing `close` with n instead of `open`
> With `if (close < n)`, n = 2 gives `(())`, `()()`, `())(`, `)(()`, `)()(` and `))((`. All six strings with two of each bracket come out, well-formed or not.

> [!MISTAKE] Forgetting to undo
> Without the first `deleteCharAt`, n = 2 gives `(())` and `(()(`. The bracket that was not removed stays in front of everything that follows. For n = 1 the result is still right, so test with n = 2.

- **`else if` for the closing bracket:** closing is tried only when no `(` is left. For n = 3 the only answer is `((()))`.
- **`open <= n` instead of `open < n`:** n = 1 gives `((` and `()`.
- **Saving the builder instead of its text:** all entries would be the same object, and it is empty at the end. In Java the type `List<String>` prevents this. With a list of characters it happens easily.

## 12. Pattern recognition

**The pattern:** build all solutions step by step, and allow only steps that can still lead to a solution. If the rules can be checked with a few counters, each step costs O(1).

**Signals in the problem statement:**

- "Generate all …" together with a very small limit, here n ≤ 8.
- The solutions are sequences that can be written from left to right.
- A bad beginning stays bad, whatever comes next.

**Related problems in this list:**

- [[nc-valid-parentheses|Valid Parentheses]]: check one string, with several kinds of brackets.
- [[nc-valid-parenthesis-string|Valid Parenthesis String]]: some characters may be either bracket, so the counter becomes a range.
- [[nc-letter-combinations-of-phone|Letter Combinations of Phone]]: the same search without any rule that forbids a step.
- [[nc-n-queens|N-Queens]]: the same idea with stronger rules, where dead ends do occur.

**Takeaway:** find the moment at which a partial solution is lost, and put the check there. If every partial solution that remains can be completed, the search costs no more than writing the output.

## 13. 60-second revision card

**Key insight:** `(` is allowed while fewer than n are used. `)` is allowed while something is open. These two rules produce every answer once, and nothing else.

**Invariant:** `close ≤ open ≤ n`, so the current text is the beginning of at least one answer.

**Complexity:** O(n · C(n)) time, where C(n) is the number of answers (1430 for n = 8). O(n) auxiliary space.

**Code skeleton:**

```java title="Generate parentheses: two counters"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<String> generateParenthesis(int n) {
        List<String> out = new ArrayList<>();
        go(n, 0, 0, new StringBuilder(), out);
        return out;
    }

    static void go(int n, int open, int close, StringBuilder cur, List<String> out) {
        if (cur.length() == 2 * n) { out.add(cur.toString()); return; }
        if (open < n) {
            go(n, open + 1, close, cur.append('('), out);
            cur.deleteCharAt(cur.length() - 1);
        }
        if (close < open) {
            go(n, open, close + 1, cur.append(')'), out);
            cur.deleteCharAt(cur.length() - 1);
        }
    }
}
```

**Main traps:**

- `close < open`, not `close < n`.
- Two separate `if`s, no `else`.
- Remove the last character after each of the two calls.
- Test n = 2 for the undo, and n = 4 for `(())(())`.

**What to say in one breath:** "I write the string from left to right with two counters. I may open while I've used fewer than n, and close while fewer are closed than opened. At length 2n I save a copy, and after each call I remove the last bracket. Every partial string can be completed, so the time is proportional to the output: n times the Catalan number."
