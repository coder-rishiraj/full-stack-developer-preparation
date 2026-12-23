---
problemId: cses-teleporters-path
title: Teleporters Path
source: cses
sourceUrl: https://cses.fi/problemset/task/1693
difficulty: medium
patterns: [graphs, euler-path, hierholzer, directed-graph, stack]
relatedLessons: [a8-euler-path, a8-graph-representation, a8-bfs, a8-bridges, a5-stack, a6-dfs]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A game has n levels and m teleporters. A teleporter takes you from one level to another one, and it works in one direction only. You start at level 1. You win if you use every teleporter exactly once and are at level n after the last jump.

Print the m + 1 levels of a winning game in the order in which you visit them. If you cannot win, print `IMPOSSIBLE`. If several games win, any of them is accepted.

**Example 1** (the CSES example)

- Input: `5 6`, then the teleporters `1 2`, `1 3`, `2 4`, `2 5`, `3 1`, `4 2`
- Output: `1 3 1 2 4 2 5`
- Why: six jumps, and each of them uses another teleporter. Levels 1 and 2 are visited twice.

**Example 2** (an extra example)

- Input: `3 4`, then the teleporters `1 2`, `2 3`, `3 1`, `1 3`
- Output: `1 3 1 2 3`
- Why: you come to level 3 after the first jump, but three teleporters are still unused. So you go on and come back later. `1 2 3 1 3` is right too.

**Example 3** (an extra example)

- Input: `4 3`, then the teleporters `1 4`, `2 3`, `3 2`
- Output: `IMPOSSIBLE`
- Why: from level 1 you only get to level 4. The other two teleporters are out of reach.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each teleporter from a to b.
- All pairs (a, b) in the input are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you have solved the problem with the mail carrier and the two-way streets, ask at each step what the directions change.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 1 with arrows. Play it, and jump to level 5 as soon as you can. What goes wrong?
3. For each level, count the arrows that leave and the arrows that arrive. Compare the two numbers.
4. Say a first solution. Can you tell before a jump whether it is a bad one?
5. Write a solution that is fast enough, and check its output against the arrows by hand.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each visit in the middle of the game uses one arriving and one leaving teleporter. What must be true for levels 2 to n − 1? What is different at levels 1 and n?

> [!HINT] Hint 2: the kind of tool you need
> If the counts are right, a walk from level 1 can only get stuck at level n. Teleporters that are left over form round trips, and these can be put into the walk at a level on it.

> [!HINT] Hint 3: almost the whole plan
> Keep the walk on a stack. If the level on top has an unused teleporter, use it and push the level where it leads. If not, pop the level and append it to a list. The list has the game from its end to its beginning, so print it in reverse. If it does not have m + 1 levels, print `IMPOSSIBLE`.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 7 levels, from 1 to 5, and each jump exists in the right direction
- [ ] Example 2 is not stopped at the first visit of level 3
- [ ] Example 3 gives `IMPOSSIBLE`
- [ ] `2 2` / `1 2` / `2 1` gives `IMPOSSIBLE`
- [ ] A teleporter from a level to itself does not break the program

## 3. Interview script: understand the problem (≈4 min)

**Me:** Do I win as soon as I get to level n?

**Interviewer:** No. You win if all teleporters have been used, and you are at level n then.

**Me:** So level n can come up in the middle of the game, and I may leave it again.

**Interviewer:** If there is a teleporter that leaves it, yes.

**Me:** May I visit a level several times? And must I visit all levels?

**Interviewer:** You may, and you don't have to. Only the teleporters count.

**Me:** Let me draw Example 1.

```mermaid title="Example 1: level 5 has no way out"
flowchart LR
    L1["1"] --> L2["2"]
    L1 --> L3["3"]
    L2 --> L4["4"]
    L2 --> L5["5"]
    L3 --> L1
    L4 --> L2
```

**Me:** From 2, I can jump to 4 or to 5. If I take 5 first, I'm stuck, and the teleporters around 4 stay unused. So the order matters: first 4 and back, then 5.

**Interviewer:** What about a teleporter from 2 to 1 and another one from 1 to 2?

**Me:** These are two different ones. I have to use both. The statement says that each pair (a, b) is distinct, and (1, 2) and (2, 1) are distinct pairs. By the way, a = b isn't excluded. Can a teleporter lead to its own level?

**Interviewer:** The limits allow it, so be prepared.

**Me:** Then I'd use it at some visit of that level and stay there.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m ≤ 2 · 10^5 | One search per jump would be up to 2 · 10^5 searches. I need about n + m steps in total. |
| 2 ≤ n ≤ 10^5 | Start and goal are always two different levels. That makes the counting rule the same for each input. |
| 1 ≤ a, b ≤ n | a = b is possible. |
| All pairs are different | A path written as levels says exactly which teleporters were used. |
| Any winning path is accepted | I may take the teleporters in any order. |
| Time limit 1 s | Fast input for up to 400,002 numbers, and one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Level n may be visited before the end | I must not stop there. The end is when all teleporters are used. |
| Teleporters work in one direction | One list entry per teleporter, and no second mark as for two-way streets. |
| Levels may be repeated or left out | I mark teleporters, not levels. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There may be parts that cannot be reached from level 1 | The statement does not promise anything else, see Example 3. |
| A level without any teleporter does not matter | The task is only about teleporters. |

### Edge cases I will keep in mind

- One teleporter `1 2` with n = 2: the smallest game that can be won.
- `1 2` and `2 1` with n = 2: all teleporters can be used, but the game ends at level 1.
- A teleporter from level 1 to itself, or from level n to itself.
- Level n in the middle of the game (Example 2).
- Right counts everywhere, but a part out of reach (Example 3).
- A direct teleporter from 1 to n, and levels without teleporters between them.
- Two ways from 1 to n that do not come back: `IMPOSSIBLE`.
- A path of 200,000 jumps: no recursion.

## 4. Think out loud: from first idea to best solution

> "Trying all orders is exponential. The bad move in Example 1 was the jump to 5, because it cut off the teleporters around 4. I can test this before each jump: are all other unused teleporters still in reach? That works without taking anything back, but it's a search per jump. Then I remember the two-way version. There, a walk that got stuck too early was no problem, since round trips could be inserted later. I check what changes with one-way connections: the counting rule, the place where I get stuck, and the order of the output."

A path that uses every edge of a graph once is an **Euler path**. Here the edges have a direction. For a level, the number of teleporters that leave it is its **out-degree**, and the number that arrive is its **in-degree**. I call "out minus in" the **balance** of a level.

[[cses-mail-delivery|Mail Delivery]] is the two-way version. It explains from the beginning why round trips can be inserted into a route. This page repeats the idea briefly and concentrates on the directions.

### Approach 1: Try every order (too slow)

#### What I say out loud

> "I start at level 1. At each level, I try every unused teleporter. If all are used and I'm at level n, I've won. If I'm stuck, I take the last jump back and try another one."

#### Intuition

This is **backtracking**. It plays the game by trial and error.

```mermaid title="Example 1: the jump to 5 comes too early"
flowchart TD
    A["1, 3, 1, 2"] -->|"to 5"| B["1, 3, 1, 2, 5: stuck, 2 left"]
    A -->|"to 4"| C["1, 3, 1, 2, 4"]
    C --> D["1, 3, 1, 2, 4, 2, 5: all used"]
```

Notice that the stuck game ended at level n, which is the right level. It only came there too early.

**How the teleporters are stored:** `head[u]` is the first teleporter that leaves level u, `next[t]` is the one after t in the same list, and `end[t]` is the level where t leads. 0 ends a list. A new teleporter is put in front, so the lists have the newest one first.

#### Algorithm

1. Store the teleporters in lists. The path is `1`.
2. `extend(done)`: `done` teleporters are used, and I'm at the last level u of the path.
3. If all m are used, report success if u is n.
4. Otherwise, for each unused teleporter of u: mark it, append its end, and call `extend(done + 1)`. If that fails, remove the mark.
5. If the first call fails, print `IMPOSSIBLE`.

#### Why it is correct

Every winning game is a sequence of choices of unused teleporters from level 1. The program tries all of them until one wins. It never uses a teleporter twice, because used ones are skipped, and it accepts only games with m jumps that end at n.

#### Dry run

Example 1.

| Call | Path | What happens |
|---|---|---|
| 1 | `1` | the newest teleporter of 1 leads to 3 |
| 2 | `1 3` | to 1 |
| 3 | `1 3 1` | the one to 3 is used, so to 2 |
| 4 | `1 3 1 2` | the newest one leads to 5 |
| 5 | `1 3 1 2 5` | stuck, 4 of 6 used: back to 2 |
| 6 | `1 3 1 2 4` | to 2 |
| 7 | `1 3 1 2 4 2` | to 5 |
| 8 | `1 3 1 2 4 2 5` | 6 of 6 used, and 5 is level n: success |

It prints `1 3 1 2 4 2 5`.

#### Java code

```java title="Approach 1: try every order (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, path;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[u] = first teleporter in the list of level u, 0 = none
        next = new int[m + 1];                              // next[t] = the teleporter after t in the same list
        end = new int[m + 1];                               // end[t] = the level where teleporter t leads
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
        }
        used = new boolean[m + 1];
        path = new int[m + 1];
        path[0] = 1;
        if (!extend(0, m, n)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int u : path) out.append(u).append(' ');
        System.out.println(out.toString().trim());
    }

    /** path[0..done] uses `done` teleporters. Returns true if it can be completed to a win. */
    static boolean extend(int done, int m, int n) {
        int u = path[done];
        if (done == m) return u == n;                       // everything used: are we at level n?
        for (int t = head[u]; t != 0; t = next[t]) {
            if (used[t]) continue;
            used[t] = true;
            path[done + 1] = end[t];
            if (extend(done + 1, m, n)) return true;
            used[t] = false;                                // take the jump back and try another one
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in m** in the worst case. Take k round trips of three jumps, all through level 1, one teleporter from 1 to n, and a separate round trip that nobody can reach. The program tries the k round trips in all k! orders.

I counted the calls: 1,302 for k = 5, 7,826 for k = 6, 54,798 for k = 7 and 438,402 for k = 8. The factor from one row to the next grows with k. The last game has only 28 teleporters.

#### Space complexity

**O(n + m)** for the lists, the marks and the path. The recursion is up to m calls deep, too deep for a long game.

#### The bridge to the next approach

> "The program sees the mistake too late. It jumps to 5, is stuck, and only then goes back. In a larger game, there can be a lot of jumps between a mistake and its discovery. Can I see it before the jump? After the jump to 5, the teleporters 2 → 4 and 4 → 2 are still unused, and I can't get to them any more. That's something I can test with a search."

### Approach 2: Test each jump before taking it (still too slow)

#### What I say out loud

> "First I check the counts. Level 1 needs one more way out than in, level n one more way in than out, and all other levels the same number of both. Then I play. Before a jump, I mark the teleporter as used and search from the level where it leads. If I can still reach all other unused teleporters, the jump is safe, and I take it for good. If not, I try the next one."

#### Intuition

This is **Fleury's algorithm**, here for one-way edges. It never has to take a jump back.

```text
at level 2, unused: 2->5, 2->4, 4->2

jump to 5:   from 5 I can use nothing.        0 of 2 in reach: not safe
jump to 4:   from 4 I can use 4->2, 2->5.     2 of 2 in reach: safe
```

Notice that the test only looks at which teleporters are in reach. It doesn't try orders. The counts guarantee that an order exists.

#### Algorithm

1. Compute the balance (out minus in) of each level. It must be 1 for level 1, −1 for level n, and 0 for all others. Otherwise print `IMPOSSIBLE`.
2. For each of the m jumps from the current level u, go through the unused teleporters of u:
   - Mark it as used, and count the unused teleporters that can be reached from its end.
   - If these are all that are left, jump. Otherwise remove the mark and try the next one.
3. If no teleporter of u is safe, print `IMPOSSIBLE`.

#### Why it is correct

**The counting rule is necessary.** Each visit in the middle of a game uses one teleporter to arrive and one to leave. Level 1 has one more way out, for the start. Level n has one more way in, for the end. Since n ≥ 2, these are two different levels.

**Main fact:** if the counts are right for a player at level u, and all unused teleporters can be reached from u, then the game can still be won. The proof is the construction in Approach 3.

**A safe jump keeps this situation.** After a jump from u to v, the counts are right for a player at v. All others are in reach, because that was tested. So by the main fact, the game can still be won, and there is a safe jump again. It goes on until nothing is left, and the counts say that this happens at level n.

**If no jump is safe at the start,** no first jump can lead to a win, because a win needs all the others to be in reach. So `IMPOSSIBLE` is right. Later in the game this case cannot occur.

#### Dry run

Example 1. The balances are 1, 0, 0, 0, −1.

| At level | Tested jump | In reach | Left | Decision |
|---|---|---|---|---|
| 1 | to 3 | 5 | 5 | jump |
| 3 | to 1 | 4 | 4 | jump |
| 1 | to 2 | 3 | 3 | jump |
| 2 | to 5 | 0 | 2 | not safe, try the next one |
| 2 | to 4 | 2 | 2 | jump |
| 4 | to 2 | 1 | 1 | jump |
| 2 | to 5 | 0 | 0 | jump, all are used |

Seven searches for six jumps. It prints `1 3 1 2 4 2 5`.

#### Java code

```java title="Approach 2: test each jump before taking it (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, queue, seenBy;
    static boolean[] used;
    static int searches = 0;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[u] = first teleporter in the list of level u, 0 = none
        next = new int[m + 1];                              // next[t] = the teleporter after t in the same list
        end = new int[m + 1];                               // end[t] = the level where teleporter t leads
        int[] balance = new int[n + 1];                     // teleporters out minus teleporters in
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
            balance[a]++;
            balance[end[t]]--;
        }
        if (!balanced(balance, n)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        used = new boolean[m + 1];
        queue = new int[n];
        seenBy = new int[n + 1];                            // seenBy[u] = the last search that found level u
        StringBuilder out = new StringBuilder("1");
        int u = 1;
        for (int left = m - 1; left >= 0; left--) {         // left = unused teleporters after this jump
            int t = safeJump(u, left);
            if (t == 0) {
                System.out.println("IMPOSSIBLE");
                return;
            }
            u = end[t];
            out.append(' ').append(u);
        }
        System.out.println(out);
    }

    /** Marks and returns a teleporter from u after which all others are still in reach, or 0. */
    static int safeJump(int u, int left) {
        for (int t = head[u]; t != 0; t = next[t]) {
            if (used[t]) continue;
            used[t] = true;
            if (inReach(end[t]) == left) return t;
            used[t] = false;
        }
        return 0;
    }

    /** How many unused teleporters can be reached from level s. */
    static int inReach(int s) {
        int size = 0, found = 0, search = ++searches;
        seenBy[s] = search;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int t = head[queue[i]]; t != 0; t = next[t]) {
                if (used[t]) continue;
                found++;
                if (seenBy[end[t]] == search) continue;
                seenBy[end[t]] = search;
                queue[size++] = end[t];
            }
        }
        return found;
    }

    /** One more way out than in at level 1, one more way in than out at level n, equal everywhere else. */
    static boolean balanced(int[] balance, int n) {
        for (int u = 1; u <= n; u++) {
            int wanted = u == 1 ? 1 : u == n ? -1 : 0;
            if (balance[u] != wanted) return false;
        }
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(m · (n + m))** in the worst case. One search costs up to n + m steps. How many are needed per jump? At most two in a game that can be won. Look at a winning rest of the game from level u. It consists of round trips from u back to u, and one last part that leaves u for good. Every round trip could be played first, so its first teleporter is safe. Only the first teleporter of the last part can be unsafe.

I counted the looks at teleporters on a line 1 → 2 → … → n: 499,500 for 1,000 jumps and 1,999,000 for 2,000 jumps. That is about m²/2. For a line with 10^5 levels it is about 5 · 10^9, far too much for one second at a rough 10^8 steps per second.

#### Space complexity

**O(n + m)**: the lists, the marks, and the queue of the search. There is no recursion.

#### The bridge to the next approach

> "Every search answers the same question again: is something cut off? What if I don't ask at all? I jump to 5 too early and am stuck. Then 2 → 4 and 4 → 2 are left, and that's a round trip from level 2 back to 2. In the finished game, it belongs before the jump to 5. So I don't have to avoid the early jump. I can insert the round trip afterwards. In Mail Delivery, one stack did that for two-way streets. I need to check that it also works for arrows."

### Approach 3: One stack, and reverse the result (recommended)

#### What I say out loud

> "I check the counts. Then I keep the current walk on a stack, starting with level 1. If the top level has an unused teleporter, I use it and push where it leads. If it has none, I pop the level and append it to a list. The first popped level is n, the end of the game. So the list is in reverse order, and I print it backwards. It must have m + 1 levels."

#### Intuition

This is **Hierholzer's algorithm** for a graph with directions. A level is written down when no round trip can be inserted there any more.

**Where can the walk get stuck?** At a level in the middle, each arrival has its own way out. So the walk always gets out again. Only level n has one arrival more. So the first walk ends at n.

**An arrow that closes the circle.** Imagine one more teleporter from n back to 1. Then every level has as many ways in as out, and a winning game becomes a round trip through all teleporters. That's Mail Delivery with one-way streets. The extra arrow is only a help for thinking. The program doesn't need it.

```mermaid title="Example 1 with the imagined arrow from n to 1"
flowchart LR
    L1["1"] --> L3["3"]
    L3 --> L1
    L1 --> L2["2"]
    L2 --> L4["4"]
    L4 --> L2
    L2 --> L5["5"]
    L5 -.->|"imagined"| L1
```

Notice that each level now has as many arrows in as out: 2 and 2 for levels 1 and 2, 1 and 1 for the others.

**Why reverse?** What gets stuck first is written first, and that is the end of the game. For two-way streets, a route read backwards is a route too. For arrows it isn't: `5 2 4` would need a teleporter from 5 to 2.

#### Algorithm

1. Read the teleporters into lists and compute the balances. If they are not right, print `IMPOSSIBLE`.
2. Push level 1.
3. While the stack is not empty, look at the top level u:
   - u has an unused teleporter: remove it from the list and push the level where it leads.
   - otherwise: pop u and append it to `finished`.
4. If `finished` does not have m + 1 levels, print `IMPOSSIBLE`. Otherwise print it from back to front.

Removing the front entry of a list is enough as a mark. Each teleporter is in one list only.

#### Why it is correct

**The first walk gets stuck at n.** Suppose that the walk stands at a level u other than n. If u is not 1, it was entered once more than it was left, and it has as many ways out as in. So a way out is unused. If u is 1, the walk has left it as often as it has come back to it, and there is one way out more than there are ways in. So again one is unused. Therefore it can only get stuck at n.

**After that, all detours are round trips.** The first walk took one more way out of level 1 and one more way into level n. So the unused teleporters are balanced at every level: as many in as out. A walk along them can only get stuck where it started. When it is finished, the rest is balanced again.

**Neighbours in the list are joined by a teleporter in the right direction.** Let c be popped, with d below it on the stack. The teleporter d → c was used when c was pushed.

- If d has no unused teleporter, it is popped next.
- Otherwise a detour starts at d and gets stuck at d. This d is popped next.

In both cases, d follows c in the list. Read backwards, d comes before c, and d → c is a real teleporter. Each push has its own teleporter, so none is used twice.

**The start.** The bottom of the stack is level 1. It is popped last, so it is the first level of the output.

**The length.** The list has one level more than there are used teleporters. If it has m + 1, all are used. If it is shorter, some are unused. Every level in the list was popped without an unused teleporter. So nothing that is left can be reached from level 1, and the game cannot be won.

This also proves the main fact of Approach 2: right counts and everything in reach are enough.

**The 20-second version to say to the interviewer:**

> "Every level needs as many ways in as out, except that level 1 has one more out, and level n one more in. Then a walk from 1 can only get stuck at n, and everything left over consists of round trips. The stack inserts them: a level is written down when it has no unused teleporter. That gives the path from the end, so I reverse it. If it's shorter than m + 1, some teleporters are out of reach. Linear time."

#### Dry run

Example 1.

| Top | Unused? | Action | Stack | `finished` |
|---|---|---|---|---|
| 1 | to 3 | push 3 | `1 3` | |
| 3 | to 1 | push 1 | `1 3 1` | |
| 1 | to 2 | push 2 | `1 3 1 2` | |
| 2 | to 5 | push 5 | `1 3 1 2 5` | |
| 5 | none | pop 5 | `1 3 1 2` | `5` |
| 2 | to 4 | push 4 | `1 3 1 2 4` | `5` |
| 4 | to 2 | push 2 | `1 3 1 2 4 2` | `5` |
| 2 | none | pop 2 | `1 3 1 2 4` | `5 2` |
| 4 | none | pop 4 | `1 3 1 2` | `5 2 4` |
| 2 | none | pop 2 | `1 3 1` | `5 2 4 2` |
| 1 | none | pop 1 | `1 3` | `5 2 4 2 1` |
| 3 | none | pop 3 | `1` | `5 2 4 2 1 3` |
| 1 | none | pop 1 | empty | `5 2 4 2 1 3 1` |

Read backwards: `1 3 1 2 4 2 5`. The early jump to 5 did no harm: the detour over 4 was inserted before it.

#### Java code

```java title="Approach 3: one stack, and reverse the result (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[u] = first teleporter in the list of level u, 0 = none
        int[] next = new int[m + 1];                        // next[t] = the teleporter after t in the same list
        int[] end = new int[m + 1];                         // end[t] = the level where teleporter t leads
        int[] balance = new int[n + 1];                     // teleporters out minus teleporters in
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
            balance[a]++;
            balance[end[t]]--;
        }
        if (!balanced(balance, n)) {
            System.out.println("IMPOSSIBLE");
            return;
        }

        int[] stack = new int[m + 1], finished = new int[m + 1];
        int size = 0, done = 0;
        stack[size++] = 1;
        while (size > 0) {
            int u = stack[size - 1], t = head[u];
            if (t != 0) {                                   // jump on with an unused teleporter
                head[u] = next[t];                          // t is used now
                stack[size++] = end[t];
            } else {                                        // stuck: u is finished, one step back
                finished[done++] = u;
                size--;
            }
        }
        if (done != m + 1) {                                // some teleporters cannot be reached from level 1
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int i = m; i >= 0; i--) out.append(finished[i]).append(' ');      // the last one finished comes first
        System.out.println(out.toString().trim());
    }

    /** One more way out than in at level 1, one more way in than out at level n, equal everywhere else. */
    static boolean balanced(int[] balance, int n) {
        for (int u = 1; u <= n; u++) {
            int wanted = u == 1 ? 1 : u == n ? -1 : 0;
            if (balance[u] != wanted) return false;
        }
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each teleporter is removed from its list once and leads to one push. Each push has one pop. So the loop has at most 2m + 1 rounds, about 400,000 for the largest input. Checking the balance takes n steps. At a rough 10^8 simple steps per second, reading the input is the largest part.

#### Space complexity

**O(n + m)**: `head` and `balance` with n + 1 places, and `next`, `end`, `stack` and `finished` with about m + 1. A few megabytes, and no recursion.

### Alternative: Choose the last exit of each level in advance

#### What I say out loud

> "Suppose the path must come out from front to back, without a stack and without reversing. Then I decide in advance which teleporter of each level is used *last*. I search backwards from level n. The teleporter through which a level is found leads closer to n, and I keep it for the last visit. Then I walk without any test."

#### Intuition

In Example 1, the mistake was to use 2 → 5 too early. It leads towards the goal, and it's the way out for good. So it should be the last one that is used at level 2. The same holds at each level: one teleporter that leads closer to n must be saved.

```text
search backwards from 5:   5 is reached from 2,  2 from 1 and 4,  1 from 3

level        1       2       3       4       5
last exit    to 2    to 5    to 1    to 2    -
list         3, 2    4, 5    1       2       -
```

Notice that each list ends with the last exit. The walk takes the lists from left to right and does nothing else.

#### Algorithm

1. Check the balances as before.
2. Search from level n against the direction of the teleporters. When a level u is found for the first time through teleporter t, set `exit[u] = t`.
3. Build the lists of leaving teleporters so that `exit[u]` is the last one in the list of u.
4. Start at level 1. While the current level has an unused teleporter, take the next one of its list and print where it leads.
5. If fewer than m jumps were made, the answer is `IMPOSSIBLE`.

#### Why it is correct

**The walk stops at n.** That is the counting argument of Approach 3. When it stops there, all ways out of n are used. It has arrived at n once more than it has left, so all ways into n are used too.

**From n backwards, everything is used.** Take a level u whose last exit leads to a level p, and suppose that all ways into p are used. Then the last exit of u is used. It is the last one in the list, so all ways out of u are used. By the counts, all ways into u are used as well. Start with p = n and follow the search: this holds for every level from which n can be reached.

**What if a teleporter is left?** Then level n can't be reached from its start. Let X be the set of all levels with teleporters from which n can't be reached. No teleporter leads out of X into the rest. The counts of X are balanced, since neither 1 nor n is in it. So none leads into X either. X is a separate part, and the game can't be won.

#### Dry run

Example 1, with the lists from the picture.

| At level | Rest of its list | Jump | Path |
|---|---|---|---|
| 1 | 3, 2 | to 3 | `1 3` |
| 3 | 1 | to 1, its last exit | `1 3 1` |
| 1 | 2 | to 2, its last exit | `1 3 1 2` |
| 2 | 4, 5 | to 4 | `1 3 1 2 4` |
| 4 | 2 | to 2, its last exit | `1 3 1 2 4 2` |
| 2 | 5 | to 5, its last exit | `1 3 1 2 4 2 5` |
| 5 | empty | stop, 6 jumps = m | |

#### Java code

```java title="Alternative: choose the last exit of each level in advance"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, start, end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        start = new int[m + 1];                             // teleporter t leads from start[t] to end[t]
        end = new int[m + 1];
        int[] balance = new int[n + 1];                     // teleporters out minus teleporters in
        for (int t = 1; t <= m; t++) {
            start[t] = read(in);
            end[t] = read(in);
            balance[start[t]]++;
            balance[end[t]]--;
        }
        if (!balanced(balance, n)) {
            System.out.println("IMPOSSIBLE");
            return;
        }

        // Search backwards from level n. exit[u] = a teleporter from u to a level that is closer to n.
        head = new int[n + 1];
        next = new int[m + 1];
        for (int t = 1; t <= m; t++) add(t, end[t]);        // lists by the level where a teleporter leads
        int[] exit = new int[n + 1], queue = new int[n];
        int size = 0;
        queue[size++] = n;
        for (int i = 0; i < size; i++) {
            for (int t = head[queue[i]]; t != 0; t = next[t]) {
                int u = start[t];
                if (u == n || exit[u] != 0) continue;       // found before
                exit[u] = t;
                queue[size++] = u;
            }
        }

        // Lists by start. A new entry goes to the front, so the exits, added first, end up last.
        head = new int[n + 1];
        for (int u = 1; u <= n; u++) if (exit[u] != 0) add(exit[u], u);
        for (int t = 1; t <= m; t++) if (exit[start[t]] != t) add(t, start[t]);

        StringBuilder out = new StringBuilder("1");
        int u = 1, jumps = 0;
        while (head[u] != 0) {
            int t = head[u];
            head[u] = next[t];
            u = end[t];
            out.append(' ').append(u);
            jumps++;
        }
        System.out.println(jumps == m ? out.toString() : "IMPOSSIBLE");
    }

    static void add(int t, int level) {
        next[t] = head[level];
        head[level] = t;
    }

    /** One more way out than in at level 1, one more way in than out at level n, equal everywhere else. */
    static boolean balanced(int[] balance, int n) {
        for (int u = 1; u <= n; u++) {
            int wanted = u == 1 ? 1 : u == n ? -1 : 0;
            if (balance[u] != wanted) return false;
        }
        return true;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** The backward search looks at each teleporter once, building each set of lists takes m steps, and the walk takes at most m jumps.

#### Space complexity

**O(n + m)**: the teleporters, the lists, `exit` and the queue. The path itself doesn't have to be stored if it is known in advance that the game can be won. This program collects it in a string, because it may have to print `IMPOSSIBLE` instead.

## 5. Comparison table

n = number of levels, m = number of teleporters. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | depends on the order of the input | exponential in m | O(n + m), calls m deep |
| 2. Test each jump | O(m · (n + m)), less if few are in reach | O(m · (n + m)) | O(n + m) |
| 3. One stack | O(n + m) | O(n + m) | O(n + m) |
| Alternative: last exits | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | The definition as a program | Exponential, and deep recursion | As a reference for tests |
| 2. Test each jump | Easy to understand: never make a bad move | A search for each jump | If you have to choose jumps one at a time in a small game |
| 3. One stack | Short; no search | The result is in reverse order | The answer in an interview |
| Alternative: last exits | Creates the path from front to back; easy to vary at random | Needs lists in both directions and a longer proof | If the path is played while it is computed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you know the two-way version, say so, and name the three changes: the balance instead of even degrees, a path from 1 to n, and the reversed output.

**Is it optimal?** Yes, in time. The output has m + 1 numbers, and in the worst case a correct program must read essentially the whole input, because one other teleporter changes the counts. So Ω(m) is a lower bound. The arrays by level add O(n).

**When another one is better in practice:** the alternative, if you want to send the jumps to a player one after the other. You do need to know in advance that the game can be won.

**Where to stop:** after Approach 3. You can avoid the reversal by filling the array from its end, as the code in section 13 does. That is a matter of taste.

## 7. Interview script: code it and test it

### What I say while coding

> "While reading, I do balance[a]++ and balance[b]--. A teleporter to its own level adds and subtracts one, so it changes nothing. That's right: it uses one way out and one way in."

> "The helper `balanced` asks for 1 at level 1, −1 at level n and 0 elsewhere. Since n is at least 2, I don't need a special case for 1 = n."

> "Taking a teleporter means moving `head[u]` to the next entry. I don't need a `used` array, because a one-way teleporter is in only one list."

> "I look at the top without popping it. A level goes to `finished` only when it is stuck."

> "Then the length check, m + 1. And I print backwards."

### Testing out loud

**A normal case, Example 1:** the walk is 1, 3, 1, 2, 5. 5 is popped, then the detour 4, 2 follows, then everything is popped. Backwards: `1 3 1 2 4 2 5`. Correct.

**Level n in the middle, Example 2:** the walk is 1, 3, 1, 2, 3. At the first visit of 3 there is an unused teleporter, so it goes on. It prints `1 3 1 2 3`. Correct.

**A part out of reach, Example 3:** the balances are 1, 0, 0, −1, as they should be. The list is `4 1`, two levels instead of four. It prints `IMPOSSIBLE`. Correct.

**One teleporter, `2 1` / `1 2`:** it prints `1 2`. Correct.

**There and back, `2 2` / `1 2` / `2 1`:** the balance of level 1 is 0 and not 1. It prints `IMPOSSIBLE`. Correct: the game would end at level 1.

**From level 1 to itself, `2 2` / `1 1` / `1 2`:** the walk first goes 1, 2, and 2 is popped. Level 1 still has the teleporter to itself: push 1, pop 1, pop 1. The list is `2 1 1`. It prints `1 1 2`. Correct.

**From level n to itself, `2 2` / `1 2` / `2 2`:** the walk is 1, 2, 2. It prints `1 2 2`. Correct.

**Direct, `5 1` / `1 5`:** levels 2, 3 and 4 have no teleporters and balance 0. It prints `1 5`. Correct.

**Two ways that don't come back, `4 4` / `1 2` / `1 3` / `2 4` / `3 4`:** the balance of level 1 is 2. It prints `IMPOSSIBLE`. Correct.

**The largest inputs:** a line through 100,000 levels, and random games with 200,000 jumps, passed my tests. The stack is an array, so the depth is no problem.

**Official tests:** all four programs pass the 12 CSES tests stored with this site, which have at most 19 teleporters. My test replays the printed path on the input instead of comparing it with the stored one.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Level n in the middle, own-level teleporters, directions |
| First idea | 4 min | Backtracking, and the early jump to 5 |
| Counting rule | 5 min | Out minus in for level 1, level n, and the rest |
| From tests to insertion | 7 min | A round trip that is left over can be inserted |
| Code | 9 min | Lists, balance, stack, reversed output |
| Test | 5 min | Examples 2 and 3, there and back |
| Challenges and follow-ups | 9 min | Reachability, reversal, unknown start |
| Reserve | 2 min | |

**Where the time should go:** into the counting rule and the place where the walk gets stuck. The code is the same loop as for two-way streets.

**If you get stuck:**

1. Play Example 1 badly on purpose. Look at what is left after the early jump to 5, and ask where it fits in.
2. If the start and the end confuse you, add an arrow from n to 1 in your drawing. Now it's a round trip, and all levels follow the same rule.
3. If the stack does not come to you, code Approach 2. It is correct and easy to explain. State its cost and what is repeated.

## 9. Interviewer challenges

### About the idea

#### You check the counts, but not whether everything can be reached. Isn't a check missing?

**What they are testing:** whether you know the second condition, and where your program covers it.

**How to reason:** find an input with right counts and no solution. Follow the program on it.

**What I say:** "Example 3 is such an input. The counts are right, but the round trip 2, 3, 2 can't be reached. The loop never gets there, so the list is shorter than m + 1. The length check at the end is the check for reachability."

**Nuance:** for directed graphs, one might ask if I need strongly connected components. I don't. With right counts, everything that can be reached from 1 also leads back into the path. The proof with the round trips shows it.

#### Why do you have to reverse the list here, but not for two-way streets?

**What they are testing:** whether you understand what the popping order means.

**How to reason:** which level is popped first? Which way does the teleporter between two popped neighbours point?

**What I say:** "The first level that is popped is where the first walk got stuck, and that's level n, the end. If c is popped before d, the teleporter leads from d to c. So the list is right only when I read it backwards. For two-way streets, each step can be walked in both directions, and the route starts and ends at the same place. So nobody sees the difference."

**Nuance:** instead of reversing the output, I could reverse the input: turn all teleporters round, start at n, and print in popping order.

### About the program

#### Do you really need the balance check? The length check could be enough.

**What they are testing:** whether you can break your own program.

**How to reason:** remove the check and look for an input where the walk uses everything but is no win.

**What I say:** "It isn't enough. With `1 2` and `2 1` for n = 2, the loop uses both teleporters and gives 1, 2, 1. The length is right, but the game ends at level 1. With other counts, the list can even contain jumps that don't exist."

**Nuance:** an example for the last sentence is `4 4` / `1 2` / `1 3` / `2 4` / `3 4`. Without the check, I get `1 2 4 3 4`, and there is no teleporter from 4 to 3 (verified). An alternative to the check is to test the finished path jump by jump.

## 10. Follow-up questions the interviewer might ask

**"Start and end are not given. Find any path that uses all teleporters."**
Compute the balances. If one level has 1, one has −1, and the others 0, they are the start and the end. If all are 0, start at any level that has a teleporter, and the path is a round trip. Everything else is impossible. O(n + m) time and space.

**"Print the path that is smallest in dictionary order."**
Sort each list so that the smallest target is taken first. Hierholzer's algorithm then gives the smallest path, but this needs its own argument, because an early jump may move to the end. See [[nc-reconstruct-itinerary|Reconstruct Itinerary]]. O(n + m log m) time.

**"How many different winning games are there?"**
For small inputs, use a table over the set of used teleporters and the current level: O(2^m · m) time. For large inputs, there is a formula for Euler circuits in directed graphs, known as the BEST theorem. It is based on choosing the last exits, as in the alternative on this page.

**"Not every teleporter has to be used. Use as many as possible."**
That is a different problem. The counts no longer have to fit for all teleporters, so one has to choose which ones to leave out. For balanced round trips it can be written as a flow problem with costs, and the parts must also hang together, which makes it harder.

**"The input does not fit into memory."**
The counting rule needs only one number per level, so one pass over the file with O(n) memory can show many impossible cases. For the path itself, the round trips can be written to disk and joined later. The joining needs random access or sorting on disk.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at level n.** In Example 2, the walk is at level 3 after one jump. The game is over only when all teleporters are used.
- **Using the rule for two-way streets.** "An even number of teleporters" is not the condition. For `2 2` / `1 2` / `2 1`, both levels have two teleporters, and the game can't be won.
- **Only checking the counts.** Example 3 has the right counts. Without the length check, the program prints `1 4` (verified).
- **Choosing jumps by a rule such as "level n last".** The mistake can happen at any level. A teleporter can lead into a region with no way back long before level n.

### Implementation mistakes

> [!MISTAKE] Printing the levels in popping order
> For Example 1, this gives `5 2 4 2 1 3 1` (verified). It starts at level 5, and all jumps go in the wrong direction.

- **Writing a level down when it is pushed.** For Example 1, the order is `1 3 1 2 5 4 2` (verified), with a jump from 5 to 4 that doesn't exist.
- **Marking with a two-way index.** Code for two-way streets often blocks the opposite direction as well. Here `1 → 2` and `2 → 1` are different teleporters.
- **Counting wrongly for a = b.** Both the out-count and the in-count go up. If you use `if`/`else` for the two ends, one of them gets lost.
- **A recursive walk.** It would be up to 200,000 calls deep.

## 12. Pattern recognition

**The pattern:** use every directed edge exactly once. Compare the out-degree and the in-degree of each node, walk with a stack, and read the result backwards.

**Signals in the problem statement:**

- "Using every … exactly once" with connections in one direction.
- A fixed start, and maybe a fixed end.
- Tickets, dominoes or words that must be put in a chain, where the end of one is the start of the next.
- The number of elements in the output is the number of edges plus 1.

**Related problems in this list:**

- [[cses-mail-delivery|Mail Delivery]]: the two-way version, with a detailed introduction.
- [[cses-de-bruijn-sequence|De Bruijn Sequence]]: a directed graph that you have to find yourself.
- [[nc-reconstruct-itinerary|Reconstruct Itinerary]]: tickets, repeated edges, and the smallest path.
- [[cses-even-outdegree-edges|Even Outdegree Edges]]: choose the directions so that a rule about out-degrees holds.
- [[cses-flight-routes-check|Flight Routes Check]]: what can be reached when connections go one way.

**Takeaway:** with the right counts, an early arrival at the goal is harmless. Whatever is left over is a round trip that fits in before.

## 13. 60-second revision card

**Key insight:** if out minus in is 1 at level 1, −1 at level n and 0 elsewhere, a walk from 1 gets stuck only at n, and the rest consists of round trips.

**Invariant:** when a level is popped, it has no unused teleporter, and there is a teleporter from the level popped after it to this one.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Teleporters Path, filled from the back"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1], next = new int[m + 1], end = new int[m + 1], balance = new int[n + 1];
        balance[1]--;                                       // as if one more teleporter led from n to 1
        balance[n]++;
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
            balance[a]++;
            balance[end[t]]--;
        }
        boolean possible = true;
        for (int b : balance) possible &= b == 0;
        int[] stack = new int[m + 1], path = new int[m + 1];
        int size = 1, free = m + 1;
        stack[0] = 1;
        while (possible && size > 0) {
            int u = stack[size - 1], t = head[u];
            if (t == 0) {
                path[--free] = u;                           // filled from the back: no reversing at the end
                size--;
            } else {
                head[u] = next[t];
                stack[size++] = end[t];
            }
        }
        if (!possible || free != 0) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int u : path) out.append(u).append(' ');
        System.out.println(out.toString().trim());
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Here `balance` is prepared as if a teleporter from n to 1 existed, so every level must end up with 0.

**Main traps:**

- Read the popped levels backwards.
- Check the balance and the length. Each of them catches cases that the other one misses.
- Don't stop at the first visit of level n.
- No recursion for 200,000 jumps.

**What to say in one breath:** "Out minus in must be 1 at the start, −1 at the end and 0 elsewhere. I walk with a stack. If the top has an unused teleporter, I take it, otherwise I pop the level. The popped levels are the path in reverse. If there are fewer than m + 1, some teleporters are out of reach. Linear time."
