package com.oculifelis.atramentum.compat.lararium;

import com.oculifelis.atramentum.Atramentum;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/**
 * Lararium compat. The Keep, Ward and Wake kinds, their sources and sentences live in a built-in datapack inside the jar,
 * packs/lararium, added only when Lararium is installed (or {@code -Datramentum.rooms=true} in test runs). The room finder
 * that reads Lararium's hearts is only class-loaded when Lararium itself is present.
 */
public final class LarariumCompat {
    private LarariumCompat() {}

    public static boolean lararium() {
        return ModList.get().isLoaded("lararium");
    }

    public static boolean packOn() {
        return lararium() || Boolean.getBoolean("atramentum.rooms");
    }

    public static void init(IEventBus bus) {
        bus.addListener(LarariumCompat::addPacks);
        if (lararium()) LarariumRooms.init();
    }

    private static void addPacks(AddPackFindersEvent e) {
        if (e.getPackType() != PackType.SERVER_DATA || !packOn()) return;
        e.addPackFinders(Atramentum.id("packs/lararium"), PackType.SERVER_DATA, Component.literal("Atramentum: Lararium rooms"),
            PackSource.BUILT_IN, true, Pack.Position.TOP);
    }
}
