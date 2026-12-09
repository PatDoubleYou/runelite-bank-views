package com.bankviews.wardrobe;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import javax.swing.JComponent;
import net.runelite.client.ui.ColorScheme;

/** A bar split into an item's colours, each as wide as its share. */
class ColourBar extends JComponent
{
	private ItemColours colours;

	ColourBar()
	{
		setPreferredSize(new Dimension(100, 12));
		setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
	}

	void setColours(ItemColours colours)
	{
		this.colours = colours;
		repaint();
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int w = getWidth();
		int h = getHeight();
		g.setClip(new RoundRectangle2D.Float(0, 0, w, h, 6, 6));
		g.setColor(ColorScheme.DARK_GRAY_COLOR);
		g.fillRect(0, 0, w, h);

		if (colours != null && !colours.getShares().isEmpty())
		{
			int total = colours.getShares().stream().mapToInt(ItemColours.Share::getPercent).sum();
			int x = 0;
			for (int i = 0; i < colours.getShares().size(); i++)
			{
				ItemColours.Share share = colours.getShares().get(i);
				boolean last = i == colours.getShares().size() - 1;
				int width = last ? w - x : Math.round((float) w * share.getPercent() / total);
				g.setColor(share.getColour().getSwatch());
				g.fillRect(x, 0, width, h);
				x += width;
			}
		}
		g.dispose();
	}
}
