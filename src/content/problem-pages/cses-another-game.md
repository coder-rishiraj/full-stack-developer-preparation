---
problemId: cses-another-game
title: Another Game
source: cses
sourceUrl: https://cses.fi/problemset/task/2208
difficulty: easy
patterns: [mathematics, game-theory, parity]
relatedLessons: [a13-and-or-xor, a13-set-bit, a11-memoization, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n heaps of coins and two players who take turns. In a turn, a player chooses one or more of the heaps that are not empty, and removes exactly one coin from each chosen heap. The player who removes the last coin wins. For each of up to 200,000 separate games, print `first` if the player who starts can force a win, and `second` otherwise.

**Example 1** (the CSES example)

```text
Input            Output
3
3
1 2 3            first
2
2 2              second
4
5 5 4 5          first
```

In the second game, the first player can take one coin, or one from each heap. After one coin, `1 2` is left. The second player takes the single coin from the first heap and leaves one heap of 2. The first player must take one coin, and the second player takes the last one. If the first player takes a coin from both heaps, `1 1` is left, and the second player takes both coins.

**Example 2** (an extra example)

- Input: one game with the heaps `1 1`
- Output: `first`
- Why: the first player takes both coins in one turn. This is allowed, because it is one coin from each of two heaps.

**What the problem statement guarantees**

- 1 ≤ t ≤ 2 · 10^5 games, 1 ≤ n ≤ 2 · 10^5 heaps in a game.
- 1 ≤ x_i ≤ 10^9 coins in a heap.
- The sum of all n is at most 2 · 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is only a few lines long. What counts is that you find the rule yourself and can say why it holds.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve games with one heap of 1, 2, 3 and 4 coins.
3. Then make a small table for two heaps with 0 to 4 coins each. Mark who wins.
4. Look at the losing places in your table and describe them in one sentence.
5. Prove your sentence. What can the player to move do, and what can they not avoid?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A chosen heap loses exactly one coin. So the size of a heap matters much less than you may think. What else about the heap changes in each move?

> [!HINT] Hint 2: the kind of tool you need
> Look at whether each heap is even or odd (its parity). In a move, exactly the chosen heaps change from even to odd or from odd to even. Which picture of even and odd heaps do you want to hand over to the other player?

> [!HINT] Hint 3: almost the whole plan
> At the end, all heaps have 0 coins, so all are even. If all heaps are even, any move makes at least one heap odd. If some heaps are odd, take one coin from every odd heap, and all are even. So the first player wins exactly if at least one heap is odd.

**Check yourself before revealing the walkthrough**

- [ ] The example gives `first`, `second`, `first`
- [ ] `1 1` gives `first`, although the number of coins is even
- [ ] I can name the winning first move for `5 5 4 5`
- [ ] I can say why a player with only even heaps can't escape
- [ ] My program reads all heaps of a game, even if it knows the answer earlier

## 3. Interview script: understand the problem (≈3 min)

**Me:** In one turn I may choose several heaps. From each of them I take one coin, not more?

**Interviewer:** Exactly one coin from each chosen heap. You must choose at least one.

**Me:** May I choose all heaps?

**Interviewer:** Yes, all that are not empty.

**Me:** So this is not the usual game with heaps, where I take many sticks from one heap. Let me try one heap first. There's no choice at all: each turn takes one coin. An odd heap is good for the first player, an even heap for the second.

**Me:** Now two heaps, `1 2`.

```text
first player's move        coins left     what follows
one from heap 1            0 2            two turns, first gets the last
one from heap 2            1 1            second takes both and wins
one from each              0 1            second takes the last coin
```

**Me:** Only the first move is good. It leaves a heap of 2. The other two moves leave something odd behind, and the second player uses it.

**Interviewer:** And if the heaps are `2 2`?

**Me:** Then each move leaves something odd: `1 2` or `1 1`. The second player wins both times. I have a suspicion that even and odd is everything that matters.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| x_i ≤ 10^9 | A game can last a billion turns. I can't play it. |
| n ≤ 2 · 10^5 | There are 2^n − 1 choices for the first move. Trying them is impossible. |
| Sum of all n ≤ 2 · 10^5 | One look at each heap is fast. |
| x_i ≥ 1 | At the start there is always a possible move. |
| Time limit 1 s | About 400,000 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Exactly one coin from each chosen heap | Each chosen heap changes between even and odd. |
| All heaps may be chosen at once | I can repair all odd heaps in a single turn. |
| At least one heap must be chosen | Nobody can pass. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If the last coins are taken together in one turn, that player wins | "The player who removes the last coin" then means the player of this turn. The first game of the example fits. |
| The games are independent | Each one starts fresh. |

### Edge cases I will keep in mind

- One heap: 1 coin, 2 coins, 10^9 coins and 999,999,999 coins.
- Two single coins: `1 1`.
- All heaps even: `2 4 6`.
- Only the last heap is odd: `2 2 3`.
- An even heap of 10^9 next to an odd one of 999,999,999.
- Several games in one input.

## 4. Think out loud: from first idea to best solution

> "A search tries all sets of heaps and all sizes. That's only for tiny games, but it shows a pattern: the losing positions are those with even heaps only. The reason is short. From all even, I must make something odd. From something odd, I can make all even in one turn. So I only look for an odd heap."

### Approach 1: Search all positions with memory (too slow)

#### What I say out loud

> "The position is the sorted list of heaps without the empty ones. For a move I choose a set of heaps. I go through all sets with a number whose bits say which heaps are chosen. If the other player can't win from the new position, I win. I store the answers in a map."

#### Intuition

A position is **winning** if some move leads to a losing position. It is **losing** if every move leads to a winning one, or if there is no move. [[cses-stick-game|Stick Game]] explains this from the beginning.

A set of heaps can be written as the bits of a number (this is called a bitmask). For the three heaps `1 2 3`, the number 5 is 101 in binary. It means: take a coin from heap 0 and from heap 2.

```mermaid title="Positions of the game 2 2 that the search visits"
flowchart LR
    A["2 2: L"] -->|"one coin"| B["1 2: W"]
    A -->|"two coins"| C["1 1: W"]
    B -->|"wins"| D["2: L"]
    D --> E["1: W"]
    C --> E
    C -->|"wins"| F["no coins: L"]
    E -->|"wins"| F
```

Notice the losing positions: `2 2`, `2` and "no coins". There is no odd number in them. The position `1 2` has other moves too, but the search stops as soon as it has found a winning one.

#### Algorithm

1. Sort the heaps and use the list as the key. If the answer is stored, return it.
2. For each number `chosen` from 1 to 2^n − 1, build the new list: heap i loses a coin if bit i of `chosen` is 1. Leave out empty heaps, and sort.
3. If the other player can't win from the new list, the answer is true.
4. If no choice helps, the answer is false. Store it.

#### Why it is correct

Starting with `chosen` = 1 excludes the empty set. All other sets are tried, and the list holds only heaps with coins, so each set is a legal move. Every move removes a coin, so the recursion ends. The rest follows the definition of winning and losing.

#### Dry run

The heaps `2 2`. The answers are stored in this order.

| Stored as number | Position | Moves that were tried | Answer |
|---|---|---|---|
| 1 | no coins | none | false |
| 2 | `1` | to no coins: false | true |
| 3 | `2` | to `1`: true | false |
| 4 | `1 2` | to `2`: false | true |
| 5 | `1 1` | to `1`, twice: true; to no coins: false | true |
| 6 | `2 2` | to `1 2`, twice: true; to `1 1`: true | false |

The answer is `second`, after 10 calls.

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
        for (int chosen = 1; chosen < 1 << heaps.size() && !result; chosen++) {
            List<Integer> next = new ArrayList<>();
            for (int i = 0; i < heaps.size(); i++) {
                int left = heaps.get(i) - (chosen >> i & 1);
                if (left > 0) next.add(left);
            }
            Collections.sort(next);
            result = !wins(next, memo);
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

**Exponential in n**, in two ways. There are up to (x_1 + 1) · … · (x_n + 1) positions, and each has up to 2^n − 1 moves. The bit trick with an `int` also needs n ≤ 30, but such an n is out of reach anyway.

I counted 32 calls for `1 2 3` and 920 calls for `5 5 4 5`. Without the map, `1 2 3` needs 124 calls, and I stopped `5 5 4 5` after about two minutes.

#### Space complexity

**One map entry per visited position**: 13 for `1 2 3` and 125 for `5 5 4 5`. The call stack is at most as deep as the number of coins.

#### The bridge to the next approach

> "The search is hopeless for large games. But I can print its results for two small heaps and look at them."

```text
                 coins in the second heap
                 0   1   2   3   4
first heap  0    L   W   L   W   L
            1    W   W   W   W   W
            2    L   W   L   W   L
            3    W   W   W   W   W
            4    L   W   L   W   L
```

> "The L stands exactly where both heaps are even. The size itself doesn't matter, only even or odd. Now I look for the reason, and I want to see whether it also holds for more heaps."

### Approach 2: Look for an odd heap (recommended)

#### What I say out loud

> "If at least one heap is odd, the first player wins. They take one coin from every odd heap, and then all heaps are even. The other player has to take at least one coin, so some heap gets odd again. At the end all heaps are 0, and 0 is even. So the player who always gets even heaps loses."

#### Intuition

Being even or odd is called the **parity** of a number. Taking one coin switches the parity of a heap. So a move is a set of switches, and the player may choose which ones.

```text
5 5 4 5      odd  odd  even odd      first takes from the three odd heaps
4 4 4 4      even even even even     second must switch at least one heap
3 4 4 3      odd  even even odd      first switches exactly these back
2 4 4 2      even even even even     second must switch again
...
0 0 0 0      even even even even     second has no move and loses
```

This is one possible game; the second player's moves are an example. Notice that the first player never has to think about the sizes. Every odd heap has at least one coin, so the move "one coin from every odd heap" is always possible.

#### Algorithm

For each game:

1. Set `someOdd = false`.
2. Read all heaps. If one is odd, set `someOdd = true`.
3. Print `first` if `someOdd` is true, otherwise `second`.

#### Why it is correct

I show that the losing positions are exactly those in which all heaps are even.

1. **The end fits.** Without coins, all heaps are 0, so all are even. The player to move has lost.
2. **From "all even", every move leads to "some odd".** The player must choose at least one heap. This heap loses one coin and becomes odd.
3. **From "some odd", there is a move to "all even".** Take one coin from each odd heap. An odd heap has at least one coin, so the move is legal. There is at least one odd heap, so the choice is not empty. After it, the odd heaps are even, and the others were even before.

The number of coins falls with each move, so the game ends. A player who starts with some odd heap can hand over "all even" every time. The other player always hands back "some odd", or has no move. So the other player is the one who finds no coins.

**The 20-second version to say to the interviewer:**

> "Only even and odd matters. If all heaps are even, whatever I choose becomes odd. If some heaps are odd, I take one coin from each of them, and all are even. The end, all zero, is even too. So whoever sees an odd heap wins, and I check whether there is one at the start."

#### Dry run

| Game | Heap | Odd? | `someOdd` after it | Output |
|---|---|---|---|---|
| `1 2 3` | 1 | yes | true | |
| | 2 | no | true | |
| | 3 | yes | true | first |
| `2 2` | 2 | no | false | |
| | 2 | no | false | second |
| `5 5 4 5` | 5 | yes | true | |
| | 5 | yes | true | |
| | 4 | no | true | |
| | 5 | yes | true | first |

#### Java code

```java title="Approach 2: look for an odd heap (recommended)"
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
            boolean someOdd = false;
            for (int i = 0; i < n; i++) {
                if (read(in) % 2 == 1) someOdd = true;      // no early exit: the rest of the line must be read too
            }
            out.append(someOdd ? "first\n" : "second\n");
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads numbers much faster than `Scanner`. All answers go into one `StringBuilder` and are printed once.

#### Time complexity

**O(sum of all n + t)**: one look at each heap. That is at most 200,000 heaps, far below the rough 10^8 simple steps per second.

#### Space complexity

**O(1)** besides the output text. No heap is stored.

## 5. Comparison table

n = heaps in a game, M = the largest heap, N = the sum of all n (at most 200,000). Approach 1 uses a hash map and assumes hash codes that spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search with memory | exponential in n | about (M + 1)^n positions · 2^n moves · list length | up to (M + 1)^n positions |
| 2. Look for an odd heap | O(N + t) | O(N + t) | O(1) |

The output text is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search with memory | Needs no idea, shows the pattern | Only for a few small heaps | To find or to test a rule |
| 2. Look for an odd heap | One loop, any sizes | You must find and prove the rule | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Show one heap and two heaps by hand, say the rule, and prove it in three sentences.

**Is it optimal?** Yes. If all heaps seen so far are even, the last one still decides. So in the worst case essentially every heap must be read, and O(N) is a lower bound.

**When another one is better in practice:** never for this game. If the rules change, the search is a good way to get new small results.

**Where to stop:** after Approach 2. There is nothing left to improve.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the whole line of a game, even if I have found an odd heap. Otherwise the next game would start in the middle of this one."

> "The variable only ever goes from false to true. I must not overwrite it with the parity of the last heap."

> "`% 2 == 1` is safe here, because the heap sizes are positive. For negative numbers in Java, the remainder could be −1."

### Testing out loud

**A normal case, the CSES example:** `1 2 3` has an odd heap, `first`. `2 2` has none, `second`. `5 5 4 5` has three, `first`. Correct. These are also several games in one input.

**One heap:** `1` gives `first` and `2` gives `second`. 10^9 is even, so `second`. 999,999,999 is odd, so `first`. Correct: with one heap, the players take single coins in turn.

**Two single coins, `1 1`:** the first heap is odd, so `first`. Correct, both coins go in one turn.

**All even, `2 4 6`:** `someOdd` stays false, so `second`. Correct.

**Only the last heap is odd, `2 2 3`:** false, false, true, so `first`. The winning move is one coin from the heap of 3. Correct.

**10^9 and 999,999,999:** false, then true, so `first`. Correct.

**Official tests:** the site stores one of the three CSES tests. It has 7,769 games with up to 34 heaps of 1 to 3 coins. Approach 2 passes it. I stopped Approach 1 on it after 15 seconds. My own tests compare both with a separate table over all positions of 400 small random games.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One coin per chosen heap, several heaps allowed |
| Small games | 7 min | One heap, `1 2`, `2 2` |
| Slow search | 5 min | Sets of heaps, why it is too slow |
| Rule and proof | 8 min | All even, some odd, both directions |
| Code and test | 5 min | One loop, `1 1`, all even |
| Challenges and follow-ups | 14 min | Why not XOR, other rules |
| Reserve | 3 min | |

**Where the time should go:** into the proof. The rule can be guessed, and an interviewer will not be happy with a guess.

**If you get stuck:**

1. Write down the winners for one heap: 1, 2, 3, 4 coins. The words "even" and "odd" appear at once.
2. Make the table for two heaps, and circle the losing places.
3. If you know Nim, don't force it onto this problem. Ask first how many heaps a move can change.

## 9. Interviewer challenges

### About the idea and the proof

#### Why don't you use the XOR of the heaps, as in Nim?

**What they are testing:** whether you check the conditions of a known method.

**How to reason:** what does the XOR rule need? Then find a small counterexample.

**What I say:** "The XOR rule is for games in which a move changes one heap only. Here a move can change many heaps at once. The smallest counterexample is `1 1`: the XOR is 0, so Nim says that the second player wins. But the first player takes both coins."

**Nuance:** it goes wrong in the other direction too. `2 4` has the XOR 6, but all heaps are even, so the second player wins. The rule of Nim is explained in [[cses-nim-game-i|Nim Game I]].

#### Is the total number of coins enough? An odd total means that some heap is odd.

**What they are testing:** the difference between a condition and its reverse.

**How to reason:** an odd total needs an odd heap. Does an odd heap need an odd total?

**What I say:** "One direction is right: an odd total means that at least one heap is odd, so the first player wins. But two odd heaps have an even total. `1 1` and `1 2 3` are examples, and the first player wins both. So I have to look at each heap."

**Nuance:** if a move took one coin from one heap only, the total would decide, because then there would be no choice.

#### Does the second player have any hope if the first one starts with an odd heap?

**What they are testing:** whether you understand "optimal play".

**How to reason:** what does the first player need for the strategy, and can the second player disturb it?

**What I say:** "Not if the first player follows the strategy. It needs an odd heap before each of their turns. The second player can't avoid creating one, because they must take at least one coin from an even heap. If the first player makes a mistake and leaves an odd heap, the roles change, and the second player can win."

**Nuance:** there is exactly one winning move in each winning position, namely one coin from every odd heap. Any other choice leaves some odd heap.

## 10. Follow-up questions the interviewer might ask

**"Print the winning move."**
Print the numbers of all odd heaps. One coin is taken from each. O(n) time, O(n) space for the output.

**"A player may take coins from one heap only, one coin per turn."**
Then nobody has a real choice. The first player wins exactly if the total number of coins is odd. O(n) time, O(1) space.

**"A player may take any number of coins from each chosen heap."**
Then the first player takes everything in the first turn and always wins. O(1) time for each game, apart from reading the input.

**"A player may take any number of coins, but from one heap only."**
That is Nim. The XOR of the heap sizes decides. O(n) time, O(1) space. See [[cses-nim-game-i|Nim Game I]].

**"The player who removes the last coin loses."**
With one heap, the first player wins exactly if it is even. With two or more heaps that are not empty, the old rule stays: some odd heap means `first`. I checked this with a search over all games with up to three heaps of up to 4 coins, not with a proof. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking it for Nim.** The XOR of the heaps gives `second second first` for the example (verified). The first answer is wrong, because `1 ^ 2 ^ 3` is 0.
- **Using the parity of the total.** For `1 1` this prints `second` (verified), and the right answer is `first`.
- **Forgetting that a move may touch all heaps.** The winning move for `5 5 4 5` takes three coins at once.
- **Guessing without the second direction.** It is not enough that odd heaps can be repaired. You also need that "all even" can't be kept.

### Implementation mistakes

> [!MISTAKE] Leaving the loop at the first odd heap
> With a `break` after `someOdd = true`, the rest of the line stays unread. The example prints `first first second` instead of `first second first` (verified): the second game starts with a leftover number.

- **Overwriting the variable.** `someOdd = (read(in) % 2 == 1)` keeps only the last heap. For `1 3 2` it prints `second` instead of `first` (verified).
- **Allowing the empty choice in the search.** If `chosen` starts at 0, a position asks for itself, and the call stack overflows (verified).
- **Not starting with false for each game.** Then one odd heap makes all later games `first`.

## 12. Pattern recognition

**The pattern:** an invariant that one player can restore and the other one must break. Here it is "all heaps are even".

**Signals in the problem statement:**

- A move changes each chosen part by exactly one.
- The final position has a simple property, such as "everything is 0".
- The sizes are huge, but a step is tiny.
- Several parts may change at once, so XOR of independent heaps does not apply.

**Related problems in this list:**

- [[cses-stick-game|Stick Game]]: winning and losing positions with one heap.
- [[cses-nim-game-i|Nim Game I]]: one heap per move; there every binary column must be even.
- [[cses-stair-game|Stair Game]]: another short rule that is hidden behind longer rules.
- [[nc-stone-game|Stone Game]]: even and odd positions decide the game there.
- [[cses-coin-piles|Coin Piles]]: a yes/no question about heaps that is answered by a remainder, without a search.

**Takeaway:** look at the final position and ask for a property that every move breaks and that one clever move can restore.

## 13. 60-second revision card

**Key insight:** the player to move wins exactly if at least one heap is odd. The winning move takes one coin from every odd heap.

**Invariant:** the winner always hands over even heaps only.

**Complexity:** O(number of heaps) time, O(1) space.

**Code skeleton:** the last bit of `bits` is 1 exactly if some heap is odd.

```java title="Another Game with the last bit"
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
            int bits = 0;
            for (int n = read(in); n > 0; n--) bits |= read(in);
            out.append(bits % 2 == 1 ? "first\n" : "second\n");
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

- It is not Nim; `1 1` is a win for the first player.
- The parity of the total is not enough.
- Read all heaps of a game before the next one starts.
- Start fresh for each game.

**What to say in one breath:** "If all heaps are even, my move makes one of them odd. If some are odd, I take one coin from each of these, and all are even. The empty table is even as well, so the player who gets only even heaps loses. The first player wins exactly if there is an odd heap."
