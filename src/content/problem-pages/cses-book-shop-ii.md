---
problemId: cses-book-shop-ii
title: Book Shop II
source: cses
sourceUrl: https://cses.fi/problemset/task/1159
difficulty: hard
patterns: [additional, dynamic-programming, knapsack, bounded-knapsack, binary-splitting, monotonic-queue]
relatedLessons: [a11-knapsack, a11-tabulation, a5-monotonic-queue, a2-sliding-window, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A book shop sells n different books. For each book you know its price, its number of pages, and how many copies the shop has. You may spend at most x in total. You can buy several copies of the same book, but not more than the shop has. Print the largest total number of pages you can buy.

**Example 1** (the CSES example)

- Input, four lines: `3 10`, then the prices `2 6 3`, the pages `8 5 4` and the copies `3 5 2`
- Output: `28`
- Why: three copies of book 1 cost 6 and have 24 pages. One copy of book 3 costs 3 and has 4 pages. Together that is 28 pages for 9.

**Example 2** (an extra example)

- Input, four lines: `1 20`, then `2`, `8` and `5`
- Output: `40`
- Why: the money is enough for ten copies, but the shop has only five. 5 · 8 = 40.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 1 ≤ x ≤ 10^5.
- 1 ≤ h_i, s_i, k_i ≤ 1000 for the price, the pages and the copies of each book.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps to have solved the first Book Shop problem of CSES before, where each book exists once.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 1 by hand. How many copies of each book can you afford at all?
3. Write a solution that is correct, even if it is slow.
4. Compute its number of steps for 100 books with 1000 copies each, and x = 100,000.
5. Find out which part of the work grows with the number of copies, and make it smaller.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You could pretend that five copies of a book are five different books. What does that cost in steps? And do you really have to decide about each copy on its own?

> [!HINT] Hint 2: the kind of tool you need
> Tie copies together into packages that can only be bought as a whole. With a few packages of different sizes, you can still get every number of copies from 0 to k. Which sizes would you choose?

> [!HINT] Hint 3: almost the whole plan
> Make packages with 1, 2, 4, 8, … copies while enough copies are left, and one last package with the rest. For k = 5 that is 1, 2 and 2. Treat each package as one book that exists once: its price and its pages are multiplied by its size. Then keep one array over the money, and go through it from large to small for each package.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 28, and Example 2 gives 40
- [ ] Example 2 does not give 24 or 56
- [ ] If every book is too expensive, the answer is 0
- [ ] 100 books with 1000 copies each and x = 100,000 finish within a second
- [ ] I can say why my packages give every number of copies, and never too many

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each book has a price, a number of pages, and a stock of copies. I choose how many copies of each book I buy, from 0 to its stock.

**Interviewer:** Yes. And the total price must not exceed x.

**Me:** If I buy the same book twice, do I get its pages twice?

**Interviewer:** Yes. All pages count.

**Me:** Do I have to spend all the money?

**Interviewer:** No. At most x.

**Me:** Then the answer is never impossible. In the worst case it's 0, if every book is too expensive. How large can the answer get?

**Interviewer:** What do you think?

**Me:** The cheapest price is 1, so I can buy at most 100,000 copies. Each has at most 1000 pages. That's 10^8, and it fits in an `int`. Let me do the example by hand, with 10 units of money.

```text
copies of book 1      money left   best with books 2 and 3        total
(price 2, 8 pages)                 (6 / 5 pages, 3 / 4 pages)
0                     10           one of each: 5 + 4 = 9         9
1   (8 pages)          8           two of book 3: 8              16
2  (16 pages)          6           two of book 3: 8              24
3  (24 pages)          4           one of book 3: 4              28
4                      -           only 3 copies in stock
```

**Me:** The answer is 28. I see that the limit of copies matters: with five copies of book 1, I'd have got 40 pages.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | A table with one row per book is possible. |
| 1 ≤ x ≤ 10^5 | An array over all amounts of money is possible. n · x is only 10^7. |
| 1 ≤ h_i ≤ 1000 | The price is at least 1. So the amount of money always gets smaller when I buy. |
| 1 ≤ k_i ≤ 1000 | There can be 100,000 copies in total. Copies times money is 10^10, which is too much. |
| 1 ≤ s_i ≤ 1000 | The answer is at most 10^8, so `int` is enough. |
| Time limit 1 s | About 10^8 simple steps are the goal, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Copies of one book all have the same price and pages | Only the number of copies matters, not which ones. |
| The pages of each copy count | c copies are worth c times the pages. |
| Not all money must be spent | An entry of my array means "at most this much money", and it can start with 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers are on four lines, as in the statement | I read line by line. |
| 0 is a valid output | If no book can be paid, I print 0. |

### Edge cases I will keep in mind

- No book can be paid: x = 1, price 892.
- The stock is the limit, not the money: Example 2.
- The money is the limit, not the stock: one book with price 3 and 7 pages, 1000 copies, x = 10.
- A price equal to x.
- One copy of each book: then it is the first Book Shop problem.
- The largest input: 100 books, 1000 copies each, x = 100,000, price 1.

## 4. Think out loud: from first idea to best solution

> "I start with a recursion that tries every number of copies. Then I treat each copy as its own book, which gives a known problem, but with up to 100,000 books. So I need fewer items. Packages of 1, 2, 4, 8 and so on are enough to make every number of copies, and then there are at most ten items per book. At the end I look at a method that does not depend on the number of copies at all."

### Approach 1: Try every number of copies (too slow)

#### What I say out loud

> "buy(i, room) is the most pages I can get from the books from index i on, with `room` units of money. I try 0, 1, 2, … copies of book i, as long as the shop has them and I can pay. For each number I add the pages and ask for the rest with the money that is left."

#### Intuition

Here are the calls for Example 1. A box shows (index of the book, money left) = result. An arrow says how many copies are bought. The last level, without any books, is left out.

```mermaid title="Calls (book index, money left) for Example 1"
flowchart TD
    A["(0, 10) = 28"] -->|0 copies| B["(1, 10) = 9"]
    A -->|1 copy| C["(1, 8) = 8"]
    A -->|2 copies| D["(1, 6) = 8"]
    A -->|3 copies| E["(1, 4) = 4"]
    B -->|0| F["(2, 10) = 8"]
    B -->|1| G["(2, 4) = 4"]
    C -->|0| H["(2, 8) = 8"]
    C -->|1| I["(2, 2) = 0"]
    D -->|0| J["(2, 6) = 8"]
    D -->|1| K["(2, 0) = 0"]
    E -->|0| L["(2, 4) = 4, again"]
```

Notice that a box can have many children: one for each possible number of copies. With 1000 copies there can be 1001. And (2, 4) is worked out twice, for two different ways to spend 6 units.

#### Algorithm

1. If i is n, return 0.
2. For c = 0, 1, 2, … while c ≤ copies of book i and c · price ≤ `room`: compute c · pages + `buy(i + 1, room - c * price)`.
3. Return the largest of these values. The answer is `buy(0, x)`.

#### Why it is correct

- **Nothing is missing:** every purchase contains some number c of copies of book i, and all allowed values of c are tried.
- **Nothing forbidden is counted:** the loop stops at the stock and at the money.
- **The rest should be as good as possible:** once c is fixed, the other books only see the money that is left. So the best total uses the best result for the rest.

#### Dry run

Example 1. The table shows the loop of the first call, for book 1.

| c | Money left | Pages of book 1 | `buy(1, money left)` | Total | Best so far |
|---|---|---|---|---|---|
| 0 | 10 | 0 | 9 | 9 | 9 |
| 1 | 8 | 8 | 8 | 16 | 16 |
| 2 | 6 | 16 | 8 | 24 | 24 |
| 3 | 4 | 24 | 4 | 28 | 28 |
| 4 | | | | loop ends, only 3 copies | 28 |

It prints `28` after 27 calls.

#### Java code

```java title="Approach 1: try every number of copies (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] price, pages, copies;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        price = readRow(in, n);
        pages = readRow(in, n);
        copies = readRow(in, n);
        System.out.println(buy(0, x));
    }

    /** The most pages from the books i, i + 1, ... with `room` money. */
    static int buy(int i, int room) {
        if (i == price.length) return 0;
        int best = 0;
        for (int c = 0; c <= copies[i] && c * price[i] <= room; c++) {
            best = Math.max(best, c * pages[i] + buy(i + 1, room - c * price[i]));
        }
        return best;
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O((k + 1)^n)** in the worst case, with n = the number of books and k = the largest number of copies. If there is enough money for everything, each book multiplies the number of calls by k + 1. For ten books with 9 copies each that is already 10^10.

#### Space complexity

**O(n)** for the call stack, at most 101 calls deep.

#### The bridge to the next approach

> "The result of a call depends only on the book and the money. So I could store it, as in the first Book Shop problem. That problem has a good solution with one array: for each book, go through the money from large to small. But it needs books that exist once. Can I turn my input into such books? Yes: I treat five copies as five books with the same price and the same pages."

### Approach 2: Every copy is its own book (too slow)

#### What I say out loud

> "best[m] is the most pages for at most m money, with the copies seen so far. For every single copy I do one pass over the array, from x down to its price. Each pass decides for this copy: take it or not."

#### Intuition

This is the **0/1 knapsack**: every item is taken once or not at all. [[cses-book-shop|Book Shop]] derives it from the start and shows why the pass must go downwards: the entry on the left, `best[m - price]`, must not contain this item yet.

Here are the three passes for the three copies of book 1 (price 2, 8 pages):

```text
m             0   1   2   3   4   5   6   7   8   9  10
start         0   0   0   0   0   0   0   0   0   0   0
copy 1        0   0   8   8   8   8   8   8   8   8   8
copy 2        0   0   8   8  16  16  16  16  16  16  16
copy 3        0   0   8   8  16  16  24  24  24  24  24
```

Notice that after three passes the value stops at 24. A fourth step to 32 would need a fourth pass, and the shop has no fourth copy. The number of passes is the limit for the copies.

#### Algorithm

1. Make an array `best` with x + 1 zeros.
2. For each book, and for each of its copies: for m from x down to the price, set `best[m]` to the larger one of `best[m]` and `best[m - price] + pages`.
3. Print `best[x]`.

#### Why it is correct

Buying c copies of a book is the same as choosing c of its k separate copies. Price and pages are the same, whichever copies I choose. So each purchase in the original problem is a selection of single items, and each selection is an allowed purchase. The 0/1 knapsack finds the best selection.

#### Dry run

Example 1.

| Copies | `best[0..10]` after | What changed |
|---|---|---|
| start | `0 0 0 0 0 0 0 0 0 0 0` | |
| book 1, 3 passes | `0 0 8 8 16 16 24 24 24 24 24` | see the picture above |
| book 2, 5 passes | `0 0 8 8 16 16 24 24 24 24 24` | nothing: 6 units for book 2 always bring less |
| book 3, first pass | `0 0 8 8 16 16 24 24 24 28 28` | 9 = 6 + 3 gives 24 + 4 |
| book 3, second pass | `0 0 8 8 16 16 24 24 24 28 28` | nothing: a second copy would need 12 |

It prints `best[10]` = `28`. The inner loop made 68 steps in 10 passes.

#### Java code

```java title="Approach 2: every copy is its own book (only for small numbers of copies)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        int[] price = readRow(in, n);
        int[] pages = readRow(in, n);
        int[] copies = readRow(in, n);

        int[] best = new int[x + 1];                        // best[m] = most pages for at most m money
        for (int i = 0; i < n; i++) {
            for (int c = 1; c <= copies[i]; c++) addCopy(best, price[i], pages[i]);
        }
        System.out.println(best[x]);
    }

    /** Offers one more single copy: take it once, or not. */
    static void addCopy(int[] best, int price, int pages) {
        for (int m = best.length - 1; m >= price; m--) {
            best[m] = Math.max(best[m], best[m - price] + pages);
        }
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(K · x)**, with K = the number of all copies together. Each copy is one pass over at most x entries. For 100 books with 1000 copies each, K is 100,000, and the work is about 10^10 steps. By the rough guide of 10^8 simple steps per second, that is about 100 seconds. The guide is too strict for such a regular loop: on my laptop the worst case took 3.4 seconds. That is still far above the limit of one second. For 100 random books and x = 100,000, the number of steps came out as 5,395,802,912.

#### Space complexity

**O(x)**: one array with at most 100,001 `int` values, about 400 KB.

#### The bridge to the next approach

> "Where is the waste? All copies of a book are the same. With 1000 passes, I decide about copy number 700 separately from copy number 701. But I only want to choose a number between 0 and 1000. For a choice between 1001 numbers, ten yes-or-no decisions are enough: that's how binary numbers work. So let me make ten items instead of a thousand."

### Approach 3: Packages of 1, 2, 4, 8, … copies (recommended)

#### What I say out loud

> "I tie the copies of a book into packages. The sizes are 1, 2, 4, 8 and so on, as long as copies are left, and the last package gets the rest. A package is bought as a whole or not at all. For 1000 copies that makes ten packages. Each package is one item for the same downward pass, with its price and pages multiplied by its size."

#### Intuition

Take k = 5 copies. The packages are 1, 2, and then 2 copies are left. The next size would be 4, which is too many. So the last package gets the 2 that are left.

```text
copies wanted    packages 1, 2, 2
0                -
1                1
2                2
3                1 + 2
4                2 + 2
5                1 + 2 + 2          (all: exactly the stock)
```

Notice both ends of this list. Every number from 0 to 5 can be made. And no selection gives more than 5, because all packages together are exactly the stock. This is called **binary splitting**.

Why not take 1, 2, 4? Together that is 7 copies, and the shop has 5. For Example 2, the program would print `56` instead of `40`. Why not only 1 and 2? Then 4 and 5 copies can't be made, and it would print `24`.

#### Algorithm

1. Make an array `best` with x + 1 zeros.
2. For each book, set `left` to its number of copies. For `size` = 1, 2, 4, … while `left` > 0:
   - take a package of c = min(`size`, `left`) copies, and subtract c from `left`;
   - do one downward pass with the price c · h and the pages c · s.
3. Print `best[x]`.

#### Why it is correct

I have to show that the packages can make exactly the numbers 0 to k.

- **Never more than k:** all packages together contain k copies.
- **Every number up to k:** let the full packages be 1, 2, 4, …, up to 2^(p−1), and let r be the rest. The full packages make every number from 0 to 2^p − 1, because that is the way binary numbers are built. The rest r is at most 2^p; otherwise another full package would have been made. If I add the package r, I get every number from r to r + 2^p − 1, and this last number is k. The two ranges, 0 to 2^p − 1 and r to k, leave no gap, since r ≤ 2^p.

So choosing a number of copies is the same as choosing a selection of packages. The rest is the 0/1 knapsack from Approach 2, with fewer items. A number such as 2 can be made in two ways (either of the two packages with 2 copies). This does no harm, because I look for a maximum and don't count ways.

**The 30-second version to say to the interviewer:**

> "Each copy as its own item would be up to 100,000 items, times 100,000 money: too slow. So I tie the copies into packages of 1, 2, 4, 8 and so on, plus one package with the rest. With them I can make every number from 0 to k, and never more than k. That's at most ten packages per book, so a thousand items. Each one is a normal 0/1 knapsack item: one pass over the array, from large to small. That's 10^8 simple steps."

#### Dry run

Example 1.

| Book | Package | Price / pages of it | `best[0..10]` after | Steps so far |
|---|---|---|---|---|
| start | | | `0 0 0 0 0 0 0 0 0 0 0` | 0 |
| 1, k = 3 | 1 | 2 / 8 | `0 0 8 8 8 8 8 8 8 8 8` | 9 |
| | 2 | 4 / 16 | `0 0 8 8 16 16 24 24 24 24 24` | 16 |
| 2, k = 5 | 1 | 6 / 5 | no change | 21 |
| | 2 | 12 / 10 | too expensive, the pass has no step | 21 |
| | 2 (the rest) | 12 / 10 | too expensive | 21 |
| 3, k = 2 | 1 | 3 / 4 | `0 0 8 8 16 16 24 24 24 28 28` | 29 |
| | 1 (the rest) | 3 / 4 | no change | 37 |

It prints `28`. There are 7 packages instead of 10 copies, and 37 steps instead of 68. For large stocks the difference is much larger: 10 passes instead of 1000.

#### Java code

```java title="Approach 3: packages of 1, 2, 4, 8, ... copies (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        int[] price = readRow(in, n);
        int[] pages = readRow(in, n);
        int[] copies = readRow(in, n);

        int[] best = new int[x + 1];                        // best[m] = most pages for at most m money
        for (int i = 0; i < n; i++) {
            int left = copies[i];
            for (int size = 1; left > 0; size *= 2) {
                int c = Math.min(size, left);               // the last package gets the rest
                left -= c;
                addPackage(best, c * price[i], c * pages[i]);
            }
        }
        System.out.println(best[x]);
    }

    /** Offers one package: buy it as a whole, or not. */
    static void addPackage(int[] best, int price, int pages) {
        for (int m = best.length - 1; m >= price; m--) {    // downwards: at most once
            best[m] = Math.max(best[m], best[m - price] + pages);
        }
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(n · x · log k)**. A book with k copies has at most about log₂ k + 1 packages: for k = 1000 they are 1, 2, 4, 8, 16, 32, 64, 128, 256 and the rest 489, so 10. Each package is one pass over at most x entries. In the worst case that is 100 · 10 · 100,000 = 10^8 steps. I counted 99,901,000 for 100 books with price 1 and 1000 copies. For 100 random books it was 71,737,785.

By the rough guide this is close to one second. In reality it is faster, because the pass is a very regular loop: it walks through the array from neighbour to neighbour. With JDK 17 on my laptop, the loops for the worst case took between 0.03 and 0.07 seconds in three runs. Other programs were running too, and the judge has another machine. So this is only an orientation.

#### Space complexity

**O(x)**: about 400 KB for `best`, and three small arrays for the input.

#### The bridge to the next approach

> "This fits. But there's still a factor of ten for the copies. Can I handle all copies of a book in one pass? For one amount m, I choose the best of: 0 copies and the old best[m], 1 copy and the old best[m − h], up to k copies and the old best[m − k·h]. That's the maximum of a group of k + 1 old values. For the next amount in the same chain, m + h, the group moves by one place. A maximum in a moving window: I know a tool for that."

### Approach 4: A moving window for each remainder

#### What I say out loud

> "For a book with price h, the amount m only looks at m − h, m − 2h and so on. All of these have the same remainder modulo h. So the array falls apart into h chains, and I handle each chain alone. In a chain, the new value at place j is the best of the last k + 1 old values, plus the pages for the copies in between. I bring all values to the same base, so that I can compare them, and keep the window's maximum in a monotonic queue."

#### Intuition

Take book 3 of Example 1: price 3, 4 pages, 2 copies. The chain with remainder 0 has the amounts 0, 3, 6, 9. I number its places j = 0, 1, 2, 3.

```text
place j                 0     1     2     3
amount m                0     3     6     9
old best[m]             0     8    24    24
                              |_____|_____|
new value at j = 3:           |     |     0 copies: 24
                              |     1 copy:   24 + 4 = 28   <- best
                              2 copies:        8 + 8 = 16
```

Notice that the window holds k + 1 = 3 places: the place itself and the two before it. An old value further left would need more copies than the shop has.

There is one difficulty. The bonus depends on the distance: + 4 for one step, + 8 for two steps. When j moves on, all bonuses grow. The trick is to subtract 4 · i from the old value at place i, once and for all. I call the result its **base value**.

```text
place i                 0     1     2     3
old best               0     8    24    24
minus 4 * i             0     4    16    12      base values
window for j = 3              [ 4    16    12 ]  maximum 16
plus 4 * j = 12                              =>  28
```

The base values do not change when the window moves. So the new value at j is "the largest base value in the window, plus pages · j". The largest value in a moving window is what a **[[a5-monotonic-queue|monotonic queue]]** gives. It is explained step by step on the page [[nc-sliding-window-maximum|Sliding Window Maximum]]. In short: a value that is older and not larger than a new one can never be the maximum again, so it is removed at the back. A value that has left the window is removed at the front.

#### Algorithm

1. For each book with price h, s pages and k copies, and for each remainder r from 0 to h − 1 (and at most x), start with an empty queue.
2. For j = 0, 1, 2, … with m = r + j · h ≤ x:
   - `base` = `best[m]` − j · s, read before `best[m]` is changed;
   - remove places from the back as long as their base value is at most `base`, then add (j, `base`) at the back;
   - if the place at the front is smaller than j − k, remove it;
   - set `best[m]` to the base value at the front, plus j · s.
3. Print `best[x]`.

#### Why it is correct

- **The rule:** with c copies of this book, the other money is m − c · h, which is place j − c of the same chain. So the new value is the maximum of old(i) + (j − i) · s over the places i from j − k to j. If I take j · s out of the maximum, what remains is old(i) − i · s, the base value.
- **The queue:** its places grow from front to back, and its base values shrink. So the front is the maximum. A removed value at the back is not larger than the new one, and it will leave the window earlier. So it is never needed again.
- **One array is enough, and the loop goes upwards.** The old value of a place is read and stored in the queue before the place gets its new value. Later places read the queue and not the array.
- One check at the front per step is enough, since the window moves by one place in each step.

#### Dry run

Book 3 of Example 1 (h = 3, s = 4, k = 2), remainder 0. Before it, the array is `0 0 8 8 16 16 24 24 24 24 24`. The queue is written as place:base value, front on the left.

| j | m | Old `best[m]` | `base` | Queue after | New `best[m]` | What happened |
|---|---|---|---|---|---|---|
| 0 | 0 | 0 | 0 | 0:0 | 0 | |
| 1 | 3 | 8 | 4 | 1:4 | 4 + 4 = 8 | 0:0 is removed at the back |
| 2 | 6 | 24 | 16 | 2:16 | 16 + 8 = 24 | 1:4 is removed at the back |
| 3 | 9 | 24 | 12 | 2:16 3:12 | 16 + 12 = 28 | one copy on top of the 24 pages at m = 6 |

No place was too old here. This happens with book 1 (h = 2, s = 8, k = 3), remainder 0, where all old values are 0:

| j | m | `base` | Queue after | New `best[m]` | What happened |
|---|---|---|---|---|---|
| 0 | 0 | 0 | 0:0 | 0 | |
| 1 | 2 | −8 | 0:0 1:−8 | 8 | |
| 2 | 4 | −16 | 0:0 1:−8 2:−16 | 16 | |
| 3 | 6 | −24 | 0:0 1:−8 2:−16 3:−24 | 24 | three copies |
| 4 | 8 | −32 | 1:−8 2:−16 3:−24 4:−32 | −8 + 32 = 24 | place 0 is too old: it would need 4 copies |
| 5 | 10 | −40 | 2:−16 3:−24 4:−32 5:−40 | −16 + 40 = 24 | place 1 is too old |

After all books the array is `0 0 8 8 16 16 24 24 24 28 28`, and the program prints `28`.

#### Java code

```java title="Approach 4: a moving window for each remainder"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        int[] price = readRow(in, n);
        int[] pages = readRow(in, n);
        int[] copies = readRow(in, n);

        int[] best = new int[x + 1];                        // best[m] = most pages for at most m money
        int[] place = new int[x + 1], value = new int[x + 1];   // the queue: places and base values
        for (int i = 0; i < n; i++) {
            int h = price[i], s = pages[i], k = copies[i];
            for (int r = 0; r < h && r <= x; r++) {         // the amounts r, r + h, r + 2h, ...
                int front = 0, back = 0;                    // the queue is place[front..back-1]
                for (int j = 0, m = r; m <= x; j++, m += h) {
                    int base = best[m] - j * s;             // the old value, before it is replaced
                    while (back > front && value[back - 1] <= base) back--;
                    place[back] = j;
                    value[back++] = base;
                    if (place[front] < j - k) front++;      // this would need more than k copies
                    best[m] = value[front] + j * s;
                }
            }
        }
        System.out.println(best[x]);
    }

    static int[] readRow(BufferedReader in, int n) throws IOException {
        StringTokenizer line = new StringTokenizer(in.readLine());
        int[] row = new int[n];
        for (int i = 0; i < n; i++) row[i] = Integer.parseInt(line.nextToken());
        return row;
    }
}
```

#### Time complexity

**O(n · x)**, for any number of copies. For one book, the chains together contain each amount from 0 to x once. In a chain, every place is added to the queue once and removed at most once. So the `while` loop makes at most as many steps as there are places. For 100 books and x = 100,000 I counted 10,000,100 steps of the j loop, ten times fewer than the steps of Approach 3.

Each step does more work, though, and with a large price it jumps through the array. On my laptop both approaches took a few hundredths of a second for the worst case, without a clear winner.

#### Space complexity

**O(x)**: `best` and two arrays for the queue, together about 1.2 MB. The smallest base value is about −10^8, which fits in an `int`.

## 5. Comparison table

n = the number of books, x = the money, k = the largest number of copies of a book, K = all copies together (at most 100,000). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every number of copies | O((k + 1)^n) | O((k + 1)^n) | O(n) call stack |
| 2. Every copy is its own book | O(K · x) | O(K · x), about 10^10 | O(x) |
| 3. Packages of 1, 2, 4, … | O(n · x · log k) | O(n · x · log k), about 10^8 | O(x), 400 KB |
| 4. A moving window | O(n · x) | O(n · x), about 10^7 | O(x), 1.2 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every number of copies | It is the problem statement as code | Hopeless for the real limits | To start, and as a reference for tests |
| 2. Single copies | Uses a known solution without a new idea | 1000 passes for 1000 equal copies | If there are few copies |
| 3. Packages | Five new lines, simple and regular loop | You must explain the last package | The answer in an interview |
| 4. Moving window | Independent of the number of copies | Base values, queue and remainders: many places for mistakes | If the interviewer asks for O(n · x) |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It needs one new idea on top of the 0/1 knapsack, and this idea can be checked with a small list for k = 5.

**Is it optimal?** No. Approach 4 removes the factor log k. For these limits it does not matter in practice: ten very simple passes and one complicated pass take about the same time.

**When another one is better in practice:** Approach 4, if the number of copies is huge or if n · x · log k is several times above the limit. Approach 2, if each book has only one or two copies.

**Where to stop:** after Approach 3 is tested. Then say in two sentences how the window works. Write it only if you are asked to, and if there are at least 15 minutes left.

## 7. Interview script: code it and test it

### What I say while coding

> "I read four lines: n and x, then prices, pages and copies."

> "`best[m]` means at most m money. That's why the array can start with zeros, and why the answer is `best[x]`, even if some money is left."

> "`size` doubles in each round: 1, 2, 4. The package takes the smaller one of `size` and `left`. The loop ends when no copy is left. So the last package automatically gets the rest."

> "`addPackage` is the pass of the 0/1 knapsack. It goes downwards, because a package must be used at most once."

> "If a package costs more than x, the loop in `addPackage` doesn't run at all. I don't need an extra check. And the numbers stay small: a package has at most 489 copies, so at most 489,000 for its price."

### Testing out loud

**A normal case, Example 1:** traced above, `28`. Correct.

**The stock is the limit, Example 2:** the packages are 1, 2 and 2 copies, with 8, 16 and 16 pages. After them, `best[20]` is 8, then 24, then 40. It prints `40`. Correct.

**No book can be paid, x = 1, price 892:** no pass has a step. It prints `0`. Correct.

**The money is the limit, price 3, 7 pages, 1000 copies, x = 10:** the packages with 1 and 2 copies cost 3 and 6. The next one has 4 copies and costs 12, which is too much, and so are all others. 1 + 2 = 3 copies give 21. It prints `21`. Correct: 10 / 3 is 3.

**The price is equal to x, price 5, 9 pages, 2 copies, x = 5:** the first package makes one step, at m = 5, and reads `best[0]`. The second one also has 1 copy and reads `best[0]` = 0 again, so nothing changes. It prints `9`. Correct.

**One copy of each book:** each book makes one package with one copy. Then the program is the same as the solution of the first Book Shop problem. For its example, `4 10`, `4 8 5 3`, `5 12 8 1` and copies `1 1 1 1`, it prints `13`. Correct.

**The largest input:** 100 books with price 1, 1000 pages and 1000 copies, x = 100,000. I can buy everything, and the money is exactly enough. It prints `100000000`. That fits in an `int`.

**Official tests:** Approaches 3 and 4 pass all 10 CSES tests stored with this site. Approach 2 passes them too, but needs about 2 seconds for the five largest ones on my laptop, and the limit is 1 second. Approach 1 passes the three smallest tests, and I stopped it after 25 seconds on each of the others.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Copies, at most x, largest answer |
| By hand | 3 min | Example 1 |
| Single copies | 6 min | One array, downwards, 10^10 steps |
| Packages | 8 min | List for k = 5, the rest, the reason |
| Code | 7 min | Reading, packages, one pass |
| Test | 5 min | Both examples, no book can be paid |
| Moving window, spoken | 6 min | Chains, base values |
| Challenges and follow-ups | 4 min | Upwards or downwards |
| Reserve | 2 min | |

**Where the time should go:** into the packages. Show for k = 5 that every number is possible and that 6 is not.

**If you get stuck:**

1. Write the solution with single copies. It is correct, and you can improve it step by step.
2. If you forget how to build the packages, ask: which weights do I need to weigh 1 to 5 kilos? The same thinking gives 1, 2, and the rest.
3. If your result is too large, compute the sum of the package sizes. It must be k.

## 9. Interviewer challenges

### About the packages

#### Prove that the packages can make every number of copies.

**What they are testing:** whether the splitting is a memorized trick or something you can defend.

**How to reason:** separate the full packages from the rest. Which range does each part cover, and is there a gap?

**What I say:** "Say the full packages are 1, 2, 4 up to 2^(p−1). They make every number from 0 to 2^p − 1, like the digits of a binary number. With the last package of size r, I can also make r to r + 2^p − 1, and that's k. The first range ends at 2^p − 1, the second one begins at r. Because r is at most 2^p, there's no gap. And all packages together are k copies, so I can never get more."

**Nuance:** if k + 1 is a power of two, for example k = 7, the packages are 1, 2, 4, and there is no smaller last one. A test with only such numbers would not find a missing or wrong last package.

#### Many copies can never be paid. Can you use that?

**What they are testing:** whether you see a simple improvement, and judge its effect.

**How to reason:** how many copies of a book with price h can I pay at all?

**What I say:** "At most x / h. So I can start with `left` = min(copies, x / h). That gives fewer packages for expensive books. But a package that is too expensive costs almost nothing already, because its pass has no step. And for price 1 nothing changes. So the worst case stays the same, and I leave it out."

**Nuance:** it matters if the number of copies can be as large as 10^9 and prices are large too. Then this limit also prevents an overflow in c · price.

### About the moving window

#### Why may the window version go upwards? You said downwards is important.

**What they are testing:** whether you know the reason for the direction, or only the rule.

**How to reason:** what goes wrong with an upward loop, and does it happen here?

**What I say:** "Upwards is wrong if I read an entry of the array that already contains this book. In the window version I don't read earlier entries from the array. I read them from the queue, and the queue got the old value before the entry was replaced. So the old row is still there, as far as I need it."

**Nuance:** the number of copies is limited by the check at the front of the queue. Without this check the program allows any number of copies. Example 1 then gives 40.

#### Ten times fewer steps, but not ten times faster. Why?

**What they are testing:** whether you know that counting steps is only a model.

**How to reason:** compare what the processor does in one step of each loop.

**What I say:** "One step of the simple pass is a comparison of two numbers from an array, in a fixed pattern. The JIT compiler of today's JVM can often do several of these at once. The window has branches that are hard to predict, two more arrays, and jumps of size h in memory. So its step is more expensive. In my measurement the two were about equal. For larger k the window wins at some point, because its work doesn't grow with k."

**Nuance:** the measurement was on one laptop with other programs running. The growth rates are certain, the milliseconds are not.

## 10. Follow-up questions the interviewer might ask

**"What if the shop has unlimited copies?"**
Then one upward pass per book is right: `best[m - h]` may already contain this book. O(n · x) time, O(x) space. This is the loop of [[cses-minimizing-coins|Minimizing Coins]] with a maximum.

**"Print how many copies of each book to buy."**
Keep one bit for each package and amount: was this package taken here? Then go back from `best[x]` through the packages in reverse order, and add up the sizes. With about 1000 packages and 100,001 amounts that is about 10^8 bits, or 12.5 MB. O(n · x · log k) time.

**"You may carry at most 50 books."**
The number of copies becomes a second limit. Use `best[b][m]` for at most b copies, and go downwards in both. A package of c copies uses c of the b. O(n · x · 50 · log k) time and O(50 · x) space. With all limits at the maximum this is too slow for one second.

**"What if x is up to 10^9, but there are only few books with few copies?"**
An array over the money is impossible. If the total number of pages T is small, turn the table round: the lowest price for exactly p pages. The same packages work. O(n · T · log k) time, O(T) space.

**"Each copy after the first is one unit cheaper."**
Then a package no longer has a price that depends only on its size, so the splitting breaks. The prices also break the fixed step h in the window version. Trying each number of copies for each amount still works: O(x · K) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using only powers of two.** With packages 1, 2, 4 for k = 5, up to 7 copies can be bought. Example 2 gives `56` instead of `40` (verified).
- **Forgetting the rest.** With 1 and 2 only, 4 and 5 copies can't be made. Example 2 gives `24` (verified). Example 1 is still right, because its best answer uses 3 copies, which 1 and 2 can make. So the official example does not show either mistake.
- **Taking the best ratio of pages to price first.** For x = 6, one copy of a book for 4 with 9 pages, and two copies of a book for 3 with 6 pages, this gives `9`. Two copies of the second book give `12` (verified).
- **Ignoring the stock.** With unlimited copies Example 1 would give `40` (verified).

### Implementation mistakes

> [!MISTAKE] Going upwards in the pass for a package
> Then a package can be bought several times, and the stock is ignored. Example 2 gives `80` instead of `40` (verified). That is ten copies, as many as the money allows.

- **In Approach 4: comparing old values without a base.** If the queue holds `best[m]` and not `best[m] - j * s`, the values can't be compared, because their bonus grows with the distance. In my test every old value then lost against the newer one, and Example 1 gave `0` (verified).
- **In Approach 4: removing the front too early.** With `<=` instead of `<` in the check, only k − 1 copies are allowed. Example 1 gives `21` (verified): two copies of book 1, one of book 2.
- **In Approach 4: not emptying the queue between two remainders.** Then values of another chain take part. Three books with the prices `2 3 2`, the pages `5 4 6`, the copies `3 1 3` and x = 3 then give `7` instead of `6` (verified). All examples above still come out right, so test this against a slow solution with random inputs.
- **Slow input is not the problem here.** There are only 302 numbers. The time goes into the loops.

## 12. Pattern recognition

**The pattern:** the **bounded knapsack**: each item can be used up to a given number of times. It lies between the 0/1 knapsack (once) and the unbounded one (any number of times). See the lesson [[a11-knapsack|Knapsack]].

**Signals in the problem statement:**

- Items with a cost, a value and a number of pieces.
- A limit for the total cost that is small enough for an array index.
- The direct solution is right but multiplies with the number of pieces.

**Related problems in this list:**

- [[cses-book-shop|Book Shop]]: the same shop with one copy of each book. Read it first.
- [[cses-minimizing-coins|Minimizing Coins]]: unlimited pieces, and the smallest number of them.
- [[cses-money-sums|Money Sums]]: only asks which sums are possible.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: a yes-or-no knapsack, where equal numbers could be packed in the same way.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the tool behind Approach 4.

**Takeaway:** many equal items need no separate decisions. Packages of 1, 2, 4, … and the rest make every number with few items.

## 13. 60-second revision card

**Key insight:** k equal copies are replaced by packages of 1, 2, 4, … copies and a last one with the rest. They make every number from 0 to k, and nothing above k.

**Invariant:** after each package, `best[m]` is the most pages for at most m money with the packages seen so far, each used at most once.

**Complexity:** O(n · x · log k) time, about 10^8 steps. O(x) space. With a moving window per remainder: O(n · x).

**Code skeleton:**

```java title="Book Shop II with packages"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // only 302 numbers, so this is fast enough
        int n = in.nextInt(), x = in.nextInt();
        int[][] book = new int[3][n];                       // prices, pages, copies
        for (int[] row : book) {
            for (int i = 0; i < n; i++) row[i] = in.nextInt();
        }
        int[] best = new int[x + 1];
        for (int i = 0; i < n; i++) {
            int left = book[2][i];
            for (int size = 1; left > 0; size *= 2) {
                int c = Math.min(size, left), h = c * book[0][i], s = c * book[1][i];
                left -= c;
                for (int m = x; m >= h; m--) best[m] = Math.max(best[m], best[m - h] + s);
            }
        }
        System.out.println(best[x]);
    }
}
```

**Main traps:**

- The last package gets the rest, so that the sum is k.
- The pass goes downwards.
- `best[m]` means "at most m", and the answer is `best[x]`.

**What to say in one breath:** "It's a knapsack with limited copies. I tie the copies of each book into packages of 1, 2, 4 and so on, plus the rest, so ten packages can make every number up to a thousand. Each package is an item that I take once or not, with one downward pass over the money. That's 10^8 simple steps, and with a moving window per remainder it could be 10^7."
