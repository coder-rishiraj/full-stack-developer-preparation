---
problemId: cses-towers
title: Towers
source: cses
sourceUrl: https://cses.fi/problemset/task/1073
difficulty: easy
patterns: [sorting-searching, greedy, ordered-set, binary-search]
relatedLessons: [c1-treemap, a3-lower-upper-bounds, a10-local-vs-global, a11-lis, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

Cubes come to you one at a time, in a fixed order. Each cube must be placed at once. You may put it on top of a tower you already have, if it is smaller than the cube that is on top of that tower now. Or you may begin a new tower with it. Once placed, a cube never moves.

Print the smallest number of towers you can end up with. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `5`, then `3 8 2 1 5`
- Output: `2`
- Why: 3 begins a tower. 8 does not fit on it and begins another one. 2 and then 1 go on the 3, and 5 goes on the 8. One tower is not enough, because 8 can never lie on 3.

**Example 2** (an extra example)

- Input: `3`, then `2 2 1`
- Output: `2`
- Why: the second 2 is not smaller than the first one, so it needs its own tower. The 1 fits on either.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5, the number of cubes.
- 1 ≤ k_i ≤ 10^9, the sizes.
- The cubes must be processed in the given order.
- An upper cube must be smaller than the lower cube.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Write the numbers 3, 8, 2, 5 on slips of paper and build the towers. Find a way that needs two towers, and one that needs three.
2. Compare the two. At which cube did they part?
3. Set a timer for 20 minutes and write a program, even a slow one.
4. Test it with equal sizes, such as Example 2.

> [!HINT] Hint 1: a small nudge
> When several towers can take a cube, you have a choice. After placing it, the old top is covered and lost. Which of the possible tops do you want to lose?

> [!HINT] Hint 2: the kind of tool you need
> Only the top cubes matter. For each new cube you need the smallest top that is larger than it. Think of a collection that keeps its elements in order and finds the next larger one quickly. Two towers can have tops of the same size.

> [!HINT] Hint 3: almost the whole plan
> Always use the tower with the smallest top that is strictly larger than the cube. If there is none, begin a new tower. Store the tops in a `TreeMap` from size to count and ask for `higherKey(cube)`. Or write the tops in an array, with new towers at the end, and look closely at the order of the numbers in it.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2` for both examples and `4` for `4 4 4 4`
- [ ] I can explain why my choice of tower is never worse than another choice
- [ ] I can say what my program costs when the cubes come in increasing order
- [ ] I can explain why no program could need fewer towers on Example 1

## 3. Interview script: understand the problem (≈3 min)

**Me:** The cubes arrive in order, and I place each one before I see the next?

**Interviewer:** You know the whole list from the start. But you must place them in this order.

**Me:** All right. Can I put a cube at the bottom of a tower, or in the middle?

**Interviewer:** No, only on top.

**Me:** Then a tower is described by its top cube alone. What lies below never matters again. Can two cubes of the same size lie on each other?

**Interviewer:** Read the rule once more.

**Me:** "The upper cube must be smaller." So equal is not allowed. Four cubes of size 4 give four towers. Now the first example: 3, 8, 2, 1, 5. The 3 begins a tower. The 8 can't go on it, so it begins a second one. Now the 2 could go on the 3 or on the 8. Here I have a choice.

**Interviewer:** Does it matter?

**Me:** Let me see. If the 2 goes on the 8, the tops are 3 and 2. Then the 5 fits nowhere, and I need a third tower. If the 2 goes on the 3, the tops are 2 and 8, the 1 goes on the 2, and the 5 fits on the 8. Two towers. So yes, the choice matters. The 8 is worth more as a top than the 3, because more cubes fit on it.

**Interviewer:** That sounds like a rule. Are you sure it always works?

**Me:** Not yet. I'd like to compare it with a program that tries everything, and then prove it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There can be up to n towers. Looking at all of them for each cube is up to about 2 · 10^10 steps. O(n log n) is a few million. |
| 1 ≤ k_i ≤ 10^9 | Sizes fit in an `int`. They are too large to be array indices. |
| The upper cube must be smaller | The comparison is strict. Equal cubes need different towers. |
| Fixed order | No sorting of the cubes. |
| Time limit 1 s, memory limit 512 MB | One line with up to 200,000 numbers: read it with a buffered reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Cubes go only on top | The state is the collection of top cubes, nothing else. |
| The whole list is known in advance | Trying all possibilities is allowed. It turns out that looking ahead is not needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the number of towers is printed | I don't store which cube lies in which tower. |

### Edge cases I will keep in mind

- One cube.
- All cubes equal: n towers.
- Increasing sizes: n towers, the largest possible collection of tops.
- Decreasing sizes: one tower.
- Two towers with equal tops, and a cube that covers only one of them: `2 2 1`.
- Sizes of 10^9.

## 4. Think out loud: from first idea to best solution

> "First I try every placement, to have something that is correct for sure. That's exponential. Then I look for a rule for the choice: use the smallest top that is large enough. If I can prove the rule, each cube has one place to go. Finding this place by a scan is quadratic in the worst case. An ordered map finds it in log n. And if I look at the array of tops from the scan version, it is always sorted, so binary search is enough."

### Approach 1: Try every placement (exponential, too slow)

#### What I say out loud

> "For each cube I try all possibilities: a new tower, or any tower whose top is larger. I go on with the next cube, take the best result, and undo the placement. It's correct because it looks at everything. It also explodes, so I use it only to check my ideas on small inputs."

#### Intuition

After some cubes are placed, only the tops matter for the future. So the state is a list of tops. Each cube turns one state into several possible next states. A recursive method can walk through all of them. This is called [[a9-constraint-backtracking|backtracking]]: make a choice, go on, take the choice back.

Here is the complete search for the cubes 3, 8, 2, 5. Each box shows the tops after a placement. The empty start state is left out.

```mermaid title="All ways to place 3, 8, 2, 5. Each box: the tops of the towers"
flowchart TD
    A["3"] --> B["3, 8"]
    B -->|"2 alone"| C["3, 8, 2"]
    B -->|"2 on 3"| D["2, 8"]
    B -->|"2 on 8"| E["3, 2"]
    C --> C1["3, 8, 2, 5: four towers"]
    C --> C2["3, 5, 2: three towers"]
    D --> D1["2, 8, 5: three towers"]
    D --> D2["2, 5: two towers"]
    E --> E1["3, 2, 5: three towers"]
```

Look at the row in the middle. Only the branch that puts the 2 on the **smaller** top, the 3, leads to two towers. The branch on the right used up the 8, and then the 5 had no place.

#### Algorithm

`tryAll(i, tops)` returns the fewest towers in the end, if cubes 0 to i − 1 are already placed.

1. If all cubes are placed, return the number of towers.
2. Begin a new tower with cube i and call the method for i + 1.
3. For each tower whose top is larger than cube i: put the cube on it, call the method for i + 1, and then put the old top back.
4. Return the smallest result.

#### Why it is correct

- **Only valid answers:** a cube is placed only on a strictly larger top, or in a new tower.
- **Cannot miss one:** for every cube, all allowed places are tried, so each valid way of building appears somewhere in the search.
- The old top is restored after each try, so one try does not disturb the next.

#### Dry run

Cubes `3 8 2 5`. Each row is a finished placement, in the order the code reaches it.

| 3 | 8 | 2 | 5 | Tops at the end | Towers | Best so far |
|---|---|---|---|---|---|---|
| new | new | new | new | 3, 8, 2, 5 | 4 | 4 |
| new | new | new | on the 8 | 3, 5, 2 | 3 | 3 |
| new | new | on the 3 | new | 2, 8, 5 | 3 | 3 |
| new | new | on the 3 | on the 8 | 2, 5 | 2 | 2 |
| new | new | on the 8 | new | 3, 2, 5 | 3 | 2 |

Between row 2 and row 3, the code goes back to the tops 3, 8. This is the undo step. The result is 2.

#### Java code

```java title="Approach 1: try every placement (only for small n)"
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
        int n = nextInt();
        int[] cube = new int[n];
        for (int i = 0; i < n; i++) cube[i] = nextInt();
        System.out.println(tryAll(cube, 0, new int[n], 0));
    }

    /** The fewest towers in the end, if cubes 0..i-1 are placed and tops[0..towers-1] are on top. */
    static int tryAll(int[] cube, int i, int[] tops, int towers) {
        if (i == cube.length) return towers;             // every cube is placed
        tops[towers] = cube[i];                          // choice 1: begin a new tower
        int best = tryAll(cube, i + 1, tops, towers + 1);
        for (int t = 0; t < towers; t++) {               // choice 2: each tower that can take the cube
            if (tops[t] > cube[i]) {
                int covered = tops[t];
                tops[t] = cube[i];
                best = Math.min(best, tryAll(cube, i + 1, tops, towers));
                tops[t] = covered;                       // undo, then try the next tower
            }
        }
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**Exponential.** The worst case is a decreasing sequence, because then every cube fits on every tower. I counted 142,418 calls for 10 decreasing cubes and 5,034,585 calls for 12. (The number of ways to split n things into groups is called the Bell number. It grows faster than any fixed power like 2^n or 10^n.) With increasing cubes nothing fits anywhere, and there are only n + 1 calls.

#### Space complexity

**O(n)**: the array of tops, and a recursion that is n + 1 calls deep.

#### The bridge to the next approach

> "The search tries all towers, because it doesn't know which one is best. But in the picture the good branch had something special: it covered the smallest top that was possible. That makes sense. Covering a top destroys it. A large top is useful for many later cubes, a small one for fewer. So I want to destroy the smallest one that can do the job. If this rule is always right, there's no need to try anything."

### Approach 2: Best tower by scanning all tops (too slow in the worst case)

#### What I say out loud

> "For each cube, I look at all tops and choose the smallest one that is strictly larger than the cube. If there is none, I open a new tower. There is no searching and no undoing. I need to prove that this choice is never worse than another one. The cost is the number of towers for each cube, so up to n squared over 2."

#### Intuition

A method that makes the choice that looks best now, and never takes it back, is called **greedy**. Greedy methods are short, but they need a proof, because the best choice now can be a bad one later. The lesson [[a10-local-vs-global|Local vs Global Optimum]] has examples of both.

Here, "best now" means: waste as little as possible. In Example 1, the towers grow like this:

```text
3 arrives     8 arrives     2 arrives     1 arrives     5 arrives

                                          1             1
                            2             2             2   5
3             3   8         3   8         3   8         3   8

tops: 3       3, 8          2, 8          1, 8          1, 5
```

When the 2 arrives, both 3 and 8 could take it. The rule covers the 3 and saves the 8. Two cubes later, the 5 needs the 8.

#### Algorithm

1. `tops` = an empty list.
2. For each cube:
   - scan all tops and find the smallest one that is larger than the cube;
   - if there is one, replace it by the cube;
   - otherwise append the cube as the top of a new tower.
3. Print the number of towers.

#### Why it is correct

The tricky part is the choice. The argument is an **exchange argument**: take any other plan, change it into ours, and show that nothing gets worse.

Let the cube be c, and let b be the smallest top that is larger than c. Suppose some plan does not put c on b.

**Case 1: the plan puts c on another top a.** Then a is also larger than c, and since b is the smallest such top, a ≥ b. Compare the tops afterwards. All other towers are the same.

```text
the other plan:   c on a      tops   b, c        (a is covered)
our rule:         c on b      tops   a, c        (b is covered)
```

The only difference is that we have a where the other plan has b, and a ≥ b. Every cube that fits on b also fits on a. So we can copy the rest of the other plan: whenever it uses the tower with b, we use the tower with a. After that, both have the same tops again. We need no more towers than the other plan.

**Case 2: the plan begins a new tower for c, although b was free.** Then it has the tops b and c, and we have only c, with one tower less. We copy its later moves. If it ever puts a cube on b, we open a new tower for this cube. Now the tops are the same again, and so is the number of towers. If it never does, we stay one tower ahead.

So in both cases our choice is at least as good. Apply this to the first cube, then to the second, and so on: every plan can be turned into the greedy one without needing more towers. Therefore the greedy number is the minimum.

If no top is larger than c, every plan must begin a new tower, so there is nothing to compare.

#### Dry run

Example 1: `3 8 2 1 5`.

| Cube | Tops before | Larger tops | Decision | Tops after |
|---|---|---|---|---|
| 3 | none | none | new tower | 3 |
| 8 | 3 | none | new tower | 3, 8 |
| 2 | 3, 8 | 3 and 8 | the smaller one: cover 3 | 2, 8 |
| 1 | 2, 8 | 2 and 8 | cover 2 | 1, 8 |
| 5 | 1, 8 | 8 | cover 8 | 1, 5 |

Two towers. Prints `2`.

#### Java code

```java title="Approach 2: scan all tops for the best one (only for small n)"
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
        int n = nextInt();
        int[] tops = new int[n];                         // tops[t] = the cube on top of tower t
        int towers = 0;
        for (int i = 0; i < n; i++) {
            int cube = nextInt();
            int best = scanTops(tops, towers, cube);
            if (best == -1) tops[towers++] = cube;       // no tower can take it
            else tops[best] = cube;
        }
        System.out.println(towers);
    }

    /** The tower with the smallest top that is larger than cube, or -1. */
    static int scanTops(int[] tops, int towers, int cube) {
        int best = -1;
        for (int t = 0; t < towers; t++) {
            if (tops[t] > cube && (best == -1 || tops[t] < tops[best])) best = t;
        }
        return best;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · T)**, where T ≤ n is the number of towers at the end. Each cube looks at all towers that exist so far.

- **Worst case O(n²).** With increasing cubes every cube opens a tower. For n = 2 · 10^5 I counted 19,999,900,000 checks.
- **Random sizes** are much kinder: a random input with n = 2 · 10^5 ended with 881 towers and needed about 118 million checks.

The judge may send increasing cubes, so I count the worst case.

#### Space complexity

**O(n)** for the array of tops, because there can be n towers.

#### The bridge to the next approach

> "The rule is right, and each cube has exactly one place. What's slow is finding it: I look at every top to answer 'what is the smallest one above c?'. That is a question about order. A structure that keeps the tops sorted could answer it by going down one path. Tops also change: one goes away and one comes in. So I need sorted order, search, insertion and removal. That's a balanced search tree."

### Approach 3: TreeMap of tops as a multiset

#### What I say out loud

> "I keep the tops in a `TreeMap` from size to the number of towers with this top. `higherKey(cube)` returns the smallest key that is strictly larger, or `null`. If it is `null`, I count a new tower. Otherwise one tower loses that top. In both cases the cube becomes a top. It's O(log n) per cube."

#### Intuition

A `TreeMap` keeps its keys in sorted order inside a balanced search tree, so it can find the neighbours of any number in O(log n) steps, also of numbers that are not in the map. (The [[c1-treemap|TreeMap lesson]] explains how the tree works.) There are four methods for neighbours, and choosing the right one is half of this problem. Take a map with the keys 2, 5 and 9 and the number 5:

| Method | Meaning | Result for 5 |
|---|---|---|
| `lowerKey(5)` | largest key < 5 | 2 |
| `floorKey(5)` | largest key ≤ 5 | 5 |
| `ceilingKey(5)` | smallest key ≥ 5 | 5 |
| `higherKey(5)` | smallest key > 5 | 9 |

"Floor" and "ceiling" may return the number itself. "Lower" and "higher" never do. If there is no such key, the result is `null`.

A cube of size 5 cannot lie on a top of size 5. It needs a strictly larger one, so the right method is `higherKey`.

**Why counts?** Two towers can have equal tops, and a map stores each key once. The entry `5: 2` means: two towers have a 5 on top. A collection that allows equal elements is a **multiset**, and a `TreeMap` with counts is the common way to build one in Java. If a cube covers one of the two, the count goes down to 1 and the key stays. Only at 0 does the key disappear.

#### Algorithm

1. `towers = 0`, and an empty map.
2. For each cube:
   - `top = higherKey(cube)`;
   - if `top` is `null`: `towers++`;
   - otherwise lower the count of `top` by 1, and remove the key at 0;
   - add 1 to the count of `cube`.
3. Print `towers`.

#### Why it is correct

**Invariant:** the map holds the size of the top cube of every tower, with the right counts.

- A new tower adds one top. Covering a tower removes its old top and adds the new one. The code does exactly this.
- `higherKey` returns the smallest top that is strictly larger than the cube. So this is the choice of Approach 2, which was proved to be the best one.

#### Dry run

Example 2 first, because it shows the counts: `2 2 1`.

| Cube | higherKey | What happens | Map after | towers |
|---|---|---|---|---|
| 2 | `null` | new tower | 2:1 | 1 |
| 2 | `null` (2 is not above 2) | new tower | 2:2 | 2 |
| 1 | 2 | the count of 2 goes from 2 to 1, and 1 is added | 1:1, 2:1 | 2 |

Example 1: `3 8 2 1 5`.

| Cube | higherKey | What happens | Map after | towers |
|---|---|---|---|---|
| 3 | `null` | new tower | 3:1 | 1 |
| 8 | `null` | new tower | 3:1, 8:1 | 2 |
| 2 | 3 | 3 is covered and removed | 2:1, 8:1 | 2 |
| 1 | 2 | 2 is covered and removed | 1:1, 8:1 | 2 |
| 5 | 8 | 8 is covered and removed | 1:1, 5:1 | 2 |

Both print `2`.

#### Java code

```java title="Approach 3: TreeMap from top size to number of towers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeMap;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        TreeMap<Integer, Integer> tops = new TreeMap<>();     // size -> towers with this size on top
        int towers = 0;
        for (int i = 0; i < n; i++) {
            int cube = nextInt();
            Integer top = tops.higherKey(cube);               // the smallest top > cube, or null
            if (top == null) {
                towers++;                                     // nothing can carry it: a new tower
            } else {
                int left = tops.get(top) - 1;                 // one tower loses this top
                if (left == 0) tops.remove(top);
                else tops.put(top, left);
            }
            tops.merge(cube, 1, Integer::sum);                // the cube is a top now
        }
        System.out.println(towers);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

The variable `towers` is needed. `tops.size()` is the number of **different** tops, which can be smaller.

#### Time complexity

**O(n log T)** in the worst case, where T ≤ n is the number of towers. Each cube needs at most four walks down the tree: `higherKey`, `get`, `put` or `remove`, and `merge`. For n = 2 · 10^5 increasing cubes I counted about 11.9 million key comparisons, and 6.8 million for random ones. By the rough guide of 10^8 simple steps per second, that fits in one second.

#### Space complexity

**O(T)**: one entry per different top. An entry is an object of several dozen bytes, so at 200,000 towers it is some megabytes.

#### The bridge to the next approach

> "This is good enough for the limits. But look at the scan version again. Its array of tops was 3, then 3 8, then 2 8, then 1 8, then 1 5. It was sorted every time, and I never sorted it. Is that luck? If the array is always sorted, I can use binary search on it directly and don't need a tree at all."

### Approach 4: Sorted array of tops with binary search (recommended)

#### What I say out loud

> "I keep the tops in an array and put new towers at the end. This array is always sorted. A new tower only opens when the cube is at least as large as every top, so it belongs at the end. When I cover the first top that is larger than the cube, the one before it is at most the cube, and the one after it is larger still. So the order survives. Then binary search finds the first top larger than the cube, and I overwrite it."

#### Intuition

Take the tops 1, 4, 4, 9 and the cube 4. The first top that is strictly larger is the 9:

```text
index          0   1   2   3
tops           1   4   4   9          cube = 4
              <=4 <=4 <=4  >4
                           ^
                           cover this one

after          1   4   4   4          still sorted
```

Only one number changes, and it changes in the right place. Its left neighbours are at most 4, and everything to its right was larger than the 9 or equal to it. That is why no element has to move. In [[cses-concert-tickets|Concert Tickets]], a sold ticket leaves a gap in the sorted array. Here the new cube fills the place of the old top.

The search for "the first element larger than c" in a sorted array is called an **upper bound**. (See [[a3-lower-upper-bounds|lower and upper bounds]].) If all tops are at most c, the answer is the position behind the last one, and that is exactly where a new tower goes. So both cases become one line: `tops[t] = cube`.

#### Algorithm

1. `tops` = an array of n places, `towers = 0`.
2. For each cube:
   - `t` = the first index in `tops[0..towers-1]` with a value larger than the cube, or `towers` if there is none;
   - `tops[t] = cube`;
   - if `t == towers`, then `towers++`.
3. Print `towers`.

The binary search keeps a range from `lo` to `hi` in which the answer must lie. If `tops[mid] <= cube`, this tower and all before it are too small, so `lo = mid + 1`. Otherwise `mid` is possible, and maybe an earlier one is too, so `hi = mid`.

#### Why it is correct

**Invariant:** after each cube, `tops[0..towers-1]` holds the top of every tower, and the values never decrease from left to right.

- **New tower:** all tops are at most the cube, so the cube may stand at the end.
- **Covered tower t:** `tops[t-1] <= cube`, because t is the first index with a larger value. And `cube < tops[t] <= tops[t+1]`. So the new value fits between its neighbours.
- **It is the greedy choice:** in a sorted array, the first value larger than the cube is the smallest value larger than the cube. That is the rule proved in Approach 2.

**A second proof that fewer towers are impossible.** Look at two cubes where the earlier one is not larger than the later one, for example 3 before 8. They can never be in the same tower, because the later one would have to lie above the earlier one. So if the input contains a chain of T cubes, each at least as large as the one before, then at least T towers are needed.

Our array finds such a chain. When a cube goes to index t > 0, the top at index t − 1 is at most the cube, and it arrived earlier. That top had the same relation to index t − 2 when it was placed, and so on down to index 0. So from the last tower we can walk back through T cubes that never decrease. T towers are used, and T are necessary.

In Example 1 the chain is 1, 5 (or 3, 8). Two cubes, so two towers.

This also shows what the answer is: **the length of the longest non-decreasing subsequence** of the input. The program is the same as the fast algorithm for the [[a11-lis|longest increasing subsequence]], with an upper bound instead of a lower bound, because equal cubes may both be in the chain.

**The 20-second version to say to the interviewer:**

> "I always cover the smallest top that is larger than the cube, because larger tops are more useful later. If any plan does something else, I can swap the roles of the two towers and lose nothing. The tops stay sorted by themselves: a cube replaces the first larger top, or goes to the end. So one binary search per cube is enough: O(n log n) time and O(n) space."

#### Dry run

Example 1: `3 8 2 1 5`.

| Cube | Binary search on the tops | t | What happens | Tops after | towers |
|---|---|---|---|---|---|
| 3 | empty | 0 | t = towers: new tower | 3 | 1 |
| 8 | 3 is too small | 1 | t = towers: new tower | 3, 8 | 2 |
| 2 | 8 is possible, 3 is possible | 0 | covers 3 | 2, 8 | 2 |
| 1 | 8 is possible, 2 is possible | 0 | covers 2 | 1, 8 | 2 |
| 5 | 8 is possible, 1 is too small | 1 | covers 8 | 1, 5 | 2 |

Prints `2`. The tops are the same as in Approach 2, in every row.

#### Java code

```java title="Approach 4: sorted array of tops with binary search (recommended)"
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
        int n = nextInt();
        int[] tops = new int[n];                         // tops[0..towers-1], never decreasing
        int towers = 0;
        for (int i = 0; i < n; i++) {
            int cube = nextInt();
            int t = firstLarger(tops, towers, cube);
            tops[t] = cube;                              // covers tower t, or begins tower number t
            if (t == towers) towers++;
        }
        System.out.println(towers);
    }

    /** The first index in tops[0..size-1] with a value > cube, or size if there is none. */
    static int firstLarger(int[] tops, int size, int cube) {
        int lo = 0, hi = size;                           // the answer is between lo and hi
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (tops[mid] <= cube) lo = mid + 1;         // too small to carry the cube: go right
            else hi = mid;                               // possible: look for an earlier one
        }
        return lo;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log T)** in the worst case, with T ≤ n towers. Each cube needs one binary search over the towers, at most 18 steps, and one assignment. For n = 2 · 10^5 I counted 3,137,875 search steps with increasing cubes and 1,825,896 with random ones. That is far below the rough 10^8 steps per second, and the steps are cheap array accesses.

#### Space complexity

**O(n)**: one `int` array, 0.8 MB at the limit. It has n places because there may be n towers.

## 5. Comparison table

n is the number of cubes, T ≤ n the number of towers at the end.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every placement | Exponential | Exponential: 5,034,585 calls for 12 cubes | O(n), with recursion |
| 2. Scan all tops | O(n · T); T was 881 on a random input of 2 · 10^5 | O(n²), about 2 · 10^10 checks | O(n) |
| 3. TreeMap of tops | O(n log T) | O(n log T) | O(T), as objects |
| 4. Sorted array of tops | O(n log T) | O(n log T) | O(n), plain `int`s |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every placement | Needs no idea and no proof | Hopeless beyond about 12 cubes | To check the greedy rule on small inputs |
| 2. Scan all tops | The rule is easy to see in the code | Quadratic on increasing cubes | When there are few towers |
| 3. TreeMap of tops | Follows from the rule without another idea; easy to extend | Counts to maintain, more memory | When you don't see that the array is sorted, or when towers can disappear |
| 4. Sorted array of tops | Shortest, fastest, least memory | You must explain why it stays sorted | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is about ten lines, has no counts to maintain, and its invariant takes two sentences to explain.

**The `TreeMap` is a good answer too.** It needs only the greedy rule. If the sorted array does not come to mind, write Approach 3 and move on. It is O(n log n) as well.

**Is it optimal?** All cubes must be read, so Ω(n) is a lower bound. The problem is a version of the longest increasing subsequence, and I know no faster way than O(n log n) for that if sizes can only be compared. I would not try to go lower in an interview.

**Where to stop:** at Approach 4. The rest of the time belongs to the proof and to the tests with equal cubes.

## 7. Interview script: code it and test it

### What I say while coding

> "`tops` has n places, because in the worst case every cube gets its own tower."

> "I search for the first top that is strictly larger. So with `tops[mid] <= cube` I go right. The equal case belongs to 'too small'."

> "`hi` starts at `towers`, not at `towers - 1`, because 'no tower fits' is a possible answer."

> "Now one assignment covers both cases. If the index equals the number of towers, there is one more tower."

### Testing out loud

**Example 1 (normal case):** traced in section 4. Prints `2`.

**Two equal tops, `2 2 1`:**

| Cube | t | Tops after | towers |
|---|---|---|---|
| 2 | 0 | 2 | 1 |
| 2 | 1 (2 is not larger than 2) | 2, 2 | 2 |
| 1 | 0 | 1, 2 | 2 |

Prints `2`.

**One cube, `7`:** the array is empty, t = 0. Prints `1`.

**All equal, `4 4 4 4`:** t is 0, 1, 2, 3. The tops are 4, 4, 4, 4. Prints `4`.

**Increasing, `1 2 3 4`:** t is 0, 1, 2, 3 again. Prints `4`.

**Decreasing, `4 3 2 1`:** t is always 0, and the only top goes 4, 3, 2, 1. Prints `1`.

**Largest sizes, `1000000000 1000000000`:** equal, so two towers. Prints `2`. Sizes are only compared, never added, so nothing can overflow.

**Official tests:** all four approaches print the expected output on the 6 official CSES tests stored with this site. Those have at most 10 cubes, so even Approach 1 finishes. The largest sizes are covered by the page's own tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Strictly smaller, only on top, fixed order |
| Try by hand | 4 min | 3, 8, 2, 5: find that the choice matters |
| Rule and proof | 9 min | Smallest top that fits, exchange argument |
| Data structure | 5 min | TreeMap, then notice the sorted array |
| Code | 7 min | One loop and one binary search |
| Test | 6 min | Example 1, equal cubes, increasing, decreasing |
| Follow-ups | 11 min | Non-decreasing subsequence, printing the towers |

The proof deserves the most time. The code is short, and an interviewer who asks this problem wants to hear why the rule is right. If you can't find the proof, say the idea in one sentence ("a larger top can do everything a smaller one can"), test the rule against the exhaustive search on a few small inputs, and go on. If you can't find the rule, play with four numbers and look for the first point where two ways of building differ.

## 9. Interviewer challenges

### About the greedy rule

#### How do you know that saving the large top is always right? Maybe a later cube is tiny.

**What they are testing:** whether you can defend a greedy choice against "but what if".

**How to reason:** compare the two situations after the move, not the cubes that may come.

**What I say:** "If only tiny cubes come later, both choices are equally good, because tiny cubes fit on both tops. If a medium one comes, only the larger top can take it. After the move, the two plans differ in one tower: I have the top a, the other plan has b, and a is at least b. Whatever the other plan puts on b, I can put on a. So I never need more towers."

**Nuance:** the argument needs that a tower's future depends only on its top. If towers had a height limit, it would break: the tower with the better top might be full earlier.

#### Can you show me that 2 is the minimum without trusting your algorithm?

**What they are testing:** whether you know a lower bound, a reason why no method can do better.

**How to reason:** look for cubes that can't share a tower.

**What I say:** "In 3, 8, 2, 1, 5, the 3 comes before the 8 and is smaller. The 8 can't lie on the 3, and the 3 can't be put on the 8 because it was placed first. So they need two towers. In general, every subsequence that never decreases needs one tower per element. The longest one gives the lower bound, and my algorithm reaches it."

**Nuance:** this kind of pair, a smallest number of groups that equals a longest chain, appears in many places. Dilworth's theorem is the general statement.

### About the code

#### Why not use Arrays.binarySearch?

**What they are testing:** whether you know what the library method promises when there are equal elements.

**How to reason:** ask what it returns when the cube's size is already a top.

**What I say:** "It returns the index of some equal element, and with duplicates there's no promise which one. I need the first element that is strictly larger. For `2 2 1`, the second 2 would find the first 2 and overwrite it, and the program would print 1 instead of 2. So I write the upper bound myself."

**Nuance:** one could search for `cube + 1` and take the insertion point. But with duplicates of `cube + 1`, the returned index again need not be the first one.

#### Your array has the tops 1, 5 at the end. Are those the towers from left to right?

**What they are testing:** whether you can say what the array means.

**How to reason:** follow one index through the run.

**What I say:** "Yes, index t is always the same tower: I only ever overwrite a top or append. In the example, tower 0 got 3, 2, 1, and tower 1 got 8, 5. If I had to print the towers, I would keep a list per index and append each cube there."

**Nuance:** the array is not the longest non-decreasing subsequence itself, only its length is right. In this example 1, 5 happens to be one. For `3 8 2` the array ends as 2, 8, and that is not a subsequence, because the 2 came after the 8.

## 10. Follow-up questions the interviewer might ask

**"Equal cubes may lie on each other."**
Then a top is good if it is at least as large as the cube: `ceilingKey` in the map, or `<` instead of `<=` in the binary search. The answer becomes the length of the longest strictly increasing subsequence. Still O(n log n).

**"Print the towers."**
Keep a list for each index t and append each cube to the list of its tower. O(n log n) time, O(n) space.

**"Print a proof that no fewer towers are possible."**
Store for each cube the cube that was on tower t − 1 when it was placed. Walk back from the last tower, and you get a non-decreasing chain with one cube per tower. O(n) extra space.

**"You may choose the order of the cubes."**
Sort them in decreasing order. Then only equal cubes are in each other's way, and the answer is the largest number of cubes with the same size. O(n log n), or O(n) expected with a hash map of counts.

**"After each cube, print the current minimum."**
Print `towers` after each step. The greedy method never looks ahead, so its value is right for every prefix of the input.

**"A tower may hold at most h cubes."**
The exchange argument fails, because two towers with different heights are not comparable by their tops alone. I would say so, and go back to small cases before promising a method.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Putting the cube on the largest top.** It looks safe, because it always fits if anything fits. On Example 1 the 2 covers the 8, and the result is 3 towers instead of 2 (verified).
- **Looking only at the newest tower.** Opening a new tower whenever the cube does not fit on the last one gives 3 on Example 1 (verified).
- **Sorting the cubes first.** The order is part of the problem. Sorted in decreasing order, 1 2 3 4 would need one tower, but the right answer is 4.
- **Using the greedy rule without a reason.** The interviewer will ask why.

### Implementation mistakes

> [!MISTAKE] Allowing equal cubes on each other
> `ceilingKey` instead of `higherKey`, or `<` instead of `<=` in the binary search, treats a top of the same size as large enough. Example 1 has no equal cubes and still prints the right `2`. Example 2 prints `1` instead of `2`, and `4 4 4 4` prints `1` instead of `4` (verified, for both versions).

- **Removing the key although two towers have this top.** When a cube covers one 5 of two, the second 5 disappears from the map as well. Example 2 still passes, but `5 5 3 4` prints `3` instead of `2` (verified).
- **Forgetting to remove the covered top.** The map then offers a top that is no longer there. `3 1 2` prints `1` instead of `2` (verified). Both examples still pass.
- **Printing `tops.size()`.** The map has one key for all towers with equal tops: `4 4 4 4` prints `1` (verified).
- **`Arrays.binarySearch` on an array with equal values.** Example 2 prints `1` (verified).
- **Starting with `hi = towers - 1`.** Then "no tower fits" cannot be expressed, and no second tower is ever opened: every input prints `1` (tried on Example 1 and `4 4 4 4`).

## 12. Pattern recognition

**The pattern:** things arrive in order, and each one must join a group whose last element allows it. Keep only the last elements, and always use the one that fits most tightly. This is called **best fit**. The search for it is an upper bound in sorted data.

**Signals in the problem statement:**

- "In the given order", "on top of an existing one, or begin a new one".
- "Minimum number of groups", where only the last element of a group matters.
- A strict or non-strict comparison between neighbours in a group. It decides between `higherKey` and `ceilingKey`.

**Related problems in this list:**

- [[cses-increasing-subsequence|Increasing Subsequence]]: the same array with a lower bound, because equal values do not count there.
- [[cses-concert-tickets|Concert Tickets]]: the mirrored question, the largest element that is at most a value.
- [[cses-traffic-lights|Traffic Lights]]: neighbours in a sorted set, and a multiset with counts.
- [[cses-room-allocation|Room Allocation]]: also opens as few groups as possible, over time instead of size.

**Takeaway:** when several places can take an element, use the one you will miss least. Then check whether the ends of your groups are already sorted.

## 13. 60-second revision card

**Key insight:** only the tops matter. Cover the smallest top that is strictly larger than the cube, because larger tops stay useful for more cubes.

**Invariant:** `tops[0..towers-1]` holds all tops and never decreases from left to right.

**Complexity:** O(n log n) time, O(n) space. The same time with a `TreeMap` of counts and `higherKey`.

**Code skeleton:**

```java title="Towers, sorted array of tops"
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
        int n = nextInt(), towers = 0;
        int[] tops = new int[n];
        for (int i = 0; i < n; i++) {
            int cube = nextInt(), lo = 0, hi = towers;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (tops[mid] <= cube) lo = mid + 1;
                else hi = mid;
            }
            tops[lo] = cube;
            if (lo == towers) towers++;
        }
        System.out.println(towers);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- Strictly larger: `<=` moves right in the search, `higherKey` in the map.
- Equal tops: use counts in a map, and never `Arrays.binarySearch`.
- `hi` starts at `towers`, so that a new tower is possible.

**What to say in one breath:** "Only the top cubes matter. I put each cube on the smallest top that is strictly larger, and open a new tower if there is none. Swapping two towers shows that no other choice can be better. The tops stay sorted in the array, so I find the place with a binary search. That's O(n log n), and the answer equals the longest non-decreasing subsequence."
