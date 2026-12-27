package dev.sigmarix.appliedtinkers;

import java.util.*;
import appeng.api.AEApi;
import appeng.api.config.*;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.*;
import appeng.api.networking.crafting.*;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.*;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import tconstruct.smeltery.TinkerSmeltery;

public class Foundry extends TileEntity implements IGridHost, IGridBlock, IActionHost, ICraftingProvider {
    public static final int PATTERNS = 9, SPEED = 12, SIZE = 15;
    public enum State { OFFLINE, EMPTY, INVALID, READY, PAUSED, LOW_POWER, CASTING, ASSEMBLING, FULL }
    private IGridNode node;
    private NBTTagCompound gridData = new NBTTagCompound();
    private int owner = -1;
    private boolean online, refresh = true, loading;
    private int ticks;
    private final ICraftingPatternDetails[] published = new ICraftingPatternDetails[PATTERNS];
    private final List<ItemStack> materials = new ArrayList<>();
    private ItemStack result;
    private boolean tool;
    int total, remaining, invalid, valid;
    State status = State.OFFLINE;
    public int light;

    public final InventoryBasic inventory = new InventoryBasic("tile.appliedtinkers.foundry.name",false,SIZE) {
        @Override public int getInventoryStackLimit() { return 1; }
        @Override public boolean isItemValidForSlot(int i, ItemStack s) {
            if (s == null) return false;
            if (i < PATTERNS) return AEApi.instance().definitions().items().encodedPattern().isSameAs(s);
            if (i < SPEED) return s.getItem() == TinkerSmeltery.metalPattern;
            return AEApi.instance().definitions().materials().cardSpeed().isSameAs(s);
        }
        @Override public void markDirty() {
            if (loading) return;
            refresh = true;
            if (worldObj != null && !worldObj.isRemote) Foundry.this.markDirty();
        }
    };

    void owner(EntityPlayer p) {
        owner = AEApi.instance().registries().players().getID(p);
        if (node != null) node.setPlayerID(owner);
        markDirty();
    }
    boolean allowed(EntityPlayer p) {
        if (isInvalid() || worldObj.getTileEntity(xCoord,yCoord,zCoord) != this
                || p.getDistanceSq(xCoord+.5,yCoord+.5,zCoord+.5) > 64) return false;
        if (worldObj.isRemote) return true;
        if (node == null || node.getGrid() == null) return false;
        ISecurityGrid security = node.getGrid().getCache(ISecurityGrid.class);
        return !security.isAvailable() || security.hasPermission(p,SecurityPermissions.BUILD);
    }

    private ItemStack[] molds() {
        ItemStack[] molds = new ItemStack[SPEED - PATTERNS];
        for (int i=0; i<molds.length; i++) molds[i] = inventory.getStackInSlot(PATTERNS+i);
        return molds;
    }
    int rate() {
        int rate = 1;
        for (int i=SPEED; i<SIZE; i++)
            if (inventory.isItemValidForSlot(i, inventory.getStackInSlot(i))) rate *= 2;
        return rate;
    }

    private void scan() {
        invalid = valid = 0;
        Arrays.fill(published, null);
        ItemStack[] molds = molds();
        for (int i=0; i<PATTERNS; i++) {
            ItemStack card = inventory.getStackInSlot(i);
            if (card == null) continue;
            try {
                if (inventory.isItemValidForSlot(i,card)) {
                    ICraftingPatternDetails d = ((ICraftingPatternItem)card.getItem()).getPatternForItem(card.copy(),worldObj);
                    if (Recipes.resolve(d,molds) != null) {
                        published[i] = d;
                        valid++;
                        continue;
                    }
                }
            } catch (RuntimeException malformed) {
                // A stale card or custom recipe must remain removable.
            }
            invalid |= 1 << i;
        }
    }

    @Override public void provideCrafting(ICraftingProviderHelper helper) {
        if (!active()) return;
        if (refresh) scan();
        for (ICraftingPatternDetails d : published) if (d != null) helper.addCraftingOption(this,d);
    }
    private boolean active() { return node != null && node.isActive() && !isInvalid(); }
    private boolean paused() { return worldObj.isBlockIndirectlyGettingPowered(xCoord,yCoord,zCoord); }
    @Override public boolean isBusy() { return result != null || !active() || paused(); }

    @Override public boolean pushPattern(ICraftingPatternDetails request, InventoryCrafting delivery) {
        if (request == null || delivery == null || worldObj == null || worldObj.isRemote || isBusy()) return false;
        if (refresh) scan();
        for (ICraftingPatternDetails d : published) {
            if (d == null || !ItemStack.areItemStacksEqual(request.getPattern(),d.getPattern())) continue;
            Recipes batch;
            try { batch = Recipes.resolve(d,molds()); }
            catch (RuntimeException invalidRecipe) { return false; }
            if (batch == null || !batch.accepts(delivery)) return false;
            // AE2 owns the delivery table. Keep copies for a single refund on destruction.
            for (ItemStack item : batch.inputs) materials.add(item.copy());
            result = batch.output.copy();
            total = remaining = batch.work;
            tool = batch.tool;
            markDirty();
            return true;
        }
        return false;
    }

    @Override public void updateEntity() {
        if (worldObj.isRemote || isInvalid()) return;
        if (node == null) {
            node = AEApi.instance().createGridNode(this);
            if (gridData.hasKey("Node")) node.loadFromNBT("Node",gridData);
            if (owner >= 0) node.setPlayerID(owner);
            node.updateState();
        }
        ticks++;
        boolean now = active();
        if (online != now) { online = now; refresh = true; }
        if (refresh && node.getGrid() != null) {
            refresh = false;
            scan();
            node.getGrid().postEvent(new MENetworkCraftingPatternChange(this,node));
        }
        status = process();
        int next = !online ? 0 : status == State.CASTING || status == State.ASSEMBLING ? 2
            : status == State.FULL || status == State.LOW_POWER || status == State.INVALID ? 3 : 1;
        if (next != light) {
            light = next;
            worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
        }
    }

    private State process() {
        if (!online) return State.OFFLINE;
        if (paused()) return State.PAUSED;
        if (result == null) return valid > 0 ? State.READY : invalid != 0 ? State.INVALID : State.EMPTY;
        if (remaining > 0) {
            int advance = Math.min(rate(),remaining);
            IEnergyGrid power = node.getGrid().getCache(IEnergyGrid.class);
            double cost = 8.0 * advance;
            if (power.extractAEPower(cost, Actionable.SIMULATE, PowerMultiplier.CONFIG) < cost - 1e-6
                    || power.extractAEPower(cost, Actionable.MODULATE, PowerMultiplier.CONFIG) < cost - 1e-6)
                return State.LOW_POWER;
            remaining -= advance;
            if (remaining == 0) materials.clear();
            markDirty();
            if (remaining > 0) return tool ? State.ASSEMBLING : State.CASTING;
        } else if (ticks % 5 != 0) return State.FULL;
        IStorageGrid storage = node.getGrid().getCache(IStorageGrid.class);
        IAEItemStack rest = storage.getItemInventory().injectItems(AEApi.instance().storage().createItemStack(result),
            Actionable.MODULATE, new MachineSource(this));
        if (rest == null || rest.getStackSize() < result.stackSize) {
            result = rest == null ? null : rest.getItemStack();
            if (result == null) total = 0;
            markDirty();
        }
        return result == null ? State.READY : State.FULL;
    }

    List<ItemStack> unpack() {
        List<ItemStack> items = new ArrayList<>(materials);
        materials.clear();
        if (remaining == 0 && result != null) items.add(result);
        result = null;
        total = remaining = 0;
        for (int i=0; i<SIZE; i++) {
            ItemStack s = inventory.getStackInSlotOnClosing(i);
            if (s != null) items.add(s);
        }
        return items;
    }

    @Override public void writeToNBT(NBTTagCompound n) {
        super.writeToNBT(n);
        n.setInteger("Owner",owner);
        if (node != null) node.saveToNBT("Node",gridData);
        n.setTag("Network",gridData.copy());
        NBTTagList slots = new NBTTagList();
        for (int i=0; i<SIZE; i++) {
            ItemStack s = inventory.getStackInSlot(i);
            if (s == null) continue;
            NBTTagCompound tag = s.writeToNBT(new NBTTagCompound());
            tag.setInteger("Slot",i);
            slots.appendTag(tag);
        }
        n.setTag("Slots",slots);
        NBTTagList paid = new NBTTagList();
        for (ItemStack s : materials) paid.appendTag(s.writeToNBT(new NBTTagCompound()));
        n.setTag("Materials",paid);
        if (result != null) n.setTag("Result",result.writeToNBT(new NBTTagCompound()));
        else n.removeTag("Result");
        n.setInteger("Total",total);
        n.setInteger("Left",remaining);
        n.setBoolean("Tool",tool);
    }

    @Override public void readFromNBT(NBTTagCompound n) {
        super.readFromNBT(n);
        owner = n.hasKey("Owner") ? n.getInteger("Owner") : -1;
        gridData = n.getCompoundTag("Network");
        loading = true;
        for (int i=0; i<SIZE; i++) inventory.setInventorySlotContents(i,null);
        NBTTagList slots = n.getTagList("Slots",10);
        for (int i=0; i<slots.tagCount(); i++) {
            NBTTagCompound tag = slots.getCompoundTagAt(i);
            int slot = tag.getInteger("Slot");
            if (slot >= 0 && slot < SIZE) inventory.setInventorySlotContents(slot,ItemStack.loadItemStackFromNBT(tag));
        }
        loading = false;
        materials.clear();
        NBTTagList paid = n.getTagList("Materials",10);
        for (int i=0; i<paid.tagCount(); i++) {
            ItemStack s = ItemStack.loadItemStackFromNBT(paid.getCompoundTagAt(i));
            if (s != null) materials.add(s);
        }
        result = ItemStack.loadItemStackFromNBT(n.getCompoundTag("Result"));
        remaining = n.getInteger("Left");
        total = n.getInteger("Total");
        tool = n.getBoolean("Tool");
        refresh = true;
    }

    @Override public Packet getDescriptionPacket() {
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("Lamp",light);
        return new S35PacketUpdateTileEntity(xCoord,yCoord,zCoord,1,data);
    }
    @Override public void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
        light = packet.func_148857_g().getInteger("Lamp");
        worldObj.markBlockForUpdate(xCoord,yCoord,zCoord);
    }

    private void detach() {
        if (node != null) {
            node.saveToNBT("Node",gridData);
            node.destroy();
            node = null;
        }
        refresh = true;
    }
    @Override public void invalidate() { detach(); super.invalidate(); }
    @Override public void onChunkUnload() { detach(); super.onChunkUnload(); }
    @Override public IGridNode getGridNode(ForgeDirection side) { return node; }
    @Override public IGridNode getActionableNode() { return node; }
    @Override public AECableType getCableConnectionType(ForgeDirection side) { return AECableType.SMART; }
    @Override public void securityBreak() {
        if (worldObj != null && !worldObj.isRemote) worldObj.func_147480_a(xCoord,yCoord,zCoord,true);
    }
    @Override public double getIdlePowerUsage() { return 2; }
    @Override public EnumSet<GridFlags> getFlags() { return EnumSet.of(GridFlags.REQUIRE_CHANNEL); }
    @Override public boolean isWorldAccessible() { return true; }
    @Override public DimensionalCoord getLocation() { return new DimensionalCoord(this); }
    @Override public AEColor getGridColor() { return AEColor.Transparent; }
    @Override public void onGridNotification(GridNotification n) {}
    @Override public void setNetworkStatus(IGrid g,int channels) { refresh = true; }
    @Override public EnumSet<ForgeDirection> getConnectableSides() {
        return EnumSet.copyOf(Arrays.asList(ForgeDirection.VALID_DIRECTIONS));
    }
    @Override public IGridHost getMachine() { return this; }
    @Override public void gridChanged() { refresh = true; }
    @Override public ItemStack getMachineRepresentation() { return new ItemStack(AppliedTinkers.block); }
}
