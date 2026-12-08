package dev.dmzhideout.med;

/** Shared pure tier contract. Zero represents an unavailable station. */
public final class MedRecipeLevels {
    private MedRecipeLevels() {}
    public static boolean valid(int required) { return required>=1 && required<=3; }
    public static boolean permits(int station,int required) {
        return station>=1 && station<=3 && valid(required) && station>=required;
    }
}
