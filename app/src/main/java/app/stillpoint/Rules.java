package app.stillpoint;

/** Decides what happens when an app is tapped. Plain Java, so it can be tested without Android. */
final class Rules {
    enum Verdict { OPEN, PAUSE, BLOCKED_BY_FOCUS, BLOCKED_BY_LIMIT }

    /** limit 0 means no daily limit. The phone app is never blocked or delayed. */
    static Verdict decide(boolean focusing, boolean favourite, boolean phone,
                          boolean pause, int opensToday, int limit) {
        if (phone) return Verdict.OPEN;
        if (focusing && !favourite) return Verdict.BLOCKED_BY_FOCUS;
        if (limit > 0 && opensToday >= limit) return Verdict.BLOCKED_BY_LIMIT;
        return pause ? Verdict.PAUSE : Verdict.OPEN;
    }
}
