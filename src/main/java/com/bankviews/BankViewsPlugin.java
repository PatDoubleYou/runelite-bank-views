package com.bankviews;

import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;

@Slf4j
@PluginDescriptor(
	name = "Bank Views",
	description = "Filter your bank by equipment slot, e.g. search slot:head or slot:body,legs",
	tags = {"bank", "search", "filter", "slot", "fashionscape", "equipment"}
)
public class BankViewsPlugin extends Plugin
{
	/** Script callback the bank runs once per item while a search is active. */
	private static final String BANK_SEARCH_FILTER = "bankSearchFilter";

	@Inject
	private Client client;

	@Inject
	private ItemManager itemManager;

	// The search text is the same for every item in one pass, so parse it once.
	private String lastSearch;
	private SlotQuery lastQuery;

	@Override
	protected void startUp()
	{
		log.debug("Bank Views started");
	}

	@Override
	protected void shutDown()
	{
		lastSearch = null;
		lastQuery = null;
		log.debug("Bank Views stopped");
	}

	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		if (!BANK_SEARCH_FILTER.equals(event.getEventName()))
		{
			return;
		}

		int[] intStack = client.getIntStack();
		int intStackSize = client.getIntStackSize();
		Object[] objectStack = client.getObjectStack();
		int objectStackSize = client.getObjectStackSize();

		int itemId = intStack[intStackSize - 1];
		String search = (String) objectStack[objectStackSize - 1];

		SlotQuery query = queryFor(search);
		if (query == null)
		{
			// Not a slot: search; leave the result to the game and other plugins.
			return;
		}

		intStack[intStackSize - 2] = matches(query, itemId) ? 1 : 0;
	}

	private SlotQuery queryFor(String search)
	{
		if (search == null || !search.equals(lastSearch))
		{
			lastSearch = search;
			lastQuery = SlotQuery.parse(search);
		}
		return lastQuery;
	}

	private boolean matches(SlotQuery query, int itemId)
	{
		// Turns placeholders and noted items into the real item.
		int canonicalId = itemManager.canonicalize(itemId);
		ItemStats stats = itemManager.getItemStats(canonicalId);
		if (stats == null || !stats.isEquipable() || stats.getEquipment() == null)
		{
			return false;
		}

		ItemEquipmentStats equipment = stats.getEquipment();
		String name = query.getNameText().isEmpty()
			? null
			: itemManager.getItemComposition(canonicalId).getName();
		return query.matches(equipment.getSlot(), equipment.isTwoHanded(), name);
	}
}
