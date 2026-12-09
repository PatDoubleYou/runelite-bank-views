package com.bankviews.wardrobe;

import java.util.Locale;
import java.util.regex.Pattern;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.Value;

/** One wearable item in the game, as the wardrobe sees it. */
@Value
public class WardrobeItem
{
	/**
	 * Charge, dose and wear numbers at the end of a name: "Dharok's helm 75", "Amulet of glory(4)",
	 * "Crystal shield 7/10", "Black mask (10)", "Something (50%)".
	 */
	private static final Pattern VARIANT_SUFFIX = Pattern.compile("\\s*(\\(\\d+%?\\)|\\d+/\\d+|\\d+%?)$");

	int id;
	String name;
	/** Equipment slot index, as in {@link net.runelite.api.EquipmentInventorySlot#getSlotIdx()}. */
	int slotIdx;
	boolean twoHanded;
	int highAlch;
	/** The name in lower case, worked out once because every refresh compares names. */
	@EqualsAndHashCode.Exclude
	@ToString.Exclude
	String lowerName;
	/** The name without charge or wear numbers, lower case, so variants of one item group together. */
	@EqualsAndHashCode.Exclude
	@ToString.Exclude
	String baseName;

	public WardrobeItem(int id, String name, int slotIdx, boolean twoHanded, int highAlch)
	{
		this.id = id;
		this.name = name;
		this.slotIdx = slotIdx;
		this.twoHanded = twoHanded;
		this.highAlch = highAlch;
		this.lowerName = name.toLowerCase(Locale.ROOT);
		this.baseName = baseName(name);
	}

	public String baseName()
	{
		return baseName;
	}

	static String baseName(String name)
	{
		String lower = name.toLowerCase(Locale.ROOT).trim();
		String stripped = VARIANT_SUFFIX.matcher(lower).replaceAll("");
		// Keep names that are only a number rather than turning them into "".
		return stripped.isEmpty() ? lower : stripped;
	}
}
