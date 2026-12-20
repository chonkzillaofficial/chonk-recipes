# Changelog

Only versions published on CurseForge are tagged releases. Everything under
"Unreleased" lives on the `dev` branch and has not been published.

## Unreleased (dev branch)

### Quantum Carved Pumpkin (unreleased)

- **Quantum Carved Pumpkin** (`chonk_recipes:quantum_carved_pumpkin`, "Quantum Carved Pumpkin"): an IC2R Quantum Helmet in a carved pumpkin shell (Stealth Carbon & Cyan). Shapeless recipe: Quantum Helmet + Carved Pumpkin + 2 Carbon Plates + Advanced Circuit. A new recipe type, `chonk_recipes:crafting_shapeless_copy_components`, copies the helmet's components the way vanilla `crafting_transmute` does, so EU charge, enchantments, custom name and trim carry over. It is an `ItemArmorQuantumSuit`, so it keeps every Quantum Helmet behaviour (EU storage/charging, damage absorption, water breathing, tin-can feeding, debuff curing, night vision, IC2R HUD). Its default components make it equippable on the head without an armour asset, so the 3D cube model is drawn on the head instead of the Quantum shell, and without a camera overlay, so vision stays clear. It also carries the carved pumpkin's hidden -100% waypoint transmit range modifier and is in `minecraft:gaze_disguise_equipment` (Endermen ignore your gaze). It is trimmable and appears in the Combat creative tab (empty and charged).

### Sophisticated Backpacks Advanced Flashlight Upgrade (unreleased)

- **Advanced Flashlight Upgrade** (`chonk_recipes:advanced_flashlight_upgrade`): a stronger Flashlight Upgrade for Sophisticated Backpacks. It stays at full brightness (level 15) out to 9 blocks and fades smoothly to 0 at 23.25 blocks, 3x the radius (about 9x the area) of the Flashlight Upgrade, which fades from 15 to 0 over 7.75 blocks. Crafted from a Flashlight Upgrade in the centre with a diamond on top, glowstone in the top corners, gold ingots on the sides, and lanterns and an IC2R Advanced Circuit on the bottom. It uses the same upgrade slot, on/off switch and keybind, and a backpack can hold only one flashlight (base or advanced). If a player has both enabled in different worn or held backpacks, the advanced light is used. The relight area grows with the larger radius, the advanced light refreshes terrain after moves of 0.6 blocks instead of 0.28 to limit remeshing, and the logout crash fix is unchanged.

### BuildCraft Filter Expander and Filter Copier (unreleased)

- **Filter Expander** (`chonk_recipes:filter_expander`): shaped recipe (`GDG / ICI / GRG` with glass blocks, diamond, iron ingots, `#chonk_recipes:engineered_pipe_circuits`, and redstone dust). Shift+Right-click onto an existing BuildCraft Diamond Sorting Pipe (item or fluid) to add 4 extra filter slots per side (9 -> 13 on all 6 sides, 78 total) without removing existing filters in slots 0..8. One expander per pipe; adds a 10/16 metallic-diamond collar wrap around the pipe center, widens the Diamond Pipe GUI to 13 columns with centered player inventory and JEI ghost-drop coverage on all 78 slots, persists across world save/reload and pipe rotation, and drops back when the pipe is broken.
- **Filter Copier** (`chonk_recipes:filter_copier`): reusable handheld tool (max stack 1), shaped recipe (` I  / ICI /  P ` with iron ingots, `#chonk_recipes:engineered_pipe_circuits`, and paper). Shift+Right-click a compatible filtered pipe (BuildCraft Diamond Sorting item/fluid 9-slot or 13-slot, Diamond Wooden Extraction item/fluid, Emzuli, Chonk Recipes Engineered Diamond Extraction item/fluid, and Obsidian Diamond) to copy its filters (and mode/colours), Right-click a matching pipe to paste (with action-bar warning when pasting 13-slot onto unexpanded 9-slot and clean refusal on incompatible pipe types), and Shift+Right-click air to clear.
- Added dedicated-server harness `runFilterutilTest` (41 checks).

### Engineered pipe recipes, fluid rate, tooltips and JEI ghost filters (unreleased)

- Engineered Diamond Wooden Pipe recipe is now shaped: glass block corners
  (`#c:glass_blocks`), Diamond Gear on top, iron ingots on both sides of the
  Engineered Wooden Extraction Pipe, and a BuildCraft Iron Chipset or IC2
  Electronic Circuit on the bottom (`#chonk_recipes:engineered_pipe_circuits`,
  both entries optional).
- Engineered Diamond Wooden Fluid Pipe: Engineered Diamond Wooden Pipe + 1
  BuildCraft Pipe Sealant (shapeless).
- Engineered Wooden Fluid Extraction Pipe: Engineered Wooden Extraction Pipe +
  1 Pipe Sealant (shapeless).
- Both engineered fluid pipes now move 40 mB/t instead of the wooden fluid
  pipe's 10 mB/t (same transfer delay).
- The four engineered pipe descriptions are split into lines of about 50
  characters, and tooltip lines containing line breaks are shown on separate
  lines.
- JEI: items (and fluids, as their bucket, on fluid pipes) can be dragged from
  JEI into the phantom filter slots of the Engineered Diamond Wooden Pipe,
  Obsidian Diamond Pipe, and BuildCraft's Diamond, Diamond wooden and Emerald
  (Emzuli) pipe screens. The server packet only sets a phantom slot of the
  menu the player has open.

### Engineered Diamond Wooden Pipe (1.1.25-dev)

- New Engineered Diamond Wooden Pipe, item and fluid versions: the Engineered
  Wooden Extraction Pipe (built-in redstone engines, Extraction ON/OFF button,
  10/16 housing, gray ring on the extraction-side stub) with BuildCraft's diamond
  wooden pipe filter and twice the slots: 18 ghost filters in two rows of 9 and
  the same four modes (whitelist, blacklist, round robin skipping, round robin
  blocking). The fluid version filters fluids like the diamond wooden fluid pipe.
- Recipe: Engineered Wooden Extraction Pipe + 1 diamond (shapeless), per version.
- Art is a cyan diamond recolour of our own Engineered Wooden Extraction Pipe art.
- Dev harnesses for the new pipe (server and GUI client).

### 1.1.14 (not yet published)

- Macerator armor and tool recycling scales with remaining durability.
- Chonk Wrench has 240 durability and accepts Unbreaking and Mending.
- New Electric Chonk Wrench (12,000 EU, tier 1).
- Display name is now "Chonk Recipes & Addons" (mod id unchanged).
- NeoForge `update.json` update notice.

### Obsidian Diamond Pipe (1.1.15-dev line)

- New BuildCraft pipe: an obsidian pipe with a 9-slot whitelist/blacklist filter
  for what it picks up (empty filter = pick up everything).
- Two client-visual fixes for BuildCraft 8.0.31 energy extraction pipes
  (FE and Kinesis double-counted flow and reversed the source arm). These were
  also sent upstream to BuildCraft CE.

### Wrench: facades, double chests, AE2 (1.1.15-dev line)

- Sneak + right-click with a Chonk Wrench or Electric Chonk Wrench removes a
  BuildCraft pipe facade from the clicked face and returns it (1 durability, or
  100 EU on the electric wrench).
- The wrench no longer rotates and splits a connected double chest.
- Tooltips mention that the wrench also works on Applied Energistics 2 and other
  mods that use the `c:tools/wrench` tag (no extra code needed).
- Facade policy mixins so BuildCraft's facade cache rescans after our waxed
  copper allowlist.
- Dev-only test harnesses (`runChestTest`, `runFacadeTest`, `runLoadTest`); the
  `test/` classes are excluded from the production jar.

### Reinforced stone and glass variants (1.1.16-dev line)

- Reinforced stone: stairs, slabs, and walls, plus smooth, polished, brick,
  cracked, chiseled, mossy, and tile variants with their own stairs/slabs/walls,
  all with vanilla-style crafting and stonecutter recipes.
- Reinforced glass in all 16 colours, with matching panes.
- Blocks keep IC2's blast resistance.

### Reinforced roofs stop rain (1.1.17-dev line)

- IC2R's reinforced glass/stone/door and construction foam, plus our reinforced
  variants, are added to `#minecraft:blocks_motion_no_leaves` so rain, snow, and
  lightning treat them as cover (data-only tag change, no mixin).

### BuildCraft fixes: void fluid pipe and stacked tanks (1.1.18/1.1.19-dev line)

- Void fluid pipes now delete the fluid they receive (BuildCraft CE 8.0.31
  refunded it). Mixin `PipeFlowFluidsMixin`. Fix was also sent upstream to
  BuildCraft CE; drop this mixin once a BuildCraft release containing it is the
  minimum supported version.
- Stacked BuildCraft tanks keep their fluid at the bottom: client-only
  `RenderTankMixin` snapshots the fluid during extract so a pooled render state
  cannot draw the previous tank's fluid. Also sent upstream; same removal rule.
- New dev harnesses `runVoidpipeTest`, `runTankstackTest`, and the Sophisticated
  Core load checks.

### Experience Still no longer crashes without Sophisticated Core (1.1.19-dev line)

- The Experience Still loot table pointed at an item that is only registered
  when Sophisticated Core is installed, so world load failed without it. The
  loot table now has a `neoforge:mod_loaded` condition for `sophisticatedcore`
  and the pickaxe tag entry is `required: false`.

### Chonk Wrench recipes show in JEI (1.1.19-dev line)

- Both the Chonk Wrench and Electric Chonk Wrench recipes were vanilla shapeless
  recipes with a `neoforge:components` "undamaged only" filter on the first
  ingredient. JEI skips recipes written that way. They are now `ic2r:shapeless`
  (the same type IC2's own electric wrench uses) with plain item ingredients.
- Behaviour change (approved): a damaged IC2 wrench or damaged Chonk Wrench is
  now accepted in the recipe and fully consumed. The result is still a new
  240-durability Chonk Wrench. The electric recipe transfers leftover EU from
  the small power unit.

### Sophisticated Backpacks Flashlight Upgrade fixes (1.1.19-dev line)

- The upgrade now carries the `sophisticatedbackpacks:upgrade` item tag, so it
  fits in a backpack's upgrade slots.
- New 16x16 sprite redrawn to match Sophisticated Backpacks' upgrade icon style.

### Engineered Wooden Extraction Pipes (1.1.20-dev)

- New BuildCraft pipes: Engineered Wooden Extraction Pipe (items) and
  Engineered Wooden Fluid Extraction Pipe. Each behaves like a wooden pipe with
  four redstone engines built in, with no engines required. Item extraction
  measured 2.83 items/s vs 2.84 for a wooden pipe + 4 engines. Fluid flow matches
  a wooden fluid pipe (the BuildCraft cap is about 200 mB/s either way).
- Right-click opens a small panel with an Extraction ON/OFF button; the setting
  is saved with the world. New pipes start with extraction OFF.
- Recipe: redstone engines in the corners, iron gears on the edges, a wooden
  pipe in the centre.

### BuildCraft 8.0.32 compatibility (1.1.20-dev)

- Dropped the four Chonk mixins that crash on BuildCraft CE 8.0.32 because those
  fixes now ship in BuildCraft itself: `PipeFlowForgeEnergyMixin` and
  `PipeFlowPowerMixin` (FE/Kinesis extraction-pipe flow, upstream #88),
  `PipeFlowFluidsMixin` (void fluid pipe, upstream #87), and `RenderTankMixin`
  (stacked tank rendering, upstream #86).

### BuildCraft 8.0.33 compatibility (1.1.20-dev, apply after 8.0.33 ships #90 and #91)

- Dropped `PipeBehaviourWoodDiamondMixin` (diamond wood round-robin skip,
  upstream #90) and the waxed copper facade mixins `FacadeStateManagerMixin`
  and `FacadePersistentCacheMixin` (upstream #91). Removed the now-unused
  `roundRobinSkipMissing` synced config. Minimum BuildCraft version is 8.0.33.
  The quarry XP hook and engineered-pipe mixins are unchanged.

### Flashlight crash on leaving a world (1.1.24-dev)

- Fixed a client crash that could happen about a second after disconnecting from a server or leaving a
  world while a flashlight light was active. The flashlight kept a list of lit spots from the old world
  and tried to refresh their lighting after the world had already shut down. The flashlight now clears
  its light state on logout, and it no longer refreshes lighting when no world is loaded.

### Engineered pipe extraction-side ring (1.1.24-dev)

- The Engineered Wooden Extraction Pipe (item and fluid) now shows the gray metal band at the end of
  the connection stub only on the side it extracts from. The output side and every other connected side
  have a plain wooden stub.
- The ring follows the extraction side when a wrench or the pipe itself rotates it, both while Extraction
  is ON and while it is OFF. The ON and OFF housing looks are unchanged from 1.1.23.
- Works in multiplayer: the extraction side and the ON state were already synced.

### Engineered pipe button fix (1.1.23-dev)

- The Engineered Wooden Extraction Pipe's on/off button now fires on press. It used to fire
  on release, and the GUI reset the button between press and release, so a normal click did nothing.

### Advanced solar panels (1.1.22-dev)

- Four new IC2R generators: Advanced (8 EU/t day, 1 night, LV), Hybrid (64 / 8,
  MV), Ultimate (512 / 64, HV) and Quantum (4096 / 512, EV x2 packets) Solar Panels. They
  need open sky, make their day output in daylight and their night output at
  night or in rain/snow (biomes where it never rains, such as deserts, stay on
  day output). EU only, through IC2R cables or straight into IC2R storage.
- Each panel has a small buffer (125 ticks of day output), a charge slot for an
  EU item, and a window showing output, day/night/rain/no-sky and the buffer.
- IC2R wrenches and the Chonk Wrench pick a panel up with its stored energy kept
  in the item (the tooltip shows it, placing the panel restores it). A pickaxe or
  any other break drops the panel but the stored energy is lost. A battery in the
  charge slot always drops.
- Recipes go up the chain from IC2R's Solar Panel using only IC2R and vanilla
  items; JEI shows them as normal crafting recipes.
- New dev harnesses `runSolarTest` and `runSolarClient`.
