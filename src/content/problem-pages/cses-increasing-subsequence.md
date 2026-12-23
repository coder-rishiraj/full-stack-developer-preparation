---
problemId: cses-increasing-subsequence
title: Increasing Subsequence
source: cses
sourceUrl: https://cses.fi/problemset/task/1145
difficulty: medium
patterns: [dp, 1d-dp, binary-search, longest-increasing-subsequence]
relatedLessons: [a11-lis, a3-lower-upper-bounds, a11-1d-dp, a11-subsequences, a12-fenwick, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You are given n integers in a fixed order. You may delete any of them, and the rest keeps its order. What remains should be increasing: each number is larger than the one before it. Print the largest number of integers that can remain.

**Example 1** (the CSES example)

- Input: `8` and `7 3 5 3 6 2 9 8`
- Output: `4`
- Why: 3, 5, 6, 9 can remain, and so can 3, 5, 6, 8. No five of the numbers are in increasing order.

**Example 2** (an extra example)

- Input: `4` and `3 4 5 1`
- Output: `3`
- Why: 3, 4, 5 remain. The 1 is the smallest number, but it comes last, so nothing can follow it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A solution that works for a few thousand numbers is a good first goal. Then ask yourself what it does again and again.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve `7 3 5 3 6 2 9 8` by hand. Write down **all** answers with four numbers, not only one.
3. Write a correct solution, and estimate its number of steps for n = 200,000.
4. Go through the example again, one number at a time. After each number, ask which facts about the past you really need for the future.
5. Write the fast version. Test it with `3 4 5 1` and with three equal numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know two increasing selections with two numbers each. One ends with 5, the other with 3. Which one would you rather continue? Is there any future number for which the other one is better?

> [!HINT] Hint 2: the kind of tool you need
> For each length, remember one number only: the smallest value with which a selection of that length can end. Write these numbers next to each other and look at their order. That order lets you find a place quickly.

> [!HINT] Hint 3: almost the whole plan
> Keep an array: place 0 for length 1, place 1 for length 2, and so on. For each new number x, find the first entry that is not smaller than x, with binary search. Write x over it. If there is no such entry, write x behind the last one, and the array gets longer. The final length of the array is the answer.

**Check yourself before revealing the walkthrough**

- [ ] The example gives 4
- [ ] `3 4 5 1` gives 3
- [ ] `4 4 4` gives 1
- [ ] 200,000 numbers in increasing order finish within a second
- [ ] I can say why my fast version never loses the best answer

## 3. Interview script: understand the problem (≈3 min)

**Me:** I delete numbers so that the rest is increasing. The numbers that remain don't have to be neighbours in the original array?

**Interviewer:** No. You may delete from the middle. That's what makes it a **subsequence** and not a subarray.

**Me:** Does "increasing" allow equal numbers, like 3, 3, 5?

**Interviewer:** Each number must be larger than the previous one.

**Me:** So strictly increasing. And do you want the numbers, or only how many?

**Interviewer:** Only the length.

**Me:** Good, that gives me more freedom. Let me look at the example.

```text
position   1   2   3   4   5   6   7   8
number     7   3   5   3   6   2   9   8

               3   5       6       9          length 4
               3   5       6           8      length 4
           7                       9          length 2
                               2   9          length 2
```

**Me:** If I start with the first number, 7, I get only two. If I wait for the smallest number, 2, I also get only two. So neither "take it when you can" nor "start with the minimum" works.

**Interviewer:** And n goes up to 200,000.

**Me:** Then comparing all pairs is 2 · 10^10 steps. That's too slow for one second. I'll start there anyway, because the slow solution will show me what I really need.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n²) means 2 · 10^10 pairs, which is too slow. I need about O(n log n). |
| 1 ≤ x_i ≤ 10^9 | Values fit in an `int`. They are too large to use as array indices. All are at least 1, so 0 can stand for "smaller than everything". |
| Each number is larger than the previous one | Equal numbers can't stand together. This decides one comparison in the binary search. |
| Time limit 1 s | `BufferedReader` with `StringTokenizer`, since `Scanner` is slow for 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The numbers need not be neighbours | A running count of rising neighbours is not enough. |
| Only the length is printed | I may throw away the numbers themselves, if the length stays right. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers can be spread over several lines | My reader takes the next token wherever it is. |
| The answer is at least 1 | n is at least 1, and a single number is increasing. |

### Edge cases I will keep in mind

- One number: `5`.
- All equal: `4 4 4`.
- Already increasing: `1 2 3 4 5`, answer n.
- Decreasing: `5 4 3 2 1`, answer 1.
- A small number at the end: `3 4 5 1`.
- The largest input: 200,000 numbers in increasing order.

## 4. Think out loud: from first idea to best solution

> "I look at the last number of a selection. That tells me what may follow. First I compute, for each position, the longest selection that ends there. That compares all pairs. Then I notice that many earlier positions are useless: for each length, only the smallest last number matters. These few numbers are sorted, so I can search in them instead of scanning."

I use the word **chain** below for an increasing subsequence, because it is shorter. The idea "one stored answer per small question" is explained from the beginning in [[cses-dice-combinations|Dice Combinations]]. In short: find a small question whose answer depends only on smaller questions of the same kind, and store each answer. The lesson [[a11-lis|Longest Increasing Subsequence]] covers this problem too.

### Approach 1: Try every number as the previous one (too slow)

#### What I say out loud

> "Let `endingAt(i)` be the length of the longest chain whose last number is x[i]. What stands directly before x[i]? Either nothing, then the length is 1. Or some earlier x[j] that is smaller. Then the chain up to x[j] should be as long as possible, and that's `endingAt(j)`. The best chain ends somewhere, so I ask this for every position and take the maximum."

#### Intuition

Why "ending at i" and not "the best among the first i numbers"? Because I must know whether the next number may be added. For this I need the last number. A sentence like "the best so far has length 3" doesn't tell me it. When the last number is part of the question, the check is one comparison.

Here are all calls for the 9 at position 7. An arrow leads to a number that could stand directly before.

```mermaid title="All calls of endingAt for the number 9"
flowchart TD
    A["9: length 4"] --> B["7: 1"]
    A --> C["first 3: 1"]
    A --> D["5: 2"]
    A --> E["second 3: 1"]
    A --> F["6: 3"]
    A --> G["2: 1"]
    D --> H["first 3, again"]
    F --> I["first 3, again"]
    F --> J["5, again: 2"]
    F --> K["second 3, again"]
    J --> L["first 3, again"]
```

Notice two things. Each path from a box up to the root is one chain that ends with 9: from the lowest box you read 3, 5, 6, 9. And the first 3 is asked four times, although the answer is always 1.

#### Algorithm

1. `endingAt(i)`: go through all j < i with x[j] < x[i], and take the largest `endingAt(j)`. If there is no such j, take 0.
2. Return this value plus 1.
3. The answer is the largest `endingAt(i)` over all i.

#### Why it is correct

- **Every chain is considered.** A chain that ends with x[i] is x[i] alone, or it has exactly one number directly before x[i]. That number stands at an earlier position j and is smaller.
- **Only chains are built.** x[i] is added only behind a smaller, earlier number.
- **The part before should be the longest one.** What stands in front of x[j] has no influence on whether x[i] may follow. So a longer part up to x[j] is always better.
- **It ends**, because j is smaller than i in every call.

#### Dry run

The input is Example 1. One row per position.

| Position | Number | Smaller numbers before it | `endingAt` | Calls made |
|---|---|---|---|---|
| 1 | 7 | none | 1 | 1 |
| 2 | 3 | none | 1 | 1 |
| 3 | 5 | 3 | 2 | 2 |
| 4 | 3 | none (the other 3 is not smaller) | 1 | 1 |
| 5 | 6 | 3, 5, 3 | 3 | 5 |
| 6 | 2 | none | 1 | 1 |
| 7 | 9 | 7, 3, 5, 3, 6, 2 | 4 | 12 |
| 8 | 8 | 7, 3, 5, 3, 6, 2 | 4 | 12 |

The largest value is 4. It prints `4`, after 35 calls.

#### Java code

```java title="Approach 1: try every number as the previous one (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        int best = 0;
        for (int i = 0; i < n; i++) best = Math.max(best, endingAt(x, i));
        System.out.println(best);
    }

    /** The length of the longest increasing subsequence whose last number is x[i]. */
    static int endingAt(int[] x, int i) {
        int before = 0;                                  // x[i] may be the first number
        for (int j = 0; j < i; j++) {                    // x[j] = the number directly before x[i]
            if (x[j] < x[i]) before = Math.max(before, endingAt(x, j));
        }
        return before + 1;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · 2^n) in the worst case.** Each call belongs to one chain, as in the picture. If all numbers rise, every non-empty selection is a chain, and there are 2^n − 1 of them. I counted 1,023 calls for ten rising numbers and 1,048,575 for twenty. Each call also runs a loop of up to n steps. For 40 rising numbers there would be about 10^12 calls.

#### Space complexity

**O(n)** for the array and the call stack. In rising input the calls go one position back each time, so up to n are open at once.

#### The bridge to the next approach

> "There are only n different questions: `endingAt(0)` to `endingAt(n − 1)`. Each one depends only on smaller positions. So I can answer them from left to right and write each answer down. Then a call becomes a look into an array."

### Approach 2: A table with one length per position (too slow for this n)

#### What I say out loud

> "`length[i]` is the length of the longest chain that ends with x[i]. For each i, I look at all earlier j. If x[j] is smaller, x[i] can be added to the chain that ends there. I take the best of them plus one. The answer is the largest entry, not the last one, because the best chain can end anywhere."

#### Intuition

```text
position     1   2   3   4   5   6   7   8
number       7   3   5   3   6   2   9   8
length       1   1   2   1   3   1   ?

for the 9, every smaller earlier number offers its length:
             1   1   2   1   3   1        the best offer is 3, so 3 + 1 = 4
```

Notice that all six earlier numbers are read for the 9. Five of these offers are useless, since the offer of the 6 beats them. This is what makes the table slow.

#### Algorithm

1. For i from 0 to n − 1: `length[i]` = 1 + the largest `length[j]` with j < i and x[j] < x[i], or 1 if there is none.
2. Keep the largest length in `best`.
3. Print `best`.

#### Why it is correct

**Invariant:** when the loop comes to position i, `length[0]` to `length[i − 1]` are right. The rule is the one from Approach 1, and it reads only these entries. So `length[i]` is right too. Every chain ends at some position, so the maximum over all entries is the length of the longest chain.

#### Dry run

Example 1 again. The offers are written as number (length).

| i | x[i] | Offers | Best offer | `length[i]` | `best` |
|---|---|---|---|---|---|
| 0 | 7 | none | 0 | 1 | 1 |
| 1 | 3 | none | 0 | 1 | 1 |
| 2 | 5 | 3 (1) | 1 | 2 | 2 |
| 3 | 3 | none | 0 | 1 | 2 |
| 4 | 6 | 3 (1), 5 (2), 3 (1) | 2 | 3 | 3 |
| 5 | 2 | none | 0 | 1 | 3 |
| 6 | 9 | 7 (1), 3 (1), 5 (2), 3 (1), 6 (3), 2 (1) | 3 | 4 | 4 |
| 7 | 8 | 7 (1), 3 (1), 5 (2), 3 (1), 6 (3), 2 (1) | 3 | 4 | 4 |

It prints `4`.

#### Java code

```java title="Approach 2: a table with one length per position (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        int[] length = new int[n];                       // length[i] = longest one that ends with x[i]
        int best = 0;
        for (int i = 0; i < n; i++) {
            x[i] = nextInt();
            length[i] = longestBefore(x, length, i) + 1;
            best = Math.max(best, length[i]);            // the longest one may end anywhere
        }
        System.out.println(best);
    }

    /** The longest one that x[i] can be added to, or 0 if x[i] has to be the first number. */
    static int longestBefore(int[] x, int[] length, int i) {
        int before = 0;
        for (int j = 0; j < i; j++) {
            if (x[j] < x[i]) before = Math.max(before, length[j]);
        }
        return before;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²).** Position i looks at i earlier ones, so there are n(n − 1)/2 pairs. For n = 200,000 that is 19,999,900,000 pairs. At a rough 10^8 simple steps per second, that is about 200 seconds. The limit is one.

#### Space complexity

**O(n)** for the numbers and the lengths.

#### The bridge to the next approach

> "For a new number x, I ask: which is the longest chain whose last number is smaller than x? I don't care where this chain ends. So let me sort the past by length instead of by position. If two chains have length 2, and one ends with 5 and the other with 3, then I never need the 5 again. Every number that may follow 5 may follow 3 too. So for each length one number is enough: the smallest last number."

### Approach 3: The smallest last number for each length (too slow when the answer is large)

#### What I say out loud

> "`tail[k]` is the smallest number with which a chain of length k can end, among the numbers read so far. For a new x, I go through all lengths. If the best chain of length k − 1 ends with something smaller than x, then x can follow it, and I get a chain of length k that ends with x. If x is smaller than the old `tail[k]`, I replace it. If x can follow the longest chain, a new length appears."

#### Intuition

Think of chains as offers to the future. A chain offers its length, and it asks for a price: the next number must be larger than its last one. Among chains of the same length, the one with the smallest last number has the lowest price. Nobody will ever choose a more expensive one with the same length.

```text
after 7 3 5:    chains of length 1:   7     3     5       cheapest end: 3
                chains of length 2:   3 5                 cheapest end: 5

tail[1] = 3     tail[2] = 5

now comes 6:    larger than tail[2], so there is a length 3: tail[3] = 6
now comes 2:    a better end for length 1: tail[1] = 2
```

Notice that the 2 changes only the entry for length 1. The entries 5 and 6 stay, and that is right: the chain 3, 5, 6 still exists in the input. I have not changed any chain. I have written down a cheaper end for **another** chain, the one of length 1.

#### Algorithm

1. Start with `tail[0] = 0` for the empty chain. All numbers are at least 1, so every number may follow it. `best = 0`.
2. For each x and each k from 1 to `best`: if `tail[k − 1] < x` and `x < tail[k]`, set `tail[k] = x`.
3. If `tail[best] < x`, increase `best` by 1 and set `tail[best] = x`.
4. Print `best`.

#### Why it is correct

**Invariant:** after each number, `tail[k]` is the smallest last number of all chains of length k in the part read so far, for k = 1 to `best`, and there is no longer chain.

- The chains that are new after reading x are exactly those that end with x. For length k, there is such a chain exactly when a chain of length k − 1 ends with a number below x. That is the case exactly when the smallest one, `tail[k − 1]`, is below x.
- So for each length there are two candidates: the old smallest end, and x if it is possible. The code keeps the smaller one.
- The same argument for k = `best` + 1 decides whether a new length appears.

**Can one x be used twice in the same round?** If `tail[k − 1]` became x in this round, the test for k asks `x < x`. That is false. So no.

#### Dry run

Example 1.

| x | What happens | `tail[1..best]` |
|---|---|---|
| 7 | the first chain | `7` |
| 3 | better end for length 1, 7 → 3 | `3` |
| 5 | follows 3: new length 2 | `3 5` |
| 3 | not smaller than `tail[1]`, and can't follow it | `3 5` |
| 6 | follows 5: new length 3 | `3 5 6` |
| 2 | better end for length 1, 3 → 2 | `2 5 6` |
| 9 | follows 6: new length 4 | `2 5 6 9` |
| 8 | better end for length 4, 9 → 8 | `2 5 6 8` |

It prints `4`.

#### Java code

```java title="Approach 3: the smallest last number for each length"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] tail = new int[n + 1];                     // tail[k] = smallest last number for length k
        int best = 0;                                    // tail[1..best] are in use, tail[0] stays 0
        for (int i = 0; i < n; i++) {
            best = tryAllLengths(tail, best, nextInt());
        }
        System.out.println(best);
    }

    /** Uses x as the last number for every length where that helps. Returns the new longest length. */
    static int tryAllLengths(int[] tail, int best, int x) {
        for (int k = 1; k <= best; k++) {
            // x can follow length k - 1, and is a smaller end for length k
            if (tail[k - 1] < x && x < tail[k]) tail[k] = x;
        }
        if (tail[best] < x) tail[++best] = x;            // x makes the longest one longer
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · L)**, where L is the answer, because the loop goes over all lengths found so far. L can be as large as n, so the worst case is O(n²).

I counted the lengths that were checked for n = 200,000. For one array of random numbers, the answer was 879, and there were 117,073,571 checks. For rising numbers there were 19,999,900,000, as many as in Approach 2.

#### Space complexity

**O(L)** entries are in use. The array is made for the worst case, so it takes O(n).

#### The bridge to the next approach

> "Look at the dry run. In each row at most one entry changes. I counted this for the 200,000 random numbers as well: never more than one. And the entries always rise from left to right. If both facts always hold, I don't have to try all lengths. I search for the one place where x belongs, and in a sorted array that's a binary search. So let me prove the two facts."

### Approach 4: Binary search in the smallest last numbers (recommended)

#### What I say out loud

> "The smallest last numbers are sorted, because a chain of length k + 1 contains a chain of length k with a smaller end. So for a new x, all entries below x are on the left. x can follow each of them. The first entry that is not below x is the one that x replaces. If there is none, x makes a new length. Finding this place is a binary search."

#### Intuition

First, why the entries are sorted. Take the chain behind some entry, for example the chain 3, 5, 6 behind the 6 for length 3. Remove its last number. What is left is 3, 5: a chain of length 2 that ends with 5, and 5 is smaller than 6. The entry for length 2 is the **smallest** end for that length, so it is at most 5. So it is smaller than 6. The same argument works for every entry and its neighbour.

Now the new number. In a sorted array, x splits the entries into two groups.

```text
length              1     2     3     4
smallest end        2     5     6     9          x = 8
                    \____________/    |
                      smaller than 8  not smaller than 8

lengths 1, 2, 3     x can follow them, but is no better end for them
length 4            x follows length 3, and 8 is better than 9: replace
longer than 4       x would have to follow a 9: impossible
```

Notice that exactly one length profits from x. It is the first entry that is not smaller than x. This search has a name: **lower bound**. The lesson [[a3-lower-upper-bounds|Lower and Upper Bound]] explains it step by step.

In the code the array starts at index 0, so `tails[k]` belongs to length k + 1. Then the number of used entries, `size`, is the answer.

#### Algorithm

1. `size = 0`.
2. For each x: k = the first index in `tails[0..size-1]` with `tails[k] >= x`, or `size` if there is none.
3. Set `tails[k] = x`. If k was equal to `size`, increase `size` by 1.
4. Print `size`.

#### Why it is correct

**Invariant:** after each number, `tails[k]` is the smallest last number of all chains of length k + 1 so far, and `size` is the length of the longest chain. This is the meaning from Approach 3. I have to show three things.

- **The entries rise strictly.** Take a chain of length k + 2 that ends with `tails[k + 1]`. Without its last number it is a chain of length k + 1 with a smaller end. The smallest end for this length can't be larger than that. So `tails[k] < tails[k + 1]`.
- **Only the entry k changes.** Approach 3 replaces the entry of a length when the entry before it is smaller than x and the entry itself is larger. In rising numbers this can hold in one place at most: at the first entry that is not smaller than x. If this entry is equal to x, writing x changes nothing.
- **Replacing never hurts.** The old end was at least as large as x. Every later number that is larger than the old end is larger than x too. So everything that could be built on the old chain can be built on the new one. And `size` never gets smaller, so a length that was once found is never lost.

**`tails` is not a subsequence.** This is the most common misunderstanding. At the end of Example 1, `tails` is 2, 5, 6, 8. But in the input, the 2 stands **behind** the 5 and the 6. No chain 2, 5, 6, 8 exists. Each entry belongs to its own chain:

```text
input        7   3   5   3   6   2   9   8

tails[0] = 2                     2              best chain of length 1
tails[1] = 5     3   5                          best chain of length 2
tails[2] = 6     3   5       6                  best chain of length 3
tails[3] = 8     3   5       6           8      best chain of length 4
```

Notice that the row for length 4 starts with 3, not with 2. Only the **number** of entries is the answer to the question.

**The 30-second version to say to the interviewer:**

> "For each length I keep the smallest number with which an increasing subsequence of this length can end. A smaller end is never worse, because everything that could follow the old end can follow the new one. The ends are strictly increasing, since cutting off the last number gives a shorter subsequence with a smaller end. So a new number belongs to exactly one place: the first end that is not smaller. I find it by binary search and overwrite it, or I append. The number of entries is the answer."

#### Dry run

Example 1. The column "Looked at" shows the entries that the binary search compares with x.

| x | `tails` before | Looked at | k | `tails` after | Meaning |
|---|---|---|---|---|---|
| 7 | empty | nothing | 0 | `7` | new length 1 |
| 3 | `7` | 7 | 0 | `3` | better end for length 1 |
| 5 | `3` | 3 | 1 | `3 5` | new length 2 |
| 3 | `3 5` | 5, 3 | 0 | `3 5` | 3 replaces 3, nothing changes |
| 6 | `3 5` | 5 | 2 | `3 5 6` | new length 3 |
| 2 | `3 5 6` | 5, 3 | 0 | `2 5 6` | better end for length 1 |
| 9 | `2 5 6` | 5, 6 | 3 | `2 5 6 9` | new length 4 |
| 8 | `2 5 6 9` | 6, 9 | 3 | `2 5 6 8` | better end for length 4 |

It prints `4`, after 11 comparisons.

#### Java code

```java title="Approach 4: binary search in the smallest last numbers (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] tails = new int[n];                        // tails[k] = smallest last number for length k + 1
        int size = 0;                                    // only tails[0..size-1] are in use
        for (int i = 0; i < n; i++) {
            int x = nextInt();
            int k = firstNotSmaller(tails, size, x);
            tails[k] = x;                                // a better end, or the first one of a new length
            if (k == size) size++;
        }
        System.out.println(size);
    }

    /** The first index in tails[0..size-1] with a value >= x, or size if there is none. */
    static int firstNotSmaller(int[] tails, int size, int x) {
        int lo = 0, hi = size;                           // the answer is between lo and hi
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (tails[mid] < x) lo = mid + 1;            // x can follow this one: go right
            else hi = mid;                               // possible: look for an earlier one
        }
        return lo;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log L)**, where L is the answer, and that is at most O(n log n). There is one binary search for each number. In an array with up to 200,000 entries, it takes at most 18 comparisons. So the total is at most 3.6 million comparisons. I counted 1,823,162 for the random numbers and 3,137,875 for the rising ones. By the rough guide of 10^8 simple steps per second, the limit of one second is far away.

#### Space complexity

**O(n)** for `tails`, because the answer can be n. The input itself doesn't have to be stored: each number is read, used and forgotten.

#### The bridge to the next approach

> "For this question I'm done. But the trick 'one number per length' needs that a chain is worth its length. If each number had a weight and I wanted the heaviest chain, then two chains could have any weights, and this array wouldn't work any more. For that case it helps to turn the array around: store the best length for each **value**, not the best value for each length."

### Alternative: The best length for each value, in a Fenwick tree

#### What I say out loud

> "I go back to the question from Approach 2: among all smaller earlier numbers, what is the best length? I store the lengths by value. Then 'smaller' means 'further left', and I need the maximum of a prefix. A Fenwick tree does this in O(log n), and it can also store a new length. The values go up to 10^9, so I replace them by their ranks first."

#### Intuition

The **rank** of a number is its place in the sorted array. Only the order matters for "larger" and "smaller", so ranks can replace the values. This is called **coordinate compression**. For Example 1:

```text
sorted     2   3   3   5   6   7   8   9
rank       1   2       4   5   6   7   8        equal numbers share a rank
```

A **Fenwick tree** is an array in which cell c is responsible for a block of ranks that ends at c. The length of the block is the lowest 1-bit of c. Usually the cells hold sums. Here each cell holds the maximum of its block. A prefix is put together from at most log₂ n such blocks. The lesson [[a12-fenwick|Fenwick Tree]] explains the structure from the beginning.

#### Algorithm

1. Sort a copy of the numbers. The rank of x is the first index of x in it, plus 1.
2. For each x in input order: `length` = 1 + the maximum over the ranks 1 to rank − 1. Store `length` at the rank of x.
3. Print the largest length.

#### Why it is correct

When x is handled, the tree contains exactly the earlier numbers. The ranks below the rank of x belong to exactly the smaller numbers, because equal numbers share one rank. So the query finds the best offer from Approach 2.

A Fenwick tree for maxima has one restriction: a stored value may only grow. That is the case here. `raise` keeps the larger of the old and the new length.

#### Dry run

Example 1. The last column shows the best length stored at each rank, with a dot for "nothing yet". Rank 3 stays empty, since both 3s have rank 2.

| x | Rank | Best below | `length` | Best length at the ranks 1 to 8 |
|---|---|---|---|---|
| 7 | 6 | 0 | 1 | `. . . . . 1 . .` |
| 3 | 2 | 0 | 1 | `. 1 . . . 1 . .` |
| 5 | 4 | 1 | 2 | `. 1 . 2 . 1 . .` |
| 3 | 2 | 0 | 1 | `. 1 . 2 . 1 . .` |
| 6 | 5 | 2 | 3 | `. 1 . 2 3 1 . .` |
| 2 | 1 | 0 | 1 | `1 1 . 2 3 1 . .` |
| 9 | 8 | 3 | 4 | `1 1 . 2 3 1 . 4` |
| 8 | 7 | 3 | 4 | `1 1 . 2 3 1 4 4` |

It prints `4`.

#### Java code

```java title="Alternative: the best length for each value, in a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        int[] sorted = x.clone();
        Arrays.sort(sorted);

        int[] tree = new int[n + 1];                     // Fenwick tree for "largest length up to this rank"
        int best = 0;
        for (int i = 0; i < n; i++) {
            int rank = firstNotSmaller(sorted, x[i]) + 1;     // equal numbers get the same rank
            int length = largest(tree, rank - 1) + 1;         // only strictly smaller numbers
            raise(tree, rank, length);
            best = Math.max(best, length);
        }
        System.out.println(best);
    }

    /** The largest value stored at the ranks 1..r, or 0 if there is none. */
    static int largest(int[] tree, int r) {
        int max = 0;
        for (; r > 0; r -= r & -r) max = Math.max(max, tree[r]);
        return max;
    }

    /** Stores a length at rank r. */
    static void raise(int[] tree, int r, int length) {
        for (; r < tree.length; r += r & -r) tree[r] = Math.max(tree[r], length);
    }

    /** The first index in the sorted array with a value >= x. */
    static int firstNotSmaller(int[] sorted, int x) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] < x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: one sort, and for each number one binary search and two walks through the tree with at most 18 steps each. `Arrays.sort` for `int[]` is a quicksort variant in current JDKs, with a fallback to heapsort when the recursion gets too deep. That is implementation behaviour, not a promise of the API.

#### Space complexity

**O(n)** for the numbers, the sorted copy and the tree. Unlike Approach 4, it must have read all numbers before it can start.

## 5. Comparison table

n = how many numbers there are, L = the answer. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every number as the previous one | exponential for rising input | O(n · 2^n) | O(n) with the call stack |
| 2. One length per position | O(n²) | O(n²) | O(n) |
| 3. Smallest last number per length | O(n · L) | O(n²) | O(n) |
| 4. Binary search in the last numbers | O(n log L) | O(n log n) | O(n) |
| Alternative: Fenwick tree over values | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every previous number | Shows the question "what stands before x[i]?" | Hopeless from about 30 rising numbers | To explain the idea, and as a test reference |
| 2. One length per position | Very easy; works for any rule "j may stand before i" | 2 · 10^10 pairs here | Up to about 10,000 numbers, or for more complicated rules |
| 3. Smallest last number per length | Shows the new meaning without any trick | Slow for a long answer | As a step on the way |
| 4. Binary search | Fast, short, reads the numbers one by one | The array is easily misread as the answer itself | The answer here |
| Alternative: Fenwick tree | Also works with weights, and for counting | More code, needs all numbers first | If each number has a weight |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say Approach 2 in two sentences first. It shows that you know the straightforward table, and the step from it to the last numbers is what the interviewer wants to hear.

**Is it optimal?** For solutions that only compare numbers, O(n log n) comparisons are known to be needed in the worst case. In any case, a few million steps are as good as this limit requires.

**When another one is better in practice:** Approach 2, if n is a few thousand. [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]] is the same task with n ≤ 2500, and there the table is a full answer. The alternative is better if numbers have weights.

**Where to stop:** after Approach 4. Do not write the Fenwick tree unless the question changes.

## 7. Interview script: code it and test it

### What I say while coding

> "`tails[k]` is the smallest last number of an increasing subsequence of length k + 1. I write that as a comment, because the name alone doesn't say it."

> "`size` is the number of entries in use. Behind it there are zeros, and the search must not look at them. So I pass `size`, not the length of the array."

> "The search starts with `hi = size`, not `size - 1`. `size` is a possible result. It means that x is larger than every entry."

> "I compare with `<`. An equal entry is not smaller, so x lands on it and replaces it. That's how equal numbers never make a chain longer."

> "Then one assignment covers both cases. If k is `size`, it was an append, and I count it."

### Testing out loud

**A normal case, the CSES example:** `tails` becomes 7, then 3, then 3 5, stays 3 5, then 3 5 6, 2 5 6, 2 5 6 9, and 2 5 6 8. Four entries. It prints `4`. Correct.

**One number, `5`:** the search has nothing to look at and returns 0. 0 is equal to `size`, so it is appended. It prints `1`. Correct.

**All equal, `4 4 4`:** the first 4 is appended. The other two find the entry 4 at index 0 and overwrite it. It prints `1`. Correct.

**Already increasing, `1 2 3 4 5`:** every number is larger than all entries and is appended. It prints `5`. Correct.

**Decreasing, `5 4 3 2 1`:** every number replaces the only entry. It prints `1`. Correct.

**A small number at the end, `3 4 5 1`:** after three numbers, `tails` is 3 4 5. The 1 replaces the 3, so `tails` is 1 4 5. It prints `3`. The length is right, and 1 4 5 is not a chain of the input. Correct.

**The largest input, 200,000 rising numbers:** each search ends at `size`, after at most 18 comparisons. It prints `200000`. Correct.

**Official tests:** all approaches pass the 12 CSES tests that are stored with this site. These are the small ones, with n ≤ 13.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strictly larger, gaps allowed, only the length |
| First table | 6 min | "Ends at i", n² pairs, why too slow |
| New meaning | 8 min | Smallest last number per length, two chains compared |
| Proof | 6 min | Sorted, one change, replacing never hurts |
| Code | 7 min | Binary search with `hi = size` |
| Test | 5 min | Equal numbers, `3 4 5 1` |
| Challenges and follow-ups | 8 min | Rebuilding, equal numbers allowed |
| Reserve | 2 min | |

**Where the time should go:** into the meaning of `tails[k]`. If that sentence is right, the code and the proof follow from it.

**If you get stuck:**

1. Write the quadratic table and offer it. It is a correct solution, and you can improve it from there.
2. Take two chains of the same length with different ends. Ask which one you would throw away.
3. If you know that there is an array and a binary search, but not which comparison, test `4 4 4` by hand. The array must stay at one entry.

## 9. Interviewer challenges

### About the meaning of the array

#### Your array says 2, 5, 6, 8 at the end. Is this the increasing subsequence?

**What they are testing:** whether you know what your array stores.

**How to reason:** look for the entries in the input. In which order do they stand there?

**What I say:** "No. The 2 stands behind the 5 and the 6 in the input. Each entry is the best end for its own length, and the entries come from different subsequences. Only their number is the answer. A real one here is 3, 5, 6, 8."

**Nuance:** sometimes the array happens to be a valid chain, for example when the input is rising. That makes the mistake hard to see. `3 4 5 1` shows it: the array ends as 1, 4, 5.

#### When the 2 overwrites the 3, you lose the 3. But the best chain starts with it!

**What they are testing:** the core of the proof.

**How to reason:** what is the 3 still needed for? Which entries already contain the profit from it?

**What I say:** "The chain 3, 5, 6 is already counted: the entry for length 3 is 6, and it stays. I need the entry for length 1 only for new chains of length 2. For them, a 2 at the end is at least as good as a 3, because every number above 3 is also above 2. So nothing that is still possible gets lost."

**Nuance:** if you want to print the chain, you do lose something. Then you must remember for each number which one stood before it. See the follow-up below.

### About the search

#### Why the first entry that is not smaller, and not the first that is larger?

**What they are testing:** the treatment of equal numbers.

**How to reason:** what should happen if x is already in the array?

**What I say:** "With 'first larger', an equal number would land behind its twin and make the chain longer. `4 4 4` would print 3 instead of 1. That's the right program for a different question: the longest subsequence that never falls."

**Nuance:** the CSES example doesn't catch this. Its longest never-falling subsequence also has length 4, for example 3, 3, 6, 9. [[cses-towers|Towers]] is a problem where "first larger" is the right search. Its program differs from this one in this comparison only.

#### Could you use Arrays.binarySearch or a TreeSet here?

**What they are testing:** whether you know the exact behaviour of library methods.

**How to reason:** `Arrays.binarySearch` doesn't promise which of several equal entries it finds. Can there be equal entries?

**What I say:** "Yes, both work here. The entries rise strictly, so there are no equal ones, and `Arrays.binarySearch(tails, 0, size, x)` is well defined. If x is not found, the result is −k − 1, and I have to turn it back into k. With a `TreeSet`, I'd remove `ceiling(x)` if it exists, and add x. The size of the set is the answer. It's also O(n log n), with more overhead per number."

**Nuance:** for the never-falling version, equal entries do occur. Then `Arrays.binarySearch` may find any of them, and a `TreeSet` would swallow the duplicates. My own loop needs one changed character.

## 10. Follow-up questions the interviewer might ask

**"Print one longest subsequence, not only its length."**
Store in `tails` the **index** of each last number. For each position i, remember the index that stands one place to the left at that moment, `tails[k − 1]`. It is the number before x[i]. At the end, start with the last entry and follow these links back. O(n log n) time, O(n) space. A full example with a table is on the page [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]].

**"Equal numbers may stand together now."**
Search for the first entry that is **larger** than x: `tails[mid] <= x` instead of `<`. `4 4 4` then gives 3. O(n log n) time, O(n) space.

**"How many numbers must be deleted at least so that the rest is increasing?"**
Everything that is not in a longest increasing subsequence: n minus the answer. Same time and space.

**"Print the answer after each new number."**
The program can do this already. It reads the numbers one by one, and `size` is the answer for the part read so far. O(log n) per number.

**"Each number has a weight. Find the heaviest increasing subsequence."**
The array by length doesn't work any more, because there is no small set of lengths. Take the alternative, and store the largest total weight per rank instead of the length. With non-negative weights, the total only grows. O(n log n) time, O(n) space. Totals can get large, so use `long`. [[cses-projects|Projects]] is a related problem with weights.

**"How many increasing subsequences are there?"**
Now "best per length" is useless, since every single one counts. Store a number of ways per value and add them up. That is [[cses-increasing-subsequence-ii|Increasing Subsequence II]]. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking every number that is larger than the last one taken.** On the example this gives 7, 9 and the answer `2`. Starting early with a large number blocks the rest.
- **Reading `tails` as the subsequence.** For `3 4 5 1` it holds 1, 4, 5, which is not in the input in this order.
- **Never replacing, only appending.** Without the overwriting step, the example gives `2`, and `5 1 2 3` gives `1` instead of 3 (verified). The replacement is what keeps the way open for smaller numbers.
- **Sorting the input.** The order of the input is the whole condition. After sorting, the answer would be the number of different values: 7 for the example.

### Implementation mistakes

> [!MISTAKE] Allowing equal numbers by accident
> With `tails[mid] <= x` the program prints `3` for `4 4 4` instead of `1` (verified). The CSES example still gives `4`, by luck. Always test with equal numbers.

- **Printing the last entry of the table in Approach 2.** For `3 4 5 1` that prints `1` instead of `3` (verified). For the CSES example the last entry happens to be 4.
- **Starting the search with `hi = size - 1`.** Then "larger than all" can't be returned. The program prints `1` for the example and for `1 2 3` (verified).
- **Searching the whole array instead of the used part.** The unused entries are 0, so the array isn't sorted. For the example, the search returns 8 for the first number, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **In the Fenwick tree: asking up to `rank` instead of `rank - 1`.** Then equal numbers count as smaller, and `4 4 4` gives `3` (verified).

## 12. Pattern recognition

**The pattern:** keep only the best candidate for each result. Of all chains with the same length, one is at least as good as all others, so the rest can be forgotten. What is left is sorted, and a binary search replaces the scan. The general idea "the state ends at i" is described in the lesson [[a11-1d-dp|1D Dynamic Programming]].

**Signals in the problem statement:**

- Choose elements from a sequence, keep their order, and each must be larger than the one before.
- The largest number of elements is asked, not a sum.
- n is around 10^5, so comparing all pairs is too slow.
- Items with two sizes that must both grow: sort by one size, and this problem remains for the other.

**Related problems in this list:**

- [[nc-longest-increasing-subsequence|Longest Increasing Subsequence]]: the same task with n ≤ 2500, where the quadratic table is enough. It also shows how to rebuild the subsequence.
- [[cses-increasing-subsequence-ii|Increasing Subsequence II]]: count all increasing subsequences.
- [[cses-towers|Towers]]: the same array of ends, with "first larger" as the search.
- [[cses-longest-common-subsequence|Longest Common Subsequence]]: two sequences instead of one. The longest increasing subsequence is the common subsequence of the array and its sorted different values.
- [[nc-longest-turbulent-subarray|Longest Turbulent Subarray]]: neighbours only, so one pass is enough.

**Takeaway:** if two partial solutions have the same value, ask which one leaves more room for the future. Keep that one, and look at whether the survivors are sorted.

## 13. 60-second revision card

**Key insight:** for each length, only the smallest last number matters. These numbers are strictly increasing.

**Invariant:** `tails[k]` is the smallest last number of an increasing subsequence of length k + 1 in the part read so far, and `size` is the longest length.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Increasing Subsequence with binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), size = 0;
        int[] tails = new int[n];
        for (int i = 0; i < n; i++) {
            int x = nextInt(), lo = 0, hi = size;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (tails[mid] < x) lo = mid + 1;
                else hi = mid;
            }
            tails[lo] = x;
            if (lo == size) size++;
        }
        System.out.println(size);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- `tails` is not the subsequence. Only its size counts.
- Search for the first entry `>= x`, so that equal numbers don't count twice.
- `hi = size`, not `size - 1`, and not the array length.
- In the quadratic table, the answer is the maximum and not the last entry.

**What to say in one breath:** "For each length I keep the smallest number that an increasing subsequence of this length can end with. A smaller end is never worse, and the ends are sorted. So each new number replaces the first end that is not smaller, or it is appended. I find the place by binary search, and the number of ends is the answer. O(n log n)."
