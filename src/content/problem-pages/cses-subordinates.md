---
problemId: cses-subordinates
title: Subordinates
source: cses
sourceUrl: https://cses.fi/problemset/task/1674
difficulty: easy
patterns: [trees, dfs, bfs, tree-dp]
relatedLessons: [a6-nary-trees, a6-dfs, a6-bfs, a11-tree-dp, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A company has n employees with the numbers 1 to n. Employee 1 is the general director. Everybody else has exactly one direct boss, and you are given this boss for each of the employees 2, 3, …, n.

The subordinates of a person are the people who report to this person, the people who report to those, and so on, all the way down. For each employee, print the number of subordinates.

**Example 1** (the CSES example)

- Input: `5`, then `1 1 2 3`
- Output: `4 1 1 0 0`
- Why: 2 and 3 report to 1, 4 reports to 2, and 5 reports to 3. Everybody works for employee 1, employees 2 and 3 have one subordinate each, and 4 and 5 have none.

**Example 2** (an extra example)

- Input: `7`, then `1 5 2 1 5 3`
- Output: `6 1 1 0 3 0 0`
- Why: 3 and 6 report to 5, and 7 reports to 3. So employee 5 has the three subordinates 3, 6 and 7, although only two of them report to 5 directly.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- Employee 1 is the general director of the company.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that a boss has a smaller number than the people who report to them. In Example 2, employee 3 reports to employee 5.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea behind it returns in every other problem of this section, so the time is well spent.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the company of Example 2 on paper, with the director at the top. Write the answer next to each person.
3. Watch yourself: in which order did you fill in the numbers? Which numbers did you use for employee 5?
4. Say a first solution, and find a company with 200,000 people for which it is slow.
5. Write a solution that is fast for every company, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you already know the answers for all people who report directly to employee 5. How do you get the answer for employee 5 without looking at anybody else?

> [!HINT] Hint 2: the kind of tool you need
> The company is a tree with the director at the top. The answer of a person is made of the answers of the direct reports. So you need an order in which everybody comes after all of their reports.

> [!HINT] Hint 3: almost the whole plan
> Make a list that starts with the director. Go through the list, and for each person append the direct reports at the end. Now every boss stands before their reports. Go through this list backwards. Each person adds "my own count plus one" to the count of their boss.

**Check yourself before revealing the walkthrough**

- [ ] `1 1 2 3` gives `4 1 1 0 0`
- [ ] n = 1 gives `0`, although no second line may follow
- [ ] `3`, then `3 1` gives `2 0 1`
- [ ] A chain of 200,000 people does not crash and is fast
- [ ] I can say why a person's count is final when it is passed on

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each employee has one direct boss, and I count everybody below a person. Do I count only direct reports, or also the reports of the reports?

**Interviewer:** All of them, on every level.

**Me:** Does a person count as their own subordinate?

**Interviewer:** No. Look at the example. Employees 4 and 5 have 0.

**Me:** Then I'll be careful with one off. Next, the input: the first number of the second line is the boss of employee 2, not of employee 1?

**Interviewer:** Right. The director has no boss.

**Me:** Can the boss of employee 3 be employee 5? So can the boss have a larger number?

**Interviewer:** What does the statement say?

**Me:** Nothing about it. In the example every boss has a smaller number, but that isn't a promise. I'll write a program that doesn't need it. Let me take a company where it's not the case, and do it by hand.

```mermaid title="Example 2: the company with the bosses 1 5 2 1 5 3"
flowchart TD
    P1["1: 6 below"] --> P2["2: 1 below"]
    P1 --> P5["5: 3 below"]
    P2 --> P4["4: 0 below"]
    P5 --> P3["3: 1 below"]
    P5 --> P6["6: 0 below"]
    P3 --> P7["7: 0 below"]
```

**Me:** I started at the bottom: 4, 6 and 7 have nobody. Then 3 has only 7, so 1. Then 5 has 3 and 6, and also the one person below 3. That's 2 + 1 = 3. I never counted 7 again for employee 5. I used the number of employee 3.

**Interviewer:** Good observation. Keep it.

### The words for this picture

Such a structure is called a **rooted tree**. These words are used on every page of this section.

| Word | Meaning | In the picture |
|---|---|---|
| node | one of the things in the tree | an employee |
| root | the only node without a parent, at the top | 1 |
| parent | the node directly above | the parent of 7 is 3 |
| child | a node directly below | the children of 5 are 3 and 6 |
| leaf | a node without children | 4, 6 and 7 |
| subtree of v | v and everything below v | the subtree of 5 is 5, 3, 6, 7 |
| depth of v | the number of steps from the root down to v | the depth of 7 is 3 |

So the question is: for each node, how many nodes are in its subtree, not counting the node itself? The lesson [[a6-nary-trees|N-ary trees]] has more about trees with any number of children.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Work that grows with n² is up to 4 · 10^10 steps, too much. I want a fixed amount of work per employee. |
| n − 1 bosses, for the employees 2 to n | I read them into `boss[2]` to `boss[n]`. For n = 1 there is nothing to read. |
| Employee 1 is the general director | The root is known. I don't have to search for it. |
| Time limit 1 s | Up to 200,000 numbers go in and out, so I read with a buffer and print once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Indirect reports count too | Counting how often a number appears as a boss is not enough. |
| A person is not their own subordinate | The answer is the size of the subtree minus 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Following the bosses always ends at employee 1 | A company structure has no circles. If it had one, "subordinate" would make no sense. |
| A boss may have a larger number than the employee | The statement is silent, so I allow it. It rules out a tempting short loop, see section 9. |

### Edge cases I will keep in mind

- Only the director: n = 1. The answer is `0`.
- A boss with a larger number: `3`, then `3 1`. The answer is `2 0 1`.
- Everybody reports to the director: `1 1 1 1`. The answer is `4 0 0 0 0`.
- A chain: `1 2 3 4`. The answer is `4 3 2 1 0`.
- A chain of 200,000 people: slow for one approach, too deep for another.

## 4. Think out loud: from first idea to best solution

> "Every employee is a subordinate of all the people above them. So I could walk up from each employee and add one at every stop. That repeats the upper part of the way again and again. Better: a boss takes the finished counts of the direct reports. A recursion does that nicely, but a long chain is too deep for it. So I make a list in which bosses stand before their reports, and read it backwards. And finally I see that I don't even need the list."

### Approach 1: Walk up from every employee (too slow)

#### What I say out loud

> "I turn the question round. Instead of asking who is below a person, I ask who is above. From each employee I follow the bosses up to the director. Everybody on this way has one more subordinate, so I add one there."

#### Intuition

Each employee sends one mark to every person above them. Here is the way of employee 7 in Example 2.

```text
employee 7  ->  boss 3  ->  boss 5  ->  boss 1  ->  no boss, stop
                 +1          +1          +1
```

At the end, the number of marks of a person is the number of people who passed through on their way up. Those are the subordinates.

#### Algorithm

1. Read `boss[2]` to `boss[n]`. `boss[1]` stays 0, which means "no boss".
2. For each employee v from 2 to n: start at `up = boss[v]`. While `up` is not 0, add 1 to `below[up]` and go to `boss[up]`.
3. Print `below[1]` to `below[n]`.

#### Why it is correct

- **Nothing is missing:** if v is a subordinate of b, there is a line of bosses from v up to b. The walk from v follows exactly this line, because each person has only one boss. So b gets a mark from v.
- **Nothing is counted twice:** the walk from v passes b at most once, since the walk only goes up and there are no circles. So v gives at most one mark to b.
- **Nothing wrong is counted:** the walk starts at the boss of v, so v gives no mark to v.

#### Dry run

Example 2: `1 5 2 1 5 3`.

| Employee v | People on the way up | `below[1..7]` afterwards |
|---|---|---|
| 2 | 1 | `1 0 0 0 0 0 0` |
| 3 | 5, 1 | `2 0 0 0 1 0 0` |
| 4 | 2, 1 | `3 1 0 0 1 0 0` |
| 5 | 1 | `4 1 0 0 1 0 0` |
| 6 | 5, 1 | `5 1 0 0 2 0 0` |
| 7 | 3, 5, 1 | `6 1 1 0 3 0 0` |

There are 11 marks in total. The step from 5 to 1 was made three times: for 3, for 6 and for 7. The program prints `6 1 1 0 3 0 0`.

#### Java code

```java title="Approach 1: walk up from every employee (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] boss = new int[n + 1];                        // boss[1] stays 0: the director has none
        for (int v = 2; v <= n; v++) {
            in.nextToken();
            boss[v] = (int) in.nval;
        }

        int[] below = walkUp(n, boss);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(below[v]).append(' ');
        System.out.println(out);
    }

    /** Goes from each employee up to the director and counts this employee at every stop. */
    static int[] walkUp(int n, int[] boss) {
        int[] below = new int[n + 1];                       // below[v] = subordinates of v found so far
        for (int v = 2; v <= n; v++) {
            for (int up = boss[v]; up != 0; up = boss[up]) below[up]++;
        }
        return below;
    }
}
```

#### Time complexity

**O(n + sum of all depths)**, because the walk from v takes as many steps as the depth of v. In the worst case this is **O(n²)**.

The worst case is a chain: employee 2 reports to 1, 3 reports to 2, and so on. Then the depths are 1, 2, …, n − 1, and their sum is n(n − 1)/2. For n = 200,000 these are 19,999,900,000 steps. At a rough 10^8 simple steps per second, that is more than three minutes.

It is not always slow. I counted the steps for a random company with 200,000 people, in which each new person got a random boss from the people before: 2,380,920. So a test with random data does not show the problem.

#### Space complexity

**O(n)** for `boss` and `below`. The buffer for the output is O(n) too, on every rung of this page.

#### The bridge to the next approach

> "In a chain, employees 199,999 and 200,000 walk almost the same way up to the director. What information would save the second walk? If employee 199,999 waited until the mark from 200,000 had arrived, one step could carry both marks. So the marks should be collected: a person first gets all marks from below, and then passes them on together. In numbers: my subordinates are my direct reports, plus all of their subordinates. For that I need to go from a boss to the reports, so I need the lists the other way round."

### Approach 2: Ask the direct reports (too deep for a long chain)

#### What I say out loud

> "Let team(v) be the number of people in the subtree of v, v included. That's 1 for v, plus team(c) for every direct report c. A person without reports has a team of 1. The answer for v is team(v) minus 1."

#### Intuition

What does a call promise? `team(v)` returns the size of the whole subtree of v. To keep this promise, v trusts the same promise of the direct reports. This is safe: every call goes one level down, so the calls end at the leaves, and a leaf needs nobody.

```text
team(5) = 1 (person 5)  +  team(6)  +  team(3)
        = 1             +     1     +     2         = 4

below[5] = 4 - 1 = 3
```

The subtrees of 6 and 3 have nobody in common, because each person has only one boss. So adding them counts nobody twice.

**From a boss to the reports.** The input gives the boss of each person. I need the opposite direction. A list object for each person would work, but two `int` arrays are enough and much lighter:

- `first[b]` is one direct report of b, or 0 if there is none.
- `next[v]` is another person with the same boss as v, or 0 if v is the last one.

```text
v           1   2   3   4   5   6   7
first[v]    5   4   7   0   6   0   0
next[v]     0   0   0   0   2   3   0

reports of 5:   first[5] = 6  ->  next[6] = 3  ->  next[3] = 0, end
reports of 1:   first[1] = 5  ->  next[5] = 2  ->  next[2] = 0, end
```

Notice that each person is in exactly one list, the list of their boss. That is why one array `next` is enough for all lists together. New people are put at the front, so the lists come out with the larger numbers first. The order does not matter for a sum.

#### Algorithm

1. Read the bosses. For each v from 2 to n, put v at the front of the list of `boss[v]`.
2. `team(v)`: start with `people = 1`. For each direct report c, add `team(c)`.
3. Store `below[v] = people - 1` and return `people`.
4. Call `team(1)`, then print `below`.

#### Why it is correct

Look at the people from the bottom to the top. For a leaf, the loop does nothing, and `team` returns 1, which is right. For any other person v, suppose the calls for all direct reports return the right sizes. Everybody in the subtree of v is either v, or in the subtree of exactly one direct report. So 1 plus the sum of these sizes is the size of the subtree of v.

Everybody is reached, because from employee 1 a line of reports leads down to each person.

#### Dry run

Example 2. The table is sorted by the moment at which a call returns.

| Returns | Direct reports asked | `people` | `below[v]` |
|---|---|---|---|
| `team(6)` | none | 1 | 0 |
| `team(7)` | none | 1 | 0 |
| `team(3)` | 7 | 1 + 1 = 2 | 1 |
| `team(5)` | 6, 3 | 1 + 1 + 2 = 4 | 3 |
| `team(4)` | none | 1 | 0 |
| `team(2)` | 4 | 1 + 1 = 2 | 1 |
| `team(1)` | 5, 2 | 1 + 4 + 2 = 7 | 6 |

The calls started in the order 1, 5, 6, 3, 7, 2, 4. So the director is asked first and answers last. The program prints `6 1 1 0 3 0 0`.

#### Java code

```java title="Approach 2: ask the direct reports (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] first, next, below;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] boss = new int[n + 1];                        // boss[1] stays 0: the director has none
        for (int v = 2; v <= n; v++) {
            in.nextToken();
            boss[v] = (int) in.nval;
        }

        first = new int[n + 1];                             // first[b] = one direct report of b, 0 = none
        next = new int[n + 1];                              // next[v] = another report of v's boss, 0 = none
        for (int v = 2; v <= n; v++) {                      // put v at the front of its boss's list
            next[v] = first[boss[v]];
            first[boss[v]] = v;
        }
        below = new int[n + 1];
        team(1);

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(below[v]).append(' ');
        System.out.println(out);
    }

    /** Returns the number of people in the team of v, v included. Fills below[] for the whole team. */
    static int team(int v) {
        int people = 1;                                     // v
        for (int c = first[v]; c != 0; c = next[c]) people += team(c);
        below[v] = people - 1;                              // nobody is their own subordinate
        return people;
    }
}
```

#### Time complexity

**O(n).** There is one call per person, and each person is visited once in the loop of their boss. That is n calls and n − 1 loop steps.

#### Space complexity

**O(n)** for the four arrays, plus **O(h) for the call stack**, where h is the number of levels. All people on the way from the director to the current person have an open call.

For a flat company, h is small. For a chain, h = n. I tried chains with JDK 17 and default settings on my laptop, four times each. With 15,000 people the program worked every time, with 20,000 it ended with a `StackOverflowError` in three of four runs, and with 25,000 it failed each time. The exact limit depends on the machine and the settings. But 200,000 is far above it, and the statement allows such a chain.

#### The bridge to the next approach

> "The amount of work is right now, one visit per person. The problem is the open calls. What does the recursion give me, really? An order: every person is finished after all of their reports. If I can write this order into an array, a loop can do the adding, and nothing is open. An order with bosses before reports is easy to make, level by level from the top. And if I read it backwards, reports come before bosses."

### Approach 3: A list from the top down, read backwards (recommended)

#### What I say out loud

> "I make a list that starts with the director. I go through it, and for each person I append the direct reports. At the end, everybody is in the list, and every boss stands before their reports. Then I go through the list from the back. When I reach a person, all of their reports have added their part already. So the count is final, and I add this count plus one to the boss."

#### Intuition

The first part is a **breadth-first search** (BFS): the list is at the same time the result and the queue of people whose reports still have to be appended. More about it is in the lesson [[a6-bfs|BFS on trees]].

```text
i        order after step i       appended
start    1
0        1 5 2                    the reports of 1
1        1 5 2 6 3                the reports of 5
2        1 5 2 6 3 4              the reports of 2
3        1 5 2 6 3 4              6 has none
4        1 5 2 6 3 4 7            the reports of 3
5, 6     1 5 2 6 3 4 7            4 and 7 have none

read it backwards:   7  4  3  6  2  5   (1 has no boss)
```

Notice employee 5 and the reports 6 and 3. In the list, both stand to the right of 5. That is always so, because a person is appended only when their boss is visited. So on the way back, 3 and 6 are done before 5.

The arrows show what is passed on during the way back.

```mermaid title="Way back: each person sends 'my count + 1' to the boss"
flowchart BT
    P7["7: 0"] -->|"0 + 1"| P3["3: 1"]
    P3 -->|"1 + 1"| P5["5: 3"]
    P6["6: 0"] -->|"0 + 1"| P5
    P5 -->|"3 + 1"| P1["1: 6"]
    P4["4: 0"] -->|"0 + 1"| P2["2: 1"]
    P2 -->|"1 + 1"| P1
```

#### Algorithm

1. Read the bosses and build the lists `first` and `next`.
2. `order[0] = 1`. For i from 0 to n − 1, append all direct reports of `order[i]` to `order`.
3. For i from n − 1 down to 1: take `v = order[i]` and add `below[v] + 1` to `below[boss[v]]`.
4. Print `below[1]` to `below[n]`.

#### Why it is correct

**The list is complete:** from the director, a line of reports leads to each person. The first person on this line is in the list, and each person in the list appends the next one. Nobody is appended twice, because each person has only one boss.

**Invariant of the way back:** when v is taken, `below[v]` is final. All direct reports of v stand behind v in the list, so they were taken before. Each of them has added its own final count plus one.

**The sum is right:** the subordinates of v are the direct reports c and all subordinates of each c. For one c these are `below[c] + 1` people, and the groups of different reports have nobody in common.

**The 20-second version to say to the interviewer:**

> "My subordinates are my direct reports plus their subordinates. So I need the reports to be finished before the boss. I write the company into a list, level by level from the director. Every boss stands before their reports. Then I read the list backwards, and each person adds their own count plus one to the boss. Everybody is touched twice, so it's linear, and there's no recursion."

#### Dry run

Example 2, the way back. The list is `1 5 2 6 3 4 7`.

| i | v | `boss[v]` | Added: `below[v] + 1` | `below[1..7]` afterwards |
|---|---|---|---|---|
| 6 | 7 | 3 | 0 + 1 | `0 0 1 0 0 0 0` |
| 5 | 4 | 2 | 0 + 1 | `0 1 1 0 0 0 0` |
| 4 | 3 | 5 | 1 + 1 | `0 1 1 0 2 0 0` |
| 3 | 6 | 5 | 0 + 1 | `0 1 1 0 3 0 0` |
| 2 | 2 | 1 | 1 + 1 | `2 1 1 0 3 0 0` |
| 1 | 5 | 1 | 3 + 1 | `6 1 1 0 3 0 0` |

In the row for employee 5, the 3 was complete: 3 and 6 had been there before. The program prints `6 1 1 0 3 0 0`.

#### Java code

```java title="Approach 3: a list from the top down, read backwards (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] boss = new int[n + 1];                        // boss[1] stays 0: the director has none
        for (int v = 2; v <= n; v++) {
            in.nextToken();
            boss[v] = (int) in.nval;
        }

        int[] first = new int[n + 1];                       // first[b] = one direct report of b, 0 = none
        int[] next = new int[n + 1];                        // next[v] = another report of v's boss, 0 = none
        for (int v = 2; v <= n; v++) {                      // put v at the front of its boss's list
            next[v] = first[boss[v]];
            first[boss[v]] = v;
        }

        int[] order = new int[n];                           // every boss stands before their reports
        order[0] = 1;
        int size = 1;
        for (int i = 0; i < n; i++) {
            for (int c = first[order[i]]; c != 0; c = next[c]) order[size++] = c;
        }

        int[] below = new int[n + 1];
        for (int i = n - 1; i > 0; i--) {                   // backwards: reports before their boss
            int v = order[i];
            below[boss[v]] += below[v] + 1;                 // v's subordinates, and v
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(below[v]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n).** Reading and building the lists takes n − 1 steps. In the first part, the outer loop runs n times, and the inner loop runs n − 1 times over the whole run, because each person is in one list. The way back takes n − 1 steps. Together that is about a million simple operations for n = 200,000, far below the limit at a rough 10^8 per second.

It does not depend on the shape of the company. A chain costs as much as a flat company.

#### Space complexity

**O(n)**: the five arrays `boss`, `first`, `next`, `order` and `below`. With 4 bytes per `int` that is about 4 MB. There is no recursion.

#### The bridge to the next approach

> "I'm done as far as the limits go. But can I get rid of the lists? I use them only to find an order. What I need is a weaker fact: has everybody below this person reported? For that, a counter is enough. Each boss counts how many direct reports are still missing. When the counter gets to zero, the boss is finished and reports to the next one."

### Approach 4: Count the missing reports

#### What I say out loud

> "waiting[b] is the number of direct reports of b who are not finished yet. People with waiting 0 can finish at once. When someone finishes, they add their count plus one to the boss, and the boss waits for one person less. If that was the last one, I continue with the boss right away."

#### Intuition

It is like peeling the tree from the leaves. The arrows of Approach 1 go up as well, but there every employee walked up to the director. Here a walk stops at the first boss who is still waiting. Only the last report to arrive continues the way.

```text
waiting at the start:    1: 2    2: 1    3: 1    5: 2    4, 6, 7: 0

from 4:   4 -> 2 -> stop at 1     1 still waits for 5
from 6:   6 -> stop at 5          5 still waits for 3
from 7:   7 -> 3 -> 5 -> 1        all are complete now
```

Notice that the step from 5 to 1 is made once, not three times as in Approach 1. It carries four people together.

This idea is known from [[a8-topological-sorting|topological sorting]]: something is ready when the number of things it waits for is zero.

#### Algorithm

1. Read the bosses. For each v from 2 to n, add 1 to `waiting[boss[v]]`.
2. For each v from 1 to n, set `cur = v`. While `cur` is not 0 and `waiting[cur]` is 0:
   - mark `cur` as finished with `waiting[cur] = -1`;
   - add `below[cur] + 1` to `below[up]`, where `up = boss[cur]`, and take 1 from `waiting[up]`;
   - continue with `cur = up`.
3. Print `below[1]` to `below[n]`.

#### Why it is correct

**Invariant:** when `waiting[cur]` is 0, all direct reports of `cur` are finished and have added their part. So `below[cur]` is final.

**Everybody gets finished.** A person without reports is found by the outer loop, at the latest. For any other person b, suppose all direct reports get finished. The last of them lowers `waiting[b]` to 0, and the inner loop goes on with b at that moment. So it is true for everybody, level by level from the bottom.

**Nobody is finished twice,** because the value −1 stops both loops.

Place 0 of the arrays plays the role of a boss for the director. What is written there is never printed.

#### Dry run

Example 2. Employees 1, 2, 3 and 5 are skipped by the outer loop, because they are still waiting when it comes to them.

| Started at v | `cur` | `up` | `waiting[up]` afterwards | `below[1..7]` afterwards | What happens next |
|---|---|---|---|---|---|
| 4 | 4 | 2 | 0 | `0 1 0 0 0 0 0` | continue with 2 |
| 4 | 2 | 1 | 1 | `2 1 0 0 0 0 0` | 1 still waits: stop |
| 6 | 6 | 5 | 1 | `2 1 0 0 1 0 0` | 5 still waits: stop |
| 7 | 7 | 3 | 0 | `2 1 1 0 1 0 0` | continue with 3 |
| 7 | 3 | 5 | 0 | `2 1 1 0 3 0 0` | continue with 5 |
| 7 | 5 | 1 | 0 | `6 1 1 0 3 0 0` | continue with 1 |
| 7 | 1 | 0 | −1 | `6 1 1 0 3 0 0` | `cur` is 0: stop |

The program prints `6 1 1 0 3 0 0`.

#### Java code

```java title="Approach 4: count the missing reports"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] boss = new int[n + 1];                        // boss[1] stays 0: the director has none
        for (int v = 2; v <= n; v++) {
            in.nextToken();
            boss[v] = (int) in.nval;
        }

        int[] waiting = new int[n + 1];                     // direct reports that are not finished yet
        for (int v = 2; v <= n; v++) waiting[boss[v]]++;

        int[] below = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            int cur = v;
            while (cur != 0 && waiting[cur] == 0) {         // below[cur] is final now
                waiting[cur] = -1;                          // finished: never start here again
                int up = boss[cur];                         // place 0 plays the director's boss
                below[up] += below[cur] + 1;
                waiting[up]--;
                cur = up;                                   // was cur the last report of this boss?
            }
        }

        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(below[v]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n).** Each round of the inner loop finishes one person, so there are exactly n rounds over the whole run, however they are spread over the outer loop. The outer loop adds n checks.

#### Space complexity

**O(n)**: the three arrays `boss`, `waiting` and `below`, about 2.4 MB for n = 200,000. That is two arrays fewer than in Approach 3.

## 5. Comparison table

n = number of employees, h = number of levels of the company (between 1 and n). No approach depends on chance. The column "expected" means a flat company, in which h is small.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk up from every employee | O(n · h) | O(n²) for a chain | O(n) |
| 2. Ask the direct reports | O(n) | O(n) | O(n) arrays, calls h deep |
| 3. A list read backwards | O(n) | O(n) | O(n), five arrays |
| 4. Count the missing reports | O(n) | O(n) | O(n), three arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk up | Four lines; no lists needed | 2 · 10^10 steps for a long chain | A company with few levels, or a single question |
| 2. Ask the direct reports | Shows the idea most directly | Overflows the call stack for deep trees | If the depth is known to be small, or to explain the rule |
| 3. List read backwards | Works for every shape; easy to extend to other questions | One more array and one more loop than the recursion | The answer in an interview, and the base for the other tree problems |
| 4. Missing reports | Least memory; no lists at all | Only works from the bottom to the top; the loop needs an explanation | If only the parents are given and memory matters |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the rule from Approach 2 first, "my reports plus their subordinates". Then say that a chain is too deep for a recursion in Java, and write the loop version.

**Is it optimal?** Yes, in time. In the worst case every one of the n − 1 bosses can change the output, so a correct program must read essentially all of them. That gives a lower bound of Ω(n). Approach 4 has the same time and saves two arrays.

**When another one is better in practice:** the recursion, if the depth is known to be small, for example in a real company with 15 levels. Approach 4, if memory is scarce.

**Why not recommend Approach 4?** The list of Approach 3 can be read in both directions: backwards for "collect from below", forwards for "pass on from above". Many tree problems need both, for example [[cses-tree-distances-ii|Tree Distances II]].

**Where to stop:** after Approach 3. Mention the counters in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`boss` gets n + 1 places, so that I can use the employee numbers as indices. Place 0 means nobody."

> "I read with a `StreamTokenizer` on a buffered reader. `Scanner` is much slower, and 200,000 numbers can come in. For n = 1 there may be no second line. My loop doesn't run then, so nothing is read."

> "`first` and `next` are the lists of direct reports. I put v at the front: v points to the old first one, and then v becomes the first one. The order of these two lines matters."

> "`order` is the list and the queue in one. `size` is where the next person goes. The loop runs to n. When i gets to a place, it's already filled, since the person there was appended by a boss further left."

> "The way back stops at i = 1. Place 0 is the director, who has no boss."

> "I collect the output in a `StringBuilder` and print it once."

### Testing out loud

**A normal case, Example 1, `1 1 2 3`:** the lists are 1: 3, 2 and 2: 4 and 3: 5. The order is `1 3 2 5 4`. Backwards: 4 gives 1 to employee 2, 5 gives 1 to employee 3, 2 gives 2 to employee 1, 3 gives 2 to employee 1. It prints `4 1 1 0 0`. Correct.

**Only the director, n = 1:** no boss is read. The order is `1`. The way back starts at i = 0, and the condition i > 0 fails at once. It prints `0`. Correct.

**A boss with a larger number, `3 1`:** `boss[2]` = 3 and `boss[3]` = 1. The order is `1 3 2`. Backwards: 2 gives 1 to employee 3, then 3 gives 1 + 1 = 2 to employee 1. It prints `2 0 1`. Correct.

**Everybody reports to the director, `1 1 1 1`:** the order is `1 5 4 3 2`. Each of the four gives 1 to employee 1. It prints `4 0 0 0 0`. Correct.

**A chain, `1 2 3 4`:** the order is `1 2 3 4 5`. Backwards: 5 gives 1 to 4, 4 gives 2 to 3, 3 gives 3 to 2, 2 gives 4 to 1. It prints `4 3 2 1 0`. Correct.

**A chain of 200,000 people:** the same loops run, each with at most 200,000 rounds. There is no recursion, so the depth is harmless. My tests run this case, also with mixed numbers, and employee 1 gets 199999.

**Official tests:** all four approaches pass the 7 CSES tests stored with this site. They are small, with n up to 10. Three of them have bosses with larger numbers, for example `3 1`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | All levels count, not oneself, boss numbers may be larger |
| By hand | 4 min | Draw Example 2, fill in from the bottom |
| First idea | 4 min | Walk up, and the chain as its worst case |
| The rule | 5 min | My reports plus their subordinates; depth of a recursion |
| Order | 5 min | List from the top, read backwards, why it works |
| Code | 8 min | Lists, order, way back |
| Test | 5 min | n = 1, `3 1`, a chain |
| Challenges and follow-ups | 8 min | Loop over numbers, circles, moving a person |
| Reserve | 2 min | |

**Where the time should go:** into the order. The adding is one line. The reason why this line may run is the interesting part.

**If you get stuck:**

1. Draw a company with three levels and write the numbers in. Say which numbers you used for the director.
2. If the lists `first` and `next` confuse you, use a list of lists first. It is slower, but the idea is the same, and you can change it later.
3. If you can only think of the recursion, write it, say that the depth is a risk, and then ask yourself in which order the calls return.

## 9. Interviewer challenges

### About the order

#### Why not loop from employee n down to 2 and add to the boss? That needs no lists at all.

**What they are testing:** whether you notice an assumption that the statement does not make.

**How to reason:** the loop is right only if every person comes before their boss. When is that true for the numbers n, n − 1, …, 2?

**What I say:** "Only if each boss has a smaller number than their reports. The first example is like that, so the short loop prints the right result there. But nobody promises it. With the bosses `3 1`, employee 2 reports to 3, and 3 reports to 1. The loop takes 3 first, and passes on 0 + 1. Employee 2 comes too late. I tried it: it prints `1 0 1` instead of `2 0 1`."

**Nuance:** this really matters here. The CSES tests stored with this site contain exactly the input `3 1`. If the statement did promise smaller boss numbers, the short loop would be the best solution.

#### Does it have to be a breadth-first order?

**What they are testing:** whether you know which property of the order you use.

**How to reason:** look at the invariant. What does it need from the list?

**What I say:** "No. I only use that every boss stands before their reports. An order from a depth-first search has this property too. I use the breadth-first list because the list is its own queue, so I need no extra stack."

**Nuance:** a depth-first order has a bonus: the subtree of each person is one connected block in it. For this problem that's not needed, but [[cses-subtree-queries|Subtree Queries]] is built on it.

### About the program

#### Your recursion was shorter. Why throw it away?

**What they are testing:** whether you connect the constraint with the call stack.

**How to reason:** how many calls are open at the deepest point, and what does the statement allow?

**What I say:** "Each open call takes a place on the call stack, and a chain of n people opens n calls. On my laptop it failed at around 20,000. The statement allows 200,000. The loop version does the same additions, and the order lives in an array on the heap."

**Nuance:** in Java you can start a thread with a larger stack. That often works in contests, but the documentation of `Thread` says that the stack size is only a suggestion, and the virtual machine may ignore it. I would mention it, and not depend on it.

#### What does the program do if the input contains a circle?

**What they are testing:** whether you know what your code assumes.

**How to reason:** say 2 and 3 are each other's boss. Who appends them to the list?

**What I say:** "Nobody. They can't be reached from the director. So the list ends early, and `size` is smaller than n. That's a cheap check: if `size` isn't n at the end, the input is no valid company. Approach 1 is worse in this situation, because it would walk around the circle forever."

**Nuance:** the CSES input is always a valid company, so the check is not needed there. For real data I would add it.

## 10. Follow-up questions the interviewer might ask

**"Print the total salary of each team instead."**
Start with `total[v] = salary[v]`, and on the way back add `total[v]` to `total[boss[v]]`. O(n) time and space. With large salaries the sum needs a `long`. The same works for a maximum or a minimum.

**"Print the level of each employee."**
Read the list forwards: `level[v] = level[boss[v]] + 1`. Now the boss has to be finished before the report, and in the list that is so. O(n) time and space.

**"Answer many questions: is a above b?"**
Number the people in the order of a depth-first search, and store for each person the first and the last number in their subtree. Then a is above b if the number of b lies in the range of a, and a is not b. O(n) for the preparation, O(1) per question. The numbering must be done without recursion as well.

**"People get salary changes, and in between you are asked for team totals."**
With the depth-first numbers, a team is a range of an array. A Fenwick tree answers a sum over a range and changes one value, each in O(log n). That is [[cses-subtree-queries|Subtree Queries]].

**"One person moves to another boss. Update the counts."**
Let s be the size of the moving team. Subtract s from everybody above the old boss, the old boss included, and add s to everybody above the new one. O(h) time for h levels. For a chain this is O(n), and fast updates need much heavier structures.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the direct reports.** For Example 2, employee 5 gets 2 instead of 3. On Example 1, only the number of employee 1 is wrong, so look at it closely.
- **Trusting that bosses have smaller numbers.** The loop from n down to 2 prints `4 1 1 0 3 0 0` for Example 2 instead of `6 1 1 0 3 0 0` (verified).
- **Testing only random companies.** They are flat, so the walk upwards looks fast, and the recursion looks safe. Test a chain.
- **Calling the recursion O(log n) deep.** That is true for a balanced tree. Nothing here says that the tree is balanced.

### Implementation mistakes

> [!MISTAKE] Reading the list forwards
> With `for (int i = 1; i < n; i++)`, each person passes on their count before it is complete. For Example 2, the program prints `2 1 1 0 2 0 0` (verified). The lists and the order are right, only the direction is wrong.

- **Forgetting the `+ 1`.** Then only zeros are passed on, and the program prints `0 0 0 0 0 0 0` (verified).
- **Printing the size of the team.** For Example 2 that gives `7 2 2 1 4 1 1` (verified). A person is not their own subordinate.
- **Arrays with n places.** The employees are numbered from 1. For Example 2 the program stops with an `ArrayIndexOutOfBoundsException` for index 7 (verified).
- **Reading a second line for n = 1.** With `readLine()` and a tokenizer, a missing line gives `null`. Reading n − 1 numbers avoids the question.

## 12. Pattern recognition

**The pattern:** collect results from the bottom of a tree to the top. Each node combines the finished results of its children. An array with parents before children, read backwards, replaces the recursion.

**Signals in the problem statement:**

- Everybody has exactly one boss, parent or folder, and there is one node at the top.
- The question is about "everything below", for every node.
- The answer of a node can be computed from the answers of its children.
- n is large and the depth is not limited.

**Related problems in this list:**

- [[cses-tree-matching|Tree Matching]]: the same way back, with a decision instead of a sum.
- [[cses-finding-a-centroid|Finding a Centroid]]: uses the sizes of the subtrees to find the middle of a tree.
- [[cses-tree-distances-ii|Tree Distances II]]: sizes from below, then answers passed on from above.
- [[cses-company-queries-i|Company Queries I]]: the same input, but questions about the bosses above.
- [[nc-count-good-nodes-in-tree|Count Good Nodes in Binary Tree]]: information passed from the top to the bottom.

**Takeaway:** when a node needs its children to be finished, write down an order with parents first, and read it backwards.

## 13. 60-second revision card

**Key insight:** the subordinates of v are its direct reports c, plus the subordinates of each c. So v gets `below[c] + 1` from each c.

**Invariant:** on the way back through the list, `below[v]` is final when v is taken, since all reports of v stand further right.

**Complexity:** O(n) time, O(n) space, no recursion.

**Code skeleton:**

```java title="Subordinates with a list read backwards"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] boss = new int[n + 1], first = new int[n + 1], next = new int[n + 1];
        for (int v = 2; v <= n; v++) {
            in.nextToken();
            boss[v] = (int) in.nval;
            next[v] = first[boss[v]];
            first[boss[v]] = v;
        }
        int[] order = new int[n], below = new int[n + 1];
        order[0] = 1;
        for (int i = 0, size = 1; i < n; i++) {
            for (int c = first[order[i]]; c != 0; c = next[c]) order[size++] = c;
        }
        for (int i = n - 1; i > 0; i--) below[boss[order[i]]] += below[order[i]] + 1;
        StringBuilder out = new StringBuilder();
        for (int v = 1; v <= n; v++) out.append(below[v]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- A boss may have a larger number: don't loop over the numbers.
- A chain is n levels deep: no recursion.
- `+ 1` for the person who passes the count on.
- n = 1 has no bosses to read.

**What to say in one breath:** "My subordinates are my direct reports and everybody below them. I list the company from the director down, so every boss stands before their reports. Then I go backwards, and each person adds their count plus one to the boss. That's linear, and it works for a chain of 200,000 people."
