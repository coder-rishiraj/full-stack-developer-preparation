---
problemId: nc-letter-combinations-of-phone
title: Letter Combinations of Phone
source: neetcode
sourceUrl: https://leetcode.com/problems/letter-combinations-of-a-phone-number/
difficulty: medium
patterns: [backtracking, recursion, strings]
relatedLessons: [a9-combinations, a1-recursion, a1-strings-stringbuilder, a9-subsets]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

On an old telephone, each of the keys 2 to 9 carries three or four letters:

| Key | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|
| Letters | abc | def | ghi | jkl | mno | pqrs | tuv | wxyz |

You get a string of digits. Replace each digit by one of its letters and keep the order of the digits. Return all words that can come out. They do not have to be real words. The order of the list does not matter.

**Example 1**

- Input: `digits = "23"`
- Output: `["ad", "ae", "af", "bd", "be", "bf", "cd", "ce", "cf"]`
- Why: the first letter is a, b or c, the second one is d, e or f. That makes 3 · 3 = 9 words. `"da"` is not among them, because the first digit is 2 and `d` is not on that key.

**Example 2**

- Input: `digits = "2"`
- Output: `["a", "b", "c"]`
- Why: one digit gives words with one letter.

**What the problem statement guarantees**

- There are at least 1 and at most 4 digits.
- Every digit is between 2 and 9. So every digit has letters.

## 2. Practice first

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Write all words for `"23"` by hand, in an order that makes sure that you forget none.
3. Solve it for exactly two digits first. Then ask what changes for three.
4. Code a version that works for any number of digits.
5. Test it with a 7 or a 9. These keys have four letters.

> [!HINT] Hint 1: a small nudge
> Suppose that you already have all words for the first digits. What does one more digit do to each of them?

> [!HINT] Hint 2: the kind of tool you need
> The number of digits is not known in advance, so a fixed number of nested loops does not fit. Either keep a list of beginnings and make every beginning longer, digit by digit. Or let a method handle one digit and call itself for the next one.

> [!HINT] Hint 3: almost the whole plan
> The method knows how many letters are already written. That is also the index of the next digit. If all digits are done, save a copy of the word. Otherwise go through the letters of this digit: add the letter, call the method for the rest, remove the letter again.

**Check yourself before revealing the walkthrough**

- [ ] `"23"` gives 9 words and `"79"` gives 16
- [ ] `"22"` gives 9 words, among them both `"ab"` and `"ba"`
- [ ] My code does not depend on the number of digits
- [ ] I can say how many words there are at most

## 3. Interview script: understand the problem (≈2 min)

**Me:** I replace each digit by one of its letters, and I want all resulting words. The first letter always belongs to the first digit?

**Interviewer:** Yes, the order of the digits stays.

**Me:** Which keys have four letters?

**Interviewer:** 7 is p, q, r, s, and 9 is w, x, y, z. The others have three.

**Me:** So I'd better write the letters down as a table and not calculate them. Can there be a 0 or a 1? They have no letters.

**Interviewer:** No, only 2 to 9.

**Me:** If a digit appears twice, as in `"22"`, do both places have to use the same letter?

**Interviewer:** No. Each place is free.

**Me:** Then `"22"` gives `ab` and `ba` as two different words. And how long is the input?

**Interviewer:** One to four digits.

**Me:** Let me do `"27"` by hand. I fix `a` for the 2, and go through p, q, r, s: `ap`, `aq`, `ar`, `as`. Then the same with `b`, then with `c`. That's 3 · 4 = 12 words. So the number of words is the product of the letter counts. The most is four digits with four letters each: 4 · 4 · 4 · 4 = 256.

**Interviewer:** So is speed a concern?

**Me:** Not at these limits. The difficulty is that the number of digits varies. With two digits I'd write two loops. I need something that works like "as many nested loops as there are digits".

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ number of digits ≤ 4 | At most 4^4 = 256 words. Every correct approach is fast. |
| Digits from 2 to 9 | Every digit has at least three letters, so no place ever has zero choices. |
| The answer may be in any order | I can return the words in the order in which I find them. |
| 7 and 9 have four letters | A formula with "three letters per key" goes wrong. A table is safer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal digits may stand for different letters | Each position chooses independently of the others. |
| The order of the digits is kept | Position i always takes a letter of digit i. There is nothing to rearrange. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is never empty | The limits say at least one digit. If an empty string were allowed, I would ask whether the answer is an empty list. See the follow-ups. |
| Lower-case letters | The examples show them. |

### Edge cases I will keep in mind

- One digit: words with one letter.
- A key with four letters, such as 9.
- The same digit twice, such as `"22"`.
- Four digits with four letters each, `"7979"`: the largest output, 256 words.

## 4. Think out loud: from first idea to best solution

> "For two digits, two nested loops do it. For four digits, four loops. Since there are never more than four, I could even write that down, with a trick for the missing digits. But it's tied to the number four. Better: keep a list of all beginnings and add one digit after the other. Or let a method handle one digit and call itself for the next. Then the calls play the part of the nested loops."

### Approach 1: Four nested loops (only up to four digits)

#### What I say out loud

> "One loop per digit, each going through the letters of its digit. There are at most four digits, so I write four loops. If a digit is missing, its loop runs once with an empty string. That's correct for these limits. It breaks as soon as somebody allows five digits."

#### Intuition

For `"27"`, the loops do what you do by hand: fix the first letter, go through all second letters, then change the first letter.

A loop for a missing digit must still run once. If it ran zero times, the innermost line would never be reached. An empty string as the only option does that: it runs once and adds nothing.

```text
digits = "27"

loop a:  "a"  "b"  "c"            letters of 2
loop b:  "p"  "q"  "r"  "s"       letters of 7
loop c:  ""                       no third digit: one empty option
loop d:  ""                       no fourth digit: one empty option
```

#### Algorithm

1. `options(digits, position)` returns the letters of the digit at this position, or one empty string if there is no such digit.
2. Four nested loops go through the options of the positions 0 to 3.
3. In the innermost loop, join the four parts and save the word.

#### Why it is correct

The loops go through every way to pick one option per position, and each way once. Missing positions contribute nothing to the word and do not multiply the number of words. Letters within one key are different, so two different picks give different words.

#### Dry run

`digits = "27"`

| a | b | c | d | Saved |
|---|---|---|---|---|
| `a` | `p` | (empty) | (empty) | `ap` |
| `a` | `q` | (empty) | (empty) | `aq` |
| `a` | `r` | (empty) | (empty) | `ar` |
| `a` | `s` | (empty) | (empty) | `as` |
| `b` | `p`, `q`, `r`, `s` | (empty) | (empty) | `bp`, `bq`, `br`, `bs` |
| `c` | `p`, `q`, `r`, `s` | (empty) | (empty) | `cp`, `cq`, `cr`, `cs` |

#### Java code

```java title="Approach 1: four nested loops"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final String[] KEYS = {
        "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"
    };

    public List<String> letterCombinations(String digits) {
        List<String> answers = new ArrayList<>();
        for (String a : options(digits, 0)) {
            for (String b : options(digits, 1)) {
                for (String c : options(digits, 2)) {
                    for (String d : options(digits, 3)) {
                        answers.add(a + b + c + d);
                    }
                }
            }
        }
        return answers;
    }

    /** The letters at this position, or one empty string when there is no such digit. */
    private static String[] options(String digits, int position) {
        if (position >= digits.length()) return new String[] {""};
        String letters = KEYS[digits.charAt(position) - '0'];
        String[] options = new String[letters.length()];
        for (int i = 0; i < letters.length(); i++) {
            options[i] = String.valueOf(letters.charAt(i));
        }
        return options;
    }
}
```

#### Time complexity

Let n be the number of digits. There are at most 4^n words, and the innermost line runs once for each word. Joining costs up to n steps. So the time is **O(n · 4^n)**, at most 256 words with 4 letters each. Since n can never be larger than 4 here, that is a constant.

#### Space complexity

**O(1) auxiliary space**: a few small arrays with up to four options. The list of words is the output and is not counted.

#### The bridge to the next approach

> "The number of loops is written into the code, but the number of digits is data. With five digits, `options` is never asked for position 4, and the fifth digit is silently ignored. I need one loop that runs over the digits. What does it have to remember from one digit to the next? All words for the digits so far. Then one more digit makes each of them longer."

### Approach 2: Make a list of beginnings longer, digit by digit

#### What I say out loud

> "I keep a list of all beginnings for the digits I've handled so far. At the start, that's one empty word. For each digit, I build a new list: every old beginning combined with every letter of the digit. After the last digit, the list is the answer."

#### Intuition

The list grows level by level:

```text
start            ""
                 |
digit 2 (abc)    a            b            c
                 |            |            |
digit 7 (pqrs)   ap aq ar as  bp bq br bs  cp cq cr cs
```

Each level is made only from the level above it. The older levels are not needed any more.

Choosing one item from each of several groups, in all possible ways, is called a **Cartesian product**. The size of the result is the product of the group sizes.

#### Algorithm

1. `prefixes` = a list with one empty word.
2. For each digit: make a new list. For each word in `prefixes` and each letter of the digit, add word + letter.
3. The new list replaces `prefixes`.
4. Return `prefixes`.

#### Why it is correct

The invariant: after i digits, `prefixes` holds every word for the first i digits, each once.

- **At the start** there are no digits, and the only word with no letters is the empty one.
- **One step:** a word for i + 1 digits is a word for the first i digits plus a letter of the next digit. The two loops build all these pairs. A word can be cut into these two parts in only one way, so no word appears twice.

#### Dry run

`digits = "27"`

| i | Letters | `prefixes` before | `longer` |
|---|---|---|---|
| 0 | `abc` | one empty word | `a`, `b`, `c` |
| 1 | `pqrs` | `a`, `b`, `c` | `ap`, `aq`, `ar`, `as`, `bp`, `bq`, `br`, `bs`, `cp`, `cq`, `cr`, `cs` |

The last list has 12 words and is returned.

#### Java code

```java title="Approach 2: make a list of beginnings longer, digit by digit"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final String[] KEYS = {
        "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"
    };

    public List<String> letterCombinations(String digits) {
        List<String> prefixes = new ArrayList<>();
        prefixes.add("");                                // before the first digit: nothing written
        for (int i = 0; i < digits.length(); i++) {
            String letters = KEYS[digits.charAt(i) - '0'];
            List<String> longer = new ArrayList<>();
            for (String prefix : prefixes) {
                for (int j = 0; j < letters.length(); j++) {
                    longer.add(prefix + letters.charAt(j));
                }
            }
            prefixes = longer;
        }
        return prefixes;
    }
}
```

The new words go into a new list. Adding to `prefixes` while the loop walks through it would fail.

#### Time complexity

**O(n · 4^n)** in the worst case. The last digit creates at most 4^n words of n letters. The levels before are smaller, each at most a third of the next one, so together they add less than half of that again. For `"7979"`, I counted 4 + 16 + 64 + 256 = 340 new strings for 256 answers.

#### Space complexity

**O(n · 4^(n−1)) auxiliary space**: besides the output, the list of the last but one level is in memory. For `"7979"` these are 64 words.

#### The bridge to the next approach

> "That's good, and for this problem I could stop. Two things bother me a little. I create short strings that nobody asked for, and I hold a whole level in memory. If I finish one word completely before I start the next one, I need only one word at a time. That's the nested loops again, but with a method that calls itself in place of the loops."

### Approach 3: One call per digit (recommended)

#### What I say out loud

> "I write one word. The method looks at the next digit and tries each of its letters: write the letter, let the same method handle the remaining digits, erase the letter. When all digits have a letter, I save a copy. The depth of the recursion is the number of digits, so it's like nested loops, but as many as I need."

#### Intuition

Each call is one of the nested loops of Approach 1. The call for digit 0 loops over `abc`. For each of its letters, it starts a call for digit 1, which loops over `pqrs`.

```mermaid title="The calls for the digits 27. The parts below b and c look like the part below a"
flowchart TD
    R["empty word, digit 2"] -->|a| A["a, digit 7"]
    R -->|b| B["b, digit 7"]
    R -->|c| C["c, digit 7"]
    A -->|p| P["ap saved"]
    A -->|q| Q["aq saved"]
    A -->|r| S["ar saved"]
    A -->|s| T["as saved"]
    B --> U["4 calls: bp, bq, br, bs"]
    C --> V["4 calls: cp, cq, cr, cs"]
```

All calls share one text. So each call has to leave the text as it found it. Add a letter, call, remove the letter: this rhythm is called **backtracking**. (See [[a1-recursion|Recursion]] for how the calls wait for each other.)

Notice that nothing is ever cut in this tree. Every letter fits, whatever was chosen before. That is the difference from most other backtracking problems.

#### Algorithm

1. `extend(current)`: the length of `current` is the index of the next digit.
2. If all digits have a letter, save a copy and return.
3. For each letter of the next digit: add it, call `extend`, remove it.

#### Why it is correct

- **Only valid words:** the letter at position i is always taken from the digit at position i.
- **None is missing:** take any valid word. Its first letter is tried in the first call. In the call that follows, its second letter is tried, and so on. So the search reaches it.
- **None appears twice:** two different paths differ at some position, so the words differ there too.
- **The undo is right:** when a call returns, the text is as long as before the call. So `deleteCharAt(position)` removes exactly the letter that this loop has added.

**The 20-second version to say to the interviewer:**

> "Each call handles one digit. It tries every letter of the digit, and for each one it calls itself for the rest. So every combination of letters is reached by exactly one path. After each call I remove the letter, so the shared text is clean for the next one. There are at most 4 to the n words with n letters, and I need only one word at a time in memory."

#### Dry run

`digits = "27"`

| Call | `current` | Digit | What happens |
|---|---|---|---|
| 1 | (empty) | 2 | add `a` |
| 2 | `a` | 7 | add `p` |
| 3 | `ap` | none left | **save** `ap` |
| | `a` | | undo: `p` comes off, add `q` |
| 4 | `aq` | none left | **save** `aq` |
| | `a` | | undo, add `r` |
| 5 | `ar` | none left | **save** `ar` |
| | `a` | | undo, add `s` |
| 6 | `as` | none left | **save** `as` |
| | `a`, then empty | | undo `s`; call 2 ends; undo `a`; call 1 adds `b` |
| 7 to 11 | `b`, `bp`, `bq`, `br`, `bs` | 7 | the same with `b`: four words |
| 12 to 16 | `c`, `cp`, `cq`, `cr`, `cs` | 7 | the same with `c`: four words |

16 calls: 1 for the empty word, 3 with one letter, 12 with two.

#### Java code

```java title="Approach 3: one call per digit (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final String[] KEYS = {
        "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"
    };

    public List<String> letterCombinations(String digits) {
        List<String> answers = new ArrayList<>();
        extend(digits, new StringBuilder(), answers);
        return answers;
    }

    /** current holds one letter for each of the first current.length() digits. */
    private static void extend(String digits, StringBuilder current, List<String> answers) {
        int position = current.length();
        if (position == digits.length()) {
            answers.add(current.toString());             // toString copies the letters
            return;
        }
        String letters = KEYS[digits.charAt(position) - '0'];
        for (int j = 0; j < letters.length(); j++) {
            current.append(letters.charAt(j));           // choose
            extend(digits, current, answers);            // go on with the next digit
            current.deleteCharAt(position);              // undo
        }
    }
}
```

The table `KEYS` starts with two empty entries for the keys 0 and 1. So digit d is found at index d, and no subtraction is needed.

#### Time complexity

**O(n · 4^n)** in the worst case, where n is the number of digits. There are at most 4^n words, and copying one costs n steps. The number of calls is 1 + 4 + … + 4^n at most, less than 4/3 · 4^n. For `"7979"` that is 341 calls.

More exactly, the time is n times the product of the letter counts. If no digit is 7 or 9, there are 3^n words.

The output has that many letters, so no algorithm can be faster in general.

#### Space complexity

**O(n) auxiliary space**: at most n + 1 calls wait at the same time, 5 for four digits, and one text of n letters. The output is not counted.

#### The bridge to the alternative

> "One question remains. What if somebody wants the word number 200, and not the 199 before it? The words come in a regular order, like the numbers on a mileage counter. So I can calculate a word directly from its number."

### Alternative: Read the word off its number

#### What I say out loud

> "The words are sorted like numbers on a counter: the last position turns fastest. So I number them from 0. The remainder of the number by the letter count of the last digit tells me the last letter. The quotient belongs to the digits before it."

#### Intuition

In decimal numbers, `number % 10` is the last digit and `number / 10` is the rest. Here the "base" may be different at each position: 3 for the key 2, and 4 for the key 7. This is called a **mixed radix**.

```text
digits = "27"        word number 6

position 1:  key 7 has 4 letters     6 % 4 = 2  -> r      6 / 4 = 1
position 0:  key 2 has 3 letters     1 % 3 = 1  -> b      1 / 3 = 0

word: br
```

#### Algorithm

1. Multiply the letter counts: that is the number of words.
2. For each number from 0 up, build its word from the last position to the first with `%` and `/`.

#### Why it is correct

Each number below the product has exactly one representation in this mixed base, and each choice of letters belongs to exactly one number. So the numbers 0 to `total − 1` and the words match one to one.

#### Dry run

`digits = "27"`, `total` = 3 · 4 = 12.

| Number | Position 1: index in `pqrs` | Position 0: index in `abc` | Word |
|---|---|---|---|
| 0 | 0 % 4 = 0 | 0 % 3 = 0 | `ap` |
| 1 | 1 % 4 = 1 | 0 | `aq` |
| 3 | 3 % 4 = 3 | 0 | `as` |
| 4 | 4 % 4 = 0 | 1 | `bp` |
| 6 | 6 % 4 = 2 | 1 | `br` |
| 11 | 11 % 4 = 3 | 2 | `cs` |

#### Java code

```java title="Alternative: read the word off its number"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final String[] KEYS = {
        "", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"
    };

    public List<String> letterCombinations(String digits) {
        int total = 1;
        for (int i = 0; i < digits.length(); i++) {
            total *= KEYS[digits.charAt(i) - '0'].length();
        }
        List<String> answers = new ArrayList<>();
        for (int number = 0; number < total; number++) {
            answers.add(answer(digits, number));
        }
        return answers;
    }

    /** The answer with this number, counted from 0 in alphabetical order. */
    private static String answer(String digits, int number) {
        char[] word = new char[digits.length()];
        for (int i = digits.length() - 1; i >= 0; i--) {  // the last position turns fastest
            String letters = KEYS[digits.charAt(i) - '0'];
            word[i] = letters.charAt(number % letters.length());
            number /= letters.length();
        }
        return new String(word);
    }
}
```

#### Time complexity

**O(n · 4^n)** for all words, and O(n) for one word. For `"7979"`, word number 200 is `swrw`, found with four divisions.

#### Space complexity

**O(n) auxiliary space** for one word. There is no recursion.

## 5. Comparison table

n = number of digits, at most 4. There are at most 4^n words of n letters, so the output alone has n · 4^n letters. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Four nested loops | O(n · 4^n), n ≤ 4 only | O(n · 4^n), n ≤ 4 only | O(1) |
| 2. Make a list of beginnings longer | O(n · 4^n) | O(n · 4^n) | O(n · 4^(n−1)) |
| 3. One call per digit | O(n · 4^n) | O(n · 4^n) | O(n) |
| Alternative: read the word off its number | O(n · 4^n) | O(n · 4^n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Four nested loops | No idea needed; correct within the limits | The limit is built into the shape of the code | Only to start talking, or if the length is fixed forever |
| 2. Make a list of beginnings longer | No recursion; nothing to undo | Holds a whole level in memory | When you want the least risk of a mistake |
| 3. One call per digit | Any length; little memory; easy to extend with rules | You must not forget the undo | The answer |
| Alternative: read the word off its number | Any single word in O(n); easy to pause and continue | Less familiar; the product can overflow for long inputs | When words are needed one at a time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The interviewer usually wants to see that you can write a clean recursion with an undo. It also carries over to follow-ups in which some words are forbidden.

**Is it optimal?** Yes. The output has up to n · 4^n letters, and the program takes time in proportion to that.

**When Approach 2 is as good:** always, at these limits. It is a few lines, and there is no undo to forget. If you feel unsure with recursion on that day, give Approach 2 and say that you can also write it recursively.

**When to stop:** after Approach 3 is traced. There are at most 256 words. Any further work on speed would be wasted.

## 7. Interview script: code it and test it

### What I say while coding

> "First the table. Two empty strings at the front, so the index is the digit itself. I type it carefully: `pqrs` and `wxyz` have four letters."

> "The helper gets the digits, the text so far and the list. I don't need a separate position: the length of the text tells me which digit is next."

> "If the length equals the number of digits, I save `toString()` and return."

> "`digits.charAt(position)` is a character, so I subtract `'0'` to get the number."

> "Then the loop: append, recurse, delete. The delete uses `position`, because that is where this call has put its letter."

### Testing out loud

**Normal case, `"23"`:** `a` first, then `d`, `e`, `f`: `ad`, `ae`, `af`. Then `b` and `c` in the same way. 9 words. Correct.

**One digit, `"2"`:** the first call adds `a`, the next call saves it. Undo, `b`, undo, `c`. The result is `a`, `b`, `c`. Correct.

**A key with four letters, `"9"`:** `w`, `x`, `y`, `z`. The loop uses the length of the string, so the fourth letter is not lost. Correct.

**The same digit twice, `"22"`:** `aa`, `ab`, `ac`, `ba`, `bb`, `bc`, `ca`, `cb`, `cc`. Both `ab` and `ba` are there. Correct.

**The largest input, `"7979"`:** 4 · 4 · 4 · 4 = 256 words, from `pwpw` to `szsz`. 341 calls, at most 5 at a time. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | 7 and 9, equal digits, no 0 or 1 |
| Example | 2 min | `"27"` by hand, the number of words is a product |
| First version in words | 2 min | Nested loops, and why their number is a problem |
| Improve | 3–4 min | The list of beginnings in a sentence, then the recursion |
| Code | 6–8 min | Table, helper, undo |
| Trace | 4 min | `"27"` until the first letter changes |
| Challenges and follow-ups | the rest, about 20 min | Real words from a dictionary, longer inputs, single words |

**Where the time should go:** this problem is short. So expect more follow-ups than usual, and write the first solution without hurry but without detours. The table of letters is the place where a typing mistake is easy and hard to find.

**If you get stuck:**

1. Write the version for exactly two digits, with two loops.
2. Say what the inner loop needs to know: the text so far, and which digit it handles. These are the parameters of the method.
3. If the undo confuses you, pass `current + letter` as a new string. Then there is nothing to undo.
4. If recursion does not work out, write Approach 2.

## 9. Interviewer challenges

### About the approach

#### The title says "combinations". Why do you have no start index, as in other combination problems?

**What they are testing:** whether you recognise the shape of a problem, or follow its name.

**How to reason:** ask what a start index is good for. It prevents that the same group is built in several orders. Can that happen here?

**What I say:** "In a problem like 'choose 2 of 5 numbers', all picks come from the same pool, so {1, 3} and {3, 1} would be the same group. A start index prevents that. Here each position has its own pool, and the position matters: `ab` and `ba` are different answers for the digits 22. So it's a Cartesian product. Every call loops over all letters of its own digit."

**Nuance:** with a start index in the inner loop, `"22"` would lose `ba`, `ca` and `cb`. The lesson [[a9-combinations|Combinations]] compares these shapes side by side.

#### Is this really backtracking, if nothing is ever rejected?

**What they are testing:** whether you can use the term precisely.

**How to reason:** separate the technique (choose, recurse, undo) from what usually makes it valuable (cutting branches).

**What I say:** "The mechanics are the same: choose, go deeper, undo. But there's no rule that could cut a branch, so the search visits the whole tree. That's fine here, because every leaf is an answer. The recursion pays off when a rule is added, for example 'only real words'. Then I can stop at a beginning that no word has."

**Nuance:** without such a rule, the list version does the same amount of work. The honest advantages of the recursion are its memory, O(n), and that it is easy to extend.

### About complexity

#### What exactly is the running time?

**What they are testing:** whether you define your variables and notice the second factor.

**How to reason:** count the words, then the cost of one word.

**What I say:** "With n digits there are at most 4 to the n words. Saving one copies n letters. So O(n · 4^n). The recursion adds at most 4/3 · 4^n calls with constant work each. With the given limit n ≤ 4, that's at most 256 words and 341 calls."

**Nuance:** 4^n is reached only if all digits are 7 or 9. With a digits that have three letters and b digits that have four, there are exactly 3^a · 4^b words.

#### Could the input be much longer, say 20 digits?

**What they are testing:** whether you see that the output is the limit.

**How to reason:** calculate the number of words before thinking about code.

**What I say:** "Even with three letters per key, 3^20 is about 3.5 billion words of 20 letters. No program can return them as a list. The recursion would still use very little memory, so I could hand out the words one after the other. But I'd first ask what they're needed for. Probably only real words, and then I'd start from the dictionary."

**Nuance:** the depth of the recursion is no problem, only 21 calls. The list is.

## 10. Follow-up questions the interviewer might ask

**"What if the input can be empty?"**
Then it depends on what is wanted, so ask. My code would return a list with one empty word, because an empty text already has all its letters. An older form of this problem expects an empty list. One line at the top does that: `if (digits.isEmpty()) return answers;`. O(1) time and space.

**"Return only real words, for a dictionary of W words."**
Turn it round: translate each dictionary word into digits, and keep the words whose digits match. O(total length of the dictionary) time, O(n) extra memory. For many questions, store the words in a hash map from digits to words. One question then costs O(n) expected time, plus the output.

**"The same, but show the possible words while the user types."**
Put the dictionary into a prefix tree and walk down all branches that fit the digits so far. Branches without real words disappear at once. With each digit, the set of reached nodes is updated. The time per digit is proportional to the number of nodes in that set. See [[nc-word-search-ii|Word Search II]] for such a tree in a search.

**"Give me only the k-th word."**
The alternative: O(n) time and O(n) space. For long inputs, use `long` for the numbers, and stop multiplying when the product exceeds k.

**"How many words are there?"**
The product of the letter counts. O(n) time, O(1) memory. Nothing has to be listed.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Calculating the letters with "three per key".** The formula `'a' + 3 · (digit − 2)` works for 2 to 6. For 7 it gives p, q, r and loses the s. For 8 it then gives s, t, u. All keys after the 7 are wrong. A test with `"23"` does not show it.
- **Treating equal digits as one choice.** `"22"` has 9 words, not 3.
- **Announcing O(3^n).** It is right for most keys, but 7 and 9 have four letters.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Forgetting to remove the letter
> With the skeleton of section 13, `"23"` then gives `ad`, `ade`, `adef`, `adefbd`, … The words grow and grow. In Approach 3, the position is read from the length of the text, so the same mistake ends in a `StringIndexOutOfBoundsException`.

> [!MISTAKE] Using the character as an index
> `KEYS[digits.charAt(position)]` without `- '0'` asks for index 50 for the digit 2, because `'2'` has the character code 50. The result is an `ArrayIndexOutOfBoundsException`.

- **Only one empty entry at the front of the table:** all keys are shifted by one. `"2"` gives `d`, `e`, `f`.
- **Saving in every call, not only at the end:** `"2"` gives an empty word, `a`, `a`, `b`, `b`, `c`, `c`, if the save at the end is still there too.
- **Adding to the list that the loop walks through** in Approach 2: a `ConcurrentModificationException`.

## 12. Pattern recognition

**The pattern:** one choice per position, and every position has its own options. All ways together form a Cartesian product. A recursion with one level per position, or a list that grows level by level, produces it.

**Signals in the problem statement:**

- "All possible …", and each element of the input offers a few options.
- The order of the positions is fixed.
- The number of positions is not known when you write the code.

**Related problems in this list:**

- [[nc-generate-parentheses|Generate Parentheses]]: two options per position, and a rule that forbids some of them.
- [[nc-subsets|Subsets]]: also one choice per element, "take it" or "leave it out".
- [[nc-combinations|Combinations]]: all picks come from one pool, so a start index is needed.
- [[nc-word-search|Word Search]]: the same rhythm of choosing and undoing, on a grid.

**Takeaway:** when you want to write "as many nested loops as there are elements", write one method that contains one loop and calls itself for the next element.

## 13. 60-second revision card

**Key insight:** a call is a loop over the letters of one digit. The next digit is handled by the next call. So the depth of the recursion replaces the number of nested loops.

**Invariant:** the text holds one letter for each of the first `pos` digits, and every call leaves the text as it found it.

**Complexity:** O(n · 4^n) time for n digits, at most 256 words here. O(n) auxiliary space.

**Code skeleton:**

```java title="Letter combinations: one call per digit"
import java.util.ArrayList;
import java.util.List;

class Solution {
    static final String[] KEYS = {"", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};

    public List<String> letterCombinations(String digits) {
        List<String> out = new ArrayList<>();
        go(digits, 0, new StringBuilder(), out);
        return out;
    }

    static void go(String digits, int pos, StringBuilder cur, List<String> out) {
        if (pos == digits.length()) { out.add(cur.toString()); return; }
        for (char ch : KEYS[digits.charAt(pos) - '0'].toCharArray()) {
            cur.append(ch);
            go(digits, pos + 1, cur, out);
            cur.deleteCharAt(pos);
        }
    }
}
```

**Main traps:**

- 7 and 9 have four letters. Use a table.
- Subtract `'0'` from the character.
- Remove the letter after the call.
- No start index: every digit has its own letters.

**What to say in one breath:** "Each call handles one digit: it tries every letter, calls itself for the next digit, and removes the letter again. When every digit has a letter, I save a copy. There are at most 4 to the n words with n letters, so that's the running time, and apart from the output I need only one word and n calls."
