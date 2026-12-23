package com.psgill.puppy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import net.runelite.client.ui.overlay.infobox.InfoBox;

/** The feed countdown as an infobox, with the growth time in its tooltip. */
class PuppyInfoBox extends InfoBox
{
	private final PuppyPlugin plugin;
	private final PuppyConfig config;

	PuppyInfoBox(BufferedImage image, PuppyPlugin plugin, PuppyConfig config)
	{
		super(image, plugin);
		this.plugin = plugin;
		this.config = config;
	}

	@Override
	public boolean render()
	{
		return config.style() == PuppyConfig.Style.INFOBOX && plugin.shouldRender();
	}

	@Override
	public String getText()
	{
		return text(plugin.tracker(), System.currentTimeMillis());
	}

	@Override
	public Color getTextColor()
	{
		return colour(plugin.tracker());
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

	static String text(PuppyTracker tracker, long now)
	{
		if (tracker.isFullyGrown())
		{
			return "Grown";
		}
		if (tracker.isGrowthPaused())
		{
			return "Feed!";
		}
		Long untilPause = tracker.untilPauseMillis(now);
		return untilPause == null ? "-" : PuppyFormat.compact(untilPause);
	}

	static Color colour(PuppyTracker tracker)
	{
		return tracker.isFullyGrown() ? Color.GREEN : PuppyPanelOverlay.feedColour(tracker);
	}
}
