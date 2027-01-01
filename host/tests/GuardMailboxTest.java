package com.local.waylith.port;

import java.util.Arrays;

public class GuardMailboxTest {
    private static void check(boolean actual) { if (!actual) throw new AssertionError(); }
    public static void main(String[] args) {
        GuardMailbox box = new GuardMailbox();
        byte[] sample = {3, 4, 5};
        check(box.offer("a", sample, 100));
        check(!box.offer("b", sample, 105));
        check(box.take("wrong", 110) == null);
        check(Arrays.equals(sample, box.take("a", 114)));
        check(box.take("a", 115) == null);
        check(box.offer("b", sample, 200));
        check(box.take("b", 200 + GuardMailbox.TTL) == null);
        check(box.offer("c", sample, 13000));
        box.discard("b");
        check(Arrays.equals(sample, box.take("c", 13001)));
        check(box.offer("d", sample, 14000));
        box.clear();
        check(box.take("d", 14001) == null);
        check("AB23Z".equals(GuardMailbox.normalize(" ab23z ")));
        for (String invalid : new String[]{"１２３４５", "AbcD", "123456", "A-BC4", "aß123"})
            check(GuardMailbox.normalize(invalid).isEmpty());
        System.out.println("PASS one-use handoff, expiry, cancel, normalization, duplicate rejection");
    }
}
