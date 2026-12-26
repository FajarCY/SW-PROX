package id.fajar.boatstopwatch;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;

public class BoatStopwatchClient implements ClientModInitializer {
    public static final String MOD_ID = "boatstopwatch";
    public static final StopwatchEngine ENGINE = new StopwatchEngine();
    public static StopwatchConfig CONFIG = new StopwatchConfig();

    @Override
    public void onInitializeClient() {
        CONFIG = StopwatchConfig.load();
        StopwatchKeybinds.register();

        HudElementRegistry.attachElementBefore(
                VanillaHudElements.CHAT,
                Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                StopwatchHud::render
        );

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);
        registerCommands();
    }

    private void onClientTick(Minecraft client) {
        RaceSyncClient.pollIfDue();

        if (ENGINE.tickCountdown()) {
            playBeep(client, 1.5f);
            if (!ENGINE.isCountingDown() && ENGINE.isRunning()) {
                sendFeedback(client, "GO! Race dimulai.");
            }
        }

        while (StopwatchKeybinds.OPEN_HUB.consumeClick()) {
            client.setScreen(new StopwatchHubScreen());
        }
        while (StopwatchKeybinds.TOGGLE.consumeClick()) {
            toggleFromUi(client);
        }
        while (StopwatchKeybinds.LAP.consumeClick()) {
            recordFinishFromUi(client);
        }
        while (StopwatchKeybinds.RESET.consumeClick()) {
            resetFromUi(client);
        }
        while (StopwatchKeybinds.COUNTDOWN.consumeClick()) {
            countdownFromUi(client);
        }
        while (StopwatchKeybinds.TOGGLE_HUD.consumeClick()) {
            CONFIG.showHud = !CONFIG.showHud;
            CONFIG.save();
            sendFeedback(client, CONFIG.showHud ? "HUD ditampilkan." : "HUD disembunyikan.");
        }
    }

    private void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("bsw")
                        .executes(ctx -> {
                            Minecraft.getInstance().execute(() ->
                                    Minecraft.getInstance().setScreen(new StopwatchHubScreen()));
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(ClientCommandManager.literal("hub").executes(ctx -> {
                            Minecraft.getInstance().execute(() ->
                                    Minecraft.getInstance().setScreen(new StopwatchHubScreen()));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("edit").executes(ctx -> {
                            Minecraft.getInstance().execute(() ->
                                    Minecraft.getInstance().setScreen(new HudEditorScreen(null)));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("start").executes(ctx -> {
                            ENGINE.startOrResume(getIgn(Minecraft.getInstance()));
                            RaceSyncClient.pushAsync();
                            playBeep(Minecraft.getInstance(), 1.2f);
                            sendFeedback(Minecraft.getInstance(), "Race berjalan.");
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("pause").executes(ctx -> {
                            ENGINE.pause(getIgn(Minecraft.getInstance()));
                            RaceSyncClient.pushAsync();
                            playBeep(Minecraft.getInstance(), 0.8f);
                            sendFeedback(Minecraft.getInstance(), "Dijeda di " + StopwatchEngine.format(ENGINE.getTotalElapsedNanos()));
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("finish").executes(ctx -> {
                            recordFinishFromUi(Minecraft.getInstance());
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("reset").executes(ctx -> {
                            resetFromUi(Minecraft.getInstance());
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("countdown").executes(ctx -> {
                            countdownFromUi(Minecraft.getInstance());
                            return Command.SINGLE_SUCCESS;
                        }))
                        .then(ClientCommandManager.literal("hud").executes(ctx -> {
                            CONFIG.showHud = !CONFIG.showHud;
                            CONFIG.save();
                            sendFeedback(Minecraft.getInstance(), CONFIG.showHud ? "HUD ditampilkan." : "HUD disembunyikan.");
                            return Command.SINGLE_SUCCESS;
                        }))
                )
        );
    }

    public static String getIgn(Minecraft client) {
        return (client != null && client.player != null) ? client.player.getName().getString() : "Panitia";
    }

    public static void toggleFromUi(Minecraft client) {
        String ign = getIgn(client);
        if (ENGINE.isRunning()) {
            ENGINE.pause(ign);
            playBeep(client, 0.8f);
            sendFeedback(client, "Dijeda: " + StopwatchEngine.format(ENGINE.getTotalElapsedNanos()));
        } else {
            ENGINE.startOrResume(ign);
            playBeep(client, 1.2f);
            sendFeedback(client, "Race dimulai.");
        }
        RaceSyncClient.pushAsync();
    }

    public static void recordFinishFromUi(Minecraft client) {
        StopwatchEngine.FinishRecord rec = ENGINE.recordFinish(getIgn(client));
        if (rec == null) {
            sendFeedback(client, "Mulai race dulu sebelum mencatat finish.");
            return;
        }
        playBeep(client, 1.4f);
        sendFeedback(client, "Finish #" + rec.position() + ": " + StopwatchEngine.format(rec.finishNanos()));
        RaceSyncClient.pushAsync();
    }

    public static void resetFromUi(Minecraft client) {
        ENGINE.reset(getIgn(client));
        playBeep(client, 0.6f);
        sendFeedback(client, "Race di-reset.");
        RaceSyncClient.pushAsync();
    }

    public static void countdownFromUi(Minecraft client) {
        ENGINE.startCountdown(CONFIG.countdownSeconds, getIgn(client));
        playBeep(client, 1.0f);
        sendFeedback(client, "Countdown " + CONFIG.countdownSeconds + " detik dimulai...");
        RaceSyncClient.pushAsync();
    }

    private static void playBeep(Minecraft client, float pitch) {
        if (!CONFIG.playSound) {
            return;
        }
        if (client != null && client.getSoundManager() != null) {
            client.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), pitch));
        }
    }

    private static void sendFeedback(Minecraft client, String message) {
        if (client != null && client.player != null) {
            client.player.displayClientMessage(Component.literal("[PROX SW] " + message), true);
        }
    }
}
