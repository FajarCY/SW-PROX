package id.fajar.boatstopwatch;

import com.google.gson.Gson;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight Firebase Realtime Database REST sync so multiple race marshals
 * share the exact same clock and finish list without adding external dependencies.
 */
public final class RaceSyncClient {
    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private static final AtomicBoolean POLL_IN_FLIGHT = new AtomicBoolean(false);

    public static volatile String lastStatus = "OFFLINE";
    private static long lastPollMs = 0L;

    private RaceSyncClient() {
    }

    private static String buildRoomUrl(StopwatchConfig cfg) {
        String base = cfg.firebaseDbUrl.trim();
        if (base.isEmpty() || !base.startsWith("http")) {
            return null;
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String safeRoom = cfg.roomCode.trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (safeRoom.isEmpty()) {
            safeRoom = "PROX-RACE-01";
        }
        return base + "/boatstopwatch/rooms/" + safeRoom + ".json";
    }

    public static void pushAsync() {
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        if (!cfg.syncEnabled) {
            return;
        }
        String url = buildRoomUrl(cfg);
        if (url == null) {
            lastStatus = "URL INVALID";
            return;
        }
        String json = GSON.toJson(BoatStopwatchClient.ENGINE.toSyncState(cfg.raceName));
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .PUT(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                lastStatus = res.statusCode() >= 200 && res.statusCode() < 300 ? "SYNCED" : "ERR " + res.statusCode();
            } catch (Exception e) {
                lastStatus = "OFFLINE";
            }
        });
    }

    public static void pollIfDue() {
        StopwatchConfig cfg = BoatStopwatchClient.CONFIG;
        if (!cfg.syncEnabled) {
            lastStatus = "OFF";
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastPollMs < 2000L || !POLL_IN_FLIGHT.compareAndSet(false, true)) {
            return;
        }
        lastPollMs = now;

        String url = buildRoomUrl(cfg);
        if (url == null) {
            lastStatus = "URL INVALID";
            POLL_IN_FLIGHT.set(false);
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    String body = res.body();
                    if (body != null && !body.isBlank() && !"null".equals(body.trim())) {
                        StopwatchEngine.SyncState remote = GSON.fromJson(body, StopwatchEngine.SyncState.class);
                        if (BoatStopwatchClient.ENGINE.applyRemoteState(remote) && remote.raceName != null && !remote.raceName.isBlank()) {
                            cfg.raceName = remote.raceName;
                        }
                    }
                    lastStatus = "SYNCED";
                } else {
                    lastStatus = "ERR " + res.statusCode();
                }
            } catch (Exception e) {
                lastStatus = "OFFLINE";
            } finally {
                POLL_IN_FLIGHT.set(false);
            }
        });
    }
}
