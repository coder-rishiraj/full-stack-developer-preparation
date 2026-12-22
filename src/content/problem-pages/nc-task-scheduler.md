---
problemId: nc-task-scheduler
title: Task Scheduler
source: neetcode
sourceUrl: https://leetcode.com/problems/task-scheduler/
difficulty: medium
patterns: [heap, greedy, counting, queue]
relatedLessons: [a7-priority-queues, a10-heap-greedy, a5-queue, a2-hashing, a10-local-vs-global]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A processor works in slots of equal length. In each slot it either runs one task or stays idle. Every task has a label from `A` to `Z`, and tasks with the same label are of the same kind.

After a task has run, the next task with the same label must wait: at least `n` slots have to lie between them. In those slots the processor may run other labels or do nothing. The order of the tasks is up to you.

Return the smallest number of slots, idle ones included, in which all tasks can be finished.

**Example 1**

- Input: `tasks = ['A', 'A', 'A', 'B', 'B', 'B'], n = 2`
- Output: `8`
- Why: one plan is `A B _ A B _ A B`, where `_` is an idle slot. Between two As there are always two other slots.

**Example 2**

- Input: `tasks = ['A', 'C', 'A', 'B', 'D', 'B'], n = 1`
- Output: `6`
- Why: `A B C D A B` never idles. Six tasks cannot take fewer than six slots.

**Example 3**

- Input: `tasks = ['A', 'A', 'A', 'B', 'B', 'B'], n = 3`
- Output: `10`
- Why: `A B _ _ A B _ _ A B`. With a longer wait, the same tasks need two idle slots each time.

**What the problem statement guarantees**

- There are between 1 and 10^4 tasks.
- Every label is an uppercase English letter.
- 0 ≤ n ≤ 100.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the labels of a small case on paper slips and lay them into numbered slots. Start with `A A A B B C` and n = 2.
3. Say which label you put down first, and why.
4. Write a program that fills the slots the way you did.
5. Then ask: which labels decided the length of the plan, and which ones only filled holes?

> [!HINT] Hint 1: a small nudge
> The order in the input does not matter, only how many copies each label has. Which label gives you the most trouble if you leave it until the end?

> [!HINT] Hint 2: the kind of tool you need
> Be greedy: in every slot, run the ready label with the most copies left. A max-heap finds that label, and a queue holds the labels that are waiting. This already solves the problem.

> [!HINT] Hint 3: almost the whole plan
> Look at the label with the most copies, say `most` of them. It cuts the plan into `most − 1` blocks of `n + 1` slots, plus one last slot. Labels that tie with it each add one slot at the end. All other labels go into the blocks. If they do not fit, the blocks grow and nothing is idle. So the answer is the larger of two numbers.

**Check yourself before revealing the walkthrough**

- [ ] I get 8, 6 and 10 for the three examples
- [ ] I get 7 for `A A A B B C` with n = 2
- [ ] n = 0 gives the number of tasks
- [ ] I can explain why no plan can be shorter than my answer
- [ ] I can explain why a plan of that length always exists

## 3. Interview script: understand the problem (≈4 min)

**Me:** I have tasks with letters, and one processor. Each slot runs one task or nothing. Two tasks with the same letter need a gap of `n`. Let me be careful with that number: does a gap of 2 mean that there are two slots between them, or that the second comes two slots later?

**Interviewer:** Two slots between them. If A runs in slot 0, it can run again in slot 3.

**Me:** So the distance is `n + 1`. I'll write that down, because it's an easy place to be off by one. May I reorder the tasks freely?

**Interviewer:** Yes. The order in the array means nothing.

**Me:** Then I only need the count of each letter. Do I return the plan itself?

**Interviewer:** Only its length.

**Me:** And idle slots at the end? After the last task, I don't have to wait for the gap?

**Interviewer:** Right. You stop when the last task is done.

**Me:** Let me do one by hand: `A A A B B C` with n = 2. A has three copies, so I start with A. Then B and C fill the gap: `A B C`. Now A is ready again, then B: `A B`. In slot 5 only A is left, and it ran in slot 3, so it has to wait until slot 6. That gives `A B C A B _ A`, seven slots for six tasks.

**Interviewer:** Could you avoid the idle slot?

**Me:** No. Three As need slots like 0, 3 and 6. That alone is seven slots. So the letter with the most copies sets a lower limit. I'd like to come back to that.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ tasks.length ≤ 10^4 | Trying orders is hopeless. Anything close to linear is fine. |
| Labels are `A` to `Z` | There are only 26 counters. A scan over all of them is a small constant. |
| 0 ≤ n ≤ 100 | A plan can be about 100 times longer than the task list. The longest answer is 9999 · 101 + 1 = 1,009,900 slots, so an `int` is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `n` slots lie between two equal labels | The next run is possible `n + 1` slots later, not `n`. |
| The order of the input means nothing | I count the letters and forget the array. |
| Only the length is needed | A formula is allowed. I don't have to build a plan. |
| No waiting after the last task | The last block of the plan is shorter than the others. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array should stay unchanged | Sorting it would work too, but the caller may still need it. |

### Edge cases I will keep in mind

- n = 0: no waiting, so the answer is the number of tasks. Example: `A C C C`.
- A single task with n = 100: the answer is 1.
- One label only: `A A A A` with n = 3 gives 13.
- More tied labels than fit into one block: `A A B B C C D D` with n = 2.
- Every label appears once: no waiting either.

## 4. Think out loud: from first idea to best solution

> "I could try every order and take the shortest plan. That is correct and useless beyond a dozen tasks. Then I notice that one choice per slot is always safe: the ready letter with the most copies left. That gives a simulation with 26 checks per slot. A heap and a queue avoid the scans and skip the idle time. In the end I look at what decides the length, and it is only the largest count. Then no simulation is needed."

### Approach 1: Try every order (only for small inputs)

#### What I say out loud

> "The brute force fills the slots from left to right. In every slot it tries each letter that is ready, and goes on recursively. If no letter is ready, the slot stays idle. At the end I know the length of this plan, and I keep the smallest one."

#### Intuition

Every plan is a sequence of decisions, one per slot. If I try all decisions, the best plan is among them.

One saving is allowed from the start: I never idle while a letter is ready. Suppose a plan idles in a slot although some letter is ready. Take the next run of that letter and move it into the idle slot. It was ready, so the gap before it is fine. The gap after it only grows. So the plan is still valid and no longer than before.

```mermaid title="All decisions for A A A B B C with n = 2 (from the third slot on there is only one choice)"
flowchart TD
    R["start"] --> A["A"]
    R --> B["B"]
    R --> C["C"]
    A --> AB["AB, then CAB_A: 7"]
    A --> AC["AC, then BA_BA: 7"]
    B --> BA["BA, then CBA__A: 8"]
    B --> BC["BC, then AB_A__A: 9"]
    C --> CA["CA, then B_AB_A: 8"]
    C --> CB["CB, then A_BA__A: 9"]
```

Notice where the good plans are: both plans of length 7 start with A, the letter with the most copies. Whoever starts with another letter pays for it at the end.

#### Algorithm

1. Count the copies of each letter. `readyAt[c]` is the first slot in which letter c may run again. It starts at 0.
2. `search(slot, todo)`: if no task is left, return `slot`.
3. For each letter with copies left and `readyAt ≤ slot`: run it, search on with `slot + 1`, and undo the change.
4. If no letter was ready, search on with `slot + 1` and nothing changed.
5. Return the smallest result.

#### Why it is correct

- **Only valid plans:** a letter runs only if its `readyAt` has been reached, and `readyAt` is set to `slot + n + 1` after each run.
- **No better plan is missed:** all ready letters are tried in every slot. Idling while a letter is ready never helps, as shown above.

#### Dry run

`A A A B B C`, n = 2. These are the first two plans that the code finishes, and the undo steps between them. `_` marks an idle slot.

| Slot | Plan so far | Ready letters with copies left | What happens |
|---|---|---|---|
| 0 | (empty) | A, B, C | try A first |
| 1 | A | B, C | A waits until slot 3; try B |
| 2 | AB | C | only C is ready |
| 3 | ABC | A | A is ready again |
| 4 | ABCA | B | B is ready again |
| 5 | ABCAB | none | one A is left, ready in slot 6: idle |
| 6 | ABCAB_ | A | run A |
| 7 | ABCAB_A | none left | 7 slots: the best so far |
| 1 | A | B, C | **undo** back to slot 1; B was tried, now C |
| 2 | AC | B | only B is ready |
| 3 | ACB | A | run A |
| 4 | ACBA | none | B is ready in slot 5: idle |
| 5 | ACBA_ | B | run B |
| 6 | ACBA_B | A | run A |
| 7 | ACBA_BA | none left | 7 slots: no improvement |

The remaining four plans have 8, 9, 8 and 9 slots. The answer is 7. The method `search` was called 46 times for 6 plans.

#### Java code

```java title="Approach 1: try every order (only for small inputs)"
class Solution {
    public int leastInterval(char[] tasks, int n) {
        int[] left = new int[26];                // copies still to run, per letter
        for (char t : tasks) {
            left[t - 'A']++;
        }
        return search(left, new int[26], 0, tasks.length, n);
    }

    /** The fewest slots in total, if `slot` slots are used and `todo` tasks are still to run. */
    private static int search(int[] left, int[] readyAt, int slot, int todo, int n) {
        if (todo == 0) {
            return slot;
        }
        int best = Integer.MAX_VALUE;
        for (int c = 0; c < 26; c++) {
            if (left[c] == 0 || readyAt[c] > slot) {
                continue;                        // nothing left of this letter, or it is cooling down
            }
            int before = readyAt[c];
            left[c]--;
            readyAt[c] = slot + n + 1;
            best = Math.min(best, search(left, readyAt, slot + 1, todo - 1, n));
            left[c]++;                           // undo, so the next letter starts from the same state
            readyAt[c] = before;
        }
        if (best == Integer.MAX_VALUE) {         // no letter was ready: this slot stays idle
            best = search(left, readyAt, slot + 1, todo, n);
        }
        return best;
    }
}
```

#### Time complexity

**Exponential.** With m tasks and n = 0, every different order of the letters is tried. There are m! / (a! · b! · …) of them, where a, b, … are the counts. For four copies each of A, B and C that is 34,650 orders and 110,251 calls. For 10^4 tasks there is no hope.

#### Space complexity

**O(length of the plan)** for the call stack, because each slot is one call. That is a second reason why it fits only small inputs. With one label there is only one plan to try, but 10^4 copies and n = 100 would need about a million nested calls. My run ended with a `StackOverflowError`.

#### The bridge to the next approach

> "The search spends its time on choices that can't be better than another one. In the tree, the plans that start with A win, because A has the most copies. The danger is always the same: copies of one letter pile up, and at the end I wait for them. So I want to run the letter with the most copies left whenever it's ready. If I can prove that this choice is safe, one path through the tree is enough."

### Approach 2: Greedy simulation, scan the 26 counts

#### What I say out loud

> "I go slot by slot. Among the letters that are ready, I run the one with the most copies left. If none is ready, the slot is idle. For each slot I scan 26 counters. I still have to argue why this choice never hurts."

#### Intuition

A **greedy** algorithm makes the choice that looks best now and never takes it back. That is only allowed with a proof. (The lesson [[a10-local-vs-global|Local vs Global Optimum]] shows greedy rules that fail.)

The feeling behind the rule: a letter with many copies needs many gaps. Each time I run it early, one of its gaps starts early, and other letters can use that gap.

#### Algorithm

1. Count the letters. Set `slot = 0`, `todo = number of tasks`.
2. While `todo > 0`: scan the 26 letters. Among those with copies left and `readyAt ≤ slot`, pick the one with the most copies left.
3. If there is one, run it: one copy less, one task less, `readyAt = slot + n + 1`.
4. Add 1 to `slot` in any case.
5. Return `slot`.

#### Why it is correct

The plan is valid, because only ready letters run. It remains to show that the greedy choice is part of some shortest plan.

Say that A and B are both ready, and that A has at least as many copies left. Take a shortest plan that runs B now. I turn it into an equally long plan that runs A now.

Compare the next runs of the two letters one by one: the first run of A with the first run of B, the second with the second, and so on. Exchange the labels of the first pair, then the second pair, and stop as soon as it is safe to stop. It is safe after a pair if B's following run comes at least n + 1 slots after the slot that B has now received, or if B has no following run.

- **It does stop.** A has at least as many runs as B. So at the latest it stops after B's last run.
- **B is fine** where the exchange stops. That is the stopping rule.
- **A is fine too.** In each exchanged pair, B's old slot lies before A's old slot. For the first pair that is true because B ran now. For a later pair it is true because the exchange had not stopped before: B's run came too early after A's previous run, and A's own run cannot come that early. So A's last exchanged run moved to an earlier slot, and the distance to A's following run grew.
- **The start is fine**, since both letters are ready now.

The set of used slots is the same, so the length is the same. Repeating this for every slot turns a shortest plan into the greedy plan.

#### Dry run

`A A A B B C`, n = 2.

| Slot | Copies left A, B, C | readyAt A, B, C | Choice | Why |
|---|---|---|---|---|
| 0 | 3, 2, 1 | 0, 0, 0 | A | all are ready, A has the most |
| 1 | 2, 2, 1 | 3, 0, 0 | B | A waits, B has more than C |
| 2 | 2, 1, 1 | 3, 4, 0 | C | only C is ready |
| 3 | 2, 1, 0 | 3, 4, 5 | A | A is ready again |
| 4 | 1, 1, 0 | 6, 4, 5 | B | B is ready, A is not |
| 5 | 1, 0, 0 | 6, 7, 5 | idle | the last A waits for slot 6 |
| 6 | 1, 0, 0 | 6, 7, 5 | A | done |

The answer is 7. The rows show the counts before the choice.

#### Java code

```java title="Approach 2: greedy simulation, scan the 26 counts"
class Solution {
    public int leastInterval(char[] tasks, int n) {
        int[] left = new int[26];                // copies still to run, per letter
        for (char t : tasks) {
            left[t - 'A']++;
        }
        int[] readyAt = new int[26];             // first slot in which the letter may run again
        int slot = 0;
        int todo = tasks.length;
        while (todo > 0) {
            int pick = -1;
            for (int c = 0; c < 26; c++) {
                if (left[c] > 0 && readyAt[c] <= slot && (pick == -1 || left[c] > left[pick])) {
                    pick = c;
                }
            }
            if (pick != -1) {                    // otherwise the slot stays idle
                left[pick]--;
                todo--;
                readyAt[pick] = slot + n + 1;
            }
            slot++;
        }
        return slot;
    }
}
```

#### Time complexity

**O(m + T · 26)**, where m is the number of tasks and T is the length of the plan. T is at most (m − 1)(n + 1) + 1. For 10^4 copies of one letter and n = 100, the loop runs 1,009,900 times. That is about 26 million checks, a fraction of a second by the rough guide of 10^8 simple operations per second. So this version would pass.

#### Space complexity

**O(26) = O(1)**: two arrays with one entry per letter.

#### The bridge to the next approach

> "It's fast enough, but two things are wasteful. For each slot I look at all 26 letters to find a maximum. And with one letter and n = 100, I walk through 100 idle slots one by one. A max-heap gives me the largest count directly. The waiting letters become ready in the order in which they ran, so a plain queue holds them. And when nothing is ready, the front of the queue tells me how far I can jump."

### Approach 3: Max-heap for ready letters, queue for waiting ones

#### What I say out loud

> "Two containers. The heap holds the counts of the letters that may run now, largest on top. The queue holds the letters that are cooling down, each with the slot in which it becomes ready. In each round I move ready letters from the queue to the heap, run the top, and put it at the end of the queue if copies are left. If the heap is empty, I jump to the slot of the queue's front."

#### Intuition

A **max-heap** is a container that always gives you its largest entry, here in O(log 26) steps. The lesson [[a7-priority-queues|Priority Queues]] explains it. A letter is in exactly one of three states:

```mermaid title="The states of a letter"
flowchart LR
    H["ready: in the heap"] -->|"has the most copies: run it"| R["running in this slot"]
    R -->|"copies left"| Q["cooling: in the queue"]
    Q -->|"its slot is reached"| H
    R -->|"no copies left"| D["finished"]
```

Why is a plain queue enough for the waiting letters? Every letter waits equally long. So whoever ran first is ready first. The front of the queue is always the next one to become ready, and I never have to search in it.

The heap stores only counts, not letters. For the length of the plan it does not matter which letter runs.

#### Algorithm

1. Put the counts of all letters into the heap `ready`. The queue `cooling` is empty, `slot = 0`.
2. While one of them is not empty:
   - if `ready` is empty, set `slot` to the ready slot of the queue's front;
   - move every queue entry whose slot has been reached into `ready`;
   - take the largest count and lower it by 1. If copies are left, add `{left, slot + n + 1}` to the queue;
   - add 1 to `slot`.
3. Return `slot`.

#### Why it is correct

It makes the same choice as Approach 2: a ready letter with the most copies left. Ties may be broken differently, but the proof allows any tie. The jump skips only slots in which no letter is ready, and those are idle in Approach 2 as well.

The loop ends after the last task has run, with `slot` one past it. That is the number of slots.

#### Dry run

`A A A B B C`, n = 2. The queue entries are {copies left, ready slot}.

| Slot | Heap before the run | Runs, copies left after | Queue after |
|---|---|---|---|
| 0 | 3, 2, 1 | A, 2 left | {2, 3} |
| 1 | 2, 1 | B, 1 left | {2, 3} {1, 4} |
| 2 | 1 | C, 0 left | {2, 3} {1, 4} |
| 3 | 2 | A, 1 left | {1, 4} {1, 6} |
| 4 | 1 | B, 0 left | {1, 6} |
| 6 | 1 | A, 0 left | empty |

After slot 4, `slot` is 5 and the heap is empty. The front of the queue says 6, so the code jumps there. The answer is 6 + 1 = 7, after 6 rounds, one per task.

#### Java code

```java title="Approach 3: max-heap for ready letters, queue for waiting ones"
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.PriorityQueue;

class Solution {
    public int leastInterval(char[] tasks, int n) {
        int[] count = new int[26];
        for (char t : tasks) {
            count[t - 'A']++;
        }
        PriorityQueue<Integer> ready = new PriorityQueue<>(Collections.reverseOrder());
        for (int c : count) {
            if (c > 0) ready.add(c);
        }
        Deque<int[]> cooling = new ArrayDeque<>();   // {copies left, first slot it may run in again}
        int slot = 0;
        while (!ready.isEmpty() || !cooling.isEmpty()) {
            if (ready.isEmpty()) {
                slot = Math.max(slot, cooling.peek()[1]);   // nothing can run before this slot: skip the idle time
            }
            while (!cooling.isEmpty() && cooling.peek()[1] <= slot) {
                ready.add(cooling.poll()[0]);
            }
            int left = ready.poll() - 1;
            if (left > 0) {
                cooling.add(new int[] {left, slot + n + 1});
            }
            slot++;
        }
        return slot;
    }
}
```

#### Time complexity

**O(m log 26) = O(m)**. Each round runs one task, so there are exactly m rounds. A run puts its letter into the queue at most once, and later back into the heap at most once. The heap never has more than 26 entries. The length of the plan no longer matters: for 10^4 copies of one letter and n = 100 there are 10,000 rounds instead of 1,009,900.

#### Space complexity

**O(26) = O(1)**: heap and queue together hold each letter at most once.

#### The bridge to the next approach

> "I still play through the whole plan, although I'm only asked for its length. What decides that length? In my example, A forced the shape: `A . . A . . A`. B and C only filled the holes. If I know the largest count, I know the shape, and maybe I can write the length down directly."

### Approach 4: Count the blocks of the most frequent letter (recommended)

#### What I say out loud

> "Let `most` be the largest count. That letter cuts the plan into `most − 1` blocks of `n + 1` slots, and one last run. If several letters have that count, each of them needs one slot after the last block. So at least `(most − 1) · (n + 1) + ties` slots are needed. At least as many slots as tasks are needed too. The answer is the larger of the two, and I can show how to build a plan of that length."

#### Intuition

Take `A A A A B B C C C` with n = 2. A has four copies. Lay out three blocks of three slots, each starting with A, and the last A behind them. Then deal the other letters into the blocks, one per block. Start with the last block and go upwards. After the first block, continue in the next column of the last block.

```text
            column 0   1   2
block 0            A   C   _
block 1            A   B   C      B: blocks 2, 1
block 2            A   B   C      C: blocks 0, 2, 1
last slot          A

read row by row:   A C _ A B C A B C A       10 slots
formula:           (4 - 1) * (2 + 1) + 1  =  10
```

Notice two things. No block contains a letter twice. And the hole in the first block cannot be avoided: nine tasks do not fill ten slots, and the four As need ten.

What if the other letters do not fit into the holes? Then the blocks become longer than `n + 1`. Longer blocks only make the distances larger, so nothing has to be idle. Example 2, `A C A B D B` with n = 1, has two letters with two copies:

```text
block 0            A   B   C   D      longer than n + 1 = 2: no idle slot
last slots         A   B

read row by row:   A B C D A B               6 slots
formula:           (2 - 1) * (1 + 1) + 2  =  4, but there are 6 tasks
```

#### Algorithm

1. Count the letters and remember the largest count `most`.
2. Count how many letters have exactly `most` copies: `ties`.
3. Return the larger of `tasks.length` and `(most − 1) · (n + 1) + ties`.

#### Why it is correct

**No plan is shorter.**

- Each slot runs at most one task, so at least `tasks.length` slots are needed.
- Take the `ties` letters with `most` copies. Their first runs are in different slots, so one of them starts in slot `ties − 1` or later, counted from 0. From its first to its last run, that letter needs `(most − 1) · (n + 1)` more slots. So its last run is in slot `(most − 1) · (n + 1) + ties − 1` or later. Counting slot 0, the plan has at least `(most − 1) · (n + 1) + ties` slots.

**A plan of that length exists.** Build it as in the picture. If `most` is 1, no letter repeats, and any order works. Otherwise there are `most − 1` blocks:

1. Each block starts with the tied letters, always in the same order. The last row contains only the tied letters.
2. Go through the other letters, all copies of one letter after another. Deal them to the blocks from the last block up to the first, and start again at the last block.
3. Fill every block that has fewer than `n + 1` entries with idle slots.

*Every block has at least `n + 1` slots, and equal letters are at least that far apart.* The other letters have at most `most − 1` copies, so no block gets the same letter twice. Within one column, the distance between equal letters is one or more full blocks. When a letter moves on to the next column, it does so in a later block than the one it left. There it stands one column further right, which only adds distance.

*The length is right.* Let `free` be `(most − 1) · (n + 1 − ties)`, the room beside the tied letters.

- If the other letters are at most `free`, no block gets more than `n + 1` entries. After filling up with idle slots, the plan has `(most − 1) · (n + 1) + ties` slots.
- If they are more than `free`, they are dealt evenly, so every block gets at least `n + 1` entries. No idle slot is needed, and the length is `tasks.length`. This includes the case of more ties than `n + 1`.

**The 30-second version to say to the interviewer:**

> "The most frequent letter needs `most` runs that are `n + 1` apart, and each tied letter needs its own slot at the end. That gives a lower bound. The number of tasks is another one. To reach the larger one, I put the tied letters at the front of `most − 1` blocks and deal the rest evenly over the blocks. If they don't fill the blocks, I add idle slots and hit the first bound. If they overfill them, nothing is idle and I hit the second."

#### Dry run

`A A A B B C`, n = 2.

| Step | Value | What happens |
|---|---|---|
| read A, A, A | counts A = 3, `most` = 3 | `most` follows the largest count: 1, 2, 3 |
| read B, B, C | counts B = 2, C = 1, `most` = 3 | no count passes 3 |
| scan the counts | `ties` = 1 | only A has 3 copies |
| blocks | (3 − 1) · (2 + 1) + 1 = 7 | two blocks of three slots, and the last A |
| compare | max(6, 7) = 7 | one slot must stay idle |

The answer is 7.

#### Java code

```java title="Approach 4: count the blocks of the most frequent letter (recommended)"
class Solution {
    public int leastInterval(char[] tasks, int n) {
        int[] count = new int[26];
        int most = 0;                            // copies of the most frequent letter
        for (char t : tasks) {
            most = Math.max(most, ++count[t - 'A']);
        }
        int ties = 0;                            // how many letters have that many copies
        for (int c : count) {
            if (c == most) ties++;
        }
        return Math.max(tasks.length, (most - 1) * (n + 1) + ties);
    }
}
```

#### Time complexity

**O(m)** for m tasks: one pass over the tasks and one over 26 counters. That is about 10^4 steps. In the worst case an algorithm must look at every task, because changing one label can change the answer. So O(m) is optimal.

#### Space complexity

**O(26) = O(1)** for the counters.

## 5. Comparison table

m = number of tasks, n = the required gap, T = length of the plan, at most (m − 1)(n + 1) + 1. The number of labels, 26, counts as a constant. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | exponential in m | exponential in m | O(T) call stack |
| 2. Greedy simulation, scan the 26 counts | O(m + T) | O(m · (n + 1)) | O(1) |
| 3. Max-heap for ready letters, queue for waiting ones | O(m) | O(m) | O(1) |
| 4. Count the blocks of the most frequent letter | O(m) | O(m) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | Correct without any clever argument | Useless beyond about a dozen tasks | To test the other versions |
| 2. Greedy simulation, scan the 26 counts | Short; follows the statement; can print the plan | Walks through idle slots; needs the exchange argument | If the formula does not come to you |
| 3. Max-heap for ready letters, queue for waiting ones | Skips idle time; adapts to many variations | More code; needs the same argument | With many labels, different gaps, or tasks that arrive later |
| 4. Count the blocks of the most frequent letter | A few lines; no simulation | Useless without the proof; breaks when the rules change | The answer to this exact question |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, together with its two bounds. The code is about ten lines, and the thinking is in the argument. An interviewer who sees only the formula will ask where it comes from, so say it before you write it.

**Is it optimal?** Yes: O(m) time and constant space, and all tasks must be looked at.

**When Approach 3 is better:** as soon as the question changes. If each label has its own gap, or tasks arrive while the processor works, the formula no longer applies, and the simulation still does. If you are not sure about the formula, code Approach 3. It has the same running time up to a constant factor, and it is a complete answer.

**When to stop:** after you have traced one case with idle slots and one without. The two parts of the maximum are the two cases, and each needs one test.

## 7. Interview script: code it and test it

### What I say while coding

> "I count the letters in an array of 26. While counting I keep the largest count, so I don't need a second pass for it."

> "Then one pass over the counters: how many letters reach `most`? That can't be done in the first pass as easily, because `most` still changes there."

> "The return line has the two lower bounds. `(most - 1) * (n + 1) + ties` is the plan with idle slots. `tasks.length` is the plan without them. It is at most 9999 · 101 + 1, so there's no overflow."

### Testing out loud

**Normal case:** `A A A B B C`, n = 2. `most` = 3, `ties` = 1, so 2 · 3 + 1 = 7. There are 6 tasks. The answer is 7. Correct.

**Example 2, no idle slot:** `A C A B D B`, n = 1. `most` = 2, `ties` = 2, so 1 · 2 + 2 = 4. There are 6 tasks, so the answer is 6. Correct.

**n = 0:** `A C C C`. `most` = 3, `ties` = 1, so 2 · 1 + 1 = 3. There are 4 tasks: 4. Correct.

**A single task:** `A`, n = 100. `most` = 1, `ties` = 1, so 0 · 101 + 1 = 1. Correct.

**One label only:** `A A A A`, n = 3. 3 · 4 + 1 = 13. The plan is `A _ _ _ A _ _ _ A _ _ _ A`. Correct.

**More ties than a block has slots:** `A A B B C C D D`, n = 2. `most` = 2, `ties` = 4, so 1 · 3 + 4 = 7. But there are 8 tasks: 8, with the plan `A B C D A B C D`. Correct.

**Every label once:** `A B C D E F`, n = 5. `most` = 1, `ties` = 6, so 0 · 6 + 6 = 6. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What the gap means, free order, idle slots, only the length |
| Example by hand | 4 min | `A A A B B C` with n = 2, and why 7 is the minimum |
| Simulation in words | 6 min | Most copies first; heap and queue; O(m) |
| Derive the formula | 8 min | Blocks, ties, the case without idle slots |
| Code | 4 min | Two loops and one maximum |
| Trace | 5 min | One case with idle slots, one without, n = 0 |
| Challenges and follow-ups | the rest, about 14 min | Proof, printing the plan, different gaps |

**Where the time should go:** the derivation. The code takes a few minutes, whichever version you choose.

**If you get stuck:**

1. Draw the runs of the most frequent letter with empty slots between them. Fill in the others by hand.
2. If no formula appears after a few minutes, say: "I'll simulate it." Code Approach 2 or 3. Both are fast enough.
3. If the formula gives a wrong value for an example, compare it with the number of tasks. The maximum is what people forget.

## 9. Interviewer challenges

### About correctness

#### Your formula is a lower bound. How do you know that a plan of that length exists?

**What they are testing:** whether you can finish the argument, or have only memorised the formula.

**How to reason:** give a construction. Say where each letter goes and why equal letters are far enough apart.

**What I say:** "I build it. The tied letters stand at the front of `most − 1` blocks. The other letters are dealt over the blocks, one copy per block, always from the last block up to the first. No other letter has more copies than there are blocks, so no block gets it twice. If a block is shorter than `n + 1`, I fill it with idle slots. If the letters overfill the blocks, all blocks are long enough on their own."

**Nuance:** the direction matters. If I deal from the first block down, `A A A A B B C C C` with n = 2 becomes `A B C A B C A C _ A`. The last two Cs are in slots 5 and 7, with only one slot between them. Dealing upwards avoids this, because a letter that moves to the next column continues in a later block.

#### Why the letter with the most copies left? Why not any ready letter?

**What they are testing:** whether the greedy choice has a reason.

**How to reason:** look for a small case in which another choice is worse.

**What I say:** "Take `A B C C C` with n = 1. In alphabetical order I get `A B C _ C _ C`, seven slots. If C goes first, I get `C A C B C`, five slots. The letters with one copy are valuable as fillers, so I must not use them up while C still has all its gaps ahead. The exchange argument shows that starting with the largest count is never worse."

**Nuance:** the rule is about the copies that are *left*, not about the original counts.

#### Why do you take the maximum with the number of tasks?

**What they are testing:** whether you know when the formula alone is wrong.

**How to reason:** find a case with so many different letters that no slot is idle.

**What I say:** "The block formula assumes blocks of exactly `n + 1` slots. In Example 2 it gives 4 for 6 tasks, which can't be right. When the other letters overfill the blocks, they get longer, and the plan has no idle slot. Then the number of tasks is the answer."

**Nuance:** in the other case the formula is at least the number of tasks, so taking the maximum never does harm.

### About complexity

#### You call the heap version O(m). What happens to the log factor?

**What they are testing:** whether you treat the size of the alphabet consistently.

**How to reason:** ask how many entries the heap can have.

**What I say:** "It has one entry per label, so at most 26. That makes each heap operation at most about five comparisons deep, a constant. If the labels were arbitrary strings with k different values, it would be O(m log k)."

**Nuance:** the formula has no log factor even then: with a hash map it is O(m) expected time and O(k) space.

## 10. Follow-up questions the interviewer might ask

**"Return the plan, not only its length."**
Approach 2 or 3 can do it: store the letter with its count and append it, or `_` for an idle slot. That takes O(m + T) time and O(T) space for a plan of T slots. The block construction of Approach 4 works as well.

**"The tasks must run in the given order."**
Then there is nothing to choose. Keep the slot of the last run for each label. For each task, the slot is the larger of the current slot and `last + n + 1`. O(m) expected time with a hash map, O(k) space for k labels.

**"Each label has its own gap."**
A plain queue no longer works, because a letter that ran later may be ready earlier. A second heap ordered by the ready slot replaces it. But then the choice "most copies left" has no proof any more: the exchange argument needs equal gaps. I would say so, and call the result a heuristic.

**"Tasks arrive while the processor is working."**
Keep the heap and the queue. New tasks raise the count of their label. The heap has to find that entry, so store the counts outside and insert a fresh entry, ignoring outdated ones. O(log k) amortized per arrival for k labels. Without knowing the future, no rule can always be optimal.

**"Give the plan in blocks instead of single slots."**
In each block of `n + 1` slots, take the `n + 1` largest counts from the heap, and put them back after the block. The lesson [[a7-priority-queues|Priority Queues]] shows this version. O(m) time for 26 labels.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading the gap as a distance.** `n` slots lie between two equal labels, so the distance is `n + 1`.
- **Taking any ready letter.** The small counts are the fillers. If you use them first, you wait at the end.
- **Presenting the formula without a reason.** A lower bound alone proves nothing about the answer.
- **Counting the idle slots behind the last task.** Nobody has to wait after the end.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Forgetting the maximum with the number of tasks
> `A C A B D B` with n = 1 returns 4 instead of 6. Examples 1 and 3 still come out right.

> [!MISTAKE] Adding 1 instead of the number of ties
> `A A A B B B` with n = 2 returns 7 instead of 8. The last B has no slot.

> [!MISTAKE] `readyAt = slot + n`
> The gap is one slot too short. `A A A B B B` with n = 2 returns 6, as if there were no idle slots.

- **Computing `most * (n + 1)`:** this pays for a full block after the last run. Example 1 gives 9 instead of 8.
- **Putting the letter back into the heap at once:** then it can run in the next slot, without any gap. It has to go through the queue.
- **Taking from an empty heap:** `poll()` returns `null`, and `null - 1` throws a `NullPointerException`. Jump forward first, then move the ready letters, then take one.

## 12. Pattern recognition

**The pattern:** schedule equal items with a distance between them. The most frequent item decides, everything else fills gaps. Either simulate with "largest count first", or count the gaps.

**Signals in the problem statement:**

- Equal items must not be close to each other.
- The order is free, so only the counts matter.
- The question asks for a minimal length, and one item can force empty places.

**Related problems in this list:**

- [[nc-reorganize-string|Reorganize String]]: the case n = 1 without idle slots. You must also print the arrangement.
- [[nc-longest-happy-string|Longest Happy String]]: the same "largest count first", where two equal neighbours are allowed.
- [[nc-single-threaded-cpu|Single Threaded CPU]]: a processor with a heap, where the tasks arrive over time.
- [[nc-last-stone-weight|Last Stone Weight]]: a smaller exercise with a max-heap whose entries come back.

**Takeaway:** when a simulation gives the right length, ask what decided it. Here it is one letter, and a lower bound plus a construction replaces the whole simulation.

## 13. 60-second revision card

**Key insight:** the most frequent letter cuts the plan into `most − 1` blocks of `n + 1` slots. The other letters fill the blocks. If they overfill them, nothing is idle.

**Invariant of the simulation:** in every slot, the ready letter with the most copies left runs.

**Complexity:** O(m) time, O(1) space for 26 labels.

**Code skeleton:**

```java title="Task scheduler: two lower bounds" fragment="public int leastInterval(char[] tasks, int n)"
int[] count = new int[26];
int most = 0, ties = 0;
for (char t : tasks) most = Math.max(most, ++count[t - 'A']);
for (int c : count) if (c == most) ties++;
return Math.max(tasks.length, (most - 1) * (n + 1) + ties);
```

**Main traps:**

- The distance is `n + 1`, not `n`.
- Take the maximum with the number of tasks.
- Add one slot per tied letter, not one in total.
- The last block has no idle slots.

**What to say in one breath:** "The letter with the most copies needs `most − 1` blocks of `n + 1` slots, and each letter that ties with it needs one more slot at the end. That's a lower bound, and so is the number of tasks. Dealing the other letters evenly over the blocks reaches the larger of the two, so the maximum is the answer, in O(m)."
