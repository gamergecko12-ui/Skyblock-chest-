package dev.skyodyssey;

import java.util.PriorityQueue;

/** Minimal server-tick scheduler. Pending tasks are not persisted; chest states are repaired on startup instead. */
public final class Scheduler {
	private record Task(long due, long seq, Runnable run) {}

	private static final PriorityQueue<Task> QUEUE = new PriorityQueue<>((a, b) -> a.due != b.due ? Long.compare(a.due, b.due) : Long.compare(a.seq, b.seq));
	private static long now = 0;
	private static long seq = 0;

	private Scheduler() {}

	public static void after(int ticks, Runnable r) {
		QUEUE.add(new Task(now + Math.max(0, ticks), seq++, r));
	}

	public static void tick() {
		now++;
		Task t;
		while ((t = QUEUE.peek()) != null && t.due <= now) {
			QUEUE.poll();
			try {
				t.run.run();
			} catch (Throwable e) {
				SkyOdyssey.LOGGER.error("Scheduled task failed", e);
			}
		}
	}

	public static void clear() {
		QUEUE.clear();
	}
}
