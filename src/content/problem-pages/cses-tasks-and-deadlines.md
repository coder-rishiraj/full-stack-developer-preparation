---
problemId: cses-tasks-and-deadlines
title: Tasks and Deadlines
source: cses
sourceUrl: https://cses.fi/problemset/task/1630
difficulty: easy
patterns: [sorting-searching, greedy, sorting]
relatedLessons: [a10-sorting-greedy, a10-local-vs-global, a3-comparator-sorting, a11-bitmask-dp, a9-permutations]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You have n tasks and work on them one after another, starting at time 0. Each task has a duration a and a deadline d. If you finish a task at time f, you get the reward d − f. The reward is negative if you finish after the deadline. You must do every task. Choose the order so that the sum of all rewards is as large as possible, and print this sum.

**Example 1** (the CSES example)

- Input: `3` / `6 10` / `8 15` / `5 12`
- Output: `2`
- Why: do the third task first. It finishes at 5 and gives 12 − 5 = 7. The first task finishes at 11 and gives 10 − 11 = −1. The second one finishes at 19 and gives 15 − 19 = −4. Together that is 2.

**Example 2** (an extra example)

- Input: `4` / `4 3` / `1 20` / `3 5` / `1 2`
- Output: `13`
- Why: one best order finishes the tasks at the times 1, 2, 5 and 9. The deadlines add up to 30 and the finishing times to 17, and 30 − 17 = 13.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a, d ≤ 10^6 for each task.
- All tasks have to be processed, even if a reward is negative.
- Input: n, then n lines with a and d. Output: one integer, the largest possible sum.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The program is very short. The interesting part is to find out which of the two numbers of a task matters for the order. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Compute the total reward of all six orders for Example 1 by hand.
3. Write down two rules that could give the best order. Test both on Example 2.
4. Write the total reward as one formula, and separate the parts that depend on the order from those that don't.
5. Only then write code, and test it with a single task that is late.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Add up the rewards of all tasks on paper, with letters and not with numbers. One part of the sum is the same for every order. Which one?

> [!HINT] Hint 2: the kind of tool you need
> Take two tasks that are done directly after each other, and exchange them. When do the tasks before and after them finish now? What changes for the two?

> [!HINT] Hint 3: almost the whole plan
> Sort the tasks by duration, shortest first. Go through them with a running clock. Subtract each finishing time from the sum of all deadlines. Use 64-bit numbers.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2` for Example 1 and `13` for Example 2
- [ ] It prints `-5` for a single task with duration 6 and deadline 1
- [ ] I can explain why the deadlines have no influence on the order
- [ ] I can explain why the order I chose is the best one, not only a good one
- [ ] I know how far below zero the answer can go

## 3. Interview script: understand the problem (≈3 min)

**Me:** One task at a time, no pause in between, and the reward is deadline minus finishing time. If I'm late, do I get 0 or a negative reward?

**Interviewer:** Negative. And you can't skip a task.

**Me:** That is important. Usually a deadline is a line that I must not cross. Here one unit too late costs exactly as much as one unit earlier would have gained. Let me do the example in the given order. The first task finishes at 6, reward 4. The second one at 14, reward 1. The third one at 19, reward −7. Together −2.

**Interviewer:** Can you do better?

**Me:** I'd first try the earliest deadline: 10, then 12, then 15. The tasks finish at 6, 11 and 19. The rewards are 4, 1 and −4, so 1. Then the shortest first: 5, 6, 8. They finish at 5, 11 and 19. The rewards are 7, −1 and −4, so 2. That's better, although the task with deadline 10 is late now.

**Interviewer:** Does that surprise you?

**Me:** A little. It suggests that I should not think about being late at all, only about the sum. Is there any use in waiting before a task starts?

**Interviewer:** What would waiting do?

**Me:** It makes every later finishing time larger, so every reward smaller. No, never. One more question about the size: 200,000 tasks of length 10^6 finish at up to 2 · 10^11, and I add up all those times. So the answer can be about −2 · 10^16. I need a `long`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Trying orders is impossible. Sorting in O(n log n) fits. |
| 1 ≤ a, d ≤ 10^6 | One task fits in an `int`. The clock reaches 2 · 10^11, and the sum of rewards goes down to about −2 · 10^16. |
| All tasks must be done, negative rewards count | The sum has the same terms in every order. |
| Time limit 1 s, memory limit 512 MB | 4 · 10^5 numbers need a buffered reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Late tasks give a negative reward, not 0 | I may treat all tasks with the same formula. |
| Tasks cannot be skipped | I choose only the order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No pause between tasks | Allowed or not, a pause only makes later rewards smaller. |
| A started task is finished before the next one | "One after another" says so. |

### Edge cases I will keep in mind

- n = 1: no choice. The reward can be negative.
- All durations equal: every order gives the same sum.
- Equal durations with different deadlines: the order between them has no influence.
- All tasks late: a negative answer.
- The largest values: about −2 · 10^16.

## 4. Think out loud: from first idea to best solution

> "I start with all orders. Then I notice that after a set of tasks, the clock shows the same time in whatever order I did them. So I can store one best value per set, which is better but still exponential. Then I look at the sum itself: the deadlines come out as a constant, and only the finishing times depend on the order. Comparing two neighbours shows that the shorter one should go first. So it's a sort."

### Approach 1: Try all orders (too slow)

#### What I say out loud

> "The order is the only choice, so I build all orders one task at a time. I keep the clock and the reward so far. At the end of each order I compare with the best. That's n factorial, so about ten tasks at most."

#### Intuition

At each position I can put any task that is not done yet. Then the rest is the same question with one task less. This is a **recursive** search: a method calls itself for the rest. After a call returns, I take the task back and try another one at the same position. That way of searching is called **backtracking**.

#### Algorithm

`tryOrders(placed, time, reward)`:

1. If all tasks are placed, compare `reward` with the best total and return.
2. For each task that is not done: mark it as done. It finishes at `time` + duration.
3. Continue with the new time and with `reward` + deadline − finish.
4. Take the mark away and try the next task.

The best total must start below every possible sum, because the answer can be negative.

#### Why it is correct

- **Only valid answers:** every compared value is the sum of an order that contains each task once.
- **Cannot miss one:** at each position the loop tries every task that is left. So each of the n! orders is built exactly once.

#### Dry run

Example 1. Call the tasks A (6, 10), B (8, 15) and C (5, 12):

```mermaid title="All orders of A (6, 10), B (8, 15), C (5, 12): time and reward so far"
flowchart TD
  R["start: time 0, reward 0"] --> A["A: time 6, reward 4"]
  R --> B["B: time 8, reward 7"]
  R --> C["C: time 5, reward 7"]
  A --> AB["A B: 14, 5"]
  A --> AC["A C: 11, 5"]
  B --> BA["B A: 14, 3"]
  B --> BC["B C: 13, 6"]
  C --> CA["C A: 11, 6"]
  C --> CB["C B: 13, 9"]
```

The last task of each branch is fixed, so the picture stops one step before the end. Notice two things. The branch C B looks best after two tasks, with a reward of 9, and it does not win. And A B and B A show the same time 14.

| Order | Finishing times | Rewards | Sum | best |
|---|---|---|---|---|
| A B C | 6, 14, 19 | 4, 1, −7 | −2 | −2 |
| A C B | 6, 11, 19 | 4, 1, −4 | 1 | 1 |
| B A C | 8, 14, 19 | 7, −4, −7 | −4 | 1 |
| B C A | 8, 13, 19 | 7, −1, −9 | −3 | 1 |
| C A B | 5, 11, 19 | 7, −1, −4 | 2 | 2 |
| C B A | 5, 13, 19 | 7, 2, −9 | 0 | 2 |

Between the first two rows, the program takes C back, then B, and puts C at the second position. It prints `2` after 16 calls.

#### Java code

```java title="Approach 1: all orders, O(n · n!) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] duration;
    static int[] deadline;
    static boolean[] done;
    static long best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        duration = new int[n];
        deadline = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            duration[i] = (int) in.nval;
            in.nextToken();
            deadline[i] = (int) in.nval;
        }
        done = new boolean[n];
        best = Long.MIN_VALUE;                           // a total can be negative
        tryOrders(0, 0, 0);
        System.out.println(best);
    }

    /** placed tasks are finished, the clock shows time, their rewards add up to reward. */
    static void tryOrders(int placed, long time, long reward) {
        if (placed == done.length) {
            best = Math.max(best, reward);
            return;
        }
        for (int i = 0; i < done.length; i++) {
            if (done[i]) continue;
            done[i] = true;                              // task i comes next
            long finish = time + duration[i];
            tryOrders(placed + 1, finish, reward + deadline[i] - finish);
            done[i] = false;                             // take it back, try another one here
        }
    }
}
```

#### Time complexity

**O(n · n!)**. There are n! complete orders. The number of calls is at most e ≈ 2.72 times n!, and each call has a loop over n tasks. For n = 10 that is 9,864,101 calls. For n = 13 there are already 6.2 · 10^9 orders.

#### Space complexity

**O(n)** for the marks and for the recursion, which is n calls deep.

#### The bridge to the next approach

> "In the picture, A B and B A both end at time 14. The remaining work is the same for both: do C, starting at 14. The one with less reward, 3, can never overtake the one with 5. So I don't need every order of a set of finished tasks, only the best one. There are 2^n sets, and that's far less than n! orders."

### Approach 2: Store the best reward for each set of tasks (too slow)

#### What I say out loud

> "The time after a set of tasks is the sum of their durations, in any order. So for each set I store the largest reward. To compute it, I try each task of the set as the last one. That's 2^n sets times n tasks: good for about 20 tasks."

#### Intuition

Look at a set of finished tasks from the end. One of them was the last. It finished at the total duration of the set. Before it, the other tasks of the set were done, and they should have been done in their best order.

Storing answers for smaller sets and building larger ones from them is [[a11-bitmask-dp|dynamic programming over sets]]. A set is stored as the bits of an integer: bit i is 1 if task i is in it.

#### Algorithm

1. `best[empty set] = 0`.
2. For each set, in increasing order of its number: `finish` = the sum of its durations.
3. For each task `last` in the set: the candidate is `best[set without last]` + deadline − `finish`. Keep the largest.
4. Print `best[all tasks]`.

#### Why it is correct

Every order of a set has a last task, and the loop tries all of them. For a fixed last task its reward is fixed, because the finishing time depends only on the set. So the total is largest when the others are in their best order, and that is the stored value. Taking a task out makes the number of the set smaller, so this value is ready.

#### Dry run

Example 1 with A, B, C as before:

| Set | finish | Last A | Last B | Last C | best |
|---|---|---|---|---|---|
| A | 6 | 0 + 10 − 6 = 4 | | | 4 |
| B | 8 | | 0 + 15 − 8 = 7 | | 7 |
| A, B | 14 | 7 − 4 = 3 | 4 + 1 = 5 | | 5 |
| C | 5 | | | 0 + 12 − 5 = 7 | 7 |
| A, C | 11 | 7 − 1 = 6 | | 4 + 1 = 5 | 6 |
| B, C | 13 | | 7 + 2 = 9 | 7 − 1 = 6 | 9 |
| A, B, C | 19 | 9 − 9 = 0 | 6 − 4 = 2 | 5 − 7 = −2 | 2 |

It prints `2`. The best last task is B, and before it the set A, C was done best with A last. So the order is C, A, B.

#### Java code

```java title="Approach 2: best reward per set, O(n · 2^n) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] duration = new int[n];
        int[] deadline = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            duration[i] = (int) in.nval;
            in.nextToken();
            deadline[i] = (int) in.nval;
        }
        System.out.println(bestForAll(duration, deadline));
    }

    /** best[set] = largest reward if exactly the tasks of the set are done first, in any order. */
    static long bestForAll(int[] duration, int[] deadline) {
        int n = duration.length;
        long[] best = new long[1 << n];
        Arrays.fill(best, Long.MIN_VALUE);
        best[0] = 0;
        for (int set = 1; set < 1 << n; set++) {
            long finish = 0;                             // all tasks of the set are done at this time
            for (int i = 0; i < n; i++) {
                if ((set >> i & 1) == 1) finish += duration[i];
            }
            for (int last = 0; last < n; last++) {
                if ((set >> last & 1) == 0) continue;
                long before = best[set ^ 1 << last];     // the same set without its last task
                best[set] = Math.max(best[set], before + deadline[last] - finish);
            }
        }
        return best[(1 << n) - 1];
    }
}
```

#### Time complexity

**O(n · 2^n)**: two loops over n tasks for each of the 2^n sets. For n = 20 that is about 4 · 10^7 steps. For n = 40 it is about 9 · 10^13.

#### Space complexity

**O(2^n)** for the table: 8 MB at n = 20.

#### The bridge to the next approach

> "This still decides the order by trying. In the last table, what makes one last task better than another? Let me write the sum with letters. The total is the sum of all (d − f). Since every task is done, that is the sum of all d minus the sum of all f. The sum of all d is the same for every order! So the deadlines don't influence the order at all. I only have to make the sum of the finishing times small. And for that I compare two neighbours."

### Approach 3: Shortest task first (recommended)

#### What I say out loud

> "The total reward is the sum of the deadlines minus the sum of the finishing times. The first part is fixed. For the second part, a task that is done early delays all the tasks after it, so the short ones should go first. If a longer task stands directly before a shorter one, exchanging them makes the sum of the finishing times smaller. So I sort by duration and add up."

#### Intuition

Think of a queue at a copy machine. If the person with 100 pages goes first, everybody else waits for these 100 pages. If they go last, nobody waits for them.

I ran four rules on both examples:

| Rule | Example 1 | Example 2 |
|---|---|---|
| Earliest deadline first | 1 (wrong) | 7 (wrong) |
| Smallest slack d − a first | −2 (wrong) | 4 (wrong) |
| Longest task first | −4 (wrong) | 2 (wrong) |
| Shortest task first | 2 | 13 |

Earliest deadline first is a good rule for another question: to make the largest delay as small as possible. The lesson [[a10-sorting-greedy|sorting for greedy algorithms]] derives both rules. Here being late has no special meaning, so the deadline is only a number that is added once.

#### Algorithm

1. Read the tasks. Add all deadlines to `reward`, and store only the durations.
2. Sort the durations.
3. Keep a clock. For each duration: add it to the clock, and subtract the clock from `reward`.
4. Print `reward`.

#### Why it is correct

**Step 1: the deadlines come out.** Every order contains every task once. So

total = (sum of all d) − (sum of all finishing times).

The first sum is the same in every order. The best order is the one with the smallest sum of finishing times.

**Step 2: exchange two neighbours.** Suppose that in some order a longer task stands directly before a shorter one. Let the durations be x > y, and let the pair start at time T.

- Longer first: they finish at T + x and T + x + y.
- Shorter first: they finish at T + y and T + x + y.

The tasks before the pair do not notice the exchange. The tasks after it start at the same time T + x + y. So the sum of the finishing times becomes smaller by x − y, which is more than 0. Here are the tasks A (6) and C (5) of Example 1:

```text
time          0          5 6         11
A before C    |AAAAAAAAAAAA|CCCCCCCCCC|     finish  6 + 11 = 17
C before A    |CCCCCCCCCC|AAAAAAAAAAAA|     finish  5 + 11 = 16
```

Notice that the right end is the same. Only the inner line moves, and it moves by the difference of the durations.

**Step 3: from neighbours to the whole order.** Take a best order. If a longer task stood directly before a shorter one, the exchange would make it better, and that is impossible for a best order. So in a best order no neighbours are in the wrong order. That means the durations never decrease, so it is sorted. Orders that differ only between tasks of equal duration have the same finishing times, and therefore the same total. So the sorted order is best.

This is called an **exchange argument**.

**The 25-second version:** "The total is the sum of deadlines minus the sum of finishing times, and the deadlines are the same in every order. If a longer task is directly before a shorter one, I exchange them. Everything around the pair stays the same, and the sum of finishing times drops by the difference of the durations. So a best order has no such pair. It is sorted by duration."

#### Dry run

Example 1. The deadlines add up to 10 + 15 + 12 = 37.

| Duration | time | reward | Why |
|---|---|---|---|
| start | 0 | 37 | all deadlines |
| 5 | 5 | 32 | task C finishes at 5 |
| 6 | 11 | 21 | task A finishes at 11 |
| 8 | 19 | 2 | task B finishes at 19 |

It prints `2`. The program never knows which deadline belongs to which task, and it does not need to.

#### Java code

```java title="Approach 3: shortest task first (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] duration = new int[n];
        long reward = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            duration[i] = (int) in.nval;
            in.nextToken();
            reward += (int) in.nval;                     // every deadline is added once, in any order
        }
        Arrays.sort(duration);                           // short tasks first
        long time = 0;
        for (int d : duration) {
            time += d;                                   // this task finishes now
            reward -= time;
        }
        System.out.println(reward);
    }
}
```

#### Time complexity

**O(n log n)** for the sort, and O(n) for the loop. For n = 2 · 10^5 that is about 4 · 10^6 comparisons, a rough few hundredths of a second.

#### Space complexity

**O(n)** for the durations. The deadlines are not stored.

## 5. Comparison table

n is the number of tasks.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All orders | O(n · n!) | O(n · n!) | O(n) |
| 2. Best reward per set | O(n · 2^n) | O(n · 2^n) | O(2^n) |
| 3. Shortest first | O(n log n) | O(n log n), if the sort guarantees it | O(n) for the durations |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All orders | Needs no idea about the rule | About 10 tasks | To test a rule on small inputs |
| 2. Per set | Works for any reward that depends on the finishing time | About 20 tasks, much memory | Real deadlines with a penalty, few tasks |
| 3. Shortest first | One sort and one loop | Only for this kind of sum | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, together with the formula and the exchange of two neighbours. Without the reason, "sort by duration" sounds like a guess, because the problem talks so much about deadlines.

**Is it optimal?** The total is the largest possible, that is proved. The time can be improved a little in theory: the durations are whole numbers up to 10^6, so I could count how often each duration occurs and walk through the counts. That takes O(n + 10^6) steps and one million counters. With n = 2 · 10^5 it is not better than the sort. It would be if there were many millions of tasks.

**When another is better in practice:** if a late task costs something special, such as a fixed penalty, the formula of step 1 breaks. For a few tasks, Approach 2 still works, because it allows any reward that depends on the finishing time.

**Where to stop:** at the sort.

## 7. Interview script: code it and test it

### What I say while coding

> "I add the deadlines while reading. I don't have to keep them with the tasks, because the order doesn't depend on them."

> "That's why an `int` array of durations is enough. No objects and no comparator."

> "`time` is a `long`: it can reach 2 · 10^11. `reward` is a `long` too, and it may be negative."

> "In the loop I add the duration first and subtract the clock afterwards. The reward uses the finishing time, not the start."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `2`.

**Example 2:** deadlines 3 + 20 + 5 + 2 = 30, durations sorted `1 1 3 4`.

| Duration | 1 | 1 | 3 | 4 |
|---|---|---|---|---|
| time | 1 | 2 | 5 | 9 |
| reward | 29 | 27 | 22 | 13 |

It prints `13`. The two tasks of duration 1 have the deadlines 20 and 2, and it does not matter which one goes first.

**n = 1:** `3 7` gives 7 − 3 = `4`. And `6 1` gives 1 − 6 = `-5`.

**All durations equal:** `2 4` / `2 1` / `2 3`. The deadlines give 8, the clock shows 2, 4 and 6. 8 − 12 = `-4`.

**Equal durations, different deadlines:** `1 9` / `1 2`. 11 − 1 − 2 = `8`. In the other order the rewards are 1 and 7, which is 8 again.

**All tasks late:** two tasks `1000000 1`. The deadlines give 2. The clock shows 10^6 and 2 · 10^6. It prints `-2999998`.

**Largest values:** 200,000 tasks with duration 10^6 and deadline 1. The answer is 200,000 − 10^6 · 200,000 · 200,001 / 2 = −20,000,099,999,800,000. The program prints this number.

**Official tests:** the site stores 3 of the 6 official tests, each with 10 tasks. All three programs pass them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Negative rewards count, no skipping, size of the answer |
| First ideas | 6 min | All orders, then one value per set |
| The formula | 4 min | Deadlines are a constant |
| Prove the order | 6 min | Exchange two neighbours, then the whole order |
| Code | 4 min | Sort, clock, sum |
| Test | 5 min | Example, one late task, equal durations |
| Follow-ups | 12 min | Weights, true deadlines, several workers, skipping |
| Reserve | 5 min | |

The step that decides the problem is the formula. Write it on the board before you talk about any rule.

**When stuck between two rules:** compute both for the example. Earliest deadline gives 1, shortest first gives 2. That ends the discussion about deadlines, but you still need the reason.

**When stuck on the proof:** use only two tasks with letters x and y and a start time T. Four finishing times are enough.

## 9. Interviewer challenges

### About the idea

#### The problem is about deadlines. How can they not matter?

**What they are testing:** whether you trust the formula or only the example.

**How to reason:** split the sum into a part that depends on the order and a part that doesn't.

**What I say:** "They matter for the value, not for the order. Each deadline is added exactly once, in every order. If I moved a task forward because its deadline is close, its reward would grow, but other rewards would shrink by the time they now have to wait. The sum sees only the finishing times."

**Nuance:** this is only true because late tasks count negatively without a limit. If a late reward were cut off at 0, the deadlines would matter. For Example 1, cutting off the rewards in the order shortest first gives 7 and not 2.

#### Your exchange involves only two neighbours. Why does it prove the whole order?

**What they are testing:** the step from local to global.

**How to reason:** start from a best order, not from mine.

**What I say:** "Take an order that is best. If it is not sorted, somewhere a longer task stands directly before a shorter one. I exchange them, the rest stays where it is, and the total gets larger. That's a contradiction to being the best. So the best order is sorted, and all sorted orders have the same finishing times."

**Nuance:** exchanging tasks that are not neighbours also works, but then all tasks between them move too, and the calculation gets longer.

#### Is there a proof without exchanging?

**What they are testing:** whether you can see the same sum in another way.

**How to reason:** ask for each pair of tasks who waits for whom.

**What I say:** "The finishing time of a task is its own duration plus the durations of all tasks before it. So for each pair of tasks, exactly one duration is counted extra: that of the earlier one. The cheapest I can get for a pair is the smaller duration. Shortest first gets the smaller one for every pair at the same time. So it reaches the lower bound."

**Nuance:** I also use this formula as an independent check in the tests: sum of deadlines, minus all durations, minus the smaller duration of each pair.

### About the code

#### Which variables need 64 bits?

**What they are testing:** whether you estimate or guess.

**How to reason:** bound the clock, then the sum of the clock values.

**What I say:** "The clock goes up to 200,000 · 10^6 = 2 · 10^11. The sum of all clock values is up to about 2 · 10^16. Both need a `long`. A single duration does not. A `long` ends near 9.2 · 10^18, so there is enough room."

**Nuance:** 66 tasks with duration 10^6 and deadline 1 are enough to break an `int`: the result is `2083967362` and not `-2210999934`. A large positive number for tasks that are all late is a good warning sign.

## 10. Follow-up questions the interviewer might ask

**"Each task has a weight w, and its reward is w · (d − f)."**
The deadlines still come out as a constant. Exchanging two neighbours now shows that the task with the smaller a / w goes first. To avoid fractions, compare a₁ · w₂ with a₂ · w₁ in a `long`. This is known as Smith's rule. O(n log n) time, O(n) space.

**"Minimize the largest delay instead of the sum."**
Then the deadlines decide: earliest deadline first. The exchange argument works again, but it looks at the later one of two finishing times. O(n log n) time, O(n) space for the pairs.

**"You may skip tasks. A skipped task gives nothing."**
For a chosen set, shortest first is still best. Go through the tasks from the longest to the shortest and store the best reward for each number of tasks chosen so far. A new task that has j chosen tasks behind it delays those and itself, so it adds d − (j + 1) · a. O(n²) time, O(n) space. I checked this against all subsets for small inputs.

**"There are m workers."**
Sort by duration and give the tasks to the workers in turn: 1 to m, then again from 1. The longest m tasks are then each the last one of a worker and delay nobody else. O(n log n) time, O(n) space. I compared this with all assignments for small inputs.

**"Tasks arrive over time."**
If a running task may be interrupted, always work on the one with the least remaining time, with a heap: O(n log n) time, O(n) space. Without interruption, the simple rule "shortest available task" is not always best. With a task of length 10 at time 0 and one of length 1 at time 1, starting at once gives finishing times 10 and 11. Waiting for the short one gives 2 and 12, a smaller sum. [[nc-single-threaded-cpu|Single-Threaded CPU]] asks for the simulation of that simple rule.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting by deadline.** Example 1 gives `1` instead of `2`, Example 2 gives `7` instead of `13` (verified).
- **Sorting by slack, d − a.** Example 1 gives `-2`, Example 2 gives `4` (verified). In Example 1 two tasks have the same slack. The other order of these two gives 1, which is wrong as well.
- **Counting late tasks as 0.** Example 1 then gives `7` (verified). The statement says that negative rewards count.
- **Leaving out tasks that lose reward.** All tasks must be done.
- **Showing the rule on an example and calling it a proof.**

### Implementation mistakes

> [!MISTAKE] The sum in an `int`
> With `int reward`, 66 tasks of duration 1000000 and deadline 1 print `2083967362` instead of `-2210999934` (verified). All examples still pass.

- **Subtracting the start time.** If the clock is subtracted before the duration is added, Example 1 prints `21` (verified).
- **Forgetting the sort.** Example 1 prints `-2` (verified).
- **Starting the best value at 0 in the search.** For the single task `6 1`, Approach 1 then prints `0` instead of `-5` (verified).
- **A comparator with subtraction on large values.** It is safe here because the values are at most 10^6, but `Integer.compare` is the habit to have. See [[a3-comparator-sorting|sorting with comparators]].

## 12. Pattern recognition

**The pattern:** choose an order for jobs on one machine. Write the total as a sum, take out what is constant, and compare two neighbours. The comparison is the sort key.

**Signals in the problem statement:**

- "In which order" and a sum over finishing or waiting times.
- Everything must be done, one after another.
- A linear reward: one unit later always costs the same.
- Numbers in the input that are added once in every order. They are a distraction.

**Related problems in this list:**

- [[cses-stick-divisions|Stick Divisions]]: small items also go first there, but the results come back, so a heap is needed.
- [[nc-single-threaded-cpu|Single-Threaded CPU]]: shortest task first with tasks that arrive over time.
- [[cses-reading-books|Reading Books]]: the next scheduling problem, where the order is easy and the lower bound is the point.
- [[cses-stick-lengths|Stick Lengths]]: another sum that a sort and one loop make as small as possible.

**Takeaway:** before you think about an order, write down the sum. What appears in every order in the same way cannot decide anything.

## 13. 60-second revision card

**Key insight:** total = sum of deadlines − sum of finishing times. Only the second part depends on the order, and shortest first makes it as small as possible.

**Exchange:** a longer task x directly before a shorter task y: exchanging them saves x − y and changes nothing else.

**Complexity:** O(n log n) time for the sort, O(n) space for the durations.

**Code skeleton:**

```java title="Tasks and Deadlines: shortest first"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[] duration = new int[(int) in.nval];
        long reward = 0, time = 0;
        for (int i = 0; i < duration.length; i++) {
            in.nextToken();
            duration[i] = (int) in.nval;
            in.nextToken();
            reward += (int) in.nval;
        }
        Arrays.sort(duration);
        for (int d : duration) {
            time += d;
            reward -= time;
        }
        System.out.println(reward);
    }
}
```

**Main traps:**

- Sort by duration, not by deadline.
- Negative rewards count, and the answer can be negative.
- Finishing time, not starting time.
- `long` for the clock and for the sum.

**What to say in one breath:** "The deadlines add the same amount in every order, so I minimize the sum of finishing times. If a longer task is directly before a shorter one, exchanging them makes that sum smaller and changes nothing else. So I sort by duration, run a clock, and subtract each finishing time from the sum of deadlines. n log n, with `long`."
