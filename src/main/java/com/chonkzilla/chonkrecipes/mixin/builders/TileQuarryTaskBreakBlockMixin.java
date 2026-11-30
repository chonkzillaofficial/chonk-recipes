package com.chonkzilla.chonkrecipes.mixin.builders;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import com.chonkzilla.chonkrecipes.quarry.QuarryBreakContext;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.authlib.GameProfile;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Marks the owning quarry position while the quarry actually harvests a block,
 * so Experience Still can capture XP from {@code BlockDropsEvent}.
 */
@Mixin(targets = "buildcraft.builders.tile.TileQuarry$TaskBreakBlock", remap = false)
public abstract class TileQuarryTaskBreakBlockMixin {
    @WrapOperation(
        method = "finish",
        at = @At(
            value = "INVOKE",
            target = "Lbuildcraft/lib/misc/BlockUtil;breakBlockAndGetDrops(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/authlib/GameProfile;Z)Ljava/util/Optional;"
        )
    )
    private Optional<List<ItemStack>> chonkRecipes$markQuarryBreak(
        ServerLevel world,
        BlockPos pos,
        ItemStack tool,
        GameProfile owner,
        boolean grabAll,
        Operation<Optional<List<ItemStack>>> original
    ) {
        BlockPos quarryPos = chonkRecipes$quarryPos();
        if (quarryPos != null) {
            QuarryBreakContext.enter(quarryPos);
        }
        try {
            return original.call(world, pos, tool, owner, grabAll);
        } finally {
            QuarryBreakContext.exit();
        }
    }

    private @org.jspecify.annotations.Nullable BlockPos chonkRecipes$quarryPos() {
        try {
            Field field = this.getClass().getDeclaredField("this$0");
            field.setAccessible(true);
            Object outer = field.get(this);
            if (outer instanceof BlockEntity blockEntity) {
                return blockEntity.getBlockPos();
            }
        } catch (ReflectiveOperationException ignored) {
        }
        return null;
    }
}
