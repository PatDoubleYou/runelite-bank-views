package com.bankviews.wardrobe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.function.IntConsumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.AsyncBufferedImage;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.QuantityFormatter;

/** The item you picked, shown like a trading card. */
class ItemCard extends JPanel
{
	private static final int ART_HEIGHT = 84;

	private final ItemManager itemManager;
	private final JPanel art = new JPanel(new BorderLayout());
	private final JLabel picture = new JLabel();
	private final JLabel name = new JLabel();
	private final JLabel subtitle = new JLabel();
	private final ColourBar colourBar = new ColourBar();
	private final JPanel colourLegend = new JPanel();
	private final JPanel stats = new JPanel(new GridLayout(0, 2, 6, 3));
	private final JButton wikiButton = new JButton("Open wiki page");
	private int itemId = -1;

	ItemCard(ItemManager itemManager, IntConsumer openWiki)
	{
		this.itemManager = itemManager;
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		art.setPreferredSize(new Dimension(10, ART_HEIGHT));
		art.setMaximumSize(new Dimension(Integer.MAX_VALUE, ART_HEIGHT));
		picture.setHorizontalAlignment(SwingConstants.CENTER);
		art.add(picture, BorderLayout.CENTER);
		add(stretch(art));
		add(Box.createVerticalStrut(6));

		name.setFont(FontManager.getRunescapeBoldFont());
		name.setForeground(Color.WHITE);
		name.setHorizontalAlignment(SwingConstants.CENTER);
		add(row(name));
		subtitle.setFont(FontManager.getRunescapeSmallFont());
		subtitle.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		subtitle.setHorizontalAlignment(SwingConstants.CENTER);
		add(row(subtitle));
		add(Box.createVerticalStrut(8));

		add(stretch(colourBar));
		add(Box.createVerticalStrut(4));
		colourLegend.setLayout(new BoxLayout(colourLegend, BoxLayout.Y_AXIS));
		colourLegend.setOpaque(false);
		colourLegend.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(colourLegend);
		add(Box.createVerticalStrut(8));

		stats.setOpaque(false);
		stats.setAlignmentX(Component.LEFT_ALIGNMENT);
		add(stats);
		add(Box.createVerticalStrut(8));

		wikiButton.setFocusable(false);
		wikiButton.addActionListener(e ->
		{
			if (itemId > 0)
			{
				openWiki.accept(itemId);
			}
		});
		add(stretch(wikiButton));

		showEmpty();
	}

	private void showEmpty()
	{
		itemId = -1;
		art.setBackground(ColorScheme.DARK_GRAY_COLOR);
		picture.setIcon(null);
		picture.setText("?");
		picture.setFont(FontManager.getRunescapeBoldFont());
		picture.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		name.setText("No item picked");
		subtitle.setText("<html><center>Click a faded item in the wardrobe,<br>or right-click one you own<br>and pick Wardrobe info</center></html>");
		colourBar.setColours(null);
		colourLegend.removeAll();
		stats.removeAll();
		wikiButton.setEnabled(false);
	}

	void show(WardrobeItemInfo info)
	{
		itemId = info.getId();
		ItemColours colours = info.getColours();
		NamedColour main = colours == null ? null : colours.main();

		// Tint the art box with the item's main colour, darkened so the icon still stands out.
		Color tint = main == null ? ColorScheme.DARK_GRAY_COLOR
			: ColorUtil.colorLerp(ColorScheme.DARKER_GRAY_COLOR, main.getSwatch(), 0.35);
		art.setBackground(tint);
		art.setBorder(BorderFactory.createLineBorder(main == null ? ColorScheme.MEDIUM_GRAY_COLOR : main.getSwatch(), 1));
		picture.setText(null);
		picture.setIcon(null);
		AsyncBufferedImage image = itemManager.getImage(info.getId());
		int shownId = info.getId();
		// The icon may finish loading on the client thread, after another item was picked.
		image.onLoaded(() -> SwingUtilities.invokeLater(() ->
		{
			if (itemId == shownId)
			{
				picture.setIcon(new ImageIcon(doubleSize(image)));
			}
		}));
		picture.setIcon(new ImageIcon(doubleSize(image)));

		name.setText("<html><center>" + escape(info.getName()) + "</center></html>");
		subtitle.setText(info.getSlotName());

		colourBar.setColours(colours);
		colourLegend.removeAll();
		if (colours == null)
		{
			colourLegend.add(legendLine(null, "Colours: still working them out"));
		}
		else if (colours.getShares().isEmpty())
		{
			colourLegend.add(legendLine(null, "No colour"));
		}
		else
		{
			for (ItemColours.Share share : colours.getShares())
			{
				colourLegend.add(legendLine(share.getColour(), share.getColour().getDisplayName() + "  " + share.getPercent() + "%"));
			}
		}

		stats.removeAll();
		addStat("GE price", info.getGePrice() > 0 ? QuantityFormatter.formatNumber(info.getGePrice()) + " gp" : "Not on the GE");
		addStat("High alch", QuantityFormatter.formatNumber(info.getHighAlch()) + " gp");
		addStat("You have", info.getBankQuantity() > 0 ? QuantityFormatter.formatNumber(info.getBankQuantity()) : "None");
		addStat("Members", info.isMembers() ? "Yes" : "No");
		addStat("Tradeable", info.isTradeable() ? "Yes" : "No");
		addStat("Item ID", String.valueOf(info.getId()));

		wikiButton.setEnabled(true);
		revalidate();
		repaint();
	}

	private void addStat(String label, String value)
	{
		JLabel l = new JLabel(label);
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		JLabel v = new JLabel(value);
		v.setFont(FontManager.getRunescapeSmallFont());
		v.setForeground(Color.WHITE);
		v.setHorizontalAlignment(SwingConstants.RIGHT);
		stats.add(l);
		stats.add(v);
	}

	private static JComponent legendLine(NamedColour colour, String text)
	{
		JLabel label = new JLabel(text);
		label.setFont(FontManager.getRunescapeSmallFont());
		label.setForeground(Color.WHITE);
		if (colour != null)
		{
			label.setIcon(new ImageIcon(square(colour.getSwatch())));
			label.setIconTextGap(6);
		}
		return label;
	}

	private static BufferedImage square(Color colour)
	{
		BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_ARGB);
		java.awt.Graphics g = image.getGraphics();
		g.setColor(colour);
		g.fillRect(0, 0, 10, 10);
		g.setColor(Color.BLACK);
		g.drawRect(0, 0, 9, 9);
		g.dispose();
		return image;
	}

	/** Twice as big, keeping the pixel-art look. */
	private static Image doubleSize(BufferedImage image)
	{
		return image.getScaledInstance(image.getWidth() * 2, image.getHeight() * 2, Image.SCALE_REPLICATE);
	}

	/** A full-width row that grows with its contents, so centred text stays centred. */
	private static JPanel row(JComponent component)
	{
		JPanel row = new JPanel(new BorderLayout());
		row.setOpaque(false);
		row.add(component, BorderLayout.CENTER);
		row.setAlignmentX(Component.LEFT_ALIGNMENT);
		return row;
	}

	private static <T extends JComponent> T stretch(T component)
	{
		component.setAlignmentX(Component.LEFT_ALIGNMENT);
		component.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(component.getMaximumSize().height,
			component.getPreferredSize().height)));
		return component;
	}

	private static String escape(String text)
	{
		return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
