package dev.dmzhideout.zone;

import java.util.concurrent.atomic.AtomicBoolean;

public final class CoreClaimQueueSmokeTest {
    public static void main(String[] args) {
        CoreClaimQueue<String> queue = new CoreClaimQueue<>();
        AtomicBoolean cancelled = new AtomicBoolean(false);
        queue.add("team:a", "overworld", 0, 64, 0, cancelled::get, "first");
        assert queue.conflicts("team:b", "overworld", 24, 64, 0, 12, 12);
        assert !queue.conflicts("team:b", "overworld", 25, 64, 0, 12, 12);
        assert !queue.conflicts("team:a", "overworld", 0, 64, 0, 12, 12);
        assert !queue.conflicts("team:b", "nether", 0, 64, 0, 12, 12);
        // Cancellation by a later subscriber releases the reservation.
        cancelled.set(true);
        assert !queue.conflicts("team:b", "overworld", 0, 64, 0, 12, 12);
        queue.add("team:b", "overworld", 0, 64, 0, () -> false, "second");
        queue.add("team:b", "overworld", 30, 64, 0, () -> false, "relocate");
        var accepted = queue.drainAccepted();
        assert accepted.size() == 2;
        assert accepted.get(0).payload().equals("second");
        assert accepted.get(1).payload().equals("relocate");
        assert queue.drainAccepted().isEmpty();
        assert !queue.conflicts("team:a", "overworld", 0, 64, 0, 12, 12);
        System.out.println("Core claim reservation and late cancellation tests: OK");
    }
}
