package id.fajar.boatstopwatch;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class StopwatchConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("boatstopwatch.json");

    public int hudX = -1;
    public int hudY = 8;
    public float hudScale = 1.0f;
    public int maxVisibleLaps = 5;
    public boolean showHud = true;
    public boolean showSpeed = true;
    public boolean playSound = true;

    public int hubX = -1;
    public int hubY = -1;
    public float hubScale = 1.0f;
    public boolean transparentMode = true;

    public int countdownSeconds = 3;
    public String raceName = "Heat 1";

    public boolean syncEnabled = false;
    public String firebaseDbUrl = "";
    public String roomCode = "PROX-RACE-01";
    public String discordWebhookUrl = "";

    public static StopwatchConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH, StandardCharsets.UTF_8);
                StopwatchConfig loaded = GSON.fromJson(json, StopwatchConfig.class);
                if (loaded != null) {
                    loaded.sanitize();
                    return loaded;
                }
            } catch (IOException ignored) {
            }
        }
        return new StopwatchConfig();
    }

    public void save() {
        sanitize();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public void resetHudLayout() {
        hudX = -1;
        hudY = 8;
        hudScale = 1.0f;
        save();
    }

    public void resetHubLayout() {
        hubX = -1;
        hubY = -1;
        hubScale = 1.0f;
        save();
    }

    private void sanitize() {
        hudScale = Math.max(0.5f, Math.min(2.5f, hudScale));
        hubScale = Math.max(0.65f, Math.min(1.4f, hubScale));
        maxVisibleLaps = Math.max(1, Math.min(15, maxVisibleLaps));
        if (countdownSeconds != 3 && countdownSeconds != 5 && countdownSeconds != 10) {
            countdownSeconds = 3;
        }
        if (raceName == null || raceName.isBlank()) {
            raceName = "Heat 1";
        }
        if (roomCode == null || roomCode.isBlank()) {
            roomCode = "PROX-RACE-01";
        }
        if (firebaseDbUrl == null) {
            firebaseDbUrl = "";
        }
        if (discordWebhookUrl == null) {
            discordWebhookUrl = "";
        }
        if (hudY < 0) {
            hudY = 8;
        }
    }
}
