package com.bankviews;

import com.bankviews.wardrobe.ItemColours;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Item colours worked out so far, and their save file in the plugin's own folder, so each icon is
 * only analysed once. Loading and saving happen off the client thread.
 */
@Slf4j
class ColourStore
{
	private static final String FILE_NAME = "item-colours.txt";
	/** Bump this when the colour rules change, so old results are worked out again. */
	private static final String HEADER = "bank-views item colours v1";

	private final Map<Integer, ItemColours> colours = new ConcurrentHashMap<>();
	private volatile boolean dirty;

	ItemColours get(int itemId)
	{
		return colours.get(itemId);
	}

	boolean has(int itemId)
	{
		return colours.containsKey(itemId);
	}

	int size()
	{
		return colours.size();
	}

	void put(int itemId, ItemColours itemColours)
	{
		colours.put(itemId, itemColours);
		dirty = true;
	}

	void clear()
	{
		colours.clear();
		dirty = false;
	}

	void load(Filepath directory)
	{
		Filepath file = directory.joinSegment(FILE_NAME);
		if (!file.exists())
		{
			return;
		}

		int loaded = 0;
		try (BufferedReader reader = file.openBufferedReader())
		{
			if (!HEADER.equals(reader.readLine()))
			{
				log.debug("Item colour file is from an older version; working colours out again");
				return;
			}

			String line;
			while ((line = reader.readLine()) != null)
			{
				int split = line.indexOf('=');
				if (split <= 0)
				{
					continue;
				}
				try
				{
					int id = Integer.parseInt(line.substring(0, split));
					ItemColours itemColours = ItemColours.decode(line.substring(split + 1));
					if (itemColours != null)
					{
						colours.putIfAbsent(id, itemColours);
						loaded++;
					}
				}
				catch (NumberFormatException e)
				{
					// Skip a damaged line.
				}
			}
		}
		catch (IOException e)
		{
			log.warn("Couldn't read the item colour file", e);
		}
		log.debug("Loaded colours for {} items", loaded);
	}

	/** Writes the file if anything changed since the last save. */
	void save(Filepath directory)
	{
		if (!dirty)
		{
			return;
		}
		dirty = false;

		StringBuilder text = new StringBuilder(HEADER).append('\n');
		new TreeMap<>(colours).forEach((id, itemColours) ->
			text.append(id).append('=').append(itemColours.encode()).append('\n'));

		try
		{
			directory.createDirectories();
			directory.joinSegment(FILE_NAME).write(text.toString());
			log.debug("Saved colours for {} items", colours.size());
		}
		catch (IOException e)
		{
			dirty = true;
			log.warn("Couldn't save the item colour file", e);
		}
	}
}
