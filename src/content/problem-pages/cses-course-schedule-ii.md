---
problemId: cses-course-schedule-ii
title: Course Schedule II
source: cses
sourceUrl: https://cses.fi/problemset/task/1757
difficulty: hard
patterns: [advanced-graphs, topological-sort, heap, greedy]
relatedLessons: [a8-topological-sorting, a7-priority-queues, a10-local-vs-global, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n courses, numbered 1 to n, and m rules. A rule `a b` says that course a must be completed before course b. You take one course after another. Among all orders that obey the rules, print the one that puts course 1 as early as possible. If several orders do that, take those that put course 2 as early as possible, then course 3, and so on.

**Example 1** (the CSES example)

- Input: `4 2`, then the rules `2 1`, `2 3`.
- Output: `2 1 3 4`
- Why: course 1 needs course 2, so it can be second at best. Course 2 is then fixed at place 1. Course 3 can be third.

**Example 2** (an extra example)

- Input: `6 4`, then the rules `5 1`, `4 2`, `3 2`, `6 3`.
- Output: `5 1 6 3 4 2`
- Why: course 1 needs only course 5, so it can be at place 2. Course 2 needs 3 and 4, and 3 needs 6. So course 2 can be at place 6 at best. Course 3 comes next in importance: 6 and 3 go before 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- At least one valid order exists.
- Time limit: 1 second (memory limit 512 MB).

One of the official tests has m = 0, although the statement says 1 ≤ m. A program that reads m lines in a loop handles both.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. There is a program for this problem that looks right, passes the example, and is wrong. Most people write it first. Try to find out by yourself whether yours is that one.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand before you write any code. Do not look at the output while you do it.
3. State precisely when one order is better than another. Compare two orders of Example 2 with your definition.
4. Take the smallest input that is interesting: three courses and the rule `3 1`. List all valid orders and pick the best one.
5. Write the code, then test it on that input.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With three courses and the rule `3 1`, the best order starts with course 3, the largest number. Which course would be a bad choice for the first place, although it is free? Is it easier to say which course should be at the *last* place?

> [!HINT] Hint 2: the kind of tool you need
> Fill the places from the back. A course can be last if no other course needs it. Among those, one is the best choice. Which structure gives you the largest or smallest of a changing collection quickly?

> [!HINT] Hint 3: almost the whole plan
> For every course, count the rules in which it is the first part, so the courses that still need it. Put all courses with count 0 into a heap that returns the largest number. Take one out, write it at the last free place, and lower the counts of its prerequisites. A prerequisite whose count becomes 0 goes into the heap. Work out why the largest number is the right one to put last.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3 1 2` for three courses and the rule `3 1`
- [ ] It prints `5 1 6 3 4 2` for Example 2
- [ ] I can explain the difference between "course 1 as early as possible" and "the smallest number first"
- [ ] It survives a chain of 100,000 courses
- [ ] It works if a rule is given twice

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get rules of the form "a before b" and need an order of all courses. If several orders are possible, there's a preference. Let me say it in my words: I compare the place of course 1 first. Only if it's equal, I compare the place of course 2, and so on.

**Interviewer:** That's right.

**Me:** So that's not the same as the alphabetically smallest order. Let me check with a tiny case: three courses, and 3 must come before 1. The valid orders are 2 3 1, 3 1 2 and 3 2 1. If I compared the orders from left to right as lists of numbers, 2 3 1 would win. But there course 1 is at place 3. In 3 1 2 it's at place 2. So 3 1 2 is the answer?

**Interviewer:** Yes. Good that you checked.

**Me:** Can the rules contradict each other?

**Interviewer:** No, there is always a valid order.

**Me:** Then the rules have no circle. Let me draw the second example.

```mermaid title="Example 2: an arrow from a to b means a before b"
flowchart LR
    5((5)) --> 1((1))
    6((6)) --> 3((3))
    3 --> 2((2))
    4((4)) --> 2
```

**Me:** Course 1 needs only 5, so 5 1 goes first. Course 2 needs 3, 4 and 6: everything that is left. So 2 is at the last place, whatever I do. Between them I want 3 early, so 6 3 and then 4. That's 5 1 6 3 4 2.

An arrangement of the points of a directed graph in which every arrow goes forward is called a **[[a8-topological-sorting|topological order]]**. Here we need a particular one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5, m ≤ 2 · 10^5 | About (n + m) · log n steps are fine. Work for every pair of courses, 10^10, is not. |
| At least one valid schedule exists | No circle, no error message. In every group of remaining courses, some course is needed by no other. |
| Course 1 first, then course 2, and so on | Exactly one order is the best: two different orders differ in the place of some course. So the output has to match exactly. |
| Time limit 1 s | Fast input and one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The places of the courses are compared, not the list from left to right | The usual trick "take the smallest free course" is not the answer. |
| The rules never contradict each other | I do not need to detect circles. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A rule may be given twice | One of the official tests does this. I count each copy, and I remove each copy. |
| m can be 0 | It is so in an official test. |
| Spaces at the end of the line are fine | The CSES checker compares tokens. |

### Edge cases I will keep in mind

- One course: `1 0`.
- No rules: `5 0`.
- A chain against the numbers: `4 3` / `4 3` / `3 2` / `2 1`.
- The smallest trap: `3 1` / `3 1`.
- The same rule twice: `3 2` / `3 1` / `3 1`.
- Rules that agree with the numbers: `4 2` / `1 2` / `3 4`.

## 4. Think out loud: from first idea to best solution

> "The safe start is to try all valid orders and compare them exactly as the statement says. Then I can use the preference directly: to have course 1 early, do what it needs and nothing else. That gives a correct method that repeats a lot of searching. At the end I look from the other side. At the front it's hard to say which course is good, but at the back it's easy."

### Approach 1: Try all valid orders (too slow)

#### What I say out loud

> "I build orders place by place. At each place I try every course whose prerequisites are done. For a complete order I write down the place of each course, and I compare these lists of places. The best one stays."

#### Intuition

It helps to look at an order in two ways. The list of courses tells who stands at place 1, 2, 3. The list of **places** tells where course 1, 2, 3 stand. The statement compares the second list.

```text
three courses, rule 3 before 1

order      place of 1   place of 2   place of 3
2 3 1          3            1            2
3 1 2          2            3            1       <- smallest place of 1
3 2 1          3            2            1
```

Notice that the best order, `3 1 2`, starts with the largest number.

#### Algorithm

1. Count for each course how many prerequisites are missing.
2. `place(p)`: for every course that is not in the order yet and has no missing prerequisite, put it at place p, lower the counts of the courses behind it, call `place(p + 1)`, and undo both.
3. For a complete order, compare its list of places with the best one: the first course with a different place decides.
4. Print the best order.

#### Why it is correct

- **Only valid orders:** a course is placed only when nothing is missing.
- **All of them:** in any valid order, the course at place p has all its prerequisites before it, so the search can choose it there.
- **The best one:** `better` is the rule of the statement, word for word.

#### Dry run

Example 2. The search finds 45 valid orders with 153 calls. The best one changes three times:

| Found order | Places of 1, 2, 3, 4, 5, 6 | Why it is better |
|---|---|---|
| 4 5 1 6 3 2 | 3, 6, 5, 1, 2, 4 | first complete order |
| 5 1 4 6 3 2 | 2, 6, 5, 3, 1, 4 | course 1 at place 2 instead of 3 |
| 5 1 6 3 4 2 | 2, 6, 4, 5, 1, 3 | the same for 1 and 2, course 3 at place 4 instead of 5 |

It prints `5 1 6 3 4 2`. The first complete order is what you get if you always take the smallest free course. It is not the answer.

#### Java code

```java title="Approach 1: try all valid orders (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static int n;
    static List<List<Integer>> next = new ArrayList<>();
    static int[] missing;                    // prerequisites of the course that are not done yet
    static int[] position;                   // where the course stands in the order being built
    static int[] best;                       // the positions in the best complete order so far

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        int m = Integer.parseInt(st.nextToken());
        next.clear();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        missing = new int[n + 1];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            missing[b]++;
        }

        position = new int[n + 1];           // 0 = not in the order yet
        best = null;
        place(1);

        int[] order = new int[n + 1];
        for (int course = 1; course <= n; course++) order[best[course]] = course;
        StringBuilder out = new StringBuilder();
        for (int p = 1; p <= n; p++) out.append(order[p]).append(' ');
        System.out.println(out);
    }

    /** Tries every possible course at place p, and everything that can follow. */
    static void place(int p) {
        if (p > n) {
            if (best == null || better(position, best)) best = position.clone();
            return;
        }
        for (int course = 1; course <= n; course++) {
            if (position[course] != 0 || missing[course] != 0) continue;
            position[course] = p;
            for (int later : next.get(course)) missing[later]--;
            place(p + 1);
            for (int later : next.get(course)) missing[later]++;      // undo
            position[course] = 0;
        }
    }

    /** Is course 1 earlier in a than in b? If equal, is course 2 earlier? And so on. */
    static boolean better(int[] a, int[] b) {
        for (int course = 1; course <= n; course++) {
            if (a[course] != b[course]) return a[course] < b[course];
        }
        return false;
    }
}
```

#### Time complexity

**Up to n! orders**, when there are no rules. Each one is built through n places, and each place looks at n courses. I counted the calls without rules: 109,601 for n = 8 and 9,864,101 for n = 10. The next course multiplies this by 11.

#### Space complexity

**O(n + m)** for the lists and arrays, and n nested calls.

#### The bridge to the next approach

> "The search doesn't use the preference until an order is complete. But the preference says a lot. Course 1 needs certain courses before it, directly or through others. No order can avoid them, and nothing else has to come before 1. So the beginning of the best order is known: all that 1 needs, then 1. I can then think about course 2 in the same way."

### Approach 2: Give each course what it needs (correct, but quadratic)

#### What I say out loud

> "I go through the courses 1, 2, 3. For each one I collect all unfinished courses that it needs, directly or through others. These must come now. In which order? By the same preference: the smallest number among them gets what it needs first. So the method calls itself for each of them in increasing order. Then I write the course."

#### Intuition

Say your most important wish is to finish course 1 soon. Then you do what course 1 needs, and nothing else. While you do that, you still have wishes: among the necessary courses, the smallest one should be done as early as possible.

```text
Example 2

finish(1): needs {5}         -> 5, then 1
finish(2): needs {3, 4, 6}   -> the smallest of them first:
    finish(3): needs {6}     -> 6, then 3
    finish(4): needs {}      -> 4
    6 is done already
                             -> then 2

result: 5 1 | 6 3 4 2
```

Notice that all three necessary courses are collected first, and then sorted. It is not enough to look only at the direct prerequisites, as the section on mistakes shows.

#### Algorithm

1. For every course, keep the list of its direct prerequisites.
2. `finish(c)`: if c is done, return. Collect all unfinished courses that c needs, with a breadth-first search along the rules backwards. Call `finish` for each of them in increasing order. Then write c and mark it as done.
3. Call `finish(1)`, `finish(2)`, …, `finish(n)`.

#### Why it is correct

- **Course 1:** let S be the set of courses that it needs. In every valid order all of S stands before course 1, so its place is at least |S| + 1. The method reaches exactly that. Every other order with this place has S before course 1 and nothing else.
- **Inside S and after course 1:** the two parts now have fixed ranges of places, so they do not influence each other. In each part we want the smallest remaining course as early as possible, then the next one. That is the same task again, with fewer courses. `finish` in increasing order does this for S, and the loop in `main` does it for the rest.

#### Dry run

Example 2.

| Call | Unfinished courses that it needs | Written | Order so far |
|---|---|---|---|
| finish(1) | 5 | | |
| finish(5) | none | 5, back in finish(1): 1 | 5 1 |
| finish(2) | 3, 4, 6 | | 5 1 |
| finish(3) | 6 | | 5 1 |
| finish(6) | none | 6, back in finish(3): 3 | 5 1 6 3 |
| finish(4) | none | 4 | 5 1 6 3 4 |
| finish(6) | already done | back in finish(2): 2 | 5 1 6 3 4 2 |
| finish(3) to finish(6), from `main` | already done | | 5 1 6 3 4 2 |

#### Java code

```java title="Approach 2: give each course what it needs (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static List<List<Integer>> before = new ArrayList<>();   // the direct prerequisites of a course
    static boolean[] done;
    static StringBuilder out;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        before.clear();
        for (int i = 0; i <= n; i++) before.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            before.get(b).add(a);
        }

        done = new boolean[n + 1];
        out = new StringBuilder();
        for (int course = 1; course <= n; course++) finish(course);
        System.out.println(out);
    }

    /** Completes the course as early as possible: first all that it needs, the smallest first. */
    static void finish(int course) {
        if (done[course]) return;
        for (int needed : unfinishedBefore(course)) finish(needed);
        done[course] = true;
        out.append(course).append(' ');
    }

    /** All unfinished courses that the course needs, directly or through others, sorted. */
    static TreeSet<Integer> unfinishedBefore(int course) {
        TreeSet<Integer> found = new TreeSet<>();
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        queue.add(course);
        while (!queue.isEmpty()) {
            for (int p : before.get(queue.remove())) {
                if (!done[p] && found.add(p)) queue.add(p);
            }
        }
        return found;
    }
}
```

#### Time complexity

**O(n · (n + m) · log n) in the worst case.** Each course is finished once, and its search can visit up to n courses and m rules. The `TreeSet` adds the factor log n. On a chain n, n − 1, …, 1 the search from course 1 finds all others, the next one finds one less, and so on. I counted 499,500 looks at rules for n = 1,000 and 1,999,000 for n = 2,000: twice the length, four times the work. For n = 10^5 that would be about 5 · 10^9.

#### Space complexity

**O(n²) in the worst case.** On a chain, up to n calls are nested, and each keeps its own set of up to n courses. That is one more reason why this is only for small inputs.

#### The bridge to the next approach

> "The searching is repeated because I start at the front. To know what comes first I must look at everything behind it. What about the back? In Example 2 I knew the last course immediately. The last course must be one that nobody needs. Here that's 1 or 2. Course 1 should be early, so I'd never put it last if I can avoid it. So 2 goes last. For the last place I want the *least important* candidate, and that's the largest number. I can decide that without looking at anything else. Then I remove the course and ask the same question for the place before it."

### Approach 3: Fill the places from the back, largest number first (recommended)

#### What I say out loud

> "I fill the order from the last place to the first. A course can take the last free place if no remaining course needs it. Among those, I take the one with the largest number, because it's the one whose place matters least. Then its prerequisites are needed by one course less. When nobody needs a course any more, it becomes a candidate. A heap that returns the largest candidate does the choosing. Every course goes in and out once, so it's O((n + m) log n) at most, more precisely O(m + n log n)."

#### Intuition

Imagine a queue in front of a door. Nobody wants to be last, and course 1 has the first right to complain, then course 2, and so on. You must send somebody to the end. You can only send a course that nobody else is waiting for. Among those, you send the one with the least right to complain: the largest number.

Everybody who stays moves a step forward, or keeps their place. So this decision never hurts a more important course.

```text
Example 2, places filled from the back

place    1  2  3  4  5  6    can be last      choice
         .  .  .  .  .  2    1, 2             2
         .  .  .  .  4  2    1, 3, 4          4
         .  .  .  3  4  2    1, 3             3
         .  .  6  3  4  2    1, 6             6
         .  1  6  3  4  2    1                1
         5  1  6  3  4  2    5                5
```

Notice course 1. It could have been last from the very beginning, and it is a candidate in each of the first five rows. It is only chosen when nobody else is left. That is how it gets to place 2.

A structure that always returns the largest element of a changing collection is a **[[a7-priority-queues|heap]]**. In Java it is a `PriorityQueue` with reversed order.

#### Algorithm

1. For every course, keep the list of its direct prerequisites. `dependents[c]` is the number of rules that start with c.
2. Put all courses with `dependents` 0 into a heap that returns the largest number.
3. For the places n, n − 1, …, 1: take the largest course out of the heap and write it at this place. Lower `dependents` of each of its prerequisites. If one becomes 0, put it into the heap.
4. Print the places from 1 to n.

#### Why it is correct

- **The order is valid.** A course enters the heap only when all courses that need it have been placed, and those stand further back.
- **The heap is never empty too early.** Among the courses that are not placed, one is needed by no other. Otherwise you could always go from a course to another one that needs it, and in a finite set this leads to a circle.
- **The largest candidate belongs at the last place.** This is the main point. Let z be the largest course that nobody needs. Suppose the best order ends with a different course y.
  - Nobody needs y either, because nothing stands behind it. So y is a candidate, and y < z.
  - Take z out of the order and put it at the end. This is still valid: nobody needs z, and all that z needs is still before it.
  - All courses that stood behind z, and y is one of them, move one place forward. All others keep their place. Only z itself gets a later place.
  - So the smallest course whose place has changed is at most y, and it is smaller than z. It is earlier now. By the rule of the statement the new order is better. That contradicts that the old one was the best.
- **The rest follows in the same way.** With z fixed at the last place, the other courses have to be arranged in the places before it, with the same preference and the rules among them. That is the same problem with one course less.

Changing a supposed best answer into a better one by moving one element is called an **exchange argument**. It is the usual way to prove that a greedy choice is right.

**The 20-second version to say to the interviewer:**

> "Look at the last place. Only a course that nobody needs can stand there. Suppose the best order put y there, but a larger candidate z exists. Move z to the end. Everybody behind z moves forward, also y, and only z gets worse. Since y is smaller than z, that's a better order, which is a contradiction. So the largest candidate goes last, and I repeat this for the other places."

#### Dry run

Example 2. At the start `dependents` is 1: 0, 2: 0, 3: 1, 4: 1, 5: 1, 6: 1.

| Place | In the heap | Taken | Its prerequisites | New in the heap |
|---|---|---|---|---|
| 6 | 1, 2 | 2 | 4 and 3, both now needed by nobody | 3, 4 |
| 5 | 1, 3, 4 | 4 | none | |
| 4 | 1, 3 | 3 | 6, now needed by nobody | 6 |
| 3 | 1, 6 | 6 | none | |
| 2 | 1 | 1 | 5, now needed by nobody | 5 |
| 1 | 5 | 5 | none | |

It prints `5 1 6 3 4 2`.

#### Java code

```java title="Approach 3: from the back with a max-heap (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> before = new ArrayList<>();   // the direct prerequisites of a course
        for (int i = 0; i <= n; i++) before.add(new ArrayList<>());
        int[] dependents = new int[n + 1];       // rules "this course before ..." that still count
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            before.get(b).add(a);
            dependents[a]++;
        }

        // Courses that may be the last one of those not placed yet. The largest comes out first.
        PriorityQueue<Integer> canBeLast = new PriorityQueue<>(Collections.reverseOrder());
        for (int course = 1; course <= n; course++) if (dependents[course] == 0) canBeLast.add(course);
        int[] order = new int[n];
        for (int place = n - 1; place >= 0; place--) {
            int course = canBeLast.remove();
            order[place] = course;
            for (int p : before.get(course)) if (--dependents[p] == 0) canBeLast.add(p);
        }

        StringBuilder out = new StringBuilder();
        for (int course : order) out.append(course).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(m + n log n).** Every course enters the heap once and leaves it once, and each time costs O(log n). Every rule is looked at once, when its second course is placed. For n = 10^5, log n is about 17. That is 2 · 10^5 heap operations of up to 17 steps, plus 2 · 10^5 rules: a few million steps. At a rough 10^8 steps per second this is far below one second.

#### Space complexity

**O(n + m)** for the lists of prerequisites. The heap, the counts and the order take up to n each.

## 5. Comparison table

n = courses, m = rules. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All valid orders | up to n! orders | O(n! · n²) without rules, a rough upper bound | O(n + m) |
| 2. Give each course what it needs | depends on the length of the chains | O(n · (n + m) · log n) | O(n² + m) |
| 3. From the back with a max-heap | O(m + n log n) | O(m + n log n) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All valid orders | Copies the statement; no idea needed | Only up to about 9 courses | As a reference for tests |
| 2. Give each course what it needs | Uses the preference directly; easy to explain to a person | Quadratic on chains, and deep recursion | To answer "what must I do now for course 1?" |
| 3. From the back with a max-heap | Short and fast | Needs a proof, because it looks backwards | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, together with the exchange argument. Without the argument, the interviewer cannot know whether you understand it or remember it.

**Is it optimal?** Almost. Every rule has to be read in the worst case, so Ω(n + m) is a lower bound. The heap adds a factor of log n for the courses. For these limits it makes no difference.

**When another one is better in practice:** if you only need the first few courses of the schedule, for example the way to course 1, one search as in Approach 2 is enough. Approach 3 has to fill all places before it knows the first one.

**Where to stop:** after the proof, the code, and the test with `3 1`. Say that the numbers are at most n and that a cleverer structure than a heap might be possible, and leave it there.

## 7. Interview script: code it and test it

### What I say while coding

> "For each course I store its prerequisites, not its followers. I walk the rules backwards, because I place the later course first."

> "`dependents[a]` goes up for the rule a b. It counts how many courses still wait for a."

> "Java's `PriorityQueue` returns the smallest element. I pass `Collections.reverseOrder()` to get the largest."

> "I write at index n − 1 first and go down. So I don't need to reverse anything at the end."

> "I don't check whether the heap is empty. The statement guarantees a valid order. In real code I would add the check and report the circle."

### Testing out loud

**Example 1 (normal case):** rules 2 1 and 2 3. The heap starts with 1, 3, 4. Place 4 gets 4, place 3 gets 3, place 2 gets 1. Now nobody needs 2, and it gets place 1. Prints `2 1 3 4`. Correct.

**One course:** `1 0`. The heap has 1. Prints `1`. Correct.

**No rules:** `5 0`. All five are in the heap, and they come out as 5, 4, 3, 2, 1 for the places 5 to 1. Prints `1 2 3 4 5`. Correct.

**A chain against the numbers:** `4 3` / `4 3` / `3 2` / `2 1`. Only 1 is a candidate at first, then 2, then 3, then 4. Prints `4 3 2 1`. Correct, it is the only valid order.

**The smallest trap:** `3 1` / `3 1`. The candidates are 1 and 2. Place 3 gets 2, place 2 gets 1, place 1 gets 3. Prints `3 1 2`. Correct.

**The same rule twice:** `3 2` / `3 1` / `3 1`. `dependents[3]` is 2. When 1 is placed, both copies are removed, and 3 becomes a candidate once, when the count reaches 0. Prints `3 1 2`. Correct.

**Rules that agree with the numbers:** `4 2` / `1 2` / `3 4`. The candidates are 2 and 4. Place 4 gets 4, then 3 joins and gets place 3, then 2, then 1. Prints `1 2 3 4`. Correct.

**Official tests:** Approaches 2 and 3 pass the two CSES tests stored with this site. Both have 10 courses. I did not run Approach 1 on them: the first one has no rules, and that means 3,628,800 orders. My own largest tests for Approach 3 are chains of 10^5 courses and a graph with 199,998 rules.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The preference, with the three-course example |
| Naive ideas | 5 min | All orders; "do what course 1 needs" |
| The step to the back | 7 min | Who can be last, and who should be |
| The proof | 5 min | Move z to the end |
| Code | 9 min | Lists, counts, heap, loop from n down |
| Trace | 4 min | Example 2 and `3 1` |
| Challenges and follow-ups | 11 min | Smallest first, different preferences |

**Where the time should go:** into the difference between the two orders of preference, and into the proof. The code has 25 lines.

**If you get stuck:**

1. List all valid orders for three courses and one rule. Compare them by hand.
2. Give Approach 2. It follows directly from the statement and is correct.
3. Ask the question from the other end: "What do I know about the last place?" This trick helps in many ordering problems.

## 9. Interviewer challenges

### About the idea

#### Why not take the smallest free course first? That needs only a min-heap.

**What they are testing:** the main trap of the problem.

**How to reason:** find out which quantity that method makes smallest, and compare it with the statement.

**What I say:** "That gives the alphabetically smallest list. It makes the number at place 1 as small as possible, then the number at place 2. We want something else: the place of course 1 as small as possible. With the rule 3 before 1, it gives 2 3 1. Course 2 was free, so it went first, and course 1 had to wait. The right answer is 3 1 2. For Example 2 it gives 4 5 1 6 3 2, where course 1 is third instead of second."

**Nuance:** the example of the statement does not show the difference. Both methods print `2 1 3 4` there. The lesson on [[a8-topological-sorting|topological sorting]] mentions the same pair of goals.

#### Is the largest number at the back not the same as the smallest number at the front?

**What they are testing:** whether you see that the two greedy rules are not mirror images.

**How to reason:** look at what a decision does to the others. At the front, choosing a course early can push a more important one back. At the back, it can't.

**What I say:** "No. If I choose at the front, a free but unimportant course can take a place that an important course needs for its prerequisites. The rule looks only at who is free now. At the back, sending a course to the end moves everybody else forward or leaves them where they are. So the decision hurts only the course that I send, and I choose the least important one."

**Nuance:** without rules, or if all rules go from smaller to larger numbers, both give 1 2 3 … n. Tests of this kind don't find the bug.

#### In your proof, why is the new order valid?

**What they are testing:** whether the proof is understood.

**How to reason:** moving z to the end can only break rules in which z must come before somebody.

**What I say:** "Because nobody needs z. There is no rule that starts with z among the remaining courses. The rules that end with z are fine: whatever z needs was before it and still is. And the other courses keep their order among each other."

**Nuance:** this is why z has to be a candidate, and not only a large number.

### About the details

#### What would your code do if the rules had a circle?

**What they are testing:** whether you know what you rely on.

**How to reason:** courses on a circle always have somebody who needs them. They never enter the heap.

**What I say:** "The heap would run empty before all places are filled, and `remove()` would throw a `NoSuchElementException`. The statement excludes that. If it could happen, I'd test for an empty heap in the loop and report that no schedule exists."

**Nuance:** the courses left at that moment are those on a circle and all that these courses need, directly or not. They are not all on a circle themselves.

## 10. Follow-up questions the interviewer might ask

**"Now I want the alphabetically smallest list."**
Go from front to back with a min-heap over the courses without missing prerequisites. The proof is direct: at each place, the smallest possible number is best, and it never makes the rest impossible. O(m + n log n) time, O(n + m) space.

**"Any valid order is fine."**
Use a plain queue instead of a heap: O(n + m) time. That is [[nc-course-schedule-ii|Course Schedule II on LeetCode]] and [[cses-course-schedule|Course Schedule]]. Those have the same or almost the same name, but no preference.

**"Every course has an importance, and the numbers are only names."**
Sort the courses by importance, or let the heap compare the importance. The proof only uses that the preference is a fixed ranking of the courses. O(m + n log n) time.

**"I only care about course 1. What is its earliest place?"**
Count the courses that it needs, directly or through others, with one search backwards from course 1, and add 1. O(n + m) time. Doing this for every course is a much harder problem, see [[cses-reachable-nodes|Reachable Nodes]].

**"Two courses can be taken at the same time."**
Then the question is different: each course takes one semester, and the earliest semester of a course is the length of the longest chain that ends in it. With no limit per semester, one pass in topological order computes it in O(n + m). With a limit per semester, choosing the right courses is the hard part. If the limit is part of the input, minimizing the number of semesters is NP-hard.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

> [!MISTAKE] The smallest free course first
> It passes the example of the statement. For `3 1` / `3 1` it prints `2 3 1` instead of `3 1 2`, and for Example 2 it prints `4 5 1 6 3 2` instead of `5 1 6 3 4 2` (both verified).

- **In Approach 2, sorting only the direct prerequisites.** Take `4 3` / `3 1` / `4 1` / `2 4`. Course 1 needs 3 and 4, and 4 needs 2. If you go to 3 first because it is smaller than 4, you print `3 2 4 1`. The right answer is `2 3 4 1`, because course 2 can be at place 1 (verified). Example 2 does not show this mistake.
- **Taking the smallest candidate while filling from the back.** Example 2 then prints `6 5 4 3 2 1` (verified). That is the worst order for course 1.

### Implementation mistakes

- **A plain queue instead of the heap.** The order is valid but not the best: Example 2 prints `6 3 4 5 2 1` (verified).
- **Forgetting that the places are filled backwards.** Writing the courses from the front gives `2 4 3 6 1 5` for Example 2, with every rule broken (verified).
- **Counting the wrong side of the rule.** For the way from the back you need the number of rules that *start* with the course.
- **Entering a course into the heap each time its count goes down.** It must enter only when the count becomes 0, or it is placed too early.
- **`Scanner` for up to 400,000 numbers.** The input alone can take a large part of the second.

## 12. Pattern recognition

**The pattern:** a topological order with a preference. If the preference is "certain elements as early as possible", decide the last place first, and give it to the candidate that matters least.

**Signals in the problem statement:**

- Rules of the form "a before b", and a guarantee that they do not contradict each other.
- "As soon as possible", first for element 1, then for element 2.
- The first place depends on everything, but the last place can be decided locally.
- Exactly one right output, although many valid orders exist.

**Related problems in this list:**

- [[cses-course-schedule|Course Schedule]]: any valid order, or the news that there is none.
- [[nc-course-schedule-ii|Course Schedule II (LeetCode)]]: the same task with a different input format.
- [[nc-alien-dictionary|Alien Dictionary]]: the rules must first be found in the data.
- [[cses-tasks-and-deadlines|Tasks and Deadlines]]: another greedy order with an exchange argument.
- [[nc-task-scheduler|Task Scheduler]]: a heap decides what comes next.

**Takeaway:** if you cannot say who should be first, ask who can be last.

## 13. 60-second revision card

**Key insight:** the last place goes to the largest course that no remaining course needs. Sending it there moves nobody else back.

**Invariant:** before each step, the places behind are filled as in the best order, and the heap contains exactly the courses that no unplaced course needs.

**Complexity:** O(m + n log n) time, O(n + m) space.

**Code skeleton:**

```java title="Course Schedule II with a max-heap from the back"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> before = new ArrayList<>();
        for (int i = 0; i <= n; i++) before.add(new ArrayList<>());
        int[] dependents = new int[n + 1];
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            before.get(b).add(a);
            dependents[a]++;
        }
        PriorityQueue<Integer> canBeLast = new PriorityQueue<>(Collections.reverseOrder());
        for (int course = 1; course <= n; course++) if (dependents[course] == 0) canBeLast.add(course);
        int[] order = new int[n];
        for (int place = n - 1; place >= 0; place--) {
            int course = canBeLast.remove();
            order[place] = course;
            for (int p : before.get(course)) if (--dependents[p] == 0) canBeLast.add(p);
        }
        StringBuilder out = new StringBuilder();
        for (int course : order) out.append(course).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Not the alphabetically smallest order: test with `3 1` / `3 1`.
- Count the rules that start with a course, and store the prerequisites.
- Largest number first, places from n down to 1.
- Do not write from the front.

**What to say in one breath:** "The statement compares places, not lists, so the smallest free course first is wrong. I fill the places from the back. Only a course that nobody needs can be last, and among those I take the largest number, because moving it to the end moves everybody else forward or leaves them. A max-heap gives me that course, and every rule is used once. O(m + n log n)."
