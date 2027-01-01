package fun.mijian.ime;

/** Narrow view of SecureBar given to the voice host. No draft, recipient, key or learning access. */
interface VoiceTarget {
    boolean voiceInputAllowed();
    boolean voicePrivateMode();
    /** Called at most once per session, on the main thread. */
    void voiceDeliver(String text);
    void voiceState(int state, int code);
}
