---
problemId: cses-chess-tournament
title: Chess Tournament
source: cses
sourceUrl: https://cses.fi/problemset/task/1697
difficulty: hard
patterns: [construction, greedy, heap, graph-degrees]
relatedLessons: [a10-heap-greedy, a10-local-vs-global, a7-priority-queues, a8-graph-representation, a9-constraint-backtracking]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n chess players. Each one tells you how many games they want to play. Two players can meet at most once, and nobody plays against themselves. Choose the games so that every player gets exactly the number of games they asked for. Print the number of games and one pair of players per game. If it can't be done, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

```text
Input            Output
5                4
1 3 2 0 2        2 3
                 2 5
                 2 1
                 3 5
```

Player 2 has three games, players 3 and 5 have two each, player 1 has one, and player 4 has none. CSES shows the same games in another order. Any valid list is accepted.

**Example 2** (an extra example)

```text
Input            Output
4                3
1 1 2 2          3 4
                 3 1
                 2 4
```

Players 3 and 4 meet each other, and each of them also meets one of the other two.

**Example 3** (an extra example)

```text
Input            Output
4                IMPOSSIBLE
3 3 1 1
```

Players 1 and 2 both want to meet everybody. Then players 3 and 4 would each have two games, but they want only one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- The sum of all wishes x_1 + … + x_n is at most 2 · 10^5.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It's easy to write a method that finds a valid list for most small inputs. The difficulty is to find one that never gets stuck when there is a solution, and to say why.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve Example 2 on paper. Then find a first game that ruins it.
3. Write a slow program that tries everything. You can use it later to test your fast idea.
4. When you have a rule for choosing opponents, attack it: can a choice that looks fine leave two players without partners?
5. Think about the largest input: 100,000 players who want two games each.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Finish one player completely before you look at the next one. If a player wants d games, you must pick d opponents. Which opponents are the dangerous ones, those that you should not leave for later?

> [!HINT] Hint 2: the kind of tool you need
> A player with many open wishes needs many different partners, so they are hard to satisfy at the end. Give the current player the d opponents with the most open wishes. The wishes change all the time, so you need a structure that always gives you the largest one quickly.

> [!HINT] Hint 3: almost the whole plan
> Keep all players who still want games in a priority queue, largest wish on top. Take the top player out, with wish d. Take out the next d players: these are the opponents. Print the d games, lower the wish of each opponent by one, and only then put back those who still want games. The top player is finished and never comes back. If fewer than d others are in the queue, the answer is IMPOSSIBLE.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 works, where a careless first game leads to a dead end
- [ ] Example 3 gives `IMPOSSIBLE`, although the sum of the wishes is even
- [ ] No pair appears twice, also for four players who all want three games
- [ ] All wishes 0 gives `0`
- [ ] I can explain why the choice of opponents never destroys a solution

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each player gives a number of games, and I choose the opponents. Do I have to give everybody exactly this number, or at most?

**Interviewer:** Exactly.

**Me:** And a pair can meet once at most. So a player with wish d needs d different opponents.

**Interviewer:** Right.

**Me:** Let me try Example 2 by hand, with the wishes 1, 1, 2, 2. If players 1 and 2 play against each other, both are finished.

```text
player        1   2   3   4
wish          1   1   2   2
game 1-2      0   0   2   2     only 3 and 4 are left: they can meet once,
                                but each of them needs two games
```

**Me:** That's a dead end, although the first game was allowed. So the order of my choices matters. The other way round works: 3-4, 3-1, 4-2.

**Interviewer:** Good. What does that tell you?

**Me:** I shouldn't let two "easy" players use up each other. The players with many open games need them as partners. One more question: is there a quick test for impossible inputs? Every game counts for two players, so the sum of the wishes must be even.

**Interviewer:** That's necessary. Is it enough?

**Me:** No. With 3, 3, 1, 1 the sum is 8, but it doesn't work: the first two would both have to meet everybody. So I want a method that decides this on the way.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | Sorting or scanning all players for each player costs up to 10^10 steps. That's too slow. |
| Sum of the wishes S ≤ 2 · 10^5 | There are at most S / 2 = 10^5 games. I can afford some work per game, but not per pair of players. |
| Each pair at most once | The opponents of one player must be different. |
| Any valid solution | I can choose the rule that is easiest to prove. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Exactly x_i games, not at most | A player who is left with an open wish makes the plan invalid. |
| An even sum is not enough | I can't decide with the sum alone. |
| The order of the games and of the two names doesn't matter | I print each game when I create it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A wish may be 0 | The official example contains one. |
| A wish may be n or larger | The statement limits only the sum. Then the answer is IMPOSSIBLE, and no array may overflow. |

### Edge cases I will keep in mind

- One player: wish 0 is fine, wish 1 is impossible.
- All wishes 0: the answer is `0` games.
- An odd sum, such as `1 1 1`.
- An even sum that is impossible: `2 2 0` and `3 3 1 1`.
- A wish that is larger than the number of other players: `5 1 1 1`.
- Everybody meets everybody: `3 3 3 3`.
- One player meets all others: `4 1 1 1 1`.

## 4. Think out loud: from first idea to best solution

> "For very few players I can try all plans. To be faster, I need a rule that tells me the opponents. My example says: don't waste easy players on easy players. So I take the player with the most open games and give them the opponents with the most open games. I have to prove that this never hurts. After that, it's only a question of how I find the largest wishes quickly."

### Approach 1: Try all pairs (too slow)

#### What I say out loud

> "I go through all pairs of players in a fixed order. For each pair I decide: do they play or not? If a player's last pair is over and the wish isn't filled, I go back and change the latest decision."

#### Intuition

This is **backtracking**: extend a partial plan step by step, and undo the last step if it leads nowhere. The lesson [[a9-constraint-backtracking|Constraint Backtracking]] explains it. For Example 2, the decisions look like this:

```mermaid title="Decisions for the wishes 1 1 2 2, games are tried first"
flowchart TD
    S["open wishes: 1 1 2 2"] -->|"1-2 plays"| A["0 0 2 2"]
    S -->|"1-2 doesn't play"| B["1 1 2 2"]
    A -->|"3-4 plays"| C["0 0 1 1: dead end"]
    A -->|"3-4 doesn't play"| D["0 0 2 2: dead end"]
    B -->|"1-3 plays"| E["0 1 1 2"]
    E -->|"2-3 plays"| F["0 0 0 2: dead end"]
    E -->|"2-3 doesn't play, 2-4 plays"| G["0 0 1 1"]
    G -->|"3-4 plays"| H["0 0 0 0: solution"]
```

Notice the left half. The game 1-2 looks harmless, but nothing below it can work. The program finds out only after it has tried everything there.

#### Algorithm

`decide(a, b)` handles the pair (a, b) and all pairs after it:

1. If there is no player a any more, every wish is filled: success.
2. If there is no player b any more, player a has met everybody. The open wish of a must be 0. Go on with player a + 1.
3. If both still want a game, let them play and go on with the next pair. If that fails, take the game back.
4. Go on without this game.

#### Why it is correct

Each pair is decided once on every path, so no pair can meet twice. A path succeeds only if every wish is exactly 0 when the player's last pair is over. The program skips a branch only if one of the two players has no open wish, and such a game would be wrong in any plan. So it finds a solution if there is one.

#### Dry run

Example 2, `1 1 2 2`. The table leaves out the calls that change nothing.

| Call | Games before it | Open wishes | What happens |
|---|---|---|---|
| `decide(1, 2)` | none | 1 1 2 2 | let 1 and 2 play |
| `decide(3, 4)` | 1-2 | 0 0 2 2 | let 3 and 4 play |
| `decide(3, 5)` | 1-2, 3-4 | 0 0 1 1 | player 3 has met everybody but wants one more: back |
| `decide(3, 5)` | 1-2 | 0 0 2 2 | without 3-4 it's worse: back to the first pair |
| `decide(1, 3)` | none | 1 1 2 2 | let 1 and 3 play |
| `decide(2, 3)` | 1-3 | 0 1 1 2 | let 2 and 3 play |
| `decide(4, 5)` | 1-3, 2-3 | 0 0 0 2 | player 4 is left alone: back |
| `decide(2, 4)` | 1-3 | 0 1 1 2 | let 2 and 4 play |
| `decide(3, 4)` | 1-3, 2-4 | 0 0 1 1 | let 3 and 4 play |
| `decide(5, 6)` | 1-3, 2-4, 3-4 | 0 0 0 0 | success |

#### Java code

```java title="Approach 1: try all pairs (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static int n;
    static int[] left;                                      // games that each player still wants
    static List<String> games = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        n = (int) in.nval;
        left = new int[n + 1];
        for (int p = 1; p <= n; p++) {
            in.nextToken();
            left[p] = (int) in.nval;
        }
        games.clear();
        if (!decide(1, 2)) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder().append(games.size()).append('\n');
        for (String game : games) out.append(game).append('\n');
        System.out.print(out);
    }

    /** Decides whether a meets b, then all later pairs. All pairs before (a, b) are decided. */
    static boolean decide(int a, int b) {
        if (a > n) return true;
        if (b > n) return left[a] == 0 && decide(a + 1, a + 2);   // the last chance for player a is over
        if (left[a] > 0 && left[b] > 0) {
            left[a]--;
            left[b]--;
            games.add(a + " " + b);
            if (decide(a, b + 1)) return true;
            games.remove(games.size() - 1);                 // take the game back
            left[a]++;
            left[b]++;
        }
        return decide(a, b + 1);
    }
}
```

#### Time complexity

**O(2^(n(n − 1)/2))** in the worst case: there are n(n − 1)/2 pairs, and each has two possibilities. The check at the end of each player cuts many branches, but the growth stays terrible. I counted the calls for impossible inputs with an odd sum:

| Input | Calls of `decide` |
|---|---|
| n = 6, `3 3 3 3 3 2` | 1,697 |
| n = 7, seven times 3 | 29,790 |
| n = 8, `4 4 4 4 4 4 4 3` | 673,757 |
| n = 9, `4 4 4 4 4 4 4 4 3` | 30,581,175 |

#### Space complexity

**O(n²)** for the recursion, because one path goes through all pairs, and for the list of games.

#### The bridge to the next approach

> "The search wastes its time after a bad game such as 1-2. If I knew a game that is safe, I would never have to go back. In the dead end, players 3 and 4 were left with two open games each. They needed partners, and the partners were used up. So the players with the most open games should be served first, and by each other."

### Approach 2: Largest wishes first, sort again in each round (too slow)

#### What I say out loud

> "I sort the players by their open wishes. The first one wants d games. I give them the next d players in the order. Then this player is finished for good. The wishes of the d opponents went down by one, so I sort again and repeat."

#### Intuition

Example 1, one round after the other:

```text
round 1   player   2  3  5  1  4
          wish     3  2  2  1  0
                   |--^--^--^           2 meets 3, 5 and 1

round 2   player      3  5  1  4        2 is finished
          wish        1  1  0  0
                      |--^              3 meets 5

round 3   player         5  1  4        all wishes are 0: done
          wish           0  0  0
```

Notice that each round deals with one player completely. That is why no pair can meet twice: in a round, all opponents are different, and the player never takes part again.

This rule for the numbers of neighbours in a graph is known as the **Havel–Hakimi algorithm**. It is a **greedy** algorithm: it makes a choice and never takes it back. So it needs a proof.

#### Algorithm

1. Sort the players that are not finished by their open wishes, largest first.
2. Let d be the wish of the first one. If fewer than d other players are left, print `IMPOSSIBLE`.
3. Create a game with each of the next d players. If one of them has the wish 0, print `IMPOSSIBLE`. Otherwise lower the wish by one.
4. Remove the first player and repeat.

#### Why it is correct

**The claim.** Let v be the chosen player, with wish d. If there is any valid plan for the open wishes, there is also one in which v meets exactly the d others with the largest wishes.

**The proof is an exchange.** Take a valid plan where this is not true yet. Then v misses some player a from the top d, and meets some player b who is not in the top d. By the sorting, a wants at least as many games as b.

- Player b spends one game on v. Player a doesn't.
- So, besides v and the two themselves, a has at least one more opponent than b has. That means there is a player c who meets a but not b.
- Now exchange two games: remove v-b and a-c, and add v-a and b-c.

```text
before                    after
   v ------- b               v         b
                             |         |
   a ------- c               a         c

v, a, b, c each have as many games as before
```

Nobody's number of games changes. The new games didn't exist before: v did not meet a, and b did not meet c. So the plan is still valid, and v meets one more player of the top d. Repeat this until v meets all of them.

**What follows from it:**

- If a plan exists, it can be chosen so that it starts with the games of this round. The rest of it is a valid plan for the lowered wishes. So a round never destroys the last solution.
- If the round can't be done, since a partner is missing or has wish 0, then no plan exists.
- If all rounds work, every wish has gone down to exactly 0.

I also compared the answers with a list of all graphs with up to 5 players, for all wishes from 0 to n. They agree every time.

#### Dry run

Example 1, `1 3 2 0 2`. The entries are "player: open wish".

| Round | Sorted order | First player and opponents | Wishes afterwards |
|---|---|---|---|
| 1 | 2: 3, 3: 2, 5: 2, 1: 1, 4: 0 | 2 meets 3, 5, 1 | 3: 1, 5: 1, 1: 0, 4: 0 |
| 2 | 3: 1, 5: 1, 1: 0, 4: 0 | 3 meets 5 | 5: 0, 1: 0, 4: 0 |
| 3 | 5: 0, 1: 0, 4: 0 | 5 wants nobody | unchanged |
| 4 | 1: 0, 4: 0 | 1 wants nobody | unchanged |
| 5 | 4: 0 | 4 wants nobody | |

It prints 4 games: `2 3`, `2 5`, `2 1`, `3 5`.

#### Java code

```java title="Approach 2: sort again in each round (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[][] players = new int[n][];                     // {games still wanted, number of the player}
        for (int i = 0; i < n; i++) {
            in.nextToken();
            players[i] = new int[]{(int) in.nval, i + 1};
        }
        System.out.print(plan(players));
    }

    static String plan(int[][] players) {
        StringBuilder games = new StringBuilder();
        int count = 0;
        for (int first = 0; first < players.length; first++) {
            Arrays.sort(players, first, players.length, (p, q) -> q[0] - p[0]);
            int wish = players[first][0];
            if (first + wish >= players.length) return "IMPOSSIBLE\n";      // not enough other players
            for (int i = first + 1; i <= first + wish; i++) {
                if (players[i][0] == 0) return "IMPOSSIBLE\n";              // this player is finished
                players[i][0]--;
                games.append(players[first][1]).append(' ').append(players[i][1]).append('\n');
                count++;
            }
        }
        return count + "\n" + games;
    }
}
```

The comparator may subtract, because the wishes are between 0 and 200,000. So the difference can't overflow.

#### Time complexity

**O(n² log n)** as an upper bound: n rounds, each with a sort of up to n players. Java's sort for objects notices parts that are sorted already, so a round is often closer to n steps. Even then, the rounds need about n² / 2 = 5 · 10^9 comparisons for n = 10^5. For 100,000 players with wish 2, one run took 6.4 seconds on my laptop.

#### Space complexity

**O(n)** for the players and the memory of the sort. The text of the games is output.

#### The bridge to the next approach

> "One round changes only d wishes, but I sort everybody. All rounds together change at most 200,000 wishes. I don't need the whole order either. I need the largest wish, then the next one, and I must put changed players back. That's what a priority queue does."

### Approach 3: Priority queue (recommended)

#### What I say out loud

> "All players with open wishes go into a priority queue, largest wish on top. In each round I take out the top player, and then as many others as this player wants. I print these games, lower the wishes, and put the others back if they still want something."

#### Intuition

A **priority queue** gives you the largest element and takes in new ones, each in O(log n) steps. [[a7-priority-queues|Priority Queues]] explains how. The rounds for Example 1:

```text
queue              taken out       partners           put back
2:3 3:2 5:2 1:1    player 2        3:2 5:2 1:1        3:1 5:1
3:1 5:1            player 3        5:1                nothing
empty              done
```

There is one trap. Look at this order of steps: take one partner out, lower the wish, put them back at once, take the next partner. The same partner can come out again! For the wishes `3 2 2 1`, player 1 would meet player 2 twice. So all partners of a round must be outside the queue at the same time.

```mermaid title="One round of the loop"
flowchart TD
    A["take the top player, wish d"] --> B{"are d others in the queue?"}
    B -->|"no"| X["IMPOSSIBLE"]
    B -->|"yes"| C["take out d partners"]
    C --> D["print d games, lower d wishes"]
    D --> E["put back partners with an open wish"]
    E --> F{"queue empty?"}
    F -->|"no"| A
    F -->|"yes"| G["all wishes are filled"]
```

Notice that the step back into the queue comes after all partners have been taken out.

#### Algorithm

1. Put every player with a wish above 0 into the queue.
2. While the queue is not empty:
   - Take out the top player, with wish d. If fewer than d players are in the queue, print `IMPOSSIBLE`.
   - Take out d partners and collect them in a list.
   - For each partner: store the game, lower the wish, and put the partner back if the wish is still above 0.
3. Print the number of games and the games.

#### Why it is correct

It makes the same choice as Approach 2: the largest wish meets the d next largest wishes. Players with equal wishes may come in another order, but the proof doesn't depend on that. It works for any order in which no skipped player has a larger wish than a chosen one.

Players with wish 0 are never in the queue. So "fewer than d players in the queue" covers both failures of Approach 2: too few players, and partners who don't want any more games.

**The 30-second version for the interviewer:** "Suppose there is a valid plan in which my top player v meets b instead of a, although a wants at least as many games as b. Since b spends a game on v and a doesn't, a has an opponent c whom b doesn't meet. I replace v-b and a-c by v-a and b-c. Everybody keeps their number of games. So I can always move the plan towards my choice, and my choice is safe."

#### Dry run

Example 1, `1 3 2 0 2`.

| Round | Queue (player: wish) | Top | Partners | Games | Put back |
|---|---|---|---|---|---|
| 1 | 2: 3, 3: 2, 5: 2, 1: 1 | 2, wants 3 | 3, 5, 1 | 2-3, 2-5, 2-1 | 3: 1, 5: 1 |
| 2 | 3: 1, 5: 1 | 3, wants 1 | 5 | 3-5 | nobody |
| end | empty | | | 4 games | |

And Example 2, `1 1 2 2`:

| Round | Queue | Top | Partners | Games | Put back |
|---|---|---|---|---|---|
| 1 | 3: 2, 4: 2, 1: 1, 2: 1 | 3, wants 2 | 4, 1 | 3-4, 3-1 | 4: 1 |
| 2 | 2: 1, 4: 1 | 2, wants 1 | 4 | 2-4 | nobody |
| end | empty | | | 3 games | |

The dead end from the beginning, the game 1-2, never happens: the two large wishes meet first.

#### Java code

```java title="Approach 3: priority queue"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        // {games still wanted, number of the player}, the largest wish on top, ties by the smaller number
        PriorityQueue<int[]> waiting = new PriorityQueue<>((p, q) -> q[0] != p[0] ? q[0] - p[0] : p[1] - q[1]);
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            int wish = (int) in.nval;
            if (wish > 0) waiting.add(new int[]{wish, i});
        }
        System.out.print(plan(waiting));
    }

    static String plan(PriorityQueue<int[]> waiting) {
        StringBuilder games = new StringBuilder();
        int count = 0;
        List<int[]> partners = new ArrayList<>();
        while (!waiting.isEmpty()) {
            int[] top = waiting.remove();
            if (top[0] > waiting.size()) return "IMPOSSIBLE\n";
            partners.clear();
            for (int i = 0; i < top[0]; i++) partners.add(waiting.remove());
            for (int[] partner : partners) {
                games.append(top[1]).append(' ').append(partner[1]).append('\n');
                count++;
                partner[0]--;
                if (partner[0] > 0) waiting.add(partner);   // back only after all partners are chosen
            }
        }
        return count + "\n" + games;
    }
}
```

`StreamTokenizer` reads 100,000 numbers quickly, and all games go into one `StringBuilder`. `Scanner` and one `println` per game would be much slower.

#### Time complexity

**O(n log n + S log n)**, where S is the sum of the wishes. Building the queue takes n insertions. Each game causes one removal and at most one insertion, and there are at most S / 2 games. Each round removes one top player, and there are at most n rounds.

For 100,000 players with wish 2, I counted 66,666 rounds, 100,000 games and 233,332 queue operations after the start. With about 17 steps each, that's some million steps, far below one second.

#### Space complexity

**O(n)** for the queue and the list of partners. The output has O(S) numbers.

#### The bridge to the next approach

> "This is fast enough. Can I get rid of the logarithm? The wishes are small whole numbers, and each change is only minus one. I don't need a general queue for that. One pile of players per wish is enough."

### Approach 4: One pile per wish (linear time)

#### What I say out loud

> "I keep a pile of players for each possible wish. The top player comes from the highest pile that isn't empty. For the partners I walk down over the piles. A partner from pile w goes to pile w − 1, after all partners are chosen."

#### Intuition

Grouping by a small number instead of comparing is the idea of [[a3-counting-sort|Counting Sort]]. Example 1:

```text
pile          3      2        1        0
start         2      5 3      1        4
round 1:      2 takes 5, 3 (from pile 2) and 1 (from pile 1)
after it      -      -        3 5      1 4
round 2:      3 takes 5 (from pile 1)
after it      -      -        -        everybody: done
```

Notice that no wish ever grows. So the highest pile only moves down, and I never search it from the top again.

#### Algorithm

1. If a wish is n or larger, print `IMPOSSIBLE`. Otherwise put each player on the pile of their wish.
2. Let `largest` go down to the highest pile that isn't empty. If it reaches 0, print the games.
3. Take one player from it. Then walk down from this pile and take `largest` partners. If the walk reaches pile 0, print `IMPOSSIBLE`.
4. Put each partner on the pile below their old one. Repeat from step 2.

A pile is a linked list in two arrays: `top[w]` is the first player on pile w, and `below[p]` is the player under p.

#### Why it is correct

The walk goes from the highest pile downwards, so it takes the partners with the largest wishes. That is the same greedy choice, and the same proof holds. The partners are put back after the walk. If they were put back at once, the walk would meet them again one pile further down.

#### Dry run

Example 1, `1 3 2 0 2`.

| Round | Pile 3 | Pile 2 | Pile 1 | Pile 0 | `largest` | Player | Partners (from pile) |
|---|---|---|---|---|---|---|---|
| 1 | 2 | 5, 3 | 1 | 4 | 3 | 2 | 5 (2), 3 (2), 1 (1) |
| 2 | | | 3, 5 | 1, 4 | 1 | 3 | 5 (1) |
| end | | | | all | 0 | | |

The first name on a pile is the one on top.

#### Java code

```java title="Approach 4: one pile per wish"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] top;                                       // top[w]: a player who still wants w games, 0 = nobody
    static int[] below;                                     // the next player on the same pile

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        top = new int[n];
        below = new int[n + 1];
        boolean possible = true;
        for (int player = 1; player <= n; player++) {
            in.nextToken();
            int wish = (int) in.nval;
            if (wish < n) put(player, wish);
            else possible = false;                          // there are only n - 1 other players
        }
        System.out.print(possible ? plan(n) : "IMPOSSIBLE\n");
    }

    static void put(int player, int wish) {
        below[player] = top[wish];
        top[wish] = player;
    }

    static int take(int wish) {
        int player = top[wish];
        top[wish] = below[player];
        return player;
    }

    static String plan(int n) {
        StringBuilder games = new StringBuilder();
        int count = 0;
        int[] partner = new int[n], wishOf = new int[n];
        int largest = n - 1;
        while (true) {
            while (largest > 0 && top[largest] == 0) largest--;
            if (largest == 0) return count + "\n" + games;  // nobody wants another game
            int player = take(largest);
            int wish = largest;                             // walks down over the piles
            for (int i = 0; i < largest; i++) {
                while (wish > 0 && top[wish] == 0) wish--;
                if (wish == 0) return "IMPOSSIBLE\n";
                partner[i] = take(wish);
                wishOf[i] = wish;
            }
            for (int i = 0; i < largest; i++) {
                put(partner[i], wishOf[i] - 1);             // back only after all partners are chosen
                games.append(player).append(' ').append(partner[i]).append('\n');
                count++;
            }
        }
    }
}
```

The array `top` has n places. A wish of 5 with only 4 players would be outside it, so the check `wish < n` must come first.

#### Time complexity

**O(n + S)**. A round with d games takes d partners and walks down over at most d piles, because it starts at pile d. So a round costs O(d), and all rounds together cost O(S). The variable `largest` moves down at most n times in the whole run.

#### Space complexity

**O(n)** for the piles and the partners of one round.

## 5. Comparison table

n = number of players, S = sum of all wishes (at most 2 · 10^5). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all pairs | exponential | O(2^(n(n − 1)/2)) | O(n²) |
| 2. Sort in each round | about n²/2 comparisons when almost sorted | O(n² log n) | O(n) |
| 3. Priority queue | O((n + S) log n) | O((n + S) log n) | O(n) |
| 4. One pile per wish | O(n + S) | O(n + S) | O(n) |

The input and the printed games are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all pairs | Needs no idea, can't miss a solution | Hopeless for 10 players | To test a faster program on tiny inputs |
| 2. Sort in each round | Shows the greedy rule directly | Sorts everybody in each round | If n is a few thousand |
| 3. Priority queue | Short, uses a library class, fast | One trap: put partners back too early | The answer in an interview |
| 4. One pile per wish | Linear time | More index work, own linked lists | If the input is much larger, or if asked for linear time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Spend the time on the exchange proof, because the code is short.

**Is it optimal?** In the worst case, a correct program must read all n wishes and print S / 2 games, so Ω(n + S) is a lower bound. Approach 4 reaches it. Approach 3 is a factor of log n above it, about 17 here, and that doesn't matter for these limits.

**When another one is better in practice:** for a few hundred players, sorting in each round is fine and has no trap. If the wishes are part of a much bigger computation, the piles save time.

**Where to stop:** after the priority queue. Mention the piles in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "Each entry of the queue is a small array: the open wish and the number of the player. The comparator is reversed, because Java's queue has the smallest element on top. For equal wishes, the smaller number comes first. The proof doesn't need that, but Java doesn't promise any order for equal elements, and so the output is always the same."

> "I leave out players with wish 0. Then the size of the queue is the number of possible partners."

> "Here is the check for impossible: the top player wants more partners than there are."

> "I collect the partners in a list first. Only after that do I lower their wishes and put them back. If I changed an entry while it's inside the queue, or put it back too early, the same pair could meet twice."

### Testing out loud

**A normal case, Example 1, `1 3 2 0 2`:** player 2 takes the players 3, 5 and 1. The queue is then 3 and 5, both with wish 1. They meet. It prints 4 games. Correct.

**One player, wish 0:** the queue is empty from the start. It prints `0`. Correct.

**One player, wish 1:** the top wants 1 partner, and the queue has 0 others. It prints `IMPOSSIBLE`. Correct.

**All wishes 0, `0 0 0`:** it prints `0`. Correct.

**An odd sum, `1 1 1`:** player 1 meets player 2. Player 3 is alone and wants a partner. It prints `IMPOSSIBLE`. Correct.

**An even sum, `2 2 0`:** the top wants 2 partners, but only 1 is in the queue. It prints `IMPOSSIBLE`. Correct.

**Example 3, `3 3 1 1`:** player 1 meets everybody. After that, only player 2 is in the queue, with wish 2. It prints `IMPOSSIBLE`. Correct.

**A wish that is too large, `5 1 1 1`:** the top wants 5 partners, 3 are there. It prints `IMPOSSIBLE`. Correct.

**Everybody meets everybody, `3 3 3 3`:** the rounds take 3, 2 and 1 partners. It prints 6 games, and no pair appears twice. Correct.

**One player meets all, `4 1 1 1 1`:** one round with 4 partners, and nobody is put back. It prints 4 games. Correct.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site, with up to 100 players. Approach 1 can finish only the 5 tests with 10 players. I also tested all inputs with up to 5 players and wishes from 0 to n, random plans, and the largest inputs: 100,000 players for Approaches 3 and 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Exactly x games, no pair twice, even sum is not enough |
| Dead end by hand | 4 min | `1 1 2 2` with the game 1-2 |
| Greedy rule and proof | 12 min | Largest with the next largest, exchange of two games |
| Data structure | 4 min | Why a queue, when partners go back |
| Code | 10 min | Approach 3 |
| Test | 5 min | Examples 1 and 3, `3 3 3 3` |
| Challenges and follow-ups | 5 min | Piles, other choices |
| Reserve | 1 min | |

**Where the time should go:** into the reason why the greedy choice is safe. Many candidates guess the rule. Few can defend it.

**If you get stuck:**

1. Write down small inputs that fail for your rule. `1 1 2 2` and `3 2 2 1` show most mistakes.
2. If the proof doesn't come, draw four points v, a, b, c. Draw the two games that are there, and look for two games that could replace them.
3. If you forget the priority queue, sort in each round. It's the same algorithm, and you can improve it afterwards.

## 9. Interviewer challenges

### About the greedy choice

#### Does the player who chooses have to be the one with the largest wish?

**What they are testing:** whether you know which part of the rule the proof uses.

**How to reason:** go through the exchange. Where did I use that v has a large wish?

**What I say:** "Nowhere. The proof compares only a and b, the possible opponents. So any player may choose, as long as they take the opponents with the largest wishes. I take the largest one because then both come from the same queue. It also makes the check for impossible easy."

**Nuance:** the opposite is not allowed. If the opponents are the ones with the smallest wishes, `2 2 1 1` fails: player 1 takes players 3 and 4, and player 2 is left alone with wish 2.

#### How do you know that IMPOSSIBLE is right, and not only a weakness of your method?

**What they are testing:** the difference between "I found nothing" and "there is nothing".

**How to reason:** a round keeps this property: if a plan exists before the round, one exists after it.

**What I say:** "The exchange shows that a solvable input stays solvable after each round. If the program gets stuck, the current wishes can't be fulfilled. Then the wishes before the last round couldn't be either, and so on back to the input."

**Nuance:** there is also a direct condition by Erdős and Gallai: the sum is even, and for each k, the k largest wishes together are at most k(k − 1) plus the sum of min(k, x) over all other players. It decides without building games. I use it as an independent check in the tests of this page.

### About the implementation

#### Why don't you put a partner back immediately?

**What they are testing:** whether you see that the queue has no memory of who has met whom.

**How to reason:** try `3 2 2 1`, where the partner stays at the top after minus one.

**What I say:** "Player 1 wants three partners. The first one is player 2, with wish 2. If player 2 goes back with wish 1, they can be on top again and meet player 1 a second time. While all partners are outside the queue, this can't happen. And between rounds it can't happen either, because the top player never returns."

**Nuance:** on some inputs the mistake doesn't show. Example 1 still gives a valid plan. So test with an input in which the second wish is also large.

#### Can you do it without the logarithm?

**What they are testing:** whether you use the special form of the keys.

**How to reason:** the keys are whole numbers up to n − 1, and they change only by minus one.

**What I say:** "Yes. One linked list per wish. The highest wish never grows, so a pointer to it moves only down. For the partners, I walk down from there. A round with d games costs O(d), so everything is O(n + S)."

**Nuance:** the walk looks as if it could pass many empty piles. But it starts at pile d and has only d piles below it, and the round prints d games anyway.

## 10. Follow-up questions the interviewer might ask

**"Only tell me whether a plan exists."**
Sort the wishes and check the condition of Erdős and Gallai with running sums. O(n) after a counting sort, O(n) space. The first program does it too, without storing games.

**"Two players may meet several times."**
Then the rule changes completely. It works exactly if the sum is even and the largest wish is at most the sum of all others. Write each player's name x_i times into a list, grouped by player, and pair position i with position i + S/2. No group is longer than S/2, so nobody meets themselves. O(n + S) time and space.

**"There are two teams, and games are only between the teams."**
The same greedy works: take a player of team A and give them the players of team B with the largest open wishes. The sums of both teams must be equal. O((n + S) log n) time, O(n) space.

**"Some pairs refuse to play."**
Then the exchange can create a forbidden game, and the greedy proof breaks. For two teams this is a flow problem, as in [[cses-school-dance|School Dance]] with larger capacities. For one group it's a harder matching problem that I wouldn't code in an interview.

**"The plan should be connected: everybody can be reached over games."**
First build any plan. If it has several parts, take a game that lies on a circle in one part, and a game of another part, and exchange their partners. This joins two parts. It needs no wish of 0 and at least n − 1 games. Finding the parts and circles takes O(n + S) with a search, plus the exchanges.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking an even sum as proof that it's possible.** `2 2 0` and `3 3 1 1` have even sums and no solution.
- **Giving the top player the smallest wishes, "to get rid of them".** `2 2 1 1` then ends with `IMPOSSIBLE`, although there is a plan (verified).
- **Sorting only once at the start.** After the first round, the order may be wrong. For `2 2 2 2`, the program without a new sort prints `IMPOSSIBLE` (verified).
- **Claiming that greedy is right because it worked on the example.** The first example also works with the smallest partners first (verified). It proves nothing.

### Implementation mistakes

> [!MISTAKE] Putting a partner back before all partners are chosen
> For `3 2 2 1`, the program prints the games `1 2`, `1 3`, `1 2`, `3 4` (verified). Players 1 and 2 meet twice. The counts are right, so a test that only counts games doesn't notice it.

- **Keeping players with wish 0 in the queue without checking for them.** For `2 2 0`, the program prints `1 2`, `1 3`, `2 3` (verified), so player 3 has two games but wanted none.
- **No check of the queue size.** For `2 2 0`, `remove()` throws a `NoSuchElementException` (verified).
- **No check for wishes of n or more in Approach 4.** For `5 1 1 1`, it ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Changing the wish of an entry inside the queue.** Java's `PriorityQueue` doesn't notice it and doesn't move the entry. Take it out, change it, and put it back.
- **Printing the number of games after the games.** The count comes first, so collect the games in a `StringBuilder`.

## 12. Pattern recognition

**The pattern:** build a graph with given numbers of neighbours. Serve the most demanding element first, with the most demanding partners, and prove by an exchange that this is safe.

**Signals in the problem statement:**

- "Each one wants exactly this many partners", and each pair at most once.
- Any valid solution is accepted.
- The sum of the wishes is limited, not only n. This allows work per game.
- A careless choice can lead to a dead end, but small examples show which elements are critical.

**Related problems in this list:**

- [[nc-task-scheduler|Task Scheduler]]: also serves the largest remaining count first, with a queue or with counts.
- [[nc-reorganize-string|Reorganize String]]: takes the two most frequent letters, and must not put a letter back too early.
- [[cses-grid-coloring-i|Grid Coloring I]]: another construction where a local choice is always possible, and the proof says why.
- [[cses-school-dance|School Dance]]: pairs with restrictions, where greedy is not enough and augmenting paths are needed.
- [[cses-raab-game-i|Raab Game I]]: decide first when a construction exists, then build it directly.

**Takeaway:** if elements need different partners, the ones with the largest needs are the bottleneck. Match them with each other first, and defend the choice by swapping two pairs.

## 13. 60-second revision card

**Key insight:** if a plan exists, then one exists in which the chosen player meets the d players with the largest wishes. Two games can be exchanged without changing anybody's count.

**Invariant:** before each round, the open wishes can be fulfilled if and only if the original wishes can. The players in the queue have not met each other yet, so every pair among them is still free.

**Complexity:** O((n + S) log n) time, O(n) space. With piles O(n + S).

**Code skeleton:**

```java title="Chess Tournament with a priority queue"
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), count = 0;
        PriorityQueue<int[]> waiting = new PriorityQueue<>((p, q) -> q[0] != p[0] ? q[0] - p[0] : p[1] - q[1]);
        for (int i = 1; i <= n; i++) waiting.add(new int[]{in.nextInt(), i});
        StringBuilder games = new StringBuilder();
        while (!waiting.isEmpty()) {
            int[] top = waiting.remove();
            List<int[]> partners = new ArrayList<>();
            for (int i = 0; i < top[0]; i++) {
                if (waiting.isEmpty() || waiting.peek()[0] == 0) {
                    System.out.println("IMPOSSIBLE");
                    return;
                }
                partners.add(waiting.remove());
            }
            for (int[] partner : partners) {
                partner[0]--;
                waiting.add(partner);
                games.append(top[1]).append(' ').append(partner[1]).append('\n');
                count++;
            }
        }
        System.out.print(count + "\n" + games);
    }
}
```

The skeleton keeps players with wish 0 in the queue and checks for them instead. It uses `Scanner` to stay short. For the real limits, read with `StreamTokenizer`.

**Main traps:**

- Put partners back only after all of them are chosen.
- An even sum is not enough.
- A wish may be larger than n − 1.
- Sort again, or use a queue: the order changes after each round.

**What to say in one breath:** "I take the player with the most open games and match them with the players who have the next most open games. An exchange of two games shows that this never destroys a solution. A priority queue gives me the largest wishes, and I put the partners back only after all of them are chosen. If there are too few partners, it's impossible. S log n in total."
