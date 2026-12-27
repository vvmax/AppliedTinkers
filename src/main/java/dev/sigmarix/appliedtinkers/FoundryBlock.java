package dev.sigmarix.appliedtinkers;

import net.minecraft.block.*;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

public class FoundryBlock extends BlockContainer {
    public static int renderId = -1;
    public FoundryBlock() {
        super(Material.iron);
        setBlockName("appliedtinkers.foundry");
        setBlockTextureName("appliedtinkers:steel");
        setCreativeTab(CreativeTabs.tabRedstone);
        setStepSound(soundTypeMetal);
        setHardness(4);
        setResistance(10);
        setHarvestLevel("pickaxe", 1);
    }
    @Override public boolean isOpaqueCube() { return false; }
    @Override public boolean renderAsNormalBlock() { return false; }
    @Override public int getRenderType() { return renderId; }
    @Override public TileEntity createNewTileEntity(World w, int meta) { return new Foundry(); }

    @Override public void onBlockPlacedBy(World w, int x, int y, int z, EntityLivingBase who, ItemStack stack) {
        if (w.isRemote) return;
        w.setBlockMetadataWithNotify(x,y,z,MathHelper.floor_double(who.rotationYaw / 90 + .5) & 3,2);
        TileEntity te = w.getTileEntity(x,y,z);
        if (te instanceof Foundry && who instanceof EntityPlayer) ((Foundry) te).owner((EntityPlayer) who);
    }
    @Override public int damageDropped(int meta) { return 0; }

    @Override public boolean onBlockActivated(World w,int x,int y,int z,EntityPlayer p,int side,float a,float b,float c) {
        if (p.isSneaking()) return false;
        if (!w.isRemote) p.openGui(AppliedTinkers.instance,0,w,x,y,z);
        return true;
    }

    @Override public void breakBlock(World w,int x,int y,int z,Block old,int meta) {
        TileEntity tile = w.getTileEntity(x,y,z);
        if (!w.isRemote && tile instanceof Foundry)
            for (ItemStack drop : ((Foundry) tile).unpack())
                w.spawnEntityInWorld(new EntityItem(w,x+.5,y+.5,z+.5,drop));
        super.breakBlock(w,x,y,z,old,meta);
    }
}
