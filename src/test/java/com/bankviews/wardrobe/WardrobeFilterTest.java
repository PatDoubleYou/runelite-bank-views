package com.bankviews.wardrobe;

import com.bankviews.wardrobe.WardrobeOptions.ColourMatch;
import com.bankviews.wardrobe.WardrobeOptions.Group;
import com.bankviews.wardrobe.WardrobeOptions.Sort;
import java.util.EnumSet;
import net.runelite.api.EquipmentInventorySlot;
import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class WardrobeFilterTest
{
	@Test
	public void savesAndRestoresEverySetting()
	{
		WardrobeFilter filter = new WardrobeFilter(
			EnumSet.of(EquipmentInventorySlot.HEAD, EquipmentInventorySlot.LEGS), false, "hood | of",
			EnumSet.of(NamedColour.RED, NamedColour.GREEN), ColourMatch.ANY, Sort.RAINBOW, Group.COLOUR);
		assertEquals(filter, WardrobeFilter.decode(filter.encode()));
	}

	@Test
	public void restoresTheDefault()
	{
		assertEquals(WardrobeFilter.DEFAULT, WardrobeFilter.decode(WardrobeFilter.DEFAULT.encode()));
	}

	@Test
	public void damagedTextGivesTheDefault()
	{
		assertEquals(WardrobeFilter.DEFAULT, WardrobeFilter.decode(null));
		assertEquals(WardrobeFilter.DEFAULT, WardrobeFilter.decode("v1|HEAD|true"));
		assertEquals(WardrobeFilter.DEFAULT, WardrobeFilter.decode("v1|HAT|true||MAIN|NAME|SLOT|"));
	}
}
