package com.bankviews.wardrobe;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** Colours to put behind the panel's item grid. Item icons are drawn for the bank's brown. */
@Getter
@RequiredArgsConstructor
public enum GridBackground
{
	GREY("Grey", new Color(0x7A7A7A)),
	LIGHT("Light grey", new Color(0xB4B4B4)),
	BANK("Bank brown", new Color(0x4A4034)),
	DARK("Dark", new Color(0x1E1E1E));

	private final String label;
	private final Color colour;

	@Override
	public String toString()
	{
		return label;
	}

	/** @return the background with this name, or GREY */
	public static GridBackground named(String name)
	{
		for (GridBackground background : values())
		{
			if (background.name().equals(name))
			{
				return background;
			}
		}
		return GREY;
	}
}
