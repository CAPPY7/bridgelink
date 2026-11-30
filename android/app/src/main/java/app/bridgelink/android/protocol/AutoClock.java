package app.bridgelink.android.protocol;

import java.util.ArrayList;
import java.util.List;

/** Runs AutoStop on a fake or real clock. The phone timer and the tests call tick. */
public final class AutoClock {
    public static final class Feature {
        public final String name;
        public boolean running;
        public long startedMs;
        public long lastUsedMs;

        public Feature(String name) {
            this.name = name;
        }
    }

    public static final class Hit {
        public final String name;
        public final AutoStop.Decision decision;
        public final String banner;

        public Hit(String name, AutoStop.Decision decision, String banner) {
            this.name = name;
            this.decision = decision;
            this.banner = banner;
        }
    }

    private int idleMin;

    public AutoClock(int idleMin) {
        this.idleMin = idleMin;
    }

    public void setIdleMin(int minutes) {
        idleMin = Math.max(0, minutes);
    }

    public int idleMin() {
        return idleMin;
    }

    public List<Hit> tick(long nowMs, Feature... features) {
        List<Hit> hits = new ArrayList<>();
        if (features == null) return hits;
        for (Feature feature : features) {
            if (feature == null || !feature.running) continue;
            AutoStop.Decision decision = AutoStop.decide(nowMs, feature.startedMs, feature.lastUsedMs, idleMin, 0);
            if (decision == AutoStop.Decision.KEEP) continue;
            String banner = decision == AutoStop.Decision.WARN ? feature.name + " stops in 1 minute" : "";
            hits.add(new Hit(feature.name, decision, banner));
        }
        return hits;
    }
}
