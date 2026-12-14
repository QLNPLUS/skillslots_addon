package com.skillslotsaddon.client;

/**
 * Total length of the current shield countdown as reported by the server.
 *
 * <p>The bar needs a denominator, and the remaining time alone is not enough.
 * Taking it from the server keeps the bar honest when the client's own config
 * file says 30 seconds and the server says 10.</p>
 */
public final class ClientPeaceState {

	private static int totalTicks;

	private ClientPeaceState() {
	}

	public static void update(int ticks) {
		totalTicks = Math.max(0, ticks);
	}

	public static int totalTicks() {
		return totalTicks;
	}
}
