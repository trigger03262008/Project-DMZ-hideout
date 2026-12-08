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
        super(menu,inventory,title); imageWidth=284; imageHeight=224;
    }
    private static Component t(String key,Object...args){return Component.translatable("screen.dmzhideout.upgrade."+key,args);}
    @Override protected void init() {
        super.init();
        confirm=addRenderableWidget(Button.builder(t("confirm"),b->{
            if(minecraft!=null && minecraft.gameMode!=null && menu.reason()==UpgradePanelRules.READY)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,menu.tier());
        }).bounds(leftPos+12,topPos+190,178,22).build());
        addRenderableWidget(Button.builder(t("close"),b->onClose()).bounds(leftPos+196,topPos+190,76,22).build());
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
        g.fill(leftPos+12,topPos+60,leftPos+272,topPos+150,0xFF212A2D);
        g.fill(leftPos+12,topPos+156,leftPos+272,topPos+184,0xFF212A2D);
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,font.plainSubstrByWidth(title.getString(),260),12,10,WHITE,false);
        if(menu.tier()==0){g.drawString(font,t("loading"),12,40,GRAY,false);return;}
        boolean max=menu.tier()>=menu.maxTier();
        g.drawString(font,max?t("max_level",menu.tier()):t("level",menu.tier(),menu.tier()+1),12,38,WHITE,false);
        g.drawString(font,max?t("core_current",menu.core()):t("core",menu.core(),menu.requiredCore()),152,38,
                max||menu.core()>=menu.requiredCore()?GREEN:RED,false);
        if(!max) {
            for(int i=0;i<menu.materialCount();i++){
                int yRow=64+22*i;
                g.renderItem(new ItemStack(menu.material(i)),18,yRow);
                g.drawString(font,font.plainSubstrByWidth(menu.material(i).getDescription().getString(),145),40,yRow+4,WHITE,false);
                String quantity=menu.owned(i)+" / "+menu.required(i);
                g.drawString(font,quantity,266-font.width(quantity),yRow+4,
                        menu.creative()||menu.owned(i)>=menu.required(i)?GREEN:RED,false);
            }
        }
        String reason=switch(menu.reason()){
            case UpgradePanelRules.READY -> menu.creative()?"creative":"ready";
            case UpgradePanelRules.MAX -> "maximum";
            case UpgradePanelRules.OFFLINE -> "offline";
            case UpgradePanelRules.CORE -> "core_low";
            case UpgradePanelRules.MATERIALS -> "materials";
            case UpgradePanelRules.NO_RECIPE -> "no_recipe";
            default -> "loading";
        };
        g.drawString(font,t(reason),18,166,menu.reason()==UpgradePanelRules.READY?GREEN:GRAY,false);
    }
}
