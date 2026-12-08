package dev.dmzhideout.construction;

public final class FacilityLevelRulesSmokeTest {
    public static void main(String[] args) {
        assert FacilityLevelRules.managedLevel("med_station");
        assert FacilityLevelRules.managedLevel("trading_center");
        assert FacilityLevelRules.managedLevel("salvage_workbench");
        assert !FacilityLevelRules.managedLevel("stash");
        assert !FacilityLevelRules.managedLevel("hideout_core");
        assert !FacilityLevelRules.managedLevel(null);
        for(int n=-5;n<=10;n++)
            assert FacilityLevelRules.normalize(n)==(n>=1&&n<=3?n:1);
        assert FacilityLevelRules.canAdvance(1,1,2,2);
        assert FacilityLevelRules.canAdvance(2,2,3,5);
        assert !FacilityLevelRules.canAdvance(1,1,2,1);
        assert !FacilityLevelRules.canAdvance(2,1,2,5);
        assert !FacilityLevelRules.canAdvance(1,1,3,5);
        assert !FacilityLevelRules.canAdvance(3,3,4,5);
        assert !FacilityLevelRules.canAdvance(0,0,1,5);
        System.out.println("Facility level policy: OK");
    }
}
