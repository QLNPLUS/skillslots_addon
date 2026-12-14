package com.skillslotsaddon.client;

/**
 * Implemented onto {@code snownee.skillslots.client.gui.UseScreen} by the addon's
 * screen mixin. Lets the client refresh handler drop the cached display names and
 * the in-progress "using" state without reopening the wheel.
 */
public interface WheelRefreshable {

	void skillslotsaddon$invalidateDisplay();
}
