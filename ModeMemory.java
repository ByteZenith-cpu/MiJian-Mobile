package fun.mijian.ime;

// Session only. Evaluate expiry when opening, never while composing.
final class ModeMemory {
    private static final long TIMEOUT = 5 * 60_000L;
    private long lastPrivate = -1;

    void select(boolean secure,long now) {
        lastPrivate=secure ? now : -1;
    }
    boolean reopen(long now) {
        if (now<lastPrivate || now-lastPrivate>=TIMEOUT) lastPrivate=-1;
        return lastPrivate>=0;
    }
}
