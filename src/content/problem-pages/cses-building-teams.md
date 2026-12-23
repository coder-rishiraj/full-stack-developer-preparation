---
problemId: cses-building-teams
title: Building Teams
source: cses
sourceUrl: https://cses.fi/problemset/task/1668
difficulty: medium
patterns: [graphs, bfs, dfs, union-find]
relatedLessons: [a8-bipartite, a8-bfs, a8-graph-representation, a8-union-find, a14-clarifying-requirements]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n pupils and m friendships. Put every pupil into team 1 or team 2, so that no two friends are in the same team. The teams may have any size. Print the team of each pupil, or `IMPOSSIBLE` if it cannot be done.

**Example 1** (the CSES example)

- Input: 5 pupils and the friendships `1 2`, `1 3` and `4 5`.
- Output: `1 2 2 1 2`
- Why: pupil 1 is in team 1, so the friends 2 and 3 are in team 2. The pair 4 and 5 is separate from them, and gets one team each. `1 2 2 2 1` would be correct too.

**Example 2** (an extra example)

- Input: 5 pupils and the friendships `1 2`, `2 3`, `3 4`, `4 5` and `5 1`.
- Output: `IMPOSSIBLE`
- Why: the five pupils sit in a ring, and each one is a friend of both neighbours. Go around the ring: 1, 2, 1, 2, and the fifth pupil has a neighbour in each team.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5 and 1 ≤ m ≤ 2 · 10^5.
- The pupils have the numbers 1 to n.
- A friendship is always between two different pupils, and there is at most one between any two.
- Any valid division is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Do Example 2 by hand first, until you see why it cannot work.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Put pupil 1 of Example 1 into team 1. Which other decisions are still yours, and which ones are forced?
3. Try rings with 3, 4, 5 and 6 pupils. Which ones work?
4. Say a first solution that is certainly correct, and for how many pupils it can finish.
5. Write the code, then test it with a class that has several separate groups of friends.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are far fewer real decisions than pupils. Once a pupil has a team, what do you know about all the friends, and about the friends of the friends?

> [!HINT] Hint 2: the kind of tool you need
> Let the decision spread like a wave. Start with one pupil, give all friends the other team, then their friends, and so on. A breadth-first search does this in a good order.

> [!HINT] Hint 3: almost the whole plan
> For each pupil without a team: give team 1, and start a search. For each friend of the current pupil: if the friend has no team, give the other one. If the friend has the same team as the current pupil, print IMPOSSIBLE. Work out why the first choice, team 1, can never be the reason for a failure.

**Check yourself before revealing the walkthrough**

- [ ] The ring with five pupils gives `IMPOSSIBLE`, a ring with four does not
- [ ] Pupils without friends get a team, too
- [ ] A class with several separate groups works
- [ ] I can explain why a clash proves that nobody can do it
- [ ] I print `IMPOSSIBLE` once and nothing else

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two teams, and friends must be in different teams. The sizes don't matter, so one team may even be empty?

**Interviewer:** Only if nobody has a friend. But there is at least one friendship. So no.

**Me:** Right. And pupils without friends may go anywhere, but they need a number in the output.

**Interviewer:** Yes. One number for each pupil, in order.

**Me:** Is any valid division fine? I could swap the two teams everywhere.

**Interviewer:** Any valid one.

**Me:** Let me try the direct way first. I go through the pupils 1, 2, 3 and so on. Each one gets team 1 if no friend is in team 1 yet, and team 2 otherwise. Take four pupils and the friendships 1–3, 3–4, 4–2.

```text
friends:   1 --- 3 --- 4 --- 2

pupil 1:   no friend has a team yet          -> team 1
pupil 2:   no friend has a team yet          -> team 1
pupil 3:   friend 1 is in team 1             -> team 2
pupil 4:   friend 3 in team 2, friend 2 in team 1   -> no team left

but this works:   1 = team 1,  3 = team 2,  4 = team 1,  2 = team 2
```

**Me:** So this fails, although there is a solution. The mistake was pupil 2. I gave a team to pupil 2 without a reason, and it was the wrong one. Pupils 1 and 2 are linked over 3 and 4.

**Interviewer:** How would you avoid that?

**Me:** I should not go by number. I should go along the friendships. Then each new pupil has a friend who is placed already, and the team is forced. A choice is only left when I start a completely new group.

**Interviewer:** And when is it impossible?

**Me:** When the forced teams clash. I think that is about rings with an odd number of pupils. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | Trying all 2^n divisions is hopeless. Even one pass over the friendships per pupil is up to 2 · 10^10 steps. |
| 1 ≤ m ≤ 2 · 10^5 | One look at each friendship from both sides is cheap: 400,000 steps. |
| Friends are always two different pupils | Nobody is their own friend. That would be impossible at once. |
| You can print any valid team | Swapping teams 1 and 2 in a separate group is allowed. So the first pupil of a group may always get team 1. |
| Time limit 1 s | Buffered input, and one `StringBuilder` for the output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Pupils without friends also need a team | The loop must go over all pupils, not only over those in the friendships. |
| Friendships work in both directions | Each one is stored for both pupils. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If it is impossible, the output is only the word `IMPOSSIBLE` | I must not print any teams before I know that all groups work. |
| The output is one line, numbers separated by spaces | As in the example. |

### Edge cases I will keep in mind

- Two friends: `2 1` with `1 2`.
- Pupils without friends: `4 1` with `2 3`.
- The clash is not in the first group: `5 4` with `1 2`, `3 4`, `4 5`, `5 3`.
- One pupil is a friend of all others: `5 4` with `5 1`, `5 2`, `5 3`, `5 4`.
- Going by number fails: `4 3` with `1 3`, `3 4`, `4 2`.
- Very long rings: 100,000 pupils (possible) and 99,999 pupils (impossible).

## 4. Think out loud: from first idea to best solution

> "Trying all divisions is correct and shows what 'valid' means. Then I use the fact that most teams are forced: I go through the friendships again and again and fill in what is forced. That can take many rounds, because the list has no good order. With neighbour lists I can follow the friendships directly, and then one pass is enough."

### Approach 1: Try all divisions (too slow)

#### What I say out loud

> "Each pupil has two options. So there are 2^n divisions. I go through them, and for each one I check all friendships. The first division without a clash is the answer. If there is none, it's impossible."

#### Intuition

A division is a row of n bits: 0 means team 1, and 1 means team 2. So the numbers from 0 to 2^n − 1 are all the divisions. Counting up goes through each of them once.

```text
split = 21 = binary 010101       (pupil 6 on the left, pupil 1 right)

pupil      6   5   4   3   2   1
bit        0   1   0   1   0   1
team       1   2   1   2   1   2
```

#### Algorithm

1. Read the friendships into two arrays.
2. For `split` from 0 to 2^n − 1: test each friendship. If the two bits are equal for one of them, go to the next `split`.
3. If all friendships are fine, print the teams and stop.
4. If no `split` works, print `IMPOSSIBLE`.

#### Why it is correct

It tests every division, and it tests exactly the condition of the statement. So a printed division is valid, and `IMPOSSIBLE` is printed only after all divisions have failed.

#### Dry run

Six pupils with the friendships `3 4`, `2 3`, `1 2`, `4 1` and `5 6`: a ring of four and a separate pair.

| split | Teams of 1 … 6 | First friendship that fails |
|---|---|---|
| 0 | 1 1 1 1 1 1 | 3–4 |
| 1, 2, 3 | pupils 3 and 4 both in team 1 | 3–4 |
| 4 | 1 1 2 1 1 1 | 1–2 |
| 5 | 2 1 2 1 1 1 | 5–6 |
| 6 to 20 | … | one of the friendships each time |
| 21 | 2 1 2 1 2 1 | none, print it |

Division 5 is interesting. The ring is right already, and only the pair 5–6 fails. But the program throws the whole division away, and finds the right ring again 16 numbers later.

#### Java code

```java title="Approach 1: try all divisions (only for small classes)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt() - 1;
            b[i] = nextInt() - 1;
        }
        System.out.println(tryAllSplits(n, a, b));
    }

    /** Bit i of split is 0 if pupil i + 1 is in team 1, and 1 for team 2. */
    static String tryAllSplits(int n, int[] a, int[] b) {
        for (long split = 0; split < 1L << n; split++) {
            if (works(split, a, b)) {
                StringBuilder out = new StringBuilder();
                for (int i = 0; i < n; i++) out.append((split >> i & 1) + 1).append(' ');
                return out.toString();
            }
        }
        return "IMPOSSIBLE";
    }

    static boolean works(long split, int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) {
            if ((split >> a[i] & 1) == (split >> b[i] & 1)) return false;
        }
        return true;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(2^n · m)**, for n pupils and m friendships. In the worst case (`IMPOSSIBLE`) all 2^n divisions are tested, and each test looks at up to m friendships. For n = 25 that is already more than 3 · 10^7 divisions. For n = 100,000 it will never finish.

#### Space complexity

**O(m)** for the friendships. The division is one `long`, which is enough for every n that this program could ever finish.

#### The bridge to the next approach

> "The program tests divisions that can't work for a silly reason. As soon as pupil 1 is in team 1, pupil 2 must be in team 2. All divisions with 1 and 2 together are useless, half of all. So I should not guess pupil 2 at all. I read the team from the friendship. And then pupil 2 forces the next one."

### Approach 2: Fill in what is forced, round by round (too slow)

#### What I say out loud

> "I give pupil 1 team 1. Then I go through the list of friendships. If one of the two friends has a team and the other one doesn't, the other one gets the other team. I repeat this until a round changes nothing. If two friends ever have the same team, it's impossible. If some pupils are left without a team, they have no link to the ones before. So I choose team 1 for one of them and go on."

#### Intuition

This works like a logic puzzle. You write down one fact, and then you go through the rules again and again and fill in what follows. When no rule adds anything, everything that can follow has followed.

The new number of a friend is `3 − team`: it turns 1 into 2 and 2 into 1.

Is it safe to choose team 1 for the first pupil of a group? Yes. Take any valid division in which this pupil is in team 2. Swap the teams in this group only. No friendship leads out of the group, so the result is valid as well. So if there is a solution at all, there is one with my choice.

#### Algorithm

1. No pupil has a team (0).
2. For each pupil from 1 to n who has no team: give team 1. Then repeat over all friendships:
   - both have the same team: print `IMPOSSIBLE` and stop;
   - only one has a team: the other one gets `3 − team`.
   - Stop repeating after a round without a change.
3. Print the teams.

#### Why it is correct

- **Every team is forced.** Except for the first pupil of a group, a team is written only next to a friend with the other team. Any valid division that agrees with the first choice must have the same entry. So if two friends end up in one team, no valid division exists.
- **A printed division is valid.** The last round changed nothing and found no clash. So for each friendship, either both have different teams, or both have none. The second kind is handled when their group is started.
- **It ends.** Every round except the last one gives a team to at least one pupil.

#### Dry run

The same class, friendships in the order `3 4`, `2 3`, `1 2`, `4 1`, `5 6`.

| Step | Teams of 1 … 6 | What happened |
|---|---|---|
| choose pupil 1 | 1 0 0 0 0 0 | free choice |
| round 1 | 1 2 0 2 0 0 | `3 4` and `2 3` say nothing yet; `1 2` gives 2, `4 1` gives 4 |
| round 2 | 1 2 1 2 0 0 | now `3 4` gives pupil 3 |
| round 3 | 1 2 1 2 0 0 | no change, the group is complete |
| choose pupil 5 | 1 2 1 2 1 0 | free choice |
| round 4 | 1 2 1 2 1 2 | `5 6` gives pupil 6 |
| round 5 | 1 2 1 2 1 2 | no change |

Prints `1 2 1 2 1 2`. In round 1, the first two friendships came too early. They had to wait for the next round.

#### Java code

```java title="Approach 2: fill in what is forced, round by round (only for small classes)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] a = new int[m], b = new int[m];
        for (int i = 0; i < m; i++) {
            a[i] = nextInt();
            b[i] = nextInt();
        }

        int[] team = new int[n + 1];                   // 0: no team yet
        for (int pupil = 1; pupil <= n; pupil++) {
            if (team[pupil] != 0) continue;
            team[pupil] = 1;                           // nothing is known about this pupil: choose
            if (!forceInRounds(a, b, team)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int pupil = 1; pupil <= n; pupil++) out.append(team[pupil]).append(' ');
        System.out.println(out);
    }

    /** Goes through all friendships again and again until no pupil gets a team any more. */
    static boolean forceInRounds(int[] a, int[] b, int[] team) {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int i = 0; i < a.length; i++) {
                int x = team[a[i]], y = team[b[i]];
                if (x != 0 && x == y) return false;    // two friends were forced into one team
                if (x != 0 && y == 0) {
                    team[b[i]] = 3 - x;                // 1 becomes 2, and 2 becomes 1
                    changed = true;
                } else if (x == 0 && y != 0) {
                    team[a[i]] = 3 - y;
                    changed = true;
                }
            }
        }
        return true;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m)** in the worst case. A round looks at all m friendships. There can be n rounds: in a chain where the friendships are listed from the far end, each round reaches one more pupil. I counted this for a chain of 1,000 pupils: 1,000 rounds with 999 friendships each. For 100,000 pupils that would be 10^10 steps. By the rough guide of 10^8 simple steps per second, that is about 100 seconds. With the list in a lucky order, two rounds are enough.

#### Space complexity

**O(n + m)**: the teams and the two arrays with the friendships.

#### The bridge to the next approach

> "In each round, I read all friendships to find the few that say something new. Which ones are these? Only the friendships of pupils who got their team a moment ago. If I had a list of friends for each pupil, I could go there directly. And I need a list of pupils who have a team, but whose friends I haven't told yet. First in, first out: that's a queue. So it's a breadth-first search that carries the team along."

### Approach 3: Spread the teams with a queue (recommended)

#### What I say out loud

> "I build a list of friends for each pupil. For each pupil without a team, I give team 1 and start a breadth-first search. I take a pupil out of the queue and look at all friends. A friend without a team gets the other one and enters the queue. A friend with the other team is fine. A friend with the same team means that it's impossible, and I stop."

#### Intuition

Imagine that the first pupil says "one". All friends answer "two". Their friends answer "one", and so on. The search goes outward in layers, and the layers alternate between the teams.

```mermaid title="The example class: the ring of four, and the pair"
flowchart LR
    P1["pupil 1: team 1"] --- P2["pupil 2: team 2"]
    P1 --- P4["pupil 4: team 2"]
    P2 --- P3["pupil 3: team 1"]
    P4 --- P3
    P5["pupil 5: team 1"] --- P6["pupil 6: team 2"]
```

Pupil 3 is reached from two sides, over 2 and over 4. Both sides say the same, "team 1". That is luck of this shape, and exactly the point where it can go wrong in other classes.

A graph whose nodes can be divided like this is called **bipartite**: every edge goes from one side to the other. The lesson [[a8-bipartite|Bipartite Graphs]] has more about them.

When does it go wrong? Look at the ring of five:

```text
layer 0          layer 1          layer 2

            +--- 2 (team 2) --- 3 (team 1)
1 (team 1)  |                       |     3 and 4 are friends,
            +--- 5 (team 2) --- 4 (team 1)     both in team 1: clash

ring:  1 - 2 - 3 - 4 - 5 - 1       five friendships, an odd number
```

The friendship 3–4 stays inside one layer. A ring with an odd number of nodes is called an **odd cycle**. It is the only possible reason for a failure, as the proof below shows.

#### Algorithm

1. Store each friendship in the lists of both pupils. No pupil has a team.
2. For each pupil from 1 to n without a team: give team 1, put the pupil into the queue.
3. While the queue is not empty, take out a pupil. For each friend:
   - no team: give `3 − team` and put the friend into the queue;
   - the same team: print `IMPOSSIBLE` and stop.
4. Print the teams.

#### Why it is correct

- **A printed division is valid.** Every pupil enters the queue once and is taken out once. At this moment all friendships of this pupil are looked at. Each friend has the other team already, or gets it now. A team is never changed later. So all friendships are fine.
- **`IMPOSSIBLE` is right.** Assume that the friends x and y have the same team. Follow both back to the start of their group, each time to the friend who gave the team. The teams alternate on the way. x and y have the same team, so both ways have an even length, or both have an odd one. Together with the friendship x–y, this is a closed walk with an odd number of steps. Now try any division, and go along this walk. The team must change at every step. After an odd number of changes, you come back to the start with the wrong team. So no division exists.
- **Nobody is forgotten.** The outer loop visits all pupils, so each separate group gets its own search.

**Invariant:** each pupil with a team has the team that every valid division must give, if it gives team 1 to the first pupil of the group.

**The 30-second version to say to the interviewer:**

> "In each group of linked pupils there's one free choice, and it doesn't matter, because I can swap the two teams. Everything else is forced: a friend of team 1 is in team 2, and so on. A queue spreads that. If two friends end up in the same team, the two ways back to the start and their friendship form an odd cycle. In an odd cycle, alternating teams can't work out, so no division exists. Each pupil and each friendship is handled a constant number of times."

#### Dry run

The same class. The friend lists follow the input: 1 has 2, 4; 2 has 3, 1; 3 has 4, 2; 4 has 3, 1; 5 has 6; 6 has 5.

| Taken out | Friends | Queue afterwards | Teams of 1 … 6 |
|---|---|---|---|
| start with 1 | | 1 | 1 0 0 0 0 0 |
| 1 (team 1) | 2 gets 2, 4 gets 2 | 2, 4 | 1 2 0 2 0 0 |
| 2 (team 2) | 3 gets 1, 1 is fine | 4, 3 | 1 2 1 2 0 0 |
| 4 (team 2) | 3 is fine, 1 is fine | 3 | 1 2 1 2 0 0 |
| 3 (team 1) | 4 is fine, 2 is fine | empty | 1 2 1 2 0 0 |
| start with 5 | | 5 | 1 2 1 2 1 0 |
| 5 (team 1) | 6 gets 2 | 6 | 1 2 1 2 1 2 |
| 6 (team 2) | 5 is fine | empty | 1 2 1 2 1 2 |

Prints `1 2 1 2 1 2`. And Example 2, the ring of five:

| Taken out | Friends | Queue afterwards | Teams of 1 … 5 |
|---|---|---|---|
| 1 (team 1) | 2 gets 2, 5 gets 2 | 2, 5 | 1 2 0 0 2 |
| 2 (team 2) | 1 is fine, 3 gets 1 | 5, 3 | 1 2 1 0 2 |
| 5 (team 2) | 4 gets 1, 1 is fine | 3, 4 | 1 2 1 1 2 |
| 3 (team 1) | 2 is fine, 4 has team 1 too | | clash, print `IMPOSSIBLE` |

#### Java code

```java title="Approach 3: spread the teams with a queue (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        List<List<Integer>> friends = new ArrayList<>();
        for (int pupil = 0; pupil <= n; pupil++) friends.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            friends.get(a).add(b);
            friends.get(b).add(a);
        }

        int[] team = new int[n + 1];                   // 0: no team yet
        int[] queue = new int[n];                      // each pupil enters at most once
        for (int start = 1; start <= n; start++) {
            if (team[start] == 0 && !colourGroup(start, friends, team, queue)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int pupil = 1; pupil <= n; pupil++) out.append(team[pupil]).append(' ');
        System.out.println(out);
    }

    /** Gives a team to everyone connected with start. Returns false if two friends clash. */
    static boolean colourGroup(int start, List<List<Integer>> friends, int[] team, int[] queue) {
        int head = 0, tail = 0;
        team[start] = 1;
        queue[tail++] = start;
        while (head < tail) {
            int pupil = queue[head++];
            for (int friend : friends.get(pupil)) {
                if (team[friend] == 0) {
                    team[friend] = 3 - team[pupil];    // the other team
                    queue[tail++] = friend;
                } else if (team[friend] == team[pupil]) {
                    return false;                      // an odd cycle
                }
            }
        }
        return true;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n + m)**. Each pupil enters the queue at most once, because a pupil enters only when getting a team. For each pupil taken out, the friend list is read once. All lists together have 2m entries. That is at most 100,000 pupils and 400,000 entries: a few milliseconds by the rough guide. Reading the input takes longer.

#### Space complexity

**O(n + m)**: 2m list entries, the teams, and a queue with n places.

#### The bridge to the next approach

> "This is linear and it's my answer. But it needs all friendships before it starts. Suppose they come one by one, and you ask me for the first friendship that makes a division impossible. Then I'd have to search again after each one. For that there's a trick with union-find: I store statements instead of pupils."

### Alternative: union-find with two entries per pupil

This version is useful when friendships arrive one at a time.

#### What I say out loud

> "For each pupil p, I have two statements: 'p is in team 1' and 'p is in team 2'. A friendship a–b says: a in team 1 goes together with b in team 2, and a in team 2 goes together with b in team 1. I merge statements that go together. If 'a is in team 1' and 'a is in team 2' ever land in the same group, it's impossible."

#### Intuition

**Union-find** keeps groups that can be merged, and it tells quickly whether two entries are in the same group. [[nc-number-of-connected-components|Number of Connected Components]] explains it step by step, and so does the lesson [[a8-union-find|Union-Find]].

Here, a group is a set of statements that are all true together or all false together. The entry p stands for "p is in team 1", and the entry p + n for "p is in team 2".

```text
friendship 1-2 (n = 5):

   "1 in team 1"  ==  "2 in team 2"        entries 1 and 7
   "1 in team 2"  ==  "2 in team 1"        entries 6 and 2

after 1-2, 2-3, 3-4, 4-5 in the ring of five:

   group X:  1 in 1,  2 in 2,  3 in 1,  4 in 2,  5 in 1
   group Y:  1 in 2,  2 in 1,  3 in 2,  4 in 1,  5 in 2

friendship 5-1:   "5 in 1" == "1 in 2"     X and Y become one group:
                                           all true and all false at once
```

The groups always come in pairs like X and Y: the same pupils with swapped teams.

#### Algorithm

1. Make 2n entries, each in a group of its own.
2. For each friendship a–b: merge a with b + n, and merge a + n with b. If a and a + n are now in the same group, print `IMPOSSIBLE` and stop.
3. For each pupil p, compare the roots of p and p + n. If the root of p is smaller, print 1, otherwise 2.

#### Why it is correct

- **Merging is right.** In every valid division, a is in team 1 exactly when b is in team 2. So merged statements are true together or false together.
- **`IMPOSSIBLE` is right.** If "a in 1" and "a in 2" are in one group, both are true or both are false. Neither can be.
- **The printed teams are valid.** Take two friends a and b. Entry a has the same root as b + n; call it r. Entry a + n has the same root as b; call it s. r and s are different, since no clash was found. For a the comparison is r < s, and for b it is s < r. So exactly one of the two gets team 1.
- **No later check is needed.** A merge can only produce a clash for the group of a and its mirror group. If any pupil of this group clashes, then so does a.

#### Dry run

The example class with n = 6. The entries 7 to 12 stand for "in team 2".

| Friendship | Merged | Roots of a and a + n | Clash? |
|---|---|---|---|
| `3 4` | 3 with 10, 9 with 4 | 3 and 9 | no |
| `2 3` | 2 with 9, 8 with 3 | 9 and 3 | no |
| `1 2` | 1 with 8, 7 with 2 | 3 and 9 | no |
| `4 1` | both pairs are together already | 9 and 3 | no |
| `5 6` | 5 with 12, 11 with 6 | 5 and 11 | no |

The roots of p and p + n at the end:

| Pupil | Root of p | Root of p + n | Team |
|---|---|---|---|
| 1 | 3 | 9 | 1 |
| 2 | 9 | 3 | 2 |
| 3 | 3 | 9 | 1 |
| 4 | 9 | 3 | 2 |
| 5 | 5 | 11 | 1 |
| 6 | 11 | 5 | 2 |

Prints `1 2 1 2 1 2`. For the ring of five, the fifth friendship `5 1` merges the two last groups, and the roots of 5 and 10 are equal: `IMPOSSIBLE`.

#### Java code

```java title="Alternative: union-find with two entries per pupil"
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
        // Entry p means "pupil p is in team 1", entry p + n means "pupil p is in team 2".
        parent = new int[2 * n + 1];
        size = new int[2 * n + 1];
        for (int i = 1; i <= 2 * n; i++) {
            parent[i] = i;
            size[i] = 1;
        }
        for (int i = 0; i < m; i++) {
            int a = nextInt(), b = nextInt();
            union(a, b + n);                           // a in team 1 goes together with b in team 2
            union(a + n, b);                           // and the other way round
            if (find(a) == find(a + n)) {              // a in team 1 forces a into team 2
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int p = 1; p <= n; p++) {
            out.append(find(p) < find(p + n) ? 1 : 2).append(' ');
        }
        System.out.println(out);
    }

    static int find(int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    static void union(int a, int b) {
        int ra = find(a), rb = find(b);
        if (ra == rb) return;
        if (size[ra] < size[rb]) {
            int t = ra;
            ra = rb;
            rb = t;
        }
        parent[rb] = ra;
        size[ra] += size[rb];
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n + m) · α(n))**, where α is the inverse Ackermann function, at most 4 for every input that fits into a computer. There are two merges and one comparison per friendship.

#### Space complexity

**O(n)**: two arrays with 2n + 1 entries. The friendships are not stored.

## 5. Comparison table

n = number of pupils (at most 100,000), m = number of friendships (at most 200,000). α is the inverse Ackermann function. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all divisions | O(2^n · m) | O(2^n · m) | O(m) |
| 2. Fill in round by round | O(n · m), fewer rounds if the order is lucky | O(n · m) | O(n + m) |
| 3. Spread with a queue | O(n + m) | O(n + m) | O(n + m) |
| Alt. Union-find, two entries | O((n + m) · α(n)) | O((n + m) · α(n)) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all divisions | Needs no idea; good as a test partner | Exponential | Up to about 20 pupils |
| 2. Fill in round by round | No neighbour lists; the idea of forcing is visible | Up to n rounds | Small classes, or as a step in the explanation |
| 3. Spread with a queue | Linear; finds the reason for a failure as well | Must know all friendships first | The answer |
| Alt. Union-find, two entries | Finds the first friendship that breaks it; little memory | The two entries need an explanation | Friendships that arrive one by one |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, the search with a queue.

**Is it optimal?** Yes, up to constant factors. In the worst case a correct program must read essentially all friendships, because a single one can turn "possible" into `IMPOSSIBLE`. So Ω(n + m) is a lower bound.

**When another one is better in practice:** union-find, if the friendships come as a stream, and the question is when the division becomes impossible. A depth-first search does the same work as the queue. It is a matter of taste, as long as you do not use deep recursion.

**When to stop:** after you have said why the first choice in a group is free, and why a clash proves `IMPOSSIBLE`. These two sentences are the content of this problem.

## 7. Interview script: code it and test it

### What I say while coding

> "One array `team`, with 0 for 'no team yet'. It does two jobs: it stores the answer, and it tells me who was visited. So I need no separate `seen` array."

> "`3 - team[pupil]` is the other team. It works because 1 + 2 = 3."

> "The queue is an `int` array with n places. Each pupil enters once, so that's enough."

> "The outer loop starts a search for every pupil who has no team. Without it, only the group of pupil 1 would get teams."

> "I print only at the very end. If I printed a group as soon as it's ready, a clash in a later group would come too late."

### Testing out loud

**Normal case:** the CSES example `1 2`, `1 3`, `4 5`. Pupil 1 gets 1, and 2 and 3 get 2. Then 4 starts a new group with 1, and 5 gets 2. Prints `1 2 2 1 2`. Correct.

**Two friends:** `1 2`. Prints `1 2`. Correct.

**Pupils without friends:** n = 4, friendship `2 3`. Pupil 1 starts, gets 1, and the queue is empty at once. Pupil 2 gets 1, pupil 3 gets 2. Pupil 4 starts, gets 1. Prints `1 1 2 1`. Correct.

**The clash comes later:** `1 2`, `3 4`, `4 5`, `5 3`. The first group is fine: 1 2. Then 3 gets 1, and 4 and 5 get 2. When 4 is taken out, its friend 5 has team 2 as well. Prints `IMPOSSIBLE`, and nothing before it. Correct.

**One friend of all:** `5 1`, `5 2`, `5 3`, `5 4`. Pupil 1 gets 1, pupil 5 gets 2, and then 2, 3 and 4 get 1. Prints `1 1 1 1 2`. Correct.

**Going by number fails:** `1 3`, `3 4`, `4 2`. Pupil 1 gets 1, 3 gets 2, 4 gets 1, 2 gets 2. Prints `1 2 2 1`. Pupil 2 got the team last, although the number is small.

**Long rings:** with 100,000 pupils the two waves meet at one pupil opposite to the start, and both say the same team. With 99,999, they meet at a friendship between two pupils in the same layer: `IMPOSSIBLE`. The queue never holds more than two pupils in a ring.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any valid division, pupils without friends, the counterexample to "by number" |
| First idea | 3 min | All divisions, its cost |
| Forced teams | 5 min | One free choice per group, the rest follows |
| Code | 8 min | Lists, outer loop, queue, three cases for a friend |
| Trace | 5 min | Ring of four, ring of five, two groups |
| Proof | 4 min | Odd cycle |
| Challenges and follow-ups | the rest, about 15 min | Showing the odd cycle, friendships that arrive over time |

**Where the time should go:** into the two proofs. Why may the first pupil always get team 1? Why is a clash final? Many candidates write the code and cannot answer the second one.

**If you get stuck:**

1. Write down team 1 for one pupil and fill in by hand what follows. You will see that you never have to guess.
2. If you don't know when to say `IMPOSSIBLE`, try a triangle. Then a ring with four, and one with five.
3. If the order of the friendships confuses you, write the version with rounds first. It needs no lists of friends.

## 9. Interviewer challenges

### About correctness

#### You found a clash. Maybe another first choice would have worked?

**What they are testing:** whether you can prove that a failure is final. This is the most important question here.

**How to reason:** separate the free choices from the forced ones. Then ask what changes if the free one is made differently.

**What I say:** "In each group I have one free choice, the team of the first pupil. With the other choice, every forced team in this group is swapped: all ones become twos, and the other way round. Two friends who had the same team still have the same team. So the clash stays. The other groups have no friendship with this one, so their choices can't help either."

**Nuance:** this argument needs exactly two teams. With three teams, a friend of team 1 can be in team 2 or 3, so nothing is forced, and a wrong choice can be the reason for a failure. That problem is much harder.

#### Can you show me why it is impossible?

**What they are testing:** whether you can turn the proof into a result that a user understands.

**How to reason:** the proof says that there is an odd cycle. The search has all the information to print it, if it remembers who gave the team to whom.

**What I say:** "I store for each pupil who gave the team, a `parent`. When x and y clash, I follow both chains back until they meet. The two ways and the friendship x–y form a cycle with an odd number of pupils. That's a proof anybody can check: put these pupils into two teams, and you will fail."

**Nuance:** the chains must be cut at the first common pupil. If you follow both to the start, you get a closed walk that uses some friendships twice. It has an odd length as well, but it is not a cycle. The lesson [[a8-odd-cycle-bipartite|Odd Cycle and Bipartite]] shows the code.

### About the details

#### Could you use depth-first search instead?

**What they are testing:** whether you know which property of the search you need.

**How to reason:** the proof uses only that a team is given next to a friend who has one, and that every friendship is looked at. The order does not appear.

**What I say:** "Yes. The teams would be the same, because they are forced once the first pupil is fixed. I'd avoid the recursive version. A chain of 100,000 pupils is 100,000 calls deep. When I tried such a recursive search with Java 17 on my laptop, it ended with a `StackOverflowError` after about 24,000 calls. The exact number depends on the machine and the settings."

**Nuance:** "the same teams" holds because both searches start each group with the smallest pupil and give team 1. The clash can show up at another friendship, but the answer `IMPOSSIBLE` is the same.

#### How would you test this, when many outputs are correct?

**What they are testing:** whether you can write a checker.

**How to reason:** split it into the two kinds of answers. A division can be checked directly. `IMPOSSIBLE` needs an independent decision.

**What I say:** "If the program prints teams, I check that there are exactly n numbers, each 1 or 2, and that no friendship has the same number twice. If it prints `IMPOSSIBLE`, I need to know whether that's true. For small classes I try all divisions. For large ones I build the input so that I know: I divide the pupils secretly first, and only make friendships between the two sides."

**Nuance:** the checker must also refuse `IMPOSSIBLE` when a division exists. It is easy to forget this direction, because there are no teams to check.

## 10. Follow-up questions the interviewer might ask

**"The friendships arrive one by one. After which one is it impossible for the first time?"**
Use the union-find version. Stop at the first friendship that puts `a` and `a + n` into one group. O(α(n)) per friendship, O(n) space. A binary search over the number of friendships with a complete search each time would also work, in O((n + m) log m).

**"Make the two teams as equal in size as possible."**
Each group can be swapped on its own. If group i has x_i pupils on one side and y_i on the other, you choose x_i or y_i for team 1. That is a subset-sum question: which totals can be reached? A table over all totals takes O(n · g) steps for g groups. That is O(n²) in the worst case, and with the usual tricks for equal group sizes it is about O(n · √n).

**"How many valid divisions are there?"**
Each group has exactly two: the forced one and its swap. With g groups there are 2^g divisions, or 0 if there is a clash anywhere. O(n + m) time. A pupil without friends is a group as well.

**"What about three teams?"**
Then nothing is forced after the first choice. Deciding whether three teams are enough is an NP-complete problem (graph 3-colouring). So no method is known that is fast for every input. For small classes, backtracking works. See [[a8-graph-coloring|Graph Coloring]].

**"Some pairs must be in the same team."**
Give each relation a sign: "different" or "same". In the search, a friend over a "same" relation gets the same team, and otherwise the other one. In the union-find version, merge a with b, and a + n with b + n. O(n + m) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Going through the pupils by number and giving the first free team.** With `1 3`, `3 4`, `4 2`, pupils 1 and 2 both get team 1, and nothing is left for pupil 4. But there is a solution.
- **Thinking that every ring is bad.** Rings with an even number of pupils are fine. Only odd ones fail.
- **Looking only for triangles.** The ring of five has no triangle, and it is impossible too.
- **Believing that few friendships are always possible.** Three friendships can form a triangle, and 100,000 others can be harmless.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Starting the search only from pupil 1
> The CSES example then prints `1 2 2 0 0`. The pupils 4 and 5 are in another group, and nobody gave them a team. A clash in another group would also be missed.

> [!MISTAKE] No check for friends who have a team already
> The triangle `1 2`, `2 3`, `3 1` then prints `1 2 2`. The friends 2 and 3 are in one team. Skipping visited nodes is right in a normal search. Here the visited friends are the ones that show the problem.

> [!MISTAKE] In union-find: merging only one of the two pairs
> With only `union(a, b + n)`, the ring of five prints `1 2 2 2 2` instead of `IMPOSSIBLE`. Both directions of the statement are needed.

- **Printing teams before all groups are finished.** Then `IMPOSSIBLE` appears after some numbers.
- **Storing the friendship for one pupil only.** Then the search can start on the wrong side and never reach the friend.
- **Giving a visited friend a new team.** A team must never change. If it is wrong, the answer is `IMPOSSIBLE`.

## 12. Pattern recognition

**The pattern:** two-colouring a graph. One free choice per component, everything else is forced along the edges, and an odd cycle is the only obstacle.

**Signals in the problem statement:**

- Two groups, two sides, two colours, two states.
- Rules of the form "these two must be different".
- The sizes of the groups do not matter.
- The output is a division or the word "impossible".

**Related problems in this list:**

- [[cses-building-roads|Building Roads]]: the same outer loop over components, without the teams.
- [[nc-number-of-connected-components|Number of Connected Components]]: how many separate groups there are, with union-find in full.
- [[cses-round-trip|Round Trip]]: find a cycle of any length and print it.
- [[cses-message-route|Message Route]]: the same search, but the distance is what counts.
- [[nc-evaluate-division|Evaluate Division]]: also spreads forced values along edges, with numbers instead of teams.

**Takeaway:** do not guess when you can deduce. One choice per component, then follow the edges. If two forced values disagree, the disagreement is a proof.

## 13. 60-second revision card

**Key insight:** in each group of linked pupils, one team can be chosen freely, and all others follow. A clash means an odd cycle, and then no division exists.

**Invariant:** every pupil with a team has the only team that fits to the first pupil of the group.

**Complexity:** O(n + m) time and space.

**Code skeleton:**

```java title="Building Teams: the core"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);           // use fast input when you submit
        int n = in.nextInt(), m = in.nextInt();
        List<List<Integer>> friends = new ArrayList<>();
        for (int i = 0; i <= n; i++) friends.add(new ArrayList<>());
        for (int i = 0; i < m; i++) {
            int a = in.nextInt(), b = in.nextInt();
            friends.get(a).add(b);
            friends.get(b).add(a);
        }
        int[] team = new int[n + 1];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start = 1; start <= n; start++) {
            if (team[start] != 0) continue;
            team[start] = 1;                           // a new group: a free choice
            queue.add(start);
            while (!queue.isEmpty()) {
                int pupil = queue.remove();
                for (int friend : friends.get(pupil)) {
                    if (team[friend] == 0) {
                        team[friend] = 3 - team[pupil];
                        queue.add(friend);
                    } else if (team[friend] == team[pupil]) {
                        System.out.println("IMPOSSIBLE");
                        return;
                    }
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int p = 1; p <= n; p++) out.append(team[p]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Start a search for every pupil without a team.
- Check friends who have a team already.
- Print nothing before all groups are done.
- Even rings are fine, odd rings are not.
- No recursion for chains of 100,000 pupils.

**What to say in one breath:** "I give the first pupil of each group team 1 and spread the opposite team with a BFS. All other teams are forced. If two friends get the same team, there's an odd cycle, and alternating teams around an odd cycle is impossible. Otherwise I print the teams. O(n + m)."
