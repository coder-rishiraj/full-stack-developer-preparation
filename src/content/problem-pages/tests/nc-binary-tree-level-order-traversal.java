import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Binary Tree Level Order Traversal page (run by `npm run problems:verify`).
 * The expected answer does not come from a traversal of the same kind. Every node gets a text that describes
 * its path from the root, and sorting the nodes by the length of that text and then by the text gives the expected order.
 * After every call the tree must be unchanged: the same node objects, links and values.
 *
 * Slow approach: one walk per level makes about 4*10^6 calls for a chain of 2,000 nodes, which takes milliseconds.
 * So every approach runs every test.
 */
class TreeNode {
    int val;
    TreeNode left;
    TreeNode right;

    TreeNode() {}

    TreeNode(int val) {
        this.val = val;
    }

    TreeNode(int val, TreeNode left, TreeNode right) {
        this.val = val;
        this.left = left;
        this.right = right;
    }
}

class Tests {
    static final int MAX_NODES = 2000;
    static final int MIN_VALUE = -1000;
    static final int MAX_VALUE = 1000;
    static int cases = 0;

    /** A node together with its path from the root ('L' and 'R' steps). */
    static final class Place {
        final TreeNode node;
        final String path;

        Place(TreeNode node, String path) {
            this.node = node;
            this.path = path;
        }
    }

    public static void main(String[] args) {
        // Examples in section 1
        check("example 1", tree(3, 9, 20, null, null, 15, 7), List.of(List.of(3), List.of(9, 20), List.of(15, 7)));
        check("example 2", tree(1), List.of(List.of(1)));
        check("example 3: empty tree", tree(), List.of());
        // The dry run of every approach, and the edge cases from sections 3 and 7
        check("dry run", tree(4, 2, 7, null, 3, 6, null, 5), List.of(List.of(4), List.of(2, 7), List.of(3, 6), List.of(5)));
        check("left chain", tree(1, 2, null, 3), List.of(List.of(1), List.of(2), List.of(3)));
        check("right chain", tree(1, null, 2, null, 3), List.of(List.of(1), List.of(2), List.of(3)));
        check("cousins with a gap between them", tree(1, 2, 3, 4, null, null, 5), List.of(List.of(1), List.of(2, 3), List.of(4, 5)));
        check("full tree", tree(1, 2, 3, 4, 5, 6, 7), List.of(List.of(1), List.of(2, 3), List.of(4, 5, 6, 7)));
        check("equal values", tree(5, 5, 5, 5), List.of(List.of(5), List.of(5, 5), List.of(5)));
        check("value limits", tree(-1000, 1000, -1000), List.of(List.of(-1000), List.of(1000, -1000)));

        // Constraint extremes: the largest number of nodes in the deepest and the widest shapes
        for (int n : new int[] {MAX_NODES - 1, MAX_NODES}) {
            check("left chain of " + n, chain(n, 0));
            check("right chain of " + n, chain(n, 1));
            check("zigzag of " + n, chain(n, 2));
            check("complete tree of " + n, complete(n));
        }
        check("smallest and largest values", tree(MIN_VALUE, MAX_VALUE, MIN_VALUE, 0, null, null, MAX_VALUE));

        // Every shape with up to 7 nodes: 626 trees, counting the empty one
        int shapes = 0;
        for (int n = 0; n <= 7; n++) {
            for (TreeNode root : allShapes(n)) {
                int[] next = {1};
                number(root, next);
                check("shape " + shapes, root);
                shapes++;
            }
        }
        if (shapes != 626) {
            throw new IllegalStateException("expected 626 shapes, got " + shapes);
        }

        // Random trees: any values, and only a few different values so that equal values are common
        Random random = new Random(20261225L);
        for (int t = 0; t < 1_500; t++) {
            int n = random.nextInt(t < 1_490 ? 61 : MAX_NODES + 1);
            check("random " + t, randomTree(random, n, t % 2 == 0, t % 3));
        }

        checkIndependentResults();

        // The guard itself must reject invalid cases
        rejects("too many nodes", chain(MAX_NODES + 1, 0));
        rejects("value too small", tree(MIN_VALUE - 1));
        rejects("value too large", tree(0, null, MAX_VALUE + 1));
        TreeNode shared = new TreeNode(3);
        rejects("one node with two parents", new TreeNode(1, shared, shared));
        TreeNode loop = tree(1, 2);
        loop.left.right = loop;
        rejects("a link back to the root", loop);

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String label, TreeNode root, List<List<Integer>> expected) {
        if (!expectedLevels(guard(label, root)).equals(expected)) {
            throw new IllegalStateException(label + ": bad test case, wrong expected lists");
        }
        check(label, root);
    }

    static void check(String label, TreeNode root) {
        List<Place> before = guard(label, root);
        List<List<Integer>> want = expectedLevels(before);
        TreeNode[] links = links(before);
        int[] values = values(before);
        List<List<Integer>> got = new Solution().levelOrder(root);
        if (!want.equals(got)) {
            throw new AssertionError(label + ": expected " + want + ", got " + got);
        }
        for (int i = 0; i < got.size(); i++) {
            for (int j = 0; j < i; j++) {
                if (got.get(i) == got.get(j)) {
                    throw new AssertionError(label + ": levels " + j + " and " + i + " are the same list object");
                }
            }
        }
        checkUnchanged(label, before, links, values);
        cases++;
    }

    /** Sorts by path length first. Paths of equal length compare from left to right, since 'L' < 'R'. */
    static List<List<Integer>> expectedLevels(List<Place> places) {
        List<Place> sorted = new ArrayList<>(places);
        sorted.sort(Comparator.comparingInt((Place p) -> p.path.length()).thenComparing(p -> p.path));
        List<List<Integer>> levels = new ArrayList<>();
        int depth = -1;
        for (Place p : sorted) {
            if (p.path.length() != depth) {
                depth = p.path.length();
                levels.add(new ArrayList<>());
            }
            levels.get(levels.size() - 1).add(p.node.val);
        }
        return levels;
    }

    /** Two calls must not share a list, and a second call must not change the first answer. */
    static void checkIndependentResults() {
        Solution solution = new Solution();
        List<List<Integer>> first = solution.levelOrder(tree(1, 2, 3));
        String text = first.toString();
        List<List<Integer>> second = solution.levelOrder(tree(1, 2, 3));
        if (first == second || !first.toString().equals(text) || !second.toString().equals(text)) {
            throw new AssertionError("two calls influence each other: " + first + " and " + second);
        }
        if (!solution.levelOrder(null).equals(Collections.emptyList())) {
            throw new AssertionError("the empty tree must give an empty list, also after other calls");
        }
        cases++;
    }

    static TreeNode[] links(List<Place> places) {
        TreeNode[] links = new TreeNode[2 * places.size()];
        for (int i = 0; i < places.size(); i++) {
            links[2 * i] = places.get(i).node.left;
            links[2 * i + 1] = places.get(i).node.right;
        }
        return links;
    }

    static int[] values(List<Place> places) {
        int[] values = new int[places.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = places.get(i).node.val;
        }
        return values;
    }

    static void checkUnchanged(String label, List<Place> places, TreeNode[] links, int[] values) {
        for (int i = 0; i < values.length; i++) {
            TreeNode node = places.get(i).node;
            if (node.val != values[i] || node.left != links[2 * i] || node.right != links[2 * i + 1]) {
                throw new AssertionError(label + ": the node with value " + values[i] + " was changed");
            }
        }
    }

    /** All nodes with their paths, found with a to-do list. Throws if the links do not form a legal tree. */
    static List<Place> guard(String label, TreeNode root) {
        List<Place> places = new ArrayList<>();
        Map<TreeNode, Boolean> seen = new IdentityHashMap<>();
        ArrayDeque<Place> todo = new ArrayDeque<>();
        if (root != null) {
            todo.push(new Place(root, ""));
        }
        while (!todo.isEmpty()) {
            Place place = todo.pop();
            if (seen.put(place.node, true) != null) {
                throw new IllegalStateException(label + ": bad test case, a node is reached twice");
            }
            if (place.node.val < MIN_VALUE || place.node.val > MAX_VALUE) {
                throw new IllegalStateException(label + ": bad test case, value " + place.node.val);
            }
            places.add(place);
            if (places.size() > MAX_NODES) {
                throw new IllegalStateException(label + ": bad test case, too many nodes");
            }
            if (place.node.left != null) {
                todo.push(new Place(place.node.left, place.path + 'L'));
            }
            if (place.node.right != null) {
                todo.push(new Place(place.node.right, place.path + 'R'));
            }
        }
        return places;
    }

    static void rejects(String label, TreeNode root) {
        try {
            guard(label, root);
        } catch (IllegalStateException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }

    /** Builds a tree from LeetCode's level order, for example 1, null, 2, 3. */
    static TreeNode tree(Integer... values) {
        if (values.length == 0) {
            return null;
        }
        TreeNode root = new TreeNode(values[0]);
        ArrayDeque<TreeNode> parents = new ArrayDeque<>();
        parents.add(root);
        for (int i = 1; i < values.length; i += 2) {
            TreeNode parent = parents.remove();
            if (values[i] != null) {
                parent.left = new TreeNode(values[i]);
                parents.add(parent.left);
            }
            if (i + 1 < values.length && values[i + 1] != null) {
                parent.right = new TreeNode(values[i + 1]);
                parents.add(parent.right);
            }
        }
        return root;
    }

    /** n nodes below each other. kind 0: only left children, 1: only right children, 2: in turn. */
    static TreeNode chain(int n, int kind) {
        TreeNode root = new TreeNode(value(0));
        TreeNode last = root;
        for (int i = 1; i < n; i++) {
            TreeNode child = new TreeNode(value(i));
            if (kind == 0 || (kind == 2 && i % 2 == 1)) {
                last.left = child;
            } else {
                last.right = child;
            }
            last = child;
        }
        return root;
    }

    /** All levels are full, except perhaps the last one, which is filled from the left. */
    static TreeNode complete(int n) {
        Integer[] values = new Integer[n];
        for (int i = 0; i < n; i++) {
            values[i] = value(i);
        }
        return tree(values);
    }

    static int value(int i) {
        return MIN_VALUE + i % (MAX_VALUE - MIN_VALUE + 1);
    }

    static List<TreeNode> allShapes(int n) {
        List<TreeNode> shapes = new ArrayList<>();
        if (n == 0) {
            shapes.add(null);
            return shapes;
        }
        for (int left = 0; left < n; left++) {
            for (TreeNode a : allShapes(left)) {
                for (TreeNode b : allShapes(n - 1 - left)) {
                    shapes.add(new TreeNode(0, copy(a), copy(b)));
                }
            }
        }
        return shapes;
    }

    static TreeNode copy(TreeNode node) {
        return node == null ? null : new TreeNode(node.val, copy(node.left), copy(node.right));
    }

    static void number(TreeNode node, int[] next) {
        if (node != null) {
            node.val = next[0]++;
            number(node.left, next);
            number(node.right, next);
        }
    }

    /** style 0: attach anywhere, 1: mostly deep, 2: mostly along one side. */
    static TreeNode randomTree(Random random, int n, boolean fewValues, int style) {
        if (n == 0) {
            return null;
        }
        List<TreeNode> nodes = new ArrayList<>();
        nodes.add(new TreeNode(randomValue(random, fewValues)));
        while (nodes.size() < n) {
            int from = style == 1 ? Math.max(0, nodes.size() - 3) : 0;
            TreeNode parent = nodes.get(from + random.nextInt(nodes.size() - from));
            boolean left = style == 2 ? random.nextInt(8) > 0 : random.nextBoolean();
            if ((left ? parent.left : parent.right) != null) {
                continue;
            }
            TreeNode child = new TreeNode(randomValue(random, fewValues));
            if (left) {
                parent.left = child;
            } else {
                parent.right = child;
            }
            nodes.add(child);
        }
        return nodes.get(0);
    }

    static int randomValue(Random random, boolean fewValues) {
        return fewValues ? random.nextInt(3) : MIN_VALUE + random.nextInt(MAX_VALUE - MIN_VALUE + 1);
    }
}
