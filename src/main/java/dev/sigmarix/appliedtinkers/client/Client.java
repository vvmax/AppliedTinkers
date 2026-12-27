package dev.sigmarix.appliedtinkers.client;

import cpw.mods.fml.client.registry.RenderingRegistry;
import dev.sigmarix.appliedtinkers.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;

public class Client extends AppliedTinkers.Common {
    @Override public void setup() {
        FoundryBlock.renderId = RenderingRegistry.getNextAvailableRenderId();
        FoundryRenderer renderer = new FoundryRenderer();
        MinecraftForge.EVENT_BUS.register(renderer);
        RenderingRegistry.registerBlockHandler(renderer);
    }
    @Override public Object getClientGuiElement(int id,EntityPlayer p,World w,int x,int y,int z) {
        TileEntity te = w.getTileEntity(x,y,z);
        return id == 0 && te instanceof Foundry ? new FoundryScreen(new FoundryContainer(p.inventory,(Foundry)te)) : null;
    }
}
