package id.fajar.boatstopwatch;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class StopwatchKeybinds {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(BoatStopwatchClient.MOD_ID, "main")
    );

    public static KeyMapping OPEN_HUB;
    public static KeyMapping TOGGLE;
    public static KeyMapping LAP;
    public static KeyMapping RESET;
    public static KeyMapping COUNTDOWN;
    public static KeyMapping TOGGLE_HUD;

    private StopwatchKeybinds() {
    }

    public static void register() {
        OPEN_HUB = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.open_hub",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                CATEGORY
        ));
        TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_V,
                CATEGORY
        ));
        LAP = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.lap",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_B,
                CATEGORY
        ));
        RESET = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.reset",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_N,
                CATEGORY
        ));
        COUNTDOWN = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.countdown",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                CATEGORY
        ));
        TOGGLE_HUD = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.boatstopwatch.toggle_hud",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                CATEGORY
        ));
    }
}
