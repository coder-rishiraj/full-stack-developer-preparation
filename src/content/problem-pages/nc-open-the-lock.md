---
problemId: nc-open-the-lock
title: Open The Lock
source: neetcode
sourceUrl: https://leetcode.com/problems/open-the-lock/
difficulty: medium
patterns: [graphs, bfs]
relatedLessons: [a8-bfs, a8-multi-source-bfs, a1-hashset, a5-queue, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A lock has four wheels. Each wheel shows a digit from 0 to 9, and it can be turned one step forwards or backwards. The wheels are round: after 9 comes 0, and before 0 comes 9. At the beginning the lock shows `0000`. You also get a list of codes that block the lock. As soon as the lock shows one of them, no wheel moves any more. Return the smallest number of turns that brings the lock to the code `target`, or `-1` if that is impossible.

**Example 1**

- Input: `deadends = ["0201", "0101", "0102", "1212", "2002"]`, `target = "0202"`
- Output: `6`
- Why: without the blocked codes, 4 turns would be enough. But the short ways lead through blocked codes, so the lock has to take a detour, for example `0000`, `1000`, `1100`, `1200`, `1201`, `1202`, `0202`.

**Example 2**

- Input: `deadends = ["8888"]`, `target = "0009"`
- Output: `1`
- Why: the last wheel is turned backwards once, from 0 to 9.

**Example 3**

- Input: `deadends = ["8887", "8889", "8878", "8898", "8788", "8988", "7888", "9888"]`, `target = "8888"`
- Output: `-1`
- Why: all eight codes that are one turn away from the target are blocked.

**What the problem statement guarantees**

- There are 1 to 500 blocked codes.
- Each blocked code and the target consist of exactly 4 digits.
- The target is not in the list of blocked codes.

The statement does *not* say that `0000` is free.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The story is about a lock, and the main step is to see what is behind the story.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down all codes that you can get from `0000` with one turn. How many are there?
3. How many different codes exist? What does this number tell you about the possible solutions?
4. Decide how you turn one digit forwards and backwards, so that 9 and 0 work too.
5. Write the code, then trace it on `deadends = ["0001", "0009", "0010", "0090", "0100", "0900", "1000"]` and `target = "8001"`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Draw a dot for each code, and a line between two codes if one turn leads from one to the other. What is a blocked code in this drawing? And what are you looking for?

> [!HINT] Hint 2: the kind of tool you need
> Look at all codes with 1 turn, then all new codes with 2 turns, and so on. You need a line of codes that are waiting, and a way to recognise codes that you have seen before.

> [!HINT] Hint 3: almost the whole plan
> Put all blocked codes into the collection of seen codes. If `0000` is among them, return −1. Otherwise start a queue with `0000`. Handle the queue in rounds, one round per turn. For each code, build the eight codes that are one turn away, and add those that have not been seen. When you take the target out, the number of the round is the answer.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `6`, `1` and `-1` for the three examples
- [ ] It returns `-1` if `0000` is blocked, and `0` if the target is `0000`
- [ ] One turn backwards from 0 gives 9
- [ ] No code enters the queue twice
- [ ] I can say how many codes my solution looks at in the worst case

## 3. Interview script: understand the problem (≈3 min)

**Me:** Four wheels, each with the digits 0 to 9 in a circle. One move turns one wheel by one step. I want the fewest moves from `0000` to the target. If the lock ever shows a blocked code, it's stuck. Is that right?

**Interviewer:** Yes.

**Me:** Can `0000` be blocked itself?

**Interviewer:** It can. What would you return?

**Me:** The lock shows it at the beginning, so it's stuck before the first turn. Then it's −1. And if the target is `0000`?

**Interviewer:** Then it's already open.

**Me:** So 0. Both can't happen together, because the target is never blocked. The codes are strings with leading zeros?

**Interviewer:** Always exactly four digits.

**Me:** So there are 10,000 codes in total. That's small. Even without the limit on the blocked codes, I can afford to look at every code. Let me think about distances without blocked codes. For one wheel, the way to digit d takes d steps forwards or 10 − d steps backwards, whichever is less. That's at most 5. So four wheels need at most 20 turns.

**Interviewer:** And with blocked codes?

**Me:** Then I can't add up the wheels any more. In the first example, `0202` would need 2 + 2 = 4 turns, but the answer is 6. The order of the turns matters, because it decides which codes the lock shows on the way. So I have to search.

Each code has eight neighbours: four wheels with two directions.

```text
one turn from 0000                    one turn from 0202

wheel 1:   1000  9000                 1202  9202
wheel 2:   0100  0900                 0302  0102 (blocked in Example 1)
wheel 3:   0010  0090                 0212  0292
wheel 4:   0001  0009                 0203  0201 (blocked in Example 1)
```

The codes are the vertices of a **graph**, and the turns are its edges. The graph is never written down, because the rule for a turn tells you the neighbours. This is called an implicit graph, and the lesson [[a8-multi-source-bfs|Multi-Source BFS and Grids]] shows more of them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| Codes have exactly 4 digits | 10^4 codes with 8 neighbours each: 80,000 steps for the whole graph. |
| 1 to 500 blocked codes | At most a twentieth of all codes. A lookup in a list of 500 for each step would still be possible, but a set or a table is better. |
| The target is not blocked | I do not have to define what an unreachable, blocked target means. |
| Only digits | Each code can be read as a number from 0 to 9999. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `0000` can be blocked | One check before the search. The answer is −1. |
| The target can be `0000` | The answer is 0. The check for the target must include the start. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The list of blocked codes may contain duplicates | Nothing forbids it. A set or a table does not care. |
| The input array must not be changed | I only read it. |

### Edge cases I will keep in mind

- `0000` is blocked: `["0000"]`, target `8888`.
- The target is `0000`: `["8888"]`, target `0000`.
- One turn backwards over 0: `["8888"]`, target `0009`.
- The start is closed in: all eight neighbours of `0000` blocked, target `5555`.
- The target is closed in: Example 3.
- The farthest target: `["8888"]`, target `5555`, which needs 20 turns.

## 4. Think out loud: from first idea to best solution

> "Trying all sequences of turns makes no sense: there are 8 choices per turn, and a sequence can go in circles forever. But there are only 10,000 codes. So I can keep a number per code. The naive way repairs all numbers in rounds. The better way finds the codes in the order of their distance. Then I can still save work with the representation, and with a search from both ends."

### Approach 1: Repair a table of all codes in rounds

#### What I say out loud

> "I keep an array with 10,000 entries, the fewest turns known for each code. `0000` has 0. I go over all codes, and if a neighbour offers a smaller number plus 1, I take it. I repeat that until nothing changes. The answer stands in the entry of the target."

#### Intuition

This is honest manual work: a big table, and a rule that every entry must fulfil. If one turn leads from code x to code y, their numbers may differ by at most 1. Repairing an entry that breaks the rule is called **relaxation**.

A code is used as an array index here: `0202` is entry 202. To turn a wheel, take the digit out of the number, change it, and put it back:

```text
code 0909, wheel for the tens (place = 10)

digit      = 0909 / 10 % 10 = 0
forwards   = (0 + 1) % 10 = 1      ->  0919
backwards  = (0 + 9) % 10 = 9      ->  0999
```

Nine steps forwards are the same as one step backwards, because the wheel is round. `(digit - 1) % 10` would be −1 for the digit 0 in Java.

#### Algorithm

1. All entries unknown, `turns[0] = 0`. Then mark the blocked codes as dead. If `0000` is blocked, its 0 is overwritten.
2. If `0000` is not dead, do rounds: for every code that is not dead, look at its eight neighbours, and take the best known number plus 1 if it is smaller.
3. Stop after a round without a change.
4. Return the entry of the target, or −1 if it is unknown.

#### Why it is correct

- **No number is too small:** a number is only written if a neighbour was reached with one turn less. So there is a real sequence of turns behind it, and it never passes a dead code.
- **At the end no number is too large:** take a shortest sequence of turns. Its first code has the right number 0. If one code on it is right and the next one were too large, the last round would have changed it.

#### Dry run

`deadends = ["0001", "0009", "0010", "0090", "0100", "0900", "1000"]`, `target = "8001"`. Only one turn is possible at the beginning: to `9000`.

| Round | Codes with a number after it | 9000 | 8000 | 9001 | 8001 | What happens |
|---|---|---|---|---|---|---|
| 1 | 1,001 | 1 | ? | 2 | ? | the codes from 9000 to 9999 follow each other in this pass, so all get a number |
| 2 | 9,966 | 1 | 2 | 2 | 3 | 8000 stands before 9000 in the array, so it had to wait for this round |
| 3 | 9,993 | 1 | 2 | 2 | 3 | many other numbers are still too large |
| 4 to 14 | 9,993 | 1 | 2 | 2 | 3 | fewer and fewer repairs |
| 15 | 9,993 | 1 | 2 | 2 | 3 | no change, stop |

It returns `3`. The right number was there after round 2, but the code cannot know that. 9,993 is all codes without the seven blocked ones.

#### Java code

```java title="Approach 1: repair a table of all codes in rounds"
import java.util.Arrays;

class Solution {
    private static final int UNKNOWN = Integer.MAX_VALUE;
    private static final int DEAD = -1;

    public int openLock(String[] deadends, String target) {
        int[] turns = new int[10_000];           // fewest turns known for each code
        Arrays.fill(turns, UNKNOWN);
        turns[0] = 0;
        for (String dead : deadends) turns[Integer.parseInt(dead)] = DEAD;

        boolean changed = turns[0] == 0;         // if 0000 is dead, the lock never moves
        while (changed) {
            changed = false;
            for (int code = 0; code < 10_000; code++) {
                if (turns[code] == DEAD) continue;
                for (int place = 1; place < 10_000; place *= 10) {
                    int digit = code / place % 10;
                    int up = code + ((digit + 1) % 10 - digit) * place;
                    int down = code + ((digit + 9) % 10 - digit) * place;
                    int best = Math.min(value(turns, up), value(turns, down));
                    if (best != UNKNOWN && best + 1 < turns[code]) {
                        turns[code] = best + 1;
                        changed = true;
                    }
                }
            }
        }
        int answer = turns[Integer.parseInt(target)];
        return answer == UNKNOWN || answer == DEAD ? -1 : answer;
    }

    private static int value(int[] turns, int code) {
        return turns[code] == DEAD ? UNKNOWN : turns[code];
    }
}
```

#### Time complexity

**O(R · C · W)** for R rounds, C = 10^4 codes and W = 4 wheels with two directions each. R is at most the number of codes, in theory. In practice I counted 14 rounds for Example 1 and 14 for the target `5555` with only `8888` blocked. That is about 1.1 million looks. So this passes. The next approach needs fewer than 80,000, and its bound does not depend on R.

#### Space complexity

**O(C)**: one array with 10,000 numbers.

#### The bridge to the next approach

> "In the example, the first turn can only lead to `9000`. Then there are seven codes with 2 turns. Why do I look at 10,000 codes to find those seven? They are the neighbours of the code that was new. So I go from the new codes to their neighbours, and don't touch anything else.
>
> And if I finish all codes with 1 turn before those with 2, then every number is right when it's written. I can also stop as soon as the target shows up. I need a queue for the codes that are waiting, and a set for the codes I've seen."

### Approach 2: Breadth-first search over strings

#### What I say out loud

> "I search in rounds. Round 0 is `0000`. I take all codes of the current round out of the queue. For each one I build the eight neighbours as strings. If a neighbour isn't blocked and wasn't seen, it goes into the queue for the next round. When I take out the target, the round number is the answer. Blocked codes and seen codes are treated the same: don't enter. So one set is enough for both."

#### Intuition

This is **[[a8-bfs|breadth-first search]]** (BFS), a search in rings around the start. The [[a5-queue|queue]] always contains one complete ring when a round begins.

```mermaid title="The rings for the dry-run example"
flowchart LR
    A["0000 (0 turns)"] --> B["9000 (1 turn)"]
    B --> C["8000"]
    B --> D["9100"]
    B --> E["9900"]
    B --> F["9010"]
    B --> G["9090"]
    B --> H["9001"]
    B --> I["9009 (these seven: 2 turns)"]
    C --> J["8001 (3 turns): the target"]
```

`9000` also has the neighbour `0000`, but this code has been seen. And `8001` is a neighbour of `9001` as well. It was found from `8000` first, and does not enter a second time.

A [[a1-hashset|HashSet]] answers "have I seen this code?" in constant time on average. Its method `add` returns `false` if the element was in the set before. So `if (closed.add(next))` checks and marks in one step.

#### Algorithm

1. Put all blocked codes into the set `closed`. Try to add `0000`. If it was in the set, return −1.
2. Put `0000` into the queue. For `turns` = 0, 1, 2, …, while the queue is not empty:
3. Take out as many codes as the queue holds at the beginning of the round.
4. If a code is the target, return `turns`. Otherwise add each neighbour that is not in `closed` to `closed` and to the queue.
5. If the queue gets empty, return −1.

#### Why it is correct

- **Invariant:** at the beginning of round t, the queue holds exactly the codes whose shortest sequence has t turns. For t = 0 this is `0000`. A code with distance t + 1 has a neighbour with distance t, so it is found in round t. It cannot have been found earlier, because then its distance would be smaller.
- So the round in which the target comes out is its distance.
- **−1 is right:** when the queue is empty, all codes in reach have been taken out, and the target was not among them.
- **Blocked codes are never shown,** since they are in `closed` from the start.

#### Dry run

The same input.

| turns | Codes in the queue at the start of the round | What happens |
|---|---|---|
| 0 | `0000` | seven neighbours are blocked, `9000` is added |
| 1 | `9000` | adds `8000`, `9100`, `9900`, `9010`, `9090`, `9001`, `9009` |
| 2 | these seven codes | together they add 25 new codes, the first six from `8000`: `7000`, `8100`, `8900`, `8010`, `8090`, `8001` |
| 3 | 25 codes | the sixth one is `8001`: return 3 |

(`8000` adds one more code, `8009`, after `8001`.) 15 codes were taken out, instead of 15 rounds with 10,000 codes.

#### Java code

```java title="Approach 2: breadth-first search over strings"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public int openLock(String[] deadends, String target) {
        Set<String> closed = new HashSet<>(Arrays.asList(deadends));   // dead, or already found
        if (!closed.add("0000")) return -1;      // the lock is stuck before the first turn
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add("0000");
        for (int turns = 0; !queue.isEmpty(); turns++) {
            for (int left = queue.size(); left > 0; left--) {          // all codes at this distance
                String code = queue.remove();
                if (code.equals(target)) return turns;
                for (String next : neighbours(code)) {
                    if (closed.add(next)) queue.add(next);
                }
            }
        }
        return -1;
    }

    /** The 8 codes that are one turn away. */
    private static List<String> neighbours(String code) {
        List<String> result = new ArrayList<>();
        char[] wheels = code.toCharArray();
        for (int i = 0; i < 4; i++) {
            char old = wheels[i];
            wheels[i] = old == '9' ? '0' : (char) (old + 1);
            result.add(new String(wheels));
            wheels[i] = old == '0' ? '9' : (char) (old - 1);
            result.add(new String(wheels));
            wheels[i] = old;                     // put the wheel back before turning the next one
        }
        return result;
    }
}
```

#### Time complexity

**O(C · W²) expected, assuming hash codes spread well**, for C = 10^4 codes and W = 4 wheels. Each code is taken out once and builds 2W = 8 strings with W characters each. For the farthest target, `5555` with `8888` blocked, 9,999 codes were taken out, so about 80,000 strings were built. The set operations are constant only on average.

#### Space complexity

**O(C · W)**: the set can hold all 10,000 strings, and the queue holds a part of them.

#### The bridge to the next approach

> "This is a good answer. What does it still waste? For each code I build eight strings, and seven or eight of them are thrown away when most codes have been seen. Each one is hashed as well. But a code with four digits is a number between 0 and 9999. There are so few that I can use the number as an index. Then the set becomes a `boolean` array, and turning a wheel is arithmetic."

### Approach 3: Breadth-first search over numbers (recommended)

#### What I say out loud

> "Same search, but a code is an `int` from 0 to 9999. `closed` is a `boolean` array with 10,000 entries. To turn a wheel, I take the digit at its place, compute the new digit modulo 10, and put it back. No strings, no hashing, and the bound holds in the worst case."

#### Intuition

The search does not care what a code looks like. It needs two things: the neighbours, and a fast "seen before?". If the possible states can be numbered from 0 to C − 1 without large gaps, an array is the simplest set there is.

`parseInt("0202")` gives 202. The leading zeros disappear, but nothing is lost, because every code has exactly four digits. The arithmetic for one wheel is the one from Approach 1. Here it is written with `rest`, the code with a 0 on this wheel:

```text
code = 9001, place = 1000

digit = 9001 / 1000 % 10 = 9
rest  = 9001 - 9 * 1000  = 1
up    = 1 + (9 + 1) % 10 * 1000 = 1        the code 0001
down  = 1 + (9 + 9) % 10 * 1000 = 8001     the code 8001
```

#### Algorithm

1. Mark all blocked codes in `closed`. If `closed[0]`, return −1.
2. Put 0 into an `int` queue with 10,000 places and mark it.
3. Work in rounds, as in Approach 2. `end` remembers where the current round ends in the queue.
4. For each code and each place 1, 10, 100, 1000: compute `up` and `down`, and add them if they are not closed.
5. Return the round in which the target is taken out, or −1.

#### Why it is correct

The mapping between codes and numbers is one to one: every number from 0 to 9999 stands for one code, with leading zeros added. The neighbours are the same eight codes. So this is the same search as Approach 2, and its argument holds. A code enters the queue only once, because it is closed at the same moment. So 10,000 places are enough.

**The 20-second version to say to the interviewer:**

> "Each code is a vertex, each turn is an edge, and blocked codes are removed. I need a shortest path in a graph with 10,000 vertices, where all edges cost the same. That's breadth-first search from `0000`. I finish all codes with t turns before those with t + 1, so the round in which I meet the target is the smallest number of turns. I use the code as an array index, so checking and marking is one array access."

#### Dry run

The same input. The neighbours are now built from the last wheel to the first, so the order within a round is different from Approach 2.

| turns | Round | What happens |
|---|---|---|
| 0 | `0000` | adds `9000` |
| 1 | `9000` | adds `9001`, `9009`, `9010`, `9090`, `9100`, `9900`, `8000` |
| 2 | these seven codes | add 25 codes. The first six are `9002`, `9011`, `9091`, `9101`, `9901` and `8001`, all from `9001` |
| 3 | 25 codes | the sixth one is `8001`: return 3 |

The rounds contain the same codes as before, only in another order. The answer depends on the round, not on the order inside it.

#### Java code

```java title="Approach 3: breadth-first search over numbers (recommended)"
class Solution {
    public int openLock(String[] deadends, String target) {
        boolean[] closed = new boolean[10_000];  // dead, or already found
        for (String dead : deadends) closed[Integer.parseInt(dead)] = true;
        if (closed[0]) return -1;                // the lock is stuck before the first turn
        int goal = Integer.parseInt(target);

        int[] queue = new int[10_000];           // every code enters at most once
        int head = 0, tail = 0;
        closed[0] = true;
        queue[tail++] = 0;
        for (int turns = 0; head < tail; turns++) {
            for (int end = tail; head < end; head++) {                 // all codes at this distance
                int code = queue[head];
                if (code == goal) return turns;
                for (int place = 1; place < 10_000; place *= 10) {     // units, tens, hundreds, thousands
                    int digit = code / place % 10;
                    int rest = code - digit * place;                   // the code with a 0 on this wheel
                    int up = rest + (digit + 1) % 10 * place;
                    int down = rest + (digit + 9) % 10 * place;
                    if (!closed[up]) {
                        closed[up] = true;
                        queue[tail++] = up;
                    }
                    if (!closed[down]) {
                        closed[down] = true;
                        queue[tail++] = down;
                    }
                }
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(C · W)** in the worst case, plus the time to read the blocked codes. Each of the C = 10^4 codes is taken out at most once and computes 2W = 8 neighbours. That is at most 80,000 checks. For Example 1, 723 codes were taken out. The average over all targets with only `8888` blocked is 5,000 codes, half of the lock.

#### Space complexity

**O(C)**: 10,000 `boolean`s and 10,000 `int`s, about 50 KB.

#### The bridge to the next approach

> "For this lock I'm done. But the rings grow quickly: 1, 8, 32, 88, 192, and so on. Most of the work is in the last rings, far away from the start. With more wheels, that would be a problem. I know the target, and I'm not using it until I hit it. If I also search from the target, the two searches meet in the middle, and both stay in their small rings."

### Alternative: search from both ends

This is useful when the number of states is large and both ends are known, for example a lock with eight wheels. For four wheels it is an extra.

#### What I say out loud

> "I keep two rings, one around `0000` and one around the target. In each turn I extend the smaller ring by one step. If a step hits a code of the other side, the two ways are joined, and the number of extensions so far is the answer. If one ring becomes empty, this side is closed in, and the answer is −1."

#### Intuition

A turn can be undone, so the way from the target to `0000` is as long as the way back. It does not matter which side makes the next step.

```text
Example 1: the size of the two rings before each step

step   ring around 0000    ring around 0202    extended side
1              1                   1           start
2              8                   1           target
3              8                   6           target
4              8                  28           start
5             31                  28           target
6             31                  84           start: meets the other ring
```

Six steps, so the answer is 6. Only 45 codes were taken out, against 723 with one search.

#### Algorithm

1. One table for all codes: free, dead, found from the start, found from the target.
2. Return −1 if `0000` is blocked, and 0 if the target is `0000`.
3. For `turns` = 1, 2, …: take the side with the smaller ring. For each code in it and each neighbour: if the neighbour belongs to the other side, return `turns`. If it is free, mark it and put it into the new ring.
4. If a ring is empty, return −1.

#### Why it is correct

- After a steps on one side and b steps on the other, the first side has found all codes within distance a of `0000`, and the second all codes within distance b of the target.
- **The answer is a possible number of turns:** if a code x of ring a has a neighbour y found by the other side, there is a way with a + 1 + b turns, where b is the number of completed steps of that side. This is the value of `turns`. Could y be from an earlier ring of the other side? Then there would be a shorter way.
- **There is no shorter way:** suppose there is one with at most a + b turns. Its code after a turns has distance at most a from the start and at most b from the target. So both sides would have found it, and the search would have ended when the second side reached it.
- **−1 is right:** an empty ring means that this side has found everything that it can reach, without meeting the other one.

#### Dry run

The same input as before, with the target `8001`.

| turns | Ring around the start | Ring around the target | Extended | What happens |
|---|---|---|---|---|
| 1 | `0000` | `8001` | start | finds `9000` |
| 2 | `9000` | `8001` | start | finds seven codes, among them `8000` |
| 3 | 7 codes | `8001` | target | its neighbour `8000` belongs to the start side: return 3 |

Three codes were taken out.

#### Java code

```java title="Alternative: search from both ends"
import java.util.Arrays;

class Solution {
    private static final int DEAD = 3;

    public int openLock(String[] deadends, String target) {
        int[] side = new int[10_000];            // 0 = free, 1 = found from 0000, 2 = found from the target
        for (String dead : deadends) side[Integer.parseInt(dead)] = DEAD;
        int goal = Integer.parseInt(target);
        if (side[0] == DEAD) return -1;
        if (goal == 0) return 0;

        int[][] ring = {null, {0}, {goal}};      // ring[1] and ring[2]: the outermost codes of each side
        side[0] = 1;
        side[goal] = 2;
        for (int turns = 1; ring[1].length > 0 && ring[2].length > 0; turns++) {
            int me = ring[1].length <= ring[2].length ? 1 : 2;         // extend the smaller side
            int[] found = new int[8 * ring[me].length];
            int count = 0;
            for (int code : ring[me]) {
                for (int place = 1; place < 10_000; place *= 10) {
                    int digit = code / place % 10;
                    int rest = code - digit * place;
                    for (int turn = 1; turn <= 9; turn += 8) {         // +1 and +9, which is one step back
                        int next = rest + (digit + turn) % 10 * place;
                        if (side[next] == 3 - me) return turns;        // the two sides meet
                        if (side[next] != 0) continue;
                        side[next] = me;
                        found[count++] = next;
                    }
                }
            }
            ring[me] = Arrays.copyOf(found, count);
        }
        return -1;                               // one side is closed in
    }
}
```

#### Time complexity

**O(C · W)** in the worst case, the same bound as before. The gain is in the typical case. With only `8888` blocked, the average over all targets was 802 codes taken out instead of 5,000. For the farthest target, `5555`, it was 7,490 instead of 9,999, so there it saves little. In Example 3 the target is closed in, and it needed 2 codes instead of 9,991.

#### Space complexity

**O(C)** for the table and the two rings.

## 5. Comparison table

C = 10^W codes, W = 4 wheels, R = number of rounds until nothing changes.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Repair a table in rounds | O(R · C · W), R = 14 in my runs | O(C² · W), if R grew to C | O(C) |
| 2. BFS over strings | O(C · W²), assuming hash codes spread well | more if many codes collide in the set | O(C · W) |
| 3. BFS over numbers | O(C · W) | O(C · W) | O(C) |
| Alternative: from both ends | O(C · W), often far fewer codes | O(C · W) | O(C) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Repair in rounds | No queue, no set | Always looks at all codes; cannot stop early | To check the others |
| 2. BFS over strings | Easy to write; works for any alphabet | Builds and hashes many strings | If the codes are not digits, or as your first version |
| 3. BFS over numbers | No strings, no hashing, firm bound | Digit arithmetic needs care | The answer |
| Alternative: from both ends | Much smaller rings | More code, and the end condition is easy to get wrong | Many wheels, and a known target |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you feel safer with strings, Approach 2 is fine too. Both visit the same codes, and the difference is a constant factor. Tell the interviewer that you know it.

**Is it optimal?** For a lock with blocked codes in any arrangement, a search has to look at a large part of the codes in the worst case. The blocked codes are at most 500 here, so one could look for shortcuts. With 10,000 codes there is no reason to.

**When another one is better in practice:** with more wheels, C grows by a factor of 10 per wheel. With eight wheels there are 10^8 codes. Then the search from both ends, with sets instead of arrays, is the better choice.

**Where to stop:** after Approach 3. Describe the search from both ends in two sentences, and write it only if you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "First the blocked codes. They go into the same array as the visited ones, because the search treats them the same way."

> "I check `0000` before I start. If I forget that, the search would leave a code that can't be left."

> "`end = tail` at the beginning of a round. Everything before `end` has the current number of turns, everything added later has one more."

> "One step back is plus 9 modulo 10. I don't subtract, because the remainder of a negative number is negative in Java."

> "I test for the target when I take a code out. So the start is tested too, and target `0000` gives 0."

### Testing out loud

**Example 1 (normal case):** the rounds have 1, 8, 31, 86, 190 and 356 codes, and the target is found in round 6. Returns `6`. Correct. Without blocked codes the second round would have 32 codes. `0101` is missing.

**Example 2, over the zero:** `0009` is `rest = 0` plus (0 + 9) % 10 = 9. It is found in round 1. Returns `1`. Correct.

**Example 3, the target is closed in:** 9,991 codes are taken out, all that are neither blocked nor `8888`. The queue is empty. Returns `-1`. Correct.

**`0000` is blocked:** `["0000"]`, target `8888`. `closed[0]` is set. Returns `-1` at once. Correct.

**The target is `0000`:** it is the first code taken out, in round 0. Returns `0`. Correct.

**The start is closed in:** all eight neighbours of `0000` blocked, target `5555`. `0000` adds nothing, and the queue is empty. Returns `-1`. Correct.

**The farthest target:** `5555` with `8888` blocked. All 9,999 free codes are taken out, and the last round has one code. Returns `20`. Correct, that is 4 · 5.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Round wheels, blocked start, target `0000` |
| Find the graph | 4 min | 10,000 codes, eight neighbours, equal cost |
| Choose the search | 4 min | Rounds, one collection for blocked and seen codes |
| Code | 12 min | Neighbours of a code, the search |
| Trace | 5 min | Example 1 roughly, wrap-around, blocked start |
| Challenges and follow-ups | 15 min | Both ends, more wheels, the sequence itself |
| Reserve | 2 min | |

**Where the time should go:** say the word "graph" early, and give the number of vertices and edges. After that, everything is a known method. The rest of the risk is in the digits, so test the step from 0 to 9.

**If you get stuck:**

1. Forget the blocked codes for a moment, and write the search without them. Then add them to the set.
2. If the digit arithmetic fails, use a `char` array and two `if`s. It is longer, but hard to get wrong.
3. If you do not see the graph, list the codes with 1 and 2 turns by hand.

## 9. Interviewer challenges

### About the idea

#### Why can't you add up the turns that each wheel needs?

**What they are testing:** whether you see what the blocked codes change.

**How to reason:** without blocked codes the wheels are independent. Find a case where the sum is wrong.

**What I say:** "Without blocked codes that works: each wheel needs the smaller of d and 10 − d. For `0202` that's 4. But a blocked code depends on all four wheels together, so the wheels are no longer independent. In Example 1, all ways with 4 turns run into a blocked code, and the answer is 6."

**Nuance:** the sum is still useful. It is a lower limit for the remaining turns, so it can guide a search that looks at promising codes first (A*).

#### Why breadth-first and not depth-first search?

**What they are testing:** whether you connect "fewest" with the right search.

**How to reason:** depth-first search with marks finds each code once, but possibly at the end of a very long sequence.

**What I say:** "I want the fewest turns, and all turns cost the same. Breadth-first search finds codes in the order of their distance. A depth-first search could turn the first wheel around and around and reach the target after hundreds of turns. It would answer whether the lock can be opened, not how fast. And it could be thousands of calls deep."

**Nuance:** without marks, a depth-first search would need a limit for its depth, because it can go in circles forever.

### About the details

#### Is it correct to put blocked and visited codes into one set?

**What they are testing:** whether you simplify for a reason.

**How to reason:** list what the search does with a blocked code, and what it does with a visited one.

**What I say:** "In both cases the search must not enter the code. It never asks for the reason. So one set is enough. The only place where the difference matters is the start: if `0000` is in the set before the search begins, it's blocked, and I return −1."

**Nuance:** if you have to report how many blocked codes were touched, keep them apart.

#### In the search from both ends, why do you finish the numbers per ring, and not per code?

**What they are testing:** whether you understand the end condition of this variant.

**How to reason:** the answer is the number of steps of both sides together. It must be the same for every contact in one step.

**What I say:** "All codes in one ring have the same distance. So whichever contact I see first in this step, the total is the same: completed steps of both sides, plus the current one. If I alternated between the sides after each single code, the first contact might not belong to a shortest way."

**Nuance:** choosing the smaller ring only saves work. The answer is the same if the sides take turns.

## 10. Follow-up questions the interviewer might ask

**"Return the sequence of codes, too."**
Store for each code from which code it was found, in an `int` array. Walk back from the target and reverse. O(C · W) time, O(C) space. [[cses-message-route|Message Route]] shows the way back.

**"The lock has 8 wheels."**
There are 10^8 codes. An array of bits still fits into memory, about 12 MB, but one search may need close to 10^9 steps. Search from both ends, with sets for the codes found. If few codes are blocked, the rings meet long before they are large.

**"Many targets, the same blocked codes."**
Run one search from `0000` without stopping, and keep the number of turns for each code. Then every target is a lookup: O(C · W) once, O(1) per target.

**"A turn of the first wheel takes two seconds, the others one."**
The rounds no longer match the time. Use [[a8-dijkstra|Dijkstra's algorithm]]: a priority queue ordered by total time, O(C · W · log C). Or replace each slow turn by two steps with a state in between.

**"You may press a button at most once to ignore a blocked code."**
The state becomes the code plus one bit: button used or not. That gives 20,000 states. O(C · W) time and space, with a factor of 2.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying all sequences by recursion.** Eight choices per turn and up to 20 turns give 8^20 sequences, and circles make them endless.
- **Forgetting that `0000` can be blocked.** Without this check, `["0000"]` with the target `8888` returns `8` instead of `-1` (verified).
- **Counting the wheels separately.** For Example 1 that gives 4 instead of 6.

### Implementation mistakes

> [!MISTAKE] Not turning the wheel back
> If you build neighbours in a `char` array, restore each digit before you change the next one. Without the line `wheels[i] = old`, the turns of several wheels add up. Example 1 then returns `10` instead of `6` (verified). Sometimes the answer gets too small instead: `["8888"]` with the target `5555` returns `5` instead of `20` (verified).

- **No step between 9 and 0.** Example 2 then returns `9` instead of `1` (verified). Example 1 still gives 6, so it does not show this mistake.
- **`(digit - 1) % 10`.** For the digit 0 this is −1 in Java, and the code ends with an `ArrayIndexOutOfBoundsException` (verified). Use `(digit + 9) % 10`.
- **Ignoring the blocked codes in the search.** Example 1 returns `4` (verified).
- **Marking a code when it is taken out.** Then a code can be in the queue several times, and an array with 10,000 places can be too small.
- **In the search from both ends, forgetting that both ends can be equal.** Without the check for `0000` as the target, the result is `2` instead of `0` (verified).

## 12. Pattern recognition

**The pattern:** the fewest moves from one state to another. The states are vertices, the moves are edges, and nobody gives you the graph. Breadth-first search on states.

**Signals in the problem statement:**

- "Minimum number of turns", "fewest moves", "shortest transformation".
- A start state, a goal state, and a short list of allowed moves.
- Forbidden states.
- A small number of possible states. Always count them.

**Related problems in this list:**

- [[nc-word-ladder|Word Ladder]]: the states are words, and the search from both ends pays off more.
- [[cses-knight-moves-grid|Knight Moves Grid]]: the states are squares, with eight moves as well.
- [[cses-message-route|Message Route]]: the same search on a graph that is given as a list.
- [[cses-swap-game|Swap Game]]: the states are complete boards, and storing them is the difficulty.
- [[nc-rotting-oranges|Rotting Oranges]]: rounds of the queue as units of time.

**Takeaway:** ask what a state is, how many there are, and which states are one move away. If all moves cost the same, breadth-first search does the rest.

## 13. 60-second revision card

**Key insight:** 10,000 codes with 8 neighbours each form a small graph. Fewest turns means breadth-first search from `0000`.

**Invariant:** at the beginning of round t, the queue holds exactly the codes that need t turns.

**Complexity:** O(C · W) time and O(C) space for C = 10^4 codes and W = 4 wheels.

**Code skeleton:**

```java title="Open The Lock, codes as numbers" fragment="public int openLock(String[] deadends, String target)"
boolean[] closed = new boolean[10_000];
for (String dead : deadends) closed[Integer.parseInt(dead)] = true;
if (closed[0]) return -1;
int[] queue = new int[10_000];
int head = 0, tail = 1;                                  // queue[0] = 0, the code 0000
closed[0] = true;
for (int turns = 0; head < tail; turns++) {
    for (int end = tail; head < end; head++) {
        int code = queue[head];
        if (code == Integer.parseInt(target)) return turns;
        for (int place = 1; place < 10_000; place *= 10) {
            int digit = code / place % 10, rest = code - digit * place;
            for (int turn = 1; turn <= 9; turn += 8) {   // +1, and +9 which is -1
                int next = rest + (digit + turn) % 10 * place;
                if (closed[next]) continue;
                closed[next] = true;
                queue[tail++] = next;
            }
        }
    }
}
return -1;
```

**Main traps:**

- `0000` blocked gives −1, target `0000` gives 0.
- One step back is `(digit + 9) % 10`.
- Mark a code when it enters the queue.
- With a `char` array, put the digit back.

**What to say in one breath:** "Every code is a vertex, and a turn of one wheel is an edge, so each code has eight neighbours. I run breadth-first search from `0000`, with the blocked codes marked as visited from the start. The round in which I take out the target is the smallest number of turns. There are only 10,000 codes, so it's at most 80,000 steps."
