package com.bankviews.wardrobe;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JToggleButton;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;

/**
 * A colour you click to filter by, drawn like the slot squares: a tile with the colour as a chip in
 * the same spot on every square, and the count centred along the bottom in the same style.
 */
class SwatchButton extends JToggleButton
{
	static final int SIZE = 31;

	private static final Color TILE = new Color(0x3E362B);
	private static final Color TILE_HOVER = new Color(0x4C4235);
	private static final Color TILE_SELECTED = new Color(0x5C4A2E);
	private static final Color EDGE = new Color(0x6B5D48);

	private final NamedColour colour;
	private int count = -1;

	SwatchButton(NamedColour colour)
	{
		this.colour = colour;
		setFocusable(false);
		setRolloverEnabled(true);
		setPreferredSize(new Dimension(SIZE, SIZE));
		setToolTipText(colour.getDisplayName());
	}

	NamedColour getColour()
	{
		return colour;
	}

	/** @param count items with this colour, or -1 if unknown */
	void setCount(int count)
	{
		this.count = count;
		setToolTipText(count < 0 ? colour.getDisplayName() : colour.getDisplayName() + ": " + count + " items");
		repaint();
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int w = getWidth();
		int h = getHeight();
		boolean empty = count == 0 && !isSelected();

		g.setColor(isSelected() ? TILE_SELECTED : getModel().isRollover() ? TILE_HOVER : TILE);
		g.fillRoundRect(1, 1, w - 2, h - 2, 5, 5);
		g.setStroke(new BasicStroke(isSelected() ? 2f : 1f));
		g.setColor(isSelected() ? ColorScheme.BRAND_ORANGE : EDGE);
		g.drawRoundRect(1, 1, w - 3, h - 3, 5, 5);

		// The colour chip: same size and place on every square.
		int chipW = w - 12;
		int chipH = h - 17;
		int chipX = 6;
		int chipY = 4;
		Color swatch = colour.getSwatch();
		g.setColor(empty ? new Color(swatch.getRed(), swatch.getGreen(), swatch.getBlue(), 70) : swatch);
		g.fillRoundRect(chipX, chipY, chipW, chipH, 4, 4);
		g.setStroke(new BasicStroke(1f));
		g.setColor(new Color(0, 0, 0, 120));
		g.drawRoundRect(chipX, chipY, chipW - 1, chipH - 1, 4, 4);

		if (count >= 0)
		{
			g.setFont(FontManager.getRunescapeSmallFont());
			String text = count > 999 ? "999+" : String.valueOf(count);
			FontMetrics fm = g.getFontMetrics();
			int x = (w - fm.stringWidth(text)) / 2;
			int y = h - 4;
			g.setColor(Color.BLACK);
			g.drawString(text, x + 1, y + 1);
			g.setColor(isSelected() ? ColorScheme.BRAND_ORANGE : empty ? Color.GRAY : new Color(0xE0E0E0));
			g.drawString(text, x, y);
		}
		g.dispose();
	}
}
