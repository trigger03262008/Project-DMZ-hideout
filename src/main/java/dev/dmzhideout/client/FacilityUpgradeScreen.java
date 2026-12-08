package dev.dmzhideout.client;

import dev.dmzhideout.construction.UpgradePanelRules;
import dev.dmzhideout.menu.FacilityUpgradeMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

public final class FacilityUpgradeScreen extends AbstractContainerScreen<FacilityUpgradeMenu> {
    private static final int WHITE=0xFFE5ECE8, GRAY=0xFFABB7B2, GREEN=0xFF92D6B9, RED=0xFFFF8585;
    private Button confirm;
    public FacilityUpgradeScreen(FacilityUpgradeMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title); imageWidth=284; imageHeight=184;
    }
    private static Component t(String key,Object...args){return Component.translatable("screen.dmzhideout.upgrade."+key,args);}
    @Override protected void init() {
        super.init();
        confirm=addRenderableWidget(Button.builder(t("confirm"),b->{
            if(minecraft!=null && minecraft.gameMode!=null && menu.reason()==UpgradePanelRules.READY)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.tier());
        }).bounds(leftPos+12,topPos+150,178,22).build());
        addRenderableWidget(Button.builder(t("close"),b->onClose()).bounds(leftPos+196,topPos+150,76,22).build());
    }
    @Override protected void containerTick() { super.containerTick(); confirm.active=menu.reason()==UpgradePanelRules.READY; }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        renderBackground(g);
        confirm.active=menu.reason()==UpgradePanelRules.READY;
        super.render(g,x,y,partial);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y) {
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xFF161D20);
        g.fill(leftPos+1,topPos+1,leftPos+imageWidth-1,topPos+30,0xFF263336);
        g.fill(leftPos+12,topPos+60,leftPos+272,topPos+110,0xFF212A2D);
        g.fill(leftPos+12,topPos+116,leftPos+272,topPos+144,0xFF212A2D);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,title,12,10,WHITE,false);
        if(menu.tier()==0){g.drawString(font,t("loading"),12,40,GRAY,false);return;}
        boolean max=menu.tier()>=menu.maxTier();
        g.drawString(font,max?t("max_level",menu.tier()):t("level",menu.tier(),menu.tier()+1),12,38,WHITE,false);
        g.drawString(font,max?t("core_current",menu.core()):t("core",menu.core(),menu.tier()+1),152,38,
                max||menu.core()>=menu.tier()+1?GREEN:RED,false);
        if(!max) {
            g.renderItem(new ItemStack(Items.IRON_INGOT),18,64);
            g.drawString(font,Items.IRON_INGOT.getDescription(),40,68,WHITE,false);
            g.drawString(font,menu.iron()+" / "+menu.needIron(),212,68,menu.creative()||menu.iron()>=menu.needIron()?GREEN:RED,false);
            g.renderItem(new ItemStack(menu.secondary()),18,86);
            g.drawString(font,menu.secondary().getDescription(),40,90,WHITE,false);
            g.drawString(font,menu.secondaryCount()+" / "+menu.needSecondary(),212,90,
                    menu.creative()||menu.secondaryCount()>=menu.needSecondary()?GREEN:RED,false);
        }
        String reason=switch(menu.reason()){
            case UpgradePanelRules.READY -> menu.creative()?"creative":"ready";
            case UpgradePanelRules.MAX -> "maximum";
            case UpgradePanelRules.OFFLINE -> "offline";
            case UpgradePanelRules.CORE -> "core_low";
            case UpgradePanelRules.MATERIALS -> "materials";
            default -> "loading";
        };
        g.drawString(font,t(reason),18,126,menu.reason()==UpgradePanelRules.READY?GREEN:GRAY,false);
    }
}
