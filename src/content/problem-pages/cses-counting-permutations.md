---
problemId: cses-counting-permutations
title: Counting Permutations
source: cses
sourceUrl: https://cses.fi/problemset/task/1075
difficulty: hard
patterns: [counting, dp, combinatorics, inclusion-exclusion]
relatedLessons: [a11-2d-dp, a9-permutations, a11-bitmask-dp, a11-state-machine-dp, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

Write the numbers 1, 2, …, n in a row, each one once. Such a row is called a permutation. The row is beautiful if no two neighbours differ by exactly 1. So 3 may not stand next to 2 or 4. Count the beautiful rows and print the count modulo 10^9 + 7. This means: print the remainder of the count when it is divided by 10^9 + 7.

**Example 1** (the CSES example)

- Input: `5`
- Output: `14`
- Why: there are 120 rows of the numbers 1 to 5. One of the 14 beautiful ones is `1 3 5 2 4`. The row `1 3 4 2 5` doesn't count, because 3 and 4 are neighbours.

**Example 2** (an extra example)

- Input: `4`
- Output: `2`
- Why: only `2 4 1 3` and `3 1 4 2` work. The numbers 2 and 3 have a single possible neighbour each (4 and 1), so they must stand at the two ends.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input is one number, so all the work is in the idea.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Find the answers for n = 1, 2, 3 and 4 by hand.
3. Write a program that tries all rows, and note the answers up to n = 8. You will need them to test better ideas.
4. Take one row of the numbers 1 to 4. Ask what can happen when you put the 5 into it.
5. Test with n = 5 (14), n = 10 (479306) and n = 1000 (711794305).

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take a beautiful row and remove its largest number. Is the shorter row always beautiful too? If not, how many forbidden pairs can it have?

> [!HINT] Hint 2: the kind of tool you need
> Build the rows by inserting 1, then 2, then 3, and so on, each time into any gap. Don't store the rows. Store only how many rows there are for each number of forbidden pairs. This is dynamic programming: a table of counts, in which each line is computed from the line before it.

> [!HINT] Hint 3: almost the whole plan
> The number i + 1 can stand in any of i + 1 gaps. Two of these gaps are beside i, and there a new forbidden pair appears. Some gaps lie inside a forbidden pair, and there the pair disappears. You can count all kinds of gaps if you know two facts about the row: the number b of forbidden pairs, and whether i stands next to i − 1. So keep two tables, one for each answer to the second question. At the end, take the rows with b = 0.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 1, n = 2 and n = 3 give 0
- [ ] n = 4 gives 2, n = 5 gives 14, n = 6 gives 90
- [ ] n = 1000 gives 711794305
- [ ] I can say why the number of forbidden pairs alone is not enough
- [ ] I can say why no row is counted twice

## 3. Interview script: understand the problem (≈3 min)

**Me:** I arrange the numbers 1 to n so that neighbours never differ by 1. Is it a row or a circle? Do the first and the last number count as neighbours?

**Interviewer:** A row. The ends are not neighbours.

**Me:** And a row and its reverse are two different ones?

**Interviewer:** Yes. For n = 4 the answer is 2, and the two rows are each other's reverse.

**Me:** Let me find them by hand. I write down who may stand next to whom.

```text
n = 4         allowed neighbours
   1             3, 4
   2             4
   3             1
   4             1, 2

2 has one allowed neighbour, so it stands at an end.  Same for 3.
2 - 4 - 1 - 3      and backwards      3 - 1 - 4 - 2
```

**Me:** For n = 2 and n = 3 nothing works: with three numbers, the 2 has no allowed neighbour at all. For n = 1 there's one row, and it has no neighbours, so it counts?

**Interviewer:** It counts. The answer is 1.

**Me:** The answer grows like n!, so I calculate with remainders all the time. I only add and multiply, and there remainders are safe.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 1000 | n² is 10^6 steps, which is easy. n! or 2^n is hopeless. |
| Modulo 10^9 + 7 | From n = 14 on, the count is larger than the modulus. |
| Difference exactly 1 | Each number has at most two forbidden neighbours. |
| Time limit 1 s | O(n²) fits well, and even O(n² log n) would. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A row, not a circle | There are two ends, where a number has one neighbour only. |
| The reverse is another row | I don't divide by 2. |
| n = 1 gives 1 | A row without neighbours is beautiful. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is exactly one number | There are no test cases in a loop. |
| Only the count is wanted | I don't have to build a beautiful row. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- n = 2 and n = 3: the answer is 0.
- n = 4: the first n > 1 with a beautiful row.
- n = 14: the first answer above the modulus.
- n = 1000: the largest input.

## 4. Think out loud: from first idea to best solution

> "Trying all rows is the definition. It repeats work: how a row can go on depends only on the numbers used so far and on the last number. That gives a table over sets, but there are 2^n sets. So filling places from left to right remembers too much. Another way to build rows is to insert the numbers by size. Then I need to remember only two small facts."

### Approach 1: Build every row (too slow)

#### What I say out loud

> "I fill the places from left to right. For each place I try every unused number that doesn't differ by 1 from the number before it. Each time all places are full, I count one row."

#### Intuition

This is backtracking (see [[a9-permutations|Permutations]]): make a choice, go on, and take the choice back. Here is the search for n = 4, for the first numbers 1 and 2. The numbers 3 and 4 give the mirror picture: replace each v by 5 − v.

```mermaid title="Search for n = 4, first number 1 or 2"
flowchart TD
    R["empty row"] --> A["1"]
    R --> B["2"]
    A --> A3["1 3"]
    A --> A4["1 4"]
    A3 --> X1["X: 2 and 4 are both next to 3"]
    A4 --> A42["1 4 2"]
    A42 --> X2["X: only 3 is left, next to 2"]
    B --> B4["2 4"]
    B4 --> B41["2 4 1"]
    B41 --> OK["2 4 1 3: count it"]
```

Notice the dead ends. The search finds out late that a start can't be completed.

#### Algorithm

1. `place(count, last)`: if `count` is n, add 1 to the total.
2. Otherwise try each v from 1 to n. Skip it if it is used, or if it differs by 1 from `last`.
3. Mark v, call `place(count + 1, v)`, and unmark v.

#### Why it is correct

Every beautiful row is reached by exactly one sequence of choices: its own numbers from left to right. A row with a forbidden pair is never completed, because the second number of the pair is skipped.

#### Dry run

n = 4. The program makes 17 calls. These are the 8 calls for the first number 1 or 2, after the call with the empty row.

| Row | Skipped because of the last number | Tried next |
|---|---|---|
| `1` | 2 | 3, 4 |
| `1 3` | 2, 4 | nothing, dead end |
| `1 4` | 3 | 2 |
| `1 4 2` | 3 | nothing, dead end |
| `2` | 1, 3 | 4 |
| `2 4` | 3 | 1 |
| `2 4 1` | | 3 |
| `2 4 1 3` | | full, total = 1 |

The other 8 calls start with 3 or 4 and find `3 1 4 2`. The total is **2**.

#### Java code

```java title="Approach 1: build every row (only for small n)"
import java.util.Scanner;

public class Main {
    static int n;
    static long total;
    static boolean[] used;

    public static void main(String[] args) {
        n = new Scanner(System.in).nextInt();
        total = 0;
        used = new boolean[n + 1];
        place(0, 0);
        System.out.println(total % 1_000_000_007);
    }

    /** The first count places are filled, and the last of them holds the number last. */
    static void place(int count, int last) {
        if (count == n) {
            total++;
            return;
        }
        for (int v = 1; v <= n; v++) {
            if (used[v]) continue;
            if (count > 0 && Math.abs(v - last) == 1) continue;     // a forbidden neighbour
            used[v] = true;
            place(count + 1, v);
            used[v] = false;
        }
    }
}
```

#### Time complexity

**O(n · n!)** in the worst case: at most n! rows of each length can be started, and each call tries n numbers. For n = 10, I counted 1,635,971 calls, and for n = 11 there were 17,655,502. So one more number costs about eleven times as much. n = 1000 is out of reach.

#### Space complexity

**O(n)** for the marks and the recursion, which is n + 1 calls deep.

#### The bridge to the next approach

> "Compare the unfinished rows `1 3 5` and `3 1 5`, for a larger n. Both have used the numbers 1, 3 and 5, and both end with 5. So they can be completed in exactly the same ways. The search does this work twice. I can put all rows with the same set and the same last number together."

### Approach 2: A table over sets of used numbers (too slow)

#### What I say out loud

> "For the future, two things about an unfinished row matter: which numbers are used, and which one is last. For each such pair I store how many rows there are. A set of numbers is written as the bits of an `int`."

#### Intuition

A set can be stored in one number: bit 0 stands for the number 1, bit 1 for the number 2, and so on (see [[a13-bitmasking|Bitmasking]]). `1 << v` is the number that has only bit v, `set & (1 << v)` asks whether it is in the set, and `set | (1 << v)` adds it. This is called dynamic programming over subsets, as on [[cses-hamiltonian-flights|Hamiltonian Flights]].

#### Algorithm

1. Each row of one number: `ways[{v}][v] = 1`.
2. Go through the sets from small to large codes. For each last number with some ways, add every unused number v that doesn't differ by 1 from it.
3. Add up the ways of the full set over all last numbers.

#### Why it is correct

`ways[set][last]` is the number of allowed rows that use exactly this set and end with `last`. Each such row comes from exactly one shorter row, the one without its last number. Adding a number makes the code of the set larger. So when a set is used, everything that leads to it is already added.

#### Dry run

n = 4. In the binary code, the rightmost bit is the number 1.

| Set | Bits | Last | Ways | Can add |
|---|---|---|---|---|
| {1} | 0001 | 1 | 1 | 3, 4 |
| {2} | 0010 | 2 | 1 | 4 |
| {3} | 0100 | 3 | 1 | 1 |
| {1, 3} | 0101 | 1 | 1 | 4 |
| {1, 3} | 0101 | 3 | 1 | nothing |
| {4} | 1000 | 4 | 1 | 1, 2 |
| {1, 4} | 1001 | 1 | 1 | 3 |
| {1, 4} | 1001 | 4 | 1 | 2 |
| {2, 4} | 1010 | 2 | 1 | nothing |
| {2, 4} | 1010 | 4 | 1 | 1 |
| {1, 2, 4} | 1011 | 1 | 1 | 3 |
| {1, 2, 4} | 1011 | 2 | 1 | nothing |
| {1, 3, 4} | 1101 | 3 | 1 | nothing |
| {1, 3, 4} | 1101 | 4 | 1 | 2 |
| {1, 2, 3, 4} | 1111 | 2 | 1 | full |
| {1, 2, 3, 4} | 1111 | 3 | 1 | full |

The full set has 1 + 1 = **2** ways.

#### Java code

```java title="Approach 2: a table over sets (only for small n)"
import java.util.Scanner;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        System.out.println(countBySets(n));
    }

    static long countBySets(int n) {
        int[][] ways = new int[1 << n][n];              // ways[set][last], the number v is bit v - 1
        for (int v = 0; v < n; v++) ways[1 << v][v] = 1;
        for (int set = 1; set < 1 << n; set++) {
            for (int last = 0; last < n; last++) {
                if (ways[set][last] == 0) continue;
                for (int v = 0; v < n; v++) {
                    if ((set & (1 << v)) != 0 || Math.abs(v - last) == 1) continue;
                    int bigger = set | (1 << v);
                    ways[bigger][v] = (ways[bigger][v] + ways[set][last]) % MOD;
                }
            }
        }
        long total = 0;
        for (int last = 0; last < n; last++) total += ways[(1 << n) - 1][last];
        return total % MOD;
    }
}
```

#### Time complexity

**O(2^n · n²)**: for each of the 2^n sets there are n last numbers, and for each one n numbers to add. For n = 16 that is at most 17 million steps. For n = 20 it is about 420 million.

#### Space complexity

**O(2^n · n)**. For n = 20 the table takes 84 MB. For n = 1000 it can't exist.

#### The bridge to the next approach

> "I remember the whole set, because any unused number may come next. That's the price of going from left to right. What if I choose another order? I insert the numbers by size: first 1, then 2, then 3. Then I always know which numbers are in the row: 1 to i. I don't need the set any more.
>
> But then a forbidden pair isn't final. In `1 2` the pair can be separated later, by a number that goes between them: `1 4 2`. So I must allow forbidden pairs on the way and count them. How many of them will the next number create or destroy?"

### Approach 3: Insert the numbers by size (recommended)

#### What I say out loud

> "I start with the row 1 and insert 2, 3, up to n, each into any gap. I call two neighbours that differ by 1 a bad pair. The number i + 1 can only make a bad pair with i, because i + 2 isn't there yet. And it destroys a bad pair if it goes between its two numbers. So I count rows by the number of bad pairs. I also need to know if i stands next to i − 1, because then one of the gaps beside i lies inside a bad pair."

#### Intuition

Let me insert 5 into the row `2 1 4 3`. It has b = 2 bad pairs, `2 1` and `4 3`, and the largest number 4 stands next to 3.

```text
row            2   1   4   3            bad pairs: (2 1) and (4 3)
gaps         A   B   C   D   E

A   5 2 1 4 3    2 bad pairs    nothing happens
B   2 5 1 4 3    1 bad pair     splits (2 1)
C   2 1 5 4 3    3 bad pairs    new pair (5 4)
D   2 1 4 5 3    2 bad pairs    new pair (4 5), but splits (4 3)
E   2 1 4 3 5    2 bad pairs    nothing happens
```

The two gaps C and D are beside the 4. A new bad pair appears there. But in D an old one disappears at the same time. That's why I must know if 4 and 3 stand together. If they don't, both gaps beside 4 behave like C.

So for a row of the numbers 1 to `size` with b bad pairs, the `size + 1` gaps fall into four groups:

| Gap | How many, if `size` is apart from `size - 1` | How many, if they are together | New number of bad pairs | Are the two largest together now? |
|---|---|---|---|---|
| Beside `size`, no pair is split | 2 | 1 | b + 1 | yes |
| Between `size` and `size - 1` | 0 | 1 | b | yes |
| Inside another bad pair | b | b − 1 | b − 1 | no |
| Any other gap | size − 1 − b | size − b | b | no |

Check the sums: both columns give size + 1 gaps.

I keep two tables of counts: `apart[b]` and `together[b]`. The arrows show how the rows with three numbers turn into the rows with four numbers. Each arrow carries the number of new rows.

```mermaid title="From 3 numbers to 4 numbers: every arrow is one kind of gap"
flowchart LR
    A1["size 3, apart, b = 1: 2 rows"]
    T1["size 3, together, b = 1: 2 rows"]
    T2["size 3, together, b = 2: 2 rows"]
    A1 -->|"2 · 1"| N0["size 4, apart, b = 0: 2 rows"]
    A1 -->|"2 · 1"| N1["size 4, apart, b = 1: 8 rows"]
    A1 -->|"2 · 2"| M2["size 4, together, b = 2: 8 rows"]
    T1 -->|"2 · 2"| N1
    T1 -->|"2 · 1"| M2
    T1 -->|"2 · 1"| M1["size 4, together, b = 1: 2 rows"]
    T2 -->|"2 · 1"| N1
    T2 -->|"2 · 1"| N2["size 4, apart, b = 2: 2 rows"]
    T2 -->|"2 · 1"| M2
    T2 -->|"2 · 1"| M3["size 4, together, b = 3: 2 rows"]
```

Notice the top box on the right. It is the answer for n = 4. All of it comes from rows that were *not* beautiful. The new boxes contain 2 + 8 + 8 + 2 + 2 + 2 = 24 = 4! rows, so nothing is lost.

#### Algorithm

1. For size 1: `apart[0] = 1`, everything else is 0.
2. For each size from 1 to n − 1, compute the counts for `size + 1` with the four lines of the table.
3. Take remainders.
4. Print `apart[0]`. If the two largest numbers are together, there is at least one bad pair, so `together[0]` is always 0.

#### Why it is correct

**Every row is built exactly once.** Take any row of 1 to n and remove n, then n − 1, and so on. That leads back to the row `1` in one way only. Read backwards, it is the only way to build the row by insertions. So the insertions reach each of the n! rows once.

**The counts are right.** Suppose `apart` and `together` are right for `size`. I insert `size + 1`.

- *New bad pairs.* The only number in the row that differs by 1 from `size + 1` is `size`. So a new bad pair appears only in the two gaps directly beside `size`. These two gaps always exist, also at the end of the row.
- *Destroyed bad pairs.* A pair of neighbours is separated only if the new number goes between them. Each bad pair has its own gap.
- *Both at once.* This happens in a gap beside `size` that lies inside a bad pair. That bad pair contains `size`, so its other number is `size - 1`, because `size + 1` wasn't there before. So it happens in one gap if the two are together, and never if they are apart.
- *The rest* is the remaining number of gaps, out of `size + 1`.
- *The flag.* After the step, the two largest numbers are `size + 1` and `size`. They are together exactly if I chose a gap beside `size`.

So the four lines of the table cover each gap once, and all new counts are right. At the end, a beautiful row is a row with b = 0.

**The 30-second version to say to the interviewer:**

> "I insert the numbers from 1 to n, so each permutation is built in exactly one way. I count the permutations by the number of adjacent pairs with difference 1. The new number i + 1 makes such a pair only beside i, so in two gaps. It breaks a pair if it goes between its two numbers. The only special gap is the one between i and i − 1, because there both things happen. So I store one more bit: are i and i − 1 adjacent? That's n times 2n states with constant work, about a million steps."

#### Dry run

Example 1, n = 5. The column "from" uses the counts of the line before it.

| size after the step | apart, b = 0, 1, 2, 3 | together, b = 0, 1, 2, 3, 4 | What happened |
|---|---|---|---|
| 1 | 1, 0, 0, 0 | 0, 0, 0, 0, 0 | the row `1` |
| 2 | 0, 0, 0, 0 | 0, 2, 0, 0, 0 | `2 1` and `1 2` |
| 3 | 0, 2, 0, 0 | 0, 2, 2, 0, 0 | `3 1 2` and `2 1 3` are apart, the others have 3 beside 2 |
| 4 | 2, 8, 2, 0 | 0, 2, 8, 2, 0 | `apart[0]` = 2 · 1 + 2 · 0, from one bad pair |
| 5 | **14**, 34, 22, 2 | 0, 6, 26, 14, 2 | `apart[0]` = 8 · 1 + 2 · 0 + 2 · (4 − 1 − 0) |

In the last line, 8 rows with one bad pair that is not `4 3` have one gap each that repairs them. The 2 beautiful rows of four numbers have 3 gaps each that are not beside the 4. That gives 8 + 6 = 14.

#### Java code

```java title="Approach 3: insert the numbers by size (recommended)"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        // rows of 1..size with b bad pairs, by the question whether size stands next to size - 1
        long[] apart = new long[n + 1], together = new long[n + 1];
        apart[0] = 1;                                           // the row "1"
        for (int size = 1; size < n; size++) {                  // insert the number size + 1
            long[] nextApart = new long[n + 1], nextTogether = new long[n + 1];
            for (int b = 0; b < size; b++) {
                long a = apart[b], t = together[b];
                nextTogether[b + 1] += 2 * a + t;               // next to size, no bad pair is split
                nextTogether[b] += t;                           // between size and size - 1
                if (b > 0) nextApart[b - 1] += a * b + t * (b - 1);     // into another bad pair
                nextApart[b] += a * (size - 1 - b) + t * (size - b);    // into any other gap
            }
            for (int b = 0; b <= size; b++) {
                apart[b] = nextApart[b] % MOD;
                together[b] = nextTogether[b] % MOD;
            }
        }
        System.out.println(apart[0]);
    }
}
```

One line of input needs no fast reader, so `Scanner` is fine.

#### Time complexity

**O(n²)**. The inner loop runs `size` times, so there are 1 + 2 + … + 999 = 499,500 rounds with a few multiplications each. The copy loop is as long again. By the rough rule of 10^8 simple steps per second, that is about a hundredth of a second.

**Is a `long` large enough before the remainder is taken?** All stored counts are below 10^9 + 7, and the factors b and size are at most 1000. So the sums stay below about 10^13.

#### Space complexity

**O(n)**: four arrays with n + 1 entries. Only the last line of the table is needed.

#### The bridge to the next approach

> "This is the version I hand in. But it carries the rows with 1, 2, 3 bad pairs along, although only b = 0 is wanted. There are two other views of the problem. One counts rows with chosen bad pairs and corrects with plus and minus. The other one is a formula from the literature that needs only the last four answers."

### Alternative: Glue numbers together and correct with signs

#### What I say out loud

> "I choose some of the pairs (1, 2), (2, 3), …, (n − 1, n) and demand that at least these are neighbours. Such rows are easy to count: chosen pairs glue the numbers into blocks. Then inclusion-exclusion removes the rows with bad pairs."

#### Intuition

[[cses-prime-multiples|Prime Multiples]] explains inclusion-exclusion: add the total, subtract what has one property, add back what has two, and so on. Here the properties are the n − 1 possible bad pairs.

Suppose the pairs (1, 2), (2, 3) and (5, 6) are chosen, with n = 6. The numbers are cut into three pieces:

```text
1 = 2 = 3   |   4   |   5 = 6          "=" glued,  "|" not glued

piece 123 stands in the row as 1 2 3 or as 3 2 1      2 ways
piece 4   has only one form                           1 way
piece 56  stands as 5 6 or as 6 5                     2 ways
the three pieces can be ordered in                 3! = 6 ways
                                          together   24 rows
```

Notice that a piece of three numbers has only two forms. The 2 must touch both 1 and 3, so it's in the middle.

What matters is only the number of pieces and how many of them are longer than one number.

#### Algorithm

For each number of `pieces` from 1 to n, there are `glued = n - pieces` chosen pairs.

1. For each possible number `longer` of pieces with at least two numbers, count the ways to cut: choose which pieces are the longer ones, `C(pieces, longer)`, and share the glued pairs among them so that each gets at least one, `C(glued - 1, longer - 1)`. Multiply by 2 for each longer piece.
2. Multiply by `pieces!` for the order.
3. Add the result if `glued` is even, and subtract it if `glued` is odd.

#### Why it is correct

**One row.** Take a row with exactly b bad pairs. It is counted once for every set of chosen pairs that is contained in its bad pairs. For b = 0 there is only the empty set, so it is counted once. For b ≥ 1, fix one of its bad pairs. Each chosen set without it has a partner, the same set with it. One is added, the other one is subtracted. So the row is counted 0 times in total.

**Sharing the glued pairs.** Put the `glued` pairs in a line. To split them into `longer` non-empty groups, choose `longer - 1` of the `glued - 1` places between them as borders. (Binomial coefficients are explained on [[cses-binomial-coefficients|Binomial Coefficients]].)

#### Dry run

Example 1, n = 5.

| pieces | glued | Ways to cut, with directions | pieces! | Term | total |
|---|---|---|---|---|---|
| 1 | 4 | 2 | 1 | + 2 | 2 |
| 2 | 3 | 12 | 2 | − 24 | −22 |
| 3 | 2 | 18 | 6 | + 108 | 86 |
| 4 | 1 | 8 | 24 | − 192 | −106 |
| 5 | 0 | 1 | 120 | + 120 | **14** |

The program adds 10^9 + 7 instead of storing the negative numbers.

#### Java code

```java title="Alternative: glued pieces with signs"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[][] choose = new long[n + 1][n + 1];               // Pascal's triangle
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        long total = 0, orders = 1;                             // orders = pieces!
        for (int pieces = 1; pieces <= n; pieces++) {
            orders = orders * pieces % MOD;
            int glued = n - pieces;
            long ways = glued == 0 ? 1 : 0, two = 1;            // two = 2^longer
            for (int longer = 1; longer <= Math.min(glued, pieces); longer++) {
                two = two * 2 % MOD;
                ways += two * (choose[pieces][longer] * choose[glued - 1][longer - 1] % MOD) % MOD;
            }
            long term = ways % MOD * orders % MOD;
            total += glued % 2 == 0 ? term : MOD - term;
        }
        System.out.println(total % MOD);
    }
}
```

#### Time complexity

**O(n²)**. Pascal's triangle has about n² / 2 additions. The two loops need the smaller one of `glued` and `pieces` as rounds, together 250,000 for n = 1000.

#### Space complexity

**O(n²)** for Pascal's triangle, about 8 MB. With tables of factorials it would be O(n).

#### The bridge to the next approach

> "Both methods need n² steps. If n were 10^6, I'd need something linear. This sequence of numbers is well known, and there is a recurrence for it."

### Alternative: A recurrence with four terms

#### What I say out loud

> "This is known as Hertzsprung's problem. There is a formula that computes each answer from the four answers before it. I know it from the literature. I can't derive it quickly, so I'd check it against another solution."

#### Intuition

```text
a(n) =   (n+1) · a(n-1)  -  (n-2) · a(n-2)
       - (n-5) · a(n-3)  +  (n-3) · a(n-4)

with a(0) = 1,  a(1) = 1,  a(2) = 0,  a(3) = 0
```

I don't see a short explanation for these factors, and I don't pretend to have one. That's the reason why this is not my main answer.

#### Algorithm

1. Store the first four values.
2. For i from 4 to n, compute the formula and take the remainder. The result must not be negative.

#### Why it is correct

I state the formula without a proof. What I did check: for every n from 1 to 1000, the result modulo 10^9 + 7 agrees with Approach 3. For n up to 8, it also agrees with a list of all rows. This makes a typing mistake very unlikely, but it isn't a proof for all n.

#### Dry run

Example 1.

| i | Formula | a(i) |
|---|---|---|
| 4 | 5 · 0 − 2 · 0 − (−1) · 1 + 1 · 1 | 2 |
| 5 | 6 · 2 − 3 · 0 − 0 · 0 + 2 · 1 | **14** |

Look at i = 4: the factor i − 5 is −1, so this term is added.

#### Java code

```java title="Alternative: recurrence with four terms"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[] a = new long[Math.max(n + 1, 4)];
        a[0] = 1;
        a[1] = 1;                                               // a[2] = a[3] = 0
        for (int i = 4; i <= n; i++) {
            long sum = (i + 1) * a[i - 1] - (i - 2) * a[i - 2] - (i - 5) * a[i - 3] + (i - 3) * a[i - 4];
            a[i] = Math.floorMod(sum, MOD);
        }
        System.out.println(a[n]);
    }
}
```

#### Time complexity

**O(n)**: four multiplications per step.

#### Space complexity

**O(n)** here. Four variables would be enough.

## 5. Comparison table

n = how many numbers there are. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every row (too slow) | O(n · n!) | O(n · n!) | O(n) |
| 2. Table over sets (too slow) | O(2^n · n²) | O(2^n · n²) | O(2^n · n) |
| 3. Insert by size | O(n²) | O(n²) | O(n) |
| Alternative: glued pieces | O(n²) | O(n²) | O(n²) |
| Alternative: recurrence | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every row (too slow) | It is the definition | Ends at about n = 11 | To check other solutions |
| 2. Table over sets (too slow) | Works for any rule about neighbours | Memory ends at about n = 20 | If the forbidden pairs have no pattern |
| 3. Insert by size | Provable at the board, short code | You must find the flag | The answer in an interview |
| Alternative: glued pieces | A closed sum | Signs, and more counting steps | If you think in inclusion-exclusion |
| Alternative: recurrence | Linear time | Hard to prove or to remember | If n is up to 10^6 and you may look it up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. You can derive it step by step and prove each line with a picture of the gaps.

**Is it optimal?** No. The recurrence needs only O(n) steps. For n ≤ 1000 this gains nothing you could notice.

**When another one is better in practice:** if the forbidden neighbours are given as an arbitrary list, Approach 3 doesn't work any more. Then Approach 2 is the honest choice for n up to about 20.

**Where to stop:** after Approach 3 with one line of the table in memory. If you happen to know the recurrence, mention it as something to look up. Don't build your answer on it.

## 7. Interview script: code it and test it

### What I say while coding

> "`apart` and `together` hold the rows of 1 to `size`. The index is the number of bad pairs."

> "I read a count and send it to the new tables. There are four kinds of gaps, so there are four targets."

> "`if (b > 0)` protects the index b − 1. For b = 0 there's no bad pair to split anyway."

> "The factor `size - 1 - b` is −1 only for b = `size`, which the loop never reaches. At most `size - 1` bad pairs fit into the row."

> "I take the remainders in the copy loop. Before that, the sums are far below the limit of a `long`."

### Testing out loud

**The normal case, n = 5:** traced above. It prints `14`. Correct.

**n = 1:** the loop doesn't run. `apart[0]` is 1. It prints `1`. Correct.

**n = 2:** one step from size 1: `together[1]` = 2 · 1 = 2, and `apart[0]` = 1 · (1 − 1 − 0) = 0. It prints `0`. Correct.

**n = 3:** `apart` is 0, 2, 0 and `together` is 0, 2, 2. It prints `0`. Correct.

**n = 4:** `apart` is 2, 8, 2 and `together` is 0, 2, 8, 2. The sum is 24 = 4!. It prints `2`. Correct.

**n = 14:** the exact answer is 11661506218. The program prints `661506141`, and that is 11661506218 − 11 · 1000000007. Correct.

**n = 1000:** it prints `711794305`. Both alternatives print the same.

**Official tests:** the site stores 12 of the 23 CSES tests: n = 1 to 10, 34 and 289. Approach 3 and both alternatives pass all of them. Approaches 1 and 2 pass the ten with n ≤ 10, and I didn't run them on the other two. My own tests compare every n up to 250 and many larger ones with a different counting method.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Row or circle, small cases by hand |
| All rows | 4 min | Backtracking, n! |
| Table over sets | 4 min | What an unfinished row must remember |
| Insertion | 12 min | The gaps of one row, the four groups, the flag |
| Code | 7 min | Two arrays, four targets |
| Test | 5 min | n = 1 to 5, the sum n! |
| Challenges and follow-ups | 8 min | Why the flag, linear formula |
| Reserve | 2 min | |

**Where the time should go:** into one row with all its gaps. If you draw `2 1 4 3` and try the five places for the 5, the whole solution is on the board.

**If you get stuck:**

1. If inserting seems to fail because bad pairs can be repaired later, allow them and count them.
2. If your numbers are wrong for n = 4, add up all entries of a line. The sum must be size!. This check finds most mistakes.
3. If you can't find the insertion idea, present the table over sets completely. It is correct, and it shows that you can define a state.

## 9. Interviewer challenges

### About the state

#### Why do you need the flag? Isn't the number of bad pairs enough?

**What they are testing:** whether the state is really sufficient, or only looks like it.

**How to reason:** find two rows with the same b and a different number of repairing gaps.

**What I say:** "Take `2 1 3` and `1 3 2`. Both have one bad pair. In `2 1 3`, I can put the 4 between 2 and 1. That gives the beautiful row `2 4 1 3`. In `1 3 2`, the bad pair is `3 2`. If the 4 goes between them, the pair 3, 4 appears. So this row can't become beautiful in one step. The same b leads to different futures, so b alone isn't a complete state."

**Nuance:** I tried the version without the flag, where both gaps beside `size` add a pair. It prints 2, 4, 24 and 128 for n = 3 to 6, instead of 0, 2, 14 and 90.

#### Why don't you extend only beautiful rows?

**What they are testing:** whether you noticed that beautiful rows can have ugly parts.

**How to reason:** remove the largest number from `2 4 1 3`.

**What I say:** "Without the 4, it's `2 1 3`, and that has a bad pair. So beautiful rows can come from rows that aren't beautiful. In fact there's no beautiful row for n = 3 at all. If I extended only those, every later answer would be 0."

**Nuance:** one number can repair at most one bad pair. So a row with more bad pairs than numbers still to come is hopeless. You could cut the table there and save about half of the work.

#### How do you know that no row is counted twice?

**What they are testing:** the basic question for every counting solution.

**How to reason:** go backwards.

**What I say:** "Take a finished row and remove the numbers from n down to 2. Each step is forced, so there's only one history. And different gaps give different rows, since the new number stands at a different place. So insertion histories and rows match one to one. As a check, all entries of a line add up to size factorial."

**Nuance:** the check with the factorial works only without the modulus, or if you compare remainders.

### About the numbers

#### Where can the arithmetic go wrong?

**What they are testing:** care with remainders.

**How to reason:** look for the largest product and for subtractions.

**What I say:** "In Approach 3 all terms are at least 0, and the products stay below about 10^13. So nothing overflows. In the recurrence, there are subtractions. With `%`, Java keeps the sign, so the result can be negative. I use `Math.floorMod` there."

**Nuance:** with `%` instead, the recurrence still prints the right number for n = 14, but −796816858 instead of 203183149 for n = 15.

## 10. Follow-up questions the interviewer might ask

**"How many rows have exactly k bad pairs?"**
The table already knows it: `apart[k] + together[k]` at the end. For n = 4 the counts for k = 0 to 3 are 2, 10, 10 and 2. O(n²) time, O(n) space.

**"What if only v directly followed by v + 1 is forbidden, and v + 1 followed by v is fine?"**
Then the new number makes a bad pair in one gap only, right behind `size`. The bad pair that contains `size` has its gap in front of it. So the two never meet, and the flag isn't needed. One table with b is enough: O(n²) time, O(n) space.

**"Print one beautiful row."**
Write the even numbers first, then the odd ones: `2 4 1 3` or `2 4 6 1 3 5`. This works for n ≥ 4 and is the task [[cses-permutations|Permutations]]. O(n) time.

**"Answer up to 10^5 different values of n, each up to 1000."**
Run the insertion once up to 1000 and store `apart[0]` after each step. O(n² + q) time for q questions, O(n) space.

**"What if n is 10^6?"**
Then n² is too much. The recurrence with four terms needs 10^6 steps. O(n) time, O(1) space.

**"Which share of all rows is beautiful?"**
I divided the exact answers by n!. The share is 0.1321 for n = 10, 0.1353 for n = 100 and 0.1353 for n = 1000. So random shuffling until the row is beautiful takes about seven or eight attempts on average.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Extending only beautiful rows.** There is none for n = 3, so everything after it would be 0.
- **Forgetting the flag.** The program then prints 24 for n = 5 instead of 14 (verified).
- **Subtracting the rows with each bad pair, and stopping there.** For n = 4 that is 24 − 3 · 12 = −12. Rows with several bad pairs are removed several times.
- **Thinking that a block of three numbers has 3! forms.** It has two. The middle number must stay in the middle.

### Implementation mistakes

> [!MISTAKE] Counting the gap between the two largest numbers as another bad pair
> With `t * b` instead of `t * (b - 1)`, n = 4 gives `8` instead of 2, and n = 5 gives `40` instead of 14 (verified). The pair of `size` and `size - 1` already has its own line.

- **Letting both gaps beside `size` add a pair when they are together.** n = 4 still gives 2, but n = 5 gives `12` instead of 14 (verified). So test beyond n = 4.
- **Counting the two gaps beside `size` again as normal gaps.** With `size + 1` in the factors, n = 4 gives `28` (verified), more than all 24 rows.
- **No remainder.** n = 21 prints 6880329406055690790, which still fits into a `long`. For n = 34 the program prints a negative number (verified).
- **Leaving out the two directions in the alternative with pieces.** n = 5 gives `53` instead of 14 (verified).

## 12. Pattern recognition

**The pattern:** count permutations by inserting the elements in order of size. Store how many "faults" the row has, and count the gaps of each kind.

**Signals in the problem statement:**

- Count orders of 1 to n, and the rule is about neighbours with close values.
- n is about 1000 to 5000, so O(n²) is allowed and 2^n isn't.
- A fault can be repaired later by a number that goes in between.

**Related problems in this list:**

- [[cses-permutation-inversions|Permutation Inversions]]: the same insertion, and the table counts inversions instead of bad pairs.
- [[cses-collecting-numbers-distribution|Collecting Numbers Distribution]]: insertion again, with another number to keep track of.
- [[cses-counting-reorders|Counting Reorders]]: no equal neighbours in a string, with groups of equal letters.
- [[cses-permutations|Permutations]]: build one beautiful row.
- [[cses-prime-multiples|Prime Multiples]]: the inclusion-exclusion behind the alternative.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: the table over sets and the last element.

**Takeaway:** if building from left to right forces you to remember a set, try to insert the elements by size. Then the set is always known.

## 13. 60-second revision card

**Key insight:** insert `size + 1` into the row of 1 to `size`. It makes a bad pair only beside `size`, and it splits a bad pair if it goes inside one. The gap between `size` and `size - 1` does both.

**Invariant:** `apart[b]` and `together[b]` count the rows of 1 to `size` with b bad pairs, by whether `size` is beside `size - 1`. All entries add up to size!.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Counting Permutations by insertion"
import java.util.Scanner;

public class Main {
    static final long MOD = 1_000_000_007;

    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        long[] apart = new long[n + 1], together = new long[n + 1];
        apart[0] = 1;
        for (int size = 1; size < n; size++) {
            long[] nextApart = new long[n + 1], nextTogether = new long[n + 1];
            for (int b = 0; b < size; b++) {
                long a = apart[b], t = together[b];
                nextTogether[b + 1] = (nextTogether[b + 1] + 2 * a + t) % MOD;
                nextTogether[b] = (nextTogether[b] + t) % MOD;
                if (b > 0) nextApart[b - 1] = (nextApart[b - 1] + a * b + t * (b - 1)) % MOD;
                nextApart[b] = (nextApart[b] + a * (size - 1 - b) + t * (size - b)) % MOD;
            }
            apart = nextApart;
            together = nextTogether;
        }
        System.out.println(apart[0]);
    }
}
```

**Main traps:**

- The flag is necessary.
- `b - 1` and `size - b` for `together`, `b` and `size - 1 - b` for `apart`.
- Only `apart[0]` is the answer.
- Test n = 5, not only n = 4.

**What to say in one breath:** "I insert the numbers by size, so every permutation is built once. I store how many adjacent pairs differ by one, and whether the two largest are adjacent. The next number creates a pair in the two gaps beside the largest, and splits a pair in each gap inside one. Four kinds of gaps, n squared steps, and the answer is the count with no bad pair."
