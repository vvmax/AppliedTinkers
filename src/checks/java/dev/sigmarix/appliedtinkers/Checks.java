package dev.sigmarix.appliedtinkers;

import java.io.File;
import java.lang.reflect.Proxy;
import java.lang.reflect.InvocationHandler;
import java.util.*;
import appeng.api.AEApi;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.*;
import appeng.api.networking.crafting.*;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import net.minecraft.inventory.*;
import net.minecraft.nbt.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.*;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderFlat;
import net.minecraft.world.storage.ISaveHandler;
import tconstruct.tools.TinkerTools;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.crafting.*;
import tconstruct.smeltery.TinkerSmeltery;
import net.minecraft.item.ItemStack;
import net.minecraft.init.*;

public class Checks {

    static int checks;
    static void expect(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        System.out.println("PASS "+(++checks)+" "+label);
    }

    static ItemStack card(ItemStack out, ItemStack... input) {
        ItemStack pattern = AEApi.instance().definitions().items().encodedPattern().maybeStack(1).get();
        NBTTagCompound data = new NBTTagCompound();
        NBTTagList in = new NBTTagList(), outputs = new NBTTagList();
        for (ItemStack stack : input) in.appendTag(stack.writeToNBT(new NBTTagCompound()));
        outputs.appendTag(out.writeToNBT(new NBTTagCompound()));
        data.setTag("in",in);
        data.setTag("out",outputs);
        data.setBoolean("crafting",false);
        pattern.setTagCompound(data);
        return pattern;
    }
    static ICraftingPatternDetails pattern(ItemStack card) {
        return ((ICraftingPatternItem)card.getItem()).getPatternForItem(card,world);
    }
    static InventoryCrafting table(ItemStack... items) {
        InventoryCrafting table = new InventoryCrafting(new Container() {
            public boolean canInteractWith(EntityPlayer p) { return true; }
        },3,3);
        for (int i=0; i<items.length; i++) table.setInventorySlotContents(i,items[i]);
        return table;
    }

    static Fixture world;
    static void verify() throws Exception {
        world = new Fixture();
        appeng.api.definitions.IDefinitions ae = AEApi.instance().definitions();
        ItemStack fluix = ae.materials().fluixCrystal().maybeStack(1).get();
        ItemStack processor = ae.materials().engProcessor().maybeStack(1).get();
        ItemStack brick = new ItemStack(TinkerSmeltery.smeltery,1,2);
        InventoryCrafting craft = table(fluix,new ItemStack(TinkerSmeltery.smeltery),fluix,
            processor,ae.blocks().molecularAssembler().maybeStack(1).get(),processor,
            brick,new ItemStack(TinkerTools.toolForge),brick);
        ItemStack made = net.minecraft.item.crafting.CraftingManager.getInstance().findMatchingRecipe(craft,world);
        expect(made!=null && made.getItem()==net.minecraft.item.Item.getItemFromBlock(AppliedTinkers.block),
            "registered survival recipe");
        ItemStack ore = new ItemStack(Blocks.iron_ore);
        ItemStack ingots = new ItemStack(Items.iron_ingot,2);
        ItemStack cast = new ItemStack(TinkerSmeltery.metalPattern,1,0);
        ItemStack[] molds = {cast};
        ItemStack card = card(ingots,ore);
        ICraftingPatternDetails p = pattern(card);
        expect(p != null && !p.isCraftable(),"native processing pattern");
        expect(Recipes.resolve(p,molds) != null,"iron ore to two ingots");
        expect(Recipes.resolve(p,new ItemStack[0]) == null,"missing cast");
        expect(Recipes.resolve(pattern(card(new ItemStack(Items.iron_ingot),ore)),molds)==null,"no excess melt");
        expect(Recipes.resolve(pattern(card(new ItemStack(Items.diamond),ore)),molds)==null,"forged output");
        expect(Recipes.resolve(pattern(card(new ItemStack(Blocks.iron_block),new ItemStack(Items.iron_ingot,9))),molds)!=null,"basin");
        ItemStack head = new ItemStack(TinkerTools.pickaxeHead,1,2);
        ItemStack rod = new ItemStack(TinkerTools.toolRod,1,2);
        ItemStack binding = new ItemStack(TinkerTools.binding,1,2);
        ItemStack twoRods=rod.copy();
        twoRods.stackSize=2;
        expect(Recipes.resolve(pattern(card(twoRods,new ItemStack(Items.iron_ingot))),
            new ItemStack[]{new ItemStack(TinkerSmeltery.metalPattern,1,1)})!=null,"two 72 mB rods from one ingot");
        expect(Recipes.resolve(pattern(card(head,new ItemStack(Items.iron_ingot))),
            new ItemStack[]{new ItemStack(TinkerSmeltery.metalPattern,1,2)})!=null,"iron pickaxe head");
        ItemStack pick = ToolBuilder.instance.buildTool(head,rod,binding,null,"");
        expect(pick != null && pick.getItem() == TinkerTools.pickaxe,"TConstruct iron pickaxe");
        Recipes tool = Recipes.resolve(pattern(card(pick,head,rod,binding)),molds);
        expect(tool != null && tool.accepts(table(binding,rod,head)),"tool NBT and reordered CPU delivery");
        pick.getTagCompound().setInteger("forged",100);
        expect(Recipes.resolve(pattern(card(pick,head,rod,binding)),molds)==null,"forged tool NBT");
        ItemStack copper = ingot(TinkerSmeltery.moltenCopperFluid,3,cast);
        ItemStack tin = ingot(TinkerSmeltery.moltenTinFluid,1,cast);
        ItemStack bronze = ingot(TinkerSmeltery.moltenBronzeFluid,4,cast);
        Recipes alloy = Recipes.resolve(pattern(card(bronze,copper,tin)),molds);
        expect(alloy!=null && alloy.accepts(table(tin,copper)),"three copper plus tin to four bronze");
        copper.stackSize--;
        expect(Recipes.resolve(pattern(card(bronze,copper,tin)),molds)==null,"invalid alloy ratio");

        Foundry f = machine(null);
        f.inventory.setInventorySlotContents(0,card);
        f.inventory.setInventorySlotContents(1,card(new ItemStack(Items.diamond),ore));
        f.inventory.setInventorySlotContents(9,cast);
        f.updateEntity();
        expect(f.valid==1 && f.invalid==2,"only valid cards enabled");
        List<ICraftingPatternDetails> published = new ArrayList<>();
        f.provideCrafting(proxy(ICraftingProviderHelper.class,(o,m,a)->{published.add((ICraftingPatternDetails)a[1]);return null;}));
        expect(published.size()==1,"ME provider");
        expect(!f.pushPattern(p,table(ore,ore)) && !f.pushPattern(p,table()),"reject extra or missing input");
        ItemStack renamed = ore.copy().setStackDisplayName("changed");
        expect(!f.pushPattern(p,table(renamed)),"reject wrong NBT");
        expect(f.pushPattern(p,table(ore)) && ore.stackSize==1 && !f.pushPattern(p,table(ore)),"accept once without changing CPU table");
        int start = f.remaining;
        f.updateEntity();
        expect(f.remaining==start && f.status==Foundry.State.LOW_POWER,"power pause");
        power = true;
        world.signal = true;
        f.updateEntity();
        expect(f.remaining==start && f.status==Foundry.State.PAUSED,"redstone pause");
        world.signal = false;
        active = false;
        f.updateEntity();
        expect(f.remaining==start && f.status==Foundry.State.OFFLINE,"channel pause");
        active = true;
        for(int i=12;i<15;i++) f.inventory.setInventorySlotContents(i,AEApi.instance().definitions().materials().cardSpeed().maybeStack(1).get());
        f.updateEntity();
        expect(f.remaining==start-8,"three speed cards");
        NBTTagCompound save = new NBTTagCompound();
        f.writeToNBT(save);
        List<ItemStack> drops = f.unpack();
        expect(drops.size()==7 && Recipes.same(drops.get(0),ore) && f.unpack().isEmpty(),"refund once before completion");
        f = machine(save);
        expect(f.remaining==start-8 && f.rate()==8,"reload active job");
        for (int t=0;t<start;t++) f.updateEntity();
        expect(f.status==Foundry.State.FULL && f.isBusy() && inserted==0,"full network holds output");
        room = 1;
        for(int t=0;t<6;t++) f.updateEntity();
        expect(inserted==1 && f.isBusy(),"partial delivery");
        f.writeToNBT(save);
        drops = f.unpack();
        expect(drops.size()==7 && Recipes.same(drops.get(0),ingots) && drops.get(0).stackSize==1,"drop only remainder");
        f = machine(save);
        room = 20;
        for(int t=0;t<20;t++) f.updateEntity();
        expect(inserted==2 && !f.isBusy(),"reload and finish exactly once");
        f.inventory.setInventorySlotContents(9,null);
        expect(!f.pushPattern(p,table(ore)),"removed mold invalidates offer");
        f.inventory.setInventorySlotContents(2,ae.items().encodedPattern().maybeStack(1).get());
        f.updateEntity();
        expect((f.invalid & 4)!=0,"malformed card stays removable");
        network(card,cast,ore,ingots);
        System.out.println("COMPLETED "+checks+" checks");
    }

    static ItemStack ingot(net.minecraftforge.fluids.Fluid fluid,int count,ItemStack cast) {
        ItemStack stack = TConstructRegistry.getTableCasting().getCastingRecipe(
            new net.minecraftforge.fluids.FluidStack(fluid,144),cast).getResult();
        stack.stackSize=count;
        return stack;
    }

    static boolean active=true, power;
    static void network(ItemStack card, ItemStack cast, ItemStack ore, ItemStack ingots) throws Exception {
        // AE2 normally constructs this singleton when opening the save directory.
        File dir = new File("ae-fixture");
        dir.mkdirs();
        Class<?> type = appeng.core.worlddata.WorldData.class;
        java.lang.reflect.Constructor<?> constructor = type.getDeclaredConstructor(File.class);
        constructor.setAccessible(true);
        Object data = constructor.newInstance(dir);
        java.lang.reflect.Field singleton = type.getDeclaredField("instance");
        singleton.setAccessible(true);
        singleton.set(null,data);
        java.lang.reflect.Method start = type.getDeclaredMethod("onServerStarting");
        start.setAccessible(true);
        start.invoke(data);

        Foundry a = world.attach(64,new Foundry());
        Foundry b = world.attach(65,new Foundry());
        a.inventory.setInventorySlotContents(0,card.copy());
        a.inventory.setInventorySlotContents(9,cast.copy());
        a.updateEntity();
        b.updateEntity();
        IGrid grid = a.getActionableNode().getGrid();
        expect(grid==b.getActionableNode().getGrid(),"adjacent native nodes join");
        tick(a,b,120,true);
        expect(a.getActionableNode().isActive(),"powered AE2 channel");
        ICraftingGrid cache = grid.getCache(ICraftingGrid.class);
        IAEItemStack want = AEApi.instance().storage().createItemStack(ingots);
        expect(cache.getCraftingFor(want,null,0,world).size()==1,"native crafting cache publishes");
        tick(a,b,1500,false);
        expect(!a.getActionableNode().isActive() && cache.getCraftingFor(want,null,0,world).isEmpty(),"power loss withdraws offer");
        tick(a,b,120,true);
        expect(cache.getCraftingFor(want,null,0,world).size()==1,"restored offer");
        expect(a.pushPattern(cache.getCraftingFor(want,null,0,world).iterator().next(),table(ore)),"accept cached pattern");
        tick(a,b,8,true);
        expect(a.remaining>0 && a.remaining<a.total,"real AE power advances batch");
        NBTTagCompound save = new NBTTagCompound();
        a.writeToNBT(save);
        a.onChunkUnload();
        expect(a.getActionableNode()==null,"chunk unload detaches");
        Foundry loaded = new Foundry();
        loaded.readFromNBT(save);
        world.attach(64,loaded);
        loaded.updateEntity();
        tick(loaded,b,250,true);
        expect(loaded.getActionableNode().isActive() && loaded.status==Foundry.State.FULL,"rejoin, finish, retain output without cell");
        loaded.invalidate();
        b.invalidate();
    }

    static void tick(Foundry a,Foundry b,int count,boolean powered) {
        for (int i=0;i<count;i++) {
            IEnergyGrid power = a.getActionableNode().getGrid().getCache(IEnergyGrid.class);
            if (powered) power.injectPower(16,appeng.api.config.Actionable.MODULATE);
            appeng.hooks.TickHandler.INSTANCE.onTick(new cpw.mods.fml.common.gameevent.TickEvent.ServerTickEvent(
                cpw.mods.fml.common.gameevent.TickEvent.Phase.END));
            a.updateEntity();
            b.updateEntity();
        }
    }
    static int room,inserted;

    @SuppressWarnings("unchecked")
    static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(),new Class[]{type},handler);
    }
    static Foundry machine(NBTTagCompound save) throws Exception {
        Foundry f = new Foundry();
        f.setWorldObj(world);
        if (save!=null) f.readFromNBT(save);
        IEnergyGrid energy = proxy(IEnergyGrid.class,(o,m,a)->power ? (double)a[0] : 0.0);
        IMEMonitor<?> monitor = proxy(IMEMonitor.class,(o,m,a)->{
            IAEItemStack stack = ((IAEItemStack)a[0]).copy();
            int accepted = Math.min(room,(int)stack.getStackSize());
            room -= accepted;
            inserted += accepted;
            stack.setStackSize(stack.getStackSize()-accepted);
            return stack.getStackSize()==0 ? null : stack;
        });
        IStorageGrid storage = proxy(IStorageGrid.class,(o,m,a)->monitor);
        IGrid grid = proxy(IGrid.class,(o,m,a)->m.getName().equals("getCache") ?
            (a[0]==IEnergyGrid.class ? energy : storage) : null);
        IGridNode node = proxy(IGridNode.class,(o,m,a)->m.getName().equals("isActive") ? active :
            m.getName().equals("getGrid") ? grid : null);
        java.lang.reflect.Field field = Foundry.class.getDeclaredField("node");
        field.setAccessible(true);
        field.set(f,node);
        return f;
    }
    static class Fixture extends World {
        boolean signal;
        final Map<Integer,Foundry> tiles=new HashMap<>();
        Foundry attach(int x,Foundry tile) { tile.setWorldObj(this); tile.xCoord=x; tile.yCoord=64; tiles.put(x,tile); return tile; }
        @Override public TileEntity getTileEntity(int x,int y,int z) { return y==64 && z==0 ? tiles.get(x) : null; }
        Fixture() {
            super(proxy(ISaveHandler.class,(p,m,a)->null),"checks",
                new WorldSettings(1,WorldSettings.GameType.CREATIVE,false,false,WorldType.FLAT),
                new WorldProviderSurface(),new Profiler());
        }
        @Override public boolean isBlockIndirectlyGettingPowered(int x,int y,int z) { return signal; }
        @Override public net.minecraft.block.Block getBlock(int x,int y,int z) { return Blocks.air; }
        @Override public void markTileEntityChunkModified(int x,int y,int z,TileEntity tile) {}
        @Override protected IChunkProvider createChunkProvider() { return new ChunkProviderFlat(this,1,false,"2;0;1;"); }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
    }
}
