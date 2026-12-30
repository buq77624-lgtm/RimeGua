package com.local.waylith.port;

public final class ModFiltersTest {
    static void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        check(ModFilters.queryText(null).isEmpty(), "absent query");
        check(ModFilters.queryText("    ").isEmpty(), "blank query");
        check(ModFilters.queryText(new StringBuilder("  #042  ")).equals("#042"), "retain original number");
        check(ModFilters.queryText("  Mod 汉化  ").equals("Mod 汉化"), "mixed input");
        check(ModFilters.issueLabel(0).equals("异常"), "clean label");
        check(ModFilters.issueLabel(13).equals("异常 (13)"), "combined warnings and errors");
        System.out.println("PASS mod filter input and issue labels");
    }
}
