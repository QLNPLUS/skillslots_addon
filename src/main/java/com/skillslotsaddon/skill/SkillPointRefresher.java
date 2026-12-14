package com.skillslotsaddon.skill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;

import com.skillslotsaddon.AddonConfig;
import com.skillslotsaddon.AddonNetwork;
import com.skillslotsaddon.SkillSlotRefreshEvent;

/**
 * Spends a skill point and re-rolls the wheel in place.
 *
 * <p>Replaces the KubeJS {@code handleSkillPointAndRefresh} flow that closed the
 * screen, waited, and reopened it. Here the server only changes the slot items;
 * SkillSlots' own dirty-flag sync pushes them to the already-open wheel and the
 * client just redraws.</p>
 */
public final class SkillPointRefresher {

	private SkillPointRefresher() {
	}

	/** Called when a skill finished being used on the server. */
	public static boolean refreshAfterSkillUse(ServerPlayer player) {
		if (!AddonConfig.refreshOnSkillUse()) {
			return false;
		}
		return refresh(player);
	}

	/**
	 * Spends one point (if any) and re-rolls. Returns false when there was no
	 * point to spend, so callers can fall back to their own behaviour.
	 */
	public static boolean refresh(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		CompoundTag data = SkillSlotRoller.playerData(player);
		int points = data.getInt(SkillSlotRoller.SKILL_POINT_KEY);
		if (points <= 0) {
			return false;
		}
		int remaining = points - 1;
		data.putInt(SkillSlotRoller.SKILL_POINT_KEY, remaining);

		SkillSlotRoller.roll(player);
		AddonNetwork.sendSlotsRefreshed(player);
		MinecraftForge.EVENT_BUS.post(new SkillSlotRefreshEvent(player, 1, remaining));
		return true;
	}

	/** Current point count (same NBT key the KubeJS survival scripts use). */
	public static int skillPoints(ServerPlayer player) {
		return player == null ? 0 : SkillSlotRoller.playerData(player).getInt(SkillSlotRoller.SKILL_POINT_KEY);
	}
}
