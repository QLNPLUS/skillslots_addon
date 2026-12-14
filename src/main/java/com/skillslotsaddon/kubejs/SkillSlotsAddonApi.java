package com.skillslotsaddon.kubejs;

import net.minecraft.server.level.ServerPlayer;

import com.skillslotsaddon.AddonConfig;
import com.skillslotsaddon.AddonNetwork;
import com.skillslotsaddon.PeaceGuard;
import com.skillslotsaddon.skill.SkillPointRefresher;
import com.skillslotsaddon.skill.SkillSlotRoller;

/**
 * Server-side KubeJS binding: {@code SkillSlotsAddonApi}.
 *
 * <p>The addon runs these features on its own, so scripts normally do not need
 * this. It exists so a modpack can force a re-roll, clear the wheel, or grant the
 * shield from a quest reward or a debug command without reaching into NBT or
 * SkillSlots classes.</p>
 */
public final class SkillSlotsAddonApi {

	public static final SkillSlotsAddonApi INSTANCE = new SkillSlotsAddonApi();

	private SkillSlotsAddonApi() {
	}

	/** Spends one point and re-rolls in place. Returns false when there was no point. */
	public boolean refresh(ServerPlayer player) {
		return SkillPointRefresher.refresh(player);
	}

	/** Re-rolls without touching the point counter. */
	public void roll(ServerPlayer player) {
		SkillSlotRoller.roll(player);
	}

	/** Empties every unlocked slot. */
	public void clear(ServerPlayer player) {
		SkillSlotRoller.clear(player);
	}

	/** Starts the shield countdown. */
	public void peace(ServerPlayer player) {
		PeaceGuard.start(player);
		AddonNetwork.sendPeaceWindow(player, AddonConfig.peaceTicks());
	}

	public int skillPoints(ServerPlayer player) {
		return SkillPointRefresher.skillPoints(player);
	}

	public boolean isProtected(ServerPlayer player) {
		return PeaceGuard.isProtected(player);
	}
}
