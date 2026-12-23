---
problemId: cses-mail-delivery
title: Mail Delivery
source: cses
sourceUrl: https://cses.fi/problemset/task/1691
difficulty: medium
patterns: [graphs, euler-circuit, hierholzer, stack]
relatedLessons: [a8-euler-path, a8-graph-representation, a8-connected-components, a5-stack, a6-dfs, a8-bridges]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A city has n crossings and m streets. Every street joins two crossings and can be walked in both directions. The post office is at crossing 1.

Find a route that starts at the post office, walks through every street exactly once, and ends at the post office again. Print the crossings in the order in which you visit them. If there is no such route, print `IMPOSSIBLE`. If several routes are right, any of them is accepted.

**Example 1** (the CSES example)

- Input: `6 8`, then the streets `1 2`, `1 3`, `2 3`, `2 4`, `2 6`, `3 5`, `3 6`, `4 5`
- Output: `1 2 6 3 2 4 5 3 1`
- Why: these are 9 crossings, so 8 steps, and each step uses another street. Crossings 2 and 3 are visited twice. That is allowed.

**Example 2** (an extra example)

- Input: `7 9`, then the streets `4 6`, `6 7`, `7 4`, `2 4`, `4 5`, `5 2`, `1 2`, `2 3`, `3 1`
- Output: `1 2 4 6 7 4 5 2 3 1`
- Why: the city is a chain of three triangles. `1 3 2 5 4 7 6 4 2 1` is right too.

**Example 3** (an extra example)

- Input: `6 6`, then the streets `1 2`, `2 3`, `3 1`, `4 5`, `5 6`, `6 4`
- Output: `IMPOSSIBLE`
- Why: no street leads from the triangle 1, 2, 3 to the triangle 4, 5, 6.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n for each street between a and b.
- Every street joins two different crossings, and there is at most one street between two crossings.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You can discover the whole method with a pen, by drawing routes and watching where you get stuck.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw Example 2 and walk from crossing 1. At each crossing, take any street that you have not used. Where do you get stuck? Try again with other choices.
3. Count the streets at each crossing of the examples. Then add one street to Example 2 and count again.
4. When you get stuck too early, look at the streets that are left over. What do they look like?
5. Write a solution that is fast enough for 200,000 streets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each time you pass through a crossing, you use up two of its streets: one to arrive, one to leave. What does that say about the number of streets at a crossing?

> [!HINT] Hint 2: the kind of tool you need
> If every crossing has an even number of streets, a walk from crossing 1 can only get stuck at crossing 1. If streets are left over, walk a second round trip from some crossing on your route, and put it into the route at that place.

> [!HINT] Hint 3: almost the whole plan
> Keep the walk on a stack. While the crossing on top has an unused street, mark the street as used and push the crossing at its other end. If the top has no unused street, pop it and write it to the answer. When the stack is empty, the answer must have m + 1 crossings. Check before you start that no crossing has an odd number of streets.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives a route with 9 crossings, and each neighbouring pair is a street of the input
- [ ] Example 3 gives `IMPOSSIBLE`, not a short route
- [ ] `2 1` / `1 2` gives `IMPOSSIBLE`, not `2 1`
- [ ] A street that I used from a to b cannot be used again from b to a
- [ ] 50,000 round trips through the same crossing are still fast

## 3. Interview script: understand the problem (≈4 min)

**Me:** I have to use every street exactly once. May I visit a crossing more than once?

**Interviewer:** Yes, as often as you like. The rule is only about streets.

**Me:** And a street works in both directions. If I walked it from 1 to 2, may I walk back from 2 to 1 later?

**Interviewer:** No, that would be the same street twice.

**Me:** Must I visit every crossing?

**Interviewer:** What does the statement say?

**Me:** Every *street*. So a crossing without streets can be ignored. Let me draw Example 2.

```mermaid title="Example 2: three triangles that hang together"
flowchart LR
    C1["1"] --- C2["2"]
    C2 --- C3["3"]
    C3 --- C1
    C2 --- C4["4"]
    C4 --- C5["5"]
    C5 --- C2
    C4 --- C6["6"]
    C6 --- C7["7"]
    C7 --- C4
```

**Me:** If I walk 1, 3, 2, 1, I'm stuck: both streets of the post office are used, and six streets are left. If I turn off at 2 and later at 4, I get 1, 3, 2, 5, 4, 7, 6, 4, 2, 1. That works.

**Interviewer:** Can you tell quickly that a city has no solution?

**Me:** Sometimes. If a crossing has only one street, I can walk in, but not out again. More generally, each visit uses two streets, one in and one out. So an odd number of streets can't be used up.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m ≤ 2 · 10^5 | Trying many routes is out of the question. Even m² steps are 4 · 10^10. I need about n + m steps. |
| 2 ≤ n ≤ 10^5 | One crossing can have up to 99,999 streets. I must not read its whole list at each visit. |
| Streets are two-way | Each street is in the lists of both ends, and both entries must be blocked when it is used. |
| At most one street between two crossings, never from a crossing to itself | A route written as crossings is unambiguous. |
| Any valid route is accepted | I may take the streets in any order. |
| Time limit 1 s | Fast input for up to 400,002 numbers, and one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Crossings may be repeated | I mark streets as used, not crossings. |
| Both directions are the same street | One mark per street, found from both sides. |
| Only streets have to be covered | Crossings without a street don't make it impossible. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There may be separate parts of the city | The statement does not promise that everything is connected. |
| If streets exist but none at crossing 1, the answer is `IMPOSSIBLE` | The route must start at 1, and m is at least 1. |

### Edge cases I will keep in mind

- A single street, `2 1` / `1 2`: `IMPOSSIBLE`, there is no way back.
- One triangle through crossing 1: the smallest city with a route.
- Two separate triangles: all counts are even, and still `IMPOSSIBLE`.
- Streets only far away from crossing 1: `IMPOSSIBLE`.
- Crossings without any street, next to a normal round trip: a route exists.
- Two crossings with an odd number of streets: `IMPOSSIBLE`.
- One route of 200,000 streets: no recursion.
- A crossing with almost 100,000 streets.

## 4. Think out loud: from first idea to best solution

> "I could try all routes and go back when I'm stuck. That can take exponential time. Then I look at *where* I get stuck. If each crossing has an even number of streets, I can only get stuck at the start. So my walk is a round trip, and what's left over also consists of round trips. I put them into the route one after the other. First with an array, that's slow because of copying and searching. Then with links between the places. And at last with one stack, which does the same with a few lines."

A route that uses every edge of a graph once is called an **Euler path**. If it ends where it started, it is an **Euler circuit**. The number of streets at a crossing is its **degree**. The lesson [[a8-euler-path|Euler paths and circuits]] has more background.

### Approach 1: Try every route (too slow)

#### What I say out loud

> "I walk from crossing 1. At each crossing, I try every unused street. If all m streets are used and I'm at crossing 1, I'm done. If I'm stuck before that, I take the last street back and try another one."

#### Intuition

This is **backtracking**: extend a partial solution, and undo the last step if it leads nowhere. Here are the choices for Example 2. Only crossings with a choice, and dead ends, are drawn.

```mermaid title="Example 2: two dead ends, then a route"
flowchart TD
    A["1, 3, 2"] -->|"street to 1"| B["1, 3, 2, 1: stuck, 6 left"]
    A -->|"street to 5"| C["1, 3, 2, 5, 4"]
    C -->|"street to 2"| D["1, 3, 2, 5, 4, 2, 1: stuck, 3 left"]
    C -->|"street to 7"| E["1, 3, 2, 5, 4, 7, 6, 4, 2, 1: all used"]
```

Notice that both dead ends are at crossing 1. This is no accident, and Approach 2 uses it.

**How the streets are stored.** Street number s has two entries, one for each direction: entry 2s in the list of a, and entry 2s + 1 in the list of b. `head[c]` is the first entry in the list of crossing c, `next[h]` is the entry after h, and `end[h]` is the crossing where entry h leads. The value 0 ends a list. For an entry h, the street number is `h / 2`, whichever direction h has. So one mark, `used[h / 2]`, blocks both.

```text
Example 2, crossing 4 (new entries are put in front)

head[4] = 10 --next--> 9 --next--> 7 --next--> 2 --next--> 0
leads to   5           2           7           6
street     5           4           3           1
```

Notice that entry 9 is the second entry of street 4, which joins 2 and 4. Its partner, entry 8, is in the list of crossing 2.

#### Algorithm

1. Store the streets in lists. The route is `1`.
2. `extend(done)`: the route has `done` streets, and I stand at its last crossing c.
3. If all m streets are used, report success if c is 1.
4. Otherwise, for each unused street at c: mark it, append its other end, and call `extend(done + 1)`. If that fails, remove the mark.
5. If no street works, report failure. If the first call fails, print `IMPOSSIBLE`.

#### Why it is correct

Every valid route is a sequence of choices of unused streets, starting at 1. The program tries all such sequences until one is complete. So it finds a route if there is one. What it prints uses each street once, because a used street is skipped, and there are m steps.

#### Dry run

Example 2. The table shows the calls at which something is decided.

| Call | Route | What happens |
|---|---|---|
| 1 to 3 | `1 3 2` | the first street of each list is taken |
| 4 | `1 3 2 1` | stuck with 3 of 9 streets: back to crossing 2 |
| 5 to 7 | `1 3 2 5 4 2` | the next street at 2 leads to 5 |
| 8 | `1 3 2 5 4 2 1` | stuck with 6 streets: back to 2, no other street, back to 4 |
| 9 to 12 | `1 3 2 5 4 7 6 4 2` | the next street at 4 leads to 7 |
| 13 | `1 3 2 5 4 7 6 4 2 1` | all 9 streets, and we are at 1: success |

There are 13 calls, and 3 streets were taken back. It prints `1 3 2 5 4 7 6 4 2 1`.

#### Java code

```java title="Approach 1: try every route (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end, route;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first entry in the list of crossing c, 0 = none
        next = new int[2 * m + 2];                          // next[h] = the entry after h in the same list
        end = new int[2 * m + 2];                           // end[h] = the crossing at the other end
        used = new boolean[m + 1];                          // used[s] = street s is on the route
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // street s has the entries 2s and 2s + 1
            add(2 * s + 1, b, a);
        }
        route = new int[m + 1];
        route[0] = 1;
        if (!extend(0, m)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int c : route) out.append(c).append(' ');
        System.out.println(out.toString().trim());
    }

    /** route[0..done] uses `done` streets. Returns true if it can be completed to all m streets. */
    static boolean extend(int done, int m) {
        int c = route[done];
        if (done == m) return c == 1;                       // all streets used: are we at the post office?
        for (int h = head[c]; h != 0; h = next[h]) {
            if (used[h / 2]) continue;
            used[h / 2] = true;
            route[done + 1] = end[h];
            if (extend(done + 1, m)) return true;
            used[h / 2] = false;                            // take the street back and try another one
        }
        return false;
    }

    static void add(int h, int from, int to) {
        end[h] = to;
        next[h] = head[from];
        head[from] = h;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in m** in the worst case. Take k triangles that all meet at crossing 1, and a further triangle somewhere else. There is no solution, but the program tries the k triangles in every order and in both directions. That is k! · 2^k complete orders.

I counted the calls: 18,991 for k = 5, 227,917 for k = 6, 3,190,867 for k = 7, and 51,053,905 for k = 8. The last city has only 27 streets.

#### Space complexity

**O(n + m)** for the lists, the marks and the route. The recursion is up to m calls deep. For a long route, that would overflow the call stack.

#### The bridge to the next approach

> "The dead ends in Example 2 were both at crossing 1, never at another crossing. Why? Each time I pass through a crossing, I use two of its streets. If the number was even, and I have entered once more than I have left, an odd number is used. So at least one is still free, and I can leave. Only at crossing 1 can I get stuck. So a stuck walk isn't a failure. It is a finished round trip, and I shouldn't throw it away. I keep it, and extend it with another round trip."

### Approach 2: Insert round trips into the route (still too slow)

#### What I say out loud

> "First I check that every crossing has an even number of streets. If not, it's impossible. Then I walk from 1 until I'm stuck, and that's at 1 again. If the route has a crossing with an unused street, I walk a new round trip from there and insert it at this place. I repeat this until no crossing on the route has an unused street. If I have all m streets then, I print the route. If not, some streets are out of reach."

#### Intuition

A route passes crossing 2. A round trip that starts and ends at 2 can be put in there. Before and after the detour I stand at 2, so the rest of the route still fits.

```text
route        1  3  2  1
                   |
round trip         2  5  4  2
new route    1  3  2  5  4  2  1
                         |
round trip               4  7  6  4
new route    1  3  2  5  4  7  6  4  2  1
```

Notice that the crossing where the detour starts appears twice afterwards: once before it and once after it.

After I take away a round trip, each crossing has lost an even number of streets. So the leftover streets again have even counts everywhere. The same argument works for the next walk: it gets stuck only where it started.

#### Algorithm

1. Count the streets at each crossing. If a count is odd, print `IMPOSSIBLE`.
2. The route is `1`. Search it from the beginning for the first place p whose crossing has an unused street.
3. Walk from there along unused streets until stuck. Insert the crossings of this walk behind place p.
4. Repeat steps 2 and 3 until no place is found.
5. If the route has m + 1 crossings, print it. Otherwise print `IMPOSSIBLE`.

The method `unused(c)` returns the first unused entry of crossing c. It removes used entries from the front of the list for good: a used street never becomes free again here.

#### Why it is correct

**An odd count makes it impossible.** Look at a valid route as a circle. Each visit to a crossing uses one street to arrive and one to leave. For crossing 1, the start and the end form one such visit together. So every crossing has an even number of streets.

**Each walk returns to its start.** Before the walk, every crossing has an even number of unused streets. While the walk stands at a crossing x that is not the start, it has entered x once more than it has left it. So it has used an odd number of streets of x, and at least one is still unused. The walk can leave. It ends, because streets run out, and it can only end at its start.

**Inserting is allowed,** because the round trip starts and ends at the crossing of place p.

**If the route is too short, there is no solution.** At the end, no crossing on the route has an unused street. Suppose that some street is unused. If it could be reached from crossing 1 along streets, follow the way to it. The first unused street on this way starts at a crossing on the route, and that is a contradiction. So the unused street cannot be reached from 1 at all, and no route can contain it.

Together: a route exists exactly if all degrees are even and all streets can be reached from crossing 1.

#### Dry run

Example 2. All counts are even: 2, 4, 2, 4, 2, 2, 2.

| Round | First place with an unused street | Round trip | Route afterwards |
|---|---|---|---|
| 1 | place 0, crossing 1 | 1, 3, 2, 1 | `1 3 2 1` |
| 2 | place 2, crossing 2 | 2, 5, 4, 2 | `1 3 2 5 4 2 1` |
| 3 | place 4, crossing 4 | 4, 7, 6, 4 | `1 3 2 5 4 7 6 4 2 1` |
| 4 | none | | 10 crossings = m + 1: print it |

The search for a place looked at 1, then 3, then 5, then 10 places: 19 in total.

#### Java code

```java title="Approach 2: insert round trips into the route (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first entry in the list of crossing c, 0 = none
        next = new int[2 * m + 2];                          // next[h] = the entry after h in the same list
        end = new int[2 * m + 2];                           // end[h] = the crossing at the other end
        used = new boolean[m + 1];                          // used[s] = street s is on the route
        int[] degree = new int[n + 1];
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // street s has the entries 2s and 2s + 1
            add(2 * s + 1, b, a);
            degree[a]++;
            degree[b]++;
        }
        for (int c = 1; c <= n; c++) {
            if (degree[c] % 2 != 0) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }

        int[] route = new int[m + 1], trip = new int[m];
        int size = 1;
        route[0] = 1;
        for (int p = firstOpen(route, size); p >= 0; p = firstOpen(route, size)) {
            int length = 0;
            for (int h = unused(route[p]); h != 0; h = unused(end[h])) {
                used[h / 2] = true;
                trip[length++] = end[h];
            }
            System.arraycopy(route, p + 1, route, p + 1 + length, size - p - 1);   // make room
            System.arraycopy(trip, 0, route, p + 1, length);
            size += length;
        }
        if (size != m + 1) {                                // some streets cannot be reached from crossing 1
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int c : route) out.append(c).append(' ');
        System.out.println(out.toString().trim());
    }

    /** The first place on the route whose crossing still has an unused street, or -1. */
    static int firstOpen(int[] route, int size) {
        for (int p = 0; p < size; p++) if (unused(route[p]) != 0) return p;
        return -1;
    }

    /** An entry for an unused street at crossing c, or 0. Used streets are dropped from the list for good. */
    static int unused(int c) {
        while (head[c] != 0 && used[head[c] / 2]) head[c] = next[head[c]];
        return head[c];
    }

    static void add(int h, int from, int to) {
        end[h] = to;
        next[h] = head[from];
        head[from] = h;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m²)** in the worst case. All walks together take m steps, because each street is used once. But for every round trip, I search the route from its beginning and move a part of it. A round trip has at least 3 streets, so there can be m/3 of them.

I counted for a ring of q crossings with a triangle hanging on each of them (4q streets). For q = 1,000, the search looks at 2,000,004 places, and 502,497 numbers are moved. For q = 2,000, it's 8,000,004 and 2,004,997. For q = 33,333, so 133,332 streets, it's 2.2 · 10^9 and 5.6 · 10^8. At a rough 10^8 simple steps per second, that is far too slow.

#### Space complexity

**O(n + m)**: the lists, the marks, the route and the current round trip.

#### The bridge to the next approach

> "Two things are repeated. First, the search always starts at the beginning of the route. But I know that the crossings before place p have no unused streets, and they never get new ones. So the search can continue at p. Second, I move the end of the route to make room. In a linked list, I can insert something by changing two links. So: a linked route, and a pointer that only moves forward."

### Approach 3: A linked route and a pointer that only moves forward

#### What I say out loud

> "I store the route as places with links. `at[p]` is the crossing at place p, and `after[p]` is the next place. A pointer p goes along the route. If the crossing at p has unused streets, I cut the route behind p, walk a round trip, and tie the old rest to its end. Then I go on to the next place, which is the first one of the new round trip."

#### Intuition

This is a **linked list** in two arrays. The number of a place says nothing about its position in the route. Only the links do.

```text
place      0    1    2    3                      new: 4    5    6
at         1    3    2    1                           5    4    2
after      1    2    3    0                           5    6    ?

cut behind place 2, tie 4 behind 2, and the old rest (3) behind 6:

0 (1) -> 1 (3) -> 2 (2) -> 4 (5) -> 5 (4) -> 6 (2) -> 3 (1) -> end
```

Notice that nothing is moved. Only the link of place 2 changes, and the new places get their links.

The value 0 can mean "end", because place 0 is the start of the route and never follows another place.

#### Algorithm

1. Check the degrees as before. The route has one place, 0, with crossing 1. Set p = 0.
2. Remember `rest = after[p]`. Walk from `at[p]` along unused streets until stuck, and append a new place for each step.
3. Set the link of the last place to `rest`. If there was no unused street, the last place is p, and nothing changes.
4. If `after[p]` is 0, stop. Otherwise go to p = `after[p]` and repeat from step 2.
5. If there are m + 1 places, print the route along the links. Otherwise print `IMPOSSIBLE`.

#### Why it is correct

The walks and the insertions are the same as in Approach 2, so the route stays valid. New is only the pointer.

**Invariant:** no crossing at a place before p has an unused street. When I leave place p, the walk from it has ended there because the crossing had no unused street left. And unused streets never come back. So when p is at the end, the whole route has no unused street, which is exactly where Approach 2 stops.

#### Dry run

Example 2.

| p | Crossing | Round trip | Route afterwards |
|---|---|---|---|
| 0 | 1 | places 1 to 3: 3, 2, 1 | `1 3 2 1` |
| 1 | 3 | none | |
| 2 | 2 | places 4 to 6: 5, 4, 2 | `1 3 2 5 4 2 1` |
| 4 | 5 | none | |
| 5 | 4 | places 7 to 9: 7, 6, 4 | `1 3 2 5 4 7 6 4 2 1` |
| 7, 8, 9 | 7, 6, 4 | none | |
| 6, 3 | 2, 1 | none | the end is reached, 10 places |

The pointer visits each of the 10 places once. Approach 2 needed 19 looks.

#### Java code

```java title="Approach 3: a linked route and a pointer that only moves forward"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first entry in the list of crossing c, 0 = none
        next = new int[2 * m + 2];                          // next[h] = the entry after h in the same list
        end = new int[2 * m + 2];                           // end[h] = the crossing at the other end
        used = new boolean[m + 1];                          // used[s] = street s is on the route
        int[] degree = new int[n + 1];
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // street s has the entries 2s and 2s + 1
            add(2 * s + 1, b, a);
            degree[a]++;
            degree[b]++;
        }
        for (int c = 1; c <= n; c++) {
            if (degree[c] % 2 != 0) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }

        int[] at = new int[m + 1];                          // at[p] = the crossing at place p
        int[] after = new int[m + 1];                       // after[p] = the place that follows p, 0 = end of the route
        int size = 1, p = 0;
        at[0] = 1;
        while (true) {
            int rest = after[p], last = p;                  // cut the route behind p
            for (int h = unused(at[p]); h != 0; h = unused(end[h])) {
                used[h / 2] = true;
                at[size] = end[h];
                after[last] = size;
                last = size++;
            }
            after[last] = rest;                             // and tie the old rest to the round trip
            if (after[p] == 0) break;
            p = after[p];
        }
        if (size != m + 1) {                                // some streets cannot be reached from crossing 1
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder("1");
        for (int q = after[0]; q != 0; q = after[q]) out.append(' ').append(at[q]);
        System.out.println(out);
    }

    /** An entry for an unused street at crossing c, or 0. Used streets are dropped from the list for good. */
    static int unused(int c) {
        while (head[c] != 0 && used[head[c] / 2]) head[c] = next[head[c]];
        return head[c];
    }

    static void add(int h, int from, int to) {
        end[h] = to;
        next[h] = head[from];
        head[from] = h;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each street is walked once, and the pointer visits each place once. In all calls of `unused` together, each list entry is removed at most once. That is about 2m removals. With n = 10^5 and m = 2 · 10^5, this is around a million simple steps, far less than a second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: the lists, the marks, and the arrays `at` and `after`.

#### The bridge to the next approach

> "This is fast enough. But the code has a delicate part: cut the route, walk, tie the rest to it. What if I never build a route that has to be opened again? A crossing may be written down for good when it has no unused street left. Until then, it waits. When the first walk is stuck at crossing 1, this last 1 is final. So I write the answer from its end. I go back one step at a time. If a crossing still has a street, I walk its round trip first, before I write the crossing down. 'Go back to the last one that waits': that's a stack."

### Approach 4: One stack (recommended)

#### What I say out loud

> "The stack holds my current walk, starting with crossing 1. I look at the top. If it has an unused street, I use it and push the other end. If not, the crossing is finished: I pop it and append it to the answer. At the end, the answer must have m + 1 crossings."

#### Intuition

This is called **Hierholzer's algorithm**. A crossing is written down only when nothing can be inserted at this place any more.

```text
Example 2                    stack                    answer
walk until stuck             1 3 2 1
1 has no street: pop         1 3 2                    1
2 has one: walk on           1 3 2 5 4 2              1
2 has none now: pop          1 3 2 5 4                1 2
4 has one: walk on           1 3 2 5 4 7 6 4          1 2
nothing left: pop all                                 1 2 4 6 7 4 5 2 3 1
```

Notice line 4. After the first pop, crossing 2 is on top, but it isn't written down yet. First comes its detour 5, 4, 2. The detour ends at 2, and this 2 is the one that stands next to the 1 in the answer. The street between 2 and 1 was used at the beginning, so the two fit together.

The answer is the route from its end to its beginning. All streets are two-way, and both ends are crossing 1, so I can print it as it is.

#### Algorithm

1. Read the streets, count the degrees. If one is odd, print `IMPOSSIBLE`.
2. Push crossing 1.
3. While the stack is not empty, look at the top crossing c:
   - c has an unused street: mark it as used and push its other end.
   - otherwise: pop c and append it to `route`.
4. If `route` has m + 1 crossings, print it. Otherwise print `IMPOSSIBLE`.

#### Why it is correct

**Neighbours in the answer are joined by a used street, and by a different one for each pair.** Suppose that crossing c is popped, and d is below it on the stack. The street between d and c was used when c was pushed.

- If d has no unused street, d is popped next. It stands next to c in the answer, and they are joined by this street.
- If d has unused streets, a walk starts at d. All crossings have an even number of unused streets at this moment (shown below), so the walk gets stuck at d. This new d on top is the next one that is popped. Again d stands next to c, joined by the same street.

**Why the counts are even at that moment.** The walk that ended with c, and all walks before it, were round trips. Each takes an even number of streets from every crossing. For the very first walk, it is the degree check.

**First and last.** The first walk gets stuck at crossing 1, so the answer begins with 1. The bottom of the stack is popped last, and that is 1 as well.

**The length.** Each push after the first uses one street, and everything pushed is popped. So the answer has one crossing more than there are used streets. If it has m + 1, all streets are used. If it has fewer, some streets are left. All crossings in the answer were popped without an unused street, so by the argument of Approach 2, the leftover streets cannot be reached from crossing 1.

**The 20-second version to say to the interviewer:**

> "If all degrees are even, a walk can only get stuck where it started. So I walk until I'm stuck, and then go back step by step. A crossing is written down when it has no unused street left. If it still has one, I first walk that round trip, and it lands at the right place in the answer. Each street is used once, so it's linear. If the answer has fewer than m + 1 crossings, some streets can't be reached."

#### Dry run

Example 2. The stack is shown after the step, with the top on the right.

| Top | Unused street? | Action | Stack | `route` |
|---|---|---|---|---|
| 1 | to 3 | push 3 | `1 3` | |
| 3 | to 2 | push 2 | `1 3 2` | |
| 2 | to 1 | push 1 | `1 3 2 1` | |
| 1 | none | pop 1 | `1 3 2` | `1` |
| 2 | to 5 | push 5 | `1 3 2 5` | `1` |
| 5 | to 4 | push 4 | `1 3 2 5 4` | `1` |
| 4 | to 2 | push 2 | `1 3 2 5 4 2` | `1` |
| 2 | none | pop 2 | `1 3 2 5 4` | `1 2` |
| 4 | to 7 | push 7 | `1 3 2 5 4 7` | `1 2` |
| 7 | to 6 | push 6 | `1 3 2 5 4 7 6` | `1 2` |
| 6 | to 4 | push 4 | `1 3 2 5 4 7 6 4` | `1 2` |
| 4 | none | pop 4 | `1 3 2 5 4 7 6` | `1 2 4` |
| 6, 7, 4, 5, 2, 3, 1 | none | pop all | empty | `1 2 4 6 7 4 5 2 3 1` |

It prints `1 2 4 6 7 4 5 2 3 1`.

#### Java code

```java title="Approach 4: one stack (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, end;
    static boolean[] used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        head = new int[n + 1];                              // head[c] = first entry in the list of crossing c, 0 = none
        next = new int[2 * m + 2];                          // next[h] = the entry after h in the same list
        end = new int[2 * m + 2];                           // end[h] = the crossing at the other end
        used = new boolean[m + 1];                          // used[s] = street s is on the route
        int[] degree = new int[n + 1];
        for (int s = 1; s <= m; s++) {
            int a = read(in), b = read(in);
            add(2 * s, a, b);                               // street s has the entries 2s and 2s + 1
            add(2 * s + 1, b, a);
            degree[a]++;
            degree[b]++;
        }
        for (int c = 1; c <= n; c++) {
            if (degree[c] % 2 != 0) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }

        int[] stack = new int[m + 1], route = new int[m + 1];
        int size = 0, done = 0;
        stack[size++] = 1;
        while (size > 0) {
            int c = stack[size - 1];
            int h = unused(c);
            if (h != 0) {                                   // walk on along an unused street
                used[h / 2] = true;
                stack[size++] = end[h];
            } else {                                        // stuck: c is finished, one step back
                route[done++] = c;
                size--;
            }
        }
        if (done != m + 1) {                                // some streets cannot be reached from crossing 1
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int c : route) out.append(c).append(' ');
        System.out.println(out.toString().trim());
    }

    /** An entry for an unused street at crossing c, or 0. Used streets are dropped from the list for good. */
    static int unused(int c) {
        while (head[c] != 0 && used[head[c] / 2]) head[c] = next[head[c]];
        return head[c];
    }

    static void add(int h, int from, int to) {
        end[h] = to;
        next[h] = head[from];
        head[from] = h;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m).** Each street leads to one push, and each push to one pop. So the loop runs 2m + 1 times if everything can be reached. The method `unused` removes each of the 2m list entries at most once in total. For m = 2 · 10^5, the loop has about 400,000 rounds. Reading 400,002 numbers takes more time than that.

#### Space complexity

**O(n + m)**: `head` and `degree` have n + 1 places, `next` and `end` 2m + 2, and `used`, `stack` and `route` about m + 1. That is a few megabytes. The stack is an array, so a walk of 200,000 streets is harmless.

## 5. Comparison table

n = number of crossings, m = number of streets. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | depends on the order of the streets | exponential in m | O(n + m), calls m deep |
| 2. Insert round trips | between O(n + m) and O(n + m²) | O(n + m²) | O(n + m) |
| 3. Linked route | O(n + m) | O(n + m) | O(n + m) |
| 4. One stack | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | The definition as a program; needs no theory | Hopeless from about 25 streets on | As a reference for tests |
| 2. Insert round trips | Shows the proof step by step | Searches and copies the route again and again | To explain the idea on a whiteboard |
| 3. Linked route | Linear; builds the route from front to back | Cutting and tying links is easy to get wrong | If the route is needed in walking order, for one-way streets for example |
| 4. One stack | Short, linear, no insertion | You must understand why crossings are written when popped | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it with the picture of round trips from Approach 2, then write the stack. With the picture, the stack is easy to defend. Without it, it looks like a trick.

**Is it optimal?** Yes. The output has m + 1 numbers, and in the worst case a correct program must read essentially all streets, because one more street changes two degrees. So Ω(m) is a lower bound. The lists and the counts add O(n).

**When another one is better in practice:** Approach 3 produces the route from the start to the end. The part behind the pointer is final and could be sent out early. For this problem, that brings nothing.

**Where to stop:** after Approach 4. A recursive version is a little shorter, but with 200,000 streets I would expect a `StackOverflowError` with Java's default settings.

## 7. Interview script: code it and test it

### What I say while coding

> "Street s gets the entries 2s and 2s + 1. So h / 2 is the street for both directions, and I need only one mark. I start with street 1, because entry 0 means 'end of the list'."

> "I count the degrees while reading. If one of them is odd, I stop. Without this check, the walk could get stuck at a wrong crossing, and the answer would have a gap or a wrong start."

> "`unused` drops used entries from the front. It moves `head[c]` itself, not a copy. That's what makes it linear for a crossing with many streets."

> "In the loop I look at the top, and don't pop it yet. A crossing goes to the answer only when it is stuck."

> "At the end I compare with m + 1. This is my check for separate parts, so I don't need an extra search."

### Testing out loud

**A normal case, Example 2:** the stack grows to `1 3 2 1`, then 1 is popped. From 2, the detour 5, 4, 2 follows, and from 4 the detour 7, 6, 4. It prints `1 2 4 6 7 4 5 2 3 1`. Ten crossings, nine different streets. Correct.

**Example 1:** the first walk is `1 3 6 2 4 5 3 2 1` and already uses all 8 streets. Then everything is popped. It prints `1 2 3 5 4 2 6 3 1`. Correct, although it differs from the CSES page.

**A single street, `2 1` / `1 2`:** both degrees are 1. It prints `IMPOSSIBLE`. Correct.

**One triangle, `3 3` / `1 2` / `2 3` / `3 1`:** the stack is `1 3 2 1`, and it prints `1 2 3 1`. Correct.

**Two separate triangles, Example 3:** all degrees are 2. The answer is `1 2 3 1`, which has 4 crossings, and m + 1 is 7. It prints `IMPOSSIBLE`. Correct.

**Streets far away from crossing 1, `4 3` / `2 3` / `3 4` / `2 4`:** crossing 1 has degree 0, which is even. It is popped at once. The answer has 1 crossing instead of 4. It prints `IMPOSSIBLE`. Correct.

**Crossings without a street, `5 3` / `1 2` / `2 3` / `3 1`:** 4 and 5 have degree 0 and are never visited. It prints `1 2 3 1`. Correct.

**Two odd crossings, `4 5` / `1 2` / `2 3` / `3 4` / `4 1` / `1 3`:** 1 and 3 have degree 3. It prints `IMPOSSIBLE`. Correct.

**The largest inputs:** 200,000 streets in round trips of 1,000 crossings, and 49,999 triangles through crossing 1, both ran in my tests without a problem.

**Official tests:** all four programs pass the 8 CSES tests stored with this site, which have at most 18 streets. Since other routes are right too, my test walks each printed route on the input.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Streets once, crossings several times, two-way |
| First idea | 4 min | Backtracking, and why it explodes |
| Even degrees | 6 min | Why a walk gets stuck only at its start |
| Round trips | 6 min | Insert detours, first with a drawing |
| The stack | 5 min | Write a crossing when it is stuck |
| Code | 9 min | Lists with two entries per street, the loop |
| Test | 4 min | Example 2, two triangles, a single street |
| Challenges and follow-ups | 7 min | Gaps, open paths, one-way streets |

**Where the time should go:** into the sentence "a walk can only get stuck where it started". The degree check, the round trips and the proof all come from it.

**If you get stuck:**

1. Draw a small city with a solution, walk badly on purpose, and mark what is left. You will see round trips.
2. If you know the round trips but not the stack, write Approach 2. It is correct, and its two weak points (searching and moving) lead you on.
3. If you remember the stack but not why it works, follow Example 2 with it and look at which crossings stand next to each other in the answer.

## 9. Interviewer challenges

### About the idea

#### Your walk took the street back to crossing 1 too early. Why is that not a problem?

**What they are testing:** whether you can explain why no undoing is needed.

**How to reason:** say what the too-early walk is (a complete round trip), and what the rest looks like (even counts again).

**What I say:** "The walk 1, 3, 2, 1 is a round trip, not a dead end. The six streets that are left have even counts at each crossing. So from crossing 2, I can walk another round trip, and it fits into the place where I passed 2. No choice of a street can be wrong. It only changes the order in which the round trips are put together."

**Nuance:** this depends on the degree check. With odd degrees, a walk can get stuck elsewhere, and then this argument is lost.

#### There is another method that never takes a wrong street. Do you know it?

**What they are testing:** breadth, and whether you can compare two methods honestly.

**How to reason:** Fleury's rule: never take a street whose loss cuts off unused streets, unless there is no other. What does this test cost?

**What I say:** "That's Fleury's algorithm. Before each step, it checks that the unused streets still hang together. A search for each step costs O(n + m), so the whole thing is O(m · (n + m)). It builds the route from front to back, but Hierholzer's algorithm needs no such check, because it repairs an early return later."

**Nuance:** a street that cuts the graph is called a [[a8-bridges|bridge]]. [[cses-teleporters-path|Teleporters Path]] shows this method step by step for one-way connections.

### About the program

#### Where do you check that the city is connected?

**What they are testing:** whether you have forgotten the second condition or have covered it on purpose.

**How to reason:** which quantity shows that streets are missing?

**What I say:** "In the last comparison. The loop uses every street that can be reached from crossing 1. If the answer has fewer than m + 1 crossings, streets are left in another part. An extra search before the walk would work as well, but it isn't needed."

**Nuance:** a check "all crossings can be reached" would be wrong. A crossing without streets can't be reached, and that doesn't matter.

#### Crossing 1 has 99,998 streets and is visited 49,999 times. Is it still linear?

**What they are testing:** whether you see the difference between reading a list again and continuing in it.

**How to reason:** count how often one list entry is looked at.

**What I say:** "Yes, because `head[1]` moves forward and never goes back. Each entry is dropped once. If I started from the beginning of the list at each visit, this input would be quadratic."

**Nuance:** I counted it for 49,999 triangles that meet at crossing 1. The program looks at 599,989 entries. With a search from the beginning at each visit, it looks at 7,500,349,991.

## 10. Follow-up questions the interviewer might ask

**"The route may end at another crossing."**
Then two crossings may have an odd degree: the start and the end. If crossing 1 must be the start, it has to be one of them (or all degrees are even). The program stays the same, except for the check. The answer is written from its end to its start, so reverse it. O(n + m) time and space.

**"The streets are one-way."**
Count arriving and departing streets separately. For a round trip, they must be equal at each crossing. Now the direction of the answer matters. See [[cses-teleporters-path|Teleporters Path]]. O(n + m) time and space.

**"There may be several streets between two crossings, or a street from a crossing to itself."**
The program can handle several streets, because it marks streets by number and not by their ends. A street from a crossing to itself adds 2 to the degree, and both its entries are in the same list. The first use marks both. O(n + m) time and space.

**"There is no such route. Find the shortest one that uses every street at least once."**
This is the Chinese postman problem. Some streets must be walked twice, so that all degrees become even. The odd crossings are joined in pairs by shortest paths, and the best pairing is wanted. For k odd crossings, a table over all sets of them needs O(2^k · k²) time after the distances are known.

**"Visit every crossing exactly once instead."**
That sounds similar, but it is much harder. No simple test like the degree check is known, and all known exact methods take exponential time in the worst case. [[cses-hamiltonian-flights|Hamiltonian Flights]] solves it for 20 cities with a table over sets.

**"Give each street a direction, so that every crossing has as many arriving as departing streets."**
Walk an Euler circuit in each part of the city and direct every street the way you walk it. O(n + m) time and space. A related question is [[cses-even-outdegree-edges|Even Outdegree Edges]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only checking the degrees.** Two separate triangles have even degrees everywhere. Without the comparison with m + 1, the program prints `1 2 3 1` for Example 3 (verified).
- **Not checking the degrees.** For `2 1` / `1 2`, the program then prints `2 1` (verified). The length is right, but the route starts at 2 and doesn't return.
- **Requiring all crossings to be reachable.** The task is about streets. Crossings without a street are harmless.
- **Marking crossings as visited.** This is right for a normal search, but here a crossing has to be visited several times.

### Implementation mistakes

> [!MISTAKE] Writing a crossing down when it is entered
> The order of entering has jumps in it. For Example 2, it gives `1 3 2 1 5 4 2 7 6 4` (verified), and there is no street between 1 and 5. A crossing goes to the answer when it is popped.

- **Marking only one direction.** If `used` belongs to an entry and not to a street, each street can be walked twice. For the triangle `1 2` / `2 3` / `3 1`, the walk then has 7 crossings, `1 2 3 2 1 3 1`, instead of 4 (verified).
- **Searching each list from its beginning.** It gives right answers and is quadratic for a crossing with many streets, see section 9.
- **Popping before looking.** If the top is popped first and a street is found, it has to be pushed again. This is easy to forget.
- **Entry number 0.** If street numbers start at 0, the first entry looks like the end of a list. Start with street 1.
- **A recursive solution.** The depth is the length of the walk, up to 200,000.

## 12. Pattern recognition

**The pattern:** use every *edge* exactly once. Check the degrees, then walk with a stack and write down each node when it has no unused edge left.

**Signals in the problem statement:**

- "Through every street / flight / teleporter exactly once."
- Nodes may be repeated, edges may not.
- The input is large, although trying all orders looks exponential.
- Pieces overlap in a chain, such as dominoes, or words where the end of one is the start of the next. The pieces are edges, and the overlaps are nodes.

**Related problems in this list:**

- [[cses-teleporters-path|Teleporters Path]]: one-way edges, and a start that differs from the end.
- [[cses-de-bruijn-sequence|De Bruijn Sequence]]: the graph is hidden, and its edges are the strings that must appear.
- [[nc-reconstruct-itinerary|Reconstruct Itinerary]]: the smallest route in alphabetical order.
- [[cses-eulerian-subgraphs|Eulerian Subgraphs]]: count the sets of streets for which all degrees are even.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: every *node* once, a much harder question.

**Takeaway:** if all degrees are even, no walk goes wrong. It is a round trip, and what's missing can be inserted later.

## 13. 60-second revision card

**Key insight:** with even degrees, a walk along unused streets can only get stuck at its start. So walk, go back step by step, and insert a detour wherever a street is left.

**Invariant:** when a crossing is popped, it has no unused street, and it is joined to the crossing popped before it by a street that no other pair in the answer uses.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Mail Delivery with one stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] head = new int[n + 1], next = new int[2 * m + 2], end = new int[2 * m + 2], degree = new int[n + 1];
        for (int h = 2; h < 2 * m + 2; h += 2) {
            end[h + 1] = read(in);
            end[h] = read(in);
            for (int e = h; e <= h + 1; e++) {              // entry e leads from end[e ^ 1] to end[e]
                next[e] = head[end[e ^ 1]];
                head[end[e ^ 1]] = e;
                degree[end[e]]++;
            }
        }
        boolean possible = true;
        for (int d : degree) possible &= d % 2 == 0;
        boolean[] used = new boolean[m + 1];
        int[] stack = new int[m + 1];
        StringBuilder out = new StringBuilder();
        int size = 1, done = 0;
        stack[0] = 1;
        while (possible && size > 0) {
            int c = stack[size - 1], h = head[c];
            if (h == 0) {
                out.append(c).append(' ');
                done++;
                size--;
                continue;
            }
            head[c] = next[h];
            if (used[h / 2]) continue;
            used[h / 2] = true;
            stack[size++] = end[h];
        }
        System.out.println(possible && done == m + 1 ? out.toString().trim() : "IMPOSSIBLE");
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- One mark per street, for both directions.
- Check the degrees before, and the length m + 1 after the walk.
- Write a crossing down when it is popped, not when it is pushed.
- Move `head[c]` forward for good.

**What to say in one breath:** "All degrees must be even. Then I walk from crossing 1 with a stack. If the top has an unused street, I take it. If not, I pop the crossing and write it down. At the end I need m + 1 crossings, otherwise some streets can't be reached. Linear time."
