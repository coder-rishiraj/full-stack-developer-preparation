---
problemId: nc-dota2-senate
title: Dota2 Senate
source: neetcode
sourceUrl: https://leetcode.com/problems/dota2-senate/
difficulty: medium
patterns: [greedy, queue, simulation]
relatedLessons: [a10-local-vs-global, a5-queue, a5-deque]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

Senators of two parties, Radiant (`R`) and Dire (`D`), sit in a row. They act one after the other, from the first seat to the last. Then a new round begins at the first seat, and so on. A senator whose turn it is can do one of two things:

- take away the rights of one other senator, for the rest of the voting. The banned senator is skipped from then on;
- announce the victory, if all senators who still have their rights are from their own party.

Everybody plays as well as possible for their party. Which party wins? Return `"Radiant"` or `"Dire"`.

**Example 1**

- Input: `senate = "RD"`
- Output: `"Radiant"`
- Why: the first senator bans the second. In round 2 only Radiant is left.

**Example 2**

- Input: `senate = "RDD"`
- Output: `"Dire"`
- Why: the `R` can ban only one of the two `D`s. The other one bans the `R`.

**What the problem statement guarantees**

- There are between 1 and 10^4 senators.
- The string contains only `R` and `D`.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The text sounds like a difficult game. Part of the exercise is to find out how much of a game it really is.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Play `RDRDD` on paper. Cross out banned senators. Go around as often as necessary.
3. Play it again, but let the first senator ban somebody else. Does the result change?
4. Write one sentence: whom should a senator ban, and why that one?
5. Write a program that does what your hands did. Then look for the part that is slow for 10,000 senators.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> Every opponent whom you do not ban will ban somebody of your party when their turn comes. Which opponent is the most urgent one?

> [!HINT] Hint 2: the kind of tool you need
> Ban the opponent who would act next. Now you need to know, for each party, who acts next, and after acting a senator goes to the end of the line. Which data structure takes from the front and adds at the back?

> [!HINT] Hint 3: almost the whole plan
> Put the seat numbers of each party into its own queue. Compare the two fronts. The smaller number acts first and bans the other one, so the larger number disappears. The one who acted gets a new turn in the next round: add their number plus n at the back. When one queue is empty, the other party wins.

**Check yourself before revealing the walkthrough**

- [ ] `RDRDD` gives `"Radiant"`, although Dire has more senators
- [ ] `RDD` gives `"Dire"`, although Radiant begins
- [ ] `R` alone gives `"Radiant"`
- [ ] I can explain why the next opponent is the best one to ban, not only that it feels right
- [ ] I know how often each senator is handled in my program

## 3. Interview script: understand the problem (≈4 min)

**Me:** Let me say the rules back. Senators act in order of their seats, round after round. On their turn, a senator removes one opponent for good, or announces the victory if no opponent is left. Is a banned senator skipped in the same round already?

**Interviewer:** Yes. If they have not acted yet in this round, they don't get to act.

**Me:** So the first seats have an advantage. And "for good" means for all later rounds as well?

**Interviewer:** Right.

**Me:** May a senator ban anybody, or only the neighbour?

**Interviewer:** Anybody.

**Me:** Then there's a choice, and "plays as well as possible" means I have to find the best one. Could it be good to ban somebody of one's own party, or to do nothing?

**Interviewer:** What do you think?

**Me:** I can't see a reason. It would only weaken my side. I'll come back to this when I prove the rule. Let me play one example: `RDRDD`, three Dire and two Radiant.

```text
seat          0   1   2   3   4
round 1       R   D   R   D   D
seat 0 bans 1     x
seat 2 bans 3             x
seat 4 bans 0 x
round 2               R       D
seat 2 bans 4                 x
round 3               R                 Radiant announces
```

**Me:** Radiant wins with fewer senators. Each of them removed a Dire senator before that one could act. If seat 0 had banned seat 4 instead, seat 1 would have acted, and maybe the result would be different.

**Interviewer:** Try it if you like.

**Me:** If everybody bans the opponent whose turn is the furthest away, seat 0 bans 4, seat 1 bans 0, seat 2 bans 1, seat 3 bans 2. Then Dire wins. So whom you ban matters.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4 senators | A simulation with a search for every ban costs up to 10^8 steps. A search through all possible games is out of the question. |
| Only `R` and `D` | Two parties. Everyone who is not with me is against me. |
| Banned senators are skipped at once and forever | Each ban removes one senator. So there are at most n − 1 bans. |
| The order is by seat, round after round | The line behaves like a circle. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any senator can be banned, not only a neighbour | I need a rule for the choice, and a proof for it. |
| A ban counts in the current round too | Whoever acts first can prevent the turn of the other. The order of the seats matters. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both parties play perfectly | The statement says that every senator plays the best strategy. So the result is fixed by the string. |
| The answer is the party name, spelled `"Radiant"` or `"Dire"` | A wrong capital letter would fail. |

### Edge cases I will keep in mind

- One senator: `R` or `D`.
- Only one party: `RRRR`.
- The smallest fight: `DR`. Whoever begins wins.
- The first senator's party loses: `RDD`.
- The smaller party wins: `DDRRR`.

## 4. Think out loud: from first idea to best solution

> "First I need the rule: ban the opponent who acts next. With this rule there's no game left, only a simulation. The literal version walks along the row and searches the next opponent for every ban, which is n squared. If I keep the seats in sorted sets, the search costs log n. Then I notice that the next opponent is always the first one in their line, so two plain queues are enough. That's linear."

### Approach 1: Play the rounds literally

#### What I say out loud

> "I mark banned senators in an array. I go along the row again and again. Every active senator looks for the next active opponent, going around the end of the row if needed, and bans them. If there's no opponent, that senator announces the victory. It's at most n bans with a scan of at most n each."

#### Intuition

Why the *next* opponent? Think of each opponent as a threat with a time stamp: the moment of their next turn. A ban removes one threat. The one with the earliest time stamp would strike first, so it is the most urgent. The others can be handled later, perhaps by colleagues who act before them.

```text
RDRDD, seat 0 has the turn

seat          0    1    2    3    4
party         R    D    R    D    D
their turn   now   +1   +2   +3   +4
                   ^
                   the next opponent: acts first, ban this one
```

This is a **greedy** rule: take the choice that is best right now, and never look back. It needs a proof, which comes below. I also tried other rules that sound reasonable, and compared them with a full search of the game:

| Rule | Senate | Right answer | The rule says |
|---|---|---|---|
| The larger party wins | `RDRDD` | Radiant | Dire |
| The party of the first senator wins | `RDD` | Dire | Radiant |
| Ban the opponent whose turn is furthest away | `RDRDD` | Radiant | Dire |
| Ban the opponent in the lowest seat | `DRRDRD` | Radiant | Dire |

#### Algorithm

1. Create an array `banned`, all `false`.
2. Repeat rounds. In each round go through the seats from 0 to n − 1 and skip banned ones:
   - look for the first active opponent after this seat, going around the circle;
   - if there is none, return the party of this senator;
   - otherwise ban that opponent.

#### Why it is correct

The program does what the statement describes, if banning the next opponent is really the best play. Here is the proof. It has two steps.

**Turn numbers.** Give every active senator the number of their next turn: seat i has the turn i in round 1, i + n in round 2, and so on. For each party, write these numbers in ascending order. A situation is *at least as good for Radiant* as another one if

- the first Radiant number is the same or smaller, and so is the second, the third, and so on, and
- the first Dire number is the same or larger, and so on.

A number that is missing counts as infinitely large. In words: Radiant acts earlier or has more senators, Dire acts later or has fewer.

**Step 1. If everybody bans the next opponent, a better situation stays better.** Compare two situations A and B, where A is at least as good for Radiant. Look only at the first numbers, r and d, in each. The smaller one acts and removes the other.

| Who acts in A | Who acts in B | What happens | Afterwards |
|---|---|---|---|
| Radiant | Radiant | both lose the first Dire number, both first Radiant numbers grow by n | A is still at least as good |
| Dire | Dire | the same with the roles swapped | A is still at least as good |
| Radiant | Dire | A loses a Dire number, B loses a Radiant number | A is even better |
| Dire | Radiant | cannot happen: in A, r is not larger and d is not smaller than in B | |

Every step removes one senator. So at some point one party is gone. If Dire is gone in B, then it is gone in A as well. So: if Radiant wins from B, Radiant wins from A.

**Step 2. Nobody can do better than the rule.** Suppose the simulation says that Radiant wins. Let Radiant follow the rule. What can a Dire senator do instead of the rule?

- Ban a later Radiant senator. Then the first Radiant number stays, and a later one is missing. Compared with the rule, every Radiant number in the list is the same or smaller.
- Ban nobody, or someone of the own party. Then Radiant keeps even more senators, or Dire loses one.

Each of these situations is at least as good for Radiant as the one after the rule. By step 1, Radiant still wins. So Dire has no way out, and the winner of the simulation can always force the victory. The same holds with the parties swapped.

To be sure, I compared the rule with a full game search, in which every senator may ban anybody. For all 2,046 strings with up to 10 senators the results are the same.

#### Dry run

`senate = "RDRDD"`

| Round | Seat | Party | Next active opponent | Still active afterwards |
|---|---|---|---|---|
| 1 | 0 | R | 1 | 0, 2, 3, 4 |
| 1 | 1 | D | banned, skipped | |
| 1 | 2 | R | 3 | 0, 2, 4 |
| 1 | 3 | D | banned, skipped | |
| 1 | 4 | D | 0 (around the end) | 2, 4 |
| 2 | 0, 1 | | banned, skipped | |
| 2 | 2 | R | 4 | 2 |
| 2 | 3, 4 | | banned, skipped | |
| 3 | 2 | R | none | return `"Radiant"` |

#### Java code

```java title="Approach 1: play the rounds literally"
class Solution {
    public String predictPartyVictory(String senate) {
        int n = senate.length();
        boolean[] banned = new boolean[n];
        while (true) {                                   // one pass of this loop is one round
            for (int i = 0; i < n; i++) {
                if (banned[i]) {
                    continue;
                }
                int target = nextOpponent(senate, banned, i);
                if (target < 0) {
                    return senate.charAt(i) == 'R' ? "Radiant" : "Dire";
                }
                banned[target] = true;
            }
        }
    }

    /** The first active senator of the other party after i, going around the circle, or -1. */
    private static int nextOpponent(String senate, boolean[] banned, int i) {
        int n = senate.length();
        for (int step = 1; step < n; step++) {
            int j = (i + step) % n;
            if (!banned[j] && senate.charAt(j) != senate.charAt(i)) {
                return j;
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** There are at most n − 1 bans, since each one removes a senator. Each needs a scan of at most n − 1 seats, and one more scan finds that no opponent is left.

The rounds themselves are few. Everyone who is still active after a full round has banned a different senator in it. So at most half of the active ones survive a round, and there are at most log₂ n + 1 rounds, 14 for n = 10^4.

For 5,000 `R` followed by 5,000 `D` I counted 25,009,999 scan steps. By the rough guide of 10⁸ simple steps per second that is a fraction of a second, so this version is slow but usable for these limits.

#### Space complexity

**O(n) auxiliary space** for the array `banned`.

#### The bridge to the next approach

> "In `RRRR…DDDD…`, each R walks over all the other Rs and over the Ds that are banned already. The next one walks over the same seats again. The information I need is small: which is the first active seat of the other party after mine? If I keep the active seats of each party in sorted order, I can ask for it directly, without walking over anyone."

### Approach 2: Sorted sets of active seats

#### What I say out loud

> "I keep three sorted sets: the active seats of Radiant, those of Dire, and all of them. For a ban I ask the opponents' set for the first seat after mine. If there's none, I take its smallest seat, that's the next round. Then I ask the set of all seats who is next. Each question is log n, so it's n log n."

#### Intuition

A `TreeSet` keeps its numbers sorted. Its method `higher(x)` returns the smallest number that is larger than x, or `null`. That is exactly "the next one after my seat". (See [[cses-josephus-problem-i|Josephus Problem I]] for the same idea, a circle from which people are removed.)

```text
Radiant  {0, 2}      Dire  {1, 3, 4}      seat 0 acts
                            ^ higher(0) = 1: ban seat 1

Radiant  {0, 2}      Dire  {4}            seat 4 acts
          ^ higher(4) = null, so take the first one: ban seat 0
```

#### Algorithm

1. Put every seat into the set of its party, and into the set `all`.
2. Start with seat 0. While both parties have active seats:
   - `target` = the next seat after the current one in the opponents' set, around the end if needed;
   - remove `target` from its party and from `all`;
   - go to the next seat in `all`, around the end if needed.
3. The party that still has seats wins.

#### Why it is correct

The sets contain exactly the active seats. `higher` with the step to the first element finds the same senator as the scan in Approach 1. So the bans are the same, in the same order. The loop ends when one party has nobody left. From then on the other party can only announce the victory.

#### Dry run

`senate = "RDRDD"`

| Seat that acts | Party | target | Radiant afterwards | Dire afterwards |
|---|---|---|---|---|
| 0 | R | 1 | {0, 2} | {3, 4} |
| 2 | R | 3 | {0, 2} | {4} |
| 4 | D | none after 4, so the first: 0 | {2} | {4} |
| 2 | R | 4 | {2} | {} |

Dire is empty: `"Radiant"`.

#### Java code

```java title="Approach 2: sorted sets of active seats"
import java.util.TreeSet;

class Solution {
    public String predictPartyVictory(String senate) {
        TreeSet<Integer> radiant = new TreeSet<>();      // seats that still have their rights
        TreeSet<Integer> dire = new TreeSet<>();
        TreeSet<Integer> all = new TreeSet<>();          // both parties together
        for (int i = 0; i < senate.length(); i++) {
            (senate.charAt(i) == 'R' ? radiant : dire).add(i);
            all.add(i);
        }
        int seat = 0;
        while (!radiant.isEmpty() && !dire.isEmpty()) {
            TreeSet<Integer> opponents = senate.charAt(seat) == 'R' ? dire : radiant;
            int target = nextAfter(opponents, seat);
            opponents.remove(target);
            all.remove(target);
            seat = nextAfter(all, seat);                 // whoever is next in the circle
        }
        return dire.isEmpty() ? "Radiant" : "Dire";
    }

    /** The first seat in the set after this one, or the first of all in the next round. */
    private static int nextAfter(TreeSet<Integer> seats, int seat) {
        Integer higher = seats.higher(seat);
        return higher != null ? higher : seats.first();
    }
}
```

#### Time complexity

**O(n log n) in the worst case.** Filling the sets takes 2n insertions. Each step of the loop removes one senator, so there are fewer than n steps, with a few set operations of O(log n) each.

#### Space complexity

**O(n) auxiliary space**: every seat is stored in two sets.

#### The bridge to the next approach

> "Now look at which elements I really use. The opponent I ban is the next one to act in their party. The one who acts is the next one to act in mine. So I only ever take the *first in line* of each party. After acting, a senator waits for a full round, longer than everybody else, so they go to the *end* of the line. Taking from the front and adding at the back: that's a queue, and I don't need a sorted structure."

### Approach 3: Two queues of turn numbers (recommended)

#### What I say out loud

> "Each party gets a queue with the numbers of its next turns. At first that's the seats. I take both fronts. The smaller number acts first and bans the other. The loser is gone. The winner's next turn is n later, so I add their number plus n at the back. When one queue is empty, the other party wins. Each step removes one senator, so it's O(n)."

#### Intuition

Compare only the two senators who act next, one of each party. The earlier one bans the later one. That is the rule from Approach 1, seen from above.

Why add n? The seats of one round are 0 to n − 1. The same seat in the next round comes n turns later. So one number says both, the round and the seat, and numbers from different rounds can be compared.

```text
RDRDD, n = 5

Radiant [0, 2]       Dire [1, 3, 4]     0 < 1: 0 bans 1, returns as 5
Radiant [2, 5]       Dire [3, 4]        2 < 3: 2 bans 3, returns as 7
Radiant [5, 7]       Dire [4]           4 < 5: 4 bans 5, returns as 9
Radiant [7]          Dire [9]           7 < 9: 7 bans 9, returns as 12
Radiant [12]         Dire []            Radiant wins
```

Notice the third line. The 5 is seat 0 in round 2. Seat 4 acts in round 1, before that, and removes it.

#### Algorithm

1. Put each seat number into the queue of its party.
2. While both queues have entries: remove both fronts, r and d.
   - If r < d, add r + n to the Radiant queue.
   - Otherwise add d + n to the Dire queue.
3. Return the party whose queue is not empty.

#### Why it is correct

**Invariant:** each queue holds the next turn numbers of the active senators of its party, in ascending order.

- **At the beginning** the seats are added in ascending order.
- **A step keeps the order.** All numbers in the two queues lie within one round: the largest is less than n above the smallest. So the front plus n is larger than everything else, and it belongs at the back.
- **A step is the right one.** The smaller front is the next turn of all. The rule says that this senator bans the next opponent, which is the front of the other queue.
- **The end:** each step removes one senator, so one queue gets empty. The other party has nobody to fear.

The rule itself is proved in Approach 1.

**The 25-second version to say to the interviewer:**

> "Banning the next opponent is best, because every opponent is a threat that strikes at their next turn. If I ban a later one instead, the earlier one stays, and the other side acts earlier than it had to. In every later comparison they are at least as well off. So I can simulate. In the simulation only the two next senators matter, one of each party. The earlier one removes the later one and queues up again for the next round."

#### Dry run

`senate = "RDRDD"`, n = 5.

| r | d | Who acts first | Radiant queue afterwards | Dire queue afterwards |
|---|---|---|---|---|
| 0 | 1 | R: 0 + 5 = 5 | [2, 5] | [3, 4] |
| 2 | 3 | R: 2 + 5 = 7 | [5, 7] | [4] |
| 5 | 4 | D: 4 + 5 = 9 | [7] | [9] |
| 7 | 9 | R: 7 + 5 = 12 | [12] | [] |

The Dire queue is empty: `"Radiant"`. The four rows are the four bans of Approach 1.

#### Java code

```java title="Approach 3: two queues of turn numbers (recommended)"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public String predictPartyVictory(String senate) {
        int n = senate.length();
        Queue<Integer> radiant = new ArrayDeque<>();     // turn numbers, the next turn in front
        Queue<Integer> dire = new ArrayDeque<>();
        for (int i = 0; i < n; i++) {
            (senate.charAt(i) == 'R' ? radiant : dire).add(i);
        }
        while (!radiant.isEmpty() && !dire.isEmpty()) {
            int r = radiant.remove();
            int d = dire.remove();
            if (r < d) {
                radiant.add(r + n);                      // r acts first and bans d
            } else {
                dire.add(d + n);                         // d acts first and bans r
            }
        }
        return dire.isEmpty() ? "Radiant" : "Dire";
    }
}
```

#### Time complexity

**O(n) in the worst case.** Filling the queues takes n steps. Each step of the loop removes one senator for good, so there are at most n − 1 steps, with four queue operations of constant cost each (`ArrayDeque` grows by copying from time to time, so this is an average over many operations). For n = 10^4 that is about 10^4 steps.

The numbers stay small: nobody takes part in more than about log₂ n rounds, so a turn number is below 15 · 10^4.

#### Space complexity

**O(n) auxiliary space**: both queues together never hold more than n numbers.

#### The bridge to the next approach

> "That's the solution I'd give. It has two queues, because I compare turn numbers. There's a variant that keeps everybody in one line and needs no numbers at all: a senator speaks a ban aloud, and it hits the next opponent who comes to the front. I'd mention it, because it adapts well if the rules change."

### Alternative: one queue and spoken bans

It has the same cost as Approach 3. It wins when a turn can do more than remove one opponent. For example, "each senator may ban two others" changes one line.

#### What I say out loud

> "All senators stand in one line. The first one steps forward. If a ban is waiting for their party, it hits them and they leave. Otherwise they speak a ban against the other party and go to the end of the line. I count how many bans are waiting and how many senators of each party are still in the line."

#### Intuition

In Approach 1, a senator walked along the row to find the next opponent. Here nobody walks. The ban waits, and the next opponent walks into it.

A ban that is waiting for Dire hits the first Dire senator who comes to the front. That is the next opponent after the speaker who is not already hit by an earlier ban, so the same person as before.

#### Algorithm

1. Put all letters into one queue. Count the active senators per party.
2. While both parties are active, take the first senator of the line.
   - If a ban is waiting for their party: use it up, and reduce the number of active senators.
   - Otherwise: one more ban is waiting for the other party, and the senator goes to the end of the line.
3. Return the party that is still active.

#### Why it is correct

At every moment, bans are waiting for at most one party. If a ban against Dire is waiting, a Dire senator who comes to the front is removed and cannot speak. Radiant senators at the front only add to it.

Several waiting bans hit the next opponents in their order. In Approach 1 the same happens: the first speaker bans the next opponent, the second one bans the next who is still active, and so on. So the same senators are removed, and each of them before they can act.

#### Dry run

`senate = "RDRDD"`. "Waiting" means bans that have not hit anyone yet.

| First in line | What happens | Line afterwards | Waiting for R, D | Active R, D |
|---|---|---|---|---|
| R | speaks a ban against D | D R D D R | 0, 1 | 2, 3 |
| D | is hit, leaves | R D D R | 0, 0 | 2, 2 |
| R | speaks a ban against D | D D R R | 0, 1 | 2, 2 |
| D | is hit, leaves | D R R | 0, 0 | 2, 1 |
| D | speaks a ban against R | R R D | 1, 0 | 2, 1 |
| R | is hit, leaves | R D | 0, 0 | 1, 1 |
| R | speaks a ban against D | D R | 0, 1 | 1, 1 |
| D | is hit, leaves | R | 0, 0 | 1, 0 |

No Dire senator is active: `"Radiant"`.

#### Java code

```java title="Alternative: one queue and spoken bans"
import java.util.ArrayDeque;
import java.util.Queue;

class Solution {
    public String predictPartyVictory(String senate) {
        Queue<Character> line = new ArrayDeque<>();
        int[] active = new int[2];                       // senators with rights: Radiant, Dire
        for (char c : senate.toCharArray()) {
            line.add(c);
            active[c == 'R' ? 0 : 1]++;
        }
        int[] waiting = new int[2];                      // bans spoken but not applied, per target
        while (active[0] > 0 && active[1] > 0) {
            char c = line.remove();
            int own = c == 'R' ? 0 : 1;
            if (waiting[own] > 0) {
                waiting[own]--;                          // an earlier ban hits this senator
                active[own]--;
            } else {
                waiting[1 - own]++;                      // ban the next opponent in the line
                line.add(c);
            }
        }
        return active[1] == 0 ? "Radiant" : "Dire";
    }
}
```

#### Time complexity

**O(n) in the worst case.** Each step removes a senator or speaks a ban. Fewer than n senators are removed. Every ban that hits belongs to one of them. And the bans that are still waiting at the end come from different senators: before anyone speaks twice, the whole line has passed, and a waiting ban would have hit someone. So there are at most 3n steps. For all strings of up to 18 senators I counted at most 1.9 · n.

#### Space complexity

**O(n) auxiliary space** for the queue, and four counters.

## 5. Comparison table

n = number of senators, at most 10^4. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play the rounds literally | O(n) to O(n²), depending on the string | O(n²) | O(n) |
| 2. Sorted sets of active seats | O(n log n) | O(n log n) | O(n) |
| 3. Two queues of turn numbers | O(n) | O(n) | O(n) |
| Alt. One queue and spoken bans | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play the rounds literally | Reads like the statement | Walks over the same seats again and again | As a first correct version; it is fast enough for these limits |
| 2. Sorted sets of active seats | Finds the next active seat after *any* seat | Three sets, more than needed | If people are removed by a rule other than "the next one" |
| 3. Two queues of turn numbers | Short, linear, easy to trace | Needs the idea of "+ n" | The answer |
| Alt. One queue and spoken bans | No turn numbers; easy to extend | Three kinds of state; harder to explain | If a turn can ban several senators |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. First say the rule and why it is safe, then the two queues.

**Is it optimal?** Yes. In the worst case a correct algorithm must look at essentially every letter: in a string where the parties are close, one changed letter changes the winner. So O(n) time cannot be improved.

**When another one is better in practice:** for 10^4 senators all of them are fast enough. The literal simulation is a good judge for testing the queues. The version with spoken bans is the one to change if the rules change.

**When to stop:** after Approach 3. Do not begin with a search through all possible games. Say that it exists, and that the rule makes it unnecessary.

## 7. Interview script: code it and test it

### What I say while coding

> "Two queues of integers. I use `ArrayDeque`, not `LinkedList`, because it has less overhead."

> "The queues hold turn numbers. In the first round these are the seats."

> "The loop runs while both queues have somebody. I take both fronts. One of the two senators will be gone, and the other one comes back."

> "The smaller number acts first. That one is added again with plus n. The other one I don't add again, and that is the ban."

> "At the end one queue is empty. I return the other party. This also covers a string with only one party: the loop doesn't start."

### Testing out loud

**Normal case:** `RDRDD`. 0 beats 1, 2 beats 3, 4 beats 5, 7 beats 9. Dire is empty: `"Radiant"`. Correct.

**One senator:** `R`. The Dire queue is empty from the start: `"Radiant"`. For `D`, the Dire queue is not empty: `"Dire"`. Correct.

**Only one party:** `RRRR`. No step of the loop. `"Radiant"`. Correct.

**The smallest fight:** `DR`. r = 1, d = 0. Dire acts first, returns as 2. Radiant is empty: `"Dire"`. Correct.

**The first senator's party loses:** `RDD`. 0 beats 1 and returns as 3. Then 2 beats 3. Radiant is empty: `"Dire"`. Correct.

**The smaller party wins:** `DDRRR`, n = 5. 0 beats 2, 1 beats 3. Now Radiant has [4] and Dire has [5, 6]. 4 beats 5 and returns as 9. 6 beats 9: `"Dire"`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Bans count at once, any opponent, both sides perfect |
| Example by hand | 3 min | Play `RDRDD`; show that the choice of the ban matters |
| Find the rule | 4 min | The next opponent is the most urgent threat |
| Justify it | 4 min | Compare with banning a later one |
| Correct but slow | 2 min | Literal rounds, n squared |
| Two queues | 4 min | Fronts, plus n |
| Code | 4 min | About 20 lines |
| Trace | 4 min | `RDRDD`, `RDD` |
| Challenges and follow-ups | the rest, about 16 min | Why plus n, two bans per turn |

**Where the time should go:** into the rule. Many candidates write the queues from memory, and cannot say why the next opponent is the right one.

**If you get stuck:**

1. Play a small example with pieces of paper. Move each paper to the end of the row after its turn. This shows the queue.
2. If "best strategy" worries you, state the rule as a guess, test it on `RDD` and `RDRDD`, and say that you will justify it.
3. If the queues do not come to mind, write the literal simulation. For n = 10^4 it is fast enough.
4. If you confuse rounds, use turn numbers. One number per senator replaces the seat and the round.

## 9. Interviewer challenges

### About the rule

#### The senators play optimally. How can you replace a game by a fixed rule?

**What they are testing:** whether you see that a proof is needed, and what it has to show.

**How to reason:** the rule must be as good as every other choice, against every reply. Compare the situation after banning the next opponent with the one after banning a later one.

**What I say:** "If I ban a later opponent, the next one stays. So the other party has the same number of senators, but one of them acts earlier. Acting earlier is never a disadvantage: in each comparison of the two next senators, the earlier one removes the other. So the rule gives the other side the worst list of turns that I can give them. This is true at every turn, for both parties."

**Nuance:** "never a disadvantage" is a claim of its own. It is shown by comparing the two games step by step: whoever is ahead in the better situation stays ahead. The table in Approach 1 does this. It is a "stays ahead" proof, as described in [[a10-local-vs-global|Local vs Global Optimum]].

#### Is the larger party always the winner? Or the one that starts?

**What they are testing:** whether you test shortcuts before you believe in them.

**How to reason:** look for small counterexamples to each claim.

**What I say:** "Neither. In `RDD` Radiant starts and loses. In `RDRDD` Dire has three senators out of five and loses. Both number and position matter, so I simulate."

**Nuance:** a party with at least twice as many senators as the other always wins. The worst case for it is that all others sit in front. Each of them bans one, and those who are left are still enough to ban them all. The program does not need this fact.

### About the implementation

#### Why do you add n to the number? What happens without it?

**What they are testing:** whether you understand the invariant of the queues.

**How to reason:** a senator who has acted must wait until everyone else has had their turn. What does the number have to be, so that a comparison shows this?

**What I say:** "The number is the time of the next turn. After acting, the next turn is one round later, so plus n. Without it, seat 0 would stay the smallest number forever and ban everybody. For `RDD` the program would say Radiant, but the second Dire senator acts in round 1, before seat 0 gets a second turn."

**Nuance:** adding 1 is not enough either. For `RDD`, seat 0 would come back as 1, which is still before the 2. The new number must be larger than all numbers of the current round.

#### Is your loop really linear? The senators go around several times.

**What they are testing:** counting by what is used up, not by rounds.

**How to reason:** what changes for good in each step?

**What I say:** "Every step takes two numbers out and puts one back. So the total goes down by one each time. It starts at n, so there are fewer than n steps, however many rounds that is."

**Nuance:** the number of rounds is also small. In a full round every survivor has banned someone, so at least half of the active senators disappear.

## 10. Follow-up questions the interviewer might ask

**"Which senator announces the victory?"**
The front of the queue that is left, modulo n. For `RDRDD` the queue holds 12, and 12 mod 5 = 2, so seat 2. O(n) time, O(n) space, as before.

**"Every senator may ban two opponents per turn."**
Use the version with spoken bans, and add 2 to the waiting bans instead of 1. Banning the next opponents is still the best play: I compared it with a full game search, in which every senator may choose any opponents, for all strings of up to 10 senators and for two and three bans per turn. That is a test, not a proof. O(n) time and space.

**"How many rounds does it take?"**
At most log₂ n + 1, including the round of the announcement, because at least half of the active senators are banned in each full round. In the program: the largest turn number divided by n tells the round. O(n) time.

**"There are three parties now."**
Then the rule has no proof any more. Two parties can profit from each other's bans, and "the next opponent" may be the one who protects you from the third party. I would first ask what the goal of the losing parties is. A full search over the sets of active senators needs up to about 2ⁿ · n states, so it works for about 20 senators only.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting the letters.** For `RDRDD` the majority is Dire, and the winner is Radiant.
- **Banning "any" opponent.** If everybody bans the opponent whose turn is furthest away, `RDRDD` ends with Dire. The choice matters.
- **Searching from the left end of the row** instead of from the own seat. A senator then bans someone who has already acted in this round, and leaves the ones who are about to act. For `DRRDRD` this returns `"Dire"` instead of `"Radiant"`.
- **Saying "greedy" without a reason.** "They would act first" is the start of the reason. Say also why an earlier turn is never bad for the other side.

### Implementation mistakes

> [!MISTAKE] Adding the number again without + n
> With `radiant.add(r)`, seat 0 stays at the front with the number 0 and wins every comparison. `RDD` returns `"Radiant"`. The answer is `"Dire"`, because the third senator acts before seat 0 has a second turn. `r + 1` fails on the same input.

- **Adding both senators again,** or none. In the first case the loop never ends. In the second case each senator acts at most once.
- **Building a new string for every ban.** Cutting a letter out of a string costs O(n), so the whole program costs O(n²). It passes here, but it is not linear.
- **Forgetting that the row is a circle.** The last senator may ban the first one. If senators only look to their right, the last `D` in `RDD` finds nobody, and the result is `"Radiant"` instead of `"Dire"`.
- **Returning the letter** instead of the full name of the party.

## 12. Pattern recognition

**The pattern:** simulate turns with queues. Whoever acts goes to the back, and whoever is out is not added again. The greedy rule makes the simulation possible: the most urgent threat goes first.

**Signals in the problem statement:**

- "Round-based", "in the given order", "skipped from then on".
- Players or items that return after their turn.
- "Everybody plays optimally", with only two sides and one sensible move.

**Related problems in this list:**

- [[cses-josephus-problem-i|Josephus Problem I]]: a circle in which every second child is removed, also with a queue.
- [[nc-task-scheduler|Task Scheduler]]: tasks return to the line after a waiting time.
- [[nc-implement-stack-using-queues|Implement Stack Using Queues]]: practice with moving elements from the front to the back.
- [[nc-asteroid-collision|Asteroid Collision]]: two kinds of elements remove each other, there with a stack.

**Takeaway:** give every actor the time of their next turn. Then rounds, seats and circles become one sorted line.

## 13. 60-second revision card

**Key insight:** ban the opponent who acts next. So in each step only the two next senators matter, one per party. The earlier one removes the later one.

**Invariant:** each queue holds the next turn numbers of the active senators of one party, in ascending order, all within one round.

**Complexity:** O(n) time, O(n) space. Every step removes one senator.

**Code skeleton:**

```java title="Dota2 Senate: two queues" fragment="public String predictPartyVictory(String senate)"
int n = senate.length();
Queue<Integer> radiant = new ArrayDeque<>(), dire = new ArrayDeque<>();
for (int i = 0; i < n; i++) (senate.charAt(i) == 'R' ? radiant : dire).add(i);
while (!radiant.isEmpty() && !dire.isEmpty()) {
    int r = radiant.remove(), d = dire.remove();
    if (r < d) radiant.add(r + n);      // the earlier one returns next round
    else dire.add(d + n);               // the later one is banned: not added
}
return dire.isEmpty() ? "Radiant" : "Dire";
```

**Main traps:**

- `+ n`, so that the senator waits for a whole round.
- Only the one who acts is added again.
- Majority and first seat do not decide alone.
- The rule needs a reason: an opponent who acts earlier is never better for you.

**What to say in one breath:** "Every senator bans the opponent who would act next, because that one is the earliest threat. So I keep one queue of turn numbers per party. I compare the fronts, the smaller one removes the other and comes back with plus n for the next round. When a queue is empty, the other party wins. Each step removes one senator, so it's linear."
