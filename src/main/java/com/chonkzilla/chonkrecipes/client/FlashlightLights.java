package com.chonkzilla.chonkrecipes.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve;

/**
 * Client-only dynamic flashlight sources. Positions are interpolated each frame
 * so falloff can follow the player smoothly. Terrain meshes are marked dirty
 * when a source moves far enough that baked vertex light would look stuck.
 *
 * The packed-light injection (see the client mixins) is original code written
 * for 26.3's LightCoordsUtil smooth (8-bit) packing. It is not a copy of any
 * existing dynamic-lights mod.
 */
@EventBusSubscriber(modid = ChonkRecipes.MODID, value = Dist.CLIENT)
public final class FlashlightLights {
    /** Same visual strength as a torch/glowstone, packed as 15 * 16 = 240. */
    public static final double LUMINANCE = FlashlightCurve.LUMINANCE;
    /** Falloff radius in blocks. Keeps remesh work to nearby sections. */
    public static final double RANGE = FlashlightCurve.RANGE;
    /** Advanced Flashlight Upgrade: full-bright core radius in blocks. */
    public static final double ADVANCED_CORE = FlashlightCurve.ADVANCED_CORE;
    /** Advanced Flashlight Upgrade: distance in blocks where the light reaches zero (3x the base radius). */
    public static final double ADVANCED_RANGE = FlashlightCurve.ADVANCED_RANGE;
    private static final double REMESH_MOVE_THRESHOLD = 0.28;
    /**
     * The advanced light spans far more chunk sections, so it only remeshes after a larger move.
     * Its flat full-bright core hides the small lag; over the falloff band 0.6 blocks is about
     * 0.6 of a light level.
     */
    private static final double ADVANCED_REMESH_MOVE_THRESHOLD = 0.6;
    private static final double SOURCE_Y_OFFSET = 0.25;

    public interface SourceSink {
        /** @param advanced true when the player's strongest enabled flashlight is an Advanced Flashlight Upgrade */
        void accept(Player player, boolean advanced);
    }

    public interface SourceFinder extends BiConsumer<Player, SourceSink> {
    }

    public record Source(double x, double y, double z, boolean advanced) {
        /** Distance from the source at which its light reaches zero. */
        public double range() {
            return advanced ? ADVANCED_RANGE : RANGE;
        }
    }

    private record Holder(int id, boolean advanced) {
    }

    private static volatile List<Source> sources = List.of();
    private static SourceFinder sourceFinder = (player, sink) -> {
    };
    private static List<Holder> holders = List.of();
    private static List<Source> lastRemeshPositions = List.of();

    private FlashlightLights() {
    }

    public static void setSourceFinder(SourceFinder finder) {
        sourceFinder = finder != null ? finder : (player, sink) -> {
        };
    }

    public static List<Source> sources() {
        return sources;
    }

    /**
     * Highest flashlight contribution at a world position, in 0..15 with fractional
     * precision. Distance is measured to the block center so neighboring vertices
     * get a smooth gradient.
     */
    public static double lightAt(double x, double y, double z) {
        List<Source> current = sources;
        if (current.isEmpty()) {
            return 0.0;
        }
        double best = 0.0;
        for (int i = 0, n = current.size(); i < n; i++) {
            Source source = current.get(i);
            double dx = x - source.x;
            double dy = y - source.y;
            double dz = z - source.z;
            double distSq = dx * dx + dy * dy + dz * dz;
            double range = source.range();
            if (distSq >= range * range) {
                continue;
            }
            double level = levelAt(Math.sqrt(distSq), source.advanced);
            if (level > best) {
                best = level;
            }
        }
        return best;
    }

    /**
     * Light level (0..15) at a distance from one source. The base flashlight fades linearly from 15
     * at the source to 0 at {@link #RANGE}. The advanced one stays at 15 out to {@link #ADVANCED_CORE}
     * and then fades with a smoothstep curve to 0 at {@link #ADVANCED_RANGE}.
     */
    public static double levelAt(double dist, boolean advanced) {
        return FlashlightCurve.levelAt(dist, advanced);
    }

    /** Raises the block component of a packed light value if the flashlight is brighter. */
    public static int applyToPacked(int packed, BlockPos pos) {
        List<Source> current = sources;
        if (current.isEmpty()) {
            return packed;
        }
        double dynamic = lightAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        if (dynamic <= 0.0) {
            return packed;
        }
        int dynamicSmooth = Mth.clamp((int) Math.round(dynamic * 16.0), 0, 240);
        int blockSmooth = LightCoordsUtil.smoothBlock(packed);
        if (dynamicSmooth <= blockSmooth) {
            return packed;
        }
        return LightCoordsUtil.smoothPack(dynamicSmooth, LightCoordsUtil.smoothSky(packed));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            if (!sources.isEmpty() || !holders.isEmpty()) {
                sources = List.of();
                holders = List.of();
                lastRemeshPositions = List.of();
            }
            return;
        }
        rescanHolders(level);
        remeshIfNeeded(minecraft);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        sources = List.of();
        holders = List.of();
        lastRemeshPositions = List.of();
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || holders.isEmpty()) {
            if (!sources.isEmpty()) {
                sources = List.of();
            }
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        sources = List.copyOf(positionsOf(level, holders, partialTick));
    }

    private static void rescanHolders(ClientLevel level) {
        List<Holder> next = new ArrayList<>();
        for (Player player : level.players()) {
            boolean[] found = {false};
            boolean[] advanced = {false};
            sourceFinder.accept(player, (p, adv) -> {
                found[0] = true;
                advanced[0] = adv;
            });
            if (found[0]) {
                next.add(new Holder(player.getId(), advanced[0]));
            }
        }
        holders = List.copyOf(next);
        // Keep a tick-accurate snapshot so remesh and mid-tick lookups have a position
        // even before the next render frame interpolates.
        sources = List.copyOf(positionsOf(level, holders, 1.0f));
    }

    private static List<Source> positionsOf(ClientLevel level, List<Holder> list, float partialTick) {
        List<Source> next = new ArrayList<>(list.size());
        for (int i = 0, n = list.size(); i < n; i++) {
            Holder holder = list.get(i);
            var entity = level.getEntity(holder.id);
            if (!(entity instanceof Player player)) {
                continue;
            }
            Vec3 pos = player.getEyePosition(partialTick);
            next.add(new Source(pos.x, pos.y - SOURCE_Y_OFFSET, pos.z, holder.advanced));
        }
        return next;
    }

    private static void remeshIfNeeded(Minecraft minecraft) {
        List<Source> current = sources;
        if (current.isEmpty()) {
            if (!lastRemeshPositions.isEmpty()) {
                dirtyAround(minecraft, lastRemeshPositions);
                lastRemeshPositions = List.of();
            }
            return;
        }
        boolean moved = current.size() != lastRemeshPositions.size();
        if (!moved) {
            for (int i = 0; i < current.size(); i++) {
                Source now = current.get(i);
                Source prev = lastRemeshPositions.get(i);
                double dx = now.x - prev.x;
                double dy = now.y - prev.y;
                double dz = now.z - prev.z;
                double threshold = now.advanced ? ADVANCED_REMESH_MOVE_THRESHOLD : REMESH_MOVE_THRESHOLD;
                if (now.advanced != prev.advanced
                        || dx * dx + dy * dy + dz * dz >= threshold * threshold) {
                    moved = true;
                    break;
                }
            }
        }
        if (!moved && !lastRemeshPositions.isEmpty()) {
            return;
        }
        if (!lastRemeshPositions.isEmpty()) {
            dirtyAround(minecraft, lastRemeshPositions);
        }
        dirtyAround(minecraft, current);
        lastRemeshPositions = current;
    }

    private static void dirtyAround(Minecraft minecraft, List<Source> list) {
        if (minecraft.levelExtractor == null) {
            return;
        }
        for (Source source : list) {
            double range = source.range();
            int minX = SectionPos.blockToSectionCoord(Mth.floor(source.x - range));
            int minY = SectionPos.blockToSectionCoord(Mth.floor(source.y - range));
            int minZ = SectionPos.blockToSectionCoord(Mth.floor(source.z - range));
            int maxX = SectionPos.blockToSectionCoord(Mth.floor(source.x + range));
            int maxY = SectionPos.blockToSectionCoord(Mth.floor(source.y + range));
            int maxZ = SectionPos.blockToSectionCoord(Mth.floor(source.z + range));
            minecraft.levelExtractor.setSectionRangeDirty(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}
