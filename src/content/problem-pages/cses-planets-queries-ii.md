---
problemId: cses-planets-queries-ii
title: Planets Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/1160
difficulty: hard
patterns: [graphs, functional-graph, binary-lifting, cycle-detection, euler-tour]
relatedLessons: [a8-cycle-detection, a4-cycle-detection, a8-graph-representation, a8-topological-sorting, a6-lca]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n planets with the numbers 1 to n. Each planet has one teleporter, and it always leads to the same planet, possibly to the planet itself. You get q questions. Each question names two planets a and b. You stand on a and want to go to b. How many teleportations do you need at least? If you can never arrive on b, print -1.

**Example 1** (the CSES example)

- Input: `5 3`, then the teleporters `2 3 2 3 2`, then the questions `1 2`, `1 3`, `1 4`
- Output: `1`, `2`, `-1`
- Why: from 1 you go to 2, 3, 2, 3, and so on. You see 2 after one step and 3 after two. You never see 4.

**Example 2** (an extra example)

- Input: `4 4`, then the teleporters `2 3 1 4`, then the questions `1 3`, `3 1`, `2 2`, `4 1`
- Output: `2`, `1`, `0`, `-1`
- Why: 1, 2 and 3 lead around in one direction only. From 1 to 3 it takes two steps, from 3 to 1 one step. If a and b are the same, you are there already.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- Each planet has a teleporter to another planet or to itself.
- 1 ≤ a, b ≤ n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The hard part is not one clever idea. It is to find all cases and to be sure about each of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw the twelve planets with the teleporters `6 5 2 8 7 8 3 5 3 11 10 10`. Use one arrow for each teleporter.
3. Answer `1 3`, `7 5`, `1 8`, `4 6`, `5 8` and `10 2` with your finger. For each -1, say in one sentence why it is impossible.
4. Sort your six answers: which questions were of the same kind?
5. Write a program for n = q = 200,000. Test it against a direct walk on small random maps.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at where b lies. Some planets are visited again and again by a long walk, and others at most once. In which case is it easy to say how many steps it takes?

> [!HINT] Hint 2: the kind of tool you need
> For each planet, store how many steps it is away from its circle, and on which planet it enters the circle. For the planets of a circle, store their place in the order of travel. If b is not on a circle, these numbers leave only one possible answer. You still have to check whether it is true.

> [!HINT] Hint 3: almost the whole plan
> If b is on a circle: a must lead into the same circle. The answer is the distance from a to its entry planet, plus the way along the circle from the entry to b, with a remainder for the wrap-around. If b is outside a circle: the only candidate is distance of a minus distance of b. If it is negative, the answer is -1. Otherwise go that many steps from a with a table of jumps of length 1, 2, 4, 8, …, and compare with b.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 1, 2, -1
- [ ] The six questions for the twelve planets give 5, 3, 2, -1, -1, -1
- [ ] a = b gives 0, on a circle and outside
- [ ] On a circle, the way from a to b and the way from b to a are both right
- [ ] One circle and one long line with 200,000 planets are both fast enough

## 3. Interview script: understand the problem (≈5 min)

**Me:** There is only one way forward from each planet. So why does the statement ask for the minimum?

**Interviewer:** Good question. When could there be more than one number?

**Me:** If b is on a circle. Then I come past b again after each round, and the first time counts. If I pass b only once or never, there's nothing to minimize. Let me draw an example: `6 5 2 8 7 8 3 5 3 11 10 10`.

```mermaid title="The example map: two parts, each with one circle"
flowchart LR
    N1((1)) --> N6((6)) --> N8((8)) --> N5((5))
    N4((4)) --> N8
    N5 --> N7((7)) --> N3((3)) --> N2((2)) --> N5
    N9((9)) --> N3
    N12((12)) --> N10((10)) --> N11((11)) --> N10
```

**Me:** From 1 to 3, I travel to 6, 8, 5, 7, 3. That's 5. From 7 to 5, I travel around: 3, 2, 5. That's 3, although 5 leads directly to 7. So the direction matters.

**Interviewer:** When is the answer -1?

**Me:** I see different reasons. From 10 I never get to 2, because they are in different parts. From 5 I never get to 8: the arrows lead from 8 into the circle, and nothing leads out again. From 4 I never get to 6: both are two steps away from the circle, on different ways. And a fourth one, from 1 to 4: 4 is nearer to the circle than 1, but it isn't on the way.

**Interviewer:** So how will you make sure that you don't forget one?

**Me:** I won't list the reasons for -1. I'll split by the place of b instead: b is on a circle, or it is not. In each case I need one exact condition for "can be reached".

**Me:** Are all teleporters known before the first question, and do they stay?

**Interviewer:** Yes.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | A walk can have n − 1 steps. All questions together would be 4 · 10^10 steps. A question must cost about log n steps or less. |
| Exactly one teleporter for each planet | There is one way forward. I never have to search among several ways. |
| A teleporter can lead to its own planet | Circles of length 1 are legal, and must not need a special case. |
| 1 ≤ a, b ≤ n | a = b is possible. The answer is 0. |
| Print -1 if b can't be reached | I need a proof that b is not on the way, not only a distance. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The map does not change | Preparation pays off, since q questions share it. |
| The first arrival on b counts | On a circle, the answer uses less than one full round after the entry. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Zero teleportations are allowed when a = b | The statement asks for the minimum number, and you are there already. The official tests contain such questions with the answer 0. |
| The numbers are separated by spaces or line ends | I read number by number. |

### Edge cases I will keep in mind

- a = b, on a circle and on a tail.
- Both planets on one circle, in both directions.
- a on a circle and b on a tail: impossible.
- b on a tail, farther out than a, or at the same distance.
- b nearer to the circle than a, but on another way.
- The two planets are in different parts, with b on a circle and with b on a tail.
- One planet that leads to itself.

## 4. Think out loud: from first idea to best solution

> "A direct walk is correct and far too slow. I use the shape of the map. If b is on a circle, distances from the circle and places on it give the answer with a formula. If b is on a tail, the distances leave one candidate, and I have to check it. The check is a walk of a known length, and I know how to make that fast: jumps of length 1, 2, 4, 8. At the end I look for a check without any walk."

Two older pages help here. In a map with one arrow out of each planet, each connected part has exactly one circle, and **tails** lead into it: [[cses-planets-queries-i|Planets Queries I]] shows this shape. [[cses-planets-cycles|Planets Cycles]] shows how to separate tails and circles in linear time. The new question here is: does one given planet lie on the way of another one?

### Approach 1: Walk until you see b (too slow)

#### What I say out loud

> "I walk from a and count. If I'm on b, I print the count. There are only n planets, so after n planets without b I've seen everything that I can reach. Then I print -1."

#### Intuition

```text
question 1 3     1  6  8  5  7  3              found after 5 steps

question 4 6     4  8  5  7  3  2  5  7  3  2  5  7
                 12 planets looked at, no 6:   -1
```

A failed question always costs n steps here, even if the circle is small.

#### Algorithm

1. For steps = 0, 1, …, n − 1: if a is b, the answer is steps. Otherwise move a to `to[a]`.
2. If the loop ends without b, the answer is -1.

#### Why it is correct

The loop tests the planets after 0, 1, 2, … steps in this order, so the first hit has the smallest number of steps.

Why are n tests enough? A walk visits new planets until one repeats. After that it only goes around the circle. At most n different planets exist, so all new ones come within the first n places of the walk.

#### Dry run

| Question | Planets that are compared with b | Answer |
|---|---|---|
| `1 3` | 1, 6, 8, 5, 7, 3 | `5` |
| `7 5` | 7, 3, 2, 5 | `3` |
| `1 8` | 1, 6, 8 | `2` |
| `4 6` | 4, 8, 5, 7, 3, 2, 5, 7, 3, 2, 5, 7 | `-1` |
| `5 8` | 5, 7, 3, 2, 5, 7, 3, 2, 5, 7, 3, 2 | `-1` |
| `10 2` | 10, 11, 10, 11, 10, 11, 10, 11, 10, 11, 10, 11 | `-1` |

#### Java code

```java title="Approach 1: walk until you see b (only for small maps)"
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

    /** Steps from a to b, or -1. More than n - 1 steps can't show a new planet. */
    static int walk(int[] to, int a, int b) {
        for (int steps = 0; steps < to.length - 1; steps++) {
            if (a == b) return steps;
            a = to[a];
        }
        return -1;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The input has up to 600,002 numbers, so I read it with `StreamTokenizer` and print one `StringBuilder` at the end. `Scanner` would be slow.

#### Time complexity

**O(n + q · n)** in the worst case: up to 4 · 10^10 steps. At a rough 10^8 simple steps per second that is more than six minutes.

#### Space complexity

**O(n)** for the teleporters.

#### The bridge to the next approach

> "What do I learn again in each question? Where the circles are, and how far away they are. That belongs to the map, not to the question. So I compute it once. For each planet: the number of steps to its circle, and the planet where it enters. For each circle planet: its place. With these numbers, can I get the answer without walking?"

### Approach 2: Use the circle, and walk only on the tails (too slow for long tails)

#### What I say out loud

> "Two cases. If b is on a circle, a must lead into the same circle. Then I go from a to the entry, and from there along the circle to b. Both parts are known numbers. If b is on a tail, it has a distance to the circle too, and each step brings me one closer. So the number of steps can only be the distance of a minus the distance of b. I walk that far and look whether it's b."

#### Intuition

I prepare five numbers for each planet. Here they are for the example map.

| Planet x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `depth`: steps to the circle | 3 | 0 | 0 | 2 | 0 | 2 | 0 | 1 | 1 | 0 | 0 | 1 |
| `entry`: first circle planet | 5 | 2 | 3 | 5 | 5 | 5 | 7 | 5 | 3 | 10 | 11 | 10 |
| `circle`: name of the circle | | 2 | 2 | | 2 | | 2 | | | 10 | 10 | |
| `place` on the circle | | 0 | 3 | | 1 | | 2 | | | 0 | 1 | |

The fifth one is `length`: 4 for the circle with the name 2, and 2 for the circle with the name 10. A circle is named after its smallest planet, because the loop finds that one first.

**Case 1: b is on a circle.**

```text
question 1 3

tail     1 -> 6 -> 8 -> 5             depth[1] = 3 steps, entry 5
circle   place   0   1   2   3
         planet  2   5   7   3        from place 1 to place 3: 2 steps
                                      3 + 2 = 5
question 7 5

circle   from place 2 to place 1:     1 - 2 = -1, so once around the end
                                      (-1 + 4) mod 4 = 3
```

**Case 2: b is on a tail.** Draw the tails by their distance to the circle:

```text
depth   3       2       1       0
        1 ----> 6 ----> 8 ----> 5
                4 ----> 8

question 1 8     3 - 1 = 2 steps    1 -> 6 -> 8     it is 8:  answer 2
question 4 6     2 - 2 = 0 steps    4               not 6:    -1
question 5 8     0 - 1 is negative                            -1
```

Notice that every step in this picture goes exactly one column to the right. That is why only one number is possible.

#### Algorithm

1. Separate the tails: count incoming arrows, and remove planets without one, again and again. Keep the order in `removed`.
2. Go around each circle that is left. Store its name, the places, and the length. The entry of a circle planet is the planet itself, and its depth is 0.
3. Go through `removed` from the end to the start. Each planet x takes the entry of `to[x]`, and the depth of `to[x]` plus 1.
4. For a question with `depth[b] = 0`: if the circle of `entry[a]` is not the circle of b, the answer is -1. Otherwise it is `depth[a]` plus (`place[b]` − `place[entry[a]]`), wrapped around the circle.
5. For a question with `depth[b] > 0`: if `depth[a] < depth[b]`, the answer is -1. Otherwise walk `depth[a] - depth[b]` steps from a. If this ends on b, the number of steps is the answer. If not, it is -1.

#### Why it is correct

**The preparation:** a planet is removed after all planets that lead to it. So in the reverse order, `to[x]` is always ready before x. [[cses-planets-cycles|Planets Cycles]] proves that exactly the circles stay.

**Case 1, b on a circle:** the walk from a enters exactly one circle and stays there for ever. If it is another circle, b is never reached. If it is the circle of b, the walk visits all its planets. The planets before the entry are on a tail, so b is not among them. From the entry, the first arrival on b takes between 0 and length − 1 steps. The remainder gives exactly this number, because each step raises the place by one, and after the last place comes place 0.

**Case 2, b on a tail:** each step on a tail makes the depth smaller by exactly one. Once the depth is 0, it stays 0. So in the walk from a, the depth of b can only appear at one moment: after `depth[a] - depth[b]` steps. At this moment the walk is on b or it is not. If not, it never will be. If the number is negative, the moment has never existed.

**a = b** needs no extra code. In case 1 the places are equal and the depth is 0, so the answer is 0. In case 2 the walk has 0 steps and ends on b.

#### Dry run

| Question | `depth[b]` | Case | Calculation | Answer |
|---|---|---|---|---|
| `1 3` | 0 | circle | both 2; 3 + (3 − 1 + 4) mod 4 = 3 + 2 | `5` |
| `7 5` | 0 | circle | both 2; 0 + (1 − 2 + 4) mod 4 = 3 | `3` |
| `1 8` | 1 | tail | 3 − 1 = 2 steps: 6, 8 | `2` |
| `4 6` | 2 | tail | 2 − 2 = 0 steps: still on 4 | `-1` |
| `5 8` | 1 | tail | depth 0 is smaller than 1 | `-1` |
| `10 2` | 0 | circle | circle 10 is not circle 2 | `-1` |

#### Java code

```java title="Approach 2: use the circle, and walk only on the tails (only for small tails)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1], incoming = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            to[x] = next(in);
            incoming[to[x]]++;
        }

        int[] removed = new int[n];                         // the tail planets, outer ones before inner ones
        int size = 0;
        for (int x = 1; x <= n; x++) if (incoming[x] == 0) removed[size++] = x;
        for (int i = 0; i < size; i++) {
            int y = to[removed[i]];
            if (--incoming[y] == 0) removed[size++] = y;
        }

        int[] circle = new int[n + 1], place = new int[n + 1], length = new int[n + 1];
        int[] entry = new int[n + 1], depth = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            if (incoming[x] == 0 || circle[x] != 0) continue;       // a tail planet, or a circle we know
            int count = 0, y = x;
            do {
                circle[y] = x;                              // the circle gets the name x
                place[y] = count++;
                entry[y] = y;
                y = to[y];
            } while (y != x);
            length[x] = count;
        }
        for (int i = size - 1; i >= 0; i--) {               // from the circle outwards
            int x = removed[i];
            entry[x] = entry[to[x]];                        // the first circle planet on the way from x
            depth[x] = depth[to[x]] + 1;                    // the steps to get there
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), answer = -1;
            if (depth[b] == 0) {                            // b is on a circle
                int e = entry[a], c = circle[b];
                if (circle[e] == c) answer = depth[a] + (place[b] - place[e] + length[c]) % length[c];
            } else if (depth[a] >= depth[b]) {              // b is on a tail: only one number is possible
                int steps = depth[a] - depth[b];
                if (climb(to, a, steps) == b) answer = steps;
            }
            out.append(answer).append('\n');
        }
        System.out.print(out);
    }

    static int climb(int[] to, int x, int steps) {
        while (steps-- > 0) x = to[x];
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · h)**, where h is the largest depth, so O(n + q · n) in the worst case. The preparation is linear. Case 1 is O(1). In case 2 a question walks up to h − 1 steps. In one line of 200,000 planets that lead to each other, h is 199,999, and random questions walk tens of thousands of steps each.

If all planets are on circles, or if the tails are short, this program is already fast.

#### Space complexity

**O(n)** for eight arrays.

#### The bridge to the next approach

> "Only one thing is still slow: where am I after s steps from a? That's exactly the question of Planets Queries I. There I stored jumps of length 1, 2, 4, 8. The number of steps is smaller than n here, so 18 rows are enough."

### Approach 3: Check the candidate with jumps (recommended)

#### What I say out loud

> "I keep the two cases and the five arrays. In the tail case, I replace the walk by binary jumps. The number of steps is depth of a minus depth of b. I write it in binary, and make one jump for each digit 1. Then I compare with b."

#### Intuition

**Binary lifting** in two sentences: `jump[j][x]` is the planet after 2^j steps, and each row comes from the row before by jumping twice. A number of steps is a sum of different powers of two, so a few jumps make any distance. The derivation is on the pages [[cses-company-queries-i|Company Queries I]] and [[cses-planets-queries-i|Planets Queries I]].

The whole decision for one question fits into one picture:

```mermaid title="One question a, b"
flowchart TD
    S{"is b on a circle?"}
    S -->|yes| C{"does a lead into this circle?"}
    S -->|no| D{"depth of a at least depth of b?"}
    C -->|yes| E["depth of a + way along the circle"]
    C -->|no| F["-1"]
    D -->|no| G["-1"]
    D -->|yes| H{"jump by the difference: is it b?"}
    H -->|yes| I["the difference"]
    H -->|no| J["-1"]
```

Notice that the jumps are used in only one of the boxes. The table does not measure a distance. It answers yes or no for a number that is already known.

**How many rows?** On a tail, the largest number of steps is below n ≤ 200,000. 2^17 = 131,072 is less than that, and 2^18 = 262,144 is more. So 18 digits are enough. In Planets Queries I it was 30, because k was given in the question.

#### Algorithm

1. Prepare `depth`, `entry`, `circle`, `place`, `length` as in Approach 2.
2. Build `jump` with 18 rows. Row 0 is `to`.
3. For b on a circle, use the formula.
4. For b on a tail and `depth[a] ≥ depth[b]`: let steps be the difference. For each j with a 1 at place j of steps, set x to `jump[j][x]`, starting from a. If x is b, the answer is steps, otherwise -1.

#### Why it is correct

The two cases and their conditions are the ones of Approach 2, and they were proved there. The only change is how the planet after `steps` steps is found. The table gives the same planet as the walk, since both make exactly `steps` steps along the only way.

**The 30-second version to say to the interviewer:**

> "Each part of the map is one circle with tails. If b is on the circle, a reaches it exactly if a leads into the same circle. The answer is the steps to the entry plus the way around, with a remainder. If b is on a tail, each step on a tail brings me one closer to the circle. So there's only one possible number of steps, the difference of the two distances. I jump that far with binary lifting and check whether I'm on b."

#### Dry run

The rows of the table that these questions use:

| x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| j = 0, 1 step | 6 | 5 | 2 | 8 | 7 | 8 | 3 | 5 | 3 | 11 | 10 | 10 |
| j = 1, 2 steps | 8 | 7 | 5 | 5 | 3 | 5 | 2 | 7 | 2 | 10 | 11 | 11 |

| Question | Case | Steps | Jumps | Result |
|---|---|---|---|---|
| `1 3` | circle | | | 3 + 2 = `5` |
| `7 5` | circle | | | 0 + 3 = `3` |
| `1 8` | tail | 3 − 1 = 2, binary 10 | j = 1: 1 → 8 | it is b: `2` |
| `4 6` | tail | 2 − 2 = 0 | none, x = 4 | not b: `-1` |
| `5 8` | tail | depth 0 < 1 | | `-1` |
| `10 2` | circle | | | other circle: `-1` |

And the fourth reason for -1, the question `1 4`: 3 − 2 = 1 step, jump j = 0 from 1 to 6. That is not 4, so the program prints `-1`.

#### Java code

```java title="Approach 3: check the candidate with jumps (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any tail

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1], incoming = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            to[x] = next(in);
            incoming[to[x]]++;
        }

        int[] removed = new int[n];                         // the tail planets, outer ones before inner ones
        int size = 0;
        for (int x = 1; x <= n; x++) if (incoming[x] == 0) removed[size++] = x;
        for (int i = 0; i < size; i++) {
            int y = to[removed[i]];
            if (--incoming[y] == 0) removed[size++] = y;
        }

        int[] circle = new int[n + 1], place = new int[n + 1], length = new int[n + 1];
        int[] entry = new int[n + 1], depth = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            if (incoming[x] == 0 || circle[x] != 0) continue;       // a tail planet, or a circle we know
            int count = 0, y = x;
            do {
                circle[y] = x;                              // the circle gets the name x
                place[y] = count++;
                entry[y] = y;
                y = to[y];
            } while (y != x);
            length[x] = count;
        }
        for (int i = size - 1; i >= 0; i--) {               // from the circle outwards
            int x = removed[i];
            entry[x] = entry[to[x]];                        // the first circle planet on the way from x
            depth[x] = depth[to[x]] + 1;                    // the steps to get there
        }

        int[][] jump = new int[LEVELS][];                   // jump[j][x] = the planet 2^j steps after x
        jump[0] = to;
        for (int j = 1; j < LEVELS; j++) {
            jump[j] = new int[n + 1];
            for (int x = 1; x <= n; x++) jump[j][x] = jump[j - 1][jump[j - 1][x]];
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), answer = -1;
            if (depth[b] == 0) {                            // b is on a circle
                int e = entry[a], c = circle[b];
                if (circle[e] == c) answer = depth[a] + (place[b] - place[e] + length[c]) % length[c];
            } else if (depth[a] >= depth[b]) {              // b is on a tail: only one number is possible
                int steps = depth[a] - depth[b], x = a;
                for (int j = 0; j < LEVELS; j++) if ((steps & (1 << j)) != 0) x = jump[j][x];
                if (x == b) answer = steps;
            }
            out.append(answer).append('\n');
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

**O((n + q) · log n).** The table has 17 · 200,000 = 3.4 million computed entries. The rest of the preparation is linear. A question looks at up to 18 binary digits, so all questions together need at most 3.6 million steps. At a rough 10^8 simple steps per second, this is far below one second.

#### Space complexity

**O(n · log n)**: 18 rows with 200,001 numbers of 4 bytes, about 14.4 MB, and seven more arrays with about 5.6 MB.

#### The bridge to the next approach

> "The table is the largest part, and it only answers yes or no: is b on the way from a to the circle? Turn this question around. Look from the circle outwards. The tails that enter at one circle planet form a tree with this planet as the root. b is on the way from a exactly if a is in the part of the tree behind b. If all planets behind b had consecutive numbers, that would be one comparison."

### Approach 4: Number the planets so that "behind b" is a block (fastest)

#### What I say out loud

> "I give the planets new numbers from 0 to n − 1. All planets whose way leads through x get one block of consecutive numbers, and x has the first number of its block. Then 'a comes through b' means: the number of a is in the block of b. The peeling order gives me the sizes of the blocks and also the numbers, without a search."

#### Intuition

On the page [[cses-subtree-queries|Subtree Queries]] the same trick is called an Euler tour: in the order of a depth-first search, each subtree is one block. Here I build such numbers without a search, from the sizes alone.

```text
behind[x] = how many planets come through x, x included

number     0    1    2    3    4    5    6    7    8    9   10   11
planet     2    3    9    5    8    6    1    4    7   10   12   11

block of 5                3-------------------7
block of 8                     4--------------7
block of 6                          5----6
```

Notice how the blocks lie inside each other: 1 comes through 6, 8 and 5, so the number 6 of planet 1 is in all three blocks. Planet 4 has the number 7. It is in the blocks of 8 and 5, but not in the block of 6.

**How are the numbers given out?** Each circle planet gets a block that is as large as its tree. It takes the first number itself. The rest is free for the planets that lead to it. Each of them takes a part of its own size from the front of the free rest, and does the same with its own block.

#### Algorithm

1. Prepare as before, but without the table.
2. Fill `behind` with 1. Go through `removed` from the start to the end, and add `behind[x]` to `behind[to[x]]`.
3. For each circle planet x: `first[x]` is the next unused number, and the next block starts `behind[x]` later. Set `free[x]` to `first[x] + 1`.
4. Go through `removed` from the end to the start. Planet x takes `first[x] = free[to[x]]`, and moves `free[to[x]]` on by `behind[x]`. Set `free[x]` to `first[x] + 1`.
5. For b on a circle, use the formula as before. For b on a tail: if `first[b] ≤ first[a] < first[b] + behind[b]`, the answer is `depth[a] - depth[b]`, otherwise -1.

#### Why it is correct

**The sizes:** when x is read in step 2, all planets that lead to x were removed earlier, so they have added their sizes already. `behind[x]` is complete.

**The blocks:** the planets that lead to x take separate parts of the free rest of the block of x. The rest has `behind[x] - 1` places, which is the sum of their sizes. So the parts fit exactly. By going outwards step by step, every planet whose way leads through x gets a number inside the block of x. All other planets get numbers outside, since blocks that are next to each other do not overlap.

**The question:** for b on a tail, "the number of a is in the block of b" means that the way of a leads through b (or a is b). Then the steps are the difference of the depths. This covers all reasons for -1 at once: another part, another tail, a on the circle, or b farther out than a.

#### Dry run

| Planet x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `behind[x]` | 1 | 1 | 2 | 1 | 5 | 2 | 1 | 4 | 1 | 2 | 1 | 1 |
| `first[x]` | 6 | 0 | 1 | 7 | 3 | 5 | 8 | 4 | 2 | 9 | 11 | 10 |

The questions with b on a circle use the formula, as in Approach 3: `5`, `3` and `-1`. The others:

| Question | Number of a | Block of b | Inside? | Answer |
|---|---|---|---|---|
| `1 8` | 6 | 4 to 7 | yes | 3 − 1 = `2` |
| `4 6` | 7 | 5 to 6 | no | `-1` |
| `5 8` | 3 | 4 to 7 | no | `-1` |
| `1 4` | 6 | 7 to 7 | no | `-1` |

#### Java code

```java title="Approach 4: number the planets in blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] to = new int[n + 1], incoming = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            to[x] = next(in);
            incoming[to[x]]++;
        }

        int[] removed = new int[n];                         // the tail planets, outer ones before inner ones
        int size = 0;
        for (int x = 1; x <= n; x++) if (incoming[x] == 0) removed[size++] = x;
        for (int i = 0; i < size; i++) {
            int y = to[removed[i]];
            if (--incoming[y] == 0) removed[size++] = y;
        }

        int[] circle = new int[n + 1], place = new int[n + 1], length = new int[n + 1];
        int[] entry = new int[n + 1], depth = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            if (incoming[x] == 0 || circle[x] != 0) continue;       // a tail planet, or a circle we know
            int count = 0, y = x;
            do {
                circle[y] = x;                              // the circle gets the name x
                place[y] = count++;
                entry[y] = y;
                y = to[y];
            } while (y != x);
            length[x] = count;
        }
        for (int i = size - 1; i >= 0; i--) {               // from the circle outwards
            int x = removed[i];
            entry[x] = entry[to[x]];                        // the first circle planet on the way from x
            depth[x] = depth[to[x]] + 1;                    // the steps to get there
        }

        int[] behind = new int[n + 1];                      // how many planets come through x, x included
        Arrays.fill(behind, 1);
        for (int i = 0; i < size; i++) behind[to[removed[i]]] += behind[removed[i]];

        // The block of x: the numbers first[x] to first[x] + behind[x] - 1. It contains the blocks behind x.
        int[] first = new int[n + 1], free = new int[n + 1];
        int start = 0;
        for (int x = 1; x <= n; x++) {
            if (depth[x] != 0) continue;
            first[x] = start;                               // the circle planets divide all numbers among them
            free[x] = start + 1;
            start += behind[x];
        }
        for (int i = size - 1; i >= 0; i--) {
            int x = removed[i], y = to[x];
            first[x] = free[y];                             // the next free part of the block of y
            free[y] += behind[x];
            free[x] = first[x] + 1;
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), answer = -1;
            if (depth[b] == 0) {                            // b is on a circle
                int e = entry[a], c = circle[b];
                if (circle[e] == c) answer = depth[a] + (place[b] - place[e] + length[c]) % length[c];
            } else if (first[b] <= first[a] && first[a] < first[b] + behind[b]) {
                answer = depth[a] - depth[b];               // b is on a tail, and a comes through b
            }
            out.append(answer).append('\n');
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

**O(n + q).** Each loop of the preparation passes over the planets once, and each question is a few comparisons and one remainder.

#### Space complexity

**O(n)**: eleven arrays, about 8.8 MB.

## 5. Comparison table

n = number of planets, q = number of questions, h = the largest number of steps from a planet to its circle, less than n. No approach depends on chance. The time columns differ where some maps are easier than others.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk until you see b | O(n + steps of all walks), n steps for each -1 | O(n + q · n) | O(n) |
| 2. Circle formula, walk on tails | O(n + q · h), fast if tails are short | O(n + q · n) | O(n) |
| 3. Circle formula, jumps on tails | O((n + q) · log n) | O((n + q) · log n) | O(n · log n), about 20 MB |
| 4. Circle formula, blocks | O(n + q) | O(n + q) | O(n), about 8.8 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk until you see b | A few lines, no cases | Up to n steps for one question | Very few questions, or as a reference in tests |
| 2. Circle formula, walk on tails | Contains all the thinking about cases | Long tails | Maps with short tails |
| 3. Circle formula, jumps on tails | Each part is a known tool; planets can be added at the outer ends | 18 numbers for each planet | The answer in an interview |
| 4. Circle formula, blocks | Linear, small memory, one comparison | The numbering needs its own proof | Very large inputs, or when you know Euler tours well |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The two cases are the heart of the problem, and the jumps are a tool that most interviewers know. You can explain and test the parts one after the other.

**Is it optimal?** Not in theory. Approach 4 is O(n + q). Any program has to read the n + q lines of numbers in the worst case, so linear is the best possible up to a constant factor. For these limits the difference is a few million steps.

**When another one is better in practice:** Approach 4 is better if memory or time is really tight, and its code is only a few lines longer. If you have used Euler tours before, it is a good first choice as well. But if you have to derive the numbering in the interview, the risk is larger than the gain.

**Where to stop:** after Approach 3. Say in two sentences how the table could be replaced by blocks.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the preparation first: count the arrows, peel off the tails, name the circles. After that, a planet with `incoming` 0 is a tail planet."

> "The reverse order of removal gives me depth and entry with one loop, because the next planet is always ready."

> "For a circle planet, the entry is the planet itself. So the formula also works if a is already on the circle."

> "In Java, the remainder of a negative number is negative. So I add the length before I take the remainder."

> "On a tail, I compute the only possible number of steps first, and then I check it."

### Testing out loud

**Example 1:** 2 and 3 form the circle, with the places 0 and 1. The planets 1, 4 and 5 have depth 1, with the entries 2, 3 and 2. `1 2` gives 1 + 0 = 1. `1 3` gives 1 + 1 = 2. For `1 4`, 4 is on a tail with the same depth. 0 steps from 1 is 1, not 4. It prints `1`, `2`, `-1`. Correct.

**A normal case, `1 3` in the big example:** 3 steps to the entry 5 at place 1, then 2 steps to place 3. It prints `5`. Correct.

**a = b:** `3 3` on the circle gives 0 + (3 − 3 + 4) mod 4 = 0. `9 9` on a tail makes 0 steps and is on 9. Both print `0`. Correct.

**Both directions on a circle:** `5 7` goes from place 1 to 2 and prints `1`. `7 5` gives (1 − 2 + 4) mod 4 and prints `3`. Together that is one full round of 4. Correct.

**From the circle to a tail, `5 8`:** depth 0 is less than 1. It prints `-1`. Correct.

**b farther out, or equally far:** `8 1` has the depths 1 and 3 and prints `-1`. `4 6` has twice the depth 2 and different planets, and prints `-1`. Correct.

**b nearer, but on another way, `1 4`:** one step from 1 leads to 6, not to 4. It prints `-1`. Correct.

**Different parts:** `10 2` compares the circles 10 and 2 and prints `-1`. `1 9`, with b on a tail of another entry, makes 3 − 1 = 2 steps to 8 and prints `-1`. For a tail in a really different part, `12 9` makes 0 steps, is on 12, and prints `-1`. Correct.

**One planet, `1 1` with the teleporter `1`:** the circle has the length 1, and 0 + (0 − 0 + 1) mod 1 = 0. It prints `0`. Correct.

**Official tests:** the site stores 7 of the CSES tests, with n up to 12. All four programs pass them. My own tests compare all pairs of 600 small random maps with a table of shortest ways, and use circles, lines, long tails with side planets and random maps with 200,000 planets. There I ran Approaches 1 and 2 only where their walks are short enough.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | One map, the reasons for -1, a = b |
| Direct walk | 2 min | Cost, and why n steps are enough |
| The cases | 10 min | Circle formula, one candidate on a tail |
| Code | 13 min | Preparation, table, questions |
| Test | 7 min | Both directions on a circle, two tails with the same depth |
| Challenges and follow-ups | 6 min | Remainder, the check, blocks |
| Reserve | 2 min | |

**Where the time should go:** into the cases, before you write code. The program has four small parts, and each one is easy if you know what it must deliver.

**If you get stuck:**

1. Solve only maps that are one circle. Then only the formula with the places is needed.
2. Then solve only maps where every walk ends in one loop, such as `1 1 2 2 3`. That is a company with bosses, and b must be a boss above a.
3. Now put both together: the split is whether b is on a circle. If time runs out, write the walk on the tails and say that jumps would replace it.

## 9. Interviewer challenges

### About the cases

#### You check only one number of steps for b on a tail. How can you be sure that no other number works?

**What they are testing:** the central argument of the solution.

**How to reason:** what happens to the distance to the circle in one step? How often can it have the value `depth[b]`?

**What I say:** "In each step on a tail the distance to the circle drops by one, and on the circle it stays 0. b has a distance larger than 0. So the walk from a has this distance at exactly one moment, or never. At any other moment I'm on a planet with another distance, and that can't be b."

**Nuance:** this is why b on a circle is a different case. All circle planets have the distance 0, so the distance says nothing about which one it is. There, the place on the circle does the work.

#### What if you leave out the comparison of the circles?

**What they are testing:** whether you know what each condition protects against.

**How to reason:** take two planets in different parts, and put their numbers into the formula.

**What I say:** "Then the formula mixes places from two circles. In my example, `10 2` would print 0, because both planets have the place 0 on their own circles. I tried it. The formula never complains, it only gives a wrong number."

**Nuance:** in the tail case no such comparison is needed. The jump gives a real planet in the part of a. If b is in another part, it can't be that planet.

### About the code

#### Why do you add the length before the remainder? The difference is smaller than the length anyway.

**What they are testing:** the behaviour of `%` in Java.

**How to reason:** what is -1 % 4 in Java?

**What I say:** "In Java it's -1, not 3. The sign follows the left number. If b comes before the entry in my numbering, the difference is negative. Adding the length once is enough, because the difference is larger than minus the length. `Math.floorMod` does the same in one call."

**Nuance:** the starting place of the numbering is arbitrary. So whether a test shows this mistake depends on where the circle was cut open. The CSES example does not show it.

#### You know a linear solution. Why do you give the one with the table?

**What they are testing:** judgement, and whether you understand both.

**How to reason:** compare the risk, the cost for these limits, and what changes easily.

**What I say:** "Both share the cases, which are the main work. The table is five lines that I can write without thinking, and I can explain them in one sentence. The blocks need a second argument about sizes. With 200,000 planets, the table costs 14 MB and a few million steps. If you want linear time, I replace the table by the blocks, and nothing else changes."

**Nuance:** there's also a difference in what they allow later. If a new planet is built that leads to an old one, it gets its 18 jumps, depth and entry at once. The block numbers would have to be made again.

## 10. Follow-up questions the interviewer might ask

**"How many planets can reach b?"**
If b is on a tail, it is `behind[b]` from Approach 4, with b itself included. If b is on a circle, every planet of its part can reach it. Add up `behind` over the circle once. O(n) preparation, O(1) for a question, O(n) space.

**"Each teleportation costs fuel, and the cost depends on the planet where you start it. How much fuel do I need?"**
The way is the same, and only the lengths change. Keep `depth` for the check, and store a second array with the fuel from x to its circle. On the circle, store the fuel from place 0 to each place, and the fuel for one round, instead of place and length. Use `long`. The time and space stay the same as before.

**"The teleporters work in both directions."**
Then the map is an undirected graph in which each part has at most one circle. If a and b have different entries on the same circle, the answer is both depths plus the shorter of the two ways around. If they have the same entry, it is a distance in a tree, as in [[cses-distance-queries|Distance Queries]]. O(log n) for a question, O(n · log n) space.

**"What if a planet can have many teleporters?"**
Then there is no single way forward, and none of this works. For a few questions, a breadth-first search from a finds the smallest number in O(n + m) for m teleporters. For many questions, even "can I reach b at all" is hard in general: see [[cses-reachability-queries|Reachability Queries]].

**"New planets are added, each with a teleporter to an existing planet."**
A new planet is always an outer end of a tail, because nobody leads to it yet. Its entry, depth and 18 jumps come from planets that are ready. O(log n) for each new planet and for each question, O(n · log n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the difference of the depths without the check.** If the comparison with b is left out, the CSES example prints `0` for `1 4` instead of `-1`, and `4 6` in the big example prints `0` as well (verified). The same distance does not mean the same planet.
- **Forgetting that parts are separate.** Without the comparison of the circles, `10 2` prints `0` instead of `-1` (verified).
- **Taking a itself as the start on the circle.** a can be on a tail. The formula needs the entry of a. With a in its place, `1 3` prints `-1` instead of `5`, because a tail planet has no circle name (verified).
- **Listing reasons for -1.** It is easy to forget one. Decide by the place of b, and state one exact condition for each case.

### Implementation mistakes

> [!MISTAKE] A negative remainder
> Without `+ length`, the circle 1 → 2 → 3 → 4 → 5 → 1 gives `-2` for the question `4 2` instead of `3`. In the big example, `7 5` prints `-1`, which looks like "not possible" and is easy to overlook (both verified). The CSES example still passes.

- **Only the lower border of a block.** With `first[b] ≤ first[a]` alone, `4 6` prints `0` instead of `-1` (verified).
- **Reading the removal order in the wrong direction.** Sizes go from the outside to the circle, so forwards. Depth, entry and block numbers go from the circle to the outside, so backwards.
- **A recursive search through the tails.** A tail can have almost 200,000 planets, and the call stack can overflow. The peeling order replaces the recursion.
- **`Scanner` and `println` for each answer.** 600,000 numbers and 200,000 lines are a lot for one second.

## 12. Pattern recognition

**The pattern:** a functional graph, split into a circle and trees. Questions about the circle use places and a remainder. Questions about the trees use depth and an ancestor test.

**Signals in the problem statement:**

- Each thing has exactly one next thing, and questions ask about two of them.
- "Is it possible to reach …", with -1 as an answer.
- Many questions on a map that does not change.
- Values that repeat after some time, with a beginning that does not repeat.

**Related problems in this list:**

- [[cses-planets-queries-i|Planets Queries I]]: the number of steps is given, and the planet is asked.
- [[cses-planets-cycles|Planets Cycles]]: circles and tails for every planet, and the peeling order.
- [[cses-company-queries-ii|Company Queries II]]: two people in a tree, and jumps to the same level.
- [[cses-subtree-queries|Subtree Queries]]: a subtree as a block of numbers.
- [[cses-round-trip-ii|Round Trip II]]: finding a circle when several arrows leave a node.

**Takeaway:** if a number can only decrease by one in each step, it tells you when something could happen. Then you have to check only one moment.

## 13. 60-second revision card

**Key insight:** if b is on a circle, the answer is a formula. If b is on a tail, the only candidate is `depth[a] - depth[b]`, and one check decides.

**Invariant:** each step on a tail makes the depth smaller by one, and each step on a circle raises the place by one, with the first place after the last one.

**Complexity:** O((n + q) · log n) time and O(n · log n) space with jumps. O(n + q) time and O(n) space with blocks.

**Code skeleton:**

```java title="Planets Queries II, compact"
import java.io.*;

public class Main {
    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in), size = 0;
        int[][] jump = new int[18][n + 1];
        int[] to = jump[0], incoming = new int[n + 1], removed = new int[n];
        for (int x = 1; x <= n; x++) incoming[to[x] = next(in)]++;
        for (int j = 1; j < 18; j++) for (int x = 1; x <= n; x++) jump[j][x] = jump[j - 1][jump[j - 1][x]];

        for (int x = 1; x <= n; x++) if (incoming[x] == 0) removed[size++] = x;
        for (int i = 0; i < size; i++) if (--incoming[to[removed[i]]] == 0) removed[size++] = to[removed[i]];
        int[] circle = new int[n + 1], place = new int[n + 1], length = new int[n + 1];
        int[] entry = new int[n + 1], depth = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            for (int y = x; incoming[y] != 0 && circle[y] == 0; y = to[y]) {
                circle[y] = x;
                place[y] = length[x]++;
                entry[y] = y;
            }
        }
        for (int i = size - 1; i >= 0; i--) {
            int x = removed[i];
            entry[x] = entry[to[x]];
            depth[x] = depth[to[x]] + 1;
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int a = next(in), b = next(in), e = entry[a], c = circle[b], answer = -1;
            if (c != 0) {                                   // b on a circle: tail of a, then around
                if (circle[e] == c) answer = depth[a] + (place[b] - place[e] + length[c]) % length[c];
            } else if (depth[a] >= depth[b]) {              // b on a tail: check the only candidate
                int x = a, steps = depth[a] - depth[b];
                for (int j = 0; j < 18; j++) if ((steps & (1 << j)) != 0) x = jump[j][x];
                if (x == b) answer = steps;
            }
            out.append(answer).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Compare the circles before you use the places.
- Add the length before `%`.
- Start on the circle at the entry of a, not at a.
- The same depth is not the same planet: check it.

**What to say in one breath:** "I peel off the tails, so I know for each planet the distance to its circle and where it enters, and for circle planets their place. If b is on a circle and a leads into the same one, the answer is the distance of a plus the way around. If b is on a tail, only the difference of the two distances is possible. I jump that far from a with a table of powers of two and check whether I'm on b. Everything else is -1."
