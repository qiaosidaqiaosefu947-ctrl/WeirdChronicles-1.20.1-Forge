package com.weirdchronicles.client;

import com.weirdchronicles.WeirdChroniclesMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

/**
 * Book opening is now coordinated server-side in ActiveItemAndProjectileService
 * so first-time right-click main0 dialogue is never clobbered by WeirdChroniclesInfoScreen.
 */
@Mod.EventBusSubscriber(modid = WeirdChroniclesMod.MOD_ID, value = Dist.CLIENT)
public final class ClientBookOpenHandler {
    private ClientBookOpenHandler() {}
}
