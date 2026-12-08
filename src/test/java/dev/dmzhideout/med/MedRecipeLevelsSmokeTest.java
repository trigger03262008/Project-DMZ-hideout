package dev.dmzhideout.med;
public final class MedRecipeLevelsSmokeTest {
    public static void main(String[] args) {
        for(int station=-1;station<=5;station++)
            for(int required=-1;required<=5;required++)
                assert MedRecipeLevels.permits(station,required)==
                    (station>=1 && station<=3 && required>=1 && required<=3 && station>=required);
        System.out.println("Medical tier policy: OK");
    }
}
