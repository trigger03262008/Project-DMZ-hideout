package dev.dmzhideout.construction;
public final class FacilityLifecycleSmokeTest {
    public static void main(String[] args) {
        var legacy=FacilityLifecycle.status(true,false,false);
        var active=FacilityLifecycle.status(true,true,true);
        var broken=FacilityLifecycle.status(true,true,false);
        assert legacy==FacilityLifecycle.Status.LEGACY && FacilityLifecycle.allowsOperation(legacy);
        assert active==FacilityLifecycle.Status.ACTIVE && FacilityLifecycle.allowsOperation(active);
        assert broken==FacilityLifecycle.Status.OFFLINE && !FacilityLifecycle.allowsOperation(broken);
        assert !FacilityLifecycle.allowsOperation(FacilityLifecycle.status(false,true,true));
        assert FacilityLifecycle.allowsOperation(FacilityLifecycle.status(true,true,true));
        assert FacilityLifecycle.status(true,false,false,true)==FacilityLifecycle.Status.UNREGISTERED;
        assert !FacilityLifecycle.allowsOperation(FacilityLifecycle.status(true,false,true,true));
        assert FacilityLifecycle.allowsOperation(FacilityLifecycle.status(true,true,true,true));
        assert !FacilityLifecycle.allowsOperation(FacilityLifecycle.status(true,true,false,true));
        System.out.println("Facility lifecycle policy: OK");
    }
}
