---
problemId: cses-movie-festival-ii
title: Movie Festival II
source: cses
sourceUrl: https://cses.fi/problemset/task/1632
difficulty: medium
patterns: [sorting-searching, intervals, greedy, ordered-set]
relatedLessons: [a10-interval-scheduling, a10-sorting-greedy, a10-heap-greedy, c1-treemap, a2-intervals]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A festival shows n movies with known start and end times. A club has k members. Every member can watch one movie at a time, from its start to its end. Add up the number of movies watched by each member. Find the largest possible total.

**Example 1** (the CSES example)

- Input: `5 2` / `1 5` / `8 10` / `3 6` / `2 5` / `6 9`
- Output: `4`
- Why: one member watches 1–5 and 6–9, the other one 2–5 and 8–10. All five are impossible, because 1–5, 2–5 and 3–6 are shown at the same time and there are only two members.

**Example 2** (an extra example)

- Input: `6 2` / `1 3` / `2 5` / `6 8` / `4 9` / `2 6` / `9 12`
- Output: `5`
- Why: one member watches 1–3, 4–9 and 9–12, the other one 2–5 and 6–8. The movies 1–3, 2–5 and 2–6 overlap, so one of them must be left out.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ a < b ≤ 10^9 for every movie.
- Input: n and k, then one line `a b` per movie. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. If you know the version with one person, start from there. The new part is one decision, and it is easy to overlook. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve Example 2 by hand. Write down which member watches which movie.
3. Go through the movies in the order of their end times. Whenever two members are free, write down why you chose the one you chose.
4. Now make the other choice each time and see where it hurts.
5. Only then write code. Test it with k = 1, k = n, and many equal movies.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> With one person, you take the movie that ends first whenever it fits. Keep that order. For each movie there are now two questions: can anybody watch it, and if several can, who should?

> [!HINT] Hint 2: the kind of tool you need
> A member who has been free for a long time can still catch movies that started a while ago. Do not waste that. Give the movie to the member who fits most tightly. You need a collection of end times that can answer "what is the largest value that is not above x?" and that can change.

> [!HINT] Hint 3: almost the whole plan
> Sort the movies by end. Keep a sorted multiset with the time at which each member becomes free, at first k times 0. For each movie, look up the largest value that is at most its start. If there is none, skip the movie. Otherwise remove that value, insert the movie's end, and add 1 to the count.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `4` for Example 1 and `5` for Example 2
- [ ] With k = 1 it gives the same result as the version with one person
- [ ] I have an input on which "give it to any free member" loses a movie
- [ ] My collection can hold the same end time several times

## 3. Interview script: understand the problem (≈4 min)

**Me:** Each member watches a list of movies that don't overlap, and I add up the lengths of the lists. If two members watch the same movie, does it count twice?

**Interviewer:** How would you find out?

**Me:** From an example. In the first one, 6–9 and 8–10 are both compatible with 1–5 and 2–5. If a movie could count twice, both members could watch two movies each, in several ways, and that gives 4 as well. So it doesn't tell. Hmm. If it could count twice, each member would do the best plan for one person, and the answer would be k times the answer for one. The k would have no purpose.

**Interviewer:** Then assume that each movie counts once.

**Me:** Good. So I assign each movie to at most one member. Can a member go from a movie that ends at 5 to one that starts at 5?

**Interviewer:** Yes, as in the first part.

**Me:** Now the example by hand. Three movies contain the time between 3 and 5: 1–5, 2–5 and 3–6. Two members, so one of these is lost, at most 4 of 5. And 4 works: 1–5 with 6–9, and 2–5 with 8–10. Fine.

**Interviewer:** What if k is as large as n?

**Me:** Then everyone takes one movie and the answer is n. And k = 1 is the classic problem. But k can also be 100,000, so I have to be careful with anything that loops over the members for each movie. That would be up to n · k, 4 · 10^10.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | O(n log n) is fine. O(n²) is 4 · 10^10 steps and is not. |
| 1 ≤ k ≤ n | k can be as large as n, so O(n · k) is as bad as O(n²). |
| 1 ≤ a < b ≤ 10^9 | Times fit in an `int`. 0 is before every start, so it can stand for "has not watched anything". |
| Time limit 1 s | 4 · 10^5 numbers need fast input. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A movie counts once in the total | Each movie is given to one member or to nobody. |
| A member may start a movie when the last one ends | A member fits if their last end is `<=` the start. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The members are all alike | It matters only when a member is free again, not who it is. |
| Movies can have equal times | Nothing forbids it, so end times can repeat in my collection. |

### Edge cases I will keep in mind

- One movie and one member.
- k = 1: the version with one person.
- k = n: everybody can watch one movie, the answer is n.
- All movies equal: the answer is k.
- Several members who become free at the same time.
- Times at the limits, 1 and 10^9.

## 4. Think out loud: from first idea to best solution

> "Trying all assignments is exponential, (k + 1)^n. With one person the rule was to take movies in the order of their ends whenever they fit. With several people I keep the order, but when a movie fits for several members I have to pick one. The right pick is the member who became free latest. Finding that member with a loop costs O(k) per movie. A sorted multiset of end times answers the same question in O(log k)."

### Approach 1: Try every assignment (too slow)

#### What I say out loud

> "Every movie goes to one of the k members or to nobody. I sort by end first, so that for each member I need to remember only the end of the last movie. Then I try all possibilities with backtracking. That's up to (k + 1)^n paths, good for checking small cases."

#### Intuition

If the movies come in the order of their ends, each member watches their movies in this order as well. So a new movie fits for a member exactly when it starts at the end of their last movie or later. One number per member describes the whole situation.

#### Algorithm

1. Sort the movies by end. `last[m]` = 0 for every member m.
2. `assign(i)` returns the most movies that can be watched from movie i on, given the current `last`.
3. Try "nobody watches it": `assign(i + 1)`.
4. For each member m with `last[m] <= start`: set `last[m]` to the end of the movie, compute 1 + `assign(i + 1)`, and put the old value back.
5. Return the largest value.

Putting the old value back is the typical step of backtracking: every branch must start from the same situation. Here is a part of the search for three movies 1–4, 2–6, 5–8 and k = 2, below the choice "member 1 watches 1–4":

```text
1-4 to member 1                    last = [4, 0]
    2-6 to nobody                  last = [4, 0]
        5-8 to nobody, 1 or 2      best from here: 1
    2-6 to member 1                refused: 4 is later than 2
    2-6 to member 2                last = [4, 6]
        5-8 to nobody or 1         best from here: 1
        5-8 to member 2            refused: 6 is later than 5
    undo: member 2 gets 0 back     last = [4, 0]
undo: member 1 gets 0 back         last = [0, 0]
```

Notice the two undo lines. After them, `last` is what it was before the choice, and the next choice, "member 2 watches 1–4", starts from `[0, 0]` again.

#### Why it is correct

- **Only valid answers:** a member gets a movie only if it starts no earlier than their last one ended.
- **Cannot miss one:** take any valid assignment. Going through the movies by end time, each decision in it is one of the options that the program tries at that point.

#### Dry run

The three movies from above, 1–4, 2–6, 5–8, with k = 2:

| Choice for 1–4 | Best choice for 2–6 | Best choice for 5–8 | Total |
|---|---|---|---|
| nobody | member 1 or 2 | the other member | 2 |
| member 1 | member 2 | member 1 | 3 |
| member 2 | member 1 | member 2 | 3 |

It prints `3` after 28 calls. The second and third rows are the same plan with the names exchanged, and the program does that work twice. Example 1 takes 154 calls and Example 2 takes 331.

#### Java code

```java title="Approach 1: try every assignment, O((k + 1)^n) (only for small n and k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[][] movies;                               // {start, end}, sorted by end
    static int[] last;                                   // last[m] = when member m is free again

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        movies = new int[n][2];
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));
        last = new int[k];
        System.out.println(assign(0));
    }

    /** The most movies that can be watched from movies i, i + 1, ... with the current last[]. */
    static int assign(int i) {
        if (i == movies.length) return 0;
        int most = assign(i + 1);                        // nobody watches movie i
        for (int m = 0; m < last.length; m++) {
            if (last[m] <= movies[i][0]) {
                int before = last[m];
                last[m] = movies[i][1];
                most = Math.max(most, 1 + assign(i + 1));
                last[m] = before;                        // undo, then try the next member
            }
        }
        return most;
    }
}
```

#### Time complexity

**O((k + 1)^n · k)** in the worst case. There are at most k + 1 choices per movie, and each call loops over the k members. For n = 10 and k = 3 this is up to a million paths. For the real limits it is hopeless.

#### Space complexity

**O(n + k)**: the movies, one number per member, and a recursion of depth n + 1.

#### The bridge to the next approach

> "There are two kinds of choices here: is the movie watched at all, and by whom? With one person I know that a movie that fits should be taken, in the order of the ends. If that still holds, the first choice disappears. For the second one I look at two free members, one free since 3 and one free since 5. The movie starts at 6, so both can take it. But the one who is free since 3 could also watch something that starts at 4. The other one can't. So I should use up the member with fewer possibilities, the one who became free latest."

### Approach 2: Greedy, look through all members (too slow)

#### What I say out loud

> "I sort by end. For each movie I look at all members and pick, among those who are free at its start, the one whose last movie ended latest. If nobody is free, I skip the movie. That's a loop over k for each of n movies, which is too slow when both are large, but it shows the rule."

#### Intuition

A movie that comes later in the sorted order ends later, but it may start much earlier. Example 2 has such a movie: 4–9 comes after 6–8 in the order and starts before it. This is why it matters which member is still free early.

Here is the moment in which the choice is made. Member 1 is free since 3, member 2 since 5, and the movie 6–8 is next:

```mermaid title="Who should watch 6-8? The next movie decides"
flowchart TD
  S["free since: member 1 at 3, member 2 at 5"] -->|"6-8 to member 2 (tight fit)"| A["free: 3 and 8"]
  S -->|"6-8 to member 1"| B["free: 8 and 5"]
  A -->|"4-9 fits: 3 is not after 4"| C["free: 9 and 8, count 4"]
  B -->|"4-9 fits nobody"| D["free: 8 and 5, count 3"]
```

Notice that both branches watch 6–8 and keep one other member. The difference is what that member is still good for: free since 3 is better than free since 5.

This idea is called **best fit**: use the resource that fits most tightly, and keep the more flexible ones.

#### Algorithm

1. Sort the movies by end. `last[m]` = 0 for all members.
2. For each movie: among the members with `last[m] <= start`, find the one with the largest `last[m]`.
3. If there is one, set their `last` to the end of the movie and count it.

#### Why it is correct

**The plan is valid**, because a movie goes only to a member who is free at its start.

**It is the largest possible.** This is an [[a10-interval-scheduling|exchange argument]]. Claim: before each step, some best plan agrees with all our decisions so far. This is true at the start, since nothing has been decided. Take such a plan P, and let the next movie be m = [a, b].

- **Nobody is free at a.** Then P cannot contain m either, and it agrees with our skip.
- **We give m to member x**, the free member with the latest end. Three cases are possible in P:
  - *P gives m to x as well.* Nothing to do.
  - *P gives m to another free member y.* Then y became free no later than x, and x is free at a. From this movie on, exchange the rest of the plans of x and y. The part of y starts with m at a or later, so x can continue with it. The part of x starts after x's last end, so also after y's last end, and y can continue with it. The total is the same.
  - *P gives m to nobody.* Look at the next movie f that x watches in P. (If there were none, x could watch m in addition, and P would not be a best plan.) f comes later in the order, so it ends at b or later. Replace f by m. x can watch m, and is free again no later than after f. The total is the same.

In every case there is a best plan that also agrees with our decision on m. After the last movie, that best plan is ours.

#### Dry run

Example 2 with k = 2, sorted by end: 1–3, 2–5, 2–6, 6–8, 4–9, 9–12.

| Movie | last before | Free members | Pick | last after | count |
|---|---|---|---|---|---|
| 1–3 | [0, 0] | 1 and 2 | 1, both are equal | [3, 0] | 1 |
| 2–5 | [3, 0] | 2 | 2 | [3, 5] | 2 |
| 2–6 | [3, 5] | none | skip | [3, 5] | 2 |
| 6–8 | [3, 5] | 1 and 2 | 2, because 5 > 3 | [3, 8] | 3 |
| 4–9 | [3, 8] | 1 | 1 | [9, 8] | 4 |
| 9–12 | [9, 8] | 1 and 2 | 1, because 9 > 8 | [12, 8] | 5 |

It prints `5`.

#### Java code

```java title="Approach 2: greedy, scan all members, O(n · k) (only for small n · k)"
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
        in.nextToken();
        int k = (int) in.nval;
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));   // earliest end first
        int[] last = new int[k];                         // last[m] = when member m is free again
        int count = 0;
        for (int[] movie : movies) {
            int m = latestFree(last, movie[0]);
            if (m != -1) {
                last[m] = movie[1];
                count++;
            }
        }
        System.out.println(count);
    }

    /** Of the members who are free at this time, the one whose last movie ended latest; or -1. */
    static int latestFree(int[] last, int time) {
        int pick = -1;
        for (int m = 0; m < last.length; m++) {
            if (last[m] <= time && (pick == -1 || last[m] > last[pick])) pick = m;
        }
        return pick;
    }
}
```

#### Time complexity

**O(n log n + n · k)**: the sort, and for each movie a loop over all k members. With k = 10 that is fine. With n = 2 · 10^5 and k = 10^5 it is 2 · 10^10 steps, too many for one second.

#### Space complexity

**O(n + k)** for the movies and the array `last`.

#### The bridge to the next approach

> "The loop asks one question: what is the largest value in `last` that is at most a? In a sorted array I'd answer it with a binary search. But `last` changes: with every movie, one value is replaced by a larger one, and keeping an array sorted costs O(k) for shifting. A balanced search tree does all of it in O(log k): find the largest value that is not above a, remove it, insert a new one."

### Approach 3: Greedy with a sorted multiset (recommended)

#### What I say out loud

> "The members are interchangeable, so I store only their end times, in a `TreeMap` from end time to how many members have it. At the start it holds one key, 0, with count k. For each movie in the order of the ends I ask for `floorKey(start)`. If it's null, everybody is busy and I skip. Otherwise one member moves from that key to the movie's end. O(log k) per movie."

#### Intuition

A [[c1-treemap|TreeMap]] keeps its keys sorted. `floorKey(x)` returns the largest key that is not above x, or `null`. That is exactly the question from Approach 2.

Several members can be free at the same time, so the collection must be able to hold a value more than once (this is called a **multiset**). Java has no sorted multiset, and the usual replacement is a map from value to count.

The map for Example 2, before each movie:

```text
movie   map: end time x members     floorKey(start)    what happens
1-3     0 x2                        0                  0 -> 3
2-5     0 x1   3 x1                 0                  0 -> 5
2-6     3 x1   5 x1                 null (3 > 2)       skip
6-8     3 x1   5 x1                 5                  5 -> 8
4-9     3 x1   8 x1                 3                  3 -> 9
9-12    8 x1   9 x1                 9                  9 -> 12
end     8 x1   12 x1                                   count = 5
```

Notice that the counts always add up to k = 2. A member never leaves the map, they only move to a later time.

#### Algorithm

1. Sort the movies by end. Put key 0 with count k into the map.
2. For each movie, let `free = floorKey(start)`.
3. If `free` is `null`, skip the movie.
4. Otherwise lower the count of `free` by one, and remove the key if the count becomes 0. Raise the count of the movie's end by one. Add 1 to the answer.

#### Why it is correct

The program makes the decisions of Approach 2. The map holds the same end times as the array `last`, without the names of the members, and `floorKey` finds the largest one that is not above the start. The names never mattered in the proof: x was described only by the end time.

**Invariant:** after each movie, the map contains the end time of every member's last movie, with counts that add up to k, and some best plan agrees with all decisions so far.

**The 30-second version:** "Go by end time and take each movie that somebody can watch. Give it to the free member x who finished latest. If a best plan gives it to another free member y, I exchange the futures of x and y: both still fit. If a best plan leaves it out, I replace x's next movie by this one, which ends no later. So the choice never costs anything."

#### Dry run

Example 1 with k = 2. Sorted by end: 1–5, 2–5, 3–6, 6–9, 8–10.

| Movie | Map before | floorKey(start) | Decision | count |
|---|---|---|---|---|
| 1–5 | {0=2} | 0 | 0 → 5 | 1 |
| 2–5 | {0=1, 5=1} | 0 | 0 → 5 | 2 |
| 3–6 | {5=2} | null | everybody is busy until 5: skip | 2 |
| 6–9 | {5=2} | 5 | 5 → 9, one member stays at 5 | 3 |
| 8–10 | {5=1, 9=1} | 5 | 5 → 10 | 4 |

It prints `4`. The entry `5=2` shows why counts are needed: two members became free at the same time. For Example 2, see the picture above. It prints `5`.

#### Java code

```java title="Approach 3: greedy with a TreeMap as multiset (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeMap;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));   // earliest end first
        TreeMap<Integer, Integer> last = new TreeMap<>();   // end time -> members with that end
        last.put(0, k);                                  // nobody has watched anything yet
        int count = 0;
        for (int[] movie : movies) {
            Integer free = last.floorKey(movie[0]);      // the latest end that is <= this start
            if (free == null) continue;                  // every member is still busy
            removeOne(last, free);
            last.merge(movie[1], 1, Integer::sum);
            count++;
        }
        System.out.println(count);
    }

    /** One member leaves this end time. A key with no members must not stay in the map. */
    static void removeOne(TreeMap<Integer, Integer> last, int time) {
        int members = last.get(time);
        if (members == 1) last.remove(time);
        else last.put(time, members - 1);
    }
}
```

#### Time complexity

**O(n log n)**, in the worst case too. The sort needs O(n log n) comparisons. For each movie there are a few operations on a map with at most k keys, each O(log k), and k ≤ n. For n = 2 · 10^5 that is under a million map operations with up to about 18 levels, so roughly 10^7 steps, a rough tenth of a second.

#### Space complexity

**O(n + k)**, which is O(n): the movies and at most k map entries. The entries are objects, so the map is much larger than an array, but still only a few megabytes.

#### The bridge to the next approach

> "This is the answer I'd give. Its weak point is that it has to know all movies in advance, to sort by end. What if I hear about each movie only when it starts? Then I can't decide by end time. But I can start watching, and drop a movie later if too many run at the same time. Which one do I drop? The one that ends latest, because it blocks a member for the longest time."

### Alternative: Go by start time and drop the latest end

#### What I say out loud

> "I process the movies in the order of their starts and let somebody start each one. If more than k movies run at the same moment, one has to be given up, and I give up the one that ends latest. Movies that run to their end are counted. This works even if the movies become known only when they start."

#### Intuition

k members are enough for a set of movies exactly when never more than k of them run at the same time. The names can be filled in later: whenever a movie starts, some member is free.

So the question becomes: remove as few movies as possible so that at most k overlap at any time. When there are k + 1 at some moment, one of them has to go. All of them have already started, so they differ only in how long they still run.

#### Algorithm

1. Sort by start. `running` is a multiset with the ends of the movies being watched.
2. For each movie: first remove all movies from `running` that end at its start or earlier, and count them as watched.
3. Add the new movie. If more than k are running, remove the one with the largest end.
4. After the last movie, everything that is still running can be finished. Add its number to the count.

#### Why it is correct

- **Valid:** after step 3 at most k movies run at any time, so k members are enough.
- **Largest:** when k + 1 movies run at the same moment, every plan has to give up at least one of them. Suppose a best plan, equal to ours so far, gives up one that ends earlier and keeps the latest one. Exchange the two. From now on, the kept movie blocks a member for a shorter time, so at no later moment are there more movies running than before. The exchanged plan is valid and has the same size.

#### Dry run

Example 2 with k = 2, sorted by start (equal starts stay in input order):

| Movie | Finished so far | Running with the new movie | Dropped | Running after |
|---|---|---|---|---|
| 1–3 | 0 | 3 | | 3 |
| 2–5 | 0 | 3, 5 | | 3, 5 |
| 2–6 | 0 | 3, 5, 6 | the one ending at 6 | 3, 5 |
| 4–9 | 1 | 5, 9 | | 5, 9 |
| 6–8 | 2 | 8, 9 | | 8, 9 |
| 9–12 | 4 | 12 | | 12 |

Finished 4, still running 1. It prints `5`.

#### Java code

```java title="Alternative: order by start, drop the latest end (O(n log n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeMap;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        in.nextToken();
        int k = (int) in.nval;
        int[][] movies = new int[n][2];                  // {start, end}
        for (int[] movie : movies) {
            in.nextToken();
            movie[0] = (int) in.nval;
            in.nextToken();
            movie[1] = (int) in.nval;
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[0], y[0]));   // in order of start
        TreeMap<Integer, Integer> running = new TreeMap<>();   // end time -> movies with that end
        int size = 0;                                    // movies being watched right now
        int count = 0;                                   // movies watched to the end
        for (int[] movie : movies) {
            while (size > 0 && running.firstKey() <= movie[0]) {
                int finished = running.pollFirstEntry().getValue();
                size -= finished;
                count += finished;
            }
            running.merge(movie[1], 1, Integer::sum);
            size++;
            if (size > k) {                              // one too many: drop the latest end
                removeOne(running, running.lastKey());
                size--;
            }
        }
        System.out.println(count + size);                // the rest can all be finished
    }

    static void removeOne(TreeMap<Integer, Integer> running, int time) {
        int movies = running.get(time);
        if (movies == 1) running.remove(time);
        else running.put(time, movies - 1);
    }
}
```

#### Time complexity

**O(n log n)**: the sort, and for each movie one insertion and at most one removal from a map with at most k + 1 keys. The inner `while` loop removes each key once, so it costs O(n log k) over the whole run and not per movie.

#### Space complexity

**O(n)** with the sorted input. If the movies arrive one by one, O(k) is enough.

## 5. Comparison table

n is the number of movies, k the number of members, k ≤ n.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every assignment | O((k + 1)^n · k) | O((k + 1)^n · k) | O(n + k) |
| 2. Greedy, scan the members | O(n log n + n · k) | O(n log n + n · k) | O(n + k) |
| 3. Greedy with a multiset | O(n log n) | O(n log n) | O(n + k) |
| Alternative: by start, drop the latest end | O(n log n) | O(n log n) | O(n), or O(k) for a stream |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every assignment | No rule to prove | Hopeless beyond about ten movies | To test a greedy rule |
| 2. Scan the members | Shows the rule, easy to print who watches what | Slow when k is large | k up to a few hundred |
| 3. Multiset | Fast for every k, short main loop | The counts in the map need care | The answer to give |
| Alternative: by start | Works while movies are still being announced | Starts movies that it later gives up | Movies arrive in the order of their starts |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It is the one-person greedy plus one lookup, and the proof has three small cases.

**Is it optimal?** The total is the maximum, as proved. For the time: with k = 1 this contains the one-person problem, which needs O(n log n) comparisons in general. So nothing in the comparison model is faster in order of magnitude.

**When another is better in practice:** for a small k, say up to 20, the scan over a plain array is short, has no objects, and is a good choice. For movies that arrive over time, use the alternative.

**Where to stop:** at the multiset. I would explain Approach 2 first, because it contains the idea, and then say "the scan becomes a `floorKey`".

## 7. Interview script: code it and test it

### What I say while coding

> "I start the map with key 0 and count k. Every start is at least 1, so members who have not watched anything are always found, but only if nobody with a later end fits."

> "`floorKey` includes equality. That is what I want, because a member may go from one movie directly to the next."

> "It returns an `Integer`, which can be null. I check that before I use it."

> "When I lower a count to 0, I remove the key. Otherwise `floorKey` would find members who are not there."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `4`. Example 2 prints `5`.

**One movie, one member:** `1 1` / `4 6`. floorKey(4) = 0. It prints `1`.

**k = 1:** `3 1` / `3 5` / `4 9` / `5 8`. Map {0=1} → {5=1} for 3–5, then 5–8: floorKey(5) = 5, map {8=1}. 4–9: floorKey(4) is null. It prints `2`, the result of [[cses-movie-festival|Movie Festival]].

**k = n:** `3 3` / `1 9` / `2 8` / `3 7`. Every movie finds a member at key 0. The map ends as {7=1, 8=1, 9=1}. It prints `3`.

**All equal:** `4 2` with four times `2 7`. Two movies use up key 0, the map is {7=2}, and floorKey(2) is null for the others. It prints `2`.

**Free at the same time:** `4 2` / `1 4` / `1 4` / `4 6` / `4 6`. After two movies the map is {4=2}. The next two find key 4 one after the other. It prints `4`.

**Times at the limits:** `2 1` / `1 1000000000` / `999999999 1000000000`. The first movie moves the only member to 10^9, and the second one finds nobody. It prints `1`.

**Official tests:** the site stores the 10 smallest of the 15 official tests, with at most 10 movies each. All programs on this page pass them. I checked the largest sizes with my own inputs.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | A movie counts once, touching is allowed, k can be large |
| Start from one person | 4 min | Sort by end, take what fits |
| Who takes the movie? | 7 min | Counterexample for "any member", then best fit |
| Proof | 7 min | The exchange with three cases |
| From scan to multiset | 4 min | `floorKey`, counts, key 0 |
| Code | 7 min | Sort, loop, remove one |
| Test | 5 min | Both examples, k = 1, equal end times |
| Follow-ups | 5 min | Printing the plan, movies arriving over time |
| Reserve | 2 min | |

The critical minutes are those on "who takes the movie?". Do not say "any free member" and move on.

**When stuck on the choice of the member:** draw two members with different free times and look for a movie that only one of them can still watch.

**When stuck on the proof:** use letters for two members, x and y, and exchange everything they do from now on. Most scheduling proofs with several equal machines work like this.

**When you do not remember `floorKey`:** describe the operation, "largest key not above this value", and write the scan. The method name is a detail.

## 9. Interviewer challenges

### About the rule

#### Why can't any free member take the movie?

**What they are testing:** whether you saw that this is a decision at all.

**How to reason:** find a later movie, in the order of the ends, that starts earlier.

**What I say:** "Take 1–3, 2–5, 6–8, 4–9 with two members. After the first two movies, one member is free since 3 and one since 5. If the first one takes 6–8, then nobody can watch 4–9, because the other one is busy until 5. That gives 3. If the member who is free since 5 takes 6–8, the one who is free since 3 watches 4–9, and the total is 4."

**Nuance:** with one member there is no choice, so a solution that ignores the question passes every test with k = 1. It also passes the official example.

#### Could you run the one-person greedy k times and remove the chosen movies each time?

**What they are testing:** whether you can break an idea that sounds natural.

**How to reason:** the first person takes the best for themselves, not for the group.

**What I say:** "No. Take 1–6, 4–7, 7–8, 6–9 with two members. The first round takes 1–6 and 7–8. What is left is 4–7 and 6–9, which overlap, so the second round gets one movie. Total 3. But 1–6 with 6–9 and 4–7 with 7–8 gives all 4."

**Nuance:** the first round makes the best choice for one person. The problem asks for the best total, and there the first person has to leave 7–8 to the other one. On Example 2 this method also fails: it finds 4.

#### Your greedy never skips a movie that somebody could watch. Why is that safe?

**What they are testing:** the third case of the proof, which is often forgotten.

**How to reason:** compare with a plan that skips it on purpose.

**What I say:** "Suppose a best plan leaves movie m out, although member x could watch it. Then x's next movie in that plan comes later in my order, so it ends no earlier than m. I replace it by m. x is free again at the same time or earlier, and the total is unchanged. If x had no next movie, adding m would improve the plan, which can't be."

**Nuance:** this is where the order by end is used. In the order of the starts the next movie could end earlier than m, and the replacement could break the plan.

### About the code

#### Why a map with counts and not a `TreeSet` or a `PriorityQueue`?

**What they are testing:** choice of the data structure by its operations.

**How to reason:** list what you need: the largest value not above x, remove it, insert, duplicates.

**What I say:** "A `TreeSet` drops duplicates, and two members can become free at the same time. A `PriorityQueue` gives me only its smallest or largest element, but I need the largest one below a limit that changes with each movie. A `TreeMap` from time to count supports both."

**Nuance:** a `TreeSet` works if each element is made unique, for example with the pair (time, member number). That also gives you the plan for printing.

## 10. Follow-up questions the interviewer might ask

**"Print for each movie who watches it."**
Store pairs (end time, member number) in a `TreeSet`, and look up the largest pair with a time not above the start. O(n log n) time and O(n) space, and each found pair names the member.

**"How many members are needed to watch all movies?"**
The largest number of movies running at the same time. A sweep over sorted starts and ends finds it in O(n log n) time. This is [[nc-meeting-rooms-ii|Meeting Rooms II]], and with room numbers it is [[cses-room-allocation|Room Allocation]].

**"The movies are announced only when they start."**
That is the alternative: start everything and drop the movie with the latest end when more than k run. O(log k) per movie and O(k) space.

**"Each movie has a rating, and the total rating counts."**
The greedy exchange no longer works, since a movie can be worth more than its replacement. For one member, use a table as in [[cses-projects|Projects]], O(n log n). For k members it can be solved as a minimum-cost flow with k units on the time line, with about k shortest-path runs. I would name it and not code it.

**"The members arrive at different times."**
Start the map with their arrival times and not with k times 0. The proof uses only the times at which members are free, so nothing else changes. O(n log n + k log k) time. If some member arrives after a movie's start, `floorKey` already excludes them.

**"What if k is tiny, like 2 or 3?"**
Use the array and the scan. O(n log n + n · k) time, O(k) extra space after the sort, and no map objects.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Giving the movie to the first free member.** Example 2 then prints `4` and not `5`. Example 1 still prints the right `4` (verified).
- **Giving it to the member who has waited longest.** It sounds fair and is the worst choice. Example 2 prints `4` as well (verified).
- **Solving for one person k times.** 1–6, 4–7, 7–8, 6–9 with k = 2 gives 3 and not 4 (verified).
- **Sorting by start and keeping the rest.** With `1 100`, `2 3`, `4 5` and k = 1, the program prints `1` and not `2` (verified). Both examples pass.
- **Multiplying the one-person answer by k.** It counts the same movies several times.

### Implementation mistakes

> [!MISTAKE] Overwriting the count
> With `last.put(movie[1], 1)` and not `merge`, a member disappears when two become free at the same time. Example 1 prints `3` (verified). Example 2 still prints `5`, because all its end times are different.

- **Leaving a key with count 0 in the map.** If the key is not removed, the same member can be used again and again. The program prints n: `5` and `6` for the examples (verified).
- **`lowerKey` and not `floorKey`.** Touching movies are refused: `1 4`, `1 4`, `4 6`, `4 6` with k = 2 prints `2` and not `4` (verified). Both examples pass, so test this case yourself.
- **Forgetting to put the k idle members into the map.** Every lookup returns `null`, and the program prints `0` (verified).
- **Unboxing `null`.** `int free = last.floorKey(...)` throws a `NullPointerException` when everybody is busy. Keep the result as an `Integer` until it is checked.

## 12. Pattern recognition

**The pattern:** greedy scheduling on k equal machines. Process the intervals by end time, and give each one to the machine that fits most tightly. A sorted multiset finds that machine.

**Signals in the problem statement:**

- Intervals that must not overlap, and several equal people, rooms or machines.
- The number of served intervals counts, not a value.
- "Find the largest one that is not above x, and use it up" appears in your own plan. That is a sorted multiset.

**Related problems in this list:**

- [[cses-movie-festival|Movie Festival]]: the case k = 1.
- [[cses-room-allocation|Room Allocation]]: all intervals must be served, and the number of rooms is asked.
- [[cses-concert-tickets|Concert Tickets]]: the same "largest value not above x, then remove it", without the scheduling.
- [[cses-towers|Towers]]: put each item where it fits most tightly.
- [[cses-projects|Projects]]: one person, with rewards.

**Takeaway:** when several resources can do the job, use the one that is good for the least. Keep the flexible ones.

## 13. 60-second revision card

**Key insight:** by end time, take each movie that somebody can watch, and give it to the free member whose last movie ended latest. Members who have been free for longer can still catch earlier starts.

**Invariant:** the map holds the k times at which the members are free, and some best plan agrees with all decisions so far.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Movie Festival II, greedy with a multiset"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeMap;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int[][] movies = new int[(int) in.nval][2];
        in.nextToken();
        TreeMap<Integer, Integer> last = new TreeMap<>();
        last.put(0, (int) in.nval);
        for (int[] movie : movies) {
            for (int j = 0; j < 2; j++) {
                in.nextToken();
                movie[j] = (int) in.nval;
            }
        }
        Arrays.sort(movies, (x, y) -> Integer.compare(x[1], y[1]));
        int count = 0;
        for (int[] movie : movies) {
            Integer free = last.floorKey(movie[0]);
            if (free == null) continue;
            int members = last.get(free);
            if (members == 1) last.remove(free);
            else last.put(free, members - 1);
            last.merge(movie[1], 1, Integer::sum);
            count++;
        }
        System.out.println(count);
    }
}
```

**Main traps:**

- Not any free member: the one with the latest end that still fits.
- End times can repeat, so count them.
- Remove a key when its count reaches 0.
- `floorKey`, not `lowerKey`. It can be `null`.

**What to say in one breath:** "I sort by end time and keep the members' free times in a sorted multiset, at first k zeros. For each movie I take the largest free time that is not after its start and replace it by the movie's end. If there is none, I skip the movie. An exchange of the two members' futures proves that this choice is safe. O(n log n) time, O(n) space."
