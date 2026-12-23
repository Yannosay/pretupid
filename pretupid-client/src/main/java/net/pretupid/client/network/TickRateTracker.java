package net.pretupid.client.network;

import java.util.ArrayDeque;
import java.util.Deque;

public final class TickRateTracker {
	private static final int SAMPLES = 10;
	private static final long NANOS_PER_UPDATE = 1_000_000_000L;
	private static final long SHORTEST_UPDATE = NANOS_PER_UPDATE / 2L;
	private static final float FULL_SPEED = 20f;

	private final Deque<Long> intervals = new ArrayDeque<>();
	private long lastUpdate;
	private volatile float average = -1f;

	public synchronized void onTimeUpdate(long now) {
		if (lastUpdate != 0L) {
			long interval = now - lastUpdate;
			if (interval < SHORTEST_UPDATE) {
				return;
			}
			intervals.addLast(interval);
			if (intervals.size() > SAMPLES) {
				intervals.removeFirst();
			}
			long total = 0L;
			for (long value : intervals) {
				total += value;
			}
			average = Math.min(FULL_SPEED, FULL_SPEED * NANOS_PER_UPDATE * intervals.size() / total);
		}
		lastUpdate = now;
	}

	public synchronized void reset() {
		intervals.clear();
		lastUpdate = 0L;
		average = -1f;
	}

	public float current() {
		return average;
	}
}
