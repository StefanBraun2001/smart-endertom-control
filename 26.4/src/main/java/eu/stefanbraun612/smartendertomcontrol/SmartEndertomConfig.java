package eu.stefanbraun612.smartendertomcontrol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loads/holds the active tuning data (global or per-world - see docs/GUIDE.md). */
public final class SmartEndertomConfig {
	private static final Logger LOGGER = LoggerFactory.getLogger("smartendertomcontrol");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path GLOBAL_CONFIG_PATH =
			FabricLoader.getInstance().getConfigDir().resolve("smartendertomcontrol.json");
	private static final String PER_WORLD_SUBDIR = "smartendertomcontrol";
	private static final String PER_WORLD_FILE_NAME = "config.json";

	// Pre-A0.3 file locations, back when this mod was "Smart Phantom Control" -
	// the id/package rename means the new paths above are otherwise never
	// connected to these at all, so a one-time migration is done explicitly.
	private static final Path LEGACY_GLOBAL_CONFIG_PATH =
			FabricLoader.getInstance().getConfigDir().resolve("smartphantomcontrol.json");
	private static final String LEGACY_PER_WORLD_SUBDIR = "smartphantomcontrol";

	private static volatile Data active = Data.defaults();
	private static volatile Path activePath = GLOBAL_CONFIG_PATH;

	private SmartEndertomConfig() {
	}

	public static Data get() {
		return active;
	}

	/** The config file actually driving current behavior (global or per-world, whichever is active). */
	public static Path getActivePath() {
		return activePath;
	}

	public static synchronized void load(MinecraftServer server) {
		if (migrateLegacy(LEGACY_GLOBAL_CONFIG_PATH, GLOBAL_CONFIG_PATH)) {
			LOGGER.info("[SmartEndertomControl] Migrated old Smart Phantom Control config {} -> {}",
					LEGACY_GLOBAL_CONFIG_PATH, GLOBAL_CONFIG_PATH);
		}
		Data global = loadOrCreate(GLOBAL_CONFIG_PATH, Data::defaults).sanitized();

		if ("per_world".equalsIgnoreCase(global.configScope)) {
			Path worldConfigDir = server.getWorldPath(LevelResource.ROOT).resolve(PER_WORLD_SUBDIR);
			Path worldConfigPath = worldConfigDir.resolve(PER_WORLD_FILE_NAME);
			Path legacyWorldConfigDir = server.getWorldPath(LevelResource.ROOT).resolve(LEGACY_PER_WORLD_SUBDIR);
			Path legacyWorldConfigPath = legacyWorldConfigDir.resolve(PER_WORLD_FILE_NAME);
			try {
				if (!Files.exists(worldConfigPath)) {
					Files.createDirectories(worldConfigDir);
					if (migrateLegacy(legacyWorldConfigPath, worldConfigPath)) {
						LOGGER.info("[SmartEndertomControl] Migrated this world's old Smart Phantom Control "
								+ "config {} -> {}", legacyWorldConfigPath, worldConfigPath);
						try {
							Files.deleteIfExists(legacyWorldConfigDir);
						} catch (IOException ignored) {
							// Non-empty (e.g. other leftover files) - harmless to leave it behind.
						}
					} else {
						save(worldConfigPath, global.copyTuningOnly());
						LOGGER.info("[SmartEndertomControl] First run for this world under per-world scope - "
								+ "created {} as a copy of the global config", worldConfigPath);
					}
				}
				active = loadOrCreate(worldConfigPath, () -> global).sanitized();
				activePath = worldConfigPath;
				LOGGER.info("[SmartEndertomControl] Using PER-WORLD config: {} (thresholdTicks={}, tiers={})",
						worldConfigPath, active.thresholdTicks, active.tiers.size());
			} catch (IOException e) {
				LOGGER.error("[SmartEndertomControl] Failed to set up per-world config at {}, "
						+ "falling back to the global config for this session", worldConfigPath, e);
				active = global;
				activePath = GLOBAL_CONFIG_PATH;
			}
		} else {
			active = global;
			activePath = GLOBAL_CONFIG_PATH;
			LOGGER.info("[SmartEndertomControl] Using GLOBAL config: {} (thresholdTicks={}, tiers={})",
					GLOBAL_CONFIG_PATH, active.thresholdTicks, active.tiers.size());
		}
	}

	private static Data loadOrCreate(Path path, java.util.function.Supplier<Data> fallback) {
		try {
			if (!Files.exists(path)) {
				save(path, fallback.get());
			}
			Data result;
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				Data loaded = GSON.fromJson(reader, Data.class);
				result = loaded != null ? loaded.sanitized() : fallback.get().sanitized();
			}
			// Always write the sanitized/current-shape result back out - sanitized()
			// can migrate an old field shape (e.g. problematicBlock -> holdableBlocks)
			// in memory, and without this the file on disk would silently keep
			// showing the old shape forever even though runtime behavior is correct.
			save(path, result);
			return result;
		} catch (IOException e) {
			LOGGER.error("[SmartEndertomControl] Failed to load {}, falling back to defaults", path, e);
			return fallback.get().sanitized();
		}
	}

	private static void save(Path path, Data value) throws IOException {
		try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
			GSON.toJson(value, writer);
		}
	}

	/**
	 * One-time upgrade path from this mod's pre-rename ("Smart Phantom
	 * Control") config file: if newPath doesn't exist yet but legacyPath does,
	 * reads legacyPath (any new A0.3+ fields simply take their Java-side
	 * defaults, same as any other old config file), writes it out at newPath,
	 * and deletes legacyPath. No-op (returns false) once newPath exists, so
	 * this only ever runs once per global/per-world file.
	 */
	private static boolean migrateLegacy(Path legacyPath, Path newPath) {
		if (Files.exists(newPath) || !Files.exists(legacyPath)) {
			return false;
		}
		try {
			Data migrated;
			try (Reader reader = Files.newBufferedReader(legacyPath, StandardCharsets.UTF_8)) {
				Data loaded = GSON.fromJson(reader, Data.class);
				migrated = (loaded != null ? loaded : Data.defaults()).sanitized();
			}
			save(newPath, migrated);
			Files.delete(legacyPath);
			return true;
		} catch (IOException e) {
			LOGGER.error("[SmartEndertomControl] Failed to migrate legacy config {}, "
					+ "leaving it in place and starting fresh at {}", legacyPath, newPath, e);
			return false;
		}
	}

	public static final class Data {
		/** "global" or "per_world" - see docs/GUIDE.md. */
		public String configScope = "global";
		public int thresholdTicks = 72000;
		public List<NightTier> tiers = defaultTiers();
		/** Log every insomnia roll to the server console. Off by default. */
		public boolean logToConsole = false;
		/** Log every insomnia roll to the affected player's chat. Off by default. */
		public boolean logToChat = false;
		/** Master switch for the two fields below - see docs/GUIDE.md. */
		public boolean neutralUntilEligible = false;
		/** Only matters if neutralUntilEligible=true - see docs/GUIDE.md. */
		public boolean dropTargetOnceIneligible = false;
		/** Only matters if neutralUntilEligible=true - see docs/GUIDE.md. */
		public boolean retaliateWhenAttacked = false;
		/** Master switch for maxGroupSizeC - see docs/GUIDE.md. */
		public boolean useCustomGroupSize = false;
		/** Only matters if useCustomGroupSize=true - flat group-size cap, replacing tiers/vanilla. */
		public int maxGroupSizeC = 3;
		/** Master switch for successCeiling - see docs/GUIDE.md. */
		public boolean useSuccessCeiling = false;
		/** Only matters if useSuccessCeiling=true - hard cap on spawn chance regardless of night/tier. */
		public double successCeiling = 0.5;

		/** Master switch for all Enderman block-griefing tuning below - see docs/GUIDE.md. */
		public boolean endermanBlockChange = false;
		/** Chance an Enderman picks up a carriable block, rolled every 2 ticks (goal check). Vanilla: 0.1 (1 in 20 per tick). Default is 5x rarer than vanilla. */
		public double endermanPickupChance = 0.02;
		/** Chance a block-carrying Enderman places its block, rolled every 2 ticks (goal check). Vanilla: 0.001 (1 in 2000 per tick). Default is 10x vanilla. */
		public double endermanPlaceChance = 0.01;
		/**
		 * Vanilla deletes a carried plant the Enderman tries to put down on ground it cannot survive on
		 * (the block turns to air and the Enderman's hands are emptied). While true (and endermanBlockChange
		 * is on), the Enderman keeps the block until it finds a valid spot.
		 */
		public boolean endermanKeepUnplaceableBlocks = true;
		/** Master switch for the second, per-block pickup roll below - see docs/GUIDE.md. */
		public boolean gateProblematicBlocks = false;
		/** Fallback chance used by any problematic=true entry below that doesn't set its own chance. */
		public double problematicBlockChance = 0.4;
		/**
		 * The full list of blocks an Enderman is allowed to pick up - replaces
		 * vanilla's ENDERMAN_HOLDABLE tag entirely while endermanBlockChange=true.
		 * Defaults to every vanilla-holdable block; add/remove entries freely.
		 * See docs/GUIDE.md.
		 */
		public List<HoldableBlockEntry> holdableBlocks = defaultHoldableBlocks();

		/**
		 * Pre-A0.4 field (was a flat list of "problematic" block IDs, gated by a
		 * single shared problematicBlockChance). Migrated into holdableBlocks'
		 * per-entry "problematic" flags in sanitized() below and never written
		 * back out - absent from any config saved by A0.4+.
		 */
		private List<String> problematicBlock;

		/** Master switch for the XP orb collection tuning below - see docs/GUIDE.md. */
		public boolean modifyXpOrbCollection = false;
		/**
		 * XP orb pickups per second. Vanilla Java is 10 (one orb or orb stack per
		 * 2 ticks); 20 is the most the tick rate allows with a pause, -1 = no
		 * limit, every orb in reach is collected at once, like Bedrock - see
		 * docs/GUIDE.md.
		 */
		public int xpOrbCollectionRate = 10;

		/** Husks drop 0-2 extra sand, +1 per Looting level of the killer's weapon - see docs/GUIDE.md. */
		public boolean huskDropsSand = false;
		/** Parched drop 0-2 extra sand, +1 per Looting level of the killer's weapon - see docs/GUIDE.md. */
		public boolean parchedDropsSand = false;

		/** Master switch for all Creeper explosion block-recovery tuning below - see docs/GUIDE.md. */

		public boolean creeperBlockRecovery = false;
		/**
		 * Whether the lists below also apply to a charged (powered) Creeper's
		 * explosion. Defaults to true; set false to let charged Creepers keep
		 * their full, unrecoverable vanilla crater - see docs/GUIDE.md.
		 */
		public boolean creeperRecoveryAppliesToCharged = true;
		/**
		 * Blocks that always drop their normal item when a Creeper explosion
		 * destroys them, bypassing vanilla's distance-based explosion decay.
		 * Block ID (e.g. "minecraft:farmland") or "#"-prefixed tag.
		 */
		public List<String> creeperAlwaysDrop = defaultCreeperAlwaysDrop();
		/**
		 * Blocks that drop as themselves (as if Silk Touch mined) when a Creeper
		 * explosion destroys them. Takes precedence over creeperAlwaysDrop if a
		 * block is in both lists. Block ID or "#"-prefixed tag.
		 */
		public List<String> creeperSilkTouchDrop = defaultCreeperSilkTouchDrop();

		// Parsed once per load/reload in sanitized() instead of re-parsing the
		// raw strings above on every single exploded block - never serialized.
		private transient Set<ResourceKey<Block>> creeperAlwaysDropBlocks = new HashSet<>();
		private transient Set<TagKey<Block>> creeperAlwaysDropTags = new HashSet<>();
		private transient Set<ResourceKey<Block>> creeperSilkTouchDropBlocks = new HashSet<>();
		private transient Set<TagKey<Block>> creeperSilkTouchDropTags = new HashSet<>();

		private static Data defaults() {
			return new Data();
		}

		private static List<HoldableBlockEntry> defaultHoldableBlocks() {
			java.util.Set<String> problematicByDefault = new java.util.HashSet<>(java.util.Arrays.asList(
					"minecraft:cactus", "minecraft:crimson_roots", "minecraft:warped_roots",
					"minecraft:red_mushroom", "minecraft:brown_mushroom",
					"minecraft:crimson_fungus", "minecraft:warped_fungus"));
			// Every block vanilla's own ENDERMAN_HOLDABLE tag (and the tags it
			// references) resolves to in 26.2 - see docs/GUIDE.md for how this
			// was pulled from the vanilla data.
			String[] vanillaHoldable = {
					"minecraft:dandelion", "minecraft:open_eyeblossom", "minecraft:poppy", "minecraft:blue_orchid",
					"minecraft:allium", "minecraft:azure_bluet", "minecraft:red_tulip", "minecraft:orange_tulip",
					"minecraft:white_tulip", "minecraft:pink_tulip", "minecraft:oxeye_daisy", "minecraft:cornflower",
					"minecraft:lily_of_the_valley", "minecraft:wither_rose", "minecraft:torchflower",
					"minecraft:closed_eyeblossom", "minecraft:golden_dandelion",
					"minecraft:dirt", "minecraft:coarse_dirt", "minecraft:rooted_dirt",
					"minecraft:mud", "minecraft:muddy_mangrove_roots",
					"minecraft:moss_block", "minecraft:pale_moss_block",
					"minecraft:grass_block", "minecraft:podzol", "minecraft:mycelium",
					"minecraft:sand", "minecraft:red_sand", "minecraft:gravel",
					"minecraft:brown_mushroom", "minecraft:red_mushroom",
					"minecraft:tnt", "minecraft:cactus", "minecraft:clay",
					"minecraft:pumpkin", "minecraft:carved_pumpkin", "minecraft:melon",
					"minecraft:crimson_fungus", "minecraft:crimson_nylium", "minecraft:crimson_roots",
					"minecraft:warped_fungus", "minecraft:warped_nylium", "minecraft:warped_roots",
					"minecraft:cactus_flower",
			};
			List<HoldableBlockEntry> entries = new ArrayList<>();
			for (String block : vanillaHoldable) {
				entries.add(new HoldableBlockEntry(block, problematicByDefault.contains(block)));
			}
			return entries;
		}

		private static List<String> defaultCreeperAlwaysDrop() {
			// Neither has an obtainable item form of its own; their normal drop is dirt.
			List<String> list = new ArrayList<>();
			list.add("minecraft:dirt_path");
			list.add("minecraft:farmland");
			return list;
		}

		private static List<String> defaultCreeperSilkTouchDrop() {
			// The vanilla #minecraft:dirt tag only covers dirt/coarse dirt/rooted
			// dirt, so podzol/grass_block/mycelium need listing explicitly.
			List<String> list = new ArrayList<>();
			list.add("#minecraft:dirt");
			list.add("minecraft:podzol");
			list.add("minecraft:grass_block");
			list.add("minecraft:mycelium");
			list.add("minecraft:stone");
			list.add("minecraft:andesite");
			list.add("minecraft:diorite");
			list.add("minecraft:granite");
			return list;
		}

		private static List<NightTier> defaultTiers() {
			List<NightTier> tiers = new ArrayList<>();
			tiers.add(new NightTier(0.10, 1));
			tiers.add(new NightTier(0.30, 2));
			tiers.add(new NightTier(0.40, 2));
			tiers.add(new NightTier(0.50, 3));
			return tiers;
		}

		private Data copyTuningOnly() {
			Data copy = new Data();
			copy.thresholdTicks = this.thresholdTicks;
			copy.tiers = new ArrayList<>(this.tiers);
			copy.logToConsole = this.logToConsole;
			copy.logToChat = this.logToChat;
			copy.neutralUntilEligible = this.neutralUntilEligible;
			copy.dropTargetOnceIneligible = this.dropTargetOnceIneligible;
			copy.retaliateWhenAttacked = this.retaliateWhenAttacked;
			copy.useCustomGroupSize = this.useCustomGroupSize;
			copy.maxGroupSizeC = this.maxGroupSizeC;
			copy.useSuccessCeiling = this.useSuccessCeiling;
			copy.successCeiling = this.successCeiling;
			copy.endermanBlockChange = this.endermanBlockChange;
			copy.endermanPickupChance = this.endermanPickupChance;
			copy.endermanPlaceChance = this.endermanPlaceChance;
			copy.endermanKeepUnplaceableBlocks = this.endermanKeepUnplaceableBlocks;
			copy.gateProblematicBlocks = this.gateProblematicBlocks;
			copy.problematicBlockChance = this.problematicBlockChance;
			copy.holdableBlocks = new ArrayList<>(this.holdableBlocks);
			copy.modifyXpOrbCollection = this.modifyXpOrbCollection;
			copy.xpOrbCollectionRate = this.xpOrbCollectionRate;
			copy.huskDropsSand = this.huskDropsSand;
			copy.parchedDropsSand = this.parchedDropsSand;
			copy.creeperBlockRecovery = this.creeperBlockRecovery;
			copy.creeperRecoveryAppliesToCharged = this.creeperRecoveryAppliesToCharged;
			copy.creeperAlwaysDrop = new ArrayList<>(this.creeperAlwaysDrop);
			copy.creeperSilkTouchDrop = new ArrayList<>(this.creeperSilkTouchDrop);
			return copy;
		}

		Data sanitized() {
			if (thresholdTicks < 1) {
				thresholdTicks = 1;
			}
			if (tiers == null) {
				tiers = new ArrayList<>();
			}
			if (configScope == null
					|| (!configScope.equalsIgnoreCase("global") && !configScope.equalsIgnoreCase("per_world"))) {
				LOGGER.warn("[SmartEndertomControl] Invalid configScope '{}', falling back to 'global'", configScope);
				configScope = "global";
			}
			if (maxGroupSizeC < 1) {
				maxGroupSizeC = 1;
			}
			successCeiling = clamp01(successCeiling);
			endermanPickupChance = clamp01(endermanPickupChance);
			endermanPlaceChance = clamp01(endermanPlaceChance);
			problematicBlockChance = clamp01(problematicBlockChance);
			if (holdableBlocks == null) {
				holdableBlocks = defaultHoldableBlocks();
			}
			for (HoldableBlockEntry entry : holdableBlocks) {
				if (entry.chance >= 0) {
					entry.chance = clamp01(entry.chance);
				}
			}
			// Pre-A0.4 config: fold the old flat problematicBlock list into the
			// per-entry flags above (holdableBlocks itself already sat at its
			// full vanilla-matching default, since old files don't have that key
			// at all), then drop the legacy field so it's never written back out.
			if (problematicBlock != null) {
				java.util.Set<String> legacyProblematic = new java.util.HashSet<>(problematicBlock);
				for (HoldableBlockEntry entry : holdableBlocks) {
					entry.problematic = legacyProblematic.contains(entry.block);
				}
				problematicBlock = null;
			}
			if (xpOrbCollectionRate == 0 || xpOrbCollectionRate < -1) {
				xpOrbCollectionRate = xpOrbCollectionRate == 0 ? 1 : -1;
			}
			xpOrbCollectionRate = Math.min(xpOrbCollectionRate, 20);
			if (creeperAlwaysDrop == null) {
				creeperAlwaysDrop = new ArrayList<>();
			}
			if (creeperSilkTouchDrop == null) {
				creeperSilkTouchDrop = new ArrayList<>();
			}
			creeperAlwaysDropBlocks = new HashSet<>();
			creeperAlwaysDropTags = new HashSet<>();
			parseBlockEntries(creeperAlwaysDrop, creeperAlwaysDropBlocks, creeperAlwaysDropTags);
			creeperSilkTouchDropBlocks = new HashSet<>();
			creeperSilkTouchDropTags = new HashSet<>();
			parseBlockEntries(creeperSilkTouchDrop, creeperSilkTouchDropBlocks, creeperSilkTouchDropTags);
			return this;
		}

		private void parseBlockEntries(List<String> raw, Set<ResourceKey<Block>> blocks, Set<TagKey<Block>> tags) {
			for (String entry : raw) {
				if (entry == null || entry.isEmpty()) {
					continue;
				}
				try {
					if (entry.startsWith("#")) {
						Identifier id = Identifier.tryParse(entry.substring(1));
						if (id != null) {
							tags.add(TagKey.create(Registries.BLOCK, id));
						}
					} else {
						Identifier id = Identifier.tryParse(entry);
						if (id != null) {
							blocks.add(ResourceKey.create(Registries.BLOCK, id));
						}
					}
				} catch (RuntimeException e) {
					LOGGER.warn("[SmartEndertomControl] Ignoring invalid block entry '{}'", entry);
				}
			}
		}

		/** Which drop treatment applies to this block under a Creeper explosion - see docs/GUIDE.md. */
		public CreeperDropMode creeperModeFor(BlockState state) {
			if (matchesCreeperSet(state, creeperSilkTouchDropBlocks, creeperSilkTouchDropTags)) {
				return CreeperDropMode.SILK_TOUCH;
			}
			if (matchesCreeperSet(state, creeperAlwaysDropBlocks, creeperAlwaysDropTags)) {
				return CreeperDropMode.ALWAYS_DROP;
			}
			return CreeperDropMode.VANILLA;
		}

		private static boolean matchesCreeperSet(BlockState state, Set<ResourceKey<Block>> blocks, Set<TagKey<Block>> tags) {
			for (ResourceKey<Block> key : blocks) {
				if (state.is(key)) {
					return true;
				}
			}
			for (TagKey<Block> tag : tags) {
				if (state.is(tag)) {
					return true;
				}
			}
			return false;
		}

		private static double clamp01(double value) {
			if (value < 0) {
				return 0;
			}
			if (value > 1) {
				return 1;
			}
			return value;
		}

		/** Null if the given block ID isn't present in holdableBlocks. */
		public HoldableBlockEntry findHoldableBlock(String blockId) {
			for (HoldableBlockEntry entry : holdableBlocks) {
				if (entry.block.equals(blockId)) {
					return entry;
				}
			}
			return null;
		}
	}

	public static final class HoldableBlockEntry {
		/** Block ID, e.g. "minecraft:cactus". */
		public String block;
		/** Subject to the second, harder pickup roll below when gateProblematicBlocks=true. */
		public boolean problematic = false;
		/** Per-entry override for problematicBlockChance. -1 (default) = use the shared fallback value. */
		public double chance = -1;

		public HoldableBlockEntry() {
		}

		public HoldableBlockEntry(String block, boolean problematic) {
			this.block = block;
			this.problematic = problematic;
		}
	}

	public enum CreeperDropMode {
		VANILLA,
		ALWAYS_DROP,
		SILK_TOUCH
	}

	public static final class NightTier {
		/** Max spawn-chance for this night. -1 = uncapped. */
		public double chanceCap = -1;
		/** Max group size for this night. -1 = vanilla difficulty-based. */
		public int maxGroupSize = -1;

		public NightTier() {
		}

		public NightTier(double chanceCap, int maxGroupSize) {
			this.chanceCap = chanceCap;
			this.maxGroupSize = maxGroupSize;
		}
	}
}
