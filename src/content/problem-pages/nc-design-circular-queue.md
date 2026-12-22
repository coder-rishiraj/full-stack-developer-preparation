---
problemId: nc-design-circular-queue
title: Design Circular Queue
source: neetcode
sourceUrl: https://leetcode.com/problems/design-circular-queue/
difficulty: medium
patterns: [linked-list, queue]
relatedLessons: [a5-queue, a5-deque, a4-singly-linked-lists, a14-edge-cases, a14-clean-coding]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

Build a first-in, first-out queue that can never hold more than `k` numbers. The class is called `MyCircularQueue`, and `k` is given to its constructor.

| Method | What it does | When it cannot |
|---|---|---|
| `enQueue(value)` | Adds `value` at the back, returns `true` | Queue is full: changes nothing, returns `false` |
| `deQueue()` | Removes the front number, returns `true` | Queue is empty: returns `false` |
| `Front()` | Returns the front number | Queue is empty: returns `-1` |
| `Rear()` | Returns the last number | Queue is empty: returns `-1` |
| `isEmpty()`, `isFull()` | Report the state | |

Note that `deQueue()` returns whether it worked, not the number it removed.

**Example 1** (from the statement, `k = 3`)

| Call | Returns | Queue afterwards (front → back) |
|---|---|---|
| `enQueue(1)`, `enQueue(2)`, `enQueue(3)` | `true` each | 1, 2, 3 |
| `enQueue(4)` | `false`, the queue is full | 1, 2, 3 |
| `Rear()` | `3` | 1, 2, 3 |
| `isFull()` | `true` | 1, 2, 3 |
| `deQueue()` | `true` | 2, 3 |
| `enQueue(4)` | `true`, there is room again | 2, 3, 4 |
| `Rear()` | `4` | 2, 3, 4 |

**Example 2** (an extra example, `k = 1`)

- A new queue answers `Front()` with `-1`. After `enQueue(5)`, both `Front()` and `Rear()` are `5`, and the queue is full. After `deQueue()` it is empty again.

**What the problem statement guarantees**

- 1 ≤ k ≤ 1000, and 0 ≤ value ≤ 1000. So `-1` is never a stored value.
- At most 3000 calls are made to the methods.
- You may not use the queue class of your language's library.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The code is short, and almost all mistakes happen at two moments: when the queue is empty and when it is full. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a row of three boxes. Play Example 1 on paper with a pencil and an eraser.
3. After the `deQueue()`, look at your drawing. Where is there a free box? Where does the next number want to go?
4. Write the class. Keep the state as small as you can.
5. Test `k = 1`, and test a queue that has been filled and emptied several times.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> When people at the front of a row leave, does everybody else have to move? What could move instead?

> [!HINT] Hint 2: the kind of tool you need
> One array of size `k` is enough. Remember at which index the queue starts. After the last index, continue at index 0.

> [!HINT] Hint 3: almost the whole plan
> Keep `head` (index of the front) and `size` (how many numbers). The first free box is at `(head + size) % k`, and the last number is at `(head + size - 1) % k`. Removing moves `head` one step and lowers `size`. Empty means `size == 0`, full means `size == k`.

**Check yourself before revealing the walkthrough**

- [ ] No method moves stored numbers around
- [ ] An empty queue and a full queue look different in my state
- [ ] `Front()` and `Rear()` return `-1` on an empty queue
- [ ] A failed `enQueue` changes nothing
- [ ] `Rear()` works when the last number sits at index `k − 1` and the next free index is 0

## 3. Interview script: understand the problem (≈2 min)

**Me:** So it's a queue with a fixed capacity `k`. When it's full, `enQueue` refuses and returns false. It doesn't overwrite the oldest number?

**Interviewer:** Right, it refuses.

**Me:** Good to know, because some ring buffers overwrite. And `deQueue` returns a boolean, not the removed number?

**Interviewer:** Yes. To see the number, call `Front` first.

**Me:** `Front` and `Rear` return -1 for an empty queue. Values are never negative, so that's not ambiguous.

**Interviewer:** Correct.

**Me:** May I use an array or build my own linked list?

**Interviewer:** Yes. Only the ready-made queue classes are off limits.

**Me:** Is it used by one thread?

**Interviewer:** One thread for now. We may talk about more later.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ 1000 | The capacity is known at the start, so one array of fixed size is possible. `k = 1` is legal: front and rear are the same box. |
| 0 ≤ value ≤ 1000 | `-1` is free to mean "nothing there". |
| At most 3000 calls | Small enough that every approach here passes. The interview is about doing better than that. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A full queue refuses, it does not overwrite | `enQueue` starts with a check for full |
| `deQueue` returns success, not the number | No need to read the box before leaving it |

### My assumptions

| Assumption | Why I state it |
|---|---|
| One thread calls the methods | No locks. With several threads the answer changes, see section 10. |

### Edge cases I will keep in mind

- `Front`, `Rear` and `deQueue` on a new, empty queue.
- `enQueue` on a full queue.
- `k = 1`, where every `enQueue` fills the queue and every `deQueue` empties it.
- The queue wrapping around: the front near the end of the array and the back at its start.
- Emptying the queue completely and using it again.

## 4. Think out loud: from first idea to best solution

> "I'll start with the version I can't get wrong, see what each call costs, and remove that cost."

All approaches solve the problem and pass the limits. Every dry run uses Example 1.

### Approach 1: Array with shifting

#### What I say out loud

> "I keep the queue at the beginning of an array: front at index 0. Adding is easy. After a removal, everybody moves one place forward."

#### Intuition

This is a row of people at a counter. The first one leaves, and the whole row takes a step.

#### Algorithm

- `enQueue`: if there is room, write at index `size` and increase `size`.
- `deQueue`: if not empty, copy every number one place to the left and decrease `size`.
- `Front` is index 0, `Rear` is index `size − 1`.

#### Why it is correct

After every call the queue is exactly `items[0 .. size − 1]` in arrival order. Adding writes behind the last number. Shifting drops index 0 and keeps the order of the rest. So the front is always the oldest number.

#### Dry run

| Call | items (only the used part) | size | Returns |
|---|---|---|---|
| `enQueue(1)`, `(2)`, `(3)` | 1 2 3 | 3 | `true` each |
| `enQueue(4)` | 1 2 3 | 3 | `false` |
| `Rear()` | 1 2 3 | 3 | `3` |
| `isFull()` | 1 2 3 | 3 | `true` |
| `deQueue()` | 2 3, after two copies | 2 | `true` |
| `enQueue(4)` | 2 3 4 | 3 | `true` |
| `Rear()` | 2 3 4 | 3 | `4` |

#### Java code

```java title="Approach 1: array with shifting"
class MyCircularQueue {
    private final int[] items;
    private int size = 0;                        // items[0 .. size - 1], front at index 0

    public MyCircularQueue(int k) {
        items = new int[k];
    }

    public boolean enQueue(int value) {
        if (isFull()) return false;
        items[size++] = value;
        return true;
    }

    public boolean deQueue() {
        if (isEmpty()) return false;
        for (int i = 1; i < size; i++) {
            items[i - 1] = items[i];             // everybody moves one place forward
        }
        size--;
        return true;
    }

    public int Front() {
        return isEmpty() ? -1 : items[0];
    }

    public int Rear() {
        return isEmpty() ? -1 : items[size - 1];
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isFull() {
        return size == items.length;
    }
}
```

#### Time complexity

`deQueue` is **O(size)**, at most O(k). Everything else is O(1). With 3000 calls and `k = 1000`, that is about a million copies in total, so it still passes.

#### Space complexity

**O(k)** for the array, and O(1) extra per call.

#### The bridge to the next approach

> "The copies don't change the queue. They only make the front sit at index 0 again. Nobody asked for that. Instead of moving everybody forward, I can move the mark that says where the front is."

### Approach 2: Moving front in a long array

#### What I say out loud

> "I keep two marks: head at the front, tail at the next free box. Removing moves head, adding moves tail. Nothing is copied. The marks only go forward, so I need a box for every number ever added. The constraints say at most 3000 calls, so 3000 boxes are enough."

#### Intuition

The counter moves along the row, and the people stay where they are.

```text
 index    0    1    2    3    4   …
          1    2    3    4
               ↑              ↑
               head           tail        1 is still stored, but nobody will look at it
```

#### Algorithm

- `enQueue`: if `tail − head < k`, write at `tail` and move `tail` on.
- `deQueue`: if `head < tail`, move `head` on.
- `Front` is `items[head]`, `Rear` is `items[tail − 1]`.

#### Why it is correct

The queue is `items[head .. tail − 1]`. Its length is `tail − head`, which is compared with `k`. There are at most 3000 calls, so `tail` never passes 3000, and every write is inside the array.

#### Dry run

| Call | head | tail | Queue | Returns |
|---|---|---|---|---|
| `enQueue(1)`, `(2)`, `(3)` | 0 | 3 | 1 2 3 | `true` each |
| `enQueue(4)` | 0 | 3 | 1 2 3 | `false` |
| `Rear()` | 0 | 3 | 1 2 3 | `3` |
| `isFull()` | 0 | 3 | 1 2 3 | `true` |
| `deQueue()` | 1 | 3 | 2 3 | `true` |
| `enQueue(4)` | 1 | 4 | 2 3 4 | `true` |
| `Rear()` | 1 | 4 | 2 3 4 | `4` |

#### Java code

```java title="Approach 2: moving front, no reuse"
class MyCircularQueue {
    private static final int MAX_CALLS = 3000;   // from the constraints: at most 3000 calls
    private final int[] items = new int[MAX_CALLS];
    private final int capacity;
    private int head = 0;                        // index of the front element
    private int tail = 0;                        // index of the next free slot

    public MyCircularQueue(int k) {
        capacity = k;
    }

    public boolean enQueue(int value) {
        if (isFull()) return false;
        items[tail++] = value;
        return true;
    }

    public boolean deQueue() {
        if (isEmpty()) return false;
        head++;                                  // the slot behind head is never used again
        return true;
    }

    public int Front() {
        return isEmpty() ? -1 : items[head];
    }

    public int Rear() {
        return isEmpty() ? -1 : items[tail - 1];
    }

    public boolean isEmpty() {
        return head == tail;
    }

    public boolean isFull() {
        return tail - head == capacity;
    }
}
```

#### Time complexity

**O(1)** for every method.

#### Space complexity

**O(C)**, where C is the number of calls, even for `k = 1`. This only works because the statement limits the calls. A queue in a real service would run out of boxes sooner or later.

#### The bridge to the next approach

> "Fast, but it depends on a limit that a real queue doesn't have, and it wastes the boxes behind head. I need memory that follows the current size. One way: create a box when a number arrives, and drop it when it leaves. That's a linked list."

### Approach 3: Singly linked list

#### What I say out loud

> "Each number gets its own node. I remove at the head and add at the tail, so I keep a reference to both ends. A counter tells me when I've reached k."

#### Intuition

Removing at the head of a singly linked list is one step. Adding at the tail is one step too, if I remember the last node. A queue needs exactly these two operations. The other direction would not work: removing the last node needs the node before it.

#### Algorithm

- `enQueue`: if there is room, create a node. Attach it behind `tail`, or make it the `head` if the queue was empty. It becomes the new `tail`.
- `deQueue`: if not empty, `head = head.next`. If the queue is now empty, clear `tail`.
- `Front` is `head.value`, `Rear` is `tail.value`.

#### Why it is correct

The list from `head` to `tail` holds the queue in arrival order. New nodes go behind the last one, and only the first one is removed. `size` counts the nodes, so "full" and "empty" are exact.

#### Dry run

| Call | List | size | Returns |
|---|---|---|---|
| `enQueue(1)`, `(2)`, `(3)` | 1 → 2 → 3 | 3 | `true` each |
| `enQueue(4)` | 1 → 2 → 3 | 3 | `false` |
| `Rear()` | 1 → 2 → 3 | 3 | `3` |
| `isFull()` | 1 → 2 → 3 | 3 | `true` |
| `deQueue()` | 2 → 3 | 2 | `true` |
| `enQueue(4)` | 2 → 3 → 4 | 3 | `true` |
| `Rear()` | 2 → 3 → 4 | 3 | `4` |

#### Java code

```java title="Approach 3: singly linked list"
class MyCircularQueue {
    private static final class Node {
        final int value;
        Node next;

        Node(int value) {
            this.value = value;
        }
    }

    private final int capacity;
    private int size = 0;
    private Node head = null;                    // front element
    private Node tail = null;                    // last element

    public MyCircularQueue(int k) {
        capacity = k;
    }

    public boolean enQueue(int value) {
        if (isFull()) return false;
        Node node = new Node(value);
        if (isEmpty()) {
            head = node;
        } else {
            tail.next = node;
        }
        tail = node;
        size++;
        return true;
    }

    public boolean deQueue() {
        if (isEmpty()) return false;
        head = head.next;
        size--;
        if (size == 0) tail = null;              // do not keep the removed node alive
        return true;
    }

    public int Front() {
        return isEmpty() ? -1 : head.value;
    }

    public int Rear() {
        return isEmpty() ? -1 : tail.value;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isFull() {
        return size == capacity;
    }
}
```

#### Time complexity

**O(1)** for every method.

#### Space complexity

**O(size)**, at most O(k). Each number needs a node object with a value and a reference, which is several times the 4 bytes of an array entry, and every `enQueue` creates garbage for later.

#### The bridge to the next approach

> "This has the right bounds. But the capacity is fixed and known at the start, so creating nodes one by one is work I don't need. Back to one array of size k. In approach 2 the boxes behind head were free and never used again. What if tail, when it reaches the end of the array, continues at index 0?"

### Approach 4: Circular array with head and size (recommended)

#### What I say out loud

> "One array of size k, used as a ring: after the last index comes index 0. I store where the front is and how many numbers there are. The rest follows: the first free box is head + size, modulo k, and the last number is one before that."

#### Intuition

Bend the array into a circle. The queue is an arc on it. Adding makes the arc longer at the back, removing makes it shorter at the front, and the arc slowly travels round. Boxes that the front leaves are free for the back to reach.

```text
 after deQueue and enQueue(4), k = 3

 index    0    1    2
          4    2    3
               ↑ head = 1, size = 3      order: index 1, 2, then 0
```

`head + size` can pass the end of the array, and `% k` brings it back. For example `(1 + 2) % 3 = 0`.

#### Algorithm

- `enQueue`: if `size < k`, write at `(head + size) % k` and increase `size`.
- `deQueue`: if `size > 0`, set `head = (head + 1) % k` and decrease `size`.
- `Front` is `items[head]`, `Rear` is `items[(head + size − 1) % k]`.

#### Why it is correct

**The invariant:** the queue, from front to back, is in the boxes `head, head + 1, …, head + size − 1`, all taken modulo k.

- **Adding** writes to the box after the last one. Since `size < k`, that box is not part of the arc, so nothing is overwritten.
- **Removing** makes the arc start one box later. The order of the others does not change.
- **Empty and full** are `size == 0` and `size == k`. They cannot be confused, because `size` is stored.

**The 25-second version to say to the interviewer:**

> "The queue is an arc on a ring of k boxes. I store its start and its length. Adding writes right behind the arc, and the check for full means that box is free. Removing moves the start by one. All indices are taken modulo k, so freed boxes are used again. Each method does a constant number of steps."

#### Dry run

| Call | items (index 0, 1, 2) | head | size | Returns |
|---|---|---|---|---|
| `enQueue(1)`, `(2)`, `(3)` | 1 2 3 | 0 | 3 | `true` each |
| `enQueue(4)` | 1 2 3 | 0 | 3 | `false` |
| `Rear()` | 1 2 3 | 0 | 3 | `items[(0+3−1)%3]` = `3` |
| `isFull()` | 1 2 3 | 0 | 3 | `true` |
| `deQueue()` | 1 2 3 (the 1 is no longer part of the queue) | 1 | 2 | `true` |
| `enQueue(4)` | 4 2 3 | 1 | 3 | `true`, written at (1+2)%3 = 0 |
| `Rear()` | 4 2 3 | 1 | 3 | `items[(1+3−1)%3]` = `4` |

#### Java code

```java title="Approach 4: circular array with head and size (recommended)"
class MyCircularQueue {
    private final int[] items;
    private int head = 0;                        // index of the front element
    private int size = 0;                        // number of elements

    public MyCircularQueue(int k) {
        items = new int[k];
    }

    public boolean enQueue(int value) {
        if (isFull()) return false;
        items[(head + size) % items.length] = value;     // first free slot, wrapping around
        size++;
        return true;
    }

    public boolean deQueue() {
        if (isEmpty()) return false;
        head = (head + 1) % items.length;
        size--;
        return true;
    }

    public int Front() {
        return isEmpty() ? -1 : items[head];
    }

    public int Rear() {
        return isEmpty() ? -1 : items[(head + size - 1) % items.length];
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isFull() {
        return size == items.length;
    }
}
```

#### Time complexity

**O(1)** in the worst case for every method: a comparison, an addition and a remainder. Creating the array is O(k), once.

#### Space complexity

**O(k)**: one array and two integers. No memory is allocated after the constructor.

#### The bridge to the next approach

> "I'd stop here. There's one well-known variant worth knowing: it stores head and tail and no size. Then an empty queue and a full queue both have head equal to tail, and one extra box solves that."

### Approach 5: Circular array with one spare box

#### What I say out loud

> "I keep head and tail, as in approach 2, but on a ring. If the ring had k boxes, 'tail equals head' could mean empty or full. So I take k + 1 boxes and never fill the last one. Empty is tail equals head. Full is: one more step of tail would reach head."

#### Intuition

The gap between the back and the front must stay visible. One box that always remains free keeps the two ends apart.

#### Algorithm

- `next(i)` is `i + 1`, or 0 at the end of the array.
- `enQueue`: if `next(tail) != head`, write at `tail` and set `tail = next(tail)`.
- `deQueue`: if `head != tail`, set `head = next(head)`.
- `Rear` is the box before `tail`: `(tail + length − 1) % length`.

#### Why it is correct

The queue is the arc from `head` up to, but not including, `tail`. On a ring with k + 1 boxes its length is between 0 and k, so each of the k + 1 possible lengths belongs to its own distance from `head` to `tail`. No two states look the same.

#### Dry run

Four boxes for `k = 3`. A dot is the spare box.

| Call | items (index 0–3) | head | tail | Returns |
|---|---|---|---|---|
| `enQueue(1)`, `(2)`, `(3)` | 1 2 3 · | 0 | 3 | `true` each |
| `enQueue(4)` | 1 2 3 · | 0 | 3 | `false`: next(3) = 0 = head |
| `Rear()` | 1 2 3 · | 0 | 3 | `3` |
| `isFull()` | 1 2 3 · | 0 | 3 | `true` |
| `deQueue()` | · 2 3 · | 1 | 3 | `true` |
| `enQueue(4)` | · 2 3 4 | 1 | 0 | `true` |
| `Rear()` | · 2 3 4 | 1 | 0 | index (0+4−1)%4 = 3, so `4` |

#### Java code

```java title="Approach 5: circular array with one spare box"
class MyCircularQueue {
    private final int[] items;                   // k + 1 slots, one always stays free
    private int head = 0;                        // index of the front element
    private int tail = 0;                        // index of the next free slot

    public MyCircularQueue(int k) {
        items = new int[k + 1];
    }

    public boolean enQueue(int value) {
        if (isFull()) return false;
        items[tail] = value;
        tail = next(tail);
        return true;
    }

    public boolean deQueue() {
        if (isEmpty()) return false;
        head = next(head);
        return true;
    }

    public int Front() {
        return isEmpty() ? -1 : items[head];
    }

    public int Rear() {
        return isEmpty() ? -1 : items[(tail + items.length - 1) % items.length];
    }

    public boolean isEmpty() {
        return head == tail;
    }

    public boolean isFull() {
        return next(tail) == head;
    }

    private int next(int index) {
        return index + 1 == items.length ? 0 : index + 1;
    }
}
```

#### Time complexity

**O(1)** in the worst case for every method.

#### Space complexity

**O(k)**: k + 1 boxes and two integers.

## 5. Comparison table

k is the capacity, `size` the current number of elements, C the total number of calls. No approach uses randomness, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Array with shifting | O(size) for `deQueue`, O(1) otherwise | O(k) for `deQueue` | O(k) |
| 2. Moving front, no reuse | O(1) | O(1) | O(C) |
| 3. Singly linked list | O(1) | O(1) | O(size), one object per element |
| 4. Ring with head and size | O(1) | O(1) | O(k) |
| 5. Ring with a spare box | O(1) | O(1) | O(k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Array with shifting | Hardest to get wrong | Copies on every removal | Very small k, or as a reference for tests |
| 2. Moving front, no reuse | No wrap-around | Memory grows with the calls | Short-lived queues with a known number of additions, such as BFS |
| 3. Singly linked list | Memory follows the size | An object per element, poor locality | Large capacity that is rarely used, or no capacity at all |
| 4. Ring with head and size | No copies, no garbage, empty and full are plain | Remainder arithmetic | The answer to give |
| 5. Ring with a spare box | Each index is changed by one side only | One unused box, "full" needs a thought | One producer thread and one consumer thread |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the ring with `head` and `size` (Approach 4). Every index is one short formula, and "empty" and "full" need no trick.

**Is it optimal?** Yes. Every call must do some work, so O(1) is the best bound per call. Storing k arbitrary numbers needs space for k numbers.

**When another approach is better in practice:** the linked list if the capacity is large and the queue is usually short, since it allocates only what it holds. The spare box if one thread adds and another one removes (section 10).

**When to stop:** once the wrap-around test passes. Replacing `%` by a comparison is a detail to mention, not to spend time on.

## 7. Interview script: code it and test it

### What I say while coding

> "Two fields besides the array: head and size. I don't store tail, because it can be computed, and a stored value could get out of step."

> "Each method that can fail starts with its check: enQueue asks isFull, the others ask isEmpty. That also protects the size minus one in Rear."

> "The write position is head plus size, modulo the length. I write first and increase size afterwards."

> "In deQueue I don't erase the old number. It's outside the arc, and nobody reads it. With objects instead of ints, I would set it to null so that it can be garbage collected."

### Testing out loud

**Normal case, Example 1:** the table in Approach 4. The interesting call is the last `enQueue(4)`, which wraps to index 0.

**New queue:** `size` is 0, so `Front()` and `Rear()` return -1 and `deQueue()` returns false. No index is computed.

**`k = 1`:** `enQueue(5)` writes at (0+0)%1 = 0. `isFull()` is true, `Front()` and `Rear()` both read index 0. `deQueue()` sets head to (0+1)%1 = 0 and size to 0. The next `enQueue(6)` writes at index 0 again.

**Full queue:** with `k = 3` and 1, 2, 3 stored, `enQueue(4)` returns false, and `Rear()` is still 3.

**Several rounds:** with `k = 2`, add 1 and 2, then repeat "remove, add" for 3, 4, 5. `head` goes 1, 0, 1, and the queue is 4, 5 at the end.

**Empty and reuse:** with `k = 2`, add 1, remove it, and add 2. `head` is 1, `size` is 1, and both `Front()` and `Rear()` return 2.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand | 2 min | Full refuses, `deQueue` returns a boolean, -1 when empty |
| First ideas | 4 min | Shifting, then moving marks, and why the boxes behind the front should be reused |
| Choose the state | 3 min | `head` and `size`, and how empty differs from full |
| Code | 5 min | Six short methods |
| Test | 4 min | Example 1 with the wrap-around, `k = 1`, empty |
| Discussion | the rest | Spare box, two threads, growing |

**Where the time should go:** choosing the state. Say how your fields tell empty from full before you write a method.

**If you are stuck:** draw the ring for `k = 3` and mark the arc after each call. Read the index formulas off the drawing.

## 9. Interviewer challenges

### About the state

#### Why not store both `head` and `tail` with k boxes?

**What they are testing:** whether you see the ambiguity before it becomes a bug.

**How to reason:** list the states. With k boxes, `head` and `tail` have k possible distances, but a queue has k + 1 possible lengths, 0 to k.

**What I say:** "There are k + 1 lengths and only k distances, so two lengths must look the same: empty and full both give head equal to tail. I need one more piece of information. That's the size, a spare box, or a flag."

**Nuance:** storing `head`, `tail` and `size` works as well, but `tail` is then redundant, and every method has to keep three fields consistent.

#### Why does `Rear` in the spare-box version add the length before the remainder?

**What they are testing:** how `%` treats negative numbers in Java.

**How to reason:** put `tail = 0` into `(tail - 1) % length`.

**What I say:** "In Java, -1 % 4 is -1, not 3, because the remainder takes the sign of the left operand. So I add the length first: (0 + 4 - 1) % 4 is 3. The other way is Math.floorMod."

**Nuance:** in the version with `head` and `size`, `head + size - 1` is never negative, because the empty case returns earlier.

### About cost

#### Is the remainder operation slow?

**What they are testing:** whether you know what matters and what does not.

**How to reason:** compare it with the alternatives, and with the cost of the rest of the method.

**What I say:** "An integer division takes more processor cycles than an addition, but we're talking about nanoseconds. If a profile showed it, I'd replace it by a comparison, 'if the index equals the length, set it to 0', as in my next method. With a capacity that is a power of two, a bit mask does the same."

**Nuance:** Java's own `ArrayDeque` is a ring too. Its implementation has used a bit mask in older versions and comparisons in newer ones; the documentation promises neither.

#### Why is the linked list not better, if it also has O(1) methods?

**What they are testing:** whether you look beyond the big-O.

**How to reason:** compare the memory per element and what happens on each call.

**What I say:** "Same bounds, larger constants. Each node is an object with a header, a value and a reference, and each addition allocates one. The array is a single block, and neighbours in the queue are neighbours in memory."

**Nuance:** if `k` were a million and the queue usually held ten numbers, the list would use far less memory.

## 10. Follow-up questions the interviewer might ask

**"Make it grow instead of refusing."**
When full, create an array of twice the size and copy the numbers in queue order, starting at `head`, to index 0 onwards. Then `head = 0`. One growth costs O(size), but it happens rarely enough that additions are O(1) amortised.

**"Overwrite the oldest number when full."**
On a full `enQueue`, write at `head` (which equals the write position when full) and move `head` one step. `size` stays k. This is how a log of "the last k events" works.

**"One thread adds, another one removes."**
Use the spare-box form. Only the producer changes `tail` and only the consumer changes `head`, so neither field has two writers. In Java both must be `volatile` (or atomic), so that the number written into the box is visible before the new `tail` is. With `size`, both threads would write the same field, and updates could get lost.

**"Several producers and consumers, and they should wait instead of failing."**
Use one lock with two conditions, "not full" and "not empty". That is what `ArrayBlockingQueue` in the Java library offers.

**"Allow adding and removing at both ends."**
The same ring works. Adding at the front moves `head` to `(head - 1 + k) % k`. That is LeetCode's "Design Circular Deque".

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing that "circular" is a special data structure.** It is a normal array. Only the index calculation is circular.
- **Choosing `head` and `tail` without saying how full differs from empty.** Decide this first. The methods follow from it.
- **Clearing boxes in `deQueue`** by writing 0 or -1. It does nothing for the queue. Worse is using a marker value to detect empty boxes, which fails when the marker is a legal value: 0 is legal here.

### Implementation mistakes

I ran each of these on Example 1.

> [!MISTAKE] Forgetting the remainder when writing
> `items[head + size] = value` throws an `ArrayIndexOutOfBoundsException` (index 3) at the second `enQueue(4)`. Tests that never remove anything do not find it.

> [!MISTAKE] `(tail - 1) % length` in `Rear`
> In the spare-box version, `tail` is 0 at the last call of Example 1. `-1 % 4` is `-1`, and the read throws an `ArrayIndexOutOfBoundsException`.

> [!MISTAKE] k boxes with `head == tail` as the test for empty
> After three additions with `k = 3`, `tail` is back at 0. `isEmpty()` returns true for a full queue, and `Rear()` returns -1 instead of 3.

- **Decreasing `size` before the check in `deQueue`.** On an empty queue the size becomes -1, and the following calls work with wrong positions.
- **Leaving `tail` on the removed node in the linked list.** If "empty" is tested with `tail == null`, the queue looks non-empty after its last number has left.

## 12. Pattern recognition

**The pattern:** a ring buffer. A fixed array, a start and a length, with indices modulo the capacity.

**Signals in the problem statement:**

- A fixed maximum size known in advance.
- Adding at one end and removing at the other, both in constant time.
- "Reuse the space", "last k events", "buffer between two parts of a program".

**Related problems in this list:**

- [[nc-implement-queue-using-stacks|Implement Queue using Stacks]]: a queue again, built from a different part.
- [[nc-implement-stack-using-queues|Implement Stack using Queues]]: the opposite construction.
- [[nc-rotate-array|Rotate Array]]: the same modulo arithmetic on indices.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: needs a double-ended queue, which is usually a ring inside.
- [[nc-min-stack|Min Stack]]: another small class where choosing the stored state is the whole problem.

**Takeaway:** when elements would have to move, move the start index instead. Then check that your fields can tell empty from full.

## 13. 60-second revision card

**Key insight:** the queue is an arc on a ring. Store where it starts and how long it is.

**Invariant:** the elements are in boxes `head … head + size − 1`, modulo k.

**Complexity:** O(1) worst case per method, O(k) space, no allocation after the constructor.

**Code skeleton:**

```java title="Circular queue, compact version"
class MyCircularQueue {
    private final int[] a;
    private int head, size;

    public MyCircularQueue(int k) { a = new int[k]; }

    public boolean enQueue(int value) {
        if (size == a.length) return false;
        a[(head + size++) % a.length] = value;
        return true;
    }

    public boolean deQueue() {
        if (size == 0) return false;
        head = (head + 1) % a.length;
        size--;
        return true;
    }

    public int Front() { return size == 0 ? -1 : a[head]; }
    public int Rear() { return size == 0 ? -1 : a[(head + size - 1) % a.length]; }
    public boolean isEmpty() { return size == 0; }
    public boolean isFull() { return size == a.length; }
}
```

**Main traps:**

- Write at `(head + size) % k`, read the rear at `(head + size - 1) % k`.
- With `head` and `tail` only, empty and full look the same: add a size or a spare box.
- `-1 % n` is `-1` in Java.
- Check empty before computing an index.

**What to say in one breath:** "One array of size k used as a ring, with the index of the front and the number of elements. Adding writes at head plus size, removing moves head, both modulo k. Empty is size zero, full is size k, and every method is constant time."
