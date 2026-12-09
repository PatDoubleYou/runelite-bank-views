package com.bankviews.wardrobe;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import javax.swing.JToggleButton;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * A square like an equipment slot: the slot's icon (or a word) in the same spot on every square,
 * and a count centred along the bottom.
 */
class SlotButton extends JToggleButton
{
	static final int SIZE = 48;

	private static final Color TILE = new Color(0x3E362B);
	private static final Color TILE_HOVER = new Color(0x4C4235);
	private static final Color TILE_SELECTED = new Color(0x5C4A2E);
	private static final Color EDGE = new Color(0x6B5D48);
	/** Brightens the game's faint slot icons so they stand out on the panel. */
	private static final RescaleOp BRIGHTEN = new RescaleOp(new float[]{1.8f, 1.8f, 1.8f, 1f}, new float[4], null);

	private final String word;
	private BufferedImage icon;
	private String count = "";

	/** @param word shown instead of an icon, or null for an icon square */
	SlotButton(String word, String tooltip)
	{
		this.word = word;
		setToolTipText(tooltip);
		setFocusable(false);
		setRolloverEnabled(true);
		setPreferredSize(new Dimension(SIZE, SIZE));
		setMinimumSize(new Dimension(SIZE, SIZE));
		setMaximumSize(new Dimension(SIZE, SIZE));
	}

	void setIcon(BufferedImage image)
	{
		BufferedImage argb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics paint = argb.getGraphics();
		paint.drawImage(image, 0, 0, null);
		paint.dispose();
		icon = BRIGHTEN.filter(argb, null);
		repaint();
	}

	void setCount(int count)
	{
		this.count = count > 9999 ? "9999+" : String.valueOf(count);
		repaint();
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int w = getWidth();
		int h = getHeight();

		g.setColor(isSelected() ? TILE_SELECTED : getModel().isRollover() ? TILE_HOVER : TILE);
		g.fillRoundRect(1, 1, w - 2, h - 2, 6, 6);
		g.setStroke(new BasicStroke(isSelected() ? 2f : 1f));
		g.setColor(isSelected() ? ColorScheme.BRAND_ORANGE : EDGE);
		g.drawRoundRect(1, 1, w - 3, h - 3, 6, 6);

		// The picture area is the top 34 pixels; the count sits below it.
		int pictureHeight = h - 14;
		if (icon != null)
		{
			g.drawImage(icon, (w - icon.getWidth()) / 2, 2 + (pictureHeight - icon.getHeight()) / 2, null);
		}
		else if (word != null)
		{
			g.setFont(FontManager.getRunescapeBoldFont());
			FontMetrics fm = g.getFontMetrics();
			g.setColor(Color.WHITE);
			g.drawString(word, (w - fm.stringWidth(word)) / 2, 2 + (pictureHeight + fm.getAscent()) / 2 - 2);
		}

		g.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics fm = g.getFontMetrics();
		int x = (w - fm.stringWidth(count)) / 2;
		int y = h - 5;
		g.setColor(Color.BLACK);
		g.drawString(count, x + 1, y + 1);
		g.setColor(isSelected() ? ColorScheme.BRAND_ORANGE : new Color(0xE0E0E0));
		g.drawString(count, x, y);
		g.dispose();
	}
}
