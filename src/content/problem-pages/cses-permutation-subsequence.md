---
problemId: cses-permutation-subsequence
title: Permutation Subsequence
source: cses
sourceUrl: https://cses.fi/problemset/task/3404
difficulty: medium
patterns: [additional, dynamic-programming, binary-search]
relatedLessons: [a11-lis, a11-lcs, a3-lower-upper-bounds, a11-subsequences, a12-fenwick]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get two arrays. The first one contains each of the numbers 1 to n once, in some order. The second one contains each of the numbers 1 to m once, in some order.

A subsequence is what remains when you delete some elements, or none, and keep the order of the others. Find a longest sequence that is a subsequence of both arrays. Print its length and the sequence itself. If there are several of the same length, any of them is accepted.

**Example 1** (the CSES example)

- Input: `8 6`, then `3 1 2 8 5 7 6 4`, then `6 5 1 2 3 4`
- Output: `3`, then `1 2 4`
- Why: in both arrays, 1 comes before 2 and 2 before 4. No four numbers have the same order in both. The 7 and the 8 are not in the second array at all.

**Example 2** (an extra example)

- Input: `6 5`, then `3 5 1 6 4 2`, then `1 3 2 5 4`
- Output: `3`, then `3 5 4`
- Why: 3, 5, 4 appear in this order in both arrays, with gaps.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- The first array is a permutation of 1 to n, the second one a permutation of 1 to m.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the two arrays of Example 2 one below the other, and draw a line between equal numbers. When may two lines be used together?
3. Write down a method for two arbitrary arrays first. How much time and memory does it need for 2 · 10^5 elements?
4. Then ask what is special here: how often does each number occur?

> [!HINT] Hint 1: a small nudge
> Each number occurs at most once in the second array. So a number in the first array has at most one partner. Write the position of the partner below each number of the first array.

> [!HINT] Hint 2: the kind of tool you need
> Now you have one row of positions instead of two arrays. A common subsequence is a choice of positions that get larger from left to right. So you are looking for a longest increasing subsequence.

> [!HINT] Hint 3: almost the whole plan
> Go through the row from left to right. For every length, remember the smallest position at which an increasing choice of this length can end. These values are sorted, so you find the place for a new position by binary search. For each element, also store which element comes before it. At the end, follow these links backwards.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3 numbers for both examples
- [ ] It works when the arrays have different lengths, in both directions
- [ ] The printed numbers are in the right order in both arrays, for `1 2 3` and `3 1 2` too
- [ ] I can say why the answer always has at least one number

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get two arrays and look for the longest sequence that appears in both, with gaps allowed. The order must be the same in both. And I print the sequence, not only its length?

**Interviewer:** The length first, then one such sequence.

**Me:** If there are several?

**Interviewer:** Any of them.

**Me:** Both arrays are permutations. So inside one array, no number is repeated?

**Interviewer:** Right.

**Me:** The arrays can have different lengths. With n = 8 and m = 6, the 7 and the 8 are only in the first one. I can ignore them, because a common sequence can't contain them.

**Interviewer:** Yes.

**Me:** Can the answer be empty? I'd like to know whether I need to print 0 and an empty line.

**Interviewer:** What do you think?

**Me:** Both lengths are at least 1, so the number 1 is in both arrays. That's already a common sequence of length 1. So the answer is never empty.

**Interviewer:** Good. How large are the arrays?

**Me:** You tell me.

**Interviewer:** Up to 2 · 10^5 each, one second.

**Me:** Then the usual table with n times m entries is out. That would be 4 · 10^10 entries. Let me look at an example first. I write below each number of the first array where it is in the second one.

> `a: 3 5 1 6 4 2`
>
> `b: 1 3 2 5 4`
>
> places in b: `2 4 1 – 5 3`

**Me:** The 6 has no place. If I pick 3, 5, 4, the places are 2, 4, 5. They go up, so the order is right in b too. If I pick 3, 5, 2, the places are 2, 4, 3. In b, the 2 comes before the 5, so that's not allowed. So I look for a longest choice of places that go up.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m = 4 · 10^10 is too much for time and memory. I need about n log n. |
| Both are permutations | Each number has at most one place in each array. This is what makes a fast solution possible. |
| n and m may be different | Numbers above the smaller of the two have no partner and are skipped. An array indexed by number must have room for the larger range. |
| Any longest sequence is accepted | I don't need a rule for ties. My output may differ from the example. |
| Time limit 1 s | Up to 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The sequence itself is printed, not only the length | I have to remember how each partial answer was built. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space or line break at the end does no harm | The checker of CSES reads numbers. The CSES output file has a trailing space as well. |

### Edge cases I will keep in mind

- n = m = 1: the answer is 1.
- Equal arrays: the answer is the whole array.
- One array is the reverse of the other: the answer has length 1.
- Very different lengths, in both directions: `1` against `4 2 1 3`.
- The last element is not part of the answer: `1 2 3` against `3 1 2`.
- The largest input, with a short and with a long answer.

## 4. Think out loud: from first idea to best solution

> "First I try all subsequences of one array, to have something correct. Then the standard table for two sequences, which needs n times m. Both ignore that the numbers are different. If I use that, each number has one place in the other array, and the two arrays become one row of places. In that row I need a longest increasing choice. That can be done in n squared, and with a binary search in n log n."

### Approach 1: Try all subsequences (only for small n)

#### What I say out loud

> "The answer is a subsequence of a. There are 2 to the n of them. For each one, I check whether it is also a subsequence of b: walk through b and look for its numbers one after the other. I keep the longest that works. It's hopeless for 2 · 10^5, but I can use it to test everything else."

#### Intuition

A subsequence is a yes or no for each element. So it can be written as a number with n bits: bit i says whether `a[i]` is kept.

The check in b is greedy. Look for the first number, then go on from there and look for the second one, and so on. For the choice 3, 5, 4:

```text
b:      1   3   2   5   4
            ^                   3 found
                    ^           5 found, further right
                        ^       4 found, further right: common
```

#### Algorithm

1. For each mask from 1 to 2^n − 1: skip it if it does not have more bits than the best one so far.
2. Check whether the chosen elements appear in b in this order.
3. If yes, it is the new best one. At the end, print its elements.

#### Why it is correct

Every subsequence of a is considered, except those that are not longer than one already found. The check accepts exactly the choices whose numbers come in the same order in b, because each number has only one position there.

#### Dry run

a = `3 5 1 6 4 2`, b = `1 3 2 5 4`. Bit 0 stands for the first element. These are the masks that are longer than the best one at that moment:

| mask | Choice | In b? | Best so far |
|---|---|---|---|
| 1 | 3 | yes | 3 |
| 3 | 3, 5 | yes | 3, 5 |
| 7 | 3, 5, 1 | no: 1 is before 3 | 3, 5 |
| 11 | 3, 5, 6 | no: 6 is missing | 3, 5 |
| 13 | 3, 1, 6 | no | 3, 5 |
| 14 | 5, 1, 6 | no | 3, 5 |
| 15 | 3, 5, 1, 6 | no | 3, 5 |
| 19 | 3, 5, 4 | yes | 3, 5, 4 |
| 23, 27, … | the longer ones | no | 3, 5, 4 |

29 of the 63 masks are checked in b. The output is `3`, `3 5 4`.

#### Java code

```java title="Approach 1: try all subsequences (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in);
        int m = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextInt(in);
        }
        int[] b = new int[m];
        for (int j = 0; j < m; j++) {
            b[j] = nextInt(in);
        }

        int bestMask = 0;
        for (int mask = 1; mask < 1 << n; mask++) {      // bit i set: keep a[i]
            if (Integer.bitCount(mask) > Integer.bitCount(bestMask) && isSubsequence(a, mask, b)) {
                bestMask = mask;
            }
        }
        StringBuilder out = new StringBuilder();
        out.append(Integer.bitCount(bestMask)).append('\n');
        for (int i = 0; i < n; i++) {
            if ((bestMask & (1 << i)) != 0) {
                out.append(a[i]).append(' ');
            }
        }
        System.out.println(out);
    }

    /** Do the elements of a chosen by mask appear in b in the same order? */
    static boolean isSubsequence(int[] a, int mask, int[] b) {
        int j = 0;
        for (int i = 0; i < a.length; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            while (j < b.length && b[j] != a[i]) {
                j++;                             // look for a[i] behind the previous match
            }
            if (j == b.length) {
                return false;
            }
            j++;
        }
        return true;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · (n + m))**: up to 2^n masks, each with one walk through a and b. For n = 20 that is about a million masks. For n = 2 · 10^5 it is not worth writing down. The loop also relies on n ≤ 30, because the mask is an `int`.

#### Space complexity

**O(1) besides the input**: one mask and a few indices.

#### The bridge to the next approach

> "The masks 7, 13 and 14 fail because of the same thing: 1 is on the wrong side of 3 and 5. I find that out again for each mask. What matters for the rest of a choice is only where I am in a and where I am in b. There are n times m such pairs, much fewer than 2 to the n. So I solve each pair once."

### Approach 2: A table over both arrays (only for small n and m)

#### What I say out loud

> "This is the longest common subsequence problem, and there is a well-known table for it. `best[i][j]` is the answer for the rest of a from i and the rest of b from j. If the two first elements are equal, I take them. If not, I drop one of them. Then I walk through the table to collect the sequence. The table has n times m entries."

#### Intuition

Solving each smaller question once and storing the result is called **dynamic programming**. The lesson [[a11-lcs|Longest Common Subsequence]] derives this table in detail. For our example, with the end of the arrays as an extra row and column of zeros:

```text
             b:   1    3    2    5    4   end
   a: 3           3    3*   2    2    1    0
      5           2    2    2    2*   1    0
      1           2    1    1    1    1    0
      6           1    1    1    1    1    0
      4           1    1    1    1    1*   0
      2           1    1    1    0    0    0
      end         0    0    0    0    0    0
```

The stars are the places where the walk takes a number: 3, 5, 4. The walk starts in the top left corner. It goes diagonally at a star, and otherwise down or right, to the larger neighbour.

#### Algorithm

1. Fill the table from the last row to the first, and in each row from right to left.
2. If `a[i] == b[j]`: `best[i][j] = 1 + best[i+1][j+1]`. Otherwise the larger one of `best[i+1][j]` and `best[i][j+1]`.
3. Walk from (0, 0): at equal numbers, output the number and go down and right. Otherwise go to the neighbour with the larger value.

#### Why it is correct

- **Different first elements** cannot both be the start of the common sequence, so one of them can be dropped. The table tries both.
- **Equal first elements** can always be taken. Any common sequence of the two rests that does not use this pair can be changed, without getting shorter, into one that starts with it.
- **The walk** follows the decisions of the table, so it collects exactly `best[0][0]` numbers.

#### Dry run

The walk through the table above, with i and j counted from 0:

| (i, j) | a[i], b[j] | What happens |
|---|---|---|
| (0, 0) | 3, 1 | right is better: 3 against 2 below |
| (0, 1) | 3, 3 | equal: output 3 |
| (1, 2) | 5, 2 | below is 1, right is 2: go right |
| (1, 3) | 5, 5 | equal: output 5 |
| (2, 4) | 1, 4 | below is 1, right is 0: go down |
| (3, 4) | 6, 4 | go down |
| (4, 4) | 4, 4 | equal: output 4 |
| (5, 5) | | b is at its end: stop |

#### Java code

```java title="Approach 2: a table over both arrays (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in);
        int m = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextInt(in);
        }
        int[] b = new int[m];
        for (int j = 0; j < m; j++) {
            b[j] = nextInt(in);
        }

        int[][] best = table(a, b);
        StringBuilder out = new StringBuilder();
        out.append(best[0][0]).append('\n');
        int i = 0;
        int j = 0;
        while (i < n && j < m) {                 // walk through the table and collect the matches
            if (a[i] == b[j]) {
                out.append(a[i]).append(' ');
                i++;
                j++;
            } else if (best[i + 1][j] >= best[i][j + 1]) {
                i++;
            } else {
                j++;
            }
        }
        System.out.println(out);
    }

    /** best[i][j]: length of the longest common subsequence of a[i..] and b[j..]. */
    static int[][] table(int[] a, int[] b) {
        int[][] best = new int[a.length + 1][b.length + 1];
        for (int i = a.length - 1; i >= 0; i--) {
            for (int j = b.length - 1; j >= 0; j--) {
                if (a[i] == b[j]) {
                    best[i][j] = 1 + best[i + 1][j + 1];
                } else {
                    best[i][j] = Math.max(best[i + 1][j], best[i][j + 1]);
                }
            }
        }
        return best;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · m)**: each entry takes constant time. For n = m = 2 · 10^5 there are 4 · 10^10 entries. At a rough 10^8 simple steps per second, that is several minutes.

#### Space complexity

**O(n · m)**: 4 · 10^10 `int` values would need 160 GB. With two rows you could still get the length, but not the sequence.

#### The bridge to the next approach

> "The table treats a and b as arbitrary sequences. In almost all of its cells, a[i] and b[j] are different, and nothing happens. A number of a meets its equal in only one column, because b is a permutation. So I should go directly to that column. For each number of a, I look up its place in b, and forget the rest."

### Approach 3: Places in b, and a longest increasing choice (too slow)

#### What I say out loud

> "I store for each number where it is in b. Then I replace each number of a by its place. Numbers without a place are skipped. A common subsequence is now a choice of places that get larger from left to right. For each element, I compute the longest such chain that ends there: look at all earlier elements with a smaller place, and take the longest chain."

#### Intuition

Draw a line between equal numbers. A choice is valid in both arrays exactly if its lines do not cross.

```text
a:       3    5    1    6    4    2
place:   2    4    1    -    5    3

b:       1    3    2    5    4
place:   1    2    3    4    5

chosen:  3 -> 2    5 -> 4    4 -> 5        2 < 4 < 5: no crossing
wrong:   5 -> 4    2 -> 3                  4 > 3: the lines cross
```

So the problem with two arrays has become a problem with one row: 2, 4, 1, 5, 3. The longest choice that goes up is called the **longest increasing subsequence**, or LIS. The lesson [[a11-lis|Longest Increasing Subsequence]] covers it from the start.

#### Algorithm

1. Read b and store `place[value]`, with 0 for "not in b".
2. For each i with a place: among all earlier j with `place[a[j]] < place[a[i]]`, find the one with the longest chain. Store it as `before[i]`, and `length[i]` is one more.
3. Remember where the longest chain ends. Follow `before` from there, and write the numbers from the back to the front.

#### Why it is correct

- **Same problem:** a choice of elements of a, from left to right, is a subsequence of b exactly if their places in b increase. That is the definition of a subsequence.
- **The chains:** the longest chain that ends at i has some last element before it, at an earlier j with a smaller place. The chain up to j must be a longest one for j, otherwise the whole chain could be longer. The loop tries every j.

#### Dry run

| i | a[i] | place | Best earlier element | length | Chain |
|---|---|---|---|---|---|
| 0 | 3 | 2 | none | 1 | 3 |
| 1 | 5 | 4 | 3 (place 2) | 2 | 3, 5 |
| 2 | 1 | 1 | none: 2 and 4 are not smaller | 1 | 1 |
| 3 | 6 | – | not in b: skipped | 0 | |
| 4 | 4 | 5 | 5 (place 4, length 2) | 3 | 3, 5, 4 |
| 5 | 2 | 3 | 3 (place 2, length 1) | 2 | 3, 2 |

The longest chain ends at i = 4: `3 5 4`.

#### Java code

```java title="Approach 3: places in b, longest increasing choice in quadratic time (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in);
        int m = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextInt(in);
        }
        int[] place = new int[Math.max(n, m) + 1];   // place[v]: position of v in b, 0 = not in b
        for (int j = 1; j <= m; j++) {
            place[nextInt(in)] = j;
        }

        int[] length = new int[n];               // longest chain that ends with a[i], 0 = a[i] is not in b
        int[] before = new int[n];               // the index before i in that chain, -1 = none
        int end = -1;                            // where the longest chain so far ends
        for (int i = 0; i < n; i++) {
            if (place[a[i]] == 0) {
                continue;
            }
            before[i] = bestBefore(a, place, length, i);
            length[i] = before[i] == -1 ? 1 : length[before[i]] + 1;
            if (end == -1 || length[i] > length[end]) {
                end = i;
            }
        }
        int[] answer = new int[length[end]];
        for (int i = end, k = answer.length - 1; i != -1; i = before[i]) {
            answer[k--] = a[i];                  // the chain comes out backwards
        }
        StringBuilder out = new StringBuilder();
        out.append(answer.length).append('\n');
        for (int value : answer) {
            out.append(value).append(' ');
        }
        System.out.println(out);
    }

    /** The end of the longest chain that a[i] can continue, or -1. */
    static int bestBefore(int[] a, int[] place, int[] length, int i) {
        int best = -1;
        for (int j = 0; j < i; j++) {
            boolean fits = length[j] > 0 && place[a[j]] < place[a[i]];
            if (fits && (best == -1 || length[j] > length[best])) {
                best = j;
            }
        }
        return best;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m + n²)**: for each of the n elements, all earlier ones are looked at. For n = 2 · 10^5 that is n(n − 1) / 2, about 2 · 10^10 comparisons. That is far over one second.

#### Space complexity

**O(n + m)**: the places, the lengths and the links. The memory problem of the table is solved. The time problem is not.

#### The bridge to the next approach

> "For each element, I search through all earlier chains. But most of them are never useful. If two chains have the same length, the one that ends at the smaller place is at least as good: whatever fits behind the other one also fits behind it. So I need only one chain per length. And then I may not have to go through them one by one."

### Approach 4: One chain per length, and binary search (recommended)

#### What I say out loud

> "For each length, I remember the chain that ends at the smallest place. These places are sorted: a longer chain ends later. For a new element with place p, I search for the first length whose end is not smaller than p. The new element goes there. The chain before it is the one that is one shorter. I store that link, because at the end I need the sequence, not only its length."

#### Intuition

`endAt[k]` is the index in a of the last element of the best chain with length k + 1. "Best" means: it ends at the smallest place.

Why are the places sorted? Take the best chain of length k + 1 and remove its last element. What is left is a chain of length k that ends at a smaller place. So the best chain of length k ends at least as early as that.

Finding the first entry that is not smaller than p in a sorted row is a **[[a3-lower-upper-bounds|lower bound]]** search. This picture shows the places in `endAt` after each element:

```text
element        length 1   length 2   length 3
3, place 2     2
5, place 4     2          4                      longer than all: new entry
1, place 1     1          4                      1 replaces 2
6, no place    1          4                      skipped
4, place 5     1          4          5           new entry
2, place 3     1          3          5           3 replaces 4
```

Now look at the last line. It belongs to the numbers 1, 2, 4. Is that the answer? No. In a, the 2 comes after the 4. **The row holds the ends of three different chains, not one chain.** Its length is right, but its contents are not the sequence. That is why each element needs a link to the element before it.

```mermaid title="The links before[i] for the example. The answer follows them from 4"
flowchart RL
    F["4 (place 5)"] --> E["5 (place 4)"]
    E --> D["3 (place 2)"]
    B["2 (place 3)"] --> A["1 (place 1)"]
```

The links were set when the element came. When 4 arrived, the chain of length 2 ended with 5. It does not matter that the 2 took that entry later.

#### Algorithm

1. Read a. Read b and store `place[value]`.
2. For each i with a place p: find by binary search the first k with place of `endAt[k]` ≥ p, or `size` if there is none.
3. `before[i]` = `endAt[k − 1]`, or −1 for k = 0. Then `endAt[k] = i`. If k was `size`, increase `size`.
4. Start at `endAt[size − 1]`, follow `before`, and fill the answer from the back.

#### Why it is correct

**Invariant:** after each element, `endAt[k]` is the end of a chain of length k + 1 among the elements so far, and no such chain ends at a smaller place.

- **The new entry is a real chain:** `endAt[k − 1]` has a smaller place than p and comes earlier in a. So the new element fits behind it.
- **It is the best one for its length:** the old entry at k had a place ≥ p.
- **Nothing else changes:** for shorter lengths, the old ends are already smaller than p. A chain longer than k + 1 cannot end with the new element, because all chains of length k + 1 or more so far end at p or later.
- **The links** never change after they were set, and each one points to an element that is earlier in a and earlier in b. So following them gives a common subsequence with `size` elements.

**The 20-second version to say to the interviewer:**

> "Both arrays are permutations, so I replace each number of a by its place in b. A common subsequence is then an increasing one. For each length, I keep the smallest place where a chain of that length can end. These ends are sorted, so each element needs one binary search. Links to the previous element give me the sequence. That's n log n."

#### Dry run

a = `3 5 1 6 4 2`. `endAt` holds indices of a. I also show the places they stand for.

| i | a[i] | p | Search | before[i] | endAt | Places |
|---|---|---|---|---|---|---|
| 0 | 3 | 2 | the row is empty: k = 0 | −1 | 0 | 2 |
| 1 | 5 | 4 | 2 < 4: k = 1, new length | 0 | 0, 1 | 2, 4 |
| 2 | 1 | 1 | 4 ≥ 1, 2 ≥ 1: k = 0 | −1 | 2, 1 | 1, 4 |
| 3 | 6 | – | not in b: skipped | | 2, 1 | 1, 4 |
| 4 | 4 | 5 | 4 < 5: k = 2, new length | 1 | 2, 1, 4 | 1, 4, 5 |
| 5 | 2 | 3 | 4 ≥ 3, 1 < 3: k = 1 | 2 | 2, 5, 4 | 1, 3, 5 |

Following the links from `endAt[2]` = 4: index 4 (number 4), index 1 (number 5), index 0 (number 3). Written from the back: `3 5 4`.

#### Java code

```java title="Approach 4: one chain per length, and binary search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in);
        int m = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextInt(in);
        }
        int[] place = new int[Math.max(n, m) + 1];   // place[v]: position of v in b, 0 = not in b
        for (int j = 1; j <= m; j++) {
            place[nextInt(in)] = j;
        }

        int[] endAt = new int[n];                // endAt[k]: index in a where the best chain of length k + 1 ends
        int[] before = new int[n];               // the index before i in its chain, -1 = none
        int size = 0;                            // length of the longest chain so far
        for (int i = 0; i < n; i++) {
            int p = place[a[i]];
            if (p == 0) {
                continue;                        // a[i] is not in b
            }
            int low = 0;
            int high = size;                     // first k whose chain ends at place p or later
            while (low < high) {
                int mid = (low + high) / 2;
                if (place[a[endAt[mid]]] < p) {
                    low = mid + 1;
                } else {
                    high = mid;
                }
            }
            before[i] = low == 0 ? -1 : endAt[low - 1];
            endAt[low] = i;
            if (low == size) {
                size++;
            }
        }
        int[] answer = new int[size];
        for (int i = endAt[size - 1], k = answer.length - 1; i != -1; i = before[i]) {
            answer[k--] = a[i];                  // the chain comes out backwards
        }
        StringBuilder out = new StringBuilder();
        out.append(answer.length).append('\n');
        for (int value : answer) {
            out.append(value).append(' ');
        }
        System.out.println(out);
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m + n log n)**: reading both arrays, and one binary search per element. The searched row has at most min(n, m) entries. For 2 · 10^5 that is at most 18 steps per element, so about 3.6 million steps together. Reading the 400,000 numbers takes a large part of the time. That is why the program uses a `StreamTokenizer` instead of a `Scanner`, and prints once with a `StringBuilder`.

#### Space complexity

**O(n + m)**: five `int` arrays, about 4 MB for the largest input.

#### The bridge to the next approach

> "This is what I'd submit. But I can also keep the idea of Approach 3, 'the longest chain that ends before place p', and ask a data structure for it. That's a maximum over a prefix of places. A Fenwick tree answers such questions in log m. It's more code, but it still works when the question gets a little different."

### Alternative: a Fenwick tree over the places

The same bound as Approach 4. Pick it when the chains have weights, for example "maximize the sum of the chosen numbers". Then one entry per length is no longer enough, but "the best chain that ends before place p" still is.

#### What I say out loud

> "I go through a from left to right. For an element with place p, I ask for the longest chain that ends at a place below p. A Fenwick tree over the places can answer that, since only longer chains are ever written into it. Then I store the new chain at place p."

#### Intuition

A **[[a12-fenwick|Fenwick tree]]** is an array in which each node is responsible for a block of places. For m = 5:

```text
place     1    2    3    4    5
node 1    #                          covers 1
node 2    ######                     covers 1 to 2
node 3              #                covers 3
node 4    ################           covers 1 to 4
node 5                        #      covers 5
```

A prefix, such as places 1 to 3, is put together from few blocks: node 3 and node 2. Usually the nodes hold sums. Here each node holds the index of the longest chain that ends in its block.

#### Algorithm

1. Compute the places as before. All nodes start with −1, "no chain".
2. For an element with place p: go through the nodes of the prefix 1 to p − 1 (subtract the lowest set bit each time), and take the longest chain.
3. Set `before[i]` and `length[i]`.
4. Go through all nodes that cover p (add the lowest set bit each time), and store the new chain where it is longer.
5. Follow the links from the end of the longest chain.

#### Why it is correct

The query returns the best chain among all earlier elements with a smaller place. That is exactly the element that the inner loop of Approach 3 looks for, up to ties. A maximum over prefixes works in a Fenwick tree, because the values of a node only grow.

#### Dry run

| i | a[i] | p | Nodes read | Best chain before | length | Nodes checked for writing |
|---|---|---|---|---|---|---|
| 0 | 3 | 2 | 1 | none | 1 | 2, 4 |
| 1 | 5 | 4 | 3, 2 | ends at 3 | 2 | 4: the longer chain replaces 3 |
| 2 | 1 | 1 | none | none | 1 | 1 is written; 2 and 4 keep theirs |
| 3 | 6 | – | skipped | | | |
| 4 | 4 | 5 | 4 | ends at 5 | 3 | 5 |
| 5 | 2 | 3 | 2 | ends at 3 | 2 | 3 is written; 4 keeps the chain of 5 |

The longest chain ends at i = 4: `3 5 4`.

#### Java code

```java title="Alternative: a Fenwick tree over the places"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = nextInt(in);
        int m = nextInt(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = nextInt(in);
        }
        int[] place = new int[Math.max(n, m) + 1];   // place[v]: position of v in b, 0 = not in b
        for (int j = 1; j <= m; j++) {
            place[nextInt(in)] = j;
        }

        int[] tree = new int[m + 1];             // each node: index of the best chain end in its range, -1 = none
        Arrays.fill(tree, -1);
        int[] length = new int[n];
        int[] before = new int[n];
        int end = -1;
        for (int i = 0; i < n; i++) {
            int p = place[a[i]];
            if (p == 0) {
                continue;
            }
            int best = -1;                       // longest chain that ends before place p
            for (int node = p - 1; node > 0; node -= node & -node) {
                best = longer(length, best, tree[node]);
            }
            length[i] = best == -1 ? 1 : length[best] + 1;
            before[i] = best;
            for (int node = p; node <= m; node += node & -node) {
                tree[node] = longer(length, tree[node], i);
            }
            end = longer(length, end, i);
        }
        int[] answer = new int[length[end]];
        for (int i = end, k = answer.length - 1; i != -1; i = before[i]) {
            answer[k--] = a[i];                  // the chain comes out backwards
        }
        StringBuilder out = new StringBuilder();
        out.append(answer.length).append('\n');
        for (int value : answer) {
            out.append(value).append(' ');
        }
        System.out.println(out);
    }

    /** Of two chain ends, the one with the longer chain. -1 means "no chain". */
    static int longer(int[] length, int x, int y) {
        if (x == -1 || y == -1) {
            return Math.max(x, y);
        }
        return length[y] > length[x] ? y : x;
    }

    static int nextInt(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m + n log m)**: one query and one update per element, each with at most about log₂ m steps.

#### Space complexity

**O(n + m)**: the tree, the lengths, the links and the places.

## 5. Comparison table

n and m are the lengths of the two arrays. Nothing depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all subsequences (only for small n) | O(2^n · (n + m)) | O(2^n · (n + m)) | O(1) |
| 2. A table over both arrays (only for small n and m) | O(n · m) | O(n · m) | O(n · m) |
| 3. Places, quadratic (too slow) | O(m + n²) | O(m + n²) | O(n + m) |
| 4. One chain per length, binary search | O(m + n log n) | O(m + n log n) | O(n + m) |
| Alternative: Fenwick tree | O(m + n log m) | O(m + n log m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all subsequences | Correct by inspection | Useless above about 20 elements | To test the others |
| 2. A table over both arrays | Works for any two sequences, also with repeated values | 4 · 10^10 entries here | Short sequences, or many repeated values |
| 3. Places, quadratic | Shows the main idea with a simple loop | 2 · 10^10 comparisons for the largest input | As the step before the binary search |
| 4. One chain per length | Fast, little code | The row is easily mistaken for the answer | The answer |
| Alternative: Fenwick tree | Also works with weights | More code | When each element has a value |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The first half, replacing numbers by places, is the idea of this problem. The second half is a standard algorithm.

**Is it optimal?** The input has n + m numbers. In the worst case, a correct program must look at essentially all of them, so nothing beats O(n + m). The remaining factor log n is small. In a model that only compares places, finding the length of a longest increasing subsequence is known to need about n log n comparisons in the worst case.

**When the table is better:** if values repeat often, a number has many places and the trick loses its advantage. For two short strings, the table is the right choice.

**When to stop:** when the links work and you have traced a case in which the row and the answer differ.

## 7. Interview script: code it and test it

### What I say while coding

> "I read with a `StreamTokenizer`. The numbers are at most 200,000, so it's no problem that it delivers them as `double`."

> "I store a, but not b. For b, I only need the place of each number. The array is indexed by number, so its size is the larger of n and m, plus one. Places start at 1. Then 0 can mean 'not in b'."

> "`endAt` stores indices of a, not places. From an index I get both the number and the place."

> "The binary search looks for the first chain that ends at p or later. All places are different, so 'equal' never happens."

> "I set the link before I write the new entry. For k = 0 there is no element before it, so −1."

> "At the end, `size` is at least 1, because the number 1 is in both arrays. I start at the last entry, follow the links, and fill the answer from the back."

### Testing out loud

**Normal case:** `3 5 1 6 4 2` and `1 3 2 5 4`. The dry run gives `3 5 4`. In a the indices are 0, 1, 4, in b the places are 2, 4, 5. Correct.

**The CSES example:** the places of `3 1 2 8 5 7 6 4` in `6 5 1 2 3 4` are 5, 3, 4, –, 2, –, 1, 6. At the end, the row holds the numbers 6, 2, 4. The links give 4, 2, 1, so the output is `1 2 4`. Correct.

**One element each:** place 1, `size` = 1, output `1` and `1`.

**Equal arrays:** `2 4 1 3` twice. The places are 1, 2, 3, 4. Each element makes a new length, and the whole array is printed.

**Reversed:** `1 2 3 4` and `4 3 2 1`. The places are 4, 3, 2, 1. Each element replaces the first entry, `size` stays 1. The output is `1` and `4`.

**Different lengths:** `1` against `4 2 1 3`: place 3, output `1`, `1`. The other way round, `4 2 1 3` against `1`: the 4, the 2 and the 3 have no place, and the 1 remains. The same output.

**The last element is not in the answer:** `1 2 3` against `3 1 2`. The places are 2, 3, 1. The row ends as 1, 3, the numbers 3 and 2. The link of 2 points to 1. The output is `1 2`. Correct.

**The largest input:** for n = m = 200,000 I ran random orders, nearly sorted orders, equal arrays and reversed arrays, and checked the result with another method.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different lengths, any answer, never empty |
| Example by hand | 3 min | Places in b, lines that cross |
| The table, in words | 3 min | n · m, too large here |
| From two arrays to one row | 4 min | Why the places must increase |
| Longest increasing choice | 7 min | Quadratic first, then one chain per length |
| Code | 9 min | Reading, search, links, output |
| Trace | 6 min | A case in which an entry is replaced |
| Challenges and follow-ups | the rest, about 10 min | Repeated values, weights |

**Where the time should go:** the step from two arrays to one row, and the links. If you know the fast algorithm for increasing subsequences, the rest is quick.

**If you get stuck:**

1. Draw both arrays with lines between equal numbers. Ask which lines may be chosen together.
2. If you don't remember the binary search version, write the quadratic one. It has the right idea, and you can improve it.
3. If you are not sure which entry to replace, use an example with three elements: places 2, 3, 1.
4. If the output is wrong but the length is right, look at how you build the sequence. You are probably printing the row.

## 9. Interviewer challenges

### About correctness

#### Why don't you print `endAt`? It has the right length.

**What they are testing:** whether you know what the array means.

**How to reason:** each entry was written at another time, by another chain.

**What I say:** "Entry k is the best end for length k + 1, and nothing more. A later element can replace an early entry, but the longer chains were built on the old one. For `1 2 3` and `3 1 2`, the entries at the end are the numbers 3 and 2. In the first array, 3 comes after 2, so `3 2` isn't a subsequence. The links give `1 2`."

**Nuance:** for some inputs, the entries happen to be a valid answer. A few lucky tests prove nothing. Use a case in which the last element replaces an earlier entry.

#### Can `size` be 0 at the end? You read `endAt[size - 1]`.

**What they are testing:** whether you check the borders of your own code.

**How to reason:** look for a number that is in both arrays for sure.

**What I say:** "Both arrays have at least one element, and both are permutations starting from 1. So the number 1 is in both, and the first element with a place makes `size` 1. If the arrays could be arbitrary, I would have to handle an empty answer."

**Nuance:** this depends on the guarantee that they are permutations. If you use the code for arrays with other numbers, add the check.

### About complexity

#### Why is the general longest common subsequence slower than this one?

**What they are testing:** whether you see which property you use.

**How to reason:** count the pairs of equal elements.

**What I say:** "The work depends on the pairs (i, j) with a[i] = b[j]. For permutations there are at most min(n, m) such pairs, one for each number. In general there can be n times m, for example if all elements are equal. Then I'm back at the size of the table."

**Nuance:** with few repetitions, the method still works. Replace each a[i] by all its places in b, in decreasing order, so that no two places of the same element can follow each other. The time is then O(r log r) for r pairs, plus the time to find them.

#### Would the binary search still be right for a row that isn't sorted?

**What they are testing:** whether you can justify the search.

**How to reason:** binary search needs an order. Show that the row always has one.

**What I say:** "No, but the row is always sorted. A best chain of length k + 1 contains a chain of length k that ends at a smaller place. So the entry for k is smaller than the entry for k + 1. And my update keeps that: I replace the first entry that is at least p, so the entries before it are smaller and the ones after it are larger."

**Nuance:** the places are sorted, the indices in `endAt` are not. In the dry run, the indices at the end are 2, 5, 4. The comparison must use the places.

## 10. Follow-up questions the interviewer might ask

**"Only the length is asked."**
Drop the links and store places instead of indices in the row. O(m + n log n) time, O(n + m) memory. The code becomes a few lines shorter.

**"How many numbers must be deleted and inserted to turn a into b?"**
Everything outside a longest common subsequence has to go or to be added: (n − L) deletions and (m − L) insertions. O(m + n log n) time and O(n + m) memory.

**"The arrays may contain repeated values."**
Use all places of a value, from right to left, as described in the challenge above. O(r log r) time for r pairs of equal elements, and O(r) memory for the links. If r is close to n · m, take the table with O(n · m).

**"Each number has a weight, and the largest total weight is wanted."**
Use the Fenwick tree, and store the largest weight instead of the length. O(m + n log m) time, O(n + m) memory. This works for positive weights, since the values in the tree only grow.

**"Find the longest subsequence that three permutations have in common."**
An element now has a place in b and a place in c, and both must increase. The quadratic method still works with a second comparison: O(n²) time, O(n) memory. Faster methods need a structure for two dimensions, such as divide and conquer over one of them, with O(n log² n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Building the large table because the name of the problem is known.** "Longest common subsequence" suggests n · m. Read the limits first. The word "permutation" is the important one.
- **Looking for an increasing sequence of the numbers themselves.** The numbers must be replaced by their places in b. Without that, the CSES example gives `1 2 5 6`, and in b the 6 is the first element.
- **Trying to match the sample output exactly.** Any longest sequence is right.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Printing the row instead of following the links
> For `1 2 3` and `3 1 2`, the program prints `3 2`. For the CSES example it prints `6 2 4`. The length is right both times.

> [!MISTAKE] Making the array of places too small
> With size n + 1, the input `1` against `4 2 1 3` ends with an `ArrayIndexOutOfBoundsException`, because the 4 has no entry. The CSES example does not show this, because there n is larger than m.

- **Not skipping numbers without a place:** they get place 0 and look as if they came before everything. For `4 2 1 3` against `1`, the output is `2 1`, and the 2 is not in b.
- **Forgetting that the links run backwards:** the CSES example gives `4 2 1`.
- **Comparing indices instead of places in the binary search:** the indices in `endAt` are not sorted.

## 12. Pattern recognition

**The pattern:** turn two sequences into one. If every value has one position in the other sequence, "same order in both" becomes "increasing positions". Then use the longest increasing subsequence.

The problem list puts this problem in the backtracking group, next to other problems about permutations. It is not a backtracking problem. Choosing and undoing would lead back to Approach 1, with 2^n possibilities. The limit of 2 · 10^5 tells you that before you start: a search over choices belongs to n around 20.

**Signals in the problem statement:**

- "Permutation" or "all values different", together with a question about order.
- Two sequences, and limits that rule out n · m.
- "Lines that do not cross" or "keep the order in both".

**Related problems in this list:**

- [[cses-increasing-subsequence|Increasing Subsequence]]: the second half of this problem alone, and only the length.
- [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]]: the same with smaller limits.
- [[cses-longest-common-subsequence|Longest Common Subsequence]]: the general case with repeated values, where the table is right.
- [[cses-collecting-numbers|Collecting Numbers]]: also looks at the positions of the values instead of the values.
- [[cses-towers|Towers]]: the same kind of binary search over a sorted row of ends.

**Takeaway:** when a famous problem comes with an extra guarantee, ask what the guarantee makes possible. Here it turns a table into one row.

## 13. 60-second revision card

**Key insight:** replace each number of a by its place in b. A common subsequence is an increasing sequence of places.

**Invariant:** `endAt[k]` is the end of the chain of length k + 1 with the smallest possible last place. The places in this row increase.

**Complexity:** O(m + n log n) time, O(n + m) memory.

**Code skeleton:**

```java title="Permutation Subsequence: places, one end per length, links"
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                 // use faster input for the judge
        int n = in.nextInt(), m = in.nextInt(), size = 0;
        int[] a = new int[n], place = new int[Math.max(n, m) + 1];
        for (int i = 0; i < n; i++) a[i] = in.nextInt();
        for (int j = 1; j <= m; j++) place[in.nextInt()] = j;
        int[] endAt = new int[n], before = new int[n];
        for (int i = 0; i < n; i++) {
            if (place[a[i]] == 0) continue;                  // not in b
            int low = 0, high = size;
            while (low < high) {                             // first end at this place or later
                int mid = (low + high) / 2;
                if (place[a[endAt[mid]]] < place[a[i]]) low = mid + 1;
                else high = mid;
            }
            before[i] = low == 0 ? -1 : endAt[low - 1];
            endAt[low] = i;
            size = Math.max(size, low + 1);
        }
        Deque<String> answer = new ArrayDeque<>();
        for (int i = endAt[size - 1]; i != -1; i = before[i]) answer.addFirst("" + a[i]);
        System.out.println(size + "\n" + String.join(" ", answer));
    }
}
```

**Main traps:**

- The row of ends is not the answer. Follow the links.
- The array of places needs room for the larger of n and m.
- Skip the numbers that are not in b.
- Compare places, not indices.

**What to say in one breath:** "Each number has one place in the other array, so I turn the first array into a row of places and look for the longest increasing subsequence. For each length I keep the smallest end, find the position of each new element by binary search, and store a link to the element before it. The links give the sequence. That's n log n."
