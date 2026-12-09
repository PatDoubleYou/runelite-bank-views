package com.bankviews.wardrobe;

import lombok.Value;

/** Details shown on the panel's item card. */
@Value
public class WardrobeItemInfo
{
	int id;
	String name;
	/** Such as "Weapon, two-handed". */
	String slotName;
	/** The item's colours, or null if they aren't worked out yet. */
	ItemColours colours;
	/** Grand Exchange price, or 0 if it has none. */
	long gePrice;
	int highAlch;
	/** How many you have: bank, worn and inventory together. 0 if none, or the bank isn't known yet. */
	int bankQuantity;
	boolean members;
	boolean tradeable;
}
