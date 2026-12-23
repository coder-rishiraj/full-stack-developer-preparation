---
problemId: cses-same-sum-subsets
title: Same Sum Subsets
source: cses
sourceUrl: https://cses.fi/problemset/task/3425
difficulty: hard
patterns: [additional, meet-in-the-middle, binary-search, two-pointers, pigeonhole, subset-sum]
relatedLessons: [a9-subsets, a3-binary-search-on-answer, a2-two-pointers, a2-hashing, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

You are given a set of n positive integers. Choose two subsets that have no element in common and that have the same sum. Print the size and the elements of the first subset, then the size and the elements of the second one. Any valid pair is accepted. If there is no such pair, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `6` and the set `1 2 3 5 7 8`
- Output: `2`, then `2 3`, then `1`, then `5`
- Why: 2 + 3 = 5. Other answers are right as well, for instance {1, 2} and {3}.

**Example 2** (an extra example)

- Input: `4` and the set `1 2 4 7`
- Output: `1`, then `7`, then `3`, then `1 2 4`
- Why: 1 + 2 + 4 = 7. Apart from the order of the two subsets, this is the only answer.

**What the problem statement guarantees**

- 3 ≤ n ≤ 40.
- The numbers are positive, and the sum of all of them is at most 2^n − 2.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a very hard problem, one of the least solved in its section. Give yourself time for the strange limit in the statement.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. Find three different answers for Example 1.
3. Write a slow program that works for n up to about 15.
4. Look at the limit "the sum is at most 2^n − 2". Why such a number? How many subsets are there, and how many different sums can they have?
5. Try to find four positive numbers with a sum of at most 14 that have no answer. What do you notice?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Count the non-empty subsets. Then count the possible values of their sums. Which number is larger? What does that say about `IMPOSSIBLE`?

> [!HINT] Hint 2: the kind of tool you need
> There are more subsets than sums. So look at a range of sums, and cut it in the middle. If a range holds more subsets than it has values, one of its halves does, too. To count the subsets with a sum up to some limit, split the elements into two halves of 20.

> [!HINT] Hint 3: almost the whole plan
> Make a sorted list of all subset sums for each half of the elements. With two pointers, count the pairs whose sum is at most m. Do a binary search over the range of sums, and always keep a part with more subsets than values. When one value is left, at least two subsets have this sum. Find them with the two lists, and remove the elements that they share.

**Check yourself before revealing the walkthrough**

- [ ] For `1 2 3 5 7 8` my two subsets have the same sum and no common element
- [ ] For `1 2 4 7` I find 7 and 1 2 4
- [ ] I can explain why `IMPOSSIBLE` is never the answer within these limits
- [ ] n = 40 with the numbers 1, 2, 4, …, 2^38 and 2^39 − 1 finishes within a second
- [ ] I can say what to do if the two subsets share an element

## 3. Interview script: understand the problem (≈5 min)

**Me:** I need two subsets without a common element, with equal sums. Do they have to use all the elements?

**Interviewer:** No. Elements may stay unused.

**Me:** May a subset be empty? Two empty subsets have the same sum.

**Interviewer:** That's not what I want. Both should have elements.

**Me:** With positive numbers, one empty subset would force the other to be empty as well. So both have at least one element. If there are several answers, may I print any?

**Interviewer:** Any.

**Me:** Good. n is at most 40, and the sum is at most 2^n − 2. That is a strange limit. It depends on n. Let me see what it means for n = 4. The sum is at most 14. And there are 2^4 − 1 = 15 non-empty subsets.

```text
non-empty subsets of 4 elements:   15
possible sums:                     1, 2, 3, ..., 14     only 14 values
```

**Me:** 15 subsets, and only 14 values. So two different subsets must have the same sum! That's the **pigeonhole principle**: 15 pigeons in 14 holes, at least one hole has two.

**Interviewer:** But they may share elements.

**Me:** Then I remove the shared ones from both. Both sums go down by the same amount, so they stay equal. For {3, 8} and {1, 2, 8} I remove the 8 and get {3} and {1, 2}. Neither can become empty: then the other one would have the sum 0, but it would still contain a positive number, because the two were different.

**Interviewer:** So what about `IMPOSSIBLE`?

**Me:** It never happens for a legal input. An answer always exists. The question is only how to find it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 3 ≤ n ≤ 40 | 2^40 ≈ 1.1 · 10^12 subsets are too many. 2^20 ≈ 10^6 are few. That points to halves of 20 elements. |
| The sum of all elements is at most 2^n − 2 | There are more non-empty subsets than sums, so an answer exists. The sum can reach about 1.1 · 10^12, which needs a `long`. |
| All elements are positive | Equal sums can't come from an empty subset, and removing common elements leaves something on both sides. |
| Any valid solution is accepted | I may take the first one that I find. |
| Time limit 1 s, memory 512 MB | About 10^8 simple steps, as a rough guide. A few arrays with 10^6 numbers are fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Not all elements must be used | Each element has three possible places: first subset, second subset, or neither. |
| Both subsets are non-empty | I must not report two empty subsets. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The statement says "set", so all numbers are different | My solutions don't need it. They work with positions, so two equal numbers would be an answer: {2} and {2}. |
| The elements inside a subset may be printed in any order | The statement accepts any valid solution. I print them in input order. |

### Edge cases I will keep in mind

- The smallest legal input: `1 2 3`. With n = 3 and different numbers, it is the only one, up to the order.
- Two equal numbers, if they were allowed: `2 2 1`.
- Only one pair exists: `1 2 4 7`.
- The two subsets that are found share an element: `1 2 3 8`.
- The largest case with one pair only: 1, 2, 4, …, 2^38 and 2^39 − 1.

## 4. Think out loud: from first idea to best solution

> "The direct idea has three choices per element: 3^n. Counting tells me more: there are more subsets than sums, so I can go through the subsets, remember their sums, and stop at the first repetition. That is 2^n in the worst case. The usual trick for n = 40 is to split into halves. With three choices per element, a half has 3^20 cases, still too many. I haven't used the counting argument inside the search yet. A crowded range of sums has a crowded half. That's a binary search, and it needs only counting, which works with 2^20 sums per half."

A subset is written as a **bit mask** here: bit i of a `long` is 1 if element i is in the subset. See [[a13-bitmasking|the lesson on bit masks]]. For the elements 1 2 4 7, the mask `0111` stands for {1, 2, 4}, since bit 0 is on the right.

### Approach 1: Three choices for each element (too slow)

#### What I say out loud

> "Each element goes to the first subset, to the second one, or to neither. I carry the difference of the two sums. When all elements are placed and the difference is 0, and something was chosen, I have an answer."

#### Intuition

For the sums to be equal, only their difference matters. Putting 3 into the first subset adds 3 to it, putting 3 into the second subtracts 3.

```mermaid title="The first two decisions for the elements 1, 2, 3 (box: difference)"
flowchart TD
    A["0"] -->|"1 in neither"| B["0"]
    A -->|"1 in the first"| C["1"]
    A -->|"1 in the second"| D["-1"]
    B -->|"2: neither, first, second"| E["0, 2, -2"]
    C -->|"2: neither, first, second"| F["1, 3, -1"]
    D -->|"2: neither, first, second"| G["-1, 1, -3"]
    F --> H["difference 3, then 3 in the second: 0, found"]
    G --> I["difference -3, then 3 in the first: 0, the same pair swapped"]
```

Notice that every answer appears twice, with the two subsets swapped. The code stops at the first one.

#### Algorithm

1. `split(i, difference, first, second)`: the elements 0 to i − 1 are placed, and `first` and `second` are the masks.
2. If all are placed: if `difference` is 0 and `first` is not empty, print both and return true. Otherwise return false.
3. Try element i in neither subset, in the first, in the second. Stop as soon as one call returns true.
4. If nothing was found, print `IMPOSSIBLE`.

#### Why it is correct

- **No common element:** each element gets one place.
- **Nothing is missed:** any two disjoint subsets are one list of n decisions, and all lists are tried.
- **Not empty:** the difference is 0 and the first subset has a positive sum. So the second one has a positive sum, too.

#### Dry run

`1 2 3`. The complete placements, in the order of the calls:

| Placement | First | Second | Difference | Found? |
|---|---|---|---|---|
| 1 | {} | {} | 0 | no, empty |
| 2, 3 | {3}, {} | {}, {3} | 3, −3 | no |
| 4, 5, 6 | {2}, {2, 3}, {2} | {}, {}, {3} | 2, 5, −1 | no |
| 7, 8, 9 | {}, {3}, {} | {2}, {2}, {2, 3} | −2, 1, −5 | no |
| 10, 11, 12 | {1}, {1, 3}, {1} | {}, {}, {3} | 1, 4, −2 | no |
| 13, 14 | {1, 2}, {1, 2, 3} | {}, {} | 3, 6 | no |
| 15 | {1, 2} | {3} | 0 | **yes** |

There were 23 calls. It prints `2`, `1 2`, `1`, `3`.

#### Java code

```java title="Approach 1: three choices for each element (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static long[] x;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        x = new long[n];
        StringTokenizer st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(st.nextToken());
        if (!split(0, 0, 0, 0)) System.out.println("IMPOSSIBLE");
    }

    /** Elements 0..i-1 are placed. difference = sum of the first subset - sum of the second one. */
    static boolean split(int i, long difference, long first, long second) {
        if (i == x.length) {
            if (difference != 0 || first == 0) return false;
            print(x, first);
            print(x, second);
            return true;
        }
        return split(i + 1, difference, first, second)                          // in neither
            || split(i + 1, difference + x[i], first | 1L << i, second)         // in the first
            || split(i + 1, difference - x[i], first, second | 1L << i);        // in the second
    }

    /** Prints the size and the elements of the subset. Bit i of the mask stands for x[i]. */
    static void print(long[] x, long mask) {
        StringBuilder out = new StringBuilder().append(Long.bitCount(mask)).append('\n');
        for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) out.append(x[i]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(3^n)** in the worst case. For the numbers 1, 2, 4, …, with the last one smaller by 1, I counted 44,293 calls for n = 10, 1,195,750 for n = 13 and 3,587,235 for n = 14. Each further element makes it three times slower. 3^40 is about 1.2 · 10^19.

#### Space complexity

**O(n)** for the call stack.

#### The bridge to the next approach

> "I look at pairs of subsets directly, and most pairs are useless. But the counting argument is about single subsets: 2^n − 1 of them, and at most 2^n − 2 sums. So I go through single subsets and write down their sums. As soon as a sum comes up for the second time, I have two subsets with the same sum. The number of steps falls from 3^n to at most 2^n."

### Approach 2: Remember the sum of each subset (too slow)

#### What I say out loud

> "I go through all masks from 1 on, compute the sum, and store it in a hash map together with the mask. If the sum is already there, I have two different subsets with the same sum. I remove the common elements and print them. The pigeonhole principle promises that this happens at the latest at the last mask."

#### Intuition

Each sum is a hole, each subset is a pigeon. For the elements 1 2 4 7 the total is 14:

```text
sum      1    2    3    4    5    6    7    8 ... 14
subset  {1}  {2} {1,2} {4} {1,4} {2,4} {1,2,4}
                                        {7}          <- second subset here
```

Notice that this input fills all holes from 1 to 7 once before the first repetition. That is why it is a hard case: there is only one repetition at all.

#### Algorithm

1. For each mask from 1 to 2^n − 1, add up the elements of the mask.
2. `putIfAbsent(sum, mask)` stores the mask if the sum is new, and returns the old mask otherwise.
3. If there is an old mask: `common = mask & other`. Print `mask` without `common`, and `other` without `common`.
4. If all masks have different sums, print `IMPOSSIBLE`.

#### Why it is correct

- **An answer is found for every legal input:** the 2^n − 1 non-empty masks have sums between 1 and 2^n − 2. Two of them must be equal.
- **Removing common elements** lowers both sums by the same amount. The rest is disjoint.
- **No side gets empty:** suppose `mask` had only common elements. Then `other` contains all of `mask` and at least one more element, since they are different. This element is positive, so the sums would not be equal.
- **`IMPOSSIBLE` is right for inputs outside the limits:** if two disjoint subsets with equal sums existed, both would be in the loop, and the second would find the first.

In this order of the masks, the two are in fact already disjoint. If they had a common element, both without it would be smaller masks with equal sums, and the loop would have stopped earlier. I keep the removal, because it costs nothing and doesn't depend on the order.

#### Dry run

`1 2 4 7`:

| `mask` | In binary | Subset | Sum | In the map? |
|---|---|---|---|---|
| 1 | 0001 | {1} | 1 | no, store |
| 2 | 0010 | {2} | 2 | no, store |
| 3 | 0011 | {1, 2} | 3 | no, store |
| 4 | 0100 | {4} | 4 | no, store |
| 5 | 0101 | {1, 4} | 5 | no, store |
| 6 | 0110 | {2, 4} | 6 | no, store |
| 7 | 0111 | {1, 2, 4} | 7 | no, store |
| 8 | 1000 | {7} | 7 | yes: mask 7 |

`common` = 1000 & 0111 = 0. It prints `1`, `7`, `3`, `1 2 4`.

#### Java code

```java title="Approach 2: remember the sum of each subset (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[] x = new long[n];
        StringTokenizer st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(st.nextToken());
        Map<Long, Long> seen = new HashMap<>();             // sum -> the first subset with this sum
        for (long mask = 1; mask < 1L << n; mask++) {
            long sum = 0;
            for (int i = 0; i < n; i++) if ((mask >> i & 1) == 1) sum += x[i];
            Long other = seen.putIfAbsent(sum, mask);
            if (other != null) {
                long common = mask & other;
                print(x, mask ^ common);                    // take the shared elements out of both
                print(x, other ^ common);
                return;
            }
        }
        System.out.println("IMPOSSIBLE");
    }

    /** Prints the size and the elements of the subset. Bit i of the mask stands for x[i]. */
    static void print(long[] x, long mask) {
        StringBuilder out = new StringBuilder().append(Long.bitCount(mask)).append('\n');
        for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) out.append(x[i]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(n · 2^n) expected** in the worst case, assuming the hash codes spread well: up to 2^n masks with a loop over n elements each. For the numbers 1, 2, 4, …, with the last one smaller by 1, the repetition comes at mask 2^(n−1), after half of all masks. That is mask 524,288 for n = 20. For n = 40 it would be about 5.5 · 10^11 masks.

#### Space complexity

**O(2^n)**: every sum so far is stored. For n = 40 that would be hundreds of billions of entries. The memory ends long before the time.

#### The bridge to the next approach

> "n = 40 asks for halves: two times 2^20 instead of 2^40. This is called [[cses-meet-in-the-middle|meet in the middle]]. But how do I split this question? In Approach 1, the difference of the whole is the difference of the left half plus the difference of the right half. It must be 0. So for each placement of the right half, I look up the opposite difference in a map of the left half."

### Approach 3: Meet in the middle with differences (too slow)

#### What I say out loud

> "I place the left half in all 3^(n/2) ways, and store for each difference one placement. Then I place the right half in all ways. If the right half has the difference d, I need a left part with −d. That replaces 3^40 by two times 3^20."

#### Intuition

```mermaid title="Two halves for 1 2 4 7"
flowchart LR
    A["1 2 4 7"] --> B["left: 1 2"]
    A --> C["right: 4 7"]
    B --> D["map: 0, 2, -2, 1, 3, -1, -3"]
    C --> E["tries 7, -7, 4, 11, -3"]
    D --> F["-3 needs 3: yes, {1, 2}"]
    E --> F
    F --> G["{1, 2, 4} and {7}"]
```

Notice that the map has seven differences for nine placements. The difference −1 comes from {} against {1}, and also from {1} against {2}. One of them is enough.

#### Algorithm

1. `collect` goes through the placements of the left half. If one has the difference 0 and is not empty, it is already an answer. Otherwise it stores difference → masks, if the difference is new.
2. `match` goes through the placements of the right half, except the empty one. It looks up the opposite difference.
3. If it is found, print the first masks of both halves together, then the second masks together.

#### Why it is correct

- **Valid:** left and right have different elements, and inside a half each element has one place. The total difference is d + (−d) = 0. The right half is not empty, so not everything is empty. As in Approach 1, both subsets then have a positive sum.
- **Nothing is missed:** take any answer. If it uses only elements of the left half, `collect` finds it. Otherwise its right part is tried, and the difference of its left part is in the map.
- **One placement per difference is enough**, because only the difference matters for the match.

It doesn't use the limit for the sum at all. So it can also answer `IMPOSSIBLE` for other inputs.

#### Dry run

`1 2 4 7`. The left half is 1 2:

| Placement of 1 and 2 | Difference | Map |
|---|---|---|
| {} and {} | 0 | store, not an answer |
| {2} and {}, {} and {2} | 2, −2 | store both |
| {1} and {}, {1, 2} and {} | 1, 3 | store both |
| {1} and {2} | −1 | store |
| {} and {1}, {2} and {1} | −1, 1 | both known |
| {} and {1, 2} | −3 | store |

The right half is 4 7:

| Placement of 4 and 7 | Difference | Needed on the left | Found? |
|---|---|---|---|
| {} and {} | 0 | | skipped, empty |
| {7} and {} | 7 | −7 | no |
| {} and {7} | −7 | 7 | no |
| {4} and {} | 4 | −4 | no |
| {4, 7} and {} | 11 | −11 | no |
| {4} and {7} | −3 | 3 | yes: {1, 2} and {} |

It prints `3`, `1 2 4`, `1`, `7`.

#### Java code

```java title="Approach 3: meet in the middle with differences (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static long[] x;
    static int half;
    static Map<Long, long[]> left;                          // difference -> {first, second}

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        x = new long[n];
        StringTokenizer st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(st.nextToken());
        half = n / 2;
        left = new HashMap<>();
        if (!collect(0, 0, 0, 0) && !match(half, 0, 0, 0)) System.out.println("IMPOSSIBLE");
    }

    /** All ways to place the left half. True if the left half alone already gives an answer. */
    static boolean collect(int i, long difference, long first, long second) {
        if (i == half) {
            if (difference == 0 && first != 0) return answer(first, second);
            left.putIfAbsent(difference, new long[] {first, second});
            return false;
        }
        return collect(i + 1, difference, first, second)
            || collect(i + 1, difference + x[i], first | 1L << i, second)
            || collect(i + 1, difference - x[i], first, second | 1L << i);
    }

    /** All ways to place the right half. Each one looks for a left part with the opposite difference. */
    static boolean match(int i, long difference, long first, long second) {
        if (i == x.length) {
            if (first == 0 && second == 0) return false;
            long[] other = left.get(-difference);
            return other != null && answer(first | other[0], second | other[1]);
        }
        return match(i + 1, difference, first, second)
            || match(i + 1, difference + x[i], first | 1L << i, second)
            || match(i + 1, difference - x[i], first, second | 1L << i);
    }

    static boolean answer(long first, long second) {
        print(x, first);
        print(x, second);
        return true;
    }

    /** Prints the size and the elements of the subset. Bit i of the mask stands for x[i]. */
    static void print(long[] x, long mask) {
        StringBuilder out = new StringBuilder().append(Long.bitCount(mask)).append('\n');
        for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) out.append(x[i]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(3^(n/2)) expected**, assuming the hash codes spread well. For n = 24 a half has 3^12 = 531,441 placements, and that is fast. For n = 40 it has 3^20 ≈ 3.5 · 10^9. That is about 35 seconds by the rough guide even without the cost of a hash map.

#### Space complexity

**O(3^(n/2))** for the map in the worst case. For the numbers 1, 2, 4, … many placements have the same difference: for n = 24 the map had 8,191 entries. For other numbers there can be up to 3^20 entries, which is too much for 512 MB.

#### The bridge to the next approach

> "With 3 choices the halves are too large, with 2 choices they'd be fine: 2^20 sums each. But then I look for two subsets with the same sum, and I don't know which sum. If I knew it, I'd be done quickly. So how can I find a sum that two subsets share? I know only that there are more subsets than sums. Take the lower half of all sums. Either more subsets fall into it than it has values. Then I continue there. Or not, and then the upper half must be too full. So I can halve the range, again and again. For that, I need only one number: how many subsets have a sum of at most m."

### Approach 4: Halve the range of sums (recommended)

#### What I say out loud

> "I keep a range of sums that holds more subsets than it has values. At the start that's 0 to the total: 2^n subsets with the empty one, and at most 2^n − 1 values. I count the subsets in the lower half of the range. If there are more than values, I go there. Otherwise the upper half must have too many. After at most 40 rounds, one single sum is left, and it holds at least two subsets. To count the subsets up to a limit, I use two sorted lists of 2^20 sums and two pointers."

#### Intuition

**Part 1: a crowded range has a crowded half.** Take `1 2 3 5 7 8`. The total is 26, so there are 27 possible sums, 0 to 26, and 64 subsets.

```mermaid title="Halving the range of sums for 1 2 3 5 7 8"
flowchart TD
    A["sums 0 to 26: 64 subsets, 27 values"] -->|"lower half: 34 subsets, 14 values"| B["0 to 13"]
    B -->|"lower half: 10 subsets, 7 values"| C["0 to 6"]
    C -->|"lower half: 5 subsets, 4 values"| D["0 to 3"]
    D -->|"lower half: 2 subsets, 2 values, not crowded"| E["2 to 3: 3 subsets, 2 values"]
    E -->|"lower half: 1 subset, 1 value, not crowded"| F["3: 2 subsets, 1 value"]
```

Notice the two last steps. The lower half has exactly as many subsets as values. This is not enough: they could all be different. Then the upper half has more than it should: 5 − 2 = 3 subsets for 2 values.

**Part 2: counting the subsets with a sum of at most m.** Split the elements into 1 2 3 and 5 7 8. Every subset is one part from the left list and one from the right list. For m = 6:

```text
left sums, sorted     0    1    2    3    3    4    5    6
right sums, sorted    0    5    7    8   12   13   15   20

left sum            0    1    2    3    3    4    5    6
right sums that fit 0,5  0,5  0    0    0    0    0    0
count               2    2    1    1    1    1    1    1     = 10
```

Notice that the number of fitting right sums never grows from left to right. So one pointer can walk down the right list, while the other walks up the left list. That is the [[a2-two-pointers|two pointers]] technique, with at most 2^20 + 2^20 moves for a count over 2^40 subsets.

**Part 3: the sorted lists.** With each new element, the list doubles: all sums without it, and all sums with it. Both parts are sorted already. So I merge them, as in [[a3-merge-sort|merge sort]], and never sort.

```text
sums of {1, 2}        0  1  2  3
with 3 added          3  4  5  6
merged                0  1  2  3  3  4  5  6
```

#### Algorithm

1. Build the sorted sums of the left n/2 elements and of the other elements. Keep the mask of each sum.
2. Set `low` = 0, `high` = the sum of all elements, `below` = 0. (`below` is the number of subsets with a sum smaller than `low`.)
3. While `low < high`: let `mid` be the middle, and count the subsets with a sum of at most `mid`. Take away `below`. If the result is larger than the number of values from `low` to `mid`, set `high = mid`. Otherwise set `low = mid + 1`, and `below` to the count.
4. Now `low` is a sum of at least two subsets. Find two pairs (left, right) with this sum by two pointers.
5. Remove the common elements, and print both subsets.

#### Why it is correct

**Invariant:** the number of subsets with a sum in `low..high` is larger than the number of values `high - low + 1`.

- **At the start:** all 2^n subsets have a sum from 0 to the total T. There are T + 1 values, and T + 1 ≤ 2^n − 1 < 2^n. This is the place where the limit of the statement is needed.
- **Lower half crowded:** then I go there, and the invariant is the condition of the `if`.
- **Lower half not crowded:** it has at most as many subsets as values. The whole range has more subsets than values. So the upper half must have more subsets than values.
- **At the end:** one value, and more than one subset with this sum.
- **Not the sum 0:** only the empty subset has it. So both subsets are not empty, and they are different. After removing the common elements, both still have at least one, as shown in Approach 2.
- **`twoSubsets` finds two:** every pair of places (left, right) stands for a different subset. The loop passes all pairs with the wanted sum: `j` stops at the largest right sum that fits, and `k` walks over equal values from there.

**The 20-second version to say to the interviewer:**

> "There are more subsets than possible sums, so some sum is used twice. I search for it by halving the range of sums. One half always has more subsets than values. To count subsets up to a limit, I split the elements into two halves, with a sorted list of about a million sums each, and use two pointers. After 40 rounds the sum is known. Then I take two subsets with this sum and remove what they share."

#### Dry run

Example 1, `1 2 3 5 7 8`. The left sums are 0 1 2 3 3 4 5 6 and the right sums are 0 5 7 8 12 13 15 20.

| `low..high` | `mid` | Up to `mid` | `below` | Subsets in the lower half | Values there | Decision |
|---|---|---|---|---|---|---|
| 0..26 | 13 | 34 | 0 | 34 | 14 | crowded, go down |
| 0..13 | 6 | 10 | 0 | 10 | 7 | crowded, go down |
| 0..6 | 3 | 5 | 0 | 5 | 4 | crowded, go down |
| 0..3 | 1 | 2 | 0 | 2 | 2 | not crowded, go up, `below` = 2 |
| 2..3 | 2 | 3 | 2 | 1 | 1 | not crowded, go up, `below` = 3 |
| 3..3 | | | | | | done, the sum is 3 |

Now two subsets with the sum 3. The left list has the sum 3 twice: {1, 2} and {3}. The right sum is 0 for both. The masks are 3 and 4, with nothing in common. It prints `2`, `1 2`, `1`, `3`. This is another answer than in the statement, and it is valid.

#### Java code

```java title="Approach 4: halve the range of sums (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        long[] x = new long[n];
        StringTokenizer st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(st.nextToken());
        int half = n / 2;
        Half left = new Half(x, 0, half), right = new Half(x, half, n);

        // More subsets than sums lie in low..high. below: subsets with a sum smaller than low.
        long low = 0, high = 0, below = 0;
        for (long v : x) high += v;
        while (low < high) {
            long mid = (low + high) / 2;
            long upToMid = countUpTo(left.sum, right.sum, mid);
            if (upToMid - below > mid - low + 1) {
                high = mid;                                 // the lower part is too crowded
            } else {
                low = mid + 1;                              // then the upper part must be
                below = upToMid;
            }
        }
        long[] two = twoSubsets(left, right, low);
        long common = two[0] & two[1];
        print(x, two[0] ^ common);
        print(x, two[1] ^ common);
    }

    /** All subset sums of x[from..to-1] in sorted order, each with its subset. */
    static class Half {
        long[] sum = {0};
        long[] mask = {0};

        Half(long[] x, int from, int to) {
            for (int i = from; i < to; i++) {               // merge "without x[i]" and "with x[i]"
                int size = sum.length;
                long[] newSum = new long[2 * size], newMask = new long[2 * size];
                for (int a = 0, b = 0; a + b < 2 * size; ) {
                    if (b == size || a < size && sum[a] <= sum[b] + x[i]) {
                        newSum[a + b] = sum[a];
                        newMask[a + b] = mask[a++];
                    } else {
                        newSum[a + b] = sum[b] + x[i];
                        newMask[a + b] = mask[b++] | 1L << i;
                    }
                }
                sum = newSum;
                mask = newMask;
            }
        }
    }

    /** How many subsets of all elements, the empty one included, have a sum of at most limit. */
    static long countUpTo(long[] left, long[] right, long limit) {
        long count = 0;
        int j = right.length - 1;
        for (long s : left) {
            while (j >= 0 && s + right[j] > limit) j--;     // s grows, so j only moves down
            count += j + 1;
        }
        return count;
    }

    /** Two different subsets with exactly this sum. The search above guarantees that they exist. */
    static long[] twoSubsets(Half left, Half right, long target) {
        long[] found = new long[2];
        int size = 0, j = right.sum.length - 1;
        for (int i = 0; i < left.sum.length; i++) {
            while (j >= 0 && left.sum[i] + right.sum[j] > target) j--;
            for (int k = j; k >= 0 && left.sum[i] + right.sum[k] == target; k--) {
                found[size++] = left.mask[i] | right.mask[k];
                if (size == 2) return found;
            }
        }
        throw new IllegalStateException("the sum of all elements is larger than 2^n - 2");
    }

    /** Prints the size and the elements of the subset. Bit i of the mask stands for x[i]. */
    static void print(long[] x, long mask) {
        StringBuilder out = new StringBuilder().append(Long.bitCount(mask)).append('\n');
        for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) out.append(x[i]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(n · 2^(n/2))**.

- The lists: 2 + 4 + … + 2^20 steps per half, about 4 · 10^6 in total.
- The search: the range has at most 2^n values, so there are at most n = 40 rounds. (I counted 40 for the largest case.) Each round moves two pointers over two lists of 2^20 numbers, at most 2^21 steps. Together at most about 8.4 · 10^7.
- The last step: one more walk.

That is a bit under the rough 10^8 steps per second, and the steps are additions and comparisons on neighbouring places in an array. Nothing here depends on chance or on hashing.

#### Space complexity

**O(2^(n/2))**: four arrays with 2^20 `long` values, 32 MB, and about 8 MB for the old lists while the last merge is running.

## 5. Comparison table

n = the number of elements. "Expected" means: assuming that the hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Three choices for each element | O(3^n) | O(3^n) | O(n) |
| 2. Remember the sum of each subset | O(n · 2^n) | more, if hash codes collide | O(2^n) |
| 3. Halves with differences | O(3^(n/2)) | more, if hash codes collide | O(3^(n/2)) |
| 4. Halve the range of sums | O(n · 2^(n/2)) | O(n · 2^(n/2)) | O(2^(n/2)), about 40 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Three choices | Shortest idea, little memory | Only for about 15 elements | To check others on small inputs |
| 2. Remember each sum | Uses the counting argument, short | Time and memory 2^n in the worst case | Up to about 20 elements, or if a repetition comes early |
| 3. Halves with differences | Works without the limit on the sum, can say `IMPOSSIBLE` | 3^20 is too much | Up to about 28 elements without any guarantee |
| 4. Halve the range of sums | Fast for every legal input, no hashing | Needs the guarantee, more code | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the pigeonhole argument, since everything rests on it. Then explain the halving with a small example, and only then the counting.

**If you don't find it:** Approach 2 with the proof that `IMPOSSIBLE` never happens is a good first result. Approach 3 shows that you know how to split. Say why 3^20 is too much.

**Is it optimal?** I don't know a proof. For n = 40 it is fast enough, and it doesn't rely on luck.

**When another one is better in practice:** Approach 3, if the sum may be larger than 2^n − 2. Then Approach 4 has no crowded range to begin with, and its result would mean nothing.

**Where to stop:** after Approach 4. Don't try to find a "nice" pair. Any pair is accepted.

## 7. Interview script: code it and test it

### What I say while coding

> "All sums are `long`. The total can be about 10^12."

> "`Half` builds the sorted sums with their masks. In the merge, `a` walks through the sums without the new element, and `b` through the sums with it. Both read the same old array."

> "`countUpTo` counts pairs. For each left sum, j + 1 right sums fit. j starts at the end and only goes down."

> "The empty subset is included in the count. So the range starts at 0, and the comparison is 'more subsets than values', with `mid - low + 1` values."

> "The comparison must be strict. Equal numbers don't prove a repetition."

> "At the end I need two different pairs. For one left sum there may be several equal right sums, so I walk down over the equal ones."

> "Then I remove the common elements with `&` and `^`."

### Testing out loud

**A normal case, Example 1:** five rounds, the sum 3, {1, 2} and {3}. Valid.

**The smallest input, `1 2 3`:** the total is 6, with 8 subsets for 7 values. Up to 3 there are 5 subsets for 4 values: go down to 0..3. Up to 1 there are 2 for 2: go up to 2..3. Up to 2 there are 3 − 2 = 1 for 1: go up to 3. The program prints `1`, `3`, `2`, `1 2`. Valid.

**Two equal numbers, `2 2 1`:** the total is 5. Up to 2 there are 4 subsets for 3 values: 0..2. Up to 1 there are 2 for 2: go up to 2. It prints `1`, `2`, `1`, `2`: the two 2s at different positions. Valid, if equal numbers were allowed.

**Only one pair, `1 2 4 7`:** the ranges are 0..14, 0..7 (9 subsets for 8 values), 4..7, 6..7 and 7. It prints `1`, `7`, `3`, `1 2 4`. Valid.

**A common element, `1 2 3 8`:** the search ends at the sum 11. The two subsets are {3, 8} and {1, 2, 8}. The 8 is removed from both. It prints `1`, `3`, `2`, `1 2`. Valid. Without the removal, the 8 would be used twice.

**The largest case with one pair, n = 40, 1, 2, 4, …, 2^38, 2^39 − 1:** the total is exactly 2^40 − 2. After 40 rounds, the sum is 549755813887. The answer is this number alone against the 39 others. Valid.

**Official tests:** Approach 4 gives valid answers for all 12 CSES tests stored with this site, ten of them with n = 40. The other approaches were run only on the two with n ≤ 6 and on small inputs of my own.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Disjoint, not empty, any answer; what 2^n − 2 means |
| Pigeonhole | 4 min | An answer exists; removing common elements |
| Simple ideas | 5 min | 3^n, then 2^n with a map |
| Halves | 4 min | Why 3^20 is too much and 2^20 is fine |
| Halving the range | 8 min | A crowded half always exists; a small example |
| Code | 11 min | Sorted lists, counting, search, two subsets |
| Test | 4 min | `1 2 3` and `1 2 4 7` |
| Challenges | 4 min | Random search, the strict comparison |

**Where the time should go:** into the sentence "one half always has more subsets than values". If you can say why, the rest is known technique.

**If you get stuck:**

1. Take the limit seriously. Try n = 3 and list all subsets and sums.
2. Suppose somebody tells you the sum. How would you find the two subsets? Then ask how to find the sum.
3. If the final step finds only one subset, print the range, the number of subsets and the number of values in every round. The first round without "more" shows the mistake.

## 9. Interviewer challenges

### About the idea

#### Why not pick random subsets and store their sums? By the birthday paradox, you should find a repetition quickly.

**What they are testing:** whether you can tell a typical case from the worst case.

**How to reason:** how many pairs of subsets have the same sum, in the worst case?

**What I say:** "For many inputs that works very well. With 40 random large numbers, I needed between 300,000 and 500,000 random subsets in three runs, and with 40 consecutive numbers fewer than 100. But the limit allows inputs with a single repetition, such as 1, 2, 4, up to 2^38, and 2^39 − 1. There, exactly one pair among 2^40 subsets has the same sum. I'd have to hit these two subsets by chance. In my runs, 3,000,000 random subsets gave nothing. So it's no solution for all legal inputs."

**Nuance:** the birthday paradox says that among about 2^20 random picks from 2^40 equally likely values, a repetition becomes likely. But here, picking the same subset twice is about as likely as a real repetition, and it doesn't help.

#### Your binary search has no sorted array and no yes/no order. Why is it allowed?

**What they are testing:** whether you know what binary search really needs.

**How to reason:** what must be true for the part that I keep?

**What I say:** "Binary search needs a rule that tells me a part that certainly contains an answer. Here the rule is: the part has more subsets than values. If the whole range has this property, at least one half has it, because the subsets and the values of both halves add up. I don't claim that the other half has no answer. It may have one. I need only one."

**Nuance:** the same idea finds a repeated number among 1 to n in an array with n + 1 numbers, by counting how many are at most mid. See [[nc-find-the-duplicate-number|Find the Duplicate Number]].

### About the details

#### What if the input breaks the limit, for example `1 2 4 8`?

**What they are testing:** whether you know what your program depends on.

**How to reason:** is the invariant true at the start?

**What I say:** "The total is 15, so there are 16 values for 16 subsets. The range isn't crowded, and all sums are different: the answer would be `IMPOSSIBLE`. My search would end somewhere, and the last step would find only one subset. In the code it throws an exception that names the reason. If such inputs were allowed, I'd need Approach 3 or another method."

**Nuance:** this example also shows that the limit 2^n − 2 is the best possible. With 2^n − 1, the powers of two have no answer.

#### Why is the comparison strict, and why do you include the empty subset?

**What they are testing:** care with an off-by-one.

**How to reason:** count subsets and values for a range without any repetition.

**What I say:** "A range of 4 values with 4 subsets can have one subset per value. So equality proves nothing. I need one more. If I count the empty subset, I must also count the value 0. That's why the range starts at 0, and both numbers fit together: 2^n subsets against at most 2^n − 1 values. If I changed the comparison to 'at least', the search would go to a half without a repetition. For Example 1 it then ends at a sum with one subset only."

**Nuance:** one can leave out the empty subset and start at 1. Then the count is lower by 1 for every limit, and the values are fewer by 1. Both versions are right, a mixture is not.

## 10. Follow-up questions the interviewer might ask

**"There is no limit on the sum. Say `IMPOSSIBLE` if needed."**
The counting argument is gone. Approach 3 works: O(3^(n/2)) expected time and space. For n = 40 it is too slow within a second, so I'd ask for a smaller n.

**"The numbers are small: n is up to 500, and each is at most 1000."**
As soon as 2^k − 1 is larger than the sum of the first k elements, those k elements are enough. The sum of k elements is at most 1000k, so 14 elements suffice: 2^14 − 1 = 16,383 against 14,000. Then use Approach 2 on 14 elements: at most 2^14 masks. Time and space are bounded by a constant.

**"Find the pair with the smallest sum."**
The halving goes to some crowded part, not to the first one. For the smallest sum, one could produce all subset sums in increasing order, with a heap over the two sorted lists, and stop at the first repetition. That takes O(2^n · n) time in the worst case with O(2^(n/2)) space. The first repetition is automatically disjoint, by the argument in Approach 2.

**"Both subsets together must use all elements."**
Then it is the partition problem: find a subset with half of the total. With two sorted lists and two pointers this takes O(2^(n/2)) time and space. There is no guarantee that it exists. For small sums, use a table as in [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]].

**"Find three disjoint subsets with the same sum."**
The counting argument gives three subsets with one sum only if there are more than twice as many subsets as values. And removing common elements doesn't work for three subsets as it does for two. So this needs another method, and I'd start with four choices per element: O(4^n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Not using the limit 2^n − 2.** It looks like a technical detail, and it is the key to the problem.
- **Trusting a random search.** It passes many tests and fails for inputs with a single pair.
- **Believing that the two subsets are disjoint.** For `1 2 3 8`, Approach 4 finds {3, 8} and {1, 2, 8}. Without the removal, it prints the 8 in both subsets (verified).
- **Accepting two empty subsets.** If Approach 3 doesn't skip the empty right half, `1 2 4 7` gives `0` and `0` (verified).

### Implementation mistakes

> [!MISTAKE] `>=` instead of `>` when comparing subsets with values
> The search then walks into a half where every sum is used once. For `1 2 3`, `1 2 4 7` and Example 1, the last step finds fewer than two subsets, and the program stops with an exception (verified).

- **Forgetting `below`.** If the subsets below `low` are counted again in every round, the lower half looks too crowded. For Example 1, the program ends at a wrong sum and stops with an exception (verified).
- **`1 << n` instead of `1L << n`.** For n = 40, Java shifts an `int` by 40 − 32 = 8 places and gets 256. Approach 2 then prints `IMPOSSIBLE` for the powers of two with the smaller last number (verified).
- **`int` for the counts.** There can be 2^40 subsets below a limit. With a cast to `int`, the largest case ends with an exception (verified).
- **Sorting the lists with 2^20 numbers again after each element.** A merge does the same with one pass.

## 12. Pattern recognition

**The pattern:** **pigeonhole principle with halving**. If there are more things than places, some part of the places is too full, and counting tells which one. The counting is done by [[a3-binary-search-on-answer|binary search over a value]] together with meet in the middle.

**Signals in the problem statement:**

- "Find any two … with the same …".
- A strange limit that depends on n and lies directly below a number of possibilities, here 2^n − 2.
- n = 40: two halves of 20.
- `IMPOSSIBLE` is mentioned, but none of your examples needs it.

**Related problems in this list:**

- [[cses-meet-in-the-middle|Meet in the Middle]]: counts the subsets with a given sum, with the same two lists.
- [[nc-find-the-duplicate-number|Find the Duplicate Number]]: more numbers than values, and the same halving.
- [[cses-apple-division|Apple Division]]: splits all elements into two groups with nearly equal sums.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: a small sum, solved with a table.
- [[cses-money-sums|Money Sums]]: which sums are possible, with a table.

**Takeaway:** when a limit looks strange, count. If there are more candidates than possible results, two of them agree, and you can find them by halving the results.

## 13. 60-second revision card

**Key insight:** 2^n subsets, at most 2^n − 1 sums. So two subsets share a sum, and a crowded range of sums always has a crowded half.

**Invariant:** the range `low..high` contains more subsets than values.

**Complexity:** O(n · 2^(n/2)) time, about 8.4 · 10^7 steps for n = 40. O(2^(n/2)) space.

**Code skeleton** (it sorts the lists instead of merging them, and scans for the two subsets):

```java title="Same Sum Subsets by halving the range"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 41 numbers to read
        long[] x = new long[in.nextInt()];
        for (int i = 0; i < x.length; i++) x[i] = in.nextLong();
        int half = x.length / 2;
        long[] left = sums(x, 0, half), right = sums(x, half, x.length);
        long[] a = left.clone(), b = right.clone();
        Arrays.sort(a);
        Arrays.sort(b);
        long low = 0, high = Arrays.stream(x).sum(), below = 0;
        while (low < high) {                                // more subsets than values in low..high
            long mid = (low + high) / 2, count = countUpTo(a, b, mid);
            if (count - below > mid - low + 1) {
                high = mid;
            } else {
                low = mid + 1;
                below = count;
            }
        }
        long first = 0;
        for (int i = 0; i < left.length; i++) {
            if (Arrays.binarySearch(b, low - left[i]) < 0) continue;
            for (int j = 0; j < right.length; j++) {
                if (left[i] + right[j] != low) continue;
                long mask = i | (long) j << half;
                if (first != 0) {
                    print(x, first & ~mask);                // without the common elements
                    print(x, mask & ~first);
                    return;
                }
                first = mask;
            }
        }
    }

    /** The sum of every subset of x[from..to-1], at the index of its mask. */
    static long[] sums(long[] x, int from, int to) {
        long[] sum = new long[1 << (to - from)];
        for (int m = 1; m < sum.length; m++) sum[m] = sum[m & (m - 1)] + x[from + Integer.numberOfTrailingZeros(m)];
        return sum;
    }

    static long countUpTo(long[] a, long[] b, long limit) {
        long count = 0;
        int j = b.length - 1;
        for (long s : a) {
            while (j >= 0 && s + b[j] > limit) j--;
            count += j + 1;
        }
        return count;
    }

    static void print(long[] x, long mask) {
        System.out.println(Long.bitCount(mask));
        for (int i = 0; i < x.length; i++) if ((mask >> i & 1) == 1) System.out.print(x[i] + " ");
        System.out.println();
    }
}
```

**Main traps:**

- An answer always exists within the limits.
- Strictly more subsets than values.
- Subtract the subsets below `low`.
- Remove the common elements at the end.
- `long` for sums, counts and masks.

**What to say in one breath:** "There are more subsets than sums, so two subsets have the same sum. I halve the range of sums and keep a half with more subsets than values. I count with two sorted lists of a million sums and two pointers. After 40 rounds one sum is left. I take two subsets with it and remove their common elements."
