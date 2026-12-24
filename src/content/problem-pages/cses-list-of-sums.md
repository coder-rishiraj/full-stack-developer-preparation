---
problemId: cses-list-of-sums
title: List of Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/2414
difficulty: hard
patterns: [additional, construction, sorting, multiset, guess-and-check]
relatedLessons: [a2-sorting-based, a2-frequency-counting, c1-treemap, a14-deriving-optimization, a14-brute-force-first]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

Somebody had a list A of n positive whole numbers. For every pair of its elements, they wrote down the sum. That gives n(n − 1)/2 sums, and this is the list B. You get n and the list B in any order. Find a list A that belongs to it. If several lists fit, print any of them, in any order.

**Example 1** (the CSES example)

```text
Input                    Output
4                        2 2 2 4
4 4 4 6 6 6
```

The pairs of 2, 2, 2, 4 have the sums 4, 4, 4, 6, 6, 6. CSES prints another list, `1 3 3 3`. Its sums are the same, so both are accepted.

**Example 2** (an extra example)

```text
Input                                 Output
5                                     3 7 8 9 10
10 11 12 13 15 16 17 17 18 19
```

The ten sums are 3+7, 3+8, 3+9, 3+10, 7+8, 7+9, 7+10, 8+9, 8+10 and 9+10. The sum 17 is there twice, as 7+10 and as 8+9.

**What the problem statement guarantees**

- 3 ≤ n ≤ 100.
- There is a list A for the given sums, and all its values are between 1 and k, with k ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input tells you all sums, but not which pair a sum belongs to. Your task is to find a point where you can start.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Solve n = 3 with the sums 6, 7, 9 on paper.
3. Do Example 2 by hand. Suppose somebody tells you the smallest value of A. How do you get the others?
4. Ask what you know for sure about the two smallest sums.
5. Test with equal values and with sums that appear several times.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Call the values of A in sorted order a1 ≤ a2 ≤ a3 and so on. Which pair gives the smallest sum? Which pair gives the second smallest? What about the third smallest: is it always the same pair?

> [!HINT] Hint 2: the kind of tool you need
> With a1 + a2, a1 + a3 and a2 + a3, you could compute a1. The first two are the smallest sums. The third one isn't known, but there are few candidates. So guess it, and check the guess by building the whole list. For that you need a sorted collection that counts equal sums and gives you the smallest one.

> [!HINT] Hint 3: almost the whole plan
> Sort the sums. For each of the sums at the places 3 to n, suppose that it is a2 + a3. Then a1 is (first + second − this sum) / 2. Skip it if this is not a positive whole number. With a1 known, repeat: the smallest sum that is left must be a1 plus the next value. Compute this value, and remove its sums with all known values. If one of them is missing, the guess was wrong. If everything can be removed, print the list.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `2 2 2 4` or `1 3 3 3`
- [ ] Example 2 works, where the third smallest sum is not a2 + a3
- [ ] Equal sums are counted, not stored once
- [ ] All printed values are positive
- [ ] I can say which guesses are possible for a2 + a3, and why there are no others

## 3. Interview script: understand the problem (≈4 min)

**Me:** The sums come in any order, and I don't know which pair belongs to which sum?

**Interviewer:** Right.

**Me:** And equal sums appear as often as they occur?

**Interviewer:** Yes. There are exactly n(n − 1)/2 numbers.

**Me:** Let me start with n = 3, with the sums 6, 7 and 9. I call the values a1 ≤ a2 ≤ a3.

```text
a1 + a2 = 6      the two smallest values
a1 + a3 = 7
a2 + a3 = 9      the two largest values

6 + 7 - 9 = 2 * a1    so a1 = 2, a2 = 4, a3 = 5
```

**Me:** For three values, sorting tells me every pair. For four values, that's not true any more. The smallest sum is a1 + a2, the second one is a1 + a3. But the third one can be a2 + a3 or a1 + a4.

**Interviewer:** Can you say more about where a2 + a3 can be?

**Me:** Only sums with a1 can come before it, because every other pair is at least as large as a2 and a3. I'll use that. Is it guaranteed that a list exists?

**Interviewer:** Yes. But it may not be the only one.

**Me:** Then I may stop at the first list that fits. I only have to check it completely.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 100 | There are at most 4,950 sums. Checking one guess is cheap, and I can afford some hundred guesses. |
| Values up to 10^9 | I can't try all values for a1. The sums go up to 2 · 10^9, which still fits into an `int`. |
| n ≥ 3 | There are always the sums a1 + a2, a1 + a3 and a2 + a3. For n = 2, one sum would not tell the two values. |
| A solution exists | I don't need an answer for "impossible". |
| Values are positive | A guess with a value below 1 must not be printed. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The sums come in any order | I sort them first. |
| Equal sums are repeated | I need a collection with counts, not a set. |
| Any matching list is accepted | I stop at the first one. Tests must check the sums, not compare the list. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The sums may be given on one or several lines | I read tokens, not lines. |
| The output may be sorted | The statement allows any order, and my method finds the values in sorted order. |

### Edge cases I will keep in mind

- n = 3, the smallest case.
- All values equal.
- Two different answers, as in Example 1.
- a2 + a3 is as late as possible: at place n in the sorted sums, as in Example 2.
- A second list that fits but contains a negative number: the sums `2 2 2 8 8 8`.
- The largest values: three times 10^9.
- One very large value next to small ones: `1 1 1000000000`.

## 4. Think out loud: from first idea to best solution

> "I could try all lists, but that explodes. Then I ask what I need to know to get everything else. If I know the smallest value, the smallest sum gives me the second one, and I can continue like this. So one number decides the whole list. I first try all values for it. Then I use the order of the sums, so that only a few guesses are left."

### Approach 1: Try all lists (too slow)

#### What I say out loud

> "I go through all sorted lists with n values. For each list, I compute the sums, sort them, and compare them with the input."

#### Intuition

No value can be as large as the largest sum, because the other part of a sum is at least 1. So there are finitely many lists. I choose the values from left to right and never go down, because the order of A doesn't matter.

#### Algorithm

1. Sort the given sums.
2. Choose a value for each place: at least the value before it, and less than the largest sum.
3. When the list is full, compute its sums, sort them, and compare. If they are equal, stop.

#### Why it is correct

The list that we look for has only values from 1 to the largest sum minus 1. In sorted order, it's one of the lists that the program visits. And it stops only at a list whose sums are exactly the given ones.

#### Dry run

Example 2. The largest sum is 19, so the values go from 1 to 18.

| List number | List | Sorted sums | Equal to the input? |
|---|---|---|---|
| 1 | 1 1 1 1 1 | ten times 2 | no |
| 2 | 1 1 1 1 2 | 2 2 2 2 2 2 3 3 3 3 | no |
| 3 | 1 1 1 1 3 | 2 2 2 2 2 2 4 4 4 4 | no |
| … | … | … | no |
| 13,432 | 3 7 8 9 10 | 10 11 12 13 15 16 17 17 18 19 | yes |

So 13,432 lists for five small values.

#### Java code

```java title="Approach 1: try all lists (only for small sums)"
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
        int[] sums = new int[n * (n - 1) / 2];
        for (int i = 0; i < sums.length; i++) {
            in.nextToken();
            sums[i] = (int) in.nval;
        }
        Arrays.sort(sums);
        int[] list = new int[n];
        choose(list, 0, 1, sums);
        StringBuilder out = new StringBuilder();
        for (int value : list) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Fills the places from k on with values that never fall, and stops at a list with the right sums. */
    static boolean choose(int[] list, int k, int from, int[] sums) {
        if (k == list.length) return Arrays.equals(sumsOf(list), sums);
        for (int value = from; value < sums[sums.length - 1]; value++) {
            list[k] = value;
            if (choose(list, k + 1, value, sums)) return true;
        }
        return false;
    }

    static int[] sumsOf(int[] list) {
        int n = list.length, size = 0;
        int[] result = new int[n * (n - 1) / 2];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < i; j++) result[size++] = list[i] + list[j];
        }
        Arrays.sort(result);
        return result;
    }
}
```

#### Time complexity

Let M be the largest sum. The program visits up to **C(M + n − 2, n)** lists. That's the number of ways to choose n values from M − 1 possible ones, with repetition. Each list costs O(n² log n) for its sums. For Example 2, C(22, 5) = 26,334 lists are possible. For n = 100, it's hopeless even with tiny values.

#### Space complexity

**O(n²)** for the sums of one list, and O(n) for the recursion.

#### The bridge to the next approach

> "The program tries 1 1 1 1 1, although the smallest sum is 10. It doesn't use the sums while it builds the list. Suppose the first value is 3. The smallest sum is 10, and it must be 3 plus the second value. So the second value is 7. I don't have to guess it. How far does this go?"

### Approach 2: Try every first value and build the rest (too slow for large values)

#### What I say out loud

> "I guess only the smallest value a1. Then the smallest sum gives a2. I remove this sum. The smallest sum that is left must be a1 + a3, and so on. Each new value explains its sums with all earlier values, and I remove them. If a sum is missing, the guess was wrong."

#### Intuition

Example 2 with the right guess a1 = 3:

```text
open sums                                smallest   new value   removed
10 11 12 13 15 16 17 17 18 19            10         10 - 3 = 7   3+7
11 12 13 15 16 17 17 18 19               11         11 - 3 = 8   3+8 7+8
12 13 16 17 17 18 19                     12         12 - 3 = 9   3+9 7+9 8+9
13 17 18 19                              13         13 - 3 = 10  3+10 7+10
                                                                 8+10 9+10
nothing left: the guess was right
```

Notice the third line. The sum 15 is already gone, because 7 + 8 explained it. Without removing it, I'd later take it for a sum with a1.

Why does the smallest open sum contain a1? Every open sum has at least one value that isn't known yet. The smallest such sum takes the smallest unknown value and the smallest value of all.

I need a sorted collection that counts equal elements. That is called a **multiset**. In Java, I use a `TreeMap` from sum to count ([[c1-treemap|TreeMap]]).

#### Algorithm

`rebuild(first)`:

1. Put all sums into the map with their counts. The list starts with `first`.
2. For each further place: the new value is the smallest open sum minus `first`.
3. For each earlier value: look up its sum with the new value. If it isn't there, return "wrong guess". Otherwise lower its count by one.
4. After n values, all sums are used up: return the list.

The program calls this with 1, 2, 3, … until it works. The smallest value is at most half of the smallest sum.

#### Why it is correct

**A right guess is confirmed.** Let the true list be a1 ≤ a2 ≤ … ≤ an, and suppose that `first` is a1 and the first k values are found. All sums between them have been removed. The open sums are the ones with at least one unknown value. Each of them is at least a1 + a(k+1), and this sum itself is open. So the next value is right, and all sums that I remove for it are there.

**A wrong guess never gives a wrong answer.** If `rebuild` returns a list, it has removed one given sum for each pair. There are n(n − 1)/2 pairs and as many sums. So the sums of this list are exactly the given ones, and it's a valid answer, even if it isn't the original list.

#### Dry run

Example 2.

| Guess a1 | Steps | Result |
|---|---|---|
| 1 | 10 → value 9; 11 → value 10; 12 → value 11, but 9 + 11 = 20 isn't there | wrong |
| 2 | 10 → 8; 11 → 9; 12 → 10; 13 → 11, but 8 + 11 = 19 is used up | wrong |
| 3 | 10 → 7; 11 → 8; 12 → 9; 13 → 10; all sums are removed | `3 7 8 9 10` |

For the guess 2, the number 19 is in the input. But it was removed before, as 9 + 10. This shows why the counts matter.

#### Java code

```java title="Approach 2: try every first value (only for small values)"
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
        int[] sums = new int[n * (n - 1) / 2];
        for (int i = 0; i < sums.length; i++) {
            in.nextToken();
            sums[i] = (int) in.nval;
        }
        Arrays.sort(sums);
        StringBuilder out = new StringBuilder();
        for (int value : countUp(n, sums)) out.append(value).append(' ');
        System.out.println(out);
    }

    /** Tries 1, 2, 3, ... as the smallest value of the list. */
    static int[] countUp(int n, int[] sums) {
        for (int first = 1; first <= sums[0] / 2; first++) {
            int[] list = rebuild(n, sums, first);
            if (list != null) return list;
        }
        throw new IllegalArgumentException("no list has these sums");
    }

    /** Builds the list that starts with first, or returns null if its sums are not the given ones. */
    static int[] rebuild(int n, int[] sums, int first) {
        TreeMap<Integer, Integer> left = new TreeMap<>();   // sum -> how often it is still unexplained
        for (int sum : sums) left.merge(sum, 1, Integer::sum);
        int[] list = new int[n];
        list[0] = first;
        for (int k = 1; k < n; k++) {
            list[k] = left.firstKey() - first;              // the smallest open sum contains the first value
            for (int i = 0; i < k; i++) {
                int sum = list[i] + list[k];
                Integer count = left.get(sum);
                if (count == null) return null;             // this sum is not there (any more)
                if (count == 1) left.remove(sum);
                else left.put(sum, count - 1);
            }
        }
        return list;
    }
}
```

#### Time complexity

**O(a1 · n² log n)** in the worst case. There are a1 guesses, and each one costs O(n² log n): it fills the map with n(n − 1)/2 sums and removes at most as many. Most wrong guesses fail early, but filling the map alone needs up to 4,950 steps. With a1 near 10^9, that's far too slow.

#### Space complexity

**O(n²)** for the map.

#### The bridge to the next approach

> "`rebuild` is cheap, only the number of guesses is bad. Most first values make no sense at all. For n = 3, I could compute a1 from three sums. I need a1 + a2, a1 + a3 and a2 + a3. The first two are the two smallest sums. So instead of a1, I guess where a2 + a3 is in the sorted sums."

### Approach 3: Guess which sum is a2 + a3 (recommended)

#### What I say out loud

> "In the sorted sums, the first is a1 + a2 and the second is a1 + a3. Before a2 + a3, there can only be sums with a1. There are n − 1 of those. So a2 + a3 is at one of the places 3 to n. For each candidate, I compute a1 and try to build the list."

#### Intuition

Add the first two sums and subtract the third one:

```text
(a1 + a2) + (a1 + a3) - (a2 + a3)  =  2 * a1
```

For Example 2:

```text
sorted sums    10    11    12    13    15    16  17  17  18  19
place           1     2     3     4     5
             a1+a2  a1+a3   |-candidates-|

place 3:   10 + 11 - 12 =  9    odd, so a1 is not a whole number
place 4:   10 + 11 - 13 =  8    a1 = 4: build the list, it fails
place 5:   10 + 11 - 15 =  6    a1 = 3: build the list, it works
```

Notice that the right candidate is at place 5 = n, the last possible one. The places 3 and 4 hold 3 + 9 and 3 + 10, two sums with a1.

```mermaid title="From the sorted sums to the list"
flowchart TD
    A["sort the sums"] --> B["next candidate c for a2 + a3, places 3 to n"]
    B --> C{"is first + second - c even and at least 2?"}
    C -->|"no"| B
    C -->|"yes"| D["a1 = half of it"]
    D --> E["smallest open sum minus a1 is the next value"]
    E --> F{"are its sums with all known values open?"}
    F -->|"no"| B
    F -->|"yes, values missing"| E
    F -->|"yes, all n values found"| G["print the list"]
```

#### Algorithm

1. Sort the sums.
2. For each place from 3 to n: skip it if the sum is equal to the candidate before it, since the same guess gives the same result.
3. Compute 2 · a1. Skip it if it is odd or less than 2.
4. Call `rebuild` from Approach 2. The first list that it returns is the answer.

#### Why it is correct

**The two smallest sums.** a1 + a2 is the smallest, since both parts are as small as possible. Every other pair is at least a1 + a3: if it contains a1, its partner is at least a3. If not, it consists of two values that are at least a2 and a3, and that's at least a1 + a3.

**The place of a2 + a3.** Take a pair without a1. Its smaller value is at least a2 and its larger one at least a3. So its sum is at least a2 + a3. Only pairs with a1 can have smaller sums, and there are n − 1 of them. Two of these are at the places 1 and 2. So a2 + a3 is equal to one of the sums at the places 3 to n.

**The rest.** For the right candidate, a1 is right, and Approach 2 has shown that `rebuild` then succeeds. For a wrong candidate, it fails or finds another valid list. The input guarantees that some list exists, so the loop finds one.

**The 30-second version for the interviewer:** "The whole list follows from a1: the smallest sum that isn't explained yet is always a1 plus the next value. To get a1, I need a2 + a3. Only the n − 1 sums with a1 can be smaller, so it's among the first n sums. I try each candidate and check all sums. A wrong candidate can't slip through, because every pair must use up one given sum."

#### Dry run

Example 2.

| Candidate (place) | 2 · a1 | Building the list | Result |
|---|---|---|---|
| 12 (3) | 9 | odd | skipped |
| 13 (4) | 8, a1 = 4 | 10 → 6, 11 → 7, 12 → 8, but 6 + 8 = 14 isn't there | wrong |
| 15 (5) | 6, a1 = 3 | 10 → 7, 11 → 8, 12 → 9, 13 → 10 | `3 7 8 9 10` |

And Example 1, with the sums 4, 4, 4, 6, 6, 6:

| Candidate (place) | 2 · a1 | Building the list | Open sums after each value |
|---|---|---|---|
| 4 (3) | 4, a1 = 2 | 4 → 2 | 4, 4, 6, 6, 6 |
| | | 4 → 2 | 6, 6, 6 |
| | | 6 → 4 | none: `2 2 2 4` |

The candidate 6 would give a1 = 1 and the list `1 3 3 3`. The program doesn't get there, because it stops at the first list.

#### Java code

```java title="Approach 3: guess which sum is a2 + a3"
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
        int[] sums = new int[n * (n - 1) / 2];
        for (int i = 0; i < sums.length; i++) {
            in.nextToken();
            sums[i] = (int) in.nval;
        }
        Arrays.sort(sums);
        StringBuilder out = new StringBuilder();
        for (int value : solve(n, sums)) out.append(value).append(' ');
        System.out.println(out);
    }

    static int[] solve(int n, int[] sums) {
        for (int i = 2; i < n; i++) {                       // sums[i] could be second + third
            if (i > 2 && sums[i] == sums[i - 1]) continue;  // the same guess again
            int twice = sums[0] - (sums[i] - sums[1]);        // two times the smallest value
            if (twice < 2 || twice % 2 != 0) continue;
            int[] list = rebuild(n, sums, twice / 2);
            if (list != null) return list;
        }
        throw new IllegalArgumentException("no list has these sums");
    }

    /** Builds the list that starts with first, or returns null if its sums are not the given ones. */
    static int[] rebuild(int n, int[] sums, int first) {
        TreeMap<Integer, Integer> left = new TreeMap<>();   // sum -> how often it is still unexplained
        for (int sum : sums) left.merge(sum, 1, Integer::sum);
        int[] list = new int[n];
        list[0] = first;
        for (int k = 1; k < n; k++) {
            list[k] = left.firstKey() - first;              // the smallest open sum contains the first value
            for (int i = 0; i < k; i++) {
                int sum = list[i] + list[k];
                Integer count = left.get(sum);
                if (count == null) return null;             // this sum is not there (any more)
                if (count == 1) left.remove(sum);
                else left.put(sum, count - 1);
            }
        }
        return list;
    }
}
```

I write `sums[0] - (sums[i] - sums[1])` and not `sums[0] + sums[1] - sums[i]`, because the first two sums together can be 4 · 10^9. That's too large for an `int`.

#### Time complexity

**O(n³ log n)** in the worst case: at most n − 2 candidates, and each one costs O(n² log n) for filling the map and removing sums.

For n = 100, that's at most 98 · 4,950 = 485,100 removals. The real number is much smaller, since wrong candidates fail early. I counted 4,950 to 4,958 removals for random lists. For the worst list that I built by hand (a small first value, and then 99 neighbours such as 100001, 100002, …), 49 candidates were built, with 5,336 removals in total.

#### Space complexity

**O(n²)** for the sorted sums and the map.

## 5. Comparison table

n = length of the list, M = largest sum, a1 = smallest value of the list. No approach uses random choices or hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All lists | exponential in n | O(C(M + n − 2, n) · n² log n) | O(n²) |
| 2. Every first value | about a1 fillings of the map | O(a1 · n² log n) | O(n²) |
| 3. Guess a2 + a3 | close to O(n² log n) when wrong guesses fail early | O(n³ log n) | O(n²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All lists | No idea needed | Hopeless beyond 5 small values | To test other programs |
| 2. Every first value | Contains the main step: a1 decides everything | Depends on the size of the values | If the values are at most some thousand |
| 3. Guess a2 + a3 | Fast for all limits, only a few lines more | You must argue about the order of the sums | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Present it in two parts: "a1 decides the whole list", and "a1 comes from three sums, of which I know two".

**Is it optimal?** In the worst case, a correct program must read all n(n − 1)/2 sums, so Ω(n²) is a lower bound. A single successful check costs O(n² log n). The factor n for the candidates is a safe upper bound that I never saw in practice. I don't know a proof for fewer candidates.

**When another one is better in practice:** for n = 100, there's nothing to gain. The logarithm of the map could be removed with one moving pointer per known value, since the sums a1 + new, a2 + new, … only grow. That's more code for a program that already does few steps.

**Where to stop:** after Approach 3. Spend the remaining time on the proof about the places 3 to n.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all sums and sort them. Then I separate two jobs. `solve` makes the guesses, `rebuild` checks one guess completely."

> "The loop goes over the indices 2 to n − 1. With counting from 1, these are the places 3 to n."

> "Two times a1 must be even and at least 2. If it's odd, no whole number fits."

> "`rebuild` works on its own copy of the counts, because a wrong guess destroys them."

> "Inside, the next value is the smallest open sum minus the first value. Then I remove the sums with all earlier values. If one isn't there, I return null."

### Testing out loud

**A normal case, Example 2:** the candidate 12 gives 9, which is odd. The candidate 13 gives a1 = 4 and fails at 6 + 8 = 14. The candidate 15 gives a1 = 3 and the list `3 7 8 9 10`. Correct.

**n = 3, sums `6 7 9`:** the only candidate is 9. So a1 = 2, then 4 and 5. It prints `2 4 5`. Correct.

**n = 3 with equal values, sums `4 5 5`:** a1 = (4 + 5 − 5) / 2 = 2. It prints `2 2 3`. Correct.

**All equal, `2 2 2`:** a1 = 1. It prints `1 1 1`. Ten sums of 8 with n = 5 give `4 4 4 4 4`. Correct.

**Two answers, Example 1:** it prints `2 2 2 4`. Correct.

**The other list has a negative number, `2 2 2 8 8 8`:** the candidate 2 gives a1 = 1 and the list `1 1 1 7`. The candidate 8 would give 2 · a1 = −4, that is, the list −2, 4, 4, 4. Its sums are right, but −2 isn't allowed. The program stops before it. Correct.

**Large values, three times `2000000000`:** a1 = 2 · 10^9 − 0 over 2, which is 10^9. It prints `1000000000` three times. Correct.

**Small and large together, `2 1000000001 1000000001`:** a1 = 1. It prints `1 1 1000000000`. Correct.

**Official tests:** Approaches 2 and 3 pass all 6 CSES tests stored with this site. All of these have a small first value. Approach 1 passes 5 and can't finish the list from 1 to 100. The tests for this page also contain all lists with n = 3 to 5 and values up to 6, and lists with 100 values near 10^9.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any order, repeated sums, any valid list |
| n = 3 by hand | 3 min | Add two sums, subtract the third |
| a1 decides everything | 8 min | Smallest open sum, why it contains a1 |
| Where is a2 + a3? | 6 min | Only sums with a1 can come before it |
| Code | 11 min | `rebuild`, then the loop over the candidates |
| Test | 5 min | Example 2, equal sums, large values |
| Challenges and follow-ups | 6 min | Wrong guesses, several solutions |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "the smallest open sum is a1 plus the next value". When that is clear, both parts of the solution follow.

**If you get stuck:**

1. Solve n = 3, then n = 4. Write the six sums of a1 to a4 and mark which order between them is certain.
2. Pretend that somebody tells you a1. Write `rebuild` first. It's most of the code.
3. If you don't find the argument with the places 3 to n, try all sums as candidates for a2 + a3. Stop when the computed a1 is below 1. This is slower but right.

## 9. Interviewer challenges

### About the guess

#### Why can't a2 + a3 be later than place n?

**What they are testing:** whether the range of your loop is proved or guessed.

**How to reason:** count the sums that can be smaller than a2 + a3.

**What I say:** "A pair without a1 has a smaller value of at least a2 and a larger value of at least a3. So it isn't below a2 + a3. Only the n − 1 pairs with a1 can be below. Even if all of them come first, a2 + a3 has place n."

**Nuance:** Example 2 reaches this limit. If the loop stops one place earlier, no candidate is left, and the program finds nothing.

#### What if a wrong guess also gives a complete list?

**What they are testing:** whether you check the result or only the guess.

**How to reason:** what does `rebuild` prove when it returns a list?

**What I say:** "Then it isn't wrong. Each pair of the new list has removed one given sum, and the numbers of pairs and sums are equal. So all sums match. The task accepts every such list."

**Nuance:** this really happens. For n = 4, the sums 4, 4, 4, 6, 6, 6 belong to two lists. A known theorem of Selfridge and Straus from 1958 says that the list is unique if n is not a power of two. I tried small values with n from 3 to 8, and two lists with the same sums appeared only for n = 4 and n = 8.

### About the implementation

#### Do you need the check that a1 is at least 1?

**What they are testing:** whether you understand the order of your own loop.

**How to reason:** a larger candidate gives a smaller a1. In which order do I go?

**What I say:** "In my loop the candidates grow, so a1 falls. The input guarantees a list with positive values. So a valid candidate comes before all candidates with a1 below 1. The check never decides anything here, but it costs nothing, and it makes the code independent of the order."

**Nuance:** if the loop goes from the largest candidate down, the check is necessary. Without it, `2 2 2 8 8 8` gives `-2 4 4 4`.

#### Why a TreeMap? Could you use a sorted array?

**What they are testing:** whether you know what operations you need.

**How to reason:** I need the smallest open sum, a lookup of a given sum, and a removal.

**What I say:** "The `TreeMap` does all three in O(log n). A sorted array of the different sums with an array of counts works too. A pointer to the smallest open sum only moves forward, and a binary search finds a given sum. That's faster in practice, but it's more index work. For at most 4,950 sums I take the map."

**Nuance:** a `PriorityQueue` isn't a good choice. It gives the smallest element quickly, but removing a given element with `remove(Object)` searches through the whole queue.

## 10. Follow-up questions the interviewer might ask

**"Print all lists that fit."**
Don't stop at the first list. Go through all candidates, keep each list that `rebuild` returns, and skip equal candidates. Different values of a1 give different lists, and the same a1 gives only one list. O(n³ log n) time, O(n²) space plus the output.

**"The input may be wrong. Detect it."**
The program already does that: if no candidate works, there is no list with these sums and positive values. Print "impossible" instead of throwing an exception. The running time stays the same.

**"The values may be negative or zero."**
Then remove the check for at least 1. The order argument doesn't use positive numbers anywhere. The same time and space.

**"You get the sums of all pairs, and also each value with itself."**
Now it's easier. The smallest sum is a1 + a1, so a1 is known at once, and no guess is needed. O(n² log n) time, O(n²) space.

**"You get differences instead of sums."**
This is known as the turnpike problem. The largest difference is last minus first. The next largest one belongs to a point near the left or the right end, so there are two choices each time, and backtracking is the usual method. It can need exponential time in bad cases, although it's often fast.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the third smallest sum as a2 + a3.** It can be a1 + a4. In Example 2, no list is found then, because 10 + 11 − 12 is odd (verified). Example 1 still works by luck.
- **Believing that the answer is unique.** Then a correct program looks wrong, because it prints another list than CSES.
- **Trying all a1 up to half of the smallest sum.** Right, but with a1 near 10^9 it never ends in time.
- **Accepting a guess after a few sums.** Only the complete check proves it.

### Implementation mistakes

> [!MISTAKE] Using a set instead of counts
> If a sum is removed completely when it's used once, equal sums are lost. In Example 2, the sum 17 is needed twice, and the program finds no list (verified). It fails in the same way on Example 1.

- **Letting the loop end one place too early.** With `i < n - 1`, Example 2 finds no list (verified). Example 1 still works.
- **Using the same map for all guesses.** A wrong guess has already removed sums. Build the map again, or copy it.
- **No check for positive values in another loop order.** See the challenge above: `-2 4 4 4` (verified).
- **Adding the two smallest sums in an `int`.** They can be 4 · 10^9 together. In Java, subtracting the third sum happens to repair the overflow, but dividing by 2 before that wouldn't be right. Subtract first.
- **Reading only one line of sums.** The input might be split over several lines. Read tokens.

## 12. Pattern recognition

**The pattern:** find the one unknown that decides everything else. Use the sorted order to limit its candidates to a few, and check each candidate completely.

**Signals in the problem statement:**

- You get all results of an operation, but not which elements belong to them.
- A solution is guaranteed, and any solution is accepted.
- n is small (100), but the values are large. So the values can't be tried, but positions in the input can.
- The smallest and the largest results can be assigned for sure.

**Related problems in this list:**

- [[cses-distinct-sums-grid|Distinct Sums Grid]]: also a construction in which sums decide, but there you build them.
- [[cses-money-sums|Money Sums]]: which sums can a list produce? The opposite direction.
- [[cses-sum-of-two-values|Sum of Two Values]]: sums of pairs with a lookup.
- [[cses-inverse-inversions|Inverse Inversions]]: rebuild a hidden object from a number that describes it.
- [[cses-replace-with-difference|Replace with Difference]]: another problem where one good decision fixes the rest.

**Takeaway:** ask "which single number would tell me everything?" Then ask how few candidates there are for it.

## 13. 60-second revision card

**Key insight:** a1 decides the list, since the smallest unexplained sum is always a1 plus the next value. a1 is half of (first sum + second sum − (a2 + a3)), and a2 + a3 is among the sums at the places 3 to n.

**Invariant:** in `rebuild`, the open sums are exactly the given sums without those of all known pairs.

**Complexity:** O(n³ log n) time in the worst case, usually close to O(n² log n). O(n²) space.

**Code skeleton:**

```java title="List of Sums: guess a2 + a3 and check"
import java.util.Arrays;
import java.util.Scanner;
import java.util.TreeMap;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        int[] sums = new int[n * (n - 1) / 2];
        for (int i = 0; i < sums.length; i++) sums[i] = in.nextInt();
        Arrays.sort(sums);
        int[] list = null;
        for (int i = 2; list == null; i++) {
            int twice = sums[0] - (sums[i] - sums[1]);
            if (twice >= 2 && twice % 2 == 0) list = rebuild(n, sums, twice / 2);
        }
        for (int value : list) System.out.print(value + " ");
        System.out.println();
    }

    static int[] rebuild(int n, int[] sums, int first) {
        TreeMap<Integer, Integer> left = new TreeMap<>();
        for (int sum : sums) left.merge(sum, 1, Integer::sum);
        int[] list = new int[n];
        list[0] = first;
        for (int k = 1; k < n; k++) {
            list[k] = left.firstKey() - first;
            for (int i = 0; i < k; i++) {
                int sum = list[i] + list[k];
                if (!left.containsKey(sum)) return null;
                if (left.merge(sum, -1, Integer::sum) == 0) left.remove(sum);
            }
        }
        return list;
    }
}
```

The skeleton has no end for its loop, because the statement guarantees a solution.

**Main traps:**

- Count equal sums, don't store them once.
- The candidates go up to place n.
- 2 · a1 must be even and at least 2.
- Start each check with fresh counts.

**What to say in one breath:** "If I know the smallest value, the smallest open sum gives me the next one, and I remove all sums that it explains. To get the smallest value, I need a2 + a3. Only sums with a1 can be smaller, so it's among the first n sums. I try each of them, compute a1, and rebuild the list with a sorted map of counts. If every sum is used up, the list is right."
