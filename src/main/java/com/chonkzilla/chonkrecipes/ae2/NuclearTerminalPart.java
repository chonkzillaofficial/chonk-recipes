package com.chonkzilla.chonkrecipes.ae2;

import appeng.api.networking.IGrid;
import appeng.api.parts.IPartItem;
import appeng.parts.reporting.AbstractDisplayPart;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * AE2 Nuclear Terminal display part. Discovers all Reactor Links on the connected ME grid and opens
 * the Nuclear Terminal GUI for telemetry, 6x9 grid access, remote on/off, overheat shutoff, and auto-refill.
 */
public class NuclearTerminalPart extends AbstractDisplayPart {
    public NuclearTerminalPart(IPartItem<?> partItem) {
        super(partItem, true);
    }

    @Override
    public boolean onUseWithoutItem(Player player, Vec3 pos) {
        if (!isClientSide() && player instanceof ServerPlayer sp) {
            open(sp);
        }
        return true;
    }

    public void open(ServerPlayer sp) {
        sp.openMenu(
            new SimpleMenuProvider(
                (id, inv, p) -> new NuclearTerminalMenu(id, inv, this),
                Component.translatable("item.chonk_recipes.nuclear_terminal")
            ),
            buf -> {
                buf.writeBlockPos(getBlockEntity().getBlockPos());
                buf.writeEnum(getSide());
            }
        );
    }

    public @Nullable IGrid onlineGrid() {
        if (!getMainNode().isActive()) {
            return null;
        }
        return getMainNode().getGrid();
    }

    /**
     * Lists all ReactorLinkPart instances on this terminal's active ME network in deterministic order.
     */
    public List<ReactorLinkPart> listReactorLinks() {
        IGrid grid = onlineGrid();
        if (grid == null) {
            return List.of();
        }
        List<ReactorLinkPart> list = new ArrayList<>();
        for (ReactorLinkPart link : grid.getMachines(ReactorLinkPart.class)) {
            if (link.getBlockEntity() != null) {
                list.add(link);
            }
        }
        list.sort(Comparator
            .comparing((ReactorLinkPart l) -> l.displayName().toLowerCase())
            .thenComparingInt(l -> l.getBlockEntity().getBlockPos().getX())
            .thenComparingInt(l -> l.getBlockEntity().getBlockPos().getY())
            .thenComparingInt(l -> l.getBlockEntity().getBlockPos().getZ())
            .thenComparingInt(l -> l.getSide().ordinal()));
        return list;
    }
}
