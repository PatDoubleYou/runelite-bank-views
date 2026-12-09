package com.bankviews.wardrobe;

import java.util.Locale;
import net.runelite.api.EquipmentInventorySlot;

/** Friendly slot names. */
public final class SlotNames
{
	private SlotNames()
	{
	}

	public static String of(EquipmentInventorySlot slot)
	{
		switch (slot)
		{
			case AMULET:
				return "Neck";
			case GLOVES:
				return "Hands";
			case BOOTS:
				return "Feet";
			default:
				String name = slot.name().toLowerCase(Locale.ROOT);
				return Character.toUpperCase(name.charAt(0)) + name.substring(1);
		}
	}

	/** @return the slot with this index, or null */
	public static EquipmentInventorySlot slot(int slotIdx)
	{
		for (EquipmentInventorySlot slot : EquipmentInventorySlot.values())
		{
			if (slot.getSlotIdx() == slotIdx)
			{
				return slot;
			}
		}
		return null;
	}
}
