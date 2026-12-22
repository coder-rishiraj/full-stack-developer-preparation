---
problemId: nc-serialize-deserialize-tree
title: Serialize/Deserialize Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/serialize-and-deserialize-binary-tree/
difficulty: hard
patterns: [trees, dfs, bfs, design]
relatedLessons: [a6-serialization, a6-binary-trees, a6-dfs, a6-bfs, a6-construction]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A binary tree lives in memory as objects that point to each other. You cannot store such pointers in a file or send them to another computer. So the tree has to become text first, and later a tree again.

Write a class `Codec` with two methods:

- `serialize(root)` turns a tree into one string.
- `deserialize(data)` takes such a string and returns the tree.

The format of the string is your choice. Only one thing is checked: if you write a tree and read the text back, you must get a tree with the same shape and the same values.

The judge shows trees level by level. `null` stands for a missing child.

**Example 1**

- Input: `root = [1, 2, 3, null, null, 4, 5]`
- Output: `[1, 2, 3, null, null, 4, 5]`
- Why: 1 has the children 2 and 3, and 3 has the children 4 and 5. The tree that comes back is the same.

**Example 2**

- Input: `root = []`
- Output: `[]`
- Why: a tree without nodes must survive the round trip too.

**What the problem statement guarantees**

- The tree has between 0 and 10⁴ nodes.
- Every value is between -1000 and 1000.

The statement does not say that the values are different, and it says nothing about the shape.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, try it before you read on. Nobody gives you the format here. Choosing it is the main part of the task, so do not skip this step.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw two different trees that contain the same values. Write your text for both. Are the texts different?
3. Play the reader: cover the drawings and rebuild the trees from the texts alone.
4. Write both methods. Test them only through the round trip.
5. Add a negative value, a value with several digits, and an empty tree.

> [!HINT] Hint 1: a small nudge
> Write the values of a tree in some fixed order. Now find a second tree with the same text. Which information is lost?

> [!HINT] Hint 2: the kind of tool you need
> Write down the missing children as well, with a sign that no value uses. And separate the entries, because values can have a minus sign and several digits.

> [!HINT] Hint 3: almost the whole plan
> Use a queue in both directions. The writer starts with the root. Then it takes a node from the queue and writes its left and its right child: the value, or the sign for "missing". Real children go into the queue. The reader does the same steps, but it takes two entries from the text for each node in its queue and creates the children.

**Check yourself before revealing the walkthrough**

- [ ] A tree with one left child and a tree with one right child give different texts
- [ ] The values -1000, 0 and 12 survive, and so does a tree of equal values
- [ ] The empty tree works in both directions
- [ ] I know what my program does with a chain of 10⁴ nodes
- [ ] Writing two trees and reading them in the other order works with one `Codec` object

## 3. Interview script: understand the problem (≈4 min)

**Me:** I choose the text format myself, and only the round trip counts?

**Interviewer:** Right. Nobody else reads your text.

**Me:** Which values can the nodes have?

**Interviewer:** From -1000 to 1000.

**Me:** So there can be a minus sign, and between one and four digits. Then I need separators. Can the same value appear twice?

**Interviewer:** Nothing excludes it.

**Me:** That's important. I know how to rebuild a tree from its preorder and its inorder list, but that needs different values. If a root 1 has a left child 1, or a right child 1, both lists are the same in both cases. So this isn't an option.

**Interviewer:** What else could you do?

**Me:** I could write down the shape too. Let me first check how large and how deep the tree can be.

**Interviewer:** Up to 10⁴ nodes. No promise about the depth.

**Me:** So a chain with 10⁴ levels is possible. If I use recursion, I have to test that. And the last question: can the reader be a different object than the writer?

**Interviewer:** Yes. One `Codec` writes, another one reads.

**Me:** Then everything must be in the string. I may not remember anything in a field. Let me take a small tree that has the difficult things in it: a negative value, two digits, a value that appears twice, and a node with only a right child.

```text
        5
       / \
     -2   13
       \
        5
```

**Me:** If I write only the values, node first, I get `5,-2,5,13`. From that I can't see that the second 5 hangs on the right of the -2. If I also write a `#` for each missing child, I get this.

> `5,-2,#,5,#,#,13,#,#`

**Me:** Now I play the reader. 5 is the root. -2 is its left child. `#`: the -2 has no left child. 5 is its right child. Two times `#`: this 5 has no children. So the left side of the root is complete, and 13 must be its right child. Two times `#` again, and I'm done. There was never a choice.

**Interviewer:** That's a format. Go on.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 10⁴ nodes | The empty tree needs a text too. A chain gives up to 10⁴ levels. O(n²) characters would be 10⁸. |
| Values from -1000 to 1000 | A minus sign and up to four digits: the entries need separators, or a fixed length. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The format is free | I choose the one that is easiest to read back safely. |
| Values can repeat | A value does not identify a node. Rebuilding from two traversals is not possible. |
| Writer and reader can be different objects | No information may stay in fields. |
| No promise about the depth | I test a chain of 10⁴ nodes in all directions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| `deserialize` only gets texts that my `serialize` wrote | So I do not check for broken input. A real file format would have to. |
| The original tree should stay unchanged | Writing something down should not change it. |
| The result consists of new nodes | A reader on another computer has no access to the old ones. |

### Edge cases I will keep in mind

- The empty tree.
- One node, with the value 0.
- The smallest and the largest value: `[-1000, 1000]`.
- One child on the left, `[1, 2]`, and one child on the right, `[1, null, 2]`.
- Equal values everywhere: `[1, 1, 1, null, 1, 1]`.
- A chain with 10⁴ nodes.

## 4. Think out loud: from first idea to best solution

> "The text must contain the values and the shape. My first idea is to give each node an address. That works, but the addresses get long. Then I write the missing children instead, which costs one sign each. With recursion that's very short. And since the tree can be 10⁴ levels deep, I finish with a version that uses a queue."

n is the number of nodes, and h is the height: the number of nodes on the longest path from the root down.

**The idea that fails: values only.** Before the first approach, look at what a plain list of values loses. I wrote these four trees in preorder (node, left side, right side) and in inorder (left side, node, right side):

| Tree | Preorder | Inorder |
|---|---|---|
| `[1, 2]`: 2 on the left | `1,2,` | `2,1,` |
| `[1, null, 2]`: 2 on the right | `1,2,` | `1,2,` |
| `[1, 1]`: the second 1 on the left | `1,1,` | `1,1,` |
| `[1, null, 1]`: the second 1 on the right | `1,1,` | `1,1,` |

The first two trees have the same preorder. So preorder alone cannot be turned back into a tree. The last two trees have the same preorder *and* the same inorder. So even both lists together are not enough when values repeat. The page [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]] needs different values for this reason.

No clever reader can repair this. If two trees have the same text, the information is gone.

### Approach 1: Give every node an address (long texts for deep trees)

#### What I say out loud

> "Each node has a unique way from the root: a sequence of left and right steps. I write this way in front of the value. So `LR5` means: from the root go left, then right, there is a 5. The reader follows the way and puts the node there."

#### Intuition

A value does not say where its node is. So I write the place next to it, like an address on a letter.

```text
        5              address   value    entry
       / \             (empty)   5        5
     -2   13           L         -2       L-2
       \               LR        5        LR5
        5              R         13       R13
```

Two nodes never have the same address, because at the point where their ways part, one goes left and the other goes right.

The address could also be a number, as in an array that stores a full tree: the root has 1, and the children of node i have 2i and 2i + 1. But these numbers double on each level. In a chain to the left, the 32nd node gets -2147483648 as an `int`, the 33rd gets 0, and the 34th gets 0 again. I tried it: node 34 overwrote node 33. A `long` moves the problem to level 65. Letters do not overflow.

#### Algorithm

**Write:**

1. Walk through the tree in preorder and keep the current way in a buffer.
2. At each node, append the way, the value and a comma to the text.
3. Before going left, append `L` to the way. For the right child, change this letter to `R`. After both children, remove it.

**Read:**

1. Cut the text at the commas.
2. For each entry, follow its letters from the root. The last letter says on which side the new node hangs.
3. Create the node there.

#### Why it is correct

The address and the value of each node are in the text, and together they describe the whole tree. In preorder, a parent is written before its children. So when the reader follows a way, all nodes on it exist already.

No separator is needed between address and value, because an address contains only letters, and a value starts with a digit or a minus sign.

#### Dry run

Writing `[5, -2, 13, null, 5]`. Notice the two undo steps in rows 4 and 5: without them, 13 would get a wrong address.

| Event | Way | Text |
|---|---|---|
| at 5 | (empty) | `5,` |
| go left, at -2 | `L` | `5,L-2,` |
| -2 has no left child; go right, at 5 | `LR` | `5,L-2,LR5,` |
| 5 is done: undo its step | `L` | `5,L-2,LR5,` |
| -2 is done; the root changes `L` to `R`, at 13 | `R` | `5,L-2,LR5,R13,` |
| 13 is done: undo its step | (empty) | `5,L-2,LR5,R13,` |

Reading:

| Entry | Way to the parent | Side | Result |
|---|---|---|---|
| `5` | | | 5 is the root |
| `L-2` | root | left | -2 below 5 |
| `LR5` | root, left: -2 | right | 5 below -2 |
| `R13` | root | right | 13 below 5 |

#### Java code

```java title="Approach 1: give every node an address"
// The judge provides the class TreeNode (val, left, right).
public class Codec {
    // Encodes a tree to a single string.
    public String serialize(TreeNode root) {
        StringBuilder text = new StringBuilder();
        writeWithAddress(root, new StringBuilder(), text);
        return text.toString();
    }

    /** Writes every node of this subtree as address and value; path is the way from the root. */
    private static void writeWithAddress(TreeNode node, StringBuilder path, StringBuilder text) {
        if (node == null) {
            return;
        }
        text.append(path).append(node.val).append(',');
        path.append('L');
        writeWithAddress(node.left, path, text);
        path.setCharAt(path.length() - 1, 'R');
        writeWithAddress(node.right, path, text);
        path.setLength(path.length() - 1);                   // undo: back to this node's own address
    }

    // Decodes your encoded data to tree.
    public TreeNode deserialize(String data) {
        TreeNode start = new TreeNode(0);                    // a helper above the root
        for (String token : data.split(",")) {
            if (token.isEmpty()) {
                return null;                                 // the empty text: no nodes at all
            }
            TreeNode parent = start;
            boolean left = true;                             // the root becomes the left child of start
            int i = 0;
            while (token.charAt(i) == 'L' || token.charAt(i) == 'R') {
                parent = left ? parent.left : parent.right;
                left = token.charAt(i) == 'L';
                i++;
            }
            TreeNode node = new TreeNode(Integer.parseInt(token.substring(i)));
            if (left) {
                parent.left = node;
            } else {
                parent.right = node;
            }
        }
        return start.left;
    }
}
```

#### Time complexity

**O(n · h)** for both methods. The way to a node has up to h - 1 letters. They are written once and followed once.

I counted the characters for n = 10⁴ and one-digit values:

| Tree | Characters |
|---|---|
| All levels full | 133,631 |
| Chain | 50,015,000 |

In a chain, the ways have 0, 1, 2, …, n - 1 letters. That is about n²/2.

#### Space complexity

**O(n · h)** for the text: 50 million characters for a tree of 10⁴ nodes. The text is the output, but its size is the main weakness of this format. Besides the text and its pieces, the writer needs O(h) for the way and the call stack.

#### The bridge to the next approach

> "The addresses repeat themselves. `LR5` contains the address `L` of its parent, and in a chain every address contains all the addresses before it. But the order of the entries already says a lot. In preorder, the next entry is the left child of the last one, unless there is no left child. So all the reader needs is a sign for 'there is nothing here'."

### Approach 2: Preorder with markers for missing children

#### What I say out loud

> "I walk in preorder. For a node I write its value, for a missing child I write a `#`. The reader does the same walk: it takes the next entry. If it's a `#`, this place is empty. Otherwise it creates a node, reads the left side, and then the right side. So both methods have the same shape."

#### Intuition

A **marker** is an entry that is no value. It says: this side ends here. The reader never has to search for the end of a side, because the end is written down.

```mermaid title="The example tree with its markers, in the order of writing"
flowchart TD
    A["1: value 5"] -->|"left"| B["2: value -2"]
    A -->|"right"| C["7: value 13"]
    B -->|"left"| D["3: #"]
    B -->|"right"| E["4: value 5"]
    E -->|"left"| F["5: #"]
    E -->|"right"| G["6: #"]
    C -->|"left"| H["8: #"]
    C -->|"right"| I["9: #"]
```

Read the numbers in order and you get the text `5,-2,#,5,#,#,13,#,#`. Notice that every value has exactly two boxes below it, and every `#` has none.

How many markers are there? Each node has two places for children, so there are 2n places. n - 1 of them hold a node, because every node except the root is somebody's child. The other 2n - (n - 1) = n + 1 places get a marker. So the text has 2n + 1 entries. For 4 nodes that is 9.

The lesson [[a6-serialization|Serialization]] discusses this format and its relatives.

#### Algorithm

**Write** `write(node)`:

1. If the node is missing, append `#,`.
2. Otherwise append the value and a comma, then write the left side, then the right side.

**Read** `read(entries)`:

1. Take the next entry. If it is `#`, return `null`.
2. Otherwise create a node. Its left child is the result of `read`, and its right child is the result of the next `read`.

#### Why it is correct

What a call of `read` promises: *I take exactly the entries of one subtree, and I return this subtree.*

- For `#`, that is one entry and an empty subtree.
- For a value, the writer has put the whole left side behind it and then the whole right side. The first inner call takes exactly the left side, by its promise. So the second one starts exactly at the right side.

At every entry there is only one possible action. So a text cannot stand for two different trees, and the reader gets back the tree that was written.

All calls share one iterator over the entries. This is how a call knows where the call before it has stopped.

#### Dry run

Writing produces `5,-2,#,5,#,#,13,#,#,`. The method `split(",")` drops the empty string after the last comma, so there are 9 entries.

| Entry | What it becomes | Finished afterwards |
|---|---|---|
| `5` | the root | |
| `-2` | left child of the root | |
| `#` | -2 has no left child | |
| `5` | right child of -2 | |
| `#` | this 5 has no left child | |
| `#` | this 5 has no right child | the lower 5, then -2 |
| `13` | right child of the root | |
| `#` | 13 has no left child | |
| `#` | 13 has no right child | 13, then the root |

Look at the sixth entry. It finishes two nodes at once. The reader does not have to count anything, because the calls return one after the other.

#### Java code

```java title="Approach 2: preorder with markers for missing children"
import java.util.Arrays;
import java.util.Iterator;

// The judge provides the class TreeNode (val, left, right).
public class Codec {
    // Encodes a tree to a single string.
    public String serialize(TreeNode root) {
        StringBuilder text = new StringBuilder();
        write(root, text);
        return text.toString();
    }

    /** Appends the text of this subtree. */
    private static void write(TreeNode node, StringBuilder text) {
        if (node == null) {
            text.append("#,");                               // a missing child is written down too
            return;
        }
        text.append(node.val).append(',');
        write(node.left, text);
        write(node.right, text);
    }

    // Decodes your encoded data to tree.
    public TreeNode deserialize(String data) {
        Iterator<String> tokens = Arrays.asList(data.split(",")).iterator();
        return read(tokens);
    }

    /** Takes exactly the tokens of one subtree and returns that subtree. */
    private static TreeNode read(Iterator<String> tokens) {
        String token = tokens.next();
        if (token.equals("#")) {
            return null;
        }
        TreeNode node = new TreeNode(Integer.parseInt(token));
        node.left = read(tokens);                            // the same order as in write
        node.right = read(tokens);
        return node;
    }
}
```

#### Time complexity

**O(n)** for both methods: 2n + 1 entries with constant work each. A value has at most five characters, so the length of an entry is constant too.

For n = 10⁴ and values of -1000 everywhere, the text has 80,002 characters. This does not depend on the shape. Approach 1 needed 50 million for a chain.

#### Space complexity

**O(n)** for the text and its entries, and **O(h)** for the call stack in both methods.

The call stack needs a closer look, because h can be 10⁴. I ran chains to the left, to the right and in a zigzag in a fresh JVM 17:

| Nodes in the chain | Stack size | Result |
|---|---|---|
| 10,000 | default, 2 MB on my machine | finished |
| 10,000 | 1 MB (`-Xss1m`), tested for the left chain | `StackOverflowError` |
| 20,000 | default, 2 MB on my machine | `StackOverflowError` |

So the largest legal input is not far from the limit. Whether it runs depends on the settings of the machine, and I do not know those of the judge.

#### The bridge to the next approach

> "The format is good: linear, short, and never unclear. What bothers me is the recursion. A chain of 10⁴ nodes needs 10⁴ open calls, in the writer and in the reader. The stack that Java gives me is limited, but a data structure on the heap isn't, in practice. So can I read and write with a loop? If I go level by level, a queue does the waiting."

### Approach 3: Level by level with a queue (recommended)

#### What I say out loud

> "I write the root. Then I keep a queue of nodes that are written, but whose children aren't. I take a node out, write its two children, value or `#`, and put the real children into the queue. The reader keeps the same queue: nodes that are created, but have no children yet. Each of them gets the next two entries. No recursion on either side."

#### Intuition

A **queue** gives back its entries in the order in which they came in. Walking through a tree with a queue visits it level by level. This is called **breadth-first search**. (See [[a6-bfs|Breadth-First Search]].)

The important point is that writer and reader have the **same queue at the same time**. So the reader always knows whose children come next, although the text does not say it.

```text
entries      5     | -2  13   | #  5       | #  #    | #  #
belong to    root  | node 5   | node -2    | node 13 | the lower 5

queue
afterwards   [5]   | [-2, 13] | [13, 5]    | [5]     | []
```

After the root, the text consists of pairs. The first pair belongs to the first node in the queue, the second pair to the next one, and so on. A `#` never enters the queue, so it never gets a pair of its own.

#### Algorithm

**Write:**

1. Write the root, or `#` for an empty tree. If there is a root, put it into the queue.
2. While the queue is not empty, take a node out. Write its left child and then its right child. Each real child goes into the queue.

**Read:**

1. Cut the text into entries. Create the root from the first one, or return `null` for `#`. Put the root into the queue.
2. While the queue is not empty, take a node out. The next entry is its left child, the one after it is its right child. Each created child goes into the queue.

#### Why it is correct

**Invariant:** after each round, the reader's queue contains the copies of exactly the nodes that are in the writer's queue after the same round, in the same order. And the next unread entry is the one that the writer wrote next.

- **At the start:** both queues hold the root, or both are empty.
- **One round:** both take out the same node. The writer writes two entries, the reader reads these two. The writer puts in the children that exist, the reader puts in the ones that it created. These are the same nodes in the same order.
- **At the end:** both queues get empty in the same round. Each node was in the queue once, so each one got its children.

The reader never runs out of entries, because each node in the queue has its pair in the text: n nodes and one root entry make 2n + 1 entries, the same number as before.

**The 20-second version to say to the interviewer:**

> "Writer and reader run the same loop with the same queue. The writer takes a node and writes its two children, with a marker for a missing one. The reader takes a node and reads two entries as its children. Because both queues always hold the same nodes in the same order, every pair goes to the right parent. It's linear, and there's no recursion, so a chain of 10⁴ nodes is fine."

#### Dry run

Writing `[5, -2, 13, null, 5]`. The front of the queue is on the left.

| Taken out | Written | Text | Queue afterwards |
|---|---|---|---|
| | the root 5 | `5,` | `[5]` |
| 5 | -2 and 13 | `5,-2,13,` | `[-2, 13]` |
| -2 | `#` and 5 | `5,-2,13,#,5,` | `[13, 5]` |
| 13 | `#` and `#` | `5,-2,13,#,5,#,#,` | `[5]` |
| 5 (the lower one) | `#` and `#` | `5,-2,13,#,5,#,#,#,#,` | `[]` |

Reading the text. `next` is the index of the next entry.

| Taken out | next | Left entry | Right entry | Queue afterwards |
|---|---|---|---|---|
| | 0 | `5` is the root | | `[5]` |
| 5 | 1 | `-2` | `13` | `[-2, 13]` |
| -2 | 3 | `#` | `5` | `[13, 5]` |
| 13 | 5 | `#` | `#` | `[5]` |
| 5 (the lower one) | 7 | `#` | `#` | `[]` |

Compare the last columns of the two tables: they are equal in every row. That is the invariant.

#### Java code

```java title="Approach 3: level by level with a queue (recommended)"
import java.util.ArrayDeque;
import java.util.Queue;

// The judge provides the class TreeNode (val, left, right).
public class Codec {
    // Encodes a tree to a single string.
    public String serialize(TreeNode root) {
        StringBuilder text = new StringBuilder();
        Queue<TreeNode> waiting = new ArrayDeque<>();        // written, but their children are not
        writeAndQueue(root, text, waiting);
        while (!waiting.isEmpty()) {
            TreeNode node = waiting.remove();
            writeAndQueue(node.left, text, waiting);
            writeAndQueue(node.right, text, waiting);
        }
        return text.toString();
    }

    private static void writeAndQueue(TreeNode node, StringBuilder text, Queue<TreeNode> waiting) {
        if (node == null) {
            text.append("#,");
        } else {
            text.append(node.val).append(',');
            waiting.add(node);
        }
    }

    // Decodes your encoded data to tree.
    public TreeNode deserialize(String data) {
        String[] tokens = data.split(",");
        Queue<TreeNode> waiting = new ArrayDeque<>();        // created, but their children are not
        TreeNode root = createAndQueue(tokens[0], waiting);
        int next = 1;
        while (!waiting.isEmpty()) {
            TreeNode node = waiting.remove();
            node.left = createAndQueue(tokens[next], waiting);
            node.right = createAndQueue(tokens[next + 1], waiting);
            next += 2;
        }
        return root;
    }

    private static TreeNode createAndQueue(String token, Queue<TreeNode> waiting) {
        if (token.equals("#")) {
            return null;
        }
        TreeNode node = new TreeNode(Integer.parseInt(token));
        waiting.add(node);
        return node;
    }
}
```

#### Time complexity

**O(n)** for both methods. Each node enters and leaves the queue once, and each of the 2n + 1 entries is written once and read once. For n = 10⁴ that is 20,001 entries, far below any limit.

#### Space complexity

**O(n)** for the text and its entries. The queue holds at most the nodes of about one level: **O(w)**, where w is the largest number of nodes on one level.

- For a chain, that is 1 node.
- For a tree with 10⁴ nodes and full levels, I counted 5000.

So the bad case for memory is now the wide tree, not the deep one. But these are entries on the heap. Chains of 10⁴ nodes finished even with a 512 KB stack, where Approach 2 failed. A chain of 100,000 nodes finished with the default settings.

#### The bridge to the alternative

> "This is what I would give as the answer. One thing is left that somebody may ask about: the size of the text. Commas and digits are for humans. The values have only 2001 possibilities. So one character per entry would be enough, and I wouldn't need separators."

### Alternative: One character per entry (relies on the value limits)

#### What I say out loud

> "A Java `char` is a number from 0 to 65535. The values go from -1000 to 1000. I add 1001, so they become 1 to 2001, and 0 is free for the marker. Every entry is then exactly one character. There's nothing to cut and nothing to parse."

#### Intuition

Separators are needed because entries have different lengths. If all entries have the same length, the position alone says where each one starts. This is called a **fixed-width** format.

```text
value or marker       #    -1000   -2    5      13     1000
number in the char    0    1       999   1006   1014   2001
```

#### Algorithm

The same two loops as in Approach 3. Writing an entry means appending `(char) (value + 1001)`, or `(char) 0` for a missing child. Reading entry i means `data.charAt(i)`, minus 1001.

#### Why it is correct

Adding 1001 gives a different number from 1 to 2001 for each allowed value. None of them is 0, so a value is never mistaken for a marker. All numbers fit into a `char`. The order of the entries is the one from Approach 3, so its argument still holds.

This depends on the value limits. With the value -1001, the number would be 0, the sign for "missing". I tried a single node with this value: the empty tree came back, without any error message.

#### Dry run

`[5, -2, 13, null, 5]` gives a string of 9 characters. As numbers:

| Index | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|---|
| Number | 1006 | 999 | 1014 | 0 | 1006 | 0 | 0 | 0 | 0 |
| Entry | 5 | -2 | 13 | `#` | 5 | `#` | `#` | `#` | `#` |

The reader takes 5 as the root. Then the pairs are (-2, 13), (`#`, 5), (`#`, `#`), (`#`, `#`), as before.

#### Java code

```java title="Alternative: one character per entry"
import java.util.ArrayDeque;
import java.util.Queue;

// The judge provides the class TreeNode (val, left, right).
public class Codec {
    private static final int SHIFT = 1001;                   // -1000..1000 becomes 1..2001; 0 is free

    // Encodes a tree to a single string.
    public String serialize(TreeNode root) {
        StringBuilder text = new StringBuilder();
        Queue<TreeNode> waiting = new ArrayDeque<>();
        writeAndQueue(root, text, waiting);
        while (!waiting.isEmpty()) {
            TreeNode node = waiting.remove();
            writeAndQueue(node.left, text, waiting);
            writeAndQueue(node.right, text, waiting);
        }
        return text.toString();
    }

    private static void writeAndQueue(TreeNode node, StringBuilder text, Queue<TreeNode> waiting) {
        if (node == null) {
            text.append((char) 0);                           // the marker for a missing child
        } else {
            text.append((char) (node.val + SHIFT));          // one character per value, no separator
            waiting.add(node);
        }
    }

    // Decodes your encoded data to tree.
    public TreeNode deserialize(String data) {
        Queue<TreeNode> waiting = new ArrayDeque<>();
        TreeNode root = createAndQueue(data.charAt(0), waiting);
        int next = 1;
        while (!waiting.isEmpty()) {
            TreeNode node = waiting.remove();
            node.left = createAndQueue(data.charAt(next), waiting);
            node.right = createAndQueue(data.charAt(next + 1), waiting);
            next += 2;
        }
        return root;
    }

    private static TreeNode createAndQueue(char token, Queue<TreeNode> waiting) {
        if (token == 0) {
            return null;
        }
        TreeNode node = new TreeNode(token - SHIFT);
        waiting.add(node);
        return node;
    }
}
```

#### Time complexity

**O(n)**, with less work per entry: no digits are written and no text is cut or parsed.

#### Space complexity

**O(n)** for the text: 2n + 1 characters, which is 20,001 for n = 10⁴. The text format needed up to 80,002. The queue is the same as before. The array of entries is not needed.

In bytes the difference is smaller. OpenJDK 17 stores a string with one byte per character if all of its characters have codes up to 255, and with two bytes otherwise. So the comparison is about 40 KB against 80 KB. That is how this Java version works inside, not a promise of the language.

## 5. Comparison table

n = number of nodes, h = height, w = largest number of nodes on one level. The text is counted here, because its size differs. Nothing depends on chance. The times hold for each of the two methods.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Give every node an address | O(n · h) | O(n²) for a chain | O(n · h) text, O(h) call stack |
| 2. Preorder with markers for missing children | O(n) | O(n) | O(n) text, O(h) call stack |
| 3. Level by level with a queue | O(n) | O(n) | O(n) text, O(w) queue, no recursion |
| Alternative: one character per entry | O(n) | O(n) | O(n) text with one character per entry, O(w) queue |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Give every node an address | Easy to explain; the entries could come in any order that puts parents first | Millions of characters for a deep tree | As the first idea; or if single nodes are stored under a key |
| 2. Preorder with markers for missing children | The shortest code; writer and reader look alike | One open call per level: a chain of 10⁴ came close to the stack limit | If the trees are known to be shallow, or the interviewer is fine with recursion |
| 3. Level by level with a queue | No recursion; safe for every shape | Slightly more code; pairs must be read in step | The answer |
| Alternative: one character per entry | Smallest text, no parsing | Not readable; wrong without warning if a value is out of range | If the size matters and the limits are guaranteed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is linear in both directions, and no shape of the tree can break it.

**What about Approach 2?** It is the version that most people find easier to remember, and it is a good answer too. If you give it, say yourself that the recursion is as deep as the tree and that 10⁴ levels can be a problem. Then offer the queue.

**Is it optimal?** In time, yes: each value has to be written and read at least once. For the size of the text, there is room for a constant factor. A shape with n nodes needs about 2 bits per node, and the markers here cost two characters each. The alternative shows how to save some of that.

**When to stop:** after the round trip works for the example, for a lone right child and for the empty tree. A smaller format is a topic to talk about, not something to code without being asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I decide the format first and write it as a comment: entries with a comma behind each one, level by level, `#` for a missing child."

> "Writing a child and putting it into the queue always belong together, so I make a small helper for that. It handles the missing child as well. The root goes through the same helper, so the empty tree needs no extra code. It becomes `#`."

> "`ArrayDeque` does not accept `null`. That fits, because I never want to put a missing child into the queue."

> "The reader has the matching helper: it turns an entry into a node or into `null`, and puts real nodes into the queue."

> "In the loop I take one node and two entries. I move `next` by two, also when both entries are markers."

> "There are no fields in the class. Everything is in the string. So one object can write and a different one can read, and I can use an object more than once."

### Testing out loud

For each case I say the text, and then what the reader makes of it.

**Normal case:** `[5, -2, 13, null, 5]` gives `5,-2,13,#,5,#,#,#,#,`. The pairs are (-2, 13), (`#`, 5), (`#`, `#`), (`#`, `#`). The same tree comes back. Correct.

**Example 1:** `[1, 2, 3, null, null, 4, 5]` gives `1,2,3,#,#,4,5,#,#,#,#,`. 5 nodes and 6 markers. Correct.

**Empty tree:** the text is `#,`. The reader's first entry is `#`. The root is `null`, the queue stays empty, the loop does not run, and `null` is returned. Correct.

**One node with the value 0:** the text is `0,#,#,`. The root 0 takes the two markers. `[0]` comes back. Correct.

**Smallest and largest value:** `[-1000, 1000]` gives `-1000,1000,#,#,#,`. `Integer.parseInt` reads the minus sign. Correct.

**One child on the left or on the right:** `[1, 2]` gives `1,2,#,#,#,`, and `[1, null, 2]` gives `1,#,2,#,#,`. The texts are different, and both trees come back. This is the pair that a plain list of values cannot tell apart.

**Equal values:** `[1, 1, 1, null, 1, 1]` gives `1,1,1,#,1,1,#,#,#,#,#,`. The pairs are (1, 1), (`#`, 1), (1, `#`), (`#`, `#`), (`#`, `#`). The third pair belongs to the right child of the root, so its left child is a 1. Correct. The values are never used to find a node.

**A chain with 10⁴ nodes:** the queue always holds one node. There are 10⁴ rounds and no nested calls. Chains to the left, to the right and in a zigzag came back complete.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Free format, repeated values, value range, depth, two objects |
| Find the format | 7 min | Show that values alone fail, add markers, play the reader on paper |
| Compare walks | 4 min | Preorder with recursion against a queue; the chain decides |
| Code | 12 min | Writer, reader, two small helpers |
| Trace | 5 min | The example in both directions, then the empty tree |
| Challenges and follow-ups | the rest, about 13 min | Separators, size of the text, broken input, search trees |

**Where the time should go:** into the format, before any code. If you can rebuild your example by hand from the text without a doubt, the reader is easy to write. If you cannot, no code will help.

**If you get stuck:**

1. Say what the reader must decide at each entry. If it cannot decide, the text lacks something. Write that down too.
2. Take the smallest pair of trees that your format confuses. Two nodes are usually enough.
3. If the loop version gets confusing, write the recursive one. Both have the same markers. Then talk about the depth.
4. If the reader gives a wrong tree, write its queue next to the writer's queue. The first difference shows the mistake.

## 9. Interviewer challenges

### About correctness

#### Do you need all these markers? Could you leave some out?

**What they are testing:** whether you know which information each marker carries.

**How to reason:** some markers can be reconstructed. When is it certain that nothing else follows?

**What I say:** "The markers at the very end can go. If the text is used up, all children that are still open are missing. LeetCode's own format does that. The reader must then check whether there's another entry. The markers in the middle have to stay, because the later entries depend on them."

**Nuance:** you must change both methods together. I cut the last markers in the writer only: the example then ended with an `ArrayIndexOutOfBoundsException` in the reader. In preorder, the markers at the end can be left out by the same argument.

#### What would go wrong without separators?

**What they are testing:** whether you think about values with several digits and a sign.

**How to reason:** find two trees whose texts become equal when the commas disappear.

**What I say:** "The root 12 with a left child 3 gives `123###`. The root 1 with a left child 23 gives `123###` as well. So the text no longer says which tree it was. Either I separate the entries, or I give all of them the same length."

**Nuance:** Example 1 has only one-digit values. There, a version without commas that reads one character at a time works. The value 13 broke it when I tried it, and so did the -2.

#### Why don't you store preorder and inorder and use the known construction?

**What they are testing:** whether you check the conditions of a known solution before you reuse it.

**How to reason:** that solution looks up the root's value in the inorder list. What if this value occurs twice?

**What I say:** "It needs different values, and here they can repeat. A root 1 with a left child 1 and a root 1 with a right child 1 give the same two lists. I could give each node a number and write the numbers. But the markers are shorter: one list instead of two, and no map."

**Nuance:** with guaranteed different values it would be correct. It would need 2n entries instead of 2n + 1, so there is nothing to gain.

### About complexity and design

#### Why no recursion? It would be shorter.

**What they are testing:** whether your choice has a reason that you can measure.

**How to reason:** the depth of the recursion is the height. What does the statement say about the height?

**What I say:** "Nothing, so it can be 10⁴. I tested the recursive version with such a chain. It finished with a 2 MB stack and failed with 1 MB. I don't know the settings where this code will run. With the queue, that question disappears."

**Nuance:** preorder can also be written without recursion, with a stack of nodes. The reader then has to remember which nodes on the stack still wait for a right child. The queue is easier, because each node gets both children in the same round.

#### Can two threads use the same `Codec` object?

**What they are testing:** whether you see hidden state.

**How to reason:** look for fields. Which data lives longer than a call?

**What I say:** "Yes, my class has no fields that change. Every call has its own queue and its own index. So calls cannot disturb each other, as long as nobody changes the tree while it's being written."

**Nuance:** a common version keeps the read position in a field. Then even one thread gets into trouble. With `next` as a field, my first `deserialize` was right, and the second one on the same object ended with an `ArrayIndexOutOfBoundsException`.

## 10. Follow-up questions the interviewer might ask

**"The tree is a binary search tree. Can the text be shorter?"**
Yes. In a search tree with different values, plain preorder is enough, because the values say where they belong. The reader passes limits down and only accepts a value inside of them. That is n entries instead of 2n + 1, still O(n) time for both directions.

**"A node can have any number of children."**
Write each node as its value and the number of its children, then the children. The reader then knows how many subtrees to read. For n nodes that is 2n numbers and O(n) time. No markers are needed.

**"Make the text as small as possible."**
Separate shape and values. The shape needs one bit per entry, 2n + 1 bits: 1 for a node, 0 for a missing child. The values need 11 bits each, because 2001 possibilities fit into 2¹¹ = 2048. Together that is about 13 bits per node, or 16 KB for 10⁴ nodes. O(n) time.

**"The text comes from outside and may be broken."**
Count the open places. At the start there is one, for the root. Every entry fills one place, and a value opens two new ones. A valid text never has an entry when no place is open, and it ends with zero open places. Also catch entries that are not numbers. O(n) time and O(1) extra space for the count.

**"The tree is too large for memory."**
Do not collect everything in one string. Write entry by entry to an output stream, and read entry by entry. The writer of the level version then only needs the queue, O(w). With preorder it is a stack, O(h). Choose by the shape: wide trees fit preorder, deep trees fit the queue.

**"Find subtrees that appear more than once."**
Write every subtree in preorder with markers. Two subtrees are equal exactly when their texts are equal, so a map from text to count finds the repeated ones. The texts together can have O(n · h) characters. If each different subtree gets a number, and a node's key is its value with the numbers of its children, it is O(n) expected time. The page [[nc-subtree-of-another-tree|Subtree of Another Tree]] uses the same idea of comparing texts.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Believing that one traversal describes a tree.** `[1, 2]` and `[1, null, 2]` have the same preorder.
- **Assuming different values.** The statement does not promise that. Test a tree with equal values.
- **Using the numbers 2i and 2i + 1 as addresses without thinking about the depth.** An `int` overflows at level 32 of a chain.
- **Copying LeetCode's display format without its rule.** It leaves out the markers at the end. If the writer does that, the reader must expect it.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Reading the two sides in a different order than writing them
> If the reader of Approach 2 fills the right child first, Example 1 comes back as `[1, 3, 2, 5, 4]`: the tree is mirrored. A single node still works.

> [!MISTAKE] Moving `next` by one instead of two
> In Approach 3, Example 1 then comes back as `[1, 2, 3, 3, null, null, null, null, 4, 4, 5, 5]`. The left child 2 is right, but afterwards entries are used twice. `[1, 2]` still comes back correctly.

- **Forgetting the undo step in Approach 1:** the addresses for Example 1 become `1,L2,LR3,LRL4,LRLR5,`. The result is `[1, 2, null, null, 3, 4, null, null, 5]`.
- **No text for the empty tree:** Approach 1 writes an empty string for it. `split` turns that into one empty entry. Without the check, the reader ends with a `StringIndexOutOfBoundsException`.
- **Building the text with `text += entry`:** each `+=` copies the whole text so far. For 10⁴ nodes with the value 7, the copies add up to about 400 million characters, for a text of 40,002. A `StringBuilder` avoids that.
- **Leaving out the markers in the writer:** the text of Example 1 becomes `1,2,3,4,5,`, and the reader ends with an `ArrayIndexOutOfBoundsException`.

## 12. Pattern recognition

**The pattern:** write a structure in a fixed walking order, and write the gaps as well. The reader repeats the same walk, so the order itself carries the information about who belongs to whom.

**Signals in the problem statement:**

- Two methods that must undo each other, with a free format.
- A structure with optional parts, here missing children.
- Values that may repeat: a value cannot serve as a name.
- Entries of different lengths: think about separators or a fixed length.

**Related problems in this list:**

- [[nc-encode-and-decode-strings|Encode and Decode Strings]]: the same round trip for a list of texts, where the separator itself can appear in the data.
- [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]: two lists without markers, for different values.
- [[nc-binary-tree-level-order-traversal|Binary Tree Level Order Traversal]]: the walk with a queue.
- [[nc-subtree-of-another-tree|Subtree of Another Tree]]: comparing trees through their texts.
- [[cses-pr-fer-code|Prüfer Code]]: a short code for trees with numbered nodes.

**Takeaway:** a format is right if the reader never has to guess. Find the smallest pair of inputs with the same text. If there is none, you are done.

## 13. 60-second revision card

**Key insight:** values alone lose the shape. A marker for every missing child keeps it, and then one walk is enough.

**Invariant:** after each round, the reader's queue holds the copies of the nodes in the writer's queue, in the same order.

**Complexity:** O(n) time for each method, 2n + 1 entries, a queue as wide as the widest level, no recursion.

**Code skeleton:**

```java title="Write and read a tree level by level"
import java.util.*;

public class Codec {
    public String serialize(TreeNode root) {
        StringBuilder text = new StringBuilder();
        Queue<TreeNode> waiting = new ArrayDeque<>();
        write(root, text, waiting);
        while (!waiting.isEmpty()) {
            TreeNode node = waiting.remove();
            write(node.left, text, waiting);
            write(node.right, text, waiting);
        }
        return text.toString();
    }

    static void write(TreeNode node, StringBuilder text, Queue<TreeNode> waiting) {
        text.append(node == null ? "#" : "" + node.val).append(',');
        if (node != null) waiting.add(node);
    }

    public TreeNode deserialize(String data) {
        String[] tokens = data.split(",");
        Queue<TreeNode> waiting = new ArrayDeque<>();
        TreeNode root = read(tokens[0], waiting);
        for (int next = 1; !waiting.isEmpty(); next += 2) {
            TreeNode node = waiting.remove();
            node.left = read(tokens[next], waiting);
            node.right = read(tokens[next + 1], waiting);
        }
        return root;
    }

    static TreeNode read(String token, Queue<TreeNode> waiting) {
        if (token.equals("#")) return null;
        TreeNode node = new TreeNode(Integer.parseInt(token));
        waiting.add(node);
        return node;
    }
}
```

**Main traps:**

- Write a marker for each missing child, and a text for the empty tree.
- Separate the entries: values can have a sign and several digits.
- Read left and right in the order in which they were written, two entries per node.
- No read position in a field.
- Recursion is as deep as the tree: up to 10⁴ levels.

**What to say in one breath:** "I write the tree level by level, with a comma behind each entry and a `#` for each missing child. The writer takes a node from a queue and writes its two children. The reader takes a node from its own queue and reads two entries as its children. Both queues always hold the same nodes, so each pair lands at the right parent. It's linear in both directions, repeated values are no problem, and a chain of 10⁴ nodes needs no recursion."
