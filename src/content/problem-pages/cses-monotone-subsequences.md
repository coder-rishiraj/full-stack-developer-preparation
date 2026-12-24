---
problemId: cses-monotone-subsequences
title: Monotone Subsequences
source: cses
sourceUrl: https://cses.fi/problemset/task/2215
difficulty: medium
patterns: [construction, pigeonhole, backtracking, longest-increasing-subsequence]
relatedLessons: [a9-permutations, a9-pruning, a11-lis, a14-brute-force-first]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Write the numbers 1 to n in some order. Now pick some of them, and keep them in the order in which they stand. If the picked numbers only go up, or only go down, the choice is called **monotone**. The picked numbers don't have to be neighbours.

You get n and k. Find an order in which the longest monotone choice has exactly k numbers. If no order does that, print `IMPOSSIBLE`. One input contains t such questions.

**Example 1** (the CSES example)

```text
Input      Output
3          2 1 4 5 3
5 3        IMPOSSIBLE
5 2        1 2 3 4 5 6 7
7 7
```

In `2 1 4 5 3`, the numbers 2, 4, 5 go up. No four numbers go up, and no four go down. For n = 5 and k = 2, every order has three numbers that go up or three that go down. For k = n = 7, the whole row must go up (or down).

**Example 2** (an extra example)

```text
Input      Output
3          3 4 1 2
4 2        IMPOSSIBLE
3 1        4 5 6 1 2 3
6 3
```

Other orders are right too, for example `2 1 4 3` for the first question.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000.
- 1 ≤ k ≤ n ≤ 100.
- Any valid order is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The work is to find the order, and to know when there is none.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve n = 4, k = 2 with a pencil. Find all solutions if you can.
3. Try n = 5, k = 2 until you believe that it can't be done.
4. Solve n = 9, k = 3. How far can n grow for k = 3?
5. Write down a rule for "impossible", and try to give a reason for it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A row that goes up all the time has one long choice, and its falling choices have length 1. So long rising parts keep falling choices short. How would you put several short rising parts next to each other, so that they don't join into a long one?

> [!HINT] Hint 2: the kind of tool you need
> Cut the numbers into groups of neighbouring values, and let each group go up. If the groups themselves stand in falling order, a rising choice can't leave its group. How many numbers can a falling choice take from one group? For the impossible cases, give each number two labels: the length of the longest rising choice that ends there, and the same for falling. Can two numbers have the same pair of labels?

> [!HINT] Hint 3: almost the whole plan
> If n > k², print IMPOSSIBLE: there are only k² pairs of labels from 1 to k, and all pairs are different. Otherwise print the k largest numbers in rising order, then the next k largest numbers in rising order, and so on. The last group may be shorter.

**Check yourself before revealing the walkthrough**

- [ ] n = 1, k = 1 prints `1`
- [ ] n = 2, k = 1 is impossible
- [ ] n = 9, k = 3 has an answer, and n = 10, k = 3 has none
- [ ] n = k gives a sorted row
- [ ] I can say why the length is not smaller than k, and not only why it isn't larger

## 3. Interview script: understand the problem (≈4 min)

**Me:** A subsequence keeps the order but may skip numbers. So in `2 1 4 5 3`, the numbers 2, 4, 5 count, although the 1 stands between them?

**Interviewer:** Yes. They need not be neighbours.

**Me:** And k is the length of the longest one of both kinds together. If the longest rising one has 3 numbers and the longest falling one has 2, then k is 3?

**Interviewer:** Right, the larger of the two.

**Me:** It must be exactly k. So I have two duties: there is a monotone subsequence with k numbers, and there is none with k + 1.

**Interviewer:** Exactly. Many people forget one of them.

**Me:** Let me try n = 4 and k = 2 by hand.

```text
1 2 3 4     1, 2, 3, 4 go up: 4 numbers, too long
1 2 4 3     1, 2, 4 go up:    3 numbers, too long
2 1 4 3     2, 4 go up; 2, 1 go down; no three numbers: length 2
```

**Me:** So 4 numbers are possible with k = 2. With 5 numbers I always get a third one in the same direction. I suspect that a small k allows only a limited n. May I print any order that works?

**Interviewer:** Any. But if you print IMPOSSIBLE, I'll ask you why.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | 100! orders can't be tried. But for tiny n, trying them shows the pattern. |
| t ≤ 1000 | The output has up to 100,000 numbers. Each question should take about n steps. |
| 1 ≤ k ≤ n | k is never too large: for k = n there is the sorted row. Only a k that is too small makes trouble. |
| Any valid order is accepted | I can choose the order that is easiest to prove. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The numbers need not be neighbours | I must think about all choices, not about runs in the row. |
| Rising and falling both count | Making one kind short tends to make the other one long. That is the core of the problem. |
| Exactly k, not at most k | I also have to show that k numbers are reached. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A single number is a monotone subsequence with length 1 | Then n = 1, k = 1 has the answer `1`. |
| A space at the end of a line is fine | The CSES example answers have it too. I keep the printing loop short. |

### Edge cases I will keep in mind

- n = 1, k = 1.
- k = 1 with n > 1: two numbers always go up or down, so it's impossible.
- k = n: the sorted row.
- n = k²: the last possible case, for example 9 and 3.
- n = k² + 1: the first impossible case, for example 10 and 3.
- n that is no multiple of k, for example 10 and 4.

## 4. Think out loud: from first idea to best solution

> "I don't know the pattern yet. For small n, a program can try all orders. Then I speed it up by giving each number two labels, and these labels also tell me when it is impossible. The answers of the search show me the pattern, and with the pattern I need no search at all."

### Approach 1: Try all orders (too slow)

#### What I say out loud

> "I build the orders one after the other. For each complete order I compute the longest monotone subsequence. If it is k, I print the order. If no order fits, I print IMPOSSIBLE."

#### Intuition

This follows the statement word by word. To measure one order, I use the classic table: for each place, how long is the longest rising subsequence that ends here? A number can continue every smaller number to its left. The lesson [[a11-lis|Longest Increasing Subsequence]] explains it.

```text
order            2   1   4   5   3
rising, ends     1   1   2   3   2        5 continues 4, and 4 continues 2
falling, ends    1   2   1   1   2        3 continues 4 (or 5)
```

Notice the largest entry in both rows: 3. So this order is an answer for n = 5, k = 3.

#### Algorithm

1. Fill the places from left to right. At each place, try every number that isn't used yet, from small to large.
2. When all places are filled, compute both rows of the table. The largest entry is the length.
3. If it is k, print the order and stop. Otherwise go back and try the next number.
4. If everything was tried, print `IMPOSSIBLE`.

#### Why it is correct

The recursion creates every order exactly once, unless it stops earlier with an answer. For each one it computes the real length: the best subsequence that ends at place i consists of the number at i and the best one that ends at some fitting place before it. So an answer is found if there is one.

#### Dry run

n = 4, k = 2.

| Order | Longest monotone | Decision |
|---|---|---|
| 1 2 3 4 | 4 | not 2, go on |
| 1 2 4 3 | 3 | go on |
| 1 3 2 4 | 3 | go on |
| 1 3 4 2 | 3 | go on |
| 1 4 2 3 | 3 | go on |
| 1 4 3 2 | 3 | go on |
| 2 1 3 4 | 3 | go on |
| 2 1 4 3 | 2 | found: print it |

#### Java code

```java title="Approach 1: try all orders (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), k = in.nextInt();
            int[] p = new int[n];
            if (tryOrders(p, 0, new boolean[n + 1], k)) {
                for (int v : p) out.append(v).append(' ');
                out.append('\n');
            } else {
                out.append("IMPOSSIBLE\n");
            }
        }
        System.out.print(out);
    }

    /** The first i places are filled. Can the rest be filled so that the longest monotone subsequence is k? */
    static boolean tryOrders(int[] p, int i, boolean[] used, int k) {
        if (i == p.length) return longestMonotone(p) == k;
        for (int v = 1; v <= p.length; v++) {
            if (used[v]) continue;
            used[v] = true;
            p[i] = v;
            if (tryOrders(p, i + 1, used, k)) return true;
            used[v] = false;
        }
        return false;
    }

    static int longestMonotone(int[] p) {
        int best = 0;
        int[] up = new int[p.length], down = new int[p.length];     // longest ones that end at place i
        for (int i = 0; i < p.length; i++) {
            up[i] = down[i] = 1;
            for (int j = 0; j < i; j++) {
                if (p[j] < p[i]) up[i] = Math.max(up[i], up[j] + 1);
                else down[i] = Math.max(down[i], down[j] + 1);
            }
            best = Math.max(best, Math.max(up[i], down[i]));
        }
        return best;
    }
}
```

The input has at most 2001 numbers, so `Scanner` is fast enough here. The output is collected in one `StringBuilder`.

#### Time complexity

**O(n! · n²)** per question in the worst case: n! orders, and two loops over n places for each. An impossible question needs all of them. For n = 8, k = 2, the program measured 40,320 orders. For n = 12 there are 479 million orders, and each costs dozens of steps. With the rough guide of 10^8 simple steps per second, this is far too slow.

#### Space complexity

**O(n)**: the order, the marks and two rows of the table. The recursion is n calls deep.

#### The bridge to the next approach

> "The first orders for n = 4 all begin with 1 2 or 1 3 or 1 4, and I see early that some can't work: after 1 2 3, there is already a rising subsequence with 3 numbers. It never gets shorter. So I should measure while I fill, and stop at once."

### Approach 2: Give each number two labels and cut early (too slow)

#### What I say out loud

> "Each number gets a pair of labels when I place it: the length of the longest rising subsequence that ends here, and the length of the longest falling one. A label never changes later. If a label would be larger than k, I don't place the number. And I notice something: two numbers never have the same pair. So with labels up to k, there is room for at most k² numbers."

#### Intuition

Look at two numbers x and y, where x stands to the left of y.

```text
        x  ......  y

x < y:  y can continue the rising subsequence of x
        so   rising label of y  >  rising label of x

x > y:  y can continue the falling subsequence of x
        so   falling label of y  >  falling label of x
```

In both cases one of the two labels is different. So all pairs are different. For k = 2 there are only the pairs (1,1), (1,2), (2,1) and (2,2). A fifth number has no pair left. Counting places like this is called the **pigeonhole principle**, and the result is a theorem of Erdős and Szekeres.

The labels also cut the search. This is the beginning for n = 4, k = 2:

```mermaid title="Search for n = 4, k = 2: the part that begins with 1 2 and 1 3"
flowchart TD
    A["1: labels (1,1)"] --> B["1 2: labels (2,1)"]
    A --> C["1 3: labels (2,1)"]
    B --> D["1 2 3: rising 3, cut"]
    B --> E["1 2 4: rising 3, cut"]
    C --> F["1 3 2: labels (2,2)"]
    C --> G["1 3 4: rising 3, cut"]
    F --> H["1 3 2 4: rising 3, cut"]
```

Notice that `1 2` is given up after two tries, without looking at any complete order.

#### Algorithm

1. If n > k², print `IMPOSSIBLE`.
2. Fill the places from left to right as before. For each candidate, compute its two labels from the numbers to the left.
3. Skip the candidate if a label is larger than k.
4. Remember whether some label has reached k. A complete order counts only if one did.

#### Why it is correct

**The cut is safe:** the labels depend only on the numbers to the left. Whatever comes later, the subsequence with k + 1 numbers stays in the row.

**The length is exactly k:** no label is larger than k, so no monotone subsequence is longer than k. And `reached` says that one label is k.

**The early IMPOSSIBLE is right:** all pairs of labels are different, as shown above. If the longest monotone subsequence has k numbers, all labels are between 1 and k. There are k · k such pairs, so n ≤ k².

#### Dry run

n = 4, k = 2. The program tried 19 candidates. These are the last ones, after everything that begins with 1 has failed:

| Row so far | Candidate | Labels (rising, falling) | Decision |
|---|---|---|---|
| (empty) | 2 | (1, 1) | place it |
| 2 | 1 | (1, 2) | place it, label 2 is reached |
| 2 1 | 3 | (2, 1) | place it |
| 2 1 3 | 4 | (3, 1) | cut; no candidate is left, so take the 3 back |
| 2 1 | 4 | (2, 1) | place it |
| 2 1 4 | 3 | (2, 2) | place it |
| 2 1 4 3 | | | complete and 2 was reached: print it |

The finished row uses all four pairs of labels: (1,1), (1,2), (2,1), (2,2).

#### Java code

```java title="Approach 2: two labels and early cuts (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), k = in.nextInt();
            int[] p = new int[n];
            if (n <= k * k && place(p, 0, new int[n], new int[n], new boolean[n + 1], k, false)) {
                for (int v : p) out.append(v).append(' ');
                out.append('\n');
            } else {
                out.append("IMPOSSIBLE\n");
            }
        }
        System.out.print(out);
    }

    /** Fills place i and all later ones. No label may be larger than k; reached = some label is already k. */
    static boolean place(int[] p, int i, int[] up, int[] down, boolean[] used, int k, boolean reached) {
        if (i == p.length) return reached;
        for (int v = 1; v <= p.length; v++) {
            if (used[v]) continue;
            int u = 1, d = 1;                               // labels of v at this place
            for (int j = 0; j < i; j++) {
                if (p[j] < v) u = Math.max(u, up[j] + 1);
                else d = Math.max(d, down[j] + 1);
            }
            if (u > k || d > k) continue;                   // too long already: cut
            used[v] = true;
            p[i] = v;
            up[i] = u;
            down[i] = d;
            if (place(p, i + 1, up, down, used, k, reached || u == k || d == k)) return true;
            used[v] = false;
        }
        return false;
    }
}
```

#### Time complexity

Impossible questions are answered in **O(1)** now. For the others the worst case is still exponential, at most **O(n! · n²)**, and I know no better bound for this search. In counted runs, n = 9, k = 3 needed 33,863 tries, where Approach 1 measured 85,950 complete orders. But n = 16, k = 4 was not finished after 20 million calls. The hard cases are those where n is close to k².

#### Space complexity

**O(n)** for the order, the labels and the marks. The recursion is n calls deep, at most 100.

#### The bridge to the next approach

> "Let me look at what the search prints. For 4 and 2 it is 2 1 4 3. For 9 and 3 it is 3 2 1 6 5 4 9 8 7. These are blocks of k numbers. Inside a block the numbers fall, and the blocks rise. If this always works, I can print the blocks directly."

### Approach 3: Print blocks (recommended)

#### What I say out loud

> "If n is larger than k², it's impossible. Otherwise I cut the numbers into blocks of k neighbouring values. Each block goes up, and the block with the largest numbers comes first. A rising subsequence can't leave its block, so it has at most k numbers. A falling one takes at most one number from each block, and there are at most k blocks."

#### Intuition

I use the mirrored form of the pattern: rising blocks in falling order. Then k = n gives the sorted row without a special case. This is n = 9, k = 3:

```text
value
  9 |     *
  8 |   *                      block 7 8 9
  7 | *
  6 |           *
  5 |         *                block 4 5 6
  4 |       *
  3 |                 *
  2 |               *          block 1 2 3
  1 |             *
    +------------------
      1 2 3 4 5 6 7 8 9  place
```

Notice that inside a block the stars go up, and from one block to the next one everything drops. To go up you must stay in one block. To go down you must change the block with every step.

#### Algorithm

1. If n > k², print `IMPOSSIBLE`.
2. Let `left` be the largest number that isn't printed yet. It starts with n.
3. Print the numbers from `left - k + 1` to `left` in rising order. If fewer than k numbers are left, start with 1.
4. Lower `left` by k, and repeat while it is above 0.

#### Why it is correct

**Every number appears once:** each round prints the largest k numbers that are left, and the last round prints the rest.

**No rising subsequence is longer than k:** take a number and a later one from another block. The later block has only smaller values. So a rising subsequence stays inside one block, and a block has at most k numbers.

**No falling subsequence is longer than k:** inside a block, a later number is larger. So a falling subsequence takes at most one number from each block. There are ⌈n / k⌉ blocks, and n ≤ k² means that this is at most k.

**Length k is reached:** because k ≤ n, the first block is complete. Its k numbers rise.

**IMPOSSIBLE is right:** for n > k², the labels of Approach 2 show that every order has a monotone subsequence with more than k numbers.

So an answer exists exactly when n ≤ k².

**The 30-second version to say to the interviewer:**

> "Give each number the length of the longest rising and the longest falling subsequence that ends there. For two numbers, the later one has a larger rising or a larger falling label, so all pairs are different. With maximum k there are k² pairs, so n is at most k². For such n, I print blocks of k rising numbers, the highest block first. Rising subsequences stay in a block, falling ones take one number per block, and there are at most k blocks. The first block has exactly k numbers."

#### Dry run

n = 4, k = 2: 4 ≤ 4, so there is an answer.

| `left` | Block | Row after it |
|---|---|---|
| 4 | 3 to 4 | 3 4 |
| 2 | 1 to 2 | 3 4 1 2 |
| 0 | stop | |

And n = 5, k = 3, where the last block is shorter: 5 ≤ 9.

| `left` | Block | Row after it |
|---|---|---|
| 5 | 3 to 5 | 3 4 5 |
| 2 | 1 to 2 (it would start at 0, so it starts at 1) | 3 4 5 1 2 |
| −1 | stop | |

#### Java code

```java title="Approach 3: print blocks (recommended)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), k = in.nextInt();
            if (n > k * k) {
                out.append("IMPOSSIBLE\n");
                continue;
            }
            for (int left = n; left > 0; left -= k) {       // the numbers 1 to left are not used yet
                for (int v = Math.max(1, left - k + 1); v <= left; v++) out.append(v).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n)** per question, because each number is printed once, and O(1) for an impossible one. In total at most 1000 · 100 = 100,000 numbers. This is optimal for the possible cases, since the output itself has n numbers.

#### Space complexity

**O(1)** besides the text of the output, which has O(t · n) characters.

## 5. Comparison table

n and k are the two numbers of one question. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all orders | O(n! · n²) if impossible, earlier stop otherwise | O(n! · n²) | O(n) |
| 2. Labels and cuts | O(1) if impossible, exponential for n near k² | O(n! · n²) | O(n) |
| 3. Print blocks | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all orders | Follows the statement, needs no idea | Ends at about n = 9 | To discover the rule and to test the final program |
| 2. Labels and cuts | Proves the rule n ≤ k²; its output shows the pattern | Still exponential | As a step in thinking |
| 3. Print blocks | A few lines, linear, full proof | You must find the pattern | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, together with both halves of the proof. The code is so short that the interviewer will spend the time on "why".

**Is it optimal?** Yes. A possible question needs n printed numbers, and an impossible one is answered in constant time.

**When another one is better in practice:** never for the output. But a small brute force like Approach 1 is worth writing once. It confirms the rule n ≤ k² for all n up to 7 in a moment, and it's a good check for a pattern that you have only guessed.

**Where to stop:** when you can explain why n = k² + 1 fails. Printing blocks without that argument is half a solution.

## 7. Interview script: code it and test it

### What I say while coding

> "First the impossible case: n larger than k times k. Both are at most 100, so the product is at most 10,000 and fits into an int."

> "`left` is the largest number that I haven't printed. The outer loop goes down in steps of k."

> "The inner loop goes up from `left - k + 1`. In the last block this could be zero or negative, so I start at 1 at least."

> "One line per question, all in one StringBuilder."

### Testing out loud

**A normal case, 5 and 3:** the blocks are 3 to 5 and 1 to 2. It prints `3 4 5 1 2`. The numbers 3, 4, 5 rise. A falling choice takes one of 3, 4, 5 and one of 1, 2, so its length is 2. The longest is 3. Correct.

**n = 1, k = 1:** one block from 1 to 1. It prints `1`. Correct.

**k = 1 with n = 4:** 4 > 1, so `IMPOSSIBLE`. Any two numbers go up or down, so length 1 can't be. Correct.

**k = n = 7:** one block from 1 to 7. It prints `1 2 3 4 5 6 7`. Correct.

**n = k², 9 and 3:** three blocks, 7 to 9, 4 to 6, 1 to 3. It prints `7 8 9 4 5 6 1 2 3`. Falling: one number from each block, so 3. Correct.

**n = k² + 1, 10 and 3:** 10 > 9, so `IMPOSSIBLE`. Correct.

**No multiple, 10 and 4:** the blocks are 7 to 10, 3 to 6 and 1 to 2. It prints `7 8 9 10 3 4 5 6 1 2`. Rising 4, falling 3. Correct.

**Tests by program:** I compared the rule n ≤ k² with a search over all orders for each n up to 7. For Approach 3, I also measured the output for all 5,050 pairs with n ≤ 100. It passes the official test that is stored with this site, which has 990 questions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Not neighbours, both directions, exactly k |
| Small cases by hand | 8 min | 4 and 2 works, 5 and 2 doesn't |
| Pattern | 8 min | Blocks, why rising stays inside, why falling takes one each |
| Limit | 8 min | Two labels, k² pairs |
| Code | 4 min | Two loops |
| Test | 4 min | k = 1, k = n, n = k², a shorter last block |
| Challenges and follow-ups | 7 min | Two different lengths, measuring a given row |
| Reserve | 2 min | |

**Where the time should go:** into the argument for the limit. Most people find the blocks sooner than the reason for IMPOSSIBLE.

**If you get stuck:**

1. Draw the numbers as points: place to the right, value upwards. Rising blocks and falling steps are easy to see there.
2. Solve only "no rising choice longer than k" first. Then look at how long the falling ones get.
3. If you can't prove the limit, say what you believe and test it on n = 5, k = 2 by writing the labels under a row. You will see that you run out of pairs.

## 9. Interviewer challenges

### About the proof

#### Why is n ≤ k² necessary? Couldn't a very clever order do better?

**What they are testing:** whether you can prove that something is impossible, for all orders at once.

**How to reason:** don't talk about special orders. Attach something to every number that must be different for all of them, and count how many different things there are.

**What I say:** "Each number gets the length of the longest rising and the longest falling subsequence that ends there. Take two numbers. If the later one is larger, it continues the rising subsequence of the earlier one, so its rising label is larger. If it's smaller, its falling label is larger. So no two pairs are the same. With all labels at most k, there are k² pairs."

**Nuance:** the argument needs different numbers. With equal numbers, neither label has to grow, and `5 5 5 5 5` has strictly monotone subsequences of length 1 only.

#### You showed that the length is at most k. Why is it exactly k?

**What they are testing:** whether you check both directions of "exactly".

**How to reason:** look for one subsequence with k numbers that is always there.

**What I say:** "The first block. The statement gives k ≤ n, so the first block is complete, and its k numbers rise."

**Nuance:** this is the reason to use blocks of size k and not blocks of about equal size. For n = 7, k = 7, blocks of 3 would give `5 6 7 2 3 4 1`. There the longest has only 3 numbers.

### About testing

#### How would you check my answer if I gave you an order with 10^5 numbers?

**What they are testing:** whether you know the fast way to measure a monotone subsequence.

**How to reason:** the table with two loops takes n² steps. The known improvement keeps, for each length, the smallest last number.

**What I say:** "I compute the longest rising subsequence in O(n log n): for each length, I store the smallest number that such a subsequence can end with, and I find the place of the next number by binary search. For falling ones, I do the same with the row reversed. The larger of the two must be k."

**Nuance:** [[cses-increasing-subsequence|Increasing Subsequence]] explains this method. For n ≤ 100, two loops are enough.

## 10. Follow-up questions the interviewer might ask

**"The longest rising subsequence must have exactly a numbers, and the longest falling one exactly b."**
The pairs of labels give n ≤ a · b. The two subsequences share at most one number, so n ≥ a + b − 1. Between these limits, use b blocks: the first one has a numbers, and each other one has between 1 and a. I compared this rule with all orders for n ≤ 7. O(n) time, O(1) extra space.

**"Only the rising ones matter. The falling ones may be as long as they like."**
Then every k from 1 to n works: print one block with k numbers, and all smaller numbers after it in falling order. For n = 5, k = 3 that's `3 4 5 2 1`. O(n) time, O(1) extra space.

**"Print the alphabetically smallest order."**
The search of Approach 2 finds this order for small n, because it tries small numbers first. I don't have a proven direct rule for all n and k. The search takes exponential time and O(n) space.

**"How many orders are there for given n and k?"**
For small n, count with Approach 1: O(n! · n²) time, O(n) space. There is a known theory behind it (Young tableaux, the Robinson–Schensted correspondence), which gives the number of orders for each pair of lengths. In an interview, naming it is enough.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Proving only "at most k".** A sorted row cut into tiny blocks also has short subsequences. You must show that k is reached.
- **Thinking of neighbours only.** In `3 1 4 2 5`, no three neighbours rise, but 3, 4, 5 do.
- **Trusting a rule that was only seen in small cases.** "k is too small if k = 1 or n is large" is a feeling. The labels turn it into n ≤ k².

### Implementation mistakes

> [!MISTAKE] Printing the blocks in rising order
> With rising blocks that also stand in rising order, the row is sorted, and the length is n. For 5 and 3, the program prints `1 2 3 4 5` (verified). One of the two directions must be turned around.

- **Forgetting the test for IMPOSSIBLE.** For 5 and 2, the loops print `4 5 2 3 1` (verified). There are three blocks, so 4, 2, 1 is a falling subsequence with 3 numbers.
- **Starting the last block below 1.** Without `Math.max(1, …)`, the program prints `3 4 5 0 1 2` for 5 and 3 (verified).
- **Choosing blocks of about √n numbers.** For 7 and 7, the program prints `5 6 7 2 3 4 1` (verified), and its longest monotone subsequence has 3 numbers instead of 7.

## 12. Pattern recognition

**The pattern:** a construction with a matching limit. Search small cases, read off a pattern, prove that it works, and prove by counting that nothing better exists.

**Signals in the problem statement:**

- "You can print any valid solution", together with "print IMPOSSIBLE".
- Limits that are too large for a search, but no other data to work with: the input is only n and k.
- Two goals that pull in opposite directions, here short rising and short falling subsequences.

**Related problems in this list:**

- [[cses-inverse-inversions|Inverse Inversions]]: build a permutation with a given number of inversions, also from sorted and reversed parts.
- [[cses-beautiful-permutation-ii|Beautiful Permutation II]]: search small cases first, then find the pattern.
- [[cses-increasing-subsequence|Increasing Subsequence]]: the opposite task, measure the longest rising subsequence of a given row.
- [[cses-third-permutation|Third Permutation]]: another permutation with conditions, where a small repair is enough.

**Takeaway:** when rising and falling both have to be short, use blocks: one direction inside, the other one between them. Two labels per number prove that k² is the limit.

## 13. 60-second revision card

**Key insight:** an answer exists exactly when n ≤ k². Blocks of k rising numbers, the highest block first, are such an answer.

**Invariant:** after each block, the printed numbers are the largest ones, every rising subsequence lies in one block, and every falling one has at most one number per block.

**Complexity:** O(n) per question, O(1) extra space.

**Code skeleton:**

```java title="Monotone Subsequences with blocks"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int t = in.nextInt();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = in.nextInt(), k = in.nextInt();
            if (n > k * k) {
                out.append("IMPOSSIBLE\n");
                continue;
            }
            for (int left = n; left > 0; left -= k) {       // the numbers 1 to left are not used yet
                for (int v = Math.max(1, left - k + 1); v <= left; v++) out.append(v).append(' ');
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Test n > k² first.
- One direction inside the blocks, the other direction between them.
- The last block can be shorter: start at 1 at least.
- Blocks need exactly k numbers, so that k is reached.

**What to say in one breath:** "Every number has a pair of labels, the longest rising and the longest falling subsequence that end there, and all pairs are different. So n can be at most k squared. In that case I print the numbers in blocks of k, each block rising, the largest block first. Rising subsequences stay inside a block, falling ones take one number per block, and the first block has exactly k."
