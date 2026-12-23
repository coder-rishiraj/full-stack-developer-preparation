---
problemId: cses-planets-and-kingdoms
title: Planets and Kingdoms
source: cses
sourceUrl: https://cses.fi/problemset/task/1683
difficulty: medium
patterns: [graphs, strongly-connected-components, dfs, kosaraju, tarjan]
relatedLessons: [a8-scc, a6-dfs, a8-bfs, a8-topological-sorting, a8-graph-representation, a5-stack]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A game has n planets and m teleporters. A teleporter works in one direction only. Two planets belong to the same **kingdom** exactly when you can travel from the first to the second and also back again.

Print the number k of kingdoms. Then print one label from 1 to k for each planet, in the order of the planets 1 to n. Planets of the same kingdom get the same label, and different kingdoms get different labels. Which kingdom gets which number is up to you.

**Example 1** (the CSES example)

- Input: `5 6`, then the teleporters `1 2`, `2 3`, `3 1`, `3 4`, `4 5`, `5 4`
- Output: `2`, then `1 1 1 2 2`
- Why: 1, 2, 3 form a round trip, and 4, 5 lead to each other. You can get from 3 to 4, but never back. The line `2 2 2 1 1` would be right too.

**Example 2** (an extra example)

- Input: `6 7`, then the teleporters `4 1`, `1 2`, `2 1`, `2 3`, `3 5`, `5 3`, `5 6`
- Output: `4`, then for example `2 2 3 1 3 4`
- Why: the kingdoms are {4}, {1, 2}, {3, 5} and {6}. A planet without a way back to itself through others is a kingdom of its own.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each teleporter from a to b.
- Any valid numbering of the kingdoms is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct slow solution is not hard. The fast one contains an idea that very few people find alone, so use the hints without a bad conscience.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 and circle the kingdoms. Then draw each kingdom as one point. Can there be a circle between these points?
3. Say a first solution. How many steps and how much memory does it need for 100,000 planets?
4. In your drawing, start in different kingdoms and walk *against* the arrows. From which kingdom do you stay inside it?
5. Write a fast solution and check it with both examples. Then test a line of 100,000 planets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take one planet. Find everything that it can reach, and everything that can reach it. What is the set of planets that are in both?

> [!HINT] Hint 2: the kind of tool you need
> Walk through the graph depth first, and write down the planets in the order in which they are finished, that is, when all their teleporters have been tried. The planet that is finished last has a special position.

> [!HINT] Hint 3: almost the whole plan
> Go through the finished list from the last to the first planet. If a planet has no label yet, start a new kingdom there and collect everything that you can reach by walking backwards through the teleporters, without entering labelled planets. Everything you collect is one kingdom. Avoid recursion, because a path may have 100,000 planets.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2 kingdoms, Example 2 gives 4
- [ ] A line 1 → 2 → 3 gives 3 kingdoms, a circle gives 1
- [ ] All labels are between 1 and k, and each of them is used
- [ ] A line of 100,000 planets is fast and does not crash
- [ ] I can say why walking backwards from the last finished planet never leaves its kingdom

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two planets are in one kingdom if there's a route in both directions. The routes may go through other planets?

**Interviewer:** Yes, any number of them.

**Me:** Could the way there and the way back lead through a third planet that isn't in the kingdom?

**Interviewer:** What do you think?

**Me:** Say a goes to x, and x goes on to b, and b gets back to a. Then x can reach a as well, through b. And a reaches x. So x is in the kingdom too. No, that can't happen.

**Interviewer:** Good. Can a planet be in two kingdoms?

**Me:** If p is together with a, and also with b, then a can get to b through p, and back. So a and b are in the same kingdom. That means every planet has exactly one kingdom, and the kingdoms are fixed. Only their numbers are free. Let me draw Example 2.

```mermaid title="Example 2: planets on top, the kingdoms as points below"
flowchart LR
    P4["4"] --> P1["1"]
    P1 --> P2["2"]
    P2 --> P1
    P2 --> P3["3"]
    P3 --> P5["5"]
    P5 --> P3
    P5 --> P6["6"]
    A(["{4}"]) --> B(["{1, 2}"])
    B --> C(["{3, 5}"])
    C --> D(["{6}"])
```

**Me:** In the lower row, everything goes to the right. There can't be an arrow back from {3, 5} to {1, 2}, because then these four planets would be one kingdom.

**Interviewer:** Keep that in mind. And a planet without any teleporter?

**Me:** A kingdom with one planet. Does it need a teleporter to itself?

**Interviewer:** No. A planet always belongs to its own kingdom.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | A table of all pairs would have 10^10 entries. There may also be 10^5 kingdoms, so I can't afford a full search for each. |
| 1 ≤ m ≤ 2 · 10^5 | A few passes over all teleporters are fine. |
| 1 ≤ a, b ≤ n | A teleporter may lead to its own planet, and the same teleporter may be listed twice. |
| Labels from 1 to k, any valid numbering | I number the kingdoms in the order in which I find them. |
| Time limit 1 s | Fast input, and one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Routes may pass through other planets | I need searches. Looking at direct teleporters is not enough. |
| A planet without a round trip is its own kingdom | Every planet gets a label. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The graph may fall into parts without any connection | I must start searches from every planet, not only from planet 1. |
| A route may be as long as n − 1 teleporters | A recursive walk could be 100,000 calls deep. I plan without recursion. |

### Edge cases I will keep in mind

- One planet with a teleporter to itself: one kingdom.
- A line 1 → 2 → 3: three kingdoms.
- A circle of 3: one kingdom.
- A repeated teleporter and one that leads to its own planet: no effect.
- Two separate circles: two kingdoms.
- Two circles that share planets: one kingdom.
- A line of 100,000 planets, in both directions: 100,000 kingdoms, without a crash.

## 4. Think out loud: from first idea to best solution

> "By definition I compare what planets can reach. A table of all pairs is too large. But one search forwards and one backwards from a planet give its whole kingdom. That's fine for a few kingdoms, and bad for many, since the searches run far beyond the kingdom. If I started in the right kingdom, a backward search would stay inside. The order in which a depth-first search finishes the planets tells me where to start."

The usual name for such a kingdom is **[[a8-scc|strongly connected component]]**, often shortened to SCC: a largest group of vertices in a directed graph in which everyone can reach everyone. Two facts from the interview are used in every approach:

- Each planet is in exactly one kingdom.
- If each kingdom is drawn as one point, the drawing has no circle. A circle would make all its kingdoms one. This drawing is called the **condensation** of the graph.

### Approach 1: Compare what all planets can reach (too slow, too much memory)

#### What I say out loud

> "For each planet I search everything it can reach, and store that as one row of yes and no. Then p and q are in the same kingdom if q is in the row of p, and p is in the row of q."

#### Intuition

This is the definition. For Example 2, the table looks like this. A `#` in row p and column q means that p can reach q.

```text
to        1  2  3  4  5  6
from 1    #  #  #  .  #  #
from 2    #  #  #  .  #  #
from 3    .  .  #  .  #  #
from 4    #  #  #  #  #  #
from 5    .  .  #  .  #  #
from 6    .  .  .  .  .  #
```

Notice that 1 and 2 have the same row, and so do 3 and 5. Planets of one kingdom can reach exactly the same planets. Rows 4 and 1 differ: 4 reaches 1, but 1 doesn't reach 4.

#### Algorithm

1. Read the teleporters into lists: `head[p]` is the first teleporter of p, `next[t]` the one after t in the same list, `end[t]` the planet where t leads. 0 ends a list.
2. For each planet p, search from p with a queue and store the marks as `reach[p]`.
3. For p = 1 to n: if p has no label, open a new kingdom, and give its label to every q ≥ p with `reach[p][q]` and `reach[q][p]`.
4. Print the number of kingdoms and the labels.

#### Why it is correct

A search marks exactly the planets that can be reached, so `reach` is right. Step 3 tests the definition. It is enough to look at q ≥ p: a smaller q of the same kingdom would have come first and would have given its label to p. Then p would not open a new kingdom.

#### Dry run

Example 2. First the searches.

| Planet | Reaches |
|---|---|
| 1 | 1, 2, 3, 5, 6 |
| 2 | 1, 2, 3, 5, 6 |
| 3 | 3, 5, 6 |
| 4 | 1, 2, 3, 4, 5, 6 |
| 5 | 3, 5, 6 |
| 6 | 6 |

Then the labels.

| p | Has a label? | Planets in both directions | `label[1..6]` |
|---|---|---|---|
| 1 | no | 1, 2 | `1 1 0 0 0 0` |
| 2 | yes | | |
| 3 | no | 3, 5 | `1 1 2 0 2 0` |
| 4 | no | 4 | `1 1 2 3 2 0` |
| 5 | yes | | |
| 6 | no | 6 | `1 1 2 3 2 4` |

It prints `4` and `1 1 2 3 2 4`.

#### Java code

```java title="Approach 1: compare what all planets can reach (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[p] = first teleporter of p, 0 = none
        next = new int[m + 1];                              // next[t] = the teleporter after t in the same list
        end = new int[m + 1];                               // end[t] = the planet where teleporter t leads
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
        }
        boolean[][] reach = new boolean[n + 1][];           // reach[p][q] = there is a route from p to q
        for (int p = 1; p <= n; p++) reach[p] = reachableFrom(p, n);

        int[] label = new int[n + 1];                       // 0 = no kingdom yet
        int kingdoms = 0;
        for (int p = 1; p <= n; p++) {
            if (label[p] != 0) continue;
            kingdoms++;
            for (int q = p; q <= n; q++) {
                if (reach[p][q] && reach[q][p]) label[q] = kingdoms;
            }
        }
        print(kingdoms, label);
    }

    static boolean[] reachableFrom(int s, int n) {
        boolean[] seen = new boolean[n + 1];
        int[] queue = new int[n];
        int size = 0;
        seen[s] = true;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int t = head[queue[i]]; t != 0; t = next[t]) {
                if (seen[end[t]]) continue;
                seen[end[t]] = true;
                queue[size++] = end[t];
            }
        }
        return seen;
    }

    static void print(int kingdoms, int[] label) {
        StringBuilder out = new StringBuilder().append(kingdoms).append('\n');
        for (int p = 1; p < label.length; p++) out.append(label[p]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (n + m)).** There are n searches, and each one looks at up to n planets and m teleporters. For one circle of n planets, I counted 1,000,000 looks at teleporters for n = 1,000, and 4,000,000 for n = 2,000. The second part takes at most n steps for each kingdom, so O(n²) in total. For the largest input this is about 2 · 10^10 steps, which takes minutes at a rough 10^8 per second.

#### Space complexity

**O(n²)** for the table. In practice, a Java `boolean` array uses one byte per entry. With n = 10^5 that is 10^10 bytes, about 10 GB. Only 512 MB are allowed. So this approach fails twice.

#### The bridge to the next approach

> "I compute the rows of all planets, although I use the row of p mostly for one question: is p together with the planet that opened the kingdom? For planet 1, I need two sets. What can 1 reach? And who can reach 1? The first is one search. The second is one search as well, if I walk through the teleporters backwards. The planets in both sets are the kingdom of 1. I give them a label and go on with a planet that has none."

### Approach 2: Two searches for each kingdom (too slow for many kingdoms)

#### What I say out loud

> "I take a planet without a label. One search along the teleporters, one against them. Whoever is found by both is in the kingdom. In later searches, I don't enter planets that have a label already."

#### Intuition

"Who can reach s?" is the same question as "whom can s reach?" in the **reversed graph**, where each teleporter is turned round. [[cses-flight-routes-check|Flight Routes Check]] explains this step in detail, and uses it for a single group.

```text
Example 2, start at 1

forwards:    1  2  3  5  6         {4}  {1  2}  {3  5}  {6}
                                        [ forwards ------->
backwards:   1  2  4               <-------- ]
                                         backwards
in both:     1  2
```

Notice what is wasted here. The forward search ran through 3, 5 and 6, and the backward search went to 4. None of these planets is in the kingdom, and all of them will be searched again.

#### Algorithm

1. Build two sets of lists: the teleporters that leave a planet, and those that arrive.
2. For each planet s without a label, open a new kingdom.
3. Search from s forwards, and mark the planets found in `from`. Search from s backwards, and mark in `back`. Skip planets with a label in both.
4. Every planet in the backward queue that is also marked in `from` gets the label.

The marks hold the number of the kingdom. So nothing has to be cleared between two searches.

#### Why it is correct

A planet found by both searches can be reached from s and can reach s. So it is in the kingdom of s.

Do we lose someone by skipping labelled planets? Take a planet q in the kingdom of s, and a round trip from s through q back to s. All planets on this trip are in the kingdom of s. If one of them had a label, the whole kingdom, including s, would have received this label. But s has none. So no planet of the trip is skipped, and both searches find q.

#### Dry run

Example 2.

| Start | Forward queue | Backward queue | In both | `label[1..6]` |
|---|---|---|---|---|
| 1 | 1, 2, 3, 5, 6 | 1, 2, 4 | 1, 2 | `1 1 0 0 0 0` |
| 3 | 3, 5, 6 | 3, 5 | 3, 5 | `1 1 2 0 2 0` |
| 4 | 4 | 4 | 4 | `1 1 2 3 2 0` |
| 6 | 6 | 6 | 6 | `1 1 2 3 2 4` |

It prints `4` and `1 1 2 3 2 4`.

#### Java code

```java title="Approach 2: two searches for each kingdom (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // teleporter t goes from a[t] to b[t]
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
        }
        int[] firstOut = new int[n + 1], firstIn = new int[n + 1];
        int[] nextOut = lists(a, firstOut);                 // the teleporters that leave a planet
        int[] nextIn = lists(b, firstIn);                   // the teleporters that arrive at a planet

        int[] label = new int[n + 1];                       // 0 = no kingdom yet
        int[] from = new int[n + 1], back = new int[n + 1]; // the last kingdom whose search found the planet
        int[] queue = new int[n];
        int kingdoms = 0;
        for (int s = 1; s <= n; s++) {
            if (label[s] != 0) continue;
            kingdoms++;
            search(s, kingdoms, label, firstOut, nextOut, b, from, queue);
            int size = search(s, kingdoms, label, firstIn, nextIn, a, back, queue);
            for (int i = 0; i < size; i++) {
                if (from[queue[i]] == kingdoms) label[queue[i]] = kingdoms;
            }
        }
        print(kingdoms, label);
    }

    /** Marks every planet without a kingdom that is found from s, and returns how many are in the queue. */
    static int search(int s, int mark, int[] label, int[] head, int[] next, int[] end, int[] seen, int[] queue) {
        int size = 0;
        seen[s] = mark;
        queue[size++] = s;
        for (int i = 0; i < size; i++) {
            for (int t = head[queue[i]]; t != 0; t = next[t]) {
                int q = end[t];
                if (label[q] != 0 || seen[q] == mark) continue;
                seen[q] = mark;
                queue[size++] = q;
            }
        }
        return size;
    }

    /** next[t] = the teleporter after t in the list of the planet start[t]. Fills head with the first ones. */
    static int[] lists(int[] start, int[] head) {
        int[] next = new int[start.length];
        for (int t = 1; t < start.length; t++) {
            next[t] = head[start[t]];
            head[start[t]] = t;
        }
        return next;
    }

    static void print(int kingdoms, int[] label) {
        StringBuilder out = new StringBuilder().append(kingdoms).append('\n');
        for (int p = 1; p < label.length; p++) out.append(label[p]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · (n + m))**, where k is the number of kingdoms. If there is one big circle, two searches do everything: I counted 2,000 looks for n = 1,000. But k can be as large as n. In the line 1 → 2 → … → n, each planet is a kingdom, and the forward search from s runs to the end of the line. I counted 500,499 looks for n = 1,000 and 2,000,999 for n = 2,000. It grows with n², and for n = 10^5 it is about 5 · 10^9. That is too slow.

#### Space complexity

**O(n + m)**: two sets of lists, and a few arrays with n places.

#### The bridge to the next approach

> "The searches run out of the kingdom. Forwards they run into later kingdoms, backwards into earlier ones. What if nobody earlier is left? In Example 2, suppose I start with 4. Nothing arrives there, so the backward search finds 4 and stops. Then I take 1. Backwards from 1 I find 2 and 4, but 4 has a label already. So I get exactly {1, 2}. Then 3, then 6. In this order, a backward search alone gives the kingdom, and the forward search isn't needed. So I need an order in which every kingdom comes before the ones it leads to. How do I get it, if I don't know the kingdoms yet?"

### Approach 3: Finishing order, then backward searches (Kosaraju, recommended)

#### What I say out loud

> "First pass: a depth-first search along the teleporters. When all teleporters of a planet have been tried, the planet is finished, and I append it to a list. Second pass: I read this list from the end. Each planet without a label opens a kingdom, and I collect everyone who can reach it, walking backwards and skipping labelled planets. Each collection is one kingdom."

#### Intuition

A **[[a6-dfs|depth-first search]]** goes on from the newest planet as long as it can. Only if nothing new is left does it go one step back. So a planet is finished after everything new that it led to. Someone who can reach a lot is finished late.

The planet that is finished last of all can't be somewhere in the middle: its kingdom is one that no other kingdom leads to. The proof is below. So that's where the backward search has to start.

**The search without recursion.** The usual recursive method would be up to 100,000 calls deep here. Instead, I keep the current path in an array and use it as a [[a5-stack|stack]]: the last entry is the planet where I stand. I also need to know for each planet which teleporter comes next, because I return to a planet several times. For that, `head[p]` always points to the first *unused* teleporter of p.

```text
Example 2, first pass. "head" shows the next unused teleporter.

path                 step
1                    use 1->2, 2 is new             head[1] = none
1 2                  use 2->3, 3 is new             head[2] = 2->1
1 2 3                use 3->5, 5 is new             head[3] = none
1 2 3 5              use 5->6, 6 is new             head[5] = 5->3
1 2 3 5 6            6 has none: 6 is finished      go back to 5
1 2 3 5              use 5->3, 3 is seen            head[5] = none
1 2 3 5              5 has none: 5 is finished      go back to 3
```

Notice the two visits to planet 5. When the search comes back from 6, `head[5]` already points to 5 → 3. So it continues where it stopped. A queue can't do that, and a stack without this pointer would start the list again.

#### Algorithm

1. Read the teleporters into `a` (start) and `b` (end).
2. **First pass**, `finishOrder`: for each planet s that is not seen, start a path with s. Look at the last planet p of the path:
   - If it has an unused teleporter, use it. If its end is new, mark it and append it to the path.
   - If not, append p to `order` and remove it from the path.
3. **Second pass:** build the lists of the teleporters that *arrive* at a planet.
4. Go through `order` from the last to the first. If the planet has no label, open a new kingdom. Search backwards from it. Every planet without a label that is found gets the label of this kingdom.
5. Print the number of kingdoms and the labels.

This method is known as **Kosaraju's algorithm**.

#### Why it is correct

**Step 1, about two kingdoms.** Suppose that a teleporter leads from kingdom C to another kingdom D. Then the last finished planet of C is finished after every planet of D. To see this, look at the first planet of C and D that the first pass enters:

- **It is a planet x of C.** At that moment, all other planets of C and D are new, and x can reach all of them without leaving C and D. The search finishes x only after everything new behind it is finished. So x is finished after all of D.
- **It is a planet of D.** From there the search can't get to C, since otherwise C and D would be one kingdom. So all planets of D that can be entered from here are finished before any planet of C is even entered. And that is all of D.

In both cases, C has a planet that is finished later than all of D.

**Step 2, the second pass.** Claim: each backward search collects exactly one kingdom. Suppose that it was true for all searches so far. Now the pass starts at p, the last finished planet without a label. Let C be its kingdom.

- **It finds all of C.** By the claim so far, kingdoms get their labels as a whole. So no planet of C has a label yet. Each planet of C has a route to p inside C, and the search walks along it backwards.
- **It finds nothing else.** To leave C backwards, the search would use a teleporter from another kingdom B into C. By step 1, B has a planet that was finished later than all of C, and so later than p. But all planets that were finished later than p have a label. So B has its label already, and the search doesn't enter it.

**By the way:** the kingdoms are numbered so that every teleporter leads to the same label or to a larger one. This is a [[a8-topological-sorting|topological order]] of the kingdoms. The next page, [[cses-coin-collector|Coin Collector]], uses it.

**The 30-second version to say to the interviewer:**

> "If one kingdom leads to another, the first one has a planet that's finished later than the whole second one. So if I go through the planets from last finished to first, and search backwards, every kingdom that could lead into the current one has been labelled before. The search can't leave the current kingdom, and it finds all of it, because everyone in it can reach the start. Each pass uses every teleporter once, so it's linear."

#### Dry run

Example 2, first pass.

| Path | Teleporter | What happens | `order` after |
|---|---|---|---|
| 1 | 1 → 2 | 2 is new | |
| 1 2 | 2 → 3 | 3 is new | |
| 1 2 3 | 3 → 5 | 5 is new | |
| 1 2 3 5 | 5 → 6 | 6 is new | |
| 1 2 3 5 6 | none | 6 is finished | 6 |
| 1 2 3 5 | 5 → 3 | 3 is seen, ignore it | 6 |
| 1 2 3 5 | none | 5 is finished | 6 5 |
| 1 2 3 | none | 3 is finished | 6 5 3 |
| 1 2 | 2 → 1 | 1 is seen, ignore it | 6 5 3 |
| 1 2 | none | 2 is finished | 6 5 3 2 |
| 1 | none | 1 is finished, the path is empty | 6 5 3 2 1 |
| 4 | 4 → 1 | 1 is seen, ignore it | 6 5 3 2 1 |
| 4 | none | 4 is finished | 6 5 3 2 1 4 |

Second pass, `order` from right to left: 4, 1, 2, 3, 5, 6.

| Planet | Label? | Backward search | `label[1..6]` |
|---|---|---|---|
| 4 | none, open 1 | nothing arrives at 4 | `0 0 0 1 0 0` |
| 1 | none, open 2 | 2 is new; 4 has the label 1, skip it | `2 2 0 1 0 0` |
| 2 | 2 | | |
| 3 | none, open 3 | 5 is new; 2 has the label 2, skip it | `2 2 3 1 3 0` |
| 5 | 3 | | |
| 6 | none, open 4 | 5 has the label 3, skip it | `2 2 3 1 3 4` |

It prints `4` and `2 2 3 1 3 4`.

#### Java code

```java title="Approach 3: finishing order, then backward searches (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1];       // teleporter t goes from a[t] to b[t]
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
        }
        int[] order = finishOrder(n, a, b);

        int[] head = new int[n + 1];
        int[] next = lists(b, head);                        // now the teleporters that ARRIVE at a planet
        int[] label = new int[n + 1];                       // 0 = no kingdom yet
        int[] queue = new int[n];
        int kingdoms = 0, size = 0;
        for (int k = n - 1; k >= 0; k--) {                  // the planet that finished last comes first
            if (label[order[k]] != 0) continue;
            int i = size;
            label[order[k]] = ++kingdoms;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int t = head[queue[i]]; t != 0; t = next[t]) {
                    if (label[a[t]] != 0) continue;
                    label[a[t]] = kingdoms;
                    queue[size++] = a[t];
                }
            }
        }
        print(kingdoms, label);
    }

    /** Walks along the teleporters as deep as possible. Lists the planets in the order they are finished. */
    static int[] finishOrder(int n, int[] a, int[] b) {
        int[] head = new int[n + 1];                        // head[p] = first UNUSED teleporter of p
        int[] next = lists(a, head);
        boolean[] seen = new boolean[n + 1];
        int[] path = new int[n], order = new int[n];
        int finished = 0;
        for (int s = 1; s <= n; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int p = path[size - 1], t = head[p];
                if (t == 0) {                               // nothing left to try: p is finished
                    order[finished++] = p;
                    size--;
                    continue;
                }
                head[p] = next[t];                          // t is used now
                if (!seen[b[t]]) {
                    seen[b[t]] = true;
                    path[size++] = b[t];
                }
            }
        }
        return order;
    }

    /** next[t] = the teleporter after t in the list of the planet start[t]. Fills head with the first ones. */
    static int[] lists(int[] start, int[] head) {
        int[] next = new int[start.length];
        for (int t = 1; t < start.length; t++) {
            next[t] = head[start[t]];
            head[start[t]] = t;
        }
        return next;
    }

    static void print(int kingdoms, int[] label) {
        StringBuilder out = new StringBuilder().append(kingdoms).append('\n');
        for (int p = 1; p < label.length; p++) out.append(label[p]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** In the first pass, each planet is put on the path once and taken off once, and each teleporter is used once, because `head[p]` never moves back. In the second pass, each planet enters the queue once, and its arriving teleporters are looked at once. Building the lists takes m steps, twice. For the largest input, this is one or two million simple steps, far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `a`, `b` and two `next` arrays with m + 1 places, and a few arrays with about n places. There is no recursion.

#### The bridge to the next approach

> "This is linear, so the growth can't get better. But I walk through the graph twice, and I need the teleporters in both directions. Can one walk be enough? In the first pass, I know the path from the start to where I stand. If a teleporter leads back to a planet on this path, I've found a round trip, and all planets in between belong together. So the first pass sees the kingdoms already. It doesn't write down enough. If I also remember how far back each planet can get, I can cut out a kingdom at the moment when it is finished."

### Approach 4: One walk with entry numbers (Tarjan)

#### What I say out loud

> "Each planet gets a number when I enter it. low[p] is the smallest number that p is known to get back to. If p is finished and low[p] is still its own number, then p can't get back to anything earlier. So p was the first planet of its kingdom, and the kingdom consists of everything that I've entered since then and that has no label."

#### Intuition

There are two stacks. `path` is the way from the start to the current planet. `open` holds all entered planets that have no label yet. A planet can leave the path and stay in `open`: it is finished, but its kingdom isn't complete.

```text
Example 2, planet 5 is finished         enter   1:1  2:2  3:3  5:4
                                        low     1:1  2:2  3:3  5:3
path   1  2  3  5
open   1  2  3  5                       5 gets back to number 3, so 5
                                        waits: low[5] < enter[5]

one step later, 3 is finished
path   1  2  3                          low[3] = 3 = enter[3]
open   1  2 [3  5]                      3 is the first of its kingdom:
             cut off here               take 5 and 3 out of "open"
```

Notice that 5 was not on the path any more when its kingdom was closed. It waited in `open` for planet 3.

A teleporter to a planet that already *has* a label must be ignored. Its kingdom is closed, so there is no way back from there.

#### Algorithm

1. For each planet s without an entry number, start a path with s.
2. Take the next unused teleporter p → q of the last planet p of the path:
   - q is new: give it the next number, `low[q] = enter[q]`, and append it to `path` and `open`.
   - q has a number, but no label: `low[p]` becomes the smaller one of `low[p]` and `enter[q]`.
   - q has a label: do nothing.
3. If p has no unused teleporter, it is finished. Remove it from the path, and pass `low[p]` on to the planet before it.
4. If `low[p] == enter[p]`, open a new kingdom. Take planets from the end of `open`, up to and including p, and give them the label.

This method is known as **Tarjan's algorithm**.

#### Why it is correct

**What `open` contains.** Every planet in `open` can reach the current end of the path. The planets on the path can, along the path. A finished planet q in `open` has a `low` value smaller than its number, so it gets back to an earlier planet that is open too. Repeating this leads to a planet on the path. So if p → q is a teleporter to an open planet, q can get back to p, and both are in one kingdom.

**When p closes a kingdom, the planets from p to the end of `open` are the kingdom of p.**

- All of them were entered after p, on ways that start at p. So p can reach them. Each except p has a `low` value below its own number, and a planet that p's walk entered cannot get back to a number before p, or `low[p]` would be smaller than `enter[p]`. So going back again and again ends at p. They can reach p, and belong to its kingdom.
- Nobody else belongs to it. No teleporter leads from this group to an open planet before p, since that would lower `low[p]`. The other teleporters that leave the group end in closed kingdoms. Those were closed because nothing leads out of them to an open planet. So there is no way back to p from outside the group.

**The numbering:** a kingdom is closed only after all kingdoms that it leads to. So here every teleporter leads to the same label or to a smaller one, the opposite of Approach 3.

#### Dry run

Example 2. `enter` is 1, 2, 3, 4, 5, 6 for the planets 1, 2, 3, 5, 6, 4. The columns show the state after the step.

| Teleporter | What happens | `path` | `open` | `low` of planets 1 to 6 |
|---|---|---|---|---|
| start | enter 1 | 1 | 1 | `1 - - - - -` |
| 1 → 2 | enter 2 | 1 2 | 1 2 | `1 2 - - - -` |
| 2 → 3 | enter 3 | 1 2 3 | 1 2 3 | `1 2 3 - - -` |
| 3 → 5 | enter 5 | 1 2 3 5 | 1 2 3 5 | `1 2 3 - 4 -` |
| 5 → 6 | enter 6 | 1 2 3 5 6 | 1 2 3 5 6 | `1 2 3 - 4 5` |
| none | 6 finished, 5 = 5: kingdom 1 is {6} | 1 2 3 5 | 1 2 3 5 | `1 2 3 - 4 5` |
| 5 → 3 | 3 is open, its number is 3 | 1 2 3 5 | 1 2 3 5 | `1 2 3 - 3 5` |
| none | 5 finished, 3 < 4: it waits | 1 2 3 | 1 2 3 5 | `1 2 3 - 3 5` |
| none | 3 finished, 3 = 3: kingdom 2 is {5, 3} | 1 2 | 1 2 | `1 2 3 - 3 5` |
| 2 → 1 | 1 is open, its number is 1 | 1 2 | 1 2 | `1 1 3 - 3 5` |
| none | 2 finished, 1 < 2: it waits | 1 | 1 2 | `1 1 3 - 3 5` |
| none | 1 finished, 1 = 1: kingdom 3 is {2, 1} | empty | empty | `1 1 3 - 3 5` |
| start | enter 4 | 4 | 4 | `1 1 3 6 3 5` |
| 4 → 1 | 1 has a label, ignore it | 4 | 4 | `1 1 3 6 3 5` |
| none | 4 finished, 6 = 6: kingdom 4 is {4} | empty | empty | `1 1 3 6 3 5` |

It prints `4` and `3 3 2 4 2 1`. The kingdoms are the same as before, with other numbers.

#### Java code

```java title="Approach 4: one walk with entry numbers (Tarjan)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1];                        // head[p] = first unused teleporter of p, 0 = none
        int[] next = new int[m + 1];                        // next[t] = the teleporter after t in the same list
        int[] end = new int[m + 1];                         // end[t] = the planet where teleporter t leads
        for (int t = 1; t <= m; t++) {
            int a = read(in);
            end[t] = read(in);
            next[t] = head[a];
            head[a] = t;
        }

        int[] enter = new int[n + 1];                       // 1 for the first planet entered, 0 = new
        int[] low = new int[n + 1];                         // smallest number that p is known to get back to
        int[] label = new int[n + 1];                       // 0 = no kingdom yet
        int[] path = new int[n], open = new int[n];         // open = entered planets without a kingdom
        int entered = 0, kingdoms = 0, opened = 0;
        for (int s = 1; s <= n; s++) {
            if (enter[s] != 0) continue;
            int size = 0;
            path[size++] = s;
            open[opened++] = s;
            enter[s] = low[s] = ++entered;
            while (size > 0) {
                int p = path[size - 1], t = head[p];
                if (t != 0) {
                    head[p] = next[t];                      // t is used now
                    int q = end[t];
                    if (enter[q] == 0) {                    // new: go there
                        path[size++] = q;
                        open[opened++] = q;
                        enter[q] = low[q] = ++entered;
                    } else if (label[q] == 0) {             // open: q can still get back to the path
                        low[p] = Math.min(low[p], enter[q]);
                    }
                    continue;
                }
                size--;                                     // p is finished
                if (size > 0) low[path[size - 1]] = Math.min(low[path[size - 1]], low[p]);
                if (low[p] == enter[p]) {                   // no way back before p: close a kingdom
                    kingdoms++;
                    int q;
                    do {
                        q = open[--opened];
                        label[q] = kingdoms;
                    } while (q != p);
                }
            }
        }
        print(kingdoms, label);
    }

    static void print(int kingdoms, int[] label) {
        StringBuilder out = new StringBuilder().append(kingdoms).append('\n');
        for (int p = 1; p < label.length; p++) out.append(label[p]).append(' ');
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each planet is put on `path` and on `open` once, and removed from each once. Each teleporter is used once. There is one walk instead of two, but each step does a little more.

#### Space complexity

**O(n + m)**: `next` and `end` with m + 1 places, and six arrays with about n places. The teleporters are stored in one direction only. For m = 2 · 10^5, this saves two arrays of about 0.8 MB each, compared with Approach 3.

## 5. Comparison table

n = number of planets, m = number of teleporters, k = number of kingdoms (from 1 to n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all rows | O(n · (n + m)) | O(n · (n + m)) | O(n² + m) |
| 2. Two searches per kingdom | O(k · (n + m)) | O(n · (n + m)) | O(n + m) |
| 3. Finishing order, then backwards | O(n + m) | O(n + m) | O(n + m) |
| 4. Entry numbers | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all rows | The definition as a program; the table also answers every "can p reach q?" | About 10 GB and 2 · 10^10 steps for the largest input | As a reference for tests |
| 2. Two searches per kingdom | Two ordinary searches; easy to believe | Slow for many small kingdoms | If only one kingdom is wanted, or k is small |
| 3. Finishing order, then backwards | Two simple passes, a short proof; labels in the order of the arrows | Needs the reversed lists | The answer in an interview |
| 4. Entry numbers | One walk, no reversed lists | Three rules for `low`, easy to get one wrong | If you know it well, or only outgoing links are available |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. You can develop it from Approach 2 in front of the interviewer, and each pass alone is a standard search. Say Approach 2 first. It is a correct solution, and it explains why the order matters.

**Is it optimal?** Yes, in time. In the worst case, a correct program must read essentially all teleporters, because in a circle, each single one decides between one kingdom and many. So Ω(n + m) is a lower bound.

**When another one is better in practice:** Approach 4 is the common choice in libraries, since it needs one walk and one direction. If you have written it often, give it. If not, the risk of a wrong rule is higher than the gain.

**Where to stop:** after Approach 3, with one or two sentences about Approach 4. Both are linear.

## 7. Interview script: code it and test it

### What I say while coding

> "`lists` builds linked lists in arrays: `head` for the first teleporter of a planet, `next` for the following one. I call it with the starts for the first pass, and with the ends for the second."

> "In the first pass, I mark a planet as seen when I append it to the path, not when it is finished. Otherwise it could get onto the path twice."

> "`head[p] = next[t]` uses up the teleporter. When I come back to p later, I continue with the next one."

> "The planet goes into `order` when nothing is left to try. This line must be in the 'finished' branch, not at the start."

> "Second pass: from the end of `order` to the front. `label` is also the 'seen' mark, with 0 for 'no kingdom yet'."

> "I use one `queue` for all kingdoms. `size` keeps growing, and `i` starts where the last kingdom ended. Every planet enters it once, so n places are enough."

### Testing out loud

**A normal case, Example 1:** the first pass finishes 5, 4, 3, 2, 1. The second one starts at 1 and walks backwards to 3 and 2. Then it starts at 4 and finds 5, while 3 has a label. It prints `2` and `1 1 1 2 2`. Correct.

**One planet, `1 1` / `1 1`:** the teleporter leads to a planet that is seen. It prints `1` and `1`. Correct.

**A line, `3 2` / `1 2` / `2 3`:** finished in the order 3, 2, 1. Backwards from 1: nothing. From 2: planet 1 has a label. From 3: planet 2 has a label. It prints `3` and `1 2 3`. Correct.

**A circle, `3 3` / `1 2` / `2 3` / `3 1`:** finished in the order 3, 2, 1. Backwards from 1, I find 3, then 2. It prints `1` and `1 1 1`. Correct.

**A repeated teleporter and one to its own planet, `3 3` / `1 2` / `1 2` / `2 2`:** finished in the order 2, 1, 3. It prints `3` and `2 3 1`. Planet 3 gets the label 1, because it was finished last. Correct.

**Two separate circles, `4 4` / `1 2` / `2 1` / `3 4` / `4 3`:** finished in the order 2, 1, 4, 3. The second pass starts at 3. It prints `2` and `2 2 1 1`. Correct.

**Two circles that share planets, `4 5` / `1 2` / `2 3` / `3 1` / `3 4` / `4 2`:** the circles are 1, 2, 3 and 2, 3, 4. Backwards from 1, I get to 3, 2 and 4. It prints `1` and `1 1 1 1`. Correct.

**A line of 100,000 planets:** the path grows to 100,000 entries in an array. Each backward search stops at once, since the planet before has a label. It prints 100,000 kingdoms. The line in the other direction works too: there, every path has one planet only.

**Official tests:** all four programs pass the 5 CSES tests stored with this site, which have 10 planets each. The labels may differ from the stored ones, so my test compares the groups and not the numbers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Routes both ways, each planet in one kingdom, free numbering |
| First ideas | 5 min | Table of all pairs; two searches per kingdom |
| The order | 9 min | Kingdoms as points, no circle, who is finished last |
| Code | 11 min | Two passes, no recursion |
| Test | 5 min | Line, circle, separate parts |
| Challenges and follow-ups | 9 min | Why backwards, one-walk version |
| Reserve | 2 min | |

**Where the time should go:** into the argument about two kingdoms. If you can say why the last finished planet is in a kingdom that nobody leads to, the rest follows.

**If you get stuck:**

1. Offer Approach 2 and its weakness: the searches run out of the kingdom. That is the question to work on.
2. Draw the kingdoms as points from left to right. Ask from which side a backward search stays inside.
3. If you forget which pass goes in which direction, test it with `1 → 2`. The first pass finishes 2, then 1. The second starts at 1. Forwards it would collect 2 as well, which is wrong. So it must go backwards.

## 9. Interviewer challenges

### About the idea

#### Why do you need the reversed teleporters? Could you read the finishing order from the front and search forwards?

**What they are testing:** whether you know exactly what the finishing order tells you, and what it doesn't.

**How to reason:** the last finished planet is in a kingdom that nobody leads to. Does it follow that the first finished one is in a kingdom that leads nowhere? Try a round trip with an extra exit.

**What I say:** "It sounds symmetric, but it's wrong. Take the teleporters 1 to 3, 1 to 2, and 2 to 1. My search goes from 1 to 2 first. Planet 2 has only the teleporter back to 1, which is seen. So 2 is finished first. But from 2, I can go to 1 and then to 3. A forward search from 2 would put all three into one kingdom. I tried it, and it prints one kingdom instead of two."

**Nuance:** with the input order `1 2`, `2 1`, `1 3`, the same wrong program gives the right answer, because then 3 is finished first. Such a bug can survive a few examples. If you want to avoid the reversed lists, do the *first* pass on the reversed graph and the second on the original one: the two graphs have the same kingdoms. But you still need both.

#### In the version with entry numbers, why do you ignore teleporters to planets with a label?

**What they are testing:** the most common mistake in this algorithm.

**How to reason:** `low` should mean "I can get back to there". What can you say about a planet whose kingdom is closed?

**What I say:** "A labelled planet has a smaller number, but there's no way from it to me. If I used its number, my `low` value would claim a way back that doesn't exist. The smallest example is two planets and the teleporter 2 to 1. Planet 1 is closed first. Then 2 would take the number of 1, look as if it could get back, and never open its own kingdom. The program prints one kingdom, and the label 0 for planet 2."

**Nuance:** I use `enter[q]` for an open planet, not `low[q]`. With `low[q]`, the labels would come out right as well, but then `low` no longer has the clear meaning that is needed for related questions, such as finding cities whose loss cuts a network.

### About the program

#### Would a recursive version be all right in Java?

**What they are testing:** if you connect the constraints with the call stack.

**How to reason:** how deep can the recursion get? Look for the input with the longest path.

**What I say:** "The depth is the length of the path, up to 100,000 for a line. I tried a recursive first pass on JDK 17 with default settings. A line of 20,000 planets worked, and 25,000 ended with a `StackOverflowError`, four times out of four each. So I keep the path in an array."

**Nuance:** the limit depends on the machine, the JVM and its settings. One can start a thread with a larger stack, but the Java documentation allows a JVM to ignore the requested size. The array version doesn't depend on any of that.

#### Could the first pass be a breadth-first search?

**What they are testing:** whether "finished" is more than a word for you.

**How to reason:** in the proof, x is finished after everything new behind it. Is there a similar moment in a breadth-first search?

**What I say:** "No. In a queue, a planet is done as soon as its direct teleporters have been used. What lies behind them comes later. So the order says nothing about who can reach whom. The second pass is different: there I only collect everything that can be found, so a queue is fine."

**Nuance:** the order in which planets are *entered* doesn't work either, not even with a depth-first search. If the second pass starts with the first entered planet, Example 2 gives three kingdoms instead of four: 1 is entered before 4, so the backward search from 1 collects 4 as well.

## 10. Follow-up questions the interviewer might ask

**"Each planet has some gold. How much can you collect on one trip?"**
Inside a kingdom, you can collect everything. Between kingdoms, there is no way back. So add up the gold of each kingdom, and find the best path through the kingdoms in the order of the labels. O(n + m) time and space, see [[cses-coin-collector|Coin Collector]].

**"Answer many questions of the form: can I get from p to q?"**
If both have the same label, yes. If `label[p] > label[q]` in Approach 3, no. Otherwise, more information is needed, for example one bit row for each kingdom: O(k · m / 64) time and O(k² / 64) `long` values. See [[cses-reachability-queries|Reachability Queries]].

**"What is the smallest number of teleporters to add, so that there is only one kingdom?"**
Count the kingdoms without an arriving teleporter from outside, and those without a departing one. For k > 1, the answer is the larger number. O(n + m) time, see [[cses-new-flight-routes|New Flight Routes]].

**"Which planets lie on a round trip?"**
All planets in kingdoms with at least two members, and those with a teleporter to themselves. O(n + m) time and space.

**"The connections work in both directions."**
Then a way there is always a way back, and kingdoms are ordinary connected components. One search per component is enough, O(n + m), as in [[cses-building-roads|Building Roads]].

**"What else can this be used for?"**
For wishes of the form "x or y", where each of x and y can be chosen as true or false. Every wish becomes two arrows ("if not x, then y"), and the kingdoms show whether all wishes fit together. See [[cses-giant-pizza|Giant Pizza]]. O(n + m) for n choices and m wishes.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating every circle as a kingdom.** Two circles that share a planet are one kingdom. A list of circles is not the answer.
- **Using union-find.** It ignores the direction. Example 1 would be one group.
- **Second pass in the order 1, 2, 3, …** The backward search is only safe if all earlier kingdoms have a label. Without the finishing order, Example 2 gives 3 kingdoms (verified), since the search from 1 also collects planet 4. Example 1 still comes out right.
- **Mixing up "entered" and "finished".** The list must be filled at the end of a planet's work.

### Implementation mistakes

> [!MISTAKE] Both passes in the same direction
> If the second pass also goes along the teleporters, it runs from the first kingdom into all others. Example 1 gives `1` kingdom instead of `2`, and Example 2 gives `1` instead of `4` (verified).

- **Taking teleporters to closed planets into account** in Approach 4. For `2 1` / `2 1` it prints `1` and the labels `1 0` (verified). Example 1 doesn't show the mistake.
- **Starting the list of a planet again** after coming back to it. The search stays correct, but a planet with d teleporters is scanned up to d times, which can cost d² steps.
- **Starting only at planet 1.** Planets that can't be reached from 1 are then never finished, and get no label.
- **Printing with `System.out.print` for each planet.** 100,000 small writes are slow. Collect the text in a `StringBuilder`.

## 12. Pattern recognition

**The pattern:** strongly connected components. Merge everything that can reach each other into one point. What remains is a graph without circles, and there most questions are easier.

**Signals in the problem statement:**

- A directed graph, and "from a to b and from b to a".
- "Groups in which everyone can reach everyone."
- A question that would be easy without circles, such as the best path or the number of starts.
- Things that depend on each other in a circle and must be treated as one.

**Related problems in this list:**

- [[cses-flight-routes-check|Flight Routes Check]]: is there only one kingdom?
- [[cses-coin-collector|Coin Collector]]: the best path through the kingdoms.
- [[cses-giant-pizza|Giant Pizza]]: choices with conditions, solved with kingdoms.
- [[cses-reachability-queries|Reachability Queries]]: who can reach whom, for many pairs.
- [[cses-round-trip-ii|Round Trip II]]: find a single circle in a directed graph.
- [[cses-course-schedule|Course Schedule]]: an order for a graph without circles.

**Takeaway:** first merge the kingdoms, then think. The graph of the kingdoms has no circles, and the finishing order gives you its order for free.

## 13. 60-second revision card

**Key insight:** if kingdom C leads to kingdom D, then C has a planet that is finished later than all of D. So backward searches in the order "last finished first" stay inside one kingdom each.

**Invariant:** in the second pass, every kingdom is labelled completely or not at all, and all kingdoms that lead into the current one have a label.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Planets and Kingdoms with two passes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] a = new int[m + 1], b = new int[m + 1], out = new int[m + 1], back = new int[m + 1];
        int[] firstOut = new int[n + 1], firstBack = new int[n + 1];
        for (int t = 1; t <= m; t++) {
            a[t] = read(in);
            b[t] = read(in);
            out[t] = firstOut[a[t]]; firstOut[a[t]] = t;
            back[t] = firstBack[b[t]]; firstBack[b[t]] = t;
        }
        int[] order = new int[n], stack = new int[n], label = new int[n + 1];
        boolean[] seen = new boolean[n + 1];
        for (int s = 1, done = 0; s <= n; s++) {            // pass 1: order of finishing
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            stack[size++] = s;
            while (size > 0) {
                int p = stack[size - 1], t = firstOut[p];
                if (t == 0) {
                    order[done++] = p;
                    size--;
                } else {
                    firstOut[p] = out[t];
                    if (!seen[b[t]]) {
                        seen[b[t]] = true;
                        stack[size++] = b[t];
                    }
                }
            }
        }
        int kingdoms = 0;
        for (int k = n - 1; k >= 0; k--) {                  // pass 2: backwards, last finished first
            if (label[order[k]] != 0) continue;
            int size = 0;
            label[order[k]] = ++kingdoms;
            stack[size++] = order[k];
            while (size > 0) {
                for (int t = firstBack[stack[--size]]; t != 0; t = back[t]) {
                    if (label[a[t]] != 0) continue;
                    label[a[t]] = kingdoms;
                    stack[size++] = a[t];
                }
            }
        }
        StringBuilder text = new StringBuilder().append(kingdoms).append('\n');
        for (int p = 1; p <= n; p++) text.append(label[p]).append(' ');
        System.out.println(text);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Append to `order` when a planet is finished, not when it is entered.
- The second pass goes from the last to the first, and backwards.
- Start the first pass from every planet.
- With entry numbers: ignore planets that have a label.

**What to say in one breath:** "A depth-first search lists the planets as they are finished. From the last one to the first, I collect everyone who can reach the planet and has no label yet. That's exactly one kingdom, because every kingdom leading into it was finished later and is labelled already. Two passes, linear time."
