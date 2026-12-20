package com.skillslotsaddon;

import java.util.List;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Short "no aggro" window granted when the skill wheel opens.
 *
 * <p>Three layers, from strongest to weakest:</p>
 * <ol>
 *   <li>Mobs that try to acquire the protected player as a target are refused
 *   ({@link LivingChangeTargetEvent} with a null replacement target).</li>
 *   <li>Mobs that already had the player as target lose it immediately when the
 *   window opens, and a periodic sweep catches anything that slipped through
 *   through a custom AI.</li>
 *   <li>Damage dealt by a non-player living entity is cancelled while the window
 *   is active, so stray projectiles and area attacks cannot punish a player who
 *   is staring at the wheel.</li>
 * </ol>
 *
 * <p>The window is a fixed duration counted by the effect itself, independent of
 * how long the screen stays open.</p>
 */
public final class PeaceGuard {

	private PeaceGuard() {
	}

	/** Opens (or restarts) the shield window for a player. */
	public static void start(ServerPlayer player) {
		int ticks = AddonConfig.peaceTicks();
		if (ticks <= 0) {
			return;
		}
		MobEffect effect = AddonEffects.SKILL_CALM.get();
		// Remove first so reopening the wheel always restarts the full countdown
		// instead of merging with whatever time is left.
		player.removeEffect(effect);
		player.addEffect(new MobEffectInstance(
				effect,
				ticks,
				0,
				true,
				AddonConfig.peaceEffectVisible(),
				AddonConfig.peaceEffectVisible()));
		dropTargets(player);
	}

	/** Ends the shield immediately (screen closed, or the player left). */
	public static void release(ServerPlayer player) {
		if (player != null) {
			player.removeEffect(AddonEffects.SKILL_CALM.get());
		}
	}

	public static boolean isProtected(Player player) {
		return player != null && player.hasEffect(AddonEffects.SKILL_CALM.get());
	}

	/** Clears every mob target that currently points at the player. */
	public static void dropTargets(ServerPlayer player) {
		double radius = AddonConfig.peaceRadius();
		if (radius <= 0) {
			return;
		}
		List<Entity> entities = player.level().getEntities(player, player.getBoundingBox().inflate(radius));
		for (Entity entity : entities) {
			if (entity instanceof Mob mob && mob.getTarget() == player) {
				mob.setTarget(null);
				mob.getNavigation().stop();
			}
		}
	}

	@SubscribeEvent
	public static void onChangeTarget(LivingChangeTargetEvent event) {
		if (event.getNewTarget() instanceof ServerPlayer player && isProtected(player)) {
			// Never write null here. Forge's StartAttacking copies the event value
			// straight into the BEHAVIOR_TARGET MemoryModule, and Brain memories
			// cannot hold null, so a null target NPEs the server thread the moment
			// any piglin-style mob tries to lock onto a shielded player. Cancelling
			// makes StartAttacking bail out before writing anything; the periodic
			// dropTargets() sweep clears whatever target was held before.
			event.setCanceled(true);
		}
	}

	@SubscribeEvent
	public static void onLivingHurt(LivingHurtEvent event) {
		if (!AddonConfig.peaceBlocksMobDamage()) {
			return;
		}
		if (!(event.getEntity() instanceof ServerPlayer player) || !isProtected(player)) {
			return;
		}
		Entity attacker = event.getSource().getEntity();
		// Player-vs-player damage stays untouched so the window cannot be used
		// as a PvP shield.
		if (attacker instanceof LivingEntity && !(attacker instanceof Player)) {
			event.setCanceled(true);
		}
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		if (event.getServer().getTickCount() % 10 != 0) {
			return;
		}
		for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
			if (isProtected(player)) {
				dropTargets(player);
			}
		}
	}

	/**
	 * The shield is tied to the screen, so a player who disconnects mid-window
	 * must not keep it in their saved data.
	 */
	@SubscribeEvent
	public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			release(player);
		}
	}
}
