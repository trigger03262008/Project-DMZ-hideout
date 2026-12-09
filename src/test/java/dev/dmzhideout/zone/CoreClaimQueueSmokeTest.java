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
        // Remove before finalization, then replace at the same coordinates.
        queue.add("team:a", "overworld", 0, 64, 0, () -> false, "removed");
        queue.add("team:b", "nether", 0, 64, 0, () -> false, "other_dimension");
        queue.add("team:a", "overworld", 40, 64, 0, () -> false, "other_position");
        queue.invalidate("overworld", 0, 64, 0);
        assert !queue.conflicts("team:c", "overworld", 0, 64, 0, 12, 12);
        assert queue.conflicts("team:c", "nether", 0, 64, 0, 12, 12);
        queue.add("team:c", "overworld", 0, 64, 0, () -> false, "replacement");
        var remaining = queue.drainAccepted();
        assert remaining.size() == 3;
        assert remaining.get(0).payload().equals("other_dimension");
        assert remaining.get(1).payload().equals("other_position");
        assert remaining.get(2).payload().equals("replacement");
        assert remaining.stream().noneMatch(e -> e.payload().equals("removed"));
        queue.add("team:a", "overworld", 0, 64, 0, () -> false, "expanded", 16, 14);
        assert queue.hasOwner("team:a");
        assert queue.conflicts("team:b", "overworld", 28,64,0,12,12);
        assert !queue.conflicts("team:b", "overworld", 29,64,0,12,12);
        assert queue.conflicts("team:b", "overworld", 0,90,0,12,12);
        assert !queue.conflicts("team:b", "overworld", 0,91,0,12,12);
        queue.invalidate("overworld", 0,64,0);
        assert !queue.hasOwner("team:a");
        String personal = CoreOwnership.personalKey(java.util.UUID.fromString("00000000-0000-0000-0000-000000000001"));
        String team = "team:a";
        assert CoreOwnership.owns(personal, team, personal);
        assert CoreOwnership.owns(personal, team, team);
        assert !CoreOwnership.owns(personal, team, "team:b");
        assert !CoreOwnership.owns(personal, personal, team);
        assert CoreOwnership.canShare(personal, team, personal, false, false);
        assert !CoreOwnership.canShare(personal, team, personal, true, false);
        assert !CoreOwnership.canShare(personal, team, personal, false, true);
        assert !CoreOwnership.canShare(personal, team, "player:other", false, false);
        assert !CoreOwnership.canShare(personal, personal, personal, false, false);
        System.out.println("Core claim reservation, ownership and sharing tests: OK");
    }
}
