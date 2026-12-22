---
problemId: cses-tower-of-hanoi
title: Tower of Hanoi
source: cses
sourceUrl: https://cses.fi/problemset/task/2165
difficulty: easy
patterns: [introductory, recursion, divide-and-conquer]
relatedLessons: [a1-recursion, a5-stack, a8-bfs, a13-set-bit]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

There are three stacks: left (1), middle (2) and right (3). At the start, n round disks of different sizes lie on the left stack, the smallest on top and the largest at the bottom. Bring all disks to the right stack.

In one move, you take the top disk of a stack and put it on another stack. You may never put a larger disk on a smaller one.

Print the smallest possible number of moves, and then the moves themselves. A move is a line `a b`: from stack a to stack b.

**Example 1** (the CSES example)

- Input: `2`
- Output: `3`, then `1 2`, `1 3`, `2 3`
- Why: the small disk goes to the middle. Now the large disk can go to the right. Then the small one goes on top of it.

**Example 2** (an extra example)

- Input: `1`
- Output: `1`, then `1 3`
- Why: one disk, one move.

**What the problem statement guarantees**

- The input is one integer n, the number of disks, with 1 ≤ n ≤ 16.
- First print the minimum number of moves k, then k lines with the moves.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Take three coins or slips of paper of different sizes. Solve n = 2 and n = 3 with your hands.
2. Write down when the largest disk moves, and where all the others are at that moment.
3. Set a timer for 20 minutes and write the program.
4. Compare your output for n = 2 with the example, and count the moves for n = 3. There should be 7.

> [!HINT] Hint 1: a small nudge
> Look only at the largest disk. What has to be true about the other disks in the moment when it moves to the right stack?

> [!HINT] Hint 2: the kind of tool you need
> All smaller disks must lie on the middle stack. Getting them there is the same puzzle with one disk less and a different goal. A method that can solve "move this many disks from here to there" may use itself for that.

> [!HINT] Hint 3: almost the whole plan
> To move a tower from one stack to another: first move everything except the largest disk to the third stack. Then move the largest disk. Then move the rest on top of it. The two moves of "everything except the largest" are calls of the same method, with the roles of the stacks exchanged. A tower with no disks needs no moves.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 3 moves for n = 2 and 7 for n = 3
- [ ] I played the moves for n = 3 with real objects, and no large disk landed on a small one
- [ ] I can say why it cannot be done with fewer moves
- [ ] I can print the number of moves before the moves

## 3. Interview script: understand the problem (≈2 min)

**Me:** Three stacks, n disks on the first one, and all of them should end on the third. One disk per move, always the top one, never a larger disk on a smaller one. And I print the shortest solution?

**Interviewer:** Yes. The number of moves first, then the moves.

**Me:** May I put a disk on an empty stack?

**Interviewer:** Any disk, yes.

**Me:** Can I choose between several shortest solutions?

**Interviewer:** You'll find out whether there are several.

**Me:** Good question to keep in mind. How many disks?

**Interviewer:** At most 16.

**Me:** Let me do n = 2. Small disk to the middle, large disk to the right, small disk on top. Three moves. For n = 3, the largest disk can only move when the two others are out of the way. They must not be on the left, because then they'd lie on top of it. And they must not be on the right, because the largest disk would land on them. So both are on the middle stack. I need 3 moves to bring them there, 1 for the largest disk, and 3 to bring the two back on top. That's 7.

**Interviewer:** And for n disks?

**Me:** Twice the number for n − 1, plus one: 1, 3, 7, 15. That looks like 2^n − 1. For 16 disks it's 65,535 moves, so the output is small enough.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 16 | At most 2^16 − 1 = 65,535 moves. Printing them is no problem. |
| The number of moves must be minimal | I have to show that no shorter solution exists, not only that mine works. |
| Only the top disk moves, and never onto a smaller one | There are 3^n legal positions: each disk is on one of three stacks, and its place within the stack follows from the sizes. |
| k is printed before the moves | I need the number in advance, or I collect the moves first. |
| Time limit 1 s, memory limit 512 MB | A search over all positions has 3^16, about 43 million, of them. That is a warning sign. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any disk may go on an empty stack | No extra rule for empty stacks. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Moving a disk directly from stack 1 to stack 3 is one move | The statement says "from a stack to another stack". In some versions of the puzzle only neighbouring stacks are allowed. |

### Edge cases I will keep in mind

- n = 1: one move, `1 3`.
- Odd and even n: the first move goes to a different stack.
- n = 16: the most moves.

## 4. Think out loud: from first idea to best solution

> "Shortest number of moves: that sounds like a shortest path. I could search over all positions with breadth-first search. It works, but there are 3^n positions. Then I look at the largest disk, and the puzzle falls apart into two smaller puzzles. That's the recursion. At the end I can even say what move number m is without doing the others, by looking at m in binary."

### Approach 1: Search all positions (too slow for n = 16)

#### What I say out loud

> "Every arrangement of the disks is a position, and every legal move leads to another one. I want the shortest way from 'all left' to 'all right'. Breadth-first search finds that in any graph where each step costs the same. It needs no idea about the puzzle at all. But the number of positions triples with every disk."

#### Intuition

**Breadth-first search (BFS)** visits all positions that are one move away, then all that are two moves away, and so on. So it reaches every position by a shortest way. (See [[a8-bfs|Breadth-First Search]].)

For n = 2 there are nine positions. `21` means: the small disk is on stack 2, the large one on stack 1.

```mermaid title="All positions for n = 2 (small disk first). Thick lines: the shortest way from 11 to 33"
flowchart LR
    A["11"] === B["21"]
    A --- C["31"]
    B --- C
    B === F["23"]
    F === I["33"]
    F --- G["13"]
    G --- I
    C --- E["32"]
    E --- D["12"]
    E --- H["22"]
    D --- H
    D --- G
```

The large disk moves only on three of the lines: 21–23, 31–32 and 12–13. On each of them, the small disk stays on the third stack.

#### Algorithm

1. Give every position a number: digit d in base 3 says on which stack disk d lies.
2. Run a BFS that starts at the goal, "all disks on the right". For each position, remember in `cameFrom` the position it was reached from. That is the next position on the way to the goal.
3. Find the legal moves of a position by going through the disks from small to large. The first disk seen on a stack is its top disk. It may go to every stack on which no smaller disk has been seen.
4. When the start is reached, follow `cameFrom` from the start to the goal and write down the moves.

The search runs backwards, so that the moves come out in the right order. A legal move backwards is also a legal move.

#### Why it is correct

- **Legal moves only:** step 3 moves top disks, and never onto a smaller one.
- **Shortest:** BFS reaches positions in order of their distance. So the way it finds from the start to the goal has the smallest possible number of moves.

#### Dry run

n = 2. The search starts at `33`.

| Taken from the queue | New positions |
|---|---|
| 33 | 13, 23 |
| 13 | 12 |
| 23 | 21 |
| 12 | 22, 32 |
| 21 | 11 (the start), 31 |

Following `cameFrom` from the start: 11, 21, 23, 33. The moves are `1 2` (small disk), `1 3` (large disk), `2 3` (small disk).

#### Java code

```java title="Approach 1: breadth-first search over all positions (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static int[] power;                          // power[d] = 3^d

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        power = new int[n + 1];
        power[0] = 1;
        for (int d = 1; d <= n; d++) {
            power[d] = 3 * power[d - 1];
        }
        // Digit d of a position (base 3) is the stack of disk d: 0, 1 or 2. Disk 0 is the smallest.
        int start = 0;                           // every disk on the left
        int goal = power[n] - 1;                 // every digit 2: every disk on the right
        int[] cameFrom = new int[power[n]];
        Arrays.fill(cameFrom, -1);
        cameFrom[goal] = goal;
        int[] queue = new int[power[n]];
        int head = 0, tail = 0;
        queue[tail++] = goal;                    // search backwards, so the path can be read forwards
        while (cameFrom[start] == -1) {
            int position = queue[head++];
            boolean[] covered = new boolean[3];  // stacks that already showed a smaller disk
            for (int d = 0; d < n; d++) {
                int from = stackOf(position, d);
                if (covered[from]) continue;     // disk d is not on top
                covered[from] = true;
                for (int to = 0; to < 3; to++) {
                    if (covered[to]) continue;   // a smaller disk lies there (or it is the same stack)
                    int next = position + (to - from) * power[d];
                    if (cameFrom[next] == -1) {
                        cameFrom[next] = position;
                        queue[tail++] = next;
                    }
                }
            }
        }
        StringBuilder moves = new StringBuilder();
        int k = 0;
        for (int position = start; position != goal; position = cameFrom[position]) {
            int next = cameFrom[position];
            int d = 0;
            while (stackOf(position, d) == stackOf(next, d)) d++;   // the disk that moved
            moves.append(stackOf(position, d) + 1).append(' ').append(stackOf(next, d) + 1).append('\n');
            k++;
        }
        System.out.print(k + "\n" + moves);
    }

    /** The stack (0, 1 or 2) that holds disk d: digit d of the position in base 3. */
    static int stackOf(int position, int d) {
        return position / power[d] % 3;
    }
}
```

#### Time complexity

**O(n · 3^n)**: each of the 3^n positions is taken once, and finding its moves goes through the disks. The start is the farthest position from the goal, so the search cannot stop early. For n = 16 there are 43,046,721 positions. My program took 2.2 to 2.3 seconds for that (three runs, OpenJDK 17 on a laptop), over the limit of 1 second.

#### Space complexity

**O(3^n)**: two `int` arrays with one entry per position, about 344 MB for n = 16. That is under the limit of 512 MB, but not by much.

#### The bridge to the next approach

> "I look at 43 million positions to print 65,535 moves. The search doesn't know that the puzzle has a structure. But I saw one when I did n = 3 by hand: the largest disk moves once, and before and after that I solve the puzzle for two disks. So I can write the moves down directly, without looking for them."

### Approach 2: Recursion (recommended)

#### What I say out loud

> "To move a tower from A to B, I move everything except its largest disk from A to the spare stack. Then I move the largest disk from A to B. Then I move the rest from the spare stack to B. The first and the last step are the same problem with one disk less. With zero disks there is nothing to do. The number of moves is 2^n − 1, so I can print it first."

#### Intuition

**[[a1-recursion|Recursion]]** means that a method solves a problem by calling itself for a smaller version of it. Trust the call: "it moves a tower of two disks correctly". Then only the largest disk is left to think about.

Here is n = 3 at the four moments that matter. The numbers are the disk sizes, and the top of each stack is on the right.

```text
start                1: 3 2 1     2:           3:

two disks aside      1: 3         2: 2 1       3:            moves 1 to 3

largest disk         1:           2: 2 1       3: 3          move 4

two disks on top     1:           2:           3: 3 2 1      moves 5 to 7
```

Look at the third line. The largest disk is where it belongs and never moves again. For the disks 1 and 2 it is like the floor: both are smaller, so they may always lie on it. So the rest really is the same puzzle again.

```mermaid title="The calls for n = 3. Each box is one call and its own move"
flowchart TD
    A["3 disks 1 to 3: move 4"] --> B["2 disks 1 to 2: move 2"]
    A --> C["2 disks 2 to 3: move 6"]
    B --> D["1 disk 1 to 3: move 1"]
    B --> E["1 disk 3 to 2: move 3"]
    C --> F["1 disk 2 to 1: move 5"]
    C --> G["1 disk 1 to 3: move 7"]
```

Each call makes one move itself, between its two calls. So the move numbers read 1, 2, 3, … from left to right.

#### Algorithm

1. Print 2^n − 1.
2. `move(count, from, to, spare)`: if `count` is 0, return.
3. `move(count − 1, from, spare, to)`.
4. Print `from to`.
5. `move(count − 1, spare, to, from)`.

#### Why it is correct

**The moves are legal and reach the goal.** Assume that a call for `count − 1` disks works correctly. After step 3, the smaller disks are on the spare stack. The largest of the `count` disks lies open, and on the goal stack there are only larger disks or none. So step 4 is legal. Step 5 puts the others on top. Disks that are not part of the call are all larger, so they never get in the way.

**No solution is shorter.** Let T(n) be the smallest number of moves for n disks. The largest disk has to move at some time.

- Before its first move, all other disks must lie together on one stack: not under or on the largest disk, and not on its goal. Bringing n − 1 disks to another stack takes at least T(n − 1) moves.
- The largest disk itself makes at least 1 move.
- After its last move, the n − 1 other disks lie together on one stack again, and must all come to the right. That is again at least T(n − 1) moves.

So T(n) ≥ 2 · T(n − 1) + 1, and the recursion uses exactly that many. With T(0) = 0 this gives 0, 1, 3, 7, 15, …, which is 2^n − 1: doubling 2^(n−1) − 1 and adding 1 gives 2^n − 1.

**There is only one shortest solution.** To reach the minimum, the largest disk must move once, directly to the right. Everything before and after it is a shortest solution for n − 1 disks, which is unique by the same argument.

**The 20-second version to say to the interviewer:**

> "When the largest disk moves, all others must be on the third stack. So I move n − 1 disks aside, move the largest one, and move the n − 1 disks on top. Every solution has to do these three things, so mine is the shortest. The count doubles plus one with each disk, which gives 2^n − 1. The recursion is only n deep."

#### Dry run

n = 3, `move(3, 1, 3, 2)`.

| Move | Call that prints it | Disk | Line | Stack 1 | Stack 2 | Stack 3 |
|---|---|---|---|---|---|---|
| start | | | | 3 2 1 | | |
| 1 | `move(1, 1, 3, 2)` | 1 | `1 3` | 3 2 | | 1 |
| 2 | `move(2, 1, 2, 3)` | 2 | `1 2` | 3 | 2 | 1 |
| 3 | `move(1, 3, 2, 1)` | 1 | `3 2` | 3 | 2 1 | |
| 4 | `move(3, 1, 3, 2)` | 3 | `1 3` | | 2 1 | 3 |
| 5 | `move(1, 2, 1, 3)` | 1 | `2 1` | 1 | 2 | 3 |
| 6 | `move(2, 2, 3, 1)` | 2 | `2 3` | 1 | | 3 2 |
| 7 | `move(1, 1, 3, 2)` | 1 | `1 3` | | | 3 2 1 |

#### Java code

```java title="Approach 2: recursion (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static StringBuilder out;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        out = new StringBuilder();
        out.append((1 << n) - 1).append('\n');   // the number of moves, known in advance
        move(n, 1, 3, 2);
        System.out.print(out);
    }

    /** Moves the "count" smallest disks from stack "from" to stack "to". */
    static void move(int count, int from, int to, int spare) {
        if (count == 0) {
            return;
        }
        move(count - 1, from, spare, to);        // clear the way
        out.append(from).append(' ').append(to).append('\n');   // the largest of them moves once
        move(count - 1, spare, to, from);        // put the others back on top
    }
}
```

#### Time complexity

**O(2^n)**: one call per move, plus the calls with `count` 0 that return at once, 2^(n+1) − 1 calls together. That is 131,071 for n = 16. The output has 2^n lines, so nothing can be faster in order of growth.

#### Space complexity

**O(n) besides the output**: at most n + 1 calls wait at the same time, 17 for n = 16. Many calls are made, but only few at once. The collected output has about 260,000 characters.

#### The bridge to the next approach

> "This is the answer I'd give. But the output has a rhythm: disk 1 moves in every second move, disk 2 in every fourth, disk 3 in every eighth. That's how the bits of a counter behave. If I can read the disk and its stacks from the number of the move, I don't need the recursion, and I can answer a question like 'what is move 40,000?' at once."

### Approach 3: Read move number m from its bits

#### What I say out loud

> "Number the moves from 1. The disk that moves is given by the number of zeros at the right end of m in binary. Each disk always travels in the same direction around the three stacks, and it starts on stack 1. So if I know how often it has moved before, I know where it is now."

#### Intuition

Put the three stacks in a circle: 1, 2, 3, and back to 1. Call the smallest disk "disk 0" here, because then the numbers fit the bits.

**Which disk?** In the middle of the whole solution stands the move of the largest disk. In the middle of each half stands the move of the second largest, and so on. For n = 3:

```text
move m     1    2    3    4    5    6    7
binary   001  010  011  100  101  110  111
zeros      0    1    0    2    0    1    0     at the right end
disk       0    1    0    2    0    1    0     0 is the smallest
```

The last two lines are the same.

**From where to where?** The largest disk goes from 1 to 3. On the circle, that is one step back, or two steps forward. The next smaller disk goes 1 to 2 and 2 to 3: one step forward each time. The next one again goes two steps forward each time. The direction alternates from disk to disk.

#### Algorithm

For m from 1 to 2^n − 1:

1. `disk` = number of zeros at the right end of m.
2. `before` = m shifted right by `disk + 1`: how often this disk has moved already.
3. `step` = 2 if `n − disk` is odd, otherwise 1.
4. `from` = `before · step` mod 3, `to` = (`from + step`) mod 3. Add 1 to both for the output.

#### Why it is correct

All three statements follow from the recursion of Approach 2, by induction.

- **The disk.** In a call for `count` disks, its own disk moves in the middle, as move 2^(count−1): a 1 followed by count − 1 zeros. The first half has the same numbers as a smaller solution. In the second half, 2^(count−1) is added to every number. That does not change the zeros at the right end of smaller numbers.
- **How often.** Disk d moves at the numbers with exactly d zeros at the end: 2^d times an odd number. The number of those below m is m divided by 2^(d+1), rounded down. That is the shift.
- **The direction.** If a call moves its tower two steps forward on the circle (such as 1 to 3), then its two smaller calls go 1 to 2 and 2 to 3, one step forward each. If it moves one step forward (such as 1 to 2), then the smaller calls go 1 to 3 and 3 to 2, two steps forward each. So the direction alternates with the size, and all moves of one disk have the same direction. The largest disk, with n − d = 1, goes two steps.

#### Dry run

n = 3.

| m | Binary | disk | before | step | from | to | Line |
|---|---|---|---|---|---|---|---|
| 1 | 001 | 0 | 0 | 2 | 0 | 2 | `1 3` |
| 2 | 010 | 1 | 0 | 1 | 0 | 1 | `1 2` |
| 3 | 011 | 0 | 1 | 2 | 2 | 1 | `3 2` |
| 4 | 100 | 2 | 0 | 2 | 0 | 2 | `1 3` |
| 5 | 101 | 0 | 2 | 2 | 1 | 0 | `2 1` |
| 6 | 110 | 1 | 1 | 1 | 1 | 2 | `2 3` |
| 7 | 111 | 0 | 3 | 2 | 0 | 2 | `1 3` |

The same seven lines as before.

#### Java code

```java title="Approach 3: read move number m from its bits"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int k = (1 << n) - 1;
        StringBuilder out = new StringBuilder();
        out.append(k).append('\n');
        for (int m = 1; m <= k; m++) {
            int disk = Integer.numberOfTrailingZeros(m);   // 0 is the smallest disk
            int before = m >> (disk + 1);        // how often this disk has moved already
            int step = (n - disk) % 2 == 1 ? 2 : 1;        // 1: to the next stack, 2: to the one after it
            int from = before * step % 3;        // stacks 0, 1, 2 in a circle
            int to = (from + step) % 3;
            out.append(from + 1).append(' ').append(to + 1).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(2^n)**: a fixed number of steps for each of the 2^n − 1 moves. A single move costs O(1).

#### Space complexity

**O(1) besides the output**: a few numbers, no recursion and no stacks.

#### The bridge to the next approach

> "That's the least memory possible. There is one more version, for people rather than for programs: a rule that you can follow with your hands, without counting in binary."

### Alternative: move the smallest disk every second time

Same time as the others, with O(n) memory. Pick it when you have to solve a real puzzle by hand, or when you want a loop that also knows the full position after each move.

#### What I say out loud

> "Odd moves: the smallest disk goes one stop further around the circle, always in the same direction. Even moves: the one legal move that doesn't touch the smallest disk. The only thing to remember is the direction, and it depends on whether n is odd."

#### Intuition

In a shortest solution, the smallest disk never moves twice in a row, because one move would do. And two moves in a row without it make no sense either: without the smallest disk there is only one legal move, and doing it "again" would undo it. So the smallest disk moves every second time, and the moves in between are forced.

#### Algorithm

1. Build the three stacks. `step` = 2 if n is odd, otherwise 1.
2. On odd moves, take disk 1 `step` stops further around the circle.
3. On even moves, compare the tops of the two other stacks and move the smaller one onto the larger one, or onto the empty stack.

#### Why it is correct

By Approach 3, the smallest disk makes all odd moves, always in the same direction: two steps if n is odd, one step if n is even. On an even move, a larger disk moves, so it cannot involve the stack with disk 1 on top. Between the other two stacks only one move is legal: the smaller top disk onto the other stack. So this loop produces the same moves as Approach 3.

#### Dry run

n = 3, so `step` = 2.

| Move | Rule | Line | Stack 1 | Stack 2 | Stack 3 |
|---|---|---|---|---|---|
| 1 | disk 1, two stops on | `1 3` | 3 2 | | 1 |
| 2 | stacks 1 and 2: 2 onto the empty one | `1 2` | 3 | 2 | 1 |
| 3 | disk 1, two stops on | `3 2` | 3 | 2 1 | |
| 4 | stacks 3 and 1: 3 onto the empty one | `1 3` | | 2 1 | 3 |
| 5 | disk 1, two stops on | `2 1` | 1 | 2 | 3 |
| 6 | stacks 2 and 3: 2 onto 3 | `2 3` | 1 | | 3 2 |
| 7 | disk 1, two stops on | `1 3` | | | 3 2 1 |

#### Java code

```java title="Alternative: move the smallest disk every second time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class Main {
    static StringBuilder out;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        List<Deque<Integer>> stacks = new ArrayList<>();
        for (int s = 0; s < 3; s++) {
            stacks.add(new ArrayDeque<>());
        }
        for (int disk = n; disk >= 1; disk--) {
            stacks.get(0).push(disk);
        }
        int k = (1 << n) - 1;
        out = new StringBuilder();
        out.append(k).append('\n');
        int small = 0;                           // the stack that holds disk 1
        int step = n % 2 == 1 ? 2 : 1;           // disk 1 always moves this far around the circle
        for (int m = 1; m <= k; m++) {
            if (m % 2 == 1) {
                int to = (small + step) % 3;
                moveTop(stacks, small, to);
                small = to;
            } else {                             // the one legal move that leaves disk 1 alone
                int a = (small + 1) % 3, b = (small + 2) % 3;
                boolean fromA = stacks.get(b).isEmpty()
                        || (!stacks.get(a).isEmpty() && stacks.get(a).peek() < stacks.get(b).peek());
                moveTop(stacks, fromA ? a : b, fromA ? b : a);
            }
        }
        System.out.print(out);
    }

    static void moveTop(List<Deque<Integer>> stacks, int from, int to) {
        stacks.get(to).push(stacks.get(from).pop());
        out.append(from + 1).append(' ').append(to + 1).append('\n');
    }
}
```

#### Time complexity

**O(2^n)**: each move is a pop, a push and a few comparisons.

#### Space complexity

**O(n) besides the output**: the three stacks hold n disks together.

## 5. Comparison table

Nothing here depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search all positions (too slow for n = 16) | O(n · 3^n) | O(n · 3^n) | O(3^n) |
| 2. Recursion | O(2^n) | O(2^n) | O(n) call stack |
| 3. Bits of the move number | O(2^n), or O(1) for one move | O(2^n) | O(1) |
| Alternative: smallest disk every second time | O(2^n) | O(2^n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search all positions | Proves the minimum without any idea; works for changed rules | 3^n positions: too slow and close to the memory limit | To check small cases, or when the rules change |
| 2. Recursion | Three lines that explain themselves; the proof of the minimum has the same shape | n nested calls, which is harmless here | The answer |
| 3. Bits of the move number | Any single move at once; no memory | Needs a longer explanation | When asked for move number m, or for no recursion |
| Alternative: smallest disk every second time | Easy to do by hand; knows the position | More code; the direction is easy to mix up | With a real puzzle in front of you |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2, the recursion. It is the shortest to write, and the interviewer can check it by reading it. Approach 3 uses less memory, but n nested calls with n ≤ 16 are nothing to worry about.

**Is it optimal?** The number of moves is the minimum, as shown above. The time is proportional to the output.

**What matters more than speed:** say why 2^n − 1 is the minimum. The statement asks for the smallest number of moves, so a solution without that argument is incomplete.

**When to stop:** after the recursion is written, traced for n = 2 or 3, and the minimum is explained. Mention the bit version only if there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "First the count: `(1 << n) - 1`. I put the parentheses in, because in Java the minus would otherwise be done before the shift."

> "The method gets the number of disks and the roles of the three stacks: from, to, spare."

> "Base case: zero disks, nothing to do. I prefer zero to one, because then the move is written in one place only."

> "First call: from `from` to `spare`. So `spare` and `to` change places in the arguments. Then the move. Then the second call, from `spare` to `to`, and `from` is the free stack now."

> "I collect the lines in a `StringBuilder` and print once."

### Testing out loud

**Normal case, n = 3:** the seven moves from the dry run. After move 4, disk 3 is on the right, and it stays there. At the end, stack 3 holds 3, 2, 1. Correct.

**One disk, n = 1:** prints 1. `move(1, 1, 3, 2)` calls `move(0, …)`, which returns, prints `1 3`, and calls `move(0, …)` again. Correct.

**Even n, n = 2:** prints 3. `move(2, 1, 3, 2)` calls `move(1, 1, 2, 3)`, which prints `1 2`. Then `1 3`. Then `move(1, 2, 3, 1)` prints `2 3`. This is the CSES example. Correct.

**Odd and even:** the first move is `1 3` for n = 1 and n = 3, and `1 2` for n = 2. The code has no special case for it. Each level exchanges `to` and `spare`, so it comes out right by itself.

**Largest input, n = 16:** prints 65535 and that many lines. At most 17 calls are open at the same time. Correct.

## 8. Time plan for the interview

This is a warm-up on recursion. Plan about 15 to 20 minutes of a 45-minute interview.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Rules, direct moves from 1 to 3, output format |
| Example by hand | 3 min | n = 2 and n = 3, looking at the largest disk |
| Recursion in words | 2 min | Aside, largest, on top |
| Why it is the minimum | 3 min | What every solution has to do |
| Code | 3 min | Count, method, base case |
| Trace | 2–3 min | n = 2 or n = 3 |
| The rest | about 25 min | Without recursion, the m-th move, four stacks, or another problem |

**Where the time should go:** the sentence "when the largest disk moves, all others are on the third stack". Both the algorithm and the proof come from it.

**If you get stuck:**

1. Stop following single moves. Ask only where the largest disk is, and what is in its way.
2. Assume that a colleague has written a method for n − 1 disks. How would you use it?
3. If you mix up the stacks, call them `from`, `to` and `spare`, and write the three steps as sentences first.
4. If the recursion does not come at all, describe the search over all positions, and say how many there are.

## 9. Interviewer challenges

### About correctness

#### How do you know that there is no shorter solution?

**What they are testing:** whether you can argue about all solutions, not only about yours.

**How to reason:** find something that every solution must do. The largest disk must move.

**What I say:** "The first time the largest disk moves, the n − 1 others must be together on one other stack. That costs at least the minimum for n − 1 disks. After its last move, they must come from one stack to the goal, which costs that much again. Plus one for the largest disk itself. My recursion needs exactly this, so nothing can be shorter."

**Nuance:** "at least" is needed for the largest disk. A clumsy solution may move it more than once. The argument looks at its first and its last move, so it covers those too.

#### Why may you ignore the larger disks inside a recursive call?

**What they are testing:** whether you know why the smaller problem really is the same problem.

**How to reason:** ask what could forbid a move inside the call.

**What I say:** "A call only moves the smallest disks. All other disks are larger than every disk of the call. So a disk of the call may lie on any of them, as if they were the floor. And they are never on top of the call's disks, because that would break the rule of the puzzle."

**Nuance:** this is why the calls move the *smallest* disks. If you try it the other way round and take the smallest disk off first, the rest is not the same puzzle: the small disk blocks one of the stacks.

### About complexity

#### 2^n is exponential. Isn't that bad?

**What they are testing:** whether you compare the running time with the size of the output.

**How to reason:** ask how many lines have to be printed.

**What I say:** "The answer itself has 2^n − 1 lines, so every program needs at least that long. With n at most 16 that's 65,535 lines. If only the number of moves were asked, I'd compute it directly, without any recursion."

**Nuance:** for 64 disks, the version in the old legend, there are about 1.8 · 10^19 moves. At one move per second that is more than 500 billion years. The size of the output is the limit, not the algorithm.

#### How deep does the recursion get?

**What they are testing:** the difference between the number of calls and the depth.

**How to reason:** a call waits only for the calls below it. The two calls inside `move` run one after the other.

**What I say:** "n + 1, so 17 for the largest input. There are more than a hundred thousand calls in total, but the first of the two inner calls is finished before the second begins. So the call stack holds one call per size."

**Nuance:** I ran n = 16 with the stack limited to 256 KB, and it finished.

## 10. Follow-up questions the interviewer might ask

**"What is move number m?"**
Approach 3 answers it from the bits of m in O(1) time and memory. Without the bits, you can go down the recursion: compare m with the middle move, and continue in the first or the second half. That takes O(n) time.

**"Only moves between neighbouring stacks are allowed."**
Then a disk needs two moves to get from 1 to 3, over stack 2. To move n disks: n − 1 disks to 3, the largest to 2, n − 1 disks back to 1, the largest to 3, n − 1 disks to 3. That is 3 · T(n − 1) + 2 = 3^n − 1 moves. O(3^n) time, O(n) memory. It visits every one of the 3^n positions once.

**"There are four stacks."**
Move some k disks aside using all four stacks, move the other n − k with the three remaining stacks, then move the k disks on top. Try every k and take the best: O(n²) time and O(n) memory for the table of the minimum. This is the Frame–Stewart method. For 16 disks it needs 161 moves instead of 65,535.

**"The disks start in any legal position."**
Go from the largest disk to the smallest. If it is already on its goal, go on. If not, all smaller disks must go to the third stack, which becomes the new goal for them. Then the disk moves, and a complete tower of the smaller ones follows on top. O(n) time for the number of moves, and at most 2^n − 1 moves to print. O(n) memory.

**"Do it without recursion."**
Use Approach 3, or the rule with the smallest disk. You can also keep your own stack of open calls. O(2^n) time, with O(1) or O(n) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting with the smallest disk.** "First I move disk 1, then …" leads to many cases. Ask about the largest disk.
- **Following every call in your head.** Trust the smaller call. Check the base case and one level, and then trace n = 2.
- **Leaving out the minimum.** "It works" and "it is the shortest" are two claims. The statement asks for the second one.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Not exchanging the roles of the stacks
> If the first call also goes to `to`, n = 2 prints `1 3`, `1 3`, `2 3`. The second move puts the large disk on the small one, and the third takes a disk from an empty stack.

> [!MISTAKE] Forgetting the parentheses in the count
> `1 << n - 1` means 2^(n−1) in Java. For n = 3 the program announces 4 moves and then prints 7. For n = 1 the result is 1, which is right by luck.

- **Stopping at `count == 1` without printing a move:** n = 2 prints only `1 3`, one move instead of three.
- **Starting the last call from `from`** instead of `spare`: n = 2 prints `1 2`, `1 3`, `1 3`. The last move takes a disk from an empty stack.
- **Calling `move(n, 1, 2, 3)`:** the tower ends on the middle stack. For n = 2: `1 3`, `1 2`, `3 2`.
- **In Approach 3, using the same step for all disks:** n = 2 prints `1 3`, `1 3`, `3 2`. The second move puts the large disk on the small one.

## 12. Pattern recognition

**The pattern:** recursion with exchanged roles. Find the one step that every solution must contain. What comes before and after it is the same problem, one size smaller.

**Signals in the problem statement:**

- A task for n that contains the task for n − 1, possibly twice.
- "Minimum number of moves" together with a small n: an exponential answer is expected.
- A list of steps has to be printed, not only counted.

**Related problems in this list:**

- [[cses-gray-code|Gray Code]]: the smaller answer twice, with one change in the middle. The position that changes follows the same rule as the disk that moves.
- [[nc-reverse-linked-list|Reverse Linked List]]: its recursive version also trusts the call for the smaller rest and then does one step.
- [[nc-pow-x-n|Pow(x, n)]]: also reduces the problem to a smaller one, but needs one call instead of two, so it is fast.
- [[nc-subsets|Subsets]]: two choices for each item give 2^n results.

**Takeaway:** when a problem looks tangled, look at the hardest object in it. Ask what must be true in the moment when it moves.

## 13. 60-second revision card

**Key insight:** when the largest disk moves, all others lie on the third stack. So: n − 1 disks aside, the largest disk, n − 1 disks on top.

**Invariant:** a call moves only its own smallest disks. All others are larger and behave like the floor.

**Complexity:** 2^n − 1 moves, which is the minimum. O(2^n) time, O(n) call stack.

**Code skeleton:**

```java title="Tower of Hanoi: aside, largest, on top"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        StringBuilder out = new StringBuilder();
        out.append((1 << n) - 1).append('\n');
        move(n, 1, 3, 2, out);
        System.out.print(out);
    }

    static void move(int count, int from, int to, int spare, StringBuilder out) {
        if (count == 0) return;
        move(count - 1, from, spare, to, out);                   // aside
        out.append(from).append(' ').append(to).append('\n');    // largest
        move(count - 1, spare, to, from, out);                   // on top
    }
}
```

**Main traps:**

- The first call goes to `spare`, the second starts from `spare`.
- `(1 << n) - 1` needs its parentheses.
- Base case: zero disks.
- Explain why it is the minimum.

**What to say in one breath:** "The largest disk can move only when the n − 1 others are on the third stack. So I move them aside, move the largest disk, and move them on top, with the same method for the smaller towers. Every solution must do that, so 2^n − 1 moves is the minimum. The time is the size of the output, and the recursion is n deep."
