package com.bankviews.wardrobe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Draws the sidebar icon (a small shirt) in code, so the plugin ships no image files. */
public final class WardrobeIcon
{
	private WardrobeIcon()
	{
	}

	public static BufferedImage create()
	{
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

		int[] xs = {5, 1, 3, 4, 4, 12, 12, 13, 15, 11, 10, 6};
		int[] ys = {1, 4, 7, 6, 15, 15, 6, 7, 4, 1, 3, 3};
		g.setColor(new Color(0xC8A060));
		g.fillPolygon(xs, ys, xs.length);
		g.setColor(new Color(0x5A3E1B));
		g.drawPolygon(xs, ys, xs.length);

		g.dispose();
		return image;
	}
}
