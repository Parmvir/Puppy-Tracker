package com.psgill.puppy;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.api.MenuAction;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.PanelComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** The same countdowns as {@link PuppyOverlay}, in RuneLite's stock panel. */
class PuppyPanelOverlay extends OverlayPanel
{
	private static final Color ORANGE = new Color(255, 152, 31);

	private final PuppyPlugin plugin;
	private final PuppyConfig config;

	@Inject
	PuppyPanelOverlay(PuppyPlugin plugin, PuppyConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
		addMenuEntry(MenuAction.RUNELITE_OVERLAY_CONFIG, OverlayManager.OPTION_CONFIGURE, "Puppy Tracker");
	}

	@Override
	public Dimension render(Graphics2D g)
	{
		if (config.style() != PuppyConfig.Style.PANEL || !plugin.shouldRender())
		{
			return null;
		}

		populate(panelComponent, plugin.tracker(), System.currentTimeMillis());
		return super.render(g);
	}

	static void populate(PanelComponent panel, PuppyTracker tracker, long now)
	{
		boolean grown = tracker.isFullyGrown();

		panel.getChildren().add(TitleComponent.builder()
			.text(grown ? tracker.petName() + " (grown)" : tracker.petName())
			.color(grown ? Color.GREEN : ORANGE)
			.build());

		if (!grown)
		{
			line(panel, "Grows in:", growthText(tracker, now), growthColour(tracker));
			line(panel, "Feed in:", feedText(tracker, now), feedColour(tracker));
		}
	}

	private static void line(PanelComponent panel, String label, String value, Color valueColour)
	{
		panel.getChildren().add(LineComponent.builder()
			.left(label)
			.right(value)
			.rightColor(valueColour)
			.build());
	}

	static String growthText(PuppyTracker tracker, long now)
	{
		if (!tracker.hasReading())
		{
			return "-";
		}
		return tracker.isGrowthPaused() ? "Paused" : PuppyFormat.duration(tracker.untilGrownMillis(now));
	}

	static String feedText(PuppyTracker tracker, long now)
	{
		if (tracker.isGrowthPaused())
		{
			return "Now!";
		}
		Long untilPause = tracker.untilPauseMillis(now);
		return untilPause == null ? "-" : PuppyFormat.duration(untilPause);
	}

	static Color growthColour(PuppyTracker tracker)
	{
		return tracker.isGrowthPaused() ? Color.RED : Color.WHITE;
	}

	static Color feedColour(PuppyTracker tracker)
	{
		if (tracker.isGrowthPaused())
		{
			return Color.RED;
		}
		if (tracker.isVeryHungry())
		{
			return ORANGE;
		}
		return tracker.isHungry() ? Color.YELLOW : Color.WHITE;
	}
}
