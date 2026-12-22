---
problemId: cses-gray-code
title: Gray Code
source: cses
sourceUrl: https://cses.fi/problemset/task/2205
difficulty: easy
patterns: [introductory, recursion, bit-manipulation]
relatedLessons: [a1-recursion, a13-and-or-xor, a13-xor-tricks, a9-constraint-backtracking]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a number n. Write down all strings of length n that consist of the characters `0` and `1`, each of them once. The order matters: two strings that stand next to each other in your list must differ in exactly one position. Such a list is called a **Gray code**.

**Example 1**

- Input: `2`
- Output: `00`, `01`, `11`, `10`, one per line
- Why: these are all four strings of length 2. From `00` to `01` the second character changes. From `01` to `11` the first one changes. From `11` to `10` the second one changes again.

**Example 2** (an extra example)

- Input: `1`
- Output: `0`, `1`
- Why: there are only two strings, and they differ in their one position.

Counting upwards does not work: `00`, `01`, `10`, `11` changes two positions between `01` and `10`.

**What the problem statement guarantees**

- The input is one integer n with 1 ≤ n ≤ 16.
- The list has 2^n strings.
- Any valid list is accepted.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The code can be very short, so most of the work happens on paper. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write down a valid list for n = 1 and for n = 2.
3. Now find one for n = 3 by hand. Try to reuse what you wrote for n = 2.
4. Write a program that reads n and prints the list. Check n = 3 position by position.

> [!HINT] Hint 1: a small nudge
> Take your list for n = 2 and put a `0` in front of every string. That gives half of the list for n = 3, and it is valid. Which strings are still missing?

> [!HINT] Hint 2: the kind of tool you need
> The missing strings are the ones that start with `1`. Behind that `1` stand all strings of length 2 again. So the list for n is built from two copies of the list for n − 1. The only open question is the order of the second copy.

> [!HINT] Hint 3: almost the whole plan
> The first half ends with some string. The second half has to start with a string that differs only in the new first character. So behind the `1` must stand the same string that ended the first half. That tells you in which direction to go through the second copy.

**Check yourself before revealing the walkthrough**

- [ ] My list for n = 3 has eight different strings, and every step changes one position
- [ ] Every string has exactly n characters, also `000`
- [ ] I can say why the place where the two halves meet is valid
- [ ] I can say how many characters my program prints for n = 16

## 3. Interview script: understand the problem (≈2 min)

**Me:** I print all 2^n bit strings of length n, and neighbours differ in exactly one position. Does the last string also have to differ from the first one in one position?

**Interviewer:** The statement doesn't ask for it.

**Me:** Must the list start with all zeros?

**Interviewer:** No. Any valid list is fine.

**Me:** So there are many right answers, and I can choose the one that is easiest to produce. How large does n get?

**Interviewer:** 16.

**Me:** Then I print 65,536 lines with 16 characters each, a bit over a million characters. I'll collect the output and write it once. Let me look for a list for n = 3. I start with 000, 001, 011, 010. That is the list for n = 2 with a 0 in front. Now I need the strings with a 1 in front. I'm at 010 and may change one position, so I go to 110. From there 111, 101, 100. That's eight strings.

**Interviewer:** Do you notice anything about the second half?

**Me:** Without the leading 1 it reads 10, 11, 01, 00. That's the first half backwards. That looks like the way to build it.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 16 | At most 2^16 = 65,536 strings. A string fits in an `int` as a number, one bit per position. |
| All 2^n strings, each once | The output alone has (n + 1) · 2^n characters with the line breaks: 1,114,112 for n = 16. No method can be faster than writing that. |
| Neighbours differ in exactly one position | Normal counting order is not allowed. |
| Any valid solution may be printed | I choose the order. A checker has to test the rules, not compare with one fixed list. |
| Time limit 1 s, memory limit 512 MB | Fine for any method that spends a few steps per character. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The last string need not be a neighbour of the first | One condition less. (The lists on this page fulfil it anyway.) |
| Any first string is fine | I start with 00…0, because it is the easiest one. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| One string per line, all n characters, leading zeros included | `1` instead of `01` would be a string of a different length. |

### Edge cases I will keep in mind

- n = 1: the smallest list, `0` and `1`.
- n = 16: the most output, and the deepest recursion if I recurse once per string.
- Strings with leading zeros, such as `001`.

## 4. Think out loud: from first idea to best solution

> "The most direct idea: start anywhere, change one bit, never use a string twice, and go back if I get stuck. That's backtracking. Then I use what I saw in the example: the second half is the first half backwards, with a 1 in front. That builds the list without searching. I can print the same thing recursively without storing it. And at the end there is a formula for the i-th string."

### Approach 1: Search with backtracking (only for small n)

This rung finds a valid list, but it makes one nested call per string. For n = 16 that is too deep for Java's normal call stack.

#### What I say out loud

> "I start with all zeros. At each step I try to flip each of the n bits. If the result hasn't been used, I take it and go on from there. If I get stuck before all strings are used, I take the last one back and try another bit. It needs no insight, so it's a fair first idea."

#### Intuition

Think of every string as a place, with a road to every string that differs in one position. We look for a walk that visits every place once.

```mermaid title="All strings for n = 3. Thick lines: the walk that the program finds"
flowchart LR
    A["000"] === B["001"]
    B === C["011"]
    C === D["010"]
    D === E["110"]
    E === F["111"]
    F === G["101"]
    G === H["100"]
    H -.- A
    A -.- D
    B -.- G
    C -.- F
    E -.- H
```

Each place has three roads, one per position. A careless walk can get stuck: after 000, 001, 011, 111, 110, 010 the roads lead to 011, 000 and 110. All three are used, but 100 and 101 have not been visited. That is why the program must be able to go back. This method is called **backtracking** (see [[a9-constraint-backtracking|Constraint Backtracking]]).

#### Algorithm

1. Store each string as a number from 0 to 2^n − 1. Mark 0 as used and put it first.
2. `extend(count)`: if all 2^n places are filled, report success.
3. Otherwise, for each bit from the lowest to the highest: flip it in the last string. If the result is unused, mark it, put it next, and call `extend(count + 1)`.
4. If that call fails, unmark the string and try the next bit.

#### Why it is correct

- **Only valid lists:** a string is added only if it differs in one bit from the last one and is not used yet.
- **It finds a list if there is one** that starts with 00…0, because it tries every possible continuation before it gives up. Approach 2 shows that there is one for every n.

#### Dry run

n = 3, so `list` has 8 places.

| Last string | Flips tried | Taken |
|---|---|---|
| 000 | 001 | 001 |
| 001 | 000 (used), 011 | 011 |
| 011 | 010 | 010 |
| 010 | 011 (used), 000 (used), 110 | 110 |
| 110 | 111 | 111 |
| 111 | 110 (used), 101 | 101 |
| 101 | 100 | 100 |

All 8 places are filled. The program never had to go back.

That is no accident of n = 3. If you always try the lowest bit first, the walk finishes all strings with the current first character before it changes that character. Then it does the same on the other side. So it never gets stuck.

#### Java code

```java title="Approach 1: search with backtracking (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int n;
    static boolean[] used;                       // used[s]: string s is already in the list
    static int[] list;                           // the strings chosen so far, as numbers

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        Main.n = n;
        used = new boolean[1 << n];
        list = new int[1 << n];
        used[0] = true;                          // start with 00...0
        extend(1);
        StringBuilder out = new StringBuilder();
        for (int s : list) {
            for (int bit = n - 1; bit >= 0; bit--) {
                out.append((s >> bit) & 1);
            }
            out.append('\n');
        }
        System.out.print(out);
    }

    /** The first "count" places are filled. Tries to fill the rest; returns whether that worked. */
    static boolean extend(int count) {
        if (count == list.length) {
            return true;
        }
        for (int bit = 0; bit < n; bit++) {
            int next = list[count - 1] ^ (1 << bit);   // flip one bit of the last string
            if (!used[next]) {
                used[next] = true;
                list[count] = next;
                if (extend(count + 1)) {
                    return true;
                }
                used[next] = false;              // dead end: take the string back
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n · 2^n) in this order of trying,** because no string is ever taken back: each of the 2^n strings tries at most n flips. For another order, I have no such guarantee. Backtracking can take exponentially many steps in the number of strings.

#### Space complexity

**O(2^n)**: the two arrays, and one waiting call per string. The calls are the problem. For n = 14 there are 16,384 nested calls, and the program finished with the default settings of OpenJDK 17 on my laptop. For n = 15 and n = 16 it ended with a `StackOverflowError`.

#### The bridge to the next approach

> "It searches for something that I can see on paper. In my list for n = 3, the second half was the first half backwards with a 1 in front. If that always works, I don't need to search, I don't need to go back, and I don't need the deep recursion."

### Approach 2: Mirror the list and add a character

#### What I say out loud

> "I start with the list that holds one empty string. To make the strings one longer, I write the list twice. The first copy gets a 0 in front. The second copy is read backwards and gets a 1 in front. At the place where the copies meet, the same string stands on both sides of the fold, so only the new character differs."

#### Intuition

Hold a mirror under the finished list. The last line and its mirror image are equal, so they can be neighbours once a new character tells them apart.

```text
list for n = 2         list for n = 3

      00               0 00
      01               0 01
      11               0 11
      10               0 10
   -------- mirror --------
      10               1 10
      11               1 11
      01               1 01
      00               1 00
```

Look at the two lines next to the mirror: `0 10` and `1 10`. Behind the first character they are the same. That is the only new pair of neighbours. All other pairs come from the old list. The first and the last line also differ in one position only, for the same reason.

This list is called the **reflected Gray code**.

#### Algorithm

1. Start with a list that contains the empty string.
2. Repeat n times: build a new list. First add `0` + every string of the old list, from first to last. Then add `1` + every string of the old list, from last to first.
3. Print the list.

#### Why it is correct

By induction on the length. The empty string is the complete list for length 0. Assume that the old list is right for one length.

- **All strings, each once:** a longer string starts with 0 or 1, and behind that stands one of the old strings. The first half has the ones with 0, the second half the ones with 1.
- **Neighbours inside a half** have the same first character, and the rest are neighbours in the old list. Read backwards, they are still neighbours.
- **At the fold,** the rest is the same string on both sides, so only the first character differs.

#### Dry run

n = 3.

| length | First half (forwards, with 0) | Second half (backwards, with 1) |
|---|---|---|
| 1 | 0 | 1 |
| 2 | 00, 01 | 11, 10 |
| 3 | 000, 001, 011, 010 | 110, 111, 101, 100 |

#### Java code

```java title="Approach 2: mirror the list and add a character"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        List<String> list = new ArrayList<>();
        list.add("");                            // the only string of length 0
        for (int length = 1; length <= n; length++) {
            List<String> longer = new ArrayList<>(2 * list.size());
            for (int i = 0; i < list.size(); i++) {
                longer.add("0" + list.get(i));   // first half: the old list, in order
            }
            for (int i = list.size() - 1; i >= 0; i--) {
                longer.add("1" + list.get(i));   // second half: the old list, backwards
            }
            list = longer;
        }
        StringBuilder out = new StringBuilder();
        for (String s : list) {
            out.append(s).append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n · 2^n)**. The round for one length writes 2^length strings of that length. The lengths double the work each time, so the last round costs as much as all others together: at most 2 · n · 2^n characters, about 2 million for n = 16. By the rough guide of 10^8 simple operations per second, that is far below a second.

#### Space complexity

**O(n · 2^n)**: the whole list is in memory, up to 65,536 strings of 16 characters, plus the output.

#### The bridge to the next approach

> "This is correct and easy to explain. But I keep every string only to print it once. Do I need the list? For the second half I need the shorter list backwards. If a method can produce a list forwards or backwards on demand, then nothing has to be stored. So I need to know what 'backwards' means for the two halves."

### Approach 3: Recursion that prints directly

#### What I say out loud

> "The method fills the positions from left to right. It gets a flag: forwards or backwards. Forwards means: first the half with 0, running forwards, then the half with 1, running backwards. Backwards is all of that in reverse: first the half with 1, now running forwards, then the half with 0, running backwards. So the two calls look the same in both cases. Only the characters are exchanged."

#### Intuition

Read the structure of a list backwards, and two things change: the halves swap places, and each half changes its direction.

| | First part | Second part |
|---|---|---|
| forwards | `0` + shorter list forwards | `1` + shorter list backwards |
| backwards | `1` + shorter list forwards | `0` + shorter list backwards |

In the lower row, the half with `1` was backwards and is now forwards, and the half with `0` was forwards and is now backwards. So the first part always runs forwards, and the second always backwards.

```mermaid title="The calls for n = 2: left to right is the order of printing"
flowchart TD
    R["pos 0, forwards"] -->|"0"| A["prefix 0, forwards"]
    R -->|"1"| B["prefix 1, backwards"]
    A -->|"0"| C["prints 00"]
    A -->|"1"| D["prints 01"]
    B -->|"1"| E["prints 11"]
    B -->|"0"| F["prints 10"]
```

Notice the right side: under "backwards", the character 1 comes before the 0.

#### Algorithm

1. `print(pos, backwards)`: if all positions are filled, output the line.
2. Put `0` at `pos` (or `1` if backwards) and call `print(pos + 1, false)`.
3. Put the other character at `pos` and call `print(pos + 1, true)`.

#### Why it is correct

The claim: `print(pos, false)` outputs the list of Approach 2 for the positions from `pos` on, and `print(pos, true)` outputs the same list in reverse order. Both with the fixed characters in front.

- **Nothing left to fill:** one line, the same in both directions.
- **Otherwise,** assume the claim for `pos + 1`. The table above shows that the two calls are the two halves in the right order and direction, in both cases.

#### Dry run

n = 3. Every row is one call for the last position, which prints two lines.

| Prefix | Call for position 1 was | Call for position 2 is | Lines |
|---|---|---|---|
| 00 | forwards | forwards | 000, 001 |
| 01 | forwards | backwards | 011, 010 |
| 11 | backwards | forwards | 110, 111 |
| 10 | backwards | backwards | 101, 100 |

#### Java code

```java title="Approach 3: recursion that prints directly"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static char[] line;                          // the string being built
    static StringBuilder out;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        line = new char[n];
        out = new StringBuilder();
        print(0, false);
        System.out.print(out);
    }

    /** Prints the Gray code of the characters from pos on, forwards or backwards. */
    static void print(int pos, boolean backwards) {
        if (pos == line.length) {
            out.append(line).append('\n');
            return;
        }
        line[pos] = backwards ? '1' : '0';       // backwards: the half with 1 comes first
        print(pos + 1, false);                   // the first half always runs forwards
        line[pos] = backwards ? '0' : '1';
        print(pos + 1, true);                    // the second half always runs backwards
    }
}
```

#### Time complexity

**O(n · 2^n)**. There are 2^(n+1) − 1 calls, 131,071 for n = 16, and each of the 2^n finished lines copies n characters to the output.

#### Space complexity

**O(n) besides the output**: one line, and at most n + 1 nested calls. That is 17 for n = 16, so the call stack is no concern here. The collected output itself has about 1.1 million characters.

#### The bridge to the next approach

> "Now nothing is stored. One thing is left to wonder about: to know the 40,000th line, I have to go through the calls before it. Can I compute line i directly from i? Look at when a position shows a 1. It depends on the direction flag, and the flag says whether the last choice was the second part. So each output character depends on two neighbouring choices: this one and the one before it."

### Approach 4: Compute the i-th string directly (recommended)

#### What I say out loud

> "The i-th string is i xor i shifted right by one. Each output bit says whether two neighbouring bits of i are different. I can prove both rules in a few sentences: neighbours differ in one bit, and no string appears twice. Then the program is a single loop."

#### Intuition

Write i in binary. In the recursion of Approach 3, bit after bit of i says: first part (0) or second part (1). The direction is "backwards" exactly when the choice before was the second part. And backwards exchanges the two characters. So:

- after a 0, the output is the bit itself;
- after a 1, the output is the opposite bit.

That is **xor**: `0 xor b = b`, and `1 xor b` is the opposite of b. (See [[a13-and-or-xor|AND, OR and XOR]].) Shifting i right by one position puts every bit under its right neighbour, so one operation does it for all positions.

```text
i = 5        1 0 1
i >> 1       0 1 0       every bit moved one place to the right
             -----  xor
code         1 1 1

i = 6        1 1 0
i >> 1       0 1 1
             -----  xor
code         1 0 1
```

From i = 5 to i = 6, two bits of i change. But the two results, `111` and `101`, differ only in the middle.

#### Algorithm

1. For i from 0 to 2^n − 1: `code = i ^ (i >> 1)`.
2. Print the n bits of `code`, from the highest to the lowest.

#### Why it is correct

**Neighbours differ in one bit.** Adding 1 to i turns the block of 1s at its right end into 0s, and the 0 before that block into a 1. So i and i + 1 differ in a block at the right end, say in the lowest t + 1 bits. The two codes differ in "that block xor the block shifted by one". In the shifted copy, the block has moved one place to the right, so the two overlap everywhere except in the block's leftmost position. One difference is left.

```text
i      = 3        0 1 1
i + 1  = 4        1 0 0
different in      1 1 1       a block at the right end
shifted           0 1 1
                  -----  xor
codes differ in   1 0 0       one position
```

**No string appears twice.** From the code you can get i back. The highest bit of the code is the highest bit of i. Every further bit of i is the code's bit xor the bit of i that you found before. So different numbers have different codes. There are 2^n numbers and 2^n strings of length n, so every string appears.

**The 20-second version to say to the interviewer:**

> "Line i is i xor i shifted right by one. Going from i to i + 1 changes a block of bits at the right end. Xor with the shifted copy cancels that block except for its leftmost bit, so neighbours differ in one position. And I can decode i from the top bit down, so no string repeats. With 2^n different strings I have them all."

#### Dry run

n = 3.

| i | i in binary | i >> 1 | code | Position that changed |
|---|---|---|---|---|
| 0 | 000 | 000 | 000 | |
| 1 | 001 | 000 | 001 | third |
| 2 | 010 | 001 | 011 | second |
| 3 | 011 | 001 | 010 | third |
| 4 | 100 | 010 | 110 | first |
| 5 | 101 | 010 | 111 | third |
| 6 | 110 | 011 | 101 | second |
| 7 | 111 | 011 | 100 | third |

The same list as before.

#### Java code

```java title="Approach 4: compute the i-th string directly (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < (1 << n); i++) {
            int code = i ^ (i >> 1);             // compare each bit of i with the bit to its left
            for (int bit = n - 1; bit >= 0; bit--) {
                out.append((code >> bit) & 1);
            }
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n · 2^n)**: 2^n numbers with n printed bits each, 1,048,576 bits for n = 16. The output has that size, so the order of growth cannot be improved.

#### Space complexity

**O(1) besides the output.** The collected output has (n + 1) · 2^n characters. You could write it in pieces if that mattered.

## 5. Comparison table

There is no hashing and no randomness here, so expected and worst case are the same except for the search.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search with backtracking (only for small n) | O(n · 2^n) with the lowest bit first | the same; no such bound for other orders | O(2^n), as nested calls |
| 2. Mirror the list | O(n · 2^n) | O(n · 2^n) | O(n · 2^n) |
| 3. Recursion that prints | O(n · 2^n) | O(n · 2^n) | O(n) besides the output |
| 4. Formula | O(n · 2^n) | O(n · 2^n) | O(1) besides the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search with backtracking | Needs no insight; works for other rules too | One nested call per string: stack overflow from n = 15 on in my runs | To explore small cases |
| 2. Mirror the list | Easy to find and to prove | Stores every string | If you do not remember the formula: this is a full answer here |
| 3. Recursion that prints | Stores one line only | The direction flag is easy to get wrong | When the list must not be stored and you want to show recursion |
| 4. Formula | Shortest code; any line can be computed alone | You must be able to explain it | The answer, together with its proof |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you can say why it works. If the proof does not come to you, give Approach 2. It passes all limits, and its reason fits in one sentence.

**Is it optimal?** In time, yes: the output has (n + 1) · 2^n characters, and every method has to write them.

**How to get there in the interview:** say the mirror idea first. Then say that line i has a formula. A formula without a reason looks memorised.

**When to stop:** once the list for n = 3 is checked by hand. There is nothing left to improve except the way the output is written.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n, and I loop over i from 0 while i is less than 2^n, which is `1 << n`."

> "The code is `i ^ (i >> 1)`. I keep the parentheses. Java shifts before it xors, so they aren't needed, but nobody should have to look that up."

> "I print the bits myself, from n − 1 down to 0. `Integer.toBinaryString` would drop the leading zeros."

> "Everything goes into one `StringBuilder`. For n = 16 that's 65,536 lines, and printing each line on its own would be much slower."

### Testing out loud

**Normal case, n = 3:** the codes are 000, 001, 011, 010, 110, 111, 101, 100. Eight different strings. The changed positions are third, second, third, first, third, second, third. One each time. Correct.

**Smallest input, n = 1:** i = 0 gives 0, i = 1 gives 1 xor 0 = 1. Output `0`, `1`. Correct.

**Leading zeros, n = 2:** i = 0 prints bit 1 and bit 0 of 0, which is `00`. Then `01`, `11`, `10`. Every line has two characters. Correct.

**Largest input, n = 16:** the loop runs 65,536 times. The last i is 65,535, all ones. Its code is 1 followed by fifteen 0s, which differs from the first line in one position. The numbers stay far below the `int` limit. Correct.

## 8. Time plan for the interview

This is a warm-up question. In a 45-minute interview, plan about 15 to 20 minutes for it.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Any valid list? Leading zeros? Size of n? |
| Examples | 3 min | n = 1, 2, 3 by hand, one below the other |
| Find the mirror | 3 min | Say why the fold is valid |
| Code | 3–4 min | Approach 2 or 4 |
| Trace | 2 min | n = 3 |
| Formula and proof | 4–5 min | Why one bit changes, why nothing repeats |
| The rest | about 25 min | Follow-ups, or the next problem |

**Where the time should go:** the examples. Written in a column, the list for n = 3 shows the mirror by itself.

**If you get stuck:**

1. Write the list for n = 2 in a column, and put a 0 in front of each line.
2. Ask what the next line may look like. Only the first character can change now, because the rest has been used up.
3. If the mirror does not come, describe the search from Approach 1 and say where it gets into trouble.
4. If you know the formula but not the proof, compare the codes of 3 and 4 bit by bit. The block at the right end becomes visible.

## 9. Interviewer challenges

### About correctness

#### Why does the second half have to run backwards?

**What they are testing:** whether you understand the one place where the construction could fail.

**How to reason:** look at the last line of the first half and the first line of the second half.

**What I say:** "The first half ends with 0 and the last string of the shorter list. The next line gets a 1 in front, so that already changes one position. The rest must therefore stay the same. The second half has to begin with the last string of the shorter list, so it runs backwards."

**Nuance:** if both halves run forwards, the program prints plain counting order. For n = 2 that is 00, 01, 10, 11, and the step from 01 to 10 changes two positions.

#### How do you know that the formula never prints a string twice?

**What they are testing:** the half of the proof that most people forget.

**How to reason:** if two numbers had the same code, you could not get the number back from the code. So show that you can.

**What I say:** "I can decode it. The top bit of the code is the top bit of i, because a 0 was shifted in there. Then I go down: each bit of i is the code's bit xor the next higher bit of i. So each code belongs to one i. All 2^n codes are different, and that's how many strings there are."

**Nuance:** "neighbours differ in one bit" is not enough on its own. The list 00, 01, 00, 10 fulfils that too, but 00 appears twice.

### About the code

#### Your first program is also O(n · 2^n). Why don't you use it?

**What they are testing:** whether you count the call stack, and whether you know what your bound rests on.

**How to reason:** count the nested calls, and ask what the time bound depends on.

**What I say:** "It makes one nested call per string, so 65,536 of them for n = 16. That overflowed the call stack in my test. And its running time is only good because of the order in which it tries the bits. The mirror idea gives me the list without a search."

**Nuance:** you could turn it into a loop, because with the lowest bit first it never has to go back. But to rely on that, you need a proof. That proof is the mirror idea again.

#### Why not store the strings as numbers in Approach 2?

**What they are testing:** whether you see what a representation costs.

**How to reason:** compare one `String` object per line with one `int` per line.

**What I say:** "I could. Then putting a 1 in front means adding 2^length, and the list is an `int` array of 65,536 entries. I only turn numbers into characters when I print. It saves memory and many short-lived strings. For n = 16, both are fine."

**Nuance:** with numbers, the print loop has to add the leading zeros. With strings they come for free.

## 10. Follow-up questions the interviewer might ask

**"Which position changes in step i?"**
The position of the lowest 1 in i, for i = 1, 2, 3, … In Java that is `Integer.numberOfTrailingZeros(i)`, counted from the right. For n = 3 the steps give 0, 1, 0, 2, 0, 1, 0. O(1) time and memory per step. With this you can update a running value instead of computing each string anew.

**"I give you a string. At which line does it stand?"**
Decode it: go from the highest bit to the lowest, and set each bit of i to the string's bit xor the bit of i above it. For `111` that gives 1, then 1 xor 1 = 0, then 1 xor 0 = 1, so i = 5. O(n) time, O(1) memory.

**"The last string must also be a neighbour of the first."**
It already is. The last i is 2^n − 1, and its code is 1 followed by zeros. The first line is all zeros. Same cost.

**"Print every subset of n items so that each step adds or removes one item."**
Read each string as a subset: position j says whether item j is in it. One changed bit is one item added or removed. O(2^n) steps, and O(1) work per step if you use the changing position from above.

**"Start the list at a given string s."**
Xor every string with s. Neighbours still differ in the same position, because xor with a fixed value changes both in the same places. The strings are still all different. O(n · 2^n) time, O(1) extra memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting upwards and hoping.** `01` to `10` changes two positions. Check n = 2 before you code.
- **Proving only one rule.** You must show that neighbours differ in one position, and also that all strings appear.
- **Thinking that the walk can never get stuck.** For n = 3, the walk 000, 001, 011, 111, 110, 010 has no way on, and two strings are missing.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Not turning the second half around
> With both loops running forwards, n = 2 prints `00 01 10 11`: plain counting order. The same happens in Approach 3 if the method ignores its flag.

> [!MISTAKE] Printing without leading zeros
> `Integer.toBinaryString(code)` prints `0 1 11 10` for n = 2. The first two lines have the wrong length.

- **Shifting to the left** (`i ^ (i << 1)`): n = 2 gives `00 11 10 01`. The first step changes two positions.
- **Passing the flag on** in Approach 3 (first call with `backwards`, second with `!backwards`): n = 3 gives `000 001 011 010 111 110 100 101`. The step from 010 to 111 changes two positions. For n = 2 the result is still right, so test n = 3.
- **Stopping the loop at `(1 << n) - 1`:** the last string is missing. n = 2 prints only three lines.
- **Not marking 00…0 as used** in the search: n = 2 gives `00 01 00 10`.

## 12. Pattern recognition

**The pattern:** build the answer for n from the answer for n − 1. Here: two copies, one of them mirrored. When the structure is that regular, look at the index in binary, because each bit of the index is one choice "first half or second half".

**Signals in the problem statement:**

- All 2^n strings or subsets, in a special order.
- "Differ in exactly one bit": think of xor, and of flipping one bit at a time.
- "Any valid solution": you may choose the most regular one.

**Related problems in this list:**

- [[cses-bit-strings|Bit Strings]]: counts the same strings; the number doubles with each character.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: also "the smaller answer twice, with one step in between". The disk that moves in step i follows the same rule as the changing position here.
- [[nc-subsets|Subsets]]: all 2^n choices, without a rule for the order.
- [[nc-counting-bits|Counting Bits]]: also uses the link between i and i shifted by one.

**Takeaway:** if the first half of the answer is the smaller answer, look at the point where the halves meet. It tells you how the second half must begin.

## 13. 60-second revision card

**Key insight:** the list for n is the list for n − 1 with 0 in front, followed by the same list backwards with 1 in front. Line i of the result is `i ^ (i >> 1)`.

**Invariant:** at the fold, the same shorter string stands on both sides, so only the new character differs.

**Complexity:** O(n · 2^n) time, which is the size of the output. O(1) extra memory with the formula.

**Code skeleton:**

```java title="Gray code in one loop"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < (1 << n); i++) {
            int code = i ^ (i >> 1);
            for (int bit = n - 1; bit >= 0; bit--) out.append((code >> bit) & 1);
            out.append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- The second half runs backwards.
- Print all n characters, leading zeros included.
- The loop has 2^n rounds: `i < (1 << n)`.
- Test n = 3, because some mistakes do not show for n = 2.

**What to say in one breath:** "I take the list for n − 1 with a 0 in front, then the same list backwards with a 1 in front. At the fold only the new character changes. Line i of that list is i xor i shifted right by one: adding 1 changes a block at the right end, and the xor leaves one bit of it. Decoding from the top bit shows that no string repeats. The time is the size of the output."
