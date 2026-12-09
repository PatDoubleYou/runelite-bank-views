package com.bankviews;

import com.bankviews.wardrobe.WardrobeView;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

/**
 * Draws each wardrobe group's name in the empty row above it, like the bank's own "Tab 1" dividers.
 * It only draws; it never changes or clicks anything.
 */
class WardrobeLabelOverlay extends Overlay
{
	private static final Color TEXT = new Color(0xFF981F);
	private static final Color LINE = new Color(0x726451);

	private final Client client;
	/** Set by the plugin when the wardrobe is showing, empty otherwise. */
	private volatile List<WardrobeView.Section> sections = Collections.emptyList();
	/** Whether the wardrobe is the bank view currently open. */
	private volatile BooleanSupplier showing = () -> false;

	@Inject
	WardrobeLabelOverlay(Client client)
	{
		this.client = client;
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_WIDGETS);
	}

	void setSections(List<WardrobeView.Section> sections)
	{
		this.sections = sections;
	}

	void setShowing(BooleanSupplier showing)
	{
		this.showing = showing;
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		List<WardrobeView.Section> current = sections;
		if (current.isEmpty() || !showing.getAsBoolean())
		{
			return null;
		}

		Widget items = client.getWidget(InterfaceID.Bankmain.ITEMS);
		if (items == null || items.isHidden())
		{
			return null;
		}

		// The items area runs underneath the Bank Tags tab column, so start at the first column of
		// items instead of the area's left edge.
		Rectangle area = items.getBounds();
		int left = area.x;
		for (WardrobeView.Section section : current)
		{
			Widget first = items.getChild(section.getFirstPosition());
			if (first != null)
			{
				left = Math.max(left, first.getBounds().x - 4);
				break;
			}
		}
		Rectangle viewport = new Rectangle(left, area.y, area.x + area.width - left, area.height);
		Shape oldClip = g.getClip();
		g.setClip(viewport);
		g.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics fm = g.getFontMetrics();

		for (WardrobeView.Section section : current)
		{
			Widget first = items.getChild(section.getFirstPosition());
			if (first == null || first.isHidden())
			{
				continue;
			}

			Rectangle item = first.getBounds();
			// Middle of the empty row above the group's first item.
			int lineY = item.y - 18;
			if (lineY < viewport.y - 20 || lineY > viewport.y + viewport.height + 20)
			{
				continue;
			}

			String text = section.getLabel() + " (" + section.getCount() + ")";
			int textX = viewport.x + 4;
			int textY = lineY + fm.getAscent() / 2;
			g.setColor(Color.BLACK);
			g.drawString(text, textX + 1, textY + 1);
			g.setColor(TEXT);
			g.drawString(text, textX, textY);

			int lineStart = textX + fm.stringWidth(text) + 6;
			g.setColor(LINE);
			g.drawLine(lineStart, lineY, viewport.x + viewport.width - 8, lineY);
		}

		g.setClip(oldClip);
		return null;
	}
}
