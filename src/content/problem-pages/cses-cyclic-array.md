---
problemId: cses-cyclic-array
title: Cyclic Array
source: cses
sourceUrl: https://cses.fi/problemset/task/1191
difficulty: hard
patterns: [additional, greedy, two-pointers, binary-lifting, functional-graphs]
relatedLessons: [a2-two-pointers, a10-heap-greedy, a4-cycle-detection, a13-powers-of-two, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have n positive numbers written around a circle. The last number and the first number are neighbours. Cut the circle into parts. Each part is a group of neighbouring numbers, every number belongs to exactly one part, and the sum of each part may be at most k. Print the smallest possible number of parts.

**Example 1** (the CSES example)

- Input: `8 5`, then `2 2 2 1 3 1 2 1`
- Output: `3`
- Why: the parts 2 + 2 + 1, 3 + 1 and 2 + 1 + 2 work. The last of them uses the final two numbers and the first one. Two parts can hold at most 2 · 5 = 10, but all numbers together are 14.

**Example 2** (an extra example)

- Input: `3 5`, then `2 5 3`
- Output: `2`
- Why: 5 needs a part of its own. The 3 at the end and the 2 at the beginning are neighbours, and together they are 5. Without the circle, three parts would be needed.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 and 1 ≤ k ≤ 10^18.
- No number is larger than k, so there is always a solution.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Without the circle this is a short exercise. The circle makes it hard, because nobody tells you where to begin.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve the version without a circle first: a row of numbers, cut into as few parts as possible.
3. Now take the circle `2 2 2 1 3 1 2 1` with k = 5. Begin at each of the 8 places and count the parts. Which results do you get?
4. Write the slow program that tries every beginning. How many steps does it need for n = 200,000?
5. Look for work that is done more than once, or for beginnings that you do not have to try.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know where one part begins. How long should this part be? Can it ever help to stop earlier than you must?

> [!HINT] Hint 2: the kind of tool you need
> For every place, work out how long the longest allowed part from there is. When you move the place by one, the end never moves back. So all these lengths together cost one walk with two markers. After that, a whole part is one step.

> [!HINT] Hint 3: almost the whole plan
> If everything fits into one part, print 1. Otherwise find the place whose longest part is the shortest of all, and call its length L. This part plus the number after it do not fit together. So in every solution, a part begins at one of the L places after this place. Try only these L beginnings, and jump from part to part. Every jump covers at least L places, so each round takes about n / L jumps.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 3, although beginning at the first number gives 4
- [ ] `2 5 3` with k = 5 gives 2
- [ ] If the sum of all numbers is at most k, I get 1, and the program ends
- [ ] 200,000 ones with k = 1 are fast and give 200000
- [ ] I can say why I may skip most beginnings

## 3. Interview script: understand the problem (≈5 min)

**Me:** The numbers are on a circle, and I cut the circle into parts with a sum of at most k. If I make one part only, does it contain the whole circle?

**Interviewer:** Yes. If everything fits, the answer is 1.

**Me:** The numbers are all positive. That's helpful: adding one more number always makes a part heavier. Let me first think about a row instead of a circle. I'd put numbers into a part until the next one doesn't fit, and then begin a new part.

**Interviewer:** Fine. What changes on the circle?

**Me:** I don't know where to begin. Let me take the example with k = 5 and begin at the first number.

```text
place     0  1  2  3  4  5  6  7
value     2  2  2  1  3  1  2  1

begin at 0:  [2  2][2  1][3  1][2  1]                 4 parts
begin at 1:      [2  2  1][3  1][2  1  2]             3 parts
                                       ^ this is place 0 again
```

**Me:** So the beginning matters: 4 parts from place 0, and 3 parts from place 1. In the first picture, the parts [2 2] and [2 1] both have some room left, but the cut in front of place 0 is a bad one.

**Interviewer:** Could you have two parts?

**Me:** No. All numbers together are 14, and two parts hold at most 10. So 3 is the best.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Trying each beginning with n steps is up to 4 · 10^10 steps. I need about n or n · log n. |
| 1 ≤ x_i ≤ 10^9 | All numbers together can be 2 · 10^14, so sums need `long`. All numbers are positive, so a longer part is always heavier. |
| 1 ≤ k ≤ 10^18 | k needs `long` as well. It can be much larger than the sum of the whole circle. |
| No value is larger than k | Every number fits into a part. The answer is at most n. |
| Time limit 1 s | Reading 200,000 numbers must be fast too. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One part may contain the whole circle | I check first whether everything fits. Otherwise my part would grow around the circle without an end. |
| Every number is in exactly one part | The parts together have exactly n numbers, so I count covered places up to n. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I only print the number of parts, not the cuts | The cuts could be stored on the way. I say how in the follow-ups. |
| The second line holds all n numbers | I read it as one line and split it. |

### Edge cases I will keep in mind

- One number: n = 1.
- Everything fits exactly: the total is k.
- The total is one more than k. Then the answer is 2.
- The best cut is not at the ends of the input: `2 5 3` with k = 5.
- Every number needs its own part: 200,000 ones with k = 1.
- Very large sums: 200,000 numbers of 10^9.

## 4. Think out loud: from first idea to best solution

> "For a fixed beginning, the greedy way is right: fill each part as far as possible. So the slow solution tries all n beginnings. Its walk goes over the same numbers again and again. I can precompute how far a part reaches from each place. Then a part is one jump, and many jumps can be combined into longer ones. And in the end I ask whether I need all n beginnings. I don't: the shortest full part tells me where to look."

### Approach 1: Try every beginning (too slow)

#### What I say out loud

> "I choose a place and say: a part begins here. From there I go once around the circle. I put numbers into the current part as long as the sum stays at most k. When a number doesn't fit, I cut in front of it. I do this for every place and keep the smallest count."

#### Intuition

A rule that always takes as much as possible is called **greedy**. The lesson [[a10-heap-greedy|Heap + Greedy]] has more examples. Here greedy works for a fixed beginning. If I stop a part early, the next part has to take over numbers that would have fitted. That never helps.

The rule says nothing about the beginning itself. So all places are tried.

#### Algorithm

1. For each place `start` from 0 to n − 1: begin with one empty part.
2. Look at n numbers in a row, beginning at `start`. After place n − 1 comes place 0. In Java this is `(start + step) % n`.
3. If the number does not fit into the current part, count a new part and begin it with this number.
4. Print the smallest count of all beginnings.

#### Why it is correct

**For one beginning, greedy is best.** Compare greedy with any other division that has a cut at the same beginning. The first greedy part ends at the same place or later, because it is as long as possible. Suppose greedy is not behind after i parts. Then its next part begins at the same place or later. The next part of the other division, without the numbers that greedy has already covered, still fits into the sum k. So greedy is not behind after i + 1 parts either. When the other division has gone all the way around, greedy has too.

**All divisions are covered.** Every division has a cut in front of some place, and this place is one of the beginnings. For the division with one part, any place will do.

#### Dry run

The CSES example, k = 5. First the beginning at place 1, step by step.

| Place | Number | Sum before | Fits? | Parts |
|---|---|---|---|---|
| 1 | 2 | 0 | yes | 1 |
| 2 | 2 | 2 | yes | 1 |
| 3 | 1 | 4 | yes, the sum is now 5 | 1 |
| 4 | 3 | 5 | no, 8 > 5, so cut | 2 |
| 5 | 1 | 3 | yes | 2 |
| 6 | 2 | 4 | no, 6 > 5, so cut | 3 |
| 7 | 1 | 2 | yes | 3 |
| 0 | 2 | 3 | yes, the sum is now 5 | 3 |

Then the results of all beginnings.

| Beginning | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 |
|---|---|---|---|---|---|---|---|---|
| Parts | 4 | 3 | 4 | 3 | 3 | 4 | 3 | 4 |

It prints `3`. Notice that there are only two different results, 3 and 4. That is no accident, and section 9 explains it.

#### Java code

```java title="Approach 1: try every beginning (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        long k = Long.parseLong(line.nextToken());
        long[] x = new long[n];
        line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(line.nextToken());

        int best = n;                                       // every element alone is always allowed
        for (int start = 0; start < n; start++) {
            best = Math.min(best, partsFrom(start, x, k));
        }
        System.out.println(best);
    }

    /** Goes once around the circle from start and makes each part as long as possible. */
    static int partsFrom(int start, long[] x, long k) {
        int n = x.length, parts = 1;
        long sum = 0;
        for (int step = 0; step < n; step++) {
            long value = x[(start + step) % n];             // after the last element comes the first
            if (sum + value > k) {                          // it does not fit: cut in front of it
                parts++;
                sum = 0;
            }
            sum += value;
        }
        return parts;
    }
}
```

The input line can have more than two million characters. `BufferedReader` with `StringTokenizer` reads it quickly. `Scanner` would be slow here.

#### Time complexity

**O(n²).** There are n beginnings, and each one looks at n numbers. For n = 200,000 that is 4 · 10^10 steps. At a rough 10^8 simple steps per second, this takes more than six minutes.

#### Space complexity

**O(n)** for the numbers, and O(1) besides them.

#### The bridge to the next approach

> "Where is repeated work? A part that begins at place 4 is built again for every beginning whose walk comes to place 4. But the part is always the same. So I can compute once, for each place, where its longest part ends. Then a part is one jump. With k = 1 and all ones there are still n jumps for each beginning, so that alone is not enough. But if I know where one jump leads, I also know where two jumps lead, and four, and eight."

### Approach 2: Jump over 1, 2, 4, 8, … parts at once

#### What I say out loud

> "To get rid of the circle, I write the numbers twice, one copy after the other. A round that begins at place i ends at place i + n. For each place I compute where the longest part from there ends, with two pointers. Then I build a table: where am I after 2^j parts? For each beginning, I take the longest jumps first, as long as I stay inside the round."

#### Intuition

**The end moves only forward.** Let `end` be the first place that no longer fits into the part from i. If I remove the number at place i, the rest still fits. So the end for i + 1 is the same or further right. Two markers that only move right are called **two pointers** ([[a2-two-pointers|lesson]]).

```text
place     0  1  2  3  4  5  6  7 | 8  9 10 11 12 13 14 15
value     2  2  2  1  3  1  2  1 | 2  2  2  1  3  1  2  1

from 0    [2  2]                         end 2
from 1       [2  2  1]                   end 4
from 2          [2  1]                   end 4
from 3             [1  3  1]             end 6
from 4                [3  1]             end 6
from 5                   [1  2  1]       end 8
```

Notice the ends: 2, 4, 4, 6, 6, 8. They never go back.

**Combining jumps.** Store for each place where 1, 2, 4, 8, … parts lead. A jump over 4 parts is a jump over 2 parts, followed by another jump over 2 parts. This technique is called **binary lifting**. [[cses-company-queries-i|Company Queries I]] teaches it from the beginning, for a tree. There, one step goes from an employee to the boss. Here, one step goes from the start of a part to the start of the next part.

#### Algorithm

1. Compute `jump[0][i]`, the end of the longest part from i, for the places 0 to 2n − 1 of the doubled array. The place 2n leads to itself.
2. For j = 1 to 17: `jump[j][i] = jump[j - 1][jump[j - 1][i]]`.
3. For each beginning `start`, go from j = 17 down to 0. If the jump ends before `start + n`, take it and add 2^j parts.
4. Add 1 for the last part, which completes the round. Print the smallest result.

#### Why it is correct

**The table:** row 0 is right, since the two pointers stop at the first number that does not fit. If row j − 1 is right, two of its jumps are 2^j parts, so row j is right.

**The end of the doubled array:** a part that would go beyond place 2n is cut off there. This does no harm. For `start` < n the round ends at `start + n` < 2n. A cut-off jump ends at 2n, so the test "before `start + n`" gives the same answer as for the full jump.

**The search:** let p be the largest number of parts after which I am still before `start + n`. More parts lead further, never back. Taking the longest possible jump first finds the binary digits of p, from the highest to the lowest. One more part reaches `start + n` or goes over it. So the greedy division has p + 1 parts. And p is at most n − 1 = 199,999, which is less than 2^18 = 262,144. So 18 rows are enough.

#### Dry run

The first rows for the example. The columns 9 to 16 belong to the second copy.

| i | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 part | 2 | 4 | 4 | 6 | 6 | 8 | 9 | 10 | 10 | 12 | 12 | 14 | 14 | 16 | 16 | 16 | 16 |
| 2 parts | 4 | 6 | 6 | 9 | 9 | 10 | 12 | 12 | 12 | 14 | 14 | 16 | 16 | 16 | 16 | 16 | 16 |
| 4 parts | 9 | 12 | 12 | 14 | 14 | 14 | 16 | 16 | 16 | 16 | 16 | 16 | 16 | 16 | 16 | 16 | 16 |

One entry in detail: 2 parts from place 3. The first part leads to 6, and the part from 6 leads to 9. So the entry is 9.

| Beginning | Round ends at | 4 parts | 2 parts | 1 part | Total |
|---|---|---|---|---|---|
| 0 | 8 | 9, too far | 4, go to 4 | 6, go to 6 | 2 + 1 + 1 = 4 |
| 1 | 9 | 12, too far | 6, go to 6 | 9, too far | 2 + 1 = 3 |
| 2 | 10 | 12, too far | 6, go to 6 | 9, go to 9 | 2 + 1 + 1 = 4 |
| 3 | 11 | 14, too far | 9, go to 9 | 12, too far | 2 + 1 = 3 |

"Too far" includes landing exactly on the end of the round. For the beginning 1, the last jump leads exactly to 9. This part is the one that I add at the end.

The beginnings 4 to 7 give 3, 4, 3 and 4. The program prints `3`.

#### Java code

```java title="Approach 2: jump over 1, 2, 4, 8, ... parts at once"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any answer

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        long k = Long.parseLong(line.nextToken());
        long[] x = new long[n];
        line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) x[i] = Long.parseLong(line.nextToken());

        int[][] jump = new int[LEVELS][];                   // jump[j][i] = where 2^j parts from i end
        jump[0] = firstJumps(x, k);
        for (int j = 1; j < LEVELS; j++) {
            jump[j] = new int[2 * n + 1];
            for (int i = 0; i <= 2 * n; i++) jump[j][i] = jump[j - 1][jump[j - 1][i]];
        }

        int best = n;
        for (int start = 0; start < n; start++) {
            int at = start, parts = 1;                      // 1 for the part that completes the round
            for (int j = LEVELS - 1; j >= 0; j--) {
                if (jump[j][at] < start + n) {              // still inside the round: take the jump
                    at = jump[j][at];
                    parts += 1 << j;
                }
            }
            best = Math.min(best, parts);
        }
        System.out.println(best);
    }

    /** For each i in the doubled array: the first position that does not fit into the part from i. */
    static int[] firstJumps(long[] x, long k) {
        int n = x.length, end = 0;
        int[] next = new int[2 * n + 1];
        long sum = 0;                                       // sum of the positions i .. end - 1
        for (int i = 0; i < 2 * n; i++) {
            while (end < 2 * n && sum + x[end % n] <= k) sum += x[end++ % n];
            next[i] = end;
            sum -= x[i % n];
        }
        next[2 * n] = 2 * n;                                // the end leads to itself
        return next;
    }
}
```

`1 << j` is the number 2^j, written in Java as a 1 that is moved j binary places to the left.

#### Time complexity

**O(n · log n).** The two pointers together take at most 4n steps, because each of them only moves forward through 2n places. The table has 18 rows with 400,001 entries, about 7.2 million. The search looks at 18 rows for each of the 200,000 beginnings, 3.6 million steps. At a rough 10^8 simple steps per second, this is well below one second.

#### Space complexity

**O(n · log n)**: 18 · 400,001 numbers of 4 bytes, about 29 MB.

#### The bridge to the next approach

> "This is fast enough. But I still try all n beginnings, and that's why I need the table. Do I need all of them? A beginning is useful if some best division has a cut there. Look at any place i and its longest part. This part and the next number together are too heavy. So no division can have all of them in one part. There must be a cut somewhere among them. That gives me a short list of places, and one of them is right."

### Approach 3: Try only the places after the shortest full part (recommended)

#### What I say out loud

> "If everything fits, the answer is 1. Otherwise I compute for each place the length of its longest part. I take the place with the smallest length, L. Its part and the number after it are too heavy for one part, so every division begins a new part at one of the next L places. I try only those. Each jump covers at least L places, so one round has about n / L jumps. L rounds with n / L jumps are about n jumps in total."

#### Intuition

In the example the lengths are:

```text
place      0  1  2  3  4  5  6  7
value      2  2  2  1  3  1  2  1
length     2  3  2  3  2  3  3  3
           ^ shortest, L = 2

place 0, its full part and the number after it:

           [2  2  2]        sum 6 > 5, so there is a cut inside
              |  |
              |  +-- cut here: a part begins at place 2
              +----- cut here: a part begins at place 1
```

Notice what this says: **every** division with k = 5 has a part that begins at place 1 or at place 2. It doesn't matter how the rest looks. So a best division has one there too, and two rounds are enough.

This is true for the longest part of any place. Why do I choose the shortest one? For two reasons, and they fit together:

- A short part gives few beginnings to try: L of them.
- If even the shortest full part has the length L, all jumps have at least the length L. So a round needs few jumps.

If parts are short, a round is long, but there are few rounds. If parts are long, there are many rounds, but each one is short.

#### Algorithm

1. Add up all numbers. If the total is at most k, print 1.
2. Compute `len[i]`, the length of the longest part from i, with two pointers. Remember the place `shortest` with the smallest length L.
3. For d = 1 to L: begin at the place `shortest + d`, taken around the circle. Jump by `len` until n places are covered, and count the jumps.
4. Print the smallest count.

#### Why it is correct

**One of the L beginnings is right.** Let s be the place `shortest`. The numbers at the places s, s + 1, …, s + L have a sum larger than k. That is because the longest part from s has only L numbers. Take a best division. If no part of it began at one of the places s + 1 to s + L, then all these L + 1 numbers would be in the same part. But they are too heavy. So some part begins at one of these places. Approach 1 has shown that greedy from this place needs no more parts than the best division.

**No result is too small.** Each round builds a real division: all jumps have an allowed sum. The last jump may cover some places a second time. Then the last part is made shorter, which only makes it lighter.

**The case "everything fits" must be separate.** If the total is larger than k, no part can contain the whole circle. So every length is at most n − 1, and the two pointers stop. If the total is at most k, the end would run around the circle again and again.

**The 25-second version to say to the interviewer:**

> "From a fixed beginning, the longest possible parts are best. I compute the length of the longest part from each place with two pointers. The shortest of them has length L. This part plus one more number is too heavy, so every division has a cut at one of the next L places. I try these L places. Every jump covers at least L numbers, so a round takes about n over L jumps. In total that is fewer than 2n jumps."

#### Dry run

First the two pointers. `end` is the first place that does not fit. It is counted on past the end of the array, so 9 means place 1 in the second round.

| i | `end` after the loop | Sum of the part | `len[i]` | `shortest` |
|---|---|---|---|---|
| 0 | 2 | 2 + 2 = 4 | 2 | 0 |
| 1 | 4 | 2 + 2 + 1 = 5 | 3 | 0 |
| 2 | 4 | 2 + 1 = 3 | 2 | 0, since 2 is not smaller |
| 3 | 6 | 1 + 3 + 1 = 5 | 3 | 0 |
| 4 | 6 | 3 + 1 = 4 | 2 | 0 |
| 5 | 8 | 1 + 2 + 1 = 4 | 3 | 0 |
| 6 | 9 | 2 + 1 + 2 = 5 | 3 | 0 |
| 7 | 10 | 1 + 2 + 2 = 5 | 3 | 0 |

L = 2, so the beginnings are the places 1 and 2.

| d | Place | Jump | `covered` after | Parts | What happened |
|---|---|---|---|---|---|
| 1 | 1 | 3 | 3 | 1 | 2 + 2 + 1 |
| | 4 | 2 | 5 | 2 | 3 + 1 |
| | 6 | 3 | 8 | 3 | 2 + 1 + 2, the round is complete, best = 3 |
| 2 | 2 | 2 | 2 | 1 | 2 + 1 |
| | 4 | 2 | 4 | 2 | 3 + 1 |
| | 6 | 3 | 7 | 3 | one number is still missing |
| | 1 | 3 | 10 | 4 | past the end, best stays 3 |

It prints `3`.

#### Java code

```java title="Approach 3: try only the places after the shortest full part (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        long k = Long.parseLong(line.nextToken());
        long[] x = new long[n];
        long total = 0;
        line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) total += x[i] = Long.parseLong(line.nextToken());
        System.out.println(total <= k ? 1 : fewestParts(x, k));
    }

    /** Needs a total above k, so that no part goes all the way around. */
    static int fewestParts(long[] x, long k) {
        int n = x.length;
        int[] len = new int[n];                             // len[i] = length of the longest part from i
        long sum = 0;                                       // sum of the positions i .. end - 1
        int shortest = 0;
        for (int i = 0, end = 0; i < n; i++) {
            while (sum + x[end % n] <= k) sum += x[end++ % n];
            len[i] = end - i;
            sum -= x[i];
            if (len[i] < len[shortest]) shortest = i;
        }

        int best = n;
        for (int d = 1; d <= len[shortest]; d++) {          // one of these positions starts a part
            int at = (shortest + d) % n, parts = 0;
            for (int covered = 0; covered < n; parts++) {
                covered += len[at];
                at = (at + len[at]) % n;
            }
            best = Math.min(best, parts);
        }
        return best;
    }
}
```

#### Time complexity

**O(n).** Reading and adding take n steps. In the two pointers, `i` makes n steps and `end` makes fewer than 2n steps.

Now the rounds. There are L of them. Every jump covers at least L places, so a round has at most n / L jumps, rounded up. That is less than n / L + 1. Together: L · (n / L + 1) = n + L, which is less than 2n.

I counted the jumps for n = 200,000. With all ones and k = 1 it was 200,000 jumps. With random numbers up to 10^9 and k = 2 · 10^10, the shortest part had 27 numbers, and it took 136,943 jumps. So even the longest run has only a few hundred thousand steps after reading.

No correct program can be faster in general: if it skipped a number, this number could be large enough to need one more part. So reading all n numbers is necessary, and O(n) is optimal.

#### Space complexity

**O(n)**: the numbers as `long` take 1.6 MB, the lengths as `int` take 0.8 MB.

#### The bridge to the next approach

> "This is the answer I'd give. There's another linear solution that needs no search for a shortest part. It sees the jumps as arrows between places. Each place has exactly one arrow out, so if I follow the arrows long enough, I must end in a loop. It turns out that every place on such a loop is a best beginning."

### Alternative: Follow the jumps until they repeat

#### What I say out loud

> "Each place has one jump to the next place. I start anywhere and make n jumps. There are only n places, so by then I'm surely on a loop. From this place I count the parts of one round. That's the answer."

#### Intuition

Draw an arrow from each place to the start of the next part. A graph in which each node has exactly one arrow out is called a **functional graph** or successor graph. [[cses-planets-queries-i|Planets Queries I]] shows what such graphs look like: one or more circles, and chains that lead into them.

```mermaid title="The arrow from each place to the start of the next part"
flowchart LR
    P3((3)) --> P6((6))
    P5((5)) --> P0((0)) --> P2((2)) --> P4((4))
    P7((7)) --> P2
    P1((1)) --> P4
    P4 --> P6
    P6 --> P1
```

Notice the circle 1 → 4 → 6 → 1. Its jumps have the lengths 3, 2 and 3, together 8. So this circle goes around the array exactly once, with 3 parts. The places 0, 2, 5 and 7 give 4 parts, and none of them is on the circle. Place 3 is a good beginning although it isn't on the circle. So the circle doesn't contain all best places. But everything on it is good.

#### Algorithm

1. If the total is at most k, print 1.
2. Compute `len[i]` with two pointers, as before.
3. Begin at place 0 and make n jumps.
4. From the place where you are, count the jumps until n places are covered. Print the count.

#### Why it is correct

**After n jumps I am on a circle.** The walk visited n + 1 places, and there are only n. So one place came twice, and from its first visit on, the walk goes round in a circle.

**Every place on a circle is a best beginning.** Think of two runners on an endless line where the array is repeated for ever. Each move of a runner is one jump. Two facts:

- **Nobody overtakes.** If one runner is behind another or beside them, this is still true after both have jumped once. The reason is that the ends of the longest parts never go back.
- Let m be the smallest number of parts, and let s be a best beginning. The runner from s covers at least one full round, n places, with every m jumps. Since nobody overtakes, this stays true for each further group of m jumps.

Now suppose a runner x on a circle does **not** cover n places with m jumps. Call m jumps a "lap", and compare x with a pace of exactly n places per lap. After the first lap, x is behind this pace. By "nobody overtakes", x never catches up again. As x is on a circle, the same jumps come again and again, so x loses at least one more place each time the pattern repeats. After enough repetitions, x is more than n places behind the pace.

But the runner from s is never behind the pace. And there is a copy of s less than n places behind the place where x began. The runner from this copy never falls behind its own pace, so it would have to overtake x. That is impossible. So x covers a full round with m jumps, and the count from x is m.

#### Dry run

| Part of the program | What happens |
|---|---|
| 8 jumps from place 0 | 0 → 2 → 4 → 6 → 1 → 4 → 6 → 1 → 4 |
| count from place 4 | jump 2, covered 2, parts 1 |
| place 6 | jump 3, covered 5, parts 2 |
| place 1 | jump 3, covered 8, parts 3 |

It prints `3`. The walk was on the circle after two jumps. The other jumps do no harm.

#### Java code

```java title="Alternative: follow the jumps until they repeat"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        long k = Long.parseLong(line.nextToken());
        long[] x = new long[n];
        long total = 0;
        line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) total += x[i] = Long.parseLong(line.nextToken());
        System.out.println(total <= k ? 1 : partsOnCycle(x, k));
    }

    /** Needs a total above k, so that no part goes all the way around. */
    static int partsOnCycle(long[] x, long k) {
        int n = x.length;
        int[] len = new int[n];                             // len[i] = length of the longest part from i
        long sum = 0;
        for (int i = 0, end = 0; i < n; i++) {
            while (sum + x[end % n] <= k) sum += x[end++ % n];
            len[i] = end - i;
            sum -= x[i];
        }

        int at = 0;
        for (int step = 0; step < n; step++) at = (at + len[at]) % n;   // now surely on a cycle
        int parts = 0;
        for (int covered = 0; covered < n; parts++) {       // one round from there
            covered += len[at];
            at = (at + len[at]) % n;
        }
        return parts;
    }
}
```

#### Time complexity

**O(n).** Fewer than 3n steps for the two pointers, exactly n jumps to reach a circle, and at most n more to count.

#### Space complexity

**O(n)** for the numbers and the lengths.

## 5. Comparison table

n = how many numbers there are. The value of k has no influence on the bounds. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every beginning | O(n²) | O(n²) | O(1) besides the numbers |
| 2. Jump over 1, 2, 4, … parts | O(n · log n) | O(n · log n) | O(n · log n), about 29 MB |
| 3. Places after the shortest full part | O(n) | O(n) | O(n) |
| Alternative: follow the jumps | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every beginning | Short, and the greedy rule is easy to see | 4 · 10^10 steps for the largest input | As a first step, and as a reference for tests |
| 2. Jump over 1, 2, 4, … parts | Gives the exact count for every beginning | More memory, more indices, a doubled array | If you are asked for many beginnings or parts of the circle |
| 3. Places after the shortest full part | Linear, with a short proof | One must see why L beginnings are enough | The answer in an interview |
| Alternative: follow the jumps | The shortest fast code | The proof is hard to give under pressure | If you know functional graphs well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say Approach 1 first, because it contains the greedy rule. Then explain why only a few beginnings matter.

**Is it optimal?** Yes. It takes O(n) time, and in the worst case a correct program has to read all numbers.

**When another one is better in practice:** Approach 2, if you need the number of parts for every beginning, or for many different sections of the array. It is also a good answer if you do not find the argument about the shortest part. It is fast enough for the limits here.

**Where to stop:** after Approach 3. The alternative is a nice remark, but it does not improve the bounds.

## 7. Interview script: code it and test it

### What I say while coding

> "k is up to 10^18, so I read it with `Long.parseLong`. The sums are `long` as well."

> "First the total. If it's at most k, I print 1 and stop. The rest of the program relies on the total being larger than k."

> "`end` runs on past n, and I use `end % n` only when I read a number. So the length of the part is `end - i`, without a special case for the circle."

> "Before I move to the next i, I subtract `x[i]`. The part is never empty, because no number is larger than k."

> "d goes from 1 to L, with L included. The cut can be directly behind the full part."

> "I count covered places, not the position. That tells me when a round is complete, wherever I began."

### Testing out loud

**A normal case, the CSES example:** the lengths are 2, 3, 2, 3, 2, 3, 3, 3. The shortest is at place 0. From place 1: 3 + 2 + 3 = 8, three parts. From place 2: 2 + 2 + 3 + 3 = 10, four parts. It prints `3`. Correct.

**One number, `1 7` and `7`:** the total 7 is at most 7. It prints `1`. Correct.

**Everything fits exactly, `1 2 3 4` with k = 10:** the total is 10. It prints `1`. Correct.

**One more than k, `1 2 3 4` with k = 9:** all lengths are 3, so L = 3 and the beginnings are 1, 2 and 3. Each of them covers 3 and then 6 places. It prints `2`. Correct.

**The best cut is inside, `2 5 3` with k = 5:** the lengths are 1, 1, 2. The shortest is at place 0, with L = 1. So there is only one beginning, place 1. The part [5] covers 1 place, the part [3 2] covers 3. It prints `2`. Correct.

**Every number alone, 200,000 ones with k = 1:** L is 1. One round with 200,000 jumps. It prints `200000`. For six ones it prints `6` in the same way. Correct.

**Very large sums:** 200,000 times 10^9 is 2 · 10^14. With k = 199,999,999,999,999, one less than the total, it prints `2`. With k equal to the total it prints `1`. Correct.

**Official tests:** the site stores 12 of the CSES tests, with n up to 10. All four programs pass them. The large cases come from my own tests. There I build an array from parts with the sum exactly k and rotate it, so that I know the answer.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Circle, one part for everything, positive numbers |
| Slow solution | 5 min | Greedy for one beginning, n² steps |
| Better idea | 12 min | Lengths with two pointers, which beginnings matter |
| Code | 8 min | Total, lengths, rounds |
| Test | 5 min | Example, `2 5 3`, total equal to k |
| Challenges and follow-ups | 8 min | Why greedy, why L places, why linear |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "this full part and the next number are too heavy, so there is a cut among them". Everything else follows from it.

**If you get stuck:**

1. Say the greedy rule for a row without a circle, and write that. It is a part of every solution.
2. If you can't get rid of the n beginnings, go to Approach 2. "I store where 2^j parts lead" is a standard step, and it is fast enough.
3. If the result is one too large, look at your beginnings. A wrong beginning costs one part at most, so this is the typical sign.

## 9. Interviewer challenges

### About the greedy rule

#### Why is it right to make each part as long as possible? Couldn't a shorter part help later?

**What they are testing:** whether you can give a reason for a greedy step.

**How to reason:** compare with any other division from the same beginning. Who is further ahead after each part?

**What I say:** "Greedy is never behind. After the first part this is true, since greedy takes the longest one. If it's true after i parts, then the next part of the other division ends somewhere. Greedy begins at the same place or later, so it has fewer numbers to take to get there, and these are lighter. So it gets at least as far. When the other division is around the circle, greedy is too."

**Nuance:** this uses that all numbers are positive. With negative numbers, a longer part can be lighter, and a part that is too heavy can become allowed again. Then the rule fails.

#### How bad is the result if you begin at place 0 and don't care?

**What they are testing:** whether you understand how much the beginning matters.

**How to reason:** follow the first greedy part from place 0. How does its end compare with the next cut of a best division?

**What I say:** "At most one part too many. Take a best division with m parts. Place 0 lies in one of its parts, and this part ends at some place c. My first part from 0 reaches at least c. From there on I'm never behind the best division that begins at c. So after m more parts I have gone around. That's m + 1 in total. In the example it's 4 instead of 3."

**Nuance:** this explains why Approach 1 showed only the results 3 and 4. It also means that "begin at place 0" is a good estimate if one part more is acceptable.

### About the speed

#### You have two nested loops in the last step. Why is this not quadratic?

**What they are testing:** whether you can bound two loops together.

**How to reason:** how many rounds are there, and how many jumps can a round have? Both depend on L.

**What I say:** "There are L rounds. Every jump has at least the length L, because L is the smallest length. So a round has at most n / L jumps, rounded up. Multiplied, that's less than n + L. If L is large, I have many rounds but each one is short."

**Nuance:** this works only with the shortest part. If I took the part from place 0, the result would still be right, but the bound would not hold. For example, place 0 could have 100,000 ones behind it, and the other half of the array could consist of numbers that each need their own part. Then 100,000 rounds would have about 100,000 jumps each.

#### What happens in your two pointers if the total is at most k?

**What they are testing:** whether you know why the first check is there.

**How to reason:** when does the inner `while` stop?

**What I say:** "It stops when the next number doesn't fit. If the whole circle fits, `end` goes around once and continues, adding the same numbers again. For `1 2 3 4` with k = 10^18 I stopped the program after a million steps, and it was still running. With the check before it, a part never contains the whole circle."

**Nuance:** one could stop at a length of n as well. The doubled array in Approach 2 does something similar: there `end` stops at 2n, so no special case is needed.

## 10. Follow-up questions the interviewer might ask

**"Print the parts, not only their number."**
Remember the best beginning in the loop over d. At the end, walk one round from there and print each place where a part begins. The last part ends where the first one begins. O(n) time, O(n) space.

**"What if the numbers are in a row, not on a circle?"**
Then the beginning is fixed, and one greedy pass is enough. O(n) time, O(1) space besides the input. That is the inner loop of Approach 1.

**"Now the number of parts is given. Make the largest sum as small as possible."**
Turn the question around and search for k. For a fixed k, this problem gives the smallest number of parts, and a larger k never needs more parts. So use binary search over k. O(n · log S) time, where S is the sum of all numbers. For a row this is [[cses-array-division|Array Division]].

**"Answer many questions: how many parts does the section from a to b need?"**
Build the table of Approach 2 for the array. For each question, begin at a and take the longest jumps first, as long as you don't leave the section. O(n · log n) preparation, O(log n) for each question, O(n · log n) space.

**"The numbers may also be 0 or negative."**
Zeros are harmless: they always fit. The parts may only get longer. With negative numbers the greedy rule fails, and so do the two pointers. For a row, a table of the best count for each prefix with a search structure over prefix sums is possible in O(n · log n). The circle needs another idea on top. I would say that this is a different problem.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Beginning at place 0 only.** The CSES example gives `4` instead of `3`, and `2 5 3` with k = 5 gives `3` instead of `2` (verified).
- **Printing the total divided by k, rounded up.** This is only a lower bound. For `4 8 8` with k = 10 it is 2, but no two of these numbers fit together, so the answer is 3.
- **Beginning at the largest number.** It sounds natural, but nothing forces a cut in front of it. For `5 2 7 4` with k = 10, the beginning at 7 gives 3 parts: [7], [4 5], [2] (verified). The best division has 2 parts, [2 7] and [4 5].
- **Trying the places after the longest part.** The result is right, but the number of jumps can become quadratic. The bound needs the shortest one.

### Implementation mistakes

> [!MISTAKE] Leaving out the last of the L places
> With `d < len[shortest]` instead of `<=`, the cut directly behind the full part is never tried. `3 2 9` with k = 10 then gives `3` instead of `2` (verified). The CSES example still gives the right answer, so it does not show the mistake. Beginning with d = 0 and stopping at L − 1 gives the same wrong `3`.

- **No check for "everything fits".** The two pointers run around the circle without an end.
- **`int` for the sum.** For four numbers of 10^9 with k = 3 · 10^9, the sum overflows and becomes negative. The program prints `1` instead of `2` (verified).
- **`Integer.parseInt` for k.** It throws a `NumberFormatException` as soon as k is larger than 2,147,483,647.
- **`>=` instead of `>` in "does not fit".** A sum of exactly k is allowed. The CSES example then gives `4` (verified).
- **17 rows in Approach 2.** Then at most 131,072 parts can be counted. 200,000 ones with k = 1 give `131072` instead of `200000` (verified).
- **`<=` in the search of Approach 2.** If a jump lands exactly on the end of the round, the round is complete. With `<=`, one part too many is counted: `2 5 3` with k = 5 gives `3` instead of `2` (verified).

## 12. Pattern recognition

**The pattern:** greedy jumps on a circle. Each place has one next place, so a whole part becomes one step. Then either combine the steps, or show that few beginnings are enough.

**Signals in the problem statement:**

- "Cyclic", "circular", "the last and the first are neighbours": the beginning is unknown.
- "As few parts as possible" with an upper limit for each part, and only positive numbers.
- The version without a circle has a short greedy solution.
- From each place there is exactly one sensible next place.

**Related problems in this list:**

- [[cses-array-division|Array Division]]: the same greedy count in a row, inside a binary search.
- [[cses-company-queries-i|Company Queries I]]: the jumps of length 1, 2, 4, … on a tree.
- [[cses-planets-queries-i|Planets Queries I]]: the same kind of arrows, given directly in the input.
- [[cses-planets-cycles|Planets Cycles]]: how long such a walk takes until it repeats.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: another array on a circle, solved without trying all beginnings.

**Takeaway:** on a circle, look for a small place where every solution must have a cut. Try only this place.

## 13. 60-second revision card

**Key insight:** the longest part from a place, plus the next number, is too heavy. So every division has a cut among the L places after it. Choose the place where L is smallest.

**Invariant:** in the two pointers, `sum` is the sum of the places i to `end − 1`, and it is never larger than k.

**Complexity:** O(n) time, with fewer than 2n jumps. O(n) space.

**Code skeleton:**

```java title="Cyclic Array, compact"
import java.io.*;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer line = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(line.nextToken());
        long k = Long.parseLong(line.nextToken()), total = 0, sum = 0;
        long[] x = new long[n];
        line = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) total += x[i] = Long.parseLong(line.nextToken());
        int best = total <= k ? 1 : n, shortest = 0;
        int[] len = new int[n];
        for (int i = 0, end = 0; i < n && total > k; i++) {
            while (sum + x[end % n] <= k) sum += x[end++ % n];
            len[i] = end - i;
            sum -= x[i];
            if (len[i] < len[shortest]) shortest = i;
        }
        for (int d = 1; d <= len[shortest]; d++) {          // no round if everything fits
            int at = (shortest + d) % n, parts = 0;
            for (int covered = 0; covered < n; parts++) {
                covered += len[at];
                at = (at + len[at]) % n;
            }
            best = Math.min(best, parts);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- Print 1 first if the total is at most k.
- d runs from 1 to L, with L included.
- `long` for k and for the sums.
- A sum equal to k is allowed.

**What to say in one breath:** "From a fixed beginning I make each part as long as possible. Two pointers give me the longest part from every place. The shortest one has L numbers, and with one more number it is too heavy, so every division has a cut at one of the next L places. I try these L places. Each jump covers at least L numbers, so it is fewer than 2n jumps in total."
