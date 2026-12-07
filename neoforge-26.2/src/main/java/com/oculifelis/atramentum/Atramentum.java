package com.oculifelis.atramentum;

import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.effect.ModEffects;
import com.oculifelis.atramentum.grammar.Effects;
import com.oculifelis.atramentum.item.ModItems;
import com.oculifelis.atramentum.place.WrittenPlaces;
import com.oculifelis.atramentum.test.AtramentumTests;
import com.oculifelis.atramentum.trace.TraceSources;
import com.oculifelis.atramentum.trace.TraceSync;
import com.oculifelis.atramentum.trace.Traces;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(Atramentum.ID)
public final class Atramentum {
    public static final String ID = "atramentum";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    public Atramentum(IEventBus bus) {
        Tables.init();
        com.oculifelis.atramentum.block.ModBlocks.init(bus);
        ModItems.init(bus);
        ModEffects.init(bus);
        WrittenPlaces.init(bus);
        Traces.init(bus);
        TraceSources.init();
        com.oculifelis.atramentum.trace.Ancient.init();
        TraceSync.init(bus);
        Effects.init(bus);
        com.oculifelis.atramentum.compat.lararium.LarariumCompat.init(bus);
        com.oculifelis.atramentum.compat.Hooks.init();
        AtramentumTests.init(bus);
    }
}
