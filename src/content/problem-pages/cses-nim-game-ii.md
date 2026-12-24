---
problemId: cses-nim-game-ii
title: Nim Game II
source: cses
sourceUrl: https://cses.fi/problemset/task/1098
difficulty: medium
patterns: [mathematics, game-theory, bit-manipulation]
relatedLessons: [a13-and-or-xor, a13-xor-tricks, a11-memoization, a11-tabulation, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n heaps of sticks and two players who take turns. In a turn, a player chooses one heap that is not empty and removes 1, 2 or 3 sticks from it. The player who removes the last stick of all wins. For each of up to 200,000 separate games, print `first` if the player who starts can force a win, and `second` otherwise.

**Example 1** (the CSES example)

```text
Input            Output
3
4
5 7 2 5          first
2
4 1              first
3
4 4 4            second
```

In the second game, the first player takes the single stick. The heap of 4 is left. Whatever the other player takes from it, between 1 and 3 sticks remain, and the first player takes them all.

**Example 2** (an extra example)

- Input: one game with the heaps `1 5`
- Output: `second`
- Why: the first player can take the 1. Then the second player takes one stick from the 5 and leaves a heap of 4, which is bad for the player to move. If the first player takes 1, 2 or 3 sticks from the 5, then 4, 3 or 2 are left next to the 1. The second player takes the 1, or 2 sticks, or 1 stick. That leaves a single 4, or two heaps of 1.

**What the problem statement guarantees**

- 1 ≤ t ≤ 2 · 10^5 games, 1 ≤ n ≤ 2 · 10^5 heaps in a game.
- 1 ≤ x_i ≤ 10^9 sticks in a heap.
- The sum of all n is at most 2 · 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. If you know the version in which a player may remove any number of sticks, ask yourself what the limit of 3 changes.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve one single heap first. For which sizes does the player who starts lose?
3. Then take two heaps, and find a losing pair with two different sizes.
4. Work out something for the heap sizes 0 to 9 by hand, and look for a repetition.
5. Test with `4 4 4`, with `1 2 3`, and with one heap of 10^9.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With one heap, whatever the other player takes, you can fill it up to 4 sticks for both turns together. Which heap sizes are lost because of that? What does it say about a heap of 9 compared with a heap of 1?

> [!HINT] Hint 2: the kind of tool you need
> A move changes one heap only. So give each heap size a number: the smallest number from 0 upwards that is missing among the numbers of the sizes one move away. These are called Grundy numbers. Write them down for 0 to 9.

> [!HINT] Hint 3: almost the whole plan
> The numbers repeat: 0, 1, 2, 3, 0, 1, 2, 3, … So a heap of x sticks has the number x mod 4. Combine the numbers of all heaps of a game with XOR. If the result is 0, print `second`, otherwise `first`.

**Check yourself before revealing the walkthrough**

- [ ] The example gives `first`, `first`, `second`
- [ ] `1 2 3` gives `second`, although the sum 6 is not a multiple of 4
- [ ] `1 1 2` gives `first`, although the sum is 4
- [ ] I can say why a move from 4 to 1 does not help a losing player
- [ ] My program doesn't care how large the heaps are

## 3. Interview script: understand the problem (≈3 min)

**Me:** In one turn I choose one heap and remove one, two or three sticks from it. May I take one stick from each of two heaps?

**Interviewer:** No, only from one heap.

**Me:** And if the heap has two sticks, I can take one or two. Let me begin with a single heap.

```text
sticks      0   1   2   3   4   5   6   7   8
winner      2.  1.  1.  1.  2.  1.  1.  1.  2.

8 sticks:  other takes 1   I take 3    4 left
           other takes 2   I take 2    4 left
           other takes 3   I take 1    4 left
```

**Me:** With 4 or 8 sticks, the player who starts loses. The other one always completes the turn to 4 sticks.

**Interviewer:** So for one heap you look at the remainder by 4. What about many heaps? Do you add everything up?

**Me:** Let me test that before I believe it. `1 1 2` has the sum 4. The first player takes the heap of 2. Two single sticks are left, the other player takes one, and the first player takes the last. So the first player wins, although the sum is a multiple of 4. The sum is not the right way to combine the heaps.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1, 2 or 3 sticks per move | From one heap there are at most three moves. |
| x_i ≤ 10^9 | A table over all sizes is too large. I need a rule for the size itself. |
| Sum of all n ≤ 2 · 10^5 | A constant number of steps per heap is very fast. |
| t ≤ 2 · 10^5 | Many small games are possible. |
| Time limit 1 s | About 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only one heap per turn | The heaps are independent parts of the game. |
| The last stick of all heaps wins | The position without sticks is losing for the player to move. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order of the heaps does not matter | The slow program may sort them. |
| The games are independent | Each one starts from zero. |

### Edge cases I will keep in mind

- One heap: 1, 4 and 5 sticks.
- Heaps with different sizes that cancel: `1 5` and `1 2 3`.
- Sum divisible by 4, but the first player wins: `1 1 2`.
- Heaps of 10^9 and 999,999,999 sticks.
- Several games in one input.

## 4. Think out loud: from first idea to best solution

> "A search over all positions works for a few small heaps. As a move changes one heap only, I can give each heap a Grundy number and combine them with XOR. The table of these numbers shows a repetition with period 4. If I can prove it, the table disappears."

This page builds on [[cses-nim-game-i|Nim Game I]], which introduces Grundy numbers and proves the rule for combining them. The short version:

- A position is **losing** if every move leads to a winning one, and **winning** if some move leads to a losing one.
- The **Grundy number** of a heap is the smallest whole number that no move from it can reach. This smallest missing number is called the **mex**. An empty heap has the number 0.
- If each move changes one heap only, the player to move loses exactly if the XOR of all Grundy numbers is 0.

### Approach 1: Search all positions with memory (too slow)

#### What I say out loud

> "I sort the heaps, leave out empty ones, and use the list as a key. For each heap I try to remove 1, 2 or 3 sticks. If one of these moves leads to a losing position, I win. I store every answer."

#### Intuition

This needs no idea about the game. It is also a good source of examples: if I have a guess, I can compare it with this program.

```mermaid title="Positions of the game 1 4 that the search visits"
flowchart LR
    A["1 4: W"] -->|"wins"| B["4: L"]
    B --> C["3: W"]
    B --> D["2: W"]
    B --> E["1: W"]
    C --> D
    C --> E
    C -->|"wins"| F["no sticks: L"]
    D --> E
    D -->|"wins"| F
    E -->|"wins"| F
```

Notice the 4: all its three arrows lead to a W. The arrow to "no sticks" is missing, because nobody can take four sticks at once. The position `1 4` has other moves too, but the search stops after the first winning one.

#### Algorithm

1. Sort the heaps and use the list as the key.
2. If the answer is stored, return it.
3. For each heap, try the new sizes from `size - 1` down to `size - 3`, but not below 0.
4. If the other player can't win from the new position, the answer is true. If no move works, it is false. Store it.

#### Why it is correct

It follows the definition of winning and losing positions. The number of sticks falls with every move, so the recursion ends. The answer depends only on the heaps, so it may be stored and used again, also in later games.

#### Dry run

The heaps `4 1`, sorted `1 4`. The answers are stored in this order.

| Stored as number | Position | Moves that were tried | Answer |
|---|---|---|---|
| 1 | no sticks | none | false |
| 2 | `1` | to no sticks: false | true |
| 3 | `2` | to `1`: true; to no sticks: false | true |
| 4 | `3` | to `2`: true; to `1`: true; to no sticks: false | true |
| 5 | `4` | to `3`, `2`, `1`: all true | false |
| 6 | `1 4` | to `4`: false | true |

The answer is `first`, after 11 calls.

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
            for (int left = size - 1; left >= Math.max(0, size - 3) && !result; left--) {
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

#### Time complexity

**Exponential in the number of heaps**: up to (x_1 + 1) · … · (x_n + 1) positions, with at most 3n moves each. Every move also copies and sorts a list of up to n numbers.

For `5 7 2 5` I counted 516 calls and 154 stored positions. Without the map, the small game `4 4 4` already takes 4,747 calls instead of 37.

#### Space complexity

**One map entry per position that is visited**, so also exponential. The call stack is at most as deep as the number of sticks.

#### The bridge to the next approach

> "The positions multiply because I treat all heaps together. But a move touches one heap. So one Grundy number per heap size is enough, and XOR combines them. A heap has only three moves, so each number takes three looks."

### Approach 2: A table of Grundy numbers (too slow)

#### What I say out loud

> "I fill a table from size 0 up to the largest heap. For each size, I look at the numbers of the sizes that are 1, 2 and 3 smaller. The smallest missing number is the entry. Then I combine the entries of each game with XOR."

#### Intuition

Let me fill the table by hand.

```text
size      0   1   2   3   4   5   6   7   8   9
number    0   1   2   3   0   1   2   3   0   1

size 4 sees      1   2   3               0 is missing      -> 0
size 5 sees          2   3   0           1 is missing      -> 1
size 6 sees              3   0   1       2 is missing      -> 2
```

Notice the 4. It can't reach the empty heap, so 0 is missing among its next numbers. That makes it a 0 again, and the row starts from the beginning.

There is something new compared with Nim Game I: from size 4 with number 0, a move leads to size 1 with number 1. So the number can *grow* in a move. That does not help the losing player. The other player takes sticks from the same heap and brings its number back to 0.

#### Algorithm

1. Read all games and find the largest heap.
2. `grundy[0] = 0`. For each size from 1 upwards, mark the numbers at `size - 1`, `size - 2` and `size - 3`, as far as they exist. The smallest unmarked number is `grundy[size]`.
3. For each game, combine `grundy[x]` of all heaps with XOR.
4. Print `first` if the result is not 0.

#### Why it is correct

The table follows the definition of the Grundy number, and all entries that are read have been filled before. There are at most three moves, so at most three numbers are marked. One of 0, 1, 2, 3 is always missing. That's why four places are enough for `reached`.

The heaps are independent, and each move changes exactly one of them. So the rule from [[cses-nim-game-i|Nim Game I]] holds: the player to move loses exactly if the XOR of the numbers is 0. Its proof only needs that a move always changes the number of the heap, and that every smaller number can be reached. Both follow from the mex.

#### Dry run

The table for the example, up to size 7:

| Size | Numbers that a move can reach | mex |
|---|---|---|
| 1 | 0 | 1 |
| 2 | 0, 1 | 2 |
| 3 | 0, 1, 2 | 3 |
| 4 | 1, 2, 3 | 0 |
| 5 | 0, 2, 3 | 1 |
| 6 | 0, 1, 3 | 2 |
| 7 | 0, 1, 2 | 3 |

The games:

| Game | Numbers of the heaps | Total after each heap | Output |
|---|---|---|---|
| `5 7 2 5` | 1, 3, 2, 1 | 1, 2, 0, 1 | first |
| `4 1` | 0, 1 | 0, 1 | first |
| `4 4 4` | 0, 0, 0 | 0, 0, 0 | second |

#### Java code

```java title="Approach 2: a table of Grundy numbers (only for small heaps)"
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
            boolean[] reached = new boolean[4];             // at most three moves, so the values are 0 to 3
            for (int take = 1; take <= 3 && take <= size; take++) reached[grundy[size - take]] = true;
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

**O(M + sum of all n)**, where M is the largest heap. Each size takes at most three marks and four checks. For M = 10^6 this is fast. For M = 10^9 it is several times 10^9 steps, which doesn't fit into one second.

#### Space complexity

**O(M + sum of all n)**. For M = 10^9, the `int` table would need 4 GB. Even with one byte per entry it would be about 1 GB, more than the 512 MB of this problem.

#### The bridge to the next approach

> "The row reads 0, 1, 2, 3, 0, 1, 2, 3. An entry depends only on the three entries before it. After 0, 1, 2, 3 come 0, 1, 2, 3 again, so the last three entries are the same as before, and everything repeats. So the number is x mod 4, and I can compute it without a table."

### Approach 3: XOR of the remainders by 4 (recommended)

#### What I say out loud

> "A heap of x sticks has the Grundy number x mod 4. I take the XOR of all remainders. If it's 0, the second player wins, otherwise the first."

#### Intuition

A heap of 9 plays like a heap of 1. The 8 extra sticks don't matter: if someone uses them, the other player completes the move to 4 sticks.

```text
game 5 7 2 5
             5 mod 4 = 1     0 1
             7 mod 4 = 3     1 1
             2 mod 4 = 2     1 0
             5 mod 4 = 1     0 1
                             ---
             XOR             0 1   = 1, so the first player wins
```

Notice that only two binary columns are left. Everything above the last two bits of a heap size is a multiple of 4.

#### Algorithm

For each game:

1. Start with `xor = 0`.
2. For each heap x, set `xor = xor ^ (x mod 4)`.
3. Print `first` if `xor` is not 0, otherwise `second`.

#### Why it is correct

**The Grundy number of x is x mod 4.** I show it from small to large sizes.

- For x = 0, 1, 2, 3, all smaller sizes can be reached: 0 to x − 1. So the smallest missing number is x.
- For x ≥ 4, suppose that it's true for all smaller sizes. The moves lead to x − 1, x − 2 and x − 3. Four neighbouring numbers x − 3 to x have four different remainders by 4. So the three moves reach the three remainders that are *not* x mod 4. The smallest missing number is x mod 4.

**The combination.** The heaps are independent, so the XOR of the Grundy numbers decides. This is proved on the page of [[cses-nim-game-i|Nim Game I]].

**The same as a strategy,** for a player who hands over XOR 0:

- If the other player moves in a heap so that its remainder gets *smaller*, answer as in Nim: some heap can be reduced to bring the XOR back to 0.
- If its remainder gets *larger*, then the heap went past a multiple of 4. For example, 4 became 1 and the remainder went from 0 to 1. The heap still has at least as many sticks as its remainder. So the first idea works here too: remove sticks from that heap until the old remainder is back.

**The 25-second version to say to the interviewer:**

> "Each heap gets the smallest number that no move from it can reach. From x, I reach x − 1, x − 2 and x − 3. These have the three other remainders by 4, so the missing one is x mod 4. The heaps are independent, so I combine the numbers with XOR. Zero means that the player to move loses."

#### Dry run

| Game | Heap | Remainder | `xor` after it | Output |
|---|---|---|---|---|
| `5 7 2 5` | 5 | 1 | 1 | |
| | 7 | 3 | 2 | |
| | 2 | 2 | 0 | |
| | 5 | 1 | 1 | first |
| `4 1` | 4 | 0 | 0 | |
| | 1 | 1 | 1 | first |
| `4 4 4` | 4, 4, 4 | 0, 0, 0 | 0, 0, 0 | second |

#### Java code

```java title="Approach 3: XOR of the remainders by 4 (recommended)"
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
            for (int i = 0; i < n; i++) xor ^= read(in) % 4;    // a heap of x sticks is worth x mod 4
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

In `xor ^= read(in) % 4`, the whole right side is worked out first, so no brackets are needed. `StreamTokenizer` reads quickly, and all answers go into one `StringBuilder`.

#### Time complexity

**O(sum of all n + t)**: one remainder and one XOR per heap, at most 200,000 of each. The largest inputs took less than 0.1 seconds on my laptop, measured from start to end with JDK 17. This is a number from one laptop.

#### Space complexity

**O(1)** besides the output text.

## 5. Comparison table

n = heaps in a game, M = the largest heap, N = the sum of all n (at most 200,000). Approach 1 uses a hash map and assumes hash codes that spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search with memory | exponential in n | about positions · 3n moves · list length | up to (M + 1)^n positions |
| 2. Grundy table | O(M + N) | O(M + N) | O(M + N) |
| 3. XOR of the remainders | O(N + t) | O(N + t) | O(1) |

The output text is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search with memory | Needs no theory | Only for a few small heaps | To test a guess |
| 2. Grundy table | Works for any set of moves | Too large for sizes of 10^9 | To find the pattern; if the heaps are small |
| 3. XOR of the remainders | One line per heap | Needs the proof of the period | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Write down the Grundy numbers for 0 to 8 on the way, because the pattern and the proof come from this row.

**Is it optimal?** Yes. Each heap can change the winner, so in the worst case essentially all N numbers must be read.

**When another one is better in practice:** for a set of moves without such a nice row, for example 1, 3 and 4, use the table. You can also let a program look for a repetition.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "Before I use the formula, I write the row 0, 1, 2, 3, 0, 1, 2, 3 and the reason for the second 0: from 4, nobody can reach the empty heap."

> "I take the remainder of each heap, not of the whole XOR. The other way would also be right here, as x mod 4 is the last two bits of x. But the per-heap version says what I mean."

> "`xor` starts from 0 in each game. The heaps don't have to be stored."

### Testing out loud

**A normal case, the CSES example:** the remainders 1, 3, 2, 1 give 1, so `first`. The remainders 0, 1 give 1, so `first`. Three times 0 gives 0, so `second`. Correct. These are also several games in one input.

**One heap:** `1` gives 1, `first`. `4` gives 0, `second`. `5` gives 1, `first`: take one stick and leave 4. Correct.

**Different sizes that cancel:** `1 5` has the remainders 1 and 1, so 0 and `second`. `1 2 3` gives 1, 3, 0, so `second`. Correct.

**The sum is a multiple of 4, `1 1 2`:** 1, 0, 2, so `first`. Correct, as I played it before.

**Large heaps:** 10^9 is a multiple of 4, so one heap of that size gives `second`. 999,999,999 has the remainder 3 and gives `first`. Two heaps of 10^9 give `second`. Correct.

**Official tests:** the site stores no official test for this problem (it keeps only small ones). So I compared all approaches with a separate table over all positions of 400 small random games, and with the CSES example. The recommended program also ran on games with 200,000 heaps in equal pairs, where the copy trick tells the winner, and on 200,000 games with a single heap.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One heap per turn, 1 to 3 sticks |
| One heap | 4 min | Completing to 4 sticks |
| Several heaps | 7 min | Refute the sum, independent parts |
| Grundy numbers | 9 min | Mex, the row for 0 to 8 |
| Proof of x mod 4 | 5 min | Four neighbouring numbers |
| Code and test | 5 min | One line per heap, the example |
| Challenges and follow-ups | 10 min | Growing numbers, other moves |
| Reserve | 2 min | |

**Where the time should go:** into the reason for XOR. The remainder alone is found quickly by most people.

**If you get stuck:**

1. Solve one heap completely, and say the "complete to 4" strategy.
2. If you want to add up the heaps, test the idea on `1 1 2`.
3. If the theory doesn't come back to you, find losing pairs by hand: `1 1`, `1 5`, `2 2`, `2 6`, `4 4`. Equal remainders cancel, and that points to XOR.

## 9. Interviewer challenges

### About the idea and the proof

#### In Nim, numbers only get smaller. Here a move from 4 to 1 raises the number from 0 to 1. Doesn't that break the proof?

**What they are testing:** whether you know which facts the proof uses.

**How to reason:** go through both directions. Where is "smaller" needed?

**What I say:** "The proof needs two things. First, a move never keeps the number of the heap. That's true, because the number is missing among the reachable ones. Second, from a number g, I can reach every smaller one. That's true as well, by the mex. It doesn't say that larger numbers can't be reached. If the losing player raises a number from 0 to 1, I take one stick from that heap, and it's 0 again."

**Nuance:** the game still ends, because the number of sticks falls in every move, even when the Grundy number grows.

#### Why can't you use the sum of all sticks modulo 4?

**What they are testing:** whether you can find a counterexample, and explain it.

**How to reason:** the strategy "complete to 4" needs a heap with enough sticks. When is there none?

**What I say:** "For one heap it's right. With `1 1 2`, the sum is 4, but the first player takes the 2 and wins. The strategy fails: after that move, the second player would need to take two more sticks at once, and the two that are left lie in different heaps."

**Nuance:** the other direction fails too: `1 2 3` has the sum 6, and the first player loses.

#### How would you find the pattern if you didn't know it?

**What they are testing:** your method, not your memory.

**How to reason:** small table, guess, proof.

**What I say:** "I compute the numbers for small sizes with the mex and look for a repetition. Here an entry depends only on the last three entries. So as soon as the same three entries appear in a row again, the rest must repeat. That is a proof, not only a guess."

**Nuance:** if the moves were unlimited, an entry would depend on all entries before it. Then a repetition in the first values proves nothing.

## 10. Follow-up questions the interviewer might ask

**"A player may remove 1 to m sticks."**
The number is x mod (m + 1), with the same proof: m + 1 neighbouring numbers have different remainders. I checked it for m = 2 to 5 on all games with three heaps of up to 7 sticks. O(n) time, O(1) space.

**"The allowed moves are 1, 3 and 4."**
Fill the table with the mex over these moves. The row is 0, 1, 0, 1, 2, 3, 2, and then it repeats. In general, a table for k moves costs O(M · k) time and O(M) space.

**"Print a winning move."**
Let X be the XOR of the remainders, not 0. Find a heap with remainder r and `(r ^ X) < r`, and remove `r - (r ^ X)` sticks. That is at most 3. O(n) time, O(n) space.

**"The player who takes the last stick loses."**
Look at the remainders. If one of them is 2 or 3, the winner is the same as before. If all are 0 or 1, the first player wins exactly if the number of ones is even. I checked this with a search over all pairs of heaps up to 7 sticks, not with a proof. O(n) time, O(1) space.

**"What if each heap has its own limit m_i?"**
Use x_i mod (m_i + 1) for heap i, and XOR as before. The heaps may follow different rules, as long as a move changes only one of them. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding up all sticks and taking the remainder.** This passes the whole CSES example (verified). For `1 2 3` it prints `first` and for `1 1 2` it prints `second`, both wrong (verified).
- **"First wins if some heap is not a multiple of 4."** `1 5` and `5 2 3` are counterexamples. This rule prints `first` for both (verified), and the second player wins.
- **Looking for the period without a reason.** Say that an entry depends only on the three before it.
- **Thinking that 4 reaches the number 0.** Size 0 is four sticks away. That is the reason why 4 has the number 0 itself.

### Implementation mistakes

> [!MISTAKE] Using the plain XOR of the heap sizes
> Without the remainder, the example prints `first first first` instead of `first first second` (verified). `4 ^ 4 ^ 4` is 4, but no player can take a heap of 4 at once.

- **Modulo 3 instead of 4.** The example prints `first second first` (verified). There are three moves, but four different numbers.
- **`reached` with only three places.** The number 3 occurs, and the program stops with an `ArrayIndexOutOfBoundsException` for index 3 (verified).
- **No check for small heaps.** In the table, `size - take` must not be negative, so `take <= size` is needed.
- **Not starting again from 0 for each game.** The rest of the last game changes the next answer.

## 12. Pattern recognition

**The pattern:** independent heaps with a small set of moves. The Grundy numbers repeat, and XOR combines them.

**Signals in the problem statement:**

- Several heaps, and a move changes one of them.
- The number of sticks per move has a fixed upper limit.
- The heaps are huge, so the answer must come from a remainder.

**Related problems in this list:**

- [[cses-nim-game-i|Nim Game I]]: no limit per move; Grundy numbers and the proof for XOR.
- [[cses-stick-game|Stick Game]]: one heap with any set of moves.
- [[cses-stair-game|Stair Game]]: again a move that seems to help the losing player, but can be answered.
- [[cses-grundy-s-game|Grundy's Game]]: Grundy numbers without a nice period.
- [[cses-another-game|Another Game]]: a move touches several heaps, so this tool does not work.

**Takeaway:** compute the first Grundy numbers by hand. A fixed limit per move makes them repeat.

## 13. 60-second revision card

**Key insight:** with at most three sticks per move, a heap of x sticks plays like a Nim heap of x mod 4 sticks.

**Invariant:** the winner always hands over heaps whose remainders have the XOR 0.

**Complexity:** O(number of heaps) time, O(1) space.

**Code skeleton:**

```java title="Nim Game II with remainders"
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
            for (int n = read(in); n > 0; n--) xor ^= read(in) % 4;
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

- Remainder by 4, not by 3.
- XOR of the remainders, not their sum.
- The plain XOR of the sizes belongs to a different game.
- Start each game from 0.

**What to say in one breath:** "From x, I reach the three other remainders by 4, so the smallest missing number is x mod 4. The heaps are independent, so I take the XOR of the remainders. If it's 0, the second player wins."
