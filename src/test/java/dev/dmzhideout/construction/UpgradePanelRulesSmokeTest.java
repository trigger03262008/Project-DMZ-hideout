package dev.dmzhideout.construction;
public final class UpgradePanelRulesSmokeTest {
    public static void main(String[] args){
        assert UpgradePanelRules.reason(0,0,false,0,0,0,0,0,false)==UpgradePanelRules.LOADING;
        assert UpgradePanelRules.reason(1,3,false,3,32,16,16,8,false)==UpgradePanelRules.OFFLINE;
        assert UpgradePanelRules.reason(1,3,true,1,32,16,16,8,false)==UpgradePanelRules.CORE;
        assert UpgradePanelRules.reason(1,3,true,2,15,8,16,8,false)==UpgradePanelRules.MATERIALS;
        assert UpgradePanelRules.reason(1,3,true,2,16,7,16,8,false)==UpgradePanelRules.MATERIALS;
        assert UpgradePanelRules.reason(1,3,true,2,16,8,16,8,false)==UpgradePanelRules.READY;
        assert UpgradePanelRules.reason(2,3,true,3,0,0,32,16,true)==UpgradePanelRules.READY;
        assert UpgradePanelRules.reason(3,3,true,5,99,99,0,0,false)==UpgradePanelRules.MAX;
        assert UpgradePanelRules.accepts(UpgradePanelRules.READY,1,1);
        assert !UpgradePanelRules.accepts(UpgradePanelRules.READY,2,1);
        assert !UpgradePanelRules.accepts(UpgradePanelRules.OFFLINE,1,1);
        assert !UpgradePanelRules.accepts(UpgradePanelRules.READY,3,3);
        assert UpgradePanelRules.dataReason(1,3,true,5,2,false,true,true)==UpgradePanelRules.NO_RECIPE;
        assert UpgradePanelRules.dataReason(1,3,true,2,4,true,true,false)==UpgradePanelRules.CORE;
        assert UpgradePanelRules.dataReason(1,3,true,4,4,true,false,false)==UpgradePanelRules.MATERIALS;
        assert UpgradePanelRules.dataReason(1,3,true,4,4,true,false,true)==UpgradePanelRules.READY;
        System.out.println("Upgrade panel policy: OK");
    }
}
