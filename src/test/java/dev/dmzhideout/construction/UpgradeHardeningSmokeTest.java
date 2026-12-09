package dev.dmzhideout.construction;
import java.util.*;
public final class UpgradeHardeningSmokeTest {
    public static void main(String[] args) {
        UUID original=UUID.randomUUID(),replacement=UUID.randomUUID();
        assert UpgradePanelRules.sameEnrollment(original,original);
        assert !UpgradePanelRules.sameEnrollment(original,replacement);
        assert !UpgradePanelRules.sameEnrollment(original,null);
        assert !UpgradePanelRules.sameEnrollment(null,null);
        int[] used={2,0,1};
        assert FacilityUpgradeRules.mergeDeduction(used,new int[]{0,4,0},List.of(2,4,1));
        assert Arrays.equals(used,new int[]{2,4,1});
        assert !FacilityUpgradeRules.mergeDeduction(used,new int[]{1,0,0},List.of(2,4,1));
        assert Arrays.equals(used,new int[]{2,4,1});
        assert !FacilityUpgradeRules.mergeDeduction(used,new int[]{0,-1,0},List.of(2,4,1));
        assert !FacilityUpgradeRules.mergeDeduction(used,new int[]{1},List.of(2,4,1));
        assert !UpgradePanelRules.accepts(UpgradePanelRules.READY,2,1);
        System.out.println("Upgrade hardening policy: OK");
    }
}
