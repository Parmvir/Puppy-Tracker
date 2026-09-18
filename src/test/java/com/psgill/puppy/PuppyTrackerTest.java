package com.psgill.puppy;

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * The tracker now reads the game's counters instead of estimating, so what
 * is worth testing has changed with it: not whether growth accrues at the
 * right rate, but whether the thresholds sit where the game puts them and
 * whether the seconds interpolated between two whole-minute readings stay
 * inside the minute they are filling.
 *
 * The readings used here are Infinitay's, logged from a real puppy on
 * issue #3, so the numbers below are the game's own rather than mine.
 */
public class PuppyTrackerTest
{
	private static final long MINUTE = 60_000L;

	private PuppyTracker tracker;

	@Before
	public void setUp()
	{
		tracker = new PuppyTracker();
		tracker.setFollowing(true, "Rover");
	}

	@Test
	public void theWikisNumbersAreTheOnesUsed()
	{
		assertEquals("three hours of active growth", 3 * 60, PuppyTracker.GROWN_MINUTES);
		assertEquals("growth stops 30 minutes after a feed", 30, PuppyTracker.FEED_MINUTES);
		assertEquals("hunger warning at 15 minutes", 15, PuppyTracker.HUNGER_WARNING_MINUTES);
		assertEquals("second warning at 25 minutes", 25, PuppyTracker.VERY_HUNGRY_WARNING_MINUTES);
	}

	@Test
	public void saysNothingBeforeItHasRead()
	{
		assertFalse(tracker.hasReading());
		assertFalse("an unread puppy is not a grown one", tracker.isFullyGrown());
		assertFalse(tracker.isHungry());
		assertFalse(tracker.isGrowthPaused());
		assertNull(tracker.untilPauseMillis(0));
		assertEquals(3 * 60 * MINUTE, tracker.untilGrownMillis(0));
	}

	/** The thresholds, checked against the messages logged beside them. */
	@Test
	public void theWarningsFallWhereTheGamesDo()
	{
		tracker.update(19, 14, 0);
		assertFalse(tracker.isHungry());

		// "Your puppy is getting quite hungry."
		tracker.update(19, 15, MINUTE);
		assertTrue(tracker.isHungry());
		assertFalse(tracker.isVeryHungry());

		// "Your puppy is very hungry."
		tracker.update(29, 25, 2 * MINUTE);
		assertTrue(tracker.isVeryHungry());
		assertFalse("the game has not said it stopped yet", tracker.isGrowthPaused());

		// "Your puppy has stopped growing. You'll need to feed it..."
		tracker.update(34, 30, 3 * MINUTE);
		assertTrue(tracker.isGrowthPaused());
	}

	@Test
	public void grownIsThreeHoursOfTheGamesOwnCounting()
	{
		tracker.update(179, 5, 0);
		assertFalse(tracker.isFullyGrown());

		tracker.update(180, 5, MINUTE);
		assertTrue(tracker.isFullyGrown());
		assertEquals(0, tracker.untilGrownMillis(MINUTE));
		assertEquals(1.0, tracker.growthFraction(MINUTE), 0.0001);
	}

	@Test
	public void feedingResetsTheFedCounterAndTheCountdowns()
	{
		tracker.update(34, 30, 0);
		assertTrue(tracker.isGrowthPaused());
		assertNull("no countdown once it has already stopped", tracker.untilPauseMillis(0));

		// Immediately after feeding: FED_TIMER 30 -> 0.
		tracker.update(34, 0, MINUTE);
		assertFalse(tracker.isGrowthPaused());
		assertFalse(tracker.isHungry());
		assertEquals(30 * MINUTE, (long) tracker.untilPauseMillis(MINUTE));
		assertEquals(15 * MINUTE, (long) tracker.untilHungryMillis(MINUTE));
		assertEquals(25 * MINUTE, (long) tracker.untilVeryHungryMillis(MINUTE));
	}

	// ------------------------------------------------------- interpolation

	@Test
	public void secondsAreFilledInBetweenWholeMinuteReadings()
	{
		tracker.update(100, 10, 0);
		assertEquals(80 * MINUTE, tracker.untilGrownMillis(0));

		// Half a minute later, with the counter unchanged.
		tracker.update(100, 10, 30_000);
		assertEquals(80 * MINUTE - 30_000, tracker.untilGrownMillis(30_000));
		assertEquals(20 * MINUTE - 30_000, (long) tracker.untilPauseMillis(30_000));
	}

	/**
	 * A client that stops ticking must not let the interpolation run on.
	 *
	 * Without the clamp a stalled or backgrounded client would keep
	 * subtracting real time from a counter that had stopped being read, and
	 * walk a countdown down to zero on its own — announcing a grown puppy
	 * the game knows nothing about, which is the shape of the bug iRoxor
	 * reported against the old estimator.
	 */
	@Test
	public void interpolationNeverOutrunsItsOwnMinute()
	{
		tracker.update(179, 10, 0);

		long anHourLater = 60 * MINUTE;
		assertEquals("at most the one minute may be filled in",
			0, tracker.untilGrownMillis(anHourLater));
		assertFalse("but the reading itself still says not grown",
			tracker.isFullyGrown());
	}

	@Test
	public void aChangedReadingStartsAFreshMinute()
	{
		tracker.update(100, 10, 0);
		tracker.update(100, 10, 45_000);
		assertEquals(80 * MINUTE - 45_000, tracker.untilGrownMillis(45_000));

		// The counter ticks over: the interpolation restarts from here.
		tracker.update(101, 11, 60_000);
		assertEquals(79 * MINUTE, tracker.untilGrownMillis(60_000));
	}

	// ------------------------------------------------------------- clearing

	@Test
	public void clearingForgetsTheReadingButNotTheName()
	{
		tracker.update(180, 0, 0);
		assertTrue(tracker.isFullyGrown());

		tracker.clearReading();

		assertFalse(tracker.hasReading());
		assertFalse("a stale reading must not describe an empty heel",
			tracker.isFullyGrown());
		assertEquals("Rover", tracker.petName());
	}

	@Test
	public void anUnnamedPetIsStillCalledSomething()
	{
		assertNotNull(new PuppyTracker().petName());
		assertEquals("Puppy", new PuppyTracker().petName());
	}

	// ------------------------------------------------------- puppy or dog

	/**
	 * The rename is the only thing separating a puppy from a grown dog.
	 *
	 * Missing it is what put a fresh three hour card on screen next to a
	 * fully grown dog: the counter resets the moment one matures, so the
	 * zero that follows reads exactly like a brand new puppy.
	 */
	@Test
	public void aPuppyIsToldFromADogByItsName()
	{
		assertTrue(PuppyPlugin.isPuppyName("Pug puppy"));
		assertTrue(PuppyPlugin.isPuppyName("Greyhound puppy"));
		assertTrue("the quest's own, before a breed is known",
			PuppyPlugin.isPuppyName("Puppy"));
		assertTrue("case and stray spacing must not matter",
			PuppyPlugin.isPuppyName("  SHEEPDOG PUPPY  "));

		assertFalse("the grown dog it becomes", PuppyPlugin.isPuppyName("Pug"));
		assertFalse(PuppyPlugin.isPuppyName("Greyhound"));
		assertFalse("a cat is not a puppy", PuppyPlugin.isPuppyName("Kitten"));
		assertFalse(PuppyPlugin.isPuppyName(null));
		assertFalse(PuppyPlugin.isPuppyName(""));
	}

	@Test
	public void growthFractionTracksTheCounter()
	{
		tracker.update(90, 5, 0);
		assertEquals(0.5, tracker.growthFraction(0), 0.0001);

		tracker.update(0, 5, MINUTE);
		assertEquals(0.0, tracker.growthFraction(MINUTE), 0.0001);
	}
}
