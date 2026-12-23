package com.psgill.puppy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.overlay.infobox.InfoBox;

/** One countdown as an infobox, like RuneLite's Timers plugin. */
class PuppyInfoBox extends InfoBox
{
	enum Kind
	{
		FEED,
		GROWTH
	}

	private final Kind kind;
	private final PuppyPlugin plugin;
	private final PuppyConfig config;

	PuppyInfoBox(Kind kind, BufferedImage image, PuppyPlugin plugin, PuppyConfig config)
	{
		super(image, plugin);
		this.kind = kind;
		this.plugin = plugin;
		this.config = config;
	}

	@Override
	public String getName()
	{
		// RuneLite saves each box's position by name, so they need their own.
		return super.getName() + "_" + kind;
	}

	@Override
	public boolean render()
	{
		return config.style() == PuppyConfig.Style.INFOBOXES
			&& plugin.shouldRender()
			&& !(kind == Kind.FEED && plugin.tracker().isFullyGrown());
	}

	@Override
	public String getText()
	{
		return text(kind, plugin.tracker(), System.currentTimeMillis());
	}

	@Override
	public Color getTextColor()
	{
		return colour(kind, plugin.tracker());
	}

	@Override
	public String getTooltip()
	{
		PuppyTracker tracker = plugin.tracker();
		if (tracker.isFullyGrown())
		{
			return tracker.petName() + " (grown)";
		}
		long now = System.currentTimeMillis();
		return tracker.petName()
			+ "</br>Grows in: " + PuppyPanelOverlay.growthText(tracker, now)
			+ "</br>Feed in: " + PuppyPanelOverlay.feedText(tracker, now);
	}

	static String text(Kind kind, PuppyTracker tracker, long now)
	{
		if (tracker.isFullyGrown())
		{
			return "Grown";
		}
		if (tracker.isGrowthPaused())
		{
			return kind == Kind.FEED ? "Feed!" : "Paused";
		}
		if (kind == Kind.GROWTH)
		{
			return tracker.hasReading() ? PuppyFormat.compact(tracker.untilGrownMillis(now)) : "-";
		}
		Long untilPause = tracker.untilPauseMillis(now);
		return untilPause == null ? "-" : PuppyFormat.compact(untilPause);
	}

	static Color colour(Kind kind, PuppyTracker tracker)
	{
		if (tracker.isFullyGrown())
		{
			return Color.GREEN;
		}
		return kind == Kind.FEED
			? PuppyPanelOverlay.feedColour(tracker)
			: PuppyPanelOverlay.growthColour(tracker);
	}
}
