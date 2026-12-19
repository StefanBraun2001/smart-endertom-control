# Smart Endertom Control - Detailed Guide

Full field-by-field reference. See the [repo README](../README.md) for a
quick overview, install steps, and the default preset table.

## What it does

Vanilla spawns a Phantom above a player once their "time since last rest"
stat passes 72,000 ticks (3 in-game days), with a chance that climbs the
longer they go without sleeping, and a group size of 1-4 depending on
difficulty. This mod keeps every other vanilla gate identical (the
`spawn_phantoms` gamerule, sky-darken check, sky-access check, local
difficulty roll, spawn-placement validity) and replaces only:

- **The eligibility threshold** - how many ticks of "no sleep" are required
  before Phantoms can spawn at all (vanilla: 72,000 = night 3).
- **The spawn-chance cap** for each of the first few eligible nights.
- **The max group size** for each of the first few eligible nights.

Once you've gone past the last night you've configured, spawning falls back
to fully vanilla behavior (uncapped chance, 1-4 group size by difficulty).

Optionally, it can also change **who a spawned Phantom is willing to
attack** - vanilla Phantoms target any nearby player regardless of that
player's own insomnia state; see "Neutral targeting" below for the opt-in
fix (off by default, so this is a pure add-on, not a default behavior
change).

Separately, and completely independently of all of the above, this mod can
also tune **Enderman block-griefing** - how often an Enderman picks up a
block and how often it puts one back down, plus a second, harder roll for
a configurable list of "problematic" blocks it'll otherwise struggle to
find a spot to place (cactus and the like). See "Enderman tuning" below.
Off by default, same as everything else.

Separately again, this mod can also make **Creeper explosions reliably
recoverable** for configured blocks - guaranteeing either the block's
normal drop or the block itself (as if Silk Touch mined), instead of
vanilla's distance-based chance of dropping nothing at all. See "Creeper
explosion block recovery" below. Off by default, same as everything else.

## Master switch

The `spawn_phantoms` gamerule (`/gamerule spawn_phantoms true|false`) is
still the master on/off switch, exactly like vanilla. If it's `false`,
nothing in this mod runs either - Phantoms just don't spawn.

## Upgrading from Smart Phantom Control (pre-A0.3)

This mod was renamed from "Smart Phantom Control" at A0.3, along with its
mod id, config filename, and per-world subfolder (`smartphantomcontrol` →
`smartendertomcontrol` throughout). On first load after upgrading, if the
new config file doesn't exist yet but an old `smartphantomcontrol.json` (or
a world's old `smartphantomcontrol/config.json`) does, it's automatically
read, saved out under the new name/location with all your old values
intact (new A0.3+ fields simply take their defaults, same as any other
old config file), and the old file is deleted. This runs once per
global/per-world file and does nothing once the new file already exists.

## Upgrading from the old problematicBlock list (pre-A0.4)

A0.4 replaced the flat `problematicBlock` string array with the
`holdableBlocks` list described in "Enderman tuning" below. Any config
file that still has the old `problematicBlock` field (and no
`holdableBlocks` field yet) is migrated automatically on load: the new
`holdableBlocks` list starts at its full default (every vanilla-holdable
block), then whichever blocks were in your old `problematicBlock` array
get `problematic: true` set on their matching entry - none of them get a
per-entry `chance`, so they all keep using the shared
`problematicBlockChance` exactly as before. The old field is then dropped
and won't reappear the next time the file is saved.

## Global vs. per-world config

`config/smartendertomcontrol.json` (the **global file**) always exists and
is always read first. Its `configScope` field decides where the *active*
tuning values actually come from:

- **`"global"`** (default): this same global file's `thresholdTicks`/
  `tiers`/`logToConsole`/`logToChat` fields are used directly, for every world/server
  that loads this mod.
- **`"per_world"`**: instead, `<world save folder>/smartendertomcontrol/config.json`
  is used. The first time a given world is loaded while this scope is
  active, that per-world file is created as a copy of whatever the global
  file's tuning values are *at that moment* - after that, editing the
  global file's tuning fields has no further effect on that world; you
  edit the per-world file directly instead.

Switching `configScope` back to `"global"` later does **not** delete or
overwrite an existing per-world file - it's simply ignored while scope is
`"global"`, so switching back to `"per_world"` afterward resumes that
world's file exactly where it was left.

Each world gets its own per-world file independently - opening a second
world under `"per_world"` scope creates *its own* copy, seeded from the
global file's values at the time *that* world is first loaded (which may
differ from what the first world was seeded with, if you'd edited the
global file in between).

## Config file

Global file, created with defaults on first run:

```json
{
  "configScope": "global",
  "thresholdTicks": 72000,
  "tiers": [
    { "chanceCap": 0.1, "maxGroupSize": 1 },
    { "chanceCap": 0.3, "maxGroupSize": 2 },
    { "chanceCap": 0.4, "maxGroupSize": 2 },
    { "chanceCap": 0.5, "maxGroupSize": 3 }
  ],
  "logToConsole": false,
  "logToChat": false,
  "neutralUntilEligible": false,
  "dropTargetOnceIneligible": false,
  "retaliateWhenAttacked": false,
  "useCustomGroupSize": false,
  "maxGroupSizeC": 3,
  "useSuccessCeiling": false,
  "successCeiling": 0.5,
  "endermanBlockChange": false,
  "endermanPickupChance": 0.02,
  "endermanPlaceChance": 0.01,
  "endermanKeepUnplaceableBlocks": true,
  "gateProblematicBlocks": false,
  "problematicBlockChance": 0.4,
  "holdableBlocks": [
    { "block": "minecraft:dirt", "problematic": false, "chance": -1 },
    { "block": "minecraft:cactus", "problematic": true, "chance": -1 },
    { "block": "minecraft:sand", "problematic": false, "chance": -1 }
  ],
  "modifyXpOrbCollection": false,
  "xpOrbCollectionRate": 10,
  "huskDropsSand": false,
  "parchedDropsSand": false,
  "creeperBlockRecovery": false,
  "creeperRecoveryAppliesToCharged": true,
  "creeperAlwaysDrop": [
    "minecraft:dirt_path",
    "minecraft:farmland"
  ],
  "creeperSilkTouchDrop": [
    "#minecraft:dirt",
    "minecraft:podzol",
    "minecraft:grass_block",
    "minecraft:mycelium",
    "minecraft:stone",
    "minecraft:andesite",
    "minecraft:diorite",
    "minecraft:granite"
  ]
}
```

(`holdableBlocks` actually ships with all ~45 vanilla-holdable blocks by
default, not just the 3 shown above - trimmed here for readability. See
"Enderman tuning" below for the full default list and what each field
does.)

- **`configScope`** (default `"global"`): `"global"` or `"per_world"` -
  see "Global vs. per-world config" above. Only meaningful in the global
  file; ignored if present in a per-world file.
- **`logToConsole`** / **`logToChat`** (both default `false`): testing aids,
  independent of each other. On every insomnia roll, each one that's `true`
  writes a line with the threshold, current night number, vanilla chance,
  the tier's cap, whether the cap actually applied, the final chance, the
  roll result, and - if the roll succeeded - the group size rolled and
  whether it was capped:
  - `logToConsole` writes it to the server log.
  - `logToChat` sends the same line as an in-game chat message to the
    affected player.
  Both off by default since they'll spam their respective output at the
  mod's normal 1-2 minute spawn-attempt cadence per player once enabled -
  turn on whichever channel you actually want while tuning, then back off.
- **`neutralUntilEligible`** / **`dropTargetOnceIneligible`** /
  **`retaliateWhenAttacked`** (all default `false`): see "Neutral
  targeting" below.
- **`useCustomGroupSize`** / **`maxGroupSizeC`** / **`useSuccessCeiling`** /
  **`successCeiling`** (all default `false`/`3`/`false`/`0.5`): flat
  overrides on top of the tier system - see "Flat overrides" below.
- **`endermanBlockChange`**, `endermanPickupChance`/`endermanPlaceChance`,
  `endermanKeepUnplaceableBlocks`, `gateProblematicBlocks`/`problematicBlockChance`, and `holdableBlocks`
  (all default `false`/vanilla-matching values): Enderman block-griefing
  tuning, entirely independent of everything Phantom-related above - see
  "Enderman tuning" below.
- **`huskDropsSand`** / **`parchedDropsSand`** (both default `false`):
  extra sand drop, independent of everything else - see "Sand drops" below.
- **`creeperBlockRecovery`**, `creeperRecoveryAppliesToCharged`,
  `creeperAlwaysDrop`, and `creeperSilkTouchDrop` (default `false`/`true`
  and the two lists shown above): Creeper explosion block recovery,
  independent of both the Phantom and
  Enderman tuning above - see "Creeper explosion block recovery" below.

### Neutral targeting

By default, vanilla Phantoms don't care whose insomnia caused them to
spawn - once spawned, they'll happily attack *any* nearby player, even one
who sleeps every night. `neutralUntilEligible` fixes that:

- **`neutralUntilEligible`** (default `false`) - the master switch for
  this feature. When `false`, all Phantom targeting is 100% unmodified
  vanilla and the two fields below are inert no matter what they're set
  to. When `true`, a Phantom will only pick a player as a target if that
  specific player has themselves crossed the configured `thresholdTicks` -
  players who've been sleeping fine are simply invisible to its targeting
  scan.
- **`dropTargetOnceIneligible`** (default `false`, only meaningful when
  `neutralUntilEligible` is `true`) - what happens if a Phantom is
  mid-fight against an eligible player who then sleeps (resetting their
  `timeSinceRest`)? `false` = it keeps fighting until the fight naturally
  ends (target acquisition is a one-time check). `true` = it re-checks
  eligibility every tick and disengages the instant the target becomes
  ineligible.
- **`retaliateWhenAttacked`** (default `false`, only meaningful when
  `neutralUntilEligible` is `true`) - vanilla Phantoms have **no
  hit-triggered retaliation at all** (unlike most hostile mobs, they have
  no `HurtByTargetGoal` equivalent registered), so hitting one that isn't
  already targeting you normally does nothing. With this on, a Phantom
  that gets hit by an otherwise-ineligible player and doesn't currently
  have a target will fight back - so "neutral" means defensive-neutral,
  not "consequence-free punching bag." Only applies to Phantoms spawned
  *after* this is turned on - goal registration happens once, when the
  Phantom is created, so already-spawned Phantoms won't retroactively
  pick it up.

If you turn on both `dropTargetOnceIneligible` and `retaliateWhenAttacked`
together: a Phantom that's actively retaliating against the specific
player who hit it is exempted from the ineligibility drop-check, so
retaliation doesn't immediately cancel itself out one tick after starting.
Any *other*, opportunistically-scanned target is still dropped normally if
they become ineligible.

**Old config files keep working as-is.** These three fields (and any
future ones) simply take their Java-side default (`false`) when absent
from an existing JSON file, so upgrading the mod without touching your
config reproduces exactly the same, unmodified vanilla-adjacent behavior
you already had - nothing about existing setups changes unless you
explicitly opt in.

### Flat overrides

Two independent, off-by-default overrides that sit on top of (and, when
enabled, replace) the tier table:

- **`useCustomGroupSize`** (default `false`) - when `true`, every
  successful spawn roll uses a flat group size cap instead of the current
  night's tier (or vanilla's difficulty-based range once past your tiers):
  **`maxGroupSizeC`** (default `3`) is the max, uniformly rolled between 1
  and this number. Can be set lower than vanilla ever produces (e.g. `1`,
  always a single Phantom) or higher (e.g. `6`, bigger swarms than vanilla
  allows on any difficulty).
- **`useSuccessCeiling`** (default `false`) - when `true`, **`successCeiling`**
  (default `0.5`, a fraction like the tiers' `chanceCap`) becomes a hard cap
  applied on top of whatever chance the threshold/tier math already
  produced: `finalChance = min(tierChance, successCeiling)`. Unlike a
  tier's own `chanceCap`, this keeps applying even once you're past your
  last configured tier and would otherwise fall back to vanilla's
  uncapped, ever-climbing chance - so it's the way to put a permanent
  ceiling on spawn chance regardless of how many nights someone goes
  without sleeping.

Both are independent of each other and of the tier list - you can use
either, both, or neither alongside the tiers.

## Enderman tuning

Vanilla Endermen roll, every 2 ticks (that is how often mob goals are
checked), whether they want to pick up a nearby carriable block (chance
`1/10` per roll when eligible, gated behind the `mobGriefing` gamerule)
and, if already carrying one, whether they want to place it back down
(chance `1/1000` per roll). Per tick that works out to `1/20` and
`1/2000`. This mod can replace both rolls with
configured values, and add a second, independent roll specifically for
blocks flagged "problematic" - ones that generate in few places, so an
Enderman that grabs one is unlikely to find anywhere sensible to put it
back, and effectively steals it.

- **`endermanBlockChange`** (default `false`) - master switch. While
  `false`, Enderman pickup/place behavior is 100% unmodified vanilla,
  including which blocks it's willing to pick up (vanilla's own
  `ENDERMAN_HOLDABLE` block tag) - every field below is inert.
- **`endermanPickupChance`** (default `0.02`, 5× rarer than vanilla's `0.1`) -
  chance per roll (every 2 ticks) that an eligible Enderman "wants to pick
  up a block". Lower this to make Endermen grab blocks less often; raise
  it (up to `1.0`) to make them grab more eagerly.
- **`endermanPlaceChance`** (default `0.01`, 10× vanilla's `0.001`) - same
  idea for placing back down a block it's already carrying, so by default
  Endermen put their block down about ten times sooner than in vanilla.
- **`endermanKeepUnplaceableBlocks`** (default `true`) - vanilla quirk fix.
  In vanilla, when an Enderman tries to put a plant (flower, mushroom,
  fungus, root, ...) down on ground it cannot survive on, the plant is
  silently **deleted** and the Enderman's hands are emptied. This is not
  caused by this mod (the same code is in vanilla 26.1.2 to 26.4) and may
  well be unintended, but it rarely shows in vanilla because Endermen put
  blocks down so seldom; with `endermanPlaceChance` raised it is easy to
  notice. With this on,
  the Enderman keeps the plant and tries another spot later. Only active
  while `endermanBlockChange` is `true`; set to `false` for exact vanilla
  behavior. Existing config files without this field get `true`.
- **`holdableBlocks`** - the full list of blocks an Enderman is willing to
  pick up **while `endermanBlockChange=true`**. This *replaces* vanilla's
  `ENDERMAN_HOLDABLE` tag entirely rather than layering on top of it -
  ships pre-populated with every block vanilla's own tag resolves to in
  26.2 (~45 blocks: dirt/coarse dirt/rooted dirt, grass block/podzol/
  mycelium, sand, red sand, gravel, clay, mud/muddy mangrove roots, moss
  blocks, TNT, pumpkin/carved pumpkin/melon, cactus/cactus flower,
  crimson/warped fungus/nylium/roots, both mushrooms, and every small
  flower), each with its own `problematic` flag and `chance` override:
  ```json
  { "block": "minecraft:cactus", "problematic": true, "chance": -1 }
  ```
  - **`block`**: the block ID.
  - **`problematic`** (default `false`, `true` for the 5 blocks below) -
    whether this entry is subject to the extra roll described below.
  - **`chance`** (default `-1`) - per-entry override for the roll's
    probability. `-1` means "use the shared `problematicBlockChance`
    below"; set a value between `0` and `1` to give this specific block
    its own rate instead (e.g. make TNT rarer to grab than cactus without
    changing the shared default).

  Add a block to make Endermen able to grab it even though vanilla
  wouldn't; delete a vanilla entry to stop them from grabbing it even
  though vanilla would. Because this list is authoritative rather than
  filtering on top of the real tag, a datapack or another mod that adds
  entries to `ENDERMAN_HOLDABLE` directly will **not** be picked up
  automatically once `endermanBlockChange=true` - add such blocks to
  `holdableBlocks` yourself if you want them respected too.
- **`gateProblematicBlocks`** (default `false`) - master switch for
  whether `problematic`-flagged entries actually get the extra roll.
  While `false`, every listed block (problematic-flagged or not) picks up
  at the plain `endermanPickupChance` rate. Only meaningful while
  `endermanBlockChange` is also `true`.
- **`problematicBlockChance`** (default `0.4`, i.e. 40%) - the shared
  fallback probability used by any `problematic: true` entry that doesn't
  set its own `chance`. When `gateProblematicBlocks=true` and a rolled
  candidate is problematic, it additionally has to pass this roll
  (independent of `endermanPickupChance`) or the pickup is cancelled and
  the block stays put.

Because the pickup roll and the problematic roll are independent, a
problematic block using the shared 40% default is roughly 2.5× less
likely per roll to be grabbed than a normal one, on top of whatever
`endermanPickupChance` you've set.

**Defaults out of the box**: Cactus, Crimson Roots, Warped Roots, Crimson
Fungus, Warped Fungus, Red Mushroom, and Brown Mushroom start
`problematic: true`; every other entry starts `false`.

## Creeper explosion block recovery

Vanilla explosions roll a distance-based chance of dropping *nothing* for
each block they destroy (the further from the blast center, the more
likely a block just vanishes) - this mod can guarantee a drop instead, for
specific blocks, specifically when a **Creeper** caused the explosion
(TNT and other explosions are always left untouched).

- **`creeperBlockRecovery`** (default `false`) - master switch. While
  `false`, Creeper explosions are 100% unmodified vanilla and everything
  below is inert.
- **`creeperRecoveryAppliesToCharged`** (default `true`) - whether the two
  lists below also apply to a **charged** (lightning-struck) Creeper's
  explosion. Charged Creepers are rare in normal play and produce a much
  bigger crater than a regular one; set this `false` if you want those
  larger holes to stay a real, unrecoverable resource sink while still
  smoothing over everyday accidental Creeper kills. Only meaningful while
  `creeperBlockRecovery` is also `true`; a charged Creeper is still
  detected as the same `Creeper` entity either way; only its explosion
  radius changes (vanilla doubles it).
- **`creeperAlwaysDrop`** (default: Dirt Path, Farmland) - blocks that
  always drop their **normal** item when a Creeper destroys them, with
  explosion decay bypassed. This is the same drop you'd get from mining
  the block normally without Silk Touch - e.g. stone still drops
  cobblestone, dirt path/farmland still drop dirt, just guaranteed instead
  of a decay-chance roll.
- **`creeperSilkTouchDrop`** (default: Dirt tag, Podzol, Grass Block,
  Mycelium, Stone, Andesite, Diorite, Granite) - blocks that drop **as
  themselves** (as if mined with Silk Touch) when a Creeper destroys them.
  Takes precedence over `creeperAlwaysDrop` if a block is in both lists.
  The vanilla `#minecraft:dirt` tag only covers dirt/coarse dirt/rooted
  dirt, which is why podzol/grass block/mycelium are listed explicitly
  alongside it.

Each entry in either list is a block ID (`"minecraft:stone"`) or a
`#`-prefixed block tag (`"#minecraft:dirt"`). A block not listed in either
array keeps vanilla's own explosion-drop behavior (decay chance and all).

**How it works under the hood**: this replaces the loot-generation part of
`onExplosionHit` (the vanilla method every block's explosion destruction
runs through) with a faithful reimplementation of the same vanilla
logic, deliberately never setting the loot context value that feeds the
decay roll - so the block's own loot table is asked for its drops exactly
as usual, just without the chance of getting nothing back. For
`creeperSilkTouchDrop`, that "ask the loot table" step uses a throwaway,
never-visible Silk Touch-enchanted pickaxe purely to satisfy the loot
table's own silk-touch condition (the same condition a real Silk Touch
pickaxe would satisfy) - this is what makes stone recover as stone instead
of cobblestone, and keeps working correctly for any future block you add
to the list, including ones with more complex loot tables (e.g. block
entity data) that a shortcut like "just spawn the block's own item"
wouldn't handle correctly.

Each list is parsed into its literal-block and tag lookups once per
config load/reload rather than re-parsing the raw strings on every single
exploded block, so `/endertomtuner reload` picks up list changes
immediately without any extra per-explosion cost.

### Getting plain vanilla behavior back

Don't just empty or delete the config file - if it's missing/unparseable
the mod falls back to its own tiered defaults (10%/30%/40%/50%), not
vanilla. To actually reproduce vanilla's spawn distribution exactly, set:

```json
{ "thresholdTicks": 72000, "tiers": [] }
```

`72000` matches vanilla's own threshold constant, and an empty `tiers`
list means every night falls straight through to the uncapped,
difficulty-based-group-size branch - i.e. vanilla behavior, just still
running through this mod's code path instead of the original vanilla one.

- **`thresholdTicks`**: ticks of "time since last rest" required before a
  player becomes eligible for Phantom spawns. Vanilla default is `72000`
  (night 3). One in-game day/night cycle is `24000` ticks, so e.g. `96000`
  = night 4, `24000` = night 1.
- **`tiers`**: an ordered list. `tiers[0]` applies on the player's 1st
  eligible night, `tiers[1]` on the 2nd, and so on. Add or remove entries
  freely - an empty list (`"tiers": []`) means "fully vanilla from the very
  first eligible night". Once the player's current night number exceeds the
  list length, behavior falls back to vanilla for both chance and group
  size.
  - **`chanceCap`**: the maximum spawn-chance roll for that night, as a
    fraction (`0.1` = 10%, `1.0` = 100%). Set to `-1` to leave that night's
    chance uncapped (same asymptotic vanilla-style formula, just not
    clamped).
  - **`maxGroupSize`**: the maximum number of Phantoms that can spawn in a
    single successful roll that night (uniformly rolled between 1 and this
    number). Set to `-1` to use vanilla's difficulty-based group size
    (1-4) for that night instead.

### How the chance is actually computed

Every eligible night, the mod first computes the same value vanilla would:

```
computedChance = (timeSinceRest - thresholdTicks) / timeSinceRest
```

This starts at 0% right when a player becomes eligible and climbs the
longer they go without sleeping. The tier's `chanceCap` (if not `-1`) is
then applied as a ceiling on top:

```
finalChance = min(computedChance, chanceCap)
```

So a low cap (like the default 10%/30%/40%/50%) will bind almost
immediately and hold roughly steady around that value for most of the
night. A cap set higher than `computedChance` ever reaches simply never
binds, and that tier behaves like an uncapped one.

### Examples

**Push first spawns back to night 4, keep the same 4-tier ramp:**
```json
{
  "thresholdTicks": 96000,
  "tiers": [
    { "chanceCap": 0.1, "maxGroupSize": 1 },
    { "chanceCap": 0.3, "maxGroupSize": 2 },
    { "chanceCap": 0.4, "maxGroupSize": 2 },
    { "chanceCap": 0.5, "maxGroupSize": 3 }
  ]
}
```

**Let Phantoms spawn from night 1, but only a single Phantom, 5% capped,
through night 10:**
```json
{
  "thresholdTicks": 24000,
  "tiers": [
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 },
    { "chanceCap": 0.05, "maxGroupSize": 1 }
  ]
}
```

**Only cap group size, let chance ramp naturally from night 1 onward:**
```json
{
  "thresholdTicks": 24000,
  "tiers": [
    { "chanceCap": -1, "maxGroupSize": 1 },
    { "chanceCap": -1, "maxGroupSize": 2 }
  ]
}
```

## XP orb collection

Vanilla Java lets a player collect one XP orb (or orb stack) every 2 ticks,
so a big pile of orbs trickles in. Bedrock has no such pause. With
`modifyXpOrbCollection` on, `xpOrbCollectionRate` replaces that pause:

- `xpOrbCollectionRate` = pickups per second. `10` is the vanilla value,
  `20` is the fastest paused rate (one per tick), `-1` = no limit (every
  orb in reach is collected at once). The game works in whole ticks, so the
  pause is 20 / rate rounded: 7 to 13 all behave like 10, and 14 to 20
  like 20. Values below -1 become -1, 0 becomes 1, above 20 becomes 20.
- **Limit:** with a pause, 20 pickups per second (one per tick) is the
  maximum - 40 or 100 per second are not possible. Anything faster needs
  `-1`, which is not a rate but "no limit": all orbs in reach are
  collected in the same tick, as on Bedrock.
- **Merged orb stacks:** orbs that merge into one stack (e.g. in a mob
  farm) give up one orb of the stack per pickup in vanilla. So with a
  numeric rate, a stack of 50 still takes 50 pickups. Only `-1` collects
  a whole stack at once.
- `modifyXpOrbCollection` is `false` by default, which leaves vanilla alone.
## Sand drops (Husks and Parched)

Two independent switches, both `false` by default (vanilla drops only):

- **`huskDropsSand`** - Husks drop extra sand.
- **`parchedDropsSand`** - Parched drop extra sand.

When a switch is on, the sand drop is calculated exactly like a vanilla
loot table entry (the same as Husk rotten flesh or Skeleton arrows):

1. **Base:** a whole number from 0 to 2, each value equally likely (1 in 3).
2. **Looting bonus:** the game takes **one** random number between 0 and 1,
   multiplies it by the Looting level of the weapon the killer holds, and
   **rounds** the result to the nearest whole number. This is added to the
   base, even when the base was 0.
3. The result is the amount of sand dropped (0 means none). It comes on top
   of the normal vanilla drops.

The Looting bonus is *not* a separate roll per level: it is a single roll
stretched over the level, so the end values are rarer than the middle ones
(rounding gives 0 and the top value only half as much room):

| Looting | Bonus 0 | Bonus 1 | Bonus 2 | Bonus 3 | Average bonus |
|---------|---------|---------|---------|---------|---------------|
| none    | 100 %   | -       | -       | -       | 0             |
| I       | 50 %    | 50 %    | -       | -       | 0.5           |
| II      | 25 %    | 50 %    | 25 %    | -       | 1             |
| III     | 16.7 %  | 33.3 %  | 33.3 %  | 16.7 %  | 1.5           |

Combined with the base (0 to 2), the total amount of sand is:

| Looting | 0      | 1      | 2      | 3      | 4      | 5      | Average |
|---------|--------|--------|--------|--------|--------|--------|---------|
| none    | 33.3 % | 33.3 % | 33.3 % | -      | -      | -      | 1       |
| I       | 16.7 % | 33.3 % | 33.3 % | 16.7 % | -      | -      | 1.5     |
| II      | 8.3 %  | 25 %   | 33.3 % | 25 %   | 8.3 %  | -      | 2       |
| III     | 5.6 %  | 16.7 % | 27.8 % | 27.8 % | 16.7 % | 5.6 %  | 2.5     |

So Looting III can reach 5, but only about 1 kill in 18; the typical result
is 2 or 3.

Where the Looting level comes from: the item in the killer's hand, whoever
it is (a player or a mob). A kill without a living attacker (fall damage,
fire) has no Looting bonus, only the 0 to 2 base. The `doMobLoot` gamerule
is respected: with it off, nothing drops. The drop does not require a
player kill, unlike rare vanilla drops.
## Config editor (HTML)

[`tools/config-editor.html`](../tools/config-editor.html) is a stand-alone
page for editing the config file: open it in a browser, load
`config/smartendertomcontrol.json` (or a world's
`smartendertomcontrol/config.json`), change the values and save (Chrome and
Edge write straight back to the file, other browsers offer a download).
Then run `/endertomtuner reload` in the game. It has one tab per feature,
including the night tier and holdable block tables, hides settings whose
master switch is off, and marks changed values with a reset button.

## Reloading config without a restart

`/endertomtuner reload` (requires operator/gamemaster permission) re-reads
the global file and re-resolves scope (global vs. per-world) immediately -
no server restart needed while you're tuning values, including toggling
`configScope` itself. The config is also re-loaded automatically on every
server start.

## Opening the config file in-game (Singleplayer only)

`/endertomtuner edit` opens the currently active config file (whichever one
actually applies right now - global or per-world) in your system's default
text editor - the same as double-clicking it in a file browser.

This only works in **Singleplayer** - the command checks
`server.isSingleplayer()` and refuses on a real dedicated server (a remote
server has no local desktop session to open a file in for you; instead it
replies with the file's path so you can edit it directly there).

Tries `java.awt.Desktop` first, but falls back to shelling out to the OS's
own opener (`start` on Windows, `open` on macOS, `xdg-open` on Linux) if
that's unavailable - several Minecraft launchers run the client JVM in AWT
headless mode, which makes `Desktop` entirely unusable even on a normal
desktop session, so the fallback is the common case in practice, not an
edge case. If even that fails, it prints the file's path instead of
failing silently.

## Local difficulty's role (not modified by this mod)

Before the insomnia chance is even rolled, vanilla (and this mod, unchanged)
requires a separate roll to pass first:

```
difficulty.isHarderThan(random.nextFloat() * 3.0f)
```

"Local difficulty" is a per-chunk value vanilla computes from the world's
difficulty setting (Peaceful/Easy/Normal/Hard) plus "regional difficulty" -
which itself climbs the longer a chunk has been loaded/played in
("inhabited time") and with the current moon phase. It is **not** about how
often a spawn attempt happens - the attempt cadence is a fixed 60-120
real-life seconds per level, unrelated to difficulty. What local difficulty
actually gates:

- **Whether a given player's attempt is allowed to proceed at all** this
  cycle - a higher game difficulty and a longer-inhabited chunk both raise
  the odds of passing this roll, so two players in otherwise identical
  insomnia states can still see very different real-world spawn rates.
- **The vanilla group-size range** on any night past your configured tiers
  (`1 + random(difficulty.getId() + 1)`) - Easy tops out at 2, Normal at 3,
  Hard at 4. Your `maxGroupSize` tiers override this while they're active;
  once you're past them, this vanilla difficulty-based range comes back.

Net effect: your `chanceCap` values only control the roll that happens
*after* this gate already passed - actual observed spawn frequency is the
product of both probabilities, and this mod doesn't touch the difficulty
one.

Note: as in vanilla, Creative-mode players are still fully eligible for
insomnia-based Phantom spawns - only Spectator is excluded. This is a
deliberate match to vanilla, not an oversight.

## Performance

Negligible. The custom logic only replaces vanilla's own per-tick math for
the same spawn-attempt cadence vanilla already uses (roughly once every
1-2 minutes per player) - no extra spawn attempts, no extra world queries.
Placement/legality checks are the unmodified vanilla routines. Same story
for the Enderman rolls - one extra `Random.nextDouble()` in place of
vanilla's own roll, at the same per-tick cadence vanilla already runs it.
Creeper block recovery only runs per block an explosion was already about
to destroy (not a new hook into anything per-tick), and checks the
pre-parsed `creeperAlwaysDrop`/`creeperSilkTouchDrop` lookups rather than
re-parsing config strings each time - a rare, small-scale event even with
this mod installed.

## Troubleshooting

- **Nothing seems to spawn at all**: check `/gamerule spawn_phantoms` is
  `true`, and that players are actually above sea level with open sky
  (Overworld only) - both are unmodified vanilla requirements this mod
  doesn't touch.
- **Changed the config but nothing changed in-game**: run
  `/endertomtuner reload`, or check the server log for a
  "[SmartEndertomControl] Using GLOBAL config: ..." or "...Using PER-WORLD
  config: ..." line to confirm which file actually got parsed and used.
- **Edited the global file's tiers but a world under `"per_world"` scope
  didn't change**: expected - once a world has its own per-world file,
  the global file's tuning fields (aside from `configScope` itself) no
  longer affect it. Edit that world's own
  `<world save>/smartendertomcontrol/config.json` instead.
- **Endermen still griefing blocks at the normal rate**: check
  `endermanBlockChange` is `true` - every Enderman field is inert while
  it's `false`, same pattern as `neutralUntilEligible` for Phantoms. Also
  check `/gamerule mobGriefing` is `true` - vanilla gates Enderman
  pickup/place behind it, and this mod doesn't touch that gate.
- **Creeper explosions still not recovering configured blocks**: check
  `creeperBlockRecovery` is `true`, and that `/gamerule mobGriefing` is
  `true` - vanilla only destroys blocks in a Creeper explosion at all
  while that gamerule is on, so with it off there's nothing for this
  feature to act on in the first place (this mod doesn't add or remove
  that gate, it only changes what a block that's already being destroyed
  drops). Also double check the block/tag spelling in
  `creeperAlwaysDrop`/`creeperSilkTouchDrop` - an unparseable entry is
  logged as a warning and silently ignored rather than crashing.

## License

MIT - see [LICENSE](../LICENSE).
