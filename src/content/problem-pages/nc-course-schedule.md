---
problemId: nc-course-schedule
title: Course Schedule
source: neetcode
sourceUrl: https://leetcode.com/problems/course-schedule/
difficulty: medium
patterns: [graphs, cycle-detection, dfs, topological-sort]
relatedLessons: [a8-cycle-detection, a8-topological-sorting, a8-graph-representation, a1-recursion, a11-memoization, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are `numCourses` courses with the numbers 0 to `numCourses - 1`. A pair `[a, b]` in `prerequisites` means: you can take course a only after course b. Return `true` if it is possible to take all courses, and `false` if it is not. You do not have to say in which order.

**Example 1**

- Input: `numCourses = 2`, `prerequisites = [[1, 0]]`
- Output: `true`
- Why: take 0, then 1.

**Example 2**

- Input: `numCourses = 2`, `prerequisites = [[1, 0], [0, 1]]`
- Output: `false`
- Why: 1 needs 0, and 0 needs 1. Neither can be the first.

**Example 3** (an extra example)

- Input: `numCourses = 5`, `prerequisites = [[0, 1], [0, 2], [1, 3], [2, 3], [3, 4]]`
- Output: `true`
- Why: 4, 3, 1, 2, 0 works.

**Example 4** (an extra example)

- Input: the pairs of Example 3, and `[4, 2]` as well.
- Output: `false`
- Why: 2 needs 3, 3 needs 4, and 4 needs 2.

**What the problem statement guarantees**

- 1 ≤ numCourses ≤ 2000.
- 0 ≤ prerequisites.length ≤ 5000.
- 0 ≤ a, b < numCourses in each pair.
- All pairs are different.

The statement does not say that a and b are different courses. So a pair such as `[0, 0]` is possible.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The answer is only `true` or `false`, but you must be able to say why.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw Examples 3 and 4. What exactly makes the second one impossible?
3. In Example 3, both 1 and 2 need 3. Does this cause a problem?
4. Say a first solution. Then look for an input that makes it very slow, although the answer is `true`.
5. Write the code. Test it with a course that needs itself.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Start at one course and ask what it needs. Then ask what that one needs, and so on. What could you meet on this way that makes the course impossible?

> [!HINT] Hint 2: the kind of tool you need
> Follow the needs with a recursion. You will come to the same course more than once. There are two reasons why this can happen, and only one of them is bad. What must you remember about a course to tell them apart?

> [!HINT] Hint 3: almost the whole plan
> Give each course one of three states: unknown, being checked, fine. To check a course, set it to "being checked", check everything it needs, then set it to "fine". If you meet a course that is being checked, the answer is `false`. If you meet one that is fine, go on without checking it again.

**Check yourself before revealing the walkthrough**

- [ ] My answers for the four examples are `true`, `false`, `true`, `false`
- [ ] `[[0, 0]]` gives `false`
- [ ] I find a contradiction that has nothing to do with course 0
- [ ] My solution does not check the same course again and again
- [ ] I can say why meeting a course twice is not always a problem

## 3. Interview script: understand the problem (≈3 min)

**Me:** `[a, b]` means that a needs b. So for `[1, 0]`, I take 0 first. I only say whether all courses can be taken, and I don't return an order. Right?

**Interviewer:** Right. That would be the next problem.

**Me:** Are there limits, such as three courses per term?

**Interviewer:** No. You can take as long as you like.

**Me:** Then a single course is only impossible if it somehow needs itself: directly, or over other courses. Otherwise I could always take what it needs first. Can a pair contain the same course twice, such as `[0, 0]`? In the constraints I don't see that this is excluded.

**Interviewer:** Treat it as a course that needs itself.

**Me:** So this gives `false`. Let me draw the third example. This time I let the arrows go from a course to what it needs, because I want to ask questions in this direction.

```mermaid title="Example 3: an arrow goes from a course to a course it needs"
flowchart LR
    A((0)) --> B((1))
    A --> C((2))
    B --> D((3))
    C --> D
    D --> E((4))
```

**Me:** 0 needs 1 and 2, both need 3, and 3 needs 4. Course 4 needs nothing, so I can start there. Everything works. If I add an arrow from 4 to 2, then 2 needs 3, 3 needs 4, 4 needs 2. No course of these three can be the first one.

A picture with arrows is a **directed graph**, with **vertices** (courses) and **edges** (arrows). A way along the arrows that returns to its start is a **directed cycle**. So the question is: does this graph have a directed cycle? If it has none, it is called a DAG, a directed acyclic graph. How to store it is explained in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ numCourses ≤ 2000 | A chain of needs can be 2,000 courses long. That is how deep a recursion can get. |
| 0 ≤ prerequisites.length ≤ 5000 | Few arrows, 2.5 per course on average. Lists fit well. |
| All pairs are different | No repeated arrows, but `[a, b]` and `[b, a]` can both appear. |
| `[a, a]` is not excluded | The solution must answer `false` without a special case. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No limit per term | Only cycles can make it impossible. |
| Only `true` or `false` | I can stop at the first contradiction. |
| A course that needs itself is impossible | A cycle can have length 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I must not change `prerequisites` | I build my own lists. |
| Courses without pairs are allowed | They can always be taken. |

### Edge cases I will keep in mind

- One course, no pairs: `numCourses = 1`, `[]`.
- Several courses, no pairs: `numCourses = 3`, `[]`.
- A course that needs itself: `numCourses = 1`, `[[0, 0]]`.
- Two ways to the same course, but no cycle: `numCourses = 3`, `[[0, 1], [0, 2], [1, 2]]`.
- A cycle far away from course 0: `numCourses = 4`, `[[0, 1], [2, 3], [3, 2]]`.
- Two separate parts without a cycle: `numCourses = 4`, `[[0, 1], [2, 3]]`.

## 4. Think out loud: from first idea to best solution

> "For each course I can ask: can it be taken? Yes, if all the courses it needs can be taken. This is a recursion. It goes wrong when a course ends up asking about itself, and that is what I want to detect. So I keep the chain of questions that are still open. That's correct, but the same questions are asked over and over. If I note down the courses that turned out fine, each one is checked once."

### Approach 1: Follow every chain of needs (too slow)

#### What I say out loud

> "I start at a course and follow what it needs, step by step. I mark the courses that are on my current chain. If I come to a course that is marked, it needs itself, and the answer is `false`. When I go back from a course, I remove its mark. I do this from every course."

#### Intuition

A course is impossible if a chain of needs leads back to it. So look at all chains. The marks say which courses are on the chain at the moment.

Why must the mark be removed? In Example 3, course 3 is needed by 1 and by 2. The chain 0, 1, 3, 4 is finished, and later the chain 0, 2, 3, 4 comes to 3 as well. That is not a contradiction. It would look like one if the old mark were still there.

```mermaid title="All chains that start at course 0 in Example 3"
flowchart TD
    A["0"] --> B["1"]
    A --> C["2"]
    B --> D["3"]
    D --> E["4: needs nothing"]
    C --> F["3 again"]
    F --> G["4 again"]
```

Notice the right side: 3 and 4 are followed a second time, and nothing new comes out.

#### Algorithm

1. For each pair `[a, b]`, add b to the list of a: a needs b.
2. For each course c, call `followChains(c)`.
3. In the call: if c is marked, return `false`. Otherwise mark c and call the method for everything c needs. If one of the calls returns `false`, return `false`.
4. Remove the mark of c and return `true`.

#### Why it is correct

- **`false` is right:** the marked courses form a chain in which each course needs the next one. If the last one needs a marked course, there is a cycle, and no course on a cycle can be the first.
- **`true` is right:** if there were a cycle, the search from one of its courses would follow it, among all other chains, and come back to a marked course. So without `false` there is no cycle. And without a cycle all courses can be taken: some course needs nothing that is left, take it, and repeat. The page [[cses-course-schedule|Course Schedule (CSES)]] proves this in detail.

#### Dry run

Example 3, the first call, with course 0. The rows show the chain after each step.

| Step | Chain | What happens |
|---|---|---|
| 1 | 0, 1, 3, 4 | go down: 0 needs 1, 1 needs 3, 3 needs 4 |
| 2 | 0 | 4 needs nothing. Undo 4, 3 and 1, their marks are removed |
| 3 | 0, 2, 3, 4 | go down again: 3 and 4 are not marked, so they are followed again |
| 4 | empty | undo all, `true` for course 0 |

After that the loop starts at 1, 2, 3 and 4 and follows their chains once more. There are 16 calls for 5 courses. The result is `true`.

In Example 4 the first chain is 0, 1, 3, 4, 2. Course 2 needs 3, and 3 is marked. The result is `false` after 6 calls.

#### Java code

```java title="Approach 1: follow every chain of needs (only for small inputs)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean canFinish(int numCourses, int[][] prerequisites) {
        List<List<Integer>> needs = new ArrayList<>();    // needs.get(a): direct prerequisites of a
        for (int i = 0; i < numCourses; i++) needs.add(new ArrayList<>());
        for (int[] p : prerequisites) needs.get(p[0]).add(p[1]);

        boolean[] onChain = new boolean[numCourses];
        for (int c = 0; c < numCourses; c++) {
            if (!followChains(c, needs, onChain)) return false;
        }
        return true;
    }

    /** Follows every chain of prerequisites down from c. False if a course comes back on its own chain. */
    private boolean followChains(int c, List<List<Integer>> needs, boolean[] onChain) {
        if (onChain[c]) return false;
        onChain[c] = true;
        for (int b : needs.get(c)) {
            if (!followChains(b, needs, onChain)) return false;
        }
        onChain[c] = false;                               // undo: c may be part of other chains
        return true;
    }
}
```

#### Time complexity

Let n be the number of courses and m the number of pairs.

**Exponential in n in the worst case.** Take Example 3 without its last course: a course that needs two others, and both need the same next one. Put k such diamonds in a row. Each diamond doubles the number of chains. I counted the calls: 16,299 for k = 10 with 31 courses, 524,168 for k = 15, and 16,777,061 for k = 20 with 61 courses. Five more diamonds multiply the work by 32. With 2,000 courses, 666 diamonds are possible. This never finishes.

#### Space complexity

**O(n + m)**: the lists, the marks, and up to n nested calls.

#### The bridge to the next approach

> "Where is the repeated work? In the picture, course 3 is followed twice, and the second time I learn the same as the first time: everything behind 3 is fine. That will always be so. Whether 3 can be taken does not depend on who asks.
>
> So I should write down the result. When a course has been followed completely without a contradiction, it's fine, and I never follow it again. Writing down results of a recursion is called [[a11-memoization|memoization]].
>
> What must I be careful about? The mark for the chain and the note 'fine' mean opposite things. Meeting the first is a cycle. Meeting the second is good news. So one boolean isn't enough. A course needs three states."

### Approach 2: Three states, each course checked once (recommended)

#### What I say out loud

> "Each course is unknown, being checked, or fine. `check(c)` answers: can c be taken? If c is being checked, it waits for itself, so no. If it's fine, yes, at once. Otherwise I set it to 'being checked', check everything it needs, and set it to fine at the end. Each course is worked out once."

#### Intuition

Imagine that you phone each course and ask: "Can you be taken?" The course says "wait a moment", phones all courses it needs, and then answers. If it gets a call while it is on hold itself, the call comes from somebody it is waiting for. Then everybody waits for each other for ever. If it gets a call after it has answered once, it repeats its answer without phoning anybody.

These are the three states. They are often called colours: white (unknown), grey (being checked) and black (fine). The method is **depth-first search** with three colours, and [[a8-cycle-detection|Cycle Detection]] explains it for general graphs.

| Course b that c needs is | Meaning | What to do |
|---|---|---|
| unknown | nobody has asked it yet | check it now |
| being checked | b waits, directly or not, for c | cycle: return `false` |
| fine | everything behind b was checked | go on with the next need |

```mermaid title="Example 4: the moment when the cycle is found"
flowchart LR
    A["0: being checked"] --> B["1: being checked"]
    B --> C["3: being checked"]
    C --> D["4: being checked"]
    D --> E["2: being checked"]
    E -->|"needs 3 again"| C
```

Notice that 0 and 1 are being checked too, although they are not on the cycle. They only lead to it. For the answer this does not matter: they cannot be taken either.

#### Algorithm

1. For each pair `[a, b]`, add b to the list of a. All courses are unknown.
2. For each course c: if `check(c)` is `false`, return `false`.
3. `check(c)`:
   - being checked: return `false`.
   - fine: return `true`.
   - unknown: set c to being checked. Check everything it needs, and return `false` as soon as one check fails. Then set c to fine and return `true`.
4. If no check failed, return `true`.

#### Why it is correct

**Invariant:** the courses that are being checked are exactly the courses whose call has not ended. In the order of their calls, each one needs the next one.

- **`false` is right:** if c needs b, and b is being checked, then the open calls form a chain from b to c. Together with "c needs b" this is a cycle.
- **"Fine" is right:** a course becomes fine only when everything it needs is fine. If a course on a cycle were fine, then the next one on the cycle would have become fine before it, and the next one before that. Going round the cycle, the course would have become fine before itself. That is impossible. So no course on a cycle is ever called fine.
- **`true` is right:** at the end all courses are fine, so there is no cycle. Without a cycle, all courses can be taken.

**The 20-second version to say to the interviewer:**

> "All courses can be taken exactly when there's no cycle. The courses that are being checked form a chain, and each one needs the next. If the last one needs a course of this chain, that's a cycle. A course is fine when everything it needs is fine, so I never have to look at it again. Each course and each pair is handled once: O(n + m)."

#### Dry run

Example 3. The states for the courses 0 to 4: `?` unknown, `C` being checked, `F` fine.

| Step | Call | What happens | States after |
|---|---|---|---|
| 1 | `check(0)` | unknown, needs 1 and 2 | `C ? ? ? ?` |
| 2 | `check(1)` | unknown, needs 3 | `C C ? ? ?` |
| 3 | `check(3)` | unknown, needs 4 | `C C ? C ?` |
| 4 | `check(4)` | unknown, needs nothing: fine | `C C ? C F` |
| 5 | back in 3, then in 1 | everything checked: both fine | `C F ? F F` |
| 6 | `check(2)` | unknown, needs 3 | `C F C F F` |
| 7 | `check(3)` | fine already, `true` at once | `C F C F F` |
| 8 | back in 2, then in 0 | both fine | `F F F F F` |
| 9 | `check(1)` to `check(4)` from the loop | fine already, `true` at once | `F F F F F` |

The result is `true`, after 10 calls instead of 16. Step 7 is the difference: 4 is not asked again.

Example 4 has the additional need 4 → 2. The calls are 0, 1, 3, 4, 2, and then 3. At this moment the states are `C C C C C`. Course 3 is being checked, so the result is `false`.

#### Java code

```java title="Approach 2: three states (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int UNKNOWN = 0, CHECKING = 1, FINE = 2;

    public boolean canFinish(int numCourses, int[][] prerequisites) {
        List<List<Integer>> needs = new ArrayList<>();    // needs.get(a): direct prerequisites of a
        for (int i = 0; i < numCourses; i++) needs.add(new ArrayList<>());
        for (int[] p : prerequisites) needs.get(p[0]).add(p[1]);

        int[] state = new int[numCourses];
        for (int c = 0; c < numCourses; c++) {
            if (!check(c, needs, state)) return false;
        }
        return true;
    }

    /** Can c be taken at some point? */
    private boolean check(int c, List<List<Integer>> needs, int[] state) {
        if (state[c] == CHECKING) return false;           // c waits for itself
        if (state[c] == FINE) return true;                // checked before
        state[c] = CHECKING;
        for (int b : needs.get(c)) {
            if (!check(b, needs, state)) return false;
        }
        state[c] = FINE;
        return true;
    }
}
```

The method returns `false` through all open calls at once, so nothing else is checked after a cycle has been found.

#### Time complexity

**O(n + m).** `check` is called n times from the loop, and at most once for each pair, because the list of a course is read only when it changes from unknown to being checked. That happens once per course. So there are at most n + m = 7,000 calls. For the row of 20 diamonds I counted 141 calls, compared with 16,777,061 in Approach 1.

#### Space complexity

**O(n + m)**: m entries in the lists, n states, and the call stack. In a chain, all n calls are open at the same time. I ran a chain of 2,000 courses: the depth was 2,000, and Java's default settings were enough.

#### The bridge to the next approach

> "This is linear, so I'd stop here. If you don't like the recursion, there is another way without it. Instead of asking from the top what a course needs, I start at the bottom: which courses need nothing? I take them, and look at who becomes free. If I can take all of them, there was no cycle."

### Alternative: Take what is free and count (Kahn's algorithm)

#### What I say out loud

> "For each course I count how many prerequisites are missing. Those with 0 go into a queue. I take one out, and the courses that need it miss one thing less. Whoever reaches 0 goes into the queue. At the end I compare the number of courses I took with `numCourses`."

#### Intuition

This plays the studies through. It uses the arrows in the opposite direction: from b to all courses that need it. The method is called **[[a8-topological-sorting|Kahn's algorithm]]**.

The cycle is not found directly. It shows as a gap: the courses on it keep each other at a count of at least 1, so they never enter the queue. The full proof is on the page [[cses-course-schedule|Course Schedule (CSES)]]. If you also need the order, go on with [[nc-course-schedule-ii|Course Schedule II]].

#### Algorithm

1. For each pair `[a, b]`, add a to the list of b, and add 1 to `missing[a]`.
2. Put all courses with `missing` = 0 into a queue.
3. Take a course out and count it. For each course a in its list, lower `missing[a]`. If it is 0, add a to the queue.
4. Return whether all courses were counted.

#### Why it is correct

- A course is counted only when all its prerequisites have been counted. So if all are counted, the order in which they were taken works, and `true` is right.
- If some course is not counted, it misses another one that is not counted either. Going on like this must repeat a course, and that is a cycle. So `false` is right.

#### Dry run

Example 3. `missing` at the start is `[2, 1, 1, 1, 0]`.

| Taken out | Who needs it | `missing` after | Queue after | Count |
|---|---|---|---|---|
| 4 | 3: 1 → 0 | `[2, 1, 1, 0, 0]` | 3 | 1 |
| 3 | 1: 1 → 0; 2: 1 → 0 | `[2, 0, 0, 0, 0]` | 1, 2 | 2 |
| 1 | 0: 2 → 1 | `[1, 0, 0, 0, 0]` | 2 | 3 |
| 2 | 0: 1 → 0 | `[0, 0, 0, 0, 0]` | 0 | 4 |
| 0 | nobody | `[0, 0, 0, 0, 0]` | empty | 5 |

5 of 5, so `true`. In Example 4, `missing` is `[2, 1, 1, 1, 1]`. No course is free, so the count stays 0, and the result is `false`.

#### Java code

```java title="Alternative: take what is free and count"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean canFinish(int numCourses, int[][] prerequisites) {
        List<List<Integer>> neededFor = new ArrayList<>();   // neededFor.get(b): courses that need b
        int[] missing = new int[numCourses];                 // prerequisites not taken yet
        for (int i = 0; i < numCourses; i++) neededFor.add(new ArrayList<>());
        for (int[] p : prerequisites) {
            neededFor.get(p[1]).add(p[0]);
            missing[p[0]]++;
        }

        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int c = 0; c < numCourses; c++) {
            if (missing[c] == 0) ready.add(c);
        }
        int taken = 0;
        while (!ready.isEmpty()) {
            taken++;
            for (int a : neededFor.get(ready.remove())) {
                if (--missing[a] == 0) ready.add(a);
            }
        }
        return taken == numCourses;
    }
}
```

#### Time complexity

**O(n + m).** Each course enters the queue at most once. Each pair lowers one count at most once.

#### Space complexity

**O(n + m)**: the lists, the counts and the queue. No recursion.

## 5. Comparison table

n = courses, m = pairs. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Follow every chain | exponential with many diamonds | exponential | O(n + m) |
| 2. Three states | O(n + m) | O(n + m) | O(n + m), calls up to n deep |
| Alternative: Kahn's algorithm | O(n + m) | O(n + m) | O(n + m), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Follow every chain | One mark; easy to explain | Can explode with 60 courses | As the step before Approach 2 |
| 2. Three states | Short; stops at the first cycle; the open calls show it | Deep recursion on long chains | The answer |
| Alternative: Kahn's algorithm | No recursion; also gives an order | Says only that there is a cycle, not where | Very long chains, or if the order is needed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. The question is about a cycle, and this approach looks for exactly that. The way from Approach 1 to it is one additional state, and this is easy to explain.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every pair before it can say `true`, because a single pair can close a cycle. So Ω(n + m) is a lower bound for `true`.

**When another one is better in practice:** with 10^5 courses in one chain, the recursion can overflow the call stack. Then take Kahn's algorithm. If your interviewer is likely to ask for the order next, Kahn is a good choice from the start.

**Where to stop:** when the three states work and the loop starts at every course.

## 7. Interview script: code it and test it

### What I say while coding

> "`needs.get(p[0]).add(p[1])`: the pair says that `p[0]` needs `p[1]`. My recursion follows needs, so I store them in this direction."

> "I give the states names. `UNKNOWN` is 0, so a new array is right from the start."

> "The two checks at the top come before I change the state. Being checked means `false`, fine means `true`."

> "`FINE` is set only after the loop. If I set it earlier, a cycle would look fine."

> "In `canFinish` I check every course, because there can be separate parts."

### Testing out loud

**Example 1 (normal case):** 0 needs nothing, fine. 1 needs 0, which is fine. `true`. Correct.

**Example 2:** 0 is being checked and needs 1. 1 needs 0, which is being checked. `false`. Correct.

**Example 3:** traced above, `true`. Correct.

**One course, no pairs:** 0 is fine at once. `true`. Correct.

**Several courses, no pairs:** all three are fine at once. `true`. Correct.

**A course that needs itself:** `[[0, 0]]`. `check(0)` sets 0 to being checked and then calls `check(0)`. This returns `false`. No special case was needed. Correct.

**Two ways, no cycle:** `[[0, 1], [0, 2], [1, 2]]`. 0 asks 1, and 1 asks 2. Both are fine. Then 0 asks 2 again, which is fine. `true`. Correct.

**A cycle far from course 0:** `[[0, 1], [2, 3], [3, 2]]`. 0 and 1 are fine. The loop comes to 2, which asks 3, and 3 asks 2. `false`. Correct.

**Two separate parts:** `[[0, 1], [2, 3]]`. All four are fine. `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Direction, no order needed, a course that needs itself |
| Translate | 3 min | "Impossible" means "there is a cycle" |
| All chains | 4 min | Marks on the chain, why they are removed, the diamond |
| Three states | 6 min | Table of the three cases |
| Code | 8 min | Lists, `check`, loop |
| Trace | 5 min | Examples 3 and 4, `[[0, 0]]` |
| Challenges and follow-ups | 14 min | Direction, Kahn's algorithm, return the order |
| Reserve | 2 min | |

**Where the time should go:** into the difference between "I've seen this course" and "this course is waiting for me".

**If you get stuck:**

1. Ask for one course only: when can this one never be taken? Then do it for all.
2. If the diamond gives `false`, you mix up "fine" and "being checked".
3. If the recursion never ends, a state is set too late. "Being checked" must be set before the first call.

## 9. Interviewer challenges

### About the states

#### Why isn't a normal visited array enough?

**What they are testing:** whether you know the difference between a directed cycle and a second way.

**How to reason:** use the smallest example with two ways, 0 → 1, 0 → 2, 1 → 2, and follow it.

**What I say:** "Because a visited course can be harmless. In `[[0, 1], [0, 2], [1, 2]]`, course 2 is asked by 1 and by 0. There's no cycle. If every visited course counted as one, the answer would be `false`. I need to know whether the course is still waiting for its answer or has given it."

**Nuance:** in a graph with two-way connections, a visited vertex other than the previous one does mean a cycle. That is the rule in [[nc-graph-valid-tree|Graph Valid Tree]], and people carry it over by mistake.

#### Which of the three states could you leave out?

**What they are testing:** whether you know what each state is for: a right answer, or speed.

**How to reason:** remove one after the other, and ask what breaks.

**What I say:** "Without 'fine' the answers stay right if I remove the mark when I go back. That is Approach 1, and it's exponential. Without 'being checked' the program is wrong: a course on a cycle would either ask for ever, or be treated as fine too early."

**Nuance:** two booleans, `visited` and `onChain`, contain the same information as the three states.

### About the direction

#### What if you read the pairs the wrong way round?

**What they are testing:** whether you can think it through instead of saying "then it's wrong".

**How to reason:** what happens to a cycle if every arrow is turned round?

**What I say:** "For this problem, the answer stays the same. A cycle is still a cycle if I walk it backwards, and a graph without one doesn't get one. I turned both lines round and ran all my examples, with the same results. But I'd still use the right direction, because in Course Schedule II the order would come out backwards."

**Nuance:** what does break is turning round only one of two lines. If Kahn's algorithm builds the lists from a to b, but still counts `missing[a]`, then Example 1 returns `false`.

#### Can the recursion overflow the stack?

**What they are testing:** whether you know the depth, and what to do about it.

**How to reason:** the depth is the length of the longest chain, at most n.

**What I say:** "At most 2,000 calls are open here. I tested a chain of 2,000, and it's fine. For 10^5 courses I'd be worried, because the size of the stack is a setting of the JVM and not something Java promises. Then I'd use Kahn's algorithm, or keep the path in my own array."

**Nuance:** the version with its own array is shown on the page [[cses-round-trip-ii|Round Trip II]].

## 10. Follow-up questions the interviewer might ask

**"Return an order in which the courses can be taken."**
This is [[nc-course-schedule-ii|Course Schedule II]]. In `check`, append a course to a list at the moment when it becomes fine. All its needs are in the list by then, so the list is a valid order, without reversing. O(n + m) time and space.

**"If it's impossible, name the courses of one cycle."**
When a course b that is being checked is met again, the open calls from b on are the cycle. Keep them in a list. O(n + m). [[cses-round-trip-ii|Round Trip II]] does this.

**"You get many pairs, one after the other. Reject each pair that would close a cycle."**
Before adding `[a, b]`, search from b along the needs. If a can be reached, b already needs a, so reject the pair. O(n + m) per pair, and O(n + m) space.

**"Which courses can still be taken if there is a cycle?"**
With Kahn's algorithm: exactly the courses that were taken out of the queue. All others are on a cycle or need, directly or not, a course on one. O(n + m) time and space.

**"Some courses need only one of several prerequisites."**
Then "a needs b or c" is no longer an arrow. A count still helps: give each course a set of groups, and a group is satisfied when its first member is taken. Take free courses until nothing changes. The time is linear in the total size of all groups, if each course knows the groups it belongs to. The three states no longer work as they are, because meeting a waiting course does not mean failure while another choice is open.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating every visited course as a cycle.** Then Example 1 returns `false`, because the loop comes to 0 a second time as a need of 1 (verified). Example 3 returns `false` as well (verified).
- **Checking only pairs that contradict each other directly**, `[a, b]` and `[b, a]`. Example 4 has a cycle over three courses and no such pair.
- **Believing that a second way is a cycle.** Two courses may need the same third one.

### Implementation mistakes

> [!MISTAKE] Returning `true` for a course that is being checked
> It is tempting to write one line for both: "if the course was seen, return `true`". Then a course on a cycle is accepted, and all four examples give `true` (verified). Seen and fine is good. Seen and being checked is the cycle.

- **Forgetting to set `FINE`.** Then the state stays "being checked", and Example 1 returns `false` (verified).
- **Forgetting to remove the mark in Approach 1.** The result is the same: Example 1 returns `false` (verified).
- **Checking only course 0.** For `[[0, 1], [2, 3], [3, 2]]` this returns `true`, because the cycle is in another part (verified).
- **Kahn's algorithm: asking only whether a free course exists.** For the same input, some courses are free, but not all can be taken. Returning `taken > 0` gives `true` (verified). Compare with `numCourses`.

## 12. Pattern recognition

**The pattern:** "Can everything be done?" with dependencies means "is there a directed cycle?" A depth-first search with three states answers it.

**Signals in the problem statement:**

- "To do a, you first need b."
- "Is it possible to finish all …?" without asking for the order.
- Deadlocks, circular imports, spreadsheet cells that refer to each other.
- A recursion that could ask about itself.

**Related problems in this list:**

- [[nc-course-schedule-ii|Course Schedule II]]: return the order.
- [[nc-course-schedule-iv|Course Schedule IV]]: no cycle, but many questions about who needs whom. The pairs are the other way round there.
- [[cses-round-trip-ii|Round Trip II]]: print the cycle.
- [[cses-course-schedule|Course Schedule (CSES)]]: 10^5 courses, too deep for recursion.
- [[nc-graph-valid-tree|Graph Valid Tree]]: cycles in a graph with two-way connections, where another rule holds.

**Takeaway:** in a directed graph, ask "is it still open?", not "have I seen it?"

## 13. 60-second revision card

**Key insight:** all courses can be taken exactly when no course needs itself over some chain. A course that is met while it is being checked is such a cycle.

**Invariant:** the courses being checked form a chain in which each needs the next. Fine courses never have to be checked again.

**Complexity:** O(n + m) time and space, recursion up to n deep.

**Code skeleton:**

```java title="Course Schedule with three states"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public boolean canFinish(int numCourses, int[][] prerequisites) {
        List<List<Integer>> needs = new ArrayList<>();
        for (int i = 0; i < numCourses; i++) needs.add(new ArrayList<>());
        for (int[] p : prerequisites) needs.get(p[0]).add(p[1]);
        int[] state = new int[numCourses];                // 0 unknown, 1 checking, 2 fine
        for (int c = 0; c < numCourses; c++) if (!check(c, needs, state)) return false;
        return true;
    }

    private boolean check(int c, List<List<Integer>> needs, int[] state) {
        if (state[c] != 0) return state[c] == 2;
        state[c] = 1;
        for (int b : needs.get(c)) if (!check(b, needs, state)) return false;
        state[c] = 2;
        return true;
    }
}
```

**Main traps:**

- Three states, not two.
- Being checked is set before the calls, fine after them.
- Start at every course.
- `[0, 0]` is a cycle.
- Follow the pairs in one direction everywhere.

**What to say in one breath:** "It's possible exactly when there's no directed cycle. I check each course with a depth-first search. While a course is being checked, meeting it again is a cycle, so false. When everything it needs is fine, the course is fine and is never checked again. Each course and each pair once, O(n + m)."
