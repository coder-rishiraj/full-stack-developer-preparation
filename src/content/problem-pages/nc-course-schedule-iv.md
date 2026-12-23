---
problemId: nc-course-schedule-iv
title: Course Schedule IV
source: neetcode
sourceUrl: https://leetcode.com/problems/course-schedule-iv/
difficulty: medium
patterns: [graphs, topological-sort, transitive-closure]
relatedLessons: [a8-topological-sorting, a8-floyd-warshall, a8-graph-representation, a8-bfs, a13-bitmasking, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are `numCourses` courses with the numbers 0 to `numCourses - 1`. A pair `[a, b]` in `prerequisites` says that course a has to be taken before course b. This also works over several steps: if a comes before b, and b comes before c, then a is a prerequisite of c. For each question `[u, v]` in `queries`, say whether u is a prerequisite of v, directly or over other courses. Return the answers as a list of booleans, in the order of the questions.

**Example 1**

- Input: `numCourses = 2`, `prerequisites = [[1, 0]]`, `queries = [[0, 1], [1, 0]]`
- Output: `[false, true]`
- Why: 1 comes before 0. So 0 is not a prerequisite of 1, but 1 is a prerequisite of 0.

**Example 2**

- Input: `numCourses = 2`, `prerequisites = []`, `queries = [[1, 0], [0, 1]]`
- Output: `[false, false]`
- Why: there are no rules, so no course needs another one.

**Example 3**

- Input: `numCourses = 3`, `prerequisites = [[1, 2], [1, 0], [2, 0]]`, `queries = [[1, 0], [1, 2]]`
- Output: `[true, true]`

**Example 4** (an extra example)

- Input: `numCourses = 6`, `prerequisites = [[4, 1], [4, 2], [1, 0], [2, 0], [0, 3]]`, `queries = [[4, 3], [1, 2], [3, 4], [2, 3], [5, 0]]`
- Output: `[true, false, false, true, false]`
- Why: 4 comes before 1, 1 before 0, and 0 before 3, so 4 is a prerequisite of 3. No pair says anything about 5.

**What the problem statement guarantees**

- 2 ≤ numCourses ≤ 100.
- 0 ≤ prerequisites.length ≤ numCourses · (numCourses − 1) / 2, all pairs are different, and a ≠ b in each pair.
- The prerequisites contain no cycle.
- 1 ≤ queries.length ≤ 10^4, and u ≠ v in each question.
- All course numbers are between 0 and numCourses − 1.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A first solution is not hard to find. The interesting part is what happens when there are many questions.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 4 with arrows. Answer the five questions by hand.
3. Write down for each course the complete list of courses that come before it. In which order is this easiest?
4. Say a first solution, and its cost for 100 courses and 10,000 questions. Is it too slow, or fast enough?
5. Write the code. Test it with a question that needs three steps.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are 10,000 questions, but how many *different* questions can there be with 100 courses? Could you prepare all answers?

> [!HINT] Hint 2: the kind of tool you need
> Suppose you know everything that comes before course u, and there is a pair `[u, v]`. What do you know about v? In which order must you go through the courses so that the knowledge about u is complete when you use it?

> [!HINT] Hint 3: almost the whole plan
> Give each course a set of all courses before it. Take the courses in an order in which every prerequisite comes first. When you take u, add the set of u and u itself to the set of each course v with a pair `[u, v]`. A set of up to 100 courses fits into two `long` values. Then each question is one look at one bit.

**Check yourself before revealing the walkthrough**

- [ ] My answer for Example 1 is `[false, true]`, not `[true, false]`
- [ ] A question over several steps gives `true`
- [ ] A course that appears in no pair works
- [ ] I can say how many steps my solution needs for 100 courses and 10,000 questions
- [ ] I can say why my solution does not miss an indirect prerequisite

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each pair `[a, b]` means a before b. Let me say this once more, because in Course Schedule I and II it's the other way round: there, `[a, b]` means that b comes first.

**Interviewer:** Correct. In this problem, the first number comes first.

**Me:** And a question `[u, v]` asks whether u must be taken before v. So the questions have the same direction as the pairs. Do indirect prerequisites count?

**Interviewer:** Yes, over any number of steps.

**Me:** Can the pairs contradict each other, in a circle?

**Interviewer:** No, there is no cycle. That's guaranteed.

**Me:** Good. How large is the input? The number of questions matters to me most.

**Interviewer:** At most 100 courses, and up to 10,000 questions.

**Me:** So there can be up to 4,950 pairs. There are only 9,900 different questions, since u and v are different. So some questions may repeat, and it could pay to prepare a table with all answers. Let me draw an example.

```mermaid title="Example 4: an arrow goes from a course to a course that needs it"
flowchart LR
    A((4)) --> B((1))
    A --> C((2))
    B --> D((0))
    C --> D
    D --> E((3))
    F((5))
```

**Me:** Is 4 a prerequisite of 3? I follow the arrows: 4, 1, 0, 3. Yes. Is 1 a prerequisite of 2? From 1 I only get to 0 and 3. No. So "u is a prerequisite of v" means "there is a way along the arrows from u to v".

Points with arrows between them form a **directed graph**. The courses are its **vertices** and the pairs are its **edges**. If there is no way along the arrows that comes back to its start, the graph is a **DAG**, a directed acyclic graph. The table of all answers "can v be reached from u?" is called the **transitive closure** of the graph. The basics are in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 2 ≤ numCourses ≤ 100 | A table with 100 · 100 entries is tiny. Even n³ is only 10^6. |
| Up to n(n − 1)/2 pairs, all different | At most 4,950 arrows. That is the largest number possible without a cycle. |
| No cycle | There is an order in which each course comes after all its prerequisites. |
| 1 to 10^4 questions | The work per question gets multiplied by 10^4. It should be small. |
| u ≠ v in each question | I don't have to decide whether a course is its own prerequisite. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `[a, b]` means a before b | My arrow goes from a to b. |
| Indirect prerequisites count | Looking for the pair itself in the list is not enough. |
| The answers must be in the order of the questions | I go over `queries` from left to right. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I must not change the given arrays | I build my own lists and tables. |
| The same question can appear twice | The statement does not forbid it. A table does not mind. |

### Edge cases I will keep in mind

- No pairs at all: Example 2.
- A question over the whole chain, in both directions: `[[3, 2], [2, 1], [1, 0]]` with the questions `[3, 0]` and `[0, 3]`.
- Two separate parts: `[[0, 1], [2, 3]]` with the questions `[0, 3]`, `[0, 1]`, `[2, 1]`.
- The same question twice: `[[0, 1], [1, 2]]` with `[0, 2]`, `[0, 2]`, `[2, 0]`.
- More than 64 courses, if I use the bits of a `long`: 66 courses with `[[40, 65], [65, 0]]` and the questions `[40, 0]` and `[8, 0]`.

## 4. Think out loud: from first idea to best solution

> "A question asks whether there is a way from u to v. One search answers it. But 10,000 questions mean 10,000 searches, and most of them repeat each other. One search from u can answer all questions about u at once, so 100 searches are enough. Then I look at those 100 searches. The search from 4 walks through everything behind 1, and the search from 1 does it again. If I go through the courses in the right order, each arrow needs to be used only once, for all starts together."

### Approach 1: One search per question

#### What I say out loud

> "For a question `[u, v]` I start at u and follow the arrows. If I meet v, the answer is true. If I run out of courses, it's false. I mark the courses that I've seen, so I don't look at them twice."

#### Intuition

This is the question itself, written as code. Searching in rings around the start is **[[a8-bfs|breadth-first search]]**. A depth-first search would do as well, because only "reached or not" matters.

#### Algorithm

1. For each pair `[a, b]`, add b to the list of a.
2. For each question `[u, v]`: put u into a queue and mark it.
3. Take a course out. For each arrow to a course w: if w is v, the answer is `true`. If w is not marked, mark it and put it into the queue.
4. If the queue becomes empty, the answer is `false`.

#### Why it is correct

- **A `true` is right:** the search only follows arrows, so it got from u to v along pairs. The first course of each pair must come before the second one, so u comes before v.
- **A `false` is right:** if there were a way from u to v, its first arrow would lead to a course that gets marked. From there the next one gets marked, and so on up to v.

#### Dry run

Example 4.

| Question | Queue at each step | Answer |
|---|---|---|
| `[4, 3]` | [4], then [1, 2], then [2, 0], then [0], which has an arrow to 3 | true |
| `[1, 2]` | [1], then [0], then [3], then empty | false |
| `[3, 4]` | [3], then empty | false |
| `[2, 3]` | [2], then [0], which has an arrow to 3 | true |
| `[5, 0]` | [5], then empty | false |

The result is `[true, false, false, true, false]`. The piece from 0 to 3 was looked at in three of the five searches.

#### Java code

```java title="Approach 1: one search per question"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Boolean> checkIfPrerequisite(int numCourses, int[][] prerequisites, int[][] queries) {
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
        for (int[] p : prerequisites) next.get(p[0]).add(p[1]);   // here p[0] comes first

        List<Boolean> answer = new ArrayList<>();
        for (int[] q : queries) answer.add(leadsTo(q[0], q[1], next));
        return answer;
    }

    /** Is there a way from u to v along the arrows? */
    private boolean leadsTo(int u, int v, List<List<Integer>> next) {
        boolean[] seen = new boolean[next.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        seen[u] = true;
        queue.add(u);
        while (!queue.isEmpty()) {
            for (int w : next.get(queue.remove())) {
                if (w == v) return true;
                if (!seen[w]) {
                    seen[w] = true;
                    queue.add(w);
                }
            }
        }
        return false;
    }
}
```

#### Time complexity

Let n be the number of courses, m the number of pairs, and q the number of questions.

**O(q · (n + m)).** Each search looks at each course and each arrow at most once, and it makes a new array of n marks.

The worst case here: all 4,950 pairs of 100 courses, and 10,000 times a question that must search almost everything. I counted 48,510,000 looks at arrows. By the rough guide of 10^8 simple steps per second, that is below one second. So this version is slow in comparison, but it isn't hopeless for these limits.

#### Space complexity

**O(n + m)** for the lists, the marks and the queue. The list of answers is the output and is not counted.

#### The bridge to the next approach

> "10,000 questions, but only 100 different starts. So on average, 100 questions share the same u, and I search from it 100 times. What does a search from u know at the end, if I don't stop it early? It has marked every course behind u. That is the answer to every question `[u, …]`. So I run it once per course and keep the marks."

### Approach 2: One search per course

#### What I say out loud

> "I prepare a table `reach[u][v]`. Row u consists of the marks of one search that starts at u. After 100 searches the table is complete, and each question is one look into the table."

#### Intuition

The table for Example 4, with 1 for "u is a prerequisite of v":

```text
          v = 0  1  2  3  4  5
u = 0         .  .  .  1  .  .
u = 1         1  .  .  1  .  .
u = 2         1  .  .  1  .  .
u = 3         .  .  .  .  .  .
u = 4         1  1  1  1  .  .
u = 5         .  .  .  .  .  .
```

A row says what comes after u. A column says what comes before v. Notice column 3: it contains 0, 1, 2 and 4, so all of these are needed for course 3.

#### Algorithm

1. Build the lists of arrows.
2. For each course u: search from u, without stopping early, and store the marks as row u. The start itself is not marked.
3. For each question `[u, v]`, read `reach[u][v]`.

#### Why it is correct

Row u holds exactly the courses that can be reached from u over at least one arrow, by the same argument as in Approach 1. The start could only be marked if a way led back to it. That would be a cycle, and there is none.

#### Dry run

Example 4.

| Start u | Courses marked | Used for |
|---|---|---|
| 0 | 3 | |
| 1 | 0, 3 | `[1, 2]` → false |
| 2 | 0, 3 | `[2, 3]` → true |
| 3 | none | `[3, 4]` → false |
| 4 | 0, 1, 2, 3 | `[4, 3]` → true |
| 5 | none | `[5, 0]` → false |

The result is `[true, false, false, true, false]`.

#### Java code

```java title="Approach 2: one search per course"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Boolean> checkIfPrerequisite(int numCourses, int[][] prerequisites, int[][] queries) {
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
        for (int[] p : prerequisites) next.get(p[0]).add(p[1]);

        boolean[][] reach = new boolean[numCourses][];            // reach[u][v]: u is needed for v
        for (int u = 0; u < numCourses; u++) reach[u] = searchFrom(u, next);

        List<Boolean> answer = new ArrayList<>();
        for (int[] q : queries) answer.add(reach[q[0]][q[1]]);
        return answer;
    }

    /** Marks every course that can be reached from u. */
    private boolean[] searchFrom(int u, List<List<Integer>> next) {
        boolean[] seen = new boolean[next.size()];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(u);
        while (!queue.isEmpty()) {
            for (int w : next.get(queue.remove())) {
                if (!seen[w]) {
                    seen[w] = true;
                    queue.add(w);
                }
            }
        }
        return seen;
    }
}
```

#### Time complexity

**O(n · (n + m) + q).** There are n searches and q looks into the table. For 100 courses with all 4,950 pairs, I counted 166,650 looks at arrows. That is about 290 times less than in Approach 1. The number does not depend on the questions.

#### Space complexity

**O(n² + m)**: the table has n² entries, 10,000 for n = 100.

#### The bridge to the next approach

> "This would already be a good answer. What is still repeated? The search from 4 goes to 1 and 2, and walks from there to 0 and 3. The searches from 1 and 2 walk there as well. Three searches find out the same thing: after 0 comes 3.
>
> Could one course use what another one knows already? Look at the arrow from u to v. Everything that comes before u also comes before v, and so does u itself. So if the set of u is complete, I can add it to the set of v in one go. I need each arrow only once.
>
> The question is when the set of u is complete. When all courses before u have been handled. So I need an order in which prerequisites come first. The guarantee that there is no cycle tells me that such an order exists.
>
> And adding a set to another one: if I store a set as bits, one `long` covers 64 courses, and an OR adds them all at once."

### Approach 3: Pass the sets on in topological order (recommended)

#### What I say out loud

> "For each course I keep the set of all courses that come before it. I take the courses in an order in which all prerequisites come first. When I take u, its set is finished. For each arrow from u to v, I add the set of u, plus u itself, to the set of v. The sets are bits in `long` values. At the end, the question `[u, v]` is: is bit u set in the set of v?"

#### Intuition

Think of notes that are handed on. Each course has a note with all courses that must be taken before it. When a course is taken, it copies its note onto the notes of all courses that wait for it, and adds its own number. A course can only hand on its note when it has received all the notes it waits for.

An order in which every arrow goes from an earlier to a later course is a **[[a8-topological-sorting|topological order]]**. Kahn's algorithm produces one: count the open prerequisites of each course, take a course with the count 0, and lower the counts of the courses that wait for it. The page [[cses-course-schedule|Course Schedule (CSES)]] explains why this works. Here the order is not the answer. It is the timetable for the notes.

```mermaid title="Example 4: the finished set of each course (what comes before it)"
flowchart LR
    A["4: { }"] --> B["1: {4}"]
    A --> C["2: {4}"]
    B --> D["0: {1, 2, 4}"]
    C --> D
    D --> E["3: {0, 1, 2, 4}"]
    F["5: { }"]
```

Notice how 0 gets its set. It receives {4} and 1 from course 1, and {4} and 2 from course 2. The 4 arrives twice. For a set this is no problem.

**How a set becomes bits.** A `long` has 64 bits. Bit i says whether course i is in the set. For course 0 in the example, the bits 1, 2 and 4 are set, which is 10110 in binary. The union of two sets is the operation `|`, bit by bit, in one step. For 100 courses two `long` values are needed: course u is in word `u / 64` at the bit `u % 64`. More on this is in [[a13-bitmasking|Bitmasking]].

#### Algorithm

1. For each pair `[a, b]`: add b to the list of a, and add 1 to `open[b]`.
2. Start all sets empty. Put all courses with `open` = 0 into a queue.
3. Take a course u out. For each v in the list of u:
   - add all bits of `before[u]` to `before[v]`,
   - set bit u in `before[v]`,
   - lower `open[v]`. If it is 0 now, put v into the queue.
4. For each question `[u, v]`: read bit u of `before[v]`.

#### Why it is correct

**Invariant:** when a course is taken out of the queue, its set contains exactly the courses that come before it.

- The first course taken out has no arrow into it. Its set is empty, and that is right.
- Now take a later course v, and assume that the sets of all courses taken before it were right. v was put into the queue only after all courses with an arrow to v had been taken. Each of them, say u, added its complete set and itself.
- **Nothing wrong gets in:** u comes before v because of the arrow. Everything before u comes before v as well.
- **Nothing is missing:** let x be a course that comes before v. Then there is a way from x to v. Its last arrow starts at some course u. Either x is u, or x comes before u and is in the set of u. In both cases it was added.
- **Every course is taken out**, because there is no cycle.

**The 20-second version to say to the interviewer:**

> "I process the courses so that all prerequisites come first. The set of a course is the union over its direct prerequisites: each of them, and everything in its set. When I take a course, all its direct prerequisites were taken, so its set is complete. Each arrow costs one OR of two words. That's O(n + m · n/64) for the sets, and each question is one bit."

#### Dry run

Example 4. At the start, `open` is `[2, 1, 1, 1, 0, 0]`, and the queue is 4, 5.

| Taken out u | Its set | What is passed on | Queue after |
|---|---|---|---|
| 4 | { } | 1 and 2 get {4}, both are free now | 5, 1, 2 |
| 5 | { } | nobody waits for 5 | 1, 2 |
| 1 | {4} | 0 gets {1, 4}, but still waits for 2 | 2 |
| 2 | {4} | 0 gets {2, 4} and has {1, 2, 4} now, free | 0 |
| 0 | {1, 2, 4} | 3 gets {0, 1, 2, 4}, free | 3 |
| 3 | {0, 1, 2, 4} | nobody waits for 3 | empty |

Now the questions:

| Question | Looked up | Answer |
|---|---|---|
| `[4, 3]` | is 4 in the set of 3, {0, 1, 2, 4}? | true |
| `[1, 2]` | is 1 in the set of 2, {4}? | false |
| `[3, 4]` | is 3 in the set of 4, { }? | false |
| `[2, 3]` | is 2 in the set of 3? | true |
| `[5, 0]` | is 5 in the set of 0, {1, 2, 4}? | false |

#### Java code

```java title="Approach 3: sets as bits, passed on in topological order (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Boolean> checkIfPrerequisite(int numCourses, int[][] prerequisites, int[][] queries) {
        List<List<Integer>> next = new ArrayList<>();
        int[] open = new int[numCourses];                         // direct prerequisites not handled yet
        for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
        for (int[] p : prerequisites) {
            next.get(p[0]).add(p[1]);
            open[p[1]]++;
        }

        int words = (numCourses + 63) / 64;
        long[][] before = new long[numCourses][words];            // bit u of before[v]: u is needed for v
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int v = 0; v < numCourses; v++) {
            if (open[v] == 0) ready.add(v);
        }
        while (!ready.isEmpty()) {
            int u = ready.remove();                               // before[u] is complete now
            for (int v : next.get(u)) {
                for (int w = 0; w < words; w++) before[v][w] |= before[u][w];
                before[v][u / 64] |= 1L << (u % 64);              // and u itself
                if (--open[v] == 0) ready.add(v);
            }
        }

        List<Boolean> answer = new ArrayList<>();
        for (int[] q : queries) answer.add((before[q[1]][q[0] / 64] >>> (q[0] % 64) & 1) == 1);
        return answer;
    }
}
```

#### Time complexity

**O(n²/64 + n + m · ⌈n/64⌉ + q).** Making the sets needs n arrays of ⌈n/64⌉ words. Each course enters the queue once. Each arrow is used once and costs ⌈n/64⌉ OR steps. Each question is one look.

For 100 courses and 4,950 pairs, each set has 2 words. I counted 9,900 OR steps. Approach 2 needed 166,650 looks in the same case.

**An honest comparison.** With only 100 courses, all approaches on this page stay below 10^8 simple steps. The 10,000 questions must be read and answered in any case, and for Approach 3 this costs as much as building the sets. So the gain over Approach 2 is real, but nobody would notice it here. It counts when n is in the thousands. The factor 1/64 is a constant, so it does not change the order of growth in n: m can be about n²/2, and then the bound is still n³ divided by a constant.

#### Space complexity

**O(n + m + n · ⌈n/64⌉)**: the lists, the counts, and 100 · 2 `long` values. That is 1,600 bytes for the bits, compared with 10,000 `boolean` values in Approach 2.

#### The bridge to the next approach

> "This is my answer. But for a table of all pairs, there is a classic method with very little code. It needs no lists, no queue and no order. It is slower on paper, and for 100 courses that doesn't matter."

### Alternative: Floyd–Warshall on yes and no

#### What I say out loud

> "I start with a table of the direct pairs. Then I allow one course after another as a stop in between. If i leads to k, and k leads to j, then i leads to j. After all courses have been allowed as k, the table is complete."

#### Intuition

This is the [[a8-floyd-warshall|Floyd–Warshall]] method. It normally computes shortest distances. Here only "reachable" matters, so plus becomes *and*, and minimum becomes *or*. In this form it is also called Warshall's algorithm.

Any way from i to j has some stops in between. After round k, the table knows all ways whose stops are among the courses 0 to k. When k is the last course, all ways are allowed.

#### Algorithm

1. Set `reach[a][b] = true` for each pair `[a, b]`.
2. For each k from 0 to n − 1, for each i with `reach[i][k]`, for each j with `reach[k][j]`: set `reach[i][j] = true`.
3. Answer the questions from the table.

#### Why it is correct

- **Nothing wrong gets in:** an entry is only set if there are ways from i to k and from k to j, and together they are a way from i to j.
- **Nothing is missing:** after round k, all ways with stops only among 0 to k are known. Take such a way that uses k. There is no cycle, so k appears once. The parts before and after k only have stops among 0 to k − 1. They are in the table already, and round k joins them.

#### Dry run

Example 4. At the start, the entries 4→1, 4→2, 1→0, 2→0 and 0→3 are set.

| Round k | Rows i that lead to k | New entries |
|---|---|---|
| 0 | 1, 2 | 1→3, 2→3 |
| 1 | 4 | 4→0, 4→3 |
| 2 | 4 | none, 4→0 and 4→3 are known |
| 3 | 0, 1, 2, 4 | none, no arrow starts at 3 |
| 4 | none | none |
| 5 | none | none |

The entry 4→3 appears in round 1, by joining 4→1 with 1→3. The entry 1→3 was new in round 0. This gives the same table as in Approach 2.

#### Java code

```java title="Alternative: Floyd-Warshall for reachability"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<Boolean> checkIfPrerequisite(int numCourses, int[][] prerequisites, int[][] queries) {
        boolean[][] reach = new boolean[numCourses][numCourses];
        for (int[] p : prerequisites) reach[p[0]][p[1]] = true;

        for (int k = 0; k < numCourses; k++) {                    // k is now allowed in between
            for (int i = 0; i < numCourses; i++) {
                if (!reach[i][k]) continue;
                for (int j = 0; j < numCourses; j++) {
                    if (reach[k][j]) reach[i][j] = true;
                }
            }
        }

        List<Boolean> answer = new ArrayList<>();
        for (int[] q : queries) answer.add(reach[q[0]][q[1]]);
        return answer;
    }
}
```

#### Time complexity

**O(n³ + m + q).** Three nested loops with n steps each, so at most 10^6 steps for n = 100. The line with `continue` skips rows that do not lead to k. In the case with all 4,950 pairs I counted 495,000 looks in the innermost loop.

#### Space complexity

**O(n²)** for the table. If each row were stored as bits, the innermost loop would become an OR of two words. That is O(n³/64) time.

## 5. Comparison table

n = courses, m = pairs, q = questions. The last column in brackets gives the counted steps for n = 100, m = 4,950, q = 10,000. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One search per question | O(q · (n + m)) | O(q · (n + m)) (48,510,000 looks) | O(n + m) |
| 2. One search per course | O(n · (n + m) + q) | O(n · (n + m) + q) (166,650 looks) | O(n² + m) |
| 3. Sets in topological order | O(n²/64 + n + m · ⌈n/64⌉ + q) | the same (9,900 OR steps) | O(n + m + n²/64) |
| Alternative: Floyd–Warshall | O(n³ + m + q) | O(n³ + m + q) (495,000 looks) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One search per question | Nothing to prepare; little memory | Repeats everything for each question | A few questions on a large graph |
| 2. One search per course | Easy; works with cycles too | Walks through shared parts again and again | If bits feel risky; for sparse graphs with cycles |
| 3. Sets in topological order | Each arrow once; 64 courses per step | Needs a graph without cycles; bit positions need care | The answer; and when n is in the thousands |
| Alternative: Floyd–Warshall | Five lines; no lists, no queue | n³ even if there are few pairs | Small n, when you want little code |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It uses the guarantee "no cycle", and it does the least work. If you are not sure about the bits, use `boolean[][] before` with a loop over all courses instead. This costs O(n · m), at most 495,000 steps, and the idea is the same.

**Is it optimal?** The questions need Ω(q) steps, and the pairs must be read. For the closure itself, no method is known that is linear in n + m for every graph. The table alone has n² entries. So I would not call it optimal. I would say that it is as good as needed, and far below the limits.

**When another one is better in practice:** for n = 100, Floyd–Warshall is the solution with the smallest risk of a mistake. An interviewer who gives these limits will probably accept it. Approach 2 is right if cycles are possible.

**Where to stop:** as soon as a question costs O(1). All further improvements are too small to measure here.

## 7. Interview script: code it and test it

### What I say while coding

> "`next.get(p[0]).add(p[1])`: in this problem the first number comes first. I write a comment, because the other Course Schedule problems have it the other way round."

> "`(numCourses + 63) / 64` rounds up. For 64 courses it's one word, for 65 it's two."

> "`1L << (u % 64)`: the L is important. With `1 <<` Java would shift an `int`, and there only the lowest five bits of the distance count."

> "Two things go into the set of v: the set of u, and u itself."

> "When I read the answer, I look into the set of `q[1]` for the bit `q[0]`. The set belongs to the later course."

### Testing out loud

**Example 1 (normal case):** the pair `[1, 0]`. 1 is taken first and puts itself into the set of 0. `[0, 1]`: the set of 1 is empty, so false. `[1, 0]`: true. Result `[false, true]`. Correct.

**Example 2, no pairs:** all sets stay empty. Result `[false, false]`. Correct.

**Example 3:** order 1, 2, 0. The set of 2 is {1}, and the set of 0 is {1, 2}. Result `[true, true]`. Correct.

**A whole chain:** `[[3, 2], [2, 1], [1, 0]]`. The sets grow: 2 has {3}, 1 has {2, 3}, 0 has {1, 2, 3}. `[3, 0]` is true and `[0, 3]` is false. Correct.

**Two separate parts:** `[[0, 1], [2, 3]]`. The set of 1 is {0}, and the set of 3 is {2}. `[0, 3]` is false, `[0, 1]` is true, `[2, 1]` is false. Correct.

**The same question twice:** `[[0, 1], [1, 2]]`. The set of 2 is {0, 1}. Result `[true, true, false]`. Correct.

**More than 64 courses:** `[[40, 65], [65, 0]]`. Course 40 is bit 40 of word 0, and course 65 is bit 1 of word 1. The set of 0 has both. `[40, 0]` is true and `[8, 0]` is false. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction, indirect prerequisites, no cycle, number of questions |
| One search per question | 4 min | The idea, and 10,000 · 5,000 steps |
| Prepare all answers | 5 min | One search per course, the table |
| Topological order | 7 min | What u can hand on to v, and when |
| Code | 10 min | Lists, counts, sets, questions |
| Trace | 5 min | Example 4, a course above 64 |
| Challenges and follow-ups | 8 min | Cycles, Floyd–Warshall, larger n |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "when I take u, its set is complete". That is the reason for the order.

**If you get stuck:**

1. Write one search per course. It is correct and fast enough. Then improve it.
2. If the bits confuse you, use `boolean[]` sets first, and replace them at the end.
3. If too many answers are `false`, test a chain of three courses. You probably hand on u without its set.

## 9. Interviewer challenges

### About the order

#### What goes wrong if you process the courses in the order 0, 1, 2, …?

**What they are testing:** whether you know what the topological order is for.

**How to reason:** find a course with a small number that needs a course with a large one.

**What I say:** "Then a course may hand on its set before it is complete. In Example 4, course 0 would go first and hand on only itself to 3. Later 0 learns about 1, 2 and 4, but 3 never hears of it. I ran this version, and it answers `false` to `[4, 3]` and to `[2, 3]`. Both should be `true`."

**Nuance:** the first three examples pass even with this bug. The numbers have to be against the order, over at least two steps.

#### Would your solution work if the prerequisites could contain a cycle?

**What they are testing:** whether you know which guarantee you use.

**How to reason:** what does Kahn's algorithm do with a cycle?

**What I say:** "No. The courses on a cycle never become free, so their sets stay incomplete, and so do the sets of all courses behind them. With cycles I'd use one search per course, or Floyd–Warshall. Both don't need an order."

**Nuance:** for large graphs with cycles, one first shrinks each [[a8-scc|strongly connected component]] into one vertex. The result has no cycle, and the sets can be passed on again.

### About the choice

#### Isn't Floyd–Warshall enough for 100 courses?

**What they are testing:** whether you can judge what an improvement is worth.

**How to reason:** put the real limits into the bounds, and name the point at which it changes.

**What I say:** "Yes, it is. It's at most a million steps and only a few lines. I'd still explain the sets, since they use the guarantee and scale better. With 2,000 courses and 10,000 pairs, Floyd–Warshall can need up to 8 · 10^9 steps. The sets need 10,000 times 32 OR steps, that's 320,000."

**Nuance:** with bits in its rows, Floyd–Warshall needs up to n² ORs of whole rows. For 2,000 courses that is 4 million rows of 32 words, about 1.3 · 10^8 steps. This is fine too.

#### Why sets of what comes before, and not of what comes after?

**What they are testing:** whether you understand the direction of the flow.

**How to reason:** information moves along the arrows, in the order in which courses are taken.

**What I say:** "Because I walk from the first courses to the last ones. When I take u, I know what lies behind me, so I know what comes before u. For the sets of what comes after, I'd have to walk from the last course to the first one. It's the same method with all arrows turned round."

**Nuance:** if I swap the two by mistake, every answer belongs to the question `[v, u]`.

## 10. Follow-up questions the interviewer might ask

**"What if there are 50,000 courses and 100,000 pairs?"**
Then n²/8 bytes of bits are about 312 MB, and there are up to 100,000 · 782 ≈ 8 · 10^7 OR steps. The time is fine, the memory may not be. Work in blocks: take 64 courses as "u", compute one `long` per course that says which of them come before it, and answer the questions of this block. Then take the next 64. O((n + m) · n/64 + q) time, and O(n + m + q) space.

**"For each course, how many courses can be reached from it?"**
Pass the sets on from the end, and count the bits at the end. This is [[cses-reachable-nodes|Reachable Nodes]]. O(m · n/64) time, O(n²/64) space. You can't add up the counts instead, because a course that is reached over two ways would be counted twice.

**"The questions arrive one at a time, and there are very few of them."**
Then preparing a table is wasted work. Use one search per question: O(n + m) time each, and O(n + m) space.

**"New pairs are added between the questions."**
With a table, a new pair `[a, b]` means: every course that leads to a, and a itself, now also leads to b and everything behind b. If the rows are bits, that is one OR for up to n rows: O(n · n/64) per new pair, O(n²/64) space.

**"Return the chain of courses, not only true or false."**
Search from u and remember for each course where you came from. Then go back from v. O(n + m) time and space per question.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the direction from Course Schedule I and II.** If `[a, b]` is read as "b before a", Example 1 gives `[true, false]` instead of `[false, true]` (verified). Example 3 gives `[false, false]` instead of `[true, true]` (verified). Example 2 does not show the mistake.
- **Looking only at the direct pairs.** All three LeetCode examples still pass, but Example 4 gives `false` five times (verified). So always test a question over several steps.
- **Leaving out a prerequisite of a prerequisite.** If only u is handed on, and not the set of u, the result is the same as with direct pairs only (verified).

### Implementation mistakes

> [!MISTAKE] Writing `1 << (u % 64)` without the L
> `1` is an `int`, and Java uses only the lowest five bits of the shift distance for an `int`. So `1 << 40` is the same as `1 << 8`. For 66 courses with `[[40, 65], [65, 0]]`, the question `[40, 0]` gives `false`, and the question `[8, 0]` gives `true`. Both are wrong (verified). With at most 31 courses, everything looks fine.

- **Putting k in the middle loop of Floyd–Warshall.** With the order i, k, j and `[[0, 3], [3, 1], [1, 2]]`, the question `[0, 2]` gives `false` instead of `true` (verified). When k = 1 is tried, 0→1 is not known yet, and k = 1 never comes again for this i. The k loop must be outside.
- **Forgetting to add u itself.** Then every set stays empty, and every answer is `false` (verified).
- **Reading the wrong set.** `before` belongs to the second course of the question, and the bit to the first one.

## 12. Pattern recognition

**The pattern:** many questions "does a lead to b?" on a fixed graph. Prepare all answers. Without cycles, one pass in topological order is enough, and sets as bits make it fast.

**Signals in the problem statement:**

- "Directly or indirectly", "a needs b, and b needs c".
- Many questions and few vertices, here 10^4 questions and 100 courses.
- "There is no cycle".
- What a vertex needs can be put together from what its neighbours have.

**Related problems in this list:**

- [[nc-course-schedule|Course Schedule]]: is there an order at all? The pairs are written the other way round there.
- [[nc-course-schedule-ii|Course Schedule II]]: return the order that is only a tool here.
- [[cses-game-routes|Game Routes]]: numbers are passed along the order instead of sets.
- [[cses-reachable-nodes|Reachable Nodes]]: the same sets, for 5 · 10^4 vertices.
- [[nc-evaluate-division|Evaluate Division]]: questions about connections over several steps, with factors.

**Takeaway:** if you process prerequisites first, each course can hand on complete knowledge, and each arrow is needed only once.

## 13. 60-second revision card

**Key insight:** what comes before v is the union over its direct prerequisites u: the set of u, plus u.

**Invariant:** when a course is taken out of the queue, its set is complete.

**Complexity:** O(n²/64 + n + m · ⌈n/64⌉ + q) time, O(n + m + n²/64) space.

**Code skeleton:**

```java title="Course Schedule IV with sets as bits" fragment="public List<Boolean> checkIfPrerequisite(int numCourses, int[][] prerequisites, int[][] queries)"
List<List<Integer>> next = new ArrayList<>();
int[] open = new int[numCourses];
for (int i = 0; i < numCourses; i++) next.add(new ArrayList<>());
for (int[] p : prerequisites) {
    next.get(p[0]).add(p[1]);
    open[p[1]]++;
}
int words = (numCourses + 63) / 64;
long[][] before = new long[numCourses][words];
ArrayDeque<Integer> ready = new ArrayDeque<>();
for (int v = 0; v < numCourses; v++) if (open[v] == 0) ready.add(v);
while (!ready.isEmpty()) {
    int u = ready.remove();
    for (int v : next.get(u)) {
        for (int w = 0; w < words; w++) before[v][w] |= before[u][w];
        before[v][u / 64] |= 1L << (u % 64);
        if (--open[v] == 0) ready.add(v);
    }
}
List<Boolean> answer = new ArrayList<>();
for (int[] q : queries) answer.add((before[q[1]][q[0] / 64] >>> (q[0] % 64) & 1) == 1);
return answer;
```

**Main traps:**

- Here `[a, b]` means a before b.
- Hand on the set of u *and* u.
- `1L`, not `1`, when shifting.
- Bit `q[0]` in the set of `q[1]`.
- The order must be topological, not 0, 1, 2, ….

**What to say in one breath:** "The question is whether there is a way from u to v. I prepare all answers. In topological order, each course passes its set of prerequisites, plus itself, to the courses that wait for it. The sets are bits in longs, so each arrow costs two ORs. Then each question is one bit. For 100 courses, Floyd–Warshall would be fine too."
