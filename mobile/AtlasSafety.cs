using System;

namespace PortMobile
{
	// Waylith sizes the staging copies as width * height * bytesPerPixel. BC7 and
	// ASTC 4x4 need complete 16-byte blocks even at the tail of a mip chain.
	internal static class AtlasSafety
	{
		internal static bool SkipReadback(bool known, bool autoCheck, bool forced, bool verified)
		{
			return known && !forced && (!autoCheck || verified);
		}

		internal static bool CanRead(int width, int height, int count, bool compressed)
		{
			if (width < 1 || height < 1 || count < 1 || count > 31) return false;
			for (int i = 0; i < count; ++i)
			{
				if (compressed && ((width | height) & 3) != 0) return false;
				if ((long)width * height > int.MaxValue / (compressed ? 1 : 4)) return false;
				if (width == 1 && height == 1 && i + 1 < count) return false;
				width = Math.Max(1, width >> 1);
				height = Math.Max(1, height >> 1);
			}
			return true;
		}

		internal static bool Complete(byte[][] levels, int width, int height, int count, bool compressed)
		{
			if (levels == null || levels.Length < count || !CanRead(width, height, count, compressed)) return false;
			for (int i = 0; i < count; ++i)
			{
				int size = Math.Max(1, width >> i) * Math.Max(1, height >> i) * (compressed ? 1 : 4);
				if (levels[i] == null || levels[i].Length < size) return false;
			}
			return true;
		}

		// Readback buffers may be larger than the current page. Never compare stale tails.
		internal static bool Matches(byte[][] actual, byte[][] expected, int width, int height, int count)
		{
			if (!Complete(actual, width, height, count, true) || !Complete(expected, width, height, count, true))
				return false;
			for (int i = 0; i < count; ++i)
			{
				int size = (width >> i) * (height >> i);
				if (!actual[i].AsSpan(0, size).SequenceEqual(expected[i].AsSpan(0, size))) return false;
			}
			return true;
		}
	}
}
