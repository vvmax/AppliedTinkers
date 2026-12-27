package dev.sigmarix.appliedtinkers;

import net.minecraft.entity.player.*;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;

public class FoundryContainer extends Container {
    private final Foundry machine;
    public final int[] data = {-1,-1,-1,-1,-1};
    public FoundryContainer(InventoryPlayer bag, Foundry tile) {
        machine = tile;
        for (int i=0; i<Foundry.SIZE; i++) {
            int x = i<9 ? 15+i*18 : i<12 ? 15+(i-9)*18 : 123+(i-12)*18;
            addSlotToContainer(new Slot(tile.inventory,i,x,i<9 ? 39 : 75) {
                @Override public boolean isItemValid(ItemStack s) { return inventory.isItemValidForSlot(getSlotIndex(),s); }
            });
        }
        for (int row=0; row<4; row++)
            for (int col=0; col<9; col++)
                addSlotToContainer(new Slot(bag, (row+1)%4*9+col, 15+18*col, 137+18*row+(row==3 ? 4 : 0)));
    }

    @Override public boolean canInteractWith(EntityPlayer p) { return machine.allowed(p); }
    @Override public ItemStack slotClick(int slot, int button, int mode, EntityPlayer p) {
        if (!canInteractWith(p)) return null;
        if (mode == 2 && slot >= 0 && slot < Foundry.SIZE && button >= 0 && button < 9) {
            ItemStack hotbar = p.inventory.getStackInSlot(button);
            if (hotbar != null && hotbar.stackSize > 1) return null;
        }
        return super.slotClick(slot,button,mode,p);
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer p, int index) {
        if (!canInteractWith(p) || index < 0 || index >= inventorySlots.size()) return null;
        Slot slot = getSlot(index);
        ItemStack stack = slot.getStack();
        if (stack == null) return null;
        ItemStack before = stack.copy();
        if (index < Foundry.SIZE) {
            if (!mergeItemStack(stack,Foundry.SIZE,inventorySlots.size(),true)) return null;
        } else {
            for (int i=0; i<Foundry.SIZE; i++) {
                Slot dest = getSlot(i);
                if (!dest.getHasStack() && dest.isItemValid(stack)) {
                    dest.putStack(stack.splitStack(1));
                    break;
                }
            }
            if (stack.stackSize == before.stackSize) return null;
        }
        if (stack.stackSize == 0) slot.putStack(null);
        else slot.onSlotChanged();
        slot.onPickupFromSlot(p,stack);
        return before;
    }
    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        send(0,machine.status.ordinal());
        send(1,machine.total == 0 ? 0 : (int)(100L*(machine.total-machine.remaining)/machine.total));
        send(2,machine.invalid);
        send(3,machine.valid);
        send(4,machine.rate());
    }
    private void send(int key,int value) {
        if (data[key] == value) return;
        data[key] = value;
        for (Object listener : crafters) ((ICrafting)listener).sendProgressBarUpdate(this,key,value);
    }
    @Override public void updateProgressBar(int id,int value) { if (id>=0 && id<data.length) data[id]=value; }
}
