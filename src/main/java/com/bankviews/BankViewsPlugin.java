package com.bankviews;

import com.bankviews.wardrobe.ColourAnalyzer;
import com.bankviews.wardrobe.GridBackground;
import com.bankviews.wardrobe.ItemGrid;
import com.bankviews.wardrobe.ItemColours;
import com.bankviews.wardrobe.SlotNames;
import com.bankviews.wardrobe.WardrobeFilter;
import com.bankviews.wardrobe.WardrobeIcon;
import com.bankviews.wardrobe.WardrobeItem;
import com.bankviews.wardrobe.WardrobeItemInfo;
import com.bankviews.wardrobe.WardrobePanel;
import com.bankviews.wardrobe.WardrobeView;
import com.google.inject.Provides;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import javax.inject.Inject;
import javax.swing.SwingUtilities;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Constants;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Point;
import net.runelite.api.ScriptID;
import net.runelite.api.SpritePixels;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.events.ScriptPostFired;
import net.runelite.api.events.WidgetLoaded;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.events.RuneScapeProfileChanged;
import net.runelite.client.game.ItemEquipmentStats;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStats;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDependency;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.banktags.BankTagsPlugin;
import net.runelite.client.plugins.banktags.BankTagsService;
import net.runelite.client.plugins.banktags.TagManager;
import net.runelite.client.plugins.banktags.tabs.Layout;
import net.runelite.client.plugins.banktags.tabs.LayoutManager;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.JagexColors;
import net.runelite.client.ui.NavigationButton;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.LinkBrowser;
import net.runelite.client.util.QuantityFormatter;

@Slf4j
@PluginDescriptor(
	name = "Bank Views",
	description = "Filter your bank by equipment slot (slot:head) and browse a wardrobe of wearable items by slot and colour",
	tags = {"bank", "search", "filter", "slot", "fashionscape", "equipment", "wardrobe", "colour", "color"},
	internalName = "bankviews"
)
@PluginDependency(BankTagsPlugin.class)
public class BankViewsPlugin extends Plugin implements WardrobePanel.Listener
{
	/** Script callback the bank runs once per item while a search is active. */
	private static final String BANK_SEARCH_FILTER = "bankSearchFilter";

	/** The menu option that shows an item's card. */
	private static final String INFO_OPTION = "Wardrobe info";
	/** Where the panel's settings are saved, so they survive a restart. */
	private static final String KEY_FILTER = "wardrobeFilter";
	private static final String KEY_SHOW_IN_BANK = "wardrobeShowInBank";
	private static final String KEY_GRID_SIZE = "wardrobeGridSize";
	private static final String KEY_GRID_BACKGROUND = "wardrobeGridBackground";
	private static final String KEY_FOLDED = "wardrobeFoldedSections";
	/** The inventory actions that put an item on. Some items have equipment stats but can't be worn. */
	private static final Set<String> WEAR_ACTIONS = Set.of("Wear", "Wield", "Equip");
	/** Per account: the wearable items in your bank, so "only my items" works before the bank is opened. */
	private static final String KEY_OWNED = "ownedWearables";
	/** Name of the bank tag that shows the wardrobe. Only this plugin uses it. */
	static final String WARDROBE_TAG = "bankviews-wardrobe";

	/**
	 * Time per client tick for the background work (listing items, working out colours). Small, so it
	 * never makes the game stutter; it stops early when the time is used up.
	 */
	private static final long CATALOG_BUDGET_NANOS = 3_000_000;
	private static final long COLOUR_BUDGET_NANOS = 2_000_000;

	private static final String WIKI_LOOKUP = "https://oldschool.runescape.wiki/w/Special:Lookup?type=item&id=";

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private ItemManager itemManager;

	@Inject
	private SpriteManager spriteManager;

	@Inject
	private ClientToolbar clientToolbar;

	@Inject
	private ScheduledExecutorService executor;

	@Inject
	private BankViewsConfig config;

	@Inject
	private BankTagsService bankTagsService;

	@Inject
	private TagManager tagManager;

	@Inject
	private LayoutManager layoutManager;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private ConfigManager configManager;

	@Inject
	private WardrobeLabelOverlay labelOverlay;

	// slot: search. The search text is the same for every item in one pass, so parse it once.
	private String lastSearch;
	private SlotQuery lastQuery;

	// Wardrobe. Everything below is only touched on the client thread, except the volatile fields
	// and the colour store.
	private WardrobePanel panel;
	private NavigationButton navButton;
	private volatile WardrobeFilter wardrobeFilter = WardrobeFilter.DEFAULT;
	private volatile boolean showWardrobe;
	/** Whether the wardrobe has been used this session (panel opened, or shown in the bank). Until then it does no work. */
	private volatile boolean wardrobeActive;
	/** False once the plugin has stopped, so late background work does nothing. */
	private volatile boolean running;
	/** The next refresh with the bank open should switch the bank to the wardrobe (the user asked for it). */
	private boolean takeOverBank;
	/** The item list while it's being built, a slice per tick, and the next item id to look at. */
	private List<WardrobeItem> catalogInProgress;
	private int catalogNextId;
	private long catalogStartNanos;
	/** Every wearable item in the game, built from the local game data the first time it's needed. */
	private List<WardrobeItem> catalog;
	/** Wearable items in the bank, or null until the bank has been opened this session. */
	private Set<Integer> ownedIds;
	/** How many of each wearable item are in the bank. */
	private Map<Integer, Integer> ownedQuantities = Collections.emptyMap();
	/** What was last saved to the account's config, to avoid saving the same thing twice. */
	private Map<Integer, Integer> savedOwned;
	/** Wearables in the bank (null until it's been seen or loaded), worn, and in the inventory. */
	private Map<Integer, Integer> bankQuantities;
	private Map<Integer, Integer> wornQuantities = Collections.emptyMap();
	private Map<Integer, Integer> invQuantities = Collections.emptyMap();
	private Set<Integer> shownIds = Collections.emptySet();
	private int[] savedLayout;

	private final ColourStore colourStore = new ColourStore();
	private volatile boolean coloursLoaded;
	/** Items whose colours still need working out, your own first. */
	private final Deque<Integer> colourQueue = new ArrayDeque<>();
	private boolean colourQueueFilled;
	private int analysedSinceStatus;

	@Provides
	BankViewsConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(BankViewsConfig.class);
	}

	@Override
	protected void startUp()
	{
		panel = new WardrobePanel(this, itemManager, spriteManager);
		navButton = NavigationButton.builder()
			.tooltip("Bank Views wardrobe")
			.icon(WardrobeIcon.create())
			.priority(8)
			.panel(panel)
			.build();
		running = true;
		clientToolbar.addNavigation(navButton);
		tagManager.registerTag(WARDROBE_TAG, this::wardrobeContains);
		labelOverlay.setShowing(this::wardrobeTabOpen);
		overlayManager.add(labelOverlay);

		// Put the panel back how it was. If the client was closed without the plugin stopping, the
		// bank may still remember the wardrobe tab; the first refresh puts that right too.
		wardrobeFilter = WardrobeFilter.decode(configManager.getConfiguration(BankViewsConfig.GROUP, KEY_FILTER));
		showWardrobe = Boolean.parseBoolean(configManager.getConfiguration(BankViewsConfig.GROUP, KEY_SHOW_IN_BANK));
		panel.restore(wardrobeFilter, showWardrobe);
		panel.restoreLook(savedGridSize(),
			GridBackground.named(configManager.getConfiguration(BankViewsConfig.GROUP, KEY_GRID_BACKGROUND)));
		String folded = configManager.getConfiguration(BankViewsConfig.GROUP, KEY_FOLDED);
		panel.restoreFolded(folded == null || folded.isEmpty()
			? Collections.emptySet() : new HashSet<>(Arrays.asList(folded.split(","))));
		wardrobeActive = showWardrobe;
		if (!showWardrobe)
		{
			layoutManager.removeLayout(WARDROBE_TAG);
		}
		clientThread.invokeLater(this::loadOwned);

		executor.execute(() ->
		{
			try
			{
				colourStore.load(getPluginDirectory());
			}
			catch (IOException e)
			{
				log.warn("Couldn't open the plugin folder", e);
			}
			if (!running)
			{
				return;
			}
			coloursLoaded = true;
			clientThread.invokeLater(() -> refreshWardrobe(true));
		});
		log.debug("Bank Views started");
	}

	private int savedGridSize()
	{
		try
		{
			String size = configManager.getConfiguration(BankViewsConfig.GROUP, KEY_GRID_SIZE);
			return size == null ? 125 : Math.max(100, Math.min(200, Integer.parseInt(size)));
		}
		catch (NumberFormatException e)
		{
			return 125;
		}
	}

	@Override
	protected void shutDown()
	{
		clientToolbar.removeNavigation(navButton);
		tagManager.unregisterTag(WARDROBE_TAG);
		overlayManager.remove(labelOverlay);
		labelOverlay.setSections(Collections.emptyList());
		running = false;
		panel = null;
		navButton = null;
		showWardrobe = false;
		wardrobeActive = false;
		wardrobeFilter = WardrobeFilter.DEFAULT;
		coloursLoaded = false;
		// Saves what was worked out, then frees the memory.
		saveColours(true);

		// The rest is client-thread state. Closing the tab and removing its layout happen here, after
		// any refresh already running on the client thread, so nothing can save the layout again.
		clientThread.invoke(() ->
		{
			if (WARDROBE_TAG.equals(bankTagsService.getActiveTag()))
			{
				bankTagsService.closeBankTag();
			}
			layoutManager.removeLayout(WARDROBE_TAG);
			takeOverBank = false;
			catalogInProgress = null;
			catalog = null;
			ownedIds = null;
			ownedQuantities = Collections.emptyMap();
			savedOwned = null;
			bankQuantities = null;
			wornQuantities = Collections.emptyMap();
			invQuantities = Collections.emptyMap();
			shownIds = Collections.emptySet();
			savedLayout = null;
			colourQueue.clear();
			colourQueueFilled = false;
			analysedSinceStatus = 0;
			lastSearch = null;
			lastQuery = null;
		});
		log.debug("Bank Views stopped");
	}

	// ---- slot: search -------------------------------------------------------------------------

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

	// ---- wardrobe: panel callbacks (Swing thread) ---------------------------------------------

	@Override
	public void wardrobeChanged(WardrobeFilter filter, boolean showInBank)
	{
		// The panel only calls this after typing has paused, so this is one save per real change.
		wardrobeFilter = filter;
		showWardrobe = showInBank;
		wardrobeActive = true;
		configManager.setConfiguration(BankViewsConfig.GROUP, KEY_FILTER, filter.encode());
		configManager.setConfiguration(BankViewsConfig.GROUP, KEY_SHOW_IN_BANK, String.valueOf(showInBank));
		clientThread.invokeLater(() ->
		{
			takeOverBank = true;
			refreshWardrobe(true);
		});
	}

	@Override
	public void panelOpened()
	{
		if (!wardrobeActive)
		{
			wardrobeActive = true;
			clientThread.invokeLater(() -> refreshWardrobe(true));
		}
	}

	@Override
	public void gridLookChanged(int scalePercent, GridBackground background)
	{
		configManager.setConfiguration(BankViewsConfig.GROUP, KEY_GRID_SIZE, String.valueOf(scalePercent));
		configManager.setConfiguration(BankViewsConfig.GROUP, KEY_GRID_BACKGROUND, background.name());
	}

	@Override
	public void foldedChanged(Set<String> folded)
	{
		configManager.setConfiguration(BankViewsConfig.GROUP, KEY_FOLDED, String.join(",", folded));
	}

	@Override
	public void showInfo(int itemId)
	{
		clientThread.invokeLater(() -> showItemInfo(itemId));
	}

	@Override
	public void openWiki(int itemId)
	{
		// Only opens the page in the browser; the plugin never downloads anything from the wiki.
		LinkBrowser.browse(WIKI_LOOKUP + itemId);
	}

	// ---- wardrobe: game events ----------------------------------------------------------------

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		// Only the visible setting changes the view; the rest of the group is saved panel state.
		if (BankViewsConfig.GROUP.equals(event.getGroup()) && BankViewsConfig.MAX_ITEMS_KEY.equals(event.getKey()))
		{
			clientThread.invokeLater(() -> refreshWardrobe(true));
		}
	}

	@Subscribe
	public void onWidgetLoaded(WidgetLoaded event)
	{
		if (event.getGroupId() == InterfaceID.BANKMAIN)
		{
			// Let the bank and Bank Tags finish opening first. Opening the bank shows the wardrobe when
			// it's switched on, and closes a leftover wardrobe tab when it's off.
			takeOverBank = true;
			clientThread.invokeLater(() -> refreshWardrobe(true));
		}
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		int containerId = event.getContainerId();
		if (containerId == InventoryID.BANK)
		{
			bankQuantities = wearables(event.getItemContainer());
			// Saved only when which items you have changes, not on every quantity change.
			if (savedOwned == null || !bankQuantities.keySet().equals(savedOwned.keySet()))
			{
				saveOwned(bankQuantities);
			}
		}
		else if (containerId == InventoryID.WORN)
		{
			wornQuantities = wearables(event.getItemContainer());
		}
		else if (containerId == InventoryID.INV)
		{
			invQuantities = wearables(event.getItemContainer());
		}
		else
		{
			return;
		}
		updateOwned();
	}

	/** What you have is your bank, what you're wearing and your inventory, once the bank is known. */
	private void updateOwned()
	{
		if (bankQuantities == null)
		{
			return;
		}
		Map<Integer, Integer> all = new HashMap<>(bankQuantities);
		wornQuantities.forEach((id, qty) -> all.merge(id, qty, Integer::sum));
		invQuantities.forEach((id, qty) -> all.merge(id, qty, Integer::sum));
		ownedQuantities = all;
		Set<Integer> owned = new HashSet<>(all.keySet());
		if (!owned.equals(ownedIds))
		{
			ownedIds = owned;
			queueOwnedColours();
			refreshWardrobe();
		}
	}

	@Subscribe
	public void onRuneScapeProfileChanged(RuneScapeProfileChanged event)
	{
		// A different account: forget the last one's bank and load this one's.
		clientThread.invokeLater(() ->
		{
			ownedIds = null;
			ownedQuantities = Collections.emptyMap();
			bankQuantities = null;
			savedOwned = null;
			loadOwned();
		});
	}

	/** Loads the bank contents saved for this account, if the bank hasn't been seen yet this session. */
	private void loadOwned()
	{
		if (bankQuantities != null)
		{
			return;
		}
		String text = configManager.getRSProfileConfiguration(BankViewsConfig.GROUP, KEY_OWNED);
		if (text == null || text.isEmpty())
		{
			refreshWardrobe();
			return;
		}
		Map<Integer, Integer> quantities = new HashMap<>();
		for (String pair : text.split(","))
		{
			String[] parts = pair.split(":");
			try
			{
				quantities.put(Integer.parseInt(parts[0]), parts.length > 1 ? Integer.parseInt(parts[1]) : 1);
			}
			catch (NumberFormatException e)
			{
				// Skip a damaged entry.
			}
		}
		savedOwned = quantities;
		bankQuantities = quantities;
		updateOwned();
	}

	private void saveOwned(Map<Integer, Integer> quantities)
	{
		savedOwned = quantities;
		StringBuilder text = new StringBuilder();
		quantities.forEach((id, qty) -> text.append(text.length() == 0 ? "" : ",").append(id).append(':').append(qty));
		configManager.setRSProfileConfiguration(BankViewsConfig.GROUP, KEY_OWNED, text.toString());
	}

	@Subscribe
	public void onClientTick(ClientTick event)
	{
		if (catalogInProgress != null)
		{
			continueCatalog();
			return;
		}
		if (colourQueue.isEmpty() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		long start = System.nanoTime();
		while (!colourQueue.isEmpty() && System.nanoTime() - start < COLOUR_BUDGET_NANOS)
		{
			int id = colourQueue.pollFirst();
			if (!colourStore.has(id))
			{
				analyseColours(id);
				analysedSinceStatus++;
			}
		}

		if (colourQueue.isEmpty())
		{
			// Everything is worked out: save it and redraw the wardrobe with the full colour data.
			analysedSinceStatus = 0;
			saveColours();
			refreshWardrobe();
		}
		else if (analysedSinceStatus >= 300)
		{
			analysedSinceStatus = 0;
			// Counts and the status line only; the bank is redrawn once at the end.
			refreshWardrobe(false);
		}
	}

	/**
	 * Items you don't own have no menu options of their own, so "Wardrobe info" becomes their
	 * left-click. This runs every frame while the menu is closed, as the menu is rebuilt each frame.
	 */
	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		if (client.isMenuOpen())
		{
			return;
		}

		Widget item = hoveredWardrobeItem();
		if (item != null && !hasActions(item))
		{
			// Added last, so it's the top entry: the left-click.
			addInfoEntry(-1, item.getItemId());
		}
	}

	/** Right-click on an item you own adds "Wardrobe info" just above Cancel. */
	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		for (MenuEntry entry : client.getMenu().getMenuEntries())
		{
			if (INFO_OPTION.equals(entry.getOption()))
			{
				return; // already there as the left-click
			}
		}

		Widget item = hoveredWardrobeItem();
		if (item != null)
		{
			// Index 1 puts it just above Cancel, so it never replaces the item's own left-click.
			addInfoEntry(1, item.getItemId());
		}
	}

	/** Only shows details in the side panel; nothing is sent to the game. */
	private void addInfoEntry(int index, int itemId)
	{
		String name = itemManager.getItemComposition(itemManager.canonicalize(itemId)).getName();
		client.getMenu().createMenuEntry(index)
			.setOption(INFO_OPTION)
			.setTarget(ColorUtil.wrapWithColorTag(name, JagexColors.MENU_TARGET))
			.setType(MenuAction.RUNELITE)
			.onClick(e -> showItemInfo(itemId));
	}

	/** The wardrobe item under the mouse, or null. */
	private Widget hoveredWardrobeItem()
	{
		if (!wardrobeTabOpen())
		{
			return null;
		}

		Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		if (items == null || items.isHidden() || items.getChildren() == null)
		{
			return null;
		}

		Point mouse = client.getMouseCanvasPosition();
		if (!items.getBounds().contains(mouse.getX(), mouse.getY()))
		{
			return null;
		}

		for (Widget child : items.getChildren())
		{
			if (child != null && !child.isHidden() && child.getItemId() > 0
				&& child.getBounds().contains(mouse.getX(), mouse.getY()))
			{
				return child;
			}
		}
		return null;
	}

	private static boolean hasActions(Widget widget)
	{
		String[] actions = widget.getActions();
		if (actions != null)
		{
			for (String action : actions)
			{
				if (action != null && !action.isEmpty())
				{
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * The bank's own script sizes the scroll area from the items you own, so a long wardrobe of
	 * faded "not owned" items gets cut off. Stretch the scroll area to the last item after the bank
	 * finishes building.
	 */
	@Subscribe
	public void onScriptPostFired(ScriptPostFired event)
	{
		if (event.getScriptId() != ScriptID.BANKMAIN_FINISHBUILDING || !wardrobeTabOpen() || savedLayout == null)
		{
			return;
		}

		Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		if (items == null || items.getChildren() == null)
		{
			return;
		}

		int last = savedLayout.length - 1;
		while (last >= 0 && savedLayout[last] == -1)
		{
			last--;
		}
		if (last < 0 || last >= items.getChildren().length)
		{
			return;
		}

		Widget lastItem = items.getChild(last);
		if (lastItem == null)
		{
			return;
		}

		int needed = lastItem.getRelativeY() + lastItem.getHeight() + 8;
		if (items.getScrollHeight() < needed)
		{
			items.setScrollHeight(needed);
			client.runScript(ScriptID.UPDATE_SCROLLBAR, InterfaceID.Bankmain.SCROLLBAR, InterfaceID.Bankmain.ITEMS,
				items.getScrollY());
		}
	}

	// ---- wardrobe: work (client thread) -------------------------------------------------------

	private void refreshWardrobe()
	{
		refreshWardrobe(true);
	}

	/** @param updateBank whether to redraw the bank too, or only the panel's counts and status */
	private void refreshWardrobe(boolean updateBank)
	{
		if (panel == null)
		{
			return;
		}

		boolean bankOpen = isBankOpen();
		if (!showWardrobe)
		{
			takeOverBank = false;
			labelOverlay.setSections(Collections.emptyList());
			if (bankOpen && WARDROBE_TAG.equals(bankTagsService.getActiveTag()))
			{
				bankTagsService.closeBankTag();
			}
		}

		if (!wardrobeActive)
		{
			// Nothing is worked out until the wardrobe is first used.
			return;
		}

		if (client.getGameState() != GameState.LOGGED_IN && catalog == null)
		{
			updateStatus("Log in to browse the wardrobe.");
			return;
		}

		if (catalog == null)
		{
			startCatalog();
			updateStatus("Listing wearable items...");
			return;
		}
		fillColourQueue();
		long refreshStart = System.nanoTime();

		WardrobeFilter filter = wardrobeFilter;
		if (filter.isOwnedOnly() && ownedIds == null)
		{
			updateStatus("Open your bank once so the wardrobe knows what you own.");
			updateGrid(Collections.emptyList(), Collections.emptySet(), "Open your bank once");
			return;
		}

		Set<Integer> owned = ownedIds == null ? Collections.emptySet() : ownedIds;
		WardrobeView.Lookup lookup = new WardrobeView.Lookup()
		{
			@Override
			public ItemColours colours(int itemId)
			{
				return colourStore.get(itemId);
			}

			@Override
			public long gePrice(int itemId)
			{
				return itemManager.getItemPrice(itemId);
			}
		};
		WardrobeView.Result result = WardrobeView.build(catalog, owned, filter, lookup);

		int limit = config.wardrobeMaxItems();
		List<WardrobeItem> items = result.getItems();
		int total = items.size();
		if (total > limit)
		{
			items = items.subList(0, limit);
		}

		WardrobeView.BankLayout bankLayout = WardrobeView.layout(items, filter, lookup);
		updateGrid(gridSections(items, bankLayout), owned, "Nothing matches");

		if (updateBank && showWardrobe)
		{
			int[] layout = bankLayout.getPositions();

			// The bank has a fixed number of item squares; anything past them can't be drawn.
			Widget itemsWidget = client.getWidget(InterfaceID.Bankmain.ITEMS);
			Widget[] squares = itemsWidget == null ? null : itemsWidget.getChildren();
			if (squares != null && squares.length > 0 && layout.length > squares.length)
			{
				layout = Arrays.copyOf(layout, squares.length);
			}

			Set<Integer> ids = new HashSet<>();
			for (int id : layout)
			{
				if (id != -1)
				{
					ids.add(id);
				}
			}
			shownIds = ids;

			int drawn = layout.length;
			List<WardrobeView.Section> sections = new ArrayList<>();
			for (WardrobeView.Section section : bankLayout.getSections())
			{
				if (section.getFirstPosition() < drawn)
				{
					sections.add(section);
				}
			}
			labelOverlay.setSections(sections);

			// Bank Tags reads layouts from config, so the wardrobe's layout is saved there: only while
			// the bank is open, only when it changes, and it's removed when the plugin stops.
			boolean wardrobeShowing = WARDROBE_TAG.equals(bankTagsService.getActiveTag());
			if (bankOpen && (takeOverBank || wardrobeShowing))
			{
				if (!Arrays.equals(layout, savedLayout))
				{
					layoutManager.saveLayout(new Layout(WARDROBE_TAG, layout));
					savedLayout = layout;
				}
				// Switches to the wardrobe only when you asked for it; otherwise it just redraws it if
				// it's already showing, and leaves your other tabs alone.
				bankTagsService.openBankTag(WARDROBE_TAG, BankTagsService.OPTION_HIDE_TAG_NAME);
				takeOverBank = false;
			}
		}

		updateCounts(result);
		updateStatus(statusText(result, total, limit, bankOpen, filter));
		log.debug("Wardrobe refresh: {} of {} items in {} ms", total, catalog.size(),
			(System.nanoTime() - refreshStart) / 1_000_000);
	}

	private String statusText(WardrobeView.Result result, int total, int limit, boolean bankOpen, WardrobeFilter filter)
	{
		StringBuilder text = new StringBuilder();
		text.append("<b>").append(QuantityFormatter.formatNumber(total)).append(total == 1 ? " item" : " items").append("</b>");
		if (!filter.isOwnedOnly())
		{
			text.append(", ").append(result.getOwnedCount()).append(" you have");
		}
		if (result.getOwnedValue() > 0)
		{
			text.append("<br>Your matching items are worth ")
				.append(QuantityFormatter.quantityToStackSize(result.getOwnedValue())).append(" gp");
		}
		if (total > limit)
		{
			text.append("<br>The bank shows the first ").append(limit)
				.append(". Narrow it down, or raise the limit in the plugin settings.");
		}

		int done = catalog == null ? 0 : (int) catalog.stream().filter(i -> colourStore.has(i.getId())).count();
		int all = catalog == null ? 0 : catalog.size();
		if (done < all)
		{
			text.append("<br>Colours worked out for ").append(QuantityFormatter.formatNumber(done))
				.append(" of ").append(QuantityFormatter.formatNumber(all)).append(" items so far");
			if (filter.usesColour() && result.getMissingColours() > 0)
			{
				text.append(" (").append(result.getMissingColours()).append(" shown items still waiting)");
			}
		}
		if (showWardrobe && !bankOpen)
		{
			text.append("<br>Open your bank to see them there too.");
		}
		return text.toString();
	}

	/**
	 * Starts listing every wearable item from the game data already on this computer. It's done a
	 * slice per client tick (see onClientTick), so the game never stalls.
	 */
	private void startCatalog()
	{
		if (catalogInProgress == null)
		{
			catalogInProgress = new ArrayList<>();
			catalogNextId = 0;
			catalogStartNanos = System.nanoTime();
		}
	}

	private void continueCatalog()
	{
		long start = System.nanoTime();
		int itemCount = client.getItemCount();
		while (catalogNextId < itemCount && System.nanoTime() - start < CATALOG_BUDGET_NANOS)
		{
			WardrobeItem item = catalogItem(catalogNextId++);
			if (item != null)
			{
				catalogInProgress.add(item);
			}
		}
		if (catalogNextId >= itemCount)
		{
			catalog = catalogInProgress;
			catalogInProgress = null;
			log.debug("Wardrobe catalog: {} wearable items in {} ms", catalog.size(),
				(System.nanoTime() - catalogStartNanos) / 1_000_000);
			refreshWardrobe(true);
		}
	}

	/** @return the item if it's a real, wearable item; otherwise null */
	private WardrobeItem catalogItem(int id)
	{
		if (!isWearable(id))
		{
			return null;
		}
		ItemComposition comp = itemManager.getItemComposition(id);
		String name = comp.getName();
		if (comp.getNote() != -1 || comp.getPlaceholderTemplateId() != -1
			|| name == null || name.isEmpty() || "null".equalsIgnoreCase(name))
		{
			return null;
		}
		ItemEquipmentStats equipment = itemManager.getItemStats(id).getEquipment();
		if (equipment.getSlot() < 0)
		{
			return null;
		}
		return new WardrobeItem(id, name, equipment.getSlot(), equipment.isTwoHanded(), comp.getHaPrice());
	}

	/** Queues every catalog item once colours have loaded from disk, so nothing is analysed twice. */
	private void fillColourQueue()
	{
		if (colourQueueFilled || !coloursLoaded || catalog == null)
		{
			return;
		}
		colourQueueFilled = true;
		for (WardrobeItem item : catalog)
		{
			if (!colourStore.has(item.getId()))
			{
				colourQueue.addLast(item.getId());
			}
		}
		queueOwnedColours();
	}

	/** Moves your own items to the front of the colour queue. */
	private void queueOwnedColours()
	{
		if (!colourQueueFilled || ownedIds == null)
		{
			return;
		}
		for (int id : ownedIds)
		{
			if (!colourStore.has(id))
			{
				colourQueue.addFirst(id);
			}
		}
	}

	private ItemColours analyseColours(int itemId)
	{
		// No outline and no shadow, so only the item's own pixels count.
		SpritePixels sprite = client.createItemSprite(itemId, 1, 0, 0, 0, false, Constants.CLIENT_DEFAULT_ZOOM);
		ItemColours itemColours = sprite == null ? ItemColours.NONE : ColourAnalyzer.analyse(sprite.getPixels());
		colourStore.put(itemId, itemColours);
		return itemColours;
	}

	private void saveColours()
	{
		saveColours(false);
	}

	/** Saves on the executor, never the client thread. @param thenClear also free the memory afterwards */
	private void saveColours(boolean thenClear)
	{
		executor.execute(() ->
		{
			try
			{
				colourStore.save(getPluginDirectory());
			}
			catch (IOException e)
			{
				log.warn("Couldn't open the plugin folder", e);
			}
			if (thenClear)
			{
				colourStore.clear();
			}
		});
	}

	/** Wearable item id to quantity in a container. Placeholders don't count; noted items count as the item. */
	private Map<Integer, Integer> wearables(ItemContainer container)
	{
		Map<Integer, Integer> found = new HashMap<>();
		if (container == null)
		{
			return found;
		}

		for (Item item : container.getItems())
		{
			int id = item.getId();
			if (id <= 0 || item.getQuantity() <= 0)
			{
				continue;
			}

			// A placeholder means the item isn't actually in the bank.
			if (itemManager.getItemComposition(id).getPlaceholderTemplateId() != -1)
			{
				continue;
			}

			int realId = itemManager.canonicalize(id);
			if (isWearable(realId))
			{
				found.merge(realId, item.getQuantity(), Integer::sum);
			}
		}
		return found;
	}

	/** Whether the item has equipment stats and a Wear, Wield or Equip option. */
	private boolean isWearable(int itemId)
	{
		ItemStats stats = itemManager.getItemStats(itemId);
		if (stats == null || !stats.isEquipable() || stats.getEquipment() == null)
		{
			return false;
		}
		String[] actions = itemManager.getItemComposition(itemId).getInventoryActions();
		if (actions != null)
		{
			for (String action : actions)
			{
				if (action != null && WEAR_ACTIONS.contains(action))
				{
					return true;
				}
			}
		}
		return false;
	}

	/** Whether the bank is open and showing the wardrobe. */
	private boolean wardrobeTabOpen()
	{
		return showWardrobe && isBankOpen() && WARDROBE_TAG.equals(bankTagsService.getActiveTag());
	}

	/** Bank Tags asks this for each bank item while the wardrobe is open. */
	private boolean wardrobeContains(int itemId)
	{
		return shownIds.contains(itemManager.canonicalize(itemId));
	}

	private void showItemInfo(int itemId)
	{
		int id = itemManager.canonicalize(itemId);
		ItemComposition comp = itemManager.getItemComposition(id);
		ItemStats stats = itemManager.getItemStats(id);
		String slotName = "Wearable";
		if (stats != null && stats.getEquipment() != null)
		{
			EquipmentInventorySlot slot = SlotNames.slot(stats.getEquipment().getSlot());
			if (slot != null)
			{
				slotName = SlotNames.of(slot) + (stats.getEquipment().isTwoHanded() ? ", two-handed" : "");
			}
		}

		ItemColours itemColours = colourStore.get(id);
		if (itemColours == null && client.getGameState() == GameState.LOGGED_IN)
		{
			itemColours = analyseColours(id);
		}

		WardrobeItemInfo info = new WardrobeItemInfo(
			id,
			comp.getName(),
			slotName,
			itemColours,
			itemManager.getItemPrice(id),
			comp.getHaPrice(),
			ownedQuantities.getOrDefault(id, 0),
			comp.isMembers(),
			comp.isTradeable());

		WardrobePanel p = panel;
		NavigationButton button = navButton;
		SwingUtilities.invokeLater(() ->
		{
			if (p != null)
			{
				p.showItem(info);
				clientToolbar.openPanel(button);
			}
		});
	}

	private boolean isBankOpen()
	{
		Widget bank = client.getWidget(InterfaceID.Bankmain.UNIVERSE);
		return bank != null && !bank.isHidden();
	}

	private void updateStatus(String text)
	{
		WardrobePanel p = panel;
		SwingUtilities.invokeLater(() ->
		{
			if (p != null)
			{
				p.showStatus(text);
			}
		});
	}

	/** The grid's sections: the same groups as the bank, with their items. */
	private static List<ItemGrid.Section> gridSections(List<WardrobeItem> items, WardrobeView.BankLayout layout)
	{
		if (layout.getSections().isEmpty())
		{
			return Collections.singletonList(new ItemGrid.Section(null, items));
		}
		Map<Integer, WardrobeItem> byId = new HashMap<>();
		items.forEach(i -> byId.put(i.getId(), i));
		List<ItemGrid.Section> sections = new ArrayList<>();
		int[] positions = layout.getPositions();
		for (WardrobeView.Section section : layout.getSections())
		{
			List<WardrobeItem> sectionItems = new ArrayList<>();
			for (int i = section.getFirstPosition(); i < section.getFirstPosition() + section.getCount(); i++)
			{
				WardrobeItem item = byId.get(positions[i]);
				if (item != null)
				{
					sectionItems.add(item);
				}
			}
			sections.add(new ItemGrid.Section(section.getLabel(), sectionItems));
		}
		return sections;
	}

	private void updateGrid(List<ItemGrid.Section> sections, Set<Integer> owned, String emptyText)
	{
		WardrobePanel p = panel;
		Set<Integer> ownedCopy = new HashSet<>(owned);
		SwingUtilities.invokeLater(() ->
		{
			if (p != null)
			{
				p.showItems(sections, ownedCopy, emptyText);
			}
		});
	}

	private void updateCounts(WardrobeView.Result result)
	{
		WardrobePanel p = panel;
		SwingUtilities.invokeLater(() ->
		{
			if (p != null)
			{
				p.showCounts(result.getSlotCounts(), result.getColourCounts());
			}
		});
	}
}
