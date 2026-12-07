package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.util.WeakHashMap;

import javax.annotation.Nullable;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;

import buildcraft.factory.client.render.RenderTank;
import buildcraft.factory.tile.TileTank;
import buildcraft.lib.client.render.fluid.FluidRenderer;
import buildcraft.lib.client.render.fluid.FluidSpriteType;
import buildcraft.lib.compat.RenderCompat;
import buildcraft.lib.fluid.FluidCompatRegistry;
import buildcraft.lib.fluid.FluidSmoother.FluidStackInterp;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * BuildCraft CE 8.0.31's tank renderer stores a live {@link TileTank} on the
 * 26.3 {@code BlockEntityRenderState} and reads that tile again in
 * {@code submit}. Other BCCE renderers (engines) snapshot their visual data
 * during {@code extractRenderState} and never keep the tile.
 *
 * If a pooled render state updates {@code blockPos} / the pose for one tank
 * but still points {@code state.tile} at a neighbour, the neighbour's fluid is
 * drawn inside the other tank. That matches the in-game bug: after placing an
 * empty tank on a filled tank, the liquid appears at the bottom of the top
 * tank and the bottom tank looks empty. Server-side column amounts stay
 * correct; this mixin snapshots the fluid during extract and renders only
 * that snapshot.
 */
@Mixin(value = RenderTank.class, remap = false)
public abstract class RenderTankMixin {
    @Unique
    private static final Vec3 chonkRecipes$MIN = new Vec3(0.13, 0.01, 0.13);
    @Unique
    private static final Vec3 chonkRecipes$MAX = new Vec3(0.86, 0.99, 0.86);
    @Unique
    private static final Vec3 chonkRecipes$MIN_CONNECTED = new Vec3(0.13, 0.0, 0.13);
    @Unique
    private static final Vec3 chonkRecipes$MAX_CONNECTED = new Vec3(0.86, 0.99999, 0.86);
    @Unique
    private static final WeakHashMap<RenderTank.TankRenderState, RenderTankMixin.ChonkTankSnapshot> chonkRecipes$snapshots = new WeakHashMap<>();

    @Inject(
        method = "extractRenderState(Lbuildcraft/factory/tile/TileTank;Lbuildcraft/factory/client/render/RenderTank$TankRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
        at = @At("TAIL")
    )
    private void chonkRecipes$snapshotTank(
        TileTank tile,
        RenderTank.TankRenderState state,
        float partialTick,
        Vec3 cameraPosition,
        @Nullable CrumblingOverlay crumblingOverlay,
        CallbackInfo ci
    ) {
        chonkRecipes$snapshots.remove(state);
        if (tile == null || tile.getLevel() == null) {
            return;
        }
        FluidStackInterp forRender = tile.getFluidForRender(partialTick);
        if (forRender == null || forRender.fluid == null || forRender.fluid.isEmpty() || forRender.amount <= 0.0) {
            return;
        }
        boolean connectedUp = chonkRecipes$isFullyConnected(tile, Direction.UP, partialTick);
        boolean connectedDown = chonkRecipes$isFullyConnected(tile, Direction.DOWN, partialTick);
        int blockLight = state.lightCoords & 240;
        int skyLight = state.lightCoords & 15728640;
        int fluidLight = forRender.fluid.getFluid().getFluidType().getLightLevel(forRender.fluid) << 4;
        int combinedLight = skyLight | Math.max(blockLight, fluidLight);
        chonkRecipes$snapshots.put(
            state,
            new RenderTankMixin.ChonkTankSnapshot(
                forRender.fluid.copy(),
                forRender.amount,
                tile.tank.getCapacity(),
                connectedUp,
                connectedDown,
                combinedLight
            )
        );
    }

    @Inject(
        method = "submit(Lbuildcraft/factory/client/render/RenderTank$TankRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void chonkRecipes$submitSnapshot(
        RenderTank.TankRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState,
        CallbackInfo ci
    ) {
        RenderTankMixin.ChonkTankSnapshot snapshot = chonkRecipes$snapshots.get(state);
        if (snapshot == null) {
            // No fluid captured for this state; cancel so a stale state.tile cannot
            // be drawn at this pose. An empty tank should render nothing.
            ci.cancel();
            return;
        }
        boolean[] sideRender = new boolean[]{true, true, true, true, true, true};
        sideRender[Direction.DOWN.ordinal()] = !snapshot.connectedDown;
        sideRender[Direction.UP.ordinal()] = !snapshot.connectedUp;
        Vec3 min = snapshot.connectedDown ? chonkRecipes$MIN_CONNECTED : chonkRecipes$MIN;
        Vec3 max = snapshot.connectedUp ? chonkRecipes$MAX_CONNECTED : chonkRecipes$MAX;
        collector.submitCustomGeometry(
            poseStack,
            RenderCompat.translucent(),
            (pose, consumer) -> {
                FluidRenderer.vertex.overlay(OverlayTexture.NO_OVERLAY);
                FluidRenderer.renderFluid(
                    FluidSpriteType.STILL,
                    snapshot.fluid,
                    snapshot.amount,
                    snapshot.capacity,
                    min,
                    max,
                    consumer,
                    pose,
                    sideRender,
                    snapshot.combinedLight
                );
            }
        );
        ci.cancel();
    }

    @Unique
    private static boolean chonkRecipes$isFullyConnected(TileTank thisTank, Direction face, float partialTicks) {
        if (thisTank.getLevel() == null) {
            return false;
        }
        var pos = thisTank.getBlockPos().offset(face.getUnitVec3i());
        if (!(thisTank.getLevel().getBlockEntity(pos) instanceof TileTank otherTank)) {
            return false;
        }
        if (!TileTank.canTanksConnect(thisTank, otherTank, face)) {
            return false;
        }
        FluidStackInterp otherRender = otherTank.getFluidForRender(partialTicks);
        FluidStackInterp thisRender = thisTank.getFluidForRender(partialTicks);
        if (otherRender == null
            || thisRender == null
            || otherRender.fluid == null
            || thisRender.fluid == null
            || otherRender.fluid.isEmpty()
            || thisRender.fluid.isEmpty()
            || otherRender.amount <= 0.0) {
            return false;
        }
        if (!FluidCompatRegistry.areEquivalent(otherRender.fluid, thisRender.fluid)) {
            return false;
        }
        if (otherRender.fluid.getFluid().getFluidType().isLighterThanAir()) {
            face = face.getOpposite();
        }
        return otherRender.amount >= otherTank.tank.getCapacity() || face == Direction.UP;
    }

    @Unique
    private record ChonkTankSnapshot(
        FluidStack fluid,
        double amount,
        int capacity,
        boolean connectedUp,
        boolean connectedDown,
        int combinedLight
    ) {
    }
}
