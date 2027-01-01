package fun.mijian.ime;

/** Narrow read-only view of the input-method service for the voice host. No InputConnection. */
interface VoiceEnvironment {
    int inputGeneration();
    boolean windowVisible();
    boolean inputReady();
    boolean keyguardLocked();
    boolean microphoneGranted();
    void requestMicrophone();
}
