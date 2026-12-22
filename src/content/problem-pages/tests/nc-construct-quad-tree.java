import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Random;
import java.util.Set;

/** LeetCode's Quad-Tree node. */
class Node {
    public boolean val;
    public boolean isLeaf;
    public Node topLeft;
    public Node topRight;
    public Node bottomLeft;
    public Node bottomRight;

    public Node() {
    }

    public Node(boolean val, boolean isLeaf) {
        this.val = val;
        this.isLeaf = isLeaf;
    }

    public Node(boolean val, boolean isLeaf, Node topLeft, Node topRight, Node bottomLeft, Node bottomRight) {
        this.val = val;
        this.isLeaf = isLeaf;
        this.topLeft = topLeft;
        this.topRight = topRight;
        this.bottomLeft = bottomLeft;
        this.bottomRight = bottomRight;
    }
}

/**
 * Tests for every "class Solution" on the Construct Quad Tree page (run by `npm run problems:verify`).
 * A tree is right if it is walked against the grid: a leaf's square has one value and no children, an
 * inner node's square is mixed and has four children. That also proves the tree is as small as possible.
 * No node may be used twice, and the grid must be unchanged. All 1x1, 2x2 and 4x4 grids are tested.
 */
class Tests {
    static int cases = 0;
    static int nodes;

    static String problem(Node node, int[][] g, int row, int col, int size, Set<Node> seen) {
        if (node == null) return "missing node for the square at (" + row + "," + col + ") size " + size;
        if (!seen.add(node)) return "a node is used twice";
        nodes++;
        boolean mixed = false;
        for (int r = row; r < row + size; r++) {
            for (int c = col; c < col + size; c++) mixed |= g[r][c] != g[row][col];
        }
        if (mixed == node.isLeaf) return "square at (" + row + "," + col + ") size " + size + (mixed ? " is mixed but a leaf" : " has one value but is no leaf");
        if (!mixed) {
            if (node.val != (g[row][col] == 1)) return "wrong val";
            return node.topLeft == null && node.topRight == null && node.bottomLeft == null && node.bottomRight == null ? null : "a leaf has children";
        }
        int h = size / 2;
        String wrong = problem(node.topLeft, g, row, col, h, seen);
        if (wrong == null) wrong = problem(node.topRight, g, row, col + h, h, seen);
        if (wrong == null) wrong = problem(node.bottomLeft, g, row + h, col, h, seen);
        if (wrong == null) wrong = problem(node.bottomRight, g, row + h, col + h, h, seen);
        return wrong;
    }

    static String judge(Node root, int[][] grid) {
        nodes = 0;
        return problem(root, grid, 0, 0, grid.length, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    static void check(int[][] grid) {
        int n = grid.length;
        if (n < 1 || n > 64 || (n & (n - 1)) != 0) throw new IllegalStateException("bad test case: side " + n);
        for (int[] row : grid) {
            if (row.length != n) throw new IllegalStateException("bad test case: not square");
            for (int v : row) if (v != 0 && v != 1) throw new IllegalStateException("bad test case: value " + v);
        }
        int[][] given = new int[n][];
        for (int r = 0; r < n; r++) given[r] = grid[r].clone();
        String wrong = judge(new Solution().construct(given), grid);
        if (wrong != null) throw new AssertionError(wrong + " in " + Arrays.deepToString(grid));
        if (!Arrays.deepEquals(given, grid)) throw new AssertionError("the grid was changed");
        cases++;
    }

    static void check(int[][] grid, int expectedNodes) {
        check(grid);
        if (nodes != expectedNodes) throw new IllegalStateException("the page says " + expectedNodes + " nodes, there are " + nodes);
    }

    static void refuse(int[][] grid) {
        try {
            check(grid);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid grid was accepted");
    }

    static int[][] fromBits(int n, int bits) {
        int[][] grid = new int[n][n];
        for (int i = 0; i < n * n; i++) grid[i / n][i % n] = bits >> i & 1;
        return grid;
    }

    public static void main(String[] args) {
        refuse(new int[3][3]);
        refuse(new int[][] {{0, 1}});
        refuse(new int[][] {{2}});
        if (judge(new Node(true, true), new int[][] {{0, 1}, {1, 0}}) == null) throw new IllegalStateException("the checker accepts a wrong tree");

        // Examples, dry run, edge cases and traces on the page
        check(new int[][] {{0, 1}, {1, 0}}, 5);
        int[][] second = new int[8][8];
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) second[r][c] = c < 4 || r == 2 || r == 3 ? 1 : 0;
        check(second, 9);
        check(new int[][] {{1, 1, 0, 1}, {1, 1, 1, 1}, {0, 0, 1, 1}, {0, 0, 1, 1}}, 9);
        check(new int[][] {{0}}, 1);
        check(new int[][] {{1}}, 1);
        check(new int[][] {{1, 1}, {1, 1}}, 1);
        int[][] corner = new int[4][4];
        corner[3][3] = 1;
        check(corner, 9);

        // Every grid of side 1, 2 and 4
        for (int bits = 0; bits < 2; bits++) check(fromBits(1, bits));
        for (int bits = 0; bits < 16; bits++) check(fromBits(2, bits));
        for (int bits = 0; bits < 1 << 16; bits++) check(fromBits(4, bits));

        // The largest side: one value, a checkerboard (the largest tree), one odd cell, random blocks
        check(new int[64][64], 1);
        int[][] board = new int[64][64];
        for (int r = 0; r < 64; r++) for (int c = 0; c < 64; c++) board[r][c] = (r + c) % 2;
        check(board, 5461);
        int[][] odd = new int[64][64];
        odd[63][63] = 1;
        check(odd, 25);
        Random random = new Random(18);
        for (int t = 0; t < 1_500; t++) {
            int n = 1 << random.nextInt(7);
            int[][] grid = new int[n][n];
            for (int k = random.nextInt(8); k >= 0; k--) {
                int size = 1 << random.nextInt(Integer.numberOfTrailingZeros(n) + 1);
                int row = random.nextInt(n / size) * size, col = random.nextInt(n / size) * size, v = random.nextInt(2);
                for (int r = row; r < row + size; r++) Arrays.fill(grid[r], col, col + size, v);
            }
            check(grid);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
