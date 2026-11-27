package dev.donut.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;

/**
 * The key mappings that open the click GUI. Both are ordinary Donut Client entries in
 * Minecraft's Controls screen, so the menu can live on whichever key the keyboard or
 * another mod leaves free.
 */
public final class OpenGuiKeybinds {
    private static KeyMapping primary, secondary;

    private OpenGuiKeybinds() { }

    public static void initialize(KeyMapping primaryMapping, KeyMapping secondaryMapping) {
        primary = primaryMapping;
        secondary = secondaryMapping;
    }

    public static KeyMapping primary() { return primary; }
    public static KeyMapping secondary() { return secondary; }

    public static boolean bound(KeyMapping mapping) {
        return mapping != null && !mapping.isUnbound();
    }

    /** The binding this key press belongs to, or null when it is not an open binding. */
    public static InputConstants.Key pressed(InputConstants.Key pressed) {
        if (matches(primary, pressed)) return key(primary);
        if (matches(secondary, pressed)) return key(secondary);
        return null;
    }

    /** The open key that is physically down right now, so the screen can swallow that press. */
    public static InputConstants.Key held(Window window) {
        InputConstants.Key key = key(primary);
        if (key != null && key.getType() == InputConstants.Type.KEYSYM
                && InputConstants.isKeyDown(window, key.getValue())) return key;
        key = key(secondary);
        if (key != null && key.getType() == InputConstants.Type.KEYSYM
                && InputConstants.isKeyDown(window, key.getValue())) return key;
        return null;
    }

    public static InputConstants.Key key(KeyMapping mapping) {
        return bound(mapping) ? InputConstants.getKey(mapping.saveString()) : null;
    }

    private static boolean matches(KeyMapping mapping, InputConstants.Key pressed) {
        return bound(mapping) && pressed.equals(InputConstants.getKey(mapping.saveString()));
    }
}
