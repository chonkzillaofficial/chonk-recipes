package com.chonkzilla.chonkrecipes.mixin.bcce;

import buildcraft.lib.misc.data.AverageInt;
import buildcraft.transport.pipe.flow.PipeFlowForgeEnergy;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.objectweb.asm.Opcodes;

/**
 * BuildCraft CE 8.0.31 counts energy pulled from an adjacent tile twice on the pulling side of the pipe:
 * {@code tryExtractPower} pushes the extracted amount into that side's {@code powerAverage}, and the
 * routing loop in {@code onTick} later pushes the same amount as the "input" of the transfer. The
 * display value ({@code sqrt(average / maxPower)}) therefore reaches {@code sqrt(2)} at full flow, and
 * the client renderer, which assumes 0..1, shrinks that side's arm so it detaches from the centre of
 * the pipe. Drop the extraction-time push so the routing loop is the only accounting, as in BuildCraft 1.12.
 */
@Mixin(value = PipeFlowForgeEnergy.class, remap = false)
public abstract class PipeFlowForgeEnergyMixin {
    @Redirect(
        method = "tryExtractPower(ILnet/minecraft/core/Direction;)I",
        at = @At(value = "INVOKE", target = "Lbuildcraft/lib/misc/data/AverageInt;push(I)V")
    )
    private void chonkRecipes$skipDuplicateInputPush(AverageInt average, int value) {
    }

    /**
     * Second defect in the same method: the extraction arm is the INPUT arm of the pipe, and the routing loop in
     * `onTick` already labels input arms `OUT` (the renderer's scroll direction is the opposite of the name).
     * `tryExtractPower` then overwrites that arm with `IN` later in the same tick (BuildCraft 1.12 never touched
     * `displayFlow` here), so the arm next to the source scrolls toward the source and, because the two
     * arms of a straight pipe then cancel, the centre cube does not scroll at all.
     */
    @Redirect(
        method = "tryExtractPower(ILnet/minecraft/core/Direction;)I",
        at = @At(
            value = "FIELD",
            target = "Lbuildcraft/transport/pipe/flow/PipeFlowForgeEnergy$Section;displayFlow:Lbuildcraft/transport/pipe/flow/PipeFlowForgeEnergy$EnumFlow;",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void chonkRecipes$keepInputArmFlowDirection(PipeFlowForgeEnergy.Section section, PipeFlowForgeEnergy.EnumFlow flow) {
    }
}
