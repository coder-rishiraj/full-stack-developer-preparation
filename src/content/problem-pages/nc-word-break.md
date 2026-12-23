---
problemId: nc-word-break
title: Word Break
source: neetcode
sourceUrl: https://leetcode.com/problems/word-break/
difficulty: medium
patterns: [1d-dp, dynamic-programming, memoization, string, hashing, trie]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a11-partition-dp, a2-hashing, a12-trie]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a string `s` and a list of words, `wordDict`. Decide whether you can write `s` by putting words from the list one after the other, with nothing left over and nothing overlapping. You may use a word as often as you like, and you do not have to use all of them. Return `true` or `false`.

**Example 1** (a LeetCode example)

- Input: `s = "leetcode"`, `wordDict = ["leet", "code"]`
- Output: `true`
- Why: `leet` + `code`.

**Example 2** (a LeetCode example)

- Input: `s = "catsandog"`, `wordDict = ["cats", "dog", "sand", "and", "cat"]`
- Output: `false`
- Why: `cat` + `sand` and `cats` + `and` both cover `catsand`. After that `og` is left, and it is not a word. The word `dog` would need the `d` that was used already.

**What the problem statement guarantees**

- 1 ≤ length of `s` ≤ 300.
- 1 ≤ number of words ≤ 1000, and each word has 1 to 20 letters.
- `s` and all words contain only lowercase English letters.
- All words in the list are different.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The first idea is easy to write. The interesting question is how long it runs on a nasty input.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Do Example 2 by hand. Write down every place in the string where a word can end, if all letters before it are covered.
3. Write a first solution, however slow it is.
4. Try to find a string and a list on which your solution needs a very long time.
5. Improve it, and say how many steps it needs at most for 300 letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> In Example 2, you reach the rest `og` in two different ways. Does it matter for `og` how you got there?

> [!HINT] Hint 2: the kind of tool you need
> A string of n letters has only n + 1 places where a cut can be. For each place there is one yes-or-no question. Answer each question once and store the answer.

> [!HINT] Hint 3: almost the whole plan
> Keep one boolean for each place from 0 to n: can the letters before this place be covered by words? Place 0 is true. Go from left to right. A place is true if some earlier place is true and the letters between the two form a word. No word is longer than 20 letters, so you do not have to look back further than that. The answer is the boolean of place n.

**Check yourself before revealing the walkthrough**

- [ ] `"applepenapple"` with `["apple", "pen"]` gives `true`, since a word may be used twice
- [ ] `"abcd"` with `["a", "abc", "b", "cd"]` gives `true`
- [ ] `"aaaaaaa"` with `["aaaa", "aaa"]` gives `true`
- [ ] 299 times `a` followed by one `b`, with the words `a`, `aa`, … up to 20 letters, gives `false` at once
- [ ] I can say why place 0 is true

## 3. Interview script: understand the problem (≈3 min)

**Me:** I have to cut the string into pieces, and every piece must be in the list. May I use the same word twice?

**Interviewer:** Yes, as often as you want.

**Me:** Do I return the cuts, or only whether they exist?

**Interviewer:** Only `true` or `false`.

**Me:** My first impulse is to read from the left and take a word whenever one fits. But the list can contain `cat` and `cats`. Then I have a choice, and the choice may be wrong. Let me do `catsandog` by hand. I number the places between the letters, so a cut has a number.

```text
 0   1   2   3   4   5   6   7   8   9      places
 | c | a | t | s | a | n | d | o | g |
 |----cat----|-----sand------|              0 -> 3 -> 7
 |-----cats------|----and----|              0 -> 4 -> 7
                             |--og---|      "og" is not a word
```

**Me:** Two different beginnings, and both end at place 7. From there it is the same question for both: can `og` be covered? It can't. So the answer is `false`.

**Interviewer:** What do you notice?

**Me:** I answered the question for `og` twice, and once would be enough. The past doesn't matter for the rest. Only the place matters.

**Interviewer:** Good. Keep that thought.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length of `s` ≤ 300 | There are only 301 places for a cut, but up to 2^299 sets of cuts. I must not try them all. |
| Each word has 1 to 20 letters | A piece longer than 20 letters can't be a word. From any place I only look 20 letters back. No word is empty, so each word moves me forward. |
| 1 ≤ number of words ≤ 1000 | Comparing a piece with every word is up to 1000 comparisons. A hash set makes this one lookup. |
| Only lowercase English letters | 26 possible letters. That suits a tree of letters, if I want one. |
| All words are different | Nothing to clean up. Duplicates would do no harm here anyway. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A word may be used many times | I never remove a word, and I don't have to remember which words I used. |
| Only yes or no is wanted | One boolean per place is enough. I can stop at the first success. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may build a set from the list | It costs up to 20,000 letters of memory. The list itself stays unchanged. |
| One call, one text | If many texts came for the same list, I'd build the set once and keep it. |

### Edge cases I will keep in mind

- The smallest input that works: `"a"` with `["a"]`.
- A word that is longer than the text: `"a"` with `["aa"]`.
- The text can only be covered in part: `"ab"` with `["a"]`.
- Taking the longest fitting word is wrong: `"abcd"` with `["a", "abc", "b", "cd"]`.
- Taking the shortest fitting word is wrong: `"aaaaaaa"` with `["aaaa", "aaa"]`.
- A very repetitive text without a solution: 299 times `a`, then `b`.

## 4. Think out loud: from first idea to best solution

> "At a place in the string I may have several words to choose from, and I can't know which is right. So I try all of them, with recursion. That repeats work, because different beginnings lead to the same place. I remember the places that failed. Then I turn the question round and fill a table from left to right. After that I look at the cost of one place: how far back do I have to look, and how expensive is it to look up a piece?"

### Approach 1: Try every first word (too slow)

#### What I say out loud

> "canBreak(start) answers: can the text from place `start` to the end be covered? I try each end. If the piece from start to end is a word, I ask the same question for the rest. If any rest works, I'm done. If I'm at the end of the text, nothing is left, so the answer is true."

#### Intuition

Someone who covers the text with words must begin with some first word. I don't know which one, so I try each. After the first word, the rest is the same kind of problem with a shorter text.

Here are all calls for `catsandog`. An arrow is a word that fits.

```mermaid title="All calls for catsandog"
flowchart TD
    A["canBreak(0): catsandog"] -->|cat| B["canBreak(3): sandog"]
    A -->|cats| C["canBreak(4): andog"]
    B -->|sand| D["canBreak(7): og = false"]
    C -->|and| E["canBreak(7): og = false, again"]
```

Notice the two boxes at the bottom. They are the same question. Here the repeated part is tiny. In a longer text each repeated box would have a whole tree below it.

#### Algorithm

1. Put all words into a hash set.
2. `canBreak(start)`: if `start` is the length of the text, return `true`.
3. For each `end` from `start + 1` to the length: if the piece from `start` to `end` is in the set and `canBreak(end)` is true, return `true`.
4. If no `end` worked, return `false`.

#### Why it is correct

- **A `true` is right:** it is only returned after a chain of pieces, all in the set, that reaches the end of the text without a gap.
- **A `false` is right:** every way to cover the rest has a first word, and this word ends at one of the tried places. So if a way existed, the loop would find it.
- **The end of the text is `true`:** nothing is left to cover, and zero words cover nothing.
- **It ends:** every word has at least one letter, so `start` grows with each call.

#### Dry run

`s = "catsandog"`, words `cats`, `dog`, `sand`, `and`, `cat`. Only pieces that are words are shown.

| Step | Call | What happens |
|---|---|---|
| 1 | `canBreak(0)` | `cat` is a word, so ask for place 3 |
| 2 | `canBreak(3)` | `sand` is a word, so ask for place 7 |
| 3 | `canBreak(7)` | `o` and `og` are not words: `false` |
| 4 | back in `canBreak(3)` | no longer piece fits: `false` |
| 5 | back in `canBreak(0)` | next word `cats`, so ask for place 4 |
| 6 | `canBreak(4)` | `and` is a word, so ask for place 7 |
| 7 | `canBreak(7)` | the same work as in step 3: `false` |
| 8 | back in `canBreak(4)`, then in `canBreak(0)` | nothing else fits: `false` |

In total 5 calls and 24 pieces looked up. The result is `false`.

#### Java code

```java title="Approach 1: try every first word (only for small inputs)"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public boolean wordBreak(String s, List<String> wordDict) {
        return canBreak(s, 0, new HashSet<>(wordDict));
    }

    /** Can the text from place start to the end be covered by words? */
    private static boolean canBreak(String s, int start, Set<String> words) {
        if (start == s.length()) return true;               // nothing left to cover
        for (int end = start + 1; end <= s.length(); end++) {
            if (words.contains(s.substring(start, end)) && canBreak(s, end, words)) {
                return true;
            }
        }
        return false;                                       // no first word leads to the end
    }
}
```

#### Time complexity

**Exponential in n**, the length of `s`. The bad case is a text such as `aaaa…ab` with the words `a`, `aa`, `aaa`, … Every set of cuts in the block of `a` is legal, and only at the very end does each of them fail because of the `b`.

I counted the calls for this text with all words of `a` up to 20 letters: 16 calls for 5 letters, 512 for 10, and 524,288 for 20. That is 2^(n − 1), since there are that many ways to choose the first cuts. For 25 letters it is 16,777,184. A text with 300 letters would never finish.

#### Space complexity

**O(n)** open calls, because each word moves forward by at least one letter. Each open call has one piece of the text in memory at a time, but the piece can be dropped before the next call starts. The set holds up to T letters, where T is the total length of all words (at most 20,000).

#### The bridge to the next approach

> "What is repeated? canBreak(7) is asked for every beginning that ends at place 7, and the answer can't change, because it depends only on the letters after place 7. There are only n + 1 different questions. A `true` ends the whole search at once. So the only thing worth remembering is a `false`."

### Approach 2: Remember the places that failed

#### What I say out loud

> "I add a boolean array `dead`. If a place turns out to be a dead end, I mark it. When I come to a marked place again, I return `false` at once. I don't need a third state for 'known to be true', because the first `true` goes all the way up."

#### Intuition

Think of a maze with numbered crossings. If you tried every path from crossing 7 and none leads out, you put up a sign: dead end. Later you come to the same crossing from another side. You read the sign and turn round.

Storing results of a recursion is called **[[a11-memoization|memoization]]**. If it is new to you, [[cses-dice-combinations|Dice Combinations]] introduces it from the beginning.

#### Algorithm

1. As in Approach 1, plus an array `dead` with one boolean per place, all `false` at first.
2. At the start of a call: if `dead[start]`, return `false`.
3. Before returning `false` at the end of a call: set `dead[start] = true`.

#### Why it is correct

The result of `canBreak(start)` depends on `s`, the words and `start`. The first two never change. So a place that failed once fails always. The mark is set only after every first word was tried, so it is never set too early.

#### Dry run

`catsandog` again. `x` is a dead place, `.` is not marked.

| Step | Call | What happens | `dead[0..9]` after |
|---|---|---|---|
| 1 | place 0 | `cat` fits, go to 3 | `. . . . . . . . . .` |
| 2 | place 3 | `sand` fits, go to 7 | `. . . . . . . . . .` |
| 3 | place 7 | nothing fits, **mark** | `. . . . . . . x . .` |
| 4 | back at 3 | nothing else fits, mark | `. . . x . . . x . .` |
| 5 | back at 0 | `cats` fits, go to 4 | `. . . x . . . x . .` |
| 6 | place 4 | `and` fits, go to 7 | `. . . x . . . x . .` |
| 7 | place 7 | **the mark is read**, `false` at once | `. . . x . . . x . .` |
| 8 | back at 4, then at 0 | nothing else fits, mark both | `x . . x x . . x . .` |

It looks up 22 pieces instead of 24. The result is `false`.

#### Java code

```java title="Approach 2: remember the places that failed"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public boolean wordBreak(String s, List<String> wordDict) {
        return search(s, 0, new HashSet<>(wordDict), new boolean[s.length() + 1]);
    }

    /** Can the text from place start to the end be covered? dead[p] = place p is known to fail. */
    private static boolean search(String s, int start, Set<String> words, boolean[] dead) {
        if (start == s.length()) return true;
        if (dead[start]) return false;                      // tried before, without success
        for (int end = start + 1; end <= s.length(); end++) {
            if (words.contains(s.substring(start, end)) && search(s, end, words, dead)) {
                return true;
            }
        }
        dead[start] = true;                                 // every first word was tried
        return false;
    }
}
```

#### Time complexity

**O(n³) expected**, assuming hash codes spread well, plus O(T) for the set. The loop runs at most once for each place. It cuts out up to n pieces, and cutting and hashing a piece costs as many steps as it has letters.

For 299 times `a` and one `b`, I counted 45,150 pieces with 4,545,100 letters in total. That is a fraction of a second at a rough 10^8 simple steps per second. The plain recursion would never finish.

#### Space complexity

**O(n + T)**: the array, up to n + 1 open calls, and the set. The deepest case has 301 open calls (300 times the word `a`), which is harmless.

#### The bridge to the next approach

> "This is fast enough for 300 letters. Can I avoid the recursion? The places get their marks from right to left. I could fill them with a loop in that order. But it feels more natural to turn the question round: not 'can the rest be covered from here', but 'can I reach this place from the start'. Then a loop from left to right works, and it's easier to talk about."

### Approach 3: Fill in the reachable places from left to right

#### What I say out loud

> "`reachable[end]` means: the first `end` letters can be covered by words. Place 0 is reachable, with no words. For every later place I ask for the **last** word. It starts at some earlier place. If that place is reachable and the piece in between is a word, then the new place is reachable too."

#### Intuition

Imagine stepping stones in a river, numbered 0 to n. You stand on stone 0. A word of the list is a jump from one stone to another. Which stones can you ever stand on?

```mermaid title="Stones and jumps for catsandog"
flowchart LR
    P0(("0")) -->|cat| P3(("3"))
    P0 -->|cats| P4(("4"))
    P3 -->|sand| P7(("7"))
    P4 -->|and| P7
    P6(("6, never reached")) -->|dog| P9(("9 = goal"))
```

Notice stone 6. The word `dog` does end at the goal, but it starts at a stone that nobody can stand on. A word in the right position is not enough. The place where it starts must be reachable.

Filling a table in a fixed order like this is called **[[a11-tabulation|tabulation]]**. Here each entry is a yes or no instead of a number.

#### Algorithm

1. Put the words into a set. Make a boolean array `reachable` for the places 0 to n. Set `reachable[0] = true`.
2. For each `end` from 1 to n, go through the places `start` from 0 to `end - 1`.
3. If `reachable[start]` is true and the piece from `start` to `end` is a word, set `reachable[end] = true` and stop looking.
4. Return `reachable[n]`.

#### Why it is correct

**Invariant:** when the round for `end` begins, all entries for smaller places are right.

- If the first `end` letters can be covered, there is a last word. It starts at some `start` below `end`, and the letters before it are covered by the other words. So `reachable[start]` is true, and the loop finds this pair.
- If the loop finds a pair, then the cover for `start` plus this word is a cover for `end`.
- **Why place 0 is `true`:** the last word can also be the only word. Then nothing is before it, and "nothing" must count as covered.

#### Dry run

`catsandog`. Only pieces that start at a reachable place are looked up.

| `end` | Pieces looked up (start: piece) | Result | Reachable places so far |
|---|---|---|---|
| 1 | 0: `c` | no | 0 |
| 2 | 0: `ca` | no | 0 |
| 3 | 0: **`cat`** | yes | 0, 3 |
| 4 | 0: **`cats`** | yes | 0, 3, 4 |
| 5 | 0: `catsa`, 3: `sa`, 4: `a` | no | 0, 3, 4 |
| 6 | 0: `catsan`, 3: `san`, 4: `an` | no | 0, 3, 4 |
| 7 | 0: `catsand`, 3: **`sand`** | yes, so `and` is not tried | 0, 3, 4, 7 |
| 8 | 0: `catsando`, 3: `sando`, 4: `ando`, 7: `o` | no | 0, 3, 4, 7 |
| 9 | 0: `catsandog`, 3: `sandog`, 4: `andog`, 7: `og` | no | 0, 3, 4, 7 |

20 pieces with 80 letters are looked up. Place 9 is not reachable, so the result is `false`.

#### Java code

```java title="Approach 3: fill in the reachable places from left to right"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public boolean wordBreak(String s, List<String> wordDict) {
        Set<String> words = new HashSet<>(wordDict);
        int n = s.length();
        boolean[] reachable = new boolean[n + 1];           // reachable[p] = the first p letters can be covered
        reachable[0] = true;                                // no letters, no words
        for (int end = 1; end <= n; end++) {
            for (int start = 0; start < end; start++) {     // where does the last word start?
                if (reachable[start] && words.contains(s.substring(start, end))) {
                    reachable[end] = true;
                    break;
                }
            }
        }
        return reachable[n];
    }
}
```

#### Time complexity

**O(n³) expected**, assuming hash codes spread well, plus O(T) for the set. There are n(n + 1)/2 pairs of `start` and `end`, which is 45,150 for n = 300. For each pair a piece with up to n letters may be copied and hashed. For the text of 299 times `a` and a `b` I counted 39,659 lookups with 4,490,760 letters.

#### Space complexity

**O(n + T)**: n + 1 booleans and the set. There is no recursion.

#### The bridge to the next approach

> "Look at the dry run for place 9. I looked up `catsandog` and `sandog`. But the longest word in the list has four letters. A piece with nine letters can't be a word, whatever it says. For the largest input I cut out pieces of up to 300 letters, and no word has more than 20. The expensive lookups are exactly the useless ones."

### Approach 4: Look back only as far as the longest word (recommended)

#### What I say out loud

> "I find the length of the longest word first. Then for each place I look back at most that far. I also turn the inner loop round, from near to far, so the short pieces come first. Everything else stays the same."

#### Intuition

With the longest word of length 4, only a small window of places before `end` matters.

```text
place         0   1   2   3   4   5   6   7   8   9
reachable     T   .   .   T   T   .   .   T   .   ?
                                  ^---------------^
                                  window for place 9: starts 5, 6, 7, 8
```

Notice that the places 0, 3 and 4 are reachable but outside the window. No word can jump from there to place 9. In the window only place 7 is reachable, so one lookup decides: `og`.

#### Algorithm

1. Put the words into a set, and find `longest`, the length of the longest word.
2. `reachable[0] = true`.
3. For each `end` from 1 to n, go through `start` from `end - 1` down to `end - longest`, but not below 0.
4. If `reachable[start]` is true and the piece is a word, set `reachable[end] = true` and stop looking.
5. Return `reachable[n]`.

#### Why it is correct

The table means the same as in Approach 3. The only pairs that are left out are those with `end - start > longest`. Their pieces are longer than every word, so the lookup would have said no. The order of the inner loop does not matter, because it only asks whether one good pair exists.

**The 25-second version to say to the interviewer:**

> "I mark every place in the string that I can reach by laying words end to end. Place 0 is reachable. A later place is reachable if some reachable place lies before it and the letters between them are a word. Every cover has a last word, so I miss nothing. A word has at most 20 letters, so for each of the 300 places I check at most 20 pieces in a hash set. The answer is whether the last place is reachable."

#### Dry run

`catsandog`, `longest` = 4.

| `end` | `start` from … down to … | Pieces looked up | Result | Reachable places so far |
|---|---|---|---|---|
| 1 | 0 to 0 | 0: `c` | no | 0 |
| 2 | 1 to 0 | 0: `ca` | no | 0 |
| 3 | 2 to 0 | 0: **`cat`** | yes | 0, 3 |
| 4 | 3 to 0 | 3: `s`, 0: **`cats`** | yes | 0, 3, 4 |
| 5 | 4 to 1 | 4: `a`, 3: `sa` | no | 0, 3, 4 |
| 6 | 5 to 2 | 4: `an`, 3: `san` | no | 0, 3, 4 |
| 7 | 6 to 3 | 4: **`and`** | yes, so `sand` is not tried | 0, 3, 4, 7 |
| 8 | 7 to 4 | 7: `o`, 4: `ando` | no | 0, 3, 4, 7 |
| 9 | 8 to 5 | 7: `og` | no | 0, 3, 4, 7 |

13 pieces with 29 letters, instead of 20 pieces with 80 letters. The result is `false`.

#### Java code

```java title="Approach 4: look back only as far as the longest word (recommended)"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public boolean wordBreak(String s, List<String> wordDict) {
        Set<String> words = new HashSet<>(wordDict);
        int longest = 0;
        for (String word : wordDict) longest = Math.max(longest, word.length());

        int n = s.length();
        boolean[] reachable = new boolean[n + 1];           // reachable[p] = the first p letters can be covered
        reachable[0] = true;                                // no letters, no words
        for (int end = 1; end <= n; end++) {
            for (int start = end - 1; start >= Math.max(0, end - longest); start--) {
                if (reachable[start] && words.contains(s.substring(start, end))) {
                    reachable[end] = true;                  // the last word is s[start..end)
                    break;
                }
            }
        }
        return reachable[n];
    }
}
```

#### Time complexity

**O(T + n · L²) expected**, assuming hash codes spread well. L is the length of the longest word, T the total length of all words.

- Building the set and finding `longest` reads every word once: O(T), at most 20,000 letters.
- For each of the n places there are at most L pieces. Together they have 1 + 2 + … + L letters, which is about L²/2.

With n = 300 and L = 20 that is at most 5,810 pieces with 60,340 letters. At a rough 10^8 simple steps per second, that is less than a millisecond.

**Worst case:** if all words had the same hash code, one lookup could mean comparing a piece with many words. Then a lookup costs up to O(T) instead of O(L), and the total is O(n · L · T). Modern Java softens this for strings by sorting an overfull bucket into a tree, but that is how the class is built today, not a promise.

#### Space complexity

**O(n + T)**: 301 booleans and the set.

#### The bridge to the next approach

> "This is what I'd submit. One detail is still repeated. For the pieces that start at place 0, I hash `c`, then `ca`, then `cat`, then `cats`, and each time I read the letters from the beginning again. If I could follow the letters one by one and see at each step whether I'm at the end of a word, I'd read each letter once per start. A tree of letters does that."

### Approach 5: Walk through a trie from each reachable place (fastest)

#### What I say out loud

> "I put all words into a trie. Then I go through the places from left to right. From each reachable place I walk down the trie, letter by letter. Each time I pass a node where a word ends, I mark the place after this letter as reachable. When there's no child for the next letter, no word continues like this, and I stop."

#### Intuition

A **trie** is a tree in which each edge is a letter, and words with the same beginning share the same path. It is built step by step on the page [[nc-implement-trie|Implement Trie]].

```mermaid title="The trie for cats, dog, sand, and, cat (star = a word ends here)"
flowchart TD
    R["root"] -->|c| C1["c"] -->|a| C2["ca"] -->|t| C3["cat *"] -->|s| C4["cats *"]
    R -->|d| D1["d"] -->|o| D2["do"] -->|g| D3["dog *"]
    R -->|s| S1["s, then a, n, d: sand *"]
    R -->|a| A1["a, then n, d: and *"]
```

Notice that `cat` and `cats` lie on one path. A single walk from place 0 finds both. In Approach 4 they were two separate lookups that both read `cat`.

The direction is also turned round. Approach 4 stands on a place and looks **back** for a word that ends there. Here I stand on a reachable place and mark the places **ahead**.

#### Algorithm

1. Build a trie of all words. Mark the node where a word ends.
2. `reachable[0] = true`.
3. For each `start` from 0 to n − 1, skip it if it is not reachable.
4. Otherwise walk from the root along the letters `s[start]`, `s[start + 1]`, … Stop when there is no child.
5. At each node that ends a word, set `reachable[i + 1] = true`, where `i` is the index of the letter that was read last.
6. Return `reachable[n]`.

#### Why it is correct

**Invariant:** when the round for `start` begins, `reachable[start]` is final. It could only be set from smaller places, and all of these were handled before.

From a reachable `start`, the walk passes exactly the words that begin there, since the trie contains every beginning of every word and nothing else. So each jump that is possible is made. Nothing else is marked, because a mark needs a node where a word ends.

#### Dry run

`catsandog`.

| `start` | Reachable? | Letters read | Marks | Reachable places after |
|---|---|---|---|---|
| 0 | yes | `c` `a` `t` `s`, then `a` has no child | 3 after `cat`, 4 after `cats` | 0, 3, 4 |
| 1, 2 | no | | | 0, 3, 4 |
| 3 | yes | `s` `a` `n` `d`, then `o` has no child | 7 after `sand` | 0, 3, 4, 7 |
| 4 | yes | `a` `n` `d`, then `o` has no child | 7 after `and`, marked already | 0, 3, 4, 7 |
| 5, 6 | no | | | 0, 3, 4, 7 |
| 7 | yes | `o` has no child at the root | | 0, 3, 4, 7 |
| 8 | no | | | 0, 3, 4, 7 |

It reads 15 letters of the text, and the trie has 15 nodes with the root. The result is `false`.

#### Java code

```java title="Approach 5: walk through a trie from each reachable place"
import java.util.List;

class Solution {
    private static class Node {
        final Node[] next = new Node[26];                   // one child per letter
        boolean endsWord;
    }

    public boolean wordBreak(String s, List<String> wordDict) {
        Node root = new Node();
        for (String word : wordDict) insert(root, word);

        int n = s.length();
        boolean[] reachable = new boolean[n + 1];
        reachable[0] = true;
        for (int start = 0; start < n; start++) {
            if (!reachable[start]) continue;                // no cover ends here
            Node node = root;
            for (int i = start; i < n; i++) {
                node = node.next[s.charAt(i) - 'a'];
                if (node == null) break;                    // no word goes on with this letter
                if (node.endsWord) reachable[i + 1] = true; // a word covers s[start..i]
            }
        }
        return reachable[n];
    }

    private static void insert(Node root, String word) {
        Node node = root;
        for (int i = 0; i < word.length(); i++) {
            int c = word.charAt(i) - 'a';
            if (node.next[c] == null) node.next[c] = new Node();
            node = node.next[c];
        }
        node.endsWord = true;
    }
}
```

#### Time complexity

**O(T + n · L)**, in the worst case, with no hashing. Building the trie takes one step per letter of the words. A walk is at most L letters deep and then one failed step, for each of the n places. For 299 times `a` and a `b` I counted 6,090 steps in the text.

#### Space complexity

**O(26 · T + n)**. There are at most T + 1 nodes, and each has an array of 26 references. For T = 20,000 that is about 520,000 references, around 2 MB if a reference takes 4 bytes. The set of Approach 4 needs much less.

#### The bridge to the next approach

> "In theory this is the best of the ladder. But there's one more version that people often write, and it needs neither a set nor a trie. It's worth knowing, because it's the shortest one, and because it wins for a short list."

### Alternative: Try every word at every reachable place

#### What I say out loud

> "From each reachable place I go through the whole list. If the text continues with this word, I mark the place after it. There are no pieces to cut out, and no set to build."

#### Intuition

The two ways to look for a jump are: "take a piece of the text and ask whether it is a word", or "take a word and ask whether it fits here". Approach 4 does the first. This version does the second. The first depends on the length of the words, the second on their number.

#### Algorithm

1. `reachable[0] = true`.
2. For each reachable `start` below n, and for each word: if the text continues with this word at `start`, set `reachable[start + word.length()] = true`.
3. Return `reachable[n]`.

#### Why it is correct

It makes the same jumps as Approach 5: from each reachable place, every word that fits there. The places are handled from left to right, and jumps only go to the right, so `reachable[start]` is final when it is read. `startsWith` returns `false` if the word would go past the end of the text, so the index stays within the array.

#### Dry run

`catsandog`, words in the order `cats`, `dog`, `sand`, `and`, `cat`.

| `start` | Words that fit | Reachable places after |
|---|---|---|
| 0 | `cats` to 4, `cat` to 3 | 0, 3, 4 |
| 3 | `sand` to 7 | 0, 3, 4, 7 |
| 4 | `and` to 7 | 0, 3, 4, 7 |
| 7 | none | 0, 3, 4, 7 |

That is 4 places times 5 words, so 20 comparisons. The result is `false`.

#### Java code

```java title="Alternative: try every word at every reachable place"
import java.util.List;

class Solution {
    public boolean wordBreak(String s, List<String> wordDict) {
        int n = s.length();
        boolean[] reachable = new boolean[n + 1];
        reachable[0] = true;
        for (int start = 0; start < n; start++) {
            if (!reachable[start]) continue;
            for (String word : wordDict) {
                if (s.startsWith(word, start)) reachable[start + word.length()] = true;
            }
        }
        return reachable[n];
    }
}
```

#### Time complexity

**O(n · T)** in the worst case: for each place, every word is compared, letter by letter. With n = 300 and T = 20,000 that is at most 6 million letter comparisons. In practice most comparisons end at the first letter.

#### Space complexity

**O(n)**: only the booleans. This is the smallest of all versions.

## 5. Comparison table

n = length of `s`, L = length of the longest word (at most 20), T = total length of all words (at most 20,000). "Expected" means: assuming hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every first word | exponential in n | exponential in n, about 2^n calls | O(n + T) |
| 2. Remember failed places | O(T + n³) | O(n² · (n + T)) if all hash codes collide | O(n + T), calls n deep |
| 3. Reachable places, all pieces | O(T + n³) | O(n² · (n + T)) if all hash codes collide | O(n + T) |
| 4. Look back at most L letters | O(T + n · L²) | O(n · L · T) if all hash codes collide | O(n + T) |
| 5. Walk through a trie | O(T + n · L) | O(T + n · L) | O(26 · T + n) |
| Alternative: try every word | O(n · T) | O(n · T) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every first word | Follows the question directly | 2^(n − 1) calls on `aaa…ab` | To start the conversation |
| 2. Remember failed places | Two more lines than Approach 1; visits only places it reaches | Recursion; long pieces | If you have the recursion on the board already |
| 3. Reachable places | No recursion, easy to explain | Cuts out pieces that are too long to be words | As a step to Approach 4 |
| 4. Look back at most L letters | Short, fast, little memory | Reads the same letters several times | The answer in an interview |
| 5. Trie | Best worst case, no hashing | About 15 more lines, more memory | Long words, very long texts, or many texts with one list |
| Alternative: every word | Shortest code, no extra structure | Slow for a long list | A list with a few words |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Begin with the recursion in two sentences and name the repeated work. Then write the table. The window of `longest` letters is one extra line and shows that you read the constraints.

**Is it optimal?** Not in theory. Approach 5 saves a factor of L. Every correct algorithm must read the whole text in the worst case, so Ω(n) is a lower bound, and the words have to be looked at too. For L ≤ 20 the gap is small: at most 60,340 letters against about 6,300 steps.

**When another one is better in practice:** the trie, if thousands of texts are checked against the same list. The alternative, if the list has only a handful of words.

**Where to stop:** after Approach 4, with one sentence about the trie. Write the trie only if the interviewer asks.

## 7. Interview script: code it and test it

### What I say while coding

> "First the set, so that one lookup doesn't depend on the number of words. `wordDict` is a list, and `contains` on a list would go through all of it."

> "`reachable` has n + 1 entries, because there are n + 1 places around n letters. `reachable[p]` is about the first p letters."

> "`reachable[0]` is true. It's the only entry I know at the start. Without it nothing else could ever become true."

> "`substring(start, end)` leaves out the letter at `end`. This fits well: `start` and `end` are places, not letters."

> "I check `reachable[start]` first. It's cheap, and if it's false, Java doesn't evaluate the second part, so no piece is cut out."

> "`Math.max(0, end - longest)` stops the loop at the beginning of the text."

### Testing out loud

**A normal case, `"leetcode"` with `leet`, `code`:** `longest` is 4. For `end` = 1, 2, 3 the pieces `l`, `le`, `lee` are no words. `end` = 4: `leet`, so place 4 is reachable. For 5, 6, 7 the only reachable start in the window is 4, with `c`, `co`, `cod`: no. `end` = 8: `code`. It returns `true`. Correct.

**A word is used twice, `"applepenapple"` with `apple`, `pen`:** the reachable places are 0, 5 (`apple`), 8 (`pen`) and 13 (`apple`). It returns `true`. Correct.

**`"a"` with `["a"]`:** `end` = 1, `start` = 0, the piece `a` is a word. `true`. Correct.

**`"a"` with `["aa"]`:** `longest` is 2, so `end - longest` is −1, and `Math.max` makes it 0. The piece `a` is not in the set. `false`. Correct.

**`"ab"` with `["a"]`:** place 1 is reachable. For `end` = 2 the window has only `start` = 1, the piece `b`. No. `false`. Correct.

**`"abcd"` with `a`, `abc`, `b`, `cd`:** place 1 (`a`), place 2 (`b` after `a`), place 3 (`abc`), place 4 (`cd` after place 2). `true`. Someone who takes the longest word first takes `abc` and gets stuck at `d`. Correct.

**`"aaaaaaa"` with `aaaa`, `aaa`:** the reachable places are 0, 3, 4, 6, 7. Place 7 is 4 + 3 letters. `true`. Someone who always takes `aaa` gets stuck at the last `a`. Correct.

**299 times `a`, then `b`:** the places 1 to 299 are reachable. For `end` = 300 all 20 pieces in the window end in `b`, and no word does. `false`, after 319 lookups. Correct.

My tests also compare random texts with a program that builds all texts that the words can form.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Words can be reused, only yes or no |
| By hand | 4 min | `catsandog` with numbered places |
| Recursion and its cost | 6 min | First word, repeated question, `aaa…ab` |
| Table | 6 min | What an entry means, place 0, last word |
| Limit the window | 2 min | Longest word |
| Code | 7 min | Set, `longest`, two loops |
| Test | 6 min | One `true`, one `false`, a trap for greedy |
| Challenges and follow-ups | 9 min | Greedy, cost of a lookup, trie, all sentences |
| Reserve | 2 min | |

**Where the time should go:** into the sentence that says what `reachable[p]` means. If it is on the board, the loops follow from it.

**If you get stuck:**

1. Draw the text with numbered places and mark by hand where a word can end. This picture is the table.
2. If you can only think of the recursion, write it and store the failed places. That is a complete solution.
3. If you mix up letters and places, write the piece `s.substring(start, end)` for one small example.

## 9. Interviewer challenges

### About correctness

#### Why not take the longest word that fits, and go on from there?

**What they are testing:** whether you can break a tempting shortcut with an example.

**How to reason:** a long word may swallow letters that the next word needs. Look for two words where one is the beginning of the other.

**What I say:** "A counterexample is `abcd` with `a`, `abc`, `b`, `cd`. The longest first word is `abc`, and then `d` is left. But `a` + `b` + `cd` works. Taking the shortest word fails as well: `aaaaaaa` with `aaaa` and `aaa` takes `aaa` twice, and one `a` is left. No fixed rule knows what comes later, so I keep all reachable places."

**Nuance:** I ran both rules. The first example breaks only the longest-first rule, and the second only the shortest-first rule. One example would not have been enough to reject both.

#### You stop at the first word that ends at a place. Don't you lose solutions?

**What they are testing:** whether you know what the table stores.

**How to reason:** what would a second word that ends at the same place change?

**What I say:** "Nothing. Place 7 in `catsandog` is reached by `and` and by `sand`. For everything after place 7 only one thing counts: that it can be reached. If I had to count the ways or list them, I couldn't stop. Then I'd add up all the starts instead."

**Nuance:** that is the difference between this problem and [[nc-word-break-ii|Word Break II]] or [[cses-word-combinations|Word Combinations]]. The places are the same, but an entry has to hold more.

### About the cost

#### You say a set lookup is O(1). Is that true here?

**What they are testing:** whether you count the hidden work.

**How to reason:** what does Java do in `words.contains(s.substring(start, end))`?

**What I say:** "O(1) counts lookups, not letters. `substring` copies the letters, and computing the hash code reads all of them. So a lookup costs as much as the piece is long. That's why I say n · L² and not n · L. And it's why the long pieces in the first table were expensive: for the largest input about 4.5 million letters, against at most 60,340 with the window."

**Nuance:** some old Java versions let `substring` share the letters of the original text. Since Java 7 update 6 it makes a copy in the common JDK. Either way, the hash code of a new string has to be computed from all its letters.

#### When would you use the trie?

**What they are testing:** whether you choose by the situation and not by the smallest formula.

**How to reason:** compare what each structure costs once and what it costs per text.

**What I say:** "The trie reads each letter once per start, so it saves a factor of L. And it stops early: if no word starts with these letters, it doesn't look at longer pieces. But with L up to 20 and n up to 300 both versions need fewer than 100,000 steps for the text, and the trie needs more code and more memory. I'd use it if one list serves many long texts."

**Nuance:** a trie can also store the words backwards. Then you can stand on `end` and walk back, as in Approach 4, and stop at the first reachable place that ends a word.

## 10. Follow-up questions the interviewer might ask

**"Return all possible sentences."**
That is [[nc-word-break-ii|Word Break II]]. Search with [[a9-pruning|backtracking]], and use the table from this page to skip places from which the end cannot be reached. The number of sentences can be exponential, so the time is at least the size of the output.

**"Count the ways instead of answering yes or no."**
Replace `true` by a number: `ways[end]` is the sum of `ways[start]` over all starts where the piece is a word, with `ways[0] = 1`. Don't stop at the first hit. O(n · L²) expected time and O(n + T) space. See [[cses-word-combinations|Word Combinations]].

**"Use as few words as possible."**
Store the smallest number of words per place: `fewest[end] = min(fewest[start] + 1)`, with `fewest[0] = 0` and a large number for "not reachable". O(n · L²) expected time, O(n + T) space.

**"Some letters may be left over. How few?"**
Then each place has one more option: skip a letter at the cost of 1. That is [[nc-extra-characters-in-a-string|Extra Characters in a String]], with the same time and space.

**"The text arrives as a stream, letter by letter."**
Keep only the last L booleans and the last L letters. After each new letter compute one new entry. O(L²) expected time per letter, O(L + T) space, whatever the length of the stream.

**"Show one way to cut the text."**
Store for each reachable place the `start` that made it reachable. At the end walk back from n to 0 and collect the pieces. O(n) extra time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Greedy.** Longest first returns `false` for `"abcd"` with `a`, `abc`, `b`, `cd`. Shortest first returns `false` for `"aaaaaaa"` with `aaaa`, `aaa`. Both answers should be `true` (both verified).
- **Forgetting that a place must be reachable.** If the test `reachable[start]` is left out, `"xcat"` with `["cat"]` gives `true`, although no word covers the `x` (verified).
- **Checking only that every letter occurs in some word.** `catsandog` passes this test, and the answer is still `false`.
- **Using up words.** The statement allows the same word many times. If a used word is removed, `applepenapple` fails.

### Implementation mistakes

> [!MISTAKE] Forgetting `reachable[0] = true`
> A new boolean array in Java is full of `false`. Then no place has a reachable place before it, and the program returns `false` for every input, also for `"leetcode"` (verified). It gives the right answer for Example 2, so a test that expects `false` does not show the mistake.

- **A window that is one place too short.** With `start > end - longest`, the longest words are never tried. `"leetcode"` gives `false`, because both words have the full length 4 (verified).
- **`wordDict.contains(…)` on the list.** The answer is right, but each lookup goes through up to 1000 words.
- **No end mark in the trie.** If every node counts as a word, `"lee"` with `["leet"]` gives `true` (verified). A beginning of a word is not a word.
- **Returning `reachable[n - 1]`.** The array has n + 1 entries, and the last one is `reachable[n]`.

## 12. Pattern recognition

**The pattern:** dynamic programming over the beginnings of a string. Cut off the last piece, check it, and look up the answer for what is in front of it. The lessons [[a11-1d-dp|1D Dynamic Programming]] and [[a11-partition-dp|Partition DP]] show more forms.

**Signals in the problem statement:**

- "Can the string be split into …" or "segmented".
- The pieces are neighbours, cover everything, and each piece is valid or not on its own.
- Different beginnings lead to the same rest.
- The string is short (hundreds or a few thousand letters), so that looking at pairs of places is fine.

**Related problems in this list:**

- [[nc-word-break-ii|Word Break II]]: all sentences instead of yes or no.
- [[cses-word-combinations|Word Combinations]]: the number of ways, with 5,000 letters and up to 10^6 letters in the words. There the trie is needed.
- [[nc-extra-characters-in-a-string|Extra Characters in a String]]: letters may be left over.
- [[nc-decode-ways|Decode Ways]]: the pieces are numbers with one or two digits, and the ways are counted.
- [[nc-coin-change|Coin Change]]: the same jumps over a row of places, where a coin is a word and only its length counts.

**Takeaway:** if only the position matters for the rest, store one answer per position.

## 13. 60-second revision card

**Key insight:** whether the rest can be covered depends only on where it starts. There are only n + 1 places.

**Invariant:** when I work on `end`, `reachable` is right for all smaller places.

**Complexity:** O(T + n · L²) expected time with a hash set, O(n + T) space. With a trie O(T + n · L) time.

**Code skeleton:**

```java fragment="public boolean wordBreak(String s, List<String> wordDict)" title="Word Break"
Set<String> words = new HashSet<>(wordDict);
int longest = 0, n = s.length();
for (String word : wordDict) longest = Math.max(longest, word.length());
boolean[] reachable = new boolean[n + 1];
reachable[0] = true;
for (int end = 1; end <= n; end++) {
    for (int start = end - 1; start >= Math.max(0, end - longest); start--) {
        if (reachable[start] && words.contains(s.substring(start, end))) {
            reachable[end] = true;
            break;
        }
    }
}
return reachable[n];
```

**Main traps:**

- `reachable[0] = true`.
- n + 1 entries, and the answer is the last one.
- The place where the word starts must be reachable.
- Neither longest first nor shortest first is right.

**What to say in one breath:** "I mark which places in the string can be reached by laying words end to end. A place is reachable if a reachable place lies at most 20 letters before it and the letters between them are a word. I fill this from left to right, and the answer is the last place."
