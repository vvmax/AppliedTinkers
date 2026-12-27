package dev.sigmarix.appliedtinkers.client;

import cpw.mods.fml.client.registry.ISimpleBlockRenderingHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.sigmarix.appliedtinkers.*;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.*;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.TextureStitchEvent;
import org.lwjgl.opengl.GL11;

/** Chunk-baked crucible, spout and casting bed. Coordinates in sixteenths, front at north. */
public class FoundryRenderer implements ISimpleBlockRenderingHandler {
    private static final int STEEL=0, BRICK=1, COPPER=2, LAMP=3, MELT=4, CORE=5;
    private static final int[][] MODEL = {
        {1,0,1,15,2,15,STEEL}, {2,2,2,14,3,14,BRICK},
        {2,3,6,14,12,15,BRICK}, {1,12,5,15,13,16,STEEL},
        {2,13,6,14,14,15,MELT},
        {1,13,5,3,16,16,BRICK}, {13,13,5,15,16,16,BRICK},
        {3,13,5,13,16,7,BRICK}, {3,13,14,13,16,16,BRICK},
        {1,3,7,2,12,10,COPPER}, {14,3,7,15,12,10,COPPER},
        {1,3,12,2,12,14,STEEL}, {14,3,12,15,12,14,STEEL},
        {5,5,15,11,11,16,CORE},
        {2,3,4,5,11,6,STEEL}, {11,3,4,14,11,6,STEEL},
        {2,6,3,5,8,4,LAMP}, {11,6,3,14,8,4,LAMP},
        {5,8,5,11,12,6,STEEL}, {6,9,2,10,11,5,COPPER}, {7,8,2,9,9,4,COPPER},
        {4,3,1,12,4,6,STEEL}, {5,4,2,11,5,5,MELT},
        {4,4,1,12,5,2,COPPER}, {4,4,2,5,5,6,COPPER}, {11,4,2,12,5,6,COPPER},
        {5,4,5,11,5,6,COPPER}, {7,5,2,9,8,4,MELT}
    };
    public static FoundryRenderer instance;
    private final IIcon[] icons = new IIcon[7];
    public FoundryRenderer() { instance = this; }
    @SubscribeEvent public void textures(TextureStitchEvent.Pre event) {
        if (event.map.getTextureType() != 0) return;
        String[] names = {"appliedtinkers:steel","tinker:searedbrick","appliedtinkers:copper",
            "appliedtinkers:cold","appliedtinkers:fluix","appliedtinkers:molten","appliedtinkers:warning"};
        for (int i=0;i<names.length;i++) icons[i]=event.map.registerIcon(names[i]);
    }
    @Override public int getRenderId() { return FoundryBlock.renderId; }
    @Override public boolean shouldRender3DInInventory(int id) { return true; }
    @Override public boolean renderWorldBlock(IBlockAccess world,int x,int y,int z,Block block,int id,RenderBlocks rb) {
        TileEntity te = world.getTileEntity(x,y,z);
        int state = te instanceof Foundry ? ((Foundry)te).light : 0;
        render(rb,x,y,z,world.getBlockMetadata(x,y,z)&3,state,false);
        return true;
    }
    @Override public void renderInventoryBlock(Block b,int meta,int id,RenderBlocks rb) {
        renderItem(rb,2);
    }
    public void renderItem(RenderBlocks rb,int state) {
        GL11.glPushMatrix();
        GL11.glTranslatef(-.5f,-.5f,-.5f);
        render(rb,0,0,0,0,state,true);
        GL11.glPopMatrix();
    }
    private void render(RenderBlocks rb,int x,int y,int z,int turns,int state,boolean item) {
        Block block = AppliedTinkers.block;
        boolean all = rb.renderAllFaces;
        rb.renderAllFaces = true;
        for (int i=0;i<MODEL.length;i++) {
            if (i==MODEL.length-1 && state!=2) break;
            int[] part=MODEL[i];
            int x0=part[0],x1=part[3],z0=part[2],z1=part[5];
            for (int j=0;j<turns;j++) {
                int a=x0,b=x1;
                x0=16-z1; x1=16-z0; z0=a; z1=b;
            }
            rb.setRenderBounds(x0/16.,part[1]/16.,z0/16.,x1/16.,part[4]/16.,z1/16.);
            int mat = part[6];
            IIcon icon = icons[mat==LAMP ? 3+state : mat==MELT ? (state==2 ? 5 : 3) : mat==CORE ? (state==0 ? 3 : 4) : mat];
            if (item) faces(rb,block,icon);
            else if (rb.hasOverrideBlockTexture()) rb.renderStandardBlock(block,x,y,z);
            else {
                rb.setOverrideBlockTexture(icon);
                rb.renderStandardBlock(block,x,y,z);
                rb.clearOverrideBlockTexture();
            }
        }
        rb.renderAllFaces = all;
        rb.setRenderBounds(0,0,0,1,1,1);
    }
    private void faces(RenderBlocks rb,Block b,IIcon icon) {
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.setNormal(0,-1,0); rb.renderFaceYNeg(b,0,0,0,icon);
        t.setNormal(0,1,0); rb.renderFaceYPos(b,0,0,0,icon);
        t.setNormal(0,0,-1); rb.renderFaceZNeg(b,0,0,0,icon);
        t.setNormal(0,0,1); rb.renderFaceZPos(b,0,0,0,icon);
        t.setNormal(-1,0,0); rb.renderFaceXNeg(b,0,0,0,icon);
        t.setNormal(1,0,0); rb.renderFaceXPos(b,0,0,0,icon);
        t.draw();
    }
}
