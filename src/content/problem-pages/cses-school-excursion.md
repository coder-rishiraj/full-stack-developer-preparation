---
problemId: cses-school-excursion
title: School Excursion
source: cses
sourceUrl: https://cses.fi/problemset/task/1706
difficulty: hard
patterns: [additional, union-find, subset-sum, dynamic-programming]
relatedLessons: [a8-union-find, a11-knapsack, a13-bitmasking, a8-connected-components]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

n children visit a city. Each child goes either to the zoo or to the amusement park. There are m wishes. The wish `a b` says: the children a and b want to go to the same place. Every wish must be respected.

For each number i from 1 to n, decide whether it is possible that exactly i children go to the zoo. Print one line with n characters. The character at position i is `1` if i is possible, and `0` if not. The first character belongs to i = 1.

**Example 1** (the CSES example)

- Input: `5 3`, then the wishes `1 2`, `2 3`, `1 5`.
- Output: `10011`
- Why: 1, 2, 3 and 5 must stay together, and 4 is free. So the zoo can get only child 4 (1 child), or the four others (4 children), or all (5 children). It can also get nobody, but the output has no place for 0.

**Example 2** (an extra example)

- Input: `10 6`, then `1 5`, `5 8`, `2 3`, `3 9`, `4 7`, `10 7`.
- Output: `1011011011`
- Why: there are three groups of 3 children, and child 6 is alone. The possible numbers are 1, 3, 4, 6, 7, 9 and 10. The numbers 2, 5 and 8 cannot be reached.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 0 ≤ m ≤ 10^5.
- 1 ≤ a, b ≤ n.
- Time limit: 1 second (memory limit 512 MB).

The statement does not promise that a and b are different, or that every wish is given only once.

## 2. Practice first: try it before reading on

This problem has two halves. The first half is a standard step. The second half looks standard too, until you put the largest numbers into it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 and write down what really matters about each group of children.
3. Write a correct solution for small n. Then count its steps for 100,000 children without any wish.
4. Look at the numbers that your slow solution works with. How many different ones can there be?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Children who are tied together by wishes, also over other children, act like one child. What is the only thing you must know about such a group?

> [!HINT] Hint 2: the kind of tool you need
> Merge the children into groups and take the sizes of the groups. Then ask which sums can be made from these sizes. A table with one yes or no per sum answers this, one group at a time. How long does it take if there are 100,000 groups of size 1?

> [!HINT] Hint 3: almost the whole plan
> The sizes add up to n. So there are fewer than 450 different sizes. Many groups of the same size s can be bundled: if there are more than two of them, replace two groups of size s by one group of size 2s, again and again. No sum gets lost. At most 631 numbers are left, and the table handles each of them in at most n steps.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the right line for both examples
- [ ] The first character stands for 1 child, not for 0
- [ ] Children that appear in no wish count as groups too
- [ ] I can say how many steps it needs for n = 100,000 and m = 0
- [ ] I can explain why bundling groups loses no possible number

## 3. Interview script: understand the problem (≈4 min)

**Me:** Let me check that I understand a wish. If 1 wants to be with 2, and 2 wants to be with 3, then 1 and 3 are together as well, although they never said so?

**Interviewer:** Yes. All wishes hold at the same time.

**Me:** So in the first example, 1, 2, 3 and 5 are one block. Child 4 has no wish. It can go anywhere. The zoo gets 0, 1, 4 or 5 children. The output `10011` has five characters, so 0 is not printed, and the first character means 1?

**Interviewer:** Right. The string starts at 1.

**Me:** May the zoo stay empty, or get everybody? The last character is 1 here, so "everybody" is allowed.

**Interviewer:** Both are allowed. No place needs a minimum.

**Me:** Then the last character is always 1. That's a nice check. And if i is possible, n − i is possible too, because I can swap the two places. Can a wish name the same child twice, like `2 2`?

**Interviewer:** The constraints don't exclude it. What would it mean?

**Me:** It's always fulfilled, so I can ignore it. Let me do the second example by hand.

```text
wishes 1-5, 5-8    wishes 2-3, 3-9    wishes 4-7, 10-7    no wish
   {1, 5, 8}          {2, 3, 9}          {4, 7, 10}         {6}
    3 children         3 children         3 children       1 child

zoo gets:  0 or 1 child from {6},  plus 0, 3, 6 or 9 from the others
           0+0  1+0  0+3  1+3  0+6  1+6  0+9  1+9
            0    1    3    4    6    7    9    10
```

**Me:** So who is in a group doesn't matter. Only the sizes 3, 3, 3 and 1 matter. The question is which sums I can make from them.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | There can be 10^5 groups. Anything like "groups times n" is 10^10. |
| 0 ≤ m ≤ 10^5 | m = 0 is legal. Then every child is a group of its own. |
| 1 ≤ a, b ≤ n | a = b is not excluded. |
| The output is a string of length n, counted from 1 | The sum 0 exists in my table, but I don't print it. |
| Time limit 1 s | Up to 200,000 numbers come in, so I read with `BufferedReader` and print one `StringBuilder`. `Scanner` and one print call per character are slow. |

One more fact follows from these: every child is in exactly one group, so **the sizes of all groups add up to n**. This turns out to be the key.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Wishes work over several children | I need whole groups, not pairs. |
| The zoo may stay empty or get everybody | All choices of groups are allowed, the empty one too. |
| The first character stands for 1 child | The loop for the output starts at 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A wish `a a` is always fulfilled | It changes nothing. |
| A wish may be repeated, also as `b a` | Merging two children of the same group must do nothing. |

### Edge cases I will keep in mind

- One child: `1 0`.
- No wishes at all: `4 0`.
- Two single children: `2 0`.
- All children in one group: `4 3` / `1 2` / `2 3` / `3 4`.
- A child with itself, and the same wish twice: `3 3` / `2 2` / `1 3` / `3 1`.
- Only even groups: `6 3` / `1 2` / `3 4` / `5 6`.
- Exactly two groups of the same size: `4 2` / `1 2` / `3 4`.

## 4. Think out loud: from first idea to best solution

> "First I turn children into groups. That's a standard step and costs next to nothing. Then I have a list of sizes and ask for all sums. Trying every choice doubles with every group. But there are only n + 1 different sums, so a table of sums is much smaller than a list of choices. That's a knapsack. It costs n steps per group, and with 100,000 single children that is again too much. So I ask: do I need 100,000 rounds for 100,000 equal numbers?"

**The first half, once for all approaches.** Two children are in the same group if a chain of wishes connects them. In a graph, such groups are called **[[a8-connected-components|connected components]]**. I find them with **union-find**: every child points to a parent, and the child at the top of its group, the **root**, points to itself. `find(x)` walks up to the root. `union(a, b)` hangs the root of the smaller group below the root of the larger one and adds the sizes. [[cses-road-construction|Road Construction]] builds this step by step, and the lesson [[a8-union-find|Union-Find]] has the proofs. All programs below use the same method `readGroups`. It returns `count`, where `count[s]` is the number of groups with s children. For Example 2, `count[1]` = 1 and `count[3]` = 3.

### Approach 1: Try every choice of groups (too slow)

#### What I say out loud

> "Each group goes to the zoo or to the park. I decide group by group and carry the number of zoo children with me. When all groups are decided, I mark the number I arrived at. With g groups there are 2 to the power g choices, so this is only for small inputs."

#### Intuition

This is the definition turned into code. For each group there are two options, so the choices form a tree. Every way from the top to the bottom is one choice for all groups.

```mermaid title="Example 1: the groups have the sizes 1 and 4"
flowchart TD
    A["group of 1, sum 0"] -->|park| B["group of 4, sum 0"]
    A -->|zoo| C["group of 4, sum 1"]
    B -->|park| D["mark 0"]
    B -->|zoo| E["mark 4"]
    C -->|park| F["mark 1"]
    C -->|zoo| G["mark 5"]
```

Notice that a box contains only two things: which group is next, and the sum so far. It does not say who is in the zoo, because the rest of the tree does not depend on it.

#### Algorithm

1. Find the groups and write their sizes into a list.
2. `choose(i, sum)`: if all groups are decided, mark `sum` as possible.
3. Otherwise call it for group i + 1 twice: once with the same sum, once with the size of group i added.
4. Start with `choose(0, 0)`. Print the marks for 1 to n.

#### Why it is correct

- **Only possible numbers are marked:** each way down the tree sends whole groups, so no wish is broken. `sum` is the number of children in the zoo.
- **No possible number is missed:** in every allowed split, each group is completely in one place. So the split is one of the choices in the tree.

#### Dry run

Example 2. The sizes in the list are `[1, 3, 3, 3]`. The last group is decided first when the calls return, so the marks come in this order:

| Group of 1 | Second group | The last two groups: neither, one, one, both | Marked sums |
|---|---|---|---|
| park | park | 0, 3, 3, 6 | 0, 3, 6 |
| park | zoo | 3, 6, 6, 9 | 3, 6, 9 |
| zoo | park | 1, 4, 4, 7 | 1, 4, 7 |
| zoo | zoo | 4, 7, 7, 10 | 4, 7, 10 |

There are 16 choices and 31 calls. They mark only 8 different sums: 0, 1, 3, 4, 6, 7, 9, 10. The program prints `1011011011`.

#### Java code

```java title="Approach 1: try every choice of groups (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;
    static int[] groups;                               // the sizes of the groups, one entry per group
    static boolean[] possible;                         // possible[s]: some choice sends s children

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] count = readGroups(n, m);
        groups = new int[n];
        int g = 0;
        for (int s = 1; s <= n; s++) {
            for (int copy = 0; copy < count[s]; copy++) groups[g++] = s;
        }

        possible = new boolean[n + 1];
        choose(0, g, 0);
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) out.append(possible[s] ? '1' : '0');
        System.out.println(out);
    }

    /** Groups before i are decided and send sum children to the zoo. Tries both options for group i. */
    static void choose(int i, int g, int sum) {
        if (i == g) {
            possible[sum] = true;
            return;
        }
        choose(i + 1, g, sum);                         // group i goes to the amusement park
        choose(i + 1, g, sum + groups[i]);             // group i goes to the zoo
    }

    /** Reads the wishes and returns count, where count[s] is the number of groups with s children. */
    static int[] readGroups(int n, int m) throws IOException {
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            parent[child] = child;                     // every child is its own group
            size[child] = 1;
        }
        for (int i = 0; i < m; i++) union(nextInt(), nextInt());
        int[] count = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            if (parent[child] == child) count[size[child]]++;      // one entry per group
        }
        return count;
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;                          // one group already, or a == b
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n + m + 2^g)** for g groups, up to the small factor of union-find. The tree of calls has 2^(g+1) − 1 nodes: 7 for two groups and 31 for four. With 30 groups that is already 2 · 10^9 calls. With m = 0 there are g = n groups.

#### Space complexity

**O(n)** for the arrays, plus the call stack. The calls are nested g + 1 deep. For the inputs that this program can finish, that is no problem.

#### The bridge to the next approach

> "Look at the four choices that all end in 4, 7 or 3. Different choices reach the same sum, and from there on they behave in the same way. The next groups don't care how I got to 4.
>
> So instead of all choices I keep only the set of reachable sums. There are never more than n + 1 of them. That's the thing that stays small while the number of choices doubles.
>
> And how does the set change with one more group of size s? Every old sum stays, and every old sum plus s is new."

### Approach 2: A table of possible sums (too slow)

#### What I say out loud

> "I keep an array: is this sum possible with the groups I've seen? At the start only 0 is possible. For each group of size s I go through the sums from large to small, and mark a sum if the sum minus s was possible. That's the 0/1 knapsack without values. It takes about n steps per group."

#### Intuition

This is called **subset sum**, and it belongs to the **[[a11-knapsack|knapsack]]** family. The table after some groups contains everything that later groups need to know.

```text
Example 2: which sums are possible (#)

sum             0  1  2  3  4  5  6  7  8  9 10
start           #  .  .  .  .  .  .  .  .  .  .
group of 1      #  #  .  .  .  .  .  .  .  .  .
group of 3      #  #  .  #  #  .  .  .  .  .  .
group of 3      #  #  .  #  #  .  #  #  .  .  .
group of 3      #  #  .  #  #  .  #  #  .  #  #
```

Notice that each row is the row above, plus a copy of the row above that is moved to the right by the size of the group.

Why from large to small? With one array, old and new values share the same places. The value at `sum - s` must still be the old one when I read it. If I go downwards, the smaller places have not been changed in this round.

#### Algorithm

1. Find the groups. `possible[0] = true`, everything else is false. `total = 0`.
2. For each group of size s: add s to `total`. For `sum` from `total` down to s: if `possible[sum - s]`, set `possible[sum] = true`.
3. Print the marks for 1 to n.

A sum above `total` cannot be possible yet, so the loop starts there.

#### Why it is correct

**Invariant:** after some groups, `possible[x]` is true exactly if some of these groups have x children together.

It holds at the start: no groups, only the sum 0. For the next group there are two options. Without it, the sum must have been possible before. With it, `sum - s` must have been possible with the groups before. The loop checks exactly these two options, and it goes downwards, so no group is used twice.

#### Dry run

Example 2.

| Group | total | Sums checked | New sums, and why | Possible afterwards |
|---|---|---|---|---|
| start | 0 | | nobody goes to the zoo | 0 |
| 1 | 1 | 1 | 1 = 0 + 1 | 0 1 |
| 3 | 4 | 4 down to 3 | 4 = 1 + 3, 3 = 0 + 3 | 0 1 3 4 |
| 3 | 7 | 7 down to 3 | 7 = 4 + 3, 6 = 3 + 3 | 0 1 3 4 6 7 |
| 3 | 10 | 10 down to 3 | 10 = 7 + 3, 9 = 6 + 3 | 0 1 3 4 6 7 9 10 |

It prints `1011011011`.

#### Java code

```java title="Approach 2: a table of possible sums (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] count = readGroups(n, m);

        boolean[] possible = new boolean[n + 1];
        possible[0] = true;                            // no group goes to the zoo
        int total = 0;                                 // children in the groups handled so far
        for (int s = 1; s <= n; s++) {
            for (int copy = 0; copy < count[s]; copy++) {
                total += s;
                addGroup(possible, total, s);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) out.append(possible[s] ? '1' : '0');
        System.out.println(out);
    }

    /** One more group of s children. Goes downwards, so that the group is used at most once. */
    static void addGroup(boolean[] possible, int total, int s) {
        for (int sum = total; sum >= s; sum--) {
            if (possible[sum - s]) possible[sum] = true;
        }
    }

    /** Reads the wishes and returns count, where count[s] is the number of groups with s children. */
    static int[] readGroups(int n, int m) throws IOException {
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            parent[child] = child;                     // every child is its own group
            size[child] = 1;
        }
        for (int i = 0; i < m; i++) union(nextInt(), nextInt());
        int[] count = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            if (parent[child] == child) count[size[child]]++;      // one entry per group
        }
        return count;
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;                          // one group already, or a == b
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(g · n)** for g groups. One group costs at most `total` steps.

The worst case is m = 0. Then there are n groups of size 1, and group number i costs i steps. Together that is n · (n + 1) / 2. I counted 500,500 steps for n = 1,000 and 2,001,000 for n = 2,000, which fits. For n = 100,000 the formula gives 5 · 10^9. The rough guide is 10^8 simple steps per second, so this is about 50 times too much.

#### Space complexity

**O(n)**: one table with n + 1 entries and the arrays of union-find.

#### The bridge to the next approach

> "The worst case is strange. A hundred thousand groups of size 1: I know the answer without any table, every number is possible. My program needs five billion steps, because it treats equal groups one by one.
>
> So how many *different* sizes can there be? The sizes add up to n. If there are k different ones, they add up to at least 1 + 2 + … + k, which is k(k + 1)/2. For n = 100,000, k is at most 446. So there are many groups or many different sizes, but never both.
>
> That means: if I can handle all groups of one size together, I have only a few hundred rounds. With equal groups the only question is how many of them I take. To say a number up to c, I don't need c separate things. I can use bundles, like coins of different values."

### Approach 3: Bundle equal groups in pairs (recommended)

#### What I say out loud

> "I look at the sizes from small to large. If there are more than two groups of size s, I leave one or two and glue the others together in pairs. A pair is a new group of size 2s. This loses no sum, and it adds none. At the end every size occurs at most twice. As the sizes still add up to n, there are at most 631 of them for n = 100,000. Then I run the same table."

#### Intuition

Take five groups of size 3. The zoo can get 0, 1, 2, 3, 4 or 5 of them. Now leave one alone and glue the others into two pairs:

```text
five groups      [3] [3] [3] [3] [3]        take 0 1 2 3 4 5 of them

one + two pairs  [3]  [3 3]  [3 3]          take 0 or 1 of the single one
                                            and  0, 1 or 2 pairs

   0 = nothing         2 = one pair         4 = two pairs
   1 = single          3 = single + pair    5 = single + two pairs
```

All six numbers are still possible. The single one decides between even and odd, and the pairs do the rest.

With six groups, one single and a rest of five does not work, because five cannot be split into pairs. So I leave **two**. The rule is: leave 1 if the number is odd, and 2 if it is even. In both cases an even number is left for the pairs.

A pair of size 3 groups is a group of size 6. It joins the groups that already have size 6, and later it may be glued again. It is like carrying in an addition, from s to 2s:

```text
100 groups of size 1

size         1     2     4     8    16    32
start      100
           2 -->  49
                  1 --> 24
                        2 --> 11
                              1 -->  5
                                     1 -->  2

left         2     1     2     1     1     2        9 items instead of 100
             2  +  2  +  8  +  8  + 16  + 64  = 100
```

Notice the last line. Gluing never changes the total number of children.

After this, every size occurs at most twice. How many items can there be? Many items need small sizes. The cheapest list is 1, 1, 2, 2, …, k, k. It has 2k items and adds up to k(k + 1), and this must not be more than n. For n = 100,000, k is at most 315. So there are at most 2 · 315 + 1 = 631 items.

#### Algorithm

1. Find the groups and `count[s]`.
2. For s from 1 to n: if `count[s] > 2`, let `pairs = (count[s] - 1) / 2`. Subtract `2 * pairs` from `count[s]` and add `pairs` to `count[2 * s]`.
3. Run the table of Approach 2 over the items that are left.
4. Print the marks for 1 to n.

#### Why it is correct

**One step of gluing keeps the set of sums.** Let c groups have size s, with c ≥ 3, and let p be the number of pairs.

- **Nothing new:** taking a pair means taking two groups of size s. That was allowed before.
- **Nothing lost, c odd:** c = 1 + 2p. Any number of groups from 0 to c is even or odd. Even: take only pairs. Odd: take the single one and pairs. The largest odd number, 1 + 2p, needs all p pairs, and they exist.
- **Nothing lost, c even:** c = 2 + 2p. Numbers up to 1 + 2p work as before. The number 2 + 2p is both single ones and all pairs.

The other groups are not touched. So the sums of the whole list stay the same, step after step. Sizes are visited in rising order, and gluing at s only changes `count[2 * s]`, which is visited later. So at the end no size occurs more than twice.

**No index leaves the array:** if there are at least 3 groups of size s, then 3s ≤ n, so 2s < n.

After that, the invariant of Approach 2 does the rest.

**The 30-second version to say to the interviewer:**

> "Children connected by wishes form a group, and only the size counts. So I ask which sums the sizes can make. If a size s occurs more than twice, I glue two of them into one of size 2s, until one or two are left. One single and some pairs can still make every number of groups, so no sum is lost. Now each size occurs at most twice, and all sizes add up to n. So there are only about two times root n of them, at most 631. Each costs at most n steps in the table. That's O(n root n)."

#### Dry run

Example 2. First the gluing. Only size 3 occurs more than twice.

| s | `count[s]` | pairs | Afterwards |
|---|---|---|---|
| 1 | 1 | none, at most 2 | `count[1]` = 1 |
| 2 | 0 | none | |
| 3 | 3 | (3 − 1) / 2 = 1 | `count[3]` = 1, `count[6]` = 0 + 1 = 1 |
| 4, 5 | 0 | none | |
| 6 | 1 | none | `count[6]` = 1 |
| 7 to 10 | 0 | none | |

Now the table, with the items 1, 3, 6.

| Item | total | New sums | Possible afterwards |
|---|---|---|---|
| start | 0 | 0 | 0 |
| 1 | 1 | 1 | 0 1 |
| 3 | 4 | 3, 4 | 0 1 3 4 |
| 6 | 10 | 6, 7, 9, 10 | 0 1 3 4 6 7 9 10 |

Three rounds instead of four, with the same final row. It prints `1011011011`.

#### Java code

```java title="Approach 3: bundle equal groups in pairs (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] count = readGroups(n, m);
        carryPairs(count, n);

        boolean[] possible = new boolean[n + 1];
        possible[0] = true;                            // no group goes to the zoo
        int total = 0;                                 // children in the items handled so far
        for (int s = 1; s <= n; s++) {
            for (int copy = 0; copy < count[s]; copy++) {          // at most 2 copies now
                total += s;
                for (int sum = total; sum >= s; sum--) {
                    if (possible[sum - s]) possible[sum] = true;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) out.append(possible[s] ? '1' : '0');
        System.out.println(out);
    }

    /** Leaves 1 or 2 groups of every size that occurs. The others move up in pairs. */
    static void carryPairs(int[] count, int n) {
        for (int s = 1; s <= n; s++) {
            if (count[s] > 2) {
                int pairs = (count[s] - 1) / 2;
                count[s] -= 2 * pairs;
                count[2 * s] += pairs;                 // 3 groups of size s exist, so 2 * s < n
            }
        }
    }

    /** Reads the wishes and returns count, where count[s] is the number of groups with s children. */
    static int[] readGroups(int n, int m) throws IOException {
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            parent[child] = child;                     // every child is its own group
            size[child] = 1;
        }
        for (int i = 0; i < m; i++) union(nextInt(), nextInt());
        int[] count = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            if (parent[child] == child) count[size[child]]++;      // one entry per group
        }
        return count;
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;                          // one group already, or a == b
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m · α(n) + n · √n).** α is the inverse Ackermann function of union-find, at most 4 in practice. Gluing is one loop over n sizes. At most 631 items are left for n = 100,000, in general about 2 · √n, and each one costs at most n steps.

631 · 100,000 = 6.3 · 10^7 is an upper bound. The loop starts at `total`, and this is small at the beginning. For the sizes 1, 1, 2, 2, …, 315, 315, 460, which give 631 items, I counted 20,986,981 steps. For 100,000 single children, only 22 items are left, and the table needs 146,581 steps instead of 5 · 10^9.

#### Space complexity

**O(n)**: `count`, the table, and two arrays for union-find.

#### The bridge to the next approach

> "This fits into the limit. What is still wasteful? The inner loop does the same thing for every sum: look s places to the left, and copy a yes. In the picture, a round is the whole row, moved by s and laid over itself. A yes or no needs only one bit. If I store 64 sums in one `long`, I can move and lay over 64 sums at once."

### Approach 4: Move 64 sums at once

#### What I say out loud

> "I store the table as bits: bit number x says whether the sum x is possible. Adding a group of size s means: shift all bits by s and combine them with the old ones by OR. With 64 bits per `long`, a table of 100,001 sums is 1,563 longs. So a round costs 1,563 steps instead of up to 100,000."

#### Intuition

Storing yes-or-no answers as the bits of a number is explained in [[a13-bitmasking|Bitmasking]]. An array of such numbers is called a **bitset**. [[cses-reachable-nodes|Reachable Nodes]] uses the same trick for sets of nodes.

```text
Example 2, item by item. Bit 0 is on the right.

sum                     10 9 8 7 6 5 4 3 2 1 0
start                    . . . . . . . . . . 1
item 1: moved by 1       . . . . . . . . . 1 .
        together         . . . . . . . . . 1 1
item 3: moved by 3       . . . . . . 1 1 . . .
        together         . . . . . . 1 1 . 1 1
item 6: moved by 6       1 1 . 1 1 . . . . . .
        together         1 1 . 1 1 . 1 1 . 1 1
```

A `long` ends after 64 bits. So a shift by s has two parts: whole words, `s / 64`, and the rest, `s % 64`. The new word w gets its bits from two old words: from word `w - s / 64`, moved to the left, and the bits that fall out of the word below it.

The rounds must go from the highest word to the lowest, for the same reason as before: a word that I read must still be old.

#### Algorithm

1. Find the groups and glue them as in Approach 3.
2. Start with bit 0 set.
3. For each item s: for each word from the top, compute the moved word from the one or two old words, and combine it with OR.
4. Print bit 1 to bit n.

#### Why it is correct

Bit x of the moved table is 1 exactly if bit x − s was 1 before. So after the OR, bit x is 1 if x or x − s was possible. This is the same rule as in Approach 2. The last word may have places for sums above n. These bits stay 0, because all items together have n children.

#### Dry run

Example 2 needs only one word. The values in binary, without leading zeros:

| Item | Moved by s | After the OR |
|---|---|---|
| start | | `1` |
| 1 | `10` | `11` |
| 3 | `11000` | `11011` |
| 6 | `11011000000` | `11011011011` |

Bit 1 to bit 10, read from right to left without bit 0: `1011011011`. This is the output.

#### Java code

```java title="Approach 4: move 64 sums at once"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static int[] parent;
    static int[] size;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] count = readGroups(n, m);
        carryPairs(count, n);

        long[] possible = new long[n / 64 + 1];        // bit s % 64 of word s / 64 stands for the sum s
        possible[0] = 1;                               // the sum 0
        for (int s = 1; s <= n; s++) {
            for (int copy = 0; copy < count[s]; copy++) orShifted(possible, s);
        }
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) out.append((possible[s / 64] >> (s % 64) & 1) == 1 ? '1' : '0');
        System.out.println(out);
    }

    /** bits = bits | (bits << s), for 64 sums at once. Starts at the top, so it reads only old words. */
    static void orShifted(long[] bits, int s) {
        int words = s / 64, rest = s % 64;
        for (int w = bits.length - 1; w >= words; w--) {
            long moved = bits[w - words] << rest;
            if (rest > 0 && w > words) moved |= bits[w - words - 1] >>> (64 - rest);
            bits[w] |= moved;
        }
    }

    /** Leaves 1 or 2 groups of every size that occurs. The others move up in pairs. */
    static void carryPairs(int[] count, int n) {
        for (int s = 1; s <= n; s++) {
            if (count[s] > 2) {
                int pairs = (count[s] - 1) / 2;
                count[s] -= 2 * pairs;
                count[2 * s] += pairs;                 // 3 groups of size s exist, so 2 * s < n
            }
        }
    }

    /** Reads the wishes and returns count, where count[s] is the number of groups with s children. */
    static int[] readGroups(int n, int m) throws IOException {
        parent = new int[n + 1];
        size = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            parent[child] = child;                     // every child is its own group
            size[child] = 1;
        }
        for (int i = 0; i < m; i++) union(nextInt(), nextInt());
        int[] count = new int[n + 1];
        for (int child = 1; child <= n; child++) {
            if (parent[child] == child) count[size[child]]++;      // one entry per group
        }
        return count;
    }

    /** The representative of the group of x. Shortens the path on the way. */
    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;                          // one group already, or a == b
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;                               // the smaller group goes below the larger one
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m · α(n) + n · √n / 64).** Dividing by 64 does not change the growth, but it changes the time. For the list with 631 items I counted 984,998 word steps. Approach 3 needed 20,986,981 steps for the same input.

#### Space complexity

**O(n)**: the table itself has only n / 64 + 1 words, about 12.5 KB. The arrays for the groups are larger.

## 5. Comparison table

n = children, m = wishes, g = groups. α is the inverse Ackermann function. Nothing here depends on chance. The part O(m · α(n)) for the groups is the same everywhere and is left out.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every choice of groups | O(2^g + n) | O(2^g + n) | O(n), calls nested g + 1 deep |
| 2. Table of possible sums | O(g · n) | O(n²), 5 · 10^9 steps | O(n) |
| 3. Bundle equal groups | O(n · √n) | O(n · √n), about 2.1 · 10^7 counted | O(n) |
| 4. Move 64 sums at once | O(n · √n / 64) | O(n · √n / 64), about 10^6 counted | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every choice of groups | Follows the statement word by word | Doubles with every group | To check other programs on small inputs |
| 2. Table of possible sums | Short and well known | 100,000 single children are too many rounds | If there are only a few hundred groups |
| 3. Bundle equal groups | One small extra loop; easy to argue | The proof of the bundles must be given | The answer |
| 4. Move 64 sums at once | Fewest steps | Shifting over word borders is easy to get wrong | Larger n, or a tight limit |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is Approach 2 plus five lines, and the interesting part is the argument, not the code.

**Is it optimal?** No, and I would say so. Approach 4 needs far fewer steps. There are also algorithms for subset sum that are close to linear in n and use fast multiplication of polynomials. Nobody expects them in an interview. What is certain is that reading the input and writing n characters takes Ω(n + m).

**When another one is better in practice:** Approach 4, if n grows to a million. Then Approach 3 needs up to about 2,000 rounds with up to a million steps each.

**Is the bitset alone enough, without bundles?** For n = 100,000 and no wishes, that is 100,000 rounds with 1,563 words: 1.6 · 10^8 word steps. By the rough guide, this is around the limit of one second. With bundles it is about 10^6. So the bundles are the stronger idea, and I start with them.

**Where to stop:** after Approach 3, with one sentence about bits.

## 7. Interview script: code it and test it

### What I say while coding

> "`readGroups` reads the wishes and gives me `count`. I look only at roots, `parent[child] == child`, so each group is counted once. Children without a wish are their own roots, so they are included."

> "`union` returns early if both have the same root. That covers repeated wishes and `a a`."

> "`(count[s] - 1) / 2` is the number of pairs. For 3 it's 1, for 4 it's 1, for 5 it's 2. So 1 or 2 are left. If I wrote `count[s] / 2`, an even number would leave nothing, and then I could not send exactly one group."

> "`count[2 * s]` is safe: with three groups of size s, 2s is smaller than n."

> "The inner loop goes down. If it went up, an item could be used twice."

> "The output starts at 1."

### Testing out loud

**Example 1 (normal case):** the groups have 1 and 4 children. Nothing to glue. After item 1: 0, 1. After item 4: 0, 1, 4, 5. Prints `10011`. Correct.

**Example 2:** see the dry run. Items 1, 3, 6. Prints `1011011011`. Correct.

**One child:** `1 0`. One item 1. Sums 0 and 1. Prints `1`. Correct.

**No wishes:** `4 0`. `count[1]` = 4. One pair moves up, so the items are 1, 1, 2. Sums 0 to 4. Prints `1111`. Correct.

**Two single children:** `2 0`. `count[1]` = 2 stays. Items 1, 1. Prints `11`. Correct.

**All in one group:** `4 3`. One item 4. Sums 0 and 4. Prints `0001`. Correct.

**A child with itself, and a repeated wish:** `3 3` / `2 2` / `1 3` / `3 1`. The first wish and the third wish change nothing. Items 1 and 2. Prints `111`. Correct.

**Only even groups:** `6 3`. `count[2]` = 3 becomes one 2 and one 4. Sums 0, 2, 4, 6. Prints `010101`. Correct.

**Exactly two equal groups:** `4 2`. `count[2]` = 2 stays. Sums 0, 2, 4. Prints `0101`. Correct.

**Official tests:** all four approaches give the right answers for the 6 CSES tests stored with this site. All of them have 10 children. My own largest tests for Approaches 3 and 4 have 100,000 children: all single, all in pairs, one group, and the list with 631 items.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Wishes over several children, position 1, empty zoo |
| Groups | 3 min | Union-find, and "only the sizes matter" |
| Subset sum | 6 min | The table, the downward loop, 5 · 10^9 steps |
| Few different sizes | 8 min | Sum is n, bundles, why no sum is lost |
| Code | 11 min | Groups, gluing, table, output |
| Trace | 4 min | Example 2 and `2 0` |
| Challenges and follow-ups | 9 min | Bits, other wishes, showing a choice |

**Where the time should go:** into the step from "too many groups" to "few different sizes". Say the calculation out loud: 1 + 2 + … + 446 is 99,681, and with 447 it is more than 100,000.

**If you get stuck:**

1. Write Approach 2 first. It is correct, and Approach 3 needs every line of it.
2. If you don't see the improvement, look at the worst input: only single children. Ask what is wasteful about it.
3. If the bundles don't come to mind, use this: for each different size, go upwards and remember for each sum how many groups of this size it needed. That also takes n steps per different size, so it is fast enough.

## 9. Interviewer challenges

### About the idea

#### Why are there only about √n different sizes?

**What they are testing:** the one insight that makes the problem solvable.

**How to reason:** ask for the cheapest way to have k different positive numbers.

**What I say:** "The smallest k different sizes are 1, 2, up to k. Together they need k(k + 1)/2 children. That can't be more than n, so k is below the square root of 2n. For n = 100,000 it's 446. The bound on the *sum* does the work, not a bound on the single sizes."

**Nuance:** this argument needs that the sizes add up to n. If I got a list of 100,000 free numbers up to 100,000, they could all be different, and the trick would not help.

#### Why do you leave two groups if the number is even? Why not zero?

**What they are testing:** whether you understand the bundles or have learned them by heart.

**How to reason:** take the smallest case, two groups of size 1.

**What I say:** "With two single children I glue them and leave none. Then the only item is a 2, and I can't send exactly one child. For `2 0` the program would print `01`, and the right answer is `11`. I need at least one single item for the odd numbers. With an even number of groups, taking one away leaves an odd rest, so I leave two."

**Nuance:** my second example doesn't find this bug. It has three groups of size 3, and there both rules do the same.

#### How is this different from binary splitting?

**What they are testing:** whether you know the standard trick for limited copies.

**How to reason:** compare how many items each of them produces.

**What I say:** "Binary splitting takes each size alone and cuts its count c into 1, 2, 4 and so on, plus a rest. That gives about log c items per size. It's correct, and it's how the knapsack lesson does it. Carrying lets different sizes share their bundles: two groups of 3 join the groups of 6. So every size occurs at most twice, and the bound on the number of items is one line."

**Nuance:** both are fast enough here. For 100,000 single children, binary splitting gives 17 items, and carrying gives 22. The advantage of carrying is the simple guarantee.

### About the code

#### Why does the inner loop go downwards?

**What they are testing:** the classic trap of the knapsack with one array.

**How to reason:** follow a single group in an upward loop.

**What I say:** "If I go up, `possible[s]` becomes true first, and later in the same round I read it for the sum 2s. Then one group counts twice. Take groups of 2, 3 and 4 children. An upward loop says that 8 children are possible, as 4 + 4, but there is only one group of 4. I tried it: it prints `011111111`. The right answer is `011111101`."

**Nuance:** both of my examples still pass with the wrong loop. The reason is that the loop ends at `total`, which hides many errors. So a small random test against Approach 1 is worth its time.

## 10. Follow-up questions the interviewer might ask

**"Name the children for one possible number i."**
For each sum, store the item that made it possible for the first time. Walk back from i: take this item, subtract its size, and repeat. The sum before was possible without this item, so no item is taken twice. For this, each item must remember its groups. O(n · √n) time, O(n) extra space.

**"Some pairs of children want to be in different places."**
Then a group can still be placed in only two ways, but it no longer moves as one block. It has two sides with p and q children, and the zoo gets p or q. Color each group with two colors, as in [[cses-building-teams|Building Teams]]. If that fails, nothing is possible. Otherwise start with the sum of the smaller sides, and use the differences |p − q| as items. They add up to at most n, so the bundles still work. O(m + n · √n) time, O(n + m) space.

**"In how many ways can i children be chosen?"**
Now equal groups are not interchangeable, and the bundles would give wrong numbers. Replace the yes or no by a count, usually modulo a prime, and add the groups one at a time: O(g · n) time, O(n) space.

**"What if the numbers are not group sizes, but any list of numbers with a target T?"**
Then the sum of the list is not limited by n. The number of rounds can be the length of the list, and the bitset is the main help: O(length · T / 64) time, O(T / 64) space. This is the setting of [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]].

**"Wishes arrive one by one, and you must print the line after each one."**
Union-find keeps the sizes up to date. But the table cannot forget two old sizes, because OR loses the information. The easy way recomputes it for each wish that merges two groups: O(n · √n / 64) per wish, up to about 10^6 word steps. That is fine for a few hundred wishes, not for 100,000.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at the knapsack.** "Subset sum, O(g · n)" sounds finished. With m = 0 it is 5 · 10^9 steps. Always put the largest numbers in.
- **Forgetting children without a wish.** They are groups of size 1. If you collect groups only from the wishes, Example 2 prints `0010010010` instead of `1011011011` (verified).
- **Taking "possible sums" for "all sums up to n".** With only even groups, no odd number is possible.

### Implementation mistakes

> [!MISTAKE] Gluing everything if the number is even
> With `pairs = count[s] / 2`, four children without wishes give `0001`: all of them are glued into one block of 4. The right answer is `1111` (verified). Leave 1 or 2, never 0.

- **Printing from 0.** Example 1 then gives `110011`, with six characters instead of five (verified).
- **Counting every child instead of every root.** With `count[size[child]]++` for all children, Example 1 ends with an `ArrayIndexOutOfBoundsException`, because the sizes no longer add up to n (verified).
- **Shifting words from the bottom to the top in Approach 4.** For two groups with 64 and 66 children, the possible numbers are 64, 66 and 130. With the wrong direction, 128 appears as well (verified).
- **Forgetting the case `rest == 0` in Approach 4.** Java takes the shift distance of a `long` modulo 64, so `x >>> 64` is x and not 0. The same input then also shows 128 (verified).

## 12. Pattern recognition

**The pattern:** merge things that must stay together, keep only the sizes, and ask for possible sums. If the numbers add up to n, there are only about √n different ones, so equal ones should be handled together.

**Signals in the problem statement:**

- "a and b want the same": an equivalence, so groups.
- "Find all possible numbers of …": a set of sums, not one best value.
- The sum of all items is limited by n, although the number of items is not small.
- n around 10^5 with a question that normally needs a table of n².

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: union-find with group sizes, step by step.
- [[cses-money-sums|Money Sums]]: all sums of a small list. Approach 2 is enough there.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: one target sum instead of all.
- [[cses-building-teams|Building Teams]]: pairs that must be separated instead of kept together.
- [[cses-reachable-nodes|Reachable Nodes]]: 64 yes-or-no answers per step.

**Takeaway:** when many numbers have a small sum, most of them must be equal. Count them, and bundle them.

## 13. 60-second revision card

**Key insight:** the group sizes add up to n. After gluing equal sizes in pairs, each size occurs at most twice, so about 2 · √n items are left.

**Invariant:** gluing changes neither the set of possible sums nor the total n. In the table, `possible[x]` is true exactly if some of the items so far add up to x.

**Complexity:** O(m · α(n) + n · √n) time, O(n) space. With bits, the second part is divided by 64.

**Code skeleton:** it has no sizes in the union-find, which is a bit slower but shorter.

```java title="School Excursion with bundles"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] parent;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        parent = new int[n + 1];
        for (int c = 1; c <= n; c++) parent[c] = c;
        for (int i = 0; i < m; i++) {
            st = new StringTokenizer(in.readLine());
            int a = find(Integer.parseInt(st.nextToken())), b = find(Integer.parseInt(st.nextToken()));
            parent[a] = b;                             // without sizes: O(log n) amortised is enough here
        }
        int[] size = new int[n + 1], count = new int[n + 1];
        for (int c = 1; c <= n; c++) size[find(c)]++;
        for (int c = 1; c <= n; c++) if (size[c] > 0) count[size[c]]++;

        boolean[] possible = new boolean[n + 1];
        possible[0] = true;
        for (int s = 1; s <= n; s++) {
            if (count[s] > 2) {                        // leave 1 or 2, carry the rest in pairs
                int pairs = (count[s] - 1) / 2;
                count[s] -= 2 * pairs;
                count[2 * s] += pairs;
            }
            for (int copy = 0; copy < count[s]; copy++) {
                for (int sum = n; sum >= s; sum--) possible[sum] |= possible[sum - s];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) out.append(possible[s] ? '1' : '0');
        System.out.println(out);
    }

    static int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- `(count - 1) / 2` pairs, so that 1 or 2 stay.
- Children without a wish are groups too.
- The inner loop goes down.
- The output starts at 1, not at 0.
- A plain table needs 5 · 10^9 steps for 100,000 single children.

**What to say in one breath:** "Wishes make groups, and only the sizes matter. I ask which sums they can make. The sizes add up to n, so I glue equal sizes in pairs until each size occurs once or twice. That leaves at most 631 items, and the usual table takes n steps for each: O(n root n)."
