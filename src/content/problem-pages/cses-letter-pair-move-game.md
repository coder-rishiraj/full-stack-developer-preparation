---
problemId: cses-letter-pair-move-game
title: Letter Pair Move Game
source: cses
sourceUrl: https://cses.fi/problemset/task/2427
difficulty: hard
patterns: [additional, constructive-algorithms, greedy, bfs, state-space-search]
relatedLessons: [a8-bfs, a6-bfs, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are 2n boxes in a line. Two neighbouring boxes are empty, and I call them the **gap**. The other boxes hold n − 1 letters A and n − 1 letters B. In one turn, you take two letters from two neighbouring boxes and put them into the gap. They keep their order, and the boxes they came from become the new gap.

Find a list of turns after which every A stands before every B. The gap may end anywhere. Print the number of turns and the row after each turn. At most 1000 turns are allowed. If it is impossible, print `-1`.

**Example 1** (the first CSES example)

```text
Input        Output
3            2
AB..BA       ABBA..      B and A move from the end into the gap
             A..ABB      the two B in the middle move to the end
```

**Example 2** (the second CSES example)

- Input: `3`, then `ABAB..`
- Output: `-1`
- Why: whatever you do, only ten different rows can come up, and in each of them a B stands before an A.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100, so there are at most 200 boxes.
- Every valid list with at most 1000 turns is accepted. It need not be the shortest one.
- If a solution exists, then one with at most 10n turns exists.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Write letters on eight small pieces of paper, or use two kinds of coins. Moving them by hand shows you quickly what is hard.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Play `AB..BA` and then `BABA..` with n = 3. One of them can be solved.
3. Take a longer row, such as `BABABA..`. Try to get an A into the first box. How many turns do you need?
4. Now get an A into the second box, without touching the first one.
5. Look for a position in which your method gets stuck, and repair it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You don't need a short solution. 1000 turns for 200 boxes is a lot. How many turns do you need to make only ONE box right, if everything else may become a mess?

> [!HINT] Hint 2: the kind of tool you need
> Work from the left, box by box, and never touch a finished box again. First bring the gap to the box that you want to fill. Then bring an A there, together with its right neighbour. Very small rows are special: for them, try all rows that can be reached (breadth-first search).

> [!HINT] Hint 3: almost the whole plan
> For box p that has no A: move the letters of the boxes p and p + 1 into the gap, so that the gap is at p. Then take the first A to the right of the gap and its right neighbour, and move both into the gap. Two things can go wrong. Box p can be cut off, with the gap directly behind it: then move another pair into the gap first. And the last A can stand in the very last box, without a right neighbour: avoid this forever by putting a B into the last box at the start. For n ≤ 3, use the search.

**Check yourself before revealing the walkthrough**

- [ ] `AB..BA` gives a valid list, and `ABAB..` gives -1
- [ ] `..` gives 0 turns, and `B..A` gives -1
- [ ] `BBBAA..A` works, where the last A is cut off at the right end
- [ ] `B..AABBA` works, where the first box is cut off
- [ ] I can say how many turns I need at most for n = 100, and why

## 3. Interview script: understand the problem (≈4 min)

**Me:** I always move exactly two letters, and they must be neighbours. Can the pair stand on either side of the gap, at any distance?

**Interviewer:** Yes. Any two neighbouring boxes that both have a letter.

**Me:** Then the letters inside the pair never change their order. If I move `BA`, it's still `BA` afterwards. So I can't repair a wrong pair directly.

**Interviewer:** Right. That's what makes it a puzzle.

**Me:** Let me play the example by hand.

```text
box     1  2  3  4  5  6
        A  B  .  .  B  A      start
        A  B  B  A  .  .      boxes 5, 6 went to 3, 4
        A  .  .  A  B  B      boxes 2, 3 went to 5, 6
```

**Me:** The second turn took the letters of boxes 2 and 3. One of them had been there from the start, and the other one had arrived in the turn before. So the trick is to cut the row at a different place than before. The gap is still inside the row at the end. Is that allowed?

**Interviewer:** Yes. Only the order of the letters counts.

**Me:** And you don't ask for the fewest turns, only for at most 1000?

**Interviewer:** Exactly.

**Me:** That changes everything. I don't have to be clever with each turn. I need a method that always works, and a bound that I can prove.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100, so up to 200 boxes | The number of different rows is astronomical. A search over all of them works only for small n. |
| At most 1000 turns | For n = 100, that is 10 turns for each A. A simple method with a small fixed cost per letter is enough. |
| Any valid list is accepted | I may choose the method that is easiest to prove. |
| Print -1 if it is impossible | I must know exactly which starts can't be solved. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both boxes of the pair must have a letter | A letter between the gap and the edge of the row can't move at once. |
| The gap may end anywhere | I only care about the order of the letters. |
| The row is printed after each turn, not before the first one | A sorted start gives `0` and nothing else. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input row is valid: one gap, equal numbers of A and B | The statement describes it that way. I don't check it. |
| n = 1 is a real case | Then the row is `..`, there are no letters, and the answer is 0. |

### Edge cases I will keep in mind

- n = 1: only the gap.
- n = 2: `A..B` is done, `B..A` can't be solved. There is only one pair, or none.
- n = 3: some starts can be solved, others not.
- A row that is sorted at the start.
- The last box is cut off: `BBBAA..A`.
- The first box is cut off: `B..AABBA`.
- n = 100 with a bad start.

## 4. Think out loud: from first idea to best solution

> "For a tiny row I can try everything. For 200 boxes I can't. But I have many turns to spend. So I want a small routine that makes one box right, in at most three turns, without touching the boxes that are finished. Then I repeat it. The difficulty is at the edges: a letter without a neighbour can't move."

### Approach 1: Search all rows (too slow)

#### What I say out loud

> "Each row is a point in a graph, and each turn is a connection between two rows. I start at the given row and look at all rows that are one turn away, then two turns away, and so on. The first sorted row that I find gives the shortest list."

#### Intuition

This is a **breadth-first search**: visit everything at distance 1, then everything at distance 2, and so on. The lesson [[a8-bfs|BFS]] explains it from the start. Here nobody gives us the graph. We create the neighbours of a row when we need them.

The picture shows all rows that can be reached from `AB..BA`. Every turn can be undone by moving the same pair back, so the lines have no direction.

```mermaid title="All 10 rows that can be reached from AB..BA"
flowchart TD
    S["AB..BA (start)"] --- P["..ABBA"]
    S --- Q["ABBA.."]
    P --- R["BBA..A"]
    P --- T["BAAB.."]
    Q --- U["..BAAB"]
    Q --- V["A..ABB (sorted)"]
    R --- W["B..BAA"]
    T --- W
    T --- X["BA..AB"]
    U --- X
    U --- Y["AAB..B (sorted)"]
    V --- Y
```

Notice that there are only 10 rows, although n = 3 has 30 different rows. I let a program sort all 30 into groups. There are three groups with 10 rows each. Two groups contain sorted rows. The third one has none, and `ABAB..` is in it. That is why Example 2 has the answer -1.

#### Algorithm

1. Put the start into a queue. Store for each row from which row it was reached first.
2. Take the next row from the queue. If it is sorted, walk back to the start and print the way.
3. Otherwise make every possible turn. Put each row that is new into the queue.
4. If the queue becomes empty, print `-1`.

#### Why it is correct

- **Only legal turns:** the loop skips a pair if one of its boxes is empty.
- **It finds a solution if there is one:** every row that can be reached is put into the queue at some time. If none of them is sorted, no list of turns can work, so `-1` is right.
- **It ends:** there are finitely many rows, and each one enters the queue at most once.
- The queue holds rows in the order of their distance. So the first sorted row has the smallest number of turns.

#### Dry run

Example 1, `AB..BA`.

| Row from the queue | New rows | Turns from the start |
|---|---|---|
| `AB..BA` | `..ABBA`, `ABBA..` | 0 |
| `..ABBA` | `BBA..A`, `BAAB..` | 1 |
| `ABBA..` | `..BAAB`, `A..ABB` | 1 |
| `BBA..A` | `B..BAA` | 2 |
| `BAAB..` | `BA..AB` | 2 |
| `..BAAB` | `AAB..B` | 2 |
| `A..ABB` | sorted: stop | 2 |

The way back is `A..ABB`, `ABBA..`, start. So the output is 2 turns.

For the longer start `BABAABB..A` that I use below, the search finds 4 turns: `..BAABBBAA`, `AAB..BBBAA`, `A..ABBBBAA`, `AAAABBBB..`. It takes 125 rows from the queue.

#### Java code

```java title="Approach 1: search all rows (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        in.readLine();                                      // n is half the length of the next line
        String start = in.readLine().trim();
        List<String> turns = search(start);
        if (turns == null) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder().append(turns.size()).append('\n');
        for (String row : turns) out.append(row).append('\n');
        System.out.print(out);
    }

    /** The rows after each turn on a shortest way to a sorted row, or null if there is no way. */
    static List<String> search(String start) {
        Map<String, String> before = new HashMap<>();       // row -> the row one turn earlier
        ArrayDeque<String> queue = new ArrayDeque<>();
        before.put(start, "");
        queue.add(start);
        while (!queue.isEmpty()) {
            String row = queue.remove();
            if (sorted(row)) return wayTo(row, start, before);
            int gap = row.indexOf('.');
            for (int i = 0; i + 1 < row.length(); i++) {
                if (row.charAt(i) == '.' || row.charAt(i + 1) == '.') continue;
                String next = move(row, i, gap);
                if (before.putIfAbsent(next, row) == null) queue.add(next);
            }
        }
        return null;
    }

    static boolean sorted(String row) {
        return row.indexOf('B') < 0 || row.lastIndexOf('A') < row.indexOf('B');
    }

    /** Moves the letters of the boxes from and from + 1 into the empty boxes gap and gap + 1. */
    static String move(String row, int from, int gap) {
        char[] box = row.toCharArray();
        box[gap] = box[from];
        box[gap + 1] = box[from + 1];
        box[from] = '.';
        box[from + 1] = '.';
        return new String(box);
    }

    static List<String> wayTo(String row, String start, Map<String, String> before) {
        List<String> turns = new ArrayList<>();
        while (!row.equals(start)) {
            turns.add(row);
            row = before.get(row);
        }
        Collections.reverse(turns);
        return turns;
    }
}
```

#### Time complexity

**O(R · n²)**, where R is the number of rows that can be reached. Each row has fewer than 2n turns, and each turn builds and stores a text with 2n letters.

R can be nearly everything there is. The gap has 2n − 1 places, and the letters can be arranged in C(2n − 2, n − 1) ways (the number of ways to choose the boxes for the A):

| n | 4 | 5 | 6 | 8 | 10 | 100 |
|---|---|---|---|---|---|---|
| Rows | 140 | 630 | 2,772 | 51,480 | 923,780 | about 4.5 · 10^60 |

One run with n = 10 took about 3 seconds on my laptop.

#### Space complexity

**O(R · n)** for the stored rows.

#### The bridge to the next approach

> "The search is fine for 8 boxes and hopeless for 200. But I can make a long row shorter: if the first box holds an A and the last box holds a B, these two are finished. What remains between them is the same puzzle with n smaller by 1. So can I fill the two outer boxes with a few turns?"

### Approach 2: Finish both ends, search the core

#### What I say out loud

> "I bring an A into the first box and a B into the last one. Each of them costs at most three turns. Then I ignore these two boxes and go on with the row between them. When 8 boxes are left, I use the search. A program has shown that every row with 8 boxes can be solved, with at most 5 turns."

#### Intuition

**Bringing an A into box p.** Two turns are enough in the normal case. The first turn brings the gap to p. The second one fills it.

```text
box          p                                box          p
             B  A  B  A  A  B  .  .
1. boxes p, p+1 go into the gap               the gap is now at p
             .  .  B  A  A  B  B  A
2. the first A and its right neighbour        box p is finished
             A  A  B  .  .  B  B  A
```

Notice that I don't care about the second letter of the pair, or about the mess on the right.

**The cut-off box.** There is one bad case. The gap can stand directly behind box p. Then the letter in p has no neighbour, and it can't move. A turn that fills the gap repairs this:

```text
box          p
             B  .  .  A  A  B  B  A           B is cut off
0. boxes p+3, p+4 go into the gap
             B  A  A  .  .  B  B  A           B has a neighbour
```

The right end works in the same way, seen in a mirror: I need the last B with its *left* neighbour.

#### Algorithm

`putA(p)`, if box p does not hold an A:

1. If the gap is at p + 1 and p + 2, move the letters of p + 3 and p + 4 into it.
2. If the gap is not at p, move the letters of p and p + 1 into it.
3. Find the first A to the right of the gap. Move it and its right neighbour to p.

`putB(p)` is the mirror image. The whole program:

1. While more than 8 boxes are left: `putA(left)`, `putB(right)`, and make the range smaller by one box on each side.
2. Search the remaining boxes as in Approach 1. Add the finished boxes at both ends when printing.

#### Why it is correct

**The steps can always be made.** While more than 8 boxes are left, the range has at least 10 boxes, with at least 4 A and 4 B.

- *Step 1 exists:* the boxes p + 3 and p + 4 are inside the range, and they have letters, because the gap is at p + 1 and p + 2.
- *Step 2 exists:* after step 1, box p + 1 has a letter.
- *Step 3 exists:* the gap is at p. All A of the range are to its right, and there are at least 4. So the first one is not in the last box, and it has a right neighbour.
- For `putB` after `putA`, the finished A at the left end must not move. The search for a B goes from right to left. There are at least 4 B, so the last one is far enough from the left end. The mirror image of step 1 needs 5 boxes, which are there too.

**The rest is the same puzzle.** After both steps, the outer boxes hold an A and a B, and the gap is between them. The inner range has one A and one B less. If the inner range gets sorted, the whole row is sorted: A in front, B at the end.

**The search always succeeds for 8 boxes.** I checked all 140 rows with n = 4: each one can be solved, and the hardest ones need 5 turns. This is a complete check of finitely many cases.

**The number of turns.** Each level costs at most 3 + 3 turns, and there are n − 4 levels. So there are at most 6(n − 4) + 5 turns. For n = 100 that is 581.

#### Dry run

`n = 5`, start `BABAABB..A`. There are 10 boxes, so there is one level.

| Step | Turn | Row afterwards | Why |
|---|---|---|---|
| `putA(1)` | boxes 1, 2 into the gap | `..BAABBBAA` | box 1 holds a B; bring the gap there |
| | boxes 4, 5 to 1, 2 | `AAB..BBBAA` | the first A was in box 4 |
| `putB(10)` | boxes 9, 10 into the gap | `AABAABBB..` | box 10 holds an A; bring the gap there |
| | boxes 7, 8 to 9, 10 | `AABAAB..BB` | the last B was in box 8 |
| Search in boxes 2 to 9 | 3 turns | `A..AABABBB`, `AAA..BABBB`, `AAAABB..BB` | shortest way for the core |

That is 7 turns. The boxes 1 and 10 didn't change after they were finished.

#### Java code

```java title="Approach 2: finish both ends, search the core"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        in.readLine();                                      // n is half the length of the next line
        String start = in.readLine().trim();
        List<String> turns = peel(start);
        if (turns == null) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder().append(turns.size()).append('\n');
        for (String row : turns) out.append(row).append('\n');
        System.out.print(out);
    }

    /** Puts an A on the left end and a B on the right end, until 8 boxes are left. They are solved by the search. */
    static List<String> peel(String start) {
        char[] box = start.toCharArray();
        List<String> turns = new ArrayList<>();
        int left = 0, right = box.length - 1;
        while (right - left + 1 > 8) {
            putA(box, left++, turns);
            putB(box, right--, turns);
        }
        List<String> core = search(new String(box, left, right - left + 1));
        if (core == null) return null;                      // happens only for n = 2 and n = 3
        String front = new String(box, 0, left), back = new String(box, right + 1, left);
        for (String row : core) turns.add(front + row + back);
        return turns;
    }

    /** Puts an A into box p. The boxes before p are not touched. */
    static void putA(char[] box, int p, List<String> turns) {
        if (box[p] == 'A') return;
        if (gapOf(box) == p + 1) turn(box, p + 3, turns);   // box p is cut off: give it a neighbour
        if (gapOf(box) != p) turn(box, p, turns);           // now the gap is at p
        int a = p + 2;
        while (box[a] != 'A') a++;
        turn(box, a, turns);                                // the first A comes with its right neighbour
    }

    /** Puts a B into box p. The boxes after p are not touched. */
    static void putB(char[] box, int p, List<String> turns) {
        if (box[p] == 'B') return;
        if (gapOf(box) == p - 2) turn(box, p - 4, turns);   // box p is cut off: give it a neighbour
        if (gapOf(box) != p - 1) turn(box, p - 1, turns);   // now the gap is at p - 1 and p
        int b = p - 2;
        while (box[b] != 'B') b--;
        turn(box, b - 1, turns);                            // the last B comes with its left neighbour
    }

    /** One turn: the letters of the boxes from and from + 1 go into the gap. */
    static void turn(char[] box, int from, List<String> turns) {
        String next = move(new String(box), from, gapOf(box));
        next.getChars(0, box.length, box, 0);
        turns.add(next);
    }

    static int gapOf(char[] box) {
        int i = 0;
        while (box[i] != '.') i++;
        return i;
    }

    /** The rows after each turn on a shortest way to a sorted row, or null if there is no way. */
    static List<String> search(String start) {
        Map<String, String> before = new HashMap<>();       // row -> the row one turn earlier
        ArrayDeque<String> queue = new ArrayDeque<>();
        before.put(start, "");
        queue.add(start);
        while (!queue.isEmpty()) {
            String row = queue.remove();
            if (sorted(row)) return wayTo(row, start, before);
            int gap = row.indexOf('.');
            for (int i = 0; i + 1 < row.length(); i++) {
                if (row.charAt(i) == '.' || row.charAt(i + 1) == '.') continue;
                String next = move(row, i, gap);
                if (before.putIfAbsent(next, row) == null) queue.add(next);
            }
        }
        return null;
    }

    static boolean sorted(String row) {
        return row.indexOf('B') < 0 || row.lastIndexOf('A') < row.indexOf('B');
    }

    /** Moves the letters of the boxes from and from + 1 into the empty boxes gap and gap + 1. */
    static String move(String row, int from, int gap) {
        char[] box = row.toCharArray();
        box[gap] = box[from];
        box[gap + 1] = box[from + 1];
        box[from] = '.';
        box[from + 1] = '.';
        return new String(box);
    }

    static List<String> wayTo(String row, String start, Map<String, String> before) {
        List<String> turns = new ArrayList<>();
        while (!row.equals(start)) {
            turns.add(row);
            row = before.get(row);
        }
        Collections.reverse(turns);
        return turns;
    }
}
```

In the code, the boxes are counted from 0. If n is 4 or less, the loop doesn't run, and the search gets the whole row. Only there can the answer be `-1`.

#### Time complexity

**O(n²)**. There are O(n) turns, and each one builds a text with 2n letters. Finding the gap and the next A costs O(n) as well. The search at the end sees at most 140 rows of 8 boxes, whatever n is.

The output itself has up to O(n) rows with 2n letters. So O(n²) is the size of what we print.

#### Space complexity

**O(n²)** for the list of rows that will be printed. Besides this list, O(n) is enough.

#### The bridge to the next approach

> "This is correct, and 581 is below 1000. But half of the turns bring B to the right end. Are they needed? If all A stand in the first n − 1 boxes, then all B are behind them automatically. So I'd like to use only `putA`. What stops me is one bad case: the last A stands in the last box and has no right neighbour. One B in the last box would prevent that forever."

### Approach 3: One B at the end, then all A from the left (recommended)

#### What I say out loud

> "First I put a B into the last box. Then I fill the boxes from the left with A, one after another, with the same routine as before. When all A are in place, only B are left behind them. That's at most three turns for the B and three for each A, so at most 3n turns."

#### Intuition

The B in the last box is a guard. As long as it stays there, no A can be in the last box. So every A has a right neighbour, and the routine never gets stuck.

```text
only putA, start BBBAA..A       with a B at the end first

..BAABBA                        ..ABAABB
AAB..BBA                        AB..AABB
AABBB..A                        ...
AA..BBBA    stuck: box 3 is     AA..BBAB    the last A has a right
       ^    free, but this A          ^^    neighbour: move this AB
            has no neighbour
            on its right
```

Notice the left side: the gap is in the right place, and the last A can't come. On the right side, it can come even when only the guard is left as its neighbour.

Here is the routine for one box as a flow:

```mermaid title="putA(p): at most three turns"
flowchart TD
    A{"box p holds an A?"} -->|"yes"| D["nothing to do"]
    A -->|"no"| B{"gap directly behind p?"}
    B -->|"yes: p is cut off"| C["move p+3, p+4 into the gap"]
    B -->|"no"| E{"gap at p?"}
    C --> F["move p, p+1 into the gap"]
    E -->|"no"| F
    E -->|"yes"| G["move the first A and its right neighbour to p"]
    F --> G
```

Notice that every way through the picture has at most three turns, and exactly one of them finishes the box.

#### Algorithm

1. If n ≤ 3 or the row is sorted, use the search of Approach 1. It stops at once for a sorted row, and it finds out whether a tiny row can be solved.
2. Otherwise call `putB` for the last box.
3. Call `putA` for the boxes 1, 2, …, n − 1.

#### Why it is correct

Let n ≥ 4. I count the boxes from 1 here, so the last one is 2n.

**The B at the end can be placed.** There are n − 1 ≥ 3 B.

- If box 2n is cut off, the gap is at 2n − 2 and 2n − 1. The boxes 2n − 4 and 2n − 3 exist, because 2n ≥ 8, and they have letters.
- When the gap is at the end, the last B is at least at place 3 of the row. So it has a left neighbour.

**Invariant:** before `putA(p)`, the boxes 1 to p − 1 hold A, and the last box holds a B.

**Each `putA(p)` with p ≤ n − 1 works and keeps the invariant:**

- *Box p is cut off:* the boxes p + 3 and p + 4 are used. We have p + 4 ≤ n + 3 ≤ 2n − 1, as n ≥ 4. So they lie before the last box, and the guard stays.
- *Bringing the gap to p:* only p and p + 1 are moved, and the pair goes into the gap, which lies before the last box.
- *Fetching the first A:* at most p − 1 A are in place, so at least one is still to the right of the gap. It isn't in the last box, because the guard is there. So it has a right neighbour. If this neighbour is the guard itself, then no other A can follow, so this is the very last A. Then the guard may leave, because the work is done.

After `putA(n − 1)`, all n − 1 A are in the first n − 1 boxes. Every B is behind them. The row is sorted.

**The number of turns:** at most 3 for the B and at most 3 for each of the n − 1 A. Together at most **3n**. For n = 100 that is 300, far below 1000 and also below the 10n of the statement.

**When is the answer -1?** Never for n ≥ 4, because the method above always succeeds. For n ≤ 3, the search looks at every row that can be reached. All starts with n = 1, 3 of the 6 starts with n = 2, and 20 of the 30 starts with n = 3 can be solved.

**The 30-second version to say to the interviewer:**

> "I fill the boxes from the left with A. For one box, I move its pair away, so that the gap is there, and then I bring the next A with its right neighbour. If the box is cut off by the gap, one more turn helps. So it's three turns per box at the most. The only danger is an A in the last box, because it has no right neighbour. So I put a B there first. All of this needs at least 8 boxes. For fewer boxes, I search all rows, and only there can the answer be -1. In total at most 3n turns."

#### Dry run

The same start, `BABAABB..A` with n = 5. Now both special cases come up.

| Step | Turn | Row afterwards | Why |
|---|---|---|---|
| `putB(10)` | boxes 6, 7 into the gap | `BABAA..BBA` | the A in box 10 is cut off |
| | boxes 9, 10 into the gap | `BABAABAB..` | bring the gap to the end |
| | boxes 7, 8 to 9, 10 | `BABAAB..AB` | the last B was in box 8: the guard is in place |
| `putA(1)` | boxes 1, 2 into the gap | `..BAABBAAB` | bring the gap to box 1 |
| | boxes 4, 5 to 1, 2 | `AAB..BBAAB` | the first A was in box 4 |
| `putA(2)` | none | `AAB..BBAAB` | box 2 got an A by luck |
| `putA(3)` | boxes 6, 7 into the gap | `AABBB..AAB` | the B in box 3 was cut off |
| | boxes 3, 4 into the gap | `AA..BBBAAB` | bring the gap to box 3 |
| | boxes 8, 9 to 3, 4 | `AAAABBB..B` | the first A was in box 8 |
| `putA(4)` | none | `AAAABBB..B` | box 4 got an A by luck |

8 turns. Approach 2 needed 7 here, and the shortest list has 4. All three are valid.

#### Java code

```java title="Approach 3: one B at the end, then all A from the left (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        String start = in.readLine().trim();
        List<String> turns = n <= 3 || sorted(start) ? search(start) : build(start, n);
        if (turns == null) {
            System.out.println(-1);
            return;
        }
        StringBuilder out = new StringBuilder().append(turns.size()).append('\n');
        for (String row : turns) out.append(row).append('\n');
        System.out.print(out);
    }

    /** For n >= 4: at most 3n turns. */
    static List<String> build(String start, int n) {
        char[] box = start.toCharArray();
        List<String> turns = new ArrayList<>();
        putB(box, 2 * n - 1, turns);                        // so no A is in the last box from now on
        for (int p = 0; p < n - 1; p++) putA(box, p, turns);
        return turns;
    }

    /** Puts an A into box p. The boxes before p are not touched. */
    static void putA(char[] box, int p, List<String> turns) {
        if (box[p] == 'A') return;
        if (gapOf(box) == p + 1) turn(box, p + 3, turns);   // box p is cut off: give it a neighbour
        if (gapOf(box) != p) turn(box, p, turns);           // now the gap is at p
        int a = p + 2;
        while (box[a] != 'A') a++;
        turn(box, a, turns);                                // the first A comes with its right neighbour
    }

    /** Puts a B into box p. The boxes after p are not touched. */
    static void putB(char[] box, int p, List<String> turns) {
        if (box[p] == 'B') return;
        if (gapOf(box) == p - 2) turn(box, p - 4, turns);   // box p is cut off: give it a neighbour
        if (gapOf(box) != p - 1) turn(box, p - 1, turns);   // now the gap is at p - 1 and p
        int b = p - 2;
        while (box[b] != 'B') b--;
        turn(box, b - 1, turns);                            // the last B comes with its left neighbour
    }

    /** One turn: the letters of the boxes from and from + 1 go into the gap. */
    static void turn(char[] box, int from, List<String> turns) {
        String next = move(new String(box), from, gapOf(box));
        next.getChars(0, box.length, box, 0);
        turns.add(next);
    }

    static int gapOf(char[] box) {
        int i = 0;
        while (box[i] != '.') i++;
        return i;
    }

    static boolean sorted(String row) {
        return row.indexOf('B') < 0 || row.lastIndexOf('A') < row.indexOf('B');
    }

    /** The rows after each turn on a shortest way to a sorted row, or null if there is no way. */
    static List<String> search(String start) {
        Map<String, String> before = new HashMap<>();       // row -> the row one turn earlier
        ArrayDeque<String> queue = new ArrayDeque<>();
        before.put(start, "");
        queue.add(start);
        while (!queue.isEmpty()) {
            String row = queue.remove();
            if (sorted(row)) return wayTo(row, start, before);
            int gap = row.indexOf('.');
            for (int i = 0; i + 1 < row.length(); i++) {
                if (row.charAt(i) == '.' || row.charAt(i + 1) == '.') continue;
                String next = move(row, i, gap);
                if (before.putIfAbsent(next, row) == null) queue.add(next);
            }
        }
        return null;
    }

    /** Moves the letters of the boxes from and from + 1 into the empty boxes gap and gap + 1. */
    static String move(String row, int from, int gap) {
        char[] box = row.toCharArray();
        box[gap] = box[from];
        box[gap + 1] = box[from + 1];
        box[from] = '.';
        box[from + 1] = '.';
        return new String(box);
    }

    static List<String> wayTo(String row, String start, Map<String, String> before) {
        List<String> turns = new ArrayList<>();
        while (!row.equals(start)) {
            turns.add(row);
            row = before.get(row);
        }
        Collections.reverse(turns);
        return turns;
    }
}
```

The input has two short lines, so `BufferedReader` is enough. The output can have 300 rows with 200 letters, about 60 KB. It is collected in one `StringBuilder` and printed once.

#### Time complexity

**O(n²)**: at most 3n turns with O(n) work each. For n = 100 that is about 300 · 200 = 60,000 letters to copy, a few times over. The search for n ≤ 3 sees at most 10 rows.

#### Space complexity

**O(n²)** for the rows that will be printed, and O(n) besides them. If each row were printed at once, O(n) would do. But the number of turns must be printed first.

## 5. Comparison table

n is half the number of boxes, R is the number of rows that can be reached. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search all rows | O(R · n²), less if a solution is near | O(R · n²), R grows exponentially | O(R · n) |
| 2. Finish both ends, search the core | O(n²) | O(n²) | O(n²) for the stored rows |
| 3. One B at the end, then all A | O(n²) | O(n²) | O(n²) for the stored rows |

The number of turns, from running every start with n = 8 and from the proofs:

| | Approach 1 | Approach 2 | Approach 3 |
|---|---|---|---|
| Average, n = 8 | 5.0 | 11.6 | 10.3 |
| Largest, n = 8 | 8 | 21 | 23 |
| Proven bound, n = 100 | not computed | 581 | 300 |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search all rows | Fewest turns, finds every -1 | Ends at about n = 10 | For tiny rows, and to test the others |
| 2. Finish both ends, search the core | Easy to explain: the puzzle gets smaller | Needs the check of all rows with 8 boxes; weaker bound | If you find it first: it is a complete solution |
| 3. One B at the end, then all A | One routine, short proof, at most 3n turns | You must see the trick with the guard | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say first that the number of turns is generous, so you look for a routine and not for the shortest list. Then develop `putA` on an example, find the two bad cases, and repair them.

**Is it optimal?** In time, nearly: a list of T turns takes O(T · n) letters to print, so the output dominates. In the number of turns it is not optimal. The task doesn't ask for that, and I don't know a fast method for the shortest list.

**When another one is better in practice:** if the row is tiny and every turn is expensive, take the search.

**Where to stop:** as soon as the bound is below 1000 and proved. Don't try to save turns in an interview. Each special case that you add is a new place for a mistake.

## 7. Interview script: code it and test it

### What I say while coding

> "I write one method that makes a turn and stores the new row. All other methods use it. So the output can't get out of step with the boxes."

> "`putA` has three lines, one for each possible turn: help a cut-off box, bring the gap, fetch the A. After each turn I look for the gap again, instead of keeping its place in a variable. That costs a little time, but I can't forget to update it."

> "The search for the next A starts at p + 2, because the gap takes p and p + 1."

> "`putB` is the mirror image. I write it separately and check every plus and minus sign."

> "For n ≤ 3, there aren't enough boxes for the routine. There I use the search, which also tells me when the answer is -1."

### Testing out loud

**A normal case:** `BABAABB..A` is the dry run above. 8 turns, and the last row is `AAAABBB..B`. Correct.

**n = 1, `..`:** the row has no B, so it counts as sorted. The search returns an empty list at once. It prints `0`. Correct.

**n = 2, `A..B` and `B..A`:** the first one is sorted: `0`. In the second one, each letter stands alone, so there is no pair to move. The queue is empty after the start: `-1`. Correct.

**n = 3, `AB..BA` and `ABAB..`:** the search finds `ABBA..` and `A..ABB` for the first one. For the second one, it sees 10 rows, none of them is sorted, and it prints `-1`. Both match the CSES examples.

**Sorted at the start, `AAABBB..`:** the test before the routine sends it to the search, which returns no turns. It prints `0`. Without this test, the program would still be right, but it would make needless turns.

**The last box is cut off, `BBBAA..A`:** this one uses all special cases. The B takes three turns: `BBB..AAA`, `BBBAAA..`, `B..AAABB`. Now box 1 is cut off. Three turns follow for each A: `BAA..ABB`, `..ABAABB`, `AB..AABB`, then `ABAA..BB`, `A..ABABB`, `AAB..ABB`, then `AABAB..B`, `AA..BBAB`, `AAABBB..`. That is 12 turns, exactly 3n. So the bound can't be made smaller for this method and n = 4.

**The first box is cut off, `B..AABBA`:** the last box holds an A. Its pair `BA` fills the gap: `BBAAAB..`. Then the B comes back with its left neighbour: `BBAA..AB`. Now box 1 has a neighbour, and the rest is `..AABBAB`, `AA..BBAB`, `AAABBB..`. 5 turns. In the last one, the guard moved together with the last A, as the proof allows.

**n = 100 with a bad start:** `B..` followed by 99 A and 98 B. The last box is fine already. Every A needs three turns, because the box to be filled is cut off each time. That is 297 turns, below the bound of 300.

**Official tests:** the site stores 12 of the 24 CSES tests for this problem, with n up to 4. All approaches give valid answers for them. As these are small, I tested all 140 to 51,480 starts for each n from 4 to 8, and thousands of random and extreme starts with n up to 100. Each time, a separate program played the turns and checked them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify and play by hand | 5 min | Pairs keep their order, any list is fine |
| Search for small rows | 5 min | Rows as a graph, why it explodes |
| The routine for one box | 9 min | Two turns, then the cut-off box |
| The last box | 5 min | Find the stuck case, add the guard |
| Proof and bound | 5 min | Neighbour exists, 3n turns, why n ≥ 4 |
| Code | 9 min | Turn, `putA`, `putB`, search |
| Test | 5 min | -1, cut-off boxes, sorted start |
| Reserve | 2 min | |

**Where the time should go:** into finding the positions where the routine gets stuck. The normal case takes a minute.

**If you get stuck:**

1. Give yourself a smaller goal: one box, not the whole row.
2. Ask what you may destroy. Everything to the right of the finished boxes is free.
3. If the edges cause trouble, use the search as a safety net: finish boxes while there is a lot of space, and search the small rest. That is Approach 2.
4. If the code for -1 worries you, print the results of the search for n = 2, 3 and 4. You will see that from n = 4 on, everything can be solved.

## 9. Interviewer challenges

### About the proof

#### How do you know that there is always an A that you can fetch?

**What they are testing:** whether you noticed the edge of the row.

**How to reason:** say which A you take, and name its right neighbour.

**What I say:** "When I fill box p, the gap is at p and p + 1. Fewer than n − 1 A are finished, so there is one to the right of the gap. The last box holds a B, so this A isn't in the last box. So there is a box to its right, and it isn't empty, because the gap is somewhere else. That's the pair I move."

**Nuance:** I must take the *first* A, not any A. If I take the pair `AB` at the very end too early, I lose the guard. With "take the last A" instead, the start `B..AABBA` ended in `A..ABBBA`, which is not sorted.

#### Why does the routine need n ≥ 4? And is -1 really never right from there on?

**What they are testing:** whether the special case for small n is understood or only copied.

**How to reason:** look for the step that uses the most boxes.

**What I say:** "The step for a cut-off box uses p + 3 and p + 4. They must lie before the last box, so p + 4 ≤ 2n − 1. The largest p is n − 1, which gives n ≥ 4. For all these n, the routine is a proof that a solution exists, because it constructs one. So -1 can only appear for n ≤ 3, and there I look at every row that can be reached."

**Nuance:** some rows with n = 3 can't be solved at all, such as `ABAB..`. So a routine for n = 3 can't exist, however clever it is.

#### Can you prove a better bound than 3n?

**What they are testing:** whether you can judge which improvement is worth the time.

**How to reason:** find the input that uses all turns, and ask if it can happen at every box.

**What I say:** "For this routine, not much. `B..` with 99 A and 98 B needs 297 turns for n = 100, and for n = 4 one start needs all 12. A different routine could do better. For n up to 8, the search shows that 8 turns are always enough. But the limit is 1000, so I would stop here."

**Nuance:** the numbers from the search are facts only for those n. They suggest that about n turns could be enough, but I have no proof.

## 10. Follow-up questions the interviewer might ask

**"What if I want the fewest turns?"**
For small n, the breadth-first search gives them: O(R · n²) time and O(R · n) space. Searching from the start and from all sorted rows at the same time reaches a bit further. I don't know a fast method for n = 100.

**"What if all B should come first?"**
Swap the names of the letters, solve the puzzle, and swap them back in the output. O(n²) time and space.

**"What if the numbers of A and B are different?"**
Let there be a letters A and b letters B. The same routine works whenever b ≥ 3: put a B at the end, then place the a letters A. That is at most 3(a + 1) turns, O((a + b)²) time and space. I ran it for all rows with a ≤ 6 and 3 ≤ b ≤ 6. If b < 3 but a ≥ 3, mirror the row and swap the letters. If both are below 3, the search is small enough.

**"What if there is one empty box and I move one letter at a time?"**
That is easier, because no letter can be cut off. For box p, move its letter into the empty box, then move an A to p. At most 2 turns for each A, O(n²) time and space with all rows printed.

**"Print only the box numbers of each move, not the whole row."**
Then the output has O(n) numbers. Finding the next A can be done with a pointer or a sorted set of places, which gives O(n log n) time and O(n) space. For n = 100 it makes no difference.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the shortest list.** The limit of 1000 turns is a hint that you don't need it.
- **Only sorting pairs.** If you always move the boxes 1–2, 3–4, 5–6, … as fixed blocks, a block `BA` stays `BA` for ever. You must cut the row at different places.
- **Forgetting the last box.** Without the B at the end, `BBBAA..A` stops with an `ArrayIndexOutOfBoundsException` (verified). For other starts, such as `BAABBAB..A`, the program happens to be right, so a few tests may not show the error.
- **Printing -1 when the routine fails.** From n = 4 on, there is always a solution. A failure there is a bug and not an answer.

### Implementation mistakes

> [!MISTAKE] Not checking for a cut-off box
> Without the first line of `putA`, the start `B..AABAB` gives `..BAABAB` as its first turn (verified). The letter B has moved alone, together with an empty box. The last row is still sorted, so you only notice it if you check every turn.

- **The same mistake at the right end.** Without the first line of `putB`, `BBBAA..A` stops with an `ArrayIndexOutOfBoundsException` (verified).
- **No special case for n ≤ 3.** `ABAB..` and `B..A` then stop with an exception instead of printing `-1` (verified).
- **Taking the last A instead of the first one.** `B..AABBA` ends in `A..ABBBA` (verified), because the guard was moved too early.
- **Turning the pair around.** If the two letters are stored in the wrong order, `BABABA..` ends in `BABA..BA` (verified). It is also an illegal turn.
- **Printing the start as the first row.** The number of rows must be equal to the number of turns.

## 12. Pattern recognition

**The pattern:** a construction. Find a small routine that finishes one place without touching the finished ones. Prove that it can always be made, multiply its cost by the number of places, and handle the tiny cases by a search.

**Signals in the problem statement:**

- "Any solution" is accepted, and the limit for the number of moves is generous.
- The limit is a small multiple of n, here 10n. That suggests a fixed number of moves per element.
- The number of positions is far too large for a search.
- Small cases behave differently, and `-1` is possible.

**Related problems in this list:**

- [[cses-reversal-sorting|Reversal Sorting]]: also "sort with one kind of move, and print the moves", with one move per place.
- [[cses-swap-game|Swap Game]]: a puzzle that is small enough for the search over all positions.
- [[nc-open-the-lock|Open the Lock]]: breadth-first search on positions that are created while searching.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: print all moves, and prove how many there are.
- [[cses-raab-game-i|Raab Game I]]: another construction in which any valid answer counts, and in which some inputs are impossible.

**Takeaway:** when any solution is allowed, make one place right at a time. Then look for the positions in which the routine gets stuck, because the problem is hidden there.

## 13. 60-second revision card

**Key insight:** one box can be filled with an A in at most three turns, without touching the finished boxes. A B in the last box makes sure that every A has a right neighbour.

**Invariant:** before box p is filled, the boxes before p hold A, and the last box holds a B.

**Complexity:** at most 3n turns, O(n²) time and space for the printed rows. Search only for n ≤ 3.

**Code skeleton:**

```java title="Letter Pair Move Game: a guard at the end, then A by A"
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Scanner;

public class Main {
    static char[] box;
    static StringBuilder out;
    static int count;

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // two short lines, so Scanner is fast enough
        int n = in.nextInt();
        String start = in.next();
        if (n <= 3 || sorted(start)) {
            System.out.print(search(start));
            return;
        }
        box = start.toCharArray();
        out = new StringBuilder();
        count = 0;
        build(n);
        System.out.print(count + "\n" + out);
    }

    static void build(int n) {
        int p = 2 * n - 1;                                  // first a B for the last box
        if (box[p] != 'B') {
            if (gap() == p - 2) turn(p - 4);
            if (gap() != p - 1) turn(p - 1);
            int b = p - 2;
            while (box[b] != 'B') b--;
            turn(b - 1);
        }
        for (p = 0; p < n - 1; p++) {                       // then an A for each box from the left
            if (box[p] == 'A') continue;
            if (gap() == p + 1) turn(p + 3);
            if (gap() != p) turn(p);
            int a = p + 2;
            while (box[a] != 'A') a++;
            turn(a);
        }
    }

    static int gap() {
        return new String(box).indexOf('.');
    }

    static void turn(int from) {
        box = move(new String(box), from).toCharArray();
        out.append(box).append('\n');
        count++;
    }

    static String move(String row, int from) {
        String pair = row.substring(from, from + 2);
        return (row.substring(0, from) + "##" + row.substring(from + 2)).replace("..", pair).replace("##", "..");
    }

    static boolean sorted(String row) {
        return row.indexOf('B') < 0 || row.lastIndexOf('A') < row.indexOf('B');
    }

    /** Breadth-first search for n <= 3: the finished output text. */
    static String search(String start) {
        Map<String, String> way = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        way.put(start, "");
        queue.add(start);
        while (!queue.isEmpty()) {
            String row = queue.remove(), turns = way.get(row);
            if (sorted(row)) return turns.length() / (row.length() + 1) + "\n" + turns;
            for (int i = 0; i + 1 < row.length(); i++) {
                if (row.charAt(i) == '.' || row.charAt(i + 1) == '.') continue;
                String next = move(row, i);
                if (way.putIfAbsent(next, turns + next + "\n") == null) queue.add(next);
            }
        }
        return "-1\n";
    }
}
```

**Main traps:**

- A box directly before the gap is cut off: first move another pair into the gap.
- Take the first A after the gap, with its right neighbour.
- n ≤ 3 needs the search, and only there is -1 possible.
- Print the row after each turn, and not the start.

**What to say in one breath:** "Any list with up to 1000 turns is fine, so I fill the boxes from the left with A. Bring the gap to the box, then bring the next A with its right neighbour. A cut-off box costs one more turn. A B in the last box, placed first, guarantees the right neighbour. That's at most 3n turns for n ≥ 4, and for smaller n I search all rows."
