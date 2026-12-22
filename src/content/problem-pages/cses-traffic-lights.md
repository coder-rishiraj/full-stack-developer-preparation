---
problemId: cses-traffic-lights
title: Traffic Lights
source: cses
sourceUrl: https://cses.fi/problemset/task/1163
difficulty: medium
patterns: [sorting-searching, ordered-set, linked-list, offline-queries]
relatedLessons: [c1-treemap, a6-bst, a4-doubly-linked-lists, a8-union-find, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A street has the positions 0, 1, …, x. At first it has no traffic lights. Then n lights are put up, one after another, each at a new position strictly between 0 and x. After each light, print the length of the longest passage without traffic lights: the longest distance between two neighbouring stops, where the two ends of the street count as stops too.

This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 3`, then `3 6 2`
- Output: `5 3 3`
- Why: the light at 3 leaves passages of length 3 (from 0 to 3) and 5 (from 3 to 8). The light at 6 cuts the 5 into 3 and 2, so the longest is 3. The light at 2 cuts the passage from 0 to 3 into 2 and 1. The one from 3 to 6 still has length 3.

**Example 2** (an extra example)

- Input: `10 3`, then `5 2 7`
- Output: `5 5 3`
- Why: the first light makes two passages of length 5. The second light cuts one of them, but the other is still there. Only the third light cuts that one too.

**What the problem statement guarantees**

- 1 ≤ x ≤ 10^9, the length of the street.
- 1 ≤ n ≤ 2 · 10^5, the number of lights.
- 0 < p_i < x for every position, and all positions are different.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw the street of Example 2 on paper and put up the three lights. After each one, write down the lengths of **all** passages, not only the longest.
2. Which lengths disappear when a light goes up, and which are new?
3. Set a timer for 25 minutes and write a program, even a slow one.
4. Count its steps for n = 2 · 10^5, and check whether x = 10^9 is a problem for it.

> [!HINT] Hint 1: a small nudge
> A new light changes only one passage: the one it stands in. Everything else stays as it was. What do you need to know to find that passage, and what do you need to know to say which one is the longest now?

> [!HINT] Hint 2: the kind of tool you need
> You have two questions. "Which stops are directly left and right of position p?" and "What is the largest length at the moment?" Both are about order, and both collections change all the time. Java's sorted collections can answer each of them quickly. Two passages can have the same length.

> [!HINT] Hint 3: almost the whole plan
> Keep all stops, with 0 and x, in a `TreeSet`. Keep the lengths in a `TreeMap` from length to how many passages have it. For a light at p, get the neighbours with `lower(p)` and `higher(p)`. Lower the count of the old length, and remove it at 0. Add the two new lengths. The answer is `lastKey()`.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `5 3 3` for Example 1 and `5 5 3` for Example 2
- [ ] I can say how many lengths change with each light
- [ ] I know what my program does when the longest passage is cut
- [ ] My program does not need memory for every position of the street

## 3. Interview script: understand the problem (≈3 min)

**Me:** A street from 0 to x, and lights appear one by one. After each light, I report the longest passage. Is the length the distance between two lights, or the number of free positions between them?

**Interviewer:** Check it with the example.

**Me:** The street ends at 8, and the first light is at 3. The answer is 5, which is 8 − 3. The free positions after 3 would be 4, 5, 6, 7 and 8, also five. Hmm, that doesn't tell them apart. The second light is at 6. Between 3 and 6 the distance is 3, but there are only two free positions, 4 and 5. The answer is 3, so it's the distance.

**Interviewer:** Good. What about the ends of the street?

**Me:** They count like stops, since the passage from 3 to 8 ends at the end of the street. So I can treat 0 and x as two lights that are there from the beginning. Can a light stand on 0 or x?

**Interviewer:** No. And no position comes twice.

**Me:** Then every light has a stop on its left and one on its right, always. That saves special cases. The street can have a length of 10^9, but there are at most 200,000 lights. So I should store the lights, not the street.

**Interviewer:** What happens to the longest passage over time?

**Me:** It can only get shorter or stay the same, because a light only cuts. But when the longest one is cut, I need to know the second longest, and it may be anywhere on the street. That's the difficult part.

**Interviewer:** Must you answer immediately after each light?

**Me:** The statement gives all positions in advance, so I could also read everything first. I'll keep that in mind. It may allow a different order of work.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ x ≤ 10^9 | One array entry per position would be 1 GB even with one byte each. The memory limit is 512 MB. |
| 1 ≤ n ≤ 2 · 10^5 | Work proportional to n for each light is about 2 · 10^10 steps or more. O(n log n) is a few million. |
| 0 < p_i < x | Every light has a neighbour on both sides if 0 and x count as stops. It also means that x is at least 2. |
| All positions are different | Each light cuts a passage into two pieces of length at least 1. |
| Time limit 1 s, memory limit 512 MB | 200,000 numbers in and out: buffered input, one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The length is the distance between two stops | A passage from l to r has length r − l. |
| 0 and x count as stops | I store them from the beginning, and there are no special cases at the ends. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All answers are printed on one line, separated by spaces | The example shows it this way. |
| The program may read all lights before it prints the first answer | It is a file, not a conversation. One of my approaches needs this. |

### Edge cases I will keep in mind

- The smallest street: x = 2 and one light at 1.
- Two passages with the same longest length, and only one of them is cut.
- A light next to an end of the street.
- The longest passage is cut again and again.
- The longest passage never changes, because all lights are in the other part.
- x = 10^9 with few lights: large numbers, small n.

## 4. Think out loud: from first idea to best solution

> "The most direct way is to walk along the street after each light. With 10^9 positions that's hopeless. So I keep only the lights, in sorted order, and compare neighbours. Better, but still linear per light. Then I notice that a light changes only one passage. If I find it quickly, and if I can ask for the largest length quickly, I'm done: a sorted set for the stops and a sorted multiset for the lengths. In the end there is a second way, if I may read everything first: start with all lights and take them away in reverse."

All approaches use Example 2 for the dry run: x = 10, lights 5, 2, 7.

### Approach 1: Walk along the whole street (too slow, too much memory)

#### What I say out loud

> "One boolean per position says whether there is a light. After each light I walk from 0 to x, remember the last stop, and measure the distance at each new stop. It follows the statement. It costs n times x steps, and for x = 10^9 the array alone breaks the memory limit."

#### Intuition

This is what you would do on a real street: start at one end, walk to the other, and write down the longest stretch without a light.

#### Algorithm

1. Create a boolean array for the positions 0 to x.
2. For each light at p:
   - set the entry of p;
   - walk from 1 to x. At each light and at the end x, measure the distance to the previous stop, and keep the largest distance;
   - print it.

#### Why it is correct

- Each passage lies between two neighbouring stops. The walk meets all stops in order, so it measures every passage once.
- The walk starts with `last = 0`, and x is treated as a stop. So the first and the last passage are measured too.

#### Dry run

x = 10. `|` is a stop, `-` is one unit of the street.

```text
position      0  1  2  3  4  5  6  7  8  9  10

light at 5    |--------------|--------------|     5, 5         longest 5
light at 2    |-----|--------|--------------|     2, 3, 5      longest 5
light at 7    |-----|--------|-----|--------|     2, 3, 2, 3   longest 3
```

| Light | Stops met on the walk | Distances measured | Printed |
|---|---|---|---|
| 5 | 5, 10 | 5, 5 | 5 |
| 2 | 2, 5, 10 | 2, 3, 5 | 5 |
| 7 | 2, 5, 7, 10 | 2, 3, 2, 3 | 3 |

Each new light changes the picture in one place only. The walk measures everything again.

#### Java code

```java title="Approach 1: walk along the whole street (only for small x)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int x = nextInt(), n = nextInt();
        boolean[] light = new boolean[x + 1];        // one entry per position of the street
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            light[nextInt()] = true;
            out.append(walkStreet(light)).append(' ');
        }
        System.out.println(out);
    }

    /** Walks from 0 to x and returns the longest stretch between two stops. */
    static int walkStreet(boolean[] light) {
        int x = light.length - 1;
        int longest = 0, last = 0;                   // last = the previous stop, first the street's start
        for (int p = 1; p <= x; p++) {
            if (light[p] || p == x) {                // a light, or the end of the street
                longest = Math.max(longest, p - last);
                last = p;
            }
        }
        return longest;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · x)**: n walks of x steps. At the limits this is 2 · 10^5 · 10^9 = 2 · 10^14 steps, which is days, not seconds.

#### Space complexity

**O(x)**: one boolean per position. A Java `boolean[]` typically uses one byte per entry, so 1 GB at x = 10^9. That is over the limit of 512 MB, no matter how fast the walk is.

#### The bridge to the next approach

> "Almost all positions on the walk are empty. Between two stops nothing happens. So the empty positions carry no information, and I don't have to store them. If I keep only the stops, sorted by position, then neighbours in the list are neighbours on the street, and each difference is one passage."

### Approach 2: Sorted array of stops (too slow)

#### What I say out loud

> "I keep an array of all stops in sorted order, with 0 and x in it from the beginning. A new light is inserted at its place, and larger stops move one to the right. Then I compare all neighbours. Memory is fine now. The time is still linear for each light: up to n moves, and one comparison per passage, so about n squared."

#### Intuition

A passage is the difference between two neighbours in the sorted array. With i lights there are i + 1 passages, no matter how long the street is.

#### Algorithm

1. `stops = [0, x]`.
2. For each light at p:
   - move all stops larger than p one place to the right, and put p into the free place;
   - go through all neighbours and find the largest difference;
   - print it.

#### Why it is correct

- **Invariant:** the array contains 0, x and all lights so far, in sorted order. The insertion moves exactly the stops that are larger than p, so the order survives.
- In sorted order, no other stop lies between two neighbours. So the differences are exactly the lengths of all passages.

#### Dry run

| Light | Stops moved | Array after | Differences | Printed |
|---|---|---|---|---|
| 5 | 10 | 0, 5, 10 | 5, 5 | 5 |
| 2 | 5, 10 | 0, 2, 5, 10 | 2, 3, 5 | 5 |
| 7 | 10 | 0, 2, 5, 7, 10 | 2, 3, 2, 3 | 3 |

#### Java code

```java title="Approach 2: sorted array of stops, scan all gaps (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int x = nextInt(), n = nextInt();
        int[] stops = new int[n + 2];                // sorted: 0, the lights so far, x
        stops[1] = x;
        int size = 2;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            insertSorted(stops, size++, nextInt());
            out.append(scanGaps(stops, size)).append(' ');
        }
        System.out.println(out);
    }

    /** Inserts p into the sorted stops[0..size-1]: larger stops move one place to the right. */
    static void insertSorted(int[] stops, int size, int p) {
        int at = size;
        while (stops[at - 1] > p) {                  // stops[0] = 0 < p ends the loop
            stops[at] = stops[at - 1];
            at--;
        }
        stops[at] = p;
    }

    /** The largest difference between neighbours in stops[0..size-1]. */
    static int scanGaps(int[] stops, int size) {
        int longest = 0;
        for (int j = 1; j < size; j++) longest = Math.max(longest, stops[j] - stops[j - 1]);
        return longest;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²)**. After light number i, the scan looks at i + 1 differences. For n = 2 · 10^5 that adds up to 20,000,300,000, for every input. The insertion can cost the same again: with lights from right to left I counted 20,000,100,000 moves. By the rough guide of 10^8 simple steps per second, this takes minutes. Finding the place by binary search would not help, because the moves and the scan stay.

#### Space complexity

**O(n)**: n + 2 stops.

#### The bridge to the next approach

> "What really changes with one light? It stands in one passage, from l to r. This passage goes away, and two new ones appear: p − l and r − p. All the others stay. So per light, one length disappears and two are added. I need two things: find l and r quickly, and know the largest length at any time. Could I remember only the largest one? When it's cut, I need the next largest, and that can be any other passage. In Example 2 it's a second 5. So I have to keep all lengths, in an order that shows me the largest one."

### Approach 3: TreeSet of stops and TreeMap of lengths (recommended)

#### What I say out loud

> "Two sorted structures. A `TreeSet` holds the stops, with 0 and x from the beginning. For a light at p, `lower` and `higher` give me the stops on both sides. A `TreeMap` holds the lengths with counts, because several passages can have the same length. I take out the old length once, put in the two new ones, and `lastKey` is the answer. That's a constant number of O(log n) operations per light."

#### Intuition

**The first structure answers: which stops are next to p?**

A `TreeSet` is a set that keeps its elements in sorted order in a balanced [[a6-bst|binary search tree]]. (`TreeMap` is the same with a value for each key. See the [[c1-treemap|TreeMap lesson]].) It has four methods for neighbours:

| Method | Returns | In the set 0, 2, 5, 10 for 7 | For 5 |
|---|---|---|---|
| `lower(p)` | largest element < p | 5 | 2 |
| `floor(p)` | largest element ≤ p | 5 | 5 |
| `ceiling(p)` | smallest element ≥ p | 10 | 5 |
| `higher(p)` | smallest element > p | 10 | 10 |

As long as p is not in the set, `lower` and `floor` agree, and so do `higher` and `ceiling`. I use the strict ones, `lower` and `higher`. They mean "the neighbour" even if p is already in the set.

This is the tree before the light at 7 arrives:

```mermaid title="The stops 0, 2, 5, 10 before the light at 7"
flowchart TD
    A["5"] --> B["0"]
    A --> C["10"]
    B --> D["2"]
```

`lower(7)` starts at the top. 5 is smaller than 7, so it is a candidate, and only the right side can have something better. 10 is too large, and there is nothing to the left of it. The answer is 5. `higher(7)` walks the same way: 5 is too small, 10 is a candidate, and nothing lies between. (The 2 is the right child of 0. Neither search looks there.) Each search is one walk from the top to the bottom, O(log n) steps.

**The second structure answers: what is the longest length now?**

A `TreeMap` from length to count works as a **multiset**, a collection in which equal elements may appear several times. Its largest key, `lastKey()`, is the answer. Follow the lengths in Example 2:

```text
              stops               lengths (length: count)      lastKey
start         0 10                10:1                           10
light at 5    0 5 10              5:2                             5
light at 2    0 2 5 10            2:1  3:1  5:1                   5
light at 7    0 2 5 7 10          2:2  3:2                        3
```

In the third line, one 5 was cut and one 5 is left. The count goes from 2 to 1, and 5 is still the largest key. Without counts, the 5 would have disappeared.

#### Algorithm

1. `stops = {0, x}`, `gaps = {x: 1}`.
2. For each light at p:
   - `left = stops.lower(p)`, `right = stops.higher(p)`, and add p to `stops`;
   - lower the count of `right - left` by 1, and remove the key at 0;
   - add 1 to the counts of `p - left` and `right - p`;
   - print `gaps.lastKey()`.

#### Why it is correct

**Invariant:** `stops` contains 0, x and all lights so far. `gaps` contains the length of every passage between neighbouring stops, with the right counts.

- At the start there is one passage of length x.
- `lower(p)` and `higher(p)` never return `null`, because 0 < p < x and both ends are in the set.
- There is no stop between `left` and `right` except the new one. So exactly one passage is cut, and the code replaces its length by the two pieces. All other passages are untouched.
- The largest key of `gaps` is therefore the length of the longest passage. The map is never empty, because the two new lengths were added a moment ago.

**The 20-second version to say to the interviewer:**

> "Each light cuts exactly one passage. The sorted set gives me its two ends. In a sorted map with counts, I remove the old length once and add the two pieces. The map then has the lengths of all passages again, so its largest key is the answer. It's O(log n) per light and doesn't depend on the length of the street."

#### Dry run

| Light p | left | right | Old length, removed once | New lengths | gaps after | Printed |
|---|---|---|---|---|---|---|
| 5 | 0 | 10 | 10 (count 1, key removed) | 5 and 5 | 5:2 | 5 |
| 2 | 0 | 5 | 5 (count 2 becomes 1) | 2 and 3 | 2:1, 3:1, 5:1 | 5 |
| 7 | 5 | 10 | 5 (count 1, key removed) | 2 and 3 | 2:2, 3:2 | 3 |

#### Java code

```java title="Approach 3: TreeSet of stops, TreeMap of lengths (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeMap;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int x = nextInt(), n = nextInt();
        TreeSet<Integer> stops = new TreeSet<>();             // both ends of the street and all lights
        stops.add(0);
        stops.add(x);
        TreeMap<Integer, Integer> gaps = new TreeMap<>();     // length -> how many gaps have it
        gaps.put(x, 1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int p = nextInt();
            int left = stops.lower(p), right = stops.higher(p);   // never null: 0 < p < x
            stops.add(p);
            int count = gaps.get(right - left);               // the gap that contains p is split
            if (count == 1) gaps.remove(right - left);
            else gaps.put(right - left, count - 1);
            gaps.merge(p - left, 1, Integer::sum);
            gaps.merge(right - p, 1, Integer::sum);
            out.append(gaps.lastKey()).append(' ');           // the longest gap
        }
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)** in the worst case. Each light needs `lower`, `higher` and `add` on the set, and `get`, `remove` or `put`, two `merge` calls and `lastKey` on the map. That is a fixed number of walks, each O(log n) in a balanced tree. For n = 2 · 10^5 I counted between 19.0 and 21.2 million comparisons on three inputs: lights from left to right, from right to left, and at random positions. By the rough guide of 10^8 simple steps per second this fits, although steps in a tree are slower than steps in an array.

#### Space complexity

**O(n)**: up to n + 2 stops, each an object of several dozen bytes. The map of lengths stays small. All lengths together add up to x ≤ 10^9, so there can be at most 44,720 **different** lengths, since 1 + 2 + … + 44,721 is already more than 10^9.

#### The bridge to the next approach

> "This answers each light as it arrives, and it's fast enough. The part that costs effort is the longest length: it goes down, and then I need the next largest. What if it could only go up? Then one variable would do. Lengths go up when lights are taken away. And I know all lights in advance. So I could start with the finished street and play the film backwards."

### Approach 4: Remove the lights in reverse order (fastest, needs all lights in advance)

#### What I say out loud

> "I read all lights and sort them by position. With all lights in place, one pass gives the longest passage, which is the last answer. Then I remove the lights, the last one first. Removing a light joins its two passages into one, and the longest is the maximum of the old value and the joined one. The neighbours come from a doubly linked list, so each removal is O(1). Only the sorting costs n log n."

#### Intuition

Working on questions in a different order than they were asked, because all of them are known, is called **offline** processing. Answering each one as it comes is called **online**. The union-find lesson uses the same trick for deleted edges ([[a8-dynamic-connectivity|Dynamic Connectivity Patterns]]).

Read this picture from top to bottom. It is Example 2 backwards:

```text
position           0  1  2  3  4  5  6  7  8  9  10   longest

all lights         |-----|--------|-----|--------|    3   = answer 3
take 7 away        |-----|--------|--------------|    5   = answer 2
take 2 away        |--------------|--------------|    5   = answer 1
take 5 away        |-----------------------------|    10  (not printed)
```

In this direction, passages only join. A joined passage is longer than both of its parts. So the maximum never falls, and nobody asks for the second largest.

**Who are the neighbours now?** When 7 goes away, 5 and 10 become neighbours. In a sorted array they are not next to each other. So each stop stores the index of its previous and its next standing stop. Removing a stop connects its two neighbours with each other, as in a [[a4-doubly-linked-lists|doubly linked list]]:

```text
slot               0      1      2      3      4
stop               0      2      5      7      10

all lights         0 <--> 2 <--> 5 <--> 7 <--> 10
remove slot 3      0 <--> 2 <--> 5 <---------> 10    next[2]=4, prev[4]=2
remove slot 1      0 <---------> 5 <---------> 10    next[0]=2, prev[2]=0
```

A linked list is bad at finding a position, but nothing has to be found here. All stops were sorted once, and each light knows its slot.

#### Algorithm

1. Sort the lights by position, but remember the number of each light. `stop[0] = 0`, `stop[n + 1] = x`, and the lights are in the slots 1 to n. `slot[i]` is the slot of light i.
2. Link each slot to the slot before and after it. `longest` = the largest difference of neighbours.
3. For i from n − 1 down to 0:
   - `answer[i] = longest`;
   - `before` and `after` are the neighbours of `slot[i]`. Link them to each other;
   - `longest = max(longest, stop[after] - stop[before])`.
4. Print the answers from first to last.

**How to remember the number while sorting.** The position and the number are packed into one `long`: the position in the high bits, the number in the low 18 bits. 2^18 is 262,144, which is more than 2 · 10^5. Comparing two such values compares the positions first. So a plain sort of `long`s is enough, without objects and without a comparator.

#### Why it is correct

**Invariant:** at the start of the round for i, exactly the lights 0 to i are standing, the links connect neighbouring standing stops, and `longest` is the longest passage of this street.

- At the start of the round for n − 1, all lights stand, and `longest` was computed from all neighbours.
- `answer[i]` is written while the lights 0 to i stand. That is the street after light i was put up, so it is the right answer.
- Removing light i replaces two passages by one, and this one is at least as long as each of them. All others stay the same. So the new maximum is the larger of the old maximum and the joined passage. If the old maximum was one of the two parts, the joined one is larger anyway.
- The slots 0 and n + 1 are never removed. So every light has a neighbour on both sides.

#### Dry run

Slots 0 to 4 hold the stops 0, 2, 5, 7, 10. At first the longest passage is 3.

| i | Position | answer[i] | Neighbours | Joined length | longest after |
|---|---|---|---|---|---|
| 2 | 7 | 3 | 5 and 10 | 5 | 5 |
| 1 | 2 | 5 | 0 and 5 | 5 | 5 |
| 0 | 5 | 5 | 0 and 10 | 10 | 10 |

Printed from first to last: `5 5 3`. The 10 at the end is the empty street, and nobody asks for it.

#### Java code

```java title="Approach 4: remove the lights in reverse with a linked list"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int x = nextInt(), n = nextInt();
        long[] byPosition = new long[n];             // position in the high bits, light number in the low
        for (int i = 0; i < n; i++) byPosition[i] = (long) nextInt() << 18 | i;   // i < 2^18
        Arrays.sort(byPosition);

        int[] stop = new int[n + 2];                 // stop[0] = 0, then the lights by position, then x
        int[] slot = new int[n];                     // slot[i] = where light number i stands in stop
        stop[n + 1] = x;
        for (int s = 1; s <= n; s++) {
            stop[s] = (int) (byPosition[s - 1] >> 18);
            slot[(int) (byPosition[s - 1] & 0x3FFFF)] = s;
        }
        int[] prev = new int[n + 2], next = new int[n + 2];   // the neighbours that still stand
        int longest = 0;
        for (int s = 1; s <= n + 1; s++) {
            prev[s] = s - 1;
            next[s - 1] = s;
            longest = Math.max(longest, stop[s] - stop[s - 1]);
        }

        int[] answer = new int[n];
        for (int i = n - 1; i >= 0; i--) {
            answer[i] = longest;                     // lights 0..i are standing
            int before = prev[slot[i]], after = next[slot[i]];
            next[before] = after;                    // take light i away: its two gaps become one
            prev[after] = before;
            longest = Math.max(longest, stop[after] - stop[before]);
        }
        StringBuilder out = new StringBuilder();
        for (int a : answer) out.append(a).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)** for sorting, and then **O(n)** for everything else: each removal is a few array accesses. That `Arrays.sort` on a `long[]` also needs only O(n log n) in bad cases is a property of the current OpenJDK implementation (it changes its method when the quicksort goes badly), not a promise of the documentation for every version.

At n = 2 · 10^5, sorting is a few million steps, and the backward pass is about 200,000 rounds.

#### Space complexity

**O(n)**: one `long` array and five `int` arrays of about n entries, together less than 6 MB. There are no objects per light.

## 5. Comparison table

n is the number of lights, x the length of the street.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along the street | O(n · x) | O(n · x), 2 · 10^14 steps | O(x), 1 GB at x = 10^9 |
| 2. Sorted array of stops | O(n²) | O(n²), 2 · 10^10 gap checks | O(n) |
| 3. TreeSet and TreeMap | O(n log n) | O(n log n) | O(n), as objects |
| 4. Remove in reverse | O(n log n) | O(n log n), only for the sort | O(n), plain arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along the street | Follows the statement | Depends on x, breaks the memory limit | Tiny streets, and as a reference for tests |
| 2. Sorted array of stops | Little memory, easy to check | Linear work for each light | A few thousand lights |
| 3. TreeSet and TreeMap | Answers at once, follows the story, can be extended | Counts to maintain, tree objects | The answer to give |
| 4. Remove in reverse | One maximum instead of a multiset, plain arrays | Needs all lights before the first answer | When all lights are known and speed matters |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, although Approach 4 does less work. There are three reasons:

- It follows the problem: a light arrives, one passage is cut, print the longest. Each line of code has a sentence in the statement behind it.
- It works online. If the interviewer says "now the lights arrive live", nothing has to change.
- Both are O(n log n), and both fit the limits.

**When Approach 4 is better:** when all lights are known and n is much larger, or when memory is tight. It is also a strong second answer. Mention it when Approach 3 is written: "If I may read everything first, I can go backwards and need no multiset."

**Is it optimal?** All n lights must be read, so Ω(n) is a lower bound. Both solutions are a factor of log n above it. For the usual comparison-based tools I know nothing better, but I have no proof at hand that the logarithm is needed.

**Where to stop:** after Approach 3 and one or two sentences about Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "I put 0 and x into the set first. Then `lower` and `higher` always find something, and I can store the results in `int`s."

> "First I ask for the neighbours, then I add p. With the strict methods the order would not matter, but this way it's easier to follow."

> "The old length is `right - left`. I lower its count, and at zero the key has to go, because `lastKey` only looks at keys."

> "Two `merge` calls for the two pieces. If they are equal, the count goes up by two, which is right."

### Testing out loud

**Example 1 (normal case):** x = 8, lights 3, 6, 2.

| p | left | right | Old length | gaps after | Printed |
|---|---|---|---|---|---|
| 3 | 0 | 8 | 8 | 3:1, 5:1 | 5 |
| 6 | 3 | 8 | 5 | 2:1, 3:2 | 3 |
| 2 | 0 | 3 | 3 | 1:1, 2:2, 3:1 | 3 |

At p = 2, one of two passages of length 3 is cut. The other one keeps the answer at 3.

**The smallest street:** x = 2, light at 1. The 2 is replaced by 1 and 1, so gaps is 1:2. Prints `1`.

**Two equal longest passages:** Example 2 in section 4. A second one: x = 4, lights 2, 1, 3. The maps are 2:2, then 1:2 2:1, then 1:4. Prints `2 2 1`.

**Lights next to the ends:** x = 6, lights 1 and 5. First 1:1 5:1, then the 5 is cut into 4 and 1, which gives 1:2 4:1. Prints `5 4`.

**The longest passage is cut every time:** x = 10, lights 1, 2, 3, 4, 5. The passage on the right goes from 10 to 9, 8, 7, 6 and 5. Prints `9 8 7 6 5`.

**The longest passage never changes after the first light:** x = 10, lights 5, 4, 3, 2, 1. The right half keeps its length of 5. Prints `5 5 5 5 5`.

**A long street:** x = 10^9, lights 1 and 500,000,000. The lengths are 1 and 999,999,999, then 1, 499,999,999 and 500,000,000. Prints `999999999 500000000`. All values are at most 10^9 and fit in an `int`.

**Official tests:** all four approaches print the expected output on the 5 official CSES tests stored with this site. Those are small (x = 10). The largest sizes are covered by the page's own tests, for Approaches 3 and 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Distance or free positions, the ends of the street |
| Slow versions | 4 min | Why x must not appear in the running time |
| What changes per light | 5 min | One length out, two in |
| Two sorted structures | 7 min | Neighbours, and the largest length with counts |
| Code | 8 min | About 20 lines |
| Test | 6 min | Example 1, two equal longest passages, x = 2 |
| Follow-ups | 11 min | The backward solution, removing lights |

Use the time in the middle to say what each structure is responsible for. Many candidates find the set of stops and then get stuck with the maximum. If that happens, say what you have: "I can find the passage that is cut. I still need the largest length after one is removed." Then list structures that know a maximum: a sorted map with counts, or a heap that ignores outdated entries. If you mix up `lower` and `floor`, write a set of three numbers on the board and ask for a neighbour.

## 9. Interviewer challenges

### About the longest passage

#### Why isn't one variable for the maximum enough? It never grows.

**What they are testing:** whether you see why removal makes a maximum hard.

**How to reason:** look at the moment when the longest passage is cut, and ask what comes next.

**What I say:** "It never grows, but when it falls I don't know how far. In my second example the longest is 5, and there are two of them. If I cut one and set the maximum to the larger piece, I get 3. The right answer is still 5, because of the other half. The next largest can be anywhere, so I need all lengths."

**Nuance:** in the other direction one variable is enough. When lights are removed, passages only grow, so the maximum never falls. That is the idea of the backward solution.

#### Could you use a heap instead of the TreeMap?

**What they are testing:** whether you know what a heap can't do, and how to work around it.

**How to reason:** a heap shows the maximum, but it can't remove an element from the middle.

**What I say:** "Yes, with a trick. I store each passage as left end, right end and length. When a passage is cut, I leave it in the heap. Before I read the maximum, I check whether the top is still valid: the next stop after its left end must be its right end. If not, I throw it away. Every entry is thrown away at most once, so it's O(n log n) in total."

**Nuance:** this is called lazy deletion. The heap can hold up to 2n + 1 entries, while the map holds each length once.

### About the structures

#### What if the TreeMap had no counts, only the lengths?

**What they are testing:** the difference between a set and a multiset.

**How to reason:** find the smallest case with two equal lengths.

**What I say:** "Then two passages of length 5 would be one entry. The first cut removes it, and the other passage is forgotten. In the CSES example this gives 2 instead of 3 for the last light. In my second example it's worse: the third light wants to remove a 5 that is no longer there."

**Nuance:** a `TreeSet` of passages, ordered by length and then by left end, would also work. Then every element is different, and no counts are needed.

#### Is the backward solution allowed if the lights arrive over the network?

**What they are testing:** whether you know the price of offline processing.

**How to reason:** ask when the first answer can be printed.

**What I say:** "No. It starts with the last light, so it can't print anything before it has seen all of them. If someone waits for the answer after each light, I need the version with the two trees."

**Nuance:** on CSES, input and output are files, so nobody notices the difference.

## 10. Follow-up questions the interviewer might ask

**"Lights can also be removed."**
With the two trees, removing a light is the reverse step: find its neighbours with `lower` and `higher`, take out the two lengths, add the joined one. O(log n) per change. The backward solution no longer fits, because passages both grow and shrink.

**"Print where the longest passage is, not only its length."**
Use a `TreeSet` of passages ordered by length and then by left end. The last element is the answer, or the one you agreed on for ties. O(log n) per light.

**"Tell me the longest passage inside a part of the street, from a to b."**
This is a range question. A segment tree over the sorted positions can store for each part its first light, its last light and its longest gap. O(log n) per question and per light, if all positions are known in advance.

**"What is the shortest passage after each light?"**
Easier: a cut only creates shorter pieces, so the minimum never grows. One variable is enough: `min(shortest, p - left, right - p)`. The set of stops is still needed. O(log n) per light.

**"The same position may be announced twice."**
Check `stops.add(p)`: it returns `false` if p is already there. Then print the old answer again. Without this check, the program would look for the length between the two neighbours of p, and that passage no longer exists: x = 8 with the lights 3, 3 crashes.

**"The street is a circle."**
The first light creates one passage around the whole circle, and there are no ends. For the neighbours, wrap around: if `lower` is `null`, use `last()`, and if `higher` is `null`, use `first()`. O(log n) per light.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Remembering only the longest length.** If the longest passage is cut and the program goes on with the larger piece, Example 2 prints `5 3 3` instead of `5 5 3`, and Example 1 prints `5 3 2` instead of `5 3 3` (verified).
- **Storing the street instead of the lights.** The street has up to 10^9 positions.
- **Thinking that a light changes many passages.** It changes one. This observation is what makes the fast solution possible.

### Implementation mistakes

> [!MISTAKE] Removing a length completely although two passages have it
> Calling `gaps.remove(right - left)` without looking at the count forgets the other passage. Example 1 prints `5 3 2` instead of `5 3 3`. Example 2 crashes at the third light, because the count of 5 is `null` (both verified).

- **Not removing the old length.** The first length, x, stays in the map forever. Example 1 prints `8 8 8` (verified).
- **Forgetting 0 or x in the set.** Without x, `higher` returns `null` for the first light, and the program crashes (verified).
- **Adding p first and then using `floor` and `ceiling`.** Both return p itself. The old length is then 0, which is not in the map, and the program crashes (verified).
- **In the backward version, writing the answer after the removal.** All answers belong to the street with one light less. Example 1 prints `8 5 3` instead of `5 3 3` (verified).
- **In the backward version, using the slots next to a light as its neighbours.** `slot - 1` and `slot + 1` may already be removed. Both examples still pass. For x = 10 and the lights 3, 6, 5, 4, 9 the program prints `4 4 4 4 3` instead of `7 4 4 4 3` (verified).
- **In the backward version, packing with `int`.** `nextInt() << 18` overflows from position 8192 on. Both examples pass. x = 20000 with the lights 10000 and 5000 prints `26384 15000` instead of `10000 10000` (verified).

## 12. Pattern recognition

**The pattern:** points cut a line into pieces, and you are asked about the pieces after every cut. A sorted set finds the piece that changes, and a sorted multiset knows the largest one. If everything is known in advance, run the time backwards, and cutting becomes joining.

**Signals in the problem statement:**

- "One after another", "after each addition".
- A very long line with comparatively few points on it.
- A maximum over a collection from which elements are also removed.
- All changes are in the input before the first answer is needed: think of the reverse order.

**Related problems in this list:**

- [[cses-concert-tickets|Concert Tickets]]: a multiset with counts, and the nearest element below a value.
- [[cses-towers|Towers]]: the nearest element above a value.
- [[cses-josephus-problem-ii|Josephus Problem II]]: elements disappear from an ordered collection, and the next one must be found by its position.
- [[cses-room-allocation|Room Allocation]]: things arrive over time, and a sorted structure or a heap knows the next one.

**Takeaway:** ask what one step really changes. If it is a constant number of elements, keep them in structures that can find, add and remove quickly. If removing is the hard part, try the reverse order.

## 13. 60-second revision card

**Key insight:** a light at p cuts exactly one passage, the one between its two neighbouring stops. One length goes, two come.

**Invariant:** the set holds 0, x and all lights. The map holds the length of every passage, with counts. The largest key is the answer.

**Complexity:** O(n log n) time, O(n) space, independent of x. Backwards with a linked list: O(n log n) for sorting, then O(1) per light.

**Code skeleton:**

```java title="Traffic Lights, sorted set of stops and multiset of lengths"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeMap;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int x = nextInt(), n = nextInt();
        TreeSet<Integer> stops = new TreeSet<>();
        TreeMap<Integer, Integer> gaps = new TreeMap<>();
        stops.add(0);
        stops.add(x);
        gaps.put(x, 1);
        StringBuilder out = new StringBuilder();
        while (n-- > 0) {
            int p = nextInt(), left = stops.lower(p), right = stops.higher(p);
            stops.add(p);
            if (gaps.merge(right - left, -1, Integer::sum) == 0) gaps.remove(right - left);
            gaps.merge(p - left, 1, Integer::sum);
            gaps.merge(right - p, 1, Integer::sum);
            out.append(gaps.lastKey()).append(' ');
        }
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- Put 0 and x into the set at the start.
- Equal lengths need counts. Remove the key only at 0.
- `lower` and `higher` are the strict neighbours.
- The longest can stay the same after a cut.

**What to say in one breath:** "I keep all stops, with both ends of the street, in a sorted set, and all passage lengths in a sorted map with counts. A new light finds its neighbours with `lower` and `higher`, removes the old length once and adds the two pieces. The largest key is the answer, in O(log n) per light. If all lights are known in advance, I can remove them in reverse order instead, and then one running maximum is enough."
