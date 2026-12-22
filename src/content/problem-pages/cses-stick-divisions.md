---
problemId: cses-stick-divisions
title: Stick Divisions
source: cses
sourceUrl: https://cses.fi/problemset/task/1161
difficulty: medium
patterns: [additional, heap, greedy]
relatedLessons: [a10-heap-greedy, a7-min-heap, a7-priority-queues, c1-priorityqueue, a10-local-vs-global, a5-queue]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have one stick of length x. You want to end up with n smaller sticks whose lengths are given, and those lengths add up to x. In one move you take any stick you have and cut it into two. The move costs the length of the stick you cut, wherever you cut it. Find the smallest total cost.

**Example 1** (the CSES example)

- Input: `8 3` / `2 3 3`
- Output: `13`
- Why: cut 8 into 3 and 5, which costs 8. Cut the 5 into 2 and 3, which costs 5. The total is 13. Cutting 8 into 2 and 6 first is worse: 8 + 6 = 14.

**Example 2** (an extra example)

- Input: `15 5` / `4 1 5 2 3`
- Output: `33`
- Why: cut 15 into 6 and 9 (cost 15), 9 into 4 and 5 (cost 9), 6 into 3 and 3 (cost 6), and one of those 3s into 1 and 2 (cost 3). 15 + 9 + 6 + 3 = 33.

**What the problem statement guarantees**

- 1 ≤ x ≤ 10^9 and 1 ≤ n ≤ 2 · 10^5.
- The target lengths d_1, …, d_n add up to x.
- Input: x and n on the first line, the n lengths on the second. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The final program is short. The work is in finding the right order of the cuts and in being sure about it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve Example 2 by hand. Write down which stick you cut at each move and what it costs.
3. Write down two rules of thumb for a good cut. Then look for a small input on which each rule fails.
4. For your best cutting plan, count how many times each target length is paid for.
5. Only then write code, and test it with a single stick and with all sticks equal.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Choosing where to cut a long stick is hard, because there are many ways to do it. Play your best plan for Example 2 backwards, like a film in reverse. What does each move look like now, and what does it cost?

> [!HINT] Hint 2: the kind of tool you need
> Backwards, you join two sticks and pay their combined length. A stick that is joined early is paid for again in every later join it is part of. Which two should go first? You need a structure that always gives you the smallest item, while new items keep arriving.

> [!HINT] Hint 3: almost the whole plan
> Put all target lengths into a min-heap. While it holds more than one stick, remove the two shortest, add their combined length to the cost, and put the joined stick back. Keep the cost in a 64-bit number.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `13` for Example 1 and `33` for Example 2
- [ ] It prints `0` when n = 1
- [ ] I can explain why my order of moves is the cheapest, not only that it works on the examples
- [ ] I know how large the total cost can become

## 3. Interview script: understand the problem (≈4 min)

**Me:** I cut one stick of length x into n given lengths. A cut costs the length of the stick I cut. So the first cut always costs x, whatever I do?

**Interviewer:** If there is anything to cut, yes.

**Me:** Right, with n = 1 the stick is already finished, so the cost is 0. Do the pieces have to appear along the stick in the order of the input?

**Interviewer:** No. You decide which part of the stick becomes which piece.

**Me:** That matters a lot. It means a cut is a free choice of two groups of targets. Let me do the first example. 8 has to be cut, that's 8. If I separate one of the 3s, I have a 5 left, and that costs 5 more: 13. If I separate the 2, I have a 6 left: 14. So 13.

**Interviewer:** Good. What are you noticing?

**Me:** The number of cuts is fixed: every cut adds one stick, so I need n − 1 of them. The only thing I influence is how long the sticks are when I cut them. And I pay for a target once for every cut of a stick that contains it. In the plan for 13, the 3 I separated first was paid for once, and the other two were paid for twice.

**Interviewer:** And your limits?

**Me:** n is up to 200,000 with one second, so I'm aiming for about n log n. No stick is longer than 10^9, but I pay many times, so the total may not fit in 32 bits. I'll use a `long` for it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is about 4 · 10^6 steps and fits. O(n²) is about 4 · 10^10 and does not. |
| 1 ≤ x ≤ 10^9 and the lengths add up to x | Every stick, original or partly cut, is at most 10^9 and fits in an `int`. |
| A cut costs the length of the stick | The total is a sum of up to n − 1 stick lengths, so it can pass 2^31. |
| Time limit 1 s, memory limit 512 MB | Reading the input has to be fast; boxed numbers for 2 · 10^5 sticks are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The pieces may lie in any order along the stick | I may group the targets in any way. With a fixed order this would be a different problem. |
| Nothing to cut when n = 1 | The answer is 0, not x. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Lengths are at least 1 | The statement calls them lengths of sticks but gives no lower bound. The method would also work with zeros. |
| The sum really is x | I read x and do not use it, because the lengths contain the same information. |

### Edge cases I will keep in mind

- n = 1: no cut, cost 0.
- n = 2: exactly one cut, cost x.
- All lengths equal: many ties.
- Lengths that double each time, such as 1, 2, 4, 8: the joined stick is always one of the two shortest.
- A total above 2^31 − 1.

## 4. Think out loud: from first idea to best solution

> "Cutting forwards, I have to choose how to split a set of targets into two groups, and there are exponentially many ways. Backwards, a cut is a join of two sticks, and there are only pairs to choose from. Then the rule is short: join the two shortest. Finding them by keeping a sorted list costs O(n²) in the worst case, a heap makes it O(n log n), and with one sort at the start, two plain queues are enough."

### Approach 1: Try every way to split the targets (too slow)

#### What I say out loud

> "Directly from the statement: a stick is a set of targets that are still in one piece. To cut it, I choose which targets go left and which go right. I try all splits and take the cheapest. The same set comes up again and again, so I store its answer. That's about 3^n steps, fine for a dozen sticks."

#### Intuition

What matters about a partly cut stick is not where it was cut, but which targets it still contains. That set decides its length and everything that can follow.

So let `cheapest(set)` be the lowest cost for cutting a stick that contains exactly these targets into single targets. One target needs no cut. Otherwise we pay the length of the stick once, plus the cheapest way to finish both parts.

A set of targets can be stored as the bits of one integer: bit i is 1 if target i is in it.

#### Algorithm

1. Compute `length[set]` for all 2^n sets.
2. `cheapest(set)`: if the set has one target, return 0. If the answer is stored, return it.
3. Otherwise try every split of the set into two non-empty parts. To avoid trying each split twice with left and right exchanged, the lowest target always stays left.
4. Store and return `length[set]` + the smallest `cheapest(left) + cheapest(right)`.
5. Print `cheapest(all targets)`.

For Example 1, with targets a = 2, b = 3 and c = 3, these are all the choices:

```mermaid title="Every split for the targets a = 2, b = 3, c = 3"
flowchart TD
  R["a b c: length 8"] --> S1["a c | b: finish for 5"]
  R --> S2["a b | c: finish for 5"]
  R --> S3["a | b c: finish for 6"]
  S1 --> T1["a c: length 5"]
  S2 --> T2["a b: length 5"]
  S3 --> T3["b c: length 6"]
```

Notice that the first cut costs 8 in every branch. The branches differ only in the length of what is left to cut.

#### Why it is correct

- **Only valid answers:** each value is the cost of a real plan, because both parts are non-empty and together contain the targets of the set.
- **Cannot miss one:** the first cut of any plan splits the targets into two groups, and the loop tries every pair of groups. The parts have fewer targets, so by the same argument their stored values are the best possible.

#### Dry run

Example 1, targets a = 2, b = 3, c = 3. The recursion finishes the sets in this order:

| Set | Length | Splits tried | Best finish | cheapest(set) |
|---|---|---|---|---|
| a, c | 5 | a \| c | 0 | 5 |
| a, b | 5 | a \| b | 0 | 5 |
| b, c | 6 | b \| c | 0 | 6 |
| a, b, c | 8 | ac \| b → 5, ab \| c → 5, a \| bc → 6 | 5 | 8 + 5 = 13 |

It prints `13` after trying 6 splits. Example 2 has 5 targets, takes 90 splits and prints `33`.

#### Java code

```java title="Approach 1: try every split, with memory, O(3^n) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] length;     // length[set] = total length of the target sticks in the set
    static long[] best;      // best[set] = cheapest way to cut that stick up, 0 = not known yet

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();                                  // x, the sum of all targets
        in.nextToken();
        int n = (int) in.nval;
        length = new int[1 << n];
        best = new long[1 << n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            int d = (int) in.nval;
            for (int set = 0; set < 1 << i; set++) {
                length[set | 1 << i] = length[set] + d;
            }
        }
        System.out.println(cheapest((1 << n) - 1));
    }

    /** The minimum cost to cut one stick into exactly the targets in the set. */
    static long cheapest(int set) {
        int first = set & -set;                          // the lowest target stays in the left part
        int rest = set ^ first;
        if (rest == 0) return 0;                         // one target: nothing to cut
        if (best[set] != 0) return best[set];
        long min = Long.MAX_VALUE;
        int more = rest;
        do {
            more = (more - 1) & rest;                    // next smaller subset of rest, down to 0
            int left = first | more;
            min = Math.min(min, cheapest(left) + cheapest(set ^ left));
        } while (more != 0);
        return best[set] = length[set] + min;
    }
}
```

#### Time complexity

**O(3^n)**. For each split of each set, a target is in the left part, in the right part, or not in the set at all: three possibilities per target. Fixing the lowest target on the left halves that. The exact number of splits is (3^n + 1)/2 − 2^n, which gives 90 for n = 5 (a counter in the program confirms it) and about 21 million for n = 16. At n = 20 it is already about 1.7 · 10^9, and n = 2 · 10^5 is out of the question.

#### Space complexity

**O(2^n)** for the two arrays, plus a recursion depth of at most n, because each call has fewer targets than its caller.

#### The bridge to the next approach

> "What makes this expensive is the choice: a stick with many targets can be split in exponentially many ways. Can I look at the plan from a side with fewer choices? The last cut in time is easy to describe: it turns one stick into two finished targets. So let me read the plan backwards. A cut of a stick into parts p and q becomes a join of p and q, and it costs p + q, the same as before. Every cutting plan is a joining plan and the other way round, with equal cost. Now I choose a pair, not a split."

> "Which pair first? A target is paid for once in every join it takes part in, directly or as a piece of a longer stick. What I join first gets paid for most often. So the first ones should be the shortest. That's a guess so far, and I have to prove it."

### Approach 2: Join the two shortest, keep the list sorted (too slow)

#### What I say out loud

> "I sort the sticks once. Then I take the first two, add them up, pay, and insert the joined stick at its place so that the list stays sorted. Always joining the two shortest gives the minimum, and I'll show why. The insertion can shift nearly the whole list, so this is quadratic in the worst case."

#### Intuition

Draw a joining plan as a tree. The targets are the leaves, and each join is a node above the two sticks it joined. Here is the best plan for Example 2:

```mermaid title="The joins for 4 1 5 2 3: each inner node is one join and costs its number"
flowchart TD
  A["15"] --> B["6"]
  A --> C["9"]
  B --> D["3 (joined)"]
  B --> E["3 (target)"]
  C --> F["4"]
  C --> G["5"]
  D --> H["1"]
  D --> I["2"]
```

The cost is the sum of the inner nodes: 15 + 6 + 9 + 3 = 33. There is a second way to count it. The target 1 is part of the joins 3, 6 and 15, so it is paid for three times. That number is its **depth**, the number of steps from the root. So

cost = sum of (length × depth) = 1·3 + 2·3 + 3·2 + 4·2 + 5·2 = 33.

Notice where the short sticks are: at the bottom. Long sticks belong near the root, where they are paid for less often.

You may know this tree from data compression, where frequent letters get short codes. It is called a **Huffman tree**.

#### Algorithm

1. Sort the lengths.
2. While at least two sticks are left: take the first two, add their combined length to the cost.
3. Insert the joined stick: shift every shorter stick one place to the left, and put the new one behind them.
4. Print the cost.

The code reuses the array. The live sticks are `sticks[from..n-1]`. After a join, the slot at `from + 1` is free, and the shifting moves that free slot to the right place.

Re-sorting the whole list after each join, or scanning for the two smallest, follows the same rule. Neither has a better worst case, so I go directly to the insertion.

#### Why it is correct

Every joining plan is a valid cutting plan read backwards, so the result is always the cost of a real plan. The question is whether it is the cheapest. The argument has two steps.

**Step 1: some best plan joins the two shortest sticks with each other, at the very bottom.** Take any best plan and look at its tree. Go to a deepest join, meaning one whose two sticks have the largest depth D. Both are original sticks, since otherwise something would be deeper. Call the shortest stick overall a, at depth d ≤ D. If a is not one of these two, swap it with one of them, a stick of length y ≥ a. The cost changes by

(a − y) · D + (y − a) · d = (a − y) · (D − d) ≤ 0.

So the swap never makes the plan more expensive. Do the same with the second shortest stick b and the other place. Now a and b are joined with each other, and the plan is still a best one.

**Step 2: what remains is the same problem with one stick less.** After joining a and b for a + b, the rest of the plan treats the result as one stick of length a + b. So the total is a + b plus the cost of a plan for n − 1 sticks, and the best total needs the best plan for those. Repeat the argument until one stick is left.

#### Dry run

Example 2, sorted: `1 2 3 4 5`.

| from | Two shortest | Joined | Cost so far | Shifted left | Live sticks afterwards |
|---|---|---|---|---|---|
| 0 | 1, 2 | 3 | 3 | nothing (3 is not shorter than 3) | 3, 3, 4, 5 |
| 1 | 3, 3 | 6 | 9 | 4 and 5 | 4, 5, 6 |
| 2 | 4, 5 | 9 | 18 | 6 | 6, 9 |
| 3 | 6, 9 | 15 | 33 | nothing | 15 |

It prints `33`. In the second row the joined 6 is longer than the waiting 4 and 5. Without moving it behind them, the next join would be 6 + 4.

#### Java code

```java title="Approach 2: join the two shortest, sorted insertion, O(n²) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();                                  // x, the sum of all targets
        in.nextToken();
        int n = (int) in.nval;
        int[] sticks = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            sticks[i] = (int) in.nval;
        }
        Arrays.sort(sticks);
        long cost = 0;
        for (int from = 0; from + 1 < n; from++) {       // the live sticks are sticks[from..n-1]
            int joined = sticks[from] + sticks[from + 1];
            cost += joined;
            insert(sticks, from + 1, joined);
        }
        System.out.println(cost);
    }

    /** Slot `at` is free and everything after it is sorted: put the value where it belongs. */
    static void insert(int[] sticks, int at, int value) {
        while (at + 1 < sticks.length && sticks[at + 1] < value) {
            sticks[at] = sticks[at + 1];
            at++;
        }
        sticks[at] = value;
    }
}
```

#### Time complexity

**O(n²)** in the worst case. The sort is O(n log n). There are n − 1 joins, and each insertion can shift all the live sticks. Equal sticks come close to that: the first joined stick, of twice the length, has to pass all the remaining single ones. A counter in the program gave 13,333,135,746 shifts for n = 200,000 equal sticks, which is about n²/3. At a rough 10^8 simple steps per second that is far beyond one second.

On other inputs it can be fast. When the lengths double each time, the joined stick never passes anything, and only the sort is left.

#### Space complexity

**O(n)** for the array of sticks. The insertion needs no extra memory.

#### The bridge to the next approach

> "The rule is right, the bookkeeping is too expensive. What do I use the sorted list for? I only ever look at its first two sticks. But I pay for keeping all the others in perfect order. I need three operations: remove the smallest, remove the next smallest, add a new one. That's exactly the interface of a priority queue, and a binary heap does each of them in O(log n)."

### Approach 3: Join the two shortest with a min-heap (recommended)

#### What I say out loud

> "All lengths go into a min-heap. As long as there is more than one stick, I poll two, add their sum to the cost and push the sum back. That's n − 1 rounds with three heap operations each: O(n log n). The cost is a `long`."

#### Intuition

A [[a7-min-heap|min-heap]] is a binary tree stored in an array, in which no parent is larger than its children. The smallest element is therefore at the top. The rest is only partly ordered, and this is why it is cheap: adding or removing an element repairs one path between the top and the bottom, about log₂ n steps, and never touches the rest.

In Java this is [[c1-priorityqueue|PriorityQueue]].

Since the joined stick goes back into the pool, the two shortest sticks change all the time. This is the first shape of [[a10-heap-greedy|heap-based greedy algorithms]]: combine the smallest two, and let the result compete again.

#### Algorithm

1. Put all lengths into the heap.
2. While the heap has more than one element: poll twice, add the two together.
3. Add the sum to the cost and push it into the heap.
4. Print the cost.

The heap for Example 2, written in sorted order for reading:

```text
start         1  2  3  4  5        cost  0
join 1 + 2          3  3  4  5     cost  3    the new 3 waits with the old 3
join 3 + 3             4  5  6     cost  9    the new 6 goes behind 4 and 5
join 4 + 5                6  9     cost 18
join 6 + 9                  15     cost 33    one stick left: done
```

Notice that every line has one stick less than the line above it. The last stick is always x itself.

#### Why it is correct

The rule is the one from Approach 2, and so is the proof. The heap changes only how the two shortest sticks are found.

- **Invariant:** before each round, the heap holds exactly the sticks that exist at that moment, and the cost so far plus the cheapest way to join these sticks is the best possible total. Step 1 and step 2 above say that a round keeps this true.
- **End:** each round removes two sticks and adds one, so after n − 1 rounds one stick is left. Joining it costs nothing more, so the cost so far is the best total.

**The 25-second version:** "Read backwards, each cut is a join that costs the sum. A stick's length is paid once for each level above it in the join tree. If one of the two shortest sticks were not at the deepest level, I could swap it with a longer one there, and the cost would not go up. So some best plan joins the two shortest first. After that I have the same problem with one stick less, so I repeat."

#### Dry run

Example 2, `4 1 5 2 3`:

| Round | Polled | Joined | cost | Heap afterwards (sorted) | Why |
|---|---|---|---|---|---|
| start | | | 0 | 1, 2, 3, 4, 5 | all targets |
| 1 | 1, 2 | 3 | 3 | 3, 3, 4, 5 | the two shortest |
| 2 | 3, 3 | 6 | 9 | 4, 5, 6 | one of them is the joined stick |
| 3 | 4, 5 | 9 | 18 | 6, 9 | the 6 has to wait, 4 and 5 are shorter |
| 4 | 6, 9 | 15 | 33 | 15 | one stick left |

It prints `33`. Read the rounds from bottom to top and you have the cuts of section 1: 15 into 6 and 9, 9 into 4 and 5, 6 into 3 and 3, 3 into 1 and 2.

#### Java code

```java title="Approach 3: min-heap (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();                                  // x, the sum of all targets
        in.nextToken();
        int n = (int) in.nval;
        PriorityQueue<Integer> sticks = new PriorityQueue<>(n);
        for (int i = 0; i < n; i++) {
            in.nextToken();
            sticks.add((int) in.nval);
        }
        long cost = 0;                                   // can pass 2^31, one stick cannot
        while (sticks.size() > 1) {
            int joined = sticks.poll() + sticks.poll();  // the two shortest sticks right now
            cost += joined;
            sticks.add(joined);                          // the joined stick competes again
        }
        System.out.println(cost);
    }
}
```

`StreamTokenizer` reads the numbers without creating a string for each one. It stores them as `double`, which is exact for whole numbers of this size.

#### Time complexity

**O(n log n)**, in the worst case too. n insertions, then n − 1 rounds with two polls and one insertion, each O(log n) on at most n elements. For n = 2 · 10^5 that is about 8 · 10^5 heap operations with up to about 18 levels each, so around 10^7 simple steps, a rough tenth of a second.

#### Space complexity

**O(n)** for the heap. The `Integer` objects make it several times larger than an `int` array, which is still only a few megabytes.

#### The bridge to the next approach

> "This is fast enough, and it's what I'd submit. Is there still something I'm not using? Look at the joined sticks in the order they are made: 3, 6, 9, 15. They only get longer. If that's always so, the new sticks arrive already sorted, and I don't need a heap to sort them. Then I have two sorted sequences, the targets and the joined sticks, and the shortest stick is always at the front of one of them."

### Approach 4: Two queues after one sort (fastest once sorted)

#### What I say out loud

> "I sort the targets. A second list collects the joined sticks in the order they are made, and I claim that this list is sorted by itself. So the shortest stick is always the smaller of two fronts. After the sort, everything is linear."

#### Intuition

Each round takes the two shortest sticks. Later rounds have only longer ones (or equal ones) to take, so their sums cannot be smaller. The joined sticks come out in increasing order, and appending them at the end of a plain list keeps that list sorted.

Two sorted lists with a pointer at each front are the situation of the merge step in merge sort.

#### Algorithm

1. Sort the targets. This is the first [[a5-queue|queue]]: an array and a front pointer `s`.
2. The second queue `joined` starts empty: an array, a front pointer `j` and a counter `made`.
3. `takeShortest()`: return the smaller of the two fronts and move that pointer. If one queue is empty, use the other.
4. Repeat n − 1 times: take twice, append the sum to `joined`, add it to the cost.

#### Why it is correct

The rule is the same, so it is enough to show that `joined` is sorted.

Suppose a round takes a ≤ b and appends a + b. Everything that remains is at least b, because a and b were the shortest, and the new stick a + b is at least b as well. So the next round takes two sticks c and d that are both at least b. Then c + d ≥ b + b ≥ a + b: the next sum is at least as long as this one.

Both queues are sorted, so the shortest stick is always at one of the fronts. The second take of a round looks at the fronts again, so it finds the second shortest, even if both come from the same queue.

#### Dry run

Example 2, sorted targets `1 2 3 4 5`:

| Round | Taken | Appended | cost | Targets left | Joined left | Where the sticks came from |
|---|---|---|---|---|---|---|
| 1 | 1, 2 | 3 | 3 | 3, 4, 5 | 3 | both from the targets |
| 2 | 3, 3 | 6 | 9 | 4, 5 | 6 | on the tie, the target goes first; then the joined 3 |
| 3 | 4, 5 | 9 | 18 | none | 6, 9 | both from the targets, 6 waits |
| 4 | 6, 9 | 15 | 33 | none | 15 | both from the joined sticks |

It prints `33`. The appended lengths 3, 6, 9, 15 increase, as proved.

#### Java code

```java title="Approach 4: sort once, then two queues (O(n log n), linear after the sort)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] sticks;     // the target sticks, sorted
    static int[] joined;     // the joined sticks, in the order they were made
    static int s;            // front of the first queue
    static int j;            // front of the second queue
    static int made;         // number of joined sticks so far

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();                                  // x, the sum of all targets
        in.nextToken();
        int n = (int) in.nval;
        sticks = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            sticks[i] = (int) in.nval;
        }
        Arrays.sort(sticks);
        joined = new int[n];
        s = j = made = 0;
        long cost = 0;
        while (made < n - 1) {
            int a = takeShortest();
            int b = takeShortest();
            joined[made++] = a + b;                      // never shorter than the one before it
            cost += a + b;
        }
        System.out.println(cost);
    }

    /** Removes and returns the shorter of the two fronts. */
    static int takeShortest() {
        if (j == made || s < sticks.length && sticks[s] <= joined[j]) return sticks[s++];
        return joined[j++];
    }
}
```

#### Time complexity

**O(n log n)** for the sort, then **O(n)**: n − 1 rounds with two takes of constant cost. If the lengths arrive sorted, or if you sort these integers with a radix sort, the whole program is linear. `Arrays.sort` on an `int` array is a quicksort variant in current JDKs. Recent versions switch to heapsort when the partitions go badly, but this is an implementation detail and not a promise of the API.

#### Space complexity

**O(n)**: two `int` arrays, about 1.6 MB at the largest n. No boxed objects.

## 5. Comparison table

n is the number of target sticks.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every split | O(3^n) | O(3^n) | O(2^n) |
| 2. Sorted list with insertion | O(n²) | O(n²), about n²/3 shifts on equal sticks | O(n) |
| 3. Min-heap | O(n log n) | O(n log n) | O(n), boxed |
| 4. Sort and two queues | O(n log n) for the sort, then O(n) | O(n log n), assuming the sort guarantees it | O(n), plain arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every split | Needs no insight; follows the statement | Hopeless beyond about 16 sticks | To check another solution on small inputs |
| 2. Sorted list | Shows the rule with no special structure | Quadratic on equal sticks | A few thousand sticks |
| 3. Min-heap | Ten lines, hard to get wrong, sticks may arrive late | Boxed numbers | The answer to give |
| 4. Two queues | Linear after the sort, small memory | Needs a second proof and careful bounds | Sorted input, or very large n |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The loop is a direct translation of the rule, there are no index bounds to get wrong, and it stays well inside the limit.

**Is it optimal?** The answer is the minimum cost, and that is proved. The running time is not the last word: the two-queue version does linear work after sorting, and whole numbers up to 10^9 can be sorted in linear time with a radix sort. In the worst case an algorithm must read essentially all lengths, so nothing beats linear time. For 200,000 sticks the heap already fits the limit well, so the difference is not worth extra risk.

**When another is better in practice:** if the lengths arrive already sorted, the two queues give O(n) with no heap at all. If sticks can still arrive while you are joining, only the heap handles it.

**Where to stop:** at the heap. I mention the two queues in one or two sentences, and write them only if the interviewer asks for them.

## 7. Interview script: code it and test it

### What I say while coding

> "The first number is x, the second is n. I skip x, the lengths already contain it."

> "`cost` is a `long`. A single stick is at most x, so an `int` is enough for `joined`."

> "The loop runs while there are at least two sticks. With one stick at the start it never runs, and I print 0."

> "The joined stick goes back into the heap. If I forgot that, I'd lose length."

### Testing out loud

**Example 2 (normal case):** traced in section 4. It prints `33`.

**Example 1:** heap 2, 3, 3. Join 2 + 3 = 5, cost 5, heap 3, 5. Join 3 + 5 = 8, cost 13. It prints `13`.

**n = 1:** `7 1` / `7`. The heap has one element, the loop does not run. It prints `0`.

**n = 2:** `13 2` / `4 9`. One round: 4 + 9 = 13. It prints `13`, which is x.

**All equal:** `4 4` / `1 1 1 1`.

| Round | Polled | cost | Heap afterwards |
|---|---|---|---|
| 1 | 1, 1 | 2 | 1, 1, 2 |
| 2 | 1, 1 | 4 | 2, 2 |
| 3 | 2, 2 | 8 | 4 |

It prints `8`. It does not matter which of the equal sticks the heap returns first.

**Doubling lengths:** `15 4` / `1 2 4 8`. The joins are 3, 7 and 15, and each uses the stick made before. It prints 3 + 7 + 15 = `25`.

**A total above 2^31 − 1:** `1000000000 5` with five sticks of 200000000. The joins cost 400000000, 400000000, 600000000 and 1000000000. It prints `2400000000`.

**Official tests:** the site stores the two smallest of the six official tests, `10 10` with ten sticks of length 1 (answer `34`) and `10 4` / `1 2 3 4` (answer `19`). All four programs pass both. I checked the largest sizes with my own inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Free order of the pieces, n = 1, one example by hand |
| First idea | 5 min | Splitting sets forwards, and why that explodes |
| Turn it around | 6 min | Cuts become joins; cost = length × depth |
| Prove the rule | 7 min | The swap argument, then "one stick less" |
| Code the heap | 5 min | About ten lines after the input |
| Test | 5 min | Both examples, n = 1, equal sticks, a large total |
| Follow-ups | 10 min | Two queues, more than two parts, fixed order |
| Reserve | 3 min | |

Spend the time on the proof. Many candidates know the rule, and the interviewer will ask why it holds.

**When stuck on the forward view:** say so, and take one finished plan apart. "Which targets did I pay for most often?" leads to the depth, and from there to the rule.

**When stuck on the proof:** use numbers. Put a 5 at the bottom and a 1 near the root, swap them, and compute both costs.

**If the rule does not come at all:** write Approach 1 for small n and look at its best plans. That is a legitimate way to find a rule and to test it.

## 9. Interviewer challenges

### About the idea

#### Why are you allowed to solve it backwards?

**What they are testing:** whether the change of view is exact, or only a picture.

**How to reason:** show that plans correspond one to one, and that each move keeps its cost.

**What I say:** "A cutting plan starts with one stick and ends with the n targets. Played in reverse, it starts with the targets and joins two sticks at a time until one is left. Each cut of a stick of length p + q becomes a join of p and q, and both cost p + q. Every joining plan can be played forwards again in the same way, because the pieces may lie in any order. So the two problems have the same set of costs, and the same minimum."

**Nuance:** the free order is essential here. If the pieces had to lie along the stick in a fixed order, only neighbours could be joined, and the rule would be wrong.

#### Convince me that the two shortest sticks should go first.

**What they are testing:** a real proof of a greedy rule, not "it feels right".

**How to reason:** take a best plan that does something else and change it without making it worse.

**What I say:** "The cost is the sum of length times depth in the join tree. Take a best tree and its two deepest siblings. If the shortest stick a sits higher up, at depth d, and a longer stick y sits at the deepest level D, I swap them. The cost changes by (a − y)(D − d), which is not positive. I do the same with the second shortest. Now the two shortest are siblings, so they can be joined first, and the rest is the same problem with one stick less."

**Nuance:** this shows that *some* best plan starts this way. With ties there can be others. For `1 2 3 4 5` it does not matter which of the two 3s in the second round is the joined one.

#### Cutting as evenly as possible sounds natural too. Why not?

**What they are testing:** whether you can break a plausible rule with a counterexample.

**How to reason:** look for an input where an even split has to separate two short sticks.

**What I say:** "Take 1, 1, 4, 4. The even cut is 5 and 5, each with one 1 and one 4. That costs 10 + 5 + 5 = 20. My plan joins the two 1s first: 2, then 6, then 10, together 18. The even cut separates the two short sticks, and each of them forces a cut of a stick of length 5."

**Nuance:** on equal sticks an even cut is fine, and on many small inputs both rules give the same number. Passing the examples says little about a greedy rule.

### About the code

#### Where exactly do you need 64 bits?

**What they are testing:** whether you know the ranges or put `long` everywhere.

**How to reason:** separate the length of one stick from the sum over all joins.

**What I say:** "One stick is never longer than x, so 10^9, and that fits in an `int`. The total is different. Five sticks of 200 million already cost 2.4 billion. As an upper bound, a balanced plan has at most 18 levels for 200,000 sticks and pays at most x per level, so the best cost is at most 1.8 · 10^10."

**Nuance:** four sticks of 250 million cost exactly 2 billion, which still fits. A test with four large sticks would not find the bug.

#### In the two-queue version, how do you know the second queue is sorted?

**What they are testing:** the one fact that replaces the heap.

**How to reason:** compare the sums of two consecutive rounds.

**What I say:** "A round takes a ≤ b, the two shortest. Everything left is at least b, and the new stick a + b is as well. So the next round adds two numbers that are both at least b, and gets at least 2b, which is at least a + b. The sums never decrease, so appending keeps the queue sorted."

**Nuance:** this needs lengths that are not negative. With negative numbers the new stick could be shorter than b, and the argument would break.

## 10. Follow-up questions the interviewer might ask

**"The pieces must appear along the stick in the given order."**
Then only neighbours can be joined, and joining the two shortest is no longer allowed. Let best(l, r) be the cheapest way to cut the piece that holds the targets l to r, and try every last cut: O(n³) time, or O(n²) with Knuth's optimization, and O(n²) space. This is [[cses-knuth-division|Knuth Division]].

**"One move may cut a stick into up to three parts for the same price."**
Join three at a time. For this to work out with full joins, the number of sticks must be odd, so add one stick of length 0 if it is even. Then join the three shortest until one is left. O(n log n) time, O(n) space. For up to k parts, pad with zeros until n − 1 is divisible by k − 1.

**"Print the cuts, not only the cost."**
Give every stick a number, and store for each joined stick the two it was made from. Then walk from the last joined stick downwards: each stored pair is one cut. O(n log n) time, O(n) space.

**"The lengths arrive sorted."**
Use the two queues: O(n) time, O(n) space, no heap.

**"No target may go through more than L cuts."**
This is Huffman coding with a length limit. The plain rule can build a tree that is too deep, as 1, 2, 4, 8 shows. The package-merge algorithm solves it in O(n · L) time after sorting. I would name it and not derive it on the spot.

**"New targets arrive and I want the cost after each one."**
The plan can change completely with one new stick, so I'd compute it again: O(n) per arrival with a sorted list and the two queues. I don't know a simple way to update the tree for arbitrary changes.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Cutting off the longest target first.** Example 2 then costs 15 + 10 + 6 + 3 = 34 and not 33 (verified). On `1 2 3 4` this rule gives 10 + 6 + 3 = 19, which is right, so the official example of that size does not reveal it.
- **Joining neighbours in input order.** Example 2 becomes 5 + 10 + 12 + 15 = 42 (verified).
- **Sorting once and joining from left to right.** The joined stick may have to wait behind longer ones. Leaving out the insertion in Approach 2 gives `34` for Example 2, while Example 1 still prints the right `13` (verified).
- **Cutting as evenly as possible.** `10 4` / `1 1 4 4` gives 20, and 18 is possible (verified).
- **Trusting the rule without a proof.** All the wrong rules above are right on some small input.

### Implementation mistakes

> [!MISTAKE] The total in an `int`
> With `int cost`, five sticks of length 200000000 print `-1894967296` instead of `2400000000` (verified). Both examples still pass.

- **Not putting the joined stick back.** Without `sticks.add(joined)`, Example 1 prints `5` and Example 2 prints `10` (verified).
- **A max-heap by accident.** With a reversed comparator, Example 1 prints `14` and Example 2 prints `50` (verified).
- **Looping while the heap is not empty.** The last stick has no partner: the second `poll()` returns `null`, and adding it throws a `NullPointerException`, even for n = 1 (verified).
- **Reading n before x.** The first line is "x n". With the two exchanged, the program for Example 1 expects 8 sticks and prints `69` (verified).
- **In the two-queue version, forgetting that the targets run out.** Without the check `s < sticks.length`, Example 1 ends with an `ArrayIndexOutOfBoundsException` (verified).

## 12. Pattern recognition

**The pattern:** repeatedly combine the two smallest items, where the result goes back into the pool. The cost of an item is its size times its depth in the tree of combinations. A min-heap runs it, and a swap argument proves it.

**Signals in the problem statement:**

- Splitting or merging costs the size of what you touch, and you choose the order.
- The parts are free: any two items may be combined.
- The operation is hard to plan forwards, but has few choices when read backwards.
- The best candidate changes after each step, so one sort is not enough.

**Related problems in this list:**

- [[nc-last-stone-weight|Last Stone Weight]]: the same loop of two polls and one push, with a max-heap and no optimization.
- [[cses-knuth-division|Knuth Division]]: the same costs with a fixed order, which turns a greedy problem into dynamic programming.
- [[nc-merge-k-sorted-lists|Merge k Sorted Lists]]: a heap that always holds the current candidates.
- [[cses-reading-books|Reading Books]] and [[cses-tasks-and-deadlines|Tasks and Deadlines]]: greedy rules with short swap proofs, where sorting once is enough.

**Takeaway:** when cutting costs the length of the piece, play the film backwards. Joins are easier to choose than cuts, and what is joined first is paid for most often.

## 13. 60-second revision card

**Key insight:** cuts read backwards are joins with the same cost. Each target is paid for once per level of the join tree, so the shortest sticks belong at the bottom.

**Invariant:** the heap holds the sticks that exist now. The cost so far plus the cheapest way to join them is the best total.

**Complexity:** O(n log n) time, O(n) space with a heap. After a sort, two queues need O(n).

**Code skeleton:**

```java title="Stick Divisions, min-heap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        in.nextToken();
        PriorityQueue<Integer> sticks = new PriorityQueue<>();
        for (int left = (int) in.nval; left > 0; left--) {
            in.nextToken();
            sticks.add((int) in.nval);
        }
        long cost = 0;
        while (sticks.size() > 1) {
            int joined = sticks.poll() + sticks.poll();
            cost += joined;
            sticks.add(joined);
        }
        System.out.println(cost);
    }
}
```

**Main traps:**

- The total needs `long`; one stick fits in an `int`.
- The joined stick goes back into the heap.
- Stop at one stick; n = 1 costs 0.
- The first number of the input is x, not n.

**What to say in one breath:** "Read backwards, each cut joins two sticks and costs their sum. A stick is paid for once per level of the join tree, so by a swap argument the two shortest can always be joined first at the bottom. After that it's the same problem with one stick less. A min-heap gives me the two shortest each round: O(n log n) time, O(n) space, with the total in a `long`."
