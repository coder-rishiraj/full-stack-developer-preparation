---
problemId: cses-houses-and-schools
title: Houses and Schools
source: cses
sourceUrl: https://cses.fi/problemset/task/2087
difficulty: hard
patterns: [advanced, divide-and-conquer-dp, partition-dp, prefix-sums, median]
relatedLessons: [a11-partition-dp, a11-1d-dp, a2-prefix-suffix, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

There are n houses in a row, numbered 1 to n. The distance between the houses a and b is |a − b|. In house i live c_i children. Choose k different houses and open a school in each of them. Every child walks to the nearest school. Print the smallest possible sum of all walking distances.

**Example 1** (the CSES example)

- Input: n = 6, k = 2, children `2 7 1 4 6 4`
- Output: `11`
- Why: put the schools into the houses 2 and 5. The 2 children of house 1 walk 1 step, and so do the child of house 3, the 4 children of house 4 and the 4 of house 6. That is 2 + 1 + 4 + 4 = 11.

**Example 2** (an extra example)

- Input: n = 4, k = 2, children `3 1 1 4`
- Output: `2`
- Why: with schools in the houses 1 and 4, only the two children in the middle walk, one step each.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 3000.
- 1 ≤ c_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Start with k = 1: where should a single school be? Then think about two schools and about who walks where.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Solve k = 1 by hand for Example 1. What happens to the total if the school moves one house to the right?
3. Describe the situation between two neighbouring schools. Which children go left, and which go right?
4. Write a correct solution with three nested loops. Count its steps for n = k = 3000.
5. Test with k = n, with one house, and with 10^9 children in each house.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know the houses p < q of two neighbouring schools. The children between them don't care about any other school. Can you compute their total distance without a loop, if you have prepared some sums?

> [!HINT] Hint 2: the kind of tool you need
> Let best[j][q] be the smallest distance of all children in the houses 1 to q, if the j-th school is in house q. It is a minimum over the house p of the school before. The best p never moves to the left when q moves to the right. Use this with divide and conquer: compute the middle house first.

> [!HINT] Hint 3: almost the whole plan
> Store the prefix sums of c_i and of i · c_i. Then the cost between p and q is O(1): the houses up to (p + q) / 2 go to p, the others to q. For each number of schools, call solve(lo, hi, from, to): try all p for the middle house, remember the best one, and split the range of p for the two halves. At the end, choose the last school, and add the children behind it.

**Check yourself before revealing the walkthrough**

- [ ] The examples give 11 and 2
- [ ] k = n gives 0
- [ ] For k = 1, I know which house is the best without trying all
- [ ] Four houses with 10^9 children each and k = 1 give 4000000000
- [ ] I can say how the children in front of the first and behind the last school are counted

## 3. Interview script: understand the problem (≈4 min)

**Me:** Exactly k schools, in different houses. Schools can't be between houses?

**Interviewer:** Right. A school is always in a house.

**Me:** If a child is exactly in the middle of two schools, both are fine. The distance is the same. Let me start with one school for Example 1.

```text
house            1   2   3   4   5   6
children         2   7   1   4   6   4       24 together

school in 1      total 65
school in 2            45
school in 3            39
school in 4            35     best
school in 5            39
school in 6            55
```

**Me:** From 3 to 4, the 10 children on the left walk one step more, and the 14 others one step less. So the total falls by 4. The school should move to the right as long as more children are on the right side. It ends at the house of the middle child. That's called the **weighted median**.

**Interviewer:** And for more schools?

**Me:** Could I open one school after the other, each at the best place for the moment? Let me test `8 4 8` with two schools. The best single school is in the middle, with 16. After that, a second school saves only 8, and 8 is left. But schools in the houses 1 and 3 give 4. So that's wrong. All places depend on each other.

**Interviewer:** How do they depend on each other?

**Me:** Only through neighbours. The children between two neighbouring schools go to one of these two. That sounds like a table from left to right.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, k ≤ 3000 | n · k = 9 · 10^6 table entries are fine. Trying n candidates for each is not. |
| c_i ≤ 10^9 | The total is below 3000 · 3000 · 10^9 = 9 · 10^15. That needs `long`, and it fits. |
| c_i ≥ 1 | No negative weights. The proof needs this. |
| k ≤ n | There are always enough different houses. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A school is in a house, one per house | The state can be the house of the last school. |
| A child in the middle may choose either school | I may round the middle in either direction. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the total distance is printed | I store no positions. |
| A school in every house gives 0 | For k = n nobody walks. |

### Edge cases I will keep in mind

- One house.
- k = n.
- k = 1, so there are no two neighbouring schools at all.
- One house with very many children at the end.
- The largest values.

## 4. Think out loud: from first idea to best solution

> "All sets of k houses are too many. The street falls apart into groups, one per school, so I can use a table over groups. Each group needs its best single school. Then I make the table faster, because the best cuts are in order. At the end I look at the memory, and find a simpler way to see the groups."

### Approach 1: Try all sets of houses (too slow)

#### What I say out loud

> "I choose the houses of the schools in rising order, by recursion. For each complete choice I compute the distance of every child to its nearest school."

#### Intuition

This follows the text of the problem word by word.

```mermaid title="Example 2, 3 1 1 4 with k = 2: all choices and their totals"
flowchart TD
    A["choose 2 of 4 houses"] --> B["first school in 1"]
    A --> C["first school in 2"]
    A --> D["first school in 3"]
    B --> E["1 and 2: 9"]
    B --> F["1 and 3: 5"]
    B --> G["1 and 4: 2, best"]
    C --> H["2 and 3: 7"]
    C --> I["2 and 4: 4"]
    D --> J["3 and 4: 7"]
```

#### Algorithm

1. `choose(first, left, place)`: if no school is left, return `walk(place)`.
2. Otherwise try each house from `first` on that leaves enough houses for the other schools. Return the smallest result.
3. `walk` adds up children times the distance to the nearest school.

#### Why it is correct

Every set of k houses is built once, in rising order. For each set the total is computed as the statement says.

#### Dry run

Example 2.

| Schools | Distances of the houses 1..4 | Total |
|---|---|---|
| 1, 2 | 0, 0, 1, 2 | 1 + 8 = 9 |
| 1, 3 | 0, 1, 0, 1 | 1 + 4 = 5 |
| 1, 4 | 0, 1, 1, 0 | 1 + 1 = 2 |
| 2, 3 | 1, 0, 0, 1 | 3 + 4 = 7 |
| 2, 4 | 1, 0, 1, 0 | 3 + 1 = 4 |
| 3, 4 | 2, 1, 0, 0 | 6 + 1 = 7 |

#### Java code

```java title="Approach 1: try all sets of houses (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int n;
    static int[] children;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        n = read(in);
        int k = read(in);
        children = new int[n + 1];                          // houses 1..n
        for (int i = 1; i <= n; i++) children[i] = read(in);
        System.out.println(choose(1, k, new int[k]));
    }

    /** Try all places for the last left schools, all from house first on. place holds the schools. */
    static long choose(int first, int left, int[] place) {
        if (left == 0) return walk(place);
        long best = Long.MAX_VALUE;
        for (int house = first; house <= n - left + 1; house++) {
            place[place.length - left] = house;
            best = Math.min(best, choose(house + 1, left - 1, place));
        }
        return best;
    }

    /** The total distance if each child goes to the nearest school. */
    static long walk(int[] place) {
        long total = 0;
        for (int i = 1; i <= n; i++) {
            int nearest = n;
            for (int school : place) nearest = Math.min(nearest, Math.abs(school - i));
            total += (long) children[i] * nearest;
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(C(n, k) · n · k)**, where C(n, k) is the number of ways to choose k of n houses. For n = 60 and k = 30 there are already more than 10^17 ways.

#### Space complexity

**O(n)**: the children, the places, and a recursion of depth k.

#### The bridge to the next approach

> "Most of these choices share large parts. If the last two schools stay the same, the rest of the street is a smaller problem of the same kind. I need a way to cut the street into independent parts. Each school serves a group of neighbouring houses. So I cut the street into k groups, and each group gets its own school."

### Approach 2: Groups of houses, layer by layer (too slow)

#### What I say out loud

> "I cut the street into k groups of neighbouring houses and give each group its best single school. First I compute the cost of every possible group. Then I use a table: the best total for the first i houses with j groups. For each entry I try all starts of the last group."

#### Intuition

A child may be sent to the school of its own group even if another school is nearer. That can only make the total larger. In the best way to cut, each child is in the group of its nearest school. So the best total over all cuts is the answer.

**The cost of one group.** The best school of the group l..r is at the middle child. I need two prefix sums (see [[a2-prefix-suffix|prefix sums]]):

- `count[i]`: the children in the houses 1 to i,
- `weight[i]`: the sum of i · c_i for the houses 1 to i.

For the houses l to s on the left of school s, the total distance is s · (number of children) − (sum of i · c_i). On the right it is the other way round. So the cost is O(1) once s is known.

```text
group 3..6 of Example 1, school s = 5

house           3    4    5    6
children        1    4    6    4        15 together
distance        2    1    0    1        cost 2 + 4 + 0 + 4 = 10

children up to house 4:   5     less than half of 15
children up to house 5:  11     at least half: school in 5
```

When r grows, the middle child moves only to the right. So for a fixed l, one pointer finds all schools.

#### Algorithm

1. Read c and build `count` and `weight`.
2. For each l, move r from l to n and s along with it, while less than half of the children are in l..s. Store the cost in `cost[l][r - l]`.
3. The first layer is `cost[1][i - 1]`: one school for the houses 1..i.
4. For j = 2 to k: `now[i]` is the minimum of `before[m] + cost[m + 1][i - m - 1]` over the cuts m from j − 1 to i − 1. Then swap the arrays.

#### Why it is correct

**The middle child is right.** Move the school from s to s + 1. Everyone up to s walks one step more, everyone behind s one step less. So the move helps exactly if fewer children are up to s than behind it. The loop stops at the first s for which this isn't the case. Further to the right it is never the case again, because the left side only grows.

**The groups are right.** Each cut into groups with one school each gives a total that is at least the true walking distance for these schools. And for the best set of schools, the houses with the same nearest school are neighbours. (Ties go to the left school.) This cut reaches the true total.

**The table** tries every last group, and the rest is a smaller problem of the same kind. This is a [[a11-partition-dp|partition DP]].

#### Dry run

Example 1. The costs of all groups l..r:

| l | r = 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| 1 | 0 | 2 | 3 | 11 | 27 | 35 |
| 2 | | 0 | 1 | 9 | 21 | 29 |
| 3 | | | 0 | 1 | 6 | 10 |
| 4 | | | | 0 | 4 | 8 |
| 5 | | | | | 0 | 4 |
| 6 | | | | | | 0 |

The layers:

| Schools | i = 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| 1 | 0 | 2 | 3 | 11 | 27 | 35 |
| 2 | – | 0 | 1 | 3 | 7 | **11** |

For i = 6 the candidates are 0 + 29, 2 + 10, 3 + 8, 11 + 4 and 27 + 0. The best is 3 + 8 = 11, the groups 1..3 and 4..6.

#### Java code

```java title="Approach 2: groups of houses, layer by layer (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        long[] count = new long[n + 1];                     // children in the houses 1..i
        long[] weight = new long[n + 1];                    // sum of i * children[i] for the houses 1..i
        for (int i = 1; i <= n; i++) {
            long c = read(in);
            count[i] = count[i - 1] + c;
            weight[i] = weight[i - 1] + c * i;
        }
        long[][] cost = groupCosts(n, count, weight);

        long[] before = new long[n + 1], now = new long[n + 1];
        for (int i = 1; i <= n; i++) before[i] = cost[1][i - 1];        // one school
        for (int schools = 2; schools <= k; schools++) {
            allCuts(cost, before, now, schools);
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    /** cost[l][r - l] = total distance of the houses l..r to the best single school among them. */
    static long[][] groupCosts(int n, long[] count, long[] weight) {
        long[][] cost = new long[n + 1][];
        for (int l = 1; l <= n; l++) {
            cost[l] = new long[n - l + 1];
            int s = l;                                      // the school: the middle child lives here
            for (int r = l; r <= n; r++) {
                while (2 * (count[s] - count[l - 1]) < count[r] - count[l - 1]) s++;
                long left = s * (count[s] - count[l - 1]) - (weight[s] - weight[l - 1]);
                long right = (weight[r] - weight[s]) - s * (count[r] - count[s]);
                cost[l][r - l] = left + right;
            }
        }
        return cost;
    }

    /** before[m] = best total for the houses 1..m with schools - 1 schools. Fill now[i] for schools schools. */
    static void allCuts(long[][] cost, long[] before, long[] now, int schools) {
        for (int i = schools; i < now.length; i++) {
            now[i] = Long.MAX_VALUE;
            for (int m = schools - 1; m < i; m++) now[i] = Math.min(now[i], before[m] + cost[m + 1][i - m - 1]);
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² · k).** The costs take O(n²), because s moves at most n steps for each l. The layers try up to n³ / 6 = 4.5 · 10^9 cuts for n = k = 3000. By the rough rule of 10^8 simple steps per second, this is too slow.

#### Space complexity

**O(n²)** for the costs: about 4.5 million `long` values, 36 MB. The layers need O(n).

#### The bridge to the next approach

> "The costs are cheap, the layers are expensive. For each house I try all cuts. Let me see which cuts win in the second layer of Example 1."

```text
last house i       2   3   4   5   6
best cut m         1   1   2   3   3
```

> "They never go back. If a house is added at the right end, the last school is pulled to the right, and its group may give up houses on the left, but it doesn't want more of them. I know this from [[cses-subarray-squares|Subarray Squares]]: if I can prove it, I can search the middle house first and split the cuts."

### Approach 3: Divide and conquer over the cuts

#### What I say out loud

> "The best cut never moves to the left when the last house moves to the right. So I compute the middle house of the layer by trying all its cuts. The houses to the left need only cuts up to the best one, the houses to the right only cuts from it on. This gives n log n per layer."

#### Intuition

This is **divide and conquer optimization**. Its home on this site is [[cses-subarray-squares|Subarray Squares]]; here is what I need.

```mermaid title="Layer 2 of Example 1: houses, allowed cuts, and the best cut of the middle house"
flowchart TD
    A["houses 2..6, cuts 1..5: house 4 cuts at 2"] --> B["houses 2..3, cuts 1..2: house 2 cuts at 1"]
    A --> C["houses 5..6, cuts 2..5: house 5 cuts at 3"]
    B --> D["house 3, cuts 1..2: cuts at 1"]
    C --> E["house 6, cuts 3..5: cuts at 3"]
```

Notice that the ranges of cuts on one level overlap only at their ends. So a level tries about n cuts, no matter how many calls it has.

#### Algorithm

1. Build `count`, `weight` and the costs of all groups, as in Approach 2.
2. For each layer call `solve(schools, n, schools - 1, n - 1)`.
3. `solve(lo, hi, from, to)`: try all cuts for the middle house, and store the best total. Then call `solve` for the left half with from..cut and for the right half with cut..to.

#### Why it is correct

**The condition.** Let w(X) be the cost of a group X with its best school. Take three neighbouring parts A, M, Z of the street, from left to right. Then

w(A and M) + w(M and Z) ≤ w(A and M and Z) + w(M).

This is the **quadrangle inequality**. To prove it, let s be the best school of the large group and t the best school of M. Say s ≤ t; the other case is the mirror image. Now give s to the group A and M, and t to the group M and Z. Compare this with the right side, where A, M, Z use s, and M uses t:

- A uses s on both sides.
- M uses s once and t once on both sides.
- Z uses t instead of s. Since s ≤ t and t lies in M, in front of Z, this is a shorter way or an equal one.

So the left side is at most as large. Better schools can only lower it further.

**The order of the cuts.** Let u be the leftmost best cut for house i, take m < u and i' > i. With A = houses m + 1..u, M = u + 1..i, Z = i + 1..i', the inequality says: from i to i', the cost for the cut m grows at least as much as the cost for the cut u. So m stays strictly worse than u. The best cut for i' is at u or behind it.

**The recursion** keeps its promise that the best cuts of lo..hi lie in from..to. So no best cut is lost.

#### Dry run

Example 1, layer 2.

| Houses | mid | Cuts tried | Best total | Best cut |
|---|---|---|---|---|
| 2..6 | 4 | 1..3 | 3 | 2 |
| 2..3 | 2 | 1 | 0 | 1 |
| 3 | 3 | 1..2 | 1 | 1 |
| 5..6 | 5 | 2..4 | 7 | 3 |
| 6 | 6 | 3..5 | 11 | 3 |

12 cuts are tried instead of 15. For n = k = 3000 with random values I counted 33,974,152 instead of about 4.5 · 10^9.

#### Java code

```java title="Approach 3: divide and conquer over the cuts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[][] cost;
    static long[] before, now;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        long[] count = new long[n + 1];                     // children in the houses 1..i
        long[] weight = new long[n + 1];                    // sum of i * children[i] for the houses 1..i
        for (int i = 1; i <= n; i++) {
            long c = read(in);
            count[i] = count[i - 1] + c;
            weight[i] = weight[i - 1] + c * i;
        }
        cost = groupCosts(n, count, weight);

        before = new long[n + 1];
        now = new long[n + 1];
        for (int i = 1; i <= n; i++) before[i] = cost[1][i - 1];        // one school
        for (int schools = 2; schools <= k; schools++) {
            solve(schools, n, schools - 1, n - 1);
            long[] old = before;
            before = now;
            now = old;
        }
        System.out.println(before[n]);
    }

    /** cost[l][r - l] = total distance of the houses l..r to the best single school among them. */
    static long[][] groupCosts(int n, long[] count, long[] weight) {
        long[][] cost = new long[n + 1][];
        for (int l = 1; l <= n; l++) {
            cost[l] = new long[n - l + 1];
            int s = l;                                      // the school: the middle child lives here
            for (int r = l; r <= n; r++) {
                while (2 * (count[s] - count[l - 1]) < count[r] - count[l - 1]) s++;
                long left = s * (count[s] - count[l - 1]) - (weight[s] - weight[l - 1]);
                long right = (weight[r] - weight[s]) - s * (count[r] - count[s]);
                cost[l][r - l] = left + right;
            }
        }
        return cost;
    }

    /** Fill now[lo..hi]. The best cuts for these houses lie in from..to. */
    static void solve(int lo, int hi, int from, int to) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, cut = from;
        long best = Long.MAX_VALUE;
        for (int m = from; m <= Math.min(to, mid - 1); m++) {
            long total = before[m] + cost[m + 1][mid - m - 1];
            if (total < best) {
                best = total;
                cut = m;
            }
        }
        now[mid] = best;
        solve(lo, mid - 1, from, cut);
        solve(mid + 1, hi, cut, to);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n² + k · n log n).** The costs take O(n²). Each layer has at most 12 levels of recursion for n = 3000, and each level tries less than 2n cuts.

#### Space complexity

**O(n²)** for the cost table, 36 MB.

#### The bridge to the next approach

> "This is fast enough. But most of my code and all of my memory go into the best school of each group. Why do I need that? I describe a group by its two ends, and then I have to search for its school. If I describe the street by the *schools* instead, the borders between the groups come for free: they lie in the middle between two schools."

### Approach 4: From school to school (recommended)

#### What I say out loud

> "The state is the house of the last school. For two neighbouring schools p < q, the houses in between go to the nearer one: the left half to p, the right half to q. With two prefix sums this is O(1), without any table. The rest is the same divide and conquer: the best previous school never moves to the left."

#### Intuition

```text
Example 1, schools 2 and 5

house        1  |  2     3  |  4     5  |  6
             |     S  <--+     +-->  S     |
             +-->                       <--+

before 2: all go right       between 2 and 5        behind 5: all go left
cost 2                       middle (2 + 5)/2 = 3   cost 4
                             house 3 to 2: 1
                             house 4 to 5: 4
total        2       +            5         +              4       =  11
```

Every child is in front of the first school, between two neighbouring schools, or behind the last one. So the total is the sum of such pieces, and each piece depends on at most two schools.

`before[q]` is the smallest total for the children in the houses 1 to q, if the last school so far is in house q.

#### Algorithm

1. Build `count` and `weight`.
2. First school in q: `before[q] = q * count[q] - weight[q]`. All children in front of q walk to the right.
3. For each further school: `now[q]` is the minimum over p < q of `before[p] + between(p, q)`. Compute it with `solve`, as in Approach 3.
4. `between(p, q)`: let `half` be (p + q) / 2, rounded down. The houses p + 1..half go to p, the houses half + 1..q go to q.
5. At the end, choose the last school p. Add the way back for all houses behind it: `(weight[n] - weight[p]) - p * (count[n] - count[p])`.

#### Why it is correct

**The pieces.** A child in a house h between p and q is nearer to p if h − p ≤ q − h, that is h ≤ (p + q) / 2. No other school can be nearer, since p and q are the closest ones on both sides. So `between` is exact, and the best total is found by trying all houses for each school.

**The previous school never moves left.** I need the quadrangle inequality again, now for four places a ≤ b ≤ c ≤ d:

between(a, c) + between(b, d) ≤ between(a, d) + between(b, c).

I check it for a single child in a house h.

- *h between b and c.* Let x = h − b and X = h − a, so x ≤ X. Let y = c − h and Y = d − h, so y ≤ Y. I have to show min(X, y) + min(x, Y) ≤ min(X, Y) + min(x, y). Say x ≤ y; the other case is the mirror image. Then min(x, y) = min(x, Y) = x, and what remains is min(X, y) ≤ min(X, Y). That is true, because y ≤ Y.
- *h between a and b.* The child is counted only for (a, c) and (a, d). The school d is further away than c, so the distance for (a, d) is at least as large.
- *h between c and d.* The same from the other side.

Multiplied by the number of children and added up, this gives the inequality. As in Approach 3, it follows that the leftmost best p doesn't move to the left when q grows. So `solve` loses nothing.

**The end.** The last school can be in any house from k on. All children behind it walk to it.

**The 30-second version to say to the interviewer:**

> "Between two neighbouring schools, the houses split in the middle. So the cost depends only on the two schools, and I get it from prefix sums in constant time. My table says: the j-th school is in house q, what is the best total up to q. The best previous school never moves left when q moves right, because a previous school further back loses more when the gap grows. So divide and conquer gives n log n per layer. The children in front of the first school are in the first layer, and the ones behind the last school are added at the end."

#### Dry run

Example 1. `count` is `2 9 10 14 20 24` and `weight` is `2 16 19 35 65 89` for the houses 1 to 6. The costs between two schools:

| p | q = 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|
| 1 | 0 | 7 | 8 | 13 | 23 |
| 2 | | 0 | 1 | 5 | 15 |
| 3 | | | 0 | 4 | 10 |
| 4 | | | | 0 | 6 |
| 5 | | | | | 0 |

The first layer, with the only school in q, is `0 2 11 21 35 55`. The second layer:

| Houses for q | mid | Previous schools tried | Best total | Best p |
|---|---|---|---|---|
| 2..6 | 4 | 1..3 | 3 | 2 |
| 2..3 | 2 | 1 | 0 | 1 |
| 3 | 3 | 1..2 | 2 | 2 |
| 5..6 | 5 | 2..4 | 7 | 2 |
| 6 | 6 | 2..5 | 17 | 2 |

The end:

| Last school p | Total up to p | Children behind it | Sum |
|---|---|---|---|
| 2 | 0 | 43 | 43 |
| 3 | 2 | 28 | 30 |
| 4 | 3 | 14 | 17 |
| 5 | 7 | 4 | **11** |
| 6 | 17 | 0 | 17 |

The table entry for house 6 is 17, not 11, because it means that a school is *in* house 6. So the answer isn't the last entry of the layer.

#### Java code

```java title="Approach 4: from school to school (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] count, weight, before, now;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        count = new long[n + 1];                            // children in the houses 1..i
        weight = new long[n + 1];                           // sum of i * children[i] for the houses 1..i
        for (int i = 1; i <= n; i++) {
            long c = read(in);
            count[i] = count[i - 1] + c;
            weight[i] = weight[i - 1] + c * i;
        }

        before = new long[n + 1];                           // before[q]: the last school so far is in house q
        now = new long[n + 1];
        for (int q = 1; q <= n; q++) before[q] = q * count[q] - weight[q];      // all houses before q go to q
        for (int schools = 2; schools <= k; schools++) {
            solve(schools, n, schools - 1, n - 1);
            long[] old = before;
            before = now;
            now = old;
        }

        long best = Long.MAX_VALUE;
        for (int p = k; p <= n; p++) {                      // all houses behind the last school go to it
            best = Math.min(best, before[p] + (weight[n] - weight[p]) - p * (count[n] - count[p]));
        }
        System.out.println(best);
    }

    /** Total distance of the houses strictly between two neighbouring schools p < q. */
    static long between(int p, int q) {
        int half = (p + q) / 2;                             // the houses up to half go to p, the others to q
        long left = (weight[half] - weight[p]) - p * (count[half] - count[p]);
        long right = q * (count[q] - count[half]) - (weight[q] - weight[half]);
        return left + right;
    }

    /** Fill now[lo..hi]. The best previous schools for these houses lie in from..to. */
    static void solve(int lo, int hi, int from, int to) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, previous = from;
        long best = Long.MAX_VALUE;
        for (int p = from; p <= Math.min(to, mid - 1); p++) {
            long total = before[p] + between(p, mid);
            if (total < best) {
                best = total;
                previous = p;
            }
        }
        now[mid] = best;
        solve(lo, mid - 1, from, previous);
        solve(mid + 1, hi, previous, to);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(k · n log n).** Each layer tries less than 2n previous schools on each of at most 12 levels. For n = k = 3000 with random values I counted 33,229,146 calls of `between`, each with a few additions and two multiplications. On my laptop the whole program took between 0.2 and 0.27 seconds for this size (JDK 17, three runs, one machine, so only a rough guide).

#### Space complexity

**O(n)**: two prefix sums and two layers, about 0.1 MB. The recursion is 12 calls deep.

## 5. Comparison table

n = number of houses, k = number of schools. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all sets of houses | O(C(n, k) · n · k) | O(C(n, k) · n · k) | O(n) |
| 2. Groups, layer by layer | O(n² · k) | O(n² · k) | O(n²) |
| 3. Groups, divide and conquer | O(n² + k · n log n) | O(n² + k · n log n) | O(n²) |
| 4. From school to school | O(k · n log n) | O(k · n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all sets of houses | Follows the statement | Exponential | To check other programs |
| 2. Groups, layer by layer | No proof of ordered cuts needed | Up to 4.5 · 10^9 steps | If n is at most a few hundred |
| 3. Groups, divide and conquer | The standard way to cut into groups; works for other group costs too | Median, cost table with 36 MB | If a group has a cost that isn't about its neighbours |
| 4. From school to school | Cost in O(1), little memory, no median | The two ends of the street need extra care | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you think of groups and medians first, that's fine too: Approach 3 is a complete solution. Say that the median can be avoided, and why.

**Is it optimal?** No lower bound is known to me that forces k · n log n. The logarithm can be removed by searching between two neighbours in the table, and the factor k by paying a price per school. For n = 3000, neither is needed.

**When another one is better in practice:** if the houses had free positions on a line, both approaches still work. Approach 4 then has to find the middle between two schools by a search or a moving pointer.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "Two prefix sums: the number of children, and the children times the house number. With them, the total distance to any point is one multiplication and one subtraction."

> "For the houses on the left of a school q, the distance is q minus h. So it's q times the count, minus the weight. On the right the signs change."

> "In `between`, I give the middle house to the left school. If it's exactly in the middle, both have the same distance."

> "School q itself is part of the right half. Its distance is 0, so it doesn't matter."

> "The j-th school can't be before house j. So the houses start at `schools`, and the previous ones at `schools - 1`."

> "At the end I must not print `before[n]`. The last school can be anywhere from k on."

### Testing out loud

**A normal case, Example 1:** the second layer is 0, 2, 3, 7, 17 for the houses 2 to 6. With the children behind the last school, I get 43, 30, 17, 11, 17. It prints `11`. Correct.

**One house, `5` with k = 1:** the first layer is 0, and nobody lives behind house 1. It prints `0`. Correct.

**k = n = 4, `3 1 4 2`:** the last school can only be in house 4, with the total 0. It prints `0`. Correct.

**k = 1, Example 1 with one school:** no further layer. The sums are 65, 45, 39, 35, 39, 55. It prints `35`, for house 4. Correct.

**Many children at the end, `1 1 1 100` with k = 2:** a last school in house 2 gives 201, in house 3 it is 101, in house 4 it is 2. It prints `2`. Correct.

**The largest values, four times 10^9 with k = 1:** the sums are 6, 4, 4 and 6 times 10^9. It prints `4000000000`. Correct.

**Official tests:** the site stores two of the seven CSES tests for this problem, with n = 100 and n = 10. Approaches 2, 3 and 4 pass both. Approach 1 can't finish 100 houses. As these are small, I also compared all programs with separate ones: with all sets of houses on about 900 small random streets, and with another table program up to n = k = 3000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | One school first, the middle child |
| Table | 8 min | Groups or last school as the state, formula, n²k |
| Cost in O(1) | 6 min | Two prefix sums, middle between two schools |
| Ordered choices | 7 min | Observation, reason, divide and conquer |
| Code | 9 min | Prefix sums, `between`, `solve`, the end |
| Test | 5 min | Example 1, k = 1, k = n |
| Challenges and follow-ups | 5 min | Proof, printing the houses |
| Reserve | 1 min | |

**Where the time should go:** into the cost between two schools and the two ends of the street. Most mistakes happen there.

**If you get stuck:**

1. Solve k = 1 first. The rule for moving the school one step gives you the prefix sums.
2. If you find no state, draw two neighbouring schools and ask what a child between them has to know about the others: nothing.
3. If you can't speed up the table, print the best cuts for a small example. If you see the order but can't prove it, say so and use it.

## 9. Interviewer challenges

### About the idea

#### Why does the best previous school never move to the left?

**What they are testing:** the condition for divide and conquer.

**How to reason:** compare two previous schools while the next one moves away.

**What I say:** "Take two previous schools, one further back. Move the next school q to the right. For a child between them, the distance is the smaller one of left and right. The right distance grows for both. But if the previous school is near, the child goes there anyway and doesn't notice. If it's far away, the child depends more on q and loses more. So the one further back loses more, and it never comes back after it has fallen behind."

**Nuance:** this is the spoken version of the inequality with min(X, y). It needs that no number of children is negative.

#### In the group version, a child may be sent to a school that isn't the nearest. Isn't that wrong?

**What they are testing:** whether you can argue about a relaxed problem.

**How to reason:** compare the minimum over all cuts with the true answer, in both directions.

**What I say:** "A wrong assignment gives a total that's too large, never too small. So the minimum over all cuts is at least the true answer. And the best set of schools has a cut in which each child is with its nearest school. So the minimum also reaches the true answer."

**Nuance:** this works because I look for a minimum. For a maximum, the same trick would count totals that don't exist.

#### Why do you add the children behind the last school at the end, and not inside the table?

**What they are testing:** whether your state has a precise meaning.

**How to reason:** say in one sentence what `before[q]` contains.

**What I say:** "The entry counts exactly the children up to house q, with a school in q. What happens behind q depends on the next school, so I can't know it yet. Only for the last school it's fixed: everyone walks back. Without this step the program would print 17 for Example 1."

**Nuance:** another way is a virtual school far to the right of the street. Then `between` needs a special case, and nothing gets simpler.

### About the numbers

#### Can anything overflow?

**What they are testing:** care with large intermediate values.

**How to reason:** bound the largest single terms, not only the result.

**What I say:** "The count is at most 3 · 10^12. The weight and the products like q times count are at most 3000 times that, 9 · 10^15. `long` goes up to about 9.2 · 10^18. So there's a factor of a thousand to spare."

**Nuance:** in Java, `p * (count[...] - count[...])` is computed as `long`, because one side is `long`. With an `int` array for the counts it would be wrong before the addition.

## 10. Follow-up questions the interviewer might ask

**"Print the houses of the schools."**
Store the best previous school for each layer and house, 9 million `short` values or 18 MB. Start with the best last school and go back. O(k · n log n) time and O(k · n) space.

**"The houses have positions x_i on a line, not 1 to n."**
Use x_i instead of i in `weight`. The middle between two schools is then found by binary search. The inequality still holds, as it speaks only about distances. O(k · n log² n) time in this simple form, O(n) space.

**"What if n is 10^5?"**
The layers are too many then. The total cost for k schools saves less with every further school, which follows from the same inequality. So a price per school with a binary search over the price is possible, as in [[cses-subarray-squares|Subarray Squares]]. With one search per house, that takes O(n log n log V) time for prices up to V, and O(n) space.

**"Opening a school in house i costs b_i, and k is free."**
Then there is one table without layers: the best total with the last school in q, plus b_q. The simple version takes O(n²) time and O(n) space.

**"Minimize the longest way of a child instead of the sum."**
Guess the longest way D and place the schools greedily, each as far to the right as D allows. Binary search over D: O(n log n) time and O(1) extra space. It is the idea of [[nc-koko-eating-bananas|Koko Eating Bananas]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Opening one school after the other, each at the best place for the moment.** `8 4 8` with k = 2 gives 8 instead of 4 (verified).
- **Taking the houses with the most children.** `5 4 5` with k = 1 gives 14 instead of 10 (verified).
- **Putting the school into the middle house of a group instead of the house of the middle child.** `1 1 1 1 1 50` with k = 1 gives 156 instead of 15 (verified). Example 1 still gives 11.
- **Using divide and conquer without a reason.** The order of the best choices has to be shown for the cost at hand.

### Implementation mistakes

> [!MISTAKE] Printing the entry of the last house
> In Approach 4, `before[n]` means that a school is in house n. Printing it gives 17 for Example 1 instead of 11 (verified).

- **Forgetting the children behind the last school.** With the minimum over `before[p]` alone, Example 1 prints 0 (verified).
- **Sending all children between two schools to the left one.** With `half = q - 1`, Example 1 gives 15 (verified).
- **`int` for the number of children.** The product with the house number overflows. Four times 10^9 with k = 1 gives `-4589934592` in Approach 3 (verified).
- **Not swapping the layers.** If both names point to the same array, Example 1 still gives 11. With k = 3, the program prints 1 instead of 7 (verified). So test with at least three layers.

## 12. Pattern recognition

**The pattern:** place k centres on a line, with a table over the last centre. The cost between two centres comes from prefix sums, and the best previous centre moves in one direction, so divide and conquer is possible.

**Signals in the problem statement:**

- "Choose k places", and everyone goes to the nearest one.
- Everything lies on a line, and groups are neighbours.
- n and k are around 3000: n · k with a logarithm is allowed.
- The cost is a sum of distances, so a median and prefix sums appear.

**Related problems in this list:**

- [[cses-subarray-squares|Subarray Squares]]: the same recursion with squares of sums, explained from the start.
- [[cses-stick-lengths|Stick Lengths]]: one centre only, the plain median.
- [[cses-knuth-division|Knuth Division]]: the same inequality in a table over intervals.
- [[cses-array-division|Array Division]]: k groups with the smallest maximum.
- [[nc-split-array-largest-sum|Split Array Largest Sum]]: the same question as Array Division.

**Takeaway:** choose the state so that the cost becomes easy. "Where is the last school?" needs no median, "which houses form the last group?" does.

## 13. 60-second revision card

**Key insight:** between two neighbouring schools p < q, the houses split at (p + q) / 2. The cost is O(1) with the prefix sums of c_i and i · c_i.

**Invariant:** `before[q]` is the best total for the children in the houses 1 to q, with the last school so far in q. In `solve`, all best previous schools lie in from..to.

**Complexity:** O(k · n log n) time, O(n) space.

**Code skeleton:**

```java title="Houses and Schools from school to school"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] count, weight, before, now;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), k = read(in);
        count = new long[n + 1];
        weight = new long[n + 1];
        before = new long[n + 1];
        now = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            long c = read(in);
            count[i] = count[i - 1] + c;
            weight[i] = weight[i - 1] + c * i;
            before[i] = i * count[i] - weight[i];
        }
        for (int schools = 2; schools <= k; schools++) {
            solve(schools, n, schools - 1, n - 1);
            long[] old = before;
            before = now;
            now = old;
        }
        long best = Long.MAX_VALUE;
        for (int p = k; p <= n; p++) best = Math.min(best, before[p] + weight[n] - weight[p] - p * (count[n] - count[p]));
        System.out.println(best);
    }

    static long between(int p, int q) {
        int half = (p + q) / 2;
        return weight[half] - weight[p] - p * (count[half] - count[p])
                + q * (count[q] - count[half]) - (weight[q] - weight[half]);
    }

    static void solve(int lo, int hi, int from, int to) {
        if (lo > hi) return;
        int mid = (lo + hi) / 2, previous = from;
        now[mid] = Long.MAX_VALUE;
        for (int p = from; p <= to && p < mid; p++) {
            long total = before[p] + between(p, mid);
            if (total < now[mid]) {
                now[mid] = total;
                previous = p;
            }
        }
        solve(lo, mid - 1, from, previous);
        solve(mid + 1, hi, previous, to);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Add the children behind the last school at the end.
- The answer is a minimum over all last schools from k on.
- `long` for counts, weights and products.
- Swap the layers.
- Both halves keep the best previous school as a candidate.

**What to say in one breath:** "The state is the house of the last school. Two neighbouring schools share the houses between them, split in the middle, and prefix sums give this cost in one step. For each new school I look for the best previous one. It never moves left, because a school further back loses more when the gap grows. So I use divide and conquer over the houses, n log n per layer. At the end I add everyone behind the last school."
