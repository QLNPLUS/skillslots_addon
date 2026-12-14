package com.skillslotsaddon;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Mob effects owned by the addon.
 *
 * <p>{@link #SKILL_CALM} marks the short "no aggro" window granted when the skill
 * wheel opens. It has no per-tick behaviour: it only exists as a marker so the
 * target/damage guards and any KubeJS script can tell whether the player is
 * currently protected.</p>
 */
public final class AddonEffects {

	public static final DeferredRegister<MobEffect> EFFECTS =
			DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, SkillSlotsAddon.MOD_ID);

	public static final RegistryObject<MobEffect> SKILL_CALM = EFFECTS.register("skill_calm", CalmEffect::new);

	private AddonEffects() {
	}

	public static final class CalmEffect extends MobEffect {

		private CalmEffect() {
			super(MobEffectCategory.BENEFICIAL, 0x6F8BFF);
		}

		@Override
		public boolean isDurationEffectTick(int duration, int amplifier) {
			return false;
		}
	}
}
