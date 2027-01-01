package fun.mijian.ime;

/**
 * Pure routing core of SecureBar.insert(String), shared with the JVM voice tests.
 * Ordinary mode sends text to the host input connection; private mode only appends
 * to the in-memory draft. No composing text, clipboard, logging or learning here.
 * Keeping the decision in plain Java lets tests drive the real delivery path.
 */
final class VoiceDelivery {
    interface Host { void insert(String text); }
    interface Memory { void append(String text); }

    /** Returns true when the text went to the memory draft only. */
    static boolean deliver(boolean reading, boolean privateMode,
                           Host host, Memory memory, String text) {
        if (reading) return false;
        if (!privateMode) { host.insert(text); return false; }
        memory.append(text);
        return true;
    }

    private VoiceDelivery() {}
}
