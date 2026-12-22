---
problemId: nc-extra-characters-in-a-string
title: Extra Characters in a String
source: neetcode
sourceUrl: https://leetcode.com/problems/extra-characters-in-a-string/
difficulty: medium
patterns: [trie, dynamic-programming]
relatedLessons: [a11-1d-dp, a12-trie, a11-memoization, a2-hashing]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a string `s` and a list of different words. Pick pieces of `s` that are words from the list. The pieces must not overlap. Letters that are in no piece are **extra**. Return the smallest possible number of extra letters.

A word may be used several times, and words may stay unused.

**Example 1**

- Input: `s = "leetscode"`, `dictionary = ["leet", "code", "leetcode"]`
- Output: `1`
- Why: `leet` + s + `code`. Only the `s` in the middle is extra. The word `leetcode` does not occur, because of this `s`.

**Example 2**

- Input: `s = "sayhelloworld"`, `dictionary = ["hello", "world"]`
- Output: `3`
- Why: the letters `s`, `a`, `y` are extra.

**What the problem statement guarantees**

- `s` has between 1 and 50 letters.
- There are between 1 and 50 words, each with 1 to 50 letters.
- All letters are lowercase, a to z. The words are distinct.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rest of the page stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve `abcde` with the words `ab`, `abc`, `cde` on paper. Which word do you take at the beginning, and why?
3. Think about the first letter only: what can happen to it?
4. Write a correct version, then ask yourself what it computes more than once.

> [!HINT] Hint 1: a small nudge
> The first letter is either extra or the beginning of a word that you take. After this decision, what is left is a shorter string with the same question.

> [!HINT] Hint 2: the kind of tool you need
> The rest always runs from some position to the end of `s`. There are at most 51 such rests. Compute the best result for each of them once, and keep it in an array.

> [!HINT] Hint 3: almost the whole plan
> `extra[i]` is the smallest number of extra letters from position i on, and `extra[n] = 0`. Go from right to left. Start with `1 + extra[i + 1]`, which means that letter i is extra. For every end, if the piece from i to there is a word, compare with `extra` at the position behind the piece. The answer is `extra[0]`.

**Check yourself before revealing the walkthrough**

- [ ] `abcde` with `ab`, `abc`, `cde` gives 0, not 2
- [ ] A string in which no word occurs gives its full length
- [ ] The string itself may be a word
- [ ] I can explain why taking the longest word first is wrong

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose pieces of `s` that are in the dictionary, without overlaps, and I want as few letters as possible left over. Can I use a word more than once?

**Interviewer:** Yes, if it occurs more than once.

**Me:** Do I have to use every word?

**Interviewer:** No.

**Me:** And if no word occurs in `s`, the answer is the length of `s`?

**Interviewer:** Right.

**Me:** Let me try an example where I can go wrong: `abcde` with `ab`, `abc` and `cde`. My first impulse is to take the longest word at the beginning, `abc`. Then `de` is left, and no word fits. Two extra letters. If I take the shorter `ab`, then `cde` fits, and nothing is left over. So the longest word isn't always right.

**Interviewer:** Would the shortest one be right?

**Me:** No. With the words `ab` and `abc` and the string `abc`, the shortest one leaves the `c`. So I can't decide by looking at the words alone. I have to know how well the rest can be solved. That's what I want to compute.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| `s` has at most 50 letters | At most 1275 pieces (pairs of a start and an end). Checking each one is cheap. But 2^49 ways to cut the string are too many. |
| At most 50 words with at most 50 letters | At most 2500 letters in the dictionary. Any structure for them is small. |
| Lowercase letters only | An array with 26 entries can stand for "the next letter". |
| Words are distinct | A set loses nothing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Words can be used again | After a piece, only the position matters, not which words are gone. |
| Words can stay unused | No bookkeeping of used words. |
| Only the number is wanted | I don't have to store the pieces themselves. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two pieces may touch each other | In example 2, `hello` and `world` do. "Not overlapping" allows it. |

### Edge cases I will keep in mind

- One letter that is a word, and one letter that is not.
- No word occurs in `s`.
- `s` itself is a word.
- A word is longer than `s`.
- The same word is used several times: `aaaa` with `aa`.
- Words that overlap in `s`: `abcd` with `abc` and `bcd`.
- An extra letter at both ends: `xaby` with `ab`.
- 50 equal letters, and all lengths are words.

## 4. Think out loud: from first idea to best solution

> "I decide about the first letter and leave the rest to a recursion. The rest is always a suffix of the string, so there are few different questions. I store the answers. Then there is only one thing left to improve: how I find out which pieces are words."

In this section, **n** is the length of `s`, and **S** is the total length of all words in the dictionary.

All dry runs use `s = "abcde"` and the words `ab`, `abc`, `cde`.

### Approach 1: Decide letter by letter (exponential)

#### What I say out loud

> "What can happen to the first letter? It is extra, or it begins a word that I take. In the first case I count one and go on with the next letter. In the second case I go on behind the word. I try everything and keep the smallest result. It's correct, but the number of calls explodes when many words fit."

#### Intuition

After the first decision, the rest of the string is a problem of the same kind, only shorter. The solution can call itself for it. That is **[[a1-recursion|recursion]]**.

```mermaid title="Calls of fewest for abcde. The number is the position where the rest begins"
flowchart TD
    A["0: abcde"] -->|"a is extra"| B["1: bcde"]
    A -->|"take ab"| C["2: cde"]
    A -->|"take abc"| D["3: de"]
    B -->|"b is extra"| E["2: cde"]
    C -->|"c is extra"| F["3: de"]
    C -->|"take cde"| G["5: end, 0 extra"]
    E --> H["the same calls as below the other 2"]
    F --> I["d and e are extra"]
    D --> J["the same calls as below the other 3"]
```

Notice how often the same position appears. The rest `cde` is solved twice and `de` three times.

#### Algorithm

`fewest(i)` is the smallest number of extra letters in the part from i on.

1. If i = n, return 0.
2. `best = 1 + fewest(i + 1)`: letter i is extra.
3. For each end behind i: if the piece from i to there is a word, `best = min(best, fewest(end))`.
4. Return `best`.

#### Why it is correct

In every solution, letter i is extra or it is the first letter of exactly one chosen piece. It cannot be in the middle of a piece, because we start at i. So the cases cover everything. In each case, the rest behind it can be solved on its own, and a better result for the rest gives a better total.

#### Dry run

The 15 calls in their order. The indentation shows who called whom.

```text
fewest(0) abcde
    fewest(1) bcde          a is extra
        fewest(2) cde       b is extra
            fewest(3) de    c is extra
                fewest(4) e
                    fewest(5)   returns 0
            fewest(5)       take cde, returns 0
    fewest(2) cde           take ab: everything again
        fewest(3) de
            fewest(4) e
                fewest(5)
        fewest(5)           take cde, returns 0
    fewest(3) de            take abc: again
        fewest(4) e
            fewest(5)
```

| Position | Calls | Returns | Best choice |
|---|---|---|---|
| 5 | 5 | 0 | nothing left |
| 4 | 3 | 1 | e is extra |
| 3 | 3 | 2 | d and e are extra |
| 2 | 2 | 0 | take cde |
| 1 | 1 | 1 | b is extra, then cde |
| 0 | 1 | 0 | take ab, then cde |

15 calls for 6 different questions.

#### Java code

```java title="Approach 1: decide letter by letter (only for small strings)"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public int minExtraChar(String s, String[] dictionary) {
        return fewest(s, 0, new HashSet<>(List.of(dictionary)));
    }

    /** The fewest extra characters in s[i..]. */
    private static int fewest(String s, int i, Set<String> words) {
        if (i == s.length()) {
            return 0;
        }
        int best = 1 + fewest(s, i + 1, words);          // s[i] is extra
        for (int end = i + 1; end <= s.length(); end++) {
            if (words.contains(s.substring(i, end))) {   // s[i..end-1] is a word
                best = Math.min(best, fewest(s, end, words));
            }
        }
        return best;
    }
}
```

#### Time complexity

Exponential in the worst case. If `s` consists of n times the letter `a`, and `a`, `aa`, `aaa`, … are all words, I counted 17,711 calls for n = 10 and 2,178,309 for n = 15. The counts are Fibonacci numbers, and they grow by a factor of about 2.6 per letter. For n = 50 there would be about 9 · 10^20 calls.

If no word fits anywhere, there are only n + 1 calls. So a test with few matches does not show the problem.

#### Space complexity

**O(n)** for the depth of the recursion, at most 51 calls here. In addition there are the set with the words and one piece at a time.

#### The bridge to the next approach

> "The result depends on i alone. It doesn't matter which words I took before. So there are n + 1 different results, and I computed some of them several times. If I store each one, every position is worked out once. I can also drop the recursion: position i needs only positions behind it, so I fill an array from right to left."

### Approach 2: One number per position, with a hash set (recommended here)

#### What I say out loud

> "`extra[i]` is the smallest number of extra letters from i to the end. `extra[n]` is 0. For each i from the right, I first assume that the letter is extra: `1 + extra[i + 1]`. Then I try every end. If the piece is in the set, I compare with `extra[end]`. With 50 letters there are 1275 pieces, so this is done in no time."

#### Intuition

Storing the results of subproblems that come up again is **[[a11-1d-dp|dynamic programming]]**. Here is the array for the example, with the two choices that matter:

```text
index        0     1     2     3     4     5
letter       a     b     c     d     e    end
extra        0     1     0     2     1     0
             |           ^ |               ^
             +---- ab ---+ +----- cde -----+
```

The value at 0 comes from the value at 2, and that one from the value at 5. The word `abc` would lead to index 3, where the value is 2. That is why the longest word is a bad choice here, and the array shows it without trying anything twice.

#### Algorithm

1. Put the words into a `HashSet`.
2. Create `extra` with n + 1 entries. `extra[n]` stays 0.
3. For i from n − 1 down to 0:
   - `extra[i] = 1 + extra[i + 1]`;
   - for each `end` from i + 1 to n: if the piece from i to `end − 1` is a word, `extra[i] = min(extra[i], extra[end])`.
4. Return `extra[0]`.

#### Why it is correct

**Invariant:** when position i is handled, `extra[j]` is the right answer for the part from j on, for every j > i.

- For the part from i on, there are only the cases from Approach 1: letter i is extra, or a piece begins at i. All of them are tried.
- Each case reads an entry to the right, which is already final. Taking the minimum gives the best case.

**The 25-second version to say to the interviewer:**

> "Look at letter i. Either it's extra, then I pay one and continue at i + 1. Or it starts a word, then I pay nothing and continue behind that word. There is no third case. The best result for the rest doesn't depend on what I did before, so I can store it. I fill the array from right to left, and each entry only needs entries to its right."

#### Dry run

| i | Letter extra: `1 + extra[i + 1]` | Pieces that are words | `extra[i]` |
|---|---|---|---|
| 5 | (end) | | 0 |
| 4 | 1 + 0 = 1 | none | 1 |
| 3 | 1 + 1 = 2 | none | 2 |
| 2 | 1 + 2 = 3 | cde: `extra[5]` = 0 | 0 |
| 1 | 1 + 0 = 1 | none | 1 |
| 0 | 1 + 1 = 2 | ab: `extra[2]` = 0; abc: `extra[3]` = 2 | 0 |

The method looks up 1 + 2 + 3 + 4 + 5 = 15 pieces, and 3 of them are words. The answer is 0.

#### Java code

```java title="Approach 2: one number per position, with a hash set (recommended here)"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public int minExtraChar(String s, String[] dictionary) {
        Set<String> words = new HashSet<>(List.of(dictionary));
        int n = s.length();
        int[] extra = new int[n + 1];                        // extra[i]: fewest extra characters in s[i..]
        for (int i = n - 1; i >= 0; i--) {                   // extra[n] = 0: nothing is left
            extra[i] = 1 + extra[i + 1];                     // s[i] is extra
            for (int end = i + 1; end <= n; end++) {
                if (words.contains(s.substring(i, end))) {   // s[i..end-1] is a word
                    extra[i] = Math.min(extra[i], extra[end]);
                }
            }
        }
        return extra[0];
    }
}
```

#### Time complexity

There are n(n + 1)/2 pieces. For each, `substring` copies its letters, and the hash code reads them. So the total is **O(S + n³)** expected, if the hash codes spread well. In numbers: for n = 50, there are 1275 lookups, and the pieces have 22,100 letters together. That is far below the 10^8 simple steps that roughly fit into a second.

#### Space complexity

**O(n + S)**: the array and the set with the words.

#### The bridge to the next approach

> "For these limits I'm done. If the string had thousands of letters, the n³ would hurt. Where does the third n come from? From position i, I look up `a`, `ab`, `abc`, and read the first letters again each time. And I look up `abcd` and `abcde` although no word begins with `abcd`. I want to add one letter at a time and to know when it is hopeless. A tree of the words can do both."

### Approach 3: One number per position, with a trie (fastest, for long strings)

#### What I say out loud

> "The array stays the same. Only the test 'is this piece a word?' changes. I build a trie from the dictionary. For each i, I start at the root and follow the letters of `s`. If I stand on the end of a word, I compare with the number behind it. If there is no edge for the next letter, I stop: no word begins like this. That's one step per piece, so n² in place of n³."

#### Intuition

In a **[[a12-trie|trie]]**, each edge is a letter, and the way from the root to a node spells the beginning of a word. [[nc-implement-trie|Implement Trie]] explains the structure. For the three words:

```mermaid title="The trie for ab, abc, cde. A double border marks the end of a word"
flowchart TD
    R(("root")) -->|a| A["a"]
    A -->|b| AB[["ab"]]
    AB -->|c| ABC[["abc"]]
    R -->|c| C["c"]
    C -->|d| CD["cd"]
    CD -->|e| CDE[["cde"]]
```

The walk for i = 0 goes to `a`, `ab`, `abc`, and then there is no edge `d`. On the way it passes both words that start at 0. The words `ab` and `abc` share their first two letters, and the walk reads them once.

#### Algorithm

1. Insert all words into a trie. Mark the node at the end of each word.
2. `extra[n] = 0`. For i from n − 1 down to 0:
   - `extra[i] = 1 + extra[i + 1]`, and `node` = root;
   - for j from i on: move to the child for `s[j]`. If it is missing, stop. If a word ends there, `extra[i] = min(extra[i], extra[j + 1])`.
3. Return `extra[0]`.

Mind the index: j is the last letter of the piece, so the rest begins at j + 1. In Approach 2, `end` was already the position behind the piece.

#### Why it is correct

After the letter j, the current node stands for the piece from i to j. If the node is marked, the piece is a word, and the same comparison is made as in Approach 2. If an edge is missing, no word begins with this piece, so no longer piece from i can be a word either. Stopping loses nothing.

#### Dry run

| i | Walk | Ends of words | `extra[i]` |
|---|---|---|---|
| 4 | e: no edge | none | 1 |
| 3 | d: no edge | none | 2 |
| 2 | c, d, e | cde: `extra[5]` = 0 | min(3, 0) = 0 |
| 1 | b: no edge | none | 1 |
| 0 | a, b, c, then d: no edge | ab: `extra[2]` = 0; abc: `extra[3]` = 2 | min(2, 0, 2) = 0 |

10 steps, and each step reads one letter. Approach 2 looked up 15 pieces with 35 letters.

#### Java code

```java title="Approach 3: one number per position, with a trie"
class Solution {
    private static class Node {
        final Node[] next = new Node[26];
        boolean isEnd;
    }

    public int minExtraChar(String s, String[] dictionary) {
        Node root = buildTrie(dictionary);
        int n = s.length();
        int[] extra = new int[n + 1];                        // extra[i]: fewest extra characters in s[i..]
        for (int i = n - 1; i >= 0; i--) {
            extra[i] = 1 + extra[i + 1];                     // s[i] is extra
            Node node = root;
            for (int j = i; j < n; j++) {
                node = node.next[s.charAt(j) - 'a'];
                if (node == null) {
                    break;                                   // no word starts with s[i..j]
                }
                if (node.isEnd) {                            // s[i..j] is a word
                    extra[i] = Math.min(extra[i], extra[j + 1]);
                }
            }
        }
        return extra[0];
    }

    private static Node buildTrie(String[] words) {
        Node root = new Node();
        for (String word : words) {
            Node node = root;
            for (int i = 0; i < word.length(); i++) {
                int edge = word.charAt(i) - 'a';
                if (node.next[edge] == null) {
                    node.next[edge] = new Node();
                }
                node = node.next[edge];
            }
            node.isEnd = true;
        }
        return root;
    }
}
```

#### Time complexity

**O(S + n²)** in the worst case: one step per letter to build the trie, and at most n(n + 1)/2 steps for all walks. For n = 50 that is at most 2500 + 1275 steps. If W is the length of the longest word, the walks take at most n · (W + 1) steps.

#### Space complexity

**O(S + n)**: at most S + 1 = 2501 nodes with 26 references each, and the array.

## 5. Comparison table

n = length of `s`, S = total length of the words.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Decide letter by letter | exponential if many words fit | about 2.6^n calls | O(n) recursion, O(S) set |
| 2. Array and hash set | O(S + n³) | more if many hash codes collide | O(S + n) |
| 3. Array and trie | O(S + n²) | O(S + n²) | O(S + n), 26 references per node |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Decide letter by letter | Follows the statement directly | Solves the same rest again and again | As the first step of the explanation |
| 2. Array and hash set | About ten lines, hard to get wrong | Reads long pieces repeatedly | These limits |
| 3. Array and trie | One step per letter, stops early | A second structure to write | Long strings or a big dictionary |

## 6. Which solution to give, and when to stop optimizing

Write Approach 2. With 50 letters, the difference between n³ and n² cannot be noticed, and the shorter program leaves fewer places for mistakes. Building the trie needs about 2500 steps itself, so for the largest input here it is not even certain to be faster.

Then say, without being asked: "The lookups cost n³ letters in total. If `s` were long, I would replace the set by a trie, and get n²." If the interviewer wants to see it, change it. The array and the outer loop stay as they are.

Is n² optimal? For the version with a trie, I do not claim that. With the automaton from section 10 there are better bounds for long strings. For this problem, stopping at Approach 2 with the outlook on Approach 3 is a complete answer.

## 7. Interview script: code it and test it

### What I say while coding

> "First the set, for fast membership tests."

> "The array has n + 1 entries. The last one is for the empty rest and stays 0, which is Java's default."

> "I go from right to left, because entry i needs entries behind it."

> "The first candidate is always possible: letter i is extra. So the entry has a valid value before I look at any word, and I need no 'infinity'."

> "The inner loop runs over `end`, the position behind the piece. It has to include n, or a word at the end of the string is never found. `substring(i, end)` does not include `end`, which fits."

### Testing out loud

**Normal case:** `abcde` with `ab`, `abc`, `cde`. The array from right to left: 0, 1, 2, 0, 1, 0. The answer is 0.

**Example 1:** `leetscode`. `code` is found at 5 and gives `extra[5]` = 0. The `s` at 4 is extra: `extra[4]` = 1. `leet` at 0 leads to 4: `extra[0]` = 1.

**Example 2:** `sayhelloworld`. `extra[8]` = 0 by `world`, `extra[3]` = 0 by `hello`, then three extra letters. 3.

**One letter:** `a` with `a`: 0. `a` with `b`: 1.

**No word occurs:** `xyz` with `a`. Every entry is one more than the next: 3.

**The string is a word:** `xyz` with `xyz`. At i = 0 the last `end` finds it: `extra[3]` = 0. The answer is 0.

**A word longer than `s`:** `ab` with `abc`. No piece equals it. 2.

**The same word several times:** `aaaa` with `aa`: 0, two pieces. With three letters, `aaa`, one letter stays: 1.

**Overlapping words:** `abcd` with `abc`, `bcd`. Only one of them can be used. The array is `[1, 0, 2, 1, 0]`, the answer is 1.

**Extra letters at both ends:** `xaby` with `ab`: 2.

**50 equal letters, all lengths are words:** 0, after 1275 lookups.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Reuse, unused words, what "extra" means |
| Counterexample to the greedy idea | 3 min | `abcde` with `ab`, `abc`, `cde` |
| Recursion | 5 min | Two cases for the first letter |
| Array | 4 min | Definition, end value, direction |
| Code | 6 min | Set and two loops |
| Trace | 4 min | The array for the counterexample |
| Complexity | 4 min | Pieces times their length |
| Trie version | 8 min | Idea, then code if wanted |
| Follow-ups | the rest, about 8 min | Return the pieces, prices |

**Where the time should go:** the two cases for one letter. Once "extra or beginning of a word" is said in one sentence, the code follows it line by line.

**If you get stuck:**

1. Write the recursion first, and only then turn it into an array.
2. If you don't know what to store, finish this sentence: "The best result for the part from i to the end is …".
3. If the answer is too large, check that the piece at the very end is tried, and that `1 + extra[i + 1]` is the starting value.

## 9. Interviewer challenges

### About correctness

#### Why not always take the longest word that fits?

**What they are testing:** whether you can refute a greedy rule with an example.

**How to reason:** make the long word destroy a better one behind it.

**What I say:** "`abcde` with `ab`, `abc`, `cde`. The longest word at the beginning is `abc`, and then `de` is left: 2 extra letters. With `ab` and `cde`, there are none. The best choice depends on what comes after it, and a greedy rule does not look there."

**Nuance:** I ran the greedy version. It gives the right answer for both official examples. So passing the examples says nothing about this rule.

#### How do you know that storing one number per position is enough?

**What they are testing:** the condition for dynamic programming.

**How to reason:** what does the rest need to know about the past?

**What I say:** "Only where it begins. Words can be used again, so the past takes no word away. And the pieces before i cannot overlap with those behind it. So the best result for the rest is the same for every past, and one number is enough."

**Nuance:** if each word could be used only once, this would be false. The rest would also depend on the words that are gone.

### About complexity

#### You have two loops. Why do you say n³?

**What they are testing:** whether you know what `substring` and `contains` cost.

**How to reason:** look inside the inner loop.

**What I say:** "The loops give n²/2 rounds. In each round, `substring` copies the piece, and `contains` computes its hash code from all its letters. A piece has n/3 letters on average. That gives about n³/6 letters: 22,100 for n = 50."

**Nuance:** you can skip pieces that are longer than the longest word. Then the bound is n · W², where W is that length. For short words this is the cheapest improvement, one extra condition in the loop.

#### When is the trie worth it?

**What they are testing:** judgement.

**How to reason:** compare the work saved with the work and memory added.

**What I say:** "When the string and the words are long. With n and W in the thousands, the set reads billions of letters and the trie reads millions. With 50 letters, both are finished at once, and the trie only adds code."

**Nuance:** [[cses-word-combinations|Word Combinations]] is the same walk with 5000 letters and up to a million letters in the dictionary. There the trie makes the difference between too slow and fast enough.

## 10. Follow-up questions the interviewer might ask

**"Return the chosen pieces, not only the number."**
Go through the finished array from the left. At i, if `extra[i]` equals `1 + extra[i + 1]`, letter i can be extra: go to i + 1. Otherwise look for a word that starts at i and has `extra[end]` equal to `extra[i]`, take it, and go to `end`. This repeats the lookups on the way, so the bound stays O(n³) with the set, or O(n²) with the trie.

**"Each word has a value. Maximise the total value."**
The same array with a maximum: skip the letter and gain nothing, or take a word and gain its value. Same time and space.

**"Is it possible without any extra letter?"**
That is [[nc-word-break|Word Break]]. You can also check whether the answer here is 0, but a `boolean` array lets you stop at the first word that works.

**"The string has a million letters."**
With a trie the walks take O(n · W) steps, where W is the length of the longest word. If W is large as well, use the Aho–Corasick automaton. It goes over the string once and reports at each position all words that end there. If M is the number of reported occurrences, the time is O(26 · S + n + M). The array is then filled from left to right.

**"Letters arrive one at a time, and you need the answer after each one."**
Define the array for prefixes: `best[j]` is the result for the first j letters. A new letter adds one entry: `1 + best[j − 1]`, or `best[j − length]` for a word that ends here. Put the words into the trie backwards, and walk from the new letter to the left. O(W) per letter.

## 11. Common mistakes: reasoning and implementation

Every result below comes from running the mistake.

### Reasoning mistakes

- **Taking the longest word first.** `abcde` with `ab`, `abc`, `cde` gives 2 instead of 0.
- **Taking the shortest word first,** or stopping the walk in the trie at the first word. For `abc` with `a` and `abc`, stopping gives 2 instead of 0.
- **Forgetting that a letter may be extra although a word begins with it.** In `abcd` with `abc` and `bcd`, one best solution leaves the `a` and takes `bcd`.

### Implementation mistakes

> [!MISTAKE] Leaving out the last end
> With `end < n` in place of `end <= n`, no word at the end of the string is found. `leetscode` gives 5 instead of 1.

> [!MISTAKE] Overwriting instead of taking the minimum
> With `extra[i] = extra[end]` for every word that fits, the last word wins. `abcde` gives 2 instead of 0, because `abc` is tried after `ab`. Both official examples still pass.

- **Starting with "all letters from here are extra".** With `extra[i] = n - i` as the starting value and no `1 + extra[i + 1]`, a word further right is never reached by skipping a letter. `leetscode` gives 5 instead of 1.
- **Mixing up j and end.** In the trie version, the rest begins at `j + 1`.
- **An array with n entries.** `extra[n]` is read in the first round and needs its place.

## 12. Pattern recognition

**The pattern:** dynamic programming over positions of a string, with a dictionary for the pieces.

**Signals in the problem statement:**

- A string is cut into pieces from a list.
- "Minimum", "maximum", "how many ways" or "is it possible" about all ways to cut.
- After a cut, only the position matters.
- Small limits (50) allow a simple test for the pieces. Large limits ask for a trie.

**Related problems in this list:**

- [[cses-word-combinations|Word Combinations]]: count the ways without extra letters, with limits where the trie is needed.
- [[nc-word-break|Word Break]]: only ask whether it is possible without extra letters.
- [[nc-implement-trie|Implement Trie]]: the structure used in Approach 3.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: pieces that must be palindromes, and all ways are listed.
- [[nc-decode-ways|Decode Ways]]: pieces of one or two digits.

**Takeaway:** ask what can happen to one letter. Two cases, one array, and the dictionary only decides which jumps are allowed.

## 13. 60-second revision card

**Key insight:** letter i is extra, or it begins a word. In both cases the rest is a suffix, and its best result can be stored.

**Invariant:** when i is handled, `extra[j]` is final for all j > i.

**Complexity:** O(n³ + S) expected with a hash set, O(n² + S) with a trie. O(n + S) space.

**Code skeleton:**

```java title="Extra characters, core" fragment="public int minExtraChar(String s, String[] dictionary)"
Set<String> words = new HashSet<>(List.of(dictionary));
int n = s.length();
int[] extra = new int[n + 1];                            // extra[n] = 0
for (int i = n - 1; i >= 0; i--) {
    extra[i] = 1 + extra[i + 1];                         // s[i] is extra
    for (int end = i + 1; end <= n; end++) {
        if (words.contains(s.substring(i, end))) extra[i] = Math.min(extra[i], extra[end]);
    }
}
return extra[0];
```

**Main traps:**

- No greedy choice of the longest or the shortest word.
- `end` runs up to n, included.
- Start with `1 + extra[i + 1]`, then take minimums.

**What to say in one breath:** "`extra[i]` is the smallest number of extra letters from i on. Either letter i is extra, one plus the next entry, or a word starts there and I jump behind it for free. I fill it from right to left. With a hash set that's cubic in 50 letters, and for long strings I'd walk a trie and get n squared."
