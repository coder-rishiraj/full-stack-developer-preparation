---
problemId: nc-partition-labels
title: Partition Labels
source: neetcode
sourceUrl: https://leetcode.com/problems/partition-labels/
difficulty: medium
patterns: [greedy, intervals, hashing]
relatedLessons: [a10-sorting-greedy, a10-local-vs-global, a2-intervals, a2-hashing, a2-frequency-counting]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a string of lowercase letters. Cut it into pieces, without changing the order of the letters. No letter may appear in two different pieces. Make as many pieces as possible.

Return the lengths of the pieces, from left to right.

**Example 1**

- Input: `s = "ababcbacadefegdehijhklij"`
- Output: `[9, 7, 8]`
- Why: the pieces are `ababcbaca`, `defegde` and `hijhklij`. All a, b and c are in the first piece, all d, e, f and g in the second, and the rest in the third. No finer cut is allowed.

**Example 2**

- Input: `s = "eccbbbbdec"`
- Output: `[10]`
- Why: the first `e` and the last `e` must be in the same piece, and so must the first and the last `c`. So the whole string is one piece.

**What the problem statement guarantees**

- The string has between 1 and 500 characters.
- It contains only the letters `a` to `z`.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The best solution needs a single idea about each letter. Find it by playing with small strings.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Take `"abacbddefe"` and find the pieces by hand. Watch what your eyes do while you search.
3. Write down a slow method that tests every possible place for a cut.
4. Ask what you need to know about a letter when you meet it for the first time.
5. Test your idea on `"abab"`. Many first ideas cut this string, and that is wrong.

Open a hint only after some minutes without progress.

> [!HINT] Hint 1: a small nudge
> The first character belongs to the first piece. Which other characters must then be in this piece too?

> [!HINT] Hint 2: the kind of tool you need
> A piece that contains a letter must go on at least until this letter occurs for the last time. How can you know these positions in advance, for all letters, with one pass?

> [!HINT] Hint 3: almost the whole plan
> Store the last position of each letter. Then scan from the left and keep the furthest last position of all letters in the current piece. When the scan arrives at exactly this position, close the piece and start a new one. Explain why a cut at this moment is allowed, and why no cut before it was.

**Check yourself before revealing the walkthrough**

- [ ] `"abacbddefe"` gives `[5, 2, 3]`
- [ ] `"abab"` gives `[4]`, not `[3, 1]`
- [ ] `"abc"` gives `[1, 1, 1]`, and `"a"` gives `[1]`
- [ ] The lengths that I return add up to the length of the string
- [ ] I can explain why nobody can make more pieces

## 3. Interview script: understand the problem (≈2 min)

The story is short. Two details decide about the code: what exactly may not be split, and what you return.

**Me:** I cut the string into consecutive pieces. If I join them again, I get the original string. Right?

**Interviewer:** Yes, no reordering.

**Me:** And each letter may appear in one piece only. Inside the piece it may appear several times?

**Interviewer:** Yes, as often as you like.

**Me:** I want as many pieces as possible. Can there be two different best answers?

**Interviewer:** What do you think?

**Me:** I'm not sure yet. Let me try an example: `"abacbddefe"`.

```text
index    0  1  2  3  4  5  6  7  8  9
letter   a  b  a  c  b  d  d  e  f  e

a        a-----a
b           b--------b
c                 c
d                       d--d
e                             e-----e
f                                f

pieces   [===========]  [==]  [=====]     lengths 5, 2, 3
```

**Me:** The a's go from 0 to 2, so there's no cut between them. The b's go from 1 to 4, which overlaps the a's. So the first piece must go to 4. After 4, none of these letters comes again, so I can cut. A cut is either allowed or not, and that doesn't depend on the other cuts. So the best answer takes *all* allowed cuts, and there's only one best answer.

**Interviewer:** Good.

**Me:** What do I return, the pieces or their lengths?

**Interviewer:** The lengths, as a list, from left to right.

**Me:** Which characters can occur, and how long is the string?

**Interviewer:** Only lowercase letters, up to 500 characters.

**Me:** Then even a slow method would finish. But I'd like to get to one that reads the string once or twice.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500, for the length n of s | Even n³ is only 1.25 · 10^8 steps. The limit does not force a fast solution, but the interviewer will ask for one. |
| Only the letters a to z | An array with 26 entries is enough to store something per letter. There can be at most 26 pieces. |
| Each letter in at most one piece | A cut is forbidden between two equal letters. |
| Return the sizes | I need the start of the current piece to compute its length. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The pieces are consecutive and keep the order | A solution is a set of cut positions, nothing else. |
| The lengths go from left to right | I can add each length when I close a piece. |
| A letter may be repeated inside a piece | The rule is not "all letters in a piece are different". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| s is not null and not empty | The constraints say so. I add no check. |
| The returned list does not have to be changeable | I return an `ArrayList`, which is the usual choice. |

### Edge cases I will keep in mind

- One character: `"a"` gives `[1]`.
- One letter only: `"zzzz"` gives `[4]`.
- All letters different: `"abc"` gives `[1, 1, 1]`.
- First and last letter equal: `"abca"` gives `[4]`.
- Spans that overlap but do not contain each other: `"abab"` gives `[4]`.

## 4. Think out loud: from first idea to best solution

> "A cut is allowed if no letter appears on both sides. I can test each place on its own, that's slow but right. Then I turn it around: I begin with a piece and let it grow until it's closed. For that I search the last position of each letter. And if I store these positions first, one scan is enough."

### Approach 1: Test every place for a cut (cubic)

#### What I say out loud

> "There are n - 1 places between the characters. For each one I check whether some letter appears on the left and on the right. If not, the cut is allowed. I take all allowed cuts. Is it fine to take them all? Yes: a cut separates everything on its left from everything on its right, so other cuts don't disturb it. Comparing all pairs for each place is n cubed."

#### Intuition

You might first think of trying all *combinations* of cuts and picking the best valid one. There are 2ⁿ⁻¹ of them. But the combinations are not needed. The rule "no letter in two pieces" can be tested for each cut alone:

- If a letter appears on both sides of a cut, then it is in two pieces. The other cuts cannot repair that.
- If every single cut is fine, then two different pieces always have a cut between them, so they share no letter.

So each cut is good or bad by itself. The largest number of pieces uses all good cuts.

#### Algorithm

1. Set `start = 0`, the beginning of the current piece.
2. For each `cut` from 1 to n (a cut before this index; n is the end of the string):
   - compare each character before the cut with each character from the cut on;
   - if no two are equal, add `cut - start` to the result and set `start = cut`.
3. Return the result.

#### Why it is correct

The test is the definition: a cut is used only if no letter is on both sides. By the argument above, all chosen cuts together are valid. And no solution can have more pieces, because each of its cuts must pass the same test, so it is among the chosen ones. The cut at n always passes, since nothing is behind it. So the last piece is closed too.

#### Dry run

`s = "abacbddefe"`

| cut | Left and right side | Equal letters found | Result so far |
|---|---|---|---|
| 1 | a, bacbddefe | a at 0 and 2 | [] |
| 2 | ab, acbddefe | a at 0 and 2 | [] |
| 3 | aba, cbddefe | b at 1 and 4 | [] |
| 4 | abac, bddefe | b at 1 and 4 | [] |
| 5 | abacb, ddefe | none: cut | [5] |
| 6 | abacbd, defe | d at 5 and 6 | [5] |
| 7 | abacbdd, efe | none: cut | [5, 2] |
| 8 | abacbdde, fe | e at 7 and 9 | [5, 2] |
| 9 | abacbddef, e | e at 7 and 9 | [5, 2] |
| 10 | the whole string | nothing on the right: cut | [5, 2, 3] |

This took 110 comparisons.

#### Java code

```java title="Approach 1: test every place for a cut"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> partitionLabels(String s) {
        List<Integer> sizes = new ArrayList<>();
        int start = 0;                           // first index of the current piece
        for (int cut = 1; cut <= s.length(); cut++) {
            if (canCut(s, cut)) {
                sizes.add(cut - start);
                start = cut;
            }
        }
        return sizes;
    }

    /** True if no letter appears both before index `cut` and from index `cut` on. */
    private static boolean canCut(String s, int cut) {
        for (int left = 0; left < cut; left++) {
            for (int right = cut; right < s.length(); right++) {
                if (s.charAt(left) == s.charAt(right)) {
                    return false;
                }
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n³) in the worst case**, where n is the length of s. There are n places, and each one can need up to n² / 4 comparisons. The inner loops stop at the first pair of equal letters, but there are strings where this comes late: a block of a's, followed by a block of b's. Each place inside the b's compares all the a's with the rest first. For 250 a's and 250 b's I counted 7,844,248 comparisons. That is about n³ / 16. For n = 500 this is still fast.

#### Space complexity

**O(1) auxiliary space**. The result list has at most 26 entries and is the output.

#### The bridge to the next approach

> "Look at the cuts 1 and 2. Both fail because of the same pair, the a at 0 and the a at 2. When I see the first a, I could already know that no cut before index 2 has a chance. So instead of testing places, I can ask each letter: how far must the piece go because of you? Then I jump directly to that place."

### Approach 2: Let each piece grow to the last occurrence

#### What I say out loud

> "I begin a piece at the first character. It has to go at least to the last occurrence of this letter. On the way there I meet other letters, and each of them may push the end further. When I've checked all characters up to the end, and nothing pushes any more, the piece is finished. I search the last occurrence from the back of the string each time. That's n squared."

#### Intuition

The piece has a fixed start and an end that can only move to the right. Each character in the piece makes a demand: "the end must be at least at my last occurrence".

```text
index    0  1  2  3  4  5  6  7  8  9
letter   a  b  a  c  b  d  d  e  f  e

a at 0:  [-----]                          end 2
b at 1:  [-----------]                    end 4
a at 2:  [-----------]                    end 4
c at 3:  [-----------]                    end 4
b at 4:  [-----------]                    end 4, all checked: close
```

Notice that the end moves while you walk towards it. The piece is closed when you catch up with it.

#### Algorithm

1. Set `start = 0`. While `start < n`:
   - set `end = start`;
   - for each i from `start` to `end`: `end = max(end, last occurrence of s[i])`. The loop limit moves with `end`.
   - add `end - start + 1` to the result, and set `start = end + 1`.
2. Return the result.

#### Why it is correct

- **The piece is not too short.** When the loop is over, the last occurrences of all its letters are inside. So none of its letters comes again behind it. The cut is allowed.
- **The piece is not too long.** The end moved only because a letter in the piece occurs there. A cut before the final end would have this letter, or one that led to it, on both sides. So each piece ends at the *first* allowed cut after its start. Therefore no allowed cut is skipped, and the number of pieces is the largest possible.

#### Dry run

`s = "abacbddefe"`

| Piece starts at | i, letter | Last occurrence | end | Result |
|---|---|---|---|---|
| 0 | 0, a | 2 | 2 | |
| | 1, b | 4 | 4 | |
| | 2, a | 2 | 4 | |
| | 3, c | 3 | 4 | |
| | 4, b | 4 | 4: caught up, close | [5] |
| 5 | 5, d | 6 | 6 | |
| | 6, d | 6 | 6: close | [5, 2] |
| 7 | 7, e | 9 | 9 | |
| | 8, f | 8 | 9 | |
| | 9, e | 9 | 9: close | [5, 2, 3] |

#### Java code

```java title="Approach 2: let each piece grow to the last occurrence"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> partitionLabels(String s) {
        List<Integer> sizes = new ArrayList<>();
        int start = 0;
        while (start < s.length()) {
            int end = start;
            for (int i = start; i <= end; i++) {       // `end` can move while we walk
                end = Math.max(end, s.lastIndexOf(s.charAt(i)));
            }
            sizes.add(end - start + 1);
            start = end + 1;
        }
        return sizes;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** The two loops together visit each character once, because the next piece starts behind the last one. But `lastIndexOf` is a loop too: it searches from the back of the string. That can take n steps per character. For 250 a's followed by 250 b's I counted 63,000 comparisons in a version with a loop of my own in its place. The formula for this string is n / 2 searches of n / 2 + 1 steps for the a's, and n / 2 searches of one step for the b's.

#### Space complexity

**O(1) auxiliary space**.

#### The bridge to the next approach

> "The a at 0 and the a at 2 ask the same question: where is the last a? The answer never changes. There are only 26 different letters, so there are only 26 different answers. One pass before the main loop can collect them all: I write down the index of each letter, and later ones overwrite earlier ones. What's left at the end is the last occurrence."

### Approach 3: Table of last occurrences, one scan (recommended)

#### What I say out loud

> "First pass: for each letter, store its last index. Second pass: I scan from the left and keep `end`, the furthest last index of all the letters in the current piece. When i equals `end`, no letter of this piece comes again later. So I close the piece here. Both passes are linear, and the table has 26 entries."

#### Intuition

The table answers the question "until when am I bound by this letter?". The scan carries one number, the strongest demand so far.

```text
index    0  1  2  3  4  5  6  7  8  9
letter   a  b  a  c  b  d  d  e  f  e
last     2  4  2  3  4  6  6  9  8  9
end      2  4  4  4  4  6  6  9  9  9
i = end              ^     ^        ^
                     cut   cut      cut
```

Look at index 3. The letter c occurs for the last time there. But the piece is still bound by the b, so `end` is 4, and there is no cut. This is where two tempting shorter rules go wrong:

| Rule | Input | Right answer | The rule returns | What goes wrong |
|---|---|---|---|---|
| Cut when the current letter does not come again | `"aba"` | `[3]` | `[2, 1]` | b is finished, but a is not |
| Cut after the last occurrence of the piece's first letter | `"abab"` | `[4]` | `[3, 1]` | a is finished, but b is not |
| Cut when no letter of the piece comes again | any | right | right | proof below |

I ran the first two rules on these inputs.

The method is **greedy**: it closes a piece at the first possible moment and never changes that decision.

#### Algorithm

1. Fill `last[26]`: for each index i, set `last[s[i]] = i`.
2. Set `start = 0`, `end = 0`.
3. For each index i:
   - `end = max(end, last[s[i]])`;
   - if `i == end`: add `i - start + 1` to the result and set `start = i + 1`.
4. Return the result.

#### Why it is correct

**Invariant:** at each index i, `end` is the largest last occurrence of all the letters from `start` to i. Letters of earlier pieces do not come again, so `end` is also the largest last occurrence of *all* letters from 0 to i.

- **A cut at `i == end` is allowed.** All letters seen so far have their last occurrence at i or before. So none of them appears on the right.
- **No other cut is allowed.** If `i < end`, some letter seen so far has its last occurrence at `end`, on the right of i. A cut after i would have this letter on both sides.

So the scan makes exactly the allowed cuts, all of them. Every other solution can use only allowed cuts, so it has at most as many pieces.

Why does the loop close the last piece? At i = n - 1, `end` cannot be larger than n - 1, and the letter there has its last occurrence there. So `i == end` holds.

**The 20-second version to say to the interviewer:**

> "A cut is allowed exactly if no letter from the left comes again on the right. I keep the furthest last occurrence of everything I've seen. If the scan is there, nothing on the left comes again, so I may cut. If it isn't there yet, some letter comes again later, so nobody may cut here. So I make all the allowed cuts, and there can't be more pieces."

#### Dry run

`s = "abacbddefe"`

| i | Letter | last | end | i == end? | start after | Result |
|---|---|---|---|---|---|---|
| 0 | a | 2 | 2 | no | 0 | [] |
| 1 | b | 4 | 4 | no | 0 | [] |
| 2 | a | 2 | 4 | no | 0 | [] |
| 3 | c | 3 | 4 | no | 0 | [] |
| 4 | b | 4 | 4 | yes, 4 - 0 + 1 = 5 | 5 | [5] |
| 5 | d | 6 | 6 | no | 5 | [5] |
| 6 | d | 6 | 6 | yes, 6 - 5 + 1 = 2 | 7 | [5, 2] |
| 7 | e | 9 | 9 | no | 7 | [5, 2] |
| 8 | f | 8 | 9 | no | 7 | [5, 2] |
| 9 | e | 9 | 9 | yes, 9 - 7 + 1 = 3 | 10 | [5, 2, 3] |

#### Java code

```java title="Approach 3: table of last occurrences, one scan (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Integer> partitionLabels(String s) {
        int[] last = new int[26];                // last index of each letter
        for (int i = 0; i < s.length(); i++) {
            last[s.charAt(i) - 'a'] = i;         // later indices overwrite earlier ones
        }
        List<Integer> sizes = new ArrayList<>();
        int start = 0;                           // first index of the current piece
        int end = 0;                             // the piece must reach at least this far
        for (int i = 0; i < s.length(); i++) {
            end = Math.max(end, last[s.charAt(i) - 'a']);
            if (i == end) {                      // no letter of this piece comes again
                sizes.add(i - start + 1);
                start = i + 1;
            }
        }
        return sizes;
    }
}
```

#### Time complexity

**O(n) in every case**: two passes with a constant amount of work per character. That is 1,000 rounds for n = 500.

It is optimal in order of growth. In the worst case a correct program has to read essentially every character: in a string like `"aaaa…"`, changing the last letter to a b changes the answer.

#### Space complexity

**O(1) auxiliary space**: the table always has 26 entries, no matter how long the string is. For an alphabet with k letters it is O(k). The result list is the output and is not counted.

#### The bridge to the next approach

> "That's my answer. There is another way to see it, and it connects the problem to a well-known one. Each letter is an interval, from its first to its last position. Overlapping intervals must be in the same piece. So this is Merge Intervals with at most 26 intervals."

### Alternative: merge the spans of the letters

It has the same cost. It is useful if you get the spans directly and not as a string, or if you know Merge Intervals well and want to build on it.

#### What I say out loud

> "For each letter I compute its span, from the first to the last index. I go through the spans in the order of their starts. If a span begins after the end of the current block, the block is a finished piece. Otherwise it joins the block, and the end becomes the larger one."

#### Intuition

A cut is forbidden inside a span. So all spans that overlap go into one piece. Overlapping spans are joined into blocks, and each block is a piece. That is [[nc-merge-intervals|Merge Intervals]]. (See [[a2-intervals|Intervals]].)

```text
index    0  1  2  3  4  5  6  7  8  9
a        [-----]
b           [--------]
c                 |
d                       [--]
e                             [-----]
f                                |
blocks   [===========]  [==]  [=====]
```

There is no gap between the blocks, because each index belongs to some letter. So the length of a block is the length of a piece.

No sort is needed: if you collect the letters when you meet them for the first time, they are in the order of their starts.

#### Algorithm

1. Go through the string. For each letter, store its first and its last index. Append a letter to `order` when it appears for the first time.
2. The first block is the span of the first letter.
3. For each further letter in `order`: if its first index is larger than the block's end, add the block's length to the result and begin a new block. In any case, set the end to the larger one of the block's end and the letter's last index.
4. Add the length of the last block.

#### Why it is correct

The letters come in the order of their first index. So if a span begins after the end of the block, all later spans do too, and nothing can join the block any more. The place behind the block is outside of every span, so the cut is allowed. Inside a block, each place lies inside at least one span, so no cut is allowed there. These are again exactly the allowed cuts.

#### Dry run

`s = "abacbddefe"`

| Letter | Span | Begins after the block's end? | Block after | Result |
|---|---|---|---|---|
| a | 0 to 2 | first block | 0 to 2 | [] |
| b | 1 to 4 | no | 0 to 4 | [] |
| c | 3 to 3 | no | 0 to 4 | [] |
| d | 5 to 6 | 5 > 4 yes | 5 to 6 | [5] |
| e | 7 to 9 | 7 > 6 yes | 7 to 9 | [5, 2] |
| f | 8 to 8 | no | 7 to 9 | [5, 2] |

The last block is added after the loop: `[5, 2, 3]`.

#### Java code

```java title="Alternative: merge the spans of the letters"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<Integer> partitionLabels(String s) {
        int[] first = new int[26], last = new int[26];
        Arrays.fill(first, -1);
        List<Integer> order = new ArrayList<>(); // letters by first appearance
        for (int i = 0; i < s.length(); i++) {
            int letter = s.charAt(i) - 'a';
            if (first[letter] == -1) {
                first[letter] = i;
                order.add(letter);
            }
            last[letter] = i;
        }
        List<Integer> sizes = new ArrayList<>();
        int start = 0;
        int end = last[order.get(0)];
        for (int letter : order) {
            if (first[letter] > end) {           // a gap between spans: close the block
                sizes.add(end - start + 1);
                start = first[letter];
            }
            end = Math.max(end, last[letter]);
        }
        sizes.add(end - start + 1);              // the last block has no span after it
        return sizes;
    }
}
```

#### Time complexity

**O(n)** in every case: one pass over the string and one over at most 26 letters.

#### Space complexity

**O(1) auxiliary space**: three collections with at most 26 entries.

## 5. Comparison table

n = length of the string, at most 500. The alphabet has 26 letters. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every place for a cut | O(n³) | O(n³) | O(1) |
| 2. Let each piece grow to the last occurrence | O(n²) | O(n²) | O(1) |
| 3. Table of last occurrences, one scan | O(n) | O(n) | O(1), 26 entries |
| Alt. Merge the spans of the letters | O(n) | O(n) | O(1), 26 entries each |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every place for a cut | It is the definition; easy to trust | Cubic | As the baseline and for tests |
| 2. Let each piece grow to the last occurrence | Short; no table | Searches the same letter many times | For a quick answer on short strings |
| 3. Table of last occurrences, one scan | Shortest fast code; cuts while scanning | Needs a pass before the scan | The answer |
| Alt. Merge the spans of the letters | Builds on a known problem; works with given spans | More code; the last block needs an extra line | When the input is spans, or to show the connection |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is about ten lines, and its proof is two sentences.

**Is it optimal?** Yes, O(n) time and constant extra space. You need the information about the future of each letter, so a single pass that prints each piece at once is not possible: after reading `"a"`, nobody can know whether another a comes later.

**When another one is better in practice:** if the data is given as spans (first and last time of each customer, for example), use the merge. Then sort the spans by their start first.

**When to stop:** after Approach 3. With n at most 500, all versions are fast. Say that openly: you improve it because the idea is better, not because the limit demands it.

## 7. Interview script: code it and test it

### What I say while coding

> "`last` has 26 entries. I subtract 'a' to get the index of a letter."

> "I overwrite the entry each time. After the pass it holds the last index. No comparison needed."

> "In the scan, I update `end` first. Then I compare. A letter that occurs only once has itself as its last index, and it must be able to close a piece at once."

> "I take the maximum. A letter with an early last index must not pull the end back."

> "The length is i minus start plus one, because both ends belong to the piece."

> "I don't reset `end`. The next letter has a last index of at least i + 1, so the maximum is right anyway."

> "After the loop nothing is left open: at the last index, i always equals `end`."

### Testing out loud

**Normal case:** `"abacbddefe"`. The `end` goes 2, 4, 4, 4, 4: cut, length 5. Then 6, 6: cut, length 2. Then 9, 9, 9: cut, length 3. Returns `[5, 2, 3]`. The sum is 10. Correct.

**One character:** `"a"`. `last` is 0, i = 0 = `end`. Returns `[1]`. Correct.

**One letter only:** `"zzzz"`. `end` is 3 from the start. The cut comes at i = 3. Returns `[4]`. Correct.

**All different:** `"abc"`. Each letter has itself as last index. Three cuts. Returns `[1, 1, 1]`. Correct.

**First and last equal:** `"abca"`. `end` is 3 from the start. The b and the c cannot cut. Returns `[4]`. Correct.

**Overlapping spans:** `"abab"`. `end` is 2 at the a, then 3 at the b. At i = 2 the scan is at the last a, but `end` is 3 already. The cut comes at 3. Returns `[4]`. Correct.

**Example 2:** `"eccbbbbdec"`. `end` is 8 at the e, then 9 at the first c. Nothing cuts before 9. Returns `[10]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Consecutive pieces, lengths, only lowercase letters |
| Example by hand | 3 min | Draw the span of each letter |
| Slow solution | 3 min | A cut is allowed or not, independent of the others |
| Find the table | 4 min | From "how far does this letter bind me" to last occurrences |
| Code | 4 min | Two loops |
| Trace | 3 min | Normal case, `"abab"`, one character |
| Challenges and follow-ups | the rest, about 26 min | Proof, large alphabets, streams, intervals |

**Where the time should go:** this is one of the easier medium problems, so be ready for several follow-ups. Use the time you win for a clean proof.

**If you get stuck:**

1. Draw a line from the first to the last occurrence of each letter. The solution is visible in the drawing.
2. Forget "as many as possible" for a moment. Ask only: may I cut *here*?
3. If you think of a rule, test it on `"abab"` and `"aba"`. They break the two most common wrong rules.
4. If the scan with `end` does not come to you, say "each letter is an interval" and merge them.

## 9. Interviewer challenges

### About the proof

#### Why does cutting as early as possible give the largest number of pieces?

**What they are testing:** whether you can argue for a greedy choice, and whether you see that this one is very safe.

**How to reason:** does a cut take anything away from the cuts that come later?

**What I say:** "A cut is allowed or forbidden on its own. It depends only on whether some letter is on both sides. Other cuts don't change that. So I don't have to choose between cuts at all. I take every allowed one, and no solution can have more, because it can't use forbidden ones."

**Nuance:** in most greedy problems one choice excludes others, and you need an exchange argument. For example in [[nc-non-overlapping-intervals|Non Overlapping Intervals]]. Here the choices are independent, which makes the proof shorter.

#### You compare with the letters of the current piece only. Could a letter of an earlier piece come again?

**What they are testing:** whether you see the hidden part of the invariant.

**How to reason:** when was the earlier piece closed?

**What I say:** "No. I closed the earlier piece at the furthest last occurrence of its letters. So none of them appears after that point. For the same reason I don't need to reset `end`: the old value is smaller than the last index of any letter that comes now."

**Nuance:** a reset to `i + 1` would do no harm, but it can go wrong at the end of the string if you then read the character at that index.

### About the resources

#### Is the extra space really O(1)? You have a table and a list.

**What they are testing:** careful use of the notation.

**How to reason:** which of the structures grow when n grows?

**What I say:** "The table has 26 entries for every input, so it's constant with respect to n. The list is the output, and I don't count that. Here even the list is bounded: each piece needs at least one letter of its own, so there are at most 26 pieces."

**Nuance:** if the alphabet were part of the input, for example all Unicode characters, I would say O(k) for k different characters, and use a `HashMap`. The time is then O(n) expected, assuming that the hash codes spread well.

#### Can you do it in one pass, without knowing the last positions in advance?

**What they are testing:** whether you know what information the solution needs.

**How to reason:** what would you have to say after reading only the first letter?

**What I say:** "Not if a piece must be reported as soon as it's finished. After reading `ab`, I can't know whether another a follows. But I can do it with one pass over the string if I report at the end: I keep a stack of blocks. When a letter comes again that belongs to an earlier block, I join all blocks from that one to the top. Each block is joined at most once, so it's linear."

**Nuance:** the stack holds at most 26 blocks. It is worth the effort only if the string comes as a stream and cannot be read twice.

#### How do you know the last piece is added? There is no code after the loop.

**What they are testing:** boundary conditions.

**How to reason:** what are i and `end` at the last index?

**What I say:** "At i = n - 1 the letter there has its last occurrence right there, since nothing follows. And no last index is larger than n - 1. So `end` is exactly n - 1, and the test is true. The last piece is always closed inside the loop."

**Nuance:** the merge version is different. It closes a block only when a new one begins. So it needs the extra line after the loop, and forgetting it loses the last piece.

## 10. Follow-up questions the interviewer might ask

**"Return the pieces themselves."**
Add `s.substring(start, i + 1)` instead of the length. Copying takes O(n) in total. O(n) time, O(n) space for the output.

**"The elements are arbitrary words or numbers, not 26 letters."**
Replace the array by a `HashMap` from element to last index. The scan stays the same. O(n) time expected, assuming that the hash codes spread well, and O(k) space for k different elements.

**"The string is a stream. You can read each character only once."**
Keep a stack of blocks with their start, and for each letter its first index. When a letter comes again, remove blocks from the top while they start after the first index of this letter, and let the block that contains it grow to the current index. At the end the stack holds the pieces. O(n) time in total, O(k) space for k different letters. Nothing can be reported before the stream ends.

**"In how many ways can the string be cut into valid pieces, if the number of pieces does not matter?"**
Each allowed cut can be used or left out, independent of the others. With p pieces in the finest partition there are p - 1 inner cuts, so 2 to the power p - 1 ways. For `"abacbddefe"` that is 4. Since p is at most 26, the number fits into an `int`. O(n) time, O(1) space.

**"Every piece must contain only different letters, and you want as few pieces as possible."**
That is a different rule with a similar scan: extend the piece until a letter would repeat, then cut before it. A set of seen letters is enough, no table of last positions. O(n) time, O(26) space. The greedy proof is "stays ahead": each piece ends as late as possible.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Cutting when the current letter is finished.** `"aba"` gives `[2, 1]` instead of `[3]`. All letters of the piece must be finished, not only the current one.
- **Looking only at the first letter of the piece.** `"abab"` gives `[3, 1]` instead of `[4]`. Letters inside the piece can push the end further.
- **Trying combinations of cuts.** 2ⁿ⁻¹ of them, although each cut can be judged alone.
- **Reading the rule as "no repeated letters in a piece".** Repeating is allowed. What is forbidden is the same letter in two pieces.
- **Saying O(n) for the version with `lastIndexOf`.** The call is a hidden loop. The version is O(n²).

### Implementation mistakes

> [!MISTAKE] Forgetting the maximum
> With `end = last[letter]` instead of the maximum, `"aba"` returns `[2, 1]`. The b pulls the end back to 1. This turns the right method into the first wrong rule.

- **`i - start` instead of `i - start + 1`.** `"abacbddefe"` returns `[4, 1, 2]`. The sum is not the length of the string, and that is an easy check.
- **Adding `i` instead of the length.** The same string returns `[4, 6, 9]`, the ends of the pieces.
- **Not moving `start`.** Then the second length counts from the beginning of the string.
- **Storing the first index instead of the last.** This happens with `putIfAbsent` or a test for "not yet set". Here overwriting is what you want.
- **Forgetting the last block in the merge version.** Without the line after the loop, `"abacbddefe"` returns `[5, 2]`.

## 12. Pattern recognition

**The pattern:** each element has a last occurrence, and a group must reach the furthest one of its members. Scan, keep the maximum, and close the group when the scan catches up.

**Signals in the problem statement:**

- Cut a sequence into consecutive parts.
- Equal elements must stay together.
- "As many parts as possible": close each part as early as you can.
- The input keeps its order, so there is nothing to sort.

**Related problems in this list:**

- [[nc-merge-intervals|Merge Intervals]]: the same blocks, with intervals given directly.
- [[nc-jump-game-ii|Jump Game II]]: the same two moving numbers, a scan and an end that is pushed ahead.
- [[nc-jump-game|Jump Game]]: a reach that grows while you walk towards it.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: also uses the last position of each letter, for a window without repeats.

**Lessons behind it:** [[a10-sorting-greedy|Sort + Greedy Scan]] treats this problem as a greedy scan without a sort.

**Takeaway:** find out for each element how far it binds you. A group is finished when nobody in it is bound any further.

## 13. 60-second revision card

**Key insight:** a cut after index i is allowed exactly if no letter up to i comes again later. That is the case when the scan reaches the furthest last occurrence of all the letters seen.

**Invariant:** `end` is the largest last index of all letters in the current piece. The letters of the closed pieces never come again.

**Complexity:** O(n) time, two passes. O(1) auxiliary space: 26 entries.

**Code skeleton:**

```java title="Partition Labels: last occurrences and a moving end" fragment="public List<Integer> partitionLabels(String s)"
int[] last = new int[26];
for (int i = 0; i < s.length(); i++) last[s.charAt(i) - 'a'] = i;
List<Integer> sizes = new ArrayList<>();
int start = 0, end = 0;
for (int i = 0; i < s.length(); i++) {
    end = Math.max(end, last[s.charAt(i) - 'a']);   // the piece must reach this far
    if (i == end) {                                 // nobody is bound any further
        sizes.add(i - start + 1);
        start = i + 1;
    }
}
return sizes;
```

**Main traps:**

- Take the maximum. One finished letter is not enough.
- Length = i - start + 1.
- Move `start` after each cut.
- The rule is about letters in *different* pieces, not about repeats inside a piece.

**What to say in one breath:** "A piece must reach the last occurrence of each of its letters. I store the last index of all 26 letters in one pass. In the second pass I keep the furthest last index of the current piece. When the scan gets there, no letter comes again, so I cut and note the length. These are all the cuts that are allowed, so nobody can make more pieces."
