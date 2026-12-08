package dev.dmzhideout.construction;
public final class FacilityServiceLevelsSmokeTest {
    public static void main(String[] args) {
        int[] limits={0,6,12,24,0};
        for(int tier=0;tier<=4;tier++)
            for(int n=0;n<=25;n++)
                assert FacilityServiceLevels.allowsBasket(tier,n)==(n>0 && n<=limits[tier]);
        for(int station=0;station<=4;station++)
            for(int tool=-1;tool<=3;tool++)
                assert FacilityServiceLevels.allowsRepair(station,tool)==
                    (station>=2 && station<=3 && tool>=0 && tool<=2 && (tool<2 || station==3));
        System.out.println("Facility service levels: OK");
    }
}
