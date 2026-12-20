# Chonk Recipes & Addons

A Minecraft 26.3 NeoForge addon for **IndustrialCraft 2: Refactored** and **BuildCraft Community Edition**. It adds a few mid-game tools and blocks, extra ore-processing recipes, armor and tool recycling, and small compatibility fixes so the two tech mods play more nicely together.

This is an addon, not a replacement. You still need IndustrialCraft 2: Refactored. BuildCraft, Sophisticated Backpacks, and Sophisticated Core unlock extra features but are not required for the IC2 recipes.

Latest published release: **1.1.13** (CurseForge). This `dev` branch holds unreleased work through **1.1.20-dev**; see [`CHANGELOG.md`](CHANGELOG.md). The in-game / mods-menu display name is **Chonk Recipes & Addons**. The mod id remains `chonk_recipes`.

## Features

### Block of Flint

A compact storage and building block (`chonk_recipes:flint_block`). A 3×3 of flint crafts one Block of Flint; the block crafts back into 9 flint. It is stone-like (pickaxe-mineable, hardness 2.0, stone sound) and is tagged as `#c:storage_blocks/flint`.

### Recycle armor and tools in the Macerator

Vanilla iron, gold, copper, and diamond armor and tools, IC2 bronze armor and tools, chainmail, and netherite gear can be put in an IndustrialCraft 2 Macerator to recover tiny or small dust piles (`ic2r:small_*_dust`). Nine piles compress back into one full dust. A chestplate returns more than a sword.

| Piece | Piles |
|---|---:|
| Helmet | 5 |
| Chestplate | 8 |
| Leggings | 7 |
| Boots | 4 |
| Sword | 2 |
| Pickaxe | 3 |
| Axe | 3 |
| Hoe | 2 |
| Shovel | 1 |
| Spear (26.3) | 1 |
| Horse armor | 1 |
| Nautilus armor | 1 |

- Iron, gold, copper, and diamond use the matching IC2 small dust.
- Chainmail uses the iron pile counts for that slot.
- Netherite pieces return the same small diamond piles as the diamond piece they were upgraded from (the netherite ingot is ignored).
- IC2 bronze armor and tools return small bronze dust at the same counts. The IC2 bronze wrench returns 6, the forge hammer 5 iron piles, and the cutter 5 iron piles.
- Damaged and enchanted pieces are accepted. The number of piles scales with remaining durability: `piles = max(1, floor(maxPiles * (maxDamage - damage) / maxDamage))`, using the table above as the undamaged maximum. A nearly broken piece still returns at least one pile. Items without durability keep the full count. Enchantments do not change the yield. Output item types are unchanged.
- Leather, wood, stone, the alloy chestplate, nano and quantum suits, hazmat, jetpacks, and other electric or composite gear are not recycled.

### Nano and quantum armor trims

IC2 nano and quantum armor can be decorated with vanilla smithing templates at a smithing table, the same way diamond or netherite armor can. EU charge and other IC2 data (night vision, HUD mode, and so on) are kept. No new trim pattern textures are added; the worn look uses IC2R's existing equipment assets with the vanilla trim renderer.

### Quantum Carved Pumpkin

A Quantum Helmet with a carved pumpkin shell (Stealth Carbon & Cyan). Craft it shapelessly from a Quantum Helmet, a Carved Pumpkin, two IC2R Carbon Plates and an IC2R Advanced Circuit. The helmet's EU charge, enchantments, custom name and trim carry over to the pumpkin. It keeps every Quantum Helmet ability and shows on the IC2R armor HUD. Worn on the head it looks like a 3D pumpkin cube, hides you from other players' locator bars and keeps Endermen from getting angry when you look at them, with no blurry pumpkin overlay.

### Chonk Wrench

One mid-game wrench that works on both IndustrialCraft 2: Refactored machines and BuildCraft Community Edition machines. The original IC2 bronze wrench and BuildCraft wrench are unchanged.

- Right-click rotates IC2 and BuildCraft machines, with no durability cost.
- Mining an IC2 machine with it gives IC2's usual lossless wrench drops, at a cost of 1 durability.
- Durability is twice the IC2 bronze wrench (240 on IC2R 26.3.11, whose bronze wrench is 120). The per-use cost is still 1.
- It can take Unbreaking (enchanting table or anvil) and Mending (anvil / treasure). Those are the only vanilla enchantments whose `supported_items` is `#minecraft:enchantable/durability`. Curse of Vanishing also applies on the anvil because `#minecraft:enchantable/vanishing` includes that durability tag. Efficiency, Silk Touch, Fortune, and Sharpness will not apply.
- Crafted from an IC2 bronze wrench, a BuildCraft wrench, and an iron gear, when both mods are installed. A damaged IC2 wrench is accepted and consumed; the result is still a new 240-durability wrench. The recipe uses IC2R's shapeless type so it shows in JEI.
- Sneak + right-click removes a BuildCraft pipe facade from the clicked face and returns it (1 durability). It refuses to rotate a connected double chest. It is also in the `#c:tools/wrench` tag, so Applied Energistics 2 and other mods accept it as a wrench.
- When you hold the Chonk Wrench and look at an IC2 machine, the same face/rotation grid overlay as the IC2 bronze wrench is shown.

### Electric Chonk Wrench

An electric version (`chonk_recipes:electric_chonk_wrench`) that does everything the Chonk Wrench does, but spends EU instead of durability. It matches IC2's electric wrench: 12,000 EU capacity, tier 1, 250 EU/t transfer, and 100 EU per lossless machine dismantle. Rotate is free. It charges in a BatBox, MFE, and other IC2 chargers, shows a charge bar, and is in the `#ic2r:wrenches` and `#c:tools/wrench` tags. It is not enchantable (no enchanting table, no anvil books), the same as IC2's electric wrench.

Crafted shapeless from a Chonk Wrench and an IC2 small power unit, which is the same upgrade IC2 uses for its own electric wrench (leftover EU in the power unit carries over). A damaged Chonk Wrench is accepted. Shows in JEI.

### Rain Collector

An open-top iron basin that collects rainwater into a 4,000 mB tank. It only fills while rain reaches the open top (sky exposure and a rainy biome; deserts and snow biomes do not collect).

- Regular rain: 1,000 mB per minute. Thunderstorm: 1,000 mB per 15 seconds.
- BuildCraft pipes, pumps, and IndustrialCraft 2 machines can pull water from any side.
- Right-click with a bucket or an IC2 empty cell to fill it. A comparator reads the fill level.

Crafted from glass, iron ingots, and a cauldron.

### Experience Still

A glass-windowed tank that sits against any side of a BuildCraft quarry. When that quarry mines XP-bearing blocks, the still captures the XP as Sophisticated Core Experience fluid (20 mB per XP) into a 16,000 mB tank (800 XP). If the tank is full, leftover XP appears as orbs instead of being voided. A Silk Touch quarry naturally yields no XP.

- Fluid pipes can drain any side. Right-click with an empty bucket for a Bucket of Experience. Sneak-right-click with an empty hand to take the XP yourself.
- Only registered when Sophisticated Core is installed. The recipe also needs BuildCraft Core and Factory.

### Reinforced stone and glass variants

Stairs, slabs, and walls for reinforced stone, plus smooth, polished, brick, cracked, chiseled, mossy, and tile variants, and 16 colours of reinforced glass with matching panes. They keep IC2's blast resistance and use vanilla-style crafting and stonecutter recipes. IC2R's reinforced blocks and foam, and these variants, also stop rain, snow, and lightning like a normal roof.

### BuildCraft pipes

- **Obsidian Diamond Pipe:** an obsidian pipe with a 9-slot whitelist/blacklist filter for what it picks up.
- **Engineered Wooden Extraction Pipe** (item and fluid): behaves like a wooden pipe with four redstone engines built in, with no engines needed. It has a 10/16 housing so it looks a little bulkier than a regular BC pipe; the connections stay 8/16 so they meet a normal pipe flush. The housing shows lit redstone when Extraction is on. The Quantum panel makes more than one EV packet (2048 EU) can carry, so it sends two EV packets every tick. IC2R's tier maths does go to tier 5 (8192 EU), but nothing in IC2R accepts more than 2048 per packet, so an EV cable, MFSU, transformer or machine takes Quantum power as normal.

Right-click opens an Extraction ON/OFF button; new pipes start OFF. Recipe: engines in the corners, iron gears on the edges, a wooden pipe in the centre.

### Solar panels

Four IndustrialCraft 2: Refactored generators that sit in the EU energy net like IC2R's own Solar Panel. They need open sky (glass is fine), make their day output in daylight, and their night output at night or in rain/snow.

| Panel | Day | Night / rain | Output | Buffer |
| --- | --- | --- | --- | --- |
| Advanced Solar Panel | 8 EU/t | 1 EU/t | LV (32) | 1,000 EU |
| Hybrid Solar Panel | 64 EU/t | 8 EU/t | MV (128) | 8,000 EU |
| Ultimate Solar Panel | 512 EU/t | 64 EU/t | HV (512) | 64,000 EU |
| Quantum Solar Panel | 4096 EU/t | 512 EU/t | EV, 2 packets of 2048 per tick | 512,000 EU |

Right-click opens a window with the current output, day/night/weather status, the buffer, and a slot that charges an EU item. Pick them up with an IC2R wrench or the Chonk Wrench to keep the stored energy: it stays in the item (shown in its tooltip) and is restored when you place the panel again. Breaking a panel with a pickaxe or anything else drops the panel but the stored energy is lost.

Recipes (shaped):

- **Advanced:** 4 IC2R Solar Panels in the corners, 2 Reinforced Glass (top/bottom middle), 2 Advanced Alloy (sides), Advanced Circuit in the centre.
- **Hybrid:** top row Carbon Plate, Lapotron Crystal, Carbon Plate; 4 Advanced Solar Panels on the sides and bottom corners; Advanced Circuit in the centre; MV Transformer bottom middle.
- **Ultimate:** top row Iridium Reinforced Plate, Lapotron Crystal, Iridium Reinforced Plate; 4 Hybrid Solar Panels; Advanced Circuit in the centre; HV Transformer bottom middle.
- **Quantum:** top row Iridium Reinforced Plate, Lapotron Crystal, Iridium Reinforced Plate; 4 Ultimate Solar Panels; a second Lapotron Crystal in the centre; EV Transformer bottom middle.

### Flashlight Upgrade

A Sophisticated Backpacks upgrade (tagged so it fits upgrade slots) that shines a smooth dynamic light around you when it is installed in a worn or held backpack and toggled on. Strength is 15 at the source and falls off over about 7.75 blocks. Toggle it with the backpack's existing upgrade switch or upgrade keybinds. Only one flashlight can be installed in a given backpack. Other players see the light only if they also have this mod.

The **Advanced Flashlight Upgrade** is crafted from a Flashlight Upgrade (diamond on top, glowstone in the top corners, gold ingots on the sides, lanterns and an IC2R Advanced Circuit on the bottom). It stays at full brightness out to 9 blocks and fades out at about 23 blocks, three times the Flashlight Upgrade's radius. It works the same way otherwise, and a backpack can hold only one flashlight upgrade of either kind.

### Extra processing recipes

- Macerate a cinnabar block into Cinnabar Dust, then craft two Cinnabar Dust with two sulfur dust into gunpowder.
- Macerate cobbled deepslate into Deepslate Dust, then wash it in the Ore Washing Plant for tiny iron, copper, tin, and gold dust plus stone dust.
- Macerate a sulfur block into sulfur dust.

### Quality-of-life fixes

- **Ore Washing overflow:** extra tiny dusts that do not fit in the plant's three output slots are inserted into an adjacent inventory (the block above first), and only a remainder that does not fit is dropped.
- **Round Robin skip and waxed copper facades:** these now come from BuildCraft 8.0.33 itself (upstream #90 and #91). The Chonk mixins and the `roundRobinSkipMissing` config were removed.
- **BuildCraft CE 8.0.32 compatibility:** the void fluid pipe, stacked tank, and FE/Kinesis extraction-pipe fixes now come from BuildCraft 8.0.32 itself. The Chonk mixins for those bugs were removed because they crash on 8.0.32.
- **Experience Still without Sophisticated Core:** the loot table no longer breaks world load when Sophisticated Core is missing.
- **IC2 energy-storage armor slots:** in BatBox, MFE, CESU, and MFSU GUIs you can put armor back into the armor row. This works around a 26.3 equipment-slot check in IC2R 26.3.11.

## Requirements

**Required**

- Minecraft 26.3
- NeoForge 26.3.0.115 or newer in the 26.3 line
- IndustrialCraft 2: Refactored 26.3.11 or newer

**Optional**

- BuildCraft Community Edition 8.0.33 or newer — Chonk Wrench (full use and recipe), Experience Still quarry capture, Engineered Wooden Extraction Pipes, and some recipes
- Sophisticated Backpacks 3.26.23 or newer — Flashlight Upgrade
- Sophisticated Core 1.5.42 or newer — Experience Still

Install the jar on both the client and the server.

## Building from source

You need **JDK 25** (Minecraft 26.3 ships Java 25) and this repository.

1. Download the companion mods listed in [`libs/README.md`](libs/README.md) and place those jars in the `libs/` folder with the filenames given there. The jars are not included here; they belong to their own authors and licenses.
2. Run:

   ```bash
   ./gradlew build
   ```

3. The production jar is written to `build/libs/chonk_recipes-<mod_version>.jar`.

Dev-only test harnesses (`./gradlew runLoadTest`, `runFacadeTest`, and others) live under `src/main/java/.../test/` and are excluded from the production jar. They need a `run-ii-test/mods` folder with Applied Energistics 2 and GuideME for `runLoadTest`; those folders are not committed.

## Credits

Chonk Recipes is an independent addon. It is not an official IndustrialCraft or BuildCraft project. See `NOTICE` for license details of each dependency.

- IndustrialCraft 2: Refactored by kennyChan (GNU Affero General Public License v3.0)
- BuildCraft Community Edition by CurativeTree, ShipovskijKorp, and the BCCE team, based on the original BuildCraft work (Mozilla Public License 2.0)
- Sophisticated Backpacks and Sophisticated Core by P3pp3rF1y, with backpack art by Ridanisaurus

## License

This project is licensed under the **GNU Affero General Public License v3.0**, to stay compatible with IndustrialCraft 2: Refactored. The full text is in [`LICENSE`](LICENSE). The distributed jar also includes `LICENSE` and `NOTICE` at its root.

## Development notes

Parts of the mod were written with AI assistance and then reviewed and tested in game. Gallery images are real in-game screenshots or item renders of this mod's own textures. If a later showcase image is AI-edited, it will be labeled.
