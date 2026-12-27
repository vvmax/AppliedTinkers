package dev.sigmarix.appliedtinkers;

import appeng.api.AEApi;
import appeng.api.definitions.IDefinitions;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.*;
import cpw.mods.fml.common.network.*;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.oredict.OreDictionary;
import tconstruct.smeltery.TinkerSmeltery;
import tconstruct.tools.TinkerTools;

@Mod(modid=AppliedTinkers.ID, name="Applied Tinkers", version="0.1.0",
    dependencies="required-after:appliedenergistics2;required-after:TConstruct;required-after:Mantle")
public class AppliedTinkers {
    public static final String ID = "appliedtinkers";
    @Mod.Instance(ID) public static AppliedTinkers instance;
    @SidedProxy(clientSide="dev.sigmarix.appliedtinkers.client.Client", serverSide="dev.sigmarix.appliedtinkers.AppliedTinkers$Common")
    public static Common proxy;
    public static FoundryBlock block;

    @Mod.EventHandler public void preInit(FMLPreInitializationEvent e) {
        block = new FoundryBlock();
        GameRegistry.registerBlock(block, "foundry");
        GameRegistry.registerTileEntity(Foundry.class, ID + ":foundry");
    }

    @Mod.EventHandler public void init(FMLInitializationEvent e) {
        NetworkRegistry.INSTANCE.registerGuiHandler(this, proxy);
        proxy.setup();
        IDefinitions ae = AEApi.instance().definitions();
        ItemStack assembler = ae.blocks().molecularAssembler().maybeStack(1).orNull();
        ItemStack processor = ae.materials().engProcessor().maybeStack(1).orNull();
        ItemStack fluix = ae.materials().fluixCrystal().maybeStack(1).orNull();
        if (assembler != null && processor != null && fluix != null && TinkerSmeltery.smeltery != null
                && TinkerTools.toolForge != null) {
            GameRegistry.addRecipe(new ItemStack(block), "FSF","PAP","BTB",
                'F', fluix, 'S', new ItemStack(TinkerSmeltery.smeltery,1,0),
                'P', processor, 'A', assembler, 'B', new ItemStack(TinkerSmeltery.smeltery,1,2),
                'T', new ItemStack(TinkerTools.toolForge,1,OreDictionary.WILDCARD_VALUE));
        }
    }

    public static class Common implements IGuiHandler {
        public void setup() {}
        public Object getServerGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) {
            TileEntity te = w.getTileEntity(x,y,z);
            if (id != 0 || !(te instanceof Foundry) || !((Foundry) te).allowed(p)) return null;
            return new FoundryContainer(p.inventory, (Foundry) te);
        }
        public Object getClientGuiElement(int id, EntityPlayer p, World w, int x, int y, int z) { return null; }
    }
}
