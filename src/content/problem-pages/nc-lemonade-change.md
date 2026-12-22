---
problemId: nc-lemonade-change
title: Lemonade Change
source: neetcode
sourceUrl: https://leetcode.com/problems/lemonade-change/
difficulty: easy
patterns: [greedy, simulation]
relatedLessons: [a10-local-vs-global, a10-sorting-greedy, a1-recursion]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You sell lemonade for $5 a glass. Customers come one after another, in a fixed order, and each buys one glass. Each customer pays with one bill: $5, $10 or $20. You must give the exact change before the next customer comes. At the start you have no money. The array `bills` tells you what each customer pays with. Return `true` if you can give every customer the right change, and `false` otherwise.

**Example 1**

- Input: `bills = [5, 5, 5, 10, 20]`
- Output: `true`
- Why: the first three customers need no change. The fourth gets one $5 bill back. The fifth needs $15, and there is still a $10 bill and a $5 bill for that.

**Example 2**

- Input: `bills = [5, 5, 10, 10, 20]`
- Output: `false`
- Why: the two customers with a $10 bill take both $5 bills. The last customer needs $15, and only two $10 bills are left.

**What the problem statement guarantees**

- 1 ≤ bills.length ≤ 10^5.
- bills[i] is 5, 10 or 20.
- The customers are served in the order of the array.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The code is short, and it is easy to write a version that passes both examples for the wrong reason. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Play Example 2 with paper notes for the bills. Write down what is in your till after each customer.
3. Find the one kind of customer for whom you have a choice. What are the options?
4. Look for a queue where one option fails and the other one works.
5. Only then write code. Test it with a first customer who pays with $10.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> For two of the three bills there is nothing to decide. For the third one there are two ways to give the change. After each way, what is left in the till?

> [!HINT] Hint 2: the kind of tool you need
> Two counters describe the till. Which bill can help in more situations later, a $5 or a $10? Keep that one as long as you can.

> [!HINT] Hint 3: almost the whole plan
> Count the $5 and the $10 bills. For a $10, give one $5. For a $20, give $10 + $5 if you have both, otherwise three $5 bills. If neither is possible, return `false`. After the last customer, return `true`.

**Check yourself before revealing the walkthrough**

- [ ] My method returns `true` for Example 1 and `false` for Example 2
- [ ] It returns `true` for `[5, 5, 5, 5, 10, 20, 10]`
- [ ] It returns `false` for `[10]`
- [ ] I can explain why my choice for a $20 bill is never worse than the other one

## 3. Interview script: understand the problem (≈2 min)

**Me:** Each glass costs 5. So I owe nothing for a $5 bill, $5 for a $10 bill, and $15 for a $20 bill. I start with an empty till. That means a first customer with a $10 bill already fails?

**Interviewer:** Yes. There is nothing to give back.

**Me:** Can I serve the customers in another order, or ask someone to wait?

**Interviewer:** No. One at a time, in the given order.

**Me:** Then the bills I collected are the only thing I have. Is it enough to know how much money is in the till?

**Interviewer:** What do you think?

**Me:** Let me check with the second example. After 5, 5, 10, 10 I have earned 4 times 5, so $20. The last customer needs $15. I have enough money, but it's two $10 bills, so I can't pay exactly $15. So the total is not enough. I have to know which bills I have.

**Interviewer:** Right.

**Me:** Do I ever give back a $20 bill? The largest change is $15, so no. Then two numbers describe the till: how many fives and how many tens. And $15 can be paid as 10 + 5 or as 5 + 5 + 5. That's the only place where I choose.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ bills.length ≤ 10^5 | Any single pass is fast. Trying all combinations of choices is not. |
| bills[i] is 5, 10 or 20 | Only three cases, and only two kinds of change: $5 and $15. |
| No change at the beginning | Both counters start at 0. |
| Fixed order | I cannot sort the array. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A customer who cannot get change ends it | I can return `false` at once. |
| The amount of money alone does not decide | I count fives and tens separately. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array is not changed | I only read it. |
| I may choose which bills I give back | The statement asks only for the correct amount. |

### Edge cases I will keep in mind

- One customer with $5: `true`. One customer with $10 or with $20: `false`.
- A $20 when there are only two fives: `false`.
- A $20 when there are tens but no five, such as `[5, 10, 20]`: `false`.
- A $20 when there are exactly three fives and no ten: `true`.
- A queue where the choice matters: `[5, 5, 5, 5, 10, 20, 10]`.

## 4. Think out loud: from first idea to best solution

> "Only a $20 bill gives me a choice. The direct way is to try both options and see if one of them gets through the whole queue. That can double the work for every $20 bill. Then I compare the two options: one keeps two more fives, the other one keeps a ten. If I can show that the fives are always at least as useful, I never need to try the other option."

### Approach 1: Try both ways to pay $15 (too slow)

#### What I say out loud

> "I write a function that answers: can all customers from position i on be served, with this many fives and tens? For $5 and $10 there is one thing to do. For $20 I try three fives, and if that fails later, I come back and try a ten and a five. It's correct because it tries everything, but it is exponential in the number of $20 bills."

#### Intuition

I don't know yet which way of giving change is better. So I let the computer find out. It takes one option, plays the rest of the queue, and returns to the decision if the rest does not work. This is called **backtracking**.

A function that calls itself for the rest of the problem is called **recursive**. Each call promises one thing: it returns `true` exactly if the customers from i on can be served with the given till. The call may trust this promise for the shorter rest of the queue.

#### Algorithm

`canServe(i, fives, tens)`:

1. If there are no customers left, return `true`.
2. $5: continue with one more five.
3. $10: if there is a five, continue with one five less and one ten more. Otherwise return `false`.
4. $20: if there are three fives, try giving them. If the rest works, return `true`.
5. Otherwise, if there is a ten and a five, try giving these. Return what the rest says.

#### Why it is correct

- **Only valid answers:** it returns `true` only at the end of a queue in which every customer got exact change.
- **Cannot miss a way:** change of $5 can only be one five. Change of $15 can only be three fives, or one ten and one five. Both are tried. So every possible way through the queue is covered.

#### Dry run

`[5, 5, 5, 5, 10, 20, 10]`. The first four customers bring four fives. The rest is this tree:

```mermaid title="The choice at the $20 bill in [5, 5, 5, 5, 10, 20, 10]"
flowchart TD
  A["after four fives: fives 4, tens 0"] -->|"bill 10"| B["fives 3, tens 1"]
  B -->|"bill 20, give 5 + 5 + 5"| C["fives 0, tens 1"]
  B -->|"bill 20, give 10 + 5"| D["fives 2, tens 0"]
  C -->|"bill 10"| X["no five left: false"]
  D -->|"bill 10"| E["fives 1, tens 1: all served"]
```

Notice that both options pay the $20 customer correctly. The difference shows only one customer later.

| Call | i | Bill | fives | tens | What happens |
|---|---|---|---|---|---|
| 1 to 4 | 0 to 3 | 5 | 0 to 3 | 0 | each adds one five |
| 5 | 4 | 10 | 4 | 0 | give one five |
| 6 | 5 | 20 | 3 | 1 | try three fives first |
| 7 | 6 | 10 | 0 | 1 | no five: return `false` to call 6 |
| 8 | 6 | 10 | 2 | 0 | call 6 undid its choice and gave 10 + 5: now a five is there |
| 9 | 7 | none | 1 | 1 | no customers left: `true` |

The undo step needs no code. Each call has its own `fives` and `tens`, so call 6 still has 3 and 1 when call 7 fails.

#### Java code

```java title="Approach 1: try both kinds of change, exponential (only for small n)"
class Solution {
    public boolean lemonadeChange(int[] bills) {
        return canServe(bills, 0, 0, 0);
    }

    /** Can customers i, i+1, ... all be served, starting with these bills in the till? */
    private static boolean canServe(int[] bills, int i, int fives, int tens) {
        if (i == bills.length) return true;
        if (bills[i] == 5) return canServe(bills, i + 1, fives + 1, tens);
        if (bills[i] == 10) return fives >= 1 && canServe(bills, i + 1, fives - 1, tens + 1);
        // A 20: the change is 15, and there are two ways to pay it.
        if (fives >= 3 && canServe(bills, i + 1, fives - 3, tens)) return true;
        return tens >= 1 && fives >= 1 && canServe(bills, i + 1, fives - 1, tens - 1);
    }
}
```

#### Time complexity

**O(n · 2^k)** in the worst case, where n is the number of customers and k the number of $20 bills. Each $20 bill can split the search into two. I counted calls for queues that end in failure: 4m fives, then m tens, then 2m + 1 twenties. For m = 5 (36 customers) it made 291 calls, for m = 10 (71 customers) 61,475, and for m = 14 (99 customers) 4,942,650. Fourteen more customers multiply the work by eight to ten.

#### Space complexity

**O(n)** for the recursion, because there is one waiting call per customer. With n = 10^5 this is a second problem. On my machine a queue of 100,000 fives, which has no choice at all, ended in a `StackOverflowError` with Java's default stack.

#### The bridge to the next approach

> "What is repeated here? Different choices can lead to the same till at the same customer, and then the same rest is played again. I could store results. But first I look at how different the tills can be. Every customer leaves exactly $5 with me, and twenties are useless as change. So after i customers, the fives and tens together are worth the same, no matter what I chose. If one way has one ten less, it has exactly two fives more."

> "So the tills differ only in one thing: how many tens were changed for fives. And two fives can do everything a ten can do, but a ten can't do what a five does. If that's right, one of the two options is always the better one, and I never have to try both."

### Approach 2: Two counters, give the ten first (recommended)

#### What I say out loud

> "I count fives and tens. For a $20 bill I give a ten and a five if I can, and three fives only if I have no ten. A ten is useful for one thing only: change for a $20. A five is useful for every kind of change. So I spend the ten first and keep the fives."

#### Intuition

A rule that takes what looks best at each step, and never comes back to it, is called a **greedy** rule. The lesson [[a10-local-vs-global|local and global choices]] shows how often such rules go wrong. So I compare the candidates on the tests before I trust one.

| Rule | `[5, 5, 10, 10, 20]` | `[5, 5, 5, 5, 10, 20, 10]` |
|---|---|---|
| "The till holds enough money, so it works" | `true` (wrong) | `true` |
| For $20, give three fives if possible | `false` | `false` (wrong) |
| For $20, give a ten and a five if possible | `false` | `true` |

I ran all three. Notice that the second rule passes both examples of the statement. Only the longer queue shows that it is wrong.

#### Algorithm

1. `fives = 0`, `tens = 0`.
2. For each bill:
   - $5: `fives++`.
   - $10: if there is no five, return `false`. Otherwise `fives--`, `tens++`.
   - $20: if there is a ten and a five, give both. Otherwise, if there are at least three fives, give three. Otherwise return `false`.
3. Return `true`.

#### Why it is correct

If the method returns `true`, it has served everybody, so the answer is right. The harder part is `false`: could another way of giving change have worked? I show that it could not.

**Fact 1: every way has a till of the same worth.** Count the worth in units of $5: a five is 1 and a ten is 2. Twenties are never given back, so I leave them out. After the same customers, `fives + 2 · tens` is the same number for every way of giving change:

- $5 adds 1.
- $10 adds 2 and takes 1.
- $20 takes 3, as 2 + 1 or as 1 + 1 + 1.

Which way I choose makes no difference to these sums. So a way with fewer tens has more fives.

**Fact 2: my rule always has at least as many fives as any other way.** Follow my till and the till of another way through the queue. At the beginning both are empty.

- $5 and $10 change the number of fives in both tills by the same amount.
- $20, and I have a ten: I spend one five. The other way spends one or three. I still have at least as many.
- $20, and I have no ten: I spend three fives and still have no ten. My whole till consists of fives. The worth is the same for both, so no till can hold more fives than mine.

**Fact 3: so I can pay whenever the other way can.** For a $10 bill, the other way needs one five, and I have at least as many. For a $20 bill, the other way needs a worth of at least 3 and at least one five. My till has the same worth and at least one five. If I have a ten, I give 10 + 5. If I have none, my worth of 3 or more is all fives, so I have three.

So if my rule fails at some customer, every other way has failed by then too. This kind of proof is called **stays ahead**: at every step the greedy till is at least as good as any other.

**The 25-second version:** "Every customer leaves $5 with me, so all ways of giving change have the same amount in fives and tens. Whoever has fewer tens has more fives. My rule spends tens first, so it always has the most fives possible. A five can do everything that is ever needed. So if some way can pay the next customer, mine can too."

#### Dry run

`[5, 5, 5, 5, 10, 20, 10]`:

| Customer | Bill | Change | fives after | tens after | Why |
|---|---|---|---|---|---|
| 1 to 4 | 5 | none | 4 | 0 | four fives in the till |
| 5 | 10 | 5 | 3 | 1 | one five out, the ten stays |
| 6 | 20 | 10 + 5 | 2 | 0 | there is a ten, so keep the other fives |
| 7 | 10 | 5 | 1 | 1 | one of the saved fives is needed here |

All customers are served: `true`. With three fives for customer 6, the till would be empty of fives when customer 7 arrives.

#### Java code

```java title="Approach 2: two counters, ten first (O(n))"
class Solution {
    public boolean lemonadeChange(int[] bills) {
        int fives = 0, tens = 0;                 // twenties are never used as change
        for (int bill : bills) {
            if (bill == 5) {
                fives++;
            } else if (bill == 10) {
                if (fives == 0) return false;
                fives--;
                tens++;
            } else if (tens > 0 && fives > 0) {  // 15 = 10 + 5: keep the fives if possible
                tens--;
                fives--;
            } else if (fives >= 3) {             // 15 = 5 + 5 + 5
                fives -= 3;
            } else {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n)**: one pass, and for each customer a few comparisons and additions. For n = 10^5 that is some hundred thousand simple operations. At a rough 10^8 per second, this takes no noticeable time.

#### Space complexity

**O(1)**: two counters. The recursion is gone, so the length of the queue is no problem either.

## 5. Comparison table

n is the number of customers, k the number of $20 bills.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try both kinds of change | O(n · 2^k), much less if the first option works | O(n · 2^k) | O(n) for the recursion |
| 2. Two counters, ten first | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try both | Needs no proof; tests other rules | Exponential, deep recursion | As a checker on short queues, or when the bills do not allow a greedy rule |
| 2. Ten first | One pass, two numbers | The rule needs a reason | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. In an interview I name the choice at the $20 bill, say why the ten goes first, and write the loop. I mention the recursion only as the way to check a rule.

**Is it optimal?** Yes. In the worst case the last customer decides, so any correct method has to look at essentially every bill. O(n) time and O(1) space cannot be improved by more than a constant.

**When another is better in practice:** with other kinds of bills the rule may fail (see section 10). Then a search over the possible tills is needed.

**Where to stop:** here. There is nothing left to gain. Use the remaining time for the proof.

## 7. Interview script: code it and test it

### What I say while coding

> "Two counters. I don't count twenties, because I never give one back."

> "For a ten, I check for a five first and return `false` if there is none."

> "For a twenty, the order of the two conditions is the whole idea: first ten plus five, then three fives. The first condition needs both a ten and a five."

> "If neither works, I return `false`. After the loop, everybody was served."

### Testing out loud

**The queue where the choice matters (normal case):** traced in section 4. It returns `true`.

**Example 1:** `[5, 5, 5, 10, 20]`. After three fives: 3 and 0. The ten: 2 and 1. The twenty takes 10 + 5: 1 and 0. It returns `true`.

**Example 2:** `[5, 5, 10, 10, 20]`:

| Bill | fives before | tens before | What happens |
|---|---|---|---|
| 5 | 0 | 0 | take it |
| 5 | 1 | 0 | take it |
| 10 | 2 | 0 | give a five |
| 10 | 1 | 1 | give a five |
| 20 | 0 | 2 | no five: `false` |

**`[5]`:** one five, no change needed. It returns `true`.

**`[10]`:** `fives` is 0. It returns `false` at once.

**`[20]`:** no ten, and 0 is less than 3. It returns `false`.

**`[5, 5, 20]`:** 2 fives, no ten. Two is less than three, so it returns `false`.

**`[5, 10, 20]`:** before the last customer: 0 fives, 1 ten. The first condition fails because there is no five, the second one too. It returns `false`.

**`[5, 5, 5, 20]`:** 3 fives, no ten. It gives all three and returns `true`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Fixed order, empty till, which bills are ever given back |
| First idea | 4 min | Try both options for a $20 bill, and what that costs |
| Compare the options | 6 min | The two rules, a queue that separates them |
| Prove it | 6 min | Same worth, most fives, can always pay |
| Code | 5 min | One loop with three cases |
| Test | 5 min | Both examples, first customer with $10, three fives |
| Follow-ups | 12 min | Other bills, other order, money at the start |
| Reserve | 5 min | |

This is a short problem. The interviewer will often use it as a warm-up, or use the free time to ask about the proof. A quick solution without a reason leaves a weak impression.

**When stuck on which option to take:** play a short queue with both. Put a $10 customer after the $20 customer, and the difference appears.

**When stuck on the proof:** write down the till after each customer for both rules. The column `fives + 2 · tens` is the same in both.

## 9. Interviewer challenges

### About the idea

#### Prove that giving the ten first is never worse.

**What they are testing:** whether you can turn "fives are more flexible" into an argument.

**How to reason:** find something that is equal in all ways of giving change, and compare the rest.

**What I say:** "After the same customers, every way has the same worth in fives and tens. So one ten less means two fives more. My rule has the fewest tens possible, so it has the most fives. For $5 of change I need a five, and I have at least as many as anyone. For $15 I need a five and a worth of $15, and if I have no ten, that worth is all in fives. So I can pay whenever anyone can."

**Nuance:** "a five is more flexible" is the right feeling, but it is not yet a proof. One could object that three fives are many bills to give away. The equal worth answers that.

#### Is it not enough to check that there is enough money in the till?

**What they are testing:** whether you see what the state of the problem is.

**How to reason:** look for a till with enough money and the wrong bills.

**What I say:** "No. After 5, 5, 10, 10 the till holds $20 and the change is $15, but there are only tens. The money in the till says nothing about which bills it consists of. With the check on money alone, Example 2 returns `true`."

**Nuance:** with the greedy rule, two facts together are enough for a $20 bill: a worth of at least $15 in fives and tens, and at least one five.

#### Largest bill first is wrong for some coin problems. Why is it right here?

**What they are testing:** whether you apply greedy rules blindly.

**How to reason:** find the property of 5 and 10 that other values do not have.

**What I say:** "Here a ten can always be replaced by two fives. The large bill is a multiple of the small one. With coins of 1, 3 and 4 and an amount of 6, taking the 4 first leads to three coins, and 3 + 3 needs only two. A 4 can't be replaced by some number of 3s."

**Nuance:** the two questions also differ. Coin problems usually ask for the fewest coins with an unlimited supply. Here the supply is limited and I only need exact change.

### About the code

#### What happens if the first condition checks only for a ten?

**What they are testing:** care with the combination of two resources.

**How to reason:** find a till with a ten and no five.

**What I say:** "Then `[5, 10, 20]` breaks it. Before the last customer there is one ten and no five. The code would give a ten and a five that isn't there, `fives` becomes −1, and the result is `true`. So the condition has to test both."

**Nuance:** another correct form is to test `tens > 0` alone, subtract, and return `false` if `fives` is negative after each customer. The short skeleton in section 13 does that.

## 10. Follow-up questions the interviewer might ask

**"Return the position of the first customer who cannot get change."**
Return the index instead of `false`. The proof says more than the question asked for: when the greedy rule fails, every other way has failed by then too. So this position is the latest that is possible. O(n) time, O(1) space.

**"The till starts with some fives and tens."**
Start the counters with these numbers. The proof compares tills that start equal, and it does not need them to be empty. O(n) time, O(1) space.

**"You may choose the order of the customers."**
Then only the three counts matter: F fives, T tens and W twenties. Serve all $5 customers first, then the $10 customers, then the $20 customers. It works exactly if F ≥ T and the F − T fives that remain cover the twenties: W of them if W ≤ T, otherwise T + 3(W − T). O(n) time to count, O(1) space. I compared this condition with a search over all orders for up to 8 customers.

**"There are also $50 bills."**
The change is $45, and now a twenty can be given back, so I count twenties too. Largest bill first still works, because each bill used as change (5, 10, 20) divides the next larger one. O(n) time, O(1) space. I checked this with random queues against a search over all ways.

**"The bills and the price can be any numbers."**
Then the greedy rule can fail. With a 4 and two 3s in the till and $6 to pay, taking the 4 first leaves $2 that I cannot pay, but 3 + 3 works. In general I have to keep every till that is possible after each customer, or search with memory. The number of tills can grow very quickly with the number of different bills.

**"Give back as few bills as possible."**
For this problem the greedy rule does that at each customer, because 10 + 5 is two bills and 5 + 5 + 5 is three. For arbitrary coins and an unlimited supply this is [[nc-coin-change|Coin Change]], which needs dynamic programming.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Giving three fives first.** `[5, 5, 5, 5, 10, 20, 10]` returns `false` (verified). Both examples of the statement still pass.
- **Checking only the amount of money.** Example 2 returns `true`, and so does `[5, 10, 10]` (verified).
- **Sorting the bills.** The order is part of the input. After sorting, `[10, 5]` returns `true`, although the first customer cannot get change (verified).
- **Saying "greedy" without a reason.** The rule is short, so the interviewer will ask for the argument.

### Implementation mistakes

> [!MISTAKE] Checking for the ten but not for the five
> With `else if (tens > 0)` the counter of fives becomes negative. `[5, 10, 20]` and Example 2 both return `true` (verified).

- **No check in the last branch.** With a plain `else { fives -= 3; }`, `[20]` returns `true` (verified).
- **Forgetting the check for a $10 bill.** `[10]` returns `true` (verified).
- **Counting the twenties as change.** There is no change of $20 or more in this problem.
- **Returning `true` inside the loop.** One served customer says nothing about the next one.

## 12. Pattern recognition

**The pattern:** a simulation with one real choice. The state is a few counters, and a greedy rule makes the choice: spend the resource with fewer uses first, and keep the flexible one.

**Signals in the problem statement:**

- Events come in a fixed order, and each must be handled at once.
- A small state decides everything: here two counters.
- There are different ways to pay the same price.
- One resource can replace the other, but not the other way round.

**Related problems in this list:**

- [[nc-gas-station|Gas Station]]: one pass over a fixed order with a running balance that must not become negative.
- [[nc-jump-game|Jump Game]]: a greedy value that is always at least as good as in any other way.
- [[nc-coin-change|Coin Change]]: also about paying an amount, but there the largest coin first can be wrong.
- [[cses-reading-books|Reading Books]]: a short greedy answer that needs a careful reason.

**Takeaway:** when two choices cost the same, keep what is more flexible. Then prove it by showing that your state is never worse than any other.

## 13. 60-second revision card

**Key insight:** fives and tens together are worth the same in every way of giving change. Fewer tens means more fives, and a five can do everything.

**Invariant:** after each customer, no other way of giving change has more fives in the till.

**Complexity:** O(n) time, O(1) space.

**Code skeleton:**

```java title="Lemonade Change: two counters" fragment="public boolean lemonadeChange(int[] bills)"
int fives = 0, tens = 0;
for (int bill : bills) {
    if (bill == 5) fives++;
    else if (bill == 10) { fives--; tens++; }
    else if (tens > 0) { tens--; fives--; }      // prefer 10 + 5
    else fives -= 3;
    if (fives < 0) return false;                 // a five was missing
}
return true;
```

**Main traps:**

- 10 + 5 before 5 + 5 + 5.
- 10 + 5 needs a ten and a five.
- Enough money is not enough: the bills must fit.
- Do not sort.

**What to say in one breath:** "I count fives and tens. A $10 bill needs one five. For a $20 bill I give a ten and a five if I can, otherwise three fives, otherwise I return `false`. The ten goes first because it can only help with a $20, and a five helps with everything. One pass, two counters."
