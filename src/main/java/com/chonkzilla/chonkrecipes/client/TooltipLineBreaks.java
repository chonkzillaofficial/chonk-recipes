package com.chonkzilla.chonkrecipes.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.datafixers.util.Either;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Minecraft/NeoForge only honour \n in a tooltip line when the tooltip is already too wide for the
 * screen; otherwise the whole text is drawn as one long line. The engineered pipe descriptions in
 * the lang file are split with \n into ~50 character lines, so split any tooltip line containing
 * \n into one tooltip element per line (keeping each part's style) before the tooltip is laid out.
 */
public final class TooltipLineBreaks {
    private TooltipLineBreaks() {}

    public static void registerClient() {
        NeoForge.EVENT_BUS.register(TooltipLineBreaks.class);
    }

    @SubscribeEvent
    public static void onGatherComponents(RenderTooltipEvent.GatherComponents event) {
        List<Either<FormattedText, TooltipComponent>> elements = event.getTooltipElements();
        boolean any = elements.stream().anyMatch(e -> e.left().map(t -> t.getString().indexOf('\n') >= 0).orElse(false));
        if (!any) {
            return;
        }
        List<Either<FormattedText, TooltipComponent>> out = new ArrayList<>();
        for (Either<FormattedText, TooltipComponent> element : elements) {
            FormattedText text = element.left().orElse(null);
            if (text == null || text.getString().indexOf('\n') < 0) {
                out.add(element);
                continue;
            }
            for (Component line : splitLines(text)) {
                out.add(Either.left(line));
            }
        }
        elements.clear();
        elements.addAll(out);
    }

    public static List<Component> splitLines(FormattedText text) {
        List<Component> lines = new ArrayList<>();
        List<MutableComponent> current = new ArrayList<>();
        current.add(Component.empty());
        text.visit((style, part) -> {
            String[] pieces = part.split("\n", -1);
            for (int i = 0; i < pieces.length; i++) {
                if (i > 0) {
                    current.add(Component.empty());
                }
                if (!pieces[i].isEmpty()) {
                    MutableComponent line = current.get(current.size() - 1);
                    line.append(Component.literal(pieces[i]).withStyle(style));
                }
            }
            return Optional.empty();
        }, net.minecraft.network.chat.Style.EMPTY);
        lines.addAll(current);
        return lines;
    }
}
