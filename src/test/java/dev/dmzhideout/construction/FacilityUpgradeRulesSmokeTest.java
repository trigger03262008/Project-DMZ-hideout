package dev.dmzhideout.construction;
import java.util.List;
import java.util.Arrays;
public final class FacilityUpgradeRulesSmokeTest {
    public static void main(String[] args) {
        assert FacilityUpgradeRules.cost("med_station",1).equals(new FacilityUpgradeRules.Cost(16,8));
        assert FacilityUpgradeRules.cost("trading_center",2).equals(new FacilityUpgradeRules.Cost(32,16));
        assert FacilityUpgradeRules.cost("salvage_workbench",3)==null;
        assert FacilityUpgradeRules.cost("stash",1)==null;
        assert Arrays.equals(FacilityUpgradeRules.plan(List.of(4,0,12,8),16),new int[]{4,0,12,0});
        assert FacilityUpgradeRules.plan(List.of(4,0,11),16)==null;
        assert Arrays.equals(FacilityUpgradeRules.plan(List.of(0,1),0),new int[]{0,0});
        assert FacilityUpgradeRules.plan(List.of(5,-1),1)==null;
        assert FacilityUpgradeRules.plan(List.of(5),-1)==null;
        System.out.println("Facility upgrade payment policy: OK");
    }
}
