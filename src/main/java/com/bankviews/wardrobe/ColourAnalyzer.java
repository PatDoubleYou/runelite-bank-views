package com.bankviews.wardrobe;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Works out an item's top colours from its icon pixels. No client dependencies, so it can be unit
 * tested with made-up pixels.
 */
public final class ColourAnalyzer
{
	/** At most this many colours per item. */
	static final int TOP = 3;
	/** Colours covering less of the icon than this are ignored, so specks don't count. */
	static final int MIN_PERCENT = 8;

	private ColourAnalyzer()
	{
	}

	/**
	 * @param pixels the icon as 0xRRGGBB values, where 0 means transparent (the format of the game's
	 *               item sprites)
	 */
	public static ItemColours analyse(int[] pixels)
	{
		Map<NamedColour, int[]> counts = new EnumMap<>(NamedColour.class);
		// Per colour: sum of hue as a unit vector (so 350 and 10 average to 0, not 180), and sum of brightness.
		Map<NamedColour, double[]> sums = new EnumMap<>(NamedColour.class);
		float[] hsb = new float[3];
		int visible = 0;

		for (int pixel : pixels)
		{
			if (pixel == 0)
			{
				continue;
			}
			visible++;

			Color.RGBtoHSB((pixel >> 16) & 0xFF, (pixel >> 8) & 0xFF, pixel & 0xFF, hsb);
			NamedColour colour = NamedColour.classify(hsb[0] * 360f, hsb[1], hsb[2]);
			counts.computeIfAbsent(colour, c -> new int[1])[0]++;
			double[] sum = sums.computeIfAbsent(colour, c -> new double[3]);
			double angle = hsb[0] * 2 * Math.PI;
			sum[0] += Math.cos(angle);
			sum[1] += Math.sin(angle);
			sum[2] += hsb[2];
		}

		if (visible == 0)
		{
			return ItemColours.NONE;
		}

		List<NamedColour> ranked = new ArrayList<>(counts.keySet());
		ranked.sort((a, b) -> counts.get(b)[0] != counts.get(a)[0]
			? Integer.compare(counts.get(b)[0], counts.get(a)[0])
			: a.compareTo(b));

		List<ItemColours.Share> shares = new ArrayList<>();
		for (NamedColour colour : ranked)
		{
			int percent = Math.round(100f * counts.get(colour)[0] / visible);
			if (shares.size() == TOP || (percent < MIN_PERCENT && !shares.isEmpty()))
			{
				break;
			}
			shares.add(new ItemColours.Share(colour, percent));
		}

		NamedColour main = shares.get(0).getColour();
		double[] sum = sums.get(main);
		float within;
		if (main.isNeutral())
		{
			// Lighter first.
			within = 1f - (float) (sum[2] / counts.get(main)[0]);
		}
		else
		{
			double hue = Math.toDegrees(Math.atan2(sum[1], sum[0]));
			// Reds sit either side of 0; shift so they sort together, from orange-red to pink-red.
			hue = (hue + 360 + 20) % 360;
			within = (float) (hue / 360.0);
		}
		return new ItemColours(Collections.unmodifiableList(shares), main.ordinal() + within);
	}
}
