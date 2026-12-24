---
problemId: cses-inversion-sorting
title: Inversion Sorting
source: cses
sourceUrl: https://cses.fi/problemset/task/3140
difficulty: hard
patterns: [interactive, inversions, reversal, constructive]
relatedLessons: [a4-reversal, a2-prefix-suffix, a3-merge-sort, a14-deriving-optimization, a14-brute-force-first]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

The judge hides a **permutation** a_1, …, a_n: a row in which each of the numbers 1, 2, …, n appears exactly once. You have to sort it, without ever seeing it.

There is one kind of operation: choose two positions i and j, and the judge reverses the part from i to j. It then tells you the number of **inversions** in the row. An inversion is a pair of positions in the wrong order: the number further to the left is the larger one. A row has 0 inversions exactly if it is sorted.

This is an **interactive** problem: the program first reads n, then prints an operation, reads the answer, prints the next operation, and so on. When the answer is 0, you have won, and the program must end.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `i j` | "Reverse the part from position i to position j." | the number of inversions afterwards |

There is no question mark and no report. Every line changes the row (or leaves it as it is, for i = j).

**Example 1** (the conversation from the CSES statement, a = [3, 1, 2])

```text
program      judge        hidden row afterwards
             3            3 1 2
1 2          1            1 3 2      only 3 and 2 are in the wrong order
2 3          0            1 2 3      sorted: stop
```

**Example 2** (an extra example, a = [2, 4, 1, 3])

- The inversions at the start are (2, 1), (4, 1) and (4, 3): three pairs.
- The operation `1 3` turns 2, 4, 1 around. The row becomes 1, 4, 2, 3.
- Now the inversions are (4, 2) and (4, 3), so the judge answers 2.

**What the problem statement guarantees and requires**

- 1 ≤ n ≤ 1000.
- At most 4n operations.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends as soon as the answer is 0. Time limit: 1 second.

## 2. Practice first: try it before reading on

Stop here if you have not solved this yet. The difficulty is to get information out of a single number, while your own operations change the row.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write a hidden row of 4 numbers for a friend, or let a friend do it for you. Play the judge by hand once: reverse a part and count the inversions.
3. Reverse a part of three numbers and compare the count before and after. What does the difference depend on? Does it depend on the numbers *outside* the part?
4. How many operations per position may you use?
5. Write the program. Test n = 1, a sorted row, a falling row, and count the operations for n = 1000.

Open a hint only after five minutes without progress. After each hint, close it and try again.

> [!HINT] Hint 1: a small nudge
> Reversing a part turns every pair inside it around, and no other pair. How does the total change if the part has m positions and I inversions inside?

> [!HINT] Hint 2: the kind of tool you need
> The change of the total tells you the inversions inside the reversed part. Do this for the first 2, 3, 4, … positions. What does the difference between two neighbouring results say about the last position?

> [!HINT] Hint 3: almost the whole plan
> Send `1 1` to learn the total. Then reverse the first k positions for k = 2, 3, …, n, without undoing anything. Each answer tells you how many of the earlier numbers are larger than the k-th one. From these counts you can rebuild the whole permutation. Then bring 1 to position 1, 2 to position 2, and so on, with one reversal each.

**Check yourself before revealing the walkthrough**

- [ ] I can write down the change of the total for a reversed part
- [ ] My program stops at once when the judge answers 0, also in the middle of measuring
- [ ] It sends at least one operation for a row that is sorted from the start
- [ ] It knows the *current* row when it starts to sort, not only the original one
- [ ] It uses at most 4n operations for every row of up to 7 numbers

## 3. Interview script: understand the problem (≈4 min)

**Me:** I sort a hidden permutation by reversing parts. After each operation I hear only the number of inversions, so the pairs in the wrong order.

**Interviewer:** Right.

**Me:** Let me check with [3, 1, 2]. Inversions: 3 before 1 and 3 before 2, so two. Reversing the first two positions gives 1, 3, 2, with one inversion.

**Interviewer:** Yes.

**Me:** Do I learn the number at the start, before any operation?

**Interviewer:** No. You read n, and then it's your turn.

**Me:** Can I reverse a part of length one, like `1 1`?

**Interviewer:** Yes. It changes nothing.

**Me:** But it still gives me the count. So that's how I ask for the starting value. And if the row is sorted from the beginning, that answer is 0, and I stop.

**Interviewer:** Good.

**Me:** I have 4n operations. For n = 1000, that's 4000, while there are 499,500 pairs. So I can't work pair by pair. Each answer is a number up to 499,500, though. That is far more than a yes or no.

**Interviewer:** What do you want to do with it?

**Me:** When I reverse a part, the pairs inside turn around and all other pairs stay. So the change of the total speaks only about the inside. I'd like to turn that into the actual numbers.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | O(n²) work inside the program is fine. The largest number of inversions is 1000 · 999 / 2 = 499,500. |
| At most 4n operations | A constant number per position. Sorting by comparing pairs, even with n log n steps, is too expensive. |
| Each of 1..n appears once | The *order* of the numbers determines them. |
| The answer 0 means: end | No line may follow a 0, also if the program did not expect it. |
| Flush after each line | Print, flush, then read. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| i = j is allowed and changes nothing | `1 1` reads the current count. |
| The count at the start is not given | One operation is spent to learn it. |
| Operations are permanent | The program has to keep track of the row, or undo what it did. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I always print i ≤ j | The statement speaks of "the subarray between indices i and j". With i ≤ j there is no doubt. |
| A sorted row at the start still needs one operation | The statement ends the game with an answer 0, and an answer comes only after an operation. |

### Edge cases I will keep in mind

- n = 1: the only row is sorted. One operation, `1 1`, is answered with 0.
- The row is sorted from the start: `1 1` gives 0.
- n = 2 with [2, 1]: the second operation sorts it.
- The row becomes sorted by accident while the program is still measuring, as for [2, 1, 3].
- A falling row, which has the most inversions.

## 4. Think out loud: from first idea to best solution

> "I pay per operation. The limit is 4n, so I need a method with a fixed number of operations per position."

Every rung uses the same helper `reverse(i, j)`: it prints the operation, flushes, and returns the new number of inversions. In the Run panel you type the hidden row, for example `a = [2, 4, 1, 3]`, and the panel plays the judge.

### Approach 1: Swap neighbours and watch the count (too many operations)

#### What I say out loud

> "Reversing two neighbours swaps them. If the count goes down, they were in the wrong order, and I keep the swap. If it goes up, I swap them back. I repeat this from left to right until the count is 0."

#### Intuition

A swap of two neighbours changes only this one pair, so the count changes by exactly 1. The judge becomes a "less than" test. This is **bubble sort**, where the comparison and the swap are the same operation.

#### Algorithm

1. Send `1 1` to learn the count. If it is 0, stop.
2. For i = 1, …, n − 1: reverse i..i + 1. If the count went down, keep it. Otherwise send the same operation again.
3. Repeat step 2 until the count is 0.

#### Why it is correct

After each step, the two neighbours are in the right order. A kept swap lowers the total by 1, and an undone swap restores the old total. If the row is not sorted, some two neighbours are in the wrong order, so each pass over the row removes at least one inversion. The number of inversions is finite, so the count reaches 0.

#### Dry run

a = [2, 4, 1, 3]:

| Operation | Answer | Row afterwards | Decision |
|---|---|---|---|
| `1 1` | 3 | 2 4 1 3 | the count at the start |
| `1 2` | 4 | 4 2 1 3 | worse: undo |
| `1 2` | 3 | 2 4 1 3 | undone |
| `2 3` | 2 | 2 1 4 3 | better: keep |
| `3 4` | 1 | 2 1 3 4 | better: keep |
| `1 2` | 0 | 1 2 3 4 | sorted: stop |

Six operations, and 16 are allowed. For larger n this changes quickly.

#### Java code

```java title="Approach 1: swap neighbours and watch the count (breaks the limit for some rows with n > 4)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        swapNeighbours(n);
    }

    static void swapNeighbours(int n) throws IOException {
        int current = reverse(1, 1);             // changes nothing, but shows the count
        while (current > 0) {
            for (int i = 1; i < n && current > 0; i++) {
                int after = reverse(i, i + 1);
                if (after < current) {
                    current = after;             // the two were in the wrong order: keep it
                } else {
                    reverse(i, i + 1);           // they were in order: swap them back
                }
            }
        }
    }

    /** Reverses the positions i..j and returns the number of inversions afterwards. */
    static int reverse(int i, int j) throws IOException {
        System.out.println(i + " " + j);
        System.out.flush();                      // without this the judge may never see the operation
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(n²) operations.** A pass costs up to 2(n − 1) operations, and up to n − 1 passes are needed. The bad case is a row such as 2, 3, …, n, 1: the 1 moves only one step to the left per pass. For n = 5 this takes 23 operations, and 20 are allowed. For n = 1000 I counted 1,993,008.

#### Space complexity

**O(1) auxiliary**: the current count.

#### The bridge to the next approach

> "The judge sends me a number up to half a million, and I use only whether it went up or down. That's wasteful. With a longer part, the change is larger and says more. So let me work out what the change means for a part of any length."

### Approach 2: Measure every prefix, undo, then sort

#### What I say out loud

> "Reversing a part with m positions turns all of its m(m − 1)/2 pairs around: inversions become ordered pairs, and ordered pairs become inversions. So from the change I can compute how many inversions were inside. I do this for the first 2, 3, 4 positions and so on, and undo each reversal. The difference between two neighbouring results tells me where the next number ranks. From that I rebuild the permutation, and then I sort it, because now I know it."

#### Intuition

Let a part have `pairs` = m(m − 1)/2 pairs, and `inside` of them are inversions. After the reversal, `pairs − inside` are inversions. Pairs that are not completely inside keep their order: a position inside and one outside stay on the same sides of each other. So

```text
 change = (pairs - inside) - inside = pairs - 2 * inside
 inside = (pairs - change) / 2
```

A part that begins at position 1 is called a **prefix**. Let the prefix of length k have `inside` inversions and the one of length k − 1 have `shorter`. The longer one has the same pairs plus the pairs with position k. So `inside − shorter` is the number of values before position k that are **greater** than a_k.

```text
 row              2   4   1   3
 greater before   0   0   2   1
                          |   +-- only 4 is greater than 3
                          +------ 2 and 4 are greater than 1
```

These numbers are enough to rebuild the row, from the right to the left. The last value has 1 greater one before it, and all others are before it. So it is the second largest of 1..4: that is 3. Remove it and continue with 1, 2, 4.

#### Algorithm

1. Send `1 1` to learn the total. If it is 0, stop.
2. For k = 2, …, n: reverse 1..k. If the answer is 0, stop. Compute `inside` from the change, and `greater[k] = inside − shorter`. Reverse 1..k again to undo it.
3. Rebuild the row: for k = n, …, 1, a_k is the value with exactly `greater[k]` larger ones among those that are left.
4. Sort the known row: for i = 1, …, n, find the position p of the value i. If p > i, reverse i..p, both in the own copy and with the judge.

#### Why it is correct

- **Measuring.** The formula for `inside` counts every pair of the prefix once, as shown above. After the undo, the row is the original one, so the next prefix is measured on the original row.
- **Rebuilding.** Among the values at the positions 1..k, exactly `greater[k]` are larger than a_k. When the positions behind k are already filled, the values that are left are exactly those at 1..k. So a_k is determined.
- **Sorting.** When i is handled, the values 1..i − 1 are at their places. So the value i is at a position p ≥ i, and reversing i..p brings it to position i without touching the places before.
- **The judge says 0 at the right moment.** The own copy equals the hidden row. If the hidden row becomes sorted, no value is at a wrong place any more, and the program sends nothing else. If the row is not sorted at the end of the measuring, the last reversal sorts it and is answered with 0.

#### Dry run

a = [2, 4, 1, 3]. Total at the start: 3.

| k | Operation | Answer | pairs | change | inside | greater[k] | Undo |
|---|---|---|---|---|---|---|---|
| 2 | `1 2` | 4 | 1 | +1 | 0 | 0 | `1 2` → 3 |
| 3 | `1 3` | 2 | 3 | −1 | 2 | 2 | `1 3` → 3 |
| 4 | `1 4` | 3 | 6 | 0 | 3 | 1 | `1 4` → 3 |

The rebuilt row is 2 4 1 3. Then it is sorted:

| i | Position of i | Operation | Answer | Row afterwards |
|---|---|---|---|---|
| 1 | 3 | `1 3` | 2 | 1 4 2 3 |
| 2 | 3 | `2 3` | 1 | 1 2 4 3 |
| 3 | 4 | `3 4` | 0 | 1 2 3 4 |
| 4 | 4 | none | – | – |

Ten operations: 1 + 6 + 3.

#### Java code

```java title="Approach 2: measure every prefix, undo, then sort"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        measureAndUndo(n);
    }

    static void measureAndUndo(int n) throws IOException {
        int total = reverse(1, 1);               // changes nothing, but shows the count
        if (total == 0) return;
        int[] greater = new int[n + 1];          // greater values before position k
        int shorter = 0;                         // inversions inside the first k - 1 positions
        for (int k = 2; k <= n; k++) {
            int after = reverse(1, k);
            if (after == 0) return;
            int pairs = k * (k - 1) / 2;
            int inside = (pairs - (after - total)) / 2;
            greater[k] = inside - shorter;
            shorter = inside;
            reverse(1, k);                       // undo it, so that the original is back
        }
        sortKnown(n, rebuild(n, greater));
    }

    /** Rebuilds the permutation from the number of greater values before each position. */
    static int[] rebuild(int n, int[] greater) {
        ArrayList<Integer> left = new ArrayList<>();          // values not placed yet, rising
        for (int v = 1; v <= n; v++) left.add(v);
        int[] a = new int[n + 1];
        for (int k = n; k >= 1; k--) {
            a[k] = left.remove(left.size() - 1 - greater[k]);  // skip the greater ones
        }
        return a;
    }

    /** Sorts the known permutation: value 1 goes to position 1, then 2 to position 2, ... */
    static void sortKnown(int n, int[] a) throws IOException {
        for (int i = 1; i <= n; i++) {
            int p = i;
            while (a[p] != i) p++;
            if (p > i) {
                reverse(i, p);
                flip(a, i, p);
            }
        }
    }

    static void flip(int[] a, int i, int j) {
        while (i < j) {
            int t = a[i];
            a[i++] = a[j];
            a[j--] = t;
        }
    }

    /** Reverses the positions i..j and returns the number of inversions afterwards. */
    static int reverse(int i, int j) throws IOException {
        System.out.println(i + " " + j);
        System.out.flush();                      // without this the judge may never see the operation
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(n) operations**: 1 for the start, 2(n − 1) for measuring, and at most n − 1 for sorting. Together at most 3n − 2, which is 2,998 for n = 1000 and always below 4n. Over 100 shuffled rows of 1000 numbers, the average was 2,991.

The program's own work is O(n²): removing from the list, searching for a value and reversing the copy cost up to n steps each.

#### Space complexity

**O(n) auxiliary** for the counts and the copy of the row.

#### The bridge to the next approach

> "This is within the limit already. But a third of the operations only repair what I did. Why do I undo? Because I wanted to measure the original row. Look again at what the undo protects: the order inside the first k − 1 positions. Does that order matter when I measure position k? I only want to know how many of those values are greater than a_k, and that doesn't depend on their order. I need to know how many inversions they have among each other *now*. And I know that too: after a reversal it is pairs minus inside."

### Approach 3: Measure without undoing (recommended)

#### What I say out loud

> "I reverse the first 2, 3, 4, …, n positions, one after the other, and never undo. Before step k, the first k − 1 positions are mixed, but I know how many inversions they contain, and position k is untouched. So the change still tells me how many of them are greater than a_k. After n operations I know the original row. I apply the same reversals to my copy, and now I know the current row. Then I sort it with at most n − 1 more."

#### Intuition

What happens to the row while measuring a = [2, 4, 1, 3]:

```text
 start        2  4  1  3     total 3
 reverse 1-2 [4  2] 1  3     total 4     a_3 = 1 is still in its place
 reverse 1-3 [1  2  4] 3     total 1     a_4 = 3 is still in its place
 reverse 1-4 [3  4  2  1]    total 5
```

Notice the number behind each bracket. It has not moved, so it is still the original a_k when its turn comes. The numbers inside the bracket are the original first k − 1 numbers in another order. How many of them are greater than a_k is the same in every order.

```mermaid title="From the answers to the sorted row"
flowchart LR
    A["1 1: total"] --> B["reverse 1..k for k = 2..n"]
    B --> C["greater[k] for every k"]
    C --> D["original row"]
    D -->|"same reversals on the copy"| E["current row"]
    E --> F["bring 1, 2, 3, ... to their places"]
    F --> G["answer 0: stop"]
    B -->|"answer 0"| G
```

#### Algorithm

1. Send `1 1` to learn the total. If it is 0, stop. `shorter = 0`.
2. For k = 2, …, n: reverse 1..k. If the answer is 0, stop. Then:
   - `inside = (pairs − change) / 2`: the inversions among the first k positions *before* this reversal,
   - `greater[k] = inside − shorter`,
   - `shorter = pairs − inside`: the inversions among them *after* it.
3. Rebuild the original row from `greater`.
4. Reverse the prefixes 2, 3, …, n in the copy. Now it equals the hidden row.
5. Sort the copy and the hidden row together, as before.

#### Why it is correct

**The invariant:** before step k, the first k − 1 positions hold the original first k − 1 values in some order with `shorter` inversions, and the positions from k on are untouched.

- **At the start**, for k = 2, one position has 0 inversions.
- **The measurement.** The pairs among the first k positions are the pairs among the first k − 1, with `shorter` inversions, and the pairs with position k. In the latter, an inversion means that the value before is greater than a_k. So `inside − shorter` is the number of the original earlier values that are greater than a_k, whatever their order is.
- **The step keeps the invariant.** The reversal mixes only the first k positions, and exactly `pairs − inside` of their pairs are inversions afterwards.
- **The rest** (rebuilding and sorting) is the same as in Approach 2, applied to the current row.
- **Stopping.** During the measuring, the program checks each answer for 0. During the sorting, it sends an operation only if a value is at a wrong place, so never after the row is sorted. If the row is not sorted after the measuring, the last sorting operation is answered with 0.

**Why 4n operations are enough.** One operation reads the total, n − 1 measure, and at most n − 1 sort, because after n − 1 values are in place the last one is too. That is at most 2n − 1.

**The 30-second version to say to the interviewer:**

> "Reversing a part flips all pairs inside it and no others. So the change of the count tells me how many inversions were inside. I reverse longer and longer prefixes. Each time one new number joins, and I learn how many of the earlier ones are greater than it. These counts determine the permutation. After n operations I know the whole row, and with at most n − 1 reversals I put each number into its place."

#### Dry run

a = [2, 4, 1, 3]. `1 1` gives the total 3.

| k | Operation | Answer | Row afterwards | pairs | change | inside | greater[k] | shorter |
|---|---|---|---|---|---|---|---|---|
| 2 | `1 2` | 4 | 4 2 1 3 | 1 | +1 | 0 | 0 − 0 = 0 | 1 |
| 3 | `1 3` | 1 | 1 2 4 3 | 3 | −3 | 3 | 3 − 1 = 2 | 0 |
| 4 | `1 4` | 5 | 3 4 2 1 | 6 | +4 | 1 | 1 − 0 = 1 | 5 |

Rebuilding from the right:

| k | Values left | greater[k] | a_k |
|---|---|---|---|
| 4 | 1 2 3 4 | 1 | 3 |
| 3 | 1 2 4 | 2 | 1 |
| 2 | 2 4 | 0 | 4 |
| 1 | 2 | 0 | 2 |

The original row is 2 4 1 3. With the three reversals, the copy becomes 3 4 2 1, the same as in the first table. Sorting:

| i | Position of i | Operation | Answer | Row afterwards |
|---|---|---|---|---|
| 1 | 4 | `1 4` | 1 | 1 2 4 3 |
| 2 | 2 | none | – | – |
| 3 | 4 | `3 4` | 0 | 1 2 3 4 |

Six operations instead of ten.

#### Java code

```java title="Approach 3: measure without undoing (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        measureAndKeep(n);
    }

    static void measureAndKeep(int n) throws IOException {
        int total = reverse(1, 1);               // changes nothing, but shows the count
        if (total == 0) return;
        int[] greater = new int[n + 1];          // greater values before position k at the start
        int shorter = 0;                         // inversions inside the first k - 1 positions now
        for (int k = 2; k <= n; k++) {
            int after = reverse(1, k);
            if (after == 0) return;
            int pairs = k * (k - 1) / 2;
            int inside = (pairs - (after - total)) / 2;   // before this reversal
            greater[k] = inside - shorter;
            shorter = pairs - inside;            // after this reversal
            total = after;
        }
        int[] a = rebuild(n, greater);           // the permutation at the start
        for (int k = 2; k <= n; k++) flip(a, 1, k);   // the permutation now
        sortKnown(n, a);
    }

    /** Rebuilds the permutation from the number of greater values before each position. */
    static int[] rebuild(int n, int[] greater) {
        ArrayList<Integer> left = new ArrayList<>();          // values not placed yet, rising
        for (int v = 1; v <= n; v++) left.add(v);
        int[] a = new int[n + 1];
        for (int k = n; k >= 1; k--) {
            a[k] = left.remove(left.size() - 1 - greater[k]);  // skip the greater ones
        }
        return a;
    }

    /** Sorts the known permutation: value 1 goes to position 1, then 2 to position 2, ... */
    static void sortKnown(int n, int[] a) throws IOException {
        for (int i = 1; i <= n; i++) {
            int p = i;
            while (a[p] != i) p++;
            if (p > i) {
                reverse(i, p);
                flip(a, i, p);
            }
        }
    }

    static void flip(int[] a, int i, int j) {
        while (i < j) {
            int t = a[i];
            a[i++] = a[j];
            a[j--] = t;
        }
    }

    /** Reverses the positions i..j and returns the number of inversions afterwards. */
    static int reverse(int i, int j) throws IOException {
        System.out.println(i + " " + j);
        System.out.flush();                      // without this the judge may never see the operation
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(n) operations, at most 2n − 1**: 1,999 for n = 1000, half of the limit. Over 100 shuffled rows of 1000 numbers, the average was 1,992, and a falling row took 1,998.

The program's own work is O(n²): about n²/4 swaps for repeating the reversals in the copy, up to n²/2 steps for finding the values, and the same order for rebuilding. For n = 1000 that is on the order of a million steps, far below a rough 10^8 per second.

#### Space complexity

**O(n) auxiliary** for the counts, the list of values and the copy of the row.

#### The bridge to the next approach

> "Two operations per position, and I'd stop here. One remark: I first learn everything and then sort. With 4n operations there is room for another way that needs no copy at all: sort while learning."

### Alternative: Insert each number while measuring

#### What I say out loud

> "I keep the first k − 1 positions sorted, either rising or falling. Reversing the first k positions tells me how many of them are greater than the new number, and it brings the new number to the front. In a sorted part, that count is its place. Two more reversals move it there."

#### Intuition

This is insertion sort with reversals. Suppose that the first four positions fall and the new number x = 3 comes next:

```text
 before             6  5  2  1  3
 reverse 1-5        3  1  2  5  6     change says: 2 greater, so 2 smaller
 reverse 1-3        2  1  3  5  6     3 has moved behind the 2 smaller ones
 reverse 1-2        1  2  3  5  6     the smaller ones are in order again
```

The direction of the sorted part changes in every round: it was falling, now it is rising. The program remembers the direction in one variable. No list and no copy are needed.

#### Algorithm

1. Send `1 1` to learn the total. The first position alone counts as rising.
2. For k = 2, …, n, as long as the total is not 0:
   1. A rising part has 0 inversions, a falling one has all (k − 1)(k − 2)/2. This is `shorter`.
   2. Reverse 1..k, and compute `greater` from the change as before. The sorted part has changed its direction.
   3. `before` = the number of values that must stand in front of the new one: the smaller ones if the part is rising now, the greater ones if it is falling.
   4. Reverse 1..before + 1, then 1..before. Skip a reversal of length 1.
3. If the row is falling at the end, reverse 1..n.

#### Why it is correct

**Invariant:** before round k, the first k − 1 positions are sorted in the remembered direction, and the rest is untouched. So `shorter` is known without any measuring, and `greater` is right by the same argument as in Approach 3.

After the reversal, the new value x is in front, followed by the others in the new direction. The first `before` of them belong in front of x. Reversing 1..before + 1 puts them there, but in the opposite order, and reversing 1..before repairs this. Now k positions are sorted. After every operation the program checks for 0. At the end, a rising row would have been answered with 0 already, so only a falling one is left, and one reversal sorts it.

#### Dry run

a = [2, 4, 1, 3], total 3:

| k | Operation | Answer | Row afterwards | greater | Direction now | before | What happens |
|---|---|---|---|---|---|---|---|
| 2 | `1 2` | 4 | 4 2 1 3 | 0 | falling | 0 | 4 is in its place |
| 3 | `1 3` | 1 | 1 2 4 3 | 2 | rising | 0 | 1 is in its place |
| 4 | `1 4` | 5 | 3 4 2 1 | 1 | falling | 1 | one greater value belongs in front of 3 |
| 4 | `1 2` | 6 | 4 3 2 1 | – | falling | – | 3 is behind the 4 |
| end | `1 4` | 0 | 1 2 3 4 | – | rising | – | the falling row is turned around |

Six operations, including `1 1`.

#### Java code

```java title="Alternative: insert each number while measuring"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        insertWhileMeasuring(n);
    }

    static void insertWhileMeasuring(int n) throws IOException {
        int total = reverse(1, 1);               // changes nothing, but shows the count
        boolean rising = true;                   // the first k - 1 positions rise or fall
        for (int k = 2; k <= n && total > 0; k++) {
            int pairs = k * (k - 1) / 2;
            int shorter = rising ? 0 : (k - 1) * (k - 2) / 2;
            int after = reverse(1, k);           // the new value is in front now
            int greater = (pairs - (after - total)) / 2 - shorter;
            rising = !rising;                    // the others have turned around
            total = after;
            int before = rising ? k - 1 - greater : greater;   // values that go before it
            if (before >= 1 && total > 0) total = reverse(1, before + 1);
            if (before >= 2 && total > 0) total = reverse(1, before);
        }
        if (total > 0) reverse(1, n);            // everything falls: turn it around
    }

    /** Reverses the positions i..j and returns the number of inversions afterwards. */
    static int reverse(int i, int j) throws IOException {
        System.out.println(i + " " + j);
        System.out.flush();                      // without this the judge may never see the operation
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(n) operations, at most 3n − 2**: 1 for the start, at most 2 for k = 2, at most 3 for each further k, and 1 at the end. For n = 1000 the average over 100 shuffled rows was 2,979. The program's own work is only O(n), a few calculations per answer.

#### Space complexity

**O(1) auxiliary**: a few integers. This is the only approach within the limit that does not store the row.

## 5. Comparison table

The cost that counts is the number of operations. The programs use no random numbers; "expected" means the average over shuffled rows.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Swap neighbours | O(n²) operations | O(n²): 1,993,008 operations for n = 1000 | O(1) |
| 2. Measure and undo | O(n) operations (2,991), O(n²) steps | O(n): at most 3n − 2 operations | O(n) |
| 3. Measure without undoing | O(n) operations (1,992), O(n²) steps | O(n): at most 2n − 1 operations | O(n) |
| Alternative: insert while measuring | O(n) operations (2,979), O(n) steps | O(n): at most 3n − 2 operations | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Swap neighbours | No formula needed | Breaks the limit for some rows from n = 5 on | For tiny rows, or as the first idea |
| 2. Measure and undo | Always measures the original row, so it is easy to follow | A third of the operations only undo | As a safe version within 4n |
| 3. Measure without undoing | Fewest operations; clear phases | Must track the current row | The answer to give |
| Alternative: insert while measuring | No copy of the row, O(1) memory | The changing direction is easy to mix up | When memory matters more than operations |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** measuring without undoing (Approach 3). If the idea with `shorter` does not come to you, Approach 2 is a complete answer as well: 3n − 2 is below 4n.

**Is it optimal?** Not proved, but the growth can hardly be improved much. Two arguments:

- There are n! permutations, and one answer is a number from 0 to 499,500, so it has less than 19 bits. For n = 1000, log₂(n!) is about 8,530. So in the worst case about 450 operations are needed only to tell the rows apart.
- Sorting a *known* row by reversals can need n − 1 of them for some rows (a published result that I cite, not prove).

So there may be a better method than 2n − 1, but the limit of 4n does not ask for it.

**When to stop:** when the count is a proven 2n − 1 and all rows of up to 7 numbers have been tested.

## 7. Interview script: code it and test it

### What I say while coding

> "First the helper: print i and j, flush, read the count."

> "`1 1` gives me the count at the start. If it's 0, I return at once."

> "In the loop, `inside` describes the moment before the reversal, and `shorter` is updated to the moment after it. I write that in the comments, because mixing up these two moments is the likely bug."

> "To rebuild, I fill from the back. The list of values left is rising, so the value with g greater ones is at index size − 1 − g."

> "Before sorting, I repeat all prefix reversals on my copy. Otherwise I would sort a row that no longer exists."

> "In the sorting loop I don't look at the answers. My copy equals the hidden row, so when it's sorted, no operation follows."

### Testing out loud

**Normal case, a = [2, 4, 1, 3]:** the tables in Approach 3. The answers are 3, 4, 1, 5, 1, 0: six operations.

**The CSES example, a = [3, 1, 2]:** `1 1` gives 2. `1 2` gives 1: change −1, inside 1, greater 1, shorter 0. `1 3` gives 2: change +1, inside 1, greater 1. Rebuilding gives 3 1 2. The current row is 2 3 1. `1 3` gives 1, `2 3` gives 0. Five operations, and 12 are allowed.

**n = 1:** `1 1` gives 0, and the program ends.

**Sorted from the start, a = [1, 2, 3]:** `1 1` gives 0, and the program ends.

**n = 2, a = [2, 1]:** `1 1` gives 1, `1 2` gives 0. The program stops in the measuring phase.

**Sorted by accident, a = [2, 1, 3]:** `1 1` gives 1, `1 2` gives 0. The program must not send `1 3` now, and it doesn't.

**Falling, a = [4, 3, 2, 1]:** the counts are 6, 5, 4, 2, with greater = 1, 2, 3. The current row is 1 3 4 2. `2 4` gives 1, `3 4` gives 0. Six operations.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand the protocol | 4 min | Inversions, `1 1`, stop at 0, 4n operations |
| Neighbour swaps, and why they fail | 4 min | O(n²) operations; only up or down is used |
| The formula for the change | 6 min | Pairs inside turn around, all others stay |
| From prefixes to the permutation | 7 min | `greater[k]`, rebuilding from the right |
| Drop the undo | 4 min | `shorter` after the reversal |
| Code | 10 min | Measure, rebuild, repeat the reversals, sort |
| Test | 6 min | n = 1, n = 2, sorted, the example |
| Discussion | 4 min | Lower bound, memory |

**Where the time should go:** the formula. Write `change = pairs − 2 · inside` and check it with a part of three numbers before building on it.

**If you are stuck:** start with Approach 2. "Reverse, look, undo" lets you study the original row as if it did not change. Counting the operations then shows whether you need more.

## 9. Interviewer challenges

### About the formula

#### Why don't pairs between the inside and the outside of the part change?

**What they are testing:** the fact on which everything rests.

**How to reason:** follow one pair with one position inside and one outside.

**What I say:** "An inversion depends only on which value is to the left of which. A value outside is to the left of the whole part or to the right of it. Wherever the inner value moves inside the part, that stays the same. So only pairs with both values inside can change, and each of them does, because a reversal turns the order around."

**Nuance:** that is special for reversals. If the part were shuffled, some pairs inside would keep their order, and the simple formula would fail.

#### How do you know that `(pairs − change) / 2` is a whole number?

**What they are testing:** whether you trust the formula or a rounding.

**How to reason:** put the definition of the change into it.

**What I say:** "The change is pairs minus two times inside. So pairs minus change is two times inside, which is even. There's never a remainder."

**Nuance:** an odd value would prove that the program and the judge disagree about the row, for example because the total was not updated. It is a useful check while debugging.

### About the operations

#### What if the hidden row becomes sorted while you are still measuring?

**What they are testing:** the rule that the program must end after a 0.

**How to reason:** find the smallest row where it happens.

**What I say:** "With [2, 1, 3], reversing the first two positions sorts the row, and the judge says 0. I check every answer in the measuring loop and return. Without the check, my next line would be an error, although the row is sorted."

**Nuance:** in the sorting phase no check is needed. The program sends an operation only if its copy is not sorted, and the copy is equal to the hidden row.

#### Could you sort with fewer operations than n − 1 once you know the row?

**What they are testing:** honesty about what is known.

**How to reason:** separate this program's strategy from the best possible one.

**What I say:** "Often, yes. Bringing each value to its place uses at most n − 1 reversals, but a good choice can fix two places at once. Finding the smallest number of reversals is a hard problem in general. Here it would not matter, since I'm at half of the limit."

**Nuance:** the problem of the fewest reversals is known as sorting by reversals, and for permutations without signs it is NP-hard (I cite this, I don't prove it).

## 10. Follow-up questions the interviewer might ask

**"Only tell me the permutation, and leave the row as it was."**
Use Approach 2 without the sorting: 1 + 2(n − 1) operations, or Approach 3 and then undo the n − 1 prefix reversals in the opposite order: also 2n − 1. O(n²) steps, O(n) space. The program must accept that a 0 may end the game early.

**"n is 10^5, and the program's own work must be fast."**
Rebuilding needs "the g-th largest value that is left": a Fenwick tree does that in O(log n), as in [[cses-list-removals|List Removals]]. The reversals of the copy can be done by a balanced tree as in [[cses-reversals-and-sums|Reversals and Sums]]. Together O(n log n) time and O(n) space. The insertion while measuring needs only O(n) time anyway.

**"The numbers may repeat."**
Equal values are not an inversion in either order. Then a pair of equal values inside the part is no inversion before and none after, and the formula for the change no longer holds. One number per prefix is then not enough to separate "greater" from "equal".

**"You may only reverse parts of length 2."**
Then each operation removes at most one inversion, so at least as many operations are needed as there are inversions: up to n(n − 1)/2. The first approach is then of the right order, O(n²).

**"The judge gives the count only modulo 2."**
The parity changes by `pairs` modulo 2, whatever the row looks like, because 2 · inside is even. So the answers would say nothing beyond the parity at the start, and the task could not be solved this way.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the answer only as "better" or "worse".** That is one bit out of a number with up to 19 bits.
- **Thinking that the measuring must not change the row.** The order of the earlier values does not matter for the next count. Only their number of inversions does, and it is known.
- **Forgetting the count at the start.** The first change can be computed only if the total before it is known.

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Not stopping at 0
> Without the check in the measuring loop, the program sends `1 3` for [2, 1, 3], although the row is sorted already. Without the first check, a sorted row [1, 2, 3] is destroyed by `1 2`. For [2, 1] nothing bad happens, so test with n = 3.

> [!MISTAKE] Sorting the original row instead of the current one
> Without the loop that repeats the prefix reversals on the copy, the program sorts a row that no longer exists. For [3, 1, 2] and [2, 4, 1, 3] it ends before the judge has said 0.

> [!MISTAKE] `shorter = inside` without undoing
> That is right in Approach 2, where the reversal is undone. In Approach 3 the count after the reversal is `pairs - inside`. With the wrong value, `greater[3]` becomes 3 for [2, 4, 1, 3], although only two values stand before it, and the rebuilding fails with an `IndexOutOfBoundsException`.

> [!MISTAKE] Skipping the first `1 1`
> If the total is assumed to be 0, the first change is wrong. For [2, 4, 1, 3] the program crashes while rebuilding, for [3, 1, 2] it ends unsorted. For [2, 1] it works by luck.

- **Rebuilding from the front.** For position 1, "0 greater before it" says nothing. Only from the back is the set of values left equal to the values at 1..k.
- **Forgetting the division by 2.** The counts become twice as large, and the rebuilding fails for both examples.
- **Not flushing.** The program and the judge wait for each other.

## 12. Pattern recognition

**The pattern:** measuring by differences. An operation changes a total in a way that depends only on a known part. The change of the total is a measurement of this part, and the difference between two neighbouring parts isolates one element.

**Signals in the problem statement:**

- The answer is a number about the whole row, and the operation touches only a part of it.
- The limit is a constant number of operations per element: 4n.
- Inversions and reversals appear together. Reversing turns every pair inside around.

**Related problems in this list:**

- [[cses-hidden-permutation|Hidden Permutation]]: the same hidden data, but with yes-or-no answers, which costs about n · log₂ n questions.
- [[cses-permutation-inversions|Permutation Inversions]]: how adding one element changes the number of inversions.
- [[cses-reversal-sorting|Reversal Sorting]]: sorting a visible row by reversals with the same idea "bring value i to place i", for n up to 200,000.
- [[cses-bubble-sort-rounds-i|Bubble Sort Rounds I]]: the number of larger values before each position, in another role.

**Takeaway:** when a judge reports a total, don't ask whether it got better. Ask which known part changed it, and compute what that part must have looked like.

## 13. 60-second revision card

**Key insight:** reversing a part with `pairs` pairs and `inside` inversions changes the total by `pairs − 2 · inside`. Growing prefixes reveal for each position how many earlier values are greater, and that determines the permutation.

**Invariant:** before step k, the first k − 1 positions hold the original first k − 1 values with `shorter` inversions, and the rest is untouched.

**Complexity:** at most 2n − 1 operations (limit 4n), O(n²) steps, O(n) space.

**Code skeleton:**

```java title="Inversion Sorting, compact version"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;

public class Main {
    static Scanner in;

    public static void main(String[] args) {
        in = new Scanner(System.in);
        int n = in.nextInt();
        int total = reverse(1, 1), shorter = 0;
        int[] greater = new int[n + 1];
        for (int k = 2; k <= n && total > 0; k++) {
            int after = reverse(1, k), pairs = k * (k - 1) / 2;
            int inside = (pairs - (after - total)) / 2;
            greater[k] = inside - shorter;
            shorter = pairs - inside;
            total = after;
        }
        if (total == 0) return;                      // sorted: stop at once
        List<Integer> left = new ArrayList<>(), a = new ArrayList<>();
        for (int v = 1; v <= n; v++) left.add(v);
        for (int k = n; k >= 1; k--) a.add(left.remove(left.size() - 1 - greater[k]));
        Collections.reverse(a);                      // the start, filled from the back
        for (int k = 2; k <= n; k++) Collections.reverse(a.subList(0, k));
        for (int i = 0; i < n; i++) {
            int p = a.indexOf(i + 1);
            if (p == i) continue;
            reverse(i + 1, p + 1);
            Collections.reverse(a.subList(i, p + 1));
        }
    }

    static int reverse(int i, int j) {
        System.out.println(i + " " + j);
        System.out.flush();
        return in.nextInt();
    }
}
```

**Main traps:**

- Start with `1 1` to learn the total.
- Stop at once after a 0, also while measuring.
- `shorter = pairs − inside` after the reversal.
- Sort the *current* row: repeat the prefix reversals on the copy.

**What to say in one breath:** "A reversal flips exactly the pairs inside it, so the change of the count tells me the inversions inside. Reversing the prefixes of length 2 to n shows how many earlier numbers are greater than each number, which determines the row. Then I bring every number to its place: at most 2n − 1 operations."
