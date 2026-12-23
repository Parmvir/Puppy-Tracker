package com.psgill.puppy;

import java.awt.Color;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/** What the panel and infobox styles say in each state. */
public class PuppyStylesTest
{
	private static PuppyTracker at(int growthMinutes, int fedMinutes)
	{
		PuppyTracker tracker = new PuppyTracker();
		tracker.update(growthMinutes, fedMinutes, 0);
		return tracker;
	}

	private static void check(PuppyTracker tracker, String growth, String feed,
		String growthBox, String feedBox, Color feedColour)
	{
		assertEquals(growth, PuppyPanelOverlay.growthText(tracker, 0));
		assertEquals(feed, PuppyPanelOverlay.feedText(tracker, 0));
		assertEquals(growthBox, PuppyInfoBox.text(PuppyInfoBox.Kind.GROWTH, tracker, 0));
		assertEquals(feedBox, PuppyInfoBox.text(PuppyInfoBox.Kind.FEED, tracker, 0));
		assertEquals(feedColour, PuppyPanelOverlay.feedColour(tracker));
	}

	@Test
	public void eachStateReadsTheSameInBothStyles()
	{
		check(new PuppyTracker(), "-", "-", "-", "-", Color.WHITE);
		check(at(45, 3), "2h 15m", "27m 00s", "2h15", "27m", Color.WHITE);
		check(at(112, 17), "1h 08m", "13m 00s", "1h08", "13m", Color.YELLOW);
		check(at(150, 27), "30m 00s", "3m 00s", "30m", "3m", new Color(255, 152, 31));
		check(at(150, 34), "Paused", "Now!", "Paused", "Feed!", Color.RED);
	}

	@Test
	public void aGrownDogSaysSo()
	{
		assertEquals("Grown", PuppyInfoBox.text(PuppyInfoBox.Kind.GROWTH, at(180, 5), 0));
		assertEquals(Color.GREEN, PuppyInfoBox.colour(PuppyInfoBox.Kind.GROWTH, at(180, 5)));
	}
}
