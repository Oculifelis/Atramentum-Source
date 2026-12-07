package com.oculifelis.atramentum.compat.jade;

import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.grammar.Grammar;
import com.oculifelis.atramentum.item.VellumData;
import com.oculifelis.atramentum.place.WrittenPlace;
import com.oculifelis.atramentum.place.WrittenPlaces;
import com.oculifelis.atramentum.trace.ClientTraceCache;
import com.oculifelis.atramentum.trace.TraceStore;
import com.oculifelis.atramentum.trace.TraceSync;
import com.oculifelis.atramentum.trace.Traces;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * A Written Place on the looked-at face shows its sentence, reach and ink left. With the Reading Glass on, the block
 * also shows up to four traces of its cell, strongest first.
 */
@WailaPlugin
public final class AtramentumJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, Block.class);
    }

    private enum Provider implements IBlockComponentProvider {
        INSTANCE;

        private static final Identifier UID = Atramentum.id("traces");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            WrittenPlace place = WrittenPlaces.at(mc.level, accessor.getPosition(), accessor.getSide());
            if (place != null) {
                Grammar.Parsed p = place.parse();
                tooltip.add(p.describe());
                if (p.ok()) {
                    tooltip.add(Component.translatable("jade.atramentum.place",
                        JeiNum.num(Tables.place(p.tier()).radius()),
                        JeiNum.num(place.inkLeft(mc.level.getGameTime()) / 24000.0)).withStyle(ChatFormatting.GRAY));
                }
            }
            if (!TraceSync.wearsGlass(mc.player)) return;
            TraceStore store = ClientTraceCache.get(ChunkPos.pack(accessor.getPosition()));
            if (store == null) return;
            List<TraceStore.Reading> readings = store.read(TraceStore.cell(accessor.getPosition()),
                Traces.HALF_LIFE, mc.level.getGameTime());
            int shown = 0;
            for (TraceStore.Reading r : readings) {
                if (shown >= 4) break;
                int tier = Tables.tierIndex(r.strength());
                Component tierName = tier < 0 ? Component.translatable("atramentum.tier.below")
                    : Component.translatable("atramentum.tier." + Tables.tier(tier).name());
                tooltip.add(Component.translatable("jade.atramentum.trace",
                        source(r.kind()),
                        String.valueOf((int) Math.floor(r.strength())), tierName)
                    .withStyle(tier < 0 ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY));
                shown++;
            }
        }

        private static Component source(String kind) {
            Tables.Kind k = Tables.kind(kind);
            return Component.translatableWithFallback(VellumData.wordKey(kind) + ".source", k == null ? kind : k.word());
        }

        /** Short number text: at most one decimal. */
        private static final class JeiNum {
            static String num(double d) {
                return d == Math.floor(d) ? String.valueOf((long) d) : String.format(java.util.Locale.ROOT, "%.1f", d);
            }
        }

        @Override
        public Identifier getUid() {
            return UID;
        }
    }
}
