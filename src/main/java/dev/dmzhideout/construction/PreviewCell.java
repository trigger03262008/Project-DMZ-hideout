package dev.dmzhideout.construction;

/** Shared visual semantics for foundation and facility cells. */
public enum PreviewCell {
    CORRECT, MISSING, WRONG;
    public static PreviewCell classify(boolean matches, boolean empty) {
        return matches ? CORRECT : empty ? MISSING : WRONG;
    }
}
