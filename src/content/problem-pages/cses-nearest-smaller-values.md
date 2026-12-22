---
problemId: cses-nearest-smaller-values
title: Nearest Smaller Values
source: cses
sourceUrl: https://cses.fi/problemset/task/1645
difficulty: easy
patterns: [sorting-searching, monotonic-stack, stack]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a5-stack, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization, a14-edge-cases]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get n numbers in a row. For every position, look to its left and find the nearest position that holds a strictly smaller number. Print that position, counting from 1. If no number on the left is smaller, print 0. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8` on the first line, `2 5 1 4 8 3 2 5` on the second
- Output: `0 1 0 3 4 3 3 7`
- Why: take position 6, which holds 3. Its left neighbours are 8 and 4, which are larger, and then 1 at position 3, which is smaller. So the answer is 3. Position 1 has nothing on its left, so its answer is 0.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `5` / `3 1 1 2 1`
- Output: `0 0 0 3 0`
- Why: position 3 holds 1 and so does position 2. Equal is not smaller, so position 3 gets 0. Position 4 holds 2, and the nearest smaller value is the 1 at position 3, not the one at position 2.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Solve Example 1 by hand and count how many numbers you look at for each position.
3. Find an input of 6 numbers for which your first idea does the most work.
4. Decide what your program prints when two neighbours are equal, and check it against Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose a 3 stands to the right of an 8. Can the 8 ever be the answer for a position after the 3?

> [!HINT] Hint 2: the kind of tool you need
> Once a number is beaten by a later number that is not larger, it is useless for good. Keep only the positions that can still be an answer. In what order are their values, and at which end do you add and remove?

> [!HINT] Hint 3: almost the whole plan
> Keep a stack of positions. At position i, pop while the value on top is larger than or equal to x_i. The position now on top is the answer (0 if the stack is empty). Then push i.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the expected lines for both examples
- [ ] I print positions counted from 1, and 0 when there is no smaller value
- [ ] I can say how many steps my program takes when all 200,000 numbers are equal
- [ ] I read and print 200,000 numbers with fast input and output

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. For each position I look left and want the closest position whose value is smaller than mine. I print the position, not the value.

**Interviewer:** Right, and positions start at 1.

**Me:** What does "smaller" mean for equal values? In 3 1 1, does the second 1 get the first 1?

**Interviewer:** No. Strictly smaller.

**Me:** And "nearest" is by position, not by value? If I hold 5 and there is a 4 next to me and a 1 further away, or the other way round, I take whichever is closer?

**Interviewer:** Yes, only the distance matters.

**Me:** I'll do part of the example by hand: 2 5 1 4 8 3 2 5. For the 3 at position 6, I pass 8 and 4 and stop at the 1 in position 3. For the 2 at position 7, I pass 3, 8, 4 and stop at the same 1. I notice I passed 8 and 4 twice.

**Interviewer:** Interesting. Hold on to that.

**Me:** Do I need all answers in one go, or do numbers arrive over time?

**Interviewer:** You have all of them. But tell me at the end if your solution would also work on a stream.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A pair-by-pair method can take about n² / 2 = 2 · 10^10 steps. I need roughly n or n log n. |
| 1 ≤ x_i ≤ 10^9 | Values fit in an `int`. They are too large to use as array indices directly. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |
| Whole program | 200,000 numbers in and out: `BufferedReader` and one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Strictly smaller | An equal value on the left must be passed over. |
| Nearest by position | I can stop at the first smaller value I meet while going left. |
| Print the 1-based position | Array index j becomes j + 1, and "none" becomes 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Line breaks between tokens do not matter | My reader takes tokens wherever they are. |

### Edge cases I will keep in mind

- One number: `1` / `1000000000` gives `0`.
- Increasing: `1 2 3 4` gives `0 1 2 3`. Each answer is the neighbour.
- Decreasing: `4 3 2 1` gives `0 0 0 0`.
- All equal: `5 5 5 5` gives `0 0 0 0`.
- Equal values behind a smaller one: `1 7 7 7` gives `0 1 1 1`, not `0 1 2 3`.

## 4. Think out loud: from first idea to best solution

The ladder: walk left from every position; handle the values from small to large with a sorted set of positions; keep only the useful positions on a stack; and finally use the stored answers themselves instead of a stack.

### Approach 1: Walk left from every position (too slow)

This rung can take about n² / 2 steps. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "I do what I did by hand. From each position I step left until I see a smaller number or fall off the start."

#### Intuition

The definition tells us where to look: at the left neighbours, closest first. The first smaller number met on that walk is the nearest one by the order of the walk.

#### Algorithm

1. For each index i, set j = i − 1.
2. While j ≥ 0 and x[j] ≥ x[i], decrease j.
3. The answer is j + 1. If the walk fell off the start, j is −1 and this gives 0.

#### Why it is correct

- **It returns a valid position.** The loop stops at a smaller value or at −1.
- **It returns the nearest.** Every index between j and i was tested, and its value was not smaller.

#### Dry run

Example 1.

| Position | Value | Passed over | Answer |
|---|---|---|---|
| 1 | 2 | nothing | 0 |
| 2 | 5 | nothing | 1 |
| 3 | 1 | 5, 2 | 0 |
| 4 | 4 | nothing | 3 |
| 5 | 8 | nothing | 4 |
| 6 | 3 | 8, 4 | 3 |
| 7 | 2 | 3, 8, 4 | 3 |
| 8 | 5 | nothing | 7 |

The 8 and the 4 are passed over by position 6 and again by position 7.

#### Java code

```java title="Approach 1: walk left from every position (too slow for large inputs)"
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
        int n = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        int[] answer = scanLeft(x);
        StringBuilder out = new StringBuilder();
        for (int position : answer) out.append(position).append(' ');
        System.out.println(out);
    }

    /** For each position (1-based), the nearest smaller position to the left, or 0. */
    static int[] scanLeft(int[] x) {
        int[] answer = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            int j = i - 1;
            while (j >= 0 && x[j] >= x[i]) {
                j--;
            }
            answer[i] = j + 1;                                   // index j is position j + 1; -1 becomes 0
        }
        return answer;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n²) in the worst case**, n being the number of values. Position i can walk over all i − 1 earlier values, which happens when all values are equal or decreasing: about n² / 2 = 2 · 10^10 steps at the limit. With 200,000 equal values the program took 8.8 s (whole program, JDK 26, one Apple M2 Pro laptop). On random values it is fast, because the walks are short; the worst case is what rules it out.

#### Space complexity

**O(1) auxiliary space** beside the input and the answer array.

#### The bridge to the next approach

> "The waste is walking over values that are too large. What if those were not there at all? For position i, I want only the positions with smaller values, and among them the closest on the left. If I handle the values from small to large, then exactly the smaller ones have been handled before. So I need a collection of positions that I can add to, and that can tell me the largest position below i. That is a sorted set."

### Approach 2: Handle values from small to large, with a sorted set

#### What I say out loud

> "I sort the positions by value. I go through them from the smallest value up and put each position into a TreeSet. When I reach position i, the set holds the positions with smaller values, so the answer is the largest position in the set that is below i."

#### Intuition

There are two conditions: the value is smaller, and the position is on the left and as close as possible. Sorting takes care of the first. The set takes care of the second.

A `TreeSet` keeps its elements in sorted order. Its method `lower(i)` returns the largest element below i, or `null` if there is none, in O(log n) steps.

Equal values need care. When I reach position i, no equal value on its left may be in the set. So among equal values I handle the **rightmost first**.

#### Algorithm

1. Sort the positions by value, and equal values by position from right to left.
2. For each position i in this order: ask the set for `lower(i)`. That is the answer, or 0 if there is none. Then add i to the set.

#### Why it is correct

- When i is handled, every position with a smaller value is in the set, because of the sort order.
- Positions with a larger value are not in the set yet. Positions with an equal value are in the set only if they lie to the right of i, and `lower(i)` ignores those.
- So `lower(i)` chooses among exactly the positions on the left with a smaller value, and it takes the closest.

#### Dry run

Example 1, in the order the values are handled. The set is shown before the position is added.

| Position | Value | Set of positions | Largest below it | Answer |
|---|---|---|---|---|
| 3 | 1 | {} | none | 0 |
| 7 | 2 | {3} | 3 | 3 |
| 1 | 2 | {3, 7} | none | 0 |
| 6 | 3 | {1, 3, 7} | 3 | 3 |
| 4 | 4 | {1, 3, 6, 7} | 3 | 3 |
| 8 | 5 | {1, 3, 4, 6, 7} | 7 | 7 |
| 2 | 5 | {1, 3, 4, 6, 7, 8} | 1 | 1 |
| 5 | 8 | {1, 2, 3, 4, 6, 7, 8} | 4 | 4 |

The two 2s and the two 5s are handled right one first.

#### Java code

The program packs a value and a position into one `long`, so that sorting the numbers sorts by value first. A position needs 18 bits, because 2^18 = 262,144 is more than 200,000.

```java title="Approach 2: values from small to large with a TreeSet"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        int[] answer = smallestFirst(x);
        StringBuilder out = new StringBuilder();
        for (int position : answer) out.append(position).append(' ');
        System.out.println(out);
    }

    /** Handles the values from small to large; a set holds the positions handled so far. */
    static int[] smallestFirst(int[] x) {
        int n = x.length;
        long[] order = new long[n];                              // value first, then larger index first
        for (int i = 0; i < n; i++) order[i] = ((long) x[i] << 18) | (n - 1 - i);
        Arrays.sort(order);

        int[] answer = new int[n];
        TreeSet<Integer> smaller = new TreeSet<>();
        for (long packed : order) {
            int i = n - 1 - (int) (packed & ((1 << 18) - 1));
            Integer j = smaller.lower(i);                        // the largest index below i, or null
            answer[i] = j == null ? 0 : j + 1;
            smaller.add(i);
        }
        return answer;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n log n) in the worst case.** Sorting n numbers costs O(n log n). Then there are n rounds with two set operations of O(log n) each: about 2 · 200,000 · 18 ≈ 7 · 10^6 steps at the limit. The whole program took about 0.16 s on the same laptop.

#### Space complexity

**O(n) auxiliary space** for the packed numbers and the set. A `TreeSet<Integer>` stores one tree node per element, which is several times larger than an `int`.

#### The bridge to the next approach

> "This is fast enough, but it throws away something: I'm given the values in position order, and I destroy that order and rebuild it with a set. Let me go from left to right instead and ask which earlier positions are worth remembering."

> "In 4 8 3, once the 3 has arrived, the 8 and the 4 are finished. For any later position that is larger than 8 or 4, the 3 is smaller as well, and closer. So a new value removes every earlier value that is at least as large. What's left is increasing from left to right. The new value always removes from the right end and is added at the right end. Adding and removing at one end: that is a stack."

### Approach 3: Keep only the useful positions on a stack (recommended)

#### What I say out loud

> "I go left to right with a stack of positions. Before I handle x[i], I pop every position whose value is at least x[i]. They're further left than i and not smaller, so nobody after i will ever need them. What's then on top is the nearest smaller value. I write it down and push i. Every position is pushed once and popped at most once, so this is linear."

#### Intuition

Think of a line of people, each looking for the nearest shorter person on the left. Take a person who has someone shorter, or equally tall, on their right. Nobody further right will ever pick that person: the one next to them is closer and no taller. Only the people without such a neighbour stay on the list.

```text
values            2  5  1  4  8  3
                           .  .          3 arrives: 8 and 4 are now useless
still useful            1        3       increasing from left to right
```

A stack whose values are always in sorted order is called a **monotonic stack**. Here they increase from bottom to top. See [[a5-monotonic-stack|Monotonic Stack]] and [[a5-next-greater-smaller|Next Greater / Smaller]].

#### Algorithm

1. Start with an empty stack of indices.
2. For i from 0 to n − 1:
   1. While the stack is not empty and the value at the top index is ≥ x[i], pop.
   2. The answer for i is the top index plus 1, or 0 if the stack is empty.
   3. Push i.

#### Why it is correct

- **Nothing useful is popped.** If j is popped at step i, then j < i and x[j] ≥ x[i]. Take any later position p that has x[j] < x[p]. Then x[i] ≤ x[j] < x[p], so i is also smaller, and it is closer. So j is never the nearest smaller value of a later position.
- **Position i itself does not need a popped one**, because a popped value is not smaller than x[i].
- **Invariant:** before step i, the stack holds exactly the earlier positions that have no equal or smaller value between them and i. From bottom to top both the positions and the values increase.
- **The top is the answer.** After the pops, the top is smaller than x[i]. Every position between the top and i was popped now or earlier. Those popped now are not smaller than x[i]. Each one popped earlier was removed by a later value that is equal or smaller; following these removals ends at one popped now, so it was not smaller than x[i] either.

**The 25-second version to say to the interviewer:**

> "When a value arrives, every earlier value that is at least as large becomes useless: for later positions the new value is closer and no larger. So I pop those. The rest of the stack is increasing, and its top is the nearest smaller value. Each position is pushed once and popped at most once, so it's O(n)."

#### Dry run

Example 1. The stack is shown as `position:value` after the push, bottom on the left.

| i | Value | Popped | Answer | Stack after the push |
|---|---|---|---|---|
| 1 | 2 | none | 0 | `1:2` |
| 2 | 5 | none | 1 | `1:2  2:5` |
| 3 | 1 | `2:5`, `1:2` | 0 | `3:1` |
| 4 | 4 | none | 3 | `3:1  4:4` |
| 5 | 8 | none | 4 | `3:1  4:4  5:8` |
| 6 | 3 | `5:8`, `4:4` | 3 | `3:1  6:3` |
| 7 | 2 | `6:3` | 3 | `3:1  7:2` |
| 8 | 5 | none | 7 | `3:1  7:2  8:5` |

Position 7 needed one pop instead of the three steps of the first rung: 8 and 4 were already gone.

#### Java code

The stack is an `int` array with a counter. An `ArrayDeque<Integer>` works too, but it stores objects.

```java title="Approach 3: monotonic stack (recommended)"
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
        int n = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        int[] answer = withStack(x);
        StringBuilder out = new StringBuilder();
        for (int position : answer) out.append(position).append(' ');
        System.out.println(out);
    }

    static int[] withStack(int[] x) {
        int n = x.length;
        int[] answer = new int[n];
        int[] stack = new int[n];                                // indices; their values increase upwards
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) {
                size--;                                          // i is closer and not larger: drop it
            }
            answer[i] = size == 0 ? 0 : stack[size - 1] + 1;     // 1-based position
            stack[size++] = i;
        }
        return answer;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n) in the worst case.** The inner `while` looks like a second loop over everything, but each pop removes a position that was pushed once. n pushes allow at most n pops, so the inner loop runs at most n times **in total**, not per position. A cost that is counted over the whole run like this is called **amortized**. At the limit that is at most 400,000 stack operations. The whole program took under 0.1 s on the same laptop, most of it start-up and input.

#### Space complexity

**O(n) auxiliary space** for the stack. It is full when the values increase.

#### The bridge to the next approach

> "Can I save the stack? Look at what's below each stack entry: it's the nearest smaller value of that entry. But I've already written that down: it's the answer of that position. So the answers form links from each stack entry to the one below it. I can walk along these links instead of popping."

### Approach 4: Follow the answers as links

#### What I say out loud

> "I start at the left neighbour. If it's too large, I don't step one to the left. I jump to its answer, because everything between it and its answer is at least as large as it is, so it's too large for me as well."

#### Intuition

The first rung passed over 8 and 4 one at a time. But position 5 (the 8) already knows that its nearest smaller value is at position 4, and position 4 (the 4) knows that its own is at position 3. Position 6 can use this knowledge:

```text
position 6 holds 3 and looks for a smaller value

5 (value 8)  too large, its answer is 4   ->  jump to 4
4 (value 4)  too large, its answer is 3   ->  jump to 3
3 (value 1)  smaller: this is the answer
```

#### Algorithm

1. For each i, start at the position on its left.
2. While that position is not 0 and its value is ≥ x[i], move to the answer of that position.
3. The position reached is the answer for i.

#### Why it is correct

- Let p be the current position with x[p] ≥ x[i], and let q be the answer of p. All values between q and p are at least x[p], so at least x[i]. None of them can be the answer for i, and skipping them is safe.
- The walk ends at a smaller value or at 0, and everything it skipped was not smaller. So it ends at the nearest smaller value.

#### Dry run

Example 1.

| Position | Value | Jumps | Answer |
|---|---|---|---|
| 1 | 2 | none | 0 |
| 2 | 5 | none | 1 |
| 3 | 1 | 2 → 1 → 0 | 0 |
| 4 | 4 | none | 3 |
| 5 | 8 | none | 4 |
| 6 | 3 | 5 → 4 → 3 | 3 |
| 7 | 2 | 6 → 3 | 3 |
| 8 | 5 | none | 7 |

There are five jumps, one for each pop of Approach 3.

#### Java code

```java title="Approach 4: follow the answers as links"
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
        int n = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        int[] answer = followLinks(x);
        StringBuilder out = new StringBuilder();
        for (int position : answer) out.append(position).append(' ');
        System.out.println(out);
    }

    /** The answers found so far are used as links to skip positions. */
    static int[] followLinks(int[] x) {
        int[] answer = new int[x.length];
        for (int i = 0; i < x.length; i++) {
            int position = i;                                    // 1-based position of the left neighbour
            while (position > 0 && x[position - 1] >= x[i]) {
                position = answer[position - 1];                 // everything skipped is at least as large
            }
            answer[i] = position;
        }
        return answer;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n) in the worst case.** The chain of links that starts at position i − 1 visits exactly the positions on the stack of Approach 3, from top to bottom. A jump away from p corresponds to popping p. After step i, the chain starts at i and leads directly to the answer of i, so p is never visited again. That gives at most n jumps in total.

#### Space complexity

**O(1) auxiliary space** beyond the input and the answer array. The answers must be kept in an array, while Approach 3 could print them one by one. So both programs keep about two arrays in memory.

## 5. Comparison table

n = the number of values. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk left | O(n²) | O(n²) | O(1) |
| 2. Small to large with a sorted set | O(n log n) | O(n log n) | O(n) |
| 3. Monotonic stack | O(n) | O(n) | O(n) |
| 4. Follow the answers | O(n) | O(n) | O(1) beyond the answer array |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk left | Two lines; correct by its definition | 2 · 10^10 steps on equal or decreasing values | As the stated baseline |
| 2. Sorted set | Separates "smaller" from "nearest"; adapts to other orders | Slower; ties need care | When you do not see the stack, or for variants with other value conditions |
| 3. Monotonic stack | Short, linear, works on a stream | You must explain why the nested loop is linear | The default answer |
| 4. Links | No separate stack | Needs the stored answers; harder to explain first | When asked for less extra memory |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the monotonic stack (Approach 3). It is short, its argument is one sentence ("closer and not larger"), and the same code solves a whole family of problems.

**Is it optimal?** Yes, up to constants. The output has n numbers, so any program needs at least on the order of n steps.

**When another one is better:** Approach 4 saves the stack when the answers are stored anyway. In running time I saw no difference that matters.

**Where to stop:** after Approach 3. Mention the links as an extra if there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack holds indices, not values, because I print positions and I can look up the value from the index."

> "I pop while the top value is greater than **or equal**. An equal value must not be an answer."

> "Check for an empty stack before looking at the top. After the pops: empty means 0, otherwise the top index plus one."

> "Then push i, always. Output goes into one `StringBuilder`."

### Testing out loud

**Example 1:** traced in section 4, prints `0 1 0 3 4 3 3 7`.

**Example 2, `3 1 1 2 1`:** 3 gets 0. The first 1 pops the 3 and gets 0. The second 1 pops the first 1, because equal counts as useless, and gets 0. The 2 sees position 3 and gets 3. The last 1 pops the 2 and the 1 and gets 0. Prints `0 0 0 3 0`.

**One number, `1000000000`:** the stack is empty, so 0.

**Increasing, `1 2 3 4`:** no pops at all. Each top is the neighbour: `0 1 2 3`. The stack ends with four entries, its largest possible size.

**Decreasing, `4 3 2 1`:** each value pops the one before it and finds an empty stack: `0 0 0 0`.

**All equal, `5 5 5 5`:** the same as decreasing, because of the `≥`: `0 0 0 0`.

**Equal behind a smaller one, `1 7 7 7`:** each 7 pops the previous 7 and finds the 1: `0 1 1 1`.

**Official tests:** every program on this page passes the 6 official CSES tests stored with this site. They have n ≤ 10; the page's own tests go up to n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Strictly smaller, positions from 1, 0 for none |
| Walk left | 3 min | Say it, give O(n²), name a bad input |
| Find the waste | 5 min | "Closer and not larger" makes a value useless |
| Correctness and cost | 4 min | What the stack holds; one push and one pop per position |
| Code | 5 min | Loop, pops, answer, push |
| Test | 5 min | Example 1, equal values, increasing, decreasing |
| Challenges and follow-ups | the rest | Next greater, circular arrays, largest rectangle |

**Where the time should go:** the sentence that says why a popped value is never needed again.

**If stuck:** do two neighbouring positions by hand and mark the numbers you looked at twice. Then ask when a number can be crossed out for good.

## 9. Interviewer challenges

### About cost

#### There is a while loop inside a for loop. Why is this not O(n²)?

**What they are testing:** amortized counting.

**How to reason:** do not count per round. Count what the inner loop does over the whole run: each turn removes one entry, and entries are created only by pushes.

**What I say:** "Each position is pushed once, so there are at most n pops in the whole run. One step can pop many entries, but then those entries are gone and later steps are cheap. In total it's at most n pushes and n pops."

**Nuance:** a single step can still cost n pops, for example a small value after a long increasing run. The bound is for the whole run, not for each step.

#### Would binary search on the stack be faster than popping?

**What they are testing:** whether you understand what the pops are for.

**How to reason:** the stack values are sorted, so binary search can find the answer in O(log n). Then ask what still has to happen to the entries above it.

**What I say:** "It finds the same answer in O(log n) per position, and then I'd cut the stack at that place, which is O(1) with an array and a counter. That's O(n log n) in total, so worse than popping in the sum, but no single step costs more than O(log n). It's useful if one slow step is not acceptable."

**Nuance:** this works only with an array stack, where cutting means changing the counter.

### About correctness

#### What changes if you pop only strictly larger values?

**What they are testing:** precision about ties.

**How to reason:** an equal value would stay on top and be reported.

**What I say:** "Then I'd report the nearest smaller **or equal** value. For 3 1 1 2 1 that gives `0 0 2 3 3` instead of `0 0 0 3 0`."

**Nuance:** I ran this change and got exactly that output. Both versions are useful: for the largest rectangle in a histogram you sometimes want one strict side and one non-strict side.

#### Does it work on a stream?

**What they are testing:** which data the algorithm really uses.

**How to reason:** check whether step i looks at anything to the right of i.

**What I say:** "Yes. The answer for a value depends only on earlier values, and I know it the moment the value arrives. The memory can still grow to n if the values keep increasing."

**Nuance:** the first approach, sorting by value, needs all values before it can start, so it does not work on a stream.

## 10. Follow-up questions the interviewer might ask

**"Find the nearest smaller value on the right."**
Run the same loop from right to left. Or keep one pass: when i pops j, i is the nearest position on the right with a value ≤ x[j]; pop only on strictly larger values to get "strictly smaller". O(n).

**"Nearest greater instead of smaller."**
Turn the comparison around: pop while the top is ≤ x[i]. The stack then decreases. O(n).

**"The array is circular."**
Go through it twice and use index i mod n. In the second round the earlier values are already on the stack. O(n).

**"For each query (i, v), find the nearest position left of i with a value below v."**
The stack at time i answers it with a binary search. Sort the queries by i, or store them per position: O(n + q log n) for q queries.

**"How far does each value extend as the minimum?"**
Combine the nearest smaller on the left and on the right: the value is the minimum of everything between them. That is the core of [[cses-advertisement|Advertisement]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Keeping the smallest value seen so far.** That is the smallest, not the nearest smaller one. For the 8 at position 5 of Example 1, the smallest is the 1 at position 3, but the answer is position 4.
- **Calling the double loop quadratic and giving up on it.** Count pushes and pops over the whole run.
- **Pushing only some positions.** A position with a large value looks useless, but its right neighbour may need it. Every position is pushed.

### Implementation mistakes

> [!MISTAKE] Popping only strictly larger values
> With `>` instead of `>=`, equal values are reported as smaller. `3 3 3` printed `0 1 2` instead of `0 0 0` (reproduced).

- **Printing the 0-based index.** Without the `+ 1`, Example 1 printed `0 0 0 2 3 2 2 6` (reproduced). Note that index 0 then looks like "none".
- **Handling equal values left to right in Approach 2.** An equal value on the left is then already in the set: Example 2 printed `0 0 2 3 3` (reproduced).
- **Looking at the top of an empty stack.** Test `size > 0` first; Java evaluates `&&` from left to right.

## 12. Pattern recognition

**The pattern:** a monotonic stack. Keep the earlier elements that can still be an answer, and let every new element remove those it makes useless.

**Signals in the problem statement:**

- "Nearest smaller", "next greater", "first one to the left that …".
- "How long until a larger value", "how far can this extend".
- A walk that passes over the same elements again and again.

**Related problems in this list:**

- [[nc-daily-temperatures|Daily Temperatures]]: next greater value on the right; answers are written at the pop.
- [[nc-online-stock-span|Online Stock Span]]: the same question as this one, with "greater" and on a stream.
- [[cses-advertisement|Advertisement]]: uses the nearest smaller value on both sides.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the same with other limits.

**Takeaway:** ask "when does an element become useless for everybody after it?" If a newer element is both closer and at least as good, the older one can go.

## 13. 60-second revision card

**Key insight:** when x[i] arrives, all earlier values ≥ x[i] are useless for good, because x[i] is closer and not larger.

**Invariant:** positions and values on the stack increase from bottom to top; each entry's nearest smaller value is the entry below it.

**Complexity:** O(n) time, because each position is pushed once and popped at most once; O(n) auxiliary space.

**Code skeleton:**

```java title="Nearest Smaller Values, monotonic stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] x = new int[n], stack = new int[n];
        int size = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            x[i] = Integer.parseInt(st.nextToken());
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            out.append(size == 0 ? 0 : stack[size - 1] + 1).append(' ');
            stack[size++] = i;
        }
        System.out.println(out);
    }
}
```

**Main traps:**

- Pop on `>=`: equal is not smaller.
- Store indices; print index + 1, or 0 for an empty stack.
- Always push i.
- Fast input and one `StringBuilder` for output.

**What to say in one breath:** "I keep a stack of positions with increasing values; each new value pops everything at least as large, the top is then the nearest smaller value, and I push the position, which is O(n) in total."
