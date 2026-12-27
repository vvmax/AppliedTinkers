package dev.sigmarix.appliedtinkers.client;

import dev.sigmarix.appliedtinkers.*;
import java.util.Locale;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.Slot;
import org.lwjgl.opengl.GL11;

public class FoundryScreen extends GuiContainer {
    private final int[] data;
    public FoundryScreen(FoundryContainer c) {
        super(c);
        data=c.data;
        xSize=192;
        ySize=224;
    }
    private void box(int x,int y,int w,int h,int color) { drawRect(x,y,x+w,y+h,0xff000000|color); }
    private void inset(int x,int y,int w,int h,int color) {
        box(x,y,w,h,0xf3f3f5);
        box(x,y,w-1,h-1,0x41414b);
        box(x+1,y+1,w-2,h-2,color);
    }
    private boolean small(String text) {
        return width==mc.displayWidth && fontRendererObj.getUnicodeFlag() && SmallFont.supports(text);
    }
    private int textWidth(String text) { return small(text) ? text.length()*6-1 : fontRendererObj.getStringWidth(text); }
    private void label(String text,int x,int y,int color) {
        if (small(text)) SmallFont.draw(text,x,y,color);
        else fontRendererObj.drawString(text,x,y,color);
    }
    private void right(String text,int x,int y,int color) { label(text,x-textWidth(text),y,color); }

    @Override protected void drawGuiContainerBackgroundLayer(float f,int mouseX,int mouseY) {
        GL11.glPushMatrix();
        GL11.glTranslatef(guiLeft,guiTop,0);
        box(1,1,190,222,0x1d1b25);
        box(3,3,186,218,0x70707c);
        box(3,3,184,216,0xf1f0ef);
        box(5,5,182,214,0xc0c1c7);
        inset(9,8,174,16,0x383440);
        box(13,12,3,8,0xffab4a);
        label(I18n.format("tile.appliedtinkers.foundry.name"),21,12,0xfff2d6);
        right("ME  "+Math.max(0,data[3])+"/9",177,12,0xccbaff);
        label(I18n.format("at.patterns"),14,28,0x35303c);
        label(I18n.format("at.molds"),14,64,0x35303c);
        right(I18n.format("at.speed"),177,64,0x35303c);
        for (int i=0;i<inventorySlots.inventorySlots.size();i++) {
            Slot s = inventorySlots.getSlot(i);
            int x=s.xDisplayPosition-1,y=s.yDisplayPosition-1;
            inset(x,y,18,18,i<9 ? 0x7d798d : i<12 ? 0x918077 : i<15 ? 0x777e91 : 0x85858b);
            if (i<9) box(x+1,y+18,16,2,data[2]>=0 && (data[2]&(1<<i))!=0 ? 0xc12d27 : s.getHasStack() ? 0x3e986e : 0x94939c);
        }
        inset(76,74,40,18,0x40394f);
        String rate="x"+Math.max(1,data[4]);
        label(rate,96-textWidth(rate)/2,79,0xd3c0ff);
        inset(10,97,172,26,0x292933);
        Foundry.State state = Foundry.State.values()[Math.max(0,data[0])];
        boolean busy = state==Foundry.State.CASTING || state==Foundry.State.ASSEMBLING;
        int accent = busy ? 0xffb046 : state==Foundry.State.READY ? 0x7fe6bd : 0xff9a83;
        label(I18n.format("at."+state.name().toLowerCase(Locale.ROOT)),15,102,accent);
        if (busy) right(data[1]+"%",176,102,0xfde9cb);
        box(15,114,162,4,0x15151b);
        if (data[1]>0) box(15,114,162*data[1]/100,4,accent);
        label(I18n.format("container.inventory"),14,126,0x35303c);
        GL11.glPopMatrix();
        GL11.glColor4f(1,1,1,1);
    }
    @Override public void drawScreen(int x,int y,float ticks) {
        super.drawScreen(x,y,ticks);
        if (x-guiLeft<10 || x-guiLeft>181) return;
        int dy=y-guiTop;
        if (dy>=27 && dy<38) drawHoveringText(fontRendererObj.listFormattedStringToWidth(I18n.format("at.tip"),128),x,y,fontRendererObj);
        if (dy>=63 && dy<74) drawHoveringText(fontRendererObj.listFormattedStringToWidth(I18n.format("at.help"),128),x,y,fontRendererObj);
    }
}
