package com.psgill.puppy;

/**
 * A puppy's two clocks, read from the game rather than estimated.
 *
 * The server keeps both. {@code PUPPY_GROWTH_TRACKER} counts the minutes a
 * puppy has actually spent growing and {@code PUPPY_FED_TIMER} the minutes
 * since it was last fed; RuneLite exposed them as gamevals in 1.12.39.
 * Reading them replaced the estimator this class used to be — millisecond
 * accrual, a gap guard for logouts, "Guess age" parsing, and watching for
 * the feed click — every piece of which was an approximation of a number
 * the server already had, and every one of which drifted.
 *
 * Growth minutes are *active* minutes: the counter freezes while the puppy
 * goes unfed and resumes on feeding, and both counters freeze while logged
 * out. So there is nothing left here to compensate for.
 *
 * What the varbits do not carry is seconds. They step a minute at a time, so
 * a countdown built straight from them would sit still and then jump by a
 * minute. The wall-clock instant of each observed change is kept as an
 * anchor and the seconds since are added on top, which stays honest so long
 * as that interpolation is never allowed to run past the minute it fills.
 *
 * Holds no RuneLite types, so the whole thing can be tested by handing it
 * two numbers and a timestamp.
 */
class PuppyTracker
{
	/** Active growth minutes needed to become a dog: three hours. */
	static final int GROWN_MINUTES = 3 * 60;

	/** Growth stops this many minutes after the last feed. */
	static final int FEED_MINUTES = 30;

	/** The game's first hunger warning, "getting quite hungry". */
	static final int HUNGER_WARNING_MINUTES = 15;

	/** The game's second and more urgent one, "very hungry". */
	static final int VERY_HUNGRY_WARNING_MINUTES = 25;

	private static final long MINUTE_MILLIS = 60_000L;

	/** Last values read from the game, or null before the first read. */
	private Integer growthMinutes;

	private Integer fedMinutes;

	/**
	 * When a counter was last seen to change, which starts a fresh minute.
	 *
	 * Null until a change has actually been observed — on login the current
	 * minute is already part-spent and there is no way to know how far, so
	 * until then the interpolation contributes nothing and every countdown
	 * reads a whole minute long. That is the reading which is late rather
	 * than early, and late is the side to be wrong on: it never announces a
	 * puppy grown before the game agrees.
	 */
	private Long minuteAnchorMillis;

	private boolean following;

	private String petName;

	// ----------------------------------------------------------------- input

	/**
	 * Takes the two varbit values as they currently read.
	 *
	 * Called every tick rather than from {@code VarbitChanged}, which does
	 * not fire for a value of zero — a puppy just fed reads zero, and so
	 * does a brand new one, so an event-driven version would go blind at
	 * exactly the two moments the counters matter most.
	 */
	void update(int growth, int fed, long nowMillis)
	{
		boolean changed = growthMinutes == null
			|| fedMinutes == null
			|| growth != growthMinutes
			|| fed != fedMinutes;

		growthMinutes = growth;
		fedMinutes = fed;

		if (changed)
		{
			minuteAnchorMillis = nowMillis;
		}
	}

	/** True once the game's counters have been read at least once. */
	boolean hasReading()
	{
		return growthMinutes != null && fedMinutes != null;
	}

	// ---------------------------------------------------------------- states

	boolean isFullyGrown()
	{
		return hasReading() && growthMinutes >= GROWN_MINUTES;
	}

	/** True once the puppy has gone thirty minutes without food. */
	boolean isGrowthPaused()
	{
		return hasReading() && fedMinutes >= FEED_MINUTES;
	}

	/** True once the game's first warning is due, at fifteen minutes. */
	boolean isHungry()
	{
		return hasReading() && fedMinutes >= HUNGER_WARNING_MINUTES;
	}

	/** True once the game's second warning is due, at twenty-five. */
	boolean isVeryHungry()
	{
		return hasReading() && fedMinutes >= VERY_HUNGRY_WARNING_MINUTES;
	}

	// ------------------------------------------------------------- countdowns

	/**
	 * How far into the current minute we are, in milliseconds.
	 *
	 * Clamped to a minute so a stalled client — no ticks, so no observed
	 * change — cannot let the interpolation eat into the next minute and
	 * run a countdown to zero on its own.
	 */
	private long intoMinute(long nowMillis)
	{
		if (minuteAnchorMillis == null)
		{
			return 0;
		}

		return Math.max(0, Math.min(MINUTE_MILLIS, nowMillis - minuteAnchorMillis));
	}

	/** Milliseconds of active growth still to go; 0 once grown. */
	long untilGrownMillis(long nowMillis)
	{
		if (!hasReading())
		{
			return GROWN_MINUTES * MINUTE_MILLIS;
		}

		long whole = (long) Math.max(0, GROWN_MINUTES - growthMinutes) * MINUTE_MILLIS;
		return Math.max(0, whole - intoMinute(nowMillis));
	}

	/** Milliseconds until growth pauses, or null when it already has. */
	Long untilPauseMillis(long nowMillis)
	{
		return countdownTo(FEED_MINUTES, nowMillis);
	}

	/** Milliseconds until the first hunger warning, or null once due. */
	Long untilHungryMillis(long nowMillis)
	{
		return countdownTo(HUNGER_WARNING_MINUTES, nowMillis);
	}

	/** Milliseconds until the second hunger warning, or null once due. */
	Long untilVeryHungryMillis(long nowMillis)
	{
		return countdownTo(VERY_HUNGRY_WARNING_MINUTES, nowMillis);
	}

	private Long countdownTo(int minuteMark, long nowMillis)
	{
		if (!hasReading() || fedMinutes >= minuteMark)
		{
			return null;
		}

		long remaining = (long) (minuteMark - fedMinutes) * MINUTE_MILLIS - intoMinute(nowMillis);
		return remaining <= 0 ? null : remaining;
	}

	/** 0 to 1 across the three hours. */
	double growthFraction(long nowMillis)
	{
		if (!hasReading())
		{
			return 0;
		}

		double done = growthMinutes * MINUTE_MILLIS + intoMinute(nowMillis);
		return Math.max(0, Math.min(1, done / (GROWN_MINUTES * (double) MINUTE_MILLIS)));
	}

	// --------------------------------------------------------------- readings

	/** Active growth so far, in minutes, as the game counts it. */
	int grownMinutes()
	{
		return growthMinutes == null ? 0 : growthMinutes;
	}

	/** Minutes since the last feed, as the game counts them. */
	int fedMinutes()
	{
		return fedMinutes == null ? 0 : fedMinutes;
	}

	boolean isFollowing()
	{
		return following;
	}

	String petName()
	{
		return petName == null ? "Puppy" : petName;
	}

	// ----------------------------------------------------------------- events

	void setFollowing(boolean following, String petName)
	{
		this.following = following;

		if (petName != null && !petName.isEmpty())
		{
			this.petName = petName;
		}
	}

	/**
	 * Forgets the readings, without forgetting the pet's name.
	 *
	 * Used when there is no longer a puppy to read for. The counters are a
	 * player variable rather than a property of whatever is at your heel, so
	 * a stale pair left lying around would happily describe an adult dog, or
	 * a puppy sitting in the bank, as though it were growing.
	 */
	void clearReading()
	{
		growthMinutes = null;
		fedMinutes = null;
		minuteAnchorMillis = null;
	}
}
