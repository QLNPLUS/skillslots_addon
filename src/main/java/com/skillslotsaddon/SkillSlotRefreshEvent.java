package com.skillslotsaddon;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

/**
 * Fired on the server after a skill point was spent and the wheel was re-rolled.
 *
 * <p>Kept as a plain Forge event (not a KubeJS event) so a modpack can react to
 * it from either side: KubeJS scripts can listen through {@code NativeEvents},
 * and other mods can subscribe normally. The addon itself does not need a
 * listener; it exists so external HUD/scoreboard scripts can resync the point
 * counter after the addon consumed one.</p>
 */
public class SkillSlotRefreshEvent extends PlayerEvent {

	private final int consumedPoints;
	private final int remainingPoints;

	public SkillSlotRefreshEvent(ServerPlayer player, int consumedPoints, int remainingPoints) {
		super(player);
		this.consumedPoints = consumedPoints;
		this.remainingPoints = remainingPoints;
	}

	public ServerPlayer getServerPlayer() {
		return (ServerPlayer) getEntity();
	}

	public int getConsumedPoints() {
		return this.consumedPoints;
	}

	public int getRemainingPoints() {
		return this.remainingPoints;
	}
}
