using System;
using PortMobile;

class TrimPolicyChecks
{
    static void Main()
    {
        const long MB = 1024 * 1024;
        static bool Need(long available = 3200, long heap = 1024, long committed = 1080,
            long free = 10, long limit = 4096, int pending = 12) =>
            TrimPolicy.NeedsCompaction(available*1024, heap*MB, committed*MB, free*MB, limit*MB, pending);
        if (Need() || !Need(available:0) || !Need(available:2047) || !Need(limit:0) ||
            !Need(heap:0) || !Need(heap:1200) || !Need(pending:129) ||
            !Need(free:32) || !Need(heap:100, committed:106, free:11) ||
            !Need(committed:1150) || !Need(limit:1400) || !Need(limit:1536) ||
            !Need(heap:3600, committed:3648) || Need(pending:128, available:2048))
            throw new Exception("Unexpected compaction policy");
        Console.WriteLine("PASS trim: single vs compact, pressure, heap cap, fragmentation, pending finalizers, missing stats");
    }
}
