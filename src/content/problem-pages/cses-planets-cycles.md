---
problemId: cses-planets-cycles
title: Planets Cycles
source: cses
sourceUrl: https://cses.fi/problemset/task/1751
difficulty: medium
patterns: [graphs, functional-graph, cycle-detection, topological-order]
relatedLessons: [a8-cycle-detection, a4-cycle-detection, a8-topological-sorting, a8-graph-representation, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n planets with the numbers 1 to n. Each planet has one teleporter that always leads to the same planet, possibly to the planet itself. You start on a planet and use the teleporters one after the other. You stop as soon as you arrive on a planet where you have been before. The start planet counts as visited. How many teleportations was that? Print this number for every possible start planet.

**Example 1** (the CSES example)

- Input: `5`, then the teleporters of 1 to 5: `2 4 3 1 4`
- Output: `3 3 1 3 4`
- Why: from 1 you travel to 2, 4, 1. The third teleportation leads to a planet you know. From 3 the first one leads back to 3. From 5 you travel to 4, 1, 2, 4, and that is four.

**Example 2** (an extra example)

- Input: `4`, then the teleporters `2 3 4 4`
- Output: `4 3 2 1`
- Why: all ways end on planet 4, and one more teleportation from 4 leads to 4 again.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- The teleporter t_i of planet i satisfies 1 ≤ t_i ≤ n, and t_i = i is possible.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct solution is a few lines long. Most of the work is to see what it repeats.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw the nine planets with the teleporters `4 7 4 6 5 2 6 2 8`. Use one arrow for each teleporter.
3. Find the answer for each planet with your finger. For which planets are the answers the same? Why?
4. Write the direct solution. Which map with 200,000 planets is the worst for it?
5. Write a solution that handles this map, and test it with the nine planets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You know the answer for planet 6, and the teleporter of planet 4 leads to 6. You also know that nobody comes back from 6 to 4. What is the answer for 4?

> [!HINT] Hint 2: the kind of tool you need
> There are two kinds of planets. Some lie on a circle, and all planets of one circle have the same answer. The others lead into a circle, and their answer is one more than the answer of the next planet. Store every answer that you find.

> [!HINT] Hint 3: almost the whole plan
> Walk from each planet that has no answer yet, and write down the planets in a list. Stop at a planet that you have seen before, in this walk or an older one. If it has no answer yet, it is on your list, and the list from there to the end is a circle: give all of them its length. What is left at the front of the list is a way into something known. Go through it from the back to the front, and add 1 each time.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 3 3 1 3 4
- [ ] The nine planets give 5 3 5 4 1 3 3 4 5
- [ ] A planet that leads to itself gives 1, not 0
- [ ] One circle of 200,000 planets is fast enough
- [ ] One long way of 200,000 planets into a single loop is fast enough and does not crash

## 3. Interview script: understand the problem (≈4 min)

**Me:** I'd like to be sure what is counted. Do I count planets or teleportations?

**Interviewer:** Teleportations, including the last one, which brings you to a planet you know.

**Me:** So for a planet that leads to itself, the answer is 1. Let me look at both numbers: if I make s teleportations, I stand on s + 1 planets, one after the other. The last one is a repetition, and all others are different. So s is also the number of different planets that I visit. That's a nice way to check my answers.

**Interviewer:** Right.

**Me:** I'll draw an example with nine planets: `4 7 4 6 5 2 6 2 8`.

```mermaid title="The example map: circles 6, 2, 7 and 5"
flowchart LR
    N1((1)) --> N4((4))
    N3((3)) --> N4
    N4 --> N6((6))
    N9((9)) --> N8((8)) --> N2((2))
    N6 --> N2 --> N7((7)) --> N6
    N5((5)) --> N5
```

**Me:** From 1, I travel to 4, 6, 2, 7, 6. That's 5. From 9, I travel to 8, 2, 7, 6, 2. That's also 5, but the planet that comes twice is 2 this time, not 6. So the repeated planet depends on where I enter the circle.

**Interviewer:** And what doesn't depend on it?

**Me:** The length of the round. From 6, 2 or 7 the answer is 3, wherever I start on the circle. From outside, I need some steps to reach the circle, and then one full round. For 1: two steps to 6, and then 3.

**Interviewer:** How many planets can lie outside the circles?

**Me:** Almost all of them, if all planets form one long way that ends in a loop. And also none: then the map is only circles. I have to be fast in both cases.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A walk can have n steps. n walks from n planets would be up to 4 · 10^10 steps. I need a constant number of steps for each planet. |
| 1 ≤ t_i ≤ n | There is always a next planet. So every walk repeats a planet after at most n teleportations. |
| t_i = i is possible | A circle can have the length 1. The answer is 1 there. |
| Time limit 1 s | O(n) or O(n log n). |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The last teleportation counts | The answer is the steps to the circle plus the length of the circle, without a minus 1. |
| The start planet counts as visited | From a circle planet, I stop when I am back at the start. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The n answers are printed on one line, separated by spaces | The example does it this way. A space at the end does not matter to the usual judge. |

### Edge cases I will keep in mind

- One planet: the teleporter is `1`, and the answer is 1.
- Every planet leads to itself: all answers are 1.
- One circle with all planets: all answers are n.
- One long way into a loop: the answers are 1, 2, 3, …, n.
- Two ways that join before they reach the circle, or enter it at different planets.

## 4. Think out loud: from first idea to best solution

> "I can walk from each planet and mark what I visit. That costs up to n steps for each planet. The walks overlap heavily, because there is only one way forward. First I'll use that all planets of a circle share one answer. Then I'll use that a planet outside has the answer of the next planet plus 1. With both, each planet is visited a constant number of times."

A map with exactly one arrow out of each planet is a **functional graph**. [[cses-planets-queries-i|Planets Queries I]] introduces it with a picture. In short: each connected part has exactly one circle (a **cycle**), and all other planets form **tails** that lead into it. Tails can join, but no arrow leads from a circle back to a tail.

On that page, you had to jump k steps, and the shape was not important. Here there is no k. The question is about the shape itself: how far is the circle, and how long is it?

### Approach 1: Walk from every planet with marks (too slow)

#### What I say out loud

> "For each start planet I walk and mark the planets. When I come to a marked planet, I stop and print the number of steps. The marks must not mix between walks. So I don't mark with true, but with the number of the start planet."

#### Intuition

This is the problem as it is written. The only question is how to clear the marks. If I cleared an array with n places before each walk, that alone would cost n² steps. A mark that carries the number of its walk never has to be cleared: old marks have other numbers.

```text
walk from 2        2 -> 7 -> 6 -> 2             seenBy of 2, 7, 6 becomes 2
walk from 3        3 -> 4 -> 6 -> 2 -> 7 -> 6

at 6 for the first time     seenBy[6] = 2    from an older walk: go on
at 6 for the second time    seenBy[6] = 3    from this walk: stop, 5 steps
```

#### Algorithm

1. `seenBy[x]` is the start planet of the last walk that visited x, or 0.
2. For each start: walk from it as long as `seenBy[x]` is not the start. Set `seenBy[x]` to the start, count 1, and go to `to[x]`.
3. Print the count.

#### Why it is correct

A planet has the mark `start` if and only if this walk has visited it. So the loop ends at the first planet that comes twice. The counter grows by one for each arrow that is used, so it is the number of teleportations. The loop ends, because there are only n planets to mark.

#### Dry run

The example map. The last column is the planet where the loop finds its own mark.

| Start | Planets that get the mark | Steps | Stops on |
|---|---|---|---|
| 1 | 1, 4, 6, 2, 7 | 5 | 6 |
| 2 | 2, 7, 6 | 3 | 2 |
| 3 | 3, 4, 6, 2, 7 | 5 | 6 |
| 4 | 4, 6, 2, 7 | 4 | 6 |
| 5 | 5 | 1 | 5 |
| 6 | 6, 2, 7 | 3 | 6 |
| 7 | 7, 6, 2 | 3 | 7 |
| 8 | 8, 2, 7, 6 | 4 | 2 |
| 9 | 9, 8, 2, 7, 6 | 5 | 2 |

It prints `5 3 5 4 1 3 3 4 5`. Together these are 33 steps for 9 planets. The three planets 6, 2, 7 are marked again and again.

#### Java code

```java title="Approach 1: walk from every planet with marks (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] to = new int[n + 1];                          // to[x] = where the teleporter of x leads
        for (int x = 1; x <= n; x++) to[x] = next(in);

        int[] seenBy = new int[n + 1];                      // seenBy[x] = the last walk that visited x
        StringBuilder out = new StringBuilder();
        for (int start = 1; start <= n; start++) out.append(walk(to, start, seenBy)).append(' ');
        System.out.println(out);
    }

    /** How many teleportations until a planet comes for the second time. */
    static int walk(int[] to, int start, int[] seenBy) {
        int steps = 0;
        for (int x = start; seenBy[x] != start; x = to[x]) {
            seenBy[x] = start;                              // the mark of this walk
            steps++;
        }
        return steps;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads up to 200,001 numbers quickly, and one `StringBuilder` collects the answers. `Scanner` and a separate print for each number are much slower.

#### Time complexity

**O(the sum of all answers)**, which is O(n²) in the worst case. In one circle with n planets, every answer is n. For n = 200,000 that is 4 · 10^10 steps, or more than six minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n)** for the teleporters and the marks. The output is not counted.

#### The bridge to the next approach

> "In one big circle, I compute the same number n times. All planets of a circle visit the same planets, so they have the same answer. It's enough to go around once and write the length on each planet of the circle. Then a planet outside has to walk only until it meets a planet with a length."

### Approach 2: Measure the circles once (too slow for long tails)

#### What I say out loud

> "First I find each circle and write its length on its planets. Then, for each planet, I walk until I see a length. The answer is the number of steps so far plus the length."

#### Intuition

How do I find each circle only once? I walk from each planet, but I stop at **any** marked planet, also at one from an older walk. The mark tells me which case it is.

```text
walk from 1     1 -> 4 -> 6 -> 2 -> 7 -> 6      6 has the mark 1: my own
                                                a new circle, and 6 is on it

walk from 3     3 -> 4                          4 has the mark 1: old
                                                nothing new behind 4

walk from 5     5 -> 5                          5 has the mark 5: my own
                                                a new circle of length 1
```

After this first part, the lengths are written down:

```text
planet    1  2  3  4  5  6  7  8  9
length    .  3  .  .  1  3  3  .  .         . = not on a circle
```

#### Algorithm

1. For each start: walk while the planet has no mark, and mark it with the start.
2. If the planet where the walk stops has the mark of this walk, it is on a new circle. Go around once to count, and once more to write the length on each of its planets.
3. For each planet x: walk until a planet with a length, and count the steps. The answer is this count plus the length.

#### Why it is correct

**Each circle is found:** take the first walk that enters the circle. No planet of the circle has a mark at this time. So the walk goes around and stops where it entered, on its own mark.

**Nothing else is taken for a circle:** if a walk stops on its own mark, it has left this planet and come back to it. So the planet is on a circle. If the mark is old, everything behind this planet was visited by an older walk, and a circle there has its length already.

**The answers:** from a tail planet, the steps to the circle visit new planets. Then one full round follows, until the entry planet comes for the second time. That is tail plus length. A circle planet has a tail of 0 steps.

#### Dry run

First part:

| Start | New marks | Stops on | Mark there | What happens |
|---|---|---|---|---|
| 1 | 1, 4, 6, 2, 7 | 6 | 1, own | new circle 6, 2, 7: length 3 |
| 2 | | 2 | 1, old | nothing |
| 3 | 3 | 4 | 1, old | nothing |
| 4 | | 4 | 1, old | nothing |
| 5 | 5 | 5 | 5, own | new circle 5: length 1 |
| 6 | | 6 | 1, old | nothing |
| 7 | | 7 | 1, old | nothing |
| 8 | 8 | 2 | 1, old | nothing |
| 9 | 9 | 8 | 8, old | nothing |

Second part:

| Planet | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|
| Steps to the circle | 2 | 0 | 2 | 1 | 0 | 0 | 0 | 1 | 2 |
| Circle is reached on | 6 | 2 | 6 | 6 | 5 | 6 | 7 | 2 | 2 |
| Length | 3 | 3 | 3 | 3 | 1 | 3 | 3 | 3 | 3 |
| Answer | 5 | 3 | 5 | 4 | 1 | 3 | 3 | 4 | 5 |

#### Java code

```java title="Approach 2: measure the circles once (only for small tails)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] to = new int[n + 1];                          // to[x] = where the teleporter of x leads
        for (int x = 1; x <= n; x++) to[x] = next(in);

        int[] length = new int[n + 1];                      // circle length for circle planets, 0 for tail planets
        int[] seenBy = new int[n + 1];
        for (int start = 1; start <= n; start++) {
            int x = start;
            while (seenBy[x] == 0) {                        // stop at a planet of this or an older walk
                seenBy[x] = start;
                x = to[x];
            }
            if (seenBy[x] == start) markCircle(to, x, length);      // this walk came back to itself: a new circle
        }

        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= n; x++) out.append(toCircle(to, x, length)).append(' ');
        System.out.println(out);
    }

    /** Goes around once to count the planets of the circle, and once more to write the number down. */
    static void markCircle(int[] to, int first, int[] length) {
        int count = 1;
        for (int x = to[first]; x != first; x = to[x]) count++;
        length[first] = count;
        for (int x = to[first]; x != first; x = to[x]) length[x] = count;
    }

    /** The steps to the circle, plus one round. */
    static int toCircle(int[] to, int x, int[] length) {
        int tail = 0;
        while (length[x] == 0) {
            x = to[x];
            tail++;
        }
        return tail + length[x];
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + the sum of all tail lengths)**, which is O(n²) in the worst case. The first part is linear: each planet gets one mark, and each circle is walked twice more. The second part is the problem. In one long way into a loop, the tails are 0, 1, 2, …, n − 1 steps long. For n = 200,000 these are 19,999,900,000 steps, more than three minutes at the rough rate from above.

A single big circle is no problem any more: all tails are 0.

#### Space complexity

**O(n)** for three arrays.

#### The bridge to the next approach

> "Now the tails repeat work. Planet 9 walks to 8 and then takes the way of 8. If the answer for 8 is known, the answer for 9 is one more. So I want the tails from the circle outwards. But the arrows lead inwards. How can I get the other direction? My walk from 1 already gives me the list 1, 4, 6, 2, 7. If I keep it and read it backwards, I come from the circle to the outside."

### Approach 3: Read each walk backwards (recommended)

#### What I say out loud

> "I walk from each planet without an answer and keep the walk in a list. I stop at the first planet that has been visited before. If it has no answer yet, it's on my list, and the end of the list is a new circle. All its planets get the length. Then I go backwards through the rest of the list, and each planet gets the answer of the next planet plus 1."

#### Intuition

The list of a walk can end in two ways.

```text
case 1: the walk runs into itself             walk from 1

place     1   2 | 3   4   5
planet    1   4 | 6   2   7   -> 6, which is at place 3
          tail  | circle, length 5 - 3 + 1 = 3
answer    5 < 4 | 3   3   3
          <-----  backwards, plus 1 each time


case 2: the walk runs into an older walk      walk from 9, after 8 is known

place     1
planet    9   -> 8, which has the answer 4
answer    5
```

Both cases end in the same way: there is a planet with a known answer, and a tail in front of it. So the code needs only one loop for the tail.

Why may I add 1? The planet x is on a tail, so nothing that comes after x ever leads back to x. All planets that y = `to[x]` visits are different from x. So x visits the same planets as y, and also x itself: one more.

For a circle planet this is wrong. There, `to[x]` visits x too, and both visit the same planets. That is why the circle must be handled first, as a whole.

#### Algorithm

1. `place[x]` is the place of x in the walk that visited it, starting at 1. 0 means not visited. `answer[x]` is 0 as long as it is not known.
2. For each start: walk while `place[x]` is 0. Write x to the end of `path` and store its place.
3. The walk stops on a planet x. If `answer[x]` is 0, x is on this walk. The planets from `place[x]` to the end of the path form a circle. Take them off the path, and give each one the length `size - place[x] + 1`.
4. Take the rest of the path off from the end. The first one gets `answer[x] + 1`, the next one `answer[x] + 2`, and so on.
5. Print all answers.

#### Why it is correct

**Invariant:** before each new start, every visited planet has its final answer, and every other planet has `place` 0 and answer 0.

- The walk stops on a visited planet x. If x was visited by an older walk, it has an answer by the invariant. If `answer[x]` is 0, it must be on the current walk. So the test in step 3 separates the two cases.
- In the second case, the walk went from x along the path and came back to x. So the planets from x to the end of the path are exactly the circle. Each of them needs one full round, which is the length.
- Now x has the right answer in both cases, and the rest of the path leads to x. These planets are not on a circle, because the walk has left them and the only circle on their way does not contain them. So each one has one more than the next.
- At the end the path is empty, and all planets of the walk have answers. The invariant holds again.

**The 25-second version to say to the interviewer:**

> "Each part of the map has one circle, and tails that lead into it. A planet on a circle has the length as its answer. A planet on a tail has the answer of the next planet plus 1. I walk from each unvisited planet and keep the path. If the walk hits its own path, I've found a circle and fill it in. Then I unwind the rest of the path backwards and add 1 each time. Every planet is on one path only, so it's linear."

#### Dry run

Only the starts 1, 3, 5, 8, 9 have something to do. For the starts 2, 4, 6, 7 the planet is already visited, so the path stays empty.

| Start | `path` | Stops on | `answer` there | Circle | Tail, backwards |
|---|---|---|---|---|---|
| 1 | 1, 4, 6, 2, 7 | 6, at place 3 | 0, so on this path | places 3 to 5: 6, 2, 7 get 3 | 4 gets 4, then 1 gets 5 |
| 3 | 3 | 4 | 4 | none | 3 gets 5 |
| 5 | 5 | 5, at place 1 | 0, so on this path | place 1: 5 gets 1 | none |
| 8 | 8 | 2 | 3 | none | 8 gets 4 |
| 9 | 9 | 8 | 4 | none | 9 gets 5 |

The array `answer` for the planets 1 to 9 after each of these starts:

```text
start 1     5  3  .  4  .  3  3  .  .
start 3     5  3  5  4  .  3  3  .  .
start 5     5  3  5  4  1  3  3  .  .
start 8     5  3  5  4  1  3  3  4  .
start 9     5  3  5  4  1  3  3  4  5            . = 0, not known
```

It prints `5 3 5 4 1 3 3 4 5`.

#### Java code

```java title="Approach 3: read each walk backwards (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] to = new int[n + 1];                          // to[x] = where the teleporter of x leads
        for (int x = 1; x <= n; x++) to[x] = next(in);

        int[] answer = new int[n + 1];                      // 0 = not known yet
        int[] place = new int[n + 1];                       // place in the walk that visited x, 0 = not visited
        int[] path = new int[n + 1];                        // path[1..size] = the planets of the current walk
        for (int start = 1; start <= n; start++) {
            int size = 0, x = start;
            while (place[x] == 0) {
                path[++size] = x;
                place[x] = size;
                x = to[x];
            }
            if (answer[x] == 0) {                           // x is on this walk: path[place[x]..size] is a circle
                int first = place[x], length = size - first + 1;
                while (size >= first) answer[path[size--]] = length;
            }
            int steps = answer[x];                          // the rest of the walk is a tail that ends at x
            while (size > 0) answer[path[size--]] = ++steps;
        }

        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= n; x++) out.append(answer[x]).append(' ');
        System.out.println(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

There is no recursion. The rule "answer of the next planet plus 1" invites a recursive method, but a tail can have almost 200,000 planets. A recursion that deep can overflow the call stack of Java. The array `path` does the same job.

#### Time complexity

**O(n).** Each planet is put on a path once, because after that its `place` is not 0. It is taken off once. For each start there are a few more steps. Together that is well under 10^7 simple steps for n = 200,000.

#### Space complexity

**O(n)**: four arrays with n + 1 numbers, about 3.2 MB.

#### The bridge to the alternative

> "This is optimal in time. The one thing that needs care is that both cases, own path and older walk, are handled in one loop. If I find that hard to keep in my head, I can split the work: first separate the tails from the circles, then compute. For that I look at the arrows that come in."

### Alternative: Peel off the tails first

#### What I say out loud

> "A planet that no arrow leads to can't be on a circle. I remove it. Then maybe another planet has lost its last incoming arrow, and I remove that one too. What stays are the circles. I measure them. Then I go through the removed planets in reverse order and add 1 each time."

#### Intuition

This is the idea of **[[a8-topological-sorting|topological sorting]]** by counting incoming arrows: take away what nobody leads to, again and again. In a map with circles it gets stuck, and it gets stuck exactly at the circles.

```text
planet             1  2  3  4  5  6  7  8  9
arrows coming in   0  2  0  2  1  2  1  1  0

no arrow comes in:   1, 3, 9
remove 1             4 has 1 arrow left
remove 3             4 has 0 arrows left: next in line
remove 9             8 has 0 arrows left: next in line
remove 4             6 has 1 arrow left, from 7
remove 8             2 has 1 arrow left, from 6

order of removal     1  3  9  4  8
what stays           6 -> 2 -> 7 -> 6      5 -> 5
```

Notice that a planet is always removed after all planets that lead to it. Read backwards, the order starts next to the circles and goes outwards.

#### Algorithm

1. Count the incoming arrows of each planet. Put all planets with 0 into the list `removed`.
2. Go through the list. For each planet, take one arrow away from the next planet. If this one has 0 left, add it to the end of the list.
3. Planets that still have an incoming arrow are on circles. Go around each circle, and write the length on its planets.
4. Go through `removed` from the end to the start: `answer[x] = answer[to[x]] + 1`.

#### Why it is correct

A circle planet is never removed: its incoming arrow from the circle stays as long as the planet before it stays, and nobody on the circle can be the first to go. A tail planet is removed at some point. Ways that lead to it start on planets without incoming arrows, and these are removed one after the other.

`to[x]` is either on a circle, so it has an answer after step 3. Or it is a tail planet, and then it was removed after x. In the reverse order it comes before x. In both cases its answer is ready.

#### Dry run

The list `removed` is 1, 3, 9, 4, 8, as in the picture. After that, 2, 6 and 7 get 3, and 5 gets 1.

| Step, backwards | x | `to[x]` | Its answer | `answer[x]` |
|---|---|---|---|---|
| 1 | 8 | 2 | 3 | 4 |
| 2 | 4 | 6 | 3 | 4 |
| 3 | 9 | 8 | 4 | 5 |
| 4 | 3 | 4 | 4 | 5 |
| 5 | 1 | 4 | 4 | 5 |

It prints `5 3 5 4 1 3 3 4 5`.

#### Java code

```java title="Alternative: peel off the tails first"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in);
        int[] to = new int[n + 1], incoming = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            to[x] = next(in);
            incoming[to[x]]++;
        }

        int[] removed = new int[n];                         // the tail planets in the order of removal
        int size = 0;
        for (int x = 1; x <= n; x++) if (incoming[x] == 0) removed[size++] = x;
        for (int i = 0; i < size; i++) {
            int y = to[removed[i]];
            if (--incoming[y] == 0) removed[size++] = y;    // y has lost its last arrow
        }

        int[] answer = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            if (incoming[x] == 0 || answer[x] != 0) continue;       // a tail planet, or a circle we know
            int length = 1;
            for (int y = to[x]; y != x; y = to[y]) length++;
            answer[x] = length;
            for (int y = to[x]; y != x; y = to[y]) answer[y] = length;
        }
        for (int i = size - 1; i >= 0; i--) {               // backwards: to[x] is finished before x
            int x = removed[i];
            answer[x] = answer[to[x]] + 1;
        }

        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= n; x++) out.append(answer[x]).append(' ');
        System.out.println(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).** Each tail planet is added to the list once and read twice. Each circle is walked twice.

#### Space complexity

**O(n)**: four arrays with about n numbers.

## 5. Comparison table

n = number of planets. No approach depends on chance. The time columns differ where some maps are easier than others.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk from every planet | O(sum of all answers), fast if they are small | O(n²), for one big circle | O(n) |
| 2. Measure the circles once | O(n + sum of all tails) | O(n²), for one long tail | O(n) |
| 3. Read each walk backwards | O(n) | O(n) | O(n) |
| Alternative: peel off the tails | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk from every planet | A few lines, follows the statement | Repeats every circle and every tail | Small n, or as a reference in tests |
| 2. Measure the circles once | Shows the formula tail plus length | Long tails are still walked again and again | As a step in the explanation |
| 3. Read each walk backwards | One pass, one path, linear | The test "own path or older walk" needs an explanation | The answer in an interview |
| Alternative: peel off the tails | Two separate, easy parts; gives an order of the tail planets | Needs the count of incoming arrows, and a bit more code | When later work also needs the tails in order, as in Planets Queries II |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has one array for the path, one for the places and one for the answers.

**Is it optimal?** Yes, up to a constant factor. There are n answers to print, and in the worst case a program must read essentially every teleporter. So no solution can be faster than linear.

**When another one is better in practice:** the peeling is as fast, and some people find it easier to explain, because circles and tails never mix. If you know topological sorting well, take it. It also gives an order in which all tail planets can be processed, and other problems need that.

**Where to stop:** at O(n). Saving one of the arrays is not worth the risk.

## 7. Interview script: code it and test it

### What I say while coding

> "`answer` 0 means not known. That's safe, because every real answer is at least 1."

> "The places start at 1, so 0 is free for not visited. That's why I write `++size` before the array access."

> "The loop has one condition, `place[x] == 0`. It stops at my own path and at older walks. After the loop I ask which one it was: no answer yet means my own path."

> "The circle takes its planets off the path. What is left is a tail, or nothing."

> "The two loops at the end both count `size` down to 0, so the path is empty for the next start."

### Testing out loud

**Example 1:** the walk from 1 is 1, 2, 4 and stops on 1, at place 1. The circle has the length 3 − 1 + 1 = 3, so 1, 2 and 4 get 3. From 3: the path is 3, and the circle has the length 1. From 5: it stops on 4 with the answer 3, so 5 gets 4. It prints `3 3 1 3 4`. Correct.

**A normal case, the nine planets:** a tail of two planets, a circle of three, a loop, and two later walks. It prints `5 3 5 4 1 3 3 4 5`. Correct.

**One planet, `1`:** the path is 1, and the walk stops on 1 at place 1. The length is 1 − 1 + 1 = 1. It prints `1`. Correct.

**Every planet leads to itself, `1 2 3 4`:** four paths with one planet each. It prints `1 1 1 1`. Correct.

**One circle, `2 3 4 5 1`:** one path with five planets that stops at place 1. It prints `5 5 5 5 5`. Correct.

**A long way into a loop, `1 1 2 3 4`:** planet 1 gets 1. Then 2 stops on 1 and gets 2, 3 gets 3, and so on. It prints `1 2 3 4 5`. In the other direction, `2 3 4 4`, the first path has all four planets. The circle is only place 4, and the tail is filled backwards: 2, 3, 4. It prints `4 3 2 1`. Correct.

**Ways that join, and different entries, `2 1 1 2`:** the circle is 1, 2. Planet 3 enters at 1 and planet 4 at 2. It prints `2 2 3 3`. In the nine planets, the ways of 1 and 3 join on 4. Correct.

**Official tests:** the site stores 7 of the CSES tests, with n up to 10. All four programs pass them. The large cases come from my own tests: one circle, one long tail, stars, pairs, many small parts and random maps with 200,000 planets. There I ran Approaches 1 and 2 only on maps where their walks are short enough.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | What is counted, loops, one map by hand |
| Direct solution | 5 min | Marks with numbers, the sum of all answers as cost |
| The idea | 9 min | Same answer on a circle, plus 1 on a tail, path backwards |
| Code | 8 min | Approach 3 |
| Test | 6 min | CSES example, loop, both directions of a line |
| Challenges and follow-ups | 11 min | Why not recursion, why the test is right, other questions about circles |
| Reserve | 2 min | |

**Where the time should go:** into the moment when the walk stops. There are two cases. Draw both before you write code.

**If you get stuck:**

1. Write the answers next to the planets in your drawing. Then look at one arrow at a time and compare the two numbers. They are equal, or they differ by 1.
2. If the case distinction is unclear, solve only maps without tails, and then only maps whose circles are known. Put both parts together afterwards.
3. If the results are wrong, test `2 3 4 4` and `1 1 2 3 4`. They have the same shape, but the walks meet it from different ends.

## 9. Interviewer challenges

### About the walk

#### When the walk stops on x and `answer[x]` is 0, how do you know that x is on the current path?

**What they are testing:** whether you can state the invariant.

**How to reason:** which planets have a place but no answer? When does a planet get its answer?

**What I say:** "At the end of each start, every planet of the path has an answer. So when a new walk begins, 'visited' and 'has an answer' mean the same. Only the planets of the current walk are visited without an answer. If I stop on a planet without one, it's from this walk."

**Nuance:** this is the same as the three colours in the search for a circle in any directed graph: not visited, on the current path, finished. [[a8-cycle-detection|The lesson on cycle detection]] shows them. Here `place` and `answer` together play the role of the colours.

#### The answer for a tail planet is recursive. Why don't you write it that way?

**What they are testing:** whether you think about the depth, and about the circle.

**How to reason:** what stops the recursion? How many calls are open at the same time?

**What I say:** "Two things speak against it. First, on a circle the rule never ends, so I'd need the circles beforehand. Second, a tail can have almost 200,000 planets, and each one would be an open call. That can overflow the stack in Java. The path array is the same as the call stack, but it's on the heap, and I can cut the circle off its end."

**Nuance:** how deep a recursion may go depends on the JVM, its settings and the size of each call. A thread with a larger stack is a common trick in contests. In an interview, an array is the safer answer.

### About the cost

#### For each of the n starts, there's a loop inside a loop inside a loop. Why is that O(n)?

**What they are testing:** counting total work instead of multiplying loops.

**How to reason:** how often can one planet go through each inner loop, over all starts together?

**What I say:** "I count per planet, not per start. A planet enters the path only if its place is 0, and then the place is set. So it enters once. It leaves once, either in the circle loop or in the tail loop. So all inner loops together make at most 2n rounds, and the outer loop makes n."

**Nuance:** this kind of argument is called amortized analysis. One start can cost n steps, but then the others cost almost nothing.

#### Could you use the slow and fast pointer method to avoid the marks?

**What they are testing:** whether you know the method and its limits.

**How to reason:** what does the method find for one start? What would you have to repeat?

**What I say:** "For one start planet, yes. It finds the tail and the circle length with a few variables and O(tail + length) steps. But I need the answer for all n starts. Without storing anything on the planets, each start walks again, and that's O(n²) for one big circle. The marks are what makes it linear."

**Nuance:** for a single start with an enormous number of planets, where the next one is computed and not stored, slow and fast is the right tool. [[a4-cycle-detection|The lesson on cycles in lists]] explains it, and [[nc-find-the-duplicate-number|Find the Duplicate Number]] uses it.

## 10. Follow-up questions the interviewer might ask

**"Print the planet that comes twice, instead of the number of steps."**
For a circle planet it is the planet itself. For a tail planet it is the same as for the next planet. So replace "plus 1" by "copy". O(n) time and space.

**"Where am I after k teleportations?"**
That needs jumps of length 1, 2, 4, 8, … or the place on the circle with a remainder. See [[cses-planets-queries-i|Planets Queries I]]: O((n + q) · log k) time for q questions, O(n · log k) space.

**"How many planets must close their teleporter so that no walk goes on for ever?"**
Exactly one on each circle. So count the circles: that is the number of times the code enters the branch for a new circle. O(n) time and space.

**"The teleporters are built one after the other. Say after each one whether it closes a circle."**
A new arrow from x to y closes a circle if y already leads to x. Since x had no arrow before, x is the end of its way. Keep the connected parts with union-find: the arrow closes a circle exactly if x and y are in the same part already. Almost constant time for each arrow, O(n) space. The idea of joining parts is explained in [[cses-road-construction|Road Construction]].

**"Each planet can have several teleporters. How many planets can I reach?"**
Then there is more than one way forward, and the rule plus 1 breaks: two ways can meet again, and shared planets would be counted twice. Planets that can reach each other can be joined into one group. But no known method solves the counting for all planets in linear time. With bit sets it takes about n · m / 64 steps for m arrows, and n² / 64 words of memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking every visited planet for a circle.** If the test `answer[x] == 0` is replaced by "the path is not empty", a walk that meets an older one is also treated as a circle. The CSES example still comes out right by luck. The nine planets give `1` for planet 9 instead of `5` (verified).
- **Filling the tail from the front.** The planet next to the circle must get the smallest number. If the path is read from its start, the nine planets give `4 3 6 5 …` instead of `5 3 5 4 …` (verified). The CSES example has only a tail of one planet, so it does not show the mistake.
- **Giving all planets of a part the length of the circle.** Tail planets need more steps. The nine planets then give `3` for planet 1 instead of `5` (verified).

### Implementation mistakes

> [!MISTAKE] Marks from old walks
> If Approach 1 marks with "visited" and does not separate the walks, only the first walk of each part is right. The CSES example prints `3 0 1 0 1` instead of `3 3 1 3 4` (verified). Mark with the number of the start planet, or keep the answers as Approach 3 does.

- **Length without the plus 1.** `size - place[x]` counts the steps between two places, not the planets. The CSES example prints `2 2 0 2 3` (verified). A loop with the answer 0 is the sign for this mistake.
- **Peeling, but reading the order forwards.** In the alternative, `answer[to[x]]` is then not ready. The nine planets give `1 3 1 4 1 3 3 4 1` (verified).
- **Clearing an array for every start.** n times n is 4 · 10^10 steps, even on an easy map.
- **Recursion along the tail.** A long tail can overflow the call stack.

## 12. Pattern recognition

**The pattern:** a functional graph, split into circles and tails. Circle planets share one value, and tail planets get theirs from the next planet.

**Signals in the problem statement:**

- Each thing points to exactly one thing, and self-pointing is allowed.
- "Until you reach a … that you have already visited."
- The answer is asked for every start, and the walks overlap.
- A value of x that depends only on the value of the next one.

**Related problems in this list:**

- [[cses-planets-queries-i|Planets Queries I]]: the same map, with a given number of steps.
- [[cses-planets-queries-ii|Planets Queries II]]: circles and tails again, now for the way between two planets.
- [[cses-round-trip-ii|Round Trip II]]: find one circle when several arrows can leave a node.
- [[nc-find-the-duplicate-number|Find the Duplicate Number]]: one start only, and no memory for marks.
- [[cses-course-schedule|Course Schedule]]: removing nodes without incoming arrows, as in the alternative.

**Takeaway:** in a map with one arrow out of each node, solve the circles first. Then every other node is one step away from a solved one, if you go through them in the right order.

## 13. 60-second revision card

**Key insight:** a circle planet has the length of its circle as the answer. A tail planet has the answer of the next planet plus 1.

**Invariant:** between two starts, a planet is visited exactly if it has its final answer.

**Complexity:** O(n) time and O(n) space. Each planet enters the path once and leaves it once.

**Code skeleton:**

```java title="Planets Cycles, compact"
import java.io.*;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] to = new int[n + 1], answer = new int[n + 1], place = new int[n + 1], path = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            in.nextToken();
            to[x] = (int) in.nval;
        }
        for (int start = 1; start <= n; start++) {
            int size = 0, x = start;
            for (; place[x] == 0; x = to[x]) {
                path[++size] = x;
                place[x] = size;
            }
            if (answer[x] == 0) {                           // a new circle
                int first = place[x], length = size - first + 1;
                while (size >= first) answer[path[size--]] = length;
            }
            int steps = answer[x];                          // then the tail, backwards
            while (size > 0) answer[path[size--]] = ++steps;
        }
        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= n; x++) out.append(answer[x]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Stop at any visited planet, and then ask whether it is on this path.
- The circle length is `size - place[x] + 1`.
- Read the tail backwards.
- No recursion: a tail can have 200,000 planets.

**What to say in one breath:** "From each unvisited planet I walk and keep the path until I hit a visited planet. If that planet has no answer yet, it's on my path, and from there to the end is a circle whose planets all get its length. The rest of the path is a tail. I go through it backwards and add 1 each time. Every planet is on one path, so it's linear."
