---
problemId: nc-ipo
title: IPO
source: neetcode
sourceUrl: https://leetcode.com/problems/ipo/
difficulty: hard
patterns: [heap, priority-queue, greedy, sorting, two-heaps]
relatedLessons: [a10-heap-greedy, a7-two-heap-pattern, a7-priority-queues, a7-min-heap, a10-local-vs-global, a3-comparator-sorting]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You start with `w` units of capital and a list of `n` projects. Project `i` can be started only if you own at least `capital[i]` at that moment. When it is finished, you gain `profits[i]`.

You may finish at most `k` different projects, one after another. Choose them, and their order, so that your capital at the end is as large as possible. Return that final capital.

One sentence decides the whole problem: the required capital is a **condition, not a price**. You need to own `capital[i]`, but you do not spend it. Finishing a project never makes you poorer.

**Example 1:** `k = 2`, `w = 0`, `profits = [1, 2, 3]`, `capital = [0, 1, 1]` gives `4`.
With 0 you can start only project 0. It brings 1, so you own 1. Now projects 1 and 2 are both open. You have one pick left, and project 2 brings more: 1 + 3 = 4.

**Example 2:** `k = 3`, `w = 0`, `profits = [1, 2, 3]`, `capital = [0, 1, 2]` gives `6`.
You can do all three in the given order. Your capital goes 0, 1, 3, 6.

**What the problem statement guarantees**

- 1 ≤ k ≤ 10^5 and 1 ≤ n ≤ 10^5.
- 0 ≤ w ≤ 10^9.
- 0 ≤ profits[i] ≤ 10^4, so a profit is never negative.
- 0 ≤ capital[i] ≤ 10^9.
- The answer fits in a 32-bit signed integer.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. The code is short. The real work is finding the rule for the next project and convincing yourself that it is right.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write down three different rules for "which project next?" and try to break each one with a small example.
3. Write a slow version that follows your rule by looking at all projects each time.
4. Estimate its cost for the largest input.
5. Ask yourself: when my capital grows, what changes in the set of projects I can start?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the projects you can start right now. Is there ever a reason to take one of them that brings less than another one? Remember that you don't pay the required capital.

> [!HINT] Hint 2: the kind of tool you need
> Your capital never goes down, so a project that is open stays open. You need two orders at once: projects by required capital, to see which ones open next, and the open ones by profit, to pick the best. A sort can give one of these orders, and a priority queue the other.

> [!HINT] Hint 3: almost the whole plan
> Sort the projects by required capital. In each of up to k rounds, move every project that you can now afford from the sorted list into a max-heap of profits. Then take the top of the heap and add it to your capital. If the heap is empty, stop.

**Check yourself before revealing the walkthrough**

- [ ] My code returns 4 and 6 for the two examples
- [ ] It stops cleanly when no project is affordable, and when k is larger than n
- [ ] A project that became affordable three rounds ago can still be picked
- [ ] I can say why taking the largest affordable profit is never a mistake
- [ ] For n = k = 10^5 it does not look at all projects in every round

## 3. Interview script: understand the problem (≈5 min)

**Me:** I want to be sure about the required capital. If I own 5 and start a project that needs 5 and brings 2, do I end with 7 or with 2?

**Interviewer:** With 7. You need the capital, you don't spend it. The profits are net.

**Me:** Then my capital never goes down, because profits are at least 0. So once I can afford a project, I can afford it forever.

**Interviewer:** That's right.

**Me:** That's a big simplification. Projects run one at a time? I can't start two at once with the same money?

**Interviewer:** One after another. Each project at most once.

**Me:** "At most k": may I stop earlier? For example, if nothing is affordable?

**Interviewer:** Yes. Then you return what you have.

**Me:** Let me try a small case. Capital 0, three picks. The projects, as profit and required capital: 2 needs 1, 5 needs 4, 1 needs 0, 3 needs 1. At first only the third one is open. I own 1. Now 2 and 3 are open. If I take 2, I own 3, and the big one, which needs 4, stays closed. Then I take 3 and end with 6. If I take 3 first, I own 4, the big one opens, and I end with 9. So the choice matters, and the larger profit was better here.

**Interviewer:** Is it always better?

**Me:** I think so, because more money can only open more projects. I'll check that properly before I rely on it. Last question: with w up to 10^9 and 10^5 projects of up to 10^4, the sum is at most 2 · 10^9. That still fits in an `int`, whose limit is about 2.147 · 10^9.

**Interviewer:** Good, you can use `int`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, k ≤ 10^5 | One pass over all projects per round is up to 10^10 steps. Too many. About n log n is fine. |
| 0 ≤ profits[i] ≤ 10^4 | Capital never decreases. An open project stays open, and a pick never hurts. |
| 0 ≤ w, capital[i] ≤ 10^9 | An array indexed by capital is out of the question. Sort instead. |
| The answer fits in 32 bits | `int` is enough. The limits say the same: at most 10^9 + 10^5 · 10^4 = 2 · 10^9. |
| k may be larger than n | The loop must end when the projects run out. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The required capital is not spent | After a pick, `w += profit`, and nothing is subtracted. |
| Projects run one after another, each at most once | The state is my capital plus the set of finished projects. |
| I may do fewer than k projects | An early stop is a legal answer, not an error. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Owning exactly `capital[i]` is enough | "Minimum capital" means ≤, not <. |
| Only the final amount is asked for | I don't have to return which projects I took. |
| The input arrays should not be changed | I sort my own copy. |

### Edge cases I will keep in mind

- No project is affordable at the start: return `w`.
- k is larger than n, or larger than the number of projects I can ever reach.
- I get stuck in the middle: some projects are done, the rest stays closed.
- A project with profit 0 uses up a round and opens nothing.
- Everything is open from the start.
- The required capital equals `w` exactly.
- Equal profits.
- The largest values: `w` = 10^9 and a required capital of 10^9.

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the number of projects and **k** the number of picks. A project is **open** if its required capital is at most my current capital `w`. Otherwise it is **locked**.

All approaches use the example from the dialogue: `k = 3`, `w = 0`, `profits = [2, 5, 1, 3]`, `capital = [1, 4, 0, 1]`. The answer is 9.

### Approach 1: Try every order of projects (too slow)

#### What I say out loud

> "If I don't trust any rule, I can try everything. In each round I try every open project, go on with the new capital, and keep the best result. That is certainly right and certainly exponential. It gives me something to test a faster rule against."

#### Intuition

After each pick, the same question is left with one pick less and more capital. So a recursive method fits. A call `tryAll(k, w)` promises to return the best final capital with at most `k` more picks, starting from `w`, with the projects that are not done yet.

Each choice is made, explored, and undone, so that the next choice starts from the same state. This is called **backtracking**.

```mermaid title="All calls for the example: k picks left, w capital"
flowchart TD
    A["k=3, w=0"] -->|"project 2: +1"| B["k=2, w=1"]
    B -->|"project 0: +2"| C["k=1, w=3"]
    B -->|"project 3: +3"| D["k=1, w=4"]
    C -->|"project 3: +3"| E["k=0, w=6"]
    D -->|"project 0: +2"| F["k=0, w=6"]
    D -->|"project 1: +5"| G["k=0, w=9"]
```

Notice the two nodes in the middle. After project 0, I own 3, and project 1, which needs 4, is still locked. After project 3 I own 4, and it is open. The better pick today also opened more for tomorrow.

#### Algorithm

1. `tryAll(k, w)`: the result is at least `w`, because stopping is allowed.
2. If `k` is 0, return `w`.
3. For each project that is not done and open: mark it, call `tryAll(k - 1, w + profit)`, keep the larger result, unmark it.

#### Why it is correct

- Every sequence of at most k different projects in which each one is open at its turn corresponds to one path in the tree. So no legal plan is missed.
- A path contains only open projects that are not done, so no illegal plan is counted.
- Every node offers its own `w` as a result, which covers all plans that stop early.

#### Dry run

The calls in the order in which they happen. "done" lists the finished projects.

| Call | k | w | done | What happens |
|---|---|---|---|---|
| 1 | 3 | 0 | none | only project 2 is open: try it |
| 2 | 2 | 1 | 2 | projects 0 and 3 are open: try 0 first |
| 3 | 1 | 3 | 2, 0 | project 1 needs 4: locked. Try 3 |
| 4 | 0 | 6 | 2, 0, 3 | no picks left: return 6 |
| back in 2 | 2 | 1 | 2 | undo 3, undo 0; best is 6; now try 3 |
| 5 | 1 | 4 | 2, 3 | projects 0 and 1 are open: try 0 first |
| 6 | 0 | 6 | 2, 3, 0 | return 6; undo 0, then try 1 |
| 7 | 0 | 9 | 2, 3, 1 | return 9 |

The largest value is 9. It travels back up to the first call.

#### Java code

```java title="Approach 1: try every order (only for small n)"
class Solution {
    public int findMaximizedCapital(int k, int w, int[] profits, int[] capital) {
        return tryAll(k, w, profits, capital, new boolean[profits.length]);
    }

    /** The best final capital with at most k more projects, starting from w. */
    private static int tryAll(int k, int w, int[] profits, int[] capital, boolean[] done) {
        int best = w;                                  // stopping here is always allowed
        if (k == 0) {
            return best;
        }
        for (int i = 0; i < profits.length; i++) {
            if (!done[i] && capital[i] <= w) {
                done[i] = true;
                best = Math.max(best, tryAll(k - 1, w + profits[i], profits, capital, done));
                done[i] = false;                       // undo, so the next choice starts clean
            }
        }
        return best;
    }
}
```

#### Time complexity

**Exponential.** If all projects are open and k = n, the first round has n choices, the next one n − 1, and so on. The number of orders is n!, and each call loops over all n projects. I counted the calls for that case: 326 for n = 5, 109,601 for n = 8, and 9,864,101 for n = 10. For n = 20, there would be more than 10^18 orders.

#### Space complexity

**O(n)**: the `done` array, plus one stack frame per pick. The recursion is at most min(n, k) deep.

#### The bridge to the next approach

> "The tree contains the same set of projects in many orders. Most of those orders are pointless. Where does the choice matter? In the example, both 2 and 3 were open, and taking 3 was better. It gave more money, and more money opens more projects. Taking 2 first had no advantage that I could name."

> "So my guess is: always take the open project with the largest profit. A rule that takes the best-looking choice now and never looks back is called **greedy**. Greedy rules are often wrong, so I need an argument. Suppose the best open project is g, and somebody shows me an optimal plan that starts with another project. If g comes later in that plan, I move it to the front. It is open already, and all others now start with more money. If g is not in the plan, I replace the first project by g. It brings at least as much, so everything after it is still possible. Either way the plan stays as good. So starting with g is safe."

### Approach 2: Take the best open project, found by a scan (too slow)

#### What I say out loud

> "With that rule there is no tree any more. In each round I scan all projects, take the open one with the largest profit, mark it as done, and add its profit. If there is none, I stop. That's O(n · k)."

#### Intuition

Each round answers one question: which of the projects I can afford brings the most?

```text
project      0    1    2    3
profit       2    5    1    3
needs        1    4    0    1

round 1  w=0    locked locked OPEN   locked     take 2, w = 1
round 2  w=1    OPEN   locked done   OPEN       take 3, w = 4
round 3  w=4    OPEN   OPEN   done   done       take 1, w = 9
```

Notice that no project ever goes from open back to locked. Project 0 opens in round 2 and stays open until the end, although it is never picked.

#### Algorithm

1. `done` marks the finished projects.
2. Repeat up to k times:
   - scan all projects for the one that is not done, has `capital[i] <= w`, and has the largest profit;
   - if there is none, stop;
   - mark it as done and add its profit to `w`.
3. Return `w`.

#### Why it is correct

The exchange from the bridge, once more in order. Let **g** be the open project with the largest profit, and let P be an optimal plan for the current state. I want an equally good plan that starts with g.

1. **P is empty.** Doing g costs nothing and brings at least 0. So "only g" is at least as good.
2. **P contains g, but not first.** Move g to the front. It is open now, so it can be started. Every project that came before it in P now starts with the profit of g on top, so it is still open at its turn. Everything after g's old place has the same capital as before. The final amount is the same.
3. **P does not contain g.** Let p be the first project of P. It is open now, so its profit is at most that of g. Replace p by g. From then on, the capital is at least as large as in P, so all later projects are still open. The final amount is at least as large.

So some optimal plan starts with g. After g the same question is left, with k − 1 picks, and the argument applies again. This way of proving a greedy rule is called an **exchange argument**; the [[a10-heap-greedy|heap greedy lesson]] uses it for several problems.

Two facts of the statement carry the proof. The capital is not spent, and no profit is negative.

Stopping when nothing is open is right as well: `w` changes only through a pick, so nothing can open later.

#### Dry run

| Round | w before | Open projects (profit) | Pick | w after |
|---|---|---|---|---|
| 1 | 0 | 2 (1) | 2 | 1 |
| 2 | 1 | 0 (2), 3 (3) | 3 | 4 |
| 3 | 4 | 0 (2), 1 (5) | 1 | 9 |

The three rounds are used up. The result is 9.

#### Java code

```java title="Approach 2: scan for the best open project (O(n · k))"
class Solution {
    public int findMaximizedCapital(int k, int w, int[] profits, int[] capital) {
        boolean[] done = new boolean[profits.length];
        for (int round = 0; round < k; round++) {
            int best = bestAffordable(w, profits, capital, done);
            if (best == -1) {
                break;                     // nothing affordable is left, and w will not grow any more
            }
            done[best] = true;
            w += profits[best];
        }
        return w;
    }

    /** The index of the most profitable open project that w can start, or -1. */
    private static int bestAffordable(int w, int[] profits, int[] capital, boolean[] done) {
        int best = -1;
        for (int i = 0; i < profits.length; i++) {
            if (!done[i] && capital[i] <= w && (best == -1 || profits[i] > profits[best])) {
                best = i;
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n · min(n, k))**: a full scan of n projects per round, and at most min(n, k) successful rounds plus one that finds nothing. For n = k = 10^5 that is 10^10 checks, more than a minute by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(n)** for the `done` flags.

#### The bridge to the next approach

> "The rule is right, so I only have to find the best open project faster. What do I repeat? In every round I check all locked projects again, although most of them are far too expensive. And I compare all open projects again, although only a few are new."

> "Take the locked ones first. They open in order of their required capital: a project that needs 5 can't open before one that needs 3. If I sort by required capital, the open projects are always a prefix of the sorted list. One index marks the border, and it only moves forward."

> "Now the open ones. The set gets new members when I earn money, and loses its largest member when I pick. Insert, and remove the maximum: that is a max-heap. I don't even have to store which project it was. The profit is enough."

### Approach 3: Sort by capital, max-heap of profits (recommended)

#### What I say out loud

> "I sort the projects by required capital. An index `next` separates the open ones from the locked ones. In each round I first push the profits of all newly opened projects into a max-heap. Then I take the top and add it to my capital. If the heap is empty, I'm stuck and stop. Each project enters the heap at most once, so it's O(n log n) for everything."

#### Intuition

Two questions need two orders. "What opens next?" asks for the smallest required capital. "What should I do now?" asks for the largest profit. No single sorted order answers both.

A **max-heap** always has its largest element on top. Reading it is O(1), adding and removing are O(log s) for s elements. See the [[a7-min-heap|heap lesson]].

```mermaid title="The way of a project"
flowchart LR
    A["locked: sorted by required capital"] -->|"capital <= w"| B["open: max-heap of profits"]
    B -->|"the largest profit is on top"| C["done: w grows by the profit"]
    C -.->|"a larger w opens more"| A
```

Notice that the solid arrows go only to the right. A project never returns to an earlier box, so the total work is limited by the number of projects.

Here is the sorted list for the example, with the border after each round's unlocking:

```text
sorted by needs      needs 0   needs 1   needs 1   needs 4
profit                  1         2         3         5

round 1, w = 0            |                                 heap: 1
round 2, w = 1                                |             heap: 3 2
round 3, w = 4                                          |   heap: 5 2
```

Notice round 3. The 2 is still in the heap from round 2. A project that was not picked stays available.

#### Algorithm

1. Build pairs {capital, profit} and sort them by capital.
2. `unlocked` is an empty max-heap of profits. `next = 0`.
3. Repeat up to k times:
   - while `next < n` and the project at `next` needs at most `w`: push its profit and increase `next`;
   - if the heap is empty, stop;
   - remove the largest profit and add it to `w`.
4. Return `w`.

#### Why it is correct

**Invariant (after the inner loop of each round):** the heap holds the profits of exactly those projects that are open and not done.

- Everything before `next` was open when it was pushed, and `w` never decreases, so it is still open.
- The project at `next` needs more than `w`. Because of the sort, all projects behind it need at least as much, so they are locked.
- A picked project leaves the heap, and it cannot come back, because `next` never goes back.

So the top of the heap is the largest profit among the open projects. That is the choice of Approach 2, and the exchange argument shows that it is safe. An empty heap means that no project is open. Then `w` can never change again, and stopping is right.

**The 25-second version to say to the interviewer:**

> "Capital is never spent, so an open project stays open. If the best open project isn't first in an optimal plan, I can move it to the front or swap it in for the first one, and everything later is still affordable. So I always take the best open one. Sorting by capital tells me what opens, and the heap tells me the best."

#### Dry run

| Round | w before | Newly opened profits | `next` | Heap, largest first | Pick | w after |
|---|---|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 1 | 1 | 1 |
| 2 | 1 | 2, 3 | 3 | 3, 2 | 3 | 4 |
| 3 | 4 | 5 | 4 | 5, 2 | 5 | 9 |

The heap still holds 2 at the end, but there is no pick left. The result is 9.

#### Java code

```java title="Approach 3: sort by capital, max-heap of profits (recommended)"
import java.util.Arrays;
import java.util.Collections;
import java.util.PriorityQueue;

class Solution {
    public int findMaximizedCapital(int k, int w, int[] profits, int[] capital) {
        int n = profits.length;
        int[][] projects = new int[n][];
        for (int i = 0; i < n; i++) {
            projects[i] = new int[] {capital[i], profits[i]};
        }
        Arrays.sort(projects, (a, b) -> Integer.compare(a[0], b[0])); // cheapest to start first

        PriorityQueue<Integer> unlocked = new PriorityQueue<>(Collections.reverseOrder()); // profits, largest on top
        int next = 0;                                  // projects[next..] are still locked
        for (int round = 0; round < k; round++) {
            while (next < n && projects[next][0] <= w) {
                unlocked.add(projects[next][1]);
                next++;
            }
            if (unlocked.isEmpty()) {
                break;                                 // w cannot grow, so nothing will ever unlock
            }
            w += unlocked.poll();
        }
        return w;
    }
}
```

Java's `PriorityQueue` gives the smallest element first. `Collections.reverseOrder()` turns the order around.

#### Time complexity

**O(n log n + min(n, k) log n)**, which is **O(n log n)**.

- Building the pairs is O(n), and sorting them is O(n log n).
- The inner `while` runs at most n times *in total*, over all rounds, because `next` only grows. Each run pushes once: O(log n).
- Each round removes at most one element: O(log n). A round without an element ends the loop, so there are at most n + 1 rounds, even if k is larger.

For n = k = 10^5, I counted about 1.5 million comparisons in the sort and 3.1 million in the heap on a random input. The scan would need 10^10 checks.

#### Space complexity

**O(n)**: the array of pairs and the heap. `Arrays.sort` for objects also uses a temporary array of up to n / 2 references in current Java versions.

#### The bridge to the next approach

> "This is the version I would hand in. There is one variant worth knowing. The sort orders *all* projects, even those I never reach. If I keep the locked projects in a heap as well, I only pay for those that really open, and new projects may arrive while I work."

### Alternative: Two heaps, no sorting

#### What I say out loud

> "In place of the sorted array, I use a min-heap by required capital. Its top is the project that opens next. When it's affordable, I move it over into the max-heap of profits. The picture is the same: locked on the left, open on the right."

#### Intuition

The sorted array answers one question: which locked project needs the least? A min-heap answers it too, and it also accepts new projects later. This is the second form of the [[a7-two-heap-pattern|two-heap pattern]]: two different orders over the same items.

```text
round     locked: min-heap by needs            open: max-heap of profits
          (needs/profit)
start     0/1  1/2  1/3  4/5                   empty
1  w=0         1/2  1/3  4/5                   1
2  w=1                   4/5                   3 2
3  w=4                                         5 2
```

Notice that this is the picture of Approach 3 again. The border in the sorted array has become the gap between two heaps.

#### Algorithm

1. Put all projects into `locked`, a min-heap by required capital.
2. Up to k times: while the top of `locked` needs at most `w`, move its profit into `unlocked`. If `unlocked` is empty, stop. Otherwise add its top to `w`.

#### Why it is correct

If the top of `locked` needs more than `w`, all others in it do too. So after the inner loop, `unlocked` holds exactly the open projects that are not done. That is the invariant of Approach 3, and the rest of the argument is the same.

#### Dry run

Locked projects are written needs/profit.

| Round | w before | Moved over | `locked` afterwards | `unlocked`, largest first | Pick | w after |
|---|---|---|---|---|---|---|
| 1 | 0 | 0/1 | 1/2, 1/3, 4/5 | 1 | 1 | 1 |
| 2 | 1 | 1/2, 1/3 | 4/5 | 3, 2 | 3 | 4 |
| 3 | 4 | 4/5 | empty | 5, 2 | 5 | 9 |

#### Java code

```java title="Alternative: two heaps"
import java.util.Collections;
import java.util.PriorityQueue;

class Solution {
    public int findMaximizedCapital(int k, int w, int[] profits, int[] capital) {
        PriorityQueue<int[]> locked = new PriorityQueue<>((a, b) -> Integer.compare(a[0], b[0])); // {capital, profit}
        for (int i = 0; i < profits.length; i++) {
            locked.add(new int[] {capital[i], profits[i]});
        }
        PriorityQueue<Integer> unlocked = new PriorityQueue<>(Collections.reverseOrder());
        for (int round = 0; round < k; round++) {
            while (!locked.isEmpty() && locked.peek()[0] <= w) {
                unlocked.add(locked.poll()[1]);        // moves from one heap to the other, once
            }
            if (unlocked.isEmpty()) {
                break;
            }
            w += unlocked.poll();
        }
        return w;
    }
}
```

#### Time complexity

**O(n log n)** in the worst case: n insertions, up to n moves from one heap to the other, and up to min(n, k) picks, each O(log n).

If only u projects ever open, the rounds cost O(u log n). Filling `locked` with `add` still has a worst case of O(n log n). Building that heap in one step would be O(n), and then the total is O(n + u log n). For a small u, this saves the full sort.

#### Space complexity

**O(n)** for the two heaps together: each project is in at most one of them.

**When it is useful.** If new projects arrive between the rounds, the sorted array has to be rebuilt, but `locked.add` is O(log n). For a fixed input, Approach 3 has one heap less to explain.

## 5. Comparison table

n = number of projects, k = number of picks.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | exponential, up to about n! orders | the same | O(n) |
| 2. Scan for the best | O(n · min(n, k)) | the same | O(n) |
| 3. Sort plus max-heap | O(n log n) | O(n log n) | O(n) |
| Alt. Two heaps | O(n log n), less if few projects open | O(n log n) | O(n) |

No approach uses hashing or random choices, so there is no separate expected case.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | Needs no proof | Hopeless beyond about 10 projects | To test a greedy rule on small inputs |
| 2. Scan | A few lines; shows the rule without any structure | 10^10 checks at the limits | k is tiny, for example at most 10 |
| 3. Sort plus max-heap | Fast; one index and one heap | Needs all projects at the start | The interview answer |
| Alt. Two heaps | Accepts new projects at any time; no full sort | A second heap; more object traffic | Projects arrive over time, or few of them ever open |

## 6. Which solution to give, and when to stop optimizing

Give **Approach 3**. Start with the rule and its reason, name the O(n · k) scan in one sentence, and explain which two searches the sort and the heap replace.

**Is it optimal?** Every algorithm has to read the whole input in the worst case, since any project may be the decisive one. That is Ω(n). The sort and the heap add a factor of log n. I would not claim that this factor is proven to be necessary. But at the limits the whole run needs under 5 million comparisons, so there is nothing left to gain.

**When another version is better:** for k ≤ 10 or so, the scan is fine and shorter. For projects that arrive over time, take the two heaps.

**Where to stop:** after Approach 3 has survived the case "stuck in the middle". A shortcut such as "if `w` is at least the largest required capital, take the k largest profits" is a correct special case, but it adds a branch and does not improve the bound.

## 7. Interview script: code it and test it

### What I say while coding

> "Capital and profit belong together, so I build pairs. I sort by capital, with `Integer.compare`."

> "The heap holds only profits. After a project has opened, its required capital has no meaning any more."

> "`next` is the first locked project. I declare it outside the loop, because it must not start again in each round."

> "In a round, the order is: unlock, check, pick. The unlocking is a `while`, not an `if`, because one good project can open many others."

> "If the heap is empty here, I leave the loop. Without that check, `poll` returns `null`, and adding it to an `int` throws an exception."

> "The sum stays within `int`: at most 10^9 plus 10^5 times 10^4, which is 2 · 10^9."

### Testing out loud

**The main example:** heap 1, pick 1, w = 1. Heap 3, 2, pick 3, w = 4. Heap 5, 2, pick 5, w = 9. Correct.

**Example 1:** `k = 2, w = 0, profits = [1, 2, 3], capital = [0, 1, 1]`. Heap 1, pick 1, w = 1. Heap 3, 2, pick 3, w = 4. The rounds are over: 4.

**Nothing affordable:** `k = 5, w = 2, profits = [9, 9], capital = [3, 4]`. In round 1 nothing is pushed, the heap is empty, and the loop ends. The result is 2.

**k larger than n:** `k = 10, w = 1, profits = [1, 2], capital = [1, 1]`. Pick 2, w = 3. Pick 1, w = 4. In round 3, `next` is 2, which is n, so the `while` condition does not read past the end. The heap is empty: stop with 4.

**Stuck in the middle:** `k = 3, w = 0, profits = [1, 1, 9], capital = [0, 0, 3]`. Pick 1, pick 1, w = 2. The last project needs 3. The heap is empty: 2.

**Profit 0:** `k = 2, w = 0, profits = [0, 5], capital = [0, 1]`. Pick 0, w stays 0. Nothing opens, the heap is empty: 0.

**Everything open:** `k = 2, w = 5, profits = [4, 6, 5], capital = [5, 0, 3]`. All three are pushed in round 1. Pick 6, then 5: 5 + 6 + 5 = 16. This is "the k largest profits".

**Exactly enough capital:** `k = 2, w = 3, profits = [7], capital = [3]`. The test is `<=`, so the project opens: 10. Round 2 finds an empty heap.

**Equal profits:** `k = 2, w = 1, profits = [3, 3, 3], capital = [1, 1, 1]`. Pick 3, pick 3: 7. It does not matter which ones.

**Largest values:** `k = 1, w = 10^9, profits = [10^4], capital = [10^9]`. It opens, and the result is 1,000,010,000. That fits in an `int`.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Capital is not spent; one after another; stopping early |
| A small example by hand | 3 min | Two open projects, and the choice that matters |
| The rule and its proof | 7 min | Greedy choice, exchange argument, O(n · k) scan |
| Faster search | 5 min | Sorted by capital, border index, max-heap |
| Code | 8 min | About 20 lines |
| Test | 6 min | Main example, nothing affordable, stuck in the middle |
| Challenges and follow-ups | 9 min | What if capital is spent? New projects? |
| Buffer | 2 min | |

Put the time into the rule. The code is short, and an interviewer will ask "why is that right?" before anything else.

**If you don't see the rule:** write two open projects on paper, a small and a large one, and try to construct a case in which the small one is the better start. Each attempt fails for the same reason, and that reason is the proof.

**If you have the rule but not the speed:** write the scan. Then underline the two conditions in its `if`: "needs at most w" and "largest profit". Ask for each one which order would answer it at once.

**If the interviewer doubts the greedy rule:** offer the exhaustive search as a test for small inputs. That is a serious answer, and it is what the tests of this page do with thousands of random inputs.

## 9. Interviewer challenges

### About correctness

#### Greedy rules often fail. Why not here?

**What they are testing:** whether you can prove the rule or only believe in it.

**How to reason:** name the two properties that make the exchange work.

**What I say:** "Taking a project never costs me anything: the capital stays, and the profit isn't negative. So the project with the largest open profit leaves me at least as rich as any other choice. And money is all that counts for the future, because more capital opens at least the same projects. If an optimal plan starts differently, I can swap the best one in, and the rest stays possible."

**Nuance:** there is one more subtle point: by taking g now, I can't use it later. But using it later is never better, since it is open now and its profit is the same at any time. If profits changed with time, the rule could fail.

#### What if the required capital were really spent?

**What they are testing:** whether you know which assumption carries the proof.

**How to reason:** look for the step in the exchange that breaks.

**What I say:** "If the required capital were a price, with the profit as the revenue, a project could leave me poorer. Then 'open stays open' is wrong, and so is the claim that more profit is always better. With a limited budget and different costs it becomes a knapsack kind of problem, and the greedy rule is no longer safe."

**Nuance:** if the money is only tied up and comes back at the end of the project, nothing changes, because the projects run one after another. The statement says exactly that by calling the profits "pure".

#### Is it a problem to pick a project with profit 0?

**What they are testing:** care with "at most k".

**How to reason:** when does the heap offer a 0 at the top?

**What I say:** "A 0 is on top only if every open project has profit 0. Then my capital will not change, nothing new will open, and it doesn't matter whether I pick zeros or stop. The result is the same."

**Nuance:** I could stop as soon as the top is 0. It saves a few rounds and is not needed.

### About the data structures

#### Why not sort by profit and take the first affordable project each time?

**What they are testing:** whether you see why two orders are needed.

**How to reason:** follow the search when expensive projects have the best profits.

**What I say:** "It gives the right answer, if I start again from the top after each pick. But the most profitable projects may be locked for a long time, and I would walk past them in every round. If each project unlocks the next one, that is O(n) per round again. With the order by capital I never look at a locked project twice, except at the first one."

**Nuance:** a single pass over the list sorted by profit is wrong, not only slow. On the main example it checks 5, 3 and 2 while they are locked, takes 1, and ends with 1 instead of 9.

#### Why does the heap store only the profits?

**What they are testing:** whether you know what information is still needed.

**How to reason:** ask what is done with an element after it leaves the heap.

**What I say:** "After a project is open, its required capital plays no role any more. And I return only the amount. So the profit is all I need."

**Nuance:** if the interviewer also wants the list of chosen projects, I store the index and compare by `profits[index]`.

## 10. Follow-up questions the interviewer might ask

**"Return which projects you picked, in order."**
Store indices in the heap, with the comparator `Integer.compare(profits[b], profits[a])`, and append each picked index to a list. Still O(n log n) time and O(n) space.

**"New projects appear while you are working."**
Use the two heaps. A new project goes into `locked`, and the next round moves it over if it is affordable: O(log n) per arrival. If nothing is open, you wait for new projects and do not stop.

**"What is the smallest number of projects needed to reach a capital of at least T?"**
Run the same loop and stop as soon as `w` ≥ T. The number of rounds is the answer, or "impossible" if the heap runs empty before. The exchange argument also shows that after each number of rounds, the greedy capital is the largest possible one. So no other plan gets there earlier. O(n log n) time, O(n) space.

**"What is the smallest starting capital with which all n projects can be done?"**
Sort by required capital and do them in that order. Before project i in this order, you own `w` plus the profits of all earlier ones. So `w` must be at least `capital[i]` minus that sum, and the answer is the largest of these values, or 0 if none is positive. O(n log n) time, O(n) space for the sorted copy.

**"Some projects can have negative profits."**
Doing such a project never helps: it lowers the capital and opens nothing. Drop all projects with a negative profit at the start. The rest is the original problem. O(n log n).

**"Projects take different amounts of time, and you have a limit on the total time."**
Then a project has a cost, its time. A short project with a small profit can be better than a long one with a large profit. The exchange argument fails, and the problem contains the [[a11-knapsack|knapsack problem]]: if everything is open, you choose items with weights under a limit. With a total time limit T and everything open, dynamic programming takes O(n · T) time and O(T) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting the required capital.** With `w += profit - capital`, Example 1 gives 3 instead of 4, and the main example gives 4 instead of 9.
- **Taking the cheapest open project first**, "because it opens things early". Cheap says nothing about profit. On the main example, doing the projects in order of required capital gives 1 + 2 + 3 = 6 instead of 9.
- **Using the greedy rule without a reason.** Many similar problems break it. Say the exchange argument, even in one sentence.
- **Multiplying the loops.** The `while` inside the `for` does not make it O(n · k). The index only moves forward, so the inner loop runs at most n times in total.

### Implementation mistakes

Each result below comes from making that change in Approach 3 and running it.

> [!MISTAKE] `if` in place of `while` when unlocking
> Only one project opens per round. The main example gives 6 instead of 9, and Example 1 gives 3 instead of 4. Example 2 still gives 6, which is right, because there each round opens one project.

> [!MISTAKE] Unlocking only once, before the rounds
> The projects that your earnings would open never enter the heap. The main example, Example 1 and Example 2 all give 1.

> [!MISTAKE] No check for an empty heap
> With `k = 5, w = 2, profits = [9, 9], capital = [3, 4]`, `poll` returns `null`, and `w += null` throws a `NullPointerException`.

> [!MISTAKE] `<` in place of `<=`
> Example 1 gives 0: the project that needs 0 does not open with a capital of 0.

> [!MISTAKE] A min-heap for the profits
> Without `reverseOrder()`, the main example gives 6, and Example 1 gives 3. Example 2 hides the mistake, because there is only one open project at a time.

- **Leaving out `next < n`.** The main example reads past the end of the array in round 3 and throws an `ArrayIndexOutOfBoundsException`.
- **Sorting by profit and keeping the rest of the code.** The first project in the list is then locked, so nothing opens, and the main example gives 0.

## 12. Pattern recognition

**The pattern:** unlock by one key, choose by another. Sort by the condition that makes items available, keep the available ones in a heap ordered by what you want, and take the best one. The [[a10-heap-greedy|heap greedy lesson]] calls this shape "unlock then choose".

**Signals in the problem statement:**

- Items have two numbers: one says *when* they become available, the other *how good* they are.
- Your own progress, such as money or time, makes more items available and never fewer.
- In each step you choose one of the available items, and the set changes between the steps.

**Related problems in this list:**

- [[nc-single-threaded-cpu|Single-Threaded CPU]]: tasks open by time, and the shortest open task is next. The same loop with other keys.
- [[nc-task-scheduler|Task Scheduler]]: tasks are locked during a cooldown, and the most frequent open one is taken.
- [[nc-minimum-interval-to-include-each-query|Minimum Interval to Include Each Query]]: intervals open in order of their start, and the shortest one is on top.
- [[nc-last-stone-weight|Last Stone Weight]]: a max-heap that changes in each round, without the unlocking.
- [[nc-find-median-from-data-stream|Find Median from Data Stream]]: the other form of two heaps, split by size and not by a condition.

**Takeaway:** if a problem asks for the best item among those available, and availability only grows, sort all items by availability and order the available ones with a heap.

## 13. 60-second revision card

**Key insight:** the required capital is not spent, so an open project stays open, and the most profitable open one is always a safe next pick.

**Invariant:** after unlocking, the heap holds the profits of exactly the open projects that are not done.

**Complexity:** O(n log n) time, O(n) space. Each project enters and leaves the heap at most once.

**Code skeleton:**

```java title="IPO, core" fragment="public int findMaximizedCapital(int k, int w, int[] profits, int[] capital)"
int n = profits.length;
Integer[] byCapital = new Integer[n];
for (int i = 0; i < n; i++) byCapital[i] = i;
Arrays.sort(byCapital, (a, b) -> Integer.compare(capital[a], capital[b]));
PriorityQueue<Integer> unlocked = new PriorityQueue<>(Collections.reverseOrder());
int next = 0;
while (k-- > 0) {
    while (next < n && capital[byCapital[next]] <= w) unlocked.add(profits[byCapital[next++]]);
    if (unlocked.isEmpty()) break;
    w += unlocked.poll();
}
return w;
```

This compact version sorts indices, so the two arrays stay as they are.

**Main traps:**

- Add the profit, do not subtract the required capital.
- Unlock with `while`, and in every round.
- Stop when the heap is empty.
- The unlocking test is `<=`, and it needs the bound on the index.

**What to say in one breath:** "Sort by required capital. In each round, push the profits of everything I can now afford into a max-heap, take the largest, and add it to my capital. Stop after k rounds or when the heap is empty. Taking the best affordable project is safe, because it only makes me richer and everything else stays affordable: O(n log n)."
