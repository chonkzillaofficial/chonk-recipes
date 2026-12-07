package com.chonkzilla.chonkrecipes.mixin.bcce;

import buildcraft.lib.misc.data.AverageInt;
import buildcraft.transport.pipe.flow.PipeFlowPower;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.objectweb.asm.Opcodes;

/**
 * Kinesis (MJ) twin of {@link PipeFlowForgeEnergyMixin}: {@code tryExtractPower} and the routing loop both
 * push the same extracted energy into the pulling side's {@code powerAverage}.
 */
@Mixin(value = PipeFlowPower.class, remap = false)
public abstract class PipeFlowPowerMixin {
    @Redirect(
        method = "tryExtractPower(JLnet/minecraft/core/Direction;)J",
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
        method = "tryExtractPower(JLnet/minecraft/core/Direction;)J",
        at = @At(
            value = "FIELD",
            target = "Lbuildcraft/transport/pipe/flow/PipeFlowPower$Section;displayFlow:Lbuildcraft/transport/pipe/flow/PipeFlowPower$EnumFlow;",
            opcode = Opcodes.PUTFIELD
        )
    )
    private void chonkRecipes$keepInputArmFlowDirection(PipeFlowPower.Section section, PipeFlowPower.EnumFlow flow) {
    }
}
