package dev.dmzhideout.construction;

import java.util.HashSet;

public final class ConstructionLayoutSmokeTest {
    public static void main(String[] args) {
        var cells = ConstructionLayout.FOUNDATION;
        assert cells.size() == 5;
        assert new HashSet<>(cells).size() == 5;
        assert cells.stream().filter(ConstructionLayout.Cell::center).count() == 1;
        assert cells.contains(new ConstructionLayout.Cell(0,-1,0,true));
        for (var c : cells) {
            assert c.y() == -1;
            if (!c.center()) {
                assert Math.abs(c.x()) + Math.abs(c.z()) == 1;
                assert cells.contains(new ConstructionLayout.Cell(-c.z(),-1,c.x(),false));
            }
        }
        System.out.println("Construction layout: OK");
    }
}
