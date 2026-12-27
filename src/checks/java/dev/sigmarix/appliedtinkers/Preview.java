package dev.sigmarix.appliedtinkers;

import appeng.api.AEApi;
import cpw.mods.fml.common.*;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import dev.sigmarix.appliedtinkers.client.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.*;
import net.minecraft.item.ItemStack;
import net.minecraft.stats.StatFileWriter;
import net.minecraft.util.ScreenShotHelper;
import org.lwjgl.opengl.GL11;
import tconstruct.smeltery.TinkerSmeltery;
import tconstruct.tools.TinkerTools;
import java.io.File;

@Mod(modid="appliedtinkerschecks",name="Foundry previews",version="1",dependencies="required-after:appliedtinkers")
public class Preview {
    int stage;
    boolean advance;
    @Mod.EventHandler public void init(FMLInitializationEvent e) {
        if (e.getSide().isClient()) FMLCommonHandler.instance().bus().register(this);
    }
    @SubscribeEvent public void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (stage==0 && mc.currentScreen instanceof GuiMainMenu) {
            stage++;
            mc.displayGuiScreen(new Models());
        } else if (advance) {
            advance=false;
            if (stage>4) {
                mc.displayGuiScreen(new GuiMainMenu());
                mc.thePlayer=null;
                mc.shutdown();
                return;
            }
            Checks.Fixture world = new Checks.Fixture();
            world.isRemote = true;
            mc.thePlayer = new EntityClientPlayerMP(mc,world,mc.getSession(),null,new StatFileWriter());
            Foundry tile = new Foundry();
            tile.setWorldObj(world);
            FoundryContainer c = new FoundryContainer(mc.thePlayer.inventory,tile);
            Foundry.State[] states = {Foundry.State.EMPTY,Foundry.State.CASTING,Foundry.State.INVALID,Foundry.State.FULL};
            Foundry.State state = states[stage-1];
            if (stage>1) {
                tile.inventory.setInventorySlotContents(0,Checks.card(new ItemStack(Items.iron_ingot,2),new ItemStack(Blocks.iron_ore)));
                tile.inventory.setInventorySlotContents(1,Checks.card(new ItemStack(TinkerTools.pickaxeHead,1,2),new ItemStack(Items.iron_ingot)));
                if (stage!=3) {
                    tile.inventory.setInventorySlotContents(9,new ItemStack(TinkerSmeltery.metalPattern,1,0));
                    tile.inventory.setInventorySlotContents(10,new ItemStack(TinkerSmeltery.metalPattern,1,2));
                }
                for (int i=12;i<14;i++) tile.inventory.setInventorySlotContents(i,AEApi.instance().definitions().materials().cardSpeed().maybeStack(1).get());
                mc.thePlayer.inventory.setInventorySlotContents(0,new ItemStack(Blocks.iron_ore,32));
                mc.thePlayer.inventory.setInventorySlotContents(1,new ItemStack(Items.iron_ingot,16));
                mc.thePlayer.inventory.setInventorySlotContents(2,new ItemStack(AppliedTinkers.block));
            }
            c.data[0]=state.ordinal(); c.data[1]=stage==2 ? 63 : stage==4 ? 100 : 0;
            c.data[2]=stage==3 ? 3 : 0;
            c.data[3]=stage%2==0 ? 2 : 0;
            c.data[4]=tile.rate();
            mc.gameSettings.guiScale = stage==4 ? 1 : 2;
            stage++;
            mc.displayGuiScreen(new FoundryScreen(c) {
                int frames;
                @Override public void drawScreen(int x,int y,float t) {
                    super.drawScreen(0,0,t);
                    if (++frames==8) snapshot(state.name().toLowerCase(java.util.Locale.ROOT));
                }
            });
        }
    }
    void snapshot(String name) {
        Minecraft mc=Minecraft.getMinecraft();
        ScreenShotHelper.saveScreenshot(new File("."),name+".png",mc.displayWidth,mc.displayHeight,mc.getFramebuffer());
        if (GL11.glGetError()!=0) throw new AssertionError("GL error");
        advance=true;
    }
    class Models extends GuiScreen {
        int frames;
        final RenderBlocks rb=new RenderBlocks();
        @Override public void drawScreen(int mx,int my,float partial) {
            drawGradientRect(0,0,width,height,0xff302a40,0xff161622);
            drawCenteredString(fontRendererObj,"Applied Tinkers",width/2,55,0xffc880);
            drawCenteredString(fontRendererObj,"МЭ-литейная",width/2,73,0xf0e3ff);
            for (int i=0;i<3;i++) {
                int x=(i*2+1)*width/6;
                GL11.glPushMatrix();
                GL11.glTranslatef(x,height*.49f,115);
                GL11.glScalef(116,-116,116);
                GL11.glRotatef(i==2 ? 36 : 24,1,0,0);
                GL11.glRotatef(i==0 ? 145 : i==1 ? 210 : 35,0,1,0);
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(0x803A);
                GL11.glColor4f(1,1,1,1);
                mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
                RenderHelper.enableStandardItemLighting();
                OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,240,240);
                FoundryRenderer.instance.renderItem(rb,i==0 ? 1 : 2);
                RenderHelper.disableStandardItemLighting();
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glPopMatrix();
                drawCenteredString(fontRendererObj,new String[]{"Ожидание","Литьё","Вид сзади"}[i],x,height-104,0xe7dcff);
            }
            if (++frames==12) snapshot("foundry");
        }
    }
}
