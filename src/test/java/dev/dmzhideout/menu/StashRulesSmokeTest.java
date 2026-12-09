package dev.dmzhideout.menu;

public final class StashRulesSmokeTest {
    public static void main(String[] args) {
        for (int tier=1;tier<5;tier++) assert StashRules.upgradeCost(tier,5,16)==16*tier;
        assert StashRules.upgradeCost(5,5,16)==0;
        assert StashRules.upgradeCost(1,5,0)==0;
        assert StashRules.canUpgrade(true,false,false,16,16);
        assert !StashRules.canUpgrade(true,false,false,16,15);
        assert StashRules.canUpgrade(true,false,true,16,0);
        assert !StashRules.canUpgrade(false,false,true,16,64);
        assert !StashRules.canUpgrade(true,true,true,16,64);
        assert !StashRules.canUpgrade(true,false,true,0,64);
        assert StashRules.writable(269,270,false,true);
        assert !StashRules.writable(270,270,false,true);
        assert !StashRules.writable(-1,270,false,true);
        assert !StashRules.writable(0,270,true,true);
        assert !StashRules.writable(0,270,false,false);
        System.out.println("Stash permission, lock and upgrade rules: OK");
    }
}
