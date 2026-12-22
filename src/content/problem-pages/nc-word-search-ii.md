---
problemId: nc-word-search-ii
title: Word Search II
source: neetcode
sourceUrl: https://leetcode.com/problems/word-search-ii/
difficulty: hard
patterns: [trie, backtracking, dfs, pruning]
relatedLessons: [a9-grid-search, a12-trie, a9-pruning, a8-dfs, a2-hashing]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a grid of letters and a list of different words. Return all words that can be read in the grid.

To read a word, start at any cell. Each next letter must be in a cell directly above, below, left or right of the one before. Within one word, no cell may be used twice. Different words may use the same cells.

**Example 1**

- Input: `board = [["o","a","a","n"], ["e","t","a","e"], ["i","h","k","r"], ["i","f","l","v"]]`, `words = ["oath","pea","eat","rain"]`
- Output: `["eat","oath"]`
- Why: `oath` starts at the top left corner, goes right to `a`, down to `t`, down to `h`. `eat` starts at the `e` at the right edge and goes left twice. There is no `p` for `pea`, and the only neighbours of the `r` are `e`, `k` and `v`, so `rain` fails, too.

**Example 2**

- Input: `board = [["a","b"], ["c","d"]]`, `words = ["abcb"]`
- Output: `[]`
- Why: `b` and `c` touch only at a corner. There is also only one `b`.

**What the problem statement guarantees**

- The grid has m rows and n columns, with 1 ≤ m, n ≤ 12.
- There are between 1 and 3 · 10^4 words, each with 1 to 10 letters.
- Everything is in lowercase letters. All words are different.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The rest of the page stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw the grid with the rows `oat` and `aeh`. Look for `oat`, `oath`, `eat` and `tea` with a pencil.
3. Write down which steps you did twice, once for `oat` and once for `oath`.
4. First get a version that is correct for one word. Then think about thirty thousand words.

> [!HINT] Hint 1: a small nudge
> Searching for each word on its own starts from zero every time. What do the searches for `oat` and `oath` have in common?

> [!HINT] Hint 2: the kind of tool you need
> Turn it around. Walk through the grid once, and ask at every step: does any word begin with the letters on my path? A tree of letters, built from all words, answers this in one step.

> [!HINT] Hint 3: almost the whole plan
> Put all words into the tree and store each word at the node where it ends. Start at every cell. Move in the grid and in the tree at the same time, and stop when the tree has no edge for the letter. When you reach a node with a word, report it and delete it from the node, then go on. Mark the cells of the current path, and restore them on the way back. When a node has no children left, cut it off.

**Check yourself before revealing the walkthrough**

- [ ] `oat` and `oath` are both found, although one is the beginning of the other
- [ ] A word that can be read in several places is reported once
- [ ] The grid looks the same after the call as before
- [ ] 144 equal letters, with the words `a`, `aa`, … up to 10 letters, are no problem

## 3. Interview script: understand the problem (≈4 min)

**Me:** For one word, this is the usual path search: four neighbours, no cell twice. Now I have a list. May two different words use the same cell?

**Interviewer:** Yes. The rule is only for one word.

**Me:** If a word can be read in two places, do I report it twice?

**Interviewer:** Once. The answer is a list of different words.

**Me:** In which order?

**Interviewer:** Any order.

**Me:** Can one word be the beginning of another?

**Interviewer:** Yes, why not?

**Me:** I ask because then I can't stop when I find a word. Let me try a small grid.

> `o a t`
>
> `a e h`

**Me:** The words are `oat`, `oath`, `eat`, `tea`. From the `o`, I go down to the `a`. Next to it is an `e`, and no word goes on like that. Back. From the `o` to the right, `a`, then `t`: that's `oat`. I don't go back yet, because below the `t` is an `h`: `oath`. From the `e`, up to `a`, right to `t`: `eat`. For `tea`, I start at the `t`. Its neighbours are `a` and `h`, and no `e`. So three words.

**Interviewer:** How large do you expect the list to be?

**Me:** You tell me. If it's three words, I search for each. If it's thousands, I don't want to walk through the grid thousands of times.

**Interviewer:** Up to thirty thousand.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| m, n ≤ 12 | At most 144 starting cells. |
| Words have at most 10 letters | A path has at most 10 cells. From one start, there are at most 4 · 3^8 = 26,244 paths of this length, because after the first step one direction leads back. |
| Up to 30,000 words | The number of words is the largest factor. It should not multiply the work in the grid. |
| Total length at most 300,000 letters | A tree with one node per letter fits in memory. |
| Lowercase letters | A character like `#` can serve as a mark. 26 children per node. |
| Words are different | One place per word in the tree is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each word is reported once | I need a set, or I delete a word when it is found. |
| Any order | I can report words as I find them. |
| A word can begin another word | The search goes on after a find. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may write into the grid during the search if I restore it | It saves a second grid for the marks. If the grid is shared with other threads, I use a separate `boolean` array. |

### Edge cases I will keep in mind

- A grid with one cell.
- A word that would need a cell twice: `aaa` in `aa`.
- One word is the beginning of another: `oat` and `oath`, or `oat` and `oats` where only the first is there.
- A word that can be read in several places: `ab` in `aba`.
- Two letters that touch only at a corner.
- A path that fails and releases cells that the right path needs.
- A grid with one column.
- 144 equal letters.

## 4. Think out loud: from first idea to best solution

> "I know the search for one word, so I run it for each word. That repeats a lot. Then I turn it around: one walk through the grid for all words, and a set of prefixes tells me when to stop. The set is asked for a longer and longer text, so I replace it by a trie and move down with the path. And finally I remove from the trie what is already found."

In this section, **K** is the number of words, **L** the length of the longest word, and **S** the total length of all words.

All dry runs use the grid with the rows `oat` and `aeh` and the words `oat`, `oath`, `eat`, `tea`. Cells are written as (row, column). Directions are tried in the order up, down, left, right.

### Approach 1: Search for each word on its own (too slow)

#### What I say out loud

> "For one word, I try every start and go to the neighbours as long as the letters fit. I mark cells on the path and restore them when I go back. For the list, I do this for each word. That's correct. With thirty thousand words, the grid is searched thirty thousand times."

#### Intuition

This is [[nc-word-search|Word Search]], repeated. That page explains the search with marks in detail. In short: the helper answers "can the word from letter i on be read, starting at this cell?". It checks the letter, marks the cell with `#`, tries the four neighbours, and writes the letter back. This is **[[a9-grid-search|backtracking]]**: choose a cell, go on, undo the choice.

The grid during the search for `oat`:

```text
start (0,0)   (1,0) is an a   no t next to it   (0,1) is an a   (0,2) is a t
              mark it         restore (1,0)     mark it         found

# a t         # a t           # a t             # # t           # # t
a e h         # e h           a e h             a e h           a e h
```

In the third picture, the `a` at (1, 0) is back. Afterwards the search tries the other `a`. The last letter of the word is not marked, since nothing comes after it.

#### Algorithm

1. For each word: start the search at every cell until one succeeds.
2. In the search: outside, wrong letter or `#`: `false`. Last letter: `true`.
3. Otherwise mark the cell, try the four neighbours with i + 1, restore the cell, and return the result.

#### Why it is correct

For each word, all paths that spell it are tried, and a cell of the current path can't be used again because of the mark. Each word is searched once, so it is reported at most once.

#### Dry run

| Word | Successful path, or why it fails | Calls |
|---|---|---|
| oat | (0,0), (0,1), (0,2). First the dead end (0,0), (1,0) | 13 |
| oath | the same dead end, then (0,0), (0,1), (0,2), (1,2) | 15 |
| eat | (1,1), (0,1), (0,2) | 10 |
| tea | the t at (0,2) has no e next to it | 10 |

48 calls. Of the 15 calls for `oath`, the first 13 look at the same cells as the 13 calls for `oat`.

#### Java code

```java title="Approach 1: search for each word on its own"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<String> findWords(char[][] board, String[] words) {
        List<String> found = new ArrayList<>();
        for (String word : words) {
            if (exists(board, word)) {
                found.add(word);
            }
        }
        return found;
    }

    private static boolean exists(char[][] board, String word) {
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                if (searchWord(board, r, c, word, 0)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Can word[i..] be read from (r, c) on, without the marked cells? */
    private static boolean searchWord(char[][] board, int r, int c, String word, int i) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] != word.charAt(i)) {
            return false;
        }
        if (i == word.length() - 1) {
            return true;
        }
        char letter = board[r][c];
        board[r][c] = '#';
        boolean fits = false;
        for (int s = 0; s < 4 && !fits; s++) {
            fits = searchWord(board, r + STEPS[s][0], c + STEPS[s][1], word, i + 1);
        }
        board[r][c] = letter;
        return fits;
    }
}
```

#### Time complexity

**O(K · m · n · 3^L)** in the worst case: for each word and each start, up to four directions at first and three after that. If the letters differ early, a search costs little more than one look at each cell, about 144 calls. With 30,000 words that is some millions, which is fine.

The bad case is a grid of equal letters. For 144 times `a` and the word `aaaaaaabbb`, I counted 452,368 calls. There are 16,900 different words of the form "seven a's, a letter that is not a, and two more letters", and each one needs the same number. That is 7.6 · 10^9 calls.

#### Space complexity

**O(L)** for the recursion, at most 10 calls deep. The marks are in the grid. The result list is the output and does not count.

#### The bridge to the next approach

> "All these words begin with the same seven letters, and I walk the same paths for each of them. The walk through the grid is the same, only the word changes. So I walk once, and compare the path with all words at the same time. What do I need to know at each step? Whether any word begins with the letters so far. If I store all beginnings in a set, that's a lookup."

### Approach 2: One walk, with a set of all prefixes

#### What I say out loud

> "I put all beginnings of all words into a set. Then I start at each cell and extend the path in all directions, as long as its letters are in that set. If the letters are also a whole word, I add it to the result. The result is a set as well, because a word can turn up in several places."

#### Intuition

In Approach 1 the word tells the search where to go. Here the grid leads, and the words only say when to stop. The words `oat`, `oath`, `eat`, `tea` have ten different beginnings:

`o`, `oa`, `oat`, `oath`, `e`, `ea`, `eat`, `t`, `te`, `tea`

A path that spells anything else can never become one of the words.

```mermaid title="The walk from (0,0). Each box shows the cell and the text of the path"
flowchart TD
    A["(0,0): o"] -->|"down"| B["(1,0): oa"]
    A -->|"right"| C["(0,1): oa"]
    B -->|"right"| B1["(1,1): oae, no beginning: stop"]
    C -->|"down"| C1["(1,1): oae, no beginning: stop"]
    C -->|"right"| D["(0,2): oat, a word"]
    D -->|"down"| E["(1,2): oath, a word"]
    E -->|"left"| E1["(1,1): oathe, no beginning: stop"]
```

Steps out of the grid and steps to marked cells are left out. Notice that the walk goes on below `oat`, although a word was found there, and that both ways to `oa` are tried.

#### Algorithm

1. Put all words into `wordSet` and all their beginnings into `prefixes`.
2. For each cell: `extend(cell, "")`.
3. `extend(cell, text)`: outside or marked: stop. Append the letter of the cell. If the new text is not in `prefixes`, stop.
4. If it is in `wordSet`, add it to `found`.
5. Mark the cell, extend to the four neighbours, restore the cell.

#### Why it is correct

- **Only words from the grid:** a text is added only if it is a word and was spelled by a path of neighbouring, different cells.
- **No word is missed:** take a path that spells a word. Every beginning of it is in `prefixes`, so the walk never stops on this path before its end.
- **No word twice:** `found` is a set.

#### Dry run

These are all lookups in `prefixes`. Calls that end outside or at a mark are left out.

| Start | Texts, in this order |
|---|---|
| (0,0) | o, oa by (1,0), oae ✗, oa by (0,1), oae ✗, **oat**, **oath**, oathe ✗ |
| (0,1) | a ✗ |
| (0,2) | t, th ✗, ta ✗ |
| (1,0) | a ✗ |
| (1,1) | e, ea by (0,1), eao ✗, **eat**, eath ✗, ea by (1,0), eao ✗, eh ✗ |
| (1,2) | h ✗ |

The mark ✗ means: not a beginning of any word. Bold: a word. There are 46 calls and 22 lookups. The steps `o`, `oa` are now walked once for `oat` and `oath` together.

#### Java code

```java title="Approach 2: one walk, with a set of all prefixes"
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

class Solution {
    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<String> findWords(char[][] board, String[] words) {
        Set<String> wordSet = new HashSet<>(List.of(words));
        Set<String> prefixes = new HashSet<>();
        for (String word : words) {
            for (int end = 1; end <= word.length(); end++) {
                prefixes.add(word.substring(0, end));
            }
        }
        Set<String> found = new LinkedHashSet<>();           // a set: a word can be read in several places
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                extend(board, r, c, "", wordSet, prefixes, found);
            }
        }
        return new ArrayList<>(found);
    }

    /** Adds the cell (r, c) to the path that spells text, and goes on while some word can still fit. */
    private static void extend(char[][] board, int r, int c, String text,
                               Set<String> wordSet, Set<String> prefixes, Set<String> found) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] == '#') {
            return;
        }
        String longer = text + board[r][c];
        if (!prefixes.contains(longer)) {
            return;                                          // no word starts like this
        }
        if (wordSet.contains(longer)) {
            found.add(longer);
        }
        char letter = board[r][c];
        board[r][c] = '#';
        for (int[] step : STEPS) {
            extend(board, r + step[0], c + step[1], longer, wordSet, prefixes, found);
        }
        board[r][c] = letter;
    }
}
```

#### Time complexity

Building the sets costs O(S · L), since each beginning is copied. The walk visits at most O(m · n · 3^L) paths, and each step builds a text and its hash code, up to L letters. Together **O(S · L + m · n · 3^L · L)** expected, if the hash codes spread well. K no longer multiplies the search. For the 144 equal letters and words with 7 leading a's, there are 7,534,800 calls for all words together.

#### Space complexity

**O(S · L)** letters for the beginnings, at most 300,000 entries. The recursion is at most L + 1 calls deep, and each waiting call holds its text.

#### The bridge to the next approach

> "After `oat`, I look up `oath` from scratch. The set doesn't know that I was at `oat` a moment ago. I have the same waste on the storage side: `o`, `oa`, `oat`, `oath` are stored as four separate texts. If I store them as a tree, `oath` is one step below `oat`. Then the walk in the grid and the walk in the tree go side by side."

### Approach 3: Walk through the grid and a trie together

#### What I say out loud

> "I build a trie from the words. The search gets a cell and the tree node of the path so far. It looks for the child with the letter of the cell. If there's no such child, no word goes on like this, and I return. If a word ends at the child, I report it. I store the word itself at that node, so I don't have to collect the letters. And I set it to `null` after the report, so it is reported once."

#### Intuition

A **[[a12-trie|trie]]** has one node for each beginning of a word, and one letter on each edge. [[nc-implement-trie|Implement Trie]] builds it step by step. For our words, with a double border where a word is stored:

```mermaid title="The trie for oat, oath, eat, tea"
flowchart TD
    R(("root")) -->|o| O["o"]
    O -->|a| OA["oa"]
    OA -->|t| OAT[["oat"]]
    OAT -->|h| OATH[["oath"]]
    R -->|e| E["e"]
    E -->|a| EA["ea"]
    EA -->|t| EAT[["eat"]]
    R -->|t| T["t"]
    T -->|e| TE["te"]
    TE -->|a| TEA[["tea"]]
```

The search has two fingers: one on the grid, one in the trie. Both move by one step at a time. Here is the start at (0, 0), with the grid at each important moment:

```text
o            oa           back at o    oa           oat: found   oath: found
at (0,0)     at (1,0)     restore      at (0,1)     at (0,2)     at (1,2)
                          (1,0)

# a t        # a t        # a t        # # t        # # #        # # #
a e h        # e h        a e h        a e h        a e h        a e #
```

At (1, 0), the only free neighbour is the `e`, and the node `oa` has no edge `e`. So the search goes back and writes the `a` into (1, 0) again. After `oath`, all marks are removed one after the other, and the grid is `oat`, `aeh` again before the next start.

#### Algorithm

1. Build the trie. The node at the end of a word stores the word.
2. For each cell: `search(cell, root)`.
3. `search(cell, parent)`: outside or marked: return. `node` = child of `parent` for the letter of the cell. If it is missing, return.
4. If `node.word` is not `null`, add it to the result and set it to `null`.
5. Mark the cell with `#`. Search from the four neighbours with `node`. Write the letter back.

In step 4 there is no return. A longer word may continue here.

#### Why it is correct

**Invariant:** when `search(cell, parent)` is called, the marked cells are exactly the current path, and `parent` is the node for the letters on this path.

- At the start there are no marks, and the root is the empty text.
- A step adds one cell and goes to the child for its letter. Both sides stay in agreement.
- After the four neighbours, the letter is written back, so the caller finds the grid as it left it.

A word is reported when the path spells it. A path is given up only when no word begins with its letters. So each word that can be read is found, and because it is deleted from its node, it is found once.

#### Dry run

The search from the start (0, 0):

| Cell | Parent | Letter | What happens |
|---|---|---|---|
| (0,0) | root | o | edge exists: node o. Mark |
| (1,0) | o | a | node oa. Mark |
| (0,0) | oa | # | on the path, return |
| (1,1) | oa | e | no edge, return |
| | | | restore (1,0) |
| (0,1) | o | a | node oa. Mark |
| (1,1) | oa | e | no edge, return |
| (0,0) | oa | # | on the path, return |
| (0,2) | oa | t | node oat: report `oat`. Mark |
| (1,2) | oat | h | node oath: report `oath`. Mark |
| (0,2) | oath | # | on the path, return |
| (1,1) | oath | e | no edge, return |
| | | | restore (1,2) |
| (0,1) | oat | # | on the path, return |
| | | | restore (0,2), then (0,1), then (0,0) |

Calls outside the grid are left out. The other starts: (0,1), (1,0) and (1,2) find no edge at the root. (0,2) goes to `t` and finds neither `h` nor `a` below it. (1,1) finds `eat` by (0,1) and (0,2). Then it also tries the `a` at (1,0), and there it finds nothing. Result: `[oat, oath, eat]`, with 46 calls.

#### Java code

```java title="Approach 3: walk through the grid and a trie together"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static class Node {
        final Node[] next = new Node[26];
        String word;                             // the word that ends here, or null
    }

    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<String> findWords(char[][] board, String[] words) {
        Node root = buildTrie(words);
        List<String> found = new ArrayList<>();
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                search(board, r, c, root, found);
            }
        }
        return found;
    }

    /** The path so far spells the prefix of node parent. Tries to add the cell (r, c). */
    private static void search(char[][] board, int r, int c, Node parent, List<String> found) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] == '#') {
            return;
        }
        char letter = board[r][c];
        Node node = parent.next[letter - 'a'];
        if (node == null) {
            return;                              // no word starts like this
        }
        if (node.word != null) {
            found.add(node.word);
            node.word = null;                    // report it only once
        }
        board[r][c] = '#';                       // no return here: a longer word may go on
        for (int[] step : STEPS) {
            search(board, r + step[0], c + step[1], node, found);
        }
        board[r][c] = letter;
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
            node.word = word;
        }
        return root;
    }
}
```

#### Time complexity

**O(S + m · n · 3^L)** in the worst case: O(S) for the trie, then at most 4 · 3^(L−2) paths of full length per start, with constant work for each call. The number of calls is the same as in Approach 2. What is gone is the factor L for building and hashing texts.

For the 144 equal letters with the words `a`, `aa`, … up to 10 letters, there are 7,534,800 calls. By the rough guide of 10^8 simple steps per second, that is a fraction of a second.

#### Space complexity

**O(S)** nodes, at most 300,001, each with 26 references. That is about 45 MB for the largest input, if a node takes about 150 bytes. The recursion is at most L + 1 = 11 calls deep: ten letters and one call that finds no edge.

#### The bridge to the next approach

> "In the example, the search from `e` finds `eat`, and then it goes on to the other `a`, although there is nothing left to find below `e`. With the equal letters it's extreme. All ten words are found from the very first cell. The other 143 starts still walk all paths, because the nodes are still there. A node whose words are all found is of no use. So I cut it off."

### Approach 4: Cut off what is used up (recommended)

#### What I say out loud

> "Same search, with one addition at the end. When I come back from the neighbours, I check whether the node still has children. If it has none, and its own word is already reported, nothing can be found there any more. I remove it from its parent. The parent may then be empty as well, and it's removed when the search comes back to it. So the trie shrinks while I search."

#### Intuition

A node is worth visiting only if a word that is not yet found lies at it or below it. In a fresh trie this holds for every node, because every branch ends with a word. When the last word of a branch is found, the branch is dead. This is a kind of **[[a9-pruning|pruning]]**: cutting off work that cannot give a result.

The trie in our example, after each start that changes it:

```text
at the beginning        after start (0,0)       after start (1,1)

root                    root                    root
 +- o - a - T - H        +- e - a - T            +- t - e - A
 +- e - a - T            +- t - e - A
 +- t - e - A

capital letter: a word is stored at this node
```

From (0, 0), the search goes down to `oath`. On the way back, it cuts `oath`, then `oat`, then `oa`, then `o`. The branch of `tea` stays, since `tea` was not found.

#### Algorithm

As in Approach 3, with these additions:

1. Each node counts its children. Building the trie increases the counter for each new child.
2. At the end of `search`, after the cell is restored: if `node.children` is 0, remove `node` from `parent.next` and decrease `parent.children`.

#### Why it is correct

When the last lines of `search` are reached, `node.word` is `null`: either it was `null`, or it was reported in this call. If the node has no children either, there is no unfound word at it or below it. Removing it cannot lose a word.

Removing it is also safe for the calls that are still waiting. They stand at the nodes above, never at this node, because the path in the trie is one node longer with each call. They read `parent.next` again for each neighbour, so they see the change.

**The 25-second version to say to the interviewer:**

> "The marks in the grid are my path, and the trie node is the spelling of this path. I only go on if some unfound word begins like this. When I find a word, I delete it from its node, and when a node has no word and no children, I delete the node. So every node that is left leads to a word I still need. And before I return, I write the letter back, so the next path sees the original grid."

#### Dry run

The search from (0, 0) runs as in Approach 3. These are the lines that are new:

| After | Node | Children | What happens |
|---|---|---|---|
| (1,0) is restored | oa | 1 (t) | stays |
| (1,2) is restored | oath | 0 | cut, oat has 0 children now |
| (0,2) is restored | oat | 0 | cut, oa has 0 |
| (0,1) is restored | oa | 0 | cut, o has 0 |
| (0,0) is restored | o | 0 | cut, the root has 2 (e, t) |

And the start (1, 1), complete except for the calls outside the grid:

| Cell | Parent | Letter | What happens |
|---|---|---|---|
| (1,1) | root | e | node e. Mark |
| (0,1) | e | a | node ea. Mark |
| (1,1) | ea | # | on the path, return |
| (0,0) | ea | o | no edge, return |
| (0,2) | ea | t | node eat: report `eat`. Mark |
| (1,2) | eat | h | no edge, return |
| (0,1) | eat | # | on the path, return |
| | | | restore (0,2), cut `eat`. Restore (0,1), cut `ea` |
| (1,0) | e | a | no edge any more, return |
| (1,2) | e | h | no edge, return |
| | | | restore (1,1), cut `e` |

The last call to (1, 0) is where the two versions differ. In Approach 3, it went on to four more calls. The total is 42 calls instead of 46.

On this small grid the gain is small. For 144 equal letters and the words `a` to `aaaaaaaaaa`, it is 184 calls instead of 7,534,800. After the first start, the trie is empty.

#### Java code

```java title="Approach 4: cut off what is used up (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static class Node {
        final Node[] next = new Node[26];
        int children;                            // how many entries of next are not null
        String word;                             // the word that ends here, or null
    }

    private static final int[][] STEPS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};   // up, down, left, right

    public List<String> findWords(char[][] board, String[] words) {
        Node root = buildTrie(words);
        List<String> found = new ArrayList<>();
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) {
                search(board, r, c, root, found);
            }
        }
        return found;
    }

    /** The path so far spells the prefix of node parent. Tries to add the cell (r, c). */
    private static void search(char[][] board, int r, int c, Node parent, List<String> found) {
        if (r < 0 || r == board.length || c < 0 || c == board[0].length || board[r][c] == '#') {
            return;
        }
        char letter = board[r][c];
        Node node = parent.next[letter - 'a'];
        if (node == null) {
            return;                              // no word starts like this, or all of them are found
        }
        if (node.word != null) {
            found.add(node.word);
            node.word = null;                    // report it only once
        }
        board[r][c] = '#';                       // no return here: a longer word may go on
        for (int[] step : STEPS) {
            search(board, r + step[0], c + step[1], node, found);
        }
        board[r][c] = letter;
        if (node.children == 0) {                // nothing is left to find below this node
            parent.next[letter - 'a'] = null;
            parent.children--;
        }
    }

    private static Node buildTrie(String[] words) {
        Node root = new Node();
        for (String word : words) {
            Node node = root;
            for (int i = 0; i < word.length(); i++) {
                int edge = word.charAt(i) - 'a';
                if (node.next[edge] == null) {
                    node.next[edge] = new Node();
                    node.children++;
                }
                node = node.next[edge];
            }
            node.word = word;
        }
        return root;
    }
}
```

#### Time complexity

**O(S + m · n · 3^L)** in the worst case, the same bound as before. The cuts help only after words are found. With the single word `aaaaaaaaab` in the grid of equal letters, nothing is ever found, and all four approaches need the same 2,964,624 calls. In the grid with 17,576 words that begin with seven a's, only `aaaaaaaaaa` can be found, and the calls go down from 7,534,800 to 2,964,628.

#### Space complexity

**O(S)** nodes as before, with one more `int` in each. O(L) for the recursion. The nodes that are cut off can be reclaimed by the garbage collector during the search.

## 5. Comparison table

m · n = cells, K = number of words, L = length of the longest word, S = total length of the words.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Each word on its own | about O(K · m · n) if letters differ early | O(K · m · n · 3^L) | O(L) |
| 2. Set of prefixes | O(S · L) and a short walk per cell | O(S · L + m · n · 3^L · L), more if hash codes collide | O(S · L) |
| 3. Trie | O(S) and a short walk per cell | O(S + m · n · 3^L) | O(S) nodes |
| 4. Trie with cuts | as 3, and less with each word found | O(S + m · n · 3^L) | O(S) nodes |

"Expected" means here: a grid and words with mixed letters, where most paths end after a few steps. The statement does not promise such input.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Each word on its own | Short, almost no memory, stops at the first place for a word | Repeats the walk for common beginnings | Few words |
| 2. Set of prefixes | One walk for all words, library classes only | Builds and hashes a text at every step | As a step in the explanation, or if a trie is too long to write |
| 3. Trie | One array access per step | Keeps walking to words already found | If the time is short |
| 4. Trie with cuts | Stops as soon as nothing is left to find | A counter to keep right | The recommended answer |

## 6. Which solution to give, and when to stop optimizing

Give Approach 4, but write it in two stages. First write Approach 3 and test it. Then add the counter and the four lines that cut. That way you have a complete solution early, and the improvement is easy to explain.

No algorithm is known to me that avoids the exponential part for this kind of path search in general, and I would not claim that the bound is optimal. With words of at most 10 letters, it is a fixed and harmless number: a few million calls in the worst case.

There is one more cheap check: words with a letter that the grid does not have can be dropped before the trie is built. Mention it, and add it only if there is time. The trie rejects such words anyway, only sometimes late, as with `aaaaaaaaab`.

## 7. Interview script: code it and test it

### What I say while coding

> "A node has 26 children, a counter for them, and the word that ends here. With the word at the node, I don't need a `StringBuilder` in the search."

> "The search gets the parent node and the cell. First the bounds, then the mark, because `'#' - 'a'` would be a negative index."

> "Now I look up the child. If it's `null`, I return. That one line is the reason for the whole trie."

> "If there's a word, I add it and set it to `null`. I don't return, since a longer word can go on from here."

> "Then mark, four neighbours, restore. My helper returns nothing, so there is no early exit that could skip the restore."

> "At the end, if this node has no children, I take it out of its parent and decrease the parent's counter."

### Testing out loud

**Normal case:** the grid `oat`, `aeh`. From (0, 0): `oat` and `oath`, and the whole branch `o` is cut. From (1, 1): `eat`. `tea` stays unfound. `[oat, oath, eat]` after 42 calls.

**Example 1:** from (0, 0), `oath` is found by (0, 1), (1, 1), (2, 1). Later the `e` at (1, 3) finds `eat`. The order is `[oath, eat]`, which is allowed. The second `e` at (1, 0) finds nothing: next to it are `o`, `t` and `i`.

**Example 2:** `abcb` in `ab`, `cd`. `a`, `b`, then the neighbours of `b` are the marked `a` and `d`. `[]`.

**One cell:** `a` with the words `a` and `b`: `[a]`.

**A cell would be needed twice:** `aa` with `a`, `aa`, `aaa`. The third `a` would have to be a marked cell. `[a, aa]`.

**A word is the beginning of a missing word:** `oat` with `oat` and `oats`. After `oat` there is no `s`. The node `oat` still has a child, so it is not cut. `[oat]`.

**Several places:** `aba` with `ab`, `ba`, `aba`. `ab` can be read from both ends, and is reported once. `[ab, aba, ba]`.

**Only a corner in common:** `ab`, `cd` with `ad`, `bc`, `abdc`. Only `abdc` can be read, around the square.

**A failed path releases its cells:** the rows `aab`, `caa`, `bca` with the word `aaca`. The first start fails after two cells. The right path starts at the second of them. `[aaca]`.

**One column:** `a`, `b`, `c` with `abc`, `cba`, `ac`: `[abc, cba]`.

**144 equal letters** with `a` to `aaaaaaaaaa`: all ten words from the first start, then 143 starts with one call each. 184 calls.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Reuse of cells, duplicates, order, number of words |
| One word at a time | 4 min | Search with marks in words, and its cost for many words |
| Turning it around | 5 min | The grid leads, the words say when to stop |
| Trie on paper | 3 min | Draw it, show the two fingers |
| Code of Approach 3 | 11 min | Node, building, search |
| Trace | 5 min | `oat` and `oath`, with one restore |
| Cutting | 5 min | Why it is safe, then four lines |
| Complexity and questions | the rest, about 8 min | 4 · 3^(L−2), worst case, follow-ups |

**Where the time should go:** the step from "a search per word" to "one search for all words". If that is explained well, the code is a known search with one more parameter.

**If you get stuck:**

1. Write the search for one word first. Then replace the parameters "word and position" by "trie node".
2. If the trie takes too long, use the set of prefixes from Approach 2 and say what you would change.
3. If words are missing, check two things: is there a `return` after a find, and is the letter written back?
4. If the cuts confuse you, leave them out. Approach 3 is correct without them.

## 9. Interviewer challenges

### About correctness

#### You found a word. Why don't you return?

**What they are testing:** whether you think of words that begin with other words.

**How to reason:** what can still be below this node?

**What I say:** "Another word that goes on from here. With `oat` and `oath`, the path passes `oat` first. If I return there, `oath` is never found: there is only one `oat` in this grid. I report, delete the word, and go on. If nothing is below, the four calls end at once."

**Nuance:** I ran the version with the return. For `oat` and `oath` it gives `[oat]`. The official examples still pass, because there no word begins another one.

#### You change the trie while calls are still running on it. Is that safe?

**What they are testing:** whether you can argue about shared data in a recursion.

**How to reason:** who holds a reference to the removed node?

**What I say:** "Only the call that is about to end. The path in the trie gets one node longer with every call, so the waiting calls stand at nodes above it. I remove a node after its own loop is finished, never in the middle of it. The parent looks up its child again for each neighbour, so it sees `null` and returns."

**Nuance:** it would be wrong to cut when a word is found, before the neighbours are searched. Then the longer words below are lost. That version also gives `[oat]` for `oat` and `oath`.

### About complexity

#### Does the cutting improve the worst case?

**What they are testing:** honesty about an optimization.

**How to reason:** look for an input where nothing is found.

**What I say:** "No. The bound stays. If the grid has only a's and the word is nine a's and a `b`, nothing is found, so nothing is cut. All versions make about three million calls. The cuts help when many words are found, and then a lot: for the words from one to ten a's, 184 calls instead of 7.5 million."

**Nuance:** for this example, a look at the letters of the grid helps. The grid has no `b`, so the word can be dropped before the search. If there is a single `b` somewhere, that check does not help any more.

#### Why is it 3 to the power of L, with four directions?

**What they are testing:** care with the bound.

**How to reason:** one neighbour is always the cell you came from.

**What I say:** "From the first cell, there are four directions. From each later one, the direction back is marked. So at most three go on. For L letters that's at most 4 · 3^(L−2) paths per start. For L = 10, this is 26,244 paths, times 144 starts, about 3.8 million."

**Nuance:** the call into the marked cell is still made and returns at once, and so do calls that leave the grid. That is why the number of calls, 7.5 million, is higher than the number of paths.

## 10. Follow-up questions the interviewer might ask

**"The same word list is used for many grids."**
Then the trie should be built once and must survive a search. So don't delete words and don't cut nodes. Collect the results in a set, or store the number of the current grid at a word when it is found. Each grid costs O(m · n · 3^L).

**"How often can each word be read?"**
Count at the node instead of deleting the word, and never cut. The calls are those of Approach 3. For a grid with equal letters the numbers are large, but they are bounded by the number of paths.

**"Diagonal steps are allowed."**
Use eight directions. After the first step, at most seven go on, so the bound is O(m · n · 7^L). For 10 letters that is about 8 · 7^8 = 46 million paths per start in the worst case. The worst case is then a real problem, and dropping words by their letters becomes more important.

**"Return the cells for each word, too."**
Keep the current path in a list. Add the cell when you mark it, and remove it when you restore it. When a word is found, store a copy of the list. The extra cost is O(L) per found word.

**"The grid is huge, and there are few words."**
The trie is small, and most starts end at the first letter. The time is O(m · n) plus the short walks. You can also list the positions of each letter first, and start only at letters that begin a word. With one word left, this is [[nc-word-search|Word Search]], and the ideas there apply, such as starting at the rarer end.

## 11. Common mistakes: reasoning and implementation

Every result below comes from running the mistake.

### Reasoning mistakes

- **Improving the search for one word and keeping the loop over all words.** The factor K is the problem.
- **Going back after a word is found.** Words can begin other words. For `oat` and `oath`, the result is `[oat]`.
- **Remembering cells as "already searched" for a node.** Whether a path can go on depends on the cells it has used. [[nc-word-search|Word Search]] has an example where such a memory gives a wrong answer.

### Implementation mistakes

> [!MISTAKE] Not writing the letter back
> For example 1, the result is `[oath]`. `eat` is lost, because marks of finished paths block it.

> [!MISTAKE] Not deleting the word after the report
> For the grid `aba` with `ab`, `ba`, `aba`, the result is `[ab, aba, ba, ba, ab, aba]`: every word twice. Both official examples still pass.

- **No mark at all:** for `aa`, the word `aaa` is reported, because the path goes back to the first cell.
- **Cutting the node at the moment of the find:** `oath` is lost, and for `aa` with `a`, `aa`, `aaa` the result is only `[a]`.
- **Looking up the child before checking for the mark.** `'#' - 'a'` is −62, and the array access throws an `ArrayIndexOutOfBoundsException`.
- **Storing only a flag at the end node and then rebuilding the word from a shared `StringBuilder`.** It works, but the letter must be removed on every way out of the call. With the word at the node, there is nothing to undo.

## 12. Pattern recognition

**The pattern:** backtracking on a grid, guided by a trie. Many searches with common beginnings become one search.

**Signals in the problem statement:**

- A small grid with steps to neighbours, and no cell twice in one path.
- A long list of short words, and "return all that occur".
- The same search would be repeated for each entry of a list.

**Related problems in this list:**

- [[nc-word-search|Word Search]]: one word. The marks and the restore are explained there.
- [[nc-implement-trie|Implement Trie]]: the tree on its own.
- [[nc-design-add-search-words|Design Add/Search Words]]: a depth-first search in the trie, without a grid.
- [[cses-word-combinations|Word Combinations]]: a trie that follows a text in place of a path.
- [[nc-n-queens|N-Queens]]: choose, go on, undo, with other rules for what is allowed.

**Takeaway:** if you run the same search for many targets, put the targets into one structure and let a single search follow all of them. Remove targets as soon as they are found.

## 13. 60-second revision card

**Key insight:** walk through the grid once and move down a trie in step with the path. No edge means that no word goes on like this.

**Invariant:** the `#` cells are the current path, and the node is the text on it. Every node left in the trie leads to a word that is not found yet.

**Complexity:** O(S + m · n · 3^L) in the worst case, for all words together. O(S) nodes. The recursion is at most L + 1 calls deep.

**Code skeleton:**

```java title="Word Search II, compact"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static class Node {
        final Node[] next = new Node[26];
        int children;
        String word;
    }

    public List<String> findWords(char[][] board, String[] words) {
        Node root = new Node();
        for (String word : words) {
            Node node = root;
            for (char ch : word.toCharArray()) {
                if (node.next[ch - 'a'] == null) {
                    node.next[ch - 'a'] = new Node();
                    node.children++;
                }
                node = node.next[ch - 'a'];
            }
            node.word = word;
        }
        List<String> found = new ArrayList<>();
        for (int r = 0; r < board.length; r++) {
            for (int c = 0; c < board[0].length; c++) search(board, r, c, root, found);
        }
        return found;
    }

    private static void search(char[][] b, int r, int c, Node parent, List<String> found) {
        if (r < 0 || r == b.length || c < 0 || c == b[0].length || b[r][c] == '#') return;
        char letter = b[r][c];
        Node node = parent.next[letter - 'a'];
        if (node == null) return;
        if (node.word != null) {
            found.add(node.word);
            node.word = null;                                    // once per word
        }
        b[r][c] = '#';                                           // choose
        search(b, r - 1, c, node, found);
        search(b, r + 1, c, node, found);
        search(b, r, c - 1, node, found);
        search(b, r, c + 1, node, found);
        b[r][c] = letter;                                        // undo
        if (node.children == 0) {                                // used up: cut it off
            parent.next[letter - 'a'] = null;
            parent.children--;
        }
    }
}
```

**Main traps:**

- Don't return after a find.
- Delete the word when it is reported.
- Write the letter back.
- Cut a node only after its four neighbours are done.

**What to say in one breath:** "All words go into a trie, and each end node stores its word. From every cell I walk through the grid and the trie together, mark the path with a hash sign, and restore it on the way back. A found word is reported and deleted, and a node without a word and without children is cut off, so the search never follows a path to something I already have."
