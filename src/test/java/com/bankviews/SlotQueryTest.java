package com.bankviews;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import java.util.EnumSet;
import net.runelite.api.EquipmentInventorySlot;
import org.junit.Test;

public class SlotQueryTest
{
	private static final int HEAD = EquipmentInventorySlot.HEAD.getSlotIdx();
	private static final int BODY = EquipmentInventorySlot.BODY.getSlotIdx();
	private static final int LEGS = EquipmentInventorySlot.LEGS.getSlotIdx();
	private static final int WEAPON = EquipmentInventorySlot.WEAPON.getSlotIdx();

	@Test
	public void ordinarySearchesAreIgnored()
	{
		assertNull(SlotQuery.parse(null));
		assertNull(SlotQuery.parse(""));
		assertNull(SlotQuery.parse("dragon"));
		assertNull(SlotQuery.parse("tag:pvm"));
	}

	@Test
	public void unknownSlotIsIgnored()
	{
		assertNull(SlotQuery.parse("slot:"));
		assertNull(SlotQuery.parse("slot:banana"));
	}

	@Test
	public void aliasesMapToSlots()
	{
		assertEquals(EnumSet.of(EquipmentInventorySlot.HEAD), SlotQuery.parse("slot:helmets").getSlots());
		assertEquals(EnumSet.of(EquipmentInventorySlot.BODY), SlotQuery.parse("slot:tops").getSlots());
		assertEquals(EnumSet.of(EquipmentInventorySlot.BOOTS), SlotQuery.parse("slot:feet").getSlots());
	}

	@Test
	public void caseIsIgnored()
	{
		assertEquals(EnumSet.of(EquipmentInventorySlot.HEAD), SlotQuery.parse("SLOT:Head").getSlots());
	}

	@Test
	public void commasAndRepeatedWordsCombine()
	{
		EnumSet<EquipmentInventorySlot> expected = EnumSet.of(EquipmentInventorySlot.BODY, EquipmentInventorySlot.LEGS);
		assertEquals(expected, SlotQuery.parse("slot:body,legs").getSlots());
		assertEquals(expected, SlotQuery.parse("slot:body slot:legs").getSlots());
	}

	@Test
	public void matchesOnlyChosenSlots()
	{
		SlotQuery q = SlotQuery.parse("slot:head");
		assertTrue(q.matches(HEAD, false, "Bronze full helm"));
		assertFalse(q.matches(BODY, false, "Bronze platebody"));
		assertFalse(q.matches(-1, false, "Lobster"));
	}

	@Test
	public void extraWordsFilterByName()
	{
		SlotQuery q = SlotQuery.parse("slot:body,legs  Dragon");
		assertNotNull(q);
		assertEquals("dragon", q.getNameText());
		assertTrue(q.matches(LEGS, false, "Dragon platelegs"));
		assertFalse(q.matches(LEGS, false, "Rune platelegs"));
		assertFalse(q.matches(HEAD, false, "Dragon med helm"));
	}

	@Test
	public void twoHandedFilter()
	{
		SlotQuery q = SlotQuery.parse("slot:2h");
		assertTrue(q.matches(WEAPON, true, "Dragon 2h sword"));
		assertFalse(q.matches(WEAPON, false, "Abyssal whip"));
	}
}
