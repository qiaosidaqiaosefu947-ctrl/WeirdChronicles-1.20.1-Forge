package com.weirdchronicles.client;

import com.weirdchronicles.client.screen.WeirdChroniclesInfoScreen;
import com.weirdchronicles.client.screen.WeirdIncreaseScreen;
import com.weirdchronicles.client.screen.WeirdStoreScreen;
import net.minecraft.client.Minecraft;

public final class ClientScreenOpener {
    private ClientScreenOpener() {}

    public static void openInfoScreen() {
        Minecraft.getInstance().setScreen(new WeirdChroniclesInfoScreen());
    }

    public static void openIncreaseScreen() {
        Minecraft.getInstance().setScreen(new WeirdIncreaseScreen());
    }

    public static void openStoreScreen(String shopkeeperId) {
        Minecraft.getInstance().setScreen(new WeirdStoreScreen(shopkeeperId));
    }
}
