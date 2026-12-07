package com.oculifelis.atramentum.compat.lararium;

import com.oculifelis.atramentum.trace.Rooms;
import com.oculifelis.lararium.HollowHeartEntity;
import com.oculifelis.lararium.HollowHomes;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;

/** Lararium's hollow hearts as lived-in rooms. Only loaded when Lararium is present. */
public final class LarariumRooms {
    private LarariumRooms() {}

    public static void init() {
        Rooms.addFinder(LarariumRooms::find);
    }

    private static List<Rooms.Room> find(ServerLevel level) {
        List<Rooms.Room> out = new ArrayList<>();
        for (HollowHeartEntity heart : HollowHomes.in(level)) {
            if (heart.isRemoved()) continue;
            out.add(new Rooms.Room(heart.getBlockPos(), heart.awake(), heart.form().name().toLowerCase(Locale.ROOT), heart.owner(),
                heart::contains));
        }
        return out;
    }
}
