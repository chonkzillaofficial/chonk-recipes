package com.chonkzilla.chonkrecipes.mixin.bcce;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondContainer;
import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;
import com.mojang.blaze3d.vertex.PoseStack;

import buildcraft.lib.gui.GuiBC8;
import buildcraft.lib.gui.GuiIcon;
import buildcraft.lib.gui.help.GuiHelpUtil;
import buildcraft.transport.container.ContainerDiamondPipe;
import buildcraft.transport.gui.GuiDiamondPipe;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

@Mixin(value = GuiDiamondPipe.class, remap = false)
public abstract class GuiDiamondPipeMixin extends GuiBC8<ContainerDiamondPipe> {
    @Unique
    private static final int CHONK_EXPANDED_WIDTH = 247;
    @Unique
    private static final int CHONK_EXPANDED_HEIGHT = 225;
    @Unique
    private static final int CHONK_INV_LABEL_X = 44;
    @Unique
    private static final Identifier CHONK_EXPANDED_TEXTURE = Identifier.fromNamespaceAndPath(
        ChonkRecipes.MODID, "textures/gui/diamond_pipe_expanded.png"
    );
    @Unique
    private static final GuiIcon CHONK_EXPANDED_ICON = new GuiIcon(
        CHONK_EXPANDED_TEXTURE, 0.0, 0.0, CHONK_EXPANDED_WIDTH, CHONK_EXPANDED_HEIGHT
    );

    protected GuiDiamondPipeMixin(ContainerDiamondPipe container, Inventory inv, Component title) {
        super(container, inv, title);
    }

    @Unique
    private boolean chonkRecipes$isExpanded() {
        return this.container instanceof ExpandedDiamondContainer expanded && expanded.chonkRecipes$isExpanded();
    }

    @ModifyArgs(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lbuildcraft/lib/gui/GuiBC8;<init>(Lbuildcraft/lib/gui/MenuBC_Neptune;Lnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/network/chat/Component;II)V"
        )
    )
    private static void chonkRecipes$widenSuperWidth(Args args) {
        Object container = args.get(0);
        if (container instanceof ExpandedDiamondContainer expanded && expanded.chonkRecipes$isExpanded()) {
            args.set(3, CHONK_EXPANDED_WIDTH);
        }
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void chonkRecipes$addExpandedHelpSlots(ContainerDiamondPipe container, Inventory inv, Component title, CallbackInfo ci) {
        if (this.chonkRecipes$isExpanded()) {
            GuiHelpUtil.addSlots(
                this.mainGui,
                8 + 9 * 18,
                18,
                ExpandedDiamondPipe.EXTRA_SLOTS_PER_SIDE,
                ExpandedDiamondPipe.SIDE_COUNT,
                "buildcraft.help.pipe.diamond.filters.title",
                -10048769,
                "buildcraft.help.pipe.diamond.filters.desc"
            );
        }
    }

    @Inject(method = "drawBackgroundLayer", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$drawExpandedBackground(PoseStack poseStack, int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (this.chonkRecipes$isExpanded()) {
            GuiGraphicsExtractor graphics = this.getActiveGraphics();
            CHONK_EXPANDED_ICON.drawAt(graphics, this.mainGui.rootElement);
            ci.cancel();
        }
    }

    @Inject(method = "drawForegroundLayer", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$drawExpandedForeground(PoseStack poseStack, int mouseX, int mouseY, CallbackInfo ci) {
        if (this.chonkRecipes$isExpanded()) {
            GuiGraphicsExtractor graphics = this.getActiveGraphics();
            double rootX = this.mainGui.rootElement.getX();
            double rootY = this.mainGui.rootElement.getY();
            graphics.text(
                this.font,
                Component.translatable("gui.pipes.emerald.title"),
                (int) (rootX + 8.0),
                (int) (rootY + 6.0),
                -12566464,
                false
            );
            graphics.text(
                this.font,
                Component.translatable("gui.inventory"),
                (int) (rootX + CHONK_INV_LABEL_X),
                (int) (rootY + CHONK_EXPANDED_HEIGHT - 97.0),
                -12566464,
                false
            );
            ci.cancel();
        }
    }
}
