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
    public static final double LUMINANCE = 15.0;
    /** Falloff radius in blocks. Keeps remesh work to nearby sections. */
    public static final double RANGE = 7.75;
    private static final double RANGE_SQ = RANGE * RANGE;
    private static final double REMESH_MOVE_THRESHOLD = 0.28;
    private static final double SOURCE_Y_OFFSET = 0.25;

    public interface SourceSink {
        void accept(Player player);
    }

    public interface SourceFinder extends BiConsumer<Player, SourceSink> {
    }

    public record Source(double x, double y, double z) {
    }

    private static volatile List<Source> sources = List.of();
    private static SourceFinder sourceFinder = (player, sink) -> {
    };
    private static List<Integer> holderIds = List.of();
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
            if (distSq >= RANGE_SQ) {
                continue;
            }
            double level = (1.0 - Math.sqrt(distSq) / RANGE) * LUMINANCE;
            if (level > best) {
                best = level;
            }
        }
        return best;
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
            if (!sources.isEmpty() || !holderIds.isEmpty()) {
                sources = List.of();
                holderIds = List.of();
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
        holderIds = List.of();
        lastRemeshPositions = List.of();
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || holderIds.isEmpty()) {
            if (!sources.isEmpty()) {
                sources = List.of();
            }
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        sources = List.copyOf(positionsOf(level, holderIds, partialTick));
    }

    private static void rescanHolders(ClientLevel level) {
        List<Integer> next = new ArrayList<>();
        for (Player player : level.players()) {
            boolean[] found = {false};
            sourceFinder.accept(player, p -> found[0] = true);
            if (found[0]) {
                next.add(player.getId());
            }
        }
        holderIds = List.copyOf(next);
        // Keep a tick-accurate snapshot so remesh and mid-tick lookups have a position
        // even before the next render frame interpolates.
        sources = List.copyOf(positionsOf(level, holderIds, 1.0f));
    }

    private static List<Source> positionsOf(ClientLevel level, List<Integer> ids, float partialTick) {
        List<Source> next = new ArrayList<>(ids.size());
        for (int i = 0, n = ids.size(); i < n; i++) {
            var entity = level.getEntity(ids.get(i));
            if (!(entity instanceof Player player)) {
                continue;
            }
            Vec3 pos = player.getEyePosition(partialTick);
            next.add(new Source(pos.x, pos.y - SOURCE_Y_OFFSET, pos.z));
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
                if (dx * dx + dy * dy + dz * dz >= REMESH_MOVE_THRESHOLD * REMESH_MOVE_THRESHOLD) {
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
            int minX = SectionPos.blockToSectionCoord(Mth.floor(source.x - RANGE));
            int minY = SectionPos.blockToSectionCoord(Mth.floor(source.y - RANGE));
            int minZ = SectionPos.blockToSectionCoord(Mth.floor(source.z - RANGE));
            int maxX = SectionPos.blockToSectionCoord(Mth.floor(source.x + RANGE));
            int maxY = SectionPos.blockToSectionCoord(Mth.floor(source.y + RANGE));
            int maxZ = SectionPos.blockToSectionCoord(Mth.floor(source.z + RANGE));
            minecraft.levelExtractor.setSectionRangeDirty(minX, minY, minZ, maxX, maxY, maxZ);
        }
    }
}
