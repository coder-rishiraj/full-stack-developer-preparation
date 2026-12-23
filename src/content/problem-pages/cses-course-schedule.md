---
problemId: cses-course-schedule
title: Course Schedule
source: cses
sourceUrl: https://cses.fi/problemset/task/1679
difficulty: easy
patterns: [graphs, topological-sort]
relatedLessons: [a8-topological-sorting, a8-cycle-detection, a8-graph-representation, a5-queue, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You have to finish n courses, numbered 1 to n. There are m requirements. The requirement `a b` says: finish course a before course b. Print all n courses in one line, in an order that breaks no requirement. If there is no such order, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

- Input: `5 3`, then the requirements `1 2`, `3 1`, `4 5`.
- Output: `3 4 1 5 2`
- Why: 3 stands before 1, 1 stands before 2, and 4 stands before 5. Other orders are right too, for example `4 5 3 1 2`.

**Example 2** (an extra example)

- Input: `6 6`, then the requirements `4 2`, `4 1`, `2 3`, `1 3`, `3 6`, `5 6`.
- Output: `4 5 2 1 3 6`
- Why: 4 stands before 2 and 1, both of these stand before 3, and 6 comes after 3 and after 5.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n.
- Any valid order that includes all the courses is accepted.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that a and b are different, and it does not promise that every requirement is given only once.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The method you need is short, and you use it again in every problem about things that depend on each other.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw Example 2 with arrows and write down an order by hand. Watch how you choose the next course.
3. Say a slow solution that is certainly right, and count its steps for the largest input.
4. Ask which part of the work your slow solution does again and again.
5. Write the code. Then test it with two courses that need each other.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Which courses can be the first one in the order? After you have taken one of them, which courses can be the next one?

> [!HINT] Hint 2: the kind of tool you need
> You do not need to know which requirements of a course are still open. A number per course is enough. Which numbers change when you take one course?

> [!HINT] Hint 3: almost the whole plan
> Count for each course how many requirements point to it. Put all courses with the count 0 into a queue. Take one out, print it, and subtract 1 from every course that waited for it. A course whose count becomes 0 joins the queue. If fewer than n courses came out at the end, there is no order.

**Check yourself before revealing the walkthrough**

- [ ] My program prints a valid order for both examples
- [ ] It reads `a b` as "a before b"
- [ ] It prints only `IMPOSSIBLE`, and no half order, if two courses need each other
- [ ] It handles a requirement such as `3 3`, and the same requirement given twice
- [ ] I can explain why courses that are left over prove that no order exists

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get pairs `a b`, and a must be finished before b. I print one order of all courses, or `IMPOSSIBLE`. Let me check the direction with the first example: `3 1` is given, and 3 stands before 1 in the output. So the first number of a pair comes first.

**Interviewer:** Right. People often mix that up.

**Me:** Must b come directly after a?

**Interviewer:** No. Only somewhere after it.

**Me:** If many orders are valid, does it matter which one I print? For example the smallest one?

**Interviewer:** Any valid one is fine.

**Me:** Can a course need itself, or can a pair be given twice? The statement doesn't rule it out.

**Interviewer:** Then your program should survive both.

**Me:** A course that needs itself can never be taken, so that's `IMPOSSIBLE`. A repeated pair changes nothing about the answer, but I have to watch my counts. Let me draw the second example, with an arrow from a to b.

```mermaid title="Example 2: an arrow goes from the earlier course to the later one"
flowchart LR
    A((4)) --> B((2))
    A --> C((1))
    B --> D((3))
    C --> D
    D --> F((6))
    E((5)) --> F
```

**Me:** No arrow points to 4 or 5, so one of them must be first. I take 4. Now nothing is in the way of 2 and 1 any more. After both, 3 is free, and after 3 and 5, 6 is free. When would I get stuck? If 1 needs 2 and 2 needs 1, neither can be first.

A picture of points with arrows is a **directed graph**. The courses are its **vertices** and the requirements are its **edges**. An order in which every edge goes from an earlier to a later vertex is called a **topological order**. A way along the arrows that comes back to its start is a **directed cycle**. More about graphs in memory is in [[a8-graph-representation|Graph Representation]].

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | Work of about n² is 10^10 steps, too slow. A method that calls itself can be nested 10^5 deep, so I avoid recursion. |
| 1 ≤ m ≤ 2 · 10^5 | On average a course has only 2 requirements. Lists are right, and a table of n · n entries is not. |
| `a b` means a before b | My arrow goes from a to b. |
| Any valid order is accepted | I can take whichever free course I like. |
| Time limit 1 s | 400,000 numbers come in, so I use `BufferedReader` and print once at the end. `Scanner` and one print call per number are slow. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| b comes anywhere after a | Only the relative order counts. |
| A requirement `a a` can appear | It must lead to `IMPOSSIBLE`. |
| A requirement can be repeated | If I count it twice, I must also remove it twice. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Each requirement is on a line of its own | I read line by line. |
| A space after the last course is fine | The checker compares numbers, not spaces. |

### Edge cases I will keep in mind

- One course that needs itself: `1 1` / `1 1`.
- A course that needs itself next to normal ones: `3 2` / `1 2` / `3 3`.
- Two courses that need each other: `2 2` / `1 2` / `2 1`.
- A circle that also blocks a course behind it: `5 5` / `5 1` / `1 2` / `2 3` / `3 2` / `3 4`.
- The same requirement twice: `2 2` / `2 1` / `2 1`.
- Courses without any requirement: `4 1` / `3 2`.
- A chain against the numbers: `4 3` / `4 3` / `3 2` / `2 1`.

## 4. Think out loud: from first idea to best solution

> "Trying all orders is out: ten courses already have 3.6 million of them. But I don't have to guess. A course without open requirements can be taken now, and taking it never hurts anybody. So I look for such a course, take it, and look again. That is right, and looking again and again is the slow part. Then I ask what changes when I take one course: only the courses that wait for it. So I keep a number per course, and update it."

### Approach 1: Look for a free course again and again (too slow)

#### What I say out loud

> "For every course I keep the list of courses it needs. To fill the next place, I go through the courses from 1 to n and take the first one that is not taken and needs nothing that is missing. If I go through all of them and find none, no order exists."

#### Intuition

This is how you would plan it on paper. You have the list of courses in front of you, and you ask for each one: can I take this now? You take the first yes and start again at the top.

Is it dangerous to take a free course too early? No. A course that comes early can only help the ones that wait for it. It cannot stand in anybody's way. This is why no backtracking is needed: a **greedy** choice, one that is never taken back, is enough.

#### Algorithm

1. For every course v, store the list of courses that must come before v.
2. For each of the n places: go through the courses 1 to n and find the first one that is not taken and whose list contains only taken courses.
3. If there is none, print `IMPOSSIBLE` and stop.
4. Otherwise mark it as taken and write it to the output.

#### Why it is correct

- **Only valid orders:** a course is written only when everything it needs is written already.
- **It finds an order if there is one:** suppose a valid order exists, and some courses are not taken yet. Look at the one among them that stands first in the valid order. Everything it needs stands before it there, so it is taken already. So this course is free, and the search finds a free course.
- **`IMPOSSIBLE` is right:** by the same argument, if no course is free, no valid order exists.

#### Dry run

Example 2. Each row fills one place.

| Place | Looked at | Why | Order after |
|---|---|---|---|
| 1 | 1, 2, 3, 4 | 1 and 2 need 4, 3 needs 2 and 1, and 4 needs nothing | 4 |
| 2 | 1 | needs 4, which is taken | 4 1 |
| 3 | 2 | needs 4, which is taken | 4 1 2 |
| 4 | 3 | needs 2 and 1, both taken | 4 1 2 3 |
| 5 | 5 | needs nothing | 4 1 2 3 5 |
| 6 | 6 | needs 3 and 5, both taken | 4 1 2 3 5 6 |

It prints `4 1 2 3 5 6`. For place 1 it looked at courses 1, 2 and 3 in vain.

#### Java code

```java title="Approach 1: look for a free course again and again (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> needs = new ArrayList<>();      // needs.get(v): what must come before v
        for (int i = 0; i <= n; i++) needs.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            needs.get(b).add(a);                            // a comes before b
        }

        boolean[] taken = new boolean[n + 1];
        StringBuilder out = new StringBuilder();
        for (int place = 1; place <= n; place++) {
            int course = firstReady(n, needs, taken);
            if (course == 0) {
                System.out.println("IMPOSSIBLE");
                return;
            }
            taken[course] = true;
            out.append(course).append(' ');
        }
        System.out.println(out);
    }

    /** The smallest course that is not taken and has no open requirement, or 0 if there is none. */
    static int firstReady(int n, List<List<Integer>> needs, boolean[] taken) {
        for (int v = 1; v <= n; v++) {
            if (!taken[v] && allTaken(needs.get(v), taken)) return v;
        }
        return 0;
    }

    static boolean allTaken(List<Integer> courses, boolean[] taken) {
        for (int c : courses) {
            if (!taken[c]) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n · (n + m)) in the worst case.** There are n places. For each place the search goes over up to n courses, and over up to all m entries of the lists.

The chain n → n − 1 → … → 1 is bad for it: the free course is always the last one it looks at. I counted the looks at courses and list entries: 1,000,999 for n = 1,000 and 4,001,999 for n = 2,000. Twice the size means four times the work. For n = 10^5 that is about 10^10 looks, far over the rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)**: the lists have m entries, and there is one mark per course.

#### The bridge to the next approach

> "Where does the time go? In the chain I ask course 1 on every round whether it is free. Its answer can't change until course 2 is taken. So I ask thousands of times and get the same no.
>
> When can the answer for a course change? Only when one of the courses it needs is taken. So the course that is taken could tell the ones that wait for it. For that I need the lists the other way round: not 'what does v need', but 'who waits for u'.
>
> And what does the waiting course have to remember? Not which courses are missing. How many are missing is enough. When this number becomes 0, the course is free, at exactly that moment. I don't have to search for free courses any more, I'm told about them. I collect them in a queue."

### Approach 2: Count the open requirements (Kahn's algorithm, recommended)

#### What I say out loud

> "For each course I count the requirements that point to it. The courses with the count 0 are free, and I put them into a queue. I take one out and write it down. Every course that waited for it has one open requirement less. If a count drops to 0, that course goes into the queue. At the end I compare: if I wrote down n courses, this is the order. If not, there is a cycle."

#### Intuition

The number of arrows that point to a vertex is called its **in-degree**. A course with in-degree 0 needs nothing.

Taking a course is like removing it from the picture, together with all arrows that start at it. The arrows are the open requirements. When arrows disappear, other courses lose their last one and become free.

```text
Example 2, the numbers are the open requirements

course       1  2  3  4  5  6
start        1  1  2  0  0  2     free: 4 5
take 4       0  0  2  -  0  2     1 and 2 lose an arrow
take 5       0  0  2  -  -  1     6 loses an arrow
take 2       0  -  1  -  -  1     3 loses an arrow
take 1       -  -  0  -  -  1     3 loses its last one
take 3       -  -  -  -  -  0     6 loses its last one
take 6       -  -  -  -  -  -     nothing left
```

Notice course 3. It loses two arrows at two different moments, and only the second one makes it free. Each arrow is removed exactly once, so the whole picture needs m updates and not more.

This method is known as **[[a8-topological-sorting|Kahn's algorithm]]**. The [[a5-queue|queue]] only collects free courses. Their order in it does not matter, so a stack would be right as well.

#### Algorithm

1. For each requirement `a b`: add b to the list of a, and add 1 to `open[b]`.
2. Put every course with `open` = 0 into the queue.
3. While the queue is not empty: remove a course u, write it down, and count it. For every v in the list of u, subtract 1 from `open[v]`. If it is 0 now, add v to the queue.
4. If n courses were written, print them. Otherwise print `IMPOSSIBLE`.

#### Why it is correct

**Invariant:** `open[v]` is the number of requirements `a v` for which a has not been written yet.

It holds at the start, when nothing is written. When u is written, exactly the requirements that start at u are settled, and each of them lowers one count by 1. A requirement that is given twice is counted twice and removed twice.

- **Only valid orders:** a course joins the queue when its count is 0. So everything it needs has been written before. No course is written twice, because its count reaches 0 only once.
- **Leftover courses prove that there is no order.** Suppose the queue is empty and some courses are left. Take any leftover course. Its count is not 0, so it needs another leftover course. That one is not free either, so it needs a leftover course too, and so on. We can go backwards like this for ever, but there are only finitely many courses. So some course must come up a second time. The part between its two appearances is a cycle: each course on it must come before the next one, and the last before the first. No order can do that.
- **Not every leftover course is on the cycle.** Some are only behind it. In the picture below, 4 is left over because it waits for 3, although nothing leads from 4 back to 3.

```mermaid title="Requirements 5 1, 1 2, 2 3, 3 2, 3 4: what is left after Kahn's algorithm"
flowchart LR
    E["5: written"] --> A["1: written"]
    A --> B["2: left over, on the cycle"]
    B --> C["3: left over, on the cycle"]
    C --> B
    C --> D["4: left over, behind the cycle"]
```

**The 20-second version to say to the interviewer:**

> "A course is written when its count of open requirements is 0, so everything it needs is already there. If courses are left at the end, each of them needs another leftover one. If I keep going backwards among them, some course must repeat, and that is a cycle. So a full output is a valid order, and a short one proves that none exists. Every course and every requirement is handled once: O(n + m)."

#### Dry run

Example 2. At the start `open` is `[1, 1, 2, 0, 0, 2]` for the courses 1 to 6, and the queue is 4, 5.

| Taken out u | What changes and why | Queue after | Written so far |
|---|---|---|---|
| 4 | `open[2]` 1 → 0, add 2; `open[1]` 1 → 0, add 1 | 5, 2, 1 | 4 |
| 5 | `open[6]` 2 → 1, still waits for 3 | 2, 1 | 4 5 |
| 2 | `open[3]` 2 → 1, still waits for 1 | 1 | 4 5 2 |
| 1 | `open[3]` 1 → 0, add 3 | 3 | 4 5 2 1 |
| 3 | `open[6]` 1 → 0, add 6 | 6 | 4 5 2 1 3 |
| 6 | nobody waits for 6 | empty | 4 5 2 1 3 6 |

Six courses were written and n is 6, so it prints `4 5 2 1 3 6`.

Now the example with the cycle, `5 5` / `5 1` / `1 2` / `2 3` / `3 2` / `3 4`. At the start `open` is `[1, 2, 1, 1, 0]`.

| Taken out u | What changes and why | Queue after | Written so far |
|---|---|---|---|
| 5 | `open[1]` 1 → 0, add 1 | 1 | 5 |
| 1 | `open[2]` 2 → 1, still waits for 3 | empty | 5 1 |

The queue is empty, but only 2 of 5 courses are written. `open` is `[0, 1, 1, 1, 0]`. It prints `IMPOSSIBLE`.

#### Java code

```java title="Approach 2: count the open requirements (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();       // next.get(a): courses that wait for a
        int[] open = new int[n + 1];                        // open requirements of each course
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);                             // a comes before b
            open[b]++;
        }

        ArrayDeque<Integer> ready = new ArrayDeque<>();     // nothing open, not taken yet
        for (int v = 1; v <= n; v++) {
            if (open[v] == 0) ready.add(v);
        }
        StringBuilder out = new StringBuilder();
        int taken = 0;
        while (!ready.isEmpty()) {
            int u = ready.remove();
            out.append(u).append(' ');
            taken++;
            for (int v : next.get(u)) {
                if (--open[v] == 0) ready.add(v);           // u was the last thing v waited for
            }
        }
        System.out.println(taken == n ? out.toString() : "IMPOSSIBLE");
    }
}
```

The course is written into `out` at once, but `out` is only printed when the count is right.

#### Time complexity

**O(n + m).** Reading the input fills m list entries. Each course enters the queue at most once and leaves it at most once. When it leaves, its list is read once. All lists together have m entries. So there are at most 10^5 queue steps and 2 · 10^5 subtractions, a few milliseconds at a rough 10^8 simple steps per second. Reading the input costs more than that.

#### Space complexity

**O(n + m)**: m list entries, one count per course, and up to n courses in the queue. The output text has up to about 600,000 characters. That is the answer and not extra memory.

#### The bridge to the next approach

> "This is linear, and I would stop here. But there is a second linear way that looks at the problem from the other end. Kahn asks: who can be first? I can also ask: who can be last? A course that nobody waits for can be last. To find one, I follow the arrows until I can't go on. That is a depth-first search, and it needs no counts."

### Alternative: Fill the order from the back with a depth-first search

This is also O(n + m). It is worth knowing, because the same search finds the cycle itself, and because other algorithms build on it.

#### What I say out loud

> "I start at a course and follow the arrows as deep as I can. A course that has nothing left after it goes to the last free place. Then I go one step back. So every course is placed in front of everything that must come after it. If I run into a course that is still on my current path, I have found a cycle."

#### Intuition

**Depth-first search** goes from a vertex to the next one, and on from there, until it cannot continue. Then it goes one step back and tries the next arrow. A vertex is **finished** when all its arrows have been followed. At that moment everything that must come after it is finished too. So the vertices finish in the opposite of the order we want. This is called **postorder**.

Each course is in one of three states, often called colours:

- **new**: not visited yet.
- **on the path**: the search has entered it and is still working behind it.
- **done**: finished, and placed in the order.

An arrow to a *done* course is harmless. It stands in the order already, further back. An arrow to a course *on the path* closes a cycle. That is why two states, visited or not, are not enough. [[a8-cycle-detection|Cycle Detection]] looks at this in detail, and [[cses-round-trip-ii|Round Trip II]] uses it to print the cycle.

The path can be 10^5 courses long. A method that calls itself that often can run out of call stack in Java, so the code keeps the path in an array of its own. `tried[u]` remembers how many arrows of u have been used, so that the search can continue there when it comes back.

#### Algorithm

1. All courses are new. The free place is behind the last one.
2. For each course s that is new: put s on the path.
3. Look at the last course u of the path. If it has an unused arrow to v:
   - v is on the path: print `IMPOSSIBLE` and stop.
   - v is new: put v on the path.
   - v is done: nothing to do.
4. If u has no unused arrow, u is done. Write it to the last free place and take it off the path.
5. Repeat steps 3 and 4 until the path is empty.

#### Why it is correct

- **Only valid orders:** take a requirement `a b`. When the arrow from a to b is looked at, b is not on the path, or the program would have stopped. If b is done, it has its place already. If b is new, it is entered now and finished before the search returns to a. In both cases b is placed before a is placed. The places are filled from the back, so a stands in front of b.
- **`IMPOSSIBLE` is right:** the path from v to u consists of arrows. Together with the arrow from u to v they form a cycle.
- **Every cycle is found:** take the first course w of a cycle that the search enters. All others on the cycle are new at that time, so the search visits them before w is done. The one in front of w is among them. Its arrow to w finds w on the path.

#### Dry run

Example 2, in the order of the starts.

| Start | Path at its longest | What happens | Order (last places filled) |
|---|---|---|---|
| 1 | 1 3 6 | 6, then 3, then 1 are done | _ _ _ 1 3 6 |
| 2 | 2 | 3 is done already, so 2 is done | _ _ 2 1 3 6 |
| 3 | | not new, skip | _ _ 2 1 3 6 |
| 4 | 4 | 2 and 1 are done, so 4 is done | _ 4 2 1 3 6 |
| 5 | 5 | 6 is done, so 5 is done | 5 4 2 1 3 6 |
| 6 | | not new, skip | 5 4 2 1 3 6 |

It prints `5 4 2 1 3 6`, another valid order. With the cycle example, the path grows to 1, 2, 3. The first arrow of 3 leads to 2, which is on the path. It prints `IMPOSSIBLE`.

#### Java code

```java title="Alternative: depth-first search, filled from the back"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static final int NEW = 0, ON_PATH = 1, DONE = 2;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);                             // a comes before b
        }

        int[] state = new int[n + 1];
        int[] tried = new int[n + 1];                       // how many entries of next.get(u) are used
        int[] path = new int[n];                            // our own stack: the current path
        int[] order = new int[n];
        int free = n;                                       // order[free..n-1] is filled
        for (int s = 1; s <= n; s++) {
            if (state[s] != NEW) continue;
            int size = 0;
            path[size++] = s;
            state[s] = ON_PATH;
            while (size > 0) {
                int u = path[size - 1];
                if (tried[u] < next.get(u).size()) {
                    int v = next.get(u).get(tried[u]++);
                    if (state[v] == ON_PATH) {              // v is waiting for u, and u for v
                        System.out.println("IMPOSSIBLE");
                        return;
                    }
                    if (state[v] == NEW) {
                        state[v] = ON_PATH;
                        path[size++] = v;
                    }
                } else {                                    // everything after u is in the order
                    state[u] = DONE;
                    order[--free] = u;                      // the last free place, so no reversing
                    size--;
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int course : order) out.append(course).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n + m).** Each course is put on the path once and taken off once. `tried[u]` only grows, so each arrow is used once.

#### Space complexity

**O(n + m)**: the lists, and four arrays with one entry per course. No recursion, so the call stack stays small. The path array can hold up to n courses, which a chain with n = 10^5 really needs.

## 5. Comparison table

n = courses, m = requirements. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look for a free course again and again | O(n · (n + m)) | O(n · (n + m)), about 10^10 for a chain | O(n + m) |
| 2. Count the open requirements (Kahn) | O(n + m) | O(n + m) | O(n + m) |
| Alternative: depth-first search | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look for a free course again and again | Needs no idea; easy to believe | Asks the same question thousands of times | As a first step in the interview, or for tests |
| 2. Count the open requirements (Kahn) | Short, no recursion; shows which courses are blocked | Does not show the cycle itself | The answer |
| Alternative: depth-first search | Finds the cycle; needs no counts | Three states and an own stack are easy to get wrong | When you must print the cycle, or need the finishing order |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is linear and has no recursion, and its proof fits into a few sentences.

**Is it optimal?** Up to a constant factor, yes. In the worst case a correct program must read essentially every requirement, because the one it skips could turn a valid order into a wrong one. Writing n courses takes n steps too. So Ω(n + m) is a lower bound.

**When another one is better in practice:** if the user asks *why* it is impossible, a cycle is a better answer than one word. The depth-first search has it in its path.

**Where to stop:** when the count at the end is checked. Storing the lists in one `int` array would save memory, but it does not change the order of growth.

## 7. Interview script: code it and test it

### What I say while coding

> "`next.get(a)` holds the courses that wait for a. The pair `a b` means a before b, so I add b to the list of a and increase the count of b. Both lines must use the same direction."

> "All courses with the count 0 go into the queue, not only the first one. Courses without any requirement are among them."

> "I write `--open[v] == 0`. So a course is added at the moment it loses its last open requirement, and only once."

> "I must not print while the queue runs. If there is a cycle, half an order would already be on the screen."

> "The comparison with n at the end is the whole cycle check."

### Testing out loud

**Example 1 (normal case):** `open` is `[1, 1, 0, 0, 1]`. The queue starts with 3, 4. 3 frees 1, 4 frees 5, 1 frees 2. It prints `3 4 1 5 2`. This is also the output in the statement.

**One course that needs itself:** `1 1` / `1 1`. `open[1]` is 1, so the queue is empty from the start. 0 of 1 courses are written, so `IMPOSSIBLE`. Correct.

**A course that needs itself next to normal ones:** `3 2` / `1 2` / `3 3`. It writes 1 and 2. Course 3 keeps the count 1. 2 of 3, so `IMPOSSIBLE`. Correct.

**Two courses that need each other:** `2 2` / `1 2` / `2 1`. Both counts are 1. Nothing is free, so `IMPOSSIBLE`. Correct.

**A circle with a course behind it:** traced above. 2 of 5, so `IMPOSSIBLE`. Correct.

**The same requirement twice:** `2 2` / `2 1` / `2 1`. `open[1]` is 2. When 2 is taken out, the list of 2 is `[1, 1]`, so the count goes 2 → 1 → 0, and 1 is added once. It prints `2 1`. Correct.

**Courses without any requirement:** `4 1` / `3 2`. The queue starts with 1, 3, 4. After 3, course 2 is added. It prints `1 3 4 2`. Correct.

**A chain against the numbers:** `4 3` / `4 3` / `3 2` / `2 1`. Only 4 is free, and each course frees the next one. It prints `4 3 2 1`. Correct.

**Official tests:** all approaches give right answers for the 8 CSES tests stored with this site. These are the small ones. My own largest tests for the two linear programs have 10^5 courses and up to 2 · 10^5 requirements: chains in both directions, a ring, and random inputs with and without a cycle.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Direction of a pair, any order, course that needs itself, repeated pair |
| Slow idea | 5 min | Take a free course, why this is safe, why the search is slow |
| Kahn's algorithm | 7 min | Counts, queue, what leftover courses mean |
| Code | 9 min | Lists, counts, loop, check at the end |
| Trace | 5 min | Example 2 and the cycle example |
| Challenges and follow-ups | 13 min | Proof, printing the cycle, smallest order, terms |
| Reserve | 2 min | |

**Where the time should go:** into the reason why leftover courses mean that no order exists. The code is short, and the proof is what the interviewer asks for.

**If you get stuck:**

1. Do the example by hand and say why you may take the next course. "Nothing is missing" is the whole idea.
2. Offer the slow version. It is correct, and the way to the fast one is a question about repeated work.
3. If the result is always `IMPOSSIBLE`, check that the lists and the counts use the same direction.

## 9. Interviewer challenges

### About the proof

#### Are all leftover courses part of a cycle?

**What they are testing:** whether you know exactly what the count at the end says.

**How to reason:** take the small example where one course stands behind a cycle. Does anything lead back from it?

**What I say:** "No. Each leftover course is on a cycle or can be reached from one. In `5 1, 1 2, 2 3, 3 2, 3 4`, courses 2 and 3 form the cycle. Course 4 is left over too, because it waits for 3. So I may say 'these courses are blocked', but not 'these courses form a cycle'."

**Nuance:** to get a real cycle, start at any leftover course and go backwards to a leftover course it needs. The first course that repeats closes a cycle.

#### Why is it safe to take any free course? Couldn't a different choice save the order?

**What they are testing:** whether you can justify a greedy step.

**How to reason:** ask what taking a course can destroy. It only removes arrows.

**What I say:** "Taking a free course only removes requirements. A course that was free before is still free afterwards. So no choice can block something that was possible. The choice changes which order I get, not whether I get one."

**Nuance:** this changes if each course has a cost or a deadline. Then the order of the free courses matters.

### About the code

#### What if a requirement appears twice? Don't you need a set?

**What they are testing:** whether your counts and your lists agree with each other.

**How to reason:** follow one pair through the program, once in the reading loop and once in the main loop.

**What I say:** "No set is needed. The pair adds 1 to the count twice, and it puts b into the list of a twice. When a is taken, the count goes down twice. So it still becomes 0 exactly once."

**Nuance:** a mix is dangerous. If the lists were sets but the counter counted every line, the count would never reach 0, and the program would report a cycle that isn't there.

#### Would a stack or a priority queue work instead of the queue?

**What they are testing:** which property of the queue you use.

**How to reason:** look at the proof. Does it use the order in which free courses are taken?

**What I say:** "Yes, both work. The proof only needs that every course in the container is free. A stack gives another valid order in the same time. A priority queue gives the smallest order in dictionary order, but then each step costs O(log n)."

**Nuance:** so I should not claim that the queue does a [[a8-bfs|breadth-first search]] for distances here. It only holds waiting work.

## 10. Follow-up questions the interviewer might ask

**"Print the smallest valid order in dictionary order."**
Use a priority queue instead of the queue, so the smallest free course is taken next. Time O(n log n + m), space O(n + m). A related but different question is asked in [[cses-course-schedule-ii|Course Schedule II (CSES)]].

**"You can take any number of courses per term. How many terms do you need?"**
Work through the queue in rounds. Everything that is free at the start of a term is taken in this term. The number of rounds is the number of courses on the longest chain. O(n + m) time and space. [[cses-longest-flight-route|Longest Flight Route]] computes such a longest chain.

**"If it's impossible, show me the reason."**
Print a cycle. The alternative above has it on its path: from v to the end of the path, and back to v. O(n + m). This is [[cses-round-trip-ii|Round Trip II]].

**"Is the order unique?"**
Yes exactly when the queue never holds more than one course. If it holds two at some moment, either can come first. The check costs nothing extra.

**"New requirements arrive one at a time, and you must say after each one whether an order still exists."**
The easy way starts again for each one: O(n + m) per requirement. If all requirements are known in advance and you only want the first one that breaks everything, use binary search on their number: a longer list never becomes possible again. O((n + m) log m) time and O(n + m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading `a b` as "b before a".** Example 1 then gives `2 5 1 4 3`, which is wrong for every requirement (verified). The program still answers `IMPOSSIBLE` correctly, because a cycle stays a cycle when you turn all arrows round. So a test with `IMPOSSIBLE` does not find this bug.
- **Thinking that all leftover courses are on a cycle.** They can also be behind one.
- **Printing courses in the order in which a depth-first search enters them.** Example 2 then gives `1 3 6 2 4 5`, with 1 before 4 (verified). The finishing order counts, and it must be turned round.

### Implementation mistakes

> [!MISTAKE] Forgetting to compare with n at the end
> Without the check, the cycle example prints `5 1` and looks like an answer (verified). The loop ends normally in both cases. Only the number of courses tells them apart.

- **Turning only one of the two lines round.** If the list uses b → a, but the count is increased for b, Example 1 prints `IMPOSSIBLE` (verified).
- **Forgetting courses without requirements.** They never appear in a pair, but they must be printed. The start of the queue must go over all n courses, not over the pairs.
- **Two states instead of three in the depth-first search.** If every visited course counts as a cycle, Example 2 prints `IMPOSSIBLE`, because 2 leads to 3, which is done (verified).
- **Recursion.** With a chain of 10^5 courses, the calls are nested 10^5 deep. This can end in a `StackOverflowError`.

## 12. Pattern recognition

**The pattern:** things depend on each other, and you need an order in which every thing comes after what it needs. Count what is open, take what is free, update the neighbours.

**Signals in the problem statement:**

- "a must be done before b", "requires", "depends on".
- "Find an order", or "is it possible at all?"
- Arrows with one direction, and a cycle would be a contradiction.
- n and m around 10^5, so the solution must be close to linear.

**Related problems in this list:**

- [[nc-course-schedule-ii|Course Schedule II]]: the same task on LeetCode. There the pair is written the other way round.
- [[nc-course-schedule|Course Schedule (LeetCode)]]: only yes or no is asked.
- [[cses-round-trip-ii|Round Trip II]]: print the cycle instead of the order.
- [[cses-game-routes|Game Routes]]: use the order to count ways.
- [[nc-alien-dictionary|Alien Dictionary]]: the requirements are hidden in a list of words.

**Takeaway:** don't search for the next free thing. Let each finished thing tell the ones that wait for it.

## 13. 60-second revision card

**Key insight:** taking a course only changes the courses that wait for it. A counter per course shows when it becomes free.

**Invariant:** `open[v]` is the number of requirements of v whose course has not been written yet.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Course Schedule with Kahn's algorithm"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        List<List<Integer>> next = new ArrayList<>();
        int[] open = new int[n + 1];
        for (int i = 0; i <= n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = Integer.parseInt(st.nextToken()), b = Integer.parseInt(st.nextToken());
            next.get(a).add(b);
            open[b]++;
        }
        ArrayDeque<Integer> ready = new ArrayDeque<>();
        for (int v = 1; v <= n; v++) if (open[v] == 0) ready.add(v);
        StringBuilder out = new StringBuilder();
        int taken = 0;
        while (!ready.isEmpty()) {
            int u = ready.remove();
            out.append(u).append(' ');
            taken++;
            for (int v : next.get(u)) if (--open[v] == 0) ready.add(v);
        }
        System.out.println(taken == n ? out.toString() : "IMPOSSIBLE");
    }
}
```

**Main traps:**

- `a b` is a before b: the arrow goes from a to b, and the count of b goes up.
- All courses with the count 0 go into the queue at the start.
- Compare the number of written courses with n, and print only then.
- Leftover courses are on a cycle or behind one.
- No recursion for 10^5 courses.

**What to say in one breath:** "I count the open requirements of each course and put the free ones into a queue. Each course I take lowers the counts of those that wait for it, and a count of 0 makes a course free. If all n came out, that is the order. If not, the leftover ones each need another leftover one, so there is a cycle. O(n + m)."
