---
problemId: cses-elevator-rides
title: Elevator Rides
source: cses
sourceUrl: https://cses.fi/problemset/task/1653
difficulty: medium
patterns: [dp, bitmask-dp, subsets, bit-manipulation]
relatedLessons: [a11-bitmask-dp, a13-bitmasking, a11-memoization, a11-tabulation, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A building has one elevator, and n people want to go to the top. You know the weight of each person. The elevator can carry a total weight of at most x in one ride. Find the smallest number of rides that brings everybody up.

**Example 1** (the CSES example)

- Input: `4 10`, then `4 8 6 1`
- Output: `2`
- Why: 4 and 6 ride together (weight 10), and 8 and 1 ride together (weight 9). One ride is not enough, because all four weigh 19.

**Example 2** (an extra example)

- Input: `6 7`, then `3 3 2 2 2 2`
- Output: `2`
- Why: 3 + 2 + 2 = 7, and this works twice. Both rides are completely full.

**What the problem statement guarantees**

- 1 ≤ n ≤ 20.
- 1 ≤ x ≤ 10^9.
- 1 ≤ w_i ≤ x for each weight, so each person fits into the elevator alone.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short. Finding out what it must remember is the hard part.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 2 by hand. Start with the heaviest people, as many would do. How many rides do you get?
3. Look at the limit for n, and then at the limit for x. Which of the two is unusually small?
4. Imagine that the people 4, 6 and 1 of Example 1 are already up or in the elevator. What do you need to know about them before the last person comes?
5. Write a solution that can handle n = 20, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Let the people walk in one after the other. The elevator leaves when the next person does not fit. Two different orders of the same people can lead to nearly the same situation. What is still important about such a situation, and what can you forget?

> [!HINT] Hint 2: the kind of tool you need
> With 20 people there are only about a million different sets of people. Give each set one stored result, and build it from sets with one person less. A set can be written as a whole number: bit i says whether person i is in it.

> [!HINT] Hint 3: almost the whole plan
> For each set, store two numbers: the fewest rides, and with that many rides the smallest possible weight in the last ride. Start with one open, empty ride for the empty set. For each set, try each member as the person who came in last. Take the pair of the set without this person. If the person fits into the last ride, add the weight. If not, add one ride, and the last ride holds only this person. Keep the best pair: fewer rides first, then the smaller weight.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 2, not 3
- [ ] n = 1 gives 1
- [ ] Two people with weight x need two rides
- [ ] n = 20 finishes within a second
- [ ] I can say why fewer rides always beat a lighter last ride

## 3. Interview script: understand the problem (≈5 min)

**Me:** I group the people into rides. Each group weighs at most x, and I want as few groups as possible. Does the order of the people or of the rides matter?

**Interviewer:** No. Only the number of rides counts.

**Me:** Is there a limit on the number of people in one ride?

**Interviewer:** Only the weight limit.

**Me:** Can somebody be too heavy for the elevator?

**Interviewer:** No. Each weight is at most x.

**Me:** So there's always an answer, and n rides are always enough. My first idea is greedy: go from the heaviest to the lightest, and put each person into the first ride with enough room. Let me test it on 3 3 2 2 2 2 with x = 7.

```text
heaviest first, first ride with room
ride 1:   3 3        6 of 7, room for 1
ride 2:   2 2 2      6 of 7, room for 1
ride 3:   2          2 of 7                    3 rides

better
ride 1:   3 2 2      7 of 7
ride 2:   3 2 2      7 of 7                    2 rides
```

**Me:** So greedy fails. Putting the two 3s together looks good at that moment, and it wastes one unit in each ride. What about the smallest number that the total allows, total / x rounded up?

**Interviewer:** Try it.

**Me:** It's a lower bound, but it isn't always reachable. Two people of weight 2 with x = 3 weigh 4 in total, which rounds up to 2 rides, fine. But three people of weight 2 weigh 6, which would be 2 rides. Really no two of them fit together, so it's 3.

**Interviewer:** Good. So you need a search?

**Me:** Yes, and n is at most 20, which is very small. x goes up to 10^9, so I should not use the weight as an index of a table. The small number is the number of people. I'll think about sets of people.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 20 | There are 2^20 = 1,048,576 sets of people. One stored result per set is possible. Going through all 20! orders is not. |
| 1 ≤ x ≤ 10^9 | A table with one place per weight is too large. Weights are values that I store, not indexes. |
| 1 ≤ w_i ≤ x | Everybody fits alone. So opening a new ride always works. |
| Time limit 1 s | About 20 steps for each of the 2^20 sets is fine. 3^20 steps are too many. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order of rides and people does not matter | I may choose any order that is convenient for me, for example one ride after the other. |
| Only the weight limits a ride | I don't have to count the people in a ride. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All weights are on the second line | I read exactly two lines. |
| I print only the number of rides, not the groups | Then two numbers per set are enough. |

### Edge cases I will keep in mind

- One person: `1 1`, weight `1`. The answer is 1.
- Nobody can share: `2 2`, weights `2 2`. The answer is 2.
- Everybody fits into one ride: `3 10`, weights `2 3 5`. The ride is exactly full, and the answer is 1.
- Greedy fails: `6 7`, weights `3 3 2 2 2 2`.
- Large weights: five people with weight 10^9 and x = 10^9. The answer is 5, and the total weight does not fit into an `int`.
- The largest input: n = 20.

## 4. Think out loud: from first idea to best solution

> "I could try every order of the people and fill the elevator in that order. That's far too much, and many orders make the same groups. So I build the groups directly, but there are still very many ways. Then I notice that the future depends only on who is still waiting. That's a set, and there are only a million sets. My first table over sets splits off one whole ride at a time, which costs 3^n steps. Then I add one person at a time. For that, I must also know how much room is left in the last ride."

### Approach 1: Try every order (too slow)

#### What I say out loud

> "The people stand in a queue and walk in one by one. When the next person doesn't fit, the elevator leaves and a new ride starts. If I try every possible queue, one of them must give the best result."

#### Intuition

Let me call the people of Example 1 A = 4, B = 8, C = 6 and D = 1. The order of the queue decides the groups.

```text
queue A B C D:   [4]  [8]  [6 1]        3 rides
queue A C B D:   [4 6]  [8 1]           2 rides
queue C A D B:   [6 4]  [1 8]           2 rides, the same groups
```

Notice the last two lines. They are different queues, but the groups are the same. Here is the first sign of wasted work.

#### Algorithm

1. Start with one empty ride. Keep the best number found so far.
2. For the next place in the queue, try each person who is still waiting.
3. If the person fits into the open ride, add the weight. Otherwise, count one more ride which holds only this person.
4. When everybody is in, compare the number of rides with the best one.
5. Undo the choice and try the next person.

#### Why it is correct

- **Each result is possible:** each queue makes groups with a weight of at most x.
- **The best one is found:** take a best plan and let the people queue up ride by ride. The program fills this queue in the same way, or puts somebody into an earlier ride because there was still room. Entering earlier never makes the number of rides larger. (Approach 4 gives the exact reason.)

#### Dry run

Example 1: the weights 4, 8, 6, 1 and x = 10. These are the first four queues that the program makes. The other 20 don't improve the result.

| Queue | Groups | Rides | `best` after |
|---|---|---|---|
| start | | | 4 |
| 4 8 6 1 | [4] [8] [6 1] | 3 | 3 |
| 4 8 1 6 | [4] [8 1] [6] | 3 | 3 |
| 4 6 8 1 | [4 6] [8 1] | 2 | 2 |
| 4 6 1 8 | [4 6] [1 8] | 2 | 2 |
| 20 more queues | | 2 or 3 | 2 |

In total, 8 of the 24 queues need two rides, and 16 need three. There are 65 calls. The program prints `2`.

#### Java code

```java title="Approach 1: try every order (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] w;
    static int x;
    static int best;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        x = Integer.parseInt(first.nextToken());
        StringTokenizer second = new StringTokenizer(in.readLine());
        w = new int[n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(second.nextToken());
        best = n;                                           // everybody rides alone
        order(0, 1, 0);
        System.out.println(best);
    }

    /** The people w[0..k-1] are in; `rides` rides are used and the open one carries `load`. */
    static void order(int k, int rides, int load) {
        if (k == w.length) {
            best = Math.min(best, rides);
            return;
        }
        for (int i = k; i < w.length; i++) {                // who is next in the queue?
            swap(k, i);
            if (load + w[k] <= x) order(k + 1, rides, load + w[k]);
            else order(k + 1, rides + 1, w[k]);             // the elevator leaves, a new ride starts
            swap(k, i);                                     // undo
        }
    }

    static void swap(int a, int b) {
        int t = w[a];
        w[a] = w[b];
        w[b] = t;
    }
}
```

#### Time complexity

**O(n!)** queues. The number of calls is below 3 · n!, because the levels above the last one add at most 1 + 1/2 + 1/6 + … times n!. Each call does a loop over the people who are waiting, and these loops are the calls themselves.

For n = 10 I counted 9,864,101 calls. For n = 20 there are 20! ≈ 2.4 · 10^18 queues. At a rough 10^8 per second, that is more than 700 years.

#### Space complexity

**O(n)** for the open calls. The queue is made inside the array `w` by swapping.

#### The bridge to the next approach

> "A group of five people is found in 5! = 120 inner orders, and the rides themselves can also be swapped. None of this changes the answer. So I shouldn't choose an order at all. I should choose, for each person, which ride they take. And two empty rides are the same, so I only ever need to offer one empty ride."

### Approach 2: Give each person a ride (too slow)

#### What I say out loud

> "I go through the people in the given order. Each one can enter any ride that is already in use and has room, or open one new ride. And I stop early: if I already use as many rides as my best plan, this branch can't win."

#### Intuition

A choice, a deeper call, and then taking the choice back: this is called **[[a9-constraint-backtracking|backtracking]]**. Here are all calls for Example 1. The brackets show the weight in each ride.

```mermaid title="All calls for the weights 4, 8, 6, 1 and x = 10"
flowchart TD
    A["nobody placed"] -->|"4 opens ride 1"| B["[4]"]
    B -->|"8 opens ride 2"| C["[4] [8]"]
    C -->|"6 joins ride 1"| D["[10] [8]"]
    C -->|"6 opens ride 3"| E["[4] [8] [6]: cut"]
    D -->|"1 joins ride 2"| F["[10] [9]: 2 rides"]
    D -->|"1 opens ride 3"| G["[10] [8] [1]: cut"]
```

Notice the two cut boxes. After the plan with 2 rides was found, a branch with 3 rides can't be better, so nothing below it is tried. With 7 calls instead of 65 we are done.

#### Algorithm

1. `best` starts with n: everybody rides alone.
2. `place(i, rides)`: if `rides` is not smaller than `best`, return.
3. If all people are placed, store `rides` in `best`.
4. Otherwise try each used ride with enough room for person i: add the weight, call `place(i + 1, rides)`, remove the weight.
5. Then try a new ride for person i in the same way.

#### Why it is correct

- **Every grouping is offered once.** Name the rides by the first person who enters them. For a given grouping, each person has exactly one matching choice: the ride where their group already is, or a new one if they are the first of their group.
- **The cut is safe.** The number of rides never gets smaller deeper in the tree. If it is already `best` or more, all plans below are not better than `best`.

#### Dry run

| Call | Weights in the rides | `best` | Decision |
|---|---|---|---|
| `place(0, 0)` | none | 4 | person 4 opens ride 1 |
| `place(1, 1)` | 4 | 4 | 4 + 8 > 10, so 8 opens ride 2 |
| `place(2, 2)` | 4, 8 | 4 | 4 + 6 = 10 fits into ride 1 |
| `place(3, 2)` | 10, 8 | 4 | 10 + 1 is too much; 8 + 1 = 9 fits into ride 2 |
| `place(4, 2)` | 10, 9 | 4 → 2 | all placed |
| `place(4, 3)` | 10, 8, 1 | 2 | **undo**, 1 opens ride 3; 3 ≥ 2, cut |
| `place(3, 3)` | 4, 8, 6 | 2 | **undo**, 6 opens ride 3; 3 ≥ 2, cut |

It prints `2`.

#### Java code

```java title="Approach 2: give each person a ride (only for small or lucky inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] w;
    static int[] load;
    static int x;
    static int best;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        x = Integer.parseInt(first.nextToken());
        StringTokenizer second = new StringTokenizer(in.readLine());
        w = new int[n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(second.nextToken());
        load = new int[n];                                  // load[r] = weight in ride r
        best = n;                                           // everybody rides alone
        place(0, 0);
        System.out.println(best);
    }

    /** The people 0..i-1 have a ride; the rides 0..rides-1 are in use. */
    static void place(int i, int rides) {
        if (rides >= best) return;                          // cannot beat the best plan any more
        if (i == w.length) {
            best = rides;
            return;
        }
        for (int r = 0; r < rides; r++) {
            if (load[r] + w[i] > x) continue;               // too heavy for this ride
            load[r] += w[i];
            place(i + 1, rides);
            load[r] -= w[i];                                // undo
        }
        load[rides] = w[i];                                 // or a ride of their own
        place(i + 1, rides + 1);
        load[rides] = 0;                                    // undo
    }
}
```

#### Time complexity

**Exponential in n.** If all people fit together and nothing is cut, each way to split n people into groups is one leaf. These numbers are called Bell numbers: 115,975 for n = 10, and 51,724,158,235,372 for n = 20, so about 5 · 10^13. The time is at most O(n) for each of the calls.

The cut often helps a lot, but nobody can rely on it. I counted the calls with x = 9 and the weights 2, 2, …, 2, 3, 4:

| n | 14 | 15 | 16 |
|---|---|---|---|
| Calls | 36,632 | 36,634 | 10,680,580 |

With n = 20 this is an official CSES test, and the program had not finished after 8 seconds. The jump at n = 16 has a reason. The total weight is 35, so 4 rides of 9 look possible, but 5 are needed. The program must try everything to find out that 4 don't work. With n = 20 it's the same: 5 rides look possible for the total of 43, and 6 are needed.

#### Space complexity

**O(n)** for the array `load` and the open calls.

#### The bridge to the next approach

> "What is repeated here? Say four people are gone in two full rides: A with B and C with D, or A with C and B with D. Then the same people are still waiting, and the number of rides so far is the same. So the rest of the search is the same, and I do it twice. The best result for the rest depends only on **which people** are left. That's a set. There are 2^20 sets, about a million. So I can store one number for each set."

### Approach 3: Split off one whole ride (too slow for n = 20)

#### What I say out loud

> "Let rides[set] be the fewest rides for the people in this set. One of the rides carries some group. I try every group inside the set that isn't too heavy. The rest of the set is a smaller set, and its answer is already stored. So it's one ride plus the answer for the rest."

#### Intuition

This is **dynamic programming**: solve each smaller question once and store it. The [[cses-dice-combinations|Dice Combinations]] page explains it from the beginning. What is new here is that a question belongs to a **set**. The lesson [[a11-bitmask-dp|Bitmask DP]] covers this kind in general.

How can a set be the index of an array? Write it as a binary number, with one digit per person. Digit 1 means "in the set". Such a number is called a **bitmask**.

```text
person         D  C  B  A
weight         1  6  8  4
value of bit   8  4  2  1

{A, C}         0  1  0  1     = 4 + 1     = 5
{B, D}         1  0  1  0     = 8 + 2     = 10
everybody      1  1  1  1     = 8+4+2+1   = 15
```

Person A has bit 0, on the right. Four expressions are used on this page:

| Java | In words |
|---|---|
| `1 << i` | the set with only person i |
| `set & (1 << i)` | not 0 exactly if person i is in the set |
| `set \| (1 << i)` | the set with person i added |
| `set ^ (1 << i)` | flips person i: if i is in the set, it is the set without i |

A subset has a smaller number than the set itself, because some 1 becomes a 0. So a loop `set = 1, 2, 3, …` meets every subset before the set. That's the order of filling, for free.

#### Algorithm

1. For each set from 1 to 2^n − 1, work out its total weight: the weight of the set without its lowest member, plus that member.
2. Go through all non-empty subsets `group` of the set. The step `group = (group - 1) & set` gives the next smaller one.
3. If the group weighs at most x, then `rides[set ^ group] + 1` is a candidate. Keep the smallest one.
4. Print `rides` for the set of all people.

Why does `(group - 1) & set` work? Subtracting 1 gives the next smaller number. The `&` removes all digits that are not in the set. The result is the largest subset below `group`, so none is skipped.

#### Why it is correct

- **Each candidate is a real plan:** the group rides once, and the rest rides in the best way for the rest.
- **The best plan is among the candidates:** it has some ride with a non-empty group. The other rides form a plan for the rest, which can't be better than the stored best one.
- **The order is right:** `set ^ group` is a subset of the set and smaller, so its entry is final.

#### Dry run

Example 1. "First best group" is the first group in the loop that leads to the final value.

| Set | Binary DCBA | Weight | First best group | Rest | `rides[set]` |
|---|---|---|---|---|---|
| A | `0001` | 4 | A | – | 1 |
| B | `0010` | 8 | B | – | 1 |
| A B | `0011` | 12 | B | A | 2 |
| C | `0100` | 6 | C | – | 1 |
| A C | `0101` | 10 | A C | – | 1 |
| B C | `0110` | 14 | C | B | 2 |
| A B C | `0111` | 18 | A C | B | 2 |
| D | `1000` | 1 | D | – | 1 |
| A D | `1001` | 5 | A D | – | 1 |
| B D | `1010` | 9 | B D | – | 1 |
| A B D | `1011` | 13 | B D | A | 2 |
| C D | `1100` | 7 | C D | – | 1 |
| A C D | `1101` | 11 | C D | A | 2 |
| B C D | `1110` | 15 | C D | B | 2 |
| all | `1111` | 19 | B D | A C | 2 |

The inner loop makes 65 steps in total. It prints `2`.

#### Java code

```java title="Approach 3: split off one whole ride (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int x = Integer.parseInt(first.nextToken());
        StringTokenizer second = new StringTokenizer(in.readLine());
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(second.nextToken());
        System.out.println(splitOff(w, x));
    }

    /** The fewest rides for all people, by splitting one whole ride off each set. */
    static int splitOff(int[] w, int x) {
        int n = w.length;
        long[] weight = new long[1 << n];                   // weight[set] = everybody in the set together
        int[] rides = new int[1 << n];                      // rides[set] = fewest rides for the set
        for (int set = 1; set < (1 << n); set++) {
            int low = Integer.numberOfTrailingZeros(set);   // one member of the set
            weight[set] = weight[set & (set - 1)] + w[low]; // the set without this member, plus the member
            rides[set] = n;                                 // enough for any set
            for (int group = set; group > 0; group = (group - 1) & set) {
                if (weight[group] <= x) {                   // this group fits into one ride
                    rides[set] = Math.min(rides[set], rides[set ^ group] + 1);
                }
            }
        }
        return rides[(1 << n) - 1];
    }
}
```

#### Time complexity

**O(3^n).** For a pair (set, group inside the set), each person has three possibilities: not in the set, in the set but not in the group, or in the group. That gives 3^n pairs. Without the empty groups, there are 3^n − 2^n steps. For n = 10 the program counts 58,025 of them, which fits the formula.

For n = 20 it's 3,485,735,825 steps, about 35 seconds at a rough 10^8 per second. Even if a real computer is several times faster than this rough guide, it's too slow for a limit of one second.

#### Space complexity

**O(2^n)**: one `long` and one `int` for each set. For n = 20 that's 12 · 2^20 bytes, about 12.6 MB.

The weights need `long`: 20 people can weigh 2 · 10^10 together.

#### The bridge to the next approach

> "The states are fine: a million sets. The step is too expensive, since one set can have a million groups. Can I make a smaller step? If I add only one person, there are at most 20 choices per set. But then a ride is built up in several steps, and may be half full. So for each set I need to know the open ride too: how heavy is it? Many plans exist for the same set. I have to find out which one is worth keeping."

### Approach 4: Add one person at a time and store a pair (recommended)

#### What I say out loud

> "For each set I store a pair: the fewest rides, and among all plans with that many rides, the smallest weight in the last ride. To compute the pair for a set, I ask who came in last. I try each member. Without this person I have a smaller set, and its pair is known. If the person fits into its last ride, I add the weight. Otherwise I open a new ride with only this person."

#### Intuition

Let me look at the set {A, B, C} with the weights 4, 8 and 6. Two plans for it end like this:

```text
plan 1:   [4 6]  [8]        2 rides, last ride weighs 8
plan 2:   [8]    [4 6]      2 rides, last ride weighs 10
```

Now D with weight 1 arrives. Plan 1 has room for 2 more, plan 2 has none. So with the same number of rides, the lighter last ride is better. The pairs are (2, 8) and (2, 10), and I keep (2, 8).

But what if one plan has **fewer** rides and the other one a **lighter** last ride? Then the one with fewer rides wins. Suppose x = 10, with the pairs (2, 10) and (3, 1). The first plan can open a new ride whenever it wants. Then it also has 3 rides, and the last one holds only the new person. Nobody can have a last ride with less than that person in it. So the first plan is never behind.

The pairs are compared like words in a dictionary: first the rides, and only if they are equal, the weight. Here is how the pairs of all sets of A, B and C depend on each other. Each arrow adds one person.

```mermaid title="Pairs (rides, weight of the last ride) for A = 4, B = 8, C = 6, x = 10"
flowchart LR
    O["{ }: (1, 0)"] -->|A| A["{A}: (1, 4)"]
    O -->|B| B["{B}: (1, 8)"]
    O -->|C| C["{C}: (1, 6)"]
    A -->|B| AB["{A, B}: (2, 4)"]
    B -->|A| AB
    A -->|C| AC["{A, C}: (1, 10)"]
    C -->|A| AC
    B -->|C| BC["{B, C}: (2, 6)"]
    C -->|B| BC
    AB -->|C| ABC["{A, B, C}: (2, 8)"]
    AC -->|B| ABC
    BC -->|A| ABC
```

Notice the set {A, B}. If B comes last, the pair is (2, 8). If A comes last, it is (2, 4), and this one is kept. And notice {A, B, C}: the best pair (2, 8) comes from {A, C}, whose ride is completely full. B then opens a new one.

#### Algorithm

1. The empty set gets the pair (1, 0): one ride is open, and it is empty.
2. For each set from 1 to 2^n − 1, and each person i in it: take the pair of the set without i.
3. If the last weight plus `w[i]` is at most x, the candidate is (same rides, weight + `w[i]`).
4. Otherwise the candidate is (rides + 1, `w[i]`).
5. Keep the smallest candidate: fewer rides first, then the smaller weight.
6. Print the number of rides for the set of all people.

#### Why it is correct

**The central claim:** if the pair P is not worse than the pair Q, and the same person with weight w is added to both, then the new P is not worse than the new Q. There are two cases.

- **P has the same number of rides and a last ride that is not heavier.** If w fits into Q's last ride, it also fits into P's, and P stays the lighter one. If w does not fit into Q's ride, Q becomes (r + 1, w). P becomes the same pair, or it still has only r rides.
- **P has fewer rides.** After adding the person, P has at most one ride more, so at most as many as Q had before. If the numbers are equal now, then P has opened a new ride, and its last weight is exactly w. Q's last ride also contains this person, so it weighs at least w.

So a worse pair can be thrown away: whatever happens later, the better pair keeps its lead.

**The invariant:** when the loop has finished a set, the stored pair is the best one of all plans for this set. Take a best plan and write down its people ride by ride. Remove the last person i. What remains is a plan for the set without i, and the stored pair of that set is not worse. By the claim, adding i to the stored pair is not worse than adding i to the plan. Opening a new ride although there is room is never needed, because a pair with fewer rides is better.

**Why the empty set has the pair (1, 0):** somebody will ride for sure, because n ≥ 1. So one ride is needed in any case, and it starts empty.

**In 30 seconds:** "Each plan can be built person by person. The future depends only on the set, the number of rides and the weight in the last ride. Fewer rides are always at least as good, because one new ride makes up for any last ride. With equal rides, the lighter one is at least as good. So one pair per set is enough, and I try all people as the last one."

#### Dry run

Example 1: A = 4, B = 8, C = 6, D = 1, x = 10. A candidate is the pair after adding the named person last.

| Set | Binary DCBA | Candidates | Stored pair |
|---|---|---|---|
| { } | `0000` | start value | (1, 0) |
| A | `0001` | A (1, 4) | (1, 4) |
| B | `0010` | B (1, 8) | (1, 8) |
| A B | `0011` | A (2, 4), B (2, 8) | (2, 4) |
| C | `0100` | C (1, 6) | (1, 6) |
| A C | `0101` | A (1, 10), C (1, 10) | (1, 10) |
| B C | `0110` | B (2, 8), C (2, 6) | (2, 6) |
| A B C | `0111` | A (2, 10), B (2, 8), C (2, 10) | (2, 8) |
| D | `1000` | D (1, 1) | (1, 1) |
| A D | `1001` | A (1, 5), D (1, 5) | (1, 5) |
| B D | `1010` | B (1, 9), D (1, 9) | (1, 9) |
| A B D | `1011` | A (2, 4), B (2, 8), D (2, 5) | (2, 4) |
| C D | `1100` | C (1, 7), D (1, 7) | (1, 7) |
| A C D | `1101` | A (2, 4), C (2, 6), D (2, 1) | (2, 1) |
| B C D | `1110` | B (2, 8), C (2, 6), D (2, 7) | (2, 6) |
| all | `1111` | A (2, 10), B (2, 9), C (2, 10), D (2, 9) | (2, 9) |

It prints `2`. Look at the row A C D: A and C fill one ride with 10, and D sits alone in the second ride. This is the lightest possible last ride, and it leaves the most room for B, who arrives in the last row: 1 + 8 = 9.

#### Java code

```java title="Approach 4: add one person at a time and store a pair"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int x = Integer.parseInt(first.nextToken());
        StringTokenizer second = new StringTokenizer(in.readLine());
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(second.nextToken());

        int[] rides = new int[1 << n];                      // fewest rides for the people in the set
        int[] last = new int[1 << n];                       // smallest weight in the last ride, with that many rides
        rides[0] = 1;                                       // nobody is in: one ride is open and empty
        for (int set = 1; set < (1 << n); set++) {
            rides[set] = n + 1;                             // worse than any real plan
            for (int i = 0; i < n; i++) {
                if ((set & (1 << i)) == 0) continue;        // person i is not in the set
                int before = set ^ (1 << i);                // the set without person i
                int r = rides[before];
                int load = last[before] + w[i];
                if (load > x) {                             // no room: person i starts a new ride
                    r++;
                    load = w[i];
                }
                if (r < rides[set] || r == rides[set] && load < last[set]) {
                    rides[set] = r;
                    last[set] = load;
                }
            }
        }
        System.out.println(rides[(1 << n) - 1]);
    }
}
```

#### Time complexity

**O(2^n · n).** The outer loop runs over 2^n − 1 sets and the inner loop over n people. That is about 21 million steps for n = 20. In half of them the person is in the set, and the pair is worked out: n · 2^(n−1) = 10,485,760 times. I counted the same number in a run. At a rough 10^8 steps per second, this fits into the limit of one second.

The size of x and the weights play no role. The input needs O(n) to read.

#### Space complexity

**O(2^n)**: two `int` arrays with 2^20 places each. That's 8 · 2^20 bytes, about 8.4 MB, and 512 MB are allowed. There is no recursion.

An `int` is large enough for the weight: a last ride weighs at most 10^9, plus one person gives at most 2 · 10^9, and the largest `int` is 2,147,483,647.

#### The bridge to the alternative

> "This is what I'd give in the interview. One small thing is left: comparing two numbers in the right order is easy to get wrong. Can one number say the same as the pair?"

### Alternative: write the pair as one number

#### What I say out loud

> "I imagine a long tape that is divided into pieces of length x, one piece per ride. A plan fills the tape from the left. The end of the filled part is one number, and it contains both the rides and the weight of the last one. A smaller number is a better plan."

#### Intuition

The number is (rides − 1) · x + weight of the last ride. For the set {A, B, C} in Example 1 the pair is (2, 8), so the number is 18.

```text
x = 10            0         10        20        30
                  |---------|---------|---------|
{A, C}            4+6=10                             length 10
add B (8)         4+6=10    8.......                 length 18
add D (1)         4+6=10    8.......1                length 19
```

Notice that a new ride starts at a multiple of x. If a person doesn't fit into the open piece, I go to the next multiple first.

#### Algorithm

1. The empty set has length 0.
2. For each set and each member i, take the length `before` of the set without i. `before % x` is the weight in the open ride.
3. If person i fits, start at `before`. Otherwise start at the next multiple of x. Add `w[i]`.
4. Keep the smallest length.
5. The answer is the length of the full set divided by x, rounded up.

#### Why it is correct

The last ride of a plan with somebody in it weighs between 1 and x. So more rides always give a larger number, and with equal rides the lighter one gives the smaller number. This is the same order as for the pairs.

One detail: a full last ride has the remainder 0, as if a new ride were open and empty. In both views the next person starts at the same place on the tape, at this multiple of x. So nothing changes.

#### Dry run

Example 1.

| Set | Length | As a pair |
|---|---|---|
| { } | 0 | nobody |
| A | 4 | (1, 4) |
| B | 8 | (1, 8) |
| A B | 14 | (2, 4) |
| C | 6 | (1, 6) |
| A C | 10 | (1, 10) |
| B C | 16 | (2, 6) |
| A B C | 18 | (2, 8) |
| D | 1 | (1, 1) |
| A D | 5 | (1, 5) |
| B D | 9 | (1, 9) |
| A B D | 14 | (2, 4) |
| C D | 7 | (1, 7) |
| A C D | 11 | (2, 1) |
| B C D | 16 | (2, 6) |
| all | 19 | (2, 9) |

19 / 10 rounded up is 2. It prints `2`.

#### Java code

```java title="Alternative: the pair as one number"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int x = Integer.parseInt(first.nextToken());
        StringTokenizer second = new StringTokenizer(in.readLine());
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(second.nextToken());

        long[] length = new long[1 << n];                   // (rides - 1) * x + weight in the last ride
        for (int set = 1; set < (1 << n); set++) {
            length[set] = Long.MAX_VALUE;
            for (int i = 0; i < n; i++) {
                if ((set & (1 << i)) == 0) continue;        // person i is not in the set
                long before = length[set ^ (1 << i)];
                long used = before % x;                     // 0: the last ride is full, or nobody is in
                long start = used + w[i] <= x ? before : before - used + x;
                length[set] = Math.min(length[set], start + w[i]);
            }
        }
        System.out.println((length[(1 << n) - 1] + x - 1) / x);
    }
}
```

#### Time complexity

**O(2^n · n)**, the same number of steps as in Approach 4. Each step has a division for the remainder, which costs more than an addition.

#### Space complexity

**O(2^n)**: one `long` per set, 8 · 2^20 bytes. That's the same 8.4 MB as two `int` arrays. An `int` would not be enough, because the length can reach 20 · 10^9.

## 5. Comparison table

n = the number of people. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every order | O(n!) | O(n!) | O(n) call stack |
| 2. Give each person a ride | depends on the weights | exponential: at least one leaf for each grouping if nothing is cut | O(n) |
| 3. Split off one whole ride | O(3^n) | O(3^n) | O(2^n) |
| 4. One person at a time, store a pair | O(2^n · n) | O(2^n · n) | O(2^n), two `int` arrays |
| Alternative: the pair as one number | O(2^n · n) | O(2^n · n) | O(2^n), one `long` array |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every order | Easy to believe | Hopeless from about n = 12 | As a reference for small tests |
| 2. Give each person a ride | Little memory; can print the groups; often fast | One unlucky input takes for ever | If good weights are likely, or n is too large for a table |
| 3. Split off one whole ride | The state is only the set; works for any rule about groups | 3^20 steps are too many | n up to about 15, or if a group has special rules |
| 4. One person at a time, store a pair | Fast for each input; short | You must prove which pair is better | The answer in an interview |
| Alternative: one number | One comparison, one array | Remainder and rounding need care | If you like short code and can explain the tape |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say the meaning of the pair in one sentence, and give the reason why fewer rides beat a lighter last ride. Without this reason, the solution is a guess.

**Is it optimal?** It's the usual solution for this limit, and it fits easily. The problem is known as **bin packing**, which is NP-hard: nobody knows an algorithm that is polynomial in n for all inputs. I don't claim that 2^n · n is the best possible.

**When another one is better in practice:** for hundreds of people, a table over sets is impossible. Then people use Approach 2 with better cuts, or a greedy rule that is allowed to be a little wrong. If a group must follow extra rules, such as "these two never ride together", Approach 3 needs only a different test for a group.

**Where to stop:** at 21 million steps and 8.4 MB. Mention the single number as a variant. Don't rewrite the code for it.

## 7. Interview script: code it and test it

### What I say while coding

> "`rides[set]` and `last[set]` belong together. They're the best pair for this set: fewest rides, then the lightest last ride."

> "`rides[0] = 1`, `last[0] = 0`. One ride is open and empty. With 0 rides I'd have to treat the first person as a special case."

> "`1 << n` is 2 to the power n, the number of sets. The full set is that minus 1."

> "`set ^ (1 << i)` removes person i, because I've checked that i is in the set."

> "The load is worked out first. If it's more than x, I throw it away and start a new ride with `w[i]`."

> "I start with n + 1 rides as 'worse than any plan'. The first real candidate always replaces it."

### Testing out loud

**A normal case, `4 10` with `4 8 6 1`:** the last row of my table is the pair (2, 9). It prints `2`. Correct.

**One person, `1 1` with `1`:** only the set 1 exists. Before it, there is (1, 0). 0 + 1 is not more than 1, so the pair is (1, 1). It prints `1`. Correct.

**Nobody can share, `2 2` with `2 2`:** the single sets have (1, 2). For both together 2 + 2 is more than 2, so the pair is (2, 2). It prints `2`. Correct.

**One full ride, `3 10` with `2 3 5`:** the load grows to 10 for the full set. 10 is not more than 10, so nobody opens a new ride. The pair is (1, 10). It prints `1`. Correct.

**Greedy fails, `6 7` with `3 3 2 2 2 2`:** the full set gets (2, 7), two full rides. It prints `2`. Correct.

**Large weights, five times 10^9 with x = 10^9:** each load would be 2 · 10^9, which fits into an `int` and is more than x. So everybody opens a ride. It prints `5`. Correct.

**The largest input, n = 20:** with 18 people of weight 2, one of weight 3, one of weight 4 and x = 9, it prints `6`. The total is 43, so 5 rides would be enough by weight alone. But each ride with only 2s has one unit of waste.

**Official tests:** Approaches 3 and 4 and the alternative give the right answer for all 12 CSES tests stored with this site. Approach 3 needs several seconds for the two tests with n = 20, so it would fail the time limit. Approach 1 did not finish the tests with n = 14 and n = 20 in 8 seconds, and Approach 2 did not finish one of the tests with n = 20.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Only the weight counts, everybody fits alone, n ≤ 20 |
| By hand, greedy | 5 min | A small example where greedy fails |
| Slow search | 4 min | Say it, give the size, do not write it |
| From search to sets | 6 min | What does the future depend on? 2^20 sets |
| The pair | 8 min | Meaning, the two cases of the comparison |
| Code | 7 min | One loop over sets, one over people |
| Test | 5 min | One person, exactly full, Example 1 |
| Questions | 6 min | Overflow, printing the groups, larger n |

**Where the time should go:** into the pair and its proof. Many candidates find the sets and then store too little (only the rides) or too much (one entry per weight).

**If you get stuck:**

1. Say what is left to decide when some people are already gone. The answer is "who is still waiting, and how much room there is".
2. If you don't know which plan to keep for a set, write down two plans for the same set and add one more person to both.
3. If the pair doesn't come to you, offer Approach 3. It's correct, it's short, and it shows the state. Then ask for a cheaper step.

## 9. Interviewer challenges

### About the pair

#### Why is one pair per set enough? A plan with more rides may have a much lighter last ride.

**What they are testing:** whether you can prove that throwing plans away is safe.

**How to reason:** give both plans the same next person. What's the worst that can happen to the plan with fewer rides?

**What I say:** "The worst is that the person doesn't fit and it opens a new ride. Then it has at most as many rides as the other plan, and its last ride holds only the new person. The other plan's last ride also holds the new person, maybe with others. So the plan with fewer rides is still not worse. This stays true for each further person."

**Nuance:** the argument needs that a new person always fits into an empty ride, which is w_i ≤ x. It also needs that all rides have the same limit. With elevators of different sizes the dictionary order would be wrong.

#### What goes wrong if you store only the number of rides, and any last weight that goes with it?

**What they are testing:** whether the second number is needed, and whether you can find an example.

**How to reason:** find a set where two orders give the same rides and different last weights.

**What I say:** "Then I may keep a last ride that is fuller than necessary, and the next person doesn't fit. I tried it: Example 1 still gives 2, so the example doesn't show the mistake. But 3 3 2 2 2 2 with x = 7 gives 3 instead of 2."

**Nuance:** such a bug depends on the order of the people, because the first candidate found is kept. A test with the same weights in a different order may pass.

#### Why do you need to try every member as the last one? Couldn't you always remove the person with the highest index?

**What they are testing:** whether you see that the order of arrival is a real choice here.

**How to reason:** if the last person is fixed, what groups can still be made?

**What I say:** "Then the people would always arrive in index order, and only one queue would be tried. For 4, 8, 6, 1 this is the queue with 3 rides. The groups come from the order: a ride consists of people who arrive one after the other. So I have to allow each member to be the last."

**Nuance:** in Approach 3 it's different. There, one member can be fixed: some ride must contain the lowest person, so it's enough to try the groups with this person. That saves about half of the steps, and it's still O(3^n).

### About the size

#### Your inner loop skips half of its rounds. Can you avoid that?

**What they are testing:** whether you know the usual bit tricks, and whether you know when they matter.

**How to reason:** the members of a set are its 1 digits. How can a loop jump from one to the next?

**What I say:** "`set & -set` gives the lowest 1 digit, and `rest & (rest - 1)` removes it. With those I visit only members, so 10.5 million rounds instead of 21 million. The rounds I skip now are cheap: one test each. I'd keep the simple loop unless a measurement tells me otherwise."

**Nuance:** the growth stays O(2^n · n), because a set has n / 2 members on average.

## 10. Follow-up questions the interviewer might ask

**"Print who rides with whom."**
Store for each set the person who came last in the best pair. Go back from the full set: remove this person, and look at the pair before. If the number of rides got smaller, a ride ended here. One more array with 2^n places (a `byte` is enough), and O(n) time for the walk back.

**"What if there are 1000 people?"**
Then no table over sets is possible. The greedy rule "heaviest first, into the first ride with room" takes O(n log n) for sorting plus O(n²) for a plain search of the ride. It isn't always the best, as 3 3 2 2 2 2 shows, but it's usually close. If the exact answer is needed, a search with good lower bounds is the way, without a promise on the time.

**"What if all weights and x are small, for example x ≤ 10, and n is large?"**
Then people with the same weight are the same. The state is how many people of each weight are left, not which ones. With k different weights, there are at most (n / k + 1)^k states. This is polynomial in n if k is fixed.

**"Two people refuse to ride together."**
The weight of the last ride isn't enough any more, because I must know who is in it. Approach 3 handles it: a group is allowed if it isn't too heavy and doesn't contain both. O(3^n) time and O(2^n) space. For a list of p such pairs, first mark all forbidden groups in O(2^n · p).

**"Is a given number k of rides enough?"**
Compare the answer with k. If k is fixed and the question is whether all k rides can be made exactly full, it's the problem of [[nc-partition-to-k-equal-sum-subsets|equal-sum groups]], and the number of rides isn't needed as a second value, because the total weight of the set tells it.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting greedy.** "Heaviest first" gives 3 rides for 3 3 2 2 2 2 with x = 7, and 2 are possible. "Fill each ride as full as possible" fails too: 5 5 5 3 3 3 with x = 9 starts with 3 + 3 + 3 = 9 and then needs three more rides. With 5 + 3 three times, 3 rides are enough.
- **Rounding up total / x.** It's a lower bound only. For three people of weight 2 and x = 3 it gives 2, and the answer is 3.
- **Storing one entry per weight.** A table over "set and weight of the last ride" doesn't fit, since x goes up to 10^9. The smallest weight is the only one that matters.
- **Storing only the number of rides.** For 3 3 2 2 2 2 this prints `3` (verified).

### Implementation mistakes

> [!MISTAKE] Adding all weights of a set in an `int`
> In Approach 3, `int[] weight` is wrong. Five people of weight 10^9 weigh 5 · 10^9, which becomes 705,032,704 in an `int`. That's less than x = 10^9, so they all seem to fit together, and the program prints `1` instead of `5` (verified). Use `long` for sums of many weights.

- **Starting with 0 rides and an open ride.** Without `rides[0] = 1`, the first ride isn't counted. Example 1 gives `1` instead of `2` (verified).
- **Writing `load >= x`.** Then a ride can't be exactly full. Example 1 gives `3` (verified).
- **Writing `set & 1 << i == 0`.** In Java, `==` is worked out before `&`, so this doesn't compile. Put brackets around the whole `&` expression.
- **Forgetting to set `rides[set]` to a large value.** A new array holds 0, and no candidate has fewer than 0 rides. The program prints `0` (verified).

## 12. Pattern recognition

**The pattern:** dynamic programming over subsets, often called bitmask DP. The state is the set of things that are already used. A small extra value describes the unfinished part, here the weight of the last ride.

**Signals in the problem statement:**

- n is at most about 20, while other numbers are huge.
- Things must be grouped or ordered, and each one is used exactly once.
- What happens next depends on which things are used, not on the order in which they were used.
- A greedy rule fails on a small example.

**Related problems in this list:**

- [[nc-partition-to-k-equal-sum-subsets|Partition to K Equal Sum Subsets]]: the same idea when all groups must be exactly full.
- [[nc-matchsticks-to-square|Matchsticks to Square]]: four groups with the same sum.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: the state is a set and the last city, and routes are counted.
- [[cses-apple-division|Apple Division]]: two groups that are as equal as possible; there it's enough to go through all sets once.
- [[cses-sos-bit-problem|SOS Bit Problem]]: values for all subsets of a set, bit by bit.

**Takeaway:** if n is about 20, ask what depends on the set only. Then find the smallest extra information you need, and prove which value of it is the best.

## 13. 60-second revision card

**Key insight:** for each set of people, one pair is enough: the fewest rides, then the lightest last ride. One ride less always beats a lighter last ride.

**Invariant:** when a set is finished, its pair is the best of all plans for this set. All its subsets have smaller numbers and were finished before.

**Complexity:** O(2^n · n) time, about 21 million steps for n = 20. O(2^n) space, about 8.4 MB.

**Code skeleton:**

```java title="Elevator Rides with one pair per set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer a = new StringTokenizer(in.readLine()), b = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(a.nextToken()), x = Integer.parseInt(a.nextToken());
        int[] w = new int[n], rides = new int[1 << n], last = new int[1 << n];
        for (int i = 0; i < n; i++) w[i] = Integer.parseInt(b.nextToken());
        rides[0] = 1;
        for (int set = 1; set < (1 << n); set++) {
            rides[set] = n + 1;
            for (int i = 0; i < n; i++) {
                if ((set & (1 << i)) == 0) continue;
                int r = rides[set ^ (1 << i)], load = last[set ^ (1 << i)] + w[i];
                if (load > x) { r++; load = w[i]; }
                if (r < rides[set] || r == rides[set] && load < last[set]) { rides[set] = r; last[set] = load; }
            }
        }
        System.out.println(rides[(1 << n) - 1]);
    }
}
```

**Main traps:**

- The pair of the empty set is (1, 0).
- Compare the rides first, then the weight.
- A ride may be exactly full: the test is `load > x`.
- Use `long` if you add up the weights of a whole set.

**What to say in one breath:** "n is 20, so I make a table over all sets of people. For each set I keep the fewest rides and, with that many rides, the lightest last ride. Each member may be the one who came last: they join the last ride or open a new one. Fewer rides always win, since a new ride makes up for any last ride. That's 2 to the n times n, about 21 million steps."
