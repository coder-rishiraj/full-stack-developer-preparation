---
problemId: cses-concert-tickets
title: Concert Tickets
source: cses
sourceUrl: https://cses.fi/problemset/task/1091
difficulty: easy
patterns: [sorting-searching, ordered-set, binary-search, union-find]
relatedLessons: [c1-treemap, a3-lower-upper-bounds, a3-binary-search, a8-union-find, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

There are n concert tickets, each with a price. Then m customers come to the counter, one after another. Each customer names a limit: the most they will pay. The customer gets the most expensive ticket that is still there and does not cost more than the limit. That ticket is gone afterwards. If no remaining ticket fits, the customer gets nothing.

For each customer, in the order they arrive, print the price they pay, or -1. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `5 3`, then the prices `5 3 7 8 5`, then the limits `4 8 3`
- Output: `3`, `8`, `-1`, one per line
- Why: with a limit of 4, only the ticket for 3 fits. With a limit of 8, the ticket for 8 is the nearest. The third customer could pay 3, but that ticket is sold, so the answer is -1.

**Example 2** (an extra example)

- Input: `4 4`, then `5 5 8 3`, then `6 6 6 9`
- Output: `5`, `5`, `3`, `8`
- Why: there are two tickets for 5, so the first two customers both pay 5. The third has the same limit but only finds the ticket for 3.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- 1 ≤ h_i, t_i ≤ 10^9, for the ticket prices h and the limits t.
- The limits are given in the order in which the customers arrive.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the direct method first. Count its steps for n = m = 2 · 10^5.
3. Name the two things that happen for every customer. Which of them is slow in your program?
4. Test with Example 2. It contains a situation that Example 1 does not show.

> [!HINT] Hint 1: a small nudge
> For each customer you do two things: find a ticket, and take it away. It is easy to make one of them fast. Look for a way in which both are fast.

> [!HINT] Hint 2: the kind of tool you need
> You need a collection that stays in sorted order while elements are removed, and that can answer "what is the largest element that is not above this limit?". Java's library has one. Remember that two tickets can have the same price.

> [!HINT] Hint 3: almost the whole plan
> Use a `TreeMap` from price to the number of tickets left at that price. For each customer, ask for `floorKey(limit)`. If it is `null`, print -1. Otherwise print that price and lower its count by one. When the count reaches 0, remove the price from the map.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3 8 -1` for Example 1 and `5 5 3 8` for Example 2
- [ ] I can say what a search costs and what a removal costs in my program
- [ ] I know what happens when the last ticket of a price is sold
- [ ] I can explain why the customers must be handled in the given order

## 3. Interview script: understand the problem (≈3 min)

**Me:** So this is a counter that sells tickets. A customer says 8, and I give them the ticket whose price is closest to 8 from below. May it be exactly 8?

**Interviewer:** Yes. It must not exceed the limit, so equal is fine.

**Me:** Do I have any choice in who gets which ticket? For example, could I give someone a cheaper ticket so that a later customer gets one too?

**Interviewer:** No. The rule decides.

**Me:** Good, then nothing is being optimized. I have to simulate a process, and the only question is speed. Can two tickets have the same price?

**Interviewer:** What does the example say?

**Me:** There are two tickets for 5 in it. So yes, and they are two separate tickets. Selling one must leave the other. Let me go through the example: prices 5, 3, 7, 8, 5. The first customer has 4 and pays 3. The second has 8 and pays 8. The third has 3, and the only ticket for 3 is sold, so -1.

**Interviewer:** Right. What if you processed the customers in a different order?

**Me:** Then the result could change. Take one ticket for 5 and the limits 8 and 5. In this order the first customer gets the ticket and the second gets nothing. The other way round, the customer with 5 gets it. So the arrival order is part of the problem, and I can't sort the customers to make my life easier.

**Interviewer:** Good. Up to 200,000 of each, one second.

**Me:** Then for each customer I can afford maybe a few hundred steps, not a look at all tickets.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 2 · 10^5 | Looking at every ticket for every customer is up to 4 · 10^10 steps. O((n + m) log n) is a few million. |
| 1 ≤ h_i, t_i ≤ 10^9 | Prices fit in an `int`. They are too large to use as array indices, one slot per price. |
| Prices are at least 1 | 0 and -1 are never prices, so -1 is a safe answer for "no ticket". |
| Customers arrive one after another | The order of the answers and of the sales is fixed. |
| Time limit 1 s, memory limit 512 MB | Up to 400,000 numbers to read and 200,000 lines to print: use a buffered reader and one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A price equal to the limit is allowed | I search for "at most", not "less than". |
| The rule decides who gets what | It is a simulation. No proof of a best strategy is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Tickets with equal prices are interchangeable | The output shows only prices, so I may store "two tickets for 5" as a number instead of two objects. |

### Edge cases I will keep in mind

- The limit is exactly a ticket's price.
- Every ticket is too expensive.
- More customers than tickets: at the end there is nothing left.
- Several tickets with the same price.
- A customer who gets nothing, followed by one who gets something.
- One ticket and the limits 8, 5: the first customer takes it.
- Prices and limits of 10^9.

## 4. Think out loud: from first idea to best solution

> "The direct way looks at all tickets for every customer. If I sort the tickets, binary search finds the right one quickly. But then I have to take it out of the array, and that is slow. So I look for a structure that stays sorted and allows removal: a balanced search tree, `TreeMap` in Java. And at the end, one trick that avoids the removal and keeps the plain array."

All approaches use Example 2 for the dry run: prices 5, 5, 8, 3 and limits 6, 6, 6, 9. It has two equal prices.

### Approach 1: Look at every ticket for every customer (too slow)

#### What I say out loud

> "I do what the statement says. For each customer I go through all tickets, skip the sold ones and the ones that are too expensive, and remember the dearest one that is left. It is n times m steps, 4 · 10^10 at the limit. That's far too slow, but it is correct, and I can test the faster versions against it."

#### Intuition

A person at the counter without any system would do this: spread out all tickets, compare each with the limit, and hand over the best one.

#### Algorithm

1. Read the prices. Mark every ticket as unsold.
2. For each customer:
   - go through all tickets and find the unsold one with the highest price that is at most the limit;
   - if there is none, print -1;
   - otherwise print its price and mark it as sold.

#### Why it is correct

- **Only valid answers:** a ticket is accepted only if it is unsold and not above the limit.
- **Cannot miss one:** every ticket is compared, and a dearer one always replaces the best so far. So at the end no fitting ticket is dearer.

#### Dry run

Prices `5 5 8 3` (index 0 to 3), limits `6 6 6 9`.

| Customer | Limit | Unsold tickets | Best | Printed |
|---|---|---|---|---|
| 1 | 6 | 5, 5, 8, 3 | index 0, price 5 (8 is too expensive) | 5 |
| 2 | 6 | 5, 8, 3 | index 1, price 5 | 5 |
| 3 | 6 | 8, 3 | index 3, price 3 | 3 |
| 4 | 9 | 8 | index 2, price 8 | 8 |

#### Java code

```java title="Approach 1: look at every ticket (only for small n and m)"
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
        int n = nextInt(), m = nextInt();
        int[] price = new int[n];
        for (int i = 0; i < n; i++) price[i] = nextInt();
        boolean[] sold = new boolean[n];
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < m; j++) {
            int best = scanTickets(price, sold, nextInt());
            if (best == -1) {
                out.append("-1\n");
            } else {
                sold[best] = true;
                out.append(price[best]).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Index of the most expensive unsold ticket that costs at most limit, or -1. */
    static int scanTickets(int[] price, boolean[] sold, int limit) {
        int best = -1;
        for (int i = 0; i < price.length; i++) {
            if (!sold[i] && price[i] <= limit && (best == -1 || price[i] > price[best])) {
                best = i;
            }
        }
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m)**, where n is the number of tickets and m the number of customers. For each of the m customers, the loop visits all n tickets, also the sold ones. At the limit that is 2 · 10^5 · 2 · 10^5 = 4 · 10^10 checks. With the rough guide of 10^8 simple steps per second, that takes minutes, not one second.

#### Space complexity

**O(n)**: one flag per ticket, next to the prices.

#### The bridge to the next approach

> "Each customer starts from zero, although the tickets hardly change from one customer to the next. What would help? Order. If the tickets are sorted by price, then the ones a customer can afford stand together at the front, and the best one is the last of them. I can find that place with binary search, in about 18 steps instead of 200,000."

### Approach 2: Sorted array with removal (too slow in the worst case)

#### What I say out loud

> "I sort the prices. For each customer, binary search tells me how many tickets cost at most the limit. The last of those is the one to sell. Then I remove it, and everything behind it moves one place to the left. The search is fast now. The removal is not."

#### Intuition

In a sorted array, the tickets that fit a limit form one block at the front:

```text
limit 6        3   5   5 | 8
               fits      | too expensive
                       ^
                       the last one that fits is the dearest one that fits
```

[[a3-binary-search|Binary search]] finds the border `|`. It looks at the middle ticket. If that one fits, the border lies to the right of it, otherwise to the left. Half of the range is gone after each look.

The sold ticket has to disappear, or the next customer would find it again. In an array this means closing the gap.

#### Algorithm

1. Sort the prices. `size = n`.
2. For each customer:
   - `affordable` = the number of prices in the first `size` places that are at most the limit, by binary search;
   - if it is 0, print -1;
   - otherwise print `price[affordable - 1]`, move everything behind it one place to the left, and lower `size` by 1.

#### Why it is correct

**Invariant:** `price[0..size-1]` contains exactly the unsold tickets, in sorted order.

- Closing a gap keeps the order of all other tickets, so the invariant survives each sale.
- **Only valid answers:** the tickets before the border are at most the limit, and all of them are unsold.
- **Cannot miss a better one:** everything behind the border is above the limit, and the last ticket before it is the largest of the rest.

#### Dry run

| Customer | Limit | Array before | affordable | Printed | Array after |
|---|---|---|---|---|---|
| 1 | 6 | 3, 5, 5, 8 | 3 | 5 | 3, 5, 8 (the 8 moved) |
| 2 | 6 | 3, 5, 8 | 2 | 5 | 3, 8 (the 8 moved) |
| 3 | 6 | 3, 8 | 1 | 3 | 8 (the 8 moved) |
| 4 | 9 | 8 | 1 | 8 | empty |

The 8 moved three times before anybody bought it.

#### Java code

```java title="Approach 2: sorted array, binary search, close the gap (only for small n and m)"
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
        int n = nextInt(), m = nextInt();
        int[] price = new int[n];
        for (int i = 0; i < n; i++) price[i] = nextInt();
        Arrays.sort(price);
        int size = n;                                // price[0..size-1] are the unsold tickets, sorted
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < m; j++) {
            int affordable = countAtMost(price, size, nextInt());
            if (affordable == 0) {
                out.append("-1\n");
            } else {
                out.append(price[affordable - 1]).append('\n');
                closeGap(price, affordable - 1, size);
                size--;
            }
        }
        System.out.print(out);
    }

    /** How many of a[0..size-1] are <= limit. The array is sorted, so they are the first ones. */
    static int countAtMost(int[] a, int size, int limit) {
        int lo = 0, hi = size;                       // the answer is between lo and hi
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] <= limit) lo = mid + 1;       // a[0..mid] all fit: at least mid + 1
            else hi = mid;                           // a[mid] is too expensive: at most mid
        }
        return lo;
    }

    /** Removes a[at] by moving everything behind it one place to the left. */
    static void closeGap(int[] a, int at, int size) {
        System.arraycopy(a, at + 1, a, at, size - at - 1);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

An `ArrayList` with `remove(index)` does the same work: it also moves all elements behind the gap.

#### Time complexity

**O(n log n + m · (log n + n))** in the worst case. Sorting costs O(n log n). Each customer costs O(log n) for the search and up to n − 1 moves for the gap.

The worst case is real. With the prices 1 to 200,000 and the limits 1, 2, 3, …, each customer buys the first ticket in the array. I counted 19,999,900,000 moves for that input. Random prices and limits gave about half as many. `System.arraycopy` moves elements much faster than a plain loop, but 2 · 10^10 is still too much to promise in one second. If every customer buys the dearest ticket, nothing moves at all.

#### Space complexity

**O(1)** beyond the array of prices, not counting the working memory of the sort.

#### The bridge to the next approach

> "The search is good, and the removal is the bottleneck. The array insists that neighbours in order are also neighbours in memory, so one gap moves everybody. What if the sorted order is held together by links instead? Then removing one element only changes a few links near it. But a plain linked list can't do binary search. A search tree has both: sorted order through links, and a short path to every element."

### Approach 3: TreeMap from price to count (recommended)

#### What I say out loud

> "I use a `TreeMap`: the key is a price, the value is how many tickets with that price are left. For each customer, `floorKey(limit)` gives me the largest price that is not above the limit, or `null`. I print it and lower the count. When the count reaches zero, I remove the key, because otherwise the next customer would find a price with no tickets. Every operation is O(log n)."

#### Intuition

A `TreeMap` is a map whose keys are always in sorted order. Inside, it is a [[a6-bst|binary search tree]]: at every node, smaller keys are on the left and larger keys on the right. Java keeps the tree balanced (it uses a red-black tree), so the path from the top to any key stays short: O(log n) steps. The [[c1-treemap|TreeMap lesson]] shows how.

Because the keys are ordered, the map can answer questions about neighbours. There are four of them. This is what they return for the keys 3, 5 and 8:

```text
keys on a line:     3       5           8
                                ^
                                limit 6

floorKey(6)   = 5       largest key  <= 6      floorKey(5)   = 5
lowerKey(6)   = 5       largest key  <  6      lowerKey(5)   = 3
ceilingKey(6) = 8       smallest key >= 6      ceilingKey(5) = 5
higherKey(6)  = 8       smallest key >  6      higherKey(5)  = 8
```

For 6, which is not a key, floor and lower agree. For 5, which is a key, they differ: `floorKey` may return the number itself, `lowerKey` may not. Our customer may pay exactly the limit, so we need `floorKey`. If no key qualifies, all four return `null`.

How does the tree find `floorKey(6)`? It walks down from the top and remembers the best key so far:

```mermaid title="floorKey(6) in the tree for the prices 5, 5, 8, 3. Each node is price: count"
flowchart TD
    A["5: 2"] --> B["3: 1"]
    A --> C["8: 1"]
```

Start at 5. It is at most 6, so it is a candidate. Only keys to the right can be better, so go right. 8 is above 6, so it does not count, and we would have to go left from it. There is nothing. The answer is the last candidate, 5. Notice that the walk never looked at the 3. At every node, one half of what is left drops out, as in binary search.

**Why the count?** A map holds each key once. Two tickets for 5 are therefore one entry `5: 2`. A collection that may contain equal elements is called a **multiset**. Java has no such class in its library, and a `TreeMap` from element to count is the usual replacement.

#### Algorithm

1. For each ticket: add 1 to the count of its price.
2. For each customer:
   - `price = floorKey(limit)`;
   - if `price` is `null`, print -1;
   - otherwise print `price` and lower its count by 1. If the count is now 0, remove the key.

#### Why it is correct

**Invariant:** before each customer, the keys of the map are exactly the prices of which at least one ticket is unsold, and each value is the number of unsold tickets at that price.

- It holds at the start, since every ticket was counted.
- A sale lowers one count by 1. If the last ticket of a price is sold, the key goes away. So the invariant holds after the sale too.
- **Only valid answers:** `floorKey` returns a key, so an unsold ticket exists, and the key is at most the limit.
- **Cannot miss a better one:** `floorKey` returns the largest such key, and all unsold prices are keys.
- The customers are handled in the order of the input, as the statement demands.

**The 20-second version to say to the interviewer:**

> "The map always contains exactly the prices that still have tickets, with their counts. `floorKey` returns the largest of them that is not above the limit, which is the rule in the statement. After a sale I lower the count and drop the key at zero, so the map is right again for the next customer. That's O(log n) per ticket and per customer."

#### Dry run

| Customer | Limit | Map before | floorKey | Printed | What happens to the map | Map after |
|---|---|---|---|---|---|---|
| 1 | 6 | 3:1, 5:2, 8:1 | 5 | 5 | count 2 becomes 1, the key stays | 3:1, 5:1, 8:1 |
| 2 | 6 | 3:1, 5:1, 8:1 | 5 | 5 | count 1 becomes 0, so 5 is removed | 3:1, 8:1 |
| 3 | 6 | 3:1, 8:1 | 3 | 3 | 3 is removed | 8:1 |
| 4 | 9 | 8:1 | 8 | 8 | 8 is removed | empty |

Compare customers 1 and 2. The first leaves the key 5 in the map, the second takes it out. The third customer has the same limit and now falls through to 3.

#### Java code

```java title="Approach 3: TreeMap from price to count (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeMap;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        TreeMap<Integer, Integer> unsold = new TreeMap<>();   // price -> tickets left at this price
        for (int i = 0; i < n; i++) {
            unsold.merge(nextInt(), 1, Integer::sum);
        }
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < m; j++) {
            Integer price = unsold.floorKey(nextInt());       // the largest price <= the limit, or null
            if (price == null) {
                out.append("-1\n");
                continue;
            }
            out.append(price).append('\n');
            int left = unsold.get(price) - 1;
            if (left == 0) unsold.remove(price);              // no ticket left: the price must disappear
            else unsold.put(price, left);
        }
        System.out.print(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

Three details:

- `merge(price, 1, Integer::sum)` means: store 1 if the key is new, otherwise add 1 to the old value.
- `floorKey` returns an `Integer`, not an `int`, because it can be `null`. Assigning it to an `int` crashes when nothing fits.
- `BufferedReader` with `StringTokenizer` and one `StringBuilder` for the output are there for speed. `Scanner` and one `println` per customer are slow for 400,000 numbers in and 200,000 lines out.

#### Time complexity

**O((n + m) log n)** in the worst case. Building the map takes n insertions. Each customer needs one `floorKey`, one `get`, and one `put` or `remove`: at most three walks down the tree. The tree never has more than n keys, so each walk is O(log n).

At n = m = 2 · 10^5 I counted at most about 15.6 million key comparisons for the whole program, on four kinds of input (increasing, random, all equal, and rich customers only). With roughly 10^8 simple steps per second as a guide, that fits, even if each step in a tree is slower than a step in an array.

There is no difference between expected and worst case here. The tree is always balanced, and no hashing is involved.

#### Space complexity

**O(d)**, where d ≤ n is the number of different prices. Each entry is an object with a key, a value and three links. On a typical 64-bit JVM that is roughly 60 to 70 bytes, so about 15 MB for 200,000 prices. The limit is 512 MB.

#### The bridge to the next approach

> "This is fast enough, and I'd stop here. But let me ask what the tree is used for. Prices are never added after the start, only removed. A tree can do both, so I pay for something I don't need. If elements only disappear, I can go back to the sorted array and leave the sold tickets where they are. Then I need a quick way to jump over a run of sold tickets."

### Alternative: sorted array and "next unsold ticket to the left"

This keeps the sorted array of Approach 2 and avoids its removal. It is worth knowing because the same trick solves many problems in which elements only disappear.

#### What I say out loud

> "Every ticket gets a link. An unsold ticket links to itself. A sold ticket links to its left neighbour. If binary search lands on a sold ticket, I follow the links until I reach an unsold one. While walking I shorten the links, so that the next customer doesn't walk the same way again. That's the find operation of union-find."

#### Intuition

A sold ticket is a signpost: "not here, try further left". After several sales, a chain of signposts can form. Slot 0 is an extra slot that means "no ticket", so every chain ends somewhere.

```text
slot             0      1      2      3      4
price          none     3      5      5      8

start           (0)    (1)    (2)    (3)    (4)     each links to itself
customer 1       0      1      2  <-  3      4      slot 3 sold
customer 2       0      1  <-  2  <-  3      4      slot 2 sold
customer 3       0  <-  1      2      3      4      slot 1 sold,
                        ^------+------'             2 and 3 both link to 1
```

Look at the last step. Customer 3 landed on slot 3 and walked to slot 1. On the way, the link of slot 3 was changed from 2 to 1. This is **path compression**: each walk shortens the way for the next one. All slots that lead to the same unsold ticket form one group, and selling a ticket joins its group with the group to its left. Groups that only ever join are what [[a8-union-find|union-find]] is for.

#### Algorithm

1. Sort the prices into slots 1 to n. `left[i] = i` for all slots, including slot 0.
2. For each customer:
   - find the last slot whose price is at most the limit, by binary search (0 if there is none);
   - follow the links to an unsold slot, and shorten them on the way;
   - if it is slot 0, print -1;
   - otherwise print its price and set its link to the slot on its left.

#### Why it is correct

**Invariant:** following the links from slot i leads to the last unsold slot at or before i, or to slot 0 if there is none.

- At the start every slot is unsold and is its own answer.
- When slot s is sold, everything that ended at s now continues at s − 1. The last unsold slot before s is where s − 1 leads, so the invariant holds again.
- Shortening a link moves it closer to the end of the same chain. The end does not change.

Binary search gives the last slot that fits the limit. The last unsold slot at or before it is the dearest unsold ticket that fits.

#### Dry run

Slots 1 to 4 hold the prices 3, 5, 5, 8.

| Customer | Limit | Slot from binary search | Unsold slot found | Printed | left after the sale (slots 0 to 4) |
|---|---|---|---|---|---|
| 1 | 6 | 3 | 3 | 5 | 0, 1, 2, 2, 4 |
| 2 | 6 | 3 | 2 (3 links to 2) | 5 | 0, 1, 1, 2, 4 |
| 3 | 6 | 3 | 1 (link of slot 3 becomes 1) | 3 | 0, 0, 1, 1, 4 |
| 4 | 9 | 4 | 4 | 8 | 0, 0, 1, 1, 3 |

#### Java code

```java title="Alternative: sorted array with links to the next unsold ticket"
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
        int n = nextInt(), m = nextInt();
        int[] price = new int[n + 1];                // tickets 1..n; slot 0 means "no ticket"
        for (int i = 1; i <= n; i++) price[i] = nextInt();
        Arrays.sort(price);                          // prices are >= 1, so the 0 stays in slot 0
        int[] left = new int[n + 1];                 // left[i] = i: unsold; otherwise look further left
        for (int i = 0; i <= n; i++) left[i] = i;
        StringBuilder out = new StringBuilder();
        for (int j = 0; j < m; j++) {
            int ticket = nearestUnsold(left, lastAtMost(price, nextInt()));
            if (ticket == 0) {
                out.append("-1\n");
            } else {
                out.append(price[ticket]).append('\n');
                left[ticket] = ticket - 1;           // sold: whoever lands here continues to the left
            }
        }
        System.out.print(out);
    }

    /** The largest index whose price is <= limit; 0 if every ticket is too expensive. */
    static int lastAtMost(int[] price, int limit) {
        int lo = 0, hi = price.length - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;           // round up, or lo = mid could loop forever
            if (price[mid] <= limit) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    /** Follows the links to the nearest unsold ticket at or before i, and shortens the path. */
    static int nearestUnsold(int[] left, int i) {
        while (left[i] != i) {
            left[i] = left[left[i]];                 // skip one step for the next visitor
            i = left[i];
        }
        return i;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n + m log n)**. Sorting is O(n log n). For each customer, the binary search is O(log n). Following the links is O(log n) per customer on average over the whole run (called amortized), because of the path compression. One single walk can be longer. For n = m = 2 · 10^5 random numbers I counted 355,855 steps along links in total, fewer than two per customer.

#### Space complexity

**O(n)**: one `int` per ticket for the links, 0.8 MB at n = 2 · 10^5. No objects per ticket.

## 5. Comparison table

n is the number of tickets, m the number of customers, d the number of different prices.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at every ticket | O(n · m) | O(n · m), 4 · 10^10 checks | O(n) |
| 2. Sorted array with removal | O(n log n + m · n) for random input | O(n log n + m · n), about 2 · 10^10 moves | O(1) beyond the prices |
| 3. TreeMap with counts | O((n + m) log n) | O((n + m) log n) | O(d), as objects |
| Alternative: links to the left | O((n + m) log n) | O((n + m) log n) in total | O(n), plain `int`s |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at every ticket | Follows the statement word by word | Hopeless at 2 · 10^5 | As a reference for tests |
| 2. Sorted array with removal | Short, fast search | Each sale may move the whole array | Few tickets, or few sales |
| 3. TreeMap with counts | Short, also works if tickets are added later | Objects and links, more memory | The answer to give |
| Alternative: links to the left | Plain arrays, little memory | Tickets can only disappear, more code to get right | When memory or speed matters and nothing is added |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The problem asks for "the largest element that is at most this", with removals in between. That is what an ordered map offers, so the code reads like the statement.

**Is it optimal?** Every ticket and every customer must be read, so Ω(n + m) is a lower bound. The solution is a factor of log n above that. Sorted order is needed to answer the customers' questions in general, so I don't expect to lose the logarithm with a method that only compares prices. I would say this as my expectation, not as a proof.

**When another is better in practice:** the alternative with links uses two `int` arrays instead of tree objects. For tens of millions of tickets I would take it. If new tickets can arrive during the sale, only the `TreeMap` still works.

**Where to stop:** at Approach 3. If time is left, describe the alternative in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "The map goes from price to count. A `TreeSet` would lose the second ticket for 5."

> "I use `floorKey`, not `lowerKey`, because paying exactly the limit is allowed."

> "The result is an `Integer`, and I check it for `null` before anything else."

> "Now the sale. I lower the count, and at zero I remove the key. An entry with count zero would be found by the next customer."

> "All output goes into one `StringBuilder`, and I print it once."

### Testing out loud

**Example 1 (normal case):**

| Limit | Map before | floorKey | Printed | Map after |
|---|---|---|---|---|
| 4 | 3:1, 5:2, 7:1, 8:1 | 3 | 3 | 5:2, 7:1, 8:1 |
| 8 | 5:2, 7:1, 8:1 | 8 | 8 | 5:2, 7:1 |
| 3 | 5:2, 7:1 | `null` | -1 | unchanged |

**The limit is exactly a price:** ticket 5, limit 5. `floorKey(5)` is 5. Prints `5`.

**Every ticket too expensive:** ticket 5, limit 4. `floorKey(4)` is `null`. Prints `-1`.

**More customers than tickets:** ticket 7, limits 10 and 10. The first pays 7 and the map is empty. `floorKey` on an empty map is `null`, so the second gets `-1`.

**Several tickets with the same price:** prices 2, 2, 2, limits 4, 4, 4, 4. The map goes from 2:3 to 2:2 to 2:1 to empty. Prints `2 2 2 -1`.

**A customer who gets nothing first:** prices 2, 4, 6, limits 1 and 9. The first finds nothing, and the map stays as it is. The second pays 6. Prints `-1 6`.

**The order of arrival:** ticket 5, limits 8 and 5. Prints `5 -1`.

**The largest values:** prices 10^9 and 1, limit 10^9. Prints `1000000000`. No arithmetic is done with prices, so nothing can overflow.

**Official tests:** all four programs on this page print the expected output on the 4 official CSES tests stored with this site. Those are small. The largest sizes are covered by the page's own tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | At most or below, equal prices, fixed order |
| Direct method | 3 min | n · m and why it is too slow |
| Sorted array | 5 min | Fast search, slow removal: name the bottleneck |
| TreeMap | 6 min | `floorKey`, counts, removing the key at zero |
| Code | 8 min | About 20 lines with fast input |
| Test | 7 min | Example 1, equal prices, nothing fits, map empty |
| Follow-ups | 12 min | Adding tickets, the version without a tree |

Spend the time on the step from the sorted array to the tree. This is where you show that you choose a structure for its operations. If you are stuck, write down the two operations you need ("find the largest at most t", "remove one") and go through the structures you know: array, hash map, heap, tree. For each, say which of the two operations is slow. If you forget the name `floorKey`, say "the largest key that is at most t". The interviewer will accept that.

## 9. Interviewer challenges

### About the structure

#### Why not a HashMap? It is O(1).

**What they are testing:** whether you know which questions a hash table cannot answer.

**How to reason:** look at the question the customer asks. It is not about one exact key.

**What I say:** "A `HashMap` can tell me quickly whether there is a ticket for exactly 6. It can't tell me the nearest price below 6, because hashing destroys the order. I'd have to try 6, 5, 4, and so on, and with prices up to 10^9 that can be a very long walk."

**Nuance:** if prices were small, say up to 1000, an array of counts and a walk downwards would be fine, and even faster than the tree.

#### Why not a heap? You always want the largest ticket.

**What they are testing:** the difference between "the largest" and "the largest below a limit".

**How to reason:** ask what a max-heap shows you when the top ticket is too expensive.

**What I say:** "A heap gives me the largest of all tickets. If that one is above the limit, I need the next one, and the next. I would have to take them out and put them back afterwards, because a later customer may be richer. That can cost n log n for a single customer."

**Nuance:** if the limits came in decreasing order, a heap would work: a ticket that is too expensive now would be too expensive for everyone later.

### About the code

#### What if you forget to remove a key whose count is zero?

**What they are testing:** whether you understand what the keys mean.

**How to reason:** `floorKey` looks only at keys, never at values.

**What I say:** "Then the map says there is a ticket for 5, although none is left. On my second example, the first three customers would all pay 5: the output is 5, 5, 5, 8 instead of 5, 5, 3, 8. The search only sees keys, so a key must mean 'at least one ticket is left'."

**Nuance:** checking the count after `floorKey` and going on with `lowerKey` would repair the answers, but with many empty keys it becomes a linear walk.

#### Could you sort the customers and sweep both lists with two pointers?

**What they are testing:** whether you notice that the order of arrival matters.

**How to reason:** find the smallest case in which two orders give different results.

**What I say:** "No. With one ticket for 5 and the limits 8 and 5, the customer with 8 came first and gets it. If I process the limits in sorted order, the customer with 5 gets it. Sorting changes who comes first, and the statement fixes that."

**Nuance:** if every customer could receive any ticket that fits and I only had to maximize the number of happy customers, sorting would be right. That is the idea in [[cses-apartments|Apartments]].

## 10. Follow-up questions the interviewer might ask

**"New tickets are released between customers."**
The `TreeMap` handles it: `merge(price, 1, Integer::sum)` at any time, O(log n). The version with links cannot do it, because a slot for the new price would have to be inserted.

**"A customer returns a ticket."**
The same operation as adding a ticket. O(log n).

**"Print the number of the ticket, not only its price."**
Store the ticket numbers behind each price, for example `TreeMap<Integer, ArrayDeque<Integer>>`, and hand out one of them. When the queue is empty, remove the key. O(log n) per customer, O(n) space.

**"The customer takes the ticket with the nearest price, whether above or below the limit."**
Ask for both `floorKey(t)` and `ceilingKey(t)` and take the closer one. Agree on what happens in a tie. Still O(log n).

**"A customer wants k tickets, each as close to the limit as possible."**
Take whole counts at a time: `floorKey(t)`, use up to that many, then go on with the next lower key. Each key that is used up disappears for good, so all customers together cost O((n + m) log n), if the output lists prices with counts.

**"Many counters sell from the same stock at the same time."**
Finding a ticket and removing it must happen as one step. The easiest way is one lock around both. `ConcurrentSkipListMap` has `floorKey` too, but two separate calls can still give the same last ticket to two counters.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting the customers.** On Example 1, a version that sorts the limits first prints `3 -1 8` instead of `3 8 -1` (verified). Putting the answers back into the original order does not help either, because the wrong person got the ticket.
- **Giving out the cheapest ticket that fits.** On Example 1 this prints `3 5 -1` (verified). The rule says the nearest price below the limit.
- **Calling the sorted array O(log n) per customer.** The search is, the removal is not.

### Implementation mistakes

> [!MISTAKE] Removing the price completely when one ticket is sold
> Calling `remove(price)` without looking at the count throws away all tickets of that price. Example 1 still prints the right `3 8 -1`, although it has two tickets for 5. Example 2 prints `5 3 -1 8` instead of `5 5 3 8` (verified). A `TreeSet` of prices has the same bug.

- **Leaving keys with count 0 in the map.** Example 1 then prints `3 8 3`: the ticket for 3 is sold twice (verified).
- **`lowerKey` instead of `floorKey`.** Example 1 prints `3 7 -1`: the customer with 8 does not get the ticket for 8 (verified).
- **`int price = unsold.floorKey(t)`.** When nothing fits, Java has to turn `null` into an `int` and throws a `NullPointerException`. Example 1 crashes at the third customer (verified). Example 2 runs through, so it does not reveal the bug.
- **In the alternative, rounding the middle down.** With `lo = mid`, the middle must be rounded up. With `(lo + hi) >>> 1` the loop never ends on Example 1 (verified: stopped after 4 seconds).
- **Printing inside the loop with `System.out.println`.** 200,000 separate prints can cost more time than the algorithm.

## 12. Pattern recognition

**The pattern:** a collection that changes, and questions about the nearest element on one side of a value. Keep it in an ordered map. If elements can be equal, store counts: this is an ordered multiset.

**Signals in the problem statement:**

- "The largest that does not exceed", "the closest one below", "the next one after".
- Elements disappear or appear between the questions, so sorting once is not enough.
- The questions must be answered in the given order.

**Related problems in this list:**

- [[cses-towers|Towers]]: the same multiset, with the smallest element strictly greater than a value.
- [[cses-traffic-lights|Traffic Lights]]: neighbours on both sides in a sorted set, plus a multiset of lengths.
- [[cses-apartments|Apartments]]: also matches people with limits, but there the order is free, so sorting and two pointers are enough.
- [[cses-room-allocation|Room Allocation]]: hands out and takes back rooms while guests arrive.

**Takeaway:** when you need "nearest" and "remove" at the same time, think of an ordered map, and let a key mean "at least one is left".

## 13. 60-second revision card

**Key insight:** each customer needs the largest remaining price that is at most the limit. An ordered map finds it and removes it, both in O(log n).

**Invariant:** the keys are exactly the prices with at least one unsold ticket, and the values are how many.

**Complexity:** O((n + m) log n) time, O(number of different prices) space.

**Code skeleton:**

```java title="Concert Tickets, TreeMap as a multiset"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeMap;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        TreeMap<Integer, Integer> unsold = new TreeMap<>();
        while (n-- > 0) unsold.merge(nextInt(), 1, Integer::sum);
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            Integer price = unsold.floorKey(nextInt());
            out.append(price == null ? -1 : price).append('\n');
            if (price != null && unsold.merge(price, -1, Integer::sum) == 0) unsold.remove(price);
        }
        System.out.print(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- `floorKey` (at most), not `lowerKey` (below).
- It returns `null` when nothing fits: keep it as `Integer`.
- Lower the count, and remove the key only at 0.
- Do not sort the customers.

**What to say in one breath:** "I keep the unsold tickets in a `TreeMap` from price to count. For each customer in order of arrival, `floorKey` gives the largest price within the limit. I print it, lower the count and remove the key when it reaches zero. If there is no such key, I print -1. Every step is O(log n)."
