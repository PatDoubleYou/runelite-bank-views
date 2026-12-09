package com.bankviews;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup(BankViewsConfig.GROUP)
public interface BankViewsConfig extends Config
{
	String GROUP = "bankviews";
	String MAX_ITEMS_KEY = "wardrobeMaxItems";

	@Range(min = 50, max = 3000)
	@ConfigItem(
		keyName = MAX_ITEMS_KEY,
		name = "Wardrobe item limit",
		description = "The most items the wardrobe puts in the bank at once. Higher numbers show more of the"
			+ " every-item view but can make the bank slower to open.",
		position = 1
	)
	default int wardrobeMaxItems()
	{
		return 800;
	}
}
