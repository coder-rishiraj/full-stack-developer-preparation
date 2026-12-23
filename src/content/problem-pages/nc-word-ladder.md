---
problemId: nc-word-ladder
title: Word Ladder
source: neetcode
sourceUrl: https://leetcode.com/problems/word-ladder/
difficulty: hard
patterns: [graphs, bfs, hashing]
relatedLessons: [a8-multi-source-bfs, a8-bfs, a8-graph-representation, a1-hashmap, a5-queue]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get two different words of the same length, `beginWord` and `endWord`, and a list of allowed words. In one step you replace a single letter of the current word, and the result has to be in the list. Starting from `beginWord`, reach `endWord` with as few steps as possible. Return how many **words** the shortest sequence contains, with both ends counted. If there is no such sequence, return 0.

**Example 1**

- Input: `beginWord = "hit"`, `endWord = "cog"`, `wordList = ["hot", "dot", "dog", "lot", "log", "cog"]`
- Output: `5`
- Why: hit → hot → dot → dog → cog. These are four steps and five words. All three letters differ between hit and cog, so at least three steps are needed. Three are not enough, because the first step can only lead to hot.

**Example 2**

- Input: the same words, but the list is `["hot", "dot", "dog", "lot", "log"]`
- Output: `0`
- Why: `cog` is not in the list, so it can never be the result of a step.

**What the problem statement guarantees**

- All words have the same length, between 1 and 10, and consist of lowercase English letters.
- The list has between 1 and 5000 words, all different.
- `beginWord` and `endWord` are different. `beginWord` does not have to be in the list.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Once you see the right picture, the search is standard. What makes the problem hard is one question inside it: how do you find the possible next words quickly? Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the words of Example 1 on paper, and draw a line between two words if one step leads from one to the other.
3. Find the shortest way in your drawing. How would a program find it?
4. Think about the cost for 5000 words before you code.

> [!HINT] Hint 1: a small nudge
> Your drawing has points and lines. Every line costs one step. You want the fewest lines between two points. In which order should you visit the points?

> [!HINT] Hint 2: the kind of tool you need
> Go outwards in rounds from the first word: all words one step away, then two steps, and so on. To find the next words, you can compare with every word in the list. Or you turn the question around: how many different words can one step produce at all?

> [!HINT] Hint 3: almost the whole plan
> Put the list into a hash set. Take a word, replace each position by each of the 26 letters, and look the result up. If it is in the set, append it to the queue and remove it from the set, so that it is never visited again. Count the rounds. Return the count when the last word comes out of the queue.

**Check yourself before revealing the walkthrough**

- [ ] My answer for Example 1 is 5, not 4
- [ ] It returns 0 when `endWord` is not in the list
- [ ] I can say how many candidates one word produces, and compare that with the length of the list
- [ ] I mark a word when I put it into the queue, not later

## 3. Interview script: understand the problem (≈4 min)

**Me:** One step replaces exactly one letter. No inserting, no deleting?

**Interviewer:** Right. All words have the same length.

**Me:** Every word after the first has to be in the list, also the last one?

**Interviewer:** Yes.

**Me:** So if `endWord` isn't in the list, the answer is 0 at once. And `beginWord` may be missing from it. The result counts words, not steps?

**Interviewer:** Words. For "hit" to "cog" you return 5.

**Me:** How many words, and how long?

**Interviewer:** Up to 5000 words, up to 10 letters, lowercase.

**Me:** Let me draw the first example. Words are points, and I connect two words that differ in one letter.

```mermaid title="Example 1: words that differ in exactly one letter"
flowchart LR
    hit --- hot
    hot --- dot
    hot --- lot
    dot --- lot
    dot --- dog
    lot --- log
    dog --- log
    dog --- cog
    log --- cog
```

**Me:** So this is a graph, although nobody gave me one. The lines go in both directions, and each costs one step. I need a shortest path from hit to cog.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 5000 words | Comparing every pair of words is about 12.5 million comparisons. That is possible, but not elegant. |
| Word length L ≤ 10, lowercase letters | A word has at most 10 · 25 = 250 possible results of one step. That is far less than 5000. |
| All words in the list are different | A hash set holds the list without loss. |
| `beginWord` is not `endWord` | The answer is 0 or at least 2. |
| `beginWord` need not be in the list | I must not look it up and expect to find it. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The result counts words | It is the number of steps plus one. I start counting at 1. |
| `endWord` must be in the list | An early return of 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may not change `wordList` | The statement does not say. I work on a copy. |
| Only the length is needed, not the words | Then I don't have to store where each word came from. |

### Edge cases I will keep in mind

- `endWord` is not in the list: Example 2.
- One step is enough: `hit` → `hot` with the list `["hot"]`. Answer 2.
- Words with one letter: `a` → `c` with `["a", "b", "c"]`. Answer 2.
- `endWord` is in the list but cannot be reached: `hot` → `dog` with `["hot", "dog"]`. Answer 0.
- `beginWord` is in the list too: `aa` → `bb` with `["ab", "bb", "aa"]`. Answer 3.

## 4. Think out loud: from first idea to best solution

> "Trying all sequences would explode, and the first one I find may be too long. In rounds, the first arrival is the shortest. So the search is a breadth-first search, and that won't change any more. What changes is how I find the neighbours of a word: compare with all words, group the words by patterns, or produce all possible results of a step. At the end I can also search from both sides."

### Approach 1: Search in rounds, compare with every word

#### What I say out loud

> "I start with the first word. In each round I take all words from the last round and look for unused words in the list that differ in one letter. Those form the next round. When the last word comes out of the queue, the number of the round is the answer."

#### Intuition

**Breadth-first search** (BFS) visits points in the order of their distance. A **queue** holds the words that wait. A word is new only once, so I remove it from the list of unused words as soon as I reach it. See [[a8-bfs|BFS and DFS]].

```text
round 1    hit
round 2    hot
round 3    dot  lot
round 4    dog  log
round 5    cog              -> answer 5
```

Notice that `cog` could be reached from both `dog` and `log`. It is counted in the round where it appears first.

#### Algorithm

1. Copy the list to `unused`. Put `beginWord` into the queue. `words = 1`.
2. For each round: take exactly the words that are in the queue now.
3. If a word is `endWord`, return `words`.
4. Compare it with each unused word. If they differ in one position, move the unused word to the queue. Otherwise keep it.
5. After the round, increase `words`.
6. If the queue is empty, return 0.

#### Why it is correct

- **Each round holds the words with one distance.** Round 1 has distance 0. A word gets into round r + 1 if it is a neighbour of a word in round r and was in no earlier round. That is exactly "distance r".
- **So the first time `endWord` leaves the queue,** its round is the smallest possible number of words.
- **If the queue runs empty,** all words that can be reached were visited, and `endWord` was not among them.

#### Dry run

Example 1. The state at the start of each round:

| words | Queue | Unused |
|---|---|---|
| 1 | hit | hot, dot, dog, lot, log, cog |
| 2 | hot | dot, dog, lot, log, cog |
| 3 | dot, lot | dog, log, cog |
| 4 | dog, log | cog |
| 5 | cog | (empty) |

In round 5, `cog` is `endWord`, and the method returns 5. It compared 17 pairs of words.

#### Java code

```java title="Approach 1: BFS, compare with every word"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int ladderLength(String beginWord, String endWord, List<String> wordList) {
        List<String> unused = new ArrayList<>(wordList);
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(beginWord);
        for (int words = 1; !queue.isEmpty(); words++) {      // one round per layer
            for (int left = queue.size(); left > 0; left--) {
                String word = queue.poll();
                if (word.equals(endWord)) {
                    return words;
                }
                List<String> rest = new ArrayList<>();
                for (String other : unused) {
                    if (differInOne(word, other)) {
                        queue.add(other);                     // reached for the first time
                    } else {
                        rest.add(other);
                    }
                }
                unused = rest;
            }
        }
        return 0;
    }

    private static boolean differInOne(String a, String b) {
        int different = 0;
        for (int i = 0; i < a.length() && different < 2; i++) {
            if (a.charAt(i) != b.charAt(i)) {
                different++;
            }
        }
        return different == 1;
    }
}
```

#### Time complexity

**O(N² · L)** in the worst case, where N is the number of words and L their length. Each of up to N words is compared with all unused words, and one comparison looks at up to L letters. The unused list shrinks. If all words are reached one after the other, the comparisons add up to (N − 1) + (N − 2) + … , about N²/2. Words that are never reached do not make it worse, because then fewer words are taken from the queue.

For N = 5000 that is at most about 12.5 million comparisons, and most of them stop after two different letters. So this version fits the limits.

#### Space complexity

**O(N)** references to words: the queue and the list of unused words. The letters themselves are not copied.

#### The bridge to the next approach

> "Most comparisons fail. For a list of 5000 random words with four letters from a to j, I counted 3.4 million comparisons for fewer than 5000 successes. I search for words that agree with mine except in one position. Can I look them up instead? A hash map finds equal keys. So I need a key that is equal for hot and dot. If I hide the first letter, both become `*ot`."

### Approach 2: Group the words by patterns

#### What I say out loud

> "For each word I write down its patterns, one per position, with a star in place of the letter. Words with a common pattern are neighbours. So I build a map from pattern to words, once. Then the neighbours of a word are the words in its L groups."

#### Intuition

```text
pattern   words of Example 1
*ot       hot  dot  lot
h*t       hot                     hit asks for *it, h*t and hi*
do*       dot  dog                and finds hot under h*t
lo*       lot  log
*og       dog  log  cog
```

Two different words of the same length have a common pattern exactly when they differ in one position: the one with the star.

A group has at most 26 words, because the words in it differ only in the letter at the star.

After a group has been used once, all its words have been reached. So the group can be removed from the map.

#### Algorithm

1. For each word in the list and each position i: add the word to the group of its pattern with a star at i.
2. BFS as before, with a set `seen` of the words that were reached.
3. For a word from the queue: for each of its patterns, take the group out of the map. Append every word in it that is not in `seen`.

#### Why it is correct

The neighbours are the same as in Approach 1, so the rounds are the same. Removing a group is safe: when it was used, all its words were put into `seen`. A second look would find nothing new.

`beginWord` does not have to be in the list. Its patterns are computed when it leaves the queue.

#### Dry run

Example 1.

| words | Word | Groups found (not removed before) | New words |
|---|---|---|---|
| 1 | hit | `h*t`: hot | hot |
| 2 | hot | `*ot`: hot, dot, lot; `ho*`: hot | dot, lot |
| 3 | dot | `d*t`: dot; `do*`: dot, dog | dog |
| 3 | lot | `l*t`: lot; `lo*`: lot, log | log |
| 4 | dog | `*og`: dog, log, cog; `d*g`: dog | cog |
| 4 | log | `l*g`: log | – |
| 5 | cog | it is `endWord`: return 5 | |

In the row for `lot`, the group `*ot` is already gone. `hot` has used it.

#### Java code

```java title="Approach 2: group the words by patterns"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Solution {
    public int ladderLength(String beginWord, String endWord, List<String> wordList) {
        Map<String, List<String>> groups = new HashMap<>();   // "h*t" -> hot, hit, ...
        for (String word : wordList) {
            for (int i = 0; i < word.length(); i++) {
                groups.computeIfAbsent(pattern(word, i), key -> new ArrayList<>()).add(word);
            }
        }
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        seen.add(beginWord);
        queue.add(beginWord);
        for (int words = 1; !queue.isEmpty(); words++) {
            for (int left = queue.size(); left > 0; left--) {
                String word = queue.poll();
                if (word.equals(endWord)) {
                    return words;
                }
                for (int i = 0; i < word.length(); i++) {
                    // Every group is needed once: after that, all its words are seen.
                    List<String> group = groups.remove(pattern(word, i));
                    if (group == null) {
                        continue;
                    }
                    for (String next : group) {
                        if (seen.add(next)) {
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return 0;
    }

    private static String pattern(String word, int i) {
        return word.substring(0, i) + '*' + word.substring(i + 1);
    }
}
```

#### Time complexity

**O(N · L²)** expected, assuming hash codes spread well. There are N · L patterns, and building and hashing one takes O(L). In the search each group is read once, so all groups together have N · L entries. With N = 5000 and L = 10, that is 50,000 patterns to store and as many entries to read.

If many patterns fall into the same bucket, the lookups are slower. Current Java versions turn such a bucket into a balanced tree. That is behaviour of the implementation, not a promise of `HashMap`.

#### Space complexity

**O(N · L²)** letters: N · L patterns with L characters each, and N · L references in the groups. For the largest input these are 50,000 short texts.

#### The bridge to the next approach

> "Now each lookup finds real neighbours. But I store ten extra texts for each word before the search even begins. Can I do it without the map? From one word, a step can lead to only 25 · L texts, because there are only 26 letters. That's at most 250. I can produce all of them and ask a hash set of the words. Then the set is the only extra structure, and it can also remember which words were visited."

### Approach 3: Try all 26 letters (recommended)

#### What I say out loud

> "I put the list into a hash set. For a word I replace each position by each letter from a to z and try to remove the result from the set. If the removal succeeds, the word is allowed and it's new. So I append it to the queue. One call does both tests."

#### Intuition

Compare the sizes. Asking all words in the list costs up to 5000 questions per word. Asking all possible results of a step costs at most 260. The second number does not depend on the list.

```text
hit:  ait bit cit ... zit      26 candidates for position 0
      hat hbt hct ... hzt      26 candidates for position 1 (with hot)
      hia hib hic ... hiz      26 candidates for position 2
```

Three of the 78 candidates are `hit` itself. They do no harm, because `hit` is not in the set any more.

#### Algorithm

1. `unused` = hash set of the list. If `endWord` is not in it, return 0. Remove `beginWord`.
2. Put `beginWord` into the queue, `words = 1`.
3. For each word of a round: if it is `endWord`, return `words`.
4. For each position i and each letter c: write c at position i. If `unused.remove(next)` returns true, append `next` to the queue.
5. After the 26 letters, restore the original letter at position i.
6. After the round, increase `words`. If the queue is empty, return 0.

#### Why it is correct

**The candidates are the neighbours:** a text differs from the word in one position exactly when it is one of the candidates (apart from the word itself). Being in the set means that it is allowed and was not reached before.

**The invariant:** at the start of a round, the queue contains exactly the words whose shortest sequence has `words` words, and `unused` contains the allowed words that need more.

- It holds in round 1: only `beginWord`.
- A round takes all these words and moves all their unused neighbours to the queue. Those need exactly one word more.

So `endWord` leaves the queue in the right round. If the queue is empty first, it cannot be reached.

**The 25-second version to say to the interviewer:**

> "Words are nodes, and two words are joined if they differ in one letter. All steps cost the same, so a breadth-first search gives the shortest sequence. To find the neighbours, I produce all results of one step, 26 per position, and look them up in a hash set. I remove a word when I reach it, so each word is handled once. The number of the round is the number of words."

#### Dry run

Example 1.

| words | Word | Removed from the set | Queue afterwards | Set afterwards |
|---|---|---|---|---|
| 1 | hit | hot | hot | cog, dog, dot, log, lot |
| 2 | hot | dot, lot | dot, lot | cog, dog, log |
| 3 | dot | dog | lot, dog | cog, log |
| 3 | lot | log | dog, log | cog |
| 4 | dog | cog | log, cog | (empty) |
| 4 | log | – | cog | (empty) |
| 5 | cog | it is `endWord`: return 5 | | |

#### Java code

```java title="Approach 3: try all 26 letters (recommended)"
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public int ladderLength(String beginWord, String endWord, List<String> wordList) {
        Set<String> unused = new HashSet<>(wordList);         // words that were not reached yet
        if (!unused.contains(endWord)) {
            return 0;
        }
        unused.remove(beginWord);
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(beginWord);
        for (int words = 1; !queue.isEmpty(); words++) {      // words: length of the sequence so far
            for (int left = queue.size(); left > 0; left--) {
                String word = queue.poll();
                if (word.equals(endWord)) {
                    return words;
                }
                char[] letters = word.toCharArray();
                for (int i = 0; i < letters.length; i++) {
                    char original = letters[i];
                    for (char c = 'a'; c <= 'z'; c++) {
                        letters[i] = c;
                        String next = new String(letters);
                        if (unused.remove(next)) {            // in the list, and new
                            queue.add(next);
                        }
                    }
                    letters[i] = original;
                }
            }
        }
        return 0;
    }
}
```

#### Time complexity

**O(N · 26 · L²)** expected, assuming hash codes spread well. Each of at most N + 1 words has 26 · L candidates, and each candidate costs O(L) to build, hash and compare. For N = 5000 and L = 10 that is at most 1.3 million lookups, or 13 million letter steps.

In the worst case many texts share a bucket, and a lookup is slower, as described in Approach 2.

**Patterns or 26 letters?**

| | Patterns | 26 letters |
|---|---|---|
| Before the search | N · L patterns to store | one set |
| Per word | L lookups, only real words are found | 26 · L lookups, most of them fail |
| If the alphabet is large or unknown | the same cost | one lookup per letter of the alphabet: bad |
| If the answer is close to the start | everything was grouped anyway | little work was done |

With 26 letters and short words, both are fast. I prefer the second one because it needs less code and memory.

#### Space complexity

**O(N · L)** letters if you count the words, or O(N) references: the set and the queue. The input list is not changed.

#### The bridge to the next approach

> "The bound is good now. What remains is that the search goes out in all directions. With many neighbours per word, the rounds grow quickly, and most of the words I visit are nowhere near the end word. I do know the end word. If I also search from there, both searches stay small and meet in the middle."

### Approach 4: Search from both sides

#### What I say out loud

> "I keep two sets: the newest round of the search from the front, and the newest round from the back. In each step I extend the smaller one. If a candidate is in the other set, the two searches touch, and I know the length."

#### Intuition

If every word leads to about b new words, a search over d steps visits about b^d words. Two searches over d/2 steps visit about 2 · b^(d/2). This is **bidirectional search**. It works here because steps can be reversed.

The extra condition: the word set `unused` is shared. A word that one side has reached is not needed by the other side, because the meeting is noticed in the step where the two sides touch.

#### Algorithm

1. If `endWord` is not in the set, return 0. Remove both words from the set.
2. `side` = {`beginWord`}, `other` = {`endWord`}, `words = 2`.
3. If `side` is larger than `other`, exchange the two.
4. For each candidate of each word in `side`: if it is in `other`, return `words`. If it is unused, remove it and add it to the next round.
5. `side` becomes the next round, and `words` grows by one.
6. If `side` is empty, return 0.

#### Why it is correct

Say that one search has completed a steps and the other b steps, and they have not touched. Then the distance is larger than a + b: on a sequence with at most a + b steps, some word within a steps of the front would be equal or next to a word within b steps of the back, and this would have been noticed. The next extension tests a + b + 1 steps, which means a + b + 2 words. In the first round, a = b = 0, so `words` starts at 2. It grows by one with each extension.

If one side has no new words, it has visited everything that it can reach, so there is no sequence.

#### Dry run

Example 1.

| words | side (extended) | other | What happens |
|---|---|---|---|
| 2 | hit | cog | next round: hot |
| 3 | hot | cog | next round: dot, lot |
| 4 | cog (smaller, so exchanged) | dot, lot | next round: dog, log |
| 5 | dog, log | dot, lot | dog → dot (or log → lot) is in `other`: return 5 |

In the last row it does not matter which of the two words the hash set delivers first. Both touch the other side.

#### Java code

```java title="Approach 4: search from both sides"
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public int ladderLength(String beginWord, String endWord, List<String> wordList) {
        Set<String> unused = new HashSet<>(wordList);         // words that neither side has reached
        if (!unused.remove(endWord)) {
            return 0;
        }
        unused.remove(beginWord);
        Set<String> side = new HashSet<>(Set.of(beginWord));  // the outermost layer of one search
        Set<String> other = new HashSet<>(Set.of(endWord));   // the outermost layer of the other
        for (int words = 2; !side.isEmpty(); words++) {       // words: length if the sides meet now
            if (side.size() > other.size()) {                 // always extend the smaller layer
                Set<String> swap = side;
                side = other;
                other = swap;
            }
            Set<String> nextLayer = new HashSet<>();
            for (String word : side) {
                char[] letters = word.toCharArray();
                for (int i = 0; i < letters.length; i++) {
                    char original = letters[i];
                    for (char c = 'a'; c <= 'z'; c++) {
                        letters[i] = c;
                        String next = new String(letters);
                        if (other.contains(next)) {
                            return words;                     // the two searches touch
                        }
                        if (unused.remove(next)) {
                            nextLayer.add(next);
                        }
                    }
                    letters[i] = original;
                }
            }
            side = nextLayer;
        }
        return 0;
    }
}
```

#### Time complexity

**O(N · 26 · L²)** expected, the same bound: in a bad case both sides together still visit all words. In practice it can be much less. On three random lists of 5000 words with four letters from a to j and an answer of 5, the one-sided search took 3824, 1577 and 3744 words from its queue. The two-sided search extended 30, 20 and 20 words.

That is the good case, with many neighbours per word. On the list of all 1024 words with ten letters from {a, b}, from `aaaaaaaaaa` to `bbbbbbbbbb`, the numbers were 1024 and 563.

#### Space complexity

**O(N · L)** letters: the shared set and two rounds.

## 5. Comparison table

N = number of words, L = word length. "Expected" assumes that hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with every word | O(N² · L) | O(N² · L) | O(N) |
| 2. Patterns | O(N · L²) | larger if many keys share a bucket | O(N · L²) |
| 3. All 26 letters (recommended) | O(N · 26 · L²) | larger if many keys share a bucket | O(N · L) |
| 4. From both sides | O(N · 26 · L²), often far fewer words | larger if many keys share a bucket | O(N · L) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with every word | No hashing; works for any rule "these two are neighbours" | Quadratic in the number of words | Short lists, or an unusual neighbour rule |
| 2. Patterns | No failed candidates; independent of the alphabet | Many texts in memory before the search | Large alphabets, or many searches on one list |
| 3. All 26 letters | Short; one set does everything | Most candidates fail | The answer in an interview |
| 4. From both sides | Visits far fewer words when there are many neighbours | More ways to miscount | Large lists, as an improvement after Approach 3 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say in one sentence that comparing all pairs would also work for 5000 words, then explain why 260 candidates are better than 5000 comparisons.

**Is it optimal?** Reading the words takes N · L steps, so at least this much is needed in the worst case. Approach 3 has an extra factor of 26 · L, and Approach 2 an extra L. For the given limits, all of this is small.

**When to offer Approach 4:** after Approach 3 works, or if the interviewer asks for something faster. Do not begin with it. The rule for counting is easy to get wrong.

**When to stop:** after you have explained the two-sided search. You do not have to code both.

## 7. Interview script: code it and test it

### What I say while coding

> "`left = queue.size()` is read once, at the start of the round. So the inner loop takes the words of this round only, although new words are appended behind them."

> "`unused.remove(next)` returns true only if the word was there. That's the test for 'allowed' and 'new', and it marks the word at the same time."

> "I change the array in place and restore the letter after the inner loop. If I forgot that, the next position would start from a wrong word."

> "I test for `endWord` when a word leaves the queue. Then the count is the number of the round."

### Testing out loud

**Normal case, Example 1:** the rounds are hit; hot; dot, lot; dog, log; cog. `cog` leaves the queue with `words = 5`. Correct.

**`endWord` missing, Example 2:** the first test returns 0. Correct.

**One step, hit → hot:** `hit` produces `hot`, which is removed from the set and appended. In round 2 it is `endWord`. Returns 2. Correct.

**One letter, a → c:** `beginWord` is in the list and is removed from the set first. Then `a` produces b and c. Round 2 takes b, which finds nothing, and then c. Returns 2. Correct.

**Not reachable, hot → dog with `["hot", "dog"]`:** `hot` produces no word of the set. The queue is empty, and the method returns 0. With `dot` in the list as well, it returns 3. Correct.

**`beginWord` in the list, aa → bb:** `aa` is removed first, so it is not visited twice. Rounds: aa; ab; bb. Returns 3. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Words or steps? Is the end in the list? |
| Draw the graph | 4 min | Words as points, BFS because every step costs 1 |
| Neighbours | 6 min | All pairs, patterns, 26 letters: compare the counts |
| Code | 10 min | Approach 3 |
| Trace | 5 min | Example 1, then a case with 0 |
| Two-sided search | 8 min | Idea, the counting rule |
| Follow-ups | 8 min | Return the words, all shortest sequences |

**Where the time should go:** the comparison of the neighbour methods. The BFS is standard, so say it quickly.

**If you get stuck:**

1. Draw the words of Example 1 with lines. The graph appears by itself.
2. If you cannot find fast neighbours, write the comparison of all pairs. It fits the limits, and the rest of the program stays the same later.
3. If the result is one too small, you count steps instead of words.
4. If the program does not end, check that a word is marked when it is appended.

## 9. Interviewer challenges

### About the search

#### Why not a depth-first search with backtracking?

**What they are testing:** whether you choose the search by the question.

**How to reason:** a depth-first search finds some sequence. To know that it is the shortest, it has to try all.

**What I say:** "In Example 1, a depth-first search that tries the words in list order finds hit, hot, dot, dog, log, cog first. That's six words, but five are enough. To be sure, it has to look at every sequence without repeats, and their number can grow exponentially."

**Nuance:** marking words as visited for good makes the depth-first search fast, but then it is wrong: a word may be reached on a detour first.

#### Why do you remove a word when you append it, and not when you take it out?

**What they are testing:** a detail that decides about time and memory.

**How to reason:** between appending and taking out, other words of the same round can reach the word again.

**What I say:** "If I mark it later, `cog` would be appended by `dog` and by `log`. With many words, the same word is in the queue many times, and each copy produces its candidates again. The answer stays right, but the work grows."

**Nuance:** never marking at all is worse. For `hit` → `cog` with the list `["hot", "cog"]`, `hot` produces itself again and again. I stopped the program after some seconds.

### About the choice of neighbours

#### Your 26-letter method makes up to 260 lookups per word. When is comparing with the list better?

**What they are testing:** whether you see that the answer depends on the numbers.

**How to reason:** compare 26 · L with N.

**What I say:** "If the list has fewer words than 26 times the length, comparing is less work. For 50 words of length 10, that's at most 50 comparisons against 260 lookups. For 5000 words it's the other way around."

**Nuance:** a comparison stops at the second difference, while a lookup always builds and hashes the whole text. So the real break-even point is higher than N = 26 · L. You would have to measure it.

#### In the two-sided search, both sides share one set of unused words. Can that hide a sequence?

**What they are testing:** whether you can defend this shortcut.

**How to reason:** when could one side need a word that the other side has already taken?

**What I say:** "If a word was taken by the other side, then reaching it means that the sides touch. If the word is in the newest round of the other side, I check that before I look at the set. It can't be in an older round: then the sides would have touched in an earlier step."

**Nuance:** the test `other.contains(next)` must therefore come before `unused.remove(next)`.

## 10. Follow-up questions the interviewer might ask

**"Return the words of one shortest sequence."**
Store for each word from which word it was reached, in a map. Go back from `endWord` at the end. The same time, O(N) more references.

**"Return all shortest sequences."**
In the BFS, store for each word all predecessors from the round before, not only the first. Remove words from the set only after the whole round. Then go back from `endWord` with a depth-first search. The BFS costs the same as before. The output can be exponentially large, so the total time depends on its size.

**"You get many pairs of words for the same list."**
Build the pattern groups once: O(N · L²). Each question is then a BFS over ready neighbours, O(N · L) group entries. If all questions have the same start, one BFS answers all.

**"Letters may also be inserted or deleted."**
More kinds of neighbours: L deletions and 26 · (L + 1) insertions. The search stays the same, and the candidates per word grow to about 52 · L + 26. O(N · 52 · L²) expected.

**"Changing a letter costs different amounts."**
The steps no longer have equal cost, so BFS is wrong. Use Dijkstra's algorithm on the same graph, with the same candidates. The heap adds a factor of about log N to the time for each neighbour that is found.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Returning the number of steps.** The answer counts words.
- **Expecting `beginWord` in the list.** It may be missing, and then a program that builds the graph from the list alone never finds the start.
- **Counting different letters.** hit and cog differ in three letters, but four steps are needed, because not every word is allowed.
- **Building the whole graph by comparing all pairs first** and only then searching. That does all comparisons, even if the answer is next to the start.

### Implementation mistakes

Every output below comes from running the mistake on Example 1, unless it says otherwise.

> [!MISTAKE] Not restoring the letter
> Without `letters[i] = original`, the first position keeps its last letter `z`. All later candidates are wrong, and the program returns `0`.

> [!MISTAKE] Counting words instead of rounds
> If the count grows with every word that leaves the queue, the result is `7`: the number of visited words.

- **Starting the count at 0:** returns `4`.
- **Forgetting the test for `endWord` in the two-sided search:** Example 2 returns `5` instead of `0`, because `endWord` is the start of the second search although it is not allowed.
- **Starting the two-sided count at 1:** returns `4`.
- **Never marking words:** the program does not end when `endWord` cannot be reached and some other word can.

## 12. Pattern recognition

**The pattern:** shortest path in an implicit graph. The nodes are given, or can be produced. The edges follow from a rule. The main work is to list the neighbours quickly.

**Signals in the problem statement:**

- "Shortest transformation sequence", "fewest changes", each change counts the same.
- A list of allowed or forbidden states.
- A small alphabet: producing candidates is cheaper than comparing.

**Related problems in this list:**

- [[nc-open-the-lock|Open the Lock]]: four digits instead of letters, and a list of forbidden states.
- [[cses-swap-game|Swap Game]]: states are grids, and the two-sided search pays off as well.
- [[cses-message-route|Message Route]]: the same search on a graph that is given.
- [[nc-word-search-ii|Word Search II]]: also many words, but there the common beginnings matter, not the shortest way.

**Takeaway:** when you look for neighbours, ask both ways: "Which of the known items fit?" and "Which items could exist at all?" Use the shorter list.

## 13. 60-second revision card

**Key insight:** words are nodes, one changed letter is an edge, so the shortest sequence is a BFS. Find neighbours by trying 26 letters at each position and looking them up.

**Invariant:** in round `words`, the queue holds exactly the words whose shortest sequence has `words` words.

**Complexity:** O(N · 26 · L²) expected time, O(N · L) memory.

**Code skeleton:**

```java title="BFS with 26 candidates per position" fragment="public int ladderLength(String beginWord, String endWord, List<String> wordList)"
Set<String> unused = new HashSet<>(wordList);
unused.remove(beginWord);
Queue<String> queue = new ArrayDeque<>(List.of(beginWord));
for (int words = 1; !queue.isEmpty(); words++) {
    for (int left = queue.size(); left > 0; left--) {
        String word = queue.poll();
        if (word.equals(endWord)) return words;
        char[] letters = word.toCharArray();
        for (int i = 0; i < letters.length; i++) {
            char original = letters[i];
            for (char c = 'a'; c <= 'z'; c++) {
                letters[i] = c;
                String next = new String(letters);
                if (unused.remove(next)) queue.add(next);
            }
            letters[i] = original;
        }
    }
}
return 0;
```

**Main traps:**

- Count words, not steps.
- `endWord` must be in the list.
- Restore the letter after each position.
- Mark a word when you append it.

**What to say in one breath:** "Every word is a node, and words that differ in one letter are neighbours. I search in rounds from the first word. For each word I try 26 letters at each position and remove hits from a hash set, so each word is used once. The round in which the last word comes out is the answer. For big lists I'd search from both ends and always extend the smaller side."
