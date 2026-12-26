package id.fajar.boatstopwatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Race finish-order stopwatch. Uses wall-clock epochMs when syncing across marshals
 * and monotonic nanoTime locally when running standalone.
 */
public class StopwatchEngine {
    public record FinishRecord(int position, String racerName, long finishNanos, boolean dnf, String recordedBy) {
    }

    public static class SyncState {
        public String state = "READY";
        public String raceName = "Heat 1";
        public long startEpochMs = 0L;
        public long accumulatedMs = 0L;
        public long countdownEndEpochMs = 0L;
        public long updatedAtMs = 0L;
        public String lastActor = "";
        public List<FinishItem> results = new ArrayList<>();
    }

    public static class FinishItem {
        public String racerName = "";
        public long finishMs = 0L;
        public boolean dnf = false;
        public String recordedBy = "";
    }

    public enum State {
        READY,
        COUNTDOWN,
        RUNNING,
        PAUSED
    }

    private State state = State.READY;
    private long startEpochMs = 0L;
    private long accumulatedMs = 0L;
    private long countdownEndEpochMs = 0L;
    private int lastCountdownSecond = -1;
    private long localVersionMs = 0L;
    private String lastActor = "";

    private final List<FinishRecord> results = new ArrayList<>();

    public synchronized State getState() {
        return state;
    }

    public synchronized boolean isRunning() {
        return state == State.RUNNING;
    }

    public synchronized boolean isCountingDown() {
        return state == State.COUNTDOWN;
    }

    public synchronized long getLocalVersionMs() {
        return localVersionMs;
    }

    private void touch(String actor) {
        localVersionMs = System.currentTimeMillis();
        if (actor != null && !actor.isBlank()) {
            lastActor = actor;
        }
    }

    public synchronized void startOrResume(String actor) {
        if (state == State.RUNNING) {
            return;
        }
        startEpochMs = System.currentTimeMillis();
        state = State.RUNNING;
        touch(actor);
    }

    public synchronized void pause(String actor) {
        if (state != State.RUNNING) {
            return;
        }
        accumulatedMs += Math.max(0L, System.currentTimeMillis() - startEpochMs);
        startEpochMs = 0L;
        state = State.PAUSED;
        touch(actor);
    }

    public synchronized void reset(String actor) {
        state = State.READY;
        startEpochMs = 0L;
        accumulatedMs = 0L;
        countdownEndEpochMs = 0L;
        lastCountdownSecond = -1;
        results.clear();
        touch(actor);
    }

    public synchronized void clearResultsOnly(String actor) {
        results.clear();
        touch(actor);
    }

    public synchronized void startCountdown(int seconds, String actor) {
        reset(actor);
        countdownEndEpochMs = System.currentTimeMillis() + (seconds * 1000L);
        lastCountdownSecond = seconds;
        state = State.COUNTDOWN;
        touch(actor);
    }

    public synchronized boolean tickCountdown() {
        if (state != State.COUNTDOWN) {
            return false;
        }
        long remaining = countdownEndEpochMs - System.currentTimeMillis();
        if (remaining <= 0L) {
            startEpochMs = System.currentTimeMillis();
            state = State.RUNNING;
            lastCountdownSecond = -1;
            localVersionMs = System.currentTimeMillis();
            return true;
        }
        int currentSecond = (int) Math.ceil(remaining / 1000.0);
        if (currentSecond != lastCountdownSecond) {
            lastCountdownSecond = currentSecond;
            return true;
        }
        return false;
    }

    public synchronized int getCountdownSecondsLeft() {
        if (state != State.COUNTDOWN) {
            return 0;
        }
        long remaining = countdownEndEpochMs - System.currentTimeMillis();
        return (int) Math.max(0, Math.ceil(remaining / 1000.0));
    }

    public synchronized long getTotalElapsedNanos() {
        long ms = accumulatedMs;
        if (state == State.RUNNING && startEpochMs > 0L) {
            ms += Math.max(0L, System.currentTimeMillis() - startEpochMs);
        }
        return ms * 1_000_000L;
    }

    public synchronized FinishRecord recordFinish(String recordedBy) {
        if (state != State.RUNNING && state != State.PAUSED) {
            return null;
        }
        long finishNanos = getTotalElapsedNanos();
        int nextPos = results.size() + 1;
        FinishRecord rec = new FinishRecord(nextPos, "Perahu #" + nextPos, finishNanos, false, recordedBy == null ? "" : recordedBy);
        results.add(rec);
        touch(recordedBy);
        return rec;
    }

    public synchronized void updateRacerName(int index, String newName, String actor) {
        if (index < 0 || index >= results.size()) {
            return;
        }
        FinishRecord old = results.get(index);
        String clean = (newName == null || newName.isBlank()) ? ("Perahu #" + (index + 1)) : newName.trim();
        results.set(index, new FinishRecord(old.position(), clean, old.finishNanos(), old.dnf(), old.recordedBy()));
        touch(actor);
    }

    public synchronized void toggleDnf(int index, String actor) {
        if (index < 0 || index >= results.size()) {
            return;
        }
        FinishRecord old = results.get(index);
        results.set(index, new FinishRecord(old.position(), old.racerName(), old.finishNanos(), !old.dnf(), old.recordedBy()));
        touch(actor);
    }

    public synchronized List<FinishRecord> getResults() {
        return Collections.unmodifiableList(new ArrayList<>(results));
    }

    public synchronized long getFirstValidFinishNanos() {
        for (FinishRecord rec : results) {
            if (!rec.dnf()) {
                return rec.finishNanos();
            }
        }
        return 0L;
    }

    public synchronized int getValidFinishCount() {
        int count = 0;
        for (FinishRecord rec : results) {
            if (!rec.dnf()) {
                count++;
            }
        }
        return count;
    }

    public synchronized SyncState toSyncState(String raceName) {
        SyncState s = new SyncState();
        s.state = state.name();
        s.raceName = raceName;
        s.startEpochMs = startEpochMs;
        s.accumulatedMs = accumulatedMs;
        s.countdownEndEpochMs = countdownEndEpochMs;
        s.updatedAtMs = localVersionMs;
        s.lastActor = lastActor;
        for (FinishRecord r : results) {
            FinishItem item = new FinishItem();
            item.racerName = r.racerName();
            item.finishMs = r.finishNanos() / 1_000_000L;
            item.dnf = r.dnf();
            item.recordedBy = r.recordedBy();
            s.results.add(item);
        }
        return s;
    }

    public synchronized boolean applyRemoteState(SyncState remote) {
        if (remote == null || remote.updatedAtMs <= localVersionMs) {
            return false;
        }
        try {
            state = State.valueOf(remote.state);
        } catch (Exception ignored) {
            state = State.READY;
        }
        startEpochMs = remote.startEpochMs;
        accumulatedMs = remote.accumulatedMs;
        countdownEndEpochMs = remote.countdownEndEpochMs;
        localVersionMs = remote.updatedAtMs;
        lastActor = remote.lastActor == null ? "" : remote.lastActor;

        results.clear();
        if (remote.results != null) {
            for (int i = 0; i < remote.results.size(); i++) {
                FinishItem item = remote.results.get(i);
                String name = (item.racerName == null || item.racerName.isBlank()) ? ("Perahu #" + (i + 1)) : item.racerName;
                results.add(new FinishRecord(i + 1, name, item.finishMs * 1_000_000L, item.dnf, item.recordedBy == null ? "" : item.recordedBy));
            }
        }
        return true;
    }

    public synchronized String exportResultsCsv(String raceName) {
        StringBuilder sb = new StringBuilder();
        sb.append("Ronde: ").append(raceName).append('\n');
        sb.append("Posisi,Nama,Waktu Finish,Gap dari #1\n");
        long first = getFirstValidFinishNanos();
        int rank = 0;
        for (FinishRecord rec : results) {
            if (rec.dnf()) {
                sb.append("DNF,")
                        .append(rec.racerName()).append(',')
                        .append("--:--.---,DNF\n");
            } else {
                rank++;
                String gap = rank == 1 ? "JUARA 1" : formatDelta(rec.finishNanos() - first);
                sb.append('#').append(rank).append(',')
                        .append(rec.racerName()).append(',')
                        .append(format(rec.finishNanos())).append(',')
                        .append(gap).append('\n');
            }
        }
        return sb.toString();
    }

    public static String format(long nanos) {
        long totalMillis = Math.max(0L, nanos / 1_000_000L);
        long millis = totalMillis % 1000L;
        long totalSeconds = totalMillis / 1000L;
        long seconds = totalSeconds % 60L;
        long totalMinutes = totalSeconds / 60L;
        long minutes = totalMinutes % 60L;
        long hours = totalMinutes / 60L;

        if (hours > 0) {
            return String.format("%d:%02d:%02d.%03d", hours, minutes, seconds, millis);
        }
        return String.format("%02d:%02d.%03d", minutes, seconds, millis);
    }

    public static String formatDelta(long diffNanos) {
        String sign = diffNanos <= 0L ? "-" : "+";
        long absMillis = Math.abs(diffNanos) / 1_000_000L;
        long seconds = absMillis / 1000L;
        long millis = absMillis % 1000L;
        return String.format("%s%d.%03ds", sign, seconds, millis);
    }
}
