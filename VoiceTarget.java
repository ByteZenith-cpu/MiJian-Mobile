package fun.mijian.ime;

import fun.mijian.ime.voice.VoiceCodes;

/** Narrow view of SecureBar given to the voice host. No draft, recipient, key or learning access. */
interface VoiceTarget {
    boolean voiceInputAllowed();
    /** Reason code for a rejected start, so the keyboard can show explicit feedback. */
    default int voiceBlockCode() { return VoiceCodes.NOT_ALLOWED; }
    boolean voicePrivateMode();
    /** Called at most once per session, on the main thread. */
    void voiceDeliver(String text);
    void voiceState(int state, int code);
}
