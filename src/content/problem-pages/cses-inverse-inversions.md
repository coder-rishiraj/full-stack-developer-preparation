---
problemId: cses-inverse-inversions
title: Inverse Inversions
source: cses
sourceUrl: https://cses.fi/problemset/task/2214
difficulty: medium
patterns: [construction, constructive-algorithms, greedy, inversions, two-pointers]
relatedLessons: [a10-local-vs-global, a2-two-pointers, a9-permutations, a3-merge-sort, a1-arraylist, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A permutation of 1 to n is an order in which each of these numbers comes exactly once. An **inversion** is a pair of places where the larger number comes first. You get n and k. Print any permutation of 1 to n with exactly k inversions.

**Example 1** (the CSES example)

- Input: `5 4`
- Output: `5 1 2 3 4`
- Why: the 5 stands before four smaller numbers, and all other pairs are in the right order. The CSES page prints `1 5 2 4 3`, which is right too: the 5 before 2, 4, 3 and the 4 before 3.

**Example 2** (an extra example)

- Input: `5 6`
- Output: `5 1 4 2 3`
- Why: the 5 stands before four smaller numbers, and the 4 before two. Together that is 6.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- 0 ≤ k ≤ n(n − 1)/2.
- Any valid permutation is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Start with small numbers on paper.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. For n = 4, write a permutation for each k from 0 to 6.
3. Look at your answers. Which numbers cause the inversions?
4. Write a program that builds the answer, and test it with both examples.
5. Think about n = 10^6. How many steps may you spend on each number?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you place the numbers from left to right. How many inversions does a number cause with the numbers that come after it? What is the largest amount for the first place?

> [!HINT] Hint 2: the kind of tool you need
> Be greedy. The largest unused number at the front causes as many inversions as there are other unused numbers. The smallest unused number causes none. These two choices are enough.

> [!HINT] Hint 3: almost the whole plan
> Keep the unused numbers as a range from `low` to `high`. If k is at least `high - low`, print `high`, subtract `high - low` from k, and lower `high` by one. Otherwise print `low` and raise it by one. Stop when the range is empty.

**Check yourself before revealing the walkthrough**

- [ ] `5 4` and `5 6` give permutations with 4 and 6 inversions
- [ ] k = 0 gives the sorted order
- [ ] k = n(n − 1)/2 gives the falling order
- [ ] I use a type for k that can hold 499,999,500,000
- [ ] I can explain why k is exactly 0 at the end

## 3. Interview script: understand the problem (≈3 min)

**Me:** An inversion is any pair with the larger number first, not only neighbours?

**Interviewer:** Any pair.

**Me:** Then the largest possible number is n(n − 1)/2, when every pair is wrong. That's the falling order. And k never exceeds this?

**Interviewer:** It's guaranteed.

**Me:** So is there an answer for every k in between? I think so, but I'd like to see it. Let me list n = 4 by hand.

```text
k = 0     1 2 3 4
k = 1     1 2 4 3
k = 2     1 4 2 3
k = 3     4 1 2 3
k = 4     4 1 3 2
k = 5     4 2 3 1  or  4 3 1 2
k = 6     4 3 2 1
```

**Me:** From k = 0 to k = 3, the 4 moves to the left, one place at a time. Each step adds one inversion. When the 4 is at the front, the 3 starts to move.

**Interviewer:** That's a good observation.

**Me:** So the largest number can cause at most 3 inversions here. In general, a number causes one inversion for each smaller number that comes after it. I'll use this way of counting, because then each inversion belongs to exactly one number, the larger one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | I can afford only a small fixed number of steps per number. |
| k ≤ n(n − 1)/2 | That is up to 499,999,500,000. It needs `long`, and I can't create the inversions one by one. |
| Any valid permutation | I may choose the simplest shape. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All pairs count, not only neighbours | One large number at the front can cause up to n − 1 inversions at once. |
| k never exceeds the maximum | I don't need an answer for "impossible". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are printed on one line with blanks | The example shows it. |

### Edge cases I will keep in mind

- n = 1, where only k = 0 is possible.
- n = 2 with k = 1.
- k = 0.
- The largest k.
- k one below the maximum.
- A large k that doesn't fit into an `int`.

## 4. Think out loud: from first idea to best solution

> "I could try all orders for a tiny n. Then I notice that swapping two neighbours changes the number by exactly one, so every k can be reached. But that's one step per inversion. A large number at the front gives many inversions at once. So I ask how many the first number should cause."

### Approach 1: Try all permutations (too slow)

#### What I say out loud

> "I create the permutations one after the other, count the inversions of each, and stop at the first one with k."

#### Intuition

This is the definition. The recursion is the one from [[a9-permutations|Permutations]].

#### Algorithm

1. `place(i)` tries each unused number at place i and calls `place(i + 1)`.
2. When all places are filled, count the inversions with two loops.
3. Stop at the first permutation with exactly k.

#### Why it is correct

Every permutation is created until one fits. The two loops look at each pair of places once.

#### Dry run

`5 4`. The numbers count the complete permutations.

| Number | Permutation | Inversions | Decision |
|---|---|---|---|
| 1 | `1 2 3 4 5` | 0 | go on |
| 2 | `1 2 3 5 4` | 1 | go on |
| 3 | `1 2 4 3 5` | 1 | go on |
| 4 | `1 2 4 5 3` | 2 | go on |
| 5 | `1 2 5 3 4` | 2 | go on |
| 6 | `1 2 5 4 3` | 3 | go on |
| … | … | … | … |
| 12 | `1 3 5 4 2` | 4 | **print it** |

For `5 6`, it stops at number 24 with `1 5 4 3 2`.

#### Java code

```java title="Approach 1: try all permutations (only for small n)"
import java.util.Scanner;

public class Main {
    static int n;
    static long k;
    static int[] p;
    static boolean[] used;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        n = in.nextInt();
        k = in.nextLong();
        p = new int[n];
        used = new boolean[n + 1];
        place(0);
        StringBuilder out = new StringBuilder();
        for (int v : p) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Tries all unused numbers at place i. Stops at the first complete order with k inversions. */
    static boolean place(int i) {
        if (i == n) return inversions() == k;
        for (int v = 1; v <= n; v++) {
            if (used[v]) continue;
            used[v] = true;
            p[i] = v;
            if (place(i + 1)) return true;
            used[v] = false;
        }
        return false;
    }

    static long inversions() {
        long count = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) if (p[i] > p[j]) count++;
        }
        return count;
    }
}
```

#### Time complexity

**O(n! · n²)** in the worst case. The falling order is the last permutation. So `9 36` creates all 362,880 permutations. For n = 13 there are already 6 · 10^9.

#### Space complexity

**O(n)** for the permutation, the marks and the recursion.

#### The bridge to the next approach

> "Look at the numbers 1 and 2 in the table. They differ by one swap of neighbours, and the inversions grow from 0 to 1. That's no accident: if I swap two neighbours, only this pair changes its order. All other pairs stay as they are. So I can walk to k step by step."

### Approach 2: Swap neighbours k times (too slow)

#### What I say out loud

> "I start with the sorted order, which has 0 inversions. Each time I find two neighbours in the right order, I swap them. That adds exactly one inversion. After k swaps I stop."

#### Intuition

This is bubble sort backwards. It creates disorder one pair at a time.

```text
before      ... x  y ...      x < y, in the right order
after       ... y  x ...      this pair is now an inversion

any other number z stands on the same side of x and y as before
```

Notice that this also proves that every k from 0 to n(n − 1)/2 has an answer. As long as the order isn't completely falling, some two neighbours are in the right order. So the next inversion can always be added.

#### Algorithm

1. Fill p with 1 to n.
2. While k > 0, go through the places from left to right. If `p[i] < p[i + 1]`, swap them and subtract 1 from k. Stop as soon as k is 0.

#### Why it is correct

Each swap adds exactly one inversion, and there are exactly k swaps. The loop always finds something to swap. If no neighbours are in the right order, the permutation is falling and has the maximum number of inversions. Then k is already 0.

#### Dry run

`5 4`:

| Swap at places | Permutation | k left |
|---|---|---|
| 1, 2 | `2 1 3 4 5` | 3 |
| 2, 3 | `2 3 1 4 5` | 2 |
| 3, 4 | `2 3 4 1 5` | 1 |
| 4, 5 | `2 3 4 5 1` | 0 |

For `5 6`, two more swaps follow: `3 2 4 5 1` and `3 4 2 5 1`.

#### Java code

```java title="Approach 2: swap neighbours k times (only for small n)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        long k = in.nextLong();
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i + 1;           // sorted: 0 inversions
        while (k > 0) {
            for (int i = 0; i + 1 < n && k > 0; i++) {
                if (p[i] > p[i + 1]) continue;              // already in the wrong order
                swap(p, i);
                k--;                                        // exactly one more inversion
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : p) out.append(v).append(' ');
        System.out.println(out);
    }

    static void swap(int[] p, int i) {
        int t = p[i];
        p[i] = p[i + 1];
        p[i + 1] = t;
    }
}
```

#### Time complexity

**O(n² + k)**, which is O(n²), as k is at most n(n − 1)/2. After j passes, at least the last j places are finished, so there are at most n − 1 passes with n steps each. For n = 10^6 that can be 5 · 10^11 swaps. At a rough 10^8 simple steps per second, this takes more than an hour.

#### Space complexity

**O(n)** for the permutation.

#### The bridge to the next approach

> "In the first pass, the 1 moved from the front to the end. That was four swaps for one number. I could have placed it there at once. So I think about one number at a time: how many inversions does it cause with the numbers after it? If I choose the first number, I choose this amount directly."

### Approach 3: Choose each number by its share (too slow for the largest n)

#### What I say out loud

> "I fill the places from left to right. If I pick a number that is larger than s other unused numbers, it causes exactly s inversions with later numbers. So I take as much of k as I can: s is the smaller one of k and the number of other unused numbers."

#### Intuition

Let r numbers be unused. If I sort them and pick the one with s smaller ones before it, it causes s inversions. So s can be anything from 0 to r − 1.

```text
unused:         1    2    3    4
shares:         0    1    2    3        with k = 2, take the 3
```

Taking as much as possible is a greedy rule. It leaves the smallest possible rest for the other places.

#### Algorithm

1. Keep the unused numbers in a sorted list.
2. For each place: let s = min(k, size − 1). Remove the number with index s from the list and print it. Subtract s from k.

#### Why it is correct

The chosen number has exactly s smaller numbers after it, because all smaller unused numbers come later. So the total number of inversions is the sum of all shares.

It remains to show that k reaches 0. With r unused numbers, the largest shares are r − 1, r − 2, …, 0. If a share is smaller than r − 1, it was equal to k, and k is 0 from then on. If all shares are as large as possible, their sum is n(n − 1)/2. As k is not larger than that, nothing is left.

#### Dry run

`5 6`:

| Unused | k | Share | Printed | k after |
|---|---|---|---|---|
| 1, 2, 3, 4, 5 | 6 | min(6, 4) = 4 | **5** | 2 |
| 1, 2, 3, 4 | 2 | min(2, 3) = 2 | **3** | 0 |
| 1, 2, 4 | 0 | 0 | **1** | 0 |
| 2, 4 | 0 | 0 | **2** | 0 |
| 4 | 0 | 0 | **4** | 0 |

It prints `5 3 1 2 4`. The 5 causes four inversions, and the 3 causes two. For `5 4` it prints `5 1 2 3 4`.

#### Java code

```java title="Approach 3: choose each number by its share"
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        long k = in.nextLong();
        List<Integer> rest = new ArrayList<>();             // the unused numbers, sorted
        for (int v = 1; v <= n; v++) rest.add(v);
        StringBuilder out = new StringBuilder();
        while (!rest.isEmpty()) {
            int smaller = (int) Math.min(k, rest.size() - 1);
            out.append(take(rest, smaller)).append(' ');
            k -= smaller;                                   // this many smaller numbers come later
        }
        System.out.println(out);
    }

    /** Removes the number with this many smaller unused numbers. */
    static int take(List<Integer> rest, int smaller) {
        return rest.remove(smaller);
    }
}
```

#### Time complexity

**O(n²)** in the worst case. Removing the number at index s from an `ArrayList` moves all entries behind it. For k = 0, each removal is at the front and moves the whole rest. The moves are fast copies of memory, but there are too many of them. On my laptop, k = 0 took about 0.5 seconds for n = 100,000 and 1.9 seconds for n = 200,000. For n = 10^6 I stopped it after 50 seconds (JDK 17, one run each, including the start of the JVM).

#### Space complexity

**O(n)** for the list.

#### The bridge to the next approach

> "Which numbers do I really take from the list? As long as k is large, always the last one. Then one number from the middle, and after that always the first one. Only this single number from the middle makes the list necessary. If I could avoid it, the unused numbers would always be a range without gaps. Two numbers would describe it."

### Approach 4: Largest or smallest unused number (recommended)

#### What I say out loud

> "The unused numbers are always a range from low to high. If k is large enough for the full share of `high`, I print `high`. If not, I print `low`, which costs nothing. The range gets shorter, so the share of `high` shrinks until it fits."

#### Intuition

The number `high` at the front causes `high - low` inversions, one with each other unused number. The number `low` causes none. With k = 2 and the unused numbers 1 to 4, the 4 would cause three. That's too much. So I print the 1 first. Now the 4 stands before only two others.

```text
unused 1 2 3 4, k = 2      4 would cause 3: too much, print 1
unused   2 3 4, k = 2      4 causes 2: that fits, print 4
unused   2 3,   k = 0      print the rest in rising order
```

Notice that waiting costs nothing, and each step lowers the share of `high` by exactly one. So it can't jump over k.

```mermaid title="The decision for each place"
flowchart TD
    S["unused numbers low to high, k inversions left"] --> Q{"k at least high - low?"}
    Q -->|"yes"| H["print high, k gets smaller by high - low"]
    Q -->|"no"| L["print low, k stays"]
    H --> S
    L --> S
```

#### Algorithm

1. Set `low = 1` and `high = n`.
2. While `low <= high`: if `k >= high - low`, subtract `high - low` from k, print `high` and lower it by one. Otherwise print `low` and raise it by one.

#### Why it is correct

**The count is right.** `high` is larger than all other unused numbers, and they all come later. So it causes exactly `high - low` inversions. `low` causes none. So the final permutation has exactly as many inversions as were subtracted from k.

**k reaches 0.** Let r = high − low + 1 be the number of unused numbers. **Invariant:** 0 ≤ k ≤ r(r − 1)/2 before each step. So the rest of k can still be reached.

- At the start, r = n, and the statement guarantees it.
- If `high` is printed, k goes down by r − 1. The new k is at most r(r − 1)/2 − (r − 1) = (r − 1)(r − 2)/2. This is the bound for r − 1 numbers. And k stays at least 0, because of the condition.
- If `low` is printed, then k ≤ r − 2. For r = 2 this means k = 0. For r ≥ 3, the new bound (r − 1)(r − 2)/2 is at least r − 2. So k is still within the bound. For r = 1 this case can't happen, because k ≥ 0 is always true.

At the end r = 0, so k ≤ 0, and with k ≥ 0 it is exactly 0.

**The 30-second version to say to the interviewer:**

> "Each inversion belongs to its larger number. The largest unused number at the front causes one inversion with every other unused number. The smallest causes none. If the full share of the largest fits into k, I take it. Otherwise I print the smallest, and the share gets smaller by one. k always stays between 0 and what the remaining numbers can cause, so at the end it's 0."

#### Dry run

`5 6`:

| `low` | `high` | k | `high - low` | Decision | Printed so far |
|---|---|---|---|---|---|
| 1 | 5 | 6 | 4 | fits: print 5 | `5` |
| 1 | 4 | 2 | 3 | too much: print 1 | `5 1` |
| 2 | 4 | 2 | 2 | fits: print 4 | `5 1 4` |
| 2 | 3 | 0 | 1 | too much: print 2 | `5 1 4 2` |
| 3 | 3 | 0 | 0 | fits: print 3 | `5 1 4 2 3` |

For `5 4`, only the first step takes something from k, and it prints `5 1 2 3 4`.

#### Java code

```java title="Approach 4: largest or smallest unused number (recommended)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        long k = in.nextLong();
        int low = 1, high = n;                              // the unused numbers are low..high
        StringBuilder out = new StringBuilder();
        while (low <= high) {
            if (k >= high - low) {
                k -= high - low;                            // high comes before all other unused numbers
                out.append(high--).append(' ');
            } else {
                out.append(low++).append(' ');              // no inversion with a later number
            }
        }
        System.out.println(out);
    }
}
```

The input has only two numbers, so `Scanner` is fast enough. The output is long, so it goes into one `StringBuilder`.

#### Time complexity

**O(n)**: each step prints one number and does one comparison. For n = 10^6 the output has about 6.9 million characters, and writing them is the main work. On my laptop the whole program took about 0.1 seconds.

#### Space complexity

**O(1)** besides the output text.

## 5. Comparison table

n = length of the permutation, k = number of inversions. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All permutations | up to O(n! · n²) | O(n! · n²) | O(n) |
| 2. Swap neighbours | O(n² + k) | O(n²) | O(n) |
| 3. Choose by share | O(n²) | O(n²) | O(n) |
| 4. Largest or smallest | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All permutations | Needs no idea | Only up to about n = 10 | To test other programs |
| 2. Swap neighbours | Proves that every k is possible | One step per inversion | For a very small k, where only the start of the first pass is needed |
| 3. Choose by share | Gets any list of shares, not only this one | Removing from the list is slow | If the shares are given |
| 4. Largest or smallest | Two counters, one comparison | Gives only one special shape | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say first that a number causes one inversion for each smaller number after it. The rest follows from that.

**Is it optimal?** Yes. The output has n numbers, and each one costs a constant amount of work.

**When another one is better:** if each number must have a given share, you need Approach 3, and for large n a faster structure than a list.

**Where to stop:** after the proof that k ends at 0.

## 7. Interview script: code it and test it

### What I say while coding

> "k can be about 5 · 10^11, so I read it with `nextLong`."

> "`high - low` is the number of other unused numbers. I don't add 1, because `high` doesn't form a pair with itself."

> "The condition is `>=`. If k is exactly the share of `high`, I must take it now. One step later, the share would be too small."

> "I don't need a special case for the last number. Then `high - low` is 0, and 0 fits into every k."

### Testing out loud

**A normal case, `5 6`:** 5 takes 4, k = 2. The 1 is free. 4 takes 2, k = 0. Then 2 and 3. It prints `5 1 4 2 3`. I count again: 5 before 1, 4, 2, 3 and 4 before 2, 3. That's 6. Correct.

**n = 1, `1 0`:** the share is 0. It prints `1`. Correct.

**n = 2, `2 1`:** the share of 2 is 1, and it fits. It prints `2 1`. Correct.

**k = 0, `5 0`:** no share fits until one number is left. It prints `1 2 3 4 5`. Correct.

**The largest k, `4 6`:** the shares are 3, 2, 1, 0, and all fit. It prints `4 3 2 1`. Correct.

**One below the maximum, `5 9`:** 5 takes 4, 4 takes 3, 3 takes 2. Now k = 0, and the rest is `1 2`. It prints `5 4 3 1 2`. Correct.

**A k above the range of `int`:** my tests include n = 10^6 with the maximum 499,999,500,000, with half of it, and with 2^31. The test program counts the inversions of the printed permutation, and they match.

**Official tests:** Approaches 2, 3 and 4 give valid answers for the eight CSES tests stored with this site. They are small, with n up to 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All pairs count, the maximum, any answer |
| Small cases | 6 min | n = 4 with all k |
| Swaps | 4 min | Every k can be reached |
| Shares | 7 min | A number causes one inversion per smaller number after it |
| Two counters | 6 min | Avoid the number from the middle |
| Code | 4 min | One loop |
| Test | 4 min | Extremes and one below |
| Challenges and follow-ups | 9 min | Proof, given shares |
| Reserve | 2 min | |

**Where the time should go:** into the way of counting. Once each inversion belongs to its larger number, the greedy choice is natural.

**If you get stuck:**

1. Write the answers for n = 4 and k = 0 to 6. Move only one number at a time.
2. If your answer needs a number from the middle, use the list of Approach 3 first. Then ask whether you can avoid it.
3. If the proof is unclear, ask what the rest of the numbers can still reach. That's the invariant.

## 9. Interviewer challenges

### About the greedy choice

#### You sometimes print the smallest number and waste a place. Can you run out of numbers?

**What they are testing:** whether you can show that a greedy choice keeps a solution possible.

**How to reason:** compare k with the maximum of the numbers that are left.

**What I say:** "With r numbers left, I can still cause up to r(r − 1)/2 inversions. I print the smallest only if k is at most r − 2. After that, r − 1 numbers are left. If there are at least two of them, already the largest one alone can cause r − 2. So k is still possible."

**Nuance:** if only one is left after that, then r was 2, and k was 0.

#### Why is it `>=` and not `>`?

**What they are testing:** whether you check the border of a condition.

**How to reason:** take an example where k is exactly the share.

**What I say:** "For `5 4`, the 5 causes exactly 4. With `>`, my program prints the 1 instead. Then the 5 causes only 3, and one inversion is left for the end. The output is `1 5 2 3 4` with 3 inversions."

**Nuance:** the invariant shows the same: after printing the smallest, k may be larger than what the rest can cause.

### About the costs

#### How would you check your output for n = 10^6?

**What they are testing:** whether you can test a program without a fixed answer.

**How to reason:** two loops over all pairs are 5 · 10^11 steps, so I need a faster count.

**What I say:** "I check that each number comes once. Then I count the inversions with merge sort: when a number from the right half is taken first, it forms an inversion with all numbers that are left in the left half. That's O(n log n)."

**Nuance:** a Fenwick tree works as well. The test program for this page uses one. [[a3-merge-sort|Merge sort]] is explained in its own lesson.

## 10. Follow-up questions the interviewer might ask

**"Print the smallest permutation in alphabetical order with exactly k inversions."**
Go from left to right. Take the smallest number for which the rest can still cause what is missing. The answer is a rising start, then one larger number, and then a falling end. O(n) time with care, O(1) extra space besides the output.

**"For each number v, I tell you how many smaller numbers come after it."**
Go through the numbers from 1 to n and insert v into the order so far, with that many numbers behind it. With a list this is O(n²). Going from n down to 1 with a tree that finds a free place by its number, it's O(n log n) time and O(n) space. [[cses-list-removals|List Removals]] shows this search.

**"How many permutations have exactly k inversions?"**
Use dynamic programming over n: the largest number can cause 0 to n − 1 inversions. With sums of a sliding window this is O(n · k) time and O(k) space.

**"You may only swap neighbours. How many swaps lead from the sorted order to your permutation?"**
Exactly k. Each swap changes the number of inversions by one, and Approach 2 shows a way with k swaps. O(1) time to answer.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only neighbours.** `5 1 2 3 4` has one pair of neighbours in the wrong order, but four inversions.
- **Creating the inversions one by one.** k can be 5 · 10^11.
- **Reversing the last few numbers and hoping.** A reversed block of m numbers has m(m − 1)/2 inversions. Most values of k lie between two of these numbers, so one more number must be moved.

### Implementation mistakes

> [!MISTAKE] Using `>` instead of `>=`
> For `5 4`, the program prints `1 5 2 3 4`, which has only 3 inversions (verified).

- **Storing k in an `int`.** For n = 100,000 and the maximum k = 4,999,950,000, a cast to `int` gives 704,982,704, and the output has that many inversions (verified). `nextInt` would stop with an exception instead.
- **Subtracting `high - low + 1`.** For `5 6`, the program prints `5 1 2 4 3` with only 5 inversions (verified).
- **`rest.remove(x)` with an `Integer` in Approach 3.** Java has two methods: `remove(int)` takes an index, and `remove(Object)` takes a value. With an `Integer`, the program looks for the value instead of the index.
- **Printing each number with `System.out.print`.** That's a million separate calls. Collect the text first.

## 12. Pattern recognition

**The pattern:** build a permutation from left to right, and give each place a share of a total. Take the largest share that fits, and show that the rest stays possible.

**Signals in the problem statement:**

- "Create a permutation" with an exact count.
- "You can print any valid solution."
- The count can be split into one part per number.
- The count is much larger than n, so it must be handled in large pieces.

**Related problems in this list:**

- [[cses-permutation-inversions|Permutation Inversions]]: count the permutations with k inversions.
- [[cses-inversion-sorting|Inversion Sorting]]: sort a hidden permutation, using only the number of inversions.
- [[cses-monotone-subsequences|Monotone Subsequences]]: build a permutation with a given longest monotone part.
- [[cses-raab-game-i|Raab Game I]]: build a permutation with an exact number of wins.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: keep the number of inversions up to date.

**Takeaway:** assign each inversion to its larger number. Then the largest unused number gives you a big share, the smallest gives you none, and two counters are enough.

## 13. 60-second revision card

**Key insight:** the largest unused number at the front causes `high - low` inversions, the smallest causes 0.

**Invariant:** k is between 0 and r(r − 1)/2, where r is the number of unused numbers.

**Complexity:** O(n) time, O(1) space besides the output.

**Code skeleton:**

```java title="Inverse Inversions with two counters"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int low = 1, high = in.nextInt();
        long k = in.nextLong();
        StringBuilder out = new StringBuilder();
        while (low <= high) {
            int share = high - low;
            boolean fits = k >= share;
            if (fits) k -= share;
            out.append(fits ? high-- : low++).append(' ');
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- `long` for k.
- `>=`, not `>`.
- The share is `high - low`, without + 1.

**What to say in one breath:** "Every inversion belongs to its larger number. If I put the largest unused number next, it causes an inversion with each of the others. If that's more than k, I put the smallest, which causes none. What's left of k can always be reached by the remaining numbers, so I end at exactly k, after n steps."
