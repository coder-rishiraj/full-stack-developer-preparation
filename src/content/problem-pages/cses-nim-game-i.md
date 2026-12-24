---
problemId: cses-nim-game-i
title: Nim Game I
source: cses
sourceUrl: https://cses.fi/problemset/task/1730
difficulty: medium
patterns: [mathematics, game-theory, bit-manipulation]
relatedLessons: [a13-and-or-xor, a13-xor-tricks, a13-powers-of-two, a11-memoization, a11-tabulation, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There are n heaps of sticks and two players who take turns. In a turn, a player chooses one heap that is not empty and removes one or more sticks from it, as many as they like. The player who removes the last stick of all wins. You get the heap sizes of up to 200,000 separate games. For each game, print `first` if the player who starts can force a win, and `second` otherwise.

**Example 1** (the CSES example)

```text
Input            Output
3
4
5 7 2 5          first
2
4 1              first
3
3 5 6            second
```

In the second game, the first player removes three sticks from the heap of 4. Two heaps of 1 are left. The other player takes one of them, and the first player takes the last one. In the third game, every first move can be answered well, so the second player wins.

**Example 2** (an extra example)

- Input: one game with the heaps `4 4`
- Output: `second`
- Why: the second player copies every move in the other heap. If the first player takes 3 from one heap, the second player takes 3 from the other one. So the second player always has a move, and also makes the last one.

**What the problem statement guarantees**

- 1 ≤ t ≤ 2 · 10^5 games, 1 ≤ n ≤ 2 · 10^5 heaps in a game.
- 1 ≤ x_i ≤ 10^9 sticks in a heap.
- The sum of all n is at most 2 · 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is very short. Finding it, and knowing why it is right, is the real work.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play with two heaps first. Which pairs of heaps are bad for the player who starts?
3. Write a slow program that tries all moves. Let it print all losing positions with three small heaps, and look at them.
4. Try to say why `1 2 3` is losing, using what you know about two heaps.
5. Test with one heap, with equal heaps, and with heaps of 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With two equal heaps, the second player can copy. So two equal heaps cancel each other. Can larger heaps be cut into parts, so that parts of different heaps cancel each other too? Try it with 3, 5 and 6.

> [!HINT] Hint 2: the kind of tool you need
> Write the heap sizes in binary, one below the other. Look at the columns, and count the ones in each column. What is special about the columns of `3 5 6` and of `4 4`?

> [!HINT] Hint 3: almost the whole plan
> The XOR of two numbers has a 1 exactly in the columns where they differ. Take the XOR of all heap sizes. If it is 0, print `second`, otherwise `first`. For the proof, show two things. From 0, every move leads to something other than 0. From anything other than 0, there is a move that leads to 0: look at the highest column with a 1.

**Check yourself before revealing the walkthrough**

- [ ] The example gives `first`, `first`, `second`
- [ ] `4 4` gives `second`, and a single heap always gives `first`
- [ ] I can name a winning first move for `5 7 2 5`
- [ ] I can explain why no move keeps the balance when all columns are even
- [ ] I start again from 0 for each game

## 3. Interview script: understand the problem (≈4 min)

**Me:** In one turn I take sticks from one heap only, at least one, and up to the whole heap?

**Interviewer:** Yes. You may never touch two heaps in one turn.

**Me:** And whoever takes the very last stick wins. Then the position with no sticks is lost for the player to move. Let me start with very few heaps.

**Me:** One heap: the first player takes everything. Always `first`. Two heaps: if they are equal, the second player copies. If they are different, the first player makes them equal, and then *they* are the one who copies.

**Interviewer:** So two heaps are solved. What about three?

**Me:** `1 2 3` is the smallest case with three different heaps. Let me try all six first moves.

```text
start: 1 2 3

first player leaves     second player answers     why this is good
2 3                     2 2                       two equal heaps
1 1 3                   1 1                       two equal heaps
1 3                     1 1                       two equal heaps
1 2 2                   2 2                       two equal heaps
1 2 1                   1 1                       two equal heaps
1 2                     1 1                       two equal heaps
```

**Me:** Each first move has an answer that leaves two equal heaps. So `1 2 3` is losing for the first player. The heaps are all different, so "equal pairs" is not the whole story. But something in them must be balanced.

**Interviewer:** Good. Keep looking for that "something".

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| x_i ≤ 10^9 | I can't go through all heap sizes, not even once. I need a rule that works on the number itself. |
| Sum of all n ≤ 2 · 10^5 | A constant number of steps per heap is very fast. |
| t ≤ 2 · 10^5 | There can be many small games. The work per game must depend on its own n only. |
| x_i ≥ 1 | At the start no heap is empty, so there is always a first move. |
| Time limit 1 s | About 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One heap per turn, any number of sticks | A heap of x sticks has x different moves. |
| The last stick wins | The position without sticks is losing for the player to move. |
| Only the winner is asked | I don't have to print a move. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order of the heaps does not matter | `4 1` and `1 4` are the same game. The slow program can sort the heaps. |
| The games are independent | Nothing carries over from one game to the next. |

### Edge cases I will keep in mind

- One heap with one stick, and one heap with 10^9 sticks.
- Two equal heaps, also with 10^9.
- The heaps 10^9 and 10^9 − 1, which are nearly equal.
- Several heaps of one stick: `1 1 1 1` and `1 1 1`.
- Several games in one input.

## 4. Think out loud: from first idea to best solution

> "I can search all positions, but there are far too many. The heaps don't disturb each other, though: a move changes one heap only. So maybe I can study each heap alone, give it one number, and combine the numbers. The copy trick says that equal heaps cancel. The combination that lets equal things cancel is XOR."

A **winning position** is one from which the player to move can force a win: at least one move leads to a losing position. In a **losing position**, every move leads to a winning one. No sticks at all is losing. [[cses-stick-game|Stick Game]] explains these words from the beginning.

### Approach 1: Search all positions with memory (too slow)

#### What I say out loud

> "A position is the list of heap sizes. I sort it and leave out empty heaps, because the order doesn't matter. I try every heap and every number of sticks. If some move leads to a losing position, I win. I store each answer in a map."

#### Intuition

This is the rule from Stick Game. Only the position is larger now: a list instead of one number. Here are all positions that can follow from `1 2`:

```mermaid title="All positions of the game 1 2"
flowchart TD
    A["1 2: W"] --> B["2: W"]
    A -->|"wins"| C["1 1: L"]
    A --> D["1: W"]
    B --> D
    B -->|"wins"| E["no sticks: L"]
    C --> D
    D -->|"wins"| E
```

Notice that each W has an arrow to an L. `1 1` has only one kind of move, and it leads to a W. The heap `2` alone could be taken at once, but in the game `1 2` that would leave the 1 for the other player.

#### Algorithm

1. Sort the heaps. The sorted list is the key of the position.
2. If the answer for the key is stored, return it.
3. For each heap and each smaller size `left`: build the new list. Leave the heap out if `left` is 0. Sort it again.
4. If the other player can't win from there, the answer is true. If no move works, it is false.
5. Store the answer.

#### Why it is correct

Each move removes sticks, so the game and the recursion end. The method follows the definition of winning and losing positions word for word. Sorting doesn't change the game, since all heaps follow the same rules. A stored answer stays right for later games too, because it depends on the heaps only.

#### Dry run

The heaps `1 2`. The search goes deep first, so small positions are stored first.

| Stored as number | Position | Moves that were tried | Answer |
|---|---|---|---|
| 1 | no sticks | none | false |
| 2 | `1` | to no sticks: false | true |
| 3 | `2` | to `1`: true; to no sticks: false | true |
| 4 | `1 1` | to `1`: true, twice | false |
| 5 | `1 2` | to `2`: true; to `1 1`: false | true |

The answer is `first`, after 8 calls.

#### Java code

```java title="Approach 1: search all positions with memory (only for small heaps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        Map<List<Integer>, Boolean> memo = new HashMap<>();
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in);
            List<Integer> heaps = new ArrayList<>();
            for (int i = 0; i < n; i++) heaps.add(read(in));
            Collections.sort(heaps);
            out.append(wins(heaps, memo) ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    /** Can the player to move win? The heaps are sorted, and there is no empty one. */
    static boolean wins(List<Integer> heaps, Map<List<Integer>, Boolean> memo) {
        Boolean known = memo.get(heaps);
        if (known != null) return known;
        boolean result = false;
        for (int i = 0; i < heaps.size() && !result; i++) {
            int size = heaps.get(i);
            for (int left = size - 1; left >= 0 && !result; left--) {
                List<Integer> next = new ArrayList<>(heaps);
                next.remove(i);                             // the heap at index i
                if (left > 0) next.add(left);
                Collections.sort(next);
                result = !wins(next, memo);
            }
        }
        memo.put(heaps, result);
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

A `List<Integer>` can be a key in a `HashMap`, because two lists with the same numbers are equal and have the same hash code. An `int[]` can't, as arrays compare by identity. After a list has become a key, it is not changed any more.

#### Time complexity

**Exponential in the number of heaps.** There can be up to (x_1 + 1) · (x_2 + 1) · … · (x_n + 1) positions, fewer because of the sorting. In each of them, I try up to x_1 + … + x_n moves, and each one copies and sorts a list.

The game `5 7 2 5` stored 145 positions with 887 calls. Without the map, `3 5 6` alone took 1,351,277 calls, and with it 358. But ten heaps with up to 100 sticks, as in the first official test, are far out of reach.

#### Space complexity

**Up to one map entry per position**, so also exponential. The call stack is at most as deep as the number of sticks, since each move removes at least one.

#### The bridge to the next approach

> "The number of positions explodes because I multiply the heaps with each other. But a move touches one heap only. The other heaps don't care. So I'd like to solve one heap alone and combine the results. A letter W or L is not enough for this: every single heap is a W, and still `4 4` is an L and `4 1` is a W. I need a finer result than a letter, a number."

### Approach 2: One number per heap, from a table (too slow)

#### What I say out loud

> "I give each heap size a number: the smallest number that no move from it can reach. An empty heap gets 0. Then I combine the numbers of all heaps with XOR. If the result is 0, the first player loses."

#### Intuition

**The number of one heap.** For a heap, I collect the numbers of all heaps that one move can leave. Then I take the smallest whole number from 0 upwards that is *not* in this set. This is called the **mex** ("minimum excluded value"), and the number is called the **Grundy number** of the heap.

```text
heap size   moves leave sizes   their numbers    mex = Grundy number
0           none                none             0
1           0                   0                1
2           0, 1                0, 1             2
3           0, 1, 2             0, 1, 2          3
```

Some examples for the mex alone: mex of {0, 1, 3} is 2. The mex of {1, 2} is 0. The mex of an empty set is 0.

What is this number good for? It says two things:

- **I can move to every smaller number.** A heap with number 5 has moves to heaps with the numbers 0, 1, 2, 3 and 4. Otherwise the mex would be smaller.
- **I can't stay on the same number.** If a move could keep it at 5, the 5 would be in the set, and the mex would not be 5.

So for one heap alone: the number 0 means losing, and every other number means winning, by moving to 0.

**Combining heaps.** Two heaps with equal numbers cancel each other, as the second player can copy. I need an operation with which equal numbers give 0. That is **XOR**, written `^` in Java. It compares two numbers in binary and writes a 1 where they differ. The lesson [[a13-and-or-xor|AND, OR, XOR]] introduces it.

```text
game 5 7 2 5            game 3 5 6
Grundy numbers          Grundy numbers
5 = 1 0 1               3 = 0 1 1
7 = 1 1 1               5 = 1 0 1
2 = 0 1 0               6 = 1 1 0
5 = 1 0 1               ---------
---------               0 = 0 0 0     second wins
5 = 1 0 1   first wins
```

Notice the columns: the XOR has a 0 where the number of ones is even, and a 1 where it is odd.

#### Algorithm

1. Read all games and find the largest heap.
2. Set `grundy[0] = 0`. For each size from 1 upwards, mark the Grundy numbers of all sizes that a move can leave. The smallest number without a mark is `grundy[size]`.
3. For each game, combine the Grundy numbers of its heaps with XOR.
4. Print `first` if the total is not 0, and `second` if it is 0.

#### Why it is correct

The claim is known as the **Sprague–Grundy theorem**: if a game consists of independent parts, and a move changes exactly one part, then the player to move loses exactly if the XOR of the Grundy numbers is 0. Here is the reason. I call the XOR of all numbers T.

- **No move is possible:** then all parts have the number 0, so T = 0, and the player to move has lost. This fits.
- **T = 0: every move changes T to something else.** A move changes the number of one part from g to h, and h is never equal to g. The new XOR is `T ^ g ^ h` = `g ^ h`. It is 0 only for equal numbers. So it is not 0.
- **T is not 0: some move makes T = 0.** Take the highest 1 bit of T. It is a 1 in an odd number of parts, so in at least one part. Let g be its number, and let h = `g ^ T`. In h, this highest bit has changed from 1 to 0, and the bits above it are the same. So h is smaller than g, whatever happens in the lower bits. By the mex, there is a move from g to every smaller number, so also to h. After it, the total is `T ^ g ^ h` = `T ^ T` = 0.

So from T = 0 I can only hand over a T that is not 0, and from any other T I can hand over T = 0. As the game ends with T = 0, and the player to move there has lost, the positions with T = 0 are exactly the losing ones.

Notice that nothing here is about sticks. This proof works for all games of this kind, and other pages use it. In some games a move can also go to a *larger* Grundy number. That is allowed: the argument only needs that h differs from g.

#### Dry run

The example has heaps up to 7. The table:

| Size | Numbers that a move can reach | mex |
|---|---|---|
| 1 | 0 | 1 |
| 2 | 0, 1 | 2 |
| 3 | 0, 1, 2 | 3 |
| 4 | 0, 1, 2, 3 | 4 |
| 5 | 0, 1, 2, 3, 4 | 5 |
| 6 | 0, 1, 2, 3, 4, 5 | 6 |
| 7 | 0, 1, 2, 3, 4, 5, 6 | 7 |

The games, with the total after each heap:

| Game | Total after each heap | Output |
|---|---|---|
| `5 7 2 5` | 5, 2, 0, 5 | first |
| `4 1` | 4, 5 | first |
| `3 5 6` | 3, 6, 0 | second |

In the first game, the total is 0 after three heaps. Only the end counts.

#### Java code

```java title="Approach 2: one Grundy number per heap size (only for small heaps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        int[][] tests = new int[t][];
        int largest = 0;
        for (int i = 0; i < t; i++) {
            tests[i] = new int[read(in)];
            for (int j = 0; j < tests[i].length; j++) {
                tests[i][j] = read(in);
                largest = Math.max(largest, tests[i][j]);
            }
        }

        int[] grundy = grundyTable(largest);
        StringBuilder out = new StringBuilder();
        for (int[] heaps : tests) {
            int total = 0;
            for (int size : heaps) total ^= grundy[size];
            out.append(total != 0 ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    /** grundy[s] = the smallest number that no move from a heap of s sticks can reach. */
    static int[] grundyTable(int largest) {
        int[] grundy = new int[largest + 1];                // grundy[0] = 0: no move at all
        for (int size = 1; size <= largest; size++) {
            boolean[] reached = new boolean[size + 1];
            for (int left = 0; left < size; left++) reached[grundy[left]] = true;
            int mex = 0;
            while (reached[mex]) mex++;
            grundy[size] = mex;
        }
        return grundy;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(M² + sum of all n)**, where M is the largest heap. For each size, I look at all smaller sizes. For M = 100 that is nothing. For M = 10^9 it is about 5 · 10^17 steps, which is impossible.

#### Space complexity

**O(M + sum of all n)** for the table and the stored games. For M = 10^9, the table alone would need 4 GB.

#### The bridge to the next approach

> "I look at the last column of the table: the Grundy number of a heap is its size. That's no accident. From x sticks I can leave 0, 1, …, x − 1. If these have the numbers 0 to x − 1, then the smallest missing number is x. So I don't need the table at all."

### Approach 3: XOR of the heap sizes (recommended)

#### What I say out loud

> "I take the XOR of all heap sizes. If it's 0, the second player wins, otherwise the first. I can prove it directly with sticks: from 0, each move destroys the balance. From anything else, I find a heap that I can make smaller so that the balance is back."

#### Intuition

This game is called **Nim**, and there is a nice way to see the rule without Grundy numbers. Cut each heap into parts whose sizes are different powers of two:

```text
heap 3 =       2 + 1
heap 5 =   4     + 1
heap 6 =   4 + 2

part 4 appears twice, part 2 appears twice, part 1 appears twice
```

Every part has a partner of the same size in another heap. This is the balance that the copy trick needs. For `4 4`, the partners are whole heaps. For `3 5 6`, they are parts of heaps. If the number of parts of some size is odd, the balance is broken. And "is the number odd?" for every power of two is what XOR computes.

A winning move repairs the balance. For `5 7 2 5`:

```text
          4 2 1                      4 2 1
heap 5    1 0 1            heap 5    1 0 1
heap 7    1 1 1    --->    heap 2    0 1 0     5 sticks removed
heap 2    0 1 0            heap 2    0 1 0
heap 5    1 0 1            heap 5    1 0 1
          -----                      -----
XOR       1 0 1            XOR       0 0 0
```

Notice how the new size is found: flip the bits of 7 in the columns where the XOR has a 1. So `7 ^ 5` = 2. The heap gets smaller, because its highest flipped bit goes from 1 to 0.

#### Algorithm

For each game:

1. Start with `xor = 0`.
2. For each heap x, set `xor = xor ^ x`.
3. Print `first` if `xor` is not 0, otherwise `second`.

#### Why it is correct

Let X be the XOR of all heap sizes. I show that the losing positions are exactly those with X = 0. Three facts are enough.

**1. The end fits.** With no sticks left, X = 0, and the player to move has lost.

**2. From X = 0, every move leads to X ≠ 0.** A move changes one heap from x to a smaller y. All other heaps stay. So the new XOR is `X ^ x ^ y` = `x ^ y`. The two sizes differ, so they differ in at least one bit, and `x ^ y` is not 0.

**3. From X ≠ 0, there is a move to X = 0.** Let b be the highest 1 bit of X. The column of b has an odd number of ones, so at least one heap x has a 1 there. The move leaves y = `x ^ X` sticks in this heap.

- *The move is legal:* X has no bits above b, so x and y are equal there. At b, x has a 1 and y has a 0. So y is smaller than x. In numbers: y loses b, and the lower bits together can add at most b − 1.
- *The move restores the balance:* the new XOR is `X ^ x ^ y` = `X ^ x ^ x ^ X` = 0.

Now follow a game that starts with X ≠ 0. The first player always moves to X = 0. The other player must leave X ≠ 0 again, or can't move at all. The sticks get fewer in each turn, so the game ends, and it is the other player who has no move. If the game starts with X = 0, the roles are swapped, and the second player wins.

**The 30-second version to say to the interviewer:**

> "I write the heaps in binary and count the ones in each column. If all counts are even, the XOR is 0. Then any move changes at least one bit of one heap, so some column becomes odd. If the XOR is not 0, I take its highest bit and a heap that has this bit. I flip all bits of the XOR in this heap. The heap gets smaller, and all columns are even. The final position is even everywhere, so whoever can always hand over 'all even' makes the last move."

#### Dry run

| Game | Heap | `xor` after it | In binary | Output |
|---|---|---|---|---|
| `5 7 2 5` | 5 | 5 | 101 | |
| | 7 | 2 | 10 | |
| | 2 | 0 | 0 | |
| | 5 | 5 | 101 | first |
| `4 1` | 4 | 4 | 100 | |
| | 1 | 5 | 101 | first |
| `3 5 6` | 3 | 3 | 11 | |
| | 5 | 6 | 110 | |
| | 6 | 0 | 0 | second |

#### Java code

```java title="Approach 3: XOR of the heap sizes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in);
            int xor = 0;
            for (int i = 0; i < n; i++) xor ^= read(in);
            out.append(xor != 0 ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

A `StreamTokenizer` stores each number as a `double`. That is exact for whole numbers up to 2^53, so 10^9 is no problem. All answers go into one `StringBuilder`, because up to 200,000 separate prints would be slow.

#### Time complexity

**O(sum of all n + t)**: one XOR per heap and one line per game. That is at most 200,000 XOR steps. My laptop needed less than 0.1 seconds for the largest inputs, measured from start to end with JDK 17. This is a number from one laptop.

#### Space complexity

**O(1)** besides the output text. The heaps are not stored.

## 5. Comparison table

n = heaps in a game, M = the largest heap, N = the sum of all n (at most 200,000). No approach depends on chance, except that the map of Approach 1 needs hash codes that spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search with memory | exponential in n | about positions · moves · list length | up to (M + 1)^n positions |
| 2. Grundy table | O(M² + N) | O(M² + N) | O(M + N) |
| 3. XOR of the sizes | O(N + t) | O(N + t) | O(1) |

The output text is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search with memory | Needs no idea; works for every game of this kind | Only for a few small heaps | To find the pattern, and to test a formula |
| 2. Grundy table | Works for other rules too, if you change the moves | Needs small heaps | If the allowed moves have no nice pattern |
| 3. XOR of the sizes | Three lines, any heap size | Only right for these moves, and needs a proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3 with the proof. The code is so short that the interviewer will ask why it works. Prepare the two directions: "from 0 always away" and "from not 0 there is a way back".

**Is it optimal?** Yes. In the worst case, a correct program must read essentially every heap, because changing one heap can change the winner. So O(N) is also a lower bound.

**When another one is better in practice:** if the rules change, for example "remove 1, 3 or 4 sticks", the XOR of the sizes is wrong. The Grundy table with other moves is then the first thing to try.

**Where to stop:** after Approach 3. Mention Grundy numbers in one or two sentences, to show that you know the general tool.

## 7. Interview script: code it and test it

### What I say while coding

> "I don't store the heaps. I read a number and put it into the XOR at once."

> "`xor` is declared inside the loop over the games, so each game starts with 0."

> "`int` is enough. All heaps are smaller than 2^30, and XOR never creates a higher bit."

> "I write `xor != 0` in the condition. In Java, comparison binds more tightly than `^`, so I keep the XOR and the comparison in separate statements."

### Testing out loud

**A normal case, the CSES example:** `5 7 2 5` gives 5, 2, 0, 5, so `first`. `4 1` gives 5, so `first`. `3 5 6` gives 3, 6, 0, so `second`. Correct. These are also several games in one input, and each one starts with 0.

**One heap, `1`:** the XOR is 1, so `first`. **One heap of 10^9:** the XOR is 1000000000, so `first`. The first player takes everything. Correct.

**Two equal heaps, `4 4`:** 4, then 0, so `second`. The same for two heaps of 10^9. Correct, the second player copies.

**Nearly equal heaps, 10^9 and 10^9 − 1:** the XOR is 1023, so `first`. The first player removes one stick from the larger heap, and both are equal. Correct.

**Heaps of one stick:** `1 1 1 1` gives 1, 0, 1, 0, so `second`. `1 1 1` gives 1, 0, 1, so `first`. The players take one heap in turn, so an odd number is good for the first player. Correct.

**Official tests:** the site stores two of the four CSES tests. One has 20 games with ten heaps of up to 100 sticks, the other a single heap. Approaches 2 and 3 pass both. Approach 1 passes the small one; on the other one I stopped it after 15 seconds. My own tests compare all approaches with a separate table over all positions of small games. The largest inputs consist of equal pairs in mixed order, where the winner is known from the copy trick.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One heap per turn, last stick wins |
| Small games | 7 min | One heap, two heaps, `1 2 3` |
| Slow search | 4 min | Winning and losing positions, cost |
| The pattern | 8 min | Powers of two, columns, XOR |
| Proof | 8 min | Both directions, highest bit |
| Code and test | 5 min | A few lines, the example, equal heaps |
| Challenges and follow-ups | 8 min | A winning move, other rules |
| Reserve | 2 min | |

**Where the time should go:** into the pattern and the proof. The code takes two minutes.

**If you get stuck:**

1. Say what you know for certain: one heap, two equal heaps, two different heaps.
2. Write down losing positions with three heaps in binary: `1 2 3`, `1 4 5`, `2 4 6`, `3 5 6`. Look at the columns.
3. If you know the XOR rule but not the proof, say so. Then test it by hand on `1 2 3` and try to prove one direction. The easy one is "from 0, every move leads away from 0".

## 9. Interviewer challenges

### About the proof

#### Show me a winning first move for `5 7 2 5`.

**What they are testing:** whether the proof is a real method for you.

**How to reason:** compute the XOR, find a heap with its highest bit, and flip the bits.

**What I say:** "The XOR is 5, in binary 101. Its highest bit is 4. The heaps 5, 7 and 5 have this bit. I take the 7: `7 ^ 5` is 2, so I leave 2 sticks and remove 5. Then `5 2 2 5` consists of two pairs."

**Nuance:** a winning move exists for each heap with this highest bit. Here there are three: also `5 ^ 5` = 0, so I may remove one of the heaps of 5 completely. The number of such heaps is always odd.

#### Why must it be the highest bit? Could I use any 1 bit of the XOR?

**What they are testing:** whether you see where the proof needs the rule that sticks are only removed.

**How to reason:** what happens to a heap that has a lower bit of the XOR but not the highest one?

**What I say:** "The new size is `x ^ X`. If x has a 0 at the highest bit of X, this bit becomes a 1, and the heap would have to grow. That is not allowed. In `5 7 2 5`, X is 5, and the heap 2 would become 7."

**Nuance:** in games where a heap may also grow, a growing move does not help the player who is losing: the winner can take it back. [[cses-stair-game|Stair Game]] is such a case.

#### Why XOR and not the sum of the heaps?

**What they are testing:** whether you can refute a wrong idea with a small example.

**How to reason:** look for two positions with sums of the same kind but different winners.

**What I say:** "An even sum is a tempting rule, because equal pairs have an even sum. But `3 1` has the sum 4, and the first player wins by leaving `1 1`. The sum forgets how the sticks are spread over the heaps. The XOR keeps apart which powers of two have a partner."

**Nuance:** if the XOR is 0, the sum is always even, because the last column has an even number of ones. The other direction is false.

### About the general tool

#### What is a Grundy number, in your own words?

**What they are testing:** whether you can carry the idea to another game.

**How to reason:** say what it promises: which numbers can be reached, and which can't.

**What I say:** "It's the size of a Nim heap that behaves like my position. From a position with the number 5, I can reach positions with 0, 1, 2, 3 and 4, but not another one with 5. It's computed as the smallest number that is missing among the numbers of the next positions. For independent parts, I combine the numbers with XOR, and 0 means that the player to move loses."

**Nuance:** this needs games in which both players have the same moves, nobody can go on for ever, and the player without a move loses. A move must also change one part only. In [[cses-another-game|Another Game]], a move may touch many heaps, and this tool is wrong there.

## 10. Follow-up questions the interviewer might ask

**"Print a winning move, too."**
Store the heaps. If the XOR X is not 0, look for the first heap with `(x ^ X) < x` and remove `x - (x ^ X)` sticks. O(n) time and O(n) space.

**"How many different winning first moves are there?"**
Count the heaps with `(x ^ X) < x`. In each heap there is only one right size to leave. O(n) time, O(n) space.

**"A player may remove at most three sticks."**
The Grundy number becomes x mod 4. This is [[cses-nim-game-ii|Nim Game II]]. O(n) time, O(1) space.

**"The player who takes the last stick loses."**
Surprisingly little changes. If at least one heap has two or more sticks, the winner is the same as before. If all heaps have one stick, the first player wins exactly if the number of heaps is even. I checked this rule with a search over all games with three heaps of up to 5 sticks. O(n) time, O(1) space.

**"A move splits a heap instead of removing sticks."**
Then one heap becomes two independent ones, and its number is the XOR of both. The mex works as before. See [[cses-grundy-s-game|Grundy's Game]]. A direct table costs O(M²) time and O(M) space.

**"The heap sizes change, and after each change I ask who wins."**
Keep the XOR. For a change from x to y, compute `xor ^ x ^ y`. O(1) per change, O(n) space for the current sizes.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the sum instead of the XOR.** A program that tests whether the sum is odd passes the whole CSES example (verified). But for `3 1` it prints `second`, and the first player wins (verified).
- **"Second wins only for equal pairs."** `3 5 6` and `1 2 3` have no equal heaps, and the second player wins.
- **Giving each heap a letter.** Every heap that is not empty is winning on its own. That says nothing about the whole game.
- **Proving one direction only.** It is not enough that each move leads away from 0. You also need a way back to 0 from everywhere else.
- **Using the XOR of the sizes for other rules.** With "at most three sticks", the heaps `4 4 4` have the XOR 4, but the second player wins.

### Implementation mistakes

> [!MISTAKE] Not starting again from 0
> If `xor` is declared before the loop over the games, the example prints `first second second` (verified). The second game starts with the 5 that was left over from the first one.

- **`|=` instead of `^=`.** The example prints `first first first` (verified). OR never removes a bit, so nothing can cancel.
- **Swapped answers.** With `xor == 0` for `first`, the example prints `second second first` (verified). A XOR of 0 is bad for the player to move, and that is the first player.
- **Skipping a heap.** With a loop that starts at i = 1 and still reads from the input, a heap is left over and all later games are read at the wrong place.
- **`if (xor ^ x != 0)`.** This does not compile in Java, because `x != 0` is worked out first. Use brackets.
- **An `int[]` as a map key.** In the slow search, arrays with the same numbers count as different keys, so nothing is ever found again.

## 12. Pattern recognition

**The pattern:** a game made of independent parts. Give each part a Grundy number, combine the numbers with XOR, and look whether the result is 0. For Nim, the number is the size of the heap.

**Signals in the problem statement:**

- Two players, no luck, and the same moves for both.
- Several heaps, rows or boards, and a move changes exactly one of them.
- The player who can't move, or who sees everything empty, loses.
- The sizes are far too large for a search.

**Related problems in this list:**

- [[cses-stick-game|Stick Game]]: one heap, where a letter W or L is enough.
- [[cses-nim-game-ii|Nim Game II]]: at most three sticks per move.
- [[cses-stair-game|Stair Game]]: a game with balls on stairs that hides a Nim game.
- [[cses-grundy-s-game|Grundy's Game]]: a move splits a heap, so the mex is really needed.
- [[cses-another-game|Another Game]]: several heaps in one move, where the XOR fails.
- [[nc-single-number|Single Number]]: XOR lets equal numbers cancel, without any game.

**Takeaway:** if a move changes only one part of the game, solve each part alone and combine the numbers with XOR.

## 13. 60-second revision card

**Key insight:** the player to move loses exactly if the XOR of all heap sizes is 0. In general, take the XOR of Grundy numbers, where a Grundy number is the mex of the numbers one move away.

**Invariant:** the winner always hands over a position with XOR 0. The other player can't do the same.

**Complexity:** O(number of heaps) time, O(1) space.

**Code skeleton:**

```java title="Nim Game I with XOR"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int xor = 0;
            for (int n = read(in); n > 0; n--) xor ^= read(in);
            out.append(xor != 0 ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Start each game with `xor = 0`.
- XOR, not the sum.
- XOR 0 means `second`.
- For other moves, find the Grundy numbers first.

**What to say in one breath:** "In binary, the losing positions have an even number of ones in every column, so the XOR is 0. Every move breaks that. If it's broken, I take a heap with the highest bit of the XOR, flip the bits of the XOR in it, and all columns are even again. So `first` wins exactly if the XOR is not 0."
