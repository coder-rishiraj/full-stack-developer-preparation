---
problemId: cses-empty-string
title: Empty String
source: cses
sourceUrl: https://cses.fi/problemset/task/1080
difficulty: hard
patterns: [counting, partition-dp, dp, memoization]
relatedLessons: [a11-partition-dp, a11-memoization, a11-tabulation, a5-parentheses, a1-recursion]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a string of lowercase letters. In one turn you may remove two characters that are next to each other and equal. The rest of the string closes up. You want to continue until nothing is left. Count in how many ways this can be done, and print the count modulo 10^9 + 7. Two ways are different if they differ in some turn, so the order of the turns matters.

**Example 1** (the CSES example)

- Input: `aabccb`
- Output: `3`
- Why: there are three possible turns: remove `aa`, remove `cc`, remove `bb`. The two b's only meet after `cc` is gone. So `cc` comes before `bb`, and `aa` can come first, second or third.

**Example 2** (an extra example)

- Input: `aaaa`
- Output: `3`
- Why: the first turn can remove the characters 1 and 2, or 2 and 3, or 3 and 4. All three leave `aa`, but they count as three different ways.

**What the problem statement guarantees**

- 1 ≤ n ≤ 500, where n is the length of the string.
- All characters are between a and z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short, but two different things have to be counted at once. Most wrong solutions count only one of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write down all ways for `aabb`, `aabbcc`, `aaaa` and `aabccb`.
3. Take the first character. Which characters can it be removed with?
4. Say a first solution that is slow but surely right. How much work is it for a string of 20 equal letters?
5. Write a solution that can handle 500 characters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The first character has to disappear together with some other character. Everything between these two must be gone by then. What does that say about the number of characters between them?

> [!HINT] Hint 2: the kind of tool you need
> Fix the partner of the first character. The string falls into an inner part and a part behind the partner. They are smaller questions of the same kind, and each of them is a piece of the original string. There are only about n²/2 pieces, so solve each one once. Then ask: in how many ways can the turns of two separate parts be mixed?

> [!HINT] Hint 3: almost the whole plan
> For a piece with p turns in total, try each equal character at an odd distance as the partner. Let q be the number of turns in the part behind the partner. Multiply the ways of the inner part, the ways of the part behind, and the number of ways to choose q of the p turns. Add this up over all partners. Empty pieces have one way. Fill the table from short pieces to long ones.

**Check yourself before revealing the walkthrough**

- [ ] `aabccb` gives 3 and `aaaa` gives 3
- [ ] `aabb` gives 2, not 1
- [ ] `aaa` and `abab` give 0
- [ ] 500 times the letter a gives 107842769 within a second
- [ ] I can explain where the binomial coefficient comes from

## 3. Interview script: understand the problem (≈5 min)

**Me:** I remove equal neighbours until the string is empty, and I count the ways. What exactly is a way? For `aabb`, I can remove `aa` first or `bb` first. Is that one way or two?

**Interviewer:** Two. The order of the turns counts.

**Me:** And for `aaaa`, removing the first two or the last two characters leaves the same string `aa`. Is that the same way?

**Interviewer:** No. Different positions are different turns.

**Me:** So a way is a list of turns, and each turn is a pair of positions. Then `aaaa` has 3 choices for the first turn and 1 for the second, so 3. Let me do the example `aabccb` by hand.

```text
position   0 1 2 3 4 5
           a a b c c b

pairs      A = 0,1      B = 2,5      C = 3,4      C lies inside B

A C B      aabccb -> bccb -> bb   -> empty
C A B      aabccb -> aabb -> bb   -> empty
C B A      aabccb -> aabb -> aa   -> empty
```

**Me:** Three ways. All of them use the same three pairs. Only the order is different. B can never come before C, since the b's are not neighbours as long as the c's stand between them.

**Interviewer:** Good. So are you counting pairs or orders?

**Me:** Orders. But for `aaaa`, the pairs can also be different: 0 with 1 and 2 with 3, or 0 with 3 and 1 with 2. So I have to count both: the choices of pairs, and for each choice the possible orders. What do I print if the string can't be emptied?

**Interviewer:** The number of ways is 0 then.

**Me:** That includes every string of odd length, because each turn removes two characters.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | Going through the ways one by one is impossible. There are about 125,000 pieces of the string, and even n³ = 1.25 · 10^8 is near the limit but thinkable. |
| Only letters a to z | I compare characters. Nothing depends on the size of the alphabet. |
| Print the result modulo 10^9 + 7 | I reduce after each product and use `long` for it. |
| Time limit 1 s | About 10^8 simple steps, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order of the turns counts | Counting only which characters are paired is not enough. |
| Different positions are different turns | I count with positions, not with the remaining strings. |
| The answer is 0 if it can't be done | No special text for impossible strings. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is one word on one line | I read one line and cut off spaces at its ends. |
| The empty piece has one way | It is the way without any turn. The input itself is never empty, but the smaller questions can be. |

### Edge cases I will keep in mind

- One character: `a`, answer 0.
- An odd length, although all letters are equal: `aaa`, answer 0.
- Two characters: `aa` gives 1, and `ab` gives 0.
- Every letter appears twice, but nothing can be removed: `abab`, answer 0.
- Two parts side by side: `aabb`, answer 2.
- Several possible partners: `aaaa`, answer 3.
- The largest input: 500 times the letter a, answer 107,842,769.

## 4. Think out loud: from first idea to best solution

> "I start by playing all possible turns. That's right but counts one way at a time. Many orders lead to the same remaining string, so I store results by string. That can still be exponential. Then I change the view: I don't ask for the next turn, I ask for the partner of the first character. That splits the string into two pieces that are parts of the original string, and I mix their turns with a binomial coefficient. At the end I replace the recursion by a table."

The words "state" and "memoization" are explained on the page [[cses-dice-combinations|Dice Combinations]]. In short: a **state** is what I need to know to answer a smaller question, and each state should be solved only once.

### Approach 1: Play every possible turn (too slow)

#### What I say out loud

> "I follow the rules. For each place where two equal letters are neighbours, I remove them and count the ways for the shorter string. The sum is the answer. The empty string has one way: I'm done."

#### Intuition

These are all calls for the example.

```mermaid title="All calls for aabccb"
flowchart TD
    A["aabccb: 3"] -->|"remove aa"| B["bccb: 1"]
    A -->|"remove cc"| C["aabb: 2"]
    B -->|"remove cc"| D["bb: 1"]
    D -->|"remove bb"| E["empty: 1"]
    C -->|"remove aa"| F["bb: 1, again"]
    C -->|"remove bb"| G["aa: 1"]
    F -->|"remove bb"| H["empty: 1"]
    G -->|"remove aa"| I["empty: 1"]
```

Notice that each box "empty" is one way: read the arrows from the top down to it. And `bb` is solved twice, because "aa, then cc" and "cc, then aa" leave the same string.

#### Algorithm

1. If the string is empty, return 1.
2. For each position i with equal characters at i and i + 1: remove both, and add the number of ways for the rest.
3. Return the sum, modulo 10^9 + 7. If no turn is possible, the sum is 0.

#### Why it is correct

Each way starts with exactly one first turn. The loop goes through all legal first turns, and the call counts all ways to continue. So every way is counted once, in the group of its first turn. A string that is stuck has no legal turn and gives 0. That is right, because it can't be emptied any more.

#### Dry run

The input `aabccb`. The table lists the calls in the order in which they start.

| Call | String | Legal turns | Returns |
|---|---|---|---|
| 1 | `aabccb` | `aa` at 0, `cc` at 3 | 1 + 2 = 3 |
| 2 | `bccb` | `cc` at 1 | 1 |
| 3 | `bb` | `bb` at 0 | 1 |
| 4 | empty | | 1 |
| 5 | `aabb` | `aa` at 0, `bb` at 2 | 1 + 1 = 2 |
| 6 | `bb` | `bb` at 0 | 1 |
| 7 | empty | | 1 |
| 8 | `aa` | `aa` at 0 | 1 |
| 9 | empty | | 1 |

It prints `3`.

#### Java code

```java title="Approach 1: play every possible turn (only for small strings)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        System.out.println(removeAny(s));
    }

    /** The number of ways to empty s, modulo MOD. */
    static int removeAny(String s) {
        if (s.isEmpty()) return 1;                          // done: one finished way
        int ways = 0;
        for (int i = 0; i + 1 < s.length(); i++) {
            if (s.charAt(i) != s.charAt(i + 1)) continue;   // not a legal turn
            ways = (ways + removeAny(s.substring(0, i) + s.substring(i + 2))) % MOD;
        }
        return ways;
    }
}
```

#### Time complexity

**At least as many calls as there are ways.** For n equal letters, the first turn has n − 1 places, the next one n − 3, and so on. That makes (n − 1) · (n − 3) · … · 3 · 1 ways. For 12 letters there are 10,395 ways, and I counted 25,059 calls. For 20 letters there are already 654,729,075 ways. The limit is 500 letters. Building the shorter string costs up to n steps per call on top.

#### Space complexity

**O(n²)** characters: at most n/2 + 1 calls are open, and each one holds its own string.

#### The bridge to the next approach

> "The string bb was solved twice. How a string came about doesn't matter for what can still happen. So the remaining string is a state. I store the answer for each string I meet."

### Approach 2: Remember each remaining string (too slow)

#### What I say out loud

> "I keep the method and add a hash map from a string to its number of ways. Before I try the turns, I look into the map."

#### Intuition

This is **[[a11-memoization|memoization]]** with the string itself as the key. How well it works depends on the input:

```text
aaaaaaaaaaaaaaaaaaaa     20 letters    only the length matters
                                       10 different strings

aabbccddeeffgghhiijj     20 letters    each pair can be there or gone
                                       2^10 - 1 = 1023 different strings
```

Notice the second case. Ten pairs that don't touch each other can disappear in any combination. With 250 pairs that would be up to 2^250 combinations.

#### Algorithm

1. If the string is empty, return 1.
2. If the map knows the string, return the stored number.
3. Otherwise add up the ways over all legal turns, as before.
4. Store the sum under this string and return it.

#### Why it is correct

It is the calculation of Approach 1. The number of ways for a string depends only on its letters and their order, not on earlier turns. So a stored number may be used again.

#### Dry run

The input `aabccb`. These are the strings in the order in which they are stored.

| Order | String | Sum | Value |
|---|---|---|---|
| 1 | `bb` | empty: 1 | 1 |
| 2 | `bccb` | `bb`: 1 | 1 |
| 3 | `aa` | empty: 1 | 1 |
| 4 | `aabb` | `bb`: 1, **read**, plus `aa`: 1 | 2 |
| 5 | `aabccb` | `bccb`: 1, plus `aabb`: 2 | 3 |

There are 8 calls instead of 9. It prints `3`. For 12 equal letters it is 37 calls instead of 25,059.

#### Java code

```java title="Approach 2: remember each remaining string (only for small strings)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        System.out.println(byString(s, new HashMap<>()));
    }

    /** The number of ways to empty s, modulo MOD. Each different string is worked out once. */
    static int byString(String s, Map<String, Integer> memo) {
        if (s.isEmpty()) return 1;
        Integer known = memo.get(s);
        if (known != null) return known;                    // asked before
        int ways = 0;
        for (int i = 0; i + 1 < s.length(); i++) {
            if (s.charAt(i) != s.charAt(i + 1)) continue;
            ways = (ways + byString(s.substring(0, i) + s.substring(i + 2), memo)) % MOD;
        }
        memo.put(s, ways);
        return ways;
    }
}
```

#### Time complexity

**Exponential in the worst case.** With S different strings, there are at most n turns for each, and each turn builds and hashes a string of up to n characters. That is O(S · n²) expected, assuming hash codes spread well. For a string such as `aabbcc…` with n/2 separate pairs, S is 2^(n/2) − 1. I counted 1,023 strings for 20 characters. Every two more characters double it.

#### Space complexity

**O(S · n)** for the stored strings, which is exponential too. The calls are at most n/2 + 1 deep.

#### The bridge to the next approach

> "The bad case is telling: aa, bb and cc don't influence each other, but my states contain every combination of them. I should solve separate parts separately and combine the numbers. So I need a rule that splits the string. The next turn doesn't split it. But the first character does: it has a partner, and the partner cuts the string into an inside and a behind."

### Approach 3: Split at the partner of the first character

#### What I say out loud

> "The first character is removed together with some equal character at position k. Before that happens, everything between them must be gone. And nothing from the inside can be paired with something from behind, because the first character and its partner stand around the inside. So I have two separate questions: the inside and the part behind. I multiply their numbers of ways. Then I count how the turns of the two sides can be mixed."

#### Intuition

There are two ideas here. The first is the **split**.

```text
 a  a  b  c  c  b            from = 0, to = 6
[a]                          the first character
   [a]                       its partner at k = 1
                             inside: nothing
       b  c  c  b            behind: a piece of the original string
```

In general: if the partner is at k, the inside is the piece from + 1 to k − 1, and the part behind is k + 1 to the end. Both are pieces without gaps of the original string. So a state is a pair of positions, and there are few of them. The inside must have an even length, so the distance k − from is odd.

The second idea is the **mixing**. The left side is the inside together with the pair around it. The part behind is the right side. Their turns don't disturb each other. So each order of the left turns and each order of the right turns can be put together like two decks of cards: the order within each deck stays, and the decks are mixed.

```text
left side:   A                 1 turn       (the pair 0,1)
right side:  C  B              2 turns      (cc, then bb)

3 places for the turns, choose 2 of them for the right side:

  A C B        C A B        C B A           "3 choose 2" = 3
```

Notice that the choice of places decides everything. When I know that the right side has the places 1 and 3, its turns go there in their own order, and the left turns fill the rest.

The number of ways to choose q places out of p is called a **binomial coefficient**, written C(p, q).

#### Algorithm

1. If the length is odd, print 0.
2. Prepare all C(p, q) for p up to n/2 with Pascal's rule: C(p, q) = C(p − 1, q − 1) + C(p − 1, q).
3. `count(from, to)` is the number of ways for the characters from … to − 1. An empty piece has one way.
4. For each k at an odd distance with an equal character: multiply `count(from + 1, k)`, `count(k + 1, to)` and C(p, q). Here p = (to − from) / 2 is the number of all turns, and q = (to − k − 1) / 2 is the number of turns behind the partner.
5. Add this up, store it, and return it.

#### Why it is correct

- **Each way has one partner for the first character.** So the groups for different k don't overlap and cover everything.
- **The inside and the part behind are separate.** The pair (from, k) can only be removed when everything between is gone. Until then, the character at `from` or at k stands between the inside and all other characters. So an inside character finds its partner inside. The characters behind k find theirs behind k.
- **The left side has as many orders as the inside.** The pair around the inside must be its last turn. There is only one place for it.
- **The mixing is free.** A turn on one side never makes a turn on the other side possible or impossible. So each of the C(p, q) mixtures is legal, and different mixtures are different ways.
- **An empty piece counts 1.** With 0 the product would be lost whenever a part is empty.

#### Dry run

The input `aabccb`. These are the pieces in the order in which they are stored.

| Order | Piece | Partners | Calculation | Value |
|---|---|---|---|---|
| 1 | 3 to 4: `cc` | k = 4 | 1 · 1 · C(1, 0) = 1 | 1 |
| 2 | 2 to 5: `bccb` | k = 3 is c: no. k = 5 | 1 · 1 · C(2, 0) = 1 | 1 |
| 3 | 0 to 5: `aabccb` | k = 1. k = 3 is c, k = 5 is b: no | 1 · 1 · C(3, 2) = 3 | 3 |

There are 7 calls, and only 3 pieces are worked out. It prints `3`.

#### Java code

```java title="Approach 3: split at the partner of the first character"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;
    static String s;
    static int[][] memo, choose;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        s = in.readLine().trim();
        int n = s.length();
        choose = pascal(n / 2);
        memo = new int[n + 1][n + 1];
        for (int[] line : memo) Arrays.fill(line, -1);
        System.out.println(n % 2 == 1 ? 0 : count(0, n));
    }

    /** The ways to remove the characters from, ..., to - 1 completely. The length is even. */
    static int count(int from, int to) {
        if (from == to) return 1;                           // empty part: nothing to do
        if (memo[from][to] >= 0) return memo[from][to];     // asked before
        long ways = 0;
        for (int k = from + 1; k < to; k += 2) {            // k = partner of the first character
            if (s.charAt(k) != s.charAt(from)) continue;
            long both = (long) count(from + 1, k) * count(k + 1, to) % MOD;
            ways += both * choose[(to - from) / 2][(to - k - 1) / 2] % MOD;
        }
        memo[from][to] = (int) (ways % MOD);
        return memo[from][to];
    }

    /** choose[a][b] = the number of ways to pick b of a places, modulo MOD. */
    static int[][] pascal(int max) {
        int[][] choose = new int[max + 1][max + 1];
        for (int a = 0; a <= max; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        return choose;
    }
}
```

#### Time complexity

**O(n³).** There are at most about n²/4 pieces of even length, and the loop goes over at most n/2 partners for each, once. For 500 equal letters I counted 62,251 pieces that were worked out and 10,417,001 calls. If few characters are equal, it is much less: only pieces that can really occur are visited.

#### Space complexity

**O(n²)**: 501 · 501 `int` values for `memo`, about 1 MB, and 251 · 251 values for the binomial coefficients, about 250 kB. The call stack is at most n/2 + 1 = 251 calls deep. That is no problem.

#### The bridge to the next approach

> "This is fast enough. What's left is the recursion. Both parts are shorter than the piece itself. So if I go through the pieces by length, 2, 4, 6 and so on, both parts are ready when I need them."

### Approach 4: Fill a table by length (recommended)

#### What I say out loud

> "`ways[from][to]` is the number of ways to remove the characters from `from` to `to` minus 1. Empty pieces have 1. I fill the lengths 2, 4, 6 up to n. For each piece I try the partners of its first character. The answer is `ways[0][n]`."

#### Intuition

This is **[[a11-tabulation|tabulation]]** over intervals. The page [[cses-removal-game|Removal Game]] teaches such tables from the beginning. These are all pieces of the example, one row per length:

```text
           a    a    b    c    c    b
length 2   aa=1   ab=0   bc=0   cc=1   cb=0
length 4   aabc=0        abcc=0        bccb=1
length 6   aabccb = ?

partner k = 1:   inside empty = 1    behind bccb = 1    C(3,2) = 3
partner k = 3:   c is not a
partner k = 5:   b is not a
                                                  sum:  1 * 1 * 3 = 3
```

Notice that the last row reads the entry `bccb` from the row above and an empty piece. Shorter pieces are always in earlier rows.

#### Algorithm

1. If n is odd, print 0 and stop.
2. Prepare the binomial coefficients up to n/2.
3. Set `ways[i][i]` = 1 for all i from 0 to n. These are the empty pieces.
4. For each length 2, 4, …, n and each start: add up the products over all partners.
5. Print `ways[0][n]`.

#### Why it is correct

**Invariant:** when the outer loop starts with a length, all entries for shorter even lengths are final (modulo 10^9 + 7).

The entry for a piece reads the inside and the part behind the partner. Both have an even length, and together they are two characters shorter than the piece. So both are final. The rule is the one of Approach 3. The remainder of a sum or product does not change if I reduce in between, so I may do it at every step.

**The 30-second version to say to the interviewer:**

> "The first character has a partner at some position k. The inside must be gone before this pair is removed, so its order is fixed: inside first, then the pair. The part behind k is independent. I multiply the ways for both parts, and then by the binomial coefficient that says how the two lists of turns can be mixed. I sum over all k. There are about n²/4 pieces of even length, and in total 5.2 million steps for n = 500."

#### Dry run

The input `aabccb`. The columns are the loops of the code.

| Length | from, to | Partners with an equal letter | `ways[from][to]` |
|---|---|---|---|
| 2 | 0, 2 (`aa`) | k = 1: 1 · 1 · C(1, 0) | 1 |
| 2 | 1, 3 (`ab`) | none | 0 |
| 2 | 2, 4 (`bc`) | none | 0 |
| 2 | 3, 5 (`cc`) | k = 4: 1 · 1 · C(1, 0) | 1 |
| 2 | 4, 6 (`cb`) | none | 0 |
| 4 | 0, 4 (`aabc`) | k = 1: 1 · 0 · C(2, 1) | 0 |
| 4 | 1, 5 (`abcc`) | none | 0 |
| 4 | 2, 6 (`bccb`) | k = 5: 1 · 1 · C(2, 0) | 1 |
| 6 | 0, 6 (`aabccb`) | k = 1: 1 · 1 · C(3, 2) | **3** |

It prints `3`. Look at `aabc`: the a's have a partner, but the part behind, `bc`, has no way. The product becomes 0.

#### Java code

```java title="Approach 4: fill a table by length (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        int n = s.length();
        if (n % 2 == 1) {                                   // every turn removes two characters
            System.out.println(0);
            return;
        }
        int[][] choose = pascal(n / 2);
        int[][] ways = new int[n + 1][n + 1];               // ways[from][to]: remove from .. to - 1
        for (int i = 0; i <= n; i++) ways[i][i] = 1;        // empty parts
        for (int len = 2; len <= n; len += 2) {
            for (int from = 0; from + len <= n; from++) {
                int to = from + len;
                long sum = 0;
                for (int k = from + 1; k < to; k += 2) {    // k = partner of the first character
                    if (s.charAt(k) != s.charAt(from)) continue;
                    long both = (long) ways[from + 1][k] * ways[k + 1][to] % MOD;
                    sum += both * choose[len / 2][(to - k - 1) / 2] % MOD;
                }
                ways[from][to] = (int) (sum % MOD);
            }
        }
        System.out.println(ways[0][n]);
    }

    /** choose[a][b] = the number of ways to pick b of a places, modulo MOD. */
    static int[][] pascal(int max) {
        int[][] choose = new int[max + 1][max + 1];
        for (int a = 0; a <= max; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % MOD;
        }
        return choose;
    }
}
```

#### Time complexity

**O(n³).** The three loops choose a length, a start and a partner. Lengths and distances go in steps of 2, so the number of steps is only about n³/24. For n = 500 I counted 5,239,625 steps of the inner loop. At most each of them does two products and two or three remainders. That is well below the limit of one second. Pascal's triangle adds about n²/8 steps.

#### Space complexity

**O(n²)**: 501 · 501 `int` values, about 1 MB, plus about 250 kB for the binomial coefficients.

## 5. Comparison table

n = the length of the string, S = the number of different strings that can remain. S can be as large as 2^(n/2) − 1.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play every turn | at least the number of ways | at least (n − 1)(n − 3)···1 calls | O(n²) |
| 2. Remember each string | O(S · n²) | exponential in n | O(S · n) |
| 3. Split at the partner | O(n³) | O(n³) | O(n²), calls up to n/2 + 1 deep |
| 4. Fill a table | O(n³) | O(n³) | O(n²) |

"Expected" in the second row assumes hash codes that spread well. The other approaches do not depend on chance.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play every turn | It is the statement as code | One call per way at least | To check small cases, and as a reference for tests |
| 2. Remember each string | Three more lines | Exponential for separate pairs | Not in the end; it shows which parts are independent |
| 3. Split at the partner | Visits only pieces that can occur | Recursion, −1 as a sign | If you prefer to write the rule as you say it |
| 4. Fill a table | No recursion, always the same number of steps | Works out pieces that nobody needs | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, or Approach 3 if you like recursion more. Both use the same rule, and the rule is what counts. Explain the split first, then the mixing, then write the code.

**Is it optimal?** I don't know a proof that n³ is needed. With 5.2 million steps there is no reason to look for more.

**When another one is better in practice:** Approach 3 for long strings with many different letters. For `abab…` with 500 characters it makes one call that finds no partner, and Approach 4 still runs through all its loops.

**Where to stop:** after the table. Pascal's triangle is enough for the binomial coefficients. Factorials with modular inverses are also right, but they need more code, and p is at most 250 here.

## 7. Interview script: code it and test it

### What I say while coding

> "An odd length can't be emptied, so I print 0 at once. After that, all lengths are even."

> "Pascal's triangle up to n/2, because that is the number of turns."

> "I use `from` included and `to` excluded. Then the empty piece is `ways[i][i]`, and the part behind the last character is `ways[n][n]`. So the table needs n + 1 rows."

> "k goes in steps of two. With an odd number of characters inside, there is no way anyway."

> "The product of two remainders needs a `long`. I reduce before I multiply by the binomial coefficient. The sum has at most 250 summands below 10^9 + 7, so it fits in a `long` and I reduce it at the end."

> "The binomial coefficient takes all turns of the piece, len / 2, and the turns behind the partner."

### Testing out loud

**Example 1 (normal case), `aabccb`:** the table above. It prints `3`. Correct.

**One character, `a`:** the length is odd. It prints `0`. Correct.

**An odd length, `aaa`:** it prints `0` without filling the table. Correct.

**Two characters, `aa`:** one piece of length 2 with k = 1: 1 · 1 · C(1, 0) = 1. It prints `1`. For `ab`, the letters differ, and it prints `0`. Correct.

**Nothing can be removed, `abab`:** for the whole piece, k = 1 and k = 3 are both b, so a has no partner. It prints `0`. Correct. Counting the letters would not notice this: each letter appears twice.

**Two parts side by side, `aabb`:** k = 1: inside 1, behind `bb` 1, C(2, 1) = 2. It prints `2`. Correct.

**Several partners, `aaaa`:** the three pieces of length 2 have 1 each. For the whole piece, k = 1 gives 1 · 1 · C(2, 1) = 2, and k = 3 gives 1 · 1 · C(2, 0) = 1. The sum is 3. It prints `3`. Correct.

**The largest input, 500 times a:** it prints `107842769`. The formula 499 · 497 · … · 3 · 1 modulo 10^9 + 7 must give the same, and the official test has this output. Correct.

**Official tests:** Approaches 3 and 4 pass all 12 CSES tests stored with this site. Approach 2 passes eight of them. It did not finish four of the five tests with more than 300 characters within 15 seconds; the fifth is 500 times a, where only the length matters. Approach 1 passes the six tests with at most 68 million ways and at most 20 characters. The other six are too large for it.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Orders count, positions count, 0 if impossible |
| By hand | 5 min | `aabccb` and `aaaa` |
| Slow solutions | 6 min | Every turn, then storing by string, and the bad case |
| Split and mix | 10 min | Partner of the first character, binomial coefficient |
| Code | 8 min | Pascal's triangle and three loops |
| Test | 5 min | `aabb`, `aaaa`, `abab`, `aaa` |
| Challenges and follow-ups | 7 min | Why the mixing is free, other rules |

**Where the time should go:** into the mixing. Many candidates find the split and then print the number of pairings. The small example `aabb` = 2 protects you from that.

**If you get stuck:**

1. Solve an easier question first: can the string be emptied at all? Then: in how many ways can the characters be paired? The orders come last.
2. Take `aabbcc`. All pairs are separate, so there are 3! = 6 orders. Check which formula for joining two parts gives 6.
3. If a result is too small, look for a missing binomial coefficient. If it is always 0, look at the empty piece.

## 9. Interviewer challenges

### About the counting

#### Why do you need the binomial coefficient?

**What they are testing:** whether you know what you are counting.

**How to reason:** take the smallest string with two separate parts and count by hand.

**What I say:** "For aabb there is only one choice of pairs, but there are two orders. Without the coefficient I'd count the choices of pairs: 1 for aabb, 1 for aabccb and 2 for aaaa. The coefficient says in how many ways two independent lists of turns can be put into one common list."

**Nuance:** the pairings alone are also a sensible question. For n equal letters they are the Catalan numbers, as in [[cses-bracket-sequences-i|Bracket Sequences I]].

#### Can one way be counted twice, for two different partners?

**What they are testing:** whether your groups are really separate.

**How to reason:** can the first character be removed with two different characters in the same way?

**What I say:** "No. A way is a list of turns with fixed positions. In this list, position 0 appears exactly once, together with one other position. That's the partner, and it decides the group. For aaaa, the ways with the partner 1 and the way with the partner 3 are different lists, although they pass through the same strings."

**Nuance:** if ways were counted by the strings that appear, `aaaa` would have only one. Then the whole solution would be different. That's why I asked at the start.

#### Why is the pair around the inside not part of the mixing?

**What they are testing:** the details of the formula. Which turns belong to which side?

**How to reason:** list the turns of the left side and ask which orders are possible.

**What I say:** "The left side has the turns of the inside plus one more for the pair. This extra turn is always the last one of the left side. So it adds a turn but no choice. In the coefficient I must count it: the total is len / 2, not len / 2 minus 1. With the smaller number, aabb gives 1 instead of 2."

**Nuance:** C(p, q) and C(p, p − q) are equal. So I may choose the places of the left side or of the right side.

### About the method

#### Is there a way without binomial coefficients?

**What they are testing:** whether you can look at the same number from another side.

**How to reason:** fix the pairs. Which condition must an order fulfil?

**What I say:** "For fixed pairs, the only rule is: a pair comes after all pairs inside it. For p pairs, the number of such orders is p! divided by the product of the sizes, where the size of a pair is the number of pairs in it, with itself included. For aabccb the sizes are 1, 2 and 1, so 3! / 2 = 3. So I can fill a table with inside · behind · 1/size, and multiply by p! at the end."

**Nuance:** dividing modulo a prime needs modular inverses. It saves Pascal's triangle but not a loop. My tests use this formula as an independent check.

#### The program prints 0. Does this mean that the string can't be emptied?

**What they are testing:** care with remainders.

**How to reason:** which numbers have the remainder 0?

**What I say:** "Not in general. The true number could be a multiple of 10^9 + 7. If I need a safe yes or no, I use a stack: for each character, remove the top if it is equal, otherwise push it. The string can be emptied exactly if the stack is empty at the end."

**Nuance:** the stack decides this in O(n). It is the same idea as in [[nc-valid-parentheses|Valid Parentheses]], with equal letters instead of brackets.

## 10. Follow-up questions the interviewer might ask

**"Count only the different pairings, not the orders."**
Leave out the binomial coefficient. `aabccb` gives 1, and `aaaaaa` gives 5. Same time and space.

**"Print one possible order of turns."**
Run the stack with positions instead of letters. Each time the top is equal to the new character, print this pair of positions and pop. An inner pair is always found before the pair around it. O(n) time and space.

**"The string has round and square brackets, and you may remove a matching pair such as () or []."**
Only the test for a partner changes: the first character must be an opening bracket, and k the matching closing one. Everything else stays, since the pairs still enclose each other. O(n³) time, O(n²) space.

**"Answer the question for many substrings of the same string."**
The table already contains all of them: `ways[from][to]`. Fill it once for all even lengths, and answer each question in O(1). For an odd length the answer is 0.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting pairings instead of orders.** Without the binomial coefficient, `aabccb` prints `1` instead of `3` (verified).
- **Counting letters to decide whether it is possible.** `abab` has an even number of each letter and still can't be emptied.
- **Using the remaining string as the state and calling it polynomial.** For `aabbccddeeffgghhiijj` there are 1,023 different strings, and the number doubles with each further pair.
- **Multiplying the two parts by 2** for "left first or right first". The turns can be mixed in more ways. For `aabbcc` there are 6 orders.

### Implementation mistakes

> [!MISTAKE] Forgetting the empty piece
> If `ways[i][i]` stays 0, every product contains a 0 somewhere, and the program prints `0` for `aabccb` (verified). The empty piece has one way: do nothing.

- **One turn too few in the coefficient.** With C(len/2 − 1, …) the pair around the inside is forgotten. `aabb` prints `1`, and `aaaa` prints `2` (verified).
- **Multiplying two `int` values.** The product of two remainders overflows. With 20 letters a the answer is still right, but with 28 it prints `787741067` instead of `45182669` (verified). Small tests don't show it.
- **A table with only n rows.** The part behind the last character is `ways[n][n]`, so n + 1 rows are needed.
- **Not handling odd lengths.** The loop over lengths stops at n − 1 then, and `ways[0][n]` stays 0. That is right by luck in this code. An explicit check is safer and tells the reader why.

## 12. Pattern recognition

**The pattern:** dynamic programming over **intervals** that counts. Fix the partner of the first element, multiply the numbers of the independent parts, and mix their orders with a binomial coefficient.

**Signals in the problem statement:**

- Neighbours are removed and the rest closes up, so pairs enclose each other like brackets.
- n is a few hundred: room for three nested loops.
- "In how many ways", with a modulus.
- The order of the steps counts, and some steps don't influence each other.

**Related problems in this list:**

- [[nc-burst-balloons|Burst Balloons]]: also a row that closes up, but with a maximum instead of a count. There the split is the last balloon.
- [[cses-removal-game|Removal Game]]: tables over intervals from the beginning.
- [[cses-bracket-sequences-i|Bracket Sequences I]]: counting pairings that enclose each other.
- [[cses-binomial-coefficients|Binomial Coefficients]]: factorials and inverses, for much larger numbers.

**Takeaway:** independent parts are multiplied. If the order of their steps counts, multiply also by the number of ways to mix them.

## 13. 60-second revision card

**Key insight:** the partner k of the first character splits a piece into an inside and a part behind it. ways = inside · behind · C(all turns, turns behind), summed over k.

**Invariant:** before a length is worked out, all shorter even pieces are final. Empty pieces have 1.

**Complexity:** O(n³) time, 5.2 million steps for n = 500. O(n²) space.

**Code skeleton:**

```java title="Empty String with a table over pieces"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int n = s.length();
        long mod = 1_000_000_007;
        long[][] choose = new long[n + 1][n + 1], ways = new long[n + 1][n + 1];
        for (int a = 0; a <= n; a++) {
            choose[a][0] = 1;
            for (int b = 1; b <= a; b++) choose[a][b] = (choose[a - 1][b - 1] + choose[a - 1][b]) % mod;
            ways[a][a] = 1;
        }
        for (int len = 2; len <= n; len += 2) {
            for (int from = 0, to = len; to <= n; from++, to++) {
                for (int k = from + 1; k < to; k += 2) {
                    if (s.charAt(k) != s.charAt(from)) continue;
                    long both = ways[from + 1][k] * ways[k + 1][to] % mod;
                    ways[from][to] = (ways[from][to] + both * choose[len / 2][(to - k - 1) / 2]) % mod;
                }
            }
        }
        System.out.println(ways[0][n]);                     // stays 0 for an odd length
    }
}
```

**Main traps:**

- Count orders, not pairings: multiply by the binomial coefficient.
- The pair itself is one of the len / 2 turns.
- The empty piece has one way.
- Partners stand at an odd distance.
- Products need `long`.

**What to say in one breath:** "The first character has a partner k. Everything between them goes first, everything behind k is independent. So I multiply the ways of both parts and a binomial coefficient for mixing their turns, and add this up over all partners. I fill a table over pieces by growing length. That's about n cubed over 24 steps, five million for 500 characters."
