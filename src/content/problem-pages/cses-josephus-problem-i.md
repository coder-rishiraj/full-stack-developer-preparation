---
problemId: cses-josephus-problem-i
title: Josephus Problem I
source: cses
sourceUrl: https://cses.fi/problemset/task/2162
difficulty: easy
patterns: [sorting-searching, queue, linked-list, simulation]
relatedLessons: [a5-queue, a4-singly-linked-lists, a1-arraylist, a1-time-complexity]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

n children stand in a circle. They are numbered 1, 2, …, n in the order in which they stand. We go around the circle again and again: one child is skipped, the next one leaves, one is skipped, the next one leaves. After the last child of the row comes the first one who is still there. This goes on until nobody is left. Print the numbers in the order in which the children leave.

**Example 1** (the CSES example)

- Input: `7`
- Output: `2 4 6 1 5 3 7`
- Why: the first time around, 2, 4 and 6 leave. Child 7 is skipped, so child 1 is the next to leave. Then 3 is skipped and 5 leaves, 7 is skipped and 3 leaves. Child 7 is the last one.

**Example 2** (an extra example)

- Input: `8`
- Output: `2 4 6 8 3 7 5 1`
- Why: this time child 8 leaves at the end of the first time around, so child 1 is skipped again, and 3 leaves.

**What the problem statement guarantees**

- The input is one integer n with 1 ≤ n ≤ 2 · 10^5.
- The output is n integers: the order of leaving.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Write the numbers 1 to 7 in a circle on paper. Cross out every second one until none is left, and compare with Example 1.
2. Do the same with 8 numbers. Watch what happens at the place where the end meets the beginning.
3. Set a timer for 20 minutes and write a program.
4. Before you run it, estimate how many steps it takes for n = 200,000. Count everything the library does for you, too.

> [!HINT] Hint 1: a small nudge
> Crossing out on paper costs one stroke. What does it cost in the data structure you chose? Do other elements have to move, or do you walk past places that are already empty?

> [!HINT] Hint 2: the kind of tool you need
> Write down only the children who are still there, and begin with the one whose turn is next. After a child is skipped, where does it belong in this line? You need a structure that is cheap at both ends.

> [!HINT] Hint 3: almost the whole plan
> Put all children into a queue in the order 1 to n. Repeat until the queue is empty: take the first child and put it back at the end (skipped), then take the next child and print it (removed). With one child left, the first step takes it out and puts it back, so the second step still finds it.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2 4 6 1 5 3 7` for 7 and `2 4 6 8 3 7 5 1` for 8
- [ ] It prints `1` for n = 1 and does not stop with an error
- [ ] I can say how many steps one removal costs, including the work inside library methods
- [ ] I can say how many steps the whole program takes for n = 200,000

## 3. Interview script: understand the problem (≈2 min)

**Me:** The children stand in a circle, 1 to n. Every other child leaves. Who is first to leave, child 1 or child 2?

**Interviewer:** Look at the example.

**Me:** For n = 7 the output starts with 2, so child 1 is skipped first. Then 4 and 6 leave. Now child 7 is skipped, and the circle continues with 1. Child 1 leaves, although it was skipped before.

**Interviewer:** Right. The skipping doesn't start again at child 1.

**Me:** So the rhythm "skip, remove" runs on over the end of the row. That's the point where I could make a mistake: with 7 children the first time around ends with a skip, with 8 children it ends with a removal. Let me finish by hand: 3, 5 and 7 are left, and it's 3's turn. Skip 3, remove 5, skip 7, remove 3. Now only 7 is left. It is skipped, and then it's the next one, so it leaves.

**Interviewer:** Good. And how large can n be?

**Me:** That was my next question.

**Interviewer:** 200,000, with one second.

**Me:** So n² would be 4 · 10^10 steps. That's too many for a loop in Java. Each removal should cost a fixed amount, or log n at most. And I print 200,000 numbers on one line, so I collect the output and print it once.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A method with n² steps is in danger. Playing the game itself is fine if one turn is cheap: there are only n removals. |
| All n numbers are printed | The order as a whole is the answer. A formula for the last child alone would not help. |
| Time limit 1 s, memory limit 512 MB | Memory is no concern: even n objects take only a few megabytes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Child 1 is skipped first, child 2 leaves first | The loop does "skip", then "remove". |
| The rhythm goes on across the end of the row | "Skip or remove" is a state that lives longer than one time around. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The last child is also printed | The statement says "until there are no children left", and the example prints all 7. |
| Numbers on one line, separated by spaces | As in the example. A space at the end of the line does no harm on CSES. |

### Edge cases I will keep in mind

- n = 1: the only child is skipped and then removed.
- n = 2: the smallest circle in which someone else leaves first.
- Even n, such as 8: the first time around ends with a removal, so child 1 is skipped again.
- Odd n, such as 7: the first time around ends with a skip, so child 1 leaves next.
- n = 200,000: the time limit.

## 4. Think out loud: from first idea to best solution

> "I play the game exactly as described. The first version uses a list and removes from its middle. It is right, but each removal moves many elements. Then I leave everyone in place and mark who is gone. That's fast enough already, but I walk past the empty places again and again. A queue holds only the children who are still there, in the order of their turns. And if I want no movement at all, I link each child to its right neighbour."

### Approach 1: Remove from a list (too slow)

For n = 200,000 this took about 1.4 s here, over the limit of 1 s.

#### What I say out loud

> "I keep the children in an ArrayList and remember the index of the one who is skipped next. The next index is the one to remove. After the removal, everyone behind it moves one place forward. So the same index then holds the child to skip. That's easy to write. The price is hidden in `remove`: it moves all elements behind the gap."

#### Intuition

The list always holds the circle as it is now, cut open between the largest and the smallest number. If we run over the end, we continue at index 0. The remainder operator `%` does that: `(at + 1) % size`.

```text
index      0  1  2  3  4  5  6
circle     1  2  3  4  5  6  7      skip index 0, remove index 1
               x
circle     1  3  4  5  6  7         3 slid into index 1: it is skipped next
```

Notice that `at` stays at 1. The list moved, not the index.

#### Algorithm

1. Fill a list with 1 to n. Set `at = 0`, the index of the child to skip.
2. While the list is not empty: set `at = (at + 1) % size`, remove the element at `at` and add it to the output.

#### Why it is correct

**Invariant:** at the start of each turn, `at` is the index of the child to skip, or `at` equals the size of the list, which means index 0.

- The child after the skipped one is at `at + 1`. The remainder brings it back into the list.
- After the removal, the next child has slid into index `at`. If the removed child was the last in the list, `at` is now equal to the size. Then `(at + 1) % size` is index 1 (or 0 if one child is left). That is right, because child 0 is skipped.
- Every turn removes one child, so after n turns all are printed once.

#### Dry run

n = 7. States printed by the code.

| circle | at before | at after `+1` and `%` | Removed |
|---|---|---|---|
| 1 2 3 4 5 6 7 | 0 | 1 | 2 |
| 1 3 4 5 6 7 | 1 | 2 | 4 |
| 1 3 5 6 7 | 2 | 3 | 6 |
| 1 3 5 7 | 3 | 0 | 1: 7 was skipped, and the circle continues at the front |
| 3 5 7 | 0 | 1 | 5 |
| 3 7 | 1 | 0 | 3 |
| 7 | 0 | 0 | 7 |

Prints `2 4 6 1 5 3 7`.

#### Java code

```java title="Approach 1: remove from a list (O(n²), only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        List<Integer> circle = new ArrayList<>();
        for (int child = 1; child <= n; child++) {
            circle.add(child);
        }
        StringBuilder out = new StringBuilder();
        int at = 0;                              // index of the child who is skipped next
        while (!circle.isEmpty()) {
            at = (at + 1) % circle.size();       // the one after the skipped child, around the end
            out.append(circle.remove(at)).append(' ');   // everyone behind moves one place forward
        }
        System.out.println(out);
    }
}
```

`circle.remove(at)` with an `int` removes by index and returns the child. With an `Integer` variable, Java would choose the other method, which removes by value and returns `true` or `false`. (See [[a1-arraylist|ArrayList]].)

#### Time complexity

**O(n²)**. There are n removals, and each one moves everyone behind the gap. Look at one time around with m children. The removals happen at index 1, 2, 3, …, and they move m − 2, m − 4, m − 6, … elements, m²/4 together. The next time around has half as many children, so it costs a quarter of that. The sum 1 + 1/4 + 1/16 + … is 4/3, which gives about **n²/3** moves. A counter confirms it: 13,333,134,736 moves for n = 200,000.

These moves are copies of whole memory blocks (`System.arraycopy`), and they run much faster than 10^8 per second. That is why I measured instead of guessing. The whole program took 1.4 s for n = 200,000 (median of five runs, OpenJDK 17 on a laptop that was busy with other work). That is close to the limit, but on the wrong side of it.

#### Space complexity

**O(n)**: the list with n `Integer` objects. The output text is not counted.

#### The bridge to the next approach

> "I do 13 billion moves to remove 200,000 children. The moves have one purpose: closing the gap. Do I need the gap closed? On paper I don't push the numbers together, I cross one out and walk past it later. So I leave everyone in place and remember who is gone. Then a removal costs one write."

### Approach 2: Mark the children who left, and keep walking

#### What I say out loud

> "An array of flags says who is gone. I walk 1, 2, …, n, and back to 1. If the child is gone, I walk past. Otherwise it's a turn, and the turns alternate: skip, remove, skip, remove. It costs extra steps on empty places. But every time around removes half of the children, so I only go around about log n times."

#### Intuition

The numbers never move, so the place of child c is always c. The only state besides the flags is whose turn it is: `skip` says whether the next child who is still here is skipped or removed.

```text
n = 7     1  2  3  4  5  6  7       turns
1st lap   s  R  s  R  s  R  s       ends with a skip
2nd lap   R  .  s  .  R  .  s       . is an empty place: no turn
3rd lap   .  .  R  .  .  .  s
4th lap   .  .  .  .  .  .  R       six steps on empty places
```

`s` is skipped, `R` is removed. Read the row of letters without the dots: s R s R s R s R s R … The rhythm never breaks, not even at the end of a line.

#### Algorithm

1. All flags are false, `skip = true`, `child = 1`.
2. While children are left: if `child` is still here, remove it if `skip` is false, and turn `skip` around. In every case go to the next child, from n back to 1.

#### Why it is correct

**Invariant:** `skip` is true exactly if the last turn was a removal, or if there was no turn yet.

It changes only when a child who is still here is visited. So these children, in the order of the circle, are treated as skip, remove, skip, remove. That is the rule of the game. The loop ends when everyone has been printed.

#### Dry run

n = 7. One row per lap, states printed by the code.

| Lap | Visited: skipped | Visited: removed | Empty places passed | left after | skip after |
|---|---|---|---|---|---|
| 1 | 1, 3, 5, 7 | 2, 4, 6 | none | 4 | false |
| 2 | 3, 7 | 1, 5 | 2, 4, 6 | 2 | false |
| 3 | 7 | 3 | 1, 2, 4, 5, 6 | 1 | false |
| 4 | none | 7 | 1 to 6 | 0 | true |

Prints `2 4 6 1 5 3 7`. That is 28 steps for 7 children. In the last lap, 6 of the 7 steps find nobody.

#### Java code

```java title="Approach 2: mark the children who left, and keep walking"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        boolean[] gone = new boolean[n + 1];     // gone[c]: child c has left the circle
        StringBuilder out = new StringBuilder();
        boolean skip = true;                     // the next child still here is skipped
        int left = n;
        int child = 1;
        while (left > 0) {
            if (!gone[child]) {
                if (!skip) {
                    gone[child] = true;
                    out.append(child).append(' ');
                    left--;
                }
                skip = !skip;                    // only children still here take turns
            }
            child = child == n ? 1 : child + 1;  // walk on, from n back to 1
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n log n).** A lap has n steps. If m children are left at its start, their turns alternate, so at least half of them, rounded down, leave in this lap. After about log₂ n laps one child is left, and it needs at most two more laps. For n = 200,000 I counted 3,737,857 steps, about 18.7 laps. That is far below the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n)**: one `boolean` per child.

#### The bridge to the next approach

> "This passes. But in the last laps I walk 200,000 steps to find a few children. And it only works because every lap removes half of the children. The wasted work is visiting empty places. I'd like a structure that holds only the children who are still here. And I never look into the middle of it: I always need the next child, and a skipped child won't be needed until everyone else had a turn. First in, first out. That's a queue."

### Approach 3: A queue (recommended)

#### What I say out loud

> "The queue holds the children who are still here, in the order of their next turn. The front child is skipped, so it goes to the back. The new front child is removed. That's two lines. Each removal costs three queue operations, so the whole game is linear."

#### Intuition

A [[a5-queue|queue]] gives back its elements in the order in which they were added. Think of the circle as a line that starts at the child whose turn it is. A skipped child will only have another turn after everyone else, so its place is the end of the line. This turns the circle instead of walking around it.

```text
front                     back
1  2  3  4  5  6  7               1 is skipped: it goes to the back
2  3  4  5  6  7  1               2 is at the front: it leaves
3  4  5  6  7  1                  next turn: 3 is skipped
```

Notice that no index and no `%` is needed. The point where the end meets the beginning has disappeared.

#### Algorithm

1. Add 1 to n to a queue.
2. While the queue is not empty: take the front child and add it at the back. Then take the front child and print it.

#### Why it is correct

**Invariant:** at the start of each turn, the queue holds exactly the children who are still in the circle. They stand in the order of the circle, beginning with the one who is skipped next.

- At the start this is 1, 2, …, n, and child 1 is skipped first.
- Let the queue be a, b, c, …. By the rule, a is skipped and b leaves, and then it's c's turn. After the two steps the queue is c, …, a. That is the circle without b, beginning at c. So the invariant holds again.
- With one child a, the first step takes a out and puts it back. The second step removes a. The queue is never empty when something is taken from it.
- Every turn prints one child, so after n turns the queue is empty and everyone has been printed once.

**The 20-second version to say to the interviewer:**

> "The queue is the circle, cut open at the child whose turn is next. Skipping means moving from the front to the back, removing means taking from the front. After each pair of steps the queue again starts with the next child to skip. There are n removals and n skips, all O(1) amortized, so it's O(n)."

#### Dry run

n = 7. States printed by the code, front on the left.

| Queue before | Skipped | Queue in between | Removed | Queue after |
|---|---|---|---|---|
| 1 2 3 4 5 6 7 | 1 | 2 3 4 5 6 7 1 | 2 | 3 4 5 6 7 1 |
| 3 4 5 6 7 1 | 3 | 4 5 6 7 1 3 | 4 | 5 6 7 1 3 |
| 5 6 7 1 3 | 5 | 6 7 1 3 5 | 6 | 7 1 3 5 |
| 7 1 3 5 | 7 | 1 3 5 7 | 1 | 3 5 7 |
| 3 5 7 | 3 | 5 7 3 | 5 | 7 3 |
| 7 3 | 7 | 3 7 | 3 | 7 |
| 7 | 7 | 7 | 7 | empty |

Prints `2 4 6 1 5 3 7`. The fourth row is the place where Approach 1 needed `%`. Here it is a row like all others.

#### Java code

```java title="Approach 3: a queue (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.Queue;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        Queue<Integer> circle = new ArrayDeque<>();
        for (int child = 1; child <= n; child++) {
            circle.add(child);
        }
        StringBuilder out = new StringBuilder();
        while (!circle.isEmpty()) {
            circle.add(circle.remove());         // skipped: from the front to the back
            out.append(circle.remove()).append(' ');     // removed for good
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)**: n turns with three queue operations each, 600,000 for n = 200,000, after n operations to fill the queue. One operation of `ArrayDeque` is O(1) **amortized**: a single `add` may have to copy everything into a larger array, but that happens so rarely that the average over all operations is constant.

#### Space complexity

**O(n)**: the queue with n `Integer` objects, a few megabytes. The output text is not counted.

#### The bridge to the next approach

> "This is linear, and I would stop here. One thing is left to notice: every skip carries a child from one end to the other, although nothing about this child has changed. The only change in the circle is at the gap: the left neighbour gets a new right neighbour. If each child knows its right neighbour, a removal is one assignment, and nobody is carried."

### Approach 4: Link each child to its neighbour

#### What I say out loud

> "I keep an array `next`, where `next[c]` is the child after c. The last child points to the first, so the circle is really closed. To remove a child, its left neighbour has to point past it. And I always know the left neighbour, because it's the child I have skipped."

#### Intuition

This is a circular [[a4-singly-linked-lists|linked list]]. Each element knows its successor, and the array index is the child's number, so no node objects are needed.

```mermaid title="n = 7, first turn: next[1] changes from 2 to 3"
flowchart LR
    A["1 skipped"] -. "old link" .-> B["2 removed"]
    B -.-> C["3 skipped next"]
    A == "new link" ==> C
    C --> D["4"]
    D --> E["5"]
    E --> F["6"]
    F --> G["7"]
    G --> A
```

Nobody can reach child 2 any more. Its own entry `next[2]` still says 3, but no link leads to it.

In a singly linked list, removing is usually awkward, because you need the element before the one to remove. Here the game hands it to us: the element before the removed child is always the skipped one.

#### Algorithm

1. `next[c] = c + 1` for c < n, and `next[n] = 1`. Set `skipped = 1`.
2. Repeat n times: `removed = next[skipped]`, print it, set `next[skipped] = next[removed]`, then move on with `skipped = next[skipped]`.

#### Why it is correct

**Invariant:** if you start at `skipped` and follow `next`, you meet exactly the children who are still here, in the order of the circle, and come back to `skipped`.

- `removed` is the child after `skipped`, as the rule demands.
- The new link goes from `skipped` to the child after `removed`. So the ring stays closed and lacks only `removed`.
- The next one to skip is the child after the gap, which is `next[skipped]` after the change.
- With one child, `next[c] = c`, so it removes itself. That was the n-th turn.

#### Dry run

n = 7. Only the entries of children who are still reachable are shown, printed by the code.

| skipped | removed | Change | Ring after, from the next child to skip |
|---|---|---|---|
| 1 | 2 | next[1] = 3 | 3 4 5 6 7 1 |
| 3 | 4 | next[3] = 5 | 5 6 7 1 3 |
| 5 | 6 | next[5] = 7 | 7 1 3 5 |
| 7 | 1 | next[7] = 3 | 3 5 7 |
| 3 | 5 | next[3] = 7 | 7 3 |
| 7 | 3 | next[7] = 7 | 7 |
| 7 | 7 | next[7] = 7 | the game is over |

Prints `2 4 6 1 5 3 7`. The right column is the same as "Queue after" in Approach 3. It's the same circle, stored in another way.

#### Java code

```java title="Approach 4: link each child to its neighbour"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] next = new int[n + 1];             // next[c]: the child after c in the circle
        for (int child = 1; child < n; child++) {
            next[child] = child + 1;
        }
        next[n] = 1;                             // closes the circle
        StringBuilder out = new StringBuilder();
        int skipped = 1;
        for (int i = 0; i < n; i++) {
            int removed = next[skipped];
            out.append(removed).append(' ');
            next[skipped] = next[removed];       // close the gap
            skipped = next[skipped];
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)**: n turns with a fixed number of array accesses.

#### Space complexity

**O(n)**: one `int` array of n + 1 numbers, 0.8 MB for n = 200,000. No objects.

#### The bridge to the next approach

> "Both linear versions still handle one child after the other. If I look at a whole lap at once, I see a pattern: in every lap, every second child of the current circle leaves. That's a different view of the same game. It costs the same here, but it is the view that solves the version with a billion children."

### Alternative: Lap by lap

Also O(n), with one `int` array. Pick it when you expect the follow-up "and now n is 10^9", because there the laps are the key.

#### What I say out loud

> "One lap is one pass over an array. Children at every second place leave. The others are written to the front of the same array, and they are the circle for the next lap. The lap may end with a skip or with a removal, so I carry the flag `skip` from one lap to the next. The laps halve, so all of them together cost about 2n."

#### Intuition

Approach 2 walked past empty places. Here the survivors move together after every lap, so there are no empty places in the next one. A lap costs as many steps as there are children, not n.

```text
lap 1    1  2  3  4  5  6  7     skip first     2 4 6 leave
lap 2    1  3  5  7              remove first   1 5 leave
lap 3    3  7                    remove first   3 leaves
lap 4    7                       remove first   7 leaves
```

Look at the third column. A lap with an odd number of children ends as it began, so the next lap begins the other way. After an even number, the next lap begins the same way.

#### Algorithm

1. Fill `circle` with 1 to n. `size = n`, `skip = true`.
2. While `size > 0`: go through the first `size` entries. If `skip` is true, keep the child by writing it to position `kept`, otherwise print it. Turn `skip` around after each child. Then set `size = kept`.

#### Why it is correct

- Every child of the circle is visited once per lap, in the order of the circle, and `skip` alternates over the end of the lap. So the turns are the same as in Approach 2.
- `kept` is never larger than `i`. So a write never hits a child who has not been read yet.
- The loop ends: two or more children always lose at least one per lap. A single child who is skipped flips `skip` and leaves in the next lap.

#### Dry run

n = 7, printed by the code at the start of each lap.

| size | skip | circle | Printed so far |
|---|---|---|---|
| 7 | true | 1 2 3 4 5 6 7 | |
| 4 | false | 1 3 5 7 | 2 4 6 |
| 2 | false | 3 7 | 2 4 6 1 5 |
| 1 | false | 7 | 2 4 6 1 5 3 |

After the last lap: `2 4 6 1 5 3 7`.

#### Java code

```java title="Alternative: lap by lap in one array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] circle = new int[n];
        for (int i = 0; i < n; i++) {
            circle[i] = i + 1;
        }
        StringBuilder out = new StringBuilder();
        int size = n;
        boolean skip = true;                     // is the first child of this round skipped?
        while (size > 0) {
            int kept = 0;
            for (int i = 0; i < size; i++) {
                if (skip) {
                    circle[kept++] = circle[i];  // stays: kept <= i, so nothing unread is lost
                } else {
                    out.append(circle[i]).append(' ');
                }
                skip = !skip;
            }
            size = kept;                         // skip carries over into the next round
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)**: the laps have about n, n/2, n/4, … children, together about 2n. I counted 400,000 visits in 19 laps for n = 200,000.

#### Space complexity

**O(n)**: one `int` array.

## 5. Comparison table

n is the number of children.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Remove from a list | O(n²), about n²/3 moves | O(n²); 1.4 s measured at n = 200,000 | O(n) |
| 2. Mark and walk | O(n log n) | O(n log n) | O(n) |
| 3. Queue | O(n) | O(n) | O(n), as objects |
| 4. Linked neighbours | O(n) | O(n) | O(n), one `int` array |
| Alternative: lap by lap | O(n) | O(n) | O(n), one `int` array |

No input is luckier than another here: the only input is n. So the first two columns agree.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List | Follows the statement word for word | Every removal moves the rest of the list | Small n, or as a check for the others |
| 2. Mark and walk | Needs only flags | Walks over empty places; bad if many are skipped per turn | A quick solution that already passes |
| 3. Queue | Two lines, no index, no special case | Moves the skipped children | The answer to give |
| 4. Neighbours | No objects, nobody moves | The order of the assignments matters | When memory or constant factors count |
| Alternative: lap by lap | Shows the structure of the game | The flag has to survive the end of a lap | As a step towards very large n |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, the queue. It has two lines in the loop, and the hardest point of the problem, the jump from the end to the beginning, does not appear in the code.

**Is it optimal?** Yes, in order of growth. The output has n numbers, so every program needs at least about n steps to print them. The queue needs O(n).

**When another is better in practice:** Approach 4 needs only one `int` array and is the better choice in a program with tight memory. It is as short as the queue, but it is easier to get the assignments in the wrong order.

**Where to stop:** at the queue. All linear versions run in under 0.1 s here, and most of that is the start of the Java machine.

## 7. Interview script: code it and test it

### What I say while coding

> "I use `ArrayDeque` through the `Queue` interface. `LinkedList` would work too, but it makes a node object for every element."

> "In the loop, `circle.add(circle.remove())` is the skip. Java first evaluates the argument, so the child is out before it goes in again."

> "I use `remove` and not `poll`. The queue can't be empty here. If I'm wrong about that, `remove` tells me with an exception instead of handing me a `null`."

> "The output goes into one `StringBuilder`. Printing 200,000 numbers one by one would be slow."

### Testing out loud

**n = 7 (normal case, odd):** traced in section 4. After 6 leaves, the queue is 7 1 3 5. So 7 is skipped and 1 leaves. Prints `2 4 6 1 5 3 7`.

**n = 8 (even, a power of two):** the first lap ends with the removal of 8, and child 1 is at the front again.

| Queue before | Skipped | Removed | Queue after |
|---|---|---|---|
| 1 2 3 4 5 6 7 8 | 1 | 2 | 3 4 5 6 7 8 1 |
| 3 4 5 6 7 8 1 | 3 | 4 | 5 6 7 8 1 3 |
| 5 6 7 8 1 3 | 5 | 6 | 7 8 1 3 5 |
| 7 8 1 3 5 | 7 | 8 | 1 3 5 7 |
| 1 3 5 7 | 1 | 3 | 5 7 1 |
| 5 7 1 | 5 | 7 | 1 5 |
| 1 5 | 1 | 5 | 1 |
| 1 | 1 | 1 | empty |

Prints `2 4 6 8 3 7 5 1`.

**n = 1:** the queue is 1. The child is taken out, put back, and taken out again. Prints `1`.

**n = 2:** queue 1 2. Skip 1, remove 2. The queue is 1, and it leaves as in the case before. Prints `2 1`.

**n = 200,000:** the output starts with 2 4 and ends with 137857. The 100,000th child to leave is number 200000, and the one after it is 3, because n is even.

**Official tests:** all five programs print the expected output on the 11 official tests stored with this site. The largest of them has n = 123, so I tested the large sizes myself.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Who leaves first, what happens at the end of the row, n |
| Example by hand | 3 min | n = 7 completely, with the jump from 7 to 1 |
| List version | 4 min | Say what `remove` costs, and why n² is too much |
| Better structure | 5 min | From "empty places" to "only those still here" to the queue |
| Code | 5 min | About ten lines |
| Test | 5 min | n = 7, 8, 1 |
| Follow-ups | 20 min | Skip k children, the last child only, n = 10^9 |

This problem is often the opening of a longer conversation, so leave time for the follow-ups. If you are stuck, go back to paper and write down the circle again after every removal, always starting with the child whose turn is next. The lines you get are the states of the queue.

## 9. Interviewer challenges

### About the solution

#### What happens when only one child is left?

**What they are testing:** whether you have checked the smallest circle, or hope that it works.

**How to reason:** go through both lines of the loop with a queue of one element.

**What I say:** "The skip takes the child out and puts it back at once. So the queue has one element again, and the removal takes it. The game says the same: the only child is skipped, and the next one in the circle is the same child. I need no special case."

**Nuance:** if you write the loop as "take two, put the first back", the second `remove` meets an empty queue when one child is left, and throws an exception. The order of the operations matters.

#### Wouldn't a LinkedList fix your first version? Removing from it is O(1).

**What they are testing:** the difference between unlinking a node and finding it.

**How to reason:** ask what `remove(index)` has to do before it can unlink anything.

**What I say:** "Unlinking a node is O(1), but `LinkedList.remove(index)` first walks to that index, from the nearer end. That's O(n) again, and following links is slower than copying a block. I'd only win if I kept my position between two removals. That is exactly what Approach 4 does with the variable `skipped`."

**Nuance:** an `Iterator` also keeps its position. You could call `next()` for the skip, then `next()` and `remove()`, and get a new iterator whenever you reach the end.

#### Could you solve it with a TreeSet?

**What they are testing:** whether you know what an ordered set can do, since this is a natural step towards harder versions.

**How to reason:** "the next child still here after c" is a question that ordered sets answer.

**What I say:** "Yes. `higher(c)` returns the smallest number above c that is still in the set, and if there is none, I take `first()`. One turn is two such steps and one removal, each O(log n). That's O(n log n) in total. It works, but the order is more than I need: the queue already has the next child at the front."

**Nuance:** this depends on skipping only one child. To jump over k children, a `TreeSet` would need k steps, because it cannot find an element by its position. [[cses-josephus-problem-ii|Josephus Problem II]] is about that.

### About the cost

#### You call it O(n). But ArrayDeque grows, and it copies its content.

**What they are testing:** amortized cost.

**How to reason:** add up all the copying instead of looking at the worst single step.

**What I say:** "The array grows by a constant factor each time. So the copies form a sum like n + n/2 + n/4 and so on, which is a constant times n. Also, the queue is largest right after I fill it. During the game it never holds more than n children, so it never grows again."

**Nuance:** how `ArrayDeque` grows is a detail of the implementation. Its documentation promises amortized constant time for most operations. With `new ArrayDeque<>(n)` you can avoid the growing.

## 10. Follow-up questions the interviewer might ask

**"Skip k children instead of one."**
The queue then needs k steps per turn, up to n · k. Find the child by its position among those still here, with a tree of counts: O(n log n). See [[cses-josephus-problem-ii|Josephus Problem II]].

**"I only want to know who is last."**
There is a formula. Let p be the largest power of two with p ≤ n. The last child is 2 · (n − p) + 1. After n − p removals, exactly p children are left, and it's the turn of child 2 · (n − p) + 1. A lap over a power of two removes half of them and ends where it began, so the child who is skipped first is last. For n = 7: p = 4, and 2 · 3 + 1 = 7. O(1) if you use `Integer.highestOneBit(n)`.

**"n is 10^9, and I ask for the k-th child to leave."**
No list of children any more. Go lap by lap in thought: O(log n) time per question. See [[cses-josephus-queries|Josephus Queries]].

**"The first child leaves first, and the second is skipped."**
Swap the two lines of the loop, and stop after the last removal, since there is nobody to skip. For n = 7 the order is 1 3 5 7 4 2 6. O(n) time and space.

**"Children may join the circle during the game."**
If a new child always stands right before the one whose turn is next, `add` at the back of the queue does it in O(1). If it may join next to any child, use linked neighbours: with `next` and the number of the child on its left, it's O(1) too.

**"The children have names."**
Put the names into the queue instead of the numbers. Nothing else changes: O(n) queue operations, plus the length of the output.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting every lap with a skip.** The rhythm runs on over the end of the row. With 7 children, child 1 must leave after 7 was skipped.
- **Taking `remove(index)` for one step.** It is one line of code, but it moves all elements behind the index.
- **Looking for a formula for the whole order too early.** The output has n numbers anyway, so playing the game is as good as optimal.

### Implementation mistakes

> [!MISTAKE] In the list version, moving the index by 2
> After a removal the list has already moved by one place. With `at = (at + 2) % size`, two children are skipped per turn: for n = 7 the program prints `3 6 2 7 5 1 4` (verified).

- **Removing before skipping in the queue.** Then child 1 leaves first. For n = 7 the output is `1 3 5 7 4 2 6` (verified).
- **No `%` in the list version.** For n = 7 the fourth turn asks for index 4 in a list of 4 children: `IndexOutOfBoundsException` (verified).
- **Turning `skip` around at empty places, too.** For n = 7 Approach 2 then prints `2 4 6 1 3 5 7`, and for n = 8 it never ends, because every lap meets the remaining children on a skip (verified).
- **Setting `skip = true` at the start of every lap.** In the lap version, a single child is then skipped again and again, and the program never ends (verified for n = 6, 7 and 8).
- **Forgetting to step on in the linked version.** Without `skipped = next[skipped]`, child 1 is skipped every time, and the output is `2 3 4 5 6 7 1` (verified).
- **Leaving the ring open.** With `next[n] = 0`, the output for n = 7 is `2 4 6 0 0 0 0` (verified).

## 12. Pattern recognition

**The pattern:** a circle in which turns go around. A queue holds those who are still in the game, in the order of their next turn. "Go around the circle" becomes "from the front to the back".

**Signals in the problem statement:**

- People stand in a circle, or take turns again and again.
- Someone who had a turn waits until everyone else had one.
- Elements leave for good, and you never look into the middle.

**Related problems in this list:**

- [[cses-josephus-problem-ii|Josephus Problem II]]: skip k children, where a queue is too slow.
- [[cses-josephus-queries|Josephus Queries]]: up to 10^9 children, solved with the laps of the alternative.
- [[nc-dota2-senate|Dota2 Senate]]: two queues of players who take turns and remove each other.
- [[nc-design-circular-queue|Design Circular Queue]]: the array with wrap-around that works inside such a queue.

**Takeaway:** do not walk around the circle. Let the circle turn in front of you, and you only need its first element.

## 13. 60-second revision card

**Key insight:** skipping a child means that its next turn comes after everyone else's. So it goes to the end of a queue.

**Invariant:** the queue holds the children who are still here, in the order of the circle, beginning with the one who is skipped next.

**Complexity:** O(n) time, O(n) space. List with removal: O(n²). Marking and walking: O(n log n).

**Code skeleton:**

```java title="Josephus Problem I, queue"
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();   // one number: Scanner is fast enough
        Queue<Integer> circle = new ArrayDeque<>();
        for (int child = 1; child <= n; child++) circle.add(child);
        StringBuilder out = new StringBuilder();
        while (!circle.isEmpty()) {
            circle.add(circle.remove());            // skip
            out.append(circle.remove()).append(' ');   // remove
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- Skip first, then remove.
- The rhythm does not start again at the end of the row.
- Removing by index from a list costs O(n).

**What to say in one breath:** "I keep the children in a queue, starting with the one whose turn is next. A skipped child goes to the back, the next one is taken out and printed. After that, the queue starts with the next child to skip again. n turns with constant work, so it's linear, and one child alone needs no special case."
