package dev.dmzhideout.block;

import dev.dmzhideout.menu.StashMenu;
import dev.dmzhideout.menu.StashRules;
import dev.dmzhideout.menu.StashPacking;
import java.util.ArrayList;
import java.util.List;
import net.minecraftforge.items.ItemHandlerHelper;
import dev.dmzhideout.config.HideoutConfig;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Real, persistent ItemStacks (including NBT) are stored here, independently
 * from Inventory's future 2D placement geometry.
 */
public final class StashBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOTS_PER_LEVEL = 270;
    public static final int MAX_LEVEL = 5;
    public static final int MAX_SLOTS = SLOTS_PER_LEVEL * MAX_LEVEL;
    private final Set<Integer> locked = new HashSet<>();
    private int revision;
    public int revision() { return revision; }
    public void markStorageChanged() { revision++; setChanged(); }

    public int nextUpgradeCost() {
        return StashRules.upgradeCost(tier, MAX_LEVEL, HideoutConfig.STASH_UPGRADE_IRON_COST.get());
    }
    public int availableIron(ServerPlayer player) {
        int available = 0;
        for (ItemStack stack : player.getInventory().items)
            if (stack.is(Items.IRON_INGOT)) available += stack.getCount();
        return available;
    }
    public boolean canUpgrade(ServerPlayer player) {
        return StashRules.canUpgrade(isOwner(player), player.isSpectator(),
                player.getAbilities().instabuild, nextUpgradeCost(), availableIron(player));
    }
    private UUID owner;
    private String team = "";
    private boolean shared;
    private int tier = 1;

    private final ItemStackHandler storage = new ItemStackHandler(MAX_SLOTS) {
        @Override protected void onContentsChanged(int slot) {
            StashBlockEntity.this.revision++;
            StashBlockEntity.this.setChanged();
        }
    };

    public StashBlockEntity(BlockPos pos, BlockState state) {
        super(HideoutBlocks.STASH_ENTITY.get(), pos, state);
    }

    public void establishOwner(ServerPlayer player) {
        if (owner == null) {
            owner = player.getUUID();
            setChanged();
        }
    }

    public boolean isLocked(int slot) { return locked.contains(slot); }

    /** Locked slots cannot be withdrawn or sold until a member unlocks them. */
    public boolean toggleLock(ServerPlayer player, int slot) {
        if (player.isSpectator() || !canAccess(player) || slot < 0 || slot >= capacity() ||
                storage.getStackInSlot(slot).isEmpty()) return false;
        if (!locked.add(slot)) locked.remove(slot);
        revision++;
        setChanged();
        return true;
    }

    public boolean hasOwner() { return owner != null; }
    public boolean isOwner(ServerPlayer player) {
        return owner != null && owner.equals(player.getUUID());
    }
    public boolean isShared() { return shared; }
    public int tier() { return tier; }
    public int capacity() { return tier * SLOTS_PER_LEVEL; }
    public ItemStackHandler storage() { return storage; }

    public boolean canAccess(ServerPlayer player) {
        return isOwner(player) || shared && !team.isEmpty()
                && player.getTeam() != null && team.equals(player.getTeam().getName());
    }

    public boolean isEmpty() {
        for (int i = 0; i < capacity(); i++)
            if (!storage.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    public boolean toggleShared(ServerPlayer player) {
        if (!isOwner(player) || player.isSpectator()) return false;
        if (!shared) {
            if (player.getTeam() == null) return false;
            team = player.getTeam().getName();
            shared = true;
        } else {
            shared = false;
            team = "";
        }
        markStorageChanged();
        return true;
    }

    /** An intentionally simple, standalone upgrade path: no PDA or Loot needed. */
    public boolean upgrade(ServerPlayer player) {
        if (!canUpgrade(player)) return false;
        int cost = nextUpgradeCost();
        if (!player.getAbilities().instabuild) {
            for (ItemStack stack : player.getInventory().items) {
                if (!stack.is(Items.IRON_INGOT)) continue;
                int consumed = Math.min(cost, stack.getCount());
                stack.shrink(consumed);
                cost -= consumed;
                if (cost == 0) break;
            }
            player.getInventory().setChanged();
        }
        tier++;
        markStorageChanged();
        return true;
    }

    /** Simulate or commit on the server thread, never insert into locked slots. */
    public ItemStack insert(ItemStack original, boolean simulate) {
        if (original.isEmpty()) return ItemStack.EMPTY;
        ItemStack remaining = original.copy();
        // Each slot is visited once. Forge simulation does not mutate that slot;
        // no serialized clone is necessary. Locked slots are read-only.
        // Fill compatible existing stacks before using empty cells.
        // Both passes are disjoint; simulation visits the same targets as commit.
        for (int pass=0;pass<2 && !remaining.isEmpty();pass++) {
            for (int i=0;i<capacity() && !remaining.isEmpty();i++) {
                if (!StashRules.writable(i,capacity(),isLocked(i),true)) continue;
                boolean empty=storage.getStackInSlot(i).isEmpty();
                if (empty != (pass==1)) continue;
                remaining=storage.insertItem(i,remaining,simulate);
            }
        }
        return remaining;
    }

    /** Owner-only physical compaction; build the entire plan before committing. */
    public int compact(ServerPlayer player) {
        if(!isOwner(player)||player.isSpectator()||isRemoved())return -1;
        List<ItemStack> before=new ArrayList<>(capacity());
        for(int i=0;i<capacity();i++)before.add(storage.getStackInSlot(i).copy());
        var plan=StashPacking.compact(before,this::isLocked,new StashPacking.Ops<ItemStack>(){
            public boolean empty(ItemStack s){return s.isEmpty();}
            public int count(ItemStack s){return s.getCount();}
            public int limit(ItemStack s){return Math.min(64,s.getMaxStackSize());}
            public boolean compatible(ItemStack a,ItemStack b){
                return ItemHandlerHelper.canItemStacksStack(a,b) && identity(a).equals(identity(b));
            }
            private CompoundTag identity(ItemStack s){
                CompoundTag nbt=s.save(new CompoundTag());
                nbt.remove("Count");
                return nbt;
            }
            public ItemStack withCount(ItemStack s,int n){
                ItemStack copy=s.copy();copy.setCount(n);return copy;
            }
            public ItemStack emptyStack(){return ItemStack.EMPTY;}
        });
        int oldUsed=0,newUsed=0;
        for(int i=0;i<capacity();i++){
            if(!before.get(i).isEmpty())oldUsed++;
            if(!plan.get(i).isEmpty())newUsed++;
            if(!isLocked(i)&&!sameStoredStack(before.get(i),plan.get(i)))
                storage.setStackInSlot(i,plan.get(i).copy());
        }
        return oldUsed-newUsed;
    }

    private static boolean sameStoredStack(ItemStack a,ItemStack b){
        if(a.isEmpty()&&b.isEmpty())return true;
        return a.getCount()==b.getCount() && ItemHandlerHelper.canItemStacksStack(a,b)
                && a.save(new CompoundTag()).equals(b.save(new CompoundTag()));
    }

    public int countMatching(Predicate<ItemStack> matcher) {
        int count = 0;
        for (int i = 0; i < capacity(); i++) {
            ItemStack stack = storage.getStackInSlot(i);
            if (!locked.contains(i) && !stack.isEmpty() &&
                    matcher.test(stack)) count += stack.getCount();
        }
        return count;
    }

    public boolean extractMatching(Predicate<ItemStack> matcher, int amount) {
        if (amount <= 0 || countMatching(matcher) < amount) return false;
        int left = amount;
        for (int i = 0; i < capacity() && left > 0; i++) {
            ItemStack stack = storage.getStackInSlot(i);
            if (locked.contains(i) || stack.isEmpty() || !matcher.test(stack)) continue;
            int take = Math.min(left, stack.getCount());
            storage.extractItem(i, take, false);
            left -= take;
        }
        return left == 0;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.dmzhideout.stash");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new StashMenu(id, inv, this);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        team = tag.getString("SharedTeam");
        shared = tag.getBoolean("Shared");
        tier = Math.max(1, Math.min(MAX_LEVEL, tag.getInt("Tier")));
        locked.clear();
        for (int n : tag.getIntArray("Locked")) {
            if (n >= 0 && n < capacity()) locked.add(n);
        }
        if (tag.contains("Items", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            // Older handlers can have stored only their then-visible capacity.
            // Forge deserializeNBT adopts Size; normalize smaller sizes before loading.
            // Never truncate a larger incoming handler, even if some cells are hidden.
            CompoundTag items=tag.getCompound("Items").copy();
            if(items.getInt("Size")<MAX_SLOTS) items.putInt("Size",MAX_SLOTS);
            storage.deserializeNBT(items);
        } else {
            storage.setSize(MAX_SLOTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("SharedTeam", team);
        tag.putBoolean("Shared", shared);
        tag.putInt("Tier", tier);
        tag.put("Items", storage.serializeNBT());
        tag.putIntArray("Locked", locked.stream().sorted().mapToInt(Integer::intValue).toArray());
    }
}
