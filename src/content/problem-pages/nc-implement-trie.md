---
problemId: nc-implement-trie
title: Implement Trie
source: neetcode
sourceUrl: https://leetcode.com/problems/implement-trie-prefix-tree/
difficulty: medium
patterns: [trie]
relatedLessons: [a12-trie, a2-hashing, a6-nary-trees, a1-custom-classes, a1-strings-stringbuilder]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

Write a class `Trie` that stores words and answers two kinds of question.

- `insert(word)` stores the word. It returns nothing.
- `search(word)` returns `true` if exactly this word was inserted before.
- `startsWith(prefix)` returns `true` if at least one inserted word begins with `prefix`.

A **prefix** is a beginning of a word. The prefixes of `ape` are `a`, `ap` and `ape` itself.

**Example**

| Call | Returns | Why |
|---|---|---|
| `insert("apple")` | | |
| `search("apple")` | `true` | it was inserted |
| `search("app")` | `false` | `apple` begins with it, but `app` itself was never inserted |
| `startsWith("app")` | `true` | `apple` begins with `app` |
| `insert("app")` | | |
| `search("app")` | `true` | now it was inserted |

The third and the fourth call get the same text and give different answers. That is the point of the problem.

**What the problem statement guarantees**

- Words and prefixes have between 1 and 2000 letters.
- They contain only lowercase English letters.
- There are at most 3 · 10^4 calls to the three methods in total.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rest of the page stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the words `apple`, `app` and `ape` below each other. Which letters did you write more than once?
3. Get a correct version first, however slow. Say what each method costs.
4. Then ask yourself which of the three methods is the slow one, and why.

> [!HINT] Hint 1: a small nudge
> `apple` and `app` share three letters. When you look for a word letter by letter, the first three steps are the same for both. Can you store these steps only once?

> [!HINT] Hint 2: the kind of tool you need
> Use a tree in which every step down stands for one letter. The way from the top to a node spells a beginning of a word. Words with the same beginning share the first part of the way.

> [!HINT] Hint 3: almost the whole plan
> A node holds 26 references to other nodes, one per letter, and one `boolean`. Insert walks down from the top, creates the nodes that are missing, and sets the `boolean` in the last node. Both questions walk down in the same way and fail when a node is missing. `startsWith` is content when the walk succeeds. `search` also looks at the `boolean`.

**Check yourself before revealing the walkthrough**

- [ ] After inserting only `apple`, `search("app")` is `false` and `startsWith("app")` is `true`
- [ ] Inserting `app` after `apple` does not lose `apple`
- [ ] Asking a question before any insert works
- [ ] I can say what each method costs, and why the number of stored words does not matter

## 3. Interview script: understand the problem (≈3 min)

**Me:** I store words, and I answer two questions: "is this exact word stored?" and "does any stored word begin like this?" Is a whole word also a prefix of itself?

**Interviewer:** Yes. If `sun` is stored, `startsWith("sun")` is `true`.

**Me:** What if the same word is inserted twice?

**Interviewer:** Then it's stored. The second insert changes nothing.

**Me:** So I need no counters. Do I have to delete words?

**Interviewer:** Not now. We may talk about it later.

**Me:** Which calls are more frequent, inserts or questions?

**Interviewer:** Assume any mix. Up to thirty thousand calls.

**Me:** Then no method may be slow. Let me try an example by hand. I insert `apple`, then `ape`. `search("ap")`: nobody inserted `ap`, so `false`. `startsWith("ap")`: both words begin with it, so `true`. `startsWith("apt")`: `apple` has a `p` in third place and `ape` has an `e`, so `false`. While I did this, I compared letter by letter, and after `a`, `p` both words were still possible. That common part is what I would like to use.

**Interviewer:** Go on.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| At most 3 · 10^4 calls | Work that grows with the number of stored words is paid on every question: up to 1.5 · 10^4 questions over 1.5 · 10^4 words. |
| Length 1 to 2000 | Words can be long. Anything quadratic in the length is about 2 million steps for one word. There is no empty word. |
| Only `a` to `z` | 26 possible letters. An array with 26 entries can replace a map. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A word counts as a prefix of itself | `startsWith` needs no extra check on the length. |
| A second insert of a word changes nothing | One `boolean` per word is enough. |
| No deletion | I never have to take nodes away. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The stored words fit in memory as a tree of letters | The statement limits the calls and the length, but not the total length of all words. Thirty thousand inserts with 2000 letters each would be 60 million letters. I come back to this under space. |
| One thread uses the object | No locks are needed. |

### Edge cases I will keep in mind

- A question before any insert.
- The asked word is only the beginning of a stored word.
- The prefix is a complete stored word.
- The asked text is longer than every stored word.
- A short word is inserted after a longer word that begins with it.
- The same word is inserted twice.
- The letters `a` and `z`, the two ends of the array.

## 4. Think out loud: from first idea to best solution

> "I start with a list and compare. Then a hash set makes the exact search fast, but it does not help with prefixes. I can force it to help by storing every prefix, and that costs too much memory for long words. The last step is to store the prefixes without repeating their letters. That gives a tree."

In this section, **N** is the number of stored words and **L** is the length of the text in the current call.

All dry runs use these eight calls:

`insert("apple")`, `search("apple")`, `search("app")`, `startsWith("app")`, `insert("app")`, `search("app")`, `insert("ape")`, `startsWith("apt")`

### Approach 1: A list of words (too slow)

#### What I say out loud

> "Insert adds to a list. Both questions go through the list, one with `equals` and one with `startsWith`. It's correct, and it's what I would test the other versions against. But each question looks at every stored word."

#### Intuition

Both questions ask "is there a stored word such that …?". Going through all words answers any question of this form.

#### Algorithm

1. `insert`: add the word at the end of the list.
2. `search`: go through the list. Return `true` at the first word that is equal.
3. `startsWith`: go through the list. Return `true` at the first word that begins with the prefix.
4. If no word fits, return `false`.

#### Why it is correct

`true` is returned only for a stored word that fits. `false` is returned only after every stored word was checked.

#### Dry run

| Call | Words looked at | Returns |
|---|---|---|
| `insert("apple")` | | |
| `search("apple")` | apple | `true` |
| `search("app")` | apple | `false` |
| `startsWith("app")` | apple | `true` |
| `insert("app")` | | |
| `search("app")` | apple, app | `true` |
| `insert("ape")` | | |
| `startsWith("apt")` | apple, app, ape | `false` |

The last call looks at everything. A `false` answer is always the expensive one here.

#### Java code

```java title="Approach 1: a list of words"
import java.util.ArrayList;
import java.util.List;

class Trie {
    private final List<String> words = new ArrayList<>();

    public Trie() {
    }

    public void insert(String word) {
        words.add(word);
    }

    public boolean search(String word) {
        for (String stored : words) {
            if (stored.equals(word)) {
                return true;
            }
        }
        return false;
    }

    public boolean startsWith(String prefix) {
        for (String stored : words) {
            if (stored.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

`insert` is **O(1)** amortized: now and then the list has to grow. Both questions are **O(N · L)** in the worst case: N words, and up to L letters compared in each. With 15,000 inserts and 15,000 questions, there are 2.25 · 10^8 pairs of a word and a question. If the comparisons end at the first letter, that is a few seconds by the rough guide of 10^8 simple steps per second. If the words share long beginnings, multiply by hundreds.

#### Space complexity

**O(N)** references. The words themselves were given to us.

#### The bridge to the next approach

> "For `search`, I compare with every word to find one equal word. Finding an equal thing quickly is what a hash set does. So I replace the list by a set and see how far that gets me."

### Approach 2: A hash set of words (`startsWith` is still too slow)

#### What I say out loud

> "With a `HashSet`, `search` is one lookup. For `startsWith` I still have to go through all words. The hash code of `apple` tells me nothing about the hash code of `app`. So one method is fixed and the other one is not."

#### Intuition

A [[a2-hashing|hash set]] computes a number from the whole word and uses it to jump to the right place. That works for equal words. Two words with the same beginning get unrelated numbers, so they lie in unrelated places. The set has no place where "all words with `ap`" are together.

#### Algorithm

1. `insert`: add the word to the set. A word twice is kept once.
2. `search`: ask the set.
3. `startsWith`: go through all words in the set.

#### Why it is correct

The set contains a word exactly if it was inserted. `startsWith` checks every stored word, as before.

#### Dry run

| Call | What happens | Returns |
|---|---|---|
| `insert("apple")` | set = {apple} | |
| `search("apple")` | one lookup | `true` |
| `search("app")` | one lookup, not in the set | `false` |
| `startsWith("app")` | looks at apple | `true` |
| `insert("app")` | set = {apple, app} | |
| `search("app")` | one lookup | `true` |
| `insert("ape")` | set = {apple, app, ape} | |
| `startsWith("apt")` | looks at all three words | `false` |

The order in which a `HashSet` hands out its words is not fixed. The answers do not depend on it.

#### Java code

```java title="Approach 2: a hash set of words"
import java.util.HashSet;
import java.util.Set;

class Trie {
    private final Set<String> words = new HashSet<>();

    public Trie() {
    }

    public void insert(String word) {
        words.add(word);
    }

    public boolean search(String word) {
        return words.contains(word);
    }

    public boolean startsWith(String prefix) {
        for (String stored : words) {            // the hash does not help here
            if (stored.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

`insert` and `search` are **O(L)** expected: the hash code reads all L letters, and the lookup is constant on average if the hash codes spread well. `startsWith` stays at **O(N · L)** in the worst case.

#### Space complexity

**O(N)** entries.

#### The bridge to the next approach

> "The set is fast when I ask for something that is stored as it is. So I could store the prefixes as well. Then `startsWith` is also a lookup."

### Approach 3: A set of all prefixes (too much memory)

#### What I say out loud

> "When I insert `ape`, I put `a`, `ap` and `ape` into a second set. Then both questions are a single lookup. The price: a word with 2000 letters has 2000 prefixes, and all of them together have about two million letters. That is fine for short words and bad for this problem."

#### Intuition

Do the work at the insert. Every question that can ever be answered with `true` has its text in the set.

Two sets are needed. After `insert("apple")`, the text `app` is a prefix but not a word.

#### Algorithm

1. `insert`: add the word to `words`. For each `end` from 1 to L, add the first `end` letters to `prefixes`.
2. `search`: ask `words`.
3. `startsWith`: ask `prefixes`.

#### Why it is correct

A text is in `prefixes` exactly if it is the beginning of an inserted word, because we add all beginnings of each inserted word and nothing else.

#### Dry run

| Call | New in `prefixes` | Letters copied | Returns |
|---|---|---|---|
| `insert("apple")` | a, ap, app, appl, apple | 1 + 2 + 3 + 4 + 5 = 15 | |
| `search("apple")` | | | `true` |
| `search("app")` | | | `false` |
| `startsWith("app")` | | | `true` |
| `insert("app")` | nothing new | 6 | |
| `search("app")` | | | `true` |
| `insert("ape")` | ape | 6 | |
| `startsWith("apt")` | | | `false` |

`apple` has 5 letters, and the set stores 15 for it. `ape` adds one entry, but that entry spells `ap` once more.

#### Java code

```java title="Approach 3: a set of all prefixes"
import java.util.HashSet;
import java.util.Set;

class Trie {
    private final Set<String> words = new HashSet<>();
    private final Set<String> prefixes = new HashSet<>();

    public Trie() {
    }

    public void insert(String word) {
        words.add(word);
        addPrefixes(word);
    }

    public boolean search(String word) {
        return words.contains(word);
    }

    public boolean startsWith(String prefix) {
        return prefixes.contains(prefix);
    }

    private void addPrefixes(String word) {
        for (int end = 1; end <= word.length(); end++) {
            prefixes.add(word.substring(0, end));   // copies end characters
        }
    }
}
```

#### Time complexity

`insert` is **O(L²)**: the prefixes have 1 + 2 + … + L = L(L + 1)/2 letters in total, and `substring` copies them. For L = 2000 that is 2,001,000 letters. Both questions are **O(L)** expected, with the usual assumption about hash codes.

#### Space complexity

**O(L²)** letters for each word that shares no beginning with others. 15,000 such words with 2000 letters need about 3 · 10^10 letters. That does not fit in any normal memory.

#### The bridge to the next approach

> "Look at what the set contains: `a`, `ap`, `app`, `appl`, `apple`. Each one is the entry before it plus one letter, and I store the whole text again every time. It would be enough to store 'one letter more than that entry'. So an entry becomes a small object, and the longer entry is reached from the shorter one by a letter. That is a tree."

### Approach 4: A trie with an array of children (recommended)

#### What I say out loud

> "Every node stands for a prefix. The root is the empty prefix. From each node there are up to 26 ways down, one per letter. To insert a word, I walk down letter by letter and create nodes that are missing. At the last node I set a flag, `isEnd`. To ask a question, I walk down in the same way. If a node is missing, no stored word begins like this. If I arrive, `startsWith` is `true`, and `search` returns the flag."

#### Intuition

This tree is called a **[[a12-trie|trie]]**, or prefix tree. Its letters are on the edges. A node does not store its text, because the way from the root spells it.

After `apple`, `app` and `ape` were inserted, it looks like this. A double border means that a word ends there.

```mermaid title="The trie after insert(apple), insert(app), insert(ape)"
flowchart TD
    R(("root")) -->|a| A["a"]
    A -->|p| AP["ap"]
    AP -->|p| APP[["app: isEnd"]]
    AP -->|e| APE[["ape: isEnd"]]
    APP -->|l| APPL["appl"]
    APPL -->|e| APPLE[["apple: isEnd"]]
```

Notice two things. The three words have 11 letters, but there are only 6 nodes below the root, because `ap` is stored once. And `ap` is a node without the mark: it exists because words pass through it, but nobody inserted it.

**Why the mark is needed.** Compare the tree before and after `insert("app")`:

```text
after insert("apple")               after insert("app")

root -a- o -p- o -p- o -l- o -e- E  root -a- o -p- o -p- E -l- o -e- E
                     ^                                   ^
              "app" arrives here                  "app" arrives here
              o: not the end of a word            E: the end of a word
```

The second insert creates no node at all. The only change is the mark. Without it, the two trees would be equal, and `search("app")` could not tell them apart.

#### Algorithm

1. A node has an array `next` with 26 references (all `null` at first) and a `boolean isEnd`.
2. `insert(word)`: start at the root. For each letter, take the entry `letter - 'a'` of `next`. If it is `null`, put a new node there. Move to it. After the last letter, set `isEnd`.
3. `walk(text)`: start at the root and follow the letters. Return `null` as soon as an edge is missing, otherwise the node you arrive at.
4. `search(word)`: the node from `walk` exists and has `isEnd`.
5. `startsWith(prefix)`: the node from `walk` exists.

The expression `letter - 'a'` works because the codes of the letters a to z follow each other. So `'a' - 'a'` is 0 and `'z' - 'a'` is 25.

#### Why it is correct

**Invariant:** after every insert, a node for the text t exists exactly if some inserted word begins with t. Its `isEnd` is `true` exactly if t itself was inserted.

- At the start there is only the root, the empty text.
- An insert of `w` creates the missing nodes on the way of `w`. These are the prefixes of `w` and nothing else. It sets the mark only at `w`.
- An existing node is never removed, and a mark is never cleared. So everything that was true for earlier words stays true.

`startsWith` asks for the first half of the invariant, `search` for the second half.

**The 25-second version to say to the interviewer:**

> "A node exists exactly for each beginning of a stored word, because insert creates exactly the nodes on the way of the word and nothing ever deletes one. So if my walk arrives, some word begins with this text. The flag says whether a word ends here, and only an insert of that exact word sets it. Each method does one step per letter, no matter how many words are stored."

#### Dry run

| Call | Steps | Returns |
|---|---|---|
| `insert("apple")` | creates a, ap, app, appl, apple; mark at apple | |
| `search("apple")` | a, ap, app, appl, apple exist; the mark is set | `true` |
| `search("app")` | a, ap, app exist; no mark at app | `false` |
| `startsWith("app")` | a, ap, app exist; the mark is not asked | `true` |
| `insert("app")` | a, ap, app exist, nothing is created; mark at app | |
| `search("app")` | a, ap, app exist; the mark is set | `true` |
| `insert("ape")` | a, ap exist; creates ape; mark at ape | |
| `startsWith("apt")` | a, ap exist; no edge `t` | `false` |

The last call ends after three steps. With the list, it looked at every word.

#### Java code

```java title="Approach 4: trie with an array of children (recommended)"
class Trie {
    private static class Node {
        final Node[] next = new Node[26];        // next[0] is the edge for 'a'; null means no edge
        boolean isEnd;                           // true if an inserted word ends at this node
    }

    private final Node root = new Node();        // stands for the empty prefix

    public Trie() {
    }

    public void insert(String word) {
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
        Node node = walk(word);
        return node != null && node.isEnd;
    }

    public boolean startsWith(String prefix) {
        return walk(prefix) != null;
    }

    /** The node that stands for text, or null if no inserted word starts with text. */
    private Node walk(String text) {
        Node node = root;
        for (int i = 0; i < text.length(); i++) {
            node = node.next[text.charAt(i) - 'a'];
            if (node == null) {
                return null;
            }
        }
        return node;
    }
}
```

#### Time complexity

**O(L)** in the worst case for each of the three methods. The loop runs at most once per letter, and each round is an array access and, for `insert`, perhaps a new node. A new node has 26 entries to fill, which is a constant. N does not appear.

With 3 · 10^4 calls of 2000 letters, that is at most 6 · 10^7 steps down the tree. By the rough guide of 10^8 simple steps per second, that is under a second for the walking alone. Creating that many nodes would cost much more, and memory would be the first problem.

No method can be faster in general. In the worst case it has to read every letter of its argument, so L is a lower bound for a `true` answer.

#### Space complexity

One node per different prefix, so at most **O(T)** nodes, where T is the total length of all inserted words. Each node has 26 references. The lesson on tries gives about 140 to 150 bytes for such a node on a typical 64-bit JVM.

The limits allow T = 6 · 10^7 in theory, and that would be more than 8 GB. The statement gives no limit for T, so I name this as my assumption. For normal word lists, words are short and share beginnings. The walk itself is a loop and needs only a constant amount of extra memory.

#### The bridge to an alternative

> "A node with one child still has 26 slots. That is fine for 26 letters. If the words can contain any character, an array for each node is not possible any more. Then I keep only the edges that exist, in a map."

### Alternative: A map of children, for large alphabets

#### What I say out loud

> "The structure is the same. The array becomes a `HashMap<Character, Node>`. I would use this when I don't know the alphabet, for example for names in many languages or for file paths, where a whole folder name can be one step."

#### Intuition

With 65,536 possible `char` values, an array in every node would have 65,536 entries, and nearly all of them would be empty. A map has an entry only for an edge that exists.

#### Algorithm

As in Approach 4. "Create the child if it is missing" is one call: `computeIfAbsent`.

#### Why it is correct

The invariant is the same. A missing key in the map means what `null` meant in the array.

#### Dry run

The same nodes are created and visited as in Approach 4. After `insert("apple")`, `insert("app")` and `insert("ape")`, the maps look like this:

| Node | Keys in `next` | `isEnd` |
|---|---|---|
| root | a | no |
| a | p | no |
| ap | p, e | no |
| app | l | yes |
| ape | none | yes |
| appl | e | no |
| apple | none | yes |

#### Java code

```java title="Alternative: children in a hash map"
import java.util.HashMap;
import java.util.Map;

class Trie {
    private static class Node {
        final Map<Character, Node> next = new HashMap<>();   // only the edges that exist
        boolean isEnd;
    }

    private final Node root = new Node();

    public Trie() {
    }

    public void insert(String word) {
        Node node = root;
        for (int i = 0; i < word.length(); i++) {
            node = node.next.computeIfAbsent(word.charAt(i), letter -> new Node());
        }
        node.isEnd = true;
    }

    public boolean search(String word) {
        Node node = walk(word);
        return node != null && node.isEnd;
    }

    public boolean startsWith(String prefix) {
        return walk(prefix) != null;
    }

    private Node walk(String text) {
        Node node = root;
        for (int i = 0; i < text.length() && node != null; i++) {
            node = node.next.get(text.charAt(i));
        }
        return node;
    }
}
```

#### Time complexity

**O(L)** expected per call, if the hash codes spread well. Each step is a map operation and no longer an array access, so the constant is larger.

#### Space complexity

**O(T)** nodes and as many map entries. In Java this is not automatically smaller. The [[a12-trie|lesson on tries]] measured about 180 bytes for a map node with one child, more than the array version. The map pays off when the alphabet is large, not for `a` to `z`.

## 5. Comparison table

N = stored words, L = length of the text in the call, T = total length of all inserted words.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List of words | insert O(1), questions O(N · L) | same (insert amortized) | O(N) references |
| 2. Hash set of words | insert and search O(L), startsWith O(N · L) | more if many hash codes collide | O(N) entries |
| 3. Set of all prefixes | insert O(L²), questions O(L) | more if many hash codes collide | up to O(L²) letters per word |
| 4. Trie, array | O(L) for all three | O(L) for all three | O(T) nodes with 26 slots |
| Alternative: trie, map | O(L) for all three | more if many hash codes collide | O(T) nodes and map entries |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List of words | A few lines, hard to get wrong | Every question reads all words | As a reference for tests |
| 2. Hash set of words | Built in, fast exact search | No help for prefixes | If nobody asks for prefixes |
| 3. Set of all prefixes | Both questions are one lookup | Copies letters again and again | Short words and little time to code |
| 4. Trie, array | Independent of N, no hashing, sorted order for free | 26 slots per node | Here, and for any small alphabet |
| Alternative: trie, map | Works for any alphabet | Slower steps, boxed characters | Unicode, URLs, paths |

## 6. Which solution to give, and when to stop optimizing

Give Approach 4. The name of the problem asks for it, but do not start with "it's called Trie, so I build a trie". Say in two sentences why a hash set fails: it finds equal words, and words with the same beginning are scattered in it. Then derive the tree.

It is optimal in time: every method reads its argument once, and in the worst case it has to.

In practice, Approach 2 is the right choice when only exact lookups are needed. If the words are known in advance, a sorted array with [[a3-binary-search|binary search]] answers both questions in O(L · log N) and uses very little memory.

Stop after the array version. Do not build the map version or a compressed tree unless you are asked. Name them in one sentence each.

## 7. Interview script: code it and test it

### What I say while coding

> "A private static class `Node`. It has an array of 26 nodes and a boolean `isEnd`. Static, because a node does not need a reference to the outer object."

> "The root is a normal node. It stands for the empty prefix, so I never have to treat the first letter as a special case."

> "Insert: a variable `node` starts at the root. For each letter I compute the index, create the child if it's missing, and move down. After the loop, not inside it, I set `isEnd`."

> "Both questions need the same walk. I write it once as a private method that returns the node or `null`."

> "`search` checks for `null` first and then the flag. `startsWith` only checks for `null`."

### Testing out loud

**Normal case:** the eight calls of the dry run. Results: `true`, `false`, `true`, `true`, `false` for the five questions.

**A question before any insert:** `search("a")` and `startsWith("a")`. The root has no edge `a`, so `walk` returns `null`. Both are `false`.

**The prefix is a whole word:** insert `sun`, `startsWith("sun")`. The walk arrives at the last node. `true`.

**Longer than every word:** insert `sun`, ask for `sunny`. At the node for `sun` there is no edge `n`. Both questions give `false`.

**Short word after long word:** insert `sunny`, then `sun`. No new node. `search("sun")` and `search("sunny")` are `true`, `search("sunn")` is `false`.

**The same word twice:** insert `sun` two times. The second time creates nothing and sets a mark that is already set. `search("sun")` is `true`, `search("su")` is `false`.

**The ends of the array:** insert `az` and `za`. They use the indices 0 and 25. Both are found, `search("zz")` is `false`, `startsWith("z")` is `true`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Word as its own prefix, duplicates, alphabet, deletion |
| List and hash set | 4 min | Why the set does not help with prefixes |
| Derive the tree | 5 min | Draw `apple`, `app`, `ape`, with the marks |
| Code | 8 min | Node, insert, walk, two questions |
| Trace | 4 min | `app` before and after its insert |
| Complexity | 4 min | Time per letter; memory per node |
| Follow-ups | the rest, about 17 min | Counting, deleting, dots, a map of children |

**Where the time should go:** the drawing. With the picture on the board, the code follows line by line. This is a short problem, so the interviewer will probably continue with a follow-up. Leave room for it.

**If you get stuck:**

1. If you do not see the tree, write all prefixes of two words with a common beginning below each other and circle what repeats.
2. If the node class feels unclear, ask what one step needs: "which node comes next for this letter?" That is the array. Then ask what the end of a walk needs: that is the flag.
3. If `search("app")` gives the wrong answer, look at where you set `isEnd` and where you read it.

## 9. Interviewer challenges

### About the design

#### Why do you need the flag? A word ends where a node has no children.

**What they are testing:** whether you see that words can lie on the way to other words.

**How to reason:** look for a word that ends at a node with children.

**What I say:** "That is only true if no word is the beginning of another one. With `app` and `apple`, the node for `app` has a child. Without the flag I'd have to say that `app` is not stored. With the flag, the end of a word and the end of a path are two different things."

**Nuance:** some people store an extra end letter such as `#` as a 27th child. That works too, since it makes every word end at a leaf. It costs an extra node per word instead of a boolean.

#### Why not a hash set? It is built in.

**What they are testing:** whether you can defend the structure.

**How to reason:** separate the two questions.

**What I say:** "For exact search, I'd take the hash set. The difference is `startsWith`. The set needs a scan over all words, or a second set with every prefix, and that has about two million letters for one word of length 2000. The trie stores each prefix as one node."

**Nuance:** a `TreeSet` is a good middle way. `ceiling(prefix)` returns the first stored word that is not smaller than the prefix. If any word begins with the prefix, then this one does. That costs O(L · log N) per question with a library class.

### About complexity

#### You say O(L). Where did the number of words go?

**What they are testing:** whether you understand why N does not matter.

**How to reason:** count what one step looks at.

**What I say:** "One step follows one edge, by an array index. It doesn't look at the other words at all. More words make the tree bigger, but the way down for my text has the same length."

**Nuance:** the number of words comes back in the memory. And in a real machine, a larger tree fits less well into the processor's cache, so steps become somewhat slower. The number of steps stays the same.

#### How much memory does your trie need, and can you reduce it?

**What they are testing:** whether you know the weak side of this solution.

**How to reason:** nodes times size of a node.

**What I say:** "At most one node per inserted letter, and about 140 bytes per node because of the 26 references. Most nodes have one child, so most slots are empty. If memory is the problem, I would join chains of nodes with only one child into one edge with a longer text. That's called a compressed trie or radix tree. Then the number of nodes depends on the number of words, not on the letters."

**Nuance:** the compressed version is more work, since an insert may have to split an edge. I would describe it and not write it in an interview.

## 10. Follow-up questions the interviewer might ask

**"How many stored words begin with this prefix?"**
Add a counter to each node and increase it on the way of every insert. The answer is the counter at the node of the prefix. O(L) time, one more `int` per node. If a word may be inserted twice, decide first whether it counts twice.

**"Delete a word."**
With these counters, walk down and decrease them. If a child's counter becomes 0, cut that child off, because no word uses it any more. If you only clear `isEnd`, `startsWith` keeps saying `true` for beginnings that no word has. O(L). The [[a12-trie|lesson]] has the code.

**"The search text may contain a dot that stands for any letter."**
At a dot, try all children. Because of that, a search is no longer a single way down, but a small depth-first search. That is [[nc-design-add-search-words|Design Add/Search Words]].

**"List the words that begin with this prefix, in alphabetical order."**
Walk to the node of the prefix, then visit everything below it, with the children in the order a to z. O(L) for the way down, plus the size of the part below. For an autocomplete box, you would store the best few suggestions in each node.

**"Many threads read, few write."**
Build a new trie in the background and replace the root with one volatile write, or use a read-write lock. Readers must not see a node before it is completely built.

## 11. Common mistakes: reasoning and implementation

Every result below comes from running the mistake.

### Reasoning mistakes

- **Treating "I arrived" as "the word is stored".** Then `search` and `startsWith` are the same method. After `insert("apple")`, `search("app")` gives `true` instead of `false`.
- **Treating "a word ends here" as the condition for `startsWith`.** After `insert("apple")`, `startsWith("app")` gives `false` instead of `true`.
- **Believing that a trie always saves memory.** It saves letters. In Java, a node for one letter costs far more than the letter.

### Implementation mistakes

> [!MISTAKE] Creating the child without checking whether it exists
> `node.next[edge] = new Node();` for every letter replaces what was there. Insert `apple`, then `app`: the new nodes cut `apple` off. `search("apple")` gives `false` afterwards. The official example does not ask for `apple` again, so it does not show this.

> [!MISTAKE] Setting `isEnd` inside the loop
> Then every prefix is marked as a word. After `insert("apple")`, `search("app")` is `true`.

- **Creating nodes in the walk of the questions.** With the same loop as in `insert`, a question adds its own text to the tree. After `insert("sun")`, `startsWith("sunny")` gives `true`.
- **Reading `node.isEnd` without the check for `null`:** `search("apx")` after `insert("apple")` ends with a `NullPointerException`.
- **Using the letter itself as the index.** `next['a']` is `next[97]`, which is outside an array of 26. Subtract `'a'`.

## 12. Pattern recognition

**The pattern:** a trie. Store texts letter by letter in a tree, so that equal beginnings are stored and searched once.

**Signals in the problem statement:**

- Questions about beginnings: "starts with", "prefix", "autocomplete".
- Many words are compared with the same text, and the comparison can go letter by letter.
- A small, fixed alphabet.

**Related problems in this list:**

- [[nc-design-add-search-words|Design Add/Search Words]]: the same tree, with a search that can branch.
- [[nc-word-search-ii|Word Search II]]: the tree is walked together with a path on a board.
- [[cses-word-combinations|Word Combinations]]: the tree finds all words that start at one position of a text.
- [[nc-longest-common-prefix|Longest Common Prefix]]: one question about beginnings, where no tree is needed.
- [[nc-design-hashset|Design HashSet]]: the structure that is enough for exact search.

**Takeaway:** if texts share beginnings and your work repeats for each of them, give every beginning one node and mark where words end.

## 13. 60-second revision card

**Key insight:** each beginning of a stored word is one node. A longer beginning is its parent plus one letter, so no letter is stored twice for a shared beginning.

**Invariant:** the node for t exists exactly if some inserted word begins with t. `isEnd` is set exactly if t was inserted.

**Complexity:** O(L) for each method, independent of the number of words. At most one node per inserted letter, each with 26 slots.

**Code skeleton:**

```java title="Trie, the complete core"
class Trie {
    private static class Node {
        final Node[] next = new Node[26];
        boolean isEnd;
    }

    private final Node root = new Node();

    public void insert(String word) {
        Node node = root;
        for (char ch : word.toCharArray()) {
            if (node.next[ch - 'a'] == null) node.next[ch - 'a'] = new Node();
            node = node.next[ch - 'a'];
        }
        node.isEnd = true;                       // the one line people forget
    }

    public boolean search(String word) {
        Node node = walk(word);
        return node != null && node.isEnd;       // a word must END here
    }

    public boolean startsWith(String prefix) {
        return walk(prefix) != null;             // the path is enough
    }

    private Node walk(String text) {
        Node node = root;
        for (int i = 0; i < text.length() && node != null; i++) node = node.next[text.charAt(i) - 'a'];
        return node;
    }
}
```

**Main traps:**

- `search` needs the mark, `startsWith` does not.
- Create a child only if it is missing.
- Set the mark after the loop.
- The questions must not create nodes.

**What to say in one breath:** "Every node is a prefix, every edge a letter, and a flag marks where a word ends. Insert walks down and creates what is missing. Both questions walk down and fail at a missing edge, and only search looks at the flag. Each costs one step per letter."
