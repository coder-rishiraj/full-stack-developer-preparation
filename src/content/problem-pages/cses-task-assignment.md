---
problemId: cses-task-assignment
title: Task Assignment
source: cses
sourceUrl: https://cses.fi/problemset/task/2129
difficulty: hard
patterns: [advanced, assignment-problem, min-cost-flow, hungarian-algorithm]
relatedLessons: [a8-bipartite, a8-max-flow, a11-bitmask-dp, a8-bellman-ford, a13-bitmasking, a2-matrix]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

A company has n employees and n tasks. You get a table of costs: the number in row e and column t is what it costs if employee e does task t.

Give every employee exactly one task, so that every task is done. The total cost must be as small as possible. Print this total, and then one line for each employee with the number of the employee and the number of the task. The lines may come in any order, and if several assignments are cheapest, any of them is accepted.

**Example 1** (the CSES example)

- Input: `4`, then the rows `17 8 16 9`, `7 15 12 19`, `6 9 10 11`, `14 7 13 10`
- Output: `33`, then `1 4`, `2 1`, `3 3`, `4 2`
- Why: 9 + 7 + 10 + 7 = 33. Employee 1 does not get the cheapest task of the row, which costs 8. Employee 4 needs it more.

**Example 2** (an extra example)

- Input: `3`, then the rows `2 4 8`, `3 1 2`, `1 6 6`
- Output: `7`, then `1 2`, `2 3`, `3 1`
- Why: 4 + 2 + 1 = 7. If each employee in turn takes the cheapest task that is left, the total is 2 + 1 + 6 = 9.

**What the problem statement guarantees**

- 1 ≤ n ≤ 200.
- Every cost is a whole number from 1 to 1000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem, and its fastest solution is hard to find alone. But you can get quite far with small tables and a pen.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Solve Example 2 by looking at all six assignments.
3. Start with the assignment 2 + 1 + 6 = 9. Can you improve it by swapping the tasks of two employees? What else could you change?
4. Write a solution that is right for n = 10. Then think about n = 20.
5. For n = 200: suppose the first employees already have a cheapest assignment. What changes when one more person arrives?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Add the employees one after the other. The new one may take a task that somebody already has. Then this person needs another task, and so on, until someone takes a free one. What does such a chain cost?

> [!HINT] Hint 2: the kind of tool you need
> For each new employee you need the *cheapest* chain, so this is a shortest path. It can be made fast with a second idea: if you subtract the same number from all costs in a row or a column, the best assignment stays the best.

> [!HINT] Hint 3: almost the whole plan
> Keep one number for each row and each column, such that the cost minus both numbers is never negative, and is 0 for all assigned pairs. For a new employee, reach tasks one at a time: always the one with the smallest rest from a reached row. Change the numbers so that this rest becomes 0. If the task is free, stop, and let everyone on the chain move on by one task.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 7, not 9
- [ ] The printed lines have the employee first, and their costs add up to the printed total
- [ ] n = 1 works
- [ ] A table with 1000 in every square and n = 200 gives 200000
- [ ] I can say why no assignment is cheaper than mine

## 3. Interview script: understand the problem (≈5 min)

**Me:** Each employee gets exactly one task, and there are as many tasks as employees. So an answer is a way to put the tasks in order: a permutation. Is that right?

**Interviewer:** Yes.

**Me:** And the total is the sum of one number from each row, with no column used twice. Let me do Example 2 by hand.

```text
            task 1   task 2   task 3
employee 1     2        4        8
employee 2     3        1        2
employee 3     1        6        6

tasks of 1, 2, 3    total
1, 2, 3             2 + 1 + 6 =  9   everyone takes the cheapest left
1, 3, 2             2 + 2 + 6 = 10
2, 1, 3             4 + 3 + 6 = 13
2, 3, 1             4 + 2 + 1 =  7   the best
3, 1, 2             8 + 3 + 6 = 17
3, 2, 1             8 + 1 + 1 = 10
```

**Me:** Interesting. The first line is what a greedy program finds. From there, swapping two people gives 10, 13 or 10, all worse. But moving *three* people at the same time gives 7.

**Interviewer:** So what do you conclude?

**Me:** That I can't stop when no swap helps. I need a method that finds longer changes too. How large is n?

**Interviewer:** Up to 200.

**Me:** Then trying all orders is impossible. Something like n³ = 8 million steps would be fine. In which order do I print the lines?

**Interviewer:** Any order. The employee comes first on each line.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 200 | n! and 2^n are out of the question. n³ is 8 · 10^6, and n⁴ is 1.6 · 10^9, which is risky. |
| 1 ≤ cost ≤ 1000 | The total is at most 200 · 1000 = 200,000. An `int` is enough. |
| As many tasks as employees | Everyone gets a task, and no task is left. |
| Any cheapest assignment is accepted | I don't need a rule for ties. |
| Time limit 1 s | Fast input for up to 40,001 numbers, and about n³ steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| An answer is a permutation of the tasks | Taking the smallest number of each row is not allowed if a column repeats. |
| The lines may come in any order | I can print them task by task. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Every employee can do every task | There is a cost in every square, so an answer always exists. |
| The total is the only goal | It doesn't matter if one person gets a very expensive task. |

### Edge cases I will keep in mind

- n = 1: one employee, one task.
- All costs are equal: every assignment is right.
- All rows are the same: the total is the same for every assignment.
- One very expensive task that somebody must do.
- Two employees who want the same task.
- The largest table with 1000 everywhere: total 200,000.

## 4. Think out loud: from first idea to best solution

> "Trying all orders works up to about 10. If I remember only *which* tasks are used, and not by whom, I get to about 20. For 200, I need something else. I add the employees one by one. A new employee can start a chain of changes, and I look for the cheapest chain. That's right, and usually fast enough. The search for the chain is a shortest path with negative numbers. With a trick, I can remove the negative numbers, and then n³ steps are enough in every case."

### Approach 1: Try all orders (too slow)

#### What I say out loud

> "I go through the employees. Each one tries every task that is still free. When all have a task, I compare the total with the best one."

#### Intuition

The decisions form a tree with n branches at the top, then n − 1, and so on.

```mermaid title="Example 2: all assignments"
flowchart TD
    S["start"] -->|"1 takes task 1"| A["cost 2"]
    S -->|"1 takes task 2"| B["cost 4"]
    S -->|"1 takes task 3"| C["cost 8"]
    A -->|"2 takes task 2"| D["then 3 takes task 3: 9"]
    A -->|"2 takes task 3"| E["then 3 takes task 2: 10"]
    B -->|"2 takes task 1"| F["then 3 takes task 3: 13"]
    B -->|"2 takes task 3"| G["then 3 takes task 1: 7"]
    C -->|"2 takes task 1"| H["then 3 takes task 2: 17"]
    C -->|"2 takes task 2"| I["then 3 takes task 1: 10"]
```

Notice that the best result is below the branch with cost 4, not below the one with cost 2. The cheapest start doesn't lead to the cheapest end.

#### Algorithm

1. `assign(employee, soFar)`: the employees before this one have tasks with the total `soFar`.
2. If all have a task, compare `soFar` with the best total, and copy the assignment if it is smaller.
3. Otherwise try each free task: mark it, call `assign` for the next employee, and remove the mark.

#### Why it is correct

Each allowed assignment is one way through the tree, and the program walks through all of them. It keeps the cheapest.

#### Dry run

Example 2. There are 16 calls and 6 complete assignments.

| Assignment | Tasks of 1, 2, 3 | Total | What happens |
|---|---|---|---|
| 1 | 1, 2, 3 | 9 | stored |
| 2 | 1, 3, 2 | 10 | not better |
| 3 | 2, 1, 3 | 13 | not better |
| 4 | 2, 3, 1 | 7 | better, stored |
| 5 | 3, 1, 2 | 17 | not better |
| 6 | 3, 2, 1 | 10 | not better |

It prints `7`, then `1 2`, `2 3`, `3 1`.

#### Java code

```java title="Approach 1: try all orders (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[][] cost;                                    // cost[e][t], employees and tasks count from 1
    static boolean[] taken;
    static int[] current, best;                             // the task of each employee
    static int bestCost;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        cost = new int[n + 1][n + 1];
        for (int e = 1; e <= n; e++) for (int t = 1; t <= n; t++) cost[e][t] = read(in);
        taken = new boolean[n + 1];
        current = new int[n + 1];
        bestCost = Integer.MAX_VALUE;
        assign(1, 0);

        StringBuilder out = new StringBuilder().append(bestCost).append('\n');
        for (int e = 1; e <= n; e++) out.append(e).append(' ').append(best[e]).append('\n');
        System.out.print(out);
    }

    /** The employees before `employee` have tasks with the total cost `soFar`. Tries all tasks for the others. */
    static void assign(int employee, int soFar) {
        if (employee == cost.length) {
            if (soFar < bestCost) {
                bestCost = soFar;
                best = current.clone();
            }
            return;
        }
        for (int t = 1; t < cost.length; t++) {
            if (taken[t]) continue;
            taken[t] = true;
            current[employee] = t;
            assign(employee + 1, soFar + cost[employee][t]);
            taken[t] = false;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n! · n).** There are n! complete assignments, and each is copied at most once. I counted 109,601 calls for n = 8, 986,410 for n = 9, and 9,864,101 for n = 10. For n = 200, the number of assignments has 375 digits.

#### Space complexity

**O(n)** besides the table: the marks and two assignments. The recursion is n + 1 calls deep.

#### The bridge to the next approach

> "Look at the first two employees with the tasks 1 and 2. They can do 1, 2 for 3 euros, or 2, 1 for 7 euros. For everybody who comes later, only one thing matters: the tasks 1 and 2 are gone. So the more expensive way can be forgotten at once. I need one number per *set* of tasks, not per order."

### Approach 2: One number for each set of tasks (too slow)

#### What I say out loud

> "For a set with k tasks, I compute the cheapest way in which the first k employees do exactly these tasks. The last of them, employee k, does one task of the set. I try each one, and the rest is a smaller set."

#### Intuition

This is **dynamic programming over sets** (see [[a11-bitmask-dp|the lesson]]). A set is stored as the bits of a number: bit 0 stands for task 1, bit 1 for task 2, and so on. The page [[cses-elevator-rides|Elevator Rides]] explains this from the beginning.

```mermaid title="Example 2: the cheapest cost for each set of tasks"
flowchart LR
    Z["no task: 0"] --> A["{1}: 2"]
    Z ==> B["{2}: 4"]
    Z --> C["{3}: 8"]
    A --> AB["{1,2}: 3"]
    A --> AC["{1,3}: 4"]
    B --> AB
    B ==> BC["{2,3}: 6"]
    C --> AC
    C --> BC
    AB --> F["{1,2,3}: 7"]
    AC --> F
    BC ==> F
```

Notice the thick way. It passes {2,3} with cost 6, although {1,2} costs only 3. The last step decides: employee 3 does task 1 for 1.

#### Algorithm

1. `cheapest[set]` is the cheapest cost if the first employees do exactly the tasks of `set`. The empty set costs 0.
2. Go through the sets in the order of their numbers. The number of bits says who is the last employee e.
3. For each task t in the set: `cheapest[set without t] + cost[e][t]`. Store the smallest sum, and the task t that gave it.
4. At the end, walk back from the full set: read the stored task, remove it, and go on with the employee before.

#### Why it is correct

In every assignment for a set, the last employee does one task t of the set, and the others do the rest. For a fixed t, the others should be as cheap as possible, and this value is known. A set without one of its tasks has a smaller number, so it is finished earlier. All possible t are tried.

#### Dry run

Example 2.

| Set | Last employee | Choices | `cheapest` | Task stored |
|---|---|---|---|---|
| {1} | 1 | 2 | 2 | 1 |
| {2} | 1 | 4 | 4 | 2 |
| {1, 2} | 2 | task 1: 4 + 3, task 2: 2 + 1 | 3 | 2 |
| {3} | 1 | 8 | 8 | 3 |
| {1, 3} | 2 | task 1: 8 + 3, task 3: 2 + 2 | 4 | 3 |
| {2, 3} | 2 | task 2: 8 + 1, task 3: 4 + 2 | 6 | 3 |
| {1, 2, 3} | 3 | task 1: 6 + 1, task 2: 4 + 6, task 3: 3 + 6 | 7 | 1 |

Walking back: employee 3 has task 1, then {2, 3} gives employee 2 task 3, then {2} gives employee 1 task 2. It prints `7`, then `3 1`, `2 3`, `1 2`.

#### Java code

```java title="Approach 2: one number for each set of tasks (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] cost = new int[n][n];
        for (int e = 0; e < n; e++) for (int t = 0; t < n; t++) cost[e][t] = read(in);

        int[] lastTask = fillTable(cost);
        int set = (1 << n) - 1, total = 0;
        StringBuilder out = new StringBuilder();
        for (int e = n - 1; e >= 0; e--) {                  // walk back, from the last employee to the first
            int t = lastTask[set];
            total += cost[e][t];
            out.append(e + 1).append(' ').append(t + 1).append('\n');
            set ^= 1 << t;
        }
        System.out.print(total + "\n" + out);
    }

    /** For each set of tasks: the task of the last employee, if the first employees do this set as cheaply as possible. */
    static int[] fillTable(int[][] cost) {
        int n = cost.length;
        int[] cheapest = new int[1 << n], lastTask = new int[1 << n];
        for (int set = 1; set < 1 << n; set++) {
            int e = Integer.bitCount(set) - 1;              // as many employees as tasks, and e is the last one
            cheapest[set] = Integer.MAX_VALUE;
            for (int t = 0; t < n; t++) {
                if ((set & 1 << t) == 0) continue;
                int sum = cheapest[set ^ 1 << t] + cost[e][t];
                if (sum < cheapest[set]) {
                    cheapest[set] = sum;
                    lastTask[set] = t;
                }
            }
        }
        return lastTask;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n · n).** For each of the 2^n sets, the loop looks at n tasks. For n = 20, that is about 2 · 10^7 steps. For n = 30, it is already 3 · 10^10.

#### Space complexity

**O(2^n)** for two tables. For n = 20 they have about 2 million entries together, which is 8 MB. For n = 30 it would be 8 GB.

#### The bridge to the next approach

> "Sets are too many. So let me build up *one* assignment and keep it cheapest all the time. After two employees in Example 2, the cheapest one is: 1 does task 1, 2 does task 2, together 3. Now employee 3 arrives. The free task 3 costs 6. But employee 3 could also take task 1 for 1, employee 1 moves to task 2, and employee 2 moves to task 3."

```text
employee 3 ----> task 1 ----> task 2 ----> task 3 (free)
            +1          -2 +4        -1 +2

           3 takes 1    1 moves      2 moves       1 + 2 + 1 = 4
```

> "This chain costs 4 more, not 6. So for each new employee, I look for the cheapest chain. In [[cses-school-dance|School Dance]] any chain to a free partner was good. Now the chain has a price."

### Approach 3: The cheapest chain of changes (min-cost flow)

#### What I say out loud

> "I add the employees one by one. `extra[t]` is the smallest extra cost of a chain that ends with somebody taking task t. At first the new employee takes t directly. Then I improve: whoever does t could move on to another task. I repeat this until nothing gets cheaper. Then I take the free task with the smallest extra cost and carry out the chain."

#### Intuition

When a person moves from task t to another task, the cost of the old task is saved, and the cost of the new one is added. So a step of the chain can be negative. That is the reason why I repeat the improvement until nothing changes. This method for shortest paths is called **[[a8-bellman-ford|Bellman–Ford]]**.

In the language of flows, this is a **minimum-cost flow**: units go from a source through the employees and the tasks to a sink, and each new unit takes the cheapest way. "Giving up a task" is a way back with the negative cost. [[cses-parcel-delivery|Parcel Delivery]] shows the same idea in a general network. Here I need no network, because the table contains everything.

#### Algorithm

For each new employee e:

1. Set `extra[t] = cost[e][t]` for each task, and `before[t] = 0`.
2. For each task t that somebody does, and each task `next`: if `extra[t] - cost[mover][t] + cost[mover][next]` is smaller than `extra[next]`, store it, and set `before[next] = t`.
3. Repeat step 2 until a round changes nothing.
4. Take the free task with the smallest `extra`. Follow `before` back to the start, and move each person on the way. The new employee takes the first task of the chain.

#### Why it is correct

**After each employee, the assignment is the cheapest one for the employees so far.** I show this step by step.

Let M be our cheapest assignment for the employees 1 to e − 1, and let O be a cheapest one for 1 to e. Put both on top of each other, and leave out the pairs that are in both. Every employee before e who is still in the picture has one pair in M and one in O. Employee e has only one in O. So the picture consists of separate pieces:

- One piece starts at employee e, goes to the task from O, from there to the person who has it in M, and so on. It ends at a task that is free in M. This is a chain of the kind that we search.
- In all other pieces, the same employees have tasks in M and in O. There O can't be cheaper than M, since otherwise we could improve M with this piece. But M is a cheapest assignment.

So O costs at least as much as M plus the chain, and the cheapest chain is not more expensive than this one. Hence M plus the cheapest chain is as cheap as O.

**The rounds end.** A circle of moves with a negative sum would make M cheaper, and that is impossible. So a cheapest chain visits no task twice, and it has at most e steps. After each round, all chains with one more step are taken into account.

#### Dry run

Example 2.

| Employee | `extra` for tasks 1 to 3 at the start | Improvements | Free task chosen | Total | Tasks 1 to 3 done by |
|---|---|---|---|---|---|
| 1 | 2, 4, 8 | nobody has a task yet | task 1, extra 2 | 2 | 1, –, – |
| 2 | 3, 1, 2 | employee 1 could move, but that is not cheaper | task 2, extra 1 | 3 | 1, 2, – |
| 3 | 1, 6, 6 | task 2: 1 − 2 + 4 = 3, then task 3: 3 − 1 + 2 = 4 | task 3, extra 4 | 7 | 3, 1, 2 |

For employee 3, a second round changes nothing. The chain is read backwards: task 3 gets the employee of task 2, task 2 gets the employee of task 1, task 1 gets employee 3. It prints `7`, then `3 1`, `1 2`, `2 3`.

#### Java code

```java title="Approach 3: the cheapest chain of changes (min-cost flow)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int NONE = 0;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] cost = new int[n + 1][n + 1];
        for (int e = 1; e <= n; e++) for (int t = 1; t <= n; t++) cost[e][t] = read(in);

        int[] employeeOf = new int[n + 1];                  // employeeOf[t] = who does task t, NONE = free
        int total = 0;
        for (int e = 1; e <= n; e++) {
            int[] extra = new int[n + 1];                   // extra[t] = cheapest chain of changes that ends at task t
            int[] before = new int[n + 1];                  // before[t] = the task that its last mover gives up
            for (int t = 1; t <= n; t++) extra[t] = cost[e][t];    // the new employee takes t directly
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int t = 1; t <= n; t++) {
                    int mover = employeeOf[t];
                    if (mover == NONE) continue;
                    for (int next = 1; next <= n; next++) { // whoever does t moves on to `next`
                        int sum = extra[t] - cost[mover][t] + cost[mover][next];
                        if (sum < extra[next]) {
                            extra[next] = sum;
                            before[next] = t;
                            changed = true;
                        }
                    }
                }
            }
            int task = NONE;                                // the free task with the cheapest chain
            for (int t = 1; t <= n; t++) {
                if (employeeOf[t] == NONE && (task == NONE || extra[t] < extra[task])) task = t;
            }
            total += extra[task];
            while (before[task] != NONE) {                  // carry out the changes, from the end of the chain
                employeeOf[task] = employeeOf[before[task]];
                task = before[task];
            }
            employeeOf[task] = e;
        }

        StringBuilder out = new StringBuilder().append(total).append('\n');
        for (int t = 1; t <= n; t++) out.append(employeeOf[t]).append(' ').append(t).append('\n');
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n⁴)** in the worst case. For employee e, one round looks at the e − 1 assigned tasks and n next tasks each. There can be up to e rounds. Together that is about n⁴/3 steps, 5.3 · 10^8 for n = 200.

I counted the inner steps for n = 200. A table with random costs from 1 to 1000 needs 32,994,800, with at most 15 rounds for one employee. A table built like stairs, in which everybody has to move each time, needs 529,340,000 steps, with up to 199 rounds. At a rough 10^8 simple steps per second, this second table is a danger for the limit of one second.

#### Space complexity

**O(n)** besides the table: `employeeOf`, `extra` and `before`.

#### The bridge to the next approach

> "Why do I need so many rounds? Because of the negative steps. If all steps were 0 or more, I could work like [[a8-dijkstra|Dijkstra's algorithm]]: always take the task with the smallest extra cost. It is final at once, and I look at each task only once. That would be n² per employee, not n³."

> "So can I change the costs so that nothing is negative, without changing which assignment is best? If I subtract 5 from a whole row, every assignment becomes cheaper by exactly 5, because each one uses this row once. The same holds for columns. So I may subtract any number from any row and column."

### Approach 4: Labels for rows and columns, the Hungarian algorithm (recommended)

#### What I say out loud

> "I keep a label for each row and each column. The *rest* of a square is its cost minus the two labels. I make sure that no rest is negative, and that each assigned pair has the rest 0. Then the assignment is the cheapest, because no other one can have a smaller sum of rests. For a new employee, I search a chain of zeros. If I'm stuck, I change the labels a little, so that one more zero appears."

#### Intuition

**Why zeros prove everything.** Here is Example 2 with the labels that the program finds in the end.

```text
costs                         labels: rows 5, 2, 4   columns -3, -1, 0

     t1  t2  t3                    t1       t2       t3
1     2   4   8               1    0       [0]       3
2     3   1   2               2    4        0       [0]
3     1   6   6               3   [0]       3        2

rest of row 3, task 2:  6 - 4 - (-1) = 3
```

Every assignment uses each row and each column once. So its cost is the sum of all labels plus its rests. The labels add up to 5 + 2 + 4 − 3 − 1 + 0 = 7. No rest is negative, so *no* assignment can cost less than 7. The assignment in brackets has only zeros, so it costs exactly 7.

Notice that this is a proof that anybody can check, without knowing how the labels were found.

**How to get one more zero.** Suppose that I follow zeros from the new employee, as in [[cses-school-dance|School Dance]], and get stuck. Call the rows and columns that I have seen *reached*. Look at all squares in reached rows and columns that are not reached. Their smallest rest is `step`. Now add `step` to the labels of the reached rows, and subtract it from the labels of the reached columns.

| Square | Rest changes by | Why it is safe |
|---|---|---|
| reached row, reached column | − step + step = 0 | the zeros I came along stay |
| reached row, other column | − step | `step` was the smallest one, so nothing gets negative, and a new 0 appears |
| other row, reached column | + step | gets larger |
| other row, other column | 0 | not touched |

Notice where the assigned pairs are: I reach a row through its task. So both are reached, or neither is. In both cases, the rest stays 0.

With the new zero, I reach one more column. If its task is free, I'm done. Otherwise, I also reach the employee who does it, and go on. This method is known as the **Hungarian algorithm**.

#### Algorithm

All labels start with 0. For each new employee e:

1. Put e on a helper task with the number 0, and reach this task. All `gap` values are infinite.
2. Let `worker` be the employee of the task reached last. For each task t that is not reached: compute the rest of (`worker`, t). If it is smaller than `gap[t]`, store it, and set `before[t]` to the task of `worker`.
3. Let `next` be the task with the smallest `gap`, and `step` this gap.
4. For each reached task: add `step` to the label of its employee, and subtract it from the label of the task. For the other tasks, subtract `step` from `gap`.
5. Reach `next`. If somebody does this task, go to step 2.
6. Otherwise follow `before` back to task 0, and move each person on the way to the next task.

`gap[t]` is the smallest rest in column t over all reached rows. Because I keep it, I don't have to read all reached rows again.

#### Why it is correct

**Invariant 1: no rest is negative.** At the start, all labels are 0, and the costs are positive. The table above shows that a change of the labels keeps this true.

**Invariant 2: assigned pairs have the rest 0.** A change of the labels keeps their rest. And the chain that is carried out uses only zeros: when `next` is reached, its gap has become 0, and it was the rest between `next` and the employee of `before[next]`. Later changes keep it at 0, since both are reached by then.

**It ends.** Each pass reaches one more task. After at most e passes, a free task is reached, because only e − 1 tasks are taken.

**The result is the cheapest.** At the end, all pairs have the rest 0. So the cost is the sum of all labels, and no assignment can be below this sum.

**The 20-second version to say to the interviewer:**

> "Subtracting a number from a whole row or column changes all assignments by the same amount. I keep labels so that no square is negative, and my assigned squares are zero. So my assignment is the cheapest possible one. For each new employee, I look for a chain of zeros to a free task. When I'm stuck, I change the labels by the smallest rest, and that gives a new zero. Each employee costs n squared steps."

#### Dry run

Example 2. The employees 1 and 2 are quick: each reaches a free task at once.

| Employee | `gap` for tasks 1 to 3 | `next` | `step` | Row labels | Column labels | Result |
|---|---|---|---|---|---|---|
| 1 | 2, 4, 8 | task 1 | 2 | 2, 0, 0 | 0, 0, 0 | free: 1 does task 1 |
| 2 | 3, 1, 2 | task 2 | 1 | 2, 1, 0 | 0, 0, 0 | free: 2 does task 2 |

For employee 3, three passes are needed. "R" marks what is reached at the time of the change.

```text
pass 1, from employee 3   pass 2, from employee 1   pass 3, from employee 2
gap 1 6 6, step 1         gap 0 2 5, step 2         gap 0 0 1, step 1

     t1  t2  t3                t1R t2  t3                t1R t2R t3
1     0   2   6           1R    0   0   4           1R    0   0   3
2     2   0   1           2     4   0   1           2R    4   0   0
3R    0   5   5           3R    0   3   3           3R    0   3   2
      ^ taken by 1                  ^ taken by 2                  ^ free
```

The tables show the rests *after* the change of the labels. Notice how each pass makes one new zero (marked with ^), and how the zeros of the assigned pairs stay.

| Pass | `worker` | Labels changed | Row labels | Column labels | `next` |
|---|---|---|---|---|---|
| 1 | 3 | row 3: + 1 | 2, 1, 1 | 0, 0, 0 | task 1, done by employee 1 |
| 2 | 1 | rows 3 and 1: + 2, column 1: − 2 | 4, 1, 3 | −2, 0, 0 | task 2, done by employee 2 |
| 3 | 2 | rows 3, 1 and 2: + 1, columns 1 and 2: − 1 | 5, 2, 4 | −3, −1, 0 | task 3, free |

The chain back is task 3, task 2, task 1. So employee 2 moves to task 3, employee 1 to task 2, and employee 3 takes task 1. It prints `7`, then `3 1`, `1 2`, `2 3`. The steps 1 + 2 + 1 add up to 4: the same extra cost as in Approach 3.

#### Java code

```java title="Approach 4: labels for rows and columns, the Hungarian algorithm (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] cost = new int[n + 1][n + 1];
        for (int e = 1; e <= n; e++) for (int t = 1; t <= n; t++) cost[e][t] = read(in);

        int[] row = new int[n + 1], column = new int[n + 1];    // labels: row[e] + column[t] <= cost[e][t]
        int[] employeeOf = new int[n + 1];                  // employeeOf[t] = who does task t, 0 = free
        for (int e = 1; e <= n; e++) {
            int[] gap = new int[n + 1];                     // gap[t] = smallest rest between a reached row and task t
            int[] before = new int[n + 1];                  // before[t] = the task whose employee gave this gap
            boolean[] reached = new boolean[n + 1];
            Arrays.fill(gap, Integer.MAX_VALUE);
            employeeOf[0] = e;                              // task 0 is a helper: the new employee waits there
            int task = 0;
            do {
                reached[task] = true;
                int worker = employeeOf[task], next = 0;
                for (int t = 1; t <= n; t++) {
                    if (reached[t]) continue;
                    int rest = cost[worker][t] - row[worker] - column[t];
                    if (rest < gap[t]) {
                        gap[t] = rest;
                        before[t] = task;
                    }
                    if (next == 0 || gap[t] < gap[next]) next = t;
                }
                int step = gap[next];                       // change the labels until `next` has a rest of 0
                for (int t = 0; t <= n; t++) {
                    if (reached[t]) {
                        row[employeeOf[t]] += step;
                        column[t] -= step;
                    } else {
                        gap[t] -= step;
                    }
                }
                task = next;
            } while (employeeOf[task] != 0);
            while (task != 0) {                             // everybody on the chain moves on by one task
                employeeOf[task] = employeeOf[before[task]];
                task = before[task];
            }
        }

        int total = 0;
        StringBuilder out = new StringBuilder();
        for (int t = 1; t <= n; t++) {
            total += cost[employeeOf[t]][t];
            out.append(employeeOf[t]).append(' ').append(t).append('\n');
        }
        System.out.print(total + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n³)** in the worst case. For employee e there are at most e passes, and each pass has two loops over the tasks. That makes at most n(n + 1)/2 passes, 20,100 for n = 200, with about 2n steps each: about 8 · 10^6 steps. At a rough 10^8 simple steps per second, that is a small part of the limit.

I counted the passes for n = 200: 2,216 for random costs from 1 to 1000, 19,802 for random costs from 1 to 10, and exactly 20,100 for the stairs that were bad for Approach 3.

#### Space complexity

**O(n)** besides the table: six arrays with n + 1 places. There is no recursion.

## 5. Comparison table

n = number of employees and of tasks. No approach depends on chance. "Besides the table" means that the input with its n² numbers is not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all orders | O(n! · n) | O(n! · n) | O(n) besides the table |
| 2. One number for each set | O(2^n · n) | O(2^n · n) | O(2^n) |
| 3. Cheapest chain of changes | few rounds on random costs | O(n⁴) | O(n) besides the table |
| 4. Labels (Hungarian) | far below the bound on random costs from 1 to 1000 | O(n³) | O(n) besides the table |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all orders | The definition as a program | Hopeless from about n = 12 | As a reference for tests |
| 2. One number for each set | Short; also works with extra rules that depend on the set | Time and memory double with each task | For n up to about 20 |
| 3. Cheapest chain of changes | Easy to derive; the idea works for all min-cost flows | Can be slow for special tables | If you can't recall the labels, and n is up to about 200 |
| 4. Labels (Hungarian) | Fast in every case; the labels prove the answer | Hard to invent in an interview | If you know it, always |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you can explain the labels. The main loop has about 35 lines, and it is safe for every input.

**An honest remark:** few people derive it from nothing in 45 minutes. An interviewer who asks this question usually wants to see the way there: sets for small n, then the chain of changes. Approach 3 with a clear proof is a good result. It passed all my tests with n = 200. But the table built like stairs costs it 5.3 · 10^8 steps, and that can be too slow for one second. If you have it running and time is left, explain how labels would remove the negative steps.

**Is it optimal?** Any correct program must read essentially all n² costs in the worst case, so Ω(n²) is a lower bound. O(n³) is the standard result for this method. There are faster methods for special cases, such as small whole numbers as costs, but they are not interview material.

**When another one is better in practice:** for n ≤ 20 and extra rules ("employee 3 may only work if task 5 is done by 1 or 2"), the table over sets is more flexible. If many pairs are forbidden, store only the allowed ones and use a min-cost flow.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "I count employees and tasks from 1. So 0 is free for two uses: 'nobody does this task', and a helper task on which the new employee waits."

> "With the helper task, the first pass looks like all the others: take the employee of the task reached last, and look at that row."

> "`gap` keeps the smallest rest per column. I find the smallest gap in the same loop. That's what makes a pass linear."

> "Then the labels. Reached tasks: their employee gets plus `step`, the column gets minus `step`. For all others, only the gap shrinks, because the rows that define it got a larger label."

> "The loop ends at a task without an employee. Then I go back along `before`. At task 0 I stop, and the new employee has moved to the first task of the chain."

> "I add up the total from the cost table at the end. That's a check too: if the labels were wrong, the total would still belong to the printed assignment."

### Testing out loud

**A normal case, Example 2:** employees 1 and 2 take tasks 1 and 2. Employee 3 reaches task 1, then 2, then 3. All move. It prints `7`, `3 1`, `1 2`, `2 3`. 1 + 4 + 2 = 7. Correct.

**Example 1:** employee 1 takes task 2, and employee 2 takes task 1. Employee 3 reaches the tasks 1, 2 and 3 and takes task 3 directly. Employee 4 reaches task 2, and employee 1 moves to task 4. It prints `33`, `2 1`, `4 2`, `3 3`, `1 4`. 7 + 7 + 10 + 9 = 33. Correct.

**n = 1, `1` / `5`:** the only gap is 5, and the task is free. It prints `5`, `1 1`. Correct.

**Two want the same task, `2` / `1 2` / `1 5`:** employee 1 has task 1. Employee 2 reaches it with step 1. Then employee 1 can reach task 2 with a rest of 1. It prints `3`, `2 1`, `1 2`. The other assignment would cost 6. Correct.

**All costs equal, `3` and nine times `5`:** a step of 0 occurs, which is harmless. It prints `15` and `1 1`, `2 2`, `3 3`. Correct.

**All rows the same, `3` and three times `1 2 3`:** every assignment costs 1 + 2 + 3. It prints `6`, `1 1`, `2 2`, `3 3`. Correct.

**A very expensive task, `3` and three times `1 1 1000`:** somebody must do task 3. It prints `1002`, `1 1`, `2 2`, `3 3`. Correct.

**The largest inputs:** n = 200 with 1000 everywhere gives 200000. Five more tables with n = 200 and a known smallest total gave the right total too. The stairs are one of them.

**Official tests:** all four programs pass the 2 CSES tests stored with this site. Both have n = 10. That is too few to trust, so my tests also compare 2,560 random tables with a slow method, for n up to 12.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One number per row and column; swaps are not enough |
| Small n | 5 min | All orders, then sets of tasks |
| Chains | 8 min | A new employee, the cheapest chain, why it is right |
| Labels | 9 min | Subtract from rows and columns; zeros prove the answer; the step |
| Code | 10 min | `gap`, `before`, labels, moving along the chain |
| Test | 4 min | Example 2, two people who want one task, n = 1 |
| Challenges and follow-ups | 5 min | Running time, maximum instead of minimum |

**Where the time should go:** into one worked table with labels. If you can show the four kinds of squares and what happens to each, the code is a translation of it.

**If you get stuck:**

1. Say the solution for n ≤ 20 first. It is complete, and it shows that you see the repeated work.
2. If you can't find the labels, write Approach 3. Say that the negative steps are the reason for the rounds.
3. If you mix up the signs of the labels, go back to one rule: assigned squares must stay 0, so what the row gets, the column must give back.

## 9. Interviewer challenges

### About the idea

#### How do I know that your total is the smallest? Prove it for Example 2 without the algorithm.

**What they are testing:** whether you understand the labels as a proof, not only as a helper for the code.

**How to reason:** add up the labels, and check that no square is below the sum of its two labels.

**What I say:** "I give the rows the labels 5, 2, 4 and the columns −3, −1, 0. You can check all nine squares: the cost is never smaller than row label plus column label. An assignment uses each row and each column once. So it costs at least 5 + 2 + 4 − 3 − 1 + 0, and that is 7. My assignment costs 7. So nothing is cheaper."

**Nuance:** in the language of linear programming, the labels are a solution of the *dual* problem. The largest possible sum of labels always equals the smallest cost.

#### Why not start with any assignment and swap two tasks as long as it helps?

**What they are testing:** whether you know the difference between a local and a global best.

**How to reason:** find a case where every swap is worse, but a longer change is better.

**What I say:** "In Example 2, the assignment 1, 2, 3 costs 9. The three possible swaps give 10, 13 and 10. So the method stops at 9. But the best is 7, and three people have to change for it at the same time. With more people, the necessary change can be as long as you like."

**Nuance:** it would be right to look for *circles* of any length with a negative sum, and to carry them out until none is left. That is called cycle canceling. It needs a good rule for the choice of the circle to be fast.

### About the program

#### Your column labels are negative. Is that a problem?

**What they are testing:** whether you know which conditions the labels must meet.

**How to reason:** look at what the proof uses: the rests are not negative, and the assigned ones are 0. Nothing is said about the sign of a label.

**What I say:** "No. The labels can be any numbers. Column labels only go down, because I subtract `step` when a column is reached. A task that is still free was never reached before, so its label is 0."

**Nuance:** for rectangular tables, this matters. With more tasks than employees, the free tasks have the label 0, and all others are 0 or less. That's exactly what the proof needs there.

#### Where exactly do you save the factor n compared with Approach 3?

**What they are testing:** whether you can explain the running time from the loops.

**How to reason:** count how often a taken task is processed for one new employee.

**What I say:** "In Approach 3, a value can improve again later, so each round goes through all taken tasks, and there can be many rounds. In Approach 4, no rest is negative. So the smallest gap is final, and each task is reached once. One pass costs n steps, there are at most n passes per employee, and n employees. That's n³."

**Nuance:** this is Dijkstra's algorithm in its version without a heap, which is right for a full table. The labels play the role of the *potentials* in [[a8-johnsons-algorithm|Johnson's algorithm]]. [[cses-parcel-delivery|Parcel Delivery]] uses the same trick in a network.

## 10. Follow-up questions the interviewer might ask

**"I want the largest total profit, not the smallest cost."**
Replace each number c by 1000 − c, or by any larger constant minus c. Every assignment uses n squares, so the order of the assignments is turned round exactly. O(n³) time, O(n) space besides the table.

**"There are 50 employees and 200 tasks, and each employee does one task."**
The same program works with n rows and m ≥ n columns. The loops over the tasks go to m. Tasks that are never reached stay free, with the label 0. O(n² · m) time, O(n + m) space besides the table.

**"Some employees can't do some tasks."**
Give these squares a cost that is larger than every real total, for example 1,000,000. If the result contains such a square, there is no valid assignment. O(n³) time. If only the question "is it possible?" matters, it is [[cses-school-dance|School Dance]].

**"The costs of one employee have changed. Do you start again?"**
No. Remove this employee, so that one task becomes free. Set the row label to the smallest value of cost minus column label in the new row. Then no rest is negative. One search for this employee repairs the assignment: O(n²) time. For this, the labels and `employeeOf` must be kept.

**"Not the sum, but the most expensive single task should be as cheap as possible."**
Choose a limit L, and allow only squares with a cost of at most L. Test with a matching whether everyone gets a task. The smallest possible L is found with a [[a3-binary-search-on-answer|binary search]] over the costs. With one search per employee, a test takes O(n³) time, so O(n³ log n) in total.

**"An employee may do up to three tasks."**
Turn the table: the tasks are the rows now, and each employee gets three columns with the same costs. That is the case with more columns than rows from above, with n rows and 3n columns. O(n³) time, about three times the work. For large limits, a min-cost flow with a limit per employee is better.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the smallest number of each row.** The columns can repeat. In Example 2, employees 1 and 3 both have their smallest number in column 1.
- **Greedy in the order of the employees.** It gives 9 in Example 2, not 7.
- **Stopping when no swap of two helps.** See section 9.
- **Taking the free task that is cheapest for the new employee.** The chain counts, not the direct cost: 4 and not 6 in the last step of Example 2.

### Implementation mistakes

> [!MISTAKE] Not shrinking the other gaps
> When the row labels grow by `step`, the rest in all columns that are not reached gets smaller. If `gap[t] -= step` is missing, the later comparisons use old values. For Example 1, the program then prints `34` instead of 33 (verified). For Example 2 it still prints 7, so one small test is not enough.

- **Forgetting the column labels.** Without `column[t] -= step`, the table `1 2 2` / `1 2 4` / `1 1 2` gives `5`. The right answer is 4 (verified).
- **Approach 3 with only one round.** The table `1 1 2` / `1 3 1` / `2 1 2` then gives `4`. The right answer is 3 (verified).
- **Ending a chain at a task that is taken.** If Approach 3 forgets the test for a free task, it prints a total of `4` for Example 2, and the line `0 3`: nobody does task 3 (verified).
- **Mixing up the two numbers in the output.** The employee comes first. If you print task first in Example 2, the lines describe an assignment that costs 17.

## 12. Pattern recognition

**The pattern:** pair everyone in one group with somebody in another group, at the smallest total cost. Add them one by one along cheapest chains, and use labels to keep all steps non-negative.

**Signals in the problem statement:**

- A square table of costs, one choice per row and per column.
- "Assign", "each exactly one", "minimum total cost".
- n is up to a few hundred: too large for sets, and small enough for n³.
- With n ≤ 20, the same text points to a table over sets.

**Related problems in this list:**

- [[cses-school-dance|School Dance]]: the version without costs. Its chain is the skeleton of this solution.
- [[cses-parcel-delivery|Parcel Delivery]]: cheapest ways in a general network, with limits on the connections.
- [[cses-grid-puzzle-ii|Grid Puzzle II]]: choose several squares per row and column, with the largest number of coins.
- [[cses-elevator-rides|Elevator Rides]]: a table over sets for small n.
- [[cses-coin-grid|Coin Grid]]: rows and columns again. The smallest number of lines through all zeros is part of the classic version by hand.

**Takeaway:** a cheapest solution needs a proof of the lower limit. Labels on rows and columns are such a proof, and looking for them leads to the fast algorithm.

## 13. 60-second revision card

**Key insight:** subtracting a number from a whole row or column doesn't change which assignment is best. If no rest is negative and all assigned squares are 0, the assignment is the cheapest.

**Invariant:** `row[e] + column[t] <= cost[e][t]` for every square, with equality for assigned pairs.

**Complexity:** O(n³) time, O(n) space besides the table.

**Code skeleton:**

```java title="Task Assignment with the Hungarian algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), total = 0;
        int[][] cost = new int[n + 1][n + 1];
        for (int e = 1; e <= n; e++) for (int t = 1; t <= n; t++) cost[e][t] = read(in);
        int[] row = new int[n + 1], column = new int[n + 1], employeeOf = new int[n + 1], before = new int[n + 1];
        for (int e = 1; e <= n; e++) {
            int[] gap = new int[n + 1];
            boolean[] reached = new boolean[n + 1];
            Arrays.fill(gap, Integer.MAX_VALUE);
            employeeOf[0] = e;
            int task = 0;
            while (employeeOf[task] != 0) {
                reached[task] = true;
                int worker = employeeOf[task], next = 0;
                for (int t = 1; t <= n; t++) {
                    if (reached[t]) continue;
                    int rest = cost[worker][t] - row[worker] - column[t];
                    if (rest < gap[t]) {
                        gap[t] = rest;
                        before[t] = task;
                    }
                    if (next == 0 || gap[t] < gap[next]) next = t;
                }
                int step = gap[next];
                for (int t = 0; t <= n; t++) {
                    if (reached[t]) {
                        row[employeeOf[t]] += step;
                        column[t] -= step;
                    } else gap[t] -= step;
                }
                task = next;
            }
            for (; task != 0; task = before[task]) employeeOf[task] = employeeOf[before[task]];
        }
        StringBuilder out = new StringBuilder();
        for (int t = 1; t <= n; t++) {
            total += cost[employeeOf[t]][t];
            out.append(employeeOf[t]).append(' ').append(t).append('\n');
        }
        System.out.print(total + "\n" + out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Reached rows get `+ step`, reached columns `- step`, all other gaps `- step`.
- `gap` keeps the smallest rest per column. Don't compute it again from all rows.
- Task 0 is only a helper for the new employee.
- Print the employee first, then the task.

**What to say in one breath:** "I add the employees one by one. Labels on rows and columns keep every rest at 0 or more, and assigned pairs at exactly 0. For a new employee, I reach the task with the smallest gap, change the labels by this gap, and go on until I reach a free task. Then everyone on the chain moves by one. That's n² per employee, and the labels prove that the total is the smallest."
