---
problemId: nc-course-schedule-ii
title: Course Schedule II
source: neetcode
sourceUrl: https://leetcode.com/problems/course-schedule-ii/
difficulty: medium
patterns: [graphs, topological-sort, dfs]
relatedLessons: [a8-topological-sorting, a8-cycle-detection, a8-graph-representation, a1-recursion, a5-queue, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have to take `numCourses` courses with the numbers 0 to `numCourses - 1`. A pair `[a, b]` in `prerequisites` says: to take course a, you must have taken course b before. Return an array with all courses in an order in which you can take them. If several orders are possible, return any of them. If no order is possible, return an empty array.

**Example 1**

- Input: `numCourses = 2`, `prerequisites = [[1, 0]]`
- Output: `[0, 1]`
- Why: course 1 needs course 0, so 0 comes first.

**Example 2**

- Input: `numCourses = 4`, `prerequisites = [[1, 0], [2, 0], [3, 1], [3, 2]]`
- Output: `[0, 1, 2, 3]` or `[0, 2, 1, 3]`
- Why: 0 must be first and 3 must be last. The order of 1 and 2 does not matter.

**Example 3**

- Input: `numCourses = 1`, `prerequisites = []`
- Output: `[0]`

**Example 4** (an extra example)

- Input: `numCourses = 6`, `prerequisites = [[1, 4], [2, 4], [0, 1], [0, 2], [3, 0], [3, 5]]`
- Output: for example `[4, 5, 1, 2, 0, 3]`
- Why: 4 comes before 1 and 2, both come before 0, and 3 comes after 0 and 5.

**What the problem statement guarantees**

- 1 ≤ numCourses ≤ 2000.
- 0 ≤ prerequisites.length ≤ numCourses · (numCourses − 1).
- In each pair a and b are different courses, and all pairs are different.
- Any valid order is accepted.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Do not stop at "I know whether it is possible". Here you must hand over a complete order, and the right thing if there is none.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Read `[1, 0]` aloud as a sentence. Which course comes first?
3. Write an order for Example 4 by hand. Then try it a second time, but fill the order from the back.
4. Decide what your method returns if it notices in the middle of the work that no order exists.
5. Write the code. Then test it with a course that appears in no pair.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Which courses can you take in the first term? If you take all of these, which ones can you take in the second term?

> [!HINT] Hint 2: the kind of tool you need
> There are two ends to start from. A course without open prerequisites can be placed at the front. A course that no other unplaced course is waiting for can be placed at the back. What do you need to know about each course to notice this without searching?

> [!HINT] Hint 3: almost the whole plan
> Count the prerequisites of each course, and store for each course which others need it. Write all courses with the count 0 into the result array. Then go through this array from the left. For each course in it, lower the counts of those that need it, and append a course when its count becomes 0. If the array is full at the end, return it. Otherwise return an empty one.

**Check yourself before revealing the walkthrough**

- [ ] For `[[1, 0]]` my answer is `[0, 1]`
- [ ] All courses are in the result, also those that appear in no pair
- [ ] If no order exists, I return an array of length 0, not `null` and not half an order
- [ ] It still works with a chain of 2000 courses
- [ ] I can explain why each course stands behind everything it needs

## 3. Interview script: understand the problem (≈3 min)

**Me:** The pair `[a, b]` means: b before a. I say it out loud, because the order in the pair is the opposite of the order in time.

**Interviewer:** Right. The second number is taken first.

**Me:** I return the whole order as an array. What if there are several?

**Interviewer:** Any valid one.

**Me:** And if it's impossible? Do you want `null`, an exception, or an empty array?

**Interviewer:** An empty array.

**Me:** Is that ever unclear? An empty array could also be the order of zero courses. But there is at least one course, so length 0 always means "impossible". Good. Are courses without any pair part of the answer?

**Interviewer:** Yes, all courses from 0 to `numCourses - 1`.

**Me:** Up to 2,000 courses, and up to n(n − 1) pairs. That's almost 4 million pairs. So the pairs are the large part here, not the courses. I should not go over them too often. I draw the arrows in the direction of time, from b to a:

```mermaid title="Example 4: an arrow goes from a course to a course that needs it"
flowchart LR
    A((4)) --> B((1))
    A --> C((2))
    B --> D((0))
    C --> D
    D --> E((3))
    F((5)) --> E
```

**Me:** 4 and 5 have no arrow pointing to them, so one of them is first. Nothing starts at 3, so 3 can be last. One order is 4, 5, 1, 2, 0, 3.

This picture is a **directed graph**: the courses are **vertices**, the arrows are **edges**. The array we look for is a **topological order**. That is an order of all vertices in which every arrow points to the right. [[a8-topological-sorting|Topological Sorting]] teaches the subject in full.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ numCourses ≤ 2000 | n² is 4 · 10^6, which is fine. A recursion can be up to 2,000 calls deep. |
| Up to n(n − 1) pairs | Up to 3,998,000 pairs. Going over all of them once is fine. Once per course is 8 · 10^9 steps. |
| a ≠ b, all pairs are different | No course needs itself, and no pair is counted twice. |
| Any valid order is accepted | I can take free courses as they come. |
| Return an empty array if it is impossible | I need a test for "impossible" at the end or on the way. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `[a, b]` means b before a | My arrow goes from b to a: from `p[1]` to `p[0]`. |
| Courses without pairs belong to the order | I size everything by `numCourses`, not by the pairs. |
| Empty array, not `null` | `return new int[0]`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I must not change `prerequisites` | The caller may still need it. |
| There are no limits per term | Only the order counts. |

### Edge cases I will keep in mind

- One course and no pairs: Example 3.
- Several courses and no pairs: `numCourses = 3`, `[]`.
- Two courses that need each other: `[[1, 0], [0, 1]]`.
- A circle that also blocks a course behind it: `numCourses = 4`, `[[1, 0], [2, 1], [1, 2], [3, 2]]`.
- A chain against the numbers: `numCourses = 5`, `[[0, 1], [1, 2], [2, 3], [3, 4]]`.
- Courses that appear in no pair: `numCourses = 4`, `[[3, 1]]`.

## 4. Think out loud: from first idea to best solution

> "I could plan it like a student: which courses can I take this term? I take all of them, then I look at the pairs again for the next term. That gives a correct order, but it reads all pairs once per term. With a long chain of courses and many pairs, that's too much. What is a faster way to build the order? From the back: a course can be written down when everything after it is written. A recursion does this by itself. Or from the front, if I know at each moment how many prerequisites are missing."

### Approach 1: Term by term (too slow)

#### What I say out loud

> "In each round I go over all pairs. If the prerequisite b of a pair hasn't been taken, then a is blocked in this round. All courses that aren't blocked and not taken yet can be taken now. I append them and start the next round. If a round adds nothing, no order exists."

#### Intuition

This follows real life. Each round is one term. In a term you may take all courses whose prerequisites were finished in earlier terms.

```text
Example 4, term by term

term 1:  4 5        these need nothing
term 2:  1 2        they need 4
term 3:  0          needs 1 and 2
term 4:  3          needs 0 and 5
```

Notice that 5 is taken in term 1, although it is needed only in term 4. That does no harm. A free course can always be taken at once.

#### Algorithm

1. Start with an empty order. No course is taken.
2. Go over all pairs `[a, b]`. If b is not taken, a is blocked in this round.
3. Append all courses that are not taken and not blocked.
4. If nothing was appended, return an empty array.
5. Mark the new courses as taken. If courses are missing, go back to step 2.

#### Why it is correct

- **Only valid orders:** a course is appended only if all its prerequisites were taken in earlier rounds. So they stand further to the left.
- **Finds an order if one exists:** suppose a valid order exists and some courses are missing. The missing course that stands first in the valid order has no missing prerequisite. So it isn't blocked, and the round appends at least this one.
- **The empty array is right:** if a round adds nothing although courses are missing, then by the same argument no valid order exists.

#### Dry run

Example 4.

| Round | Taken before | Blocked, and by whom | Appended |
|---|---|---|---|
| 1 | none | 1 and 2 by 4, 0 by 1 and 2, 3 by 0 and 5 | 4, 5 |
| 2 | 4, 5 | 0 by 1 and 2, 3 by 0 | 1, 2 |
| 3 | 1, 2, 4, 5 | 3 by 0 | 0 |
| 4 | 0, 1, 2, 4, 5 | none | 3 |

It returns `[4, 5, 1, 2, 0, 3]`. All 6 pairs were read 4 times.

#### Java code

```java title="Approach 1: term by term (too slow)"
import java.util.Arrays;

class Solution {
    public int[] findOrder(int numCourses, int[][] prerequisites) {
        int[] order = new int[numCourses];
        boolean[] taken = new boolean[numCourses];
        int size = 0;
        while (size < numCourses) {                       // one round = one term
            boolean[] blocked = new boolean[numCourses];
            for (int[] p : prerequisites) {
                if (!taken[p[1]]) blocked[p[0]] = true;   // p[1] must come first and is missing
            }
            int before = size;
            for (int c = 0; c < numCourses; c++) {
                if (!taken[c] && !blocked[c]) order[size++] = c;
            }
            if (size == before) return new int[0];        // everybody waits for somebody
            for (int c : Arrays.copyOfRange(order, before, size)) taken[c] = true;
        }
        return order;
    }
}
```

The new courses are marked as taken only after the loop over the courses. This keeps the terms apart.

#### Time complexity

Let n be the number of courses and m the number of pairs.

**O(t · (n + m)) for t terms, and t can be n.** In each round, all pairs and all courses are read once.

For a chain of 2,000 courses I counted 2,000 rounds. The chain itself has only 1,999 pairs. But if every course also needs all courses before it in the chain, there are 1,999,000 pairs and still 2,000 rounds. That is about 4 · 10^9 steps. At a rough 10^8 simple steps per second, this is far too slow.

#### Space complexity

**O(n)** besides the answer: one array of marks, and a new array of n marks per round. No lists are built.

#### The bridge to the next approach

> "In the chain with all pairs, each round reads two million pairs and finds one new course. Most of these pairs have been settled long ago, or they belong to courses that are far from being free. I want to touch each pair only once.
>
> For this I need the pairs sorted by course: a list for each b with all courses that need b. Then I can walk along the arrows instead of reading everything. Where does such a walk end? At a course that nobody needs. This one can safely go to the very end of the order. And the course before it goes in front of it, as soon as everything behind it is placed. So I can build the order from the back, and a recursion walks back by itself."

### Approach 2: Depth-first search, the order from the back

#### What I say out loud

> "I call `place(u)`. It promises: when it returns, everything that must come after u is in the order, and u stands in front of it. To keep the promise, it first calls `place` for every course that needs u. Then it writes u to the last free place. If it meets a course that is still being placed, there is a cycle."

#### Intuition

**Depth-first search** follows arrows as deep as possible. A course is written when the search *leaves* it, not when it enters it. This is called **postorder**. In postorder, a course comes after everything behind it. We need the opposite, so the order must be reversed. Filling the array from the back does the reversing on the way: `order[--free] = u`.

Why not write a course when the search enters it? In Example 4 the search starts at 0 and goes to 3. Written on entry, the order would start with 0, 3. But 0 needs 1 and 2, and they have not been seen yet. When a course is entered, I know nothing about what must come before it. When it is left, I know that everything after it has been placed.

```mermaid title="Example 4: the calls of place, and the place each course gets when its call ends"
flowchart TD
    S["loop over 0..5"] --> A["place(0): gets place 4"]
    A --> B["place(3): gets place 5"]
    S --> C["place(1): gets place 3"]
    S --> D["place(2): gets place 2"]
    S --> E["place(4): gets place 1"]
    S --> F["place(5): gets place 0"]
```

Notice that the places are given out from 5 down to 0, in the order in which the calls end. The call for 3 ends before the call for 0, so 3 stands behind 0.

A course needs three states, not two:

- `NEW`: not visited.
- `OPEN`: its call has started and has not ended.
- `DONE`: its call has ended, and it has its place.

An arrow to a `DONE` course is fine, because this course stands further back already. An arrow to an `OPEN` course v is a contradiction. The calls between v and u say that v comes before u. The arrow says that u comes before v. [[nc-course-schedule|Course Schedule]] is a page about exactly this test.

#### Algorithm

1. For each pair `[a, b]`, add a to the list of b.
2. `free = numCourses`: the places from `free` on are filled.
3. For each course that is `NEW`, call `place`. If it reports a cycle, return an empty array.
4. `place(u)`: set u to `OPEN`. For each v that needs u:
   - v is `OPEN`: report a cycle.
   - v is `NEW`: call `place(v)`. If it reports a cycle, report it too.
5. Then set u to `DONE`, and write it to `order[--free]`.
6. If all calls worked, return the order.

#### Why it is correct

- **Only valid orders:** take an arrow from b to a. When `place(b)` looks at it, a is `NEW` or `DONE`, or a cycle would be reported. If a is `DONE`, it has a place. If it is `NEW`, it gets one before `place(b)` goes on. So a gets its place before b gets one. The places are filled from the back, so b stands to the left of a.
- **All courses are there:** the loop calls `place` for each course that nobody else has reached.
- **The empty array is right:** if v is `OPEN` while u looks at it, there is a way from v to u over the open calls, and an arrow from u to v. That is a cycle.
- **No cycle is missed:** let w be the first course of a cycle that is entered. The others on the cycle are `NEW` then, so they are visited before w is done. The last of them has an arrow to w, and w is `OPEN`.

#### Dry run

Example 4. `_` is a free place.

| Course in the loop | What happens | Order after |
|---|---|---|
| 0 | open 0, then open 3. Nobody needs 3: place it | `_ _ _ _ _ 3` |
| 0 | back in 0, all placed: place 0 | `_ _ _ _ 0 3` |
| 1 | needed by 0, which is done: place 1 | `_ _ _ 1 0 3` |
| 2 | needed by 0, which is done: place 2 | `_ _ 2 1 0 3` |
| 3 | done already, skip | `_ _ 2 1 0 3` |
| 4 | needed by 1 and 2, both done: place 4 | `_ 4 2 1 0 3` |
| 5 | needed by 3, which is done: place 5 | `5 4 2 1 0 3` |

It returns `[5, 4, 2, 1, 0, 3]`. This is another order than in Approach 1, and it is valid too.

With the circle `[[1, 0], [2, 1], [1, 2], [3, 2]]`, the calls are 0, then 1, then 2. Course 2 is needed by 1, and 1 is `OPEN`. So all three calls end with `false`, and the result is `[]`.

#### Java code

```java title="Approach 2: depth-first search, the order from the back"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private static final int NEW = 0, OPEN = 1, DONE = 2;

    private List<List<Integer>> next;                     // next.get(b): courses that need b
    private int[] state;
    private int[] order;
    private int free;                                     // order[free..] is filled

    public int[] findOrder(int numCourses, int[][] prerequisites) {
        next = new ArrayList<>();
        for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
        for (int[] p : prerequisites) next.get(p[1]).add(p[0]);   // [a, b]: b comes before a
        state = new int[numCourses];
        order = new int[numCourses];
        free = numCourses;
        for (int c = 0; c < numCourses; c++) {
            if (state[c] == NEW && !place(c)) return new int[0];
        }
        return order;
    }

    /** Places everything that must come after u, and then u in front of it. False if there is a cycle. */
    private boolean place(int u) {
        state[u] = OPEN;
        for (int v : next.get(u)) {
            if (state[v] == OPEN) return false;           // v must come after u and before u
            if (state[v] == NEW && !place(v)) return false;
        }
        state[u] = DONE;
        order[--free] = u;                                // the last free place
        return true;
    }
}
```

#### Time complexity

**O(n + m).** `place` runs once for each course, because it is only called for `NEW` courses. Each run reads the list of its course once, and all lists together have m entries. For the largest input that is about 2,000 calls and 4 · 10^6 list entries, a few hundredths of a second at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)**: m entries in the lists, the states, and the call stack. A chain of 2,000 courses makes 2,000 nested calls. I ran this case, in both directions of the chain, and it worked with Java's default settings. The array that is returned is the output.

#### The bridge to the next approach

> "This is linear in the input, so the growth can't get better. But three things bother me a little. The recursion is as deep as the longest chain. I need three states to notice a cycle. And the order appears from the back, so I can't hand out the first course before everything is finished.
>
> What if I build it from the front? In the first approach I asked each round: does this course still miss something? I read all pairs for that. But I have the lists now. When a course is taken, its list tells me exactly who misses one thing less. So a number per course is enough. When the number is 0, the course is free, and I append it to the order.
>
> And I need a queue for the free courses that I haven't handled yet. But these are exactly the last courses of my order array. So the array can be the queue."

### Approach 3: Count what is missing, and let the order be the queue (recommended)

#### What I say out loud

> "I count the missing prerequisites of each course. All courses with the count 0 go into the order array. Then I walk through this array with an index `head`. For the course at `head`, I lower the count of each course that needs it. If a count becomes 0, I append that course at `tail`. When `head` catches up with `tail`, I'm finished. If the array is full, it's the answer. If not, the rest is blocked by a cycle."

#### Intuition

This is **Kahn's algorithm**. The page [[cses-course-schedule|Course Schedule (CSES)]] explains the counts and proves in detail what leftover courses mean. Here I look at the array.

It has three zones:

```text
order:   4  5  1  2  _  _            Example 4, after 4 was handled
            ^        ^
          head      tail

left of head:         handled, everybody who needs them has been told
from head to tail-1:  free and already placed, but not handled yet
from tail on:         empty
```

Notice that a course gets its final place when it *enters* the array. Nothing is moved later. So one array is enough for the [[a5-queue|queue]] and for the answer. A separate `ArrayDeque` would hold the same courses in the same order.

#### Algorithm

1. For each pair `[a, b]`: add a to the list of b, and add 1 to `missing[a]`.
2. Write all courses with `missing` = 0 into `order`. `tail` counts them.
3. For `head` = 0, 1, … as long as `head < tail`: for each v that needs `order[head]`, subtract 1 from `missing[v]`. If it is 0 now, write v to `order[tail]` and increase `tail`.
4. If `tail` equals `numCourses`, return `order`. Otherwise return an empty array.

#### Why it is correct

**Invariant:** `missing[v]` is the number of prerequisites of v that do not stand left of `head`.

- **Only valid orders:** a course is appended when its count becomes 0, or is 0 at the start. Then all its prerequisites stand left of `head`, or at `head` itself. So they are to the left of the new course.
- **No course twice:** all pairs are different, and a count reaches 0 only once.
- **The empty array is right:** if the array is not full, each course that is left misses at least one other course that is left. Going from one to the next like this must repeat a course at some point, because there are only finitely many. That is a cycle.

**The 20-second version to say to the interviewer:**

> "A course enters the array when the last thing it needs is in there, so it stands to the right of all its prerequisites. If courses are left over, each one waits for another one of them, so there is a cycle, and I return an empty array. Every course is handled once and every pair is used once: O(n + m). The array itself is the queue."

#### Dry run

Example 4. At the start `missing` is `[2, 1, 1, 2, 0, 0]` for the courses 0 to 5, and `order` begins with 4, 5.

| `head` | Course | Who needs it, new counts | `order` after | `tail` |
|---|---|---|---|---|
| 0 | 4 | 1: 1 → 0, append; 2: 1 → 0, append | `4 5 1 2 _ _` | 4 |
| 1 | 5 | 3: 2 → 1 | `4 5 1 2 _ _` | 4 |
| 2 | 1 | 0: 2 → 1 | `4 5 1 2 _ _` | 4 |
| 3 | 2 | 0: 1 → 0, append | `4 5 1 2 0 _` | 5 |
| 4 | 0 | 3: 1 → 0, append | `4 5 1 2 0 3` | 6 |
| 5 | 3 | nobody | `4 5 1 2 0 3` | 6 |

`tail` is 6 and so is `numCourses`. It returns `[4, 5, 1, 2, 0, 3]`.

Now the circle, `numCourses = 4` with `[[1, 0], [2, 1], [1, 2], [3, 2]]`. `missing` is `[0, 2, 1, 1]`.

| `head` | Course | Who needs it, new counts | `order` after | `tail` |
|---|---|---|---|---|
| 0 | 0 | 1: 2 → 1, still waits for 2 | `0 _ _ _` | 1 |

`head` is 1 and so is `tail`. The loop ends, `tail` is not 4, and the result is `[]`. The array in memory is `[0, 0, 0, 0]` now, because Java fills new arrays with 0. If I returned it, it would look like an answer.

#### Java code

```java title="Approach 3: count what is missing (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public int[] findOrder(int numCourses, int[][] prerequisites) {
        List<List<Integer>> next = new ArrayList<>();     // next.get(b): courses that need b
        int[] missing = new int[numCourses];              // prerequisites that are not in the order yet
        for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
        for (int[] p : prerequisites) {
            next.get(p[1]).add(p[0]);                     // [a, b]: b comes before a
            missing[p[0]]++;
        }

        int[] order = new int[numCourses];                // the answer, and the queue at the same time
        int tail = 0;
        for (int c = 0; c < numCourses; c++) {
            if (missing[c] == 0) order[tail++] = c;
        }
        for (int head = 0; head < tail; head++) {         // order[head..tail-1] is waiting
            for (int v : next.get(order[head])) {
                if (--missing[v] == 0) order[tail++] = v;
            }
        }
        return tail == numCourses ? order : new int[0];
    }
}
```

#### Time complexity

**O(n + m).** Reading the pairs is m steps. `head` moves over each position once, and each list is read once, when its course is handled. For the largest input, 3,998,000 pairs, that is about 8 · 10^6 steps, and nothing is read a second time.

#### Space complexity

**O(n + m)**: m list entries and n counts. `order` is the output. There is no recursion and no extra queue. With 4 million pairs the lists are the largest part. The follow-up on memory shows how to shrink them.

## 5. Comparison table

n = courses, m = pairs, t = terms, that is the number of courses in the longest chain. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Term by term | O(t · (n + m)) | O(n · (n + m)), about 4 · 10^9 | O(n) |
| 2. Depth-first search from the back | O(n + m) | O(n + m) | O(n + m), calls up to n deep |
| 3. Count what is missing | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Term by term | No lists; shows which courses share a term | Reads all pairs again for each term | Few terms, or when the terms themselves are asked |
| 2. Depth-first search from the back | Short with recursion; no counts | Deep calls on long chains; first course is known last | When you run such a search anyway |
| 3. Count what is missing | No recursion; the order grows from the front | Needs the counts and the lists to agree | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It builds the order from the left, has a simple test for failure, and cannot overflow the call stack.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must look at essentially every pair, because one pair can turn a valid order into a wrong one. So Ω(n + m) is a lower bound.

**When another one is better in practice:** Approach 2 is as fast. Many people find it shorter. With n ≤ 2,000 its depth is no problem. Choose the one that you can explain without looking at your notes.

**Where to stop:** when the failure case returns an empty array, and a course without pairs is in the result. Using the array as its own queue is nice, but an `ArrayDeque` is equally correct in an interview.

## 7. Interview script: code it and test it

### What I say while coding

> "`next.get(p[1]).add(p[0])`: b is `p[1]`, and it comes first. So a, which is `p[0]`, goes into the list of b. And `missing[p[0]]` goes up, because a is the one who waits."

> "I go over all course numbers to find the free ones, not over the pairs. Courses without pairs are free too."

> "Everything between `head` and `tail` is waiting. The loop condition reads `tail` again each time, so courses that are appended during the loop are handled later."

> "In the last line I check `tail`. If it's too small, I return a new array of length 0. I must not return the half-filled one."

### Testing out loud

**Example 2 (normal case):** `missing` is `[0, 1, 1, 2]`. 0 is first. It frees 1 and 2. After 1, course 3 still misses one, and after 2 it is free. Result `[0, 1, 2, 3]`. Correct.

**Example 1:** `missing` is `[0, 1]`. Result `[0, 1]`. Correct.

**One course:** `missing` is `[0]`. Result `[0]`. Correct.

**Several courses, no pairs:** `numCourses = 3`. All three are written before the main loop, and nothing changes after that. Result `[0, 1, 2]`. Correct.

**Two that need each other:** `[[1, 0], [0, 1]]`. `missing` is `[1, 1]`. `tail` stays 0, the loop does not run, and 0 is not 2. Result `[]`. Correct.

**A circle with a course behind it:** traced above. Result `[]`. Correct.

**A chain against the numbers:** `[[0, 1], [1, 2], [2, 3], [3, 4]]`. Only 4 is free, and each course frees one more. Result `[4, 3, 2, 1, 0]`. Correct.

**Courses that appear in no pair:** `numCourses = 4`, `[[3, 1]]`. 0, 1 and 2 are written first. Handling 1 frees 3. Result `[0, 1, 2, 3]`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction of a pair, any order, empty array on failure |
| Term by term | 4 min | A correct order, and why it reads too much |
| From the back | 6 min | Postorder, why on leaving and not on entering |
| From the front | 6 min | Counts, the array as a queue, the test at the end |
| Code | 9 min | Lists, counts, loop |
| Trace | 5 min | Example 4 and the circle |
| Challenges and follow-ups | 9 min | Postorder, terms, memory |
| Reserve | 2 min | |

**Where the time should go:** into one sentence that explains the order, such as "a course is appended when its last prerequisite has been handled". Check the direction with Example 1 before you write the rest.

**If you get stuck:**

1. Write the term-by-term version. It is correct, and it already contains the idea "take what is free".
2. If your order comes out backwards, check the direction of the arrows first, and then the direction of filling. Two mistakes can cancel each other out in small tests.
3. If you forget how to notice a cycle, count the courses in the result.

## 9. Interviewer challenges

### About building the order

#### In the depth-first version, why do you write a course when you leave it, not when you enter it?

**What they are testing:** whether you understand postorder or have only learned it by heart.

**How to reason:** ask at which moment you know enough about the position of u.

**What I say:** "When I leave u, everything that must come after u has its place. So the next free place from the back is right for u. When I enter u, I don't know yet which prerequisites of u are still to come. Written on entry, Example 4 gives `[0, 3, 1, 2, 4, 5]`. There 0 comes before 1, although it needs 1."

**Nuance:** Example 1 passes even with the wrong version. An order bug needs an example in which a course is reached before its prerequisites.

#### Can you avoid the reversing completely in the depth-first version?

**What they are testing:** whether you see that direction of arrows and direction of filling belong together.

**How to reason:** if the arrows go the other way, from a course to its prerequisites, what is finished when a course is left?

**What I say:** "Yes. I can follow each course to its prerequisites instead. When I leave a course, all its prerequisites have been written. So I append it at the front part, from left to right, and nothing is reversed. For Example 4 this gives `[4, 1, 2, 0, 5, 3]`, which is valid."

**Nuance:** so there are two right combinations: arrows to the later course and filling from the back, or arrows to the prerequisite and filling from the front. Mixing them gives an order that is exactly backwards.

### About failure

#### What do you return if you find the cycle in the middle of the work?

**What they are testing:** whether you follow the contract, and whether you leak half a result.

**How to reason:** what can the caller see, and how do they tell success from failure?

**What I say:** "An array of length 0. Not `null`, because the statement says empty. And not the array that I've been filling. In the example with the circle, it contains `[0, 0, 0, 0]`: one real course, and three zeros that Java put there. The caller couldn't see that something is wrong."

**Nuance:** in my own library code I might prefer an exception or an `Optional`. In the interview the statement decides.

#### Your array is the queue and the answer. Isn't that dangerous?

**What they are testing:** whether you can defend a trick.

**How to reason:** say what is written, what is read, and whether anything is ever overwritten.

**What I say:** "Courses are only appended at `tail`, and `head` only reads. No position is written twice. Each course is appended at most once, so `tail` can't run over the end. If you prefer it, I can use an `ArrayDeque` and a separate result. The complexity is the same."

**Nuance:** this only works because courses leave the queue in the same order in which they enter it. With a priority queue, I would need two containers.

## 10. Follow-up questions the interviewer might ask

**"How many terms do I need if I can take any number of courses per term?"**
Handle the array in blocks: everything that is between `head` and `tail` at the start of a term belongs to this term. O(n + m) time and space. The answer is the length of the longest chain, as in [[cses-longest-flight-route|Longest Flight Route]].

**"Return the smallest order in dictionary order."**
Replace the queue by a min-heap of free courses, and write a course when it leaves the heap. O(n log n + m) time, O(n + m) space.

**"Return all valid orders."**
Backtracking: at each step try every free course, and undo it afterwards. There can be n! orders, for example without any pairs. So it takes at least the number of orders times n, and it is only possible for very small n.

**"Four million pairs in lists of Integer objects: can you use less memory?"**
Count first how many courses need each b, and turn the counts into start positions in one `int` array of length m. Then write each a into its place. Time stays O(n + m), and the arrows take 4 bytes each. The rest of the algorithm does not change.

**"Which courses are blocked, and by what?"**
Blocked are all courses with `missing > 0` at the end. Not all of them are on a cycle. To print a cycle, go from a blocked course to a prerequisite that is blocked too, until one repeats. O(n + m). See [[cses-round-trip-ii|Round Trip II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading `[a, b]` as "a before b".** Approach 3 then returns `[1, 0]` for Example 1 and `[3, 1, 2, 0]` for Example 2 (verified). Both are exactly backwards. The impossible inputs still give `[]`, so they do not show the mistake.
- **Writing courses on entry in the depth-first search.** Example 2 then gives `[0, 1, 3, 2]`, but 3 needs 2 (verified).
- **Forgetting to reverse the postorder.** With arrows to the later course and filling from the left, Example 1 gives `[1, 0]` (verified).

### Implementation mistakes

> [!MISTAKE] Returning the half-filled array
> If the last line is only `return order`, the two courses that need each other give `[0, 0]`, and the example with the circle gives `[0, 0, 0, 0]` (verified). Both look like arrays of courses. Compare `tail` with `numCourses`.

- **Changing the direction in only one of two lines.** If the list is built from a to b, but `missing[a]` is counted, Example 1 returns `[]` (verified).
- **Starting only with course 0.** The free courses can be anywhere. In Example 4 they are 4 and 5.
- **Calling `place` again for courses that are done.** Without the check for `NEW`, a course would be written several times, and `free` would run below 0.
- **Returning `null` on failure.** The statement asks for an empty array.

## 12. Pattern recognition

**The pattern:** build a complete order from "before" rules. From the front with counts, or from the back with postorder.

**Signals in the problem statement:**

- "Return the ordering", "in which order can you …".
- "If there are many valid answers, return any of them".
- "If it is impossible, return …": a cycle must be noticed.
- Rules between two things, with a direction.

**Related problems in this list:**

- [[nc-course-schedule|Course Schedule]]: only yes or no. The page is about noticing the cycle.
- [[cses-course-schedule|Course Schedule (CSES)]]: 10^5 courses, and the pairs are the other way round.
- [[nc-course-schedule-iv|Course Schedule IV]]: uses such an order to answer many questions.
- [[nc-alien-dictionary|Alien Dictionary]]: you must find the rules first.
- [[nc-build-matrix-with-conditions|Build a Matrix With Conditions]]: two independent orders, one for the rows and one for the columns.

**Takeaway:** a course may be written when nothing it needs is missing. Then check that all of them were written.

## 13. 60-second revision card

**Key insight:** append a course at the moment when its last prerequisite has been handled. The result array can serve as the queue.

**Invariant:** `missing[v]` counts the prerequisites of v that have not been handled. Everything from `head` to `tail − 1` is free and has its final place.

**Complexity:** O(n + m) time and space, with m up to n(n − 1).

**Code skeleton:**

```java title="Course Schedule II with one array" fragment="public int[] findOrder(int numCourses, int[][] prerequisites)"
List<List<Integer>> next = new ArrayList<>();
int[] missing = new int[numCourses];
for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
for (int[] p : prerequisites) {
    next.get(p[1]).add(p[0]);
    missing[p[0]]++;
}
int[] order = new int[numCourses];
int tail = 0;
for (int c = 0; c < numCourses; c++) if (missing[c] == 0) order[tail++] = c;
for (int head = 0; head < tail; head++) {
    for (int v : next.get(order[head])) if (--missing[v] == 0) order[tail++] = v;
}
return tail == numCourses ? order : new int[0];
```

**Main traps:**

- `[a, b]` means b first: the list belongs to `p[1]`, the count to `p[0]`.
- Start with all courses whose count is 0.
- Return `new int[0]` if the array isn't full.
- Depth-first: write on leaving, and from the back.

**What to say in one breath:** "Pair a, b means b before a. I count what each course misses, write the free ones into the result, and walk through it. Each course I pass lowers the counts of those that need it, and a count of zero appends a course. If the array is full, it's a valid order. If not, there's a cycle, and I return an empty array. O(n + m)."
