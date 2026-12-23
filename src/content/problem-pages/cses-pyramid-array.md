---
problemId: cses-pyramid-array
title: Pyramid Array
source: cses
sourceUrl: https://cses.fi/problemset/task/1747
difficulty: hard
patterns: [additional, greedy, inversions, fenwick-tree]
relatedLessons: [a12-fenwick, a3-merge-sort, a10-local-vs-global, a10-sorting-greedy, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get an array of n different integers. In one move, you may swap two values that stand next to each other. The goal is a pyramid: the values first increase and then decrease. An array that only increases or only decreases is also accepted. Print the smallest number of moves.

**Example 1** (the CSES example)

- Input: `4`, then `2 1 5 3`
- Output: `1`
- Why: swap the first two values. The result is 1 2 5 3, which rises to 5 and then falls.

**Example 2** (an extra example)

- Input: `6`, then `3 6 1 5 2 4`
- Output: `3`
- Why: carry the 1 two places to the left, and swap the 2 with the 4. The result is 1 3 6 5 4 2. No pyramid can be reached with fewer moves.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9, and all values are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are very many possible pyramids, and at first it isn't clear which one to aim for. Small examples on paper help more here than any code.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down all pyramids with the values 1, 2, 3 and 4. How many are there? What do they have in common?
3. For Example 2, find the pyramid that needs only 3 moves. Then try a second pyramid and count its moves.
4. Look at one single value. Which other values does it have to pass, and what does that depend on?
5. Test your program with both examples and with `4 2 1 3 5`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Where can the smallest value stand in a pyramid? There are only two places. How many moves does it cost to bring it to each of them? And once it is there, does it still matter for the other values?

> [!HINT] Hint 2: the kind of tool you need
> Go through the values one by one and decide for each: left end or right end. The cost for a value is the number of values on that side which are still in play. Which values are still in play when it is the turn of v? To count them quickly for each position, you need sums of prefixes that change over time.

> [!HINT] Hint 3: almost the whole plan
> The values still in play are exactly the larger ones. So v costs the smaller one of two numbers: the larger values on its left, and the larger values on its right. Go from the largest value to the smallest. Keep a Fenwick tree over the positions, with a 1 at each position of a value that was already handled. For v, the sum up to its position gives the left number. The rest is the right number. Add up the minimums.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1, and Example 2 gives 3
- [ ] Rising and falling arrays give 0
- [ ] `4 2 1 3 5` gives 4
- [ ] I can say why the decision for one value doesn't change the cost of another one
- [ ] I know the largest possible answer for n = 200,000

## 3. Interview script: understand the problem (≈4 min)

**Me:** I swap neighbours until the array rises and then falls. Is the top at a fixed place?

**Interviewer:** No. It can be anywhere, also at the first or the last place.

**Me:** So a sorted array is fine, in both directions. Are there equal values?

**Interviewer:** No, all values are different.

**Me:** Do you want the final array, or the moves?

**Interviewer:** Only the number of moves.

**Me:** Let me look at the possible results first. I take the values 1, 2, 3, 4.

```text
1 2 3 4      only rising
1 2 4 3
1 3 4 2
1 4 3 2
2 3 4 1
2 4 3 1
3 4 2 1
4 3 2 1      only falling
```

**Me:** Eight pyramids. The 4 is always the top. Every other value is either on the left slope or on the right slope. And if I know the slope for each value, the array is fixed: the left slope is sorted upwards, the right one downwards. So 3 values with 2 choices each give 2³ = 8.

**Interviewer:** Good. So how many are there for n values?

**Me:** 2^(n−1). For n = 200,000 I can't try them. I have to find the right choice for each value directly.

**Me:** First I want to know what a move does. Swapping two neighbours changes the order of these two values, and of no other pair. So I can think about pairs. For the target 1 2 5 3 in Example 1, only the pair (2, 1) is in the wrong order. One pair, one swap.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 2^(n−1) targets are out of reach, and n² = 4 · 10^10 is too slow. I need about n log n. |
| All values are different | Each pair has a smaller and a larger value. I don't have to treat ties. |
| x_i ≤ 10^9 | The values fit in an `int`, but they are too large as array indices. |
| Only neighbours are swapped | The cost is a number of pairs. With free swaps, it would be another problem. |
| Time limit 1 s | Fast input for 200,001 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The top can be at any place | I never have to choose the place of the top. It follows from the choices of the other values. |
| Only rising or only falling is allowed | One slope may be empty. No special case is needed. |
| Only the number of moves is asked for | I may count the moves without making them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer may be larger than an `int` | With n = 200,000 the number of pairs is about 2 · 10^10. I use `long`. |
| An array that is already a pyramid costs 0 | "Minimum number of moves" allows zero moves. |

### Edge cases I will keep in mind

- n = 1 and n = 2: always a pyramid.
- A rising array and a falling array.
- An array that is already a pyramid with the top in the middle.
- Small values in the middle, where most values are expensive: `4 2 1 3 5`.
- A value with the same number of larger values on both sides.
- Values up to 10^9.
- The largest answer for n = 200,000.

## 4. Think out loud: from first idea to best solution

> "A pyramid is fixed by one choice per value: left slope or right slope. I could try all choices. But the smallest value must stand at one of the two ends, so it goes to the nearer one. After that I can forget it, and the same argument holds for the next one. That gives the right answer in n² steps. Then I notice what the cost of a value really is: the number of larger values on the cheaper side. That is a counting question, and a Fenwick tree answers it."

### Approach 1: Try every pyramid (too slow)

#### What I say out loud

> "I build all 2^(n−1) pyramids. For each one, I count the neighbour swaps that turn the array into it. The smallest number is the answer."

#### Intuition

Each value except the largest gets one bit: 0 means left slope, 1 means right slope. If I handle the values from small to large, building the pyramid is easy. The next value goes to the first free place on the left, or to the last free place on the right.

```text
values 1 2 3 5, choices: 1 left, 2 left, 3 right

1 left       1  .  .  .
2 left       1  2  .  .
3 right      1  2  .  3
5            1  2  5  3        the last free place is the top
```

To count the swaps for one target, I also work from left to right. I look for the value that belongs to the first place, and carry it there. Then I do the same for the second place, and so on.

#### Algorithm

1. Sort a copy of the array.
2. For each `choice` from 0 to 2^(n−1) − 1, build the pyramid: bit v of `choice` tells the slope of the v-th smallest value.
3. Count the swaps from the array to this pyramid.
4. Print the smallest count.

#### Why it is correct

**All pyramids are tried.** In a pyramid, the largest value is the top. The values to its left are increasing, those to its right are decreasing. So the slope of each value fixes the whole array, and each combination of slopes is one value of `choice`.

**The swaps are counted correctly.** Compare the array with a target. Call a pair of values wrong if its order in the array is not its order in the target.

- One swap of neighbours changes the order of one pair only. So it can repair at most one wrong pair. That means that at least as many swaps are needed as there are wrong pairs.
- When the program carries a value to the left, it passes values that must stand to its right in the target. So each of its swaps repairs a wrong pair.

Together: the number of swaps is exactly the number of wrong pairs. This fact is used on the whole page.

#### Dry run

Example 1, `2 1 5 3`. The sorted values are 1, 2, 3, 5. The bits are written in the order for 3, 2, 1. A 1 means right slope.

| Bits (3, 2, 1) | Pyramid | Swaps | `best` |
|---|---|---|---|
| 0 0 0 | 1 2 3 5 | 2 | 2 |
| 0 0 1 | 2 3 5 1 | 3 | 2 |
| 0 1 0 | 1 3 5 2 | 4 | 2 |
| 0 1 1 | 3 5 2 1 | 5 | 2 |
| 1 0 0 | 1 2 5 3 | 1 | 1 |
| 1 0 1 | 2 5 3 1 | 2 | 1 |
| 1 1 0 | 1 5 3 2 | 3 | 1 |
| 1 1 1 | 5 3 2 1 | 4 | 1 |

It prints `1`. Compare the rows 1 and 5. The only difference is the slope of the 3, and the cost goes from 2 to 1. Compare the rows 2 and 6: again only the 3 moves to the other slope, and again it is one cheaper. It looks as if the 3 has its own price, independent of the others.

#### Java code

```java title="Approach 1: try every pyramid (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(tryAll(x));
    }

    /** The cheapest pyramid, found by building every one of them. */
    static long tryAll(int[] x) {
        int n = x.length;
        int[] sorted = x.clone();
        Arrays.sort(sorted);
        long best = Long.MAX_VALUE;
        for (long choice = 0; choice < 1L << (n - 1); choice++) {
            int[] pyramid = new int[n];
            int left = 0, right = n - 1;                    // the free places
            for (int v = 0; v < n - 1; v++) {               // from the smallest value to the second largest
                if ((choice >> v & 1) == 0) pyramid[left++] = sorted[v];
                else pyramid[right--] = sorted[v];
            }
            pyramid[left] = sorted[n - 1];                  // one place is left for the largest
            best = Math.min(best, swaps(x, pyramid));
        }
        return best;
    }

    /** The number of neighbour swaps that turn x into target. */
    static long swaps(int[] x, int[] target) {
        int[] a = x.clone();
        long swaps = 0;
        for (int i = 0; i < a.length; i++) {
            int p = i;
            while (a[p] != target[i]) p++;                  // where is the value that belongs here?
            for (; p > i; p--) {                            // carry it to place i
                a[p] = a[p - 1];
                swaps++;
            }
            a[i] = target[i];
        }
        return swaps;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`choice >> v & 1` moves bit v to the last place and then looks at this last bit only.

#### Time complexity

**O(2^(n−1) · n²).** Each of the 2^(n−1) pyramids costs O(n²) for searching and carrying. I counted the steps of these two loops: 23,040 for n = 10 and 3,932,160 for n = 16. The numbers follow the formula 2^(n−1) · n(n − 1)/2. For n = 20, this gives about 10^8 steps, which is roughly one second. For n = 40 it's hopeless.

#### Space complexity

**O(n)** for the sorted copy, the pyramid and the array that is being changed.

#### The bridge to the next approach

> "The table showed that each value seems to have its own price. Let me test that with the smallest value. In every pyramid it stands at the far left or at the far right, since nothing smaller can stand outside of it. Bringing it to the nearer end is cheaper. Does it help or disturb the others? If I carry it out, the order of all the others stays as it was. So I can take the cheaper end, forget the value, and continue with the rest."

### Approach 2: Send the smallest value to the nearer end (too slow)

#### What I say out loud

> "I look for the smallest value. It has some values on its left and some on its right. I carry it to the end with fewer values in between, and add this number to the answer. Then I remove it from the array. The next smallest value is now the smallest one, and I do the same again."

#### Intuition

This is a **greedy algorithm**: it takes the best choice for the moment and never comes back to it. Such a method can be wrong, so it needs a proof. See [[a10-local-vs-global|Local vs global choices]] for examples where it fails.

```mermaid title="Example 2: the smallest value leaves, the others keep their order"
flowchart TD
    A["3 6 1 5 2 4"] -->|"1 goes left: 2 moves"| B["3 6 5 2 4"]
    B -->|"2 goes right: 1 move"| C["3 6 5 4"]
    C -->|"3 goes left: 0 moves"| D["6 5 4"]
    D -->|"4 goes right: 0 moves"| E["6 5"]
    E -->|"5 goes right: 0 moves"| F["6 is the top"]
```

Notice that the values which went left are 1, 3, in this order, and those which went right are 2, 4, 5. From the outside to the inside they get larger on both sides. So the result is 1 3 6 5 4 2, a pyramid.

#### Algorithm

1. Find the position p of the smallest value among the `size` values that are left.
2. There are p values to its left and `size - 1 - p` to its right. Add the smaller number to `moves`.
3. Remove the value and close the gap. The order of the others doesn't change.
4. Repeat until nothing is left.

#### Why it is correct

**The result is reachable with this many moves.** Carrying a value to the end of the remaining part takes one swap for each value in between. The next value is larger and stops right before it. So both slopes rise towards the middle.

**No other way is cheaper.** Let me show it for the smallest value s, with p values on its left and r on its right.

1. In every pyramid, s stands at one of the two ends. Anywhere else, it would have a larger value on both sides, and then the array falls to s and rises again. That's not a pyramid.
2. To get to the left end, s must be swapped with each of the p values on its left. To the right end, with each of the r values. So at least min(p, r) moves involve s.
3. Now take any sequence of moves that leads to a pyramid, and cross out s everywhere. The moves with s disappear. All other moves are still swaps of neighbours in the array without s. And a pyramid without its smallest value is still a pyramid.
4. So the other moves are at least as many as the best solution for the array without s.

The total is therefore at least min(p, r) plus the best result for the rest. The program reaches exactly this number. The same argument is then used for the rest, until one value is left.

#### Dry run

Example 2, `3 6 1 5 2 4`.

| Values left | Smallest | p, left of it | Right of it | Goes to | `moves` |
|---|---|---|---|---|---|
| 3 6 1 5 2 4 | 1 | 2 | 3 | left | 2 |
| 3 6 5 2 4 | 2 | 3 | 1 | right | 3 |
| 3 6 5 4 | 3 | 0 | 3 | left | 3 |
| 6 5 4 | 4 | 2 | 0 | right | 3 |
| 6 5 | 5 | 1 | 0 | right | 3 |
| 6 | 6 | 0 | 0 | stays | 3 |

It prints `3`. For Example 1, the same program adds 1 for the value 1 and 0 for all others, and prints `1`.

#### Java code

```java title="Approach 2: send the smallest value to the nearer end (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(peel(x));
    }

    /** Sends the smallest value to the nearer end and forgets it, until nothing is left. */
    static long peel(int[] x) {
        long moves = 0;
        for (int size = x.length; size > 0; size--) {       // x[0], ..., x[size - 1] are still there
            int p = 0;
            for (int i = 1; i < size; i++) if (x[i] < x[p]) p = i;
            moves += Math.min(p, size - 1 - p);             // values to its left, values to its right
            System.arraycopy(x, p + 1, x, p, size - 1 - p); // close the gap
        }
        return moves;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²).** With `size` values left, the search looks at `size - 1` of them, and closing the gap moves at most `size - 1`. The searches alone take n(n − 1)/2 comparisons, which is about 2 · 10^10 for n = 200,000. On one laptop, the program took about 15 seconds for a random array of this size, measured once. The limit is 1 second.

#### Space complexity

**O(1)** besides the input array, which the program overwrites.

#### The bridge to the next approach

> "The choices are right now. What costs time is keeping the array of the remaining values. What do I need from it? For the value v, only two numbers: how many remaining values are on its left, and how many on its right.
>
> Which values remain when it's the turn of v? All smaller ones are gone, and all larger ones are still there. So the two numbers are: the larger values on the left of v, and the larger values on the right of v, in the original array. I don't have to simulate anything.
>
> Checking all other values for each v would again be n² steps. But if I go from the largest value to the smallest, the group of larger values grows by one each time. I mark their positions, and ask how many marks are to the left of v. That's a prefix sum in an array that changes."

### Approach 3: Count the larger values on both sides with a Fenwick tree (recommended)

#### What I say out loud

> "Each value v costs the minimum of two counts: the larger values on its left and the larger values on its right. I go through the values from large to small. A Fenwick tree over the positions has a 1 wherever a larger value stands. The sum up to the position of v is the left count. The number of marks minus that is the right count. I add the minimum, and then I mark the position of v."

#### Intuition

Look at the value 2 in Example 2. The larger values were handled before it, and their positions are marked.

```text
position           1   2   3   4   5   6
value              3   6   1   5   2   4
larger than 2      1   1   0   1   .   1

                   left of it: 3        right of it: 1

go left:  swap with 5, 6 and 3          3 moves
go right: swap with 4                   1 move       cheaper
```

Notice position 3. The value there is 1, which is smaller than 2, so there is no mark and it isn't counted. The pair (1, 2) is paid for when it's the turn of the value 1. In this way, every pair belongs to its smaller value, and no pair is paid for twice.

**The tree.** A **[[a12-fenwick|Fenwick tree]]** keeps an array of numbers. It can change one entry and add up the first i entries, each in about log₂ n steps. Cell i holds the sum of a block that ends at i, and the length of the block is the lowest 1 bit of i, written `i & -i`. A change goes upwards with `i += i & -i`, a sum goes downwards with `i -= i & -i`. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains why this works.

**The order of the values.** I need the values from large to small, together with their positions. I pack both into one `long`: the value in the upper 32 bits, the position in the lower 32 bits. Sorting these numbers sorts by value, and the position comes along.

#### Algorithm

1. For each position i from 1 to n, store `x[i] * 2^32 + i` in `order`. Sort `order`.
2. Go through `order` from the end. When it's the turn of the index k, exactly the n − 1 − k larger values are marked.
3. `left` is the number of marks up to the position of the value. The right number is `larger - left`.
4. Add the smaller number to `moves`, then mark the position.

The position itself isn't marked yet when I ask. So it doesn't matter whether the sum goes up to the position or to the place before it.

#### Why it is correct

It computes the same sum as Approach 2, since the values that remain there when it's the turn of v are exactly the larger ones. The proof can also be told with pairs, and that shows why the choices don't disturb each other.

Take a pair of a smaller value v and a larger value w. In a pyramid, if v is on the left slope, every larger value stands to its right. If v is on the right slope, every larger value stands to its left. So the slope of v alone decides the order of the pair. The slope of w doesn't matter.

- **v on the left slope:** the wrong pairs are those with a larger value on the left of v. Their number is L(v).
- **v on the right slope:** the wrong pairs are those with a larger value on the right of v. Their number is R(v).

From Approach 1, I know that the number of moves is the number of wrong pairs. If I group the pairs by their smaller value, the total is a sum with one part for each v, and this part is L(v) or R(v). Each part depends only on the choice for v.

- **Not less:** every pyramid costs at least the sum of min(L(v), R(v)).
- **Not more:** I may choose the cheaper slope for each v on its own. Any combination of slopes is a pyramid. So the sum of the minimums is reached.

**The 30-second version to say to the interviewer:**

> "A pyramid is fixed by a slope for each value. Take any pair. If the smaller value is on the left slope, the larger one must be on its right, and the other way round. So the order of a pair depends only on the slope of the smaller value. The number of neighbour swaps is the number of pairs in the wrong order. So a value costs either the larger values on its left or those on its right, and I can take the minimum for each value separately. I count them from large to small with a Fenwick tree over the positions, in n log n."

#### Dry run

Example 2, `3 6 1 5 2 4`. The column "tree" shows the cells 1 to 6 after the value was marked.

| Value | Position | `larger` | `left` | `larger - left` | Minimum | `moves` | Tree |
|---|---|---|---|---|---|---|---|
| 6 | 2 | 0 | 0 | 0 | 0 | 0 | 0 1 0 1 0 0 |
| 5 | 4 | 1 | 1 | 0 | 0 | 0 | 0 1 0 2 0 0 |
| 4 | 6 | 2 | 2 | 0 | 0 | 0 | 0 1 0 2 0 1 |
| 3 | 1 | 3 | 0 | 3 | 0 | 0 | 1 2 0 3 0 1 |
| 2 | 5 | 4 | 3 | 1 | 1 | 1 | 1 2 0 3 1 2 |
| 1 | 3 | 5 | 2 | 3 | 2 | 3 | 1 2 1 4 1 2 |

For the value 2 at position 5, the sum reads cell 5 (0) and cell 4 (3), which makes 3. The tree has 4 marks at this moment, so one is on the right. The minimum is 1. It prints `3`.

The left and right counts are the same as in the table of Approach 2, only from the last row to the first.

#### Java code

```java title="Approach 3: count the larger values on both sides with a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] order = new long[n];                         // value and position packed into one number
        for (int i = 1; i <= n; i++) order[i - 1] = (long) read(in) << 32 | i;
        Arrays.sort(order);                                 // by value

        int[] tree = new int[n + 1];                        // Fenwick tree: 1 at the position of each larger value
        long moves = 0;
        for (int k = n - 1; k >= 0; k--) {                  // from the largest value to the smallest
            int position = (int) order[k];                  // the lower 32 bits
            int larger = n - 1 - k;                         // so many values are in the tree
            int left = count(tree, position);
            moves += Math.min(left, larger - left);
            add(tree, position);
        }
        System.out.println(moves);
    }

    /** Marks position i. */
    static void add(int[] tree, int i) {
        for (; i < tree.length; i += i & -i) tree[i]++;
    }

    /** How many of the positions 1, ..., i are marked. */
    static int count(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`(long) read(in) << 32 | i` first turns the value into a `long`, then shifts it by 32 bits, and then puts the position into the free lower half. The cast `(int) order[k]` keeps only the lower 32 bits, so it gives the position back.

#### Time complexity

**O(n log n).** Sorting n numbers takes O(n log n) for typical inputs. Then each value causes one sum and one change in the tree. Each of them visits at most ⌊log₂ n⌋ + 1 = 18 cells for n = 200,000. So the bound is 7.2 million cells. For a random array, I counted 3,586,054.

About the sort: `Arrays.sort(long[])` is a kind of quicksort. Current versions of Java switch to heapsort if the splits get bad. Older ones could need O(n²) for specially built inputs. This is a property of the implementation, not a promise of the documentation.

On one laptop (JDK 17, whole program with start of the JVM, measured once), n = 200,000 took about 0.09 seconds for random values.

#### Space complexity

**O(n)**: one `long` and one `int` per value, about 2.4 MB for n = 200,000.

#### The bridge to the next approach

> "This is my answer. If I don't remember the Fenwick tree, there's another well-known way to count larger values on the left: merge sort. It has the same running time and uses only a loop that many people can write from memory."

### Alternative: Count with merge sort

#### What I say out loud

> "I merge sorted pieces. When I take a value from the right piece, all values that still wait in the left piece are larger, and they stood to its left in the original array. So I add their number to the left count of this value. At the end, the array is sorted. The place of a value tells me how many larger ones exist, and the rest of them must be on its right."

#### Intuition

[[a3-merge-sort|Merge sort]] starts with pieces of one value and joins two neighbouring pieces at a time. The left piece always comes from places further left. So each merge shows larger values on the left as a side effect.

```mermaid title="Example 2: the merges, and what they add to the left counts"
flowchart TD
    A["3 | 6"] --> D["3 6: adds nothing"]
    B["1 | 5"] --> E["1 5: adds nothing"]
    C["2 | 4"] --> F["2 4: adds nothing"]
    D --> G["1 3 5 6: +2 for 1, +1 for 5"]
    E --> G
    G --> H["1 2 3 4 5 6: +3 for 2, +2 for 4"]
    F --> H
```

Notice the 1. When it is taken from the piece 1 5, both 3 and 6 are still waiting. So it gets + 2. In the last merge it comes from the left piece, and nothing is added.

#### Algorithm

1. `a` holds the values, `from[i]` the original place of `a[i]`, and `left[p]` the count for the value that started at place p.
2. For the lengths `half` = 1, 2, 4, …: merge each piece of this length with its right neighbour. When a value of the right piece is taken, add the number of waiting values, `mid - i`, to its count.
3. After the last merge, `a` is sorted. The value at index k has n − 1 − k larger ones. Add the minimum of the left count and the remaining number.

The loops work from the bottom up, so there is no recursion.

#### Why it is correct

Take a value w and a larger value u on its left. At some moment, they are in two pieces that are being merged, u in the left one and w in the right one. This happens exactly once, since afterwards they are in the same piece. In this merge, w is taken before u, as it is smaller. So u is still waiting and is counted once. A smaller value on the left is taken before w and isn't counted. So `left` holds exactly L(v) for each value v. All larger values are either left or right of v, so R(v) is their total number minus L(v).

#### Dry run

Example 2, `3 6 1 5 2 4`. The table lists every value that is taken from a right piece.

| `half` | Taken from the right piece | Still waiting on the left | Added |
|---|---|---|---|
| 1 | 6 | none | 0 |
| 1 | 5 | none | 0 |
| 1 | 4 | none | 0 |
| 2 | 1 | 3 6 | 2 |
| 2 | 5 | 6 | 1 |
| 4 | 2 | 3 5 6 | 3 |
| 4 | 4 | 5 6 | 2 |

In the round with `half` = 2, the piece 2 4 has no partner and is copied. At the end:

| Value | L | Larger values in total | R | Minimum |
|---|---|---|---|---|
| 1 | 2 | 5 | 3 | 2 |
| 2 | 3 | 4 | 1 | 1 |
| 3 | 0 | 3 | 3 | 0 |
| 4 | 2 | 2 | 0 | 0 |
| 5 | 1 | 1 | 0 | 0 |
| 6 | 0 | 0 | 0 | 0 |

The sum is `3`.

#### Java code

```java title="Alternative: count with merge sort"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = read(in);
        int[] from = new int[n];                            // from[i] = first place of the value a[i]
        int[] left = new int[n];                            // left[p] = larger values to the left of first place p
        for (int i = 0; i < n; i++) from[i] = i;

        int[] b = new int[n], fromB = new int[n];
        for (int half = 1; half < n; half *= 2) {           // merge sorted pieces of this length in pairs
            for (int l = 0; l < n; l += 2 * half) {
                int mid = Math.min(l + half, n), r = Math.min(l + 2 * half, n);
                int i = l, j = mid;
                for (int t = l; t < r; t++) {
                    if (j == r || i < mid && a[i] < a[j]) {
                        b[t] = a[i];
                        fromB[t] = from[i++];
                    } else {
                        left[from[j]] += mid - i;           // the rest of the left piece is larger
                        b[t] = a[j];
                        fromB[t] = from[j++];
                    }
                }
            }
            int[] swap = a; a = b; b = swap;
            swap = from; from = fromB; fromB = swap;
        }

        long moves = 0;
        for (int k = 0; k < n; k++) {                       // a is sorted: n - 1 - k values are larger than a[k]
            int onTheLeft = left[from[k]];
            moves += Math.min(onTheLeft, n - 1 - k - onTheLeft);
        }
        System.out.println(moves);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n) in every case.** The outer loop runs ⌈log₂ n⌉ times, which is 18 for n = 200,000. Each round copies all n values once. So there are 3.6 million copies. The bound doesn't depend on the input, and no library sort is needed. On one laptop, the program took about 0.07 seconds for a random array with n = 200,000, measured once.

#### Space complexity

**O(n)**: five `int` arrays, about 4 MB for n = 200,000.

## 5. Comparison table

n = number of values. No approach uses chance or hashing. For the library sort, see the remark in Approach 3.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every pyramid | O(2^(n−1) · n²) | O(2^(n−1) · n²) | O(n) |
| 2. Smallest value to the nearer end | O(n²) | O(n²) | O(1) |
| 3. Fenwick tree over the positions | O(n log n) | O(n log n) with a sort that guarantees it | O(n) |
| Alternative: merge sort | O(n log n) | O(n log n) | O(n) |

The input array is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every pyramid | Needs no idea about the cost | Hopeless above n = 20 | To test a guess with small arrays |
| 2. Smallest value to the nearer end | Easy to follow, contains the proof | 2 · 10^10 steps | As the step that leads to the formula |
| 3. Fenwick tree over the positions | Short code, close to the formula | You must know the tree | The answer in an interview |
| Alternative: merge sort | No tree, no library sort, fixed bound | More arrays, more indices to get wrong | If merge sort is what you know best |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell it in the order in which it was found: the smallest value goes to an end, then the formula with the larger values, then the tree. The formula without a reason looks like a guess.

**Is it optimal?** The answer is the true minimum, as shown above. For the running time, at least all n values must be read. So O(n) is a lower bound in the worst case. I don't claim that O(n log n) is the best possible. For n = 200,000 there is nothing left to gain.

**When another one is better in practice:** the merge sort is about as fast, and its bound holds for every input. Take it if you are more sure of it.

**Where to stop:** after one solution in O(n log n). Use the remaining time for the proof. That's what the interviewer will ask about.

## 7. Interview script: code it and test it

### What I say while coding

> "I need the values in sorted order with their positions. I pack both into a `long`, value first. Then a plain sort is enough, and I don't need objects or a comparator."

> "The cast to `long` must come before the shift. An `int` shifted by 32 bits isn't changed at all in Java."

> "I go from the largest value down. So the marks in the tree are always the larger values, and there are n − 1 − k of them."

> "I ask only for the left side. The right side is the rest."

> "First ask, then mark. A value isn't larger than itself."

> "`moves` is a `long`. The counts in the tree are at most n, so they can be `int`."

### Testing out loud

**A normal case, Example 1:** 5 finds no marks. 3 at position 4 has the 5 on its left and nothing on its right: 0. 2 at position 1 has nothing on its left: 0. 1 at position 2 has one larger value on its left and two on its right: 1. It prints `1`. Correct.

**Example 2, `3 6 1 5 2 4`:** the minimums are 0, 0, 0, 0, 1, 2, from the largest value to the smallest. It prints `3`. Correct.

**n = 1, `7`:** one value, no marks. It prints `0`. Correct.

**n = 2, `9 4`:** the 4 has one larger value on its left and none on its right. It prints `0`. Correct.

**Rising, `1 2 3 4 5`:** no value has a larger one on its left. Every minimum is 0. It prints `0`. Correct.

**Falling, `5 4 3 2 1`:** no value has a larger one on its right. It prints `0`. Correct.

**Already a pyramid, `1 3 4 2`:** the left counts are 0 for the 4, 0 for the 3 and 2 for the 2. The 2 has nothing larger on its right. The 1 has nothing on its left. It prints `0`. Correct.

**Small values in the middle, `4 2 1 3 5`:** the 3 has one larger value on each side: 1. The 2 has one on its left and two on its right: 1. The 1 has two on each side: 2. It prints `4`. This also tests equal counts on both sides: it doesn't matter which side is taken.

**Large values, `1000000000 1 999999999`:** the packed numbers are about 4.3 · 10^18, still below the limit of `long`, which is about 9.2 · 10^18. The 1 has one larger value on each side. It prints `1`. Correct.

**The largest answer:** each value has g larger ones, for g = 0 to n − 1, and costs at most g/2, rounded down. The sum is (n − 1)²/4, rounded down. An array with the small values in the middle, sorted so that the next larger ones are added in turn on the left and on the right, reaches it. For n = 200,000, the program prints `9999900000`, which is too large for an `int`.

**Official tests:** the site stores 8 small official tests, with n up to 10. All programs on this page pass them. I also compared the programs with a search that makes real swaps, for every order of up to 7 values. The fast ones were tested with n = 200,000 against a second counting method.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The place of the top, one slope may be empty, neighbours only |
| Pyramids and pairs | 6 min | One choice per value, one swap changes one pair |
| Smallest value first | 7 min | It goes to an end, take the nearer one, forget it |
| The formula | 6 min | Larger values left and right, take the minimum |
| Code | 8 min | Packed sort, tree, main loop |
| Test | 4 min | Both examples, falling, small values in the middle |
| Challenges and follow-ups | 8 min | Proof, size of the answer, equal values |
| Reserve | 2 min | |

**Where the time should go:** into the reason why the choices are independent. The program is short once the formula stands.

**If you get stuck:**

1. List all pyramids for 4 values. Look where the 1 stands, then where the 2 stands.
2. Solve a smaller question: what does it cost to bring only the smallest value to its place?
3. If you have the greedy method but no fast version, write down what it needs in each step: two counts. Then ask which values are counted.
4. If the tree doesn't come to mind, say the formula and offer the double loop. It is correct, and you can improve the counting afterwards.

## 9. Interviewer challenges

### About the idea

#### You choose the cheaper side for each value on its own. How do you know that these choices fit together?

**What they are testing:** the central step of the proof.

**How to reason:** there are two things to check. Is every combination of choices a valid pyramid? And does the choice for one value change the price of another?

**What I say:** "Every combination is valid: I sort the left group upwards and the right group downwards, and put the largest value between them. The price is a number of pairs in the wrong order. I look at one pair. If the smaller value is on the left slope, the larger one ends up on its right, no matter which slope the larger one has. So the smaller value alone decides this pair. If I group the pairs by their smaller value, each group depends on one choice only."

**Nuance:** if I grouped the pairs by the larger value, this wouldn't work. For the larger value w, the order with a smaller value v depends on the slope of v, not on that of w.

#### Why do you start with the smallest value and not with the largest?

**What they are testing:** whether you understand the direction, or only remember "sort and count".

**How to reason:** which value has only two possible places in the final array? What would the program compute with the other direction?

**What I say:** "Only the smallest value has a place that I know: an end. The largest one is the top, and the top can be anywhere. If I sent the largest value to the nearer end each time, I'd build a valley, high outside and low inside. I tried it. For both of my examples it prints the right number by luck. But for 1 3 2, which is already a pyramid, it prints 1 instead of 0."

**Nuance:** the program with the tree goes from large to small, but only because the marks have to be the larger values. The decision for a value doesn't depend on the order of the loop.

#### Wouldn't it be enough to leave the largest value where it is and sort both sides?

**What they are testing:** whether you check a tempting shortcut with an example.

**How to reason:** find a value that has few larger values in the direction across the top, but many in the other one.

**What I say:** "That gives a pyramid, but not always the cheapest one. In 3 6 1 5 2 4, the largest value is at position 2. If everything on its right stays there, I need 4 moves. The 1 alone has three larger values on its right. It is cheaper to carry it past the 6 and the 3 to the left end, for 2 moves. The best total is 3."

**Nuance:** for the first example, the shortcut gives the right answer, 1. So the official example doesn't show the mistake.

### About the code

#### How large can the answer get?

**What they are testing:** whether you can find a bound, and choose the type from it.

**How to reason:** how many larger values can the k-th largest value have? What is the largest possible minimum of two numbers with a fixed sum?

**What I say:** "A value with g larger ones pays at most half of g, rounded down. The sum over g from 0 to n − 1 is (n − 1)²/4, rounded down. For n = 200,000, that is 9,999,900,000. An `int` ends at about 2.1 billion, so I need a `long`."

**Nuance:** the bound is reached, for example by 4 2 1 3 5 with 16/4 = 4 moves. With `int`, the program prints 1409965408 for the largest case. This number looks harmless, since it isn't even negative.

## 10. Follow-up questions the interviewer might ask

**"What if equal values are allowed, and a slope may contain equal neighbours?"**
Then a value pays only for the strictly larger ones, and equal values never have to pass each other. In the program, handle a group of equal values together: first ask for all of them, then mark all of them. The number of larger values is the number of marks before the group. Still O(n log n) time and O(n) space. If the slopes must be strict, there may be no solution, for example with three equal values.

**"Print the final array."**
Keep two lists while deciding. A value whose left count is not larger goes to the left list, otherwise to the right list. The program goes from large to small, so print the left list backwards, and then the right list forwards. The largest value has the counts 0 and 0 and lands in the left list, where it is printed last. That is correct. O(n) more time and space.

**"Build a valley instead: first decreasing, then increasing."**
Turn the order around. Now the largest value must go to an end, and each value pays the minimum of the smaller values on its left and on its right. Go from the smallest value to the largest. Same time and space.

**"A swap costs the smaller one of the two values."**
The pairs are still grouped by their smaller value v, and each swap in this group costs v. So the answer is the sum of v · min(L(v), R(v)). The choices stay the same. O(n log n) time and O(n) space. Be careful with the size: with 200,000 different values near 10^9, the sum can reach about 10^19, which is more than a `long` can hold.

**"I want the list of the moves, not only their number."**
The list can have up to 10^10 entries, so printing it can take far more than a second for large n, no matter how it is found. For small n, choose the slopes, and then carry the values to their places as in Approach 1. That takes O(n²) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping the largest value in its place.** For `3 6 1 5 2 4`, sorting both sides of the 6 costs 4 instead of 3 (verified).
- **Comparing only the two sorted arrays.** The better one of "all rising" and "all falling" costs 2 for Example 1 and 7 for Example 2 (verified). The minimum must be taken for each value, not once for the whole array.
- **Counting all values on the way to the end.** The distance to the nearer end in the original array is too much, since smaller values are already gone. Example 1 gives 2, and Example 2 gives 6 (verified).
- **Trusting the greedy method without a proof.** Here it is right, but the interviewer will ask why.

### Implementation mistakes

> [!MISTAKE] Going through the values in the wrong direction
> If the loop starts with the smallest value, the tree holds the smaller values. The program then solves the valley problem. Example 1 gives 1 and Example 2 gives 3, both right by luck. But `1 3 2` gives `1` instead of `0` (verified). Always test a small pyramid.

- **Shifting before the cast.** `(long) (read(in) << 32 | i)` doesn't shift at all, because an `int` is shifted by 32 modulo 32 = 0 bits. For Example 1, the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **`int` for the sum.** The largest case prints `1409965408` instead of `9999900000` (verified).
- **Counting all places on the right.** With `n - position` instead of `larger - left`, Example 2 gives 4 (verified), since the 5 then pays for the smaller values 2 and 4 on its right.
- **Using the value as the index in the tree.** The tree is over positions. The values go up to 10^9.
- **Positions from 0.** `0 & -0` is 0, so the loop in `add` would never end. Positions start at 1.

## 12. Pattern recognition

**The pattern:** a minimum number of neighbour swaps is a number of pairs in the wrong order. Split the pairs so that each group depends on one decision, take the best decision for each group, and count with a Fenwick tree or with merge sort.

**Signals in the problem statement:**

- "Swap two adjacent values" together with "minimum number of moves".
- A target that isn't one fixed order, but a shape with choices.
- The extreme value (here the smallest) has only very few possible places.
- n is about 2 · 10^5, so all pairs have to be counted without looking at each one.

**Related problems in this list:**

- [[cses-sliding-window-inversions|Sliding Window Inversions]]: counts smaller and larger values with the same tree, in a moving window.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: explains the Fenwick tree from the beginning.
- [[cses-list-removals|List Removals]]: values disappear from an array, and the positions of the others change.
- [[cses-permutation-inversions|Permutation Inversions]]: counts permutations by their number of inversions.
- [[cses-inversion-sorting|Inversion Sorting]]: an interactive task about sorting and inversions.

**Takeaway:** if one swap changes one pair, stop thinking about moves. Think about pairs, and ask who decides the order of each pair.

## 13. 60-second revision card

**Key insight:** the smallest value must go to an end. When it's the turn of v, only larger values are left. So v costs the minimum of the larger values on its left and the larger values on its right.

**Invariant:** when v is handled, the tree has a mark at the positions of exactly the values that are larger than v.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Pyramid Array with a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] order = new long[n];
        for (int i = 1; i <= n; i++) order[i - 1] = (long) read(in) << 32 | i;
        Arrays.sort(order);
        int[] tree = new int[n + 1];
        long moves = 0;
        for (int k = n - 1; k >= 0; k--) {
            int position = (int) order[k], larger = n - 1 - k, left = 0;
            for (int i = position; i > 0; i -= i & -i) left += tree[i];
            moves += Math.min(left, larger - left);
            for (int i = position; i <= n; i += i & -i) tree[i]++;
        }
        System.out.println(moves);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Go from the largest value to the smallest.
- First ask, then mark.
- The right count is the number of marks minus the left count.
- Cast to `long` before the shift.
- The answer needs a `long`.

**What to say in one breath:** "The number of neighbour swaps is the number of pairs in the wrong order. In a pyramid, the order of a pair depends only on the slope of its smaller value. So each value chooses its cheaper side: the larger values on its left, or the larger values on its right. I go from large to small, mark positions in a Fenwick tree, and add up the minimums. n log n, and the sum needs a long."
