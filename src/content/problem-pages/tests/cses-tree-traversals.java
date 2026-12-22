import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Tree Traversals page (run by `npm run problems:verify`).
 * A tree is made first, as two arrays of children. Its three traversals are written without
 * recursion, and the program must print the third. All shapes with up to 7 nodes are tried.
 * Two versions need O(n^2) steps. They are recognized by their helper methods "joinedPostorder" and
 * "searchAndWrite" and get trees with at most 2000 nodes. The version with the helper
 * "lookUpAndWrite" is fast, but it recurses once per level, so its chains have 2000 nodes too,
 * while its bushy trees have up to 100,000. All other versions get everything, chains included.
 */
class Tests {
    static final int MAX = 100_000;
    static final int SMALL = 2000;
    static final Random random = new Random(1702);
    static int cases = 0;

    /** A binary tree of nodes 0..n-1, where 0 is the root and -1 means "no child". */
    static class Tree {
        final int n;
        final int[] left;
        final int[] right;
        final int[] label;

        Tree(int n) {
            this.n = n;
            left = new int[n];
            right = new int[n];
            label = new int[n];
            Arrays.fill(left, -1);
            Arrays.fill(right, -1);
            for (int i = 0; i < n; i++) label[i] = i + 1;
            for (int i = n - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                int t = label[i];
                label[i] = label[j];
                label[j] = t;
            }
        }

        /** which: 0 = preorder, 1 = inorder, 2 = postorder. Each node is met three times. */
        int[] traversal(int which) {
            int[] out = new int[n];
            int written = 0;
            int[] stack = new int[n];
            int[] met = new int[n];
            int top = 0;
            stack[0] = 0;
            while (top >= 0) {
                int node = stack[top];
                int time = met[node]++;
                if (time == which) out[written++] = label[node];
                if (time == 0 && left[node] >= 0) stack[++top] = left[node];
                if (time == 1 && right[node] >= 0) stack[++top] = right[node];
                if (time == 2) top--;
            }
            return out;
        }
    }

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals(method)) return true;
        return false;
    }

    static String line(int[] values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) sb.append(i == 0 ? "" : " ").append(values[i]);
        return sb.toString();
    }

    /** Rejects inputs that the statement excludes. */
    static void validate(int[] pre, int[] in) {
        int n = pre.length;
        if (n < 1 || n > MAX || in.length != n) throw new IllegalStateException("bad length");
        boolean[] seenPre = new boolean[n + 1];
        boolean[] seenIn = new boolean[n + 1];
        for (int i = 0; i < n; i++) {
            if (pre[i] < 1 || pre[i] > n || seenPre[pre[i]]) throw new IllegalStateException("preorder is no permutation");
            if (in[i] < 1 || in[i] > n || seenIn[in[i]]) throw new IllegalStateException("inorder is no permutation");
            seenPre[pre[i]] = true;
            seenIn[in[i]] = true;
        }
        // The two lines belong to one tree exactly when a stack that receives pre can give out in.
        int[] stack = new int[n];
        int size = 0;
        int next = 0;
        for (int v : in) {
            while (size == 0 || stack[size - 1] != v) {
                if (next == n) throw new IllegalStateException("the lines belong to no common tree");
                stack[size++] = pre[next++];
            }
            size--;
        }
    }

    static void check(int[] pre, int[] in, int[] want) throws Exception {
        validate(pre, in);
        String output = run(pre.length + "\n" + line(pre) + "\n" + line(in) + "\n");
        StringTokenizer tokens = new StringTokenizer(output);
        if (tokens.countTokens() != want.length) throw new AssertionError("printed " + tokens.countTokens() + " numbers for n = " + want.length);
        for (int i = 0; i < want.length; i++) {
            if (Integer.parseInt(tokens.nextToken()) != want[i]) {
                throw new AssertionError(want.length > 20 ? "wrong for n = " + want.length + " at place " + i
                        : "pre " + line(pre) + ", in " + line(in) + ": got " + output.trim() + ", want " + line(want));
            }
        }
        cases++;
    }

    static void check(Tree tree) throws Exception {
        check(tree.traversal(0), tree.traversal(1), tree.traversal(2));
    }

    static void rejects(int[] pre, int[] in) {
        boolean refused = false;
        try {
            validate(pre, in);
        } catch (IllegalStateException e) {
            refused = true;
        }
        if (!refused) throw new AssertionError("an invalid case was not refused: " + line(pre));
    }

    /** direction: 0 left chain, 1 right chain, 2 zigzag, 3 random turns. */
    static Tree chain(int n, int direction) {
        Tree tree = new Tree(n);
        for (int i = 1; i < n; i++) {
            boolean left = direction == 0 || direction == 2 && i % 2 == 0 || direction == 3 && random.nextBoolean();
            (left ? tree.left : tree.right)[i - 1] = i;
        }
        return tree;
    }

    static Tree complete(int n) {
        Tree tree = new Tree(n);
        for (int i = 1; i < n; i++) (i % 2 == 1 ? tree.left : tree.right)[(i - 1) / 2] = i;
        return tree;
    }

    /** Hangs each new node into a random free place. */
    static Tree randomTree(int n) {
        Tree tree = new Tree(n);
        for (int i = 1; i < n; i++) {
            while (true) {
                int parent = random.nextInt(i);
                int[] side = random.nextBoolean() ? tree.left : tree.right;
                if (side[parent] < 0) {
                    side[parent] = i;
                    break;
                }
            }
        }
        return tree;
    }

    /** A path of m left children, each with a right child: both kinds of parts on every level. */
    static Tree comb(int n) {
        Tree tree = new Tree(n);
        for (int i = 1; i < n; i++) (i % 2 == 1 ? tree.right : tree.left)[i % 2 == 1 ? i - 1 : i - 2] = i;
        return tree;
    }

    /** Checks every shape with n nodes: each permutation that a stack can give out is one shape. */
    static void allShapes(int[] pre, int[] in, int written, int[] stack, int size, int next) throws Exception {
        int n = pre.length;
        if (written == n) {
            check(pre, in.clone(), bruteForce(pre, in, 0, n, 0, n));
            return;
        }
        if (next < n) {
            stack[size] = pre[next];
            allShapes(pre, in, written, stack, size + 1, next + 1);
        }
        if (size > 0) {
            int top = stack[size - 1];
            in[written] = top;
            allShapes(pre, in, written + 1, stack, size - 1, next);
            stack[size - 1] = top;
        }
    }

    /** The postorder of a small case: tries every place where the preorder list could be cut. */
    static int[] bruteForce(int[] pre, int[] in, int preLo, int preHi, int inLo, int inHi) {
        if (preLo == preHi) return new int[0];
        for (int leftSize = 0; leftSize < preHi - preLo; leftSize++) {
            if (in[inLo + leftSize] != pre[preLo]) continue;
            int[] left = bruteForce(pre, in, preLo + 1, preLo + 1 + leftSize, inLo, inLo + leftSize);
            int[] right = bruteForce(pre, in, preLo + 1 + leftSize, preHi, inLo + leftSize + 1, inHi);
            int[] all = Arrays.copyOf(left, preHi - preLo);
            System.arraycopy(right, 0, all, left.length, right.length);
            all[all.length - 1] = pre[preLo];
            return all;
        }
        throw new IllegalStateException("no tree");
    }

    public static void main(String[] args) throws Exception {
        // The guard: a label twice, a label too large, lines of no common tree
        rejects(new int[] {1, 1}, new int[] {1, 2});
        rejects(new int[] {1, 3}, new int[] {3, 1});
        rejects(new int[] {1, 2, 3}, new int[] {3, 1, 2});
        rejects(new int[] {}, new int[] {});

        // The official example, the dry run, the small cases of section 7
        check(new int[] {5, 3, 2, 1, 4}, new int[] {3, 5, 1, 2, 4}, new int[] {3, 1, 4, 2, 5});
        check(new int[] {1}, new int[] {1}, new int[] {1});
        check(new int[] {4, 6, 2, 5, 1, 3}, new int[] {2, 6, 5, 4, 3, 1}, new int[] {2, 5, 6, 3, 1, 4});
        check(new int[] {1, 2, 3, 4}, new int[] {4, 3, 2, 1}, new int[] {4, 3, 2, 1});
        check(new int[] {1, 2, 3, 4}, new int[] {1, 2, 3, 4}, new int[] {4, 3, 2, 1});
        check(new int[] {1, 2, 3, 4}, new int[] {2, 4, 3, 1}, new int[] {4, 3, 2, 1});
        // Every shape with up to 7 nodes, in preorder 1, 2, 3, …
        for (int n = 1; n <= 7; n++) {
            int[] pre = new int[n];
            for (int i = 0; i < n; i++) pre[i] = i + 1;
            allShapes(pre, new int[n], 0, new int[n], 0, 0);
        }
        for (int round = 0; round < 200; round++) check(randomTree(1 + random.nextInt(80)));

        boolean quadratic = has("joinedPostorder") || has("searchAndWrite");
        boolean recursive = quadratic || has("lookUpAndWrite");
        int bushy = quadratic ? SMALL : MAX;
        int deep = recursive ? SMALL : MAX;
        for (int direction = 0; direction < 4; direction++) check(chain(deep, direction));
        check(comb(deep));
        check(complete(bushy));
        for (int round = 0; round < 3; round++) check(randomTree(bushy));
        System.out.println("PASS " + cases + " cases");
    }
}
