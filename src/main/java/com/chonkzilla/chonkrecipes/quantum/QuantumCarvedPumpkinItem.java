package com.chonkzilla.chonkrecipes.quantum;

import me.kenny.ic2r.core.item.armor.ItemArmorQuantumSuit;
import me.kenny.ic2r.core.ref.Ic2rArmorMaterials;

import net.minecraft.world.entity.EquipmentSlot;

/**
 * Quantum Carved Pumpkin: an IC2R Quantum Helmet wearing a carved pumpkin shell
 * (Stealth Carbon &amp; Cyan). Extending {@link ItemArmorQuantumSuit} keeps every
 * Quantum Helmet behaviour unchanged: EU storage and charging, damage absorption,
 * water breathing, tin-can feeding, debuff curing, night vision and the IC2R HUD.
 *
 * <p>The carved-pumpkin look and effects live in its default components, which
 * {@link QuantumPumpkin#modifyDefaultComponents} sets: a head equippable without an
 * armour asset (so the 3D cube item model is drawn on the head instead of the
 * Quantum helmet shell) and without a camera overlay, plus the carved pumpkin's
 * -100% waypoint transmit range modifier.
 */
public class QuantumCarvedPumpkinItem extends ItemArmorQuantumSuit {
    public QuantumCarvedPumpkinItem(Properties properties) {
        super(Ic2rArmorMaterials.QUANTUM_SUIT, EquipmentSlot.HEAD, properties);
    }
}
