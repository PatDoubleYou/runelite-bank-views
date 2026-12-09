package com.bankviews;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import net.runelite.api.EquipmentInventorySlot;

/**
 * A parsed bank search such as {@code slot:head}, {@code slot:body,legs dragon} or {@code slot:2h}.
 * <p>
 * Every {@code slot:} word adds slots to the filter, and words without a prefix must appear
 * in the item's name. This class has no client dependencies so it can be unit tested.
 */
@Getter
public final class SlotQuery
{
	static final String PREFIX = "slot:";

	private static final Map<String, EquipmentInventorySlot> ALIASES = new HashMap<>();

	static
	{
		alias(EquipmentInventorySlot.HEAD, "head", "helm", "helms", "helmet", "helmets", "hat", "hats");
		alias(EquipmentInventorySlot.CAPE, "cape", "capes", "back");
		alias(EquipmentInventorySlot.AMULET, "neck", "amulet", "amulets", "necklace", "necklaces");
		alias(EquipmentInventorySlot.WEAPON, "weapon", "weapons", "mainhand");
		alias(EquipmentInventorySlot.BODY, "body", "top", "tops", "torso", "chest", "shirt", "shirts");
		alias(EquipmentInventorySlot.SHIELD, "shield", "shields", "offhand");
		alias(EquipmentInventorySlot.LEGS, "legs", "leg", "bottoms", "pants", "skirt", "skirts");
		alias(EquipmentInventorySlot.GLOVES, "hands", "gloves", "glove");
		alias(EquipmentInventorySlot.BOOTS, "feet", "boots", "boot", "shoes");
		alias(EquipmentInventorySlot.RING, "ring", "rings");
		alias(EquipmentInventorySlot.AMMO, "ammo", "ammunition", "quiver");
	}

	private static final Set<String> TWO_HANDED_ALIASES = Set.of("2h", "twohanded", "two-handed");

	private final Set<EquipmentInventorySlot> slots;
	/** Only two-handed weapons, from {@code slot:2h}. */
	private final boolean twoHanded;
	/** Text the item name must contain, already lower case; empty for none. */
	private final String nameText;

	private SlotQuery(Set<EquipmentInventorySlot> slots, boolean twoHanded, String nameText)
	{
		this.slots = Collections.unmodifiableSet(slots);
		this.twoHanded = twoHanded;
		this.nameText = nameText;
	}

	private static void alias(EquipmentInventorySlot slot, String... names)
	{
		for (String name : names)
		{
			ALIASES.put(name, slot);
		}
	}

	/**
	 * Parses a bank search.
	 *
	 * @return the query, or null if the search has no {@code slot:} word or names no known slot,
	 * in which case the plugin leaves the search to the game and to other plugins.
	 */
	public static SlotQuery parse(String search)
	{
		if (search == null)
		{
			return null;
		}

		Set<EquipmentInventorySlot> slots = EnumSet.noneOf(EquipmentInventorySlot.class);
		boolean twoHanded = false;
		boolean sawPrefix = false;
		StringBuilder name = new StringBuilder();

		for (String word : search.toLowerCase(Locale.ROOT).trim().split("\\s+"))
		{
			if (word.startsWith(PREFIX))
			{
				sawPrefix = true;
				for (String part : word.substring(PREFIX.length()).split(","))
				{
					if (TWO_HANDED_ALIASES.contains(part))
					{
						twoHanded = true;
					}
					else if (ALIASES.containsKey(part))
					{
						slots.add(ALIASES.get(part));
					}
				}
			}
			else if (!word.isEmpty())
			{
				if (name.length() > 0)
				{
					name.append(' ');
				}
				name.append(word);
			}
		}

		if (!sawPrefix || (slots.isEmpty() && !twoHanded))
		{
			return null;
		}
		return new SlotQuery(slots, twoHanded, name.toString());
	}

	/**
	 * @param slotIdx the item's equipment slot index, or -1 if it can't be worn
	 * @param isTwoHanded whether the item is a two-handed weapon
	 * @param itemName the item's name
	 */
	public boolean matches(int slotIdx, boolean isTwoHanded, String itemName)
	{
		if (slotIdx < 0)
		{
			return false;
		}

		boolean slotMatch = (twoHanded && isTwoHanded)
			|| slots.stream().anyMatch(s -> s.getSlotIdx() == slotIdx);
		if (!slotMatch)
		{
			return false;
		}

		return nameText.isEmpty()
			|| (itemName != null && itemName.toLowerCase(Locale.ROOT).contains(nameText));
	}
}
