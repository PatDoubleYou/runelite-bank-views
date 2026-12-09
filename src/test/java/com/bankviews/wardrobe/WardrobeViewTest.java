package com.bankviews.wardrobe;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import com.bankviews.wardrobe.WardrobeOptions.ColourMatch;
import com.bankviews.wardrobe.WardrobeOptions.Group;
import com.bankviews.wardrobe.WardrobeOptions.Sort;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.runelite.api.EquipmentInventorySlot;
import org.junit.Test;

public class WardrobeViewTest
{
	private static final int HEAD = EquipmentInventorySlot.HEAD.getSlotIdx();
	private static final int BODY = EquipmentInventorySlot.BODY.getSlotIdx();
	private static final int LEGS = EquipmentInventorySlot.LEGS.getSlotIdx();

	private static final List<WardrobeItem> CATALOG = Arrays.asList(
		item(10, "Green d'hide body", BODY, 4000),
		item(20, "Larupia hat", HEAD, 100),
		item(30, "Larupia top", BODY, 200),
		item(40, "Larupia legs", LEGS, 150),
		item(50, "Dharok's helm", HEAD, 60000),
		item(51, "Dharok's helm 100", HEAD, 60000),
		item(52, "Dharok's helm 75", HEAD, 60000)
	);

	/** Made-up colours and prices standing in for the game. */
	private static final Map<Integer, ItemColours> COLOURS = new HashMap<>();
	private static final Map<Integer, Long> PRICES = Map.of(10, 5000L, 20, 300L, 30, 900L, 40, 700L, 50, 1_000_000L);

	static
	{
		COLOURS.put(10, colours(NamedColour.GREEN, 70, NamedColour.BLACK, 30));
		COLOURS.put(20, colours(NamedColour.YELLOW, 60, NamedColour.BROWN, 40));
		COLOURS.put(30, colours(NamedColour.BROWN, 55, NamedColour.YELLOW, 45));
		COLOURS.put(40, colours(NamedColour.BROWN, 80, NamedColour.GREEN, 20));
		COLOURS.put(50, colours(NamedColour.GREY, 90, NamedColour.BLACK, 10));
		// 51 and 52 aren't worked out yet.
	}

	private static final WardrobeView.Lookup LOOKUP = new WardrobeView.Lookup()
	{
		@Override
		public ItemColours colours(int itemId)
		{
			return COLOURS.get(itemId);
		}

		@Override
		public long gePrice(int itemId)
		{
			return PRICES.getOrDefault(itemId, 0L);
		}
	};

	private static WardrobeItem item(int id, String name, int slot, int highAlch)
	{
		return new WardrobeItem(id, name, slot, false, highAlch);
	}

	private static ItemColours colours(NamedColour main, int mainPct, NamedColour second, int secondPct)
	{
		return new ItemColours(Arrays.asList(new ItemColours.Share(main, mainPct), new ItemColours.Share(second, secondPct)),
			main.ordinal());
	}

	private static List<Integer> ids(List<WardrobeItem> items)
	{
		return items.stream().map(WardrobeItem::getId).collect(Collectors.toList());
	}

	/** Builds a filter; colours and slots are both given as varargs-style sets. */
	private static WardrobeFilter filter(boolean ownedOnly, String name, Set<EquipmentInventorySlot> slots,
		Set<NamedColour> colours, ColourMatch match, Sort sort, Group group)
	{
		return new WardrobeFilter(slots, ownedOnly, name, colours, match, sort, group);
	}

	private static WardrobeFilter simple(boolean ownedOnly, String name, EquipmentInventorySlot... slots)
	{
		Set<EquipmentInventorySlot> set = EnumSet.noneOf(EquipmentInventorySlot.class);
		set.addAll(Arrays.asList(slots));
		return filter(ownedOnly, name, set, EnumSet.noneOf(NamedColour.class), ColourMatch.MAIN, Sort.NAME, Group.SLOT);
	}

	private static List<Integer> shown(Set<Integer> owned, WardrobeFilter filter)
	{
		return ids(WardrobeView.build(CATALOG, owned, filter, LOOKUP).getItems());
	}

	@Test
	public void onlyMineShowsOwnedItemsHeadToToe()
	{
		assertEquals(Arrays.asList(20, 10, 40), shown(Set.of(40, 20, 10), simple(true, "")));
	}

	@Test
	public void everythingMergesChargeAndWearVariants()
	{
		// "Dharok's helm", "Dharok's helm 100" and "Dharok's helm 75" are one item.
		assertEquals(Arrays.asList(50, 20), shown(Set.of(), simple(false, "", EquipmentInventorySlot.HEAD)));
	}

	@Test
	public void everythingUsesTheVariantsYouOwn()
	{
		assertEquals(Arrays.asList(51, 52), shown(Set.of(51, 52), simple(false, "dharok")));
	}

	@Test
	public void filtersBySlotAndName()
	{
		assertEquals(Arrays.asList(30, 40),
			shown(Set.of(), simple(false, "LARUPIA", EquipmentInventorySlot.BODY, EquipmentInventorySlot.LEGS)));
	}

	@Test
	public void filtersByMainColour()
	{
		WardrobeFilter brown = filter(false, "", EnumSet.noneOf(EquipmentInventorySlot.class),
			EnumSet.of(NamedColour.BROWN), ColourMatch.MAIN, Sort.NAME, Group.NONE);
		assertEquals(Arrays.asList(40, 30), shown(Set.of(), brown));
	}

	@Test
	public void filtersByAnyTopColour()
	{
		WardrobeFilter brown = filter(false, "", EnumSet.noneOf(EquipmentInventorySlot.class),
			EnumSet.of(NamedColour.BROWN), ColourMatch.ANY, Sort.NAME, Group.NONE);
		assertEquals(Arrays.asList(20, 40, 30), shown(Set.of(), brown));
	}

	@Test
	public void sortsByPriceWithinSlots()
	{
		WardrobeFilter byPrice = filter(false, "", EnumSet.noneOf(EquipmentInventorySlot.class),
			EnumSet.noneOf(NamedColour.class), ColourMatch.MAIN, Sort.GE_PRICE, Group.SLOT);
		assertEquals(Arrays.asList(50, 20, 10, 30, 40), shown(Set.of(), byPrice));
	}

	@Test
	public void sortsByRainbowWithoutGrouping()
	{
		WardrobeFilter rainbow = filter(false, "", EnumSet.noneOf(EquipmentInventorySlot.class),
			EnumSet.noneOf(NamedColour.class), ColourMatch.MAIN, Sort.RAINBOW, Group.NONE);
		// Brown (legs then top, by name), yellow (20), green (10), grey (50).
		assertEquals(Arrays.asList(40, 30, 20, 10, 50), shown(Set.of(), rainbow));
	}

	@Test
	public void countsSlotsIgnoringTheSlotFilterAndColoursIgnoringTheColourFilter()
	{
		WardrobeFilter headOnly = simple(false, "", EquipmentInventorySlot.HEAD);
		WardrobeView.Result result = WardrobeView.build(CATALOG, Set.of(10), headOnly, LOOKUP);
		assertEquals(Integer.valueOf(2), result.getSlotCounts().get(HEAD));
		assertEquals(Integer.valueOf(2), result.getSlotCounts().get(BODY));
		assertEquals(Integer.valueOf(1), result.getColourCounts().get(NamedColour.YELLOW));
		assertEquals(Integer.valueOf(1), result.getColourCounts().get(NamedColour.GREY));
		assertEquals(0, result.getOwnedCount());
	}

	@Test
	public void countsOwnedValue()
	{
		WardrobeView.Result result = WardrobeView.build(CATALOG, Set.of(10, 40), simple(true, ""), LOOKUP);
		assertEquals(2, result.getOwnedCount());
		assertEquals(5700L, result.getOwnedValue());
	}

	@Test
	public void eachGroupGetsALabelRowThenItsItems()
	{
		List<WardrobeItem> items = Arrays.asList(item(1, "a", HEAD, 0), item(2, "b", HEAD, 0), item(3, "c", BODY, 0));
		WardrobeView.BankLayout layout = WardrobeView.layout(items, simple(true, ""), LOOKUP);
		int e = -1;
		int[] expected = {
			e, e, e, e, e, e, e, e, // "Head" label row
			1, 2, e, e, e, e, e, e,
			e, e, e, e, e, e, e, e, // "Body" label row
			3};
		assertArrayEquals(expected, layout.getPositions());
		assertEquals(Arrays.asList(
			new WardrobeView.Section(8, "Head", 2),
			new WardrobeView.Section(24, "Body", 1)), layout.getSections());
	}

	@Test
	public void noGroupingMeansNoGaps()
	{
		List<WardrobeItem> items = Arrays.asList(item(1, "a", HEAD, 0), item(3, "c", BODY, 0));
		WardrobeFilter none = filter(true, "", EnumSet.noneOf(EquipmentInventorySlot.class),
			EnumSet.noneOf(NamedColour.class), ColourMatch.MAIN, Sort.NAME, Group.NONE);
		WardrobeView.BankLayout layout = WardrobeView.layout(items, none, LOOKUP);
		assertArrayEquals(new int[]{1, 3}, layout.getPositions());
		assertEquals(List.of(), layout.getSections());
	}

	@Test
	public void baseNameStripsChargesAndWear()
	{
		assertEquals("dharok's helm", WardrobeItem.baseName("Dharok's helm 75"));
		assertEquals("amulet of glory", WardrobeItem.baseName("Amulet of glory(4)"));
		assertEquals("crystal shield", WardrobeItem.baseName("Crystal shield 7/10"));
		assertEquals("black mask", WardrobeItem.baseName("Black mask (10)"));
		assertEquals("larupia hat", WardrobeItem.baseName("Larupia hat"));
	}
}
