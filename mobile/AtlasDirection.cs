using System;
using System.IO;
using System.Numerics;

namespace PortMobile
{
    // Compare silhouettes, not just the number of empty tiles. The two sets of
    // empty tiles can have the same size but different members.
    internal static class AtlasDirection
    {
        internal static int Score(uint source, uint page)
        {
            int filled = BitOperations.PopCount(source);
            if (filled < 3) return 0;
            // A UV flip reverses the order of the five sampled rows too.
            uint reversed = 0;
            for (int y = 0; y < 5; y++) reversed = (reversed << 5) | ((page >> (5 * y)) & 31u);
            if (BitOperations.PopCount(source ^ reversed) < BitOperations.PopCount(source ^ page))
                page = reversed;
            int overlap = BitOperations.PopCount(source & page);
            int error = BitOperations.PopCount(source ^ page);
            return overlap * 2 >= filled && error <= 6 ? 25 - error : 0;
        }

        internal static int Choose(int emptyA, int emptyB, int scoreA, int scoreB)
        {
            if (emptyA != emptyB) return emptyA < emptyB ? 0 : 1;
            if (scoreA == scoreB) return -1;
            return scoreA > scoreB ? 0 : 1;
        }

        // Keep this separate from the engine's pages.* and atlas-checked* files.
        internal static bool RequestOnce(string root, string id, string reason, Func<bool> drop = null)
        {
            if (string.IsNullOrEmpty(root)) return false;
            string marker = Path.Combine(root, "atlas-retry-" + id);
            if (File.Exists(marker)) return false;
            if (drop != null)
            {
                if (!drop()) return false;
            }
            else File.AppendAllText(Path.Combine(root, "atlas-rebuild.txt"), reason + Environment.NewLine);
            File.WriteAllText(marker, "");
            return true;
        }

        internal static void Healthy(string root, string id)
        {
            if (!string.IsNullOrEmpty(root)) File.Delete(Path.Combine(root, "atlas-retry-" + id));
        }
    }
}
