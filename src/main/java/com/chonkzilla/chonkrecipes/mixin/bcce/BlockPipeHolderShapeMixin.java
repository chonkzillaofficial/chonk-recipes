package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.lang.reflect.Constructor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.FilterExpanderGeometry;

import buildcraft.transport.block.BlockPipeHolder;
import buildcraft.transport.pipe.Pipe;
import buildcraft.transport.tile.TilePipeHolder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Collision, selection and wrench hit boxes must match the 10/16 housing on
 * engineered pipes and Filter-Expander-wrapped Diamond Sorting Pipes.
 * BuildCraft caches connection shapes by distance only, so thick-center pipes
 * get their own shapes here and never enter that 8/16 cache.
 */
@Mixin(value = BlockPipeHolder.class, remap = false)
public abstract class BlockPipeHolderShapeMixin {
    @Unique
    private static Constructor<?> chonkRecipes$shapeDataCtor;

    @Unique
    private static boolean chonkRecipes$hasThickCenter(Pipe pipe) {
        return EngineeredPipeGeometry.isEngineeredPipe(pipe) || FilterExpanderGeometry.isExpandedDiamondPipe(pipe);
    }

    @Inject(method = "getCachedConnectionShapes", at = @At("HEAD"), cancellable = true)
    private static void chonkRecipes$engineeredShapes(Pipe pipe, CallbackInfoReturnable<Object> cir) {
        if (!chonkRecipes$hasThickCenter(pipe)) {
            return;
        }
        try {
            if (chonkRecipes$shapeDataCtor == null) {
                Class<?> cls = Class.forName("buildcraft.transport.block.BlockPipeHolder$PipeShapeData");
                Constructor<?> ctor = cls.getDeclaredConstructor(VoxelShape.class, VoxelShape[].class);
                ctor.setAccessible(true);
                chonkRecipes$shapeDataCtor = ctor;
            }
            cir.setReturnValue(chonkRecipes$shapeDataCtor.newInstance(
                EngineeredPipeGeometry.combined(pipe),
                EngineeredPipeGeometry.faces(pipe)
            ));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not build thick pipe collision shapes", e);
        }
    }

    @Inject(method = "getAllShape", at = @At("RETURN"))
    private void chonkRecipes$engineeredAllShape(BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape[]> cir) {
        TilePipeHolder tile = BlockPipeHolder.getPipe(world, pos, false);
        if (tile == null || !chonkRecipes$hasThickCenter(tile.getPipe())) {
            return;
        }
        VoxelShape[] result = cir.getReturnValue();
        if (result == null || result.length == 0) {
            return;
        }
        result[0] = EngineeredPipeGeometry.BOX_CENTER;
        VoxelShape[] faces = EngineeredPipeGeometry.faces(tile.getPipe());
        for (Direction face : Direction.values()) {
            int i = face.get3DDataValue() + 1;
            if (i < result.length) {
                result[i] = faces[face.get3DDataValue()];
            }
        }
    }

    @Inject(method = "computSubhit", at = @At("RETURN"), cancellable = true)
    private static void chonkRecipes$engineeredHitFacing(TilePipeHolder tile, Vec3 inside, int octant, CallbackInfoReturnable<Integer> cir) {
        if (tile == null || !chonkRecipes$hasThickCenter(tile.getPipe())) {
            return;
        }
        Integer value = cir.getReturnValue();
        if (value != null && value >= 0 && value <= 6) {
            cir.setReturnValue(EngineeredPipeGeometry.hitFacing(inside));
        }
    }
}
