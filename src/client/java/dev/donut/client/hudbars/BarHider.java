package dev.donut.client.hudbars;

import dev.donut.client.config.ClientConfig;

/** Blanks the vanilla health, hunger and experience bars without changing gameplay state. */
public final class BarHider {
    private static BarHider instance;
    private final ClientConfig config;

    public BarHider(ClientConfig config) {
        this.config = config;
        instance = this;
    }

    public static boolean enabled() {
        return instance != null && instance.config.barHider.enabled;
    }
}
