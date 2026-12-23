---
problemId: cses-coding-company
title: Coding Company
source: cses
sourceUrl: https://cses.fi/problemset/task/1665
difficulty: hard
patterns: [additional, dp, knapsack, sorting, counting, memoization]
relatedLessons: [a11-knapsack, a11-memoization, a11-2d-dp, a3-comparator-sorting, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

A company has n coders, and each coder has a skill level. Divide all coders into teams. A team has one or more members. The penalty of a team is the skill level of its best member minus the skill level of its worst member. Count the divisions for which the penalties of all teams add up to at most x. Print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3 2` and the skill levels `2 5 3`
- Output: `3`
- Why: there are five divisions of three people. These three have a penalty sum of at most 2: {2}, {5}, {3} with 0; {2, 3}, {5} with 1; {3, 5}, {2} with 2. The other two are {2, 5}, {3} and {2, 3, 5}, both with 3.

**Example 2** (an extra example)

- Input: `4 4` and the skill levels `1 2 4 7`
- Output: `7`
- Why: 15 divisions exist, and seven of them have a penalty sum from 0 to 4. For instance {1, 2}, {4, 7} costs 1 + 3 = 4.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- 0 ≤ x ≤ 5000.
- 0 ≤ t_i ≤ 100 for each skill level t_i.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is a hard problem. It is normal to need a hint. The final program is short, but the idea behind it is unusual.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write down all five divisions for the skill levels 2, 3, 5, with their penalties.
3. Which two members of a team decide its penalty? What do the other members change?
4. Write a slow program that tries all divisions. Keep it for testing.
5. Suppose you handle the coders in some order. What do you have to remember about the teams that exist so far? Try to make this list as short as possible.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The answer does not depend on the order of the coders in the input. So choose an order that helps you. In which order do you meet the worst member of a team first and the best member last?

> [!HINT] Hint 2: the kind of tool you need
> Go from weak to strong. A team is "open" if it still waits for more members. All open teams look the same to the next coder, so their number is enough. Count with a table whose indices are the number of open teams and the penalty so far.

> [!HINT] Hint 3: almost the whole plan
> Sort. When you move from one coder to the next, the skill level grows by some gap. Each open team gets wider by this gap, so add (open teams) times (gap) to the penalty. Then the new coder has four choices: be a team alone, start an open team, join an open team that stays open, or join an open team and close it. The last two can be done with any of the open teams. At the end no team may be open.

**Check yourself before revealing the walkthrough**

- [ ] `3 2` with `2 5 3` gives 3
- [ ] `3 1` with `5 5 5` gives 5, not 1
- [ ] `2 99` with `0 100` gives 1, and `2 100` with the same levels gives 2
- [ ] 100 coders and x = 5000 finish within a second
- [ ] I can say why the number of open teams is enough, and why I need not know who is in them

## 3. Interview script: understand the problem (≈5 min)

**Me:** I put every coder into one team, and I count the ways. May a team have only one member?

**Interviewer:** Yes. What is its penalty then?

**Me:** The best and the worst are the same person, so 0. That means there is always at least one valid division: everybody works alone. Now, do teams have names? Is "A with B, C alone" different from "C alone, A with B"?

**Interviewer:** No names. A division is only about who works with whom.

**Me:** And if two coders have the same skill level, are they still different people?

**Interviewer:** Yes. What does that mean for three coders with level 5?

**Me:** All five divisions of three people count, even though the numbers look the same. Good, so I mustn't merge equal levels. How large is n?

**Interviewer:** Up to 100, and the levels go from 0 to 100.

**Me:** Let me look at the example by hand. I sort the levels, that makes the penalties easy to see on a line.

```text
level              2   3       5      penalty
{2} {3} {5}        o   o       o      0
{2,3} {5}          o---o       o      1
{3,5} {2}          o   o-------o      2
{2,5} {3}          o-----------o      3    too much (3 sits alone inside)
{2,3,5}            o---o-------o      3    too much
```

**Me:** Each team is a line from its worst to its best member, and the penalty is the length of the line. A member in the middle costs nothing extra. I think that's the heart of the problem.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | The number of divisions explodes: 15 people have 1,382,958,545 of them. I can't list them. But n · n · x is only 5 · 10^7, so a table is possible. |
| 0 ≤ x ≤ 5000 | The penalty can be an array index. |
| 0 ≤ t_i ≤ 100 | A team with a penalty above 0 has two or more members, so there are at most 50 of them, with at most 100 each. No division costs more than 5000. |
| Modulo 10^9 + 7 | I reduce while counting. Products need `long`. |
| Time limit 1 s | About 10^8 simple steps, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Teams have no names or order | I must create each division in one way only. |
| One person can be a team | "Alone" is a choice of its own, with penalty 0. |
| Coders with equal levels are different people | When a coder joins, it matters which team, so I multiply by the number of teams. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order in the input has no meaning | I may sort. The set of divisions and their penalties stay the same. |
| All levels are on one line | I read one line and split it. |

### Edge cases I will keep in mind

- One coder: `1 0` with level `7`, answer 1.
- x = 0 with different levels: `3 0` with `2 5 3`, answer 1.
- Equal levels: `3 1` with `5 5 5`, answer 5.
- One below the needed penalty, `2 99` with `0 100`, and exactly the penalty, `2 100`.
- The largest case: 100 coders, x = 5000.

## 4. Think out loud: from first idea to best solution

> "First I place the coders one by one into teams and look at every division. To get faster I must forget something about the teams. If I sort the coders, a team is decided by its first and its last member, and I need to know only how many teams are still open. That gives a recursion with three numbers, and it repeats itself, so I store the results. At the end I change the moment when I pay for a team: a little at every step instead of everything at the ends. Then the penalty never goes down, and I can throw away everything above x."

Two words from [[a11-memoization|dynamic programming]] are used below. A **state** is the information that is needed to finish the job. **Memoization** means storing the answer of each state, so that it is worked out once. [[cses-dice-combinations|Dice Combinations]] explains both from the beginning.

### Approach 1: Build every division (too slow)

#### What I say out loud

> "I take the coders one by one. Each coder joins one of the existing teams or starts a new team. For each team I remember its lowest and highest level. When all coders are placed, I add up the penalties and compare with x."

#### Intuition

The first coder must start a team. The second one has two choices, and so on. "Start a new team" is allowed only once per step, because new teams have no names. This way every division is built once.

```mermaid title="All divisions of the coders 2, 5, 3 (in input order)"
flowchart TD
    A["{2}"] -->|5 joins| B["{2,5}"]
    A -->|5 starts a team| C["{2} {5}"]
    B -->|3 joins| D["{2,5,3}: penalty 3, no"]
    B -->|3 new| E["{2,5} {3}: penalty 3, no"]
    C -->|3 joins the first| F["{2,3} {5}: penalty 1, yes"]
    C -->|3 joins the second| G["{2} {5,3}: penalty 2, yes"]
    C -->|3 new| H["{2} {5} {3}: penalty 0, yes"]
```

Notice that the number of choices depends on the number of teams. With k teams there are k + 1 choices. That is why the tree grows faster than 2^n.

#### Algorithm

1. `place(i, teams)`: coders 0 to i − 1 already sit in `teams` teams.
2. If all coders are placed, add up `high - low` over the teams. Return 1 if the sum is at most x, else 0.
3. For each team k: remember its `low` and `high`, let coder i join, call `place(i + 1, teams)`, then put the old values back.
4. Start a new team with coder i, and call `place(i + 1, teams + 1)`.

#### Why it is correct

- **Every division is built:** take any division. Add the coders in input order. Each one either is the first of their team, which is the "new" choice, or joins a team that exists.
- **No division is built twice:** the teams are numbered by their first member. So a division has one numbering only, and only one path leads to it.
- **The undo step:** after the call for team k, `low[k]` and `high[k]` are as before. So the next choice starts from the same situation.

#### Dry run

`3 2` with `2 5 3`. The rows are the leaves of the tree in the order of the calls. A team is shown as [low, high].

| Leaf | Teams | Penalty sum | At most 2? | Undo before the next leaf |
|---|---|---|---|---|
| 1 | [2, 5] | 3 | no | 3 leaves, the team is [2, 5] again |
| 2 | [2, 5] [3, 3] | 3 | no | 3 leaves; then 5 leaves, the team is [2, 2] |
| 3 | [2, 3] [5, 5] | 1 | yes | 3 leaves, the first team is [2, 2] |
| 4 | [2, 2] [3, 5] | 2 | yes | 3 leaves, the second team is [5, 5] |
| 5 | [2, 2] [5, 5] [3, 3] | 0 | yes | |

Nine calls in total. It prints `3`.

#### Java code

```java title="Approach 1: build every division (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int n, x;
    static int[] skill, low, high;                          // low[k], high[k]: worst and best in team k

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        x = Integer.parseInt(st.nextToken());
        skill = new int[n];
        low = new int[n];
        high = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) skill[i] = Integer.parseInt(st.nextToken());
        System.out.println(place(0, 0) % 1_000_000_007);
    }

    /** Coders 0..i-1 already sit in some teams. Returns the number of valid ways to place the rest. */
    static long place(int i, int teams) {
        if (i == n) {
            int penalty = 0;
            for (int k = 0; k < teams; k++) penalty += high[k] - low[k];
            return penalty <= x ? 1 : 0;
        }
        long ways = 0;
        for (int k = 0; k < teams; k++) {                   // join team k
            int oldLow = low[k], oldHigh = high[k];
            low[k] = Math.min(oldLow, skill[i]);
            high[k] = Math.max(oldHigh, skill[i]);
            ways += place(i + 1, teams);
            low[k] = oldLow;                                // undo
            high[k] = oldHigh;
        }
        low[teams] = high[teams] = skill[i];                // start a new team
        return ways + place(i + 1, teams + 1);
    }
}
```

#### Time complexity

The number of divisions of n people is called the **Bell number** B(n). There is one leaf for each, and a leaf costs up to n steps. So the time is **O(n · B(n))**. I counted 142,418 calls for n = 10 and 5,034,585 calls for n = 12. B(20) is already 51,724,158,235,372. That is hopeless for n = 100.

#### Space complexity

**O(n)**: the arrays `low` and `high`, and a call stack of depth n + 1.

#### The bridge to the next approach

> "I carry the lowest and highest level of every team around. That's far too much information, nearly every path has its own. What do I really need? Suppose the coders come sorted, from weak to strong. Then the first member of a team is its worst, and the last member is its best. The penalty is last minus first. I can pay it in two parts: subtract the level when a team starts, and add the level when it ends. After that, I don't have to know when a team started. I only have to know how many teams wait for more members. Those I'll call open teams."

### Approach 2: Sort, and count only the open teams (too slow)

#### What I say out loud

> "I sort. For each coder I decide which role they have in their team: the only member, the first, one in the middle, or the last. First means: minus the level. Last means: plus the level. The only member and the middle ones pay nothing. If a coder joins an open team, there are as many choices as there are open teams, so I multiply."

#### Intuition

There are four roles. Here is what each of them does to the two numbers that I keep. `open` is the number of open teams, and `balance` is everything paid so far.

| Role of the coder with level t | `open` | `balance` | In how many ways? |
|---|---|---|---|
| the only member of a team | stays | stays | 1 |
| in the middle: joins an open team, which stays open | stays | stays | `open` |
| the first member of a team with two or more | + 1 | − t | 1 |
| the last member: joins an open team and closes it | − 1 | + t | `open` |

The first two rows lead to the same numbers. So together they are one step with `open + 1` ways.

Look at one division for the levels 1 2 4 7: the teams are {1, 4} and {2, 7}.

```text
coder       1          2          4          7
role        first      first      last       last
open        1          2          1          0
balance     -1         -3         +1         +8      = (4 - 1) + (7 - 2)
```

Notice that the balance gets negative on the way. It is not yet a penalty, because two teams are paid only in part. At the end, when no team is open, it is the true sum.

And why "times `open`"? When 4 comes, two teams are open: the one with 1 and the one with 2. The coder may close either. For the count, it is not important which team is which. It is important that there are two different possibilities.

#### Algorithm

1. Sort the levels.
2. `decide(i, open, balance)` returns the number of ways to finish when the coders from i on are left.
3. If more teams are open than coders are left, return 0. They can't all be closed.
4. If no coder is left, return 1 if `balance` is at most x, else 0.
5. Otherwise add up the three steps: `(open + 1)` times the call with the same numbers, once the call with one more open team, and `open` times the call with one fewer.

#### Why it is correct

- **Every division gives one list of roles:** in sorted order each member of a team is its only, first, middle or last member. For equal levels, the order after sorting decides who is first. Any fixed order works, because the difference between equal levels is 0.
- **Every list of roles with choices gives one division:** "first" and "alone" create a team, and "middle" and "last" name the team that is joined. Two different choices put this coder together with different people. So nothing is counted twice.
- **The balance at the end is the penalty sum:** every team with two or more members added its last level and subtracted its first. A team of one paid 0.
- **At the end `open` is 0:** step 3 with no coders left returns 0 for every `open` above 0.

#### Dry run

Levels sorted: 2 3 5, x = 2. The tree shows every state that was not rejected by step 3. The numbers in a box are `open` and `balance`.

```mermaid title="decide for the levels 2, 3, 5 with x = 2"
flowchart TD
    A["open 0, balance 0: 3 ways"] -->|"2: alone"| B["open 0, balance 0: 2 ways"]
    A -->|"2: first"| C["open 1, balance -2: 1 way"]
    B -->|"3: alone"| D["open 0, balance 0: 1 way"]
    B -->|"3: first"| E["open 1, balance -3: 1 way"]
    C -->|"3: middle"| F["open 1, balance -2: 0 ways"]
    C -->|"3: last"| G["open 0, balance 1: 1 way"]
    D -->|"5: alone"| H["balance 0: valid"]
    E -->|"5: last"| I["balance 2: valid"]
    F -->|"5: last"| J["balance 3: too much"]
    G -->|"5: alone"| K["balance 1: valid"]
```

The code merges "alone" and "middle" into one call with the factor `open + 1`. For the state "open 1, balance −2" the returns are:

| Step for coder 3 | Call | Returns | Factor | Sum |
|---|---|---|---|---|
| alone, or into the middle | open 1, balance −2 | 0 | 2 | 0 |
| first of a new team | open 2, balance −5 | 0, two teams but one coder left | 1 | 0 |
| last of an open team | open 0, balance 1 | 1 | 1 | 1 |

So this state returns 1, and the start returns 1 · 2 + 1 = 3. There were 18 calls, the rejected ones included. It prints `3`.

#### Java code

```java title="Approach 2: sort and count the open teams (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;
    static int n, x;
    static int[] skill;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        x = Integer.parseInt(st.nextToken());
        skill = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) skill[i] = Integer.parseInt(st.nextToken());
        Arrays.sort(skill);
        System.out.println(decide(0, 0, 0));
    }

    /** Ways to finish, if coders i..n-1 are left, "open" teams wait for more, and "balance" was paid. */
    static long decide(int i, int open, int balance) {
        if (open > n - i) return 0;                         // not enough coders left to close them all
        if (i == n) return balance <= x ? 1 : 0;
        int t = skill[i];
        long ways = (open + 1) * decide(i + 1, open, balance);          // alone, or into the middle
        ways += decide(i + 1, open + 1, balance - t);                   // first of a new open team
        if (open > 0) ways += open * decide(i + 1, open - 1, balance + t); // last of an open team
        return ways % MOD;
    }
}
```

#### Time complexity

**At most O(3^n)**: each call makes up to three more. I counted 12,421 calls for n = 10, where Approach 1 needs 142,418. For n = 15 there were 1,843,500 and for n = 18 there were 39,435,465. Each additional coder makes it about 2.8 times slower. For n = 100 this is still impossible.

#### Space complexity

**O(n)** for the sorted array and the call stack.

#### The bridge to the next approach

> "Now each call has only three numbers. The coder i is between 0 and 99, there are at most 50 open teams, and the balance is between −5000 and 5000. That's a limited number of different calls. But the recursion makes billions of them, so it must ask the same things many times. I store the answers."

### Approach 3: Store the answer of each state (needs a large table)

#### What I say out loud

> "The result depends only on i, `open` and `balance`. I keep a table with one place for each combination. The balance can be negative, and an array index can't, so I add 5000 to it. Before computing I look into the table."

#### Intuition

Two different beginnings can lead to the same state. Take four coders with level 5 and look after two of them. The states show no trace of the way there:

```text
coder 1 alone, coder 2 alone              -> open 0, balance 0
coder 1 first, coder 2 last (a pair)      -> open 0, balance 0
```

Notice that the future is the same for both, because the rest never looks back. In this small case, 5 of the 21 calls are answered from the table. With 100 coders it is most of them.

How large must the table be?

- **Open teams:** each open team has a member already, and needs one more. So 2 · `open` ≤ n, and `open` is at most 50.
- **The balance from below:** at most 50 open teams were started, each with at most −100. So it is at least −5000.
- **The balance from above:** closed teams have paid their full penalty, and that is at most 5000 in total. Open teams only make it smaller.

#### Algorithm

1. Sort. Make the table `memo[n][n/2 + 1][10001]` and fill it with −1.
2. `remember` does the same as `decide`. After the two simple cases it looks at `memo[i][open][balance + 5000]` and returns a known value.
3. Otherwise it computes the sum of the three steps, stores it and returns it.

#### Why it is correct

It is the same calculation as in Approach 2. A stored value may be reused, because the method reads nothing else that changes: only i, `open`, `balance`, and the fixed levels and x. The index is always inside the table, by the three limits above. The case "too many open teams" is answered before the table is read, so `open` is at most n/2 there.

#### Dry run

`4 0` with the levels `5 5 5 5`. All penalties are 0, so all 15 divisions are valid. The table is shown in the order in which the values are stored.

| Coder i | `open` | `balance` | Computed from | Stored |
|---|---|---|---|---|
| 3 | 0 | 0 | 1 · 1 + 0 | 1 |
| 3 | 1 | −5 | 2 · 0 + 0 + 1 · 1 | 1 |
| 2 | 0 | 0 | 1 · 1 + 1 | 2 |
| 2 | 1 | −5 | 2 · 1 (**read**) + 0 + 1 · 1 (**read**) | 3 |
| 1 | 0 | 0 | 1 · 2 + 3 | 5 |
| 2 | 2 | −10 | 3 · 0 + 0 + 2 · 1 (**read**) | 2 |
| 1 | 1 | −5 | 2 · 3 (**read**) + 2 + 1 · 2 (**read**) | 10 |
| 0 | 0 | 0 | 1 · 5 + 10 | 15 |

Eight values are stored, five are read again, and there are 21 calls. It prints `15`. The factor in the row for `open` = 2 is the important one: the third coder closes one of two teams, and that makes 2 ways.

For Example 1 the same program makes 18 calls, stores 7 values, and reads none. That input is too small for a repetition.

#### Java code

```java title="Approach 3: store the answer of each state (only for small n: the table is large)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final long MOD = 1_000_000_007;
    static final int SHIFT = 5000;                          // the balance is never below -5000
    static final int UNKNOWN = -1;
    static int n, x;
    static int[] skill;
    static int[][][] memo;                                  // [coder][open teams][balance + SHIFT]

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        n = Integer.parseInt(st.nextToken());
        x = Integer.parseInt(st.nextToken());
        skill = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) skill[i] = Integer.parseInt(st.nextToken());
        Arrays.sort(skill);
        memo = new int[n][n / 2 + 1][2 * SHIFT + 1];
        for (int[][] layer : memo) for (int[] row : layer) Arrays.fill(row, UNKNOWN);
        System.out.println(remember(0, 0, 0));
    }

    /** Ways to finish, if coders i..n-1 are left, "open" teams wait for more, and "balance" was paid. */
    static long remember(int i, int open, int balance) {
        if (open > n - i) return 0;
        if (i == n) return balance <= x ? 1 : 0;
        int known = memo[i][open][balance + SHIFT];
        if (known != UNKNOWN) return known;
        int t = skill[i];
        long ways = (open + 1) * remember(i + 1, open, balance);
        ways += remember(i + 1, open + 1, balance - t);
        if (open > 0) ways += open * remember(i + 1, open - 1, balance + t);
        memo[i][open][balance + SHIFT] = (int) (ways % MOD);
        return ways % MOD;
    }
}
```

#### Time complexity

**O(n · n · R)**, where R = 10,001 is the number of possible balances. The table has 100 · 51 · 10,001 ≈ 5.1 · 10^7 places, and each is computed at most once with three calls. Most places are never used: for 100 random levels and x = 5000 I counted 1,957,918 stored values and 5,797,560 calls. But all of the table must be filled with −1 first.

#### Space complexity

**O(n · n · R)**: about 5.1 · 10^7 `int` values, or 204 MB. The limit is 512 MB, so it is allowed, but it is a lot. The call stack is at most 101 deep.

#### The bridge to the next approach

> "It's fast enough for the judge, and yet I don't like two things. The table is large. And the balance goes down and up, so I can't use x until the very end: a balance of 3000 may still come down. A real penalty never comes down. So can I pay in another way, so that every payment is positive? Look at the picture with the lines. The length of a line is the sum of the gaps it crosses. Instead of paying at both ends, each open team pays the gap between two neighbouring coders, at the moment when I cross it."

### Approach 4: Pay gap by gap, with two layers (recommended)

#### What I say out loud

> "Between two neighbouring coders in sorted order there is a gap in the level. Every team that is open there gets wider by this gap. So I add open times gap, and then the new coder chooses a role, which costs nothing. The penalty only grows. As soon as it's above x, I drop the state. And each step needs only the numbers of the step before, so two layers are enough."

#### Intuition

Take again the teams {1, 4} and {2, 7}. Paying at the ends gives (4 − 1) + (7 − 2) = 8. Now the same lines, cut at every coder:

```text
level      1     2           4                 7
{1,4}      o-----------------o                      1 + 2     = 3
{2,7}            o-----------------------------o        2 + 3 = 5
gap           1        2              3
open          1        2              1
pays          1   +    4       +      3                       = 8
```

Notice that I add up the same lengths, by columns instead of by rows. In every column the cost is (number of open teams) · (gap). I need no start level for it.

What does an entry mean? `ways[open][p]` is the number of ways to give the coders so far their roles and teams, so that `open` teams are open and the penalty paid so far is p.

This is a relative of the [[cses-book-shop|0/1 knapsack]]. There, each book either uses money or not. Here, each coder makes one of a few choices, and the resource is the penalty.

#### Algorithm

1. Sort the levels. Start with `ways[0][0] = 1`: nobody placed, nothing paid.
2. For each coder i, make an empty layer `next`. The gap is `skill[i] - skill[i - 1]`, and 0 for the first coder.
3. For each entry `ways[open][p]`: the new penalty is q = p + `open` · gap. If q is above x, drop it.
4. Otherwise add to `next[open][q]` the value times `open + 1`, to `next[open + 1][q]` the value, and to `next[open - 1][q]` the value times `open`.
5. At the end, add up `ways[0][p]` for all p from 0 to x.

#### Why it is correct

**Invariant:** after coder i, `ways[open][p]` is the number of ways to form teams from the coders 0 to i, some of them marked as open, with exactly `open` marked teams. Here p is the sum over all teams of (level of the last member so far, or the level of coder i if the team is open) minus (level of the first member).

- **The cost step:** when I go from coder i − 1 to coder i, the end of every open team moves from the old level to the new one. That adds the gap once for each open team. Closed teams don't change.
- **The role step:** it costs nothing, because the new coder has exactly the current level. A team that starts here has length 0. A team that ends here has already paid up to this level.
- **Complete and without repetition:** the roles are those of Approach 2, with the same factors.
- **Dropping is safe:** all later payments are 0 or more. A penalty above x can never get back to x.
- **The end:** only divisions without open teams are finished. `ways[0][p]` holds those with the penalty p, and every p up to x is allowed.
- **At most n/2 open teams:** a state with more could never close them all, so it adds nothing to `ways[0]`.

**The 20-second version to say to the interviewer:**

> "I sort the coders. A team is open if it waits for a stronger member. When I move on to the next coder, each open team gets wider by the difference in level, so the penalty grows by open times difference. Then the coder is alone, starts a team, joins an open one, or closes one, and the last two have as many options as there are open teams. I count by number of open teams and penalty. In the end I add up the entries with no open team."

#### Dry run

Example 1, sorted 2 3 5, x = 2. Here `most` is 1. A row is `ways[open]` for the penalties 0, 1, 2.

| Coder | Gap | What each open team pays | `ways[0]` after | `ways[1]` after |
|---|---|---|---|---|
| start | | | `1 0 0` | `0 0 0` |
| 2 | 0 | nothing | `1 0 0` | `1 0 0` |
| 3 | 1 | 1 for the row `ways[1]` | `1 1 0` | `1 2 0` |
| 5 | 2 | 2 for the row `ways[1]` | `1 1 1` | `1 1 2` |

Take the last row step by step. The entries come from the row before it:

| From | Value | New penalty | To `ways[0]` | To `ways[1]` |
|---|---|---|---|---|
| open 0, p = 0 | 1 | 0 | + 1 · 1 at 0 (alone) | + 1 at 0 (first) |
| open 0, p = 1 | 1 | 1 | + 1 · 1 at 1 (alone) | + 1 at 1 (first) |
| open 1, p = 0 | 1 | 0 + 1 · 2 = 2 | + 1 · 1 at 2 (last) | + 1 · 2 at 2 (alone or middle) |
| open 1, p = 1 | 2 | 1 + 1 · 2 = 3 | dropped, above 2 | dropped |

The answer is 1 + 1 + 1 = `3`: one division with penalty 0, one with 1, one with 2. The row `ways[1]` is ignored. Those teams would still wait for a member.

#### Java code

```java title="Approach 4: pay gap by gap, with two layers (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), x = Integer.parseInt(st.nextToken());
        int[] skill = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) skill[i] = Integer.parseInt(st.nextToken());
        Arrays.sort(skill);

        int most = n / 2;                                   // more open teams could never be closed
        long[][] ways = new long[most + 1][x + 1];          // [open teams][penalty so far]
        ways[0][0] = 1;
        for (int i = 0; i < n; i++) {
            int gap = i == 0 ? 0 : skill[i] - skill[i - 1];
            long[][] next = new long[most + 1][x + 1];
            for (int open = 0; open <= Math.min(i, most); open++) {
                int extra = open * gap;                     // every open team gets wider by the gap
                for (int p = 0; p + extra <= x; p++) {
                    if (ways[open][p] == 0) continue;
                    long w = ways[open][p] % MOD;
                    int q = p + extra;
                    next[open][q] += w * (open + 1);                    // alone, or into the middle
                    if (open < most) next[open + 1][q] += w;            // first of a new open team
                    if (open > 0) next[open - 1][q] += w * open;        // last of an open team
                }
            }
            ways = next;
        }
        long total = 0;
        for (long w : ways[0]) total += w % MOD;            // no team may still be open
        System.out.println(total % MOD);
    }
}
```

#### Time complexity

**O(n² · x)**: n coders, at most n/2 + 1 values for `open`, and x + 1 penalties. For the largest input that is 100 · 51 · 5001 ≈ 2.6 · 10^7 steps with three additions each. This is far below the rough 10^8 per second. The states that are really used are fewer: 4,437,147 for 100 random levels with x = 5000. Sorting costs O(n log n), which is tiny here.

#### Space complexity

**O(n · x)**: two layers of 51 · 5001 `long` values, about 2 MB each. (A new layer is made for each coder, and the old ones are collected as garbage.)

## 5. Comparison table

n = the number of coders, x = the largest allowed penalty, R = 10,001 possible balances, B(n) = the number of divisions of n people. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every division | O(n · B(n)) | O(n · B(n)) | O(n) |
| 2. Count the open teams | O(3^n) | O(3^n) | O(n) |
| 3. Store the answer of each state | O(n² · R) | O(n² · R) | O(n² · R), about 204 MB |
| 4. Pay gap by gap, two layers | O(n² · x) | O(n² · x) | O(n · x), about 4 MB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every division | Needs no idea, shows the real teams | Hopeless from about 15 coders | To test the others |
| 2. Count the open teams | Shows the state in its purest form | Still exponential | As the step that explains the four roles |
| 3. Store each state | Small change to Approach 2 | Large table, negative balances need a shift | If you have the recursion and little time |
| 4. Pay gap by gap | Small, fast, no negative numbers, can stop at x | The idea of paying per gap must be explained | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it in two parts: first the open teams with the four roles, then the payment per gap. Each part can be understood alone.

**If you don't find the gaps:** Approach 3 is a complete solution within these limits. Say that the table has 204 MB, and that you would like to get rid of the negative balances. A good interviewer will help from there.

**Is it optimal?** I don't know a proof that nothing is faster. O(n² · x) is the usual solution for these limits, and with 2.6 · 10^7 steps there is no need for more.

**When another one is better in practice:** Approach 1, if n is at most about 10 and the divisions themselves are wanted.

**Where to stop:** after two layers. One could update a single layer in place, but the three targets make the order of the updates delicate. The gain is 2 MB.

## 7. Interview script: code it and test it

### What I say while coding

> "First I sort. The whole method depends on it. Without the sorting, a gap would be negative."

> "`most` is n / 2. An open team has one member and needs another one, so more open teams can never all be closed."

> "The gap of the first coder is 0. There are no open teams yet, so it would be multiplied by 0 anyway."

> "The loop over p stops when p + extra is above x. That's where I drop the states that are too expensive."

> "I reduce `w` once when I read it. One target gets at most three summands per coder, each below 51 · 10^9. A `long` holds that easily. An `int` doesn't."

> "At the end I add only the row with no open team, and in it all penalties up to x."

### Testing out loud

**A normal case, Example 1:** the final row is `1 1 1`. It prints `3`. Correct.

**One coder, `1 0` with `7`:** `most` is 0. The only entry goes to itself with the factor 1. It prints `1`. Correct.

**x = 0 with different levels, `3 0` with `2 5 3`:** after each coder both rows are `1`. In the steps with the gaps 1 and 2, the state with one open team is dropped. It prints `1`: everybody alone. Correct.

**Equal levels, `3 1` with `5 5 5`:** all gaps are 0. `ways[0][0]` is 1, 2, 5 after the three coders, and `ways[1][0]` is 1, 3, 8. It prints `5`. Correct.

**One below the penalty, `2 99` with `0 100`:** after the second coder the open team would have to pay 100, so it is dropped. It prints `1`. Correct.

**Exactly the penalty, `2 100` with `0 100`:** now q = 100 is allowed. `ways[0]` has a 1 at penalty 0 and a 1 at penalty 100. It prints `2`. Correct.

**The largest case:** 50 coders with level 0, 50 with level 100, and x = 5000. No division costs more, so the answer is the number of all divisions of 100 people, modulo 10^9 + 7: `193120002`. I compared it with a separate calculation of the Bell number. Correct.

**Official tests:** the site stores 12 CSES tests. Approaches 3 and 4 pass all of them. Approaches 1 and 2 were run only on the nine tests with at most 10 coders, and they pass those.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Teams of one, no names, equal levels are different people |
| By hand | 4 min | Five divisions, drawn as lines |
| Slow idea | 3 min | Join or start a team; why it explodes |
| Open teams | 10 min | Sorting, four roles, the factors |
| Paying per gap | 7 min | Cut the lines at each coder |
| Code | 7 min | Three targets and the final sum |
| Test | 4 min | Example 1 and 5 5 5 |
| Challenges and follow-ups | 6 min | Factors, bounds, the balance version |

**Where the time should go:** into the four roles. If the table with `open`, cost and factor is right, the code follows line by line.

**If you get stuck:**

1. Draw the teams as lines on a sorted axis. Ask what you see if you cover the part to the right.
2. Forget the penalty. Count all divisions with the state "number of open teams". Compare with 1, 2, 5, 15. Then add the penalty as a second index.
3. If the result is wrong, test with equal levels and x = 0. Then only the factors matter, not the costs.
4. If the gaps don't come to mind, code the version with the balance. It solves the problem.

## 9. Interviewer challenges

### About the state

#### You never store which team is open. How can you be sure that you count the right thing?

**What they are testing:** whether you understand what a state may forget.

**How to reason:** does any later cost or choice depend on who is in the open teams?

**What I say:** "The later cost of an open team depends only on where the line is now, and that's the same place for all of them. It doesn't depend on the start, because that part is paid already. The number of later choices depends only on how many teams are open. So two situations with the same number and the same penalty have exactly the same futures. When a coder joins, I multiply by the number of open teams, because joining different teams gives different divisions."

**Nuance:** if the penalty were, for example, the square of the difference, this would fail. Then the cost of a further step depends on the present length of each team.

#### Why is "alone" separate from "open a team and close it at once"?

**What they are testing:** whether you count each division once.

**How to reason:** what does "open" promise?

**What I say:** "Open means: at least one more member will come. So a team that is opened has two or more members in the end. A coder who stays alone never opens a team. If I also allowed closing a team without a new member, I'd count the teams of one twice."

**Nuance:** another definition is possible: every coder joins or opens, and closing is a separate free step. It gives a right answer too, if it is used consistently. Mixing both definitions is the mistake.

### About the costs

#### Prove that open times gap gives the sum of the penalties.

**What they are testing:** the central idea, in a precise form.

**How to reason:** write one penalty as a sum over the gaps.

**What I say:** "In sorted order, the difference between the last and the first member of a team is the sum of all gaps between them. A gap is inside this range exactly when the team is open while I cross it. So if I add up, over all gaps, the gap times the number of open teams, each team contributes its own range. It's the same sum in a different order."

**Nuance:** changing the order of a double sum is a general trick. Ask who pays at each moment, not what each object costs in total. More on such steps is in [[a14-deriving-optimization|the lesson on deriving an optimization]].

#### What is the gain compared with the version that pays at the ends? Both are fast enough.

**What they are testing:** whether you can judge a design and not only a time limit.

**How to reason:** compare the range of the second index, and the moment when x can be used.

**What I say:** "The balance runs from −5000 to 5000, so it needs twice the range and a shift. More important: with gaps, the penalty never falls, so I can cut at x. The work depends on x and not on the size of the levels. If the levels went up to 10^9 and x stayed at 5000, the version with the balance would need a table with 10^11 columns. The version with gaps wouldn't change at all, apart from using `long` for the product."

**Nuance:** the balance version can still be stored in a hash map of reachable states. But the cut at x is missing there, unless the start levels are used again.

## 10. Follow-up questions the interviewer might ask

**"Each team must have at least two members."**
Leave out the choice "alone". The step with unchanged `open` then has the factor `open` instead of `open + 1`. O(n² · x) time and O(n · x) space. For three coders with equal levels the result is 1: all together.

**"There must be exactly k teams."**
Add a third index: the number of teams started so far. The choices "alone" and "first" raise it by one. O(n² · k · x) time and O(n · k · x) space, which is too much for the largest limits, but fine for small k.

**"What is the smallest penalty sum with exactly k teams?"**
No counting is needed. In sorted order, there is a best solution in which every team is a block of neighbours. So remove the k − 1 largest gaps. O(n log n) time and O(n) space.

**"The skill levels go up to 10^9, and x stays at most 5000."**
The same program works, if `open * gap` is calculated with `long`. The time O(n² · x) doesn't contain the levels.

**"The penalty is the number of members times the difference."**
Then a member in the middle costs something, and the cost depends on the size of the team. The number of open teams is no longer enough. I would need another idea, and I'd say so openly.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating equal levels as one coder.** With distinct levels only, `5 5 5` gives `1` instead of `5` (verified).
- **Forgetting that a coder may choose the team.** If closing a team counts as one way, whatever the number of open teams, `4 0` with `5 5 5 5` gives `14` instead of `15` (verified). Example 1 still gives 3, since at most one team can be open there and be closed.
- **Forgetting "alone".** With the factor `open` instead of `open + 1`, Example 1 gives `0` instead of `3` (verified).
- **Counting exactly x.** The task says at most x. If only `ways[0][x]` is printed, Example 1 gives `1` (verified).

### Implementation mistakes

> [!MISTAKE] Adding up all rows at the end
> Entries with open teams are not finished divisions. If all rows are added, Example 1 gives `7` instead of `3` (verified). The test `1 0` with one coder does not show this mistake.

- **Not sorting.** Then a gap can be negative. For `2 5 3` the program stops with an `ArrayIndexOutOfBoundsException` (verified).
- **`int` for the products.** Then `w * open` overflows. For the official test with n = 100 and x = 100 the program prints `945703750` instead of `242549920` (verified).
- **Changing the layer while reading it.** The entry `ways[open + 1]` would be used again for the same coder. Two layers avoid this.
- **A table without a shift for negative balances** in Approach 3. The index −3 does not exist.

## 12. Pattern recognition

**The pattern:** counting with **open groups** (also called open intervals, or connected components DP). Sort, go from left to right, and store only how many groups are not finished. Costs that depend on the first and last member are paid gap by gap.

**Signals in the problem statement:**

- Things are divided into groups, and the cost of a group is its maximum minus its minimum.
- The question asks how many ways there are, modulo a prime.
- n is about 100, and there is a second small limit such as x ≤ 5000.
- The order of the input has no meaning, so sorting is free.

**Related problems in this list:**

- [[cses-book-shop|Book Shop]]: the basic form of "things seen, resource used".
- [[cses-two-sets-ii|Two Sets II]]: counting selections with a table over sums.
- [[cses-subsets-with-fixed-average|Subsets with Fixed Average]]: another problem where a change of the quantity makes the table small.
- [[nc-target-sum|Target Sum]]: a sum that can be negative, and how to avoid that.
- [[cses-dice-combinations|Dice Combinations]]: states and stored results from the beginning.

**Takeaway:** if a group costs last minus first, sort and let every open group pay for each step. Then their number is all you need to know.

## 13. 60-second revision card

**Key insight:** in sorted order, all open teams get wider by the same gap. So the penalty grows by (open teams) · (gap), and no start level is needed.

**Invariant:** after coder i, `ways[open][p]` counts the ways to group the coders so far with `open` unfinished teams and penalty p up to the present level.

**Complexity:** O(n² · x) time, about 2.6 · 10^7 steps. O(n · x) space with two layers.

**Code skeleton:**

```java title="Coding Company with open teams"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 102 numbers to read
        int n = in.nextInt(), x = in.nextInt(), most = n / 2;
        int[] skill = new int[n];
        for (int i = 0; i < n; i++) skill[i] = in.nextInt();
        Arrays.sort(skill);
        long[][] ways = new long[most + 2][x + 1];
        ways[0][0] = 1;
        for (int i = 0; i < n; i++) {
            long[][] next = new long[most + 2][x + 1];
            for (int open = 0; open <= most; open++) {
                int extra = i == 0 ? 0 : open * (skill[i] - skill[i - 1]);
                for (int p = 0; p + extra <= x; p++) {
                    long w = ways[open][p] % 1_000_000_007;
                    next[open][p + extra] += w * (open + 1);
                    next[open + 1][p + extra] += w;
                    if (open > 0) next[open - 1][p + extra] += w * open;
                }
            }
            ways = next;
        }
        long total = 0;
        for (long w : ways[0]) total += w % 1_000_000_007;
        System.out.println(total % 1_000_000_007);
    }
}
```

**Main traps:**

- Sort first.
- Factor `open + 1` for alone or middle, `open` for last, 1 for first.
- Only entries with no open team count at the end, for all penalties up to x.
- Equal levels are different people.
- `long` for the products.

**What to say in one breath:** "I sort the coders and count by number of open teams and penalty. From one coder to the next, every open team pays the difference in level. Then the coder is alone or joins the middle of a team, open plus one ways, starts a team, one way, or closes a team, open ways. States above x are dropped, and in the end no team may be open. That's n squared times x."
