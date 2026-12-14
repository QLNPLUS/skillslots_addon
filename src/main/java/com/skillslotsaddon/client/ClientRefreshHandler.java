package com.skillslotsaddon.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import snownee.skillslots.SkillSlotsHandler;
import snownee.skillslots.client.gui.UseScreen;

/**
 * Client side of "re-roll the wheel without closing it".
 *
 * <p>SkillSlots already streams the new slot contents through
 * {@code SSyncSlotsPacket} (the server handler marks itself dirty when its items
 * change), so all the screen needs is to forget its cached display names and its
 * in-progress "using" state. Nothing is closed or reopened, so the player never
 * sees the wheel blink.</p>
 */
public final class ClientRefreshHandler {

	private ClientRefreshHandler() {
	}

	public static void onSlotsRefreshed() {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player != null) {
			SkillSlotsHandler handler = SkillSlotsHandler.of(player);
			// The server finished using the skill and cleared its own use state;
			// mirror that locally or the wheel would stay in "using" mode and
			// refuse every further click.
			handler.useIndex = -1;
			handler.useTick = 0;
		}
		if (!(minecraft.screen instanceof UseScreen screen)) {
			return;
		}
		((WheelRefreshable) screen).skillslotsaddon$invalidateDisplay();
	}
}
