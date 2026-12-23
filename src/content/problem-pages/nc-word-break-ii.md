---
problemId: nc-word-break-ii
title: Word Break II
source: neetcode
sourceUrl: https://leetcode.com/problems/word-break-ii/
difficulty: hard
patterns: [backtracking, dynamic-programming, memoization, string, hashing]
relatedLessons: [a9-pruning, a9-constraint-backtracking, a11-memoization, a11-partition-dp, a2-hashing]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a string `s` without spaces and a list of words, `wordDict`. Put spaces into `s` so that every piece between two spaces is a word from the list. Return **all** sentences that you can make this way. You may use a word as often as you like. The order of the sentences in your answer does not matter. If there is no sentence, return an empty list.

**Example 1** (a LeetCode example)

- Input: `s = "catsanddog"`, `wordDict = ["cat", "cats", "and", "sand", "dog"]`
- Output: `["cats and dog", "cat sand dog"]`
- Why: the letter `s` can end the first word or begin the second one. Both choices lead to the end.

**Example 2** (a LeetCode example)

- Input: `s = "pineapplepenapple"`, `wordDict = ["apple", "pen", "applepen", "pine", "pineapple"]`
- Output: `["pine apple pen apple", "pineapple pen apple", "pine applepen apple"]`
- Why: `apple` is used twice in the first sentence, and that is allowed.

**Example 3** (a LeetCode example)

- Input: `s = "catsandog"`, `wordDict = ["cats", "dog", "sand", "and", "cat"]`
- Output: `[]`
- Why: every try ends with the letters `og`, and `og` is not a word.

**What the problem statement guarantees**

- 1 ≤ length of `s` ≤ 20.
- 1 ≤ number of words ≤ 1000, and each word has 1 to 10 letters.
- `s` and all words contain only lowercase English letters.
- All words in the list are different.
- The inputs are chosen so that the length of the answer is at most 10^5.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first version that works is not hard. The interesting part is to say how much of its work is wasted.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Do Example 2 by hand. Draw what you do as a tree: one branch for each word that fits.
3. Write a solution that returns the right sentences for all three examples.
4. Find an input with 20 letters on which your program works a lot and returns nothing.
5. Change the program so that it does almost no work on that input. Then ask how large the answer itself can be.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The sentence begins with some word. Which words fit at the beginning? After you have chosen one, what question is left?

> [!HINT] Hint 2: the kind of tool you need
> Choose a word, go on with the rest, then take the word back and choose the next one. This is backtracking. Some choices can never lead to the end. Find out about them before you try them.

> [!HINT] Hint 3: almost the whole plan
> First go through the places of the string from right to left. Mark a place if the letters from there to the end can be covered by words. The end itself is marked. Then build the sentences from left to right with a list of chosen words. Choose a word only if the place after it is marked. When you reach the end, join the list with spaces. After each choice, remove the last word from the list again.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives three sentences, and Example 3 gives an empty list
- [ ] There is no space at the beginning or at the end of a sentence
- [ ] `"aaa"` with `["a", "aa"]` gives three sentences
- [ ] 19 times `a` followed by `b`, with the words `a`, `aa`, … up to 10 letters, gives an empty list without a long search
- [ ] I can say why no program can be fast when there are very many sentences

## 3. Interview script: understand the problem (≈4 min)

**Me:** I put spaces into the string so that all pieces are words, and I return every way to do it. Does the order of the sentences matter?

**Interviewer:** No. Any order is fine.

**Me:** Can one word be used several times in a sentence?

**Interviewer:** Yes.

**Me:** And if there's no way at all?

**Interviewer:** Return an empty list.

**Me:** Let me do `catsanddog` by hand. I number the places between the letters. A word is then a jump from one place to another.

```text
 0   1   2   3   4   5   6   7   8   9  10      places
 | c | a | t | s | a | n | d | d | o | g |
 |----cat----|-----sand------|----dog----|      cat sand dog
 |-----cats------|----and----|----dog----|      cats and dog
```

**Me:** Both ways meet at place 7, and from there both continue with `dog`. I know this picture from the question "can the string be split at all?". There, one yes or no per place was enough. Here I have to write down every way. So two ways that meet at a place are still two sentences.

**Interviewer:** Then how long can your answer get?

**Me:** Very long. Take a string of 20 letters `a`, and the words `a` and `aa`. That's 10,946 sentences. With all words from `a` to ten times `a` it would be 521,472. The statement says that the answer is limited, so the second input won't come. But no program can be faster than writing its own answer.

**Interviewer:** Right. So what can you still save?

**Me:** The work that does not end up in the answer.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length of `s` ≤ 20 | There are at most 19 gaps between letters, so at most 2^19 = 524,288 sets of cuts. An exponential search is possible, which already hints at one. |
| Each word has 1 to 10 letters | A piece longer than 10 letters can't be a word. No word is empty, so each word moves me forward. |
| 1 ≤ number of words ≤ 1000 | I put them into a hash set, so that I don't compare a piece with 1000 words. |
| All words are different | A sentence can't appear twice because of a doubled word. |
| The length of the answer is at most 10^5 | I may build all sentences in memory. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any order of the sentences | I can return them in the order in which the search finds them. |
| Words may be used again | I never remove a word from the set. |
| No sentence means an empty list | I return the list as it is, not `null`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Length of the answer" means the number of sentences | The statement doesn't say whether it counts sentences or letters. My solution works for both. |
| I may build a set from the list | It costs up to 10,000 letters of memory. The list itself stays unchanged. |

### Edge cases I will keep in mind

- One letter that is a word: `"a"` with `["a"]`.
- A word that is longer than the text: `"a"` with `["aa"]`.
- The beginning fits, but the end doesn't: `"ab"` with `["a"]`.
- The whole text is a word, and it can also be split: `"ab"` with `["ab", "a", "b"]`.
- Many beginnings and no sentence: 19 times `a`, then `b`.
- A very large answer: 19 times `a`, with the words `a`, `aa`, `aaa`.

## 4. Think out loud: from first idea to best solution

> "There are at most 19 gaps, so I could try every set of cuts and check the pieces. That's right, but it checks a wrong first piece thousands of times. So I choose word by word and stop at the first piece that is no word. This search can still run into the same dead end again and again. I can remember what I found out about a place: either all sentences from there, or only whether there is one. At the end I ask which of the two I really need."

For the dry runs I take Example 1 and add the word `an` to its list: `cat`, `cats`, `an`, `and`, `sand`, `dog`. The answer stays the same, but now there is a wrong turn. After `cats an`, the letters `ddog` are left, and no word covers them.

### Approach 1: Try every set of cuts

#### What I say out loud

> "Between two neighbouring letters I can cut or not cut. With n letters there are n − 1 gaps, so 2^(n−1) sets of cuts. I write a set as the bits of a number. For each number I walk through the string, take the pieces, and check each one. If all are words, I have a sentence."

#### Intuition

A sentence is the string with spaces at some of the gaps. So I can go through all possibilities for the spaces, like going through all positions of a row of switches.

```text
gap           1   2   3   4   5   6   7   8   9
            c | a | t | s | a | n | d | d | o | g
switch on             X               X              cat sand dog
switch on                 X           X              cats and dog
switch on                 X       X                  cats an ddog: no
```

Notice the last two rows. They differ only in one switch. Yet each row is checked from the beginning, and `cats` is looked up again.

#### Algorithm

1. Put the words into a hash set.
2. For each number `cuts` from 0 to 2^(n−1) − 1:
   - walk through the letters; a piece ends after letter i if bit i − 1 of `cuts` is set, and always at the last letter;
   - if a piece is not in the set, give up on this number;
   - otherwise add the piece to the sentence, with a space in front if it is not the first.
3. Collect the sentences that reach the end.

#### Why it is correct

- **Nothing is missing:** every sentence has its spaces at some set of gaps, and every set is tried.
- **Nothing wrong is added:** a sentence is returned only if each of its pieces is in the set.
- **No sentence appears twice:** two different numbers put the spaces at different places, so the sentences differ.

#### Dry run

`s = "catsanddog"` with the six words. There are 9 gaps, so 512 numbers. The rightmost bit is gap 1.

| `cuts` | In bits | Pieces that are checked | Result |
|---|---|---|---|
| 0 | `000000000` | `catsanddog` | no word |
| 1 | `000000001` | `c` | no word, give up |
| 4 | `000000100` | `cat`, `sanddog` | `sanddog` is no word |
| 40 | `000101000` | `cats`, `an`, `ddog` | `ddog` is no word |
| 68 | `001000100` | `cat`, `sand`, `dog` | **`cat sand dog`** |
| 72 | `001001000` | `cats`, `and`, `dog` | **`cats and dog`** |
| 511 | `111111111` | `c` | no word, give up |

All 512 numbers together need 624 lookups, and two of them give a sentence.

#### Java code

```java title="Approach 1: try every set of cuts"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> wordBreak(String s, List<String> wordDict) {
        Set<String> words = new HashSet<>(wordDict);
        List<String> sentences = new ArrayList<>();
        int gaps = s.length() - 1;                          // a cut is possible between two letters
        for (int cuts = 0; cuts < 1 << gaps; cuts++) {      // bit i set = cut after letter i
            String sentence = cutAt(s, cuts, words);
            if (sentence != null) sentences.add(sentence);
        }
        return sentences;
    }

    /** The pieces of s with spaces between them, or null if one piece is not a word. */
    private static String cutAt(String s, int cuts, Set<String> words) {
        StringBuilder sentence = new StringBuilder();
        int start = 0;
        for (int end = 1; end <= s.length(); end++) {
            boolean pieceEnds = end == s.length() || (cuts >> (end - 1) & 1) == 1;
            if (!pieceEnds) continue;
            String piece = s.substring(start, end);
            if (!words.contains(piece)) return null;
            if (start > 0) sentence.append(' ');
            sentence.append(piece);
            start = end;
        }
        return sentence.toString();
    }
}
```

#### Time complexity

**O(T + n · 2^n) expected**, assuming hash codes spread well. Here n is the length of `s`, and T is the total length of all words. There are 2^(n−1) numbers, and for each of them the loop goes over up to n letters.

For n = 20 these are 524,288 numbers. In the worst input I tried, 19 times `a` and then `b`, the program looked up 5,498,112 pieces with 10,474,240 letters. At a rough 10^8 simple steps per second that is about a tenth of a second. So for this limit, even the naive idea is fast enough. For 40 letters it would not be: 2^39 is about 5.5 · 10^11.

#### Space complexity

**O(n + T)** besides the answer: one sentence in progress and the set of words.

#### The bridge to the next approach

> "256 of the 512 numbers have a cut after the first letter `c`. For each of them I find out again that `c` is no word. Once would be enough. So I shouldn't fix all cuts first and check later. I should choose the first piece, check it at once, and only go on if it's a word."

### Approach 2: Choose word by word (backtracking)

#### What I say out loud

> "search(start) has a list of chosen words that covers the letters before start. I try every end for the next piece. If the piece is a word, I add it to the list, search from its end, and remove it again. When start is the end of the string, the list is a sentence, and I join it with spaces."

#### Intuition

This is **backtracking**: make a choice, go on, and take the choice back to try the next one. The page [[nc-palindrome-partitioning|Palindrome Partitioning]] has the same search with another test for a piece.

Here are all calls for the dry-run input. An arrow is a chosen word.

```mermaid title="All calls for catsanddog with the word an"
flowchart TD
    A["search(0)"] -->|cat| B["search(3): sanddog"]
    A -->|cats| C["search(4): anddog"]
    B -->|sand| D["search(7): dog"]
    D -->|dog| E["search(10): cat sand dog"]
    C -->|an| F["search(6): ddog, dead end"]
    C -->|and| G["search(7): dog, again"]
    G -->|dog| H["search(10): cats and dog"]
```

Notice two boxes. `search(6)` is a dead end: no word begins there. And `search(7)` is there twice, with the same part below it. Both are small here. On a nasty input they grow.

#### Algorithm

1. Put the words into a set. Start with an empty list `path` and `start` = 0.
2. If `start` is the length of `s`, join `path` with spaces, add the result to the answer, and return.
3. For each `end` from `start + 1` to the length: if the piece from `start` to `end` is a word, add it to `path`, search from `end`, and remove the last word from `path`.

#### Why it is correct

**Invariant:** when `search(start)` is called, the words in `path` are all from the list, and written one after the other they give the first `start` letters of `s`.

- **Only right sentences:** a sentence is added when `start` is the end. By the invariant, `path` then covers the whole string.
- **None is missing:** take any sentence. Its first word is one of the tried pieces, then its second word, and so on. So the search walks exactly along this sentence.
- **None appears twice:** two different leaves of the tree separate at some call. There they chose words of different lengths, so their spaces are at different places.
- **The undo is needed:** after the call, `path` must be as it was before. Otherwise the next word would be added behind a word that belongs to another sentence.

#### Dry run

`s = "catsanddog"` with the six words. Only pieces that are words are shown.

| Step | Call | What happens | `path` after |
|---|---|---|---|
| 1 | `search(0)` | choose `cat` | `[cat]` |
| 2 | `search(3)` | choose `sand` | `[cat, sand]` |
| 3 | `search(7)` | choose `dog` | `[cat, sand, dog]` |
| 4 | `search(10)` | the end: add **`cat sand dog`** | `[cat, sand, dog]` |
| 5 | back in 7, 3, 0 | undo `dog`, undo `sand`, undo `cat` | `[]` |
| 6 | `search(0)` | choose `cats` | `[cats]` |
| 7 | `search(4)` | choose `an` | `[cats, an]` |
| 8 | `search(6)` | `d`, `dd`, `ddo`, `ddog` are no words | `[cats, an]` |
| 9 | back in 4 | undo `an`, choose `and` | `[cats, and]` |
| 10 | `search(7)` | choose `dog` | `[cats, and, dog]` |
| 11 | `search(10)` | the end: add **`cats and dog`** | `[cats, and, dog]` |
| 12 | back in 7, 4, 0 | undo all three | `[]` |

There are 8 calls and 33 lookups, instead of 512 numbers and 624 lookups.

#### Java code

```java title="Approach 2: choose word by word (backtracking)"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> wordBreak(String s, List<String> wordDict) {
        List<String> sentences = new ArrayList<>();
        search(s, 0, new HashSet<>(wordDict), new ArrayList<>(), sentences);
        return sentences;
    }

    /** The words in path cover the letters before start. Adds every way to finish the sentence. */
    private static void search(String s, int start, Set<String> words, List<String> path,
                               List<String> sentences) {
        if (start == s.length()) {
            sentences.add(String.join(" ", path));          // a new string, so later undos do not touch it
            return;
        }
        for (int end = start + 1; end <= s.length(); end++) {
            String piece = s.substring(start, end);
            if (!words.contains(piece)) continue;
            path.add(piece);                                // choose
            search(s, end, words, path, sentences);         // go on with the rest
            path.remove(path.size() - 1);                   // undo
        }
    }
}
```

#### Time complexity

**O(T + n · 2^n) expected** in the worst case, assuming hash codes spread well. A call belongs to one choice of cuts before its `start`, so there are at most about 2^n calls. Joining a sentence costs up to 2n letters.

In good cases it is far better than Approach 1, because it leaves out everything behind a wrong piece. In the bad case it is not. For the words `a`, `aa`, … up to ten letters, and a text of `a` with a `b` at the end, I counted these calls:

| Text | Calls | Sentences |
|---|---|---|
| 9 times `a`, then `b` | 512 | 0 |
| 14 times `a`, then `b` | 16,352 | 0 |
| 19 times `a`, then `b` | 521,984 | 0 |

Half a million calls for nothing. Five more letters mean about 32 times as many calls.

#### Space complexity

**O(n + T)** besides the answer. At most n + 1 calls are open, since each word has at least one letter, and `path` holds at most n words.

#### The bridge to the next approach

> "In the text with the `b`, every call fails, and only 20 different places are asked about. In my small tree, `search(7)` ran twice and found `dog` both times. The sentences that can follow after place 7 depend only on the letters after place 7. So I can work them out once and keep them."

### Approach 3: Remember the sentence endings of each place

#### What I say out loud

> "I change the question. endings(start) returns the list of all sentences for the letters from start to the end. To build it, I choose the first word, and put it in front of every ending of the rest. I store the list for each place. If I ask again, I get the stored list. An empty stored list means: dead end."

#### Intuition

This is **[[a11-memoization|memoization]]**: a recursion that stores its results. [[nc-word-break|Word Break]] does it with one boolean per place. Here the stored value is a list.

```text
place     stored list, in the order in which the lists are finished
  7       [ "dog" ]
  3       [ "sand dog" ]                    sand + every ending of place 7
  6       [ ]                               dead end
  4       [ "and dog" ]                     and  + every ending of place 7
  0       [ "cat sand dog",                 cat  + every ending of place 3
            "cats and dog" ]                cats + every ending of place 4
```

Notice that the list of place 7 is used twice, but worked out once. Also notice that the letters `dog` are now stored in five strings.

#### Algorithm

1. `endings(start)`: if `start` is the end, return a list with one empty string.
2. If a list is stored for `start`, return it.
3. Otherwise, for each piece from `start` that is a word, and for each `rest` in `endings(end)`, add piece + space + rest. Leave out the space if `rest` is empty.
4. Store the list and return it. The answer is `endings(0)`.

#### Why it is correct

- Every sentence for the letters from `start` has a first word, and what follows is a sentence for the letters from its `end`. The two loops go through all such pairs, and each pair gives one sentence.
- **Why the end returns one empty string:** the last word must be combined with something. "Nothing more to say" is one way to finish. An empty list would mean "no way to finish", and then no sentence would ever be built.
- A stored list depends only on `s`, the words and `start`. It is stored after its loops are complete. So it can be used again.

#### Dry run

`s = "catsanddog"` with the six words.

| Moment | First word | Endings of the rest | Stored |
|---|---|---|---|
| place 7, asked by place 3 | `dog` | `[""]` at place 10 | `["dog"]` |
| place 3, asked by place 0 | `sand` | `["dog"]` | `["sand dog"]` |
| place 6, asked by place 4 | none fits | | `[]` |
| place 7, asked by place 4 | | | **read:** `["dog"]` |
| place 4, asked by place 0 | `an`, `and` | `[]`, `["dog"]` | `["and dog"]` |
| place 0 | `cat`, `cats` | `["sand dog"]`, `["and dog"]` | `["cat sand dog", "cats and dog"]` |

There are 7 calls instead of 8. For 19 times `a` and a `b` it is 146 calls instead of 521,984.

#### Java code

```java title="Approach 3: remember the sentence endings of each place"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> wordBreak(String s, List<String> wordDict) {
        List<List<String>> memo = new ArrayList<>();
        for (int i = 0; i < s.length(); i++) memo.add(null);
        return endings(s, 0, new HashSet<>(wordDict), memo);
    }

    /** All sentences for the letters from start to the end. Works out each start once. */
    private static List<String> endings(String s, int start, Set<String> words, List<List<String>> memo) {
        if (start == s.length()) return List.of("");        // nothing left: one empty ending
        if (memo.get(start) != null) return memo.get(start);
        List<String> result = new ArrayList<>();
        for (int end = start + 1; end <= s.length(); end++) {
            String piece = s.substring(start, end);
            if (!words.contains(piece)) continue;
            for (String rest : endings(s, end, words, memo)) {
                result.add(rest.isEmpty() ? piece : piece + " " + rest);
            }
        }
        memo.set(start, result);                            // an empty list means: dead end
        return result;
    }
}
```

#### Time complexity

**O(T + n³ + A · n²) expected**, assuming hash codes spread well. A is the number of sentences in the answer.

- Each place is worked out once and looks at up to n pieces with up to n letters: O(n³). For n = 20 these are at most 210 pieces.
- Every string in a stored list is the ending of at least one sentence of the answer, because place 0 can reach it. A sentence has at most n endings, so there are at most A · n strings. Each has at most 2n characters.

#### Space complexity

**O(A · n² + n + T)** for the stored lists, and this is the weak point. The answer itself does not count as auxiliary space, but the lists of the other places do. For 19 times `a` with the words `a`, `aa`, `aaa`, the answer has 66,012 sentences with 1,977,936 characters. All lists together have 144,663 strings with 4,055,666 characters. So more than half of the memory is not the answer.

#### The bridge to the next approach

> "The dead ends are gone. But I pay with memory: I keep long lists for every place, only to copy them into longer strings. What did I need for the dead ends? For place 6, I needed one fact: nothing comes from here. That's a yes or no. If I know it for each place in advance, the plain backtracking from before never walks into a dead end. And it needs no lists."

### Approach 4: Mark the places that can finish, then backtrack (recommended)

#### What I say out loud

> "Two steps. First I mark each place from which the end can be reached. That's the Word Break table, but filled from right to left. Then I do the backtracking, with one extra test: I choose a word only if the place after it is marked. So every call that I make leads to at least one sentence."

#### Intuition

Leaving out branches that can't succeed is called **[[a9-pruning|pruning]]**. The table is the map, and the search is the walk. With the map, I never enter a dead-end street.

```text
place         0   1   2   3   4   5   6   7   8   9  10
canFinish     T   .   .   T   T   .   .   T   .   .   T
letters         c   a   t   s   a   n   d   d   o   g
                              |--an---|
                              4       6   not marked: do not go there
                              |----and----|
                              4           7   marked: go
```

Notice that place 6 is not marked, so the word `an` is never chosen. The tree from Approach 2 loses the box `search(6)`, and nothing else.

**Why from right to left?** The table of [[nc-word-break|Word Break]] is often filled from left to right. Then an entry means "this place can be reached from the start". That is no help here: the search only stands on places that it has reached. I need the other half: "the end can be reached from here".

#### Algorithm

1. Put the words into a set, and find the length `longest` of the longest word.
2. Make a boolean array `canFinish` for the places 0 to n. `canFinish[n] = true`.
3. For `start` from n − 1 down to 0: mark it if some `end`, at most `longest` letters further, is marked and the piece from `start` to `end` is a word.
4. If `canFinish[0]` is false, return the empty list.
5. Otherwise search as in Approach 2, but skip every `end` that is not marked.

#### Why it is correct

**The table:** when `start` is handled, all places to its right are final. The rest from `start` can be covered exactly if there is a first word after which the rest can be covered. That is what the loop looks for. The end is marked, because nothing is left there to cover.

**The search:** it is the search of Approach 2 without some branches. A branch is left out only if its place can't finish. Below such a branch there is no sentence, so nothing is lost.

**No wasted call:** each call stands on a marked place. From a marked place there is at least one word that leads to another marked place, and so on to the end. So each call is a part of at least one sentence.

**The 25-second version to say to the interviewer:**

> "First I find out, from right to left, from which places the end can be reached. Then I build the sentences from left to right with backtracking, and I only step onto places from which the end can be reached. So every branch of the search ends in a sentence. The table costs almost nothing, and the rest of the work is proportional to the answer, up to a small factor. In the text of `a` with a `b` at the end, the search doesn't even start."

#### Dry run

`s = "catsanddog"` with the six words, `longest` = 4. First the table, from right to left. A piece is only looked up if the place after it is marked.

| `start` | Pieces looked up | `canFinish[start]` |
|---|---|---|
| 10 | | true, the end |
| 9 | `g` | false |
| 8 | `og` | false |
| 7 | **`dog`** | true |
| 6 | `d`, `ddog` | false |
| 5 | `nd` | false |
| 4 | **`and`** | true |
| 3 | `s`, **`sand`** | true |
| 2 | `t`, `ts` | false |
| 1 | `at`, `ats` | false |
| 0 | **`cat`** | true |

These are 14 lookups. Then the search:

| Step | Call | What happens | `path` after |
|---|---|---|---|
| 1 | `search(0)` | choose `cat` | `[cat]` |
| 2 | `search(3)` | `s` is no word; choose `sand` | `[cat, sand]` |
| 3 | `search(7)` | choose `dog` | `[cat, sand, dog]` |
| 4 | `search(10)` | add **`cat sand dog`** | `[cat, sand, dog]` |
| 5 | back in 7, 3, 0 | undo three times, choose `cats` | `[cats]` |
| 6 | `search(4)` | place 6 is not marked, so **`an` is not even looked up**; choose `and` | `[cats, and]` |
| 7 | `search(7)` | choose `dog` | `[cats, and, dog]` |
| 8 | `search(10)` | add **`cats and dog`** | `[cats, and, dog]` |
| 9 | back in 7, 4, 0 | undo three times | `[]` |

The search needs 7 calls and 7 lookups.

#### Java code

```java title="Approach 4: mark the places that can finish, then backtrack (recommended)"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> wordBreak(String s, List<String> wordDict) {
        Set<String> words = new HashSet<>(wordDict);
        int longest = 0;
        for (String word : wordDict) longest = Math.max(longest, word.length());

        List<String> sentences = new ArrayList<>();
        boolean[] canFinish = placesThatCanFinish(s, words, longest);
        if (canFinish[0]) search(s, 0, words, longest, canFinish, new ArrayList<>(), sentences);
        return sentences;
    }

    /** canFinish[p] = the letters from place p to the end can be covered by words. */
    private static boolean[] placesThatCanFinish(String s, Set<String> words, int longest) {
        int n = s.length();
        boolean[] canFinish = new boolean[n + 1];
        canFinish[n] = true;                                // nothing left to cover
        for (int start = n - 1; start >= 0; start--) {
            for (int end = start + 1; end <= Math.min(n, start + longest); end++) {
                if (canFinish[end] && words.contains(s.substring(start, end))) {
                    canFinish[start] = true;
                    break;
                }
            }
        }
        return canFinish;
    }

    /** Is only called for a start from which the end can be reached. */
    private static void search(String s, int start, Set<String> words, int longest, boolean[] canFinish,
                               List<String> path, List<String> sentences) {
        if (start == s.length()) {
            sentences.add(String.join(" ", path));
            return;
        }
        for (int end = start + 1; end <= Math.min(s.length(), start + longest); end++) {
            if (!canFinish[end]) continue;                  // a word up to here would lead nowhere
            String piece = s.substring(start, end);
            if (!words.contains(piece)) continue;
            path.add(piece);                                // choose
            search(s, end, words, longest, canFinish, path, sentences);
            path.remove(path.size() - 1);                   // undo
        }
    }
}
```

#### Time complexity

**O(T + n · L² + A · n · L²) expected**, assuming hash codes spread well. L is the length of the longest word (at most 10), and A is the number of sentences.

- The set and `longest`: O(T), at most 10,000 letters.
- The table: at most L pieces for each place, together about L²/2 letters.
- The search: each call belongs to at least one sentence, and a sentence has at most n words. So there are at most A · n calls besides the first one, with up to L pieces each. Joining a sentence costs at most 2n characters.

Some counts from real runs:

| Input | Sentences | Calls in Approach 2 | Calls in Approach 4 |
|---|---|---|---|
| `catsanddog`, six words | 2 | 8 | 7 |
| 19 times `a`, then `b`; `a` up to ten letters | 0 | 521,984 | 0 |
| 20 times `a`; `a`, `aa` | 10,946 | 28,656 | 28,656 |
| 19 times `a`; `a`, `aa`, `aaa` | 66,012 | 144,664 | 144,664 |

In the last two rows nothing can be saved, because there are no dead ends. The time is spent on the answer.

#### Space complexity

**O(n + T)** besides the answer: the booleans, the open calls (at most n + 1 = 21), the list `path`, and the set. The answer has up to A · 2n characters. Every solution has to build that, so it does not count as auxiliary space.

## 5. Comparison table

n = length of `s` (at most 20), L = length of the longest word (at most 10), T = total length of all words (at most 10,000), A = number of sentences. "Expected" means: assuming hash codes spread well. If all words had the same hash code, one lookup could cost up to O(T).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every set of cuts | O(T + n · 2^n) | O(n · T · 2^n) if all hash codes collide | O(n + T) |
| 2. Choose word by word | O(T + n · 2^n), often much less | O((n + T) · 2^n) if all hash codes collide | O(n + T) |
| 3. Remember the endings of each place | O(T + n³ + A · n²) | O(n² · T + A · n²) if all hash codes collide | O(A · n² + n + T) |
| 4. Mark places, then backtrack | O(T + (1 + A) · n · L²) | O((1 + A) · n · L · T) if all hash codes collide | O(n + T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every set of cuts | No recursion, easy to check | Always 2^(n−1) rounds, whatever the words are | As a first idea, or as a reference for tests |
| 2. Choose word by word | Short; stops at the first wrong piece | Repeats dead ends: 521,984 calls for an empty answer | To start the code; it grows into Approach 4 |
| 3. Remember the endings | Each place is worked out once; no undo | Keeps long lists that are not part of the answer | If the endings of all places are wanted, or if you know Word Break with memoization well |
| 4. Mark places, then backtrack | Every call leads to a sentence; little memory | Two steps instead of one | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Write the backtracking of Approach 2 first. It is a complete solution. Then name the bad input, 19 times `a` and a `b`, and add the table. This order shows why the table is there.

**Is it optimal?** Nearly. Every correct program must write the whole answer, so its time is at least the number of characters in the answer. Approach 4 adds the table and up to L short lookups per call. A walk through a [[nc-implement-trie|trie]] would lower the cost of the lookups, but for words of at most 10 letters the gain is small.

**When another one is better in practice:** Approach 3 is fine too, and many people write it. If only the number of sentences is needed, neither is right: then count with a table (see the follow-ups).

**Where to stop:** after the table. Don't try to make the number of sentences smaller. It is what was asked for.

## 7. Interview script: code it and test it

### What I say while coding

> "`wordDict` is a list, so I copy it into a hash set. `contains` on the list would go through up to 1000 words."

> "`canFinish` has n + 1 entries, one for each place. The last one is true: at the end there's nothing left to cover."

> "I fill it from right to left, because the entry for `start` needs the entries for larger places."

> "If `canFinish[0]` is false, I return the empty list at once."

> "In the search I test `canFinish[end]` first. It's one array read, and it saves cutting out the piece."

> "Add the word, call, remove the last word. These three lines belong together."

> "`String.join` makes a new string. So the sentence doesn't change when I remove words from `path` later. It also puts spaces only between the words, not at the ends."

### Testing out loud

**A normal case, Example 2, `pineapplepenapple`:** the marked places are 0, 4, 9, 12 and 17. From 0, `pine` leads to 4 and `pineapple` to 9. From 4, `apple` leads to 9 and `applepen` to 12. From 9, `pen` leads to 12, and from 12, `apple` to the end. The search has 10 calls and finds three sentences. Correct.

**Example 3, `catsandog`:** only the places 6 (`dog`) and 9 are marked. Place 0 is not, so the answer is `[]` without a search. Correct.

**`"a"` with `["a"]`:** place 0 is marked. One word, one sentence: `["a"]`, without a space. Correct.

**`"a"` with `["aa"]`:** `longest` is 2, but `Math.min` stops at the end of the text. The piece `a` is no word. `[]`. Correct.

**`"ab"` with `["a"]`:** `b` is no word, so place 1 is not marked. For place 0, the end 1 is not marked, and `ab` is longer than `longest`. `[]`. Correct.

**`"ab"` with `["ab", "a", "b"]`:** the places 0, 1 and 2 are marked. The search finds `a b` first, then `ab`. Two sentences. Correct.

**19 times `a`, then `b`, with `a` up to ten letters:** ten pieces that end in `b` are looked up, and none is a word. No place except the end is marked. `[]`, with no search. Correct.

**19 times `a` with `a`, `aa`, `aaa`:** all places are marked, and the search returns 66,012 sentences. I can check the number: let f(k) be the number of ways for k letters. The last word has 1, 2 or 3 letters, so f(k) = f(k−1) + f(k−2) + f(k−3), and f(19) = 66,012. Correct.

My tests also compare random texts with a program that grows sentences from the words and never cuts the text.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All sentences, any order, words can be reused |
| By hand | 4 min | `catsanddog` as jumps between places |
| Backtracking | 7 min | Choose, go on, undo; what `path` means |
| Its weakness | 4 min | 19 times `a` and a `b`; size of the answer |
| The table | 5 min | "Can the end be reached from here?", right to left |
| Code | 9 min | Table, search, join |
| Test | 5 min | Example 1, Example 3, one text with a dead end |
| Challenges and follow-ups | 6 min | Complexity, stored lists, counting |
| Reserve | 2 min | |

**Where the time should go:** into the difference between two sizes: the size of the search and the size of the answer. The code is short.

**If you get stuck:**

1. Draw the tree for `catsanddog`. Each arrow is one round of your loop, and each box is one call.
2. If you can't find the pruning, write the plain backtracking and test it. It is a full solution for 20 letters.
3. If sentences come out too long, print `path` before and after each call. It must be the same both times.
4. If you can't decide on the direction of the table, ask the question in words: "I stand here. What do I want to know?"

## 9. Interviewer challenges

### About the cost

#### What is the time complexity? Is it still exponential after the pruning?

**What they are testing:** whether you can talk about an algorithm whose answer can be huge.

**How to reason:** separate the work that leads to an output from the work that doesn't.

**What I say:** "In the worst case yes, because the answer itself can be exponential. For 20 letters `a` with the words `a` and `aa` there are 10,946 sentences. But the pruned search does no work without a result: each call lies on the way to a sentence. So the time is about the number of sentences, times at most 20 words per sentence, times a few short lookups. Without pruning, the search can make half a million calls and return nothing."

**Nuance:** an algorithm whose time is measured by the size of its answer is called output-sensitive. It is the honest way to state the cost for "list everything" problems.

#### Why not store the lists of sentences? Then nothing is computed twice.

**What they are testing:** whether you see what memoization costs here.

**How to reason:** what is reused, and what must be written anyway?

**What I say:** "It works, and it also removes the dead ends. But when I reuse a stored list, I still have to copy each of its strings into a longer one. So for a large answer I save few steps, and I keep all the lists in memory. With 19 letters and the words `a`, `aa`, `aaa`, the lists hold about 4 million characters for an answer of 2 million. The booleans give me the same protection with 20 bytes."

**Nuance:** if the interviewer asks for the number of sentences only, storing is the right thing. Then the stored value is one number per place, and it is really reused without copying.

### About correctness

#### Can the same sentence appear twice in your result?

**What they are testing:** whether you can prove that no set is needed for the answer.

**How to reason:** how do two different branches of the search differ?

**What I say:** "No. Two results come from two different paths in the tree. At the point where they separate, one takes a shorter word than the other. So the next space is at a different place, and the sentences are different strings. Also, I look up pieces in a set, so even a doubled word in the list would not double a sentence."

**Nuance:** this changes if I loop over the word list instead of over the ends, and the list has a word twice. Then the same sentence would be found twice. The statement excludes this, but the loop over ends doesn't even need that promise.

#### You already know Word Break. Why can't you use the same table from left to right?

**What they are testing:** whether you know what the table means, or only how it is filled.

**How to reason:** which places does the search visit, and what does it know about them?

**What I say:** "Left to right tells me which places can be reached from the start. My search goes from left to right too. When it stands on a place, it has reached it, so that table would say 'true' every time. I tried it with 19 `a` and a `b`: still 521,984 calls. I need the table that looks at the other side."

**Nuance:** both directions work if the search runs against the table. With the left-to-right table I could search from the end of the string back to the start, and put each word in front of the path.

## 10. Follow-up questions the interviewer might ask

**"Return only the number of sentences."**
Store one number per place: `ways[start]` is the sum of `ways[end]` over all words from `start` to `end`, with `ways[n] = 1`. O(T + n · L²) expected time and O(n + T) space, even if the number is huge. That is [[cses-word-combinations|Word Combinations]].

**"Return only the sentence with the fewest words."**
Store for each place the smallest number of words to the end, and the end of the first word that reaches it. Then follow these ends from place 0. O(T + n · L²) expected time, O(n + T) space.

**"The caller wants only the first ten sentences."**
Stop the search when ten sentences are found. With the pruning, each sentence costs at most n further calls, so this takes O(T + n · L² + 10 · n · L²) expected time, although there may be a million sentences. Without the pruning there would be no such promise.

**"The string has 1,000 letters, but the answer is still small."**
Then the table is not a detail any more, it is the solution. The search costs O(A · n · L²), as before. Two things change: up to 1,001 calls can be open, and Approach 1 is out of the question. O(n + T) space.

**"Every word may be used at most once."**
Now the future depends on the words that are used up, not only on the place. The table still helps, since a place that can't finish with free use can't finish with less. But a marked place can now be a dead end. Mark the words in `path` as used and take the mark back in the undo step. The time is exponential in the worst case, with O(n + T) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping after the first word that works.** That is right for the yes-or-no question. Here it loses sentences. With a `break` after the undo, the dry-run input gives only `cat sand dog` (verified).
- **Using the table "reachable from the start" for the pruning.** The answers stay right, but nothing is pruned: 521,984 calls as before (verified).
- **Promising a polynomial time.** The answer alone can be exponential in the length of the text.
- **Calling the plain backtracking "fast because it stops early".** It stops early at a wrong piece. In 19 times `a` and a `b`, the wrong piece comes last.

### Implementation mistakes

> [!MISTAKE] Forgetting to take the word back
> Without `path.remove(path.size() - 1)`, the dry-run input gives `cat sand dog` and `cat sand dog cats and dog` (verified). The first sentence is right, so a test with a single sentence does not show the mistake.

- **`canFinish[n]` is not set to `true`.** Then no place is ever marked, and every input gives `[]` (verified).
- **Returning an empty list at the end of the string in Approach 3.** It must be a list with one empty string. Otherwise every input gives `[]` (verified).
- **A space too many.** `piece + " " + rest` without the test for an empty `rest` gives `"cat sand dog "` with a space at the end (verified).
- **A window that is one letter too short.** With `start + longest - 1`, the text `"ab"` with `["ab", "a"]` gives `[]` instead of `["ab"]` (verified).
- **Collecting `path` itself instead of a joined string.** If the answer were a list of lists, `sentences.add(path)` would add the same list each time, and it is empty at the end. Copy it: `new ArrayList<>(path)`.

## 12. Pattern recognition

**The pattern:** backtracking with a look-ahead table. The search lists all solutions. A small table answers "is there any solution from here?" and keeps the search away from dead ends. The lesson [[a9-pruning|Pruning]] shows other tests of this kind.

**Signals in the problem statement:**

- "Return all possible …", in any order.
- A very small limit for the length, here 20.
- A promise that the answer is not too large.
- The yes-or-no version of the question has an easy table.

**Related problems in this list:**

- [[nc-word-break|Word Break]]: the yes-or-no question, which gives the table.
- [[nc-palindrome-partitioning|Palindrome Partitioning]]: the same search, where a piece must be a palindrome. There, no dead ends exist, because every single letter is a palindrome.
- [[cses-word-combinations|Word Combinations]]: the number of ways for a long text.
- [[nc-combination-sum|Combination Sum]]: choose, go on, undo, with numbers instead of words.
- [[nc-word-search-ii|Word Search II]]: many words at once in a grid, with a trie for the pruning.

**Takeaway:** when you must list all solutions, spend nothing on branches without one. Ask the yes-or-no question first.

## 13. 60-second revision card

**Key insight:** first mark the places from which the end can be reached. Then every step of the backtracking leads to a sentence.

**Invariant:** the words in `path` cover exactly the letters before `start`, and `start` is a marked place.

**Complexity:** O(T + (1 + A) · n · L²) expected time for A sentences. O(n + T) space besides the answer.

**Code skeleton:**

```java title="Word Break II, compact"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<String> wordBreak(String s, List<String> wordDict) {
        int n = s.length();
        Set<String> words = new HashSet<>(wordDict);
        boolean[] canFinish = new boolean[n + 1];
        canFinish[n] = true;
        for (int start = n - 1; start >= 0; start--) {
            for (int end = start + 1; end <= n && !canFinish[start]; end++) {
                canFinish[start] = canFinish[end] && words.contains(s.substring(start, end));
            }
        }
        List<String> sentences = new ArrayList<>();
        search(s, 0, words, canFinish, new ArrayList<>(), sentences);
        return sentences;
    }

    private static void search(String s, int start, Set<String> words, boolean[] canFinish,
                               List<String> path, List<String> sentences) {
        if (start == s.length()) sentences.add(String.join(" ", path));
        for (int end = start + 1; end <= s.length(); end++) {
            if (!canFinish[end] || !words.contains(s.substring(start, end))) continue;
            path.add(s.substring(start, end));
            search(s, end, words, canFinish, path, sentences);
            path.remove(path.size() - 1);
        }
    }
}
```

**Main traps:**

- Fill the table from right to left, with `canFinish[n] = true`.
- Undo after each call.
- No space at the end of a sentence.
- The answer can be exponential, so say the cost per sentence.

**What to say in one breath:** "From right to left, I mark each place from which the rest can be covered by words. Then I build the sentences by backtracking: choose a word, go on, take it back. I choose a word only if the place after it is marked. So each branch ends in a sentence, and the time depends on the size of the answer."
