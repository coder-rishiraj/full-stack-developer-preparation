---
problemId: cses-stair-game
title: Stair Game
source: cses
sourceUrl: https://cses.fi/problemset/task/1099
difficulty: hard
patterns: [mathematics, game-theory, bit-manipulation]
relatedLessons: [a13-and-or-xor, a13-xor-tricks, a11-memoization, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

There is a staircase with n stairs, numbered from 1 to n. Each stair holds some balls, possibly none. Two players take turns. In a turn, a player chooses a stair k that is not stair 1 and holds at least one ball. They move one or more balls from it down to stair k − 1. The player who makes the last move wins. If no move is possible at the start, the second player wins. For each of up to 200,000 separate games, print `first` if the player who starts can force a win, and `second` otherwise.

**Example 1** (the CSES example)

```text
Input            Output
3
3
0 2 1            first
4
1 1 1 1          second
2
5 3              first
```

In the third game, only stair 2 can be used. The first player moves all three balls from stair 2 to stair 1. No move is left, so they win. In the first game, the first player moves both balls from stair 2 to stair 1. Then the one ball on stair 3 needs two more moves, one for each player, and the first player makes the last one.

**Example 2** (an extra example)

- Input: one game with 3 stairs, `4 0 2`
- Output: `second`
- Why: only the balls on stair 3 can move. If the first player moves some of them to stair 2, the second player moves the same balls on to stair 1. So the second player always has an answer.

**What the problem statement guarantees**

- 1 ≤ t ≤ 2 · 10^5 games, 1 ≤ n ≤ 2 · 10^5 stairs in a game.
- 0 ≤ p_i ≤ 10^9 balls on a stair.
- The sum of all n is at most 2 · 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The game looks more complicated than it is. Playing with a few balls on paper is the fastest way to see through it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Play with balls on one stair only: first on stair 2, then on stair 3, then on stair 4. Who wins?
3. Find out which balls at the start matter for the result, and which don't.
4. Say what you would answer if the other player moves balls onto a stair that you had under control.
5. Test with one stair, with no balls at all, and with balls only on stair 3.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Put three balls on stair 3 and nothing else. Show that the second player can answer every move with the same balls. Do the balls on stair 3 matter at all, then? And those on stair 5?

> [!HINT] Hint 2: the kind of tool you need
> Look only at the stairs with even numbers. A move from such a stair takes balls out of the interesting part of the staircase. This is like removing sticks from heaps, the game Nim. There, the XOR of the heap sizes decides.

> [!HINT] Hint 3: almost the whole plan
> Take the XOR of the balls on stairs 2, 4, 6, … If it is 0, print `second`, otherwise `first`. For the proof, show that every move changes this XOR when it is 0, and that there is a move that makes it 0 when it is not. Think about both kinds of moves: from even to odd stairs, and from odd to even stairs.

**Check yourself before revealing the walkthrough**

- [ ] The example gives `first`, `second`, `first`
- [ ] A game with a single stair gives `second`, whatever lies on it
- [ ] `0 0 3` gives `second`
- [ ] I count stairs from 1, as the statement does
- [ ] I can say what happens if a player fills up an even stair

## 3. Interview script: understand the problem (≈4 min)

**Me:** In one turn I take balls from one stair only, and they all go to the next lower stair?

**Interviewer:** Yes. One stair down, not further.

**Me:** So balls never disappear. They collect on stair 1, and from there nothing moves. The game is over when all balls are on stair 1.

**Interviewer:** Right. Does it always end?

**Me:** Yes. A ball on stair k can go down k − 1 times, and every move brings at least one ball down. Let me play with all balls on one stair.

```text
only stair 2:   first moves all to stair 1, no move is left        first
only stair 3:   first moves b balls   3 -> 2
                second moves the same b balls   2 -> 1
                ... until stair 3 is empty                         second
only stair 4:   first moves all balls 4 -> 3, and now the
                other player is in the case "only stair 3"         first
```

**Me:** So stair 3 alone is bad for the player who starts, and stairs 2 and 4 alone are good. It looks as if even and odd stairs play different roles.

**Interviewer:** What about the balls on stair 1?

**Me:** They never move. I can ignore them, but I still have to read the number.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ p_i ≤ 10^9 | A game can last billions of moves. I can't play it, I need a rule for the numbers. |
| p_i can be 0 | There may be no move at the start. The statement says that the second player wins then. |
| Sum of all n ≤ 2 · 10^5 | A constant number of steps per stair is very fast. |
| n can be 1 | Then there is only stair 1, and nobody can move. |
| Time limit 1 s | About 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Balls go exactly one stair down | A ball changes between even and odd stairs with each move. |
| The player who moves last wins | The player who can't move has lost. |
| No move at the start means `second` | This fits the same rule: the first player can't move. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A move takes at least one ball | Otherwise nobody would ever have to move, and the game would not end. |
| The games are independent | Each one starts from zero. |

### Edge cases I will keep in mind

- One stair, with and without balls.
- No balls at all on several stairs.
- Balls only on odd stairs: `4 0 2`.
- Equal even stairs with empty odd ones: `0 1 0 1`.
- 10^9 balls on stair 2, and twice 10^9 on stairs 2 and 4.
- An odd last stair: `0 0 0 0 1`.

## 4. Think out loud: from first idea to best solution

> "I can try all moves, with or without memory. That works for a handful of balls. In my small games, a ball on an odd stair doesn't help: whoever moves it down gets the answer that it's moved down again. So only the even stairs count. A move from an even stair takes balls away from this part, like in Nim. So I take the XOR of the even stairs."

### Approach 1: Try all moves (too slow)

#### What I say out loud

> "I go through all stairs from 2 to n and all numbers of balls. I make the move in the array, ask whether the other player can win, and take the move back. If the other player can't win after some move, I win."

#### Intuition

A position is **winning** if some move leads to a losing position, and **losing** if every move leads to a winning one or there is no move. [[cses-stick-game|Stick Game]] explains these words in detail.

The game `0 2 1` has only a few positions. Here is what the search does:

```text
position (stairs 1 2 3)

0 2 1                        first player
  1 1 1                      moved one ball 2 -> 1
    2 0 1                    moved one ball 2 -> 1
      2 1 0                  moved one ball 3 -> 2
        3 0 0   no move: L
      2 1 0  : W
    2 0 1  : L
  1 1 1  : W                 so this first move was bad
  2 0 1                      moved both balls 2 -> 1
    ...      : L             so this first move wins
0 2 1  : W
```

Notice that `2 0 1` is searched twice. Each time, the array has to be the same as before after the search returns.

#### Algorithm

1. For each stair k from 2 to n and each number `moved` from 1 to the balls on k:
2. Move the balls to stair k − 1, ask `wins`, and undo the move.
3. If the other player can't win, return true.
4. If no move helps, return false.

#### Why it is correct

Each move brings balls down, so the recursion ends. The method tries every legal move, and it follows the definition of winning and losing. If there is no move, both loops do nothing and the result is false, as the statement wants it.

#### Dry run

The game `0 2 1`, with all calls in order.

| Call | Position | What happens |
|---|---|---|
| 1 | `0 2 1` | tries one ball from stair 2 |
| 2 | `1 1 1` | tries one ball from stair 2 |
| 3 | `2 0 1` | stair 2 is empty, tries one ball from stair 3 |
| 4 | `2 1 0` | tries one ball from stair 2 |
| 5 | `3 0 0` | no move: false. So `2 1 0` is true, `2 0 1` is false, `1 1 1` is true |
| 6 | `2 0 1` | second try from `0 2 1`: both balls from stair 2 |
| 7 | `2 1 0` | the same as call 4 |
| 8 | `3 0 0` | false. So `2 1 0` is true, `2 0 1` is false, `0 2 1` is true |

The answer is `first`.

#### Java code

```java title="Approach 1: try all moves (only for small games)"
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
            int[] balls = new int[n + 1];                   // stairs 1..n
            for (int stair = 1; stair <= n; stair++) balls[stair] = read(in);
            out.append(wins(balls) ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    /** Can the player to move win? The array is the same again when the method returns. */
    static boolean wins(int[] balls) {
        for (int stair = 2; stair < balls.length; stair++) {
            int before = balls[stair], below = balls[stair - 1];
            for (int moved = 1; moved <= before; moved++) {
                balls[stair] = before - moved;
                balls[stair - 1] = below + moved;
                boolean otherWins = wins(balls);
                balls[stair] = before;                      // undo the move
                balls[stair - 1] = below;
                if (!otherWins) return true;
            }
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential** in the number of single steps that the balls can make. The game `1 1 1 1` needs 31 calls, `9 2 2 2` needs 2,857, and `9 3 3 2` already 12,840 (counted). With billions of balls this is hopeless.

#### Space complexity

**O(d)** for the call stack, where d is the largest possible number of moves: the sum of (k − 1) · p_k over all stairs k. The array is changed in place.

#### The bridge to the next approach

> "`2 0 1` was searched twice. The same position can be reached in many ways, and its answer never changes. I can store the answers. And I can leave stair 1 out, because its balls don't matter: that makes even more positions equal."

### Approach 2: Remember each position (too slow)

#### What I say out loud

> "The key is the list of the balls on the stairs 2, 3 and so on. If I know the answer for a list, I return it. Otherwise I try all moves and store the result."

#### Intuition

This is [[a11-memoization|memoization]]. The same game as a graph, now with each position once and without stair 1:

```mermaid title="Positions of the game 0 2 1 (stairs 2 and 3) that the search visits"
flowchart LR
    A["2 1: W"] --> B["1 1: W"]
    A -->|"wins"| C["0 1: L"]
    B -->|"wins"| C
    C --> D["1 0: W"]
    D -->|"wins"| E["0 0: L"]
```

Notice the losing positions: `0 1` and `0 0`. Both have nothing on stair 2. The single ball on stair 3 doesn't save the player to move.

This program is slow, but it can help me to find a rule. For three stairs, the losing positions are exactly those with an empty stair 2. For four stairs, they are those with equal numbers on stairs 2 and 4. In my tests, I compared this for up to 3 balls per stair.

#### Algorithm

1. Read stair 1 and forget it. Put the other stairs into a list.
2. If the list is stored, return the answer.
3. For each index i and each number of balls: build the new list. The balls go to index i − 1. From index 0, which is stair 2, they leave the list.
4. If the other player can't win from the new list, the answer is true. Store it.

#### Why it is correct

The rule is the same as in Approach 1. Balls on stair 1 can't move, so the possible moves and their results depend only on the list. Two positions with the same list have the same answer.

#### Dry run

The game `0 2 1`. The key is `2 1`.

| Call | Key | What happens | Stored |
|---|---|---|---|
| 1 | `2 1` | tries `1 1` | |
| 2 | `1 1` | tries `0 1` | |
| 3 | `0 1` | tries `1 0` | |
| 4 | `1 0` | tries `0 0` | |
| 5 | `0 0` | no move | `0 0` false, then `1 0` true, `0 1` false, `1 1` true |
| 6 | `0 1` | second try from `2 1`: read from the map, false | `2 1` true |

Six calls instead of eight. The answer is `first`. For `9 3 3 2` it is 56 calls instead of 12,840.

#### Java code

```java title="Approach 2: remember each position (only for small games)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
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
            read(in);                                       // stair 1: its balls never move again
            List<Integer> upper = new ArrayList<>();        // upper.get(i) = balls on stair i + 2
            for (int stair = 2; stair <= n; stair++) upper.add(read(in));
            out.append(wins(upper, memo) ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    /** Can the player to move win? upper holds the balls of the stairs 2, 3, ... */
    static boolean wins(List<Integer> upper, Map<List<Integer>, Boolean> memo) {
        Boolean known = memo.get(upper);
        if (known != null) return known;
        boolean result = false;
        for (int i = 0; i < upper.size() && !result; i++) {
            for (int moved = 1; moved <= upper.get(i) && !result; moved++) {
                List<Integer> next = new ArrayList<>(upper);
                next.set(i, upper.get(i) - moved);
                if (i > 0) next.set(i - 1, upper.get(i - 1) + moved);   // from stair 2 they fall out of the list
                result = !wins(next, memo);
            }
        }
        memo.put(upper, result);
        return result;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential in n**. The number of ways to spread the balls over the stairs grows very fast. For six stairs with `0 5 5 5 5 5`, I counted 210,058 calls and 33,405 stored positions, for only 25 balls.

#### Space complexity

**One map entry per visited position**, plus the call stack with at most d levels, d as above.

#### The bridge to the next approach

> "Storing doesn't change that there are too many positions. But the list of losing positions tells me something. For three stairs, only stair 2 matters. For four stairs, stairs 2 and 4 must be equal. Stairs 3 and 1 never appear. And equal heaps that cancel remind me of Nim. So my guess: play Nim with the even stairs. Now I have to prove it."

### Approach 3: XOR of the even stairs (recommended)

#### What I say out loud

> "Only the stairs 2, 4, 6 and so on count. A move from an even stair makes that heap smaller, as in Nim. A move from an odd stair makes an even heap larger, but the other player can push the same balls on. So I take the XOR of the balls on the even stairs. If it's 0, the second player wins."

#### Intuition

In [[cses-nim-game-i|Nim Game I]], there are heaps of sticks, and a player removes any number from one heap. The player to move loses exactly if the XOR of all heaps is 0. The XOR (`^` in Java) has a 0 in a binary column if the number of ones there is even. So equal parts cancel each other.

Now look at the staircase from the side of the even stairs:

```text
stair          6        5        4        3        2        1
role         heap 3     .      heap 2     .      heap 1     .

move 4 -> 3:   heap 2 gets smaller, like removing sticks in Nim
move 5 -> 4:   heap 2 gets larger
     answer:   move the same balls 4 -> 3, heap 2 is as before
```

Notice that the balls on odd stairs are not in any heap. Taking balls out of a heap means moving them to an odd stair. Whoever moves them on to the next even stair gives the other player the chance to take them out again. That is always possible: an odd stair k that can be used is at least 3, so k − 1 is at least 2, and stair k − 2 exists.

#### Algorithm

For each game:

1. Start with `xor = 0`.
2. Read the balls of the stairs 1 to n. If the number of the stair is even, combine them into `xor`.
3. Print `first` if `xor` is not 0, otherwise `second`.

#### Why it is correct

Let X be the XOR of the balls on all even stairs. I show that the losing positions are exactly those with X = 0.

**1. The end fits.** If no move is possible, all stairs from 2 on are empty. So X = 0, and the player to move has lost.

**2. From X = 0, every move leads to X ≠ 0.** There are two kinds of moves.

- *From an even stair k to k − 1:* stair k is the only even stair that changes. It loses at least one ball.
- *From an odd stair k to k − 1:* stair k − 1 is the only even stair that changes. It gets at least one ball.

In both cases, exactly one number in the XOR changes, from a to some b that is not a. The new XOR is `0 ^ a ^ b` = `a ^ b`. It is not 0, since a and b are different.

**3. From X ≠ 0, some move leads to X = 0.** Take the highest 1 bit of X. An odd number of even stairs have this bit, so there is at least one, say with a balls. Let b = `a ^ X`. At the highest bit of X, a has a 1 and b has a 0, and above it they are equal. So b is smaller than a. Move a − b balls from this stair to the odd stair below it. This is legal, because the stair number is even, so at least 2. The new XOR is `X ^ a ^ b` = 0.

**Together:** the game ends after finitely many moves. A player who starts with X ≠ 0 can hand over X = 0 each time. The other player always hands back X ≠ 0, or can't move. So the player who starts with X ≠ 0 makes the last move. If the game starts with X = 0, the same holds for the second player.

Notice that the proof doesn't need a special case for heaps that grow. A growing heap changes X, and that is all that fact 2 needs.

**The 30-second version to say to the interviewer:**

> "Let X be the XOR of the even stairs. Every move changes exactly one even stair: either balls leave it, or balls arrive from the odd stair above. So if X is 0, it's not 0 after any move. If X is not 0, I take the highest bit of X and an even stair that has it. I move so many balls down that X becomes 0, exactly as in Nim. At the end everything is on stair 1 and X is 0. So the player who can always hand over X = 0 makes the last move."

#### Dry run

| Game | Stair | Balls | Even? | `xor` after it | Output |
|---|---|---|---|---|---|
| `0 2 1` | 1 | 0 | no | 0 | |
| | 2 | 2 | yes | 2 | |
| | 3 | 1 | no | 2 | first |
| `1 1 1 1` | 1 | 1 | no | 0 | |
| | 2 | 1 | yes | 1 | |
| | 3 | 1 | no | 1 | |
| | 4 | 1 | yes | 0 | second |
| `5 3` | 1 | 5 | no | 0 | |
| | 2 | 3 | yes | 3 | first |

#### Java code

```java title="Approach 3: XOR of the even stairs (recommended)"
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
            for (int stair = 1; stair <= n; stair++) {
                int balls = read(in);                       // read every number, also those of the odd stairs
                if (stair % 2 == 0) xor ^= balls;
            }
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

The call of `read` stands before the `if`. If only the even stairs were read, the numbers of the odd stairs would be taken for the next even ones. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(sum of all n + t)**: one read and at most one XOR per stair. That is at most 200,000 stairs.

#### Space complexity

**O(1)** besides the output text. The staircase is not stored.

## 5. Comparison table

n = stairs in a game, d = the largest possible number of moves, N = the sum of all n (at most 200,000). Approach 2 uses a hash map and assumes hash codes that spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all moves | exponential in d | exponential in d | O(d) call stack |
| 2. Remember each position | positions · moves · n | exponential in n | one entry per position, O(d) call stack |
| 3. XOR of the even stairs | O(N + t) | O(N + t) | O(1) |

The output text is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all moves | Follows the statement, no extra memory | Only for about ten steps of balls | To explain the rules of the search |
| 2. Remember each position | Good for finding the pattern | Too many positions for more than a few balls | To test a guess on small games |
| 3. XOR of the even stairs | One loop, any number of balls | Nobody believes it without the proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Lead to it with the three small games "only stair 2", "only stair 3" and "only stair 4". Then name Nim and prove the two directions.

**Is it optimal?** Yes. A change on one even stair can change the winner, so in the worst case essentially all of them must be read. That is about half of the input, so O(N) is a lower bound.

**When another one is better in practice:** if the rules change, for example "at most two balls per move", test your new guess with Approach 2 first.

**Where to stop:** after Approach 3.

## 7. Interview script: code it and test it

### What I say while coding

> "I count the stairs from 1, as in the statement. Then `stair % 2 == 0` is exactly the condition from my proof."

> "I read the number in every round, also for odd stairs. Otherwise the input gets out of step."

> "I don't need a special case for n = 1 or for empty stairs. The XOR stays 0, and that means `second`."

> "10^9 fits into `int`, and a XOR of such numbers stays below 2^30."

### Testing out loud

**A normal case, the CSES example:** `0 2 1` gives 2, so `first`. `1 1 1 1` gives 1 ^ 1 = 0, so `second`. `5 3` gives 3, so `first`. Correct.

**One stair, `7` or `0`:** no even stair, the XOR is 0. It prints `second`. Correct, nobody can move.

**No balls, `0 0 0`:** the XOR is 0, so `second`. Correct, as the statement says.

**Balls only on odd stairs, `4 0 2`:** stair 2 holds 0. It prints `second`. Correct, the second player pushes the balls on. The same for `0 0 0 0 1`, where the ball is on stair 5 and needs four moves.

**Equal even stairs, `0 1 0 1`:** 1, then 0, so `second`. The ball on stair 2 needs one move and the ball on stair 4 needs three, together four moves. Correct.

**Large numbers:** 10^9 on stair 2 gives `first`. 10^9 on the stairs 2 and 4 gives 0 and `second`. Correct.

**Official tests:** the site stores two of the seven CSES tests: the example, and one game with a single stair. All programs on this page pass both. That is little, so my own tests compare all approaches with a separate table over all positions of small games. The recommended program also runs on staircases with up to 200,000 stairs, on which the even stairs come in equal pairs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One stair down, last move wins, stair 1 |
| Play small games | 8 min | Only stair 2, only stair 3, only stair 4 |
| Slow search | 5 min | Positions, what could be stored |
| The idea | 6 min | Even stairs as heaps, odd stairs as "taken out" |
| Proof | 8 min | Two kinds of moves, the winning move |
| Code and test | 5 min | Counting from 1, empty stairs |
| Challenges and follow-ups | 7 min | Growing heaps, variants |
| Reserve | 2 min | |

**Where the time should go:** into the small games. The step "stair 3 alone is lost" opens the whole problem.

**If you get stuck:**

1. Put all balls on one stair and find the winner for stairs 2, 3, 4 and 5.
2. Ask for each move of the other player: can I take it back or push it on?
3. If you don't see Nim, take two heaps on stairs 2 and 4 with nothing else. Equal heaps can be copied. That leads to XOR.

## 9. Interviewer challenges

### About the idea and the proof

#### In Nim, heaps never grow. Here a player can fill up an even stair. Why is your XOR rule still right?

**What they are testing:** the central step of the proof.

**How to reason:** see it first as a strategy, then as a statement about the XOR.

**What I say:** "If the losing player moves balls from stair 5 to stair 4, I move the same balls from 4 to 3. The even stairs are as before. The balls never come back up, so this can't go on for ever. In the proof it's even shorter: a growing heap changes the XOR from 0 to something else, and from there the usual Nim move exists."

**Nuance:** the usual Nim move is not always the same as pushing the same balls on. Both lead back to XOR 0, so both win.

#### Why the even stairs and not the odd ones?

**What they are testing:** whether you connect the rule with the end of the staircase.

**How to reason:** where do balls stop moving?

**What I say:** "The balls stop at stair 1. A ball there is worth nothing. A ball on stair 2 is one move away from the end, and one on stair 3 is two moves away. What counts is the distance to the end: stairs with an odd distance are the heaps. As the end is stair 1, these are the even stairs."

**Nuance:** if the balls could also leave stair 1, for example to the floor, the odd stairs would be the heaps. Counting from the wrong end is a common mistake.

#### Show me a winning move for `3 1 2 3`.

**What they are testing:** whether you can use the proof.

**How to reason:** XOR of stairs 2 and 4, highest bit, new number of balls.

**What I say:** "Stairs 2 and 4 hold 1 and 3. The XOR is 2. Stair 4 has this bit. `3 ^ 2` is 1, so I leave one ball there and move two balls to stair 3. Now stairs 2 and 4 both hold 1."

**Nuance:** there can be other winning moves. Here, moving both balls from stair 3 to stair 2 also makes the even stairs equal, 3 and 3.

## 10. Follow-up questions the interviewer might ask

**"What if exactly one ball is moved in each turn?"**
Then no decision matters. A ball on stair k makes k − 1 moves in any case. The first player wins exactly if the sum of (k − 1) · p_k is odd, so if the total number of balls on even stairs is odd. O(n) time, O(1) space.

**"What if balls may also be removed from stair 1?"**
The end is then one step below stair 1. Now the odd stairs have an odd distance to the end. Take the XOR of the odd stairs instead. O(n) time, O(1) space.

**"The player who makes the last move loses."**
As in Nim, little changes. If an even stair holds at least two balls, the winner is the same as before. If all even stairs hold 0 or 1 balls, the first player wins exactly if the number of balls on them is even. I checked this with a search over all games with four stairs and up to 3 balls each, not with a proof. O(n) time, O(1) space.

**"The number of balls on single stairs changes, and I ask after each change."**
Keep the XOR. For a change from x to y on an even stair, compute `xor ^ x ^ y`. Changes on odd stairs do nothing. O(1) per change, O(n) space for the current numbers.

**"Print a winning move."**
Store the balls. Find an even stair with `(a ^ X) < a` and move `a - (a ^ X)` balls down. O(n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the XOR of all stairs.** The CSES example still comes out right, by luck (verified). But `4 0 2` gives `first` instead of `second` (verified).
- **Thinking that balls on odd stairs help somebody.** Every move with them can be answered with the same balls.
- **Using the number of balls on even stairs, odd or even.** For `0 2 1`, this prints `second` instead of `first` (verified). It would be right only if one ball moved per turn.
- **Forgetting the moves from odd to even stairs in the proof.** They are the difference to Nim, and an interviewer will ask about them.

### Implementation mistakes

> [!MISTAKE] Counting the stairs from 0
> A loop from 0 to n − 1 with `stair % 2 == 0` takes the stairs 1, 3, 5 of the statement. The CSES example prints `first second first`, which is right by luck (verified). But a single stair with 7 balls gives `first` instead of `second` (verified). Always test `7` or `0 0 3` too.

- **Reading only the even stairs.** Then the input gets out of step. The example prints `second first second` (verified).
- **`|=` instead of `^=`.** The example prints `first first first` (verified), since equal stairs can't cancel.
- **Forgetting to undo a move in the search.** If stair k − 1 doesn't get its old number back, balls appear from nowhere. On the example, the recursion didn't end and the call stack overflowed (verified).
- **A special case for "no move".** It isn't needed, and it's easy to get wrong: balls on stair 1 don't count as a possible move.

## 12. Pattern recognition

**The pattern:** a hidden Nim game. Some parts of the position count, the others can always be answered. This game is often called staircase Nim.

**Signals in the problem statement:**

- Things move step by step along a line towards an end.
- Any number of them may move in one turn.
- A move can be continued by the other player with the same things.
- The numbers are too large for a search, and the output is only the winner.

**Related problems in this list:**

- [[cses-nim-game-i|Nim Game I]]: the game that is hidden here, with the proof for XOR.
- [[cses-nim-game-ii|Nim Game II]]: another game in which a number may grow and is brought back.
- [[cses-stick-game|Stick Game]]: winning and losing positions from the beginning.
- [[cses-grundy-s-game|Grundy's Game]]: a game with heaps that needs a table.
- [[cses-another-game|Another Game]]: a game that looks like Nim, but isn't.

**Takeaway:** look for moves that the other player can always answer. What is left after ignoring them is often Nim.

## 13. 60-second revision card

**Key insight:** each move changes exactly one even stair. So the game is Nim with the even stairs as heaps, and odd stairs don't matter.

**Invariant:** the winner always hands over a staircase whose even stairs have the XOR 0.

**Complexity:** O(number of stairs) time, O(1) space.

**Code skeleton:**

```java title="Stair Game with the even stairs"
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
            int n = read(in), xor = 0;
            for (int stair = 1; stair <= n; stair++) {
                int balls = read(in);
                if (stair % 2 == 0) xor ^= balls;
            }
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

- Stairs count from 1; the even ones are 2, 4, 6, …
- Read the odd stairs too, but don't use them.
- XOR 0 means `second`, also if there is no move at all.
- The CSES example does not detect the odd/even mistake.

**What to say in one breath:** "Balls on odd stairs can always be pushed on by the other player, so they don't matter. Taking balls from an even stair is a Nim move. So I take the XOR of the stairs 2, 4, 6 and so on, and the first player wins exactly if it's not 0."
