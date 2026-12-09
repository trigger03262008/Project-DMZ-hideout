package dev.dmzhideout.construction;

public final class FacilityPlacementPolicySmokeTest {
    public static void main(String[] args) {
        assert FacilityPlacementPolicy.removal(true,true)==FacilityPlacementPolicy.Removal.IGNORE_RESTORE;
        assert FacilityPlacementPolicy.removal(true,false)==FacilityPlacementPolicy.Removal.IGNORE_RESTORE;
        assert FacilityPlacementPolicy.removal(false,true)==FacilityPlacementPolicy.Removal.DEFER_CAPTURE;
        assert FacilityPlacementPolicy.removal(false,false)==FacilityPlacementPolicy.Removal.REMOVE_NOW;
        for(boolean canceled:new boolean[]{false,true})
            for(boolean loaded:new boolean[]{false,true})
                for(boolean matches:new boolean[]{false,true})
                    assert FacilityPlacementPolicy.commit(canceled,loaded,matches)==(!canceled&&loaded&&matches);
        assert !FacilityPlacementPolicy.clearCapturedRecord(true,true);
        assert FacilityPlacementPolicy.clearCapturedRecord(true,false);
        assert !FacilityPlacementPolicy.clearCapturedRecord(false,false);
        System.out.println("Facility placement policy: OK");
    }
}
