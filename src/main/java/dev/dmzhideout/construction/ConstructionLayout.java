package dev.dmzhideout.construction;

import java.util.List;

/** Fixed, rotationally symmetric starter foundation. Coordinates are relative to the facility. */
public final class ConstructionLayout {
    public record Cell(int x, int y, int z, boolean center) {}
    public static final List<Cell> FOUNDATION = List.of(
            new Cell(0,-1,0,true),
            new Cell(1,-1,0,false), new Cell(-1,-1,0,false),
            new Cell(0,-1,1,false), new Cell(0,-1,-1,false));
    private ConstructionLayout() {}
}
