---
problemId: cses-distinct-values-sum
title: Distinct Values Sum
source: cses
sourceUrl: https://cses.fi/problemset/task/3150
difficulty: medium
patterns: [additional, contribution-technique, hashing, combinatorics, sorting-searching]
relatedLessons: [a2-hashing, a2-frequency-counting, a2-sorting-based, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n integers. A subarray is a contiguous piece of it, from some place a to some place b, with a ≤ b. For each subarray, count how many different values it contains. Print the sum of all these counts.

**Example 1** (the CSES example)

- Input: `5`, then `1 2 3 1 1`
- Output: `29`
- Why: there are 15 subarrays. 6 of them have one distinct value, 4 have two, and 5 have three. So the sum is 6 · 1 + 4 · 2 + 5 · 3 = 29.

**Example 2** (an extra example)

- Input: `6`, then `4 7 4 4 9 7`
- Output: `41`
- Why: for example, the whole array has the three values 4, 7 and 9, so it adds 3. The subarray `4 4` adds 1. All 21 subarrays together give 41.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for each value.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program can become very short. The work is in finding a different way to count the same thing.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write a slow program, and count its steps for n = 200,000.
3. Compute the largest possible answer. Which type do you need?
4. Take Example 2 and look only at the value 4. How much does this value add to the sum?
5. Test with all values equal and with all values different.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The sum goes over all subarrays, and for each one over its values. You may add in a different order. Fix one value first. In how many subarrays does it appear?

> [!HINT] Hint 2: the kind of tool you need
> If a value is there several times, one subarray must count it only once. So choose one of the copies to speak for the subarray, for example the first copy inside it. Then ask for each place: for how many subarrays is this place the chosen copy? A hash map can tell you where the previous copy was.

> [!HINT] Hint 3: almost the whole plan
> Go through the places i = 1 to n. Let p be the place of the previous equal value, or 0 if there is none. Place i is the first copy in a subarray exactly if the subarray starts at one of p + 1 to i, and ends at one of i to n. That gives (i − p) · (n − i + 1) subarrays. Add this up in a 64-bit number, and store i as the last place of the value.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 29 and Example 2 gives 41
- [ ] Four equal values give 10, four different values give 20
- [ ] I know the answer for 200,000 different values, and it is not negative
- [ ] I can say why no subarray counts a value twice
- [ ] n = 200,000 finishes within a second

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each subarray I count different values, not elements. So `1 1` counts 1. And two subarrays with the same content at different places both count?

**Interviewer:** Yes. The sum goes over all pairs a ≤ b.

**Me:** Let me do the first example as a table. The rows are the starts, the columns are the ends.

```text
x =              1   2   3   1   1
end b            1   2   3   4   5

start a = 1      1   2   3   3   3        12
start a = 2          1   2   3   3         9
start a = 3              1   2   2         5
start a = 4                  1   1         2
start a = 5                      1         1
                                          --
                                          29
```

**Interviewer:** That's right. How large can the table be?

**Me:** n(n + 1)/2 cells. For n = 200,000 that's about 2 · 10^10. I can't visit every cell, even if I could fill it in one step. So I have to add many cells at once.

**Interviewer:** And how large can the sum be?

**Me:** The largest case is that all values are different. Then a subarray of length L counts L. The sum is n(n + 1)(n + 2)/6, about 1.33 · 10^15. That doesn't fit into an `int`, but into a `long`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | About 2 · 10^10 subarrays. I must count them in groups. O(n) or O(n log n) is the target. |
| 1 ≤ x_i ≤ 10^9 | Too large for an array with one place per value. I need a hash map or sorting. |
| Time limit 1 s | Fast reading of 200,000 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All pairs a ≤ b count, also with equal contents | I count places, not contents. |
| A value that is there several times counts once per subarray | This is the difficulty: I need a rule that avoids double counting. |
| The exact sum is printed, without a modulus | I need `long`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The largest sum is 1,333,353,333,400,000 | I derived it from the limits. It is far below the limit of `long`, about 9.2 · 10^18. |
| The values themselves don't matter, only which ones are equal | So any way to recognise equal values is fine. |

### Edge cases I will keep in mind

- One value: `8`.
- All equal: `5 5 5 5`.
- All different: `1 2 3 4`.
- A copy far away: `6 2 6`.
- Large values: `1000000000 1`.
- The largest answer: 200,000 different values.

## 4. Think out loud: from first idea to best solution

> "The direct way tests each subarray with a new set. If I let one set grow, I save a factor of n, but there are still 2 · 10^10 subarrays. So I turn the sum round. Instead of asking 'which values does this subarray have', I ask 'in how many subarrays is this value'. First I solve that with the gaps between equal values. Then I find a rule that needs only the previous copy."

In the whole page, places are counted from 1 to n.

### Approach 1: A new set for every subarray (too slow)

#### What I say out loud

> "I follow the definition. For each start and each end, I put the values into a set and add its size."

#### Intuition

A set keeps every value once. So its size is the number of distinct values. See [[a2-hashing|Hashing]] if sets are new to you.

#### Algorithm

1. For each start a and each end b ≥ a: make an empty set, and add x_a, …, x_b.
2. Add the size of the set to the sum.
3. Print the sum.

#### Why it is correct

It is the definition from the statement. Each pair a ≤ b is visited once.

#### Dry run

Example 1, `1 2 3 1 1`.

| a | Sizes for b = a, a + 1, …, 5 | Sum afterwards |
|---|---|---|
| 1 | 1, 2, 3, 3, 3 | 12 |
| 2 | 1, 2, 3, 3 | 21 |
| 3 | 1, 2, 2 | 26 |
| 4 | 1, 1 | 28 |
| 5 | 1 | 29 |

It prints 29.

#### Java code

```java title="Approach 1: a new set for every subarray (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(testAll(x));
    }

    /** Builds a new set for every subarray and adds up the sizes. */
    static long testAll(int[] x) {
        long sum = 0;
        for (int a = 0; a < x.length; a++) {
            for (int b = a; b < x.length; b++) {
                Set<Integer> values = new HashSet<>();
                for (int i = a; i <= b; i++) values.add(x[i]);
                sum += values.size();
            }
        }
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n³) expected**, assuming that the hash codes spread well. The number of `add` calls is the sum of all lengths, n(n + 1)(n + 2)/6. For n = 1,000 that is 167 million, and the program took almost 4 seconds on my laptop. For n = 200,000 it would be 1.3 · 10^15.

In the worst case, many values fall into the same bucket of the hash table. Today's Java turns a crowded bucket into a balanced tree, so an operation costs about O(log n) then. That is how the implementation works, not a promise of `HashSet`.

#### Space complexity

**O(n)** for the largest set.

#### The bridge to the next approach

> "The set for a..b + 1 is the set for a..b with one more value. I throw it away and build it again. So I keep it."

### Approach 2: One growing set per start (too slow)

#### What I say out loud

> "I fix the start and move the end to the right. The set gets one new value per step, and after each step I add its size."

#### Intuition

One row of the table from section 3 is made by one set that grows. Each cell costs one `add` now, not a whole loop.

#### Algorithm

1. For each start a: make an empty set.
2. For b = a, …, n: add x_b to the set, and add the size of the set to the sum.
3. Print the sum.

#### Why it is correct

When the size is read for the end b, the set holds exactly the values of x_a, …, x_b. So each subarray adds its number of distinct values.

#### Dry run

Example 2, `4 7 4 4 9 7`.

| a | Sizes for b = a, …, 6 | Added | Sum |
|---|---|---|---|
| 1 | 1, 2, 2, 2, 3, 3 | 13 | 13 |
| 2 | 1, 2, 2, 3, 3 | 11 | 24 |
| 3 | 1, 1, 2, 3 | 7 | 31 |
| 4 | 1, 2, 3 | 6 | 37 |
| 5 | 1, 2 | 3 | 40 |
| 6 | 1 | 1 | 41 |

It prints 41.

#### Java code

```java title="Approach 2: one growing set per start (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        System.out.println(growAll(x));
    }

    /** For each start a, one set grows to the right. */
    static long growAll(int[] x) {
        long sum = 0;
        for (int a = 0; a < x.length; a++) {
            Set<Integer> values = new HashSet<>();          // the values of x[a..b]
            for (int b = a; b < x.length; b++) {
                values.add(x[b]);
                sum += values.size();
            }
        }
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²) expected**, with the same remark about hashing. There are n(n + 1)/2 steps. For n = 10,000 that is 50 million, and the program took between 1.2 and 2.3 seconds on my laptop. For n = 200,000 it is 400 times as much.

#### Space complexity

**O(n)** for the set.

#### The bridge to the next approach

> "Now each subarray costs one step, but there are 2 · 10^10 of them. No program that visits each subarray can be fast enough. So I look at the sum from the other side. In the table, each cell is made of ones: one for each value in the subarray. I can collect these ones by value: how many subarrays contain the value 4? How many contain 7? That's a sum with only as many parts as there are different values."

### Approach 3: Count the subarrays for each value, with sorting

#### What I say out loud

> "The answer is the sum over all values v of the number of subarrays that contain v. 'Contain at least one copy' is awkward to count. The opposite is easy: a subarray without v lies completely in a gap between two copies of v. So I subtract those from all subarrays. To get the places of each value together, I sort pairs of value and place."

#### Intuition

**Turn the sum round.** Every subarray adds 1 for each value that it contains. So every value gets 1 from each subarray that contains it. Both ways count the same pairs (subarray, value). This is called the **contribution technique**: ask how much one thing contributes to the total.

**Count the opposite.** Look at the value 4 in Example 2. It is at the places 1, 3 and 4.

```text
place       1   2   3   4   5   6
x           4   7   4   4   9   7
            ^       ^   ^
gaps          [2]         [5   6]

subarrays without a 4:   in the gap 2       1        2..2
                         in the gap 5..6    3        5..5, 6..6, 5..6
all subarrays: 6 * 7 / 2 = 21      with a 4:  21 - 1 - 3 = 17
```

A gap of length g contains g(g + 1)/2 subarrays: there are g subarrays of length 1, g − 1 of length 2, and so on.

#### Algorithm

1. Make one number for each element: value · 2^18 + place. Places are below 2^18 = 262,144, so the place fits into the last 18 bits.
2. Sort these numbers. Equal values now stand together, ordered by place.
3. For each value: add up g(g + 1)/2 over the gaps before the first copy, between copies, and after the last copy.
4. Add n(n + 1)/2 minus this number to the answer.

#### Why it is correct

**The sum may be turned round,** since both ways add 1 for each pair of a subarray and a value in it.

**The gaps are right.** A subarray without v contains none of v's places. It is contiguous, so it can't jump over one of them. So it lies in exactly one gap. And every subarray inside a gap has no v.

#### Dry run

Example 2. All subarrays: 21.

| Value | Places | Gaps | Without the value | With it | Sum |
|---|---|---|---|---|---|
| 4 | 1, 3, 4 | 0, 1, 0, 2 | 0 + 1 + 0 + 3 = 4 | 17 | 17 |
| 7 | 2, 6 | 1, 3, 0 | 1 + 6 + 0 = 7 | 14 | 31 |
| 9 | 5 | 4, 1 | 10 + 1 = 11 | 10 | 41 |

It prints 41.

#### Java code

```java title="Approach 3: gaps between equal values, with sorting"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int SHIFT = 18;                            // places are below 2^18 = 262,144

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        long[] keys = new long[n];                          // value and place in one number
        for (int place = 1; place <= n; place++) keys[place - 1] = ((long) read(in) << SHIFT) | place;
        Arrays.sort(keys);                                  // by value, equal values by place

        long sum = 0;
        int i = 0;
        while (i < n) {
            long value = keys[i] >> SHIFT;
            long without = 0;                               // subarrays that do not contain this value
            int last = 0;                                   // its previous place
            while (i < n && keys[i] >> SHIFT == value) {
                int place = (int) (keys[i] & ((1 << SHIFT) - 1));
                without += subarrays(place - last - 1);     // the gap between two copies
                last = place;
                i++;
            }
            without += subarrays(n - last);                 // the gap after the last copy
            sum += subarrays(n) - without;
        }
        System.out.println(sum);
    }

    /** The number of subarrays of an array with this length. */
    static long subarrays(long length) {
        return length * (length + 1) / 2;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`<< SHIFT` moves the value 18 bits to the left, so it multiplies by 2^18. The largest key is about 10^9 · 2^18 ≈ 2.6 · 10^14, which fits into a `long`. `>> SHIFT` gives the value back, and `&` with 18 ones gives the place.

#### Time complexity

**O(n log n)** for the sort of n `long` values. The loop after it touches each key once. For n = 200,000 random values the program took 0.20 to 0.26 seconds on my laptop. There is no hashing, so no unlucky input can spoil it that way.

#### Space complexity

**O(n)** for the keys.

#### The bridge to the next approach

> "Sorting is needed only to bring equal values together. And for each value I add up and subtract. Can I count 'contains v' directly, while I read the array? The danger is double counting: the subarray 1..4 contains 4 three times. I need one copy per subarray that speaks for it. If I take the first copy inside the subarray, I need to know only where the previous copy is."

### Approach 4: Let the first copy count (recommended)

#### What I say out loud

> "For each subarray and each value in it, I count the value at its first copy in the subarray. Place i is the first copy exactly if the previous copy is outside. So the start lies between the previous copy and i, and the end can be anything from i on. That's (i − p) times (n − i + 1) subarrays. A hash map gives me p."

#### Intuition

Take the 4 at place 3 in Example 2. The previous 4 is at place p = 1.

```text
place       1   2   3   4   5   6
x           4   7   4   4   9   7
            p       i

starts          2   3                    i - p     = 2
ends                3   4   5   6        n - i + 1 = 4

2 * 4 = 8 subarrays have their first 4 at place 3
```

If the subarray started at place 1, the 4 at place 1 would be the first copy. The later copy at place 4 doesn't matter: it may be inside or not, it is not the first one.

Every start can be combined with every end, so the numbers are multiplied.

Here is how all parts make up the answer. Compare the middle row with the table of Approach 3.

```mermaid title="Example 2: the sum, by value and by place of the first copy"
flowchart TD
    S["sum 41"] --> A["value 4: 17"]
    S --> B["value 7: 14"]
    S --> C["value 9: 10"]
    A --> A1["place 1: 1 · 6 = 6"]
    A --> A3["place 3: 2 · 4 = 8"]
    A --> A4["place 4: 1 · 3 = 3"]
    B --> B2["place 2: 2 · 5 = 10"]
    B --> B6["place 6: 4 · 1 = 4"]
    C --> C5["place 5: 5 · 2 = 10"]
```

The boxes at the bottom need only the place and the previous copy. So I can add them in the order of the array, and I don't have to group by value at all.

#### Algorithm

1. Make an empty map `last` from a value to the place where it was seen last.
2. For i = 1 to n: read x. Let p be `last` of x, or 0 if x is new. Store i for x.
3. Add (i − p) · (n − i + 1) to the sum.
4. Print the sum.

#### Why it is correct

**Every pair is counted once.** Take a subarray a..b and a value v in it. Among the copies of v in a..b, exactly one is the first. The pair is counted at this place and at no other.

**The number per place is right.** Place i is the first copy of its value in a..b exactly if a ≤ i ≤ b, and no copy lies in a..i − 1. The nearest copy to the left is at p. So the condition is a > p. That leaves i − p starts, from p + 1 to i, and n − i + 1 ends, from i to n. If there is no earlier copy, p = 0 allows all starts from 1 to i.

**The map is right.** It is updated at each place. So when I ask for x, it holds the nearest earlier place of x.

**The 30-second version to say to the interviewer:**

> "I swap the order of the sum. Each value in a subarray is counted at its first copy inside that subarray. For place i with the previous equal value at p, the start can be p + 1 to i and the end i to n. That's (i − p) times (n − i + 1) subarrays. One pass with a hash map from value to last place gives p. The sum can reach 1.3 · 10^15, so I use long."

#### Dry run

Example 2, n = 6.

| i | x | p | Starts i − p | Ends n − i + 1 | Added | Sum |
|---|---|---|---|---|---|---|
| 1 | 4 | 0 | 1 | 6 | 6 | 6 |
| 2 | 7 | 0 | 2 | 5 | 10 | 16 |
| 3 | 4 | 1 | 2 | 4 | 8 | 24 |
| 4 | 4 | 3 | 1 | 3 | 3 | 27 |
| 5 | 9 | 0 | 5 | 2 | 10 | 37 |
| 6 | 7 | 2 | 4 | 1 | 4 | 41 |

Example 1, `1 2 3 1 1`, n = 5:

| i | x | p | Starts i − p | Ends n − i + 1 | Added | Sum |
|---|---|---|---|---|---|---|
| 1 | 1 | 0 | 1 | 5 | 5 | 5 |
| 2 | 2 | 0 | 2 | 4 | 8 | 13 |
| 3 | 3 | 0 | 3 | 3 | 9 | 22 |
| 4 | 1 | 1 | 3 | 2 | 6 | 28 |
| 5 | 1 | 4 | 1 | 1 | 1 | 29 |

The programs print 41 and 29.

#### Java code

```java title="Approach 4: let the first copy count (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Map<Integer, Integer> last = new HashMap<>(2 * n);  // value -> place where it was seen last
        long sum = 0;
        for (int i = 1; i <= n; i++) {
            Integer before = last.put(read(in), i);
            int p = before == null ? 0 : before;
            sum += (long) (i - p) * (n - i + 1);            // starts p + 1..i, ends i..n
        }
        System.out.println(sum);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`last.put(x, i)` stores the new place and returns the old one, or `null` if x was not in the map.

#### Time complexity

**O(n) expected**, assuming that the hash codes spread well. There is one map operation and one multiplication per element. For n = 200,000 random values it took about 0.14 seconds on my laptop, with the start of the JVM.

In the worst case, all values fall into a few buckets. With the balanced trees of today's `HashMap`, that is about O(n log n). This is a property of the implementation. If you want a guarantee, use Approach 3.

#### Space complexity

**O(d)**, where d is the number of different values, at most n. The program asks for the table size at the start, so it doesn't have to grow.

#### The bridge to the next approach

> "The formula uses n, so I must know the length before I start. If the values come as a stream, I can group the same table by its columns instead: for each end, one running number tells me the sum over all starts."

### Alternative: One running number per right end

#### What I say out loud

> "Let endingHere be the sum of d(a, i) over all starts a, for the current end i. When I move the end to i, the new value is new for the starts after its previous copy, so for i − p starts. So endingHere grows by i − p. The answer is the sum of all endingHere."

#### Intuition

This is the table from section 3, read column by column. Here is Example 1:

```text
end b            1   2   3   4   5
start 1          1   2   3   3   3
start 2              1   2   3   3
start 3                  1   2   2
start 4                      1   1
start 5                          1
column sum       1   3   6   9  10
grows by         1   2   3   3   1          = i - p
```

From column 3 to column 4, the new value is a 1. The start 1 has a 1 already. The starts 2, 3 and 4 don't, so exactly three rows grow by one (row 4 is new, it grows from nothing to 1).

This version is useful if n is unknown, or if the answer is asked after each new value.

#### Algorithm

1. `endingHere = 0`, `sum = 0`, `last` empty.
2. For each i: let p be the previous place of x, or 0. Set `endingHere += i - p`, and then `sum += endingHere`.
3. Print `sum`.

#### Why it is correct

**Invariant:** after step i, `endingHere` = d(1, i) + … + d(i, i). A start a ≤ p has x in a..i − 1 already, so d(a, i) = d(a, i − 1). A start a > p doesn't, so its count grows by one. There are i − p of them, including the new start i, which had 0 before. The sum of the columns is the sum of the table.

#### Dry run

Example 2.

| i | x | p | `endingHere` | `sum` |
|---|---|---|---|---|
| 1 | 4 | 0 | 1 | 1 |
| 2 | 7 | 0 | 3 | 4 |
| 3 | 4 | 1 | 5 | 9 |
| 4 | 4 | 3 | 6 | 15 |
| 5 | 9 | 0 | 11 | 26 |
| 6 | 7 | 2 | 15 | 41 |

#### Java code

```java title="Alternative: one running number per right end"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Map<Integer, Integer> last = new HashMap<>(2 * n);  // value -> place where it was seen last
        long sum = 0;
        long endingHere = 0;                                // d(1, i) + d(2, i) + ... + d(i, i)
        for (int i = 1; i <= n; i++) {
            Integer before = last.put(read(in), i);
            endingHere += i - (before == null ? 0 : before);
            sum += endingHere;
        }
        System.out.println(sum);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n) expected**, as in Approach 4, with an addition instead of the multiplication.

#### Space complexity

**O(d)** for the map with d different values.

## 5. Comparison table

n is the length of the array and d the number of different values. "Expected" assumes that hash codes spread well. The worst case uses the tree buckets of today's Java `HashMap`, which is an implementation detail.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. New set per subarray | O(n³) | O(n³ log n) | O(n) |
| 2. Growing set per start | O(n²) | O(n² log n) | O(n) |
| 3. Gaps, with sorting | O(n log n) | O(n log n) | O(n) |
| 4. First copy counts | O(n) | O(n log n) | O(d) |
| Alternative: running number per end | O(n) | O(n log n) | O(d) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. New set per subarray | It is the definition | 1.3 · 10^15 steps | To test other programs, up to n of about 100 |
| 2. Growing set per start | Short, still easy to trust | 2 · 10^10 steps | For n up to a few thousand |
| 3. Gaps, with sorting | No hashing, reliable time | More code, packed keys | If you distrust hash maps |
| 4. First copy counts | One line of arithmetic per element | Needs a clear rule against double counting | The answer in an interview |
| Alternative: running number per end | Works on a stream, no multiplication | The meaning of the number must be explained | If n is unknown, or all partial answers are asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The rule "count a value at its first copy" can be explained with one drawing, and it works for many similar problems. The alternative is equally good. Choose the one that you can explain better.

**Is it optimal?** Changing one value can change the answer. So in the worst case a correct program has to read essentially all n values, and O(n) is the best possible order.

**When another one is better in practice:** if someone may choose the input to hurt hash maps, use Approach 3 or replace the map by ranks after sorting.

**Where to stop:** after one linear solution. Mention the other grouping in a sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "I count places from 1. Then 0 can mean 'no earlier copy', and the formula i − p needs no special case."

> "`put` returns the old place, so I need only one map operation per element."

> "I cast to `long` before the multiplication. In the middle of a long array, the product can be 10^10, which is too large for `int`."

> "The number of ends is n − i + 1, because i itself is a possible end."

### Testing out loud

**A normal case, Example 1:** the additions are 5, 8, 9, 6, 1. It prints `29`. Correct.

**One value, `8`:** 1 · 1 = 1. It prints `1`. Correct.

**All equal, `5 5 5 5`:** p is always i − 1, so there is one start each time. The additions are 4, 3, 2, 1. It prints `10`. Correct: 10 subarrays with one value each.

**All different, `1 2 3 4`:** p is always 0. The additions are 1 · 4, 2 · 3, 3 · 2, 4 · 1. It prints `20`. Correct: 4 · 5 · 6 / 6 = 20.

**A copy far away, `6 2 6`:** the additions are 3, 4, and (3 − 1) · 1 = 2. It prints `9`. Correct: the whole array counts 2, not 3.

**Large values, `1000000000 1`:** the additions are 2 and 2. It prints `4`. Correct.

**The largest answer:** the values 1 to 200,000 give `1333353333400000`, equal to n(n + 1)(n + 2)/6. With 200,000 equal values it prints `20000100000`.

**Official tests:** the site stores two CSES tests for this problem, with n = 5 and n = 100. All programs on this page pass them. I also compared them with a separate slow count on random arrays, and the fast ones with n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Table of Example 1, largest answer, `long` |
| Slow ways | 5 min | New set, growing set, 2 · 10^10 subarrays |
| Turn the sum round | 9 min | One value, double counting, first copy |
| Code | 5 min | One loop with a map |
| Test | 5 min | All equal, all different, `6 2 6` |
| Challenges and follow-ups | 15 min | Other sums over subarrays, streams |
| Reserve | 3 min | |

**Where the time should go:** into the sentence "place i is the first copy in how many subarrays?". The code is one line after that.

**If you get stuck:**

1. Fill the table for a small example, and look at one value only. Mark the cells that contain it.
2. If you can't avoid double counting, count the subarrays without the value. The gaps are easy.
3. If the turned sum doesn't come to you, look at two neighbouring columns of the table and ask where they differ. That leads to the alternative.

## 9. Interviewer challenges

### About the idea

#### Could you use the last copy instead of the first one?

**What they are testing:** whether the rule is understood or remembered.

**How to reason:** the rule must choose exactly one copy per subarray. Any clear choice works.

**What I say:** "Yes. Place i is the last copy in a..b if the next equal value is after b. With the next copy at place q, or n + 1 if there is none, that gives i starts and q − i ends. I prefer the first copy, because the previous place is known while I read from left to right."

**Nuance:** what doesn't work is to use both conditions, "no copy before and no copy after". That counts only values that are there exactly once in the subarray.

#### Why are you allowed to multiply starts and ends?

**What they are testing:** whether you check that two choices are independent.

**How to reason:** does the choice of the end restrict the choice of the start?

**What I say:** "The condition on the start is p < a ≤ i. The condition on the end is i ≤ b ≤ n. Neither of them mentions the other. So each of the i − p starts can go with each of the n − i + 1 ends, and every pair is a subarray with a ≤ b."

**Nuance:** if there was a condition on the length, such as b − a + 1 ≤ k, the two choices would depend on each other, and the product would be wrong.

### About the code

#### Where exactly would an int overflow?

**What they are testing:** whether "use long" is a reflex or a calculation.

**How to reason:** look at the product and at the sum separately.

**What I say:** "The sum is the first to overflow. For different values it is n(n + 1)(n + 2)/6, which passes 2^31 − 1 at n = 2,344. The single product is at most about n²/4. That is too large from n = 92,681 on. So the sum must be `long`, and one factor must be cast before the multiplication."

**Nuance:** without the cast, a test with a few thousand elements still gives the right answer. For 1 to 200,000 the program prints 59801040855488 instead of 1333353333400000.

#### What if somebody chooses the values so that the hash map gets slow?

**What they are testing:** whether you know what "expected" means.

**How to reason:** separate the guarantee from the implementation.

**What I say:** "O(1) per operation is an average, if the hash codes spread well. Today's Java turns a crowded bucket into a tree, so it doesn't become quadratic for `Integer` keys. If I need a guarantee that doesn't depend on this, I sort the values with their places. That's Approach 3."

**Nuance:** sorting an array of `long` has its own story. Java's documentation says that the algorithm gives O(n log n) on all inputs in recent versions. Older versions promised that only for many inputs.

## 10. Follow-up questions the interviewer might ask

**"The values arrive one by one, and I want the answer after each of them."**
Use the alternative. `sum` is the answer for the array so far. O(1) expected per value, O(d) space.

**"Count only values that appear exactly once in the subarray."**
Place i counts if the previous copy is before the start and the next copy q is after the end. So it adds (i − p) · (q − i). Two passes or one pass with delay: O(n) expected time, O(n) space.

**"Print the sum of the distinct values, not their number."**
Multiply the part of each place by x_i. The total can be about 1.3 · 10^15 · 10^9, too large for `long`. So ask for a modulus, or use `BigInteger`. O(n) expected steps, O(d) space.

**"Answer many questions: how many distinct values are in the range a..b?"**
Now each range is asked separately. Sort the questions by their right end, and keep a Fenwick tree with a mark at the last copy of each value. O((n + q) log n) time and O(n + q) space. See [[cses-distinct-values-queries|Distinct Values Queries]].

**"Only subarrays of the fixed length k."**
Slide a window and count how often each value is inside. Add up the number of distinct values of each window. O(n) expected time, O(k) space. See [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting every copy.** With i · (n − i + 1) for each place, all elements are counted, not distinct values. Example 1 gives 35 instead of 29 (verified).
- **Counting only new values.** If a repeated value adds nothing, Example 1 gives 22 (verified). A later copy is the first copy for all subarrays that start after the previous one.
- **Looking for a faster way to visit all subarrays.** There are 2 · 10^10 of them. The solution must handle groups.

### Implementation mistakes

> [!MISTAKE] Multiplying two int values
> `sum += (i - p) * (n - i + 1)` computes the product as `int`, even if `sum` is a `long`. For the values 1 to 200,000 it prints `59801040855488` instead of `1333353333400000` (verified). Small examples don't show it.

- **`int` for the sum.** For the values 1 to 3,000 it prints `209533704` instead of `4504501000` (verified).
- **Not updating the last place.** With `putIfAbsent` instead of `put`, Example 1 gives 32 (verified): the last 1 is compared with the first 1, not with its neighbour.
- **n − i ends.** Example 1 gives 19 (verified). A subarray may end at i.
- **Forgetting the gap after the last copy** in Approach 3. Example 1 gives 38 (verified).

## 12. Pattern recognition

**The pattern:** the contribution technique. A sum over all subarrays of a count is turned into a sum over elements: for how many subarrays does this element count?

**Signals in the problem statement:**

- "The sum over all subarrays" of something that counts elements.
- n is so large that visiting each subarray is impossible.
- One element changes only a clear group of subarrays: a range of starts and a range of ends.
- Repeated elements need a rule that chooses one of them.

**Related problems in this list:**

- [[cses-distinct-values-splits|Distinct Values Splits]]: also uses the last place of each value, for a table of counts.
- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: counts the subarrays without any repetition.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: counts the subarrays with at most k distinct values.
- [[cses-distinct-values-queries|Distinct Values Queries]]: the count for single ranges.
- [[cses-sum-of-divisors|Sum of Divisors]]: the same turned sum, with divisors instead of values.
- [[cses-xor-pyramid-peak|Xor Pyramid Peak]]: asks how often each input arrives in the result.

**Takeaway:** if you have to add something over all subarrays, fix one element and ask for how many subarrays it counts. If copies disturb you, let the first copy speak.

## 13. 60-second revision card

**Key insight:** count each value of a subarray at its first copy. Place i with the previous copy at p is the first copy in (i − p) · (n − i + 1) subarrays.

**Invariant:** before place i is read, `last` holds the nearest earlier place of every value.

**Complexity:** O(n) expected time, O(d) space for d different values.

**Code skeleton:**

```java title="Distinct Values Sum in one pass"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Map<Integer, Integer> last = new HashMap<>(2 * n);
        long sum = 0;
        for (int i = 1; i <= n; i++) {
            Integer p = last.put(read(in), i);
            sum += (long) (i - (p == null ? 0 : p)) * (n - i + 1);
        }
        System.out.println(sum);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Cast to `long` before multiplying.
- p = 0 for a new value, with places from 1.
- n − i + 1 ends, not n − i.
- Always store the newest place.

**What to say in one breath:** "I swap the sums: instead of the values in each subarray, I count the subarrays for each value. To avoid counting twice, a value counts at its first copy. For place i and the previous copy p, there are i − p starts and n − i + 1 ends. One pass with a map from value to last place, and a long for the sum."
