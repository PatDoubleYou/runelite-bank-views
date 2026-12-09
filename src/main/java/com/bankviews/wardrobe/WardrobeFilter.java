package com.bankviews.wardrobe;

import com.bankviews.wardrobe.WardrobeOptions.ColourMatch;
import com.bankviews.wardrobe.WardrobeOptions.Group;
import com.bankviews.wardrobe.WardrobeOptions.Sort;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.Value;
import net.runelite.api.EquipmentInventorySlot;

/** What the wardrobe panel's controls are set to. */
@Value
public class WardrobeFilter
{
	public static final WardrobeFilter DEFAULT = new WardrobeFilter(
		EnumSet.noneOf(EquipmentInventorySlot.class), true, "",
		EnumSet.noneOf(NamedColour.class), ColourMatch.MAIN, Sort.NAME, Group.SLOT);

	/** Slots to show; empty means every slot. */
	Set<EquipmentInventorySlot> slots;
	/** Only items in your bank, rather than every wearable item in the game. */
	boolean ownedOnly;
	/** Text the item name must contain, lower case; empty for none. */
	String nameText;
	/** Colours to show; empty means any colour. */
	Set<NamedColour> colours;
	ColourMatch colourMatch;
	Sort sort;
	Group group;

	public WardrobeFilter(Set<EquipmentInventorySlot> slots, boolean ownedOnly, String nameText,
		Set<NamedColour> colours, ColourMatch colourMatch, Sort sort, Group group)
	{
		this.slots = Collections.unmodifiableSet(slots.isEmpty()
			? EnumSet.noneOf(EquipmentInventorySlot.class)
			: EnumSet.copyOf(slots));
		this.ownedOnly = ownedOnly;
		this.nameText = nameText == null ? "" : nameText.trim().toLowerCase(Locale.ROOT);
		this.colours = Collections.unmodifiableSet(colours.isEmpty()
			? EnumSet.noneOf(NamedColour.class)
			: EnumSet.copyOf(colours));
		this.colourMatch = colourMatch;
		this.sort = sort;
		this.group = group;
	}

	/** A one-line form for saving in the config. */
	public String encode()
	{
		return "v1|" + names(slots) + "|" + ownedOnly + "|" + names(colours) + "|" + colourMatch.name()
			+ "|" + sort.name() + "|" + group.name() + "|" + nameText;
	}

	/** @return the filter, or DEFAULT if the text is missing or damaged */
	public static WardrobeFilter decode(String text)
	{
		if (text == null)
		{
			return DEFAULT;
		}
		String[] parts = text.split("\\|", 8);
		if (parts.length != 8 || !"v1".equals(parts[0]))
		{
			return DEFAULT;
		}
		try
		{
			Set<EquipmentInventorySlot> slots = EnumSet.noneOf(EquipmentInventorySlot.class);
			for (String name : list(parts[1]))
			{
				slots.add(EquipmentInventorySlot.valueOf(name));
			}
			Set<NamedColour> colours = EnumSet.noneOf(NamedColour.class);
			for (String name : list(parts[3]))
			{
				colours.add(NamedColour.valueOf(name));
			}
			return new WardrobeFilter(slots, Boolean.parseBoolean(parts[2]), parts[7], colours,
				ColourMatch.valueOf(parts[4]), Sort.valueOf(parts[5]), Group.valueOf(parts[6]));
		}
		catch (IllegalArgumentException e)
		{
			return DEFAULT;
		}
	}

	private static String names(Set<? extends Enum<?>> values)
	{
		return values.stream().map(Enum::name).collect(Collectors.joining(","));
	}

	private static String[] list(String text)
	{
		return text.isEmpty() ? new String[0] : text.split(",");
	}

	/** Whether colour data is needed to show this view. */
	public boolean usesColour()
	{
		return !colours.isEmpty() || sort == Sort.RAINBOW || group == Group.COLOUR;
	}

	boolean matchesSlot(WardrobeItem item)
	{
		return slots.isEmpty() || slots.stream().anyMatch(s -> s.getSlotIdx() == item.getSlotIdx());
	}

	boolean matchesName(WardrobeItem item)
	{
		return nameText.isEmpty() || item.getName().toLowerCase(Locale.ROOT).contains(nameText);
	}

	/** @param itemColours the item's colours, or null if they haven't been worked out yet */
	boolean matchesColour(ItemColours itemColours)
	{
		if (colours.isEmpty())
		{
			return true;
		}
		if (itemColours == null)
		{
			return false;
		}
		if (colourMatch == ColourMatch.MAIN)
		{
			return colours.contains(itemColours.main());
		}
		return itemColours.getShares().stream().anyMatch(s -> colours.contains(s.getColour()));
	}
}
