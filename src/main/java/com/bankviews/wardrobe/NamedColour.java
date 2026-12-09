package com.bankviews.wardrobe;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The colour names the wardrobe sorts and filters by, in rainbow order with the neutrals last.
 * Each has a swatch colour for the panel.
 */
@Getter
@RequiredArgsConstructor
public enum NamedColour
{
	RED("Red", new Color(0xC62828)),
	ORANGE("Orange", new Color(0xEF6C00)),
	BROWN("Brown", new Color(0x6D4C2F)),
	YELLOW("Yellow", new Color(0xE6C229)),
	GREEN("Green", new Color(0x2E7D32)),
	TEAL("Teal", new Color(0x00897B)),
	BLUE("Blue", new Color(0x1E5BC6)),
	PURPLE("Purple", new Color(0x6A1B9A)),
	PINK("Pink", new Color(0xD81B78)),
	WHITE("White", new Color(0xEEEEEE)),
	GREY("Grey", new Color(0x8A8A8A)),
	BLACK("Black", new Color(0x1A1A1A));

	private final String displayName;
	private final Color swatch;

	/** Whether this is white, grey or black rather than a hue. */
	public boolean isNeutral()
	{
		return this == WHITE || this == GREY || this == BLACK;
	}

	/**
	 * Names one pixel's colour.
	 *
	 * @param hue        0 to 360
	 * @param saturation 0 to 1
	 * @param brightness 0 to 1
	 */
	public static NamedColour classify(float hue, float saturation, float brightness)
	{
		if (brightness < 0.16f)
		{
			return BLACK;
		}
		if (saturation < 0.15f)
		{
			return brightness > 0.82f ? WHITE : GREY;
		}
		if (hue >= 10 && hue < 50 && brightness < 0.6f)
		{
			return BROWN;
		}
		if (hue < 15 || hue >= 345)
		{
			return RED;
		}
		if (hue < 45)
		{
			return ORANGE;
		}
		if (hue < 70)
		{
			return YELLOW;
		}
		if (hue < 165)
		{
			return GREEN;
		}
		if (hue < 195)
		{
			return TEAL;
		}
		if (hue < 255)
		{
			return BLUE;
		}
		if (hue < 290)
		{
			return PURPLE;
		}
		return PINK;
	}
}
