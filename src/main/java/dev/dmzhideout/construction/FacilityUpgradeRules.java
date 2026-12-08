package dev.dmzhideout.construction;

import java.util.List;

/** Provisional standalone costs and a pure, non-mutating payment planner. */
public final class FacilityUpgradeRules {
    public record Cost(int iron,int secondary) {}
    private FacilityUpgradeRules() {}

    public static Cost cost(String facility,int current) {
        if(!FacilityLevelRules.managedLevel(facility) || current<1 || current>=FacilityLevelRules.MAX)
            return null;
        return new Cost(16*current,8*current);
    }

    /** Returns exact per-slot deductions or null if funds are insufficient. */
    public static int[] plan(List<Integer> counts,int required) {
        if(required<0) return null;
        int[] result=new int[counts.size()];
        int left=required;
        for(int i=0;i<counts.size();i++) {
            int available=counts.get(i);
            if(available<0) return null;
            result[i]=Math.min(available,left);
            left-=result[i];
        }
        return left==0 ? result : null;
    }
}
