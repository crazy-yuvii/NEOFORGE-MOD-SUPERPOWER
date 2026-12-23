package com.draco.superpowers.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class ModKeybinds {
    public static final String CATEGORY = "key.categories.superpowerssmp";

    public static final KeyMapping PRIMARY = new KeyMapping(
        "key.superpowerssmp.primary", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY
    );
    public static final KeyMapping SECONDARY = new KeyMapping(
        "key.superpowerssmp.secondary", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY
    );
    public static final KeyMapping SWAP = new KeyMapping(
        "key.superpowerssmp.swap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY
    );
    public static final KeyMapping TOGGLE_HUD = new KeyMapping(
        "key.superpowerssmp.toggle_hud", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY
    );
}
