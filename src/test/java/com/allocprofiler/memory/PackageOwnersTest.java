package com.allocprofiler.memory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.Test;

public class PackageOwnersTest
{
	private final PackageOwners owners = new PackageOwners(Map.of(
		"com.example.loot", "Loot Tracker",
		"com.example.loot.prices", "Loot Prices"));

	@Test
	public void matchesClassInPluginPackage()
	{
		assertEquals(Optional.of("Loot Tracker"), owners.ownerOf("com.example.loot.LootPanel"));
	}

	@Test
	public void longestPrefixWins()
	{
		assertEquals(Optional.of("Loot Prices"), owners.ownerOf("com.example.loot.prices.PriceCache"));
	}

	@Test
	public void packageNameMustMatchWholeSegment()
	{
		assertTrue(owners.ownerOf("com.example.lootbag.Bag").isEmpty());
	}

	@Test
	public void nullStackIsUnattributed()
	{
		assertEquals(StackAttributor.UNATTRIBUTED, new StackAttributor(owners).attribute(null));
	}
}
