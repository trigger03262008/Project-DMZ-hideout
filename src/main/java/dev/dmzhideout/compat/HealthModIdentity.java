package dev.dmzhideout.compat;

import net.minecraftforge.fml.ModList;

/** Health Forge identity changed in 1.1.17; persistent item IDs remain dmzcore:*. */
public final class HealthModIdentity {
    public static String resolve(String id) {
        if ("dmzcore".equals(id) || "dmzhealth".equals(id))
            return ModList.get().isLoaded("dmzhealth") ? "dmzhealth" : "dmzcore";
        return id;
    }
    public static boolean isLoaded(String id) {
        return ModList.get().isLoaded(resolve(id));
    }
    private HealthModIdentity() {}
}
