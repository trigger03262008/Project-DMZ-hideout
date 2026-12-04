package dev.dmzhideout.zone;

/** Run with plain javac/java, no Forge environment required. */
public final class ZoneGeometrySmokeTest {
    public static void main(String[] args) {
        assert ZoneGeometry.contains(0, 64, 0, 0, 64, 0, 12, 12);
        assert ZoneGeometry.contains(0, 64, 0, 12, 64, 0, 12, 12);
        assert !ZoneGeometry.contains(0, 64, 0, 13, 64, 0, 12, 12);
        assert ZoneGeometry.contains(0, 64, 0, 0, 76, 0, 12, 12);
        assert !ZoneGeometry.contains(0, 64, 0, 0, 77, 0, 12, 12);
        assert !ZoneGeometry.contains(0, 64, 0, 12, 64, 12, 12, 12);
        assert ZoneGeometry.overlaps(0, 64, 0, 24, 64, 0, 12, 12);
        assert !ZoneGeometry.overlaps(0, 64, 0, 25, 64, 0, 12, 12);
        assert !ZoneGeometry.overlaps(0, 64, 0, 0, 90, 0, 12, 12);
        assert !ZoneGeometry.overlaps(0, 64, 0, 0, 64, 25, 12, 12);
        // Large coordinates: squared-distance arithmetic must not overflow int.
        assert !ZoneGeometry.contains(-30000000, 64, -30000000, 30000000, 64, 30000000, 12, 12);
        assert ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:b", "overworld", 24,64,0, 12,12);
        assert !ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:b", "overworld", 25,64,0, 12,12);
        assert !ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:a", "overworld", 1,64,0, 12,12);
        assert !ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:b", "nether", 0,64,0, 12,12);
        assert ZoneGeometry.claimConflict("player:solo", "overworld", 0,64,0,
                "team:a", "overworld", 0,64,0, 12,12);
        assert ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:b", "overworld", 0,88,0, 12,12);
        assert !ZoneGeometry.claimConflict("team:a", "overworld", 0,64,0,
                "team:b", "overworld", 0,89,0, 12,12);
        assert ZoneGeometry.overlaps(0,64,0,28,64,0,16,14,12,12);
        assert !ZoneGeometry.overlaps(0,64,0,29,64,0,16,14,12,12);
        assert ZoneGeometry.overlaps(0,64,0,0,90,0,16,14,12,12);
        assert !ZoneGeometry.overlaps(0,64,0,0,91,0,16,14,12,12);
        assert !ZoneGeometry.overlaps(0,64,0,28,64,28,16,14,12,12);
        CoreExpansion size = new CoreExpansion(1, 12, 12);
        assert size.cost(32) == 32;
        for (int i = 2; i <= 5; i++) {
            size = size.next(4,2);
            assert size.tier() == i && size.horizontal() == 12 + 4*(i-1)
                    && size.vertical() == 12 + 2*(i-1);
        }
        assert size.next(4,2) == null;
        assert new CoreExpansion(1,127,128).next(4,2).horizontal() == 128;
        assert new CoreExpansion(1,128,128).next(4,2) == null;
        System.out.println("Safe-zone geometry, expansion and claim policy tests: OK");
    }
}
