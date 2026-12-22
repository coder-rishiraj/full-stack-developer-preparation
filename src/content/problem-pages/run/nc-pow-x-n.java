// Run-panel harness for nc-pow-x-n (see scripts/build-java-runner.mjs).
// Input: x = 2.10000, n = 3. Prints the power rounded to five decimals, the precision of LeetCode's examples.

class Harness {
    static void run(java.util.List<Object> in) {
        double x = runner.In.toDouble(runner.In.arg(in, 0, "x"));
        int n = runner.In.toInt(runner.In.arg(in, 1, "n"));
        System.out.println(runner.Show.of(Math.round(new Solution().myPow(x, n) * 1e5) / 1e5));
    }
}
