---
problemId: nc-single-threaded-cpu
title: Single Threaded CPU
source: neetcode
sourceUrl: https://leetcode.com/problems/single-threaded-cpu/
difficulty: medium
patterns: [heap, sorting, simulation]
relatedLessons: [a7-priority-queues, a10-heap-greedy, a1-comparable-comparator, a3-comparator-sorting, a14-edge-cases]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n tasks, numbered from 0 to n − 1. Task i is given as `tasks[i] = [arrival, length]`: from time `arrival` on it can be started, and it then takes `length` time units.

One processor works on them, one task at a time, by fixed rules:

- When it is free and at least one task has arrived, it starts the one with the smallest length. If several have the same length, it starts the one with the smallest number.
- When it is free and nothing has arrived, it waits.
- A task that has been started runs to its end. The next one can start at that same moment.

Return the numbers of the tasks in the order in which they are started.

**Example 1**

- Input: `tasks = [[1, 2], [2, 4], [3, 2], [4, 1]]`
- Output: `[0, 2, 3, 1]`
- Why: at time 1 only task 0 is there. It runs until 3. Now tasks 1 and 2 are waiting, and task 2 is shorter. It runs until 5. Meanwhile task 3 has arrived, and it is shorter than task 1.

**Example 2**

- Input: `tasks = [[7, 10], [7, 12], [7, 5], [7, 4], [7, 2]]`
- Output: `[4, 3, 2, 0, 1]`
- Why: all tasks arrive at time 7, so they run in the order of their lengths.

**What the problem statement guarantees**

- There are between 1 and 10^5 tasks.
- Every arrival and every length is between 1 and 10^9.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw a time line for `[[5, 3], [1, 4], [6, 2], [20, 1], [2, 2], [7, 2]]` and write down who is waiting whenever the processor becomes free.
3. Write the version that you are sure of, even if it is slow.
4. Say which question your program asks again and again, and what it costs.
5. Think about how large the clock can get.

> [!HINT] Hint 1: a small nudge
> Only a few moments matter: those in which the processor becomes free. At such a moment you need two things: who has arrived by now, and who among them is the shortest?

> [!HINT] Hint 2: the kind of tool you need
> The two questions need two different orders. Sort the tasks by arrival time to answer the first one. Keep the waiting tasks in a min-heap, ordered by length and then by number, to answer the second one.

> [!HINT] Hint 3: almost the whole plan
> Walk through the sorted tasks with one index. In each round: if nobody is waiting, move the clock to the next arrival. Put every task that has arrived by now into the heap. Take the top, write it down, and add its length to the clock. Use `long` for the clock.

**Check yourself before revealing the walkthrough**

- [ ] I get `[0, 2, 3, 1]` and `[4, 3, 2, 0, 1]` for the examples
- [ ] I get `[1, 4, 2, 5, 0, 3]` for the time line above
- [ ] The answer contains the original numbers of the tasks, not positions after sorting
- [ ] A long pause between two tasks costs no extra steps
- [ ] I can say how large the clock gets, and which type it needs

## 3. Interview script: understand the problem (≈4 min)

**Me:** One processor, tasks with an arrival time and a length. When it's free, it takes the shortest waiting task. If two have the same length, does the earlier arrival win?

**Interviewer:** No, the smaller index wins. The arrival time plays no role in the tie.

**Me:** Good that I asked. And if a very short task arrives while a long one is running, is the long one interrupted?

**Interviewer:** No. A task always runs to its end.

**Me:** So decisions happen only when the processor is free. What if a task arrives in the very moment in which another one finishes? Is it already a candidate?

**Interviewer:** Yes, it is available at its arrival time.

**Me:** Then "arrived" means `arrival ≤ time`, with the equal sign. Is the input sorted by arrival?

**Interviewer:** Not necessarily.

**Me:** And the output has the original indices. If I sort, I must keep them. Let me go through an example with an unsorted input: `[[5, 3], [1, 4], [6, 2], [20, 1], [2, 2], [7, 2]]`.

**Me:** At time 1 only task 1 is there. It runs until 5. Now task 4, which came at 2, and task 0, which comes at 5, are waiting. Task 4 is shorter and runs until 7. By then tasks 2 and 5 are here too. Both have length 2, so the smaller index wins: task 2, until 9. Then task 5, until 11. Then task 0, until 14. Nobody is waiting now. The next arrival is at 20, so the processor is idle for six units, and task 3 runs last.

**Interviewer:** Correct. How far can the clock go?

**Me:** Up to 10^5 tasks of length 10^9, so about 10^14. That doesn't fit in an `int`. I'll use `long`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | O(n²) means about 10^10 steps, too slow. O(n log n) is about 2 · 10^6 steps. |
| 1 ≤ arrival, length ≤ 10^9 | I can't step through time unit by unit. The clock has to jump. It can reach about 10^14, which needs `long`. |
| Ties go to the smallest index | The order of the waiting tasks has two keys. A heap does not do this on its own. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Running tasks are not interrupted | One decision per task, n decisions in total. |
| A task is available in the moment of its arrival | The comparison is `arrival <= time`. New arrivals must be added before the next choice. |
| The input is not sorted | I need a sorted list of indices. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input should not be reordered | I sort indices and leave `tasks` alone. That also keeps the original numbers. |

### Edge cases I will keep in mind

- One task.
- Gaps between the tasks, and an unsorted input: `[[100, 1], [1, 1], [50, 1]]`.
- Same arrival and same length: only the index decides.
- Several tasks arrive during one long task: `[[1, 10], [5, 3], [6, 1]]`.
- A task arrives exactly when another one ends: `[[1, 3], [4, 1], [4, 2]]`.
- Long tasks: the clock passes the range of `int`.

## 4. Think out loud: from first idea to best solution

> "The rules already are an algorithm: whenever the processor is free, look at all tasks and pick the best one. That is O(n²). Two questions are repeated in it: who has arrived, and who is the shortest. Sorting by arrival answers the first one once and for all. The second one is about a group that changes all the time, so sorting once is not enough. That is a job for a heap."

### Approach 1: Look at all tasks for every decision (too slow)

#### What I say out loud

> "I follow the rules word for word. For each decision I go through all tasks, skip the finished ones and those that haven't arrived, and remember the shortest. If there is none, I look for the next arrival, move the clock there, and look again."

#### Intuition

This is a **simulation**: the program plays through what the processor does. The clock does not tick. It jumps from the end of one task to the end of the next, or to the next arrival. That is necessary, because a single pause can be almost 10^9 units long.

#### Algorithm

1. `time = 0`, no task is done.
2. Repeat n times:
   - go through all tasks that are not done and have `arrival <= time`, and keep the shortest. On a tie keep the first one, which has the smaller index.
   - if there is none, set `time` to the earliest arrival among the tasks that are not done, and search again.
   - write the task down, mark it as done, and add its length to `time`.

#### Why it is correct

Each round applies the rule of the statement to the complete list, so each choice is right. The jump is right because nothing can start before the next arrival. After the jump at least one task is available.

#### Dry run

`[[5, 3], [1, 4], [6, 2], [20, 1], [2, 2], [7, 2]]`

| time | Available: number (length) | Choice | Runs until |
|---|---|---|---|
| 0 | none | jump to the next arrival, 1 | |
| 1 | 1 (4) | task 1 | 5 |
| 5 | 0 (3), 4 (2) | task 4, the shortest | 7 |
| 7 | 0 (3), 2 (2), 5 (2) | task 2, a tie, smaller index | 9 |
| 9 | 0 (3), 5 (2) | task 5 | 11 |
| 11 | 0 (3) | task 0 | 14 |
| 14 | none | jump to the next arrival, 20 | |
| 20 | 3 (1) | task 3 | 21 |

The answer is `[1, 4, 2, 5, 0, 3]`. The same as a time line:

```text
arrivals 1  4        0  2  5                                      3
CPU      |   task 1  | t 4 | t 2 | t 5 | task 0 |.......idle......|3 |
time     1           5     7     9     11       14                20 21
```

Notice the vertical lines: only there is a decision made. Task 0 arrives at 5, but shorter tasks keep overtaking it.

#### Java code

```java title="Approach 1: look at all tasks for every decision (only for small n)"
class Solution {
    public int[] getOrder(int[][] tasks) {
        int n = tasks.length;
        boolean[] done = new boolean[n];
        int[] order = new int[n];
        long time = 0;
        for (int k = 0; k < n; k++) {
            int task = shortestAvailable(tasks, done, time);
            if (task == -1) {                    // nobody is waiting: stay idle until the next arrival
                time = nextArrival(tasks, done);
                task = shortestAvailable(tasks, done, time);
            }
            order[k] = task;
            done[task] = true;
            time += tasks[task][1];
        }
        return order;
    }

    /** The task to run next among those that have arrived, or -1 if there is none. */
    private static int shortestAvailable(int[][] tasks, boolean[] done, long time) {
        int best = -1;
        for (int i = 0; i < tasks.length; i++) {
            if (done[i] || tasks[i][0] > time) {
                continue;
            }
            if (best == -1 || tasks[i][1] < tasks[best][1]) {   // `<`: a tie keeps the smaller index
                best = i;
            }
        }
        return best;
    }

    private static long nextArrival(int[][] tasks, boolean[] done) {
        long next = Long.MAX_VALUE;
        for (int i = 0; i < tasks.length; i++) {
            if (!done[i]) next = Math.min(next, tasks[i][0]);
        }
        return next;
    }
}
```

#### Time complexity

**O(n²)**: n decisions, each with one to three passes over n tasks. For n = 10^5 that is at least 10^10 checks. By the rough guide of 10^8 simple operations per second, it takes minutes.

#### Space complexity

**O(n)** for the `done` array. The result is the output.

#### The bridge to the next approach

> "In every round I ask again who has arrived. But time only moves forward. Whoever has arrived stays arrived. If the tasks are sorted by arrival, the new ones are always the next few in the list. One index that moves to the right finds them, and it visits each task once. Then I only have to look at tasks that are really waiting."

### Approach 2: Sort by arrival, search the waiting list (too slow)

#### What I say out loud

> "I sort the indices by arrival time. An index `next` points to the first task that hasn't arrived. In each round I move the arrived ones into a waiting list, and take the shortest out of it. The search in the list is still linear."

#### Intuition

There are now three groups: tasks to the right of `next` have not arrived, tasks in `waiting` can be chosen, and the rest is done. Each task moves from the first group to the second to the third, and never back.

The sorted array holds the indices, not the tasks themselves. So the original numbers are not lost.

#### Algorithm

1. Sort the indices 0 … n − 1 by arrival time.
2. Repeat n times:
   - if `waiting` is empty, set `time` to the later of `time` and the arrival of the next task;
   - while the next task has `arrival <= time`, add it to `waiting`;
   - search `waiting` for the smallest length, then the smallest index. Remove that task and write it down;
   - add its length to `time`.

#### Why it is correct

**Invariant:** when a task is chosen, `waiting` contains exactly the tasks that have arrived and are not done. All tasks before `next` were added, and the task at `next` arrives later than `time`, like everyone after it. So the search sees the same candidates as Approach 1.

Why the *later* of the two times? The list can be empty although the next task arrived during the last run. Then the clock must stay where it is and not go back.

#### Dry run

The same input. The indices sorted by arrival are 1, 4, 0, 2, 5, 3.

| time | New in the list | Waiting: number (length) | Choice | Runs until |
|---|---|---|---|---|
| 1 | 1 | 1 (4) | task 1 | 5 |
| 5 | 4, 0 | 4 (2), 0 (3) | task 4 | 7 |
| 7 | 2, 5 | 0 (3), 2 (2), 5 (2) | task 2 | 9 |
| 9 | none | 0 (3), 5 (2) | task 5 | 11 |
| 11 | none | 0 (3) | task 0 | 14 |
| 20 | 3 | 3 (1) | task 3 | 21 |

The clock jumped from 0 to 1 and from 14 to 20, both times because the list was empty.

#### Java code

```java title="Approach 2: sort by arrival, search the waiting list (only for small n)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

class Solution {
    public int[] getOrder(int[][] tasks) {
        int n = tasks.length;
        Integer[] byArrival = new Integer[n];
        for (int i = 0; i < n; i++) {
            byArrival[i] = i;
        }
        Arrays.sort(byArrival, Comparator.comparingInt((Integer i) -> tasks[i][0]));

        List<Integer> waiting = new ArrayList<>();
        int[] order = new int[n];
        int next = 0;                            // the first task in byArrival that has not arrived yet
        long time = 0;
        for (int k = 0; k < n; k++) {
            if (waiting.isEmpty()) {
                time = Math.max(time, tasks[byArrival[next]][0]);   // idle until somebody is there
            }
            while (next < n && tasks[byArrival[next]][0] <= time) {
                waiting.add(byArrival[next++]);
            }
            int task = removeBest(waiting, tasks);
            order[k] = task;
            time += tasks[task][1];
        }
        return order;
    }

    /** Takes the shortest task out of the list; on equal times the one with the smallest index. */
    private static int removeBest(List<Integer> waiting, int[][] tasks) {
        int at = 0;
        for (int j = 1; j < waiting.size(); j++) {
            int x = waiting.get(j), y = waiting.get(at);
            if (tasks[x][1] < tasks[y][1] || (tasks[x][1] == tasks[y][1] && x < y)) {
                at = j;
            }
        }
        int best = waiting.get(at);
        waiting.set(at, waiting.get(waiting.size() - 1));   // fill the hole with the last entry
        waiting.remove(waiting.size() - 1);
        return best;
    }
}
```

#### Time complexity

**O(n log n + n · w)**, where w is the largest number of waiting tasks. If tasks arrive slowly, w is small and this is fast. In the worst case all tasks arrive together. Then the searches make n(n − 1) / 2 comparisons, about 5 · 10^9 for n = 10^5. So the worst case is still **O(n²)**.

Removing the chosen task costs O(1), because the last entry of the list fills its place. A plain `remove(index)` would shift the rest.

#### Space complexity

**O(n)** for the sorted indices and the list.

#### The bridge to the next approach

> "The first question is solved. What remains is the search for the shortest waiting task. After taking one out, I forget everything I learned about the others and compare them all again. Sorting the waiting list once doesn't help, because new tasks keep arriving in between. I need a container that takes new entries at any time and always gives me the smallest one: a min-heap."

### Approach 3: Sort by arrival, min-heap by length and index (recommended)

#### What I say out loud

> "Two orders for two questions. The sorted array says who arrives next. The min-heap says who is the best among those who are here, ordered by length and then by index. In each round: if the heap is empty, jump to the next arrival. Add everybody who has arrived. Take the top. Add its length to the clock, which is a `long`."

#### Intuition

A **min-heap** gives its smallest entry at once and takes O(log n) steps to add or remove one. (See [[a7-priority-queues|Priority Queues]].) The lesson [[a10-heap-greedy|Heap + Greedy]] calls this shape "unlock by one key, choose by another":

```mermaid title="Every task passes through three stages"
flowchart LR
    A["sorted by arrival"] -->|"arrival <= time: unlock"| B["heap: shortest first, then index"]
    B -->|"processor is free: take the top"| C["order of the answer"]
    C -->|"time += length"| A
```

Notice the arrow back: running a task moves the clock, and the new time unlocks more tasks.

#### Algorithm

1. Sort the indices by arrival time.
2. `waiting` is a heap of indices. Smaller length first. On equal lengths, smaller index first.
3. Repeat n times:
   - if `waiting` is empty, set `time = max(time, arrival of the next task)`;
   - move all tasks with `arrival <= time` into `waiting`;
   - take the top, write it down, and add its length to `time`.

#### Why it is correct

The invariant is that of Approach 2: before each choice, the heap contains exactly the tasks that have arrived and are not done. The top of the heap is the shortest of them, with the smallest index on a tie. That is the task that the rules ask for.

The heap is never empty when a task is taken. If it was empty, the clock moves at least to the next arrival, so that task is added. There is a next task, because fewer than n are done.

**The 20-second version to say to the interviewer:**

> "At every decision the heap holds exactly the tasks that have arrived and haven't run. The sorted order guarantees that no arrived task is missing. The comparator is the rule of the statement, so the top is the right choice. Each task enters and leaves the heap once, so it's O(n log n)."

#### Dry run

The same input, indices sorted by arrival: 1, 4, 0, 2, 5, 3. The heap is written in the order in which it would give out its entries.

| time | Unlocked | Heap: number (length) | Takes | New time |
|---|---|---|---|---|
| 0, then 1 | 1 | 1 (4) | task 1 | 5 |
| 5 | 4, 0 | 4 (2), 0 (3) | task 4 | 7 |
| 7 | 2, 5 | 2 (2), 5 (2), 0 (3) | task 2 | 9 |
| 9 | none | 5 (2), 0 (3) | task 5 | 11 |
| 11 | none | 0 (3) | task 0 | 14 |
| 14, then 20 | 3 | 3 (1) | task 3 | 21 |

The answer is `[1, 4, 2, 5, 0, 3]`.

#### Java code

```java title="Approach 3: sort by arrival, min-heap by length and index (recommended)"
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

class Solution {
    public int[] getOrder(int[][] tasks) {
        int n = tasks.length;
        Integer[] byArrival = new Integer[n];
        for (int i = 0; i < n; i++) {
            byArrival[i] = i;
        }
        Arrays.sort(byArrival, Comparator.comparingInt((Integer i) -> tasks[i][0]));

        PriorityQueue<Integer> waiting = new PriorityQueue<>((x, y) ->
                tasks[x][1] != tasks[y][1] ? Integer.compare(tasks[x][1], tasks[y][1]) : Integer.compare(x, y));
        int[] order = new int[n];
        int next = 0;                            // the first task in byArrival that has not arrived yet
        long time = 0;                           // can reach about 10^14
        for (int k = 0; k < n; k++) {
            if (waiting.isEmpty()) {
                time = Math.max(time, tasks[byArrival[next]][0]);   // idle until somebody is there
            }
            while (next < n && tasks[byArrival[next]][0] <= time) {
                waiting.add(byArrival[next++]);
            }
            int task = waiting.poll();
            order[k] = task;
            time += tasks[task][1];
        }
        return order;
    }
}
```

#### Time complexity

**O(n log n)**. Sorting takes O(n log n). The `while` loop looks nested, but `next` only grows, so its body runs n times in total. That makes n insertions and n removals with O(log n) steps each. For n = 10^5, log₂ n is about 17, so this is a few million steps.

#### Space complexity

**O(n)** for the sorted indices and the heap. If all tasks arrive together, the heap holds all of them.

## 5. Comparison table

n = number of tasks, w = the largest number of tasks that wait at the same time, at most n. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at all tasks for every decision | O(n²) | O(n²) | O(n) |
| 2. Sort by arrival, search the waiting list | O(n log n + n · w) | O(n²) | O(n) |
| 3. Sort by arrival, min-heap by length and index | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at all tasks for every decision | Reads like the statement; no sorting, no comparator | At least 10^10 checks at the limit | As a first version, and to test the others |
| 2. Sort by arrival, search the waiting list | Fast while few tasks wait | Quadratic if many arrive together | If the number of waiting tasks is known to be small |
| 3. Sort by arrival, min-heap by length and index | Fast for every input | Two orders to keep apart; the comparator needs both keys | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Describe Approach 1 in two sentences first. It shows that you understood the rules, and its two repeated questions lead directly to the sorted array and the heap.

**Is it optimal?** For algorithms that compare values, yes. If all tasks arrive at the same time, the answer is the list of tasks sorted by length. So any solution can sort, and sorting by comparisons needs on the order of n log n comparisons in the worst case.

**When something else is better in practice:** if creating many `Integer` objects matters, pack length and index into one `long`, `length << 17 | index`. The heap then compares single numbers, and the tie rule is included. That saves a constant factor, not a complexity class. I would mention it and not write it.

**When to stop:** when the idle jump, the tie and the type of the clock are tested.

## 7. Interview script: code it and test it

### What I say while coding

> "I sort an array of indices, not the tasks. The answer needs the original numbers, and the input stays as it was. It has to be `Integer[]`, because `Arrays.sort` accepts a comparator only for objects."

> "The heap also holds indices. Its comparator looks up the lengths, and on equal lengths it compares the indices themselves. I use `Integer.compare` and don't subtract."

> "`time` is a `long`. In the loop there are always the same three steps in this order: jump if nobody is waiting, unlock, take one. If I took one before unlocking, I'd miss tasks that arrived during the last run."

> "The jump uses `Math.max`, so the clock never goes back."

### Testing out loud

**Normal case:** the six tasks from the table give `[1, 4, 2, 5, 0, 3]`. This includes an idle phase and a tie. Correct.

**One task:** `[[3, 9]]`. The heap is empty, the clock jumps to 3, and task 0 runs: `[0]`. Correct.

**Gaps and unsorted input:** `[[100, 1], [1, 1], [50, 1]]`. Sorted by arrival: 1, 2, 0. The clock goes 1, 2, jump to 50, 51, jump to 100. The answer is `[1, 2, 0]`. Correct.

**Only the index decides:** `[[4, 2], [4, 2], [4, 2]]`. All enter the heap at time 4, and the comparator falls back to the index: `[0, 1, 2]`. Correct.

**Arrivals during a long task:** `[[1, 10], [5, 3], [6, 1]]`. Task 0 runs until 11. The heap is empty, and the next arrival is 5. The larger of 11 and 5 is 11, so tasks 1 and 2 are both unlocked. Task 2 is shorter: `[0, 2, 1]`. Correct.

**Arrival exactly at the end:** `[[1, 3], [4, 1], [4, 2]]`. Task 0 ends at 4. Tasks 1 and 2 arrive at 4 and count as arrived. Task 1 is shorter: `[0, 1, 2]`. Correct.

**Long tasks:** `[[1, 10^9], [1, 10^9], [1, 10^9], [5, 10^9], [4, 10^9]]`. All lengths are equal. After the first task all others have arrived, so the indices decide: `[0, 1, 2, 3, 4]`. The clock ends at 5,000,000,001, which a `long` holds easily. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Tie rule, no interruption, arrival at the end of a task, original indices |
| Example by hand | 4 min | A time line with a tie and a pause |
| Slow version in words | 3 min | Scan all tasks; name the two repeated questions |
| Improve | 4 min | Sort for arrivals, heap for the choice |
| Code | 8 min | Index array, comparator with two keys, the three steps |
| Trace | 6 min | Pause, tie, arrivals during a long task |
| Challenges and follow-ups | the rest, about 16 min | Overflow, interruption, several processors |

**Where the time should go:** the loop. Its three steps must be in the right order, and the jump must not turn the clock back. Say the invariant before you write it.

**If you get stuck:**

1. Draw the time line and mark the moments in which the processor is free. The loop has one round per mark.
2. If the jump confuses you, write the slow version first. The logic is the same, and it is easier to see.
3. If you mix up the two orders, give them names: "arrives next" and "runs next". Then ask at each line which one you need.

## 9. Interviewer challenges

### About correctness

#### Why isn't it enough to sort the tasks once, by arrival and then by length?

**What they are testing:** whether you see why the problem needs a heap at all.

**How to reason:** find a moment in which a later arrival runs first.

**What I say:** "Because the best choice depends on the moment. In my example task 0 arrives at 5, and tasks 2 and 5 arrive at 6 and 7. When the processor is free at 7, all three are waiting, and the two later ones are shorter. A fixed order by arrival would run task 0 first. And an order by length alone would start tasks that aren't there yet."

**Nuance:** if all tasks arrive together, one sort by length and index is enough. That is Example 2.

#### What goes wrong if the clock is an `int`?

**What they are testing:** whether you check the range, and whether you look closely at the effect.

**How to reason:** find the largest time, then ask where the code compares it.

**What I say:** "The clock can reach about 10^14, so an `int` wraps to a negative number. In the version that scans all tasks, that gives wrong answers. With the tasks from the overflow test, three runs of 10^9 make the clock negative. Then no task seems to have arrived, and the clock jumps to the earliest arrival, 4. So task 4 runs before task 3, and I get `[0, 1, 2, 4, 3]`."

**Nuance:** in the heap version, an `int` happens to survive with these limits. No arrival is later than 10^9, and one run adds at most 10^9. So before the clock can pass 2^31 − 1, there is a decision at a time of at least 10^9, and there all tasks are unlocked. After that the clock is not compared any more. In 200,000 random tests with long tasks I saw no difference. But that is an accident of the limits. `long` is right without such an argument.

#### Is `tasks[x][1] - tasks[y][1]` as a comparator a bug here?

**What they are testing:** whether you know the reason behind a rule.

**How to reason:** a subtraction fails when the difference does not fit in an `int`. Compute the largest difference.

**What I say:** "With these limits it isn't. Lengths are between 1 and 10^9, so a difference is at most 999,999,999 in absolute value. It becomes a bug as soon as large negative values are possible. `Integer.compare` costs nothing and is always right, so I use it anyway."

**Nuance:** the lesson [[a1-comparable-comparator|Comparable and Comparator]] covers comparators. The missing second key would be the more serious mistake in this problem.

### About complexity

#### There is a `while` inside the `for`. Why isn't that O(n²)?

**What they are testing:** whether you can count work over the whole run and not only per round.

**How to reason:** follow the variable that the inner loop changes.

**What I say:** "The inner loop raises `next`, and nothing ever lowers it. It goes from 0 to n once during the whole program. One round may unlock many tasks, but then the other rounds unlock fewer. In total there are n insertions."

**Nuance:** counting this way over all rounds is called amortized analysis.

## 10. Follow-up questions the interviewer might ask

**"A shorter task may interrupt the running one."**
Now an arrival is a decision, too. Keep the remaining length in the heap. Run the top until it ends or until the next arrival, whichever comes first, and put the rest back. There are at most 2n such steps, so O(n log n) time and O(n) space.

**"There are k processors."**
Add a second heap with the times at which the processors become free. The clock goes to the later of the next free time and the next arrival. O(n (log n + log k)) time, O(n + k) space. [[nc-meeting-rooms-iii|Meeting Rooms III]] uses such a heap of rooms.

**"Tasks arrive while the program runs."**
There is no array to sort then. The heap stays, and new tasks go into it when they come in. O(log n) per task.

**"Return the average waiting time."**
When a task is taken, add `time − arrival` to a sum. If 10^5 tasks of length 10^9 arrive together, the sum is about 5 · 10^18. That still fits in a `long`, whose largest value is about 9.2 · 10^18. O(n log n) time.

**"A long task may wait forever. How would you prevent that?"**
As long as shorter tasks keep arriving, it is always overtaken. A common remedy is to raise a task's priority with its waiting time, which is called aging. If the priority is `length − waited`, all waiting tasks improve equally fast. Then the order by `length + arrival` never changes while they wait, and the same heap works. O(n log n) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Letting the clock tick by 1.** A single pause can take almost 10^9 steps.
- **Breaking ties by arrival time.** The statement says index.
- **Thinking that one sort is enough.** Arrival and length are two orders, and both are needed at the same time.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Setting the clock to the next arrival without `Math.max`
> `[[1, 10], [5, 3], [6, 1]]` gives `[0, 1, 2]` instead of `[0, 2, 1]`. The clock goes back from 11 to 5, and task 2 seems not to have arrived.

> [!MISTAKE] A comparator that compares only the length
> Four equal tasks `[[4, 2], [4, 2], [4, 2], [4, 2]]` came out as `[0, 3, 2, 1]`. Both official examples still pass, so they do not reveal the mistake.

> [!MISTAKE] Unlocking tasks only when the heap is empty
> Example 1 gives `[0, 2, 1, 3]` instead of `[0, 2, 3, 1]`. Task 3 arrives while task 1 is still waiting, and it is not noticed.

- **Sorting `tasks` itself:** the numbers are lost. The six tasks from the dry run then give `[0, 1, 3, 4, 2, 5]`, which are positions in the sorted array.
- **An `int` clock** in the scanning version: `[0, 1, 2, 4, 3]` for the overflow test.
- **Taking from an empty heap:** without the jump, `poll()` returns `null`, and converting it to `int` throws a `NullPointerException`.

## 12. Pattern recognition

**The pattern:** unlock by one key, choose by another. Sort by the first key, and keep the unlocked items in a heap ordered by the second.

**Signals in the problem statement:**

- Items become available over time, or from some limit on.
- Among the available ones, the best by a different measure is needed, again and again.
- The numbers for time are huge, but the number of events is small.

**Related problems in this list:**

- [[nc-ipo|IPO]]: projects are unlocked by capital and chosen by profit. The same loop.
- [[nc-meeting-rooms-iii|Meeting Rooms III]]: several rooms, and meetings that wait for one.
- [[nc-task-scheduler|Task Scheduler]]: one processor again, but you choose the order yourself, and equal tasks need a pause.
- [[cses-tasks-and-deadlines|Tasks and Deadlines]]: why "shortest first" is a good idea when all tasks are there from the start.

**Takeaway:** when a problem has two orders, don't try to fit them into one sort. Use the sorted array for the one that only moves forward, and the heap for the one that changes.

## 13. 60-second revision card

**Key insight:** decisions happen only when the processor is free. Then two questions matter: who has arrived (sorted array with one index) and who is the best (min-heap by length, then index).

**Invariant:** at each choice, the heap contains exactly the tasks that have arrived and have not run.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Single-threaded CPU: sorted arrivals and a min-heap" fragment="public int[] getOrder(int[][] tasks)"
int n = tasks.length, next = 0;
Integer[] byArrival = new Integer[n];
for (int i = 0; i < n; i++) byArrival[i] = i;
Arrays.sort(byArrival, Comparator.comparingInt((Integer i) -> tasks[i][0]));
PriorityQueue<Integer> waiting = new PriorityQueue<>(
        Comparator.comparingInt((Integer i) -> tasks[i][1]).thenComparingInt(i -> i));
int[] order = new int[n];
long time = 0;
for (int k = 0; k < n; k++) {
    if (waiting.isEmpty()) time = Math.max(time, tasks[byArrival[next]][0]);
    while (next < n && tasks[byArrival[next]][0] <= time) waiting.add(byArrival[next++]);
    order[k] = waiting.poll();
    time += tasks[order[k]][1];
}
return order;
```

**Main traps:**

- The clock is a `long`, jumps over pauses, and never goes back.
- Ties go to the smaller index, so the comparator needs a second key.
- Unlock before you choose, in every round.
- Return the original indices.

**What to say in one breath:** "I sort the indices by arrival and keep the waiting tasks in a min-heap by length, then index. Whenever the processor is free, I jump to the next arrival if nobody is waiting, add everyone who has arrived, and take the top. Each task goes through the heap once, so it's O(n log n)."
