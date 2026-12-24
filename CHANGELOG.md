# Changelog

Only versions published on CurseForge are tagged releases.

## 1.1.28

Everything new since 1.1.13, the last version published on CurseForge.
Requires IC2: Refactored 26.3.12 or newer. BuildCraft Community Edition 8.0.33
or newer is needed for the BuildCraft features.

### New: Applied Energistics 2 nuclear monitoring (AE2 optional)

- **ME Reactor Link**: an AE2 cable part placed on an IC2R Nuclear Reactor. It
  connects the reactor to your ME network so it can be monitored and controlled.
- **ME Nuclear Terminal**: an AE2 cable part that lists every linked reactor and
  shows its status, EU output and heat. From the terminal you can switch a
  reactor's power on or off, manage overheat handling, adjust settings, turn on
  auto-refill so depleted fuel rods are replaced with rods from the ME system,
  and request crafting of rods that are missing.
- Both parts only load when Applied Energistics 2 is installed.

### New: Sophisticated Backpacks

- **Advanced Flashlight Upgrade**: a stronger Flashlight Upgrade that stays at
  full brightness out to 9 blocks and fades out at about 23 blocks, 3x the
  radius of the Flashlight Upgrade. It uses the same upgrade slot, on/off switch
  and keybind, and a backpack can hold only one flashlight (base or advanced).

### New: BuildCraft pipes and filter tools

- **Engineered Wooden Extraction Pipe** (item and fluid): works like a wooden
  pipe with four redstone engines built in, so no engines are needed. A small
  panel has an Extraction ON/OFF button (new pipes start OFF). A gray metal ring
  on the connection stub marks the side the pipe extracts from.
- **Engineered Diamond Wooden Pipe** (item and fluid): the Engineered Wooden
  Extraction Pipe with a diamond filter and 18 filter slots in two rows of 9,
  with the same four modes as BuildCraft's diamond wooden pipe (whitelist,
  blacklist, round robin skipping, round robin blocking).
- **Obsidian Diamond Pipe**: an obsidian pipe with a 9-slot whitelist/blacklist
  filter for which items it picks up. An empty filter picks up everything.
- **Filter Expander**: sneak + right-click a BuildCraft Diamond Sorting Pipe
  (item or fluid) to add 4 filter slots per side (9 to 13 on all 6 sides, 78
  total) without removing existing filters. One expander per pipe; it drops back
  when the pipe is broken.
- **Filter Copier**: a reusable tool. Sneak + right-click a compatible filtered
  pipe to copy its filters and mode, right-click a matching pipe to paste, and
  sneak + right-click air to clear.

### New: IC2R solar panels and building blocks

- **Advanced, Hybrid, Ultimate and Quantum Solar Panels**: IC2R EU generators.
  Advanced 8 EU/t day and 1 at night, Hybrid 64 / 8, Ultimate 512 / 64, Quantum
  4096 / 512. They need open sky and make their night output at night or in
  rain or snow. Each has a small buffer, a charge slot, and a window showing
  output and conditions. Picking a panel up with an IC2R wrench or the Chonk
  Wrench keeps its stored energy; breaking it any other way loses it.
- **Reinforced stone variants**: stairs, slabs and walls, plus smooth, polished,
  brick, cracked, chiseled, mossy and tile reinforced stone with their own
  stairs, slabs and walls.
- **Reinforced glass**: all 16 colours, with matching panes. All reinforced
  blocks keep IC2's blast resistance.

### New: Electric Chonk Wrench

- **Electric Chonk Wrench**: holds 12,000 EU and uses 100 EU per dismantle,
  working like the Chonk Wrench.

### Changed

- The Chonk Wrench now has 240 durability and accepts Unbreaking and Mending.
- Sneak + right-click with a Chonk Wrench or Electric Chonk Wrench removes a
  BuildCraft pipe facade from the clicked face and returns it.
- The Chonk Wrench no longer rotates and splits a connected double chest.
- Chonk Wrench tooltips say it also works on Applied Energistics 2 and other
  mods that use the common wrench tag.
- Macerator armor and tool recycling yields now scale with the item's remaining
  durability. A nearly broken piece still returns at least one pile.
- Both Chonk Wrench recipes now show in JEI. Damaged IC2 or Chonk wrenches are
  now accepted in the recipes and fully consumed.
- The Engineered Diamond Wooden Pipe has a costlier shaped recipe (glass block
  corners, diamond gear, iron ingots, and an Iron Chipset or Electronic
  Circuit). The engineered fluid pipes are crafted with Pipe Sealant.
- The engineered fluid pipes now move 40 mB/t instead of 10 mB/t.
- Engineered pipe tooltips are split into short lines.
- JEI: items and fluids can be dragged from JEI into the filter slots of the
  Engineered Diamond Wooden Pipe, Obsidian Diamond Pipe, and BuildCraft's
  Diamond, Diamond wooden and Emerald pipe screens.
- The Filter Copier can copy filters between BuildCraft's Diamond Wooden
  Extraction Pipe and the Engineered Diamond Wooden Pipe in both directions.
  Pasting from the Engineered pipe into the Diamond Wooden pipe is refused if
  the saved filter has more than 9 entries.
- The display name is now "Chonk Recipes & Addons" (mod id unchanged).

### Fixed

- Nuclear Terminal: reactor grid items now show in the terminal, and the
  reactor list and control buttons now respond to clicks.
- Fixed a client crash that could happen shortly after leaving a world or
  disconnecting from a server while a flashlight was on.
- The Engineered Wooden Extraction Pipe's ON/OFF button now responds to a
  normal click.
- The Sophisticated Backpacks Flashlight Upgrade now fits in backpack upgrade
  slots, and its sprite was redrawn.
- The Experience Still no longer stops the world from loading when
  Sophisticated Core is not installed.
- Reinforced roofs (IC2R reinforced glass, stone and doors, construction foam,
  and the new reinforced variants) now stop rain and snow.

### Compatibility

- Works with BuildCraft CE 8.0.32 and 8.0.33: removed our own BuildCraft fixes
  that are now part of BuildCraft itself.
- Removed our IC2 armor slot fix, because IC2R 26.3.12 fixes it.
