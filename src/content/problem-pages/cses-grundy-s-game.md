---
problemId: cses-grundy-s-game
title: Grundy's Game
source: cses
sourceUrl: https://cses.fi/problemset/task/2207
difficulty: medium
patterns: [mathematics, game-theory, grundy-numbers, dynamic-programming]
relatedLessons: [a13-xor-tricks, a11-tabulation, a11-1d-dp, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There is one heap of n coins and two players who take turns. In a turn, a player picks any heap on the table and divides it into two heaps. Both parts must have at least one coin, and they must have different sizes. The player who makes the last move wins. For each given n, print `first` if the player who starts can force a win, and `second` if the other player can.

**Example 1** (the CSES example)

```text
Input     Output
3
6         first
7         second
8         first
```

With 6 coins, the first player divides into 2 and 4. The heap of 2 is dead, because 1 + 1 has equal parts. The heap of 4 can only become 1 + 3, and then the 3 becomes 1 + 2. So two more moves follow, and the first player makes the last one.

**Example 2** (an extra example)

- Input: `4`, then `3`, `4`, `5`, `13`
- Output: `first`, `second`, `first`, `first`
- Why: 3 coins allow exactly one move, 1 + 2. With 4 coins, exactly two moves will be made, as we saw above. With 5 coins, the first player leaves 1 + 4, and the other player is stuck with those 4. For 13 coins, there are too many games to try by hand.

**What the problem statement guarantees**

- 1 ≤ t ≤ 10^5, where t is the number of tests.
- 1 ≤ n ≤ 10^6 in each test.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Take eight coins and play a few games first. Watch how the table fills with more and more heaps.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Find the winner for n = 1 to 8 by hand.
3. Put a heap of 3 and a heap of 5 on the table. Who wins? Then try two heaps of 3. Both heaps are good for the player to move when they are alone. Why are the results different?
4. Write a program that is right for small n, even if it is slow.
5. Print all n for which the second player wins, as far as your program gets. Look at the list.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After a division, the two heaps have nothing to do with each other. Is there a way to describe each heap by one number, so that you never have to look at whole tables of heaps?

> [!HINT] Hint 2: the kind of tool you need
> This number exists. It is called the Grundy number. For a heap, collect the numbers of all possible results of one move, and take the smallest whole number 0, 1, 2, … that is missing. Two heaps on the table count as the XOR of their numbers. A total of 0 is bad for the player to move.

> [!HINT] Hint 3: almost the whole plan
> Fill an array from small to large: `grundy[size]` is the smallest value that does not appear among `grundy[a] ^ grundy[size - a]` for a < size − a. This is too slow for a million, but fast for a few thousand. Print the sizes with the value 0. They stop early. Compute a small table, and answer `first` for everything above it. Be honest that this last step comes from a computer check, not from a proof.

**Check yourself before revealing the walkthrough**

- [ ] 6, 7, 8 give first, second, first
- [ ] 1 and 2 give second, because there is no move at all
- [ ] 13 gives first
- [ ] 1222 gives second, and 1223 gives first
- [ ] I can say which part of my solution is proved and which part was only computed

## 3. Interview script: understand the problem (≈4 min)

**Me:** A move divides one heap into two parts of different sizes. After a few moves, there are many heaps, and I may choose any of them?

**Interviewer:** Yes. Each move adds one heap.

**Me:** So heaps of 1 and 2 coins are dead. One coin can't be divided, and two coins would give equal parts. A player who sees only such heaps can't move, and the other player made the last move.

**Interviewer:** Right.

**Me:** Let me play small heaps, from the end of the game backwards.

```text
n   possible moves        what the other player gets            winner
1   none                                                         second
2   none                                                         second
3   1+2                   only dead heaps                        first
4   1+3                   a 3, which is good for them            second
5   1+4, 2+3              1+4 leaves only a 4: bad for them      first
6   1+5, 2+4              2+4 leaves only a 4: bad for them      first
```

**Me:** So far one of the two parts was always dead, and that made it easy. With 8 coins I could leave 3 + 5, two heaps that are both alive. Then knowing "3 is good" and "5 is good" doesn't tell me who wins with both.

**Interviewer:** That is the heart of the problem.

**Me:** And the sizes: a million coins, and 100,000 questions. So each question must be a look into a table, or nearly that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | Each size has up to n/2 divisions. Looking at all of them for all sizes is about n²/4 = 2.5 · 10^11 steps. Too slow. |
| 1 ≤ t ≤ 10^5 | The work for a table must be done once, not once per test. |
| The parts must have different sizes | 2 coins are dead, and an even heap has one division less. |
| Time limit 1 s | About 10^8 simple steps, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A player chooses any heap on the table | Several heaps form one game. I need a rule for combining them. |
| The last move wins | No move left means: the player to move has lost. |
| Both play optimally | "Wins" means: can force a win against every reply. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same n can appear several times | The statement doesn't forbid it. With a table, it costs nothing. |
| An answer may rely on a computer check | The judge can't see the reason. In an interview I say it openly, and I ask whether that is fine. |

### Edge cases I will keep in mind

- n = 1 and n = 2: no move at all.
- n = 3: exactly one move.
- n = 4: the smallest heap where a move exists and the first player still loses.
- n = 1222 and n = 1223: the last losing size that I know, and its neighbour.
- The sizes 2000 and 2001, where my table ends.
- n = 1,000,000.

## 4. Think out loud: from first idea to best solution

> "I can search through all games, but the number of tables of heaps explodes. The two parts of a heap don't influence each other, so I'd like one number per heap and a rule to combine two numbers. That gives a table with one entry per size. Filling it needs quadratic time, which is still too much for a million. Then I'll look at the results and see whether large sizes behave in a regular way."

### Approach 1: Play out every game (too slow)

#### What I say out loud

> "I store how many heaps of each size are on the table. The player to move tries every division of every heap. If one of them leaves the other player in a losing position, the player to move wins."

#### Intuition

I use the words from [[cses-stick-game|Stick Game]]. A **position** is everything that a player sees when it is their turn: here, the collection of heaps.

- A position is **winning** if at least one move leads to a losing position.
- A position is **losing** if every move leads to a winning position, or if there is no move.

Here is the search for 7 coins. Dead heaps of 1 and 2 coins are left out of the names. An arrow marked "wins" goes to a losing position. For 6 coins, the picture shows only the winning move.

```mermaid title="All first moves with 7 coins, and the best replies"
flowchart TD
    A["7: L"] -->|"1 + 6"| B["6: W"]
    A -->|"2 + 5"| C["5: W"]
    A -->|"3 + 4"| D["3 and 4: W"]
    B -->|"wins: 2 + 4"| E["4: L"]
    C -->|"wins: 1 + 4"| E
    D -->|"wins: 3 becomes 1 + 2"| E
    E -->|"1 + 3"| F["3: W"]
    F -->|"wins: 1 + 2"| G["only dead heaps: L"]
```

Notice that all three first moves allow a reply that leaves one living heap of 4. From there, exactly two moves follow, and the second player makes the last one. So 7 is losing.

#### Algorithm

1. `heaps[s]` counts the heaps with s coins. At the start, `heaps[n] = 1`.
2. For each size s ≥ 3 that is on the table, try all parts `small` and `s - small` with `small < s - small`.
3. Make the move, ask the same question for the other player, and undo the move.
4. If the other player can't win after some move, return true. If no move works, return false.

#### Why it is correct

Each move adds one heap, and n coins can't form more than n heaps. So every game ends, and so does the recursion. The method follows the rule for winning and losing positions word by word. If the answers for all following positions are right, then this one is right too. Positions without a move are right because the loop finds nothing and returns false.

It is enough to divide one heap of each size, because equal heaps are interchangeable.

#### Dry run

`n = 7`. Dead heaps are left out. The search makes 17 calls in total; these are the decisions.

| Position | Move that is tried | Result for the other player | What happened |
|---|---|---|---|
| 7 | 1 + 6 | 6: winning | bad move, undo it |
| → 6 | 1 + 5 | 5: winning | undo, try the next one |
| → 6 | 2 + 4 | 4: losing | so 6 is winning |
| 7 | 2 + 5 | 5: winning, by 1 + 4 | bad move, undo it |
| 7 | 3 + 4 | 3 and 4: winning, by 3 = 1 + 2 | bad move, undo it |
| 7 | none is left | | 7 is losing, print `second` |

The position "only a 4 is alive" is searched again under each of the three first moves.

#### Java code

```java title="Approach 1: play out every game (only for small heaps)"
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
            int[] heaps = new int[n + 1];                   // heaps[s] = how many heaps have s coins
            heaps[n] = 1;
            out.append(wins(heaps) ? "first" : "second").append('\n');
        }
        System.out.print(out);
    }

    /** Can the player to move win from this collection of heaps? */
    static boolean wins(int[] heaps) {
        for (int size = 3; size < heaps.length; size++) {   // heaps of 1 or 2 coins can't be divided
            if (heaps[size] == 0) continue;
            for (int small = 1; small < size - small; small++) {
                move(heaps, size, small, 1);
                boolean otherWins = wins(heaps);
                move(heaps, size, small, -1);               // undo
                if (!otherWins) return true;
            }
        }
        return false;                                       // no move, or every move helps the other player
    }

    /** direction 1: divide a heap into small and size - small. direction -1: put it together again. */
    static void move(int[] heaps, int size, int small, int direction) {
        heaps[size] -= direction;
        heaps[small] += direction;
        heaps[size - small] += direction;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in n.** A position with several living heaps has many moves, and a game can have up to n − 2 moves. I counted the calls:

| n | 7 | 10 | 15 | 20 | 23 |
|---|---|---|---|---|---|
| Calls | 17 | 99 | 4,698 | 1,091,157 | 25,141,533 |

So already n = 30 is hopeless with this program.

#### Space complexity

**O(n)**: one shared array of counters, and at most n nested calls with a few variables each.

#### The bridge to the next approach

> "I could store the result for each collection of heaps. But there are too many collections: my program found 239 for 20 coins and 56,950 for 50 coins. And most of them are made of parts that don't influence each other. So the real question is: what must I know about ONE heap, so that I can combine it with others?"

### Approach 2: One Grundy number per heap size (too slow)

#### What I say out loud

> "Winning or losing is not enough information about a heap. I use its Grundy number: the smallest value that I can't reach in one move. For several heaps, I take the XOR of the numbers. The player to move loses exactly if the result is 0. Dividing a heap gives two heaps, so the value of a move is the XOR of the two parts."

#### Intuition

**Why W and L are not enough.** The heaps 3, 5 and 8 are all winning when they are alone. But look at pairs:

```text
3 and 3    one move is possible in each heap      losing for the mover
3 and 5    turn 5 into 2+3; 3 and 3 are left      winning for the mover
5 and 8    the search says                        losing for the mover
```

So "winning" comes in different kinds, and I need a number to tell them apart.

**The number.** It is taught in detail on [[cses-nim-game-i|Nim Game I]]. Here is a short reminder:

- A heap without a move has the **Grundy number** 0.
- Any other heap gets the smallest number from 0, 1, 2, … that is *not* among the values of its moves. This "smallest missing number" is called **mex** (minimum excluded value).
- Several heaps together have the value of all their numbers combined by **XOR** (`^` in Java). XOR compares two numbers bit by bit and writes a 1 where they differ. So equal numbers give 0. See [[a13-xor-tricks|XOR tricks]]. That this rule works for all games made of independent parts is called the **Sprague–Grundy theorem**.

Here a move replaces one heap by two. So the value of the move is `grundy[a] ^ grundy[b]`.

```text
size 8        parts   1+7        2+6        3+5
              values  0 ^ 0 = 0  0 ^ 1 = 1  1 ^ 2 = 3
              reachable: 0, 1, 3      smallest missing: 2
              grundy[8] = 2

size 13       parts   1+12  2+11  3+10  4+9  5+8  6+7
              values    1     2     1    1    0    1
              reachable: 0, 1, 2      smallest missing: 3
              grundy[13] = 3
```

Notice the 0 for 13 = 5 + 8. Both parts have the number 2. That is the only winning first move with 13 coins, and it leaves two heaps that look good, each for itself.

#### Algorithm

1. Read all tests and find the largest n.
2. For each size from 1 to the largest n, go through all parts with `small < size - small`. Mark the value `grundy[small] ^ grundy[size - small]` as reachable.
3. Count up from 0 until a value has no mark. Store it as `grundy[size]`.
4. For each test, print `first` if `grundy[n]` is not 0, otherwise `second`.

One detail saves work: the marks need not be erased. `seenFor[v]` stores the last size that reached v. A mark counts only if it is equal to the current size.

#### Why it is correct

**Claim:** a collection of heaps is losing for the player to move exactly if the XOR X of all Grundy numbers is 0.

The proof goes from the end of the game to the beginning. Assume that the claim is right for all collections that come later. (If no move is left, all numbers are 0, so X = 0, and the position is losing. Right.)

- **X = 0: every move leads to a value that is not 0.** A move takes a heap with the number g and replaces it by parts with the combined value w. Since g is a value that no move can reach, w ≠ g. The other heaps are unchanged, so the new XOR is 0 ^ g ^ w. This is not 0, as g and w differ. The other player gets a winning position. So X = 0 is losing.
- **X ≠ 0: some move leads to 0.** Look at the highest 1 bit of X. Some heap has a 1 at this place in its number g. Then g ^ X is smaller than g, because this bit becomes 0, and only lower bits change besides it. g is the *smallest* unreachable value, so every smaller value can be reached, and g ^ X as well. After this move, the XOR is X ^ g ^ (g ^ X) = 0. The other player gets a losing position. So X ≠ 0 is winning.

For the question we start with one heap, so X is `grundy[n]`. The table is filled from small to large, and both parts are smaller than the whole. So all needed numbers are ready.

#### Dry run

Example 1 needs the sizes up to 8.

| Size | Parts and values | Smallest missing = number | Winner |
|---|---|---|---|
| 1, 2 | none | 0 | second |
| 3 | 1+2: 0 | 1 | first |
| 4 | 1+3: 0^1 = 1 | 0 | second |
| 5 | 1+4: 0, 2+3: 1 | 2 | first |
| 6 | 1+5: 2, 2+4: 0 | 1 | first |
| 7 | 1+6: 1, 2+5: 2, 3+4: 1 | 0 | second |
| 8 | 1+7: 0, 2+6: 1, 3+5: 1^2 = 3 | 2 | first |

The answers for 6, 7, 8 are `first`, `second`, `first`.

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
        int[] n = new int[t];
        int largest = 0;
        for (int i = 0; i < t; i++) {
            n[i] = read(in);
            largest = Math.max(largest, n[i]);
        }

        int[] grundy = grundyNumbers(largest);
        StringBuilder out = new StringBuilder();
        for (int size : n) out.append(grundy[size] != 0 ? "first" : "second").append('\n');
        System.out.print(out);
    }

    /** The Grundy number of every heap size from 1 to limit. */
    static int[] grundyNumbers(int limit) {
        int[] grundy = new int[limit + 1];
        int[] seenFor = new int[2 * limit + 2];             // seenFor[v] = last size that could reach the value v
        for (int size = 1; size <= limit; size++) {
            for (int small = 1; small < size - small; small++) {
                seenFor[grundy[small] ^ grundy[size - small]] = size;
            }
            int value = 0;
            while (seenFor[value] == size) value++;         // the smallest value that is missing
            grundy[size] = value;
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

**O(N² + t)**, where N is the largest n. Size s has at most s/2 divisions, so that is about N²/4 in total. The search for the missing value visits only marked values, so it is not longer than the loop before it, apart from one step.

For N = 1,000,000, that is 2.5 · 10^11 steps, or about 40 minutes at a rough 10^8 steps per second. The real loop is faster than this rough guide: N = 50,000 took 0.7 seconds on my laptop. Scaled up by 20² = 400, a million would still need more than four minutes. I did not run that.

#### Space complexity

**O(N + t)**: the numbers, the marks and the stored tests. The values stay below N, so an XOR of two of them stays below 2N, and the array of marks is large enough.

#### The bridge to the next approach

> "The table is right, but quadratic. I need only one thing from it: is the number 0 or not? When is it 0? If no division has two parts with equal numbers. A heap of 13 has 6 divisions, a heap of 10,000 has 4,999 of them. For the number to be 0, *all* of them must miss. That gets harder and harder. So I expect few losing sizes among large n. Let me print them."

### Approach 3: Small table, always first above it (recommended)

#### What I say out loud

> "I print the losing sizes up to a few thousand. The last one is 1222. So I compute the table up to 2000 when the program starts, and I answer `first` for every larger heap. I want to be open about this: the table is proved, but the step 'nothing above 2000 is losing' was only checked by a program."

#### Intuition

`grundy[n]` is 0 exactly if 0 is not reachable. The value of a division is 0 exactly if both parts have the same number. So:

> n is losing exactly if every allowed division gives two parts with *different* numbers.

The Grundy numbers grow very slowly. The largest one is 50 up to size 2000, and 230 up to size 100,000. With thousands of divisions and so few different numbers, it would be a surprise if no pair were equal. That is a reason to expect few losing sizes. It is not a proof.

This is what the program prints as losing sizes, complete from 1 to 1,000,000:

```text
1 2 4 7 10 20 23 26 50 53
270 273 276 282 285 288 316 334 337 340 346 359 362 365 386 389 392
566 630 633 636 639 673 676 682 685
923 926 929 932
1222
```

Notice the gaps: 53 to 270, 392 to 566, 932 to 1222. From only the first line, one could believe that 53 is the last one. So a small experiment would have led to a wrong program. That is why the check must go up to the limit of the problem.

**How far I checked.** The table of Approach 2 up to 100,000 took about 3 seconds. A faster method, shown below as the alternative, went up to 1,000,000. Both found the same 41 losing sizes, and their tables up to 100,000 are equal.

```mermaid title="How one question is answered"
flowchart LR
    Q["question n"] --> D{"n > 2000?"}
    D -->|"yes"| F["first: rests on the computer check"]
    D -->|"no"| T{"grundy[n] = 0?"}
    T -->|"no"| W["first: proved"]
    T -->|"yes"| L["second: proved"]
```

#### Algorithm

1. Compute `grundy[1]` to `grundy[2000]`, as in Approach 2.
2. For each test: if n > 2000, print `first`.
3. Otherwise print `first` if `grundy[n]` is not 0, and `second` if it is 0.

#### Why it is correct

- **n ≤ 2000:** the table is the one from Approach 2, and the proof there applies.
- **n > 2000:** the statement limits n to 1,000,000. For each size in between, a program found a Grundy number that is not 0. So for the allowed inputs, the answer is right by a complete check of all cases. I can't derive it by a short argument, and for sizes above a million I claim nothing.

The limit 2000 leaves some space above 1222. Any limit from 1222 on would do.

**The 30-second version to say to the interviewer:**

> "Heaps on the table are independent, so each size gets a Grundy number: the smallest value that no division reaches, where a division has the XOR of its parts. Zero means that the player to move loses. The table costs n squared, which is fine for 2000 but not for a million. The losing sizes stop at 1222. I checked by program that there is no other one up to a million, so above the table the answer is always `first`. That last step is computed, not proved."

#### Dry run

The tests 6, 7, 8, 1222, 1223 and 1,000,000.

| n | n > 2000? | grundy[n] | Answer |
|---|---|---|---|
| 6 | no | 1 | first |
| 7 | no | 0 | second |
| 8 | no | 2 | first |
| 1222 | no | 0 | second |
| 1223 | no | 27 | first |
| 1,000,000 | yes | not needed | first |

#### Java code

```java title="Approach 3: small table, always first above it (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LIMIT = 2000;                          // checked by a program: no losing size from 1223 to 1,000,000

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int[] grundy = grundyNumbers(LIMIT);
        int t = read(in);
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            int n = read(in);
            boolean firstWins = n > LIMIT || grundy[n] != 0;
            out.append(firstWins ? "first" : "second").append('\n');
        }
        System.out.print(out);
    }

    /** The Grundy number of every heap size from 1 to limit. */
    static int[] grundyNumbers(int limit) {
        int[] grundy = new int[limit + 1];
        int[] seenFor = new int[2 * limit + 2];             // seenFor[v] = last size that could reach the value v
        for (int size = 1; size <= limit; size++) {
            for (int small = 1; small < size - small; small++) {
                seenFor[grundy[small] ^ grundy[size - small]] = size;
            }
            int value = 0;
            while (seenFor[value] == size) value++;         // the smallest value that is missing
            grundy[size] = value;
        }
        return grundy;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

There can be 100,000 answers, so they are collected in one `StringBuilder` and printed at once. `StreamTokenizer` reads the numbers quickly.

#### Time complexity

**O(L² + t)** with L = 2000. The table needs exactly 999,000 looks at a division, and then each test is one step. L does not grow with the input, so for this problem that is a fixed cost plus O(t). With 100,000 tests, the whole run took about 0.05 seconds on my laptop.

#### Space complexity

**O(L)** for the table and the marks, about 6000 numbers. The output needs O(t).

#### The bridge to the next approach

> "The answer to the task is complete. But how did I check a million sizes, if the plain table takes minutes? That needs a better way to compute Grundy numbers. I'd mention it only if you ask how I know the fact."

### Alternative: Look only at rare numbers, to check the fact

#### What I say out loud

> "Some Grundy numbers turn up rarely in this game. If I sort the numbers into rare and common ones in the right way, two common parts always give a rare value. So all common values of a size can be found by looking only at the few rare parts. That makes a full table up to a million possible, in some seconds."

#### Intuition

Take a number, ignore its last bit, and count the 1 bits. Call the number **rare** if this count is even, and **common** if it is odd.

```text
value    0    1    2    3    4    5    6    7    8
binary   0    1   10   11  100  101  110  111 1000
         rare rare  c    c    c    c  rare rare  c       c = common
```

XOR keeps this even/odd rule: the count of the result is even exactly if both counts are even or both are odd. That follows from the fact that two 1 bits at the same place disappear together.

| Parts | Value of the division |
|---|---|
| rare and rare | rare |
| rare and common | common |
| common and common | rare |

So every reachable *common* value has at least one rare part. And in this game, rare parts really are rare: up to 100,000 there are only 1,273 sizes with a rare number, and up to a million there was no further one. The last such size is 82,860. This is again something that I counted, not something that I can prove. But the *correctness* of the method doesn't need it, only the speed.

#### Algorithm

For each size:

1. For every smaller size with a rare number, mark the value of the division.
2. Find the smallest common value without a mark. The answer can't be larger than this.
3. Count the rare values below it that have no mark yet. Go through the normal divisions until all of them are marked, or until there are no divisions left.
4. The smallest value without a mark is the Grundy number. If it is rare, add the size to the list.

#### Why it is correct

After step 1, the marks for common values are complete, as the table above shows. So the value c from step 2 is truly unreachable, and the Grundy number is at most c. Below c, all common values are reachable. Only rare values below c are open. Step 3 either finds a division for each of them, or it has looked at all divisions. In both cases, the marks below c are complete, so the smallest missing value is right.

#### Dry run

The sizes up to 13. The rare sizes so far are 1, 2, 3, 4, 6, 7, 9, 10, 12.

| Size | Smallest common value without a mark | Rare values still open | Normal divisions looked at | Number |
|---|---|---|---|---|
| 5 | 2 | none | 0 | 2, common |
| 6 | 3 | 1 | 2, all | 1, rare |
| 7 | 3 | 0 | 3, all | 0, rare |
| 8 | 2 | none | 0 | 2, common |
| 11 | 2 | none | 0 | 2, common |
| 12 | 3 | 1 | 5, all | 1, rare |
| 13 | 3 | 0 | 5, found at 5 + 8 | 3, common |

For small sizes this saves nothing. The gain comes later, when only 1,273 of a million sizes are rare.

#### Java code

```java title="Alternative: look only at rare numbers (only for small heaps, or as a check that may take seconds)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int t = read(in);
        int[] n = new int[t];
        int largest = 0;
        for (int i = 0; i < t; i++) {
            n[i] = read(in);
            largest = Math.max(largest, n[i]);
        }

        int[] grundy = sparseGrundyNumbers(largest);
        StringBuilder out = new StringBuilder();
        for (int size : n) out.append(grundy[size] != 0 ? "first" : "second").append('\n');
        System.out.print(out);
    }

    /** A value is rare if it has an even number of 1 bits, not counting the last bit. */
    static boolean isRare(int value) {
        return Integer.bitCount(value >> 1) % 2 == 0;
    }

    /** The Grundy number of every heap size from 1 to limit, with a full look only at the rare sizes. */
    static int[] sparseGrundyNumbers(int limit) {
        int[] grundy = new int[limit + 1];
        int[] seenFor = new int[2 * limit + 2];             // seenFor[v] = last size that could reach the value v
        int[] rareSizes = new int[limit];
        int rareCount = 0;
        for (int size = 1; size <= limit; size++) {
            for (int i = 0; i < rareCount; i++) {           // every split with at least one rare part
                int part = rareSizes[i];
                if (2 * part != size) seenFor[grundy[part] ^ grundy[size - part]] = size;
            }
            int common = 2;                                 // the smallest common value that is missing
            while (isRare(common) || seenFor[common] == size) common++;

            int missing = 0;                                // rare values below it that were not reached yet
            for (int v = 0; v < common; v++) if (seenFor[v] != size) missing++;
            for (int small = 1; missing > 0 && small < size - small; small++) {
                int v = grundy[small] ^ grundy[size - small];
                if (v < common && seenFor[v] != size) {
                    seenFor[v] = size;
                    missing--;
                }
            }

            int value = 0;
            while (seenFor[value] == size) value++;
            grundy[size] = value;
            if (isRare(value)) rareSizes[rareCount++] = size;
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

**O(N · R + scans)**, where R is the number of rare sizes and "scans" is the work of step 3. In the worst case, every scan looks at all divisions, so the bound is O(N²). For N = 1,000,000 I counted 1.26 · 10^9 marks from rare parts and 3.1 · 10^9 looks in the scans, instead of 2.5 · 10^11. The run took about 9 seconds on my laptop. That is too slow for the judge, but fine for checking a fact once.

#### Space complexity

**O(N)** for the numbers, the marks and the list of rare sizes.

## 5. Comparison table

N = largest n, t = number of tests, L = 2000, R = number of rare sizes. No approach depends on chance, so "expected" means what I observed on normal input.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play out every game | exponential in n | exponential in n | O(n) |
| 2. One Grundy number per size | O(N² + t) | O(N² + t) | O(N + t) |
| 3. Small table, always first above | O(L² + t) | O(L² + t) | O(L) |
| Alternative: rare numbers | about O(N · R) plus the scans | O(N² + t) | O(N + t) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play out every game | Uses nothing but the rules | Ends at about 23 coins | To test the theory on small heaps |
| 2. One Grundy number per size | Fully proved, short | Minutes for a million | If n is at most about 50,000 |
| 3. Small table, always first above | Fast, short | Rests on a computer check; only says who wins | The answer for this problem |
| Alternative: rare numbers | Gives all numbers up to a million | Needs seconds and a clever idea | To check the fact, or if the numbers are needed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Derive the Grundy numbers first, and write the table. Then say that you would print the losing sizes. In an interview without a computer, describe this step in words: the zeros should die out, and here is how I'd check it.

**Is it optimal?** Reading t tests costs O(t), and a program must read them. The table is a fixed cost of a million steps. There is nothing worth gaining.

**When another one is better in practice:** if the game starts with several heaps, you need the numbers themselves and not only "zero or not". Then Approach 3 is wrong for large heaps, and you need Approach 2 or the alternative.

**Where to stop:** after Approach 3. Don't try to prove the fact in the interview. Say what is proved and what is computed.

## 7. Interview script: code it and test it

### What I say while coding

> "First the method for the table. `size` goes up from 1, and `small` runs while it is smaller than the other part. The strict `<` is the rule about different sizes."

> "The value of a division is the XOR of the two parts, because they are two independent heaps from now on."

> "I don't clear the marks for every size. I store for which size a value was seen last."

> "The table is computed once, before I read the tests."

> "I put the limit into a constant with a comment that says where it comes from. A reader must know that this is a checked fact and not a guess."

### Testing out loud

**A normal case, `6 7 8`:** the numbers are 1, 0 and 2. It prints `first second first`. Correct.

**n = 1 and n = 2:** the inner loop doesn't start, since 1 < 0 and 1 < 1 are false. Nothing is marked, so the number is 0. It prints `second` twice. Correct, because the first player can't move.

**n = 3:** the only division is 1 + 2 with the value 0 ^ 0 = 0. The smallest missing value is 1. It prints `first`. Correct.

**n = 4:** the only division is 1 + 3 with the value 0 ^ 1 = 1. The value 0 is missing. It prints `second`. Correct.

**n = 1222 and n = 1223:** all 610 divisions of 1222 have a value different from 0, so the number is 0: `second`. The number of 1223 is 27: `first`. Correct.

**n = 2000 and n = 2001:** the first one is still read from the table, `grundy[2000]` = 39. The second one is above the limit. Both print `first`.

**n = 1,000,000:** above the limit, `first`. The array isn't touched, so there is no index error.

**Official tests:** the site stores one of the three CSES tests for this problem. It asks for the 5,000 sizes from 1 to 5,000. Approaches 2 and 3 and the alternative pass it. Approach 1 can't finish it. For heaps up to 36, I also compared the results with a search over whole positions that knows nothing about Grundy numbers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify and play small heaps | 5 min | Dead heaps, winners for 1 to 6 |
| Plain search | 4 min | The rule for winning and losing, why it explodes |
| Grundy numbers | 12 min | Why W and L are not enough, mex, XOR, the short proof |
| Code the table | 6 min | One double loop |
| The large sizes | 5 min | Cost n², the zeros die out, how to check it |
| Test | 5 min | 1, 2, 3, 4, 8 and the limit |
| Challenges and follow-ups | 6 min | What is proved, several heaps at the start |
| Reserve | 2 min | |

**Where the time should go:** into the reason why each heap needs a number. If you know the word "Grundy number" but can't say why XOR 0 is losing, the interviewer will ask exactly that.

**If you get stuck:**

1. Look at two equal heaps, such as 3 and 3. The second player can copy every move. So two equal things cancel each other, and that is what XOR does.
2. If you don't find a fast solution for a million, write the quadratic table and say how far it gets. Then say: "I'd like to see where the zeros are." This sentence is the way to the solution.
3. If you can't remember the proof, test the rule by hand on 3 + 5: the numbers are 1 and 2, their XOR is 3, so there must be a winning move. Turning 5 into 1 + 4 leaves the value 1, which is wrong. Turning 5 into 2 + 3 leaves 3 and 3, with the value 0. That one wins.

## 9. Interviewer challenges

### About the theory

#### Why isn't it enough to store "winning" or "losing" for each heap?

**What they are testing:** whether you understand why the numbers are needed.

**How to reason:** find two pairs of winning heaps with different results.

**What I say:** "3 and 3 is losing for the player to move, because the other player copies each move. 3 and 5 is winning: divide the 5 into 2 and 3, and the other player has 3 and 3. But 3 and 5 are both winning alone. So the word 'winning' loses information. The Grundy number keeps enough of it: two heaps together are losing exactly if their numbers are equal."

**Nuance:** if one of the parts is a losing heap, W and L are enough. That's why a program that only looks for a division into two losing heaps is right up to 12 coins. It fails at 13 for the first time.

#### Why the smallest missing value? What happens if a move leads to a larger one?

**What they are testing:** the heart of the proof.

**How to reason:** ask which moves the proof needs, and which ones it only has to survive.

**What I say:** "The proof needs two things. First, from a heap with the number g, every smaller number can be reached. That lets me bring the XOR to 0. Second, g itself can't be reached. That means a player who has XOR 0 always destroys it. A move to a larger number is allowed, and it changes nothing: it still makes the XOR different from 0, so the other player can bring it back to 0."

**Nuance:** in the heap of 8, one move has the value 3, although the number is 2. In Nim such moves don't exist, because taking sticks only makes a number smaller.

### About the fact

#### How do you know that no heap above 2000 is losing?

**What they are testing:** honesty, and whether you can separate a proof from evidence.

**How to reason:** say what was checked, how, and up to where.

**What I say:** "I don't have a proof by argument. I computed the Grundy numbers of all sizes up to a million, and the last zero is at 1222. Since the problem has no larger sizes, this covers every allowed input. The table up to 100,000 was computed with the plain method as well, with the same result. For sizes above a million, I would have to run it again."

**Nuance:** the check was close at some places. 1225 coins have 612 divisions, and only one of them has equal numbers: 97 + 1128. Between 2,001 and 30,000, every size had at least 6 such divisions.

#### Couldn't you put the 41 losing sizes into the code?

**What they are testing:** judgement about code quality.

**How to reason:** compare the two versions by speed, length and risk.

**What I say:** "Yes, a set with 41 numbers gives the same answers. But one typing error in the list would be hard to see. The table is ten lines, takes about a million steps, and can be checked by reading it. The only thing I have to trust is the limit."

**Nuance:** both versions depend on the same computer check for the large sizes. The list only hides it better.

## 10. Follow-up questions the interviewer might ask

**"Which first move wins?"**
Look for a division whose parts have equal numbers. For n ≤ 2000, that is one loop over the table: O(n) time, O(L) space. For larger n you need the numbers up to n − 1, so Approach 2 or the alternative.

**"What if the game starts with several heaps?"**
The first player wins if the XOR of all Grundy numbers is not 0. Now the exact numbers matter, so "everything above 2000 is winning" doesn't help. O(N²) time with the plain table, or the alternative, and O(N) space. Example: 5 and 8 are both winning, but together they are losing.

**"What if equal parts are allowed?"**
Then every heap with at least 2 coins can be divided, so the game always ends with n heaps of one coin. Each move adds one heap, so there are exactly n − 1 moves, whatever the players do. The first player wins if n is even. O(1) time and space.

**"What if a player may also remove coins?"**
The recipe stays the same: list all moves of one heap, give each result the XOR of its parts, and take the mex. With m moves per size, that is O(N · m) time and O(N) space. For moves that only remove sticks, see [[cses-nim-game-ii|Nim Game II]].

**"What if the player who makes the last move loses?"**
The XOR rule was proved for "the last move wins", so I can't use it here. I'd go back to the search over whole positions with stored results. That is exponential in time and space. My search up to 30 coins found that the first player then loses exactly for 3, 6, 9, …, 30. That is a pattern to investigate, not a proof.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only for a division into two losing heaps.** It gives the right answers up to 12, but for 13 it says `second` instead of `first` (verified). The winning move 5 + 8 has two winning parts.
- **Believing the first list.** After 53 there is no losing size until 270. A program that stops looking at 200 would miss 31 losing sizes.
- **Selling the check as a proof.** The rule for the table is proved. The statement about large heaps was computed.
- **Using the shortcut for several heaps.** Above the table you know "not 0", but not the number.

### Implementation mistakes

> [!MISTAKE] Allowing equal parts
> With `small <= size - small`, the example 6, 7, 8 still gives `first second first`. But 2 gives `first` instead of `second` (verified), and 1,009 of the sizes up to 2000 are wrong. Always test n = 2.

- **Adding the two numbers instead of using XOR.** Again the example is right, and 13 is the first wrong size (verified): 5 + 8 gives 2 + 2 = 4 instead of 0.
- **Taking the largest reachable value plus 1.** 4 and 7 come out as `first` (verified). For 4, only the value 1 is reachable, so the smallest missing value is 0, not 2.
- **Marks that are never reset.** If a value counts as seen because an earlier size reached it, 4 and 7 come out as `first` (verified).
- **A table that is too short.** With the limit 1000, the only wrong answer is for 1222 (verified). A few random tests wouldn't find that.
- **Computing the table for each test.** 100,000 tests times a million steps are 10^11 steps.

## 12. Pattern recognition

**The pattern:** a game that falls apart into independent games. Give each part a Grundy number (mex over all moves), and combine the parts with XOR.

**Signals in the problem statement:**

- Two players, the same moves for both, no chance and no hidden information.
- The player who can't move loses.
- A move divides something into parts, or there are several heaps at the start.
- The limits are far too large for the direct table. Then print small results and look for a pattern.

**Related problems in this list:**

- [[cses-stick-game|Stick Game]]: winning and losing positions with one heap, where no numbers are needed.
- [[cses-nim-game-i|Nim Game I]]: why XOR decides a game with several heaps.
- [[cses-nim-game-ii|Nim Game II]]: Grundy numbers with a pattern that can be proved.
- [[cses-stair-game|Stair Game]]: a game that turns out to be Nim in disguise.
- [[cses-another-game|Another Game]]: several heaps, but a different and simpler rule for the winner.

**Takeaway:** independent parts need one number each, not a search over all combinations. And a pattern found by a computer is useful, as long as you say how far it was checked.

## 13. 60-second revision card

**Key insight:** after a division, two independent heaps remain. The value of the move is the XOR of their Grundy numbers. A size is losing exactly if no division has two equal numbers, and this happens for the last time at 1222.

**Invariant:** when size s is computed, `grundy[1]` to `grundy[s - 1]` are final, and `seenFor[v] == s` means that a division of s has the value v.

**Complexity:** O(L² + t) time with L = 2000, O(L) space.

**Code skeleton:**

```java title="Grundy's Game with a small table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        final int limit = 2000;                             // no losing size was found from 1223 to 1,000,000
        int[] grundy = new int[limit + 1], seenFor = new int[2 * limit + 2];
        for (int size = 1; size <= limit; size++) {
            for (int a = 1; a < size - a; a++) seenFor[grundy[a] ^ grundy[size - a]] = size;
            while (seenFor[grundy[size]] == size) grundy[size]++;
        }
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = read(in); t > 0; t--) {
            int n = read(in);
            out.append(n > limit || grundy[n] != 0 ? "first" : "second").append('\n');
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

- The parts must differ: `a < size - a`. Test n = 2.
- XOR, not sum.
- The smallest missing value, not the largest one plus 1.
- "First above 2000" is a computed fact. It says nothing about the numbers themselves.

**What to say in one breath:** "Heaps are independent, so each size gets a Grundy number: the smallest value that no division reaches, with XOR for the two parts. Zero means second wins. The table is quadratic, so I compute it up to 2000. A program showed that the last losing size up to a million is 1222, so above the table it's always first."
