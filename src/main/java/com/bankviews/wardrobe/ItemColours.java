package com.bankviews.wardrobe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import lombok.Value;

/**
 * An item's top colours, biggest first, such as 62% red, 25% yellow, 13% grey.
 */
@Value
public class ItemColours
{
	/** Used for items whose icon had no visible pixels. */
	public static final ItemColours NONE = new ItemColours(Collections.emptyList(), Float.MAX_VALUE);

	@Value
	public static class Share
	{
		NamedColour colour;
		/** Whole percent of the icon's visible pixels. */
		int percent;
	}

	List<Share> shares;
	/**
	 * Where the item goes in rainbow order: the main colour's position, plus the average hue (for
	 * colours) or darkness (for neutrals) of its pixels, so reds run from orange-red to pink-red.
	 */
	float rainbowKey;

	public NamedColour main()
	{
		return shares.isEmpty() ? null : shares.get(0).getColour();
	}

	public boolean has(NamedColour colour)
	{
		return shares.stream().anyMatch(s -> s.getColour() == colour);
	}

	/** "Mostly red (62%), also yellow (25%) and grey (13%)". */
	public String describe()
	{
		if (shares.isEmpty())
		{
			return "No colour";
		}

		StringBuilder text = new StringBuilder("Mostly ").append(phrase(shares.get(0)));
		for (int i = 1; i < shares.size(); i++)
		{
			text.append(i == 1 ? ", also " : " and ").append(phrase(shares.get(i)));
		}
		return text.toString();
	}

	private static String phrase(Share share)
	{
		return share.getColour().getDisplayName().toLowerCase(Locale.ROOT) + " (" + share.getPercent() + "%)";
	}

	/** Saved form: {@code rainbowKey;COLOUR:percent,COLOUR:percent}. */
	public String encode()
	{
		StringBuilder text = new StringBuilder().append(rainbowKey).append(';');
		for (int i = 0; i < shares.size(); i++)
		{
			if (i > 0)
			{
				text.append(',');
			}
			text.append(shares.get(i).getColour().name()).append(':').append(shares.get(i).getPercent());
		}
		return text.toString();
	}

	/** Reads {@link #encode()}'s format, or returns null if the text is damaged. */
	public static ItemColours decode(String text)
	{
		try
		{
			int split = text.indexOf(';');
			float key = Float.parseFloat(text.substring(0, split));
			List<Share> shares = new ArrayList<>();
			String rest = text.substring(split + 1);
			if (!rest.isEmpty())
			{
				for (String part : rest.split(","))
				{
					String[] pair = part.split(":");
					shares.add(new Share(NamedColour.valueOf(pair[0]), Integer.parseInt(pair[1])));
				}
			}
			return shares.isEmpty() ? NONE : new ItemColours(Collections.unmodifiableList(shares), key);
		}
		catch (RuntimeException e)
		{
			return null;
		}
	}
}
