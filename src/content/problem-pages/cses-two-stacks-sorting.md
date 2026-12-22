---
problemId: cses-two-stacks-sorting
title: Two Stacks Sorting
source: cses
sourceUrl: https://cses.fi/problemset/task/2402
difficulty: hard
patterns: [additional, stack, graph]
relatedLessons: [a5-stack, a8-bipartite, a8-graph-coloring, a12-segment-trees, a8-union-find]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a list with the numbers 1 to n in some order, each exactly once. You want to write them to an output list in sorted order: 1, 2, 3, …, n. On the way, every number has to pass through one of two stacks. There are two kinds of moves:

- take the **first** number of the input list and put it on top of stack 1 or stack 2,
- take the **top** number of a stack and append it to the output list.

Print for each number, in input order, the stack it goes to. If there is no way to do it, print `IMPOSSIBLE`. If there are several ways, any of them is accepted.

**Example 1** (from the CSES statement): `2 3 1 5 4`

One valid answer is `1 2 1 1 1`:

| Number | Goes to | Stack 1 (top right) | Stack 2 | Then to the output |
|---|---|---|---|---|
| 2 | 1 | 2 | | nothing, 1 has not come yet |
| 3 | 2 | 2 | 3 | nothing |
| 1 | 1 | 2 1 | 3 | 1, 2, 3 |
| 5 | 1 | 5 | | nothing, 4 is missing |
| 4 | 1 | 5 4 | | 4, 5 |

The statement shows `1 2 1 1 2`, which is valid too.

**Example 2** (an extra example): `2 3 4 1`

- The answer is `IMPOSSIBLE`. The numbers 2, 3 and 4 all have to wait for the 1. Two of them share a stack, and the larger one of these two arrived later, so it lies on top of the smaller one. But the smaller one has to leave first.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, and the list contains every number from 1 to n exactly once.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. This is a hard problem. Finding the right question to ask is most of the work. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the numbers of Example 1 on pieces of paper and play the moves. Then try `5 2 4 1 6 3`.
3. Each time you get stuck, note the two numbers that got in each other's way.
4. For such a pair, describe exactly when the two must not share a stack, using only the input list.
5. Then ask how to choose the stacks so that no such pair is together.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> When does it matter which stack a number goes to? Look at two numbers only, and find the situation in which sharing a stack is fatal.

> [!HINT] Hint 2: the kind of tool you need
> You will get rules of the form "u and v must be in different stacks". Two stacks, and pairs that must differ: that is colouring a graph with two colours.

> [!HINT] Hint 3: almost the whole plan
> u and v conflict when u < v, u comes first, and u is still waiting when v arrives, because a number smaller than u comes even later. There can be too many conflicts to list. But after some conflicts are known, whole groups of waiting numbers are fixed relative to each other. Keep such groups instead of single conflicts.

**Check yourself before revealing the walkthrough**

- [ ] I can state exactly when two numbers must not share a stack
- [ ] I can say why it is enough that no such pair shares a stack
- [ ] My solution finds an answer for `5 2 4 1 6 3` and for `2 5 1 4 6 3`
- [ ] It prints `IMPOSSIBLE` for `2 3 4 1`
- [ ] It does not compare all pairs of numbers

## 3. Interview script: understand the problem (≈3 min)

**Me:** The input is a permutation of 1 to n. Numbers leave it from the front only, each goes to one of two stacks, and from there to the output. The output must be 1, 2, 3 and so on.

**Interviewer:** Yes.

**Me:** Can a number go from one stack to the other?

**Interviewer:** No. From a stack it only goes to the output.

**Me:** And I print only the stack of each number, not the moment when it leaves?

**Interviewer:** Right. The assignment is valid if there is some order of moves that works.

**Me:** Then I'd like to fix the order of moves: a number leaves as soon as it's its turn. Waiting longer can't help. It lies on top of its stack, and taking it away only frees what is below.

**Interviewer:** Agreed.

**Me:** Any valid answer is accepted?

**Interviewer:** Yes, or `IMPOSSIBLE` if none exists.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| Permutation of 1..n | No equal numbers. At every moment exactly one number, the next one, may be output. |
| n up to 2 · 10^5 | Trying assignments is out of reach, and so is looking at all pairs (2 · 10^10). |
| 1 second | O(n log n) or O(n). |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No moves between the stacks | One decision per number |
| Any valid answer | I may choose freely where nothing forces me |
| Output as early as possible is allowed | The course of the game depends only on the assignment |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input really is a permutation, as the statement promises | I use the numbers as array indices without checking them. With missing or repeated numbers the program would be wrong. |

### Edge cases I will keep in mind

- n = 1.
- Sorted input: every number leaves at once, one stack is enough.
- Reverse input `4 3 2 1`: one stack is enough as well.
- Three numbers that wait at the same time in increasing order, such as `2 3 4 1`: impossible.
- Inputs where the choice for a number is settled only later, such as `5 2 4 1 6 3`.

## 4. Think out loud: from first idea to best solution

> "I'll start with trying every assignment, because it also tells me what 'valid' means in code. Then I look for the reason why an assignment fails."

### Approach 1: Try every assignment (too slow)

#### What I say out loud

> "Each number has two choices. I try all combinations and play the game for each. If all numbers reach the output in order, I'm done."

#### Intuition

The assignment decides everything, since numbers leave as early as possible. Playing the game once takes linear time.

#### Algorithm

1. For each of the 2^n assignments:
2. Put the numbers on their stacks one by one. After each one, move numbers to the output as long as the next one lies on top of a stack.
3. If all n numbers came out, print the assignment. If no assignment works, print `IMPOSSIBLE`.

#### Why it is correct

It tries all assignments, and it checks each one by playing it. Leaving early never does harm: a number that is next lies on top, and removing it only gives access to the numbers below. So if an assignment works with any order of moves, it works with this one.

#### Dry run

`2 3 1 5 4`. A digit is the stack of each number:

| Assignment | What happens | Result |
|---|---|---|
| `1 1 1 1 1` | Stack 1 is 2 3 1. The 1 leaves. The 2 is next, but the 3 lies on it | fails |
| `2 1 1 1 1` | Stack 2 is 2, stack 1 is 3 1. After 1, the numbers 2 and 3 leave. Then 5 4: 4 and 5 leave | works, printed |

#### Java code

```java title="Approach 1: try every assignment (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] input = new int[n];
        for (int i = 0; i < n; i++) {
            input[i] = Integer.parseInt(st.nextToken());
        }
        int[] stack = solve(n, input);           // 1 or 2 for each position, or null
        if (stack == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int s : stack) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }

    static int[] solve(int n, int[] input) {
        for (long mask = 0; mask < 1L << n; mask++) {    // only possible for small n
            int[] stack = new int[n];
            for (int i = 0; i < n; i++) {
                stack[i] = 1 + (int) (mask >> i & 1);
            }
            if (works(n, input, stack)) return stack;
        }
        return null;
    }

    /** Plays the moves, sending every number to the output as soon as it can go. */
    static boolean works(int n, int[] input, int[] stack) {
        int[][] content = new int[3][n + 1];     // content[1] and content[2] are the stacks
        int[] size = new int[3];
        int next = 1;                            // the number the output list needs now
        for (int i = 0; i < n; i++) {
            int s = stack[i];
            content[s][size[s]++] = input[i];
            while (true) {
                if (size[1] > 0 && content[1][size[1] - 1] == next) {
                    size[1]--;
                } else if (size[2] > 0 && content[2][size[2] - 1] == next) {
                    size[2]--;
                } else {
                    break;
                }
                next++;
            }
        }
        return next == n + 1;
    }
}
```

#### Time complexity

**O(2^n · n)** in the worst case, which is an impossible input. With n = 22 it takes about half a second. Each additional number doubles that.

#### Space complexity

**O(n) auxiliary** for the two stacks and the assignment.

#### The bridge to the next approach

> "When an assignment fails, it's always the same picture: a number should leave, but a larger one lies on it. So instead of trying complete assignments, I'll find out which pairs cause this picture. For each such pair I get one rule: not the same stack."

### Approach 2: Conflict graph with all pairs (too slow)

#### What I say out loud

> "Two numbers u < v conflict if u comes first and is still waiting when v arrives. Then they need different stacks. If I respect all these rules, nothing goes wrong. So I have a graph whose vertices need two colours, and I can use BFS."

#### Intuition

When is u still waiting? A number can leave only after all smaller ones have left. So u waits until the last number of 1, 2, …, u has arrived. Call that position `until[u]`.

```text
 position     1    2    3    4    5
 input        2    3    1    5    4
              |---------|              2 waits until position 3
                   |----|              3 waits until position 3
```

The 3 arrives while the 2 waits, and 3 > 2. In one stack, the 3 would lie on top of the 2, which has to leave first. So they need different stacks.

If the later number is **smaller**, there is no problem: it lies on top, and it leaves first.

#### Algorithm

1. `until[v]` is the largest position among the numbers 1..v. One pass over the numbers gives it.
2. Positions i < j conflict if `input[i] < input[j]` and `j < until[input[i]]`.
3. Give an undecided number stack 1. With BFS, give all numbers in conflict with it the other stack, and so on ([[a8-bipartite|Bipartite Graphs]]).
4. If two numbers in conflict have the same stack, print `IMPOSSIBLE`.

#### Why it is correct

**The rules are necessary.** If u < v conflict and share a stack, v is put above u while u is there. Then v would have to leave before u, but u must be output first.

**The rules are sufficient.** Suppose no two numbers in conflict share a stack. When v arrives, all numbers waiting in its stack are larger than v, because a smaller one would be in conflict with it. So in both stacks the numbers always get smaller towards the top. The smallest waiting number of each stack is on top. When the next number has arrived, it is the smallest one waiting, so it is on top and can leave.

**BFS decides it.** Within a connected part of the graph, the first choice fixes all others. Exchanging both stacks for the whole part gives the only alternative. If one choice fails, the other one does too.

#### Dry run

`2 3 1 5 4`: `until` is 3, 3, 3, 5, 5 for the numbers 1 to 5.

| Pair (first, later) | Is the later one larger? | Does the first one still wait? | Conflict |
|---|---|---|---|
| 2, 3 | yes | yes, until position 3 | yes |
| 2, 5 and 3, 5 | yes | no, both left at position 3 | no |
| 5, 4 | no | | no |

The only conflict is between 2 and 3. BFS gives 2 → stack 1 and 3 → stack 2. The other numbers are free and get stack 1: `1 2 1 1 1`.

#### Java code

```java title="Approach 2: conflict graph, all pairs (too slow for n = 200,000)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] input = new int[n];
        for (int i = 0; i < n; i++) {
            input[i] = Integer.parseInt(st.nextToken());
        }
        int[] stack = solve(n, input);           // 1 or 2 for each position, or null
        if (stack == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int s : stack) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }

    static int[] solve(int n, int[] input) {
        int[] position = new int[n + 1];
        for (int i = 0; i < n; i++) position[input[i]] = i;
        int[] until = waitUntil(n, position);

        int[] stack = new int[n];                // 0 = not decided yet
        for (int start = 0; start < n; start++) {
            if (stack[start] != 0) continue;
            stack[start] = 1;                    // free choice for a new component
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(start);
            while (!queue.isEmpty()) {
                int i = queue.poll();
                for (int j = 0; j < n; j++) {
                    if (!conflict(input, until, Math.min(i, j), Math.max(i, j))) continue;
                    if (stack[j] == stack[i]) return null;
                    if (stack[j] == 0) {
                        stack[j] = 3 - stack[i];
                        queue.add(j);
                    }
                }
            }
        }
        return stack;
    }

    /** Position i comes before j: is the smaller number still waiting when a larger one arrives? */
    static boolean conflict(int[] input, int[] until, int i, int j) {
        return i < j && input[i] < input[j] && j < until[input[i]];
    }

    /** For each number: the last position up to which it has to wait before it can be output. */
    static int[] waitUntil(int n, int[] position) {
        int[] until = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            until[v] = Math.max(position[v], v == 1 ? 0 : until[v - 1]);
        }
        return until;
    }
}
```

#### Time complexity

**O(n²)**: for each number, BFS compares it with all others. I measured about 0.2 seconds for n = 10,000. For n = 200,000, that means about 80 seconds (estimated).

#### Space complexity

**O(n) auxiliary**, because the conflicts are tested when needed and not stored. Stored, they could take O(n²): in `2 3 4 … n 1`, nearly all pairs conflict.

#### The bridge to the next approach

> "The rule is right, but BFS wastes time on numbers that are already decided, and on pairs without a conflict. BFS only has to find *undecided* neighbours. Each number is decided once. So if I can ask directly for 'any undecided number in conflict with u', I need about 2n questions instead of n²."

### Approach 3: BFS that finds neighbours with segment trees

#### What I say out loud

> "The neighbours of v come in two kinds. Larger numbers that arrive while v waits: a range of positions, where I look for the largest undecided number. Smaller numbers that wait when v arrives: a range of numbers, where I look for the earliest undecided position. Two segment trees answer these questions. A number that gets decided is removed from both."

#### Intuition

I never look at all neighbours, only at the best candidate. If the **largest** number in the range is not larger than v, then no number there is. If it is larger, it is a neighbour. I decide it, remove it, and ask again.

The second kind needs one more observation: `until` never decreases from one number to the next, since it is a running maximum. So the numbers below v that are still waiting at v's position form one range, from some first number up to v − 1.

#### Algorithm

1. Compute `until`. Put all numbers into two trees: one ordered by position, which gives the largest number of a range, and one ordered by number, which gives the earliest position.
2. BFS as before. For the current v at position p:
   - Ask for the largest undecided number at the positions p + 1 to until[v] − 1. While it is larger than v, give it the other stack, remove it, and ask again.
   - Find the first number that waits beyond p with binary search. Among the numbers from there to v − 1, ask for the earliest undecided position. While it is before p, give that number the other stack, remove it, and ask again.
3. At the end, play the game once. If it does not work, print `IMPOSSIBLE`.

#### Why it is correct

The two questions describe exactly the conflicts of v, once with v as the smaller number and once with v as the larger one. So BFS reaches all numbers connected to the start and gives them the stacks forced by the first choice.

BFS no longer notices when two *decided* numbers conflict in the same stack. That is why the final game is needed. If there is a valid assignment, it agrees with ours in each connected part, up to exchanging the stacks, so ours is valid too. If the game fails, there is none.

#### Dry run

`5 2 4 1 6 3`: `until` is 4, 4, 6, 6, 6, 6 for the numbers 1 to 6.

| BFS takes | Larger, while it waits | Smaller, waiting when it arrives | Decided |
|---|---|---|---|
| start: 5 | | | 5 → 1 |
| 5 | 6 | none | 6 → 2 |
| 6 | none | 4 (the 5 is decided) | 4 → 1 |
| 4 | none left | 2 | 2 → 2 |
| 2 | none left | none | |
| start: 1, then 3 | none | none | 1 → 1, 3 → 1 |

The assignment in input order is `1 2 1 1 2 1`. The game works.

#### Java code

```java title="Approach 3: BFS with segment trees"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] input = new int[n];
        for (int i = 0; i < n; i++) {
            input[i] = Integer.parseInt(st.nextToken());
        }
        int[] stack = solve(n, input);           // 1 or 2 for each position, or null
        if (stack == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int s : stack) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }

    static int[] solve(int n, int[] input) {
        int[] position = new int[n + 1];
        for (int i = 0; i < n; i++) position[input[i]] = i;
        int[] until = waitUntil(n, position);

        MaxTree latest = new MaxTree(n);         // by position: the undecided numbers
        MaxTree early = new MaxTree(n + 1);      // by number: n - position, large = early
        for (int v = 1; v <= n; v++) {
            latest.set(position[v], v);
            early.set(v, n - position[v]);
        }
        int[] stack = new int[n];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 0; start < n; start++) {
            if (stack[start] != 0) continue;
            decide(input[start], 1, position, stack, latest, early, queue);
            while (!queue.isEmpty()) {
                int v = queue.poll();
                int p = position[v];
                int other = 3 - stack[p];
                while (true) {                   // larger numbers that arrive while v waits
                    int w = latest.max(p + 1, until[v] - 1);
                    if (w <= v) break;
                    decide(w, other, position, stack, latest, early, queue);
                }
                int first = firstWaiting(until, v, p);
                while (true) {                   // smaller numbers that wait when v arrives
                    int q = n - early.max(first, v - 1);
                    if (q >= p) break;
                    decide(input[q], other, position, stack, latest, early, queue);
                }
            }
        }
        return works(n, input, stack) ? stack : null;
    }

    static void decide(int v, int s, int[] position, int[] stack, MaxTree latest, MaxTree early, ArrayDeque<Integer> queue) {
        stack[position[v]] = s;
        latest.set(position[v], 0);              // take it out of both trees
        early.set(v, 0);
        queue.add(v);
    }

    /** The smallest number that waits beyond position p; until[] never decreases. */
    static int firstWaiting(int[] until, int v, int p) {
        int lo = 1;
        int hi = v;                              // until[v] >= p, so stopping at v is safe
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (until[mid] > p) hi = mid;
            else lo = mid + 1;
        }
        return lo;
    }

    /** Point update, maximum of a range (0 for an empty range). */
    static final class MaxTree {
        final int leaves;
        final int[] tree;

        MaxTree(int size) {
            leaves = size;
            tree = new int[2 * size];
        }

        void set(int index, int value) {
            int node = index + leaves;
            tree[node] = value;
            for (node /= 2; node >= 1; node /= 2) {
                tree[node] = Math.max(tree[2 * node], tree[2 * node + 1]);
            }
        }

        int max(int from, int to) {
            int best = 0;
            for (int l = from + leaves, r = to + leaves + 1; l < r; l /= 2, r /= 2) {
                if (l % 2 == 1) best = Math.max(best, tree[l++]);
                if (r % 2 == 1) best = Math.max(best, tree[--r]);
            }
            return best;
        }
    }

    /** For each number: the last position up to which it has to wait before it can be output. */
    static int[] waitUntil(int n, int[] position) {
        int[] until = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            until[v] = Math.max(position[v], v == 1 ? 0 : until[v - 1]);
        }
        return until;
    }

    /** Plays the moves, sending every number to the output as soon as it can go. */
    static boolean works(int n, int[] input, int[] stack) {
        int[][] content = new int[3][n + 1];     // content[1] and content[2] are the stacks
        int[] size = new int[3];
        int next = 1;                            // the number the output list needs now
        for (int i = 0; i < n; i++) {
            int s = stack[i];
            content[s][size[s]++] = input[i];
            while (true) {
                if (size[1] > 0 && content[1][size[1] - 1] == next) {
                    size[1]--;
                } else if (size[2] > 0 && content[2][size[2] - 1] == next) {
                    size[2]--;
                } else {
                    break;
                }
                next++;
            }
        }
        return next == n + 1;
    }
}
```

#### Time complexity

**O(n log n)**: each number is decided once, and there are at most two questions without a result per number. Each question and each removal costs O(log n). Measured: under 0.1 seconds for n = 200,000.

#### Space complexity

**O(n) auxiliary** for the trees, the queue and the stacks of the final game.

#### The bridge to the next approach

> "That's fast enough, but it is a lot of code: two trees, a binary search, BFS and a simulation. It treats the conflicts like those of any graph. But they come from a very regular process. Let me look at the numbers that are waiting at some moment, and at what I already know about them."

### Approach 4: Groups of waiting numbers (recommended)

#### What I say out loud

> "I go through the input once. The waiting numbers form groups. Inside a group it's fixed who is with whom: two piles. Between groups nothing is fixed yet, so either pile may go to either stack. A new number v conflicts with all smaller waiting numbers. That joins the groups which contain one, and v goes on the pile without smaller numbers. If a group has smaller numbers in both piles, v fits nowhere."

#### Intuition

The mistake to avoid is deciding too early. In `5 2 4 1 6 3`, are 5 and 4 in the same stack? When the 4 arrives, nothing forces an answer. The 6 decides it later: 4 and 5 both wait, both are smaller than 6, so they must be together. So I keep open what is open. A group is a pair of piles that can still be swapped as a whole.

```text
 5 2 4 has been read             then 1 (leaves at once, and 2 follows), then 6

 group of 5       group of 4     one group
 pile 0  pile 1   pile 0 pile 1  pile 0   pile 1
          5         2      4      5 4       6       4 lies on 5: they must be together
```

**A useful fact:** the groups can be sorted. If I keep them in a stack with the newest on top, all numbers of a group are smaller than all numbers of the groups below it. The reason: v joins every group that contains a smaller number. So the groups left alone have only larger numbers.

Therefore v only has to look at the top groups, one after the other, and can stop at the first one that has no smaller number.

#### Algorithm

For each number v of the input:

1. Start a new group for v. While the smallest number of the top group is less than v, take that group off:
   - Find its pile s whose top is less than v. If the other top is less than v as well, print `IMPOSSIBLE`.
   - Join: its pile s goes under the new group's pile 0, the pile of numbers below v. Its other pile becomes the new group's pile 1.
   - Remember for the group's **owner** (its newest number, always on pile 1) that v is its parent, and whether v is on the opposite pile. That is the case when s = 1.
2. Put v on pile 1, and the new group on top of the groups.
3. Output while possible: the next number, if it has arrived, is the smallest of all, so it is on top of a pile of the top group. Remove a group when both piles are empty.

At the end, go through the numbers from last to first. A number without a parent gets stack 1. Any other number gets its parent's stack or the opposite one, as remembered.

#### Why it is correct

**Invariants after each number:**

1. Two waiting numbers of the same group have a fixed relation, same stack or different stacks, which every valid assignment must respect.
2. In each pile, the numbers get smaller towards the top. So the two tops show the smallest number of the group.
3. The groups are sorted: a group above has only smaller numbers than a group below.

**Joining keeps them.** v conflicts with every smaller waiting number, so all of these must be together, opposite to v. If a group has smaller numbers in both piles, two numbers that must be apart would have to be together: impossible. Suppose several groups are joined. All numbers in an upper group are smaller than the smallest number of the next lower group, which is smaller than v. So an upper group has *only* numbers below v, and its other pile must be empty. Therefore at most the last joined group brings in numbers larger than v, and v goes on top of them. Laying the smaller pile on the larger one keeps the order in pile 0.

**The assignment is valid.** For each conflict u < v, u is waiting when v arrives, so its group is joined, and u ends up in pile 0 and v in pile 1. No conflict shares a stack, and the previous section showed that this is enough.

**The backward pass is right,** because a parent always arrives later than its child. So its stack is known first. The relation was correct when it was stored, and relations inside a group never change.

**The 30-second version to say to the interviewer:**

> "A new number must be apart from all smaller waiting numbers. So I keep groups of waiting numbers whose relation is fixed, each with two piles, sorted so that the smallest group is on top. The new number merges the top groups that contain something smaller: their small piles come together, and it goes on the other side. If one group has smaller numbers on both sides, it's impossible. Each number creates one group and each group is merged once, so it's linear."

#### Dry run

`5 2 4 1 6 3`. A group is written as (pile 0 | pile 1), bottom to top. The top group comes first.

| Number | Groups joined | Groups afterwards | Output | Remembered |
|---|---|---|---|---|
| 5 | none | ( \| 5) | | |
| 2 | none, 5 > 2 | ( \| 2) ( \| 5) | | |
| 4 | group of 2 | (2 \| 4) ( \| 5) | | 2 is opposite to 4 |
| 1 | none | ( \| 1) (2 \| 4) ( \| 5) | 1, 2 | |
| 6 | group of 4, group of 5 | (5 4 \| 6) | | 4 and 5 are opposite to 6 |
| 3 | none | ( \| 3) (5 4 \| 6) | 3, 4, 5, 6 | |

Backwards: 3 → 1, 6 → 1, 1 → 1, 4 → opposite to 6 → 2, 2 → opposite to 4 → 1, 5 → opposite to 6 → 2. In input order: `2 1 2 1 1 1`.

For `2 3 4 1`: after 2 and 3 there is one group (2 | 3). The 4 is larger than both tops, so the answer is `IMPOSSIBLE`.

#### Java code

```java title="Approach 4: groups of waiting numbers (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] input = new int[n];
        for (int i = 0; i < n; i++) {
            input[i] = Integer.parseInt(st.nextToken());
        }
        int[] stack = solve(n, input);           // 1 or 2 for each position, or null
        if (stack == null) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int s : stack) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }

    static int[] solve(int n, int[] input) {
        ArrayDeque<Group> groups = new ArrayDeque<>();   // smallest numbers on top
        int[] below = new int[n + 1];            // the number lying under this one in its pile
        int[] parent = new int[n + 1];           // the later number whose arrival fixed the relation
        boolean[] opposite = new boolean[n + 1]; // is the parent in the other stack?
        int next = 1;                            // the number the output list needs now

        for (int v : input) {
            Group joined = new Group(v, n + 1);
            while (!groups.isEmpty() && groups.peek().smallest() < v) {
                Group g = groups.pop();
                int s = g.top[0] < v ? 0 : 1;    // the pile with waiting numbers below v
                if (g.top[1 - s] < v) return null;       // both piles have one: v fits nowhere
                parent[g.owner] = v;
                opposite[g.owner] = s == 1;      // the owner's own pile is always pile 1
                if (joined.top[0] == n + 1) {
                    joined.top[0] = g.top[s];
                } else {
                    below[joined.bottom[0]] = g.top[s];  // lay the collected pile on this one
                }
                joined.bottom[0] = g.bottom[s];
                joined.top[1] = g.top[1 - s];
                joined.bottom[1] = g.bottom[1 - s];
            }
            below[v] = joined.top[1];            // v goes on the pile without smaller numbers
            if (joined.top[1] == n + 1) joined.bottom[1] = v;
            joined.top[1] = v;
            groups.push(joined);

            while (!groups.isEmpty() && groups.peek().smallest() == next) {
                Group g = groups.peek();
                int s = g.top[0] == next ? 0 : 1;
                g.top[s] = below[next];
                if (g.smallest() == n + 1) groups.pop();
                next++;
            }
        }

        int[] stackOf = new int[n + 1];
        int[] stack = new int[n];
        for (int i = n - 1; i >= 0; i--) {       // parents arrive later, so they are done first
            int v = input[i];
            int p = parent[v];
            stackOf[v] = p == 0 ? 1 : opposite[v] ? 3 - stackOf[p] : stackOf[p];
            stack[i] = stackOf[v];
        }
        return stack;
    }

    /** Numbers whose stacks are fixed relative to each other: two piles of waiting numbers. */
    static final class Group {
        final int owner;                         // the newest number; it was put on pile 1
        final int[] top;                         // n + 1 means "empty pile"
        final int[] bottom = new int[2];

        Group(int owner, int none) {
            this.owner = owner;
            top = new int[] {none, none};
        }

        int smallest() {
            return Math.min(top[0], top[1]);
        }
    }
}
```

#### Time complexity

**O(n)**. Every number creates one group, and a group is joined at most once, so the inner loop runs fewer than n times in total. Joining takes constant time, because a pile is a linked chain: `below` leads from each number to the one under it, and only the bottom end has to be connected. Every number is output once. Measured: under 0.05 seconds for n = 200,000.

#### Space complexity

**O(n) auxiliary**: a few arrays of size n + 1 and at most n small group objects.

## 5. Comparison table

n is the number of values. Nothing is randomised, so expected and worst case have the same bound.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every assignment | O(2^n · n) | O(2^n · n) | O(n) |
| 2. All pairs | O(n²) | O(n²) | O(n) |
| 3. BFS with segment trees | O(n log n) | O(n log n) | O(n) |
| 4. Groups | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every assignment | Follows the statement directly | Ends at about 20 numbers | To test the others |
| 2. All pairs | Shows the key idea in few lines | Too slow for the limit | n up to a few thousand, or as a first full solution |
| 3. BFS with segment trees | Standard tools; no new invariant | Long; needs a final check | When you see the graph but not the groups |
| 4. Groups | Linear, one pass, notices `IMPOSSIBLE` at once | The invariants need care | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the groups (Approach 4). Reach it through the conflict rule. An interviewer will value the rule and its proof more than the last step from n log n to n.

**Is it optimal?** Yes, up to constants: in the worst case a correct program has to read essentially the whole list, so O(n) cannot be improved.

**When another approach is better:** if you find the conflict rule but not the groups, the BFS with trees is a complete solution that passes. A union-find structure that stores "same or opposite" for each number also works instead of the parent links, with nearly linear time.

**When to stop:** when the rule is proved and `5 2 4 1 6 3` works. That input breaks the greedy ideas described in section 9.

## 7. Interview script: code it and test it

### What I say while coding

> "A group has two piles. I store the top and the bottom of each, and n + 1 stands for an empty pile. That value is larger than every number, so the smallest number of a group is the minimum of the two tops, without special cases."

> "The new number is always placed on pile 1 of its group. So the owner's side is known, and I need only one boolean per group when it's joined."

> "When I put the collected pile on the next one, only one link changes: what lies below its bottom number."

> "Then the output loop. And at the end, the pass from the last number to the first."

### Testing out loud

**Normal case, `2 3 1 5 4`:** 3 joins the group of 2, and 2 is remembered as opposite to 3. The 1 lets 1, 2, 3 out. Then 5, and 4 in its own group, and both leave. Backwards: 3 → 1, 2 → 2. The output is `2 1 1 1 1`.

**A late decision, `5 2 4 1 6 3`:** the table above.

**`2 5 1 4 6 3`:** 5 joins 2. The 1 lets 1 and 2 out. The 4 gets its own group above the 5. The 6 joins both, so 4 and 5 are together. The output is `1 2 1 2 1 1`.

**Impossible, `2 3 4 1`:** the 4 finds smaller numbers on both piles.

**Sorted, `1 2 3 4`:** each number leaves at once, nothing is ever joined, and every number gets stack 1.

**Reverse, `4 3 2 1`:** each number is smaller than all waiting ones. Four groups, no joins, all in stack 1.

**n = 1:** one group, which is removed at once. The output is `1`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand | 3 min | No moves between stacks, numbers leave as early as possible |
| The conflict rule | 8 min | When two numbers must be apart, and why that is enough |
| Graph version | 4 min | Two colours, BFS, O(n²) |
| Speed it up | 10 min | Groups, or BFS with trees |
| Code | 12 min | The group class, the join loop, the backward pass |
| Test | 5 min | `5 2 4 1 6 3`, `2 3 4 1`, sorted, reverse |

**Where the time should go:** the conflict rule. Every version depends on it.

**If you are stuck:** play `2 3 4 1` and ask why it fails. The answer contains the rule. If the fast version does not come, write the O(n²) version completely, and then describe which work it repeats.

## 9. Interviewer challenges

### About the rule

#### Why is it enough to look at pairs? Couldn't three numbers cause a problem together?

**What they are testing:** the sufficiency part, which many candidates skip.

**How to reason:** assume that no pair conflicts inside a stack, and look at how the stack is ordered.

**What I say:** "Without a conflict in its stack, a new number always lands on larger ones. So each stack gets smaller towards the top, and the next number to output is always on top once it has arrived. Nothing can get stuck."

**Nuance:** three numbers can make it *impossible*, as in `2 3 4 1`. But they do it through three pairs that cannot all be apart with two stacks.

#### What if you treat every increasing pair as a conflict?

**What they are testing:** whether the condition "still waiting" is understood.

**How to reason:** take the sorted input.

**What I say:** "Then `1 2 3` would be impossible, because three numbers can't all be apart. In fact each of them leaves before the next one arrives. The pair matters only if a number smaller than both comes after them."

**Nuance:** the forbidden picture is "middle, large, small" in this order. For a *single* stack, one such triple already means that sorting is impossible.

### About greedy ideas

#### Why not put each number on any stack whose top is larger?

**What they are testing:** whether you test a greedy idea before believing it.

**How to reason:** look for a moment when both stacks are possible and a later number makes the difference.

**What I say:** "The choice can be wrong. With `2 5 1 4 6 3` and the rule 'stack 1 if possible', 2 goes to stack 1 and 5 to stack 2. The 1 and the 2 leave. Now stack 1 is empty and stack 2 holds the 5. The rule puts 4 on stack 1, and then 6 fits nowhere. With 4 on top of 5, there would be an empty stack for the 6."

**Nuance:** "Choose the stack with the smaller top" handles that input, but it fails on `5 2 4 1 6 3`. At the moment of the choice, 2 goes on the 5, and then the 4 has to go to the empty stack, away from the 5. I checked by program that both rules work for every input with up to five numbers. The first failures have six, so small tests are not enough.

### About the groups

#### Why does the new number never have to look below the first group without a smaller number?

**What they are testing:** the order of the groups, on which the linear time depends.

**How to reason:** use invariant 3.

**What I say:** "All numbers in lower groups are larger than all numbers in this one. If this group has nothing smaller than v, the lower ones don't either."

**Nuance:** without the order, v would have to check all groups, and `n … 3 2 1` would take quadratic time, because it creates n groups.

## 10. Follow-up questions the interviewer might ask

**"What changes with one stack?"**
No choice is left. Push each number, output while possible, and check whether all came out. Impossible exactly when a "middle, large, small" pattern exists. O(n).

**"What about three stacks, or k?"**
The conflict rule stays the same, but now the graph needs k colours. For general graphs, colouring with three or more colours is hard (NP-complete). The conflict graph here has a special form, so I would not claim hardness for this problem without looking it up.

**"How many valid assignments are there?"**
Each connected part of the conflict graph can be swapped on its own. So 2^p, where p is the number of parts, if there is a solution. In Approach 4, p is the count of numbers without a parent.

**"Print the smallest assignment in dictionary order."**
In each part, the first number of the input should get stack 1. Find the part's first number, and swap the whole part if it has stack 2. Still O(n).

**"Print all moves, not only the stacks."**
Play the game once with the assignment and write down each move. There are 2n moves.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Deciding too early.** Both greedy rules in section 9 fail on inputs with six numbers.
- **Forgetting "still waiting".** With every increasing pair as a conflict, `1 2 3` and even Example 1 become `IMPOSSIBLE`.
- **Listing all conflicts.** `2 3 4 … n 1` has about n²/2 of them. An early stop would help in this impossible case, but it is no plan.

### Implementation mistakes

> [!MISTAKE] No test of the second pile
> Without `if (g.top[1 - s] < v) return null;` the program prints `2 1 1 1` for `2 3 4 1`. The 3 and the 4 share a stack, and the game gets stuck after the 2.

> [!MISTAKE] No final check in Approach 3
> BFS removes decided numbers, so it never sees a contradiction. Without the game at the end, impossible inputs get an answer.

- **Joining the piles in the wrong order.** The pile of the upper group has the smaller numbers, so it lies on top of the pile of the lower group.
- **Colouring forwards.** A number's parent arrives later, so the pass has to go from the last number to the first.
- **Reading with `Scanner`.** For 200,000 numbers, a `BufferedReader` with a `StringTokenizer` is much faster, and the limit is 1 second.

## 12. Pattern recognition

**The pattern:** find the forbidden pairs, see a graph that needs two colours, and use the structure of the problem to avoid building the graph.

**Signals in the problem statement:**

- Every element makes one choice between two places.
- Failure can be described with two elements at a time.
- "Any valid solution", which fits free choices per connected part.

**Related problems in this list:**

- [[nc-valid-parentheses|Valid Parentheses]]: the same nesting condition, seen as brackets that must not cross.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: another stack whose values are ordered, where each element is pushed and popped once.
- [[nc-implement-queue-using-stacks|Implement Queue using Stacks]]: two stacks and the question of when elements may move.
- [[cses-collecting-numbers|Collecting Numbers]]: positions of the numbers in a permutation decide what can be done in order.

**Takeaway:** when a greedy choice may be wrong later, do not decide. Store what is fixed ("same" or "opposite") and leave the rest open.

## 13. 60-second revision card

**Key insight:** u < v must be in different stacks exactly when u comes first and still waits when v arrives. Respecting all these pairs is enough.

**Invariant:** waiting numbers form groups with two piles each. Piles get smaller towards the top, and upper groups have smaller numbers than lower groups.

**Complexity:** O(n) time and space. BFS with segment trees: O(n log n).

**Code skeleton:**

```java title="Two Stacks Sorting, compact version"
import java.io.*;
import java.util.*;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim()), none = n + 1, next = 1;
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] input = new int[n], below = new int[n + 1], parent = new int[n + 1], stack = new int[n + 1];
        boolean[] opposite = new boolean[n + 1];
        ArrayDeque<int[]> groups = new ArrayDeque<>();   // top0, bottom0, top1, bottom1, owner
        for (int i = 0; i < n; i++) {
            int v = input[i] = Integer.parseInt(st.nextToken());
            int[] joined = {none, 0, none, v, v};
            while (!groups.isEmpty() && Math.min(groups.peek()[0], groups.peek()[2]) < v) {
                int[] g = groups.pop();
                int s = g[0] < v ? 0 : 2;                // the pile with numbers below v
                if (g[2 - s] < v) {
                    System.out.println("IMPOSSIBLE");
                    return;
                }
                parent[g[4]] = v;
                opposite[g[4]] = s == 2;
                if (joined[0] == none) joined[0] = g[s];
                else below[joined[1]] = g[s];
                joined[1] = g[s + 1];
                if (g[2 - s] != none) {
                    joined[2] = g[2 - s];
                    joined[3] = g[3 - s];
                }
            }
            below[v] = joined[2];
            joined[2] = v;
            groups.push(joined);
            while (!groups.isEmpty() && Math.min(groups.peek()[0], groups.peek()[2]) == next) {
                int[] g = groups.peek();
                g[g[0] == next ? 0 : 2] = below[next++];
                if (g[0] == none && g[2] == none) groups.pop();
            }
        }
        String[] out = new String[n];
        for (int i = n - 1; i >= 0; i--) {               // parents arrive later: done first
            int v = input[i], p = parent[v];
            stack[v] = p == 0 ? 1 : opposite[v] ? 3 - stack[p] : stack[p];
            out[i] = "" + stack[v];
        }
        System.out.println(String.join(" ", out));
    }
}
```

**Main traps:**

- Do not choose a stack early: test `5 2 4 1 6 3` and `2 5 1 4 6 3`.
- A conflict needs "still waiting". Sorted input has none.
- Smaller numbers on both piles of one group mean `IMPOSSIBLE`.
- Colour from the last number to the first.

**What to say in one breath:** "A number must be apart from every smaller number that is still waiting when it arrives, and that is the only rule. I keep groups of waiting numbers with two piles each, the smallest group on top. A new number joins the top groups that contain something smaller, and goes on the other side. One pass, linear time, and a backward pass gives the stacks."
