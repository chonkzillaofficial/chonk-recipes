package com.chonkzilla.chonkrecipes.ae2;

import appeng.api.parts.PartHelper;
import appeng.items.parts.PartItem;
import me.kenny.ic2r.core.block.reactor.tileentity.TileEntityNuclearReactorElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Reactor Link cable part item. Prevents attaching two Reactor Links to the same IC2R Nuclear Reactor
 * (whether on the core block or any of its adjacent chambers).
 */
public class ReactorLinkItem extends PartItem<ReactorLinkPart> {
    public ReactorLinkItem(Item.Properties properties) {
        super(properties, ReactorLinkPart.class, ReactorLinkPart::new);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockPos host;
        Direction side;
        if (PartHelper.getPartHost(level, clicked) != null) {
            host = clicked;
            side = face;
        } else {
            host = clicked.relative(face);
            side = face.getOpposite();
        }
        TileEntityNuclearReactorElectric reactor = ReactorTarget.findReactor(level, host.relative(side));
        if (reactor != null) {
            BlockPos existing = ReactorLinkPart.findExistingLink(level, reactor, null);
            if (existing != null) {
                if (!level.isClientSide() && context.getPlayer() != null) {
                    context.getPlayer().sendOverlayMessage(Component.translatable(
                        "message.chonk_recipes.reactor_link.duplicate",
                        existing.getX(), existing.getY(), existing.getZ()
                    ));
                }
                return InteractionResult.FAIL;
            }
        }
        return super.useOn(context);
    }
}
