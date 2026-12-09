package com.bankviews.wardrobe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import java.util.Arrays;
import org.junit.Test;

public class ColourAnalyzerTest
{
	private static final int RED = 0xC01010;
	private static final int YELLOW = 0xE8D020;
	private static final int GREY = 0x808080;
	private static final int DARK_GREEN = 0x1E6A1E;
	private static final int TRANSPARENT = 0;

	/** An "icon" made of runs of one colour. */
	private static int[] pixels(int... colourThenCount)
	{
		int total = 0;
		for (int i = 1; i < colourThenCount.length; i += 2)
		{
			total += colourThenCount[i];
		}
		int[] pixels = new int[total];
		int at = 0;
		for (int i = 0; i < colourThenCount.length; i += 2)
		{
			Arrays.fill(pixels, at, at + colourThenCount[i + 1], colourThenCount[i]);
			at += colourThenCount[i + 1];
		}
		return pixels;
	}

	@Test
	public void ranksTopColoursIgnoringTransparentPixels()
	{
		ItemColours colours = ColourAnalyzer.analyse(pixels(RED, 60, YELLOW, 25, GREY, 15, TRANSPARENT, 500));
		assertEquals(NamedColour.RED, colours.main());
		assertEquals(3, colours.getShares().size());
		assertEquals(60, colours.getShares().get(0).getPercent());
		assertEquals(NamedColour.YELLOW, colours.getShares().get(1).getColour());
		assertEquals(NamedColour.GREY, colours.getShares().get(2).getColour());
		assertEquals("Mostly red (60%), also yellow (25%) and grey (15%)", colours.describe());
	}

	@Test
	public void dropsSpecks()
	{
		ItemColours colours = ColourAnalyzer.analyse(pixels(DARK_GREEN, 95, RED, 5));
		assertEquals(1, colours.getShares().size());
		assertEquals(NamedColour.GREEN, colours.main());
	}

	@Test
	public void emptyIconHasNoColour()
	{
		assertSame(ItemColours.NONE, ColourAnalyzer.analyse(new int[]{0, 0, 0}));
		assertNull(ItemColours.NONE.main());
	}

	@Test
	public void namesNeutralsAndBrown()
	{
		assertEquals(NamedColour.BLACK, NamedColour.classify(0, 0, 0.05f));
		assertEquals(NamedColour.WHITE, NamedColour.classify(0, 0.05f, 0.95f));
		assertEquals(NamedColour.GREY, NamedColour.classify(200, 0.05f, 0.5f));
		assertEquals(NamedColour.BROWN, NamedColour.classify(30, 0.6f, 0.4f));
		assertEquals(NamedColour.ORANGE, NamedColour.classify(30, 0.9f, 0.9f));
		assertEquals(NamedColour.RED, NamedColour.classify(355, 0.9f, 0.8f));
	}

	@Test
	public void rainbowOrderFollowsTheMainColour()
	{
		float red = ColourAnalyzer.analyse(pixels(RED, 10)).getRainbowKey();
		float green = ColourAnalyzer.analyse(pixels(DARK_GREEN, 10)).getRainbowKey();
		float grey = ColourAnalyzer.analyse(pixels(GREY, 10)).getRainbowKey();
		assertTrue(red < green);
		assertTrue(green < grey);
	}

	@Test
	public void savesAndLoads()
	{
		ItemColours colours = ColourAnalyzer.analyse(pixels(RED, 60, YELLOW, 40));
		assertEquals(colours, ItemColours.decode(colours.encode()));
		assertEquals(ItemColours.NONE, ItemColours.decode(ItemColours.NONE.encode()));
		assertNull(ItemColours.decode("garbage"));
	}
}
