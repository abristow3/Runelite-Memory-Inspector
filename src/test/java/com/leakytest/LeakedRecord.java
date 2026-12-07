package com.leakytest;

/**
 * An object of the test plugin's own class, so the Memory Inspector can
 * attribute it: 16 long fields plus the object header, 144 bytes each.
 */
final class LeakedRecord
{
	private final long a;
	private final long b;
	private final long c;
	private final long d;
	private final long e;
	private final long f;
	private final long g;
	private final long h;
	private final long i;
	private final long j;
	private final long k;
	private final long l;
	private final long m;
	private final long n;
	private final long o;
	private final long p;

	LeakedRecord(long seed)
	{
		a = seed;
		b = seed + 1;
		c = seed + 2;
		d = seed + 3;
		e = seed + 4;
		f = seed + 5;
		g = seed + 6;
		h = seed + 7;
		i = seed + 8;
		j = seed + 9;
		k = seed + 10;
		l = seed + 11;
		m = seed + 12;
		n = seed + 13;
		o = seed + 14;
		p = seed + 15;
	}

	long sum()
	{
		return a + b + c + d + e + f + g + h + i + j + k + l + m + n + o + p;
	}
}
