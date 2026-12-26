package id.fajar.boatstopwatch;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public final class DiscordWebhookClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private DiscordWebhookClient() {
    }

    public static void sendResultsAsync(String webhookUrl, String raceName, String senderIgn,
                                        List<StopwatchEngine.FinishRecord> results,
                                        long firstValidNanos, Consumer<String> onDone) {
        if (webhookUrl == null || webhookUrl.isBlank() || !webhookUrl.startsWith("https://")) {
            onDone.accept("Isi Webhook URL di tab Pengaturan");
            return;
        }
        if (results.isEmpty()) {
            onDone.accept("Belum ada hasil untuk dikirim");
            return;
        }

        StringBuilder lines = new StringBuilder();
        int rank = 0;
        for (StopwatchEngine.FinishRecord rec : results) {
            if (rec.dnf()) {
                lines.append("`DNF`  **").append(rec.racerName()).append("** — Did Not Finish\n");
            } else {
                rank++;
                String badge = switch (rank) {
                    case 1 -> "🥇 `#1`";
                    case 2 -> "🥈 `#2`";
                    case 3 -> "🥉 `#3`";
                    default -> "`#" + rank + "`";
                };
                String gap = rank == 1 ? "**JUARA 1**" : StopwatchEngine.formatDelta(rec.finishNanos() - firstValidNanos);
                lines.append(badge)
                        .append("  **").append(rec.racerName()).append("** — `")
                        .append(StopwatchEngine.format(rec.finishNanos()))
                        .append("`  (").append(gap).append(")\n");
            }
        }

        JsonObject embed = new JsonObject();
        embed.addProperty("title", "Hasil Lomba Speed Boat — " + raceName);
        embed.addProperty("description", lines.toString());
        embed.addProperty("color", 0xDC2626);
        embed.addProperty("timestamp", Instant.now().toString());

        JsonObject footer = new JsonObject();
        footer.addProperty("text", "PROX Stopwatch • LimitCY Studio • Panitia: " + senderIgn);
        embed.add("footer", footer);

        JsonArray embeds = new JsonArray();
        embeds.add(embed);

        JsonObject payload = new JsonObject();
        payload.addProperty("username", "PROX Boat Stopwatch");
        payload.add("embeds", embeds);

        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(webhookUrl.trim()))
                        .timeout(Duration.ofSeconds(6))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(payload.toString(), StandardCharsets.UTF_8))
                        .build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() >= 200 && res.statusCode() < 300) {
                    onDone.accept("Hasil terkirim ke Discord!");
                } else {
                    onDone.accept("Gagal kirim Discord (HTTP " + res.statusCode() + ")");
                }
            } catch (Exception e) {
                onDone.accept("Gagal konek ke Discord");
            }
        });
    }
}
