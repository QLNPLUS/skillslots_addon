package com.skillslotsaddon.skill;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.Resource;

import com.skillslotsaddon.SkillSlotsAddon;

/**
 * Skill roll tables, loaded from {@code data/skillslots_addon/skill_pools.json}.
 *
 * <p>This is the Java replacement for the KubeJS {@code skills_effect} table: the
 * json lives in a data pack, so a modpack can override it without touching Java
 * code, and the addon no longer depends on a script being installed to roll the
 * wheel.</p>
 */
public final class SkillSlotPools {

	public static final ResourceLocation DATA_ID =
			new ResourceLocation(SkillSlotsAddon.MOD_ID, "skill_pools.json");

	private static SkillSlotPools.Data cachedData = SkillSlotPools.Data.EMPTY;
	private static MinecraftServer cachedServer;

	private SkillSlotPools() {
	}

	public record SkillEntry(
			String key,
			ResourceLocation item,
			int weight,
			int bitmask,
			int useDuration,
			double iconScale,
			String effect,
			String displayName,
			String color,
			int level,
			int maxLevel,
			String nameColor,
			Map<String, Integer> prerequisites) {
	}

	public record Pool(
			String name,
			ResourceLocation whitelistAttribute,
			ResourceLocation blacklistAttribute,
			List<SkillEntry> skills) {
	}

	public record Data(List<Pool> pools) {
		public static final Data EMPTY = new Data(List.of());
	}

	/**
	 * Returns the tables for the given server, loading them on first use (and
	 * again whenever the server instance changes, e.g. after a restart).
	 */
	public static synchronized Data get(MinecraftServer server) {
		if (server == null) {
			return Data.EMPTY;
		}
		if (server != cachedServer) {
			cachedServer = server;
			cachedData = read(server);
		}
		return cachedData;
	}

	/** Drops the cache so the next lookup re-reads the data pack. */
	public static synchronized void invalidate() {
		cachedServer = null;
		cachedData = Data.EMPTY;
	}

	private static Data read(MinecraftServer server) {
		Optional<Resource> resource = server.getResourceManager().getResource(DATA_ID);
		if (resource.isEmpty()) {
			SkillSlotsAddon.LOGGER.warn("Missing skill roll table: {}", DATA_ID);
			return Data.EMPTY;
		}
		try (InputStream stream = resource.get().open()) {
			JsonObject root = JsonParser
					.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
					.getAsJsonObject();
			List<Pool> pools = new ArrayList<>();
			JsonArray poolArray = root.getAsJsonArray("pools");
			if (poolArray == null) {
				return Data.EMPTY;
			}
			for (JsonElement element : poolArray) {
				Pool pool = readPool(element.getAsJsonObject());
				if (pool != null) {
					pools.add(pool);
				}
			}
			SkillSlotsAddon.LOGGER.info("Loaded {} skill pool(s) from {}", pools.size(), DATA_ID);
			return new Data(List.copyOf(pools));
		} catch (Exception exception) {
			SkillSlotsAddon.LOGGER.error("Failed to read skill roll table {}", DATA_ID, exception);
			return Data.EMPTY;
		}
	}

	private static Pool readPool(JsonObject object) {
		String name = string(object, "name", "unnamed");
		ResourceLocation whitelist = id(string(object, "whitelistAttribute", ""));
		ResourceLocation blacklist = id(string(object, "blacklistAttribute", ""));
		JsonArray skillArray = object.getAsJsonArray("skills");
		if (skillArray == null) {
			return null;
		}
		List<SkillEntry> skills = new ArrayList<>();
		for (JsonElement element : skillArray) {
			JsonObject skill = element.getAsJsonObject();
			skills.add(new SkillEntry(
					string(skill, "key", ""),
					id(string(skill, "item", "")),
					integer(skill, "weight", 1),
					integer(skill, "bitmask", 0),
					integer(skill, "useDuration", 0),
				 decimal(skill, "iconScale", 1.0D),
					string(skill, "effect", ""),
					string(skill, "displayName", ""),
					string(skill, "color", "white"),
					integer(skill, "level", 1),
					maxLevel(skill),
					string(skill, "nameColor", "0xffffff"),
					prerequisites(skill)));
		}
		return new Pool(name, whitelist, blacklist, List.copyOf(skills));
	}

	private static Map<String, Integer> prerequisites(JsonObject skill) {
		Map<String, Integer> result = new HashMap<>();
		JsonObject object = skill.getAsJsonObject("prerequisites");
		if (object == null) {
			return Map.of();
		}
		for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
			try {
				result.put(entry.getKey(), entry.getValue().getAsInt());
			} catch (Exception ignored) {
				// A malformed prerequisite is skipped rather than killing the whole table.
			}
		}
		return Map.copyOf(result);
	}

	private static int maxLevel(JsonObject skill) {
		JsonElement element = skill.get("maxLevel");
		if (element == null) {
			return -1;
		}
		try {
			if (element.getAsJsonPrimitive().isNumber()) {
				return element.getAsInt();
			}
			String text = element.getAsString();
			if (text == null || text.isEmpty() || "unlimited".equalsIgnoreCase(text)) {
				return -1;
			}
			return Integer.parseInt(text);
		} catch (Exception exception) {
			return -1;
		}
	}

	private static String string(JsonObject object, String key, String fallback) {
		JsonElement element = object.get(key);
		return element == null || element.isJsonNull() ? fallback : element.getAsString();
	}

	private static int integer(JsonObject object, String key, int fallback) {
		JsonElement element = object.get(key);
		try {
			return element == null || element.isJsonNull() ? fallback : element.getAsInt();
		} catch (Exception exception) {
			return fallback;
		}
	}

	private static double decimal(JsonObject object, String key, double fallback) {
		JsonElement element = object.get(key);
		try {
			return element == null || element.isJsonNull() ? fallback : element.getAsDouble();
		} catch (Exception exception) {
			return fallback;
		}
	}

	private static ResourceLocation id(String value) {
		if (value == null || value.isEmpty()) {
			return null;
		}
		return ResourceLocation.tryParse(value);
	}

	/** Determines the draw order for the table; keyed by entry so duplicates stay distinct. */
	static List<SkillEntry> weightedShuffle(Map<SkillEntry, Integer> weights, int count,
			net.minecraft.util.RandomSource random) {
		Map<SkillEntry, Integer> remaining = new LinkedHashMap<>(weights);
		List<SkillEntry> result = new ArrayList<>();
		while (!remaining.isEmpty() && result.size() < count) {
			int total = 0;
			for (int weight : remaining.values()) {
				total += weight;
			}
			if (total <= 0) {
				break;
			}
			int pick = random.nextInt(total);
			SkillEntry chosen = null;
			for (Map.Entry<SkillEntry, Integer> entry : remaining.entrySet()) {
				pick -= entry.getValue();
				if (pick < 0) {
					chosen = entry.getKey();
					break;
				}
			}
			if (chosen == null) {
				break;
			}
			result.add(chosen);
			remaining.remove(chosen);
		}
		return result;
	}
}
