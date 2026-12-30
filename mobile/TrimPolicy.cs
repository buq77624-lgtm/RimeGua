namespace PortMobile
{
    // After a blocking gen-2 collection, compact again only if there is
    // reclaimable space, uncertainty or little room for new allocations.
    internal static class TrimPolicy
    {
        const long MiB = 1024 * 1024;

        internal static bool NeedsCompaction(long availableKb, long heap, long committed,
            long fragmented, long limit, long pendingFinalizers)
        {
            if (availableKb < 2048L * 1024 || heap <= 0 || committed < heap ||
                fragmented < 0 || fragmented > heap || limit <= 0 || pendingFinalizers > 128)
                return true;
            if (limit - committed < 512 * MiB || committed > limit - limit / 4)
                return true;
            return fragmented >= 32 * MiB || fragmented >= heap / 10 ||
                committed - heap + fragmented >= 128 * MiB;
        }
    }
}
