---
problemId: nc-design-add-search-words
title: Design Add/Search Words
source: neetcode
sourceUrl: https://leetcode.com/problems/design-add-and-search-words-data-structure/
difficulty: medium
patterns: [trie]
relatedLessons: [a12-trie, a6-dfs, a1-recursion, a2-hashing, a1-custom-classes]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Write a class `WordDictionary` with two methods.

- `addWord(word)` stores a word of lowercase letters.
- `search(word)` returns `true` if a stored word matches. The text you search for may contain dots. A dot stands for exactly one letter, any letter.

To keep the two apart, this page calls the argument of `search` the **pattern**.

**Example**

| Call | Returns | Why |
|---|---|---|
| `addWord("bad")`, `addWord("dad")`, `addWord("mad")` | | |
| `search("pad")` | `false` | no stored word is `pad` |
| `search("bad")` | `true` | stored |
| `search(".ad")` | `true` | the dot can be `b`, `d` or `m` |
| `search("b..")` | `true` | `bad`: the dots are `a` and `d` |

The whole word has to match. `search("ba")` would be `false`, and so would `search("b.")`.

**What the problem statement guarantees**

- Words and patterns have between 1 and 25 characters.
- Words contain only lowercase letters. Patterns contain lowercase letters and dots.
- A pattern contains **at most 2 dots**.
- There are at most 10^4 calls to the two methods in total.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rest of the page stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Store `bad`, `dad` and `day` on paper. Search for `.ay` by hand, and write down each letter you compare.
3. Watch what you do after the first word turns out to be wrong.
4. Write the code, and test a pattern that is only the beginning of a stored word.

> [!HINT] Hint 1: a small nudge
> Without dots, this is an exact search, and you know fast ways to do that. A dot leaves a few possibilities open. Which letters are worth trying at that position?

> [!HINT] Hint 2: the kind of tool you need
> Store the words in a tree of letters, where words with the same beginning share a path. At a dot, only the letters that really occur at this place of the tree are worth trying.

> [!HINT] Hint 3: almost the whole plan
> Write a recursive helper that gets a node and a position in the pattern. For a letter, go to that one child. For a dot, try every existing child, and stop at the first one that leads to success. When the pattern is used up, the answer is whether a word ends at this node.

**Check yourself before revealing the walkthrough**

- [ ] With `bad`, `dad`, `day` stored, `search(".ay")` is `true`, although the first letter tried leads nowhere
- [ ] `search("da")` is `false`, because no stored word has only these two letters
- [ ] A search before any `addWord` returns `false`
- [ ] I can say how much a dot can cost at most

## 3. Interview script: understand the problem (≈3 min)

**Me:** A dot stands for exactly one letter? Not for none, and not for several?

**Interviewer:** Exactly one.

**Me:** So a pattern only matches words of its own length. And can a stored word contain a dot?

**Interviewer:** No, only patterns can.

**Me:** How many dots can there be in a pattern?

**Interviewer:** At most two. Why do you ask?

**Me:** Because every dot opens up to 26 possibilities. Two dots are 676 combinations, which is harmless. With 25 dots I'd have to be more careful about what I try. Do I return the words that match?

**Interviewer:** Only `true` or `false`.

**Me:** Then I can stop at the first match. Let me do one by hand. Stored: `bad`, `dad`, `day`. Pattern `.ay`. I start with `b`. Then `a` fits, then I need `y`, but `bad` has a `d`. That does not mean the answer is `false`. It means that `b` was the wrong choice for the dot. I go back to the dot and take `d`. Then `a`, then `y`. `day` matches, so `true`.

**Interviewer:** Good. That going back is what I want to see in your code.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 10^4 calls | If half of them add and half of them search, there are 5000 words and 5000 patterns: 2.5 · 10^7 pairs. |
| Length 1 to 25 | A recursion with one call per character is at most 25 steps deep, plus the call at the end. |
| At most 2 dots | At most 26² = 676 ways to fill them with letters. |
| Lowercase letters | An array with 26 entries can hold the next letters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A dot is exactly one letter | Pattern and word have the same length. |
| Only `true` or `false` is wanted | Stop at the first match. |
| The whole word must match | When the pattern ends, I must check that a word ends there, too. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Adding the same word again changes nothing | The statement does not mention it. With a mark per word, it costs nothing to support. |
| Adds and searches come in any order | I cannot collect all words first and prepare them once. |

### Edge cases I will keep in mind

- A search before anything was added.
- A pattern of dots only: `.` and `..`.
- A pattern that is shorter than a stored word but fits its beginning.
- A pattern that is longer than every stored word.
- The same word added twice.
- One stored word is the beginning of another one: `ba` and `bad`.
- Dots at both ends of a pattern with 25 characters.

## 4. Think out loud: from first idea to best solution

> "First I compare the pattern with every word. Grouping by length throws out words that cannot match. Then I turn it around: I ask a hash set for every way to fill the dots. That is independent of the number of words, but it tries letters that no word has. A tree of letters shows me which ones exist."

In this section, **N** is the number of stored words, **L** the length of the pattern, and **d** the number of dots in it.

All dry runs use the words `bad`, `dad`, `day` and the patterns `.ay`, `da`, `..x`, `b.d`.

### Approach 1: Compare with every word (slow)

#### What I say out loud

> "I keep a list. For a search I go through the words, and compare each one with the pattern: the lengths must be equal, and at each position there is a dot or the same letter. Easy to get right."

#### Intuition

A pattern and a word can be compared directly, character by character. A dot fits everything.

#### Algorithm

1. `addWord`: append to the list.
2. `search`: for each stored word, check the length, then each position. A character of the pattern fits if it is a dot or equal to the letter of the word.
3. Return `true` at the first word that fits, otherwise `false`.

#### Why it is correct

The comparison is the definition of a match. Every stored word is checked before the method returns `false`.

#### Dry run

| Pattern | Words and positions compared | Comparisons | Returns |
|---|---|---|---|
| `.ay` | bad: fits, fits, d ≠ y. dad: fits, fits, d ≠ y. day: fits, fits, fits | 9 | `true` |
| `da` | no word has length 2 | 0 | `false` |
| `..x` | each word fails at its third letter | 9 | `false` |
| `b.d` | bad: all three fit | 3 | `true` |

For `.ay`, the letter `a` in the middle is compared three times, once per word.

#### Java code

```java title="Approach 1: compare with every word"
import java.util.ArrayList;
import java.util.List;

class WordDictionary {
    private final List<String> words = new ArrayList<>();

    public WordDictionary() {
    }

    public void addWord(String word) {
        words.add(word);
    }

    public boolean search(String word) {
        for (String stored : words) {
            if (matches(stored, word)) {
                return true;
            }
        }
        return false;
    }

    /** Same length, and at every position a dot or the same letter. */
    private static boolean matches(String stored, String pattern) {
        if (stored.length() != pattern.length()) {
            return false;
        }
        for (int i = 0; i < pattern.length(); i++) {
            char ch = pattern.charAt(i);
            if (ch != '.' && ch != stored.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

`addWord` is **O(1)** amortized. `search` is **O(N · L)** in the worst case. With 5000 words and 5000 patterns of 25 characters, there are at most 5000 · 5000 · 25 = 6.25 · 10^8 comparisons. That is several seconds by the rough guide of 10^8 simple steps per second. Often it is much less, since a comparison ends at the first difference.

#### Space complexity

**O(N)** references to the given words.

#### The bridge to the next approach

> "`da` cost nothing, because the length ruled out every word. I still had to look at each word to see that. If I sort the words into groups by length when they are added, I never touch the others."

### Approach 2: Group the words by length (slow if all have the same length)

#### What I say out loud

> "A map from length to the list of words with this length. The search looks at one list only. That's a cheap improvement. It does nothing if all words are equally long, so the worst case stays."

#### Intuition

The length is known before the comparison starts, and it is a property that a dot cannot change. So it can serve as a key.

#### Algorithm

1. `addWord`: append the word to the list for its length. Create the list if it is missing.
2. `search`: take the list for the length of the pattern. If there is none, return `false`. Compare each word in it as before.

#### Why it is correct

A dot is exactly one letter, so a matching word has the length of the pattern. All such words are in this one list.

#### Dry run

After three adds, the map is `{3: [bad, dad, day]}`.

| Pattern | List | Comparisons | Returns |
|---|---|---|---|
| `.ay` | for 3 | 9 | `true` |
| `da` | for 2: missing | 0 | `false` |
| `..x` | for 3 | 9 | `false` |
| `b.d` | for 3 | 3 | `true` |

The counts are the same as before, because all three words have length 3. That is the weak case.

#### Java code

```java title="Approach 2: words grouped by length"
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class WordDictionary {
    private final Map<Integer, List<String>> byLength = new HashMap<>();

    public WordDictionary() {
    }

    public void addWord(String word) {
        byLength.computeIfAbsent(word.length(), length -> new ArrayList<>()).add(word);
    }

    public boolean search(String word) {
        for (String stored : byLength.getOrDefault(word.length(), List.of())) {
            if (matches(stored, word)) {
                return true;
            }
        }
        return false;
    }

    /** Both have the same length here. */
    private static boolean matches(String stored, String pattern) {
        for (int i = 0; i < pattern.length(); i++) {
            char ch = pattern.charAt(i);
            if (ch != '.' && ch != stored.charAt(i)) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

`addWord` is O(1) on average. `search` is **O(M · L)**, where M is the number of words with length L. In the worst case M = N.

#### Space complexity

**O(N)** references, plus at most 25 lists.

#### The bridge to the next approach

> "The time still grows with the number of words. A hash set would answer an exact question without looking at the other words, but it cannot handle a dot. There are at most two dots, though. Each one stands for one of 26 letters. So I can ask 26 or 676 exact questions."

### Approach 3: Fill the dots with letters, ask a hash set

#### What I say out loud

> "I store the words in a hash set. For the search I replace the first dot by `a`, then by `b`, and so on. For each letter I do the same with the second dot. When no dot is left, it's a normal lookup. That's at most 676 lookups, no matter how many words there are. It depends on the promise of two dots."

#### Intuition

A pattern with d dots is a short way to write 26^d words. This rung writes them out.

Filling position after position, and going back to try the next letter, is **[[a1-recursion|recursion]]**: the helper fills the next dot and leaves the rest to a call of itself.

```text
fillDots("..x", 0)              dot at 0
  a: fillDots("a.x", 1)         dot at 1
       aax  no                  no dot left: ask the set
       abx  no
       ...
       azx  no                  all 26 failed: write the dot back
  b: fillDots("b.x", 1)         works only because of this dot
       bax  no
       ...
```

Notice the line where the dot is written back. This is the undo step of the search.

#### Algorithm

`fillDots(pattern, from)`:

1. Find the next dot, starting at `from`.
2. If there is none, look the text up in the set and return the result.
3. Otherwise try `a` to `z` in its place, and call `fillDots` for the rest. Return `true` at the first success.
4. If no letter worked, write the dot back and return `false`.

#### Why it is correct

A stored word matches the pattern exactly if the pattern becomes this word when its dots are replaced by the right letters. The method tries all replacements, so it cannot miss one. And each lookup only finds stored words.

Step 4 is needed for two dots. After the first letter for dot 1 has failed, dot 2 must be a dot again, or it would not be tried with other letters.

#### Dry run

| Pattern | Lookups | Number | Returns |
|---|---|---|---|
| `.ay` | aay, bay, cay, day | 4 | `true` |
| `da` | da | 1 | `false` |
| `..x` | aax, abx, …, azx, bax, …, zzx | 676 | `false` |
| `b.d` | bad | 1 | `true` |

Look at `..x`. The words begin with `b` or `d` and none has an `x`, but the method asks for `aax`, `abx` and all the others.

#### Java code

```java title="Approach 3: fill the dots with letters, ask a hash set"
import java.util.HashSet;
import java.util.Set;

class WordDictionary {
    private final Set<String> words = new HashSet<>();

    public WordDictionary() {
    }

    public void addWord(String word) {
        words.add(word);
    }

    public boolean search(String word) {
        return fillDots(word.toCharArray(), 0);
    }

    /** Is there a word that fits, if the dots before position from are already letters? */
    private boolean fillDots(char[] pattern, int from) {
        int dot = from;
        while (dot < pattern.length && pattern[dot] != '.') {
            dot++;
        }
        if (dot == pattern.length) {
            return words.contains(new String(pattern));   // no dot left: an exact lookup
        }
        for (char letter = 'a'; letter <= 'z'; letter++) {
            pattern[dot] = letter;
            if (fillDots(pattern, dot + 1)) {
                return true;
            }
        }
        pattern[dot] = '.';                      // the caller must see the dot again
        return false;
    }
}
```

#### Time complexity

`addWord` is O(L) expected, for the hash code. `search` is **O(26^d · L)** expected: up to 26^d lookups, each building a text and its hash code. With d ≤ 2 that is at most 676 lookups of 25 letters, about 17,000 steps. For 5000 searches it is about 8.5 · 10^7 in total, which is fine.

If the statement allowed more dots, it would not be fine: five dots are already 26^5 ≈ 1.2 · 10^7 lookups for one search.

#### Space complexity

**O(N)** entries. The search needs O(L) for its copy of the pattern, and a recursion of depth d + 1.

#### The bridge to the next approach

> "This tries `a` as the first letter, although no word begins with `a`. The set can't tell me that. It only knows whole words. I'd like to ask after every letter: is there any word that goes on like this? For that I need the beginnings of the words, not only the words. If I store the words as a tree of letters, a node lists exactly the letters that can follow."

### Approach 4: A trie, with a depth-first search at the dots (recommended)

#### What I say out loud

> "I store the words in a trie. Every node stands for a beginning of a word, and it has a flag for 'a word ends here'. The search gets a node and a position in the pattern. A letter leads to one child, or to a dead end. A dot tries every child that exists. If one of them succeeds, I'm done. If all of them fail, this call fails, and the call above tries its next child."

#### Intuition

A **[[a12-trie|trie]]** is a tree with a letter on every edge. The way from the root to a node spells a beginning of a word. [[nc-implement-trie|Implement Trie]] builds it step by step. Here is the one for `bad`, `dad`, `day`. A double border marks the end of a word.

```mermaid title="The trie for bad, dad, day"
flowchart TD
    R(("root")) -->|b| B["b"]
    R -->|d| D["d"]
    B -->|a| BA["ba"]
    BA -->|d| BAD[["bad"]]
    D -->|a| DA["da"]
    DA -->|d| DAD[["dad"]]
    DA -->|y| DAY[["day"]]
```

The search for `.ay` in this tree. The arrows are calls:

```mermaid title="Calls of matches for the pattern .ay"
flowchart TD
    S["root, i = 0: dot, try every child"] -->|"first child b"| B["node b, i = 1: needs a"]
    S -->|"next child d"| D["node d, i = 1: needs a"]
    B --> BA["node ba, i = 2: needs y"]
    BA --> X["no edge y: false"]
    D --> DA["node da, i = 2: needs y"]
    DA --> DAY["node day, i = 3: end of pattern, a word ends here: true"]
```

Notice two things. Only `b` and `d` are tried for the dot, not 26 letters. And the dead end below `b` does not end the search: the call at the root goes on with its next child.

Going down one way as far as possible, and then back to the last choice, is a **[[a6-dfs|depth-first search]]**.

There is nothing to undo here. The calls receive the node and the position as parameters, and going back means returning. Nothing in the tree is changed.

#### Algorithm

1. `addWord`: walk down from the root, create missing nodes, set `isEnd` at the last one.
2. `search`: return `matches(root, pattern, 0)`.
3. `matches(node, pattern, i)`:
   - If i is the length of the pattern, return `node.isEnd`.
   - If the character is a letter: if that child is missing, return `false`. Otherwise return the result for the child and i + 1.
   - If it is a dot: for every child that exists, call `matches(child, pattern, i + 1)`. Return `true` at the first `true`. After all children, return `false`.

#### Why it is correct

The promise of `matches(node, pattern, i)`: it returns `true` exactly if some stored word below this node (or ending at it) continues with letters that fit `pattern[i..]` and ends exactly there.

- At the end of the pattern, the only possible word is the one that ends at this node. That is `isEnd`.
- A letter allows only one next step. If the edge is missing, no stored word goes on like this.
- A dot allows each next letter. A letter without an edge belongs to no stored word, so leaving it out loses nothing. All others are tried.

If the calls for the children keep their promise, so does this one. Each call moves one position on, so the recursion ends.

**The 25-second version to say to the interviewer:**

> "A call means: can the rest of the pattern be read from this node down to the end of a word? A letter gives one way to go on, a dot gives as many ways as there are children, and one success is enough. Letters without a child cannot belong to a stored word, so I skip nothing that matters. At the end of the pattern I return the flag, because arriving at a node only means that some word begins like this."

#### Dry run

| Pattern | Call: node, i | What happens |
|---|---|---|
| `.ay` | root, 0 | dot: first child is b |
| | b, 1 | letter a: edge exists |
| | ba, 2 | letter y: no edge, return `false` |
| | d, 1 | back at the dot, next child d. Letter a: edge exists |
| | da, 2 | letter y: edge exists |
| | day, 3 | end of the pattern, `isEnd` is set: `true` |
| `da` | root, 0 | letter d |
| | d, 1 | letter a |
| | da, 2 | end of the pattern, `isEnd` is not set: `false` |
| `..x` | root, 0 | dot: child b |
| | b, 1 | dot: child ba |
| | ba, 2 | letter x: no edge, `false` |
| | d, 1 | next child of the root. Dot: child da |
| | da, 2 | letter x: no edge, `false`. No child is left: `false` |

`.ay` takes 6 calls, `da` 3 and `..x` 5. The hash set needed 676 lookups for `..x`. `b.d` takes 4 calls: root, b, ba, bad.

#### Java code

```java title="Approach 4: trie with a depth-first search at the dots (recommended)"
class WordDictionary {
    private static class Node {
        final Node[] next = new Node[26];        // next[0] is the edge for 'a'; null means no edge
        boolean isEnd;                           // true if an added word ends at this node
    }

    private final Node root = new Node();

    public WordDictionary() {
    }

    public void addWord(String word) {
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

    public boolean search(String word) {
        return matches(root, word, 0);
    }

    /** Can pattern[i..] be read from node downwards, ending exactly at the end of a word? */
    private static boolean matches(Node node, String pattern, int i) {
        if (i == pattern.length()) {
            return node.isEnd;
        }
        char ch = pattern.charAt(i);
        if (ch != '.') {
            Node child = node.next[ch - 'a'];
            return child != null && matches(child, pattern, i + 1);
        }
        for (Node child : node.next) {           // a dot: every existing edge is allowed
            if (child != null && matches(child, pattern, i + 1)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

`addWord` is **O(L)**: one step per letter.

`search` without dots is O(L), one call per character. With dots, each dot can branch into 26 children. After d dots there are at most 26^d ways, and each goes on alone. So the worst case is **O(26^d · L)**. For d = 2, the most expensive place for the dots is the front: at most 1 + 26 + 676 · 24 = 16,251 calls for 25 characters. In a test with 5000 words that all go on for 20 more letters after the two dots, one failing search took 14,223 calls. For 5000 searches that makes about 7 · 10^7 calls, below a second by the rough guide.

There is a second limit. Every node belongs to one depth, so it is visited at most once in one search. The number of calls is never larger than the number of nodes in the tree.

I should be honest here: for two dots, this worst case is about the same as the one of Approach 3. The gain is in the normal case, where most letters have no child, and in the second limit, which holds for any number of dots.

#### Space complexity

**O(T)** nodes, where T is the total length of all added words, each with 26 references. With 10^4 words of 25 letters, that is at most 250,001 nodes. The search uses a recursion of at most L + 1 = 26 calls, so **O(L)**. That is far from any stack problem.

## 5. Comparison table

N = stored words, M = stored words with the length of the pattern, L = length of the text, d = number of dots, T = total length of all added words.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with every word | add O(1), search O(N · L) | same (add amortized) | O(N) references |
| 2. Group by length | add O(1), search O(M · L) | search O(N · L) | O(N) references |
| 3. Fill the dots, hash set | add O(L), search O(26^d · L) | more if many hash codes collide | O(N) entries, O(L) per search |
| 4. Trie with depth-first search | add O(L), search O(L) without dots | search O(min(26^d · L, T)) | O(T) nodes, O(L) recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with every word | Shortest code, any number of dots | Time grows with the number of words | Few words, or as a reference for tests |
| 2. Group by length | One more line, often much faster | No help if lengths are equal | A quick improvement of Approach 1 |
| 3. Fill the dots, hash set | No tree to write | Depends on at most 2 dots; tries letters that never occur | If the limit on dots is safe |
| 4. Trie with depth-first search | Tries only letters that exist; safe for many dots | 26 references per node | The recommended answer |

## 6. Which solution to give, and when to stop optimizing

Give Approach 4. Mention Approach 1 in one sentence as the baseline. It is worth mentioning Approach 3 as well, since it shows that you noticed the limit on the dots. Then say what the tree does better: it does not try letters that no word has, and it does not break down when the limit on the dots is lifted.

Is it optimal? For a pattern without dots, yes: every character has to be read in the worst case. For patterns with dots, there are structures that trade memory for time. One example is in section 10. Under these limits, nobody will ask you to build them.

Stop when the depth-first search is written and tested. Do not add the grouping by length to the trie. It would save little, and it makes the code longer.

## 7. Interview script: code it and test it

### What I say while coding

> "The node class is the usual one: 26 children and `isEnd`. `addWord` is the normal insert into a trie."

> "`search` only starts the helper at the root with position 0. The helper needs the node, because I can be in the middle of the tree, and the position in the pattern."

> "The first line is the end of the pattern. There I return `isEnd`, not `true`."

> "For a letter there is one child. If it's `null`, the answer is `false`. Otherwise I return what the child says."

> "For a dot I loop over the children. Here I must not return the result directly. I return only if it's `true`. If it's `false`, the loop goes on. The `return false` stands after the loop."

### Testing out loud

**Normal case:** `bad`, `dad`, `day` and the pattern `.ay`. First `b`, dead end at `ba`. Then `d`, `da`, `day`. `true`.

**The official example:** `bad`, `dad`, `mad`. `pad`: the root has no edge `p`, `false` after 1 call. `bad`: 4 calls, `true`. `.ad`: the first child `b` already works, `true` after 4 calls. `b..`: `true` after 4 calls.

**Nothing added:** `a`: the root has no child, `false`. `.`: the loop finds no child and `false` is returned after it.

**Dots only:** store `a`. `.` gives `true`. `..` arrives at the node `a`, which has no children: `false`. After `ab` is added, `..` gives `true`.

**Shorter than a word:** `bad` stored. `ba` and `b.` arrive at the node `ba`, which is not the end of a word. `false`.

**Longer than every word:** `bad.` arrives at the node `bad` with one character left. It has no children, so `false`.

**The same word twice:** `bad` added two times. The second time changes nothing. `ba.` is `true`.

**A word and its beginning:** `bad` and `ba` stored. `b.` is `true`, because the node `ba` now has the mark, and `b..` is `true` as well.

**25 characters with dots at both ends:** the first dot has one child, then 23 letters, then the last dot. `true`, with 26 calls.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One dot is one letter, whole word, number of dots |
| Baseline | 2 min | Compare with every word, state the cost |
| Hash set with filled dots | 3 min | Idea and cost only, no code |
| Trie and search on paper | 6 min | Draw three words, walk through a failing branch |
| Code | 10 min | Node, `addWord`, `matches` |
| Trace | 5 min | `.ay` with the wrong branch, `da` with the flag |
| Complexity | 5 min | 26^d and the number of nodes |
| Follow-ups | the rest, about 11 min | Many dots, a star, memory |

**Where the time should go:** the loop at the dot. It is three lines, and most mistakes are there.

**If you get stuck:**

1. Write the trie part first. It is known, and it gives you something to extend.
2. Then write a search without dots, as a recursion. Only after that add the case for the dot.
3. Say the helper's question in one sentence: "Can the rest of the pattern be read from this node?" The three cases follow from it.
4. If the result is wrong, trace a pattern whose first branch fails.

## 9. Interviewer challenges

### About correctness

#### What if you write `return matches(child, pattern, i + 1)` inside the loop?

**What they are testing:** whether you see the difference between one failed branch and a failed search.

**How to reason:** take words where the first child is the wrong one.

**What I say:** "Then only the first existing child is tried. With `bad`, `dad`, `day` and `.ay`, it goes to `b`, finds no `y`, and returns `false`. The right answer is `true`, below `d`. A `true` may be passed on at once, because one match is enough. A `false` only says that this child was wrong."

**Nuance:** I ran this version. The official example still passes, because `.ad` already succeeds with the first child. So a test needs a first branch that fails.

#### Why is `isEnd` needed when the lengths have to match anyway?

**What they are testing:** whether you connect the end of the pattern with the end of a word.

**How to reason:** where are you when the pattern is used up?

**What I say:** "At a node whose depth is the length of the pattern. The node tells me that some word begins like this. The word may be longer. With `dad` stored, `da` arrives at such a node, and the answer is still `false`."

**Nuance:** if you kept one trie per word length, the flag would not be needed, because every path of full depth would be a word. That is more structure to save one `boolean`.

### About complexity

#### What if the pattern may contain any number of dots?

**What they are testing:** whether 26^d is the whole truth.

**How to reason:** the search only goes to nodes that exist, and to each of them at most once.

**What I say:** "The formula 26^d becomes huge, but the search can't visit more nodes than the tree has. For the pattern, a node at depth i is only ever asked for position i. So the worst case is the whole tree down to the length of the pattern, at most one node per stored letter. That's like comparing with every word, and not worse."

**Nuance:** I measured 5000 words of 25 letters in a tree with 20,575 nodes. A pattern of 24 dots and a last letter that no word has took 15,575 calls. The hash set version would need 26^24 lookups for it.

#### Could the recursion overflow the stack?

**What they are testing:** whether you check depth, not only time.

**How to reason:** one call per character of the pattern.

**What I say:** "No. Each call moves one position on, so there are at most 26 calls on the stack for 25 characters. The dots make the search wider, not deeper."

**Nuance:** with patterns of tens of thousands of characters, I would handle letters in a loop and only recurse at dots, or keep my own stack of nodes and positions.

## 10. Follow-up questions the interviewer might ask

**"There are far more searches than words. Can a search be a single lookup?"**
Yes, at the price of memory. When a word is added, store every pattern with at most two dots that matches it. A word of 25 letters has 1 + 25 + 300 = 326 of them. Then a search is one lookup in a hash set, O(L) expected. For 10^4 words that is up to 3.26 million texts, so only do this if adds are rare.

**"Return all matching words, not only `true`."**
Do not stop at the first success, and collect the words at the end nodes. Store the word in its end node, so it does not have to be rebuilt. The time is the number of visited nodes plus the size of the output.

**"Also support a star, which stands for any number of letters."**
At a star there are two choices: skip the star and stay at this node, or go to any child and keep the star. Now a node can be asked for several positions, so remember visited pairs of node and position. At most O(T · L) pairs.

**"Remove a word."**
Clear its flag. To free memory, count in every node how many words pass through it, and cut off children whose count becomes 0. O(L).

**"Find words that differ from a given word in at most one letter."**
The same search with one more parameter, the number of changes that are left. At each position go to the right child without a cost, and to every other child with one change. For a word of length L there are about 25 · L places where the way can branch off.

## 11. Common mistakes: reasoning and implementation

Every result below comes from running the mistake.

### Reasoning mistakes

- **Treating the dot as "no letter or any letter".** It is exactly one letter. `b.` does not match `b`.
- **Taking 26^d as the cost without looking at the tree.** Missing children are not visited, and no node is visited twice in one search.
- **Building on "at most 2 dots" without saying it.** Approach 3 is correct for any number, but it is only fast because of this limit.

### Implementation mistakes

> [!MISTAKE] Returning the result of the first child
> `if (child != null) return matches(child, pattern, i + 1);` in the loop. With `bad`, `dad`, `day`, the pattern `.ay` gives `false` instead of `true`.

> [!MISTAKE] Returning `true` at the end of the pattern
> With the same words, `da` gives `true`. It is only the beginning of `dad` and `day`.

- **In Approach 3, not writing the dot back.** With only `cab` stored, `..b` gives `false`. After the first letter `a`, the second position keeps the letter `z`, and the later attempts `bzb`, `czb` and so on never try another second letter.
- **Using the dot as an index.** `'.' - 'a'` is −51, so `next['.' - 'a']` throws an `ArrayIndexOutOfBoundsException`. Check for the dot first.
- **Not checking children for `null` in the loop.** The next call reads a field of `null` and throws a `NullPointerException`. You can also check it once at the beginning of the helper, as the code in section 13 does.

## 12. Pattern recognition

**The pattern:** a trie with a depth-first search. The tree limits the choices to beginnings that exist.

**Signals in the problem statement:**

- Many stored words, and a search text with open places.
- The words are fixed letter by letter from the left, so a wrong beginning can be dropped early.
- "Is there any match?" and not "how many": one success ends the search.

**Related problems in this list:**

- [[nc-implement-trie|Implement Trie]]: the same tree without dots. Start there if the structure is new.
- [[nc-word-search-ii|Word Search II]]: here a board decides which letters can come next, and not a pattern.
- [[nc-word-search|Word Search]]: a depth-first search where something does have to be undone.
- [[nc-extra-characters-in-a-string|Extra Characters in a String]]: a trie that is asked from every position of a text.
- [[nc-word-ladder|Word Ladder]]: words that differ in one letter, found with patterns that have one open place.

**Takeaway:** an unknown letter is a choice. Let the stored words tell you which choices exist, and treat a failed choice as a reason to try the next one.

## 13. 60-second revision card

**Key insight:** in a trie, a letter means "go to this child" and a dot means "try every existing child". One success is enough.

**Invariant:** `matches(node, i)` is `true` exactly if the rest of the pattern from i can be read from this node down to the end of a stored word.

**Complexity:** `addWord` O(L). `search` O(L) without dots, at most O(26^d · L) with d dots, and never more calls than the tree has nodes. Recursion depth L + 1.

**Code skeleton:**

```java title="Trie with wildcard search, compact"
class WordDictionary {
    private static class Node {
        final Node[] next = new Node[26];
        boolean isEnd;
    }

    private final Node root = new Node();

    public void addWord(String word) {
        Node node = root;
        for (char ch : word.toCharArray()) {
            if (node.next[ch - 'a'] == null) node.next[ch - 'a'] = new Node();
            node = node.next[ch - 'a'];
        }
        node.isEnd = true;
    }

    public boolean search(String word) {
        return matches(root, word, 0);
    }

    private static boolean matches(Node node, String p, int i) {
        if (node == null) return false;
        if (i == p.length()) return node.isEnd;                          // not "true"
        if (p.charAt(i) != '.') return matches(node.next[p.charAt(i) - 'a'], p, i + 1);
        for (Node child : node.next) {
            if (matches(child, p, i + 1)) return true;                   // stop at the first success
        }
        return false;                                                    // only after all children
    }
}
```

**Main traps:**

- At the end of the pattern, return the flag.
- In the loop, return only on success.
- Test a pattern whose first branch fails.

**What to say in one breath:** "The words go into a trie. A search walks down with a node and a position: a letter follows one edge, a dot tries all existing children and stops at the first success, and at the end of the pattern the flag decides. With two dots that is at most about 16,000 calls, and it can never be more than the nodes of the tree."
