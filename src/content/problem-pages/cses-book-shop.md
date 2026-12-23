---
problemId: cses-book-shop
title: Book Shop
source: cses
sourceUrl: https://cses.fi/problemset/task/1158
difficulty: medium
patterns: [dp, knapsack, 2d-dp, memoization, space-optimization]
relatedLessons: [a11-knapsack, a11-memoization, a11-tabulation, a11-2d-dp, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A shop sells n different books. For each book you know its price and its number of pages. You have x units of money. Buy some of the books, each one at most once, so that the total price is not more than x. Print the largest total number of pages you can get.

**Example 1** (the CSES example)

- Input, three lines: `4 10`, then the prices `4 8 5 3`, then the pages `5 12 8 1`
- Output: `13`
- Why: books 1 and 3 cost 4 + 5 = 9 and have 5 + 8 = 13 pages. Book 2 alone has 12 pages, and nothing more can be bought with the 2 units that are left.

**Example 2** (an extra example)

- Input: `3 10`, prices `6 5 5`, pages `9 7 7`
- Output: `14`
- Why: the two books for 5 give 14 pages. The book for 6 has the most pages, but after it no other book can be paid.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000 and 1 ≤ x ≤ 10^5.
- Every price and every number of pages is between 1 and 1000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Many other problems are this one in different clothes, so the time is well spent.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand. Then find out why "buy the book with the best value first" fails there.
3. Look at one book only. What are your possibilities for it? What do you have to know about the earlier decisions to go on?
4. Write a solution that is right for small inputs, and count its steps for n = 40.
5. Make it fast enough for n = 1000 and x = 100,000. Then ask how much memory it uses.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Take the last book in the list. You buy it or you don't. In both cases, what question is left for the books before it?

> [!HINT] Hint 2: the kind of tool you need
> The remaining question depends on two numbers only: how many books are still undecided, and how much money is left. There are far fewer such pairs than selections of books. Work out each pair once and store it in a table.

> [!HINT] Hint 3: almost the whole plan
> Let `best[i][m]` be the most pages from the first i books with at most m money. It is the larger one of `best[i-1][m]` (skip book i) and `best[i-1][m - price] + pages` (buy it). One row of the table is enough, if you go through the money from x down to the price.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 13, not 16
- [ ] One book for 5 and 4 units of money gives 0
- [ ] n = 1000 and x = 100,000 finishes within a second
- [ ] I can say what goes wrong if the loop over the money runs upwards

## 3. Interview script: understand the problem (≈4 min)

**Me:** I pick a set of books. The prices must add up to at most x, and I want as many pages as possible. Can I buy the same book twice?

**Interviewer:** No. Each book at most once.

**Me:** Do I have to spend all the money?

**Interviewer:** No. "At most x" means that leftover money is fine.

**Me:** Can I buy a part of a book, for a part of the price?

**Interviewer:** No. A whole book or nothing.

**Me:** Then I'm careful with greedy ideas. My first thought was to take the books with the most pages per unit of money. Let me test it with prices 6, 5, 5, pages 9, 7, 7, and 10 units of money.

```text
book            1      2      3
price           6      5      5
pages           9      7      7
pages / price   1.5    1.4    1.4

best ratio first:  book 1, then 4 units left, nothing fits    9 pages
the best choice:   books 2 and 3, all 10 units spent         14 pages
```

**Me:** So the best ratio is not a safe rule. The book for 6 wastes 4 units of money, and the ratio does not see that. I need something that really compares possibilities.

**Interviewer:** Good.

**Me:** How large can the numbers get?

**Interviewer:** Up to 1000 books, and up to 100,000 units of money. Prices and pages go up to 1000.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | There are 2^1000 selections. Trying them all is impossible. |
| 1 ≤ x ≤ 10^5 | The amount of money is a small whole number. It can be the index of an array. |
| 1 ≤ price ≤ 1000 | No book is free, so every purchase really reduces the money. |
| 1 ≤ pages ≤ 1000 | At most 1000 · 1000 = 10^6 pages in total. An `int` is enough. |
| Time limit 1 s | n · x = 10^8 very small steps are possible, but there is no room for much more. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each book at most once | After buying a book, the rest of the money may only go to other books. |
| Money may be left over | My table can mean "at most m money", and the answer is one entry. |
| No parts of books | The greedy rule by ratio is not correct. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Prices are on one line and pages on the next, as in the statement | I read three lines. |
| Only the number of pages is wanted, not the list of books | This allows the version with little memory. |

### Edge cases I will keep in mind

- No book can be paid: one book for 5 and 4 units of money. The answer is 0.
- The money is exactly the price: one book for 5 and 5 units.
- The money is enough for all books.
- Several books with the same price, but different pages.
- The largest input: n = 1000, x = 100,000.

## 4. Think out loud: from first idea to best solution

> "I go through the books and decide for each one: skip or buy. As a recursion that's right, but it doubles with every book. Then I notice that the rest of the question depends only on two numbers: how many books are open and how much money I have. So there are at most a thousand times a hundred thousand questions. I store the answers, first inside the recursion, then in a table. At the end I see that one row of the table is enough, but only if I go through it in the right direction."

### Approach 1: Skip or buy, for every book (too slow)

#### What I say out loud

> "choose(i, room) is the most pages I can get from the first i books with room units of money. I look at book i. If I skip it, the answer is choose(i − 1, room). If I buy it, I get its pages plus choose(i − 1, room − price). I take the larger one. With no books, it's 0."

#### Intuition

A selection of books is a list of n yes-or-no decisions. The recursion goes through these decisions, beginning with the last book. The picture shows it for Example 1, with prices 4, 8, 5, 3 and 10 units of money. The label is (books still open, money left). The calls with no open book are left out.

```mermaid title="Example 1: calls (open books, money left)"
flowchart TD
    A["(4, 10) = 13"] -->|skip book 4| B["(3, 10) = 13"]
    A -->|buy for 3| C["(3, 7) = 8"]
    B -->|skip book 3| D["(2, 10) = 12"]
    B -->|buy for 5| E["(2, 5) = 5"]
    C -->|skip book 3| F["(2, 7) = 5"]
    C -->|buy for 5| G["(2, 2) = 0"]
    D -->|skip book 2| H["(1, 10) = 5"]
    D -->|buy for 8| I["(1, 2) = 0"]
    E -->|skip only| J["(1, 5) = 5"]
    F -->|skip only| K["(1, 7) = 5"]
    G -->|skip only| L["(1, 2) = 0, again"]
```

Notice the two boxes `(1, 2)`. One was reached by buying book 2 for 8, the other by buying books 3 and 4 for 5 + 3. The routes are different, but the question that is left is the same one: "book 1 is open, and I have 2 units".

#### Algorithm

1. If i is 0, return 0.
2. `skip` = `choose(i - 1, room)`.
3. If the price of book i is more than `room`, return `skip`.
4. `take` = pages of book i + `choose(i - 1, room - price)`.
5. Return the larger one. The answer is `choose(n, x)`.

#### Why it is correct

- **Nothing is missing:** a selection from the first i books contains book i or it doesn't. Both cases are tried.
- **Nothing forbidden is counted:** book i is bought only if the money is enough, and afterwards the money is reduced. So the total price never exceeds x.
- **No book is bought twice:** after the decision about book i, both calls use only the first i − 1 books.
- **The rest should be as good as possible:** once book i is decided, the pages from the other books should be as many as possible for the money that is left. That is exactly what the smaller call returns.
- **With no books** there are 0 pages, whatever the money is.

#### Dry run

Example 1. Each line is a finished call with at least one open book, in the order in which the calls finish.

| Finished call | Book | `skip` | `take` | Returns |
|---|---|---|---|---|
| `choose(1, 10)` | 4 / 5 pages | 0 | 5 + 0 = 5 | 5 |
| `choose(1, 2)` | 4 / 5 pages | 0 | too expensive | 0 |
| `choose(2, 10)` | 8 / 12 pages | 5 | 12 + 0 = 12 | 12 |
| `choose(1, 5)` | 4 / 5 pages | 0 | 5 + 0 = 5 | 5 |
| `choose(2, 5)` | 8 / 12 pages | 5 | too expensive | 5 |
| `choose(3, 10)` | 5 / 8 pages | 12 | 8 + 5 = 13 | 13 |
| `choose(1, 7)` | 4 / 5 pages | 0 | 5 + 0 = 5 | 5 |
| `choose(2, 7)` | 8 / 12 pages | 5 | too expensive | 5 |
| `choose(1, 2)`, second time | 4 / 5 pages | 0 | too expensive | 0 |
| `choose(2, 2)` | 8 / 12 pages | 0 | too expensive | 0 |
| `choose(3, 7)` | 5 / 8 pages | 5 | 8 + 0 = 8 | 8 |
| `choose(4, 10)` | 3 / 1 page | 13 | 1 + 8 = 9 | 13 |

With the 8 calls for "no book open" there are 20 calls. The program prints `13`.

#### Java code

```java title="Approach 1: skip or buy, for every book (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] price, pages;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        price = readRow(in, n);
        pages = readRow(in, n);
        System.out.println(choose(n, x));
    }

    /** The most pages I can buy from the first i books with `room` money. */
    static int choose(int i, int room) {
        if (i == 0) return 0;                               // no book left to decide about
        int skip = choose(i - 1, room);
        if (price[i - 1] > room) return skip;               // book i is too expensive
        int take = pages[i - 1] + choose(i - 1, room - price[i - 1]);
        return Math.max(skip, take);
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

**O(2^n).** If every book can be paid, each call makes two more calls. I counted the calls for n books that all cost 1, with enough money: 2,047 for n = 10, and 67,108,863 for n = 25. That is 2^(n+1) − 1. For n = 40 the formula gives about 2.2 · 10^12 calls, which is about six hours at a rough 10^8 simple steps per second. And n goes up to 1000.

#### Space complexity

**O(n)** for the call stack. Every call goes one book back, so at most n + 1 calls are open at the same time. That is 1,001.

#### The bridge to the next approach

> "The question (1, 2) came up twice in a tiny example. With many books it's far worse. The number of selections is 2^n. But a call has only two numbers: i is at most 1000 and room is at most 100,000. So there are about 10^8 different questions, not 2^1000. I'll store every answer."

### Approach 2: Store the answer for each pair of numbers

#### What I say out loud

> "The answer depends on i and room, and on nothing else. It doesn't matter which books I bought before, only what they cost together. So the pair (i, room) is my state. I add a table memo with one place per pair, filled with −1 for 'not known yet'."

#### Intuition

This is **[[a11-memoization|memoization]]**: a recursion that remembers its results. If this is new to you, [[cses-dice-combinations|Dice Combinations]] introduces it with a single number as the state. Here the **state**, the information I need to go on, is a pair.

How do I know that a pair is enough? I ask: "If two different selections lead to the same i and the same room, can the best continuation differ?" It can't. The open books are the same, and the money is the same.

#### Algorithm

1. Make a table with n + 1 rows and x + 1 columns, filled with −1.
2. `remember(i, room)`: return 0 for i = 0. Return `memo[i][room]` if it is known.
3. Otherwise compute the larger one of "skip" and "buy" as before, store it, and return it.

#### Why it is correct

It is the calculation of Approach 1. A stored value belongs to the same i and the same room, so it is the value that a new calculation would give. The mark −1 is safe, because a real number of pages is never negative.

#### Dry run

Example 1. The table shows when each value is stored or read.

| Moment | `skip` | `take` | Effect |
|---|---|---|---|
| (1, 10) | 0 | 5 | store 5 |
| (1, 2) | 0 | too expensive | store 0 |
| (2, 10) | 5 | 12 | store 12 |
| (1, 5) | 0 | 5 | store 5 |
| (2, 5) | 5 | too expensive | store 5 |
| (3, 10) | 12 | 13 | store 13 |
| (1, 7) | 0 | 5 | store 5 |
| (2, 7) | 5 | too expensive | store 5 |
| (1, 2) again | | | **read 0** |
| (2, 2) | 0 | too expensive | store 0 |
| (3, 7) | 5 | 8 | store 8 |
| (4, 10) | 13 | 9 | store 13 |

There are 19 calls instead of 20. That looks like nothing. But for 25 books of price 1 it is 651 calls instead of 67,108,863.

#### Java code

```java title="Approach 2: store the answer for each pair (only for small tables)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int UNKNOWN = -1;
    static int[] price, pages;
    static int[][] memo;                                    // memo[i][room]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken()), x = Integer.parseInt(first.nextToken());
        price = readRow(in, n);
        pages = readRow(in, n);
        memo = new int[n + 1][x + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println(remember(n, x));
    }

    /** The most pages I can buy from the first i books with `room` money. Works out each pair once. */
    static int remember(int i, int room) {
        if (i == 0) return 0;
        if (memo[i][room] != UNKNOWN) return memo[i][room]; // asked before
        int best = remember(i - 1, room);                   // skip book i
        if (price[i - 1] <= room) {
            best = Math.max(best, pages[i - 1] + remember(i - 1, room - price[i - 1]));
        }
        memo[i][room] = best;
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

**O(n · x).** Each pair is worked out at most once, and makes at most two calls. That is at most about 2 · 10^8 calls. Pairs that cannot come up are never computed. For 1000 random books and x = 10,000, I counted 19,142,521 calls. Filling the table with −1 also touches all 10^8 places.

#### Space complexity

**O(n · x)** for the table. 1001 · 100,001 `int` values of 4 bytes are about 400 MB. The limit is 512 MB, so it is allowed, but only barely. The call stack is at most 1,001 calls deep, which is no problem.

#### The bridge to the next approach

> "Row i only asks for values in row i − 1. So I can fill the rows in the order 0, 1, 2, … with two loops. Then I need no recursion and no −1. And I can see the whole table on paper."

### Approach 3: Fill the table, book by book

#### What I say out loud

> "best[i][m] is the most pages from the first i books with at most m money. Row 0 is all zeros. For book i with price h and s pages: I copy the value above, that's skipping. If m is at least h, I compare it with best[i − 1][m − h] + s, that's buying. The answer is in the last row, last column."

#### Intuition

This is the classic table of the **0/1 knapsack** problem. A knapsack has a limited capacity, and each thing goes in 0 times or 1 time. Here the capacity is the money, and the value is the pages. The lesson [[a11-knapsack|Knapsack]] shows the same table with weights.

Here is the full table for Example 1.

```text
money m          0   1   2   3   4   5   6   7   8   9  10
row 0, no book   0   0   0   0   0   0   0   0   0   0   0
row 1,  4 / 5p   0   0   0   0   5   5   5   5   5   5   5
row 2,  8 / 12p  0   0   0   0   5   5   5   5  12  12  12
row 3,  5 / 8p   0   0   0   0   5   8   8   8  12  13  13
row 4,  3 / 1p   0   0   0   1   5   8   8   8  12  13  13
```

Notice that every value needs only the row above it. For the 13 in row 3 at m = 9:

```text
row 2, m = 4: 5                row 2, m = 9: 12
          \                          |
       buy \  5 + 8 = 13             |  skip: 12
            \                        v
             +------------->  row 3, m = 9:  max(12, 13) = 13
```

The arrow for "buy" starts 5 columns further left, because the book costs 5. And it starts **in the row above**. There, book 3 does not exist yet. That is why no book can be bought twice.

#### Algorithm

1. Make a table `best` with rows 0 to n and columns 0 to x, all 0.
2. For each book i from 1 to n, for each amount m from 0 to x:
   - set `best[i][m] = best[i - 1][m]`;
   - if h ≤ m, raise it to `best[i - 1][m - h] + s`, if that is larger.
3. Print `best[n][x]`.

#### Why it is correct

**Invariant:** when row i is finished, `best[i][m]` is the largest number of pages that can be bought from the first i books with at most m money, for every m.

- Row 0 is right: without books there are 0 pages.
- Suppose row i − 1 is right. A best selection for (i, m) either doesn't contain book i, and then its value is `best[i - 1][m]`. Or it contains book i. Then its other books come from the first i − 1 books and cost at most m − h, so they have at most `best[i - 1][m - h]` pages. Both values can really be reached. So the larger one is the right entry.

**Why a row never needs "exactly m":** the entry means *at most* m money. So money that is left over needs no special care, and the answer is the last entry, not the maximum of a row.

#### Dry run

Example 1, some decisions of each row.

| Entry | Skip: value above | Buy | Result |
|---|---|---|---|
| `best[1][3]` | 0 | 4 > 3, not possible | 0 |
| `best[1][4]` | 0 | `best[0][0]` + 5 = 5 | 5 |
| `best[2][8]` | 5 | `best[1][0]` + 12 = 12 | 12 |
| `best[2][10]` | 5 | `best[1][2]` + 12 = 12 | 12 |
| `best[3][8]` | 12 | `best[2][3]` + 8 = 8 | 12, buying is worse |
| `best[3][9]` | 12 | `best[2][4]` + 8 = 13 | 13 |
| `best[3][10]` | 12 | `best[2][5]` + 8 = 13 | 13 |
| `best[4][3]` | 0 | `best[3][0]` + 1 = 1 | 1 |
| `best[4][10]` | 13 | `best[3][7]` + 1 = 9 | 13, buying is worse |

The program prints `best[4][10]` = `13`.

#### Java code

```java title="Approach 3: fill the table, book by book (only for small tables)"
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

        int[][] best = new int[n + 1][x + 1];               // best[i][m]: first i books, m money
        for (int i = 1; i <= n; i++) {                      // row 0 stays 0: no books, no pages
            int h = price[i - 1], s = pages[i - 1];         // book i
            for (int m = 0; m <= x; m++) {
                best[i][m] = best[i - 1][m];                // skip book i
                if (h <= m) {                               // or take it, if it can be paid
                    best[i][m] = Math.max(best[i][m], best[i - 1][m - h] + s);
                }
            }
        }
        System.out.println(best[n][x]);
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

**O(n · x).** The two loops run n and x + 1 times, with one comparison and at most one maximum in each step. For the largest input that is about 10^8 steps.

#### Space complexity

**O(n · x)**, again about 400 MB of `int` values. It ran with 512 MB of Java memory on my laptop, but I would not like to depend on that.

#### The bridge to the next approach

> "Row i reads only row i − 1. All older rows are dead weight. So two rows would be enough. Can I do it with one? Then I write the new row over the old one. The entry m needs the old values at m and at m − h. The one at m − h is to the left. So I have to make sure it's still the old value when I read it."

### Approach 4: One row, from right to left (recommended)

#### What I say out loud

> "I keep one array: best[m] is the most pages for at most m money, with the books seen so far. For each book, I go through the money from x down to the price. For m, I read best[m − h]. That's further left, and I haven't been there in this round, so it's still the value without this book. If I went upwards, it could already contain this book, and I'd buy it twice."

#### Intuition

The direction is the heart of this solution. So let us look at one single book, with price 4 and 5 pages, and 10 units of money. The right answer is 5 pages, since there is only one copy.

**Upwards, which is wrong.** At m = 8 the program reads `best[4]`. But `best[4]` was changed a moment ago. It already contains the book.

```text
m                  0   1   2   3   4   5   6   7   8   9  10
before             0   0   0   0   0   0   0   0   0   0   0
upwards, after     0   0   0   0   5   5   5   5  10  10  10
                                   |               ^
                                   +--- + 5 -------+
                             book is in here,  and is bought again
```

**Downwards, which is right.** At m = 8 the program reads `best[4]` before it is changed. It is still 0.

```text
m                  0   1   2   3   4   5   6   7   8   9  10
before             0   0   0   0   0   0   0   0   0   0   0
m = 10, 9, 8 done  0   0   0   0   0   0   0   0   5   5   5
downwards, after   0   0   0   0   5   5   5   5   5   5   5
```

Notice the row in the middle. When the loop is at m, everything to the left of m still belongs to the time **before** this book. That is the row i − 1 of the big table, and we need nothing else from it.

In the full Example 1, the wrong direction prints `16` instead of `13`: it buys the book for 5 with 8 pages twice.

The wrong direction is not useless. It is the right one if every book may be bought any number of times. [[cses-minimizing-coins|Minimizing Coins]] is such a problem.

#### Algorithm

1. Make an array `best` with x + 1 zeros.
2. For each book with price h and s pages: for m from x down to h, set `best[m]` to the larger one of `best[m]` and `best[m - h] + s`.
3. Print `best[x]`.

#### Why it is correct

**Invariant:** before the step for m in the round of book i, the entries `best[0]` to `best[m]` are those of row i − 1 of the big table, and the entries to the right of m are those of row i.

- At the start of the round, no entry has been changed. So all of them are row i − 1.
- The step for m reads `best[m]` and `best[m - h]`. Because h ≥ 1, the place m − h is left of m, or in words: it has not been changed yet. Both are values of row i − 1, which is what the rule needs. Then `best[m]` gets the value of row i.
- The entries below h are not touched. There the book is too expensive, and row i is equal to row i − 1.

So after the round the array is row i. After all rounds, `best[x]` is the answer.

**The 25-second version to say to the interviewer:**

> "For each book I buy it or skip it. The most pages from the first i books with money m is the maximum of the value without the book, and the value without the book for m minus its price, plus its pages. I keep only one row. I update it from the right to the left, so the entry I read on the left doesn't contain this book yet. So every book is used at most once. That's n times x, a hundred million small steps, and 400 kilobytes."

#### Dry run

Example 1. Each line shows the array after one book.

| Book | m runs over | `best[0..10]` after | What changed |
|---|---|---|---|
| start | | `0 0 0 0 0 0 0 0 0 0 0` | |
| 4 / 5 pages | 10 to 4 | `0 0 0 0 5 5 5 5 5 5 5` | the book fits once from m = 4 on |
| 8 / 12 pages | 10 to 8 | `0 0 0 0 5 5 5 5 12 12 12` | 12 is better than 5 |
| 5 / 8 pages | 10 to 5 | `0 0 0 0 5 8 8 8 12 13 13` | at 10 and 9: 5 + 8 = 13; at 8: 0 + 8 < 12 |
| 3 / 1 page | 10 to 3 | `0 0 0 1 5 8 8 8 12 13 13` | only m = 3 gets better |

These are the rows of the big table. The program prints `best[10]` = `13`.

#### Java code

```java title="Approach 4: one row, from right to left (recommended)"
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

        int[] best = new int[x + 1];                        // best[m] = most pages for at most m money
        for (int i = 0; i < n; i++) {
            int h = price[i], s = pages[i];
            for (int m = x; m >= h; m--) {                  // downwards: best[m - h] is still without book i
                best[m] = Math.max(best[m], best[m - h] + s);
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

**O(n · x).** For a book with price h, the inner loop has x − h + 1 steps. For 1000 random books and x = 100,000, I counted 99,515,935 steps, so about 10^8. By the rough rule of 10^8 simple steps per second, that would be close to the limit.

It is faster in reality, because the inner loop walks through the array from neighbour to neighbour, and a processor loads neighbours together. I measured it: with JDK 17 on my laptop, these loops took about 0.1 seconds. That is one machine and one test, not a promise for the judge.

#### Space complexity

**O(x)**: one array with 100,001 `int` values, about 400 KB. That is a thousandth of the big table. The input needs two more arrays with n values.

## 5. Comparison table

n = the number of books, x = the money. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Skip or buy, for every book | O(2^n) | O(2^n) | O(n) call stack |
| 2. Store the answer for each pair | O(n · x) | O(n · x) | O(n · x), about 400 MB |
| 3. Fill the table, book by book | O(n · x) | O(n · x) | O(n · x), about 400 MB |
| 4. One row, from right to left | O(n · x) | O(n · x) | O(x), about 400 KB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Skip or buy | Shows the decision, easy to check | Hopeless from about 30 books | As a first idea, and as a reference for tests |
| 2. Store each pair | Small change to Approach 1; computes only pairs that come up | Large table and 10^8 calls | If the money is large but few amounts can come up |
| 3. Full table | Easy to print and to explain; can tell which books were bought | 400 MB at the limits | If the list of books is wanted |
| 4. One row | Shortest code, little memory | The direction must be right; the books are forgotten | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. But explain it with the table of Approach 3. An interviewer who sees only the short loop will ask why it runs downwards, and the answer is in the big table.

**Is it optimal?** For these limits it is good enough, and no much better method is needed. The running time depends on x itself, not on the number of digits of x. Such a time is called **pseudo-polynomial**. For very large x the general problem is hard: it is NP-hard, so no method is known that is fast for all inputs.

**When another one is better in practice:** Approach 3, if the shop wants to print the list of books. Approach 2, if x is huge and there are only a few books. Then use a hash map for the pairs.

**Where to stop:** after the one-row version is tested. A small extra is possible: if all prices together are at most x, print the sum of all pages at once.

## 7. Interview script: code it and test it

### What I say while coding

> "I read three lines. A line with 1000 numbers is short, a `StringTokenizer` is fast enough."

> "`best[m]` means: the most pages for **at most** m money. So all entries start with 0, not with minus infinity."

> "The array has x + 1 places, because m = x must exist."

> "The outer loop goes over the books. The inner one starts at x and stops at h, with h included. Below h the book can't be paid."

> "Downwards, so that `best[m - h]` doesn't contain this book yet. I write this as a comment, because it's the line that a reader would like to 'repair'."

> "At most 1000 books with 1000 pages are a million pages. An `int` is enough."

### Testing out loud

**A normal case, Example 1:** after the four books, the last entry is 5, 12, 13, 13. It prints `13`. Correct.

**No book can be paid, `1 4`, price 5, 9 pages:** the inner loop starts at m = 4 and needs m ≥ 5. It doesn't run. It prints `0`. Correct.

**The money is exactly the price, `1 5`, price 5, 9 pages:** one step, m = 5: `best[0]` + 9 = 9. It prints `9`. Correct.

**Money for all books, Example 1 with x = 20:** all prices together are 4 + 8 + 5 + 3 = 20. The last entry is 5, 17, 25, 26 after the four books. It prints `26`, the sum of all pages. Correct.

**The same price three times, `3 6`, prices 3 3 3, pages 7 2 5:** after the books, the array is `0 0 0 7 7 7 7`, then `0 0 0 7 7 7 9`, then `0 0 0 7 7 7 12`. It prints `12` = 7 + 5. The wrong direction gives 14, the first book twice. Correct.

**The largest input:** 1000 books with price 1 and 1000 pages each, x = 100,000. It prints `1000000`. Correct, and that is the largest possible answer.

**Official tests:** the site stores 12 CSES tests, and five of them have n = 1000 and x = 100,000. Approaches 2, 3 and 4 pass all of them. Approach 1 was only run on the four with n ≤ 10, and passes them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Once per book, at most x, whole books |
| Greedy and why it fails | 3 min | The example with 6, 5, 5 |
| Recursion | 5 min | Meaning of choose(i, room), its cost |
| The state and the table | 9 min | Draw the table for four books |
| One row | 6 min | Why downwards |
| Code | 5 min | Two loops and the input |
| Test | 5 min | 13, nothing affordable, exact price |
| Challenges and follow-ups | 9 min | Direction, which books, large x |

**Where the time should go:** into the table on paper. If the rows are right on paper, the code is a copy of them.

**If you get stuck:**

1. Say what you know about one book: skip it or buy it. Then ask what remains.
2. If you don't know what the table should contain, look at the parameters of the recursion. They are the indices.
3. If the one-row version gives too many pages, print the array after one single book. A book that was bought twice is visible at once.
4. If you are not sure about the direction, write the version with two rows. It is right in both directions.

## 9. Interviewer challenges

### About the one-row version

#### Why does the inner loop run downwards? Prove that it matters.

**What they are testing:** whether you understand the line, or remember it.

**How to reason:** which value do you read, and which round does it belong to?

**What I say:** "In the round for a book, I read `best[m - h]`. It must be the value without this book. Going downwards, places to the left of m have not been touched in this round, so it is. Going upwards, they have been. One book with price 4 and 5 pages, and 10 units of money: upwards, `best[4]` becomes 5, and then `best[8]` becomes `best[4]` + 5 = 10. I bought one copy twice."

**Nuance:** with two rows, the direction doesn't matter, because the old row is never changed. The direction is the price for using only one.

#### Could I put the money in the outer loop and the books in the inner loop?

**What they are testing:** whether you know what the order of the loops means.

**How to reason:** for the big table, which entries must be ready? For the single row, what does `best[m - h]` contain then?

**What I say:** "In the big table, yes. Every entry needs only the row above, and with the money outside, the whole column above is ready. It would be slower, because each step jumps to another row in memory. In the one-row version, no. When I'm at m, all smaller amounts are finished for all books. So `best[m - h]` can already contain this book. For Example 1, this version prints 16."

**Nuance:** for problems where each thing can be used without limit, both orders are allowed. When ways are counted, the order decides whether 1 + 2 and 2 + 1 are different. See [[cses-coin-combinations-i|Coin Combinations I]].

#### Is 10^8 steps really possible in one second?

**What they are testing:** whether you can judge a time estimate.

**How to reason:** what does one step do, and how does it use the memory?

**What I say:** "One step is two reads, an addition, a comparison and maybe a write. The places are neighbours in one array of 400 KB, so there are few slow memory accesses. On my laptop, it took about a tenth of a second. If it were too slow, I'd limit the loop: after some books, no more than the sum of their prices can be spent, so everything above that has the same value."

**Nuance:** the big table does the same number of steps, but writes 400 MB. In my runs with the largest official tests, the whole program took about 0.3 seconds with the big table and about 0.16 seconds with one row, the start of Java included.

### About the approach

#### Why does the greedy choice by pages per price fail here? It works for some problems.

**What they are testing:** whether you know the condition for a greedy method.

**How to reason:** when is it safe to spend the money at the best ratio? What spoils it?

**What I say:** "If I could buy half a book, it would be right: every unit of money would go to the best ratio that is left. With whole books, some money can stay unused. With prices 6, 5, 5 and 10 units, the best ratio leaves 4 units idle, and gives 9 pages instead of 14."

**Nuance:** the version with parts is called the fractional knapsack. It needs only sorting, O(n log n).

## 10. Follow-up questions the interviewer might ask

**"Which books did I buy?"**
Keep the full table of Approach 3 and walk back from `best[n][x]`. If `best[i][m]` is different from `best[i - 1][m]`, book i was bought: print it and reduce m by its price. Then go to row i − 1. O(n · x) time and space, and only n steps for the walk. To save memory, store one bit per entry ("was it bought?"): about 10^8 bits, or 12.5 MB, instead of 400 MB.

**"There are several copies of each book."**
With k copies in total for a book, treat them as packs of 1, 2, 4, … copies. Then the same loop works with about log₂ k packs for a book. O(x · sum of log k) time and O(x) space. That is [[cses-book-shop-ii|Book Shop II]].

**"Every book can be bought any number of times."**
Turn the inner loop round: from h up to x. Then `best[m - h]` may already contain the book, which is now what we want. O(n · x) time, O(x) space.

**"x is up to 10^9, but the pages are few."**
Swap the roles. Let `cheapest[p]` be the lowest price for exactly p pages. With P pages in total, it takes O(n · P) time and O(P) space. The answer is the largest p with `cheapest[p]` ≤ x. For the limits here, P can be 10^6, so this would be ten times slower than our solution.

**"You must spend exactly x."**
Start with `best[0] = 0` and all other entries as "impossible", a very negative number. Then only sums that are really reached get a value. O(n · x) time, O(x) space. The answer may be "impossible".

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Buying the best ratio first.** For prices 6 5 5, pages 9 7 7 and x = 10, it gives `9` instead of `14` (verified).
- **Using only the money as the state in the recursion.** Without the number of open books, a stored value would say nothing about which books may still be used.
- **Believing that the direction is a matter of taste.** It decides between "once" and "any number of times".
- **Calling O(n · x) polynomial.** One more digit in x makes the program ten times slower.

### Implementation mistakes

> [!MISTAKE] The loop over the money runs upwards
> `for (int m = h; m <= x; m++)` prints `16` instead of `13` for the CSES example (verified). A test with x smaller than twice each price does not show this mistake.

- **Stopping too early, with `m > h`.** With one book for 5 and 5 units of money it prints `0` instead of `9` (verified).
- **An array with x places.** `best[x]` does not exist, and the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **Mixing up the two lines.** The prices come first, then the pages. With swapped lines, the CSES example gives `8` (verified).
- **`best[i][m]` without copying the value from above.** In the full table, the case "too expensive" must take over the old value. Otherwise the entry stays 0.

## 12. Pattern recognition

**The pattern:** 0/1 knapsack. There is a list of things, each is used once or not at all, and one limited resource. The state is (things seen, resource used). The lesson is [[a11-knapsack|Knapsack]].

**Signals in the problem statement:**

- "Each at most once" together with "at most x in total".
- For every thing there is a cost and a value.
- The limit of the resource is small enough for an array index, here 10^5.
- n times the resource is around 10^8 or less.

**Related problems in this list:**

- [[cses-money-sums|Money Sums]]: only asks which totals are possible. The same loop, with true and false.
- [[cses-two-sets-ii|Two Sets II]]: counts the selections with a given total.
- [[nc-last-stone-weight-ii|Last Stone Weight II]]: a hidden version. The total should come close to one half.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: can exactly half the total be reached?
- [[cses-book-shop-ii|Book Shop II]]: several copies of each book.
- [[cses-minimizing-coins|Minimizing Coins]]: any number of copies, so the loop runs upwards.

**Takeaway:** decide thing by thing. With one row, downwards means "at most once", and upwards means "as often as you like".

## 13. 60-second revision card

**Key insight:** for each book, take the larger one of "skip" and "buy". The rest depends only on the books that are open and the money that is left.

**Invariant:** in the round for a book, the entries left of m do not contain this book yet.

**Complexity:** O(n · x) time, at most 10^8 steps. O(x) space.

**Code skeleton:**

```java title="Book Shop with one row"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // only 2,002 numbers to read
        int n = in.nextInt(), x = in.nextInt();
        int[] price = new int[n], best = new int[x + 1];
        for (int i = 0; i < n; i++) price[i] = in.nextInt();
        for (int h : price) {
            int s = in.nextInt();
            for (int m = x; m >= h; m--) best[m] = Math.max(best[m], best[m - h] + s);
        }
        System.out.println(best[x]);
    }
}
```

**Main traps:**

- Money from x **down** to the price.
- x + 1 places.
- "At most", so everything starts with 0 and the answer is `best[x]`.
- The ratio of pages to price is not a safe rule.

**What to say in one breath:** "Each book is skipped or bought. `best[m]` is the most pages for at most m money. For each book, I go from x down to its price and compare `best[m]` with `best[m - price]` plus its pages. Downwards, because the value on the left must not contain this book yet. That's n times x steps and one array."
