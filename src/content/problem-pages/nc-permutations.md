---
problemId: nc-permutations
title: Permutations
source: neetcode
sourceUrl: https://leetcode.com/problems/permutations/
difficulty: medium
patterns: [backtracking, recursion, arrays]
relatedLessons: [a9-permutations, a9-subsets, a1-recursion, a1-arraylist]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of different integers. Return every way to put all of them in a row. Each way is one list, and two lists are different if some place holds a different number. The order in which you return the lists does not matter.

**Example 1**

- Input: `nums = [1, 2, 3]`
- Output: `[[1, 2, 3], [1, 3, 2], [2, 1, 3], [2, 3, 1], [3, 1, 2], [3, 2, 1]]`
- Why: three numbers can come first. Each of them leaves two that can come second, and the last one is then fixed. 3 · 2 · 1 = 6.

**Example 2**

- Input: `nums = [0, 1]`
- Output: `[[0, 1], [1, 0]]`

**Example 3**

- Input: `nums = [1]`
- Output: `[[1]]`

**What the problem statement guarantees**

- There are between 1 and 6 numbers.
- Every number lies between −10 and 10.
- All numbers are different.
- The lists may be returned in any order.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The input is so small that speed is not the issue. The issue is to produce every row once and to be sure about it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write all rows for `[1, 2, 3]` by hand. Then notice the system you used.
3. Work out how many rows there are for 4, 5 and 6 numbers.
4. Write the code and compare its output with your list.
5. Change one number in the first returned list. Do the other lists stay as they were?

> [!HINT] Hint 1: a small nudge
> When you wrote the rows by hand, you probably put 1 in front and wrote everything that can follow. What did you have to know about the numbers already written, in order to choose the next one?

> [!HINT] Hint 2: the kind of tool you need
> Write a method that fills the next free place and then calls itself for the place after it. It needs the row built so far, and a mark for each number that says whether it is already in the row.

> [!HINT] Hint 3: almost the whole plan
> For each number without a mark: mark it, append it, call the method, remove it, take the mark away. When the row is full, store a copy of it. If your result contains empty lists, think about why the copy matters.

**Check yourself before revealing the walkthrough**

- [ ] For `[1, 2, 3]` I return 6 different lists
- [ ] I can say how many lists there are for 6 numbers, and how many numbers that is in total
- [ ] I know why the finished row must be copied
- [ ] I can explain why no row is missing and none comes twice

## 3. Interview script: understand the problem (≈2 min)

**Me:** I return all orders of the given numbers. Every list contains all of the numbers, not a selection?

**Interviewer:** All of them, each once.

**Me:** Are the numbers different from each other?

**Interviewer:** Yes. You can rely on that.

**Me:** Good, then two different orders of the positions always look different, and I never have to remove repeats. Do the lists have to come in a special order?

**Interviewer:** No, any order.

**Me:** How many numbers at most?

**Interviewer:** Six.

**Me:** Then there are at most 6 · 5 · 4 · 3 · 2 · 1 = 720 lists. That small limit tells me that you expect me to list everything. May I reorder the input array while I work?

**Interviewer:** What would you prefer?

**Me:** To leave it alone, since the caller may need it. If I want to reorder, I take a copy. Let me write the rows for `[1, 2, 3]`. With 1 in front: 1 2 3, and 1 3 2. With 2 in front: 2 1 3, 2 3 1. With 3 in front: 3 1 2, 3 2 1. After the first number, I solve the same problem for the two others.

**Interviewer:** And how do you make sure that you miss none?

**Me:** Every row starts with one of the three numbers, and I go through all three. The same argument holds for the second place.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 6 | At most 6! = 720 lists with 4320 numbers in total. Even n^n = 46,656 attempts are cheap. |
| All numbers are different | An order of positions and an order of values are the same thing. No repeats to remove. |
| −10 ≤ value ≤ 10 | The size of the values plays no role. Negative numbers and 0 are ordinary values, so none of them can serve as an "empty" mark. |
| Any order of the lists | I return them in the order in which I find them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every list holds all numbers, each once | A row is finished exactly when it has n numbers. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input array is not changed | The caller may still use it. Approaches that move numbers work on a copy. |
| The returned lists are independent | Changing one of them must not change another. So each finished row is copied. |

### Edge cases I will keep in mind

- One number: one list with that number.
- Two numbers: the smallest input where the order matters, for example `[0, 1]`.
- Zero and negative numbers, such as `[0, -1, 1]`.
- Six numbers: the largest output.

## 4. Think out loud: from first idea to best solution

> "Without any idea I could write down every row of n numbers, repeats included, and keep the good ones. That's n^n rows for n! answers. Or I grow the answers: I take all orders of the first numbers and put the next one into every gap. That makes only valid rows, but it stores and copies all the shorter ones. The usual way is to build one row place by place, with marks for the used numbers, and to step back after each choice. If I want, the array itself can play the role of the marks."

### Approach 1: Try all tuples and keep the valid ones

#### What I say out loud

> "For each of the n places I pick any index, without looking at the others. That gives n^n combinations. I throw away those that use an index twice. What is left are the permutations. It's wasteful, but with n = 6 it's only 46,656 combinations."

#### Intuition

A row in which places may repeat a number is called a **tuple**. One order of all numbers without repeats is a **permutation**.

Think of a lock with n wheels. Every wheel shows an index from 0 to n − 1. If you turn it through all settings, you see every tuple once. That is the same as counting in base n: the n digits of the counter are the n wheels.

```text
n = 3, nums = [1, 2, 3]      27 settings, for example

counter   wheels    row
  5       2 1 0     3 2 1    all different: keep
  6       0 2 0     1 3 .    index 0 comes again: drop
  7       1 2 0     2 3 1    keep
  8       2 2 0     3 . .    index 2 comes again: drop
```

Notice that most settings are dropped: only 6 of the 27 survive.

#### Algorithm

1. Count `code` from 0 to n^n − 1.
2. Read `code` as n digits in base n: take the remainder by n, then divide by n, n times.
3. If a digit comes a second time, drop this code. Otherwise the digits are the indices of a valid row.

#### Why it is correct

- **Only permutations:** n places filled with n different indices use every index once.
- **None is missing:** each permutation is one particular setting of the wheels, and all settings are visited.
- **None comes twice:** different codes have different digits, and the numbers in the input are different.

#### Dry run

`nums = [1, 2, 3]`. The 27 codes give rows only for these six:

| code | Digits (first place first) | Row |
|---|---|---|
| 5 | 2, 1, 0 | [3, 2, 1] |
| 7 | 1, 2, 0 | [2, 3, 1] |
| 11 | 2, 0, 1 | [3, 1, 2] |
| 15 | 0, 2, 1 | [1, 3, 2] |
| 19 | 1, 0, 2 | [2, 1, 3] |
| 21 | 0, 1, 2 | [1, 2, 3] |

Check one: 11 = 2 + 0 · 3 + 1 · 9, so the digits are 2, 0, 1. The other 21 codes have a repeated digit.

#### Java code

```java title="Approach 1: try all tuples and keep the valid ones"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        int n = nums.length;
        int total = 1;
        for (int i = 0; i < n; i++) {
            total *= n;                          // n choices for each of the n places
        }
        List<List<Integer>> result = new ArrayList<>();
        for (int code = 0; code < total; code++) {
            List<Integer> row = decode(nums, code);
            if (row != null) {
                result.add(row);
            }
        }
        return result;
    }

    /** Reads code as n digits in base n; each digit is an index. Null if an index repeats. */
    private static List<Integer> decode(int[] nums, int code) {
        boolean[] seen = new boolean[nums.length];
        List<Integer> row = new ArrayList<>();
        for (int place = 0; place < nums.length; place++) {
            int index = code % nums.length;
            code /= nums.length;
            if (seen[index]) {
                return null;                     // the same element twice: not a permutation
            }
            seen[index] = true;
            row.add(nums[index]);
        }
        return row;
    }
}
```

#### Time complexity

**O(n · n^n)** as an upper bound: n^n codes, and at most n digits for each. Reading stops at the first repeat, so fewer digits are read. For n = 6 the program looked at 46,656 codes and 175,392 digits, to find 720 rows.

#### Space complexity

**O(n) auxiliary space** for one row and its marks. The result list is the output and is not counted. It has n · n! numbers, 4320 for n = 6.

#### The bridge to the next approach

> "Only 720 of 46,656 codes are good, about 1.5 percent. The rest I build in vain. I'd like every row that I start to become an answer. One way: begin with something valid and small. If I have all orders of 1 and 2, can I get the orders of 1, 2 and 3 from them? In every such order, the 3 stands somewhere. If I take it out, an order of 1 and 2 is left. So I can go the other way and put it in."

### Approach 2: Insert each number into every gap

#### What I say out loud

> "I start with one empty list. Then I take the numbers one after the other. For each list that I have, I put the new number into every possible gap: in front, between two numbers, at the end. Each gap gives a new list. After the last number, the lists are all permutations."

#### Intuition

A row with two numbers has three gaps. So each order of two numbers grows into three orders of three numbers.

```mermaid title="Inserting 1, then 2, then 3"
flowchart TD
    E["[ ]"] -->|"insert 1"| A["1"]
    A -->|"insert 2"| B["2 1"]
    A -->|"insert 2"| C["1 2"]
    B -->|"insert 3"| D["3 2 1"]
    B -->|"insert 3"| F["2 3 1"]
    B -->|"insert 3"| G["2 1 3"]
    C -->|"insert 3"| H["3 1 2"]
    C -->|"insert 3"| I["1 3 2"]
    C -->|"insert 3"| J["1 2 3"]
```

Notice that nothing is dropped. Every list on one level becomes part of the answer on the next.

#### Algorithm

1. `orders` holds one empty list.
2. For each number x: make a new collection. For each list in `orders` and each gap from 0 to its size, copy the list, insert x at the gap, and add the copy.
3. The new collection replaces `orders`. After the last number, return it.

#### Why it is correct

The claim: after step i, `orders` holds every order of the first i numbers, each once. It holds at the start, because "no numbers" has one order. Now insert x:

- **None is missing:** take any order of the numbers with x. Remove x. What is left was in `orders`, and x was put back into that very gap.
- **None comes twice:** removing x from a new list tells you which old list it came from, and where x stands tells you the gap. So different steps give different lists.

#### Dry run

| x | `orders` afterwards |
|---|---|
| start | [ ] |
| 1 | [1] |
| 2 | [2, 1], [1, 2] |
| 3 | [3, 2, 1], [2, 3, 1], [2, 1, 3], [3, 1, 2], [1, 3, 2], [1, 2, 3] |

The first three lists of the last row come from [2, 1], the others from [1, 2].

#### Java code

```java title="Approach 2: insert each number into every gap"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        List<List<Integer>> orders = new ArrayList<>();
        orders.add(new ArrayList<>());           // the one order of no numbers
        for (int x : nums) {
            List<List<Integer>> longer = new ArrayList<>();
            for (List<Integer> order : orders) {
                for (int gap = 0; gap <= order.size(); gap++) {
                    List<Integer> copy = new ArrayList<>(order);
                    copy.add(gap, x);            // put x into this gap
                    longer.add(copy);
                }
            }
            orders = longer;
        }
        return orders;
    }
}
```

#### Time complexity

**O(n · n!)**. Step i makes i! lists with i numbers each. The sum 1 · 1! + 2 · 2! + … + n · n! is (n + 1)! − 1, and that is about n · n!. The last step does most of the work. For n = 6: 873 lists with 5039 numbers, of which 720 lists with 4320 numbers are the answer.

#### Space complexity

**O(n!) auxiliary space**: while the last step runs, the collection of the step before is still needed. It has (n − 1)! lists of n − 1 numbers, 120 lists for n = 6. The stored lists of the last step are the output.

#### The bridge to the next approach

> "The time already has the size of the output. What I don't like is that I copy and store all the shorter lists. I also get nothing until the last number is in: if someone wants the first permutation only, or wants to stop a row early because it breaks a rule, I can't. When I wrote the rows by hand, I kept one row, wrote the next number behind it, and erased it again. Then I need one row and a note of which numbers are in it."

### Approach 3: Build one row, choose and undo (recommended)

#### What I say out loud

> "I fill the places from left to right. For the next place I try every number that isn't used yet. I mark it, append it, let the same method fill the rest, and then I take the number away and remove the mark. When the row is full, I store a copy. That's backtracking: choose, go deeper, undo."

#### Intuition

Think of n people and n chairs in a row. Somebody sits down on the first chair, then somebody else on the second. When all chairs are taken, you write down the row. Then the last person stands up, and you look whether another person can sit there. If nobody new is left for a chair, the person on the chair before it stands up too.

This way of searching is called **backtracking**. The lesson [[a9-permutations|Permutations]] teaches it in detail. The state consists of two things that always change together: `path`, the row so far, and `used`, one flag per input position.

```mermaid title="The search for [1, 2, 3]: each arrow appends one number"
flowchart TD
    R["path [ ]"] -->|"1"| A["[1]"]
    R -->|"2"| B["[2]"]
    R -->|"3"| C["[3]"]
    A -->|"2"| D["[1, 2], then 3: save"]
    A -->|"3"| E["[1, 3], then 2: save"]
    B -->|"1"| F["[2, 1], then 3: save"]
    B -->|"3"| G["[2, 3], then 1: save"]
    C -->|"1"| H["[3, 1], then 2: save"]
    C -->|"2"| I["[3, 2], then 1: save"]
```

The first level has three arrows, the second has two per box, and the third has one. Every way down from the top is one permutation. There are no dead ends, because some number is always free while the row is not full.

What happens between two saved rows is the part that beginners get wrong:

```text
                         path         used (1, 2, 3)
row is full: save        [1, 2, 3]    x x x
undo 3                   [1, 2]       x x .
undo 2                   [1]          x . .
choose 3                 [1, 3]       x . x
choose 2                 [1, 3, 2]    x x x    save
```

Notice that both columns change in every line. If you undo only one of them, they no longer describe the same row.

#### Algorithm

1. Start `fill` with an empty `path` and no number used.
2. If `path` has n numbers, store a copy of it and return.
3. For each index i from 0 to n − 1 that is not used:
   1. choose: mark i and append `nums[i]`;
   2. call `fill` for the next place;
   3. undo: remove the last number and the mark.

#### Why it is correct

- **Only permutations:** a number is appended only if its position is free. So a row with n numbers uses each position once.
- **None is missing:** take any permutation. Its first number is free at the start, so the loop chooses it at some point. Its second number is free then, and so on, down to a full row.
- **None comes twice:** two different ways down separate at some place. There the loop chose two different numbers. So the rows differ at that place.

**The invariant:** `used[i]` is true exactly for the numbers in `path`. When a call returns, both are as they were when it started. That is why the loop can go on with the next number as if nothing had happened.

**The 20-second version to say to the interviewer:**

> "Every call has a correct beginning of a row and tries every number that isn't in it yet. So each permutation is reached by exactly one sequence of choices: its own numbers, from left to right. After each call I undo my choice, so the next number starts from the same state. When the row is full, I store a copy."

#### Dry run

`nums = [1, 2, 3]`, up to the moment when everything with 1 in front is done. "Used" lists the indices.

| Step | Places filled before | What happens | `path` after | Used |
|---|---|---|---|---|
| 1 | 0 | i = 0: choose 1 | [1] | 0 |
| 2 | 1 | i = 0 is used, i = 1: choose 2 | [1, 2] | 0, 1 |
| 3 | 2 | i = 0, 1 are used, i = 2: choose 3 | [1, 2, 3] | 0, 1, 2 |
| 4 | 3 | full: save a copy | [1, 2, 3] | 0, 1, 2 |
| 5 | 2 | undo 3, the loop ends | [1, 2] | 0, 1 |
| 6 | 1 | undo 2 | [1] | 0 |
| 7 | 1 | i = 2: choose 3 | [1, 3] | 0, 2 |
| 8 | 2 | i = 0 is used, i = 1: choose 2 | [1, 3, 2] | 0, 1, 2 |
| 9 | 3 | full: save a copy | [1, 3, 2] | 0, 1, 2 |
| 10 | 2 | undo 2; i = 2 is used, the loop ends | [1, 3] | 0, 2 |
| 11 | 1 | undo 3, the loop ends | [1] | 0 |
| 12 | 0 | undo 1 | [ ] | none |

Then i = 1 puts 2 in front, and the same happens with 1 and 3. The rows are saved in the order of Example 1.

#### Java code

```java title="Approach 3: build one row, choose and undo (recommended)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        fill(nums, new boolean[nums.length], new ArrayList<>(), result);
        return result;
    }

    /** path holds the first places; used[i] says whether nums[i] is in path. */
    private static void fill(int[] nums, boolean[] used, List<Integer> path,
                             List<List<Integer>> result) {
        if (path.size() == nums.length) {
            result.add(new ArrayList<>(path));   // a copy: path keeps changing
            return;
        }
        for (int i = 0; i < nums.length; i++) {
            if (used[i]) {
                continue;                        // already placed further to the left
            }
            used[i] = true;                      // choose
            path.add(nums[i]);
            fill(nums, used, path, result);      // fill the places to the right
            path.remove(path.size() - 1);        // undo
            used[i] = false;
        }
    }
}
```

#### Time complexity

**O(n · n!)**. Count the calls first. There are n! / (n − d)! rows of length d. Added up over all lengths from 0 to n, that is less than 2.72 · n! (the factor is the number e). Each call that is not at the end runs a loop of n steps, and each of the n! full rows copies n numbers.

For n = 6: 1957 calls, 7422 loop steps, 720 copies of 6 numbers. By the rough guide of 10^8 simple operations per second, that is a tiny fraction of a second.

#### Space complexity

**O(n) auxiliary space**: one row, n flags, and n + 1 nested calls, 7 for n = 6. The result with its n · n! numbers is the output and is not counted.

#### The bridge to the next approach

> "The time matches the output. There's one small waste left: each call looks at all n flags, although deep down only one or two numbers are free. I'd like the free numbers to stand together, so that the loop sees only those. The array has room for that. I keep the chosen numbers in front and the free ones behind them. Choosing a number means swapping it to the border."

### Approach 4: Swap inside the array

#### What I say out loud

> "I split a copy of the array into two parts. Before `start` stand the numbers that I have placed. From `start` on stand the free ones. To fill place `start`, I swap each free number to it in turn, go on with `start + 1`, and swap back. No flags and no separate row."

#### Intuition

```text
a = [2, 1, 3]     start = 1

  placed | free
       2 | 1  3        free numbers: exactly the ones behind the line

swap place 1 with 1:   2 1 | 3
swap place 1 with 2:   2 3 | 1
```

A number is used exactly if it stands before the line. So its position replaces the flag.

Here is the whole search for `[1, 2, 3]`, one line for each way to fill the first two places:

```text
start = 0             start = 1                   row
swap 0,0: 1 | 2 3     swap 1,1: 1 2 | 3           1 2 3
                      swap 1,2: 1 3 | 2           1 3 2
swap 0,1: 2 | 1 3     swap 1,1: 2 1 | 3           2 1 3
                      swap 1,2: 2 3 | 1           2 3 1
swap 0,2: 3 | 2 1     swap 1,1: 3 2 | 1           3 2 1
                      swap 1,2: 3 1 | 2           3 1 2
```

Look at the last two lines. The free part is `2 1`, not `1 2`, because the 1 went to where the 3 had been. So `3 2 1` comes before `3 1 2`: the rows are not sorted.

#### Algorithm

1. Copy the input.
2. `fillFrom(start)`: if `start` is n, store the array as a new list.
3. Otherwise, for each i from `start` to n − 1: swap `a[start]` and `a[i]`, call `fillFrom(start + 1)`, and swap the same two places again.

#### Why it is correct

- **Only permutations:** swaps move numbers around. They never add or lose one.
- **None is missing, none comes twice:** when the loop starts, the free part holds each free number once. The swap back restores the free part exactly, so step i really brings the number that stood at place i. Each free number gets its turn at `start` once. From there on the argument of Approach 3 applies.

#### Dry run

`nums = [1, 2, 3]`, up to the first change at place 0. Swaps of a place with itself are included, because the code makes them.

| Step | start | i | What happens | `a` after |
|---|---|---|---|---|
| 1 | 0 | 0 | swap 0 and 0 | [1, 2, 3] |
| 2 | 1 | 1 | swap 1 and 1 | [1, 2, 3] |
| 3 | 2 | 2 | swap 2 and 2, save 1 2 3, swap back | [1, 2, 3] |
| 4 | 1 | 1 | swap back | [1, 2, 3] |
| 5 | 1 | 2 | swap 1 and 2 | [1, 3, 2] |
| 6 | 2 | 2 | swap 2 and 2, save 1 3 2, swap back | [1, 3, 2] |
| 7 | 1 | 2 | swap back: the undo | [1, 2, 3] |
| 8 | 0 | 0 | swap back | [1, 2, 3] |
| 9 | 0 | 1 | swap 0 and 1 | [2, 1, 3] |

In step 7 the array gets its old order back. Without that, step 9 would start from `[1, 3, 2]` and bring 3 to the front instead of 2.

#### Java code

```java title="Approach 4: swap inside the array"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        fillFrom(nums.clone(), 0, result);       // work on a copy, leave the input alone
        return result;
    }

    /** a[0 .. start - 1] is decided; a[start ..] holds the numbers that are still free. */
    private static void fillFrom(int[] a, int start, List<List<Integer>> result) {
        if (start == a.length) {
            List<Integer> row = new ArrayList<>();
            for (int x : a) {
                row.add(x);
            }
            result.add(row);
            return;
        }
        for (int i = start; i < a.length; i++) {
            swap(a, start, i);                   // choose a[i] for place start
            fillFrom(a, start + 1, result);
            swap(a, start, i);                   // undo: the same swap again
        }
    }

    private static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

#### Time complexity

**O(n · n!)**, the same bound as before. The number of calls is the same, 1957 for n = 6. But the loops only visit free numbers: 1956 steps instead of 7422. In exchange, each step makes two swaps, 3912 in total. The 720 finished rows still copy 4320 numbers.

#### Space complexity

**O(n) auxiliary space**: the copy of the array and n + 1 nested calls. If the input may be changed, the copy goes away, but the calls still need O(n).

### Alternative: Next permutation in a loop

Use this when you want the rows in sorted order, or one at a time, for example in an iterator.

#### What I say out loud

> "I sort a copy. That's the smallest row. Then I turn the current row into the next larger one, again and again, until there is none. It needs no recursion, and I can stop at any row and go on later."

#### Intuition

Compare rows like words in a dictionary: the first place where they differ decides. To get the next larger row, change as little as possible at the front.

```text
row            1 3 2
                 ---    the end "3 2" falls: no larger order of it exists
               ^        so 1 must grow
find           1 3 2    the smallest number behind it that is larger: 2
swap           2 3 1
turn around    2 1 3    the end becomes its smallest order
```

The number that has to grow is called the **pivot**: the last one with a larger number directly behind it.

#### Algorithm

1. Sort a copy of the input and store it.
2. From the right, find the last i with `a[i] < a[i + 1]`. If there is none, stop.
3. From the right, find the first j with `a[j] > a[i]`, and swap the two.
4. Reverse everything behind i. Store the row and go to step 2.

#### Why it is correct

- **The next row is larger,** because a larger number stands at place i.
- **No row is skipped:** the part behind i was already in its largest order. So place i had to grow, and it grew by the smallest possible step. The part behind it starts again with its smallest order.
- So the loop passes through all rows in sorted order, from the smallest to the largest, each once.

#### Dry run

| Row | i | j | After the swap | After the reversal |
|---|---|---|---|---|
| [1, 2, 3] | 1 | 2 | [1, 3, 2] | [1, 3, 2] |
| [1, 3, 2] | 0 | 2 | [2, 3, 1] | [2, 1, 3] |
| [2, 1, 3] | 1 | 2 | [2, 3, 1] | [2, 3, 1] |
| [2, 3, 1] | 0 | 1 | [3, 2, 1] | [3, 1, 2] |
| [3, 1, 2] | 1 | 2 | [3, 2, 1] | [3, 2, 1] |
| [3, 2, 1] | none | | | stop |

#### Java code

```java title="Alternative: next permutation in a loop"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        int[] a = nums.clone();
        Arrays.sort(a);                          // the first permutation in sorted order
        List<List<Integer>> result = new ArrayList<>();
        do {
            List<Integer> row = new ArrayList<>();
            for (int x : a) {
                row.add(x);
            }
            result.add(row);
        } while (next(a));
        return result;
    }

    /** Changes a into the next larger permutation. Returns false if a was the largest. */
    private static boolean next(int[] a) {
        int i = a.length - 2;
        while (i >= 0 && a[i] > a[i + 1]) {
            i--;                                 // a[i + 1 ..] falls: it is at its last order
        }
        if (i < 0) {
            return false;
        }
        int j = a.length - 1;
        while (a[j] < a[i]) {
            j--;                                 // the smallest number behind i that is larger
        }
        swap(a, i, j);
        for (int lo = i + 1, hi = a.length - 1; lo < hi; lo++, hi--) {
            swap(a, lo, hi);                     // back to the first order of the rest
        }
        return true;
    }

    private static void swap(int[] a, int i, int j) {
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

#### Time complexity

**O(n · n!)**: n! rows are copied. One step takes O(n) in the worst case, but most steps change only the end: for n = 6, all 720 steps together made 1107 swaps.

#### Space complexity

**O(n) auxiliary space** for the working copy. There are no nested calls.

## 5. Comparison table

n is the number of integers. There is no hashing and no randomness, so expected and worst case agree. The output, n · n! numbers, is not counted as auxiliary space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All tuples, keep the valid ones | O(n · n^n) | O(n · n^n) | O(n) |
| 2. Insert into every gap | O(n · n!) | O(n · n!) | O(n!) |
| 3. Build one row, choose and undo | O(n · n!) | O(n · n!) | O(n) |
| 4. Swap inside the array | O(n · n!) | O(n · n!) | O(n) |
| Alternative: next permutation | O(n · n!) | O(n · n!) | O(n), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All tuples | No recursion, no undo | Almost everything is dropped: 45,936 of 46,656 for n = 6 | To check another solution |
| 2. Insert into every gap | Short, no undo, easy to prove | Holds all shorter rows; cannot stop early in a row | If you get lost in the recursion |
| 3. Build one row | The same scheme solves many other problems; easy to add rules | You must undo two things | The answer |
| 4. Swap inside the array | No flags; the loop sees only free numbers | The rows are not sorted; the swaps are harder to explain | If you are asked to save memory or work in place |
| Alternative: next permutation | Sorted, one row at a time | Its four steps must be remembered or derived | For iterators and "what comes next" |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It can be written in a few minutes, and the interviewer's next question ("and with repeated numbers?", "and if some rows are forbidden?") needs only a small change.

**Is it optimal?** Yes, up to a constant factor. The output contains n · n! numbers, and any program has to write them. Approaches 2 to 4 all reach this bound. They differ in extra memory and in how easy they are to extend.

**When another is better in practice:** the swaps do fewer loop steps. For n = 6 nobody will notice. If the rows are needed one after the other and not as a list, the alternative is the better design.

**When to stop:** after Approach 3 is traced. Mention the swap version in one sentence. Do not rewrite working code into it unless you are asked to.

## 7. Interview script: code it and test it

### What I say while coding

> "The public method creates the result list and calls the helper with an empty row and no flags set."

> "First the end: if the row has n numbers, I store `new ArrayList<>(path)`. It has to be a copy. There's only one `path`, and I'll keep changing it."

> "Then the loop over all indices. It starts at 0 in every call, because a number further left may still be free."

> "Choose: set the flag, append the number. Call the helper. Undo in reverse order: remove the last number, clear the flag."

> "I write `path.remove(path.size() - 1)`. For a list of `Integer`, `remove` with an `int` removes by position. Passing the value would be a bug."

### Testing out loud

**Normal case, `[1, 2, 3]`:** the dry run gives 1 2 3 and 1 3 2, and then the state is empty again. The same with 2 and with 3 in front. Six rows. Correct.

**One number, `[1]`:** the first call chooses 1. The second finds a full row and stores `[1]`. Undo. The result is `[[1]]`. Correct.

**Two numbers, `[0, 1]`:** choose 0, choose 1, store `[0, 1]`, undo both. Then choose 1. In the next call the loop starts at index 0 again, finds 0 free, and stores `[1, 0]`. Correct.

**Zero and negative, `[0, -1, 1]`:** the code compares only indices and flags, never values. The rows are 0 −1 1, 0 1 −1, −1 0 1, −1 1 0, 1 0 −1, 1 −1 0. Six rows. Correct.

**Six numbers:** 720 rows, 1957 calls, 7 calls deep at most. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | All numbers used? Different values? Any order? |
| Example | 2 min | Write the six rows by hand and say your system |
| Simple versions in words | 3 min | All tuples; then inserting into gaps |
| Backtracking | 4 min | Draw two levels of the tree, name the state |
| Code | 6–7 min | Helper with row and flags |
| Trace | 4 min | `[1, 2, 3]` until the first undo is through |
| Challenges and follow-ups | the rest, about 20 min | Copy, count of calls, repeated values, k-th row |

**Where the time should go:** the undo. Show on paper how row and flags look after `1 2 3` was saved. Most bugs of this problem sit there.

**If you get stuck:**

1. Write the solution for exactly three numbers with three nested loops and two `if`s. Then ask what changes for n numbers: the depth of the nesting. Recursion does that.
2. If the undo confuses you, use Approach 2. It is correct and has the same time bound.
3. If rows are missing, check that the flag is cleared.
4. If all rows are empty, you stored `path` and not a copy.

## 9. Interviewer challenges

### About the code

#### Why do you copy the row when it is full?

**What they are testing:** whether you know the difference between a list and a reference to it.

**How to reason:** ask how many row objects exist during the search. Only one.

**What I say:** "There's a single `path` for the whole search. If I add it to the result, I add a reference to that one list. I go on changing it, and at the end it's empty. The result would be six references to the same empty list."

**Nuance:** that is what the program really returns without the copy: `[[], [], [], [], [], []]`. The number of lists is right, so a test that only checks the size does not find it.

#### Could you use `path.contains(nums[i])` instead of the flags?

**What they are testing:** whether you see a hidden cost and a hidden assumption.

**How to reason:** what does `contains` do on a list, and on what does its answer depend?

**What I say:** "Here it gives the right answer, because all numbers are different. But it searches the row, so each check costs up to n steps instead of one. For n = 6 that's harmless. The flags also work when values repeat, because they belong to positions."

**Nuance:** with `[1, 1, 2]`, the `contains` version would never place the second 1. No row would become full, and the result would be empty.

### About complexity

#### Where does O(n · n!) come from? You have a loop of n inside a recursion of depth n.

**What they are testing:** whether you can count a search tree, instead of multiplying what you see.

**How to reason:** count calls per level, then the work per call.

**What I say:** "On level d there are n! / (n − d)! calls, one for each row of length d. The last two levels have n! each, and the levels above get small quickly. In total it's less than 2.72 · n! calls. Each does up to n steps. So O(n · n!)."

**Nuance:** "n levels with n choices" gives n^n. That is a correct upper bound, but far too high: the used numbers are skipped, and nothing is searched below them.

#### Can it be done faster than n · n!?

**What they are testing:** whether you think of the output when you talk about bounds.

**How to reason:** how many numbers must be written?

**What I say:** "Not if I return all lists. They contain n · n! numbers, and writing each takes a step. It would be different if I only had to visit the rows: with swaps, the next row can be made from the last one with O(1) work on average."

**Nuance:** the bound comes from this form of output. A counter or a single row needs far less.

## 10. Follow-up questions the interviewer might ask

**"The numbers may repeat, and you must not return the same list twice."**
Choose between different values instead of positions, with a counter for each value. Or sort and skip a value whose equal neighbour to the left is free. At most O(n · n!) time, O(n) auxiliary space. That is [[nc-permutations-ii|Permutations II]].

**"Return only the k-th permutation in sorted order."**
(n − 1)! rows start with the smallest number, the next (n − 1)! with the second smallest, and so on. Dividing k − 1 by (n − 1)! tells you the first number. Go on with the remainder and the numbers that are left. O(n²) time because of the removals from a list, O(n) memory.

**"Return all rows with only k of the n numbers."**
Stop when the row has k numbers instead of n. There are n! / (n − k)! rows, so the output takes O(k) for each of them. The flags and the undo stay the same.

**"Some numbers must not stand next to each other."**
Check the rule before you choose a number: compare it with the last one in the row. If it breaks the rule, skip it, and everything below is saved. The worst case stays O(n · n!), but often much less is searched. Approach 2 cannot do this so early, because a later number may still be put between the two.

**"Give me an iterator."**
Keep the current row and use the step from the alternative. O(n) for each call of `next` in the worst case, O(n) memory, and nothing is computed in advance.

**"What about 15 numbers?"**
15! is about 1.3 · 10^12. No program can list that. Ask what the rows are needed for. The best order by some cost can often be found by dynamic programming over sets of used numbers, with about n² · 2^n steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting the loop behind the last chosen number,** as you do for subsets. Then 2 can never stand before 1. For permutations every free number is allowed at every place.
- **Thinking that the undo is only for clean code.** The next choice in the loop needs the old state.
- **Expecting sorted rows from the swaps.** For `[1, 2, 3]`, the swap version returns 3 2 1 before 3 1 2.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Storing the row without a copy
> `result.add(path)` returns `[[], [], [], [], [], []]` for `[1, 2, 3]`.

> [!MISTAKE] Undoing only half of the choice
> If `used[i] = false` is missing, the result for `[1, 2, 3]` is only `[[1, 2, 3]]`. If the flag is cleared but the number stays in the row, the result is the same: the row only grows longer and never has exactly three numbers again.

> [!MISTAKE] Removing by value when you mean the last place
> `path.remove(nums[i])` compiles, but takes `nums[i]` as a position. `[1, 2, 3]` ends with "Index 3 out of bounds for length 3".

- **Forgetting the check of the flag:** `[0, 1]` gives `[[0, 0], [0, 1], [1, 0], [1, 1]]`. These are the tuples of Approach 1.
- **Not swapping back** in Approach 4: `[1, 2, 3]` gives 1 2 3, 1 3 2, 3 1 2, 3 2 1, and then 1 2 3 and 1 3 2 again. The size 6 is right, but the rows with 2 in front are missing.
- **Calling `fillFrom(i + 1)` instead of `fillFrom(start + 1)`:** `[1, 2, 3]` gives only 4 rows.
- **Not sorting first** in the alternative: `[3, 2, 1]` gives one row, because it is already the last one.

## 12. Pattern recognition

**The pattern:** backtracking over places. At each place, try every item that is still free, go on, and undo.

**Signals in the problem statement:**

- "All possible orders", "all arrangements", "every way to line up".
- A very small n. A limit such as 6, 8 or 10 hints at n! or 2^n.
- "In any order" for the result: the task is to list, not to find a best one.

**Related problems in this list:**

- [[nc-permutations-ii|Permutations II]]: the same with repeated values.
- [[cses-creating-strings|Creating Strings]]: with letters, sorted, and with the count in front.
- [[nc-subsets|Subsets]]: each item is in or out, and the order does not matter.
- [[nc-combinations|Combinations]]: choose k items; the loop starts behind the last chosen one.
- [[nc-n-queens|N-Queens]]: a permutation of columns, with a rule that cuts branches early.

**Takeaway:** ask what must be known to make the next choice. Here it is only which numbers are used. Keep that as state, change it before the call, and change it back after the call.

## 13. 60-second revision card

**Key insight:** fill the places from left to right. At each place, every unused number gets its turn. Choose, go deeper, undo.

**Invariant:** `used[i]` is true exactly for the numbers in `path`, and every call leaves both as it found them.

**Complexity:** O(n · n!) time, which is the size of the output. O(n) auxiliary space. 720 rows and 1957 calls for n = 6.

**Code skeleton:**

```java title="Permutations: choose, go deeper, undo"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public List<List<Integer>> permute(int[] nums) {
        List<List<Integer>> result = new ArrayList<>();
        fill(nums, new boolean[nums.length], new ArrayList<>(), result);
        return result;
    }

    static void fill(int[] nums, boolean[] used, List<Integer> path, List<List<Integer>> result) {
        if (path.size() == nums.length) {
            result.add(new ArrayList<>(path));
            return;
        }
        for (int i = 0; i < nums.length; i++) {
            if (used[i]) continue;
            used[i] = true;
            path.add(nums[i]);
            fill(nums, used, path, result);
            path.remove(path.size() - 1);
            used[i] = false;
        }
    }
}
```

**Main traps:**

- Store a copy of the row.
- Undo both the row and the flag.
- The loop starts at 0 in every call.
- `remove(int)` removes by position.

**What to say in one breath:** "I build one row from left to right. For each place I try every number that isn't used: mark it, append it, fill the rest, then remove it and clear the mark. A full row is copied into the result. Each permutation is reached once, by its own sequence of numbers. That's n! rows of n numbers, so O(n · n!) time, and the recursion is n deep."
