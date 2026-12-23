---
problemId: nc-maximum-product-subarray
title: Maximum Product Subarray
source: neetcode
sourceUrl: https://leetcode.com/problems/maximum-product-subarray/
difficulty: medium
patterns: [1d-dp, dynamic-programming, kadane]
relatedLessons: [a11-1d-dp, a2-kadane, a2-prefix-suffix, a11-state-machine-dp]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array `nums` of integers. Choose one or more neighbours, without gaps, and multiply them. Return the largest product that is possible. A single value counts as its own product.

**Example 1**

- Input: `nums = [2, 3, -2, 4]`
- Output: `6`
- Why: 2 · 3 = 6. If you go on, the −2 makes the product negative, and no second negative value follows.

**Example 2**

- Input: `nums = [-2, 0, -1]`
- Output: `0`
- Why: −2 and −1 would give 2, but the 0 stands between them. The best choice is the 0 itself.

**Example 3** (an extra example)

- Input: `nums = [2, -1, 4, -3, 0, 5]`
- Output: `24`
- Why: 2 · (−1) · 4 · (−3) = 24. The product was already negative, and the −3 turned it into a large positive one.

**What the problem statement guarantees**

- The array has 1 to 2 · 10^4 values.
- Each value is an integer between −10 and 10.
- The product of **every** subarray fits into a 32-bit integer.

The last line is stronger than a promise about the answer alone. Section 3 comes back to it.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. It looks like the problem with the largest sum. Find out where the similarity ends.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all products of Example 3 that end at the −3. Which one is the largest, and what did it look like one step before?
3. Say what a negative value does to a large product and to a very small one.
4. Write the code. Trace it on an array with two negative values, and on one with a zero.
5. Check whether your products can leave the range of `int`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A product of −8 looks like a bad result. For which next value is it the best thing that you could have?

> [!HINT] Hint 2: the kind of tool you need
> For the parts that end at the current value, the largest product alone is not enough to go on. Which second number do you need, so that you are prepared for a negative value?

> [!HINT] Hint 3: almost the whole plan
> Go through the array once and keep the largest and the smallest product of a part that ends here. For a new value x there are three candidates: x alone, x times the old largest, and x times the old smallest. The new largest and the new smallest are the maximum and the minimum of these three. Compute both products before you overwrite anything. The answer is the largest number that you see on the way.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `6`, `0` and `24` for the three examples
- [ ] `[-2]` returns `-2`, and `[0, -2]` returns `0`
- [ ] `[-2, 3, -4]` returns `24`
- [ ] I can say what happens to my two numbers at a zero, and after it
- [ ] I can say why `int` is enough, with the sentence from the statement that I need for it

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose neighbours and multiply them, and I want the largest product. At least one value?

**Interviewer:** Yes.

**Me:** The values are whole numbers, and they can be negative or zero?

**Interviewer:** Yes, from −10 to 10.

**Me:** Then I see two special things compared with sums. A zero makes every product that contains it zero, so it separates the array. And a negative value turns the order around: the largest product becomes the smallest, and the smallest becomes the largest. Let me look at the parts of `[2, -1, 4, -3, 0, 5]` that end at index 3.

```text
index                    0     1     2     3     4     5
value                    2    -1     4    -3     0     5

parts that end at 2:     4    -4    -8          (4 | -1*4 | 2*-1*4)
times -3:              -12    12    24
and alone:              -3
```

**Me:** Before the −3, the largest product was 4 and the smallest one was −8. After it, the winner is 24, and it comes from the −8.

**Interviewer:** So the largest product isn't enough.

**Me:** No. Now the size. With 20,000 values, a product could have thousands of digits.

**Interviewer:** The product of any subarray fits into 32 bits.

**Me:** Of any subarray, and not only of the best one? Good. So every product of neighbours that I compute is safe in an `int`, also the very negative ones. That means as well that the array can't have many values larger than 1 in size between two zeros. The rest must be 1 and −1.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ length ≤ 2 · 10^4 | About 2 · 10^8 parts. Trying all of them is possible, but slow. |
| −10 ≤ value ≤ 10, integers | No fractions. So a product never gets smaller in size by one more factor, unless this factor is 0. |
| Every subarray's product fits into 32 bits | Intermediate products are safe too, as long as they belong to real parts. |
| A single value counts | The answer can be negative, for one negative value alone. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Zeros can appear | A part with a zero has the product 0. After it, a new part begins. |
| The promise is about all subarrays | I may use `int` for the smallest products as well. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the product is needed | The borders would need more variables. |
| The array is not changed | I only read it. |

### Edge cases I will keep in mind

- One negative value: `[-2]` returns −2.
- Zero is better than a negative value: `[0, -2]` and `[-3, 0]` return 0.
- Two negative values before a zero: `[-3, -1, 0, 2]` returns 3.
- One negative value at the front: `[-1, 3]` returns 3.
- Three negative values: `[-2, -3, -2, 2]` returns 12.
- One negative value in the middle: `[2, 4, -5, 3]` returns 8.
- Only 1 and −1: `[1, -1, 1, -1]` returns 1.
- The limit of `int`: −2 followed by thirty times 2. The complete product is −2^31, and the answer is 2^30.

## 4. Think out loud: from first idea to best solution

> "All parts with a running product is my start. Then I try the rule from the sum problem: the value alone, or the value times the best product before. I'll show that this fails, and what is missing. The repair is a second number. In the end I look at the problem from another side, where I only multiply from the left and from the right."

### Approach 1: Try every part with a running product (slow)

#### What I say out loud

> "I fix the start, move the end to the right, and multiply one value in each step. I keep the largest product."

#### Intuition

The product of a part is the product of the part without its last value, times this value. So each part costs one multiplication.

#### Algorithm

1. `best = nums[0]`.
2. For each start, set `product = 1`. For each end from there on, multiply and compare.

#### Why it is correct

The loops visit each pair of first and last index once, and `product` is the product of exactly this part. So the maximum is taken over all parts.

#### Dry run

Example 3, `[2, -1, 4, -3, 0, 5]`.

| from | product for to = from … 5 | best afterwards |
|---|---|---|
| 0 | 2, −2, −8, 24, 0, 0 | 24 |
| 1 | −1, −4, 12, 0, 0 | 24 |
| 2 | 4, −12, 0, 0 | 24 |
| 3 | −3, 0, 0 | 24 |
| 4 | 0, 0 | 24 |
| 5 | 5 | 24 |

It returns `24`, after 21 multiplications. In the first row you can see how −8 jumps to 24.

#### Java code

```java title="Approach 1: try every part with a running product (only for small arrays)"
class Solution {
    public int maxProduct(int[] nums) {
        return growFromEachStart(nums);
    }

    private static int growFromEachStart(int[] nums) {
        int best = nums[0];
        for (int from = 0; from < nums.length; from++) {
            int product = 1;                                // nums[from] * ... * nums[to]
            for (int to = from; to < nums.length; to++) {
                product *= nums[to];
                best = Math.max(best, product);
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)**, where n is the length of the array: n(n + 1)/2 multiplications, 200,010,000 for n = 20,000. By the rough guide of 10^8 simple steps per second, that is about two seconds.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "For sums there is a one-pass solution: the best part that ends here is the value alone, or the value added to the best part that ended one step before. I try the same with products: `endHere = max(x, endHere · x)`. For `[-2, 3, -4]` this gives −2, 3, −4, so the result is 3. But the answer is 24.
>
> Why does it fail? With sums, a better past always gives a better future. With products, a negative x turns the order around. After the 3, the products are 3 and −6. I kept the 3 and threw away the −6. But −6 · −4 = 24.
>
> So which products of the past can become the winner? If x is positive, the largest one. If x is negative, the smallest one. Nothing in between. So two numbers are enough."

### Approach 2: The largest and the smallest product for each end, in tables

#### What I say out loud

> "`high[i]` is the largest product of a part that ends at i, and `low[i]` is the smallest one. For a value x there are three candidates: x alone, x times the old high, x times the old low. The largest of them is the new high, and the smallest is the new low. The answer is the largest high."

#### Intuition

Storing the answers for each end and building on them is **dynamic programming**; [[cses-dice-combinations|Dice Combinations]] introduces it. The rule "alone or continue" comes from **[[a2-kadane|Kadane's algorithm]]**, and [[cses-maximum-subarray-sum|Maximum Subarray Sum]] derives it for sums. New here is that one number per end doesn't say enough about the past.

Think of all products that end at i − 1 as points on a line. Multiplying by x stretches the line. If x is negative, it also flips it. In both cases, the ends of the line stay the ends:

```text
products that end at index 2 (value 4):      -8 ....... -4 ....... 4
                                             low                 high

times -3, the line is flipped:
                                            -12 ....... 12 ...... 24
                                           from 4              from -8
```

Notice that the 24 comes from the old low, and the −12 from the old high. The product in the middle, −4, becomes 12 and stays in the middle.

#### Algorithm

1. `high[0] = low[0] = nums[0]`.
2. For i = 1 … n − 1, with x = `nums[i]`: a = `high[i − 1] · x` and b = `low[i − 1] · x`.
3. `high[i]` is the maximum of x, a and b. `low[i]` is the minimum of x, a and b.
4. Return the largest entry of `high`.

#### Why it is correct

- **The candidates are real:** x, a and b are products of parts that end at i.
- **Nothing is missed:** a part that ends at i is x alone, or p · x, where p is a product that ends at i − 1. We know low ≤ p ≤ high. If x ≥ 0, then low · x ≤ p · x ≤ high · x. If x < 0, then high · x ≤ p · x ≤ low · x. So p · x always lies between a and b, and can't be outside of their range.
- **Zero:** if x is 0, all candidates are 0. After that, the next value x gives the candidates x, 0 and 0. So a new part can start behind the zero without an extra rule.

#### Dry run

Example 3.

| i | x | a = high · x | b = low · x | high[i] | low[i] | best |
|---|---|---|---|---|---|---|
| 0 | 2 | – | – | 2 | 2 | 2 |
| 1 | −1 | −2 | −2 | −1 | −2 | 2 |
| 2 | 4 | −4 | −8 | 4 | −8 | 4 |
| 3 | −3 | −12 | 24 | 24 | −12 | 24 |
| 4 | 0 | 0 | 0 | 0 | 0 | 24 |
| 5 | 5 | 0 | 0 | 5 | 0 | 24 |

It returns `24`.

#### Java code

```java title="Approach 2: the largest and the smallest product for each end, in tables"
class Solution {
    public int maxProduct(int[] nums) {
        int n = nums.length;
        int[] high = new int[n];                            // largest product of a piece that ends at i
        int[] low = new int[n];                             // smallest product of a piece that ends at i
        high[0] = nums[0];
        low[0] = nums[0];
        int best = nums[0];
        for (int i = 1; i < n; i++) {
            int x = nums[i];
            int a = high[i - 1] * x, b = low[i - 1] * x;    // continue one of the two extreme pieces
            high[i] = Math.max(x, Math.max(a, b));
            low[i] = Math.min(x, Math.min(a, b));
            best = Math.max(best, high[i]);
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: two multiplications and five comparisons per value.

#### Space complexity

**O(n)**: two tables with n numbers each.

#### The bridge to the next approach

> "Row i reads only row i − 1. So I can replace the tables by two variables. There is one danger: both new values need both old values. If I overwrite `high` first, then `low` is computed from the new `high`. So I compute the two products first, store them, and only then assign."

### Approach 3: Two running products (recommended)

#### What I say out loud

> "I keep `high` and `low` for the parts that end at the current value. For the next value I compute both products first. Then I take the maximum and the minimum, each together with the value alone."

#### Intuition

It is the last row of the tables. You can read the two variables as two plans: `high` is the plan for the case that no more negative value comes, and `low` is the plan for the case that one comes.

```mermaid title="Example 3: where high and low come from"
flowchart LR
    A["x = 2: high 2, low 2"] --> B["x = -1: high -1, low -2"]
    B --> C["x = 4: high 4, low -8"]
    C --> D["x = -3: high 24 = low * x, low -12 = high * x"]
    D --> E["x = 0: both 0"]
    E --> F["x = 5: high 5 = x alone, low 0"]
```

Notice the change of roles at −3, and the new start behind the zero.

#### Algorithm

1. `high = low = best = nums[0]`.
2. For each further value x:
   - `a = high · x` and `b = low · x`;
   - `high = max(x, a, b)` and `low = min(x, a, b)`;
   - `best = max(best, high)`.
3. Return `best`.

#### Why it is correct

**Invariant:** after index i, `high` and `low` are the largest and the smallest product of a part that ends at i, and `best` is the largest product of a part inside `nums[0..i]`.

It holds for the first value. The step is the one from Approach 2, and it uses only old values, because a and b are computed first. Each part ends at some index, so the maximum over all `high` is the answer.

**The 25-second version to say to the interviewer:**

> "For each index I keep the largest and the smallest product of a part that ends there. I need the smallest one, because a negative value turns it into the largest. For a new value, the candidates are the value alone and the value times each of the two. All other products lie between these two, so they can't win. A zero sets both to zero, and the next value starts alone. One pass, constant memory."

#### Dry run

Example 3.

| x | a | b | Largest is | high | low | best |
|---|---|---|---|---|---|---|
| 2 | – | – | first value | 2 | 2 | 2 |
| −1 | −2 | −2 | x alone | −1 | −2 | 2 |
| 4 | −4 | −8 | x alone | 4 | −8 | 4 |
| −3 | −12 | 24 | b: the old low | 24 | −12 | 24 |
| 0 | 0 | 0 | all are 0 | 0 | 0 | 24 |
| 5 | 0 | 0 | x alone | 5 | 0 | 24 |

It returns `24`.

#### Java code

```java title="Approach 3: two running products (recommended)"
class Solution {
    public int maxProduct(int[] nums) {
        int high = nums[0];                                 // largest product of a piece that ends here
        int low = nums[0];                                  // smallest product of a piece that ends here
        int best = nums[0];
        for (int i = 1; i < nums.length; i++) {
            int x = nums[i];
            int a = high * x, b = low * x;                  // both products, before anything is overwritten
            high = Math.max(x, Math.max(a, b));
            low = Math.min(x, Math.min(a, b));
            best = Math.max(best, high);
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: for n = 20,000, that is about 140,000 multiplications and comparisons.

#### Space complexity

**O(1)**: three variables, and three helpers inside the loop.

#### The bridge to the next approach

> "This is complete. But there is a shorter program that people like to show, and an interviewer may ask why it works. It uses a special property of this problem: whole numbers. An additional factor that is not 0 never makes a product smaller in size. So between two zeros, I want parts that are as long as possible, and only the sign can stop me."

### Alternative: Products from the left and from the right

#### What I say out loud

> "I multiply from the left and remember the largest product. I do the same from the right. After a zero, I start again with 1. The answer is the largest number that I see. This needs a reason, because I only look at parts that begin or end at a border."

#### Intuition

Look at a block between two zeros. All values are whole numbers and not 0, so each has a size of at least 1. A longer part never has a product of a smaller size. Now count the negative values of the block:

- **Even number:** the product of the complete block is positive. Nothing can be larger.
- **Odd number:** the complete product is negative. A part with a positive product must leave out an odd number of negative values. So it leaves out at least the first one or the last one. The largest such parts are everything behind the first negative value, or everything before the last negative value.

```text
block        -2     -3     -2      2        three negative values

                 [  -3     -2      2 ]      behind the first:   12
          [  -2     -3 ]                    before the last:     6
```

Notice that both candidates touch a border of the block. The first one is a product from the right, and the second one a product from the left. So two walks are enough to meet the winner.

#### Algorithm

1. `fromLeft = fromRight = 1`, `best = nums[0]`.
2. For i = 0 … n − 1:
   - if one of the products is 0, set it back to 1;
   - multiply `fromLeft` by `nums[i]`, and `fromRight` by `nums[n − 1 − i]`;
   - compare both with `best`.
3. Return `best`.

#### Why it is correct

- **All compared numbers are real:** each one is the product of a part that starts or ends at a border of its block, or a zero.
- **A positive answer is found:** it lies in one block. By the two cases above, it can be extended to the complete block, to everything behind the first negative value, or to everything before the last one, without getting smaller. The walks meet all three.
- **The answer 0:** if no part has a positive product but there is a zero, the walks reach the zero.
- **A negative answer:** then there is no zero and no positive product. That is possible only for an array with one single negative value, and `best` starts with it.

#### Dry run

Example 3. The right walk starts at the end.

| i | From the left: value, product | From the right: value, product | best |
|---|---|---|---|
| 0 | 2, 2 | 5, 5 | 5 |
| 1 | −1, −2 | 0, 0 | 5 |
| 2 | 4, −8 | −3, −3 (started again) | 5 |
| 3 | −3, 24 | 4, −12 | 24 |
| 4 | 0, 0 | −1, 12 | 24 |
| 5 | 5, 5 (started again) | 2, 24 | 24 |

It returns `24`. The block 2, −1, 4, −3 has two negative values, so both walks find the complete block.

#### Java code

```java title="Alternative: products from the left and from the right"
class Solution {
    public int maxProduct(int[] nums) {
        int n = nums.length;
        int best = nums[0];
        int fromLeft = 1, fromRight = 1;
        for (int i = 0; i < n; i++) {
            if (fromLeft == 0) fromLeft = 1;                // the value before was 0: start behind it
            if (fromRight == 0) fromRight = 1;
            fromLeft *= nums[i];
            fromRight *= nums[n - 1 - i];
            best = Math.max(best, Math.max(fromLeft, fromRight));
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: two multiplications per round.

#### Space complexity

**O(1)**.

**The limit of this version:** it needs values with a size of at least 1, or 0. With fractions it is wrong, because a longer part can get smaller in size: for 0.5, 4, 0.5, the best part is the 4 alone, and neither walk meets it. Approach 3 works with fractions too.

## 5. Comparison table

n = length of the array. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every part with a running product | O(n²) | O(n²), about 2 · 10^8 multiplications | O(1) |
| 2. Largest and smallest, in tables | O(n) | O(n) | O(n) |
| 3. Two running products | O(n) | O(n) | O(1) |
| Alternative: from the left and from the right | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every part with a running product | Certainly right | Slow at the limit | As a reference for tests |
| 2. Largest and smallest, in tables | Each number can be checked | Memory that is not needed | To explain or debug |
| 3. Two running products | The reason is in the code; works for all numbers | Both products must be computed first | The answer |
| Alternative: from the left and from the right | Very short | The reason is not visible; whole numbers only | As a second view, if you can prove it |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It follows from one question: which products of the past can still win? You can develop it in front of the interviewer.

**And the alternative?** It is as fast and as small. But it depends on an argument about signs and whole numbers that you have to give in addition. Without this argument it looks like a trick that you have learned by heart. Mention it at the end, together with the reason.

**Is it optimal?** Yes, up to a constant factor. In the worst case a correct algorithm must look at essentially every value. So Ω(n) is a lower bound.

**Where to stop:** after the tests with a zero and with two negative values. Then talk about the range of the products.

## 7. Interview script: code it and test it

### What I say while coding

> "All three variables start with the first value. With `best = 0`, an array like `[-2]` would return 0."

> "I put the two products into `a` and `b` first. After that, I can overwrite `high` and `low` in any order."

> "The value alone is a candidate in both lines. It matters after a zero, and also when the sign fits better without the past."

> "I don't need a special case for zero. Both numbers become 0, and the next value is compared with 0."

> "`int` is enough, because `a` and `b` are products of real subarrays, and the statement promises that all of them fit."

### Testing out loud

**Example 1 (normal case):** high/low is 2/2, 6/3, −2/−12, 4/−48. The largest high is 6. Returns `6`. Correct.

**Example 2 (a zero between two negative values):** −2/−2, 0/0, 0/−1. Returns `0`. Correct.

**One negative value:** `[-2]`. No loop. Returns `-2`. Correct.

**Zero is better:** `[0, -2]` gives 0/0, 0/−2. `[-3, 0]` gives −3/−3, 0/0. Both return `0`. Correct.

**Two negative values before a zero:** `[-3, -1, 0, 2]` gives −3/−3, 3/−1, 0/0, 2/0. Returns `3`. Correct.

**One negative value at the front:** `[-1, 3]` gives −1/−1, 3/−3. The 3 starts alone. Returns `3`. Correct.

**Three negative values:** `[-2, -3, -2, 2]` gives −2/−2, 6/−3, 6/−12, 12/−24. Returns `12`, the part without the first value. Correct.

**One negative value in the middle:** `[2, 4, -5, 3]` gives 2/2, 8/4, −5/−40, 3/−120. Returns `8`. Correct.

**Only 1 and −1:** `[1, -1, 1, -1]` gives 1/1, −1/−1, 1/−1, 1/−1. Returns `1`. Correct.

**The limit of int:** −2 and thirty times 2. At the end, high is 2^30 and low is −2^31, the smallest `int`. Returns `1073741824`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Zero, negative values, the promise about 32 bits |
| Slow solution | 3 min | All parts, running product |
| Why the rule for sums fails | 5 min | `[-2, 3, -4]` |
| Largest and smallest | 6 min | Three candidates, nothing between can win |
| Code | 4 min | Both products first |
| Trace | 5 min | Example 3 with a zero |
| Challenges | 8 min | Overflow, zero, the other view |
| Follow-ups | 8 min | Borders, fractions, counting |
| Reserve | 2 min | |

**Where the time should go:** into the small example that breaks the rule for sums. The second variable follows from it.

**If you get stuck:**

1. Write down all products that end at each index of `[-2, 3, -4]`, and circle the one that wins in the end.
2. If the zeros confuse you, solve the problem for an array without zeros first. Then check what the code does at a zero.
3. If the result is too large, look for a value that was overwritten too early.

## 9. Interviewer challenges

### About the idea

#### Why are two numbers enough? There are many products that end at the previous index.

**What they are testing:** the proof behind the method.

**How to reason:** take any product p of the past between the two extremes, and multiply it by x.

**What I say:** "Every such p lies between low and high. Multiplying by a fixed x keeps the order or reverses it, but it never moves an inner value to the outside. So the new largest and the new smallest come from the two ends, or from x alone. The inner products can't win now, and by the same argument they can't win later."

**Nuance:** this works because the next step is multiplication by one number. If the rule for the next step depended on something else, such as the length, two numbers might not be enough.

#### What if I swap high and low when x is negative, instead of taking three candidates?

**What they are testing:** whether you recognize the same algorithm in another form.

**How to reason:** for a negative x, high · x is the small product, and low · x is the large one.

**What I say:** "That's the same thing. If x is negative, I swap the two variables. Then `high = max(x, high · x)` and `low = min(x, low · x)`. It saves a comparison and makes the change of roles visible. I find the three candidates easier to check, because no case is needed."

**Nuance:** the swap must happen before the multiplication.

### About the numbers

#### Does the promise that the answer fits into 32 bits protect your `int` variables?

**What they are testing:** whether you read the guarantee exactly, and whether you think about intermediate values.

**How to reason:** find an array with a small answer and a huge negative product.

**What I say:** "A promise about the answer alone would not be enough, because `low` can be much larger in size than the answer. Take nine times 10, and then −3. The answer is 10^9. But the complete product is −3 · 10^9, and as an `int` that becomes 1294967296. My code would return this wrong number. The statement promises more: the product of any subarray fits. So this array is not a legal input. And every number that I compute is the product of a real subarray."

**Nuance:** if only the answer were guaranteed, `long` would repair this example, but not the general case. With 20,000 values, `low` can have thousands of digits. Then you need another idea, for example to limit the numbers at a bound beyond which only the sign matters.

#### Your alternative multiplies from both sides. Isn't it wrong to look only at parts that touch a border?

**What they are testing:** whether you can justify a short solution.

**How to reason:** take a best part inside a block without zeros, and try to extend it.

**What I say:** "In a block without zeros, every value has a size of at least 1. So extending a part never makes the product smaller in size. Only the sign is a problem. If the number of negative values is even, the whole block wins. If it's odd, I must leave out the first or the last negative value, and the rest reaches to the other border. So the winner always touches a border."

**Nuance:** the walk from the right is really needed. For `[-1, 3]`, the products from the left are −1 and −3, and only the right walk finds the 3.

## 10. Follow-up questions the interviewer might ask

**"Return the borders of the best part."**
Let `high` and `low` each carry the start index of their part. If a candidate wins, its start is taken over, or it becomes i for the value alone. Copy start and end at each new record. O(n) time and O(1) space.

**"The values can be fractions, such as 0.5."**
Approach 3 works without a change in the idea, with `double` variables. The proof uses only the order of numbers. The alternative fails, since a longer part can be smaller. O(n) time and O(1) space. Rounding errors and very large values need attention.

**"The products can be larger than any built-in type."**
If the exact number is needed, use `BigInteger`. Then one multiplication costs more, up to O(n) for numbers with O(n) digits and one small factor, so O(n²) time in the worst case and O(n) space. To find only the position of the best part, compare signs and sums of logarithms; close values then need care, because logarithms are rounded.

**"What is the length of the longest part with a positive product?"**
Keep two lengths: the longest part that ends here with a positive product, and the longest one with a negative product. A positive value makes both longer, a negative one makes both longer and swaps them, and a zero sets both to 0. A length for "negative product" that is still 0 stays 0 until a negative value comes. O(n) time and O(1) space. The idea of two lengths that change roles is also in [[nc-longest-turbulent-subarray|Longest Turbulent Subarray]].

**"You may choose any values, without the rule about neighbours."**
Then it is a greedy question. Multiply all values that are not 0. If the number of negative values is odd, leave out the negative one with the smallest size. Check separately for arrays with one value, or with zeros and at most one negative value. O(n) time and O(1) space.

## 11. Common mistakes: reasoning and implementation

Every wrong result below comes from running the mistake.

### Reasoning mistakes

- **Using the rule for sums with one variable.** `[-2, 3, -4]` returns 3 instead of 24, and Example 3 returns 5 instead of 24. Example 1 is still right.
- **Restarting at each negative value.** Two negative values belong together. You only know at the second one that the first one was useful.
- **In the alternative: walking only from the left.** `[-1, 3]` returns −1 instead of 3.
- **Trusting a promise about the answer for all intermediate products.** See the challenge about 32 bits.

### Implementation mistakes

> [!MISTAKE] Overwriting `high` before `low` is computed
> `low` is then built from the new `high`, and values can be used twice. `[-1, -2, -3]` returns `12` instead of `6`. All three examples of this page still give the right result.

> [!MISTAKE] Forgetting the value alone as a candidate
> After a zero, both numbers stay 0 for ever. `[0, 3]` returns `0` instead of `3`.

- **Starting `best` with 0.** `[-2]` returns 0 instead of −2.
- **Returning the last `high`.** The best part can end earlier. Example 1 returns 4 instead of 6.
- **In the alternative: no new start after a zero.** Everything behind the zero becomes 0. `[0, 3, 0]` returns 0 instead of 3.

## 12. Pattern recognition

**The pattern:** the best part that ends here, with more than one stored number, because the next step can turn the order around.

**Signals in the problem statement:**

- "Subarray" together with "product" and negative values.
- A step that reverses the order: a negative factor, or a subtraction.
- A value that resets everything, such as a zero.
- A remark about 32 bits: look at the intermediate values.

**Related problems in this list:**

- [[cses-maximum-subarray-sum|Maximum Subarray Sum]]: the same question for sums, where one number is enough.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: also needs the largest and the smallest value, for another reason.
- [[nc-longest-turbulent-subarray|Longest Turbulent Subarray]]: two lengths that change roles.
- [[nc-product-of-array-except-self|Product of Array Except Self]]: products from the left and from the right.
- [[nc-house-robber|House Robber]]: another one-pass method with two stored numbers.

**Takeaway:** ask which results of the past can still win after **any** next step. Keep all of these, and nothing else.

## 13. 60-second revision card

**Key insight:** a negative value turns the smallest product into the largest one. So keep both extremes.

**Invariant:** `high` and `low` are the largest and the smallest product of a part that ends here, and `best` is the largest product so far.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Maximum Product Subarray: the core" fragment="public int maxProduct(int[] nums)"
int high = nums[0], low = nums[0], best = nums[0];
for (int i = 1; i < nums.length; i++) {
    int a = high * nums[i], b = low * nums[i];
    high = Math.max(nums[i], Math.max(a, b));
    low = Math.min(nums[i], Math.min(a, b));
    best = Math.max(best, high);
}
return best;
```

**Main traps:**

- Compute both products before you overwrite one of the variables.
- The value alone is always a candidate, above all after a zero.
- Start with the first value and not with 0.
- `int` is safe because the promise covers every subarray, and not only the answer.

**What to say in one breath:** "For each index I keep the largest and the smallest product of a part that ends there. A new value x offers x alone, x times high and x times low, and I take the maximum and the minimum of these. All other products lie between them. Zeros reset both, and the next value starts alone. The best high is the answer. O(n) time and constant space, and `int` is enough because every subarray's product fits."
