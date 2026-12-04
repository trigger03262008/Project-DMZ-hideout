package dev.dmzhideout.menu;

public final class StashViewGateSmokeTest {
    public static void main(String[] args) {
        StashViewGate gate = new StashViewGate();
        assert !gate.ready() && !gate.acknowledge(0);
        int first=gate.publish();
        assert !gate.ready() && !gate.accepts(first);
        assert gate.acknowledge(first) && gate.accepts(first);
        assert gate.drag(0) && gate.drag(1);
        int second=gate.publish();
        assert !gate.acknowledge(first) && !gate.ready();
        assert gate.acknowledge(second);
        assert !gate.accepts(first) && gate.accepts(second);
        assert !gate.drag(2);
        assert gate.drag(0) && gate.drag(1) && gate.drag(2);
        assert !gate.drag(2);
        gate.cancelDrag();
        assert !gate.drag(1);
        for(int i=0;i<32768;i++) gate.publish();
        int value=gate.publish();
        assert StashViewGate.combine(value & 0x7fff,(value>>>15)&0x7fff)==value;
        assert !gate.ready();
        System.out.println("Stash view acknowledgement and stale drag policy: OK");
    }
}
