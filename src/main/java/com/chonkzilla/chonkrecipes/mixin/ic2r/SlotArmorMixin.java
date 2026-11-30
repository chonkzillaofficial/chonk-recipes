package com.chonkzilla.chonkrecipes.mixin.ic2r;

import me.kenny.ic2r.core.slot.SlotArmor;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * IC2R 26.3.11's armor slot (BatBox/MFE/etc. GUIs) decides placement with
 * {@code stack.getEquipmentSlot() == armorType}. In 26.3 that NeoForge hook is deprecated and
 * returns null for every normal armor item (they use the Equippable component), so nothing could be
 * placed. Use the same check vanilla's own armor slot uses: {@code stack.canEquip(slot, owner)}.
 */
@Mixin(value = SlotArmor.class, remap = false)
public abstract class SlotArmorMixin extends Slot {
    @Shadow
    @Final
    private EquipmentSlot armorType;

    private SlotArmorMixin(Container container, int slot, int x, int y) {
        super(container, slot, x, y);
    }

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$useEquippableCheck(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(stack.canEquip(this.armorType, ((Inventory) this.container).player));
    }
}
