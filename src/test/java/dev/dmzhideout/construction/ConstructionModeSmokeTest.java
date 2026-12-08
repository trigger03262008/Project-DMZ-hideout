package dev.dmzhideout.construction;
public final class ConstructionModeSmokeTest {
    public static void main(String[] args) {
        for(boolean strict:new boolean[]{false,true})
            for(boolean real:new boolean[]{false,true})
                for(boolean hammer:new boolean[]{false,true}) {
                    var expected=real&&hammer?ConstructionMode.Decision.VALIDATE:
                            strict?ConstructionMode.Decision.DENY:ConstructionMode.Decision.LEGACY;
                    assert ConstructionMode.placement(strict,real,hammer)==expected;
                }
        System.out.println("Construction mode policy: OK");
    }
}
