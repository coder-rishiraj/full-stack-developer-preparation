---
problemId: nc-single-number
title: Single Number
source: neetcode
sourceUrl: https://leetcode.com/problems/single-number/
difficulty: easy
patterns: [bit-manipulation, hashing, sorting]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a2-hashing, a2-sorting-based, a14-deriving-optimization]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get an array `nums` of integers with at least one element. Every value in it appears exactly twice, except for one value, which appears exactly once. Return the value that appears once. The solution must run in linear time and may use only a constant amount of extra memory.

**Example 1**

- Input: `nums = [2, 2, 1]`
- Output: `1`
- Why: 2 appears twice and 1 appears once.

**Example 2**

- Input: `nums = [4, 1, 2, 1, 2]`
- Output: `4`
- Why: 1 and 2 both have a partner. 4 has none.

**Example 3**

- Input: `nums = [1]`
- Output: `1`
- Why: there is only one element, so it is the one without a partner.

**What the problem statement guarantees**

- 1 ≤ nums.length ≤ 3 · 10^4.
- −3 · 10^4 ≤ nums[i] ≤ 3 · 10^4.
- Each element appears twice, except for one element which appears once.
- You must use linear time and only constant extra space.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. Finding the value is easy. Finding it within both limits, linear time and constant memory, is the real task. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. First solve it in any way you like. Say what time and memory it needs.
3. Then improve one of the two at a time. Which solution has good time, and which one has good memory?
4. Look for a solution that is good at both. Test it on `[4, 1, 2, 1, 2]`, where partners do not stand next to each other.
5. Check that your solution also works with negative numbers.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Remembering which values you have seen costs memory. Can you keep one single number instead, which changes when you read a value and changes back when you read the same value again?

> [!HINT] Hint 2: the kind of tool you need
> Write the values in binary. Look at one column. A pair adds either two ones or no ones to this column. What do you know about the number of ones in the column if you ignore the pairs?

> [!HINT] Hint 3: almost the whole plan
> The operation XOR (`^` in Java) gives 0 for two equal numbers, and it leaves a number unchanged when you combine it with 0. The order does not matter. Start with 0 and combine it with every element of the array.

**Check yourself before revealing the walkthrough**

- [ ] My method returns 4 for `[4, 1, 2, 1, 2]` and 1 for `[1]`
- [ ] It returns −7 for `[-7, 3, 3]` and 0 for `[5, 0, 5]`
- [ ] It uses a fixed number of variables, no set and no copy of the array
- [ ] I can explain why the order of the elements makes no difference

## 3. Interview script: understand the problem (≈2 min)

**Me:** Every value appears exactly twice, and one value exactly once. Is that a promise, or do I have to check it?

**Interviewer:** It's a promise.

**Me:** Then the length is always odd. Do the two copies stand next to each other?

**Interviewer:** Not necessarily. The array is in any order.

**Me:** Can values be negative or zero? If zero is possible, I can't use 0 to say "nothing found".

**Interviewer:** Both are possible. Values go from minus thirty thousand to thirty thousand.

**Me:** And constant extra space means: no hash set, and no sorted copy?

**Interviewer:** Right. But start with whatever you have.

**Me:** Let me do Example 2 by hand. 4: I look through the rest, no other 4. So 4 is the answer. If I start at the other end, 2 has a partner at index 2, then 1 has a partner at index 1, and 4 remains. So by hand I cross out pairs. The question is how to cross out pairs without a list of what is still open.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ nums.length ≤ 3 · 10^4 | n² is up to about 9 · 10^8 comparisons: too slow for comfort. The array is never empty. |
| −3 · 10^4 ≤ nums[i] ≤ 3 · 10^4 | Negative values and 0 occur. They must need no special case. |
| All values twice, one value once | A method may cancel pairs. It would fail if a value appeared three times. |
| Linear time, constant extra space | This rules out sorting and hashing as the final answer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The two copies can be anywhere | Comparing neighbours works only after sorting. |
| The promise always holds | I return a value in every case and need no error result. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array should not be changed | Nothing says that I may change it. So I sort only a copy. |
| Constant space means a fixed number of variables | It does not depend on n. |

### Edge cases I will keep in mind

- One element: `[1]`.
- The single value stands at the end, or it is the largest value: `[1, 1, 2]`.
- The single value is 0: `[5, 0, 5]`.
- Negative values: `[-7, 3, 3]`.
- A value and its negative: `[-30000, 30000, 30000]`. These are different values, not a pair.

## 4. Think out loud: from first idea to best solution

> "I start with the direct way: for each value, count how often it appears. That repeats a lot of work. I can avoid it with order, by sorting, or with memory, by a set. Both miss one of the two limits. Then I look for a way to let the pairs cancel each other."

### Approach 1: Count every value with a second loop (too slow)

#### What I say out loud

> "I take each element and go through the whole array to count it. If the count is one, I return it. It needs no extra memory, but it is quadratic. With thirty thousand elements that's up to nine hundred million comparisons."

#### Intuition

The statement says "appears once". So count how often each value appears, and stop at the first count of 1.

#### Algorithm

1. For each element `x`, set `count = 0`.
2. Go through the whole array. Add 1 for every element equal to `x`.
3. If `count` is 1, return `x`.

#### Why it is correct

The inner loop looks at every element, so `count` is the exact number of copies of `x`. The method returns only a value with count 1, and the statement promises that there is exactly one such value. The outer loop tries every element, so it reaches that value.

#### Dry run

For `[4, 1, 2, 1, 2]` the single value stands first, so one round is enough. The same values in the order `[1, 2, 1, 2, 4]` show the full work:

| Round | x | Copies found | Decision |
|---|---|---|---|
| 1 | 1 | 2 | a pair, continue |
| 2 | 2 | 2 | a pair, continue |
| 3 | 1 | 2 | the same count again: repeated work |
| 4 | 2 | 2 | repeated again |
| 5 | 4 | 1 | return 4 |

#### Java code

```java title="Approach 1: count with a second loop (only for small n)"
class Solution {
    public int singleNumber(int[] nums) {
        for (int x : nums) {
            int count = 0;
            for (int y : nums) {
                if (y == x) count++;
            }
            if (count == 1) return x;
        }
        throw new IllegalArgumentException("no value appears exactly once");
    }
}
```

The last line runs only if the input breaks the promise.

#### Time complexity

**O(n²) in the worst case**, where n is the length of the array. If the single value stands last, the outer loop runs n times and the inner loop always runs n times. The length is odd, so the largest n is 29,999. That makes 899,940,001 comparisons. At a rough 10^8 simple operations per second this is several seconds. The statement asks for linear time anyway.

#### Space complexity

**O(1)**: two variables.

#### The bridge to the next approach

> "Each round reads the whole array again and forgets everything afterwards. In rounds 1 and 3 I even counted the same value. The problem is that the two copies can be far apart. If equal values stood next to each other, one look at the neighbour would be enough. Sorting puts them next to each other."

### Approach 2: Sort a copy and compare neighbours

#### What I say out loud

> "After sorting, the array consists of pairs of equal neighbours, until the single value breaks the pattern. So I go in steps of two and compare each element with its right neighbour. The first difference is my answer."

#### Intuition

Look at the positions in the sorted array. Before the single value there are only complete pairs. So each pair starts at an even index: 0, 2, 4 and so on. The single value is the first one that stands at an even index and has no equal neighbour on its right.

```text
index:    0   1   2   3   4
sorted:   1   1   2   2   4
          [pair]  [pair]  no partner
```

#### Algorithm

1. Copy the array and sort the copy.
2. For i = 0, 2, 4, …, as long as i + 1 is inside the array: if `sorted[i] != sorted[i + 1]`, return `sorted[i]`.
3. If all pairs match, the single value is the last element. Return it.

#### Why it is correct

**Invariant:** before each step, all elements to the left of i are complete pairs.

- It holds at i = 0, because there is nothing on the left.
- If `sorted[i]` equals `sorted[i + 1]`, these two form a pair, and the invariant holds for i + 2.
- If they differ, `sorted[i]` has no partner. On its left there are only complete pairs, and all copies of a value stand together after sorting. So it is the single value.

If the loop finds no difference, n − 1 elements are paired and only the last one is left.

#### Dry run

`[4, 1, 2, 1, 2]`, sorted `[1, 1, 2, 2, 4]`:

| i | sorted[i] | sorted[i + 1] | Decision |
|---|---|---|---|
| 0 | 1 | 1 | pair, go to i = 2 |
| 2 | 2 | 2 | pair, go to i = 4 |
| 4 | 4 | outside | the loop ends: return the last element, 4 |

#### Java code

```java title="Approach 2: sort a copy, compare neighbours (O(n log n))"
import java.util.Arrays;

class Solution {
    public int singleNumber(int[] nums) {
        int[] sorted = nums.clone();                 // leave the caller's array as it was
        Arrays.sort(sorted);
        for (int i = 0; i + 1 < sorted.length; i += 2) {
            if (sorted[i] != sorted[i + 1]) return sorted[i];
        }
        return sorted[sorted.length - 1];            // every pair matched: the last one is alone
    }
}
```

#### Time complexity

**O(n log n)** for the sort. The loop adds at most n / 2 comparisons. For n = 3 · 10^4, n log₂ n is about 450,000, so this is fast in practice. It still misses the linear time that the statement asks for.

#### Space complexity

**O(n)** for the copy. Sorting `nums` itself avoids the copy, but it changes the caller's array. The sort may also use some memory of its own; that is a detail of the implementation. See [[a2-sorting-based|sorting-based techniques]].

#### The bridge to the next approach

> "Sorting does more than I need. I don't care which value is larger. I only want to know for each element: have I seen its partner? That's a question about membership, and a hash set answers it in constant expected time."

### Approach 3: Hash set of open values

#### What I say out loud

> "I keep a set of values that still wait for their partner. When I read a value that is not in the set, I add it. When it is there, its partner has arrived, and I remove it. At the end only the single value is left in the set."

#### Intuition

This is what I did by hand: cross out pairs. The set holds the values that are not crossed out yet. A [[a2-hashing|hash set]] finds a value without searching through all the others.

A map from value to count works too. It keeps an entry for every value to the end. The set needs less, because a value leaves when its pair is complete.

#### Algorithm

1. Start with an empty set `open`.
2. For each `x`: if adding `x` fails because it is already there, remove it.
3. Return the only element left.

#### Why it is correct

**Invariant:** after each step, `open` contains exactly the values that were read an odd number of times so far. The first copy adds the value and the second one removes it. At the end, every paired value was read twice, so it is not in the set. The single value was read once, so it is.

#### Dry run

`[4, 1, 2, 1, 2]`:

| x | Already open? | Action | open after the step |
|---|---|---|---|
| 4 | no | add | {4} |
| 1 | no | add | {1, 4} |
| 2 | no | add | {1, 2, 4} |
| 1 | yes | pair complete, remove | {2, 4} |
| 2 | yes | pair complete, remove | {4} |

One value is left: return 4.

#### Java code

```java title="Approach 3: hash set of open values (O(n) expected)"
import java.util.HashSet;
import java.util.Set;

class Solution {
    public int singleNumber(int[] nums) {
        Set<Integer> open = new HashSet<>();     // values that still wait for a partner
        for (int x : nums) {
            if (!open.add(x)) open.remove(x);    // add returns false if x was already there
        }
        return open.iterator().next();
    }
}
```

#### Time complexity

**O(n) expected**, assuming hash codes spread well. Each element causes one `add` and at most one `remove`. For `Integer` keys the hash code is the value itself, so small values spread well. In general, many collisions make a hash table slower.

#### Space complexity

**O(n)**: if all first copies come before all second copies, about n / 2 values are open at the same time. For the largest input that is 15,000 values. This breaks the constant-space rule.

#### The bridge to the next approach

> "Time is linear now. The memory goes into the list of open values. But I never need the list as a list. I only need that adding a value twice changes nothing. Is there a way to put all values into one variable, so that the second copy undoes the first?"

> "Addition can't do that: adding 5 twice gives 10. I need an operation where x combined with x is 0. For a single bit that would be: flip a switch, and flip it again. XOR does exactly that for all 32 bits at the same time."

### Approach 4: XOR of all elements (recommended)

#### What I say out loud

> "XOR compares two numbers bit by bit. The result has a 1 where the bits differ. So a number XOR itself is 0, and a number XOR 0 is the number. The order of the operations doesn't matter. So if I XOR the whole array together, each pair turns into 0, and the single value is left."

#### Intuition

XOR ("exclusive or", `^` in Java) works on each binary column alone. The lesson [[a13-and-or-xor|AND, OR and XOR]] explains it in detail. For one column the rule is:

| bit a | bit b | a ^ b |
|---|---|---|
| 0 | 0 | 0 |
| 0 | 1 | 1 |
| 1 | 0 | 1 |
| 1 | 1 | 0 |

Read it as a light switch. A 1 flips the light. A 0 leaves it alone. At the end, the light is on if it was flipped an odd number of times. When it was flipped does not matter.

Now write the array `[4, 1, 2, 1, 2]` in binary, one number per line:

```text
column:      4  2  1
             -------
4            1  0  0
1            0  0  1   <-- pair with the other 1
2            0  1  0   <-- pair with the other 2
1            0  0  1
2            0  1  0
             -------
ones         1  2  2
odd?         1  0  0   = 4
```

Notice the row "ones". Each pair adds 0 or 2 to a column, so it never changes whether the count is odd. Only the single value decides that. So the row "odd?" is the single value, bit by bit. And the XOR of all numbers has a 1 exactly in the columns with an odd number of ones.

#### Algorithm

1. `result = 0`.
2. For each `x`: `result = result ^ x`.
3. Return `result`.

#### Why it is correct

XOR has these properties. Each one can be checked with the four rows of the table above.

- `a ^ a = 0`: equal bits give 0.
- `a ^ 0 = a`: a zero changes nothing.
- `a ^ b = b ^ a` and `(a ^ b) ^ c = a ^ (b ^ c)`: a result bit is 1 if an odd number of inputs have a 1 there. An order plays no role in "how many".

The third property allows me to change the order of the numbers on paper. The code does not have to do it:

```text
4 ^ 1 ^ 2 ^ 1 ^ 2
= 4 ^ (1 ^ 1) ^ (2 ^ 2)     partners moved next to each other
= 4 ^    0    ^    0        each pair is 0
= 4
```

This works for every valid array: all pairs become 0, and the single value XOR 0 is the single value. **Invariant:** after each step, `result` is the XOR of all values that were read an odd number of times so far. That is the content of the set in Approach 3, packed into one number.

Negative numbers need no extra care. Java stores them as 32 bits as well, and the argument is about bits, not about signs.

**The 20-second version:** "XOR of two equal numbers is 0, and XOR with 0 changes nothing. The order doesn't matter, so I can think of the partners as standing next to each other. All pairs vanish, and the number without a partner remains. One pass, one variable."

#### Dry run

`[4, 1, 2, 1, 2]`, all numbers in binary with three digits:

| x | result before | x | result after | What the result contains |
|---|---|---|---|---|
| 4 | `000` | `100` | `100` (4) | 4 |
| 1 | `100` | `001` | `101` (5) | 4 and 1 |
| 2 | `101` | `010` | `111` (7) | 4, 1 and 2 |
| 1 | `111` | `001` | `110` (6) | 4 and 2: the 1 is gone |
| 2 | `110` | `010` | `100` (4) | 4: the 2 is gone |

The values 5, 7 and 6 mean nothing alone. They are mixtures of open values. Compare the last column with the set in Approach 3: it is the same.

#### Java code

```java title="Approach 4: XOR of all elements (O(n) time, O(1) space)"
class Solution {
    public int singleNumber(int[] nums) {
        int result = 0;
        for (int x : nums) {
            result ^= x;          // the second copy of a value undoes the first one
        }
        return result;
    }
}
```

#### Time complexity

**O(n)** in every case: one XOR per element. That is at most 29,999 operations, far below the rough 10^8 per second.

#### Space complexity

**O(1)**: one `int`. XOR never needs more bits than its inputs, so nothing can overflow.

#### The bridge to the next approach

> "This is optimal for the question. But the switch has only two positions, on and off. If the other values appeared three times, the third copy would flip it on again. For such a variant I go back to the binary table and really count the ones in each column."

### Alternative: Count the ones in each column

#### What I say out loud

> "I look at one bit position at a time and count how many numbers have a 1 there. If the count is odd, the single value has a 1 there. That's the same idea as XOR, written as a count. I'd use it when the other values appear three times, because then I take the count modulo three."

#### Intuition

The table in Approach 4 has a row "ones". XOR keeps only whether this count is odd. Here I compute the count itself. It takes more work, and it can answer more questions.

#### Algorithm

1. For each bit position from 0 to 31, count the numbers that have a 1 there.
2. If the count is odd, set this bit in the result.
3. Return the result.

#### Why it is correct

Each pair adds 0 or 2 to the count of a column. So the count is odd exactly if the single value has a 1 in this column. All 32 columns are treated, also the leftmost one, which holds the sign. So negative values come out right too.

#### Dry run

`[4, 1, 2, 1, 2]`:

| Bit position | Bits of 4, 1, 2, 1, 2 | Ones | Odd? | result after |
|---|---|---|---|---|
| 0 (worth 1) | 0, 1, 0, 1, 0 | 2 | no | `000` |
| 1 (worth 2) | 0, 0, 1, 0, 1 | 2 | no | `000` |
| 2 (worth 4) | 1, 0, 0, 0, 0 | 1 | yes | `100` (4) |
| 3 to 31 | all 0 | 0 | no | `100` (4) |

#### Java code

```java title="Alternative: count the ones per bit position (O(32 n))"
class Solution {
    public int singleNumber(int[] nums) {
        int result = 0;
        for (int bit = 0; bit < 32; bit++) {
            int ones = 0;
            for (int x : nums) {
                ones += (x >>> bit) & 1;          // the bit of x at this position
            }
            if (ones % 2 != 0) result |= 1 << bit;   // % 3 if the others appear three times
        }
        return result;
    }
}
```

#### Time complexity

**O(32 · n)**, which is O(n) because an `int` always has 32 bits. For n = 29,999 that is 959,968 steps, 32 times the work of Approach 4.

#### Space complexity

**O(1)**: three variables.

## 5. Comparison table

n is the length of the array.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count with a second loop | O(n²) | O(n²) | O(1) |
| 2. Sort a copy | O(n log n) | O(n log n) | O(n) |
| 3. Hash set of open values | O(n), if hash codes spread well | worse with many collisions | O(n) |
| 4. XOR of all elements | O(n) | O(n) | O(1) |
| Alternative: count per bit | O(32 · n) = O(n) | O(32 · n) = O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Second loop | Nothing to explain | Quadratic | As a first sentence, or to check others |
| 2. Sort a copy | Easy; equal values stand together | Not linear, needs a copy | If the data is already sorted |
| 3. Hash set | Works for any objects, easy to adapt | Linear memory | If the counts are not a fixed pattern |
| 4. XOR | One pass, one variable | Works only if all others appear an even number of times | The answer to give |
| Alternative: count per bit | Also works for three, five or k copies | 32 passes | If the others appear three times |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. I mention the hash set first, say that it breaks the memory limit, and then go to XOR.

**Is it optimal?** Yes. In the worst case a correct algorithm has to look at essentially every element, because a single unread element can be the answer. So linear time is a lower bound in the worst case, and the memory is constant.

**When another is better in practice:** if the promise "everything else exactly twice" is not reliable, count with a hash map. XOR returns some number for broken input and gives no warning.

**Where to stop:** here. The method is three lines long. Use the remaining time for the reason and for the variants.

## 7. Interview script: code it and test it

### What I say while coding

> "I start `result` with 0, because XOR with 0 changes nothing. That's the empty state: no open value."

> "Then `result ^= x` for each element. No condition and no special case for the first one."

> "I return `result`. The statement promises a single value, so there is nothing else to check."

### Testing out loud

**Example 2 (normal case):** traced in section 4. The results are 4, 5, 7, 6, 4. It returns 4.

**Example 1:** `[2, 2, 1]`: 0 → 2 → 0 → 1. After the pair the result is 0 again. It returns 1.

**One element:** `[1]`: 0 → 1. It returns 1.

**The single value at the end:** `[1, 1, 2]`: 0 → 1 → 0 → 2. It returns 2.

**Zero is the single value:** `[5, 0, 5]`: 0 → 5 → 5 → 0. It returns 0. Reading the 0 changes nothing, and that is right: the 5 is still open.

**Negative value:** `[-7, 3, 3]`. The last eight of the 32 bits:

```text
start            0000 0000      0
^ -7             1111 1001     -7
^  3             1111 1010     -6
^  3             1111 1001     -7
```

It returns −7. The upper 24 bits are ones in all three results, because −7 has ones there and 3 has zeros.

**A value and its negative:** `[-30000, 30000, 30000]`: 0 → −30000 → −32 → −30000. The value −30000 and the value 30000 have different bits, so they do not cancel. It returns −30000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Exactly twice, any order, negative values, constant space |
| First ideas | 6 min | Second loop, sorting, hash set, with time and memory |
| Find XOR | 7 min | "The second copy undoes the first", table of bits |
| Code | 2 min | Three lines |
| Test | 5 min | One element, zero, a negative value |
| Follow-ups | 17 min | Three copies, two single values, broken input |
| Reserve | 5 min | |

The code is so short that the interview is about the reason and the variants. Do not open with "it's XOR". Show how you get there from the hash set.

**When stuck on constant space:** write a small array in binary, one number per line, and count the ones in each column. The pairs give even counts.

**If you have never seen XOR:** say what you need: "an operation where the second copy undoes the first". An interviewer can help with that sentence. You can also write the column count from the Alternative, which needs only `>>>`, `&` and `%`.

## 9. Interviewer challenges

### About the idea

#### The partners are not next to each other. Why can you still say that they cancel?

**What they are testing:** whether you know which property of XOR you use.

**How to reason:** look at one column of bits, and ask what the final bit depends on.

**What I say:** "In each column, the final bit is 1 if an odd number of elements have a 1 there. 'How many' doesn't depend on the order. So the result is the same as if I had moved all partners next to each other, and then each pair is 0."

**Nuance:** in terms of algebra, XOR is commutative and associative. Subtraction is neither. If you alternate plus and minus, the partners cancel only if they stand at positions of different sign.

#### Would it work if every other value appeared four times? And three times?

**What they are testing:** the exact condition behind the trick.

**How to reason:** count how often a light switch is flipped.

**What I say:** "Four times works, and so does every even number. Three times doesn't: two copies cancel and one stays. For `[2, 2, 2, 1]` I would get 2 XOR 1, which is 3, and 3 isn't even in the array. For three copies I count the ones per column modulo three."

**Nuance:** what XOR really returns is the XOR of all values that appear an odd number of times. This is one number, and it equals the answer only if there is one such value.

#### Could you use the sum instead?

**What they are testing:** whether you can judge a similar idea.

**How to reason:** find what has to be known for the sum to help.

**What I say:** "Twice the sum of the different values, minus the sum of the array, is the single value. For `[4, 1, 2, 1, 2]` that is 2 times 7 minus 10, so 4. But to add each different value once I need a set, and that is linear memory again."

**Nuance:** the sum could also overflow in general. Here it can't: 3 · 10^4 values of size 3 · 10^4 give at most 9 · 10^8. XOR has neither problem.

#### The values are between −30,000 and 30,000. Isn't a counting array constant space too?

**What they are testing:** precise use of the term "constant space".

**How to reason:** separate the length of the input from the range of the values.

**What I say:** "With this fixed range, yes: 60,001 counters, whatever n is. It is linear in time as well. But it is constant only because the statement limits the values. With arbitrary `int` values it would need more than four billion counters. And even here, the 60,001 counters are more than the elements of the array."

**Nuance:** when someone says O(1) space, ask what is fixed. Here XOR needs one variable for any range, so the discussion disappears.

## 10. Follow-up questions the interviewer might ask

**"Every other value appears three times."**
Count the ones in each of the 32 columns and take the count modulo 3. I ran the Alternative with `% 3` on `[2, 2, 3, 2]` and got 3, and on `[-5, 7, 7, 7]` and got −5. O(32 · n) time, O(1) space.

**"Two values appear once, all others twice."**
XOR everything. The result is a ^ b for the two single values a and b. It is not 0, because they differ. Take one bit that is 1 in it: there a and b have different bits. Split the array into numbers with and without this bit. Partners always land in the same group. Each group has one single value, so XOR each group alone. For `[1, 2, 1, 3, 2, 5]` the XOR is 6, the lowest 1 is worth 2, and the groups give 3 and 5. O(n) time, O(1) space. The lesson [[a13-xor-tricks|XOR tricks]] has the code.

**"The array is sorted."**
Then a binary search finds the answer. Before the single value, pairs start at even indices, and after it at odd indices. So look at an even index m: if `nums[m] == nums[m + 1]`, the single value is to the right of this pair, otherwise it is at m or to the left. O(log n) time, O(1) space.

**"The numbers arrive one by one, and I ask in between."**
Keep `result` as a running value. At any time it is the XOR of all open values. It is the answer only when exactly one value is open. O(1) per number, O(1) space.

**"The elements are strings."**
Use the hash set from Approach 3: O(total length) expected time and O(total length) space. You can also XOR the characters position by position if you know the longest length, but the set is easier to read.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using XOR when a value can appear three times.** `[2, 2, 2, 1]` gives 3, a value that is not in the array (verified).
- **Offering the hash set as the final answer.** It is linear in time, but the statement also asks for constant space.
- **Thinking that the numbers between two partners disturb them.** They do not. A column only counts its ones.
- **Reading a meaning into the intermediate results.** 5, 7 and 6 in the dry run are mixtures. Only the final result is an answer.

### Implementation mistakes

> [!MISTAKE] Starting with the first element and reading it again
> `int result = nums[0]` followed by a loop over the whole array uses the first element twice. For `[4, 1, 2, 1, 2]` this returns 0 (verified). Start with 0, or start the loop at index 1.

- **`+=` instead of `^=`.** `[2, 2, 1]` gives 5 (verified).
- **Sorted version without a bound check.** With `i < n` as the only condition, `[1]` reads `sorted[1]` and throws an `ArrayIndexOutOfBoundsException` (verified).
- **Sorted version with steps of one.** For `[1, 1, 2]` the comparison of index 1 and index 2 reports a difference and returns 1 (verified). Pairs start at even indices only.
- **A `List<Integer>` in place of the set.** `list.remove(x)` with an `int` removes the element at index x, not the value x. For `[2, 2, 1]` this throws an `IndexOutOfBoundsException` (verified). A list search is also linear, so the method would be quadratic.

## 12. Pattern recognition

**The pattern:** cancel pairs with XOR. One variable holds the "sum" of all open values, and the second copy of a value removes it.

**Signals in the problem statement:**

- Everything appears twice, or an even number of times, with one exception.
- Only one value is asked for.
- Constant extra space is required, and sorting is too slow or not allowed.
- The order of the elements plays no role.

**Related problems in this list:**

- [[nc-missing-number|Missing Number]]: the array and the full range 0..n together contain every value twice, except the missing one.
- [[cses-missing-number|Missing Number (CSES)]]: the same idea with larger input.
- [[nc-find-the-duplicate-number|Find the Duplicate Number]]: looks similar, but there the repeated value is wanted and it may appear many times, so XOR does not fit.
- [[cses-range-xor-queries|Range Xor Queries]]: uses that XOR undoes itself to remove a prefix.
- [[nc-sum-of-two-integers|Sum of Two Integers]]: XOR as an addition without carries.

**Takeaway:** if pairs should disappear, look for an operation that undoes itself. For numbers this is XOR.

## 13. 60-second revision card

**Key insight:** `x ^ x = 0`, `x ^ 0 = x`, and the order does not matter. So all pairs vanish.

**Invariant:** `result` is the XOR of all values read an odd number of times so far.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Single Number: XOR" fragment="public int singleNumber(int[] nums)"
int result = 0;
for (int x : nums) result ^= x;   // pairs cancel
return result;
```

**Main traps:**

- Start with 0, not with `nums[0]` plus a full loop.
- It needs even counts for all other values. Three copies do not cancel.
- `list.remove(int)` removes by index.
- A hash set is linear in time but not constant in space.

**What to say in one breath:** "I XOR all elements into one variable. Two equal numbers give 0, XOR with 0 changes nothing, and the order doesn't matter. So every pair disappears and the single value is left. Linear time and constant space."
