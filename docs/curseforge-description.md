# Lyra

> *Power cosmic boss fights, custom shaders, and responsive summons. A self-contained rendering, virtual-entity, and combat library built for modern **Forge** and **NeoForge** mods.*

**Minecraft 1.20.1 (Forge) & 1.21.1 (NeoForge) · Built-in Registrate · Optional GeckoLib & Iris / Oculus Integration · Shader Compatible**

---

## Overview

**Lyra** is a lightweight, self-contained rendering, VFX, virtual-entity, and summoning framework powering content mods such as **[Catalyst: Astrageldon](https://www.curseforge.com/minecraft/mc-mods/catalyst-astrageldon)**.

For **players**, Lyra is a drop-in dependency that adds no standalone survival clutter while delivering real-time dynamic lights, HDR bloom, clean whole-model transparency, shaderpack entity shadows, and configurable client performance controls.

For **mod developers**, Lyra replaces heavy legacy VFX stacks with a unified, zero-bloat API (`LyraAPI`) — complete with immediate-mode dynamic lighting, RGBA16F bloom compositing, smooth 3D trails & afterimages, swept-OBB virtual entities, sub-tick path keyframes, minion/sentry slot management, custom item rarity renderers, and a modern 1.20.1 Forge compatibility layer.

---

## Rendering & VFX Pipeline

Lyra ships its own native lighting and post-processing pipeline — **no Photon, LDLib2, or KilaGraph required**.

### Real-Time Dynamic Lighting (`LyraAPI.light()`)
- Submit immediate-mode **Point Lights** and **Spotlights** per frame with fluent controls (`at`, `direction`, `color`, `intensity`, `range`, `startRadius`, `sourceRadius`, `volumetric`, `shadows`).
- Reconstructs world surface positions and normals directly from the scene depth buffer, supporting voxel-based block occlusion soft shadows and volumetric line-of-sight scattering.
- Prioritizes lights by distance and intensity with tiled culling (up to **128 visible lights** by default, **32 per 64px tile**), automatically expiring each frame with zero cached object leaks.

### HDR Targets & Multi-Level Bloom (`HdrTarget` & `EffectPipeline`)
- Provides reusable linear-filtered **`RGBA16F`** HDR render targets via `HdrTarget.resize(...)` while preserving caller framebuffer, viewport, and OpenGL render state.
- Built-in soft-threshold highlight extraction and multi-level downsample/upsample **Bloom** (`EffectPipeline.bloom(...)`, default 5 levels, threshold `1.001`, strength `0.7`) that preserves original alpha without extra occlusion.
- Includes premultiplied compositing (`EffectPipeline.composite(...)`), fullscreen quad rendering, and `IrisCompat.unlockDepthColor()` for shaderpack custom render layers.

### Whole-Model Transparency & Shader Shadows
- **Whole-Model Transparency (`WholeModelTransparency`)** — Collects translucent meshes into a shared, cross-frame color/depth atlas with per-material vertex/index batching, eliminating internal self-overlapping alpha artifacts on Geo, JSON, virtual-entity, and custom models while respecting hardware depth occlusion and Lyra dynamic lights.
- **Iris & Oculus Shadow Pass** — Optional shadow integration (**Iris `1.8+`** on 1.21.1 / **Oculus `1.7+`** on 1.20.1) submits virtual-entity models directly into the shaderpack shadow pass regardless of camera frustum visibility, with an overridable `renderShadowModel` hook.

### Trails, Afterimages, Procedural VFX & Camera Shake
- **Catmull-Rom 3D Trails** — Quaternion-slerped smooth trail builders in three distinct styles: **Ribbon** (`RibbonTrailContext` for blades/slashes), **Cone** (`ConeTrailContext` for energy projectiles, with optional `.emissive()` lighting bypass), and **Droplet** (`DropletTrailContext` with rounded hemisphere caps).
- **Motion Afterimages (`LyraAPI.afterimage()`)** — Captures posed model geometry, material, light, and world transform per frame and fades smoothly through the whole-model transparency pipeline without recalculating animations.
- **Procedural VFX Builders** — Fluent multi-layer alpha-gradient builders for volumetric **Lasers** (`LyraAPI.laser()`), deterministic branching **Lightning Bolts** (`LyraAPI.lightning()`), glowing **Spheres** (`LyraAPI.sphere()`), and standalone **JSON Models** (`LyraAPI.model(...)`).
- **Batched Generic Particles (`LyraAPI.particle(level).generic(...)`)** — Dual center/edge RGB colors, spin, friction, scale, and randomized jitter; server emissions are automatically batched per tick (`BatchedParticlesPayload`) to minimize network traffic.
- **Camera Shake (`LyraAPI.shakeCamera(...)`)** — Server-broadcast, distance-attenuated first-person pitch/roll camera shake with smooth frame interpolation and automatic pause/world-change handling.

---

## Virtual Entities, Pathing & Summoning Framework

### Lightweight Virtual Entities & Collision (`AttachmentEntity`)
- Player-owned, server-simulated virtual entities (`AttachmentEntity`, `MomentumAttachmentEntity`, `Minion`, `MomentumMinion`, `GroundMinion`, `Projectile`) synchronized via length-framed bitmap deltas — avoiding vanilla entity tick overhead while supporting full goal AI (`AttachmentEntityGoalSelector`).
- **Swept OBB Entity Collision (`IEntityCollision`)** — Continuous 3D Oriented Bounding Box (`OBB`) trajectory sweeping between ticks (auto-subdivided for ≥50% overlap), returning hit targets sorted in exact impact order with contact points.
- **Block Collision (`IBlockCollision`)** — Vanilla bounding-box block collision with configurable elasticity and automatic step-up navigation for ground summons.
- **Motion Utilities** — Built-in 3D `Ellipse` curves and `EasingCurve` presets (Quad, Cubic, Back, Bounce, Elastic) plus a custom De Casteljau Bezier lookup-table builder.

### Path Keyframes & Regular Entity Sync (`IPathEntity` & `ISyncEntity`)
- Combine tick-based logical `PathNode` progression and `PlannedPath.run(...)` server callbacks with sub-tick **`RenderKeyframe`** curve sampling (`PlannedPath.sample(...)`) for silky-smooth high-speed arcs and rolls.
- Any regular Minecraft `Entity`, `Mob`, or `Projectile` can implement `IPathEntity` or `ISyncEntity` to adopt the exact same pathing, automatic delta field sync (`SyncFieldDispatcher`), NBT persistence (`saveSyncFields` / `loadSyncFields`), and client 3-axis rendering (`EntityPathRender`).

### Summoning, Target Cache & Combat Mechanics
- **Minion & Sentry Slots (`LyraHelper` & `SummonerWeaponItem`)** — Managed **Minion** and **Sentry** slot pools with automatic overflow validation, formation indexing (`order` / `sameSize`), fluent `MinionWeaponItemBuilder`, `MinionWeaponModifyEvent`, and automatic summon tooltips.
- **Smart Target Cache (`TargetCache`)** — Per-tick spatial-cell radius queries, cached chunk-section line-of-sight checks, threat history tracking, and damage-pressure load balancing across active summons.
- **Summon Mark System (`SummonMarkType` & `SummonMarkTracker`)** — Mark enemies for bonus summon damage, armor pierce, crit chance, and custom `tick` / `damagePre` / `damagePost` / `kill` callbacks.
- **Combat & Survivability Utilities** — Per-source hit immunity frames (`ImmunityData`), continuous health regeneration/drain (`HealthData`), `lyra:summon` damage type with armor penetration, and direct XP delivery to owners on summon kills.

### Registered Attributes

| Attribute ID | Name | Default | Role |
| :--- | :--- | :---: | :--- |
| `lyra:health_regen` | Health Regen | `0` | Continuous health regeneration (or drain when negative) for all living entities |
| `lyra:minion_max_count` | Max Minions | `1` | Maximum active minion slots for a player |
| `lyra:sentry_max_count` | Max Sentries | `1` | Maximum active sentry slots for a player |
| `lyra:summon_damage` | Summon Damage | `1.0` | Damage multiplier applied to player summons & summon weapons |
| `lyra:summon_knockback` | Summon Knockback | `1.0` | Knockback multiplier applied to player summons |
| `lyra:summon_armor_pierce` | Summon Armor Pierce | `0` | Flat armor penetration added to player summon attacks |
| `lyra:summon_search_range` | Summon Search Range | `1.0` | Target acquisition range multiplier for player summons |

---

## Item Rarities, Tooltips & Developer Utilities

- **Registry-Backed Item Rarities (`lyra:rarities` & `lyra:rarity`)** — Register custom `LyraRarity` entries (or use the 14 built-in tiers from Gray to animated Rainbow), attach them via the `lyra:rarity` item component, and bind custom animated title renderers & hover-name colors through `LyraAPI.rarityRenderer(...)`.
- **Priority Tooltip Hook (`LyraAPI.tooltip(...)`)** — Register priority-sorted item tooltip providers via `TooltipProvider`.
- **Builders & DataGen Helpers** — Includes `AttributeArmorItemBuilder`, `SimpleMobEffectBuilder` (supporting amplifier-scaled attribute curves), `LyraAbstractLanguageProvider` (bilingual `en_us` / `zh_cn`), and `LyraAbstractLootProvider` (entity & chest loot injection via Global Loot Modifiers).
- **Optional GeckoLib Compilation Variant** — Runtime keeps GeckoLib strictly optional; mods using `AbstractAttachmentEntityGeoRenderer` can request the Gradle `first.lyra.gecko-api` variant attribute so `AttachmentEntity` exposes `GeoAnimatable` cleanly at compile time.
- **1.20.1 Forge Compatibility Layer (`first.lyra.compat.*`)** — Provides NeoForge-style `AttachmentType` (with sync & persistence), `DataComponentType` / `DataComponents` item component storage, and `CustomPacketPayload` + `StreamCodec` networking (with protocol verification) on Minecraft 1.20.1 Forge.

---

## Client Configuration

Lyra provides a full **Client Config** (`lyra-client.toml`; also editable in-game via the NeoForge Mods Config screen on 1.21.1) so players can tune visuals and performance:

- **`dynamic_lights`** / **`max_lights`** — Toggle real-time dynamic lighting and cap lights rendered per frame (`1–512`, default `128`)
- **`bloom`** / **`bloom_with_shaders`** — Toggle HDR bloom post-processing independently for vanilla and shaderpack environments
- **`bloom_levels`** / **`bloom_threshold`** / **`bloom_strength`** — Fine-tune bloom pyramid spread (`2–10`, default `5`), highlight cutoff (default `1.001`), and composite intensity (default `0.7`)
- **`alpha_modify`** — Enable close-range proximity transparency so nearby summons do not obstruct first-person vision
- **`debug_mode`** — Toggle virtual-entity collision & debug outlines

---

## Dependencies & Compatibility

- **Minecraft & Mod Loaders**:
  - **Minecraft `1.20.1`** — **Forge** `47.4.20+`
  - **Minecraft `1.21.1`** — **NeoForge** `21.1+`
- **Bundled Dependencies (No Separate Download Needed)**:
  - **Registrate** (embedded via Jar-in-Jar; Forge 1.20.1 also embeds MixinExtras)
- **Optional Integrations**:
  - **GeckoLib 4** — `4.8.4` to `<5.0` (1.20.1 Forge) · `4.9.3` to `<5.0` (1.21.1 NeoForge) — Enables `GeoAnimatable` injection & Geo virtual-entity renderers
  - **Iris** (`1.8+` on 1.21.1 NeoForge) / **Oculus** (`1.7+` on 1.20.1 Forge) — Enables virtual-entity shadow rendering and shaderpack-safe HDR bloom & dynamic lighting
- **Removed Legacy Dependencies**: Photon, LDLib2, and KilaGraph are **no longer required**.

---

## Frequently Asked Questions

**Q: Do I need Lyra if I am just playing mods?**  
A: Lyra is a library mod required by mods built on top of it (such as **[Catalyst: Astrageldon](https://www.curseforge.com/minecraft/mc-mods/catalyst-astrageldon)**). On its own it does not add standalone survival items, mobs, or worldgen.

**Q: Can I include Lyra in my modpack?**  
A: Yes! You are welcome to include Lyra in public or private CurseForge modpacks, provided you do not redistribute the mod JAR outside official platforms.

**Q: Which Minecraft versions and loaders are supported?**  
A: Lyra officially supports **Minecraft 1.20.1 (Forge)** and **Minecraft 1.21.1 (NeoForge)**. There are no plans for a Fabric port at this time.

**Q: Do I need to install Registrate or GeckoLib separately?**  
A: **Registrate** is already bundled inside Lyra. **GeckoLib 4** is completely optional for Lyra itself and only needs to be installed if another mod you use requires it.

**Q: Does Lyra work with Sodium / Iris or Embeddium / Oculus shaders?**  
A: Yes! Dynamic lighting, HDR bloom, whole-model transparency, and virtual-entity shadows are specifically engineered for **Sodium + Iris** (1.21.1) and **Embeddium + Oculus** (1.20.1), and every visual effect can be toggled or tuned in `lyra-client.toml`.

---

## License

- **License**: **All Rights Reserved (ARR)**
