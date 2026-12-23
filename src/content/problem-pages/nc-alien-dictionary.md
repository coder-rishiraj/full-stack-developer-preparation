---
problemId: nc-alien-dictionary
title: Alien Dictionary
source: neetcode
sourceUrl: https://leetcode.com/problems/alien-dictionary/
difficulty: hard
patterns: [advanced-graphs, topological-sort, strings]
relatedLessons: [a8-topological-sorting, a8-cycle-detection, a8-graph-representation, a14-edge-cases, a14-clarifying-requirements]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A language uses the letters a to z, but in an unknown order. You get a list of words. Somebody claims that the list is sorted like a dictionary of this language. Return all letters that occur in the words, in an order for which the claim is true. If there are several such orders, return any of them. If there is none, return the empty string.

Sorted like a dictionary means: compare two words at the first position where they differ, and the word with the smaller letter comes first. If one word is the beginning of the other, the shorter word comes first.

**Example 1**

- Input: `words = ["z", "o"]`
- Output: `"zo"`
- Why: `z` stands before `o` in the list, so z is the smaller letter.

**Example 2**

- Input: `words = ["hrn", "hrf", "er", "enn", "rfnn"]`
- Output: `"hernf"`
- Why: the list says n before f, h before e, r before n, and e before r. Only h, e, r, n, f obeys all four.

**Example 3**

- Input: `words = ["abc", "ab"]`
- Output: `""`
- Why: `ab` is the beginning of `abc`, so it has to come first in every language.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement, the examples and the constraints here are from NeetCode's free version of it, which is the one this list follows. The method name is NeetCode's too: `foreignDictionary`. On LeetCode it is `alienOrder`.

- There are between 1 and 100 words.
- Every word has between 1 and 100 letters, all from a to z.
- If several orders are possible, you can return any of them.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Half of the work is to find out what the list tells you, and what it does not tell you. That part needs no algorithm, only care.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the words of Example 2 below each other. For each pair of neighbours, write down what you learn. Write down *one* fact per pair at most, and say why it is not more.
3. Look at the words `ab`, `ca`, `cb`. What do you learn from the first two? What do you not learn?
4. Find two inputs without an answer that fail for different reasons.
5. Then write the code, and trace it on `["ac", "ad", "bc", "bd"]`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take two words that stand next to each other. Which position decides their order? Do the letters behind this position tell you anything?

> [!HINT] Hint 2: the kind of tool you need
> Every pair of neighbours gives at most one fact of the form "letter x comes before letter y". Treat the letters as points and the facts as arrows. You need an order in which all arrows go forward.

> [!HINT] Hint 3: almost the whole plan
> Collect all letters. For each two neighbouring words, find the first position where they differ, and store x before y, but only once per pair of letters. If there is no such position and the first word is longer, return "". Count for every letter how many letters must come before it. Take letters with count 0, one after another, and lower the counts of the letters after them. If letters are left at the end, return "".

**Check yourself before revealing the walkthrough**

- [ ] I take one fact at most from each pair of neighbours
- [ ] Letters without any fact are still in my answer
- [ ] `["abc", "ab"]` gives `""`, and `["ab", "abc"]` does not
- [ ] `["z", "x", "z"]` gives `""`
- [ ] `["ac", "ad", "bc", "bd"]` works, although it gives one fact twice
- [ ] I can say why I don't need to compare words that are not neighbours

## 3. Interview script: understand the problem (≈5 min)

**Me:** I get words that are supposed to be sorted by an unknown alphabet, and I return an alphabet that fits. Does the result contain all 26 letters?

**Interviewer:** Only the letters that occur in the words. Each of them once.

**Me:** What if a letter occurs, but the list says nothing about its place?

**Interviewer:** Then it may stand anywhere, but it has to be there.

**Me:** And if the list can't be sorted by any alphabet, I return the empty string. Let me find out how that can happen. One way: the facts contradict each other. In `z, x, z` the first two words say z before x, and the last two say x before z.

**Interviewer:** Right. Is there another way?

**Me:** `abc` before `ab`. A word must not stand before its own beginning, in no language. There the letters don't matter at all.

**Interviewer:** Good. What do you learn from `hrf` and `er`?

**Me:** They differ at the first position, h and e. So h comes before e. The rest of the words isn't compared any more. I must not conclude anything from r and the letters after it.

**Me:** Let me go through Example 2.

```text
words    first difference to the word above    fact
hrn
hrf      position 2: n and f                   n before f
er       position 0: h and e                   h before e
enn      position 1: r and n                   r before n
rfnn     position 0: e and r                   e before r

together:  h  before  e  before  r  before  n  before  f
```

**Me:** The four facts make one chain, so `hernf` is the only answer here.

### Given constraints

These are from NeetCode's free version of the statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 100 words with 1 to 100 letters | At most 10^4 letters in total. Speed is not the problem. Even comparing all pairs of words would be fast. |
| Only a to z | At most 26 points in the graph. Arrays of length 26 can replace every map. |
| Any valid order | I do not need a special rule for letters that are equally free. |
| "" if the claim is false | I have to detect both kinds of contradiction. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All letters that occur, and only those | I collect the letters from all words before I look at the order. |
| A letter without facts can stand anywhere | It has nothing to wait for, so it is free from the start. |
| A word may be repeated | Equal neighbours give no fact and are no contradiction. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I do not have to report why there is no answer | The empty string is the only signal. |
| I return the letters as one string without spaces | That is how the examples look. |

### Edge cases I will keep in mind

- A word before its own beginning: `["abc", "ab"]`.
- The same two in the right order: `["ab", "abc"]`. This gives no fact.
- Two facts that contradict each other: `["z", "x", "z"]`.
- One word: `["abc"]`. Any order of a, b, c is right.
- Equal words: `["z", "z"]`.
- A fact that is given twice: `["ac", "ad", "bc", "bd"]`.

## 4. Think out loud: from first idea to best solution

> "The honest first idea: try every order of the letters and check whether the list is sorted by it. With 26 letters that's hopeless. Then I ask what the list really tells me. Two words give one fact about two letters. So I collect facts and look for an order that obeys all of them. After that I can save comparisons, because neighbours are enough, and I can save searching, with counters."

### Approach 1: Try every alphabet (too slow)

#### What I say out loud

> "I collect the letters, then I build every order of them. For each order I check the neighbouring words: is each word not larger than the next one? The first order that passes is my answer. If none passes, I return the empty string."

#### Intuition

This is how you would check somebody else's proposal for the alphabet. Checking one alphabet is easy. [[nc-verifying-an-alien-dictionary|Verifying An Alien Dictionary]] asks for nothing more. The problem is the number of proposals.

```mermaid title="Example 2: some branches of search, letters in the order h, r, n, f, e"
flowchart TD
    A["empty"] --> B["h"]
    A --> C["r, n, f, e first: never needed"]
    B --> D["hr: 6 orders, all fail"]
    B --> E["hn: 6 orders, all fail"]
    B --> F["hf: 6 orders, all fail"]
    B --> G["he"]
    G --> H["her"]
    H --> I["hern"]
    I --> J["hernf: sorted, stop"]
```

#### Algorithm

1. Collect every letter that occurs, once.
2. `search(prefix, unused)`: if no letter is left, check the list with the order `prefix`. Otherwise extend the prefix by each unused letter in turn.
3. To compare two words, find the first different letters, and compare their positions in the order. If there is no difference, compare the lengths.

#### Why it is correct

- **Only valid answers:** an order is returned only if every word is not larger than the next one. Then the whole list is sorted.
- **Misses none:** all orders of the letters are tried.

#### Dry run

Example 2. The letters are collected in the order h, r, n, f, e.

| Order tried | Sorted? | First problem |
|---|---|---|
| hrnfe | no | enn is larger than rfnn |
| hrnef | no | enn is larger than rfnn |
| hrfne | no | hrn is larger than hrf |
| … | no | 15 more orders |
| hernf | yes | |

Order number 19 fits. It returns `"hernf"`. In the worst case all 120 orders would be tried.

#### Java code

```java title="Approach 1: try every alphabet (only for small alphabets)"
class Solution {
    public String foreignDictionary(String[] words) {
        StringBuilder letters = new StringBuilder();        // every letter that occurs, once
        for (String w : words) {
            for (int i = 0; i < w.length(); i++) {
                if (letters.indexOf(w.substring(i, i + 1)) < 0) letters.append(w.charAt(i));
            }
        }
        String order = search("", letters.toString(), words);
        return order == null ? "" : order;
    }

    /** Tries every order that starts with the prefix. Returns the first that fits, or null. */
    private String search(String prefix, String unused, String[] words) {
        if (unused.isEmpty()) return sorted(words, prefix) ? prefix : null;
        for (int i = 0; i < unused.length(); i++) {
            String rest = unused.substring(0, i) + unused.substring(i + 1);
            String order = search(prefix + unused.charAt(i), rest, words);
            if (order != null) return order;
        }
        return null;
    }

    /** Is the list sorted if the alphabet is this order? */
    private boolean sorted(String[] words, String order) {
        for (int i = 0; i + 1 < words.length; i++) {
            if (compare(words[i], words[i + 1], order) > 0) return false;
        }
        return true;
    }

    private int compare(String a, String b, String order) {
        for (int j = 0; j < Math.min(a.length(), b.length()); j++) {
            if (a.charAt(j) != b.charAt(j)) return order.indexOf(a.charAt(j)) - order.indexOf(b.charAt(j));
        }
        return a.length() - b.length();                     // equal so far: the shorter one first
    }
}
```

#### Time complexity

**O(U! · C)** for U different letters and C letters in all words together. A check reads each word at most twice, and `indexOf` in the order costs up to U per comparison, so there is one more small term. If there is no answer, all orders are tried. I counted 5,040 for 7 letters, 40,320 for 8 and 362,880 for 9. For 26 letters it would be about 4 · 10^26.

#### Space complexity

**O(U²)**: up to U nested calls, and each one has its own short strings.

#### The bridge to the next approach

> "For the first order it says: enn is larger than rfnn. The reason is that r stands before e. So *every* order with r before e fails, and that's half of them. I should write down the reason instead of trying them all. The reason is a fact about two letters. If I collect all such facts first, I can build the order directly."

### Approach 2: Collect facts from all pairs of words

#### What I say out loud

> "For any two words in the list, the earlier one must be smaller. The first different position gives one fact: this letter before that letter. If there's no difference and the earlier word is longer, there's no answer at all. Then I build the order: I look for a letter that isn't used yet and doesn't have to wait for an unused one. I write it down and look again."

#### Intuition

A fact `x before y` is an arrow from x to y. All facts together form a directed graph with at most 26 points. Its arrows must all go forward in the answer.

```mermaid title="The facts of Example 2 from all ten pairs of words"
flowchart LR
    h((h)) --> e((e))
    h --> r((r))
    e --> r
    r --> n((n))
    n --> f((f))
```

An order that obeys all arrows is called a **[[a8-topological-sorting|topological order]]**. To find one, take a letter without an incoming arrow, remove it, and go on. Notice the arrow from h to r. It comes from the pair hrn and rfnn. It tells us nothing new, because h before e and e before r already imply it.

#### Algorithm

1. Mark all letters that occur.
2. For all pairs of words i < j: find the first position where they differ, and store `rule[x][y] = true`. If there is none and word i is longer, return "".
3. Repeat: look for a letter that occurs, is not used, and has no unused letter before it. Append it.
4. If letters are left when no free one exists, return "". Otherwise return the order.

#### Why it is correct

- **The facts are necessary.** The dictionary order of two words is decided at the first different position. So in every right alphabet, x comes before y.
- **The facts are sufficient.** If an alphabet obeys them all, then each earlier word is smaller than or equal to each later one. That is what sorted means.
- **The order obeys all facts.** A letter is written only when all letters that must come before it are written.
- **"" is right.** If every remaining letter waits for another remaining letter, then going from letter to letter must repeat one. The facts form a cycle, such as "z before x, x before z", and no order obeys a cycle.

#### Dry run

Example 2. There are ten pairs of words:

| Pair | Fact | New? |
|---|---|---|
| hrn, hrf | n before f | yes |
| hrn, er | h before e | yes |
| hrn, enn | h before e | no |
| hrn, rfnn | h before r | yes |
| hrf, er | h before e | no |
| hrf, enn | h before e | no |
| hrf, rfnn | h before r | no |
| er, enn | r before n | yes |
| er, rfnn | e before r | yes |
| enn, rfnn | e before r | no |

Then h is free (nobody has to come before it), after that e, r, n and f. It returns `"hernf"`.

#### Java code

```java title="Approach 2: facts from all pairs of words"
class Solution {
    public String foreignDictionary(String[] words) {
        boolean[] occurs = new boolean[26];
        for (String w : words) for (char c : w.toCharArray()) occurs[c - 'a'] = true;
        boolean[][] rule = new boolean[26][26];             // rule[x][y]: x comes before y
        for (int i = 0; i < words.length; i++) {
            for (int j = i + 1; j < words.length; j++) {
                if (!addRule(words[i], words[j], rule)) return "";
            }
        }

        StringBuilder order = new StringBuilder();
        boolean[] used = new boolean[26];
        for (int letter = nextFree(occurs, used, rule); letter >= 0; letter = nextFree(occurs, used, rule)) {
            used[letter] = true;
            order.append((char) ('a' + letter));
        }
        for (int c = 0; c < 26; c++) if (occurs[c] && !used[c]) return "";   // a cycle of rules
        return order.toString();
    }

    /** Learns from "a stands before b". False if that is impossible in every alphabet. */
    private boolean addRule(String a, String b, boolean[][] rule) {
        for (int i = 0; i < Math.min(a.length(), b.length()); i++) {
            if (a.charAt(i) != b.charAt(i)) {
                rule[a.charAt(i) - 'a'][b.charAt(i) - 'a'] = true;
                return true;
            }
        }
        return a.length() <= b.length();
    }

    /** The first unused letter that no unused letter has to precede, or -1. */
    private int nextFree(boolean[] occurs, boolean[] used, boolean[][] rule) {
        for (int y = 0; y < 26; y++) {
            boolean free = occurs[y] && !used[y];
            for (int x = 0; x < 26 && free; x++) if (rule[x][y] && !used[x]) free = false;
            if (free) return y;
        }
        return -1;
    }
}
```

#### Time complexity

**O(w² · L + 26³)** for w words of length at most L. There are w(w − 1)/2 pairs, 4,950 for 100 words, and each comparison reads at most L letters of both words. Building the order looks at up to 26 letters, up to 27 times, and checks up to 26 possible predecessors each time. That is about 5 · 10^5 plus 2 · 10^4 steps at most, so it is fast for these limits.

#### Space complexity

**O(26²)** for the table of facts. That is constant for a fixed alphabet.

#### The bridge to the next approach

> "Ten pairs gave five different facts, and one of these five was already implied by others. The pairs of neighbours alone gave n before f, h before e, r before n, e before r. Those are the four that matter. Is it always enough to look at neighbours? A list is sorted if each word is not larger than the next one. If a is before b and b is before c, then a is before c, in dictionary order as in every order. So the other pairs can't tell me anything new.
>
> And for the second part I don't want to search for a free letter again and again. I count for each letter how many letters have to come before it, and I notice when the count gets to 0."

### Approach 3: Neighbouring words, then count what each letter waits for (recommended)

#### What I say out loud

> "I compare only neighbours, that's 99 comparisons for 100 words. Each one gives at most one fact. I store a fact once and count it once. Letters that wait for nobody go into a queue. I take one, append it, and lower the counts of the letters behind it. If I get all letters out, that's the answer. If not, there's a cycle."

#### Intuition

There are two separate steps. Keep them apart in your head and in the code.

```text
step 1: words -> facts                 step 2: facts -> order

hrn | hrf    n before f                h -> e -> r -> n -> f
hrf | er     h before e
er  | enn    r before n                waiting for:  h 0
enn | rfnn   e before r                              e 1   (h)
                                                     r 1   (e)
                                                     n 1   (r)
                                                     f 1   (n)
```

Step 1 is about words and has nothing to do with graphs. Step 2 is about a graph and has nothing to do with words. It is **Kahn's algorithm**.

#### Algorithm

1. Mark every letter that occurs, and count the different ones.
2. For each two neighbouring words a, b: go to the first position j where they differ.
   - If there is none: return "" if a is longer than b. Otherwise go to the next pair.
   - Otherwise x = a[j] comes before y = b[j]. If this fact is new, store it and add 1 to `waiting[y]`.
3. Put all letters that occur and have `waiting` 0 into a queue.
4. Take x out and append it. For each fact x before y: lower `waiting[y]`. If it is 0 now, add y to the queue.
5. If the result has all letters, return it, otherwise "".

#### Why it is correct

**Neighbours are enough.** Suppose an alphabet obeys the facts of all neighbours, and no word stands directly before its own beginning. Then for each i: word i ≤ word i + 1 in this alphabet. So word 1 ≤ word 2 ≤ … ≤ word w, and since the dictionary order is transitive, word i ≤ word j for all i < j. The list is sorted. In the other direction, each fact is necessary, because it comes from two words of the list. So the right alphabets are exactly those that obey the facts of the neighbours.

**The order obeys the facts.**

- **Invariant:** `waiting[y]` is the number of different letters x with a stored fact "x before y" that are not in the result yet.
- A letter joins the queue when this number is 0, so all letters that must come before it are already written.
- Each fact is counted once when it is stored, and removed once when x is taken out.

**"" is right.** Either a longer word stands directly before its own beginning, and no alphabet can repair that. Or letters are left over. Each of them waits for another one that is left over, so there is a cycle of facts.

**The 20-second version to say to the interviewer:**

> "Two neighbouring words give one fact: at the first difference, this letter comes before that one. A list is sorted exactly if all neighbours are in order, so I don't need other pairs. Now I need an order of the letters that obeys all facts, and that's a topological sort. If a cycle is left, or a word stands before its own beginning, no alphabet works."

#### Dry run

Example 2. After step 1, `waiting` is h: 0, e: 1, r: 1, n: 1, f: 1.

| Taken out | Fact that is removed | Waiting after: e, r, n, f | Queue after | Result |
|---|---|---|---|---|
| start | | 1, 1, 1, 1 | h | |
| h | h before e | 0, 1, 1, 1 | e | h |
| e | e before r | 0, 0, 1, 1 | r | he |
| r | r before n | 0, 0, 0, 1 | n | her |
| n | n before f | 0, 0, 0, 0 | f | hern |
| f | none | 0, 0, 0, 0 | empty | hernf |

Five letters occur, and the result has five. It returns `"hernf"`. The queue never held more than one letter, so there is no other answer.

#### Java code

```java title="Approach 3: neighbours and Kahn's algorithm (recommended)"
import java.util.ArrayDeque;

class Solution {
    public String foreignDictionary(String[] words) {
        boolean[] occurs = new boolean[26];
        int letters = 0;                                    // how many different letters occur
        for (String w : words) {
            for (char c : w.toCharArray()) {
                if (!occurs[c - 'a']) letters++;
                occurs[c - 'a'] = true;
            }
        }

        boolean[][] rule = new boolean[26][26];             // rule[x][y]: x comes before y
        int[] waiting = new int[26];                        // how many letters must still come before y
        for (int i = 0; i + 1 < words.length; i++) {
            String a = words[i], b = words[i + 1];
            int shorter = Math.min(a.length(), b.length()), j = 0;
            while (j < shorter && a.charAt(j) == b.charAt(j)) j++;
            if (j == shorter) {
                if (a.length() > b.length()) return "";     // "abc" before "ab"
                continue;                                   // no difference, nothing to learn
            }
            int x = a.charAt(j) - 'a', y = b.charAt(j) - 'a';
            if (!rule[x][y]) {                              // count each rule only once
                rule[x][y] = true;
                waiting[y]++;
            }
        }

        ArrayDeque<Integer> free = new ArrayDeque<>();
        for (int c = 0; c < 26; c++) if (occurs[c] && waiting[c] == 0) free.add(c);
        StringBuilder order = new StringBuilder();
        while (!free.isEmpty()) {
            int x = free.remove();
            order.append((char) ('a' + x));
            for (int y = 0; y < 26; y++) if (rule[x][y] && --waiting[y] == 0) free.add(y);
        }
        return order.length() == letters ? order.toString() : "";
    }
}
```

#### Time complexity

**O(C + U²)** for C letters in all words and U ≤ 26 different letters. Marking the letters reads every letter once. Comparing neighbours reads each word at most twice. The sort looks at a row of 26 entries for each letter that is taken out. With C ≤ 10^4 this is a few ten thousand steps.

#### Space complexity

**O(U²)** for the table, at most 676 entries. For a fixed alphabet that is constant.

#### The bridge to the alternative

> "This is the answer. There is a second classic way to do step 2, with recursion instead of counters. The order of the letters then comes out backwards."

### Alternative: Depth-first search for the order

#### What I say out loud

> "Step 1 stays the same. For step 2 I visit a letter, then all letters that must come after it, and write a letter down when everything behind it is written. So the last letter is written first, and I reverse the result. If I come back to a letter that I'm still working on, the facts have a cycle."

#### Intuition

A letter is finished only after all letters behind it are finished. So in the list of finished letters, x stands after y for each fact "x before y". Read backwards, that is what we want.

Each letter has one of three states: new, open (I am in the middle of it), finished. Meeting a finished letter is harmless. Meeting an open one means that a chain of facts leads back to it. The lesson on [[a8-cycle-detection|cycle detection]] calls these states white, gray and black.

```text
Example 2, the search starts with e (the first letter from a to z)

visit e
  visit r
    visit n
      visit f     finish f     list: f
                  finish n     list: f n
                  finish r     list: f n r
                  finish e     list: f n r e
visit h           (e is finished)
                  finish h     list: f n r e h

reversed: h e r n f
```

Notice that h is visited last and still ends up first.

#### Algorithm

1. Collect the letters and the facts from neighbours, as in Approach 3.
2. For every letter that occurs and is new, call `visit`.
3. `visit(x)`: set x to open. For each fact x before y: skip y if it is finished; return false if it is open; otherwise visit it. Then set x to finished and append it.
4. If a call returned false, return "". Otherwise return the reversed list.

#### Why it is correct

- **For each fact x before y, y is finished first.** When x looks at y, y is finished already, or it is visited now and finishes before x goes on. If it is open, there is a cycle, and the answer is "".
- **A cycle is always found.** Look at the first letter of a cycle that is visited. All others on the cycle are new at this moment and get visited before it is finished. The last one of them looks at the first one, and that one is open.
- **All letters are there,** because the loop starts at each new one.

#### Dry run

Example 2, as in the picture above.

| Event | States: open letters | Finished list |
|---|---|---|
| visit e, r, n, f | e, r, n, f | |
| f has no fact, finish | e, r, n | f |
| finish n | e, r | fn |
| finish r | e | fnr |
| finish e | none | fnre |
| visit h: e is finished, finish h | none | fnreh |

Reversed: `"hernf"`. For `["z", "x", "z"]` it visits x, then z, and from z it meets x, which is open. It returns `""`.

#### Java code

```java title="Alternative: depth-first search, read backwards"
class Solution {
    private static final int NEW = 0, OPEN = 1, FINISHED = 2;

    public String foreignDictionary(String[] words) {
        boolean[] occurs = new boolean[26];
        for (String w : words) for (char c : w.toCharArray()) occurs[c - 'a'] = true;
        boolean[][] rule = new boolean[26][26];             // rule[x][y]: x comes before y
        for (int i = 0; i + 1 < words.length; i++) {
            String a = words[i], b = words[i + 1];
            int shorter = Math.min(a.length(), b.length()), j = 0;
            while (j < shorter && a.charAt(j) == b.charAt(j)) j++;
            if (j < shorter) rule[a.charAt(j) - 'a'][b.charAt(j) - 'a'] = true;
            else if (a.length() > b.length()) return "";
        }

        int[] state = new int[26];
        StringBuilder finished = new StringBuilder();       // letters in the order they finish
        for (int c = 0; c < 26; c++) {
            if (occurs[c] && state[c] == NEW && !visit(c, rule, state, finished)) return "";
        }
        return finished.reverse().toString();
    }

    /** Visits x and every letter that must come after it. False if there is a cycle of rules. */
    private boolean visit(int x, boolean[][] rule, int[] state, StringBuilder finished) {
        state[x] = OPEN;
        for (int y = 0; y < 26; y++) {
            if (!rule[x][y] || state[y] == FINISHED) continue;
            if (state[y] == OPEN || !visit(y, rule, state, finished)) return false;
        }
        state[x] = FINISHED;
        finished.append((char) ('a' + x));
        return true;
    }
}
```

#### Time complexity

**O(C + U²)**, the same as Approach 3. Each letter is visited once and looks at 26 possible followers.

#### Space complexity

**O(U²)** for the table. The recursion is at most U ≤ 26 calls deep, so there is no danger for the stack.

## 5. Comparison table

w = words, L = length of the longest word, C = letters in all words together, U = different letters, at most 26. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every alphabet | up to U! checks | O(U! · C), a little more for `indexOf` | O(U²) |
| 2. Facts from all pairs | O(w² · L + 26³) | O(w² · L + 26³) | O(U²) |
| 3. Neighbours and Kahn | O(C + U²) | O(C + U²) | O(U²) |
| Alternative: depth-first search | O(C + U²) | O(C + U²) | O(U²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every alphabet | Follows the statement; needs no theory | Hopeless from about 10 letters | As a reference for tests |
| 2. Facts from all pairs | No proof about neighbours needed; fast enough here | Compares far more than necessary | If you are not sure about neighbours, during an interview |
| 3. Neighbours and Kahn | Linear in the input; the cycle test is a comparison of lengths | Facts must be counted once each | The answer |
| Alternative: depth-first search | No counters, so a repeated fact does no harm | Three states and a reversal are easy to forget | If you think in recursion |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Present it in two steps, words to facts and facts to order. Both halves can be tested alone.

**Is it optimal?** Yes, up to a constant factor. In the worst case, a program has to look at essentially every letter of the input. A letter that occurs only once, at the end of the last word, must still be in the answer.

**When another one is better in practice:** the alternative is equally good. Choose the one that you can write without a mistake. If the alphabet is large, for example Unicode, use maps and sets instead of 26 by 26 tables, and Kahn instead of recursion.

**Where to stop:** when the three kinds of trouble are handled: a word before its beginning, a cycle, a repeated fact. The running time is no topic at these limits.

## 7. Interview script: code it and test it

### What I say while coding

> "First I collect the letters from *all* words. If I took them only from the facts, letters without facts would be missing."

> "`j` runs to the first difference. After the loop there are two cases: `j == shorter` means that one word is the beginning of the other, or they're equal."

> "If the first word is longer, I return right away. If not, I learn nothing and go on."

> "Before I raise the count, I check whether I know this fact already. The table can store it only once, so the count must go up only once."

> "At the end I compare the length of the result with the number of letters. That's the cycle test."

### Testing out loud

**Example 1:** the only pair gives z before o. Only z is free, then o. Returns `"zo"`. Correct.

**Example 2 (normal case):** four facts, one chain. Returns `"hernf"`. Correct.

**Example 3, a word before its beginning:** `["abc", "ab"]`. j stops at 2, which is the shorter length, and `abc` is longer. Returns `""`. Correct.

**The right order:** `["ab", "abc"]`. No difference, and the first word is shorter. No fact. All three letters are free. Returns `"abc"`. Any order of the three would be right.

**A contradiction:** `["z", "x", "z"]`. z before x and x before z. Both counts are 1, the queue is empty. The result has 0 of 2 letters. Returns `""`. Correct.

**One word:** `["abc"]`. No pairs. Returns `"abc"`, one of the six right answers.

**Equal words:** `["z", "z"]`. No difference, equal length, no fact. Returns `"z"`. Correct.

**A fact given twice:** `["ac", "ad", "bc", "bd"]`. The pairs give c before d, a before b, and c before d again. `waiting[d]` is 1, not 2. Returns `"acbd"`. The words are sorted by it: a before b, and c before d. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Which letters, how contradictions arise, what one pair tells |
| Naive idea | 3 min | All alphabets, 26 factorial |
| Words to facts | 6 min | First difference only, the beginning of a word, why neighbours are enough |
| Facts to order | 4 min | Free letters, counts, cycle |
| Code | 12 min | Both steps |
| Trace | 5 min | Example 2, `abc`/`ab`, the repeated fact |
| Challenges and follow-ups | 10 min | |

**Where the time should go:** into the first step. Most failed attempts at this problem have a correct topological sort and wrong facts.

**If you get stuck:**

1. Take two real words, `car` and `cat`. How do you know which comes first? Write down which letters you looked at.
2. Write the method "facts from two words" alone, and test it with four pairs.
3. If the sort does not come to mind, use the loop of Approach 2: find a letter that nobody unused has to precede.

## 9. Interviewer challenges

### About the facts

#### Why only the first difference? The later letters are different too.

**What they are testing:** whether you understand dictionary order.

**How to reason:** imagine comparing two words letter by letter. When do you stop?

**What I say:** "Because the comparison stops there. With `ab` and `ca`, a before c decides. What follows, b and a, was never compared. If I took b before a from it, I'd invent a fact. For the list `ab, ca, cb`, that fact contradicts the one from `ca` and `cb`, which says a before b. I'd return the empty string, although `abc` is a right answer."

**Nuance:** I ran this version. On Example 2 it still returns the right answer by luck, so this example is no protection.

#### Why are neighbouring words enough?

**What they are testing:** the proof behind the main saving.

**How to reason:** look for a fact from two distant words that no chain of neighbours gives. Transitivity says that there is none.

**What I say:** "If my alphabet puts every word in the right order with its neighbour, then word 1 is not larger than word 2, word 2 not larger than word 3, and so on. Dictionary order is transitive. So all pairs are in order. In Example 2, the pair hrn and rfnn gives h before r. The neighbours give h before e and e before r, which implies it."

**Nuance:** the same holds for the rule about beginnings. In `["abc", "b", "ab"]`, the words abc and ab are not neighbours. But the neighbours say a before b and b before a, and that cycle reveals the problem.

### About the details

#### What happens if a fact appears twice?

**What they are testing:** whether your table and your counters agree.

**How to reason:** the table stores yes or no. The counter stores a number. A copy changes only the counter.

**What I say:** "That's why I check the table first. Without the check, `ac, ad, bc, bd` counts c before d twice. When c is taken out, the count of d goes from 2 to 1 and never to 0. I'd return an empty string for a list that is fine."

**Nuance:** with lists instead of a table you could keep both copies in the list and in the counter. [[nc-build-matrix-with-conditions|Build Matrix With Conditions]] does that. What matters is that both sides agree.

#### How do you know that a missing letter means a cycle?

**What they are testing:** the end of Kahn's algorithm.

**How to reason:** ask why a letter never entered the queue.

**What I say:** "Its count never got to 0. So some letter that must come before it wasn't taken out either. Go to that one and ask again. There are at most 26 letters, so at some point I meet a letter for the second time, and I've walked around a cycle."

**Nuance:** the letters left over are not all on the cycle. Some only come after it.

## 10. Follow-up questions the interviewer might ask

**"Is the alphabet unique?"**
It is unique exactly if the queue never holds more than one letter. As soon as there are two, either could come first. Check the size of the queue before each removal. Same complexity.

**"Return the smallest valid order in our usual alphabet."**
Always take the smallest free letter: use a `PriorityQueue`, or go through 26 entries. O(C + U²) stays. For `["ac", "ad", "bc", "bd"]` this gives `abcd` instead of `acbd`.

**"The words arrive one after another. Report the first word that makes the list impossible."**
Keep the last word and the graph. Each new word gives at most one new fact x before y. Before you add it, search from y. If you reach x, the new word closes a cycle. That is O(length of the word + U²) per word.

**"The alphabet has thousands of symbols."**
Replace the tables by a map from symbol to a set of symbols. Hash operations are O(1) on average, assuming hash codes spread well. There is at most one fact per pair of neighbours, so the graph has at most w − 1 edges. O(C + U + w) expected time.

**"You are given the alphabet. Is the list sorted?"**
That is the check inside Approach 1: O(C) with an array of positions. See [[nc-verifying-an-alien-dictionary|Verifying An Alien Dictionary]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking facts from every position.** `["ab", "ca", "cb"]` then gives `""` instead of `"abc"` (verified).
- **Reading facts from the letters inside one word.** In `hrn`, h stands before r, but that says nothing about the alphabet. Words are not sorted inside.
- **Believing that a cycle is the only contradiction.** `["abc", "ab"]` has no fact at all, and still no answer.

### Implementation mistakes

> [!MISTAKE] Forgetting the longer word before its beginning
> Without that check, `["abc", "ab"]` returns `"abc"` instead of `""` (verified). It is the third example of the statement, and it is still the most frequent failure.

> [!MISTAKE] Counting a repeated fact twice
> Without the check of the table, `["ac", "ad", "bc", "bd"]` returns `""` instead of a valid order such as `"acbd"` (verified). Example 2 has no repeated fact between neighbours and does not show the mistake.

- **Forgetting the cycle test at the end.** `["a", "b", "ca", "cb", "da", "cc"]` then returns `"ab"`, a part of the alphabet, instead of `""` (verified).
- **Leaving out letters without facts.** They have to be in the queue from the start.
- **Returning "" for equal neighbours.** A list with the same word twice is sorted.
- **In the depth-first version: forgetting to reverse.** Example 2 then gives `"fnreh"`.

## 12. Pattern recognition

**The pattern:** find the rules "a before b" that are hidden in the data, then sort topologically. The graph is not given. Building it is the real task.

**Signals in the problem statement:**

- Something is claimed to be sorted, and the order itself is unknown.
- "Return any valid order", and a special answer if there is none.
- Comparisons of two things that reveal one relation.
- A small set of things to be ordered, here at most 26 letters.

**Related problems in this list:**

- [[nc-verifying-an-alien-dictionary|Verifying An Alien Dictionary]]: the alphabet is given, and only the check remains.
- [[nc-course-schedule-ii|Course Schedule II]]: the same second step, with rules that are given directly.
- [[nc-build-matrix-with-conditions|Build Matrix With Conditions]]: two sets of rules and two sorts.
- [[cses-course-schedule-ii|Course Schedule II (CSES)]]: a topological order with a preference.
- [[nc-implement-trie|Implement Trie]]: another structure in which words share their beginnings.

**Takeaway:** in a sorted list, each pair of neighbours tells exactly one thing: what happened at the first difference.

## 13. 60-second revision card

**Key insight:** neighbouring words give at most one fact each, at the first position where they differ. The alphabet is a topological order of these facts.

**Invariant:** `waiting[y]` counts the different letters that must come before y and are not written yet.

**Complexity:** O(C + U²) time, O(U²) space, with C letters in the input and U ≤ 26 different ones.

**Code skeleton:**

```java title="Alien Dictionary with Kahn's algorithm"
import java.util.ArrayDeque;

class Solution {
    public String foreignDictionary(String[] words) {
        boolean[] occurs = new boolean[26];
        int letters = 0;
        for (String w : words) {
            for (char c : w.toCharArray()) {
                if (!occurs[c - 'a']) letters++;
                occurs[c - 'a'] = true;
            }
        }

        boolean[][] rule = new boolean[26][26];
        int[] waiting = new int[26];
        for (int i = 0; i + 1 < words.length; i++) {
            String a = words[i], b = words[i + 1];
            int shorter = Math.min(a.length(), b.length()), j = 0;
            while (j < shorter && a.charAt(j) == b.charAt(j)) j++;
            if (j == shorter) {
                if (a.length() > b.length()) return "";
                continue;
            }
            int x = a.charAt(j) - 'a', y = b.charAt(j) - 'a';
            if (!rule[x][y]) {
                rule[x][y] = true;
                waiting[y]++;
            }
        }

        ArrayDeque<Integer> free = new ArrayDeque<>();
        for (int c = 0; c < 26; c++) if (occurs[c] && waiting[c] == 0) free.add(c);
        StringBuilder order = new StringBuilder();
        while (!free.isEmpty()) {
            int x = free.remove();
            order.append((char) ('a' + x));
            for (int y = 0; y < 26; y++) if (rule[x][y] && --waiting[y] == 0) free.add(y);
        }
        return order.length() == letters ? order.toString() : "";
    }
}
```

**Main traps:**

- A longer word directly before its own beginning: return "".
- Only the first difference counts.
- Count each fact once.
- Letters without facts belong to the answer; fewer letters than expected means a cycle.

**What to say in one breath:** "I compare neighbouring words and take the first difference as a rule: this letter before that one. If there is no difference and the first word is longer, no alphabet works. Then I sort the letters topologically with counters, every rule counted once. If not all letters come out, the rules have a cycle, and I return the empty string. Linear in the size of the input."
