package com.bankviews.wardrobe;

import com.bankviews.wardrobe.WardrobeOptions.ColourMatch;
import com.bankviews.wardrobe.WardrobeOptions.Group;
import com.bankviews.wardrobe.WardrobeOptions.Sort;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JSlider;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.runelite.api.EquipmentInventorySlot;
import net.runelite.api.gameval.SpriteID;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.SpriteManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.IconTextField;

/**
 * The wardrobe's controls. The items themselves are shown in the bank; this panel chooses what
 * the bank shows, counts things, and shows a card for the item you pick.
 */
public class WardrobePanel extends PluginPanel
{
	/** What the panel asks the plugin to do. Called on the Swing thread. */
	public interface Listener
	{
		void wardrobeChanged(WardrobeFilter filter, boolean showInBank);

		void openWiki(int itemId);

		/** An item was clicked in the panel's item grid. */
		void showInfo(int itemId);

		/** The grid's icon size or background changed. */
		void gridLookChanged(int scalePercent, GridBackground background);

		/** Sections were folded or unfolded; these are the folded ones. */
		void foldedChanged(Set<String> folded);

		/** The panel was opened. The wardrobe does no work until it's first used. */
		void panelOpened();
	}

	/** Slot squares in the same places as the game's equipment screen; null cells are empty. */
	private static final EquipmentInventorySlot[][] EQUIPMENT_GRID = {
		{null, EquipmentInventorySlot.HEAD, null},
		{EquipmentInventorySlot.CAPE, EquipmentInventorySlot.AMULET, EquipmentInventorySlot.AMMO},
		{EquipmentInventorySlot.WEAPON, EquipmentInventorySlot.BODY, EquipmentInventorySlot.SHIELD},
		{null, EquipmentInventorySlot.LEGS, null},
		{EquipmentInventorySlot.GLOVES, EquipmentInventorySlot.BOOTS, EquipmentInventorySlot.RING},
	};

	private final Listener listener;

	private final JCheckBox showInBank = new JCheckBox("Show wardrobe in the bank");
	private final JRadioButton onlyMine = new JRadioButton("Only items I have", true);
	private final JRadioButton everything = new JRadioButton("Every wearable item in the game");
	private final Map<EquipmentInventorySlot, SlotButton> slotButtons = new EnumMap<>(EquipmentInventorySlot.class);
	private final SlotButton allSlots = new SlotButton("All", "Show every slot");
	private final Map<NamedColour, SwatchButton> swatches = new EnumMap<>(NamedColour.class);
	private final JComboBox<ColourMatch> colourMatch = new JComboBox<>(ColourMatch.values());
	private final IconTextField nameField = new IconTextField();
	private final JSlider sizeSlider = new JSlider(100, 200, 125);
	private final JComboBox<GridBackground> backgroundBox = new JComboBox<>(GridBackground.values());
	private final JComboBox<Sort> sort = new JComboBox<>(Sort.values());
	private final JComboBox<Group> group = new JComboBox<>(Group.values());
	private final JLabel status = new JLabel();
	private final ItemCard card;
	private final ItemGrid grid;
	/** True while restoring saved settings, so that doesn't count as a change. */
	private boolean restoring;
	private final Timer typingPause = new Timer(300, e -> changed());
	private final Map<String, Fold> folds = new LinkedHashMap<>();

	public WardrobePanel(Listener listener, ItemManager itemManager, SpriteManager spriteManager)
	{
		this.listener = listener;
		this.card = new ItemCard(itemManager, listener::openWiki);
		this.grid = new ItemGrid(itemManager, listener::showInfo);
		typingPause.setRepeats(false);

		setLayout(new BorderLayout());
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

		JLabel title = new JLabel("Wardrobe");
		title.setFont(FontManager.getRunescapeBoldFont());
		content.add(left(title));
		content.add(Box.createVerticalStrut(6));

		showInBank.addActionListener(e -> changed());
		content.add(left(showInBank));
		content.add(Box.createVerticalStrut(4));

		ButtonGroup ownership = new ButtonGroup();
		ownership.add(onlyMine);
		ownership.add(everything);
		onlyMine.addActionListener(e -> changed());
		everything.addActionListener(e -> changed());
		content.add(left(onlyMine));
		content.add(left(everything));

		// Click a heading to fold its section away, so the items and card sit higher up.
		JPanel slots = section(content, "Slots");
		slots.add(centred(buildSlotGrid(spriteManager)));

		JPanel colours = section(content, "Colours");
		colours.add(left(buildColourMatchRow()));
		colours.add(Box.createVerticalStrut(6));
		colours.add(centred(buildSwatchGrid()));

		JPanel search = section(content, "Search");
		nameField.setIcon(IconTextField.Icon.SEARCH);
		nameField.setPreferredSize(new Dimension(10, 30));
		nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
		nameField.setToolTipText("Only items whose name contains this");
		nameField.getDocument().addDocumentListener(new DocumentListener()
		{
			@Override
			public void insertUpdate(DocumentEvent e)
			{
				typed();
			}

			@Override
			public void removeUpdate(DocumentEvent e)
			{
				typed();
			}

			@Override
			public void changedUpdate(DocumentEvent e)
			{
				typed();
			}
		});
		search.add(left(nameField));

		JPanel itemsSection = section(content, "Items");
		sizeSlider.setMajorTickSpacing(25);
		sizeSlider.setSnapToTicks(true);
		sizeSlider.setToolTipText("Icon size");
		sizeSlider.addChangeListener(e -> lookChanged());
		itemsSection.add(left(labelled("Size", sizeSlider)));
		itemsSection.add(Box.createVerticalStrut(4));
		backgroundBox.addActionListener(e -> lookChanged());
		itemsSection.add(left(labelled("Behind", backgroundBox)));
		itemsSection.add(Box.createVerticalStrut(6));
		JScrollPane gridScroll = new JScrollPane(grid, ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
			ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		gridScroll.setBorder(BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR));
		gridScroll.setPreferredSize(new Dimension(10, 260));
		gridScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));
		itemsSection.add(left(gridScroll));

		JPanel cardSection = section(content, "Item");
		cardSection.add(left(card));

		JPanel order = section(content, "Order");
		order.add(left(labelled("Sort by", sort)));
		order.add(Box.createVerticalStrut(4));
		order.add(left(labelled("Group by", group)));
		sort.addActionListener(e -> changed());
		group.addActionListener(e -> changed());

		JPanel stats = section(content, "Stats");
		status.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		stats.add(left(status));

		add(content, BorderLayout.NORTH);
		showStatus("Loading the wardrobe...");
	}

	private JPanel buildSlotGrid(SpriteManager spriteManager)
	{
		JPanel grid = new JPanel(new GridLayout(EQUIPMENT_GRID.length, 3, 6, 6));
		for (EquipmentInventorySlot[] row : EQUIPMENT_GRID)
		{
			for (EquipmentInventorySlot slot : row)
			{
				if (slot == null)
				{
					// The top-left corner holds "All"; other gaps stay empty, as on the equipment screen.
					boolean corner = row == EQUIPMENT_GRID[0] && grid.getComponentCount() == 0;
					grid.add(corner ? allSlots : new JLabel());
					continue;
				}

				SlotButton button = new SlotButton(null, SlotNames.of(slot));
				button.addActionListener(e -> changed());
				spriteManager.getSpriteAsync(slotSprite(slot), 0,
					image -> SwingUtilities.invokeLater(() -> button.setIcon(image)));
				slotButtons.put(slot, button);
				grid.add(button);
			}
		}

		allSlots.setSelected(true);
		allSlots.addActionListener(e ->
		{
			slotButtons.values().forEach(b -> b.setSelected(false));
			changed();
		});
		return grid;
	}

	private JPanel buildColourMatchRow()
	{
		JPanel row = new JPanel(new BorderLayout(4, 0));
		colourMatch.setToolTipText("Main colour is: what the item is mostly. Has any of: one of its top 3 colours.");
		colourMatch.addActionListener(e -> changed());
		row.add(colourMatch, BorderLayout.CENTER);
		JButton clear = new JButton("Clear");
		clear.setFocusable(false);
		clear.addActionListener(e ->
		{
			swatches.values().forEach(s -> s.setSelected(false));
			changed();
		});
		row.add(clear, BorderLayout.EAST);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		return row;
	}

	private JPanel buildSwatchGrid()
	{
		JPanel grid = new JPanel(new GridLayout(2, 6, 3, 3));
		for (NamedColour colour : NamedColour.values())
		{
			SwatchButton swatch = new SwatchButton(colour);
			swatch.addActionListener(e -> changed());
			swatches.put(colour, swatch);
			grid.add(swatch);
		}
		return grid;
	}

	/** Waits for a pause in typing, so the wardrobe updates (and saves) once per word, not per letter. */
	private void typed()
	{
		if (!restoring)
		{
			typingPause.restart();
		}
	}

	@Override
	public void onActivate()
	{
		listener.panelOpened();
	}

	private void changed()
	{
		if (restoring)
		{
			return;
		}
		Set<EquipmentInventorySlot> slots = EnumSet.noneOf(EquipmentInventorySlot.class);
		slotButtons.forEach((slot, button) ->
		{
			if (button.isSelected())
			{
				slots.add(slot);
			}
		});
		allSlots.setSelected(slots.isEmpty());

		Set<NamedColour> colours = EnumSet.noneOf(NamedColour.class);
		swatches.forEach((colour, swatch) ->
		{
			if (swatch.isSelected())
			{
				colours.add(colour);
			}
		});

		listener.wardrobeChanged(new WardrobeFilter(slots, onlyMine.isSelected(), nameField.getText(), colours,
			(ColourMatch) colourMatch.getSelectedItem(), (Sort) sort.getSelectedItem(), (Group) group.getSelectedItem()),
			showInBank.isSelected());
	}

	/** Sets every control to saved settings, without reporting it as a change. */
	public void restore(WardrobeFilter filter, boolean inBank)
	{
		restoring = true;
		try
		{
			showInBank.setSelected(inBank);
			onlyMine.setSelected(filter.isOwnedOnly());
			everything.setSelected(!filter.isOwnedOnly());
			slotButtons.forEach((slot, button) -> button.setSelected(filter.getSlots().contains(slot)));
			allSlots.setSelected(filter.getSlots().isEmpty());
			swatches.forEach((colour, swatch) -> swatch.setSelected(filter.getColours().contains(colour)));
			colourMatch.setSelectedItem(filter.getColourMatch());
			nameField.setText(filter.getNameText());
			sort.setSelectedItem(filter.getSort());
			group.setSelectedItem(filter.getGroup());
		}
		finally
		{
			restoring = false;
		}
	}

	private void lookChanged()
	{
		int size = sizeSlider.getValue();
		GridBackground background = (GridBackground) backgroundBox.getSelectedItem();
		grid.setLook(size, background);
		if (!restoring && !sizeSlider.getValueIsAdjusting())
		{
			listener.gridLookChanged(size, background);
		}
	}

	/** Sets the grid's saved icon size and background. */
	public void restoreLook(int scalePercent, GridBackground background)
	{
		restoring = true;
		try
		{
			sizeSlider.setValue(scalePercent);
			backgroundBox.setSelectedItem(background);
		}
		finally
		{
			restoring = false;
		}
		grid.setLook(scalePercent, background);
	}

	/** Fills the item grid. */
	public void showItems(List<ItemGrid.Section> sections, Set<Integer> owned, String emptyText)
	{
		grid.setItems(sections, owned, emptyText);
	}

	/** Shows the stats text. */
	public void showStatus(String text)
	{
		status.setText("<html><body style='width: 190px'>" + text + "</body></html>");
	}

	/** Puts counts on the slot squares and colour swatches. */
	public void showCounts(Map<Integer, Integer> slotCounts, Map<NamedColour, Integer> colourCounts)
	{
		int total = 0;
		for (Map.Entry<EquipmentInventorySlot, SlotButton> entry : slotButtons.entrySet())
		{
			int count = slotCounts.getOrDefault(entry.getKey().getSlotIdx(), 0);
			entry.getValue().setCount(count);
			total += count;
		}
		allSlots.setCount(total);
		swatches.forEach((colour, swatch) -> swatch.setCount(colourCounts.getOrDefault(colour, 0)));
	}

	/** Fills the item card. */
	public void showItem(WardrobeItemInfo info)
	{
		card.show(info);
	}

	private static int slotSprite(EquipmentInventorySlot slot)
	{
		switch (slot)
		{
			case HEAD:
				return SpriteID.Wornicons.HEAD;
			case CAPE:
				return SpriteID.Wornicons.CAPE;
			case AMULET:
				return SpriteID.Wornicons.NECK;
			case WEAPON:
				return SpriteID.Wornicons.WEAPON;
			case BODY:
				return SpriteID.Wornicons.TORSO;
			case SHIELD:
				return SpriteID.Wornicons.SHIELD;
			case LEGS:
				return SpriteID.Wornicons.LEGS;
			case GLOVES:
				return SpriteID.Wornicons.HANDS;
			case BOOTS:
				return SpriteID.Wornicons.FEET;
			case RING:
				return SpriteID.Wornicons.RING;
			default:
				return SpriteID.Wornicons.AMMUNITION;
		}
	}

	/**
	 * A divider line and a heading that folds the section away when clicked.
	 *
	 * @return the panel to put the section's contents in
	 */
	private JPanel section(JPanel content, String heading)
	{
		content.add(Box.createVerticalStrut(10));
		JSeparator line = new JSeparator();
		line.setForeground(ColorScheme.MEDIUM_GRAY_COLOR);
		line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
		content.add(left(line));
		content.add(Box.createVerticalStrut(6));

		JPanel header = new JPanel(new BorderLayout(6, 0));
		JLabel label = new JLabel(heading);
		label.setFont(FontManager.getRunescapeBoldFont());
		label.setForeground(ColorScheme.BRAND_ORANGE);
		JLabel arrow = new JLabel(OPEN_ARROW);
		arrow.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		header.add(label, BorderLayout.WEST);
		header.add(arrow, BorderLayout.EAST);
		header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
		header.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		header.setToolTipText("Click to fold or unfold");
		content.add(left(header));

		JPanel body = new JPanel();
		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
		content.add(left(body));

		Fold fold = new Fold(body, arrow);
		folds.put(heading, fold);
		header.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent e)
			{
				fold.set(body.isVisible());
				Set<String> folded = new HashSet<>();
				folds.forEach((name, f) ->
				{
					if (!f.body.isVisible())
					{
						folded.add(name);
					}
				});
				listener.foldedChanged(folded);
			}
		});
		return body;
	}

	/** Folds away the named sections, such as at startup. */
	public void restoreFolded(Set<String> folded)
	{
		folds.forEach((name, fold) -> fold.set(folded.contains(name)));
	}

	private static final String OPEN_ARROW = "▾";
	private static final String FOLDED_ARROW = "▸";

	/** A section's contents and the arrow showing whether it's folded. */
	private static class Fold
	{
		private final JPanel body;
		private final JLabel arrow;

		Fold(JPanel body, JLabel arrow)
		{
			this.body = body;
			this.arrow = arrow;
		}

		void set(boolean folded)
		{
			body.setVisible(!folded);
			arrow.setText(folded ? FOLDED_ARROW : OPEN_ARROW);
			body.revalidate();
		}
	}

	private static JPanel labelled(String text, JComponent field)
	{
		JPanel row = new JPanel(new BorderLayout(6, 0));
		JLabel label = new JLabel(text);
		label.setPreferredSize(new Dimension(60, 20));
		row.add(label, BorderLayout.WEST);
		row.add(field, BorderLayout.CENTER);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
		return row;
	}

	/** Centres a fixed-size block across the panel's width. */
	private static JPanel centred(JComponent component)
	{
		JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
		row.add(component);
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		row.setMaximumSize(new Dimension(Integer.MAX_VALUE, component.getPreferredSize().height));
		return row;
	}

	private static <T extends JComponent> T left(T component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		return component;
	}
}
