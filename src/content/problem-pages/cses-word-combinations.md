---
problemId: cses-word-combinations
title: Word Combinations
source: cses
sourceUrl: https://cses.fi/problemset/task/1731
difficulty: medium
patterns: [strings, trie, dynamic-programming]
relatedLessons: [a12-trie, a11-1d-dp, a11-memoization, a2-hashing, a1-strings-stringbuilder]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get a text and a list of words. The text is to be built by writing words one after the other. Each word may be used as often as you like. In how many different ways is that possible? Two ways are different if their sequences of words differ. Print the number modulo 10^9 + 7.

**Input:** the text, then k, then k lines with one word each. **Output:** one number.

**Example**

```text
ababc
4
ab
abab
c
cb
```

The output is `2`. The two ways are `ab + ab + c` and `abab + c`. The word `cb` is never used.

**What the problem statement guarantees**

- The text has n letters, 1 ≤ n ≤ 5000.
- There are k words, 1 ≤ k ≤ 10^5, and they are all different.
- The words have at most 10^6 letters in total.
- All letters are lowercase, a to z.
- Time limit 1 second, memory limit 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rest of the page stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Count the ways for the example by hand. Write below every position of the text how many ways there are to build the rest from there.
3. Find a solution that is correct, and work out how many steps it needs for the largest input.
4. Then look for the part of the work that is repeated.

> [!HINT] Hint 1: a small nudge
> Suppose you already used `ab` once, and the rest is `abc`. Does the number of ways to build the rest depend on how you got there?

> [!HINT] Hint 2: the kind of tool you need
> Compute one number for each position, from the end of the text to its beginning. Then the open question is how to find quickly all words that start at one position. Many words share a beginning, and you should not read it again for each of them.

> [!HINT] Hint 3: almost the whole plan
> Put the words into a tree of letters. Let `ways[i]` be the number of ways to build the text from position i on, with `ways[n] = 1`. For each i from the end, walk down the tree along the letters `text[i]`, `text[i+1]`, and so on. Whenever a word ends after the letter j, add `ways[j+1]`. Stop when the tree has no edge for the next letter.

**Check yourself before revealing the walkthrough**

- [ ] The example gives 2
- [ ] `aaaa` with the words `a`, `aa`, `aaa`, `aaaa` gives 8
- [ ] A text that cannot be built gives 0
- [ ] The number is reduced modulo 10^9 + 7 at every addition
- [ ] I can say how many steps the largest input needs, and how much memory

## 3. Interview script: understand the problem (≈3 min)

**Me:** I build the text from left to right out of words from the list. May I use a word several times?

**Interviewer:** Yes. In the example, `ab` is used twice.

**Me:** Does the order matter? With the words `a` and `aa` and the text `aaa`, are `a + aa` and `aa + a` two ways?

**Interviewer:** Yes, they are different sequences.

**Me:** So `aaa` has three ways, with `a + a + a`. Do I have to use the whole text, without gaps and without overlaps?

**Interviewer:** Yes.

**Me:** Can a word be longer than the text?

**Interviewer:** Nothing forbids it.

**Me:** Then it can never be used, but reading it must not cause trouble. Let me do the example from the end. From position 4, the rest is `c`: one way. From position 3, the rest is `bc`: no word starts with `b`, so zero. From 2, the rest is `abc`: `ab` and then `c`, one way. From 1, zero again. From 0, I can take `ab` and go on at 2, or `abab` and go on at 4. One plus one is two.

**Interviewer:** And the size of the input?

**Me:** A text of 5000 letters is small. A hundred thousand words are not. So the expensive part will be finding the words that fit at a position, not the counting.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5000 | About n² / 2 = 1.25 · 10^7 pairs of a start and an end. Looking at each pair once is fine. |
| k ≤ 10^5 | n · k = 5 · 10^8. Trying every word at every position is too much for one second. |
| Total length ≤ 10^6 | Reading every word once is cheap. A tree with one node per letter has at most 10^6 + 1 nodes. |
| Words are unique | I don't count a word twice by accident. One mark per word is enough. |
| Result modulo 10^9 + 7 | The true number can be huge. With the words `a` and `aa`, it passes 2^31 for a text of only 46 letters. |
| 1 second, 512 MB | The input must be read quickly, line by line and not with `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Words can be used again | After a word, all words are available again. So only the position matters. |
| The order counts | I count sequences. |
| The whole text must be covered | The only success is to arrive exactly at the end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each word is on its own line, without spaces | The format says so. I still cut off white space at the ends with `trim`, in case of a stray space or carriage return. |

### Edge cases I will keep in mind

- A text with one letter, which is a word (1) or not (0).
- Words that are longer than the text.
- The text is itself a word.
- No word fits at the end (`aab` with `a`), or at the beginning (`baa` with `a`).
- Every substring is a word: `aaaa` with `a`, `aa`, `aaa`, `aaaa`.
- A longer word leads into a dead end: `abcd` with `ab`, `cd`, `abc`.
- 5000 equal letters, where the number exceeds the modulus and the walks are long.

## 4. Think out loud: from first idea to best solution

> "I write the counting as a recursion. It solves the same rest again and again, so I compute one number per position. Then the recursion is no longer the problem, but the search for fitting words is. First I try every word, then I look up every substring, and at the end I walk down a tree that contains all words at once."

In this section, **n** is the length of the text, **k** the number of words, **S** the total length of all words, and **W** the length of the longest word that is not longer than the text.

All dry runs use the example: the text `ababc` and the words `ab`, `abab`, `c`, `cb`.

```text
position   0 1 2 3 4 5
text       a b a b c .        5 is the end: nothing is left
```

### Approach 1: Try every way to split (exponential)

#### What I say out loud

> "At position 0, I try every word. If it fits, I use it and solve the rest in the same way. When I arrive at the end, that's one way. It's correct, but the number of ways can double with each letter, and this counts them one by one."

#### Intuition

A way to build the text is a first word and then a way to build the rest. The rest is a smaller problem of the same kind. That is **[[a1-recursion|recursion]]**.

```mermaid title="Calls for ababc. The number is the position where the rest begins"
flowchart TD
    A["0: ababc"] -->|"ab"| B["2: abc"]
    A -->|"abab"| C["4: c"]
    B -->|"ab"| D["4: c"]
    D -->|"c"| E["5: end, 1 way"]
    C -->|"c"| F["5: end, 1 way"]
```

Notice that position 4 appears twice, once below each first word. The work below it is done twice as well.

#### Algorithm

`countWays(i)` is the number of ways to build the text from position i on.

1. If i = n, return 1. Nothing is left, and "use no more words" is one way.
2. For each word that fits at position i, add `countWays(i + length)`.
3. Return the sum modulo 10^9 + 7.

#### Why it is correct

Every way begins with exactly one first word. So the ways fall into groups by their first word, no way is in two groups, and none is left out. The group for one word has as many members as there are ways to build the rest behind it.

#### Dry run

| Call | Rest | Words that fit | Returns |
|---|---|---|---|
| 1. `countWays(0)` | ababc | ab, abab | 1 + 1 = 2 |
| 2. `countWays(2)` | abc | ab | 1 |
| 3. `countWays(4)` | c | c | 1 |
| 4. `countWays(5)` | (empty) | | 1 |
| 5. `countWays(4)` | c | c | 1 |
| 6. `countWays(5)` | (empty) | | 1 |

Calls 5 and 6 repeat calls 3 and 4.

#### Java code

```java title="Approach 1: try every way to split (only for small texts)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        String[] words = new String[k];
        for (int w = 0; w < k; w++) {
            words[w] = in.readLine().trim();
        }
        System.out.println(countWays(text, 0, words));
    }

    /** In how many ways can text[i..] be built from the words? */
    static int countWays(String text, int i, String[] words) {
        if (i == text.length()) {
            return 1;                            // nothing left to build: one way, use no more words
        }
        int ways = 0;
        for (String word : words) {
            if (text.startsWith(word, i)) {
                ways = (ways + countWays(text, i + word.length(), words)) % MOD;
            }
        }
        return ways;
    }
}
```

#### Time complexity

Exponential. If the text is n times the letter `a` and all of `a`, `aa`, `aaa`, … are words, there are 2^(n−1) ways and 2^n calls: 1024 calls for n = 10. With only the words `a` and `aa`, 30 letters already need 3,524,577 calls. In addition, each call goes through all k words.

#### Space complexity

**O(n)** for the recursion, one call per word that is in use. With words of one letter that is a depth of n.

#### The bridge to the next approach

> "The result of a call depends only on the position. How I got there does not matter. There are only n + 1 positions, so there are only n + 1 different results. I compute each one once and store it. If I go from the end to the beginning, the results I need are always there."

### Approach 2: One number per position, compare with every word (too slow)

#### What I say out loud

> "`ways[i]` is the number of ways to build the text from i on. I start with `ways[n] = 1` and go backwards. At each position I try all words. The counting is now cheap. But five thousand positions times a hundred thousand words are 5 · 10^8 comparisons of strings, and that is too much for one second."

#### Intuition

Storing the results of overlapping subproblems is called **[[a11-1d-dp|dynamic programming]]**. Here a subproblem is a suffix of the text, which is the part from some position to the end.

A word that fits at i with length len leads to position i + len. That is to the right of i. So we fill the array from right to left.

#### Algorithm

1. `ways[n] = 1`.
2. For i from n − 1 down to 0: for each word that fits at i, add `ways[i + length]`.
3. Print `ways[0]`.

`text.startsWith(word, i)` checks whether the word stands at position i. It returns `false` if the word is too long for the rest.

#### Why it is correct

It is the same sum as in Approach 1. When `ways[i]` is computed, all entries to its right are already final.

#### Dry run

| i | Words that fit | `ways[i]` |
|---|---|---|
| 5 | (end) | 1 |
| 4 | c, goes to 5 | 1 |
| 3 | none begins with b | 0 |
| 2 | ab, goes to 4 | 1 |
| 1 | none | 0 |
| 0 | ab, goes to 2; abab, goes to 4 | 1 + 1 = 2 |

There are 5 · 4 = 20 comparisons of a word with a position. Only 4 of them succeed.

#### Java code

```java title="Approach 2: one number per position, compare with every word"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int k = Integer.parseInt(in.readLine().trim());
        String[] words = new String[k];
        for (int w = 0; w < k; w++) {
            words[w] = in.readLine().trim();
        }
        System.out.println(compareEveryWord(text, words));
    }

    static int compareEveryWord(String text, String[] words) {
        int n = text.length();
        int[] ways = new int[n + 1];             // ways[i]: number of ways to build text[i..]
        ways[n] = 1;
        for (int i = n - 1; i >= 0; i--) {
            for (String word : words) {
                if (text.startsWith(word, i)) {  // false if the word is longer than the rest
                    ways[i] = (ways[i] + ways[i + word.length()]) % MOD;
                }
            }
        }
        return ways[0];
    }
}
```

#### Time complexity

**O(n · (k + S))**. At each position, every word is tried, and a comparison reads at most the letters of the word. For the largest input that is n · k = 5 · 10^8 tries. If the text and the words are all built from the same letter, the comparisons run through the whole words, and n · S = 5 · 10^9 letters is an upper bound for the comparisons.

#### Space complexity

**O(n)** for `ways`, plus the words from the input.

#### The bridge to the next approach

> "Most of these comparisons fail. At one position, only a few words can fit. I ask 'does this word fit?' for each word. I could ask in the other direction: 'is this piece of the text a word?' There are at most n pieces that start at i, and a hash set answers that question."

### Approach 3: Cut out pieces and look them up (too slow in the worst case)

#### What I say out loud

> "I put the words into a hash set. For each start and each end, I cut out the piece and ask the set. I skip lengths that no word has. The number of words is gone from the time. But cutting out a piece copies it, and the hash code reads it again. For long words that's a third factor."

#### Intuition

This is the usual solution of [[nc-word-break|Word Break]]. It is good if the words are short.

There cannot be many different lengths. Words with the lengths 1, 2, 3, … up to 1413 have 998,991 letters together, and one more length would pass 10^6. So at most 1413 lengths are worth checking at each position.

#### Algorithm

1. Read the words. Drop those longer than the text. Put the others into a set, and mark their lengths in `hasLength`.
2. `ways[n] = 1`. For i from n − 1 down to 0, and for each marked length that still fits: if the piece is in the set, add `ways[i + length]`.
3. Print `ways[0]`.

#### Why it is correct

A word fits at i exactly if the piece with its length, starting at i, is this word. All lengths that occur are tried. The words are unique, so each fitting word is counted once.

#### Dry run

The lengths that occur are 1, 2 and 4.

| i | Pieces looked up | In the set | `ways[i]` |
|---|---|---|---|
| 4 | c | c | `ways[5]` = 1 |
| 3 | b, bc | none | 0 |
| 2 | a, ab | ab | `ways[4]` = 1 |
| 1 | b, ba, babc | none | 0 |
| 0 | a, ab, abab | ab, abab | `ways[2] + ways[4]` = 2 |

11 lookups instead of 20 comparisons. The piece `ab` at position 0 is read three times: for `ab`, inside `abab`, and its first letter also for `a`.

#### Java code

```java title="Approach 3: cut out pieces and look them up in a hash set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int n = text.length();
        int k = Integer.parseInt(in.readLine().trim());
        Set<String> words = new HashSet<>();
        boolean[] hasLength = new boolean[n + 1];
        for (int w = 0; w < k; w++) {
            String word = in.readLine().trim();
            if (word.length() <= n) {            // a longer word can never be used
                words.add(word);
                hasLength[word.length()] = true;
            }
        }
        System.out.println(cutAndLookUp(text, words, hasLength));
    }

    static int cutAndLookUp(String text, Set<String> words, boolean[] hasLength) {
        int n = text.length();
        int[] ways = new int[n + 1];             // ways[i]: number of ways to build text[i..]
        ways[n] = 1;
        for (int i = n - 1; i >= 0; i--) {
            for (int length = 1; i + length <= n; length++) {
                if (hasLength[length] && words.contains(text.substring(i, i + length))) {
                    ways[i] = (ways[i] + ways[i + length]) % MOD;
                }
            }
        }
        return ways[0];
    }
}
```

#### Time complexity

Let D be the number of different word lengths. There are at most n · D lookups, and each reads the whole piece: **O(S + n · D · W)** expected, with well spread hash codes. For the words `a`, `aa`, … up to 1413 letters and a text of 5000 times `a`, that is 6.07 · 10^6 lookups, but the pieces have 4.05 · 10^9 letters together. That is too much for one second.

With short words it is fast. The one official test that this site has uses words of at most 4 letters, and this program solves it.

#### Space complexity

**O(S)** for the set, O(n) for the two arrays.

#### The bridge to the next approach

> "At one position I look up `a`, then `ab`, then `abab`, and I start from the first letter each time. But `ab` is `a` with one more letter. If I remember where I was in the dictionary after `a`, I only have to follow one letter more. And if no word begins with `ab`, I can stop at once. A tree of letters gives me exactly this place to stand on."

### Approach 4: One number per position, and a trie in arrays (recommended)

#### What I say out loud

> "I put all words into a trie. For each position i, from the right to the left, I start at the root and follow the letters of the text. Each time I stand on a node where a word ends, I add the number of ways behind this word. When there is no edge for the next letter, no longer word can fit, and I stop. That is one step per letter, so at most n² / 2 steps in total, about twelve million. The trie can have a million nodes, so I store it in arrays and not in objects."

#### Intuition

A **[[a12-trie|trie]]** is a tree with a letter on every edge. A node stands for a beginning of a word. The trie for the example, with a double border where a word ends:

```mermaid title="The trie for ab, abab, c, cb. Nodes have the numbers from the code"
flowchart TD
    R(("0")) -->|a| N1["1: a"]
    N1 -->|b| N2[["2: ab"]]
    N2 -->|a| N3["3: aba"]
    N3 -->|b| N4[["4: abab"]]
    R -->|c| N5[["5: c"]]
    N5 -->|b| N6[["6: cb"]]
```

One walk from the root finds **all** words that start at a position, the short ones on the way to the long ones. Here is the walk for i = 0:

```text
text        a     b     a     b     c
node     0  1  ,  2  ,  3  ,  4  ,  no edge: stop
                  |           |
             word ab     word abab
          add ways[2]    add ways[4]
```

**Arrays in place of objects.** Node v has 26 possible edges. They are stored in one long `int` array, at the places 26 · v to 26 · v + 25. The entry is the number of the child, or 0 for "no edge". 0 is free for this purpose, because the root is node 0 and no edge leads to the root. For 10^6 letters, the array has about 2.6 · 10^7 entries, which is 104 MB. That is within the limit of 512 MB, and the program creates one large object, not a million small ones.

#### Algorithm

1. Read the text and the words. Add up the lengths of the words.
2. Create `next` with 26 · (letters + 1) entries and `isEnd` with letters + 1 entries. Insert every word: follow the edges, create a new node number where the entry is 0, and mark the last node.
3. `ways[n] = 1`.
4. For i from n − 1 down to 0: start at the root. For j from i on, follow the edge for `text[j]`. If there is none, stop. If a word ends at the node, add `ways[j + 1]`, modulo 10^9 + 7.
5. Print `ways[0]`.

#### Why it is correct

**Invariant 1:** in the walk that starts at i, after the letter j, the current node stands for the piece from i to j. It exists exactly if some word begins with this piece.

- So `isEnd` at this node means that the piece is a word. Each fitting word is met exactly once, when j is its last letter.
- If the edge is missing, no word begins with this piece. A longer piece begins with it too, so nothing is missed by stopping.

**Invariant 2:** when i is handled, `ways[i + 1]` to `ways[n]` are final. The sum for i uses only these.

**The 25-second version to say to the interviewer:**

> "Sort the ways to build the rest by their first word. For each word that fits at i, the rest behind it can be built in `ways` of that position, and I have computed that already, since I go from right to left. The walk in the trie finds exactly the words that fit at i, because each node is one more letter of the text. When there is no edge, no word can go on like this."

#### Dry run

| i | j | Letter | Node | Word ends? | Added | `ways[i]` |
|---|---|---|---|---|---|---|
| 4 | 4 | c | 5 | yes, c | `ways[5]` = 1 | 1 |
| 3 | 3 | b | no edge | | | 0 |
| 2 | 2 | a | 1 | no | | |
| | 3 | b | 2 | yes, ab | `ways[4]` = 1 | |
| | 4 | c | no edge | | | 1 |
| 1 | 1 | b | no edge | | | 0 |
| 0 | 0 | a | 1 | no | | |
| | 1 | b | 2 | yes, ab | `ways[2]` = 1 | |
| | 2 | a | 3 | no | | |
| | 3 | b | 4 | yes, abab | `ways[4]` = 1 | |
| | 4 | c | no edge | | | 2 |

11 steps, and each step reads one letter. The array at the end is `[2, 0, 1, 0, 1, 1]`.

#### Java code

```java title="Approach 4: one number per position, with a trie in arrays (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int n = text.length();
        int k = Integer.parseInt(in.readLine().trim());
        String[] words = new String[k];
        int letters = 0;
        for (int w = 0; w < k; w++) {
            words[w] = in.readLine().trim();
            letters += words[w].length();
        }

        // The trie in two arrays. Node 0 is the root, and no edge leads back to it, so 0 means "no edge".
        int[] next = new int[26 * (letters + 1)];       // edge c of node v is next[26 * v + c]
        boolean[] isEnd = new boolean[letters + 1];
        int nodes = 1;
        for (String word : words) {
            int node = 0;
            for (int i = 0; i < word.length(); i++) {
                int edge = 26 * node + word.charAt(i) - 'a';
                if (next[edge] == 0) {
                    next[edge] = nodes++;
                }
                node = next[edge];
            }
            isEnd[node] = true;
        }

        int[] ways = new int[n + 1];                    // ways[i]: number of ways to build text[i..]
        ways[n] = 1;
        for (int i = n - 1; i >= 0; i--) {
            int node = 0;
            int sum = 0;
            for (int j = i; j < n; j++) {
                node = next[26 * node + text.charAt(j) - 'a'];
                if (node == 0) {
                    break;                              // no word starts with text[i..j]
                }
                if (isEnd[node]) {
                    sum += ways[j + 1];                 // both are below MOD, so the sum fits in an int
                    if (sum >= MOD) {
                        sum -= MOD;
                    }
                }
            }
            ways[i] = sum;
        }
        System.out.println(ways[0]);
    }
}
```

#### Time complexity

Building the trie costs **O(S)**, one step per letter. Java also has to fill the array `next` with zeros, 26 · (S + 1) entries. For each start, the walk ends after at most W + 1 letters. So the total is **O(26 · S + n · W)**, and never more than n(n + 1)/2 = 12,502,500 steps for the walks. That maximum is reached if the text of 5000 times `a` is itself a word. By the rough guide of 10^8 simple steps per second, everything together fits well into one second.

Reading with `BufferedReader` matters here. There can be 10^5 lines, and `Scanner` examines each token with much more overhead.

#### Space complexity

**O(26 · S + n)**: 104 MB for `next`, 1 MB for `isEnd`, 20 KB for `ways`, plus the words. There is no recursion.

## 5. Comparison table

n = length of the text, k = number of words, S = total length of the words, W = longest word that is not longer than the text, D = number of different word lengths (at most 1413).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every way to split | exponential, up to 2^n calls | same | O(n) recursion |
| 2. Compare with every word | O(n · k) if most words fail early | O(n · (k + S)) | O(n) |
| 3. Look up pieces | O(S + n · D · W) | more if many hash codes collide | O(S + n) |
| 4. Trie in arrays | O(26 · S + n · W) | same, walks at most n(n + 1)/2 steps | O(26 · S + n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every way to split | Shows the structure of the problem | Exponential | As the first idea, and for tests |
| 2. Compare with every word | Short, no extra structure | 5 · 10^8 tries at the limits | Few words |
| 3. Look up pieces | Library classes only | Reads long pieces again and again | Short words |
| 4. Trie in arrays | Each step reads one letter, no hashing | 104 MB at the limits, some index arithmetic | Here |

## 6. Which solution to give, and when to stop optimizing

Give Approach 4. The way to it matters: first the counting with one number per position, then the question of how to find the fitting words. These are two separate ideas. If you mix them, the explanation gets hard to follow.

It is fast enough by a wide margin. It is not the best possible time in theory. If the longest words are nearly as long as the text, the walks are quadratic, and an automaton for all words at once can do better (see section 10). For n = 5000 that is not needed, so stop here.

In a normal interview with short words and a small dictionary, Approach 3 is a perfectly good answer. Say what the limits are at which it becomes slow.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all words first and add up their lengths. Then I know how large the arrays have to be."

> "Node 0 is the root. No edge ever leads to it, so 0 can mean 'no edge'. New nodes get the numbers from 1 on."

> "The number of nodes is at most the number of letters plus one. The plus one is the root. I use it in both arrays."

> "Now the counting, from right to left. `ways[n]` is 1: if nothing is left, there is one way, the empty one."

> "The inner loop follows the text down the tree. First I move, then I check for 0, then for the end of a word."

> "Both numbers in the addition are below the modulus, so the sum is below 2 · 10^9 + 14. That still fits in an `int`, whose maximum is 2,147,483,647. One subtraction is enough, and I need no division."

### Testing out loud

**The example:** as in the dry run. `ways` = `[2, 0, 1, 0, 1, 1]`, the output is 2.

**One letter:** text `a`, word `a`: node 1 is the end of a word, `ways[1]` = 1, output 1. Text `a`, word `b`: no edge, output 0.

**A word longer than the text:** text `ab`, word `abc`. The walk from 0 ends with the text at the node `ab`, which is not the end of a word. Output 0. No index goes out of range, because j stops at n.

**The text is a word:** text `abc`, word `abc`. From 2 and 1 there is no edge. From 0, the word ends at the last letter and adds `ways[3]` = 1. Output 1.

**Nothing fits at the end:** text `aab`, word `a`. `ways[2]` = 0, so `ways[1]` = 0 and `ways[0]` = 0. The word `a` fits at 0 and at 1, but leads nowhere.

**Nothing fits at the beginning:** text `baa`, word `a`. `ways` = `[0, 1, 1, 1]`, output 0.

**Every piece is a word:** text `aaaa`, words `a` to `aaaa`. `ways` from right to left: 1, 1, 2, 4, 8. Output 8 = 2³. There are three gaps between the letters, and each one is cut or not.

**A longer word leads into a dead end:** text `abcd`, words `ab`, `cd`, `abc`. From 0, `ab` adds `ways[2]` = 1 and `abc` adds `ways[3]` = 0. Output 1.

**5000 equal letters:** with the words `a` and `aa`, the numbers are the Fibonacci numbers modulo 10^9 + 7. The program prints 419609281, the same as a loop that computes them directly.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Reuse, order, whole text, limits |
| Recursion and one number per position | 6 min | The sentence for `ways[i]`, the end value 1, the direction |
| Costs of finding words | 4 min | Every word, then every piece, with numbers |
| Trie | 5 min | Drawing, one walk finds all words at a position |
| Code | 12 min | Reading, trie in arrays, the double loop |
| Trace | 4 min | The example from right to left |
| Complexity | 4 min | n²/2 steps, 104 MB |
| Follow-ups | the rest, about 7 min | Longer text, fewest words |

**Where the time should go:** the definition of `ways[i]`. If that sentence is exact, the base case, the direction and the output follow from it.

**If you get stuck:**

1. Write the recursion of Approach 1. Its parameter tells you what the array index has to be.
2. If the arrays for the trie are confusing, write a class `Node` with 26 references first. The logic is the same. Change it afterwards.
3. If the output is 0 for everything, look at `ways[n]` and at the direction of the outer loop.

## 9. Interviewer challenges

### About correctness

#### Why is `ways[n]` equal to 1 and not 0?

**What they are testing:** whether you understand the base case or have memorised it.

**How to reason:** look at the last word of a way.

**What I say:** "`ways[n]` counts the ways to build an empty rest. There is one: take no more words. If a word ends exactly at the end of the text, it adds `ways[n]`, and that must count as one complete way. With 0, every sum would be 0."

**Nuance:** I ran the version without this line. It prints 0 for the example.

#### Do you count a way twice if a short word is the beginning of a longer one?

**What they are testing:** the argument that the cases do not overlap.

**How to reason:** group the ways by their first word.

**What I say:** "No. `ab` and `abab` are different first words, so the ways behind them are different sequences. In the example they give `ab + ab + c` and `abab + c`. Both spell the same text, but the question is about the words that are used."

**Nuance:** it would go wrong if the same word were in the list twice and I counted per list entry, as Approach 2 does. The statement excludes that. The trie would count it once anyway.

### About the choice of tools

#### Your hash set was O(1) per lookup. Why is the trie faster?

**What they are testing:** whether you know what a hash lookup costs for strings.

**How to reason:** count letters, not lookups.

**What I say:** "The lookup is constant only after the hash code is known. To compute it, every letter of the piece is read, and `substring` copies it before that. For the pieces that start at one position, this is 1 + 2 + 3 and so on. The trie reads one new letter per step, because the node remembers the rest."

**Nuance:** a rolling hash removes this factor too. With hashes of all prefixes of the text, the hash of any piece takes constant time. Then there are at most n · D lookups, with D ≤ 1413. The price is a small chance of a wrong match, unless you compare the letters on a hit.

#### Why arrays and not node objects?

**What they are testing:** a feeling for memory in Java.

**How to reason:** a million nodes, each with an array of 26 references.

**What I say:** "The entries are the same, 26 of four bytes per node, about 104 MB. With objects, there is also a header for each array and a small object for each node. That's two million objects for the garbage collector. By the measurement in our lesson, it would be 140 to 150 MB. It would still fit into 512 MB, but one flat array is created at once and needs no pointers to follow."

**Nuance:** the four bytes per reference are how a typical 64-bit JVM with compressed references does it, not a promise of the language.

## 10. Follow-up questions the interviewer might ask

**"Only say whether the text can be built."**
Store a `boolean` per position, and stop a walk at the first word that leads to a `true`. Same worst case. That is [[nc-word-break|Word Break]].

**"Return the smallest number of words that build the text."**
Replace the sum by a minimum: `best[i]` = 1 + the smallest `best[j + 1]` over all fitting words, with `best[n] = 0` and "infinity" for impossible. Same time and space.

**"Print all ways."**
First compute which positions can reach the end, then build the ways recursively and only through such positions. The output can be exponential, so no program can be fast for all inputs. See [[nc-word-break-ii|Word Break II]].

**"The text has 10^6 letters."**
Walks of length W from every position are too slow then. Build the Aho–Corasick automaton: the trie plus, for each node, a link to its longest proper suffix that is also in the trie. Go over the text once, and at each position follow the links to all words that end there. At most 1413 words can end at one position, because they all have different lengths. O(26 · S + n · D) in the worst case, usually far less.

**"Each word may be used at most once."**
Then the position is not enough to describe the rest, since it matters which words are gone. In general this needs a set of used words in the state, which is only possible for few words.

## 11. Common mistakes: reasoning and implementation

Every result below comes from running the mistake.

### Reasoning mistakes

- **Looking at the recursion only.** Storing the results brings the calls down to n + 1. If you then try all 10^5 words in each, the program is still too slow.
- **Taking the first word that fits.** If the walk stops at the first end of a word, the example gives 1: `abab` is never found, because `ab` ends the walk.
- **Calling `contains(text.substring(…))` a constant step.** It reads the whole piece.

### Implementation mistakes

> [!MISTAKE] Filling `ways` from left to right with this definition
> The sum for i reads entries to the right of i. If they are not computed yet, they are 0. The example prints 0. You can go from left to right, but then `ways[i]` must mean "the number of ways to build the first i letters", and each fitting word pushes its value forward.

> [!MISTAKE] Not stopping at a missing edge
> The entry 0 means "no edge", but 0 is also the number of the root. If the walk goes on, it starts again at the root in the middle of the text. For the text `bab` and the words `ab`, `b`, the output is 2. The right answer is 1, `b + ab`.

- **No modulus.** With `a` and `aa` and 45 letters, the program prints 1836311903 instead of 836311896. With 47 letters the `int` overflows, and it prints 512559680.
- **Ignoring the end marks.** For the text `ab` and the only word `abc`, the output is 1 instead of 0.
- **Arrays without a place for the root.** With `letters` instead of `letters + 1` nodes, the text `ab` with the word `ab` ends in an `ArrayIndexOutOfBoundsException`.

## 12. Pattern recognition

**The pattern:** dynamic programming over positions of a text, with a trie to find all words that start at a position.

**Signals in the problem statement:**

- A text is cut into pieces from a given list, and the question is "how many ways", "is it possible" or "what is the best".
- Pieces can be used again, so only the position matters.
- The list is large, but its total length is limited. That limit points to a structure with one node per letter.

**Related problems in this list:**

- [[nc-word-break|Word Break]]: the same splits, only yes or no.
- [[nc-extra-characters-in-a-string|Extra Characters in a String]]: the same walk, but letters may be left out and the best result is wanted.
- [[nc-implement-trie|Implement Trie]]: the tree, step by step.
- [[cses-coin-combinations-i|Coin Combinations I]]: ordered sums instead of ordered words, with the same recurrence over sizes.
- [[nc-decode-ways|Decode Ways]]: pieces of length 1 or 2, so no dictionary is needed.

**Takeaway:** separate the two questions. "How many ways from here?" is one number per position. "Which words fit here?" is one walk in a trie.

## 13. 60-second revision card

**Key insight:** the number of ways to build the rest depends only on the position. One walk from the root of a trie finds all words that start there.

**Invariant:** when i is handled, all `ways` to its right are final. In the walk, the node stands for the piece from i to j.

**Complexity:** O(26 · S + n · W), with at most 12.5 million steps for the walks. 104 MB for the trie at the limits.

**Code skeleton:**

```java title="Word Combinations, compact"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String text = in.readLine().trim();
        int n = text.length(), k = Integer.parseInt(in.readLine().trim()), letters = 0, nodes = 1;
        String[] words = new String[k];
        for (int w = 0; w < k; w++) letters += (words[w] = in.readLine().trim()).length();

        int[][] next = new int[26][letters + 1];                // 0 = no edge
        boolean[] isEnd = new boolean[letters + 1];
        for (String word : words) {
            int node = 0;
            for (char ch : word.toCharArray()) {
                if (next[ch - 'a'][node] == 0) next[ch - 'a'][node] = nodes++;
                node = next[ch - 'a'][node];
            }
            isEnd[node] = true;
        }
        long[] ways = new long[n + 1];
        ways[n] = 1;                                            // the empty rest: one way
        for (int i = n - 1; i >= 0; i--) {
            int node = 0;
            for (int j = i; j < n && (node = next[text.charAt(j) - 'a'][node]) != 0; j++) {
                if (isEnd[node]) ways[i] = (ways[i] + ways[j + 1]) % 1_000_000_007;
            }
        }
        System.out.println(ways[0]);
    }
}
```

**Main traps:**

- `ways[n] = 1`, and go from right to left.
- Do not stop at the first word. Do stop at a missing edge.
- Reduce modulo 10^9 + 7 at every addition.
- One extra node for the root.

**What to say in one breath:** "`ways[i]` counts the ways to build the text from i on. I fill it from the right. For each i, I walk down a trie of all words along the text, and at each end of a word I add the number behind it. The walk stops when no word goes on. That is at most n squared over two steps, whatever the number of words is."
