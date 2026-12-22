---
problemId: cses-food-division
title: Food Division
source: cses
sourceUrl: https://cses.fi/problemset/task/1189
difficulty: hard
patterns: [additional, greedy, prefix-suffix, sorting, quickselect, math]
relatedLessons: [a2-prefix-suffix, a3-quickselect, a10-local-vs-global, a3-binary-search, a10-sorting-greedy]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

n children sit around a round table. Each child has some units of food and wants a certain number of units. In total there is exactly the right amount. In one step, a child gives one unit to one of the two neighbours. Find the smallest number of steps after which every child has what it wants.

**Example 1** (the CSES example)

- Input: 3 children have `3 5 0` and want `2 4 2`.
- Output: `2`
- Why: child 1 gives one unit to child 3, and child 2 gives one unit to child 3. The table is round, so child 1 and child 3 are neighbours.

**Example 2** (an extra example)

- Input: 5 children have `3 2 0 1 1` and want `0 1 1 4 1`.
- Output: `7`
- Why: child 1 gives 3 units to child 5, child 5 gives 3 units to child 4, and child 2 gives 1 unit to child 3. That is 3 + 3 + 1. Child 5 has the right amount from the start, but food travels through it.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ a_i, b_i ≤ 10^6, where a_i is what child i has and b_i what child i wants.
- The total amount of food is correct: all a_i together are equal to all b_i together.
- Input: n, then the a_i in one line, then the b_i in one line. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Start with children in a row instead of a circle. Then ask what the circle adds.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Put the five children of Example 2 in a row, without a connection between 5 and 1. How many units must cross each gap?
3. Close the circle again. Which decision do you have now that you did not have before?
4. Write a slow version that tries this decision in all ways.
5. Estimate how large the answer can get.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not follow single units. For each pair of neighbours, ask how many units cross between them in total. In a row, these numbers are forced.

> [!HINT] Hint 2: the kind of tool you need
> In the circle, one number is free: how much child 1 gives to child n. All other flows follow from it. Write them down with running totals of "has minus wants". The free number is subtracted from every total.

> [!HINT] Hint 3: almost the whole plan
> Let S_i be the running total up to child i. With t units from child 1 to child n, the cost is the sum of |S_i − t| over all i. Read the S_i as points on a line. You are looking for the point t with the smallest total distance to all of them.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 7, not 10 (the row) and not 8
- [ ] One child gives 0
- [ ] I can say why the steps can really be done, although a child may have nothing to give at first
- [ ] I can explain my choice of t without calculus
- [ ] All my sums are `long`

## 3. Interview script: understand the problem (≈4 min)

**Me:** Children in a circle, each has some food and wants some food. One step moves one unit to a neighbour. I minimize the number of steps. Is child 1 a neighbour of child n?

**Interviewer:** Yes, the table is round.

**Me:** And a child can only give away what it has at that moment?

**Interviewer:** Yes. Is that a problem?

**Me:** I'm not sure yet. A child with 0 units may have to pass food on. It would have to wait for it first. I'll come back to this. My first idea is: whoever has too much gives each unit to the nearest child who needs one.

**Interviewer:** Is that optimal?

**Me:** Let me try to break it. Seven children. Child 1 has 2 too many and child 3 has 1 too many. Child 2 needs 1, child 6 needs 2.

```text
child              1   2   3   4   5   6   7
has - wants       +2  -1  +1   0   0  -2   0

nearest first:    1 -> 2 (1 step),  1 -> 7 -> 6 (2 steps),
                  3 -> 4 -> 5 -> 6 (3 steps)              6 steps
better:           3 -> 2 (1 step),  two units 1 -> 7 -> 6
                  (2 steps each)                          5 steps
```

**Me:** Child 1 served child 2, because it was near. Then child 3 had to send its unit far away. So "nearest first" is wrong. I should stop thinking about single units. How many units cross between two neighbours? That's what I pay for.

**Interviewer:** How would you find these numbers?

**Me:** In a row, it's forced. In Example 2, the first child has 3 too many, so 3 units must cross to the right. The first two have 4 too many together, so 4 units cross behind child 2. In the circle, some of it can leave in the other direction. That's the decision.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Trying n candidates with n steps each is 4 · 10^10, too many. O(n log n) is fine. |
| 0 ≤ a_i, b_i ≤ 10^6 | A running total can reach 10^5 · 10^6 = 10^11: `long`. Values that large cannot be tried one by one. |
| The total amount is correct | After the last child, the running total is 0. A solution always exists. |
| One unit per step, only to a neighbour | The cost is the number of units times the distance they travel. |
| Time limit 1 s | 400,000 numbers: buffered input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Child 1 and child n are neighbours | One flow can be chosen freely. That is the whole difference from a row. |
| A child can only give what it has | I have to show that the steps can be put into a possible order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| With n = 1 nothing has to be done | The amounts are equal, because the total is correct. The formula gives 0. |
| With n = 2 the two children are neighbours twice | It makes no difference: using both connections in the same direction costs the same. |

### Edge cases I will keep in mind

- One child: has 4, wants 4.
- Two children: `5 1` and `2 4`.
- Nothing to do: `2 0 7` and `2 0 7`.
- The short way goes over the end of the list: `1 0 0 0` and `0 0 0 1`.
- Food must pass a child with an empty plate: `0 0 2 0` and `2 0 0 0`.
- Large amounts: `1000000 1000000 0 0` and `0 0 1000000 1000000`.

## 4. Think out loud: from first idea to best solution

> "I describe a plan by the flow between neighbours. One flow is free, all others follow. So the problem has a single unknown number t. First I try all values of t. Then I show that only n values can be the best one. Then I see that the best value is a well-known one: the median. And the median can be found by sorting, or a bit faster by quickselect."

### Approach 1: Try every amount between child 1 and child n (too slow)

#### What I say out loud

> "Let t be the number of units that child 1 gives to child n. A negative t means that child 1 receives. Once t is fixed, the circle is a row, and in a row every flow is forced. The cost is the sum of the absolute flows. I try all values of t that make sense and take the cheapest."

#### Intuition

Let d_i be what child i has minus what it wants. Add these up from the left: S_i = d_1 + … + d_i. Such a running total is called a **prefix sum**. (See [[a2-prefix-suffix|Prefix Sum & Suffix Sum]].)

In a row, S_i is exactly the number of units that must cross from child i to child i + 1. The first i children together have S_i too many, and there is no other way out.

In the circle, there is one more way out, over the edge between child 1 and child n. If t units leave there, only S_i − t have to cross behind child i:

```text
              child 1        gives t = 3 to child 5
             /       \
      3 - t = 0       t = 3           S    3   4   3   0   0
           /           \              S-3  0   1   0  -3  -3
      child 2       child 5
           \           /              a negative flow goes the
      4 - t = 1      0 - t = -3       other way: child 5 gives
             \       /                3 units to child 4
        child 3 - child 4
             3 - t = 0
```

The five numbers S_i − t include the edge between child n and child 1 as well: S_n is 0, because the total is correct, so |S_n − t| = |t|. The cost of the whole plan is

**cost(t) = |S_1 − t| + |S_2 − t| + … + |S_n − t|.**

#### Algorithm

1. Compute the prefix sums of a_i − b_i.
2. Find the smallest and the largest one.
3. For each t from the smallest to the largest: compute the cost, and keep the lowest.

#### Why it is correct

- **No plan is cheaper.** Take any plan. For each pair of neighbours, let the flow be the units that cross in one direction minus those that cross back. The number of steps is at least the sum of the absolute flows. Let t be the flow from child 1 to child n. Child 1 must end up right, so its flow to child 2 is S_1 − t. Then the same holds for child 2, and so on. So each plan costs at least cost(t) for its t.
- **The cheapest t can really be done.** Assume that at least one flow is 0. (Approach 2 shows that a cheapest t of this kind exists.) Then the food does not run all around the circle. Look at any child that still has to give something. If it still expects food from a neighbour, go to this neighbour, and continue like this. This walk never turns around, because each edge is used in one direction only. It cannot go all around either, because of the edge with flow 0. So it ends at a child that still has to give, but expects nothing any more. This child owns what it wants plus what it has to give. So it can give one unit now. Repeat until everything is delivered. No unit crosses an edge twice for nothing, so the number of steps is exactly cost(t).
- **Values outside the range are never better.** If t is larger than all S_i, then lowering t by 1 brings it closer to all of them. The same holds on the other side.

#### Dry run

Example 2: d = 3, 1, −1, −3, 0, so S = 3, 4, 3, 0, 0. The smallest value is 0, the largest is 4.

| t | Flows S_i − t | Cost | Best so far |
|---|---|---|---|
| 0 | 3, 4, 3, 0, 0 | 10 | 10 |
| 1 | 2, 3, 2, −1, −1 | 9 | 9 |
| 2 | 1, 2, 1, −2, −2 | 8 | 8 |
| 3 | 0, 1, 0, −3, −3 | 7 | 7 |
| 4 | −1, 0, −1, −4, −4 | 10 | 7 |

Prints 7. The first row is the solution without the round table: nothing crosses between child 1 and child 5.

#### Java code

```java title="Approach 1: try every amount (only for small amounts)"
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
        int n = nextInt();
        long[] prefix = new long[n];                 // prefix[i]: has minus wants, children 1..i+1 together
        for (int i = 0; i < n; i++) prefix[i] = nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        System.out.println(tryEveryAmount(prefix));
    }

    static long tryEveryAmount(long[] prefix) {
        long low = prefix[0], high = prefix[0];
        for (long p : prefix) {
            low = Math.min(low, p);
            high = Math.max(high, p);
        }
        long best = Long.MAX_VALUE;
        for (long t = low; t <= high; t++) {
            best = Math.min(best, cost(prefix, t));
        }
        return best;
    }

    /** The number of steps if child 1 gives t units to child n. */
    static long cost(long[] prefix, long t) {
        long steps = 0;
        for (long p : prefix) steps += Math.abs(p - t);
        return steps;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · R)**, where R is the largest minus the smallest prefix sum, plus 1. R can be about 10^11: 100,000 children have 10^6 units each and want nothing, and the other 100,000 want 10^6 each. Then it would be 2 · 10^16 steps.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "Look at the costs: 10, 9, 8, 7, 10. The cost changes evenly, and it turns at t = 3. That's one of the prefix sums. Between two neighbouring prefix sums, each term |S_i − t| changes by exactly 1 per step, always in the same direction. So the cost is a straight line there. A straight line has its lowest point at one of its ends. So I only need to try the prefix sums themselves."

### Approach 2: Try only the prefix sums (too slow)

#### What I say out loud

> "Between two neighbouring prefix sums, the cost is a straight line. So some cheapest t is equal to a prefix sum. There are at most n different ones. I compute the cost for each of them. That's O(n²), no matter how large the amounts are."

#### Intuition

Draw the values S_i as points on a line, and t as a walker. The cost is the sum of the distances from the walker to all points. One step to the right changes each distance by 1: the points on the left get farther away, those on the right come closer.

```text
S on a line       0   1   2   3   4
                  o           o   o
                  o           o

walker at 1, step to the right:   2 points farther, 3 points closer:  -1
walker at 2, step to the right:   2 points farther, 3 points closer:  -1
walker at 3, step to the right:   4 points farther, 1 point closer:   +3
```

As long as the walker passes no point, the balance stays the same. It only changes at a point.

In terms of the food, t = S_i means that nothing crosses between child i and child i + 1. So there is a best plan in which one pair of neighbours exchanges nothing. The circle can be cut there. This is the fact that was still missing in the proof of Approach 1.

#### Algorithm

1. Compute the prefix sums.
2. For each prefix sum t, compute the cost, and keep the lowest.

#### Why it is correct

Take a cheapest t that is not a prefix sum. It lies between two neighbouring prefix sums, because outside of all of them the cost only grows. Within this gap, each step changes the cost by the same amount c. If c were not 0, a step in one of the two directions would be cheaper, but t is already the cheapest. So c is 0, and walking to the end of the gap costs nothing extra. There, t is a prefix sum.

#### Dry run

Example 2: S = 3, 4, 3, 0, 0.

| i | t = S_i | Cost | Best so far | What it means |
|---|---|---|---|---|
| 1 | 3 | 7 | 7 | nothing crosses between 1 and 2 |
| 2 | 4 | 10 | 7 | nothing crosses between 2 and 3 |
| 3 | 3 | 7 | 7 | nothing crosses between 3 and 4 |
| 4 | 0 | 10 | 7 | nothing crosses between 4 and 5 |
| 5 | 0 | 10 | 7 | nothing crosses between 5 and 1: the plain row |

Prints 7.

#### Java code

```java title="Approach 2: try the prefix sums (only for small n)"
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
        int n = nextInt();
        long[] prefix = new long[n];                 // prefix[i]: has minus wants, children 1..i+1 together
        for (int i = 0; i < n; i++) prefix[i] = nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        System.out.println(tryPrefixSums(prefix));
    }

    static long tryPrefixSums(long[] prefix) {
        long best = Long.MAX_VALUE;
        for (long t : prefix) best = Math.min(best, cost(prefix, t));
        return best;
    }

    /** The number of steps if child 1 gives t units to child n. */
    static long cost(long[] prefix, long t) {
        long steps = 0;
        for (long p : prefix) steps += Math.abs(p - t);
        return steps;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²)**: n candidates with n terms each. For n = 200,000 that is 4 · 10^10 steps, several minutes at a rough 10^8 per second.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "The picture with the walker tells me more than I have used. A step to the right pays off as long as more points are on the right than on the left. It stops paying off when both sides are equal in number. So I don't need the costs at all to find the best place. I only have to count points. The best place is the one in the middle of the sorted list: the median."

### Approach 3: The median of the prefix sums (recommended)

#### What I say out loud

> "The sum of the distances to a set of points is smallest at their median. So I sort the prefix sums, take the one in the middle as t, and compute the cost once. The size of the numbers doesn't matter."

#### Intuition

The **median** is the value in the middle of the sorted list. With an even number of values there are two in the middle, and both are equally good here.

A simple picture explains why. Pair the points from the outside to the inside: the smallest with the largest, the second smallest with the second largest, and so on.

```text
sorted S       0      0      3      3      4
               |      |      |      |      |
               |      '------+------'      |      pair (0, 3): at least 3
               '-------------+-------------'      pair (0, 4): at least 4
                             |
                          median 3                alone:       at least 0
```

A walker between the two points of a pair has a total distance to them that is exactly the length of the pair. Outside, the distance is larger. The median lies between the points of every pair. So it pays the minimum for all pairs at the same time: 4 + 3 + 0 = 7.

#### Algorithm

1. Compute the prefix sums of a_i − b_i as `long`.
2. Sort them. Let t be the value at index n / 2.
3. Print the sum of |S_i − t|.

#### Why it is correct

**The sum is the answer.** Approach 1 has shown that the answer is the smallest value of cost(t).

**The median gives the smallest value.** This is a lower bound that is reached. For a pair with the values p ≤ q, every t satisfies |p − t| + |q − t| ≥ q − p. This is the distance between the two points, and a way over t cannot be shorter. Add this up for all pairs of the sorted list. No t can be cheaper than this sum. For the value at index n / 2, p ≤ t ≤ q holds in every pair, so each inequality becomes an equality. If n is odd, the value in the middle has no partner, and its own distance is 0. If n is even, t is itself one of the two points of the innermost pair.

**The plan can be carried out.** The median is one of the S_i. So at least one flow is 0, and the argument from Approach 1 gives an order of the steps in which nobody gives away food that isn't there.

**The 30-second version to say to the interviewer:**

> "Let S_i be the surplus of the first i children. If child 1 gives t units to child n, then S_i − t units cross behind child i. The number of steps is the sum of |S_i − t|, a sum of distances on a line. Pair the points from outside to inside: each pair costs at least its own length, and the median reaches this for all pairs at once. So t is the median. Then one flow is zero, so the food never runs in a full circle, and the steps can be ordered. Sorting makes it O(n log n)."

#### Dry run

Example 2.

| Step | Values |
|---|---|
| has − wants | 3, 1, −1, −3, 0 |
| prefix sums S | 3, 4, 3, 0, 0 |
| sorted | 0, 0, 3, 3, 4 |
| t = value at index 5 / 2 = 2 | 3 |

The final loop runs over the sorted list:

| S | Distance to 3 | Steps so far |
|---|---|---|
| 0 | 3 | 3 |
| 0 | 3 | 6 |
| 3 | 0 | 6 |
| 3 | 0 | 6 |
| 4 | 1 | 7 |

Prints 7. The order of the prefix sums is lost by sorting. That does no harm, because a sum does not depend on the order.

#### Java code

```java title="Approach 3: median of the prefix sums (recommended)"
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
        int n = nextInt();
        long[] prefix = new long[n];                 // prefix[i]: has minus wants, children 1..i+1 together
        for (int i = 0; i < n; i++) prefix[i] = nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        Arrays.sort(prefix);
        long median = prefix[n / 2];
        System.out.println(cost(prefix, median));
    }

    /** The number of steps if child 1 gives t units to child n. */
    static long cost(long[] prefix, long t) {
        long steps = 0;
        for (long p : prefix) steps += Math.abs(p - t);
        return steps;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: the prefix sums and the final loop are O(n), sorting is O(n log n). For n = 200,000, n · log₂ n is about 3.5 million. The bound for sorting a `long` array describes current OpenJDK versions, where it holds for all inputs. It is a statement about this implementation, not a rule of the language.

#### Space complexity

**O(n)** for the prefix sums.

#### The bridge to the next approach

> "This is what I'd hand in. One remark: I sort everything, but I use only one value, the one in the middle. The order of the others is never needed. Finding a single value by its rank can be done without sorting: split the values around a random one, and go on only in the part that contains the middle."

### Approach 4: Find the median with quickselect

#### What I say out loud

> "The prefix sums and the cost stay the same. Only the median is found differently. I pick a random value as the pivot and split the array into smaller, equal and larger values. If the middle index falls into the equal part, I'm done. Otherwise I continue in the part that contains it."

#### Intuition

This is **quickselect**. The lesson [[a3-quickselect|Quickselect]] explains it in detail. Each round throws away the part that cannot contain the middle index. With random pivots, the part that remains shrinks quickly on average, so the total work is a small multiple of n.

Here it is important to split into **three** parts. Many prefix sums can be equal, for example if most children have what they want. If equal values were always put on one side, each round could remove only one of them.

#### Algorithm

1. Compute the prefix sums. Let k = n / 2, and let the range be the whole array.
2. Choose a random value in the range as the pivot. Move smaller values to the front of the range, larger ones to its end.
3. If k is in the front part, continue there. If it is in the end part, continue there. Otherwise the pivot is the median.
4. Compute the cost for the median.

#### Why it is correct

**Invariant:** the value that would stand at index k in the sorted array is always in the range `low..high`. After splitting, every position in the front part belongs to a smaller value, and every position in the end part to a larger one. So k tells which part contains the value. The equal part always has at least one value, the pivot. So the range gets smaller in each round, and the loop ends.

#### Dry run

Example 2, k = 2. The pivot is random. This run assumes the pivots 4, 0 and 3:

| Range | Pivot | Array after splitting | Equal part | k = 2 is |
|---|---|---|---|---|
| 0..4 | 4 | 3, 3, 0, 0, 4 | 4..4 | in the front part: 0..3 |
| 0..3 | 0 | 0, 0, 3, 3, 4 | 0..1 | in the end part: 2..3 |
| 2..3 | 3 | 0, 0, 3, 3, 4 | 2..3 | in the equal part: the median is 3 |

The cost for t = 3 is 7. With the pivot 3 in the first round, one round would be enough.

#### Java code

```java title="Approach 4: median with quickselect"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        long[] prefix = new long[n];                 // prefix[i]: has minus wants, children 1..i+1 together
        for (int i = 0; i < n; i++) prefix[i] = nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        System.out.println(cost(prefix, kthSmallest(prefix, n / 2)));
    }

    /** The value that would stand at index k if a was sorted. Changes the order of a. */
    static long kthSmallest(long[] a, int k) {
        Random random = new Random();
        int low = 0, high = a.length - 1;            // index k is always inside low..high
        while (true) {
            long pivot = a[low + random.nextInt(high - low + 1)];
            int less = low, more = high, i = low;
            while (i <= more) {                      // low..less-1 smaller, less..i-1 equal, more+1.. larger
                if (a[i] < pivot) swap(a, less++, i++);
                else if (a[i] > pivot) swap(a, i, more--);
                else i++;
            }
            if (k < less) high = less - 1;
            else if (k > more) low = more + 1;
            else return pivot;
        }
    }

    static void swap(long[] a, int i, int j) {
        long value = a[i];
        a[i] = a[j];
        a[j] = value;
    }

    /** The number of steps if child 1 gives t units to child n. */
    static long cost(long[] prefix, long t) {
        long steps = 0;
        for (long p : prefix) steps += Math.abs(p - t);
        return steps;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n) expected**, if the pivots are chosen at random. **O(n²) in the worst case**, if the pivot is very often one of the most extreme values. The input cannot force this, because the choice does not depend on it. It would take bad luck in very many rounds.

#### Space complexity

**O(n)** for the prefix sums. The splitting happens inside the array.

#### The bridge to the alternative

> "Both versions depend on knowing the fact about the median. If I didn't remember it in the interview, could I still get a fast solution? The costs were 10, 9, 8, 7, 10: first they fall, then they rise. For such a sequence I can search the lowest point with a binary search over t."

### Alternative: Binary search for the lowest cost

#### What I say out loud

> "The cost falls up to the best t and rises afterwards. For any t, I compare cost(t) with cost(t + 1). If the next one is cheaper, the best t is further right. Otherwise it's here or further left. That halves the range each time."

#### Intuition

One step to the right makes the points on the left farther and those on the right closer. The more points I have passed, the less a step pays off. So once a step does not pay off any more, no later one will. A sum with this property is called **convex**: its graph looks like a valley without a second low point.

So the question "is cost(t) ≤ cost(t + 1)?" is answered with no, no, …, no, yes, yes, …. That is a case for [[a3-binary-search|binary search]].

#### Algorithm

1. Start with the range from the smallest to the largest prefix sum.
2. Take the middle t. If cost(t) ≤ cost(t + 1), keep the left half including t. Otherwise keep the right half without t.
3. When one value is left, print its cost.

#### Why it is correct

**Invariant:** the range contains a cheapest t. If cost(t) ≤ cost(t + 1), then no value to the right of t is cheaper than t, because the steps never get better again. Otherwise t + 1 is cheaper than t, and all values to the left of t cost at least as much as t: there, every step to the right still paid off.

#### Dry run

Example 2.

| Range | Middle t | cost(t) | cost(t + 1) | Decision |
|---|---|---|---|---|
| 0..4 | 2 | 8 | 7 | the next one is cheaper: 3..4 |
| 3..4 | 3 | 7 | 10 | keep the left half: 3..3 |

One value is left: t = 3, cost 7.

#### Java code

```java title="Alternative: binary search for the lowest cost"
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
        int n = nextInt();
        long[] prefix = new long[n];                 // prefix[i]: has minus wants, children 1..i+1 together
        for (int i = 0; i < n; i++) prefix[i] = nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        System.out.println(bySlope(prefix));
    }

    static long bySlope(long[] prefix) {
        long low = prefix[0], high = prefix[0];
        for (long p : prefix) {
            low = Math.min(low, p);
            high = Math.max(high, p);
        }
        while (low < high) {                         // a cheapest amount is always inside low..high
            long mid = low + (high - low) / 2;
            if (cost(prefix, mid) <= cost(prefix, mid + 1)) high = mid;
            else low = mid + 1;
        }
        return cost(prefix, low);
    }

    /** The number of steps if child 1 gives t units to child n. */
    static long cost(long[] prefix, long t) {
        long steps = 0;
        for (long p : prefix) steps += Math.abs(p - t);
        return steps;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log R)**, with R as in Approach 1. For R = 10^11 there are at most 37 rounds with two sums each. For n = 200,000 that is about 15 million terms. That fits into the limit.

#### Space complexity

**O(n)** for the prefix sums.

**When it is useful:** if the cost of an edge is not the number of units, but for example its square, or if the edges have different prices. The median rule is then no longer right, but the graph of the cost is still a valley.

## 5. Comparison table

n = number of children (at most 200,000), R = range of the prefix sums (up to about 10^11). Only quickselect uses random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every amount | O(n · R) | O(n · R) | O(n) |
| 2. Only the prefix sums | O(n²) | O(n²) | O(n) |
| 3. Median by sorting | O(n log n) | O(n log n) | O(n) |
| 4. Median by quickselect | O(n), with random pivots | O(n²) | O(n) |
| Alternative: binary search on t | O(n log R) | O(n log R) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every amount | Shows the single unknown | Depends on the size of the amounts | To explain the model |
| 2. Only the prefix sums | Independent of the amounts | Quadratic | Up to a few thousand children |
| 3. Median by sorting | Very short; no luck involved | Sorts more than needed | The answer |
| 4. Median by quickselect | Linear on average | More code; rare bad runs are possible | Huge inputs, or if asked for O(n) |
| Alternative: binary search on t | Needs no fact about the median; works for other cost rules | More rounds over the array | If the cost of an edge is another convex rule |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code has three loops and one sort. The value of the answer lies in the explanation.

**Is it optimal?** Every a_i and b_i can change the result, so in the worst case a program must read essentially all of them: Ω(n). Quickselect reaches this on average. The sorted version is slower by a factor of log n, about 18 here.

**When another one is better in practice:** the binary search is the one to remember for changed cost rules.

**When to stop:** after Approach 3. Mention quickselect in one sentence, and write it only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I need only one array. First I store what each child has. Then I subtract what the child wants. Then I turn it into prefix sums, all in place."

> "The array is `long`. A prefix sum can reach 10^11."

> "I sort the prefix sums. The median is at index n / 2. For an even n this is the upper one of the two in the middle, and both give the same cost."

> "The cost function takes t and adds the distances. I don't handle the edge between child n and child 1 separately. The last prefix sum is 0, and its distance |0 − t| is exactly this edge."

### Testing out loud

**Normal case:** Example 1. d = 1, 1, −2, so S = 1, 2, 0. Sorted 0, 1, 2, median 1. Cost 1 + 0 + 1 = 2. t = 1 means that child 1 gives one unit to child 3, as in the explanation of the statement. Correct.

**One child:** 4 and 4. S = 0, median 0. Prints 0. Correct.

**Two children:** `5 1` and `2 4`. S = 3, 0. Sorted 0, 3, and index 1 gives 3. Cost 3 + 0 = 3. Correct: 3 units move to the neighbour.

**Nothing to do:** `2 0 7` twice. S = 0, 0, 0. Prints 0. Correct.

**Over the end of the list:** `1 0 0 0` and `0 0 0 1`. S = 1, 1, 1, 0. Median 1, cost 1. Correct: child 1 gives directly to child 4.

**Passing an empty plate:** `0 0 2 0` and `2 0 0 0`. S = −2, −2, 0, 0. Sorted the same, index 2 gives 0. Cost 4. Two units travel over child 2, which has nothing at first: child 3 gives a unit, then child 2 passes it on. Correct.

**Large amounts:** `1000000 1000000 0 0` and `0 0 1000000 1000000`. S = 1000000, 2000000, 1000000, 0. Median 1000000, cost 2000000. Correct: child 1 gives to child 4, child 2 to child 3.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Round table, one unit per step, total is correct |
| Break "nearest first" | 4 min | Seven children, 6 steps against 5 |
| Flows in a row | 4 min | Prefix sums as forced flows |
| The circle | 6 min | One free number t, the cost formula |
| The best t | 7 min | Only prefix sums, then the median by pairs |
| Code | 5 min | One array, sort, one sum |
| Trace | 4 min | Example 2, n = 1, n = 2 |
| Challenges and follow-ups | the rest, about 11 min | Can the steps be done, other costs, O(n) |

**Where the time should go:** into the step from units to flows. After that, the problem is one line of mathematics.

**If you get stuck:**

1. Solve the row first. Say "the first i children have S_i too many, so S_i units must cross here".
2. For the circle, give the unknown flow a name and write all other flows with it. Do not look for its value yet.
3. If you don't remember the median, compute the costs for all t in Example 2 and look at the shape. The binary search follows from it.

## 9. Interviewer challenges

### About correctness

#### Your formula counts flows. But a child can only give what it has. Can the steps really be done?

**What they are testing:** whether you check that a lower bound is reached by a legal plan.

**How to reason:** look for a child who can start, and ask what could prevent it.

**What I say:** "At any time I look for a child that still has to give but expects nothing any more. It owns everything it needs plus everything it still has to give, so it can give a unit. Such a child exists: from a child that has to give, I walk to a neighbour from whom it expects food, and so on. Each edge is used in one direction only, so I can't turn around. And I can't go around the whole table, because one flow is 0. So the walk ends."

**Nuance:** a full circle would be a real problem. Suppose all plates are empty and every child should give one unit to the right. Nobody can start. But such a plan is never the cheapest: removing one unit from all flows of a circle saves n steps.

#### Why the median, and not the average?

**What they are testing:** whether you mix up two well-known facts.

**How to reason:** use the walker. What matters is how many points are on each side, not how far away they are.

**What I say:** "If I take one step, each point changes its distance by 1, no matter how far away it is. So only the numbers of points on both sides count. They are balanced at the median. In Example 2 the average of the prefix sums is 2, and the cost there is 8, not 7. The average would be right if the cost was the sum of the squared distances."

**Nuance:** in Example 1 the average and the median are both 1, so this mistake passes the example. The problem [[cses-stick-lengths|Stick Lengths]] uses the same fact about the median in its pure form.

#### Would the answer change if you started counting at another child?

**What they are testing:** whether the special role of child 1 is only a matter of notation.

**How to reason:** see what happens to the prefix sums when the start moves.

**What I say:** "No. If I start at child 2, every prefix sum becomes smaller by d_1, and the one that was S_1 becomes the last one with the value 0. So all points move by the same distance. The median moves with them, and the distances between them stay the same."

**Nuance:** this is also a good test for the program: rotate the input or reverse it, and the output must not change.

### About the implementation

#### How large can your numbers get?

**What they are testing:** overflow, with a number and not a feeling.

**How to reason:** build the worst input: all surplus on one side.

**What I say:** "The first half of the children have 10^6 each and want nothing, the second half the opposite. The largest prefix sum is 10^5 · 10^6 = 10^11. The answer is n² / 8 · 10^6, which is 5 · 10^15 for n = 200,000. Both need a `long`, and there is a lot of space left up to 9.2 · 10^18."

**Nuance:** I ran this input with `int` prefix sums and a `long` total. It printed 213584751785728 instead of 5000000000000000. No exception, only a wrong number.

## 10. Follow-up questions the interviewer might ask

**"The children sit in a row, not in a circle."**
Then t must be 0. The answer is the sum of |S_i|. O(n) time. The a_i have to be stored until the b_i arrive in the next line, but no sorting is needed.

**"The edges have different prices: a unit over edge i costs w_i."**
The cost becomes the sum of w_i · |S_i − t|. The best t is the weighted median: sort the S_i, and stop where the prices so far reach half of the total. O(n log n) time, O(n) space. The binary search works as well.

**"Print the steps, not only their number."**
Compute the flows for the median. Cut the circle at an edge with flow 0. Then process a child as soon as everything it expects has arrived, like in a topological order. If a transfer of many units counts as one line of output, there are at most n − 1 lines: O(n) time after sorting.

**"The total is not correct: there is more food than wanted, and leftovers may stay anywhere."**
Then S_n is no longer 0, and each child may keep any surplus. The flows are no longer determined by one number. This is a minimum-cost flow on a circle. I would first solve it for a row with dynamic programming or a priority queue, and then think about the circle.

**"The amounts change, and I need the answer after each change."**
One change at child i changes all prefix sums from i on, so sorting again costs O(n log n) per change. If the changes always move units from a child to its right neighbour, only one prefix sum changes. Then two balanced halves with their sums, as for a sliding median, need O(log n) per change. See [[cses-sliding-window-cost|Sliding Window Cost]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sending each unit to the nearest child in need.** For seven children with `2 0 1 0 0 0 0` and `0 1 0 0 0 2 0`, this gives 6 steps instead of 5.
- **Forgetting that the table is round.** The sum of |S_i| is the answer for a row. Example 1 then gives 3 instead of 2, and Example 2 gives 10 instead of 7.
- **Using the average instead of the median.** Example 2 then gives 8. Example 1 still gives 2, so the mistake is easy to miss.
- **Taking the median of the differences a_i − b_i.** The flows are the running totals, not the differences.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Taking `prefix[n / 2]` without sorting first
> Example 1 then gives `3`. In Example 2 the unsorted value in the middle happens to be 3, the right median, and the output is correct.

> [!MISTAKE] Sorting the differences, and forgetting to add them up
> Without the prefix sums, Example 1 gives `3` and Example 2 gives `8`.

- **`int` for the prefix sums or for the total.** The largest inputs then give wrong numbers without an error message.
- **Quickselect with only two parts.** With many equal prefix sums, for example all 0, each round may remove only one value, and the time becomes O(n²).
- **Going on in the wrong part.** `k <= less` instead of `k < less` cuts off the equal part. In both examples the range became empty, and the program ended with an exception.

## 12. Pattern recognition

**The pattern:** describe a transport problem by the flows over the edges. In a row, the flows are prefix sums. A circle adds one free number. The cost is a sum of distances to points on a line, and the median minimizes it.

**Signals in the problem statement:**

- Things move between neighbours, one unit and one step at a time.
- The totals fit exactly, so nothing remains at the end.
- The places form a row or a circle.
- The cost is the number of units times the distance.

**Related problems in this list:**

- [[cses-stick-lengths|Stick Lengths]]: the median as the point with the smallest total distance, without a circle.
- [[cses-coin-arrangement|Coin Arrangement]]: prefix sums as flows in a grid with two rows.
- [[nc-gas-station|Gas Station]]: running totals of "gain minus cost" around a circle.
- [[cses-sliding-window-cost|Sliding Window Cost]]: the sum of distances to the median, for a moving window.
- [[nc-kth-largest-element-in-array|Kth Largest Element in an Array]]: quickselect in its pure form.

**Takeaway:** if many small steps are to be counted, count what crosses each border instead. The borders often determine each other, and the problem shrinks to one unknown number.

## 13. 60-second revision card

**Key insight:** S_i = surplus of the first i children. If child 1 gives t units to child n, then S_i − t units cross behind child i. The cost is the sum of |S_i − t|, and the median of the S_i is the best t.

**Invariant:** after child i, the flow to the next child is exactly what the first i children have too much, minus what left on the other side.

**Complexity:** O(n log n) time with sorting, O(n) expected with quickselect, O(n) space.

**Code skeleton:**

```java title="Food Division: the core"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // use fast input when you submit
        int n = in.nextInt();
        long[] prefix = new long[n];
        for (int i = 0; i < n; i++) prefix[i] = in.nextInt();
        for (int i = 0; i < n; i++) prefix[i] -= in.nextInt();
        for (int i = 1; i < n; i++) prefix[i] += prefix[i - 1];
        Arrays.sort(prefix);
        long median = prefix[n / 2], steps = 0;
        for (long p : prefix) steps += Math.abs(p - median);
        System.out.println(steps);
    }
}
```

**Main traps:**

- The table is round: |S_i| alone is the answer for a row.
- Median, not average.
- Sort the prefix sums, not the differences.
- `long` everywhere.

**What to say in one breath:** "The first i children have S_i units too many. In a row, that's what must cross to the next child. In the circle, child 1 can give t units to child n, and then S_i − t cross. So the cost is the sum of the distances from t to all S_i, and the median is the best choice. One flow becomes zero, so the steps can be put in order. Sort, take the middle, add up. O(n log n)."
