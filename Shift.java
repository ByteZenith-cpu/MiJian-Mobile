package fun.mijian.ime;

final class Shift {
    boolean active,locked;
    private long last=-1;
    void reset() { active=locked=false; last=-1; }
    void tap(long now,int timeout) {
        if (!active) { active=true; last=now; }
        else if (!locked && last>=0 && now-last<=timeout) { locked=true; last=-1; }
        else reset();
    }
    boolean consume() {
        if (!active || locked) return false;
        reset();
        return true;
    }
}
