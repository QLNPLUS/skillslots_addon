package com.skillslotsaddon.skill;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonObject;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import snownee.skillslots.SkillSlotsHandler;

import com.skillslotsaddon.SkillSlotsAddon;
import com.skillslotsaddon.skill.SkillSlotPools.Pool;
import com.skillslotsaddon.skill.SkillSlotPools.SkillEntry;

/**
 * Java replacement for the KubeJS {@code skills_slot_randomset} function.
 *
 * <p>Reads the unlocked-skill bitmasks from the pool attributes, filters by
 * prerequisites and level caps, then fills every unlocked slot with a
 * weight-random skill. The produced item NBT is byte-for-byte identical to what
 * the old script wrote, so every existing KubeJS reader keeps working.</p>
 */
public final class SkillSlotRoller {

	/** Persistent-data key shared with the KubeJS survival scripts. */
	public static final String SKILL_POINT_KEY = "skill_point";
	public static final String APPLIED_EFFECT_KEY = "all_effect";

	private SkillSlotRoller() {
	}

	public static void roll(ServerPlayer player) {
		if (player == null) {
			return;
		}
		SkillSlotsHandler handler = SkillSlotsHandler.of(player);
		int slots = handler.getContainerSize();
		if (slots <= 0) {
			return;
		}

		Map<String, Integer> levels = readAppliedEffects(player);
		Map<SkillEntry, Integer> weights = new LinkedHashMap<>();
		SkillSlotPools.Data data = SkillSlotPools.get(player.getServer());
		for (Pool pool : data.pools()) {
			int allowed = attributeMask(player, pool.whitelistAttribute())
					& ~attributeMask(player, pool.blacklistAttribute());
			for (SkillEntry entry : pool.skills()) {
				if ((allowed & entry.bitmask()) != entry.bitmask()) {
					continue;
				}
				if (!prerequisitesMet(entry, levels)) {
					continue;
				}
				int weight = entry.weight();
				if (entry.maxLevel() >= 0
						&& levels.getOrDefault(entry.effect(), 0) >= entry.maxLevel()) {
					weight = 0;
				}
				if (weight > 0) {
					weights.put(entry, weight);
				}
			}
		}

		List<SkillEntry> picked = SkillSlotPools.weightedShuffle(weights, slots, player.getRandom());
		for (int slot = 0; slot < slots; slot++) {
			if (slot < picked.size()) {
				SkillEntry entry = picked.get(slot);
				handler.setItem(slot, createSkillItem(entry, levels.getOrDefault(entry.effect(), 0)));
			} else {
				handler.setItem(slot, ItemStack.EMPTY);
			}
		}
	}

	/** Empties every unlocked slot. */
	public static void clear(ServerPlayer player) {
		SkillSlotsHandler handler = SkillSlotsHandler.of(player);
		int slots = handler.getContainerSize();
		for (int slot = 0; slot < slots; slot++) {
			handler.setItem(slot, ItemStack.EMPTY);
		}
	}

	/**
	 * The tag KubeJS actually keeps {@code player.persistentData} in.
	 *
	 * <p>KubeJS exposes the live in-memory tag through
	 * {@code EntityKJS#kjs$getRawPersistentData()}. Serialising the player with
	 * {@code saveWithoutId()} only yields the last saved copy, so any value written
	 * at runtime (for example {@code all_effect} right after a skill is used) is
	 * missing from it - which made skill levels read as 0 even though the KubeJS
	 * HUD showed them correctly. Reflection keeps KubeJS an optional dependency.</p>
	 */
	public static CompoundTag playerData(ServerPlayer player) {
		try {
			Class<?> entityKjs = Class.forName("dev.latvian.mods.kubejs.core.EntityKJS");
			for (String methodName : new String[] { "kjs$getRawPersistentData", "kjs$getPersistentData" }) {
				try {
					Object tag = entityKjs.getMethod(methodName).invoke(player);
					if (tag instanceof CompoundTag compound && (!compound.isEmpty()
							|| compound.contains(SKILL_POINT_KEY) || compound.contains(APPLIED_EFFECT_KEY))) {
						return compound;
					}
				} catch (Throwable ignored) {
					// Try the other KubeJS accessor.
				}
			}
		} catch (Throwable ignored) {
			// KubeJS absent: use the serialized fallback below.
		}
		// Some KubeJS builds do not expose the raw accessor on the concrete
		// ServerPlayer class. saveWithoutId still contains the last persisted
		// KubeJS tag, which is preferable to silently reading Forge's unrelated
		// persistent-data namespace and treating every level as zero.
		try {
			CompoundTag saved = new CompoundTag();
			player.saveWithoutId(saved);
			CompoundTag kube = saved.getCompound("KubeJSPersistentData");
			if (!kube.isEmpty()) {
				return kube;
			}
		} catch (Throwable ignored) {
			// Fall through for installations without KubeJS.
		}
		return player.getPersistentData();
	}

	/** Reads the applied skill levels stored by the KubeJS effect scripts. */
	public static Map<String, Integer> readAppliedEffects(ServerPlayer player) {
		Map<String, Integer> levels = new HashMap<>();
		CompoundTag data = playerData(player);
		ListTag list = data.getList(APPLIED_EFFECT_KEY, Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag effect = list.getCompound(i);
			String name = effect.getString("name");
			if (name != null && !name.isEmpty()) {
				levels.put(name, effect.getInt("level"));
			}
		}
		return levels;
	}

	private static boolean prerequisitesMet(SkillEntry entry, Map<String, Integer> levels) {
		for (Map.Entry<String, Integer> prerequisite : entry.prerequisites().entrySet()) {
			if (levels.getOrDefault(prerequisite.getKey(), 0) < prerequisite.getValue()) {
				return false;
			}
		}
		return true;
	}

	private static int attributeMask(ServerPlayer player, ResourceLocation attributeId) {
		if (attributeId == null) {
			return 0;
		}
		Attribute attribute = ForgeRegistries.ATTRIBUTES.getValue(attributeId);
		if (attribute == null) {
			// The modpack may not ship the attribute mod; treat it as "nothing
			// unlocked" exactly like the old script's null-attribute fallback.
			return 0;
		}
		AttributeInstance instance = player.getAttribute(attribute);
		return instance == null ? 0 : (int) instance.getValue();
	}

	static ItemStack createSkillItem(SkillEntry entry, int currentLevel) {
		Item item = entry.item() == null ? null : ForgeRegistries.ITEMS.getValue(entry.item());
		if (item == null || item == Items.AIR) {
			SkillSlotsAddon.LOGGER.warn("Unknown skill item {}", entry.item());
			return ItemStack.EMPTY;
		}
		ItemStack stack = new ItemStack(item);
		CompoundTag root = stack.getOrCreateTag();

		CompoundTag skillTag = new CompoundTag();
		skillTag.putInt("UseDuration", entry.useDuration());
		skillTag.putDouble("IconScale", entry.iconScale());
		skillTag.putString("effect", entry.effect());
		skillTag.putInt("level", entry.level());
		root.put("SkillSlots", skillTag);

		String text = entry.displayName();
		if (entry.maxLevel() >= 0) {
			text = text + " \n[" + currentLevel + "/" + entry.maxLevel() + "]";
		}
		JsonObject displayName = new JsonObject();
		displayName.addProperty("text", text);
		displayName.addProperty("color", entry.color());
		CompoundTag display = new CompoundTag();
		display.putString("Name", displayName.toString());
		root.put("display", display);
		root.putString("nameColor", entry.nameColor());

		return stack;
	}

}
