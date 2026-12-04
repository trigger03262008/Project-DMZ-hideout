package dev.dmzhideout.menu;

/** A fresh view must be acknowledged before interpreting visible-slot input. */
public final class StashViewGate {
    private static final int MASK = 0x3fffffff;
    private int epoch, acknowledged, dragEpoch = -1;

    public int publish() {
        epoch = (epoch + 1) & MASK;
        if (epoch == 0) epoch = 1;
        acknowledged = 0;
        dragEpoch = -1;
        return epoch;
    }

    public boolean acknowledge(int received) {
        if (epoch == 0 || received != epoch) return false;
        acknowledged = received;
        return true;
    }

    public boolean ready() { return epoch != 0 && acknowledged == epoch; }
    public boolean accepts(int received) { return ready() && received == epoch; }
    public static int combine(int low, int high) { return (low & 0x7fff) | ((high & 0x7fff) << 15); }

    /** Vanilla quick-craft headers: start=0, add=1, finish=2. */
    public boolean drag(int header) {
        if (!ready()) { dragEpoch = -1; return false; }
        if (header == 0) { dragEpoch = epoch; return true; }
        if (header != 1 && header != 2 || dragEpoch != epoch) {
            dragEpoch = -1;
            return false;
        }
        if (header == 2) dragEpoch = -1;
        return true;
    }
    public void cancelDrag() { dragEpoch = -1; }
}
