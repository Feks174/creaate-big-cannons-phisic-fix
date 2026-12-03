package dev.feks.cbccompactmountfix;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(CbcCompactMountFix.MOD_ID)
public final class CbcCompactMountFix {

    public static final String MOD_ID = "cbccompactmountfix";

    public CbcCompactMountFix(IEventBus modEventBus) {
        // Логики нет: весь фикс работает через mixin, класс нужен только как точка входа мода.
    }
}
