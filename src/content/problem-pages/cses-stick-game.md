---
problemId: cses-stick-game
title: Stick Game
source: cses
sourceUrl: https://cses.fi/problemset/task/1729
difficulty: easy
patterns: [mathematics, game-theory, dynamic-programming]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Two players take turns removing sticks from one heap. A list of numbers says how many sticks may be removed in one turn. The player who removes the last stick wins. For every heap size from 1 to n, decide whether the player who starts can win, no matter how the other one plays. Print one text of n characters: `W` at place s if the first player wins with s sticks, and `L` if they lose against good play.

**Example 1** (the CSES example)

```text
Input            Output
10 3             WLWWWWLWLW
1 3 4
```

With 1, 3 or 4 sticks, the first player takes everything at once. With 2 sticks they must take 1, and the other player takes the last one. So place 2 is `L`. With 7 sticks every move helps the other player: 6, 4 or 3 sticks are left, and all three sizes are winning for the player who then moves.

**Example 2** (an extra example)

- Input: `5 3`, then `2 1 5`
- Output: `WWLWW`
- Why: with 3 sticks, the first player can leave 2 or 1. The other player then takes all of them. With 4 sticks, the first player takes 1 and leaves those 3. Notice that the moves are not sorted in the input.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6 and 1 ≤ k ≤ 100, where k is the number of allowed moves.
- 1 ≤ p_i ≤ n for every move. All moves are different, and one of them is 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Take ten coins or matches and play Example 1 against yourself for a few minutes. That helps more than thinking about code.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Fill in the answers for 1, 2, 3, … sticks by hand, for the moves 1, 3, 4. Write down why each letter is right.
3. Say in one sentence when a heap is good for the player to move, and when it is bad.
4. Turn the sentence into code. Count the steps for n = 1,000,000 and k = 100.
5. Test with n = 1, with a move that is larger than the heap, and with moves in mixed order.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not start with a large heap. Start at the end of the game. Which heap is bad for the player to move, whatever they do? Which heaps lead to it in one move?

> [!HINT] Hint 2: the kind of tool you need
> After a move, the other player is in the same kind of game with a smaller heap. So the letter of a heap depends only on letters of smaller heaps. Keep them in an array and never work them out twice.

> [!HINT] Hint 3: almost the whole plan
> Let `win[0]` be false: no stick is left, and the player to move has lost. For s from 1 to n, look at every move p with p ≤ s. If `win[s - p]` is false for one of them, set `win[s]` to true. If no such move exists, `win[s]` stays false. Print the letters for 1 to n.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `WLWWWWLWLW`
- [ ] The moves `2 1 5` with n = 5 give `WWLWW`
- [ ] With the single move 1, W and L alternate
- [ ] I can say why one good move is enough for W, but L needs a look at all moves
- [ ] My program does not crash for n = 1,000,000 and the single move 1

## 3. Interview script: understand the problem (≈3 min)

**Me:** One heap, and the last stick wins. The output is not one winner but a letter for every starting size up to n?

**Interviewer:** Yes, one text with n characters.

**Me:** "Winning" means that the first player can force a win, even if the other player makes no mistake?

**Interviewer:** Exactly. Both know the rules and see the heap.

**Me:** Then let me play the CSES example from small heaps upwards. The moves are 1, 3 and 4.

```text
0 sticks   nobody can move; the other player took the last stick   L
1 stick    take 1, the heap is empty for the other player          W
2 sticks   only "take 1" is possible, 1 stick is left (W)          L
3 sticks   take 3                                                  W
4 sticks   take 4                                                  W
5 sticks   take 3, then 2 sticks are left (L)                      W
```

**Me:** For 5 sticks, taking 4 would be a mistake: it leaves one stick, and the other player takes it. So "take as many as possible" is not the right plan. I should leave the other player a heap that is bad for them.

**Interviewer:** What does the 0 mean for you? It is not in the output.

**Me:** It's the end of the game. The player who would have to move there has lost. I need it as the starting point.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6, k ≤ 100 | n · k = 10^8 very small steps is about the most I can afford. Trying out whole games is impossible. |
| One of the moves is 1 | A player can always move while sticks are left. So the game ends only with an empty heap. |
| p_i ≤ n | A move can be larger than a small heap. I must check that. |
| All moves are different | No move is tested twice. |
| Time limit 1 s | The answer has up to a million characters. I build one text and print it once. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The last stick wins | An empty heap is losing for the player to move. |
| Both players play as well as possible | I must look for a move that wins against every reply. |
| One text without spaces | I append letters to one `StringBuilder`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The moves can come in any order | The statement does not promise a sorted list. My code does not need one. |
| Nobody may pass or take 0 sticks | Every turn makes the heap smaller, so each game ends. |

### Edge cases I will keep in mind

- The smallest input: one stick, one move.
- Only the move 1: W and L alternate.
- A move that is larger than the heap: moves 1 and 5 with few sticks.
- Moves that are not sorted: `4 2 1 3`.
- The largest input, n = 1,000,000 with 100 moves.

## 4. Think out loud: from first idea to best solution

> "A heap is good if I can leave a bad heap to the other player. That sentence is already a recursion. But it asks for the same small heaps again and again. If I go from small to large and write down each letter, every question about a smaller heap is one look into an array. That's at most n times k looks."

### Approach 1: Try every move, recursively (too slow)

#### What I say out loud

> "I write a method `wins(sticks)`. It tries each allowed move. If the other player can't win with the rest, this move is a win for me. If no move works, I lose."

#### Intuition

Two words will be used on all pages about such games, so let me define them with care.

- A **position** is everything a player needs to know when it is their turn. Here it is the number of sticks. Who moved before does not matter.
- A position is **winning** if the player to move can force a win from there. It is **losing** if the other player can force a win, whatever the player to move does.

The two are connected by one rule:

- **Winning:** *at least one* move leads to a losing position. The player makes this move, and the other player is now in trouble.
- **Losing:** *every* move leads to a winning position. This includes the case that there is no move at all.

The picture shows the positions 0 to 5 for the moves 1, 3, 4. An arrow is a move.

```mermaid title="Positions 0 to 5 for the moves 1, 3, 4"
flowchart RL
    S5["5 sticks: W"] --> S4["4 sticks: W"]
    S5 -->|"wins"| S2["2 sticks: L"]
    S5 --> S1["1 stick: W"]
    S4 --> S3["3 sticks: W"]
    S4 --> S1
    S4 -->|"wins"| S0["0 sticks: L"]
    S3 -->|"wins"| S2
    S3 -->|"wins"| S0
    S2 --> S1
    S1 -->|"wins"| S0
```

Notice that every W has an arrow to an L. The 2 has one arrow only, and it goes to a W. So 2 is an L.

#### Algorithm

1. `wins(sticks)`: for each move `take` with `take` ≤ `sticks`, ask `wins(sticks - take)`.
2. If one answer is false, return true.
3. If no answer is false, return false.
4. Call the method for 1, 2, …, n and append the letters.

#### Why it is correct

Every move makes the heap smaller, so the recursion ends. I check the rule from the end of the game upwards.

- **0 sticks:** there is no move, and the last stick was taken by the other player. The method returns false. Right.
- **More sticks:** suppose that the answers for all smaller heaps are right. If one of them is false, the player makes that move, and the other player is in a losing position. So true is right. If all of them are true, then after any move the other player is in a winning position and can force the win. So false is right.

This kind of argument, from smaller to larger, is called **induction**. It also covers "both players play optimally": a win counts only if it works against every reply.

#### Dry run

`wins(5)` for the moves 1, 3, 4.

| Call | Tries | What happened |
|---|---|---|
| `wins(5)` | take 1: `wins(4)` is true | bad, the other player would win |
| `wins(5)` | take 3: `wins(2)` is false | good, return true |
| inside `wins(4)` | 3 is true, 1 is true, 0 is false | returns true after three moves |
| inside `wins(2)` | 1 is true, the moves 3 and 4 are too large | returns false |

That is 12 calls for 5 sticks. `wins(1)` alone is called three times.

#### Java code

```java title="Approach 1: try every move, recursively (only for small heaps)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] moves = new int[k];
        for (int i = 0; i < k; i++) moves[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int sticks = 1; sticks <= n; sticks++) out.append(wins(sticks, moves) ? 'W' : 'L');
        System.out.println(out);
    }

    /** Can the player to move win with this many sticks on the heap? */
    static boolean wins(int sticks, int[] moves) {
        for (int take : moves) {
            if (take <= sticks && !wins(sticks - take, moves)) return true;     // the other player gets a losing position
        }
        return false;                                       // no move, or every move helps the other player
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential**, at most 2^s calls for a heap of s sticks. The reason: a call for s asks for smaller heaps, each at most once. If all heaps below s need at most 1, 2, 4, …, 2^(s−1) calls, then s needs at most 1 + (1 + 2 + … + 2^(s−1)) = 2^s.

I counted the calls of the whole program for the moves 1, 3, 4: 15,125 for n = 20, 801,549 for n = 30 and 39,668,759 for n = 40. For the moves 1, 2, 3 and n = 40, there were already 1,537,920,758 calls. A million sticks are out of reach.

#### Space complexity

**O(n)** for the call stack, because the heap can shrink by 1 in each call. The output text needs O(n) too, here and in all other approaches.

#### The bridge to the next approach

> "There are only n different questions: does the player to move win with s sticks? But I ask the same question millions of times. The answer never changes. So I write it down when I know it."

### Approach 2: Remember each answer

#### What I say out loud

> "I add an array `memo`. Before I work out a heap, I look whether its answer is stored. I start with 1 stick and go up. Then the answers for smaller heaps are already there when I need them."

#### Intuition

Storing the results of a recursion is called [[a11-memoization|memoization]]. `null` means "not known yet", because both true and false are real answers.

```text
wins(5) without memory: 12 calls       with memory, after 1..4: 3 calls

wins(5)                                wins(5)
  wins(4)                                wins(4) = true    stored
    wins(3) ...                          wins(2) = false   stored
    wins(1) ...
    wins(0)
  wins(2)
    wins(1) ...
```

Notice the order of the questions. If I asked for n sticks first, the recursion would go down stick by stick, up to n calls deep. I tried it with n = 1,000,000 and the single move 1: Java stopped with a `StackOverflowError` (verified). From small to large, a call is never deeper than two levels.

#### Algorithm

1. Create `memo` with n + 1 places, all `null`.
2. In `wins(sticks)`, return the stored answer if there is one.
3. Otherwise try the moves as before, store the answer, and return it.
4. Ask for 1, 2, …, n in this order.

#### Why it is correct

The rule is the same as in Approach 1. An answer is stored after it has been worked out completely, and the result for a heap size never depends on how the game got there. So a stored answer is as good as a new one.

#### Dry run

The moves 1, 3, 4. "Read" means: the answer was stored.

| Sticks | Answers that are read | Result | Calls so far |
|---|---|---|---|
| 1 | none; `wins(0)` is worked out: no move, false | true | 2 |
| 2 | 1 true | false | 4 |
| 3 | 2 false | true | 6 |
| 4 | 3 true, 1 true, 0 false | true | 10 |
| 5 | 4 true, 2 false | true | 13 |
| 6 | 5 true, 3 true, 2 false | true | 17 |
| 7 | 6 true, 4 true, 3 true | false | 21 |
| 8 | 7 false | true | 23 |
| 9 | 8 true, 6 true, 5 true | false | 27 |
| 10 | 9 false | true | 29 |

29 calls instead of 251. The text is `WLWWWWLWLW`.

#### Java code

```java title="Approach 2: remember each answer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] moves = new int[k];
        for (int i = 0; i < k; i++) moves[i] = read(in);

        Boolean[] memo = new Boolean[n + 1];                // null = not known yet
        StringBuilder out = new StringBuilder();
        for (int sticks = 1; sticks <= n; sticks++) out.append(wins(sticks, moves, memo) ? 'W' : 'L');
        System.out.println(out);
    }

    /** Can the player to move win with this many sticks on the heap? */
    static boolean wins(int sticks, int[] moves, Boolean[] memo) {
        if (memo[sticks] != null) return memo[sticks];      // solved before
        boolean result = false;
        for (int take : moves) {
            if (take <= sticks && !wins(sticks - take, moves, memo)) {
                result = true;
                break;
            }
        }
        memo[sticks] = result;
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · k)**. Each of the n + 1 heaps is worked out once and tries at most k moves. So there are at most n + n · k calls.

#### Space complexity

**O(n)** for the array of answers. The call stack stays two levels deep, because of the order 1, 2, …, n.

#### The bridge to the next approach

> "Look at the table: except for the heap with 0 sticks, every call for a smaller heap finds a stored answer. So the calls do nothing but read an array. I can read it directly, and the recursion disappears. Then nobody has to ask me about the depth of the call stack either."

### Approach 3: Fill the table from small to large (recommended)

#### What I say out loud

> "`win[s]` says whether the player to move wins with s sticks. `win[0]` is false. For each s from 1 to n, I look at the places s minus each move. If one of them is false, `win[s]` is true."

#### Intuition

Filling the answers in a loop, starting with the smallest case, is called [[a11-tabulation|tabulation]]. In a game this means: I start at the end and work backwards to longer games.

```text
sticks     0   1   2   3   4   5   6   7   8   9  10
letter     L   W   L   W   W   W   W   L   W   L   W

5 sticks       W   L       W            moves 4, 3, 1: 2 is L, so 5 is W
7 sticks               W   W       W    moves 4, 3, 1: no L, so 7 is L
```

Notice that each size looks back at the same distances: 1, 3 and 4 places to the left. The question is always the same: is there an L among them?

#### Algorithm

1. Create `win` with n + 1 places. All are false, and `win[0]` stays false.
2. For `sticks` from 1 to n, go through the moves.
3. If `take` ≤ `sticks` and `win[sticks - take]` is false, set `win[sticks]` to true and stop looking.
4. Append `W` or `L`. After the loop, print the text.

#### Why it is correct

**Invariant:** before the round for s, `win[0]` to `win[s - 1]` are right.

- **Start:** `win[0]` is false. The heap is empty, so the player to move has lost.
- **One round:** all places that are read are smaller than s, so they are right by the invariant. If one of them is a losing position, the player moves there and wins. If none is, every move hands the other player a winning position. The code sets the place to true in the first case and leaves it false in the second one.

After the last round, all n letters are right.

**The 25-second version to say to the interviewer:**

> "The empty heap is losing for the player to move. A heap is winning if one move leads to a losing heap, because then the other player has the problem. It's losing if all moves lead to winning heaps. Moves only make the heap smaller, so I fill an array from small to large, and all entries that I need are ready. That's n times k steps."

#### Dry run

Example 1. The inner loop stops at the first L.

| Sticks | Looks at | Letter | Looks so far |
|---|---|---|---|
| 1 | 1 − 1 = 0: L | W | 1 |
| 2 | 2 − 1 = 1: W; 3 and 4 are too many | L | 4 |
| 3 | 3 − 1 = 2: L | W | 5 |
| 4 | 4 − 1 = 3: W; 4 − 3 = 1: W; 4 − 4 = 0: L | W | 8 |
| 5 | 5 − 1 = 4: W; 5 − 3 = 2: L | W | 10 |
| 6 | 6 − 1 = 5: W; 6 − 3 = 3: W; 6 − 4 = 2: L | W | 13 |
| 7 | 7 − 1 = 6: W; 7 − 3 = 4: W; 7 − 4 = 3: W | L | 16 |
| 8 | 8 − 1 = 7: L | W | 17 |
| 9 | 9 − 1 = 8: W; 9 − 3 = 6: W; 9 − 4 = 5: W | L | 20 |
| 10 | 10 − 1 = 9: L | W | 21 |

#### Java code

```java title="Approach 3: fill the table from small to large (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] moves = new int[k];
        for (int i = 0; i < k; i++) moves[i] = read(in);

        boolean[] win = new boolean[n + 1];                 // win[0] = false: no stick is left, the player to move has lost
        StringBuilder out = new StringBuilder(n + 1);
        for (int sticks = 1; sticks <= n; sticks++) {
            for (int take : moves) {
                if (take <= sticks && !win[sticks - take]) {
                    win[sticks] = true;                     // one move to a losing position is enough
                    break;
                }
            }
            out.append(win[sticks] ? 'W' : 'L');
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` on a `BufferedReader` reads numbers quickly. There are at most 102 of them here, so reading is not the problem. The output is: a million single prints would be slow, so I collect the letters in a `StringBuilder`.

#### Time complexity

**O(n · k)**: n rounds with at most k looks. The limit is 10^8 looks. In practice the inner loop often stops early. For n = 1,000,000 and the moves 1 to 100, I counted 50,990,050 looks. On my laptop, the whole program took less than 0.1 seconds for every large input I tried, measured from start to end with JDK 17. This is a number from one laptop, not a promise for the judge.

#### Space complexity

**O(n)**: one `boolean` per heap size, about 1 MB, and the output text.

#### The bridge to the next approach

> "I'm done here. But let me look at the wasted work. A W with a late L tries many moves that don't help, and an L tries all of them. There is another direction: a losing heap can tell all larger heaps about itself. There are fewer losing heaps than winning ones."

### Alternative: Let each losing heap mark its winners

#### What I say out loud

> "I go through the sizes from 0 upwards. If a size has no mark, it's losing. Then every size that is one move larger is winning, and I mark these. A size with a mark is winning, and I do nothing."

#### Intuition

Approach 3 looks *back* from each heap. This one looks *forward*, and only from the losing heaps.

```text
sticks     0   1   2   3   4   5   6   7   8   9  10
L at 0         W       W   W
L at 2                 .       W   W
L at 7                                     W       W
L at 9                                             .

a dot is a mark on a size that was marked before
```

Notice that 2 is reached by the loop without a mark. No losing heap can be reached from it, so it must be losing itself.

#### Algorithm

1. Start with no marks.
2. For `sticks` from 0 to n: append the letter, unless `sticks` is 0.
3. If `sticks` has a mark, go on.
4. Otherwise mark `sticks + take` for every move, as long as it is at most n.

#### Why it is correct

When the loop comes to s, all losing sizes below s have placed their marks. So s has a mark exactly if one move leads from s to a losing size. This is the rule for a winning position.

#### Dry run

Example 1.

| Losing size | Marks | Remark |
|---|---|---|
| 0 | 1, 3, 4 | |
| 2 | 3, 5, 6 | 3 had a mark already |
| 7 | 8, 10, 11 | 11 is larger than n and is left out |
| 9 | 10, 12, 13 | 10 had a mark already, the others are left out |

All other sizes have a mark when the loop reaches them. The text is `WLWWWWLWLW`.

#### Java code

```java title="Alternative: let each losing heap mark its winners"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] moves = new int[k];
        for (int i = 0; i < k; i++) moves[i] = read(in);

        boolean[] win = new boolean[n + 1];
        StringBuilder out = new StringBuilder(n + 1);
        for (int sticks = 0; sticks <= n; sticks++) {
            if (sticks > 0) out.append(win[sticks] ? 'W' : 'L');
            if (win[sticks]) continue;                      // only a losing position tells something about larger heaps
            for (int take : moves) {
                if (sticks + take <= n) win[sticks + take] = true;
            }
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + (number of losing sizes) · k)**. One move is 1, so two neighbouring sizes can't both be losing. Therefore at most about half of all sizes are losing, and the bound is again O(n · k).

For the moves 1 to 100 there are 9,900 losing sizes up to a million, and I counted 990,100 marks instead of 50,990,050 looks. If all moves are odd, every even size is losing. Then the 100 smallest odd moves need 50,000,100 marks, which is no gain.

#### Space complexity

**O(n)**, as before.

## 5. Comparison table

n = number of sticks, k = number of moves. No approach depends on chance, so "expected" means the usual case.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Recursion | exponential in n | O(2^n) calls | O(n) call stack |
| 2. Remember each answer | O(n · k), often less by stopping early | O(n · k) | O(n) |
| 3. Table from small to large | O(n · k), often less by stopping early | O(n · k) | O(n) |
| Alternative: mark from losing heaps | O(n + losing sizes · k) | O(n · k) | O(n) |

The output text of n characters is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Recursion | It is the rule itself, easy to check | Hopeless beyond about 40 sticks | To explain the rule, or to test the others |
| 2. Remember each answer | Small change to the recursion | Crashes if the largest heap is asked first | If only some positions are needed |
| 3. Table from small to large | Two short loops, no recursion | Looks at all moves for each L | The answer in an interview |
| Alternative: mark from losing heaps | Little work if few sizes are losing | One step harder to explain | If there are very many moves |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. State the rule for winning and losing positions, fill a few letters by hand, and write the two loops.

**Is it optimal?** The output has n letters and the input k moves, so O(n + k) is a lower bound. I don't claim that O(n · k) is the best possible. With small moves, a bit trick gives O(n); see the follow-ups. For the given limits, there is no need for it.

**When another one is better in practice:** if a game has a huge number of positions and only few of them are reachable, the recursion with memory visits only those. For this problem all sizes are needed anyway.

**Where to stop:** after Approach 3. Mention the marking from losing sizes in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`win` has n + 1 places. Place 0 is the end of the game. A new `boolean` array is false everywhere, so `win[0]` is already right."

> "I test `take <= sticks` first. Java stops at the first false part of `&&`, so the index never gets negative."

> "The exclamation mark is the heart of the program: I want a position that is bad for the *other* player."

> "One such move is enough, so I leave the inner loop with `break`."

> "I append the letter in the same round. At the end I print once."

### Testing out loud

**A normal case, Example 1:** 1 is W because of 0. 2 sees only 1, which is W, so it is L. 3 sees the L at 2. 7 sees 6, 4 and 3, all W, so it is L. The program prints `WLWWWWLWLW`. Correct.

**The smallest input, `1 1` and `1`:** 1 − 1 = 0 is L, so 1 is W. It prints `W`. Correct.

**Only the move 1, `6 1` and `1`:** each size looks at its left neighbour and takes the other letter. It prints `WLWLWL`. Correct: the winner depends on whether the number of sticks is odd.

**A move larger than the heap, `5 2` and `1 5`:** for 2 and 4 sticks, the move 5 is too large and is skipped. For 5 sticks, the move 1 leads to 4, which is L. It prints `WLWLW`. Correct.

**Unsorted moves, `10 4` and `4 2 1 3`:** for 1 stick, the moves 4 and 2 are too many, then take 1 works. For 5 sticks, all four rests 1, 3, 4 and 2 are W, so 5 is L. The same happens at 10. It prints `WWWWLWWWWL`. Correct. This is why I must not stop at the first move that is too large.

**The largest input:** n = 1,000,000 with the moves 1 to 100 must have an L at every multiple of 101. The test program compares the whole text, and it matches.

**Official tests:** the site stores three of the six CSES tests, all with n = 10. All programs on this page pass them. As these are small, my own tests also compare random inputs with a separate program, and use n = 1,000,000 for all approaches but the first.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Who wins, what the output means, move 1 |
| Play small heaps | 5 min | Letters for 0 to 7, the rule in one sentence |
| Recursion and memory | 6 min | Why it repeats work, the order from small to large |
| Table | 4 min | Meaning of `win[s]`, cost n · k |
| Code | 6 min | Two loops, the check for large moves |
| Test | 5 min | Example, n = 1, unsorted moves |
| Challenges and follow-ups | 13 min | Proof of the rule, many heaps, last stick loses |
| Reserve | 3 min | |

**Where the time should go:** into the rule. If it is said precisely, the code follows in a few lines.

**If you get stuck:**

1. Play with real numbers from 0 upwards and write each letter with its reason.
2. If the letters confuse you, always say whose turn it is: "after my move, the other player has 2 sticks, and that is bad for them".
3. If you can't find the table, write the recursion and add an array for the answers. It has the same cost.

## 9. Interviewer challenges

### About the idea

#### What if the other player does not play well? Is your answer still right?

**What they are testing:** whether you know what "winning position" promises.

**How to reason:** separate the two letters. What does each one say about the replies?

**What I say:** "A W stays a W. The first player has a plan that works against every reply, so also against bad ones. An L means that the other player *can* win. If they make a mistake, the first player may still win. So the letters describe the best play of both, and that's what the task asks for."

**Nuance:** in a losing position all moves are equally bad in theory. Against a person, one would choose the move that is hardest to answer.

#### Why is one losing rest enough, but for L you need all moves?

**What they are testing:** the difference between "there is" and "for all".

**How to reason:** ask who chooses the move.

**What I say:** "The player to move chooses. So one good choice is enough for them, and the other moves don't matter. To say that they lose, I have to rule out every choice. That is why the inner loop may stop early for a W and never for an L."

**Nuance:** the letters change their role with every move. If I look two moves ahead, it reads: there is a move, so that for all replies there is a move again.

#### Couldn't you find a formula instead of a table?

**What they are testing:** whether you can judge a pattern, and don't trust it too early.

**How to reason:** look at easy sets of moves, then at one that is not regular.

**What I say:** "For the moves 1 to m there is one: s is losing exactly if it is a multiple of m + 1, because I can always fill up my opponent's move to m + 1. For any other set I know no simple formula. For the moves 1, 3, 4 the letters repeat with period 7. In general, a letter depends only on the last p letters, where p is the largest move. So the sequence must repeat at some point, but the period can be long. For 1, 8, 13, 14 I found the period 73. The table needs none of that."

**Nuance:** there are at most 2^p different windows of p letters. That gives an upper limit for the period, but it is far too large to be useful for p = 100.

### About the costs

#### 10^8 steps in one second: isn't that too close?

**What they are testing:** whether you can judge what a step costs.

**How to reason:** what is a step here, and how often does the full number occur?

**What I say:** "A step is one comparison and one read from an array of about 1 MB. These are cheap steps. And only the losing sizes look at all moves. In my counts with 100 moves it was about half of the 10^8. If I had to reduce it, I would mark from the losing sizes. At most half of the sizes are losing, because one of the moves is 1."

**Nuance:** an exotic input could come closer to the limit. I would measure it before I change anything.

## 10. Follow-up questions the interviewer might ask

**"What if the player who takes the last stick loses?"**
Then an empty heap is good for the player to move. Set `win[0] = true` and leave the rest as it is. For the moves 1, 2, 3 the letters become `LWWWLWWWLW`. O(n · k) time, O(n) space.

**"Print a winning move for each size, not only the letter."**
When the inner loop finds a losing rest, store `take` instead of true, and 0 for losing sizes. The time and the space stay the same.

**"There are several heaps, and a player chooses one of them in each turn."**
A letter per heap is not enough: two heaps with W can together be losing. One number per heap is enough, though. This is explained in [[cses-nim-game-i|Nim Game I]]. The table of these numbers costs O(n · k) time and O(n) space here.

**"What if 1 is not among the moves?"**
Then a player can be stuck with sticks left. If being stuck means losing, the same code is right: a size without a possible move stays L. For the moves 2 and 3 the text starts with `LWWWLLWWWLLW`. O(n · k) time, O(n) space.

**"All moves are at most 63. Can you avoid the factor k?"**
Keep the last 64 letters as bits of one `long`, with a 1 for each losing size. One `&` with a mask of the moves tells whether an L is in reach. That is O(n + k) time and O(1) space besides the output. I compared it with the table on 300 random move sets.

**"n is 10^18, the moves are at most 20, and I ask for one size."**
Compute letters until a window of 20 letters appears for the second time. From there on the sequence repeats, so the remainder of the division by the period gives the answer. It needs at most 2^20 windows, about a million steps and entries.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking as many sticks as possible.** With 5 sticks and the moves 1, 3, 4, taking 4 leaves one stick for the other player. Taking 3 wins.
- **Mixing up the players.** `win[s - take]` is about the other player, because it is their turn after the move.
- **Using the formula for the moves 1 to m for all sets.** For 1, 3, 4 there are losing sizes at 2, 7 and 9. They are not the multiples of one number.
- **Thinking that a letter depends on who started.** Only the heap and the player to move count.

### Implementation mistakes

> [!MISTAKE] Forgetting the exclamation mark
> With `win[sticks - take]` instead of `!win[sticks - take]`, Example 1 prints `LLLLLLLLLL` (verified). Nothing can ever become true, since the table starts with false everywhere.

- **`win[0] = true`.** Example 1 prints `LWLWWWWLWL` instead of `WLWWWWLWLW` (verified). This solves a different game, where the last stick loses.
- **No check for large moves.** Without `take <= sticks`, the program stops with an `ArrayIndexOutOfBoundsException` for index −1 (verified).
- **`<` instead of `<=`.** Then nobody may take the whole heap. Example 1 prints `LWLWWWWLWL` (verified).
- **Leaving the loop at the first move that is too large.** That is right only for sorted moves. For `5 3` and `2 1 5`, the program prints `LWWLW` instead of `WWLWW` (verified), because size 1 needs the second move.
- **Asking the recursion for the largest heap first.** With the single move 1 and a million sticks, the call stack overflows (verified).

## 12. Pattern recognition

**The pattern:** winning and losing positions, worked out backwards from the end of the game. A position is winning if one move leads to a losing one.

**Signals in the problem statement:**

- Two players move in turn, and both see everything.
- There is no luck, and the game must end.
- The question is who wins, not by how much.
- The number of positions is small enough for a table.

**Related problems in this list:**

- [[cses-nim-game-i|Nim Game I]]: several heaps, where a letter per heap is not enough.
- [[cses-nim-game-ii|Nim Game II]]: several heaps with the moves 1, 2, 3.
- [[cses-another-game|Another Game]]: a move may touch many heaps at once.
- [[cses-removal-game|Removal Game]]: the question is by how much a player wins, so each position gets a number.
- [[nc-stone-game|Stone Game]]: a game with scores and a surprising shortcut.
- [[cses-dice-combinations|Dice Combinations]]: the same look back at a fixed set of steps, but it counts instead of deciding.

**Takeaway:** start at the end of the game. Leave the other player a position from which every move is bad.

## 13. 60-second revision card

**Key insight:** a heap is winning if one move leaves a losing heap. It is losing if every move leaves a winning heap. The empty heap is losing.

**Invariant:** when the loop reaches s, all letters below s are right.

**Complexity:** O(n · k) time, O(n) space.

**Code skeleton:**

```java title="Stick Game with a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        int[] moves = new int[k];
        for (int i = 0; i < k; i++) moves[i] = read(in);
        boolean[] win = new boolean[n + 1];
        StringBuilder out = new StringBuilder();
        for (int s = 1; s <= n; s++) {
            for (int take : moves) win[s] |= take <= s && !win[s - take];
            out.append(win[s] ? 'W' : 'L');
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- `win[0]` is false.
- Look for a *losing* rest: `!win[s - take]`.
- Check `take <= s`; the moves may be unsorted.
- Go from small to large, not with a deep recursion.

**What to say in one breath:** "The player who faces the empty heap has lost. From there I go up: a size is winning if some move leads to a losing size, otherwise it's losing. I fill an array from 1 to n and look back at every move, so it takes n times k steps."
