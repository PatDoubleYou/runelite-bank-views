package com.bankviews.wardrobe;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** The wardrobe's dropdown choices. */
public final class WardrobeOptions
{
	private WardrobeOptions()
	{
	}

	@Getter
	@RequiredArgsConstructor
	public enum Sort
	{
		NAME("Name"),
		RAINBOW("Rainbow (by colour)"),
		GE_PRICE("GE price, highest first"),
		HIGH_ALCH("High alch, highest first");

		private final String label;

		@Override
		public String toString()
		{
			return label;
		}
	}

	@Getter
	@RequiredArgsConstructor
	public enum Group
	{
		SLOT("Slot"),
		COLOUR("Main colour"),
		NONE("Nothing");

		private final String label;

		@Override
		public String toString()
		{
			return label;
		}
	}

	@Getter
	@RequiredArgsConstructor
	public enum ColourMatch
	{
		MAIN("Main colour is"),
		ANY("Has any of");

		private final String label;

		@Override
		public String toString()
		{
			return label;
		}
	}
}
