# Changelog

Only versions published on CurseForge are tagged releases. Everything under
"Unreleased" lives on the `dev` branch and has not been published.

## Unreleased (dev branch)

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
