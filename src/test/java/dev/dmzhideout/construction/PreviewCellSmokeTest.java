package dev.dmzhideout.construction;
public final class PreviewCellSmokeTest {
    public static void main(String[] args) {
        assert PreviewCell.classify(true,false)==PreviewCell.CORRECT;
        assert PreviewCell.classify(false,true)==PreviewCell.MISSING;
        assert PreviewCell.classify(false,false)==PreviewCell.WRONG;
        assert PreviewCell.classify(true,true)==PreviewCell.CORRECT;
        System.out.println("Preview cell classification: OK");
    }
}
