package com.bankviews.wardrobe;

import com.bankviews.wardrobe.WardrobeOptions.ColourMatch;
import com.bankviews.wardrobe.WardrobeOptions.Group;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;
import lombok.Value;
import net.runelite.api.EquipmentInventorySlot;

/**
 * Picks which items the wardrobe shows, in what order, and lays them out in the bank.
 * No client dependencies, so it can be unit tested.
 */
public final class WardrobeView
{
	/** Items per bank row. */
	public static final int ITEMS_PER_ROW = 8;

	/** Colours and prices the view needs; the plugin fills these from the game. */
	public interface Lookup
	{
		/** @return the item's colours, or null if they haven't been worked out yet */
		ItemColours colours(int itemId);

		long gePrice(int itemId);
	}

	/** What the wardrobe shows, plus counts for the panel. */
	@Value
	public static class Result
	{
		/** Items to show, in display order, before the item limit is applied. */
		List<WardrobeItem> items;
		/** How many items each slot would show if it were picked, keyed by slot index. */
		Map<Integer, Integer> slotCounts;
		/** How many items each colour would show if it were picked. */
		Map<NamedColour, Integer> colourCounts;
		/** Shown items that are in your bank. */
		int ownedCount;
		/** GE value of the shown items that are in your bank (one of each). */
		long ownedValue;
		/** Shown items whose colours aren't worked out yet. */
		int missingColours;
	}

	private WardrobeView()
	{
	}

	public static Result build(Collection<WardrobeItem> catalog, Set<Integer> owned, WardrobeFilter filter, Lookup lookup)
	{
		List<WardrobeItem> items = select(catalog, owned, filter, lookup, true, true);
		items.sort(order(filter, lookup));

		Map<Integer, Integer> slotCounts = new HashMap<>();
		for (WardrobeItem item : select(catalog, owned, filter, lookup, false, true))
		{
			slotCounts.merge(item.getSlotIdx(), 1, Integer::sum);
		}

		Map<NamedColour, Integer> colourCounts = new EnumMap<>(NamedColour.class);
		for (WardrobeItem item : select(catalog, owned, filter, lookup, true, false))
		{
			ItemColours colours = lookup.colours(item.getId());
			if (colours == null || colours.getShares().isEmpty())
			{
				continue;
			}
			if (filter.getColourMatch() == ColourMatch.MAIN)
			{
				colourCounts.merge(colours.main(), 1, Integer::sum);
			}
			else
			{
				colours.getShares().forEach(s -> colourCounts.merge(s.getColour(), 1, Integer::sum));
			}
		}

		int ownedCount = 0;
		long ownedValue = 0;
		int missingColours = 0;
		for (WardrobeItem item : items)
		{
			if (owned.contains(item.getId()))
			{
				ownedCount++;
				ownedValue += lookup.gePrice(item.getId());
			}
			if (lookup.colours(item.getId()) == null)
			{
				missingColours++;
			}
		}

		return new Result(items, slotCounts, colourCounts, ownedCount, ownedValue, missingColours);
	}

	/**
	 * The items passing the filter. Many items have several ids for the same thing (charged, degraded
	 * or cosmetic variants such as "Dharok's helm 75"). In the all-items view each base name appears
	 * once: as the copies you own if you own any, otherwise as its lowest id. Items you own are always
	 * shown by the id in your bank so the bank can match them.
	 */
	static List<WardrobeItem> select(Collection<WardrobeItem> catalog, Set<Integer> owned, WardrobeFilter filter,
		Lookup lookup, boolean useSlots, boolean useColours)
	{
		Map<String, List<WardrobeItem>> byName = new LinkedHashMap<>();
		for (WardrobeItem item : catalog)
		{
			if ((!useSlots || filter.matchesSlot(item)) && filter.matchesName(item))
			{
				byName.computeIfAbsent(item.baseName(), k -> new ArrayList<>()).add(item);
			}
		}

		List<WardrobeItem> result = new ArrayList<>();
		for (List<WardrobeItem> sameName : byName.values())
		{
			List<WardrobeItem> chosen = new ArrayList<>();
			for (WardrobeItem item : sameName)
			{
				if (owned.contains(item.getId()))
				{
					chosen.add(item);
				}
			}
			if (chosen.isEmpty() && !filter.isOwnedOnly())
			{
				chosen.add(sameName.stream().min(Comparator.comparingInt(WardrobeItem::getId)).get());
			}

			for (WardrobeItem item : chosen)
			{
				if (!useColours || filter.matchesColour(lookup.colours(item.getId())))
				{
					result.add(item);
				}
			}
		}
		return result;
	}

	/** Group first, then the chosen sort, then name and id so the order never jumps around. */
	static Comparator<WardrobeItem> order(WardrobeFilter filter, Lookup lookup)
	{
		Comparator<WardrobeItem> byGroup = Comparator.comparingInt(i -> groupKey(filter, lookup, i));
		Comparator<WardrobeItem> byName = Comparator
			.comparing((WardrobeItem i) -> i.getName().toLowerCase(Locale.ROOT))
			.thenComparingInt(WardrobeItem::getId);

		Comparator<WardrobeItem> bySort;
		switch (filter.getSort())
		{
			case RAINBOW:
				bySort = Comparator.comparingDouble(i -> rainbowKey(lookup, i));
				break;
			case GE_PRICE:
				bySort = Comparator.comparingLong((WardrobeItem i) -> lookup.gePrice(i.getId())).reversed();
				break;
			case HIGH_ALCH:
				bySort = Comparator.comparingInt(WardrobeItem::getHighAlch).reversed();
				break;
			default:
				bySort = (a, b) -> 0;
				break;
		}
		return byGroup.thenComparing(bySort).thenComparing(byName);
	}

	/** Where the items go in the bank, and where each group's label goes. */
	@Value
	public static class BankLayout
	{
		/** Item id per bank position; empty positions are -1. */
		int[] positions;
		/** One per group, in order. Empty when nothing is grouped. */
		List<Section> sections;
	}

	@Value
	public static class Section
	{
		/** Bank position of the group's first item. Its label goes in the empty row above. */
		int firstPosition;
		String label;
		int count;
	}

	/**
	 * Bank positions for the items. When grouping, each group starts with an empty row for its label,
	 * then its items on fresh rows.
	 */
	public static BankLayout layout(List<WardrobeItem> items, WardrobeFilter filter, Lookup lookup)
	{
		if (filter.getGroup() == Group.NONE)
		{
			int[] positions = items.stream().mapToInt(WardrobeItem::getId).toArray();
			return new BankLayout(positions, Collections.emptyList());
		}
		return layout(items, item -> groupKey(filter, lookup, item), key -> groupLabel(filter, key));
	}

	static BankLayout layout(List<WardrobeItem> items, ToIntFunction<WardrobeItem> groupKey, IntFunction<String> label)
	{
		List<Integer> positions = new ArrayList<>();
		List<Section> sections = new ArrayList<>();
		Integer lastGroup = null;
		int sectionStart = 0;
		for (WardrobeItem item : items)
		{
			int group = groupKey.applyAsInt(item);
			if (lastGroup == null || group != lastGroup)
			{
				if (lastGroup != null)
				{
					sections.add(new Section(sectionStart, label.apply(lastGroup), positions.size() - sectionStart));
				}
				padRow(positions);
				// An empty row for the label.
				for (int i = 0; i < ITEMS_PER_ROW; i++)
				{
					positions.add(-1);
				}
				sectionStart = positions.size();
				lastGroup = group;
			}
			positions.add(item.getId());
		}
		if (lastGroup != null)
		{
			sections.add(new Section(sectionStart, label.apply(lastGroup), positions.size() - sectionStart));
		}
		return new BankLayout(positions.stream().mapToInt(Integer::intValue).toArray(), sections);
	}

	private static void padRow(List<Integer> positions)
	{
		while (positions.size() % ITEMS_PER_ROW != 0)
		{
			positions.add(-1);
		}
	}

	private static String groupLabel(WardrobeFilter filter, int key)
	{
		if (filter.getGroup() == Group.SLOT)
		{
			EquipmentInventorySlot[] slots = EquipmentInventorySlot.values();
			return key < slots.length ? SlotNames.of(slots[key]) : "Other";
		}
		NamedColour[] colours = NamedColour.values();
		return key < colours.length ? colours[key].getDisplayName() : "Colours not worked out yet";
	}

	private static int groupKey(WardrobeFilter filter, Lookup lookup, WardrobeItem item)
	{
		switch (filter.getGroup())
		{
			case SLOT:
				return slotOrder(item.getSlotIdx());
			case COLOUR:
				ItemColours colours = lookup.colours(item.getId());
				NamedColour main = colours == null ? null : colours.main();
				return main == null ? NamedColour.values().length : main.ordinal();
			default:
				return 0;
		}
	}

	private static double rainbowKey(Lookup lookup, WardrobeItem item)
	{
		ItemColours colours = lookup.colours(item.getId());
		return colours == null ? Double.MAX_VALUE : colours.getRainbowKey();
	}

	/** Head to toe, matching the order of {@link EquipmentInventorySlot}. */
	static int slotOrder(int slotIdx)
	{
		EquipmentInventorySlot[] slots = EquipmentInventorySlot.values();
		for (int i = 0; i < slots.length; i++)
		{
			if (slots[i].getSlotIdx() == slotIdx)
			{
				return i;
			}
		}
		return slots.length;
	}
}
