---
problemId: cses-de-bruijn-sequence
title: De Bruijn Sequence
source: cses
sourceUrl: https://cses.fi/problemset/task/1692
difficulty: hard
patterns: [graphs, euler-circuit, de-bruijn-graph, bit-manipulation, greedy]
relatedLessons: [a8-euler-path, a8-graph-representation, a5-stack, a1-recursion]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You are given a number n. There are 2^n different strings of n bits. Build one bit string that contains all of them as substrings, and make it as short as possible. A substring is a piece of neighbouring characters. The pieces may overlap.

If several shortest strings exist, any of them is accepted.

**Example 1** (the CSES example)

- Input: `2`
- Output: `00110`
- Why: the substrings of length 2 are 00, 01, 11 and 10. These are all four, and no string with 4 characters contains them all.

**Example 2** (an extra example)

- Input: `3`
- Output: `0001011100`
- Why: the substrings of length 3 are 000, 001, 010, 101, 011, 111, 110 and 100. These are all eight. `0001110100` is right too.

**What the problem statement guarantees**

- 1 ≤ n ≤ 15.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The input is a single number, and the program is short. The question is how to be sure that you never get stuck.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Find the shortest string for n = 2 on paper. Then try n = 3.
3. How long must the string be at least, for any n? Look at how many substrings of length n fit into a string of length L.
4. Build a string for n = 3 bit by bit, without repeating a substring. Can you get stuck before all eight have appeared?
5. Write a solution that works for n = 15, and a small check that counts the different substrings.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A string of length L has L − n + 1 substrings of length n. If the string is as short as possible, can one of them appear twice?

> [!HINT] Hint 2: the kind of tool you need
> When you append a bit, only the last n − 1 bits matter for the next substring. Draw a point for each string of n − 1 bits. Each string of n bits is then an arrow from one point to another. You need a walk that uses each *arrow* once.

> [!HINT] Hint 3: almost the whole plan
> Each point has two arrows out and two arrows in, so a round trip through all arrows exists. Find it with a stack, starting at the point with only zeros: take an unused arrow if there is one, otherwise go one step back and write down the last bit of the arrow. The bits come out in reverse order. Put n − 1 zeros in front.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives `01` or `10`, not `00`
- [ ] n = 2 gives a string of length 5, and n = 3 one of length 10
- [ ] For n = 3, I counted the different substrings, and there are 8
- [ ] n = 15 gives 32,782 characters within a second and without a crash
- [ ] I can say why the method never gets stuck too early

## 3. Interview script: understand the problem (≈4 min)

**Me:** For n = 2 I need 00, 01, 10 and 11 in one string. They may overlap?

**Interviewer:** Yes. Otherwise it would be easy to write them one after the other.

**Me:** In `00110`, I see 00, then 01, then 11, then 10. Each new character finishes one new substring. I'll call such a piece of n characters a **window**. How do I know that 5 is the shortest length?

**Interviewer:** You tell me.

**Me:** A string of length L has L − n + 1 windows. I need 2^n different ones, so L is at least 2^n + n − 1. For n = 2 that's 5, and the example reaches it. So for n = 2 it's the best. For larger n, I don't know yet if this length can be reached.

**Interviewer:** Assume that you have to find out.

**Me:** Then there is a nice consequence. If a string has exactly this length, no window appears twice. Each one appears exactly once. Let me try n = 3 by hand.

```text
0 0 0 1 0 1 1 1 0 0
└─000
  └─001
    └─010
      └─101
        └─011
          └─111
            └─110
              └─100       8 windows, all different
```

**Me:** Two neighbouring windows share n − 1 bits. So after 101, only 010 or 011 can come. I can't jump to any window I like.

**Interviewer:** What is the largest n?

**Me:** 15, so the string has 32,768 + 14 = 32,782 characters. The output is small. The difficulty is the search, not the size.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 15 | The answer has at most 32,782 characters. A method with a few steps per character is fast enough. |
| All 2^n strings must appear | There are up to 32,768 windows. A window fits into an `int`, and I can use it as an array index. |
| Minimum length | It is at least 2^n + n − 1, and then each window appears once. |
| Any shortest string is accepted | I can choose where to start, for example with n zeros. |
| Time limit 1 s | Trying all strings of the right length is impossible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Windows may overlap | Each new character can finish a new window. |
| Reaching the length 2^n + n − 1 is not promised | I need an argument that it always works. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The string is not circular | The windows must appear in the printed line, without going from its end back to its beginning. So the last n − 1 characters have to be printed too. |
| The output is one line without spaces | The example shows it. |

### Edge cases I will keep in mind

- n = 1: the windows are single characters. Two neighbouring windows share nothing.
- n = 2: the example.
- n = 3: the first size at which a careless order gets stuck or comes out wrong.
- n = 15: the largest input. A recursion with one call per window would be 32,768 calls deep.

## 4. Think out loud: from first idea to best solution

> "I can test all strings by length. That works up to n = 4. The lower bound tells me that no window may repeat, so I can build the string bit by bit and go back at dead ends. This is a walk that visits each window once, and for such walks I know no simple rule in general. But I can try a fixed preference: take a 1 whenever it gives a new window. That never gets stuck too early, and I can prove it. Then I change the picture: the windows are the *arrows* and not the points. Then it's a round trip through all arrows, and for that there's a simple rule and a standard method."

Such a string is called a **De Bruijn sequence**.

I store a window as a number with n bits. Appending a bit b to the window w means: shift w to the left, drop the bit that is now too far left, and put b at the end. In Java:

- `w << 1` shifts all bits one place to the left.
- `| b` puts the new bit into the free last place.
- `& mask`, with n ones in `mask`, keeps only the last n bits.

| n = 3 | bits | number |
|---|---|---|
| window w | `101` | 5 |
| `w << 1` | `1010` | 10 |
| `w << 1 \| 1` | `1011` | 11 |
| `(w << 1 \| 1) & 7` | `011` | 3 |

### Approach 1: Try all strings, shortest first (too slow)

#### What I say out loud

> "I go through the lengths n, n + 1, n + 2, and so on. For each length, I try every bit string and collect its windows. The first string with all 2^n windows is the answer. Since shorter strings were tried before, it is the shortest."

#### Intuition

This is the definition of the problem as a program. It doesn't need the lower bound. In fact, it can confirm it for small n.

```text
n = 2     length 2:   00 01 10 11             at most 1 window
          length 3:   000 ... 111             at most 2 windows
          length 4:   0000 ... 1111           at most 3 windows
          length 5:   00000 ... 00110         4 windows: found
```

Notice that all work before length 5 is wasted. A string of length 4 has only three windows, so it can't contain four different ones.

#### Algorithm

1. For each length from n upwards, and for each number `bits` from 0 to 2^length − 1:
2. Read `bits` as a string of this length. Look at each window, mark it as seen, and count the different ones.
3. If there are 2^n different windows, print the string and stop.

#### Why it is correct

Every bit string is tried, ordered by length. So the first one that fits has the smallest possible length. The program ends, because a string with all windows exists: for example, all 2^n strings written one after the other.

#### Dry run

n = 2.

| Length | Strings tried | Most windows possible | Result |
|---|---|---|---|
| 2 | 4 | 1 | none |
| 3 | 8 | 2 | none |
| 4 | 16 | 3 | none |
| 5 | 7, from `00000` to `00110` | 4 | `00110` has 00, 01, 11, 10 |

It tried 35 strings and prints `00110`.

#### Java code

```java title="Approach 1: try all strings, shortest first (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        for (int length = n; ; length++) {                  // shortest strings first
            for (long bits = 0; bits < 1L << length; bits++) {
                if (hasAll(bits, length, n)) {
                    System.out.println(text(bits, length));
                    return;
                }
            }
        }
    }

    /** Do the lowest `length` bits, read as a string, contain every string of n bits? */
    static boolean hasAll(long bits, int length, int n) {
        int mask = (1 << n) - 1, different = 0;
        boolean[] seen = new boolean[1 << n];
        for (int shift = length - n; shift >= 0; shift--) {
            int window = (int) (bits >> shift) & mask;      // n neighbouring bits
            if (!seen[window]) different++;
            seen[window] = true;
        }
        return different == 1 << n;
    }

    static String text(long bits, int length) {
        StringBuilder out = new StringBuilder();
        for (int i = length - 1; i >= 0; i--) out.append(bits >> i & 1);
        return out.toString();
    }
}
```

#### Time complexity

**Roughly 2^(2^n + n) strings** in the worst case, and each test looks at up to 2^n windows. This is an exponential of an exponential.

I counted the strings: 35 for n = 2, 1,109 for n = 3, and 544,105 for n = 4. For n = 5, the answer has 36 characters. All shorter strings come first, and there are about 2^36 ≈ 6.9 · 10^10 of them. At a rough 10^8 simple steps per second, that takes more than ten minutes, and n = 6 is out of reach.

#### Space complexity

**O(2^n)** for the array `seen` of the current test.

#### The bridge to the next approach

> "I waste time on strings that can't work. The length must be at least 2^n + n − 1, because each window needs its own position. And if that length is enough, no window may appear twice. So as soon as a string repeats a window, I can give up on all its continuations. I build it bit by bit, and check after each bit whether the new window is really new."

### Approach 2: Build bit by bit, never repeat a window (works for small n, no guarantee)

#### What I say out loud

> "I start with a window and append a bit. If the new window has been seen, this bit is not allowed. If neither bit is allowed and windows are still missing, I'm at a dead end: I take the last bit back and try the other one. When all 2^n windows are there, the string has the minimum length."

#### Intuition

This is backtracking. Think of each window as a point, with an arrow to the two windows that can follow. I look for a walk that visits each *point* exactly once. That is called a **Hamiltonian path**.

```mermaid title="n = 3, order 0 before 1: the dead ends"
flowchart TD
    A["00010"] -->|0| B["000100: stuck, 4 of 8"]
    A -->|1| C["0001011"]
    C -->|0| D["00010110"]
    D -->|0| E["000101100: stuck, 7 of 8"]
    C -->|1| F["00010111"]
    F --> G["0001011100: all 8"]
```

Notice the first dead end. The last window is 100, and its two followers, 000 and 001, are used. But 101, 011, 111 and 110 are still missing.

#### Algorithm

1. For each start window: write down its n bits and mark it as seen.
2. `extend(window, found)`: if `found` is 2^n, we are done.
3. Otherwise try the bits 0 and 1. If the new window has not been seen, mark it, append the bit, and call `extend` for it. If that fails, undo both.
4. If neither bit works, report a dead end.

#### Why it is correct

A string that contains `found` different windows, one per position, has the length `found` + n − 1. So a complete string has 2^n + n − 1 characters, and no shorter one is possible. The program tries every string without a repeated window. If one is complete, it is found. That there always is one is shown by the next two approaches.

#### Dry run

n = 3, start window 000.

| Call | String | Windows | What happens |
|---|---|---|---|
| 1 | `000` | 1 | 0 would repeat 000, so 1 |
| 2 | `0001` | 2 | 0 |
| 3 | `00010` | 3 | 0 |
| 4 | `000100` | 4 | stuck: 000 and 001 are used, take one bit back |
| 5 | `000101` | 4 | 010 is used, so 1 |
| 6 | `0001011` | 5 | 0 |
| 7, 8 | `000101100` | 7 | stuck, 111 is missing: take two bits back |
| 9 | `00010111` | 6 | 111 is used, so 0 |
| 10 | `000101110` | 7 | 0 |
| 11 | `0001011100` | 8 | complete |

It prints `0001011100` after 11 calls.

#### Java code

```java title="Approach 2: build bit by bit, never repeat a window (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int mask;
    static boolean[] seen;
    static StringBuilder text;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        mask = (1 << n) - 1;
        for (int start = 0; start <= mask; start++) {
            seen = new boolean[1 << n];
            seen[start] = true;
            text = new StringBuilder();
            for (int i = n - 1; i >= 0; i--) text.append(start >> i & 1);
            if (extend(start, 1)) break;
        }
        System.out.println(text);
    }

    /** text ends with `window` and contains `found` different windows. Can it be completed? */
    static boolean extend(int window, int found) {
        if (found == mask + 1) return true;
        for (int bit = 0; bit <= 1; bit++) {
            int to = (window << 1 | bit) & mask;            // drop the first bit, append the new one
            if (seen[to]) continue;
            seen[to] = true;
            text.append(bit);
            if (extend(to, found + 1)) return true;
            text.setLength(text.length() - 1);              // dead end: take the bit back
            seen[to] = false;
        }
        return false;
    }
}
```

#### Time complexity

**No good bound that I can prove.** A search for a Hamiltonian path can take exponential time in general.

For these inputs it is much better than that. I counted 22 calls for n = 4, 284 for n = 8, 4,162 for n = 12 and 32,873 for n = 15. That is only a little more than 2^n. But counting 15 cases is not a reason why it works, and in an interview I would have to say so.

#### Space complexity

**O(2^n)**: the marks, the string, and a recursion that is 2^n calls deep. This is a real limit. On my computer, with JDK 17 and default settings, n = 13 worked, and n = 14 and n = 15 ended with a `StackOverflowError`. To count the calls above, I gave the program a larger stack.

#### The bridge to the next approach

> "There are few dead ends. Which choices lead to them? In the example, both times the 0 was wrong and the 1 was right. After zeros, I return too early to the windows near 000, where I started. What if I try the 1 first? I change the order in the loop and count: exactly 2^n calls for each n that I try, so not a single step back. If that's always true, I need no recursion and no undoing. But I have to prove it."

### Approach 3: Always prefer a 1

#### What I say out loud

> "I start with n zeros. In each step, I append a 1 if that gives a new window. If not, I append a 0 if that gives a new window. If neither is possible, I stop. The claim is that all windows are there when I stop."

#### Intuition

This is a **greedy** method: it follows a fixed rule and never changes a decision. The rule moves away from the start window 00…0 as long as possible. The windows that lead back to the start are used last.

```text
n = 3          window   1 possible?          string
start          000                           000
               001      yes                  0001
               011      yes                  00011
               111      yes                  000111
               110      no, 111 is used      0001110
               101      yes                  00011101
               010      no, 011 is used      000111010
               100      no, 101 is used      0001110100
stop: 001 and 000 are both used
```

Notice that the last window is 100, a 1 followed by zeros. The proof shows that it always ends there.

#### Algorithm

1. The string is n zeros. Mark the window 00…0 as seen.
2. Compute the window for an appended 1. If it has been seen, compute the one for a 0.
3. If that has been seen too, print the string. Otherwise mark it, append the bit, and go on with step 2.

#### Why it is correct

No window is repeated, so the string has the minimum length if all windows are there. For n = 1, the string is `01`, which is right. Let n be at least 2. I write u for a string of n − 1 bits. Two windows can come *before* a window that starts with u, namely 0u and 1u. Two windows can come *after* one that ends with u, namely u0 and u1.

**Step 1: it stops at 10…0.** Suppose that it stops at a window that ends with u. Then u0 and u1 have both been seen. If u is not 0…0, neither of them is the start window. So each was entered from a window that ends with u. These were two different windows, since each window is left only once, and the last window is a third one. But only 0u and 1u end with u. So u must be 0…0. The last window is then 0…0 or 10…0. It can't be the start window 0…0, because the walk leaves it and never returns to it. So it is 10…0.

**Step 2: nothing is missing.** Suppose that the window w is missing, and let u be its last n − 1 bits.

- If u is not 0…0: only one of 0u and 1u can have been seen, so at most one of u0 and u1 was entered. The rule takes u1 first. So u0 is missing.
- I repeat this with u0 in place of w. Each time, one more 0 moves in from the right. After some steps, a window of the form x0…0 is missing.
- But 0…0 is the start, and 10…0 is the end. Both have been seen. That is a contradiction.

So all 2^n windows appear.

#### Dry run

n = 3.

| Window | 1 gives | 0 gives | Appended | String |
|---|---|---|---|---|
| 000 | 001, new | | 1 | `0001` |
| 001 | 011, new | | 1 | `00011` |
| 011 | 111, new | | 1 | `000111` |
| 111 | 111, used | 110, new | 0 | `0001110` |
| 110 | 101, new | | 1 | `00011101` |
| 101 | 011, used | 010, new | 0 | `000111010` |
| 010 | 101, used | 100, new | 0 | `0001110100` |
| 100 | 001, used | 000, used | stop | |

It prints `0001110100`: 10 characters, 8 different windows.

#### Java code

```java title="Approach 3: always prefer a 1"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int mask = (1 << n) - 1, window = 0;
        boolean[] seen = new boolean[1 << n];
        seen[0] = true;
        StringBuilder text = new StringBuilder("0".repeat(n));
        while (true) {
            int bit = 1, to = (window << 1 | 1) & mask;     // a 1 if that gives a new window
            if (seen[to]) {
                bit = 0;
                to = window << 1 & mask;                    // else a 0
            }
            if (seen[to]) break;                            // neither: the string is complete
            seen[to] = true;
            text.append(bit);
            window = to;
        }
        System.out.println(text);
    }
}
```

#### Time complexity

**O(2^n)** for n ≥ 1. Each round of the loop marks a new window, except for the last round. Each round takes a few steps. For n = 15, that is 32,768 rounds, far less than a second at a rough 10^8 steps per second. Since the output has 2^n + n − 1 characters, no method can be faster in order of growth.

#### Space complexity

**O(2^n)**: one mark per window, and the string itself.

#### The bridge to the next approach

> "This is short and fast. My problem with it is the explanation. I found the rule by trying, and the proof is made for this one rule. If I had preferred the 0, it would have failed: for n = 3, it stops with `000100`. I want a view in which it's *expected* that a solution exists. In Approach 2, the windows were points, and visiting each point once is hard in general. What if the windows are the arrows? Using each arrow once is a question with a simple test: as many arrows in as out."

### Approach 4: A round trip through all arrows (recommended)

#### What I say out loud

> "My points are the strings of n − 1 bits. A window is an arrow: it leads from its first n − 1 bits to its last n − 1 bits. Each point has two arrows out, for 0 and 1, and two arrows in. So there's a round trip that uses each arrow once, and Hierholzer's algorithm finds it with a stack. The last bits of the arrows, in the order of the trip, are the answer, after n − 1 zeros for the start."

#### Intuition

When I append a bit, I only need to know the last n − 1 bits. So these are the state, the point where I stand. The bit chooses the arrow, and point and bit together are the window.

```mermaid title="n = 3: four points, and each of the eight arrows is a window"
flowchart LR
    A["00"] -->|"000"| A
    A -->|"001"| B["01"]
    B -->|"010"| C["10"]
    B -->|"011"| D["11"]
    C -->|"100"| A
    C -->|"101"| B
    D -->|"110"| C
    D -->|"111"| D
```

Notice the point 01. The arrows 001 and 101 arrive, and 010 and 011 leave. The number of arrows in and out is 2 at each point, also at 00 and 11, whose arrows to themselves count once in and once out.

**Why was the first view the wrong one?** Compare the two questions for n = 3:

| | Approach 2 | Approach 4 |
|---|---|---|
| Points | 8 windows | 4 strings of 2 bits |
| Arrows | "can follow" | 8 windows |
| Wanted | visit each *point* once (Hamiltonian) | use each *arrow* once (Eulerian) |
| When is it possible? | no simple test in general | equal numbers in and out, all in one piece |

It is the same string in both cases. Only the picture differs, and the second one comes with a theorem.

#### Algorithm

1. A point is a number from 0 to 2^(n − 1) − 1. `nextBit[v]` is the next unused bit of point v: 0, then 1, then 2 for "none left".
2. The stack holds arrows, each as its window of n bits. Start with a 0 at the bottom. It stands for "I am at the point 0…0" and is not a real arrow.
3. Look at the top arrow. Its last n − 1 bits are the point where I stand.
   - If the point has an unused bit, push the window made of the point and this bit.
   - Otherwise, pop the arrow. If it isn't the bottom one, append its last bit to `bits`.
4. Print n − 1 zeros, and then `bits` in reverse.

#### Why it is correct

**A round trip through all arrows exists.** [[cses-mail-delivery|Mail Delivery]] and [[cses-teleporters-path|Teleporters Path]] prove two conditions for this: each point has as many arrows in as out, and all arrows can be reached from the start.

- Arrows out of v: append 0 or 1. Arrows into v: the bit that dropped out at the front was 0 or 1. So it is 2 and 2.
- From any point, I get to any point u: append the n − 1 bits of u one after the other.

**The stack finds it.** With equal counts, a walk can only get stuck where it started. When a point has no unused arrow, the arrow that led to it is final and is written down. If the point below still has an unused arrow, a detour from there comes back to it and is put in at this place. So the arrows come out from the last one to the first one, and that's why the bits are reversed.

**The string contains each window once.** Start with 0…0, which has n − 1 zeros. After each arrow of the trip, append its last bit. Then the last n − 1 characters are always the point where I stand. So the last n characters are the point before and the new bit, which is exactly the window of this arrow. The trip has 2^n arrows, all different. So all windows appear, and the length is n − 1 + 2^n, the lower bound.

**The 20-second version to say to the interviewer:**

> "The next window depends only on the last n − 1 bits. So I make these strings the nodes of a graph, and each window of n bits is an edge. Every node has two edges in and two out, and everything is connected. So there's an Euler circuit, and it uses every window exactly once. I find it with Hierholzer's algorithm in 2^n steps, and read off one bit per edge."

#### Dry run

n = 3. The bottom of the stack, the start, is written as `·`.

| Point at the top | Unused bit | Action | Stack of windows | `bits` |
|---|---|---|---|---|
| 00 | 0 | push 000 | `· 000` | |
| 00 | 1 | push 001 | `· 000 001` | |
| 01 | 0 | push 010 | `· 000 001 010` | |
| 10 | 0 | push 100 | `· 000 001 010 100` | |
| 00 | none | pop 100 | `· 000 001 010` | `0` |
| 10 | 1 | push 101 | `· 000 001 010 101` | `0` |
| 01 | 1 | push 011 | `· 000 001 010 101 011` | `0` |
| 11 | 0 | push 110 | `· 000 001 010 101 011 110` | `0` |
| 10 | none | pop 110 | `· 000 001 010 101 011` | `00` |
| 11 | 1 | push 111 | `· 000 001 010 101 011 111` | `00` |
| 11 | none | pop 111 | `· 000 001 010 101 011` | `001` |
| 11, 01, 10, 01, 00 | none | pop 011, 101, 010, 001, 000 | `·` | `00111010` |
| 00 | none | pop the start | empty | `00111010` |

The reversed bits are `01011100`. With two zeros in front: `0001011100`.

Notice the fifth line. The walk came back to 00 too early, with four windows missing. In Approach 2, this was a dead end. Here, 100 is written down as the last arrow of the trip, and the rest is inserted before it.

#### Java code

```java title="Approach 4: a round trip through all arrows (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int nodes = 1 << (n - 1), mask = nodes - 1;         // a node = n - 1 bits
        int[] nextBit = new int[nodes];                     // the next unused arrow of a node: 0, 1, or 2 = none left
        int[] stack = new int[2 * nodes + 1];               // arrows, each stored as its window of n bits
        StringBuilder bits = new StringBuilder();
        int size = 1;                                       // stack[0] = 0 stands for the start at node 0
        while (size > 0) {
            int node = stack[size - 1] & mask;              // an arrow leads to its last n - 1 bits
            if (nextBit[node] < 2) {
                stack[size++] = node << 1 | nextBit[node]++;
            } else {
                size--;                                     // stuck: this arrow is finished
                if (size > 0) bits.append(stack[size] & 1);
            }
        }
        System.out.println("0".repeat(n - 1) + bits.reverse());
    }
}
```

#### Time complexity

**O(2^n)** for n ≥ 1. Each of the 2^n arrows is pushed once and popped once. For n = 15, the loop has 65,537 rounds, which is tiny compared with a rough 10^8 simple steps per second. The output alone has 2^n + n − 1 characters, so this is optimal in order of growth.

#### Space complexity

**O(2^n)**: `nextBit` has 2^(n − 1) places, the stack 2^n + 1, and `bits` 2^n characters. The arrows are never stored as a list. They are computed from the point and the bit.

### Alternative: Compute the next bit from the last n bits only

#### What I say out loud

> "Suppose n is larger and I can't store a mark for each window. Then I want a rule that needs only the current window. I start with a simple rule: put the bit that drops out at the front back in at the end. That gives small circles of windows. At certain windows I flip the bit instead, and each flip joins two circles into one."

#### Intuition

If the dropped bit is appended again, the window is rotated: 001 → 010 → 100 → 001. So all windows fall into circles of rotations.

```text
n = 3, only rotating:

  (000)      (001 010 100)      (011 110 101)      (111)

flip after 000 and 100:   joins (000) and (001 ...)
flip after 001 and 101:   joins (001 ...) and (011 ...)
flip after 011 and 111:   joins (011 ...) and (111)
```

Notice what a flip does. Without it, 000 → 000 and 100 → 001. With it, 000 → 001 and 100 → 000. The two circles have exchanged their followers, and now they are one circle.

Which windows flip? Let r be the last n − 1 bits of the window. Flip if the string r1 is the **smallest of its own rotations**, compared as numbers. This gives each circle, except for (0…0), exactly one connection to a circle with fewer ones.

#### Algorithm

1. Print n zeros. The window is 0.
2. Repeat 2^n − 1 times: let `first` be the first bit of the window, and `rest` the other bits.
3. If `rest` followed by 1 is not larger than any of its rotations, the new bit is 1 − `first`. Otherwise it is `first`.
4. Print the bit and move the window on.

#### Why it is correct

With the pure rotation rule, each window has exactly one follower and one predecessor. So the windows form circles.

Take a string r of n − 1 bits. The windows 0r and 1r are followed by r0 and r1 under the rotation rule. If both flip, they are followed by r1 and r0. So a flip exchanges the followers of two windows. If the two were in different circles, the result is one circle.

**Each flip joins two different circles.** The rule flips for r exactly if r1 is the smallest rotation in its circle. The other circle contains r0, which has one 1 less.

**All circles get joined.** Take any circle except (0…0), and its smallest rotation. It ends with 1: if it ended with 0, moving this 0 to the front would give a smaller number. So it has the form r1, and there is a flip that connects this circle to one with fewer ones. From there, another flip leads on, until the circle (0…0) is reached. So everything is connected. And each circle except (0…0) has exactly one smallest rotation, so there is one flip fewer than there are circles. That is exactly the number needed to join them one after the other, and no flip ever cuts a circle apart again.

The result is one circle through all 2^n windows. The program starts at 0…0 and follows it for 2^n − 1 steps.

#### Dry run

n = 3.

| Window | Dropped bit | `rest` + 1 | Smallest rotation? | New bit | New window |
|---|---|---|---|---|---|
| 000 | 0 | 001 | yes | 1 | 001 |
| 001 | 0 | 011 | yes | 1 | 011 |
| 011 | 0 | 111 | yes | 1 | 111 |
| 111 | 1 | 111 | yes | 0 | 110 |
| 110 | 1 | 101 | no, 011 is smaller | 1 | 101 |
| 101 | 1 | 011 | yes | 0 | 010 |
| 010 | 0 | 101 | no, 011 is smaller | 0 | 100 |

After the three zeros come the bits 1, 1, 1, 0, 1, 0, 0. It prints `0001110100`.

#### Java code

```java title="Alternative: compute the next bit from the last n bits only"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int mask = (1 << n) - 1, window = 0;
        StringBuilder out = new StringBuilder("0".repeat(n));
        for (int i = 1; i <= mask; i++) {
            int first = window >> (n - 1);                  // the bit that drops out
            int rest = window << 1 & mask;                  // the other n - 1 bits, with a 0 behind them
            int bit = isSmallestRotation(rest | 1, n) ? 1 - first : first;
            window = rest | bit;
            out.append(bit);
        }
        System.out.println(out);
    }

    /** Is x, read as n bits, not larger than any of its rotations? */
    static boolean isSmallestRotation(int x, int n) {
        int mask = (1 << n) - 1, turned = x;
        for (int i = 1; i < n; i++) {
            turned = (turned << 1 & mask) | turned >> (n - 1);
            if (turned < x) return false;
        }
        return true;
    }
}
```

#### Time complexity

**O(n · 2^n).** For each of the 2^n − 1 new bits, up to n − 1 rotations are compared. For n = 15, that is less than 32,768 · 15 = 491,520 steps.

#### Space complexity

**O(1)** besides the output, as long as a window fits into an `int`. This program collects the output in a string. It could also print it piece by piece.

## 5. Comparison table

n = the length of the windows. The answer has 2^n + n − 1 characters. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try all strings | about 2^(2^n + n) strings | about 2^(2^n + n) strings | O(2^n) |
| 2. Never repeat a window | close to 2^n calls for n ≤ 15 (counted) | no good bound proved | O(2^n), calls 2^n deep |
| 3. Always prefer a 1 | O(2^n) | O(2^n) | O(2^n) |
| 4. Round trip through all arrows | O(2^n) | O(2^n) | O(2^n) |
| Alternative: next bit from n bits | O(n · 2^n) | O(n · 2^n) | O(1) besides the output |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try all strings | Proves the minimum length for tiny n | Ends at n = 4 | To test other programs |
| 2. Never repeat a window | Follows directly from the lower bound | No guarantee; the recursion is too deep for n = 14 | As a step in the derivation |
| 3. Always prefer a 1 | The shortest loop | The rule has to be known, and its proof is special | If you can also explain the proof |
| 4. Round trip | Follows from a well-known theorem; works for any alphabet | You must see that windows are arrows | The answer in an interview |
| Alternative: next bit | Almost no memory | Hardest proof; slower by a factor of up to n | For large n, if the bits are used one after the other |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The existence, the method and the length all follow from one picture. Mention Approach 3 as a short alternative. If you know its proof, it is a perfectly good answer as well.

**Is it optimal?** Yes. The string has the minimum length. And a program that prints 2^n + n − 1 characters needs at least that many steps.

**When another one is better in practice:** the alternative, if the sequence is very long and is consumed bit by bit. For n = 30, there would be about 10^9 bits. Marks for all windows would need 128 MB even with one bit per mark. The alternative needs one `int`.

**Where to stop:** after Approach 4. With n ≤ 15, saving memory brings nothing.

## 7. Interview script: code it and test it

### What I say while coding

> "`nodes` is 2^(n − 1), written as `1 << (n - 1)`. `mask` has n − 1 ones, so `& mask` gives the last n − 1 bits."

> "I don't build the graph. From a node, the two edges are `node << 1` and `node << 1 | 1`."

> "`nextBit[node]++` returns the old value and then adds one. So it gives me the bit 0 at the first visit and 1 at the second."

> "The stack stores edges, not nodes. I need the last bit of each edge for the output. For n = 1 there is only one node, and the nodes couldn't tell me which edge was used."

> "The entry at the bottom is not a real edge, so I don't print a bit for it."

> "The bits are collected from the end to the start. I reverse them once and put n − 1 zeros in front."

### Testing out loud

**A normal case, n = 3:** as in the table, `bits` is `00111010`. Reversed and with `00` in front: `0001011100`. I count the windows: 000, 001, 010, 101, 011, 111, 110, 100. All eight. Correct.

**n = 2, the example:** there are two nodes, 0 and 1. The walk pushes 00, 01, 10 and comes back to node 0, where nothing is left. It pops 10, and pushes 11 from node 1. The bits are `0110`, and reversed they are also `0110`. With one zero in front: `00110`. Correct.

**n = 1:** there is one node, and `mask` is 0. The edges are 0 and 1, both from the node to itself. The stack is `· 0 1`. The bits are `10`, and reversed `01`. No zeros are put in front, because n − 1 is 0. It prints `01`. Correct.

**n = 15:** there are 16,384 nodes and 32,768 edges. The output has 32,782 characters, and my test finds 32,768 different windows. The stack is an array, so its depth does not matter.

**Official tests:** the 12 CSES tests stored with this site are n = 1 to 12. Approaches 3 and 4 and the alternative pass all of them, and also n = 13, 14 and 15. Approach 2 passes n = 1 to 12, and I ran Approach 1 for n = 1 to 4 only. The printed strings may differ from the stored ones, so my test collects the windows.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Overlaps, the string isn't circular |
| Lower bound | 4 min | 2^n + n − 1, so no window may repeat |
| First ideas | 5 min | All strings; build with steps back |
| Change the picture | 8 min | Windows as edges, two in and two out |
| Code | 8 min | Bit operations, stack, reversed output |
| Test | 5 min | n = 1 and n = 3 by hand |
| Challenges and follow-ups | 9 min | Greedy rule, other alphabets, memory |
| Reserve | 2 min | |

**Where the time should go:** into the lower bound and the change from points to arrows. After that, the program is a known one with a few bit operations.

**If you get stuck:**

1. If you have no idea about the length, count the windows of a string with 5 characters for n = 2, and then for general L.
2. If your walk through the windows has no rule, ask: what do I need to know to choose the next bit? The answer, "the last n − 1 bits", gives you the points.
3. If the graph does not come to you, code Approach 2 with the 1 tried first. It is correct for each n where it finishes, and you can say what is still unproved.

## 9. Interviewer challenges

### About the idea

#### Why do you use strings of n − 1 bits as nodes? Strings of n bits seem more natural.

**What they are testing:** whether you can say why one model is easy and the other is hard.

**How to reason:** name the question that each model asks, and what is known about it.

**What I say:** "With n bits per node, I have to visit every *node* once. That's a Hamiltonian path, and there's no simple test for it in general. With n − 1 bits per node, each window is an edge, and I have to use every *edge* once. For that, it's enough to count edges in and out and to check that everything is connected. The first graph is harder only because I don't use its special form."

**Nuance:** these particular graphs always have a Hamiltonian path, because the Euler circuit of the smaller graph gives one. The hardness is a statement about graphs in general, not about these ones.

#### How do you know that no shorter string exists?

**What they are testing:** whether you separate "my string works" from "my string is the shortest".

**How to reason:** count positions, not characters.

**What I say:** "A string of length L has L − n + 1 positions at which a window can start. Each position holds one window. I need 2^n different ones, so L − n + 1 is at least 2^n. My string has exactly the length 2^n + n − 1, so it's as short as possible."

**Nuance:** the counting argument alone does not prove that this length can be reached. That is what the Euler circuit is for. If circular strings were allowed, the minimum would be 2^n.

### About the program

#### What happens for n = 1?

**What they are testing:** care with an edge case in which the model almost disappears.

**How to reason:** go through the values: `nodes` = 1, `mask` = 0, and two edges from the only node to itself.

**What I say:** "The only node is the empty string, stored as 0. It has two edges to itself, one for each bit. My stack stores edges, so the bits 0 and 1 are both there, and the output is `01`. No special case is needed."

**Nuance:** if the output bit is taken from the node and not from the edge, the program prints `00` for n = 1 (verified). For n = 2 it still prints `00110`, so the example would not show the mistake.

#### Could you prefer the 0 instead of the 1 in the greedy version?

**What they are testing:** whether you understand the greedy rule, or have only memorised it.

**How to reason:** the proof needs that the walk moves away from its start window. Try n = 3.

**What I say:** "Not with a start of zeros. For n = 3, it gives `000100` and is stuck, with four windows missing. The start and the preference must be opposites. By symmetry, I could start with ones and prefer the 0."

**Nuance:** in Approach 4, the order of the bits does not matter for correctness. Each order gives an Euler circuit, only a different one.

## 10. Follow-up questions the interviewer might ask

**"Use an alphabet with k letters instead of bits."**
The nodes are the k^(n − 1) strings of length n − 1, and each has k edges in and k edges out. So the same proof works, and the length is k^n + n − 1. The program needs base k instead of shifts. O(k^n) time and space. A puzzle of this kind is a door lock that opens as soon as the last n digits are right: such a string tries all codes with the fewest key presses.

**"The string is written on a ring."**
Then the windows go on over the end. Print only the 2^n bits of the trip, without the n − 1 zeros in front. Each window appears once on the ring. O(2^n) time and space.

**"How many different answers are there?"**
On a ring, there are 2^(2^(n − 1) − n) different sequences. This is a known formula, which I don't prove here. Each can be cut open at 2^n places. For n = 3, this gives 2 rings and 16 strings, and for n = 4, 16 rings and 256 strings. I confirmed 16 and 256 by trying all strings.

**"You get a window. At which position is it in your sequence?"**
Go through the sequence once and store the position of each window in an array. O(2^n) time and space for the preparation, then O(1) per question. Such sequences are used to read a position from a pattern, for example on a disc or a printed paper, by looking at only n neighbouring marks.

**"I give you a set of windows. Is there a string that contains exactly these, each once?"**
Draw only the arrows of the given windows. Now the counts can differ, so check them: at most one node with one arrow more out than in, and one with one more in than out, everything else equal, and all in one piece. This is [[cses-teleporters-path|Teleporters Path]] with a free start. O(n · w) time for w windows, if the nodes are found with a hash map (expected, assuming that hash codes spread well).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Writing the strings one after the other.** That gives n · 2^n characters, and it misses that windows can overlap.
- **Trusting n = 2.** Many wrong programs print `00110`. With only four windows, there is little that can go wrong. Test with n = 1 and n = 3.
- **Treating the string as a ring.** The 8 bits `01011100` are right on a ring. As a line, they contain only 6 of the 8 windows: 000 and 001 are missing (verified).
- **Claiming that the greedy rule works because it worked.** It needs the proof from Approach 3, and it depends on the start.

### Implementation mistakes

> [!MISTAKE] Forgetting to reverse
> The bits come out from the last arrow to the first. Without `reverse()`, n = 3 gives `0000111010` (verified). It contains 000 twice, and 100 is missing. For n = 2, the output is still right, because `0110` reads the same in both directions.

- **Stopping when the walk is stuck for the first time.** For n = 3, the walk returns to 00 after 000, 001, 010, 100. Four windows would be missing.
- **Using the wrong mask.** A node has n − 1 bits, a window has n bits. With the window mask for the nodes, the array index gets too large.
- **Forgetting brackets.** In Java, `<<` binds more strongly than `&`, and `&` more strongly than `|`. So `w << 1 | 1 & mask` applies the mask only to the 1.
- **Building the answer with `text = text + bit`.** Each step copies the whole string. For 32,768 bits, this is about 5 · 10^8 copied characters. Use a `StringBuilder`.
- **A recursive walk.** The depth is up to 2^n = 32,768 calls.

## 12. Pattern recognition

**The pattern:** a chain of overlapping pieces. Make the *overlaps* the nodes and the *pieces* the edges. Then "use each piece once" is an Euler path.

**Signals in the problem statement:**

- All strings, codes or combinations must appear, in as little space as possible.
- Neighbouring pieces overlap in all but one character.
- A walk that visits each node once looks necessary, but the nodes have a regular form.
- The answer is a construction, and any valid one is accepted.

**Related problems in this list:**

- [[cses-mail-delivery|Mail Delivery]]: Hierholzer's algorithm from the beginning, for two-way streets.
- [[cses-teleporters-path|Teleporters Path]]: the version for arrows, with a given start and end.
- [[nc-reconstruct-itinerary|Reconstruct Itinerary]]: tickets as edges, in the smallest order.
- [[cses-gray-code|Gray Code]]: all bit strings in an order where neighbours differ in one bit.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: what it costs if you really have to visit each node once.

**Takeaway:** if "visit each node once" looks hopeless, check whether the things to visit can be the edges of a smaller graph.

## 13. 60-second revision card

**Key insight:** a string of length 2^n + n − 1 has room for each window exactly once. The strings of n − 1 bits are nodes, the windows are edges. Every node has two edges in and two out, so an Euler circuit exists.

**Invariant:** the last n − 1 bits of the arrow at the top of the stack are the node where the walk stands. An arrow is written down only when its end node has no unused edge.

**Complexity:** O(2^n) time and space. That is optimal in time, because the output has that length.

**Code skeleton:**

```java title="De Bruijn Sequence with a stack of windows"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int nodes = 1 << (n - 1), size = 1;
        int[] nextBit = new int[nodes], stack = new int[2 * nodes + 1];
        StringBuilder bits = new StringBuilder();
        while (size > 0) {
            int node = stack[size - 1] & (nodes - 1);
            if (nextBit[node] < 2) stack[size++] = node << 1 | nextBit[node]++;
            else if (--size > 0) bits.append(stack[size] & 1);
        }
        System.out.println("0".repeat(n - 1) + bits.reverse());
    }
}
```

**Main traps:**

- Put n − 1 zeros in front, and reverse the bits.
- Take the output bit from the edge, not from the node (n = 1).
- Don't stop when the walk is stuck for the first time.
- No recursion: the walk has 2^n steps.

**What to say in one breath:** "There are 2^n windows, so the length is at least 2^n + n − 1. I take the strings of n − 1 bits as nodes and the windows as edges. Each node has two in and two out, so there's an Euler circuit. I find it with a stack, write down the last bit of each edge when it is popped, reverse, and put n − 1 zeros in front."
