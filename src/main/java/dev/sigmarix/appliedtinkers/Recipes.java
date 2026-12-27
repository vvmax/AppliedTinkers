package dev.sigmarix.appliedtinkers;

import java.util.*;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import tconstruct.library.TConstructRegistry;
import tconstruct.library.crafting.*;
import tconstruct.library.tools.ToolCore;
import tconstruct.library.util.IToolPart;

/** A closed batch. Nothing is taken from the CPU until the entire recipe balances. */
final class Recipes {
    final List<ItemStack> inputs = new ArrayList<>();
    final ItemStack output;
    int work;
    boolean tool;

    private Recipes(ItemStack output) { this.output = output; }

    static Recipes resolve(ICraftingPatternDetails pattern, ItemStack[] molds) {
        if (pattern == null || pattern.isCraftable()) return null;
        IAEItemStack[] out = pattern.getCondensedOutputs();
        IAEItemStack[] in = pattern.getInputs();
        if (out == null || out.length != 1 || out[0] == null || in == null || in.length > 9) return null;
        ItemStack target = out[0].getItemStack();
        if (!valid(target, out[0].getStackSize())) return null;
        Recipes recipe = new Recipes(target);
        for (IAEItemStack ae : in) {
            if (ae == null) continue;
            ItemStack item = ae.getItemStack();
            if (!valid(item, ae.getStackSize()) || item.getItem().hasContainerItem(item)) return null;
            recipe.inputs.add(item);
        }
        if (recipe.inputs.isEmpty()) return null;
        recipe.tool = target.getItem() instanceof ToolCore;
        return (recipe.tool ? recipe.assemble() : recipe.cast(molds)) ? recipe : null;
    }

    private static boolean valid(ItemStack stack, long count) {
        return stack != null && count > 0 && count <= Math.min(64, stack.getMaxStackSize())
            && stack.stackSize == count && stack.getItemDamage() != 32767;
    }

    // ToolBuilder needs the order on the encoded card. CPU deliveries may be condensed or reordered.
    private boolean assemble() {
        ItemStack[] parts = new ItemStack[4];
        int n = 0;
        for (ItemStack stack : inputs) {
            if (!(stack.getItem() instanceof IToolPart) || n + stack.stackSize > 4) return false;
            for (int j = 0; j < stack.stackSize; j++) {
                parts[n] = stack.copy();
                parts[n++].stackSize = 1;
            }
        }
        if (n < 2) return false;
        ItemStack result = ToolBuilder.instance.buildTool(parts[0],parts[1],parts[2],parts[3],"");
        work = 20 * n;
        return ItemStack.areItemStacksEqual(result, output);
    }

    private boolean cast(ItemStack[] molds) {
        List<FluidStack> metals = new ArrayList<>();
        int count = 0;
        for (ItemStack input : inputs) {
            ItemStack one = input.copy();
            one.stackSize = 1;
            FluidStack liquid = Smeltery.getSmelteryResult(one);
            if (liquid == null || liquid.amount <= 0) return false;
            add(metals, liquid, input.stackSize);
            count += input.stackSize;
        }
        FluidStack metal = metals.size() == 1 ? metals.get(0) : alloy(metals);
        if (metal == null) return false;
        work = count * 10;
        if (pour(TConstructRegistry.getBasinCasting(), metal, null)) return true;
        for (ItemStack mold : molds)
            if (mold != null && pour(TConstructRegistry.getTableCasting(), metal, mold)) return true;
        return false;
    }

    private boolean pour(LiquidCasting registry, FluidStack metal, ItemStack mold) {
        // Stock basin recipes can set consumeCast even with no cast (e.g. iron blocks).
        CastingRecipe recipe = registry.getCastingRecipe(metal, mold);
        if (recipe == null || (mold != null && recipe.consumeCast) || recipe.castingMetal.amount <= 0
                || metal.amount % recipe.castingMetal.amount != 0) return false;
        int pours = metal.amount / recipe.castingMetal.amount;
        ItemStack result = recipe.getResult();
        if (Math.multiplyExact(result.stackSize, pours) != output.stackSize || !same(result, output)) return false;
        work += Math.min(18000, Math.max(10, recipe.coolTime)) * pours;
        return true;
    }

    private static void add(List<FluidStack> list, FluidStack liquid, int factor) {
        int amount = Math.multiplyExact(liquid.amount, factor);
        for (FluidStack present : list) {
            if (present.isFluidEqual(liquid)) {
                present.amount = Math.addExact(present.amount, amount);
                return;
            }
        }
        list.add(new FluidStack(liquid, amount));
    }

    private static FluidStack alloy(List<FluidStack> metals) {
        for (AlloyMix mix : Smeltery.getAlloyList()) {
            List<FluidStack> required = new ArrayList<>();
            for (FluidStack part : mix.mixers) add(required, part, 1);
            if (required.size() != metals.size()) continue;
            int factor = 0;
            for (FluidStack part : required) {
                int ratio = 0;
                for (FluidStack actual : metals)
                    if (part.isFluidEqual(actual) && part.amount > 0 && actual.amount % part.amount == 0)
                        ratio = actual.amount / part.amount;
                if (ratio == 0 || (factor != 0 && factor != ratio)) { factor = 0; break; }
                factor = ratio;
            }
            if (factor > 0 && mix.result.amount > 0)
                return new FluidStack(mix.result, Math.multiplyExact(mix.result.amount, factor));
        }
        return null;
    }

    static boolean same(ItemStack a, ItemStack b) {
        return a != null && b != null && a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a,b);
    }

    boolean accepts(InventoryCrafting delivery) {
        int[] left = new int[inputs.size()];
        for (int i = 0; i < left.length; i++) left[i] = inputs.get(i).stackSize;
        for (int slot = 0; slot < delivery.getSizeInventory(); slot++) {
            ItemStack item = delivery.getStackInSlot(slot);
            if (item == null) continue;
            int amount = item.stackSize;
            if (amount <= 0) return false;
            for (int i = 0; i < left.length && amount > 0; i++) {
                if (!same(inputs.get(i), item)) continue;
                int used = Math.min(amount, left[i]);
                left[i] -= used;
                amount -= used;
            }
            if (amount != 0) return false;
        }
        for (int amount : left) if (amount != 0) return false;
        return true;
    }
}
