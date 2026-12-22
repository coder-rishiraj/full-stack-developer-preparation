---
problemId: cses-creating-strings
title: Creating Strings
source: cses
sourceUrl: https://cses.fi/problemset/task/1622
difficulty: easy
patterns: [introductory, backtracking, recursion]
relatedLessons: [a9-permutations, a1-recursion, a2-frequency-counting, a9-subsets]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get one word of lowercase letters. Rearrange its letters in every possible way, using all of them each time. Print how many different words come out, and then the words themselves in alphabetical order. A word that can be formed in several ways is printed once.

**Example 1**

- Input: `aabac`
- Output: `20`, then the 20 words from `aaabc` to `cbaaa`, one per line
- Why: five letters can be ordered in 120 ways, but the three `a`s look the same. Every word is hit 6 times, and 120 / 6 = 20.

**Example 2** (an extra example)

- Input: `aab`
- Output: `3`, `aab`, `aba`, `baa`, one per line
- Why: the `b` can stand in three places, and the rest is filled with `a`.

**What the problem statement guarantees**

- The input is one line with a string of length n, 1 ≤ n ≤ 8.
- Every character is between a and z.
- The number of strings comes first, then the strings in alphabetical order.
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The input is tiny, so a first version does not have to be clever. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write all words for `aab` by hand, in alphabetical order. Watch how you avoid writing one twice.
3. Do the same for `aabb`. You should get 6.
4. Write a program and check the first and the last lines for `aabac`.
5. Then ask: how much work does my program do for `aaaaaaaa`, which has one answer?

> [!HINT] Hint 1: a small nudge
> Fill the places from left to right. For `aab`, which different letters can stand in the first place? Count letters that look different, not positions in the input.

> [!HINT] Hint 2: the kind of tool you need
> Use a method that fills one place and calls itself for the next one. Instead of remembering which input positions are used, remember how many copies of each letter are left.

> [!HINT] Hint 3: almost the whole plan
> At each place, go through the letters from a to z. If a copy is left, take it, fill the rest, and put it back. Every word appears once, and in alphabetical order. The number for the first line is n! divided by the factorial of each letter's count, so you know it before you start.

**Check yourself before revealing the walkthrough**

- [ ] For `aab` I print 3 lines after the count, not 6
- [ ] The count is the first line, and my words come in alphabetical order
- [ ] My program does not depend on the order of the letters in the input
- [ ] I can say how many words the largest input gives

## 3. Interview script: understand the problem (≈2 min)

**Me:** I rearrange all letters of the word in every way. Do I always use all letters, or are shorter words allowed too?

**Interviewer:** Always all of them.

**Me:** With `aab`, exchanging the two `a`s gives the same word. Do I print it once?

**Interviewer:** Once. Different strings only.

**Me:** And the number of strings comes before the strings. So either I collect everything first, or I find the number without building the words. How long can the word be?

**Interviewer:** Up to 8 letters.

**Me:** That's at most 8 · 7 · 6 · 5 · 4 · 3 · 2 · 1 = 40,320 words. Every method that looks at each order once is fast enough. Can the input letters come in any order?

**Interviewer:** Yes. `cba` is a valid input.

**Me:** Then I can't rely on the input being sorted. Let me do `aab` by hand. First place `a`: I have one `a` and one `b` left, so `aab` and `aba`. First place `b`: two `a`s left, so `baa`. That's 3.

**Interviewer:** Why did you not write `aab` twice?

**Me:** I asked "which letter comes next", not "which of the two `a`s comes next". I'd like the program to ask the same question.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 8 | At most 8! = 40,320 strings. Even building all orders and dropping the repeats is cheap. |
| Characters a–z | An array with 26 counters describes the letters. |
| Different strings only | Either remove repeats afterwards, or never create them. |
| The count is printed first | Compute it by a formula, or keep the lines in a buffer until the count is known. |
| Alphabetical order | A sorted container, or an order of trying that is alphabetical by itself. |
| Time limit 1 s, memory limit 512 MB | The largest output has 40,320 lines of 9 characters, about 363,000 characters. Write it in one go. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All letters are used in every string | Every line has length n. A string is finished when n places are filled. |
| The input letters may come in any order | The program may not depend on `a` standing in front of `b` in the input. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| No spaces around the word; if there are any, I cut them off | An extra space would count as a letter. |

### Edge cases I will keep in mind

- One letter: `z` gives `1` and `z`.
- All letters equal: `aaaaaaaa` gives one string, although 8! orders exist.
- All letters different: `abcdefgh`, the most output.
- Input in the wrong order: `cba` must start with `abc`.

## 4. Think out loud: from first idea to best solution

> "The first version builds every order of the n input positions and puts the words into a sorted set. The set removes repeats and sorts. That passes with n ≤ 8. But for `aaaaaaaa` it builds 40,320 orders to print one line. If I choose between letters instead of positions, repeats never appear. And if I try the letters from a to z, I don't need to sort."

### Approach 1: All orders into a sorted set

#### What I say out loud

> "I treat the letters as if they were numbered, so the two `a`s are different things. Then I build every order. Each finished word goes into a `TreeSet`. It keeps one copy of each word and keeps the words sorted. At the end I print the size and then the words."

#### Intuition

A **permutation** is one order of a group of things. The method fills place 0, then place 1, and so on. At each place it tries every input position that is not used yet. (The lesson [[a9-permutations|Permutations]] explains this scheme.)

For `aab`, call the letters a₀, a₁ and b₂. The six orders come in this sequence:

```text
order of positions     word     in the set already?

0 1 2                  aab      no, add
0 2 1                  aba      no, add
1 0 2                  aab      yes
1 2 0                  aba      yes
2 0 1                  baa      no, add
2 1 0                  baa      yes
```

Look at rows 1 and 3. Only the two `a`s changed places. The program did the full work twice and threw one result away.

#### Algorithm

1. `place(pos)`: if all places are filled, add the word to the set.
2. Otherwise, for every unused input position: mark it, write its letter at `pos`, call `place(pos + 1)`, and unmark it.
3. Print the size of the set, then its words.

#### Why it is correct

- **Only valid strings:** each input position is used once per word, so the letters are right.
- **None is missing:** any arrangement of the letters comes from some order of the positions, and all orders are tried.
- **No repeats, right order:** a set holds each string once, and a `TreeSet` of strings hands them out in alphabetical order.

#### Dry run

Input `aab`. One row per finished word.

| Positions used | Word | Added? | Set afterwards |
|---|---|---|---|
| 0, 1, 2 | aab | yes | aab |
| 0, 2, 1 | aba | yes | aab, aba |
| 1, 0, 2 | aab | no | aab, aba |
| 1, 2, 0 | aba | no | aab, aba |
| 2, 0, 1 | baa | yes | aab, aba, baa |
| 2, 1, 0 | baa | no | aab, aba, baa |

Between two rows, the method takes letters back. After `aab` it frees positions 2 and 1, and then puts position 2 into place 1. The output is `3`, `aab`, `aba`, `baa`.

#### Java code

```java title="Approach 1: all orders into a sorted set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.TreeSet;

public class Main {
    static String letters;                       // the input
    static boolean[] used;                       // used[i]: letters.charAt(i) is already in the line
    static char[] line;                          // the string being built
    static TreeSet<String> found;                // different strings, in alphabetical order

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        letters = in.readLine().trim();
        used = new boolean[letters.length()];
        line = new char[letters.length()];
        found = new TreeSet<>();
        place(0);
        StringBuilder out = new StringBuilder();
        out.append(found.size()).append('\n');
        for (String s : found) {
            out.append(s).append('\n');
        }
        System.out.print(out);
    }

    /** Positions before pos are filled. Tries every unused input letter at pos. */
    static void place(int pos) {
        if (pos == line.length) {
            found.add(new String(line));         // the set ignores a string it already holds
            return;
        }
        for (int i = 0; i < line.length; i++) {
            if (!used[i]) {
                used[i] = true;
                line[pos] = letters.charAt(i);
                place(pos + 1);
                used[i] = false;                 // give the letter back
            }
        }
    }
}
```

#### Time complexity

Let n be the length and k the number of different strings.

**O(n · n! · log k)**: there are n! finished words. Adding one to the tree compares it with up to about log k words of n letters. For n = 8, the method is called 109,601 times and adds 40,320 words, whatever the letters are. That is far below a second by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n · k)**: the set holds all k strings. The recursion is n + 1 calls deep, 9 for n = 8.

#### The bridge to the next approach

> "For `aaaaaaaa` this builds 40,320 words to print one. The waste starts at the first place: I try eight different positions, and all of them put an `a` there. What differs is which copy I took, and nobody can see that in the output. So I should not remember positions. It's enough to know how many copies of each letter are left. Then each place tries each letter once."

### Approach 2: Choose letters by their counts (recommended)

#### What I say out loud

> "I count the letters. At each place I go from a to z. If a copy of the letter is left, I take one, fill the rest, and put it back. Two different choices at a place give words that differ at that place, so no word comes twice. And since I try the letters in alphabetical order, the words come out sorted. The count is n! divided by the factorials of the letter counts, so I can print it first."

#### Intuition

Imagine a bag with letter tiles: two `a`, one `b`. For the next place you only care which letters are in the bag. Taking one copy of `a` or the other leaves the same bag behind.

```mermaid title="All 9 calls for aab. Labels: the letters placed so far"
flowchart TD
    R["(empty), bag: a a b"] -->|"a"| A["a, bag: a b"]
    R -->|"b"| B["b, bag: a a"]
    A -->|"a"| AA["aa, bag: b"]
    A -->|"b"| AB["ab, bag: a"]
    B -->|"a"| BA["ba, bag: a"]
    AA -->|"b"| F1["print aab"]
    AB -->|"a"| F2["print aba"]
    BA -->|"a"| F3["print baa"]
```

Notice two things. No branch ends without a word, and the words at the bottom are sorted from left to right. Under `b` there is one arrow and not two, although two `a`s are left.

Trying a choice, going deeper, and taking the choice back is called **backtracking**. The step back matters: the bag must be the same again before the next letter is tried.

**The count.** With n letters that all look different there are n! orders. If a letter occurs c times, its copies can be exchanged in c! ways without changing the word. So every word was counted c! times for that letter, and we divide by c!. For `aabac`: 5! / (3! · 1! · 1!) = 120 / 6 = 20.

#### Algorithm

1. Count each letter in `left`.
2. Compute n! and divide it by the factorial of every count. Write the result to the output.
3. `build(pos)`: if all places are filled, append the line.
4. Otherwise, for each letter from a to z with `left > 0`: decrease its count, write it at `pos`, call `build(pos + 1)`, increase the count again.

#### Why it is correct

- **Only valid strings:** a letter is placed only while a copy is left, and exactly n letters are placed. So each line uses the given letters.
- **None is missing:** take any valid string. At each place, its letter is still in the bag, because the string uses no letter more often than the input does. So the loop reaches that letter.
- **No repeats, and sorted:** within one call, all words made with a smaller letter come before all words made with a larger one. They share everything before `pos` and differ at `pos`. So each printed word is larger than the one before it. In a strictly rising list nothing appears twice.

The invariant: when `build(pos)` starts, `line` holds letters for the places before `pos`, and `left` counts the other letters. When it returns, `left` is the same as at the start.

**The 20-second version to say to the interviewer:**

> "At each place I try every letter that is still available, once, from a to z. Any valid word can be built that way, because its next letter is always available. Two choices at the same place give different words, and the smaller letter comes first. So the list is complete, sorted and without repeats."

#### Dry run

Input `aab`: `left` is a: 2, b: 1. The total is 3! / (2! · 1!) = 3.

| Step | pos | Action | `left` a, b | Placed letters |
|---|---|---|---|---|
| 1 | 0 | take a | 1, 1 | a |
| 2 | 1 | take a | 0, 1 | aa |
| 3 | 2 | no a left, take b | 0, 0 | aab: print |
| 4 | 2 | undo b | 0, 1 | aa |
| 5 | 1 | undo a | 1, 1 | a |
| 6 | 1 | take b | 1, 0 | ab |
| 7 | 2 | take a | 0, 0 | aba: print |
| 8 | 2 | undo a | 1, 0 | ab |
| 9 | 1 | undo b | 1, 1 | a |
| 10 | 0 | undo a | 2, 1 | (empty) |
| 11 | 0 | take b | 2, 0 | b |
| 12 | 1 | take a | 1, 0 | ba |
| 13 | 2 | take a | 0, 0 | baa: print |

After that, the last three letters are put back. Step 10 is the important undo: without it, only one `a` would be left for the words that start with `b`.

The code never erases a letter from `line`. The next choice at the same place overwrites it.

#### Java code

```java title="Approach 2: choose letters by their counts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int[] left;                           // left[c]: copies of letter c not placed yet
    static char[] line;                          // the string being built
    static StringBuilder out;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        left = new int[26];
        for (int i = 0; i < s.length(); i++) {
            left[s.charAt(i) - 'a']++;
        }
        int total = factorial(s.length());
        for (int copies : left) {
            total /= factorial(copies);          // orders of equal letters look the same
        }
        line = new char[s.length()];
        out = new StringBuilder();
        out.append(total).append('\n');
        build(0);
        System.out.print(out);
    }

    /** Positions before pos are filled. Tries every different letter that is left at pos. */
    static void build(int pos) {
        if (pos == line.length) {
            out.append(line).append('\n');
            return;
        }
        for (int c = 0; c < 26; c++) {           // a to z: this gives alphabetical order
            if (left[c] > 0) {
                left[c]--;
                line[pos] = (char) ('a' + c);
                build(pos + 1);
                left[c]++;                       // put the letter back
            }
        }
    }

    static int factorial(int k) {
        int product = 1;
        for (int i = 2; i <= k; i++) {
            product *= i;
        }
        return product;
    }
}
```

#### Time complexity

**O(n · k)** for k strings, because the alphabet size 26 is a constant. Every call lies on the way to at least one printed word, so there are at most n · k calls plus the first one. Each call that is not at the end looks at 26 counters, and each finished line copies n letters.

| Input | Strings | Calls, Approach 1 | Calls, Approach 2 |
|---|---|---|---|
| `aabac` | 20 | 326 | 64 |
| `aaaaaaaa` | 1 | 109,601 | 9 |
| `aabbccdd` | 2520 | 109,601 | 7365 |
| `abcdefgh` | 40,320 | 109,601 | 109,601 |

I counted these with a counter in the code. In the last row both programs make the same calls, since there are no repeats to avoid. That is the worst case: about 1.8 million looks at a counter, still well below a second.

#### Space complexity

**O(n) besides the output**: one line, 26 counters, and n + 1 nested calls, 9 for n = 8. The output buffer has (n + 1) · k characters plus the first line, 362,886 for `abcdefgh`.

### Alternative: Step to the next string without recursion

Use this when you want one string at a time, or when someone asks for the string that comes after a given one.

#### What I say out loud

> "I sort the letters. That is the first word. Then I repeat one step: change the word into the next larger one with the same letters. When there is no larger one, I'm done. I count while I go, and print the count before the buffer."

#### Intuition

It works like counting. The end of the word changes fastest, and the front changes only when the end cannot grow any more.

Take `aabca` from Example 1. What comes next?

```text
word           a a b c a
                   ^ ----   the end "c a" falls: it is already as large
                   |        as it can be, so the b in front must grow

find           a a b c a    the smallest letter behind b that is larger
                   ^ ^      than b: the c
swap           a a c b a

turn around    a a c a b    the end was falling, now it rises:
                     ---    the smallest order for the end
```

The next word is `aacab`. The letter that must grow is the last one that has a larger letter directly behind it. It is often called the **pivot**.

#### Algorithm

1. Sort the letters. Append the word to the output and count it.
2. From the right, find the last position i with `a[i] < a[i + 1]`. If there is none, stop.
3. From the right, find the first j with `a[j] > a[i]`. Exchange the two letters.
4. Reverse everything behind i. Go on with this word from step 1, without sorting.

#### Why it is correct

- **Larger:** at position i, a larger letter now stands in place of the old one.
- **Nothing is skipped:** the part behind i never rises, so it had no larger order. Position i had to grow, and it got the smallest larger letter there was. Behind it stands the smallest order of the rest.
- **Equal letters cause no repeats,** because each word is strictly larger than the one before.

#### Dry run

Input `aab`, sorted: `aab`.

| Word | i | j | After the swap | After the reversal |
|---|---|---|---|---|
| aab | 1 | 2 | aba | aba (one letter behind i) |
| aba | 0 | 1 | baa | baa (the end `aa` looks the same) |
| baa | none | | | stop |

Three words were appended and counted.

#### Java code

```java title="Alternative: step to the next string without recursion"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] line = in.readLine().trim().toCharArray();
        Arrays.sort(line);                       // the first string in alphabetical order
        StringBuilder out = new StringBuilder();
        int count = 0;
        do {
            out.append(line).append('\n');
            count++;
        } while (next(line));
        System.out.print(count + "\n");          // the count comes first
        System.out.print(out);
    }

    /** Changes a into the next string in alphabetical order. Returns false if a was the last one. */
    static boolean next(char[] a) {
        int i = a.length - 2;
        while (i >= 0 && a[i] >= a[i + 1]) {
            i--;                                 // a[i + 1 ..] never rises: it is at its last order
        }
        if (i < 0) {
            return false;
        }
        int j = a.length - 1;
        while (a[j] <= a[i]) {
            j--;                                 // the smallest letter behind i that is larger
        }
        swap(a, i, j);
        for (int lo = i + 1, hi = a.length - 1; lo < hi; lo++, hi--) {
            swap(a, lo, hi);                     // back to the first order of the rest
        }
        return true;
    }

    static void swap(char[] a, int i, int j) {
        char t = a[i];
        a[i] = a[j];
        a[j] = t;
    }
}
```

#### Time complexity

**O(n · k)**: each of the k words is copied to the output, and one step moves at most n letters. Most steps are short: for `abcdefgh` the 40,320 steps made 62,212 swaps, about 1.5 per word.

#### Space complexity

**O(n) besides the output**: the array with the current word. There is no recursion.

## 5. Comparison table

n is the length, k the number of different strings (at most n!). There is no hashing and no randomness, so the expected time is the worst case for the given k.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All orders into a sorted set | O(n · n! · log k) | O(n · n! · log k) | O(n · k) for the set |
| 2. Choose letters by their counts | O(n · k) | O(n · n!), when all letters differ | O(n) besides the output |
| Alternative: next string | O(n · k) | O(n · n!), when all letters differ | O(n) besides the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All orders into a sorted set | Easy to get right; the set does the hard part | Same work for `aaaaaaaa` as for `abcdefgh`; stores every string | As a first version; it passes here |
| 2. Choose letters by their counts | No repeats, sorted by itself, few calls | You must put the letter back | The answer |
| Alternative: next string | No recursion; can stop and go on at any word | Four small steps, each easy to get wrong | When the words are needed one at a time |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Name Approach 1 first, because it is correct in one sentence and passes the limits. Then say what it wastes.

**Is it optimal?** Yes, up to a constant factor. The output has (n + 1) · k characters behind the first line. No program can be faster than writing them, and Approach 2 takes O(n · k).

**When another one is better in practice:** if the caller asks for one word after the other, the alternative needs no waiting recursion.

**When to stop:** once `aab` is traced and the count formula is checked on `aabac`. Skipping the 26-letter loop for missing letters would save a little, but the output still dominates.

## 7. Interview script: code it and test it

### What I say while coding

> "`left` has 26 counters. I fill it from the input. After that, the order of the input letters plays no role any more."

> "For the first line I compute n! and divide by the factorial of each count. A count of 0 or 1 divides by 1. 8! is 40,320, so `int` is enough."

> "`build` gets the place to fill. If all are filled, I append the `char` array and a newline."

> "In the loop: take one copy, write the letter, go on with the next place, put the copy back. I write the last line right after the first one, so I don't forget it."

> "All output goes into one `StringBuilder`, printed once. 40,320 separate prints would be much slower."

### Testing out loud

**Normal case, `aab`:** total 6 / 2 = 3. The words are `aab`, `aba`, `baa`, as in the dry run. Correct.

**One letter, `z`:** total 1. Place 0 takes `z`, its count goes to 0, the word is complete. Output `1`, `z`. Correct.

**All equal, `aaaaaaaa`:** total 40,320 / 40,320 = 1. The count of `a` goes 8, 7, …, 0 in one straight line of 9 calls. One word is printed. On the way back the count rises to 8 again, and no other letter is available. Correct.

**Wrong order, `cba`:** the counters are 1, 1, 1, the same as for `abc`. The words are `abc`, `acb`, `bac`, `bca`, `cab`, `cba`. Correct.

**Most output, `abcdefgh`:** all counts are 1, so the total is 40,320. The recursion is 9 calls deep and makes 109,601 calls. The first word is `abcdefgh`, the last one `hgfedcba`. Correct.

## 8. Time plan for the interview

In a 45-minute interview this is a warm-up. Plan about 20 minutes for it.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | All letters used? Different words only? Count first? |
| Example | 2 min | `aab` by hand |
| First version in words | 2 min | All orders, sorted set, and what it repeats |
| Better idea | 3 min | Letter counts, tree for `aab`, the count formula |
| Code | 5–6 min | Counting, factorials, `build` |
| Trace | 3 min | `aab`, one letter, all equal |
| The rest | about 25 min | Next string, k-th string, or another problem |

**Where the time should go:** the step from positions to letters. The code is short once that is said.

**If you get stuck:**

1. Write the version with `used` flags for a word without repeated letters. It is the basis of everything here.
2. If repeats bother you, use the `TreeSet` and say that you will remove the waste afterwards.
3. If the formula for the count does not come, append the words to a buffer, count them, and print the count before the buffer.
4. If words are missing in your output, look at the undo line first.

## 9. Interviewer challenges

### About correctness

#### How do you know that no string is printed twice, without a set?

**What they are testing:** whether you can argue about the search, instead of trusting a container.

**How to reason:** take two different paths through the calls and look at the first place where they part.

**What I say:** "Two different finished words come from two paths that separate at some place. There, the loop took two different letters, because it visits each letter once. So the words differ at that place."

**Nuance:** this holds only because the loop goes over letters. In Approach 1 the loop goes over positions. Two paths can separate by taking different copies of `a`, and then the words may be equal.

#### Why do you divide by the factorials?

**What they are testing:** whether the formula is more than a memory.

**How to reason:** number the copies, count all orders, and ask how many of them show the same word.

**What I say:** "If I number the three `a`s in `aabac`, I get 5! = 120 orders. Each visible word appears once for every way to arrange the numbers on its three `a`s, and that's 3! = 6. So 120 / 6 = 20."

**Nuance:** the division never leaves a remainder, in any order of the letters. After dividing by the factorials of some counts, the result still counts something: the orders in which only these letters look alike.

### About the code

#### Can you print the count without the formula?

**What they are testing:** whether you can separate finding the answer from the order of the output.

**How to reason:** the words do not have to be written at the moment they are found.

**What I say:** "Yes. I append the words to a buffer and count them. At the end I print the count, and then the buffer. The formula has one advantage: I could write the words out while I find them, and wouldn't need the buffer."

**Nuance:** calling `insert(0, …)` on the finished buffer works too. It moves all characters once, which does not matter here.

#### What happens for longer words?

**What they are testing:** whether you know where listing everything ends.

**How to reason:** look at the size of the output, not at the program.

**What I say:** "The output grows with n! if all letters differ. 10 letters give 3,628,800 words, and 12 give about 479 million. No program can list those quickly. If only the count is needed, the formula does it. Beyond 20! it needs more than a `long`."

**Nuance:** a long word with few different letters can still be fine. Twenty `a`s and one `b` give 21 words. The search of Approach 2 needs 252 calls for that. (The count then has to come from a counter or from wider numbers, because 21! does not fit into an `int` or a `long`.) Approach 1 would never finish.

## 10. Follow-up questions the interviewer might ask

**"Print only the k-th string."**
At each place, go through the available letters from a to z. For each, compute how many words start that way: the formula for the letters that would remain. If k is larger than that number, subtract it and try the next letter. Otherwise take the letter. O(26 · 26 · n) steps if the factorials are prepared, so no listing is needed.

**"At which line does a given string stand?"**
The reverse: at each place, add up the words that start with a smaller available letter, then take the actual letter out of the bag. The line number is the sum plus 1. Same cost.

**"Only the number of strings, for n up to 10^6, modulo 10^9 + 7."**
Prepare the factorials modulo p. Division becomes multiplication with the inverse. O(n) time and memory. That is [[cses-creating-strings-ii|Creating Strings II]].

**"No two equal letters may stand next to each other."**
Give `build` the letter before, and skip it in the loop. The list stays sorted and without repeats. Now a branch can end without a word, for example after `b` for `aab`. The formula for the count no longer holds, so count the words. The time is at most that of the unrestricted search, O(n · k) for its k.

**"Use any number of the letters, not all of them."**
Record the current word at every call except the first one, not only at the end. The calls stay the same, and every call now gives one word. For `aab` these are 8 words. O(n) time per word.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing between positions when only letters matter.** That is where the repeats come from.
- **Believing that the output is sorted because the input was.** With `used` flags and the input `aba`, the words come in the order of the input positions. Sort the letters, or loop from a to z.
- **Calling the solution slow because it is n!.** Look at the limit: 8! is 40,320.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Forgetting to put the letter back
> Without `left[c]++`, `aab` prints `3` and then only `aab`. The count from the formula is right, but two lines are missing.

> [!MISTAKE] A `HashSet` instead of a `TreeSet`
> For `aab`, Approach 1 then printed `aba aab baa` on my machine. A `HashSet` promises no order. The count is right, which makes the mistake easy to miss.

- **Not dividing by the factorials:** `aab` prints `6`, followed by three words.
- **A list instead of a set** in Approach 1: `aab` prints `6` and the words `aab aba aab aba baa baa`.
- **Not sorting first** in the alternative: `aba` prints `2`, `aba`, `baa`. The word `aab` is smaller than the start and is never reached.
- **Comparing with `>` instead of `>=`** when you look for the pivot: for `aab` the program never stops, because at `baa` it exchanges letters instead of ending. In my run it ended with an `OutOfMemoryError`.
- **Forgetting the reversal** in the alternative: `cba` prints 4 words, `abc acb bca cba`. For `aab` the result is still right, so test a word with three different letters.

## 12. Pattern recognition

**The pattern:** fill places from left to right, choose among what is left, take the choice back. With equal items, choose between different values and keep a counter for each.

**Signals in the problem statement:**

- "All different strings" or "all arrangements", with a very small n such as 8.
- Items that can repeat, where exchanging equal ones changes nothing.
- The output must be sorted: try the choices in sorted order, and you get it for free.

**Related problems in this list:**

- [[nc-permutations-ii|Permutations II]]: the same task with numbers and without a fixed order.
- [[nc-permutations|Permutations]]: without repeated values, so positions and values are the same thing.
- [[cses-creating-strings-ii|Creating Strings II]]: only the count, for a long string.
- [[nc-subsets-ii|Subsets II]]: how to avoid repeats when you choose a part of the items.
- [[nc-group-anagrams|Group Anagrams]]: two words are rearrangements of each other exactly when their letter counts are equal.

**Takeaway:** if two choices cannot be told apart in the result, offer them as one choice.

## 13. 60-second revision card

**Key insight:** at each place choose a letter, not an input position. Keep a counter per letter. Trying a to z gives sorted words without repeats.

**Invariant:** `build(pos)` starts with the letters before `pos` fixed and all others in `left`, and it leaves `left` as it found it.

**Complexity:** O(n · k) time for k strings, which is the size of the output. k = n! / (product of the factorials of the counts), at most 40,320. O(n) memory besides the output.

**Code skeleton:** (this one counts the words instead of using the formula)

```java title="Creating Strings with letter counts"
import java.util.Scanner;

public class Main {
    static int[] left;
    static char[] line;
    static StringBuilder out;
    static int count;

    public static void main(String[] args) {
        String s = new Scanner(System.in).next();
        left = new int[26];
        for (char ch : s.toCharArray()) left[ch - 'a']++;
        line = new char[s.length()];
        out = new StringBuilder();
        count = 0;
        build(0);
        System.out.print(count + "\n" + out);
    }

    static void build(int pos) {
        if (pos == line.length) {
            out.append(line).append('\n');
            count++;
            return;
        }
        for (int c = 0; c < 26; c++) {
            if (left[c] == 0) continue;
            left[c]--;
            line[pos] = (char) ('a' + c);
            build(pos + 1);
            left[c]++;
        }
    }
}
```

**Main traps:**

- Put the letter back after the call.
- The count is the first line.
- Loop over letters, not over positions.
- Do not rely on the order of the input.

**What to say in one breath:** "I count the letters. For each place I try every letter that is left, from a to z, go on with the next place, and put the letter back. Different letters at a place give different words, so there are no repeats, and the order is alphabetical. The number of words is n! divided by the factorial of each letter's count. The time is the size of the output."
