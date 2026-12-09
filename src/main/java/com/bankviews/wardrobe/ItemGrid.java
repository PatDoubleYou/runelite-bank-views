package com.bankviews.wardrobe;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import lombok.Value;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.AsyncBufferedImage;

/**
 * The wardrobe's items, drawn in the side panel so you can browse them anywhere, without the bank.
 * Items you don't own are faded, like in the bank. Clicking one shows its card.
 */
public class ItemGrid extends JComponent implements Scrollable
{
	/** An item icon's size at 100%. */
	private static final int ICON_W = 36;
	private static final int ICON_H = 32;
	private static final int HEADER_H = 20;
	private static final Color HEADER = new Color(0xFF981F);
	private static final Color LINE = new Color(0x726451);

	/** A heading and the items under it. A null label means no heading. */
	@Value
	public static class Section
	{
		String label;
		List<WardrobeItem> items;
	}

	/** Where something is drawn: a heading (item null) or an item. */
	@Value
	private static class Cell
	{
		Rectangle bounds;
		String label;
		WardrobeItem item;
	}

	private final ItemManager itemManager;
	private final Map<Integer, AsyncBufferedImage> images = new HashMap<>();
	private List<Section> sections = Collections.emptyList();
	private List<Cell> cells = Collections.emptyList();
	private Set<Integer> owned = Collections.emptySet();
	private String emptyText = "";
	private int scalePercent = 125;
	private GridBackground background = GridBackground.GREY;
	private int laidOutWidth = -1;
	private int height = 60;
	private Cell hovered;
	private int picked = -1;

	ItemGrid(ItemManager itemManager, IntConsumer onPick)
	{
		this.itemManager = itemManager;
		setToolTipText("");
		setOpaque(true);

		MouseAdapter mouse = new MouseAdapter()
		{
			@Override
			public void mouseMoved(MouseEvent e)
			{
				Cell cell = itemAt(e.getX(), e.getY());
				if (cell != hovered)
				{
					hovered = cell;
					repaint();
				}
			}

			@Override
			public void mouseExited(MouseEvent e)
			{
				hovered = null;
				repaint();
			}

			@Override
			public void mouseClicked(MouseEvent e)
			{
				Cell cell = itemAt(e.getX(), e.getY());
				if (cell != null)
				{
					picked = cell.getItem().getId();
					repaint();
					onPick.accept(picked);
				}
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);

		// Re-flow the columns when the panel's width changes.
		addComponentListener(new ComponentAdapter()
		{
			@Override
			public void componentResized(ComponentEvent e)
			{
				if (getWidth() != laidOutWidth)
				{
					relayout();
				}
			}
		});
	}

	/** @param emptyText shown when there are no items, such as why */
	void setItems(List<Section> sections, Set<Integer> owned, String emptyText)
	{
		this.sections = sections;
		this.owned = owned;
		this.emptyText = emptyText;

		Set<Integer> listed = new HashSet<>();
		sections.forEach(s -> s.getItems().forEach(i -> listed.add(i.getId())));
		images.keySet().retainAll(listed);
		relayout();
	}

	void setLook(int scalePercent, GridBackground background)
	{
		this.scalePercent = scalePercent;
		this.background = background;
		relayout();
	}

	private int cellWidth()
	{
		return ICON_W * scalePercent / 100 + 4;
	}

	private int cellHeight()
	{
		return ICON_H * scalePercent / 100 + 4;
	}

	private void relayout()
	{
		int width = getWidth() > 0 ? getWidth() : 200;
		laidOutWidth = getWidth();
		int cellW = cellWidth();
		int cellH = cellHeight();
		int columns = Math.max(1, width / cellW);
		// Centre the columns in the space there is.
		int left = (width - columns * cellW) / 2;

		List<Cell> layout = new ArrayList<>();
		int y = 2;
		for (Section section : sections)
		{
			if (section.getLabel() != null)
			{
				layout.add(new Cell(new Rectangle(0, y, width, HEADER_H),
					section.getLabel() + " (" + section.getItems().size() + ")", null));
				y += HEADER_H;
			}
			int i = 0;
			for (WardrobeItem item : section.getItems())
			{
				layout.add(new Cell(new Rectangle(left + (i % columns) * cellW, y + (i / columns) * cellH, cellW, cellH),
					null, item));
				i++;
			}
			y += ((i + columns - 1) / columns) * cellH + 4;
		}
		cells = layout;
		hovered = null;
		height = Math.max(y, 60);
		revalidate();
		repaint();
	}

	private Cell itemAt(int x, int y)
	{
		for (Cell cell : cells)
		{
			if (cell.getItem() != null && cell.getBounds().contains(x, y))
			{
				return cell;
			}
		}
		return null;
	}

	@Override
	public String getToolTipText(MouseEvent e)
	{
		Cell cell = itemAt(e.getX(), e.getY());
		if (cell == null)
		{
			return null;
		}
		WardrobeItem item = cell.getItem();
		return item.getName() + (owned.contains(item.getId()) ? " (you have it)" : "");
	}

	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(cellWidth() * 4, height);
	}

	@Override
	protected void paintComponent(Graphics graphics)
	{
		Graphics2D g = (Graphics2D) graphics.create();
		Color bg = background.getColour();
		boolean light = bg.getRed() > 100;
		g.setColor(bg);
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setFont(FontManager.getRunescapeSmallFont());
		FontMetrics fm = g.getFontMetrics();

		if (cells.isEmpty())
		{
			g.setColor(light ? Color.BLACK : Color.LIGHT_GRAY);
			g.drawString(emptyText, Math.max(4, (getWidth() - fm.stringWidth(emptyText)) / 2), 30);
			g.dispose();
			return;
		}

		if (scalePercent != 100)
		{
			// Whole-number sizes keep the crisp pixel look; in-between sizes are smoothed.
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, scalePercent % 100 == 0
				? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
				: RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		}

		Rectangle visible = g.getClipBounds() == null ? new Rectangle(0, 0, getWidth(), getHeight()) : g.getClipBounds();
		Composite normal = g.getComposite();
		Composite faded = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f);
		Color hover = light ? new Color(0, 0, 0, 35) : new Color(255, 255, 255, 30);

		for (Cell cell : cells)
		{
			Rectangle b = cell.getBounds();
			if (!b.intersects(visible))
			{
				// Only icons in view are loaded, so a long list stays cheap.
				continue;
			}

			if (cell.getItem() == null)
			{
				int textY = b.y + (b.height + fm.getAscent()) / 2 - 1;
				g.setColor(Color.BLACK);
				g.drawString(cell.getLabel(), b.x + 5, textY + 1);
				g.setColor(HEADER);
				g.drawString(cell.getLabel(), b.x + 4, textY);
				g.setColor(light ? Color.DARK_GRAY : LINE);
				int lineX = b.x + 10 + fm.stringWidth(cell.getLabel());
				g.drawLine(lineX, b.y + b.height / 2, b.x + b.width - 4, b.y + b.height / 2);
				continue;
			}

			int id = cell.getItem().getId();
			if (cell == hovered)
			{
				g.setColor(hover);
				g.fillRect(b.x, b.y, b.width, b.height);
			}

			AsyncBufferedImage image = images.computeIfAbsent(id, this::loadImage);
			int w = image.getWidth() * scalePercent / 100;
			int h = image.getHeight() * scalePercent / 100;
			g.setComposite(owned.contains(id) ? normal : faded);
			g.drawImage(image, b.x + (b.width - w) / 2, b.y + (b.height - h) / 2, w, h, null);
			g.setComposite(normal);

			if (id == picked)
			{
				g.setColor(Color.ORANGE);
				g.drawRect(b.x, b.y, b.width - 1, b.height - 1);
			}
		}
		g.dispose();
	}

	private AsyncBufferedImage loadImage(int id)
	{
		AsyncBufferedImage image = itemManager.getImage(id);
		image.onLoaded(this::repaint);
		return image;
	}

	// Scrolls a row at a time.
	@Override
	public Dimension getPreferredScrollableViewportSize()
	{
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return cellHeight();
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction)
	{
		return orientation == SwingConstants.VERTICAL ? visibleRect.height - cellHeight() : visibleRect.width;
	}

	@Override
	public boolean getScrollableTracksViewportWidth()
	{
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight()
	{
		// Stretch to fill the box when there are only a few items, so the background fills it too.
		return getParent() instanceof JViewport && getParent().getHeight() > height;
	}
}
