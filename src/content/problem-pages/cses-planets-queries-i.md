---
problemId: cses-planets-queries-i
title: Planets Queries I
source: cses
sourceUrl: https://cses.fi/problemset/task/1750
difficulty: medium
patterns: [graphs, functional-graph, binary-lifting, cycle-detection, offline-queries]
relatedLessons: [a8-graph-representation, a4-cycle-detection, a13-powers-of-two, a12-sparse-tables, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n planets with the numbers 1 to n. Each planet has one teleporter, and it always leads to the same planet. A teleporter may also lead back to the planet it stands on. You get q questions. Each question gives a start planet x and a number k. You use a teleporter k times in a row, always the one on the planet where you are. On which planet do you end?

**Example 1** (the CSES example)

- Input: `4 3`, then the teleporters of 1, 2, 3, 4: `2 1 1 4`, then the questions `1 2`, `3 4`, `4 1`
- Output: `1`, `2`, `4`
- Why: from 1 you go to 2 and back to 1. From 3 you go to 1, 2, 1, 2. The teleporter of 4 leads to 4.

**Example 2** (an extra example)

- Input: `3 3`, then the teleporters `2 3 2`, then the questions `1 0`, `1 1`, `1 1000000000`
- Output: `1`, `2`, `3`
- Why: with 0 teleporters you stay where you are. After the first step you go back and forth between 2 and 3: on 2 after an odd number of steps, on 3 after an even number.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- The teleporter t_i of planet i satisfies 1 ≤ t_i ≤ n, and t_i = i is possible.
- 1 ≤ x ≤ n and 0 ≤ k ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The number k can be a billion, and that is what this problem is about.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw the ten planets with the teleporters `2 3 4 5 3 4 6 8 8 9`. Use one arrow for each teleporter. What does the picture look like?
3. Answer the questions `1 4`, `7 10` and `10 1` with your finger. Then try `7 1000000000`. How did you do it?
4. Write the direct solution. Work out how many steps it needs for the largest input.
5. Write a program that is fast enough, and test it with one big circle of 200,000 planets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know, for every planet, where you are after 4 steps. How can you find out, for every planet, where you are after 8 steps? How much work is that for one planet?

> [!HINT] Hint 2: the kind of tool you need
> Every number k is a sum of different numbers from the list 1, 2, 4, 8, 16, … A billion needs at most 30 of them. Store the result of 1, 2, 4, 8, … steps for each planet.

> [!HINT] Hint 3: almost the whole plan
> Make a table with 30 rows and one column for each planet. Row 0 is the input. For row j, look into row j − 1 twice: go to the entry of x, and then to the entry of that planet. For a question, go through the 30 binary digits of k. For each digit 1 at place j, replace x by its entry in row j.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 1, 2, 4
- [ ] A question with k = 0 gives the start planet
- [ ] For the ten planets above, `7 1000000000` gives 3
- [ ] I can say why 30 rows are enough, and why 29 are not
- [ ] One circle of 200,000 planets with 200,000 questions and k near 10^9 is fast enough

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each planet has one arrow to another planet or to itself. A question is a walk along k arrows, and I print the last planet. Can such a walk get stuck?

**Interviewer:** What do you think?

**Me:** No. Every planet has an arrow, so I can always go on. There's no "no answer" case. But there are only n planets, and k can be a billion. So a long walk must come back to a planet it has seen. Let me draw an example. The teleporters are `2 3 4 5 3 4 6 8 8 9`.

```mermaid title="The example map: one arrow leaves each planet"
flowchart LR
    N1((1)) --> N2((2)) --> N3((3))
    N7((7)) --> N6((6)) --> N4((4))
    N3 --> N4 --> N5((5)) --> N3
    N10((10)) --> N9((9)) --> N8((8))
    N8 --> N8
```

**Me:** From 7, the walk is 6, 4, 5, 3, 4, 5, 3, … After two steps I am on the circle 3, 4, 5, and I never leave it. For `7 10` I get 3.

**Interviewer:** Is there always a circle?

**Me:** Yes. After n steps I have stood on n + 1 planets, so one of them came twice. From that planet on, the same arrows are used again. The smallest circle is a planet that leads to itself, like 8.

**Interviewer:** Can several arrows lead to the same planet?

**Me:** Nothing forbids it. Planet 4 has two arrows coming in, from 3 and from 6. So going forward is unique, but going backward is not.

**Me:** One more thing: do the teleporters change between the questions?

**Interviewer:** No, they stay as they are.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ k ≤ 10^9 | Walking step by step is impossible: up to 2 · 10^14 steps for all questions. I need about log k steps. k fits into an `int`. |
| k can be 0 | Then the answer is x. No jump may be made. |
| 1 ≤ n, q ≤ 2 · 10^5 | Work of about 30 steps for each planet and each question is fine. Work of n steps for each question is not. |
| 1 ≤ t_i ≤ n, t_i = i possible | Every walk goes on for ever. I need no sign for "nobody" and no special case for a loop. |
| Time limit 1 s, memory limit 512 MB | A table with 30 numbers for each planet takes about 24 MB. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The teleporters never change | I can prepare something once and use it for all questions. |
| Many arrows may lead to one planet | The picture is not only a set of circles. There are also ways that lead into a circle. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are separated by spaces or line ends | I read number by number, so line ends do not matter. |
| All questions can be read before the first answer is printed | Only Approaches 4 and 5 need this. The others answer one question at a time. |

### Edge cases I will keep in mind

- k = 0: the answer is x.
- One planet that leads to itself, with k = 10^9.
- A walk that ends before the circle, and one that ends exactly on its first planet.
- A start planet that is already on the circle.
- The largest k, which needs the last row of the table.

## 4. Think out loud: from first idea to best solution

> "Walking is easy but k is too large. There are two ways out. The first: a long walk goes in a circle, so I can cut full rounds. The second: I don't care about circles at all. I combine two equal walks into one of double length, and reach a billion with 30 doublings. The second one is shorter to write. The first one gives the fastest solution in the end."

First, the shape of the picture. Planets are **nodes** and teleporters are arrows, also called directed **edges**. A graph in which exactly one arrow leaves each node is called a **functional graph** or successor graph. The name comes from mathematics: a function f gives one result f(x) for each x, and here f(x) is the next planet.

The example map has two connected parts:

```text
first part
    circle    3 -> 4 -> 5 -> back to 3
    tail      1 -> 2 -> 3                meets the circle on 3
    tail      7 -> 6 -> 4                meets the circle on 4

second part
    circle    8 -> back to 8             a circle of length 1
    tail      10 -> 9 -> 8
```

Every functional graph looks like this:

- Each connected part has **exactly one circle**. There is at least one, because every walk must repeat a planet. There can't be two, because a planet and the next planet always end in the same circle, and so all planets that are connected by arrows do.
- The other planets form **tails**. A tail is a way that leads into the circle. Tails can join each other, but no arrow leads from the circle back into a tail.

### Approach 1: Walk k steps (too slow)

#### What I say out loud

> "I store the teleporters in an array. For a question I replace x by `to[x]`, k times."

#### Intuition

This is the problem as it is written. The finger follows one arrow in each round.

```text
question 7 10

step    0   1   2   3   4   5   6   7   8   9  10
planet  7   6   4   5   3   4   5   3   4   5   3
                \_______/   \_______/   \_______/
                the same three planets again and again
```

#### Algorithm

1. Read the teleporters into `to[1..n]`.
2. For each question, set x to `to[x]` exactly k times.
3. Print x.

#### Why it is correct

After i rounds, x is the planet after i teleporters. After k rounds that is the answer. For k = 0 the loop does not run, and x is printed as it is.

#### Dry run

The example map. Each row is one question.

| Question | x after each round | Rounds | Printed |
|---|---|---|---|
| `1 4` | 2, 3, 4, 5 | 4 | `5` |
| `7 10` | 6, 4, 5, 3, 4, 5, 3, 4, 5, 3 | 10 | `3` |
| `10 1` | 9 | 1 | `9` |

#### Java code

```java title="Approach 1: walk k steps (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1];                          // to[x] = where the teleporter of x leads
        for (int x = 1; x <= n; x++) to[x] = next(in);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(walk(to, next(in), next(in))).append('\n');
        System.out.print(out);
    }

    /** The planet after k teleporters, starting on x. */
    static int walk(int[] to, int x, int k) {
        while (k-- > 0) x = to[x];
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The input has up to 600,002 numbers. `Scanner` is slow for that many. `StreamTokenizer` with a `BufferedReader` reads them quickly. It stores each number as a `double`, which is exact for whole numbers up to 2^53, so 10^9 is no problem. The answers go into one `StringBuilder` and are printed once.

#### Time complexity

**O(n + the sum of all k)**, so at most O(n + q · K), where K = 10^9 is the largest k. That is 2 · 10^5 · 10^9 = 2 · 10^14 rounds. At a rough 10^8 simple steps per second, this would take more than three weeks.

#### Space complexity

**O(n)** for the teleporters.

#### The bridge to the next approach

> "For `7 10` I walked around the circle 4, 5, 3 almost three times. Only the first round told me something new. If I notice that a planet comes back, I know the length of the circle. Then all full rounds can be skipped with a remainder. No walk is longer than n steps then, however large k is."

### Approach 2: Stop at the first planet that repeats (too slow)

#### What I say out loud

> "I walk and write down the planets in order. If k steps are done, I'm finished. If I come to a planet that is already on the list, I know the tail and the circle. The steps after the tail go around the circle, so only the remainder modulo the circle length counts."

#### Intuition

The list of a walk splits into two parts.

```text
question 7 10          k = 10

place     0   1   2   3   4
order     7   6 | 4   5   3      the next planet is 4 again: place 2
          tail  | circle
          2     | length 5 - 2 = 3

steps left after the tail:  10 - 2 = 8
8 mod 3 = 2                 2 places behind the start of the circle
order[2 + 2] = 3
```

"8 mod 3" is the remainder when 8 is divided by 3. Two full rounds are 6 steps and lead back to the same planet, so only 2 steps are left.

#### Algorithm

1. `order` is the list of visited planets. `place[x]` is the position of x in the list, or -1.
2. Walk from x and add each planet to the list. Stop if the list has more than k planets, or if the next planet is already on it.
3. If the list has more than k planets, the answer is `order[k]`.
4. Otherwise the place of the repeated planet is the length of the tail. The circle length is the size of the list minus the tail. The answer is `order[tail + (k - tail) % length]`.
5. Set `place` back to -1 for the planets on the list, and only for them.

#### Why it is correct

If the walk ends early, `order[k]` is the planet after k steps by definition.

Otherwise the planet at the place `tail` comes again after `length` more steps. The next planet depends only on the current one. So from the place `tail` on, everything repeats with the period `length`: the planets after s and after s + length steps are the same for each s ≥ tail. Taking away full rounds from k − tail does not change the planet. The result is a place between `tail` and the end of the list. In this case k ≥ size > tail, so k − tail is never negative.

#### Dry run

| Question | `order` | Repeated planet | Tail, length | Place | Printed |
|---|---|---|---|---|---|
| `1 4` | 1, 2, 3, 4, 5 | none needed: 5 planets are more than k = 4 | | 4 | `5` |
| `7 10` | 7, 6, 4, 5, 3 | 4, at place 2 | 2, 3 | 2 + 8 mod 3 = 4 | `3` |
| `10 1` | 10, 9 | none needed: 2 planets are more than k = 1 | | 1 | `9` |

#### Java code

```java title="Approach 2: stop at the first planet that repeats (only for small walks)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1];
        for (int x = 1; x <= n; x++) to[x] = next(in);

        int[] order = new int[n];                           // the planets of this walk, in order
        int[] place = new int[n + 1];                       // place[x] = where x is in order, -1 = not visited
        Arrays.fill(place, -1);
        StringBuilder out = new StringBuilder();
        while (q-- > 0) out.append(shorten(to, next(in), next(in), order, place)).append('\n');
        System.out.print(out);
    }

    /** Walks until k steps are done or a planet repeats, and works out the rest with a remainder. */
    static int shorten(int[] to, int x, int k, int[] order, int[] place) {
        int size = 0;
        while (size <= k && place[x] == -1) {
            place[x] = size;
            order[size++] = x;
            x = to[x];
        }
        int answer;
        if (size > k) {
            answer = order[k];                              // the walk was short enough
        } else {
            int tail = place[x];                            // x is the first planet that repeats
            int length = size - tail;                       // the length of the circle
            answer = order[tail + (k - tail) % length];
        }
        for (int i = 0; i < size; i++) place[order[i]] = -1;        // clean up for the next question
        return answer;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · min(K, r))**, where r is the largest number of different planets on one walk, at most n. In a circle of 200,000 planets, r = n. With 200,000 questions that is up to 4 · 10^10 steps, or more than six minutes at a rough 10^8 steps per second.

If the teleporters are chosen at random, the walks are much shorter, and this program is fast. The bad case is a map that somebody has built.

#### Space complexity

**O(n)** for the list and the places.

Notice step 5 of the algorithm. If I filled the whole array `place` with -1 before each question, each question would cost n steps, even with k = 1.

#### The bridge to the next approach

> "k is not a problem any more, but n still is. Each question walks through the circle again. What can I store so that a long walk becomes a few steps? I can't store the result for every k. But two walks of 4 steps make one walk of 8 steps. If I know the result of 4 steps for every planet, I get 8 steps for every planet with one more look. After 30 such rounds I'm beyond a billion."

### Approach 3: Store the jumps of length 1, 2, 4, 8, … (recommended)

#### What I say out loud

> "jump[j][x] is the planet after 2^j steps from x. Row 0 is the input. Row j comes from row j − 1 by jumping twice. For a question I look at the binary digits of k. For each digit 1, I make the jump of that length. That's at most 30 jumps, and I never need to know where the circles are."

#### Intuition

This is **binary lifting**. The page [[cses-company-queries-i|Company Queries I]] builds it step by step for a company, where each person has one boss. In short: a jump of length 2^j is two jumps of length 2^(j−1), and every k is a sum of different powers of two. Nothing in this argument needs a tree. It needs only that each place has one next place.

Two things are different here. Nobody leaves the map, so there is no "nobody" and no -1. And k can be much larger than n, so the number of rows depends on k and not on n.

```mermaid title="Row 3 for planet 7: two jumps of length 4 make one of length 8"
flowchart LR
    A((7)) -->|"4 steps"| B((3))
    B -->|"4 steps"| C((4))
    A ==>|"8 steps"| C
```

The jump of 8 steps goes around the circle twice. The table does not know that, and it does not matter: 4 steps from 7 lead to 3, and 4 steps from 3 lead to 4.

**The binary digits of k = 10:**

```text
k = 10  =  1 0 1 0  in binary
           | | | |
           | | | +-- place 0, worth 1:  digit 0, no jump
           | | +---- place 1, worth 2:  jump 2    7 -> 4
           | +------ place 2, worth 4:  digit 0, no jump
           +-------- place 3, worth 8:  jump 8    4 -> 3
answer 3
```

In Java, `1 << j` is the number 2^j, and `(k & (1 << j)) != 0` asks whether k has a digit 1 at place j.

**How many rows?** 2^29 = 536,870,912 is less than 10^9, and 2^30 = 1,073,741,824 is more. So the largest k has 30 digits, for the places 0 to 29. That makes 30 rows.

#### Algorithm

1. Make a table `jump` with 30 rows and n + 1 columns. Read the teleporters into row 0.
2. For j from 1 to 29 and each planet x: `jump[j][x] = jump[j - 1][jump[j - 1][x]]`.
3. For each question, go through the places j from 0 to 29. If k has a 1 at place j, set x to `jump[j][x]`.
4. Print x.

#### Why it is correct

**The table:** row 0 is the input, so it is right for one step. Suppose row j − 1 is right for 2^(j−1) steps. Then the inner look gives the planet after 2^(j−1) steps, and the outer look goes 2^(j−1) steps further. Together these are 2^j steps, so row j is right.

**The question. Invariant:** after place j, x is the planet that is reached by as many steps as the last j + 1 binary digits of k are worth. At the start no digit is used, and x has made 0 steps. A digit 1 adds 2^j steps, a digit 0 adds none. After place 29 all digits of k are used, so x has made k steps.

**k = 0** has no digit 1, so x stays the same.

**The 20-second version to say to the interviewer:**

> "For each planet I store where I am after 1, 2, 4, 8 and so on steps, up to 2 to the 29. Each row comes from the row before by jumping twice. Every k up to a billion is a sum of different powers of two from this list. So a question takes at most 30 jumps. Circles need no special treatment, because the table is right for any map."

#### Dry run

The first four rows of the table for the example map:

| x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| j = 0, 1 step | 2 | 3 | 4 | 5 | 3 | 4 | 6 | 8 | 8 | 9 |
| j = 1, 2 steps | 3 | 4 | 5 | 3 | 4 | 5 | 4 | 8 | 8 | 8 |
| j = 2, 4 steps | 5 | 3 | 4 | 5 | 3 | 4 | 3 | 8 | 8 | 8 |
| j = 3, 8 steps | 3 | 4 | 5 | 3 | 4 | 5 | 4 | 8 | 8 | 8 |

One entry in detail: `jump[2][7]`. After 2 steps from 7 I am on 4. After 2 steps from 4 I am on 3. So the entry is 3.

Row 3 looks like row 1. That is right for this map: the tails are at most 2 long, and the circle has 3 planets. 2 and 8 differ by two full rounds.

The questions:

| Question | k in binary | Jump | x after | Comment |
|---|---|---|---|---|
| `1 4` | 100 | j = 2 | 5 | one jump of 4 steps, print `5` |
| `7 10` | 1010 | j = 1 | 4 | 2 steps |
| | | j = 3 | 3 | 8 steps, print `3` |
| `10 1` | 1 | j = 0 | 9 | print `9` |

And `7 1000000000`? The number has 13 binary digits 1. The program makes 13 jumps, over the planets 4, 3, 4, 3, 5, 4, 5, 4, 5, 4, 3, 4, 3, and prints `3`.

#### Java code

```java title="Approach 3: store the jumps of length 1, 2, 4, 8, ... (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 30;                           // 2^30 = 1,073,741,824 is more than any k

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] jump = new int[LEVELS][n + 1];              // jump[j][x] = the planet 2^j steps after x
        for (int x = 1; x <= n; x++) jump[0][x] = next(in);
        for (int j = 1; j < LEVELS; j++) {
            int[] half = jump[j - 1];
            for (int x = 1; x <= n; x++) jump[j][x] = half[half[x]];
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            for (int j = 0; j < LEVELS; j++) {
                if ((k & (1 << j)) != 0) x = jump[j][x];    // k contains 2^j: jump that far
            }
            out.append(x).append('\n');
        }
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log K)**, where K = 10^9 is the largest k, and log K is the number of binary digits, 30. The table needs 29 · 200,000 = 5.8 million entries with two looks each. The questions look at 30 · 200,000 = 6 million digits. At a rough 10^8 simple steps per second, that is well below one second.

#### Space complexity

**O(n · log K)**: 30 rows with 200,001 numbers of 4 bytes each, about 24 MB. The limit is 512 MB.

#### The bridge to the next approach

> "24 MB is fine here. But if somebody asks for less: row j is made from row j − 1 only. And a question uses row j at one moment only, when it looks at digit j. So why keep all rows? I can turn the loops around. For each row, I let all questions make their jump, and then I replace the row by the next one. For that I have to read all questions first."

### Approach 4: Keep one row and move all questions together

#### What I say out loud

> "All questions walk at the same time. In round j, each question whose k has the digit 1 at place j makes a jump of 2^j steps. Then I double the row. After 30 rounds every question has arrived."

#### Intuition

Reading all questions first and answering them in an order that suits the program is called an **offline** solution. The two loops of Approach 3 change places.

```text
Approach 3:  for each question          Approach 4:  for each digit j
                 for each digit j                        for each question
                     maybe jump                              maybe jump
                                                         double the row

round   row holds    question 1 4    question 7 10    question 10 1
j = 0   1 step       stays on 1      stays on 7       jumps to 9
j = 1   2 steps      stays on 1      jumps to 4       stays on 9
j = 2   4 steps      jumps to 5      stays on 4       stays on 9
j = 3   8 steps      stays on 5      jumps to 3       stays on 9
```

#### Algorithm

1. Read the teleporters into `jump`. Read all questions. `at[i]` is the planet where question i stands, at the start its x.
2. For j from 0 to 29: for each question with a digit 1 at place j, set `at[i]` to `jump[at[i]]`. Then build a new row with `twice[x] = jump[jump[x]]`, and use it as `jump`.
3. Print all `at[i]` in the order of the input.

#### Why it is correct

**Invariant:** when round j starts, `jump` holds the results of 2^j steps, and question i has made as many steps as the last j digits of its k are worth. The jumps of round j and the doubling keep both statements true. The doubling comes after the jumps, because the questions of round j need the row for 2^j steps, not for 2^(j+1).

The new row must be a new array. If I write into the old one, a later planet reads an entry that is already doubled. Section 11 shows what happens then.

#### Dry run

| Round | `jump` for the planets 1 to 10 | Questions that jump | `at` after the round |
|---|---|---|---|
| start | | | 1, 7, 10 |
| j = 0 | 2 3 4 5 3 4 6 8 8 9 | third, k = 1 | 1, 7, 9 |
| j = 1 | 3 4 5 3 4 5 4 8 8 8 | second, k = 10 | 1, 4, 9 |
| j = 2 | 5 3 4 5 3 4 3 8 8 8 | first, k = 4 | 5, 4, 9 |
| j = 3 | 3 4 5 3 4 5 4 8 8 8 | second, k = 10 | 5, 3, 9 |
| j = 4 to 29 | | none | 5, 3, 9 |

It prints `5`, `3`, `9`.

#### Java code

```java title="Approach 4: keep one row and move all questions together"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 30;                           // 2^30 is more than any k

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] jump = new int[n + 1];                        // round j: the planet 2^j steps after x
        for (int x = 1; x <= n; x++) jump[x] = next(in);
        int[] at = new int[q], k = new int[q];              // at[i] = where question i stands now
        for (int i = 0; i < q; i++) {
            at[i] = next(in);
            k[i] = next(in);
        }

        for (int j = 0; j < LEVELS; j++) {
            for (int i = 0; i < q; i++) {
                if ((k[i] & (1 << j)) != 0) at[i] = jump[at[i]];
            }
            int[] twice = new int[n + 1];                   // a new row: the old one is still being read
            for (int x = 1; x <= n; x++) twice[x] = jump[jump[x]];
            jump = twice;
        }

        StringBuilder out = new StringBuilder();
        for (int planet : at) out.append(planet).append('\n');
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log K)**, the same as Approach 3: 30 rounds, each with one pass over the questions and one over the planets.

#### Space complexity

**O(n + q).** At one moment there are two rows and two numbers for each question, about 3.2 MB. The old rows are garbage, and Java can reuse their memory. Two arrays that change roles would avoid even that.

#### The bridge to the next approach

> "The memory is linear now, but there's still the factor of 30. Can a question be answered in O(1)? Approach 2 knew the way: tail first, then a remainder. Its only problem was that each question walked again. But the circles and tails are the same for all questions. If I find them once, a question needs three facts about x: how long is the tail, where does it meet the circle, and which planets lie on the way."

### Approach 5: Find circles and tails once (fastest)

#### What I say out loud

> "First I remove planets that no arrow leads to, again and again. What stays are the circles. Then I go backwards from each circle planet into the tails, and always keep the way back to the circle in one array. If a question starts on the current planet, I read the answer: from this array if k is short, or from the circle with a remainder."

#### Intuition

**Finding the circles.** A planet without incoming arrows can't be on a circle. I remove it, together with its arrow. Now the next planet may have lost its last incoming arrow, so I look at this one next. This is called peeling. On the page [[cses-planets-cycles|Planets Cycles]] it is explained in more detail.

```text
arrows that come in      1:0  2:1  3:2  4:2  5:1  6:1  7:0  8:2  9:1  10:0

remove 1, then 2         3 has one arrow left (from 5)
remove 7, then 6         4 has one arrow left (from 3)
remove 10, then 9        8 has one arrow left (from 8)

what stays               3 -> 4 -> 5 -> 3          8 -> 8
```

**Walking backwards.** The tails that end on one circle planet form a tree, with the circle planet as its root. I walk through this tree against the arrows. `path[d]` is the planet at distance d from the circle on the current way.

```text
standing on 7:       path[0] = 4    path[1] = 6    path[2] = 7
                     (circle)                      (here, d = 2)

k <= d:   stay in the tail.   answer = path[d - k]
k >  d:   k - d steps on the circle, starting at path[0]

circle     place   0   1   2
           planet  3   4   5         4 is at place p = 1, length 3

question 7 10:   place (1 + 10 - 2) mod 3 = 9 mod 3 = 0,  planet 3
```

#### Algorithm

1. Read the teleporters. For each planet, count the incoming arrows and keep a list of the planets that lead to it. Keep a list of the questions for each start planet.
2. Peel: remove each planet that has no incoming arrow, and mark it as a tail planet.
3. For each circle that is left, write its planets into `circle` in the order of travel.
4. For each circle planet, at place p, walk through its tails with a stack. A planet x at distance d is written into `path[d]`.
5. For each question of x: if k ≤ d, the answer is `path[d - k]`. Otherwise it is `circle[(p + k - d) % length]`.
6. Print the answers in the order of the input.

#### Why it is correct

**Peeling leaves exactly the circles.** A circle planet always has an incoming arrow from the planet before it, which is also never removed. So no circle planet is removed. A tail planet is removed at some point: every way that leads to it has an end, since it comes from no circle. The first planets of these ways are removed first, and then the next ones.

**`path` is right.** When x is taken from the stack, `path[0]` to `path[d]` is the way from the circle to x. A stack finishes everything that hangs on a planet before it goes on with a neighbour. These planets have a larger distance, so they write only to later places. This is the argument of the last alternative in [[cses-company-queries-i|Company Queries I]].

**The answer is right.** The first d steps lead along the tail to the circle, one place of `path` for each step. After that, each step is one place on the circle, and full rounds do not matter.

#### Dry run

| Taken from the stack | d | p | `path` up to d | Question | Answer |
|---|---|---|---|---|---|
| 3 | 0 | 0 | 3 | | |
| 2 | 1 | 0 | 3, 2 | | |
| 1 | 2 | 0 | 3, 2, 1 | `1 4` | 4 > 2: place (0 + 4 − 2) mod 3 = 2, planet `5` |
| 4 | 0 | 1 | 4 | | |
| 6 | 1 | 1 | 4, 6 | | |
| 7 | 2 | 1 | 4, 6, 7 | `7 10` | 10 > 2: place (1 + 10 − 2) mod 3 = 0, planet `3` |
| 5 | 0 | 2 | 5 | | |
| 8 | 0 | 0 | 8 | | |
| 9 | 1 | 0 | 8, 9 | | |
| 10 | 2 | 0 | 8, 9, 10 | `10 1` | 1 ≤ 2: `path[1]` = `9` |

The first seven rows belong to the circle 3, 4, 5, the last three to the circle that is only 8.

#### Java code

```java title="Approach 5: find circles and tails once"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1], incoming = new int[n + 1];
        int[] firstIn = new int[n + 1], nextIn = new int[n + 1];    // who has a teleporter to x: a list per planet
        for (int x = 1; x <= n; x++) {
            to[x] = next(in);
            incoming[to[x]]++;
            nextIn[x] = firstIn[to[x]];
            firstIn[to[x]] = x;
        }
        int[] firstAsk = new int[n + 1], nextAsk = new int[q + 1], k = new int[q + 1], answer = new int[q + 1];
        for (int i = 1; i <= q; i++) {
            int x = next(in);
            k[i] = next(in);
            nextAsk[i] = firstAsk[x];                       // the questions that start on x
            firstAsk[x] = i;
        }

        // Take away planets that nobody leads to. Only the circles stay.
        boolean[] onTail = new boolean[n + 1];
        for (int start = 1; start <= n; start++) {
            for (int x = start; incoming[x] == 0 && !onTail[x]; x = to[x]) {
                onTail[x] = true;
                incoming[to[x]]--;
            }
        }

        int[] circle = new int[n], path = new int[n], stack = new int[n], depth = new int[n + 1];
        boolean[] done = new boolean[n + 1];
        for (int start = 1; start <= n; start++) {
            if (onTail[start] || done[start]) continue;
            int length = 0;
            for (int x = start; !done[x]; x = to[x]) {
                done[x] = true;
                circle[length++] = x;                       // the circle in the order of travel
            }
            for (int p = 0; p < length; p++) {              // the tails that end on circle[p]
                int size = 0;
                stack[size++] = circle[p];
                while (size > 0) {
                    int x = stack[--size], d = depth[x];
                    path[d] = x;                            // path[d], ..., path[0] is the way to the circle
                    for (int i = firstAsk[x]; i != 0; i = nextAsk[i]) {
                        answer[i] = k[i] <= d ? path[d - k[i]] : circle[(p + k[i] - d) % length];
                    }
                    for (int y = firstIn[x]; y != 0; y = nextIn[y]) {
                        if (onTail[y]) {
                            depth[y] = d + 1;
                            stack[size++] = y;
                        }
                    }
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

There is no recursion, because a tail can have almost 200,000 planets. A recursive walk would be that deep and could overflow the call stack of Java.

#### Time complexity

**O(n + q).** Each planet is removed at most once, written into a circle at most once, and taken from the stack once. Each question is answered with one look. The remainder is one division.

#### Space complexity

**O(n + q)**: twelve `int` arrays and two `boolean` arrays, about 10 MB.

## 5. Comparison table

n = number of planets, q = number of questions, K = the largest k, r = the largest number of different planets on one walk (at most n). No approach depends on chance. The time columns differ where some maps are easier than others.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk k steps | O(n + sum of all k) | O(n + q · K) | O(n) |
| 2. Stop at the first repeat | O(n + q · r), fast if walks are short | O(n + q · n) | O(n) |
| 3. Jumps of length 1, 2, 4, … | O((n + q) · log K) | O((n + q) · log K) | O(n · log K), about 24 MB |
| 4. One row, all questions together | O((n + q) · log K) | O((n + q) · log K) | O(n + q) |
| 5. Circles and tails once | O(n + q) | O(n + q) | O(n + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk k steps | Three lines | Hopeless for large k | Small k, or as a reference in tests |
| 2. Stop at the first repeat | k may be as large as you like | Up to n steps for each question | One single question |
| 3. Jumps of length 1, 2, 4, … | Short, no case distinctions, answers each question at once | 30 numbers for each planet | The answer in an interview |
| 4. One row, all questions together | Little memory, same idea | Must know all questions in advance | When memory is tight |
| 5. Circles and tails once | Linear time | Much more code, more places for mistakes | Very large n and q, or as a follow-up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has about 15 lines that matter, and there are no cases: no tail, no circle, no loop.

**Is it optimal?** Not in theory. Approach 5 takes O(n + q). Any program must read n teleporters and q questions, so no solution can be better than linear by more than a constant factor. For these limits the factor of 30 means about 12 million small steps, which is far below the time limit.

**When another one is better in practice:** for one single question, as in "where am I after a billion steps?", Approach 2 is best. It needs no table. If memory is tight and the questions are known, take Approach 4.

**Where to stop:** after Approach 3. Say in one sentence that one row is enough if all questions are known, and that circles and tails give linear time.

## 7. Interview script: code it and test it

### What I say while coding

> "`jump[j][x]` is the planet after 2^j steps from x."

> "I need 30 rows. 2^29 is about 537 million, and that is less than a billion. So place 29 can be a 1."

> "The planets are numbered from 1. Column 0 is never read, since every entry is between 1 and n."

> "Row j reads only the row before, so the outer loop goes over the rows."

> "`1 << j` is safe in an `int` for j up to 30. For larger k I'd write `1L << j`."

### Testing out loud

**Example 1:** row 0 is 2, 1, 1, 4 and row 1 is 1, 2, 2, 4. `1 2` uses row 1 and gives 1. `3 4` uses row 2, which is 1, 2, 2, 4 again, and gives 2. `4 1` uses row 0 and gives 4. Correct.

**A normal case, `7 10` in the big example:** 10 is 1010 in binary. 7 → 4 → 3. It prints `3`. Correct.

**k = 0, `6 0`:** no digit is 1, no jump is made. It prints `6`. Correct.

**One planet, `1 1000000000` with the teleporter `1`:** every entry is 1. It prints `1`. Correct.

**The end is before the circle, `1 1`:** one jump with row 0 to 2. It prints `2`. **Exactly the first planet of the circle, `1 2`:** one jump with row 1 to 3. It prints `3`. Correct.

**Start on the circle, `5 3`:** 3 is 11 in binary. 5 → 3 with one step, 3 → 5 with two steps. It prints `5`, after one full round. Correct.

**The largest k, `7 1000000000`:** 13 jumps, the last one with row 29. It prints `3`. By hand: 2 steps to planet 4, and then 999,999,998 steps on a circle of length 3. The remainder is 2, and 4 → 5 → 3. Correct.

**Official tests:** the site stores 7 of the CSES tests, with n up to 11. All five programs pass them. The large cases come from my own tests: one circle, one line, a circle with a long tail, stars and random maps with 200,000 planets and 200,000 questions. There I ran Approaches 1 and 2 only where their walks are short enough.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | k = 0, loops, large k, no changes |
| Draw and walk | 5 min | One map with a tail and a circle, cost of walking |
| The idea | 8 min | Cut full rounds, then doubling; choose doubling |
| Code | 7 min | Table, then the questions |
| Test | 6 min | CSES example, k = 0, the largest k by hand |
| Challenges and follow-ups | 13 min | Memory, linear time, sums on the way |
| Reserve | 2 min | |

**Where the time should go:** into the choice between the two ideas. Say what each one costs in code. Then write the shorter one without hurry.

**If you get stuck:**

1. Answer one question with k = 10^9 by hand. You will use the circle. Say what you did: tail, length, remainder. That is Approach 2, and it is a real improvement.
2. If the case distinctions become a mess, ask yourself what 8 steps are made of. "Twice 4 steps" leads to the table.
3. If a result is wrong, print the first three rows for the CSES example. You can check them at a glance.

## 9. Interviewer challenges

### About the table

#### The circle has only 3 planets, and you jump half a billion steps. Why is that not wasteful?

**What they are testing:** whether you see that the cost of a jump doesn't depend on its length.

**How to reason:** what does the program do for a jump of 2^29 steps? How many array reads is it?

**What I say:** "One jump is one array read, whatever its length is. The long jump was put together from 29 doublings, and each of them was two reads. So going around the circle millions of times costs nothing extra. If I wanted to use the small circle, I'd have to find it first, and that is more code."

**Nuance:** if all circles are short and known, the remainder makes k small, and fewer rows are enough. In the worst case, one circle of 200,000 planets, k modulo the length still needs 18 digits.

#### Can you give me the number of rows without a constant in the code?

**What they are testing:** care with limits.

**How to reason:** which row is the last one that a question can use?

**What I say:** "Read all questions first and take the largest k. The number of its binary digits is `32 - Integer.numberOfLeadingZeros(k)`. In Approach 4 it's even easier: I stop when 2^j is larger than the largest k. If the questions come one by one, I can add rows when I need them: the next row only needs the last one."

**Nuance:** with a fixed constant, the danger is a wrong one. Copying the 18 rows from [[cses-company-queries-i|Company Queries I]] compiles and passes small tests, but gives wrong answers for k ≥ 262,144.

### About the other solutions

#### In Approach 4, why don't you save the second array and double the row in place?

**What they are testing:** whether you see which values are read during the update.

**How to reason:** `twice[x]` reads the old entry of `jump[x]`. Has this planet already been changed?

**What I say:** "The entry of x reads the entry of another planet. If that planet has a smaller number, it would be doubled already. Then x gets 3 times the steps or more, instead of 2 times. In the example, `7 10` prints 5 instead of 3. I tried it. A company with bosses that have smaller numbers could be processed from the largest number down. Here there's a circle, so no order is safe."

**Nuance:** two fixed arrays that change roles after each round are enough. That avoids a new array in each round.

#### Would you ever choose the linear solution?

**What they are testing:** judgement: theory against code that you can finish.

**How to reason:** compare the real cost, not only the letters. What are 30 rounds here? What is the risk?

**What I say:** "For these limits, no. 12 million steps against about 1 million makes no difference with one second. The linear program has peeling, two kinds of lists, a stack and an index formula. I'd take it if n and q were in the tens of millions, or if k were a number with hundreds of digits. Then the table would need hundreds of rows, but the remainder stays easy."

**Nuance:** the memory accesses matter too. Jumps in a big table hit far places in memory. That makes a step slower than the rough guide of 10^8 steps per second suggests, but not by so much that it is a problem here.

## 10. Follow-up questions the interviewer might ask

**"Each planet has some coins. How many coins do I collect in k steps, if they grow back at once?"**
Store a second table of `long` values: `coins[j][x]` is the sum over the 2^j planets of the walk that starts on x. It is `coins[j - 1][x]` plus `coins[j - 1][jump[j - 1][x]]`. A question adds up the parts while it jumps. O((n + q) · log K) time, O(n · log K) space.

**"How many steps do I need from planet a to planet b?"**
Now the end is given and the number is asked. The shape matters: b can lie on a tail or on the circle. That is [[cses-planets-queries-ii|Planets Queries II]].

**"For each planet: after how many steps do I come to a planet that I've seen before?"**
The length of the tail plus the length of the circle. All answers can be found together in O(n) time and space: [[cses-planets-cycles|Planets Cycles]].

**"k can be up to 10^18."**
60 rows instead of 30, `long` for k, and `1L << j` instead of `1 << j`. The table needs about 48 MB. The number of steps doubles, and that is still fine. If memory is a problem, use Approach 4: O(n + q) space.

**"There is only one k, but I want the answer for every start planet."**
Start with an array `at` where every planet stands on itself, and use Approach 4 with n questions. O(n · log K) time, O(n) space. This is like computing a power by squaring: the map is applied to itself.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the tail in the remainder.** `order[k % length]` treats the start planet as part of the circle. For the dry-run questions it prints `5`, `6`, `9` instead of `5`, `3`, `9` (verified). The tail must be taken away from k first, and added again as a place.
- **Believing that every planet is on a circle.** That is true only if all teleporters lead to different planets.
- **Taking the number of rows from n.** The rows must cover the largest k. With 18 rows, `7 1000000000` prints `5` instead of `3` (verified).

### Implementation mistakes

> [!MISTAKE] One row too few
> With 29 rows, the digit worth 536,870,912 is ignored. Then `7 1000000000` prints `4` instead of `3` (verified). All tests with smaller k still pass, so you see it only if you test a k close to the limit.

- **Doubling the row in place in Approach 4.** `7 10` prints `5` instead of `3`, and the CSES example prints `1`, `1`, `4` instead of `1`, `2`, `4` (verified).
- **`(k & (1 << j)) == 1`.** The result of `&` is 2^j, so this is true only for j = 0. The CSES example then prints `1`, `3`, `4` (verified).
- **Clearing the whole array `place` for each question in Approach 2.** Then even a question with k = 0 costs n steps.
- **Recursion for the tails in Approach 5.** A tail with 200,000 planets can overflow the call stack.
- **`Scanner` and `println` for each answer.** 600,000 numbers and 200,000 lines are a lot for one second.

## 12. Pattern recognition

**The pattern:** a functional graph with binary lifting. One arrow leaves each node, so a walk is a repeated function, and the function can be doubled.

**Signals in the problem statement:**

- "Each … has exactly one …": one teleporter, one boss, one next state.
- "After k steps" with a k that is far too large to simulate.
- Many questions, and the map does not change.
- A process with a limited number of states and a fixed rule. It must run into a circle.

**Related problems in this list:**

- [[cses-company-queries-i|Company Queries I]]: the same table in a tree, where a walk can end.
- [[cses-planets-cycles|Planets Cycles]]: the shape of the same map, and no k at all.
- [[cses-planets-queries-ii|Planets Queries II]]: the end planet is given, and the number of steps is asked.
- [[cses-cyclic-array|Cyclic Array]]: "the next cut" is an arrow from each position, and the jumps count cuts.
- [[nc-find-the-duplicate-number|Find the Duplicate Number]]: an array read as arrows, and the start of the circle is the answer.

**Takeaway:** if there is only one way forward, then 2^j steps are again only one way forward. So they fit into one array.

## 13. 60-second revision card

**Key insight:** 2^j steps are twice 2^(j−1) steps. That is true in every map with one arrow for each planet, with or without circles.

**Invariant:** after the places 0 to j, x has made as many steps as the last j + 1 binary digits of k are worth.

**Complexity:** O((n + q) · log K) time and O(n · log K) space: 30 rows, about 24 MB. Linear time is possible with circles, tails and a remainder.

**Code skeleton:**

```java title="Planets Queries I, compact"
import java.io.*;

public class Main {
    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] jump = new int[30][n + 1];
        for (int x = 1; x <= n; x++) jump[0][x] = next(in);
        for (int j = 1; j < 30; j++) {
            for (int x = 1; x <= n; x++) jump[j][x] = jump[j - 1][jump[j - 1][x]];
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            for (int j = 0; j < 30; j++) if ((k & (1 << j)) != 0) x = jump[j][x];
            out.append(x).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- 30 rows for k up to 10^9, not 29 and not log n.
- k = 0 is allowed.
- `!= 0` after the `&`, not `== 1`.
- With one row only: double into a new array, after the questions have jumped.

**What to say in one breath:** "Each planet has one next planet, so I store for each planet where I am after 1, 2, 4, 8 and so on steps, up to 2 to the 29. Each row is the row before, applied twice. A question makes one jump for each 1 in the binary form of k, at most 30. There are circles in the map, but the table doesn't need to know."
